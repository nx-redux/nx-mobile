package com.nxredux.mobile.options

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OverlayResolverTest {
    private val sets = OverlaySets(
        p768 = listOf("Native.png", "Aspect.png", "Fullscreen.png"),
        p720 = listOf("Aspect.png", "Wide.png", "Native.png"),
        flat = listOf("Mine.png"),
    )

    @Test fun names_are_the_sorted_union_of_all_sets() {
        assertEquals(listOf("Aspect.png", "Fullscreen.png", "Mine.png", "Native.png", "Wide.png"), OverlayResolver.names(sets))
    }

    @Test fun a_name_in_several_sets_is_listed_once() {
        val dup = OverlaySets(p768 = listOf("Aspect.png"), p720 = listOf("Aspect.png"), flat = listOf("Aspect.png"))
        assertEquals(listOf("Aspect.png"), OverlayResolver.names(dup))
        assertEquals(listOf("None", "Aspect.png"), FrontendOptions.choices(FrontendOptions.OVERLAY, OverlayResolver.names(dup)))
    }

    @Test fun names_skip_hidden_and_non_png_files() {
        val messy = OverlaySets(p768 = listOf(".keep", "._Aspect.png", "notes.txt", "b.PNG", "a - LCD Grid.png"))
        assertEquals(listOf("a - LCD Grid.png", "b.PNG"), OverlayResolver.names(messy))
    }

    @Test fun preferWide_picks_768p_for_4_3_portrait_and_near_square_windows() {
        assertFalse(OverlayResolver.preferWide(1280, 960))   // Nova (4:3 landscape)
        assertFalse(OverlayResolver.preferWide(1024, 768))   // Brick (4:3 landscape)
        assertFalse(OverlayResolver.preferWide(2160, 1856))  // Fold unfolded
        assertFalse(OverlayResolver.preferWide(1440, 960))   // 3:2
        assertFalse(OverlayResolver.preferWide(1080, 2400))  // Portrait phone
        assertTrue(OverlayResolver.preferWide(1280, 800))    // 16:10
        assertTrue(OverlayResolver.preferWide(1280, 720))    // 16:9 Smart Pro S
        assertTrue(OverlayResolver.preferWide(1920, 1080))   // 16:9
        assertTrue(OverlayResolver.preferWide(2400, 1080))   // 20:9 landscape phone
    }

    @Test fun non_wide_uses_the_768p_set() {
        assertEquals(OverlayFile("Overlays/GB/768p/Aspect.png", 4f / 3f), OverlayResolver.resolve("GB", sets, "Aspect.png", wide = false))
    }

    @Test fun wide_uses_the_720p_set() {
        assertEquals(OverlayFile("Overlays/GB/720p/Aspect.png", 16f / 9f), OverlayResolver.resolve("GB", sets, "Aspect.png", wide = true))
    }

    @Test fun a_name_missing_from_the_matched_set_uses_the_other_set() {
        assertEquals(OverlayFile("Overlays/GB/768p/Fullscreen.png", 4f / 3f), OverlayResolver.resolve("GB", sets, "Fullscreen.png", wide = true))
        assertEquals(OverlayFile("Overlays/GB/720p/Wide.png", 16f / 9f), OverlayResolver.resolve("GB", sets, "Wide.png", wide = false))
    }

    @Test fun flat_files_count_as_768p() {
        assertEquals(OverlayFile("Overlays/GB/Mine.png", 4f / 3f), OverlayResolver.resolve("GB", sets, "Mine.png", wide = false))
        assertEquals(OverlayFile("Overlays/GB/Mine.png", 4f / 3f), OverlayResolver.resolve("GB", sets, "Mine.png", wide = true))
    }

    @Test fun the_768p_folder_beats_a_flat_file_of_the_same_name() {
        val both = OverlaySets(p768 = listOf("Aspect.png"), flat = listOf("Aspect.png"))
        assertEquals(OverlayFile("Overlays/GB/768p/Aspect.png", 4f / 3f), OverlayResolver.resolve("GB", both, "Aspect.png", wide = false))
    }

    @Test fun none_missing_or_null_resolve_to_nothing() {
        assertNull(OverlayResolver.resolve("GB", sets, "None", wide = false))
        assertNull(OverlayResolver.resolve("GB", sets, "Gone.png", wide = true))
        assertNull(OverlayResolver.resolve("GB", sets, null, wide = true))
        assertNull(OverlayResolver.resolve("N64", OverlaySets(), "Aspect.png", wide = false))
    }

    @Test fun findCutout_measures_bezel_opening_even_with_semi_transparent_grid() {
        // 1024x768 GBA Native - LCD Grid: solid bezel outside (32..991, 64..703), 20% alpha grid inside.
        val cutout = OverlayResolver.findCutout(1024, 768) { x, y ->
            if (x in 32 until 992 && y in 64 until 704) 51 else 255
        }
        assertNotNull(cutout)
        val rect = cutout.inBox(PxRect(0f, 0f, 1280f, 960f))
        assertEquals(40f, rect.x, 0.01f)
        assertEquals(80f, rect.y, 0.01f)
        assertEquals(1200f, rect.width, 0.01f)
        assertEquals(800f, rect.height, 0.01f)
    }

    @Test fun findCutout_returns_null_without_bezel_or_when_center_is_opaque() {
        assertNull(OverlayResolver.findCutout(1024, 768) { _, _ -> 51 })
        assertNull(OverlayResolver.findCutout(1024, 768) { _, _ -> 255 })
    }

    @Test fun user_overlays_merge_into_names_and_override_bundled_ones() {
        val mixed = OverlaySets(
            p768 = listOf("Aspect.png", "Native.png"),
            p720 = listOf("Aspect.png", "Native.png"),
            userFlat = listOf("Custom.png", "Native.png"),
            userP768 = listOf("Bezel.png"),
            userP720 = listOf("Bezel.png"),
        )
        assertEquals(listOf("Aspect.png", "Bezel.png", "Custom.png", "Native.png"), OverlayResolver.names(mixed))
        assertEquals(OverlayFile("Overlays/GBA/Custom.png", 4f / 3f, user = true), OverlayResolver.resolve("GBA", mixed, "Custom.png", wide = false))
        assertEquals(OverlayFile("Overlays/GBA/Custom.png", 4f / 3f, user = true), OverlayResolver.resolve("GBA", mixed, "Custom.png", wide = true))
        assertEquals(OverlayFile("Overlays/GBA/Native.png", 4f / 3f, user = true), OverlayResolver.resolve("GBA", mixed, "Native.png", wide = true))
        assertEquals(OverlayFile("Overlays/GBA/768p/Bezel.png", 4f / 3f, user = true), OverlayResolver.resolve("GBA", mixed, "Bezel.png", wide = false))
        assertEquals(OverlayFile("Overlays/GBA/720p/Bezel.png", 16f / 9f, user = true), OverlayResolver.resolve("GBA", mixed, "Bezel.png", wide = true))
        assertEquals(OverlayFile("Overlays/GBA/768p/Aspect.png", 4f / 3f, user = false), OverlayResolver.resolve("GBA", mixed, "Aspect.png", wide = false))
    }
}
