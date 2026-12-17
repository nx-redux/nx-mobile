package com.nxredux.mobile.widgets

import android.appwidget.AppWidgetManager
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetSizesTest {
    @Test
    fun the_given_size_in_all_four_keys() {
        assertEquals(
            mapOf(
                AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH to 168,
                AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH to 168,
                AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT to 80,
                AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT to 80,
            ),
            widgetSizeOptions(168f, 80f),
        )
    }

    @Test
    fun fractional_dp_round_to_the_nearest() {
        val o = widgetSizeOptions(168.6f, 80.4f)
        assertEquals(169, o[AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH])
        assertEquals(80, o[AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT])
    }
}
