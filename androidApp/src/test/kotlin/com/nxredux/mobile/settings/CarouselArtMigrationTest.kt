package com.nxredux.mobile.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarouselArtMigrationTest {
    @Test fun backdropWithItsArtOrientationAndAlignmentMovesOver() {
        val p = memoryPrefs("game_list_style" to "BACKDROP", "backdrop_art" to "BOX2D", "game_list_orientation" to "VERTICAL", "game_list_vertical_alignment" to "RIGHT")
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        assertEquals("CAROUSEL", p.getString("game_list_style", null))
        assertEquals("BOX2D", p.getString("carousel_art", null))
        assertTrue(p.getBoolean("game_list_backdrop", false))
        assertEquals("VERTICAL", p.getString("game_list_orientation", null))
        assertEquals("RIGHT", p.getString("game_list_vertical_alignment", null))
        assertEquals("BOX2D", p.getString("backdrop_art", null))
    }

    @Test fun carouselBecomesSquareWithoutBackdrop() {
        val p = memoryPrefs("game_list_style" to "CAROUSEL")
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        assertEquals("CAROUSEL", p.getString("game_list_style", null))
        assertEquals("SQUARE", p.getString("carousel_art", null))
        assertFalse(p.getBoolean("game_list_backdrop", true))
    }

    @Test fun movingTwiceChangesNothingMore() {
        val p = memoryPrefs("game_list_style" to "BACKDROP", "backdrop_art" to "WHEEL")
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        p.edit().putString("carousel_art", "PORTRAIT").putBoolean("game_list_backdrop", false).commit()
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        assertEquals("PORTRAIT", p.getString("carousel_art", null))
        assertFalse(p.getBoolean("game_list_backdrop", true))
    }

    @Test fun newKeysAlreadyThereAreLeftAlone() {
        val p = memoryPrefs("game_list_style" to "CAROUSEL", "carousel_art" to "LANDSCAPE", "game_list_backdrop" to true)
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        assertEquals("LANDSCAPE", p.getString("carousel_art", null))
        assertTrue(p.getBoolean("game_list_backdrop", false))
    }

    @Test fun anUnsetInstallGetsTheDefaultsAndNoStyle() {
        val p = memoryPrefs()
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        assertEquals("BOX3D", p.getString("carousel_art", null))
        assertTrue(p.getBoolean("game_list_backdrop", false))
        assertFalse(p.contains("game_list_style"))
    }
}
