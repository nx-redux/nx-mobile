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

    @Test fun widgets_fill_in_order_and_wrap() {
        val cells = flowWidgets(listOf(w(1, HALF), w(2, HALF), w(3, FULL, 2), w(4, HALF)), columns = 2)
        assertEquals(listOf(WidgetCell(0, 0, 0, 1, 1), WidgetCell(1, 1, 0, 1, 1), WidgetCell(2, 0, 1, 2, 2), WidgetCell(3, 0, 3, 1, 1)), cells)
    }

    @Test fun a_line_is_as_tall_as_its_tallest_widget_and_gaps_are_not_back_filled() {
        val cells = flowWidgets(listOf(w(1, HALF, 2), w(2, QUARTER), w(3, HALF), w(4, QUARTER)), columns = 4)
        // 1 at col 0 (span 2), 2 at col 2, 3 doesn't fit the last column: next line, below the 2-row widget
        assertEquals(listOf(0 to 0, 2 to 0, 0 to 2, 2 to 2), cells.map { it.column to it.row })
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

    @Test fun list_round_trips() {
        val l = listOf(PlacedWidget(7, "com.a/com.a.Clock", FULL, 2), PlacedWidget(9, "com.b/.W", QUARTER, 1))
        assertEquals(l, WidgetList.decode(WidgetList.encode(l)))
    }

    @Test fun decode_skips_bad_lines() {
        assertEquals(listOf(PlacedWidget(7, "a/b", HALF, 1)), WidgetList.decode("junk\n7|a/b|HALF|1\n8|c/d|WIDE|1\nx|e/f|HALF|1\n9|g/h|HALF|9\n7|dup/dup|FULL|1"))
        assertEquals(emptyList(), WidgetList.decode(""))
    }
}
