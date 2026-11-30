package com.nxredux.mobile.ui

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** A main menu Carousel's row centres on its page ([mainMenuCarouselShift]). */
class MainMenuCarouselShiftTest {
    private val room = 44.dp

    @Test fun halfTheBottomTabsDown() {
        // a 960 px page at 2 px per dp, the tabs taking the bottom 81 px
        assertEquals(20.25f, mainMenuCarouselShift(960, 879, 2f, room).value)
        // the tabs hidden: the body is the page
        assertEquals(0f, mainMenuCarouselShift(960, 960, 2f, room).value)
    }

    @Test fun keptInsideTheBody() {
        assertEquals(22f, mainMenuCarouselShift(960, 700, 2f, room).value)   // no more than half the title's room
        assertEquals(0f, mainMenuCarouselShift(900, 960, 2f, room).value)    // never up
    }

    @Test fun zeroUntilMeasured() {
        assertEquals(0f, mainMenuCarouselShift(0, 879, 2f, room).value)
        assertEquals(0f, mainMenuCarouselShift(960, 0, 2f, room).value)
        assertEquals(0f, mainMenuCarouselShift(960, 879, 0f, room).value)
    }
}
