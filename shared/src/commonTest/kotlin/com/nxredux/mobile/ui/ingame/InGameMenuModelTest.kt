package com.nxredux.mobile.ui.ingame

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.achievements.RaSortOrder
import com.nxredux.mobile.cheats.CheatEntry
import com.nxredux.mobile.cheats.DolphinPatches
import com.nxredux.mobile.cheats.Ps2PatchGroup
import com.nxredux.mobile.cheats.Ps2PatchSet
import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.options.AudioOptions
import com.nxredux.mobile.options.BottomScreenOptions
import com.nxredux.mobile.options.ConsoleSettings
import com.nxredux.mobile.options.CoreOption
import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.options.NdsView
import com.nxredux.mobile.options.OptionGroup
import com.nxredux.mobile.options.ShaderBrowse
import com.nxredux.mobile.options.ShaderOptions
import com.nxredux.mobile.options.SpeedOptions
import com.nxredux.mobile.options.TurboOptions
import com.nxredux.mobile.options.TurboValues
import com.nxredux.mobile.options.WiiOptions
import com.nxredux.mobile.runner.ButtonMap
import com.nxredux.mobile.runner.MapKey
import com.nxredux.mobile.runner.WiiController
import com.nxredux.mobile.shortcuts.ConsoleHotkeys
import com.nxredux.mobile.shortcuts.KeyCodes
import com.nxredux.mobile.shortcuts.ShortcutAction
import com.nxredux.mobile.shortcuts.ShortcutBinding
import com.nxredux.mobile.shortcuts.ShortcutOverrides
import com.nxredux.mobile.shortcuts.ShortcutSet
import com.nxredux.mobile.shortcuts.TouchSlot
import com.nxredux.mobile.ui.SHORTCUTS_NO_CONTROLLER
import com.nxredux.mobile.ui.TURBO_NO_CONTROLLER
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.NX_EDIT_HINTS
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.components.fullInfo
import com.nxredux.mobile.ui.components.hasMoreInfo
import com.nxredux.mobile.ui.components.nxSettingControl
import com.nxredux.mobile.ui.components.nxSwitchOnIndex
import com.nxredux.mobile.ui.pad.InputRouter
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.pad.PadEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InGameMenuModelTest {
    /**
     * A console with no rows of its own: the speed and audio rows every tag has are locked here (a locked row is hidden,
     * and a group with none left is not offered).
     */
    private val plainTag = "GBA"   // a console with the shared rows only (N64 has Graphics API too)
    private val plainLocked = (SpeedOptions.table + AudioOptions.rows).map { it.key }.toSet()

    private fun plain(m: InGameMenuModel) = m.apply { setFrontend(FrontendOptions.defaults(plainTag), emptyList(), plainLocked, plainTag) }

    private fun model() = plain(InGameMenuModel("Tetris", slotCount = 8, initialSlot = 2))

    /** The Options page of [plain]'s console: its Gameplay and Audio rows locked, so only Display and Controls (Pad Opacity). */
    private val PLAIN_OPTIONS = listOf("Display", "Controls", "Emulator", "Save Changes")
    /** The Options page with every group. */
    private val FULL_OPTIONS = listOf("Display", "Controls", "Gameplay", "Audio", "Emulator", "Save Changes")
    private val DISPLAY = PageKind.Settings(OptionGroup.DISPLAY)

    private val palette = CoreOption("pal", "a", label = "Palette", info = "Colors.", category = "video",
        categoryLabel = "Video", categoryInfo = "Display settings.", values = listOf("a", "b"), valueLabels = listOf("A", "B"))
    private val speed = CoreOption("spd", "1", label = "Speed", values = listOf("1", "2"), valueLabels = listOf("1x", "2x"))
    private val hidden = CoreOption("res", "x", label = "Resolution (restart)", values = listOf("x", "y"))

    /** The Options page's row [label]. */
    private fun InGameMenuModel.optionsRow(label: String): Int =
        state.page.rows.indexOfFirst { it.label == label }.also { check(it >= 0) { "no $label row" } }

    private fun InGameMenuModel.openCoreOptions(): InGameMenuModel {
        repeat(4) { press(NxButton.DOWN) }   // Options
        press(NxButton.A)                                                  // -> Options page
        select(optionsRow("Emulator"))
        assertEquals(MenuEffect.OpenCoreOptions, press(NxButton.A))        // Emulator (the host loads)
        showCoreOptions(listOf(palette, speed, hidden), locked = emptySet())
        return this
    }

    @Test fun root_page_lists_the_menu_and_starts_at_the_given_slot() {
        val m = model()
        assertEquals("Tetris", m.state.page.title)
        assertEquals(listOf("Continue", "Save", "Load", "Reset", "Options", "Quit"), m.state.page.rows.map { it.label })
        assertEquals(2, m.state.slotIndex)
    }

    // The skin's touch strip holds the shortcuts: Reset is a root row under Load, the panel has no shortcut tiles.
    @Test fun reset_is_a_root_row_that_asks_first() {
        val m = model()
        m.select(m.state.page.rows.indexOfFirst { it.label == "Reset" })
        assertNull(m.press(NxButton.A))
        assertEquals(PageKind.ResetGame, m.state.page.kind)
        m.press(NxButton.B)                                   // Cancel: back on the root, the game not reset
        assertEquals(PageKind.Root, m.state.page.kind)
    }

    @Test fun the_menu_panel_has_no_shortcut_tiles() {
        val m = model()
        assertTrue(m.panelState().shortcuts.isEmpty())
    }

    // An app the player opened holds the second display: the root offers Use top screen, which asks the host to move there.
    @Test fun use_top_screen_shows_on_the_root_while_an_app_holds_the_second_display() {
        val m = model()
        assertNull(m.state.page.rows.firstOrNull { it.label == "Use top screen" })
        m.setSecondScreen(connected = false, taken = true)
        assertEquals(listOf("Continue", "Save", "Load", "Reset", "Use top screen", "Options", "Quit"), m.state.page.rows.map { it.label })
        m.select(m.state.page.rows.indexOfFirst { it.label == "Use top screen" })
        assertEquals(MenuEffect.UseTopScreen, m.press(NxButton.A))
        m.setSecondScreen(connected = true)
        assertNull(m.state.page.rows.firstOrNull { it.label == "Use top screen" })
    }

    // Adjust buttons lives in Options → Controls, only while a skin or its bare buttons are drawn and no controller is
    // attached (no pad is drawn then); Controls shows for it even with no settings rows of its own.
    @Test fun adjust_buttons_is_in_options_controls_while_the_pad_is_drawn_without_a_controller() {
        val m = model()
        m.setPadDrawn(true)
        m.setControllerConnected(false)
        assertEquals(listOf("Continue", "Save", "Load", "Reset", "Options", "Quit"), m.state.page.rows.map { it.label })   // not on the root
        m.select(m.state.page.rows.indexOfFirst { it.label == "Options" }); m.press(NxButton.A)
        assertEquals(PageKind.Options, m.state.page.kind)
        m.select(m.state.page.rows.indexOfFirst { it.label == "Controls" }); m.press(NxButton.A)
        assertEquals(PageKind.Settings(com.nxredux.mobile.options.OptionGroup.CONTROLS), m.state.page.kind)
        assertEquals("Adjust buttons", m.state.page.rows.last().label)
        m.select(m.state.page.rows.lastIndex)
        assertEquals(MenuEffect.AdjustButtons, m.press(NxButton.A))
        assertEquals(PageKind.Settings(com.nxredux.mobile.options.OptionGroup.CONTROLS), m.state.page.kind)   // the menu stays as it was under the editor
        m.setControllerConnected(true)
        assertEquals(null, m.state.page.rows.firstOrNull { it.label == "Adjust buttons" })   // gone at once from the open page
        m.setControllerConnected(false)
        assertEquals("Adjust buttons", m.state.page.rows.last().label)
        m.setPadDrawn(false)
        assertEquals(null, m.state.page.rows.firstOrNull { it.label == "Adjust buttons" })
    }

    @Test fun up_on_continue_reaches_the_tab_row_down_wraps_and_slot_rows_change_the_slot() {
        val m = model()
        m.press(NxButton.UP)                                 // the first word: up to the tab row over the words
        assertEquals(PanelFocus.Tabs, m.state.panelFocus)
        assertEquals(0, m.state.page.selected)
        m.press(NxButton.DOWN)                               // back down to the words
        assertNull(m.state.panelFocus)
        m.select(5)                                          // Quit
        m.press(NxButton.DOWN)
        assertEquals(0, m.state.page.selected)               // wraps to Continue
        m.press(NxButton.DOWN)                               // Save
        m.press(NxButton.RIGHT)
        assertEquals(3, m.state.slotIndex)
        assertEquals(MenuEffect.SaveSlot(4), m.press(NxButton.A))
        m.press(NxButton.DOWN)                               // Load
        m.press(NxButton.LEFT); m.press(NxButton.LEFT); m.press(NxButton.LEFT); m.press(NxButton.LEFT)
        assertEquals(7, m.state.slotIndex)                   // wrapped
        assertEquals(MenuEffect.LoadSlot(8), m.press(NxButton.A))
    }

    @Test fun continue_b_and_menu_close_and_a_on_quit_saves_and_quits() {
        val m = model()
        assertEquals(MenuEffect.Close, m.press(NxButton.A))
        assertEquals(MenuEffect.Close, m.press(NxButton.B))
        assertEquals(MenuEffect.Close, m.press(NxButton.MENU))
        m.select(5)                                          // Quit
        assertEquals(MenuEffect.Quit, m.press(NxButton.A))
    }

    @Test fun x_on_quit_quits_without_a_resume_point() {
        val m = model()
        assertNull(m.press(NxButton.X))   // Continue: X does nothing
        m.select(5)                       // Quit
        assertEquals(MenuEffect.QuitWithoutResume, m.press(NxButton.X))
    }

    @Test fun quit_hints_name_both_quits() {
        val m = model()
        m.select(5)                                          // Quit
        assertEquals(
            listOf(Hint(NxButton.A, "Save & Quit"), Hint(NxButton.X, "Quit"), Hint(NxButton.B, "Resume")),
            hintsFor(m.state.page, m.state.page.rows[m.state.page.selected]),
        )
    }

    // Quit Game's choices sit side by side: LEFT and RIGHT step between them as UP and DOWN do.
    @Test fun left_and_right_step_the_quit_dialogs_choices() {
        val m = model()
        m.select(5)
        m.activate(5)
        m.press(NxButton.RIGHT)
        assertEquals(PageKind.QuitGame, m.state.page.kind)
        assertEquals(1, m.state.page.selected)
        m.press(NxButton.LEFT)
        assertEquals(0, m.state.page.selected)
    }

    @Test fun a_tap_on_quit_asks_how_to_quit() {
        val m = model()
        m.select(5)
        assertNull(m.activate(5))
        assertEquals(PageKind.QuitGame, m.state.page.kind)
        assertEquals("Quit Game", m.state.page.title)
        assertEquals(listOf("Save & Quit", "Quit"), m.state.page.rows.map { it.label })
        assertEquals(0, m.state.page.selected)
        assertEquals(MenuEffect.Quit, m.activate(0))
    }

    @Test fun without_save_on_quit_the_quit_row_just_quits() {
        val m = model().apply { saveOnQuit = false; refresh() }
        val row = m.state.page.rows.last()
        assertEquals("Quit", row.label)
        assertEquals(MenuAction.QUIT_ONLY, (row as MenuRow.Action).action)
        assertEquals(MenuEffect.QuitWithoutResume, m.activate(m.state.page.rows.size - 1))
        assertEquals(MenuAction.QUIT, (model().state.page.rows.last() as MenuRow.Action).action)   // on: asks how to quit
    }

    // A core without save states: no Save / Load, and Quit quits (no resume point to write or ask about).
    @Test fun noStateCoreHasNoResumeAndPlainQuit() {
        val m = model().apply { saveStates = false; refresh() }
        val labels = m.state.page.rows.map { it.label }
        assertEquals(listOf("Continue", "Reset", "Options", "Quit"), labels)
        val quit = m.state.page.rows.last() as MenuRow.Action
        assertEquals(MenuAction.QUIT_ONLY, quit.action)
        assertEquals(MenuEffect.QuitWithoutResume, m.activate(m.state.page.rows.size - 1))
    }

    @Test fun quit_on_the_quit_page_quits_without_a_resume_point() {
        val m = model()
        m.activate(5)
        assertEquals(MenuEffect.QuitWithoutResume, m.activate(1))
        m.press(NxButton.UP)                     // the pad works there too: back on Save & Quit
        assertEquals(MenuEffect.Quit, m.press(NxButton.A))
    }

    @Test fun the_quit_page_draws_as_a_dialog_over_the_root() {
        val m = model()
        assertNull(menuDialog(m.state).dialog)
        assertEquals(m.state, menuDialog(m.state).under)
        m.select(5)
        m.activate(5)
        val d = menuDialog(m.state)
        assertEquals(PageKind.QuitGame, d.dialog?.kind)
        assertTrue(d.dialog!!.footer.isNotBlank())   // the dialog's line of text
        assertEquals(PageKind.Root, d.under.page.kind)
        assertEquals(5, d.under.page.selected)        // Quit stays highlighted under it
        m.press(NxButton.DOWN)
        assertEquals(1, menuDialog(m.state).dialog?.selected)
    }

    @Test fun b_on_the_quit_page_goes_back_to_quit() {
        val m = model()
        m.activate(5)
        assertNull(m.press(NxButton.B))
        assertEquals(PageKind.Root, m.state.page.kind)
        assertEquals("Quit", m.state.page.rows[m.state.page.selected].label)
    }

    @Test fun save_and_load_take_two_taps_and_quit_one() {
        val m = model()
        val twoTaps = m.state.page.rows.map { inGameRowTakesTwoTaps(it) }
        assertEquals(listOf(false, true, true, false, false, false), twoTaps)   // Continue, Save, Load, Reset, Options, Quit (their dialogs ask)
        assertFalse(inGameRowTakesTwoTaps(MenuRow.Option("Disc", InGameMenuModel.DISC_KEY, "1/2")))
        assertFalse(inGameRowTakesTwoTaps(MenuRow.Action("Leave", MenuAction.LEAVE_NETPLAY)))
        assertFalse(inGameRowTakesTwoTaps(MenuRow.Action("Save & Quit", MenuAction.SAVE_AND_QUIT)))
        assertFalse(inGameRowTakesTwoTaps(null))
    }

    @Test fun options_page_shows_core_options_and_save_changes() {
        val m = model()
        m.select(4)
        assertNull(m.activate(4))
        assertEquals(PageKind.Options, m.state.page.kind)
        assertEquals(PLAIN_OPTIONS, m.state.page.rows.map { it.label })
        assertNull(m.press(NxButton.B))
        assertEquals(PageKind.Root, m.state.page.kind)
    }

    @Test fun core_options_lists_categories_then_live_uncategorized_options() {
        val m = model().openCoreOptions()
        val page = m.state.page
        assertEquals(PageKind.CoreOptions, page.kind)
        assertEquals("Emulator", page.title)
        // Only the live options: the line says where the ones read at start are.
        assertEquals(InGameMenuModel.CORE_OPTIONS_INTRO, page.intro)
        assertTrue("Game Settings" in page.intro && "Apps → NX Settings → Emulation → Default settings" in page.intro)
        assertEquals(
            listOf(
                MenuRow.Submenu("Video", PageKind.Category("video"), detail = "Display settings."),   // the core's text: info icon only
                MenuRow.Option("Speed", "spd", "1x", "", choices = listOf("1x", "2x"), index = 0),
            ),
            page.rows,
        )
    }

    @Test fun category_page_and_live_change_emits_set_option() {
        val m = model().openCoreOptions()
        assertNull(m.press(NxButton.A))                      // open Video
        assertEquals(PageKind.Category("video"), m.state.page.kind)
        assertEquals("Video", m.state.page.title)
        assertNull(m.press(NxButton.A))                      // A starts changing segments
        assertEquals(MenuEffect.SetOption("pal", "b"), m.press(NxButton.RIGHT))
        assertEquals("B", (m.state.page.rows.single() as MenuRow.Option).valueLabel)
        assertEquals(MenuEffect.SetOption("pal", "a"), m.press(NxButton.RIGHT))   // wraps
    }

    @Test fun a_on_a_segmented_option_starts_changing_it_and_shows_no_page() {
        val m = model().openCoreOptions()
        m.press(NxButton.A)                                  // Video
        assertEquals(NxSettingControl.SEGMENTED, m.optionRow(0).control)   // A / B
        assertNull(m.press(NxButton.A)); assertTrue(m.state.editing)
        assertEquals(MenuEffect.SetOption("pal", "b"), m.press(NxButton.RIGHT))
        assertEquals(PageKind.Category("video"), m.state.page.kind)
        assertNull(m.state.popup)
        assertEquals(1, m.optionRow(0).index)
    }

    @Test fun a_on_option_without_choices_does_nothing() {
        val m = model()
        m.select(4); m.activate(4); m.activate(m.optionsRow("Emulator"))
        m.showCoreOptions(listOf(CoreOption("k", "v", label = "Raw", info = "Raw value.")), emptySet())
        assertEquals(NxSettingControl.VALUE, m.optionRow(0).control)
        assertNull(m.press(NxButton.A))
        assertEquals(PageKind.CoreOptions, m.state.page.kind)
        assertNull(m.state.popup)                            // no details page either: X shows a cut-off text
    }

    @Test fun left_right_on_option_without_choices_does_nothing() {
        val m = model()
        m.select(4); m.activate(4); m.activate(m.optionsRow("Emulator"))
        m.showCoreOptions(listOf(CoreOption("k", "v", label = "Raw")), emptySet())
        assertNull(m.press(NxButton.RIGHT))
        assertEquals("v", (m.state.page.rows.single() as MenuRow.Option).valueLabel)
    }

    @Test fun no_live_options_shows_the_empty_message() {
        val m = model()
        m.select(4); m.activate(4); m.activate(m.optionsRow("Emulator"))
        m.showCoreOptions(listOf(hidden), emptySet())
        assertEquals(PageKind.Message, m.state.page.kind)
        assertEquals("This emulator has no options that\ncan be changed while running.", m.state.page.footer)
    }

    @Test fun update_options_clamps_selection() {
        val m = model().openCoreOptions()
        m.press(NxButton.DOWN)                               // Speed, index 1
        m.updateOptions(listOf(speed))                       // Video category disappears
        assertEquals(0, m.state.page.selected)
        assertEquals(listOf("Speed"), m.state.page.rows.map { it.label })
    }

    @Test fun save_changes_actions_emit_effects_and_return_to_options() {
        val m = model()
        m.select(4); m.activate(4)
        m.press(NxButton.UP)                                 // Save Changes (last row)
        assertNull(m.press(NxButton.A))
        assertEquals(PageKind.SaveChanges, m.state.page.kind)
        assertEquals(listOf("Save for console", "Save for game", "Restore defaults"), m.state.page.rows.map { it.label })
        assertEquals(MenuEffect.SaveForConsole, m.press(NxButton.A))
        assertEquals(PageKind.Options, m.state.page.kind)
        m.activate(m.optionsRow("Save Changes"))
        m.select(1); assertEquals(MenuEffect.SaveForGame, m.activate(1))
        m.activate(m.optionsRow("Save Changes")); m.select(2)
        assertIs<MenuEffect.RestoreDefaults>(m.activate(2))
        m.showMessage("Save Changes", "Restored defaults.")
        assertEquals(PageKind.Message, m.state.page.kind)
        m.press(NxButton.B)
        assertEquals(PageKind.Options, m.state.page.kind)
    }

    @Test fun a_download_play_client_offers_only_continue_and_quit() {
        val m = model().also { it.cheatsAvailable = true; it.saveStates = false }
        m.setDownloadPlayClient(true)
        assertEquals(listOf("Continue", "Quit"), m.state.page.rows.map { it.label })
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)
        m.setDsWireless(true)   // the client's room: still the client's two rows
        assertEquals(listOf("Continue", "Quit"), m.state.page.rows.map { it.label })
        m.setDownloadPlayClient(false)   // the received game started, in its room
        assertEquals(listOf("Continue", "Disconnect", "Quit"), m.state.page.rows.map { it.label })
    }

    @Test fun a_received_download_play_game_has_no_reset() {
        val m = model().also { it.saveStates = false }
        m.setDownloadPlayRow(true)
        assertEquals(listOf("Continue", "Options", "Quit"), m.state.page.rows.map { it.label })
    }

    @Test fun options_has_no_cheats_row_the_panel_has_them() {
        val m = model().also { it.cheatsAvailable = true }
        m.select(4)
        assertNull(m.activate(4))                            // -> Options page
        assertEquals(PageKind.Options, m.state.page.kind)
        assertEquals(PLAIN_OPTIONS, m.state.page.rows.map { it.label })
        assertTrue(GamePanelTab.CHEATS in m.panelState().tabs)
    }

    private fun InGameMenuModel.toCoreOptionsRow(): InGameMenuModel {
        select(4); activate(4); select(optionsRow("Emulator"))   // Options page, Emulator selected
        return this
    }

    @Test fun open_core_options_twice_pushes_one_page() {
        val m = model().toCoreOptionsRow()
        assertEquals(MenuEffect.OpenCoreOptions, m.press(NxButton.A))
        assertNull(m.press(NxButton.A))
        m.showCoreOptions(listOf(palette, speed), emptySet())
        assertEquals(1, m.state.stack.count { it.kind == PageKind.CoreOptions })
        val before = m.state
        m.showCoreOptions(listOf(palette, speed), emptySet())
        assertEquals(before, m.state)
    }

    @Test fun late_core_options_after_back_is_ignored() {
        val m = model().toCoreOptionsRow()
        assertEquals(MenuEffect.OpenCoreOptions, m.press(NxButton.A))
        m.press(NxButton.B)
        m.showCoreOptions(listOf(palette, speed), emptySet())
        assertEquals(PageKind.Root, m.state.page.kind)
        assertEquals(1, m.state.stack.size)
    }

    @Test fun update_options_keeps_selection_by_key() {
        val a = CoreOption("a", "1", label = "A", values = listOf("1", "2"))
        val b = CoreOption("b", "1", label = "B", values = listOf("1", "2"))
        val c = CoreOption("c", "1", label = "C", values = listOf("1", "2"))
        val m = model().toCoreOptionsRow()
        m.press(NxButton.A)
        m.showCoreOptions(listOf(a, b, c), emptySet())
        m.press(NxButton.DOWN); m.press(NxButton.DOWN)
        m.updateOptions(listOf(a.copy(visible = false), b, c))
        assertEquals(1, m.state.page.selected)
        assertEquals("c", (m.state.page.rows[m.state.page.selected] as MenuRow.Option).key)
        m.press(NxButton.A)
        assertEquals(MenuEffect.SetOption("c", "2"), m.press(NxButton.RIGHT))
        m.updateOptions(listOf(a, b, c.copy(value = "2")))  // a revealed above the selection
        assertEquals(2, m.state.page.selected)
        assertEquals("c", (m.state.page.rows[m.state.page.selected] as MenuRow.Option).key)
    }

    @Test fun emptied_category_keeps_title_and_shows_message() {
        val m = model().openCoreOptions()
        m.press(NxButton.A)                                  // Video
        m.updateOptions(listOf(palette.copy(visible = false), speed, hidden))
        assertEquals(PageKind.Category("video"), m.state.page.kind)
        assertEquals("Video", m.state.page.title)
        assertEquals(emptyList(), m.state.page.rows)
        assertEquals("This category has no options.", m.state.page.footer)
    }

    @Test fun menu_closes_from_a_deep_page() {
        val m = model().openCoreOptions()
        m.press(NxButton.A)                                  // Video
        assertEquals(MenuEffect.Close, m.press(NxButton.MENU))
    }

    @Test fun a_change_ends_when_its_row_goes() {
        val a = CoreOption("a", "1", label = "A", values = listOf("1", "2"))
        val c = CoreOption("c", "1", label = "C", values = listOf("1", "2"))
        val m = model().toCoreOptionsRow()
        m.press(NxButton.A)
        m.showCoreOptions(listOf(a, c), emptySet())
        m.press(NxButton.DOWN)                                   // C
        assertNull(m.press(NxButton.A)); assertTrue(m.state.editing)
        m.updateOptions(listOf(a, c.copy(visible = false)))      // C hidden: the highlight lands on A
        assertFalse(m.state.editing)
        assertNull(m.press(NxButton.RIGHT))                      // A is not changed without its own A
    }

    @Test fun cycling_from_a_raw_value_goes_to_first_choice() {
        val m = model().toCoreOptionsRow()
        m.press(NxButton.A)
        m.showCoreOptions(listOf(CoreOption("k", "z", label = "K", values = listOf("x", "y"))), emptySet())
        m.press(NxButton.A)
        assertEquals(MenuEffect.SetOption("k", "x"), m.press(NxButton.RIGHT))
    }

    private val overlayNames = listOf("Aspect.png", "Native.png")

    private fun InGameMenuModel.openFrontend(
        values: Map<String, String> = FrontendOptions.defaults(),
        overlays: List<String> = overlayNames,
        locked: Set<String> = emptySet(),
        tag: String = plainTag,
        overlayAvailable: Boolean = true,
    ): InGameMenuModel {
        setFrontend(values, overlays, locked, tag, overlayAvailable)
        select(4); activate(4)                               // Options page
        assertNull(activate(state.page.rows.indexOfFirst { it.label == "Display" }))
        assertEquals(DISPLAY, state.page.kind)
        return this
    }

    private fun InGameMenuModel.optionRow(i: Int) = state.page.rows[i] as MenuRow.Option

    /** The selected option's next ([delta] 1) or previous choice, wrapping, as the picker or A on segments sets it. */
    private fun InGameMenuModel.stepRow(delta: Int): MenuEffect? {
        val r = optionRow(state.page.selected)
        return setChoice(state.page.selected, (r.index + delta).mod(r.choices.size))
    }

    @Test fun display_page_lists_the_picture_settings_with_values_and_visual_flags() {
        val m = model().openFrontend()
        assertEquals("Display", m.state.page.title)
        assertEquals(
            listOf("Screen Scaling", "Screen Sharpness", "Overlay", "Offset screen X", "Offset screen Y", "Shaders", "Debug HUD"),
            m.state.page.rows.map { it.label },
        )
        val options = m.state.page.rows.filterIsInstance<MenuRow.Option>()
        assertEquals(listOf("Auto", "NEAREST", "None", "0", "0", "Off"), options.map { it.valueLabel })
        assertEquals(listOf(true, true, true, true, true, false), options.map { it.visual })
        assertEquals(PageKind.Shaders, (m.state.page.rows[5] as MenuRow.Submenu).target)
    }

    // Hiding the pad drops a pad skin, which frees Pad Opacity above the row; showing it locks the row again.
    @Test fun the_highlight_stays_on_touch_controls_when_pad_opacity_comes_and_goes_above_it() {
        val m = model().openFrontend()
        m.press(NxButton.B)
        assertNull(m.activate(m.optionsRow("Controls")))
        fun labels() = m.state.page.rows.map { it.label }
        m.setFrontend(FrontendOptions.defaults(), emptyList(), setOf(FrontendOptions.PAD_LANDSCAPE_OPACITY))
        assertEquals("Touch Controls", labels()[0])
        m.select(0)
        m.setFrontend(FrontendOptions.defaults() + (FrontendOptions.TOUCH_CONTROLS to "Hide"), emptyList(), emptySet())
        assertEquals("Pad Opacity (landscape)", labels()[0])
        assertEquals("Touch Controls", labels()[m.state.page.selected])
        m.setFrontend(FrontendOptions.defaults(), emptyList(), setOf(FrontendOptions.PAD_LANDSCAPE_OPACITY))
        assertEquals("Touch Controls", labels()[m.state.page.selected])
    }

    // Controls: the console's pad rows, then the landscape pad opacity every console has, then Turbo and Button Mapping.
    @Test fun controls_page_holds_the_landscape_pad_opacity() {
        val m = model().openFrontend()
        m.press(NxButton.B)                                  // back to Options
        assertNull(m.activate(m.optionsRow("Controls")))
        assertEquals(PageKind.Settings(OptionGroup.CONTROLS), m.state.page.kind)
        assertEquals(listOf("Pad Opacity (landscape)", "Touch Controls", "Shortcuts", "Turbo", "Button Mapping"), m.state.page.rows.map { it.label })
        val opacity = m.optionRow(0)
        assertEquals(listOf("100%", "60%", "40%", "25%"), opacity.choices)
        assertEquals(1, opacity.index)                       // 60%, the default
        m.select(0)
        assertNull(m.press(NxButton.A))                                    // A starts changing segments
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.PAD_LANDSCAPE_OPACITY, "40"), m.press(NxButton.RIGHT))
        assertEquals("40%", m.optionRow(0).valueLabel)                     // not a visual row: in place
    }

    @Test fun a_changes_a_row_left_right_hold_on_a_page_under_options() {
        val m = model().openFrontend()
        m.split = true   // a page under Options draws whole even so
        // A visual row: A opens its live preview, RIGHT changes it there; LEFT steps back in it.
        assertNull(m.press(NxButton.A))
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.SCALING, "Native"), m.press(NxButton.RIGHT))
        assertEquals(PageKind.Adjust(FrontendOptions.SCALING), m.state.page.kind)
        assertEquals("Native", m.optionRow(0).valueLabel)
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.SCALING, "Auto"), m.press(NxButton.LEFT))
        m.press(NxButton.B)
        m.select(6)
        assertNull(m.press(NxButton.RIGHT))                                // a setting: RIGHT changes nothing
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.DEBUG_HUD, "On"), m.press(NxButton.A))   // A flips the switch
        assertEquals("On", m.optionRow(6).valueLabel)                      // not a visual row: in place
        assertNull(m.press(NxButton.LEFT))                                 // no pane on the left: LEFT holds
        assertEquals(PageKind.Settings(OptionGroup.DISPLAY), m.state.page.kind)
    }

    @Test fun frontend_page_shows_none_and_auto_by_default_whatever_the_files() {
        val m = model().openFrontend(values = emptyMap(), overlays = listOf("Aspect - LCD Grid.png", "Aspect.png"))
        assertEquals("None", m.optionRow(2).valueLabel)
        assertEquals("NEAREST", m.optionRow(1).valueLabel)
        assertEquals("Auto", m.optionRow(0).valueLabel)
        m.setFrontend(mapOf(FrontendOptions.OVERLAY to "Aspect - LCD Grid.png"), listOf("Aspect - LCD Grid.png"), emptySet())
        assertEquals("Aspect - LCD Grid.png", m.optionRow(2).valueLabel)   // a stored pick still shows
    }

    @Test fun overlay_cycles_through_none_and_the_given_files() {
        val m = model().openFrontend()
        m.select(2); m.press(NxButton.A)                     // its live preview
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.OVERLAY, "Aspect.png"), m.press(NxButton.RIGHT))
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.OVERLAY, "Native.png"), m.press(NxButton.RIGHT))
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.OVERLAY, "None"), m.press(NxButton.RIGHT))
    }

    @Test fun overlay_without_files_does_nothing() {
        val m = model().openFrontend(overlays = emptyList())
        m.select(2); m.press(NxButton.A)                     // its live preview
        assertNull(m.press(NxButton.RIGHT))
        assertEquals("None", m.optionRow(0).valueLabel)                   // its live preview, unchanged
    }

    @Test fun a_on_a_visual_row_enters_adjust_mode() {
        val m = model().openFrontend()
        m.select(1)                                          // Screen Sharpness
        assertNull(m.press(NxButton.A))
        assertEquals(PageKind.Adjust(FrontendOptions.SHARPNESS), m.state.page.kind)
        assertEquals("Screen Sharpness", m.state.page.title)
        val o = FrontendOptions.option(FrontendOptions.SHARPNESS)!!
        assertEquals(
            MenuRow.Option(
                "Screen Sharpness", FrontendOptions.SHARPNESS, "NEAREST", o.brief, visual = true,
                choices = listOf("NEAREST", "LINEAR", "SHARP"), index = 0, detail = o.info,
            ),
            m.state.page.rows.single(),
        )
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.SHARPNESS, "LINEAR"), m.press(NxButton.RIGHT))
        assertEquals("LINEAR", m.optionRow(0).valueLabel)
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.SHARPNESS, "NEAREST"), m.press(NxButton.LEFT))
        assertNull(m.press(NxButton.A))                      // A does nothing in adjust mode
        assertEquals(PageKind.Adjust(FrontendOptions.SHARPNESS), m.state.page.kind)
    }

    @Test fun a_on_debug_hud_flips_its_switch() {
        val m = model().openFrontend()
        m.select(6)
        assertEquals(NxSettingControl.SWITCH, m.optionRow(6).control)
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.DEBUG_HUD, "On"), m.press(NxButton.A))
        assertEquals(DISPLAY, m.state.page.kind)
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.DEBUG_HUD, "Off"), m.press(NxButton.A))
    }

    @Test fun up_down_in_adjust_step_visual_rows_skipping_debug_hud_and_wrapping() {
        val m = model().openFrontend()
        m.select(4); m.press(NxButton.A)                     // adjust Offset screen Y
        m.press(NxButton.DOWN)
        assertEquals(PageKind.Adjust(FrontendOptions.SCALING), m.state.page.kind)   // Debug HUD skipped, wrapped
        m.press(NxButton.UP)
        assertEquals(PageKind.Adjust(FrontendOptions.OFFSET_Y), m.state.page.kind)
        m.press(NxButton.UP)
        assertEquals(PageKind.Adjust(FrontendOptions.OFFSET_X), m.state.page.kind)
        assertEquals(2, m.state.stack.count { it.kind is PageKind.Adjust || it.kind == DISPLAY })
    }

    @Test fun adjust_hints_map_change_to_right_next_to_down_and_done_to_b() {
        assertEquals(NxButton.RIGHT, adjustHintButton(NxButton.LEFT))
        assertEquals(NxButton.DOWN, adjustHintButton(NxButton.UP))
        assertEquals(NxButton.B, adjustHintButton(NxButton.B))
        assertNull(adjustHintButton(NxButton.A))
    }

    @Test fun tapped_adjust_hints_change_the_value_and_move_to_the_next_visual_row() {
        val m = model().openFrontend()
        m.select(1); m.press(NxButton.A)                     // adjust Screen Sharpness
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.SHARPNESS, "LINEAR"), m.press(adjustHintButton(NxButton.LEFT)!!))
        assertNull(m.press(adjustHintButton(NxButton.UP)!!))
        assertEquals(PageKind.Adjust(FrontendOptions.OVERLAY), m.state.page.kind)
    }

    @Test fun b_leaves_adjust_mode_with_the_adjusted_row_selected() {
        val m = model().openFrontend()
        m.press(NxButton.A)                                  // adjust Screen Scaling
        m.press(NxButton.DOWN)                               // Screen Sharpness
        m.press(NxButton.RIGHT)
        assertNull(m.press(NxButton.B))
        assertEquals(DISPLAY, m.state.page.kind)
        assertEquals(1, m.state.page.selected)
        assertEquals("LINEAR", m.optionRow(1).valueLabel)
    }

    @Test fun menu_closes_from_adjust_mode() {
        val m = model().openFrontend()
        m.press(NxButton.A)
        assertEquals(MenuEffect.Close, m.press(NxButton.MENU))
    }

    @Test fun stored_raw_value_shows_raw_and_right_goes_to_first() {
        val m = model().openFrontend(values = FrontendOptions.defaults() + (FrontendOptions.SCALING to "Cropped"))
        assertEquals("Cropped", m.optionRow(0).valueLabel)
        m.press(NxButton.A)                                  // its live preview
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.SCALING, "Auto"), m.press(NxButton.RIGHT))
    }

    @Test fun shaders_ends_display_where_debug_hud_is_locked() {
        val m = model().openFrontend(locked = setOf(FrontendOptions.DEBUG_HUD))
        assertEquals(PageKind.Shaders, (m.state.page.rows.last() as MenuRow.Submenu).target)
    }

    @Test fun locked_frontend_keys_are_hidden_and_skipped_in_adjust() {
        val m = model().openFrontend(locked = setOf(FrontendOptions.SHARPNESS))
        assertEquals(
            listOf("Screen Scaling", "Overlay", "Offset screen X", "Offset screen Y", "Shaders", "Debug HUD"),
            m.state.page.rows.map { it.label },
        )
        m.press(NxButton.A)                                  // adjust Screen Scaling
        m.press(NxButton.DOWN)
        assertEquals(PageKind.Adjust(FrontendOptions.OVERLAY), m.state.page.kind)
    }

    @Test fun set_frontend_refreshes_open_pages() {
        val m = model().openFrontend()
        m.press(NxButton.A)                                  // adjust Screen Scaling
        m.setFrontend(FrontendOptions.defaults() + (FrontendOptions.SCALING to "Native"), overlayNames, emptySet())
        assertEquals("Native", m.optionRow(0).valueLabel)
        m.press(NxButton.B)
        assertEquals("Native", m.optionRow(0).valueLabel)
    }

    private val scan = com.nxredux.mobile.shaders.ShaderParam("SCAN", "Scanline weight", 0.5f, 0f, 1f, 0.5f)
    private val mask = com.nxredux.mobile.shaders.ShaderParam("MASK", "Mask", 1f, 0f, 2f, 1f)
    private val presets = listOf("crt/crt-pie.glslp", "nx/line.glslp")

    private fun shadersModel(
        values: Map<String, String> = mapOf("nx_shader" to "crt/crt-pie.glslp"), params: List<com.nxredux.mobile.shaders.ShaderParam> = listOf(scan, mask),
        tag: String = plainTag,
    ): InGameMenuModel {
        val m = InGameMenuModel("Game", 9).apply { setFrontend(FrontendOptions.defaults(tag), emptyList(), plainLocked, tag) }
        m.setShaders(values, presets, params)
        repeat(4) { m.press(NxButton.DOWN) }   // Options
        m.press(NxButton.A)
        m.select(m.optionsRow("Display"))
        m.press(NxButton.A)
        m.select(m.optionsRow("Shaders"))
        m.press(NxButton.A)
        return m
    }

    @Test fun shaders_page_rows_and_values() {
        val m = shadersModel()
        assertEquals(PageKind.Shaders, m.state.page.kind)
        val rows = m.state.page.rows
        assertEquals(listOf("Shader", "Shader Parameters", "Reset Parameters"), rows.map { it.label })
        val preset = rows[0] as MenuRow.Option
        assertEquals("CRT Pie", preset.valueLabel); assertEquals(false, preset.visual)
        assertEquals(PageKind.ShaderParams, (rows[1] as MenuRow.Submenu).target)
        assertEquals(MenuAction.RESET_SHADER_PARAMS, (rows[2] as MenuRow.Action).action)
    }

    @Test fun shader_parameters_and_reset_only_show_with_a_preset() {
        val none = shadersModel(values = mapOf("nx_shader" to "None"))
        assertEquals(listOf("Shader"), none.state.page.rows.map { it.label })
        val absent = shadersModel(values = emptyMap())
        assertEquals(listOf("Shader"), absent.state.page.rows.map { it.label })
        // Choosing a preset rebuilds the page with all three, the selection still on the Shader row.
        none.setShaders(mapOf("nx_shader" to "crt/crt-pie.glslp"), presets, listOf(scan, mask))
        assertEquals(listOf("Shader", "Shader Parameters", "Reset Parameters"), none.state.page.rows.map { it.label })
        assertEquals(0, none.state.page.selected)
        none.press(NxButton.DOWN)
        none.setShaders(mapOf("nx_shader" to "None"), presets, listOf(scan, mask))   // back to None: the selection stays valid
        assertEquals(listOf("Shader"), none.state.page.rows.map { it.label })
        assertEquals(0, none.state.page.selected)
    }

    @Test fun the_options_page_offers_a_page_per_group() {
        val m = plain(InGameMenuModel("Game", 9))
        repeat(4) { m.press(NxButton.DOWN) }; m.press(NxButton.A)
        assertEquals(PLAIN_OPTIONS, m.state.page.rows.map { it.label })
        assertEquals(MenuRow.Submenu("Display", DISPLAY), m.state.page.rows.first())
        assertEquals(MenuRow.Submenu("Controls", PageKind.Settings(OptionGroup.CONTROLS)), m.state.page.rows[1])
    }

    @Test fun left_right_on_the_shader_row_change_nothing() {
        val m = shadersModel(values = mapOf("nx_shader" to "None"))
        assertEquals(null, m.press(NxButton.RIGHT))
        assertEquals(null, m.press(NxButton.LEFT))
        assertEquals("None", (m.state.page.rows[0] as MenuRow.Option).valueLabel)
        assertEquals(PageKind.Shaders, m.state.page.kind)
    }

    @Test fun a_preset_no_longer_listed_still_shows_by_name_and_marks_nothing() {
        val m = shadersModel(values = mapOf("nx_shader" to "User/gone/x.glslp"))
        assertEquals("x", (m.state.page.rows[0] as MenuRow.Option).valueLabel)
        m.press(NxButton.A)
        assertEquals(listOf("None", "CRT"), m.state.page.rows.map { it.label })
    }

    @Test fun params_page_lists_labels_values_and_is_visual() {
        val m = shadersModel(values = mapOf("nx_shader" to "crt/crt-pie.glslp", "nx_shader_param_SCAN" to "1.00"))
        m.press(NxButton.DOWN); m.press(NxButton.A)
        assertEquals(PageKind.ShaderParams, m.state.page.kind)
        val rows = m.state.page.rows.map { it as MenuRow.Option }
        assertEquals(listOf("Scanline weight", "Mask"), rows.map { it.label })
        assertEquals(listOf("1.00", "1.00"), rows.map { it.valueLabel })   // stored, then default
        assertEquals(listOf("", ""), rows.map { it.info })                  // compact: never the raw parameter id
        assertTrue(rows.none { it.hasMoreInfo || "SCAN" in it.fullInfo || "MASK" in it.fullInfo })
        assertEquals(true, rows.all { it.visual })
        m.press(NxButton.A)                                  // its live preview
        assertEquals(MenuEffect.SetShader("nx_shader_param_SCAN", "0.00"), m.press(NxButton.RIGHT))   // wraps past max
    }

    @Test fun params_page_without_params_shows_the_message() {
        val m = shadersModel(params = emptyList())
        m.press(NxButton.DOWN); m.press(NxButton.A)
        assertEquals(PageKind.ShaderParams, m.state.page.kind)
        assertEquals(0, m.state.page.rows.size)
        assertEquals("No settings for this shader.", m.state.page.footer)
    }

    @Test fun shader_input_and_screens_stay_with_no_shader_and_only_the_parameters_go() {
        val m = shadersModel(tag = "NDS")
        val rows = m.state.page.rows
        assertEquals(listOf("Shader", "Shader Input", "Shader Screens", "Shader Parameters", "Reset Parameters"), rows.map { it.label })
        assertEquals("Auto", (rows[1] as MenuRow.Option).valueLabel)
        m.setShaders(mapOf("nx_shader" to "None"), presets, emptyList())
        assertEquals(listOf("Shader", "Shader Input", "Shader Screens"), m.state.page.rows.map { it.label })
    }

    @Test fun shader_screens_is_on_the_shaders_page_and_changes_live() {
        val m = shadersModel(tag = "NDS")
        m.select(m.optionsRow("Shader Screens"))
        assertNull(m.press(NxButton.A))   // a visual row: its live preview
        assertEquals(MenuEffect.SetFrontend(NdsOptions.SHADER_SCREENS, NdsOptions.SHADER_BOTH), m.press(NxButton.RIGHT))
        m.press(NxButton.B)
        assertEquals(PageKind.Shaders, m.state.page.kind)
        assertEquals("Both screens", (m.state.page.rows[m.optionsRow("Shader Screens")] as MenuRow.Option).valueLabel)
    }

    @Test fun display_lists_shaders_above_debug_hud_without_shader_screens() {
        val m = shadersModel(tag = "NDS")
        m.press(NxButton.B)
        assertEquals(DISPLAY, m.state.page.kind)
        assertEquals(listOf("Shaders", "Debug HUD"), m.state.page.rows.takeLast(2).map { it.label })
        assertEquals("Shaders", m.state.page.rows[m.state.page.selected].label)
        assertTrue(m.state.page.rows.none { it.label == "Shader Screens" })
    }

    @Test fun no_shader_input_row_where_the_picture_is_native_anyway() {
        assertEquals(listOf("Shader", "Shader Parameters", "Reset Parameters"), shadersModel(tag = "GBA").state.page.rows.map { it.label })
    }

    @Test fun shader_input_cycles_auto_native_full() {
        val m = shadersModel(tag = "PSP")
        m.press(NxButton.DOWN)
        assertNull(m.press(NxButton.A))   // A starts changing it, as on any settings row
        assertEquals(MenuEffect.SetShader("nx_shader_input", "Native"), m.press(NxButton.RIGHT))
        assertEquals(MenuEffect.SetShader("nx_shader_input", "Full"), m.press(NxButton.RIGHT))
        assertEquals(MenuEffect.SetShader("nx_shader_input", "Auto"), m.press(NxButton.RIGHT))
    }

    @Test fun set_shaders_rebuilds_the_open_params_page() {
        val m = shadersModel()
        m.press(NxButton.DOWN); m.press(NxButton.A)
        m.setShaders(mapOf("nx_shader" to "nx/line.glslp"), presets, emptyList())
        assertEquals(PageKind.ShaderParams, m.state.page.kind)
        assertEquals("No settings for this shader.", m.state.page.footer)
        m.setShaders(mapOf("nx_shader" to "crt/crt-pie.glslp"), presets, listOf(scan))
        assertEquals(listOf("Scanline weight"), m.state.page.rows.map { it.label })
    }

    @Test fun reset_parameters_emits_defaults_and_shows_a_message() {
        val m = shadersModel(values = mapOf("nx_shader" to "crt/crt-pie.glslp", "nx_shader_param_SCAN" to "1.00"))
        m.press(NxButton.DOWN); m.press(NxButton.DOWN)
        assertEquals(MenuEffect.SetShaders(listOf("nx_shader_param_SCAN" to "0.50", "nx_shader_param_MASK" to "1.00")), m.press(NxButton.A))
        assertEquals(PageKind.Message, m.state.page.kind)
        assertEquals("Parameters reset.", m.state.page.footer)
        m.press(NxButton.B)
        assertEquals(PageKind.Shaders, m.state.page.kind)
    }

    @Test fun adjust_on_params_stays_within_its_page() {
        val m = shadersModel()
        m.press(NxButton.DOWN); m.press(NxButton.A)   // params page
        m.press(NxButton.A)
        assertEquals(PageKind.Adjust("nx_shader_param_SCAN"), m.state.page.kind)
        m.press(NxButton.DOWN)
        assertEquals(PageKind.Adjust("nx_shader_param_MASK"), m.state.page.kind)
        m.press(NxButton.DOWN)
        assertEquals(PageKind.Adjust("nx_shader_param_SCAN"), m.state.page.kind)   // wraps
        assertEquals(MenuEffect.SetShader("nx_shader_param_SCAN", "1.00"), m.press(NxButton.RIGHT))
        m.press(NxButton.B)
        assertEquals(PageKind.ShaderParams, m.state.page.kind)
        assertEquals(0, m.state.page.selected)
    }

    private val library = listOf(
        "crt/crt-geom.glslp", "crt/crt-pie.glslp", "nx/line.glslp", "slang/crt/crt-geom.slangp", "slang/crt/crt-royale.slangp",
        "User/mine.glslp", "User/shaders_slang/crt/a.slangp", "User/shaders_slang/crt/b.slangp",
    )

    private fun pickerModel(value: String = "crt/crt-pie.glslp"): InGameMenuModel {
        val m = shadersModel(values = mapOf("nx_shader" to value))
        m.setShaders(mapOf("nx_shader" to value), library, listOf(scan, mask))
        m.press(NxButton.A)   // the Shader row
        return m
    }

    @Test fun the_shader_row_opens_the_picker_on_its_groups() {
        val m = pickerModel()
        assertEquals(PageKind.ShaderBrowse(""), m.state.page.kind)
        assertEquals("Shader", m.state.page.title)
        assertEquals(listOf("None", "CRT", "Personal"), m.state.page.rows.map { it.label })
        assertEquals(ShaderBrowse.intro("@CRT"), m.state.page.rows[1].info)
        assertEquals("", m.state.page.intro)
        m.press(NxButton.B)
        assertEquals(PageKind.Shaders, m.state.page.kind)
    }

    @Test fun a_group_lists_its_presets_with_the_one_in_use_marked_and_highlighted() {
        val m = pickerModel()
        m.select(1); m.press(NxButton.A)   // CRT
        assertEquals(PageKind.ShaderBrowse("@CRT"), m.state.page.kind)
        assertEquals(listOf("CRT Geom", "CRT Pie  $IN_USE_MARK", "CRT Royale", "Line"), m.state.page.rows.map { it.label })
        assertEquals(1, m.state.page.selected)
        assertEquals(ShaderBrowse.intro("@CRT"), m.state.page.intro)
    }

    @Test fun in_the_dual_screen_panel_a_pick_is_used_with_no_preview() {
        val m = pickerModel()
        m.setInPanel(true)
        m.select(1); m.press(NxButton.A)   // CRT
        m.select(2)
        assertEquals(MenuEffect.SetShader("nx_shader", "slang/crt/crt-royale.slangp"), m.press(NxButton.A))
        assertEquals(PageKind.ShaderBrowse("@CRT"), m.state.page.kind)   // still the list: the picture is on the other display
    }

    @Test fun in_the_panel_a_ds_game_shading_both_screens_still_previews_a_pick() {
        for ((screens, previews) in listOf(NdsOptions.SHADER_TOP to false, NdsOptions.SHADER_BOTH to true)) {
            val m = shadersModel(values = mapOf("nx_shader" to "None"), tag = "NDS")
            m.setFrontend(FrontendOptions.defaults("NDS") + (NdsOptions.SHADER_SCREENS to screens), emptyList(), plainLocked, "NDS")
            m.press(NxButton.A)   // the Shader row
            m.setInPanel(true)
            m.select(1); m.press(NxButton.A)   // CRT
            m.select(2); m.press(NxButton.A)
            assertEquals(previews, m.state.page.kind == PageKind.Adjust("nx_shader"), screens)
        }
    }

    @Test fun a_ds_shaders_preview_counts_as_over_the_touch_screen_only_with_both_screens() {
        for ((screens, over) in listOf(NdsOptions.SHADER_TOP to false, NdsOptions.SHADER_BOTH to true)) {
            val m = shadersModel(values = mapOf("nx_shader" to "None"), tag = "NDS")
            m.setFrontend(FrontendOptions.defaults("NDS") + (NdsOptions.SHADER_SCREENS to screens), emptyList(), plainLocked, "NDS")
            m.press(NxButton.A)   // the Shader row
            m.select(1); m.press(NxButton.A)   // CRT
            m.select(2); m.press(NxButton.A)   // its preview strip
            assertEquals(over, m.touchPreview, screens)
            m.press(NxButton.B)   // back to the list
            assertFalse(m.touchPreview)
        }
    }

    @Test fun a_on_a_preset_uses_it_and_shows_its_preview_stepping_through_the_level() {
        val m = pickerModel()
        m.select(1); m.press(NxButton.A)   // CRT
        m.select(2)
        assertEquals(MenuEffect.SetShader("nx_shader", "slang/crt/crt-royale.slangp"), m.press(NxButton.A))
        assertEquals(PageKind.Adjust("nx_shader"), m.state.page.kind)
        assertEquals("CRT Royale", (m.state.page.rows[0] as MenuRow.Option).valueLabel)
        assertEquals(MenuEffect.SetShader("nx_shader", "nx/line.glslp"), m.press(NxButton.RIGHT))
        assertEquals(MenuEffect.SetShader("nx_shader", "slang/crt/crt-geom.slangp"), m.press(NxButton.RIGHT))   // wraps within CRT
        m.press(NxButton.LEFT)
        assertEquals(MenuEffect.SetShader("nx_shader", "slang/crt/crt-royale.slangp"), m.press(NxButton.LEFT))
        assertEquals(MenuEffect.SetShader("nx_shader", "crt/crt-pie.glslp"), m.press(NxButton.LEFT))
        m.press(NxButton.B)
        assertEquals(PageKind.ShaderBrowse("@CRT"), m.state.page.kind)
        assertEquals(listOf("CRT Geom", "CRT Pie  $IN_USE_MARK", "CRT Royale", "Line"), m.state.page.rows.map { it.label })
    }

    @Test fun b_from_a_preview_highlights_the_preset_stepped_to() {
        val m = pickerModel()
        m.select(1); m.press(NxButton.A)   // CRT
        m.select(2); m.press(NxButton.A)   // CRT Royale, its preview
        m.press(NxButton.RIGHT)            // Line
        m.press(NxButton.B)
        assertEquals(listOf("CRT Geom", "CRT Pie", "CRT Royale", "Line  $IN_USE_MARK"), m.state.page.rows.map { it.label })
        assertEquals(3, m.state.page.selected)
    }

    @Test fun a_level_without_the_preset_in_use_keeps_its_highlight() {
        val m = pickerModel()
        m.select(1); m.press(NxButton.A)   // CRT
        m.select(2); m.press(NxButton.A); m.press(NxButton.B)
        m.press(NxButton.B)                // back on the groups: CRT stays highlighted
        assertEquals(PageKind.ShaderBrowse(""), m.state.page.kind)
        assertEquals(1, m.state.page.selected)
    }

    @Test fun a_preset_row_is_used_and_a_folder_row_opened() {
        val m = pickerModel()
        m.select(1); m.press(NxButton.A)   // CRT
        val preset = m.state.page.rows[0] as MenuRow.Submenu
        assertTrue(preset.usesPreset)
        assertEquals(listOf(Hint(NxButton.A, "Use"), Hint(NxButton.B, "Back")), hintsFor(m.state.page, preset))
        m.press(NxButton.B)
        val folder = m.state.page.rows[1] as MenuRow.Submenu
        assertFalse(folder.usesPreset)
        assertEquals(listOf(Hint(NxButton.A, "Open"), Hint(NxButton.B, "Back")), hintsFor(m.state.page, folder))
    }

    @Test fun a_on_the_preset_in_use_only_shows_its_preview() {
        val m = pickerModel()
        m.select(1); m.press(NxButton.A)
        assertEquals(null, m.press(NxButton.A))
        assertEquals(PageKind.Adjust("nx_shader"), m.state.page.kind)
    }

    @Test fun none_is_used_without_a_preview() {
        val m = pickerModel()
        m.select(0)
        assertEquals(MenuEffect.SetShader("nx_shader", "None"), m.press(NxButton.A))
        assertEquals(PageKind.ShaderBrowse(""), m.state.page.kind)
        assertEquals("None  $IN_USE_MARK", m.state.page.rows[0].label)
    }

    @Test fun the_users_folders_open_a_level_at_a_time() {
        val m = pickerModel()
        m.select(2); m.press(NxButton.A)   // Personal
        assertEquals(listOf("shaders_slang", "mine"), m.state.page.rows.map { it.label })
        m.press(NxButton.A)
        assertEquals("shaders_slang", m.state.page.title)
        m.press(NxButton.A)
        assertEquals(listOf("a", "b"), m.state.page.rows.map { it.label })
        m.select(1)
        assertEquals(MenuEffect.SetShader("nx_shader", "User/shaders_slang/crt/b.slangp"), m.press(NxButton.A))
        assertEquals(MenuEffect.SetShader("nx_shader", "User/shaders_slang/crt/a.slangp"), m.press(NxButton.RIGHT))
        m.press(NxButton.B); m.press(NxButton.B)
        assertEquals(PageKind.ShaderBrowse("User/shaders_slang"), m.state.page.kind)
    }

    @Test fun the_panels_shader_row_opens_the_picker_alone_and_b_goes_back_to_the_panel() {
        val m = plain(InGameMenuModel("Game", 9))
        m.setShaders(mapOf("nx_shader" to "None"), library, emptyList())
        m.openShaderPicker()
        assertEquals(listOf(PageKind.Root, PageKind.ShaderBrowse("")), m.state.stack.map { it.kind })
        assertEquals("None", m.state.page.rows[m.state.page.selected].label.substringBefore("  "))
        assertNull(menuPanes(m.state))   // drawn alone: no root list beside it
        m.press(NxButton.B)
        assertNull(m.state.panelEntry)
    }

    @Test fun the_panels_picker_levels_go_back_one_by_one_then_to_the_panel() {
        val m = plain(InGameMenuModel("Game", 9))
        m.setShaders(mapOf("nx_shader" to "User/shaders_slang/crt/b.slangp"), library, emptyList())
        m.openShaderPicker()
        m.press(NxButton.A)   // into the folder holding the shader in use
        assertEquals(3, m.state.stack.size)
        assertNull(menuPanes(m.state))   // a deeper level is one column too
        assertNull(m.press(NxButton.B))
        assertEquals(PageKind.ShaderBrowse(""), m.state.page.kind)
        assertEquals(MenuEffect.Close, m.press(NxButton.B))
    }

    @Test fun the_menus_own_shader_row_still_goes_back_through_its_pages() {
        val m = plain(InGameMenuModel("Game", 9))
        m.setShaders(mapOf("nx_shader" to "None"), library, emptyList())
        m.openOptions()
        assertNull(m.state.panelEntry)
        m.press(NxButton.B)
        assertEquals(PageKind.Root, m.state.page.kind)
    }

    @Test fun the_picker_opens_on_the_folder_holding_the_shader_in_use() {
        val m = plain(InGameMenuModel("Game", 9))
        m.setShaders(mapOf("nx_shader" to "User/shaders_slang/crt/b.slangp"), library, emptyList())
        m.openShaderPicker()
        assertEquals("Personal", m.state.page.rows[m.state.page.selected].label)
        m.press(NxButton.A)
        assertEquals("shaders_slang", m.state.page.rows[m.state.page.selected].label)
        m.press(NxButton.A); m.press(NxButton.A)
        assertEquals("b  $IN_USE_MARK", m.state.page.rows[m.state.page.selected].label)
    }

    @Test fun the_other_format_of_the_bundled_preset_in_use_is_marked() {
        val m = pickerModel("crt/crt-geom.glslp")
        m.select(1); m.press(NxButton.A)
        assertEquals("CRT Geom  $IN_USE_MARK", m.state.page.rows[0].label)
        assertEquals(0, m.state.page.selected)
    }

    @Test fun adjust_of_a_vanished_param_closes_when_the_preset_changes() {
        val m = shadersModel()
        m.press(NxButton.DOWN); m.press(NxButton.A); m.press(NxButton.A)
        assertEquals(PageKind.Adjust("nx_shader_param_SCAN"), m.state.page.kind)
        m.setShaders(mapOf("nx_shader" to "nx/line.glslp"), presets, emptyList())
        assertEquals(PageKind.ShaderParams, m.state.page.kind)
    }

    private val bootFps = Ps2PatchGroup("60 FPS", bootOnly = true)
    private val wide = Ps2PatchGroup("Widescreen 16:9", bootOnly = false)

    /** A PS2 game with [groups] listed; the panel on its Patches tab, the focus on its tab row. */
    private fun patchesModel(vararg groups: Ps2PatchGroup, on: Set<String> = emptySet()): InGameMenuModel = model().apply {
        patchesAvailable = true
        setPatches(Ps2PatchSet.start(on).withGroups(groups.toList()))
        press(NxButton.UP)
        toTab(GamePanelTab.PATCHES)
    }

    @Test fun patches_tab_shows_only_when_available() {
        val m = model()
        m.setPatches(Ps2PatchSet.EMPTY)
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)
        m.patchesAvailable = true
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.PATCHES), m.panelState().tabs)
        assertEquals("Loading the game's patches…", m.panelState().patchesText)
        m.netplay = true
        m.refresh()
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)
    }

    @Test fun turning_patches_off_moves_the_panel_off_the_patches_tab() {
        val m = patchesModel(wide)
        assertEquals(GamePanelTab.PATCHES, m.state.panelTab)
        m.patchesAvailable = false
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)
    }

    @Test fun a_patch_tap_emits_set_patch_by_name() {
        val m = patchesModel(wide, bootFps)
        m.press(NxButton.DOWN); m.press(NxButton.DOWN)                // the second row
        assertEquals(MenuEffect.SetPatch("60 FPS", true), m.press(NxButton.A))
        assertEquals(PatchRow("60 FPS", "Takes effect after Reset", true), m.panelState().patches[1])
        assertNull(m.panelEvent(GamePanelEvent.SetPatch(1, on = true)))   // already on
        assertEquals(MenuEffect.SetPatch("Widescreen 16:9", true), m.panelEvent(GamePanelEvent.SetPatch(0, on = true)))
    }

    @Test fun reset_button_appears_when_a_note_is_shown() {
        val m = patchesModel(wide, on = setOf("Widescreen 16:9"))
        assertFalse(m.panelState().patchesReset)
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.SetPatch("Widescreen 16:9", false), m.press(NxButton.A))
        assertTrue(m.panelState().patchesReset)
        m.press(NxButton.DOWN)                                           // the Reset game row
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
        m.press(NxButton.A)
        assertEquals(PageKind.ResetGame, m.state.page.kind)
        assertNull(m.press(NxButton.B))                                  // back on the row that asked, by B or Cancel
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
        m.press(NxButton.A)
        m.press(NxButton.RIGHT); assertNull(m.press(NxButton.A))
        assertEquals(PageKind.Root, m.state.page.kind)
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
    }

    @Test fun the_reset_shortcut_comes_back_to_the_list_after_the_panel_asked() {
        val m = patchesModel(wide, on = setOf("Widescreen 16:9"))
        m.press(NxButton.DOWN); m.press(NxButton.A); m.press(NxButton.DOWN); m.press(NxButton.A); m.press(NxButton.B)
        m.openResetDialog(closesOnCancel = false)
        m.press(NxButton.B)
        assertNull(m.state.panelFocus)
    }

    private val dHealth = CheatEntry("Infinite health", "1", "Built-in: Infinite health", enabled = false)
    private val dFps = CheatEntry("60FPS", "2", "Built-in: 60FPS", enabled = false)
    private val dMoon = CheatEntry("Moon jump", "3", "Built-in: Moon jump", enabled = false)

    /** A Dolphin game with [groups] listed and [entries] as its cheats; the panel on [tab], the focus on its tab row. */
    private fun dolphinModel(tab: GamePanelTab, groups: List<Ps2PatchGroup>, vararg entries: CheatEntry): InGameMenuModel = model().apply {
        dolphinPatchCodes = true
        cheatsAvailable = true
        patchesAvailable = true
        setPatches(Ps2PatchSet.start(emptySet()).withGroups(groups).copy(resetNotes = false))
        setCheats(entries.toList(), "Cheats/GC", "x.cht")
        press(NxButton.UP)
        toTab(tab)
    }

    @Test fun a_cheats_tab_toggle_carries_the_cheat_set_index() {
        // the hidden code sits before the visible "Moon jump" (set index 2) and "Infinite health" (0) sits before it
        val m = dolphinModel(GamePanelTab.CHEATS, emptyList(), dHealth, dFps, dMoon)
        assertEquals(listOf("Infinite health", "Moon jump"), m.panelState().cheats.map { it.name })
        m.press(NxButton.DOWN); m.press(NxButton.DOWN)
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
        assertEquals(MenuEffect.SetCheat(2, true), m.press(NxButton.A))
        assertEquals(listOf(false, true), m.panelState().cheats.map { it.on })
        // a tap on the row asks the same, and the focus follows it
        val tap = GamePanelModel.cheatEvent(0, m.panelState().cheats)
        assertEquals(GamePanelEvent.SetCheat(0, on = true), tap)
        assertEquals(MenuEffect.SetCheat(0, true), m.panelEvent(tap!!))
        assertEquals(PanelFocus.Item(0), m.state.panelFocus)
    }

    @Test fun a_patches_tab_code_row_toggles_the_cheat() {
        val m = dolphinModel(GamePanelTab.PATCHES, listOf(Ps2PatchGroup("Fix", bootOnly = false)), dHealth, dFps, dMoon)
        assertEquals(listOf("Fix", "60FPS"), m.panelState().patches.map { it.name })
        m.press(NxButton.DOWN); m.press(NxButton.DOWN)
        assertEquals(MenuEffect.SetCheat(1, true), m.press(NxButton.A))
        assertTrue(m.panelState().patches[1].on)
        assertTrue(m.panelState().cheats.none { it.name == "60FPS" })
        assertEquals(MenuEffect.SetCheat(1, false), m.panelEvent(GamePanelEvent.SetPatch(1, on = false)))
        assertEquals(MenuEffect.SetPatch("Fix", true), m.panelEvent(GamePanelEvent.SetPatch(0, on = true)))
    }

    @Test fun the_hosts_launch_notes_reach_the_patches_tab() {
        val m = dolphinModel(GamePanelTab.PATCHES, listOf(Ps2PatchGroup("Widescreen", bootOnly = false)), dHealth)
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.SetPatch("Widescreen", true), m.press(NxButton.A))
        assertEquals("", m.panelState().patches[0].note)
        m.launchNotes = DolphinPatches.GameCubeSwitches().group("Widescreen", wasOn = false)
        assertEquals(DolphinPatches.NEXT_AREA_NOTE, m.panelState().patches[0].note)
    }

    @Test fun dolphin_has_no_reset_row_and_says_no_patches() {
        val m = dolphinModel(GamePanelTab.PATCHES, emptyList(), dHealth)
        assertEquals(GamePanelModel.NO_PATCHES_DOLPHIN, m.panelState().patchesText)
        assertFalse(m.panelState().patchesReset)
        val n = dolphinModel(GamePanelTab.PATCHES, listOf(Ps2PatchGroup("Fix", bootOnly = false)), dHealth)
        n.press(NxButton.DOWN)
        assertEquals(MenuEffect.SetPatch("Fix", true), n.press(NxButton.A))
        assertFalse(n.panelState().patchesReset)
    }

    private val lives = CheatEntry("Infinite Lives", "01", "Infinite Lives", enabled = false)
    private val score = CheatEntry("Max Score", "02", "(GameShark) Max Score", enabled = true)

    /** A core that takes cheats, with [entries] resolved; the panel on its Cheats tab, the focus on its tab row. */
    private fun cheatsModel(vararg entries: CheatEntry, expected: String = "Tetris.gb.cht"): InGameMenuModel = model().apply {
        cheatsAvailable = true
        setCheats(entries.toList(), "Cheats/GB", expected)
        press(NxButton.UP)                                   // the tab row
        toTab(GamePanelTab.CHEATS)
    }

    @Test fun cheats_tab_shows_only_for_a_core_that_takes_cheats() {
        val m = model()
        m.setCheats(listOf(lives), "Cheats/GB", "Tetris.gb.cht")
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)   // the core ignores cheats
        m.cheatsAvailable = true
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.CHEATS), m.panelState().tabs)
        m.setCheats(emptyList(), "Cheats/GB", "Tetris.gb.cht")
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.CHEATS), m.panelState().tabs)   // none: still there, to say how
    }

    @Test fun cheats_tab_sits_after_achievements_and_before_players() {
        val m = model().also { it.cheatsAvailable = true }
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED)), 1 to 1, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.ACHIEVEMENTS, GamePanelTab.CHEATS, GamePanelTab.PLAYERS), m.panelState().tabs)
    }

    @Test fun no_cheats_tab_in_netplay() {
        val m = model().also { it.cheatsAvailable = true }
        m.netplay = true
        m.refresh()
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)
    }

    @Test fun cheats_tab_lists_one_row_per_cheat_with_its_source() {
        val m = cheatsModel(lives, score)
        assertEquals(listOf(CheatRow("Infinite Lives", "", false), CheatRow("Max Score", "GameShark", true)), m.panelState().cheats)
    }

    @Test fun a_on_a_cheat_row_flips_it_and_emits_set_cheat() {
        val m = cheatsModel(lives, score)
        m.press(NxButton.DOWN)                                       // the first cheat
        assertEquals(PanelFocus.Item(0), m.state.panelFocus)
        assertEquals(MenuEffect.SetCheat(0, true), m.press(NxButton.A))
        assertTrue(m.panelState().cheats[0].on)
        assertEquals(MenuEffect.SetCheat(0, false), m.press(NxButton.A))
        assertFalse(m.panelState().cheats[0].on)
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.SetCheat(1, false), m.press(NxButton.A))
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
        assertEquals(GamePanelTab.CHEATS, m.state.panelTab)
    }

    @Test fun a_tap_on_a_cheat_row_flips_it_and_moves_the_focus_there() {
        val m = cheatsModel(lives, score)
        m.press(NxButton.DOWN)
        val tap = GamePanelModel.cheatEvent(1, m.panelState().cheats)
        assertEquals(GamePanelEvent.SetCheat(1, on = false), tap)
        assertEquals(MenuEffect.SetCheat(1, false), m.panelEvent(tap!!))
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
        assertFalse(m.panelState().cheats[1].on)
        assertNull(m.panelEvent(GamePanelEvent.SetCheat(1, on = false)))   // already off
        assertNull(m.panelEvent(GamePanelEvent.SetCheat(5, on = true)))    // past the list
    }

    @Test fun setCheats_refreshes_the_panel_rows() {
        val m = cheatsModel()                                        // opened before the files loaded
        assertEquals(emptyList(), m.panelState().cheats)
        m.setCheats(listOf(lives, score), "Cheats/GB", "Tetris.gb.cht")
        assertEquals(listOf("Infinite Lives", "Max Score"), m.panelState().cheats.map { it.name })
        m.press(NxButton.DOWN); m.press(NxButton.DOWN)
        // A toggle from elsewhere (the dual-screen panel) comes back as the host's set: the focus stays.
        m.setCheats(listOf(lives, score.copy(enabled = false)), "Cheats/GB", "Tetris.gb.cht")
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
        assertFalse(m.panelState().cheats[1].on)
    }

    @Test fun empty_cheats_tab_says_how_to_add_them() {
        val m = cheatsModel()
        assertEquals(
            "No cheats for this game.\nDownload them with Apps → Cheats & Patches, or add a RetroArch .cht file as Cheats/GB/Tetris.gb.cht.",
            m.panelState().noCheatsText,
        )
        m.press(NxButton.DOWN)                                       // nothing to focus
        assertEquals(PanelFocus.Tabs, m.state.panelFocus)
        assertNull(m.press(NxButton.A))
        assertEquals(PageKind.Root, m.state.page.kind)               // the tab opens no page
    }

    private fun InGameMenuModel.labels() = state.page.rows.map { it.label }

    @Test fun a_single_disc_game_shows_no_disc_row() {
        val m = model()
        m.setDiscs(current = 0, count = 1)
        assertEquals(listOf("Continue", "Save", "Load", "Reset", "Options", "Quit"), m.labels())
        m.setDiscs(current = 0, count = 0)   // the core has no disk control
        assertEquals(listOf("Continue", "Save", "Load", "Reset", "Options", "Quit"), m.labels())
    }

    @Test fun a_multi_disc_game_shows_disc_n_of_m_under_continue_and_cycles_it() {
        val m = model()
        m.setDiscs(current = 0, count = 2)
        assertEquals(listOf("Continue", "Disc", "Save", "Load", "Reset", "Options", "Quit"), m.labels())
        val row = assertIs<MenuRow.Option>(m.state.page.rows[1])
        assertEquals(InGameMenuModel.DISC_KEY, row.key)
        assertEquals("1/2", row.valueLabel)
        assertEquals("", row.info); assertEquals(InGameMenuModel.DISC_INFO, row.detail)   // compact, its text behind A Info
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.ChangeDisc(1), m.press(NxButton.RIGHT))
        assertEquals("2/2", assertIs<MenuRow.Option>(m.state.page.rows[1]).valueLabel)
        assertEquals(MenuEffect.ChangeDisc(0), m.press(NxButton.RIGHT))   // wraps
        assertEquals(MenuEffect.ChangeDisc(1), m.press(NxButton.LEFT))
        assertEquals(1, m.state.page.selected)                             // still on the Disc row
        assertNull(m.press(NxButton.A))                                    // A shows the row's info, no effect
        assertEquals(PageKind.Message, m.state.page.kind)
        assertEquals(InGameMenuModel.DISC_INFO, m.state.page.footer)
    }

    @Test fun the_disc_row_appearing_keeps_the_selected_row() {
        val m = model()
        m.press(NxButton.DOWN)                                             // Save
        m.setDiscs(current = 2, count = 3)
        assertEquals("Save", m.state.page.rows[m.state.page.selected].label)
        assertEquals("3/3", assertIs<MenuRow.Option>(m.state.page.rows[1]).valueLabel)
        assertEquals(MenuEffect.SaveSlot(3), m.press(NxButton.A))          // slot 2 (0-based) from model(), 1-based in the effect
    }

    // ---- the game panel on the root's right side

    private fun InGameMenuModel.toTab(tab: GamePanelTab): InGameMenuModel {
        repeat(3) { if (state.panelTab != tab) press(NxButton.R1) }
        assertEquals(tab, state.panelTab)
        return this
    }

    @Test fun root_has_no_second_screen_or_players_row() {
        val m = model()
        m.setSecondScreen(connected = true)
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        assertEquals(listOf("Continue", "Save", "Load", "Reset", "Options", "Quit"), m.labels())
    }

    @Test fun the_tab_row_steps_tabs_sideways_and_goes_down_into_the_tab() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        m.press(NxButton.UP)                                 // the tab row
        m.press(NxButton.RIGHT); assertEquals(GamePanelTab.PLAYERS, m.state.panelTab)
        assertEquals(PanelFocus.Tabs, m.state.panelFocus)
        m.press(NxButton.DOWN); assertEquals(PanelFocus.Item(0), m.state.panelFocus)   // Player 1
        m.press(NxButton.UP); m.press(NxButton.LEFT)
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)
        m.press(NxButton.DOWN)
        assertNull(m.state.panelFocus)                       // the Menu tab: down to its words
        m.press(NxButton.UP); m.press(NxButton.A)
        assertNull(m.state.panelFocus)                       // A on the Menu tab: its words too
    }

    @Test fun b_on_another_tab_comes_back_to_the_menu_words() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        m.panelEvent(GamePanelEvent.SelectTab(GamePanelTab.PLAYERS))   // a tap: no focus
        assertNull(m.state.panelFocus)
        m.press(NxButton.DOWN); assertEquals(PanelFocus.Item(0), m.state.panelFocus)   // no focus there reads as the tab row
        assertNull(m.press(NxButton.B))
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)
        assertNull(m.state.panelFocus)
        assertEquals(MenuEffect.Close, m.press(NxButton.B))  // B again resumes, as ever
    }

    @Test fun right_on_save_does_not_enter_panel() {
        val m = model()
        m.press(NxButton.DOWN)                               // Save
        m.press(NxButton.RIGHT)
        assertNull(m.state.panelFocus)
        assertEquals(3, m.state.slotIndex)                   // RIGHT still steps the slot
    }

    @Test fun right_on_the_disc_row_still_changes_the_disc() {
        val m = model()
        m.setDiscs(current = 0, count = 2)
        m.press(NxButton.DOWN)                               // Disc
        assertEquals(MenuEffect.ChangeDisc(1), m.press(NxButton.RIGHT))
        assertNull(m.state.panelFocus)
    }

    @Test fun l1_r1_switch_tabs() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED)), 1 to 1, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.ACHIEVEMENTS, GamePanelTab.PLAYERS), m.panelState().tabs)
        // From the words too: another tab hides them, so the focus goes to the tab row.
        m.press(NxButton.R1); assertEquals(GamePanelTab.ACHIEVEMENTS, m.state.panelTab)
        assertEquals(PanelFocus.Tabs, m.state.panelFocus)
        m.press(NxButton.R1); assertEquals(GamePanelTab.PLAYERS, m.state.panelTab)
        m.press(NxButton.R1); assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)   // wraps
        m.press(NxButton.L1); assertEquals(GamePanelTab.PLAYERS, m.state.panelTab)
        m.press(NxButton.B); assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)
        assertNull(m.state.panelFocus)
    }

    @Test fun b_leaves_panel() {
        val m = model()
        m.press(NxButton.UP)                                 // Continue → the tab row
        assertNull(m.press(NxButton.B))
        assertNull(m.state.panelFocus)
        assertEquals(MenuEffect.Close, m.press(NxButton.B))   // B again closes the menu, as ever
    }

    @Test fun resetTileOpensDialog() {
        val m = model()
        assertNull(m.panelEvent(GamePanelEvent.Reset))
        assertEquals(PageKind.ResetGame, m.state.page.kind)
        assertEquals("Reset game?", m.state.page.title)
        assertEquals("Progress since your last save will be lost.", m.state.page.footer)
        assertEquals(listOf("Reset", "Cancel"), m.state.page.rows.map { it.label })
        assertEquals(PageKind.ResetGame, menuDialog(m.state).dialog?.kind)   // drawn as a dialog over the root
        assertEquals(PageKind.Root, menuDialog(m.state).under.page.kind)
        // Cancel: back on the root, nothing done.
        assertNull(m.activate(1))
        assertEquals(PageKind.Root, m.state.page.kind)
        assertEquals(1, m.state.stack.size)
        // Reset resets (the host closes the menu).
        m.panelEvent(GamePanelEvent.Reset)
        assertEquals(MenuEffect.ResetGame, m.activate(0))
        // B on the dialog is Cancel too.
        m.panelEvent(GamePanelEvent.Reset)
        assertNull(m.press(NxButton.B))
        assertEquals(PageKind.Root, m.state.page.kind)
    }

    @Test fun openResetDialog_opens_the_confirm_on_the_root() {
        // A Reset binding: the menu opened for the dialog, so Cancel and B resume the game.
        val m = model()
        m.openResetDialog(closesOnCancel = true)
        assertEquals(PageKind.ResetGame, m.state.page.kind)
        assertEquals(2, m.state.stack.size)
        m.openResetDialog(closesOnCancel = true)             // a second Reset press: still one dialog
        assertEquals(2, m.state.stack.size)
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.Close, m.press(NxButton.A))  // Cancel by pad
        val b = model()
        b.openResetDialog(closesOnCancel = true)
        assertEquals(MenuEffect.Close, b.press(NxButton.B))
        val t = model()
        t.openResetDialog(closesOnCancel = true)
        assertEquals(MenuEffect.Close, t.activate(1))        // Cancel by tap
        val r = model()
        r.openResetDialog(closesOnCancel = true)
        assertEquals(MenuEffect.ResetGame, r.press(NxButton.A))
    }

    @Test fun the_reset_tile_dialog_cancels_back_to_the_root() {
        val m = model()
        m.openResetDialog(closesOnCancel = true)
        assertEquals(MenuEffect.Close, m.press(NxButton.B))
        // The menu's own tile (the binding's flag does not carry over): Cancel and B come back to the root.
        val t = model()
        t.panelEvent(GamePanelEvent.Reset)
        assertNull(t.press(NxButton.B))
        assertEquals(PageKind.Root, t.state.page.kind)
        t.panelEvent(GamePanelEvent.Reset)
        assertNull(t.activate(1))
        assertEquals(PageKind.Root, t.state.page.kind)
        // Opened from the menu already up (no flag): back to the root too.
        t.openResetDialog()
        assertNull(t.press(NxButton.B))
        assertEquals(PageKind.Root, t.state.page.kind)
    }

    @Test fun netplay_has_no_reset_or_speed() {
        val m = model()
        m.netplay = true; m.refresh()
        assertTrue(m.panelState().shortcuts.isEmpty())
        m.openResetDialog()
        assertEquals(PageKind.Root, m.state.page.kind)
        assertNull(m.panelEvent(GamePanelEvent.Reset))
        assertEquals(PageKind.Root, m.state.page.kind)
    }

    @Test fun a_tap_on_the_panel_leaves_the_focus_on_the_list() {
        val m = model()
        m.cheatsAvailable = true
        m.setCheats(listOf(lives), "Cheats/GB", "Tetris.gb.cht")
        m.panelEvent(GamePanelEvent.SelectTab(GamePanelTab.CHEATS))
        assertNull(m.state.panelFocus)
    }

    @Test fun a_on_an_achievement_row_opens_its_details_and_b_closes_them() {
        val m = model()
        m.setAchievements(listOf(ach(2, RaAchievementState.LOCKED, "Zed"), ach(1, RaAchievementState.UNLOCKED, "Alpha")), 1 to 2, RaSortOrder.TITLE_AZ, emptySet(), BADGES)
        m.press(NxButton.RIGHT); m.toTab(GamePanelTab.ACHIEVEMENTS)
        assertEquals(listOf("Alpha", "Zed"), m.panelState().achievements.map { it.title })   // the chosen order
        m.press(NxButton.DOWN); m.press(NxButton.DOWN)
        assertNull(m.press(NxButton.A))
        assertEquals(PageKind.Root, m.state.page.kind)                 // in the tab, no page of its own
        assertEquals(2, m.state.achievementDetail)
        assertEquals("Zed", m.panelState().achievementDetail?.title)
        assertNull(m.press(NxButton.UP)); assertNull(m.press(NxButton.A)); assertNull(m.press(NxButton.RIGHT))   // the details take no other key
        assertEquals(2, m.state.achievementDetail)
        assertNull(m.press(NxButton.B))
        assertNull(m.state.achievementDetail)
        assertNull(m.panelState().achievementDetail)
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)           // back on its row
        assertEquals(GamePanelTab.ACHIEVEMENTS, m.state.panelTab)
    }

    @Test fun page_push_resets_panel_focus_and_closes_the_details() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED)), 1 to 1, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.intoAchievements(); m.press(NxButton.A)
        assertEquals(1, m.state.achievementDetail)
        m.openResetDialog()                                   // a Reset binding over the open menu
        assertNull(m.state.panelFocus)
        assertNull(m.state.achievementDetail)
        m.press(NxButton.B)
        assertEquals(PageKind.Root, m.state.page.kind)
        assertNull(m.state.panelFocus)                       // back on the list, not in the panel
        assertNull(m.state.achievementDetail)
        assertEquals(GamePanelTab.ACHIEVEMENTS, m.state.panelTab)
    }

    @Test fun a_tap_on_the_list_leaves_panel_and_close_resets_it() {
        val m = model()
        m.press(NxButton.RIGHT)
        m.select(3)
        assertNull(m.state.panelFocus)
        m.press(NxButton.RIGHT)
        assertEquals(MenuEffect.Close, m.press(NxButton.MENU))
        assertNull(m.state.panelFocus)
    }

    @Test fun losing_the_achievements_tab_moves_the_focus_to_shortcuts() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.LOCKED)), 1 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.press(NxButton.UP); m.toTab(GamePanelTab.ACHIEVEMENTS); m.press(NxButton.DOWN)
        assertEquals(PanelFocus.Item(0), m.state.panelFocus)
        m.setAchievementsAvailable(false)                    // signed out mid-menu
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)
        assertEquals(GamePanelTab.SHORTCUTS, m.panelState().tab)
        assertEquals(PanelFocus.Tabs, m.state.panelFocus)    // no tiles on the Menu tab: the tab row
    }

    @Test fun root_rows_beside_the_panel_lead_with_a_panel_hint() {
        val m = model()
        m.setDiscs(current = 0, count = 2)
        fun hints() = hintsFor(m.state.page, m.state.page.rows[m.state.page.selected], panelFocus = m.state.panelFocus, panelTab = m.state.panelTab)
        assertEquals(listOf(Hint(NxButton.A, "Select"), Hint(NxButton.B, "Resume")), hints())   // Continue: no tiles to enter
        m.press(NxButton.DOWN)                               // Disc: ◄► changes the disc
        assertEquals(Hint(NxButton.LEFT, "Change"), hints().first())
        m.press(NxButton.DOWN)                               // Save: the slot card
        assertEquals(Hint(NxButton.LEFT, "Slot"), hints().first())
        m.press(NxButton.UP); m.press(NxButton.UP)           // Continue again
        assertEquals(listOf(Hint(NxButton.A, "Select"), Hint(NxButton.B, "Resume")), hints())
    }

    @Test fun the_options_row_previews_the_options_page() {
        val m = model()
        m.setDiscs(current = 0, count = 2)
        for (label in listOf("Continue", "Disc", "Save", "Load", "Quit")) {
            m.select(m.labels().indexOf(label))
            assertNull(m.state.preview, label)
        }
        val options = m.labels().indexOf("Options")
        m.select(options)
        val preview = m.state.preview!!
        assertEquals(PageKind.Options, preview.kind)
        // Not the panel: L1/R1 leave its tab alone.
        m.press(NxButton.R1)
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)
        // A opens the same page, the first category highlighted; the root underneath previews nothing.
        assertNull(m.press(NxButton.A))
        assertEquals(preview.rows, m.state.page.rows)
        assertEquals(0, m.state.page.selected)
        assertNull(m.state.preview)
        // B back to the root on Options, its preview again.
        m.press(NxButton.B)
        assertEquals(listOf(PageKind.Root), m.state.stack.map { it.kind })
        assertEquals(options, m.state.page.selected)
        assertEquals(preview, m.state.preview)
    }

    @Test fun a_tap_on_a_preview_row_opens_the_options_page_on_it() {
        val m = model()
        assertNull(m.tapPreview(1))                          // Continue: no preview, nothing opens
        assertEquals(1, m.state.stack.size)
        m.select(m.labels().indexOf("Options"))
        val emulator = m.state.preview!!.rows.indexOfFirst { it.label == "Emulator" }
        assertNull(m.tapPreview(emulator))
        assertEquals(listOf(PageKind.Root, PageKind.Options), m.state.stack.map { it.kind })
        assertEquals(emulator, m.state.page.selected)
        // nxTap's second call finds the page open: nothing changes.
        assertNull(m.tapPreview(emulator))
        assertEquals(PageKind.Options, m.state.page.kind)
    }

    @Test fun the_options_row_hints_open_and_resume_without_the_panel_hint() {
        val m = model()
        m.select(m.labels().indexOf("Options"))
        assertEquals(listOf(Hint(NxButton.A, "Open"), Hint(NxButton.B, "Resume")),
            hintsFor(m.state.page, m.state.page.rows[m.state.page.selected], panelFocus = m.state.panelFocus, panelTab = m.state.panelTab))
        m.press(NxButton.A)
        assertEquals(Hint(NxButton.B, "Back"), hintsFor(m.state.page, m.state.page.rows[0]).last())
    }

    @Test fun the_panel_state_is_reused_until_an_input_changes() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        val first = m.panelState()
        assertTrue(first === m.panelState())
        m.setPlayers(listOf(p1, PlayerSlotRow("k2", "Xbox Wireless Controller", connected = true)), listOf(padA, padB))
        assertEquals("Xbox Wireless Controller", m.panelState().players[1].name)
        m.press(NxButton.UP)                                 // Continue → the tab row
        assertEquals(PanelFocus.Tabs, m.panelState().focus)
    }

    @Test fun panel_only_changes_still_change_the_state() {
        // The host publishes the state after each change; an equal value would not redraw the panel.
        val m = model()
        var before = m.state
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        assertTrue(before != m.state); before = m.state
        m.setSecondScreen(connected = true)
        assertTrue(before != m.state); before = m.state
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED)), 1 to 1, RaSortOrder.DEFAULT, emptySet(), BADGES)
        assertTrue(before != m.state); before = m.state
        m.setAchievementsAvailable(false)
        assertTrue(before != m.state); before = m.state
        m.setPanelHeader(GamePanelHeader("Tetris", null, "GBA", 2L, null, "12:00", 50))
        assertTrue(before != m.state)
        assertEquals(listOf("Continue", "Save", "Load", "Reset", "Options", "Quit"), m.labels())   // the pages themselves did not change
    }

    @Test fun a_tab_tap_selects_it() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        assertNull(m.panelEvent(GamePanelEvent.SelectTab(GamePanelTab.PLAYERS)))
        assertEquals(GamePanelTab.PLAYERS, m.state.panelTab)
        m.panelEvent(GamePanelEvent.SelectTab(GamePanelTab.ACHIEVEMENTS))   // no set: not shown, so ignored
        assertEquals(GamePanelTab.PLAYERS, m.state.panelTab)
    }

    @Test fun panel_hints_name_tabs_select_and_back() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        m.press(NxButton.UP)                                 // the tab row
        assertEquals(listOf(Hint(NxButton.L1, "Tab"), Hint(NxButton.B, "Back"), Hint(NxButton.R1, "Tab")),
            hintsFor(m.state.page, m.state.page.rows[0], panelFocus = m.state.panelFocus, panelTab = m.state.panelTab))
        m.toTab(GamePanelTab.PLAYERS)                        // its tab row opens nothing
        assertEquals(listOf(Hint(NxButton.L1, "Tab"), Hint(NxButton.B, "Back"), Hint(NxButton.R1, "Tab")),
            hintsFor(m.state.page, m.state.page.rows[0], panelFocus = m.state.panelFocus, panelTab = m.state.panelTab))
        m.press(NxButton.DOWN)
        assertEquals(
            listOf(Hint(NxButton.L1, "Tab"), Hint(NxButton.A, "Change"), Hint(NxButton.B, "Back"), Hint(NxButton.R1, "Tab")),
            hintsFor(m.state.page, m.state.page.rows[0], panelFocus = m.state.panelFocus, panelTab = m.state.panelTab),
        )
    }

    @Test fun achievement_hints_follow_the_focus_and_the_details() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.LOCKED)), 1 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        fun hints() = hintsFor(
            m.state.page, m.state.page.rows[0], panelFocus = m.state.panelFocus, panelTab = m.state.panelTab,
            achievementDetail = m.state.achievementDetail != null, lockedOnly = m.state.achievementsLockedOnly,
        )
        m.press(NxButton.UP); m.toTab(GamePanelTab.ACHIEVEMENTS)
        assertEquals(listOf(Hint(NxButton.L1, "Tab"), Hint(NxButton.Y, "Locked only"), Hint(NxButton.B, "Back"), Hint(NxButton.R1, "Tab")), hints())
        m.press(NxButton.Y)
        assertEquals(listOf(Hint(NxButton.L1, "Tab"), Hint(NxButton.Y, "Show all"), Hint(NxButton.B, "Back"), Hint(NxButton.R1, "Tab")), hints())
        m.press(NxButton.Y)
        m.press(NxButton.DOWN)
        assertEquals(
            listOf(
                Hint(NxButton.L1, "Tab"), Hint(NxButton.A, "Open"), Hint(NxButton.Y, "Locked only"), Hint(NxButton.X, "Mute"),
                Hint(NxButton.B, "Back"), Hint(NxButton.R1, "Tab"),
            ),
            hints(),
        )
        m.press(NxButton.A)
        assertEquals(listOf(Hint(NxButton.L1, "Tab"), Hint(NxButton.X, "Mute"), Hint(NxButton.B, "Back"), Hint(NxButton.R1, "Tab")), hints())
    }

    private val BADGES = mapOf("b1.png" to "content://b1", "b2_lock.png" to "content://b2l")
    private fun ach(id: Int, state: RaAchievementState, title: String = "A$id", points: Int = 5) =
        RaAchievement(id, title, "desc $id", points, "b$id", state, if (state == RaAchievementState.LOCKED) null else 100L, "3/10", 30f, 50f, null)

    /** Into the Achievements tab, on its first row. */
    private fun InGameMenuModel.intoAchievements(): InGameMenuModel {
        press(NxButton.UP); toTab(GamePanelTab.ACHIEVEMENTS); press(NxButton.DOWN)
        assertEquals(PanelFocus.Item(0), state.panelFocus)
        return this
    }

    @Test fun options_has_no_achievements_row() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.LOCKED)), 1 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        repeat(4) { m.press(NxButton.DOWN) }; m.press(NxButton.A)   // Options
        assertEquals(PLAIN_OPTIONS, m.state.page.rows.map { it.label })
    }

    @Test fun the_achievements_tab_shows_with_a_set_and_the_header_counts_it() {
        val m = model()
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.LOCKED)), 1 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.ACHIEVEMENTS), m.panelState().tabs)
        assertEquals(1 to 2, m.panelState().header.ra)
        m.setAchievementsAvailable(false)
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)
        assertNull(m.panelState().header.ra)
    }

    @Test fun the_achievements_tab_lists_sorted_rows_y_filters_locked_and_x_mutes() {
        val m = model()
        m.setAchievements(listOf(ach(2, RaAchievementState.LOCKED, "Zed"), ach(1, RaAchievementState.UNLOCKED, "Alpha"), ach(3, RaAchievementState.PENDING, "Mid")), 2 to 3, RaSortOrder.TITLE_AZ, setOf(2), BADGES)
        m.intoAchievements()
        assertEquals(listOf("Alpha", "Mid", "Zed"), m.panelState().achievements.map { it.title })
        assertEquals(setOf(2), m.panelState().mutedAchievements)                // Zed's row marked Muted
        assertNull(m.press(NxButton.Y))
        assertTrue(m.achievementsLockedOnly)
        assertEquals(listOf("Zed"), m.panelState().achievements.map { it.title })
        assertEquals(PanelFocus.Item(0), m.state.panelFocus)                    // Alpha went: the row at its place
        assertEquals(MenuEffect.ToggleMute(2), m.press(NxButton.X))
        assertEquals(emptySet(), m.panelState().mutedAchievements)               // flipped now; the host persists it
        assertFalse(m.isMuted(2))
        m.press(NxButton.Y)
        assertEquals(3, m.panelState().achievements.size)
        assertEquals(PanelFocus.Item(2), m.state.panelFocus)                    // still on Zed
    }

    @Test fun locked_only_leaving_no_rows_says_everything_unlocked_and_y_brings_them_back() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.UNLOCKED)), 2 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.intoAchievements()
        m.press(NxButton.Y)
        assertEquals(emptyList(), m.panelState().achievements)
        assertEquals(InGameMenuModel.NO_LOCKED, m.panelState().achievementsEmptyText)
        assertEquals(PanelFocus.Tabs, m.state.panelFocus)                       // no row left: the tab row
        assertNull(m.press(NxButton.X))                                         // no row to mute
        assertNull(m.press(NxButton.A))                                         // the tab row opens nothing
        assertEquals(PageKind.Root, m.state.page.kind)
        m.press(NxButton.Y)                                                     // Y works on the tab row too
        assertEquals(2, m.panelState().achievements.size)
        assertEquals(PanelFocus.Tabs, m.state.panelFocus)
    }

    @Test fun x_mutes_from_the_details_and_the_details_follow() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.LOCKED)), 1 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.intoAchievements(); m.press(NxButton.DOWN)
        assertNull(m.press(NxButton.A))
        assertEquals(2, m.state.achievementDetail)
        assertEquals(MenuEffect.ToggleMute(2), m.press(NxButton.X))
        assertEquals(setOf(2), m.panelState().mutedAchievements)                // the details' Muted line shows
        assertEquals(2, m.state.achievementDetail)                              // still open
        assertEquals(MenuEffect.ToggleMute(2), m.press(NxButton.X))
        assertEquals(emptySet(), m.panelState().mutedAchievements)
        assertNull(m.press(NxButton.Y))                                         // no filter from the details
        assertFalse(m.achievementsLockedOnly)
        m.press(NxButton.B)
        assertNull(m.state.achievementDetail)
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
        m.press(NxButton.B)
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)                  // B again: the Menu tab, as ever
    }

    // Details longer than the tab are read with the pad: UP and DOWN count as scroll steps, the details staying open on
    // their row, and the next one opened starts from its top.
    @Test fun up_and_down_scroll_the_open_details() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.LOCKED)), 1 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.intoAchievements(); m.press(NxButton.DOWN)
        m.press(NxButton.A)
        assertEquals(0, m.state.detailScrollSeq)
        assertNull(m.press(NxButton.DOWN))
        assertEquals(1 to 1, m.state.detailScrollSeq to m.state.detailScrollDir)
        assertNull(m.press(NxButton.UP))
        assertEquals(2 to -1, m.state.detailScrollSeq to m.state.detailScrollDir)
        assertEquals(2, m.state.achievementDetail)                              // still open
        m.press(NxButton.B)
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)                    // on its row: the presses moved nothing under it
        m.press(NxButton.UP); m.press(NxButton.A)
        assertEquals(1, m.state.achievementDetail)
        assertEquals(0, m.state.detailScrollSeq)
    }

    @Test fun l1_r1_and_menu_close_the_details() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.LOCKED)), 1 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.intoAchievements(); m.press(NxButton.A)
        assertEquals(1, m.state.achievementDetail)
        assertNull(m.press(NxButton.R1))
        assertNull(m.state.achievementDetail)
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)
        m.press(NxButton.R1)
        assertEquals(GamePanelTab.ACHIEVEMENTS, m.state.panelTab)
        assertNull(m.state.achievementDetail)                                   // not open again on the way back
        m.press(NxButton.DOWN); m.press(NxButton.A)
        assertEquals(MenuEffect.Close, m.press(NxButton.MENU))
        assertNull(m.state.achievementDetail)
    }

    @Test fun a_tap_on_an_achievement_row_opens_its_details() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.LOCKED)), 1 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.panelEvent(GamePanelEvent.SelectTab(GamePanelTab.ACHIEVEMENTS))    // a tap: no focus
        assertNull(m.panelEvent(GamePanelEvent.OpenAchievement(2)))
        assertEquals(2, m.state.achievementDetail)
        assertNull(m.state.panelFocus)                                          // a touch player's focus stays nowhere
        assertNull(m.press(NxButton.B))                                         // the tapped Back hint
        assertNull(m.state.achievementDetail)
        assertEquals(GamePanelTab.ACHIEVEMENTS, m.state.panelTab)
        // A stale tap: an achievement the tab no longer lists (filtered out, or not in the set) opens nothing.
        m.press(NxButton.Y)
        m.panelEvent(GamePanelEvent.OpenAchievement(1)); assertNull(m.state.achievementDetail)
        m.panelEvent(GamePanelEvent.OpenAchievement(99)); assertNull(m.state.achievementDetail)
        // With the controller in the tab, the tap moves its focus to the row.
        m.press(NxButton.Y); m.press(NxButton.DOWN)
        assertEquals(PanelFocus.Item(0), m.state.panelFocus)
        m.panelEvent(GamePanelEvent.OpenAchievement(2))
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
        assertEquals(2, m.state.achievementDetail)
    }

    @Test fun the_details_close_once_the_tab_no_longer_lists_them() {
        val m = model()
        val set = listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.LOCKED))
        m.setAchievements(set, 1 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.intoAchievements(); m.press(NxButton.DOWN); m.press(NxButton.A)
        m.setAchievements(set.map { if (it.id == 2) it.copy(state = RaAchievementState.UNLOCKED) else it }, 2 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        assertEquals(2, m.state.achievementDetail)                              // unlocked while open: still listed, still open
        assertEquals(RaAchievementState.UNLOCKED, m.panelState().achievementDetail?.state)
        m.setAchievements(set.take(1), 1 to 1, RaSortOrder.DEFAULT, emptySet(), BADGES)
        assertNull(m.state.achievementDetail)
        assertEquals(PanelFocus.Item(0), m.state.panelFocus)
        m.press(NxButton.A)
        m.setAchievementsAvailable(false)                                       // signed out mid-menu
        assertNull(m.state.achievementDetail)
        assertNull(m.panelState().achievementDetail)
    }

    @Test fun an_unrecognised_game_has_no_achievements_tab() {
        val m = model()
        m.setAchievements(null, null, RaSortOrder.DEFAULT, emptySet(), BADGES)
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)
        m.press(NxButton.R1)
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)
    }

    @Test fun nds_display_page_has_the_ds_screens_then_the_picture_rows_every_console_has() {
        val m = model().openFrontend(values = FrontendOptions.defaults("NDS"), tag = "NDS")
        val labels = m.state.page.rows.map { it.label }
        assertEquals("Layout (portrait)", labels.first())
        assertEquals(listOf("Screen Scaling", "Screen Sharpness", "Overlay", "Offset screen X", "Offset screen Y", "Shaders", "Debug HUD"), labels.takeLast(7))
    }

    /** The DS's [group] page (Display: the screens first). */
    private fun InGameMenuModel.openConsoleSettings(locked: Set<String> = emptySet(), group: OptionGroup = OptionGroup.DISPLAY, tag: String = "NDS"): InGameMenuModel {
        setFrontend(FrontendOptions.defaults(tag), emptyList(), locked, tag, overlayAvailable = false)
        select(4); activate(4)                               // Options page
        assertNull(activate(optionsRow(group.label)))
        assertEquals(PageKind.Settings(group), state.page.kind)
        return this
    }

    @Test fun nds_options_offer_every_group() {
        val m = model()
        m.setFrontend(FrontendOptions.defaults("NDS"), emptyList(), emptySet(), "NDS", overlayAvailable = false)
        m.select(4); m.activate(4)                           // Root → Options
        assertEquals(
            FULL_OPTIONS.toMutableList().apply { add(indexOf("Audio"), "Multiplayer") },   // Local Wireless switches in the game
            m.state.page.rows.map { it.label },
        )
        assertEquals(MenuRow.Submenu("Display", DISPLAY), m.state.page.rows.first())
    }

    /** The in-game Options → group pages' rows for [tag], by group name (every group shown; Multiplayer's rows are all read at launch, so never). */
    private fun inGameGroups(tag: String): Map<String, List<String>> {
        val m = model()
        m.setFrontend(FrontendOptions.defaults(tag), emptyList(), emptySet(), tag)
        m.select(4); m.activate(4)
        assertEquals(FULL_OPTIONS, m.state.page.rows.map { it.label })
        return (OptionGroup.entries - OptionGroup.MULTIPLAYER).associate { g ->
            assertNull(m.activate(m.optionsRow(g.label)))
            val rows = m.state.page.rows.map { it.label }
            m.press(NxButton.B)
            g.label to rows
        }
    }

    private val PICTURE_ROWS = listOf("Screen Scaling", "Screen Sharpness", "Overlay", "Offset screen X", "Offset screen Y", "Shaders", "Debug HUD")
    private val SPEED_ROWS = listOf("Max FF Speed", "Fast Forward Audio", "Rewind", "Rewind Audio")

    @Test fun a_plain_console_groups_its_rows_by_what_they_are_for() {
        assertEquals(
            mapOf(
                "Display" to PICTURE_ROWS,
                "Controls" to listOf("Pad Opacity (landscape)", "Touch Controls", "Shortcuts", "Turbo", "Button Mapping"),
                "Gameplay" to SPEED_ROWS,
                "Audio" to listOf("Audio Resampling Quality", "Audio Buffer", "Fill Audio Gaps"),
            ),
            inGameGroups("GBA"),
        )
    }

    // A row read only when the game starts (FrontendOption.atLaunch) is set in Game Settings or Emulator Settings: the
    // running game's menu shows it dimmed with its value and where to change it, and no press changes it.
    @Test fun rows_read_only_at_launch_show_dimmed_and_take_no_change() {
        for ((tag, group, label) in listOf(Triple("N64", "Display", "Graphics API"), Triple("WII", "Display", "Wii Screen"),
            Triple("GBA", "Audio", "Audio Buffer"), Triple("PSP", "Multiplayer", "Local Wireless"), Triple("WIIU", "Multiplayer", "Local Online"))) {
            val m = model()
            m.setFrontend(FrontendOptions.defaults(tag), emptyList(), emptySet(), tag)
            m.select(4); m.activate(4)
            assertNull(m.activate(m.optionsRow(group)), tag)
            val i = m.state.page.rows.indexOfFirst { it.label == label }
            assertTrue(i >= 0, "$tag $label")
            m.select(i)
            val row = m.optionRow(i)
            assertFalse(row.enabled, tag)
            assertEquals(InGameMenuModel.AT_LAUNCH_LINE, row.info, tag)
            assertEquals(InGameMenuModel.AT_LAUNCH_INFO, row.detail, tag)
            assertTrue(row.valueLabel.isNotEmpty(), tag)
            assertTrue(row.choices.isEmpty(), tag)
            assertNull(m.press(NxButton.RIGHT), tag)
            assertNull(m.press(NxButton.LEFT), tag)
            assertNull(m.press(NxButton.A), tag)
            assertEquals(row, m.optionRow(i), tag)
        }
    }

    // The DS's and 3DS's Local Wireless switch in the game (PSP's, read at launch, shows dimmed).
    @Test fun multiplayer_has_an_in_game_page_where_local_wireless_switches_live() {
        for (tag in listOf("NDS", "3DS", "PSP")) {
            val m = model()
            m.setFrontend(FrontendOptions.defaults(tag), emptyList(), emptySet(), tag)
            m.select(4); m.activate(4)
            assertTrue("Multiplayer" in m.state.page.rows.map { it.label }, tag)
        }
        val m = model()
        m.setFrontend(FrontendOptions.defaults("3DS"), emptyList(), emptySet(), "3DS")
        m.select(4); m.activate(4)
        assertNull(m.activate(m.optionsRow("Multiplayer")))
        assertEquals(listOf("Local Wireless"), m.state.page.rows.map { it.label })
    }

    // Bottom screen (every console) shows on the running game's Display page only while a second display is
    // attached, and changes live like any frontend row; the page follows the display coming and going.
    @Test fun the_bottom_screen_row_shows_with_a_second_display_and_edits_live() {
        val m = model()
        m.setFrontend(FrontendOptions.defaults("GBA"), emptyList(), emptySet(), "GBA")
        m.select(4); m.activate(4)                                         // Options
        assertNull(m.activate(m.optionsRow("Display")))
        assertEquals(PICTURE_ROWS, m.state.page.rows.map { it.label })
        m.setSecondScreen(connected = true)
        assertEquals(listOf("Bottom screen") + PICTURE_ROWS, m.state.page.rows.map { it.label })
        m.select(0)
        assertEquals("System default", m.optionRow(0).valueLabel)
        assertEquals(MenuEffect.SetFrontend(BottomScreenOptions.KEY, "main"), m.stepRow(1))
        assertEquals("Main screen", m.optionRow(0).valueLabel)
        m.setSecondScreen(connected = false)
        assertEquals(PICTURE_ROWS, m.state.page.rows.map { it.label })
    }

    // Every picture row locked: Display still holds Shaders, and Bottom screen while a second display is attached.
    private val pictureLocked = plainLocked + FrontendOptions.table.filter { OptionGroup.of(it.key) == OptionGroup.DISPLAY }.map { it.key }

    @Test fun display_is_offered_for_shaders_where_every_picture_row_is_locked() {
        val m = model()
        m.setFrontend(FrontendOptions.defaults(plainTag), emptyList(), pictureLocked, plainTag)
        m.select(4); m.activate(4)                                         // Options
        assertEquals(PLAIN_OPTIONS, m.state.page.rows.map { it.label })
        assertNull(m.activate(m.optionsRow("Display")))
        assertEquals(listOf("Shaders"), m.state.page.rows.map { it.label })
    }

    // A new lock set while Options is open (Save Changes → Restore defaults, the Wii's sensors once known) brings a
    // group's row back, or takes it away, so it never opens an empty page; the status footer stays.
    @Test fun a_new_lock_set_rebuilds_the_open_options_page() {
        val m = model()   // plainLocked: the plain console's rows locked
        m.select(4); m.activate(4)                                         // Options
        assertEquals(PLAIN_OPTIONS, m.state.page.rows.map { it.label })
        val footer = m.state.page.footer
        m.setFrontend(FrontendOptions.defaults(plainTag), emptyList(), emptySet(), plainTag)
        assertEquals(FULL_OPTIONS, m.state.page.rows.map { it.label })
        assertEquals(footer, m.state.page.footer)
        m.setFrontend(FrontendOptions.defaults(plainTag), emptyList(), plainLocked, plainTag)
        assertEquals(PLAIN_OPTIONS, m.state.page.rows.map { it.label })
        assertEquals(footer, m.state.page.footer)
    }

    @Test fun display_open_on_bottom_screen_and_shaders_keeps_shaders_when_the_display_goes() {
        val m = model()
        m.setFrontend(FrontendOptions.defaults(plainTag), emptyList(), pictureLocked, plainTag)
        m.setSecondScreen(connected = true)
        m.select(4); m.activate(4)                                         // Options
        assertNull(m.activate(m.optionsRow("Display")))
        assertEquals(listOf("Bottom screen", "Shaders"), m.state.page.rows.map { it.label })
        m.setSecondScreen(connected = false)
        assertEquals(DISPLAY, m.state.page.kind)
        assertEquals(listOf("Shaders"), m.state.page.rows.map { it.label })
    }

    @Test fun console_settings_lists_the_ds_rows_and_edits_them_like_frontend_rows() {
        val m = model().openConsoleSettings()
        assertEquals("Display", m.state.page.title)
        assertEquals(
            ConsoleSettings.tableFor("NDS").filter {
                it != BottomScreenOptions.row && !it.atLaunch && it.key != NdsOptions.SCALE_3D && it.key != NdsOptions.SHADER_SCREENS && OptionGroup.of(it.key) == OptionGroup.DISPLAY
            }.map { it.label },
            m.state.page.rows.map { it.label }.dropLast(4),   // then the picture rows the DS screens take, and Shaders
        )
        assertEquals(
            listOf(
                "Layout (portrait)", "Layout (portrait, controller)", "Layout (landscape)", "3D Resolution", "Max Scale", "Big Screen", "Inset Corner", "Inset Size",
                "Inset Opacity", "Screen Scaling", "Screen Sharpness", "Shaders", "Debug HUD",
            ),
            m.state.page.rows.map { it.label },
        )
        assertEquals("Large screen", m.optionRow(0).valueLabel)           // the portrait layout's default
        assertNull(m.press(NxButton.A))                                    // a visual row: A opens its live preview
        assertEquals(MenuEffect.SetFrontend(NdsOptions.LAYOUT_PORTRAIT, "stacked"), m.press(NxButton.RIGHT))
        assertEquals(PageKind.Adjust(NdsOptions.LAYOUT_PORTRAIT), m.state.page.kind)   // a visual row changes in its live preview
        assertEquals("Stacked", m.optionRow(0).valueLabel)
        m.press(NxButton.B)
        assertEquals("Large screen", m.optionRow(1).valueLabel)            // the controller layout's default
        m.select(5)                                                        // Big Screen
        assertNull(m.press(NxButton.A))                                    // its live preview
        assertEquals(MenuEffect.SetFrontend(NdsOptions.BIG_SCREEN, "bottom"), m.press(NxButton.RIGHT))
        assertEquals(PageKind.Adjust(NdsOptions.BIG_SCREEN), m.state.page.kind)
        assertNull(m.press(NxButton.A))                                    // A there does nothing
        assertEquals("Bottom screen", (m.state.page.rows.single() as MenuRow.Option).valueLabel)
        assertEquals(MenuEffect.SetFrontend(NdsOptions.BIG_SCREEN, "top"), m.press(NxButton.LEFT))
        m.press(NxButton.DOWN)                                             // DOWN walks this page's visual rows
        assertEquals(PageKind.Adjust(NdsOptions.PIP_CORNER), m.state.page.kind)
        m.press(NxButton.B)
        assertEquals(DISPLAY, m.state.page.kind)
        assertEquals(6, m.state.page.selected)                             // the owner followed the strip
        assertEquals("Top screen", m.optionRow(5).valueLabel)              // refreshed from the edit
    }

    // The window's screen shapes the DS layout rows: a Fold-shaped screen's landscape row has no Side by side and starts
    // at Large screen; a regular phone's starts at Side by side.
    @Test fun console_settings_follow_the_window_screen() {
        val fold = model().apply { screen = ScreenClass.NEAR_SQUARE_TABLET }.openConsoleSettings()
        val landscape = fold.optionRow(2)
        assertEquals("Layout (landscape)", landscape.label)
        assertEquals("Large screen", landscape.valueLabel)
        assertFalse("Side by side" in landscape.choices)
        fold.select(2)
        fold.press(NxButton.A); fold.press(NxButton.LEFT)                  // its live preview: Large screen back to the last one offered
        assertEquals("Picture in picture", fold.optionRow(0).valueLabel)   // in its live preview
        val phone = model().apply { screen = ScreenClass.REGULAR_PHONE }.openConsoleSettings()
        assertEquals("Single screen", phone.optionRow(2).valueLabel)   // a regular phone's landscape default
        assertTrue("Side by side" in phone.optionRow(2).choices)
    }

    // The layout row's Adjust strip (A on a visual row) shows the same screen's values and default as the row.
    @Test fun console_settings_adjust_strip_follows_the_window_screen() {
        val m = model().apply { screen = ScreenClass.NEAR_SQUARE_TABLET }.openConsoleSettings()
        m.select(2)
        assertNull(m.press(NxButton.A))
        assertEquals(PageKind.Adjust(NdsOptions.LAYOUT_LANDSCAPE), m.state.page.kind)
        val strip = m.state.page.rows.single() as MenuRow.Option
        assertEquals("Large screen", strip.valueLabel)
        assertFalse("Side by side" in strip.choices)
        assertEquals(0, strip.index)
        assertEquals(MenuEffect.SetFrontend(NdsOptions.LAYOUT_LANDSCAPE, "stacked"), m.press(NxButton.RIGHT))
        val next = m.state.page.rows.single() as MenuRow.Option
        assertEquals("Stacked", next.valueLabel)
        assertEquals(1, next.index)
        m.press(NxButton.LEFT)                                             // back to Large screen
        assertEquals(MenuEffect.SetFrontend(NdsOptions.LAYOUT_LANDSCAPE, "pip"), m.press(NxButton.LEFT))   // wraps past no Side by side
        val last = m.state.page.rows.single() as MenuRow.Option
        assertEquals("Picture in picture", last.valueLabel)
        assertEquals(last.choices.lastIndex, last.index)
    }

    @Test fun a_locked_console_row_is_hidden() {
        val m = model().openConsoleSettings(locked = setOf(NdsOptions.BIG_SCREEN))
        assertTrue(m.state.page.rows.none { it.label == "Big Screen" })
        assertEquals(12, m.state.page.rows.size)
    }

    @Test fun overlay_and_offsets_are_hidden_while_the_app_places_the_screens() {
        val m = model().openFrontend(values = FrontendOptions.defaults("NDS"), tag = "NDS", overlayAvailable = false)
        val shown = m.state.page.rows.map { it.label }
        for (hidden in listOf("Overlay", "Offset screen X", "Offset screen Y")) assertTrue(hidden !in shown, hidden)
        assertTrue("Screen Sharpness" in shown)
        m.setFrontend(FrontendOptions.defaults("NDS"), overlayNames, emptySet(), "NDS", overlayAvailable = true)
        val back = m.state.page.rows.map { it.label }
        for (row in listOf("Overlay", "Offset screen X", "Offset screen Y")) assertTrue(row in back, row)
    }

    @Test fun adjust_mode_steps_over_the_hidden_rows() {
        val m = model().openFrontend(values = FrontendOptions.defaults("NDS"), tag = "NDS", overlayAvailable = false)
        m.select(m.rowIndex("Screen Sharpness"))
        m.press(NxButton.A)
        m.press(NxButton.DOWN)
        assertTrue(m.state.page.kind != PageKind.Adjust(FrontendOptions.OVERLAY))
        assertTrue(m.state.page.kind != PageKind.Adjust(FrontendOptions.OFFSET_X))
    }

    @Test fun ndsResolutionRowsFollowTheMode() {
        val m = model().openConsoleSettings()
        assertTrue("Max Scale" in m.state.page.rows.map { it.label })
        assertTrue("Scale" !in m.state.page.rows.map { it.label })
        m.select(m.state.page.rows.indexOfFirst { it.label == "3D Resolution" })
        assertEquals(MenuEffect.SetFrontend(NdsOptions.MODE_3D, "quality"), m.stepRow(1))
        assertTrue(m.state.page.rows.none { it.label.endsWith("Scale") && it.label != "Big Screen" })
        assertEquals(MenuEffect.SetFrontend(NdsOptions.MODE_3D, "performance"), m.stepRow(1))
        assertTrue("Max Scale" !in m.state.page.rows.map { it.label })
        assertTrue("Scale" in m.state.page.rows.map { it.label })
    }

    @Test fun ndsLayoutRowsFollowTheView() {
        val m = model()
        m.ndsView = NdsView(landscape = true, controllerMode = false)
        m.openConsoleSettings()
        val labels = { m.state.page.rows.map { it.label } }
        assertTrue("Layout (landscape)" in labels())
        assertTrue("Layout (portrait)" !in labels() && "Layout (portrait, controller)" !in labels())
        assertTrue("Inset Corner" !in labels())
        // Picking Picture in picture brings the inset rows in at once.
        m.setFrontend(FrontendOptions.defaults("NDS") + (NdsOptions.LAYOUT_LANDSCAPE to "pip"), emptyList(), emptySet(), "NDS")
        assertTrue(listOf("Inset Corner", "Inset Size", "Inset Opacity").all { it in labels() })
        // Turning to portrait swaps the layout row; PiP was landscape's, so the inset rows go.
        m.ndsView = NdsView(landscape = false, controllerMode = false)
        assertTrue("Layout (portrait)" in labels() && "Layout (landscape)" !in labels())
        assertTrue("Inset Corner" !in labels())
    }

    @Test fun anAdjustStripOnARowThatGoesAwayCloses() {
        val m = model()
        m.ndsView = NdsView(landscape = true, controllerMode = false)
        m.openConsoleSettings()
        m.select(m.state.page.rows.indexOfFirst { it.label == "Layout (landscape)" })
        m.press(NxButton.A)
        assertTrue(m.state.page.kind is PageKind.Adjust)
        // Turned to portrait: the landscape row is no longer listed, so its strip closes back onto the Display page.
        m.ndsView = NdsView(landscape = false, controllerMode = false)
        assertEquals(DISPLAY, m.state.page.kind)
    }

    private fun InGameMenuModel.open3dsConsoleSettings(values: Map<String, String> = FrontendOptions.defaults("3DS")): InGameMenuModel {
        setFrontend(values, emptyList(), emptySet(), "3DS", overlayAvailable = false)
        select(4); activate(4)
        assertNull(activate(0))
        assertEquals(DISPLAY, state.page.kind)
        return this
    }

    @Test fun n3dsLayoutRowsFollowTheView() {
        val m = model()
        m.ndsView = NdsView(landscape = true, controllerMode = false)
        m.open3dsConsoleSettings()
        val labels = { m.state.page.rows.map { it.label } }
        assertTrue("Layout (landscape)" in labels())
        assertTrue("Layout (portrait)" !in labels() && "Layout (portrait, controller)" !in labels())
        m.ndsView = NdsView(landscape = false, controllerMode = true)
        assertTrue("Layout (portrait, controller)" in labels())
        assertTrue("Layout (portrait)" !in labels() && "Layout (landscape)" !in labels())
        assertTrue("3D Resolution" in labels())
    }

    // A layout row the pad skin ignores shows unavailable (the Fold's skin places the 3DS screens itself).
    @Test fun aLayoutRowThePadSkinIgnoresIsUnavailable() {
        val m = model().apply { screen = ScreenClass.STUBBY_PHONE }
        m.ndsView = NdsView(landscape = true, controllerMode = false)
        m.layoutLocked = setOf(com.nxredux.mobile.options.N3dsOptions.LAYOUT_LANDSCAPE)
        m.open3dsConsoleSettings()
        val i = m.state.page.rows.indexOfFirst { it.label == "Layout (landscape)" }
        val row = m.optionRow(i)
        assertEquals("Unavailable", row.valueLabel)
        assertEquals(InGameMenuModel.LAYOUT_SKIN_LINE, row.info)
        assertTrue(row.choices.isEmpty(), "nothing to change")
        m.select(i)
        assertNull(m.press(NxButton.RIGHT))
        assertEquals("Unavailable", m.optionRow(i).valueLabel)
    }

    @Test fun scalingAndOverlayAreUnavailableWhileAPadSkinIsShown() {
        val m = model().openFrontend(overlays = listOf("Aspect.png", "Native.png"))
        m.padSkinShown = true
        for ((label, expectedInfo) in listOf(
            "Screen Scaling" to InGameMenuModel.SCALING_SKIN_LINE,
            "Overlay" to InGameMenuModel.OVERLAY_SKIN_LINE,
        )) {
            val i = m.rowIndex(label)
            val row = m.optionRow(i)
            assertEquals("Unavailable", row.valueLabel, label)
            assertEquals(expectedInfo, row.info, label)
            assertFalse(row.enabled, label)
            assertFalse(row.visual, label)
            assertTrue(row.choices.isEmpty(), label)
            m.select(i)
            assertNull(m.press(NxButton.A), label)
            assertNull(m.press(NxButton.RIGHT), label)
            assertEquals(DISPLAY, m.state.page.kind, label)
        }
        m.padSkinShown = false
        for (label in listOf("Screen Scaling", "Overlay")) {
            val row = m.optionRow(m.rowIndex(label))
            assertTrue(row.enabled, label)
            assertTrue(row.visual, label)
        }
    }

    // The 3DS layout rows are not visual (Azahar draws the layout, so the paused frame can't show it): A does not open a strip,
    // and LEFT/RIGHT changes the row in place.
    @Test fun n3dsLayoutRowChangesInPlaceWithoutAnAdjustStrip() {
        val m = model().apply { screen = ScreenClass.NEAR_SQUARE_TABLET }
        m.ndsView = NdsView(landscape = true, controllerMode = false)
        m.open3dsConsoleSettings()
        m.select(m.state.page.rows.indexOfFirst { it.label == "Layout (landscape)" })
        assertFalse(m.optionRow(m.state.page.rows.indexOfFirst { it.label == "Layout (landscape)" }).visual)
        assertNull(m.press(NxButton.A))                                    // a value picker, as a non-visual row's A
        assertTrue(m.state.popup is MenuPopup.Picker)
        assertEquals(DISPLAY, m.state.page.kind)          // no Adjust page
        m.press(NxButton.B)
        assertNull(m.state.popup)
        assertEquals(MenuEffect.SetFrontend(N3dsOptions.LAYOUT_LANDSCAPE, "stacked"), m.stepRow(1))
        assertEquals(MenuEffect.SetFrontend(N3dsOptions.LAYOUT_LANDSCAPE, "large"), m.stepRow(-1))
        assertEquals(DISPLAY, m.state.page.kind)
    }

    @Test fun n3dsModeRowShowsTheValueInUseAndSwapsScaleRows() {
        val m = model().open3dsConsoleSettings()
        m.setNds3d(3, false)
        assertEquals("Auto · 3x now", m.row3d("3D Resolution").valueLabel)
        assertTrue("Max Scale" in m.state.page.rows.map { it.label })
        m.setFrontend(FrontendOptions.defaults("3DS") + ("nx_3ds_3d_resolution" to "quality"), emptyList(), emptySet(), "3DS")
        assertEquals("Quality · 3x now", m.row3d("3D Resolution").valueLabel)
        m.setFrontend(FrontendOptions.defaults("3DS") + ("nx_3ds_3d_resolution" to "performance"), emptyList(), emptySet(), "3DS")
        assertEquals("Performance", m.row3d("3D Resolution").valueLabel)
        assertTrue("Scale" in m.state.page.rows.map { it.label } && "Max Scale" !in m.state.page.rows.map { it.label })
        // Software is DS-only: the 3DS rows stay live.
        m.setNds3d(3, true)
        assertTrue(m.row3d("3D Resolution").choices.isNotEmpty())
    }

    private fun InGameMenuModel.row3d(label: String) = state.page.rows.filterIsInstance<MenuRow.Option>().single { it.label == label }

    @Test fun modeRowShowsTheValueInUse() {
        val m = model().openConsoleSettings()
        m.setNds3d(6, false)
        assertEquals("Auto · 6x now", m.row3d("3D Resolution").valueLabel)
        m.setFrontend(FrontendOptions.defaults("NDS") + (NdsOptions.MODE_3D to "quality"), emptyList(), emptySet(), "NDS")
        assertEquals("Quality · 6x now", m.row3d("3D Resolution").valueLabel)
        m.setFrontend(FrontendOptions.defaults("NDS") + (NdsOptions.MODE_3D to "performance"), emptyList(), emptySet(), "NDS")
        assertEquals("Performance", m.row3d("3D Resolution").valueLabel)
        m.setFrontend(FrontendOptions.defaults("NDS"), emptyList(), emptySet(), "NDS")
        m.setNds3d(null, false)
        assertEquals("Auto", m.row3d("3D Resolution").valueLabel)
    }

    @Test fun softwareModeDisablesTheRows() {
        val m = model().openConsoleSettings()
        m.setNds3d(1, true)
        for (label in listOf("3D Resolution", "Max Scale")) {
            val row = m.row3d(label)
            assertTrue(row.choices.isEmpty())
            assertEquals(NdsOptions.SOFTWARE_NOTE, row.info)
        }
        m.select(m.state.page.rows.indexOfFirst { it.label == "3D Resolution" })
        assertNull(m.press(NxButton.RIGHT))
        m.setNds3d(4, false)
        assertTrue(m.row3d("3D Resolution").choices.isNotEmpty())
        assertTrue(m.row3d("Max Scale").choices.isNotEmpty())
    }

    @Test fun anUnstoredMaxScaleAboveTheDisplayShowsTheLast() {
        val m = model().apply { displayMax3d = 3 }.openConsoleSettings()
        val row = m.state.page.rows.filterIsInstance<MenuRow.Option>().single { it.label == "Max Scale" }
        assertEquals("3x", row.valueLabel)
        assertEquals(listOf("1x", "2x", "3x"), row.choices)
    }

    @Test fun aNewDisplayMaxRebuildsTheOpenScaleLists() {
        val m = model().apply { displayMax3d = 3 }.openConsoleSettings()
        m.displayMax3d = 5   // a rotation or fold with the menu open
        assertEquals(listOf("1x", "2x", "3x", "4x", "5x"), m.row3d("Max Scale").choices)
    }

    @Test fun x_shows_the_full_text_of_a_compact_visual_row() {
        // The DS's Display page: Layout (portrait) is visual (A would Adjust) and compact, its text behind the info icon.
        val m = model().openConsoleSettings()
        m.select(0)
        assertTrue(m.optionRow(0).visual)
        val full = ConsoleSettings.tableFor("NDS")[0]
        assertEquals("", m.optionRow(0).info)               // no line
        assertEquals(full.info, m.optionRow(0).detail)      // the full text behind it
        assertTrue(m.optionRow(0).hasMoreInfo)
        assertFalse(m.state.selectedInfoTruncated)          // no report needed: X opens the detail
        assertTrue(m.state.selectedShowsInfo)
        assertNull(m.press(NxButton.X))
        assertEquals(MenuPopup.Info("Layout (portrait)", full.info), m.state.popup)
        assertEquals(DISPLAY, m.state.page.kind)   // over the page, not a page
        assertNull(m.press(NxButton.X))                      // X closes it again
        assertNull(m.state.popup)
        assertEquals(0, m.state.page.selected)
    }

    /** Core Options with two plain options, their core text behind the info icon only. */
    private fun twoCoreOptions(): InGameMenuModel {
        val m = model()
        m.select(4); m.activate(4); m.activate(m.optionsRow("Emulator"))
        m.showCoreOptions(
            listOf(
                CoreOption("a", "1", label = "Alpha", info = "Alpha text.", values = listOf("1", "2")),
                CoreOption("b", "1", label = "Beta", info = "Beta text.", values = listOf("1", "2")),
            ),
            emptySet(),
        )
        return m
    }

    @Test fun a_core_option_is_compact_and_x_shows_its_text() {
        val m = twoCoreOptions()
        assertEquals("", m.optionRow(0).info)                // no line on the row
        assertFalse(m.state.selectedInfoTruncated)
        assertTrue(m.state.selectedShowsInfo)                // no report needed: the text is behind the icon
        assertNull(m.press(NxButton.X))
        assertEquals(MenuPopup.Info("Alpha", "Alpha text."), m.state.popup)
    }

    @Test fun a_truncation_report_fits_and_counts_only_for_its_own_row() {
        val m = model().openFrontend(values = FrontendOptions.defaults("NDS"), tag = "NDS", overlayAvailable = false)
        val hud = m.rowIndex("Debug HUD")
        m.select(hud)
        m.setInfoTruncated(m.optionRow(hud).info, true); m.setInfoTruncated(m.optionRow(hud).info, false)   // e.g. a rotation made it fit
        assertFalse(m.state.selectedInfoTruncated)
        m.setInfoTruncated(m.optionRow(hud).info, true)
        val other = m.state.page.rows.indices.first { it != hud && m.optionRow(it).info.isNotBlank() }
        m.select(other)                                      // its own line was not reported yet
        val line = m.optionRow(other).info
        assertFalse(m.state.selectedInfoTruncated)
        m.setInfoTruncated(m.optionRow(hud).info, false)     // a late report for the old row
        m.setInfoTruncated(line, true)
        assertTrue(m.state.selectedInfoTruncated)
        m.press(NxButton.X)
        assertEquals(m.optionRow(other).label, (m.state.popup as MenuPopup.Info).title)
    }

    @Test fun x_shows_info_on_a_core_option_row_and_a_plain_frontend_row() {
        val core = model().openCoreOptions()
        core.press(NxButton.A)                               // Video category
        assertEquals(PageKind.Category("video"), core.state.page.kind)
        core.setInfoTruncated("Colors.", true)               // Palette
        assertNull(core.press(NxButton.X))
        assertEquals(MenuPopup.Info("Palette", "Colors."), core.state.popup)
        assertNull(core.press(NxButton.RIGHT))               // the popup takes the input
        core.press(NxButton.B)
        assertNull(core.state.popup)
        assertEquals(PageKind.Category("video"), core.state.page.kind)

        val fe = model().openFrontend()
        fe.select(fe.rowIndex("Debug HUD"))                  // not visual
        val hud = FrontendOptions.option(FrontendOptions.DEBUG_HUD)!!.info
        fe.setInfoTruncated(hud, true)
        assertNull(fe.press(NxButton.X))
        assertEquals(MenuPopup.Info("Debug HUD", hud), fe.state.popup)
        assertNull(fe.press(NxButton.A))                     // A closes it, not the switch under it
        assertNull(fe.state.popup)
        assertEquals("Off", fe.optionRow(fe.rowIndex("Debug HUD")).valueLabel)
    }

    @Test fun x_on_an_option_without_info_or_in_adjust_does_nothing() {
        val m = model().openCoreOptions()
        m.press(NxButton.DOWN)                               // Speed (no info)
        m.setInfoTruncated("", true)
        assertNull(m.press(NxButton.X))
        assertEquals(PageKind.CoreOptions, m.state.page.kind)

        val fe = model().openFrontend()
        fe.select(1)
        fe.setInfoTruncated(fe.optionRow(1).info, true)
        fe.press(NxButton.A)                                 // Adjust Screen Sharpness
        assertNull(fe.press(NxButton.X))
        assertEquals(PageKind.Adjust(FrontendOptions.SHARPNESS), fe.state.page.kind)
    }

    @Test fun x_on_an_achievement_row_mutes_it_and_shows_no_info() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED), ach(2, RaAchievementState.LOCKED)), 1 to 2, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.intoAchievements()
        assertEquals(MenuEffect.ToggleMute(1), m.press(NxButton.X))
        assertNull(m.state.popup)
        assertEquals(setOf(1), m.panelState().mutedAchievements)
        assertEquals(PageKind.Root, m.state.page.kind)
    }

    @Test fun hints_offer_x_info_only_when_the_info_is_cut_off() {
        val visual = MenuRow.Option("Layout (portrait)", "k", "v", "Long help.", visual = true)
        val plain = MenuRow.Option("Debug HUD", "k", "v", "Help.")
        val bare = MenuRow.Option("Speed", "k", "v", "")
        fun page(kind: PageKind, row: MenuRow) = MenuPage(kind, "T", listOf(row))
        assertEquals(
            listOf(Hint(NxButton.A, "Adjust"), Hint(NxButton.X, "Info"), Hint(NxButton.B, "Back")),
            hintsFor(page(DISPLAY, visual), visual, infoTruncated = true),
        )
        assertEquals(
            listOf(Hint(NxButton.A, "Adjust"), Hint(NxButton.B, "Back")),
            hintsFor(page(DISPLAY, visual), visual, infoTruncated = false),
        )
        assertEquals(
            listOf(Hint(NxButton.X, "Info"), Hint(NxButton.B, "Back")),
            hintsFor(page(DISPLAY, plain), plain, infoTruncated = true),
        )
        assertEquals(listOf(Hint(NxButton.B, "Back")), hintsFor(page(DISPLAY, plain), plain))
        assertEquals(listOf(Hint(NxButton.B, "Back")), hintsFor(page(PageKind.CoreOptions, bare), bare, infoTruncated = true))
        // The root has no info area: its option (Disc N/M) keeps A Info when it has info.
        assertEquals(
            listOf(Hint(NxButton.LEFT, "Change"), Hint(NxButton.A, "Info"), Hint(NxButton.B, "Resume")),
            hintsFor(page(PageKind.Root, plain), plain),
        )
        assertEquals(listOf(Hint(NxButton.LEFT, "Change"), Hint(NxButton.B, "Resume")), hintsFor(page(PageKind.Root, bare), bare))
        assertEquals(listOf(Hint(NxButton.B, "Back")), hintsFor(MenuPage(PageKind.Message, "T", emptyList(), footer = "x"), null))
    }

    @Test fun one_page_left_right_leave_a_switch_alone_and_a_toggles_it() {
        val m = model().openFrontend()   // not split: one page
        m.select(6)                                                            // Debug HUD, a switch
        val kind = m.state.page.kind
        assertNull(m.press(NxButton.RIGHT)); assertNull(m.press(NxButton.LEFT))   // no change, no page left
        assertEquals(kind, m.state.page.kind); assertEquals(0, m.optionRow(6).index)
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.DEBUG_HUD, "On"), m.press(NxButton.A))
        assertFalse(m.state.editing)
        assertEquals(listOf(Hint(NxButton.A, "Toggle"), Hint(NxButton.B, "Back")), hintsFor(m.state.page, m.state.page.rows[6]))
    }

    @Test fun one_page_a_starts_changing_segments_and_b_stops() {
        val m = model().openCoreOptions()
        m.press(NxButton.A)                                                    // Video, not split: one page
        assertEquals(NxSettingControl.SEGMENTED, m.optionRow(0).control)
        assertNull(m.press(NxButton.RIGHT)); assertEquals(0, m.optionRow(0).index)   // not changing: RIGHT changes nothing
        assertNull(m.press(NxButton.LEFT)); assertEquals(PageKind.Category("video"), m.state.page.kind)
        assertEquals(listOf(Hint(NxButton.A, "Change"), Hint(NxButton.B, "Back")), hintsFor(m.state.page, m.state.page.rows[0]).filter { it.button != NxButton.X })
        assertNull(m.press(NxButton.A)); assertTrue(m.state.editing)
        assertEquals(MenuEffect.SetOption("pal", "b"), m.press(NxButton.RIGHT))
        assertNull(m.press(NxButton.DOWN)); assertNull(m.press(NxButton.UP))   // only A or B end the change
        assertTrue(m.state.editing); assertEquals(0, m.state.page.selected)
        assertNull(m.press(NxButton.B)); assertFalse(m.state.editing)
        assertEquals(PageKind.Category("video"), m.state.page.kind)
    }

    @Test fun two_panes_a_starts_changing_segments_and_b_stops() {
        val m = model().openCoreOptions()
        m.press(NxButton.A)                                                    // Video
        m.split = true
        assertEquals(NxSettingControl.SEGMENTED, m.optionRow(0).control)      // A / B
        assertNull(m.press(NxButton.A)); assertTrue(m.state.editing)          // A: changing it, nothing changed yet
        assertEquals(0, m.optionRow(0).index)
        assertEquals(NX_EDIT_HINTS, hintsFor(m.state.page, m.state.page.rows[0], editing = true))
        assertEquals(MenuEffect.SetOption("pal", "b"), m.press(NxButton.RIGHT))   // RIGHT steps it
        assertTrue(m.state.editing)
        assertEquals(MenuEffect.SetOption("pal", "a"), m.press(NxButton.LEFT))
        assertNull(m.press(NxButton.B)); assertFalse(m.state.editing)         // B stops, still on the page
        assertEquals(PageKind.Category("video"), m.state.page.kind)
        assertNull(m.press(NxButton.RIGHT))                                    // not changing: RIGHT changes nothing
        assertEquals(0, m.optionRow(0).index)
    }

    @Test fun up_down_on_the_info_popup_ask_the_ui_to_scroll_it() {
        val m = model().openConsoleSettings()
        m.press(NxButton.X)
        assertEquals(0, (m.state.popup as MenuPopup.Info).scrollSeq)
        assertNull(m.press(NxButton.DOWN))
        assertEquals(MenuPopup.Info("Layout (portrait)", m.optionRow(0).detail, scrollSeq = 1, scrollDir = 1), m.state.popup)
        m.press(NxButton.DOWN)
        m.press(NxButton.UP)
        val info = m.state.popup as MenuPopup.Info
        assertEquals(3, info.scrollSeq); assertEquals(-1, info.scrollDir)
        m.press(NxButton.B)
        assertNull(m.state.popup)
        assertEquals(0, m.state.page.selected)              // UP/DOWN on the popup did not move the list
    }

    @Test fun up_down_on_a_message_ask_the_ui_to_scroll_it() {
        val m = model()
        m.showMessage("Save Changes", "Restored defaults.")
        assertNull(m.press(NxButton.DOWN))
        assertEquals(1, m.state.page.scrollSeq); assertEquals(1, m.state.page.scrollDir)
        m.press(NxButton.UP)
        assertEquals(2, m.state.page.scrollSeq); assertEquals(-1, m.state.page.scrollDir)
        assertEquals(PageKind.Message, m.state.page.kind)   // scrolling never leaves the page
    }

    @Test fun tapped_menu_hints_send_their_button_and_change_steps_forward() {
        assertEquals(NxButton.X, menuHintButton(NxButton.X))   // X Info / X Mute
        assertEquals(NxButton.Y, menuHintButton(NxButton.Y))   // Y Locked only
        assertEquals(NxButton.A, menuHintButton(NxButton.A))
        assertEquals(NxButton.B, menuHintButton(NxButton.B))
        assertEquals(NxButton.RIGHT, menuHintButton(NxButton.LEFT))   // CHANGE
        // A tapped X Info hint opens the full text, as the button does.
        val m = model().openConsoleSettings()
        m.setInfoTruncated(m.optionRow(0).info, true)
        m.press(menuHintButton(NxButton.X))
        assertIs<MenuPopup.Info>(m.state.popup)
        m.press(menuHintButton(NxButton.B))
        assertNull(m.state.popup)
    }

    private val p1 = PlayerSlotRow("k1", "8BitDo Pro 2", connected = true)
    private val padA = PlayerPadRow("k1", "8BitDo Pro 2")
    private val padB = PlayerPadRow("k2", "Xbox Wireless Controller")
    private val padC = PlayerPadRow("k3", "Retroid Pocket")   // benched (its slot set to Empty) or not: a candidate all the same

    @Test fun players_tab_shows_only_for_a_multiplayer_core() {
        val m = model()
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)
        m.setPlayers(listOf(p1), listOf(padA, padB))   // one slot: a one-player core
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.PLAYERS), m.panelState().tabs)
    }

    @Test fun players_tab_needs_a_second_controller() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA))   // the built-in controls alone
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.PLAYERS), m.panelState().tabs)
    }

    @Test fun the_players_tab_going_away_falls_back_to_shortcuts() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow("k2", "Xbox Wireless Controller", connected = true)), listOf(padA, padB))
        m.press(NxButton.UP); m.toTab(GamePanelTab.PLAYERS); m.press(NxButton.DOWN)
        assertEquals(PanelFocus.Item(0), m.state.panelFocus)
        m.setPlayers(listOf(p1, PlayerSlotRow("k2", "Xbox Wireless Controller", connected = false)), listOf(padA))   // the second pad left
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)
        assertEquals(GamePanelTab.SHORTCUTS, m.panelState().tab)
        assertEquals(PanelFocus.Tabs, m.state.panelFocus)
        m.setPlayers(listOf(p1, PlayerSlotRow("k2", "Xbox Wireless Controller", connected = true)), listOf(padA, padB))
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)   // back, but not shown again by itself
    }

    // A value changes only after A: on a Players row A starts the change, LEFT / RIGHT step the pad, A or B end it.
    @Test fun a_on_a_player_row_starts_a_change_and_left_right_step_its_pad() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB, padC))
        m.press(NxButton.UP); m.toTab(GamePanelTab.PLAYERS); m.press(NxButton.DOWN)   // Player 1
        assertNull(m.press(NxButton.A))
        assertEquals(PanelFocus.Item(0, editing = true), m.state.panelFocus)
        // Player 1 holds k1; candidates are [Empty, k1, k2, k3]: a benched pad too (the host puts it back in play).
        assertEquals(MenuEffect.SetPlayer(0, "k2"), m.press(NxButton.RIGHT))
        assertEquals(MenuEffect.SetPlayer(0, null), m.press(NxButton.LEFT))     // Empty: the host benches k1
        assertEquals(PanelFocus.Item(0, editing = true), m.state.panelFocus)    // LEFT steps the pad, not the focus
        assertNull(m.press(NxButton.A))                                          // done
        assertEquals(PanelFocus.Item(0), m.state.panelFocus)
        m.press(NxButton.DOWN); m.press(NxButton.A)                              // Player 2, Empty
        assertEquals(MenuEffect.SetPlayer(1, "k3"), m.press(NxButton.LEFT))     // wraps to the last candidate
        assertEquals(GamePanelTab.PLAYERS, m.state.panelTab)
        assertEquals(PageKind.Root, m.state.page.kind)
    }

    @Test fun left_right_on_a_player_row_change_nothing_before_a() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB, padC))
        m.press(NxButton.UP); m.toTab(GamePanelTab.PLAYERS); m.press(NxButton.DOWN); m.press(NxButton.DOWN)   // Player 2
        assertNull(m.press(NxButton.RIGHT))
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
        assertNull(m.press(NxButton.LEFT))                                       // as any tab's list: one item back
        assertEquals(PanelFocus.Item(0), m.state.panelFocus)
        m.press(NxButton.DOWN); m.press(NxButton.DOWN)                           // stays on Player 2: no pad rows after the slots
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
    }

    @Test fun a_player_rows_change_ends_on_b_and_holds_through_up_down_and_the_pads_update() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB, padC))
        m.press(NxButton.UP); m.toTab(GamePanelTab.PLAYERS); m.press(NxButton.DOWN); m.press(NxButton.A)
        m.press(NxButton.DOWN); m.press(NxButton.UP)                             // only A or B end the change
        assertEquals(PanelFocus.Item(0, editing = true), m.state.panelFocus)
        assertEquals(MenuEffect.SetPlayer(0, "k2"), m.press(NxButton.RIGHT))
        m.setPlayers(listOf(PlayerSlotRow("k2", "Xbox Wireless Controller", connected = true), PlayerSlotRow(null, "", connected = false)), listOf(padA, padB, padC))   // the host applied it
        assertEquals(PanelFocus.Item(0, editing = true), m.state.panelFocus)
        assertEquals(MenuEffect.SetPlayer(0, "k3"), m.press(NxButton.RIGHT))
        assertNull(m.press(NxButton.B))                                          // done: still on the row and its tab
        assertEquals(PanelFocus.Item(0), m.state.panelFocus)
        assertEquals(GamePanelTab.PLAYERS, m.state.panelTab)
        m.press(NxButton.A); m.press(NxButton.R1)                                // a tab step ends it too
        assertFalse((m.state.panelFocus as? PanelFocus.Item)?.editing == true)
    }

    // A tap changes the row at once, as every touch row.
    @Test fun a_tap_on_a_player_row_steps_its_pad_at_once() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB, padC))
        m.press(NxButton.UP); m.toTab(GamePanelTab.PLAYERS); m.press(NxButton.DOWN); m.press(NxButton.A)
        assertEquals(MenuEffect.SetPlayer(1, "k2"), m.panelEvent(GamePanelEvent.SetPlayer(1, "k2")))
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)                    // the focus follows the tap, the change over
    }

    @Test fun a_held_slot_cycles_from_empty() {
        val m = model()
        m.setPlayers(listOf(PlayerSlotRow("k9", "DualSense", connected = false), PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        m.press(NxButton.UP); m.toTab(GamePanelTab.PLAYERS); m.press(NxButton.DOWN); m.press(NxButton.A)
        assertEquals(MenuEffect.SetPlayer(0, "k1"), m.press(NxButton.RIGHT))   // the held pad is not a candidate
        assertEquals(MenuEffect.SetPlayer(0, "k2"), m.press(NxButton.LEFT))
    }

    @Test fun the_players_tab_lists_the_slots_and_how_a_new_controller_joins() {
        val m = model()
        m.setPlayers(
            listOf(p1, PlayerSlotRow("k9", "DualSense", connected = false), PlayerSlotRow(null, "", connected = false)),
            listOf(padA, padB, padC),
        )
        assertEquals(listOf("8BitDo Pro 2", "DualSense (disconnected)", "Empty"), m.panelState().players.map(GamePanelModel::playerValue))
        // Presses while the menu is open never claim a slot, so the note says to close it first.
        assertEquals("Close the menu, then press a button\non a new controller to join.", m.panelState().playersNote)
        m.press(NxButton.UP); m.toTab(GamePanelTab.PLAYERS)
        assertNull(m.press(NxButton.A))                                         // its tab row opens no page
        assertEquals(listOf(PageKind.Root), m.state.stack.map { it.kind })
        assertEquals(PanelFocus.Tabs, m.state.panelFocus)
    }

    @Test fun set_players_refreshes_the_tab_keeping_the_focused_row() {
        val m = model()
        m.setPlayers(listOf(p1, PlayerSlotRow(null, "", connected = false)), listOf(padA, padB))
        m.press(NxButton.UP); m.toTab(GamePanelTab.PLAYERS); m.press(NxButton.DOWN); m.press(NxButton.DOWN)   // Player 2
        m.setPlayers(listOf(p1, PlayerSlotRow("k2", "Xbox Wireless Controller", connected = true)), listOf(padA, padB))
        assertEquals(PanelFocus.Item(1), m.state.panelFocus)
        assertEquals("Xbox Wireless Controller", GamePanelModel.playerValue(m.panelState().players[1]))
    }

    @Test fun netplay_mode_root_is_leave_prompt() {
        val m = model()
        m.setPlayers(listOf(PlayerSlotRow("a", "Pad A", true), PlayerSlotRow(null, "", false)), emptyList())
        m.netplay = true
        m.refresh()
        assertEquals("Leave netplay?", m.state.page.title)
        assertEquals(listOf("Continue", "Leave"), m.state.page.rows.map { it.label })
        assertEquals("Leaving ends the netplay session.", m.state.page.footer)
        assertEquals(listOf(GamePanelTab.SHORTCUTS), m.panelState().tabs)   // no Players tab in netplay
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.LeaveNetplay, m.press(NxButton.A))
        m.press(NxButton.UP)
        assertEquals(MenuEffect.Close, m.press(NxButton.A))
        assertEquals(MenuEffect.Close, m.press(NxButton.B))
    }

    @Test fun ds_wireless_root_is_continue_disconnect_quit() {
        val m = model()
        m.setDsWireless(true)
        assertEquals("Tetris", m.state.page.title)
        assertEquals(listOf("Continue", "Disconnect", "Quit"), m.state.page.rows.map { it.label })
        assertEquals("Disconnect leaves local multiplayer. The game plays on.", m.state.page.footer)
        assertFalse(m.panelBeside)
        assertEquals(MenuEffect.Close, m.press(NxButton.A))
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.DisconnectDs, m.press(NxButton.A))
        assertEquals(MenuEffect.DisconnectDs, m.activate(1))
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.QuitWithoutResume, m.press(NxButton.A))   // no resume point from a wireless session
        assertEquals(MenuEffect.QuitWithoutResume, m.activate(2))
        assertEquals(PageKind.Root, m.state.page.kind)
    }

    @Test fun ds_wireless_root_counts_down_to_the_idle_leave() {
        val m = model()
        m.setDsWireless(true)
        m.press(NxButton.DOWN)
        m.setIdleSeconds(45)
        assertEquals(listOf("Continue", "Disconnect (45s)", "Quit"), m.state.page.rows.map { it.label })
        assertEquals("Disconnect leaves local multiplayer. The game plays on.", m.state.page.footer)
        assertEquals(1, m.state.page.selected)   // the countdown never moves the selection
        m.setIdleSeconds(44)
        assertEquals("Disconnect (44s)", m.state.page.rows[1].label)
        assertEquals(1, m.state.page.selected)
        assertEquals(MenuEffect.DisconnectDs, m.press(NxButton.A))
        m.setIdleSeconds(null)
        assertEquals(listOf("Continue", "Disconnect", "Quit"), m.state.page.rows.map { it.label })
        assertEquals(1, m.state.page.selected)
    }

    @Test fun ds_wireless_disconnect_row_takes_one_tap_and_hints_select() {
        val m = model()
        m.setDsWireless(true)
        val row = m.state.page.rows[1]
        assertFalse(inGameRowTakesTwoTaps(row))
        assertEquals(listOf(NxButton.A, NxButton.B), hintsFor(m.state.page, row).map { it.button })
    }

    @Test fun ds_wireless_off_brings_the_full_root_back() {
        val m = model()
        val full = m.state.page.rows.map { it.label }
        m.setDsWireless(true)
        m.press(NxButton.DOWN)                                // on Disconnect
        m.setDsWireless(false)
        assertEquals(full, m.state.page.rows.map { it.label })
        assertEquals(0, m.state.page.selected)                // Disconnect is gone: back on Continue
        assertTrue(m.panelBeside)
    }

    @Test fun kids_lock_hides_options_from_the_root() {
        val m = model()
        m.setKidsLocked(true)
        val labels = m.state.page.rows.map { it.label }
        assertFalse("Options" in labels)
        assertEquals(listOf("Continue", "Save", "Load", "Reset", "Quit"), labels)
        assertNull(m.state.preview)
    }

    @Test fun kids_lock_off_brings_options_back() {
        val m = model()
        val full = m.state.page.rows.map { it.label }
        m.setKidsLocked(true)
        m.setKidsLocked(false)
        assertEquals(full, m.state.page.rows.map { it.label })
    }

    @Test fun kids_lock_returns_an_open_options_page_to_the_root() {
        val m = model()
        m.activate(m.state.page.rows.indexOfFirst { it.label == "Options" })
        assertEquals(PageKind.Options, m.state.page.kind)
        m.setKidsLocked(true)
        assertEquals(PageKind.Root, m.state.page.kind)
        assertEquals(1, m.state.stack.size)
    }

    @Test fun kids_lock_refuses_the_panels_options_and_shader_picker() {
        val m = model()
        m.setKidsLocked(true)
        m.openOptions()
        assertEquals(PageKind.Root, m.state.page.kind)
        m.openShaderPicker()
        assertEquals(PageKind.Root, m.state.page.kind)
    }

    @Test fun ds_wireless_on_returns_an_open_sub_page_to_the_root() {
        val m = model()
        m.activate(m.state.page.rows.indexOfFirst { it.label == "Options" })
        m.setDsWireless(true)
        assertEquals(PageKind.Root, m.state.page.kind)
        assertEquals(listOf("Continue", "Disconnect", "Quit"), m.state.page.rows.map { it.label })
    }

    @Test fun ds_wireless_on_ends_a_shortcut_capture() {
        val m = shortcuts()
        m.selectRow("Toggle FF")
        m.press(NxButton.A)
        assertTrue(m.capturingShortcut)
        m.setDsWireless(true)
        assertFalse(m.capturingShortcut)                      // the next press is the reduced root's, not a binding
        assertEquals(PageKind.Root, m.state.page.kind)
        assertEquals(listOf("Continue", "Disconnect", "Quit"), m.state.page.rows.map { it.label })
    }

    @Test fun b_menu_and_x_never_disconnect() {
        val m = model()
        m.setDsWireless(true)
        m.press(NxButton.DOWN)                                // on Disconnect
        val effects = listOf(NxButton.X, NxButton.MENU, NxButton.B).map(m::press)
        assertTrue(effects.all { it == null || it == MenuEffect.Close }, "$effects")
    }

    @Test fun ds_wireless_hides_the_session_breaking_panel_actions() {
        val m = model()
        m.setDsWireless(true)
        assertNull(m.panelEvent(GamePanelEvent.SetFastForward(true)))
        assertNull(m.panelEvent(GamePanelEvent.Reset))
        assertEquals(PageKind.Root, m.state.page.kind)        // Reset pushed nothing
    }

    @Test fun ds_wireless_is_ignored_in_a_sheet_session() {
        val m = model()
        m.netplay = true
        m.refresh()
        m.setDsWireless(true)
        assertFalse(m.dsWireless)
        assertEquals(listOf("Continue", "Leave"), m.state.page.rows.map { it.label })
    }

    /**
     * Back and B in a live session (Back with the menu closed opens it, the host's backPressed; Back or B inside it is B
     * here): the menu opens on Continue, and B, MENU or X, however often, only close it or do nothing. Only A on Leave
     * ends a session.
     */
    @Test fun back_and_b_never_leave_a_live_session() {
        for (link in listOf(false, true)) {   // Cable Link and lockstep (false), a GB/GBA link session (true)
            val m = model()
            m.netplay = true
            m.netplayLink = link
            m.refresh()
            assertEquals(0, m.state.page.selected)   // Continue
            val effects = listOf(NxButton.B, NxButton.B, NxButton.MENU, NxButton.X, NxButton.B).map(m::press)
            assertTrue(effects.all { it == null || it == MenuEffect.Close }, "link=$link: $effects")
            assertEquals(if (link) listOf("Continue", "Disconnect", "Quit") else listOf("Continue", "Leave"), m.state.page.rows.map { it.label })
            // B on the Leave (or Disconnect) row is not a choice of it either.
            m.press(NxButton.DOWN)
            assertEquals(MenuEffect.Close, m.press(NxButton.B))
        }
    }

    /** A long-pressed B in the menu is one press: the menu's router repeats only directions, so B cannot walk to Leave. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun a_long_pressed_b_in_a_session_menu_closes_it_once() = kotlinx.coroutines.test.runTest {
        val m = model()
        m.netplay = true
        m.refresh()
        val effects = ArrayList<MenuEffect?>()
        val router = InputRouter(backgroundScope, { effects += m.press(it) })
        router.onEvent(PadEvent.Down(NxButton.B))
        testScheduler.advanceTimeBy(3000); testScheduler.runCurrent()
        router.onEvent(PadEvent.Up(NxButton.B))
        assertEquals(listOf<MenuEffect?>(MenuEffect.Close), effects)
    }

    @Test fun netplay_mode_after_the_session_ended_is_continue_quit() {
        val m = model()
        m.netplay = true
        m.refresh()
        m.press(NxButton.DOWN)   // on Leave
        m.netplayEnded = true
        m.refresh()
        assertEquals("Tetris", m.state.page.title)
        assertEquals(listOf("Continue", "Quit"), m.state.page.rows.map { it.label })
        assertEquals("", m.state.page.footer)
        assertEquals(0, m.state.page.selected)   // the Leave row is gone: the selection falls back to Continue
        assertEquals(MenuEffect.Close, m.press(NxButton.A))
        m.press(NxButton.DOWN)
        // No save states after netplay: one way to quit, A or a second tap, and no X.
        assertEquals(listOf(Hint(NxButton.A, "Quit"), Hint(NxButton.B, "Resume")), hintsFor(m.state.page, m.state.page.rows[1]))
        assertTrue(inGameRowTakesTwoTaps(m.state.page.rows[1]))
        assertNull(m.press(NxButton.X))
        assertEquals(MenuEffect.QuitWithoutResume, m.press(NxButton.A))
        assertEquals(MenuEffect.QuitWithoutResume, m.activate(1))
    }

    @Test fun netplay_root_has_no_panel_beside_the_list() {
        val m = model()
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED)), 1 to 1, RaSortOrder.DEFAULT, emptySet(), BADGES)
        assertTrue(m.panelBeside)
        m.netplay = true
        m.refresh()
        assertFalse(m.panelBeside)
        val tab = m.state.panelTab
        assertNull(m.press(NxButton.RIGHT))                  // on Continue: no panel to enter
        assertNull(m.state.panelFocus)
        m.press(NxButton.R1); m.press(NxButton.L1)
        assertEquals(tab, m.state.panelTab)                  // no tabs to switch
        // No ◄► Panel hint.
        val hints = hintsFor(m.state.page, m.state.page.rows[0], panelFocus = m.state.panelFocus, panelTab = m.state.panelTab)
        assertTrue(hints.none { it.button == NxButton.RIGHT })
        // Once the session ended (Continue / Quit): still no panel.
        m.netplayEnded = true
        m.refresh()
        assertFalse(m.panelBeside)
        assertNull(m.press(NxButton.RIGHT))
        assertNull(m.state.panelFocus)
    }

    @Test fun an_ended_lockstep_session_stays_continue_quit() {
        val m = model()
        m.netplay = true
        m.refresh()
        m.endNetplay(local = false)
        assertEquals(listOf("Continue", "Quit"), m.state.page.rows.map { it.label })
        assertFalse(m.panelBeside)
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.QuitWithoutResume, m.press(NxButton.A))   // no states: no auto state
    }

    @Test fun an_ended_cable_link_session_offers_only_quit() {
        val m = model()
        m.netplay = true
        m.refresh()
        m.endNetplay(local = false, quitOnly = true)
        assertEquals(listOf("Quit"), m.state.page.rows.map { it.label })      // no Continue: the game has stopped
        assertEquals(com.nxredux.mobile.netplay.NetplayText.CABLE_LINK_ENDED, m.state.page.footer)
        assertNull(m.press(NxButton.B))                                        // nothing closes the menu
        assertNull(m.press(NxButton.MENU))
        assertEquals(listOf("Quit"), m.state.page.rows.map { it.label })
        assertEquals(MenuEffect.QuitWithoutResume, m.press(NxButton.A))

        // A menu opened after the end (the host's flags) is the same page.
        val reopened = model()
        reopened.netplay = true; reopened.netplayEnded = true; reopened.netplayQuitOnly = true; reopened.refresh()
        assertEquals(listOf("Quit"), reopened.state.page.rows.map { it.label })
        assertNull(reopened.press(NxButton.B))
    }

    @Test fun an_ended_link_session_is_the_normal_root() {
        val m = model().also { it.cheatsAvailable = false }   // as in a session (no cheats)
        m.setPlayers(listOf(p1), listOf(padA))
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED)), 1 to 1, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.netplay = true
        m.refresh()
        m.press(NxButton.DOWN)   // on Leave
        m.cheatsAvailable = true   // the host: the local game's cheats
        m.endNetplay(local = true)
        assertFalse(m.netplay)
        assertFalse(m.netplayEnded)
        assertEquals("Tetris", m.state.page.title)
        assertEquals(listOf("Continue", "Save", "Load", "Reset", "Options", "Quit"), m.state.page.rows.map { it.label })
        assertEquals(0, m.state.page.selected)   // the Leave row is gone: back to Continue
        assertTrue(m.panelBeside)
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.ACHIEVEMENTS, GamePanelTab.CHEATS), m.panelState().tabs)
        // Quit as a normal launch's: the resume state with it.
        repeat(5) { m.press(NxButton.DOWN) }
        assertEquals("Quit", m.state.page.rows[m.state.page.selected].label)
        assertEquals(MenuEffect.Quit, m.press(NxButton.A))
    }

    @Test fun an_ended_link_session_offers_options_and_cheats() {
        val m = model().also { it.cheatsAvailable = false }
        m.netplay = true
        m.refresh()
        m.cheatsAvailable = true
        m.endNetplay(local = true)
        assertTrue(GamePanelTab.CHEATS in m.panelState().tabs)
        repeat(4) { m.press(NxButton.DOWN) }   // Options
        m.press(NxButton.A)
        assertEquals(PageKind.Options, m.state.page.kind)
    }

    @Test fun a_link_session_with_achievements_shows_them_only_once_it_ends() {
        val m = model().also { it.cheatsAvailable = false }
        m.setAchievements(listOf(ach(1, RaAchievementState.UNLOCKED)), 1 to 1, RaSortOrder.DEFAULT, emptySet(), BADGES)
        m.netplay = true
        m.netplayLink = true
        m.refresh()
        // Live: Continue / Disconnect / Quit, no panel beside (the second screen's panel is not the menu's).
        assertEquals(listOf("Continue", "Disconnect", "Quit"), m.state.page.rows.map { it.label })
        assertFalse(m.panelBeside)
        m.endNetplay(local = true)
        assertTrue(m.panelBeside)
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.ACHIEVEMENTS), m.panelState().tabs)
    }

    @Test fun ending_netplay_outside_a_session_changes_nothing() {
        val m = model()
        val before = m.state.page.rows.map { it.label }
        m.endNetplay(local = false)
        assertFalse(m.netplayEnded)
        assertEquals(before, m.state.page.rows.map { it.label })
    }

    @Test fun a_link_session_root_is_continue_disconnect_quit() {
        val m = model()
        m.netplay = true
        m.netplayLink = true
        m.refresh()
        assertEquals("Tetris", m.state.page.title)
        assertEquals(listOf("Continue", "Disconnect", "Quit"), m.state.page.rows.map { it.label })
        assertEquals("Disconnect ends the link. You keep playing on your own save.", m.state.page.footer)
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.LeaveNetplay, m.press(NxButton.A))        // the host ends the link, the game plays on
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.QuitWithoutResume, m.press(NxButton.A))   // no resume point from a linked game
    }

    @Test fun a_link_session_counts_a_ds_rooms_idle_leave_on_disconnect() {
        val m = model()
        m.netplay = true
        m.netplayLink = true
        m.refresh()
        m.press(NxButton.DOWN)
        m.setIdleSeconds(9)
        assertEquals(listOf("Continue", "Disconnect (9s)", "Quit"), m.state.page.rows.map { it.label })
        assertEquals(1, m.state.page.selected)
        assertEquals(MenuEffect.LeaveNetplay, m.press(NxButton.A))
        m.setIdleSeconds(null)
        assertEquals("Disconnect", m.state.page.rows[1].label)
    }

    @Test fun a_lockstep_session_root_says_leaving_ends_the_session() {
        val m = model()
        m.netplay = true
        m.refresh()
        assertEquals("Leaving ends the netplay session.", m.state.page.footer)
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.LeaveNetplay, m.press(NxButton.A))   // the host leaves and quits
        m.endNetplay(local = false)   // an ended lockstep game stays Continue / Quit
        assertEquals(listOf("Continue", "Quit"), m.state.page.rows.map { it.label })
    }

    @Test fun leave_in_a_link_session_plays_on_with_the_normal_root() {
        val m = plain(InGameMenuModel("Tetris", slotCount = 8, initialSlot = 0)).also { it.cheatsAvailable = false }
        m.netplay = true
        m.netplayLink = true
        m.refresh()
        m.press(NxButton.DOWN)
        assertEquals(MenuEffect.LeaveNetplay, m.press(NxButton.A))
        // The host ends the link: cheats, the last-used slot, then the local root; the menu stays open.
        m.cheatsAvailable = true
        m.showSlot(4)
        m.endNetplay(local = true)
        assertEquals(PageKind.Root, m.state.page.kind)
        assertEquals(1, m.state.stack.size)
        assertEquals("Tetris", m.state.page.title)
        assertEquals(listOf("Continue", "Save", "Load", "Reset", "Options", "Quit"), m.state.page.rows.map { it.label })
        assertEquals("", m.state.page.footer)
        assertTrue(m.panelBeside)
        assertEquals(4, m.state.slotIndex)
        m.press(NxButton.DOWN)   // Save: the last-used slot
        assertEquals(MenuEffect.SaveSlot(5), m.press(NxButton.A))
    }

    @Test fun show_slot_stays_in_range() {
        val m = model()
        m.showSlot(20)
        assertEquals(7, m.state.slotIndex)
        m.showSlot(-1)
        assertEquals(0, m.state.slotIndex)
    }

    @Test fun panel_header_and_a_new_console_tag_bump_the_panel_version() {
        val m = model()
        val v0 = m.state.panelVersion
        m.setPanelHeader(GamePanelHeader("Tetris", null, plainTag, 0L, null, "12:01", 80))
        assertTrue(m.state.panelVersion > v0)
        assertEquals("12:01", m.panelState().header.clockText)
        val v1 = m.state.panelVersion
        m.setFrontend(FrontendOptions.defaults(plainTag), emptyList(), plainLocked, plainTag)   // same tag: the panel is unchanged
        assertEquals(v1, m.state.panelVersion)
        m.setFrontend(FrontendOptions.defaults("PS"), emptyList(), plainLocked, "PS")
        assertTrue(m.state.panelVersion > v1)
    }

    // ------------------------------------------------------------------ touch options rows: choices, controls, popups

    private fun InGameMenuModel.rowIndex(label: String) = state.page.rows.indexOfFirst { it.label == label }.also { assertTrue(it >= 0, label) }

    @Test fun option_control_kind_follows_the_values() {
        assertEquals(NxSettingControl.VALUE, nxSettingControl(emptyList()))
        assertEquals(NxSettingControl.VALUE, nxSettingControl(listOf("None")))
        for (pair in listOf(listOf("Off", "On"), listOf("enabled", "disabled"), listOf("True", "False"), listOf("no", "yes"))) {
            assertEquals(NxSettingControl.SWITCH, nxSettingControl(pair), pair.toString())
        }
        assertEquals(1, nxSwitchOnIndex(listOf("Off", "On")))
        assertEquals(0, nxSwitchOnIndex(listOf("enabled", "disabled")))
        assertEquals(-1, nxSwitchOnIndex(listOf("On", "Auto")))
        assertEquals(-1, nxSwitchOnIndex(listOf("Off", "On", "Auto")))
        // Two to four short values: segments (two that are not on/off too).
        assertEquals(NxSettingControl.SEGMENTED, nxSettingControl(listOf("On", "Auto")))
        assertEquals(NxSettingControl.SEGMENTED, nxSettingControl(listOf("NEAREST", "LINEAR")))
        assertEquals(NxSettingControl.SEGMENTED, nxSettingControl(listOf("Native", "Aspect", "Fullscreen")))
        assertEquals(NxSettingControl.SEGMENTED, nxSettingControl(listOf("100%", "60%", "40%", "25%")))
        assertEquals(NxSettingControl.SEGMENTED, nxSettingControl(listOf("Auto", "OpenGL ES", "Vulkan")))
        // More values, a long one, or too long together: the picker.
        assertEquals(NxSettingControl.PICKER, nxSettingControl(listOf("1", "2", "3", "4", "5")))
        assertEquals(NxSettingControl.PICKER, nxSettingControl(listOf("Auto", "Sideways Wiimote")))
        assertEquals(NxSettingControl.PICKER, nxSettingControl(listOf("Top screen", "Bottom screen")))
        assertEquals(NxSettingControl.PICKER, nxSettingControl(listOf("Abcdefghij", "Abcdefghij", "Abcde")))
    }

    @Test fun frontend_rows_carry_their_value_labels_and_index() {
        val m = model().openFrontend()
        val scaling = m.optionRow(m.rowIndex("Screen Scaling"))
        assertEquals(listOf("Auto", "Native", "Aspect", "Fullscreen"), scaling.choices)
        assertEquals(0, scaling.index)
        assertEquals(NxSettingControl.PICKER, scaling.control)   // four values total 26 characters: past the segmented limit
        val overlay = m.optionRow(m.rowIndex("Overlay"))
        assertEquals(listOf("None", "Aspect.png", "Native.png"), overlay.choices)
        assertEquals(0, overlay.index)
        assertEquals(129, m.optionRow(m.rowIndex("Offset screen X")).choices.size)
        assertEquals(NxSettingControl.PICKER, m.optionRow(m.rowIndex("Offset screen X")).control)
    }

    @Test fun core_option_rows_offer_their_visible_values() {
        val m = model()
        m.select(4); m.activate(4); m.activate(m.optionsRow("Emulator"))
        val hiddenValue = CoreOption("q", "hi", label = "Quality", values = listOf("lo", "hi", "max"), valueLabels = listOf("Low", "High", "Max"), hiddenValues = setOf("hi"))
        m.showCoreOptions(listOf(speed, hiddenValue), emptySet())
        assertEquals(listOf("1x", "2x"), m.optionRow(0).choices)
        assertEquals(0, m.optionRow(0).index)
        assertEquals(listOf("Low", "Max"), m.optionRow(1).choices)   // the hidden value is not offered
        assertEquals(-1, m.optionRow(1).index)                       // and, current, marks nothing
        assertEquals(MenuEffect.SetOption("q", "max"), m.setChoice(1, 1))
        assertEquals(1, m.optionRow(1).index)
    }

    @Test fun the_shader_row_names_the_preset_and_parameter_rows_carry_steps() {
        val m = shadersModel()
        val preset = m.optionRow(0)
        assertEquals("CRT Pie", preset.valueLabel)
        assertEquals(emptyList(), preset.choices)   // chosen in the picker, not stepped
        m.select(1); m.press(NxButton.A)                     // Shader Parameters
        val scanRow = m.optionRow(0)
        assertEquals(listOf("0.00", "0.50", "1.00"), scanRow.choices)
        assertEquals(1, scanRow.index)
        assertEquals(MenuEffect.SetShader("nx_shader_param_SCAN", "1.00"), m.setChoice(0, 2))
    }

    @Test fun disc_rows_carry_their_choices() {
        val d = model()
        d.setDiscs(current = 0, count = 3)
        val disc = d.state.page.rows[1] as MenuRow.Option
        assertEquals(listOf("Disc 1", "Disc 2", "Disc 3"), disc.choices)
        assertEquals(0, disc.index)
        assertEquals(MenuEffect.ChangeDisc(2), d.setChoice(1, 2))
        assertEquals("3/3", (d.state.page.rows[1] as MenuRow.Option).valueLabel)
    }

    @Test fun set_choice_matches_the_cycle_effect_and_selects_the_row() {
        val m = model().openFrontend()
        val scaling = m.rowIndex("Screen Scaling")
        m.select(scaling + 1)
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.SCALING, "Fullscreen"), m.setChoice(scaling, 3))
        assertEquals(scaling, m.state.page.selected)
        assertEquals("Fullscreen", m.optionRow(scaling).valueLabel)
        assertNull(m.setChoice(scaling, 3))                  // already that value
        assertNull(m.setChoice(scaling, -1))
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.SCALING, "Auto"), m.press(NxButton.RIGHT))   // the cycle still works
    }

    @Test fun a_opens_the_picker_and_the_dpad_drives_it() {
        val m = model().openConsoleSettings(group = OptionGroup.CONTROLS, tag = "WII")
        val layout = m.rowIndex("Wii Controller")
        m.select(layout)
        assertEquals(NxSettingControl.PICKER, m.optionRow(layout).control)
        assertNull(m.press(NxButton.A))
        val labels = WiiOptions.controllerRow.valueLabels
        assertEquals(MenuPopup.Picker(layout, "Wii Controller", labels, 0, 0), m.state.popup)
        m.press(NxButton.DOWN)
        assertEquals(1, (m.state.popup as MenuPopup.Picker).cursor)
        m.press(NxButton.UP); m.press(NxButton.UP)           // wraps
        assertEquals(4, (m.state.popup as MenuPopup.Picker).cursor)
        assertNull(m.press(NxButton.LEFT))                   // LEFT/RIGHT do nothing in the picker
        assertEquals(PageKind.Settings(OptionGroup.CONTROLS), m.state.page.kind)
        assertEquals(MenuEffect.SetFrontend(WiiOptions.CONTROLLER, WiiController.CLASSIC), m.press(NxButton.A))
        assertNull(m.state.popup)
        assertEquals(4, m.optionRow(layout).index)
        m.press(NxButton.A)
        assertEquals(4, (m.state.popup as MenuPopup.Picker).current)
        assertNull(m.press(NxButton.B))                      // B closes it, nothing set
        assertNull(m.state.popup)
        assertEquals(PageKind.Settings(OptionGroup.CONTROLS), m.state.page.kind)
        m.press(NxButton.A)
        assertEquals(MenuEffect.Close, m.press(NxButton.MENU))
        assertNull(m.state.popup)
    }

    @Test fun touch_events_open_pick_and_close_popups() {
        val m = model().openFrontend()
        val overlay = m.rowIndex("Overlay")                  // visual: its "Value ›" opens its live preview, not a list
        assertNull(m.optionEvent(OptionEvent.OpenPicker(overlay)))
        assertNull(m.state.popup)
        assertEquals(PageKind.Adjust(FrontendOptions.OVERLAY), m.state.page.kind)
        m.press(NxButton.B)
        assertEquals(overlay, m.state.page.selected)
        assertNull(m.optionEvent(OptionEvent.Pick(1)))      // no picker open
        // A tap on a visual row's control sets it, then its live preview shows it.
        assertEquals(MenuEffect.SetFrontend(FrontendOptions.SCALING, "Native"), m.optionEvent(OptionEvent.Choose(m.rowIndex("Screen Scaling"), 1)))
        assertEquals(PageKind.Adjust(FrontendOptions.SCALING), m.state.page.kind)
        m.press(NxButton.B)
        val hud = m.rowIndex("Debug HUD")
        m.optionEvent(OptionEvent.Info(hud))
        assertEquals(MenuPopup.Info("Debug HUD", FrontendOptions.option(FrontendOptions.DEBUG_HUD)!!.info), m.state.popup)
        assertEquals(hud, m.state.page.selected)
        m.optionEvent(OptionEvent.ClosePopup)
        assertNull(m.state.popup)
        m.optionEvent(OptionEvent.OpenPicker(overlay))
        m.press(NxButton.B)
        assertNull(m.state.popup)
        assertEquals(DISPLAY, m.state.page.kind)   // B closed the live preview, not the page
    }

    @Test fun no_popup_for_a_row_without_info_or_choices_and_a_page_change_closes_one() {
        val m = model().openCoreOptions()
        m.optionEvent(OptionEvent.Info(1))                   // Speed: no info
        assertNull(m.state.popup)
        m.select(0)                                          // a submenu: no picker
        m.openPicker(0)
        assertNull(m.state.popup)
        m.showInfo(0)                                        // a submenu's own text
        assertEquals(MenuPopup.Info("Video", "Display settings."), m.state.popup)
        m.closePopup()
        m.select(1); m.openPicker(1)
        assertIs<MenuPopup.Picker>(m.state.popup)
        m.showMessage("Save Changes", "Saved.")              // a page pushed over it
        assertNull(m.state.popup)
    }

    @Test fun x_shows_a_core_categorys_text_behind_its_icon() {
        val m = model().openCoreOptions()
        m.select(0)                                          // Video: compact
        assertEquals("", m.state.page.rows[0].info)
        assertTrue(m.state.page.rows[0].hasMoreInfo)
        assertTrue(Hint(NxButton.X, "Info") in hintsFor(m.state.page, m.state.page.rows[0], m.state.selectedShowsInfo))
        m.press(NxButton.X)
        assertEquals(MenuPopup.Info("Video", "Display settings."), m.state.popup)
    }

    @Test fun option_hints_name_what_a_does_per_control() {
        val switch = MenuRow.Option("HUD", "h", "Off", "x", choices = listOf("Off", "On"), index = 0)
        val picker = MenuRow.Option("Controller", "c", "Auto", "x", choices = WiiOptions.controllerRow.valueLabels, index = 0)
        val segments = MenuRow.Option("Size", "s", "Small", "x", choices = listOf("Small", "Large"), index = 0)
        val visual = segments.copy(visual = true)
        val page = MenuPage(DISPLAY, "F", listOf(switch, picker, segments, visual))
        // No ◄► Change: LEFT/RIGHT go between the pages, A changes the row.
        assertEquals(listOf(Hint(NxButton.A, "Toggle"), Hint(NxButton.B, "Back")), hintsFor(page, switch))
        assertEquals(listOf(Hint(NxButton.A, "Choose"), Hint(NxButton.X, "Info"), Hint(NxButton.B, "Back")), hintsFor(page, picker, infoTruncated = true))
        assertEquals(listOf(Hint(NxButton.A, "Change"), Hint(NxButton.B, "Back")), hintsFor(page, segments))
        assertEquals(listOf(Hint(NxButton.A, "Adjust"), Hint(NxButton.B, "Back")), hintsFor(page, visual))
        val sub = MenuRow.Submenu("Video", PageKind.Category("video"), "Display settings.")
        assertEquals(listOf(Hint(NxButton.A, "Open"), Hint(NxButton.X, "Info"), Hint(NxButton.B, "Back")), hintsFor(page, sub, infoTruncated = true))
    }

    @Test fun our_option_rows_show_a_short_line_and_keep_the_full_text() {
        val ours = ConsoleSettings.all + FrontendOptions.table
        for (o in ours) {
            assertTrue(o.brief.length <= 76 && '\n' !in o.brief, "${o.label}: ${o.brief}")
            assertTrue(o.info.isNotBlank() && o.info != o.brief, o.label)   // the full text kept for the info icon
        }
        // The full texts stay behind the info icon.
        assertTrue("Large screen: the big one, the other centred below it at\nleast half its size; under 2x, it fills the leftover height up to 2x." in FrontendOptions.option(NdsOptions.LAYOUT_PORTRAIT)!!.info)
        // In game: the short line on the row, the full text in its popup (the info icon / X without a truncation report).
        val m = model().openFrontend()
        val hud = m.rowIndex("Debug HUD")
        val o = FrontendOptions.option(FrontendOptions.DEBUG_HUD)!!
        assertEquals(o.brief, m.optionRow(hud).info)
        assertEquals(o.info, m.optionRow(hud).fullInfo)
        m.select(hud)
        assertTrue(m.state.selectedShowsInfo)
        assertTrue(Hint(NxButton.X, "Info") in hintsFor(m.state.page, m.optionRow(hud), m.state.selectedShowsInfo))
        m.press(NxButton.X)
        assertEquals(MenuPopup.Info("Debug HUD", o.info), m.state.popup)
        // The preset row and a core option are compact: their text behind the info icon only.
        val sh = shadersModel()
        assertEquals("", sh.optionRow(0).info)
        assertEquals(ShaderOptions.PRESET_INFO, sh.optionRow(0).detail)
        val core = model().openCoreOptions()
        core.press(NxButton.A)                               // Video category: Palette
        assertEquals("", core.optionRow(0).info)
        assertEquals("Colors.", core.optionRow(0).detail)
    }

    // ------------------------------------------------------------------ Options → Controls → Shortcuts

    private val r1 = ShortcutBinding(null, KeyCodes.BUTTON_R1)
    private val r2 = ShortcutBinding(null, KeyCodes.BUTTON_R2)
    private val menuR1 = ShortcutBinding(KeyCodes.BUTTON_MODE, KeyCodes.BUTTON_R1)

    /** The Options → Controls → Shortcuts page over [base] and [overrides], for [tag] (its hotkeys claimed). */
    private fun shortcuts(
        base: ShortcutSet = ShortcutSet.EMPTY,
        overrides: ShortcutOverrides = ShortcutOverrides.NONE,
        tag: String = plainTag,
        canRewind: Boolean = true,
        canMic: Boolean = false,
    ): InGameMenuModel {
        val m = model()
        m.setShortcuts(base, overrides, ConsoleHotkeys.claimed(tag), canRewind, canMic)
        m.openShortcuts()
        assertEquals(PageKind.Shortcuts, m.state.page.kind)
        return m
    }

    /** Options → Controls → Shortcuts, from the root. */
    private fun InGameMenuModel.openShortcuts() {
        select(4); activate(4)                                             // Options
        assertNull(activate(state.page.rows.indexOfFirst { it.label == "Controls" }))
        assertNull(activate(state.page.rows.indexOfFirst { it.label == "Shortcuts" }))
    }

    private fun InGameMenuModel.row(label: String): MenuRow.Option = state.page.rows.first { it.label == label } as MenuRow.Option
    private fun InGameMenuModel.selectRow(label: String) = select(state.page.rows.indexOfFirst { it.label == label })

    @Test fun save_and_quit_shortcut_is_named_quit_without_save_on_quit() {
        val m = model()
        m.saveOnQuit = false
        m.setShortcuts(ShortcutSet.EMPTY, ShortcutOverrides.NONE, ConsoleHotkeys.claimed(plainTag), true, false)
        m.openShortcuts()
        val labels = m.state.page.rows.map { it.label }
        assertTrue("Quit" in labels)
        assertFalse("Save & Quit" in labels)
    }

    // A core without save states: no Save State / Load State rows nor touch choices, and Save & Quit only quits.
    @Test fun no_save_state_shortcuts_without_save_states() {
        val m = model().apply { saveStates = false; refresh() }
        m.setShortcuts(ShortcutSet.EMPTY, ShortcutOverrides.NONE, ConsoleHotkeys.claimed(plainTag), true, false, canSaveStates = false)
        val options = m.state.page.rows.indexOfFirst { it.label == "Options" }
        m.select(options); m.activate(options)
        assertNull(m.activate(m.state.page.rows.indexOfFirst { it.label == "Controls" }))
        assertNull(m.activate(m.state.page.rows.indexOfFirst { it.label == "Shortcuts" }))
        val labels = m.state.page.rows.map { it.label }
        assertFalse("Save State" in labels)
        assertFalse("Load State" in labels)
        assertTrue("Quit" in labels)
        assertFalse("Save & Quit" in labels)
        val choices = m.row("Touch button 1").choices
        assertFalse("Save State" in choices)
        assertFalse("Load State" in choices)
        assertTrue("Reset Game" in choices)
        assertTrue("Game Switcher" in labels && "Game Switcher" in choices)
    }

    @Test fun inheritedShowsDefault() {
        val m = shortcuts(base = ShortcutSet(mapOf(ShortcutAction.TOGGLE_FF to r1), emptyMap()))
        assertEquals("R1 (default)", m.row("Toggle FF").valueLabel)
        assertEquals("None (default)", m.row("Hold FF").valueLabel)
        assertEquals("None (default)", m.row("Touch button 1").valueLabel)
    }

    @Test fun overrideShowsValue() {
        val m = shortcuts(
            base = ShortcutSet(mapOf(ShortcutAction.TOGGLE_FF to r1), emptyMap()),
            overrides = ShortcutOverrides(mapOf(ShortcutAction.TOGGLE_FF to menuR1, ShortcutAction.HOLD_FF to null), mapOf(TouchSlot.ONE to ShortcutAction.RESET)),
        )
        assertEquals("MENU+R1", m.row("Toggle FF").valueLabel)
        assertEquals("None", m.row("Hold FF").valueLabel)
        assertEquals("Reset Game", m.row("Touch button 1").valueLabel)
    }

    // Touch only: the bind rows give way to the page's intro text (the on-screen pad binds nothing); the overrides stay.
    @Test fun touchOnlyHidesTheBindRows() {
        val m = shortcuts(overrides = ShortcutOverrides(mapOf(ShortcutAction.TOGGLE_FF to menuR1), emptyMap()))
        assertEquals("", m.state.page.intro)
        m.setControllerConnected(false)
        assertEquals(listOf("Touch button 1", "Touch button 2", "Touch button 3", "Touch button 4"), m.state.page.rows.map { it.label })
        assertEquals(SHORTCUTS_NO_CONTROLLER, m.state.page.intro)
        assertEquals("Touch button 1", m.state.page.rows[m.state.page.selected].label)
        m.setControllerConnected(true)
        assertEquals("", m.state.page.intro)
        assertEquals("MENU+R1", m.row("Toggle FF").valueLabel)
    }

    @Test fun losingTheControllerEndsACapture() {
        val m = shortcuts()
        m.selectRow("Toggle FF")
        m.press(NxButton.A)
        assertTrue(m.capturingShortcut)
        m.setControllerConnected(false)
        assertFalse(m.capturingShortcut)
        assertFalse(m.takesKey(KeyCodes.BUTTON_R1, true))
    }

    @Test fun captureSetsOverride() {
        val m = shortcuts()
        m.selectRow("Toggle FF")
        assertNull(m.press(NxButton.A))
        assertTrue(m.capturingShortcut)
        assertEquals("Press a button…", m.row("Toggle FF").valueLabel)
        assertTrue(m.takesKey(KeyCodes.BUTTON_R1, down = true))
        val expected = ShortcutOverrides(mapOf(ShortcutAction.TOGGLE_FF to r1))
        assertEquals(MenuEffect.ShortcutsChanged(expected), m.captureKey(KeyCodes.BUTTON_R1, down = true))
        assertFalse(m.capturingShortcut)
        assertEquals(expected, m.shortcutOverrides)
        assertEquals("R1", m.row("Toggle FF").valueLabel)
        // Its release is the capture's too, never the menu's.
        assertTrue(m.takesKey(KeyCodes.BUTTON_R1, down = false))
        assertNull(m.captureKey(KeyCodes.BUTTON_R1, down = false))
        assertFalse(m.takesKey(KeyCodes.BUTTON_R1, down = false))
    }

    @Test fun captureMovesADuplicateAndCancels() {
        val m = shortcuts(overrides = ShortcutOverrides(mapOf(ShortcutAction.HOLD_FF to r1)))
        m.selectRow("Toggle FF"); m.press(NxButton.A)
        assertEquals(
            MenuEffect.ShortcutsChanged(ShortcutOverrides(mapOf(ShortcutAction.HOLD_FF to null, ShortcutAction.TOGGLE_FF to r1))),
            m.captureKey(KeyCodes.BUTTON_R1, down = true),
        )
        assertEquals("None", m.row("Hold FF").valueLabel)
        m.selectRow("Reset Game"); m.press(NxButton.A)
        assertNull(m.captureKey(KeyCodes.BUTTON_B, down = true))           // B cancels
        assertFalse(m.capturingShortcut)
        assertEquals("None (default)", m.row("Reset Game").valueLabel)
    }

    @Test fun menuWhileCapturingNeitherClosesNorBinds() {
        val m = shortcuts()
        m.selectRow("Toggle FF"); m.press(NxButton.A)
        assertNull(m.captureKey(KeyCodes.BUTTON_MODE, down = true))
        assertNull(m.captureKey(KeyCodes.BUTTON_MODE, down = false))       // MENU alone binds nothing
        assertTrue(m.capturingShortcut)
        assertNull(m.press(NxButton.MENU))                                 // a touch MENU neither
        assertEquals(PageKind.Shortcuts, m.state.page.kind)
        assertNull(m.press(NxButton.B))                                    // a touch B cancels
        assertFalse(m.capturingShortcut)
    }

    @Test fun claimedRefused() {
        val m = shortcuts(tag = "NDS")
        m.selectRow("Toggle FF"); m.press(NxButton.A)
        assertNull(m.captureKey(KeyCodes.BUTTON_R2, down = true))
        assertEquals(ShortcutOverrides.NONE, m.shortcutOverrides)
        assertEquals(PageKind.Message, m.state.page.kind)
        assertTrue("R2 is the stylus" in m.state.page.footer)
        m.press(NxButton.A)
        assertEquals("None (default)", m.row("Toggle FF").valueLabel)
    }

    @Test fun startRefusedWithMenuToo() {
        val m = shortcuts()
        m.selectRow("Toggle FF"); m.press(NxButton.A)
        assertNull(m.captureKey(KeyCodes.BUTTON_MODE, down = true))
        assertNull(m.captureKey(KeyCodes.BUTTON_START, down = true))
        assertEquals(ShortcutOverrides.NONE, m.shortcutOverrides)
        assertTrue("SELECT and START stay the game's" in m.state.page.footer)
    }

    @Test fun blockedRowUnavailable() {
        val m = shortcuts(base = ShortcutSet(mapOf(ShortcutAction.TOGGLE_FF to r2), emptyMap()), tag = "NDS")
        val row = m.row("Toggle FF")
        assertEquals("Unavailable", row.valueLabel)
        assertEquals("R2 is the stylus", row.info)
    }

    @Test fun xClearsToNoneHere() {
        val m = shortcuts(base = ShortcutSet(mapOf(ShortcutAction.TOGGLE_FF to r1), emptyMap()))
        m.selectRow("Toggle FF")
        assertEquals(MenuEffect.ShortcutsChanged(ShortcutOverrides(mapOf(ShortcutAction.TOGGLE_FF to null))), m.press(NxButton.X))
        assertEquals("None", m.row("Toggle FF").valueLabel)
    }

    @Test fun useDefaultDropsOverride() {
        val m = shortcuts(
            base = ShortcutSet(mapOf(ShortcutAction.TOGGLE_FF to r1), emptyMap()),
            overrides = ShortcutOverrides(mapOf(ShortcutAction.TOGGLE_FF to menuR1)),
        )
        m.selectRow("Toggle FF")
        assertEquals(MenuEffect.ShortcutsChanged(ShortcutOverrides.NONE), m.press(NxButton.Y))
        assertEquals("R1 (default)", m.row("Toggle FF").valueLabel)
        assertNull(m.press(NxButton.Y))                                    // already inherited
    }

    private val TURBO_LABELS = listOf("A", "B", "X", "Y", "L", "L2", "R", "R2").map { "Toggle Turbo $it" } + "Hold Turbo"
    private val TOUCH_LABELS = listOf("Touch button 1", "Touch button 2", "Touch button 3", "Touch button 4")

    @Test fun touchRowsCycleAndUseDefault() {
        val m = shortcuts(canRewind = false)
        m.selectRow("Touch button 1")
        assertEquals(listOf("None", "Toggle FF", "Hold FF", "Reset Game", "Save State", "Load State", "Game Switcher") + TURBO_LABELS, m.row("Touch button 1").choices)
        assertEquals(MenuEffect.ShortcutsChanged(ShortcutOverrides(touch = mapOf(TouchSlot.ONE to ShortcutAction.TOGGLE_FF))), m.stepRow(1))
        assertEquals("Toggle FF", m.row("Touch button 1").valueLabel)
        assertEquals(MenuEffect.ShortcutsChanged(ShortcutOverrides.NONE), m.press(NxButton.Y))
        assertEquals("None (default)", m.row("Touch button 1").valueLabel)
    }

    @Test fun noRewindRowsWithoutRewind() {
        assertEquals(
            listOf("Toggle FF", "Hold FF", "Reset Game", "Save State", "Load State", "Save & Quit", "Game Switcher") + TOUCH_LABELS,
            shortcuts(canRewind = false).state.page.rows.map { it.label },
        )
        assertEquals(
            listOf("Toggle FF", "Hold FF", "Toggle Rewind", "Hold Rewind", "Reset Game", "Save State", "Load State", "Save & Quit", "Game Switcher") + TOUCH_LABELS,
            shortcuts(canRewind = true).state.page.rows.map { it.label },
        )
    }

    @Test fun micRowOnlyOnMicConsoles() {
        assertTrue("Toggle mic" in shortcuts(canMic = true).state.page.rows.map { it.label })
        assertFalse("Toggle mic" in shortcuts(canMic = false).state.page.rows.map { it.label })
        val m = shortcuts(canMic = true)
        assertFalse("Toggle mic" in m.row("Touch button 1").choices)
    }

    @Test fun restoreDefaultsClears() {
        val m = model()
        m.setShortcuts(ShortcutSet.EMPTY, ShortcutOverrides(mapOf(ShortcutAction.TOGGLE_FF to r1)), ConsoleHotkeys.claimed(plainTag), true)
        m.select(4); m.activate(4)
        m.activate(m.state.page.rows.indexOfFirst { it.label == "Save Changes" })
        assertEquals(MenuEffect.RestoreDefaults, m.activate(m.state.page.rows.indexOfFirst { it.label == "Restore defaults" }))
        assertEquals(ShortcutOverrides.NONE, m.shortcutOverrides)
    }

    // ------------------------------------------------------------------ Options → Controls → Turbo

    /** The Options → Controls → Turbo page over [base] and [turboBase], with this console's [overrides] and [turbo]. */
    private fun turbo(
        base: ShortcutSet = ShortcutSet.EMPTY,
        overrides: ShortcutOverrides = ShortcutOverrides.NONE,
        turboBase: TurboValues = TurboValues.NONE,
        turbo: TurboValues = TurboValues.NONE,
        tag: String = "NES",   // no turbo of its own: every turbo row
    ): InGameMenuModel {
        val m = model().openConsoleSettings(group = OptionGroup.CONTROLS, tag = tag)
        m.setShortcuts(base, overrides, ConsoleHotkeys.claimed(tag), canRewind = true)
        m.setTurbo(turboBase, turbo)
        assertNull(m.activate(m.state.page.rows.indexOfFirst { it.label == "Turbo" }))
        assertEquals(PageKind.Turbo, m.state.page.kind)
        return m
    }

    private val TOGGLE_TURBO_LABELS = listOf("A", "B", "X", "Y", "L", "L2", "R", "R2").map { "Toggle Turbo $it" }

    @Test fun turboPageHoldsTheTurboShortcutsAndValues() {
        val m = turbo(base = ShortcutSet(mapOf(ShortcutAction.HOLD_TURBO to r1), emptyMap()), turboBase = TurboValues(mapOf(TurboOptions.PERIOD to "6")))
        assertEquals(listOf("Hold Turbo", "Hold Turbo Button", "Turbo Period", "Turbo Duty Cycle") + TOGGLE_TURBO_LABELS, m.state.page.rows.map { it.label })
        assertEquals("R1 (default)", m.row("Hold Turbo").valueLabel)
        assertEquals("B (default)", m.row("Hold Turbo Button").valueLabel)
        assertEquals("6 frames (default)", m.row("Turbo Period").valueLabel)        // Controls → Turbo's
        assertEquals("None (default)", m.row("Toggle Turbo A").valueLabel)
    }

    @Test fun aCoreWithItsOwnTurboAsksWhoFiresItAndDropsItsButtons() {
        val m = turbo(tag = "GBA")
        assertEquals(
            listOf("Hold Turbo", "Hold Turbo Button", "TA / TB Turbo", "Turbo Period", "Turbo Duty Cycle") +
                listOf("A", "B", "L", "L2", "R", "R2").map { "Toggle Turbo $it" },
            m.state.page.rows.map { it.label },
        )
        assertEquals("Emulator (default)", m.row("TA / TB Turbo").valueLabel)
        assertEquals(listOf("A", "B", "L", "L2", "R", "R2"), m.row("Hold Turbo Button").choices)
        m.selectRow("TA / TB Turbo")
        assertEquals(MenuEffect.TurboChanged(TurboValues(mapOf(TurboOptions.SOURCE to TurboOptions.SOURCE_APP))), m.stepRow(1))
        assertEquals("App", m.row("TA / TB Turbo").valueLabel)
    }

    @Test fun turboValueOverridesAndGoesBackToDefault() {
        val m = turbo(turboBase = TurboValues(mapOf(TurboOptions.PERIOD to "6")))
        m.selectRow("Turbo Period")
        val seven = TurboValues(mapOf(TurboOptions.PERIOD to "7"))
        assertEquals(MenuEffect.TurboChanged(seven), m.stepRow(1))
        assertEquals(seven, m.turboOverrides)
        assertEquals("7 frames", m.row("Turbo Period").valueLabel)
        assertEquals(MenuEffect.TurboChanged(TurboValues.NONE), m.press(NxButton.Y))
        assertEquals("6 frames (default)", m.row("Turbo Period").valueLabel)
        assertNull(m.press(NxButton.Y))                                    // already inherited
        val b = m.state.page.rows.indexOfFirst { it.label == "Hold Turbo Button" }
        assertEquals(MenuEffect.TurboChanged(TurboValues(mapOf(TurboOptions.BUTTON to "A"))), m.setChoice(b, 0))
        assertEquals("A", m.row("Hold Turbo Button").valueLabel)
    }

    @Test fun turboBindRowsBindAsShortcuts() {
        val m = turbo(base = ShortcutSet(mapOf(ShortcutAction.HOLD_TURBO to r1), emptyMap()))
        m.selectRow("Toggle Turbo A")
        assertNull(m.press(NxButton.A))
        assertTrue(m.capturingShortcut)
        val bound = ShortcutOverrides(mapOf(ShortcutAction.TOGGLE_TURBO_A to r2))
        assertEquals(MenuEffect.ShortcutsChanged(bound), m.captureKey(KeyCodes.BUTTON_R2, down = true))
        assertEquals("R2", m.row("Toggle Turbo A").valueLabel)
        m.selectRow("Hold Turbo")
        assertEquals(MenuEffect.ShortcutsChanged(bound.withBinding(ShortcutAction.HOLD_TURBO, null)), m.press(NxButton.X))
        assertEquals("None", m.row("Hold Turbo").valueLabel)
    }

    // X on a value has no None to set: it is the row's info, as on any option row.
    @Test fun xOnATurboValueSetsNothing() {
        val m = turbo()
        m.selectRow("Turbo Period")
        assertNull(m.press(NxButton.X))
        assertEquals(TurboValues.NONE, m.turboOverrides)
        assertEquals(MenuPopup.Info("Turbo Period", TurboOptions.row(TurboOptions.PERIOD)!!.info), m.state.popup)
    }

    @Test fun turboTouchOnlyKeepsTheValues() {
        val m = turbo()
        m.setControllerConnected(false)
        assertEquals(listOf("Hold Turbo Button", "Turbo Period", "Turbo Duty Cycle"), m.state.page.rows.map { it.label })
        assertEquals(TURBO_NO_CONTROLLER, m.state.page.intro)
    }

    @Test fun restoreDefaultsClearsTurbo() {
        val m = model()
        m.setTurbo(TurboValues.NONE, TurboValues(mapOf(TurboOptions.PERIOD to "8")))
        m.select(4); m.activate(4)
        m.activate(m.state.page.rows.indexOfFirst { it.label == "Save Changes" })
        assertEquals(MenuEffect.RestoreDefaults, m.activate(m.state.page.rows.indexOfFirst { it.label == "Restore defaults" }))
        assertEquals(TurboValues.NONE, m.turboOverrides)
    }

    @Test fun turboHints() {
        val m = turbo()
        val bind = listOf(Hint(NxButton.A, "Bind"), Hint(NxButton.X, "None"), Hint(NxButton.Y, "Default"), Hint(NxButton.B, "Back"))
        assertEquals(bind, hintsFor(m.state.page, m.row("Hold Turbo")))
        val value = hintsFor(m.state.page, m.row("Turbo Period"))
        assertEquals(listOf(NxButton.A, NxButton.Y, NxButton.B), value.map { it.button })   // no X None on a value
    }

    @Test fun shortcutsHints() {
        val m = shortcuts()
        m.selectRow("Toggle FF")
        val bind = listOf(Hint(NxButton.A, "Bind"), Hint(NxButton.X, "None"), Hint(NxButton.Y, "Default"), Hint(NxButton.B, "Back"))
        assertEquals(bind, hintsFor(m.state.page, m.row("Toggle FF")))
        m.press(NxButton.A)
        assertEquals(listOf(Hint(NxButton.B, "Cancel")), hintsFor(m.state.page, m.row("Toggle FF")))
        assertEquals(NxButton.A, hintsFor(m.state.page, m.row("Touch button 1")).first().button)   // A changes it: no ◄►
    }

    // ------------------------------------------------------------------ Options → Controls → Button Mapping

    private fun buttonMapping(tag: String = "PS", map: ButtonMap = ButtonMap.DEFAULT, gameCube: Boolean = false): InGameMenuModel {
        val m = model().openConsoleSettings(group = OptionGroup.CONTROLS, tag = tag)
        m.setButtonMap(map, wiiPad = null, newControls = false, gameCube = gameCube)
        assertNull(m.activate(m.state.page.rows.indexOfFirst { it.label == "Button Mapping" }))
        assertEquals(PageKind.ButtonMapping, m.state.page.kind)
        return m
    }

    @Test fun controlsPageOpensButtonMapping() {
        val controls = model().openConsoleSettings(group = OptionGroup.CONTROLS, tag = "PS")
        assertEquals(MenuRow.Submenu("Button Mapping", PageKind.ButtonMapping), controls.state.page.rows.first { it.label == "Button Mapping" })
        val m = buttonMapping()
        val first = m.state.page.rows.first() as MenuRow.Option
        assertEquals("×", first.label)
        assertEquals("A", first.valueLabel)
        assertEquals("Reset to default", m.state.page.rows.last().label)
    }

    @Test fun captureBindsAndSwaps() {
        val m = buttonMapping()
        m.selectRow("×")
        assertNull(m.press(NxButton.A))
        assertEquals("Press a button…", m.row("×").valueLabel)
        assertTrue(m.takesKey(KeyCodes.BUTTON_B, down = true))
        val effect = assertIs<MenuEffect.SetButtonMap>(m.captureKey(KeyCodes.BUTTON_B, down = true))
        assertEquals(MapKey.B, effect.map.keyFor(MapKey.A))
        assertEquals(effect.map, m.buttonMap)
        assertEquals("B", m.row("×").valueLabel)
        assertEquals("A", m.row("○").valueLabel)
        // B's release is the page's too, never the menu's (it would go back).
        assertTrue(m.takesKey(KeyCodes.BUTTON_B, down = false))
        assertNull(m.captureKey(KeyCodes.BUTTON_B, down = false))
        assertFalse(m.takesKey(KeyCodes.BUTTON_B, down = false))
        assertEquals(PageKind.ButtonMapping, m.state.page.kind)
    }

    @Test fun captureRefusesStart() {
        val m = buttonMapping()
        m.selectRow("×"); m.press(NxButton.A)
        assertNull(m.captureKey(KeyCodes.BUTTON_START, down = true))
        assertEquals(ButtonMap.DEFAULT, m.buttonMap)
        // The wait goes on, its row saying which keys bind.
        assertEquals(PageKind.ButtonMapping, m.state.page.kind)
        assertEquals("Press a button…", m.row("×").valueLabel)
        assertEquals("Pick A, B, X, Y, L1, R1, L2, R2, L3 or R3. Back cancels.", m.row("×").info)
        val bound = assertIs<MenuEffect.SetButtonMap>(m.captureKey(KeyCodes.BUTTON_B, down = true))   // a pad key after it still binds
        assertEquals(MapKey.B, bound.map.keyFor(MapKey.A))
    }

    @Test fun analogTriggersRefusedOnDreamcastAndGameCube() {
        for ((tag, gameCube) in listOf("DC" to false, "GC" to false, "WII" to true)) {
            val m = buttonMapping(tag, gameCube = gameCube)
            m.selectRow("A"); m.press(NxButton.A)
            assertNull(m.captureKey(KeyCodes.BUTTON_L2, down = true), tag)
            assertEquals(ButtonMap.DEFAULT, m.buttonMap, tag)
            assertEquals(PageKind.ButtonMapping, m.state.page.kind, tag)
            assertEquals("Pick A, B, X, Y, L1, R1, L3 or R3. Back cancels.", m.row("A").info, tag)
        }
    }

    @Test fun dsHotkeysAndCombosShowDimmed() {
        val m = buttonMapping("NDS")
        val swap = m.row("Swap screens")
        assertEquals("L2", swap.valueLabel)
        assertFalse(swap.enabled)
        assertTrue(m.row("A").enabled)
        m.selectRow("Swap screens")
        assertNull(m.press(NxButton.A))
        assertEquals("L2", m.row("Swap screens").valueLabel)   // no wait
        assertEquals(listOf(Hint(NxButton.B, "Back")), hintsFor(m.state.page, m.row("Swap screens")))
        val next = m.state.page.rows.filterIsInstance<MenuRow.Option>().single { it.label == "Next layout" }
        assertEquals("SELECT + Right", next.valueLabel)
        assertFalse(next.enabled)
        assertEquals("Reset to default", m.state.page.rows.last().label)
        // L2 can't be picked for another row either.
        m.selectRow("A"); m.press(NxButton.A)
        assertNull(m.captureKey(KeyCodes.BUTTON_L2, down = true))
        assertEquals("Pick A, B, X, Y, L1 or R1. Back cancels.", m.row("A").info)
    }

    @Test fun gameCubeDiscUnderWiiShowsGameCubeRows() {
        val m = buttonMapping("WII", map = ButtonMap.DEFAULT.bind(MapKey.A, MapKey.L2), gameCube = true)
        val labels = m.state.page.rows.map { it.label }
        assertTrue("Z" in labels, labels.toString())
        assertFalse("Recenter" in labels || "HOME" in labels, labels.toString())
        assertFalse(MapKey.L2 in MapKey.entries.filter { m.buttonMap.keyFor(it) != it }, m.buttonMap.toString())   // L2 kept on its own key
        assertEquals("A", m.row("A").valueLabel)
    }

    @Test fun dpadAndBackDoNotBind() {
        val m = buttonMapping()
        m.selectRow("×"); m.press(NxButton.A)
        assertNull(m.captureKey(KeyCodes.DPAD_LEFT, down = true))           // refused, as a d-pad direction is on Shortcuts
        assertEquals(PageKind.ButtonMapping, m.state.page.kind)
        assertEquals("Press a button…", m.row("×").valueLabel)              // still waiting
        assertNull(m.captureKey(KeyCodes.BACK, down = true))                // Back cancels
        assertEquals(PageKind.ButtonMapping, m.state.page.kind)
        assertEquals("A", m.row("×").valueLabel)
        assertFalse(m.takesKey(KeyCodes.BUTTON_A, down = true))
        m.selectRow("×"); m.press(NxButton.A)
        assertNull(m.press(NxButton.B))                                     // a touch B cancels
        assertEquals("A", m.row("×").valueLabel)
        assertEquals(PageKind.ButtonMapping, m.state.page.kind)
    }

    @Test fun resetToDefault() {
        val m = buttonMapping()
        m.selectRow("×"); m.press(NxButton.A)
        m.captureKey(KeyCodes.BUTTON_B, down = true)
        m.captureKey(KeyCodes.BUTTON_B, down = false)
        assertEquals(MenuEffect.SetButtonMap(ButtonMap.DEFAULT), m.activate(m.state.page.rows.indexOfFirst { it.label == "Reset to default" }))
        assertEquals(ButtonMap.DEFAULT, m.buttonMap)
        assertEquals("A", m.row("×").valueLabel)
    }

    @Test fun restoreDefaultsResetsTheButtonMap() {
        val m = model()
        m.setButtonMap(ButtonMap.DEFAULT.bind(MapKey.A, MapKey.B), wiiPad = null, newControls = false)
        m.select(4); m.activate(4)
        m.activate(m.state.page.rows.indexOfFirst { it.label == "Save Changes" })
        assertEquals(MenuEffect.RestoreDefaults, m.activate(m.state.page.rows.indexOfFirst { it.label == "Restore defaults" }))
        assertEquals(ButtonMap.DEFAULT, m.buttonMap)
    }

    @Test fun buttonMappingHints() {
        val m = buttonMapping()
        m.selectRow("×")
        assertEquals(listOf(Hint(NxButton.A, "Bind"), Hint(NxButton.B, "Back")), hintsFor(m.state.page, m.row("×")))
        m.press(NxButton.A)
        assertEquals(emptyList(), hintsFor(m.state.page, m.row("×")))     // B binds: Back cancels, as the row says
    }

    @Test fun everyConsoleOffersButtonMapping() {
        for (tag in listOf("GBA", "SNES", "NES", "GB", "GBC", "NDS", "3DS", "N64", "PS", "PSP", "PS2", "GC", "WII", "WIIU", "MD", "DC", "SATURN")) {
            val m = model().openConsoleSettings(group = OptionGroup.CONTROLS, tag = tag)
            assertTrue(m.state.page.rows.any { it.label == "Button Mapping" }, tag)
        }
    }
}
