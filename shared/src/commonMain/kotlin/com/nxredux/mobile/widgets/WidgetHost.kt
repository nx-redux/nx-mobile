package com.nxredux.mobile.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

/**
 * A widget an installed app offers: its [provider] component, the [app] package and [appLabel], its own [label], minimum
 * size, and the cells it asks for ([cellsWide] by [cellsHigh]; 0 when it states none).
 */
data class WidgetProvider(
    val provider: String, val app: String, val appLabel: String, val label: String, val minWidthDp: Float, val minHeightDp: Float,
    val cellsWide: Int = 0, val cellsHigh: Int = 0,
)

/** The platform's widget host, for the Widgets page; null in [com.nxredux.mobile.ui.AppDeps] on a platform without widgets. */
interface WidgetHost {
    /** Every widget the installed apps offer, sorted by app label then label. Off the main thread. */
    suspend fun providers(): List<WidgetProvider>
    suspend fun preview(provider: String): ImageBitmap?
    /** Allocates, binds (asking the system if needed) and runs the widget's setup; the new id, or null with nothing left allocated. */
    fun add(provider: String, onDone: (Int?) -> Unit)
    fun remove(id: Int)
    /** Every widget id this app's host holds bound, listed or not. */
    fun boundIds(): List<Int>
    /** False only when the system answers that widget [id] or its app is gone; a lookup that fails answers true, so it never prunes. */
    fun known(id: Int): Boolean
    /** The launchable app id (AppLauncher's) [provider] belongs to; null when it has no launcher entry. */
    fun appOf(provider: String): String?
    fun setListening(on: Boolean)
    @Composable fun Widget(id: Int, widthDp: Float, heightDp: Float, modifier: Modifier)
}
