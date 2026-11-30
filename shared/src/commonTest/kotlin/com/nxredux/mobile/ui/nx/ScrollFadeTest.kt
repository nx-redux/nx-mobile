package com.nxredux.mobile.ui.nx

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class ScrollFadeTest {
    // One "more this way" height everywhere ([nxScrollFade] takes no other): the vertical Carousel's.
    @Test fun the_scroll_fade_is_twenty_dp() {
        assertEquals(20.dp, NX_SCROLL_FADE)
    }
}
