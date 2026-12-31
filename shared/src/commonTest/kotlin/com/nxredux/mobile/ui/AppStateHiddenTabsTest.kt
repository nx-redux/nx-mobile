package com.nxredux.mobile.ui

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

/** Tabs hidden in Layouts: the tab row without them, the menus that still reach them, and a hidden tab opened over the menu. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateHiddenTabsTest : AppStateRig() {
    @Test fun hidden_tabs_leave_the_tab_row() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.TOOLS), assertIs<Screen.Systems>(state.screen.value).tabs.map { it.category })
    }

    @Test fun with_home_hidden_the_menu_opens_on_the_first_visible_tab_and_home_rebuilds_are_harmless() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(MenuCategory.HOME, MenuCategory.GAMES, settings = settings, data = FakeUserData(recents = listOf(Recent(tetris))))
        fun s() = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.CONSOLES, MenuCategory.TOOLS), s().tabs.map { it.category })
        assertEquals(MenuCategory.CONSOLES, s().category)
        state.onHomeLayout(LAND); advanceUntilIdle()                          // a Home frame: Home rebuilt, not shown
        settings.menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL)
        state.onForeground(); advanceUntilIdle()                              // Home rebuilt in another layout
        assertEquals(MenuCategory.CONSOLES, s().category)
        assertTrue(s().tabs.none { it.category == MenuCategory.HOME })
        state.goHome()
        assertEquals(MenuCategory.CONSOLES, s().category)                     // Home pressed: the first visible tab
    }

    @Test fun with_only_home_hidden_the_menu_opens_on_the_games_tab_and_stays_on_its_game() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(MenuCategory.HOME, settings = settings, data = FakeUserData(recents = listOf(Recent(tetris))))
        val opened = state.gamesTab()
        assertEquals(0, assertNotNull(opened.tabBar).index)                  // the first visible tab
        assertEquals(listOf(MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), opened.tabBar.categories)
        state.select(1)
        val game = state.highlighted()
        state.onHomeLayout(LAND); advanceUntilIdle()                          // a Home frame: Home rebuilt, not shown
        assertEquals(0, state.gamesTab().tabBar?.index)
        assertEquals(game, state.highlighted())
        settings.menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL)
        state.onForeground(); advanceUntilIdle()                              // Home rebuilt in another layout
        assertEquals(0, state.gamesTab().tabBar?.index)
        assertEquals(game, state.highlighted())
        state.goHome()                                                        // Home pressed: the first visible tab, this one
        assertEquals(0, state.gamesTab().tabBar?.index)
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.CONSOLES, state.category())
    }

    @Test fun a_single_tab_never_switches_and_up_stays() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.TOOLS to MenuStyle.CAROUSEL) }
        val state = hiddenTabsState(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, settings = settings)
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.TOOLS), s.tabs.map { it.category })
        assertEquals("NX Redux", mainMenuTitle(s))
        for (b in listOf(NxButton.L1, NxButton.R1)) { state.onButton(b); assertEquals(MenuCategory.TOOLS, state.category()) }
        state.select(0); state.onButton(NxButton.LEFT)                        // past the first item: round to the last
        val last = s.rows.lastIndex
        assertEquals(MenuCategory.TOOLS, state.category())
        assertEquals(last, state.selection.value.index)
        state.onButton(NxButton.UP)                                           // a row's UP: stays
        assertEquals(last, state.selection.value.index); assertEquals(MenuCategory.TOOLS, state.category())
    }

    @Test fun the_current_tab_hidden_lands_on_the_next_visible_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(settings = settings)
        state.onConsoles()
        settings.showConsolesTab = false
        state.onForeground(); advanceUntilIdle()                              // the rows rebuilt and swapped in
        assertEquals(MenuCategory.TOOLS, state.category())                    // the next after Consoles, not Home
    }

    private fun AppState.pushedMenu(): Screen.Systems = assertIs<Screen.Systems>(screen.value).also { assertTrue(it.pushed, "not pushed") }

    @Test fun a_hidden_tab_opens_over_the_tab_and_b_returns_where_it_was() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"))))
        state.select(1)
        val under = assertIs<Screen.Systems>(state.screen.value).rows[1]
        state.openHiddenTab(MenuCategory.CONSOLES)
        val pushed = state.pushedMenu()
        assertEquals(listOf(MenuCategory.CONSOLES), pushed.tabs.map { it.category })
        assertTrue(pushed.rows.all { it is MainRow.System })
        assertEquals(0, state.selection.value.index)                          // a push opens on its first item
        assertEquals("Consoles", mainMenuTitle(pushed))
        for (b in listOf(NxButton.L1, NxButton.R1, NxButton.LEFT, NxButton.RIGHT)) { state.onButton(b); assertTrue(state.pushedMenu().pushed, "$b") }
        state.openHiddenTab(MenuCategory.CONSOLES)                            // already pushed: nothing stacks
        assertEquals(1, state.pushedMenu().tabs.size)
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(back.pushed)
        assertEquals(MenuCategory.HOME, back.category)
        assertEquals(under, back.rows[state.selection.value.index])           // focus where it was
    }

    @Test fun a_visible_tab_is_never_pushed() = runTest {
        val state = hiddenTabsState()
        state.openHiddenTab(MenuCategory.CONSOLES)
        assertFalse(assertIs<Screen.Systems>(state.screen.value).pushed)
    }

    @Test fun a_hidden_home_is_never_pushed() = runTest {
        val state = hiddenTabsState(MenuCategory.HOME, MenuCategory.GAMES, data = FakeUserData(recents = listOf(Recent(tetris))))
        state.openHiddenTab(MenuCategory.HOME)
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.CONSOLES, s.category)
    }

    @Test fun a_console_opened_from_a_pushed_tab_returns_to_it() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)
        state.openHiddenTab(MenuCategory.CONSOLES)
        val gb = state.pushedMenu().rows.indexOfFirst { (it as MainRow.System).system.tag == "GB" }
        state.select(gb); state.onButton(NxButton.A)
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.B)
        assertEquals(gb, state.selection.value.index)
        assertEquals(MenuCategory.CONSOLES, state.pushedMenu().category)
    }

    @Test fun a_game_launched_from_a_pushed_tab_returns_to_the_main_menus_tab() = runTest {
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")).apply { showConsolesTab = false }, runner = runner).also { it.load() }
        state.openHiddenTab(MenuCategory.CONSOLES)
        val gb = state.pushedMenu().rows.indexOfFirst { (it as MainRow.System).system.tag == "GB" }
        state.select(gb); state.onButton(NxButton.A)
        state.play(assertIs<Screen.Games>(state.screen.value).games[0])
        assertEquals(1, runner.launched.size)
        state.onButton(NxButton.B)                                            // back from the game's list
        val menu = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(menu.pushed)                                              // the pushed tab is not restored
        assertEquals(MenuCategory.HOME, menu.category)
    }

    @Test fun a_pushed_grid_stops_left_and_right_at_its_ends() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.CONSOLES to MenuStyle.GRID) }
        val state = hiddenTabsState(MenuCategory.CONSOLES, settings = settings)
        state.openHiddenTab(MenuCategory.CONSOLES)
        state.onGridLayout(3)
        val last = state.pushedMenu().rows.lastIndex
        state.select(0); state.onButton(NxButton.LEFT)
        assertEquals(0, state.selection.value.index)
        state.select(last); state.onButton(NxButton.RIGHT)
        assertEquals(last, state.selection.value.index)
        assertTrue(state.pushedMenu().pushed)
    }

    @Test fun a_pushed_tab_that_empties_drops_back_to_the_tab_underneath() = runTest {
        val src = sourceWithCollections()
        val state = hiddenTabsState(MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, src = src)
        state.openHiddenTab(MenuCategory.COLLECTIONS)
        state.openHiddenTab(MenuCategory.CONSOLES)                            // over a pushed tab: ignored
        assertEquals(MenuCategory.COLLECTIONS, state.pushedMenu().category)
        src.delete("Home/Collections/RPGs.txt"); src.delete("Home/Collections/Racing.txt")
        state.rescan(); advanceUntilIdle()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
    }

    /** Consoles hidden and pushed over Home, with Tetris (resumable) in the switcher; [gone]: Tetris deleted, so its launch fails. */
    private fun TestScope.switcherOverPushedConsoles(runner: RecordingRunner, gone: Boolean): AppState {
        val src = sourceWithCollections()
        val settings = MemorySettings(ContentRef("Home")).apply { showConsolesTab = false }
        val data = FakeUserData(recents = listOf(Recent(tetris)), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val state = state(settings, src = src, runner = runner, data = data).also { it.load(); advanceUntilIdle() }
        state.openHiddenTab(MenuCategory.CONSOLES)
        state.pushedMenu()
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        assertIs<Screen.Switcher>(state.screen.value)
        if (gone) src.delete("Home/Roms/Game Boy (GB)/Tetris.gb")
        state.onButton(NxButton.A); advanceUntilIdle()
        return state
    }

    @Test fun a_game_launched_from_the_switcher_over_a_pushed_tab_returns_to_the_tab_underneath() = runTest {
        val runner = RecordingRunner()
        val state = switcherOverPushedConsoles(runner, gone = false)
        assertEquals(1, runner.launched.size)
        state.onForeground(); advanceUntilIdle()
        assertIs<Screen.Switcher>(state.screen.value)   // back from the game: the switcher, over the tab underneath
        state.onButton(NxButton.B); advanceUntilIdle()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
    }

    @Test fun a_failed_switcher_launch_over_a_pushed_tab_returns_to_the_tab_underneath() = runTest {
        val runner = RecordingRunner()
        val state = switcherOverPushedConsoles(runner, gone = true)
        assertTrue(runner.launched.isEmpty())
        // A launch that never reaches the runner ends nothing: the push stays, B lands on the tab underneath.
        assertEquals(MenuCategory.CONSOLES, state.pushedMenu().category)
        state.dismissError()
        state.onButton(NxButton.B)
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
    }

    /** Collections hidden and pushed, its "Mixed" collection (Tetris) opened as a list. (A coreless game is not listed in a collection, so that guard has no pushed-list path.) */
    private fun pushedCollectionsSource() = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms", "Collections"),
                "Home/Roms" to listOf("Commodore 64 (C64)", "Game Boy (GB)"),
                "Home/Roms/Commodore 64 (C64)" to listOf("Boulder Dash 2.chd"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
                "Home/Collections" to listOf("Mixed.txt"),
            ),
            texts = mapOf("Home/Collections/Mixed.txt" to "/Roms/Commodore 64 (C64)/Boulder Dash 2.chd\n$tetris\n"),
        )

    private fun TestScope.listFromPushedCollections(runner: RecordingRunner, src: FakeRomsSource = pushedCollectionsSource()): AppState {
        val state = hiddenTabsState(MenuCategory.COLLECTIONS, src = src, runner = runner)
        state.openHiddenTab(MenuCategory.COLLECTIONS)
        state.pushedMenu()
        state.select(0); state.onButton(NxButton.A)
        assertIs<Screen.Games>(state.screen.value)
        return state
    }

    @Test fun a_vanished_game_in_a_list_from_a_pushed_tab_keeps_the_push() = runTest {
        val runner = RecordingRunner()
        val src = pushedCollectionsSource()
        val state = listFromPushedCollections(runner, src)
        val gb = assertIs<Screen.Games>(state.screen.value).entries.indexOfFirst { it.system.core != null }
        src.delete("Home/Roms/Game Boy (GB)/Tetris.gb")                       // gone from the tree, still listed
        state.select(gb); state.onButton(NxButton.A); advanceUntilIdle()
        assertTrue(runner.launched.isEmpty())
        assertNotNull(state.error.value)                                      // "Could not find ..."
        state.dismissError()
        state.onButton(NxButton.B)
        assertEquals(MenuCategory.COLLECTIONS, state.pushedMenu().category)
    }

    @Test fun a_game_that_launches_from_a_list_over_a_pushed_tab_ends_the_push() = runTest {
        val runner = RecordingRunner()
        val state = listFromPushedCollections(runner)
        val gb = assertIs<Screen.Games>(state.screen.value).entries.indexOfFirst { it.system.core != null }
        state.select(gb); state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        state.onButton(NxButton.B)
        assertFalse(assertIs<Screen.Systems>(state.screen.value).pushed)
    }

    @Test fun pick_a_game_opens_a_hidden_consoles_tab_pushed() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, src = nothingToSuggest(), settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.LIST) })   // no game to suggest: Home's first item is Pick a game
        assertEquals(MainRow.PickAGame, assertIs<Screen.Systems>(state.screen.value).rows[0])
        state.select(0); state.onButton(NxButton.A)
        assertEquals(MenuCategory.CONSOLES, state.pushedMenu().category)
        state.onButton(NxButton.B)                                            // back over Home, on Pick a game
        assertEquals(MenuCategory.HOME, state.category())
        assertEquals(MainRow.PickAGame, assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index])
    }

    @Test fun all_pinned_tools_stay_directly_reachable_even_with_tools_tab_hidden() = runTest {
        val state = b2Home(games = 6, tools = 7, hidden = setOf(MenuCategory.TOOLS)); state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()   // a body wide enough for all seven on the bottom row
        assertTrue(assertIs<Screen.Systems>(state.screen.value).tabs.none { it.category == MenuCategory.TOOLS })
        val settings = state.screen.value.homeRows.indexOfFirst { (it as? MainRow.PinnedTool)?.row?.kind == ToolKind.SETTINGS }
        assertTrue(settings > 0)
        state.select(settings); state.onButton(NxButton.A)
        assertIs<Screen.SettingsMenu>(state.screen.value)
    }

    @Test fun menu_offers_hidden_tabs_after_the_items_own() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        state.select(0); state.onButton(NxButton.MENU)                        // Continue: game items, then the hidden tab
        assertEquals(ContextKind.PIN, menuKinds(state).first())
        assertEquals(ContextKind.OPEN_CONSOLES, menuKinds(state).last())
        state.onButton(NxButton.B)
        choose(state, ContextKind.OPEN_CONSOLES)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).also { assertTrue(it.pushed) }.category)
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
    }

    @Test fun a_row_without_a_menu_gets_one_holding_just_the_hidden_tabs() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, src = nothingToSuggest(), settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.LIST) })   // Home: Pick a game
        state.select(0); state.onButton(NxButton.MENU)
        val menu = assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals(listOf(ContextKind.OPEN_CONSOLES), menu.items.map { it.kind })
        assertEquals("NX Redux", menu.caption)
    }

    @Test fun a_long_press_on_pick_a_game_with_tools_hidden_offers_tools() = runTest {
        val state = hiddenTabsState(MenuCategory.TOOLS, src = nothingToSuggest(), settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.LIST) })   // no game to suggest: Home's first item is Pick a game
        val pick = assertIs<Screen.Systems>(state.screen.value).rows.indexOf(MainRow.PickAGame)
        assertTrue(pick >= 0)
        state.openContextMenu(pick)                                           // a touch-only long press: no title, no hints needed
        val menu = assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals(listOf(ContextKind.OPEN_TOOLS), menu.items.map { it.kind })
        assertEquals("NX Redux", menu.caption)
    }

    @Test fun nothing_hidden_keeps_the_menus() = runTest {
        val state = hiddenTabsState()
        state.onConsoles(); state.onButton(NxButton.MENU)                     // a console row has no menu
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        state.openTabMenu()                                                   // the long press: nothing to offer
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
    }

    @Test fun hiding_tools_never_locks_out_settings() = runTest {
        val state = hiddenTabsState(MenuCategory.TOOLS)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES), assertIs<Screen.Systems>(state.screen.value).tabs.map { it.category })
        state.openTabMenu()                                                   // a long press on the tab row
        assertEquals(listOf(ContextKind.OPEN_TOOLS), menuKinds(state))
        state.onButton(NxButton.A)
        val tools = assertIs<Screen.Systems>(state.screen.value).also { assertTrue(it.pushed) }
        val settingsRow = tools.rows.indexOfFirst { (it as? MainRow.Tool)?.row?.kind == ToolKind.SETTINGS }
        state.select(settingsRow); state.onButton(NxButton.A)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        state.onButton(NxButton.B)                                            // back to the pushed Tools, on Settings
        assertTrue(assertIs<Screen.Systems>(state.screen.value).pushed)
        assertEquals(settingsRow, state.selection.value.index)
        state.onButton(NxButton.B)
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).also { assertFalse(it.pushed) }.category)
    }

    @Test fun showing_tools_again_from_its_pushed_settings_lands_on_the_tab_underneath() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(MenuCategory.TOOLS, settings = settings)
        state.openHiddenTab(MenuCategory.TOOLS)
        val settingsRow = assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { (it as? MainRow.Tool)?.row?.kind == ToolKind.SETTINGS }
        state.select(settingsRow); state.onButton(NxButton.A)
        state.openSettings(SettingsSection.MAIN_MENU)
        state.selectLayoutsRow(SettingsKind.TAB_SHOWN, MenuCategory.TOOLS); state.onButton(NxButton.A)
        assertTrue(settings.showToolsTab)
        state.onButton(NxButton.B); state.onButton(NxButton.B); state.onButton(NxButton.B)   // Layouts, the Settings menu, then the tab
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
        assertTrue(s.tabs.any { it.category == MenuCategory.TOOLS })
    }

    @Test fun a_pushed_tabs_items_keep_their_menu_without_the_hidden_tabs() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, src = sourceWithCollections())
        state.openHiddenTab(MenuCategory.COLLECTIONS)
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.RENAME_COLLECTION, ContextKind.DELETE_COLLECTION), menuKinds(state))
        state.onButton(NxButton.B)
        state.openTabMenu()                                                   // no long-press menu over a pushed tab
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
    }

    @Test fun a_screen_lists_the_hidden_tabs_with_content_and_follows_a_rescan() = runTest {
        val src = sourceWithCollections()
        val state = hiddenTabsState(MenuCategory.COLLECTIONS, src = src)
        assertEquals(listOf(MenuCategory.COLLECTIONS), assertIs<Screen.Systems>(state.screen.value).hidden)
        state.openHiddenTab(MenuCategory.COLLECTIONS)
        assertEquals(emptyList(), state.pushedMenu().hidden)                  // none over a pushed tab
        state.onButton(NxButton.B)
        src.delete("Home/Collections/RPGs.txt"); src.delete("Home/Collections/Racing.txt")
        state.rescan(); advanceUntilIdle()
        assertEquals(emptyList(), assertIs<Screen.Systems>(state.screen.value).hidden)   // emptied: nothing left to open
    }

    @Test fun every_tab_hidden_leaves_home_and_offers_the_rest() = runTest {
        val state = hiddenTabsState(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS)
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME), s.tabs.map { it.category })
        assertEquals("NX Redux", mainMenuTitle(s))
        state.openTabMenu()
        assertEquals(listOf(ContextKind.OPEN_GAMES, ContextKind.OPEN_CONSOLES, ContextKind.OPEN_TOOLS), menuKinds(state))
    }

    @Test fun home_pressed_on_a_pushed_tab_lands_on_the_first_tab() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)
        state.openHiddenTab(MenuCategory.CONSOLES)
        state.goHome()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
    }

    /** The screen is the Games tab pushed over the menu: its one tab, titled Games, no hidden tabs offered. */
    private fun AppState.pushedGames(): Screen.Games = assertIs<Screen.Games>(screen.value).also {
        assertEquals(ListSource.AllGames, it.source)
        val bar = assertNotNull(it.tabBar)
        assertTrue(bar.pushed, "not pushed")
        assertEquals(listOf(MenuCategory.GAMES), bar.categories)
        assertEquals(emptyList(), bar.hidden)
    }

    @Test fun hiding_the_games_tab_takes_it_out_of_the_row_and_into_menu() = runTest {
        val state = hiddenTabsState(MenuCategory.GAMES, data = FakeUserData(recents = listOf(Recent(tetris))))
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.TOOLS), s.tabs.map { it.category })
        assertEquals(listOf(MenuCategory.GAMES), s.hidden)
        state.select(0); state.onButton(NxButton.MENU)                        // Continue: game items, then Games
        assertEquals(ContextKind.PIN, menuKinds(state).first())
        assertEquals(ContextKind.OPEN_GAMES, menuKinds(state).last())
        assertEquals("Games", state.screen.value.contextMenu?.items?.last()?.label)
        state.onButton(NxButton.B)
        state.openTabMenu()                                                   // the long press on the tab row
        assertEquals(listOf(ContextKind.OPEN_GAMES), menuKinds(state))
    }

    @Test fun a_hidden_games_tab_opens_over_the_menu_and_b_returns() = runTest {
        val state = hiddenTabsState(MenuCategory.GAMES, data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"))))
        state.select(1)
        val under = assertIs<Screen.Systems>(state.screen.value).rows[1]
        choose(state, ContextKind.OPEN_GAMES)
        val pushed = state.pushedGames()
        assertNull(pushed.menu)
        assertEquals(0, state.selection.value.index)                          // a push opens on its first item
        assertEquals("Games", tabBarTitle(assertNotNull(pushed.tabBar)))      // the bottom row is the menu's title row
        assertTrue(pushed.entries.size > 2)
        state.select(1)
        for (b in listOf(NxButton.L1, NxButton.R1, NxButton.LEFT, NxButton.RIGHT)) { state.onButton(b); state.pushedGames() }
        state.swipeTab(1); state.pushedGames()                                // no tab to swipe to
        assertEquals(1, state.selection.value.index)
        val letter = { state.pushedGames().entries[state.selection.value.index].game.shownName.first().uppercaseChar() }
        val before = letter()
        state.onButton(NxButton.R2)                                           // L2 / R2 still jump by letter
        assertTrue(letter() > before, "R2 did not jump: still on $before")
        state.openHiddenTab(MenuCategory.CONSOLES)                            // over a pushed tab: nothing stacks (Consoles shows anyway)
        state.pushedGames()
        state.onButton(NxButton.MENU)                                         // the game's own menu, no hidden tabs
        assertTrue(menuKinds(state).isNotEmpty())
        assertTrue(menuKinds(state).none { it == ContextKind.OPEN_GAMES || it == ContextKind.OPEN_CONSOLES })
        state.onButton(NxButton.B)
        state.openTabMenu()                                                   // no long-press menu over a pushed tab
        assertNull(state.pushedGames().menu)
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(back.pushed)
        assertEquals(MenuCategory.HOME, back.category)
        assertEquals(under, back.rows[state.selection.value.index])           // the tab and row it was opened from
        assertEquals(listOf(MenuCategory.GAMES), back.hidden)
    }

    @Test fun a_game_launched_from_a_pushed_games_tab_ends_the_push() = runTest {
        val runner = RecordingRunner()
        val state = hiddenTabsState(MenuCategory.GAMES, runner = runner)
        state.openHiddenTab(MenuCategory.GAMES)
        state.select(state.pushedGames().entries.indexOfFirst { it.system.tag == "GB" })
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        val s = assertIs<Screen.Systems>(state.screen.value)                 // the tab underneath, in place
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
    }

    @Test fun a_hidden_games_tab_opened_over_consoles_returns_to_its_row() = runTest {
        val state = hiddenTabsState(MenuCategory.GAMES)
        state.onConsoles(); state.select(2)
        state.openTabMenu()
        assertEquals(listOf(ContextKind.OPEN_GAMES), menuKinds(state))
        state.onButton(NxButton.A)
        state.pushedGames()
        state.onButton(NxButton.B)
        assertEquals(MenuCategory.CONSOLES, state.category())
        assertEquals(2, state.selection.value.index)
    }

    @Test fun a_hidden_tab_opened_over_the_games_tab_returns_to_its_game() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)
        state.selectTab(1); state.select(2)
        val game = state.highlighted()
        assertEquals(listOf(MenuCategory.CONSOLES), state.gamesTab().tabBar?.hidden)
        state.onButton(NxButton.MENU)                                         // the game's items, then the hidden tab
        assertEquals(ContextKind.OPEN_CONSOLES, menuKinds(state).last())
        state.onButton(NxButton.B)
        state.openTabMenu()                                                   // the long press on the tab row: the hidden tab alone
        assertEquals(listOf(ContextKind.OPEN_CONSOLES), menuKinds(state))
        state.onButton(NxButton.A)
        assertEquals(MenuCategory.CONSOLES, state.pushedMenu().category)
        state.onButton(NxButton.B)
        assertEquals(1, state.gamesTab().tabBar?.index)
        assertEquals(game, state.highlighted())                               // the same game
    }

    @Test fun hiding_the_games_tab_while_it_shows_moves_to_the_next_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(settings = settings)
        state.selectTab(1); state.gamesTab()
        settings.showGamesTab = false
        state.onForeground(); advanceUntilIdle()                              // the rows rebuilt and swapped in
        assertEquals(MenuCategory.CONSOLES, state.category())                 // the next after Games, not Home
    }

    @Test fun hiding_the_remembered_games_tab_in_layouts_lands_on_the_next_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(MenuCategory.TOOLS, settings = settings)
        state.selectTab(1); state.gamesTab()
        state.openTabMenu(); state.onButton(NxButton.A)                       // Tools pushed over the Games tab
        val settingsRow = state.pushedMenu().rows.indexOfFirst { (it as? MainRow.Tool)?.row?.kind == ToolKind.SETTINGS }
        state.select(settingsRow); state.onButton(NxButton.A)
        state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB)
        state.selectLayoutsRow(SettingsKind.TAB_SHOWN, MenuCategory.GAMES); state.onButton(NxButton.A)
        assertFalse(settings.showGamesTab)
        repeat(4) { if (state.screen.value !is Screen.Systems) state.onButton(NxButton.B) }
        assertEquals(MenuCategory.TOOLS, state.pushedMenu().category)         // back to the pushed Tools
        state.onButton(NxButton.B)                                            // the remembered tab, Games, is gone
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.CONSOLES, s.category)
        assertEquals(listOf(MenuCategory.GAMES, MenuCategory.TOOLS), s.hidden)
    }
}
