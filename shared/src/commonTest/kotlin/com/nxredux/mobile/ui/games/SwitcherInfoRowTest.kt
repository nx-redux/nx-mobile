package com.nxredux.mobile.ui.games

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SwitcherInfoRowTest {
    @Test fun infoThatFitsBesideTheHintsExactlyIsShown() {
        assertTrue(switcherInfoFits(infoWidth = 500f, hintsWidth = 200f, rowWidth = 724f, gap = 24f))
    }

    @Test fun onePixelOverIsLeftOut() {
        assertFalse(switcherInfoFits(infoWidth = 501f, hintsWidth = 200f, rowWidth = 724f, gap = 24f))
    }

    @Test fun withNoHintsTheWholeRowIsTheInfosAndNoGapIsKept() {
        assertTrue(switcherInfoFits(infoWidth = 724f, hintsWidth = 0f, rowWidth = 724f, gap = 24f))
        assertFalse(switcherInfoFits(infoWidth = 725f, hintsWidth = 0f, rowWidth = 724f, gap = 24f))
    }

    @Test fun aRowNarrowerThanTheHintsLeavesTheInfoOut() {
        assertFalse(switcherInfoFits(infoWidth = 10f, hintsWidth = 300f, rowWidth = 280f, gap = 24f))
    }
}
