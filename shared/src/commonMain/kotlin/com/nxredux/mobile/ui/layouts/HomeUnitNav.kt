package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.components.HOME_RING_OUT
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.math.abs
import kotlin.math.max

/**
 * Home's grid and a tablet's dock for the d-pad: the grid's [cells] (their index is the card's, packed by [homePack])
 * with their [centres] (x, dp), and the dock's row indices [strip] with their centres [stripX], in dock order.
 */
data class HomeNavShape(val cells: List<HomeCell>, val centres: List<Float>, val strip: List<Int>, val stripX: List<Float>)

/** The shape for grid cards [widths] units wide and the dock's rows [strip] at [stripX], on [u]. */
internal fun homeNavShape(widths: List<Int>, u: HomeUnits, strip: List<Int> = emptyList(), stripX: List<Float> = emptyList()): HomeNavShape {
    val cells = homePack(widths, u.cols)
    return HomeNavShape(cells, cells.map { u.x(it.col) + u.span(it.units) / 2 }, strip, stripX)
}

/** What a d-pad press does on Home. */
sealed interface HomeMove {
    data class To(val index: Int) : HomeMove
    data object Stay : HomeMove
}

/**
 * The d-pad on Home's rows in the grid: inside the tools' group from square to square ([homeGroupStep]), elsewhere and
 * past the group's sides from card to card ([homeGridStep]), into the group at the square nearest ([HomeCards.enter]).
 */
internal fun homeGridRowStep(row: Int, cards: HomeCards, shape: HomeNavShape, button: NxButton): HomeMove {
    val slot = if (row in cards.group) row - cards.group.first else -1
    if (slot >= 0) homeGroupStep(slot, cards.tools, button)?.let { return HomeMove.To(cards.group.first + it) }
    if (row in shape.strip) return homeGridStep(row, shape, button)
    val card = cards.cardOf(row)
    // A square's own side of the group's middle, so leaving it up or down goes to the card nearest that side.
    val x = (shape.centres.getOrNull(card) ?: return HomeMove.Stay) + if (slot < 0) 0f else if (slot % 2 == 0) -1f else 1f
    val to = (homeGridStep(card, shape, button, x) as? HomeMove.To)?.index ?: return HomeMove.Stay
    if (to in shape.strip) return HomeMove.To(to)
    return HomeMove.To(cards.enter(to, button, right = x > shape.centres[to]))
}

/**
 * The d-pad on Home's grid cards, from [index] at [x] (its centre). LEFT / RIGHT walk a grid row or a tablet's dock and
 * stop at its ends. UP / DOWN go to the next grid row's card nearest in x (a tie to the left one). The dock sits under
 * the last row and wraps: UP from the first row and DOWN from the last reach it, DOWN from it returns to the first row
 * and UP to the last. With no dock the grid wraps on itself: UP from the first row to the last, DOWN from the last to
 * the first.
 */
internal fun homeGridStep(index: Int, shape: HomeNavShape, button: NxButton, x: Float = shape.centres.getOrElse(index) { 0f }): HomeMove {
    val slot = shape.strip.indexOf(index)
    val cell = shape.cells.firstOrNull { it.index == index }
    if (slot < 0 && cell == null) return HomeMove.Stay
    val lastRow = shape.cells.maxOfOrNull { it.row } ?: -1
    fun inRow(row: Int, x: Float): HomeMove {
        val best = shape.cells.filter { it.row == row }.minByOrNull { abs(shape.centres[shape.cells.indexOf(it)] - x) } ?: return HomeMove.Stay
        return HomeMove.To(best.index)
    }
    fun inStrip(x: Float): HomeMove =
        shape.stripX.indices.minByOrNull { abs(shape.stripX[it] - x) }?.let { HomeMove.To(shape.strip[it]) } ?: HomeMove.Stay
    if (slot >= 0) {
        val dockX = shape.stripX[slot]
        return when (button) {
            NxButton.LEFT -> if (slot > 0) HomeMove.To(shape.strip[slot - 1]) else HomeMove.Stay
            NxButton.RIGHT -> if (slot < shape.strip.lastIndex) HomeMove.To(shape.strip[slot + 1]) else HomeMove.Stay
            NxButton.UP -> inRow(lastRow, dockX)
            NxButton.DOWN -> inRow(0, dockX)
            else -> HomeMove.Stay
        }
    }
    val c = cell!!
    val row = shape.cells.filter { it.row == c.row }
    return when (button) {
        NxButton.LEFT -> row.lastOrNull { it.col < c.col }?.let { HomeMove.To(it.index) } ?: HomeMove.Stay
        NxButton.RIGHT -> row.firstOrNull { it.col > c.col }?.let { HomeMove.To(it.index) } ?: HomeMove.Stay
        NxButton.UP -> if (c.row > 0) inRow(c.row - 1, x) else if (shape.strip.isEmpty()) inRow(lastRow, x) else inStrip(x)
        NxButton.DOWN -> if (c.row < lastRow) inRow(c.row + 1, x) else if (shape.strip.isEmpty()) inRow(0, x) else inStrip(x)
        else -> HomeMove.Stay
    }
}

/** Where the grid sits on [u]: its first row's [top], and the visible room from [viewTop] to [viewBottom]. */
data class HomeGridGeometry(val top: Float, val viewTop: Float, val viewBottom: Float)

/** The tablet: the first row under the details area; the room ends the dock's margin and fade over the dock. */
internal const val HOME_TV_GRID_TOP = 300f
private const val HOME_TV_VIEW_TOP = 294f

/** A tablet this tall or taller ([HomeUnits.h], dp) keeps room for a longer synopsis in its details area. */
internal const val HOME_TV_TALL_H = 900f
/** The synopsis lines a tablet's details area keeps: more on a tall one. */
internal fun homeTvSynopsisLines(u: HomeUnits): Int = if (u.h >= HOME_TV_TALL_H) 5 else 3
/** A tablet's details area's height, the grid's top: taller by the extra synopsis lines on a tall one (20 dp each). */
internal fun homeTvGridTop(u: HomeUnits): Float = HOME_TV_GRID_TOP + (homeTvSynopsisLines(u) - 3) * 20f
private val HOME_TV_DOCK_ROOM = HOME_STRIP_MARGIN + HOME_FADE

/** [u]'s grid geometry: the handheld's under the top block, the tablet's under the details area and over the dock. */
internal fun homeGridGeometry(u: HomeUnits): HomeGridGeometry = when (u.face) {
    HomeFace.HANDHELD -> homeHandheldGeometry(u, homeViewBottom(u))
    HomeFace.TV -> homeTvGridTop(u).let { top -> HomeGridGeometry(top, top - (HOME_TV_GRID_TOP - HOME_TV_VIEW_TOP), homeDockTop(u) - HOME_TV_DOCK_ROOM) }
}

/** A tablet tab's or game list's grid: under the details area as Home's, its room to the content area's end (no dock). */
internal fun homeTvListGeometry(u: HomeUnits): HomeGridGeometry =
    homeTvGridTop(u).let { top -> HomeGridGeometry(top, top - (HOME_TV_GRID_TOP - HOME_TV_VIEW_TOP), homeViewBottom(u)) }

/**
 * How far the grid is scrolled up with grid [row] selected (null: the tablet's dock), in [rows] rows on [u] placed at [g]:
 * the first row rests at the top; any later one is centred in the visible room, clamped before the bottom fade.
 */
internal fun homeGridScroll(row: Int?, rows: Int, u: HomeUnits, g: HomeGridGeometry): Float {
    if (row == null || row <= 0) return 0f
    val tile = u.span(2)
    val target = g.viewTop + (g.viewBottom - g.viewTop - tile) / 2
    return (g.top + row * (tile + u.gap) - target).coerceIn(0f, homeGridScrollEnd(rows, u, g))
}

internal fun homeGridScrollEnd(rows: Int, u: HomeUnits, g: HomeGridGeometry): Float =
    max(0f, g.top + rows * (u.span(2) + u.gap) - u.gap - (g.viewBottom - HOME_FADE - HOME_RING_OUT))
