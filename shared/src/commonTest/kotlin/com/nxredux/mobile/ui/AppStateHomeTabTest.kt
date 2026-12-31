package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.FakeRaStore
import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.achievements.RaGamePointer
import com.nxredux.mobile.achievements.RaPaths
import com.nxredux.mobile.achievements.fakePlatform
import com.nxredux.mobile.achievements.setsJson
import com.nxredux.mobile.cheats.db.*
import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.gametime.WindowTotals
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.ToolPins
import com.nxredux.mobile.storage.UserDataStore
import com.nxredux.mobile.ui.layouts.homeCards
import com.nxredux.mobile.ui.layouts.HOME_GROUP_MAX
import com.nxredux.mobile.ui.components.flipped
import com.nxredux.mobile.ui.layouts.HomeFrame
import com.nxredux.mobile.ui.layouts.HomeShelf
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred

/** The Home tab: Continue and the pinned rows, the stats strip, the shelves, pinned tools, and what a hidden Home tab skips. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateHomeTabTest : AppStateRig() {
    /** Home with Continue (Tetris), a pinned game (Mario) and every Apps tab tool pinned ([ToolPins.FILE] written before load). */
    private fun TestScope.homeFixture(
        settings: MemorySettings, runner: RecordingRunner = RecordingRunner(),
        data: FakeUserData = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"))),
        gameTime: GameTimeData? = null,
    ): AppState {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val files = MemoryPrivateFiles()
        val deps = { f: MemoryPrivateFiles -> AppDeps(settings, source, runner, RecordingPicker(), data, cheatDb = cheatDb(FakeCheatDbPlatform(), scope), privateFiles = f, compute = UnconfinedTestDispatcher(testScheduler), gameTime = gameTime) }
        // The tool keys this fixture offers: a throwaway state's Apps tab.
        val keys = AppState(deps(MemoryPrivateFiles()), scope).also { it.load(); advanceUntilIdle(); it.openTools() }.screen.value.toolRows().map { it.pinKey }
        files.files[ToolPins.FILE] = ToolPins.encode(keys)
        return AppState(deps(files), scope).also { it.load(); advanceUntilIdle() }
    }

    @Test fun home_list_rows_put_every_tool_before_browse_all_games() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.LIST) }
        val state = homeFixture(settings)
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertIs<MainRow.Continue>(rows[0])
        assertIs<MainRow.Pin>(rows[1])
        assertTrue(state.toolPins.isNotEmpty())
        assertEquals(MainRow.AllGames, rows.last())
        val (tools, games) = rows.drop(2).dropLast(1).let { it.takeLast(state.toolPins.size) to it.dropLast(state.toolPins.size) }
        assertTrue(tools.all { it is MainRow.PinnedTool }, "$rows")
        assertTrue(games.all { it is MainRow.Shelf }, "$rows")
    }

    private fun listHome() = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.LIST) }
    private fun gridHome() = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.GRID) }
    private val novaHome = HomeFrame(640f, 436f, false, insetStart = 38f, insetEnd = 38f)

    // Layouts → Home → Stats Hide: Home loses its This month card at once, back on the menu (not on the next rebuild).
    @Test fun hiding_home_stats_takes_the_cards_off_home_at_once() = runTest {
        val settings = gridHome()
        val state = homeFixture(settings)
        state.onHomeLayout(novaHome); advanceUntilIdle()
        assertTrue(MainRow.MonthCard in assertIs<Screen.Systems>(state.screen.value).rows)
        state.openSettings(SettingsSection.LAYOUT_HOME)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.HOME_STATS })
        state.padStep(NxButton.RIGHT); advanceUntilIdle()
        assertFalse(settings.menuHomeStats)
        repeat(4) { if (state.screen.value !is Screen.Systems) state.back() }
        advanceUntilIdle()
        assertTrue(MainRow.MonthCard !in assertIs<Screen.Systems>(state.screen.value).rows)
    }

    // Grid: Continue, This month, the pinned games, the suggestions, the tools' group, then Browse all games.
    @Test fun grid_home_rows_are_the_games_the_tools_then_browse_all() = runTest {
        val state = homeFixture(gridHome())
        state.onHomeLayout(novaHome); advanceUntilIdle()
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertIs<MainRow.Continue>(rows[0])
        assertEquals(MainRow.MonthCard, rows[1])
        val tools = state.toolPins.size
        assertTrue(tools in 1..HOME_GROUP_MAX, "fixture tools: $tools")
        assertIs<MainRow.Pin>(rows[2])
        assertEquals(MainRow.AllGames, rows.last())
        assertTrue(rows.dropLast(1).takeLast(tools).all { it is MainRow.PinnedTool }, "$rows")
    }

    // A on This month opens Game Tracker.
    @Test fun grid_home_month_card_opens_game_tracker() = runTest {
        val tracker = object : GameTimeData by NoGameTime { override suspend fun totals() = emptyList<GameTotal>() }
        val state = homeFixture(gridHome(), gameTime = tracker)
        state.onHomeLayout(novaHome); advanceUntilIdle()
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOf(MainRow.MonthCard))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.GameTime>(state.screen.value)
    }

    // List and Minimal have no tab names either: Browse all games, the last row and a chip of the tablet's dock, opens Games.
    @Test fun list_and_minimal_home_browse_all_games_opens_games() = runTest {
        for (style in listOf(MenuStyle.LIST, MenuStyle.MINIMAL)) for (frame in listOf(novaHome, HomeFrame(933f, 700f, false, insetStart = 38f, insetEnd = 38f))) {
            val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to style) })
            state.onHomeLayout(frame); advanceUntilIdle()
            val rows = assertIs<Screen.Systems>(state.screen.value).rows
            assertEquals(MainRow.AllGames, rows.last(), "$style $frame")
            state.select(rows.lastIndex)
            state.onButton(NxButton.A); advanceUntilIdle()
            assertEquals(MenuCategory.GAMES, state.screen.value.menuTab, "$style $frame")
        }
    }

    // List Home's Layout panel: Show badge, off by default, under List art.
    @Test fun list_home_layout_panel_shows_the_badges() = runTest {
        val settings = listHome()
        val state = homeFixture(settings)
        assertFalse(state.artLayout.value.homeListBadges)
        state.toggleLayoutMenu()
        repeat(2) { state.onButton(NxButton.DOWN) }
        assertEquals(LayoutPanelItem(LayoutSection.BADGES), assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        state.onButton(NxButton.RIGHT)
        assertTrue(settings.homeListBadges)
        assertTrue(state.artLayout.value.homeListBadges)
        state.onButton(NxButton.A)
        assertFalse(settings.homeListBadges)
    }

    // Carousel's All games card: A opens the Games tab.
    @Test fun carousel_home_all_games_opens_games() = runTest {
        val state = homeFixture(carouselHome())
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOf(MainRow.AllGames))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
    }

    // Minimal Home: the tools are names among the games. A held key's repeat goes through them and stops at the ends; a
    // fresh press wraps.
    @Test fun minimal_home_wraps_on_a_fresh_press_and_a_held_key_stops_at_the_ends() = runTest {
        val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.MINIMAL) })
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertIs<MainRow.Continue>(rows[0])
        assertEquals(state.toolPins.size, rows.count { it is MainRow.PinnedTool })
        repeat(rows.size + 1) { state.onButton(NxButton.DOWN, repeat = true) }
        assertEquals(rows.lastIndex, state.selection.value.index)
        state.onButton(NxButton.DOWN)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP, repeat = true)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)
        assertEquals(rows.lastIndex, state.selection.value.index)
    }

    @Test fun switching_home_layout_keeps_the_focused_game() = runTest {
        // A pinned game's index differs between Grid and List, so only finding it by row (homeFind) keeps it; a pinned
        // tool's happens to match here ([a_tool_behind_more_hands_its_focus_to_it] has one that moves).
        for (focus in listOf<(MainRow) -> Boolean>({ it is MainRow.Pin }, { it is MainRow.PinnedTool })) {
            val settings = MemorySettings(ContentRef("Home"))
            val state = homeFixture(settings)
            val s = assertIs<Screen.Systems>(state.screen.value)
            val at = s.rows.indexOfFirst(focus)
            state.select(at)
            val focused = s.rows[at]
            state.openSettings(SettingsSection.MAIN_MENU)
            state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.HOME); state.padStep(NxButton.LEFT)   // Home layout: Grid -> List
            state.onButton(NxButton.B); state.onButton(NxButton.B); state.onButton(NxButton.B)                // back to Home
            val now = assertIs<Screen.Systems>(state.screen.value)
            assertEquals(MenuStyle.LIST, state.styleOf(now))
            if (focused is MainRow.Pin) assertNotEquals(at, now.rows.indexOf(focused))   // the index moved
            assertEquals(focused, now.rows[state.selection.value.index])
        }
    }

    @Test fun list_home_shows_shelves_on_any_frame() = runTest {
        val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.LIST) })
        advanceUntilIdle()   // the game info read: shelves wait for it (gameInfoRead)
        // The fixture library has games never played (not Tetris, not Mario): Not started holds them on the stand-in frame.
        assertTrue(assertIs<Screen.Systems>(state.screen.value).rows.any { it is MainRow.Shelf && it.shelf == HomeShelf.NOT_STARTED })
    }

    @Test fun home_up_from_the_top_stays_not_the_bottom() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onGridLayout(3)                                // ignored: Home is no Grid
        state.onButton(NxButton.UP)
        assertEquals(0, state.selection.value.index)
    }

    // A held key never switches tab; UP and DOWN stay on a card of the row.
    @Test fun carousel_home_never_switches_tab_from_the_row() = runTest {
        val state = homeFixture(carouselHome())
        repeat(20) { state.onButton(NxButton.LEFT, repeat = true) }
        assertEquals(0, state.selection.value.index); assertEquals(MenuCategory.HOME, state.category())
        state.onButton(NxButton.UP); state.onButton(NxButton.DOWN)
        assertEquals(0, state.selection.value.index); assertEquals(MenuCategory.HOME, state.category())
    }

    // Carousel Home opens on Continue; LEFT goes to This month, through the tools' group, to All games.
    @Test fun carousel_home_starts_on_continue_and_left_goes_through_the_tools() = runTest {
        val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL) })
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertEquals(MainRow.AllGames, rows[0])
        val contIdx = rows.indexOfFirst { it is MainRow.Continue }
        assertEquals(contIdx, state.selection.value.index)
        assertEquals(2, state.toolPins.size)
        val first = contIdx - 3
        state.onButton(NxButton.LEFT); assertEquals(MainRow.MonthCard, state.homeFocus())
        state.onButton(NxButton.LEFT); assertEquals(first + 1, state.selection.value.index)   // the group's right-hand square
        assertTrue(homeStripRow(state.homeFocus()))
        state.onButton(NxButton.LEFT); assertEquals(first, state.selection.value.index)
        state.onButton(NxButton.LEFT); assertEquals(MainRow.AllGames, state.homeFocus())
    }

    @Test fun list_and_carousel_home_taps_select_then_open_a_pinned_game() = runTest {
        for (style in listOf(MenuStyle.LIST, MenuStyle.CAROUSEL)) {
            val runner = RecordingRunner()
            val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to style) }, runner)
            val rows = assertIs<Screen.Systems>(state.screen.value).rows
            val pin = rows.indexOfFirst { it is MainRow.Pin }
            val opens = !mainRowTakesTwoTaps(rows[pin])
            assertFalse(opens)
            tap(state, pin, opens)                                       // a pinned game: the first tap selects
            assertEquals(pin, state.selection.value.index); assertTrue(runner.launched.isEmpty())
            tap(state, pin, opens)                                       // the second plays it
            assertEquals(1, runner.launched.size)
        }
    }

    @Test fun list_home_up_from_the_top_wraps_to_the_last_row() = runTest {
        val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.LIST) })
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        state.onButton(NxButton.UP)
        assertEquals(rows.lastIndex, state.selection.value.index)
        state.select(0)
        state.onButton(NxButton.RIGHT); assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)   // the next tab
    }

    private fun carouselHome() = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL) }

    @Test fun carousel_home_remembers_pinned_tool_selection_across_tab_switches() = runTest {
        val state = homeFixture(carouselHome())
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        val tool = rows.indexOfFirst { it is MainRow.PinnedTool }
        assertTrue(tool >= 0)
        state.select(tool)
        state.onButton(NxButton.R1); state.onButton(NxButton.L1)         // Home left and back
        assertEquals(MenuCategory.HOME, state.category())
        assertEquals(tool, state.selection.value.index)                  // still on the pinned tool card
    }

    @Test fun carousel_home_switching_from_grid_follows_selected_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = homeFixture(settings)                                // Grid
        val pin = assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { it is MainRow.Pin }
        state.select(pin)
        settings.menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL)
        state.onButton(NxButton.R1); state.onButton(NxButton.L1)         // Home entered as Carousel, on Mario
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertIs<MainRow.Pin>(rows[state.selection.value.index])
        val contIdx = rows.indexOfFirst { it is MainRow.Continue }
        state.select(contIdx)
        assertEquals(contIdx, state.selection.value.index)
    }

    @Test fun carousel_home_unpinning_the_last_row_card_clamps_to_the_card_before_it() = runTest {
        // One game pinned, last in the row after the recent ones.
        val data = FakeUserData(recents = listOf(Recent(tetris), Recent(mario)), pins = listOf(Shortcut(mk, "Mario Kart")))
        val state = homeFixture(carouselHome().apply { showGameSuggestions = false }, data = data)
        advanceUntilIdle()
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        val last = rows.lastIndex
        assertEquals(mk, assertIs<MainRow.Pin>(rows[last]).entry.game.path)
        state.select(last)
        choose(state, ContextKind.UNPIN); advanceUntilIdle()
        val now = assertIs<Screen.Systems>(state.screen.value).rows
        assertTrue(now.none { it is MainRow.Pin && it.entry.game.path == mk })
        assertEquals(now.lastIndex, state.selection.value.index)
    }

    @Test fun list_and_carousel_home_pinning_a_shelf_game_follows_it_to_its_pin() = runTest {
        for (style in listOf(MenuStyle.LIST, MenuStyle.CAROUSEL)) {
            val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to style) })
            advanceUntilIdle()
            val shelf = assertIs<MainRow.Shelf>(state.screen.value.homeRows.last { it is MainRow.Shelf })
            state.selectHome { it == shelf }
            choose(state, ContextKind.PIN); advanceUntilIdle()
            val focused = assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index]
            assertEquals(shelf.entry.game.path, assertIs<MainRow.Pin>(focused, "$style").entry.game.path)
        }
    }

    @Test fun list_and_carousel_home_moves_recompute_the_stats_on_a_new_day() = runTest {
        for (style in listOf(MenuStyle.LIST, MenuStyle.CAROUSEL)) {
            val day = 86_400_000L
            var clock = 100 * day + 15 * 3_600_000L
            val gameTime = HomeGameTime()
            val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to style) }
            val state = state(settings, data = FakeUserData(recents = listOf(Recent(mk)), pins = listOf(Shortcut(tetris, "Tetris"))), now = { clock }, gameTime = gameTime)
            state.load(); advanceUntilIdle()
            val move = if (style == MenuStyle.LIST) NxButton.DOWN else NxButton.RIGHT
            val back = if (style == MenuStyle.LIST) NxButton.UP else NxButton.LEFT
            val calls = gameTime.windowCalls
            state.onButton(move); state.onButton(back); advanceUntilIdle()
            assertEquals(calls, gameTime.windowCalls, "$style")          // the same day: nothing
            clock = 101 * day + 3_600_000L
            state.onButton(move); advanceUntilIdle()                     // a focus move on a new day
            assertEquals(calls + 1, gameTime.windowCalls, "$style")
        }
    }

    // UP from the first row wraps to the last (a held key stays); a row's start stays on Home.
    @Test fun home_up_from_the_top_wraps_and_a_rows_start_stays() = runTest {
        val state = threeGamesTwoTools(); state.load(); advanceUntilIdle()
        state.onHomeLayout(PORT); advanceUntilIdle()
        state.select(0)
        state.onButton(NxButton.UP, repeat = true)           // held: stays
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)                          // fresh: the last row
        assertNotEquals(0, state.selection.value.index)
        state.onButton(NxButton.DOWN)                        // back to the first row
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.LEFT)                        // the row's start
        assertEquals(MenuCategory.HOME, state.category())
        assertEquals(0, state.selection.value.index)
    }

    // --- Home ---

    private val PORT = HomeFrame(475f, 291f, true)

    /** Home's stats strip as the screen shows it. */
    private val AppState.strip: HomeStrip get() = assertNotNull(homeView.value.strip)

    @Test fun a_on_continue_resumes_from_the_save_read_now_and_plays_without_one() = runTest {
        val runner = RecordingRunner()
        val resumable = HashMap(mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val data = FakeUserData(recents = listOf(Recent(tetris)), resumable = resumable)
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load(); advanceUntilIdle()
        assertIs<MainRow.Continue>(state.screen.value.homeRows[0])
        assertTrue(state.resumeInfo.value.canResume)                     // A Resume shows
        state.onButton(NxButton.A)
        assertEquals(9, runner.launched.single().resumeSlot)
        assertEquals("Tetris.gb", runner.launched.single().fileName)

        resumable.clear()                                                // the save is gone since the row was built
        state.select(0); state.onButton(NxButton.A)
        assertNull(runner.launched[1].resumeSlot)                        // plays: the row's slot is not used
        resumable[("GB" to "Tetris.gb")] = ResumeInfo(4)                 // a save made since
        state.select(0); state.onButton(NxButton.A)
        assertEquals(4, runner.launched[2].resumeSlot)
    }

    @Test fun a_pinned_game_on_home_resumes_its_save_or_plays() = runTest {
        val runner = RecordingRunner()
        val resumable = HashMap(mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))   // Tetris has a save, Mario none
        val data = FakeUserData(pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mario, "Mario")), resumable = resumable)
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()                     // landscape
        state.selectHome { it is MainRow.Pin && it.entry.game.path == tetris }; advanceUntilIdle()
        assertTrue(state.resumeInfo.value.canResume)
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(9, runner.launched.single().resumeSlot)             // resumed from its save
        state.onForeground(); advanceUntilIdle()                         // back from the game
        state.selectHome { it is MainRow.Pin && it.entry.game.path == mario }; advanceUntilIdle()
        assertFalse(state.resumeInfo.value.canResume)                    // no save: it plays
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals("Mario.gba", runner.launched[1].fileName)
        assertNull(runner.launched[1].resumeSlot)                        // played
        resumable[("GBA" to "Mario.gba")] = ResumeInfo(2)                // it saved while playing
        state.onForeground(); advanceUntilIdle()                         // back from the game: Mario is Continue, out of the row
        assertEquals(mario, assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.path)
        assertEquals(listOf(tetris), state.recentGames())                // Tetris, played before it
        assertTrue(state.screen.value.homeRows.none { it is MainRow.Pin })   // both pins are among the recent games
        state.select(0); advanceUntilIdle()
        assertTrue(state.resumeInfo.value.canResume)                     // its new save: it resumes
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(2, runner.launched[2].resumeSlot)
    }

    @Test fun menu_on_continue_offers_pin_and_pins_its_game() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris)))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        state.onButton(NxButton.MENU)
        assertEquals(ContextKind.PIN, menuKinds(state).first())
        assertTrue(ContextKind.GAME_SETTINGS in menuKinds(state))
        state.onButton(NxButton.A)
        assertEquals(listOf(tetris), data.pins.map { it.path })
        assertEquals(0, state.screen.value.homeRows.count { it is MainRow.Pin })   // Continue's game is the only pin: no pin row
        state.select(0); state.onButton(NxButton.MENU)
        assertEquals(ContextKind.UNPIN, menuKinds(state).first())       // pinned now: Unpin leads the full game menu
    }

    private fun noSuggestions() = MemorySettings(ContentRef("Home")).apply { showGameSuggestions = false }
    private fun AppState.shelfGames(shelf: HomeShelf) =
        screen.value.homeRows.filterIsInstance<MainRow.Shelf>().filter { it.shelf == shelf }.map { it.entry.game.path }
    private fun AppState.recentGames() = shelfGames(HomeShelf.RECENT)

    // Continue and the two games before it, then the pins and the suggestions: no game twice, none played suggested.
    @Test fun grid_home_shows_no_game_twice() = runTest {
        val settings = gridHome()
        val data = FakeUserData(recents = (1..4).map { Recent(b2Path(it)) }, pins = listOf(2, 5).map { Shortcut(b2Path(it), "G$it") })
        val state = state(settings, src = b2Source, data = data)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertEquals(listOf(2, 3).map(b2Path), state.recentGames())
        assertEquals(listOf(b2Path(5)), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.path })
        val tries = state.shelfGames(HomeShelf.TRY)
        assertTrue(tries.isNotEmpty() && tries.none { t -> t in (1..5).map(b2Path) }, "$tries")
        state.openSettings(SettingsSection.LAYOUT_HOME)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.label == "Game suggestions" })
        state.padStep(NxButton.RIGHT); advanceUntilIdle()
        assertFalse(settings.showGameSuggestions)
        repeat(4) { if (state.screen.value !is Screen.Systems) state.back() }
        advanceUntilIdle()
        assertEquals(emptyList(), state.shelfGames(HomeShelf.TRY))
    }

    // Nothing played yet: the Carousel opens on the first suggestion, and Show others swaps them, the focus staying on it.
    @Test fun carousel_home_before_the_first_game_suggests_games_beside_the_pins() = runTest {
        val state = state(carouselHome(), src = b2Source, data = FakeUserData(recents = emptyList(), pins = listOf(Shortcut(b2Path(1), "G1"))))
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        val tries = state.shelfGames(HomeShelf.TRY)
        assertEquals(3, tries.size)
        assertFalse(b2Path(1) in tries)
        assertEquals(tries[0], assertIs<MainRow.Shelf>(state.homeFocus()).entry.game.path)
        assertFalse(MainRow.MonthCard in state.screen.value.homeRows)
        state.selectHome { it == MainRow.ShowOthers }
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(MainRow.ShowOthers, state.homeFocus())
        assertNotEquals(tries, state.shelfGames(HomeShelf.TRY))
    }

    // The suggestions read every title, so a List turned into a Carousel is built without them and again once they are ready.
    @Test fun a_list_home_made_a_carousel_gets_its_suggestions_once_they_are_ready() = runTest {
        val settings = carouselHome().apply { menuStyles = menuStyles + (MenuCategory.HOME to MenuStyle.LIST) }
        val state = state(settings, src = b2Source, data = FakeUserData(recents = emptyList()))
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        settings.menuStyles = settings.menuStyles + (MenuCategory.HOME to MenuStyle.CAROUSEL)
        state.onHomeLayout(FOLD); advanceUntilIdle()
        assertTrue(state.shelfGames(HomeShelf.TRY).isNotEmpty())
    }

    // No pins: Browse all games follows Continue and This month on the grid; RIGHT walks from Continue to it.
    @Test fun without_pins_browse_all_games_follows_continue() = runTest {
        val state = state(noSuggestions(), data = FakeUserData(recents = listOf(Recent(tetris))), gameTime = HomeGameTime())
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertEquals(0, state.screen.value.homeRows.count { it is MainRow.Pin })   // Continue, no pins
        state.select(0)
        repeat(3) { if (state.homeFocus() != MainRow.AllGames) state.onButton(NxButton.RIGHT) }   // past This month
        assertEquals(MainRow.AllGames, state.homeFocus())
    }

    // The rows skip the Continue game; when Continue moves to another game, that one leaves the rows and the previous
    // one is the first recent game. A focused pin still shown stays focused (the identity remap), and so does the
    // remembered one.
    @Test fun the_pinned_rows_skip_the_continue_game_and_follow_it() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mario, "Mario"), Shortcut(mk, "Mario Kart DS")))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        fun pinPaths() = state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.path }
        assertEquals(listOf(mario, mk), pinPaths())                                // Tetris is Continue
        state.selectHome { it is MainRow.Pin && it.entry.game.path == mk }
        data.recents = listOf(Recent(mario), Recent(tetris))                      // Mario played since
        state.onForeground(); advanceUntilIdle()
        assertEquals(mario, assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.path)
        assertEquals(listOf(mk), pinPaths())                                       // Mario and Tetris are the recent games
        assertEquals(listOf(tetris), state.recentGames())
        fun focused() = state.screen.value.homeRows[state.selection.value.index]
        assertEquals(mk, assertIs<MainRow.Pin>(focused()).entry.game.path)        // focus kept on Mario Kart
    }

    // Continue's game the only pin: no pin row; RIGHT walks past This month to Browse all games.
    @Test fun the_continue_game_as_the_only_pin_leaves_no_pinned_row() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(tetris, "Tetris")))
        val state = state(noSuggestions(), data = data)
        state.load(); advanceUntilIdle()
        assertEquals(0, state.screen.value.homeRows.count { it is MainRow.Pin })   // Continue, no pin row
        state.select(0)
        repeat(3) { if (state.homeFocus() != MainRow.AllGames) state.onButton(NxButton.RIGHT) }   // past This month
        assertEquals(MainRow.AllGames, state.homeFocus())
    }

    // Home left open past midnight: the next Home show or focus move on a new day recomputes the stats (a date compare);
    // moves on the same day do not. On the stand-in (wide) frame Tetris sits inline right of Continue, so the moves are
    // RIGHT / LEFT.
    @Test fun the_stats_recompute_when_home_is_used_on_a_new_day() = runTest {
        val day = 86_400_000L
        var clock = 100 * day + 15 * 3_600_000L                          // Saturday 15:00 (UTC)
        val gameTime = HomeGameTime()
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(mk)), pins = listOf(Shortcut(tetris, "Tetris"))), now = { clock }, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        assertEquals(1, gameTime.windowCalls)
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.LEFT); state.onButton(NxButton.RIGHT); advanceUntilIdle()   // Continue, Tetris
        assertEquals(1, gameTime.windowCalls)                            // the same day: nothing
        clock = 101 * day + 3_600_000L                                   // Sunday 01:00
        state.onButton(NxButton.LEFT); advanceUntilIdle()                // a focus move
        assertEquals(2, gameTime.windowCalls)
        assertEquals(90 * day, gameTime.windows.last().first)            // the same month (from 1 April 1970)
        state.onButton(NxButton.RIGHT); advanceUntilIdle()
        assertEquals(2, gameTime.windowCalls)
        clock = 120 * day + 3_600_000L                                   // 1 May 01:00: a new month
        state.onButton(NxButton.R1); state.onButton(NxButton.L1); advanceUntilIdle()   // Home shown again
        assertEquals(3, gameTime.windowCalls)
        assertEquals(120 * day, gameTime.windows.last().first)
    }

    /** Counts what the main rows read for Home alone: the recents (Continue, Not started) and the games' save state frames. */
    private class HomeReadsData(val recents: List<Recent>, val pins: List<Shortcut> = emptyList()) : UserDataStore {
        var recentReads = 0
        var shotReads = 0
        var pinReads = 0
        override suspend fun readRecents(): List<Recent> { recentReads++; return recents }
        override suspend fun writeRecents(list: List<Recent>) {}
        override suspend fun readPins(): List<Shortcut> { pinReads++; return pins }
        override suspend fun writePins(list: List<Shortcut>) = true
        override suspend fun readHidden(): List<String> = emptyList()
        override suspend fun writeHidden(list: List<String>) = true
        override suspend fun resumeInfo(tag: String, fileName: String) = ResumeInfo.NONE
        override suspend fun hiddenStateShot(tag: String, fileName: String): String? { shotReads++; return null }
    }

    private val NO_HOME_VIEW = HomeView(null, 0, 0)

    /** Layouts → Home → Visible flipped, from anywhere. */
    private fun AppState.flipHomeVisible() {
        openSettings(SettingsSection.LAYOUT_HOME)
        select(assertIs<Screen.Settings>(screen.value).rows.indexOfFirst { it.kind == SettingsKind.TAB_SHOWN })
        padStep(NxButton.RIGHT)
    }

    // Home hidden in Layouts: a foreground (a game ended), new play time, a rescan and a new day read and compute nothing for it.
    @Test fun with_the_home_tab_hidden_nothing_is_read_built_or_computed_for_home() = runTest {
        val day = 86_400_000L
        var clock = 100 * day + 15 * 3_600_000L
        val gameTime = HomeGameTime(WindowTotals(3_600_000L, total(tetris, "Tetris", 3_600_000L)))
        val data = HomeReadsData(listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario")))
        val state = state(MemorySettings(ContentRef("Home")).apply { showHomeTab = false }, data = data, now = { clock }, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
        state.onForeground(); advanceUntilIdle()
        state.playTimeChanged(); advanceUntilIdle()
        state.rescanForTest(); advanceUntilIdle()
        state.goHome(); advanceUntilIdle()
        clock = 101 * day + 3_600_000L
        state.onButton(NxButton.R1); state.onButton(NxButton.L1); state.onForeground(); advanceUntilIdle()
        assertEquals(0, gameTime.windowCalls)                            // no stats query
        assertEquals(0, data.recentReads)
        assertEquals(0, data.shotReads)
        assertEquals(NO_HOME_VIEW, state.homeView.value)                 // no Home build: no shelves, no strip
        assertTrue(data.pinReads > 0)                                    // the pins are a game's menu's too
    }

    @Test fun hiding_the_home_tab_drops_the_built_home_and_showing_it_builds_it_once() = runTest {
        val gameTime = HomeGameTime(WindowTotals(3_600_000L, total(tetris, "Tetris", 3_600_000L)))
        val data = HomeReadsData(listOf(Recent(tetris)))
        val settings = listHome()
        val state = state(settings, data = data, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertTrue(state.homeView.value.shelves.isNotEmpty())
        assertEquals(1, gameTime.windowCalls)

        state.flipHomeVisible(); advanceUntilIdle()
        assertFalse(settings.showHomeTab)
        assertEquals(NO_HOME_VIEW, state.homeView.value)                 // the shelves and the stats went
        val reads = data.recentReads
        state.onForeground(); state.playTimeChanged(); advanceUntilIdle()
        assertEquals(reads, data.recentReads)
        assertEquals(1, gameTime.windowCalls)
        state.goHome(); advanceUntilIdle()
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
        assertEquals(NO_HOME_VIEW, state.homeView.value)

        state.flipHomeVisible(); advanceUntilIdle()
        assertTrue(settings.showHomeTab)
        assertEquals(reads + 1, data.recentReads)                        // one build, as a launch's
        state.goHome(); advanceUntilIdle()
        assertIs<MainRow.Continue>(state.screen.value.homeRows[0])
        assertTrue(state.homeView.value.shelves.isNotEmpty())
        assertEquals(true, state.homeView.value.stats?.computed)    // computed again, nothing kept from before
        assertEquals(2, gameTime.windowCalls)
        assertEquals(reads + 1, data.recentReads)
    }

    // Home hidden, then every other tab hidden too: the row falls back to Home, which builds when the menu shows it.
    @Test fun a_hidden_home_left_as_the_only_tab_builds_when_the_menu_shows_it() = runTest {
        val gameTime = HomeGameTime()
        val data = HomeReadsData(listOf(Recent(tetris)))
        val settings = MemorySettings(ContentRef("Home")).apply { showHomeTab = false }
        val state = state(settings, data = data, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        assertEquals(0, data.recentReads)
        settings.showGamesTab = false; settings.showConsolesTab = false; settings.showCollectionsTab = false; settings.showToolsTab = false
        state.goHome(); advanceUntilIdle()
        assertIs<MainRow.Continue>(state.screen.value.homeRows[0])
        assertEquals(1, data.recentReads)
        assertEquals(1, gameTime.windowCalls)
        // From a launch too.
        val fresh = state(settings, data = HomeReadsData(listOf(Recent(tetris))))
        fresh.load(); advanceUntilIdle()
        assertIs<MainRow.Continue>(fresh.screen.value.homeRows[0])
    }

    // What others read stays with Home hidden: the games' play time, the Recently Played list, the switcher.
    @Test fun with_the_home_tab_hidden_the_other_readers_keep_their_data() = runTest {
        val gameTime = object : GameTimeData by NoGameTime { override suspend fun byPath() = mapOf(tetris to total(tetris, "Tetris", 60_000L)) }
        val data = FakeUserData(recents = listOf(Recent(tetris)), resumable = tetrisResumable, pins = listOf(Shortcut(mario, "Mario")))
        val state = state(MemorySettings(ContentRef("Home")).apply { showHomeTab = false }, data = data, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        assertEquals(60_000L, state.gameInfo.value[tetris]?.totalMs)
        state.openSwitcher(); advanceUntilIdle()
        assertEquals(listOf("Tetris.gb"), assertIs<Screen.Switcher>(state.screen.value).entries.map { it.game.fileName })
        state.onButton(NxButton.B); advanceUntilIdle()
        state.openList(ListSource.Recent); advanceUntilIdle()
        assertEquals(listOf(tetris), assertIs<Screen.Games>(state.screen.value).entries.map { it.game.path })
    }

    @Test fun the_stats_card_follows_a_sign_in_made_in_a_tool_when_home_shows_again() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = MemorySettings(ContentRef("Home"))
        val gameTime = HomeGameTime()
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "GAME_TIME" }   // Game Tracker pinned on Home
        val state = AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), FakeUserData(recents = listOf(Recent(tetris))),
            gameTime = gameTime, privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        assertNull(state.strip.achievements)   // signed out: "Sign in"
        val calls = gameTime.windowCalls
        state.selectHome { it is MainRow.PinnedTool }
        state.onButton(NxButton.A); advanceUntilIdle()                   // a tool (Game Tracker)
        assertIs<Screen.GameTime>(state.screen.value)
        settings.raToken = "tok"; settings.raUsername = "user"           // signed in meanwhile
        state.onButton(NxButton.B); advanceUntilIdle()                   // back to Home: the card refreshes
        assertEquals(calls + 1, gameTime.windowCalls)
        assertEquals("0", state.strip.achievements)
        state.onButton(NxButton.R1); state.onButton(NxButton.L1); advanceUntilIdle()   // no change: a tab switch does not recompute
        assertEquals(calls + 1, gameTime.windowCalls)
        state.selectHome { it is MainRow.PinnedTool }
        state.onButton(NxButton.A); advanceUntilIdle()
        settings.raToken = null                                          // signed out
        state.onButton(NxButton.B); advanceUntilIdle()
        assertNull(state.strip.achievements)   // signed out: "Sign in"
    }
    @Test fun a_on_pick_a_game_lands_on_consoles() = runTest {
        val state = state(listHome())
        state.load(); advanceUntilIdle()
        assertEquals(listOf(MainRow.PickAGame), state.screen.value.homeRows.filterNot { it is MainRow.Shelf })   // nothing played, no pins
        state.onButton(NxButton.A)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun unpinning_the_focused_pin_moves_the_focus_to_the_next_item() = runTest {
        val data = FakeUserData(recents = listOf(Recent(mk)), pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mario, "Mario")))   // Continue: a game not pinned
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        state.selectHome { it is MainRow.Pin && it.entry.game.path == tetris }
        val at = state.selection.value.index
        choose(state, ContextKind.UNPIN)
        val rows = state.screen.value.homeRows
        assertEquals(at, state.selection.value.index)
        assertEquals(mario, assertIs<MainRow.Pin>(rows[at]).entry.game.path)   // the next pin, where the gone one was
        choose(state, ContextKind.UNPIN)                                 // the last pin: the rows go
        val after = state.screen.value.homeRows
        assertTrue(after.none { it is MainRow.Pin })
        assertEquals(minOf(at, after.lastIndex), state.selection.value.index)   // no pin left: the row now in its place
    }

    @Test fun stats_compute_on_the_first_show_and_on_foreground_but_not_on_a_tab_switch() = runTest {
        val gameTime = HomeGameTime(WindowTotals(3_600_000L, total(tetris, "Tetris (World)", 3_600_000L)))
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(tetris))), now = { 100 * 86_400_000L }, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        assertEquals(1, gameTime.windowCalls)
        // The calendar month so far: epoch day 100 is 11 April 1970, so from 1 April (day 90) 00:00 (UTC here) through now.
        assertEquals(90 * 86_400_000L to 100 * 86_400_000L, gameTime.windows.single())
        // Signed out: no count.
        assertEquals(HomeStrip("1h 0m", false, null), state.strip)
        state.onButton(NxButton.R1); state.onButton(NxButton.L1)
        assertEquals(1, gameTime.windowCalls)                            // a tab switch does not recompute
        state.onForeground(); advanceUntilIdle()
        assertEquals(2, gameTime.windowCalls)
    }

    /** Home's shelf rows on screen. */
    private val AppState.shelfRows: List<MainRow.Shelf> get() = screen.value.homeRows.filterIsInstance<MainRow.Shelf>()

    // The page keys its animations on its layout, not on each Screen (App.kt): closing a menu swaps in what it held back
    // itself, without Home having to report its frame again.
    @Test fun closing_a_menu_swaps_in_the_home_rows_it_held_back() = runTest {
        val state = b2Home(games = 3, tools = 7, recent = 3, style = MenuStyle.LIST); state.load(); advanceUntilIdle()   // Continue: G3; pins G1 G2
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertTrue(state.shelfRows.isNotEmpty())                         // every frame shows the shelves
        assertEquals(LAND, state.homeView.value.frame)
        val rows = state.screen.value.homeRows
        state.openContextMenu(rows.indices.first { rows[it] is MainRow.Continue }); advanceUntilIdle()   // its game menu
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
        state.onHomeLayout(PORT); advanceUntilIdle()                     // rebuilt behind the menu: held back
        assertEquals(rows, state.screen.value.homeRows)
        assertEquals(LAND, state.homeView.value.frame)
        state.closeContextMenu(); advanceUntilIdle()
        assertEquals(PORT, state.homeView.value.frame)
        assertTrue(state.shelfRows.isNotEmpty())
    }

    @Test fun shelves_show_on_the_large_frame() = runTest {
        val state = state(listHome())           // Tetris, Mario, Mario Kart: never played, no pins
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        val rows = state.screen.value.homeRows
        val tail = rows.takeLast(3).map { assertIs<MainRow.Shelf>(it) }  // the rows end with the shelves
        assertEquals(List(3) { HomeShelf.NOT_STARTED }, tail.map { it.shelf })
        assertEquals(setOf(tetris, mario, mk), tail.map { it.entry.game.path }.toSet())
        assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves)
    }

    // List Home on the portrait type shows the shelves too, once the game info is read.
    @Test fun list_home_on_a_portrait_frame_shows_shelves() = runTest {
        val state = state(listHome())           // Tetris, Mario, Mario Kart: never played, no pins
        state.load(); advanceUntilIdle()
        state.onHomeLayout(HomeFrame(400f, 700f, portrait = true)); advanceUntilIdle()
        val rows = state.screen.value.homeRows
        val tail = rows.takeLast(3).map { assertIs<MainRow.Shelf>(it) }
        assertEquals(List(3) { HomeShelf.NOT_STARTED }, tail.map { it.shelf })
        assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves)
    }

    @Test fun shelves_follow_the_frame() = runTest {
        val state = state(listHome())
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        state.select(state.screen.value.homeRows.lastIndex); advanceUntilIdle()   // on the last shelf game
        // Every frame shows the shelves; the focus stays in range as the rows are rebuilt.
        for (f in listOf(LAND, PORT, FOLD)) {
            state.onHomeLayout(f); advanceUntilIdle()
            assertEquals(3, state.shelfRows.size, "$f")
            assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves, "$f")
            assertTrue(state.selection.value.index in state.screen.value.homeRows.indices, "$f")
        }
    }

    @Test fun layouts_hides_the_not_started_shelf_and_reset_brings_it_back() = runTest {
        val settings = listHome()
        val state = state(settings)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves)
        state.openSettings(SettingsSection.LAYOUT_HOME)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(listOf("New", "Not started", "Most played", "Pick up again"), rows().filter { it.kind == SettingsKind.SHELF_SHOWN }.map { it.label })
        val i = rows().indexOfFirst { it.shelf == HomeShelf.NOT_STARTED }
        state.select(i); state.padStep(NxButton.RIGHT); advanceUntilIdle()
        assertFalse(settings.showNotStartedShelf)
        assertEquals("Hide", rows()[i].secondary)
        assertEquals(i, state.selection.value.index)
        assertEquals(emptyList(), state.homeView.value.shelves)          // hidden, and its games go to no other shelf
        state.onButton(NxButton.A); advanceUntilIdle()
        assertTrue(settings.showNotStartedShelf)
        assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves)
        settings.showNewShelf = false; settings.showNotStartedShelf = false
        state.onButton(NxButton.B)                                       // Reset to defaults is on Layouts itself
        state.select(rows().indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)   /* asks, then Reset */
        assertTrue(settings.showNewShelf && settings.showNotStartedShelf)
    }

    // Reset to defaults rebuilds Home as the single rows do: the shelf hidden by its row comes back on Home, not only in the setting.
    @Test fun reset_to_defaults_rebuilds_home_with_the_shelves_back() = runTest {
        val settings = listHome()
        val state = state(settings)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        state.openSettings(SettingsSection.LAYOUT_HOME)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(rows().indexOfFirst { it.shelf == HomeShelf.NOT_STARTED }); state.padStep(NxButton.RIGHT); advanceUntilIdle()
        assertEquals(emptyList(), state.homeView.value.shelves)
        state.onButton(NxButton.B)                                       // Layouts
        state.select(rows().indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)   /* asks, then Reset */; advanceUntilIdle()
        assertTrue(settings.showNotStartedShelf)
        assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves)   // Home rebuilt with it
    }

    @Test fun the_shelf_rows_show_only_with_the_home_tab() = runTest {
        val settings = listHome()
        val state = state(settings)
        state.load()
        fun shelves() = assertIs<Screen.Settings>(state.screen.value).rows.filter { it.kind == SettingsKind.SHELF_SHOWN }.map { it.shelf }
        state.openSettings(SettingsSection.LAYOUT_HOME)
        assertEquals(listOf(HomeShelf.NEW, HomeShelf.NOT_STARTED, HomeShelf.MOST_PLAYED, HomeShelf.PICK_UP), shelves())
        settings.showHomeTab = false
        state.openSettings(SettingsSection.LAYOUT_HOME)
        assertEquals(emptyList(), shelves())
    }

    @Test fun a_shelf_game_opens_like_a_pin() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(resumable = tetrisResumable)            // Tetris has a save, Mario none
        val state = state(listHome(), data = data, runner = runner)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        state.selectHome { it is MainRow.Shelf && it.entry.game.path == tetris }; state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(9, runner.launched.single().resumeSlot)             // resumed from its save
        state.onForeground(); advanceUntilIdle()                         // back from the game
        state.selectHome { it is MainRow.Shelf && it.entry.game.path == mario }; state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals("Mario.gba", runner.launched[1].fileName)
        assertNull(runner.launched[1].resumeSlot)                        // played
    }

    @Test fun the_shelf_menu_offers_full_game_options() = runTest {
        val state = state(listHome())
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        val at = state.screen.value.homeRows.indexOfFirst { it is MainRow.Shelf }
        val entry = assertIs<MainRow.Shelf>(state.screen.value.homeRows[at]).entry
        state.openContextMenu(at); advanceUntilIdle()                    // a long-press on the shelf game
        assertEquals(ContextMenus.itemsFor(ListSource.AllGames, entry, pinned = false), state.screen.value.contextMenu?.items)
        // Game Settings opens from Home and B returns to Home on the same row.
        pickOpenMenu(state, ContextKind.GAME_SETTINGS); advanceUntilIdle()
        assertIs<Screen.EmulatorOptions>(state.screen.value)
        state.onButton(NxButton.B); advanceUntilIdle()
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(at, state.selection.value.index)
    }

    // A cold start on the Fold: no shelves until play time is read, then they come once, by it (Tetris, played 100 days
    // ago, is never in Not started). The scan dates the games at day 0; the read lands on day 100, so none is New.
    @Test fun shelves_wait_for_game_info() = runTest {
        val gate = CompletableDeferred<Unit>()
        val gameTime = object : GameTimeData by NoGameTime {
            override suspend fun byPath(): Map<String, GameTotal> { gate.await(); return mapOf(tetris to total(tetris, "Tetris", 60_000L)) }
        }
        var clock = 0L
        val state = state(listHome(), now = { clock }, gameTime = gameTime)
        state.onHomeLayout(FOLD)
        state.load(); advanceUntilIdle()
        clock = 100 * 86_400_000L
        assertTrue(state.shelfRows.isEmpty())                            // game info not read yet
        assertTrue(state.homeView.value.shelves.isEmpty())
        gate.complete(Unit); advanceUntilIdle()
        val notStarted = state.shelfRows.filter { it.shelf == HomeShelf.NOT_STARTED }.map { it.entry.game.path }.toSet()
        assertEquals(setOf(mario, mk), notStarted)
        assertEquals(listOf(tetris), state.shelfRows.filter { it.shelf == HomeShelf.MOST_PLAYED }.map { it.entry.game.path })   // played: Most played (first) has it
    }

    // A failed play time read is not a read: no shelves (every game would show as Not started) until one succeeds.
    @Test fun a_failed_play_time_read_shows_no_shelves_until_one_succeeds() = runTest {
        var fail = true
        val gameTime = object : GameTimeData by NoGameTime {
            override suspend fun byPath(): Map<String, GameTotal> { if (fail) throw IllegalStateException("db"); return mapOf(tetris to total(tetris, "Tetris", 60_000L)) }
        }
        var clock = 0L                                                   // scanned on day 0, so none is New on day 100
        val state = state(listHome(), now = { clock }, gameTime = gameTime)
        state.onHomeLayout(FOLD)
        state.load(); advanceUntilIdle()
        clock = 100 * 86_400_000L
        assertTrue(state.shelfRows.isEmpty())
        assertTrue(state.homeView.value.shelves.isEmpty())
        fail = false
        state.onForeground(); advanceUntilIdle()                         // the next read works
        assertEquals(listOf(tetris), state.shelfRows.filter { it.shelf == HomeShelf.MOST_PLAYED }.map { it.entry.game.path })   // played: Most played (first) has it
    }

    // A play time read that fails after one that worked keeps the last good times: Tetris stays in Most played
    // with its time, not back in Not started.
    @Test fun a_failed_play_time_read_keeps_the_last_good_times() = runTest {
        var fail = false
        val gameTime = object : GameTimeData by NoGameTime {
            override suspend fun byPath(): Map<String, GameTotal> { if (fail) throw IllegalStateException("db"); return mapOf(tetris to total(tetris, "Tetris", 60_000L)) }
        }
        var clock = 0L                                                   // scanned on day 0, so none is New on day 100
        val state = state(listHome(), now = { clock }, gameTime = gameTime)
        state.onHomeLayout(FOLD)
        state.load(); advanceUntilIdle()
        clock = 100 * 86_400_000L
        fail = true
        state.onForeground(); advanceUntilIdle()                         // this read fails
        assertEquals(listOf(tetris), state.shelfRows.filter { it.shelf == HomeShelf.MOST_PLAYED }.map { it.entry.game.path })   // played: Most played (first) has it
        assertEquals(60_000L, state.gameInfo.value[tetris]?.totalMs)
    }

    // RetroAchievements failing alone still lets the shelves show (play time read).
    @Test fun a_failed_ra_read_alone_still_shows_the_shelves() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = listHome().apply { raUsername = "user"; raToken = "tok" }
        val store = FakeRaStore().apply { beforeList = { throw IllegalStateException("ra cache") } }   // not a RaStoreException: it escapes
        val controller = RaController(fakePlatform(store), settings, { null }, scope, now = { 0L })
        val gameTime = object : GameTimeData by NoGameTime {
            override suspend fun byPath(): Map<String, GameTotal> = mapOf(tetris to total(tetris, "Tetris", 60_000L))
        }
        var clock = 0L
        val state = AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), achievements = controller, gameTime = gameTime,
            now = { clock }, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.onHomeLayout(FOLD)
        state.load(); advanceUntilIdle()
        clock = 100 * 86_400_000L
        state.onForeground(); advanceUntilIdle()
        assertEquals(listOf(tetris), state.shelfRows.filter { it.shelf == HomeShelf.MOST_PLAYED }.map { it.entry.game.path })   // played: Most played (first) has it
        assertEquals(setOf(mario, mk), state.shelfRows.filter { it.shelf == HomeShelf.NOT_STARTED }.map { it.entry.game.path }.toSet())
    }

    // Pinning a shelf game moves it to the pins; the focus goes with it.
    @Test fun pinning_a_shelf_game_keeps_its_focus() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData())
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        val game = state.shelfRows.last().entry.game.path               // the last shelf game: no place lands on its pin
        state.selectHome { it is MainRow.Shelf && it.entry.game.path == game }
        choose(state, ContextKind.PIN); advanceUntilIdle()
        val focus = assertIs<MainRow.Pin>(state.homeFocus())
        assertEquals(game, focus.entry.game.path)
    }

    @Test fun stats_keep_their_values_while_a_new_computation_runs_and_show_dots_only_before_the_first() = runTest {
        val gameTime = HomeGameTime(WindowTotals(60_000L, total("/Roms/gone.gb", "Gone Game", 60_000L)))
        gameTime.gate = CompletableDeferred()
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(tetris))), now = { 0L }, gameTime = gameTime)
        state.load()
        assertEquals(HomeStrip("…", false, null), state.strip)   // "…" before the first (signed out: "Sign in")
        gameTime.gate!!.complete(Unit); advanceUntilIdle()
        val first = state.strip
        gameTime.gate = CompletableDeferred()
        gameTime.window = WindowTotals(0L, null)
        state.onForeground()
        assertEquals(first, state.strip)                                 // the old values while it runs
        gameTime.gate!!.complete(Unit); advanceUntilIdle()
        assertEquals(HomeStrip(NO_PLAY_YET, true, null), state.strip)   // nothing played: one line; signed out: Sign in
    }

    @Test fun a_played_games_unlock_in_the_window_counts_on_the_achievements_card() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = MemorySettings(ContentRef("Home")).apply { raUsername = "user"; raToken = "tok" }   // signed in (raEnabled off)
        val store = FakeRaStore()
        val hash = "a".repeat(32)
        // As GameActivity stores a played game's pointer: the parts of the path game time recorded (the session's gamePath).
        val ref = com.nxredux.mobile.storage.GamePath.split(tetris)!!
        store.put(RaPaths.game(hash), com.nxredux.mobile.achievements.RaJson.json.encodeToString(com.nxredux.mobile.achievements.RaGamePointer.serializer(),
            com.nxredux.mobile.achievements.RaGamePointer("GB", ref.sourceId, ref.relativeDir, ref.fileName, "Tetris")))
        store.put(RaPaths.sets(hash), setsJson(42, title = "Tetris", achievements = """{"ID":1,"Title":"First"},{"ID":2,"Title":"Second"}"""))
        val day = 86_400_000L
        val now = 100 * day
        store.put(RaPaths.session(42), """{"Success":true,"Unlocks":[{"ID":1,"When":${(now - day) / 1000}},{"ID":2,"When":${(now - 40 * day) / 1000}}]}""")   // one in the 5 weeks, one before
        val controller = RaController(fakePlatform(store), settings, { null }, scope, now = { now })
        val gameTime = HomeGameTime(WindowTotals(3_600_000L, total(tetris, "Tetris", 3_600_000L)), paths = setOf(tetris))
        val state = AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), FakeUserData(recents = listOf(Recent(tetris))),
            achievements = controller, gameTime = gameTime, now = { now }, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        assertEquals("1", state.strip.achievements)
    }

    @Test fun right_on_the_last_item_of_a_pinned_row_stays_held_or_fresh() = runTest {
        val data = FakeUserData(recents = listOf(Recent(mk)), pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mario, "Mario")))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(PORT)                                         // portrait: Mario, Browse all games a row
        state.selectHome { it is MainRow.Pin && it.entry.game.path == mario }
        state.onButton(NxButton.RIGHT)
        val last = state.screen.value.homeRows.lastIndex
        assertEquals(last, state.selection.value.index)                  // Browse all games, the row's last item
        state.onButton(NxButton.RIGHT, repeat = true)                    // held: stops at the edge
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)   // still on Home
        assertEquals(last, state.selection.value.index)
        state.onButton(NxButton.RIGHT)                                   // fresh: stays too
        assertEquals(MenuCategory.HOME, state.screen.value.menuTab)
        assertEquals(last, state.selection.value.index)
        state.onButton(NxButton.R1); state.onButton(NxButton.L1)
        assertEquals(last, state.selection.value.index)                  // Home kept its place
    }

    @Test fun left_on_continue_stays_held_or_fresh_and_l1_wraps_to_tools() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(tetris))))
        state.load(); advanceUntilIdle()
        state.onButton(NxButton.LEFT, repeat = true)
        assertEquals(0, state.selection.value.index)
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)   // still on Home
        state.onButton(NxButton.LEFT)
        assertEquals(0, state.selection.value.index)
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.L1)
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }
    private fun TestScope.threeGamesTwoTools(): AppState {
        val pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mario, "Mario"), Shortcut(mk, "Mario Kart DS"))
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "CHEAT_DB\nSETTINGS" }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), FakeUserData(pins = pins),
            cheatDb = cheatDb(FakeCheatDbPlatform(), scope), privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
    }
    private fun AppState.homePin(): String = when (val r = screen.value.homeRows[selection.value.index]) {
        is MainRow.Pin -> r.entry.game.shownName
        is MainRow.PinnedTool -> r.row.kind.name
        else -> r::class.simpleName.orEmpty()
    }

    // Every pin is on Home whatever the frame, in the same order: every pinned game, then the pinned tools.
    @Test fun every_pin_is_on_home_whatever_the_frame() = runTest {
        val state = threeGamesTwoTools(); state.load(); advanceUntilIdle()
        fun pins() = state.screen.value.homeRows.mapNotNull { (it as? MainRow.Pin)?.entry?.game?.shownName ?: (it as? MainRow.PinnedTool)?.row?.kind?.name }
        val expected = listOf("Tetris", "Mario", "Mario Kart DS", "CHEAT_DB", "SETTINGS")
        assertEquals(expected, pins())                                   // before Home reports its frame: the landscape stand-in
        state.onHomeLayout(LAND); assertEquals(expected, pins())
        state.onHomeLayout(PORT); assertEquals(expected, pins())
    }


    // A layout change keeps the focused tile by identity across orientation changes.
    @Test fun a_rotation_keeps_the_focused_tile() = runTest {
        val state = b2Home(games = 6, tools = 7); state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        state.selectHome { it is MainRow.Pin && it.entry.game.path == b2Path(4) }
        state.onHomeLayout(PORT); advanceUntilIdle()
        assertEquals(b2Path(4), assertIs<MainRow.Pin>(state.homeFocus()).entry.game.path)
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertEquals(b2Path(4), assertIs<MainRow.Pin>(state.homeFocus()).entry.game.path)
    }

    private fun AppState.homeFocus(): MainRow = screen.value.homeRows[selection.value.index]


    // Six GBA games, none pinned or played: the Grid suggests as many as its page holds, and Show others turns to the next.
    @Test fun a_first_run_grid_suggests_games_and_swaps_them() = runTest {
        val grid = b2Home(games = 0, tools = 0, style = MenuStyle.GRID); grid.load(); advanceUntilIdle()
        grid.onHomeLayout(HomeFrame(640f, 480f, false, insetStart = 20f, insetEnd = 20f, edge = 5f, row = 35f, twoLineName = true, topRow = false, homeGrid = true)); advanceUntilIdle()
        val first = grid.shelfRows
        assertEquals(3, first.size)
        val rows = grid.screen.value.homeRows
        assertEquals(listOf(MainRow.ShowOthers, MainRow.AllGames), rows.takeLast(2))
        grid.select(rows.indexOf(MainRow.ShowOthers))
        grid.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(MainRow.ShowOthers, grid.homeFocus())
        assertTrue(grid.shelfRows.none { it in first })
    }

    // Four Not started games: List and Carousel Home show 3.
    @Test fun a_shelf_shows_three_on_list_and_carousel() = runTest {
        for (style in listOf(MenuStyle.LIST, MenuStyle.CAROUSEL)) {
            val state = b2Home(games = 0, tools = 0, style = style); state.load(); advanceUntilIdle()
            for (f in listOf(PORT, FOLD)) {
                state.onHomeLayout(f); advanceUntilIdle()
                assertEquals(3, state.shelfRows.size, "$style $f")
            }
        }
    }



    @Test fun every_frame_has_the_same_group_of_tools() = runTest {
        val state = b2Home(games = 1, tools = 7); state.load(); advanceUntilIdle()
        for (f in listOf(TALL, PORT, LAND, FOLD)) {
            state.onHomeLayout(f); advanceUntilIdle()
            val rows = state.screen.value.homeRows
            assertEquals(HomeShelf.TRY, assertIs<MainRow.Shelf>(rows[0]).shelf)   // nothing played: one suggestion
            assertIs<MainRow.Pin>(rows[1])
            assertEquals(rows.lastIndex - HOME_GROUP_MAX until rows.lastIndex, homeCards(rows, tv = false).group, "$f")
            assertEquals(listOf(MainRow.MoreTools(4), MainRow.AllGames), rows.takeLast(2), "$f")
        }
        assertEquals(7, state.homeSheetTools().size)
    }

    // The view names the frame its rows were built for (none before the first report).
    @Test fun the_home_view_carries_the_frame_its_rows_were_built_for() = runTest {
        val state = b2Home(games = 3, tools = 2); state.load(); advanceUntilIdle()
        assertNull(state.homeView.value.frame)
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertEquals(LAND, state.homeView.value.frame)
        state.onHomeLayout(PORT); advanceUntilIdle()
        assertEquals(PORT, state.homeView.value.frame)
    }

    // A rebuild landing while the switcher is up publishes its own view; closing the switcher restores the older Home
    // rows, and their own view with them (frame, counts), not the newer one built meanwhile.
    @Test fun closing_the_switcher_restores_the_home_rows_own_view() = runTest {
        val state = b2Home(games = 3, tools = 7); state.load(); advanceUntilIdle()   // LAND (3 shelf items) vs PORT (4 shelf items)
        state.onHomeLayout(LAND); advanceUntilIdle()
        val landRows = state.screen.value.homeRows
        val landView = state.homeView.value
        state.openSwitcher(); advanceUntilIdle()
        assertIs<Screen.Switcher>(state.screen.value)
        state.onHomeLayout(PORT); advanceUntilIdle()                    // rebuilt for portrait off the menu
        assertEquals(PORT, state.homeView.value.frame)
        state.onButton(NxButton.B); advanceUntilIdle()
        assertEquals(landRows, state.screen.value.homeRows)              // the snapshot the switcher opened over
        assertEquals(landView, state.homeView.value)
        assertEquals(LAND, state.homeView.value.frame)
        state.onHomeLayout(PORT); advanceUntilIdle()                    // Home re-reports: the portrait rows swap in
        assertEquals(PORT, state.homeView.value.frame)
    }

    // A on a pinned tool opens it.
    @Test fun a_pinned_tool_tile_opens_its_tool() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "GAME_TIME" }   // Game Tracker pinned on Home
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), FakeUserData(recents = listOf(Recent(tetris))),
            gameTime = HomeGameTime(), privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        val at = state.screen.value.homeRows.indexOfFirst { it is MainRow.PinnedTool }
        state.select(at); state.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.GameTime>(state.screen.value)
    }

    // Focus stays on the same pinned game across orientation changes, both on Home and when switching away and back.
    @Test fun a_rotation_keeps_focus_on_the_same_game() = runTest {
        val state = b2Home(games = 3, tools = 7); state.load(); advanceUntilIdle()
        val g1 = MainRow.Pin(state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().first { it.entry.game.path == b2Path(1) }.entry)
        state.onHomeLayout(TALL); advanceUntilIdle()
        val at = state.screen.value.homeRows.indexOf(g1)
        state.select(at)
        state.onHomeLayout(PORT); advanceUntilIdle()
        assertEquals(g1, state.homeFocus())
        state.onButton(NxButton.R1)                                      // away from Home, rotated there, back
        state.onHomeLayout(LAND); advanceUntilIdle()
        state.onButton(NxButton.L1)
        assertEquals(g1, state.homeFocus())
        assertEquals(at, state.selection.value.index)
    }

    // Before Home's first report the rows are built on a stand-in frame; a move made then survives the
    // rebuild on the real frame, by identity.
    @Test fun the_first_layout_keeps_a_moved_selection() = runTest {
        val state = b2Home(games = 4, tools = 0, recent = 1); state.load(); advanceUntilIdle()
        state.onButton(NxButton.RIGHT)                                   // Continue (G1) to the card beside it
        val moved = state.homeFocus()
        assertTrue(moved !is MainRow.Continue, "moved: $moved")
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertEquals(moved, state.homeFocus())
        state.onHomeLayout(PORT); advanceUntilIdle()                     // the same rows on another board
        assertEquals(moved, state.homeFocus())
    }


    // List (every tool a row) to Grid (four places): the focus stays on the tool, or goes to the +N it went behind.
    @Test fun a_tool_behind_more_hands_its_focus_to_it() = runTest {
        for ((tool, lands) in listOf("Alpha" to null, "Extra 5" to MainRow.MoreTools(9))) {
            val state = b2Home(games = 6, tools = 12, style = MenuStyle.LIST); state.load(); advanceUntilIdle()
            assertEquals(12, state.screen.value.homeRows.count { it is MainRow.PinnedTool })
            state.selectHome { (it as? MainRow.PinnedTool)?.row?.label == tool }
            val focused = state.homeFocus()
            state.openSettings(SettingsSection.MAIN_MENU)
            state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.HOME); state.padStep(NxButton.RIGHT)   // Home layout: List -> Grid
            repeat(4) { if (state.screen.value !is Screen.Systems) state.onButton(NxButton.B) }
            advanceUntilIdle()
            assertEquals(MenuStyle.GRID, state.styleOf(assertIs<Screen.Systems>(state.screen.value)))
            assertEquals(lands ?: focused, state.homeFocus())
        }
    }

    // A on the group's +N opens the Pinned tools sheet.
    @Test fun more_tools_opens_the_sheet() = runTest {
        val state = b2Home(games = 6, tools = 12); state.load(); advanceUntilIdle()
        state.onHomeLayout(TALL); advanceUntilIdle()
        state.selectHome { it is MainRow.MoreTools }
        state.onButton(NxButton.A)
        assertEquals(0, state.homeToolsSheet.value)
    }

    @Test fun a_taller_home_frame_keeps_all_pinned_tools_and_the_focus() = runTest {
        val state = b2Home(games = 6, tools = 12); state.load(); advanceUntilIdle()
        state.onHomeLayout(PORT); advanceUntilIdle()
        val target = state.screen.value.homeRows.indexOfFirst { (it as? MainRow.PinnedTool)?.row?.label == "Alpha" }
        state.select(target)
        val hidden = PORT.copy(h = PORT.h + 44f)
        state.onHomeLayout(hidden); advanceUntilIdle()
        assertEquals(hidden, state.homeView.value.frame)
        assertEquals(12, state.homeSheetTools().size)
        assertEquals("Alpha", assertIs<MainRow.PinnedTool>(state.homeFocus()).row.label)
    }

    // Unpinning a focused tool on the Apps tab clamps focus cleanly on Home when returning.
    @Test fun unpinning_a_tool_keeps_focus_valid_on_home() = runTest {
        val state = b2Home(games = 1, tools = 9); state.load(); advanceUntilIdle()
        state.onHomeLayout(PORT); advanceUntilIdle()
        val settingsIdx = state.screen.value.homeRows.indexOfFirst { (it as? MainRow.PinnedTool)?.row?.kind == ToolKind.SETTINGS }
        assertTrue(settingsIdx >= 0)
        state.select(settingsIdx)
        stepUntil({ state.screen.value.menuTab == MenuCategory.TOOLS }) { state.onButton(NxButton.R1) }
        state.select(state.screen.value.let { assertIs<Screen.Systems>(it) }.rows.indexOfFirst { it is MainRow.Tool && it.row.kind == ToolKind.SETTINGS })
        choose(state, ContextKind.UNPIN_TOOL); advanceUntilIdle()
        stepUntil({ state.screen.value.menuTab == MenuCategory.HOME }) { state.onButton(NxButton.L1) }   // back to Home
        assertEquals(8, state.homeSheetTools().size)
        assertTrue(homeStripRow(state.homeFocus()), "focus: ${state.homeFocus()}")
    }

    @Test fun a_failed_stats_read_on_foreground_keeps_the_stat_rows() = runTest {
        val gameTime = object : GameTimeData by NoGameTime {
            var calls = 0
            override suspend fun window(sinceMs: Long, nowMs: Long): WindowTotals {
                if (++calls >= 2) throw IllegalStateException("database gone")
                return WindowTotals(3_600_000L, total(tetris, "Tetris", 3_600_000L))
            }
        }
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(tetris))), now = { 0L }, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        val before = state.strip
        assertEquals("1h 0m", before.played)
        state.onForeground(); advanceUntilIdle()
        assertEquals(2, gameTime.calls)
        assertEquals(before, state.strip)
    }
}
