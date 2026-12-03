package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals

class HomeCarouselNavTest {
    // cards 0..2 (Continue, 2 pins)
    @Test fun left_right_step_and_switch_tab_past_the_ends() {
        assertEquals(HomeCarouselMove.To(1), homeCarouselStep(0, 3, NxButton.RIGHT))
        assertEquals(HomeCarouselMove.To(1), homeCarouselStep(2, 3, NxButton.LEFT))
        assertEquals(HomeCarouselMove.SwitchTab(-1), homeCarouselStep(0, 3, NxButton.LEFT))
        assertEquals(HomeCarouselMove.SwitchTab(1), homeCarouselStep(2, 3, NxButton.RIGHT))
    }
    // No tools: UP and DOWN have nowhere to go.
    @Test fun noStripUpStays() {
        assertEquals(HomeCarouselMove.Stay, homeCarouselStep(1, 3, NxButton.UP))
        assertEquals(HomeCarouselMove.Stay, homeCarouselStep(1, 3, NxButton.DOWN))
    }
    // The strip is 3..7 (five squares, centred under the card): UP or DOWN reaches its middle one.
    @Test fun upGoesToStripCentreSlot() {
        assertEquals(HomeCarouselMove.To(5), homeCarouselStep(1, 3, NxButton.UP, strip = 3..7))
        assertEquals(HomeCarouselMove.To(5), homeCarouselStep(1, 3, NxButton.DOWN, strip = 3..7))
        assertEquals(HomeCarouselMove.To(4), homeCarouselStep(1, 3, NxButton.UP, strip = 3..6))   // even: the left of the two
    }
    // In the strip: LEFT / RIGHT walk it and switch tab past its ends; UP or DOWN return to the card it was left from.
    @Test fun downFromStripReturnsToCard() {
        assertEquals(HomeCarouselMove.To(2), homeCarouselStep(5, 3, NxButton.DOWN, strip = 3..7, back = 2))
        assertEquals(HomeCarouselMove.To(2), homeCarouselStep(5, 3, NxButton.UP, strip = 3..7, back = 2))
        assertEquals(HomeCarouselMove.To(6), homeCarouselStep(5, 3, NxButton.RIGHT, strip = 3..7, back = 2))
        assertEquals(HomeCarouselMove.SwitchTab(1), homeCarouselStep(7, 3, NxButton.RIGHT, strip = 3..7, back = 2))
        assertEquals(HomeCarouselMove.SwitchTab(-1), homeCarouselStep(3, 3, NxButton.LEFT, strip = 3..7, back = 2))
    }
    // The selected card: 212 dp, 300 on a tablet, less on a short screen; its neighbours 76% of it.
    @Test fun cardSizes() {
        assertEquals(212f, homeCarouselCard(roomH = 300f, tv = false))
        assertEquals(300f, homeCarouselCard(roomH = 500f, tv = true))
        assertEquals(184f, homeCarouselCard(roomH = 200f, tv = false))
        assertEquals(0.76f, HOME_CAROUSEL_SIDE)
    }
    // The cards drawn: those within half the screen (plus one) of the shown position, at a side card's pitch.
    @Test fun windowCoversTheScreen() {
        assertEquals(0..5, homeCarouselWindow(pos = 2f, count = 20, width = 640f, side = 161f))
        assertEquals(0..2, homeCarouselWindow(pos = 0f, count = 3, width = 640f, side = 161f))
        assertEquals(7..13, homeCarouselWindow(pos = 10.5f, count = 20, width = 640f, side = 161f))
    }
    // A throw settles on the nearest card where it would come to rest, within the row.
    @Test fun aThrowSettlesOnTheCardItLandsOn() {
        assertEquals(3, homeCarouselSettle(pos = 2.4f, throwCards = 0.4f, count = 10))   // 2.8 → 3
        assertEquals(2, homeCarouselSettle(pos = 2.4f, throwCards = 0f, count = 10))      // let go without a throw: the nearest
        assertEquals(9, homeCarouselSettle(pos = 8f, throwCards = 6f, count = 10))        // never past the last
        assertEquals(0, homeCarouselSettle(pos = 1f, throwCards = -4f, count = 10))       // nor before the first
    }
}
