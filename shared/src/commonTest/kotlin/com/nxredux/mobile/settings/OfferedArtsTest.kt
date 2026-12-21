package com.nxredux.mobile.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class OfferedArtsTest {
    private class Fetch(box2d: Boolean = true, wheel: Boolean = true, mix: Boolean = true, square: Boolean = true) : FakeAppSettings() {
        override var artBox2d = box2d
        override var artWheel = wheel
        override var artMix = mix
        override var artSquare = square
    }

    // Every art switch is on by default, so every type is offered.
    @Test fun every_type_is_offered_by_default() {
        val s = FakeAppSettings()
        assertEquals(CarouselArt.entries, s.offeredCarouselArts(CarouselArt.BOX3D))
        assertEquals(GameListArt.entries, s.offeredListArts(GameListArt.SCREENSHOT))
    }

    // A type whose art is not fetched is left out, unless it is the one in use; 3D box art and the screenshot always stay.
    @Test fun an_art_type_not_fetched_is_not_offered() {
        val s = Fetch(box2d = false, wheel = false, square = false)
        assertEquals(
            listOf(CarouselArt.BOX3D, CarouselArt.MIX, CarouselArt.LANDSCAPE, CarouselArt.PORTRAIT),
            s.offeredCarouselArts(CarouselArt.BOX3D),
        )
        assertEquals(true, CarouselArt.WHEEL in s.offeredCarouselArts(CarouselArt.WHEEL))
        assertEquals(listOf(GameListArt.SCREENSHOT, GameListArt.MIX, GameListArt.BOX3D, GameListArt.NONE), s.offeredListArts(GameListArt.NONE))
    }

    @Test fun stepping_wraps_within_the_offered_values() {
        val offered = listOf(CarouselArt.BOX3D, CarouselArt.MIX, CarouselArt.PORTRAIT)
        assertEquals(CarouselArt.MIX, offered.stepFrom(CarouselArt.BOX3D, 1))
        assertEquals(CarouselArt.PORTRAIT, offered.stepFrom(CarouselArt.BOX3D, -1))
        assertEquals(CarouselArt.BOX3D, offered.stepFrom(CarouselArt.PORTRAIT, 1))
    }
}
