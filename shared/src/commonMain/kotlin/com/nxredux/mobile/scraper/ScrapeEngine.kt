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
    private val http: ScraperHttp, private val fitter: ImageFitter,
    private val source: RomsSource, private val home: ContentRef,
    /** Asked in this order (ScreenScraper first). */
    val sources: List<ArtSource>,
    private val onArt: suspend (gamePath: String, art: ArtRefs) -> Unit,
    /** Before each write: the home-relative path and where its image came from (the written-art log). */
    private val onWritten: suspend (List<Pair<String, ArtOrigin?>>) -> Unit,
    private val androidArt: AndroidArtStore? = null,
    private val onAndroidArt: suspend () -> Unit = {},
    /** The written-art log: under Replace, only the app's own files of a higher box slot are removed. */
    private val logged: LoggedArt = LoggedArt.NONE,
    /** The image downloads' retry waits ([download]); a test's virtual clock. */
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    /** Apps → Artwork → Settings' optional art, read at each game (a change applies from the next one). */
    internal val extras: () -> ArtExtras = { ArtExtras() },
    /** Decodes the mix's inputs and encodes it ([MixCompositor]); null = no mix is made. */
    private val pixels: PixelCodec? = null,
    /** A mix that could not be made or saved (never a game's failure); no paths or URLs in the text. */
    private val warn: (String) -> Unit = {},
    /**
     * Every candidate the sources offered for a game in the option slots ([OPTION_SLOTS]; ScreenScraper links and
     * thumbnails without their login), once per game, with [complete]: per source id, the kinds whose whole list it
     * answered with (every kind of ScreenScraper's one answer; each kind SteamGridDB answered for). The Change art list
     * keeps them as links.
     */
    private val onOptions: suspend (gamePath: String, options: List<ArtOption>, complete: Map<String, Set<ArtSlot>>) -> Unit = { _, _, _ -> },
    /**
     * The file slots the user picked for this game ([ArtSlot.fileSlot]): no fetch (Replace existing included) writes,
     * replaces or removes a picked slot's file.
     */
    private val picked: suspend (gamePath: String) -> Set<ArtSlot> = { emptySet() },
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
        private const val MIX_INPUT_MAX = 32 * 1024 * 1024
        /** A file larger than this is not optimized (the largest SteamGridDB art is a few megabytes). */
        private const val OPTIMIZE_INPUT_MAX = 32 * 1024 * 1024
        /** The extensions Optimize images converts (any case): WebP is what it writes. */
        private val OPTIMIZE_EXTS = setOf("png", "jpg", "jpeg")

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
        private val ANDROID_SGDB_SLOTS = setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO, ArtSlot.WHEEL)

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
        /** The box chain's order where box art is drawn: boxart, then box2d. */
        private val BOX_CHAIN = listOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D)
        /** The slots a mix is made from ([makeMix]); writing one of them makes the app's own mix again. */
        private val MIX_INPUTS = setOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL)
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
         * The extensions a typed file is read with, as the scanner does (any case; `.png`, then `.jpg`, then `.jpeg`,
         * then `.webp`, as the handheld tries them).
         */
        private val DISK_EXTS = listOf("png", "jpg", "jpeg", "webp")

        /** [name] is `<base>.<ext>` for one of [DISK_EXTS] (the extension in any case); its rank there, or -1. */
        private fun extRank(name: String, base: String): Int {
            if (name.length <= base.length + 1 || !name.startsWith(base) || name[base.length] != '.') return -1
            val ext = name.substring(base.length + 1)
            return DISK_EXTS.indexOfFirst { it.equals(ext, ignoreCase = true) }
        }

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

        /** These refs, each slot without one taking [other]'s (the hero flag going with the screenshot). */
        private fun ArtRefs.orElse(other: ArtRefs) = ArtRefs(
            boxart ?: other.boxart, box2d ?: other.box2d, screenshot ?: other.screenshot, wheel = wheel ?: other.wheel, mix = mix ?: other.mix,
            heroShot = if (screenshot != null) heroShot else other.heroShot, square = square ?: other.square,
            landscape = landscape ?: other.landscape, portrait = portrait ?: other.portrait, hero = hero ?: other.hero,
        )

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
        /** True when no connection interrupted the fetch. */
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
        val ls = Listings()
        val before = artOnDisk(ref, target, ls)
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
                    writeSlot(target, hit.slot, fitted, hit.origin, replace = false, ls)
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
                val art = indexArt(ref, before, artOnDisk(ref, target, if (now != picksAtStart) Listings() else ls), picked = now - picksAtStart)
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
    private val sgdbSource: ArtSource? = sources.firstOrNull { it.id == SourceId.SGDB }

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
     * The boxes and wheel ([ANDROID_SS_KINDS]) an Android app [ref] with the pictures [art] lacks that a fetch would ask
     * for, by the ROM games' switches: the box always ([ArtSlot.BOX_3D] stands for it: a 3D box, else a 2D one), the 2D
     * box while 2D box art is on and the wheel while Wheel is on; each only with a source on for it (ScreenScraper; the
     * wheel SteamGridDB's logos too), not picked or deleted by the user ([picks]) and not remembered as one no source
     * had ([none], [GameInfoStore.sgdbNone]: the box once neither box was had).
     */
    internal fun androidWants(
        ref: LibraryGameRef, art: ArtRefs = ref.art, none: Set<ArtSlot> = emptySet(), picks: Set<ArtSlot> = emptySet(),
    ): Set<ArtSlot> {
        if (!ref.android || androidArt == null) return emptySet()
        val ex = extras()
        val ssOn = ss?.enabled == true
        val logos = sgdbSource?.let { it.enabled && ArtSlot.WHEEL in it.slots } == true
        val boxPicked = ArtSlot.BOX_3D in picks || ArtSlot.BOX_2D in picks
        return buildSet {
            if (ssOn && !boxPicked && art.boxart == null && art.box2d == null && !(ArtSlot.BOX_3D in none && ArtSlot.BOX_2D in none)) add(ArtSlot.BOX_3D)
            if (ssOn && ex.box2d && ArtSlot.BOX_2D !in picks && art.box2d == null && ArtSlot.BOX_2D !in none) add(ArtSlot.BOX_2D)
            if ((ssOn || logos) && ex.wheel && ArtSlot.WHEEL !in picks && art.wheel == null && ArtSlot.WHEEL !in none) add(ArtSlot.WHEEL)
        }
    }

    /** [androidWants] for [ref] as its art store has it, with the user's picks and its info file's memory. */
    private suspend fun androidLacks(ref: LibraryGameRef): Set<ArtSlot> {
        val store = androidArt ?: return emptySet()
        val art = guard {
            store.load()
            ArtRefs(
                boxart = store.art(ref.fileName, ArtSlot.BOX_3D)?.value, box2d = store.art(ref.fileName, ArtSlot.BOX_2D)?.value,
                wheel = store.art(ref.fileName, ArtSlot.WHEEL)?.value,
            )
        } ?: return emptySet()
        if (androidWants(ref, art).isEmpty()) return emptySet()
        return androidWants(ref, art, info?.sgdbNone(ref) ?: emptySet(), picked(ref.gamePath))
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
        val listings = Listings()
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
    private suspend fun rememberSgdbAnswer(ref: LibraryGameRef, answered: Set<ArtSlot>, had: Set<ArtSlot>) {
        if (answered.isEmpty()) return
        val store = info ?: return
        if (infoTarget.path(ref) == null) return
        withContext(NonCancellable) { store.updateSgdbNone(ref, add = answered - had, remove = answered intersect had) }
    }

    /** The first game id each of [MATCH_SOURCES] answered with in [hits], into [ids] (one already there stays). */
    private fun noteIds(hits: List<ArtHit>, ids: MutableMap<String, String>) {
        for (h in hits) {
            val id = h.origin.gameId ?: continue
            if (h.origin.source in MATCH_SOURCES && h.origin.source !in ids) ids[h.origin.source] = id
        }
    }

    /** Saves [ids] (by source) as [ref]'s automatic match, never over a picked one; whatever the info setting. */
    private suspend fun saveIds(ref: LibraryGameRef, ids: Map<String, String>) {
        val store = info ?: return
        if (ids.isEmpty()) return
        withContext(NonCancellable) { store.updateMatch(ref) { m -> ids.entries.fold(m) { acc, (src, id) -> acc.found(src, id) } } }
    }

    /** [ref] with its saved match, as the sources are given it. */
    internal suspend fun withMatch(ref: LibraryGameRef): LibraryGameRef = info?.match(ref)?.let { ref.copy(match = it) } ?: ref

    /** What a Reset delete did: [DELETED], the file was not there ([ABSENT]), or it is still there ([FAILED]). */
    enum class Deleted { DELETED, ABSENT, FAILED }

    /** Deletes the home-relative file [path] (for Reset); a failure that leaves it unknown whether the file is there is [Deleted.FAILED]. */
    suspend fun deleteArt(path: String): Deleted = guard {
        val parts = path.split('/')
        val dir = source.findDir(home, parts.dropLast(1)) ?: return@guard Deleted.ABSENT
        when {
            source.delete(dir, parts.last()) -> Deleted.DELETED.also { diskGeneration++ }
            source.child(dir, parts.last()) == null -> Deleted.ABSENT
            else -> Deleted.FAILED
        }
    } ?: Deleted.FAILED

    /**
     * The sizes of those of [paths] (home-relative files) still in the home tree, each folder listed once; a folder that
     * cannot be listed leaves its files out.
     */
    suspend fun fileSizes(paths: Collection<String>): Map<String, Long> {
        val out = HashMap<String, Long>()
        for ((dir, inDir) in paths.groupBy { it.split('/').dropLast(1) }) {
            val entries = guard { source.findDir(home, dir)?.let { source.listChildren(it) } } ?: continue
            val files = entries.filter { !it.isDirectory }.associateBy { it.name }
            for (p in inDir) files[p.substringAfterLast('/')]?.let { out[p] = it.sizeBytes ?: 0L }
        }
        return out
    }

    /**
     * The bytes the Android games console's picture of [appId] in [slot] takes when the app wrote it
     * ([AndroidArtStore.appWritten]); 0 for none, one the user put there by hand, or no store.
     */
    suspend fun androidArtSize(appId: String, slot: ArtSlot): Long = androidArt?.let { s ->
        guard { if (s.appWritten(appId, slot)) s.size(appId, slot) else 0L }
    } ?: 0L

    /**
     * A picture Optimize images may convert: the home-relative [path] of a [kind] file, its [bytes] and [modified] time
     * as listed; [appId] for an Android game's picture (converted through its store). [trim]: a Mix already in WebP,
     * looked at only for its clear sides ([MixCompositor.trimClear]).
     */
    data class OptimizeCandidate(
        val path: String, val kind: ArtSlot, val bytes: Long, val modified: Long?, val appId: String? = null, val trim: Boolean = false,
    )

    /**
     * Every picture of [kinds] in the home tree that is not WebP yet, the app's or the user's: in each console's
     * `Roms/<console>/.media`, each extra folder's mirror `Roms/.sources/<id>/<console>/.media`, the [mediaDirs] given
     * (home-relative `.media` folders, e.g. of games in subfolders), and the Android games' folder (through its store,
     * which keeps its own listing and log). Never an extra folder's own files: only the home tree is listed.
     */
    suspend fun optimizeCandidates(kinds: Collection<ArtSlot>, mediaDirs: Collection<List<String>>): List<OptimizeCandidate> {
        val dirs = LinkedHashSet<List<String>>()
        val roms = listOf("Roms")
        val consoles = guard { source.findDir(home, roms)?.let { source.listChildren(it) } }.orEmpty()
        for (c in consoles) {
            if (!c.isDirectory || c.name == ANDROID_ART_FOLDER) continue
            if (c.name == Sidecars.SOURCES) {
                for (id in guard { source.listChildren(c.ref) }.orEmpty()) if (id.isDirectory) {
                    for (m in guard { source.listChildren(id.ref) }.orEmpty()) if (m.isDirectory) dirs += listOf("Roms", Sidecars.SOURCES, id.name, m.name, ".media")
                }
            } else if (!c.name.startsWith('.')) dirs += listOf("Roms", c.name, ".media")
        }
        for (d in mediaDirs) if (d.firstOrNull() == "Roms" && d.getOrNull(1) != ANDROID_ART_FOLDER) dirs += d
        val out = ArrayList<OptimizeCandidate>()
        for (d in dirs) {
            val media = guard { source.findDir(home, d) } ?: continue
            for (kind in kinds) {
                val dir = guard { source.child(media, kind.folder) }?.takeIf { it.isDirectory } ?: continue
                val convertible = guard { source.listChildren(dir.ref) }.orEmpty()
                    .filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in OPTIMIZE_EXTS }
                // A name with two such files is left alone: the scanner reads .png, .jpg and .jpeg before .webp, so once
                // one became WebP the other would be shown in its place.
                for (same in convertible.groupBy { it.name.substringBeforeLast('.') }.values) {
                    val e = same.singleOrNull() ?: continue
                    out += OptimizeCandidate((d + kind.folder + e.name).joinToString("/"), kind, e.sizeBytes ?: 0L, e.lastModified)
                }
                // A Mix in WebP may still have its canvas's clear sides (written before they were cut); one with a
                // convertible twin is left to it.
                if (kind == ArtSlot.MIX && pixels != null) {
                    val stems = convertible.mapTo(HashSet()) { it.name.substringBeforeLast('.') }
                    for (e in guard { source.listChildren(dir.ref) }.orEmpty()) {
                        if (e.isDirectory || e.name.substringAfterLast('.', "").lowercase() != "webp" || e.name.substringBeforeLast('.') in stems) continue
                        out += OptimizeCandidate((d + kind.folder + e.name).joinToString("/"), kind, e.sizeBytes ?: 0L, e.lastModified, trim = true)
                    }
                }
            }
        }
        androidArt?.let { store ->
            for (kind in kinds) if (kind in AndroidArtStore.STORED) for (p in guard { store.homePictures(kind) }.orEmpty()) {
                val ext = p.path.substringAfterLast('.').lowercase()
                val trim = kind == ArtSlot.MIX && pixels != null && ext == "webp"
                if (ext !in OPTIMIZE_EXTS && !trim) continue
                out += OptimizeCandidate(p.path, kind, p.bytes, p.modified, appId = p.appId, trim = trim)
            }
        }
        return out
    }

    /**
     * What [optimizeFile] or [optimizeAndroid] did with one image; [saved] bytes when [CONVERTED]. [settled]: the file
     * as it is will never convert (it would not get smaller, cannot be decoded, or its new name is taken), so it is not
     * looked at again until it changes; a failed read or write is not settled.
     */
    enum class Optimized { CONVERTED, KEPT, SKIPPED }
    /** [keep]: the file as written, already as Optimize images would leave it (a trimmed Mix), so it isn't looked at again. */
    class OptimizedImage(
        val outcome: Optimized, val saved: Long = 0L, val settled: Boolean = outcome == Optimized.KEPT, val keep: OptimizeCandidate? = null,
    )

    /**
     * Writes the file at the home-relative [path] (a [kind] file, the app's or the user's) again fitted to [kind]'s cap
     * ([ArtCaps]) when that is smaller: the new file first, then the old one deleted, so a crash in between loses no
     * art. The app's file (logged) stays the app's: the new one is logged with its origin and the old entry dropped; the
     * user's stays the user's, unlogged, so Reset keeps it. A different extension has to replace it: the scanner reads
     * `.png`, `.jpg` and `.jpeg` before `.webp`. KEPT when it would not get smaller or a hand-placed file already has
     * the new name; SKIPPED when it cannot be read, decoded or written (left as it is).
     */
    suspend fun optimizeFile(path: String, kind: ArtSlot): OptimizedImage = pickWrites.withLock {
        guard { optimizeFileLocked(path, kind) } ?: OptimizedImage(Optimized.SKIPPED)
    }

    private suspend fun optimizeFileLocked(path: String, kind: ArtSlot): OptimizedImage {
        val skipped = OptimizedImage(Optimized.SKIPPED)
        val undecodable = OptimizedImage(Optimized.SKIPPED, settled = true)
        // Deleted since it was listed (a Reset or the user's own): nothing to do, and no failure.
        val gone = OptimizedImage(Optimized.KEPT, settled = false)
        val parts = path.split('/')
        val name = parts.last()
        val dir = source.findDir(home, parts.dropLast(1)) ?: return gone
        val file = source.child(dir, name)?.takeIf { !it.isDirectory } ?: return gone
        val old = lenient { source.readHead(file.ref, OPTIMIZE_INPUT_MAX) } ?: return skipped
        if (old.isEmpty() || old.size >= OPTIMIZE_INPUT_MAX) return undecodable
        val mine = logged.contains(path)
        val hero = kind == ArtSlot.SCREENSHOT && logged.hero(path)
        // A hand-placed hero is one by its path ([MovedHeroes]): a new name would make it a plain screenshot.
        if (hero && !mine) return OptimizedImage(Optimized.KEPT)
        val mix = if (kind == ArtSlot.MIX) pixels else null
        val trimmed: Boolean
        val fitted = if (mix != null) {
            val m = optimizedMix(mix, old) ?: return undecodable
            if (m == MixRewrite.Tight) return OptimizedImage(Optimized.KEPT)
            trimmed = m.trimmed
            m.fitted ?: return skipped
        } else {
            trimmed = false
            lenient { fitter.fit(old, ArtCaps.of(capKind(path, kind, hero))) } ?: return undecodable
        }
        if (!trimmed && fitted.bytes.size >= old.size) return OptimizedImage(Optimized.KEPT)
        val newName = "${name.substringBeforeLast('.')}.${fitted.encoding.ext}"
        val newPath = (parts.dropLast(1) + newName).joinToString("/")
        val inPlace = newName.equals(name, ignoreCase = true)
        val newLogged = logged.contains(newPath)
        if (!inPlace && source.child(dir, newName) != null && !newLogged) return OptimizedImage(Optimized.KEPT)
        if (mine) onWritten(listOf(newPath to logged.origin(path)))
        if (!source.writeBytes(dir, newName, fitted.bytes)) {
            if (mine && !inPlace && !newLogged) logged.remove(newPath)
            return skipped
        }
        diskGeneration++
        if (!inPlace) {
            if (!source.delete(dir, name)) {
                // The old file would still be the one shown: the new one goes again.
                source.delete(dir, newName)
                if (mine && !newLogged) logged.remove(newPath)
                return skipped
            }
            if (mine) logged.remove(path)
        }
        // The user's picture took the place of an app file of the new name: it is the user's now.
        if (!mine && newLogged) logged.remove(newPath)
        val keep = if (mix == null) null else guard { source.child(dir, newName) }?.let {
            OptimizeCandidate(newPath, kind, it.sizeBytes ?: 0L, it.lastModified, trim = true)
        }
        return OptimizedImage(Optimized.CONVERTED, (old.size - fitted.bytes.size).toLong().coerceAtLeast(0L), keep = keep)
    }

    /** What Optimize images makes of a Mix ([optimizedMix]). */
    private class MixRewrite(val fitted: FittedImage?, val trimmed: Boolean) {
        companion object { val Tight = MixRewrite(null, false) }
    }

    /**
     * A Mix [old] as Optimize images writes it: a WebP one only when it has clear sides to cut ([MixRewrite.Tight]:
     * left as it is, no second lossy encode); any other placed on the mix canvas as a download is, its clear sides cut,
     * as WebP. Null: undecodable; [MixRewrite.fitted] null: the encode failed.
     */
    private suspend fun optimizedMix(codec: PixelCodec, old: ByteArray): MixRewrite? {
        val img = lenient { codec.decode(old) } ?: return null
        val webp = imageTypeOf(old) == ImageType.WEBP
        val base = if (webp) img else MixCompositor.onCanvas(img)
        val cut = MixCompositor.trimClear(base)
        if (webp && cut == null) return MixRewrite.Tight
        val bytes = lenient { codec.encodeWebp(cut ?: base, ArtCaps.of(ArtSlot.MIX).quality) }
        return MixRewrite(bytes?.let { FittedImage(it, ArtEncoding.WEBP) }, cut != null)
    }

    /** The kind whose cap [path] is fitted to: a hero screenshot and a SteamGridDB 2D box (a grid) keep their hit's. */
    private suspend fun capKind(path: String, kind: ArtSlot, hero: Boolean): ArtSlot = when {
        hero -> ArtSlot.HERO
        kind == ArtSlot.BOX_2D && logged.origin(path)?.source == SourceId.SGDB -> ArtSlot.GRID
        else -> kind
    }

    /**
     * As [optimizeFile] for the Android games console's picture of [appId] in [slot], the app's or the user's, through
     * its store ([AndroidArtStore.rewrite]: it stays whose it was); a WebP one is KEPT.
     */
    suspend fun optimizeAndroid(appId: String, slot: ArtSlot): OptimizedImage {
        val skipped = OptimizedImage(Optimized.SKIPPED)
        val store = androidArt ?: return skipped
        return pickWrites.withLock {
            val old = guard { store.read(appId, slot) } ?: return@withLock skipped
            if (old.isEmpty()) return@withLock OptimizedImage(Optimized.SKIPPED, settled = true)
            val mix = if (slot == ArtSlot.MIX) pixels else null
            if (mix != null) {
                val m = optimizedMix(mix, old) ?: return@withLock OptimizedImage(Optimized.SKIPPED, settled = true)
                if (m == MixRewrite.Tight) return@withLock OptimizedImage(Optimized.KEPT)
                val fitted = m.fitted ?: return@withLock skipped
                if (!m.trimmed && fitted.bytes.size >= old.size) return@withLock OptimizedImage(Optimized.KEPT)
                guard { store.rewrite(appId, slot, fitted.bytes) } ?: return@withLock skipped
                diskGeneration++
                // Kept as written, as a home Mix is: tight now, so the next run need not decode it again.
                val keep = guard { store.homePictures(slot) }?.firstOrNull { it.appId == appId }?.let {
                    OptimizeCandidate(it.path, slot, it.bytes, it.modified, appId = appId, trim = true)
                }
                return@withLock OptimizedImage(Optimized.CONVERTED, (old.size - fitted.bytes.size).toLong().coerceAtLeast(0L), keep = keep)
            }
            if (imageTypeOf(old) == ImageType.WEBP) return@withLock OptimizedImage(Optimized.KEPT)
            val capKind = if (slot == ArtSlot.SCREENSHOT && guard { store.heroShot(appId) } == true) ArtSlot.HERO else slot
            val fitted = lenient { fitter.fit(old, ArtCaps.of(capKind)) } ?: return@withLock OptimizedImage(Optimized.SKIPPED, settled = true)
            if (fitted.bytes.size >= old.size) return@withLock OptimizedImage(Optimized.KEPT)
            guard { store.rewrite(appId, slot, fitted.bytes) } ?: return@withLock skipped
            diskGeneration++
            OptimizedImage(Optimized.CONVERTED, (old.size - fitted.bytes.size).toLong())
        }
    }

    /** The fitter keeps every pixel of a lossless WebP ([ImageFitter.losslessWebp]). */
    val losslessWebp: Boolean get() = fitter.losslessWebp

    /** The Android games console is rebuilt from its stored pictures ([onAndroidArt]), after [optimizeAndroid]s. */
    suspend fun androidArtChanged() = withContext(NonCancellable) { onAndroidArt() }

    /**
     * After a Reset of [paths] (home-relative art and info files): removes each slot folder of theirs (`.media/<slot>/`,
     * `.media/info/`) that is left empty, then each of their `.media` folders left empty (NX Redux's `rmdir` after its
     * deletes). A folder that still holds anything is never removed.
     */
    suspend fun removeEmptyArtDirs(paths: Collection<String>) {
        val slotFolders = ArtSlot.entries.map { it.folder }.toSet() + LEGACY_BOX2D_FOLDER + INFO_FOLDER
        val dirs = paths.map { it.split('/').dropLast(1) }.toSet()
        val slots = dirs.filter { it.size >= 2 && it[it.size - 2] == ".media" && it.last() in slotFolders }
        val medias = dirs.mapNotNull { d -> d.lastIndexOf(".media").takeIf { it >= 0 }?.let { d.take(it + 1) } }.toSet()
        for (d in slots + medias) {
            if (guard { source.findDir(home, d.dropLast(1))?.let { source.deleteEmptyDirectory(it, d.last()) } } == true) diskGeneration++
        }
    }

    /**
     * The info files in [ref]'s art target, through a fresh [Listings] per call as [artOnDisk]: a write never bumps
     * [diskGeneration], so a running job's listings (art folders only) are not dropped for each game's info.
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
                val dir = Listings().dir(at.infoSegments) ?: continue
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
            val dir = Listings().ensure(t.infoSegments) ?: return@guard false
            onWritten(listOf(t.infoPath to null))
            source.writeText(dir, t.infoName, text)
        } == true

        override suspend fun deleteAndroid(ref: LibraryGameRef): Boolean {
            if (!ref.android || androidPath(ref) == null) return false
            return androidArt?.deleteInfo(ref.fileName) == true
        }
    }

    /**
     * Deletes the Android games console's pictures the app wrote ([AndroidArtStore.appWritten]; and their hero marks):
     * every one ([slots] null), else [appIds]' pictures in [slots]' file slots; then rebuilds the console when any went.
     * How many. One the user put there by hand is kept.
     */
    suspend fun deleteAndroidArt(slots: Set<ArtSlot>? = null, appIds: Collection<String> = emptyList()): Int {
        val store = androidArt ?: return 0
        guard { store.load() }
        val deleted = if (slots == null) guard { store.deleteAll() } ?: 0 else {
            val files = slots.mapTo(HashSet()) { it.fileSlot }.intersect(AndroidArtStore.STORED)
            appIds.sumOf { id -> files.sumOf { slot -> guard { store.deleteWritten(id, slot) } ?: 0 } }
        }
        if (deleted > 0) { diskGeneration++; onAndroidArt() }
        return deleted
    }

    /**
     * [ref]'s typed art files in the home tree (an extra's: its home console folder's, then its mirror's) as they are,
     * read as the scanner reads them; null when absent (after a Reset). An extra's own `.media` is not read here:
     * [indexArt] keeps the index's refs to it. [heroes] false: [ArtRefs.heroShot] is not looked up in the written-art
     * log (a caller holding the log's lock, Reset's before pass, whose refs are only compared).
     */
    suspend fun artOnDisk(ref: LibraryGameRef, heroes: Boolean = true): ArtRefs =
        ArtPaths.targetOrNull(ref)?.let { artOnDisk(ref, it, Listings(), heroes) } ?: ArtRefs()

    /** An extra folder's game's files still in its home mirror ([ArtPaths.mirrorOrNull]); none for a home game. */
    internal suspend fun mirrorOnDisk(ref: LibraryGameRef): ArtRefs =
        ArtPaths.mirrorOrNull(ref)?.takeIf { it != ArtPaths.targetOrNull(ref) }?.let { artOnDisk(it, Listings(), heroes = false) } ?: ArtRefs()

    /**
     * Called after a fetch reported [ref]'s art ([onArt]), with [ref]'s home tree art before the fetch's writes: the
     * controller refreshes the other games whose art is the same files.
     */
    internal var onSharedArt: suspend (ref: LibraryGameRef, before: ArtRefs) -> Unit = { _, _ -> }

    /**
     * [t]'s slots on disk ([artOnDisk]); for an extra folder's game, each slot [t] has no file in is its home mirror's
     * ([ArtPaths.mirrorOrNull]), read until its files are moved home ([ExtraArtMove]).
     */
    private suspend fun artOnDisk(ref: LibraryGameRef, t: ArtTarget, ls: Listings, heroes: Boolean = true): ArtRefs {
        val mine = artOnDisk(t, ls, heroes)
        val mirror = ArtPaths.mirrorOrNull(ref)?.takeIf { it != t } ?: return mine
        return mine.orElse(artOnDisk(mirror, ls, heroes))
    }

    /**
     * Held by a run's write into a pick slot (with its pick check right before it) and its index update, and by a
     * pick's write ([writePick]): a pick made while the game is fetched lands either before the run's check (the run
     * leaves the slot) or after the run's write (the pick replaces it), never under it.
     */
    private val pickWrites = Mutex()

    /**
     * Bumped by each pick's write and each Reset delete: a run's [Listings] made before it may not know the folders or
     * files made, or still hold ones removed.
     */
    @Volatile private var diskGeneration = 0

    /** Changes with each pick's write, Delete, Reset delete and Optimize conversion ([diskGeneration]). */
    internal val diskWrites: Long get() = diskGeneration.toLong()

    /**
     * One run's slot folders and their listings: each folder is found (a provider query per path segment) and listed at
     * most once per run (a console's games share them), then kept in step with the run's own writes, deletes and
     * folders made. A pick's write or a Reset delete since ([diskGeneration]) drops what was kept. Per call of [run] (or of a public read),
     * never shared.
     */
    private inner class Listings {
        private val map = HashMap<String, MutableList<Entry>>()
        /** Folders below the home by their segments; null = not there when looked up. */
        private val dirs = HashMap<List<String>, ContentRef?>()
        private var writable = false
        private var generation = diskGeneration

        private fun dropIfChanged() {
            if (generation == diskGeneration) return
            drop()
        }

        fun drop() { map.clear(); dirs.clear(); generation = diskGeneration }

        /** The folder at [segments] was found or made earlier in this run (it may be gone since). */
        fun cached(segments: List<String>): Boolean = dirs[segments] != null

        suspend fun of(dir: ContentRef): List<Entry> {
            dropIfChanged()
            return map.getOrPut(dir.value) {
                (tryOrNull { source.listChildren(dir) } ?: emptyList()).toMutableList()
            }
        }
        // Ignoring case: on case-insensitive storage a write over `X.PNG` as `X.png` is the same file.
        fun wrote(dir: ContentRef, e: Entry) { map[dir.value]?.let { l -> l.removeAll { it.name.equals(e.name, ignoreCase = true) }; l += e } }
        fun deleted(dir: ContentRef, name: String) { map[dir.value]?.removeAll { it.name == name } }

        /** The existing folder at [segments] below the home ([findDir]), or null; nothing created. */
        suspend fun dir(segments: List<String>): ContentRef? {
            dropIfChanged()
            if (segments.isEmpty()) return home
            if (dirs.containsKey(segments)) return dirs[segments]
            val parent = dir(segments.dropLast(1)) ?: return null
            return source.child(parent, segments.last())?.takeIf { it.isDirectory }?.ref.also { dirs[segments] = it }
        }

        /** The folder at [segments] below the home, made as needed ([ensurePath]); null when it cannot be. */
        suspend fun ensure(segments: List<String>): ContentRef? {
            dropIfChanged()
            dirs[segments]?.let { return it }
            if (!writable) { if (!source.canWrite(home)) return null; writable = true }
            var dir = home
            for (i in segments.indices) {
                val key = segments.subList(0, i + 1).toList()
                dir = dirs[key] ?: run {
                    val existing = source.child(dir, segments[i])
                    when {
                        existing == null -> source.createDirectory(dir, segments[i])?.takeIf { it.isDirectory }?.ref
                        existing.isDirectory -> existing.ref
                        else -> null   // a file is in the way
                    }
                }?.also { dirs[key] = it } ?: return null
            }
            return dir
        }
    }

    /**
     * [t]'s slots on disk (the 2D box: `boxart2d/`, else the legacy `box2d/`; never `grid/`); the `.media`
     * folder is found once. [ArtRefs.heroShot]: the screenshot is a hero ([LoggedArt.hero]: its written-art origin is
     * SteamGridDB, or a moved hand-placed hero); not looked up without [heroes].
     */
    private suspend fun artOnDisk(t: ArtTarget, ls: Listings, heroes: Boolean = true): ArtRefs {
        guard { ls.dir(t.mediaSegments) } ?: return ArtRefs()
        suspend fun entry(folder: String): Entry? = guard {
            val dir = ls.dir(t.mediaSegments + folder) ?: return@guard null
            filesIn(dir, t.base, ls).firstOrNull()
        }
        suspend fun slot(folder: String): String? = entry(folder)?.artRef()?.value
        val shot = entry(ArtSlot.SCREENSHOT.folder)
        val heroShot = heroes && shot != null &&
            guard { logged.hero((t.segments(ArtSlot.SCREENSHOT) + shot.name).joinToString("/")) } == true
        return ArtRefs(
            boxart = slot(ArtSlot.BOX_3D.folder), box2d = slot(ArtSlot.BOX_2D.folder) ?: slot(LEGACY_BOX2D_FOLDER),
            screenshot = shot?.artRef()?.value, wheel = slot(ArtSlot.WHEEL.folder), mix = slot(ArtSlot.MIX.folder), square = slot(ArtSlot.SQUARE.folder),
            landscape = slot(ArtSlot.LANDSCAPE.folder), portrait = slot(ArtSlot.PORTRAIT.folder), hero = slot(ArtSlot.HERO.folder),
            heroShot = heroShot,
        )
    }

    /**
     * [dir]'s files named `<base>.<png|jpg|jpeg|webp>` (the extension in any case, as the scanner matches it), best
     * first (`.png`, `.jpg`, `.jpeg`, `.webp`), from the run's listing of [dir] ([Listings]). An empty or failed listing (a provider
     * fault) falls back to the exact lower-case names.
     */
    private suspend fun filesIn(dir: ContentRef, base: String, ls: Listings): List<Entry> {
        val listed = ls.of(dir)
        if (listed.isEmpty()) return DISK_EXTS.mapNotNull { ext -> source.child(dir, "$base.$ext")?.takeIf { !it.isDirectory } }
        return listed.filter { !it.isDirectory && extRank(it.name, base) >= 0 }.sortedBy { extRank(it.name, base) }
    }

    /** The ref of [base]'s best file in [dir] ([filesIn]), or null. */
    private suspend fun fileIn(dir: ContentRef, base: String, ls: Listings): String? = filesIn(dir, base, ls).firstOrNull()?.ref?.value

    /**
     * A ROM game: asks [known] in order (those in [stopped] left out) only for the kinds it lacks (box: each source's
     * box slots in its hit order; screenshot), each kind from the first hit that downloads and fits; a source that
     * throws [SourceStop] is [stop]ped and the next one asked. A grid is written as the 2D box ([fileSlot], asked with
     * the box). A DONE names the sources
     * that wrote ([doneReason]); a PARTIAL names what is missing ([NO_BOX], [NO_SCREENSHOT]). Without [replace], art
     * already on disk counts (placed since the last scan: never overwritten, and reported when it completes the game).
     * DONE = every wanted kind written, PARTIAL = some, NOT_FOUND = none; null = nothing written, and every source
     * relevant to what it lacks (one with a slot it wants) stopped, this game or before (it stays waiting). Under
     * [replace], a box written removes the app's own (logged) files of the higher box slots this run did not write, so a
     * stale one cannot stay in front of it; hand-placed files stay.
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
     * never fetched or rebuilt. An app-built mix ([appMix]) is built again when this game's run wrote one of its inputs
     * ([MIX_INPUTS]); a downloaded one never is.
     */
    private suspend fun scrape(
        ref: LibraryGameRef, known: List<ArtSource>, stopped: Set<String>, replace: Boolean, wide: Boolean,
        listed: Map<String, Set<ArtSlot>>, ls: Listings, downloading: suspend () -> Unit, stop: (ArtSource, SourceStop) -> Unit,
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
        val before = artOnDisk(ref, target, ls)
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
                    writeSlot(target, hit.slot, fitted, hit.origin, replace, ls)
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
                    if (replace) removeStaleHigherBoxes(target, slot.fileSlot, wrote, picks, ls)
                }
                // The 2D box picked: the 3D box beside it under Replace (nothing above it to remove).
                if (!storageFailed && want3d) firstWritten(hits.filter { it.slot == ArtSlot.BOX_3D })?.let { want3d = false; writers += src.shortLabel }
                if (!storageFailed && want2d) firstWritten(BOX_2D_SLOTS.flatMap { k -> hits.filter { it.slot == k } })?.let {
                    want2d = false; writers += src.shortLabel
                    if (needBox) { needBox = false; got++; if (replace) removeStaleHigherBoxes(target, ArtSlot.BOX_2D, wrote, picks, ls) }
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
        val buildMix = wantMix && !mixStopped && (before.mix == null || appMix(target, ls))
        // An app-built mix is built again when this run wrote one of its inputs, so one made from partial art is not
        // left stale; a downloaded or picked one never is.
        val remakeMix = mixOn && !wantMix && !mixFetched && ArtSlot.MIX !in picks && wrote.any { it in MIX_INPUTS } && appMix(target, ls)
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
                val art = indexArt(ref, before, artOnDisk(ref, target, if (now != picksAtStart) Listings() else ls), picked = now - picksAtStart)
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
    private fun unlisted(src: ArtSource, slots: Set<ArtSlot>, listed: Map<String, Set<ArtSlot>>): Set<ArtSlot> {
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
    private fun recordOptions(hits: List<ArtHit>, options: MutableList<ArtOption>): Boolean {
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
     * extra folder's game gets it in its home console folder, never in the folder. An app-built mix ([appMix]) is built
     * again when Mix is on and a mix input changed. The art for the index ([indexArt], the pick winning its slot); null when
     * the image cannot be read or the write failed.
     */
    suspend fun writePick(ref: LibraryGameRef, slot: ArtSlot, image: ByteArray, option: ArtOption): ArtRefs? {
        if (option.slot.fileSlot != slot) return null
        if (ref.android) return writeAndroidPick(ref, slot, image, option)
        val target = ArtPaths.targetOrNull(ref) ?: return null
        val fitted = fitFor(option.slot, image) ?: return null
        return pickWrites.withLock {
            val ls = Listings()
            val before = artOnDisk(ref, target, ls)
            val wrote = try { writeSlot(target, option.slot, fitted, option.origin, replace = true, ls) } finally { diskGeneration++ }
            if (!wrote) return@withLock null
            if (slot in MIX_INPUTS && extras().mix && pixels != null && appMix(target, ls)) makeMix(ref, target, before, mapOf(slot to fitted.bytes), ls)
            indexArt(ref, before, artOnDisk(ref, target, ls), picked = setOf(slot))
        }
    }

    /**
     * An Android game's pick: [image] fitted to the hit kind's cap, stored in [slot] of [androidArt], its mix built again while Mix is on ([makeAndroidMix], under the same lock), then the
     * console rebuilt ([onAndroidArt]). An empty [ArtRefs] (the console reads the
     * store, not the index); null for a slot the store has none of, or when the image cannot be read or stored.
     */
    private suspend fun writeAndroidPick(ref: LibraryGameRef, slot: ArtSlot, image: ByteArray, option: ArtOption): ArtRefs? {
        val store = androidArt ?: return null
        if (slot !in AndroidArtStore.SLOTS) return null
        val fitted = fitFor(option.slot, image) ?: return null
        pickWrites.withLock {
            guard { store.write(ref.fileName, slot, fitted.bytes) } ?: return null
            if (slot in MIX_INPUTS && androidHave(ref)?.let { it.needMix && it.mixInput } == true) makeAndroidMix(ref, store)
        }
        withContext(NonCancellable) { onAndroidArt() }
        return ArtRefs()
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
            diskGeneration++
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
            val ls = Listings()
            val before = artOnDisk(ref, target, ls)
            val gone = ArrayList<String>()
            var failed = false
            try {
                for (segments in folders) {
                    val dir = guard { ls.dir(segments) } ?: continue
                    for (e in guard { filesIn(dir, target.base, ls) }.orEmpty()) {
                        if (guard { source.delete(dir, e.name) } == true) { ls.deleted(dir, e.name); gone += (segments + e.name).joinToString("/") } else failed = true
                    }
                }
            } finally {
                if (gone.isNotEmpty()) withContext(NonCancellable) { diskGeneration++; guard { logged.remove(gone) } }
            }
            if (failed) null else indexArt(ref, before, artOnDisk(ref, target, ls))
        }
    }

    /** An option's image (not paced): as the fetch downloads it, a miss is null and no connection pauses ([JobPause]). */
    suspend fun downloadImage(url: String): ByteArray? = download(url)

    /**
     * Makes and writes [ref]'s mix ([MixCompositor]) from its screenshot (never a hero: [ArtRefs.heroShot]), box (3D,
     * else 2D) and wheel: each
     * the image just written ([fresh]) or else the file it has (the home tree's, or an extra folder's own `.media`), a
     * missing one left out and one that cannot be read or decoded (out of memory included) left out with a [warn]. As
     * NX Redux, no mix without a screenshot or a box (the wheel alone makes none). Written as the other art (logged
     * first, through a part file). False, with a [warn], when it could not be made or saved.
     */
    private suspend fun makeMix(ref: LibraryGameRef, t: ArtTarget, before: ArtRefs, fresh: Map<ArtSlot, ByteArray>, ls: Listings): Boolean {
        val codec = pixels ?: return false
        val now = indexArt(ref, before, artOnDisk(ref, t, ls))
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
            writeSlot(t, ArtSlot.MIX, mix, ArtOrigin(MIX_ORIGIN), replace = true, ls)
                .also { if (!it) warn("mix: could not save it for a ${ref.tag} game") }
        } catch (e: JobPause) { throw e } catch (e: CancellationException) { throw e } catch (_: Exception) {
            warn("mix: could not save it for a ${ref.tag} game"); false
        }
    }

    /**
     * [t]'s mix on disk was built by the app: its best file's written-art origin is [MIX_ORIGIN]. A downloaded or picked
     * mix (logged with its source) and a hand-placed one (not logged) are not.
     */
    private suspend fun appMix(t: ArtTarget, ls: Listings): Boolean = guard {
        val segments = t.segments(ArtSlot.MIX)
        val dir = ls.dir(segments) ?: return@guard null
        val e = filesIn(dir, t.base, ls).firstOrNull() ?: return@guard null
        logged.origin((segments + e.name).joinToString("/"))?.source == MIX_ORIGIN
    } ?: false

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
    private fun mixMade(): Boolean = extras().mix && pixels != null

    /**
     * [ref]'s (an Android game's) pictures as [androidArt] has them: a box always (the boxes it lacks are
     * [androidLacks]'s, against what no source had), landscape art standing in for a missing screenshot as a ROM's does
     * ([ArtHave.of]), the mix needed when [mixMade] and the user has not deleted it (a pick of the mix slot); null
     * without a store or when it cannot be read.
     */
    private suspend fun androidHave(ref: LibraryGameRef): ArtHave? = androidArt?.let { store ->
        val needMix = mixMade() && ArtSlot.MIX !in picked(ref.gamePath)
        guard {
            store.load()
            val art = ArtRefs(
                boxart = store.art(ref.fileName, ArtSlot.BOX_3D)?.value, box2d = store.art(ref.fileName, ArtSlot.BOX_2D)?.value, screenshot = store.art(ref.fileName, ArtSlot.SCREENSHOT)?.value,
                wheel = store.art(ref.fileName, ArtSlot.WHEEL)?.value, mix = store.art(ref.fileName, ArtSlot.MIX)?.value,
                heroShot = store.heroShot(ref.fileName), landscape = store.art(ref.fileName, ArtSlot.LANDSCAPE)?.value,
            )
            ArtHave.of(art, needMix).copy(box = true)
        }
    }

    /** An Android game with a stored screenshot whose mix is all it lacks: Mix is on, no mix stored, an input there. */
    private suspend fun androidMixOnly(ref: LibraryGameRef): Boolean = androidHave(ref)?.let { it.screenshot && !it.complete } == true

    /**
     * Builds [ref]'s (an Android game's) mix when one is needed and missing and it has an input ([androidHave]), under
     * the lock a pick's write takes ([makeAndroidMix] takes none), then rebuilds the console ([onAndroidArt]); true
     * when one was made.
     */
    private suspend fun ensureAndroidMix(ref: LibraryGameRef): Boolean {
        val store = androidArt ?: return false
        val made = pickWrites.withLock {
            androidHave(ref)?.let { it.needMix && !it.mix && it.mixInput } == true && makeAndroidMix(ref, store)
        }
        if (made) withContext(NonCancellable) { onAndroidArt() }
        return made
    }

    /**
     * Makes and stores [ref]'s (an Android game's) mix ([MixCompositor]) from its stored screenshot (never a hero:
     * [AndroidArtStore.heroShot]), box (3D, else 2D) and wheel ([AndroidArtStore.read]), a missing one left out and one that cannot
     * be decoded (out of memory included) left out with a [warn]. As [makeMix], none without a screenshot or a box.
     * Only while Mix is on ([mixMade]). False, with a [warn] (no paths), when it could not be made or stored. The caller
     * holds [pickWrites] and rebuilds the console after ([onAndroidArt]).
     */
    private suspend fun makeAndroidMix(ref: LibraryGameRef, store: AndroidArtStore): Boolean {
        val codec = pixels?.takeIf { extras().mix } ?: return false
        var warned = false
        suspend fun image(slot: ArtSlot): ArgbImage? {
            val bytes = lenient { store.read(ref.fileName, slot) }?.takeIf { it.isNotEmpty() && it.size < MIX_INPUT_MAX } ?: return null
            return lenient { codec.decode(bytes) }
                ?: run { warn("mix: could not decode the ${slot.folder} of an Android game"); warned = true; null }
        }
        val shot = if (guard { store.heroShot(ref.fileName) } != false) null else image(ArtSlot.SCREENSHOT)
        val box = image(ArtSlot.BOX_3D) ?: image(ArtSlot.BOX_2D)
        if (shot == null && box == null) { if (!warned) warn("mix: no screenshot or box for an Android game"); return false }
        val wheel = image(ArtSlot.WHEEL)
        val mix = lenient { MixCompositor.create(shot, box, wheel)?.let { encodeMix(codec, it) } }
        if (mix == null) { warn("mix: could not make it for an Android game"); return false }
        return (guard { store.write(ref.fileName, ArtSlot.MIX, mix.bytes) } != null)
            .also { if (!it) warn("mix: could not save it for an Android game") }
    }

    /**
     * A ROM with a box and a screenshot whose mix is all it lacks (of the kinds [ArtHave] counts), and none of [known] has mixes (no
     * ScreenScraper): its mix is built from its files without asking any source.
     */
    private suspend fun mixOnlyLocal(ref: LibraryGameRef, known: List<ArtSource>): Boolean =
        !ref.android && ref.have.box && ref.have.screenshot && !ref.have.copy(needMix = mixMade()).complete && known.none { ArtSlot.MIX in it.slots }

    /**
     * An Android game: ScreenScraper's lookup ([ScreenScraperSource.androidScreenshot]), then SteamGridDB by the app's
     * label, writing what the app lacks of every kind switched on, as a ROM game's fetch does and from the same sources
     * in the same order: from ScreenScraper's one answer its `ss` screenshot, its box (3D, else 2D), its 2D box and its
     * wheel ([androidWants]); from SteamGridDB the square, landscape, portrait and hero art ([RIDE_ALONG]) and the wheel
     * still missing (its logos). Each kind only while its switch is on, not picked or deleted by the user, and, without
     * [replace], not stored and not remembered as one no source had ([GameInfoStore.sgdbNone]: SteamGridDB's kinds as
     * for a ROM, and the boxes and wheel once ScreenScraper, and for the wheel SteamGridDB too, answered without one). An
     * app lacking only SteamGridDB's kinds asks SteamGridDB alone. The same lookup's screenshots, boxes and wheels are its
     * options ([onOptions]); [wide] also records SteamGridDB's logos and every switched-on kind as options. While Mix is
     * on, the app's mix is built once its kinds are written: again when this run wrote one of its inputs, else when none
     * is stored. A stored hero screenshot is left as it is. A failed store write is this game's error (never the home
     * tree's pause). Null when the source it waits on stopped ([stop]).
     */
    private suspend fun scrapeAndroid(
        ref: LibraryGameRef, stopped: Set<String>, replace: Boolean, wide: Boolean, listed: Map<String, Set<ArtSlot>>,
        downloading: suspend () -> Unit, stop: (ArtSource, SourceStop) -> Unit,
        found: suspend (gamePath: String, options: List<ArtOption>) -> Unit, flush: suspend () -> Unit,
    ): Pair<ItemStatus, String?>? {
        val store = androidArt ?: return ItemStatus.SKIPPED to NO_SOURCE
        val ss = ss?.takeIf { it.enabled }
        val sg = sgdbSource?.takeIf { it.enabled }
        if (ss == null && sg == null) return ItemStatus.SKIPPED to NO_SOURCE
        val ex = extras()
        val picks = picked(ref.gamePath)
        val none = if (replace || wide) emptySet() else info?.sgdbNone(ref).orEmpty()
        fun stored(k: ArtSlot) = guard { store.art(ref.fileName, k) } != null
        val wantRide = if (sg == null) HashSet() else RIDE_ALONG.filterTo(HashSet()) { k ->
            ex.fetches(k) && k in sg.slots && k !in picks && (replace || !stored(k)) && k !in none
        }
        // Under Replace every kind switched on, as for a ROM game (a picked one excepted).
        val lacks = if (replace) androidWants(ref, ArtRefs(), picks = picks) else androidLacksFrom(ref, none, picks, ::stored)
        var needBox = ArtSlot.BOX_3D in lacks
        var want2d = ArtSlot.BOX_2D in lacks
        var wantWheel = ArtSlot.WHEEL in lacks
        // The 2D box picked: the 3D box beside it under Replace, as for a ROM game.
        var want3d = replace && ss != null && ArtSlot.BOX_2D in picks && ArtSlot.BOX_3D !in picks
        val needShot = ArtSlot.SCREENSHOT !in picks && (replace || androidHave(ref)?.screenshot != true)
        val askSs = ss != null && (if (wide) unlisted(ss, ss.slots, listed).isNotEmpty() else needShot || needBox || want2d || want3d || wantWheel)
        if (!wide && !askSs && wantRide.isEmpty() && !(wantWheel && sg != null)) {
            ensureAndroidMix(ref)
            // Its screenshot is lacked, but only ScreenScraper has those.
            return ItemStatus.SKIPPED to (if (needShot && ss == null) NO_SOURCE else HAS_ART)
        }
        val options = ArrayList<ArtOption>()
        /** Per source, the kinds it answered for in this run: their lists are whole ([onOptions]). */
        val complete = HashMap<String, Set<ArtSlot>>()
        var paused: JobPause? = null
        /** ScreenScraper's screenshot result, when it was asked. */
        var result: Pair<ItemStatus, String?>? = null
        /** Records [hits] and reports the options so far ([found]) when they added any. */
        suspend fun record(hits: List<ArtHit>) { if (recordOptions(hits, options)) found(ref.gamePath, options.toList()) }
        val ids = LinkedHashMap<String, String>()
        /** The kinds a source answered for (SteamGridDB's, and [ANDROID_SS_KINDS] once no source left to ask), and those had. */
        val answered = HashSet<ArtSlot>()
        val had = HashSet<ArtSlot>()
        /** ScreenScraper answered without a wheel while one was wanted: SteamGridDB's logos decide whether none is had. */
        var ssNoWheel = false
        var ssStopped = false
        var sgStopped = false
        var offered = false
        var storeFailed = false
        /** Kinds written by this run (the screenshot's own write excepted). */
        val wrote = HashSet<ArtSlot>()
        var shotWrote = false
        /** The sources that wrote a kind, in order (the Done reason). */
        val writers = LinkedHashSet<String>()
        /** Writes [kind] from the first of [hits] that downloads and fits; true when written. */
        suspend fun write(kind: ArtSlot, hits: List<ArtHit>, src: ArtSource): Boolean {
            if (storeFailed || hits.isEmpty()) return false
            if (!offered) { offered = true; downloading(); flush() }
            return when (writeAndroidKind(store, ref, kind, hits)) {
                true -> { wrote += kind; writers += src.shortLabel; true }
                null -> { storeFailed = true; false }
                false -> false
            }
        }
        try {
            if (askSs) {
                if (ss.id in stopped) {
                    // The screenshot waits for it; the other kinds still come from SteamGridDB.
                    if (needShot) return null
                    ssStopped = true
                } else {
                    flush()
                    val hit = try { ss.androidScreenshot(ref.name, withMatch(ref).match) } catch (e: SourceStop) { stop(ss, e); return null }
                    val hits = when (hit) {
                        is AndroidHit.Screenshot -> { hit.gameId?.let { ids[SourceId.SS] = it }; ss.androidHits(hit.medias, hit.gameId) }
                        is AndroidHit.NoScreenshot -> { hit.gameId?.let { ids[SourceId.SS] = it }; ss.androidHits(hit.medias, hit.gameId) }
                        AndroidHit.None, AndroidHit.Unread -> emptyList()
                    }
                    record(hits)
                    fun of(k: ArtSlot) = hits.filter { it.slot == k }
                    // Its one answer has every media of the app: a box kind it lacks is one it has none of. An answer
                    // that could not be read proves nothing: asked again next time.
                    if (hit != AndroidHit.Unread) {
                        complete[ss.id] = ss.slots
                        answered += ArtSlot.BOX_3D; answered += ArtSlot.BOX_2D
                        ssNoWheel = wantWheel && of(ArtSlot.WHEEL).isEmpty()
                    }
                    for (k in ANDROID_SS_KINDS) if (of(k).isNotEmpty()) had += k
                    // As a ROM's box chain: the 3D box, else the 2D one (when the 2D box is not its own download).
                    // Under Replace a 2D box written as its box takes the place of the older 3D one, which is drawn first.
                    if (needBox && write(ArtSlot.BOX_3D, of(ArtSlot.BOX_3D), ss)) needBox = false
                    if (needBox && !want2d && write(ArtSlot.BOX_2D, of(ArtSlot.BOX_2D), ss)) { needBox = false; if (replace) removeStaleAndroid3d(store, ref) }
                    if (want3d && write(ArtSlot.BOX_3D, of(ArtSlot.BOX_3D), ss)) want3d = false
                    if (want2d && write(ArtSlot.BOX_2D, of(ArtSlot.BOX_2D), ss)) {
                        want2d = false
                        if (needBox) { needBox = false; if (replace) removeStaleAndroid3d(store, ref) }
                    }
                    if (wantWheel && write(ArtSlot.WHEEL, of(ArtSlot.WHEEL), ss)) wantWheel = false
                    result = when {
                        storeFailed -> ItemStatus.ERROR to "Couldn't save the art"
                        hit == AndroidHit.None || hit == AndroidHit.Unread -> ItemStatus.NOT_FOUND to null
                        // Its screenshot had: the kinds written decide, below.
                        !needShot -> null
                        hit is AndroidHit.Screenshot -> writeAndroidShot(store, ref, hit.url, { downloading(); flush() }, ss).also {
                            if (it.first == ItemStatus.DONE && it.second != null) { shotWrote = true; writers += ss.shortLabel }
                        }
                        else -> ItemStatus.NOT_FOUND to "No artwork"
                    }
                }
            }
            // The wide pass asks once for every kind offered as an option (its logos too); the kinds lacked are written
            // from that answer.
            val logos = wantWheel && sg != null && ArtSlot.WHEEL in sg.slots
            val sgSlots = when {
                sg == null -> emptySet()
                wide -> unlisted(sg, ANDROID_SGDB_SLOTS.filterTo(HashSet()) { ex.fetches(it) && it in sg.slots }, listed)
                logos -> wantRide + ArtSlot.WHEEL
                else -> wantRide
            }
            if (sg != null && sgSlots.isNotEmpty() && !storeFailed) {
                if (sg.id in stopped) sgStopped = true else try {
                    flush()
                    val a = sg.findAnswered(withMatch(ref), sgSlots)
                    complete[sg.id] = a.answered intersect sgSlots
                    a.answered.filterTo(answered) { it in RIDE_ALONG }
                    a.hits.mapNotNullTo(had) { h -> h.slot.takeIf { it in RIDE_ALONG || it == ArtSlot.WHEEL } }
                    noteIds(a.hits, ids)
                    record(a.hits)
                    for (k in RIDE_ALONG) if (k in wantRide) write(k, a.hits.filter { it.slot == k }, sg)
                    val wheels = a.hits.filter { it.slot == ArtSlot.WHEEL }
                    if (wantWheel && write(ArtSlot.WHEEL, wheels, sg)) wantWheel = false
                    // No wheel from ScreenScraper (or no ScreenScraper) and none from SteamGridDB: none to ask for again.
                    if ((ssNoWheel || ss == null) && ArtSlot.WHEEL in a.answered && wheels.isEmpty()) answered += ArtSlot.WHEEL
                } catch (e: SourceStop) { stop(sg, e); sgStopped = true }
            } else if (ssNoWheel && (sg == null || ArtSlot.WHEEL !in sg.slots)) answered += ArtSlot.WHEEL
        } catch (p: JobPause) { paused = p }
        saveIds(ref, ids)
        if (ArtSlot.WHEEL in had) answered += ArtSlot.WHEEL
        if (!wide) rememberSgdbAnswer(ref, answered, had)
        // Its mix from what it has now: built again when this run wrote one of its inputs, else only when none is stored.
        val inputs = shotWrote || wrote.any { it in MIX_INPUTS }
        val mixed = pickWrites.withLock {
            androidHave(ref)?.let { it.needMix && it.mixInput && (inputs || !it.mix) } == true && makeAndroidMix(ref, store)
        }
        if (shotWrote || wrote.isNotEmpty() || mixed) withContext(NonCancellable) { onAndroidArt() }
        val lists = complete.filterValues { it.isNotEmpty() }
        if (options.isNotEmpty() || lists.isNotEmpty()) withContext(NonCancellable) { onOptions(ref.gamePath, options, lists) }
        paused?.let { throw it }
        if (storeFailed) return ItemStatus.ERROR to "Couldn't save the art"
        val r = result
        if (r?.first == ItemStatus.ERROR) return r
        val reason = writers.joinToString(", ").ifEmpty { null }
        if (r?.first == ItemStatus.DONE) return ItemStatus.DONE to reason
        // Its screenshot had: Done when a source wrote a kind it lacked.
        if (!needShot) return when {
            writers.isNotEmpty() -> ItemStatus.DONE to reason
            r != null -> r
            ssStopped || sgStopped -> null
            else -> ItemStatus.NOT_FOUND to (if (offered) "No artwork" else null)
        }
        // No real screenshot came: landscape art stands in for it, as for a ROM game.
        val landscape = stored(ArtSlot.LANDSCAPE)
        val shot = stored(ArtSlot.SCREENSHOT)
        return when {
            landscape && !shot -> ItemStatus.DONE to doneReason(writers, standInOnly = true)
            writers.isNotEmpty() -> ItemStatus.PARTIAL to NO_SCREENSHOT
            r != null -> r
            sgStopped -> null
            else -> ItemStatus.NOT_FOUND to (if (offered) "No artwork" else null)
        }
    }

    /**
     * Removes [ref]'s (an Android game's) 3D box the app wrote, unless the user picked it (read under the lock a pick's
     * write takes); one put there by hand stays, as a ROM's does.
     */
    private suspend fun removeStaleAndroid3d(store: AndroidArtStore, ref: LibraryGameRef) = pickWrites.withLock {
        if (ArtSlot.BOX_3D !in picked(ref.gamePath)) guard { store.deleteWritten(ref.fileName, ArtSlot.BOX_3D) }
    }

    /** [androidWants] for [ref] with the pictures [stored] says its art store has. */
    private fun androidLacksFrom(ref: LibraryGameRef, none: Set<ArtSlot>, picks: Set<ArtSlot>, stored: (ArtSlot) -> Boolean): Set<ArtSlot> {
        fun ref(k: ArtSlot) = if (stored(k)) "" else null
        return androidWants(ref, ArtRefs(boxart = ref(ArtSlot.BOX_3D), box2d = ref(ArtSlot.BOX_2D), wheel = ref(ArtSlot.WHEEL)), none, picks)
    }

    /**
     * Writes [ref]'s (an Android game's) [kind] from the first of [hits] that downloads and fits, unless the user picked
     * or deleted the kind meanwhile (read under the lock a pick's write takes). True when one was written, false when
     * none could be had, null when the store could not write it.
     */
    private suspend fun writeAndroidKind(store: AndroidArtStore, ref: LibraryGameRef, kind: ArtSlot, hits: List<ArtHit>): Boolean? {
        for (hit in hits) {
            val image = hit.bytes?.takeIf { it.isNotEmpty() } ?: download(hit.url) ?: continue
            val fitted = fitFor(kind, image) ?: continue
            return pickWrites.withLock {
                if (kind in picked(ref.gamePath)) false
                else guard { store.write(ref.fileName, kind, fitted.bytes) }?.let { true }
            }
        }
        return false
    }

    /**
     * Downloads [url], fits it to the screenshot cap and stores it as [ref]'s screenshot (not a hero); the caller builds
     * its mix and refreshes the console. Done with [ss]'s label when written, Done with none when the user picked a
     * screenshot meanwhile.
     */
    private suspend fun writeAndroidShot(
        store: AndroidArtStore, ref: LibraryGameRef, url: String, downloading: suspend () -> Unit, ss: ScreenScraperSource,
    ): Pair<ItemStatus, String?> {
        downloading()
        val image = download(url) ?: return ItemStatus.ERROR to "Couldn't download the art"
        val fitted = guard { fitter.fit(image, ArtCaps.of(ArtSlot.SCREENSHOT)) } ?: return ItemStatus.ERROR to "Couldn't make the art"
        // A pick made while this game was fetched wins its slot (read under the lock its write takes).
        val wrote = pickWrites.withLock {
            if (ArtSlot.SCREENSHOT in picked(ref.gamePath)) return@withLock false
            guard { store.write(ref.fileName, ArtSlot.SCREENSHOT, fitted.bytes) } ?: return ItemStatus.ERROR to "Couldn't save the art"
            true
        }
        return ItemStatus.DONE to (if (wrote) doneReason(listOf(ss.shortLabel), standInOnly = false) else null)
    }

    /**
     * An image (not paced): the body of a 200, else null (that art type is skipped). No answer (-1) is tried again once
     * after [OFFLINE_RETRY_MS], then pauses the job ([NO_CONNECTION]): the game stays waiting instead of "No artwork". A
     * 429 or 5xx is tried again once after [BUSY_RETRY_MS]. A provider exception is a miss.
     */
    private suspend fun download(url: String): ByteArray? {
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
     * Writes the file of a [kind] hit in its folder ([fileSlot]: a grid is a 2D box) in [img]'s
     * encoding; logs its path (with [origin]) first, so a write cut short is still
     * resettable. Without [replace] a slot that already has a file (any extension, any case) is never written (the
     * has-art rule keeps such a slot from being asked for; this holds it here too) and counts as written. Under [replace],
     * a successful write removes the slot's file in the other extensions, so a stale one cannot win the scan.
     * False when the write failed.
     */
    private suspend fun writeSlot(t: ArtTarget, kind: ArtSlot, img: FittedImage, origin: ArtOrigin, replace: Boolean, ls: Listings): Boolean {
        val slot = kind.fileSlot
        val segments = t.segments(slot)
        if (!replace && guard { ls.dir(segments)?.let { fileIn(it, t.base, ls) } } != null) return true
        val name = t.name(img.encoding)
        val path = t.path(slot, img.encoding)
        val loggedBefore = logged.contains(path)
        onWritten(listOf(path to origin))
        val (dir, written) = writeOne(segments, name, img.bytes, ls) ?: run {
            // No file came of it: an entry left behind would make a file the user later places there the app's to delete.
            if (!loggedBefore) logged.remove(path)
            return false
        }
        ls.wrote(dir, written)
        if (replace) guard {
            // A name differing only in case may be the file just written (case-insensitive /sdcard, exFAT cards).
            for (e in filesIn(dir, t.base, ls)) if (!e.name.equals(name, ignoreCase = true) && source.delete(dir, e.name)) ls.deleted(dir, e.name)
        }
        // A 2D box replaced in `boxart2d/`: the app's own file in the legacy `box2d/` goes too (hand-placed ones stay).
        if (replace && slot == ArtSlot.BOX_2D) removeLogged(listOf(t.mediaSegments + LEGACY_BOX2D_FOLDER), t.base, ls)
        return true
    }

    /**
     * Under Replace, after a box was written in [slot]: the higher box slots ([BOX_CHAIN]) this run did not write lose
     * the files the app wrote there (in the written-art log; dropped from it; the 2D box's legacy `box2d/` too), so the
     * new box is the one drawn. A file the log does not have (hand-placed) and a [picked] slot's are never removed.
     */
    private suspend fun removeStaleHigherBoxes(t: ArtTarget, slot: ArtSlot, wrote: Set<ArtSlot>, picked: Set<ArtSlot>, ls: Listings) {
        val folders = BOX_CHAIN.takeWhile { it != slot }.filter { it !in wrote && it !in picked }.flatMap { higher ->
            if (higher == ArtSlot.BOX_2D) listOf(t.segments(higher), t.mediaSegments + LEGACY_BOX2D_FOLDER) else listOf(t.segments(higher))
        }
        if (folders.isNotEmpty()) removeLogged(folders, t.base, ls)
    }

    /**
     * Deletes [base]'s files under each of [folders] that the written-art log has, then drops them from it in one
     * change (each its own would rewrite or append to the log per file); others stay.
     */
    private suspend fun removeLogged(folders: List<List<String>>, base: String, ls: Listings) {
        val gone = ArrayList<String>()
        try {
            for (segments in folders) guard {
                val dir = ls.dir(segments) ?: return@guard null
                for (e in filesIn(dir, base, ls)) {
                    val path = (segments + e.name).joinToString("/")
                    if (logged.contains(path) && source.delete(dir, e.name)) { ls.deleted(dir, e.name); gone += path }
                }
            }
        } finally {
            if (gone.isNotEmpty()) withContext(NonCancellable) { guard { logged.remove(gone) } }
        }
    }

    /**
     * Writes [name] under [segments] (created as needed); its folder and its entry, or null when the write failed. A
     * failed write into a folder this run found earlier is tried once more with nothing kept: the folder may have been
     * removed since by something [diskGeneration] does not see.
     */
    private suspend fun writeOne(segments: List<String>, name: String, bytes: ByteArray, ls: Listings): Pair<ContentRef, Entry>? = guard {
        suspend fun once(): Pair<ContentRef, Entry>? {
            val dir = ls.ensure(segments) ?: return null
            if (!source.writeBytes(dir, name, bytes)) return null
            return source.child(dir, name)?.takeIf { !it.isDirectory }?.let { dir to it }
        }
        val cached = ls.cached(segments)
        once() ?: if (cached) { ls.drop(); once() } else null
    }

    /**
     * [image] made ready to write as [slot]'s art: a downloaded mix is placed whole on the mix canvas
     * ([MixCompositor.onCanvas]; null without a pixel codec or on any failure), any other slot is fitted by [fitter].
     */
    private suspend fun fitFor(slot: ArtSlot, image: ByteArray): FittedImage? {
        if (slot != ArtSlot.MIX) return guard { fitter.fit(image, ArtCaps.of(slot)) }
        val codec = pixels ?: return null
        return lenient { codec.decode(image)?.let { encodeMix(codec, MixCompositor.onCanvas(it)) } }
    }

    /** A mix canvas encoded as the mix's cap has it ([ArtCaps]), its clear sides cut off ([MixCompositor.trimClear]). */
    private suspend fun encodeMix(codec: PixelCodec, canvas: ArgbImage): FittedImage? {
        val cap = ArtCaps.of(ArtSlot.MIX)
        return codec.encodeWebp(MixCompositor.trimClear(canvas) ?: canvas, cap.quality)?.let { FittedImage(it, ArtEncoding.WEBP) }
    }

    /**
     * As [guard], and an Error (out of memory: a large image read or decoded for the mix) is null too, so it never
     * escapes the game mid-job. Cancellation propagates.
     */
    private inline fun <T> lenient(block: () -> T?): T? =
        try { block() } catch (e: CancellationException) { throw e } catch (e: JobPause) { throw e } catch (_: Throwable) { null }

    /** Runs [block]; a provider or platform exception is null. Cancellation propagates. */
    private inline fun <T> guard(block: () -> T?): T? = try { block() } catch (e: CancellationException) { throw e } catch (e: JobPause) { throw e } catch (e: SourceStop) { throw e } catch (_: Exception) { null }
}
