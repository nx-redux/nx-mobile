package com.nxredux.mobile.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LocalNxTapOpens
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxEmptyState
import com.nxredux.mobile.ui.nx.NxScreenScaffold
import com.nxredux.mobile.ui.nx.ToolIconOriginal
import com.nxredux.mobile.ui.nx.nxTap
import com.nxredux.mobile.ui.nx.toolIcon
import com.nxredux.mobile.widgets.WidgetHost
import com.nxredux.mobile.widgets.WidgetProvider

internal const val WIDGET_PICKER_TITLE = "Add widget"

/** No installed app offers a widget: Add widget's note in place of the grid. */
internal val WIDGET_PICKER_EMPTY = ToolAppsEmpty("No widgets", "No installed app offers widgets.", listOf(Hint(NxButton.B, "Back")))

/**
 * Add widget ([Screen.WidgetPicker]) as the app drawer's grid: the apps that offer widgets, each its icon over its name;
 * an app's widgets, each its [host]'s preview (the app's icon until it loads, or with none) over its name and the size
 * it starts at ([sizeOf]). A tap selects a tile, a tap on the selected one picks it; the d-pad moves by tiles (the
 * columns told through [onColumns]), A picks, B goes back.
 */
@Composable
internal fun WidgetPickerScreen(
    s: Screen.WidgetPicker, selectedIndex: Int, host: WidgetHost?, sizeOf: (WidgetProvider) -> String,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onColumns: (Int) -> Unit, onHint: (NxButton) -> Unit,
) {
    if (s.apps.isEmpty()) {
        NxEmptyState(WIDGET_PICKER_EMPTY.title, WIDGET_PICKER_EMPTY.text, WIDGET_PICKER_EMPTY.hints, onHint)
        return
    }
    NxScreenScaffold(
        rows = emptyList(), selectedIndex = selectedIndex, showArt = false,
        hints = toolAppsHints(drawer = false, showHidden = false),
        onSelect = onSelect, onOpen = onOpen, onHint = onHint,
        grid = { m ->
            val tapOpens = LocalNxTapOpens.current
            val app = s.app
            if (app == null) ToolAppsGrid(s.apps.size, { s.apps[it].id }, selectedIndex, onColumns, WIDGET_PICKER_TITLE, emptyList(), m) { i, tileW ->
                val a = s.apps[i]
                ToolAppTile(ToolAppRow(a.icon ?: a.id, a.label, shown = false), i == selectedIndex, tileW, dim = 1f, badge = false, original = true, onLongPress = null) {
                    nxTap(i, i == selectedIndex, tapOpens(i), onSelect, onOpen)
                }
            } else ToolAppsGrid(app.widgets.size, { app.widgets[it].provider }, selectedIndex, onColumns, app.label, emptyList(), m) { i, tileW ->
                val w = app.widgets[i]
                ToolAppTile(
                    ToolAppRow(w.provider, w.label, shown = false), i == selectedIndex, tileW, dim = 1f, badge = false, original = true, onLongPress = null,
                    detail = sizeOf(w),
                    picture = { box, tint ->
                        val preview by produceState<ImageBitmap?>(null, host, w.provider) { value = host?.preview(w.provider) }
                        preview?.let { Image(it, contentDescription = null, modifier = box, contentScale = ContentScale.Fit) }
                            ?: ToolIconOriginal(toolIcon(ToolKind.APP), app.icon, tint, box)
                    },
                ) {
                    nxTap(i, i == selectedIndex, tapOpens(i), onSelect, onOpen)
                }
            }
        },
    )
}
