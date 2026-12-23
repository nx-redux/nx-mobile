package com.nxredux.mobile.ui.components

import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The size a full-screen background asks its picture at ([backgroundRequestSize]). */
class BackgroundRequestSizeTest {
    @Test fun aDimmedBackgroundAsksForItsShareOfTheArea() {
        assertEquals(IntSize(640, 480), backgroundRequestSize(1280, 960, 0.5f))
        assertEquals(IntSize(1200, 540), backgroundRequestSize(2400, 1080, 0.5f))
        assertEquals(IntSize(1080, 2400), backgroundRequestSize(1080, 2400, 1f))
    }

    // A share above the whole area would ask for more than is drawn.
    @Test fun neverMoreThanTheArea() {
        assertEquals(IntSize(1280, 960), backgroundRequestSize(1280, 960, 2f))
    }

    @Test fun atLeastOnePixel() {
        assertEquals(IntSize(1, 1), backgroundRequestSize(1, 1, 0.5f))
        assertEquals(IntSize(1, 1), backgroundRequestSize(3, 1, 0.1f))
    }

    @Test fun noRequestForAnEmptyOrUnboundedArea() {
        assertNull(backgroundRequestSize(0, 960, 0.5f))
        assertNull(backgroundRequestSize(1280, 0, 0.5f))
        assertNull(backgroundRequestSize(Constraints.Infinity, 960, 0.5f))
        assertNull(backgroundRequestSize(1280, Constraints.Infinity, 0.5f))
    }
}
