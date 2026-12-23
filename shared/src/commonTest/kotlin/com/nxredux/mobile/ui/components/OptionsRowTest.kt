package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

/** The options row: NX Redux's value arrows and padding. */
class OptionsRowTest {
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
