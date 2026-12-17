package com.nxredux.mobile.widgets

import kotlin.test.Test
import kotlin.test.assertEquals

class WidgetFlowTest {
    private fun w(id: Int, columns: Int, rows: Int = 1) = PlacedWidget(id, "p/$id", columns, rows)

    @Test fun columns_follow_the_page_width() {
        val widths = listOf(128f, 135f, 136f, 196f, 203f, 204f, 264f, 363f, 403f, 600f, 640f, 880f)
        assertEquals(listOf(2, 2, 2, 3, 3, 3, 4, 5, 6, 8, 9, 13), widths.map { widgetColumns(it) })
    }

    @Test fun the_grid_is_centred_in_the_page() {
        assertEquals(264f, widgetSpanDp(4)); assertEquals(60f, widgetSpanDp(1))
        assertEquals((403f - 264f) / 2, widgetGridLeft(403f, 4))
        assertEquals(0f, widgetGridLeft(264f, 4))
    }

    private fun at(cells: List<WidgetCell>) = cells.map { it.column to it.row }

    @Test fun widgets_tuck_in_beside_a_taller_one() {
        assertEquals(listOf(0 to 0, 1 to 0, 1 to 1), at(flowWidgets(listOf(w(1, 1, 2), w(2, 1), w(3, 1)), columns = 2)))
    }

    @Test fun each_widget_takes_the_highest_spot_leftmost_on_a_tie() {
        // Heights [1, 2] after two: the third goes up to column 0; then [2, 2] ties and the fourth takes column 0.
        assertEquals(listOf(0 to 0, 1 to 0, 0 to 1, 0 to 2), at(flowWidgets(listOf(w(1, 1), w(2, 1, 2), w(3, 1), w(4, 1)), columns = 2)))
    }

    @Test fun a_full_width_widget_starts_below_everything_above_it() {
        val cells = flowWidgets(listOf(w(1, 1, 2), w(2, 1), w(3, 2), w(4, 1)), columns = 2)
        assertEquals(listOf(WidgetCell(0, 0, 0, 1, 2), WidgetCell(1, 1, 0, 1, 1), WidgetCell(2, 0, 2, 2, 1), WidgetCell(3, 0, 3, 1, 1)), cells)
    }

    @Test fun four_columns_place_by_the_lowest_run_of_columns() {
        val cells = flowWidgets(listOf(w(1, 2, 2), w(2, 1), w(3, 1), w(4, 2), w(5, 1)), columns = 4)
        // The 2x1: starts 0, 1, 2 give tops 2, 2, 1, so columns 2-3 at row 1; then every column is 2 tall.
        assertEquals(listOf(0 to 0, 2 to 0, 3 to 0, 2 to 1, 0 to 2), at(cells))
        assertEquals(listOf(2, 1, 1, 2, 1), cells.map { it.span })
    }

    @Test fun a_widget_wider_than_the_grid_is_shown_at_the_grids_width() {
        val wide = w(1, 6, 2)
        assertEquals(4, wide.shownSpan(4)); assertEquals(6, wide.shownSpan(7))
        assertEquals(WidgetCell(0, 0, 0, 4, 2), flowWidgets(listOf(wide), 4).single())
        assertEquals(6, wide.columns)
    }

    @Test fun resize_steps_from_the_shown_span() {
        assertEquals(3, resized(w(1, 6), gridColumns = 4, columnStep = -1, rowStep = 0).columns)   // shown 4 -> 3
        assertEquals(6, resized(w(1, 6), gridColumns = 4, columnStep = 1, rowStep = 0).columns)    // already the grid's: stored kept
        assertEquals(6, resized(w(1, 6), gridColumns = 4, columnStep = 0, rowStep = 1).columns)    // rows only: columns untouched
        assertEquals(1, resized(w(1, 1), gridColumns = 4, columnStep = -1, rowStep = 0).columns)
        assertEquals(3, resized(w(1, 2), gridColumns = 4, columnStep = 1, rowStep = 0).columns)
    }

    @Test fun rows_clamp_to_one_and_ten() {
        assertEquals(1, resized(w(1, 2, 1), 4, 0, -1).rows); assertEquals(10, resized(w(1, 2, 10), 4, 0, 1).rows)
        assertEquals(5, resized(w(1, 2, 4), 4, 0, 1).rows)
    }

    @Test fun first_size_is_never_below_the_widgets_minimum() {
        fun p(minW: Float, minH: Float, wide: Int = 0, high: Int = 0) = WidgetProvider("a/.W", "a", "A", "W", minW, minH, wide, high)
        assertEquals(4 to 2, firstSize(p(250f, 110f, 4, 2), gridColumns = 8))   // ceil(258 / 68) = 4, ceil(118 / 68) = 2
        assertEquals(4 to 2, firstSize(p(250f, 110f, 2, 1), 8))   // the stated cells hold less than the minimum
        assertEquals(2 to 1, firstSize(p(110f, 40f), 8))   // ceil(118 / 68) = 2, ceil(48 / 68) = 1
        assertEquals(4 to 2, firstSize(p(40f, 40f, 4, 2), 8))
        assertEquals(3 to 2, firstSize(p(250f, 110f, 4, 2), 3))
        assertEquals(2 to 10, firstSize(p(40f, 40f, 2, 12), 8)); assertEquals(1 to 10, firstSize(p(40f, 2000f), 8))
        assertEquals(5 to 1, firstSize(p(300f, 40f, 5, 0), 8))   // one side stated alone: the minimum
        // The grid not laid out yet: no column clamp.
        assertEquals(6 to 2, firstSize(p(40f, 40f, 6, 2), 0)); assertEquals(7 to 1, firstSize(p(430f, 40f), 0))
    }

    @Test fun move_shifts_by_one_and_stops_at_the_ends() {
        val l = listOf(w(1, 1), w(2, 1), w(3, 1))
        assertEquals(listOf(2, 1, 3), moved(l, 0, 1).map { it.id }); assertEquals(l, moved(l, 0, -1)); assertEquals(l, moved(l, 2, 1))
    }

    @Test fun drag_snaps_to_whole_cells() {
        fun on8(width: Float) = columnsForDrag(width, 8)
        assertEquals(listOf(1, 1, 2, 2, 4), listOf(60f, 93f, 94f, 128f, 230f).map { on8(it) })   // 102 / 68 = 1.5 and 238 / 68 = 3.5 round up
        assertEquals(1, on8(0f)); assertEquals(1, on8(-50f))
        assertEquals(4, columnsForDrag(900f, 4))
        assertEquals(listOf(1, 1, 2, 2, 4), listOf(60f, 93f, 94f, 128f, 230f).map { rowsForDrag(it) })
        assertEquals(1, rowsForDrag(0f)); assertEquals(1, rowsForDrag(-50f)); assertEquals(10, rowsForDrag(2000f))
    }

    @Test fun a_side_handle_reaches_every_width_up_to_the_page_edge() {
        // Every page width: from each column, the handle pressed to the page's edge gives every column up to that edge.
        for (page in 168..1400) {
            val grid = widgetColumns(page.toFloat())
            val left = widgetGridLeft(page.toFloat(), grid)
            for (c in 0 until grid) {
                val rightRoom = page - (left + c * (WIDGET_CELL + WIDGET_GAP))   // the right handle, left edge fixed at column c
                assertEquals(grid - c, columnsForDrag(rightRoom, grid), "page $page, right handle from column $c")
                val leftRoom = left + c * (WIDGET_CELL + WIDGET_GAP) + WIDGET_CELL   // the left handle, right edge fixed at column c's
                assertEquals(c + 1, columnsForDrag(leftRoom, grid), "page $page, left handle to column $c")
            }
            for (k in 1..grid) assertEquals(k, columnsForDrag(widgetSpanDp(k), grid))
        }
    }

    @Test fun cell_at_finds_the_cell_under_a_point() {
        val cells = flowWidgets(listOf(w(1, 1), w(2, 1), w(3, 2, 2)), 2)
        assertEquals(0, cellAt(cells, 10f, 10f)); assertEquals(1, cellAt(cells, 100f, 50f)); assertEquals(2, cellAt(cells, 100f, 150f))
        assertEquals(null, cellAt(cells, 64f, 50f))   // the gap between the columns
        assertEquals(null, cellAt(cells, 100f, 260f))   // below the last row
    }

    @Test fun list_round_trips() {
        val l = listOf(PlacedWidget(7, "com.a/com.a.Clock", 4, 2), PlacedWidget(9, "com.b/.W", 1, 10), PlacedWidget(11, "c/.Wide", 12, 1))
        assertEquals(l, WidgetList.decode(WidgetList.encode(l)))
    }

    @Test fun decode_skips_bad_lines() {
        assertEquals(
            listOf(PlacedWidget(7, "a/b", 2, 1)),
            WidgetList.decode("junk\n7|a/b|2|1\n8|c/d|2|x\nx|e/f|2|1\n9|g/h|two|1\n13|m/n|2\n7|dup/dup|4|1\n12||2|1"),
        )
        assertEquals(emptyList(), WidgetList.decode(""))
    }

    @Test fun decode_keeps_a_line_with_extra_fields_and_clamps_its_size() {
        assertEquals(
            listOf(
                PlacedWidget(7, "a/b", 2, 1),
                PlacedWidget(8, "c/d", 2, WIDGET_MAX_ROWS),
                PlacedWidget(9, "e/f", 2, 1),
                PlacedWidget(10, "g/h", 1, 1),
            ),
            WidgetList.decode("7|a/b|2|1|extra|more\n8|c/d|2|11\n9|e/f|2|0\n10|g/h|-3|-2"),
        )
    }
}
