package com.nxredux.mobile.options

import com.nxredux.mobile.options.WiiuOptions.BIG_SCREEN
import com.nxredux.mobile.options.WiiuOptions.LAYOUT_LANDSCAPE
import com.nxredux.mobile.options.WiiuOptions.LAYOUT_PORTRAIT
import com.nxredux.mobile.options.WiiuOptions.LAYOUT_PORTRAIT_CONTROLLER
import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.settings.stepFrom
import com.nxredux.mobile.runner.PadBandRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WiiuOptionsTest {
    @Test fun keys_values_and_defaults() {
        assertEquals("nx_wiiu_layout_portrait", LAYOUT_PORTRAIT)
        assertEquals("nx_wiiu_layout_portrait_controller", LAYOUT_PORTRAIT_CONTROLLER)
        assertEquals("nx_wiiu_layout_landscape", LAYOUT_LANDSCAPE)
        assertEquals("nx_wiiu_big_screen", BIG_SCREEN)
        assertEquals(listOf(LAYOUT_PORTRAIT, LAYOUT_PORTRAIT_CONTROLLER, LAYOUT_LANDSCAPE, BIG_SCREEN), WiiuOptions.table.map { it.key })
        assertEquals(
            mapOf(LAYOUT_PORTRAIT to "single", LAYOUT_PORTRAIT_CONTROLLER to "single", LAYOUT_LANDSCAPE to "single", BIG_SCREEN to "bottom"),
            WiiuOptions.table.associate { it.key to it.default },
        )
        val layouts = listOf("large", "stacked", "single", "pip", "side-by-side")
        for (key in listOf(LAYOUT_PORTRAIT, LAYOUT_PORTRAIT_CONTROLLER, LAYOUT_LANDSCAPE)) assertEquals(layouts, FrontendOptions.option(key)!!.values)
        assertEquals(listOf("top", "bottom"), FrontendOptions.option(BIG_SCREEN)!!.values)
        assertEquals(listOf("TV", "GamePad"), FrontendOptions.option(BIG_SCREEN)!!.valueLabels)
        assertTrue(WiiuOptions.table.all { it.visual && it.valueLabels.size == it.values.size })
    }

    @Test fun motion_controls_is_on_off_and_on_by_default() {
        assertEquals("nx_wiiu_motion", WiiuOptions.MOTION)
        val row = WiiuOptions.motionRow
        assertEquals(WiiuOptions.MOTION, row.key)
        assertEquals("Motion Controls", row.label)
        assertEquals(listOf("on", "off"), row.values)
        assertEquals(listOf("On", "Off"), row.valueLabels)
        assertEquals("on", row.default)
        assertFalse(row.visual)
        assertEquals(OptionGroup.CONTROLS, OptionGroup.of(WiiuOptions.MOTION))
        assertFalse(WiiuOptions.MOTION in WiiuOptions.table.map { it.key })   // not a screen row
    }

    @Test fun motion_controls_is_listed_for_the_wiiu_only() {
        assertTrue(WiiuOptions.MOTION in ConsoleSettings.tableFor("WIIU").map { it.key })
        assertTrue(WiiuOptions.MOTION in ConsoleSettings.all.map { it.key })
        assertFalse(WiiuOptions.MOTION in ConsoleSettings.tableFor("WII").map { it.key })
        assertEquals("on", FrontendOptions.option(WiiuOptions.MOTION)?.default)
    }

    @Test fun motion_controls_is_hidden_without_both_sensors() {
        assertEquals(emptySet(), WiiuOptions.hiddenMotionRows(hasSensors = true))
        assertEquals(setOf(WiiuOptions.MOTION), WiiuOptions.hiddenMotionRows(hasSensors = false))
    }

    @Test fun motion_is_on_unless_turned_off_and_only_with_both_sensors() {
        assertTrue(WiiuOptions.motionOn(null, hasSensors = true))   // the row's default
        assertTrue(WiiuOptions.motionOn("on", hasSensors = true))
        assertFalse(WiiuOptions.motionOn("off", hasSensors = true))
        assertFalse(WiiuOptions.motionOn("on", hasSensors = false))
        assertFalse(WiiuOptions.motionOn(null, hasSensors = false))
    }

    @Test fun cemus_gamepad_motion_follows_the_resolved_row() {
        assertEquals(mapOf("cemu_gamepad_motion" to "enabled"), WiiuOptions.motionOption(true))
        assertEquals(mapOf("cemu_gamepad_motion" to "disabled"), WiiuOptions.motionOption(false))
        assertEquals(mapOf("cemu_gamepad_motion" to "disabled"), WiiuOptions.motionOption(WiiuOptions.motionOn("on", hasSensors = false)))
    }

    @Test fun cemu_starts_with_gamepad_motion_off_so_the_first_frames_on_is_a_change() {
        val launch = com.nxredux.mobile.runner.CoreRegistry.forTag("WIIU")!!.defaultOptions[WiiuOptions.CORE_MOTION]
        assertEquals("disabled", launch)
        assertEquals(launch, WiiuOptions.motionOption(false)[WiiuOptions.CORE_MOTION])
        assertTrue(WiiuOptions.motionOption(WiiuOptions.motionOn(null, hasSensors = true))[WiiuOptions.CORE_MOTION] != launch)
    }

    @Test fun applies_to_the_wiiu_only() {
        assertTrue(WiiuOptions.appliesTo("WIIU"))
        assertTrue(WiiuOptions.appliesTo(" wiiu"))
        assertFalse(WiiuOptions.appliesTo("WII"))
        assertFalse(WiiuOptions.appliesTo("NDS"))
    }

    @Test fun the_layout_shown_is_the_pick_else_the_tv_alone() {
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.layoutShown(emptyMap(), landscape = true, controllerMode = false))
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.layoutShown(emptyMap(), landscape = false, controllerMode = false))
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.layoutShown(emptyMap(), landscape = false, controllerMode = true))
        val picked = mapOf(LAYOUT_PORTRAIT to "pip", LAYOUT_PORTRAIT_CONTROLLER to "single", LAYOUT_LANDSCAPE to "side-by-side")
        assertEquals(NdsLayoutChoice.SIDE_BY_SIDE, WiiuOptions.layoutShown(picked, landscape = true, controllerMode = false))
        assertEquals(NdsLayoutChoice.PIP, WiiuOptions.layoutShown(picked, landscape = false, controllerMode = false))
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.layoutShown(picked, landscape = false, controllerMode = true))
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.layoutShown(mapOf(LAYOUT_LANDSCAPE to "nonsense"), landscape = true, controllerMode = false))
    }

    @Test fun the_layout_chord_steps_the_row_in_use_from_the_layout_shown() {
        // from the default Single screen, both ways round the five, in either orientation
        assertEquals(LAYOUT_LANDSCAPE to "pip", WiiuOptions.cycleLayout(emptyMap(), landscape = true, controllerMode = false, delta = 1))
        assertEquals(LAYOUT_LANDSCAPE to "stacked", WiiuOptions.cycleLayout(emptyMap(), landscape = true, controllerMode = false, delta = -1))
        assertEquals(LAYOUT_PORTRAIT to "pip", WiiuOptions.cycleLayout(emptyMap(), landscape = false, controllerMode = false, delta = 1))
        assertEquals(LAYOUT_PORTRAIT to "stacked", WiiuOptions.cycleLayout(emptyMap(), landscape = false, controllerMode = false, delta = -1))
        // portrait with a controller: its own row, from its pick
        val picked = mapOf(LAYOUT_PORTRAIT_CONTROLLER to "side-by-side", LAYOUT_PORTRAIT to "pip")
        assertEquals(LAYOUT_PORTRAIT_CONTROLLER to "large", WiiuOptions.cycleLayout(picked, landscape = false, controllerMode = true, delta = 1))
        assertEquals(LAYOUT_PORTRAIT to "side-by-side", WiiuOptions.cycleLayout(picked, landscape = false, controllerMode = false, delta = 1))
    }

    @Test fun settings_read_the_big_screen() {
        // until picked: the GamePad on one display (it takes touches), the TV with a second display
        assertEquals(NdsScreen.BOTTOM, WiiuOptions.settings(emptyMap()).big)
        assertEquals(NdsScreen.TOP, WiiuOptions.settings(emptyMap(), secondDisplay = true).big)
        assertEquals(NdsScreen.BOTTOM, WiiuOptions.settings(mapOf(BIG_SCREEN to "bottom"), secondDisplay = true).big)
        assertEquals(NdsScreen.TOP, WiiuOptions.settings(mapOf(BIG_SCREEN to "top")).big)
        // the DS keys are not the Wii U's
        assertEquals(NdsScreen.BOTTOM, WiiuOptions.settings(mapOf(NdsOptions.BIG_SCREEN to "top")).big)
    }

    @Test fun big_screen_unpicked_is_left_out_so_a_second_display_gets_the_tv() {
        // as the app resolves a game's values: an unpicked Big Screen is not filled in with the row's default
        val resolved = FrontendOptions.fromConfig(emptyMap(), "WIIU")
        assertFalse(BIG_SCREEN in resolved)
        assertEquals(NdsScreen.BOTTOM, WiiuOptions.settings(resolved).big)
        assertEquals(NdsScreen.TOP, WiiuOptions.settings(resolved, secondDisplay = true).big)
        assertEquals("top", FrontendOptions.fromConfig(mapOf(BIG_SCREEN to "top"), "WIIU")[BIG_SCREEN])
    }

    @Test fun swap_flips_the_big_screen() {
        assertEquals(BIG_SCREEN to "top", WiiuOptions.swapBigScreen(emptyMap()))
        assertEquals(BIG_SCREEN to "bottom", WiiuOptions.swapBigScreen(emptyMap(), secondDisplay = true))
        assertEquals(BIG_SCREEN to "top", WiiuOptions.swapBigScreen(mapOf(BIG_SCREEN to "bottom")))
        assertEquals("GamePad", NdsOptions.valueLabel(BIG_SCREEN, "bottom"))
    }

    @Test fun the_running_game_shows_only_the_layout_row_in_use() {
        fun shown(view: NdsView) = WiiuOptions.inGameRows(WiiuOptions.table, view).map { it.key }
        assertEquals(listOf(LAYOUT_LANDSCAPE, BIG_SCREEN), shown(NdsView(landscape = true, controllerMode = false)))
        assertEquals(listOf(LAYOUT_PORTRAIT, BIG_SCREEN), shown(NdsView(landscape = false, controllerMode = false)))
        assertEquals(listOf(LAYOUT_PORTRAIT_CONTROLLER, BIG_SCREEN), shown(NdsView(landscape = false, controllerMode = true)))
    }

    @Test fun console_settings_list_the_wiiu_screen_rows() {
        val keys = ConsoleSettings.tableFor("WIIU").map { it.key }
        assertTrue(keys.containsAll(WiiuOptions.table.map { it.key }))
        assertTrue(keys.indexOf(LAYOUT_PORTRAIT) < keys.indexOf(com.nxredux.mobile.runner.Res3dConsole.CEMU.modeKey))
        assertTrue(ConsoleSettings.all.map { it.key }.containsAll(WiiuOptions.table.map { it.key }))
        assertFalse(ConsoleSettings.tableFor("NDS").any { it.key in WiiuOptions.table.map { o -> o.key } })
    }

    @Test fun a_controller_drops_the_band_and_uses_the_controller_row() {
        assertTrue(PadBandRule.controllerLayout("WIIU", portrait = true, controllerNames = listOf("Xbox Wireless Controller")))
        assertFalse(PadBandRule.controllerLayout("WIIU", portrait = false, controllerNames = listOf("Xbox Wireless Controller")))
    }
    @Test fun under_a_skin_only_a_regular_phones_landscape_takes_the_players_layout() {
        val picked = mapOf(LAYOUT_LANDSCAPE to NdsLayoutChoice.SIDE_BY_SIDE.value)
        assertEquals(NdsLayoutChoice.SIDE_BY_SIDE, WiiuOptions.skinLayout(picked, landscape = true, ScreenClass.REGULAR_PHONE))
        // before a pick, the TV alone in the skin's sideways glass
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.skinLayout(emptyMap(), landscape = true, ScreenClass.REGULAR_PHONE))
        for (screen in listOf(ScreenClass.STUBBY_PHONE, ScreenClass.WIDE_TABLET, ScreenClass.NEAR_SQUARE_TABLET))
            assertEquals(null, WiiuOptions.skinLayout(picked, landscape = true, screen), "$screen")
        for (screen in ScreenClass.entries) assertEquals(null, WiiuOptions.skinLayout(picked, landscape = false, screen), "$screen")
    }

    @Test fun the_landscape_default_is_the_tv_alone_with_or_without_a_skin() {
        // a regular phone with the skin shown: the row's default is what the skin's glass draws
        val phoneSkin = WiiuOptions.lockedLayoutRows(true, ScreenClass.REGULAR_PHONE)
        assertTrue(WiiuOptions.skinTakesLandscape(phoneSkin))
        val row = { skin: Boolean -> WiiuOptions.tableFor(skin).single { it.key == LAYOUT_LANDSCAPE }.default }
        assertEquals(NdsLayoutChoice.SINGLE.value, row(true))
        assertEquals(WiiuOptions.skinLayout(emptyMap(), landscape = true, ScreenClass.REGULAR_PHONE)?.value, row(true))
        // and without a skin, on the Fold, on a tablet
        assertEquals(NdsLayoutChoice.SINGLE.value, row(false))
        for (locked in listOf(WiiuOptions.lockedLayoutRows(false, ScreenClass.REGULAR_PHONE), WiiuOptions.lockedLayoutRows(true, ScreenClass.STUBBY_PHONE),
            WiiuOptions.lockedLayoutRows(true, ScreenClass.WIDE_TABLET))) assertFalse(WiiuOptions.skinTakesLandscape(locked), "$locked")
        assertEquals(NdsLayoutChoice.SINGLE.value, WiiuOptions.table.single { it.key == LAYOUT_LANDSCAPE }.default)
    }

    @Test fun the_layout_cycle_starts_from_the_layout_drawn() {
        // unset: from Single screen (as the row and a skin's glass show), with a skin taking the row or not, either way
        val skin = WiiuOptions.skinTakesLandscape(WiiuOptions.lockedLayoutRows(true, ScreenClass.REGULAR_PHONE))
        for (delta in listOf(1, -1)) for (skinLandscape in listOf(skin, false))
            assertEquals(LAYOUT_LANDSCAPE to NdsLayoutChoice.entries.stepFrom(NdsLayoutChoice.SINGLE, delta).value,
                WiiuOptions.cycleLayout(emptyMap(), landscape = true, controllerMode = false, delta = delta, skinLandscape = skinLandscape))
        // a pick is the start wherever
        val picked = mapOf(LAYOUT_LANDSCAPE to NdsLayoutChoice.SINGLE.value)
        assertEquals(LAYOUT_LANDSCAPE to NdsLayoutChoice.entries.stepFrom(NdsLayoutChoice.SINGLE, 1).value,
            WiiuOptions.cycleLayout(picked, landscape = true, controllerMode = false, delta = 1, skinLandscape = skin))
    }

    @Test fun a_game_never_given_a_layout_leaves_it_to_the_screen_and_skin() {
        val values = FrontendOptions.fromConfig(emptyMap(), "WIIU")
        for (key in WiiuOptions.LAYOUT_KEYS) assertFalse(key in values, key)
        assertFalse(WiiuOptions.LAYOUT_PORTRAIT in FrontendOptions.defaults("WIIU"))
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.skinLayout(values, landscape = true, ScreenClass.REGULAR_PHONE))
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.layoutShown(values, landscape = true, controllerMode = false))
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.layoutShown(values, landscape = false, controllerMode = false))
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.layoutShown(values, landscape = false, controllerMode = true))
        val picked = FrontendOptions.fromConfig(mapOf(WiiuOptions.LAYOUT_LANDSCAPE to "single"), "WIIU")
        assertEquals(NdsLayoutChoice.SINGLE, WiiuOptions.skinLayout(picked, landscape = true, ScreenClass.REGULAR_PHONE))
    }

    @Test fun a_skin_locks_the_layout_rows_it_ignores() {
        assertEquals(emptySet(), WiiuOptions.lockedLayoutRows(false, ScreenClass.REGULAR_PHONE))
        assertEquals(setOf(LAYOUT_PORTRAIT), WiiuOptions.lockedLayoutRows(true, ScreenClass.REGULAR_PHONE))
        for (screen in listOf(ScreenClass.STUBBY_PHONE, ScreenClass.WIDE_TABLET, ScreenClass.NEAR_SQUARE_TABLET))
            assertEquals(setOf(LAYOUT_PORTRAIT, LAYOUT_LANDSCAPE), WiiuOptions.lockedLayoutRows(true, screen), "$screen")
    }

    @Test fun localOnlineIsOffUntilTurnedOnAndListedUnderMultiplayer() {
        assertEquals("off", WiiuOptions.localOnlineRow.default)
        assertEquals(false, WiiuOptions.localOnline(emptyMap()))
        assertEquals(true, WiiuOptions.localOnline(mapOf(WiiuOptions.LOCAL_ONLINE to "on")))
        assertTrue(WiiuOptions.localOnlineRow in ConsoleSettings.tableFor("WIIU"))
        assertEquals(OptionGroup.MULTIPLAYER, OptionGroup.of(WiiuOptions.LOCAL_ONLINE))
    }
}
