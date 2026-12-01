package com.nxredux.mobile.ui

import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.NX_ROW_HEADER_GAP
import com.nxredux.mobile.ui.nx.NX_ROW_HEADER_LINE
import com.nxredux.mobile.ui.nx.NxButton

/** A context menu row's height at Appearance → Text size Large; the rows scale with the text. */
internal val MENU_ROW = 28.dp

/** Most items a two-column context menu holds (two full [MODAL_ROWS] columns). */
internal const val MENU_MAX_TWO_COLUMN = MODAL_ROWS * 2

/** 2 for a menu of 9..16 items when two columns [fitsTwo]; else 1 (a single, scrolling column). */
internal fun menuColumns(count: Int, fitsTwo: Boolean): Int = if (fitsTwo && count > MODAL_ROWS && count <= MENU_MAX_TWO_COLUMN) 2 else 1

/** The rows a column of a [count]-item menu in [columns] columns holds: two columns balance (the left one more when odd). */
internal fun menuColumnRows(count: Int, columns: Int): Int = if (columns >= 2) (count + 1) / 2 else MODAL_ROWS

/**
 * The px a menu list may take before it scrolls: the whole rows of [rowPx] that fit the [availablePx] the screen leaves
 * it, and never fewer than [MODAL_ROWS] (a short screen, or large text, keeps the 8-row list it was built for).
 */
internal fun menuListCapPx(availablePx: Int, rowPx: Int): Int = maxOf(MODAL_ROWS, availablePx / maxOf(1, rowPx)) * rowPx

/**
 * A menu column's height in rows: its [rows], a name line ([NX_ROW_HEADER_LINE]) for each of its [names], and the gap
 * ([NX_ROW_HEADER_GAP]) above every name but the one at its top. Text size scales all three alike, so this holds at any size.
 */
internal fun menuColumnHeight(rows: Int, names: Int): Float =
    rows + names * NX_ROW_HEADER_LINE + (names - 1).coerceAtLeast(0) * (NX_ROW_HEADER_GAP / MENU_ROW)

/**
 * The rows in the first of two columns for an options menu of [items]: a group boundary ([dividerBefore]), so no group
 * spans both, each column then led by its group's name ([groupNameRows]). Only boundaries that leave both columns within
 * [MODAL_ROWS] rows count. Of those, the ones where both columns' heights with their names ([menuColumnHeight]) fit
 * [MODAL_ROWS] rows win, so neither column scrolls; then the best balance of those heights (a tie keeps the first column
 * the longer). Without a boundary the menu cuts in half ([menuColumnRows]).
 */
internal fun menuColumnBreak(items: List<ContextItem>): Int {
    val count = items.size
    val bounds = dividerBefore(items)
    // A column's top always carries a name; the boundaries inside it add theirs.
    fun height(from: Int, to: Int) = menuColumnHeight(to - from, 1 + bounds.count { it in from + 1 until to })
    val candidates = bounds.filter { it <= MODAL_ROWS && count - it <= MODAL_ROWS }
    val balance = compareBy<Int> { kotlin.math.abs(height(0, it) - height(it, count)) }.thenByDescending { it }
    return candidates.filter { maxOf(height(0, it), height(it, count)) <= MODAL_ROWS }.minWithOrNull(balance)
        ?: candidates.minWithOrNull(balance)
        ?: menuColumnRows(count, 2)
}

/**
 * The index after [button] in a menu of [count] items drawn in [columns] columns, column-major, the first column
 * holding [firstColumn] items. UP/DOWN walk the items in that order as one loop: past a column's foot onto the next
 * column's top, past the last item round to the first (and back). RIGHT/LEFT keep the row, landing on the other
 * column's last item when it is shorter. One column: UP/DOWN loop, LEFT/RIGHT do nothing.
 */
internal fun menuStep(index: Int, count: Int, columns: Int, button: NxButton, firstColumn: Int = menuColumnRows(count, columns)): Int {
    if (count <= 0) return index
    if (button == NxButton.UP) return (index - 1).mod(count)
    if (button == NxButton.DOWN) return (index + 1).mod(count)
    if (columns < 2 || firstColumn !in 1 until count) return index
    return when (button) {
        NxButton.RIGHT -> if (index < firstColumn) minOf(firstColumn + index, count - 1) else index
        NxButton.LEFT -> if (index >= firstColumn) minOf(index - firstColumn, firstColumn - 1) else index
        else -> index
    }
}
