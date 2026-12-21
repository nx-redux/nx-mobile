package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.Sidecars
import com.nxredux.mobile.library.artRef
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.library.findDir
import com.nxredux.mobile.library.of
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.tryOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.TimeSource

/**
 * The per-game fetch flow: for each game, only the kinds it lacks (a box, a screenshot, and the optional extras of
 * [extras]: a 2D box, a wheel, the mix), asked of [sources] in order (each enabled one that knows the game, for the
 * slots it offers that are still missing); each kind from the first hit that downloads and fits ([ImageFitter]),
 * written typed under the home tree; then the art is reported. A source's [SourceStop] leaves it out for the rest of
 * the run (a note on the job) and the job goes on; a [JobPause] ("No connection", storage) pauses it. A game whose
 * sources have all stopped stays WAITING and the run ends PAUSED ([ALL_STOPPED]) so Resume retries it.
 *
 * An Android game ([LibraryGameRef.android]) has its own flow ([scrapeAndroid]): ScreenScraper looked up by label for
 * its `ss` screenshot, boxes and wheel, and SteamGridDB by label for the square, landscape, portrait and hero art (and a
 * wheel ScreenScraper lacks) it lacks, written only to [androidArt] (never the index or the written-art log), then
 * [onAndroidArt]. While Mix is on, its mix is built from its pictures ([makeAndroidMix]) and stored beside them.
 * Without [androidArt], or with neither source, Android games are skipped.
 */
class ScrapeEngine(
    private val http: ScraperHttp, internal val fitter: ImageFitter,
    internal val source: RomsSource, internal val home: ContentRef,
    /** Asked in this order (ScreenScraper first). */
    val sources: List<ArtSource>,
    private val onArt: suspend (gamePath: String, art: ArtRefs) -> Unit,
    /** Before each write: the home-relative path and where its image came from (the written-art log). */
    internal val onWritten: suspend (List<Pair<String, ArtOrigin?>>) -> Unit,
    internal val androidArt: AndroidArtStore? = null,
    internal val onAndroidArt: suspend () -> Unit = {},
    /** The written-art log: under Replace, only the app's own files of a higher box slot are removed. */
    internal val logged: LoggedArt = LoggedArt.NONE,
    /** The image downloads' retry waits ([download]); a test's virtual clock. */
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    /** Apps → Artwork → Settings' optional art, read at each game (a change applies from the next one). */
    internal val extras: () -> ArtExtras = { ArtExtras() },
    /** Decodes the mix's inputs and encodes it ([MixCompositor]); null = no mix is made. */
    internal val pixels: PixelCodec? = null,
    /** A mix that could not be made or saved (never a game's failure); no paths or URLs in the text. */
    internal val warn: (String) -> Unit = {},
    /**
     * Every candidate the sources offered for a game in the option slots ([OPTION_SLOTS]; ScreenScraper links and
     * thumbnails without their login), once per game, with [complete]: per source id, the kinds whose whole list it
     * answered with (every kind of ScreenScraper's one answer; each kind SteamGridDB answered for). The Change art list
     * keeps them as links.
     */
    internal val onOptions: suspend (gamePath: String, options: List<ArtOption>, complete: Map<String, Set<ArtSlot>>) -> Unit = { _, _, _ -> },
    /**
     * The file slots the user picked for this game ([ArtSlot.fileSlot]): no fetch (Replace existing included) writes,
     * replaces or removes a picked slot's file.
     */
    internal val picked: suspend (gamePath: String) -> Set<ArtSlot> = { emptySet() },
    /** Milliseconds on a monotonic clock: the pacing of [run]'s state emissions (a test's virtual clock). */
    private val clock: () -> Long = TimeSource.Monotonic.markNow().let { start -> { start.elapsedNow().inWholeMilliseconds } },
    /** The app-private files of the game info's miss list; null = no game info ([info]). */
    infoFiles: PrivateFiles? = null,
    /** Where [info]'s reads and writes run (Android: off the main thread). */
    infoWork: CoroutineContext = EmptyCoroutineContext,
) {
    companion object {
        const val NO_CONNECTION = "No connection"
        const val STORAGE = "Couldn't write to the library folder"
        /** A failure that is neither the connection nor the library folder (the index, the app's own files, memory). */
        const val FAILED = "Something went wrong"
        /** Every source that knows a waiting game has stopped for this run (Resume tries them again). */
        const val ALL_STOPPED = "Every art source stopped"
        const val NO_SOURCE = "No art source for its system"
        /** Skipped: the game has its art already ([ArtHave.complete]; without Replace existing art). */
        const val HAS_ART = "Has art"
        /** Done: a game lacking only its game info got it from ScreenScraper's info-only lookup. */
        const val INFO = "Info"
        /**
         * Error: ScreenScraper's answer to an info-only lookup could not be read: asked again by the next fetch, until
         * [GameInfoStore.UNREAD_TRIES] in a row make it a miss.
         */
        const val INFO_UNREAD = "Couldn't read ScreenScraper's answer"
        /** Done with landscape art standing in for the screenshot (no real one), or Partial without a screenshot. */
        const val NO_SCREENSHOT = "no screenshot"
        /** Partial: a screenshot but no box. */
        const val NO_BOX = "no box"
        /** Partial or Not found: Mix is on and no mix was downloaded or could be made (the game lacked only that). */
        const val NO_MIX = "no mix"
        /** The written-art log's source of a mix (made on the device, not downloaded). */
        const val MIX_ORIGIN = "device"
        /** A mix input larger than this is not read (the app's own art is far smaller). */
        internal const val MIX_INPUT_MAX = 32 * 1024 * 1024

        /**
         * A Done game's reason: the sources that wrote its files ([ArtSource.shortLabel], in the order they wrote),
         * then [NO_SCREENSHOT] when landscape art stands in for the screenshot; null when nothing names a source.
         */
        internal fun doneReason(writers: Collection<String>, standInOnly: Boolean): String? =
            listOfNotNull(writers.joinToString(", ").ifEmpty { null }, NO_SCREENSHOT.takeIf { standInOnly })
                .joinToString(" · ").ifEmpty { null }
        /** The hit kinds a box is written from (a grid is written as the 2D box, [fileSlot]). */
        private val BOX_SLOTS = setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.GRID)
        /** The 2D box's hit kinds, in the order they are tried: a 2D box, then a grid. */
        private val BOX_2D_SLOTS = listOf(ArtSlot.BOX_2D, ArtSlot.GRID)
        /** SteamGridDB's kinds an Android game is offered in Change art (its store has a slot for each). */
        internal val ANDROID_SGDB_SLOTS = setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO, ArtSlot.WHEEL)

        /**
         * SteamGridDB's kinds: fetched beside a game fetched anyway, and on their own for a game lacking only them
         * ([sgdbWants]); none is asked for in the status's count, though landscape art on file stands in for a screenshot
         * none of the sources had ([ArtHave]).
         */
        internal val RIDE_ALONG = listOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO)
        /**
         * An Android app's kinds from ScreenScraper's one lookup beside its screenshot ([androidWants]): the boxes, and
         * the wheel (else SteamGridDB's logos). Remembered per app as none, as SteamGridDB's kinds are
         * ([GameInfoStore.sgdbNone]), once no source asked had one.
         */
        internal val ANDROID_SS_KINDS = listOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL)
        /** The slots a mix is made from ([makeMix]); writing one of them makes the app's own mix again. */
        internal val MIX_INPUTS = setOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL)
        /** An image download without an answer is tried again once after this; a second miss pauses ([NO_CONNECTION]). */
        const val OFFLINE_RETRY_MS = 2_000L
        /** An image download answered 429 or 5xx is tried again once after this; a second one skips that image. */
        const val BUSY_RETRY_MS = 5_000L
        /**
         * [run] emits a status change at most this often while games finish without a request (a skip or a local mix):
         * each emission copies the whole job, so one per such game is quadratic in a large library. Before a source
         * call or a download the state is always emitted, so the game being fetched is shown while it waits.
         */
        const val EMIT_EVERY_MS = 150L
        /** The Android games' info files' cache keys, `android-info/<package>.json` (the files are [androidArt]'s). */
        const val ANDROID_INFO_DIR = "android-info"
        /** A package name, as the Android art store names its files. */
        private val PACKAGE = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*")
        /** The sources whose game ids a run saves ([GameMatch]). */
        private val MATCH_SOURCES = setOf(SourceId.SS, SourceId.SGDB)
        /**
         * The art to put in the index for [ref] once the engine has touched its folder: [after] (what the home tree
         * holds after the run), except where the index holds an extra folder's own `.media` file - a ref that is
         * neither the home tree's file [before] the run nor after it, whatever their modified-time
         * stamps ([artRef]) - which wins per slot as in the scan. A slot in [picked] (the user picked it for this game)
         * takes [after]'s ref over an extra folder's own file. [ArtRefs.heroShot] follows the screenshot ref chosen.
         */
        internal fun indexArt(ref: LibraryGameRef, before: ArtRefs, after: ArtRefs, picked: Set<ArtSlot> = emptySet()): ArtRefs {
            if (ref.android || ref.sourceId == GamePath.HOME) return after
            val c = ref.art
            fun file(r: String?) = r?.let(FileRefs::unversioned)
            fun pick(slot: ArtSlot, cur: String?, b: String?, a: String?) =
                if (slot !in picked && cur != null && file(cur) != file(b) && file(cur) != file(a)) cur else a
            val shot = pick(ArtSlot.SCREENSHOT, c.screenshot, before.screenshot, after.screenshot)
            return ArtRefs(
                boxart = pick(ArtSlot.BOX_3D, c.boxart, before.boxart, after.boxart), box2d = pick(ArtSlot.BOX_2D, c.box2d, before.box2d, after.box2d),
                screenshot = shot, wheel = pick(ArtSlot.WHEEL, c.wheel, before.wheel, after.wheel), mix = pick(ArtSlot.MIX, c.mix, before.mix, after.mix),
                square = pick(ArtSlot.SQUARE, c.square, before.square, after.square),
                landscape = pick(ArtSlot.LANDSCAPE, c.landscape, before.landscape, after.landscape),
                portrait = pick(ArtSlot.PORTRAIT, c.portrait, before.portrait, after.portrait),
                hero = pick(ArtSlot.HERO, c.hero, before.hero, after.hero),
                heroShot = if (shot == after.screenshot) after.heroShot else c.heroShot,
            )
        }

        /**
         * [indexArt] for [ref], a game whose art is the same files as another's that the engine just touched: [before]
         * the other game's (its home tree's files before), [mirror] [ref]'s own mirror's files now. A ref of [ref]'s
         * that is either of those is the home tree's (replaced by [after]); any other is its extra folder's own.
         */
        internal fun sharedIndexArt(ref: LibraryGameRef, before: ArtRefs, mirror: ArtRefs, after: ArtRefs, picked: Set<ArtSlot> = emptySet()): ArtRefs {
            fun file(r: String?) = r?.let(FileRefs::unversioned)
            fun was(slot: ArtSlot): String? {
                val cur = ref.art.of(slot)
                return if (cur != null && file(cur) == file(mirror.of(slot))) cur else before.of(slot)
            }
            val was = ArtRefs(
                boxart = was(ArtSlot.BOX_3D), box2d = was(ArtSlot.BOX_2D), screenshot = was(ArtSlot.SCREENSHOT), wheel = was(ArtSlot.WHEEL),
                mix = was(ArtSlot.MIX), square = was(ArtSlot.SQUARE), landscape = was(ArtSlot.LANDSCAPE), portrait = was(ArtSlot.PORTRAIT),
                hero = was(ArtSlot.HERO),
            )
            return indexArt(ref, was, after, picked)
        }

        /** True when [this] already holds a file that counts for [slot] during browse fetching. */
        internal fun ArtRefs.hasBrowseSlot(slot: ArtSlot): Boolean = when (slot) {
            ArtSlot.SCREENSHOT -> screenshot != null && !heroShot
            ArtSlot.HERO -> hero != null || (screenshot != null && heroShot)
            else -> of(slot) != null
        }
    }

    /** Result of a layout-scoped browse fetch ([scrapeBrowse]). */
    data class BrowseScrapeResult(
        /** True when at least one source was asked or a file was written; false when already satisfied. */
        val ran: Boolean,
        /** ScreenScraper's stop note if it stopped during this call. */
        val ssStop: String? = null,
        /** ScreenScraper's latest quota reading if available. */
        val quota: SsQuota? = null,
        /** True when the fetch was cut short by no connection. */
        val offline: Boolean = false,
    )

    /** True when [chain] still has a fetchable slot missing from [art] before any already-present slot in [chain]. */
    internal fun chainNeedsFetch(
        art: ArtRefs, chain: ArtChain, known: List<ArtSource>, picks: Set<ArtSlot> = emptySet(), sgdbNone: Set<ArtSlot> = emptySet(),
    ): Boolean {
        if (chain.satisfiedBy.any { art.hasBrowseSlot(it) }) return false
        for (slot in chain.slots) {
            if (art.hasBrowseSlot(slot)) return false
            if (slot.fileSlot in picks) continue
            if (slot in RIDE_ALONG && slot in sgdbNone) continue
            if (known.any { slot in it.slots }) return true
        }
        return false
    }

    /** True when any chain in [chains] still needs fetching for [ref]. */
    internal fun wantsBrowseArt(
        ref: LibraryGameRef, chains: List<ArtChain>, picks: Set<ArtSlot> = emptySet(), sgdbNone: Set<ArtSlot> = emptySet(),
    ): Boolean {
        if (ref.android || chains.isEmpty()) return false
        val known = sourcesFor(ref)
        if (known.isEmpty()) return false
        return chains.any { chainNeedsFetch(ref.art, it, known, picks, sgdbNone) }
    }

    /**
     * Layout-scoped single-game browse fetch: walks each [ArtChain] in [chains] in priority order, trying only the
     * highest-priority missing slot first and falling back down the chain only when unavailable. Stops a chain as soon
     * as one slot is already present or written, never downloading unrelated kinds. ScreenScraper's `oneAnswer` reply
     * is cached within this call (0 extra API calls on fallback) and its game info is saved alongside the art.
     */
    internal suspend fun scrapeBrowse(ref: LibraryGameRef, chains: List<ArtChain>): BrowseScrapeResult {
        if (ref.android || chains.isEmpty()) return BrowseScrapeResult(ran = false)
        val known = sourcesFor(ref)
        if (known.isEmpty()) return BrowseScrapeResult(ran = false)
        val target = ArtPaths.targetOrNull(ref) ?: return BrowseScrapeResult(ran = false)
        val ls = disk.Listings()
        val before = disk.artOnDisk(ref, target, ls)
        val initialArt = indexArt(ref, before, before)
        val picksAtStart = picked(ref.gamePath)
        var picks = picksAtStart
        val wantsAnyRide = chains.any { c -> c.slots.any { it in RIDE_ALONG } }
        val sgdbNone = if (wantsAnyRide) info?.sgdbNone(ref).orEmpty() else emptySet()
        if (chains.none { chainNeedsFetch(initialArt, it, known, picks, sgdbNone) }) {
            return BrowseScrapeResult(ran = false)
        }

        val stopped = HashSet<String>()
        var ssStop: String? = null
        var offline = false
        var storageFailed = false
        var attempted = false
        var askedAny = false
        val wrote = HashSet<ArtSlot>()
        val ids = LinkedHashMap<String, String>()
        val sgAnswered = HashSet<ArtSlot>()
        val sgHad = HashSet<ArtSlot>()
        val complete = HashMap<String, MutableSet<ArtSlot>>()
        val options = ArrayList<ArtOption>()
        var artInfo: InfoResult? = null
        var matched: LibraryGameRef? = null
        var ssHits: List<ArtHit>? = null
        val otherHits = HashMap<Pair<String, ArtSlot>, List<ArtHit>>()

        fun hasNow(slot: ArtSlot): Boolean = slot.fileSlot in wrote || initialArt.hasBrowseSlot(slot)

        suspend fun askSlot(src: ArtSource, slot: ArtSlot): List<ArtHit> {
            if (src is ScreenScraperSource) {
                val cached = ssHits
                if (cached != null) return cached.filter { it.slot.fileSlot == slot.fileSlot }
                askedAny = true
                val r = matched ?: withMatch(ref).also { matched = it }
                val allSlots = src.slots
                val (hits, infoResult) = src.findWithInfo(r, allSlots)
                infoResult?.let { if (artInfo !is InfoResult.Found) artInfo = it }
                if (infoResult != null && infoResult !is InfoResult.Failed) {
                    complete.getOrPut(src.id) { HashSet() } += allSlots
                }
                noteIds(hits, ids)
                recordOptions(hits, options)
                ssHits = hits
                return hits.filter { it.slot.fileSlot == slot.fileSlot }
            }
            val key = src.id to slot
            otherHits[key]?.let { return it }
            askedAny = true
            val r = matched ?: withMatch(ref).also { matched = it }
            val a = src.findAnswered(r, setOf(slot))
            if (src.id == SourceId.SGDB) {
                a.answered.filterTo(sgAnswered) { it in RIDE_ALONG }
                a.hits.mapNotNullTo(sgHad) { h -> h.slot.takeIf { it in RIDE_ALONG } }
            }
            complete.getOrPut(src.id) { HashSet() } += a.answered intersect setOf(slot)
            noteIds(a.hits, ids)
            recordOptions(a.hits, options)
            val matching = a.hits.filter { it.slot.fileSlot == slot.fileSlot }
            otherHits[key] = matching
            return matching
        }

        suspend fun writeFirst(hits: List<ArtHit>): Boolean {
            for (hit in hits) {
                val nowPicks = picked(ref.gamePath)
                picks = nowPicks
                if (hit.slot.fileSlot in nowPicks) return false
                val image = hit.bytes?.takeIf { it.isNotEmpty() } ?: download(hit.url) ?: continue
                val fitted = fitFor(hit.slot, image) ?: continue
                attempted = true
                val written = pickWrites.withLock {
                    if (hit.slot.fileSlot in picked(ref.gamePath)) return false
                    disk.writeSlot(target, hit.slot, fitted, hit.origin, replace = false, ls)
                }
                if (written) {
                    wrote += hit.slot.fileSlot
                    return true
                }
                storageFailed = true
                return false
            }
            return false
        }

        try {
            for (chain in chains) {
                if (storageFailed) break
                if (chain.satisfiedBy.any(::hasNow)) continue
                for (slot in chain.slots) {
                    if (storageFailed) break
                    if (hasNow(slot)) break
                    picks = picked(ref.gamePath)
                    if (slot.fileSlot in picks) continue
                    if (slot in RIDE_ALONG && slot in sgdbNone) continue
                    var filled = false
                    for (src in known) {
                        if (storageFailed || slot !in src.slots || src.id in stopped) continue
                        val hits = try {
                            askSlot(src, slot)
                        } catch (e: SourceStop) {
                            stopped += src.id
                            if (src is ScreenScraperSource) ssStop = e.note
                            continue
                        }
                        if (hits.isNotEmpty() && writeFirst(hits)) {
                            filled = true
                            break
                        }
                    }
                    if (filled) break
                }
            }
        } catch (_: JobPause) {
            offline = true
        }

        saveIds(ref, ids)
        rememberSgdbAnswer(ref, sgAnswered, sgHad)
        artInfo?.let { keepInfo(ref, it) }
        val lists = complete.filterValues { it.isNotEmpty() }
        if (options.isNotEmpty() || lists.isNotEmpty()) withContext(NonCancellable) { onOptions(ref.gamePath, options, lists) }
        if (attempted) withContext(NonCancellable) {
            pickWrites.withLock {
                val now = picked(ref.gamePath)
                val art = indexArt(ref, before, disk.artOnDisk(ref, target, if (now != picksAtStart) disk.Listings() else ls), picked = now - picksAtStart)
                onArt(ref.gamePath, art)
            }
            onSharedArt(ref, before)
        }
        return BrowseScrapeResult(ran = attempted || askedAny, ssStop = ssStop, quota = ss?.lastQuota, offline = offline)
    }

    private val infoTarget = InfoFiles()
    /**
     * Game info beside each game's art (`.media/info/<name>.json`; an Android game's in [androidArt]), or null without
     * [infoFiles].
     */
    val info: GameInfoStore? = infoFiles?.let { GameInfoStore(infoTarget, it, infoWork) }

    /** ScreenScraper among [sources] (its account calls and the Android games' lookup), or null. */
    val ss: ScreenScraperSource? = sources.firstNotNullOfOrNull { it as? ScreenScraperSource }

    /** SteamGridDB among [sources] (its key check on save), or null. */
    val sgdb: SteamGridDbSource? = sources.firstNotNullOfOrNull { it as? SteamGridDbSource }

    /** SteamGridDB among [sources] as a source (the Android games' lookup by label), or null. */
    internal val sgdbSource: ArtSource? = sources.firstOrNull { it.id == SourceId.SGDB }

    /**
     * SteamGridDB for the Android games: on, with an art store, and one of its kinds ([RIDE_ALONG]) or the wheel (its
     * logos) switched on, as nothing else is fetched from it outside Change art. [SteamGridDbSource.knows] leaves Android
     * out: its ROM systems do not apply to an app.
     */
    private fun androidSgdb(): ArtSource? = sgdbSource?.takeIf { sg ->
        val ex = extras()
        sg.enabled && androidArt != null && (RIDE_ALONG.any { ex.fetches(it) && it in sg.slots } || (ex.wheel && ArtSlot.WHEEL in sg.slots))
    }

    /**
     * The enabled sources that know [ref] (an Unassigned game, with no tag, or an excluded tag: none; an Android game:
     * ScreenScraper and SteamGridDB ([androidSgdb]), with an art store). Every fetch path asks this, so no source ever
     * sees an Unassigned game.
     */
    fun sourcesFor(ref: LibraryGameRef): List<ArtSource> = when {
        ref.android -> if (androidArt == null) emptyList() else listOfNotNull(ss?.takeIf { it.enabled }, androidSgdb())
        ref.tag.isBlank() -> emptyList()
        ref.tag.trim().uppercase() in ScraperSystems.EXCLUDED_TAGS -> emptyList()
        else -> sources.filter { it.enabled && it.knows(ref) }
    }

    /**
     * The SteamGridDB kinds ([RIDE_ALONG]) [ref] lacks that a fetch would ask SteamGridDB for: switched on
     * ([ArtExtras.fetches]), offered by an enabled SteamGridDB that knows the game (an Android app: with an art store),
     * with no file in the index (a hand-placed one or an extra folder's own counts; an Android app's stored picture), not
     * picked or deleted by the user ([picks]) and not remembered as one SteamGridDB has none of ([none],
     * [GameInfoStore.sgdbNone]).
     */
    internal fun sgdbWants(ref: LibraryGameRef, none: Set<ArtSlot> = emptySet(), picks: Set<ArtSlot> = emptySet()): Set<ArtSlot> {
        val sg = sourcesFor(ref).firstOrNull { it.id == SourceId.SGDB } ?: return emptySet()
        val ex = extras()
        return RIDE_ALONG.filterTo(HashSet()) { k -> ex.fetches(k) && k in sg.slots && ref.art.of(k) == null && k !in picks && k !in none }
    }

    /** [sgdbWants] with the user's picks and the memory in [ref]'s info file, both read only when it lacks a kind. */
    private suspend fun sgdbLacks(ref: LibraryGameRef): Set<ArtSlot> {
        if (sgdbWants(ref).isEmpty()) return emptySet()
        return sgdbWants(ref, info?.sgdbNone(ref) ?: emptySet(), picked(ref.gamePath))
    }

    /**
     * Runs items from the first WAITING one; emits state via [update] ([EMIT_EVERY_MS]: an item's change may be shown
     * with a later one); returns the final state, which is emitted too. Without [replace], a
     * game that has art by its turn ([ArtHave.complete]; art appeared since it was queued) is skipped. The sources
     * named in [ScrapeState.notes] of [start] stay stopped (a chained run of the same job); a new job or Resume clears
     * them. [startSources] false: the sources' [ArtSource.startJob] is not called (a single-game fetch while a job runs
     * on the same sources must not reset that job's per-run state). [wide] (a single-game Change art fetch): the has-art
     * skips are bypassed and every known source is also asked for its other option kinds (in the usual flow's call to
     * it, or after the usual flow for a source it did not ask), only to report the options ([onOptions]); with
     * [listed] (per source id, the kinds whose list the game has whole), a source is not asked for those again, and
     * one with [ArtSource.oneAnswer] not at all once each kind it would be asked is listed. The usual flow still writes
     * the slots the game lacks; the wide pass writes nothing, and a source stopping there never changes the game's
     * status. Without [wide], a source with [ArtSource.oneAnswer] asked for some kinds is asked for every option kind in
     * the same call (no extra request), so the game's list of each is whole. [found]: each game's options so far,
     * each time a source's answer adds some (the art panel's tiles while the run goes on; nothing is saved by it,
     * [onOptions] still reports the game's list once at its end).
     * A looked-up game's info is what its art answer carries. [retryMisses] (Fetch all, Replace): a game's
     * remembered info miss is forgotten before its lookup, so the top screen asks again when this answer brings none;
     * otherwise a miss stays until an answer brings info. [details] (Fetch missing details): a game that has its art but
     * lacks its info ([lacksInfo]) gets one info-only lookup ([lookupInfoOnly]); so does one whose art fetch never asked
     * ScreenScraper (SteamGridDB's kinds alone). A game whose art lookup asked ScreenScraper keeps that answer's info.
     */
    suspend fun run(
        start: ScrapeState, games: (String) -> LibraryGameRef?, replace: Boolean = false, startSources: Boolean = true,
        wide: Boolean = false, listed: Map<String, Set<ArtSlot>> = emptyMap(), retryMisses: Boolean = false, details: Boolean = false,
        found: suspend (gamePath: String, options: List<ArtOption>) -> Unit = { _, _ -> },
        update: suspend (ScrapeState) -> Unit,
    ): ScrapeState {
        var s = start.inFlightToWaiting().copy(phase = JobPhase.RUNNING, pauseReason = null)
        // The items change here; [s.items] is only brought up to date when the state is emitted.
        val items = ArrayList(s.items)
        val stopped = HashSet(s.notes.keys)
        fun quota() = ss?.lastQuota ?: s.quota
        var unshown = false
        var shownAt = 0L
        suspend fun current(): ScrapeState = s.copy(items = items.toList(), quota = quota()).also { s = it }
        suspend fun show() { update(current()); unshown = false; shownAt = clock() }
        val flush: suspend () -> Unit = { if (unshown) show() }
        suspend fun set(i: Int, status: ItemStatus, reason: String? = null) {
            items[i] = items[i].copy(status = status, reason = reason)
            unshown = true
            if (clock() - shownAt >= EMIT_EVERY_MS) show()
        }
        val stop: (ArtSource, SourceStop) -> Unit = { src, e -> stopped += src.id; s = s.copy(notes = s.notes + (src.id to e.note)); unshown = true }
        var blocked = false
        val listings = disk.Listings()
        try {
            show()
            if (startSources) for (src in sources) if (src.enabled && src.id !in stopped) try { src.startJob() } catch (e: SourceStop) { stop(src, e) }
            for (i in items.indices) {
                if (items[i].status != ItemStatus.WAITING) continue
                val ref = games(items[i].gamePath)
                if (ref == null) { set(i, ItemStatus.SKIPPED, "Not in the library"); continue }
                // An Android game lacking only its mix is made one from its stored pictures (no request), ScreenScraper
                // stopped, or not there at all.
                if (ref.android && androidArt != null && !replace && !wide && androidMixOnly(ref) && sgdbLacks(ref).isEmpty() && androidLacks(ref).isEmpty()) {
                    if (ensureAndroidMix(ref)) set(i, ItemStatus.DONE) else set(i, ItemStatus.NOT_FOUND, NO_MIX)
                    continue
                }
                val known = sourcesFor(ref)
                if (known.isEmpty()) { set(i, ItemStatus.SKIPPED, NO_SOURCE); continue }
                if (hasArt(ref) && !replace && !wide) {
                    val ss = ss
                    if (!details || ss == null || !lacksInfo(ref)) { set(i, ItemStatus.SKIPPED, HAS_ART); continue }
                    if (ss.id in stopped) { blocked = true; continue }
                    set(i, ItemStatus.SEARCHING)
                    val r = lookupInfoOnly(ss, ref, stop, flush)
                    if (r == null) { blocked = true; set(i, ItemStatus.WAITING); continue }
                    set(i, r.first, r.second)
                    continue
                }
                // A game lacking only its mix, with no source that has mixes, is made one from its files on disk (no
                // request); one ScreenScraper would be asked waits while it is stopped, as any other.
                if (known.all { it.id in stopped } && !(mixOnlyLocal(ref, known) && !replace)) { blocked = true; continue }
                set(i, ItemStatus.SEARCHING)
                if (retryMisses) info?.let { store -> infoTarget.path(ref)?.let { store.clearMiss(ref.gamePath) } }
                val downloading: suspend () -> Unit = { set(i, ItemStatus.DOWNLOADING) }
                var artInfo: InfoResult? = null
                val onInfo: (InfoResult) -> Unit = { if (artInfo !is InfoResult.Found) artInfo = it }
                val lists = if (wide) listed else emptyMap()
                val result = if (ref.android) scrapeAndroid(ref, stopped, replace, wide, lists, downloading, stop, found, flush) else scrape(ref, known, stopped, replace, wide, lists, listings, downloading, stop, found, flush, onInfo)
                if (result == null) { blocked = true; set(i, ItemStatus.WAITING); continue }   // every source stopped: Resume retries it
                artInfo?.let { keepInfo(ref, it) }
                val ss = ss
                // ScreenScraper was not asked for its art (SteamGridDB's kinds alone): its info is looked up on its own.
                val infoAfter = if (details && !replace && !wide && artInfo == null && ss != null && ss.id !in stopped && lacksInfo(ref)) {
                    lookupInfoOnly(ss, ref, stop, flush)
                } else null
                val (status, reason) = if (result.first == ItemStatus.SKIPPED && infoAfter != null) infoAfter else result
                set(i, status, reason)
            }
            s = current().copy(phase = if (blocked) JobPhase.PAUSED else JobPhase.DONE, pauseReason = if (blocked) ALL_STOPPED else null)
        } catch (p: JobPause) {
            s = current().inFlightToWaiting().copy(phase = JobPhase.PAUSED, pauseReason = p.reason)
        } catch (e: Throwable) {
            // Cancelled, or a host failure: a game finished within the last emit interval is still unshown. Emitted, or
            // Resume would fetch it again; a failure of the emission itself leaves the one already thrown.
            if (unshown) withContext(NonCancellable) {
                try { update(current().inFlightToWaiting()) } catch (_: Throwable) {}
            }
            throw e
        } finally {
            if (startSources) withContext(NonCancellable) { for (src in sources) src.endJob() }
        }
        update(s)
        return s
    }

    /**
     * ScreenScraper could fill [ref]'s game info: an info store with a place for its file, and an enabled ScreenScraper
     * that knows the game ([sourcesFor]). Never an Android game: ScreenScraper's lookup by label brings no info.
     */
    fun infoAskable(ref: LibraryGameRef): Boolean {
        if (ref.android || info == null || infoTarget.path(ref) == null) return false
        val ss = ss ?: return false
        return ss in sourcesFor(ref)
    }

    /** [infoAskable], with no info stored and no remembered miss (both read through the store's cache). */
    private suspend fun lacksInfo(ref: LibraryGameRef): Boolean {
        val store = info ?: return false
        return infoAskable(ref) && store.read(ref)?.hasFacts != true && !store.isMiss(ref.gamePath)
    }

    /**
     * One info-only lookup of [ref] ([ScreenScraperSource.infoWithHits]: no media download), kept as an art lookup's
     * info is ([keepInfo]): DONE ([INFO]) when found, NOT_FOUND for a miss, ERROR ([INFO_UNREAD]) for an answer that
     * could not be read; null when ScreenScraper stopped ([stop]). An answer read gives the game's whole ScreenScraper
     * list ([onOptions]), as an art lookup's does. A [JobPause] is thrown on, as for art.
     */
    private suspend fun lookupInfoOnly(
        ss: ScreenScraperSource, ref: LibraryGameRef, stop: (ArtSource, SourceStop) -> Unit, flush: suspend () -> Unit,
    ): Pair<ItemStatus, String?>? {
        flush()
        val (r, hits) = try { ss.infoWithHits(withMatch(ref)) } catch (e: SourceStop) { stop(ss, e); return null }
        keepInfo(ref, r)
        if (r !is InfoResult.Failed) {
            val options = ArrayList<ArtOption>()
            recordOptions(hits, options)
            withContext(NonCancellable) { onOptions(ref.gamePath, options, mapOf(ss.id to ss.slots)) }
        }
        return when (r) {
            is InfoResult.Found -> ItemStatus.DONE to INFO
            InfoResult.Missing -> ItemStatus.NOT_FOUND to null
            InfoResult.Failed -> ItemStatus.ERROR to INFO_UNREAD
        }
    }

    /** Stores [ref]'s game info from its art lookup's answer: found info is written, a plain not-found remembered as a miss. */
    private suspend fun keepInfo(ref: LibraryGameRef, r: InfoResult) {
        val store = info ?: return
        val ss = ss ?: return
        infoTarget.path(ref) ?: return
        when (r) {
            is InfoResult.Found -> { store.writeFacts(ref, r.info, r.ssId, ss.now()); store.clearMiss(ref.gamePath) }
            InfoResult.Missing -> store.markMiss(ref.gamePath)
            InfoResult.Failed -> store.noteUnread(ref.gamePath)
        }
    }

    /**
     * Remembers the SteamGridDB kinds of [ref] it [answered] for (a stop or a pause before its answer is not): one it
     * has none of is not asked for again until Search again or a Reset; one it [had] is no longer remembered as none.
     */
    internal suspend fun rememberSgdbAnswer(ref: LibraryGameRef, answered: Set<ArtSlot>, had: Set<ArtSlot>) {
        if (answered.isEmpty()) return
        val store = info ?: return
        if (infoTarget.path(ref) == null) return
        withContext(NonCancellable) { store.updateSgdbNone(ref, add = answered - had, remove = answered intersect had) }
    }

    /** The first game id each of [MATCH_SOURCES] answered with in [hits], into [ids] (one already there stays). */
    internal fun noteIds(hits: List<ArtHit>, ids: MutableMap<String, String>) {
        for (h in hits) {
            val id = h.origin.gameId ?: continue
            if (h.origin.source in MATCH_SOURCES && h.origin.source !in ids) ids[h.origin.source] = id
        }
    }

    /** Saves [ids] (by source) as [ref]'s automatic match, never over a picked one; whatever the info setting. */
    internal suspend fun saveIds(ref: LibraryGameRef, ids: Map<String, String>) {
        val store = info ?: return
        if (ids.isEmpty()) return
        withContext(NonCancellable) { store.updateMatch(ref) { m -> ids.entries.fold(m) { acc, (src, id) -> acc.found(src, id) } } }
    }

    /** [ref] with its saved match, as the sources are given it. */
    internal suspend fun withMatch(ref: LibraryGameRef): LibraryGameRef = info?.match(ref)?.let { ref.copy(match = it) } ?: ref

    /** What a Reset delete did: [DELETED], the file was not there ([ABSENT]), or it is still there ([FAILED]). */
    enum class Deleted { DELETED, ABSENT, FAILED }

    /** [ArtDisk.deleteArt]. */
    suspend fun deleteArt(path: String): Deleted = disk.deleteArt(path)

    /** [ArtDisk.fileSizes]. */
    suspend fun fileSizes(paths: Collection<String>): Map<String, Long> = disk.fileSizes(paths)

    /**
     * A picture Optimize images may convert: the home-relative [path] of a [kind] file, its [bytes] and [modified] time
     * as listed; [appId] for an Android game's picture (converted through its store). [trim]: a Mix already in WebP,
     * looked at only for its clear sides ([MixCompositor.trimClear]).
     */
    data class OptimizeCandidate(
        val path: String, val kind: ArtSlot, val bytes: Long, val modified: Long?, val appId: String? = null, val trim: Boolean = false,
    )

    enum class Optimized { CONVERTED, KEPT, SKIPPED }

    /**
     * What [optimizeFile] or [optimizeAndroid] did with one image; [saved] bytes when [Optimized.CONVERTED]. [settled]:
     * the file as it is will never convert (it would not get smaller, cannot be decoded, or its new name is taken), so
     * it is not looked at again until it changes; a failed read or write is not settled. [keep]: the file as written,
     * already as Optimize images would leave it (a trimmed Mix), so it isn't looked at again.
     */
    class OptimizedImage(
        val outcome: Optimized, val saved: Long = 0L, val settled: Boolean = outcome == Optimized.KEPT, val keep: OptimizeCandidate? = null,
    )

    /** The fitter keeps every pixel of a lossless WebP ([ImageFitter.losslessWebp]). */
    val losslessWebp: Boolean get() = fitter.losslessWebp

    /** [ArtDisk.removeEmptyArtDirs]. */
    suspend fun removeEmptyArtDirs(paths: Collection<String>) = disk.removeEmptyArtDirs(paths)

    /**
     * The info files in [ref]'s art target, through a fresh [ArtDisk.Listings] per call as [artOnDisk]: a write never bumps
     * [ArtDisk.diskGeneration], so a running job's listings (art folders only) are not dropped for each game's info.
     */
    private inner class InfoFiles : GameInfoFiles {
        private fun target(ref: LibraryGameRef): ArtTarget? =
            if (ref.android) null else ArtPaths.targetOrNull(ref)

        /** An Android game's cache key, by its package (the app id before `/`); its file is [androidArt]'s. */
        private fun androidPath(ref: LibraryGameRef): String? =
            ref.fileName.substringBefore('/').takeIf { PACKAGE.matches(it) }?.let { "$ANDROID_INFO_DIR/$it.json" }

        override fun path(ref: LibraryGameRef): String? = if (ref.android) androidPath(ref) else target(ref)?.infoPath

        // Not guarded: a file there but unreadable must throw, never read as absent ([GameInfoFiles.read]).
        override suspend fun read(ref: LibraryGameRef): String? {
            if (ref.android) return androidPath(ref)?.let { androidArt?.readInfo(ref.fileName) }
            val t = target(ref) ?: return null
            // An extra folder's game's info not moved home yet is still its mirror's.
            for (at in listOfNotNull(t, ArtPaths.mirrorOrNull(ref)?.takeIf { it != t })) {
                val dir = disk.Listings().dir(at.infoSegments) ?: continue
                val file = source.child(dir, at.infoName)?.takeIf { !it.isDirectory } ?: continue
                return source.readText(file.ref) ?: throw IllegalStateException("info file unreadable")
            }
            return null
        }

        override suspend fun write(ref: LibraryGameRef, text: String): Boolean = guard {
            if (ref.android) {
                val store = androidArt ?: return@guard false
                return@guard androidPath(ref) != null && store.writeInfo(ref.fileName, text)
            }
            val t = target(ref) ?: return@guard false
            val dir = disk.Listings().ensure(t.infoSegments) ?: return@guard false
            onWritten(listOf(t.infoPath to null))
            source.writeText(dir, t.infoName, text)
        } == true

        override suspend fun deleteAndroid(ref: LibraryGameRef): Boolean {
            if (!ref.android || androidPath(ref) == null) return false
            return androidArt?.deleteInfo(ref.fileName) == true
        }
    }

    /**
     * [ref]'s typed art files in the home tree (an extra's: its home console folder's, then its mirror's) as they are,
     * read as the scanner reads them; null when absent (after a Reset). An extra's own `.media` is not read here:
     * [indexArt] keeps the index's refs to it. [heroes] false: [ArtRefs.heroShot] is not looked up in the written-art
     * log (a caller holding the log's lock, Reset's before pass, whose refs are only compared).
     */
    suspend fun artOnDisk(ref: LibraryGameRef, heroes: Boolean = true): ArtRefs =
        ArtPaths.targetOrNull(ref)?.let { disk.artOnDisk(ref, it, disk.Listings(), heroes) } ?: ArtRefs()

    /** An extra folder's game's files still in its home mirror ([ArtPaths.mirrorOrNull]); none for a home game. */
    internal suspend fun mirrorOnDisk(ref: LibraryGameRef): ArtRefs =
        ArtPaths.mirrorOrNull(ref)?.takeIf { it != ArtPaths.targetOrNull(ref) }?.let { disk.artOnDisk(it, disk.Listings(), heroes = false) } ?: ArtRefs()

    /**
     * Called after a fetch reported [ref]'s art ([onArt]), with [ref]'s home tree art before the fetch's writes: the
     * controller refreshes the other games whose art is the same files.
     */
    internal var onSharedArt: suspend (ref: LibraryGameRef, before: ArtRefs) -> Unit = { _, _ -> }

    /**
     * Held by a run's write into a pick slot (with its pick check right before it) and its index update, and by a
     * pick's write ([writePick]): a pick made while the game is fetched lands either before the run's check (the run
     * leaves the slot) or after the run's write (the pick replaces it), never under it.
     */
    internal val pickWrites = Mutex()

    /** The home tree's art files: the listings, the writes and the deletes. */
    internal val disk = ArtDisk(source, home, logged, onWritten)

    internal val diskWrites: Long get() = disk.diskGeneration.toLong()

    /**
     * A ROM game: asks [known] in order (those in [stopped] left out) only for the kinds it lacks (box: each source's
     * box slots in its hit order; screenshot), each kind from the first hit that downloads and fits; a source that
     * throws [SourceStop] is [stop]ped and the next one asked. A grid is written as the 2D box ([fileSlot], asked with
     * the box). A DONE names the sources that wrote ([doneReason]); a PARTIAL names what is missing ([NO_BOX],
     * [NO_SCREENSHOT]). Without [replace], art already on disk counts (placed since the last scan: never overwritten,
     * and reported when it completes the game). DONE = every wanted kind written, PARTIAL = some, NOT_FOUND = none;
     * null = nothing written, and every source relevant to what it lacks (one with a slot it wants) stopped, this game
     * or before (it stays waiting). Under [replace], a box written removes the app's own (logged) files of the higher
     * box slots this run did not write, so a stale one cannot stay in front of it; hand-placed files stay.
     *
     * The extras ([extras], NX Redux's flow): with the 2D box on, a game being fetched also gets its 2D box (a 2D box hit,
     * else a grid) as its own download beside the 3D one (a 2D box written while the game has no box is its box, as
     * without the setting); with the wheel on ([ArtExtras.wheel]) its wheel, from the first source that has
     * one. Neither is ever a reason to fetch a game nor counts toward
     * DONE. SteamGridDB's square, landscape, portrait and hero art ride along the same way, each only while its switch is on
     * ([ArtExtras.fetches]): one switched off is neither asked for (not even by the wide pass) nor written, and its
     * files already on disk are kept. A game lacking only those kinds asks SteamGridDB alone, only for them: DONE when
     * one was written, NOT_FOUND when none was (the kinds SteamGridDB answered it has none of are remembered,
     * [GameInfoStore.sgdbNone], and not asked for again without Replace), null while SteamGridDB is stopped. With Mix
     * on, a game without a mix is fetched (only for what it lacks, so a game
     * with a screenshot and a box asks for the mix alone): each source with the mix slot (ScreenScraper's) is asked for it in the same call as the
     * rest, and its mix is placed on the mix canvas ([fitFor]). Only when no source had one, the app builds it from
     * what the game has then ([makeMix]), never over a downloaded, picked or hand-placed mix (Replace included), and not
     * while a source with the mix slot is stopped (the game is asked again later, a game lacking only its mix waits). A
     * mix that cannot be had never fails the game, unless the mix was all it lacked ([NO_MIX]). A game with no
     * screenshot or box to make one from (had or fetched in this run) wants none ([ArtHave.mixInput]); a picked mix is
     * never fetched or rebuilt. An app-built mix ([ArtDisk.appMix]) is built again when this game's run wrote one of its inputs
     * ([MIX_INPUTS]); a downloaded one never is.
     */
    private suspend fun scrape(
        ref: LibraryGameRef, known: List<ArtSource>, stopped: Set<String>, replace: Boolean, wide: Boolean,
        listed: Map<String, Set<ArtSlot>>, ls: ArtDisk.Listings, downloading: suspend () -> Unit, stop: (ArtSource, SourceStop) -> Unit,
        found: suspend (gamePath: String, options: List<ArtOption>) -> Unit, flush: suspend () -> Unit,
        onInfo: (InfoResult) -> Unit = {},
    ): Pair<ItemStatus, String?>? {
        /** The game ids its hits came from, saved once the sources have answered. */
        val ids = LinkedHashMap<String, String>()
        /** [ref] with its saved match, read at the first ask (a game skipped never reads its info file). */
        var matched: LibraryGameRef? = null
        /** The SteamGridDB kinds ([RIDE_ALONG]) SteamGridDB answered for, and those it had hits of. */
        val sgAnswered = HashSet<ArtSlot>()
        val sgHad = HashSet<ArtSlot>()
        /** Per source, the kinds it answered for in this run: their lists are whole ([onOptions]). */
        val complete = HashMap<String, MutableSet<ArtSlot>>()
        /**
         * A source's answer (ScreenScraper's game info from it to [onInfo]), its game ids noted; the job's state is
         * shown first, as the call may take a while.
         */
        suspend fun ask(src: ArtSource, slots: Set<ArtSlot>): List<ArtHit> {
            flush()
            val r = matched ?: withMatch(ref).also { matched = it }
            if (src !is ScreenScraperSource) {
                val a = src.findAnswered(r, slots)
                if (src.id == SourceId.SGDB) {
                    a.answered.filterTo(sgAnswered) { it in RIDE_ALONG }
                    a.hits.mapNotNullTo(sgHad) { h -> h.slot.takeIf { it in RIDE_ALONG } }
                }
                complete.getOrPut(src.id) { HashSet() } += a.answered intersect slots
                noteIds(a.hits, ids)
                return a.hits
            }
            val (hits, info) = src.findWithInfo(r, slots)
            info?.let(onInfo)
            // An answer that could not be read is no list.
            if (info != null && info !is InfoResult.Failed) complete.getOrPut(src.id) { HashSet() } += slots
            noteIds(hits, ids)
            return hits
        }
        val target = ArtPaths.targetOrNull(ref)
            ?: return ItemStatus.ERROR to "No place for its art"
        val ex = extras()
        /** The engine's folder before this game's writes ([indexArt] tells the home tree's files from an extra's own). */
        val before = disk.artOnDisk(ref, target, ls)
        val onDisk = ArtHave.of(before)
        var needBox = replace || !ref.have.box
        var needShot = replace || !ref.have.screenshot
        // The extras: without Replace only when the index and the disk have none.
        var want2d = ex.box2d && (replace || !(ref.have.box2d || onDisk.box2d))
        var wantWheel = ex.wheel && (replace || !(ref.have.wheel || onDisk.wheel))
        // SteamGridDB's kinds (square, landscape, portrait, hero) a source here offers ([RIDE_ALONG]); without Replace, not one
        // already on file or that SteamGridDB said it has none of for this game.
        val wantRide = RIDE_ALONG.filterTo(HashSet()) { k ->
            ex.fetches(k) && known.any { k in it.slots } && (replace || (ref.art.of(k) == null && before.of(k) == null))
        }
        if (!replace && !wide && wantRide.isNotEmpty()) info?.let { wantRide -= it.sgdbNone(ref) }
        // A kind switched off is not asked for even as a Change art choice: its tab is hidden, and each costs SteamGridDB
        // a request of its own.
        val optionSlots = OPTION_SLOTS.filterTo(HashSet()) { ex.fetches(it) }
        if (!replace) {
            if (onDisk.box) needBox = false
            if (onDisk.screenshot) needShot = false
        }
        /**
         * A picked slot is only changed by another pick or Reset artwork. With the 2D box picked the game has its box;
         * under Replace a 3D box is still fetched beside it ([want3d], never counted), as the 3D box is its own slot.
         */
        var want3d = false
        /** The mix is still wanted: set below, cleared once a source's mix is written or the mix is picked. */
        var wantMix = false
        var picks = picked(ref.gamePath)
        fun applyPicks(p: Set<ArtSlot>) {
            if (ArtSlot.SCREENSHOT in p) needShot = false
            if (ArtSlot.BOX_3D in p) { needBox = false; want3d = false }
            if (ArtSlot.BOX_2D in p) {
                if (needBox) { needBox = false; want3d = replace && ArtSlot.BOX_3D !in p }
                want2d = false
            }
            if (ArtSlot.WHEEL in p) wantWheel = false
            if (ArtSlot.MIX in p) wantMix = false
            wantRide -= p
        }
        applyPicks(picks)
        /** The picks at the game's start: a pick made since has changed the folder under this run's listings. */
        val picksAtStart = picks
        val mixOn = ex.mix && pixels != null
        // A missing mix (any under Replace), only for a game with a screenshot or a box to make it from, had or fetched
        // here.
        wantMix = mixOn && ArtSlot.MIX !in picks && (replace || !(ref.have.mix || onDisk.mix)) &&
            (ref.have.mixInput || onDisk.mixInput || needBox || needShot)
        /** A source's mix was written for this game (never rebuilt by the app). */
        var mixFetched = false
        // A game lacking only SteamGridDB's kinds asks SteamGridDB for them alone (the ride-along pass below): no other
        // source, and no optional extra it would not be fetched for.
        val sgdbOnly = !replace && !wide && !needBox && !needShot && !wantMix
        if (sgdbOnly && wantRide.isEmpty()) {
            withContext(NonCancellable) { onArt(ref.gamePath, indexArt(ref, before, before)) }
            return ItemStatus.SKIPPED to HAS_ART
        }
        if (sgdbOnly) { want2d = false; wantWheel = false }
        var wantedCount = listOf(needBox, needShot).count { it }
        var got = 0
        var offered = false
        var attempted = false
        var storageFailed = false
        var notified = false
        var asked = 0
        var stoppedHere = 0
        /** Relevant sources already stopped for this job before this game (not asked). */
        var stoppedBefore = 0
        /** The slots written for this game, by the folder written ([fileSlot]). */
        val wrote = HashSet<ArtSlot>()
        /** The fitted images written for this game, by the folder written (the mix's inputs: never read back from disk). */
        val fresh = HashMap<ArtSlot, ByteArray>()
        /** No real screenshot: landscape art stands in for it. */
        var standInOnly = false
        /** The sources that wrote a file for this game, in order (the Done reason). */
        val writers = LinkedHashSet<String>()
        /**
         * The user's picks read again right before a write (a pick made while this game is fetched): a slot picked since
         * the check above is no longer wanted, as for a game picked before ([applyPicks]; a counted kind leaves the
         * count). [hits] less those whose file slot is picked now.
         */
        suspend fun pickedSince(hits: List<ArtHit>): List<ArtHit> {
            if (hits.isEmpty()) return hits
            val now = picked(ref.gamePath)
            if (now != picks) {
                val counted = listOf(needBox, needShot).count { it }
                applyPicks(now)
                wantedCount -= counted - listOf(needBox, needShot).count { it }
                picks = now
            }
            return hits.filter { it.slot.fileSlot !in now }
        }
        /**
         * The hit kind of the first hit that downloads, fits (to its kind's cap) and is written (in its [fileSlot]), or
         * null; a failed write stops (the job pauses). A hit whose file slot is picked ([pickedSince]) is never tried.
         */
        suspend fun firstWritten(all: List<ArtHit>): ArtSlot? {
            val hits = pickedSince(all)
            for (hit in hits) {
                val image = hit.bytes?.takeIf { it.isNotEmpty() } ?: run { flush(); download(hit.url) } ?: continue
                val fitted = fitFor(hit.slot, image) ?: continue
                attempted = true
                // Read again right before the write (the download may have taken a while): a pick made meanwhile wins.
                val written = pickWrites.withLock {
                    if (pickedSince(listOf(hit)).isEmpty()) return null
                    disk.writeSlot(target, hit.slot, fitted, hit.origin, replace, ls)
                }
                if (written) {
                    wrote += hit.slot.fileSlot; fresh[hit.slot.fileSlot] = fitted.bytes; return hit.slot
                }
                storageFailed = true
                return null
            }
            return null
        }
        // A pause met mid-game (an image or a source without a connection): the files already written are reported first.
        var paused: JobPause? = null
        /** Every option slot hit seen ([OPTION_SLOTS]), for [onOptions]. */
        val options = ArrayList<ArtOption>()
        /** Records [hits] and reports the options so far ([found]) when they added any. */
        suspend fun record(hits: List<ArtHit>) { if (recordOptions(hits, options)) found(ref.gamePath, options.toList()) }
        /** The slots asked of each source in the usual flow (the wide pass does not ask them again). */
        val askedSlots = HashMap<String, Set<ArtSlot>>()
        /** Per source, the hits of ride-along kinds its usual-flow call carried only for the wide pass, not yet written. */
        val wideRides = HashMap<String, List<ArtHit>>()
        /** A source offered a SteamGridDB kind in the ride-along pass. */
        var rideOffered = false
        try {
            for (src in known) {
                val lacked = buildSet {
                    if (needBox) addAll(src.slots intersect BOX_SLOTS)
                    if (want3d && ArtSlot.BOX_3D in src.slots) add(ArtSlot.BOX_3D)
                    if (want2d) addAll(src.slots intersect BOX_2D_SLOTS)
                    if (needShot && ArtSlot.SCREENSHOT in src.slots) add(ArtSlot.SCREENSHOT)
                    if (wantWheel && ArtSlot.WHEEL in src.slots) add(ArtSlot.WHEEL)
                    if (wantMix && ArtSlot.MIX in src.slots) add(ArtSlot.MIX)
                    if (isNotEmpty()) addAll(wantRide intersect src.slots)
                }
                // The wide pass's slots ride on this call (a second lookup could cost another request), as do every
                // option kind of a source whose one answer carries them all: their hits are only recorded, the writes
                // below stay gated by what the game lacks, and a source asked only for them never counts toward the
                // game's status.
                val rides = when {
                    wide -> src.slots intersect optionSlots
                    src.oneAnswer && lacked.isNotEmpty() -> src.slots intersect optionSlots
                    else -> emptySet()
                }
                val wanted = unlisted(src, lacked + rides, listed)
                if (wanted.isEmpty()) continue
                val usual = lacked intersect wanted
                val counts = usual.isNotEmpty()
                if (src.id in stopped) { if (counts) stoppedBefore++; continue }
                if (counts) asked++
                val hits = try { ask(src, wanted) } catch (e: SourceStop) { stop(src, e); if (counts) stoppedHere++; continue }
                askedSlots[src.id] = wanted   // only once answered: a stop here leaves the wide pass to find it stopped
                hits.filter { it.slot in wantRide && it.slot !in usual }.takeIf { it.isNotEmpty() }?.let { wideRides[src.id] = it }
                if (hits.isEmpty()) continue
                record(hits)
                if (hits.none { it.slot in usual }) continue
                offered = true
                if (!notified) { notified = true; downloading() }
                // With the 2D box as its own download, the box here is the 3D one; the 2D one (a 2D box, else a grid) follows.
                val boxHits = if (want2d) hits.filter { it.slot == ArtSlot.BOX_3D } else hits.filter { it.slot in BOX_SLOTS }
                // A box pick made meanwhile ([pickedSince]) may have taken the box out of the count already.
                if (needBox) firstWritten(boxHits)?.let { slot ->
                    if (needBox) { needBox = false; got++ }
                    writers += src.shortLabel
                    if (replace) disk.removeStaleHigherBoxes(target, slot.fileSlot, wrote, picks, ls)
                }
                // The 2D box picked: the 3D box beside it under Replace (nothing above it to remove).
                if (!storageFailed && want3d) firstWritten(hits.filter { it.slot == ArtSlot.BOX_3D })?.let { want3d = false; writers += src.shortLabel }
                if (!storageFailed && want2d) firstWritten(BOX_2D_SLOTS.flatMap { k -> hits.filter { it.slot == k } })?.let {
                    want2d = false; writers += src.shortLabel
                    if (needBox) { needBox = false; got++; if (replace) disk.removeStaleHigherBoxes(target, ArtSlot.BOX_2D, wrote, picks, ls) }
                }
                if (!storageFailed && needShot) firstWritten(hits.filter { it.slot == ArtSlot.SCREENSHOT })?.let {
                    if (needShot) { needShot = false; got++ }
                    writers += src.shortLabel
                }
                // The source's mix, placed on the mix canvas; the app builds none then.
                if (!storageFailed && wantMix) firstWritten(hits.filter { it.slot == ArtSlot.MIX })?.let {
                    wantMix = false; mixFetched = true; writers += src.shortLabel
                }
                for (k in RIDE_ALONG) if (!storageFailed && k in wantRide && k in usual) firstWritten(hits.filter { it.slot == k })?.let {
                    wantRide -= k; writers += src.shortLabel
                }
                if (!storageFailed && wantWheel && firstWritten(hits.filter { it.slot == ArtSlot.WHEEL }) != null) {
                    wantWheel = false; writers += src.shortLabel
                }
                if (storageFailed || (!needBox && !needShot && !want2d && !want3d && !wantWheel && !wantMix)) break
            }
            // The loop above stops once the other kinds are in, before a later source with ride-along kinds is reached:
            // each one not asked yet is asked once for those still missing (a source the wide pass already asked gives
            // the hits it carried, with no request). Landscape art written here may still stand in for the screenshot.
            for (src in known) {
                if (storageFailed || wantRide.isEmpty()) break
                val slots = unlisted(src, wantRide intersect src.slots, listed)
                if (slots.isEmpty()) continue
                val carried = wideRides.remove(src.id)
                val hits = if (carried != null) carried else {
                    if (src.id in askedSlots || src.id in stopped) continue
                    val got = try { ask(src, slots) } catch (e: SourceStop) { stop(src, e); continue }
                    askedSlots[src.id] = slots
                    record(got)
                    got
                }
                if (hits.any { it.slot in slots }) { rideOffered = true; if (!notified) { notified = true; downloading() } }
                for (k in RIDE_ALONG) if (!storageFailed && k in slots && firstWritten(hits.filter { it.slot == k }) != null) {
                    wantRide -= k; writers += src.shortLabel
                }
            }
            // The wide pass: every option slot a source offers that it was not asked yet (a source the usual flow
            // skipped or stopped at), hits recorded only.
            if (wide && !storageFailed) {
                for (src in known) {
                    val slots = unlisted(src, (src.slots intersect optionSlots) - askedSlots[src.id].orEmpty(), listed)
                    if (slots.isEmpty() || src.id in stopped) continue
                    record(try { ask(src, slots) } catch (e: SourceStop) { stop(src, e); continue })
                }
            }
        } catch (p: JobPause) { paused = p }
        saveIds(ref, ids)
        if (!wide) rememberSgdbAnswer(ref, sgAnswered, sgHad)
        val lists = complete.filterValues { it.isNotEmpty() }
        if (options.isNotEmpty() || lists.isNotEmpty()) withContext(NonCancellable) { onOptions(ref.gamePath, options, lists) }
        // No source's mix: the app builds one from what the game has after the fetch, once nothing paused (a paused
        // game is fetched again, its mix with it) and no source with mixes stopped (it is asked again later). Never over
        // a downloaded, picked or hand-placed mix, Replace included: only where there is none or the app built it.
        val mixStopped = known.any { ArtSlot.MIX in it.slots && it.id in stopped }
        val buildMix = wantMix && !mixStopped && (before.mix == null || disk.appMix(target, ls))
        // An app-built mix is built again when this run wrote one of its inputs, so one made from partial art is not
        // left stale; a downloaded or picked one never is.
        val remakeMix = mixOn && !wantMix && !mixFetched && ArtSlot.MIX !in picks && wrote.any { it in MIX_INPUTS } && disk.appMix(target, ls)
        // Read the picks again under the lock a pick's write takes (makeMix itself takes none: writePick calls it under
        // it): a mix picked while this game was fetched wins, and its file is never replaced by the built one.
        val madeMix = (buildMix || remakeMix) && paused == null && !storageFailed && pickWrites.withLock {
            if (ArtSlot.MIX in picked(ref.gamePath)) { wantMix = false; false } else makeMix(ref, target, before, fresh, ls)
        }
        if (madeMix) { attempted = true; wrote += ArtSlot.MIX }
        val mixDone = mixFetched || madeMix
        if (attempted) withContext(NonCancellable) {
            // Whatever is on disk after the writes (a failed replace may have removed the old file), an extra's own
            // media kept; listed again when a pick wrote meanwhile (this run's listings do not know its file).
            pickWrites.withLock {
                val now = picked(ref.gamePath)
                val art = indexArt(ref, before, disk.artOnDisk(ref, target, if (now != picksAtStart) disk.Listings() else ls), picked = now - picksAtStart)
                onArt(ref.gamePath, art)
            }
            onSharedArt(ref, before)
        }
        paused?.let { throw it }
        if (storageFailed) throw JobPause(STORAGE)
        // No real screenshot came: landscape art on file stands in for it, so the game is not left to be fetched again
        // for one. Never over a real screenshot kept on file.
        val landscape = ref.art.landscape != null || before.landscape != null || ArtSlot.LANDSCAPE in wrote
        val realShot = (before.screenshot != null && !before.heroShot) || (ref.art.screenshot != null && !ref.art.heroShot)
        if (needShot && landscape && !realShot) { needShot = false; got++; standInOnly = true }
        // SteamGridDB stopped before it answered: asked again later. A game it had nothing for is remembered above, so
        // it is not queued again.
        if (sgdbOnly && writers.isEmpty()) return when {
            SourceId.SGDB in stopped -> null
            else -> ItemStatus.NOT_FOUND to (if (rideOffered) "No artwork" else null)
        }
        return when {
            got == wantedCount && (wantedCount > 0 || !wantMix || mixDone) -> ItemStatus.DONE to doneReason(writers, standInOnly)
            got > 0 || writers.isNotEmpty() -> ItemStatus.PARTIAL to (if (needBox) NO_BOX else if (needShot) NO_SCREENSHOT else NO_MIX)
            // Only the mix was wanted, and none came or could be made (a stopped source with mixes: it waits, below).
            wantedCount == 0 && !mixStopped -> ItemStatus.NOT_FOUND to NO_MIX
            stoppedHere == asked && stoppedHere + stoppedBefore > 0 -> null
            offered -> ItemStatus.NOT_FOUND to "No artwork"
            else -> ItemStatus.NOT_FOUND to null
        }
    }

    /**
     * [slots] less the kinds whose list the game has whole from [src] ([listed]); none at all for a source with
     * [ArtSource.oneAnswer] once each is listed (asking it any kind gives every one).
     */
    internal fun unlisted(src: ArtSource, slots: Set<ArtSlot>, listed: Map<String, Set<ArtSlot>>): Set<ArtSlot> {
        val done = listed[src.id] ?: return slots
        return if (!src.oneAnswer) slots - done else if (done.containsAll(slots)) emptySet() else slots
    }

    /**
     * Per source that would be asked for [ref]'s Change art list (its [sourcesFor]), the option kinds it offers while
     * switched on: the kinds a wide run asks.
     */
    fun optionLists(ref: LibraryGameRef): Map<String, Set<ArtSlot>> {
        val ex = extras()
        return sourcesFor(ref).associate { src ->
            val kinds = if (ref.android && src.id == SourceId.SGDB) ANDROID_SGDB_SLOTS else src.slots
            src.id to kinds.filterTo(HashSet()) { it in OPTION_SLOTS && ex.fetches(it) && it in src.slots }
        }.filterValues { it.isNotEmpty() }
    }

    /** Adds [hits] in the option slots to [options] (links and thumbnails without a ScreenScraper login); true when any were. */
    internal fun recordOptions(hits: List<ArtHit>, options: MutableList<ArtOption>): Boolean {
        val had = options.size
        for (h in hits) if (h.slot in OPTION_SLOTS) {
            options += ArtOption(
                h.slot, ScraperRequest.stripAuth(h.url), h.origin.source, h.origin.gameId, h.origin.assetId, h.note,
                thumb = h.thumb?.let(ScraperRequest::stripAuth),
            )
        }
        return options.size > had
    }

    /**
     * Writes the user's pick into [ref]'s file [slot] ([ArtSlot.fileSlot] of [option]'s hit kind): [image] fitted to
     * the hit kind's cap (a grid's), replacing the slot's file in every extension, hand-placed or not (only
     * the user's pick may); a 2D box also drops the app's own legacy `box2d/` file. Logged with [option]'s origin; an
     * extra folder's game gets it in its home console folder, never in the folder. An app-built mix ([ArtDisk.appMix]) is built
     * again when Mix is on and a mix input changed. The art for the index ([indexArt], the pick winning its slot); null when
     * the image cannot be read or the write failed.
     */
    suspend fun writePick(ref: LibraryGameRef, slot: ArtSlot, image: ByteArray, option: ArtOption): ArtRefs? {
        if (option.slot.fileSlot != slot) return null
        if (ref.android) return writeAndroidPick(ref, slot, image, option)
        val target = ArtPaths.targetOrNull(ref) ?: return null
        val fitted = fitFor(option.slot, image) ?: return null
        return pickWrites.withLock {
            val ls = disk.Listings()
            val before = disk.artOnDisk(ref, target, ls)
            val wrote = try { disk.writeSlot(target, option.slot, fitted, option.origin, replace = true, ls) } finally { disk.diskGeneration++ }
            if (!wrote) return@withLock null
            if (slot in MIX_INPUTS && extras().mix && pixels != null && disk.appMix(target, ls)) makeMix(ref, target, before, mapOf(slot to fitted.bytes), ls)
            indexArt(ref, before, disk.artOnDisk(ref, target, ls), picked = setOf(slot))
        }
    }

    /**
     * Deletes [ref]'s art in the file [slot] (Change art's Delete): every `<base>.<png|jpg|jpeg|webp>` there in the home tree
     * (an extra's home console folder and its mirror; never the extra folder itself), whoever placed it, and for the 2D
     * box its legacy `box2d/` file too; the deleted paths leave the written-art log. An Android game's stored picture
     * instead, the console then rebuilt. The art for the index ([indexArt]); null when a file could not be deleted.
     */
    suspend fun deleteSlot(ref: LibraryGameRef, slot: ArtSlot): ArtRefs? {
        if (ref.android) {
            val store = androidArt ?: return null
            if (guard { store.delete(ref.fileName, slot) } != true) return null
            disk.diskGeneration++
            withContext(NonCancellable) { onAndroidArt() }
            return ArtRefs()
        }
        val target = ArtPaths.targetOrNull(ref) ?: return null
        // An extra folder's game's mirror file not moved home yet is shown too: it goes with the home's.
        val targets = listOfNotNull(target, ArtPaths.mirrorOrNull(ref)?.takeIf { it != target })
        val folders = targets.flatMap { t ->
            listOf(t.segments(slot)) + if (slot == ArtSlot.BOX_2D) listOf(t.mediaSegments + LEGACY_BOX2D_FOLDER) else emptyList()
        }
        return pickWrites.withLock {
            val ls = disk.Listings()
            val before = disk.artOnDisk(ref, target, ls)
            val gone = ArrayList<String>()
            var failed = false
            try {
                for (segments in folders) {
                    val dir = guard { ls.dir(segments) } ?: continue
                    for (e in guard { disk.filesIn(dir, target.base, ls) }.orEmpty()) {
                        if (guard { source.delete(dir, e.name) } == true) { ls.deleted(dir, e.name); gone += (segments + e.name).joinToString("/") } else failed = true
                    }
                }
            } finally {
                if (gone.isNotEmpty()) withContext(NonCancellable) { disk.diskGeneration++; guard { logged.remove(gone) } }
            }
            if (failed) null else indexArt(ref, before, disk.artOnDisk(ref, target, ls))
        }
    }

    /** An option's image (not paced): as the fetch downloads it, a miss is null and no connection pauses ([JobPause]). */
    suspend fun downloadImage(url: String): ByteArray? = download(url)

    /**
     * Makes and writes [ref]'s mix ([MixCompositor]) from its screenshot (never a hero: [ArtRefs.heroShot]), box (3D,
     * else 2D) and wheel: each the image just written ([fresh]) or else the file it has (the home tree's, or an extra
     * folder's own `.media`), a missing one left out and one that cannot be read or decoded (out of memory included)
     * left out with a [warn]. As NX Redux, no mix without a screenshot or a box (the wheel alone makes none). Written
     * as the other art (logged first, through a part file). False, with a [warn], when it could not be made or saved.
     */
    private suspend fun makeMix(ref: LibraryGameRef, t: ArtTarget, before: ArtRefs, fresh: Map<ArtSlot, ByteArray>, ls: ArtDisk.Listings): Boolean {
        val codec = pixels ?: return false
        val now = indexArt(ref, before, disk.artOnDisk(ref, t, ls))
        var warned = false
        suspend fun image(slot: ArtSlot, onDisk: String?): ArgbImage? {
            val bytes = fresh[slot] ?: onDisk?.let { v ->
                lenient { source.readHead(ContentRef(FileRefs.unversioned(v)), MIX_INPUT_MAX) }?.takeIf { it.isNotEmpty() && it.size < MIX_INPUT_MAX }
                    ?: run { warn("mix: could not read the ${slot.folder} of a ${ref.tag} game"); warned = true; null }
            } ?: return null
            return lenient { codec.decode(bytes) }
                ?: run { warn("mix: could not decode the ${slot.folder} of a ${ref.tag} game"); warned = true; null }
        }
        val shot = if (now.heroShot) null else image(ArtSlot.SCREENSHOT, now.screenshot)
        val box = image(ArtSlot.BOX_3D, now.boxart) ?: image(ArtSlot.BOX_2D, now.box2d)
        if (shot == null && box == null) { if (!warned) warn("mix: no screenshot or box for a ${ref.tag} game"); return false }
        val wheel = image(ArtSlot.WHEEL, now.wheel)
        val mix = lenient { MixCompositor.create(shot, box, wheel)?.let { encodeMix(codec, it) } }
        if (mix == null) { warn("mix: could not make it for a ${ref.tag} game"); return false }
        return try {
            disk.writeSlot(t, ArtSlot.MIX, mix, ArtOrigin(MIX_ORIGIN), replace = true, ls)
                .also { if (!it) warn("mix: could not save it for a ${ref.tag} game") }
        } catch (e: JobPause) { throw e } catch (e: CancellationException) { throw e } catch (_: Exception) {
            warn("mix: could not save it for a ${ref.tag} game"); false
        }
    }

    /**
     * A ROM's art as the host saw it ([ArtHave.complete], the mix needed when Mix is on and a mix can be made) with
     * every SteamGridDB kind a fetch would ask for ([sgdbLacks]); an Android game's as the store has it ([androidHave]:
     * a screenshot, and its mix when one is needed and can be made), with the same SteamGridDB kinds and its boxes and
     * wheel ([androidLacks]).
     */
    private suspend fun hasArt(ref: LibraryGameRef): Boolean =
        if (ref.android) androidHave(ref)?.complete == true && sgdbLacks(ref).isEmpty() && androidLacks(ref).isEmpty()
        else ref.have.copy(needMix = mixMade()).complete && sgdbLacks(ref).isEmpty()

    /** Mix is on and the app can make one (a [pixels] codec). */
    internal fun mixMade(): Boolean = extras().mix && pixels != null

    /**
     * A ROM with a box and a screenshot whose mix is all it lacks (of the kinds [ArtHave] counts), and none of [known] has mixes (no
     * ScreenScraper): its mix is built from its files without asking any source.
     */
    private suspend fun mixOnlyLocal(ref: LibraryGameRef, known: List<ArtSource>): Boolean =
        !ref.android && ref.have.box && ref.have.screenshot && !ref.have.copy(needMix = mixMade()).complete && known.none { ArtSlot.MIX in it.slots }

    /**
     * An image (not paced): the body of a 200, else null (that art type is skipped). No answer (-1) is tried again once
     * after [OFFLINE_RETRY_MS], then pauses the job ([NO_CONNECTION]): the game stays waiting instead of "No artwork". A
     * 429 or 5xx is tried again once after [BUSY_RETRY_MS]. A provider exception is a miss.
     */
    internal suspend fun download(url: String): ByteArray? {
        var offline = false
        var busy = false
        while (true) {
            val r = guard { http.get(url) } ?: return null
            when {
                r.status == -1 -> { if (offline) throw JobPause(NO_CONNECTION); offline = true; sleep(OFFLINE_RETRY_MS) }
                r.status == 429 || r.status >= 500 -> { if (busy) return null; busy = true; sleep(BUSY_RETRY_MS) }
                r.status == 200 -> return r.body?.takeIf { it.isNotEmpty() }
                else -> return null
            }
        }
    }

    /**
     * [image] made ready to write as [slot]'s art: a downloaded mix is placed whole on the mix canvas
     * ([MixCompositor.onCanvas]; null without a pixel codec or on any failure), any other slot is fitted by [fitter].
     */
    internal suspend fun fitFor(slot: ArtSlot, image: ByteArray): FittedImage? {
        if (slot != ArtSlot.MIX) return guard { fitter.fit(image, ArtCaps.of(slot)) }
        val codec = pixels ?: return null
        return lenient { codec.decode(image)?.let { encodeMix(codec, MixCompositor.onCanvas(it)) } }
    }

    /** A mix canvas encoded as the mix's cap has it ([ArtCaps]), its clear sides cut off ([MixCompositor.trimClear]). */
    internal suspend fun encodeMix(codec: PixelCodec, canvas: ArgbImage): FittedImage? {
        val cap = ArtCaps.of(ArtSlot.MIX)
        return codec.encodeWebp(MixCompositor.trimClear(canvas) ?: canvas, cap.quality)?.let { FittedImage(it, ArtEncoding.WEBP) }
    }
}

/**
 * As [guard], and an Error (out of memory: a large image read or decoded for the mix) is null too, so it never
 * escapes the game mid-job. Cancellation propagates.
 */
internal inline fun <T> lenient(block: () -> T?): T? =
    try { block() } catch (e: CancellationException) { throw e } catch (e: JobPause) { throw e } catch (_: Throwable) { null }

/** Runs [block]; a provider or platform exception is null. Cancellation propagates. */
internal inline fun <T> guard(block: () -> T?): T? = try { block() } catch (e: CancellationException) { throw e } catch (e: JobPause) { throw e } catch (e: SourceStop) { throw e } catch (_: Exception) { null }
