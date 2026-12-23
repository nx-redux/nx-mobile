package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.ui.TOOLS_TAB_TILE
import com.nxredux.mobile.ui.components.HOME_RING_OUT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GamesGridTest {
    private val g = HomeGridGeometry(top = 84f, viewTop = 64f, viewBottom = 436f)

    @Test fun onlyTheRowsInViewAndOneEitherSideAreDrawn() {
        assertEquals(0..3, gamesGridRowsShown(0f, 100, g, tileH = 128f, pitch = 140f))
        assertEquals(5..10, gamesGridRowsShown(1000f, 100, g, tileH = 128f, pitch = 140f))
        assertEquals(5..7, gamesGridRowsShown(1000f, 8, g, tileH = 128f, pitch = 140f))
        assertEquals(IntRange.EMPTY, gamesGridRowsShown(0f, 0, g, tileH = 128f, pitch = 140f))
    }

    @Test fun tileWidthsAndColumnsByArtType() {
        assertEquals(4, gamesGridColumns(8, GridArt.SQUARE))
        assertEquals(2, gamesGridColumns(8, GridArt.LANDSCAPE))
        assertEquals(2 to 1, gamesGridColumns(4, GridArt.SQUARE) to gamesGridColumns(4, GridArt.LANDSCAPE))
        val nova = homeUnits(HomeFrame(640f, 436f, false, insetStart = 38f, insetEnd = 38f))
        assertEquals(2 * nova.span(2) + nova.gap, nova.span(gamesGridTileUnits(GridArt.LANDSCAPE)), 0.01f)
        assertEquals(nova.span(2), nova.span(gamesGridTileUnits(GridArt.SQUARE)), 0.01f)
    }

    @Test fun landscapeGridRescalesToFillWidthWithAtLeastTwoColumns() {
        fun home(w: Float, h: Float, portrait: Boolean, inset: Float? = null) =
            homeUnits(HomeFrame(w, h, portrait, insetStart = inset, insetEnd = inset))
        // Narrow screens (portrait phones, Pocket) rescale to at least 2 landscape columns across the same width.
        for (u in listOf(home(411f, 780f, true), home(393f, 700f, true), home(480f, 316f, false, 30f))) {
            assertEquals(1, gamesGridColumns(u.cols, GridArt.LANDSCAPE))
            val g = gamesGridUnits(u, GridArt.LANDSCAPE)
            assertEquals(2, gamesGridColumns(g.cols, GridArt.LANDSCAPE))
            assertEquals(u.span(u.cols), g.span(g.cols), 0.01f)
            assertEquals(u.gap, g.gap)
            val tileW = g.span(gamesGridTileUnits(GridArt.LANDSCAPE))
            assertEquals(2 * g.span(2) + g.gap, tileW, 0.01f)
            assertTrue(tileW < u.span(4))
            assertEquals(u, gamesGridUnits(u, GridArt.SQUARE))
        }
        // Landscape phone (10 units) rescales to 3 whole landscape tiles ending flush on the grid edge.
        val phone = home(844f, 346f, false, 38f)
        val phoneLand = gamesGridUnits(phone, GridArt.LANDSCAPE)
        assertEquals(5 to 3, gamesGridColumns(phone.cols, GridArt.SQUARE) to gamesGridColumns(phoneLand.cols, GridArt.LANDSCAPE))
        assertEquals(phone.span(phone.cols), phoneLand.span(phoneLand.cols), 0.01f)
        assertEquals(phone.gap, phoneLand.gap)
        // Nova (8 units) and tablet (12 units) divide cleanly into 4-unit tiles and keep Home's units unchanged.
        for ((w, h, expectedCols) in listOf(Triple(640f, 436f, 4 to 2), Triple(1316f, 779f, 6 to 3))) {
            val u = home(w, h, false, 38f)
            assertEquals(u, gamesGridUnits(u, GridArt.LANDSCAPE))
            assertEquals(expectedCols, gamesGridColumns(u.cols, GridArt.SQUARE) to gamesGridColumns(u.cols, GridArt.LANDSCAPE))
        }
    }

    @Test fun a_row_under_the_bottom_fade_is_not_counted() {
        assertEquals(2, toolsRowsFit(223f, TOOLS_TAB_TILE))
        assertEquals(4, toolsColumns(8, maxColumns = 5, rowsFit = toolsRowsFit(223f, TOOLS_TAB_TILE)))
        assertEquals(3, toolsRowsFit(223f + HOME_FADE + HOME_RING_OUT, TOOLS_TAB_TILE))
    }
}
