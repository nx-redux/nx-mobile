package com.nxredux.mobile.ui.nx

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals

/** The options row: a list row's pitch and label, its value a little smaller, NX Redux's value arrows and padding. */
class OptionsRowTest {
    // An options row's label is 0.8 of its list's label, the value 0.8 of that.
    @Test fun labelIsFourFifthsOfTheListLabelAndTheValueOfThat() {
        assertEquals(16f, nxOptionsLabelSize(20.sp).value, 1e-4f)
        assertEquals(12.8f, nxOptionsValueSize(20.sp).value, 1e-4f)
    }

    @Test fun innerPaddingIsTenDp() {
        assertEquals(10f, NxOptionsInnerPad.value)
    }

    @Test fun arrowsOnlyOnASelectedCycleableRow() {
        assertEquals("< On >", nxOptionsValueText("On", selected = true, cycleable = true))
        assertEquals("On", nxOptionsValueText("On", selected = false, cycleable = true))
        assertEquals("12 games", nxOptionsValueText("12 games", selected = true, cycleable = false))
        assertEquals("12 games", nxOptionsValueText("12 games", selected = false, cycleable = false))
    }

    @Test fun aPlainListRowIsNotCycleable() {
        assertEquals(false, NxRow("Zelda").cycleable)
    }
}
