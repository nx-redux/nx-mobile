package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals

class HomeListScrollTest {
    // The rule walked row by row over each row's top, the model the arithmetic must match.
    private fun perRowScroll(heights: List<Int>, selected: Int, viewport: Int, current: Int, margin: Int, clear: Int): Int {
        if (heights.isEmpty()) return 0
        val tops = heights.runningFold(0) { a, h -> a + h }
        val max = (tops.last() - viewport).coerceAtLeast(0)
        fun reach(step: Int): Int {
            var i = selected
            var left = margin
            while (left > 0 && i + step in heights.indices) { i += step; left-- }
            return i
        }
        val last = reach(1)
        val first = reach(-1)
        val lo = maxOf(tops[last + 1], tops[selected + 1] + clear) - viewport
        val hi = minOf(tops[first], tops[selected] - clear)
        val s = if (lo <= hi) current.coerceIn(lo, hi) else tops[selected] - (viewport - heights[selected]) / 2
        return s.coerceIn(0, max)
    }

    private fun perRowAnchor(heights: List<Int>, s: Int): Pair<Int, Int> {
        var top = 0
        heights.forEachIndexed { i, h ->
            if (s < top + h || i == heights.lastIndex) return i to (s - top)
            top += h
        }
        return 0 to 0
    }

    private fun assertSameAsPerRow(count: Int, pitch: Int, selected: Int, viewport: Int, current: Int, margin: Int, clear: Int) {
        val heights = List(count) { pitch }
        val expected = perRowScroll(heights, selected, viewport, current, margin, clear)
        val actual = homeListScrollUniform(count, pitch, selected, viewport, current, margin, clear)
        assertEquals(expected, actual, "count=$count pitch=$pitch selected=$selected viewport=$viewport current=$current margin=$margin clear=$clear")
        if (count > 0) assertEquals(perRowAnchor(heights, expected), homeListAnchorUniform(count, pitch, expected))
    }

    private fun assertScroll(expected: Int, anchor: Pair<Int, Int>, count: Int, selected: Int, viewport: Int, current: Int) {
        assertEquals(expected, homeListScrollUniform(count, 36, selected, viewport, current, margin = 1, clear = 20), "selected=$selected current=$current")
        assertEquals(anchor, homeListAnchorUniform(count, 36, expected))
    }

    // A main menu List's rows share one pitch: the scroll follows from the selection's index alone.
    @Test fun the_first_row_scrolls_to_the_top() {
        assertScroll(0, 0 to 0, count = 50, selected = 0, viewport = 360, current = 0)
        assertScroll(0, 0 to 0, count = 50, selected = 0, viewport = 360, current = 900)
    }

    @Test fun the_last_row_scrolls_to_the_end_and_no_further() {
        assertScroll(50 * 36 - 360, 40 to 0, count = 50, selected = 49, viewport = 360, current = 0)
    }

    @Test fun a_middle_row_moves_freely_until_the_second_row_from_an_edge() {
        assertScroll(540, 15 to 0, count = 50, selected = 20, viewport = 360, current = 36 * 15)   // free
        assertScroll(432, 12 to 0, count = 50, selected = 20, viewport = 360, current = 0)         // below: row 21 and the fade under it
        assertScroll(684, 19 to 0, count = 50, selected = 20, viewport = 360, current = 36 * 30)   // above: row 19 over it
        assertScroll(432, 12 to 0, count = 50, selected = 20, viewport = 360, current = 17)        // mid-row
    }

    @Test fun a_list_shorter_than_the_viewport_never_scrolls() {
        for (s in 0 until 4) assertScroll(0, 0 to 0, count = 4, selected = s, viewport = 400, current = 0)
    }

    @Test fun one_row_and_no_rows() {
        assertScroll(0, 0 to 0, count = 1, selected = 0, viewport = 36, current = 0)
        assertEquals(0, homeListScrollUniform(0, 36, selected = 0, viewport = 360, current = 0, margin = 1, clear = 20))
    }

    // Small lists, viewports too short for the selection and the fade (it centres), margins and fades: all as the per-row walk.
    @Test fun every_selection_and_scroll_matches_the_per_row_walk() {
        for (count in listOf(1, 2, 3, 7, 12)) for (viewport in listOf(30, 60, 90, 120, 400)) for (margin in 1..2) for (clear in listOf(0, 20, 45))
            for (selected in 0 until count) for (current in 0..(count * 30) step 7)
                assertSameAsPerRow(count, pitch = 30, selected, viewport, current, margin, clear)
    }

    // A Grid's centred scroll (fewer than three rows in view) lands where the per-row walk anchors it.
    @Test fun every_centred_grid_scroll_anchors_as_the_per_row_walk() {
        for (rows in 1..9) for (viewport in listOf(50, 100, 150, 250, 1000)) for (row in 0 until rows) {
            val s = gridCentredScroll(row, rows, 100, viewport)
            assertEquals(perRowAnchor(List(rows) { 100 }, s), homeListAnchorUniform(rows, 100, s))
        }
    }

    // An untitled list reaches up by whole rows only: its top on a row line, so the scroll fade lies over a row there.
    @Test fun an_untitled_list_reaches_up_by_whole_rows() {
        assertEquals(135, homeListRise(want = 170, top = 172, pitch = 45))
        assertEquals(0, homeListRise(want = 40, top = 172, pitch = 45))
        assertEquals(45, homeListRise(want = 170, top = 60, pitch = 45))
    }
}
