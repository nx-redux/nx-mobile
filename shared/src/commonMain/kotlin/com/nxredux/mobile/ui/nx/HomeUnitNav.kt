package com.nxredux.mobile.ui.nx

import kotlin.math.abs
import kotlin.math.max

/**
 * Home's grid and tools strip for the d-pad: the grid's [cells] (their index is the row's, packed by [homePack]) with
 * their [centres] (x, dp), and the strip's row indices [strip] with their centres [stripX], in strip order.
 */
data class HomeNavShape(val cells: List<HomeCell>, val centres: List<Float>, val strip: List<Int>, val stripX: List<Float>)

/** The shape for grid items [widths] units wide (rows 0 until widths.size) and the [strip]'s rows, on [u]. */
internal fun homeNavShape(widths: List<Int>, strip: List<Int>, u: HomeUnits): HomeNavShape {
    val cells = homePack(widths, u.cols)
    return HomeNavShape(cells, cells.map { u.x(it.col) + u.span(it.units) / 2 }, strip, strip.indices.map { homeBarX(u, it) + homeBarSquare(u) / 2 })
}

/** How far a selected tile's ring reaches outside it (3 dp black and 2 dp accent). */
internal const val HOME_RING_OUT = 5f

/** What a d-pad press does on Home. */
sealed interface HomeMove {
    data class To(val index: Int) : HomeMove
    data class SwitchTab(val step: Int) : HomeMove
    data object Stay : HomeMove
}

/**
 * The d-pad on the Calm grid. LEFT / RIGHT walk a grid row or the strip, and past either end switch tab. UP / DOWN go to
 * the next grid row's item nearest in x (a tie to the left one). The strip sits under the last row and wraps: UP from
 * the first row and DOWN from the last reach it, DOWN from it returns to the first row and UP to the last. With no
 * strip (no pinned tools) the grid wraps on itself: UP from the first row to the last, DOWN from the last to the first.
 */
internal fun homeGridStep(index: Int, shape: HomeNavShape, button: NxButton): HomeMove {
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
        val x = shape.stripX[slot]
        return when (button) {
            NxButton.LEFT -> if (slot > 0) HomeMove.To(shape.strip[slot - 1]) else HomeMove.SwitchTab(-1)
            NxButton.RIGHT -> if (slot < shape.strip.lastIndex) HomeMove.To(shape.strip[slot + 1]) else HomeMove.SwitchTab(1)
            NxButton.UP -> inRow(lastRow, x)
            NxButton.DOWN -> inRow(0, x)
            else -> HomeMove.Stay
        }
    }
    val c = cell!!
    val x = shape.centres[shape.cells.indexOf(c)]
    val row = shape.cells.filter { it.row == c.row }
    return when (button) {
        NxButton.LEFT -> row.lastOrNull { it.col < c.col }?.let { HomeMove.To(it.index) } ?: HomeMove.SwitchTab(-1)
        NxButton.RIGHT -> row.firstOrNull { it.col > c.col }?.let { HomeMove.To(it.index) } ?: HomeMove.SwitchTab(1)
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
private const val HOME_TV_DOCK_ROOM = HOME_STRIP_MARGIN + HOME_FADE

/** [u]'s grid geometry: the handheld's under the top block, the tablet's under the details area and over the dock. */
internal fun homeGridGeometry(u: HomeUnits, hasTools: Boolean): HomeGridGeometry = when (u.face) {
    HomeFace.HANDHELD -> homeHandheldGeometry(u, homeViewBottom(u, hasTools))
    HomeFace.TV -> homeTvGridTop(u).let { top -> HomeGridGeometry(top, top - (HOME_TV_GRID_TOP - HOME_TV_VIEW_TOP), homeDockTop(u) - HOME_TV_DOCK_ROOM) }
}

/** A tablet tab's or game list's grid: under the details area as Home's, its room to the content area's end (no dock). */
internal fun homeTvListGeometry(u: HomeUnits): HomeGridGeometry =
    homeTvGridTop(u).let { top -> HomeGridGeometry(top, top - (HOME_TV_GRID_TOP - HOME_TV_VIEW_TOP), homeViewBottom(u, hasTools = false)) }

/**
 * How far the grid is scrolled up with grid [row] selected (null: the strip), in [rows] rows on [u]: the first row rests
 * at the top; any later one is centred in the visible room ([homeGridGeometry]), never past where the last row, its
 * ring too, ends clear of the bottom fade.
 */
internal fun homeGridScroll(row: Int?, rows: Int, u: HomeUnits, hasTools: Boolean): Float = homeGridScroll(row, rows, u, homeGridGeometry(u, hasTools))

/** [homeGridScroll] for a grid placed at [g]. */
internal fun homeGridScroll(row: Int?, rows: Int, u: HomeUnits, g: HomeGridGeometry): Float {
    if (row == null || row <= 0) return 0f
    val tile = u.span(2)
    val target = g.viewTop + (g.viewBottom - g.viewTop - tile) / 2
    return (g.top + row * (tile + u.gap) - target).coerceIn(0f, homeGridScrollEnd(rows, u, g))
}

/** The farthest the grid of [rows] scrolls on [u]: its last row, the ring too, clear of the bottom fade. */
internal fun homeGridScrollEnd(rows: Int, u: HomeUnits, hasTools: Boolean): Float = homeGridScrollEnd(rows, u, homeGridGeometry(u, hasTools))

/** [homeGridScrollEnd] for a grid placed at [g]. */
internal fun homeGridScrollEnd(rows: Int, u: HomeUnits, g: HomeGridGeometry): Float =
    max(0f, g.top + rows * (u.span(2) + u.gap) - u.gap - (g.viewBottom - HOME_FADE - HOME_RING_OUT))
