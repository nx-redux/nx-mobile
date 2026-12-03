package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals

class MinimalAnchorTest {
    // The selected name's centre line: a third (0.33) of the way down the band from its top edge.
    @Test fun the_line_sits_a_third_down_the_band() {
        assertEquals(397f, minimalAnchor(bandTop = 100f, bandBottom = 1000f), 1e-3f)
    }

    // On a very short band, the line never moves above bandTop + halfPitch.
    @Test fun a_short_band_keeps_the_line_clear_of_its_top() {
        assertEquals(20f, minimalAnchor(bandTop = 0f, bandBottom = 30f, halfPitch = 20f), 1e-3f)
    }

    // Room under the band counted as the band's (Home's tools strip) puts the line where a band reaching over it would.
    @Test fun room_below_counts_as_the_bands() {
        assertEquals(minimalAnchor(bandTop = 100f, bandBottom = 1000f), minimalAnchor(bandTop = 100f, bandBottom = 900f, roomBelow = 100f), 1e-3f)
    }
}
