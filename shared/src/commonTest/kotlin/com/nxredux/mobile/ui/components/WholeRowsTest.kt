package com.nxredux.mobile.ui.components

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class WholeRowsTest {
    @Test fun gutterPixelRoundingDoesNotLoseARow() {
        // Samsung cover display, 5.8 cm pad: 11 rows of 27.879 dp; the two 13.939 dp gutters lay out as 37 px each at
        // 2.625x, leaving a 731 px (278.476 dp) slot for 10 rows of 73.18 px. It must still hold 10 rows.
        assertEquals(10, nxWholeRows(slot = 278.4762.dp, row = 27.878786.dp, pxSlack = 2f / 2.625f))
    }

    @Test fun exactFitKeepsItsRows() {
        assertEquals(10, nxWholeRows(slot = 260.dp, row = 26.dp, pxSlack = 2f / 2.625f))
    }

    @Test fun aPartialRowIsDropped() {
        assertEquals(9, nxWholeRows(slot = 250.dp, row = 26.dp, pxSlack = 2f / 2.625f))
    }

    @Test fun neverLessThanOne() {
        assertEquals(1, nxWholeRows(slot = 5.dp, row = 26.dp, pxSlack = 2f))
    }
}
