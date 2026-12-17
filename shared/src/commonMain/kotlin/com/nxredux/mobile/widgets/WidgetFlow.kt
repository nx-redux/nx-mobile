package com.nxredux.mobile.widgets

/** A widget's share of the page's width, as [label] names it; stored by name, so append and never rename. */
enum class WidgetWidth(val label: String) { FULL("Full"), HALF("Half"), QUARTER("Quarter") }

/** One widget on the Widgets page: its host [id], its provider component (`package/class`), and its size in the flow. */
data class PlacedWidget(val id: Int, val provider: String, val width: WidgetWidth, val rows: Int)

/** Where [flowWidgets] puts the widget at [index] in the list: [column] and [row] of its top-left unit, [span] columns by [rows] rows. */
data class WidgetCell(val index: Int, val column: Int, val row: Int, val span: Int, val rows: Int)

const val WIDGET_MAX_ROWS = 4

/** Columns a page of [pageWidthDp] holds: 2 on a phone, 4 from 600 dp. */
fun widgetColumns(pageWidthDp: Float): Int = if (pageWidthDp < 600f) 2 else 4

/** Columns the width takes on a [columns]-column page; Quarter is one column, which on 2 columns is a Half. */
fun WidgetWidth.span(columns: Int): Int = when (this) {
    WidgetWidth.FULL -> columns
    WidgetWidth.HALF -> columns / 2
    WidgetWidth.QUARTER -> maxOf(1, columns / 4)
}

/** The width a stored [width] is drawn and offered as: a Quarter is a Half on 2 columns. */
fun shownWidth(width: WidgetWidth, columns: Int): WidgetWidth =
    if (width == WidgetWidth.QUARTER && columns < 4) WidgetWidth.HALF else width

/** The widths a [columns]-column page offers, narrowest first. */
fun widgetWidths(columns: Int): List<WidgetWidth> =
    if (columns < 4) listOf(WidgetWidth.HALF, WidgetWidth.FULL)
    else listOf(WidgetWidth.QUARTER, WidgetWidth.HALF, WidgetWidth.FULL)

/**
 * [w] stepped by [widthStep] widths and [rowStep] rows, each clamped to what is offered. The width steps from the shown
 * one; with no width step the stored width stays, so resizing rows never turns a Quarter into a Half for good.
 */
fun resized(w: PlacedWidget, columns: Int, widthStep: Int, rowStep: Int): PlacedWidget {
    val width = if (widthStep == 0) w.width else {
        val offered = widgetWidths(columns)
        offered[(offered.indexOf(shownWidth(w.width, columns)) + widthStep).coerceIn(0, offered.lastIndex)]
    }
    return w.copy(width = width, rows = (w.rows + rowStep).coerceIn(1, WIDGET_MAX_ROWS))
}

/**
 * Places [items] as masonry, in list order: each goes where its top is highest across the columns it spans, the
 * leftmost on a tie, and those columns grow by its rows. A narrower widget tucks in beside a taller one; nothing moves out
 * of order to fill a hole a wider widget left, so the order the pad and Move follow is the stored one.
 */
fun flowWidgets(items: List<PlacedWidget>, columns: Int): List<WidgetCell> {
    val heights = IntArray(columns)
    return items.mapIndexed { index, item ->
        val span = item.width.span(columns)
        val column = (0..columns - span).minBy { c -> (c until c + span).maxOf { heights[it] } }
        val top = (column until column + span).maxOf { heights[it] }
        for (c in column until column + span) heights[c] = top + item.rows
        WidgetCell(index, column, top, span, item.rows)
    }
}

/** The smallest offered width and row count that hold a provider's minimum size, [cellWidthDp] a column and [rowHeightDp] a row. */
fun firstSize(minWidthDp: Float, minHeightDp: Float, cellWidthDp: Float, rowHeightDp: Float, columns: Int): Pair<WidgetWidth, Int> {
    val needed = kotlin.math.ceil(minWidthDp / cellWidthDp).toInt()
    val offered = widgetWidths(columns)
    val width = offered.firstOrNull { it.span(columns) >= needed } ?: offered.last()
    val rows = kotlin.math.ceil(minHeightDp / rowHeightDp).toInt().coerceIn(1, WIDGET_MAX_ROWS)
    return width to rows
}

/** The offered width nearest a widget dragged to [widthDp] wide on [columns] columns of [cellWidthDp] with [gapDp] between; a tie goes to the wider. */
fun widthForDrag(widthDp: Float, columns: Int, cellWidthDp: Float, gapDp: Float): WidgetWidth =
    widgetWidths(columns).asReversed().minBy { val span = it.span(columns); kotlin.math.abs(span * cellWidthDp + (span - 1) * gapDp - widthDp) }

/**
 * The offered width a side handle's drag gives: [draggedDp] from the widget's fixed edge to the finger, [roomDp] from that
 * edge to the page's edge on the dragged side, [startDp] the widget's width when picked up. Pressed against the page's
 * edge with room it didn't fill, the widest offered: from a middle column the nearest share there can fall short of it.
 * Otherwise the nearest ([widthForDrag]).
 */
fun widthForSideDrag(draggedDp: Float, roomDp: Float, startDp: Float, columns: Int, cellWidthDp: Float, gapDp: Float): WidgetWidth =
    if (draggedDp >= roomDp - SIDE_EPSILON && roomDp > startDp + SIDE_EPSILON) widgetWidths(columns).last()
    else widthForDrag(minOf(draggedDp, roomDp), columns, cellWidthDp, gapDp)

/** Slack, dp, for a frame held at the page's edge whose width came through px. */
private const val SIDE_EPSILON = 0.5f

/** The row count (1..WIDGET_MAX_ROWS) nearest a widget dragged to [heightDp] tall. */
fun rowsForDrag(heightDp: Float, rowHeightDp: Float, gapDp: Float): Int =
    (1..WIDGET_MAX_ROWS).minBy { kotlin.math.abs(it * rowHeightDp + (it - 1) * gapDp - heightDp) }

/** The index in [cells] whose cell holds the point ([xDp], [yDp]) in the flow's space, or null over no cell. */
fun cellAt(cells: List<WidgetCell>, xDp: Float, yDp: Float, cellWidthDp: Float, rowHeightDp: Float, gapDp: Float): Int? =
    cells.firstOrNull { c ->
        val left = c.column * (cellWidthDp + gapDp)
        val top = c.row * (rowHeightDp + gapDp)
        xDp >= left && xDp < left + c.span * cellWidthDp + (c.span - 1) * gapDp &&
            yDp >= top && yDp < top + c.rows * rowHeightDp + (c.rows - 1) * gapDp
    }?.index

/** [items] with the one at [from] swapped [step] places on; unchanged when that runs past either end. */
fun moved(items: List<PlacedWidget>, from: Int, step: Int): List<PlacedWidget> {
    val to = from + step
    if (from !in items.indices || to !in items.indices) return items
    return items.toMutableList().also { it[from] = items[to]; it[to] = items[from] }
}

/** The widget list as stored: one `id|provider|WIDTH|rows` line per widget, bad and repeated-id lines ignored. */
object WidgetList {
    fun encode(items: List<PlacedWidget>): String =
        items.joinToString("\n") { "${it.id}|${it.provider}|${it.width.name}|${it.rows}" }

    fun decode(text: String): List<PlacedWidget> {
        val seen = HashSet<Int>()
        return text.lineSequence().mapNotNull { line ->
            val parts = line.trim().split('|')
            if (parts.size != 4) return@mapNotNull null
            val id = parts[0].toIntOrNull() ?: return@mapNotNull null
            val width = WidgetWidth.entries.firstOrNull { it.name == parts[2] } ?: return@mapNotNull null
            val rows = parts[3].toIntOrNull()?.takeIf { it in 1..WIDGET_MAX_ROWS } ?: return@mapNotNull null
            if (parts[1].isEmpty() || !seen.add(id)) null else PlacedWidget(id, parts[1], width, rows)
        }.toList()
    }
}
