package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.layouts.HomeFace
import com.nxredux.mobile.ui.layouts.HomeUnits
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.ui.layouts.HomeFrame
import com.nxredux.mobile.ui.layouts.HomeShelf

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
 * strip and the pinned tools. [recents]: the games played before the last one. [picks]:
 * suggestions while no game was played, the first in Pick a game's place; [morePicks], Show others has others to show;
 * [tries]: suggestions after the pinned games; [news]: the games found last, after those. No game is on it twice.
 */
data class Home(
    val top: List<MainRow>, val pins: List<MainRow>, val strip: HomeStrip?, val freshInstall: Boolean,
    val tools: List<MainRow> = emptyList(),
    val picks: List<MainRow.Shelf> = emptyList(), val morePicks: Boolean = false,
    val recents: List<MainRow.Shelf> = emptyList(), val tries: List<MainRow.Shelf> = emptyList(),
    val news: List<MainRow.Shelf> = emptyList(),
)

/**
 * What Home's screens need beside the rows: the [strip] (the stats' texts) and the pinned counts. [frame]: the frame the
 * rows were built for (null before Home's first layout report). [stats]: the month's, for the cards;
 * [libraryGames] / [libraryConsoles]: All games' counts, [newest] its mosaic (Carousel Home).
 */
data class HomeView(
    val strip: HomeStrip?, val tools: Int, val games: Int,
    val frame: HomeFrame? = null,
    val stats: HomeStats? = null, val libraryGames: Int = 0, val libraryConsoles: Int = 0,
    val newest: List<Listed> = emptyList(),
)

internal const val NO_PLAY_YET = "No play yet"
internal const val STAT_PENDING = "\u2026"         // a stats value not computed yet

/**
 * Home from the last game ([last]), the pins in their order and the stats. Continue's own game and the [recents] are never pins.
 * [Home.top] is Continue (or Pick a game), [Home.pins] the pinned games and [Home.tools] every pinned tool.
 */
internal fun buildHome(
    last: MainRow.Continue?, pinnedGames: List<Listed>, pinnedTools: List<ToolRow>, stats: HomeStats,
    shot: (Listed) -> String? = { null },   // a game's hidden save state's frame ([HomeShot])
    recents: List<Listed> = emptyList(),
): Home {
    if (last == null && pinnedGames.isEmpty() && pinnedTools.isEmpty()) return Home(listOf(MainRow.PickAGame), emptyList(), strip = null, freshInstall = true)
    val before = if (last == null) emptyList() else recents.filterNot { it.game.path == last.entry.game.path }
    val shown = before.map { it.game.path }.toSet() + listOfNotNull(last?.entry?.game?.path)
    val games = pinnedGames.filterNot { it.game.path in shown }.map { MainRow.Pin(it, shot(it)) }
    val tools = pinnedTools.map { MainRow.PinnedTool(it) }
    return Home(listOf(last ?: MainRow.PickAGame), games, homeStrip(stats), freshInstall = false, tools = tools, recents = before.map { MainRow.Shelf(it, HomeShelf.RECENT, shot(it)) })
}

/** Home with nothing read for it: Pick a game alone. What its tab holds while Layouts hides it. */
internal val HOME_UNBUILT: Home = buildHome(null, emptyList(), emptyList(), NO_STATS)

internal fun homeView(home: Home, rows: List<MainRow>): HomeView = HomeView(
    home.strip,
    tools = rows.count { it is MainRow.PinnedTool },
    games = rows.count { it is MainRow.Pin },
)

internal const val HOME_NEW_DAYS = 30
/** Home's games played last, Continue's among them; its suggestions; its new games. */
internal const val HOME_RECENTS = 3
internal const val HOME_TRIES = 3
internal const val HOME_NEW = 3
/** The games a first run suggests on every Home but the Grid; a tablet's Carousel takes enough to fill both sides of the first. */
private const val FIRST_PICKS = 3
private const val FIRST_PICKS_TV_CAROUSEL = 5

internal fun firstPickCount(u: HomeUnits, carousel: Boolean): Int = if (carousel && u.face == HomeFace.TV) FIRST_PICKS_TV_CAROUSEL else FIRST_PICKS

/** Suggestions with the first in Continue's place ([MainRow.Shelf.lead]). */
internal fun List<MainRow.Shelf>.leading(): List<MainRow.Shelf> = mapIndexed { i, r -> if (i == 0) r.copy(lead = true) else r }
private const val SHELF_DAY_MS = 86_400_000L

/**
 * The games of [library] first seen within [HOME_NEW_DAYS] before [now], never after it (a wrong clock, a copied file):
 * newest first, then by name. No Unassigned or Android game.
 */
internal fun homeNewGames(library: List<Listed>, now: Long): List<Listed> = library
    .filter { g -> !g.system.unassigned && !g.system.android && g.game.firstSeen?.let { (now - it) in 0..HOME_NEW_DAYS * SHELF_DAY_MS } == true }
    .distinctBy { it.game.path }
    .sortedWith(compareByDescending<Listed> { it.game.firstSeen }.thenBy { it.shown.lowercase() })

/** [homeNewGames] kept while the library ([SystemFolder]s, by identity) and the local day hold: Home is rebuilt often. */
internal class HomeNewCache {
    private class Kept(val systems: List<SystemFolder>, val day: Long, val games: List<Listed>)
    private var kept: Kept? = null

    fun games(systems: List<SystemFolder>, now: Long, day: Long, library: () -> List<Listed>): List<Listed> =
        (kept?.takeIf { it.systems === systems && it.day == day } ?: Kept(systems, day, homeNewGames(library(), now)).also { kept = it }).games

    fun clear() { kept = null }
}

/** The pinned tools' rows in [pins] order (their [pinKey]s), skipping any not in [available] (the Apps tab's rows). */
internal fun pinnedToolRows(pins: List<String>, available: List<ToolRow>): List<ToolRow> =
    pins.mapNotNull { k -> available.firstOrNull { it.pinKey == k } }
