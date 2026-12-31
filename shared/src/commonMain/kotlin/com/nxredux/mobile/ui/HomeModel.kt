package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.layouts.HomeFace
import com.nxredux.mobile.ui.layouts.HomeUnits
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.ui.layouts.HomeFrame
import com.nxredux.mobile.ui.layouts.HomeShelf
import kotlin.random.Random

/**
 * What Home's stats ([homeStrip]) show. [playedMs] and [unlocks] cover the calendar month so far;
 * [unlocks] is null when signed out or not counted. [computed] false = nothing computed yet: every value shows "…".
 * [days]: the play time of each day of the month so far (index 0 the 1st); [monthDays]: the days the month has.
 */
data class HomeStats(
    val playedMs: Long?, val unlocks: Int?, val signedIn: Boolean, val computed: Boolean,
    val days: List<Long> = emptyList(), val monthDays: Int = 0,
)

/** Home's stats before any are computed: a screen draws these until [HomeView.stats] arrives. */
internal val NO_STATS = HomeStats(null, null, signedIn = false, computed = false)

/**
 * The Home tab: the top section (Continue or Pick a game, any inline games), the row games, the
 * strip, the shelves' games and the pinned tools. Home Grid's and Carousel's: [recents], the games played before the last one; [picks],
 * suggestions while no game was played, the first in Pick a game's place; [morePicks], Show others has others to show;
 * [tries], suggestions after the pinned games. No game is on it twice.
 */
data class Home(
    val top: List<MainRow>, val pins: List<MainRow>, val strip: HomeStrip?, val freshInstall: Boolean,
    val shelves: List<MainRow.Shelf> = emptyList(), val tools: List<MainRow> = emptyList(),
    val picks: List<MainRow.Shelf> = emptyList(), val morePicks: Boolean = false,
    val recents: List<MainRow.Shelf> = emptyList(), val tries: List<MainRow.Shelf> = emptyList(),
)

/**
 * What Home's screens need beside the rows: the [strip] (the stats' texts) and the pinned counts. [frame]: the frame the
 * rows were built for (null before Home's first layout report). [stats]: the month's, for the cards;
 * [libraryGames] / [libraryConsoles]: All games' counts, [newest] its mosaic (Carousel Home). [shelves]: Home's non-empty shelves and their sizes, in page order.
 */
data class HomeView(
    val strip: HomeStrip?, val tools: Int, val games: Int,
    val frame: HomeFrame? = null,
    val shelves: List<Pair<HomeShelf, Int>> = emptyList(),
    val stats: HomeStats? = null, val libraryGames: Int = 0, val libraryConsoles: Int = 0,
    val newest: List<Listed> = emptyList(),
)

internal const val NO_PLAY_YET = "No play yet"
internal const val STAT_PENDING = "\u2026"         // a stats value not computed yet

/**
 * Home from the last game ([last]), the pins in their order and the stats. Continue's own game and the [recents] are never pins.
 * [Home.top] is Continue (or Pick a game), [Home.pins] the pinned games and [Home.tools] every pinned tool. [shelves]
 * ([homeShelves]) follow the pinned games, a fresh install's too (a library with nothing played still gets Not started).
 */
internal fun buildHome(
    last: MainRow.Continue?, pinnedGames: List<Listed>, pinnedTools: List<ToolRow>, stats: HomeStats,
    shelves: List<Pair<HomeShelf, List<Listed>>> = emptyList(),
    tag: (HomeShelf, Listed) -> String? = { _, _ -> null },
    shot: (Listed) -> String? = { null },   // a game's hidden save state's frame ([HomeShot])
    recents: List<Listed> = emptyList(),
): Home {
    val rows = shelves.flatMap { (k, games) -> games.map { MainRow.Shelf(it, k, tag(k, it), shot(it)) } }
    if (last == null && pinnedGames.isEmpty() && pinnedTools.isEmpty()) return Home(listOf(MainRow.PickAGame), emptyList(), strip = null, freshInstall = true, shelves = rows)
    val before = if (last == null) emptyList() else recents.filterNot { it.game.path == last.entry.game.path }
    val shown = before.map { it.game.path }.toSet() + listOfNotNull(last?.entry?.game?.path)
    val games = pinnedGames.filterNot { it.game.path in shown }.map { MainRow.Pin(it, shot(it)) }
    val tools = pinnedTools.map { MainRow.PinnedTool(it) }
    return Home(listOf(last ?: MainRow.PickAGame), games, homeStrip(stats), freshInstall = false, shelves = rows, tools = tools, recents = before.map { MainRow.Shelf(it, HomeShelf.RECENT, null, shot(it)) })
}

/** Home with nothing read for it: Pick a game alone. What its tab holds while Layouts hides it. */
internal val HOME_UNBUILT: Home = buildHome(null, emptyList(), emptyList(), NO_STATS)

internal fun homeView(home: Home, rows: List<MainRow>): HomeView = HomeView(
    home.strip,
    tools = rows.count { it is MainRow.PinnedTool },
    games = rows.count { it is MainRow.Pin },
    shelves = shelfBands(rows),
)

internal const val HOME_NEW_DAYS = 30
internal const val HOME_PICK_UP_DAYS = 14
/** The most games a shelf holds; Home shows the first [HOME_SHELF_LIST_MAX] of them. */
internal const val HOME_SHELF_MAX = 4
/** The most games Not started holds: as many as the others. */
internal const val HOME_NOT_STARTED_MAX = 4
/** The most games a shelf shows on List and Minimal Home. */
internal const val HOME_SHELF_LIST_MAX = 3
/** Home Grid's and Carousel's games played last, Continue's among them, and its suggestions. */
internal const val HOME_RECENTS = 3
internal const val HOME_TRIES = 3
/** The games a first run suggests on Carousel Home; a tablet's row takes enough to fill both sides of the first. */
private const val CAROUSEL_PICKS = 3
private const val CAROUSEL_PICKS_TV = 5

internal fun carouselPickCount(u: HomeUnits): Int = if (u.face == HomeFace.TV) CAROUSEL_PICKS_TV else CAROUSEL_PICKS

/** Suggestions with the first in Continue's place ([MainRow.Shelf.lead]). */
internal fun List<MainRow.Shelf>.leading(): List<MainRow.Shelf> = mapIndexed { i, r -> if (i == 0) r.copy(lead = true) else r }
private const val SHELF_DAY_MS = 86_400_000L

/** The most games [shelf] holds: Not started [HOME_NOT_STARTED_MAX], the others [HOME_SHELF_MAX] (4 each). */
internal fun homeShelfMax(shelf: HomeShelf): Int = if (shelf == HomeShelf.NOT_STARTED) HOME_NOT_STARTED_MAX else HOME_SHELF_MAX

/**
 * Home's shelves from [library] (every listed game), in page order, empties dropped, each at most [homeShelfMax], no
 * game on two: Most played (the most play time first, of those played at all), New (first seen within [HOME_NEW_DAYS] before [now], never after it; newest first, then by name), Not
 * started (no [info] play and not in [recent]: shuffled by [day], the local day's start, so it holds for the day), Pick
 * up again (last played more than [HOME_PICK_UP_DAYS] ago, most played first). [exclude] (Continue's and the pinned games' paths), Unassigned and
 * Android games never show, so the next most played take their places. A [hidden] shelf (Layouts) takes no game, so
 * the ones after it can show its games.
 */
internal fun homeShelves(
    library: List<Listed>, info: Map<String, GameInfo>, recent: Set<String>, exclude: Set<String>, now: Long, day: Long,
    hidden: Set<HomeShelf> = emptySet(),
): List<Pair<HomeShelf, List<Listed>>> {
    val pool = library.filter { !it.system.unassigned && !it.system.android && it.game.path !in exclude }.distinctBy { it.game.path }
    val taken = HashSet<String>()
    fun pick(shelf: HomeShelf, games: List<Listed>) =
        if (shelf in hidden) emptyList() else games.filter { it.game.path !in taken }.take(homeShelfMax(shelf)).onEach { taken += it.game.path }
    // Most played first, right under the pins: the games played longest are on it before any later shelf takes them.
    val mostPlayed = pick(HomeShelf.MOST_PLAYED, pool.filter { (info[it.game.path]?.totalMs ?: 0L) > 0L }
        .sortedWith(compareByDescending<Listed> { info[it.game.path]?.totalMs ?: 0L }.thenBy { it.shown.lowercase() }))
    val new = pick(HomeShelf.NEW, pool.filter { g -> g.game.firstSeen?.let { (now - it) in 0..HOME_NEW_DAYS * SHELF_DAY_MS } == true }
        .sortedWith(compareByDescending<Listed> { it.game.firstSeen }.thenBy { it.shown.lowercase() }))
    val notStarted = pick(HomeShelf.NOT_STARTED, pool.filter { info[it.game.path]?.lastPlayedAt == null && it.game.path !in recent && it.game.path !in taken }
        .sortedBy { it.game.path }.shuffled(Random(day)))
    val pickUp = pick(HomeShelf.PICK_UP, pool.filter { g -> info[g.game.path]?.lastPlayedAt?.let { now - it > HOME_PICK_UP_DAYS * SHELF_DAY_MS } == true }
        .sortedByDescending { info[it.game.path]?.totalMs ?: 0L })
    return listOf(HomeShelf.MOST_PLAYED to mostPlayed, HomeShelf.NEW to new, HomeShelf.NOT_STARTED to notStarted, HomeShelf.PICK_UP to pickUp)
        .filter { it.second.isNotEmpty() }
}

/**
 * Home's shelves kept between Home rebuilds (a frame report, the stats, a game info refresh all rebuild Home often):
 * [compute] ([homeShelves]) runs again only when the library (the [shelves] call's systems, by identity), the game info
 * (by identity), the recents, the exclusions or the local day changed. Within a day the first build's `now` stands for
 * the rest, so New's 30-day window moves by the day.
 */
internal class HomeShelvesCache(
    private val compute: (List<Listed>, Map<String, GameInfo>, Set<String>, Set<String>, Long, Long, Set<HomeShelf>) -> List<Pair<HomeShelf, List<Listed>>> = ::homeShelves,
) {
    private var systems: List<SystemFolder>? = null
    private var info: Map<String, GameInfo>? = null
    private var recent: Set<String>? = null
    private var exclude: Set<String>? = null
    private var day: Long? = null
    private var hidden: Set<HomeShelf>? = null
    private var kept: List<Pair<HomeShelf, List<Listed>>> = emptyList()

    /** The shelves for [systems] (every listed game), [info], [recent], [exclude] at [now] on [day], none of [hidden] ([homeShelves]). */
    fun shelves(
        systems: List<SystemFolder>, info: Map<String, GameInfo>, recent: Set<String>, exclude: Set<String>, now: Long, day: Long,
        hidden: Set<HomeShelf> = emptySet(),
    ): List<Pair<HomeShelf, List<Listed>>> {
        if (systems === this.systems && info === this.info && recent == this.recent && exclude == this.exclude && day == this.day && hidden == this.hidden) return kept
        kept = compute(systems.flatMap { s -> s.games.map { Listed(s, it) } }, info, recent, exclude, now, day, hidden)
        this.systems = systems; this.info = info; this.recent = recent; this.exclude = exclude; this.day = day; this.hidden = hidden
        return kept
    }

    /** Drops the kept shelves and what they were built from: the next ask computes them. */
    fun clear() {
        systems = null; info = null; recent = null; exclude = null; day = null; hidden = null
        kept = emptyList()
    }
}

/** The shelves in Home's [rows] and their sizes, in order (consecutive [MainRow.Shelf]s of one [HomeShelf] are one). */
internal fun shelfBands(rows: List<MainRow>): List<Pair<HomeShelf, Int>> {
    val out = ArrayList<Pair<HomeShelf, Int>>()
    for (r in rows) if (r is MainRow.Shelf) {
        if (out.lastOrNull()?.first == r.shelf) out[out.lastIndex] = r.shelf to out.last().second + 1 else out += r.shelf to 1
    }
    return out
}

/** The pinned tools' rows in [pins] order (their [pinKey]s), skipping any not in [available] (the Apps tab's rows). */
internal fun pinnedToolRows(pins: List<String>, available: List<ToolRow>): List<ToolRow> =
    pins.mapNotNull { k -> available.firstOrNull { it.pinKey == k } }
