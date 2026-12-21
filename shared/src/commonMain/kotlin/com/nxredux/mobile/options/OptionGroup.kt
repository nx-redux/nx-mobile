package com.nxredux.mobile.options

/**
 * Where an app setting (a console row, [ConsoleSettings], or a frontend row, [FrontendOptions.table]) is listed, by what
 * it is for rather than where it comes from: the in-game Options page shows one page per group, Emulator Settings and
 * Game Settings one header per group. A group with no rows for the console is not shown.
 */
enum class OptionGroup(val label: String) {
    /** The picture: scaling, sharpness, overlay, offsets, the DS / 3DS / Wii screens, 3D resolution, Graphics API, Debug HUD. */
    DISPLAY("Display"),
    /**
     * The pad and the console's own controls: Sega pad type, landscape opacity, hiding the pad, 3DS, Wii and Wii U
     * controls.
     */
    CONTROLS("Controls"),
    /** How the game runs: fast forward, rewind (with their audio), Frame Skip, the PS2 BIOS. */
    GAMEPLAY("Gameplay"),
    /** Playing with other devices: DS, 3DS and PSP Local Wireless, Wii U Local Online. */
    MULTIPLAYER("Multiplayer"),
    /** Sound: the resampler, the buffer, filling gaps, the mic button. */
    AUDIO("Audio");

    companion object {
        private val CONTROL_KEYS = setOf(
            PadOptions.SEGA_PAD, FrontendOptions.PAD_LANDSCAPE_OPACITY, FrontendOptions.TOUCH_CONTROLS,
            N3dsOptions.NEW_CONTROLS,
            WiiOptions.CONTROLLER, WiiOptions.MOTION, WiiOptions.POINTER_WIDTH, WiiOptions.POINTER_HEIGHT, WiiOptions.POINTER_OFFSET,
            WiiuOptions.MOTION,
        )
        private val GAMEPLAY_KEYS = setOf(SpeedOptions.MAX_FF, SpeedOptions.FF_AUDIO, SpeedOptions.REWIND, SpeedOptions.REWIND_AUDIO, FrameSkipOptions.KEY, Ps2Options.BIOS)
        private val MULTIPLAYER_KEYS = setOf(NdsOptions.LOCAL_WIRELESS, N3dsOptions.LOCAL_WIRELESS, PspOptions.LOCAL_WIRELESS, WiiuOptions.LOCAL_ONLINE)
        private val AUDIO_KEYS = setOf(AudioOptions.RESAMPLING, AudioOptions.BUFFER, AudioOptions.FILL_GAPS, AudioOptions.MIC_BUTTON)

        /** The group of the setting stored as [key]; the picture rows (every other one) are [DISPLAY]. */
        fun of(key: String): OptionGroup = when (key) {
            in CONTROL_KEYS -> CONTROLS
            in GAMEPLAY_KEYS -> GAMEPLAY
            in MULTIPLAYER_KEYS -> MULTIPLAYER
            in AUDIO_KEYS -> AUDIO
            else -> DISPLAY
        }

        /** [rows] by group, in group order, each keeping the rows' order; groups without rows left out. */
        fun <T> grouped(rows: List<T>, key: (T) -> String): List<Pair<OptionGroup, List<T>>> {
            val by = rows.groupBy { of(key(it)) }
            return entries.mapNotNull { g -> by[g]?.let { g to it } }
        }
    }
}
