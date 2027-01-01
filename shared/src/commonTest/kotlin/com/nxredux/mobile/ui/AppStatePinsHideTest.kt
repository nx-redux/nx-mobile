package com.nxredux.mobile.ui

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.LibraryIndexStore
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.Shortcuts
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope

/** Continue, pins, hidden games, Unassigned and Recently played as the game lists and the main menu show them. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStatePinsHideTest : AppStateRig() {
    @Test fun home_shows_the_first_resolvable_recent_and_only_pins_that_resolve() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/gone.gb"), Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"), Shortcut("/Roms/Game Boy (GB)/gone.gb", "Gone")))
        val state = state(MemorySettings(ContentRef("Home")), src = sourceWithCollections(), data = data)
        state.load()
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS), assertIs<Screen.Systems>(state.screen.value).tabs.map { it.category })
        assertEquals(listOf("pin:Mario", "games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
        assertEquals("Tetris", assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.shownName)   // the gone recent is passed over
        assertEquals(mario, assertIs<MainRow.Pin>(state.screen.value.homeRows.single { it is MainRow.Pin }).entry.game.path)
        assertEquals(2, data.pins.size)                                   // an unresolvable pin is hidden, not dropped
        val bare = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/gone.gb"))))
        bare.load()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(bare))   // no resolvable recent, no Collections folder, no pins
        assertEquals(listOf<MainRow>(MainRow.AllGames), bare.screen.value.homeRows.filterNot { it is MainRow.Shelf })
    }

    @Test fun a_finished_game_leaves_home_keeps_its_list_and_returns_when_played() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris), Recent(mario)), pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mk, "MK")))
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = RecordingRunner())
        state.load()
        choose(state, ContextKind.FINISH); advanceUntilIdle()   // on Continue
        assertEquals(mapOf(tetris to GameMarks(finished = true)), data.marks)
        assertEquals(listOf(mario), data.recents.map { it.path })
        assertEquals(listOf(mk), data.pins.map { it.path })
        assertEquals("Mario", assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.shownName)
        assertTrue(state.screen.value.homeRows.none { it.listed()?.game?.path == tetris })
        val gb = assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GB" }
        state.openSystem(gb)
        val list = assertIs<Screen.Games>(state.screen.value)
        assertTrue(list.entries.single { it.game.path == tetris }.game.marks.finished)
        state.select(list.entries.indexOfFirst { it.game.path == tetris }); state.openSelected(); advanceUntilIdle()
        state.back(); state.goHome(); advanceUntilIdle()
        assertEquals("Tetris", assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.shownName)
    }

    @Test fun a_finish_whose_pin_could_not_be_saved_still_shows_its_check() = runTest {
        val data = object : FakeUserData(pins = listOf(Shortcut(tetris, "Tetris"))) {
            override suspend fun writePins(list: List<Shortcut>) = false
        }
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GB" })
        fun entries() = assertIs<Screen.Games>(state.screen.value).entries
        state.select(entries().indexOfFirst { it.game.path == tetris })
        choose(state, ContextKind.FINISH); advanceUntilIdle()
        assertEquals("Could not save the pin", state.error.value)
        assertTrue(entries().single { it.game.path == tetris }.game.marks.finished)
    }

    @Test fun a_favourite_leads_its_list_with_the_row_on_it_and_a_failed_save_changes_nothing() = runTest {
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.onButton(NxButton.R1); advanceUntilIdle()   // the Games tab
        val before = assertIs<Screen.Games>(state.screen.value).entries
        val last = before.last().game.path
        state.select(before.lastIndex)
        data.failWrites = true
        choose(state, ContextKind.FAVOURITE); advanceUntilIdle()
        assertEquals(before, assertIs<Screen.Games>(state.screen.value).entries)
        assertEquals("Could not save the mark", state.error.value)
        state.dismissError()
        data.failWrites = false
        choose(state, ContextKind.FAVOURITE); advanceUntilIdle()
        val after = assertIs<Screen.Games>(state.screen.value).entries
        assertEquals(last, after.first().game.path)
        assertEquals(0, state.selection.value.index)
        choose(state, ContextKind.UNFAVOURITE); advanceUntilIdle()
        assertEquals(before, assertIs<Screen.Games>(state.screen.value).entries)
        assertEquals(emptyMap(), data.marks)
    }

    @Test fun a_pin_rows_menu_button_opens_its_menu() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"))))
        state.load()
        state.selectHome { it is MainRow.Pin }
        state.onButton(NxButton.MENU)                                    // what a tap on the MENU hint sends
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
    }

    @Test fun a_pin_whose_game_is_hidden_or_coreless_is_not_shown() = runTest {
        val data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"), Shortcut("/Roms/Commodore 64 (C64)/Boulder Dash 2.chd", "Boulder")), hidden = listOf(mario))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        assertEquals(listOf("games", "GB", "NDS", "tools"), rowKinds(state))      // GBA's only game is hidden: the console goes too
        assertEquals(2, data.pins.size)
    }

    @Test fun continue_shows_the_last_game_and_follows_a_launch() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(mk, "MK alias"), Recent(tetris, "Tetris DX")))
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load()
        val menu = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, menu.category)                   // the first tab
        val last = assertIs<MainRow.Continue>(menu.rows[0]).entry
        assertEquals("NDS", last.system.tag)
        assertEquals("Mario Kart DS", last.game.shownName)               // the name from the index, not the recents alias
        state.onButton(NxButton.A)                                       // A launches: no list opens
        assertEquals("NDS", runner.launched.single().systemTag)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, back.category)
        assertIs<MainRow.Continue>(back.rows[state.selection.value.index])   // still on Continue
        state.onConsoles()
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { (it as MainRow.System).system.tag == "GB" })
        state.onButton(NxButton.A); state.onButton(NxButton.A)          // Game Boy -> Tetris
        assertEquals("Tetris.gb", runner.launched.last().fileName)
        state.onButton(NxButton.B); state.onButton(NxButton.L1); state.onButton(NxButton.L1)   // back on Home, past Games
        advanceUntilIdle()
        assertEquals("Tetris", assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.shownName)   // the launched game, now last
    }

    @Test fun hidden_games_row_in_settings_opens_the_hidden_list_and_b_returns_there() = runTest {
        val data = FakeUserData(hidden = listOf(mario, "/Roms/Commodore 64 (C64)/Boulder Dash 2.chd"))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val hiddenRow = rows.first { it.kind == SettingsKind.HIDDEN }
        assertEquals("Hidden games", hiddenRow.label)
        assertEquals("2 games", hiddenRow.secondary)
        state.select(rows.indexOf(hiddenRow)); state.openSelected()
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Hidden, list.source)
        assertEquals(listOf("Mario", "Boulder Dash 2"), list.entries.map { it.game.shownName })   // coreless games are listed too
        assertTrue(state.back())
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(state.screen.value).section)
        val none = state(MemorySettings(ContentRef("Home")))
        none.load(); none.openSettings(SettingsSection.LIBRARY)
        assertTrue(assertIs<Screen.Settings>(none.screen.value).rows.none { it.kind == SettingsKind.HIDDEN })
    }

    @Test fun a_launch_makes_continue_appear() = runTest {
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = RecordingRunner())
        state.load()
        assertEquals(listOf<MainRow>(MainRow.AllGames), state.screen.value.homeRows.filterNot { it is MainRow.Shelf })
        state.onConsoles()
        state.onButton(NxButton.A); state.onButton(NxButton.A)           // GB -> Tetris
        assertTrue(state.back())
        state.onButton(NxButton.L1); state.onButton(NxButton.L1)          // Home, past Games
        assertEquals(tetris, assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.path)
    }

    @Test fun a_launch_from_a_pin_row_brings_continue_in_and_focuses_it() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"), Shortcut(tetris, "Tetris")))
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()                     // landscape: Mario, Tetris row games
        assertEquals(listOf("pin:Mario", "pin:Tetris", "games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        state.selectHome { it is MainRow.Pin && it.entry.game.path == mario }; state.onButton(NxButton.A)   // the pin launches Mario
        assertEquals("GBA", runner.launched.single().systemTag)
        val home = state.screen.value.homeRows
        assertEquals(mario, assertIs<MainRow.Continue>(home[0]).entry.game.path)   // Pick a game became Continue
        assertEquals(listOf("pin:Tetris", "games", "GB", "GBA", "NDS", "tools"), rowKinds(state))   // Mario is Continue: out of the row
        assertEquals(0, state.selection.value.index)                     // the launched pin is Continue now: focus follows it
    }

    @Test fun hiding_every_unassigned_game_drops_the_unassigned_row_and_unhiding_restores_it() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val data = FakeUserData()
        val state = state(settings, data = data)
        state.load()
        openUnassigned(state)
        var hides = 0
        while (state.screen.value is Screen.Games && hides < 10) { choose(state, ContextKind.HIDE); hides++ }
        assertTrue(hides in 1..9)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows    // the list emptied: back on Settings -> Library
        assertTrue(rows.none { it.kind == SettingsKind.UNASSIGNED })     // no empty Unassigned row
        state.select(rows.indexOfFirst { it.kind == SettingsKind.HIDDEN }); state.openSelected()
        assertEquals(hides, assertIs<Screen.Games>(state.screen.value).entries.size)
        state.onButton(NxButton.A)                                       // A unhides in the hidden list
        assertTrue(state.back())                                         // back from the hidden list, or Settings once it emptied
        assertTrue(assertIs<Screen.Settings>(state.screen.value).rows.any { it.kind == SettingsKind.UNASSIGNED })
    }

    // Home hidden in Layouts: a pin has nowhere to show, so neither a game's menu nor a tool's offers one.
    @Test fun with_the_home_tab_hidden_no_menu_offers_a_pin() = runTest {
        fun kindsOn(settings: MemorySettings, open: (AppState) -> Unit): List<ContextKind> {
            val state = state(settings)
            state.load()
            open(state)
            state.onButton(NxButton.MENU)
            return menuKinds(state)
        }
        val gbList: (AppState) -> Unit = { it.onConsoles(); it.onButton(NxButton.A) }
        val shown = MemorySettings(ContentRef("Home"))
        val hidden = { MemorySettings(ContentRef("Home")).apply { showHomeTab = false } }
        assertTrue(ContextKind.PIN in kindsOn(shown, gbList))
        val game = kindsOn(hidden()) {}   // Home hidden: the menu opens on the Games tab, a game highlighted
        assertTrue(game.isNotEmpty() && ContextKind.PIN !in game && ContextKind.UNPIN !in game, "$game")
        assertTrue(ContextKind.PIN_TOOL in kindsOn(MemorySettings(ContentRef("Home"))) { it.openTools() })
        val tool = kindsOn(hidden()) { it.openTools() }
        assertTrue(ContextKind.PIN_TOOL !in tool && ContextKind.UNPIN_TOOL !in tool, "$tool")
    }

    @Test fun pin_writes_shortcuts_and_the_row_appears_unpin_from_the_row_removes_it() = runTest {
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)                                       // GB list
        choose(state, ContextKind.PIN)
        assertEquals(listOf(Shortcut(tetris, "Tetris")), data.pins)
        assertEquals("Pinned", state.notice.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.MENU)
        assertEquals(ContextKind.UNPIN, menuKinds(state)[0]); state.onButton(NxButton.B)
        assertTrue(state.back())
        assertEquals(listOf("pin:Tetris", "games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        state.selectTab(0); state.selectHome { it is MainRow.Pin }; choose(state, ContextKind.UNPIN)   // MENU on the pinned row (on Home)
        assertEquals(emptyList<Shortcut>(), data.pins)
        assertEquals("Unpinned", state.notice.value)
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
    }

    @Test fun a_full_pin_list_refuses_with_a_notice() = runTest {
        val data = FakeUserData(pins = (1..Shortcuts.MAX).map { Shortcut("/Roms/X (X)/$it.gb", "G$it") })
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A); choose(state, ContextKind.PIN)
        assertEquals(Shortcuts.MAX, data.pins.size)
        assertEquals("Pins are full (12). Unpin one first.", state.notice.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
    }

    @Test fun a_failed_pin_write_reports() = runTest {
        val data = FakeUserData(failWrites = true)
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A); choose(state, ContextKind.PIN)
        assertEquals("Could not save the pin", state.error.value)
    }

    @Test fun hide_drops_the_game_everywhere_and_the_last_game_leaves_the_console() = runTest {
        val data = FakeUserData(recents = listOf(Recent(mario)), pins = listOf(Shortcut(mario, "Mario")))
        val src = sourceWithCollections()
        src.writeText(ContentRef("Home/Collections"), "RPGs.txt", "$mario\n")     // RPGs holds Mario only
        val state = state(MemorySettings(ContentRef("Home")), src = src, data = data)
        state.load()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))   // Mario is Continue: not in the Pinned row
        state.onConsoles(); state.select(1); state.onButton(NxButton.A)  // GBA list: Mario only
        choose(state, ContextKind.HIDE)
        assertEquals(listOf(mario), data.hidden)
        assertEquals("Hidden. Unhide in Apps › Settings › Library", state.notice.value)
        assertIs<Screen.Systems>(state.screen.value)                     // the list emptied: back on the main menu
        assertEquals(listOf("games", "GB", "NDS", "collections", "tools"), rowKinds(state))   // no recent, no pin, no GBA
        assertTrue(state.selection.value.index in assertIs<Screen.Systems>(state.screen.value).rows.indices)
        state.openCollectionsTab(); state.select(1); state.onButton(NxButton.A)   // Collections -> RPGs
        state.screen.value.collectionNames()                             // RPGs resolves to nothing now: the tab stays
        assertEquals(listOf(Recent(mario)), data.recents)                // files untouched
        assertEquals(listOf(Shortcut(mario, "Mario")), data.pins)
    }

    /** Runs inline, but for the one dispatch after [arm]: that one waits for [release]. */
    private class HoldOneDispatcher : kotlinx.coroutines.CoroutineDispatcher() {
        private var armed = false
        private val held = ArrayList<kotlinx.coroutines.Runnable>()
        fun arm() { armed = true }
        fun release() { val r = held.toList(); held.clear(); r.forEach { it.run() } }
        override fun isDispatchNeeded(context: kotlin.coroutines.CoroutineContext) = armed
        override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: kotlinx.coroutines.Runnable) { armed = false; held += block }
    }

    /** An index store that arms [compute] on its next write: the refresh after that write waits in its pass over the games. */
    private class ArmingStore(private val compute: HoldOneDispatcher) : LibraryIndexStore {
        var armNext = false
        private val inner = MemoryLibraryIndexStore()
        override suspend fun read() = inner.read()
        override suspend fun write(text: String): Boolean = inner.write(text).also { if (armNext) { armNext = false; compute.arm() } }
        override suspend fun delete() = inner.delete()
    }

    @Test fun an_older_refresh_finishing_after_a_hide_does_not_bring_the_game_back() = runTest {
        val compute = HoldOneDispatcher()
        val store = ArmingStore(compute)
        val data = FakeUserData()
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)", "Game Boy Advance (GBA)"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"), "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
            ),
        )
        val ui = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), src, RecordingRunner(), RecordingPicker(), data, indexStore = store, compute = compute), ui)
        state.load()
        assertTrue("GBA" in rowKinds(state))
        // Art added outside the app: coming back reads it into the index, whose refresh then reads the hidden list
        // (Mario not in it yet) and waits in its pass.
        src.writeBytes(src.ensurePath(ContentRef("Home"), listOf("Roms", "Game Boy (GB)", ".media", "boxart"))!!, "Tetris.png", byteArrayOf(1))
        store.armNext = true
        state.onForeground()
        state.onConsoles(); state.select(1); state.onButton(NxButton.A)   // GBA list: Mario only
        choose(state, ContextKind.HIDE)
        assertEquals(listOf(mario), data.hidden)
        assertFalse("GBA" in rowKinds(state))
        compute.release()   // the older refresh lands now
        advanceUntilIdle()
        assertFalse("GBA" in rowKinds(state), "${rowKinds(state)}")
    }

    @Test fun unhide_restores_the_game_and_an_emptied_hidden_list_returns_to_settings() = runTest {
        val data = FakeUserData(hidden = listOf(mario), pins = listOf(Shortcut(mario, "Mario")))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        assertEquals(listOf("games", "GB", "NDS", "tools"), rowKinds(state))
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(rows.indexOfFirst { it.kind == SettingsKind.HIDDEN }); state.openSelected()
        state.onButton(NxButton.A)                                       // A unhides in the hidden list
        assertEquals(emptyList<String>(), data.hidden)
        assertEquals("Unhidden", state.notice.value)
        val settings = assertIs<Screen.Settings>(state.screen.value)
        assertTrue(settings.rows.none { it.kind == SettingsKind.HIDDEN })
        assertTrue(state.back()); assertTrue(state.back())               // Settings menu -> the Apps tab of the main menu
        assertEquals(listOf("pin:Mario", "games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
    }

    @Test fun a_in_the_hidden_list_unhides_and_never_launches() = runTest {
        val data = FakeUserData(hidden = listOf(mario))
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), runner = runner, data = data)
        state.load()
        openHiddenList(state)
        state.onButton(NxButton.A)
        assertEquals(emptyList<String>(), data.hidden)
        assertEquals("Unhidden", state.notice.value)
        assertTrue(runner.launched.isEmpty())
        val settings = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LIBRARY, settings.section)
        assertTrue(settings.rows.none { it.kind == SettingsKind.HIDDEN })
        while (state.screen.value !is Screen.Systems && state.back()) {}
        assertTrue("GBA" in rowKinds(state))
    }

    @Test fun menu_and_x_do_nothing_in_the_hidden_list() = runTest {
        val data = FakeUserData(hidden = listOf(mario), resumable = mapOf(("GBA" to "Mario.gba") to ResumeInfo(0, null)))
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), runner = runner, data = data)
        state.load()
        openHiddenList(state)
        state.onButton(NxButton.MENU)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.openContextMenu(0)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.X)
        assertTrue(runner.launched.isEmpty())
        assertEquals(ListSource.Hidden, assertIs<Screen.Games>(state.screen.value).source)
        state.refreshResume()
        assertFalse(state.resumeInfo.value.canResume)
        assertEquals(listOf(mario), data.hidden)
    }

    @Test fun remove_from_recently_played_keeps_the_list_open_on_the_next_row() = runTest {
        val data = FakeUserData(recents = listOf(Recent(mk), Recent(tetris)))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.openList(ListSource.Recent)                                // the Recently Played list (no main menu row)
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.REMOVE_RECENT), menuKinds(state))   // recents: only Remove
        state.onButton(NxButton.A)
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(listOf("Tetris"), list.entries.map { it.game.shownName })
        assertEquals(listOf(Recent(tetris)), data.recents)
        assertNull(state.notice.value)
        state.onButton(NxButton.MENU); state.onButton(NxButton.A)        // remove the last one
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
    }

    @Test fun a_pin_launch_returns_to_home_on_its_row() = runTest {
        val runner = RecordingRunner()
        // Two pins: the launched one becomes Continue and leaves the rows; focus follows it to Continue.
        val state = state(MemorySettings(ContentRef("Home")), src = twoConsoles(), runner = runner, data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"), Shortcut(tetris, "Tetris"))))
            .also { it.load() }
        state.selectHome { it is MainRow.Pin && it.entry.game.path == mario }
        state.onButton(NxButton.A)                                       // A launches the pin (RecordingRunner records it)
        assertEquals(1, runner.launched.size)
        state.load()   // returning from the game re-shows the library, as the host does
        advanceUntilIdle()
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(listOf(tetris), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.path })   // Mario is Continue now
        assertEquals(0, state.selection.value.index)                     // on Continue: the game just played
        assertEquals(mario, assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.path)
    }

    // A pin or recent written for an extra copy the scan hides behind the home game (same file, loose):
    // it shows as the home game, and Unpin / Remove clear that line too.
    private suspend fun TestScope.hiddenCopyLibrary(data: FakeUserData, write: FakeUserData.(String) -> Unit): AppState {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Game Boy (GB)"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
                "sd/Loose" to listOf("Tetris.gb"),
            ),
        )
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val state = state(settings, src = src, data = data).also { it.load() }
        data.write("/Extra/${settings.extraFolders.single().id}/Tetris.gb")   // the copy's line (the folder's id is the app's)
        return state.also { it.load() }
    }

    @Test fun unpinning_a_pin_written_for_a_hidden_copy_removes_it() = runTest {
        val data = FakeUserData()
        val state = hiddenCopyLibrary(data) { pins = listOf(Shortcut(it, "Tetris")) }
        state.selectHome { it is MainRow.Pin }
        choose(state, ContextKind.UNPIN)
        advanceUntilIdle()
        assertEquals(emptyList(), data.pins)
    }

    @Test fun removing_a_recent_written_for_a_hidden_copy_removes_it() = runTest {
        val data = FakeUserData()
        val state = hiddenCopyLibrary(data) { recents = listOf(Recent(it)) }
        state.openList(ListSource.Recent)
        assertEquals(listOf("Tetris"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
        choose(state, ContextKind.REMOVE_RECENT)
        advanceUntilIdle()
        assertEquals(emptyList(), data.recents)
    }

    @Test fun unpinning_the_last_pin_stays_on_home() = runTest {
        val state = pinnedLibrary()
        state.selectHome { it is MainRow.Pin }
        choose(state, ContextKind.UNPIN)   // the one pin
        advanceUntilIdle()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), s.tabs.map { it.category })
        assertEquals(MenuCategory.HOME, s.category)
        assertEquals(listOf<MainRow>(MainRow.AllGames), s.rows.filterNot { it is MainRow.Shelf })                  // nothing played, no pins left: a fresh Home
        assertTrue(state.selection.value.index in s.rows.indices)
    }
}
