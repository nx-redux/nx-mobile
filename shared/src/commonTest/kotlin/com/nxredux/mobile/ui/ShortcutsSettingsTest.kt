package com.nxredux.mobile.ui

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.options.TurboOptions
import com.nxredux.mobile.options.TurboValues
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.shortcuts.KeyCodes
import com.nxredux.mobile.shortcuts.ShortcutAction
import com.nxredux.mobile.shortcuts.ShortcutBinding
import com.nxredux.mobile.shortcuts.ShortcutSet
import com.nxredux.mobile.shortcuts.Shortcuts
import com.nxredux.mobile.shortcuts.TouchSlot
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings -> Controls -> Shortcuts in a real [AppState]: the rows, press to bind on raw key codes, saving on close. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShortcutsSettingsTest {
    private class Settings : FakeAppSettings(ContentRef("Home"), androidGamesAsked = true) {
        override var onboardingDone: Boolean? = true
        override var saveOnQuit = true
        override var onboardingStep: String? = null
        override var shortcuts = ""
        override var turbo = ""
    }

    private val source = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Super Nintendo (SFC)"),
            "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario Kart (USA).sfc"),
        ),
    )

    private fun TestScope.state(settings: Settings = Settings()): AppState {
        val state = AppState(
            AppDeps(settings, source, NoopRunner, NoopFolderPicker, compute = UnconfinedTestDispatcher(testScheduler)),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load(); runCurrent()
        return state
    }

    private fun AppState.page() = assertIs<Screen.Settings>(screen.value)
    private fun AppState.row(label: String) = page().rows.first { it.label == label }

    /** Settings -> Controls -> Shortcuts, by its row. */
    private fun AppState.openShortcuts() {
        openSettings(SettingsSection.CONTROLS)
        select(page().rows.indexOfFirst { it.kind == SettingsKind.SHORTCUTS }); openSelected()
        assertEquals(SettingsSection.SHORTCUTS, page().section)
    }

    /** A on [action]'s bind row: capture starts. */
    private fun AppState.bind(action: ShortcutAction) {
        select(page().rows.indexOfFirst { it.label == action.label }); onButton(NxButton.A)
        assertEquals(action, capturingShortcut.value)
    }

    private fun AppState.press(vararg codes: Int) { for (c in codes) assertTrue(captureKey(c, true)); for (c in codes.reversed()) captureKey(c, false) }

    @Test fun controlsHasShortcutsRow() = runTest {
        val s = state()
        s.openSettings(SettingsSection.CONTROLS)
        val labels = s.page().rows.map { it.label }
        assertEquals(labels.indexOf("Game rumble") + 1, labels.indexOf("Shortcuts"))
        assertEquals(SettingsKind.SHORTCUTS, s.row("Shortcuts").kind)
    }

    @Test fun pageRows() = runTest {
        val s = state()
        s.openShortcuts()
        val rows = s.page().rows
        val binds = rows.filter { it.kind == SettingsKind.SHORTCUT_BIND }
        assertEquals(ShortcutAction.entries.filter { !it.firesTurbo }.map { it.label }, binds.map { it.label })
        assertTrue(binds.all { it.secondary == "None" })
        val touch = rows.filter { it.kind == SettingsKind.SHORTCUT_TOUCH }
        assertEquals(listOf("Touch button 1", "Touch button 2", "Touch button 3", "Touch button 4"), touch.map { it.label })
        assertTrue(touch.all { it.secondary == "None" })
        assertEquals(SettingsRow(SettingsKind.RESET_DEFAULTS, "Clear all"), rows.last())
        assertEquals(binds + touch + rows.last(), rows)
    }

    @Test fun save_and_quit_is_named_quit_when_save_on_quit_is_off() = runTest {
        val s = state(Settings().apply { saveOnQuit = false })
        s.openShortcuts()
        val binds = s.page().rows.filter { it.kind == SettingsKind.SHORTCUT_BIND }
        assertEquals("Quit", binds.first { it.shortcut == ShortcutAction.SAVE_AND_QUIT }.label)
        assertEquals(ShortcutAction.entries.filter { it != ShortcutAction.SAVE_AND_QUIT && !it.firesTurbo }.map { it.label },
            binds.filter { it.shortcut != ShortcutAction.SAVE_AND_QUIT }.map { it.label })
    }

    @Test fun captureSingle() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF)
        assertEquals("Press a button…", s.row("Toggle FF").secondary)
        assertTrue(s.captureKey(103, true))
        assertNull(s.capturingShortcut.value)
        assertEquals("R1", s.row("Toggle FF").secondary)
    }

    @Test fun captureCombo() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF)
        s.captureKey(110, true); s.captureKey(103, true)
        assertEquals("MENU+R1", s.row("Toggle FF").secondary)
    }

    @Test fun extraButtonBinds() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.RESET)
        s.press(KeyCodes.BUTTON_1)
        assertEquals("Button 1", s.row(ShortcutAction.RESET.label).secondary)
    }

    // MENU pressed and released alone binds nothing, keeps waiting, and opens nothing (its keys are swallowed).
    @Test fun menuAloneNotBound() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF)
        s.press(KeyCodes.BUTTON_MODE)
        assertEquals(ShortcutAction.TOGGLE_FF, s.capturingShortcut.value)
        assertEquals("Press a button…", s.row("Toggle FF").secondary)
        assertNull(s.screen.value.contextMenu)
        // MENU+R1 binds; MENU's release afterwards is still swallowed, not a press for the menu.
        s.captureKey(KeyCodes.BUTTON_MODE, true); s.captureKey(KeyCodes.BUTTON_R1, true)
        assertTrue(s.captureKey(KeyCodes.BUTTON_MODE, false))
        assertFalse(s.captureKey(KeyCodes.BUTTON_MODE, true))   // released: the next MENU is the menu's again
    }

    @Test fun selectAndStartRefused() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF)
        s.captureKey(KeyCodes.BUTTON_SELECT, true)
        assertNull(s.capturingShortcut.value)
        assertEquals("None", s.row("Toggle FF").secondary)
        assertEquals("SELECT and START stay the game's", s.notice.value)
        s.captureKey(KeyCodes.BUTTON_SELECT, false)
        s.bind(ShortcutAction.TOGGLE_FF)
        s.captureKey(KeyCodes.BUTTON_MODE, true); s.captureKey(KeyCodes.BUTTON_START, true)
        assertEquals("None", s.row("Toggle FF").secondary)
        assertEquals("SELECT and START stay the game's", s.notice.value)
    }

    @Test fun duplicateMoves() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF); s.press(KeyCodes.BUTTON_R1)
        s.bind(ShortcutAction.HOLD_FF); s.press(KeyCodes.BUTTON_R1)
        assertEquals("None", s.row("Toggle FF").secondary)
        assertEquals("R1", s.row("Hold FF").secondary)
    }

    @Test fun cancel() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF); s.press(KeyCodes.BUTTON_R1)
        s.bind(ShortcutAction.TOGGLE_FF)
        s.onButton(NxButton.B)                                  // a touch B or the on-screen pad's
        assertNull(s.capturingShortcut.value)
        assertEquals("R1", s.row("Toggle FF").secondary)
        assertEquals(SettingsSection.SHORTCUTS, s.page().section)   // B cancelled, it did not leave the page
        s.bind(ShortcutAction.TOGGLE_FF)
        s.press(KeyCodes.BUTTON_B)                              // a controller's B
        assertEquals("R1", s.row("Toggle FF").secondary)
        s.bind(ShortcutAction.TOGGLE_FF)
        assertTrue(s.back())                                    // Android's Back
        assertNull(s.capturingShortcut.value)
        assertEquals(SettingsSection.SHORTCUTS, s.page().section)
    }

    @Test fun otherButtonsWaitWhileCapturing() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF)
        val sel = s.selection.value
        s.onButton(NxButton.DOWN); s.onButton(NxButton.MENU)
        assertEquals(sel, s.selection.value)
        assertEquals(ShortcutAction.TOGGLE_FF, s.capturingShortcut.value)
    }

    @Test fun clearWithX() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF); s.press(KeyCodes.BUTTON_R1)
        s.onButton(NxButton.X)
        assertEquals("None", s.row("Toggle FF").secondary)
    }

    @Test fun touchCycles() = runTest {
        val s = state()
        s.openShortcuts()
        s.select(s.page().rows.indexOfFirst { it.label == "Touch button 1" })
        s.padStep(NxButton.RIGHT)
        assertEquals("Toggle FF", s.row("Touch button 1").secondary)
        s.padStep(NxButton.RIGHT)
        assertEquals("Hold FF", s.row("Touch button 1").secondary)
        s.padStep(NxButton.LEFT); s.padStep(NxButton.LEFT)   // its picker: None too
        assertEquals("None", s.row("Touch button 1").secondary)
        // Every action a touch button can do: Save & Quit is a controller's only.
        assertEquals(listOf("None") + ShortcutAction.entries.filter { it.touch }.map { it.label }, s.page().choices[s.selection.value.index]?.labels)
        assertFalse("Save & Quit" in s.page().choices[s.selection.value.index]!!.labels)
    }

    @Test fun the_game_switcher_is_offered_by_every_core_to_a_button_and_a_touch_button() = runTest {
        assertTrue(ShortcutAction.GAME_SWITCHER.offered(canRewind = false, canMic = false, canSaveStates = false))
        val s = state()
        s.openShortcuts()
        assertEquals(ShortcutAction.GAME_SWITCHER, s.row("Game Switcher").shortcut)
        assertTrue("Game Switcher" in s.page().choices[s.page().rows.indexOfFirst { it.label == "Touch button 1" }]!!.labels)
    }

    @Test fun micRowNotesDsOnlyAndTouchSkipsIt() = runTest {
        val s = state()
        s.openShortcuts()
        assertEquals("DS / 3DS only", s.row("Toggle mic").note)
        assertNull(s.row("Reset Game").note)
        s.select(s.page().rows.indexOfFirst { it.label == "Touch button 1" })
        val labels = s.page().choices[s.selection.value.index]?.labels
        assertEquals(listOf("None") + ShortcutAction.entries.filter { it.touch }.map { it.label }, labels)
        assertFalse("Toggle mic" in labels!!)
        repeat(ShortcutAction.entries.size + 1) { s.padStep(NxButton.RIGHT); assertTrue(s.row("Touch button 1").secondary != "Toggle mic") }
        s.bind(ShortcutAction.TOGGLE_MIC)
        assertTrue(s.row("Toggle mic").note != "DS / 3DS only")   // waiting keeps its own note
    }

    @Test fun clearAllEmptiesThePage() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF); s.press(KeyCodes.BUTTON_R1)
        s.select(s.page().rows.indexOfFirst { it.label == "Touch button 2" }); s.onButton(NxButton.RIGHT)
        s.select(s.page().rows.lastIndex); s.openSelected()
        assertTrue(s.page().confirmReset)                       // Clear all asks first
        s.onButton(NxButton.A)
        assertTrue(s.page().rows.filter { it.kind != SettingsKind.RESET_DEFAULTS }.all { it.secondary == "None" })
    }

    @Test fun savedOnClose() = runTest {
        val settings = Settings()
        val s = state(settings)
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF); s.captureKey(110, true); s.captureKey(103, true)
        s.select(s.page().rows.indexOfFirst { it.label == "Touch button 2" }); s.padStep(NxButton.RIGHT)
        assertEquals("", settings.shortcuts)                    // not per change
        s.onButton(NxButton.B)
        assertEquals(SettingsSection.CONTROLS, s.page().section)
        assertEquals(
            ShortcutSet(mapOf(ShortcutAction.TOGGLE_FF to ShortcutBinding(110, 103)), mapOf(TouchSlot.TWO to ShortcutAction.TOGGLE_FF)),
            Shortcuts.decodeBase(settings.shortcuts),
        )
        s.openShortcuts()                                       // and read back
        assertEquals("MENU+R1", s.row("Toggle FF").secondary)
    }

    @Test fun storedBindingsShow() = runTest {
        val settings = Settings().apply { shortcuts = "hold_rewind=110+99;toggle_ff=109+99;touch_1=reset" }
        val s = state(settings)
        s.openShortcuts()
        assertEquals("MENU+X", s.row("Hold Rewind").secondary)
        assertEquals("None", s.row("Toggle FF").secondary)   // a SELECT combo from before MENU became the only modifier
        assertEquals("Reset Game", s.row("Touch button 1").secondary)
    }

    @Test fun capturingHints() = runTest {
        val s = state()
        s.openShortcuts()
        val i = s.page().rows.indexOfFirst { it.label == "Toggle FF" }
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Bind"), Hint(NxButton.X, "Clear")), settingsHints(s.page().rows, i))
        s.bind(ShortcutAction.TOGGLE_FF)
        assertEquals(listOf(Hint(NxButton.B, "Cancel")), settingsHints(s.page().rows, i))
        assertEquals("Hold MENU for a combo", settingsInfo(s.row("Toggle FF")).line)
    }

    // Every pad skin carries all four touch buttons: under its screen on a skin, as pills over a full-screen game.
    @Test fun touchButtonHelpNamesWhereTheyShow() = runTest {
        val s = state()
        s.openShortcuts()
        assertEquals(
            "The action of a touch button on the on-screen pad. None, the default, leaves it off the pad. Hold actions work " +
                "while your finger stays on it, toggles flip on each tap. All four sit in the row under the pad skin's " +
                "screen (Adjust buttons in the in-game Controls moves them); over a full-screen game they show as " +
                "see-through pills.",
            settingsInfo(s.row("Touch button 1")).detail,
        )
    }

    // Touch only: the on-screen pad binds nothing, so the bind rows give way to a line pointing at the touch buttons.
    @Test fun touchOnlyHidesTheBindRows() = runTest {
        val settings = Settings().apply { shortcuts = Shortcuts.encodeBase(ShortcutSet(mapOf(ShortcutAction.TOGGLE_FF to ShortcutBinding(null, KeyCodes.BUTTON_R1)), emptyMap())) }
        val s = state(settings)
        s.onControllerConnected(false)
        s.openShortcuts()
        val rows = s.page().rows
        assertEquals(listOf(SettingsRow(SettingsKind.TEXT, SHORTCUTS_NO_CONTROLLER)), rows.filter { it.kind == SettingsKind.TEXT })
        assertTrue(rows.none { it.kind == SettingsKind.SHORTCUT_BIND })
        assertEquals(listOf("Touch button 1", "Touch button 2", "Touch button 3", "Touch button 4", "Clear all"), rows.filter { it.selectable }.map { it.label })
        assertEquals("Touch button 1", s.page().rows[s.selection.value.index].label)   // never on the line
        s.onControllerConnected(true)   // the binding was kept
        assertEquals("R1", s.row("Toggle FF").secondary)
    }

    // A controller hides the on-screen pad: Appearance drops the pad's rows while one is connected, live.
    @Test fun aControllerHidesThePadRowsInAppearance() = runTest {
        val s = state(Settings().apply { padSkin = true })
        val padRows = listOf("Pad skin", "Pad theme", "Button layout")
        s.onControllerConnected(false)
        s.openSettings(SettingsSection.APPEARANCE)
        assertTrue(s.page().rows.map { it.label }.containsAll(padRows))
        s.onControllerConnected(true)
        assertTrue(s.page().rows.none { it.label in padRows })
        assertEquals("Accent", s.page().rows[s.selection.value.index].label)
        s.onControllerConnected(false)
        assertTrue(s.page().rows.map { it.label }.containsAll(padRows))
    }

    @Test fun losingTheControllerEndsACapture() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF)
        s.onControllerConnected(false)
        assertNull(s.capturingShortcut.value)
        assertFalse(s.captureKey(KeyCodes.BUTTON_R1, true))   // no wait takes the key
        s.onControllerConnected(true)
        assertEquals("None", s.row("Toggle FF").secondary)
    }

    @Test fun tappingAnotherRowEndsACapture() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF)
        s.select(s.page().rows.indexOfFirst { it.label == "Touch button 1" })
        assertNull(s.capturingShortcut.value)
        assertEquals("None", s.row("Toggle FF").secondary)
    }

    // Home (the launcher's Home press) leaves the page however it is reached: the wait ends, the draft is written, and
    // the controller's keys reach the menu again.
    @Test fun homeDuringACaptureEndsItAndSaves() = runTest {
        val settings = Settings()
        val s = state(settings)
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF); s.press(KeyCodes.BUTTON_R1)
        s.bind(ShortcutAction.HOLD_FF)
        s.goHome()
        assertIs<Screen.Systems>(s.screen.value)
        assertNull(s.capturingShortcut.value)
        assertEquals(mapOf(ShortcutAction.TOGGLE_FF to ShortcutBinding(null, KeyCodes.BUTTON_R1)), Shortcuts.decodeBase(settings.shortcuts).bindings)
        assertFalse(s.captureKey(KeyCodes.BUTTON_MODE, true))
        val tab = assertIs<Screen.Systems>(s.screen.value).category
        s.onButton(NxButton.R1)                                 // the menu takes the pad again: R1 switches tabs
        assertTrue(s.screen.value.menuTab != tab)
    }

    @Test fun leavingThePageEndsACapture() = runTest {
        val s = state()
        s.openShortcuts()
        s.bind(ShortcutAction.TOGGLE_FF)
        s.openSettings(SettingsSection.APPEARANCE)              // a two-pane category tap, say
        assertNull(s.capturingShortcut.value)
        assertFalse(s.captureKey(KeyCodes.BUTTON_R1, true))
    }

    // ------------------------------------------------------------------ Controls -> Turbo

    /** Settings -> Controls -> Turbo, by its row. */
    private fun AppState.openTurbo() {
        openSettings(SettingsSection.CONTROLS)
        select(page().rows.indexOfFirst { it.kind == SettingsKind.TURBO }); openSelected()
        assertEquals(SettingsSection.TURBO, page().section)
    }

    private val toggleTurbo = ShortcutAction.entries.filter { it.turbo != null }.map { it.label }

    @Test fun controlsHasTurboAfterShortcuts() = runTest {
        val s = state()
        s.openSettings(SettingsSection.CONTROLS)
        val labels = s.page().rows.map { it.label }
        assertEquals(labels.indexOf("Shortcuts") + 1, labels.indexOf("Turbo"))
        assertEquals(SettingsKind.TURBO, s.row("Turbo").kind)
    }

    @Test fun turboPageRows() = runTest {
        val s = state()
        s.openTurbo()
        assertEquals(listOf("Hold Turbo", "Hold Turbo Button", "Turbo Period", "Turbo Duty Cycle") + toggleTurbo + RESET_DEFAULTS_LABEL, s.page().rows.map { it.label })
        assertEquals(listOf("B", "4 frames", "Half Period"), s.page().rows.filter { it.kind == SettingsKind.TURBO_VALUE }.map { it.secondary })
        assertTrue(s.page().rows.filter { it.kind == SettingsKind.SHORTCUT_BIND }.all { it.secondary == "None" })
    }

    @Test fun turboValueWrittenAtOnce() = runTest {
        val settings = Settings()
        val s = state(settings)
        s.openTurbo()
        s.select(s.page().rows.indexOfFirst { it.label == "Turbo Period" }); s.padStep(NxButton.RIGHT)
        assertEquals(TurboValues(mapOf(TurboOptions.PERIOD to "5")), TurboValues.decode(settings.turbo))
        assertEquals("5 frames", s.row("Turbo Period").secondary)
    }

    @Test fun turboBindingSavedOnClose() = runTest {
        val settings = Settings()
        val s = state(settings)
        s.openTurbo()
        s.bind(ShortcutAction.HOLD_TURBO); s.press(KeyCodes.BUTTON_R2)
        assertEquals("R2", s.row("Hold Turbo").secondary)
        s.onButton(NxButton.B)
        assertEquals(mapOf(ShortcutAction.HOLD_TURBO to ShortcutBinding(null, KeyCodes.BUTTON_R2)), Shortcuts.decodeBase(settings.shortcuts).bindings)
    }

    // Each page's reset puts back only what it lists: Shortcuts' Clear all keeps the turbo bindings, Turbo's Reset the others.
    @Test fun eachResetKeepsTheOtherPage() = runTest {
        val r1 = ShortcutBinding(null, KeyCodes.BUTTON_R1)
        val r2 = ShortcutBinding(null, KeyCodes.BUTTON_R2)
        val settings = Settings().apply {
            shortcuts = Shortcuts.encodeBase(ShortcutSet(mapOf(ShortcutAction.TOGGLE_FF to r1, ShortcutAction.HOLD_TURBO to r2), emptyMap()))
            turbo = TurboValues.encode(TurboValues(mapOf(TurboOptions.PERIOD to "6")))
        }
        val s = state(settings)
        s.openShortcuts()
        s.select(s.page().rows.lastIndex); s.openSelected(); s.onButton(NxButton.A)
        s.onButton(NxButton.B)
        assertEquals(mapOf(ShortcutAction.HOLD_TURBO to r2), Shortcuts.decodeBase(settings.shortcuts).bindings)
        settings.shortcuts = Shortcuts.encodeBase(ShortcutSet(mapOf(ShortcutAction.TOGGLE_FF to r1, ShortcutAction.HOLD_TURBO to r2), emptyMap()))
        s.openTurbo()
        s.select(s.page().rows.lastIndex); s.openSelected()
        assertTrue(s.page().confirmReset)                       // Reset asks first
        s.onButton(NxButton.A)
        assertEquals("", settings.turbo)
        s.onButton(NxButton.B)
        assertEquals(mapOf(ShortcutAction.TOGGLE_FF to r1), Shortcuts.decodeBase(settings.shortcuts).bindings)
    }

    @Test fun turboTouchOnlyKeepsTheValues() = runTest {
        val s = state()
        s.onControllerConnected(false)
        s.openTurbo()
        assertEquals(listOf("Hold Turbo Button", "Turbo Period", "Turbo Duty Cycle", RESET_DEFAULTS_LABEL), s.page().rows.filter { it.selectable }.map { it.label })
        assertEquals(TURBO_NO_CONTROLLER, s.page().rows.first().label)
    }
}
