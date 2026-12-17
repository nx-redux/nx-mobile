package com.nxredux.mobile.widgets

import android.appwidget.AppWidgetManager
import kotlin.math.roundToInt

/**
 * A widget's size options, in whole dp: one size the page gives it, so its smallest and largest are the same. Built
 * into a Bundle where it is sent.
 */
internal fun widgetSizeOptions(widthDp: Float, heightDp: Float): Map<String, Int> {
    val w = widthDp.roundToInt()
    val h = heightDp.roundToInt()
    return mapOf(
        AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH to w,
        AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH to w,
        AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT to h,
        AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT to h,
    )
}
