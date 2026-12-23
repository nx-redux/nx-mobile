package com.nxredux.mobile.options

import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TurboOptionsTest {
    @Test fun defaultsAreTheHandheldCadence() {
        assertEquals(TurboSettings(4, 2, NxButton.B), TurboSettings.parse(emptyMap()))
        assertEquals(TurboSettings.parse(TurboOptions.table.associate { it.key to it.default }), TurboSettings.parse(emptyMap()))
    }

    @Test fun halfPeriodFollowsThePeriod() {
        assertEquals(TurboSettings(6, 3), TurboSettings.parse(mapOf(TurboOptions.PERIOD to "6")))
        assertEquals(TurboSettings(7, 3), TurboSettings.parse(mapOf(TurboOptions.PERIOD to "7", TurboOptions.DUTY_CYCLE to TurboOptions.HALF_PERIOD)))
    }

    @Test fun dutyCycleIsFramesPressed() {
        assertEquals(TurboSettings(6, 1), TurboSettings.parse(mapOf(TurboOptions.PERIOD to "6", TurboOptions.DUTY_CYCLE to "1")))
        assertEquals(TurboSettings(4, 9), TurboSettings.parse(mapOf(TurboOptions.DUTY_CYCLE to "9")))   // never released, as RetroArch
    }

    @Test fun turboButtonGoesByTheShortcutsNames() {
        assertEquals(NxButton.L1, TurboSettings.parse(mapOf(TurboOptions.BUTTON to "L")).button)
        assertEquals(NxButton.R2, TurboSettings.parse(mapOf(TurboOptions.BUTTON to "R2")).button)
        for (v in listOf("L1", "START", "")) assertEquals(NxButton.B, TurboSettings.parse(mapOf(TurboOptions.BUTTON to v)).button)
    }

    @Test fun unknownValuesFallBack() {
        for (v in listOf("1", "31", "x")) assertEquals(TurboSettings(), TurboSettings.parse(mapOf(TurboOptions.PERIOD to v)))
        for (v in listOf("0", "31", "x")) assertEquals(TurboSettings(), TurboSettings.parse(mapOf(TurboOptions.DUTY_CYCLE to v)))
    }

    @Test fun whoFiresTheCoresTurboIsTheEmulatorUnlessApp() {
        assertFalse(TurboSettings.parse(emptyMap()).appTurbo)
        assertTrue(TurboSettings.parse(mapOf(TurboOptions.SOURCE to TurboOptions.SOURCE_APP)).appTurbo)
        assertFalse(TurboSettings.parse(mapOf(TurboOptions.SOURCE to "x")).appTurbo)
    }

    @Test fun onlyACoreWithItsOwnTurboGetsTheSourceRow() {
        val keys = { tag: String? -> TurboOptions.rows(tag).map { it.key } }
        val values = listOf(TurboOptions.BUTTON, TurboOptions.PERIOD, TurboOptions.DUTY_CYCLE)
        assertEquals(values, keys(null))
        assertEquals(values, keys("NES"))
        for (tag in listOf("GB", "GBC", "SGB", "GBA", "MGBA", "FC", "FDS")) assertEquals(listOf(TurboOptions.BUTTON, TurboOptions.SOURCE, TurboOptions.PERIOD, TurboOptions.DUTY_CYCLE), keys(tag))
        assertEquals(null, TurboOptions.row(TurboOptions.SOURCE, "NES"))
    }

    @Test fun aCoresTurboButtonsLeaveTurboButton() {
        val choices = { tag: String? -> TurboOptions.row(TurboOptions.BUTTON, tag)!!.values }
        assertEquals(listOf("A", "B", "X", "Y", "L", "L2", "R", "R2"), choices("NES"))
        assertEquals(listOf("A", "B", "L", "L2", "R", "R2"), choices("GB"))
        assertEquals(listOf("A", "B", "L", "L2", "R", "R2"), choices("FC"))
        assertEquals(listOf("A", "B", "L", "L2", "R", "R2"), choices("FDS"))
        assertEquals(listOf("A", "B", "L", "L2", "R", "R2"), choices("GBA"))
        assertEquals(listOf("A", "B", "L", "R"), choices("MGBA"))
    }

    @Test fun rowsAreCompact() {
        for (o in TurboOptions.table) {
            assertEquals("", o.brief, o.label)
            assertTrue(o.info.isNotBlank(), o.label)
            assertTrue(o.valueLabels.isEmpty() || o.valueLabels.size == o.values.size, o.label)
        }
        fun row(key: String) = TurboOptions.table.first { it.key == key }
        assertEquals("Half Period", row(TurboOptions.DUTY_CYCLE).labelOf(TurboOptions.HALF_PERIOD))
        assertEquals("4 frames", row(TurboOptions.PERIOD).labelOf("4"))
        assertEquals(listOf("A", "B", "X", "Y", "L", "L2", "R", "R2"), row(TurboOptions.BUTTON).values)
    }

    // Turbo has its own pages: no console's settings list a turbo value, nor read one as a frontend value.
    @Test fun noConsoleRowIsATurboValue() {
        for (tag in listOf("GBA", "NES", "FBN", "NDS", "PS")) {
            assertTrue(ConsoleSettings.tableFor(tag).none { it in TurboOptions.table }, tag)
            assertTrue(FrontendOptions.defaults(tag).keys.none { TurboOptions.row(it) != null }, tag)
        }
    }

    @Test fun valuesKeepOnlyWhatARowOffers() {
        val v = TurboValues.fromConfig(mapOf(TurboOptions.PERIOD to "6", TurboOptions.BUTTON to "L1", TurboOptions.DUTY_CYCLE to "2", "nx_other" to "1"))
        assertEquals(TurboValues(mapOf(TurboOptions.PERIOD to "6", TurboOptions.DUTY_CYCLE to "2")), v)
        assertEquals(listOf(TurboOptions.PERIOD, TurboOptions.DUTY_CYCLE), TurboValues.toConfig(v).map { it.first })
    }

    @Test fun aLevelOverridesTheOneUnderIt() {
        val base = TurboValues(mapOf(TurboOptions.PERIOD to "6", TurboOptions.BUTTON to "A"))
        val game = TurboValues.NONE.with(TurboOptions.PERIOD, "8")
        assertEquals(TurboSettings(8, 4, NxButton.A), game.over(base))
        assertEquals(TurboSettings(6, 3, NxButton.A), game.inheriting(TurboOptions.PERIOD).over(base))
        assertEquals(TurboValues.NONE, TurboValues.NONE.with("nx_other", "1"))
    }

    @Test fun valuesKeepRowOrder() {
        val v = TurboValues.NONE.with(TurboOptions.DUTY_CYCLE, "1").with(TurboOptions.BUTTON, "X")
        assertEquals(listOf(TurboOptions.BUTTON, TurboOptions.DUTY_CYCLE), v.values.keys.toList())
    }

    @Test fun encodedValuesReadBack() {
        val v = TurboValues(mapOf(TurboOptions.BUTTON to "R2", TurboOptions.DUTY_CYCLE to TurboOptions.HALF_PERIOD))
        assertEquals(v, TurboValues.decode(TurboValues.encode(v)))
        assertEquals("", TurboValues.encode(TurboValues.NONE))
        assertEquals(TurboValues.NONE, TurboValues.decode(""))
        assertEquals(TurboValues.NONE, TurboValues.decode("garbage;nx_turbo_period=99"))
    }

    // A save drops every turbo line it doesn't write, so a value given back inherits; other lines stay.
    @Test fun saveDropsTheValuesGivenBack() {
        val drop = TurboValues.droppedOnSave(TurboValues(mapOf(TurboOptions.PERIOD to "6")))
        assertFalse(drop(TurboOptions.PERIOD))
        assertTrue(drop(TurboOptions.BUTTON))
        assertTrue(drop(TurboOptions.DUTY_CYCLE))
        assertFalse(drop("nx_bind_hold_turbo"))
        assertFalse(drop(SpeedOptions.MAX_FF))
    }
}
