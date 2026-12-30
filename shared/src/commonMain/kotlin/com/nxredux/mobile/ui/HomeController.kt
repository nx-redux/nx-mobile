package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.gametime.LocalCalendar
import com.nxredux.mobile.library.path
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.tryOr
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.layouts.HomeCarouselMove
import com.nxredux.mobile.ui.layouts.HomeFace
import com.nxredux.mobile.ui.layouts.HomeFrame
import com.nxredux.mobile.ui.layouts.HomeMove
import com.nxredux.mobile.ui.layouts.HomeNavShape
import com.nxredux.mobile.ui.layouts.HomeShelf
import com.nxredux.mobile.ui.layouts.HomeUnits
import com.nxredux.mobile.ui.layouts.homeCarouselStep
import com.nxredux.mobile.ui.layouts.homeDockCentres
import com.nxredux.mobile.ui.layouts.homeDockFit
import com.nxredux.mobile.ui.layouts.homeNavShape
import com.nxredux.mobile.ui.layouts.homeCards
import com.nxredux.mobile.ui.layouts.homeCardsStep
import com.nxredux.mobile.ui.layouts.homeDockChip
import com.nxredux.mobile.ui.layouts.homeGridPlan
import com.nxredux.mobile.ui.layouts.homeGridRowStep
import com.nxredux.mobile.ui.layouts.homeHeroRows
import com.nxredux.mobile.ui.layouts.homePickCount
import com.nxredux.mobile.ui.layouts.homeUnits
import com.nxredux.mobile.ui.layouts.pinnedSheetCols
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/** Home's frame before its screen reports one: a 960 × 344 landscape stand-in. */
private val HOME_STAND_IN = HomeFrame(960f, 344f, false)

/** How many Home builds [HomeController] keeps, to know the view of older rows still on screen. */
private const val HOME_BUILDS_KEPT = 8

/** One Home build: its [rows] and their [view]. */
private data class HomeBuild(val rows: List<MainRow>, val view: HomeView)

/**
 * What [Home] was built from (to rebuild it with new stats or a new frame, no I/O): [recent] are recent.txt's paths, for
 * Not started; [recents] the games played before [last], newest first; [shots] the hidden save states' frames by game path ([HomeShot]), for the pins and the shelves.
 */
internal data class HomeInputs(
    val last: MainRow.Continue?, val games: List<Listed>, val tools: List<ToolRow>, val recent: Set<String>,
    val shots: Map<String, String> = emptyMap(), val recents: List<Listed> = emptyList(),
)

/** [row], a Home row, in the new Home [rows]: itself; else the game's pin or its
 * place among the recent games. Null: gone (an unpinned game's suggestion is no place to follow it to). */
internal fun homeRowIn(row: MainRow?, rows: List<MainRow>): Int? {
    if (row == null) return null
    rows.indexOf(row).takeIf { it >= 0 }?.let { return it }
    val path = ((row as? MainRow.Shelf)?.entry ?: (row as? MainRow.Pin)?.entry ?: return null).game.path
    return rows.indexOfFirst { r ->
        ((r as? MainRow.Pin)?.entry ?: (r as? MainRow.Shelf)?.takeIf { it.shelf == HomeShelf.RECENT }?.entry)?.game?.path == path
    }.takeIf { it >= 0 }
}

/**
 * Continue's index (0) when [was], a pin or shelf game no longer in Home's [rows], is the game now on Continue: a
 * launched one leaves the rows as the last game, and the focus follows it there. Null otherwise.
 */
internal fun homeLaunchedPin(was: MainRow?, rows: List<MainRow>): Int? {
    val entry = (was as? MainRow.Pin)?.entry ?: (was as? MainRow.Shelf)?.entry ?: return null
    if (was in rows) return null
    val at = rows.indexOfFirst { it is MainRow.Continue }.takeIf { it >= 0 } ?: return null
    val cont = rows[at] as MainRow.Continue
    return at.takeIf { cont.entry.game.path == entry.game.path }
}

/** What Home needs from [AppState]: its layout, the clock, the library and the main menu's tab moves. */
internal interface HomeHost {
    /** Home's layout (Settings -> Layouts). */
    fun homeStyle(): MenuStyle
    fun clockNow(): Long
    /** Signed in to RetroAchievements, for the stats strip. */
    fun raSignedIn(): Boolean
    /** The home folder the library shown was scanned from; play time is kept in it. */
    fun libraryHome(): String? = null
    /** [path] against the library (no SAF call): the most played game's name. */
    fun resolveOne(path: String): Listed?
    /** Home's shelves for [inputs] now ([AppState]'s shelvesFor). */
    fun shelvesFor(inputs: HomeInputs): List<Pair<HomeShelf, List<Listed>>>
    /** Home Grid's suggestions for [inputs], best first ([HomePicks]): no game played or on Home. */
    fun picks(inputs: HomeInputs): List<Listed> = emptyList()
    /** Layouts → Game suggestions: Home Grid suggests games once one was played. */
    fun suggestions(): Boolean = true
    /** A shelf game's own badge ([MainRow.Shelf.tag]): Most played's play time, Pick up again's last played; null for the rest. */
    fun shelfTag(shelf: HomeShelf, game: Listed): String? = null
    /** The Home tab rebuilt from what it was last built from (new stats). */
    fun rebuildHomeTab()
    fun refreshResume()
    /** The tab [step] away. */
    fun switchTab(step: Int)
    /** Layouts → Home stats: the This month and Most played cards show. */
    fun homeCards(): Boolean = true
    /** Carousel Home stood on end (Layouts → Home → Orientation: Vertical). */
    fun homeVertical(): Boolean = false
    /** The library's games and consoles, for All games and Welcome. */
    fun libraryCounts(): Pair<Int, Int> = 0 to 0
    /** The four games added last to the library, newest first: All games' mosaic. */
    fun newestGames(): List<Listed> = emptyList()
    /** [row] opened from the Pinned tools sheet. */
    fun openPinnedTool(row: ToolRow) {}
}

/**
 * The Home tab's model and focus: its builds (rows and view for each frame), the stats, the d-pad (Grid,
 * Carousel and Minimal) and the remembered Home row. The tabs themselves stay in [AppState]; the rows Home is built
 * from come in as [homeInputs].
 */
internal class HomeController(
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val calendar: LocalCalendar,
    private val gameTime: GameTimeData?,
    private val achievements: RaController?,
    private val compute: CoroutineContext,
    private val host: HomeHost,
) {
    /** What Home was last built from ([AppState]'s main rows set it). */
    var homeInputs: HomeInputs? = null
    var homeFrame: HomeFrame? = null   // Home's body as its screen last reported it (null: not laid out yet)
    private val _homeView = MutableStateFlow(HomeView(null, 0, 0))
    /** What Home draws beside its rows (the strip, the top section's size, the pinned counts), for the rows on screen. */
    val homeView: StateFlow<HomeView> = _homeView.asStateFlow()
    /** The last Home builds, newest first ([HOME_BUILDS_KEPT]): rows on screen may be older than the newest (a menu holds the swap back). */
    private val homeBuilds = ArrayDeque<HomeBuild>()
    /** Home's stats strip: the last result, kept while a newer one computes; "…" until the first (no achievements signed out). */
    private var homeStats = HomeStats(null, null, signedIn = host.raSignedIn(), top = null, computed = false)
    private var homeStatsDay = Long.MIN_VALUE   // the local day (its midnight) the last stats computation was asked on
    private var homeStatsHome: String? = null   // the library's home when they were last asked for
    private var homeStatsJob: Job? = null
    private var homeStatsDirty = false   // a refresh was asked for while one ran: it runs once more
    private var homeStatsAsked = false   // the first menu show asked for them
    private var homeSelRow: MainRow? = null   // the remembered Home row itself

    /** Home's frame now: the last reported one, before one [HOME_STAND_IN]. */
    private fun homeFrameNow(): HomeFrame = homeFrame ?: HOME_STAND_IN

    /**
     * Home from its [inputs]: with its shelves ([HomeHost.shelvesFor]), up to [HOME_SHELF_LIST_MAX] games each, but the Grid
     * with none: the games played last and suggestions ([withPicks]) instead.
     */
    fun homeFor(inputs: HomeInputs): Home {
        val (last, games, tools) = inputs
        if (host.homeStyle() == MenuStyle.GRID) {
            val built = buildHome(last, games, tools, homeStats, shot = { inputs.shots[it.game.path] }, recents = inputs.recents.take(HOME_RECENTS - 1))
            return withPicks(built, inputs)
        }
        val shelves = host.shelvesFor(inputs).map { (shelf, games) -> shelf to games.take(HOME_SHELF_LIST_MAX) }
        return buildHome(last, games, tools, homeStats, shelves, tag = host::shelfTag, shot = { inputs.shots[it.game.path] })
    }

    /** How often Show others was pressed: each press turns to the next suggestions. */
    private var picksRound = 0

    /** Show others: Home with the next suggestions, the selection staying on it. */
    fun showOtherPicks() { picksRound++; host.rebuildHomeTab() }

    /**
     * [built] with suggestions: a page of them on a fresh install; else [HOME_TRIES] at the end ([HomeHost.suggestions]),
     * the first of them the big one while no game was played.
     */
    private fun withPicks(built: Home, inputs: HomeInputs): Home {
        val first = inputs.last == null
        if (!first && !host.suggestions()) return built
        val all = host.picks(inputs)
        fun rows(games: List<Listed>) = games.map { MainRow.Shelf(it, HomeShelf.TRY) }
        if (built.freshInstall) {
            val count = homePickCount(homeUnits(homeFrameNow().copy(homeGrid = true)))
            return built.copy(picks = rows(picksOnTurn(all, picksRound, count)), morePicks = all.size > count)
        }
        val big = if (first) 1 else 0
        return built.copy(picks = rows(all.take(big)), tries = if (host.suggestions()) rows(all.take(HOME_TRIES).drop(big)) else emptyList())
    }

    /**
     * The Home tab's rows for [built] in Home's layout; on a tablet the tools take as many places as its dock has
     * ([homeDockFit]). The stats cards follow Layouts → Home stats.
     */
    fun homeRows(built: Home): List<MainRow> {
        val style = host.homeStyle()
        val u = homeUnits(homeFrameNow())
        val tv = u.face == HomeFace.TV
        // The cards are the tablet dock's chips, every style there (its Carousel sits in the Grid's frame).
        val chips = host.homeCards() && (tv || style != MenuStyle.CAROUSEL && style != MenuStyle.BACKDROP) || tv && style == MenuStyle.GRID
        return homeRows(built, style, host.homeCards(), tv, dockFit = if (tv) homeDockFit(u, chips) else 0, low = u.homeGrid && homeHeroRows(u) == 1)
    }

    /** [built] is the Home tab now: its view shows once the screen shows its rows ([publishHomeView]). */
    fun noteHomeBuilt(built: Home, rows: List<MainRow> = homeRows(built)) {
        val (games, consoles) = host.libraryCounts()
        val view = homeView(built, rows).copy(
            frame = homeFrame, stats = homeStats, top = homeStats.top?.let { host.resolveOne(it.romPath) },
            libraryGames = games, libraryConsoles = consoles,
            newest = if (host.homeStyle() == MenuStyle.CAROUSEL) host.newestGames() else emptyList(),
        )
        // When the first real frame produces rows equal to the stand-in build's, MutableStateFlow keeps the stand-in
        // screen instance; replacing the stand-in entry under its rows reference keeps snapshot restores matched.
        val prev = homeBuilds.firstOrNull()
        val key = if (prev != null && prev.view.frame == null && prev.rows == rows) {
            homeBuilds.removeFirst(); prev.rows
        } else rows
        homeBuilds.addFirst(HomeBuild(key, view))
        while (homeBuilds.size > HOME_BUILDS_KEPT) homeBuilds.removeLast()
        publishHomeView()
    }

    /**
     * Publishes the view of the Home rows on [target] (defaults to the screen now): the newest build's off the main
     * menu, else the build of the rows [target] shows (preferring the exact list instance, so a held-back or restored
     * snapshot keeps its own view even when two frames produce equal rows). Call it after every assignment of a
     * [Screen.Systems].
     */
    fun publishHomeView(target: Screen = screen.value) {
        val newest = homeBuilds.firstOrNull() ?: return
        val shown = (target as? Screen.Systems)?.tabs?.firstOrNull { it.category == MenuCategory.HOME }?.rows
        val build = if (shown == null) newest else homeBuilds.firstOrNull { it.rows === shown } ?: homeBuilds.firstOrNull { it.rows == shown } ?: return
        _homeView.value = build.view
    }

    /**
     * Recomputes Home's stats on [AppDeps.compute]: over the calendar month so far (from local 00:00 on the 1st,
     * [LocalCalendar.monthStart]), the play time and most played game, then the achievements unlocked in it over the
     * games played in it. The previous values stay on Home's strip until the result replaces them. One computation at a
     * time: asked for while one runs, it runs once more when that one ends.
     */
    private fun refreshHomeStats() {
        homeStatsDay = calendar.dayStart(host.clockNow())
        homeStatsHome = host.libraryHome()
        if (homeStatsJob?.isActive == true) { homeStatsDirty = true; return }
        homeStatsJob = scope.launch {
            do {
                homeStatsDirty = false
                homeStats = computeHomeStats() ?: homeStats.takeIf { it.computed } ?: homeStats.copy(computed = true)
                host.rebuildHomeTab()
            } while (homeStatsDirty)
        }
    }

    /**
     * Home's stats now, or null when the play-time read failed (the caller keeps what it had). The most played game goes
     * by its library name when its path is still in the library, else by Game Tracker's.
     */
    private suspend fun computeHomeStats(): HomeStats? {
        val signedIn = host.raSignedIn()
        val data = gameTime ?: return HomeStats(null, null, signedIn, null, computed = true)
        val now = host.clockNow()
        val computed = tryOr({ return null }) {
            withContext(compute) {
                val since = calendar.monthStart(now)   // local 00:00 on the 1st, DST-safe
                val window = data.window(since, now)
                // RA pointers and game time both key a game by its library path (GamePath.of), so the paths pass as they are.
                val unlocks = if (signedIn && window.totalMs > 0L) achievements?.unlocksSince(since, data.playedPaths(since, now)) else null
                val days = homeMonthDays(data.slices(since, now), since, now, calendar)
                Triple(window, unlocks, days to homeMonthLength(since, calendar))
            }
        }
        val (window, unlocks, month) = computed
        val named = { t: GameTotal -> host.resolveOne(t.romPath)?.let { t.copy(name = it.game.shownName) } ?: t }
        val top = window.top?.let(named)
        return HomeStats(window.totalMs, unlocks, signedIn, top, computed = true, days = month.first, monthDays = month.second)
    }

    /** [row] in the new Home [rows] ([homeRowIn]). */
    fun homeFind(row: MainRow?, rows: List<MainRow>): Int? = homeRowIn(row, rows)

    /** Home's focus moved: a new local day recomputes the stats. */
    fun noteHomeFocus(index: Int, rows: List<MainRow>) { refreshStatsOnNewDay() }

    /**
     * Home is shown or its focus moved: once the stats were asked for, a new local day since (Home left open past
     * midnight, maybe into a new month) recomputes them. Only a date compare otherwise.
     */
    private fun refreshStatsOnNewDay() {
        if (homeStatsAsked && calendar.dayStart(host.clockNow()) != homeStatsDay) refreshHomeStats()
    }

    /** A foreground: Home's stats again once the menu's first show asked for them (before it, that show computes them). */
    fun refreshStatsIfAsked() { if (homeStatsAsked) refreshHomeStats() }

    /**
     * The main menu showed [category]: its first show computes Home's stats (then only a foreground does: a tab switch
     * never does), as does the first show of a library from another home. Home showing again after a sign-in or sign-out
     * (in a tool) does too, so the strip's achievements follow it. The flag is not flipped here: signed in, the strip
     * needs the count, not a "0".
     */
    fun menuShown(category: MenuCategory?) {
        if (!homeStatsAsked || host.libraryHome() != homeStatsHome) { homeStatsAsked = true; refreshHomeStats() }
        else if (category == MenuCategory.HOME && host.raSignedIn() != homeStats.signedIn) refreshHomeStats()
    }

    /**
     * Home left the menu's row: what was read, built and computed for it goes, and a stats read under way is dropped.
     * Its frame stays (the screen's, not Home's data). Back in the row it starts as on a launch: the next menu show
     * asks for the stats.
     */
    fun release() {
        homeInputs = null
        homeBuilds.clear()
        _homeView.value = HomeView(null, 0, 0)
        homeStatsJob?.cancel()
        homeStatsJob = null
        homeStats = HomeStats(null, null, signedIn = host.raSignedIn(), top = null, computed = false)
        homeStatsDay = Long.MIN_VALUE
        homeStatsDirty = false
        homeStatsAsked = false
        homeSelRow = null
        _toolsSheet.value = null
    }

    /** Home's row [index] of [rows] is remembered with its tab's selection. */
    fun rememberHomeRow(rows: List<MainRow>, index: Int) { homeSelRow = rows.getOrNull(index) }

    /**
     * Home's remembered row [r] in [rows]: the same row where it still shows; else Continue for a launched pin, or for a
     * remembered Continue or Pick a game; else its index, within the rows.
     */
    fun rememberedRow(r: ListSelection, rows: List<MainRow>): ListSelection {
        homeFind(homeSelRow, rows)?.let { return ListSelection(it, rows.size) }
        homeSelRow?.takeIf { it is MainRow.PinnedTool || it is MainRow.MoreTools }?.let { homeToolIn(it, rows, pinnedTools()) }?.let { return ListSelection(it, rows.size) }
        homeLaunchedPin(homeSelRow, rows)?.let { return ListSelection(it, rows.size) }
        if (homeSelRow is MainRow.Continue || homeSelRow == MainRow.PickAGame) return ListSelection(homeInitialIndex(rows), rows.size)
        return ListSelection(r.index.coerceIn(0, (rows.size - 1).coerceAtLeast(0)), rows.size)
    }

    /**
     * The row to keep when Home [from] is rebuilt as [to] ([AppState]'s keptIndex on Home): a shelf game follows itself,
     * or its pin when it was just pinned ([homeFind]); a tool itself, or +N where it went behind it; Continue (or Pick a
     * game) stays on Continue; any other row still there, itself. A row gone keeps its index within its own part, the
     * games or the tools, so a game unpinned last never hands the selection to a tool.
     */
    fun keptIndex(from: Screen.Systems, to: Screen.Systems): Int {
        val at = selection.value.index
        val prev = from.rows.getOrNull(at)
        (prev as? MainRow.Shelf)?.let { homeFind(it, to.rows) }?.let { return it }
        if (prev is MainRow.PinnedTool || prev is MainRow.MoreTools) homeToolIn(prev, to.rows, pinnedTools())?.let { return it }
        if (prev is MainRow.Continue || prev == MainRow.PickAGame) return homeInitialIndex(to.rows)
        homeFind(prev, to.rows)?.let { return it }
        val tv = homeUnits(homeFrameNow()).face == HomeFace.TV
        val tools = homeToolsPart(to.rows, tv)
        if (at in homeToolsPart(from.rows, tv) && !tools.isEmpty()) return at.coerceIn(tools)
        val kept = at.coerceIn(0, to.rows.lastIndex.coerceAtLeast(0))
        return if (kept in tools) (if (tools.first > 0) tools.first - 1 else (tools.last + 1).coerceAtMost(to.rows.lastIndex)) else kept
    }

    /**
     * The d-pad on the Home tab. The Grid: [homeGridRowStep]; a held key's
     * [repeat] never wraps. False off Home (or with a menu open).
     */
    fun homeMove(button: NxButton, repeat: Boolean): Boolean {
        val s = screen.value as? Screen.Systems ?: return false
        if (s.category != MenuCategory.HOME || s.menu != null) return false
        when (host.homeStyle()) {
            MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> return homeCarouselMove(s, button, repeat)
            MenuStyle.MINIMAL, MenuStyle.LIST -> return homeNamesMove(s, button, repeat)
            MenuStyle.GRID -> Unit
        }
        _homeHeld.value = repeat
        val u = homeUnits(homeFrameNow())
        val shape = homeGridShape(s.rows, u)
        val sel = selection.value
        when (val m = homeGridRowStep(sel.index, homeCards(s.rows, u.face == HomeFace.TV), shape, button)) {
            is HomeMove.To -> {
                // A held key stops at the grid's edge: only a fresh press wraps, between the grid and a tablet's
                // dock or round from its top to its bottom.
                if (repeat && ((m.index in shape.strip) != (sel.index in shape.strip) || wrapped(button, sel.index, m.index))) return true
                if (m.index != sel.index) { selection.value = sel.copy(index = m.index); noteHomeFocus(m.index, s.rows); host.refreshResume() }
            }
            HomeMove.Stay -> Unit
        }
        return true
    }

    private val _homeHeld = MutableStateFlow(false)
    /** The last Home move was a held key's repeat: Row focus changes at once instead of fading. */
    val homeHeld: StateFlow<Boolean> = _homeHeld.asStateFlow()

    private val _toolsSheet = MutableStateFlow<Int?>(null)
    /** The Pinned tools sheet's selected tool while it is open; null when closed. */
    val toolsSheet: StateFlow<Int?> = _toolsSheet.asStateFlow()

    /** Every pinned tool, for the Pinned tools sheet. */
    fun pinnedTools(): List<ToolRow> = homeInputs?.tools.orEmpty()

    /** Opens the Pinned tools sheet on its first tool. */
    fun openToolsSheet() { if (pinnedTools().isNotEmpty()) _toolsSheet.value = 0 }

    fun closeToolsSheet() { _toolsSheet.value = null }

    /** The sheet's tool [i] selected (a tap). */
    fun selectSheetTool(i: Int) { if (_toolsSheet.value != null) _toolsSheet.value = i.coerceIn(0, pinnedTools().lastIndex) }

    /** The sheet's tool [i] opened: the sheet closes first. */
    fun openSheetTool(i: Int) {
        val tool = pinnedTools().getOrNull(i) ?: return
        _toolsSheet.value = null
        host.openPinnedTool(tool)
    }

    /**
     * A button while the Pinned tools sheet is open: the d-pad moves through it ([pinnedSheetCols] a row, no wrap), A
     * opens the tool, B closes it; it takes every other button too. False when it is closed.
     */
    fun sheetButton(button: NxButton): Boolean {
        val at = _toolsSheet.value ?: return false
        // The sheet belongs to Home: anywhere else (a swipe or a tap took the menu away) it is closed.
        if ((screen.value as? Screen.Systems)?.category != MenuCategory.HOME) { closeToolsSheet(); return false }
        val n = pinnedTools().size
        val cols = pinnedSheetCols(homeFrameNow().w)
        when (button) {
            NxButton.LEFT -> if (at % cols > 0) _toolsSheet.value = at - 1
            NxButton.RIGHT -> if (at % cols < cols - 1 && at + 1 < n) _toolsSheet.value = at + 1
            NxButton.UP -> if (at - cols >= 0) _toolsSheet.value = at - cols
            NxButton.DOWN -> if (at + cols < n) _toolsSheet.value = at + cols
            NxButton.A -> openSheetTool(at)
            NxButton.B -> closeToolsSheet()
            else -> Unit
        }
        return true
    }

    /**
     * The d-pad on Minimal and List Home: UP / DOWN step one name, the tools among them, and past either end a fresh
     * press wraps. A tablet's dock is past its ends instead (UP from the first name, DOWN from the last), and from it UP
     * returns to the last name, DOWN to the first. A held key's [repeat] stops at the ends. LEFT / RIGHT walk the dock
     * and stop at its ends; on a name, which they do not scroll, a fresh press switches tab. False for any other button.
     */
    private fun homeNamesMove(s: Screen.Systems, button: NxButton, repeat: Boolean): Boolean {
        refreshStatsOnNewDay()
        _homeHeld.value = repeat
        val at = selection.value.index
        val names = homeGridEnd(s.rows, homeUnits(homeFrameNow()).face == HomeFace.TV)
        val strip = names until s.rows.size
        val inStrip = at in strip
        val next: Int? = when (button) {
            NxButton.LEFT, NxButton.RIGHT -> {
                val step = if (button == NxButton.RIGHT) 1 else -1
                if (!inStrip && !repeat) host.switchTab(step)
                (at + step).takeIf { inStrip && it in strip }
            }
            NxButton.UP -> when {
                inStrip -> (names - 1).takeIf { !repeat && it >= 0 }
                at > 0 -> at - 1
                repeat -> null
                strip.isEmpty() -> names - 1
                else -> strip.first
            }
            NxButton.DOWN -> when {
                inStrip -> 0.takeIf { !repeat && names > 0 }
                at < names - 1 -> at + 1
                repeat -> null
                strip.isEmpty() -> 0
                else -> strip.first
            }
            else -> return false
        }
        if (next != null && next != at) { selection.value = selection.value.copy(index = next); noteHomeFocus(next, s.rows); host.refreshResume() }
        return true
    }

    /** The Carousel card a tablet's dock was entered from: UP or DOWN in the dock goes back to it, wherever a rebuild put it. */
    private var carouselBack: MainRow? = null

    /** The d-pad on Carousel Home ([homeCardsStep]), on a tablet the row and the dock under it ([homeCarouselStep]); a held key stops at the row's ends. */
    private fun homeCarouselMove(s: Screen.Systems, button: NxButton, repeat: Boolean): Boolean {
        _homeHeld.value = repeat
        val sel = selection.value
        // On a tablet the row is the games, the dock (tools and chips) under it, and it always runs across.
        val tv = homeUnits(homeFrameNow()).face == HomeFace.TV
        val cards = homeGridEnd(s.rows, tv)
        val strip = cards until s.rows.size
        if (sel.index < cards) carouselBack = s.rows.getOrNull(sel.index)
        val back = homeRowIn(carouselBack, s.rows) ?: homeInitialIndex(s.rows)
        val m = if (tv) homeCarouselStep(sel.index, cards, button, fresh = !repeat, strip, back)
            else homeCardsStep(sel.index, homeCards(s.rows, tv = false), button, fresh = !repeat, host.homeVertical())
        // A held key never crosses to or from the dock.
        if (repeat && m is HomeCarouselMove.To && (m.index in strip) != (sel.index in strip)) return true
        when (m) {
            is HomeCarouselMove.To -> if (m.index != sel.index) { selection.value = sel.copy(index = m.index); noteHomeFocus(m.index, s.rows); host.refreshResume() }
            is HomeCarouselMove.SwitchTab -> if (!repeat) host.switchTab(m.step)
            HomeCarouselMove.Stay -> Unit
        }
        return true
    }
}

/**
 * [prev], a tool's square, in [rows]: the same tool; a tool still [pinned] but past the places, its +N; +N itself
 * where it still is. Null: gone (an unpinned tool keeps its place by index).
 */
internal fun homeToolIn(prev: MainRow, rows: List<MainRow>, pinned: List<ToolRow>): Int? {
    rows.indexOf(prev).takeIf { it >= 0 }?.let { return it }
    val more = rows.indexOfFirst { it is MainRow.MoreTools }.takeIf { it >= 0 }
    return when (prev) {
        is MainRow.MoreTools -> more
        is MainRow.PinnedTool -> more?.takeIf { prev.row in pinned }
        else -> null
    }
}

/** Whether [row] is a pinned tool or the "+N" after them. */
internal fun homeStripRow(row: MainRow): Boolean = row is MainRow.PinnedTool || row is MainRow.MoreTools

/** Where Home's content ends in [rows]: on the tablet ([tv]) the dock's first tool or chip; elsewhere every row is content. */
internal fun homeGridEnd(rows: List<MainRow>, tv: Boolean): Int =
    rows.indexOfFirst { tv && (homeStripRow(it) || homeDockChip(it)) }.takeIf { it >= 0 } ?: rows.size

/** The rows in [rows] apart from the games and cards: the pinned tools, or the tablet's ([tv]) whole dock. */
private fun homeToolsPart(rows: List<MainRow>, tv: Boolean): IntRange =
    if (tv) homeGridEnd(rows, tv = true) until rows.size else homeCards(rows, tv = false).group

/** Home Grid's d-pad shape for Home's [rows] on [u]: its cards ([homeGridPlan]), then the tablet's dock. */
internal fun homeGridShape(rows: List<MainRow>, u: HomeUnits): HomeNavShape {
    val cells = homeGridPlan(rows, u).cells
    if (u.face != HomeFace.TV) return homeNavShape(cells, u)
    val end = homeGridEnd(rows, tv = true)
    return homeNavShape(cells, u, (end until rows.size).toList(), homeDockCentres(rows.drop(end), u))
}

/** Whether UP from [from] to [to] went down the list, or DOWN went up it: a wrap round its ends. */
internal fun wrapped(button: NxButton, from: Int, to: Int): Boolean =
    button == NxButton.UP && to > from || button == NxButton.DOWN && to < from
