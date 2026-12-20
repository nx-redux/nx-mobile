package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.LocalCalendar
import com.nxredux.mobile.gametime.systemLocalCalendar
import com.nxredux.mobile.scraper.ArtChain
import com.nxredux.mobile.scraper.GameInfoStore
import com.nxredux.mobile.scraper.InfoResult
import com.nxredux.mobile.scraper.LibraryGameRef
import com.nxredux.mobile.scraper.QuietArt
import com.nxredux.mobile.scraper.ScreenScraperSource
import com.nxredux.mobile.scraper.SourceStop
import com.nxredux.mobile.scraper.SsQuota
import com.nxredux.mobile.tryOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/**
 * The top screen's background art and info fetch: when the highlight rests on a game for [restMs], that game and its
 * nearest neighbors (queued after the selected game) are fetched sequentially, one at a time. Each game gets the quiet
 * layout-scoped art run when it lacks relevant art ([wantsArt]; once per game & layout chains this process), and its
 * game info (either from the same ScreenScraper lookup or via [lookup] when art came from SteamGridDB or no art was
 * needed). Games already in flight or queued are never queued twice. Scrolling past games (< [restMs]) asks nothing.
 * None runs while an Artwork job is active ([runActive]). The daily limit or a lasting refusal (a blocked app) stops
 * it until the next local day, a failure (offline, ScreenScraper unavailable, an unreadable answer) for [RETRY_MS];
 * silently either way: nothing here throws or tells the user.
 *
 * [follow] is called on [scope]'s thread (the UI's), and the queue state below is only touched there.
 */
class InfoFetcher(
    private val scope: CoroutineScope,
    private val store: GameInfoStore,
    /** ScreenScraper's info-only lookup; null: not asked (a run started meanwhile or ScreenScraper off). May throw [SourceStop] or a pause. */
    private val lookup: suspend (LibraryGameRef) -> InfoResult?,
    /** The game lacks relevant art for the active layout's chains. */
    private val wantsArt: (LibraryGameRef, List<ArtChain>?) -> Boolean = { _, _ -> false },
    /** The quiet single-game art run, storing any info its lookup brings. May throw [SourceStop] or a pause, as [lookup]. */
    private val fetchArt: suspend (LibraryGameRef, List<ArtChain>?) -> QuietArt = { _, _ -> QuietArt.NOT_WANTED },
    private val enabled: () -> Boolean,
    private val runActive: () -> Boolean,
    /** ScreenScraper's last quota read and when (epoch millis); null when none was read. */
    private val quotaRead: () -> Pair<SsQuota, Long>?,
    /** Epoch millis. */
    private val now: () -> Long,
    private val restMs: Long = DEFAULT_REST_MS,
    private val calendar: LocalCalendar = systemLocalCalendar(),
) {
    companion object {
        const val DEFAULT_REST_MS = 300L
        const val RETRY_MS = 5 * 60_000L
    }

    private data class QueuedGame(val ref: LibraryGameRef, val chains: List<ArtChain>?)

    private val _fetched = MutableSharedFlow<String>(extraBufferCapacity = 16)
    /** The game path whose info was just stored. */
    val fetched: SharedFlow<String> = _fetched.asSharedFlow()

    private var resting: Job? = null
    private var followed: String? = null
    private var worker: Job? = null
    private val queue = ArrayDeque<QueuedGame>()
    private val queuedPaths = HashSet<String>()
    private var inFlightKey: Pair<String, List<ArtChain>?>? = null
    private var stoppedUntil = Long.MIN_VALUE
    /** Found but not storable (a library folder that can't be written): not asked again this process. */
    private val unstorable = HashSet<String>()
    /** The (gamePath, chains) pairs whose art run finished, or was not wanted, this process. */
    private val artTried = HashSet<Pair<String, List<ArtChain>?>>()

    /** True when [gamePath] is currently in flight or waiting in the prefetch queue. */
    internal fun isQueued(gamePath: String): Boolean = inFlightKey?.first == gamePath || gamePath in queuedPaths

    /**
     * The game now highlighted (or null for none), its nearest [neighbors] (ordered nearest-first, queued after [ref]
     * once the highlight rests for [restMs]), and the active layout's [chains] (null: legacy default).
     */
    fun follow(ref: LibraryGameRef?, neighbors: List<LibraryGameRef> = emptyList(), chains: List<ArtChain>? = null) {
        resting?.cancel(); resting = null
        followed = ref?.gamePath
        if (ref == null || !enabled()) {
            clearQueue()
            return
        }
        resting = scope.launch {
            delay(restMs)
            if (followed != ref.gamePath || !enabled()) return@launch
            enqueueBatch(ref, neighbors, chains)
        }
    }

    private fun clearQueue() {
        queue.clear()
        queuedPaths.clear()
    }

    /**
     * Replaces any unstarted items from an earlier focus with [selected] followed by [neighbors], deduplicating within
     * the batch and skipping any (gamePath, chains) currently in flight so no game is fetched twice.
     */
    private fun enqueueBatch(selected: LibraryGameRef, neighbors: List<LibraryGameRef>, chains: List<ArtChain>?) {
        val batch = ArrayList<QueuedGame>(1 + neighbors.size)
        val seen = HashSet<String>()
        fun add(r: LibraryGameRef) {
            val p = r.gamePath
            if (inFlightKey == (p to chains) || !seen.add(p)) return
            batch += QueuedGame(r, chains)
        }
        add(selected)
        for (n in neighbors) add(n)
        clearQueue()
        for (item in batch) {
            if (queuedPaths.add(item.ref.gamePath)) queue.addLast(item)
        }
        if (queue.isNotEmpty() && worker?.isActive != true) {
            worker = scope.launch { drain() }
        }
    }

    private suspend fun drain() {
        try {
            while (queue.isNotEmpty()) {
                if (!enabled() || runActive()) { clearQueue(); return }
                val t = now()
                if (t < stoppedUntil) { clearQueue(); return }
                if (quotaSpent(t)) { stoppedUntil = calendar.dayStart(t, 1); clearQueue(); return }
                val item = queue.removeFirst()
                queuedPaths.remove(item.ref.gamePath)
                inFlightKey = item.ref.gamePath to item.chains
                val keepGoing = try {
                    fetch(item)
                } finally {
                    inFlightKey = null
                }
                if (!keepGoing) { clearQueue(); return }
            }
        } finally {
            worker = null
        }
    }

    /**
     * Today's quota read is at its limit. A reading from an earlier local day says nothing about today's (it is only
     * read again when ScreenScraper is asked): the next lookup reports the quota itself.
     */
    private fun quotaSpent(t: Long): Boolean {
        val (q, at) = quotaRead() ?: return false
        return q.today >= q.max && calendar.dayStart(at) == calendar.dayStart(t)
    }

    /**
     * Until when a thrown lookup stops the fetch: the daily limit and the refusals that stay (this build or app refused,
     * a bad login, the unrecognised-games limit) until the next local day; ScreenScraper unavailable (a 5xx, a closed
     * API, too many requests) and no connection for [RETRY_MS].
     */
    private fun stopAfter(e: Exception): Long = when ((e as? SourceStop)?.note) {
        ScreenScraperSource.DAILY_LIMIT, ScreenScraperSource.UNRECOGNISED_LIMIT, ScreenScraperSource.BUILD_REFUSED,
        ScreenScraperSource.APP_BLOCKED, ScreenScraperSource.SIGN_IN_FAILED -> calendar.dayStart(now(), 1)
        else -> now() + RETRY_MS
    }

    /** Fetches art (if needed for [item.chains]) and game info for [item]. Returns false to halt draining the queue. */
    private suspend fun fetch(item: QueuedGame): Boolean {
        val ref = item.ref
        val chains = item.chains
        if (!enabled() || runActive()) return false
        val t = now()
        if (t < stoppedUntil) return false
        if (quotaSpent(t)) { stoppedUntil = calendar.dayStart(t, 1); return false }
        val artKey = ref.gamePath to chains
        if (artKey !in artTried && wantsArt(ref, chains)) {
            val r = tryOr({ e -> stoppedUntil = stopAfter(e); null }) { fetchArt(ref, chains) }
            if (r == null || r == QuietArt.BUSY) return false
            artTried += artKey
            if (r == QuietArt.DONE && store.read(ref)?.hasFacts == true) {
                _fetched.emit(ref.gamePath)
                return true
            }
            // Art finished without ScreenScraper facts (e.g. satisfied by SteamGridDB) or was not wanted:
            // fall through to fetch game details if still missing.
            if (!enabled() || runActive()) return false
            val t2 = now()
            if (t2 < stoppedUntil) return false
            if (quotaSpent(t2)) { stoppedUntil = calendar.dayStart(t2, 1); return false }
        }
        if (ref.gamePath in unstorable || store.read(ref)?.hasFacts == true || store.isMiss(ref.gamePath)) return true
        val r = tryOr({ e -> stoppedUntil = stopAfter(e); null }) { lookup(ref) }
        return when (r) {
            null -> true
            is InfoResult.Found -> {
                if (store.writeFacts(ref, r.info, r.ssId, now())) _fetched.emit(ref.gamePath) else unstorable += ref.gamePath
                true
            }
            InfoResult.Missing -> { store.markMiss(ref.gamePath); true }
            InfoResult.Failed -> { stoppedUntil = now() + RETRY_MS; false }
        }
    }
}
