package com.nxredux.mobile.ui

import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.nxredux.mobile.widgets.WidgetCell
import kotlin.test.Test
import kotlin.test.assertEquals

/** Where the Widgets page draws each flow cell: a column's width from the page's, and a cell's box with its spanned gaps. */
class WidgetsPageLayoutTest {
    private val page = 403f - 2 * 16f   // the small handheld's width inside a 16 dp page inset each side

    @Test fun a_column_is_the_page_less_its_gaps_shared() {
        assertEquals((page - WIDGET_GAP) / 2, widgetCellWidth(page, 2))
        assertEquals((800f - 3 * WIDGET_GAP) / 4, widgetCellWidth(800f, 4))
    }

    @Test fun a_spanning_cell_takes_the_gaps_it_covers() {
        val cell = widgetCellWidth(page, 2)
        val r = widgetBounds(WidgetCell(0, column = 0, row = 0, span = 2, rows = 2), cell)
        assertEquals(0f, r.left.value)
        assertEquals(0f, r.top.value)
        assertEquals(2 * cell + WIDGET_GAP, r.width.value)
        assertEquals(2f * WIDGET_ROW_HEIGHT + WIDGET_GAP, r.height.value)
    }

    @Test fun a_cell_sits_after_the_columns_and_rows_before_it() {
        val cell = widgetCellWidth(page, 2)
        val r = widgetBounds(WidgetCell(4, column = 1, row = 3, span = 1, rows = 1), cell)
        assertEquals(cell + WIDGET_GAP, r.left.value)
        assertEquals(3f * (WIDGET_ROW_HEIGHT + WIDGET_GAP), r.top.value)
        assertEquals(cell, r.width.value)
        assertEquals(WIDGET_ROW_HEIGHT.toFloat(), r.height.value)
    }
}
