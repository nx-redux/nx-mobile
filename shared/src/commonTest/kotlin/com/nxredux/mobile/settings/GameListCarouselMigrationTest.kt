package com.nxredux.mobile.settings

import com.nxredux.mobile.settings.GameListCarouselMigration.Result
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GameListCarouselMigrationTest {
    @Test fun stored_backdrop_becomes_carousel_with_backdrop_and_its_art() {
        assertEquals(Result(MenuStyle.CAROUSEL, CarouselArt.WHEEL, true), GameListCarouselMigration.migrate("BACKDROP", "WHEEL"))
        assertEquals(Result(MenuStyle.CAROUSEL, CarouselArt.BOX3D, true), GameListCarouselMigration.migrate("BACKDROP", null))
    }

    @Test fun stored_carousel_keeps_cards_square_without_backdrop() =
        assertEquals(Result(MenuStyle.CAROUSEL, CarouselArt.SQUARE, false), GameListCarouselMigration.migrate("CAROUSEL", "BOX2D"))

    @Test fun list_grid_minimal_and_unset_take_the_defaults() {
        // A Backdrop art choice carries over for a later switch to Carousel; Backdrop on, the default.
        assertEquals(Result(MenuStyle.LIST, CarouselArt.BOX2D, true), GameListCarouselMigration.migrate("LIST", "BOX2D"))
        assertEquals(Result(MenuStyle.GRID, CarouselArt.BOX3D, true), GameListCarouselMigration.migrate("GRID", null))
        assertEquals(Result(MenuStyle.MINIMAL, CarouselArt.BOX3D, true), GameListCarouselMigration.migrate("MINIMAL", null))
        assertEquals(Result(null, CarouselArt.BOX3D, true), GameListCarouselMigration.migrate(null, null))
    }

    @Test fun drawn_style_maps_carousel_by_art() {
        assertEquals(MenuStyle.BACKDROP, MenuStyles.drawnGameListStyle(MenuStyle.CAROUSEL, CarouselArt.MIX))
        assertEquals(MenuStyle.CAROUSEL, MenuStyles.drawnGameListStyle(MenuStyle.CAROUSEL, CarouselArt.PORTRAIT))
        assertEquals(MenuStyle.GRID, MenuStyles.drawnGameListStyle(MenuStyle.GRID, CarouselArt.BOX3D))
    }

    @Test fun box_kind_is_the_cut_out_kind_and_none_for_a_card() {
        assertEquals(BackdropArt.WHEEL, CarouselArt.WHEEL.boxKind); assertEquals(BackdropArt.BOX3D, CarouselArt.MIX.boxKind)
        assertEquals(BackdropArt.BOX2D, CarouselArt.BOX2D.boxKind)
        assertNull(CarouselArt.SQUARE.boxKind)
    }

    // A migrated Carousel player keeps the box they chose for the panel header and the Game Switcher while Art type is Square.
    @Test fun the_box_kind_is_arts_cut_out_else_the_kept_backdrop_art() {
        val s = FakeAppSettings().apply { backdropArt = BackdropArt.BOX2D }
        s.carouselArt = CarouselArt.SQUARE; assertEquals(BackdropArt.BOX2D, s.boxKind)
        s.carouselArt = CarouselArt.PORTRAIT; assertEquals(BackdropArt.BOX2D, s.boxKind)
        s.carouselArt = CarouselArt.WHEEL; assertEquals(BackdropArt.WHEEL, s.boxKind)
        s.carouselArt = CarouselArt.MIX; assertEquals(BackdropArt.BOX3D, s.boxKind)
    }

    @Test fun art_labels_and_stored_names() {
        assertEquals(listOf("3D box art", "2D box art", "Wheel", "Mix", "Square art", "Landscape art", "Portrait art"), CarouselArt.entries.map { it.label })
        assertEquals(CarouselArt.BOX3D, CarouselArt.fromStored("nope"))
        assertEquals(CarouselArt.SQUARE, CarouselArt.fromStored("SQUARE"))
        assertEquals(CarouselArt.PORTRAIT, CarouselArt.BOX3D.step(-1))
    }
}
