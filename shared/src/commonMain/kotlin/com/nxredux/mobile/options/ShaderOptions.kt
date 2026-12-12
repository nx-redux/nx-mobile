package com.nxredux.mobile.options

import com.nxredux.mobile.shaders.ShaderParam
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The in-game Shaders page's keys and value rules: one preset key, Shader Input, and one `nx_shader_param_<id>` per pragma
 * parameter.
 */
object ShaderOptions {
    const val PRESET = "nx_shader"
    const val PARAM_PREFIX = "nx_shader_param_"
    const val NONE = "None"
    const val LINE_PRESET = "nx/line-native.glslp"
    const val GRID_PRESET = "nx/grid-native.glslp"
    /** A preset from the home's own `Shaders/` folder, not the bundled set: "User/" and its path there. */
    const val USER_PREFIX = "User/"
    /** Which picture the shader is fed: Auto goes by the preset's file name ([isNativeTagged]). */
    const val INPUT = "nx_shader_input"
    const val INPUT_AUTO = "Auto"
    const val INPUT_NATIVE = "Native"
    const val INPUT_FULL = "Full"
    val INPUT_VALUES = listOf(INPUT_AUTO, INPUT_NATIVE, INPUT_FULL)
    /** Keys read once for migration and dropped on the next Save. */
    val MIGRATED_KEYS: Set<String> = setOf(FrontendOptions.EFFECT)
    private const val MAX_STEPS = 1024

    const val PRESET_LABEL = "Shader"
    const val PRESET_INFO = "Shader preset to run. Screen Sharpness is used where the preset leaves the filter unspecified."
    const val PARAMS_LABEL = "Shader Parameters"
    const val RESET_LABEL = "Reset Parameters"
    const val NO_PARAMS = "No settings for this shader."
    const val RESET_DONE = "Parameters reset."
    const val INPUT_LABEL = "Shader Input"
    const val INPUT_INFO = "Auto gives shaders with \"native\" in their file name the console's own picture, and others the " +
        "full picture at the 3D Resolution. Native and Full choose for every shader."

    private val NATIVE_WORD = Regex("(^|[-_ ()])native($|[-_ ()])", RegexOption.IGNORE_CASE)
    private val NATIVE_TAG = Regex("(^\\(?|[-_ ]*\\(|[-_ ]+)native(\\)|(?=$|[-_ ]))", RegexOption.IGNORE_CASE)

    fun paramKey(id: String): String = PARAM_PREFIX + id
    fun paramId(key: String): String? = if (key.startsWith(PARAM_PREFIX) && key.length > PARAM_PREFIX.length) key.removePrefix(PARAM_PREFIX) else null
    fun isShaderKey(key: String): Boolean = key == PRESET || key == INPUT || paramId(key) != null

    /** Whether [path]'s file name (not its folders) has the word "native": the preset is made for the console's own picture. */
    fun isNativeTagged(path: String): Boolean = NATIVE_WORD.containsMatchIn(path.substringAfterLast('/').substringBeforeLast('.'))

    /** A file name's [stem] as it is shown: the word "native" left out, with its separator or brackets. */
    fun withoutTag(stem: String): String = stem.replace(NATIVE_TAG, "").trim('-', '_', ' ').ifEmpty { stem }

    /** Whether the active preset is fed the console's native picture: Shader Input's choice, on Auto the preset's tag. */
    fun usesNative(values: Map<String, String>): Boolean {
        val preset = preset(values) ?: return false
        return when (values[INPUT]) {
            INPUT_NATIVE -> true
            INPUT_FULL -> false
            else -> isNativeTagged(preset)
        }
    }

    /** Fixed two decimals, rounded half-up, stable for round-tripping through the config file. */
    fun format2(v: Float): String {
        val n = (v * 100f).roundToInt()
        val a = abs(n)
        return (if (n < 0) "-" else "") + (a / 100) + "." + (a % 100).toString().padStart(2, '0')
    }

    /** [path]'s place in the home's `Shaders/` folder, or null for a bundled preset. */
    fun userPath(path: String): String? = path.takeIf { it.startsWith(USER_PREFIX) }?.removePrefix(USER_PREFIX)

    fun presetChoices(presets: List<String>): List<String> = listOf(NONE) + presets.filter { it != NONE }

    /** `min, min+step, …` ending at `max` (appended when the steps don't land on it), at most [MAX_STEPS] entries. */
    fun paramChoices(p: ShaderParam): List<String> {
        if (p.max < p.min) return listOf(format2(p.min))
        if (p.step <= 0f || p.max == p.min) return listOf(format2(p.min), format2(p.max)).distinct()
        val out = ArrayList<String>()
        var i = 0
        while (out.size < MAX_STEPS) {
            val v = p.min + i * p.step
            if (v > p.max + 1e-4f) break
            out += format2(v)
            i++
        }
        val last = format2(p.max)
        if (out.size < MAX_STEPS && out.last() != last) out += last
        return out.distinct()
    }

    fun choices(key: String, presets: List<String>, params: List<ShaderParam>): List<String>? = when {
        key == PRESET -> presetChoices(presets)
        key == INPUT -> INPUT_VALUES
        else -> paramId(key)?.let { id -> params.firstOrNull { it.id == id } }?.let(::paramChoices)
    }

    /**
     * The value [delta] steps from [current] (wrapping). From a number off the parameter's grid (a preset default
     * such as 1000 on a 80, 180, … grid), the nearest choice in [delta]'s direction; from any other unknown value,
     * the first/last. Null for an unknown key.
     */
    fun cycle(key: String, current: String, delta: Int, presets: List<String>, params: List<ShaderParam>): String? {
        val values = choices(key, presets, params) ?: return null
        val number = current.toFloatOrNull()?.takeIf { it.isFinite() }
        if (key != PRESET && delta != 0 && number != null && current !in values) {
            val numbers = values.map { it.toFloat() }
            val i = if (delta > 0) numbers.indexOfFirst { it > number }.takeIf { it >= 0 } ?: 0
            else numbers.indexOfLast { it < number }.takeIf { it >= 0 } ?: values.lastIndex
            return values[i]
        }
        return CoreOptionFilter.cycle(CoreOption(key, current, values = values), delta)
    }

    /**
     * The preset key (default None), a stored Shader Input and every stored parameter key, raw. A config with the retired `nx_screen_effect`
     * ([FrontendOptions.EFFECT]): Line/Grid select the bundled preset when no preset key is stored.
     */
    fun fromConfig(values: Map<String, String>): Map<String, String> {
        val preset = values[PRESET]?.let(::current) ?: when (values[FrontendOptions.EFFECT]) {
            "Line" -> LINE_PRESET
            "Grid" -> GRID_PRESET
            else -> NONE
        }
        return mapOf(PRESET to preset) + values.filterKeys { it == INPUT || paramId(it) != null }
    }

    fun preset(values: Map<String, String>): String? = values[PRESET]?.takeIf { it.isNotEmpty() && it != NONE }?.let(::current)

    /**
     * Bundled presets under an earlier name (GLSL ones that ship as their slang versions only, and those since tagged
     * native), each with the preset that took its place: a game or console saved with one keeps its shader.
     */
    val REPLACED: Map<String, String> = mapOf(
        "crt/crt-easymode.glslp" to "slang/crt/crt-easymode-native.slangp",
        "crt/crt-geom.glslp" to "slang/crt/crt-geom-native.slangp",
        "crt/crt-pi.glslp" to "slang/crt/crt-pi-native.slangp",
        "crt/zfast-crt.glslp" to "slang/crt/zfast-crt-native.slangp",
        "handheld/dot.glslp" to "slang/handheld/dot-native.slangp",
        "handheld/gameboy.glslp" to "slang/handheld/gameboy-native.slangp",
        "handheld/lcd3x.glslp" to "slang/handheld/lcd3x-native.slangp",
        "interpolation/sharp-bilinear.glslp" to "slang/pixel-art-scaling/sharp-bilinear-native.slangp",
        "xbrz/xbrz-freescale.glslp" to "slang/edge-smoothing/xbrz/xbrz-freescale-native.slangp",
        "glsl/aa-shader-4.0.glsl" to "slang/anti-aliasing/aa-shader-4.0.slangp",
        "glsl/bicubic.glsl" to "slang/interpolation/bicubic-native.slangp",
        "glsl/edge1pixel.glsl" to "slang/pixel-art-scaling/edge1pixel-native.slangp",
        "glsl/lcd1x.glsl" to "slang/handheld/lcd1x-native.slangp",
        // The handheld's single-file lcd3x is the older maths (strong scanlines, a faint stripe), not lcd3x.slang's.
        "glsl/lcd3x.glsl" to "slang/handheld/lcd3x-classic-native.slangp",
        "glsl/pixellate.glsl" to "slang/pixel-art-scaling/pixellate-native.slangp",
        "glsl/res-independent-scanlines.glsl" to "slang/scanlines/res-independent-scanlines-native.slangp",
        "glsl/retro-v2.glsl" to "slang/handheld/retro-v2-native.slangp",
        "glsl/scale3x.glsl" to "slang/edge-smoothing/scalenx/scale3x-native.slangp",
        "glsl/scanline.glsl" to "slang/scanlines/scanline-native.slangp",
        "glsl/sharp-bilinear.glsl" to "slang/pixel-art-scaling/sharp-bilinear-native.slangp",
        "glsl/sharp-shimmerless.glsl" to "slang/pixel-art-scaling/sharp-shimmerless-native.slangp",
        "glsl/crt-mini.glsl" to "glsl/crt-mini-native.glsl",
        "glsl/crt-perfect.glsl" to "glsl/crt-perfect-native.glsl",
        "glsl/dmg-mini.glsl" to "glsl/dmg-mini-native.glsl",
        "glsl/dmg-perfect.glsl" to "glsl/dmg-perfect-native.glsl",
        "glsl/lcd-mini.glsl" to "glsl/lcd-mini-native.glsl",
        "glsl/lcd-perfect.glsl" to "glsl/lcd-perfect-native.glsl",
        "glsl/pixel-perfect.glsl" to "glsl/pixel-perfect-native.glsl",
        "glsl/pixel_art_AA.glsl" to "glsl/pixel_art_AA-native.glsl",
        "glsl/sharp-shimmerless-grid.glsl" to "glsl/sharp-shimmerless-grid-native.glsl",
        "glsl/sharp-shimmerless-subpixel-vrgb.glsl" to "glsl/sharp-shimmerless-subpixel-vrgb-native.glsl",
        "glsl/unflat-mini.glsl" to "glsl/unflat-mini-native.glsl",
        "glsl/waterpaint.glsl" to "glsl/waterpaint-native.glsl",
        "nx/grid.glslp" to "nx/grid-native.glslp",
        "nx/line.glslp" to "nx/line-native.glslp",
        "slang/crt/crt-aperture.slangp" to "slang/crt/crt-aperture-native.slangp",
        "slang/crt/crt-consumer.slangp" to "slang/crt/crt-consumer-native.slangp",
        "slang/crt/crt-easymode.slangp" to "slang/crt/crt-easymode-native.slangp",
        "slang/crt/crt-gdv-mini.slangp" to "slang/crt/crt-gdv-mini-native.slangp",
        "slang/crt/crt-geom.slangp" to "slang/crt/crt-geom-native.slangp",
        "slang/crt/crt-guest-advanced-fast.slangp" to "slang/crt/crt-guest-advanced-fast-native.slangp",
        "slang/crt/crt-guest-advanced-hd.slangp" to "slang/crt/crt-guest-advanced-hd-native.slangp",
        "slang/crt/crt-guest-advanced-ntsc.slangp" to "slang/crt/crt-guest-advanced-ntsc-native.slangp",
        "slang/crt/crt-guest-advanced.slangp" to "slang/crt/crt-guest-advanced-native.slangp",
        "slang/crt/crt-hyllian.slangp" to "slang/crt/crt-hyllian-native.slangp",
        "slang/crt/crt-lottes.slangp" to "slang/crt/crt-lottes-native.slangp",
        "slang/crt/crt-mattias.slangp" to "slang/crt/crt-mattias-native.slangp",
        "slang/crt/crt-pi.slangp" to "slang/crt/crt-pi-native.slangp",
        "slang/crt/crt-royale.slangp" to "slang/crt/crt-royale-native.slangp",
        "slang/crt/newpixie-crt.slangp" to "slang/crt/newpixie-crt-native.slangp",
        "slang/crt/zfast-crt.slangp" to "slang/crt/zfast-crt-native.slangp",
        "slang/dithering/gdapt.slangp" to "slang/dithering/gdapt-native.slangp",
        "slang/dithering/mdapt.slangp" to "slang/dithering/mdapt-native.slangp",
        "slang/edge-smoothing/scalefx/scalefx.slangp" to "slang/edge-smoothing/scalefx/scalefx-native.slangp",
        "slang/edge-smoothing/scalenx/scale3x.slangp" to "slang/edge-smoothing/scalenx/scale3x-native.slangp",
        "slang/edge-smoothing/xbrz/xbrz-freescale.slangp" to "slang/edge-smoothing/xbrz/xbrz-freescale-native.slangp",
        "slang/handheld/agb001.slangp" to "slang/handheld/agb001-native.slangp",
        "slang/handheld/authentic_gbc.slangp" to "slang/handheld/authentic_gbc-native.slangp",
        "slang/handheld/dot.slangp" to "slang/handheld/dot-native.slangp",
        "slang/handheld/gameboy-advance-dot-matrix.slangp" to "slang/handheld/gameboy-advance-dot-matrix-native.slangp",
        "slang/handheld/gameboy.slangp" to "slang/handheld/gameboy-native.slangp",
        "slang/handheld/lcd-grid-v2.slangp" to "slang/handheld/lcd-grid-v2-native.slangp",
        "slang/handheld/lcd1x.slangp" to "slang/handheld/lcd1x-native.slangp",
        "slang/handheld/lcd3x-classic.slangp" to "slang/handheld/lcd3x-classic-native.slangp",
        "slang/handheld/lcd3x.slangp" to "slang/handheld/lcd3x-native.slangp",
        "slang/handheld/retro-v2.slangp" to "slang/handheld/retro-v2-native.slangp",
        "slang/handheld/sameboy-lcd.slangp" to "slang/handheld/sameboy-lcd-native.slangp",
        "slang/handheld/zfast-lcd.slangp" to "slang/handheld/zfast-lcd-native.slangp",
        "slang/interpolation/bicubic.slangp" to "slang/interpolation/bicubic-native.slangp",
        "slang/interpolation/jinc2.slangp" to "slang/interpolation/jinc2-native.slangp",
        "slang/ntsc/ntsc-256px-svideo.slangp" to "slang/ntsc/ntsc-256px-svideo-native.slangp",
        "slang/ntsc/ntsc-adaptive.slangp" to "slang/ntsc/ntsc-adaptive-native.slangp",
        "slang/pixel-art-scaling/edge1pixel.slangp" to "slang/pixel-art-scaling/edge1pixel-native.slangp",
        "slang/pixel-art-scaling/pixellate.slangp" to "slang/pixel-art-scaling/pixellate-native.slangp",
        "slang/pixel-art-scaling/sharp-bilinear.slangp" to "slang/pixel-art-scaling/sharp-bilinear-native.slangp",
        "slang/pixel-art-scaling/sharp-shimmerless.slangp" to "slang/pixel-art-scaling/sharp-shimmerless-native.slangp",
        "slang/presets/crt-royale-kurozumi.slangp" to "slang/presets/crt-royale-kurozumi-native.slangp",
        "slang/scanlines/res-independent-scanlines.slangp" to "slang/scanlines/res-independent-scanlines-native.slangp",
        "slang/scanlines/scanline.slangp" to "slang/scanlines/scanline-native.slangp",
        "slang/vhs/ntsc-vcr.slangp" to "slang/vhs/ntsc-vcr-native.slangp",
        "slang/vhs/vhs.slangp" to "slang/vhs/vhs-native.slangp",
    )

    /** The stored preset [value] as it is offered now ([REPLACED]); any other value as it is. */
    fun current(value: String): String = REPLACED[value] ?: value

    /** id → value to upload: the stored value clamped to the range, else the parameter's default. */
    fun paramValues(values: Map<String, String>, params: List<ShaderParam>): Map<String, Float> =
        params.associate { p ->
            // min/max ordered here too: ShaderParam is public, so a hand-built inverted range must not throw.
            val stored = values[paramKey(p.id)]?.toFloatOrNull()?.takeIf { it.isFinite() }
            p.id to (stored?.coerceIn(min(p.min, p.max), max(p.min, p.max)) ?: p.default)
        }

    /** What Save writes: the preset, Shader Input and the active preset's parameters (stored value, else default). */
    fun activeParamEntries(values: Map<String, String>, params: List<ShaderParam>): List<Pair<String, String>> =
        listOf(PRESET to (values[PRESET] ?: NONE), INPUT to (values[INPUT] ?: INPUT_AUTO)) + params.map { p -> paramKey(p.id) to (values[paramKey(p.id)] ?: format2(p.default)) }

    fun resetEntries(params: List<ShaderParam>): List<Pair<String, String>> = params.map { paramKey(it.id) to format2(it.default) }
}
