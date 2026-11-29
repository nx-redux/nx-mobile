package com.nxredux.mobile.cheats

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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

    @Test fun a_widescreen_row_on_wants_16_9() {
        val set = Ps2PatchSet.dolphin(null).withList(Ps2PatchList("G-0", listOf(Ps2PatchGroup("Widescreen", false))))
        assertFalse(DolphinPatches.wantsWide(set, emptyList()))
        assertTrue(DolphinPatches.wantsWide(set.toggle("Widescreen", true), emptyList()))
        assertTrue(DolphinPatches.wantsWide(set, listOf(CheatEntry("16:9 Widescreen", "1", "Built-in: 16:9 Widescreen", enabled = true))))
    }

    @Test fun an_unlisted_saved_name_does_not_want_16_9() {
        val set = Ps2PatchSet.start(setOf("Widescreen")).withList(Ps2PatchList("G-0", listOf(Ps2PatchGroup("60 FPS", false))))
        assertFalse(DolphinPatches.wantsWide(set, emptyList()))
        assertFalse(DolphinPatches.wantsWide(set, listOf(CheatEntry("Widescreen", "1", "Built-in: Widescreen", enabled = false))))
    }

    @Test fun a_gamecube_widescreen_row_switched_this_session_waits_for_the_next_area() {
        val launch = DolphinPatches.GameCubeSwitches()
        assertEquals("", launch.groupNote("Widescreen", on = true, nowWide = true))
        val s = launch.group("Widescreen", wasOn = false).code(4, "16:9 Widescreen", wasOn = true).group("60 FPS", wasOn = false)
        assertEquals(DolphinPatches.NEXT_AREA_NOTE, s.groupNote("Widescreen", on = true, nowWide = true))
        assertEquals(DolphinPatches.NEXT_AREA_NOTE, s.codeNote(4, "16:9 Widescreen", on = false, nowWide = true))
        // switched back: as at launch
        assertEquals("", s.groupNote("Widescreen", on = false, nowWide = false))
        assertEquals("", s.groupNote("60 FPS", on = true, nowWide = false))
        // the state before the first switch is the launch's
        assertEquals(s, s.group("Widescreen", wasOn = true))
        // a code named like a switched group is its own row
        assertEquals("", s.codeNote(0, "Widescreen", on = true, nowWide = true))
    }

    @Test fun the_saved_wide_shape_reads_the_saved_lines_as_a_fresh_start_does() {
        assertTrue(DolphinPatches.savedWide(listOf("widescreen [gamemasterplc]"), null))
        assertTrue(DolphinPatches.savedWide(null, listOf("Built-in: 16:9 Widescreen#2")))
        // a saved "off" for a default-on widescreen fix does not widen the start
        assertFalse(DolphinPatches.savedWide(listOf("!Widescreen", "60 FPS"), listOf("Built-in: 60FPS")))
        assertFalse(DolphinPatches.savedWide(null, null))
        // Dolphin's default-on widescreen fix: on at a fresh start unless saved off
        assertTrue(DolphinPatches.savedWide(null, null, defaults = setOf("Widescreen")))
        assertFalse(DolphinPatches.savedWide(listOf("!Widescreen"), null, defaults = setOf("Widescreen")))
    }

    @Test fun the_launch_shape_comes_from_the_saved_rows() {
        assertTrue(DolphinPatches.launchWide(setOf("widescreen [gamemasterplc]"), null))
        assertTrue(DolphinPatches.launchWide(emptySet(), listOf("Built-in: 16:9 Widescreen#2")))
        assertFalse(DolphinPatches.launchWide(setOf("60 FPS"), listOf("Built-in: 60FPS", "(GameShark) Widescreen")))
    }

    @Test fun a_wii_widescreen_row_says_when_it_waits_for_a_fresh_start() {
        // A fresh start reads only the saved rows: an unsaved switch needs a save first.
        val wideRows = DolphinPatches.SavedRows(patches = listOf("Widescreen"))
        val fourThree = DolphinPatches.WiiLaunchShape(settingWide = false, patchWide = false)
        assertEquals(DolphinPatches.SAVE_THEN_FRESH_NOTE, fourThree.note("Widescreen", nowWide = true))
        assertEquals(DolphinPatches.FRESH_START_NOTE, fourThree.saved(wideRows).note("Widescreen", nowWide = true))
        assertEquals("", fourThree.note("60 FPS", nowWide = true))
        assertEquals("", fourThree.note("Widescreen", nowWide = false))
        // saved wide, then switched back unsaved: the fresh start would still be wide
        assertEquals(DolphinPatches.SAVE_THEN_FRESH_NOTE, fourThree.saved(wideRows).note("Widescreen", nowWide = false))
        val patched = DolphinPatches.WiiLaunchShape(settingWide = false, patchWide = true, saved = wideRows)
        assertEquals(DolphinPatches.SAVE_THEN_FRESH_NOTE, patched.note("Widescreen", nowWide = false))
        assertEquals(DolphinPatches.FRESH_START_NOTE, patched.saved(DolphinPatches.SavedRows()).note("Widescreen", nowWide = false))
        assertEquals("", patched.note("Widescreen", nowWide = true))
        assertEquals(DolphinPatches.SAVE_THEN_FRESH_NOTE, patched.saved(DolphinPatches.SavedRows()).note("Widescreen", nowWide = true))
        // Wii Screen already 16:9: the next start is wide either way.
        assertEquals("", DolphinPatches.WiiLaunchShape(settingWide = true, patchWide = false).note("Widescreen", nowWide = true))
    }

    @Test fun a_default_on_wii_widescreen_patch_counts_as_saved_on() {
        // nothing saved, the default-on fix on, the launch wide: no note
        val shape = DolphinPatches.WiiLaunchShape(settingWide = false, patchWide = true).withDefaults(setOf("Widescreen"))
        assertEquals("", shape.note("Widescreen", nowWide = true))
        // switched off unsaved: a save (its "off" line) is needed first
        assertEquals(DolphinPatches.SAVE_THEN_FRESH_NOTE, shape.note("Widescreen", nowWide = false))
        assertEquals(DolphinPatches.FRESH_START_NOTE, shape.saved(DolphinPatches.SavedRows(patches = listOf("!Widescreen"))).note("Widescreen", nowWide = false))
    }

    @Test fun the_list_is_answered_when_a_wanted_state_differs_from_the_core() {
        val list = Ps2PatchList("G-0", listOf(Ps2PatchGroup("Fix", false, defaultOn = true), Ps2PatchGroup("60 FPS", false)))
        assertFalse(DolphinPatches.resendAfterList(Ps2PatchSet.dolphin(null).withList(list)))
        // a saved "off" for a default-on fix
        assertTrue(DolphinPatches.resendAfterList(Ps2PatchSet.dolphin(listOf("!Fix")).withList(list)))
        assertTrue(DolphinPatches.resendAfterList(Ps2PatchSet.start(setOf("Fix", "60 FPS")).withList(list)))
        assertFalse(DolphinPatches.resendAfterList(Ps2PatchSet.start(setOf("Fix")).withList(list)))
    }

    private val fixAnd60 = Ps2PatchList("G-0", listOf(Ps2PatchGroup("Fix black screen effects", false, defaultOn = true), Ps2PatchGroup("60 FPS", false)))

    @Test fun a_dolphin_save_writes_only_the_changes_from_the_defaults() {
        val set = Ps2PatchSet.dolphin(null).withList(fixAnd60)
        assertEquals(emptyList(), set.savedKeys())
        assertEquals(listOf("60 FPS", "!Fix black screen effects"), set.toggle("60 FPS", true).toggle("Fix black screen effects", false).savedKeys())
    }

    @Test fun a_default_on_fix_added_later_comes_on_despite_a_saved_line() {
        val set = Ps2PatchSet.dolphin(listOf("60 FPS")).withList(fixAnd60)
        assertTrue(set.isOn("Fix black screen effects")); assertTrue(set.isOn("60 FPS"))
    }

    @Test fun a_saved_off_stays_off() {
        val set = Ps2PatchSet.dolphin(listOf("!Fix black screen effects")).withList(fixAnd60)
        assertFalse(set.isOn("Fix black screen effects"))
        assertEquals(listOf("!Fix black screen effects"), set.savedKeys())
        assertTrue(DolphinPatches.resendAfterList(set))
    }

    @Test fun before_the_list_only_the_saved_on_names_go_and_nothing_is_saved() {
        val set = Ps2PatchSet.dolphin(listOf("60 FPS", "!Fix black screen effects"))
        assertEquals(setOf("60 FPS"), set.enabled)
        assertNull(set.savedKeys())
    }

    @Test fun an_empty_saved_value_is_the_defaults() {
        val set = Ps2PatchSet.dolphin(CheatSet.decode("")).withList(fixAnd60)
        assertTrue(set.isOn("Fix black screen effects")); assertFalse(set.isOn("60 FPS"))
    }

    @Test fun the_first_list_holds_the_defaults() {
        // A later list shows what the app sent, not Dolphin's defaults.
        val first = Ps2PatchSet.dolphin(null).withList(fixAnd60).toggle("Fix black screen effects", false)
        val echoed = first.withList(Ps2PatchList("G-0", listOf(Ps2PatchGroup("Fix black screen effects", false), Ps2PatchGroup("60 FPS", false))))
        assertEquals(listOf("!Fix black screen effects"), echoed.savedKeys())
    }

    @Test fun a_name_sent_before_the_list_stays_saved_when_the_list_shows_it_on() {
        val shown = Ps2PatchList("G-0", listOf(Ps2PatchGroup("Fix black screen effects", false, defaultOn = true), Ps2PatchGroup("60 FPS", false, defaultOn = true)))
        assertEquals(listOf("60 FPS"), Ps2PatchSet.dolphin(listOf("60 FPS")).withList(shown).savedKeys())
    }

    @Test fun an_unlisted_saved_name_stays_saved() {
        val set = Ps2PatchSet.dolphin(listOf("Gone", "!Old fix")).withList(fixAnd60)
        assertEquals(listOf("Gone", "!Old fix"), set.savedKeys())
    }
}
