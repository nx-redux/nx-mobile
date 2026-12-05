package com.nxredux.mobile.settings

import com.nxredux.mobile.settings.GameListCarouselMigration.Result
import kotlin.test.Test
import kotlin.test.assertEquals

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

    @Test fun box_prefer_is_the_cut_out_kind_else_3d() {
        assertEquals(BackdropArt.WHEEL, CarouselArt.WHEEL.boxPrefer); assertEquals(BackdropArt.BOX3D, CarouselArt.MIX.boxPrefer)
        assertEquals(BackdropArt.BOX3D, CarouselArt.SQUARE.boxPrefer)
    }

    @Test fun art_labels_and_stored_names() {
        assertEquals(listOf("3D box art", "2D box art", "Wheel", "Mix", "Square art", "Landscape art", "Portrait art"), CarouselArt.entries.map { it.label })
        assertEquals(CarouselArt.BOX3D, CarouselArt.fromStored("nope"))
        assertEquals(CarouselArt.SQUARE, CarouselArt.fromStored("SQUARE"))
        assertEquals(CarouselArt.PORTRAIT, CarouselArt.BOX3D.step(-1))
    }
}
