package com.nxredux.mobile.moonlight

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Vibrator
import android.preference.PreferenceManager
import android.util.DisplayMetrics
import android.view.Display
import com.limelight.R
import com.limelight.binding.input.virtual_controller.VirtualControllerConfigurationLoader
import com.limelight.binding.video.MediaCodecHelper
import com.limelight.preferences.GlPreferences
import com.limelight.preferences.PreferenceConfiguration

/**
 * Moonlight's settings as [MoonlightOption]s over the preferences its engine reads
 * ([PreferenceConfiguration.readPreferences], the app's default preferences file), with the same keys, defaults,
 * texts and the same device-dependent rules as Moonlight's own settings screen ([com.limelight.preferences] there):
 * the display's native resolutions and refresh rate join the lists, resolutions and frame rates the display and the
 * decoders cannot do leave them, a resolution or frame rate change resets the bitrate to its default, and an option
 * the device has no hardware for (USB host, a vibrator, motion sensors, HDR10, Picture-in-Picture) is not offered.
 */
@Suppress("DEPRECATION")
class AndroidMoonlightSettings(private val context: Context) : MoonlightSettings {
    private val prefs: SharedPreferences get() = PreferenceManager.getDefaultSharedPreferences(context)
    private val pm: PackageManager get() = context.packageManager
    private fun str(id: Int) = context.getString(id)

    // --- What the device can do ---

    /** What the display and the decoders allow: the lists' native entries, the largest resolution and the highest frame rate. */
    private class Caps(
        val nativeResolutions: List<Pair<String, String>>,   // value, label
        val maxResolutionWidth: Int,                         // 0: unknown
        val maxFps: Float,
        val nativeFps: Int,
        val hdr10: Boolean,
        /** The decoders were asked (the GPU's name was known): without it the sizes they allow are not part of this. */
        val complete: Boolean,
    )

    private var caps: Caps? = null
    private var capsKey = -1

    /**
     * The options as last built, until a preference or the display changes: the settings page asks for every row's value in
     * turn, and building the whole list again for each one would read the preferences and the decoders' limits dozens of times.
     */
    @Volatile private var cached: List<MoonlightOption>? = null
    @Volatile private var cachedKey = -1

    // SharedPreferences keeps its listeners weakly: this field holds the one that drops the cache.
    private val onPrefsChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> cached = null }

    init {
        prefs.registerOnSharedPreferenceChangeListener(onPrefsChanged)
    }

    private fun display(): Display? = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)

    private fun displayKey(display: Display?): Int = display?.mode?.let { it.physicalWidth * it.physicalHeight } ?: 0

    private fun caps(): Caps {
        val display = display()
        // The display's physical size says whether it is another one (a fold opened): the values depend on it.
        val key = displayKey(display)
        caps?.takeIf { capsKey == key }?.let { return it }
        return computeCaps(display).also { if (it.complete) { caps = it; capsKey = key } }
    }

    /**
     * The size of the NX device's top screen on [display] held upright ([MoonlightSplits.layout], the glass the stream is shown
     * in), in even pixels as the encoders need; null on a phone-sized display or with no skin.
     */
    private fun nxScreen(display: Display): Pair<Int, Int>? {
        val metrics = DisplayMetrics()
        display.getRealMetrics(metrics)
        val w = minOf(metrics.widthPixels, metrics.heightPixels)
        val h = maxOf(metrics.widthPixels, metrics.heightPixels)
        if (w <= 0 || w / metrics.density < 600f) return null
        val glass = MoonlightSplits.layout(context, w, h)?.first?.glasses?.firstOrNull { it.id == "menutop" }?.rect ?: return null
        return (glass.width.toInt() / 2 * 2) to (glass.height.toInt() / 2 * 2)
    }

    private fun computeCaps(display: Display?): Caps {
        if (display == null) return Caps(emptyList(), 0, 60f, 0, false, complete = false)
        val native = ArrayList<Pair<String, String>>()
        val have = HashSet(context.resources.getStringArray(R.array.resolution_values).toList())
        fun addNative(width: Int, height: Int, insetsRemoved: Boolean, portrait: Boolean) {
            var name = str(if (insetsRemoved) R.string.resolution_prefix_native_fullscreen else R.string.resolution_prefix_native)
            if (PreferenceConfiguration.isSquarishScreen(width, height)) {
                name += " " + str(if (portrait) R.string.resolution_prefix_native_portrait else R.string.resolution_prefix_native_landscape)
            }
            name += " (${width}x$height)"
            val value = "${width}x$height"
            if (value in have) return
            have += value
            native += value to name
        }
        fun addNativeBoth(width: Int, height: Int, insetsRemoved: Boolean) {
            if (PreferenceConfiguration.isSquarishScreen(width, height)) addNative(height, width, insetsRemoved, true)
            addNative(width, height, insetsRemoved, false)
        }

        // The NX device's top screen, where the stream goes on a tablet-class display held upright (a Fold fully open): a
        // stream of exactly that size fills it edge to edge (a PC with a virtual display renders it; another scales).
        nxScreen(display)?.let { (width, height) ->
            val value = "${width}x$height"
            if (value !in have) { have += value; native += value to "NX screen (${width}x$height)" }
        }

        var maxRes = 0
        var maxFps = display.refreshRate
        // A native resolution with the notch's insets taken out, for those who don't want content behind it.
        var hasInsets = false
        display.cutout?.let { cutout ->
            val widthInsets = cutout.safeInsetLeft + cutout.safeInsetRight
            val heightInsets = cutout.safeInsetBottom + cutout.safeInsetTop
            if (widthInsets != 0 || heightInsets != 0) {
                val metrics = DisplayMetrics()
                display.getRealMetrics(metrics)
                val width = maxOf(metrics.widthPixels - widthInsets, metrics.heightPixels - heightInsets)
                val height = minOf(metrics.widthPixels - widthInsets, metrics.heightPixels - heightInsets)
                addNativeBoth(width, height, false)
                hasInsets = true
            }
        }
        // Every resolution up to the display's is allowed: decoders report nonsense widths on some devices.
        val tv = pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
        for (mode in display.supportedModes) {
            val width = maxOf(mode.physicalWidth, mode.physicalHeight)
            val height = minOf(mode.physicalWidth, mode.physicalHeight)
            // Some TVs report strange values: no native resolution there unless it is above 4K.
            if (!tv || width > 3840 || height > 2160) addNativeBoth(width, height, hasInsets)
            if ((width >= 3840 || height >= 2160) && maxRes < 3840) maxRes = 3840
            else if ((width >= 2560 || height >= 1440) && maxRes < 2560) maxRes = 2560
            else if ((width >= 1920 || height >= 1080) && maxRes < 1920) maxRes = 1920
            if (mode.refreshRate > maxFps) maxFps = mode.refreshRate
        }

        // The decoders' own limits, and which decoder is safe, depend on the GPU's name; the one-time setup of that
        // knowledge must not run before the name is known ([AndroidMoonlight] reads it at start).
        val renderer = GlPreferences.readPreferences(context).glRenderer
        if (renderer.isNotEmpty()) {
            MediaCodecHelper.initialize(context, renderer)
            for (mime in listOf("video/avc", "video/hevc")) {
                val decoder = MediaCodecHelper.findProbableSafeDecoder(mime, -1) ?: continue
                val widths = decoder.getCapabilitiesForType(mime).videoCapabilities?.supportedWidths ?: continue
                // If 720p is not reported as supported, ignore all results from this API.
                if (widths.contains(1280)) {
                    if (widths.contains(3840) && maxRes < 3840) maxRes = 3840
                    else if (widths.contains(1920) && maxRes < 1920) maxRes = 1920
                    else if (maxRes < 1280) maxRes = 1280
                }
            }
        }

        val hdr10 = display.hdrCapabilities?.supportedHdrTypes?.contains(Display.HdrCapabilities.HDR_TYPE_HDR10) == true
        return Caps(native, maxRes, maxFps, Math.round(maxFps), hdr10, complete = renderer.isNotEmpty())
    }

    // --- Building options ---

    private val onOff = listOf(MoonlightValue("false", "Off"), MoonlightValue("true", "On"))

    private fun toggle(key: String, group: MoonlightGroup, title: Int, info: String, default: Boolean, enabled: Boolean = true) =
        MoonlightOption(key, group, str(title), info, onOff, if (prefs.getBoolean(key, default)) 1 else 0, enabled)

    private fun choice(key: String, group: MoonlightGroup, title: Int, info: String, values: List<MoonlightValue>, default: String, enabled: Boolean = true): MoonlightOption {
        val current = prefs.getString(key, default) ?: default
        return MoonlightOption(key, group, str(title), info, values, values.indexOfFirst { it.id == current }, enabled)
    }

    /** An integer option stepping through [steps]; a stored value between them joins the list so it shows and steps from where it is. */
    private fun stepper(key: String, group: MoonlightGroup, title: Int, info: String, steps: List<Int>, current: Int, label: (Int) -> String, enabled: Boolean = true): MoonlightOption {
        val all = (if (current in steps) steps else (steps + current).sorted())
        return MoonlightOption(key, group, str(title), info, all.map { MoonlightValue(it.toString(), label(it)) }, all.indexOf(current), enabled)
    }

    private fun arrayValues(names: Int, values: Int): List<MoonlightValue> {
        val labels = context.resources.getStringArray(names)
        val ids = context.resources.getStringArray(values)
        return ids.indices.map { MoonlightValue(ids[it], labels[it]) }
    }

    override fun options(): List<MoonlightOption> {
        cached?.takeIf { cachedKey == displayKey(display()) }?.let { return it }
        val built = buildOptions()
        // Kept only once the decoders were asked: the lists change when they are.
        if (caps != null) {
            cachedKey = capsKey
            cached = built
        }
        return built
    }

    private fun buildOptions(): List<MoonlightOption> {
        val p = prefs
        val config = PreferenceConfiguration.readPreferences(context)
        val caps = caps()
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        val hasVibrator = vibrator?.hasVibrator() == true
        val touch = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        val usbHost = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
        val shield = pm.hasSystemFeature("com.nvidia.feature.shield")
        val oscOn = p.getBoolean("checkbox_show_onscreen_controls", false)
        val usbDriverOn = p.getBoolean("checkbox_usb_driver", true)
        val mouseEmulationOn = p.getBoolean("checkbox_mouse_emulation", true)
        val vibrateFallbackOn = p.getBoolean("checkbox_vibrate_fallback", false)


        return buildList {
            // --- Video ---
            add(resolutionOption(caps))
            add(fpsOption(caps, config.unlockFps))
            add(textToggle("checkbox_virtual_display", MoonlightGroup.VIDEO, "Virtual display",
                "Ask the PC for a display of its own at the stream's resolution instead of taking over its monitor (needs Apollo; " +
                    "Sunshine and GeForce Experience ignore it). Applies when an app is started, not on a resume.", true))
            add(stepper("seekbar_bitrate_kbps", MoonlightGroup.VIDEO, R.string.title_seekbar_bitrate, str(R.string.summary_seekbar_bitrate),
                BITRATES, config.bitrate, ::bitrateLabel))
            add(choice("frame_pacing", MoonlightGroup.VIDEO, R.string.title_frame_pacing, str(R.string.summary_frame_pacing),
                arrayValues(R.array.video_frame_pacing_names, R.array.video_frame_pacing_values), "latency"))
            add(toggle("checkbox_stretch_video", MoonlightGroup.VIDEO, R.string.title_checkbox_stretch_video,
                "Stretch the video to fill the screen instead of keeping its aspect ratio.", false))

            // --- Audio ---
            add(choice("list_audio_config", MoonlightGroup.AUDIO, R.string.title_audio_config_list, str(R.string.summary_audio_config_list),
                arrayValues(R.array.audio_config_names, R.array.audio_config_values), "2"))
            add(toggle("checkbox_enable_audiofx", MoonlightGroup.AUDIO, R.string.title_checkbox_enable_audiofx, str(R.string.summary_checkbox_enable_audiofx), false))

            // --- Gamepad ---
            add(stepper("seekbar_deadzone", MoonlightGroup.GAMEPAD, R.string.title_seekbar_deadzone, str(R.string.summary_seekbar_deadzone),
                (0..20).toList(), config.deadzonePercentage, ::percent))
            add(toggle("checkbox_multi_controller", MoonlightGroup.GAMEPAD, R.string.title_checkbox_multi_controller, str(R.string.summary_checkbox_multi_controller), true))
            if (usbHost) {
                add(toggle("checkbox_usb_driver", MoonlightGroup.GAMEPAD, R.string.title_checkbox_xb1_driver, str(R.string.summary_checkbox_xb1_driver), true))
                add(toggle("checkbox_usb_bind_all", MoonlightGroup.GAMEPAD, R.string.title_checkbox_usb_bind_all, str(R.string.summary_checkbox_usb_bind_all), false, enabled = usbDriverOn))
            }
            add(toggle("checkbox_mouse_emulation", MoonlightGroup.GAMEPAD, R.string.title_checkbox_mouse_emulation, str(R.string.summary_checkbox_mouse_emulation), true))
            add(choice("analog_scrolling", MoonlightGroup.GAMEPAD, R.string.title_analog_scrolling, str(R.string.summary_analog_scrolling),
                arrayValues(R.array.analog_scrolling_names, R.array.analog_scrolling_values), "right", enabled = mouseEmulationOn))
            if (hasVibrator) {
                add(toggle("checkbox_vibrate_fallback", MoonlightGroup.GAMEPAD, R.string.title_checkbox_vibrate_fallback, str(R.string.summary_checkbox_vibrate_fallback), false))
                if (vibrator!!.hasAmplitudeControl()) {
                    add(stepper("seekbar_vibrate_fallback_strength", MoonlightGroup.GAMEPAD, R.string.title_seekbar_vibrate_fallback_strength,
                        str(R.string.summary_seekbar_vibrate_fallback_strength), (0..200 step 10).toList(), config.vibrateFallbackToDeviceStrength, ::percent,
                        enabled = vibrateFallbackOn))
                }
            }
            add(toggle("checkbox_flip_face_buttons", MoonlightGroup.GAMEPAD, R.string.title_checkbox_flip_face_buttons, str(R.string.summary_checkbox_flip_face_buttons), false))
            add(toggle("checkbox_gamepad_touchpad_as_mouse", MoonlightGroup.GAMEPAD, R.string.title_checkbox_gamepad_touchpad_as_mouse, str(R.string.summary_checkbox_gamepad_touchpad_as_mouse), false))
            // Motion, LED and battery support for gamepads came with Android 12 (S).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(toggle("checkbox_gamepad_motion_sensors", MoonlightGroup.GAMEPAD, R.string.title_checkbox_gamepad_motion_sensors, str(R.string.summary_checkbox_gamepad_motion_sensors), true))
            }
            if (pm.hasSystemFeature(PackageManager.FEATURE_SENSOR_ACCELEROMETER) || pm.hasSystemFeature(PackageManager.FEATURE_SENSOR_GYROSCOPE)) {
                add(toggle("checkbox_gamepad_motion_fallback", MoonlightGroup.GAMEPAD, R.string.title_checkbox_gamepad_motion_fallback, str(R.string.summary_checkbox_gamepad_motion_fallback), false))
            }

            // --- Input ---
            add(toggle("checkbox_touchscreen_trackpad", MoonlightGroup.INPUT, R.string.title_checkbox_touchscreen_trackpad, str(R.string.summary_checkbox_touchscreen_trackpad), true))
            add(toggle("checkbox_mouse_nav_buttons", MoonlightGroup.INPUT, R.string.title_checkbox_mouse_nav_buttons, str(R.string.summary_checkbox_mouse_nav_buttons), false))
            add(textToggle("checkbox_native_touch", MoonlightGroup.INPUT, "Native touch",
                "Send touches on this screen to the PC as real touch input, so touch apps and games work as on a phone (needs Sunshine; " +
                    "a PC without touch support gets mouse clicks instead). Applies while the touchscreen is not a trackpad, and always on " +
                    "the top screen while the bottom screen is a trackpad.", true))
            // Pointer capture (Oreo) is what makes remote desktop mouse mode work; the SHIELD's raw mouse input does not need it.
            if (!shield) {
                add(toggle("checkbox_absolute_mouse_mode", MoonlightGroup.INPUT, R.string.title_checkbox_absolute_mouse_mode, str(R.string.summary_checkbox_absolute_mouse_mode), false))
            }

            // --- Bottom screen ---
            // A second screen, or a half-folded phone's lower half, becomes a trackpad and a pad of keys while a stream runs.
            if (touch) {
                val panelOn = p.getBoolean("nx_stream_panel", true)
                val skins = STREAM_SKINS.map { MoonlightValue(it.first.name, it.second) }
                add(MoonlightOption(SKIN, MoonlightGroup.BOTTOM_SCREEN, "Controller skin",
                    "The console pad drawn round the stream, as round a game: its buttons and sticks are the PC's controller. " +
                        "Takes effect the next time a stream starts.",
                    skins, skins.indexOfFirst { it.id == p.getString(SKIN, null) }.coerceAtLeast(0)))
                add(textToggle("nx_stream_panel", MoonlightGroup.BOTTOM_SCREEN, "Show the bottom screen while streaming",
                    "On a handheld's second screen, or the lower half of a half-folded phone: a trackpad with left, middle and right buttons " +
                        "and a pad of keyboard buttons and macros. The top screen then touches the PC directly.", true))
                add(stepper("nx_trackpad_speed", MoonlightGroup.BOTTOM_SCREEN, R.string.title_seekbar_bitrate, "How far the pointer moves for a finger's move.",
                    (50..300 step 10).toList(), p.getInt("nx_trackpad_speed", 100), ::percent, enabled = panelOn).copy(title = "Trackpad speed"))
                add(textToggle("nx_trackpad_tap", MoonlightGroup.BOTTOM_SCREEN, "Tap to click",
                    "A quick tap on the trackpad clicks: one finger left, two fingers right, three fingers middle. Tap and then drag to drag.", true, enabled = panelOn))
                add(textToggle("nx_trackpad_natural_scroll", MoonlightGroup.BOTTOM_SCREEN, "Natural scrolling",
                    "Two fingers dragging down move the page down, as on a phone, instead of up, as a mouse wheel does.", false, enabled = panelOn))
            }

            // --- On-screen controls ---
            if (touch) {
                add(toggle("checkbox_show_onscreen_controls", MoonlightGroup.ON_SCREEN, R.string.title_checkbox_show_onscreen_controls, str(R.string.summary_checkbox_show_onscreen_controls), false))
                if (hasVibrator) add(toggle("checkbox_vibrate_osc", MoonlightGroup.ON_SCREEN, R.string.title_checkbox_vibrate_osc, str(R.string.summary_checkbox_vibrate_osc), true, enabled = oscOn))
                add(toggle("checkbox_only_show_L3R3", MoonlightGroup.ON_SCREEN, R.string.title_only_l3r3, str(R.string.summary_only_l3r3), false, enabled = oscOn))
                add(toggle("checkbox_show_guide_button", MoonlightGroup.ON_SCREEN, R.string.title_show_guide_button, str(R.string.summary_show_guide_button), true, enabled = oscOn))
                add(stepper("seekbar_osc_opacity", MoonlightGroup.ON_SCREEN, R.string.title_osc_opacity, str(R.string.summary_osc_opacity),
                    (0..100 step 5).toList(), config.oscOpacity, ::percent, enabled = oscOn))
            }

            // --- Host ---
            add(toggle("checkbox_enable_sops", MoonlightGroup.HOST, R.string.title_checkbox_enable_sops, str(R.string.summary_checkbox_enable_sops), true))
            add(toggle("checkbox_host_audio", MoonlightGroup.HOST, R.string.title_checkbox_host_audio, str(R.string.summary_checkbox_host_audio), false))

            // --- Interface ---
            // Picture-in-Picture: not on Fire OS, where Amazon's guidelines forbid it, nor where the system has none.
            if (pm.hasSystemFeature("android.software.picture_in_picture") && !pm.hasSystemFeature("com.amazon.software.fireos")) {
                add(toggle("checkbox_enable_pip", MoonlightGroup.INTERFACE, R.string.title_checkbox_enable_pip, str(R.string.summary_checkbox_enable_pip), false))
            }

            // --- Advanced ---
            add(toggle("checkbox_unlock_fps", MoonlightGroup.ADVANCED, R.string.title_unlock_fps, str(R.string.summary_unlock_fps), false))
            add(toggle("checkbox_reduce_refresh_rate", MoonlightGroup.ADVANCED, R.string.title_checkbox_reduce_refresh_rate, str(R.string.summary_checkbox_reduce_refresh_rate), false))
            add(toggle("checkbox_disable_warnings", MoonlightGroup.ADVANCED, R.string.title_checkbox_disable_warnings, str(R.string.summary_checkbox_disable_warnings), false))
            add(choice("video_format", MoonlightGroup.ADVANCED, R.string.title_video_format, str(R.string.summary_video_format),
                arrayValues(R.array.video_format_names, R.array.video_format_values), "auto"))
            // HDR needs a display that does HDR10, and not the SHIELD firmware that crashes with it.
            if (caps.hdr10) {
                val broken = PreferenceConfiguration.isShieldAtvFirmwareWithBrokenHdr()
                add(toggle("checkbox_enable_hdr", MoonlightGroup.ADVANCED, R.string.title_enable_hdr,
                    if (broken) "Update the firmware on your NVIDIA SHIELD Android TV to enable HDR" else str(R.string.summary_enable_hdr), false, enabled = !broken))
            }
            add(toggle("checkbox_full_range", MoonlightGroup.ADVANCED, R.string.title_full_range, str(R.string.summary_full_range), false))
            add(toggle("checkbox_enable_perf_overlay", MoonlightGroup.ADVANCED, R.string.title_enable_perf_overlay, str(R.string.summary_enable_perf_overlay), false))
            add(toggle("checkbox_enable_post_stream_toast", MoonlightGroup.ADVANCED, R.string.title_enable_post_stream_toast, str(R.string.summary_enable_post_stream_toast), false))
        }
    }

    /** Video resolution: Moonlight's six, the largest the display and decoders cannot do left out, the display's own added. */
    private fun resolutionOption(caps: Caps): MoonlightOption {
        val base = arrayValues(R.array.resolution_names, R.array.resolution_values).filter { v ->
            val max = caps.maxResolutionWidth
            max == 0 || when (v.id) {
                PreferenceConfiguration.RES_4K -> max >= 3840
                PreferenceConfiguration.RES_1440P -> max >= 2560
                PreferenceConfiguration.RES_1080P -> max >= 1920
                else -> true   // 720p and below are never removed
            }
        }
        val values = base + caps.nativeResolutions.map { MoonlightValue(it.first, it.second) }
        val p = prefs
        var current = p.getString("list_resolution", DEFAULT_RESOLUTION) ?: DEFAULT_RESOLUTION
        // A stored resolution that is no longer offered (another display): the next one down, with its default bitrate.
        if (values.none { it.id == current }) {
            current = FALLBACKS[current]?.takeIf { f -> values.any { it.id == f } } ?: PreferenceConfiguration.RES_720P
            p.edit().putString("list_resolution", current).apply()
            resetBitrate(res = current)
        }
        return MoonlightOption(
            "list_resolution", MoonlightGroup.VIDEO, str(R.string.title_resolution_list),
            str(R.string.summary_resolution_list) + if (caps.nativeResolutions.any { it.first == current }) "\n\n" + str(R.string.text_native_res_dialog) else "",
            values, values.indexOfFirst { it.id == current },
        )
    }

    /** Video frame rate: 30 and 60 always, 90 and 120 where the display does them (or with Unlock all frame rates), the display's own added. */
    private fun fpsOption(caps: Caps, unlocked: Boolean): MoonlightOption {
        val base = arrayValues(R.array.fps_names, R.array.fps_values).filter { v ->
            unlocked || when (v.id) {
                "120" -> caps.maxFps >= 118   // some room in case the rate is rounded down
                "90" -> caps.maxFps >= 88
                else -> true
            }
        }
        val nativeFps = caps.nativeFps.takeIf { it != 0 && arrayValues(R.array.fps_names, R.array.fps_values).none { v -> v.id == it.toString() } }
        val values = base + listOfNotNull(nativeFps?.let { MoonlightValue(it.toString(), "${str(R.string.resolution_prefix_native)} ($it ${str(R.string.fps_suffix_fps)})") })
        val p = prefs
        var current = p.getString("list_fps", DEFAULT_FPS) ?: DEFAULT_FPS
        if (values.none { it.id == current }) {
            current = if (current == "120" && values.any { it.id == "90" }) "90" else "60"
            p.edit().putString("list_fps", current).apply()
            resetBitrate(fps = current)
        }
        return MoonlightOption(
            "list_fps", MoonlightGroup.VIDEO, str(R.string.title_fps_list),
            str(R.string.summary_fps_list) + if (nativeFps != null && current == nativeFps.toString()) "\n\n" + str(R.string.text_native_res_dialog) else "",
            values, values.indexOfFirst { it.id == current },
        )
    }

    private fun resetBitrate(res: String? = null, fps: String? = null) {
        val p = prefs
        val r = res ?: p.getString("list_resolution", DEFAULT_RESOLUTION) ?: DEFAULT_RESOLUTION
        val f = fps ?: p.getString("list_fps", DEFAULT_FPS) ?: DEFAULT_FPS
        p.edit().putInt("seekbar_bitrate_kbps", PreferenceConfiguration.getDefaultBitrate(r, f)).apply()
    }

    // --- Changing ---

    override fun set(key: String, valueId: String) {
        val edit = prefs.edit()
        when (key) {
            in STRING_KEYS -> edit.putString(key, valueId)
            in INT_KEYS -> edit.putInt(key, valueId.toIntOrNull() ?: return)
            else -> edit.putBoolean(key, valueId.toBooleanStrictOrNull() ?: return)
        }
        edit.apply()
        // A new resolution or frame rate has its own default bitrate.
        when (key) {
            "list_resolution" -> resetBitrate(res = valueId)
            "list_fps" -> resetBitrate(fps = valueId)
        }
        cached = null
    }

    override fun resetOnScreenControls() {
        context.getSharedPreferences(VirtualControllerConfigurationLoader.OSC_PREFERENCE, Context.MODE_PRIVATE).edit().clear().apply()
    }

    override fun resetStreaming() {
        PreferenceConfiguration.resetStreamingSettings(context)
        cached = null
    }

    private fun percent(v: Int) = "$v%"

    private fun textToggle(key: String, group: MoonlightGroup, title: String, info: String, default: Boolean, enabled: Boolean = true) =
        MoonlightOption(key, group, title, info, onOff, if (prefs.getBoolean(key, default)) 1 else 0, enabled)

    private fun bitrateLabel(kbps: Int): String = if (kbps % 1000 == 0) "${kbps / 1000} Mbps" else "${kbps / 1000.0} Mbps"

    private companion object {
        /** Moonlight's defaults for the two lists (the constants in [PreferenceConfiguration] are not public). */
        const val DEFAULT_RESOLUTION = "1280x720"
        const val DEFAULT_FPS = "60"

        /** The preferences stored as strings and as integers; every other option is a boolean. */
        val STRING_KEYS = setOf(SKIN, "list_resolution", "list_fps", "frame_pacing", "list_audio_config", "analog_scrolling", "video_format")
        val INT_KEYS = setOf("seekbar_bitrate_kbps", "seekbar_deadzone", "seekbar_vibrate_fallback_strength", "seekbar_osc_opacity", "nx_trackpad_speed")

        /** The bitrates to step through, in kbps: Moonlight's range (0.5 to 150 Mbps), in coarser steps as it grows. */
        val BITRATES: List<Int> = buildList {
            add(500)
            addAll((1..20).map { it * 1000 })
            addAll((11..20).map { it * 2000 })
            addAll((9..20).map { it * 5000 })
            addAll((11..15).map { it * 10000 })
        }.distinct().sorted()

        /** Where a resolution the display cannot do falls back to. */
        val FALLBACKS = mapOf(
            PreferenceConfiguration.RES_4K to PreferenceConfiguration.RES_1440P,
            PreferenceConfiguration.RES_1440P to PreferenceConfiguration.RES_1080P,
            PreferenceConfiguration.RES_1080P to PreferenceConfiguration.RES_720P,
        )
    }
}
