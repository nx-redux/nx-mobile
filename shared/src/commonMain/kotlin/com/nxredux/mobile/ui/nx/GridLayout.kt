package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.TOOL_APPS_GAP
import com.nxredux.mobile.ui.TOOL_APPS_ICON_MAX
import com.nxredux.mobile.ui.TOOL_APPS_ICON_SHARE
import com.nxredux.mobile.ui.TOOL_APPS_MIN_TILE
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A game list's Grid tile, width over height (182.6 × 116.7), on every screen. */
internal const val GRID_GAME_TILE_AR = 182.6f / 116.7f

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

/** Whether [index] is on the grid's top row: UP there stays on the main menu. */
internal fun gridAtTop(index: Int, count: Int, columns: Int): Boolean =
    count <= 0 || columns <= 0 || index < columns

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

/** The room kept clear above the top row and below the bottom row: the selected game's ring and 1 dp, so the body's clip never cuts it. */
internal const val GRID_RING_ROOM = NX_TILE_RING + 1f

/** The fewest rows a Grid shows at once ([gridVertical]). */
internal const val GRID_MIN_ROWS = 3

/** The fewest columns a Grid shows held sideways, whatever its tiles. */
internal const val GRID_MIN_COLUMNS_SIDEWAYS = 3

/** The gap between a Grid's tiles, both ways. */
internal const val GRID_GAP = 12f

/**
 * What a Grid's tiles show, setting their least width (dp) and shape ([aspect], width over height): a game's screenshot,
 * a console's logo, a tool's icon, or a collection's name (sized as an icon).
 */
enum class GridTileKind(val minW: Float, val aspect: Float) {
    SCREENSHOT(200f, GRID_GAME_TILE_AR), LOGO(136f, 1.2f), ICON(110f, 1f), NAME(110f, 1f),
}

/**
 * The Grid for a box [bodyW] × [bodyH] dp of [kind] tiles: its columns from the width alone, as many as fit at
 * [GridTileKind.minW] with [GRID_GAP] between, [gutter] at the start and [gutterEnd] at the end, held sideways ([landscape]) at least
 * [GRID_MIN_COLUMNS_SIDEWAYS] (the cells shrinking rather than dropping one), each stretched to fill the row; then as many
 * rows of that width's shape as fill the box under a gap at its top, at least [GRID_MIN_ROWS], each stretched so whole
 * rows fill it exactly. [GridGeometry.rows] is the rows in view.
 */
internal fun gridVertical(
    bodyW: Float, bodyH: Float, kind: GridTileKind, landscape: Boolean, gutter: Float, gutterEnd: Float = gutter,
    minColumns: Int = if (landscape) GRID_MIN_COLUMNS_SIDEWAYS else 1,
): GridGeometry {
    val room = bodyW - gutter - gutterEnd
    val fit = floor((room + GRID_GAP) / (kind.minW + GRID_GAP)).toInt()
    val columns = max(minColumns, fit)
    val tileW = (room - (columns - 1) * GRID_GAP) / columns
    val band = bodyH - GRID_GAP
    val rows = max(GRID_MIN_ROWS, floor(band / (tileW / kind.aspect + GRID_GAP)).toInt())
    val tileH = band / rows - GRID_GAP
    return GridGeometry(tileW = tileW, tileH = tileH, gap = GRID_GAP, gutter = gutter, columns = columns, rows = rows, gutterEnd = gutterEnd)
}

/**
 * The Grid for a box [bodyW] × [bodyH] dp in a window [windowW] × [windowH] ([portrait] or not): held sideways,
 * [gridVertical]'s; upright, its columns from its own width but its rows the height the same screen gives them held
 * sideways (the window turned, less what the page keeps around the box now), as many of them as the box holds to the
 * nearest whole row, so a tile is one height either way round. With no real sideways twin (the pad under the page
 * upright takes more than the window turned has), tiles of their own shape at their width, as many rows as fit.
 * The side insets are the page's ([insetStart], [insetEnd]: [nxPageInset], the camera cutout counted); the sideways twin
 * upright takes the plain sideways inset. In a pad skin ([skin]) the window is the skin's glass, and a wide glass too
 * short for three rows keeps its tiles near their shape ([GRID_SKIN_MIN_SHAPE]).
 */
internal fun gridMatched(
    bodyW: Float, bodyH: Float, windowW: Float, windowH: Float, kind: GridTileKind, portrait: Boolean,
    insetStart: Float = pageInset(portrait), insetEnd: Float = insetStart, skin: Boolean = false,
): GridGeometry {
    if (!portrait) {
        // A skin's near-square glass (the folded Fold upright) is not a phone held sideways: [GRID_SKIN_SQUARE_COLUMNS]
        // across at least, not [GRID_MIN_COLUMNS_SIDEWAYS] (three screenshots across it are thumbnails, one a banner).
        val square = skin && windowW < windowH * GRID_SKIN_SIDEWAYS_ASPECT
        val g = gridVertical(bodyW, bodyH, kind, landscape = true, gutter = insetStart, gutterEnd = insetEnd, minColumns = if (square) GRID_SKIN_SQUARE_COLUMNS else GRID_MIN_COLUMNS_SIDEWAYS)
        return if (skin) skinShaped(g, bodyH, kind) else g
    }
    val side = gridVertical(
        max(windowW, windowH) - (windowW - bodyW), min(windowW, windowH) - (windowH - bodyH), kind, landscape = true, gutter = pageInset(false),
    )
    // A skin's tall glass (the folded Fold sideways) is a small screen: two across at least, not one banner a row.
    val own = gridVertical(bodyW, bodyH, kind, landscape = false, gutter = insetStart, gutterEnd = insetEnd, minColumns = if (skin) GRID_SKIN_SQUARE_COLUMNS else 1)
    // The page keeping more than the window turned can spare (the on-screen pad under it upright): no sideways twin to
    // match. At most [gridPadMaxColumns] across, its tiles keep their own shape at their width, a fixed height, held
    // to two rows' room (three would be too short to read; one alone would be the faded edge row); as many whole rows as
    // fit, the rest scrolls.
    if (side.tileH < GRID_TILE_MIN_DP) {
        val columns = min(own.columns, gridPadMaxColumns(kind))
        val tileW = (bodyW - own.gutter - own.gutterEnd - (columns - 1) * GRID_GAP) / columns
        val band = bodyH - GRID_GAP
        val tileH = min(tileW / kind.aspect, band / GRID_PAD_MIN_ROWS - GRID_GAP)
        return own.copy(tileW = tileW, tileH = tileH, columns = columns, rows = max(GRID_PAD_MIN_ROWS, floor(band / (tileH + GRID_GAP)).toInt()))
    }
    val band = bodyH - GRID_GAP
    val rows = max(GRID_MIN_ROWS, (band / (side.tileH + side.gap)).roundToInt())
    val matched = own.copy(tileH = band / rows - GRID_GAP, rows = rows)
    return if (skin) skinShaped(matched, bodyH, kind) else matched
}

/**
 * In a skin's small glass, [g]'s tiles kept to at least [GRID_SKIN_MIN_SHAPE] of their own shape's height: fewer rows in
 * view (two at least), each its shape's height or the two rows' room, the rest scrolls; [g] itself when already that tall.
 */
private fun skinShaped(g: GridGeometry, bodyH: Float, kind: GridTileKind): GridGeometry {
    val natural = g.tileW / kind.aspect
    if (g.tileH >= natural * GRID_SKIN_MIN_SHAPE) return g
    val band = bodyH - GRID_GAP
    val tileH = min(natural, band / GRID_PAD_MIN_ROWS - GRID_GAP)
    return g.copy(tileH = tileH, rows = max(GRID_PAD_MIN_ROWS, floor(band / (tileH + GRID_GAP)).toInt()))
}

/**
 * A tile with an icon over a two-line name, as the app drawer's and the Tools grid's: its padding above and below, the
 * gap under the icon, the name's size (sp) and line height (of its size). Every tile one size on every screen, so the
 * icons line up and a two-line name never moves its icon.
 */
internal const val TOOL_TILE_PAD_V = 10f
internal const val TOOL_TILE_NAME_GAP = 6f
internal const val TOOL_TILE_NAME_SP = 12f
internal const val TOOL_TILE_LINE = 1.15f

/** Room for the font's own padding round the name's lines, dp, past their line heights. */
internal const val TOOL_TILE_TEXT_ROOM = 6f

/** An icon-over-name tile's height (dp) at [tileW] dp wide: the icon at the drawer's share of the width, capped, and two name lines at [fontScale]. */
internal fun toolTileHeight(tileW: Float, fontScale: Float): Float =
    2 * TOOL_TILE_PAD_V + min(tileW * TOOL_APPS_ICON_SHARE, TOOL_APPS_ICON_MAX) + TOOL_TILE_NAME_GAP +
        2 * TOOL_TILE_NAME_SP * TOOL_TILE_LINE * fontScale + TOOL_TILE_TEXT_ROOM

/** A tool tile's name's padding each side (dp), tighter than [MARK_NAME_INSET] so narrow grid tiles fit longer names cleanly. */
internal const val TOOL_TILE_NAME_INSET = 6f

/** The Tools grid's least tile width (dp) for a name's longest word [wordW] dp wide, so no word ends in "…": [TOOL_APPS_MIN_TILE] at least. */
internal fun toolsMinTile(wordW: Float): Float = max(TOOL_APPS_MIN_TILE, wordW + 2 * TOOL_TILE_NAME_INSET)

/**
 * The Tools grid: the app drawer's tiles on every screen. As many columns as fit at [minTile] wide ([toolsMinTile]) with
 * [TOOL_APPS_GAP] between, stretched to fill the row; each tile its fixed height ([toolTileHeight]); as many whole rows
 * in view as the box holds (at least one), the rest scrolls.
 */
internal fun gridFixedTools(
    bodyW: Float, bodyH: Float, insetStart: Float, insetEnd: Float, fontScale: Float, minTile: Float = TOOL_APPS_MIN_TILE,
): GridGeometry {
    val room = bodyW - insetStart - insetEnd
    val columns = max(1, floor((room + TOOL_APPS_GAP) / (minTile + TOOL_APPS_GAP)).toInt())
    val tileW = (room - (columns - 1) * TOOL_APPS_GAP) / columns
    val tileH = toolTileHeight(tileW, fontScale)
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

/** A skin's glass at least this wide for its height counts as held sideways ([GRID_MIN_COLUMNS_SIDEWAYS]); narrower, near square. */
internal const val GRID_SKIN_SIDEWAYS_ASPECT = 1.3f

/** The fewest columns in a skin's near-square glass ([gridMatched]). */
internal const val GRID_SKIN_SQUARE_COLUMNS = 2

/** In a skin's wide glass, the least height of a Grid tile as a share of its own shape's ([gridMatched]). */
internal const val GRID_SKIN_MIN_SHAPE = 0.75f

/** Every Grid's fixed room over the tab row (or the page's bottom), dp, on any screen: the tabs stand apart from the tiles. */
internal const val GRID_TAB_GAP = 15f

/** How far over the box's bottom a Grid's rows end: [GRID_TAB_GAP] less the last row's own [gap] (the ring's room). */
internal fun gridBandUnder(gap: Float): Float = GRID_TAB_GAP - gap

/** The fewest rows a Grid shows with the pad under it upright ([gridMatched]'s fixed-height tiles). */
internal const val GRID_PAD_MIN_ROWS = 2

/**
 * The most columns a Grid of [kind] shows with the pad under it upright: a small screen's screenshots, logos
 * and names two across, its tools' icons (an icon and a short name) three.
 */
internal fun gridPadMaxColumns(kind: GridTileKind): Int = if (kind == GridTileKind.ICON) 3 else 2
