package com.nxredux.mobile.widgets

import android.appwidget.AppWidgetManager
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSizesTest {
    @Test
    fun the_given_size_in_all_four_keys() {
        assertEquals(
            mapOf(
                AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH to 180,
                AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH to 180,
                AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT to 110,
                AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT to 110,
            ),
            widgetSizeOptions(180f, 110f),
        )
    }

    @Test
    fun fractional_dp_round_to_the_nearest() {
        val o = widgetSizeOptions(180.6f, 110.4f)
        assertEquals(181, o[AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH])
        assertEquals(110, o[AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT])
    }
}
