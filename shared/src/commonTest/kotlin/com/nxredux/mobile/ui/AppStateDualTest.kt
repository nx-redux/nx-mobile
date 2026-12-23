package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.library.fits
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.NoUserData
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.UserDataStore
import com.nxredux.mobile.ui.components.nxTap
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Two screens: what the bottom and the top show, taps on the top, and the actions for an app on either screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateDualTest : AppStateRig() {
    // --- The menu on the second display ---

    @Test fun skinDualMenuTurnsTheDualMenuOn() = runTest {
        val f = panelFixture()
        f.state.onSkinDualMenu(true)
        assertTrue(f.state.dualMenu.value)
        assertFalse(f.state.displayDualMenu.value)
    }

    @Test fun displayOffKeepsSkinDual() = runTest {
        val f = panelFixture()
        f.state.onSkinDualMenu(true)
        f.state.onDualMenu(false)   // the second display's sync, no display there
        assertTrue(f.state.dualMenu.value)
        f.state.onDualMenu(true)
        assertTrue(f.state.displayDualMenu.value)
        f.state.onDualMenu(false); f.state.onSkinDualMenu(false)
        assertFalse(f.state.dualMenu.value)
    }

    @Test fun an_app_on_the_top_screen_ends_the_main_menus_menu_with_its_actions() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        val ran = mutableListOf<TopScreenAction>()
        state.topScreenAction = { ran += it; null }
        state.onScreenApps("Video", null)
        state.select(0); state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.OPEN_CONSOLES, ContextKind.MOVE_TOP_APP_DOWN, ContextKind.CLOSE_TOP_APP), menuKinds(state).takeLast(3))
        val menu = assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals(listOf("Move Video to bottom screen", "Close Video"), menu.items.takeLast(2).map { it.label })
        state.onButton(NxButton.B)
        choose(state, ContextKind.CLOSE_TOP_APP)
        assertEquals(listOf(TopScreenAction.CLOSE), ran)
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        state.onScreenApps(null, null)
        state.onButton(NxButton.MENU)
        assertEquals(ContextKind.OPEN_CONSOLES, menuKinds(state).last())
        state.onButton(NxButton.B)
        state.onScreenApps("Video", null)
        state.selectTab(1); state.gamesTab()                                  // the Games tab: its game's menu ends with them too
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.MOVE_TOP_APP_DOWN, ContextKind.CLOSE_TOP_APP), menuKinds(state).takeLast(2), menuKinds(state).toString())
    }

    @Test fun an_app_on_each_screen_offers_swap_and_both_moves() {
        assertEquals(
            listOf(ContextItem(ContextKind.SWAP_SCREENS, "Swap screens"), ContextItem(ContextKind.MOVE_TOP_APP_DOWN, "Move Video to bottom screen"),
                ContextItem(ContextKind.MOVE_BOTTOM_APP_UP, "Move Racer to top screen"), ContextItem(ContextKind.CLOSE_TOP_APP, "Close Video")),
            topScreenItems("Video", "Racer"),
        )
        assertEquals(emptyList(), topScreenItems(null, null))
    }

    @Test fun a_bottom_app_with_the_top_free_offers_only_its_move_up() =
        assertEquals(listOf(ContextItem(ContextKind.MOVE_BOTTOM_APP_UP, "Move Racer to top screen")), topScreenItems(null, "Racer"))

    @Test fun the_touch_button_moves_the_bottom_app_up_while_the_top_is_free() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        val ran = mutableListOf<TopScreenAction>()
        state.topScreenAction = { ran += it; null }
        assertFalse(state.topScreenActions.value)
        state.onScreenApps(null, "Racer")
        assertTrue(state.topScreenActions.value)
        assertTrue(state.openTopScreenMenu())
        assertEquals(listOf(ContextKind.MOVE_BOTTOM_APP_UP), menuKinds(state))
        state.onButton(NxButton.A)
        assertEquals(listOf(TopScreenAction.BOTTOM_TO_TOP), ran)
        state.onScreenApps(null, null)
        assertFalse(state.topScreenActions.value)
    }

    @Test fun a_bottom_app_with_the_top_free_ends_the_main_menus_menu() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        state.onScreenApps(null, "Racer")
        state.select(0); state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.OPEN_CONSOLES, ContextKind.MOVE_BOTTOM_APP_UP), menuKinds(state).takeLast(2))
    }

    @Test fun each_action_kind_runs_its_action() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        val ran = mutableListOf<TopScreenAction>()
        state.topScreenAction = { ran += it; null }
        state.onScreenApps("Video", "Racer")
        for (kind in listOf(ContextKind.SWAP_SCREENS, ContextKind.MOVE_TOP_APP_DOWN, ContextKind.MOVE_BOTTOM_APP_UP, ContextKind.CLOSE_TOP_APP)) choose(state, kind)
        assertEquals(listOf(TopScreenAction.SWAP, TopScreenAction.TOP_TO_BOTTOM, TopScreenAction.BOTTOM_TO_TOP, TopScreenAction.CLOSE), ran)
    }

    @Test fun an_action_whose_app_cannot_open_says_so() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        state.topScreenAction = { "Racer" }
        state.onScreenApps("Video", "Racer")
        choose(state, ContextKind.SWAP_SCREENS)
        assertEquals("Could not open Racer", state.notice.value)
    }

    @Test fun the_touch_button_opens_the_top_screen_actions_alone() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        assertFalse(state.openTopScreenMenu())
        state.onScreenApps("Video", null)
        assertTrue(state.openTopScreenMenu())
        assertEquals(listOf(ContextKind.MOVE_TOP_APP_DOWN, ContextKind.CLOSE_TOP_APP), menuKinds(state))
    }

    @Test fun the_touch_button_works_over_a_pushed_hidden_tab() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)
        state.onScreenApps("Video", null)
        state.openHiddenTab(MenuCategory.CONSOLES)
        assertTrue(assertIs<Screen.Systems>(state.screen.value).pushed)
        assertTrue(state.openTopScreenMenu())
        assertEquals(listOf(ContextKind.MOVE_TOP_APP_DOWN, ContextKind.CLOSE_TOP_APP), menuKinds(state))
    }

    @Test fun the_touch_button_waits_while_search_is_open() = runTest {
        val state = searchState()
        state.onScreenApps("Video", null)
        state.openSearch()
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).search)
        assertFalse(state.openTopScreenMenu())
        assertNull(state.screen.value.contextMenu)
    }

    @Test fun the_touch_button_waits_while_the_layout_dropdown_is_open() = runTest {
        val state = searchState(MemorySettings(ContentRef("Home")).apply { gameListLayoutOptions = true })
        state.onScreenApps("Video", null)
        state.toggleLayoutMenu()
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        assertFalse(state.openTopScreenMenu())
        assertNull(state.screen.value.contextMenu)
    }

    // Dual screen: a tool opened from Tools is the bottom screen's page; the top screen shows the backdrop; B returns to
    // the tool's row. An app tool only launches.
    @Test fun on_dual_a_tool_opens_on_the_bottom() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A") }
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(settings, launcher = launcher)
        state.load()
        state.onDualMenu(true)
        state.openTools()
        val settingsAt = state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }
        state.select(settingsAt); state.onButton(NxButton.A)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(TopContent.Backdrop, DualMenu.top(state.screen.value, state.selection.value.index))
        state.onButton(NxButton.B)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(settingsAt, state.selection.value.index)                 // B lands on the Settings row
        state.select(1); state.onButton(NxButton.A)                           // Alpha (after App Drawer), an app: launched
        assertEquals(listOf("a/A"), launcher.launched)
    }

    // Dual screen: opening a console lists its games on the bottom; the top screen has the highlighted game's details.
    @Test fun on_dual_a_console_opens_its_list_on_the_bottom_with_details_on_top() = runTest {
        val state = dualState()
        state.openConsolesTab(); advanceUntilIdle()
        val gb = state.consoleRows().indexOfFirst { it.system.tag == "GB" }
        state.select(gb)
        assertEquals(TopContent.ConsoleStats(state.consoleRows()[gb].systems), DualMenu.top(state.screen.value, state.selection.value.index))
        state.onButton(NxButton.A); advanceUntilIdle()
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(TopContent.GameDetails(games.entries[0]), DualMenu.top(games, state.selection.value.index))
        state.onButton(NxButton.DOWN)
        assertEquals(TopContent.GameDetails(games.entries[1]), DualMenu.top(games, state.selection.value.index))
    }

    // The skin's two screens: a tool opened from the menu keeps the menu pad (the skin) shown.
    @Test fun a_tool_keeps_the_skin_two_screens_through_its_pages() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { padSkin = true; onboardingDone = true }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        state.onSkinDualMenu(true)
        assertTrue(state.menuPadShown())
        state.openTools()
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }); state.onButton(NxButton.A)
        assertTrue(state.menuPadShown())                                     // Settings' root: the skin stays
        state.onButton(NxButton.B)
        state.onSkinDualMenu(false)
        state.openTools()
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }); state.onButton(NxButton.A)
        assertTrue(state.menuPadShown())                                     // one screen: the skin round the tool too
    }

    // Dual screen: Settings opened from Tools stays through a Library rescan.
    @Test fun a_rescan_from_settings_keeps_settings_on_the_bottom() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onDualMenu(true)
        state.openTools()
        val settingsAt = state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }
        state.select(settingsAt); state.onButton(NxButton.A)
        val row = openLibraryOn(state, SettingsKind.RESCAN)
        state.onButton(NxButton.A)                                                                  // rescan
        advanceUntilIdle()
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(row, state.selection.value.index)
    }

    // Dual screen: leaving a Settings page over a stale library reloads it; Settings stays after.
    @Test fun a_reload_on_leaving_a_settings_page_keeps_settings() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onDualMenu(true)
        state.openTools()
        val settingsAt = state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }
        state.select(settingsAt); state.onButton(NxButton.A)
        state.openSettings(SettingsSection.DEFAULT_EMULATORS)
        state.cycleDefaultTag("gba")                                                             // the index no longer fits
        state.openSettingsMenu(); state.openSettings(SettingsSection.EMULATORS)
        state.onButton(NxButton.B)                                                               // reloads, back on Settings
        advanceUntilIdle()
        assertIs<Screen.SettingsMenu>(state.screen.value)
    }

    // Dual screen: highlighting the Apps tile shows the backdrop on top; A opens the drawer on the bottom. An app added
    // meanwhile sorts before Apps: B still lands on Apps.
    @Test fun the_drawer_opens_on_the_bottom_only_with_a() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        state.onDualMenu(true)
        state.openTools()
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.APPS }); advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(TopContent.Backdrop, DualMenu.top(state.screen.value, state.selection.value.index))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.ToolApps>(state.screen.value)
        state.select(0); choose(state, ContextKind.ADD_TO_TOOLS); advanceUntilIdle()   // Alpha into Tools, before Apps
        state.onButton(NxButton.B)
        assertEquals(ToolKind.APPS, state.screen.value.toolRows()[state.selection.value.index].kind)
    }

    // --- The main menu on the second screen: dual mode ---

    private fun TestScope.dualState(): AppState =
        state(MemorySettings(ContentRef("Home")), src = bigSource()).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }

    // The top screen's details: entry 0's slow resume read lands after the highlight moved on; entry 1 stays.
    @Test fun details_follow_the_highlight_and_never_paint_a_stale_game() = runTest {
        val gate = CompletableDeferred<Unit>()
        val data = object : UserDataStore by NoUserData {
            override suspend fun resumeInfo(tag: String, fileName: String): ResumeInfo {
                if (fileName == "Alleyway.gb") withContext(NonCancellable) { gate.await() }   // ignores the move's cancel: only the sameGame guard stops it
                return ResumeInfo(0, "file:///$fileName.png", 1L)
            }
        }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), data = data).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.select(state.consoleRows().indexOfFirst { it.system.tag == "GB" }); state.onButton(NxButton.A); advanceUntilIdle()
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("Alleyway.gb", games.entries[0].game.fileName)
        assertEquals(games.entries[0].game, state.topDetails.value?.entry?.game)   // its page at once; the pictures still reading
        state.onButton(NxButton.DOWN); advanceUntilIdle()
        val entry1 = games.entries[1]
        assertEquals(entry1.game, state.topDetails.value?.entry?.game)
        assertEquals("file:///Tetris.gb.png", state.topDetails.value?.resume?.previewPath)
        gate.complete(Unit); advanceUntilIdle()
        assertEquals(entry1.game, state.topDetails.value?.entry?.game)
        assertEquals("file:///Tetris.gb.png", state.topDetails.value?.resume?.previewPath)
        state.onDualMenu(false)
        assertNull(state.topDetails.value)   // one screen: no top page
    }

    // --- The top screen's stats ---

    @Test fun stats_refresh_after_a_game_is_played() = runTest {
        val tetris = "/Roms/Game Boy (GB)/Tetris.gb"
        var total = GameTotal(1, "Tetris", "GB", tetris, totalMs = 3_600_000, plays = 2, lastPlayedAt = 1L)
        val data = object : GameTimeData by NoGameTime { override suspend fun byPath() = mapOf(tetris to total) }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), gameTime = data).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.selectConsole("GB"); advanceUntilIdle()
        assertEquals("Game Boy", state.topStats.value!!.title)
        assertEquals(3, state.topStats.value!!.games)
        assertEquals(3_600_000L, state.topStats.value!!.playedMs)
        total = total.copy(totalMs = 7_200_000, plays = 3)
        state.onForeground(); advanceUntilIdle()   // back from the game: play time read again
        assertEquals(7_200_000L, state.topStats.value!!.playedMs)
    }

    @Test fun collection_stats_follow_the_highlighted_collection() = runTest {
        val state = dualState()
        state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.COLLECTIONS }); advanceUntilIdle()
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { it is MainRow.Collection && it.name == "RPGs" }); advanceUntilIdle()
        val s = assertNotNull(state.topStats.value)
        assertEquals("RPGs", s.title)
        assertEquals(2, s.games)
        assertEquals(1, s.consoles)
        state.onDualMenu(false)
        assertNull(state.topStats.value)   // one screen: no top page
    }

    @Test fun console_stats_read_the_bios_from_the_platform() = runTest {
        val facts = object : TopFactsPlatform {
            override suspend fun biosMissing(tag: String) = BiosMissing.REQUIRED.takeIf { tag == "GB" }
        }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), topFacts = facts).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.selectConsole("GB"); advanceUntilIdle()
        assertEquals(BiosMissing.REQUIRED, state.topStats.value?.bios)
    }

    @Test fun shelf_games_carry_their_resume_pictures() = runTest {
        val data = object : UserDataStore by NoUserData {
            override suspend fun resumeInfo(tag: String, fileName: String) = if (fileName == "Tetris.gb") ResumeInfo(9, "file:///tetris.png") else ResumeInfo.NONE
        }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), data = data).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.selectConsole("GB"); advanceUntilIdle()
        val shelf = assertNotNull(state.topStats.value).shelf.associate { it.entry.game.fileName to it.resume }
        assertEquals(mapOf("Alleyway.gb" to null, "Tetris.gb" to "file:///tetris.png", "Wario Land.gb" to null), shelf)
    }

    private fun TestScope.dualConsoleState(runner: RecordingRunner): AppState {
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), runner = runner).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.selectConsole("GB"); advanceUntilIdle()
        return state
    }

    @Test fun a_top_tap_launches_and_quit_returns_to_the_console_row() = runTest {
        val runner = RecordingRunner()
        val state = dualConsoleState(runner)
        val row = state.selection.value.index
        val tile = assertNotNull(state.topStats.value).shelf.first().entry
        assertNotNull(state.launchFromTop(tile)); advanceUntilIdle()
        assertEquals(listOf(tile.game.path), runner.launched.map { it.gamePath })
        state.onForeground(); advanceUntilIdle()   // the game quit
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(row, state.selection.value.index)
        assertEquals("GB", assertIs<MainRow.System>(back.rows[row]).system.tag)
    }

    @Test fun a_top_tap_does_nothing_while_a_context_menu_or_prompt_is_open() = runTest {
        val runner = RecordingRunner()
        val state = dualConsoleState(runner)
        val tile = assertNotNull(state.topStats.value).shelf.first().entry
        state.openSearch(); advanceUntilIdle()
        assertTrue(state.textEntryOpen)
        assertNull(state.launchFromTop(tile)); advanceUntilIdle()
        assertTrue(runner.launched.isEmpty())
        state.back()
        state.selectConsole("GBA"); advanceUntilIdle()   // the shelf shown belongs to another console now
        assertNull(state.launchFromTop(tile)); advanceUntilIdle()
        assertTrue(runner.launched.isEmpty())
    }

    @Test fun a_top_tap_does_nothing_while_the_layout_panel_a_dialog_or_a_message_has_the_bottom() = runTest {
        val runner = RecordingRunner()
        val state = dualConsoleState(runner)
        val tile = assertNotNull(state.topStats.value).shelf.first().entry
        state.toggleLayoutMenu()
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        assertNull(state.launchFromTop(tile)); advanceUntilIdle()
        state.closeLayoutMenu()
        val dialog = state.dialogFocus.opened()
        assertNull(state.launchFromTop(tile)); advanceUntilIdle()
        state.dialogFocus.closed(dialog)
        assertTrue(runner.launched.isEmpty())
        assertNotNull(state.launchFromTop(tile)); advanceUntilIdle()
    }

    // GB's BIOS read finishes after the highlight moved to GBA, ignoring the move's cancel: GBA's page must stay.
    @Test fun stats_never_paint_a_console_the_highlight_left() = runTest {
        val gate = CompletableDeferred<Unit>()
        val facts = object : TopFactsPlatform {
            override suspend fun biosMissing(tag: String): BiosMissing? {
                if (tag == "GB") withContext(NonCancellable) { gate.await() }
                return null
            }
        }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), topFacts = facts).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.selectConsole("GB"); advanceUntilIdle()
        state.selectConsole("GBA"); advanceUntilIdle()
        assertEquals("Game Boy Advance", state.topStats.value?.title)
        gate.complete(Unit); advanceUntilIdle()
        assertEquals("Game Boy Advance", state.topStats.value?.title)
    }

    // App moving to the other display (a new App instance) must not load again: the open list and its highlight stay.
    @Test fun a_second_load_once_leaves_the_open_list_alone() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource())
        state.loadOnce(); advanceUntilIdle()
        state.openConsolesTab(); advanceUntilIdle()
        state.openSystem(state.consoleRows().first().system)
        state.onButton(NxButton.DOWN)
        val before = state.screen.value
        state.loadOnce(); advanceUntilIdle()
        assertSame(before, state.screen.value)
        assertEquals(1, state.selection.value.index)
    }

    private fun AppState.consoleRows() = assertIs<Screen.Systems>(screen.value).rows.filterIsInstance<MainRow.System>()

    @Test fun an_open_achievements_panel_closes_when_dual_mode_turns_on() = runTest {
        val f = panelFixture()
        f.state.openConsole("GB")
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        f.state.onDualMenu(true)
        assertNull(f.state.raPanel.value)
    }

    // A console and a collection open on one tap through nxTap (select, then openSelected): dual mode must not open it a
    // second time (the list's first game would launch).
    @Test fun a_one_tap_console_or_collection_opens_once_in_dual_mode() = runTest {
        for (style in listOf(MenuStyle.LIST, MenuStyle.GRID, MenuStyle.CAROUSEL, MenuStyle.BACKDROP)) {
            val settings = MemorySettings(ContentRef("Home")).apply {
                menuStyles = LIST_TABS + (MenuCategory.CONSOLES to style) + (MenuCategory.COLLECTIONS to style)
            }
            val runner = RecordingRunner()
            val state = state(settings, src = bigSource(), runner = runner).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
            state.openConsolesTab(); advanceUntilIdle()
            val rows = assertIs<Screen.Systems>(state.screen.value).rows
            state.select(1); state.openSelected(); advanceUntilIdle()
            val list = assertIs<Screen.Games>(state.screen.value, "$style")
            assertEquals((rows[1] as MainRow.System).system.tag, (list.source as ListSource.Console).system.tag, "$style")
            assertTrue(runner.launched.isEmpty(), "$style launched ${runner.launched}")
            assertTrue(state.back()); advanceUntilIdle()
            state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.COLLECTIONS }); advanceUntilIdle()
            state.select(1); state.openSelected(); advanceUntilIdle()
            assertEquals(ListSource.Collection("Zeta"), assertIs<Screen.Games>(state.screen.value, "$style").source, "$style")
            assertTrue(runner.launched.isEmpty(), "$style launched ${runner.launched}")
        }
    }

    // Dual: the bottom screen's game list opens the panel as one screen does: its trophy icon, the top screen's tap, X,
    // the game's menu (Details panel Hide); B closes it.
    @Test fun the_dual_game_list_opens_the_panel() = runTest {
        val f = panelFixture()
        f.state.onDualMenu(true)
        f.state.openConsole("GB")
        f.state.toggleRaPanel(); advanceUntilIdle()   // the trophy icon
        assertEquals(listOf("First", "Second"), assertNotNull(f.state.raPanel.value).visible.map { it.title })
        f.state.onButton(NxButton.B)
        assertNull(f.state.raPanel.value)
        assertIs<Screen.Games>(f.state.screen.value)   // the list stays
        f.state.openRaPanel(); advanceUntilIdle()   // the top screen's achievements tap
        assertNotNull(f.state.raPanel.value)
        f.state.onButton(NxButton.B)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        f.state.onButton(NxButton.B)
        assertNull(f.state.raPanel.value)
        f.state.settings.gameListAchievementsPanel = false   // Hide: the game's menu carries Achievements
        f.state.openContextMenu(0)
        assertTrue(assertNotNull(assertIs<Screen.Games>(f.state.screen.value).menu).items.any { it.kind == ContextKind.ACHIEVEMENTS })
    }

    // Dual, Details panel Hide: a game without a set has no Achievements row, as X opens nothing for it there.
    @Test fun the_dual_menu_offers_achievements_only_for_a_game_with_a_set() = runTest {
        val f = raFixture()
        f.state.settings.raUsername = "me"; f.state.settings.raToken = "t"
        f.state.onForeground(); advanceUntilIdle()
        f.state.onDualMenu(true)
        f.state.settings.gameListAchievementsPanel = false
        f.state.openConsole("GB")
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNull(f.state.raPanel.value)
        f.state.openContextMenu(0)
        assertTrue(assertNotNull(assertIs<Screen.Games>(f.state.screen.value).menu).items.none { it.kind == ContextKind.ACHIEVEMENTS })
    }
}
