package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.GameTimeFormat

/**
 * Home's stats strip under the tab row: the calendar month's [played] time and [achievements] unlocked (null signed
 * out: left off). Before the first computation every value is "…", so nothing moves when the values arrive.
 */
data class HomeStrip(val played: String, val playedDim: Boolean, val achievements: String?)

/** The strip for [stats]. Nothing played this month: a grey "No play yet", 0 achievements. */
internal fun homeStrip(stats: HomeStats): HomeStrip {
    if (!stats.computed) return HomeStrip(STAT_PENDING, false, STAT_PENDING.takeIf { stats.signedIn })
    val ach = if (stats.signedIn) (stats.unlocks ?: 0).toString() else null
    val played = stats.playedMs ?: 0L
    if (played <= 0L) return HomeStrip(NO_PLAY_YET, true, ach)
    return HomeStrip(GameTimeFormat.duration(played), false, ach)
}

/** This month's achievements as the card and the dock chip say them; none while nothing was played, none signed out. */
internal fun homeMonthAchievements(strip: HomeStrip): String? = strip.achievements?.takeUnless { strip.playedDim }?.let { "$it achievements" }
