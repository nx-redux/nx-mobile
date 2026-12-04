package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals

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
}
