package com.nxredux.mobile.widgets

import com.nxredux.mobile.widgets.WidgetWidth.FULL
import com.nxredux.mobile.widgets.WidgetWidth.HALF
import com.nxredux.mobile.widgets.WidgetWidth.QUARTER
import kotlin.test.Test
import kotlin.test.assertEquals

class WidgetFlowTest {
    private fun w(id: Int, width: WidgetWidth, rows: Int = 1) = PlacedWidget(id, "p/$id", width, rows)

    @Test fun columns_follow_the_page_width() {
        assertEquals(2, widgetColumns(403f)); assertEquals(2, widgetColumns(599f)); assertEquals(4, widgetColumns(600f)); assertEquals(4, widgetColumns(848f))
    }

    private fun at(cells: List<WidgetCell>) = cells.map { it.column to it.row }

    @Test fun widgets_tuck_in_beside_a_taller_one() {
        assertEquals(listOf(0 to 0, 1 to 0, 1 to 1), at(flowWidgets(listOf(w(1, HALF, 2), w(2, HALF), w(3, HALF)), columns = 2)))
    }

    @Test fun each_widget_takes_the_highest_spot_leftmost_on_a_tie() {
        // Heights [1, 2] after two: the third goes up to column 0; then [2, 2] ties and the fourth takes column 0.
        assertEquals(listOf(0 to 0, 1 to 0, 0 to 1, 0 to 2), at(flowWidgets(listOf(w(1, HALF), w(2, HALF, 2), w(3, HALF), w(4, HALF)), columns = 2)))
    }

    @Test fun a_full_widget_starts_below_everything_above_it() {
        val cells = flowWidgets(listOf(w(1, HALF, 2), w(2, HALF), w(3, FULL), w(4, HALF)), columns = 2)
        assertEquals(listOf(WidgetCell(0, 0, 0, 1, 2), WidgetCell(1, 1, 0, 1, 1), WidgetCell(2, 0, 2, 2, 1), WidgetCell(3, 0, 3, 1, 1)), cells)
    }

    @Test fun four_columns_place_by_the_lowest_run_of_columns() {
        val cells = flowWidgets(listOf(w(1, HALF, 2), w(2, QUARTER), w(3, QUARTER), w(4, HALF), w(5, QUARTER)), columns = 4)
        // The Half x1: starts 0, 1, 2 give tops 2, 2, 1, so columns 2-3 at row 1; then every column is 2 tall.
        assertEquals(listOf(0 to 0, 2 to 0, 3 to 0, 2 to 1, 0 to 2), at(cells))
        assertEquals(listOf(2, 1, 1, 2, 1), cells.map { it.span })
    }

    @Test fun quarter_shows_as_half_on_two_columns() {
        assertEquals(HALF, shownWidth(QUARTER, 2)); assertEquals(QUARTER, shownWidth(QUARTER, 4))
        assertEquals(1, flowWidgets(listOf(w(1, QUARTER)), 2).single().span)
    }

    @Test fun resize_starts_from_the_shown_width() {
        assertEquals(FULL, resized(w(1, QUARTER), columns = 2, widthStep = 1, rowStep = 0).width)   // shown Half -> Full
        assertEquals(QUARTER, resized(w(1, QUARTER), columns = 2, widthStep = 0, rowStep = 1).width) // rows only: share untouched
        assertEquals(HALF, resized(w(1, HALF), columns = 2, widthStep = -1, rowStep = 0).width)      // clamps at the narrowest offered
    }

    @Test fun rows_clamp_to_one_and_four() {
        assertEquals(1, resized(w(1, FULL, 1), 2, 0, -1).rows); assertEquals(4, resized(w(1, FULL, 4), 2, 0, 1).rows)
    }

    @Test fun first_size_rounds_the_minimum_up() {
        assertEquals(HALF to 1, firstSize(110f, 40f, cellWidthDp = 180f, rowHeightDp = 110f, columns = 2))
        assertEquals(FULL to 2, firstSize(250f, 120f, 180f, 110f, 2))
        assertEquals(QUARTER to 1, firstSize(110f, 40f, 180f, 110f, 4))
    }

    @Test fun move_shifts_by_one_and_stops_at_the_ends() {
        val l = listOf(w(1, HALF), w(2, HALF), w(3, HALF))
        assertEquals(listOf(2, 1, 3), moved(l, 0, 1).map { it.id }); assertEquals(l, moved(l, 0, -1)); assertEquals(l, moved(l, 2, 1))
    }

    @Test fun drag_width_snaps_to_the_nearest_offered_share() {
        fun on(columns: Int, width: Float) = widthForDrag(width, columns, cellWidthDp = 180f, gapDp = 8f)
        assertEquals(HALF, on(2, 100f)); assertEquals(HALF, on(2, 180f)); assertEquals(FULL, on(2, 280f))   // midpoint 274
        assertEquals(HALF, on(2, 270f)); assertEquals(FULL, on(2, 400f))
        assertEquals(QUARTER, on(4, 100f)); assertEquals(HALF, on(4, 300f)); assertEquals(HALF, on(4, 500f))
        assertEquals(FULL, on(4, 600f))   // Full 744, Half 368: midpoint 556
        assertEquals(HALF, on(2, 0f)); assertEquals(HALF, on(2, -50f)); assertEquals(QUARTER, on(4, -50f))
        assertEquals(FULL, on(2, 274f)); assertEquals(FULL, on(4, 556f))   // ties go to the wider
    }

    @Test fun a_side_drag_reaches_every_width_from_any_column() {
        // 4 columns of 180 with 8 between: a column starts every 188, the page is 744 wide.
        fun side(dragged: Float, room: Float, start: Float, columns: Int = 4) = widthForSideDrag(dragged, room, start, columns, cellWidthDp = 180f, gapDp = 8f)
        // A Half at columns 1-2 (188..556): either handle to its page edge.
        assertEquals(FULL, side(dragged = 744f - 188f, room = 744f - 188f, start = 368f))   // right handle
        assertEquals(FULL, side(dragged = 556f, room = 556f, start = 368f))   // left handle
        assertEquals(HALF, side(dragged = 368f + 90f, room = 556f, start = 368f))   // half a cell out: still nearest
        // A Quarter at column 1 (188..368) and at column 2 (376..556).
        assertEquals(FULL, side(dragged = 556f, room = 556f, start = 180f)); assertEquals(FULL, side(dragged = 368f, room = 368f, start = 180f))
        assertEquals(FULL, side(dragged = 368f, room = 368f, start = 180f)); assertEquals(FULL, side(dragged = 556f, room = 556f, start = 180f))
        assertEquals(HALF, side(dragged = 300f, room = 368f, start = 180f)); assertEquals(QUARTER, side(dragged = 200f, room = 556f, start = 180f))
        // A Half at columns 0-1, right handle to the page edge.
        assertEquals(FULL, side(dragged = 744f, room = 744f, start = 368f))
        // 2 columns: a Half in the right column (188..368), left handle to the page's left edge; its right handle has no room.
        assertEquals(FULL, side(dragged = 368f, room = 368f, start = 180f, columns = 2))
        assertEquals(HALF, side(dragged = 180f, room = 180f, start = 180f, columns = 2))
        // Pushed past the room (the frame held at the edge) and pulled in.
        assertEquals(FULL, side(dragged = 900f, room = 556f, start = 368f)); assertEquals(QUARTER, side(dragged = 50f, room = 556f, start = 368f))
    }

    @Test fun drag_height_snaps_to_rows() {
        fun rows(height: Float) = rowsForDrag(height, rowHeightDp = 110f, gapDp = 8f)
        assertEquals(1, rows(60f)); assertEquals(1, rows(110f)); assertEquals(2, rows(170f)); assertEquals(1, rows(160f))   // midpoint 169
        assertEquals(3, rows(400f))   // 3 rows 346, 4 rows 464
        assertEquals(4, rows(1000f)); assertEquals(1, rows(0f))
    }

    @Test fun cell_at_finds_the_cell_under_a_point() {
        val cells = flowWidgets(listOf(w(1, HALF), w(2, HALF), w(3, FULL, 2)), 2)
        fun at(x: Float, y: Float) = cellAt(cells, x, y, cellWidthDp = 180f, rowHeightDp = 110f, gapDp = 8f)
        assertEquals(0, at(10f, 10f)); assertEquals(1, at(200f, 50f)); assertEquals(2, at(100f, 200f))
        assertEquals(null, at(184f, 50f))   // the gap between the columns
        assertEquals(null, at(100f, 400f))   // below the last row
    }

    @Test fun list_round_trips() {
        val l = listOf(PlacedWidget(7, "com.a/com.a.Clock", FULL, 2), PlacedWidget(9, "com.b/.W", QUARTER, 1))
        assertEquals(l, WidgetList.decode(WidgetList.encode(l)))
    }

    @Test fun decode_skips_bad_lines() {
        assertEquals(listOf(PlacedWidget(7, "a/b", HALF, 1)), WidgetList.decode("junk\n7|a/b|HALF|1\n8|c/d|WIDE|1\nx|e/f|HALF|1\n9|g/h|HALF|9\n7|dup/dup|FULL|1"))
        assertEquals(emptyList(), WidgetList.decode(""))
    }
}
