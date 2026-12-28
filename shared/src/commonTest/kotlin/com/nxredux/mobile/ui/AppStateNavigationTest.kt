package com.nxredux.mobile.ui

import com.nxredux.mobile.cheats.db.*
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.components.FooterMode
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.layouts.LauncherChrome
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope

/** Moving with the pad: wraps and held keys in lists, grids, carousels and stacks, tab switches, letter jumps, paging and page slides. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateNavigationTest : AppStateRig() {
    /** Every tab and the game lists in Minimal, on the library of [with_a_tree_systems_load_then_games_then_launch]. */
    private fun TestScope.minimalEverywhere(runner: RecordingRunner, consoles: MenuStyle = MenuStyle.MINIMAL): AppState {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = MenuCategory.entries.associateWith { MenuStyle.MINIMAL } + (MenuCategory.CONSOLES to consoles)
            gameListStyle = MenuStyle.MINIMAL
        }
        return AppState(AppDeps(settings, source, runner, RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
            .also { it.load(); advanceUntilIdle() }
    }

    // A Minimal Consoles tab: A fades the other names on the console (its page the tab's: its list is Minimal too) and
    // opens its list by the morph once they have; the Minimal list's A launches its game at once.
    @Test fun minimal_tab_opens_after_its_fade_and_the_list_launches_at_once() = runTest {
        val runner = RecordingRunner()
        val state = minimalEverywhere(runner)
        val tabs = assertIs<Screen.Systems>(state.screen.value).tabs
        state.selectTab(tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        val consoles = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.CONSOLES, consoles.category)
        val nds = consoles.rows.indexOfFirst { (it as? MainRow.System)?.system?.tag == "NDS" }
        state.select(nds)
        state.onButton(NxButton.A)
        assertEquals(MinimalOpening(MenuCategory.CONSOLES, nds), state.minimalOpening.value)
        assertIs<Screen.Systems>(state.screen.value)   // not yet
        advanceTimeBy(MINIMAL_LEAVE_MS + 1)
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(NavMotion.MINIMAL_FORWARD, state.nav.value.motion)
        assertEquals(null, state.minimalOpening.value)   // the faded tab is gone
        assertEquals(listOf("Mario Kart DS"), games.games.map { it.shownName })
        state.onButton(NxButton.A)   // the game opens at once
        assertEquals(null, state.minimalOpening.value)
        advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        assertEquals("Mario Kart DS.nds", runner.launched[0].fileName)
    }

    // B on a Minimal list morphs back only to a Minimal tab; a List tab slides, and so does A from it into a Minimal list.
    @Test fun minimal_morphs_need_minimal_on_both_sides() = runTest {
        val state = minimalEverywhere(RecordingRunner())
        val tabs = assertIs<Screen.Systems>(state.screen.value).tabs
        state.selectTab(tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        val nds = assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { (it as? MainRow.System)?.system?.tag == "NDS" }
        state.select(nds)
        state.onButton(NxButton.A)
        advanceTimeBy(MINIMAL_LEAVE_MS + 1)
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.B)
        advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(NavMotion.MINIMAL_BACK, state.nav.value.motion)
        assertEquals(nds, state.selection.value.index)

        val list = minimalEverywhere(RecordingRunner(), consoles = MenuStyle.LIST)
        list.selectTab(assertIs<Screen.Systems>(list.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        list.select(assertIs<Screen.Systems>(list.screen.value).rows.indexOfFirst { (it as? MainRow.System)?.system?.tag == "NDS" })
        list.onButton(NxButton.A)
        advanceUntilIdle()
        assertIs<Screen.Games>(list.screen.value)
        assertEquals(NavMotion.FORWARD, list.nav.value.motion)
        list.onButton(NxButton.B)
        advanceUntilIdle()
        assertIs<Screen.Systems>(list.screen.value)
        assertEquals(NavMotion.BACK, list.nav.value.motion)
    }

    // A Minimal tab steps as a List: UP / DOWN wrap on a fresh press, a held key stops at the ends; LEFT / RIGHT switch tab.
    @Test fun a_minimal_tab_wraps_as_a_list() = runTest {
        val state = minimalEverywhere(RecordingRunner())
        val tabs = assertIs<Screen.Systems>(state.screen.value).tabs
        state.selectTab(tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        val count = assertIs<Screen.Systems>(state.screen.value).rows.size
        assertTrue(count > 1)
        state.select(count - 1)
        state.onButton(NxButton.DOWN, repeat = true)
        assertEquals(count - 1, state.selection.value.index)
        state.onButton(NxButton.DOWN)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)
        assertEquals(count - 1, state.selection.value.index)
        state.onButton(NxButton.RIGHT)
        assertTrue(assertIs<Screen.Systems>(state.screen.value).category != MenuCategory.CONSOLES)
    }

    // A sideways swipe steps through the shown tabs as L1 / R1 do, wrapping both ways; the tab beside shows as it will.
    @Test fun a_tab_swipe_wraps_over_the_shown_tabs_and_slides() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        fun tab() = assertIs<Screen.Systems>(state.screen.value).category
        state.swipeTab(-1)                                             // before Home: the last shown tab
        assertEquals(MenuCategory.TOOLS, tab())
        state.swipeTab(1)                                              // past the last: Home
        assertEquals(MenuCategory.HOME, tab())
        assertEquals(MenuCategory.GAMES, state.tabPage(1)?.first?.menuTab)   // the page beside, before the swipe lands on it
        assertEquals(MenuCategory.CONSOLES, state.tabPage(2)?.first?.menuTab)
        state.swipeTab(1)
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)         // the Games tab: a game list
        assertEquals(MenuCategory.CONSOLES, state.tabPage(2)?.first?.menuTab)   // its page beside
        state.swipeTab(1)
        assertEquals(MenuCategory.CONSOLES, tab())
    }

    @Test fun grid_tab_moves_by_tiles_and_stops_at_a_rows_start() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(3)
        assertEquals(3, state.selection.value.count)         // NDS, GB, GBA (a still grid, one row of 3)
        state.onButton(NxButton.RIGHT); assertEquals(1, state.selection.value.index); state.onButton(NxButton.LEFT)
        state.onButton(NxButton.LEFT)                        // the first console: stays
        assertEquals(0, state.selection.value.index)
        assertEquals(MenuCategory.CONSOLES, state.screen.value.menuTab)
    }

    @Test fun grid_right_on_the_last_tile_stays() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(3)
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.RIGHT)
        assertEquals(2, state.selection.value.index)         // the last tile
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.RIGHT)
        assertEquals(2, state.selection.value.index)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun grid_left_right_before_it_lays_out_stay_on_the_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        for (button in listOf(NxButton.RIGHT, NxButton.LEFT)) {
            state.onButton(button)
            assertEquals(0, state.selection.value.index)
            assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        }
    }

    @Test fun grid_down_steps_a_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(2)                                // 3 consoles in 2 columns: a still grid of two rows
        state.onButton(NxButton.DOWN)
        assertEquals(2, state.selection.value.index)         // index + columns
    }

    @Test fun grid_steps_by_the_reported_rows() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(1)                                // 3 consoles, 1 column: three rows
        state.onButton(NxButton.DOWN)                        // row 0 -> row 1
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.UP)                          // row 1 -> row 0
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)   // the top row: wraps to the last
        assertEquals(2, state.selection.value.index)
    }

    // The tall portrait's two columns of three rows: 3 consoles fit, so the grid is still, row by row.
    @Test fun tall_grid_of_two_columns_steps_rows_and_wraps() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(2)
        for (next in listOf(2, 0)) {                         // DOWN a row, wrapping in the column
            state.onButton(NxButton.DOWN)
            assertEquals(next, state.selection.value.index)
        }
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.UP)                          // the top row: wraps, clamped to the last tile
        assertEquals(2, state.selection.value.index)
    }

    @Test fun held_right_on_a_list_tab_does_not_cycle_tabs() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onConsoles()
        state.onButton(NxButton.RIGHT, repeat = true)        // a key repeat: no tab switch
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.LEFT, repeat = true)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.RIGHT)                       // a fresh press switches
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun held_and_fresh_right_on_a_grid_stop_at_the_rows_end() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(3)                                // 3 consoles in one row of 3
        state.onButton(NxButton.RIGHT)                       // fresh press: the next tile in the row
        repeat(5) {                                          // held: stops at the row's end, never leaves the tab
            state.onButton(NxButton.RIGHT, repeat = true)
            assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
            assertEquals(2, state.selection.value.index)
        }
        state.onButton(NxButton.RIGHT)                       // a fresh press from the last column: stays too
        assertEquals(2, state.selection.value.index)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun held_down_repeats_within_a_grid() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(2)
        state.onButton(NxButton.DOWN, repeat = true)         // repeats step as usual
        assertEquals(2, state.selection.value.index)
    }

    @Test fun list_tab_left_right_switch_tabs_up_wraps_to_the_bottom() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onConsoles()
        state.onButton(NxButton.RIGHT)                       // List: RIGHT is the next tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.UP)                          // wraps to the bottom of Tools
        assertEquals(state.selection.value.count - 1, state.selection.value.index)
        state.onButton(NxButton.LEFT)                        // back to Consoles, its remembered row
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun grid_columns_do_not_leak_to_another_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)   // Tools stays List
        state.onGridLayout(3)
        state.onButton(NxButton.R1)                          // Tools: a List tab
        state.onButton(NxButton.DOWN)
        assertEquals(1, state.selection.value.index)         // List step, not a grid row of 3
        state.onButton(NxButton.L1); state.onButton(NxButton.L1)   // back to Home: its own grid, not the 3 columns reported
        state.onButton(NxButton.DOWN)
        assertTrue(state.selection.value.index in 0 until state.selection.value.count)
    }

    // --- List and stack wrap (a fresh press), Layouts -> Page title hidden ---

    @Test fun main_menu_list_wraps_on_a_fresh_press_and_a_held_key_stops_at_the_ends() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onConsoles()
        val last = state.selection.value.count - 1
        state.onButton(NxButton.UP, repeat = true)                       // held at the first: stays
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)                                      // a fresh press: the last row
        assertEquals(last, state.selection.value.index)
        state.onButton(NxButton.DOWN, repeat = true)                     // held at the last: stays
        assertEquals(last, state.selection.value.index)
        state.onButton(NxButton.DOWN)                                    // a fresh press: the first
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.DOWN, repeat = true)                     // repeats still step inside the list
        assertEquals(1, state.selection.value.index)
    }

    @Test fun game_list_list_wraps_on_a_fresh_press_and_a_held_key_stops_at_the_ends() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.LIST }
        val state = AppState(AppDeps(settings, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.UP, repeat = true); assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP); assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.DOWN, repeat = true); assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.DOWN); assertEquals(0, state.selection.value.index)
    }

    @Test fun vertical_stacks_wrap_on_a_fresh_press_and_a_held_key_stops_on_the_main_menu_and_in_game_lists() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
            menuOrientations = mapOf(MenuCategory.CONSOLES to MenuOrientation.VERTICAL)
        }
        val menu = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        menu.onConsoles()
        menu.onButton(NxButton.UP, repeat = true); assertEquals(0, menu.selection.value.index)
        menu.onButton(NxButton.UP); assertEquals(2, menu.selection.value.index)
        menu.onButton(NxButton.DOWN, repeat = true); assertEquals(2, menu.selection.value.index)
        menu.onButton(NxButton.DOWN); assertEquals(0, menu.selection.value.index)

        for (style in listOf(MenuStyle.CAROUSEL, MenuStyle.BACKDROP)) {
            val games = MemorySettings(ContentRef("Home")).apply { gameListStyle = style; gameListOrientation = MenuOrientation.VERTICAL }
            val list = AppState(AppDeps(games, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
            list.load(); list.onConsoles(); list.openSelected()
            assertIs<Screen.Games>(list.screen.value)
            list.onButton(NxButton.UP, repeat = true); assertEquals(0, list.selection.value.index, "$style")
            list.onButton(NxButton.UP); assertEquals(2, list.selection.value.index, "$style")
            list.onButton(NxButton.DOWN, repeat = true); assertEquals(2, list.selection.value.index, "$style")
            list.onButton(NxButton.DOWN); assertEquals(0, list.selection.value.index, "$style")
        }
    }

    @Test fun a_held_key_stops_at_a_tab_grids_edge_a_fresh_press_wraps() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID) }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        state.onGridLayout(2)                                            // 0 1 / 2
        state.onButton(NxButton.RIGHT)
        state.onButton(NxButton.UP, repeat = true); assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.UP); assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.DOWN, repeat = true); assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.DOWN); assertEquals(0, state.selection.value.index)
    }

    @Test fun top_row_dropped_up_never_reaches_the_tabs_and_l1_r1_still_switch_tabs() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuTabWords = false; menuTabName = false; menuRecentIcon = false; menuSearchIcon = false
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID, MenuCategory.TOOLS to MenuStyle.CAROUSEL)
        }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        state.onGridLayout(2)                                            // 0 1 / 2
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.UP)      // the Grid's top row: wraps, never to the tabs
        assertEquals(2, state.selection.value.index); assertEquals(MenuCategory.CONSOLES, state.category())
        state.select(1)
        state.onButton(NxButton.R1)                                      // Tools: a Carousel row
        assertEquals(MenuCategory.TOOLS, state.category())
        val at = state.selection.value.index
        state.onButton(NxButton.UP); assertEquals(at, state.selection.value.index)
        state.onButton(NxButton.L1); assertEquals(MenuCategory.CONSOLES, state.category())
        state.onGridLayout(2)                                            // the Grid reports again
        state.onButton(NxButton.LEFT); state.onButton(NxButton.LEFT)     // the Grid's start: stays
        assertEquals(MenuCategory.CONSOLES, state.category())
        state.onButton(NxButton.L1)
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
        state.onButton(NxButton.L1); assertEquals(MenuCategory.HOME, state.category())
        state.select(0); state.onButton(NxButton.UP)                     // Home's top: stays
        assertEquals(0, state.selection.value.index); assertEquals(MenuCategory.HOME, state.category())
    }

    // The chrome follows the footer mode: touch only, no bar and the icons at the top; a controller, its hints.
    // UP on a Carousel's row stays either way.
    @Test fun the_chrome_follows_touch_only_then_a_controller() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuButtonHints = true; menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
        }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onFooterMode(FooterMode.BUTTONS)                           // no controller, no pad: touch only
        assertEquals(LauncherChrome(buttonHints = true, noBar = true, netplayHint = false), state.launcherChrome())
        state.onConsoles()
        state.onButton(NxButton.UP); assertEquals(0, state.selection.value.index)   // a row's UP: stays
        state.onFooterMode(FooterMode.HINTS)                             // a controller connects: the tabs stay, the hints beside them
        assertEquals(LauncherChrome(buttonHints = true), state.launcherChrome())
        state.onButton(NxButton.UP); assertEquals(0, state.selection.value.index)
    }

    @Test fun l1_r1_switch_tabs_from_the_content() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL) }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.TOOLS, state.category())
        state.onButton(NxButton.L1)
        assertEquals(MenuCategory.CONSOLES, state.category())
    }

    @Test fun game_lists_still_wrap_on_up_from_the_first_row() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.UP)
        assertEquals(2, state.selection.value.index)
    }

    @Test fun grid_up_from_the_top_row_wraps_to_the_last() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(2)                                // 0 1 / 2
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.UP)
        assertEquals(2, state.selection.value.index)         // the top row: the last row, clamped to its last tile
        state.onButton(NxButton.UP); assertEquals(0, state.selection.value.index)   // the row above
        state.onButton(NxButton.UP); assertEquals(2, state.selection.value.index)
        assertEquals(MenuCategory.CONSOLES, state.category())
    }

    @Test fun carousel_up_from_any_item_stays() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL) }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.DOWN)
        assertEquals(1, state.selection.value.index)         // DOWN in a row: nothing
        state.onButton(NxButton.UP)
        assertEquals(1, state.selection.value.index)         // UP too
        assertEquals(MenuCategory.CONSOLES, state.category())
    }

    @Test fun game_list_left_right_never_switch_tabs() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        state.openSelected()                                 // the first console's games
        val list = assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.LEFT); state.onButton(NxButton.RIGHT)   // List: no-ops
        assertSame(list, state.screen.value)
        settings.gameListStyle = MenuStyle.GRID
        state.onGridLayout(3)
        state.onButton(NxButton.LEFT); state.onButton(NxButton.RIGHT)   // Grid: stops at the ends
        assertSame(list, state.screen.value)
        assertEquals(0, state.selection.value.index)
    }

    @Test fun carousel_left_right_step_and_go_round_only_on_a_fresh_press() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL) }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        val count = state.selection.value.count
        assertEquals(3, count)                                  // the fixture's consoles, as in the grid tests
        state.onButton(NxButton.RIGHT); assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.UP); state.onButton(NxButton.DOWN)
        assertEquals(1, state.selection.value.index)            // UP and DOWN stay: the row keeps its item
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.RIGHT, repeat = true)
        assertEquals(2, state.selection.value.index)            // held at the end: stays
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.RIGHT)                          // fresh press past the end: round to the first
        assertEquals(0, state.selection.value.index)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun backdrop_game_list_goes_round_at_the_ends() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; carouselArt = CarouselArt.WHEEL }
        // The shared fixture has one game per console; a GB home with three games gives the row somewhere to go.
        val state = AppState(AppDeps(settings, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()                                    // the GB games
        val list = assertIs<Screen.Games>(state.screen.value)
        val count = state.selection.value.count
        assertEquals(3, count)
        state.onButton(NxButton.LEFT)                           // before the first: round to the last
        assertEquals(count - 1, state.selection.value.index)
        state.select(0)
        repeat(count - 1) { state.onButton(NxButton.RIGHT) }
        assertEquals(count - 1, state.selection.value.index)    // the last
        state.onButton(NxButton.UP); state.onButton(NxButton.DOWN)
        assertEquals(count - 1, state.selection.value.index)    // UP/DOWN do nothing in a row (no List wrap)
        state.onButton(NxButton.RIGHT)                          // past the last: round to the first, no tab switch
        assertEquals(0, state.selection.value.index)
        assertSame(list, state.screen.value)
    }

    @Test fun grid_then_carousel_tab_steps_by_one_and_both_keep_their_rows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID, MenuCategory.TOOLS to MenuStyle.CAROUSEL)
        }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        state.onGridLayout(3)                                   // Consoles: a still grid, one row of 3
        state.onButton(NxButton.RIGHT); assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.R1)                             // Tools: a Carousel tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(ListSelection(0, 2), state.selection.value)
        state.onButton(NxButton.RIGHT)                          // a row step of 1, not the grid's 3 columns
        assertEquals(1, state.selection.value.index)
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.UP)                             // UP in a row: stays, the item kept
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.L1)                             // back to the Grid tab: its row kept
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.R1)                             // and Tools kept its row
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(1, state.selection.value.index)
    }

    @Test fun one_item_carousel_tab_stays_put() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + mapOf(MenuCategory.COLLECTIONS to MenuStyle.CAROUSEL) }
        // The Co-op library gives a Collections tab with exactly one row.
        val state = state(settings, src = twoConsoles(coOp = true)).also { it.load() }
        state.openCollectionsTab()
        assertEquals(ListSelection(0, 1), state.selection.value)
        state.onButton(NxButton.RIGHT, repeat = true)           // held: stays put
        assertEquals(MenuCategory.COLLECTIONS, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.RIGHT)                          // fresh: both ends at once
        assertEquals(MenuCategory.COLLECTIONS, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(ListSelection(0, 1), state.selection.value)
    }

    @Test fun one_game_carousel_game_list_stays_put() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL }
        val state = AppState(AppDeps(settings, gbHome("Tetris.gb"), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()                                    // the GB games: one
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSelection(0, 1), state.selection.value)
        state.onButton(NxButton.RIGHT)
        assertEquals(0, state.selection.value.index)
        assertSame(list, state.screen.value)
        state.onButton(NxButton.RIGHT, repeat = true); state.onButton(NxButton.LEFT)
        assertEquals(0, state.selection.value.index)
        assertSame(list, state.screen.value)
    }

    @Test fun vertical_carousel_tab_steps_up_down_wraps_and_switches_tab_on_left_right() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
            menuOrientations = mapOf(MenuCategory.CONSOLES to MenuOrientation.VERTICAL)
        }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        assertEquals(3, state.selection.value.count)
        state.onButton(NxButton.DOWN); assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.DOWN); assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.DOWN, repeat = true); assertEquals(2, state.selection.value.index)   // held at the last: stops
        state.onButton(NxButton.DOWN); assertEquals(0, state.selection.value.index)                  // a fresh press: wraps to the first
        state.onButton(NxButton.UP, repeat = true)                                                   // held at the first: stays
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)                                                                  // a fresh press: the last
        assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.UP)                                                                  // a step
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.RIGHT, repeat = true)                                                // held: no tab switch, no step
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.RIGHT)                                                               // a fresh press: the next tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.L1)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.LEFT)                                                                // a fresh LEFT: the tab before
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
    }

    @Test fun list_game_list_keeps_its_up_wrap_with_a_stored_vertical() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.LIST; gameListOrientation = MenuOrientation.VERTICAL }
        val state = AppState(AppDeps(settings, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()                                    // the GB games
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(3, state.selection.value.count)
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(list))
        state.onButton(NxButton.UP)                             // List: UP on the first wraps to the last
        assertEquals(2, state.selection.value.index)
        assertSame(list, state.screen.value)
    }

    @Test fun vertical_game_lists_wrap_on_a_fresh_press_and_ignore_left_right() = runTest {
        for (style in listOf(MenuStyle.BACKDROP, MenuStyle.CAROUSEL)) {
            val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = style; gameListOrientation = MenuOrientation.VERTICAL }
            val state = AppState(AppDeps(settings, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
            state.load()
            state.onConsoles()
            state.openSelected()                                    // the GB games
            val list = assertIs<Screen.Games>(state.screen.value)
            assertEquals(3, state.selection.value.count)
            state.onButton(NxButton.UP, repeat = true)              // held at the first: stays
            assertEquals(0, state.selection.value.index); assertSame(list, state.screen.value)
            state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN, repeat = true)
            assertEquals(2, state.selection.value.index, "$style")  // the last: a held key stops
            state.onButton(NxButton.LEFT); state.onButton(NxButton.RIGHT)
            assertEquals(2, state.selection.value.index)            // LEFT / RIGHT do nothing
            assertSame(list, state.screen.value)
        }
        // A Grid ignores a stored Vertical: RIGHT steps as the Grid's.
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.GRID; gameListOrientation = MenuOrientation.VERTICAL }
        val state = AppState(AppDeps(settings, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()
        state.onGridLayout(3)
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.selection.value.index)
    }

    // --- Page slides: only a user's move into or out of a list (and the switcher) steps the navigation ---

    @Test fun a_into_a_console_slides_forward_and_b_slides_back() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        assertEquals(NavStep(), state.nav.value)                         // start-up lands without a slide
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { it is MainRow.System && it.system.tag == "GB" })
        state.onButton(NxButton.A)
        assertIs<Screen.Games>(state.screen.value)
        assertEquals(NavStep(1, NavMotion.FORWARD), state.nav.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.UP)      // moves within the list do not slide
        assertEquals(1, state.nav.value.seq)
        state.onButton(NxButton.B)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(NavStep(2, NavMotion.BACK), state.nav.value)
    }

    @Test fun a_collection_list_slides_both_ways_and_the_tab_switch_does_not() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = sourceWithCollections())
        state.load()
        state.openCollectionsTab()                                       // a tab switch: no slide
        assertEquals(NavStep(), state.nav.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // RPGs
        assertIs<Screen.Games>(state.screen.value)
        assertEquals(NavStep(1, NavMotion.FORWARD), state.nav.value)
        state.onButton(NxButton.B)
        state.screen.value.collectionNames()
        assertEquals(NavStep(2, NavMotion.BACK), state.nav.value)
        state.onButton(NxButton.UP); state.onButton(NxButton.A)         // Racing is empty: nothing opens, nothing slides
        state.screen.value.collectionNames()
        assertEquals(2, state.nav.value.seq)
    }

    @Test fun select_slides_the_switcher_up_and_b_slides_it_down() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris)), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val state = stateWith(data, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.SELECT)
        assertIs<Screen.Switcher>(state.screen.value)
        assertEquals(NavStep(1, NavMotion.SWITCHER_OPEN), state.nav.value)
        state.onButton(NxButton.B)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(NavStep(2, NavMotion.SWITCHER_CLOSE), state.nav.value)
    }

    @Test fun refreshes_menus_and_settings_do_not_slide() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", "Zelda.gb")))
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)                                       // the GB list
        assertEquals(1, state.nav.value.seq)
        rename(state, "Zed Tetris")                                      // the list rebuilds in place
        assertIs<Screen.Games>(state.screen.value)
        assertEquals(1, state.nav.value.seq)
        state.onButton(NxButton.MENU); state.onButton(NxButton.B)        // a context menu opens and closes
        assertEquals(1, state.nav.value.seq)
        state.onButton(NxButton.B)
        assertEquals(2, state.nav.value.seq)
        state.openTools(); state.back()                                  // Tools and back: no slide
        state.openSettings(SettingsSection.LIBRARY); state.back()        // nor Settings
        assertEquals(2, state.nav.value.seq)
    }

    /** A Game Boy list of eight games over four letter groups: # (0), A (1-2), B (3), C (4-5), Z (6-7). */
    private val lettersSource = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("1942.gb", "Alleyway.gb", "Asteroids.gb", "Battletoads.gb", "Castlevania.gb", "Contra.gb", "Zelda.gb", "Zoids.gb"),
        ),
    )

    private fun TestScope.lettersList(style: MenuStyle, orientation: MenuOrientation = MenuStyles.DEFAULT_ORIENTATION): AppState {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = style; gameListOrientation = orientation }
        val state = state(settings, src = lettersSource)
        state.load()
        state.openConsole("GB")
        assertEquals(listOf("1942", "Alleyway", "Asteroids", "Battletoads", "Castlevania", "Contra", "Zelda", "Zoids"),
            assertIs<Screen.Games>(state.screen.value).entries.map { it.shown })
        return state
    }

    @Test fun l1_and_r1_jump_by_letter_in_a_console_list_in_every_layout() = runTest {
        for (style in MenuStyle.entries) for (orientation in MenuOrientation.entries) {
            val state = lettersList(style, orientation)
            val at = { state.selection.value.index }
            state.onButton(NxButton.R1); assertEquals(1, at(), "$style $orientation")       // # -> A
            state.onButton(NxButton.R1); assertEquals(3, at())                                // A -> B
            state.onButton(NxButton.R1, repeat = true); assertEquals(4, at())                 // held: on to C
            state.onButton(NxButton.DOWN)                                                     // Contra, inside C
            state.onButton(NxButton.L1); assertEquals(3, at())                                // the previous group: B
            state.select(7); state.onButton(NxButton.R1); assertEquals(7, at())               // the last group: stays
            assertIs<Screen.Games>(state.screen.value)                                        // no tab switched
        }
    }

    // Consoles, Collections and Tools: L2 / R2 move to the next or previous letter of the tab's names, as a game list's
    // jump ([ListJumps.letter]); the tab stays (L1 / R1 are the tabs').
    @Test fun l2_and_r2_jump_by_letter_on_the_consoles_and_tools_tabs() = runTest {
        val state = searchState(MemorySettings(ContentRef("Home")))
        for (category in listOf(MenuCategory.CONSOLES, MenuCategory.TOOLS)) {
            state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == category })
            val names = assertIs<Screen.Systems>(state.screen.value).rows.map {
                when (it) { is MainRow.System -> it.system.displayName; is MainRow.Tool -> it.row.label; else -> error("$it") }
            }
            assertTrue(names.map(ListJumps::group).distinct().size > 1, "$category $names")
            state.select(0)
            state.onButton(NxButton.R2)
            val at = state.selection.value.index
            assertEquals(ListJumps.letter(names, 0, 1), at, "$category")
            assertTrue(at > 0, "$category")
            state.onButton(NxButton.L2)
            assertEquals(ListJumps.letter(names, at, -1), state.selection.value.index, "$category")
            assertEquals(category, assertIs<Screen.Systems>(state.screen.value).category)
        }
    }

    @Test fun a_held_shoulder_jumps_on_by_letter_and_does_nothing_else() = runTest {
        val state = lettersList(MenuStyle.LIST, MenuStyles.DEFAULT_ORIENTATION)
        val at = { state.selection.value.index }
        for ((next, prev) in listOf(NxButton.R1 to NxButton.L1, NxButton.R2 to NxButton.L2)) {
            state.onButton(next); assertEquals(1, at(), "$next")                              // # -> A
            state.onButton(next, repeat = true); assertEquals(3, at(), "$next")               // held: B, C, Z, then it stays
            state.onButton(next, repeat = true); assertEquals(4, at(), "$next")
            state.onButton(next, repeat = true); assertEquals(6, at(), "$next")
            state.onButton(next, repeat = true); assertEquals(6, at(), "$next")
            state.onButton(prev)
            repeat(4) { state.onButton(prev, repeat = true) }
            assertEquals(0, at(), "$prev")
        }
        state.onButton(NxButton.MENU)                                                         // the context menu over the list
        val menu = state.screen.value
        assertNotNull(assertIs<Screen.Games>(menu).menu)
        for (b in listOf(NxButton.L1, NxButton.R1, NxButton.L2, NxButton.R2)) state.onButton(b, repeat = true)
        assertEquals(menu, state.screen.value)
        assertEquals(0, at())

        val tabs = letteredTab()
        tabs.onButton(NxButton.R1)                                                            // Consoles
        for (b in listOf(NxButton.R1, NxButton.L1)) {
            tabs.onButton(b, repeat = true)
            assertEquals(MenuCategory.CONSOLES, tabs.category(), "$b")                        // a held L1 / R1 never switches tab
        }
    }

    @Test fun recently_played_is_not_in_name_order_so_l1_and_r1_do_nothing() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris), Recent(mk), Recent(mario)))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        state.openList(ListSource.Recent); advanceUntilIdle()
        assertEquals(listOf("Tetris", "Mario Kart DS", "Mario"), assertIs<Screen.Games>(state.screen.value).entries.map { it.shown })
        state.onButton(NxButton.R1); assertEquals(0, state.selection.value.index)
        state.select(2); state.onButton(NxButton.L1); assertEquals(2, state.selection.value.index)
        assertIs<Screen.Games>(state.screen.value)
    }

    @Test fun left_and_right_page_by_the_rows_shown_in_list_minimal_and_the_vertical_stacks() = runTest {
        val layouts = listOf(
            MenuStyle.LIST to MenuStyles.DEFAULT_ORIENTATION, MenuStyle.MINIMAL to MenuStyles.DEFAULT_ORIENTATION,
            MenuStyle.CAROUSEL to MenuOrientation.VERTICAL, MenuStyle.BACKDROP to MenuOrientation.VERTICAL,
        )
        for ((style, orientation) in layouts) {
            val state = lettersList(style, orientation)
            val at = { state.selection.value.index }
            state.onPageRows(3)                                                               // the layout shows three rows
            state.onButton(NxButton.RIGHT); assertEquals(3, at(), "$style $orientation")
            state.onButton(NxButton.RIGHT, repeat = true); assertEquals(6, at())              // held: another page
            state.onButton(NxButton.RIGHT); assertEquals(7, at())                             // stops on the last
            state.onButton(NxButton.LEFT); assertEquals(4, at())
            state.onButton(NxButton.LEFT); state.onButton(NxButton.LEFT); assertEquals(0, at())   // stops on the first
            assertIs<Screen.Games>(state.screen.value)
        }
    }

    @Test fun left_and_right_still_step_one_tile_in_a_grid_and_a_horizontal_row() = runTest {
        for (style in listOf(MenuStyle.CAROUSEL, MenuStyle.BACKDROP)) {
            val state = lettersList(style, MenuOrientation.HORIZONTAL)
            state.onPageRows(3)
            state.onButton(NxButton.RIGHT); assertEquals(1, state.selection.value.index, "$style")
        }
        val grid = lettersList(MenuStyle.GRID)
        grid.onGridLayout(4); grid.onPageRows(3)
        grid.onButton(NxButton.RIGHT); assertEquals(1, grid.selection.value.index)
    }
}
