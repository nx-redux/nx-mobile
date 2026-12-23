package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

/** How wide a bar's fill is ([nxBarFill]). */
class NxBarTest {
    @Test fun the_fill_is_the_share_of_the_width() {
        assertEquals(50f, nxBarFill(0.5f, 100f, 4f))
        assertEquals(100f, nxBarFill(1f, 100f, 4f))
    }

    @Test fun nothing_done_draws_no_fill() {
        assertEquals(0f, nxBarFill(0f, 100f, 4f))
    }

    // Round at both ends, a fill narrower than the bar is tall would be squeezed: it is a dot instead.
    @Test fun a_little_shows_as_a_dot() {
        assertEquals(4f, nxBarFill(0.001f, 100f, 4f))
        assertEquals(14f, nxBarFill(0.02f, 100f, 14f))
    }

    @Test fun a_share_out_of_range_stays_in_the_track() {
        assertEquals(100f, nxBarFill(1.4f, 100f, 4f))
        assertEquals(0f, nxBarFill(-0.2f, 100f, 4f))
    }

    // An empty set's share is 0 / 0.
    @Test fun no_total_draws_no_fill() {
        assertEquals(0f, nxBarFill(Float.NaN, 100f, 4f))
    }
}
