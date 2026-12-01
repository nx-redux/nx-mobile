package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals

/** The slide panel's width: its share of the page, at least 360 dp, at most 80% of the page. */
class SlidePanelWidthTest {
    private fun width(w: Float, portrait: Boolean) = slidePanelWidthDp(w, if (portrait) 0.6f else 0.45f)

    @Test fun aPhonePortraitIsCappedAtEightyPercent() = assertEquals(314.4f, width(393f, true), 0.01f)   // 60% = 236 -> min 360 -> cap
    @Test fun theFoldCoverGlassIsCappedAtEightyPercent() = assertEquals(352f, width(440f, false), 0.01f)   // 45% = 198 -> min 360 -> cap
    @Test fun aSmallLandscapeScreenIsRaisedToTheMinimum() = assertEquals(360f, width(640f, false), 0.01f)   // 45% = 288
    @Test fun aWideLandscapeScreenKeepsItsShare() = assertEquals(405f, width(900f, false), 0.01f)
    @Test fun aTabletPortraitKeepsItsShare() = assertEquals(480f, width(800f, true), 0.01f)
    @Test fun aVeryNarrowAreaIsEightyPercentOfIt() = assertEquals(240f, width(300f, true), 0.01f)
    @Test fun atTheBoundaries() {
        assertEquals(360f, width(450f, true), 0.01f)         // 80% of 450 is exactly the minimum
        assertEquals(360f, width(360f / 0.45f, false), 0.01f) // the share reaches the minimum
        assertEquals(360f, width(360f / 0.6f, true), 0.01f)
    }
}
