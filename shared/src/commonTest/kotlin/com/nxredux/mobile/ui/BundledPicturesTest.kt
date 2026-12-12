package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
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
        } + MenuStyle.entries.flatMap { s -> listOf(gamesPicture(s), gamesPicture(s, vertical = true), gamesPicture(s, vertical = true, right = true)) }
        for (p in pictures) assertNotNull(bundledPictureKey(p), p.toString())
    }

    // Onboarding shows the agreed reference screens: Consoles and every game list layout, by orientation and art.
    @Test
    fun onboardingNamesTheReferenceScreens() {
        assertEquals("consoles_list", referencePictureName(LayoutShot.Tab(MenuCategory.CONSOLES, MenuStyle.LIST)))
        assertEquals("consoles_carousel_vertical", referencePictureName(LayoutShot.Tab(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, vertical = true)))
        assertEquals("consoles_carousel_horizontal", referencePictureName(LayoutShot.Tab(MenuCategory.CONSOLES, MenuStyle.CAROUSEL)))
        assertEquals("home_grid", referencePictureName(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.GRID)))
        assertEquals("home_carousel_horizontal", referencePictureName(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.CAROUSEL)))
        assertEquals("home_carousel_vertical_left", referencePictureName(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.CAROUSEL, vertical = true)))
        assertEquals("home_carousel_vertical_right", referencePictureName(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.CAROUSEL, vertical = true, right = true)))
        assertEquals("collections_carousel", referencePictureName(LayoutShot.Tab(MenuCategory.COLLECTIONS, MenuStyle.CAROUSEL, vertical = true)))   // only Consoles' and Home's turn
        assertEquals("tools_minimal", referencePictureName(LayoutShot.Tab(MenuCategory.TOOLS, MenuStyle.MINIMAL)))
        assertEquals("game_list_carousel_3d_box", referencePictureName(LayoutShot.Games(MenuStyle.BACKDROP, carouselArt = CarouselArt.BOX3D)))
        assertEquals("game_list_carousel_vertical_right_portrait", referencePictureName(LayoutShot.Games(MenuStyle.CAROUSEL, vertical = true, right = true, carouselArt = CarouselArt.PORTRAIT)))
        assertEquals("game_list_carousel_vertical_left_wheel", referencePictureName(LayoutShot.Games(MenuStyle.BACKDROP, vertical = true, carouselArt = CarouselArt.WHEEL)))
        assertEquals("game_list_grid_landscape", referencePictureName(LayoutShot.Games(MenuStyle.GRID, gridArt = GridArt.LANDSCAPE)))
        assertEquals("game_list_list_2d_box", referencePictureName(LayoutShot.Games(MenuStyle.LIST, listArt = GameListArt.BOX2D)))
        assertEquals("game_list_minimal", referencePictureName(LayoutShot.Games(MenuStyle.MINIMAL)))
    }

    @Test
    fun everyOnboardingReferenceScreenIsBundled() {
        val shots = MenuStyle.entries.flatMap { s ->
            listOf(MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS).flatMap { c ->
                listOf(LayoutShot.Tab(c, s), LayoutShot.Tab(c, s, vertical = true), LayoutShot.Tab(c, s, vertical = true, right = true))
            } +
                CarouselArt.entries.flatMap { a -> listOf(false, true).flatMap { v -> listOf(false, true).map { r -> LayoutShot.Games(s, v, r && v, carouselArt = a) } } } +
                GridArt.entries.map { LayoutShot.Games(s, gridArt = it) } + GameListArt.entries.map { LayoutShot.Games(s, listArt = it) }
        }
        for (shot in shots) referencePictureName(shot)?.let { assertNotNull(Res.allDrawableResources["layout_ref_$it"], it) }
        assertEquals(4f / 3f, onboardingPicture(LayoutShot.Games(MenuStyle.MINIMAL)).second)
        assertEquals(LAYOUT_PICTURE_AR, onboardingPicture(LayoutShot.Switcher(com.nxredux.mobile.settings.SwitcherLayout.LIST)).second)   // no reference: its capture
    }
}
