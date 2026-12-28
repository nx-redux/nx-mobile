package com.nxredux.mobile.ui

import com.nxredux.mobile.options.ConsoleRow
import com.nxredux.mobile.options.CoreOption
import com.nxredux.mobile.options.PadOptions
import com.nxredux.mobile.settings.InfoElement
import com.nxredux.mobile.settings.InfoKey
import com.nxredux.mobile.settings.InfoPage
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.TitleElement
import com.nxredux.mobile.settings.TitleKey
import com.nxredux.mobile.settings.TitlePage
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.NxSettingRow
import com.nxredux.mobile.ui.components.NxTouchRowSizes
import com.nxredux.mobile.ui.components.TOUCH_ROW_AIR
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.components.fittedTo
import com.nxredux.mobile.ui.components.flipped
import com.nxredux.mobile.ui.components.fullInfo
import com.nxredux.mobile.ui.components.hasMoreInfo
import com.nxredux.mobile.ui.components.nxSettingControl
import com.nxredux.mobile.ui.components.nxSwitchOnIndex
import com.nxredux.mobile.ui.layouts.HomeShelf
import com.nxredux.mobile.ui.pad.NxButton
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Settings / Emulator Settings touch rows: their controls, values, descriptions and hints. */
class SettingsTouchRowsTest {
    @Test fun controlFollowsTheValues() {
        assertEquals(NxSettingControl.SWITCH, nxSettingControl(listOf("Off", "On")))
        assertEquals(NxSettingControl.SWITCH, nxSettingControl(listOf("Hide", "Show")))
        assertEquals(NxSettingControl.SWITCH, nxSettingControl(listOf("enabled", "disabled")))
        assertEquals(NxSettingControl.SEGMENTED, nxSettingControl(listOf("NX Carbon", "NX Onyx")))
        assertEquals(NxSettingControl.SEGMENTED, nxSettingControl(listOf("Off", "Light", "Medium", "Strong")))
        assertEquals(NxSettingControl.PICKER, nxSettingControl(listOf("Full screen", "List")))   // a label too long for a segment
        assertEquals(NxSettingControl.PICKER, nxSettingControl(listOf("List", "Grid", "Carousel", "Backdrop", "Minimal")))   // five values
        assertEquals(NxSettingControl.PICKER, nxSettingControl(listOf("Controller", "Background", "None", "Wheel")))   // too long together
        assertEquals(NxSettingControl.VALUE, nxSettingControl(listOf("Only")))
        assertEquals(NxSettingControl.VALUE, nxSettingControl(emptyList()))
    }

    @Test fun switchKnowsWhichValueIsOn() {
        assertEquals(1, nxSwitchOnIndex(listOf("Off", "On")))
        assertEquals(0, nxSwitchOnIndex(listOf("Show", "Hide")))
        assertEquals(1, nxSwitchOnIndex(listOf(" hide ", "SHOW")))
        assertEquals(-1, nxSwitchOnIndex(listOf("On", "Auto")))
        assertEquals(0, NxSettingRow("x", choices = listOf("Off", "On"), index = 1).flipped)
        assertEquals(1, NxSettingRow("x", choices = listOf("Off", "On"), index = -1).flipped)
    }

    @Test fun fullInfoIsTheLongerText() {
        val short = NxSettingRow("x", info = "Short", detail = "Short, and much more")
        assertTrue(short.hasMoreInfo); assertEquals("Short, and much more", short.fullInfo)
        val plain = NxSettingRow("x", info = "All of it")
        assertFalse(plain.hasMoreInfo); assertEquals("All of it", plain.fullInfo)
    }

    @Test fun settingsRowsBecomeTouchRows() {
        val rumble = settingsTouchRow(SettingsRow(SettingsKind.GAME_RUMBLE, "Game rumble", "Medium"), SettingChoices(listOf("Off", "Light", "Medium", "Strong"), 2))
        assertEquals(listOf("Off", "Light", "Medium", "Strong"), rumble.choices); assertEquals(2, rumble.index)
        assertEquals(NxSettingControl.SEGMENTED, rumble.control); assertEquals(null, rumble.value)
        assertEquals("", rumble.info); assertTrue(rumble.hasMoreInfo)   // compact, its text behind the info icon
        // A dimmed row shows its value only; a page's opener its value and `›`; an action neither.
        val gb = settingsTouchRow(SettingsRow(SettingsKind.DEFAULT_TAG, "Game Boy", "Gambatte (GB)", consoleId = "gb", enabled = false), null)
        assertEquals(emptyList(), gb.choices); assertEquals("Gambatte (GB)", gb.value); assertFalse(gb.enabled)
        val padLayout = settingsTouchRow(SettingsRow(SettingsKind.BUTTON_LAYOUT, "Button layout", "Default"), null)
        assertTrue(padLayout.opens); assertEquals("Default", padLayout.value)
        val reset = settingsTouchRow(SettingsRow(SettingsKind.RESET_DEFAULTS, RESET_DEFAULTS_LABEL), null, SettingsSection.APPEARANCE)
        assertFalse(reset.opens); assertEquals(null, reset.value); assertTrue(reset.pillButton)
        assertEquals("", reset.info); assertEquals("", reset.detail)
    }

    // Controls' Reset to defaults is a standalone pill button without extra info text (the confirm modal explains scope).
    @Test fun controlsResetIsAPillWithoutInfoText() {
        val reset = settingsTouchRow(SettingsRow(SettingsKind.RESET_DEFAULTS, RESET_DEFAULTS_LABEL), null, SettingsSection.CONTROLS)
        assertTrue(reset.pillButton)
        assertEquals("", reset.info)
        assertEquals("", reset.detail)
    }

    @Test fun aDroppedRowIsCompactWithItsTextBehindTheIcon() {
        val accent = settingsTouchRow(SettingsRow(SettingsKind.ACCENT, "Accent", "White"), null)
        assertEquals("", accent.info)
        assertTrue(accent.detail.startsWith("The selection colour")); assertTrue(accent.hasMoreInfo)
        assertEquals(accent.detail, accent.fullInfo)
    }

    // Library's Add ROM folder reads as an add row: a "+" before its name, its line under it.
    @Test fun addRomFolderIsAnAddRowWithItsLine() {
        val add = settingsTouchRow(SettingsRow(SettingsKind.ADD_EXTRA, "Add ROM folder"), null)
        assertTrue(add.adds)
        assertEquals("Scan another folder for games too, such as one on an SD card", add.info)
        assertFalse(settingsTouchRow(SettingsRow(SettingsKind.SAVES, "Saves"), null).adds)
    }

    @Test fun pickUpAgainAndTheTopRowIconsDescribeThemselves() {
        assertEquals("Games you last played over two weeks ago", settingsTouchRow(SettingsRow(SettingsKind.SHELF_SHOWN, "Pick up again", "Show", shelf = HomeShelf.PICK_UP), null).info)
        assertTrue("SELECT" in settingsTouchRow(SettingsRow(SettingsKind.RECENT_ICON, "Recent icon", "Show"), null).fullInfo)
        assertTrue("START" in settingsTouchRow(SettingsRow(SettingsKind.SEARCH_ICON, "Search icon", "Show"), null).fullInfo)
        val count = settingsTouchRow(SettingsRow(SettingsKind.TITLE_SHOWN, "Count", "Show", title = TitleKey(TitlePage.CONSOLES, TitleElement.COUNT)), null)
        assertTrue("game count" in count.fullInfo, count.fullInfo)
        // The Games page's Name is the selected game's, on every game list.
        val games = settingsTouchRow(SettingsRow(SettingsKind.TITLE_SHOWN, "Name", "Show", title = TitleKey(TitlePage.GAMES, TitleElement.NAME)), null)
        assertTrue("selected game's name" in games.fullInfo, games.fullInfo)
        val console = settingsTouchRow(SettingsRow(SettingsKind.TITLE_SHOWN, "Console", "Show", title = TitleKey(TitlePage.GAMES, TitleElement.CONSOLE)), null)
        assertTrue("selected game's console" in console.fullInfo, console.fullInfo)
        // Under the Page title heading the names say it all: no line, the text behind the icon.
        for (page in TitlePage.entries) for (e in page.elements) {
            val row = settingsTouchRow(SettingsRow(SettingsKind.TITLE_SHOWN, e.label, "Show", title = TitleKey(page, e)), null)
            assertEquals("", row.info, "$page $e")
            assertTrue(row.hasMoreInfo, "$page $e")
        }
    }

    // No help, reset or onboarding text names the Extra info row: each page's Info group took its place.
    @Test fun noTextNamesTheRemovedExtraInfoRow() {
        val reset = settingsTouchRow(SettingsRow(SettingsKind.RESET_DEFAULTS, "Reset to defaults"), null, SettingsSection.MAIN_MENU)
        val stats = settingsTouchRow(SettingsRow(SettingsKind.HOME_STATS, "Stats", "Show"), null, SettingsSection.LAYOUT_HOME)
        val ask = settingsResetAsk(Screen.Settings(SettingsSection.MAIN_MENU, listOf(SettingsRow(SettingsKind.RESET_DEFAULTS, "Reset to defaults"))), 0)!!
        for (text in listOf(reset.fullInfo, stats.fullInfo, ask.text)) assertTrue("Extra info" !in text, text)
        assertTrue("Info groups" in ask.text, ask.text)
    }

    // An Info row has a line only where its name leaves something out; its full text says that a tablet and two screens
    // show everything. The Top row switches say it all by name.
    @Test fun infoAndTabsRowsDescribeThemselves() {
        for (page in InfoPage.entries) for (e in page.elements) {
            val row = settingsTouchRow(SettingsRow(SettingsKind.INFO_SHOWN, e.label, "Show", info = InfoKey(page, e)), null, SettingsSection.LAYOUT_HOME)
            assertEquals(e != InfoElement.DESCRIPTION, row.info.isNotEmpty(), "$page $e")
            assertTrue(row.hasMoreInfo, "$page $e")
            assertTrue(row.fullInfo.endsWith("On a tablet and on two screens everything shows."), "$page $e")
        }
        val time = settingsTouchRow(SettingsRow(SettingsKind.INFO_SHOWN, "Play time", "Show", info = InfoKey(InfoPage.HOME, InfoElement.PLAY_TIME)), null)
        assertTrue("Home's reasons leave out the time too" in time.fullInfo)
        for (kind in listOf(SettingsKind.TAB_WORDS, SettingsKind.TAB_NAME, SettingsKind.RECENT_ICON, SettingsKind.SEARCH_ICON, SettingsKind.LAYOUT_OPTIONS)) {
            val row = settingsTouchRow(SettingsRow(kind, "", "Show"), null)
            assertEquals("", row.info, "$kind")
            assertTrue(row.hasMoreInfo, "$kind")
        }
        assertTrue("collection's name over its game list" in settingsTouchRow(SettingsRow(SettingsKind.TAB_NAME, "Tab name", "Show"), null).fullInfo)
    }

    // Layouts' group rows say nothing on the row (no line, no info icon, no X Info); each group's page says it under its title.
    @Test fun layoutsGroupRowsHaveNoDescription() {
        val groups = SettingsSection.entries.filter { it.layoutGroup }
        assertEquals(9, groups.size)
        for (g in groups) {
            val row = settingsTouchRow(SettingsRow(g.opener!!, g.label, "List"), null, SettingsSection.MAIN_MENU)
            assertEquals("", row.info, "$g"); assertEquals("", row.detail, "$g")
            assertFalse(nxShowsInfo(row, null), "$g")
            assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Select")), settingsHints(listOf(SettingsRow(g.opener, g.label)), 0, row, info = false))
        }
    }

    // Every touch row: its text (the name, then its description's own lines) with the same air above and below.
    @Test fun touchRowsKeepTheSameAirWhateverTheirText() {
        val sizes = NxTouchRowSizes(row = 100.dp, segments = 30.dp, bare = 64.dp, labelLineDp = 20.dp, descLineDp = 18.dp)
        val air = TOUCH_ROW_AIR * 2
        assertEquals(20.dp + air, sizes.height(descLines = 0, segmentsBelow = false))            // the name alone: no list-pitch minimum
        assertEquals(20.dp + 18.dp + air, sizes.height(descLines = 1, segmentsBelow = false))   // one line: no room for a second
        assertEquals(20.dp + 36.dp + air, sizes.height(descLines = 2, segmentsBelow = false))
        assertEquals(sizes.height(2, false), sizes.height(5, false))                              // at most two lines (then an ellipsis)
        assertEquals(20.dp + 18.dp + air + 30.dp, sizes.height(descLines = 1, segmentsBelow = true))   // segments under the text add their line
        assertEquals(24.dp + air, sizes.height(descLines = 0, segmentsBelow = false, control = 24.dp))   // a switch taller than the name
        for (lines in 0..2) assertEquals(air, sizes.height(lines, false) - (20.dp + 18.dp * lines))
    }

    // Every one-line row is one height: the tallest control's line, whether the row has a picker, segments or plain text.
    @Test fun oneLineRowsAreOneHeightWhateverTheirControl() {
        val sizes = NxTouchRowSizes(row = 100.dp, segments = 30.dp, bare = 64.dp, labelLineDp = 20.dp, descLineDp = 18.dp, controlMin = 29.dp)
        val air = TOUCH_ROW_AIR * 2
        assertEquals(29.dp + air, sizes.height(descLines = 0, segmentsBelow = false))                    // a value as text
        assertEquals(29.dp + air, sizes.height(descLines = 0, segmentsBelow = false, control = 29.dp))   // a picker
        assertEquals(20.dp + 18.dp + air, sizes.height(descLines = 1, segmentsBelow = false))           // a described row is taller anyway
        assertEquals(20.dp + air + 30.dp, sizes.height(descLines = 0, segmentsBelow = true))              // a control under the name: the name's line alone
    }

    // Game lists' layout is segmented while its five styles fit on a line; too narrow even for that, a picker.
    @Test fun aForcedSegmentedRowFallsBackToAPickerWhenItsLineIsTooNarrow() {
        val styles = listOf("List", "Grid", "Carousel", "Backdrop", "Minimal")
        val row = settingsTouchRow(SettingsRow(SettingsKind.GAME_LIST_STYLE, "Layout", "List"), SettingChoices(styles, 0))
        assertEquals(NxSettingControl.SEGMENTED, row.control)
        assertEquals(NxSettingControl.SEGMENTED, row.fittedTo { true }.control)
        assertEquals(NxSettingControl.PICKER, row.fittedTo { false }.control)
        assertEquals(styles, row.fittedTo { false }.choices)
        val accent = NxSettingRow("Pad vibration", choices = listOf("Off", "Low", "High"), index = 0)
        assertEquals(accent, accent.fittedTo { false })                                       // a row not forced: as it is
        // The Game Switcher's layout likewise: Full screen and List as segments, not a picker, though "Full screen" is long.
        val switcher = settingsTouchRow(SettingsRow(SettingsKind.SWITCHER_LAYOUT, "Layout", "List"), SettingChoices(listOf("Full screen", "List"), 1))
        assertEquals(NxSettingControl.SEGMENTED, switcher.control)
    }

    @Test fun aKeptRowShowsItsShortLine() {
        val shelf = settingsTouchRow(SettingsRow(SettingsKind.SHELF_SHOWN, "New shelf", shelf = HomeShelf.NEW), null)
        assertEquals("Games found in the last 30 days", shelf.info); assertTrue(shelf.hasMoreInfo)
        val notStarted = settingsTouchRow(SettingsRow(SettingsKind.SHELF_SHOWN, "Not started shelf", shelf = HomeShelf.NOT_STARTED), null)
        assertEquals("Games you have never played", notStarted.info); assertFalse(notStarted.hasMoreInfo)   // the line alone: no info icon
        val stats = settingsTouchRow(SettingsRow(SettingsKind.HOME_STATS, "Stats"), null)
        assertEquals("This month and Most played", stats.info)
        assertTrue("cards" in stats.detail && "tablet" in stats.detail && "stats strip" !in stats.detail, stats.detail)
        // All files access: a line only for the warning.
        assertEquals("", settingsInfo(SettingsRow(SettingsKind.ALL_FILES, "All files access")).line)
        assertEquals("Off: some ROM folders can't be read", settingsInfo(SettingsRow(SettingsKind.ALL_FILES, "All files access", note = "Off: some ROM folders can't be read")).line)
    }

    @Test fun micAccessRowHasItsInfoText() {
        val row = SettingsRow(SettingsKind.MIC_ACCESS, "Microphone access", "Off")
        assertEquals("Lets DS and 3DS games hear the Mic toggle's live mic", settingsInfo(row).detail)
    }

    @Test fun everyDescriptionLineFitsTwoRowLines() {
        val rows = SettingsKind.entries.map { SettingsRow(it, "x") } + listOf(
            SettingsRow(SettingsKind.TAB_SHOWN, "x", category = MenuCategory.COLLECTIONS),
            SettingsRow(SettingsKind.MENU_STYLE, "x", category = MenuCategory.COLLECTIONS),
            SettingsRow(SettingsKind.SHELF_SHOWN, "x", shelf = HomeShelf.NOT_STARTED),
            SettingsRow(SettingsKind.HINT_SHOWN, "x", hint = NxButton.SELECT),
            SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "x", landscape = true),
            SettingsRow(SettingsKind.DEFAULT_TAG, "x", enabled = false),
        )
        for (r in rows) for (section in listOf(null, SettingsSection.MAIN_MENU, SettingsSection.CONTROLS)) {
            val t = settingsInfo(r, section)
            assertTrue(t.line.length <= 70, "${r.kind}: ${t.line}")
            assertTrue(t.detail.isEmpty() || t.detail.length > t.line.length, "${r.kind}: its detail says more")
        }
    }

    @Test fun touchHintsFollowTheControl() {
        val rows = listOf(SettingsRow(SettingsKind.PAD_SKIN, "Pad skin", "On"), SettingsRow(SettingsKind.ACCENT, "Accent", "White"))
        val back = Hint(NxButton.B, "Back")
        assertEquals(listOf(back, Hint(NxButton.A, "Toggle"), Hint(NxButton.X, "Info")),
            settingsHints(rows, 0, NxSettingRow("Pad skin", choices = listOf("Off", "On"), index = 1), info = true))
        assertEquals(listOf(back, Hint(NxButton.A, "Choose")), settingsHints(rows, 1, NxSettingRow("Accent", choices = List(9) { "c$it" }, index = 0)))
        assertEquals(listOf(back, Hint(NxButton.A, "Change")), settingsHints(rows, 1, NxSettingRow("Pad theme", choices = listOf("NX Carbon", "NX Onyx"), index = 0)))   // segmented: A, then LEFT / RIGHT
        assertEquals(listOf(back, Hint(NxButton.A, "Select")), settingsHints(rows, 1))   // no touch row
    }

    @Test fun emulatorRowsBecomeTouchRows() {
        assertTrue(emulatorTouchRow(EmulatorRow.Header("Console settings")).section)
        assertTrue(emulatorTouchRow(EmulatorRow.Gap).spacer)
        assertTrue(emulatorTouchRow(EmulatorRow.Category("video", "Video")).opens)
        val opt = CoreOption("opt_a", "y", label = "Option A", info = "What A does", values = listOf("x", "y", "z"), defaultValue = "x")
        val core = emulatorTouchRow(EmulatorRow.Core(opt, inCategory = false))
        assertEquals(listOf("x", "y", "z"), core.choices); assertEquals(1, core.index)
        assertEquals("", core.info); assertEquals("What A does", core.detail); assertTrue(core.hasMoreInfo)   // the core's text: info icon only
        assertEquals(NxSettingControl.SEGMENTED, core.control)
        val pad = PadOptions.segaPadRow
        val console = emulatorTouchRow(EmulatorRow.Console(ConsoleRow(pad, pad.default)))
        assertEquals(pad.values.map(pad::labelOf), console.choices); assertEquals(pad.values.indexOf(pad.default), console.index)
        assertEquals("", console.info); assertEquals(pad.info, console.detail)
        assertTrue(emulatorTouchRow(EmulatorRow.UseEmulatorSettings).pillButton)
        assertEquals("", emulatorTouchRow(EmulatorRow.UseEmulatorSettings).info)
        assertTrue(emulatorTouchRow(EmulatorRow.ResetDefaults).pillButton)
        assertEquals("", emulatorTouchRow(EmulatorRow.ResetDefaults).info)
        assertEquals("", emulatorTouchRow(EmulatorRow.ResetDefaults).detail)
    }

    @Test fun emulatorHintsFollowTheControl() {
        val opt = CoreOption("opt_a", "x", label = "Option A", values = listOf("x", "y"), defaultValue = "x")
        val row = EmulatorRow.Core(opt, inCategory = false)
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Select")), emulatorOptionsHints(row))
        val many = NxSettingRow("Option A", info = "cut", choices = List(6) { "v$it" }, index = 0)
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Choose"), Hint(NxButton.X, "Info")), emulatorOptionsHints(row, many, truncated = "cut"))
    }

    @Test fun settingValuePicksByIndex() {
        var value = "b"
        val after = mutableListOf<String>()
        val v = SettingValue(listOf("a", "b", "c"), value, { value = it }, { it.uppercase() }, after = { after += it })
        assertEquals(listOf("A", "B", "C"), v.labels); assertEquals(1, v.index)
        v.changeTo(2); assertEquals("c", value); assertEquals(listOf("c"), after)
        v.changeTo(1); assertEquals(listOf("c"), after)   // already the one (as v read it): nothing
        v.changeTo(5); assertEquals("c", value)            // out of range: nothing
        assertEquals(null, SettingValue(listOf(1, 2), 1, {}, after = {}).labels)
    }
}
