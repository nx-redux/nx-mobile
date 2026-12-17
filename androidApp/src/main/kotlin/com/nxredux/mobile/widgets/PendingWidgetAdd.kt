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

/**
 * The one widget add under way: its allocated [id] and who waits for it. It ends once: [kept] answers the id, [failed]
 * frees it through [free] then answers null, [abandon] (no one left to answer) only frees it. An end for another id
 * (a late answer to an add already over) does nothing.
 */
internal class PendingWidgetAdd(private val free: (Int) -> Unit) {
    var id: Int? = null
        private set
    private var onDone: ((Int?) -> Unit)? = null
    val busy: Boolean get() = id != null

    fun begin(id: Int, onDone: (Int?) -> Unit) {
        check(!busy) { "a widget add is already under way" }
        this.id = id
        this.onDone = onDone
    }

    fun kept(id: Int) { take(id)?.invoke(id) }

    fun failed(id: Int) { take(id)?.let { done -> free(id); done(null) } }

    fun abandon() { id?.let { take(it); free(it) } }

    /** Ends the add for [id], cleared before anyone is answered so the answer may start the next. */
    private fun take(id: Int): ((Int?) -> Unit)? {
        if (this.id != id) return null
        return onDone.also { this.id = null; onDone = null }
    }
}

/**
 * A setup screen started through the host: it ends once, on its [result] (true for OK), or with null by [noResult] when
 * the menu came back without one. A result is delivered before the resume, so [resumed] asks for the fallback only when
 * the menu [left] and no result has come.
 */
internal class HostSetupWait(private val end: (Boolean?) -> Unit) {
    private var away = false
    private var over = false

    fun left() { away = true }

    fun resumed(): Boolean = away && !over

    fun result(ok: Boolean) = finish(ok)

    fun noResult() = finish(null)

    private fun finish(ok: Boolean?) {
        if (over) return
        over = true
        end(ok)
    }
}
