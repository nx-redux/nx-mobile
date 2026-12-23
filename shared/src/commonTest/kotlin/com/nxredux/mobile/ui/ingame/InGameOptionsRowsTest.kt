package com.nxredux.mobile.ui.ingame

import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.NxTouchRowSizes
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.components.fullInfo
import com.nxredux.mobile.ui.components.hasMoreInfo
import com.nxredux.mobile.ui.components.segmentsBelow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The in-game options rows as the Settings list draws them ([asSettingRow]) and what a tap on one does ([optionRowTap]). */
class InGameOptionsRowsTest {
    private val onOff = listOf("On", "Off")
    private val three = listOf("Low", "Mid", "High")
    private val many = listOf("1x", "2x", "3x", "4x", "5x", "6x")

    @Test fun anOptionKeepsItsControl() {
        val rows = listOf(
            MenuRow.Option("Switch", "k", "On", choices = onOff, index = 0),
            MenuRow.Option("Segments", "k", "Mid", choices = three, index = 1),
            MenuRow.Option("Picker", "k", "3x", choices = many, index = 2),
            MenuRow.Option("Value", "k", "A + B"),
            MenuRow.Option("Shader", "k", "crt.slangp", opensList = true),
        )
        rows.forEach { assertEquals(it.control, it.asSettingRow().control, it.label) }
        assertEquals(NxSettingControl.PICKER, rows.last().asSettingRow().control)
    }

    @Test fun anOptionShowsTheValueAsTheMenuWordsIt() {
        val row = MenuRow.Option("3D Resolution", "k", "Auto · 2x now", "brief", choices = many, index = 0, detail = "the long text")
        val mapped = row.asSettingRow()
        assertEquals("Auto · 2x now", mapped.shown)
        assertEquals(many, mapped.choices)
        assertEquals(0, mapped.index)
        assertEquals("brief", mapped.info)
        assertEquals(row.hasMoreInfo, mapped.hasMoreInfo)
        assertEquals(row.fullInfo, mapped.fullInfo)
    }

    @Test fun aDisabledOptionStaysDisabledAndOnlyTheSelectedOneIsEdited() {
        assertFalse(MenuRow.Option("Key", "k", "A", enabled = false).asSettingRow().enabled)
        assertTrue(MenuRow.Option("Key", "k", "A").asSettingRow(editing = true).editing)
        assertFalse(MenuRow.Option("Key", "k", "A").asSettingRow().editing)
    }

    @Test fun aSubmenuOpensButAPresetDoesNot() {
        assertTrue(MenuRow.Submenu("Parameters", PageKind.ShaderParams).asSettingRow().opens)
        assertFalse(MenuRow.Submenu("crt", PageKind.ShaderPick("crt.slangp")).asSettingRow().opens)
    }

    @Test fun anActionIsItsWordAlone() {
        val mapped = MenuRow.Action("Reset Parameters", MenuAction.RESET_SHADER_PARAMS).asSettingRow()
        assertTrue(mapped.word)
        assertFalse(mapped.opens)
    }

    @Test fun aRowTapActsOnItsControl() {
        val events = mutableListOf<Any>()
        fun tap(row: MenuRow) = optionRowTap(row, 3, { events += "select $it" }, { events += it })
        tap(MenuRow.Option("Switch", "k", "On", choices = onOff, index = 0))!!()
        tap(MenuRow.Option("Picker", "k", "3x", choices = many, index = 2))!!()
        tap(MenuRow.Option("Segments", "k", "Mid", choices = three, index = 1))!!()
        assertEquals(listOf<Any>(OptionEvent.Choose(3, 1), OptionEvent.OpenPicker(3), "select 3"), events)
    }

    @Test fun aVisualOrDisabledOptionAndEveryOtherRowTakeTheListsTap() {
        fun tap(row: MenuRow) = optionRowTap(row, 0, {}, {})
        assertNull(tap(MenuRow.Option("Scaling", "k", "Fit", visual = true, choices = three, index = 0)))
        assertNull(tap(MenuRow.Option("Key", "k", "A", choices = onOff, index = 0, enabled = false)))
        assertNull(tap(MenuRow.Submenu("Parameters", PageKind.ShaderParams)))
        assertNull(tap(MenuRow.Action("Reset Parameters", MenuAction.RESET_SHADER_PARAMS)))
    }

    @Test fun segmentsGoUnderTheTextOnlyOnAnEnabledRowTheyDontFitBeside() {
        val narrow = NxTouchRowSizes(row = 60.dp, segments = 30.dp, segmentsRight = { _, _ -> false })
        val wide = NxTouchRowSizes(row = 60.dp, segments = 30.dp, segmentsRight = { _, _ -> true })
        val row = MenuRow.Option("Segments", "k", "Mid", choices = three, index = 1)
        assertTrue(narrow.segmentsBelow(row.asSettingRow()))
        assertFalse(wide.segmentsBelow(row.asSettingRow()))
        // Dimmed, it is its value as text on the right: nothing to press under it.
        assertFalse(narrow.segmentsBelow(row.copy(enabled = false).asSettingRow()))
    }
}
