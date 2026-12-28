package com.nxredux.mobile.ui

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.FakeAllFilesAccess
import com.nxredux.mobile.storage.FakeLocalFiles
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertNotSame
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

/** The Games tab: every game as one list in the tab row, its keys, and what it keeps across library changes. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateGamesTabTest : AppStateRig() {
    // --- The Games tab: every game as a game list, in the tab row between Home and Consoles ---

    /** One console (GB) of four games, Alpha to Delta. */
    private fun fourGames() = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Alpha.gb", "Bravo.gb", "Charlie.gb", "Delta.gb"),
        ),
    )

    @Test fun r1_from_home_lands_on_the_games_tab_as_a_game_list() = runTest {
        val state = pinnedLibrary()
        state.onButton(NxButton.R1)
        val g = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.AllGames, g.source)
        assertEquals(listOf("Mario", "Tetris"), g.entries.map { it.game.shownName })
        val bar = assertNotNull(g.tabBar)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), bar.categories)
        assertEquals(1, bar.index)
        assertEquals(ListSelection(0, 2), state.selection.value)
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.CONSOLES, state.category())
        state.onButton(NxButton.L1)
        state.gamesTab()
        state.onButton(NxButton.L1)
        assertEquals(MenuCategory.HOME, state.category())
    }

    @Test fun a_tab_tap_opens_the_games_tab() = runTest {
        val state = pinnedLibrary()
        state.selectTab(1)
        assertEquals(1, state.gamesTab().tabBar?.index)
        state.selectTab(2)
        assertEquals(MenuCategory.CONSOLES, state.category())
        state.selectTab(0)
        assertEquals(MenuCategory.HOME, state.category())
    }

    @Test fun the_games_tab_remembers_its_game_not_its_row() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = fourGames())
        state.load(); advanceUntilIdle()
        state.selectTab(1); state.select(2)
        assertEquals("Charlie", state.highlighted())
        state.onButton(NxButton.R1)                                          // Consoles
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.single())
        assertEquals("Alpha", assertIs<Screen.Games>(state.screen.value).entries[state.selection.value.index].game.shownName)
        choose(state, ContextKind.HIDE); advanceUntilIdle()                  // Alpha hidden: every game after it moves up a row
        state.onButton(NxButton.B)                                           // Consoles again
        state.onButton(NxButton.L1)
        assertEquals(listOf("Bravo", "Charlie", "Delta"), state.gamesTab().entries.map { it.game.shownName })
        assertEquals("Charlie", state.highlighted())                         // the game, not row 2 (Delta now)
    }

    @Test fun the_games_tab_survives_a_library_change_while_showing() = runTest {
        val src = fourGames()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load(); advanceUntilIdle()
        state.selectTab(1); state.select(1)
        assertEquals("Bravo", state.highlighted())
        src.writeBytes(ContentRef("Home/Roms/Game Boy (GB)"), "Aardvark.gb", byteArrayOf(1))   // sorts first
        state.rescan(); advanceUntilIdle()
        assertEquals(listOf("Aardvark", "Alpha", "Bravo", "Charlie", "Delta"), state.gamesTab().entries.map { it.game.shownName })
        assertEquals("Bravo", state.highlighted())                           // still Bravo, a row further down
        assertEquals(1, state.gamesTab().tabBar?.index)
        choose(state, ContextKind.HIDE); advanceUntilIdle()                  // Bravo hidden from the tab: the nearest row
        assertEquals(listOf("Aardvark", "Alpha", "Charlie", "Delta"), state.gamesTab().entries.map { it.game.shownName })
        assertEquals("Charlie", state.highlighted())
    }

    @Test fun the_last_game_gone_drops_the_tab() = runTest {
        val state = pinnedLibrary()                                          // Mario and Tetris
        state.selectTab(1)
        choose(state, ContextKind.HIDE); advanceUntilIdle()                  // Mario: the tab stays, on Tetris
        assertEquals(listOf("Tetris"), state.gamesTab().entries.map { it.game.shownName })
        assertEquals("Tetris", state.highlighted())
        choose(state, ContextKind.HIDE); advanceUntilIdle()                  // the last game: no Games (nor Consoles) tab
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertTrue(s.tabs.none { it.category == MenuCategory.GAMES }, s.tabs.map { it.category }.toString())
        assertEquals(MenuCategory.TOOLS, s.category)                         // the next tab there is

        // Remembered, not showing: the library emptied by a scan lands on the next tab too.
        val src = twoConsoles()
        val other = state(MemorySettings(ContentRef("Home")), src = src)
        other.load(); advanceUntilIdle()
        other.selectTab(1); other.gamesTab()
        src.delete("Home/Roms/Game Boy (GB)/Tetris.gb"); src.delete("Home/Roms/Game Boy Advance (GBA)/Mario.gba")
        other.rescan(); advanceUntilIdle()
        val t = assertIs<Screen.Systems>(other.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.TOOLS), t.tabs.map { it.category })
        assertEquals(MenuCategory.TOOLS, t.category)
    }

    @Test fun a_launch_from_the_games_tab_returns_to_it() = runTest {
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), src = fourGames(), runner = runner, data = FakeUserData())
        state.load(); advanceUntilIdle()
        state.selectTab(1); state.select(2)
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals("Charlie.gb", runner.launched.single().fileName)
        state.onForeground(); advanceUntilIdle()                             // back from the game: the menu's rows rebuilt
        assertEquals(1, state.gamesTab().tabBar?.index)
        assertEquals("Charlie", state.highlighted())
    }

    @Test fun all_games_is_built_once_per_library_state() = runTest {
        val src = fourGames()
        val settings = androidSettings("a/A")
        val state = state(settings, src = src, launcher = FakeLauncher(listOf(gAlpha, gGamma)))
        state.load(); advanceUntilIdle()
        val first = state.allGames()
        assertEquals(listOf("Alpha", "Alpha", "Bravo", "Charlie", "Delta"), first.map { it.game.shownName })   // the Android Alpha too
        assertSame(first, state.allGames())
        state.selectTab(1); state.onButton(NxButton.L1); state.selectTab(1)   // tab switches build nothing
        assertSame(first, state.gamesTab().entries)
        assertSame(first, state.allGames())
        src.writeBytes(ContentRef("Home/Roms/Game Boy (GB)"), "Echo.gb", byteArrayOf(1))
        state.rescan(); advanceUntilIdle()                                   // a new library: rebuilt
        val rescanned = state.allGames()
        assertNotSame(first, rescanned)
        assertTrue(rescanned.any { it.game.shownName == "Echo" })
        assertSame(rescanned, state.allGames())
        settings.androidConsoleApps = listOf("a/A", "g/G")
        state.onForeground(); advanceUntilIdle()                             // a new Android console: rebuilt
        val more = state.allGames()
        assertNotSame(rescanned, more)
        assertEquals(listOf("Alpha", "Gamma"), more.filter { it.system.android }.map { it.game.shownName })
    }

    // --- The Games tab's keys ---

    @Test fun in_the_games_tab_l2_r2_jump_by_letter_and_l1_r1_switch_tabs() = runTest {
        val state = letteredTab()
        assertEquals("Alpha", state.highlighted())
        state.onButton(NxButton.R2)
        assertEquals("Bravo", state.highlighted())                           // the first B game
        state.onButton(NxButton.R2)
        assertEquals("Charlie", state.highlighted())
        state.onButton(NxButton.L2)
        assertEquals("Bravo", state.highlighted())
        state.onButton(NxButton.L2)
        assertEquals("Alpha", state.highlighted())
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.CONSOLES, state.category())                // R1 leaves to Consoles
        state.onButton(NxButton.L1)
        state.gamesTab()
        state.onButton(NxButton.L1)
        assertEquals(MenuCategory.HOME, state.category())
    }

    // L2 / R2 do nothing on Home; a console's list jumps on them as on L1 / R1.
    @Test fun l2_r2_do_nothing_on_home() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = letteredGames())
        state.load(); advanceUntilIdle()
        val home = state.screen.value
        val homeAt = state.selection.value
        state.onButton(NxButton.R2); state.onButton(NxButton.L2)
        assertSame(home, state.screen.value)
        assertEquals(homeAt, state.selection.value)
        state.selectTab(2)                                                   // Consoles
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.single())
        val list = assertIs<Screen.Games>(state.screen.value)
        state.select(1)
        state.onButton(NxButton.R2)                                          // the next letter, as R1
        val afterR2 = state.selection.value.index
        state.select(1)
        state.onButton(NxButton.R1)
        assertEquals(state.selection.value.index, afterR2)
        assertSame(list, state.screen.value)
    }

    @Test fun left_right_in_the_games_tab_switch_tabs_in_a_list_and_move_in_a_grid() = runTest {
        val state = letteredTab()                                            // List
        state.onButton(NxButton.RIGHT)
        assertEquals(MenuCategory.CONSOLES, state.category())
        state.onButton(NxButton.LEFT)
        state.gamesTab()
        state.onButton(NxButton.LEFT)
        assertEquals(MenuCategory.HOME, state.category())

        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.GRID }
        val grid = letteredTab(settings)
        grid.onGridLayout(3)
        grid.onButton(NxButton.RIGHT)
        assertEquals("Apex", grid.highlighted())                             // one tile
        grid.onButton(NxButton.RIGHT)
        assertEquals("Bravo", grid.highlighted())
        grid.onButton(NxButton.RIGHT)                                        // the row's end: stays
        grid.gamesTab()
        assertEquals("Bravo", grid.highlighted())
        grid.onButton(NxButton.LEFT); grid.onButton(NxButton.LEFT)
        assertEquals("Alpha", grid.highlighted())
        grid.onButton(NxButton.LEFT)                                         // the row's start: stays
        grid.gamesTab()
        assertEquals("Alpha", grid.highlighted())

        // A console's List game list still pages with LEFT / RIGHT.
        val list = state(MemorySettings(ContentRef("Home")), src = letteredGames())
        list.load(); advanceUntilIdle()
        list.selectTab(2)
        list.openSystem(assertIs<Screen.Systems>(list.screen.value).systems.single())
        list.onPageRows(2)
        list.onButton(NxButton.RIGHT)
        assertEquals(2, list.selection.value.index)
        assertIs<Screen.Games>(list.screen.value)
    }

    // A Carousel goes round on a fresh press and stops at its end on a held one, in the tab and in a console's list.
    @Test fun left_right_go_round_a_carousel_and_never_leave_the_games_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL }
        val state = letteredTab(settings)
        val last = state.gamesTab().entries.lastIndex
        fun goesRound() {
            state.select(0)
            state.onButton(NxButton.LEFT, repeat = true); assertEquals(0, state.selection.value.index)
            state.onButton(NxButton.LEFT); assertEquals(last, state.selection.value.index)
            state.onButton(NxButton.RIGHT, repeat = true); assertEquals(last, state.selection.value.index)
            state.onButton(NxButton.RIGHT); assertEquals(0, state.selection.value.index)
        }
        goesRound()
        state.gamesTab()
        state.selectTab(2)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.single())
        assertEquals(last, assertIs<Screen.Games>(state.screen.value).entries.lastIndex)
        goesRound()
    }

    @Test fun a_held_direction_or_shoulder_never_switches_tab_from_the_games_tab() = runTest {
        val state = letteredTab()
        for (b in listOf(NxButton.RIGHT, NxButton.LEFT, NxButton.R1, NxButton.L1)) {
            state.onButton(b, repeat = true)
            state.gamesTab()
        }
        state.onButton(NxButton.R2, repeat = true); state.onButton(NxButton.R2, repeat = true); state.onButton(NxButton.R2, repeat = true)
        assertEquals("Charlie", state.highlighted())                         // a held R2 stops on the last letter, in the tab
        state.onButton(NxButton.L2, repeat = true); state.onButton(NxButton.L2, repeat = true); state.onButton(NxButton.L2, repeat = true)
        assertEquals("Alpha", state.highlighted())

        val grid = letteredTab(MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.GRID })
        grid.onGridLayout(3)
        repeat(4) { grid.onButton(NxButton.RIGHT, repeat = true) }
        assertEquals("Bravo", grid.highlighted())                            // held: stops at the row's end
        grid.onButton(NxButton.LEFT, repeat = true); grid.onButton(NxButton.LEFT, repeat = true); grid.onButton(NxButton.LEFT, repeat = true)
        assertEquals("Alpha", grid.highlighted())

        val carousel = letteredTab(MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; gameListOrientation = MenuOrientation.VERTICAL })
        carousel.onButton(NxButton.RIGHT, repeat = true)
        carousel.gamesTab()
        carousel.onButton(NxButton.RIGHT)                                    // a vertical stack: a fresh press switches tab
        assertEquals(MenuCategory.CONSOLES, carousel.category())
    }

    @Test fun start_in_the_games_tab_is_the_global_search() = runTest {
        val state = letteredTab()
        state.select(2)                                                      // Bravo
        state.onButton(NxButton.START)
        assertEquals("", state.gamesTab().search)                            // the menu's search prompt, over the tab
        assertTrue(state.textEntryOpen)
        state.searchDraft("bu")
        state.onButton(NxButton.A)
        val results = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Search("bu"), results.source)                // the global search's results, not a Filtered list
        assertEquals(listOf("Bust"), results.entries.map { it.game.shownName })
        assertTrue(state.back())
        assertEquals("Bravo", state.highlighted())                           // back on the tab, on its game
        state.onButton(NxButton.START)
        assertEquals("bu", state.gamesTab().search)                          // the last search, as on any tab
        state.onButton(NxButton.START)                                       // START closes it again
        assertNull(state.gamesTab().search)
        state.onButton(NxButton.START)
        assertTrue(state.back())
        assertNull(state.gamesTab().search)
    }

    @Test fun the_global_search_draft_on_the_games_tab_survives_a_menu_rebuild() = runTest {
        val state = letteredTab()
        state.onButton(NxButton.START)
        state.searchDraft("ch")
        state.onForeground(); advanceUntilIdle()
        assertEquals("ch", state.gamesTab().search)
    }

    @Test fun the_games_tab_has_no_list_search() = runTest {
        val state = letteredTab(MemorySettings(ContentRef("Home")).apply { gameListLayoutOptions = true })
        state.openListSearch()
        assertNull(state.gamesTab().search)
        state.onButton(NxButton.START)                                       // the global prompt, never a Filtered list
        state.searchDraft("al"); state.onButton(NxButton.A)
        assertEquals(ListSource.Search("al"), assertIs<Screen.Games>(state.screen.value).source)
    }

    // The Layout icon opens the game lists' Layout dropdown on the tab too, as on a console's list.
    @Test fun the_layout_dropdown_works_on_the_games_tab_and_holds_the_tabs_keys() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            gameListLayoutOptions = true; gameListStyle = MenuStyle.LIST; gameListOrientation = MenuOrientation.HORIZONTAL
        }
        val state = letteredTab(settings)
        state.onButton(NxButton.R2)                                          // Bravo
        val at = state.selection.value.index
        state.toggleLayoutMenu()
        val list = LayoutPanelItem(LayoutSection.LAYOUT, 2)
        assertEquals(list, state.gamesTab().layoutMenu)
        // Open, the tab's keys are the dropdown's: no tab switch, jump, search, menu or panel.
        for (b in listOf(NxButton.R1, NxButton.L1, NxButton.R2, NxButton.L2, NxButton.START, NxButton.X, NxButton.Y, NxButton.MENU)) {
            state.onButton(b)
            val tab = state.gamesTab()
            assertEquals(list, tab.layoutMenu, "$b closed the dropdown")
            assertNull(tab.search, "$b searched"); assertNull(tab.menu, "$b opened a menu")
            assertEquals(at, state.selection.value.index, "$b moved the highlight")
        }
        assertNull(state.raPanel.value)
        state.swipeTab(1); state.selectTab(2)                                // nor a swipe or a tap on the tab row
        assertEquals(list, state.gamesTab().layoutMenu)
        state.pickLayoutItem(LayoutPanelItem(LayoutSection.LAYOUT, 1))       // applying keeps highlight on the same game
        assertEquals(MenuStyle.GRID, settings.gameListStyle)
        assertEquals("Bravo", state.highlighted())
        assertTrue(state.back())
        assertNull(state.gamesTab().layoutMenu)
        settings.gameListLayoutOptions = false                               // Layout options off: no dropdown
        state.toggleLayoutMenu()
        assertNull(state.gamesTab().layoutMenu)
    }

    @Test fun the_games_tabs_layout_dropdown_survives_a_menu_rebuild() = runTest {
        val settings = androidSettings("a/A").apply { gameListLayoutOptions = true }
        val state = state(settings, src = fourGames(), launcher = FakeLauncher(listOf(gAlpha, gGamma)))
        state.load(); advanceUntilIdle()
        state.selectTab(1)
        state.toggleLayoutMenu()
        state.onButton(NxButton.RIGHT)
        val before = state.gamesTab()
        settings.androidConsoleApps = listOf("a/A", "g/G")
        state.onForeground(); advanceUntilIdle()                             // a new Android console: the menu rebuilt
        val after = state.gamesTab()
        assertNotSame(before.entries, after.entries)
        assertTrue(after.entries.any { it.game.shownName == "Gamma" })
        assertNotNull(after.layoutMenu)
        assertEquals(before.layoutMenu, after.layoutMenu)                    // still open, on the same choice
    }

    @Test fun b_in_the_games_tab_is_the_menus_b() = runTest {
        val state = letteredTab()
        val tab = state.gamesTab()
        assertFalse(state.back())                                            // nothing to close, not pushed: the menu's B
        assertSame(tab, state.screen.value)
        state.openContextMenu()
        assertNotNull(state.gamesTab().menu)
        assertTrue(state.back())                                             // the game's menu closes first
        assertNull(state.gamesTab().menu)
        assertFalse(state.back())
        state.gamesTab()
    }

    @Test fun x_opens_the_achievements_panel_in_the_games_tab() = runTest {
        val f = panelFixture()
        f.state.selectTab(1)
        val at = f.state.gamesTab().entries.indexOfFirst { it.game.fileName == "Tetris.gb" }
        f.state.select(at)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertEquals(listOf("First", "Second"), assertNotNull(f.state.raPanel.value).visible.map { it.title })
        assertTrue(f.state.back())                                           // B closes the panel first
        assertNull(f.state.raPanel.value)
        assertFalse(f.state.back())
        f.state.gamesTab()
    }

    // --- The menu's duties on the Games tab ---

    @Test fun the_android_games_question_is_asked_over_the_games_tab() = runTest {
        val launcher = FakeLauncher()
        val state = state(MemorySettings(ContentRef("Home")), src = fourGames(), launcher = launcher)
        state.load(); advanceUntilIdle()
        state.selectTab(1); state.gamesTab()
        assertNull(state.androidGamesAsk.value)
        launcher.apps = listOf(gAlpha)                                       // a game installed while away
        state.onForeground(); advanceUntilIdle()
        assertEquals(listOf("a/A"), assertNotNull(state.androidGamesAsk.value).ids)
    }

    // Under the tip the question would take the tip's buttons unseen: it waits for the tip's answer.
    @Test fun the_android_games_question_waits_for_the_first_launch_tip() = runTest {
        val launcher = FakeLauncher()
        val settings = MemorySettings(ContentRef("Home")).apply { mainMenuTipHidden = false }
        val state = state(settings, src = fourGames(), launcher = launcher)
        state.load(); advanceUntilIdle()
        assertEquals(FirstTip.MAIN_MENU, state.firstTip.value)
        launcher.apps = listOf(gAlpha)
        state.onForeground(); advanceUntilIdle()
        assertNull(state.androidGamesAsk.value)
        state.onButton(NxButton.A); advanceUntilIdle()                       // the tip's Got it
        assertNull(state.firstTip.value)
        assertFalse(settings.androidGamesAsked)
        assertEquals(listOf("a/A"), assertNotNull(state.androidGamesAsk.value).ids)
    }

    // First setup ends in a fade, its pop-ups drawn once the menu is in: a press or Back before that answers none.
    @Test fun a_question_not_drawn_yet_takes_no_answer() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { mainMenuTipHidden = false }
        val state = state(settings, src = fourGames())
        state.load(); advanceUntilIdle()
        state.asksHeld = true
        state.onButton(NxButton.B); assertTrue(state.back()); advanceUntilIdle()
        assertEquals(FirstTip.MAIN_MENU, state.firstTip.value)
        assertFalse(settings.mainMenuTipHidden)
        state.asksHeld = false
        state.onButton(NxButton.B); advanceUntilIdle()
        assertNull(state.firstTip.value)
    }

    // A Systems tab never has a game list's panels; the Games tab has: the question waits until the panel closes.
    @Test fun the_android_games_question_waits_while_a_panel_is_open_on_the_games_tab() = runTest {
        val launcher = FakeLauncher()
        val f = panelFixture(launcher = launcher)
        f.state.selectTab(1); f.state.gamesTab()
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        launcher.apps = listOf(gAlpha)                                       // a game installed while away
        f.state.onForeground(); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        assertNull(f.state.androidGamesAsk.value)                            // not over the panel
        assertTrue(f.state.back()); advanceUntilIdle()                       // B closes the panel: the question now
        assertNull(f.state.raPanel.value)
        assertEquals(listOf("a/A"), assertNotNull(f.state.androidGamesAsk.value).ids)
    }

    @Test fun an_offline_extra_back_rescans_from_the_games_tab_and_lands_on_its_game() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, store = store)
        st.load()
        st.dismissNotice()
        st.selectTab(1)
        st.select(st.gamesTab().entries.indexOfFirst { it.game.shownName == "Tetris" })
        val writes = store.writes
        card.looseMounted = true
        st.onForeground(); advanceUntilIdle()
        assertEquals(writes + 1, store.writes)                               // rescanned
        assertTrue(st.gamesTab().entries.any { it.game.shownName == "Kirby" })
        assertEquals("Tetris", st.highlighted())                             // Kirby sorts before it: the same game, not the row
    }

    @Test fun a_grant_on_resume_reloads_the_games_tab() = runTest {
        val saf = ContentRef("${tree}primary%3ANXRedux")
        val src = fileSource(mapOf(
            saf.value to listOf("Roms"),
            "${saf.value}/Roms" to listOf("Game Boy Advance (GBA)"),
            "${saf.value}/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
        ))
        val access = FakeAllFilesAccess(isGranted = false)
        val settings = MemorySettings(saf)
        val st = state(settings, src, allFiles = access, localFiles = FakeLocalFiles(dirs = listOf("/storage/emulated/0/NXRedux")))
        st.load()
        st.selectTab(1)
        assertEquals(listOf("Mario"), st.gamesTab().entries.map { it.game.shownName })
        access.isGranted = true
        st.onAllFilesAccessChanged(); advanceUntilIdle()
        assertEquals(fileHome, settings.treeRef)
        assertEquals(listOf("Tetris"), st.gamesTab().entries.map { it.game.shownName })   // reloaded from the file home, on the tab
    }

    @Test fun android_games_coming_and_going_keep_the_games_tab_on_its_game() = runTest {
        val launcher = FakeLauncher(listOf(gAlpha))
        val state = state(androidSettings("a/A", "g/G"), src = fourGames(), launcher = launcher)
        state.load(); advanceUntilIdle()
        state.selectTab(1)
        state.select(state.gamesTab().entries.indexOfFirst { it.game.shownName == "Charlie" })
        launcher.apps = listOf(gAlpha, gGamma)                               // Gamma installed
        state.onForeground(); advanceUntilIdle()
        assertTrue(state.gamesTab().entries.any { it.game.shownName == "Gamma" })
        assertEquals("Charlie", state.highlighted())
        launcher.apps = listOf(gGamma)                                       // the Android Alpha uninstalled: a row above goes
        state.onForeground(); advanceUntilIdle()
        assertEquals(listOf("Alpha", "Bravo", "Charlie", "Delta", "Gamma"), state.gamesTab().entries.map { it.game.shownName })
        assertEquals(ListSource.AllGames, state.gamesTab().source)
        assertEquals("Charlie", state.highlighted())
    }

    @Test fun the_games_tab_list_is_not_rebuilt_on_a_return_with_the_same_apps() = runTest {
        val launcher = FakeLauncher(listOf(gAlpha))
        val state = state(androidSettings("a/A", "g/G"), src = fourGames(), launcher = launcher)
        state.load(); advanceUntilIdle()
        state.onForeground(); advanceUntilIdle()
        val first = state.allGames()
        state.onForeground(); advanceUntilIdle()
        assertSame(first, state.allGames())                                  // the same apps: the same list
        state.onForeground(); advanceUntilIdle()
        assertSame(first, state.allGames())
        launcher.apps = listOf(gAlpha, gGamma)
        state.onForeground(); advanceUntilIdle()
        assertNotSame(first, state.allGames())                               // a real change: rebuilt
    }

    @Test fun the_remembered_games_tab_losing_its_last_game_lands_on_the_next_tab() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb")))
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load(); advanceUntilIdle()
        state.selectTab(1); state.gamesTab()
        state.onButton(NxButton.START); state.searchDraft("tetris"); state.onButton(NxButton.A)   // a list off the tab, the tab remembered
        assertEquals(ListSource.Search("tetris"), assertIs<Screen.Games>(state.screen.value).source)
        choose(state, ContextKind.HIDE); advanceUntilIdle()                  // the library's last game
        while (state.screen.value !is Screen.Systems && state.back()) {}
        val s = assertIs<Screen.Systems>(state.screen.value)                 // never an empty Games tab
        assertTrue(s.tabs.none { it.category == MenuCategory.GAMES }, s.tabs.map { it.category }.toString())
        assertEquals(MenuCategory.TOOLS, s.category)
    }
}
