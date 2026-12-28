package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeCarouselNavTest {
    // cards 0..2 (Continue, 2 pins)
    @Test fun left_right_step_and_go_round_on_a_fresh_press() {
        assertEquals(HomeCarouselMove.To(1), homeCarouselStep(0, 3, NxButton.RIGHT, fresh = true))
        assertEquals(HomeCarouselMove.To(1), homeCarouselStep(2, 3, NxButton.LEFT, fresh = true))
        assertEquals(HomeCarouselMove.To(2), homeCarouselStep(0, 3, NxButton.LEFT, fresh = true))
        assertEquals(HomeCarouselMove.To(0), homeCarouselStep(2, 3, NxButton.RIGHT, fresh = true))
        assertEquals(HomeCarouselMove.To(0), homeCarouselStep(0, 3, NxButton.LEFT, fresh = false))   // held: stops at the end
        assertEquals(HomeCarouselMove.To(2), homeCarouselStep(2, 3, NxButton.RIGHT, fresh = false))
    }
    // A vertical stack scrolls nothing sideways: LEFT / RIGHT switch tab from any card, never from the strip.
    @Test fun a_vertical_stack_switches_tab() {
        assertEquals(HomeCarouselMove.SwitchTab(-1), homeCarouselStep(1, 3, NxButton.LEFT, fresh = true, strip = 3..7, vertical = true))
        assertEquals(HomeCarouselMove.SwitchTab(1), homeCarouselStep(1, 3, NxButton.RIGHT, fresh = true, strip = 3..7, vertical = true))
        assertEquals(HomeCarouselMove.Stay, homeCarouselStep(3, 3, NxButton.LEFT, fresh = true, strip = 3..7, vertical = true))
        assertEquals(HomeCarouselMove.Stay, homeCarouselStep(7, 3, NxButton.RIGHT, fresh = true, strip = 3..7, vertical = true))
    }
    // No tools: UP and DOWN have nowhere to go.
    @Test fun noStripUpStays() {
        assertEquals(HomeCarouselMove.Stay, homeCarouselStep(1, 3, NxButton.UP, fresh = true))
        assertEquals(HomeCarouselMove.Stay, homeCarouselStep(1, 3, NxButton.DOWN, fresh = true))
    }
    // The strip is 3..7 (five squares, centred under the card): UP or DOWN reaches its middle one.
    @Test fun upGoesToStripCentreSlot() {
        assertEquals(HomeCarouselMove.To(5), homeCarouselStep(1, 3, NxButton.UP, fresh = true, strip = 3..7))
        assertEquals(HomeCarouselMove.To(5), homeCarouselStep(1, 3, NxButton.DOWN, fresh = true, strip = 3..7))
        assertEquals(HomeCarouselMove.To(4), homeCarouselStep(1, 3, NxButton.UP, fresh = true, strip = 3..6))   // even: the left of the two
    }
    // In the strip: LEFT / RIGHT walk it and stop at its ends; UP or DOWN return to the card it was left from.
    @Test fun downFromStripReturnsToCard() {
        assertEquals(HomeCarouselMove.To(2), homeCarouselStep(5, 3, NxButton.DOWN, fresh = true, strip = 3..7, back = 2))
        assertEquals(HomeCarouselMove.To(2), homeCarouselStep(5, 3, NxButton.UP, fresh = true, strip = 3..7, back = 2))
        assertEquals(HomeCarouselMove.To(6), homeCarouselStep(5, 3, NxButton.RIGHT, fresh = true, strip = 3..7, back = 2))
        assertEquals(HomeCarouselMove.Stay, homeCarouselStep(7, 3, NxButton.RIGHT, fresh = true, strip = 3..7, back = 2))
        assertEquals(HomeCarouselMove.Stay, homeCarouselStep(3, 3, NxButton.LEFT, fresh = true, strip = 3..7, back = 2))
    }
}
