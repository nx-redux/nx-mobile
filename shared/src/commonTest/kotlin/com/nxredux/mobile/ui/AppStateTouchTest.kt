package com.nxredux.mobile.ui

import com.nxredux.mobile.library.fits
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.settings.AccentPreset
import com.nxredux.mobile.settings.GameRumble
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.PadVibration
import com.nxredux.mobile.settings.SecondaryAccent
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.NoUserData
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.ToolPins
import com.nxredux.mobile.storage.UserDataStore
import com.nxredux.mobile.ui.components.FooterMode
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.NxSettingEvent
import com.nxredux.mobile.ui.components.NxSettingRowTap
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.components.flipped
import com.nxredux.mobile.ui.components.fullInfo
import com.nxredux.mobile.ui.components.nxTap
import com.nxredux.mobile.ui.components.rowTap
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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred

/** Touch: which rows open on one tap and which take two, and the settings rows as touch controls. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateTouchTest : AppStateRig() {
    /** A tap on main menu row [i], as [MainMenuScreen] provides it: a game (Continue, a pin) or a Home pinned tool takes two taps. */
    private fun mainTap(state: AppState, i: Int) =
        tap(state, i, opens = !mainRowTakesTwoTaps(assertIs<Screen.Systems>(state.screen.value).rows.getOrNull(i)))

    @Test fun one_tap_opens_a_settings_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettingsMenu()
        tap(state, 2)                                                   // Appearance, opened at once
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        tap(state, 3)                                                   // Secondary accent: highlighted and stepped, as A does
        assertEquals(3, state.selection.value.index)
        assertNotEquals(com.nxredux.mobile.settings.SecondaryAccent.DEFAULT, settings.secondaryAccent)
    }

    @Test fun one_tap_opens_a_retroachievements_row() = runTest {
        val (state, _) = stateWithAchievements()
        openRa(state)
        assertIs<Screen.RetroAchievements>(state.screen.value)
        tap(state, raPageRow(Screen.RaSettings(emptyList()))!!)          // Settings, in one tap
        assertIs<Screen.RaSettings>(state.screen.value)
    }

    @Test fun a_game_list_row_takes_two_taps_to_play() = runTest {
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), runner = runner, data = FakeUserData(recents = listOf(Recent(mk), Recent(tetris))))
        state.load()
        state.openList(ListSource.Recent)
        val games = assertIs<Screen.Games>(state.screen.value)
        val i = 1
        assertEquals(0, state.selection.value.index)
        tap(state, i, opens = false)                                    // highlights only
        assertTrue(runner.launched.isEmpty()); assertEquals(i, state.selection.value.index)
        tap(state, i, opens = false)                                    // the highlighted game plays
        assertEquals(1, runner.launched.size)
        assertEquals(games.entries[i].game.path, runner.launched.single().gamePath)
    }

    @Test fun a_hidden_game_takes_two_taps_to_unhide() = runTest {
        val data = FakeUserData(hidden = listOf(mario, "/Roms/Commodore 64 (C64)/Boulder Dash 2.chd"))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        openHiddenList(state)
        assertEquals(0, state.selection.value.index)
        tap(state, 1, opens = false)                                    // highlights only
        assertEquals(2, data.hidden.size); assertEquals(1, state.selection.value.index)
        tap(state, 1, opens = false)                                    // the highlighted game unhides
        assertEquals(listOf(mario), data.hidden)
    }

    @Test fun a_context_menu_over_a_game_list_opens_on_one_tap() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GBA" })
        state.onButton(NxButton.MENU)
        val menu = assertIs<Screen.Games>(state.screen.value).menu!!
        val at = menu.items.indexOfFirst { it.kind == ContextKind.EMULATOR }
        assertNotEquals(menu.index, at)
        nxTap(at, at == menu.index, opens = true, state::menuSelect) { state.menuOpen() }   // the overlay is a one-tap list
        assertNotNull(assertIs<Screen.Games>(state.screen.value).menu!!.sub)   // the Emulator submenu, in one tap
    }

    // The save state is read before the menu opens: a highlight that moved meanwhile gets no menu for the row it left.
    @Test fun a_context_menu_does_not_open_for_a_row_the_highlight_left_during_the_save_read() = runTest {
        var gate: CompletableDeferred<Unit>? = null
        val data = object : UserDataStore by NoUserData {
            override suspend fun resumeInfo(tag: String, fileName: String): ResumeInfo { gate?.await(); return ResumeInfo.NONE }
        }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), data = data)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GB" })
        assertTrue(assertIs<Screen.Games>(state.screen.value).entries.size > 1)
        gate = CompletableDeferred()
        state.onButton(NxButton.MENU)
        state.onButton(NxButton.DOWN)
        gate.complete(Unit); advanceUntilIdle()
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        gate = null
        state.onButton(NxButton.MENU)
        assertNotNull(assertIs<Screen.Games>(state.screen.value).menu)
    }

    @Test fun a_main_menu_console_opens_on_one_tap() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        val menu = assertIs<Screen.Systems>(state.screen.value)
        val gba = menu.rows.indexOfFirst { (it as? MainRow.System)?.system?.tag == "GBA" }
        if (state.selection.value.index == gba) state.select(if (gba == 0) 1 else 0)
        mainTap(state, gba)
        assertEquals("GBA", assertIs<ListSource.Console>(assertIs<Screen.Games>(state.screen.value).source).system.tag)
    }

    @Test fun home_continue_and_a_pinned_game_take_two_taps() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"), Shortcut(tetris, "Tetris")))
        val state = state(MemorySettings(ContentRef("Home")), runner = runner, data = data)
        state.load(); advanceUntilIdle()
        val rows = state.screen.value.homeRows
        val pin = rows.indexOfFirst { it is MainRow.Pin }
        assertIs<MainRow.Continue>(rows[0])
        state.select(0)
        mainTap(state, pin)                                             // highlights only
        assertTrue(runner.launched.isEmpty()); assertEquals(pin, state.selection.value.index)
        mainTap(state, pin); advanceUntilIdle()                         // the highlighted pin plays
        assertEquals(mario, runner.launched.single().gamePath)
        runner.launched.clear()
        stepUntil({ state.screen.value is Screen.Systems }) { state.onButton(NxButton.B) }
        state.selectHome { it is MainRow.Pin }                          // Tetris, back as a pin
        mainTap(state, 0)                                               // Continue: highlights only
        assertTrue(runner.launched.isEmpty()); assertEquals(0, state.selection.value.index)
    }

    @Test fun a_home_pinned_tool_takes_two_taps() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "GAME_TIME" }   // Game Tracker pinned on Home
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), FakeUserData(recents = listOf(Recent(tetris))),
            gameTime = HomeGameTime(), privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        val tool = state.screen.value.homeRows.indexOfFirst { it is MainRow.PinnedTool }
        assertTrue(tool >= 0); state.select(0)
        mainTap(state, tool); advanceUntilIdle()                        // highlights only
        assertIs<Screen.Systems>(state.screen.value); assertEquals(tool, state.selection.value.index)
        mainTap(state, tool); advanceUntilIdle()                        // the highlighted tool opens
        assertIs<Screen.GameTime>(state.screen.value)
    }

    // A Tools tab tool opens on one tap.
    @Test fun a_tools_tab_tool_opens_on_one_tap() = runTest {
        val state = b2Home(games = 6, tools = 7); state.load(); advanceUntilIdle()
        state.onHomeLayout(TALL); advanceUntilIdle()
        assertEquals(7, state.homeSheetTools().size)
        stepUntil({ state.screen.value.menuTab == MenuCategory.TOOLS }) { state.onButton(NxButton.R1) }
        val tools = assertIs<Screen.Systems>(state.screen.value)
        val settings = tools.rows.indexOfFirst { (it as? MainRow.Tool)?.row?.kind == ToolKind.SETTINGS }
        assertTrue(settings >= 0)
        if (state.selection.value.index == settings) state.select(if (settings == 0) 1 else 0)
        mainTap(state, settings); advanceUntilIdle()                    // a Tools tab tool: opened at once
        assertIs<Screen.SettingsMenu>(state.screen.value)
    }

    // Touch only: a value row of three or more opens a chooser (every value, the current one marked); a pick applies it.
    @Test fun touch_a_multi_value_setting_opens_a_chooser_and_a_pick_applies() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onFooterMode(FooterMode.BUTTONS)
        state.openSettings(SettingsSection.APPEARANCE)
        state.settingEvent(NxSettingEvent.OpenPicker(3))                   // Secondary accent's picker
        val chooser = state.chooser.value ?: error("no chooser")
        assertEquals("Secondary accent", chooser.title)
        assertEquals(SecondaryAccent.entries.map { it.label }, chooser.labels)
        assertEquals(SecondaryAccent.entries.indexOf(settings.secondaryAccent), chooser.selected)
        assertEquals(SecondaryAccent.DEFAULT, settings.secondaryAccent)    // opening changes nothing
        val pick = (chooser.selected + 2) % chooser.labels.size
        state.chooseValue(pick)
        assertEquals(SecondaryAccent.entries[pick], settings.secondaryAccent)
        assertNull(state.chooser.value)
        assertEquals(chooser.labels[pick], assertIs<Screen.Settings>(state.screen.value).rows[3].secondary)
    }

    @Test fun touch_the_chooser_moves_picks_with_a_and_b_closes_it_unchanged() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onFooterMode(FooterMode.BUTTONS)
        state.openSettings(SettingsSection.APPEARANCE)
        state.settingEvent(NxSettingEvent.OpenPicker(2))                   // Accent's picker
        val before = settings.accent
        state.onButton(NxButton.DOWN)
        assertEquals((state.chooser.value!!.labels.indexOf(before.label) + 1) % state.chooser.value!!.labels.size, state.chooser.value!!.selected)
        state.onButton(NxButton.B)
        assertNull(state.chooser.value); assertEquals(before, settings.accent)
        state.settingEvent(NxSettingEvent.OpenPicker(2)); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        assertEquals(before.step(1), settings.accent)
    }

    @Test fun touch_a_two_value_setting_flips_and_a_controller_opens_the_picker() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onFooterMode(FooterMode.BUTTONS)
        state.openSettings(SettingsSection.SAVES)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.EXTRACTED_NAME }); state.openSelected()
        assertNull(state.chooser.value); assertEquals(true, settings.useExtractedFileName)   // two values: a tap flips
        state.onFooterMode(FooterMode.HINTS)
        state.openSettings(SettingsSection.APPEARANCE)
        val accent = settings.accent
        state.select(2); state.openSelected()                              // Accent: its swatches step on A
        assertNull(state.chooser.value); assertEquals(accent.step(1), settings.accent)
    }

    // Game lists' layout is segmented (all four styles side by side): A steps it, a segment sets it; Default emulators' rows pick.
    @Test fun touch_the_default_emulator_opens_a_chooser_and_game_lists_layout_is_segmented() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onFooterMode(FooterMode.BUTTONS)
        state.openSettings(SettingsSection.LAYOUT_GAMES_TAB)
        val page = assertIs<Screen.Settings>(state.screen.value)
        val layout = page.rows.indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }
        val touch = settingsTouchRow(page.rows[layout], page.choices[layout], page.section)
        assertEquals(listOf("List", "Grid", "Carousel", "Minimal"), touch.choices)
        assertEquals(NxSettingControl.SEGMENTED, touch.control)
        state.select(layout); state.openSelected()                        // A: a step, no picker
        assertNull(state.chooser.value); assertEquals(MenuStyle.GRID, settings.gameListStyle)
        state.settingEvent(NxSettingEvent.Choose(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }, 3))   // a segment
        assertEquals(MenuStyle.MINIMAL, settings.gameListStyle)
        state.openSettings(SettingsSection.DEFAULT_EMULATORS)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val i = rows.indexOfFirst { it.enabled && it.kind == SettingsKind.DEFAULT_TAG && (CoreRegistry.consoles.first { c -> c.id == it.consoleId }.tags.size >= 2) }
        assertTrue(i >= 0)
        state.select(i); state.openSelected()
        assertEquals(CoreRegistry.consoles.first { it.id == rows[i].consoleId }.tags.size, state.chooser.value!!.labels.size)
    }

    // Touch rows (the in-game menu's): every value row carries its values and the current one, in LEFT / RIGHT order.
    @Test fun settings_value_rows_carry_their_choices_and_index() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, launcher = FakeLauncher(home = true))
        state.load()
        fun choices(section: SettingsSection, kind: SettingsKind): SettingChoices? {
            state.openSettings(section)
            val s = assertIs<Screen.Settings>(state.screen.value)
            assertEquals(s.rows.size, s.choices.size)
            return s.choices[s.rows.indexOfFirst { it.kind == kind }]
        }
        assertEquals(SettingChoices(listOf("NX Carbon", "NX Onyx", "NX Obsidian", "NX Plasma", "NX Ember", "NX Volt", "NX Tide"), 0), choices(SettingsSection.APPEARANCE, SettingsKind.PAD_THEME))
        assertEquals(SettingChoices(AccentPreset.entries.map { it.label }, 0), choices(SettingsSection.APPEARANCE, SettingsKind.ACCENT))
        assertNull(choices(SettingsSection.APPEARANCE, SettingsKind.RESET_DEFAULTS))
        assertEquals(SettingChoices(listOf("Off", "On"), 0), choices(SettingsSection.SAVES, SettingsKind.EXTRACTED_NAME))
        assertEquals(SettingChoices(listOf("Off", "On"), 1), choices(SettingsSection.SYSTEM, SettingsKind.PAUSE_UNFOCUSED))
        assertEquals(SettingChoices(listOf("Hide", "Show"), 1), choices(SettingsSection.LAYOUT_TOP_ROW, SettingsKind.RECENT_ICON))
        assertEquals(SettingChoices(listOf("List", "Grid", "Carousel", "Minimal"), 0), choices(SettingsSection.LAYOUT_GAMES_TAB, SettingsKind.GAME_LIST_STYLE))
        assertEquals(SettingChoices(listOf("Full screen", "List"), 0), choices(SettingsSection.LAYOUT_SWITCHER, SettingsKind.SWITCHER_LAYOUT))
        assertEquals(SettingChoices(listOf("Off", "On"), 1), choices(SettingsSection.SYSTEM, SettingsKind.HOME_SCREEN))   // Android answers it
        assertNull(choices(SettingsSection.APPEARANCE, SettingsKind.BUTTON_LAYOUT))                                          // a page, not a value
        // Default emulators: a console of several tags its emulators; one of a single tag none (dimmed).
        state.openSettings(SettingsSection.DEFAULT_EMULATORS)
        val d = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("gpSP (GBA)", "mGBA (MGBA)"), d.choices[d.rows.indexOfFirst { it.consoleId == "gba" }]?.labels)
        assertNull(d.choices[d.rows.indexOfFirst { it.consoleId == "gb" }])
        // Every page with a value row draws touch rows, Library, System (its About rows too) and Emulation; Import saves keeps its own.
        for (section in listOf(SettingsSection.IMPORT_SAVES)) assertFalse(settingsTouchPage(state.settingsPreview(section)), section.name)
        for (section in listOf(SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU, SettingsSection.LAYOUT_HOME, SettingsSection.CONTROLS, SettingsSection.SAVES, SettingsSection.SYSTEM, SettingsSection.DEFAULT_EMULATORS, SettingsSection.BUTTON_LAYOUT, SettingsSection.LIBRARY, SettingsSection.EMULATORS))
            assertTrue(settingsTouchPage(state.settingsPreview(section)), section.name)
    }

    // A touch pick sets the value by its index, as LEFT / RIGHT would step it there (side effects too); the row is selected.
    @Test fun choose_setting_sets_a_value_by_index_and_selects_its_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val previews = mutableListOf<GameRumble>()
        val launcher = FakeLauncher(home = false)
        val state = state(settings, rumblePreview = { previews += it }, launcher = launcher)
        state.load()
        state.openSettings(SettingsSection.CONTROLS)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val rumble = rows().indexOfFirst { it.kind == SettingsKind.GAME_RUMBLE }
        state.settingEvent(NxSettingEvent.Choose(rumble, 3))
        assertEquals(GameRumble.entries[3], settings.gameRumble)
        assertEquals(listOf(GameRumble.entries[3]), previews)                     // the preview pulse, as a step plays
        assertEquals(rumble, state.selection.value.index)
        state.chooseSetting(rumble, 3)
        assertEquals(1, previews.size)                                            // already the one: nothing
        state.openSettings(SettingsSection.APPEARANCE)
        val pad = rows().indexOfFirst { it.kind == SettingsKind.PAD_SKIN }
        state.settingEvent(NxSettingEvent.Choose(pad, 0))                         // the switch: Off
        assertFalse(settings.padSkin); assertEquals("Off", rows()[pad].secondary)
        state.chooseSetting(pad, 7)                                               // out of range
        assertFalse(settings.padSkin)
        state.openSettings(SettingsSection.SYSTEM)
        state.chooseSetting(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.HOME_SCREEN }, 1)
        assertEquals(listOf(true), launcher.homeRequests)                         // Android is asked, as A does
        state.openSettings(SettingsSection.DEFAULT_EMULATORS)
        val gb = assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.consoleId == "gb" }
        state.chooseSetting(gb, 1)                                                // dimmed (one emulator): nothing
        assertEquals(emptyMap(), settings.defaultTags)
    }

    // A picker row (many or long values) opens its picker on a tap or A; a segmented row steps after A; a switch flips.
    @Test fun picker_rows_open_the_picker_and_others_step_or_flip() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        state.settingEvent(NxSettingEvent.OpenPicker(2))                          // Accent
        val picker = state.chooser.value ?: error("no picker")
        assertEquals("Accent", picker.title); assertEquals(0, picker.current); assertEquals(0, picker.selected)
        state.onButton(NxButton.UP)                                               // wraps to the last
        assertEquals(AccentPreset.entries.lastIndex, state.chooser.value!!.selected)
        state.chooseValue(4)
        assertNull(state.chooser.value); assertEquals(AccentPreset.entries[4], settings.accent)
        state.openSettings(SettingsSection.CONTROLS)
        state.select(0); state.padStep(NxButton.RIGHT)                               // Pad vibration: segmented, A then RIGHT steps
        assertNull(state.chooser.value); assertEquals(PadVibration.DEFAULT.step(1), settings.padVibration)
        state.openSettings(SettingsSection.APPEARANCE)
        val pad = assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.PAD_SKIN }
        state.select(pad); state.onButton(NxButton.A)                             // a switch flips
        assertFalse(settings.padSkin)
    }

    // A tap on a row's label focuses it and changes nothing, however often; its control acts at once; an opener opens.
    @Test fun settings_label_tap_focuses_control_tap_acts_opener_opens() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val pad = rows().indexOfFirst { it.kind == SettingsKind.PAD_SKIN }
        val before = settings.padSkin
        assertEquals(NxSettingRowTap.FOCUS, touchRowAt(state, pad).rowTap)
        labelTap(state, pad)                                                      // focus: the row, its value unchanged
        assertEquals(pad, state.selection.value.index); assertEquals(before, settings.padSkin)
        labelTap(state, pad)                                                      // again, on the focused row: still nothing
        assertEquals(pad, state.selection.value.index); assertEquals(before, settings.padSkin)
        assertIs<Screen.Settings>(state.screen.value)
        state.select(0)
        state.settingEvent(NxSettingEvent.Choose(pad, touchRowAt(state, pad).flipped))   // the switch itself: flips, focused
        assertEquals(!before, settings.padSkin); assertEquals(pad, state.selection.value.index)
        state.openSettings(SettingsSection.CONTROLS)
        val vibration = rows().indexOfFirst { it.kind == SettingsKind.PAD_VIBRATION }   // segmented: the label focuses only
        val vib = settings.padVibration
        labelTap(state, vibration); labelTap(state, vibration)
        assertEquals(vib, settings.padVibration); assertEquals(vibration, state.selection.value.index)
        val shortcuts = rows().indexOfFirst { it.kind == SettingsKind.SHORTCUTS }
        assertEquals(NxSettingRowTap.OPEN, touchRowAt(state, shortcuts).rowTap)
        labelTap(state, shortcuts)                                                // a `›` row: one tap opens it
        assertEquals(SettingsSection.SHORTCUTS, assertIs<Screen.Settings>(state.screen.value).section)
    }

    // A long press shows any row's description, even a line that fits with nothing more behind it; a row without one: nothing.
    @Test fun settings_long_press_shows_a_description_that_fits_and_nothing_without_one() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_HOME)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val shelf = rows.indexOfFirst { it.kind == SettingsKind.SHELF_SHOWN && it.shelf == HomeShelf.NOT_STARTED }
        val touch = touchRowAt(state, shelf)
        assertTrue(touch.info.isNotBlank()); assertFalse(nxShowsInfo(touch, state.settingInfoTruncated.value))   // fits: no icon, no X Info
        state.settingEvent(NxSettingEvent.Info(shelf))                            // the long press
        assertEquals(touch.info, state.settingInfo.value?.text); assertEquals(shelf, state.selection.value.index)
        state.closeSettingInfo()
        state.openSettings(SettingsSection.SYSTEM)
        val version = assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.INFO }
        assertTrue(touchRowAt(state, version).fullInfo.isBlank())
        state.select(0)
        state.settingEvent(NxSettingEvent.Info(version))                          // no description: nothing
        assertNull(state.settingInfo.value); assertEquals(0, state.selection.value.index)
    }
}
