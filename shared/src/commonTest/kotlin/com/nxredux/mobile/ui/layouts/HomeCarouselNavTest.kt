package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.pad.NxButton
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
}
