package com.nxredux.mobile.ui

import com.nxredux.mobile.library.CountingRomsSource
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.fits
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.UserDataStore
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineScope

/** The main menu's rows and tabs: what each tab lists, merged consoles, the row each tab and each return lands on, Home presses and the first-launch tips. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateMainMenuTest : AppStateRig() {
    /** Counts the main menu's row builds: each one reads the pins once, and the read takes a while. */
    private class CountingPinsData(val recents: List<Recent> = emptyList()) : UserDataStore {
        var pinReads = 0
        override suspend fun readRecents(): List<Recent> = recents
        override suspend fun writeRecents(list: List<Recent>) {}
        override suspend fun readPins(): List<Shortcut> { pinReads++; delay(100); return emptyList() }
        override suspend fun writePins(list: List<Shortcut>) = true
        override suspend fun readHidden(): List<String> = emptyList()
        override suspend fun writeHidden(list: List<String>) = true
        override suspend fun resumeInfo(tag: String, fileName: String) = ResumeInfo.NONE
    }

    @Test fun a_burst_of_returns_rebuilds_the_main_rows_once_plus_one_for_those_mid_build() = runTest {
        val data = CountingPinsData(listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")))
        val runner = RecordingRunner()
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, RecordingPicker(), data, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)
        state.load(); advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
        val before = data.pinReads
        repeat(5) { state.onForeground() }
        advanceUntilIdle()
        assertEquals(before + 2, data.pinReads)   // the first trigger's build, then one for the four that came during it
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun the_main_menu_is_typed_rows_ending_with_tools_and_lists_carry_their_system() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        val main = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.TOOLS, main.tabs.last().category)
        val rows = main.rows                                             // no pins: the first tab is Consoles
        assertTrue(rows.all { it is MainRow.System })
        assertEquals(rows.size, state.selection.value.count)
        state.openSystem((rows[0] as MainRow.System).system)
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Console((rows[0] as MainRow.System).system), games.source)
        assertTrue(games.entries.all { it.system == (rows[0] as MainRow.System).system })
        state.onButton(NxButton.MENU)
        val menu = assertIs<Screen.Games>(state.screen.value).menu!!
        assertEquals(games.entries[0], menu.entry)
        assertEquals(ContextKind.PIN, menu.items[0].kind)     // every console list has a menu
        state.onButton(NxButton.A)                            // PIN closes the menu
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
    }

    @Test fun the_main_menu_ends_with_tools_and_has_no_settings_row() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        val main = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), main.tabs.map { it.category })   // Settings is a tool, not a tab
        state.onConsoles()
        val systems = main.systems
        assertEquals(systems.size, state.selection.value.count)
        state.select(systems.size + 1)                                  // past the end: clamped to the last console
        assertEquals(systems.size - 1, state.selection.value.index)
        state.onButton(NxButton.L1); state.onButton(NxButton.L1); state.onButton(NxButton.L1)   // past Games and Home: wraps to the last tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        state.screen.value.toolRows()
    }

    @Test fun back_from_a_console_list_lands_on_that_console_even_when_rows_were_inserted_above() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        state.select(2); state.onButton(NxButton.A)                      // NDS list
        choose(state, ContextKind.ADD_TO_COLLECTION); state.onButton(NxButton.A)   // New collection…
        state.menuDraft("Puzzle"); state.onButton(NxButton.A)
        assertTrue(state.back())
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(2, state.selection.value.index)                     // NDS
    }

    // --- Consoles merged by display name (NX Redux collates sibling Roms/<Name> (<TAG>)/ folders) ---

    private fun mergedRow(state: AppState) = assertIs<Screen.Systems>(state.screen.value).rows.filterIsInstance<MainRow.System>().first { it.system.displayName == "Super Nintendo ES" }

    @Test fun consoles_sharing_a_display_name_are_one_main_row_and_a_lone_tag_is_unchanged() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), snes)
        state.load()
        state.onConsoles()
        val rows = assertIs<Screen.Systems>(state.screen.value).rows.filterIsInstance<MainRow.System>()
        assertEquals(listOf(listOf("GB"), listOf("SFC", "SUPA")), rows.map { r -> r.systems.map { it.tag } })
        assertEquals("SFC", mergedRow(state).backdrop.tag)                   // the console's default tag gives the background
        state.openSystem(rows[0].system)                                     // Game Boy: one tag, unchanged
        val gb = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Console(rows[0].system), gb.source)
        assertEquals(listOf(null), gb.entries.map { it.label })
    }

    @Test fun a_merged_row_lists_every_tag_by_name_with_unique_labels_and_launches_under_the_game_tag() = runTest {
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), snes, runner = runner)
        state.load()
        state.onConsoles()
        val row = mergedRow(state)
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOf(row))
        state.openSelected()
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("Super Nintendo ES", games.source.title)
        assertEquals(listOf("SFC", "SUPA"), (games.source as ListSource.Console).systems.map { it.tag })
        assertEquals(
            listOf("aladdin", "Contra (USA) (SFC)", "Contra (Japan) (SUPA)", "Mario World (SFC)", "Mario World (SUPA)", "Zelda"),
            games.entries.map { it.shown },
        )
        assertEquals(listOf("SUPA", "SFC", "SUPA", "SFC", "SUPA", "SFC"), games.entries.map { it.system.tag })
        assertEquals("Mario World", games.entries[4].game.shownName)        // the label is display only
        state.select(4); state.openSelected()                               // Mario World (SUPA)
        assertEquals("SUPA", runner.launched.single().systemTag)
        assertEquals(ContentRef("Home/Roms/Super Nintendo ES (SUPA)/Mario World.sfc"), runner.launched.single().content)
        assertEquals("Mario World", runner.launched.single().displayName)
        assertTrue(state.back())                                            // back on the merged row
        assertEquals(mergedRow(state), assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index])
    }

    @Test fun the_emulator_switch_in_a_merged_list_moves_the_game_and_stays_in_the_merged_list() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), snes)
        state.load()
        state.onConsoles()
        state.openSystem(mergedRow(state).systems[1])                       // any of its systems opens the whole console
        val before = assertIs<Screen.Games>(state.screen.value)
        assertEquals(6, before.entries.size)
        state.select(0)                                                     // aladdin, a SUPA game
        choose(state, ContextKind.EMULATOR)
        val sub = assertIs<Screen.Games>(state.screen.value).menu!!.sub!!
        assertEquals(1, sub.current)                                        // its own tag highlighted, not the list's first
        state.onButton(NxButton.B); state.onButton(NxButton.B)              // the submenu, then the menu
        state.select(5)                                                     // Zelda, an SFC game
        choose(state, ContextKind.EMULATOR)
        assertEquals(0, assertIs<Screen.Games>(state.screen.value).menu!!.sub!!.current)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)          // -> SUPA
        assertEquals("Zelda.sfc\tSUPA\n", snes.textAt("Home/Roms/Super Nintendo ES (SFC)/systems.txt"))
        val after = assertIs<Screen.Games>(state.screen.value)
        assertNull(after.menu)
        assertEquals(listOf("SFC", "SUPA"), (after.source as ListSource.Console).systems.map { it.tag })
        assertEquals(6, after.entries.size)
        val zelda = after.entries[state.selection.value.index]              // the row stays on the moved game
        assertEquals("Zelda", zelda.shown)
        assertEquals("SUPA", zelda.system.tag)
        assertTrue(state.back())
        assertEquals(mergedRow(state), assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index])
    }

    @Test fun hiding_the_last_game_of_one_tag_keeps_the_merged_list_on_the_other() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Game Boy Advance (GBA)", "Game Boy Advance (MGBA)"),
                "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba", "Kirby.gba"),
                "Home/Roms/Game Boy Advance (MGBA)" to listOf("Zelda.gba", "systems.txt"),
            ),
            texts = mapOf("Home/Roms/Game Boy Advance (MGBA)/systems.txt" to "Zelda.gba\tMGBA\n"),
        )
        val state = state(MemorySettings(ContentRef("Home")), src, data = FakeUserData())
        state.load()
        state.onConsoles()
        state.openSystem(mergedRow2(state).system)
        assertEquals(listOf("Kirby", "Mario", "Zelda"), assertIs<Screen.Games>(state.screen.value).entries.map { it.shown })
        state.select(2)
        choose(state, ContextKind.HIDE)                                     // Zelda: MGBA's only game
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(listOf("Kirby", "Mario"), games.entries.map { it.shown })
        assertEquals(listOf("GBA"), (games.source as ListSource.Console).systems.map { it.tag })
        assertTrue(state.back())
        val row = assertIs<MainRow.System>(assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index])
        assertEquals(listOf("GBA"), row.systems.map { it.tag })
    }

    private fun mergedRow2(state: AppState) = assertIs<Screen.Systems>(state.screen.value).rows.filterIsInstance<MainRow.System>().single()

    // --- Main menu tabs: L1/R1 step them, each keeps its row, every return lands on the right tab ---

    @Test fun the_main_menu_opens_on_the_first_tab_and_l1_r1_step_the_tabs_with_wrap() = runTest {
        val state = pinnedLibrary()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), s.tabs.map { it.category })
        assertEquals(MenuCategory.HOME, s.category)
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.L1); state.onButton(NxButton.L1); state.onButton(NxButton.L1)
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun each_tab_remembers_its_row() = runTest {
        val state = pinnedLibrary()                       // Consoles tab has two rows
        state.onButton(NxButton.R1)                       // Consoles
        state.onButton(NxButton.DOWN)                     // second console
        state.onButton(NxButton.R1); state.onButton(NxButton.L1)   // Tools and back
        assertEquals(1, state.selection.value.index)
        assertEquals(2, state.selection.value.count)
    }

    @Test fun b_from_a_console_list_lands_on_consoles_on_that_console() = runTest {
        val state = pinnedLibrary()
        state.onButton(NxButton.R1); state.onButton(NxButton.R1); state.onButton(NxButton.DOWN)   // Consoles (past Games), second console
        val chosen = assertIs<MainRow.System>(assertIs<Screen.Systems>(state.screen.value).rows[1])
        state.onButton(NxButton.A)
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.CONSOLES, back.category)
        assertEquals(chosen, back.rows[state.selection.value.index])
    }

    @Test fun a_tab_that_vanishes_lands_the_fallback_on_its_own_row() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src, data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"))))
        state.load()
        state.openCollectionsTab(); state.select(1)                      // Collections, the second collection
        src.delete("Home/Collections/RPGs.txt"); src.delete("Home/Collections/Racing.txt")   // outside the app
        state.rescan()                                                   // the Collections tab goes
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.TOOLS, s.category)                     // the next visible tab after Collections
        assertEquals(0, state.selection.value.index)                     // Tools' own row, not Collections' old index
    }

    @Test fun b_from_a_collection_list_lands_on_collections_on_it() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = twoConsoles(coOp = true))
        state.load()                                      // a library with a collection "Co-op" holding one resolvable game
        val tabs = assertIs<Screen.Systems>(state.screen.value).tabs
        state.selectTab(tabs.indexOfFirst { it.category == MenuCategory.COLLECTIONS })
        state.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals(ListSource.Collection("Co-op"), assertIs<Screen.Games>(state.screen.value).source)
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.COLLECTIONS, back.category)
        assertEquals(MainRow.Collection("Co-op", count = 1), (back.rows[state.selection.value.index] as MainRow.Collection).copy(previews = emptyList()))   // the count is what the list showed
    }

    @Test fun the_menu_opens_on_home_and_the_tabs_are_home_games_consoles_collections_tools() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = sourceWithCollections(), data = FakeUserData(recents = listOf(Recent(tetris))))
        state.load(); advanceUntilIdle()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS), s.tabs.map { it.category })
        assertEquals(MenuCategory.HOME, s.category)
        assertEquals("Tetris", assertIs<MainRow.Continue>(s.rows[0]).entry.game.shownName)
        assertEquals(0, state.selection.value.index)
        assertEquals(MenuStyle.GRID, state.currentStyle())   // Home's default
    }

    @Test fun go_home_lands_on_the_first_tab() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), launcher = FakeLauncher(home = true))
        state.load()
        state.openTools()
        state.openSettings(SettingsSection.APPEARANCE)
        state.goHome()
        val menu = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(0, menu.tab)
        assertEquals(MenuCategory.HOME, menu.category)                   // Home is always the first tab
    }

    @Test fun go_home_from_default_emulators_after_a_change_rescans_then_lands_home() = runTest {
        val counting = CountingRomsSource(source)
        val settings = MemorySettings(ContentRef("Home"))
        val st = state(settings, counting, launcher = FakeLauncher(home = true))
        st.load()
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        st.onButton(NxButton.DOWN)
        st.padStep(NxButton.RIGHT)                                                              // GBA -> MGBA: the index no longer fits
        counting.calls.clear()
        st.goHome()
        assertTrue("listChildren:Home/Roms" in counting.calls)                                   // rescanned, as B would
        val menu = assertIs<Screen.Systems>(st.screen.value)
        assertEquals(MenuCategory.HOME, menu.category)
        counting.calls.clear()
        st.openSettings(SettingsSection.LIBRARY); st.back()                                      // the index fits now: no second scan
        assertTrue(counting.calls.isEmpty())
    }

    @Test fun go_home_from_an_unchanged_library_page_does_not_scan() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting, launcher = FakeLauncher(home = true))
        st.load()
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        counting.calls.clear()
        st.goHome()
        assertTrue(counting.calls.isEmpty())
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(st.screen.value).category)
    }

    @Test fun go_home_from_emulator_settings_over_a_changed_library_rescans() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting, launcher = FakeLauncher(home = true))
        st.load()
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        st.cycleDefaultTag("gba")                                                                // the index no longer fits
        st.openSettings(SettingsSection.EMULATORS)                                               // a tap on the left pane: no B, no rescan
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.EMULATORS }); st.onButton(NxButton.A)
        advanceUntilIdle()                                                                       // its rows build on deps.compute
        counting.calls.clear()
        st.goHome()
        assertTrue("listChildren:Home/Roms" in counting.calls)                                   // the reload B from Emulators makes
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(st.screen.value).category)
    }

    @Test fun go_home_during_the_library_rescan_stays_put() = runTest {
        val held = HeldSource(source)
        val st = state(MemorySettings(ContentRef("Home")), held, launcher = FakeLauncher(home = true))
        st.load()
        openLibraryOn(st, SettingsKind.RESCAN)
        held.hold = true
        st.onButton(NxButton.A)                                                                  // the counts row: rescan: not cancellable
        st.goHome()
        assertIs<Screen.Settings>(st.screen.value)                                               // the scan runs on
        held.gate.complete(Unit); runCurrent()
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(st.screen.value).section)   // and lands by itself
    }

    @Test fun go_home_from_the_switcher_applies_a_y_remove() = runTest {
        val data = FakeUserData(
            recents = listOf(Recent(tetris), Recent(mario)),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("GBA" to "Mario.gba") to ResumeInfo(9)),
        )
        val state = state(MemorySettings(ContentRef("Home")), data = data, launcher = FakeLauncher(home = true))
        state.load()
        state.onButton(NxButton.SELECT)
        state.onButton(NxButton.Y)
        state.onButton(NxButton.A)                                       // confirm: Tetris leaves recent.txt
        state.goHome()
        advanceUntilIdle()
        val after = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, after.category)
        assertEquals("Mario", assertIs<MainRow.Continue>(after.rows[0]).entry.game.shownName)
    }

    @Test fun go_home_waits_out_first_setup() = runTest {
        val state = state(MemorySettings(null), launcher = FakeLauncher(home = true))
        state.load()
        assertIs<Screen.PickFolder>(state.screen.value)
        state.goHome()
        assertIs<Screen.PickFolder>(state.screen.value)
    }

    // First-launch tips: the main menu's on the main menu, then a game list's on a game list. A held button doesn't
    // answer them; Got it or B closes one for this launch, Don't show again (lit with RIGHT, then A) for good.
    @Test fun the_first_launch_tips_show_on_the_main_menu_then_on_a_game_list() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { mainMenuTipHidden = false; gameListTipHidden = false }
        val state = searchState(settings); runCurrent()
        assertEquals(FirstTip.MAIN_MENU, state.firstTip.value)
        state.onButton(NxButton.A); runCurrent()                               // a press from before: not an answer
        assertEquals(FirstTip.MAIN_MENU, state.firstTip.value)
        advanceTimeBy(ANDROID_ASK_GUARD_MILLIS + 1); runCurrent()
        state.onButton(NxButton.A); runCurrent()                               // Got it
        assertNull(state.firstTip.value)
        assertFalse(settings.mainMenuTipHidden)                                // shows again next launch
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" }); runCurrent()
        assertEquals(FirstTip.GAME_LIST, state.firstTip.value)
        advanceTimeBy(ANDROID_ASK_GUARD_MILLIS + 1); runCurrent()
        state.onButton(NxButton.B); runCurrent()
        assertNull(state.firstTip.value)
        assertFalse(settings.gameListTipHidden)
        state.back(); runCurrent()
        assertNull(state.firstTip.value)                                       // each once a launch
    }

    @Test fun only_the_lit_dont_show_again_hides_a_tip_for_good() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { mainMenuTipHidden = false }
        val state = searchState(settings); runCurrent()
        advanceTimeBy(ANDROID_ASK_GUARD_MILLIS + 1); runCurrent()
        state.dialogFocus.opened(count = 2)                                  // the drawn dialog
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.A); runCurrent()
        assertNull(state.firstTip.value)
        assertTrue(settings.mainMenuTipHidden)
    }

    @Test fun back_closes_a_tip_until_the_next_launch() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { mainMenuTipHidden = false }
        val state = searchState(settings); runCurrent()
        advanceTimeBy(ANDROID_ASK_GUARD_MILLIS + 1); runCurrent()
        assertTrue(state.back()); runCurrent()
        assertNull(state.firstTip.value)
        assertFalse(settings.mainMenuTipHidden)
    }

    @Test fun a_hidden_tip_never_shows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { mainMenuTipHidden = true; gameListTipHidden = false }
        val state = searchState(settings); runCurrent()
        assertNull(state.firstTip.value)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" }); runCurrent()
        assertEquals(FirstTip.GAME_LIST, state.firstTip.value)
    }
}
