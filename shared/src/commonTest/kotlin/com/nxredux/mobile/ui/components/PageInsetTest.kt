package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

/** Every screen's side inset ([nxPageInset]): Home List's, with the camera cutout counted inside it. */
class PageInsetTest {
    @Test fun a_touch_only_device_keeps_the_screen_edge_beyond_the_framed_inset() {
        assertEquals(20f, PAGE_INSET_FRAMED)
        assertEquals(27f, PAGE_INSET_TOUCH)
    }

    @Test fun a_highlight_clears_the_screen_frame_with_or_without_a_controller() {
        // The pill reaches nxListInset outside the text; the frame (ScreenEdges) would cover what sits under it.
        assertEquals(1f, PAGE_INSET_FRAMED - nxListInset().value - FRAMED_SCREEN_EDGE)
        assertEquals(1f, PAGE_INSET_TOUCH - nxListInset().value - SCREEN_EDGE)
    }

    @Test fun sideways_the_camera_side_takes_the_cutout_when_deeper() {
        // The Fold cover held sideways: a 40 dp cutout on one side, none on the other.
        assertEquals(40f, pageInsetSide(PAGE_INSET_TOUCH, cutout = 40f))
        assertEquals(27f, pageInsetSide(PAGE_INSET_TOUCH, cutout = 0f))
    }

    @Test fun a_shallow_cutout_sits_inside_the_inset() {
        assertEquals(27f, pageInsetSide(PAGE_INSET_TOUCH, cutout = 20f))
    }

    @Test fun a_highlight_reaches_the_row_inset_outside() {
        val inset = PageInset(start = androidx.compose.ui.unit.Dp(40f), end = androidx.compose.ui.unit.Dp(38f))
        assertEquals(26f, inset.pillStart.value)
        assertEquals(24f, inset.pillEnd.value)
    }
}
