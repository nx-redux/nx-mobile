package com.nxredux.mobile.ui

import com.nxredux.mobile.launcher.InstalledApp
import com.nxredux.mobile.cheats.db.*
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.settings.AppIconStyle
import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.storage.ToolPins
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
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
import kotlinx.coroutines.CompletableDeferred

/** The Tools tab: its tools and their pins, the cheat database page, and the app drawer. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateToolsTest : AppStateRig() {
    private fun TestScope.toolPinState(files: MemoryPrivateFiles, data: FakeUserData = FakeUserData()): AppState {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), data, cheatDb = cheatDb(FakeCheatDbPlatform(), scope),
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
    }

    @Test fun a_tool_row_pins_and_unpins_into_the_private_file_never_shortcuts() = runTest {
        val files = MemoryPrivateFiles()
        val data = FakeUserData()
        val state = toolPinState(files, data)
        state.load(); advanceUntilIdle()
        state.openTools()
        assertEquals(ToolKind.CHEAT_DB, state.screen.value.toolRows()[0].kind)
        state.onButton(NxButton.MENU)
        val menu = assertIs<Screen.Systems>(state.screen.value).menu!!
        assertEquals(listOf(ContextItem(ContextKind.PIN_TOOL, "Pin to Home")), menu.items)
        assertEquals("Cheats & Patches", menu.tool?.label)
        state.onButton(NxButton.A)                                       // Unconfined: the write and rebuild run now
        assertEquals("Pinned", state.notice.value)                      // before its auto-clear
        assertEquals(listOf("CHEAT_DB"), state.toolPins)
        assertEquals("CHEAT_DB", files.files[ToolPins.FILE])
        assertEquals(setOf(ToolPins.FILE), files.files.keys.filter { !it.endsWith(".json") }.toSet())   // no shortcuts.txt beside it
        assertEquals(emptyList(), data.pins)                                                           // and no game pin written
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)

        state.openContextMenu(1)                                         // a long press on Settings
        assertEquals(1, state.selection.value.index)
        assertEquals(listOf(ContextKind.PIN_TOOL), menuKinds(state))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals("CHEAT_DB\nSETTINGS", files.files[ToolPins.FILE])

        state.select(0)
        assertEquals(listOf(ContextKind.UNPIN_TOOL), run { state.onButton(NxButton.MENU); menuKinds(state) })
        assertEquals("Unpin from Home", assertIs<Screen.Systems>(state.screen.value).menu!!.items[0].label)
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(listOf("SETTINGS"), state.toolPins)
        assertEquals("SETTINGS", files.files[ToolPins.FILE])
        assertEquals(emptyList(), data.pins)
    }

    @Test fun tool_pins_load_from_the_private_file_and_a_bad_read_is_empty() = runTest {
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "SETTINGS\nBOGUS\nSETTINGS\n" }
        val state = toolPinState(files)
        state.load(); advanceUntilIdle()
        assertEquals(listOf("SETTINGS"), state.toolPins)
        state.openTools(); state.select(1)
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.UNPIN_TOOL), menuKinds(state))

        val broken = object : PrivateFiles {
            override suspend fun read(name: String): String? = throw IllegalStateException("unreadable")
            override suspend fun write(name: String, text: String) = throw IllegalStateException("read-only")
        }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val st = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), FakeUserData(), cheatDb = cheatDb(FakeCheatDbPlatform(), scope),
            privateFiles = broken, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        st.load(); advanceUntilIdle()
        assertEquals(emptyList(), st.toolPins)
        st.openTools()
        choose(st, ContextKind.PIN_TOOL); advanceUntilIdle()
        assertEquals(emptyList(), st.toolPins)                            // the write failed: nothing pinned
        assertEquals("Could not save the pin", st.error.value)
        assertNull(assertIs<Screen.Systems>(st.screen.value).menu)
    }

    @Test fun tools_tab_follows_the_consoles_and_lists_the_tools() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        val main = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), main.tabs.map { it.category })
        state.onConsoles()
        assertEquals(main.systems.size, state.selection.value.count)   // the Consoles tab: one row per console
        state.onButton(NxButton.R1)
        assertEquals(listOf(ToolRow(ToolKind.CHEAT_DB, "Cheats & Patches", null), ToolRow(ToolKind.SETTINGS, "NX Settings", null)), state.screen.value.toolRows())
        assertEquals(ListSelection(0, 2), state.selection.value)
        state.onButton(NxButton.R1)                                    // wraps back to Home
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun without_a_controller_the_tool_opens_nothing() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.openTools()
        assertNull(state.screen.value.toolRows()[0].secondary)
        state.openSelected()
        state.screen.value.toolRows()   // A does nothing: still on the Tools tab
    }

    @Test fun tools_page_state_follows_the_controller() = runTest {
        val fake = FakeCheatDbPlatform().apply { downloadGate = CompletableDeferred() }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = stateWithTools(fake, scope)
        state.openTools()
        state.cheatDb!!.download()
        assertIs<CheatDbState.Downloading>(state.cheatDb!!.state.value)
        fake.downloadGate!!.complete(Unit)
        assertIs<CheatDbState.Installed>(state.cheatDb!!.state.value)
        assertEquals("Cheats & Patches installed: 1 files for 1 systems", state.notice.value)
        state.onButton(NxButton.DOWN)
        assertNull(state.notice.value)   // the next button clears the pill
    }

    @Test fun cheat_db_page_actions_dispatch_to_the_controller() = runTest {
        val fake = FakeCheatDbPlatform()
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = stateWithTools(fake, scope)
        state.openTools()
        state.openSelected()                                          // Cheats & Patches
        assertEquals(Screen.CheatDb(), state.screen.value)
        assertEquals(ListSelection(0, 1), state.selection.value)   // one row: Download
        state.onButton(NxButton.A)                                    // Download
        assertIs<CheatDbState.Installed>(state.cheatDb!!.state.value)
        assertEquals(ListSelection(0, 2), state.selection.value)   // rows re-counted after the state change
        state.onButton(NxButton.DOWN)                                 // Remove
        state.onButton(NxButton.A)
        assertEquals(Screen.CheatDb(confirmRemove = true), state.screen.value)
        state.onButton(NxButton.B)
        assertEquals(Screen.CheatDb(), state.screen.value)           // B closes the confirm first
        state.onButton(NxButton.A); state.onButton(NxButton.A)        // confirm
        assertEquals(CheatDbState.NotInstalled, state.cheatDb!!.state.value)
        assertEquals("Cheats & Patches removed", state.notice.value)
        state.onButton(NxButton.B)
        state.screen.value.toolRows()
    }

    @Test fun b_while_busy_cancels_and_stays() = runTest {
        val fake = FakeCheatDbPlatform().apply { downloadGate = CompletableDeferred() }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = stateWithTools(fake, scope)
        state.openTools(); state.openSelected()
        state.onButton(NxButton.A)
        assertIs<CheatDbState.Downloading>(state.cheatDb!!.state.value)
        state.onButton(NxButton.B)
        assertEquals(CheatDbState.NotInstalled, state.cheatDb!!.state.value)
        assertEquals(Screen.CheatDb(), state.screen.value)
    }

    @Test fun a_failure_shows_the_problem_dialog() = runTest {
        val fake = FakeCheatDbPlatform().apply { downloadError = CheatDbException(CheatDbException.Kind.NETWORK) }
        val state = stateWithTools(fake, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.openTools(); state.openSelected()
        state.onButton(NxButton.A)
        assertEquals("Download failed (check Wi-Fi)", state.error.value)
        state.onButton(NxButton.B)   // dismisses the dialog only
        assertNull(state.error.value)
        assertEquals(Screen.CheatDb(), state.screen.value)
    }

    @Test fun tools_is_a_tab_and_b_from_a_tool_page_lands_back_on_it() = runTest {
        val state = pinnedLibrary()
        state.openTools()
        val tools = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.TOOLS, tools.category)
        val settingsAt = tools.rows.indexOfFirst { (it as MainRow.Tool).row.kind == ToolKind.SETTINGS }
        state.select(settingsAt); state.onButton(NxButton.A)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.TOOLS, back.category)
        assertEquals(settingsAt, state.selection.value.index)
    }

    @Test fun a_tool_app_that_fails_to_open_says_so() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B") }
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(settings, launcher = launcher)
        state.load()
        state.openTools()
        state.select(1)                                                   // Beta, after Apps
        launcher.missing = setOf("b/B")                                   // uninstalled since the menu was built
        state.onButton(NxButton.A)
        assertEquals("Could not open Beta", state.notice.value)
        assertEquals(listOf("App Drawer", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    @Test fun the_app_drawer_opens_apps_and_adds_them_to_tools() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(settings, launcher = launcher)
        state.load()
        state.openTools()
        assertEquals(listOf("App Drawer", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
        openToolApps(state)
        val drawer = assertIs<Screen.ToolApps>(state.screen.value)
        assertEquals(AppPick.TOOLS, drawer.pick)
        assertEquals(listOf(ToolAppRow("a/A", "Alpha", false), ToolAppRow("b/B", "Beta", false)), drawer.apps)
        state.select(1); state.onButton(NxButton.A)                       // A opens Beta
        assertEquals(listOf("b/B"), launcher.launched)
        assertEquals(emptyList(), settings.toolApps)
        choose(state, ContextKind.ADD_TO_TOOLS)                           // Beta first
        assertEquals("Added to Apps", state.notice.value)
        advanceUntilIdle()
        state.select(0); choose(state, ContextKind.ADD_TO_TOOLS); advanceUntilIdle()   // then Alpha
        assertEquals(listOf("b/B", "a/A"), settings.toolApps)             // in the order added
        assertEquals(listOf(true, true), assertIs<Screen.ToolApps>(state.screen.value).apps.map { it.shown })
        assertNull(assertIs<Screen.ToolApps>(state.screen.value).menu)   // the menu closed on the drawer
        state.onButton(NxButton.RIGHT)                                    // a grid: LEFT/RIGHT move
        assertEquals(1, state.selection.value.index)
        choose(state, ContextKind.REMOVE_FROM_TOOLS); advanceUntilIdle()  // Beta out again
        assertEquals(listOf("a/A"), settings.toolApps)
        state.onButton(NxButton.B)                                        // back on the Apps tile
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(ToolKind.APPS, state.screen.value.toolRows()[state.selection.value.index].kind)
        assertEquals(listOf("App Drawer", "Alpha", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    // Pin to Home from the drawer pins an app that is not in Tools; it opens from Home and unpins from the drawer again.
    @Test fun the_app_drawer_pins_an_app_on_home_without_tools() = runTest {
        val files = MemoryPrivateFiles()
        val settings = MemorySettings(ContentRef("Home"))
        val launcher = FakeLauncher(listOf(alpha, beta))
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), FakeUserData(), launcher = launcher,
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.PIN_TOOL); advanceUntilIdle()
        assertEquals(listOf("APP:b/B"), state.toolPins)
        assertEquals(listOf(ContextKind.ADD_TO_TOOLS, ContextKind.UNPIN_TOOL, ContextKind.ADD_TO_ANDROID_GAMES, ContextKind.HIDE_APP, ContextKind.APP_INFO), run { state.onButton(NxButton.MENU); menuKinds(state) })
        assertEquals("Unpin from Home", assertIs<Screen.ToolApps>(state.screen.value).menu?.items?.get(1)?.label)
        state.onButton(NxButton.B)                                        // closes the menu, not the drawer
        assertIs<Screen.ToolApps>(state.screen.value)
        state.goHome()
        state.selectHome { it is MainRow.PinnedTool }
        assertEquals(ToolRow(ToolKind.APP, "Beta", null, appId = "b/B"), assertIs<MainRow.PinnedTool>(state.screen.value.homeRows[state.selection.value.index]).row)
        state.onButton(NxButton.A)
        assertEquals(listOf("b/B"), launcher.launched)
        assertEquals(emptyList(), settings.toolApps)                      // pinned on Home only
        openToolApps(state)
        state.select(1); choose(state, ContextKind.UNPIN_TOOL); advanceUntilIdle()
        assertEquals(emptyList(), state.toolPins)
    }

    /** A drawer state with pins written to memory, so Pin to Home works. */
    private fun TestScope.pinningState(settings: MemorySettings, launcher: FakeLauncher): AppState {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), FakeUserData(), launcher = launcher,
            privateFiles = MemoryPrivateFiles(), compute = UnconfinedTestDispatcher(testScheduler)), scope)
    }

    private fun drawer(state: AppState) = assertIs<Screen.ToolApps>(state.screen.value)

    @Test fun the_drawer_adds_an_app_to_android_games_and_its_home_pin_follows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B") }
        val state = pinningState(settings, FakeLauncher(listOf(alpha, beta)))
        state.load(); advanceUntilIdle()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.PIN_TOOL); advanceUntilIdle()
        choose(state, ContextKind.ADD_TO_ANDROID_GAMES)
        assertEquals("Added to Android games", state.notice.value)
        advanceUntilIdle()
        assertNull(drawer(state).menu)
        assertEquals(listOf("b/B"), settings.androidConsoleApps)
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })     // a console app leaves the drawer
        assertEquals(emptyList(), state.toolPins)                          // its Home pin is the game's now
        assertEquals(listOf("b/B"), settings.androidPins)
        state.onButton(NxButton.B)
        assertFalse(state.screen.value.toolRows().any { it.appId == "b/B" })   // nor in Tools
    }

    @Test fun the_drawer_uninstalls_an_app_the_user_installed_and_drops_it_once_gone() = runTest {
        val launcher = FakeLauncher(listOf(alpha, beta)).apply { userInstalled = setOf("b/B") }
        val state = state(MemorySettings(ContentRef("Home")), launcher = launcher)
        state.load()
        openToolApps(state)
        state.select(0); state.onButton(NxButton.MENU)
        assertFalse(ContextKind.UNINSTALL_APP in menuKinds(state))          // a system app: App info alone
        state.onButton(NxButton.B)
        state.select(1); choose(state, ContextKind.UNINSTALL_APP)
        assertEquals(listOf("b/B"), launcher.uninstallAsks)
        assertNull(drawer(state).menu)
        assertEquals(listOf("a/A", "b/B"), drawer(state).apps.map { it.id }) // Android's confirm decides; nothing leaves yet
        launcher.apps = listOf(alpha)
        state.onPackagesChanged(); advanceUntilIdle()
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })
        assertEquals(0, state.selection.value.index)
        state.select(0); choose(state, ContextKind.APP_INFO)
        assertEquals(listOf("a/A"), launcher.appInfoAsks)
    }

    @Test fun a_drawer_menu_on_an_app_uninstalled_elsewhere_closes() = runTest {
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(MemorySettings(ContentRef("Home")), launcher = launcher)
        state.load()
        openToolApps(state)
        state.select(1); state.onButton(NxButton.MENU)
        launcher.apps = listOf(alpha)
        state.onPackagesChanged(); advanceUntilIdle()
        assertNull(drawer(state).menu)
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })
    }

    @Test fun the_drawer_hides_an_app_at_once_when_it_is_nowhere_else() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.HIDE_APP)
        assertEquals("Hidden", state.notice.value)
        assertNull(drawer(state).menu)
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })
        assertEquals(listOf("b/B"), settings.hiddenApps)
        assertEquals(0, state.selection.value.index)
    }

    @Test fun hiding_an_app_in_tools_and_home_asks_first() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B") }
        val state = pinningState(settings, FakeLauncher(listOf(alpha, beta)))
        state.load(); advanceUntilIdle()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.PIN_TOOL); advanceUntilIdle()
        assertEquals(listOf("APP:b/B"), state.toolPins)
        choose(state, ContextKind.HIDE_APP)
        assertEquals(MenuPrompt.HideApp("b/B", "Beta", inTools = true, pinned = true), drawer(state).menu?.prompt)
        state.onButton(NxButton.B); advanceUntilIdle()                    // Cancel: nothing changes
        assertNull(drawer(state).menu)
        assertEquals(listOf("b/B"), settings.toolApps)
        assertEquals(emptyList(), settings.hiddenApps)
        choose(state, ContextKind.HIDE_APP)
        val confirm = state.dialogFocus.opened(check = true)             // the confirm shows, as NxDialog registers it
        state.onButton(NxButton.X)                                        // ticks Don't show this again
        assertEquals(true, (drawer(state).menu?.prompt as MenuPrompt.HideApp).dontAsk)
        state.onButton(NxButton.A)
        state.dialogFocus.closed(confirm)
        assertEquals("Hidden, and taken out of Apps and Home", state.notice.value)
        advanceUntilIdle()
        assertEquals(emptyList(), settings.toolApps)
        assertEquals(emptyList(), state.toolPins)
        assertEquals(listOf("b/B"), settings.hiddenApps)
        assertTrue(settings.hideAppConfirmOff)
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })
    }

    @Test fun dont_show_again_skips_the_confirm() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B"); hideAppConfirmOff = true }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.HIDE_APP)
        assertEquals("Hidden, and taken out of Apps", state.notice.value)
        assertNull(drawer(state).menu)
        assertEquals(emptyList(), settings.toolApps)
        assertEquals(listOf("b/B"), settings.hiddenApps)
    }

    @Test fun cancel_does_not_save_dont_show_again() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B") }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.HIDE_APP)
        state.onButton(NxButton.X); state.onButton(NxButton.B); advanceUntilIdle()
        assertFalse(settings.hideAppConfirmOff)
        assertEquals(listOf("b/B"), settings.toolApps)
    }

    @Test fun x_shows_hidden_apps_faded_and_unhide_brings_them_back() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { hiddenApps = listOf("b/B") }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })
        state.onButton(NxButton.X)
        assertTrue(drawer(state).showHidden)
        assertEquals(listOf(ToolAppRow("a/A", "Alpha", false), ToolAppRow("b/B", "Beta", false, hidden = true)), drawer(state).apps)
        state.select(1); state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.UNHIDE_APP, ContextKind.APP_INFO), menuKinds(state))
        state.onButton(NxButton.A)
        assertEquals("Unhidden", state.notice.value)
        assertEquals(emptyList(), settings.hiddenApps)
        assertEquals(listOf(ToolAppRow("a/A", "Alpha", false), ToolAppRow("b/B", "Beta", false)), drawer(state).apps)
        assertFalse(drawer(state).showHidden)                             // the last hidden app is back: nothing left to show
        settings.hiddenApps = listOf("a/A")
        state.onButton(NxButton.B)                                        // leave and reopen: Show hidden is off again
        openToolApps(state)
        assertFalse(drawer(state).showHidden)
        assertEquals(listOf("b/B"), drawer(state).apps.map { it.id })
    }

    @Test fun hiding_with_show_hidden_on_keeps_the_app_faded() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        state.onButton(NxButton.X)
        state.select(1); choose(state, ContextKind.HIDE_APP); advanceUntilIdle()
        assertEquals(listOf(false, true), drawer(state).apps.map { it.hidden })
        assertEquals(1, state.selection.value.index)
    }

    @Test fun hiding_the_last_app_leaves_an_empty_drawer() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, launcher = FakeLauncher(listOf(alpha)))
        state.load()
        openToolApps(state)
        assertFalse(drawer(state).hasHidden)
        choose(state, ContextKind.HIDE_APP); advanceUntilIdle()
        assertEquals(emptyList(), drawer(state).apps)
        assertTrue(drawer(state).hasHidden)                               // the empty drawer offers X, not "nothing installed"
        state.onButton(NxButton.X)
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })
        state.onButton(NxButton.X)
        state.onButton(NxButton.B)
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun y_switches_the_app_icon_style() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { appIconStyle = AppIconStyle.MINIMAL }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        assertEquals(AppIconStyle.MINIMAL, drawer(state).iconStyle)
        state.onButton(NxButton.Y)
        assertEquals(AppIconStyle.ORIGINAL, settings.appIconStyle)
        assertEquals(AppIconStyle.ORIGINAL, drawer(state).iconStyle)
        assertEquals("App icons: Original", state.notice.value)
        state.onButton(NxButton.Y)
        assertEquals(AppIconStyle.MINIMAL, settings.appIconStyle)
        assertEquals("App icons: Minimal", state.notice.value)
    }

    // An app tile in Tools offers Remove from Apps beside Pin; a built-in tool does not.
    @Test fun an_app_tool_can_leave_tools_from_its_own_menu() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A") }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        state.openTools()
        state.select(2); state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.PIN_TOOL), menuKinds(state))     // Cheats & Patches: All Apps, Alpha, Cheats & Patches
        state.onButton(NxButton.B)
        state.select(1); choose(state, ContextKind.REMOVE_FROM_TOOLS); advanceUntilIdle()   // Alpha
        assertEquals(emptyList(), settings.toolApps)
        assertEquals(listOf("App Drawer", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    @Test fun no_launcher_no_apps_tool() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openTools()
        assertEquals(listOf("Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    @Test fun tool_apps_picker_moves_as_a_grid() = runTest {
        val apps = (0 until 7).map { InstalledApp("p$it/A", "App $it") }
        val launcher = FakeLauncher(apps)
        val state = state(MemorySettings(ContentRef("Home")), launcher = launcher)
        state.load()
        openToolApps(state)
        assertIs<Screen.ToolApps>(state.screen.value)
        state.onToolAppsLayout(3)                                          // rows 0 1 2 / 3 4 5 / 6
        fun press(b: NxButton) { state.onButton(b) }
        press(NxButton.RIGHT); assertEquals(1, state.selection.value.index)
        press(NxButton.DOWN); assertEquals(4, state.selection.value.index)
        press(NxButton.DOWN); assertEquals(6, state.selection.value.index) // the last row is short: its last tile
        press(NxButton.DOWN); assertEquals(0, state.selection.value.index) // wraps to the top, in 6's column
        press(NxButton.UP); assertEquals(6, state.selection.value.index)   // and back up to the bottom
        press(NxButton.RIGHT); assertEquals(6, state.selection.value.index) // the last tile: RIGHT stops
        press(NxButton.LEFT); assertEquals(5, state.selection.value.index)
        press(NxButton.A)
        assertEquals(listOf("p5/A"), launcher.launched)                    // A opens the selected tile's app
        state.select(0); press(NxButton.LEFT); assertEquals(0, state.selection.value.index)   // the first tile: LEFT stops
    }

    // Icons stay cached after the drawer closes, so reopening it loads none again; an app uninstalled meanwhile loses its icon.
    @Test fun the_drawer_keeps_app_icons_until_an_app_is_uninstalled() = runTest {
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(MemorySettings(ContentRef("Home")), launcher = launcher)
        state.load()
        val icons = assertNotNull(state.appIcons)
        openToolApps(state)
        icons.load("a/A"); icons.load("b/B")                              // the drawer's tiles
        state.onButton(NxButton.B)
        openToolApps(state)
        icons.load("a/A"); icons.load("b/B")
        assertEquals(listOf("a/A", "b/B"), launcher.iconAsks)             // reopened: both from the cache
        state.goHome()
        launcher.apps = listOf(beta)                                       // Alpha uninstalled
        openToolApps(state)
        assertNull(icons.cached("a/A")); icons.load("b/B")
        assertEquals(listOf("a/A", "b/B"), launcher.iconAsks)
    }

    // Before the grid lays out (no column count yet) it steps as one column: UP/DOWN and LEFT/RIGHT go one tile.
    @Test fun tool_apps_picker_steps_singly_before_layout() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        state.onButton(NxButton.DOWN); assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.LEFT); assertEquals(0, state.selection.value.index)
    }

    @Test fun tool_apps_picker_is_the_tools_pick() = runTest {
        val state = state(androidSettings(), launcher = FakeLauncher(listOf(gAlpha, gBeta)))
        state.load()
        openToolApps(state)
        assertEquals(AppPick.TOOLS, assertIs<Screen.ToolApps>(state.screen.value).pick)
        assertEquals("App Drawer", toolAppsTitle(AppPick.TOOLS)); assertEquals("Android games", toolAppsTitle(AppPick.GAMES))
        assertEquals(listOf(false, false), assertIs<Screen.ToolApps>(state.screen.value).apps.map { it.shown })   // detected games are not Tools apps
    }

    // Added Beta first, then Alpha: they sort by name after All Apps and before the other tools.
    @Test fun tool_apps_sort_by_name_before_the_tools_and_launch() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B", "a/A") }
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(settings, launcher = launcher)
        state.load()
        state.openTools()
        val tools = state.screen.value.toolRows()
        assertEquals(listOf("App Drawer", "Alpha", "Beta", "Cheats & Patches", "NX Settings"), tools.map { it.label })
        assertEquals(ToolRow(ToolKind.APP, "Beta", null, appId = "b/B"), tools[2])
        state.select(2); state.onButton(NxButton.A)
        assertEquals(listOf("b/B"), launcher.launched)
    }

    @Test fun uninstalled_tool_app_is_skipped_but_kept() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A", "b/B") }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)).apply { missing = setOf("a/A") })
        state.load()
        state.openTools()
        assertEquals(listOf("App Drawer", "Beta", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
        assertEquals(listOf("a/A", "b/B"), settings.toolApps)
    }

    @Test fun an_app_pins_on_home_by_its_id() = runTest {
        val files = MemoryPrivateFiles()
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A", "b/B") }
        val launcher = FakeLauncher(listOf(alpha, beta))
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), FakeUserData(), launcher = launcher,
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        state.openTools()
        state.select(2)                                                    // Beta: Alpha, Apps, Beta, Cheats & Patches, Settings
        choose(state, ContextKind.PIN_TOOL); advanceUntilIdle()
        assertEquals(listOf("APP:b/B"), state.toolPins)
        assertEquals("APP:b/B", files.files[ToolPins.FILE])
        state.goHome()
        state.selectHome { it is MainRow.PinnedTool }
        assertEquals(ToolRow(ToolKind.APP, "Beta", null, appId = "b/B"), assertIs<MainRow.PinnedTool>(state.screen.value.homeRows[state.selection.value.index]).row)
        state.onButton(NxButton.A)
        assertEquals(listOf("b/B"), launcher.launched)
        launcher.missing = setOf("b/B")                                   // uninstalled: the pin hides, the file keeps it
        state.onForeground(); advanceUntilIdle()
        assertTrue(state.screen.value.homeRows.none { it is MainRow.PinnedTool })
        assertEquals("APP:b/B", files.files[ToolPins.FILE])
    }
}
