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

    @Test fun cappedTilesKeepHalfTheBandsSpareRoomUnderThem() {
        assertEquals(15, gridBandSlackPx(band = 630, bandRows = 3, pitchPx = 200))
        assertEquals(0, gridBandSlackPx(band = 600, bandRows = 3, pitchPx = 200))
        assertEquals(0, gridBandSlackPx(band = 590, bandRows = 3, pitchPx = 200))
    }

    @Test fun underAHeaderTheFirstRowStartsOnHomesLine() {
        assertEquals(12f, gridTopGap(header = HOME_DETAILS_H, tools = false))   // the details' line, then Home's gap
        assertEquals(0f, gridTopGap(header = 96f, tools = false))
        assertEquals(0f, gridTopGap(header = HOME_DETAILS_H, tools = true))
        assertEquals(null, gridTopGap(header = null, tools = false))
    }
}
