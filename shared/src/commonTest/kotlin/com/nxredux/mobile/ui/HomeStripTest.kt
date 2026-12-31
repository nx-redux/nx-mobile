package com.nxredux.mobile.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomeStripTest {
    private val played = HomeStats(playedMs = 45_480_000L, unlocks = 2, signedIn = true, computed = true)

    @Test fun playedMonth() {
        val s = homeStrip(played)
        assertEquals(HomeStrip("12h 38m", false, "2"), s)
    }
    @Test fun signedOut() = assertNull(homeStrip(played.copy(signedIn = false, unlocks = null)).achievements)
    @Test fun nothingPlayed() {
        val s = homeStrip(HomeStats(0L, 0, signedIn = true, computed = true))
        assertEquals(HomeStrip(NO_PLAY_YET, true, "0"), s)
    }
    @Test fun pending() {
        val s = homeStrip(HomeStats(null, null, signedIn = true, computed = false))
        assertEquals(HomeStrip(STAT_PENDING, false, STAT_PENDING), s)
    }
    @Test fun pendingSignedOut() = assertNull(homeStrip(HomeStats(null, null, signedIn = false, computed = false)).achievements)
    // This month's achievements part: none while nothing was played (its "No play yet"), none signed out.
    @Test fun monthAchievementsOnlyWithPlay() {
        assertEquals("2 achievements", homeMonthAchievements(homeStrip(played)))
        assertNull(homeMonthAchievements(homeStrip(HomeStats(0L, 0, signedIn = true, computed = true))))
        assertNull(homeMonthAchievements(homeStrip(played.copy(signedIn = false, unlocks = null))))
    }
}
