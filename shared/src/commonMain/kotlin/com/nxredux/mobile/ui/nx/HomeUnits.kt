package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.SMALL_SCREEN_MAX_H
import com.nxredux.mobile.ui.MENU_BOTTOM_ROW_ROOM
import com.nxredux.mobile.ui.MENU_TOP_ROW_ROOM
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.ui.MainRow
import kotlin.math.max
import kotlin.math.min

/** Home's two faces: [HANDHELD], the unit grid under the top block; [TV], the details area over a row of big games. */
enum class HomeFace { HANDHELD, TV }

/**
 * Home's unit grid on a body [w] × [h] dp (from the page's top edge to the tab row): [cols] square units of [unit] dp,
 * [gap] apart, from [insetStart]. A game is 2 × 2 units, Continue 4 × 2, a tool 1 × 1.
 */
data class HomeUnits(
    val face: HomeFace, val cols: Int, val unit: Float, val gap: Float, val insetStart: Float, val insetEnd: Float, val w: Float, val h: Float,
    val edge: Float = 0f,   // the margin above the top row and below the bottom row ([menuEdge])
    val hints: Boolean = true,   // the bottom row's button hints ([homeViewBottom])
    val landscape: Boolean = false,   // Home Grid's games two squares wide ([homeItemUnits])
    val twoLineName: Boolean = false,   // the name over its reason, a taller name line ([homeDetailsHeight])
)

internal const val HOME_GAP = 12f
/** The smallest unit a handheld grid takes: under it the grid drops two columns. */
private const val HOME_MIN_UNIT = 56f
/** The TV face's columns: six games across. */
private const val HOME_TV_COLS = 12
/** The TV face: a body this large on both sides, with no pad skin (the tablet, the unfolded Fold). */
private const val HOME_TV_LONG = 800f
private const val HOME_TV_SHORT = 600f

/** The top icons' centre, dp from the body's top: the top block centres on it too. */
internal const val HOME_ICONS_CENTRE = 38f
/** The selection's details: one line at the body's top, right under the tab words ([HomeDetailsLine]). */
internal const val HOME_DETAILS_H = 40f
/** The first grid row's top, a gap under the details' line. */
internal const val HOME_GRID_TOP = HOME_DETAILS_H + HOME_GAP
/** The top of the grid's visible room once it scrolls: a 20 dp fade from here to [HOME_GRID_TOP]. */
internal const val HOME_VIEW_TOP = HOME_GRID_TOP - 20f

/**
 * The top row's height, at the screen's top on every screen: lower than the bottom row's, the name nearer the tabs and
 * further from the grid. Both rows run to the screen's edge, their centred content their own margin; the name sits
 * right under the top row, the grid just under the name, and the grid ends one scroll fade ([HOME_FADE]) over the
 * bottom row.
 */
internal const val HOME_TOP_ROW = 35f

/** The room between the name's line and the grid: the selection ring's reach and more. */
private const val HOME_NAME_GAP = 10f

/** The name's line's top in a tabbed page's body (which starts [MENU_TOP_ROW_ROOM] down): right under the top row. */
internal fun homeDetailsTop(u: HomeUnits): Float = u.edge + HOME_TOP_ROW - MENU_TOP_ROW_ROOM.value

/**
 * The name's line's height: the name centred in its top 20, [HOME_NAME_PAD] under it; with [HomeUnits.twoLineName]
 * (Home Grid on a small screen) its reason's 16 under the name too.
 */
internal fun homeDetailsHeight(u: HomeUnits): Float = if (u.twoLineName) HOME_NAME_H + HOME_REASON_H else HOME_NAME_H
private const val HOME_NAME_H = 24f
/** The reason's line under the name on a small screen (12 sp on 16). */
private const val HOME_REASON_H = 16f
/** Under the name, inside its line: the name sits nearer the tabs than the grid. */
internal const val HOME_NAME_PAD = 4f

/** The foot of the name's line in [u]'s body. */
private fun homeNameFoot(u: HomeUnits): Float = homeDetailsTop(u) + homeDetailsHeight(u)

/**
 * The first grid row's top in [u]'s body: [HOME_NAME_GAP] under the name's line, room for the selection ring.
 */
internal fun homeGridTop(u: HomeUnits): Float = homeNameFoot(u) + HOME_NAME_GAP

/**
 * Where a grid's clip starts in a tabbed page's body: the screen's top, [MENU_TOP_ROW_ROOM] above it, so rows run on
 * under the top row's ground as under the bottom row's.
 */
@Suppress("UNUSED_PARAMETER")
internal fun homeGridClipTop(u: HomeUnits): Float = -MENU_TOP_ROW_ROOM.value

/**
 * List and Minimal Home's first row's top from the page's top (the body lifted [MENU_TOP_ROW_ROOM] to it): right
 * under the top row, with no name line (the pill or the big name names the selection) and no gap.
 */
internal fun homeUntitledTop(u: HomeUnits): Float = u.edge + HOME_TOP_ROW

/**
 * Where [u]'s grid shows from once it scrolls: the name's foot, its fade over the rows' first 20 dp, so the gap is
 * there only while the grid is scrolled, not at rest.
 */
internal fun homeViewTop(u: HomeUnits): Float = homeNameFoot(u)
/** Solid black between the bottom fade and the tools strip. */
internal const val HOME_STRIP_MARGIN = 8f
/** The standard scroll fade. */
internal const val HOME_FADE = 20f

/** The TV dock: tool squares, the two stats chips, the room parting tools from chips. */
internal const val HOME_DOCK_SQUARE = 56f
internal const val HOME_DOCK_CHIP_W = 268f
private const val HOME_DOCK_PART = 32f

private fun unitFor(w: Float, n: Int): Float = (w - (n - 1) * HOME_GAP) / n

/** The least a short body's unit gets for the first row to fit ([homeUnits]). */
private const val HOME_SHORT_MIN_UNIT = 40f

/** The height the first screen needs with a [unit]: the top block, one row of games, the strip's margin and the strip. */
private fun homeFirstScreen(unit: Float): Float = HOME_GRID_TOP + 2 * unit + HOME_GAP + HOME_STRIP_MARGIN + unit

/**
 * [f]'s unit grid. The TV face: no skin, the body at least 800 dp on its longer side and 600 on its shorter, 12 units.
 * Otherwise the largest even column count (4 at least) whose unit is still [HOME_MIN_UNIT] or more, and on a body too
 * short for a row and the strip under the top block, two more at a time ([homeFirstScreen]).
 */
internal fun homeUnits(f: HomeFrame): HomeUnits {
    val start = homeInsetStart(f)
    val end = homeInsetEnd(f)
    val w = f.w - start - end
    val tv = !f.inSkin && max(f.w, f.h) >= HOME_TV_LONG && min(f.w, f.h) >= HOME_TV_SHORT
    val cols = if (tv) HOME_TV_COLS else {
        var n = 4
        while (unitFor(w, n + 2) >= HOME_MIN_UNIT) n += 2
        // A short body: more columns until a whole row and the tools strip fit under the top block.
        while (homeFirstScreen(unitFor(w, n)) > f.h && unitFor(w, n + 2) >= HOME_SHORT_MIN_UNIT) n += 2
        n
    }
    val units = HomeUnits(if (tv) HomeFace.TV else HomeFace.HANDHELD, cols, unitFor(w, cols), HOME_GAP, start, end, f.w, f.h, f.edge, f.hints, twoLineName = f.twoLineName && !tv)
    // Landscape games: the game lists' landscape grid on Home's width, so whole two-square tiles fill each row.
    return if (f.landscape && !tv) gamesGridUnits(units, GridArt.LANDSCAPE).copy(landscape = true) else units
}

/** Column [col]'s left edge. */
internal fun HomeUnits.x(col: Int): Float = insetStart + col * (unit + gap)

/** [n] units and the gaps between them. */
internal fun HomeUnits.span(n: Int): Float = n * unit + (n - 1) * gap

/** Item [index] at unit column [col] of grid row [row], [units] wide; every item is 2 units tall. */
data class HomeCell(val index: Int, val col: Int, val row: Int, val units: Int)

/** Items of [widths] units in reading order, in rows of [cols]: an item that does not fit starts the next row. */
internal fun homePack(widths: List<Int>, cols: Int): List<HomeCell> {
    var row = 0
    var col = 0
    return widths.mapIndexed { i, w ->
        if (col + w > cols && col > 0) { row++; col = 0 }
        HomeCell(i, col, row, w).also {
            col += w
            if (col >= cols) { row++; col = 0 }
        }
    }
}

/**
 * A pinned tool's square on the bottom row, dp: small enough that its selection ring ([HOME_RING_OUT] outside it)
 * stays inside the [MENU_TAB_ROW_HEIGHT] row it is centred in, on the screen's edge.
 */
internal const val HOME_BAR_SQUARE = 32f
internal const val HOME_BAR_GAP = 8f

/**
 * The bottom row's room kept for the hints at its right, so the tools never push them however wide they draw: two
 * hints sideways, one on a page taller than wide ([HOME_BAR_HINTS_ROOM_UPRIGHT]).
 */
internal const val HOME_BAR_HINTS_ROOM = 200f
internal const val HOME_BAR_HINTS_ROOM_UPRIGHT = 110f

/** The tools' square on [u]'s bottom row ([HOME_BAR_SQUARE]). */
@Suppress("UNUSED_PARAMETER")
internal fun homeBarSquare(u: HomeUnits): Float = HOME_BAR_SQUARE

/** The left edge of the [k]th tool on [u]'s bottom row, from the page inset. */
internal fun homeBarX(u: HomeUnits, k: Int): Float = u.insetStart + k * (homeBarSquare(u) + HOME_BAR_GAP)

/** The tools' top: centred in the bottom row, the last [MENU_TAB_ROW_HEIGHT] of Home's page; with no tools, the page's end. */
internal fun homeStripTop(u: HomeUnits, hasTools: Boolean): Float =
    if (hasTools) u.h - u.edge - MENU_TAB_ROW_HEIGHT.value / 2 - homeBarSquare(u) / 2 else u.h

/**
 * The bottom of the content's visible room: the bottom row's top, so its fade ends clear of the tools centred in it.
 * An empty row (no tools, no hints) is dropped: the content ends [HOME_EMPTY_ROW_EDGE] above the screen's bottom.
 */
internal fun homeViewBottom(u: HomeUnits, hasTools: Boolean): Float =
    if (!hasTools && !u.hints) u.h - HOME_EMPTY_ROW_EDGE else u.h - u.edge - homeBottomRow(hasTools)

/** Under the content with the bottom row dropped, dp: past the fade it looks as far off as the top row's words. */
internal const val HOME_EMPTY_ROW_EDGE = 12f

/** A handheld grid on [u], its visible room ending at [viewBottom]. */
internal fun homeHandheldGeometry(u: HomeUnits, viewBottom: Float): HomeGridGeometry =
    HomeGridGeometry(homeGridTop(u), homeViewTop(u), viewBottom)

/**
 * How far the bottom row reaches up the page, dp: the tools' row, or with none only the hints' room, where every other
 * tab's page ends ([MENU_BOTTOM_ROW_ROOM]).
 */
internal fun homeBottomRow(hasTools: Boolean): Float = if (hasTools) MENU_TAB_ROW_HEIGHT.value else MENU_BOTTOM_ROW_ROOM.value

/** The tools' places on a handheld's bottom row: as many squares as fit beside the hints' room ([HOME_BAR_HINTS_ROOM]); one at least, the rest behind "+N". */
internal fun homeToolsFit(u: HomeUnits): Int =
    max(1, ((u.w - u.insetStart - u.insetEnd - (if (u.w < u.h) HOME_BAR_HINTS_ROOM_UPRIGHT else HOME_BAR_HINTS_ROOM) + HOME_BAR_GAP) / (homeBarSquare(u) + HOME_BAR_GAP)).toInt())

/**
 * The TV dock's tool squares: as many as fit left of the two stats [chips] (with none, across the page); one at least,
 * so on an upright tablet too narrow for a square beside the chips the tools stay reachable behind "+N".
 */
internal fun homeDockFit(u: HomeUnits, chips: Boolean): Int {
    val room = u.w - u.insetStart - u.insetEnd - if (chips) 2 * HOME_DOCK_CHIP_W + HOME_GAP + HOME_DOCK_PART else 0f
    return max(1, ((room + HOME_GAP) / (HOME_DOCK_SQUARE + HOME_GAP)).toInt())
}

/** The tablet dock's tool squares and chips, left edges in order for its [dock] rows (tools first, then the chips). */
internal fun homeDockLefts(dock: List<MainRow>, u: HomeUnits): List<Float> {
    val tools = dock.count { it !is MainRow.MonthCard && it !is MainRow.MostPlayedCard }
    val chipsX = if (tools == 0) u.insetStart else u.w - u.insetEnd - 2 * HOME_DOCK_CHIP_W - HOME_GAP
    var chip = 0
    return dock.mapIndexed { k, r ->
        if (r is MainRow.MonthCard || r is MainRow.MostPlayedCard) chipsX + (chip++) * (HOME_DOCK_CHIP_W + HOME_GAP)
        else u.insetStart + k * (HOME_DOCK_SQUARE + HOME_GAP)
    }
}

/** The dock's [homeDockLefts] as centres, for the d-pad. */
internal fun homeDockCentres(dock: List<MainRow>, u: HomeUnits): List<Float> =
    homeDockLefts(dock, u).zip(dock) { x, r -> x + if (r is MainRow.MonthCard || r is MainRow.MostPlayedCard) HOME_DOCK_CHIP_W / 2 else HOME_DOCK_SQUARE / 2 }

/** The tablet dock's top: a band over the bottom row, lifted by the row's pull ([MENU_TAB_ROW_PULL]). */
internal fun homeDockTop(u: HomeUnits): Float = u.h - MENU_BOTTOM_ROW_ROOM.value - MENU_TAB_ROW_PULL.value - HOME_DOCK_SQUARE
