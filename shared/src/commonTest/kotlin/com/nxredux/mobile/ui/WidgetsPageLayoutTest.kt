package com.nxredux.mobile.ui

import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.nxredux.mobile.widgets.WIDGET_CELL
import com.nxredux.mobile.widgets.WIDGET_GAP
import com.nxredux.mobile.widgets.WidgetCell
import kotlin.test.Test
import kotlin.test.assertEquals

/** Where the Widgets page draws each flow cell in the grid's own space: fixed cells, a box counting its spanned gaps. */
class WidgetsPageLayoutTest {
    @Test fun a_spanning_cell_takes_the_gaps_it_covers() {
        val r = widgetBounds(WidgetCell(0, column = 0, row = 0, span = 2, rows = 2))
        assertEquals(0f, r.left.value)
        assertEquals(0f, r.top.value)
        assertEquals(2f * WIDGET_CELL + WIDGET_GAP, r.width.value)
        assertEquals(2f * WIDGET_CELL + WIDGET_GAP, r.height.value)
    }

    @Test fun a_cell_sits_after_the_columns_and_rows_before_it() {
        val r = widgetBounds(WidgetCell(4, column = 1, row = 3, span = 1, rows = 1))
        assertEquals(88f, r.left.value)
        assertEquals(3f * 88, r.top.value)
        assertEquals(80f, r.width.value)
        assertEquals(80f, r.height.value)
    }
}
