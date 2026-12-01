package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals

/** The Carousel Home's carousel under its header: centred in the body, at most its card's full size. */
class HomeCarouselPlaceTest {
    private fun near(expected: Float, actual: Float, what: String = "") = assertEquals(expected, actual, 0.01f, what)

    // The box centred in the body, stopping at the card's full size.
    @Test fun theCarouselIsCentredAtItsFullSize() {
        val max = homeCarouselMaxH(400f)
        val p = homeCarouselPlace(bodyH = 700f, maxBoxH = max)
        near(max, p.boxH, "the card stops at its full size")
        near(p.boxTop, 700f - (p.boxTop + p.boxH), "as much room above the carousel as below")
    }

    @Test fun aShortBodyShrinksTheCardKeepingTheLeastGap() {
        val p = homeCarouselPlace(bodyH = 200f)
        near(12f, p.boxTop)
        near(200f - 24f, p.boxH)
    }

    @Test fun pickAGameTakesAllButTheGaps() {
        val p = homeCarouselPlace(bodyH = 600f, fill = true)
        near(12f, p.boxTop)
        near(600f - 24f, p.boxH)
    }

    // The box's full size follows the card: the 300 dp cap's height, smaller on a narrow body (60% wide).
    @Test fun theBoxFollowsTheCardsSize() {
        val ring = GRID_RING_ROOM + NX_TILE_RING
        near(300f * 240f / 340f + ring, homeCarouselMaxH(1200f))
        near(0.6f * 360f * 240f / 340f + ring, homeCarouselMaxH(360f))
    }

    // Sideways, the card is centred on the screen's middle: a body 100 dp down, the screen's centre 200 dp down, puts the
    // box's middle at 100 dp into the body, held inside the room the body gives it.
    @Test fun sidewaysCarouselCentresOnTheScreen() {
        val p = HomeCarouselPlace(boxTop = 120f, boxH = 100f)
        val c = homeCarouselScreenCentred(p, bodyTop = 100f, centreY = 200f, minTop = 12f, maxBottom = 288f)
        near(100f, c.boxTop + c.boxH / 2, "box middle")
        val low = homeCarouselScreenCentred(p, bodyTop = -200f, centreY = 200f, minTop = 12f, maxBottom = 288f)
        near(288f, low.boxTop + low.boxH, "held above the body's bottom")
    }
}
