package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals

class HomeListScrollTest {
    private val all = { _: Int -> true }

    private fun assertSameAsPerRow(count: Int, pitch: Int, selected: Int, viewport: Int, current: Int, margin: Int, clear: Int) {
        val heights = List(count) { pitch }
        val expected = homeListScroll(heights, all, selected, viewport, current, margin, clear)
        val actual = homeListScrollUniform(count, pitch, selected, viewport, current, margin, clear)
        assertEquals(expected, actual, "count=$count pitch=$pitch selected=$selected viewport=$viewport current=$current margin=$margin clear=$clear")
        if (count > 0) assertEquals(homeListAnchor(heights, expected), homeListAnchorUniform(count, pitch, expected))
    }

    // A main menu List's rows share one pitch: the scroll follows from the selection's index alone, as the per-row walk gives.
    @Test fun the_first_row_scrolls_to_the_top() {
        assertSameAsPerRow(count = 50, pitch = 36, selected = 0, viewport = 360, current = 0, margin = 1, clear = 20)
        assertSameAsPerRow(count = 50, pitch = 36, selected = 0, viewport = 360, current = 900, margin = 1, clear = 20)
        assertEquals(0, homeListScrollUniform(50, 36, selected = 0, viewport = 360, current = 900, margin = 1, clear = 20))
    }

    @Test fun the_last_row_scrolls_to_the_end_and_no_further() {
        assertSameAsPerRow(count = 50, pitch = 36, selected = 49, viewport = 360, current = 0, margin = 1, clear = 20)
        assertEquals(50 * 36 - 360, homeListScrollUniform(50, 36, selected = 49, viewport = 360, current = 0, margin = 1, clear = 20))
    }

    @Test fun a_middle_row_moves_freely_until_the_second_row_from_an_edge() {
        assertSameAsPerRow(count = 50, pitch = 36, selected = 20, viewport = 360, current = 36 * 15, margin = 1, clear = 20)   // free
        assertSameAsPerRow(count = 50, pitch = 36, selected = 20, viewport = 360, current = 0, margin = 1, clear = 20)        // below: scrolls down
        assertSameAsPerRow(count = 50, pitch = 36, selected = 20, viewport = 360, current = 36 * 30, margin = 1, clear = 20)  // above: scrolls up
        assertSameAsPerRow(count = 50, pitch = 36, selected = 20, viewport = 360, current = 17, margin = 1, clear = 20)       // mid-row
    }

    @Test fun a_list_shorter_than_the_viewport_never_scrolls() {
        for (s in 0 until 4) assertSameAsPerRow(count = 4, pitch = 36, selected = s, viewport = 400, current = 0, margin = 1, clear = 20)
        assertEquals(0, homeListScrollUniform(4, 36, selected = 3, viewport = 400, current = 0, margin = 1, clear = 20))
    }

    @Test fun one_row_and_no_rows() {
        assertSameAsPerRow(count = 1, pitch = 36, selected = 0, viewport = 36, current = 0, margin = 1, clear = 20)
        assertEquals(0, homeListScrollUniform(1, 36, selected = 0, viewport = 36, current = 0, margin = 1, clear = 20))
        assertEquals(0, homeListScrollUniform(0, 36, selected = 0, viewport = 360, current = 0, margin = 1, clear = 20))
    }

    // Small lists, viewports too short for the selection and the fade (it centres), margins and fades: all as the per-row walk.
    @Test fun every_selection_and_scroll_matches_the_per_row_walk() {
        for (count in listOf(1, 2, 3, 7, 12)) for (viewport in listOf(30, 60, 90, 120, 400)) for (margin in 1..2) for (clear in listOf(0, 20, 45))
            for (selected in 0 until count) for (current in 0..(count * 30) step 7)
                assertSameAsPerRow(count, pitch = 30, selected, viewport, current, margin, clear)
    }
}
