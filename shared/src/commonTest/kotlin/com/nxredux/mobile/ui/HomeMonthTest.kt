package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.FixedOffsetCalendar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeMonthTest {
    private val cal = FixedOffsetCalendar()
    private val day = 86_400_000L
    private val min = 60_000L
    private val march1 = 1_772_323_200_000L   // 2026-03-01 00:00 UTC

    @Test fun sliceAcrossMidnightSplits() {
        val start = march1 + day - 30 * min
        val days = homeMonthDays(listOf(start until start + 75 * min), march1, march1 + 2 * day + 1, cal)
        assertEquals(listOf(30 * min, 45 * min, 0L), days)
    }
    @Test fun emptyMonthIsAllZero() {
        assertEquals(listOf(0L, 0L, 0L), homeMonthDays(emptyList(), march1, march1 + 2 * day + 5, cal))
    }
    @Test fun monthLengthCountsTheDays() {
        assertEquals(31, homeMonthLength(march1, cal))
        assertEquals(28, homeMonthLength(march1 - 28 * day, cal))   // February 2026
    }
    @Test fun cellsMarkTodayAndFuture() {
        val cells = homeMonthCells(List(19) { 0L }, 31)
        assertEquals(31, cells.size)
        assertTrue(cells[18].today)
        assertTrue((0..17).none { cells[it].today || cells[it].future })
        assertTrue((19..30).all { cells[it].future })
    }
    @Test fun levelsScaleToLongestDay() {
        val cells = homeMonthCells(listOf(0L, 10 * min, 100 * min, 40 * min, 0L), 30)
        assertEquals(0f, cells[0].level)
        assertEquals(0.34f, cells[2].level, 1e-4f)
        assertTrue(cells[1].level >= 0.16f && cells[1].level < cells[3].level)
    }

    // The empty grid reads: a day to come is there, a day not played a little more, the least-played day more again.
    @Test fun theDaysReadInOrder() {
        val cells = homeMonthCells(listOf(0L, 1L, 100 * min), 31)
        val future = cells[5].level
        assertTrue(future >= 0.07f, "$future")
        assertTrue(future < com.nxredux.mobile.ui.nx.MONTH_IDLE && com.nxredux.mobile.ui.nx.MONTH_IDLE < cells[1].level)
        assertTrue(com.nxredux.mobile.ui.nx.MONTH_IDLE >= 0.1f)
    }
}
