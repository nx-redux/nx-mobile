package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.library.of
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.tryOrAny
import com.nxredux.mobile.tryOrNull
import com.nxredux.mobile.tryQuietly
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.TimeSource

private val processStart = TimeSource.Monotonic.markNow()

/** What [ArtworkController.fetchArtQuietly] did. */
enum class QuietArt {
    /** The run finished, whatever it found. */
    DONE,
    /** Not made: the library has the game's art by now, hides it, or no source fetches it. */
    NOT_WANTED,
    /** Not made: a job or the user's own fetch is asking the sources. */
    BUSY,
}

/** The artwork façade for the UI and onboarding: one job at a time (appends chain onto it), persistence, account, Reset. */
class ArtworkController(
    private val host: ArtworkHost, engine: ScrapeEngineFactory, private val credentials: ScraperCredentials,
    private val runner: ScrapeRunner, private val scope: CoroutineScope,
    /** Where the job and the suspend calls run (Android: Dispatchers.Default); empty = the caller's dispatcher. */
    private val work: CoroutineContext = EmptyCoroutineContext,
    /** Monotonic milliseconds, for spacing the running job's saves. */
    private val clock: () -> Long = { processStart.elapsedNow().inWholeMilliseconds },
    /** The Change art previews (app-private); none = every preview is downloaded again. */
    private val optionCache: ArtOptionCache = ArtOptionCache.NONE,
) : ArtOptionsPort {
    companion object {
        const val JOB_FILE = "scrape_job.json"
        const val LOG_FILE = "written_art.txt"
        /** A running job is saved once this many more games finished, or [SAVE_EVERY_MS] after its last save. */
        const val SAVE_EVERY_ITEMS = 10
        const val SAVE_EVERY_MS = 5_000L
        /** Change art previews downloaded at once, at most. */
        const val PREVIEW_DOWNLOADS = 3
        /** The kinds with their own folder that are written as WebP: Optimize images converts their older files. */
        val OPTIMIZE_KINDS: List<ArtSlot> = ArtSlot.entries.filter { it.fileSlot == it && ArtCaps.of(it).force?.webp == true }
        /** The file slots an option is picked into ([ArtSlot.fileSlot] of [OPTION_SLOTS]). */
        private val PICK_SLOTS = listOf(
            ArtSlot.SCREENSHOT, ArtSlot.BOX_2D, ArtSlot.BOX_3D, ArtSlot.WHEEL, ArtSlot.MIX, ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT,
            ArtSlot.HERO,
        )
    }

    private fun auth() = ScraperAuth(credentials.devId, credentials.devPassword, user = credentials.user, password = credentials.password)
    private val log = ArtLogStore(host, LOG_FILE)
    /** The hand-placed heroes an earlier one-time move put in `screenshot/` (unlogged, still heroes). */
    private val movedHeroes = MovedHeroes(host)
    /** The images Optimize images left as they are and need not look at again while unchanged. */
    private val kept = OptimizeKept(host)
    /** The log as the engine reads it: a moved hand-placed hero is a hero too, as the scan has it ([heroShots]). */
    private val engineLog = object : LoggedArt by log {
        override suspend fun hero(path: String): Boolean = log.origin(path)?.source == SourceId.SGDB || movedHeroes.contains(path)
    }
    /** The Change art option links, recorded by every fetch; a run's records are saved at its end ([flushArt]). */
    private val store = ArtOptionStore(host)
    private val engine: ScrapeEngine = engine(
        ::auth, host::applyArt, { written -> log.add(written); movedHeroes.overwritten(written.map { it.first }) },
        host::refreshAndroidConsole, engineLog, { g, o, c -> store.record(g, o, c, defer = true) }, ::sharedPicked,
    ).also { it.onSharedArt = ::refreshSharers }

    /**
     * Per game path, the other library games whose art is the same files (an extra folder's game and its console's home
     * copy, one console folder and base name): read again by each fetch, pick, Delete, Reset and Optimize.
     */
    @Volatile private var sharing: Map<String, List<LibraryGameRef>> = emptyMap()

    /** Reads [sharing] again from [games] (null: the library's, hidden ones included). */
    private suspend fun refreshSharing(games: List<LibraryGameRef>? = null) = tryQuietly {   // unreadable: the last one read
        val all = (games ?: host.allLibraryGames()).filter { !it.android }.distinctBy { it.gamePath }
        val out = HashMap<String, List<LibraryGameRef>>()
        for ((t, group) in all.groupBy { ArtPaths.targetOrNull(it) }) {
            if (t != null && group.size > 1) for (g in group) out[g.gamePath] = group.filter { it.gamePath != g.gamePath }
        }
        sharing = out
    }

    /**
     * The file slots picked or deleted for [gamePath]'s game or any game sharing its files ([sharing]): no fetch of any
     * of them changes such a slot's file. The picks themselves stay per game.
     */
    private suspend fun sharedPicked(gamePath: String): Set<ArtSlot> =
        sharing[gamePath].orEmpty().fold(store.pickedSlots(gamePath)) { p, g -> p + store.pickedSlots(g.gamePath) }

    /** [sharedPicked] from the read [picks]; null when none of them picked anything. */
    private fun sharedPicks(picks: Map<String, Set<ArtSlot>>, gamePath: String): Set<ArtSlot>? {
        val others = sharing[gamePath] ?: return picks[gamePath]
        return others.fold(picks[gamePath].orEmpty()) { p, g -> p + picks[g.gamePath].orEmpty() }.ifEmpty { null }
    }

    /**
     * The index entries of the games sharing [ref]'s files ([sharing]) after the engine touched them, in the same
     * flush as [ref]'s; [before]: [ref]'s home tree art before. Each one's extra folder's own files stay in use.
     */
    private suspend fun refreshSharers(ref: LibraryGameRef, before: ArtRefs) {
        val paths = sharing[ref.gamePath]?.mapTo(HashSet()) { it.gamePath } ?: return
        // A failure leaves those entries to the next art check, never fails the write that was made.
        tryQuietly {
            // The index's current refs, not the ones [sharing] was read with.
            for (s in host.allLibraryGames().filter { it.gamePath in paths }.distinctBy { it.gamePath }) tryQuietly {
                host.applyArt(s.gamePath, ScrapeEngine.sharedIndexArt(s, before, engine.mirrorOnDisk(s), engine.artOnDisk(s), store.pickedSlots(s.gamePath)))
            }
        }
    }
    private val previews = Semaphore(PREVIEW_DOWNLOADS)

    /** The app left the foreground: the running job's Change art lists not saved yet are saved now, not lost to a kill. */
    suspend fun flushOptions() = withContext(work) { withContext(NonCancellable) { tryOrAny({}) { store.flush() } } }

    /** Game info beside the art; null when the engine keeps none. */
    val info: GameInfoStore? get() = engine.info

    /** Any source is on; fetching works in a build without ScreenScraper's credentials when another source is. */
    val available: Boolean get() = engine.sources.any { it.enabled }
    /** ScreenScraper's build credentials are present (its account rows). */
    val ssAvailable: Boolean get() = engine.ss?.enabled == true

    /** An enabled source knows [ref]'s system (an excluded tag never). */
    fun fetchable(ref: LibraryGameRef): Boolean = engine.sourcesFor(ref).isNotEmpty()

    /**
     * The game menu's Fetch art: a game file [fileName] in a console tagged [tag] that an enabled source knows; [android]:
     * an Android games console's app ([fileName] its app id).
     */
    fun canFetch(tag: String, fileName: String, android: Boolean = false): Boolean = fetchable(
        LibraryGameRef("", tag, fileName, fileName, ContentRef(""), "", "", folderGame = false, have = ArtHave(), android = android),
    )
    private val _state = MutableStateFlow(ScrapeState())
    val state: StateFlow<ScrapeState> = _state.asStateFlow()

    /** Guards [job], [pending], [replace], [retryMisses], [single] and every phase change. */
    private val lock = Mutex()
    /**
     * Held by [halt] from its check to the phase it records, taken before [lock]. The stopped job winds down meanwhile
     * with [lock] free (its last emission takes it), so what would start, restore or forget a job waits here instead.
     */
    private val haltLock = Mutex()
    /** Non-null exactly while a run loop is live: the only gate for starting one. */
    private var job: Job? = null
    /** Games queued while running; the run loop chains onto them when the engine's run ends. */
    private var pending: List<ScrapeItem> = emptyList()
    private var replace = false
    /** A Fetch all or Replace run is (or was) queued in the job: its games' info misses are asked again ([ScrapeEngine.run]). */
    private var retryMisses = false
    /**
     * The engine's end state of the live run, from its return until the loop merges it under [lock]. A stop landing in
     * between (the merge's lock wait is cancellable) leaves it here for [halt] to record after its join, so the games
     * finished since the run's last emission are never lost to the stop.
     */
    @Volatile private var runEnd: ScrapeState? = null
    /** The game a [fetchGame] is scraping outside the job (never queued meanwhile). */
    private var single: String? = null
    private val singleLock = Mutex()
    /** Counts the single-game fetches ([fetchOne], [fetchArtQuietly]): each may have written art (see [moveExtraArt]). */
    @Volatile private var singleRuns = 0L
    /**
     * One pick at a time, and none during Reset artwork. Not [singleLock]: a pick goes through while the art panel's
     * own fetch runs, as during a job (the engine reads the picks right before each write).
     */
    private val pickLock = Mutex()
    /** Guards [progress]; never waits on [lock]. */
    private val aliveLock = Mutex()
    private var progress: String? = null
    /** The done count and time of the running job's last save ([publish]). */
    private var savedDone = 0
    private var savedAt = 0L

    /**
     * Games missing details ([lacksDetails]: art, or game info ScreenScraper could look up); each is asked only for what
     * it lacks.
     */
    fun fetchMissing(): Job? = enqueue(false, retry = false) { g, p -> lacksDetails(g, p) }
    fun fetchConsole(tags: Set<String>, replaceExisting: Boolean = false): Job? {
        val up = tags.mapTo(HashSet()) { it.uppercase() }
        return enqueue(replaceExisting, retry = replaceExisting, among = { it.tag.uppercase() in up }) { g, p -> replaceExisting || lacksDetails(g, p) }
    }
    fun fetchAll(replaceExisting: Boolean): Job? = enqueue(replaceExisting, retry = true) { g, p -> replaceExisting || lacksDetails(g, p) }

    /**
     * The games of [games] Fetch missing details would queue ([lacksDetails]). A game whose info file or SteamGridDB
     * memory was not read yet ([loadDetailsMemory]) is counted when it could lack what they hold.
     */
    fun missingCount(games: List<LibraryGameRef>): Int {
        val picks = picksSeen
        return games.count { fetchable(it) && lacksDetails(it, picks[it.gamePath]) }
    }

    /** The picks as [loadDetailsMemory] last read them, for [missingCount], which cannot wait for a read. */
    @Volatile private var picksSeen: Map<String, Set<ArtSlot>> = emptyMap()

    /** Moves whenever what [missingCount] reads from the info files may have changed. */
    val detailsChanges: Int get() = info?.changes ?: 0

    /** [lacksArt], or no game info where ScreenScraper could look it up ([lacksInfo]). */
    private fun lacksDetails(ref: LibraryGameRef, picks: Set<ArtSlot>? = null): Boolean = lacksArt(ref, picks) || lacksInfo(ref)

    /**
     * [ref] has no fetched info and is no remembered miss, where ScreenScraper could look it up
     * ([ScrapeEngine.infoAskable]); a file or miss list not read yet counts as lacking.
     */
    private fun lacksInfo(ref: LibraryGameRef): Boolean {
        val store = info ?: return false
        return engine.infoAskable(ref) && store.knownFacts(ref) != true && store.knownMiss(ref.gamePath) != true
    }

    /**
     * [ref] (with [picks], the slots the user picked or deleted) lacks art a fetch would ask for: a box, a screenshot or
     * the mix ([ArtHave.complete]), a SteamGridDB kind SteamGridDB was not found to have none of
     * ([ScrapeEngine.sgdbWants]), or an Android app's box or switched-on 2D box or wheel no source was found to have
     * none of ([ScrapeEngine.androidWants]).
     */
    private fun lacksArt(ref: LibraryGameRef, picks: Set<ArtSlot>? = null): Boolean {
        val r = ref.withPicks(picks)
        if (!r.have.complete) return true
        val none = info?.knownSgdbNone(r).orEmpty()
        return engine.sgdbWants(r, none, picks.orEmpty()).isNotEmpty() || engine.androidWants(r, none = none, picks = picks.orEmpty()).isNotEmpty()
    }

    /**
     * Reads the info file of each of [games] that has its other art and could lack what the file holds (a SteamGridDB
     * kind it remembers none of, [GameInfoStore.sgdbNone], or game info ScreenScraper could look up), and the info miss
     * list, so [missingCount] leaves out those that lack nothing. A game lacking art is counted whatever its file holds.
     */
    suspend fun loadDetailsMemory(games: List<LibraryGameRef>) = withContext(work) {
        tryOrNull { store.picks() }?.let { picksSeen = it }
        val store = info ?: return@withContext
        var asked = false
        for (g in games) {
            if (!g.have.complete) continue
            val askable = engine.infoAskable(g)
            asked = asked || askable
            if (store.knownSgdbNone(g) == null && (askable || engine.sgdbWants(g).isNotEmpty() || engine.androidWants(g).isNotEmpty())) store.read(g)
        }
        if (asked) store.readMisses()
    }

    /**
     * Whether [ref] lacks art for the top screen's quiet browse fetch: with [chains] (the active layout's fallback
     * chains), true only when at least one chain lacks a fetchable slot; without [chains] (legacy default), true when
     * it lacks a box, screenshot or mix ([ArtHave.complete]).
     */
    fun wantsArt(ref: LibraryGameRef, chains: List<ArtChain>? = null): Boolean {
        if (chains == null) return fetchable(ref) && !ref.have.complete
        if (chains.isEmpty() || !fetchable(ref)) return false
        return engine.wantsBrowseArt(ref, chains, picksSeen[ref.gamePath].orEmpty(), info?.knownSgdbNone(ref).orEmpty())
    }

    /**
     * Running: appends the games not already queued. Paused: merges them in and resumes. Otherwise a new job. Before any
     * job this process, the persisted paused job is loaded first (as [restorePending]), so a fetch started before the
     * restore has run merges into it instead of overwriting the saved queue. Returns the queuing (null when unavailable):
     * once it ends, [state] shows the job the games went into (Progress waits on it).
     */
    private fun enqueue(
        replaceExisting: Boolean, retry: Boolean, among: (LibraryGameRef) -> Boolean = { true }, pick: (LibraryGameRef, Set<ArtSlot>?) -> Boolean,
    ): Job? {
        if (!available) return null
        return scope.launch(work) {
            // Before the games are read: the art it moves home is what the queue and the counts must see.
            tryOrAny({}) { host.moveExtraArt() }   // a failed move never keeps the fetch from starting
            val picks = tryOrAny({ emptyMap() }) { store.picks() }
            refreshSharing()
            // Only the games it may queue: each one's info file is read for [pick].
            val games = host.libraryGames().filter(among)
            loadDetailsMemory(games)
            val picked = games.filter { fetchable(it) && pick(it, sharedPicks(picks, it.gamePath)) }
                .distinctBy { it.gamePath }.map { ScrapeItem(it.gamePath, it.tag, it.name) }
            haltLock.withLock { lock.withLock {
                if (job == null && _state.value.phase == JobPhase.IDLE) {
                    tryQuietly { restoreLocked() }   // unreadable: a new job
                }
                val s = _state.value
                val queued = if (job != null || s.phase == JobPhase.PAUSED) s.items.mapTo(HashSet()) { it.gamePath } else HashSet()
                single?.let { queued += it }
                val add = picked.filter { it.gamePath !in queued }
                when {
                    job != null -> if (add.isNotEmpty()) {
                        replace = replace || replaceExisting
                        retryMisses = retryMisses || retry
                        pending = pending + add
                        _state.value = s.copy(items = s.items + add)
                    }
                    s.phase == JobPhase.PAUSED -> { replace = replace || replaceExisting; retryMisses = retryMisses || retry; startLocked(s.copy(items = s.items + add)) }
                    add.isNotEmpty() -> { replace = replaceExisting; retryMisses = retry; startLocked(ScrapeState(JobPhase.RUNNING, add, quota = s.quota)) }
                }
            } }
        }
    }

    /**
     * This game with each slot the user picked or deleted counted as had: no fetch fills such a slot, so it never makes
     * the game lack art (a deleted screenshot, box or mix would queue it in every Fetch missing; SteamGridDB's kinds are
     * left out in [lacksArt]).
     */
    private fun LibraryGameRef.withPicks(p: Set<ArtSlot>?): LibraryGameRef {
        if (p.isNullOrEmpty()) return this
        return copy(have = have.copy(
            box = have.box || ArtSlot.BOX_3D in p || ArtSlot.BOX_2D in p, screenshot = have.screenshot || ArtSlot.SCREENSHOT in p,
            needMix = have.needMix && ArtSlot.MIX !in p,
        ))
    }

    private suspend fun startLocked(s: ScrapeState) {
        val start = s.copy(phase = JobPhase.RUNNING, pauseReason = null, notes = emptyMap())   // stopped sources are asked again
        _state.value = start
        persist(start)   // a process killed before the first game finishes still finds this queue (not the last job's)
        runEnd = null
        job = scope.launch(work) { runLoop(start) }
    }

    /**
     * The host's batched art results written and shown ([ArtworkHost.flushArt]) and the run's Change art lists saved
     * ([ArtOptionStore.flush]) at a run's end, however it ends; a failure there is not the run's.
     */
    private suspend fun flushArt() = withContext(NonCancellable) {
        tryOrAny({}) { store.flush() }
        tryOrAny({}) { host.flushArt() }
    }

    /** Runs the engine, chaining onto games appended meanwhile; publishes the end, and stops keep-alive, exactly once. */
    private suspend fun runLoop(first: ScrapeState) {
        var start = first
        try {
            while (true) {
                singleLock.withLock {}   // a fetchGame in flight finishes first: its game is never scraped twice at once
                val refs = host.libraryGames().associateBy { it.gamePath }
                refreshSharing()
                // Bulk jobs save the options their own requests bring, never the wide pass.
                val (rep, retry) = lock.withLock { replace to retryMisses }
                runEnd = engine.run(start, { refs[it] }, rep, wide = false, retryMisses = retry, details = true) { publish(it) }
                start = lock.withLock {
                    // Stopped since the run returned: [halt] records the phase from [runEnd] once this job is gone.
                    currentCoroutineContext().ensureActive()
                    val end = runEnd!!
                    runEnd = null
                    val merged = end.copy(items = end.items + pending)
                    pending = emptyList()
                    if (merged.phase == JobPhase.DONE && merged.items.any { it.status == ItemStatus.WAITING }) return@withLock merged.copy(phase = JobPhase.RUNNING)
                    finishLocked(merged)
                    null
                } ?: break
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { keepAlive(null) }   // halt() holds [haltLock] meanwhile: no new job can start
            throw e
        } catch (t: Throwable) {
            // Thrown while being cancelled (an Error met in non-cancellable work): halt() records the phase itself.
            if (!currentCoroutineContext().isActive) { withContext(NonCancellable) { keepAlive(null) }; return }
            // A host or provider failure outside the engine's handling, or an Error (out of memory): keep the queue,
            // paused, with the job cleared and keep-alive stopped so Resume can start it again. The library folder's
            // write failures are the engine's own pause; anything here is not one of them.
            val reason = (t as? JobPause)?.reason ?: ScrapeEngine.FAILED
            withContext(NonCancellable) {
                lock.withLock { finishLocked(takeShownLocked().inFlightToWaiting().copy(phase = JobPhase.PAUSED, pauseReason = reason)) }
            }
        } finally {
            flushArt()   // done, paused or cancelled: the art fetched so far reaches the index file and the menu
        }
    }

    /**
     * Under [lock], for a job that ends without the loop's merge: the job as last known, which is the run's end state
     * ([runEnd], with the games queued meanwhile) when the run had returned, as it holds the games never emitted.
     */
    private fun takeShownLocked(): ScrapeState {
        val shown = runEnd?.let { it.copy(items = it.items + pending) } ?: _state.value
        runEnd = null
        pending = emptyList()   // in the shown items either way
        return shown
    }

    private suspend fun finishLocked(s: ScrapeState) {
        _state.value = s; job = null; pending = emptyList()   // [s] already shows the pending games
        persist(s)
        keepAlive(null)
    }

    /**
     * A running update from the engine (its terminal one is left to [runLoop]). Saved when a game finished and
     * [SAVE_EVERY_ITEMS] games or [SAVE_EVERY_MS] passed since the last save, not per game: the job is saved whole on
     * every start, pause, cancel and end, and a process killed in between redoes at most those games.
     */
    private suspend fun publish(s: ScrapeState) {
        if (s.phase != JobPhase.RUNNING) return
        val text = lock.withLock {
            val shown = s.copy(items = s.items + pending)
            val before = _state.value.done
            _state.value = shown
            if (shown.done != before && (shown.done - savedDone >= SAVE_EVERY_ITEMS || shown.done < savedDone || clock() - savedAt >= SAVE_EVERY_MS)) persist(shown)
            "Fetching details ${shown.done}/${shown.total}"
        }
        keepAlive(text)
    }

    /** Tells the runner only about changes (null = stop). */
    private suspend fun keepAlive(text: String?) = aliveLock.withLock {
        if (text == progress) return@withLock
        progress = text
        runner.keepAlive(text != null, text)
    }

    private suspend fun persist(s: ScrapeState) {
        savedDone = s.done; savedAt = clock()
        tryQuietly { host.writePrivate(JOB_FILE, ScrapeJobCodec.encode(s, replace)) }
    }

    fun pause() { scope.launch(work) { halt(JobPhase.PAUSED) } }

    /** Forgets a finished (done or cancelled) job, stored copy included: no Progress until the next fetch. */
    suspend fun clear() = withContext(work) {
        haltLock.withLock { lock.withLock {
            val s = _state.value
            if (job != null || (s.phase != JobPhase.DONE && s.phase != JobPhase.CANCELLED)) return@withLock
            val idle = ScrapeState(quota = s.quota)
            _state.value = idle
            persist(idle)
        } }
    }
    fun cancel() { scope.launch(work) { halt(JobPhase.CANCELLED) } }

    /**
     * Stops a running job (its in-flight item goes back to waiting) and records [phase]; a paused job can be cancelled.
     * True when it stopped or cancelled a job.
     * The job is waited for outside [lock]: its cancellation emits the games it finished since its last emission
     * ([publish] takes [lock]), and those are in the phase recorded; a run that had already returned left them in
     * [runEnd] instead.
     */
    private suspend fun halt(phase: JobPhase): Boolean = haltLock.withLock {
        var running: Job? = null
        val stop = lock.withLock {
            running = job
            when {
                job == null -> phase == JobPhase.CANCELLED && _state.value.phase == JobPhase.PAUSED
                else -> { job = null; running?.cancel(); true }
            }
        }
        if (!stop) return@withLock false
        withContext(NonCancellable) {
            running?.join()
            lock.withLock {
                val s = takeShownLocked().inFlightToWaiting().copy(phase = phase, pauseReason = null)
                _state.value = s
                persist(s)
            }
        }
        true
    }

    fun resume() {
        scope.launch(work) {
            haltLock.withLock { lock.withLock { if (_state.value.phase == JobPhase.PAUSED && job == null && available) startLocked(_state.value) } }
        }
    }

    /** Reads the persisted job; true when a paused job with waiting games can be resumed. */
    suspend fun restorePending(): Boolean = withContext(work) {
        haltLock.withLock { lock.withLock { job == null && restoreLocked() } }
    }

    /** Under [lock] with no job: loads the persisted job when it is paused with waiting games; true when it did. */
    private suspend fun restoreLocked(): Boolean {
        val (s, r) = host.readPrivate(JOB_FILE)?.let { ScrapeJobCodec.decode(it) } ?: return false
        if (s.phase != JobPhase.PAUSED || s.items.none { it.status == ItemStatus.WAITING }) return false
        replace = r
        // Not saved with the job: a restored one asks misses again only when it replaces.
        retryMisses = r
        _state.value = s.copy(quota = _state.value.quota)
        return true
    }

    /**
     * One game in the caller's coroutine (the art panel's Fetch art). As a job does, it asks only for
     * the kinds the game lacks and never overwrites art already there unless [replaceExisting] (Replace existing art).
     * A game the running job still has queued is not fetched twice: this waits for the job's result. A pause case comes
     * back as ERROR with the pause reason. While a job runs, the shared sources' per-run state is the job's: this run
     * does not start them again ([ScrapeEngine.run]'s `startSources`). [wide]: the Change art search ([ScrapeEngine.run]'s
     * wide pass). [found]: its own run's options so far ([ScrapeEngine.run]'s); none when the job fetched the game.
     */
    override suspend fun fetchGame(gamePath: String, replaceExisting: Boolean, wide: Boolean, found: suspend (List<ArtOption>) -> Unit): FetchResult =
        fetchOne(gamePath, replaceExisting, wide, found = found).first

    /** A job or a single-game fetch is asking the sources (the top screen's info fetch waits it out). */
    val busy: Boolean get() = job != null || single != null || _state.value.phase == JobPhase.RUNNING

    /** ScreenScraper's last quota read and when (epoch millis), or null when none was read (anonymous use never reads one). */
    val ssQuotaRead: Pair<SsQuota, Long>? get() = engine.ss?.lastQuotaRead

    /**
     * The top screen's info-only lookup of [ref]: null when not asked (no ScreenScraper for it, or a job or a fetch is
     * live). Under [singleLock] as [fetchOne], so it never runs beside a run's requests (ScreenScraper's one-thread
     * rule); a job or a user's Fetch art started meanwhile waits for this one lookup (its requests and their back-off). Throws [SourceStop] / [JobPause] as the source does.
     */
    internal suspend fun lookupInfo(ref: LibraryGameRef): InfoResult? = withContext(work) {
        val ss = engine.ss?.takeIf { !ref.android && it.enabled && it.knows(ref) } ?: return@withContext null
        singleLock.withLock {
            // The caller's ref carries no match: a picked id is read from the info file, as a fetch does.
            if (haltLock.withLock { lock.withLock { job != null } }) null else ss.info(engine.withMatch(ref))
        }
    }

    /**
     * The top screen's art fetch for [ref], lacking art ([wantsArt]): with [chains], only the active layout's relevant
     * slots and fallback chains are fetched ([ScrapeEngine.scrapeBrowse]); without [chains], the legacy single-game
     * flow runs. Outside [state], keep-alive and [busy]. ScreenScraper stopping throws [SourceStop], no connection a
     * [JobPause], as [lookupInfo] does. Under [singleLock] as [lookupInfo], the game read after its wait.
     */
    internal suspend fun fetchArtQuietly(ref: LibraryGameRef, chains: List<ArtChain>? = null): QuietArt = withContext(work) {
        if (!available) return@withContext QuietArt.NOT_WANTED
        if (chains != null && chains.isEmpty()) return@withContext QuietArt.NOT_WANTED
        singleLock.withLock {
            if (haltLock.withLock { lock.withLock { job != null || single != null } }) return@withLock QuietArt.BUSY
            singleRuns++
            refreshSharing()
            // Read after the wait: a user's fetch of this game that held the lock has written its art by now.
            val now = host.libraryGames().firstOrNull { it.gamePath == ref.gamePath }
                ?.takeIf { wantsArt(it, chains) } ?: return@withLock QuietArt.NOT_WANTED
            if (chains != null) {
                val res = try {
                    engine.scrapeBrowse(now, chains).also { r ->
                        r.quota?.let { q -> _state.update { it.copy(quota = q) } }
                    }
                } finally {
                    withContext(NonCancellable) { for (src in engine.sources) src.endJob() }
                    flushArt()
                }
                res.ssStop?.let { throw SourceStop(it) }
                if (res.offline) throw JobPause(ScrapeEngine.NO_CONNECTION)
                return@withLock if (res.ran) QuietArt.DONE else QuietArt.NOT_WANTED
            }
            val one = ScrapeState(items = listOf(ScrapeItem(now.gamePath, now.tag, now.name)))
            // Not starting the sources: ScreenScraper's start reads the quota, a request beyond the lookup.
            val end = try {
                engine.run(one, { if (it == now.gamePath) now else null }, startSources = false) {}.also { e ->
                    // Artwork settings' request counts stay true after browsing fetches.
                    e.quota?.let { q -> _state.update { it.copy(quota = q) } }
                }
            } finally {
                // Their per-run answers are let go as after a job; nothing else is held by a run never started.
                withContext(NonCancellable) { for (src in engine.sources) src.endJob() }
                flushArt()   // the art shows now, as after the art panel's fetch
            }
            end.notes[SourceId.SS]?.let { throw SourceStop(it) }
            if (end.pauseReason == ScrapeEngine.NO_CONNECTION) throw JobPause(ScrapeEngine.NO_CONNECTION)
            QuietArt.DONE
        }
    }

    /** [fetchGame], with the sources' stop notes of its own run (none when the job fetched the game). */
    private suspend fun fetchOne(
        gamePath: String, replaceExisting: Boolean, wide: Boolean, listed: Map<String, Set<ArtSlot>> = emptyMap(),
        found: suspend (List<ArtOption>) -> Unit = {},
    ): Pair<FetchResult, Map<String, String>> = withContext(work) {
        if (!available) return@withContext FetchResult(ItemStatus.SKIPPED, "Fetching isn't available") to emptyMap()
        val ref = host.libraryGames().firstOrNull { it.gamePath == gamePath }
            ?: return@withContext FetchResult(ItemStatus.SKIPPED, "Not in the library") to emptyMap()
        var result: FetchResult? = null
        var notes: Map<String, String> = emptyMap()
        singleLock.withLock {
            // A job started after this check waits for [singleLock] before its run: the two never start the sources at once.
            // [haltLock]: a stopped job still winding down (its in-flight game, its sources' end) is waited for, so this
            // run never starts the shared sources under it.
            var jobLive = false
            val inJob = haltLock.withLock { lock.withLock {
                jobLive = job != null
                (jobLive && _state.value.items.any { it.gamePath == gamePath && it.status.inFlightOrWaiting }).also { if (!it) single = gamePath }
            } }
            if (!inJob) try {
                singleRuns++
                refreshSharing()
                val one = ScrapeState(items = listOf(ScrapeItem(ref.gamePath, ref.tag, ref.name)))
                val end = engine.run(one, { if (it == gamePath) ref else null }, replace = replaceExisting, startSources = !jobLive, wide = wide, listed = listed, found = { _, o -> found(o) }) {}
                notes = end.notes
                end.quota?.let { q -> _state.update { it.copy(quota = q) } }
                val item = end.items.single()
                result = if (item.status == ItemStatus.WAITING) FetchResult(ItemStatus.ERROR, stopReason(end)) else FetchResult(item.status, item.reason)
            } finally {
                withContext(NonCancellable) { lock.withLock { single = null } }
                flushArt()   // the one game's art shows now, not after the host's batching pause
            }
        }
        (result ?: awaitJobItem(gamePath)) to notes
    }

    /**
     * A game's Change art list. The saved list when every source's list of every kind it offers is whole
     * ([GameOptions.complete]); otherwise the game is fetched with the wide search first ([fetchGame], [replaceExisting]
     * as set), asking only the lists not whole yet, the saved list shown at once ([found]) and the search's options
     * added after it. [searchAgain]: the wide search asks every list again. [autoSearch] false: only [searchAgain]
     * searches (the caller has just run the wide fetch itself).
     */
    override suspend fun artOptions(
        gamePath: String, replaceExisting: Boolean, searchAgain: Boolean, autoSearch: Boolean, found: suspend (List<ArtOption>) -> Unit,
    ): ArtOptionsResult = withContext(work) {
        var saved = store.get(gamePath)
        var note: String? = null
        val listed = if (searchAgain) emptyMap() else saved?.complete.orEmpty()
        if (searchAgain || (autoSearch && unlisted(gamePath, listed))) {
            // Searching again may find what SteamGridDB had none of before: Fetch missing asks for it again.
            if (searchAgain) forgetSgdbNone(gamePath)
            val before = if (searchAgain) emptyList() else saved?.options.orEmpty()
            if (before.isNotEmpty()) found(before)
            val shown: suspend (List<ArtOption>) -> Unit = { o ->
                val keys = before.mapTo(HashSet()) { it.key }
                found(before + o.filter { keys.add(it.key) })
            }
            val (r, notes) = fetchOne(gamePath, replaceExisting, wide = true, listed, shown)
            note = notes.values.joinToString(" · ").ifEmpty { null }
                ?: r.reason.takeIf { r.status == ItemStatus.ERROR || r.status == ItemStatus.SKIPPED }
            saved = store.get(gamePath)
        }
        val ref = host.libraryGames().firstOrNull { it.gamePath == gamePath }
        ArtOptionsResult(saved?.options.orEmpty(), ref?.let { currentKeys(it, saved) }.orEmpty(), note)
    }

    /** Some source's list of some kind it offers [gamePath]'s game is not in [listed] (not whole yet). */
    private suspend fun unlisted(gamePath: String, listed: Map<String, Set<ArtSlot>>): Boolean {
        val ref = host.libraryGames().firstOrNull { it.gamePath == gamePath } ?: return true
        return engine.optionLists(ref).any { (src, kinds) -> !listed[src].orEmpty().containsAll(kinds) }
    }

    /**
     * Per file slot, the option [ref]'s file there is: the pick when it is still listed, else the one (of that slot)
     * matching the written-art log's origin (source and asset id) for the slot's file; no entry for a hand-placed file,
     * an extra folder's own, or none. The 2D box's legacy `box2d/` file is never matched. An Android game's art is
     * its art store's, outside the log: only its picks.
     */
    private suspend fun currentKeys(ref: LibraryGameRef, saved: GameOptions?): Map<ArtSlot, String> {
        val options = saved?.options.orEmpty()
        if (options.isEmpty()) return emptyMap()
        val t = if (ref.android) null else ArtPaths.targetOrNull(ref)
        val disk = t?.let { engine.artOnDisk(ref, heroes = false) }
        // An extra folder's game's art not moved home yet is read from its mirror, logged by its path there.
        val mirror = ArtPaths.mirrorOrNull(ref)?.takeIf { t != null && it != t }
        val inMirror = mirror?.let { engine.mirrorOnDisk(ref) }
        val out = LinkedHashMap<ArtSlot, String>()
        for (slot in PICK_SLOTS) {
            val mine = options.filter { it.slot.fileSlot == slot }
            val pick = saved?.picks?.get(slot)
            if (pick == ArtOptionStore.CLEARED) continue
            pick?.let { p -> if (mine.any { it.key == p }) { out[slot] = p; continue } }
            if (t == null || disk == null) continue
            val file = disk.of(slot)?.let(FileRefs::unversioned) ?: continue
            // An extra folder's game: the index's file there is the folder's own, not the home tree's.
            val shown = ref.art.of(slot)?.let(FileRefs::unversioned)
            if (ref.sourceId != GamePath.HOME && shown != null && shown != file) continue
            val enc = ArtEncoding.entries.firstOrNull { it.ext == file.substringAfterLast('.').lowercase() } ?: continue
            val at = if (mirror != null && file == inMirror?.of(slot)?.let(FileRefs::unversioned)) mirror else t
            val origin = log.origin(at.path(slot, enc)) ?: continue
            mine.firstOrNull { it.source == origin.source && it.assetId != null && it.assetId == origin.assetId }?.let { out[slot] = it.key }
        }
        return out
    }

    /**
     * [option]'s preview: the cached image, else its thumbnail link (the full image when it has none) downloaded
     * (ScreenScraper's with the current login) and cached. A link that answered but gave no image is dropped from the
     * list (never a pick); no connection keeps it. Null when there is no image to show ([OptionImage.dropped] when the
     * option was dropped).
     */
    override suspend fun optionImage(gamePath: String, option: ArtOption): OptionImage = withContext(work) {
        optionCache.ref(cacheKey(gamePath, option.key))?.let { return@withContext OptionImage(it) }
        val got = downloadPreview(gamePath, option)
        val bytes = got.bytes ?: return@withContext OptionImage(null, got.dropped)
        OptionImage(optionCache.write(cacheKey(gamePath, option.key), bytes))
    }

    /** A download's [bytes] (null: none); [dropped]: the link answered without an image and the option was dropped. */
    private class Download(val bytes: ByteArray?, val dropped: Boolean = false)

    /** [key]'s preview in the cache: per game, as an option's key is unique only within its game. */
    private fun cacheKey(gamePath: String, key: String): String = gamePath + "\n" + key

    /**
     * [option]'s preview from its thumbnail link, else its full link (at most [PREVIEW_DOWNLOADS] at once); see
     * [optionImage] for a miss.
     */
    private suspend fun downloadPreview(gamePath: String, option: ArtOption): Download {
        val bytes = try {
            previews.withPermit { download(option, option.thumb ?: option.url) }
        } catch (_: JobPause) {
            return Download(null)   // no connection: the option stays
        }
        if (bytes != null) return Download(bytes)
        if (store.get(gamePath)?.picks.orEmpty().containsValue(option.key)) return Download(null)   // never a pick
        store.dropOption(gamePath, option.key)
        return Download(null, dropped = true)
    }

    /** [url] of [option] (ScreenScraper's with the current login, as its links are saved without one). */
    private suspend fun download(option: ArtOption, url: String): ByteArray? =
        engine.downloadImage(if (option.source == SourceId.SS) ScraperRequest.withAuth(url, auth()) else url)

    /**
     * The full image a pick writes: [option]'s full link downloaded, not cached (the cache holds previews only); an
     * option without a thumbnail uses its cached preview, which is that image (else downloaded and cached as one).
     * Null when it cannot be had (no connection or a dead link); a pick's failed download never drops the option
     * ([downloadPreview]'s drop is the preview's only).
     */
    private suspend fun fullImage(gamePath: String, option: ArtOption): ByteArray? {
        if (option.thumb == null) optionCache.read(cacheKey(gamePath, option.key))?.let { return it }
        val bytes = try { download(option, option.url) } catch (_: JobPause) { null }
        if (option.thumb == null && bytes != null) optionCache.write(cacheKey(gamePath, option.key), bytes)
        return bytes
    }

    /**
     * Writes [option] into its file slot ([ArtSlot.fileSlot]: a grid into the 2D box) and
     * marks it picked there, so no fetch replaces it. Picking the slot's current one only marks it picked (no write).
     * The full image is downloaded ([fullImage]); the pick is marked before the write (a running job reads it) and a
     * failed write puts the previous pick back. False when the image could not be had or written.
     */
    override suspend fun pickOption(gamePath: String, option: ArtOption): Boolean = withContext(work) {
        val ref = host.libraryGames().firstOrNull { it.gamePath == gamePath } ?: return@withContext false
        pickLock.withLock {
            refreshSharing()
            val saved = store.get(gamePath)
            val slot = option.slot.fileSlot
            if (option.key == currentKeys(ref, saved)[slot]) {
                if (saved?.picks?.get(slot) != option.key) withContext(NonCancellable) { store.setPick(gamePath, slot, option.key) }
                return@withLock true
            }
            val bytes = fullImage(gamePath, option) ?: return@withLock false
            withContext(NonCancellable) {
                val previous = saved?.picks?.get(slot)
                store.setPick(gamePath, slot, option.key)
                val written = try {
                    writeOption(ref, bytes, option)
                } catch (t: Throwable) {
                    store.setPick(gamePath, slot, previous); throw t
                }
                if (!written) store.setPick(gamePath, slot, previous)
                written
            }
        }
    }

    /** Writes [option]'s image [bytes] into its file slot and shows it in the index; false when the write failed. */
    private suspend fun writeOption(ref: LibraryGameRef, bytes: ByteArray, option: ArtOption): Boolean {
        val before = if (ref.gamePath in sharing) engine.artOnDisk(ref, heroes = false) else null
        val art = engine.writePick(ref, option.slot.fileSlot, bytes, option) ?: return false
        host.applyArt(ref.gamePath, art)
        before?.let { refreshSharers(ref, it) }
        flushArt()
        return true
    }

    override val sgdbOn: Boolean get() = sgdbKeySet

    /** Those of [slots] whose art in use is [ref]'s extra folder's own file (never written or deleted by the app). */
    private suspend fun extraOwn(ref: LibraryGameRef, slots: Collection<ArtSlot>): Set<ArtSlot> {
        if (ref.android || ref.sourceId == GamePath.HOME) return emptySet()
        val disk = engine.artOnDisk(ref, heroes = false)
        return slots.filterTo(HashSet()) { slot -> ref.art.of(slot)?.let { FileRefs.unversioned(it) != disk.of(slot)?.let(FileRefs::unversioned) } == true }
    }

    private suspend fun game(gamePath: String): LibraryGameRef? = host.libraryGames().firstOrNull { it.gamePath == gamePath }

    override suspend fun kindsOn(gamePath: String): List<ArtSlot> = withContext(work) {
        val ex = engine.extras()
        // An Android app's box is most often its 2D one (ScreenScraper rarely has an app's 3D box), so always shown.
        val android = game(gamePath)?.android == true
        listOfNotNull(
            ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D.takeIf { android || ex.box2d },
            ArtSlot.WHEEL.takeIf { ex.wheel }, ArtSlot.MIX.takeIf { ex.mix }, ArtSlot.SQUARE.takeIf { sgdbOn && ex.square },
            ArtSlot.LANDSCAPE.takeIf { sgdbOn && ex.landscape }, ArtSlot.PORTRAIT.takeIf { sgdbOn && ex.portrait },
            ArtSlot.HERO.takeIf { sgdbOn && ex.hero },
        )
    }

    override suspend fun gameSources(gamePath: String): List<String> = withContext(work) {
        val ref = game(gamePath)
        val ss = engine.ss?.takeIf { ref != null && it.enabled && it.knows(ref) }
        listOfNotNull(SourceId.SGDB.takeIf { sgdbOn }, SourceId.SS.takeIf { ss != null })
    }

    /**
     * SteamGridDB's name match for a game with no saved SteamGridDB id: the strict tier ([Sgdb.match]) over one search,
     * the id found saved as an automatic match. An Android app has none to make: each fetch looks it up by its label.
     */
    override suspend fun quietMatch(gamePath: String): QuietMatch = withContext(work) {
        val sg = engine.sgdb?.takeIf { it.enabled } ?: return@withContext QuietMatch.NOT_NEEDED
        val infos = info ?: return@withContext QuietMatch.NOT_NEEDED
        val ref = game(gamePath)?.takeIf { sg.knows(it) } ?: return@withContext QuietMatch.NOT_NEEDED
        if (infos.match(ref).sgdbId != null) return@withContext QuietMatch.NOT_NEEDED
        val choices = sg.games(ref.name) ?: return@withContext QuietMatch.OFFLINE
        val games = choices.mapNotNull { c -> c.id.toIntOrNull()?.let { SgdbGame(it, c.name, c.verified, c.year) } }
        val hit = Sgdb.match(games, ref.name) ?: return@withContext QuietMatch.NOT_FOUND
        withContext(NonCancellable) {
            infos.updateMatch(ref) { it.found(SourceId.SGDB, hit.id.toString()) }
            // Any SteamGridDB list saved was asked without this game: the list is asked again.
            tryQuietly { store.forgetComplete(gamePath, SourceId.SGDB) }
        }
        QuietMatch.MATCHED
    }

    /** Forgets the SteamGridDB kinds [gamePath]'s game was remembered to have none of ([GameInfoStore.sgdbNone]). */
    private suspend fun forgetSgdbNone(gamePath: String) {
        val ref = game(gamePath) ?: return
        withContext(NonCancellable) { tryQuietly { info?.updateSgdbNone(ref, remove = ScrapeEngine.RIDE_ALONG.toSet()) } }
    }

    override suspend fun gameChoices(gamePath: String, source: String, name: String?, system: Int?): GameChoicesResult = withContext(work) {
        val ref = game(gamePath)?.takeIf { source in gameSources(gamePath) } ?: return@withContext GameChoicesResult(emptyList(), null)
        val m = info?.match(ref) ?: GameMatch()
        val current = when (source) { SourceId.SS -> m.ssId; SourceId.SGDB -> m.sgdbId; else -> null }
        val asked = name ?: ref.name
        val searched = if (source == SourceId.SS) system ?: ref.systemId() else null
        val choices = when (source) {
            SourceId.SS -> engine.ss?.games(ref, asked, searched)
            SourceId.SGDB -> engine.sgdb?.games(asked)
            else -> null
        }
        choices?.let { GameChoicesResult(it, current, system = searched) } ?: GameChoicesResult(emptyList(), current, offline = true, system = searched)
    }

    /**
     * Saves [choice] as picked, then the wide search runs again (its lookups by the picked id; ScreenScraper's answer
     * refreshes the game's info and miss as any fetch's does). That run's options in the order found (the sources'
     * own ranking) give each kind's top choice; a kind the user picked or deleted ([ArtOptionStore.pickedSlots]) keeps
     * its art, and a kind already showing its top choice is not written again. The refilled kinds are not marked
     * picked, so a later game pick refills them too. The picked source's options of other games leave the list once
     * the search brought the new game's.
     */
    override suspend fun pickGame(gamePath: String, choice: GameChoice): Boolean = withContext(work) {
        val infos = info ?: return@withContext false
        val ref = game(gamePath)?.takeIf { choice.source in gameSources(gamePath) } ?: return@withContext false
        if (!withContext(NonCancellable) { infos.updateMatch(ref) { it.picked(choice.source, choice.id, choice.system) } }) return@withContext false
        if (choice.source == SourceId.SS) infos.clearMiss(gamePath)
        if (choice.source == SourceId.SGDB) forgetSgdbNone(gamePath)
        // The source's lists were of the game before: until this search's answer, Change art asks it again. The other
        // sources' whole lists are of their own matches, which the pick leaves as they are: not asked again.
        store.forgetComplete(gamePath, choice.source)
        val listed = store.get(gamePath)?.complete.orEmpty()
        var found: List<ArtOption> = emptyList()
        fetchOne(gamePath, replaceExisting = false, wide = true, listed) { found = it }
        if (found.any { it.source == choice.source }) store.dropOtherGames(gamePath, choice.source, choice.id)
        val kinds = kindsOn(gamePath)
        pickLock.withLock {
            refreshSharing()
            val now = game(gamePath) ?: return@withLock
            val saved = store.get(gamePath)
            // In the sources' order, as one search's answers come: a source not asked again gives its saved list.
            val asked = found.mapTo(HashSet()) { it.source } + choice.source
            val options = if (found.isEmpty()) saved?.options.orEmpty() else engine.sources.flatMap { src ->
                (if (src.id in asked) found else saved?.options.orEmpty()).filter { it.source == src.id }
            }
            val current = currentKeys(now, saved)
            // An extra folder's own file stays in use over the home tree's, so writing there would change nothing shown.
            val kept = sharedPicked(gamePath) + extraOwn(now, kinds)
            for (kind in kinds) {
                if (kind in kept) continue
                for (o in options.filter { it.slot.fileSlot == kind }) {
                    if (o.key == current[kind]) break
                    val bytes = fullImage(gamePath, o) ?: continue
                    if (withContext(NonCancellable) { writeOption(game(gamePath) ?: now, bytes, o) }) break
                }
            }
        }
        true
    }

    /**
     * Deletes the game's file in [slot]'s file slot ([ScrapeEngine.deleteSlot]) and marks the slot
     * [ArtOptionStore.CLEARED] (before the delete: a running fetch reads it), so no fetch fills it until a pick. An
     * extra folder's game whose art in use is the folder's own file is left as it is.
     */
    override suspend fun deleteArt(gamePath: String, slot: ArtSlot): Boolean = withContext(work) {
        val ref = game(gamePath) ?: return@withContext false
        val file = slot.fileSlot
        pickLock.withLock {
            if (extraOwn(ref, setOf(file)).isNotEmpty()) return@withLock false
            refreshSharing()
            withContext(NonCancellable) {
                val before = if (gamePath in sharing) engine.artOnDisk(ref, heroes = false) else null
                val previous = store.get(gamePath)?.picks?.get(file)
                store.setPick(gamePath, file, ArtOptionStore.CLEARED)
                val art = try {
                    engine.deleteSlot(ref, file)
                } catch (t: Throwable) {
                    store.setPick(gamePath, file, previous); throw t
                }
                if (art == null) { store.setPick(gamePath, file, previous); return@withContext false }
                host.applyArt(gamePath, art)
                before?.let { refreshSharers(ref, it) }
                flushArt()
                true
            }
        }
    }

    /**
     * The picked file slots per game ([GameOptions.picks]): the library scan shows an extra folder game's picked slots
     * from its home console folder, where the pick is written.
     */
    suspend fun picks(): Map<String, Set<ArtSlot>> = withContext(work) { store.picks() }

    /**
     * The scan's one-time `grid/` move ([LegacyArtMove]) over [source], keeping this controller's written-art log in
     * step.
     */
    fun legacyArtMove(source: RomsSource): LegacyArtMove = LegacyArtMove(source, log, host)

    /**
     * Moves extra folder games' art and info from their home mirrors into their home console folders ([ExtraArtMove]),
     * for the extras in [listed] not done yet, of [games] (every indexed extra folder game, hidden, Unassigned and
     * coreless ones included), keeping this controller's written-art log, moved heroes and kept images in step. Each
     * file moves under the locks a pick, Delete, Reset and Optimize take, so those wait for one file at most; an art
     * fetch running or starting stops it (the next start goes on). True when any file moved or went: the index's refs
     * to them are stale.
     */
    suspend fun moveExtraArt(source: RomsSource, home: ContentRef, listed: Set<String>, games: List<LibraryGameRef>): Boolean = withContext(work) {
        moveLock.withLock {
            if (fetching()) return@withLock false
            val move = ExtraArtMove(
                source, log, movedHeroes, kept, host,
                locked = { block -> singleLock.withLock { pickLock.withLock { if (fetching()) false else { block(); true } } } },
                homeEpoch = { engine.diskWrites + singleRuns },
            )
            val moved = move.run(home, games, listed)
            if (moved) tryQuietly { info?.forgetCached() }
            moved
        }
    }

    /** One [moveExtraArt] at a time. */
    private val moveLock = Mutex()

    /**
     * The logged screenshots that are SteamGridDB heroes, and the hand-placed heroes the one-time move kept
     * ([MovedHeroes]), as home-relative file paths (`Roms/GB/.media/screenshot/Tetris.jpg`): the scan's
     * [ArtRefs.heroShot], as the engine's [LoggedArt.hero] reads them.
     */
    suspend fun heroShots(): Set<String> = withContext(work) {
        val logged = log.read { l ->
            l.entries.filterTo(HashSet()) { path ->
                val parts = path.split('/')
                parts.size >= 3 && parts[parts.size - 2] == ArtSlot.SCREENSHOT.folder && parts[parts.size - 3] == ".media" &&
                    l.origin(path)?.source == SourceId.SGDB
            }
        }
        logged + movedHeroes.all()
    }

    /** The bytes the Change art previews take. */
    suspend fun optionCacheSize(): Long = withContext(work) { optionCache.size() }

    /** Deletes every Change art preview (the links stay); returns the bytes freed. */
    suspend fun clearOptionCache(): Long = withContext(work) { optionCache.clear() }

    /** Why a run left its game waiting: the stopped sources' notes when every source stopped, else the pause reason. */
    private fun stopReason(end: ScrapeState): String? =
        if (end.pauseReason == ScrapeEngine.ALL_STOPPED && end.notes.isNotEmpty()) end.notes.values.joinToString(" · ") else end.pauseReason

    private suspend fun awaitJobItem(gamePath: String): FetchResult {
        val s = state.first { st -> st.phase != JobPhase.RUNNING || st.items.firstOrNull { it.gamePath == gamePath }?.status?.inFlightOrWaiting == false }
        val item = s.items.firstOrNull { it.gamePath == gamePath }
        return if (item == null || item.status.inFlightOrWaiting) FetchResult(ItemStatus.ERROR, stopReason(s) ?: "Stopped") else FetchResult(item.status, item.reason)
    }

    /** The build has SteamGridDB (its key rows on Account). */
    val sgdbAvailable: Boolean get() = engine.sgdb != null
    /** The user's SteamGridDB key is set (the source is on). */
    val sgdbKeySet: Boolean get() = !credentials.sgdbKey.isNullOrEmpty()

    /** Checks [key] with SteamGridDB and stores it only when the check answers OK; anything else leaves the old one. */
    suspend fun setSgdbKey(key: String): KeyResult = withContext(work) {
        val k = key.trim()
        val sgdb = engine.sgdb ?: return@withContext KeyResult.UNAVAILABLE
        if (k.isEmpty()) return@withContext KeyResult.BAD_KEY
        sgdb.check(k).also { if (it == KeyResult.OK) credentials.sgdbKey = k }
    }

    fun clearSgdbKey() { credentials.sgdbKey = null }

    suspend fun refreshQuota(): SsQuota? = withContext(work) {
        engine.ss?.quota()?.also { q -> _state.update { it.copy(quota = q) } }
    }

    /**
     * Stores the login, then validates it with `ssuserInfos`. A bad login clears it; offline puts back the login before
     * it; OK, unavailable and the app refused keep the new one.
     */
    suspend fun signIn(user: String, password: String): SignInResult = withContext(work) {
        val before = credentials.user to credentials.password
        credentials.user = user; credentials.password = password
        val result = engine.ss?.checkLogin() ?: SignInResult.UNAVAILABLE
        when (result) {
            SignInResult.OK -> _state.update { it.copy(quota = engine.ss?.lastQuota) }
            SignInResult.BAD_LOGIN -> { credentials.user = null; credentials.password = null }
            // Offline: nothing was checked, so the login before it comes back. ScreenScraper down or refusing the app
            // (not the user) keeps the new one: logging in again later would not check it either.
            SignInResult.OFFLINE -> { credentials.user = before.first; credentials.password = before.second }
            SignInResult.UNAVAILABLE, SignInResult.BUILD_REFUSED -> Unit
        }
        result
    }

    fun signOut() {
        credentials.user = null; credentials.password = null
        engine.ss?.forgetQuota()
        _state.update { it.copy(quota = null) }
    }

    /**
     * Deletes the logged art files of the games in scope ([tags] null = every logged file) of [kinds] (null = every kind:
     * typed art, game info and the app's legacy untyped mixes; else only those kinds' files, info never), one whose delete
     * failed staying logged and uncounted; removes the slot and `.media` folders that left empty, and, for Android's
     * scope or All, the Android games console's stored pictures of those kinds. An info file holding a picked match is
     * rewritten with only the picked ids instead of deleted, an Android game's too. Then re-reads what is left on disk
     * for every game whose art paths were touched (hidden games too), so hand-placed art stays in the index. Every
     * kind: the scope's Change art lists, picks and previews are forgotten (All: every preview); some kinds: only those
     * kinds' picks, so a fetch may fill them again. Refused while an art fetch runs (or winds down); an in-flight
     * [fetchGame] finishes first.
     */
    suspend fun resetArt(tags: Set<String>?, kinds: Set<ArtSlot>? = null): ResetResult = withContext(work) {
        val up = tags?.mapTo(HashSet()) { it.uppercase() }
        val files = kinds?.mapTo(HashSet()) { it.fileSlot }
        singleLock.withLock { pickLock.withLock {   // a pick going through finishes first
            // A job started after this check waits for [singleLock] before its run, so it never runs beside the deletes.
            if (haltLock.withLock { lock.withLock { job != null } }) return@withLock ResetResult(0, refused = true)
            val games = host.allLibraryGames().distinctBy { it.gamePath }
            refreshSharing(games)
            val scopeGames = up?.let { u -> games.filter { g -> g.tag.uppercase() in u } }
            // By console: exactly the art paths of its games (a folder shared with another console's games is not a scope).
            val scopePaths = scopeGames?.flatMapTo(HashSet(), ::artPaths)
            val info = engine.info
            // The logged info files whose game holds a picked match, or may (unreadable): rewritten after the deletes
            // (an unreadable one left as it is), never deleted.
            val keepInfo = if (files != null || info == null) emptyMap() else {
                val logged = log.read { it.entries.toHashSet() }
                // A mirror's info file not moved home yet is the one read, so it is kept the same way.
                (scopeGames ?: games).flatMap { g ->
                    listOfNotNull(ArtPaths.targetOrNull(g), ArtPaths.mirrorOrNull(g)).map { it.infoPath }.distinct()
                        .filter { it in logged && info.keptOnReset(g) }.map { it to g }
                }.toMap()
            }
            val (before, deleted) = log.edit { l ->
                val inScope = (if (scopePaths == null) l.entries.toList() else l.entries.filter { it in scopePaths })
                    .filter { it !in keepInfo && (files == null || loggedKind(it) in files) }
                val touched = inScope.toSet()
                // Each touched game's files before the deletes: tells the home tree's refs from an extra folder's own (refs
                // only: the hero flag would ask the log, whose lock this holds).
                val before = games.filter { g -> artPaths(g).any { it in touched } }.map { it to engine.artOnDisk(it, heroes = false) }
                val results = inScope.associateWith { engine.deleteArt(it) }
                // A file still there after a failed delete stays logged: still the app's, so a later Reset tries it again.
                l.remove(results.filterValues { it != ScrapeEngine.Deleted.FAILED }.keys)
                engine.removeEmptyArtDirs(inScope)
                before to results.count { it.value == ScrapeEngine.Deleted.DELETED }
            }
            info?.forgetCached()
            for (g in keepInfo.values.distinctBy { it.gamePath }) tryQuietly { info?.keepPickedOnly(g) }   // after the edit: a write logs its path
            // A SteamGridDB kind reset is asked for again, even of games SteamGridDB had none of it for (every kind's
            // Reset deletes or rewrites the info files, the memory with them).
            val noneKinds = kinds.orEmpty() intersect ScrapeEngine.RIDE_ALONG.toSet()
            if (info != null && noneKinds.isNotEmpty()) {
                val logged = log.read { it.entries.toHashSet() }
                for (g in scopeGames ?: games) {
                    if (ArtPaths.targetOrNull(g)?.infoPath in logged) tryQuietly { info.updateSgdbNone(g, remove = noneKinds) }
                }
            }
            // The Android games console's pictures and ids are its art store's, outside the log: Android's scope or All has them.
            val android = up == null || ANDROID_CONSOLE_TAG in up
            val androidGames = if (android) host.libraryGames().filter { it.android } else emptyList()
            val androidDeleted = when {
                !android -> 0
                files == null -> engine.deleteAndroidArt() + if (info == null) 0 else androidGames.count { g -> tryOrNull { info.resetAndroid(g) } == true }
                else -> engine.deleteAndroidArt(files, androidGames.map { it.fileName })
            }
            // An Android app's boxes and wheel are remembered as none too ([ScrapeEngine.androidWants]).
            val androidNone = kinds.orEmpty() intersect (ScrapeEngine.RIDE_ALONG + ScrapeEngine.ANDROID_SS_KINDS).toSet()
            if (info != null && androidNone.isNotEmpty()) for (g in androidGames) tryQuietly { info.updateSgdbNone(g, remove = androidNone) }
            // The scope's Change art lists, picks and previews go too; a failure there never fails the Reset. The Android
            // games are not in [games] (their art is outside the log): their picks would keep a fetch from storing again.
            tryQuietly {
                // A game sharing a scope game's files loses its picks too: the files they protected are gone.
                val paths = scopeGames?.flatMapTo(HashSet()) { g -> listOf(g.gamePath) + sharing[g.gamePath].orEmpty().map { it.gamePath } }
                    ?.also { p -> androidGames.mapTo(p) { it.gamePath } }
                if (files != null) store.forgetPicks(paths, files) else {
                    val keys = store.forget(paths)
                    if (up == null) optionCache.clear() else optionCache.remove(keys.flatMap { (g, ks) -> ks.map { cacheKey(g, it) } })
                }
            }
            for ((g, was) in before) host.applyArt(g.gamePath, ScrapeEngine.indexArt(g, was, engine.artOnDisk(g)))
            flushArt()   // one index write and one refresh for every game reset
            ResetResult(deleted + androidDeleted)
        } }
    }

    /**
     * What [resetArt] of every console would delete, per kind and in all ([ResetSizes]): the logged files still on disk
     * (the home tree and the extras' mirrors), and the library's Android games' pictures the app wrote.
     */
    suspend fun resetSizes(): ResetSizes = withContext(work) {
        val sizes = engine.fileSizes(log.read { it.entries.toList() })
        val kinds = HashMap<ArtSlot, Long>()
        for ((path, n) in sizes) loggedKind(path)?.let { kinds[it] = (kinds[it] ?: 0L) + n }
        var android = 0L
        for (g in host.libraryGames().filter { it.android }) for (slot in AndroidArtStore.STORED) {
            val n = engine.androidArtSize(g.fileName, slot)
            if (n > 0) { kinds[slot] = (kinds[slot] ?: 0L) + n; android += n }
        }
        ResetSizes(kinds, sizes.values.sum() + android)
    }

    /**
     * The images Optimize images converts ([ScrapeEngine.optimizeCandidates]): every picture of the kinds now written as
     * WebP ([OPTIMIZE_KINDS]) in the home tree that is not WebP yet, the app's or the user's, but those that would not
     * convert as they are ([OptimizeKept]). Besides each console's `.media`, the `.media` folders of the library's games
     * (subfolders, extras' mirrors) and of the logged files are looked in.
     */
    private suspend fun optimizeItems(): List<ScrapeEngine.OptimizeCandidate> {
        val dirs = LinkedHashSet<List<String>>()
        for (g in host.allLibraryGames()) if (!g.android) ArtPaths.targetOrNull(g)?.let { dirs += it.mediaSegments }
        log.read { l ->
            for (p in l.entries) if (loggedKind(p) in OPTIMIZE_KINDS) p.split('/').dropLast(2).takeIf { it.lastOrNull() == ".media" }?.let { dirs += it }
        }
        // Without lossless WebP a screenshot would only be made lossy ([ImageFitter.losslessWebp]).
        val kinds = if (engine.losslessWebp) OPTIMIZE_KINDS else OPTIMIZE_KINDS - ArtSlot.SCREENSHOT
        val all = engine.optimizeCandidates(kinds, dirs)
        return tryOrNull { kept.filter(all) } ?: all
    }

    /** What [optimizeArt] would convert now ([OptimizePlan]), sized as listed. */
    suspend fun optimizePlan(): OptimizePlan = withContext(work) {
        val items = optimizeItems()
        OptimizePlan(items.size, items.filter { !it.trim }.sumOf { it.bytes }, trims = items.count { it.trim })
    }

    /**
     * Optimize images: each of [optimizeItems] written again within its kind's cap and encoding when that is smaller
     * ([ScrapeEngine.optimizeFile], [ScrapeEngine.optimizeAndroid]), the index updated per converted file (as a pick
     * does) and the Android games console rebuilt once. [progress] after each image (and once at the start, with 0);
     * [stop] is asked before each image: the one under way finishes, whatever was done stays. Refused while an art fetch
     * runs. The locks a fetch, a pick and Reset take are held per image, so each of those waits for one image at most;
     * an art fetch started meanwhile ends the run (stopped) after the image under way, and the two never run together.
     */
    suspend fun optimizeArt(stop: () -> Boolean = { false }, progress: suspend (done: Int, total: Int) -> Unit = { _, _ -> }): OptimizeResult =
        withContext(work) {
            if (fetching()) return@withContext OptimizeResult(0, 0, refused = true)
            val items = optimizeItems()
            val games = if (items.all { it.appId != null }) emptyList() else host.allLibraryGames().distinctBy { it.gamePath }
            refreshSharing(games)
            // By name without its extension, any case: a converted `.jpeg` or `.PNG` is found as the `.webp` is.
            val byStem = HashMap<String, LibraryGameRef>()
            for (g in games) for (p in artPaths(g)) byStem.getOrPut(stemOf(p)) { g }
            var converted = 0; var saved = 0L; var skipped = 0; var apps = 0; var stopped = false
            val settled = ArrayList<ScrapeEngine.OptimizeCandidate>()
            progress(0, items.size)
            try {
                for ((i, item) in items.withIndex()) {
                    if (stop()) { stopped = true; break }
                    val r = singleLock.withLock { pickLock.withLock {
                        if (fetching()) null else withContext(NonCancellable) { optimizeOne(item, byStem[stemOf(item.path)]) }
                    } }
                    if (r == null) { stopped = true; break }
                    if (item.appId != null && r.outcome == ScrapeEngine.Optimized.CONVERTED) apps++
                    when (r.outcome) {
                        ScrapeEngine.Optimized.CONVERTED -> { converted++; saved += r.saved }
                        ScrapeEngine.Optimized.SKIPPED -> skipped++
                        ScrapeEngine.Optimized.KEPT -> Unit
                    }
                    if (r.settled) settled += item
                    r.keep?.let { settled += it }
                    progress(i + 1, items.size)
                }
            } finally {
                if (apps > 0) tryQuietly { engine.androidArtChanged() }
                if (settled.isNotEmpty()) tryQuietly { kept.add(settled) }
                flushArt()
            }
            OptimizeResult(converted, saved, skipped, stopped = stopped)
        }

    /** An art fetch job is live (or winding down). */
    private suspend fun fetching(): Boolean = haltLock.withLock { lock.withLock { job != null } }

    /** One image of [optimizeArt], the index of [g] (its game, when known) updated when it converted. */
    private suspend fun optimizeOne(item: ScrapeEngine.OptimizeCandidate, g: LibraryGameRef?): ScrapeEngine.OptimizedImage {
        val appId = item.appId
        if (appId != null) return engine.optimizeAndroid(appId, item.kind)
        val before = g?.let { engine.artOnDisk(it, heroes = false) }
        return engine.optimizeFile(item.path, item.kind).also { r ->
            if (r.outcome == ScrapeEngine.Optimized.CONVERTED && g != null && before != null) {
                tryQuietly { host.applyArt(g.gamePath, ScrapeEngine.indexArt(g, before, engine.artOnDisk(g))) }
                refreshSharers(g, before)
            }
        }
    }

    private fun stemOf(path: String): String = path.substringBeforeLast('.').lowercase()

    /**
     * The file slot of a logged home-relative path (`…/.media/<slot folder>/<name>`; the legacy `box2d/` is the 2D box,
     * a file right in `.media` the legacy untyped mix); null for the info file or any other.
     */
    private fun loggedKind(path: String): ArtSlot? {
        val parts = path.split('/')
        if (parts.size >= 2 && parts[parts.size - 2] == ".media") return ArtSlot.MIX
        if (parts.size < 3 || parts[parts.size - 3] != ".media") return null
        val folder = parts[parts.size - 2]
        if (folder == LEGACY_BOX2D_FOLDER) return ArtSlot.BOX_2D
        return ArtSlot.entries.firstOrNull { it.folder == folder }?.fileSlot
    }

    /**
     * Every path the app may have written for [g]: each typed slot (the 2D box, wheel and mix among them) in both
     * encodings, the 2D box's legacy `box2d/` files, the legacy untyped mix and the game info file; for an extra
     * folder's game, in its mirror too (files not moved home yet).
     */
    private fun artPaths(g: LibraryGameRef): List<String> {
        val t = ArtPaths.targetOrNull(g) ?: return emptyList()
        return listOfNotNull(t, ArtPaths.mirrorOrNull(g)?.takeIf { it != t }).flatMap { at ->
            ArtEncoding.entries.distinctBy { it.ext }.flatMap { e -> ArtSlot.entries.map { at.path(it, e) } + at.legacyBox2dPath(e) } + at.legacyMixPath + at.infoPath
        }
    }
}
