package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.components.HOME_RING_OUT
import com.nxredux.mobile.ui.components.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.components.NX_SCROLL_FADE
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
    val twoLineName: Boolean = false,   // the name over its facts line, a taller name line ([homeDetailsHeight])
    val smallFacts: Boolean = false,   // a small screen: that facts line at the role's small step ([nxSelectionBlockFacts])
    val nameLine: Boolean = true,   // a grid's name line at all: none on two screens ([homeDetailsHeight] 0)
    val topRow: Boolean = true,   // the top row at all: dropped, the content starts near the screen's top ([homeUntitledTop])
    val row: Float = MENU_TAB_ROW_HEIGHT.value,   // the top and bottom rows' height ([com.nxredux.mobile.ui.menuBarHeight])
    val fontScale: Float = 1f,   // the text's font scale: a larger one makes the two-line name line taller ([homeDetailsHeight])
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

/** The room between the name's line and the grid: the selection ring's reach and more. */
private const val HOME_NAME_GAP = 10f

/** How far a tabbed page's body starts down the page: the top row's room ([HomeUnits.row]), none with the row dropped. */
internal fun homeTopRowRoom(u: HomeUnits): Float = if (u.topRow) u.row else 0f

/** The name's line's top in a tabbed page's body (which starts [homeTopRowRoom] down): right under the top row. */
internal fun homeDetailsTop(u: HomeUnits): Float = homeUntitledTop(u) - homeTopRowRoom(u)

/** The name line's height; with [HomeUnits.twoLineName] the facts line under the name too, as tall as a larger font draws both. */
internal fun homeDetailsHeight(u: HomeUnits): Float = when {
    !u.nameLine -> 0f   // two screens: no name line, the grid right under the top row
    u.twoLineName -> homeNamePad(u).let { pad -> (HOME_NAME_H + (if (u.smallFacts) HOME_FACTS_H_SMALL else HOME_FACTS_H) - pad) * max(1f, u.fontScale) + pad }
    else -> HOME_NAME_H
}
private const val HOME_NAME_H = 24f
/**
 * The facts line under the name in a two-line block: a 13 sp line's row (about 17.2) and what the name's row takes
 * past the 20 it has of [HOME_NAME_H], the rest being [HOME_NAME_PAD] (about 1.7: [HomeNameText]'s row is a 16 sp
 * line's, about 21.7), each rounded up, so the facts line and the tails of its letters are drawn whole.
 */
private const val HOME_FACTS_H = 20f
/** The same on a small screen, whose facts line is the role's small step (12 sp on 16). */
private const val HOME_FACTS_H_SMALL = 16f
/** Under the name, inside its line: the name sits nearer the tabs than the grid. */
private const val HOME_NAME_PAD = 4f
/** The same under a small screen's two lines, which need 37.6 of their 40. */
private const val HOME_NAME_PAD_SMALL = 2f

/** The room under the text in [u]'s name line. */
internal fun homeNamePad(u: HomeUnits): Float = if (u.twoLineName && u.smallFacts) HOME_NAME_PAD_SMALL else HOME_NAME_PAD

/** The foot of the name's line in [u]'s body. */
private fun homeNameFoot(u: HomeUnits): Float = homeDetailsTop(u) + homeDetailsHeight(u)

/** The first grid row's top: [HOME_NAME_GAP] under the name's line, room for the selection ring. */
internal fun homeGridTop(u: HomeUnits): Float = homeNameFoot(u) + HOME_NAME_GAP

/**
 * Where a tabbed page's top fade's ground starts in its body ([HomeTopFade]'s top): on the top row's foot, or with the
 * row dropped at the body's top, so nothing shows unfaded between the screen's edge and the fade.
 */
internal fun homeTopFadeTop(u: HomeUnits): Float = if (u.topRow) homeDetailsTop(u) else 0f

/** Where a grid's clip starts in a tabbed page's body: the screen's top, so rows run on under the top row as under the bottom row. */
internal fun homeGridClipTop(u: HomeUnits): Float = if (u.topRow) -u.row else 0f

/**
 * List and Minimal Home's first row's top from the page's top: right under the top row, with no name line; with the
 * row dropped, [HOME_EMPTY_ROW_EDGE] under the screen's edge, as the content ends over a dropped bottom row.
 */
internal fun homeUntitledTop(u: HomeUnits): Float = if (u.topRow) u.edge + u.row else HOME_EMPTY_ROW_EDGE

/** Solid black between the bottom fade and the tools strip. */
internal const val HOME_STRIP_MARGIN = 8f
/** The standard scroll fade ([NX_SCROLL_FADE]). */
internal val HOME_FADE: Float = NX_SCROLL_FADE.value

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
    val units = HomeUnits(if (tv) HomeFace.TV else HomeFace.HANDHELD, cols, unitFor(w, cols), HOME_GAP, start, end, f.w, f.h, f.edge, f.hints, twoLineName = f.twoLineName && !tv, smallFacts = f.smallFacts, nameLine = f.nameLine, topRow = f.topRow, row = f.row, fontScale = f.fontScale)
    // Landscape games: the game lists' landscape grid on Home's width, so whole two-square tiles fill each row.
    // A tablet keeps its twelve columns: a landscape game takes four of them ([homeItemUnits]).
    return when {
        f.landscape && !tv -> gamesGridUnits(units, GridArt.LANDSCAPE).copy(landscape = true)
        f.landscape -> units.copy(landscape = true)
        else -> units
    }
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

/** A pinned tool's square on the bottom row at most, dp ([homeBarSquare]). */
internal const val HOME_BAR_SQUARE = 32f
internal const val HOME_BAR_GAP = 8f

/**
 * The bottom row's room kept for the hints at its right, so the tools never push them however wide they draw: two
 * hints sideways, one on a page taller than wide ([HOME_BAR_HINTS_ROOM_UPRIGHT]).
 */
internal const val HOME_BAR_HINTS_ROOM = 200f
internal const val HOME_BAR_HINTS_ROOM_UPRIGHT = 110f

/**
 * The tools' square on [u]'s bottom row: [HOME_BAR_SQUARE], smaller in a lower row ([HomeUnits.row]), so its selection
 * ring ([HOME_RING_OUT] outside it) stays inside the row it is centred in, clear of the screen's frame.
 */
internal fun homeBarSquare(u: HomeUnits): Float = min(HOME_BAR_SQUARE, u.row - 2 * HOME_RING_OUT - 1f)

/** The left edge of the [k]th tool on [u]'s bottom row, from the page inset. */
internal fun homeBarX(u: HomeUnits, k: Int): Float = u.insetStart + k * (homeBarSquare(u) + HOME_BAR_GAP)

/** The tools' top: centred in the bottom row, the last [HomeUnits.row] of Home's page; with no tools, the page's end. */
internal fun homeStripTop(u: HomeUnits, hasTools: Boolean): Float =
    if (hasTools) u.h - u.edge - u.row / 2 - homeBarSquare(u) / 2 else u.h

/**
 * The bottom of the content's visible room: the bottom row's top, so its fade ends clear of the tools centred in it.
 * An empty row (no tools, no hints) is dropped: the content ends [HOME_EMPTY_ROW_EDGE] above the screen's bottom.
 */
internal fun homeViewBottom(u: HomeUnits, hasTools: Boolean): Float =
    if (!hasTools && !u.hints) u.h - HOME_EMPTY_ROW_EDGE else u.h - u.edge - u.row

/** Under the content with the bottom row dropped, dp: past the fade it looks as far off as the top row's words. */
internal const val HOME_EMPTY_ROW_EDGE = 12f

/** A handheld grid on [u], its visible room ending at [viewBottom]. */
internal fun homeHandheldGeometry(u: HomeUnits, viewBottom: Float): HomeGridGeometry =
    HomeGridGeometry(homeGridTop(u), homeNameFoot(u), viewBottom)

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

/**
 * The tablet dock's top: a band right over the bottom row's hints; with none ([HomeUnits.hints] off, a touch-only screen)
 * the row is dropped and the dock sits [HOME_EMPTY_ROW_EDGE] and its ring's room over the body's foot.
 */
internal fun homeDockTop(u: HomeUnits): Float =
    // With none, the selection ring's reach ([HOME_RING_OUT]) and a little air, so it clears the screen's frame.
    u.h - (if (u.hints) u.row else HOME_EMPTY_ROW_EDGE + HOME_RING_OUT + HOME_DOCK_RING_AIR) - HOME_DOCK_SQUARE

/** Between a selected dock item's ring and the screen's frame, dp. */
private const val HOME_DOCK_RING_AIR = 3f
