package com.nxredux.mobile.runner

import com.nxredux.mobile.options.ShaderOptions
import com.nxredux.mobile.shaders.SlangPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The bundled slang presets are complete: every pass, include and lookup texture a preset names ships with it. */
class BundledSlangTest {
    private val root = listOf("src/main/assets/shaders", "androidApp/src/main/assets/shaders").map(::File).first { it.isDirectory }

    @Test fun every_bundled_slang_preset_parses_and_has_its_textures() {
        val presets = Shaders.presetsIn(root).filter(SlangPreset::isSlang)
        assertTrue("no bundled slang presets found", presets.isNotEmpty())
        for (preset in presets) {
            val chain = SlangPreset.parse(preset) { path -> File(root, path).takeIf { it.isFile }?.readText() }
            assertTrue("$preset has no passes", chain.passes.isNotEmpty())
            for (lut in chain.luts) assertTrue("$preset: ${lut.path} is missing", File(root, lut.path).isFile)
        }
    }

    @Test fun every_replaced_preset_is_gone_and_its_replacement_ships() {
        for ((old, new) in ShaderOptions.REPLACED) {
            assertTrue("$old still ships", !File(root, old).exists())
            assertTrue("$new is missing", File(root, new).isFile)
        }
    }

    @Test fun every_bundled_preset_but_the_full_picture_ones_is_tagged_native() {
        val full = setOf(
            "slang/anti-aliasing/aa-shader-4.0.slangp", "slang/misc/image-adjustment.slangp", "slang/misc/night-mode.slangp",
            "slang/motionblur/mix_frames.slangp", "slang/motionblur/response-time.slangp", "glsl/fast-sharpen.glsl",
            "glsl/colour-mini.glsl", "glsl/barrel-distortion.glsl", "glsl/stock.glsl",
        )
        val presets = Shaders.presetsIn(root)
        assertEquals(69, presets.size)
        assertTrue(presets.containsAll(full))
        for (preset in presets) assertEquals(preset, preset !in full, ShaderOptions.isNativeTagged(preset))
    }

    @Test fun replaced_targets_are_final_names() {
        for (new in ShaderOptions.REPLACED.values) assertFalse(new, new in ShaderOptions.REPLACED)
    }

    @Test fun a_preset_saved_under_its_old_name_is_still_native() {
        assertEquals("slang/crt/crt-geom-native.slangp", ShaderOptions.current("slang/crt/crt-geom.slangp"))
        assertEquals("slang/scanlines/scanline-native.slangp", ShaderOptions.current("glsl/scanline.glsl"))
        assertEquals("nx/line-native.glslp", ShaderOptions.current("nx/line.glslp"))
        assertTrue(ShaderOptions.usesNative(mapOf(ShaderOptions.PRESET to "slang/crt/crt-geom.slangp")))
    }
}
