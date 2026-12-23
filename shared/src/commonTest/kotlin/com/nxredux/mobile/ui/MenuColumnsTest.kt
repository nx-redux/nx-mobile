package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals

class MenuColumnsTest {
    @Test fun oneColumnLoops() {
        assertEquals(4, menuStep(0, 5, NxButton.UP))     // the top: round to the bottom
        assertEquals(3, menuStep(2, 5, NxButton.DOWN))
        assertEquals(0, menuStep(4, 5, NxButton.DOWN))   // the bottom: round to the top
        assertEquals(2, menuStep(2, 5, NxButton.LEFT))
        assertEquals(2, menuStep(2, 5, NxButton.RIGHT))
        assertEquals(0, menuStep(0, 0, NxButton.DOWN))   // an empty menu: nowhere to go
    }
}
