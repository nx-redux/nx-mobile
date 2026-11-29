package com.nxredux.mobile.cheats

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DolphinPatchesTest {
    @Test fun only_60_fps_and_widescreen_codes_move() {
        for (d in listOf("60FPS [gamemasterplc]", "60 FPS", "Widescreen", "16:9 Widescreen", "Unlock frame rate", "60Hz mode", "Force 16:10", "Aspect Ratio Fix", "Framerate", "Fix frame rate"))
            assertTrue(DolphinPatches.isPatchCode(d), d)
        for (d in listOf("Infinite health", "30 FPS", "50Hz", "Moon jump", "Unlock FPS"))
            assertFalse(DolphinPatches.isPatchCode(d), d)
    }

    @Test fun widescreen_rows() {
        assertTrue(DolphinPatches.isWidescreen("Widescreen [gamemasterplc]")); assertTrue(DolphinPatches.isWidescreen("16:9"))
        assertFalse(DolphinPatches.isWidescreen("60FPS"))
        assertTrue(DolphinPatches.isWidescreen("Aspect Ratio Fix"))
    }

    @Test fun the_list_sits_beside_the_built_in_cheats() {
        assertEquals("/f/cheats/dolphin-emu/Sunshine.nx-patches.txt", DolphinPatches.listPath("/f", "Sunshine.ciso"))
    }
}
