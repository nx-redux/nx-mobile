package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.settings.CarouselArt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ArtChoiceTest {
    // The preferred kind (Layouts → Art type) first, then 3D → 2D → wheel; nothing, the placeholder.
    @Test fun boxFollowsPreferThenChain() {
        assertEquals(BoxShown.Cover("2d"), boxShown(BackdropArt.BOX2D, "3d", "2d", "w"))
        assertEquals(BoxShown.Art3d("3d"), boxShown(BackdropArt.WHEEL, "3d", null, null))
        assertEquals(BoxShown.Wheel("w"), boxShown(BackdropArt.BOX3D, null, null, "w"))
        assertEquals(BoxShown.Placeholder, boxShown(BackdropArt.BOX3D, null, null, null))
        assertEquals(BoxShown.Art3d("3d"), boxShown(BackdropArt.BOX2D, "3d", "2d", null, failed = setOf("2d")))
        // The plain chain without a preference met.
        assertEquals(BoxShown.Art3d("3d"), boxShown(BackdropArt.BOX3D, "3d", "2d", "w"))
        assertEquals(BoxShown.Wheel("w"), boxShown(BackdropArt.WHEEL, "3d", "2d", "w"))
        assertEquals(BoxShown.Cover("2d"), boxShown(BackdropArt.WHEEL, "3d", "2d", "w", failed = setOf("w", "3d")))
        assertEquals(BoxShown.Placeholder, boxShown(BackdropArt.BOX3D, "3d", "2d", "w", failed = setOf("3d", "2d", "w")))
    }

    // Portrait art follows the 2D box and comes before the wheel, drawn as the 3D box art is (never cut into the case).
    @Test fun portraitComesAfterThe2dBoxBeforeTheWheel() {
        assertEquals(BoxShown.Art3d("p"), boxShown(BackdropArt.BOX3D, null, null, "w", portrait = "p"))
        assertEquals(BoxShown.Cover("2d"), boxShown(BackdropArt.BOX3D, null, "2d", "w", portrait = "p"))
        assertEquals(BoxShown.Art3d("3d"), boxShown(BackdropArt.BOX2D, "3d", null, "w", portrait = "p"))
        assertEquals(BoxShown.Wheel("w"), boxShown(BackdropArt.WHEEL, "3d", "2d", "w", portrait = "p"))   // the preferred kind first
        assertEquals(BoxShown.Art3d("p"), boxShown(BackdropArt.WHEEL, null, null, "w", failed = setOf("w"), portrait = "p"))
        assertEquals(BoxShown.Wheel("w"), boxShown(BackdropArt.BOX3D, null, null, "w", failed = setOf("p"), portrait = "p"))
        assertEquals(BoxShown.Placeholder, boxShown(BackdropArt.BOX3D, null, null, null, failed = setOf("p"), portrait = "p"))
        assertEquals("p", panelArt(BackdropArt.BOX3D, null, null, "w", androidShot = "s", portrait = "p"))
        assertEquals("2d", panelArt(BackdropArt.BOX3D, null, "2d", "w", portrait = "p"))
    }

    // The header: the same chain; the screenshot only for an Android game (androidShot), last; null, the console logo.
    @Test fun panelArtNeverScreenshot() {
        assertNull(panelArt(BackdropArt.BOX3D, null, null, null))
        assertEquals("s", panelArt(BackdropArt.BOX3D, null, null, null, androidShot = "s"))
        assertEquals("w", panelArt(BackdropArt.WHEEL, "3d", "2d", "w"))
        assertEquals("3d", panelArt(BackdropArt.BOX3D, "3d", "2d", "w"))
        assertEquals("2d", panelArt(BackdropArt.BOX2D, "3d", "2d", "w", androidShot = "s"))
        assertEquals("2d", panelArt(BackdropArt.BOX3D, null, "2d", "w", androidShot = "s"))
    }

    // A hero screenshot is never drawn on a portrait background or in a tall tile; wide tiles draw it as a hero.
    @Test fun heroShotNotInPortrait() {
        assertNull(backgroundArt("h", heroShot = true, portrait = true))
        assertEquals("h", backgroundArt("h", heroShot = true, portrait = false))
        assertEquals("s", backgroundArt("s", heroShot = false, portrait = true))
        assertNull(backgroundArt(null, heroShot = false, portrait = false))
        assertEquals(TileArt("abs", TileFit.CROP), tileArt(140f, 154f, "h", true, "abs"))
        assertEquals(TileArt("h", TileFit.HERO), tileArt(340f, 240f, "h", true))
        assertEquals(TileArt("s", TileFit.CROP), tileArt(340f, 240f, "s", false))
    }

    // Square art comes first in any tile: square, wide or unmeasured, before a screenshot or a hero.
    @Test fun square_art_wins_in_any_tile() {
        assertEquals(TileArt("q.png", TileFit.CROP), tileArt(300f, 200f, "s.png", false, null, square = "q.png"))
        assertEquals(TileArt("q.png", TileFit.CROP), tileArt(140f, 154f, "h.png", true, "a", square = "q.png"))
        assertEquals(TileArt("q.png", TileFit.CROP), tileArt(0f, 0f, null, false, "a", square = "q.png"))
    }

    // Tiles: the screenshot, else the abstract picture; an unmeasured tile takes only a plain screenshot.
    @Test fun tileTakesScreenshotThenAbstract() {
        assertEquals(TileArt("s", TileFit.CROP), tileArt(140f, 154f, "s", false, "a"))
        assertEquals(TileArt("a", TileFit.CROP), tileArt(140f, 154f, null, false, "a"))
        assertEquals(TileArt("a", TileFit.CROP), tileArt(340f, 240f, null, false, "a"))
        assertNull(tileArt(340f, 240f, null, false))
        assertEquals(TileArt("s", TileFit.CROP), tileArt(0f, 0f, "s", false, "a"))
        assertNull(tileArt(0f, 0f, null, false, "a"))
        assertNull(tileArt(0f, 0f, "h", true, "a"))   // a hero waits for the tile's shape
    }

    @Test fun portrait_falls_back_to_2d_box_then_placeholder() {
        assertEquals(TileArt("p", TileFit.CROP), cardArt(CarouselArt.PORTRAIT, "s", "l", "h", "p", "b2", "shot"))
        assertEquals(TileArt("b2", TileFit.CROP), cardArt(CarouselArt.PORTRAIT, "s", "l", "h", null, "b2", "shot"))
        assertNull(cardArt(CarouselArt.PORTRAIT, "s", "l", "h", null, null, "shot"))
    }

    @Test fun landscape_falls_back_to_hero_then_screenshot() {
        assertEquals(TileArt("l", TileFit.HERO), cardArt(CarouselArt.LANDSCAPE, "s", "l", "h", null, null, "shot"))
        assertEquals(TileArt("h", TileFit.CROP), cardArt(CarouselArt.LANDSCAPE, null, null, "h", null, null, "shot"))
        assertEquals(TileArt("shot", TileFit.CROP), cardArt(CarouselArt.LANDSCAPE, null, null, null, null, null, "shot"))
        assertNull(cardArt(CarouselArt.LANDSCAPE, null, null, null, null, null, null))
    }

    // In a Landscape card, landscape art (its own shape) keeps the right-anchored fit; a hero, far wider, is centre-cropped
    // so neither end loses more than the other; a screenshot is centre-cropped.
    @Test fun landscape_card_fit_by_source() {
        assertEquals(TileFit.HERO, cardArt(CarouselArt.LANDSCAPE, null, "l", "h", null, null, "shot")?.fit)
        assertEquals(TileFit.CROP, cardArt(CarouselArt.LANDSCAPE, null, null, "h", null, null, "shot")?.fit)
        assertEquals(TileFit.CROP, cardArt(CarouselArt.LANDSCAPE, null, null, null, null, null, "shot")?.fit)
    }

    @Test fun square_falls_back_to_screenshot() {
        assertEquals(TileArt("s", TileFit.CROP), cardArt(CarouselArt.SQUARE, "s", "l", "h", "p", "b2", "shot"))
        assertEquals(TileArt("shot", TileFit.CROP), cardArt(CarouselArt.SQUARE, null, "l", "h", "p", "b2", "shot"))
        assertNull(cardArt(CarouselArt.SQUARE, null, "l", "h", "p", "b2", null))
    }

    @Test fun cut_out_types_have_no_card() = assertNull(cardArt(CarouselArt.BOX3D, "s", "l", "h", "p", "b2", "shot"))

    @Test fun mix_falls_back_to_3d_2d_portrait() {
        assertEquals(BoxShown.Mix("m"), cutOutShown(CarouselArt.MIX, "b3", "b2", "w", "m", "p"))
        assertEquals(BoxShown.Art3d("b3"), cutOutShown(CarouselArt.MIX, "b3", "b2", "w", null, "p"))
        assertEquals(BoxShown.Cover("b2"), cutOutShown(CarouselArt.MIX, null, "b2", "w", null, "p"))
        assertEquals(BoxShown.Art3d("p"), cutOutShown(CarouselArt.MIX, null, null, "w", null, "p"))   // never the wheel
        assertEquals(BoxShown.Placeholder, cutOutShown(CarouselArt.MIX, null, null, "w", null, null))
    }

    @Test fun wheel_then_3d_2d_portrait() {
        assertEquals(BoxShown.Wheel("w"), cutOutShown(CarouselArt.WHEEL, "b3", "b2", "w", null, "p"))
        assertEquals(BoxShown.Art3d("b3"), cutOutShown(CarouselArt.WHEEL, "b3", "b2", null, null, "p"))
        assertEquals(BoxShown.Art3d("p"), cutOutShown(CarouselArt.WHEEL, null, null, null, null, "p"))
    }

    @Test fun box_types_fall_to_each_other_then_portrait_then_wheel() {
        assertEquals(BoxShown.Cover("b2"), cutOutShown(CarouselArt.BOX2D, "b3", "b2", "w", null, "p"))
        assertEquals(BoxShown.Art3d("b3"), cutOutShown(CarouselArt.BOX2D, "b3", null, "w", null, "p"))
        assertEquals(BoxShown.Wheel("w"), cutOutShown(CarouselArt.BOX3D, null, null, "w", null, null))
    }

    @Test fun a_failed_url_falls_to_the_next_link() =
        assertEquals(BoxShown.Cover("b2"), cutOutShown(CarouselArt.BOX3D, "b3", "b2", null, null, null, failed = setOf("b3")))

    // A card whose picture does not load falls to the next link of its chain, as a cut-out does.
    @Test fun a_card_whose_picture_failed_takes_the_next_link() {
        assertEquals(TileArt("shot", TileFit.CROP), cardArt(CarouselArt.SQUARE, "s", null, null, null, null, "shot", failed = setOf("s")))
        assertEquals(TileArt("h", TileFit.CROP), cardArt(CarouselArt.LANDSCAPE, null, "l", "h", null, null, "shot", failed = setOf("l")))
        assertNull(cardArt(CarouselArt.PORTRAIT, null, null, null, "p", "b2", null, failed = setOf("p", "b2")))
    }
}
