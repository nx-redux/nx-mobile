package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WidgetCell
import com.nxredux.mobile.widgets.WidgetProvider
import com.nxredux.mobile.widgets.WidgetWidth
import com.nxredux.mobile.widgets.flowWidgets

/** One of Add widget's items: an app's row, or a widget of the open app. */
sealed interface PickerItem {
    data class App(val app: Int) : PickerItem
    data class Widget(val app: Int, val widget: Int) : PickerItem
}

/** The tallest an open app's widget is drawn, in page rows: one tall widget never fills the screen. */
internal const val PICKER_MAX_ROWS = 2

/** The picker's visible items in order: what its selection indexes. Every app's row, the [open] app's widgets right after its own. */
internal fun pickerItems(apps: List<WidgetApp>, open: Int?): List<PickerItem> = buildList {
    apps.forEachIndexed { a, app ->
        add(PickerItem.App(a))
        if (a == open) app.widgets.indices.forEach { add(PickerItem.Widget(a, it)) }
    }
}

/**
 * The open app's [widgets] placed in its panel as the Widgets page would place them on [columns] columns, each at the
 * size it would be added at ([sizeOf]), held to [PICKER_MAX_ROWS] rows.
 */
internal fun pickerCells(widgets: List<WidgetProvider>, columns: Int, sizeOf: (WidgetProvider) -> Pair<WidgetWidth, Int>): List<WidgetCell> =
    flowWidgets(widgets.map { w -> sizeOf(w).let { (width, rows) -> PlacedWidget(-1, w.provider, width, rows.coerceAtMost(PICKER_MAX_ROWS)) } }, columns)

/**
 * Where the pad lands from [from] going [button], the open app's widgets placed as [cells] ([pickerCells]); [from] when
 * there is nowhere to go. Rows step UP / DOWN; inside the panel the Widgets page's block moves ([widgetStep]), a block
 * with none above it up to the app's row, one with none below it down to the next app's, which comes back up to the
 * panel's lowest block, the leftmost of a tie.
 */
internal fun pickerMove(apps: List<WidgetApp>, open: Int?, cells: List<WidgetCell>, from: Int, button: NxButton): Int {
    val items = pickerItems(apps, open)
    return when (val at = items.getOrNull(from)) {
        is PickerItem.App -> when (button) {
            NxButton.UP -> when (val above = items.getOrNull(from - 1)) {
                null -> from
                is PickerItem.App -> from - 1
                is PickerItem.Widget -> cells.minWithOrNull(compareBy({ -(it.row + it.rows) }, { it.column }))?.let { from - cells.size + it.index } ?: from - 1
            }
            NxButton.DOWN -> if (from < items.lastIndex) from + 1 else from
            else -> from
        }
        is PickerItem.Widget -> {
            val first = from - at.widget
            widgetStep(cells, at.widget, button)?.let { first + it } ?: when (button) {
                NxButton.UP -> first - 1
                NxButton.DOWN -> (first + cells.size).takeIf { it <= items.lastIndex } ?: from
                else -> from
            }
        }
        null -> from
    }
}
