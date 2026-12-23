package com.nxredux.mobile.ui.layouts

import kotlin.test.Test
import kotlin.test.assertEquals

class HomeMinimalTest {
    @Test fun outline_alpha_is_half_next_to_the_line_and_the_floor_at_the_edge() {
        assertEquals(.5f, minimalOutlineAlpha(0f, 300f, 2.2f), 1e-6f)
        assertEquals(.14f, minimalOutlineAlpha(300f, 300f, 2.2f), 1e-6f)
        assertEquals(.14f, minimalOutlineAlpha(400f, 300f, 2.2f), 1e-6f)
        assertEquals(.14f + .36f * kotlin.math.exp(2.2f * kotlin.math.ln(.5f)), minimalOutlineAlpha(150f, 300f, 2.2f), 1e-4f)
        assertEquals(.32f, minimalOutlineAlpha(150f, 300f, 1f), 1e-5f)
        assertEquals(0f, minimalOutlineAlpha(10f, 0f, 2.2f))
    }

    @Test fun short_bands_use_the_30_size() {
        assertEquals(38f, minimalNameSize(bandHeightDp = 320f))
        assertEquals(38f, minimalNameSize(bandHeightDp = 600f))
        assertEquals(30f, minimalNameSize(bandHeightDp = 319f))
        assertEquals(30f, minimalNameSize(bandHeightDp = 200f))
    }

    @Test fun the_ladder_exponent_clamps() {
        assertEquals(1f, minimalLadderExponent(2f), 1e-6f)
        assertEquals(1.5f, minimalLadderExponent(6f), 1e-6f)
        assertEquals(2.2f, minimalLadderExponent(12f), 1e-6f)
        assertEquals(1f, minimalLadderExponent(0f), 1e-6f)
    }

    @Test fun a_name_on_the_edge_stays_above_the_floor() {
        val d = minimalLadderReach(200f, 40f)
        assertEquals(.14f, minimalOutlineAlpha(d, d, 1.5f), 1e-6f)
        assertEquals(true, minimalOutlineAlpha(200f, d, 1.5f) > .14f)
    }
}
