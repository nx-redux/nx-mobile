package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.TOOL_APPS_GAP
import com.nxredux.mobile.ui.TOOL_APPS_MIN_TILE
import com.nxredux.mobile.ui.games.NX_CARD_CLEAR
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The index a d-pad [button] moves to on a grid [columns] wide, row-major: left/right one tile within the row, up/down
 * one row, wrapping top <-> bottom in the same column (the last tile when that spot is empty).
 * Returns null for LEFT from a row's first column or RIGHT from its last (or the last tile): the main menu switches tab
 * there, a game list stops. [rowEnds] false (the app drawer): left/right run on along the row order instead, null
 * only past the first or the last tile.
 */
internal fun gridStep(index: Int, count: Int, columns: Int, button: NxButton, rowEnds: Boolean = true): Int? {
    if (count <= 0 || columns <= 0) return index
    val last = count - 1
    val rows = last / columns + 1
    val col = index % columns
    return when (button) {
        NxButton.LEFT -> if (if (rowEnds) col > 0 else index > 0) index - 1 else null
        NxButton.RIGHT -> if ((!rowEnds || col < columns - 1) && index < last) index + 1 else null
        NxButton.UP -> if (rows == 1) index else {
            val row = index / columns
            val target = (if (row == 0) rows - 1 else row - 1) * columns + col
            min(target, last)
        }
        NxButton.DOWN -> if (rows == 1) index else {
            val row = index / columns
            val target = (if (row == rows - 1) 0 else row + 1) * columns + col
            min(target, last)
        }
        else -> index
    }
}

/** A grid's measures in dp: tile size, gap, the screen gutter, how many columns fit, and the rows in view. */
internal data class GridGeometry(
    val tileW: Float, val tileH: Float, val gap: Float, val gutter: Float, val columns: Int, val rows: Int = 2,
    val gutterEnd: Float = gutter,   // the end side's, when the camera cutout makes it differ ([nxPageInset])
)

/**
 * A logo's height as drawn (Fit) in a box [boxW] × [boxH]: its [aspect] (height over width) at the box's width, capped
 * at the box's height. A null [aspect] (no logo, or its size unknown) is half the box.
 */
internal fun logoDrawnHeight(boxW: Float, boxH: Float, aspect: Float?): Float = aspect?.let { min(boxH, boxW * it) } ?: (boxH * 0.5f)

/** The top of a line [gap] under a logo [drawnH] tall drawn centred in a box [boxH] tall at [boxTop]. */
internal fun underLogoTop(boxTop: Float, boxH: Float, drawnH: Float, gap: Float): Float = boxTop + (boxH + drawnH) / 2 + gap

/** The room kept clear above a Carousel or Backdrop row and below it: the card's clear room and 1 dp, so the body's clip never cuts a card's edge or a box's shadow short at its start. */
internal const val GRID_RING_ROOM = NX_CARD_CLEAR + 1f

/**
 * A tile with an icon over a two-line name, as the app drawer's and the Tools grid's: its padding above and below, the
 * gap under the icon, and the name's line height (of its size, [NxTextSizes.tileName]). Every tile one size on every
 * screen, so the icons line up and a two-line name never moves its icon.
 */
internal const val TOOL_TILE_PAD_V = 10f
internal const val TOOL_TILE_NAME_GAP = 6f
internal const val TOOL_TILE_LINE = 1.15f

/**
 * The Tools grid: one tile size on every screen. As many columns as fit at [TOOL_APPS_MIN_TILE] wide with
 * [TOOL_APPS_GAP] between, stretched to fill the row; each tile square (its icon alone, the selected tool's name in the
 * page's title); as many whole rows in view as the box holds (at least one), the rest scrolls.
 */
internal fun gridFixedTools(bodyW: Float, bodyH: Float, insetStart: Float, insetEnd: Float, minTile: Float = TOOL_APPS_MIN_TILE): GridGeometry {
    val room = bodyW - insetStart - insetEnd
    val columns = max(1, floor((room + TOOL_APPS_GAP) / (minTile + TOOL_APPS_GAP)).toInt())
    val tileW = (room - (columns - 1) * TOOL_APPS_GAP) / columns
    val tileH = tileW
    val rows = max(1, floor((bodyH - TOOL_APPS_GAP) / (tileH + TOOL_APPS_GAP)).toInt())
    return GridGeometry(tileW = tileW, tileH = tileH, gap = TOOL_APPS_GAP, gutter = insetStart, columns = columns, rows = rows, gutterEnd = insetEnd)
}

/**
 * The Tools grid's columns for [count] tools where [maxColumns] x [rowsFit] fit ([gridFixedTools]): as many rows as fit,
 * the fewest columns that hold every tool, never under a square (two tools a row, not a column), so the block is as
 * even as it can be and centred (7 on 6 x 3: 3, 3, 1). More tools than fit: every column, the rest scrolls.
 */
internal fun toolsColumns(count: Int, maxColumns: Int, rowsFit: Int): Int {
    if (count <= 0 || maxColumns <= 0) return max(1, maxColumns)
    if (count > maxColumns * max(1, rowsFit)) return maxColumns
    val byRows = (count + rowsFit - 1) / max(1, rowsFit)
    val square = kotlin.math.ceil(kotlin.math.sqrt(count.toDouble())).toInt()
    return max(byRows, square).coerceIn(1, maxColumns)
}

/** A skin's glass at least this wide for its height counts as held sideways; narrower, near square. */
internal const val GRID_SKIN_SIDEWAYS_ASPECT = 1.3f
