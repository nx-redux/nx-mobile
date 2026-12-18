package com.nxredux.mobile.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** Where a result tile's picture starts its fade. */
class ArtPictureFadeTest {
    @Test fun a_tile_drawn_with_its_picture_shows_it_whole() {
        assertEquals(1f, artPictureFadeStart(hasPicture = true))
    }

    @Test fun a_tile_waiting_for_its_picture_starts_clear() {
        assertEquals(0f, artPictureFadeStart(hasPicture = false))
    }
}
