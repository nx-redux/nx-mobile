package com.nxredux.mobile.ui.games

import kotlin.test.Test
import kotlin.test.assertEquals

class SwitcherStateRowTest {
    @Test fun theStateHasWhatTheHintsAndTheGapLeave() {
        assertEquals(500, switcherStateRoom(hintsWidth = 200, rowWidth = 724, gap = 24))
    }

    @Test fun withNoHintsTheWholeRowIsTheStatesAndNoGapIsKept() {
        assertEquals(724, switcherStateRoom(hintsWidth = 0, rowWidth = 724, gap = 24))
    }

    @Test fun aRowNarrowerThanTheHintsLeavesNoRoom() {
        assertEquals(0, switcherStateRoom(hintsWidth = 300, rowWidth = 280, gap = 24))
    }
}
