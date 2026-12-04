package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.LocalCalendar
import kotlin.math.max
import kotlin.math.min

/**
 * The play time of each local day from [monthStart] up to the day holding [now], from the sessions' [slices] (start
 * until end). A slice across midnight counts on both days, split at the calendar's midnight (DST-safe).
 */
internal fun homeMonthDays(slices: List<LongRange>, monthStart: Long, now: Long, calendar: LocalCalendar): List<Long> {
    val starts = ArrayList<Long>()
    var d = monthStart
    while (d <= now) { starts += d; d = calendar.dayStart(d, 1) }
    val ends = starts.drop(1) + d
    return starts.indices.map { i ->
        slices.sumOf { s -> max(0L, min(s.last + 1, ends[i]) - max(s.first, starts[i])) }
    }
}

/** How many days the month starting at [monthStart] has. */
internal fun homeMonthLength(monthStart: Long, calendar: LocalCalendar): Int {
    var n = 0
    var d = monthStart
    while (calendar.monthStart(d) == monthStart) { n++; d = calendar.dayStart(d, 1) }
    return n
}

/** One square of This month's day grid: its ink [level] (alpha), and whether it is [today] or a day still to come. */
internal data class HomeMonthCell(val level: Float, val today: Boolean, val future: Boolean)

private const val CELL_MIN = 0.16f      // the least-played day still reads as played, over a day not played
private const val CELL_MAX = 0.34f      // the longest day of the month
private const val CELL_TODAY = 0.5f
private const val CELL_FUTURE = 0.07f   // days to come: there, under a day not played

/**
 * This month's day grid for [days] ([homeMonthDays], the last one today) in a month of [monthDays]: a played day's
 * level by its share of the month's longest day, from [CELL_MIN] to [CELL_MAX]; today and the days to come stand out.
 */
internal fun homeMonthCells(days: List<Long>, monthDays: Int): List<HomeMonthCell> {
    val longest = days.maxOrNull()?.takeIf { it > 0L } ?: 1L
    return (0 until max(monthDays, days.size)).map { i ->
        when {
            i >= days.size -> HomeMonthCell(CELL_FUTURE, today = false, future = true)
            i == days.lastIndex -> HomeMonthCell(CELL_TODAY, today = true, future = false)
            days[i] <= 0L -> HomeMonthCell(0f, today = false, future = false)
            else -> HomeMonthCell(CELL_MIN + (CELL_MAX - CELL_MIN) * days[i] / longest, today = false, future = false)
        }
    }
}
