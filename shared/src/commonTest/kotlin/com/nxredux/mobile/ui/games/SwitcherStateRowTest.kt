package com.nxredux.mobile.ui.games

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SwitcherStateRowTest {
    @Test fun stateThatFitsBesideTheHintsExactlyIsShown() {
        assertTrue(switcherStateFits(stateWidth = 500f, hintsWidth = 200f, rowWidth = 724f, gap = 24f))
    }

    @Test fun onePixelOverIsLeftOut() {
        assertFalse(switcherStateFits(stateWidth = 501f, hintsWidth = 200f, rowWidth = 724f, gap = 24f))
    }

    @Test fun withNoHintsTheWholeRowIsTheStatesAndNoGapIsKept() {
        assertTrue(switcherStateFits(stateWidth = 724f, hintsWidth = 0f, rowWidth = 724f, gap = 24f))
        assertFalse(switcherStateFits(stateWidth = 725f, hintsWidth = 0f, rowWidth = 724f, gap = 24f))
    }

    @Test fun aRowNarrowerThanTheHintsLeavesTheStateOut() {
        assertFalse(switcherStateFits(stateWidth = 10f, hintsWidth = 300f, rowWidth = 280f, gap = 24f))
    }
}
