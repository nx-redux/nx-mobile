package com.nxredux.mobile.settings

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

class CarouselArtMigrationTest {
    /** An in-memory file: the provider-backed wrapper with an owner that keeps entries and writes applied at once. */
    private fun prefs(vararg entries: Pair<String, Any>): SharedPreferences {
        val local = object : SharedPreferences {
            val data = entries.toMap()
            override fun getAll(): MutableMap<String, *> = HashMap(data)
            override fun getString(key: String, defValue: String?) = data[key] as? String ?: defValue
            override fun getStringSet(key: String, defValues: MutableSet<String>?) = defValues
            override fun getInt(key: String, defValue: Int) = defValue
            override fun getLong(key: String, defValue: Long) = defValue
            override fun getFloat(key: String, defValue: Float) = defValue
            override fun getBoolean(key: String, defValue: Boolean) = data[key] as? Boolean ?: defValue
            override fun contains(key: String) = data.containsKey(key)
            override fun edit(): SharedPreferences.Editor = error("read only")
            override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
            override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
        }
        return ProviderPreferences("p", { _, _, _ -> mapOf(PrefsProvider.RESULT_OK to true) }, local, Executor { it.run() })
    }

    @Test fun backdropWithItsArtOrientationAndAlignmentMovesOver() {
        val p = prefs("game_list_style" to "BACKDROP", "backdrop_art" to "BOX2D", "game_list_orientation" to "VERTICAL", "game_list_vertical_alignment" to "RIGHT")
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        assertEquals("CAROUSEL", p.getString("game_list_style", null))
        assertEquals("BOX2D", p.getString("carousel_art", null))
        assertTrue(p.getBoolean("game_list_backdrop", false))
        assertEquals("VERTICAL", p.getString("game_list_orientation", null))
        assertEquals("RIGHT", p.getString("game_list_vertical_alignment", null))
        assertEquals("BOX2D", p.getString("backdrop_art", null))
    }

    @Test fun carouselBecomesSquareWithoutBackdrop() {
        val p = prefs("game_list_style" to "CAROUSEL")
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        assertEquals("CAROUSEL", p.getString("game_list_style", null))
        assertEquals("SQUARE", p.getString("carousel_art", null))
        assertFalse(p.getBoolean("game_list_backdrop", true))
    }

    @Test fun movingTwiceChangesNothingMore() {
        val p = prefs("game_list_style" to "BACKDROP", "backdrop_art" to "WHEEL")
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        p.edit().putString("carousel_art", "PORTRAIT").putBoolean("game_list_backdrop", false).commit()
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        assertEquals("PORTRAIT", p.getString("carousel_art", null))
        assertFalse(p.getBoolean("game_list_backdrop", true))
    }

    @Test fun newKeysAlreadyThereAreLeftAlone() {
        val p = prefs("game_list_style" to "CAROUSEL", "carousel_art" to "LANDSCAPE", "game_list_backdrop" to true)
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        assertEquals("LANDSCAPE", p.getString("carousel_art", null))
        assertTrue(p.getBoolean("game_list_backdrop", false))
    }

    @Test fun anUnsetInstallGetsTheDefaultsAndNoStyle() {
        val p = prefs()
        AndroidAppSettings.moveGameListStyleToCarouselArt(p)
        assertEquals("BOX3D", p.getString("carousel_art", null))
        assertTrue(p.getBoolean("game_list_backdrop", false))
        assertFalse(p.contains("game_list_style"))
    }
}
