package com.nxredux.mobile.options

import com.nxredux.mobile.options.ShaderBrowse.Folder
import com.nxredux.mobile.options.ShaderBrowse.Preset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShaderBrowseTest {
    /** The presets at [path] in the level's order: what LEFT / RIGHT step through in a preset's preview. */
    private fun values(presets: List<String>, path: String) = ShaderBrowse.entries(presets, path).filterIsInstance<Preset>().map { it.value }

    private val presets = listOf(
        "crt/crt-geom.glslp", "crt/zfast-crt.glslp", "glsl/lcd-mini.glsl", "handheld/dot.glslp", "interpolation/sharp-bilinear.glslp",
        "nx/line.glslp", "slang/crt/crt-geom.slangp", "slang/crt/crt-guest-advanced-hd.slangp", "slang/edge-smoothing/scalefx/scalefx.slangp",
        "slang/ntsc/ntsc-adaptive.slangp", "xbrz/xbrz-freescale.glslp",
        "User/mine.glslp", "User/shaders_slang/crt/crt-royale.slangp", "User/shaders_slang/crt/shaders/x/deep.slangp",
        "User/shaders_slang/bezel/a.slangp", "User/shaders_slang/stock.slangp", "User/two.glslp", "User/two.slangp",
    )

    @Test fun the_top_level_is_none_the_groups_in_use_and_the_users_folder() {
        val top = ShaderBrowse.entries(presets + "glsl/waterpaint.glsl", "")
        assertEquals(listOf("None", "CRT", "Handheld", "Smoothing", "NTSC", "Effects", "Personal"), top.map { it.label })
        assertEquals(listOf("@CRT", "@Handheld", "@Smoothing", "@NTSC", "@Effects", "User"), top.filterIsInstance<Folder>().map { it.path })
        assertTrue(top.filterIsInstance<Folder>().all { it.info.isNotEmpty() })
        assertEquals(ShaderBrowse.YOURS_INFO, (top.last() as Folder).info)
        assertEquals(listOf("None", "CRT"), ShaderBrowse.entries(listOf("crt/crt-geom.glslp"), "").map { it.label })
        assertEquals(listOf<ShaderBrowse.Entry>(Preset("None", "None")), ShaderBrowse.entries(emptyList(), ""))
    }

    @Test fun a_level_points_at_the_folder_holding_the_shader_in_use() {
        val top = ShaderBrowse.entries(presets, "")
        assertEquals(top.indexOfFirst { it.label == "CRT" }, ShaderBrowse.holding(presets, "", "crt/crt-geom.glslp"))
        assertEquals(top.indexOfFirst { it.label == "Smoothing" }, ShaderBrowse.holding(presets, "", "slang/edge-smoothing/scalefx/scalefx.slangp"))
        assertEquals(top.indexOfFirst { it.label == "Personal" }, ShaderBrowse.holding(presets, "", "User/shaders_slang/crt/shaders/x/deep.slangp"))
        val user = ShaderBrowse.entries(presets, "User")
        assertEquals(user.indexOfFirst { it.label == "shaders_slang" }, ShaderBrowse.holding(presets, "User", "User/shaders_slang/crt/shaders/x/deep.slangp"))
        assertEquals(-1, ShaderBrowse.holding(presets, "", "None"))
        assertEquals(-1, ShaderBrowse.holding(presets, "", "User/gone.glslp"))
        assertEquals(-1, ShaderBrowse.holding(presets, "@CRT", "crt/crt-geom.glslp"))
    }

    @Test fun a_group_lists_each_shader_once_by_name_slang_first() {
        assertEquals(
            listOf(Preset("CRT Geom", "slang/crt/crt-geom.slangp"), Preset("CRT Guest Advanced HD", "slang/crt/crt-guest-advanced-hd.slangp"),
                Preset("Line", "nx/line.glslp"), Preset("zFast CRT", "crt/zfast-crt.glslp")),
            ShaderBrowse.entries(presets, "@CRT"),
        )
        assertEquals(listOf(Preset("ScaleFX", "slang/edge-smoothing/scalefx/scalefx.slangp"), Preset("Sharp Bilinear", "interpolation/sharp-bilinear.glslp"),
            Preset("xBRZ Freescale", "xbrz/xbrz-freescale.glslp")), ShaderBrowse.entries(presets, "@Smoothing"))
        assertEquals(listOf(Preset("Dot", "handheld/dot.glslp"), Preset("LCD Mini", "glsl/lcd-mini.glsl")), ShaderBrowse.entries(presets, "@Handheld"))
        assertEquals(listOf(Preset("NTSC Adaptive", "slang/ntsc/ntsc-adaptive.slangp")), ShaderBrowse.entries(presets, "@NTSC"))
    }

    @Test fun single_file_shaders_and_the_slang_folders_are_sorted_by_what_they_do() {
        val all = listOf("glsl/crt-mini.glsl", "glsl/dmg-perfect.glsl", "glsl/sharp-shimmerless-grid.glsl", "nx/grid.glslp",
            "glsl/pixel_art_AA.glsl", "glsl/stock.glsl", "glsl/waterpaint.glsl", "glsl/unflat-mini.glsl", "glsl/new-one.glsl",
            "slang/scanlines/scanline.slangp", "slang/pixel-art-scaling/pixellate.slangp", "slang/anti-aliasing/aa-shader-4.0.slangp",
            "slang/handheld/retro-v2.slangp")
        fun names(group: String) = ShaderBrowse.entries(all, group).map { it.label }
        assertEquals(listOf("CRT Mini", "Scanline"), names("@CRT"))
        assertEquals(listOf("DMG Perfect", "Grid", "Retro v2", "Sharp Shimmerless Grid"), names("@Handheld"))
        assertEquals(listOf("AA Shader 4.0", "Pixel Art AA", "Pixellate", "Stock"), names("@Smoothing"))
        assertEquals(listOf("New One", "Unflat Mini", "Waterpaint"), names("@Effects"))
        assertTrue(ShaderBrowse.entries(all, "@NX Redux").isEmpty())
    }

    @Test fun the_other_slang_folders_have_a_group_and_names_read_well() {
        val all = listOf("slang/presets/crt-royale-kurozumi.slangp", "slang/dithering/mdapt.slangp", "slang/vhs/ntsc-vcr.slangp",
            "slang/ntsc/ntsc-256px-svideo.slangp", "slang/motionblur/mix_frames.slangp", "slang/misc/night-mode.slangp",
            "slang/handheld/authentic_gbc.slangp", "slang/handheld/agb001.slangp", "slang/handheld/sameboy-lcd.slangp", "slang/crt/crt-gdv-mini.slangp")
        fun names(group: String) = ShaderBrowse.entries(all, group).map { it.label }
        assertEquals(listOf("CRT GDV Mini", "CRT Royale Kurozumi"), names("@CRT"))
        assertEquals(listOf("AGB-001", "Authentic GBC", "SameBoy LCD"), names("@Handheld"))
        assertEquals(listOf("MDAPT"), names("@Smoothing"))
        assertEquals(listOf("NTSC 256px S-Video", "NTSC VCR"), names("@NTSC"))
        assertEquals(listOf("Mix Frames", "Night Mode"), names("@Effects"))
    }

    @Test fun a_group_carries_its_description_as_the_level_s_intro() {
        val crt = ShaderBrowse.entries(presets, "").filterIsInstance<Folder>().first { it.label == "CRT" }
        assertEquals(crt.info, ShaderBrowse.intro("@CRT"))
        assertEquals("", ShaderBrowse.intro("")); assertEquals("", ShaderBrowse.intro("User")); assertEquals("", ShaderBrowse.intro("User/crt"))
    }

    @Test fun the_users_folder_is_browsed_a_level_at_a_time() {
        assertEquals(
            listOf<ShaderBrowse.Entry>(Folder("shaders_slang", "User/shaders_slang"), Preset("mine", "User/mine.glslp"), Preset("two.glslp", "User/two.glslp"),
                Preset("two.slangp", "User/two.slangp")),
            ShaderBrowse.entries(presets, "User"),
        )
        assertEquals(
            listOf(Folder("bezel", "User/shaders_slang/bezel"), Folder("crt", "User/shaders_slang/crt"), Preset("stock", "User/shaders_slang/stock.slangp")),
            ShaderBrowse.entries(presets, "User/shaders_slang"),
        )
        assertEquals(
            listOf(Folder("shaders", "User/shaders_slang/crt/shaders"), Preset("crt-royale", "User/shaders_slang/crt/crt-royale.slangp")),
            ShaderBrowse.entries(presets, "User/shaders_slang/crt"),
        )
        assertTrue(ShaderBrowse.entries(presets, "User/nope").isEmpty())
        assertTrue(ShaderBrowse.entries(presets, "elsewhere").isEmpty())
    }

    @Test fun titles_and_labels() {
        assertEquals("Shader", ShaderBrowse.title(""))
        assertEquals("CRT", ShaderBrowse.title("@CRT"))
        assertEquals("Personal", ShaderBrowse.title("User"))
        assertEquals("crt", ShaderBrowse.title("User/shaders_slang/crt"))
        assertEquals("None", ShaderBrowse.label("None")); assertEquals("None", ShaderBrowse.label(""))
        assertEquals("CRT Guest Advanced HD", ShaderBrowse.label("slang/crt/crt-guest-advanced-hd.slangp"))
        assertEquals("LCD Grid v2", ShaderBrowse.label("slang/handheld/lcd-grid-v2.slangp"))
        assertEquals("AA Shader 4.0", ShaderBrowse.label("glsl/aa-shader-4.0.glsl"))
        assertEquals("Pixel Art AA", ShaderBrowse.label("glsl/pixel_art_AA.glsl"))
        assertEquals("crt-royale", ShaderBrowse.label("User/shaders_slang/crt/crt-royale.slangp"))
    }

    @Test fun the_current_preset_is_itself_or_its_other_format() {
        val geom = Preset("CRT Geom", "slang/crt/crt-geom.slangp")
        assertTrue(ShaderBrowse.isCurrent(geom, "slang/crt/crt-geom.slangp"))
        assertTrue(ShaderBrowse.isCurrent(geom, "crt/crt-geom.glslp"))
        assertFalse(ShaderBrowse.isCurrent(geom, "crt/zfast-crt.glslp"))
        assertFalse(ShaderBrowse.isCurrent(geom, "User/crt/crt-geom.glslp"))
        assertFalse(ShaderBrowse.isCurrent(geom, "None"))
        assertTrue(ShaderBrowse.isCurrent(Preset("None", "None"), ""))
        assertTrue(ShaderBrowse.isCurrent(Preset("mine", "User/mine.glslp"), "User/mine.glslp"))
    }

    @Test fun a_levels_values_are_its_presets_in_order() {
        assertEquals(listOf("slang/crt/crt-geom.slangp", "slang/crt/crt-guest-advanced-hd.slangp", "nx/line.glslp", "crt/zfast-crt.glslp"), values(presets, "@CRT"))
        assertEquals(listOf("None"), values(presets, ""))
    }

    @Test fun names_drop_the_native_tag() {
        assertEquals("CRT Geom", ShaderBrowse.label("slang/crt/crt-geom-native.slangp"))
        assertEquals("CRT Mini", ShaderBrowse.label("glsl/crt-mini-native.glsl"))
        assertEquals("my crt", ShaderBrowse.label("User/crt/my crt (native).slangp"))
        assertEquals(
            listOf<ShaderBrowse.Entry>(
                Preset("crt-native.slangp", "User/crt-native.slangp"), Preset("crt.slangp", "User/crt.slangp"), Preset("lcd", "User/lcd_native.glslp"),
                Preset("x.glslp", "User/x.glslp"), Preset("x.slangp", "User/x.slangp"),
            ),
            ShaderBrowse.entries(listOf("User/crt.slangp", "User/crt-native.slangp", "User/lcd_native.glslp", "User/x.glslp", "User/x.slangp"), "User"),
        )
    }

    @Test fun the_shader_row_tells_apart_a_players_two_shaders_shown_alike() {
        val presets = listOf("User/crt.slangp", "User/crt-native.slangp", "User/sub/crt.slangp")
        assertEquals("crt-native.slangp", ShaderBrowse.label("User/crt-native.slangp", presets))
        assertEquals("crt.slangp", ShaderBrowse.label("User/crt.slangp", presets))
        assertEquals("crt", ShaderBrowse.label("User/sub/crt.slangp", presets))   // alone in its folder
    }

    @Test fun tagged_single_files_keep_their_group_and_formats_still_pair() {
        val tagged = listOf("glsl/crt-mini-native.glsl", "nx/line-native.glslp", "glsl/lcd-mini-native.glsl", "glsl/fast-sharpen.glsl",
            "handheld/lcd3x-native.glslp", "slang/handheld/lcd3x-native.slangp")
        assertEquals(listOf("glsl/crt-mini-native.glsl", "nx/line-native.glslp"), values(tagged, "@CRT"))
        assertEquals(listOf("glsl/lcd-mini-native.glsl", "slang/handheld/lcd3x-native.slangp"), values(tagged, "@Handheld"))
        assertEquals(listOf("glsl/fast-sharpen.glsl"), values(tagged, "@Smoothing"))
        assertTrue(ShaderBrowse.isCurrent(Preset("LCD3x", "slang/handheld/lcd3x-native.slangp"), "handheld/lcd3x-native.glslp"))
    }
}
