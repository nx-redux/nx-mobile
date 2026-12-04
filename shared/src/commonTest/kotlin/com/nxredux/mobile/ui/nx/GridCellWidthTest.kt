package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals

/** The width a grid cell is laid out at, which is also the size its tile is told. */
class GridCellWidthTest {
    @Test fun everyCellTakesTheTilesWidthWhenTheRowHoldsThem() {
        // three 101 px tiles and two 10 px gaps: 323 px
        assertEquals(listOf(101, 101, 101), (0 until 3).map { gridCellWidthPx(it, tilePx = 101, gapPx = 10, rowPx = 323) })
        assertEquals(listOf(101, 101, 101), (0 until 3).map { gridCellWidthPx(it, tilePx = 101, gapPx = 10, rowPx = 330) })
    }

    @Test fun theLastCellTakesWhatIsLeftWhenTheRoundedCellsOverrunTheRow() {
        assertEquals(listOf(101, 101, 100), (0 until 3).map { gridCellWidthPx(it, tilePx = 101, gapPx = 10, rowPx = 322) })
        assertEquals(listOf(101, 101, 99), (0 until 3).map { gridCellWidthPx(it, tilePx = 101, gapPx = 10, rowPx = 321) })
    }

    @Test fun aCellPastTheRowsEndHasNoWidth() {
        assertEquals(0, gridCellWidthPx(3, tilePx = 101, gapPx = 10, rowPx = 322))
    }
}
