package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.MainRow
import kotlin.math.max
import kotlin.math.min

/** Home's two faces: [HANDHELD], the unit grid under the top block; [TV], the details area over a row of big games. */
enum class HomeFace { HANDHELD, TV }

/**
 * Home's unit grid on a body [w] × [h] dp (from the page's top edge to the tab row): [cols] square units of [unit] dp,
 * [gap] apart, from [insetStart]. A game is 2 × 2 units, Continue 4 × 2, a tool 1 × 1.
 */
data class HomeUnits(val face: HomeFace, val cols: Int, val unit: Float, val gap: Float, val insetStart: Float, val insetEnd: Float, val w: Float, val h: Float)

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
/** The first grid row's top, under the top block. */
internal const val HOME_GRID_TOP = 84f
/** The top of the grid's visible room once it scrolls: a 20 dp fade from here to [HOME_GRID_TOP]. */
internal const val HOME_VIEW_TOP = 64f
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
    return HomeUnits(if (tv) HomeFace.TV else HomeFace.HANDHELD, cols, unitFor(w, cols), HOME_GAP, start, end, f.w, f.h)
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
 * The tools strip's top: one unit over the tab row, lifted by the row's pull ([MENU_TAB_ROW_PULL]) so the strip sits as
 * far over the tab words as they sit over the screen's edge; with no tools, the body's end.
 */
internal fun homeStripTop(u: HomeUnits, hasTools: Boolean): Float = if (hasTools) u.h - MENU_TAB_ROW_PULL.value - u.unit else u.h

/** The bottom of the grid's visible room: [HOME_STRIP_MARGIN] over the strip. */
internal fun homeViewBottom(u: HomeUnits, hasTools: Boolean): Float = if (hasTools) homeStripTop(u, true) - HOME_STRIP_MARGIN else u.h

/** The tools strip's places on a handheld: a unit square under each column. */
internal fun homeToolsFit(u: HomeUnits): Int = u.cols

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

/** The tablet dock's top: its squares on the tab row, lifted as the handheld's strip is ([homeStripTop]). */
internal fun homeDockTop(u: HomeUnits): Float = u.h - MENU_TAB_ROW_PULL.value - HOME_DOCK_SQUARE
