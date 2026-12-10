package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BackdropMaskTest {
    private val h = 1000f
    private val stops = { fadeTop: Boolean, fadeBottom: Boolean -> backdropMaskStops(h, 100f, 120f, 50f, fadeTop, fadeBottom, 0.9f, 0.15f) }

    // Full under the rows, the opacity between them; no fade, a plain step at each row.
    @Test fun the_rows_keep_the_picture_whole_the_page_dims_it() {
        val s = stops(false, false)
        assertEquals(1f, s.first().second); assertEquals(1f, s.last().second)
        assertTrue(s.any { it.first == 0.1f && it.second == 0.15f } && s.any { it.first == 0.88f && it.second == 0.15f })
    }

    // Under a fade the picture times the fade's black eases from the page's 15% to the row's 10%, so nothing jumps at the
    // row's edge.
    @Test fun under_a_fade_the_brightness_eases_into_the_rows() {
        val bottom = stops(false, true).filter { it.first in 0.83f..0.88f }
        val looks = bottom.map { (at, o) ->
            val t = (at * h - 830f) / 50f
            val s = t * t * (3f - 2f * t)
            o * (1f - 0.9f * s)
        }
        assertEquals(0.15f, looks.first(), 1e-3f); assertEquals(0.1f, looks.last(), 1e-3f)
        looks.zipWithNext().forEach { (a, b) -> assertTrue(b <= a + 1e-4f, "$a then $b") }
    }
}
