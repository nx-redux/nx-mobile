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
    @Test fun up_and_down_stay() {
        assertEquals(HomeCarouselMove.Stay, homeCarouselStep(1, 3, NxButton.UP))
        assertEquals(HomeCarouselMove.Stay, homeCarouselStep(1, 3, NxButton.DOWN))
    }
}
