package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.allDrawableResources
import com.nxredux.mobile.shared.res.background
import com.nxredux.mobile.shared.res.onboarding_tab_consoles_carousel_vertical
import com.nxredux.mobile.shared.res.onboarding_tab_home_grid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class BundledPicturesTest {
    @Test
    fun aPictureIsKeyedByItsOwnName() {
        assertEquals("nx.bundled:background", bundledPictureKey(Res.drawable.background))
        assertEquals("nx.bundled:onboarding_tab_home_grid", bundledPictureKey(Res.drawable.onboarding_tab_home_grid))
    }

    @Test
    fun twoPicturesNeverShareAKey() {
        // Fails if the key comes from anything less unique than the resource's name (a file's base name, a hash).
        val keys = Res.allDrawableResources.values.map { bundledPictureKey(it) }
        assertEquals(keys.size, keys.toSet().size)
    }

    // Only Consoles' Carousel stands on end: Collections and Tools show their Carousel across, whatever is stored.
    @Test
    fun onlyConsolesHasAVerticalCarouselPicture() {
        for (c in listOf(MenuCategory.COLLECTIONS, MenuCategory.TOOLS)) {
            assertEquals(tabPicture(c, MenuStyle.CAROUSEL), tabPicture(c, MenuStyle.CAROUSEL, vertical = true), "$c")
        }
        assertEquals(Res.drawable.onboarding_tab_consoles_carousel_vertical, tabPicture(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, vertical = true))
    }

    @Test
    fun everyLayoutPictureHasAKey() {
        val pictures = MenuCategory.entries.flatMap { c ->
            MenuStyle.entries.flatMap { s ->
                ConsoleArt.entries.flatMap { a ->
                    listOf(true, false).flatMap { flag -> listOf(tabPicture(c, s, stats = flag, art = a), tabPicture(c, s, vertical = flag, art = a)) }
                }
            }
        } + MenuStyle.entries.flatMap { s -> listOf(gamesPicture(s), gamesPicture(s, vertical = true), gamesPicture(s, vertical = true, right = true)) } +
            listOf(true, false).flatMap { t -> listOf(chromePicture(t, true), chromePicture(t, false)) }
        for (p in pictures) assertNotNull(bundledPictureKey(p), p.toString())
    }
}
