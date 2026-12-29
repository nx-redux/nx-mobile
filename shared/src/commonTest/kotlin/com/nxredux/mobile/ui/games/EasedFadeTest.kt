package com.nxredux.mobile.ui.games

import com.nxredux.mobile.ui.components.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.components.NX_SWITCHER_BAR_ALPHA
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EasedFadeTest {
    private val edge = NX_SWITCHER_BAR_ALPHA

    @Test fun runsFromTheEdgeToNothing() {
        assertEquals(edge, easedFadeAlpha(edge, 0f, 2f))
        assertEquals(0f, easedFadeAlpha(edge, 1f, 2f))
        assertEquals(0f, easedFadeAlpha(edge, 1f, TOP_BAND_POWER))
        for (p in listOf(2f, TOP_BAND_POWER)) {
            val a = (0..100).map { easedFadeAlpha(edge, it / 100f, p) }
            assertTrue(a.zipWithNext().all { (x, y) -> y <= x }, "never darkens away from the edge")
        }
    }

    @Test fun tailEndsWithZeroSlope() {
        // The slope where the fade runs out is 0, so a bright picture shows no line there.
        for (p in listOf(2f, TOP_BAND_POWER)) {
            fun slope(h: Float) = (easedFadeAlpha(edge, 1f - h, p) - easedFadeAlpha(edge, 1f, p)) / h
            assertTrue(slope(0.01f) < 0.01f, "slope ${slope(0.01f)} at power $p")
            assertTrue(slope(0.001f) < slope(0.01f) / 10f, "the slope keeps falling to 0 at power $p")
            // And the last linear piece of the drawn gradient is nearly flat.
            val last = 1f / (EASE_STOPS - 1)
            val piece = (easedFadeAlpha(edge, 1f - last, p) - easedFadeAlpha(edge, 1f, p)) / last
            assertTrue(piece < 0.1f, "last piece $piece at power $p")
        }
    }

    @Test fun tabLabelsStayDark() {
        // The tab row's band: the labels' bottom (about 32 dp into the 44 dp row) keeps about 0.84.
        val labels = 32f / (MENU_TAB_ROW_HEIGHT.value + NX_TOP_BAND_REACH.value)
        assertTrue(easedFadeAlpha(edge, labels, TOP_BAND_POWER) >= 0.82f, "labels ${easedFadeAlpha(edge, labels, TOP_BAND_POWER)}")
    }

    @Test fun reachesFurtherThanBefore() {
        assertEquals(48f, NX_TOP_BAND_REACH.value)
        assertTrue(EASE_STOPS >= 16)
    }
}
