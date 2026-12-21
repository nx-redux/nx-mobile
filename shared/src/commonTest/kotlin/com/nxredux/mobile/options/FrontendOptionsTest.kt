package com.nxredux.mobile.options

import com.nxredux.mobile.runner.CoreRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FrontendOptionsTest {
    @Test fun defaults_match_minarch() {
        assertEquals(
            mapOf(
                FrontendOptions.SCALING to "Auto", FrontendOptions.SHARPNESS to "NEAREST", FrontendOptions.OVERLAY to "None",
                FrontendOptions.OFFSET_X to "0", FrontendOptions.OFFSET_Y to "0", FrontendOptions.PAD_LANDSCAPE_OPACITY to "60",
                FrontendOptions.TOUCH_CONTROLS to "Show", FrontendOptions.DEBUG_HUD to "Off", BottomScreenOptions.KEY to "default",
                SpeedOptions.MAX_FF to "4", SpeedOptions.FF_AUDIO to "Off", SpeedOptions.REWIND to "Off", SpeedOptions.REWIND_AUDIO to "Off",
                AudioOptions.RESAMPLING to "High", AudioOptions.BUFFER to "auto", AudioOptions.FILL_GAPS to "auto",
            ),
            FrontendOptions.defaults("GBA"),   // GBA: Bottom screen and the speed rows (as every console)
        )
    }

    @Test fun sharpness_defaults_to_nearest() {
        assertEquals("NEAREST", FrontendOptions.option(FrontendOptions.SHARPNESS)!!.default)
        assertEquals("NEAREST", FrontendOptions.fromConfig(emptyMap())[FrontendOptions.SHARPNESS])
        assertEquals(false, FrontendSettings.parse(emptyMap()).linear)
    }

    @Test fun overlay_defaults_to_none_on_every_console() {
        for (tag in CoreRegistry.tags) {
            assertEquals("None", FrontendOptions.defaults(tag)[FrontendOptions.OVERLAY], tag)
            assertEquals("None", FrontendOptions.fromConfig(emptyMap(), tag)[FrontendOptions.OVERLAY], tag)
        }
        assertNull(FrontendSettings.parse(emptyMap()).overlay)
    }

    @Test fun a_stored_overlay_still_applies() {
        val stored = mapOf(FrontendOptions.OVERLAY to "Aspect - LCD Grid.png")
        assertEquals("Aspect - LCD Grid.png", FrontendOptions.fromConfig(stored, "GBA")[FrontendOptions.OVERLAY])
        assertEquals("Aspect - LCD Grid.png", FrontendSettings.parse(stored).overlay)
        assertEquals("Native.png", FrontendOptions.fromConfig(mapOf(FrontendOptions.OVERLAY to "Native.png"))[FrontendOptions.OVERLAY])
        assertNull(FrontendSettings.parse(mapOf(FrontendOptions.OVERLAY to "None")).overlay)
    }

    @Test fun scaling_defaults_to_auto_for_every_console() {
        for (tag in CoreRegistry.tags) {
            assertEquals("Auto", FrontendOptions.defaults(tag)[FrontendOptions.SCALING], tag)
            assertEquals("Auto", FrontendOptions.fromConfig(emptyMap(), tag)[FrontendOptions.SCALING], tag)
            // Whatever overlay is picked, the scaling default does not follow it.
            assertEquals("Auto", FrontendOptions.fromConfig(mapOf(FrontendOptions.OVERLAY to "Native.png"), tag)[FrontendOptions.SCALING], tag)
        }
        assertEquals(ScreenScaling.AUTO, FrontendSettings.parse(emptyMap()).scaling)
    }

    @Test fun a_stored_scaling_still_applies() {
        for (v in listOf("Auto", "Native", "Aspect", "Fullscreen")) {
            assertEquals(v, FrontendOptions.fromConfig(mapOf(FrontendOptions.SCALING to v), "GBA")[FrontendOptions.SCALING])
        }
        assertEquals(ScreenScaling.NATIVE, FrontendSettings.parse(mapOf(FrontendOptions.SCALING to "Native")).scaling)
        assertEquals(ScreenScaling.FULLSCREEN, FrontendSettings.parse(mapOf(FrontendOptions.SCALING to "Fullscreen")).scaling)
        val sharp = FrontendSettings.parse(mapOf(FrontendOptions.SHARPNESS to "SHARP"))
        assertTrue(sharp.sharp && !sharp.linear)
    }

    @Test fun table_order_labels_and_visual_flags() {
        assertEquals(
            listOf("Screen Scaling", "Screen Sharpness", "Overlay", "Offset screen X", "Offset screen Y", "Pad Opacity (landscape)", "Touch Controls", "Debug HUD"),
            FrontendOptions.table.map { it.label },
        )
        assertEquals(listOf(true, true, true, true, true, false, false, false), FrontendOptions.table.map { it.visual })
        assertEquals(listOf("nx_screen_scaling_v2", "nx_scale_filter", "nx_overlay",
            "nx_screen_offsetx", "nx_screen_offsety", "nx_pad_landscape_opacity", "nx_touch_controls", "nx_debug_hud"), FrontendOptions.table.map { it.key })
    }

    @Test fun offsets_run_from_minus_64_to_64() {
        val offsets = FrontendOptions.choices(FrontendOptions.OFFSET_X, emptyList())
        assertEquals(129, offsets.size)
        assertEquals("-64", offsets.first())
        assertEquals("64", offsets.last())
    }

    @Test fun cycle_wraps_both_ways() {
        assertEquals("Auto", CoreOptionFilter.cycle(FrontendOptions.choices(FrontendOptions.SCALING, emptyList()), "Fullscreen", 1))
        assertEquals("Fullscreen", CoreOptionFilter.cycle(FrontendOptions.choices(FrontendOptions.SCALING, emptyList()), "Auto", -1))
        assertEquals("-64", CoreOptionFilter.cycle(FrontendOptions.choices(FrontendOptions.OFFSET_Y, emptyList()), "64", 1))
    }

    @Test fun cycle_from_a_raw_value_goes_to_first_or_last() {
        assertEquals("Auto", CoreOptionFilter.cycle(FrontendOptions.choices(FrontendOptions.SCALING, emptyList()), "Cropped", 1))
        assertEquals("Fullscreen", CoreOptionFilter.cycle(FrontendOptions.choices(FrontendOptions.SCALING, emptyList()), "Aspect Screen", -1))
    }

    @Test fun overlay_choices_are_none_then_the_files() {
        val files = listOf("Aspect.png", "Native.png")
        assertEquals(listOf("None", "Aspect.png", "Native.png"), FrontendOptions.choices(FrontendOptions.OVERLAY, files))
        assertEquals("Aspect.png", CoreOptionFilter.cycle(FrontendOptions.choices(FrontendOptions.OVERLAY, files), "None", 1))
        assertEquals("None", CoreOptionFilter.cycle(FrontendOptions.choices(FrontendOptions.OVERLAY, files), "Native.png", 1))
    }

    @Test fun cycle_of_an_unknown_key_is_null() {
        assertNull(CoreOptionFilter.cycle(FrontendOptions.choices("gambatte_gb_palette", emptyList()), "x", 1))
    }

    @Test fun from_config_fills_defaults_keeps_raw_values_and_drops_other_keys() {
        val values = FrontendOptions.fromConfig(mapOf(FrontendOptions.SCALING to "Cropped", "gambatte_gb_palette" to "x"))
        assertEquals(FrontendOptions.defaults() + (FrontendOptions.SCALING to "Cropped"), values)
    }

    @Test fun settings_parse_known_values() {
        val s = FrontendSettings.parse(mapOf(
            FrontendOptions.SCALING to "Native", FrontendOptions.SHARPNESS to "NEAREST",
            FrontendOptions.OVERLAY to "Aspect.png", FrontendOptions.OFFSET_X to "-12", FrontendOptions.OFFSET_Y to "64",
            FrontendOptions.DEBUG_HUD to "On",
        ))
        assertEquals(FrontendSettings(ScreenScaling.NATIVE, linear = false, "Aspect.png", -12, 64, debugHud = true), s)
        assertEquals(ScreenScaling.FULLSCREEN, FrontendSettings.parse(mapOf(FrontendOptions.SCALING to "Fullscreen")).scaling)
    }

    @Test fun settings_apply_unknown_values_as_default() {
        val s = FrontendSettings.parse(mapOf(
            FrontendOptions.SCALING to "Cropped", FrontendOptions.SHARPNESS to "Soft",
            FrontendOptions.OVERLAY to "None", FrontendOptions.OFFSET_X to "100", FrontendOptions.OFFSET_Y to "abc",
            FrontendOptions.DEBUG_HUD to "yes",
        ))
        assertEquals(FrontendSettings(), s)
        assertEquals(FrontendSettings(), FrontendSettings.parse(emptyMap()))
        assertEquals(false, FrontendSettings.parse(mapOf(FrontendOptions.SHARPNESS to "Soft")).linear)
        assertEquals(true, FrontendSettings.parse(mapOf(FrontendOptions.SHARPNESS to "LINEAR")).linear)
    }

    @Test fun landscape_pad_opacity_row_follows_the_spec() {
        val row = FrontendOptions.option(FrontendOptions.PAD_LANDSCAPE_OPACITY)!!
        assertEquals("nx_pad_landscape_opacity", row.key)
        assertEquals("Pad Opacity (landscape)", row.label)
        assertEquals(listOf("100", "60", "40", "25"), row.values)
        assertEquals(listOf("100%", "60%", "40%", "25%"), row.valueLabels)
        assertEquals("60", row.default)
        assertEquals("How opaque the on-screen buttons are in landscape,\nwhere they sit over the game. Portrait keeps its own band.", row.info)
        assertEquals(false, row.visual)
        // Every console gets it, the DS included.
        assertEquals("60", FrontendOptions.defaults("GBA")[FrontendOptions.PAD_LANDSCAPE_OPACITY])
        assertEquals("60", FrontendOptions.defaults("NDS")[FrontendOptions.PAD_LANDSCAPE_OPACITY])
    }

    @Test fun landscape_pad_opacity_maps_to_alpha_and_falls_back_to_60() {
        fun alpha(v: String?) = FrontendSettings.parse(if (v == null) emptyMap() else mapOf(FrontendOptions.PAD_LANDSCAPE_OPACITY to v)).padLandscapeAlpha
        assertEquals(1.0f, alpha("100"))
        assertEquals(0.6f, alpha("60"))
        assertEquals(0.4f, alpha("40"))
        assertEquals(0.25f, alpha("25"))
        assertEquals(0.6f, alpha(null))   // the default (60%)
        assertEquals(0.6f, alpha("50"))
        assertEquals(0.6f, alpha("abc"))
        assertEquals(0.6f, FrontendSettings().padLandscapeAlpha)
    }

    @Test fun keys_use_the_nx_prefix() {
        assertEquals("nx_screen_scaling_v2", FrontendOptions.SCALING)
        assertEquals("nx_screen_scaling", FrontendOptions.SCALING_V1)
        assertEquals("nx_scale_filter", FrontendOptions.SHARPNESS)
        assertEquals("nx_overlay", FrontendOptions.OVERLAY)
        assertEquals("nx_screen_offsetx", FrontendOptions.OFFSET_X)
        assertEquals("nx_screen_offsety", FrontendOptions.OFFSET_Y)
        assertEquals("nx_debug_hud", FrontendOptions.DEBUG_HUD)
    }

    @Test fun both_prefixes_are_frontend_keys_and_only_minarch_is_legacy() {
        assertEquals(true, FrontendOptions.isFrontendKey("nx_shader"))
        assertEquals(true, FrontendOptions.isFrontendKey("minarch_cpu_speed"))
        assertEquals(false, FrontendOptions.isFrontendKey("gambatte_gb_colorization"))
        assertEquals(true, FrontendOptions.isLegacyKey("minarch_overlay"))
        assertEquals(false, FrontendOptions.isLegacyKey("nx_overlay"))
    }

    @Test fun migrate_keys_renames_minarch_unless_nx_exists() {
        val migrated = FrontendOptions.migrateKeys(
            mapOf("minarch_overlay" to "Aspect.png", "minarch_scale_filter" to "LINEAR", "nx_scale_filter" to "NEAREST", "core_x" to "1"),
        )
        assertEquals(mapOf("nx_overlay" to "Aspect.png", "nx_scale_filter" to "NEAREST", "core_x" to "1"), migrated)
        assertEquals("nx_screen_effect", FrontendOptions.migrateKey("minarch_screen_effect"))
        assertEquals("gambatte_x", FrontendOptions.migrateKey("gambatte_x"))
    }

    @Test fun handheld_speed_and_rewind_keys_never_reach_the_speed_rows() {
        val handheld = mapOf(
            "minarch_max_ff_speed" to "8", "minarch__ff_audio" to "On", "minarch_ff_audio" to "On",
            "minarch_rewind" to "On", "minarch_rewind_enable" to "1", "minarch_rewind_audio" to "On", "minarch_rewind_buffer_mb" to "64",
        )
        assertEquals(emptyMap(), FrontendOptions.migrateKeys(handheld))
        handheld.keys.forEach { k ->
            assertEquals(k, FrontendOptions.migrateKey(k))
            assertEquals(true, FrontendOptions.droppedOnSave(k), k)
        }
    }

    @Test fun a_locked_handheld_line_locks_no_speed_row() {
        val cfg = CoreConfig.parse("-minarch_max_ff_speed = 8\n-minarch_rewind = On\n-minarch__ff_audio = On\n")
        val r = CoreConfig.resolve(SpeedOptions.table.associate { it.key to it.default }, cfg, null)
        assertEquals("4", r.values[SpeedOptions.MAX_FF])
        assertEquals("Off", r.values[SpeedOptions.REWIND])
        assertEquals("Off", r.values[SpeedOptions.FF_AUDIO])
        assertEquals(emptySet(), r.locked.intersect(SpeedOptions.table.map { it.key }.toSet()))
    }

    @Test fun core_values_drop_both_prefixes() {
        assertEquals(mapOf("core_x" to "1"), FrontendOptions.coreValues(mapOf("core_x" to "1", "nx_shader" to "None", "minarch_overlay" to "x")))
    }

    @Test fun the_table_has_no_effect_row() {
        assertEquals(listOf(FrontendOptions.SCALING, FrontendOptions.SHARPNESS, FrontendOptions.OVERLAY, FrontendOptions.OFFSET_X, FrontendOptions.OFFSET_Y, FrontendOptions.PAD_LANDSCAPE_OPACITY, FrontendOptions.TOUCH_CONTROLS, FrontendOptions.DEBUG_HUD), FrontendOptions.table.map { it.key })
    }

    @Test fun nx_cheats_is_neither_a_frontend_row_nor_a_core_value() {
        val values = mapOf(FrontendOptions.CHEATS to "a|b", "gambatte_gb_colorization" to "auto")
        assertEquals(null, FrontendOptions.fromConfig(values)[FrontendOptions.CHEATS])
        assertEquals(mapOf("gambatte_gb_colorization" to "auto"), FrontendOptions.coreValues(values))
        assertEquals(true, FrontendOptions.isFrontendKey(FrontendOptions.CHEATS))
    }

    @Test fun the_frontend_page_has_no_ds_rows_but_the_helpers_still_cover_them() {
        assertTrue(FrontendOptions.table.none { it.key.startsWith("nx_nds_") })
        val d = FrontendOptions.defaults("NDS")
        assertNull(d[NdsOptions.LAYOUT_PORTRAIT])   // no stored default: the screen decides
        assertNull(FrontendOptions.fromConfig(emptyMap(), "NDS")[NdsOptions.LAYOUT_PORTRAIT])
        val v = FrontendOptions.fromConfig(mapOf(NdsOptions.BIG_SCREEN to "bottom"), "NDS")
        assertEquals("bottom", v[NdsOptions.BIG_SCREEN])
        assertEquals("Big Screen", FrontendOptions.option(NdsOptions.BIG_SCREEN)?.label)
        assertTrue(NdsOptions.BIG_SCREEN !in FrontendOptions.coreValues(v))
        assertTrue(FrontendOptions.defaults("GBA").keys.none { it.startsWith("nx_nds_") })
    }

    @Test fun untouched_old_aspect_reads_as_auto() {
        val old = mapOf(FrontendOptions.SCALING_V1 to "Aspect")
        assertEquals(ScreenScaling.AUTO, FrontendSettings.parse(old).scaling)
        assertEquals("Auto", FrontendOptions.fromConfig(old)[FrontendOptions.SCALING])
    }

    @Test fun old_native_is_kept() {
        val old = mapOf(FrontendOptions.SCALING_V1 to "Native")
        assertEquals(ScreenScaling.NATIVE, FrontendSettings.parse(old).scaling)
        assertEquals("Native", FrontendOptions.fromConfig(old)[FrontendOptions.SCALING])
    }

    @Test fun new_key_wins() {
        val both = mapOf(FrontendOptions.SCALING_V1 to "Native", FrontendOptions.SCALING to "Aspect")
        assertEquals(ScreenScaling.ASPECT, FrontendSettings.parse(both).scaling)
        assertEquals("Aspect", FrontendOptions.fromConfig(both)[FrontendOptions.SCALING])
    }

    @Test fun missing_reads_auto() {
        assertEquals(ScreenScaling.AUTO, FrontendSettings.parse(emptyMap()).scaling)
        assertEquals("Auto", FrontendOptions.fromConfig(emptyMap())[FrontendOptions.SCALING])
    }

    @Test fun row_default_is_auto() {
        val row = FrontendOptions.option(FrontendOptions.SCALING)!!
        assertEquals("Auto", row.default)
        assertEquals(listOf("Auto", "Native", "Aspect", "Fullscreen"), row.values)
    }

    @Test fun touch_controls_row_follows_the_spec() {
        val row = FrontendOptions.option(FrontendOptions.TOUCH_CONTROLS)!!
        assertEquals("nx_touch_controls", row.key)
        assertEquals("Touch Controls", row.label)
        assertEquals(listOf("Show", "Hide"), row.values)
        assertEquals("Show", row.default)
        assertEquals("Hide removes the on-screen buttons,\nas with a controller connected.\nOpen the menu with Back.", row.info)
        assertEquals(false, row.visual)
        assertEquals("Show", FrontendOptions.defaults("GBA")[FrontendOptions.TOUCH_CONTROLS])
        assertEquals("Show", FrontendOptions.defaults("NDS")[FrontendOptions.TOUCH_CONTROLS])
    }

    @Test fun touch_controls_hide_only_on_its_own_value() {
        fun hidden(v: String?) = FrontendSettings.parse(if (v == null) emptyMap() else mapOf(FrontendOptions.TOUCH_CONTROLS to v)).touchControlsHidden
        assertEquals(true, hidden("Hide"))
        assertEquals(false, hidden("Show"))
        assertEquals(false, hidden(null))
        assertEquals(false, hidden("Off"))
        assertEquals(false, hidden(""))
        assertEquals(false, FrontendSettings().touchControlsHidden)
    }
}
