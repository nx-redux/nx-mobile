package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MinimalListTest {
    @Test fun the_window_is_a_screen_around_the_position_whatever_the_list() {
        assertEquals(4990..5011, minimalWindow(5000f, 10_000, above = 10, below = 10))
        assertEquals(4990..5011, minimalWindow(5000.6f, 10_000, above = 10, below = 10))
        assertEquals(0..11, minimalWindow(0f, 10_000, above = 10, below = 10))
        assertEquals(9989..9999, minimalWindow(9999f, 10_000, above = 10, below = 10))
        assertEquals(0..0, minimalWindow(-0.4f, 1, above = 10, below = 10))
        assertTrue(minimalWindow(0f, 0, above = 10, below = 10).isEmpty())
    }
}
