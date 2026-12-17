package com.nxredux.mobile.widgets

import kotlin.math.ceil
import kotlin.math.floor

/** One widget on the Widgets page: its host [id], its provider component (`package/class`), and its size in grid cells. */
data class PlacedWidget(val id: Int, val provider: String, val columns: Int, val rows: Int)

/** Where [flowWidgets] puts the widget at [index] in the list: [column] and [row] of its top-left cell, [span] columns by [rows] rows. */
data class WidgetCell(val index: Int, val column: Int, val row: Int, val span: Int, val rows: Int)

/** A grid cell's side and the gap between cells, dp: the same on every screen, so a widget looks the same everywhere. */
const val WIDGET_CELL = 60
const val WIDGET_GAP = 8
const val WIDGET_MAX_ROWS = 10

/** Columns a flow [pageWidthDp] wide holds: as many cells as fit, at least 2. */
fun widgetColumns(pageWidthDp: Float): Int =
    maxOf(2, floor((pageWidthDp + WIDGET_GAP) / (WIDGET_CELL + WIDGET_GAP)).toInt())

/** The dp [cells] cells take side by side (or stacked), counting the gaps between them. */
fun widgetSpanDp(cells: Int): Float = (cells * WIDGET_CELL + (cells - 1) * WIDGET_GAP).toFloat()

/** The dp from the grid's edge to the start of the cell [cells] in (0 the first), counting the gaps before it. */
fun widgetOffsetDp(cells: Int): Float = (cells * (WIDGET_CELL + WIDGET_GAP)).toFloat()

/** The grid's left edge in a flow [pageWidthDp] wide, its [columns] centred there. */
fun widgetGridLeft(pageWidthDp: Float, columns: Int): Float = (pageWidthDp - widgetSpanDp(columns)) / 2

/** The columns [this] is drawn across on a [gridColumns]-column grid: one wider than the grid takes the grid's width. */
fun PlacedWidget.shownSpan(gridColumns: Int): Int = minOf(columns, gridColumns)

/**
 * [w] stepped by [columnStep] columns (1..[gridColumns], from its shown span) and [rowStep] rows
 * (1..[WIDGET_MAX_ROWS]). A width that comes out at the shown span keeps the stored one, so a widget wider than this
 * screen stays so elsewhere.
 */
fun resized(w: PlacedWidget, gridColumns: Int, columnStep: Int, rowStep: Int): PlacedWidget {
    val shown = w.shownSpan(gridColumns)
    val columns = (shown + columnStep).coerceIn(1, gridColumns).let { if (it == shown) w.columns else it }
    return w.copy(columns = columns, rows = (w.rows + rowStep).coerceIn(1, WIDGET_MAX_ROWS))
}

/**
 * Places [items] as masonry, in list order: each goes where its top is highest across the columns it spans, the
 * leftmost on a tie, and those columns grow by its rows. A narrower widget tucks in beside a taller one; nothing moves
 * out of order to fill a hole a wider widget left, so the order the pad and Move follow is the stored one.
 */
fun flowWidgets(items: List<PlacedWidget>, columns: Int): List<WidgetCell> {
    val heights = IntArray(columns)
    return items.mapIndexed { index, item ->
        val span = item.shownSpan(columns)
        val column = (0..columns - span).minBy { c -> (c until c + span).maxOf { heights[it] } }
        val top = (column until column + span).maxOf { heights[it] }
        for (c in column until column + span) heights[c] = top + item.rows
        WidgetCell(index, column, top, span, item.rows)
    }
}

/**
 * The columns and rows a new [provider] starts at: the cells it states, but never fewer than hold its minimum size (an
 * app states cells for a launcher's larger ones). The columns are held to a [gridColumns]-column grid; with none laid
 * out yet (0) they are not, the shown span holding them.
 */
fun firstSize(provider: WidgetProvider, gridColumns: Int): Pair<Int, Int> {
    val stated = provider.cellsWide > 0 && provider.cellsHigh > 0
    val columns = maxOf(if (stated) provider.cellsWide else 0, cellsHolding(provider.minWidthDp), 1)
    val rows = maxOf(if (stated) provider.cellsHigh else 0, cellsHolding(provider.minHeightDp), 1)
    return columns.coerceIn(1, if (gridColumns > 0) gridColumns else Int.MAX_VALUE) to rows.coerceIn(1, WIDGET_MAX_ROWS)
}

private fun cellsHolding(dp: Float): Int = ceil((dp + WIDGET_GAP) / (WIDGET_CELL + WIDGET_GAP)).toInt()

/** The whole cells nearest [dp], a half rounding up. */
private fun cellsNearest(dp: Float): Int = floor((dp + WIDGET_GAP) / (WIDGET_CELL + WIDGET_GAP) + 0.5f).toInt()

/** The columns (1..[gridColumns]) a widget dragged to [widthDp] wide snaps to. */
fun columnsForDrag(widthDp: Float, gridColumns: Int): Int = cellsNearest(widthDp).coerceIn(1, gridColumns)

/** The rows (1..[WIDGET_MAX_ROWS]) a widget dragged to [heightDp] tall snaps to. */
fun rowsForDrag(heightDp: Float): Int = cellsNearest(heightDp).coerceIn(1, WIDGET_MAX_ROWS)

/** The index in [cells] whose cell holds the point ([xDp], [yDp]) in the grid's space, or null over no cell. */
fun cellAt(cells: List<WidgetCell>, xDp: Float, yDp: Float): Int? =
    cells.firstOrNull { c ->
        val left = widgetOffsetDp(c.column)
        val top = widgetOffsetDp(c.row)
        xDp >= left && xDp < left + widgetSpanDp(c.span) && yDp >= top && yDp < top + widgetSpanDp(c.rows)
    }?.index

/** [items] with the one at [from] swapped [step] places on; unchanged when that runs past either end. */
fun moved(items: List<PlacedWidget>, from: Int, step: Int): List<PlacedWidget> {
    val to = from + step
    if (from !in items.indices || to !in items.indices) return items
    return items.toMutableList().also { it[from] = items[to]; it[to] = items[from] }
}

/**
 * The widget list as stored: one `id|provider|columns|rows` line per widget. Extra fields are ignored and a size out of
 * range is clamped, so a readable widget is never dropped (the page-open sweep would free it); a line with a
 * non-number, an empty provider or a repeated id is ignored.
 */
object WidgetList {
    fun encode(items: List<PlacedWidget>): String =
        items.joinToString("\n") { "${it.id}|${it.provider}|${it.columns}|${it.rows}" }

    fun decode(text: String): List<PlacedWidget> {
        val seen = HashSet<Int>()
        return text.lineSequence().mapNotNull { line ->
            val parts = line.trim().split('|')
            if (parts.size < 4) return@mapNotNull null
            val id = parts[0].toIntOrNull() ?: return@mapNotNull null
            val columns = parts[2].toIntOrNull()?.coerceAtLeast(1) ?: return@mapNotNull null
            val rows = parts[3].toIntOrNull()?.coerceIn(1, WIDGET_MAX_ROWS) ?: return@mapNotNull null
            if (parts[1].isEmpty() || !seen.add(id)) null else PlacedWidget(id, parts[1], columns, rows)
        }.toList()
    }
}
