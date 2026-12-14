package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.ui.TOOLS_TAB_TILE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GamesGridTest {
    // A grid on Home's handheld geometry: 128 dp tiles, 140 dp apart, the view's bottom at 436.
    private val g = HomeGridGeometry(top = 84f, viewTop = 64f, viewBottom = 436f)

    // Only the rows on screen and one either side are drawn, so a library of thousands draws a handful of tiles.
    @Test fun onlyTheRowsInViewAndOneEitherSideAreDrawn() {
        assertEquals(0..3, gamesGridRowsShown(0f, 100, g, tileH = 128f, pitch = 140f))
        assertEquals(5..10, gamesGridRowsShown(1000f, 100, g, tileH = 128f, pitch = 140f))
        assertEquals(5..7, gamesGridRowsShown(1000f, 8, g, tileH = 128f, pitch = 140f))
        assertEquals(IntRange.EMPTY, gamesGridRowsShown(0f, 0, g, tileH = 128f, pitch = 140f))
    }

    // Every game is 2 × 2 units: the columns the d-pad steps by are half the units.
    @Test fun aGameTakesTwoUnits() {
        assertEquals(homePack(List(7) { 2 }, 8), (0 until 7).map { gamesGridCell(it, cols = 8) })
        assertEquals(4, gamesGridColumns(8))
    }

    // A landscape tile is two square tiles and the gap between them wide, as tall: half the games across.
    @Test fun aLandscapeGameTakesFourUnits() {
        assertEquals(homePack(List(5) { 4 }, 8), (0 until 5).map { gamesGridCell(it, cols = 8, art = GridArt.LANDSCAPE) })
        assertEquals(2, gamesGridColumns(8, GridArt.LANDSCAPE))
        assertEquals(4, gamesGridColumns(8, GridArt.SQUARE))
        val nova = homeUnits(HomeFrame(640f, 436f, false, insetStart = 38f, insetEnd = 38f))
        assertEquals(2 * nova.span(2) + nova.gap, nova.span(gamesGridTileUnits(GridArt.LANDSCAPE)), 0.01f)
        assertEquals(nova.span(2), nova.span(gamesGridTileUnits(GridArt.SQUARE)), 0.01f)
    }

    // The columns a Grid gets: the Nova's 4 square become 2 landscape; a phone's 5 become 3 smaller ones; a tablet's 6 become 3.
    @Test fun landscapeColumnsOnTheTestDevices() {
        fun cols(w: Float, h: Float, inset: Float, art: GridArt) =
            gamesGridColumns(gamesGridUnits(homeUnits(HomeFrame(w, h, false, insetStart = inset, insetEnd = inset)), art).cols, art)
        assertEquals(4 to 2, cols(640f, 436f, 38f, GridArt.SQUARE) to cols(640f, 436f, 38f, GridArt.LANDSCAPE))   // Nova
        assertEquals(5 to 3, cols(844f, 346f, 38f, GridArt.SQUARE) to cols(844f, 346f, 38f, GridArt.LANDSCAPE))   // a phone, landscape
        assertEquals(6 to 3, cols(1316f, 779f, 38f, GridArt.SQUARE) to cols(1316f, 779f, 38f, GridArt.LANDSCAPE))   // a tablet
        // A Pocket's 3 squares become 2 smaller landscape tiles (the shipped Grid goes through gamesGridUnits).
        val pocket = homeUnits(HomeFrame(480f, 316f, false, insetStart = 30f, insetEnd = 30f))
        assertEquals(3 to 2, gamesGridColumns(pocket.cols, GridArt.SQUARE) to gamesGridColumns(gamesGridUnits(pocket, GridArt.LANDSCAPE).cols, GridArt.LANDSCAPE))
        assertEquals(2 to 1, gamesGridColumns(4, GridArt.SQUARE) to gamesGridColumns(4, GridArt.LANDSCAPE))   // the narrowest grid still fits one
    }

    // Landscape art is two games across at least: an upright phone's and a Pocket's grids (three squares across) take
    // smaller landscape tiles, the shape kept, the grid as wide; where whole landscape tiles fit, they keep Home's size.
    @Test fun aLandscapeGridIsTwoGamesAcrossAtLeast() {
        fun home(w: Float, h: Float, portrait: Boolean, inset: Float? = null) =
            homeUnits(HomeFrame(w, h, portrait, insetStart = inset, insetEnd = inset))
        for (u in listOf(home(411f, 780f, true), home(393f, 700f, true), home(480f, 316f, false, 30f))) {
            assertEquals(1, gamesGridColumns(u.cols, GridArt.LANDSCAPE))   // what Home's units would give
            val g = gamesGridUnits(u, GridArt.LANDSCAPE)
            assertEquals(2, gamesGridColumns(g.cols, GridArt.LANDSCAPE))
            assertEquals(u.span(u.cols), g.span(g.cols), 0.01f)   // the grid as wide
            assertEquals(u.gap, g.gap)
            val tileW = g.span(gamesGridTileUnits(GridArt.LANDSCAPE))
            val square = g.span(2)
            assertEquals(2 * square + g.gap, tileW, 0.01f)   // two squares and their gap wide, one square tall
            assertEquals(g.x(4) - g.x(0) - tileW, g.gap, 0.01f)   // the normal gap between the two
            assertTrue(tileW < u.span(4))   // smaller than Home's landscape tile there
            assertEquals(u, gamesGridUnits(u, GridArt.SQUARE))   // square art unchanged
        }
        fun cols(w: Float, h: Float, inset: Float) = home(w, h, false, inset).let { gamesGridColumns(gamesGridUnits(it, GridArt.LANDSCAPE).cols, GridArt.LANDSCAPE) }
        assertEquals(listOf(2, 3, 3), listOf(cols(640f, 436f, 38f), cols(844f, 346f, 38f), cols(1316f, 779f, 38f)))   // Nova, a phone, a tablet
        for ((w, h) in listOf(640f to 436f, 1316f to 779f)) {
            val u = home(w, h, false, 38f)
            assertEquals(u, gamesGridUnits(u, GridArt.LANDSCAPE))   // as before
        }
    }

    // Where Home's width is not whole landscape tiles (a landscape phone's 10 units), the next whole number of smaller
    // tiles fills it: the last tile ends at the grid's edge, the gap and the shape kept.
    @Test fun aLandscapeRowFillsTheWidth() {
        val u = homeUnits(HomeFrame(844f, 346f, false, insetStart = 38f, insetEnd = 38f))
        assertEquals(2, gamesGridColumns(u.cols, GridArt.LANDSCAPE))   // what Home's units would give, a blank edge
        val g = gamesGridUnits(u, GridArt.LANDSCAPE)
        val across = gamesGridColumns(g.cols, GridArt.LANDSCAPE)
        assertEquals(3, across)
        val tileW = g.span(gamesGridTileUnits(GridArt.LANDSCAPE))
        val last = gamesGridCell(across - 1, g.cols, GridArt.LANDSCAPE)
        assertEquals(u.x(u.cols - 1) + u.unit, g.x(last.col) + tileW, 0.01f)   // ends at the grid's edge
        assertEquals(2 * g.span(2) + g.gap, tileW, 0.01f)
        assertEquals(g.x(4) - g.x(0) - tileW, g.gap, 0.01f)
        assertEquals(u.gap, g.gap)
        assertEquals(0, gamesGridCell(across, g.cols, GridArt.LANDSCAPE).col)   // the next game starts the next row
        assertEquals(1, gamesGridCell(across, g.cols, GridArt.LANDSCAPE).row)
        assertEquals(u, gamesGridUnits(u, GridArt.SQUARE))
    }

    // nx_333 without hints: about 223 dp from the grid's top to the content's end. Three rows would fit
    // only with the last under the bottom fade, so two do, and eight tools take four columns.
    @Test fun a_row_under_the_bottom_fade_is_not_counted() {
        assertEquals(2, toolsRowsFit(223f, TOOLS_TAB_TILE))
        assertEquals(4, toolsColumns(8, maxColumns = 5, rowsFit = toolsRowsFit(223f, TOOLS_TAB_TILE)))
        assertEquals(3, toolsRowsFit(223f + HOME_FADE + HOME_RING_OUT, TOOLS_TAB_TILE))
    }
}
