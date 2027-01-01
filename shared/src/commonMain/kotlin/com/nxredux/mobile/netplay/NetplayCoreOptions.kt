package com.nxredux.mobile.netplay

/**
 * The core options a lockstep session fixes on both devices: each changes what the game can read (timing, registers,
 * memory, the pad), and neither the synced state nor the handshake carries it. The values are the handheld's
 * (nx-redux `workspace/all/netplay/netplay_core_rules.c`). Options for the picture or the sound only stay the player's.
 * They are set before the core loads and never saved.
 */
object NetplayCoreOptions {
    private val FIXED: Map<String, Map<String, String>> = mapOf(
        // GLideN64's copies to RDRAM put a different image where the game reads it, and its threaded renderer makes that
        // timing-dependent: all off.
        "mupen64plus_next" to mapOf(
            "mupen64plus-cpucore" to "dynamic_recompiler", "mupen64plus-rsp-plugin" to "hle",
            "mupen64plus-Framerate" to "Original", "mupen64plus-virefresh" to "Auto", "mupen64plus-CountPerOp" to "0",
            "mupen64plus-CountPerOpDenomPot" to "0", "mupen64plus-ForceDisableExtraMem" to "False",
            "mupen64plus-IgnoreTLBExceptions" to "False", "mupen64plus-alt-map" to "True",
            "mupen64plus-astick-deadzone" to "15", "mupen64plus-astick-sensitivity" to "100",
            "mupen64plus-r-cbutton" to "C1", "mupen64plus-l-cbutton" to "C2", "mupen64plus-d-cbutton" to "C3",
            "mupen64plus-u-cbutton" to "C4", "mupen64plus-pak1" to "memory", "mupen64plus-pak2" to "none",
            "mupen64plus-pak3" to "none", "mupen64plus-pak4" to "none", "mupen64plus-EnableCopyColorToRDRAM" to "Off",
            "mupen64plus-EnableCopyDepthToRDRAM" to "Off", "mupen64plus-EnableCopyAuxToRDRAM" to "False",
            "mupen64plus-ThreadedRenderer" to "False",
        ),
        // drc_thread: blocks compiled on a second thread run other code meanwhile, for as long as the device takes, so
        // interrupts land at other instructions on each side. memcard2: a card shared by all games is outside the state.
        "pcsx_rearmed" to mapOf(
            "pcsx_rearmed_drc_thread" to "disabled", "pcsx_rearmed_memcard2" to "none",
            "pcsx_rearmed_memcard1" to "libretro", "pcsx_rearmed_region" to "auto", "pcsx_rearmed_bios" to "auto",
            "pcsx_rearmed_drc" to "enabled", "pcsx_rearmed_psxclock" to "auto", "pcsx_rearmed_frameskip_type" to "disabled",
            "pcsx_rearmed_fractional_framerate" to "auto", "pcsx_rearmed_gpu_slow_llists" to "auto",
            "pcsx_rearmed_spu_thread" to "disabled", "pcsx_rearmed_analog_axis_modifier" to "square",
            "pcsx_rearmed_analog_combo" to "l1+r1+select", "pcsx_rearmed_multitap" to "disabled",
            "pcsx_rearmed_icache_emulation" to "enabled", "pcsx_rearmed_exception_emulation" to "disabled",
            "pcsx_rearmed_cd_turbo" to "disabled", "pcsx_rearmed_nocompathacks" to "disabled",
            "pcsx_rearmed_nolddelay" to "disabled", "pcsx_rearmed_nosmccheck" to "disabled",
            "pcsx_rearmed_gteregsunneeded" to "disabled", "pcsx_rearmed_nogteflags" to "disabled",
            "pcsx_rearmed_nostalls" to "disabled",
        ),
        // PGXP and the widescreen hack change what the GTE answers, so what a game culls.
        "swanstation" to mapOf(
            "swanstation_Console_Region" to "Auto", "swanstation_Console_Enable8MBRAM" to "false",
            "swanstation_BIOS_PathNTSCJ" to "scph5500.bin", "swanstation_BIOS_PathNTSCU" to "scph5501.bin",
            "swanstation_BIOS_PathPAL" to "scph5502.bin", "swanstation_BIOS_PatchFastBoot" to "false",
            "swanstation_Main_ApplyGameSettings" to "true", "swanstation_Main_RunaheadFrameCount" to "0",
            "swanstation_CPU_ExecutionMode" to "Recompiler", "swanstation_CPU_Overclock" to "100",
            "swanstation_CPU_RecompilerICache" to "false", "swanstation_CPU_RecompilerBlockLinking" to "true",
            "swanstation_CPU_FastmemMode" to "LUT", "swanstation_CDROM_RegionCheck" to "false",
            "swanstation_CDROM_LoadImagePatches" to "false", "swanstation_CDROM_ReadSpeedup" to "1",
            "swanstation_CDROM_SeekSpeedup" to "1", "swanstation_GPU_ForceNTSCTimings" to "false",
            "swanstation_GPU_WidescreenHack" to "false", "swanstation_GPU_PGXPEnable" to "false",
            "swanstation_Hacks_OldMDECRoutines" to "true", "swanstation_MemoryCards_Card1Type" to "Libretro",
            "swanstation_MemoryCards_Card2Type" to "None", "swanstation_ControllerPorts_MultitapMode" to "Disabled",
            "swanstation_Controller_AnalogCombo" to "3", "swanstation_Controller1_ForceAnalog" to "false",
            "swanstation_Controller2_ForceAnalog" to "false", "swanstation_Controller1_AnalogDPadInDigitalMode" to "true",
            "swanstation_Controller2_AnalogDPadInDigitalMode" to "true", "swanstation_Controller1_AxisScale" to "1.33",
            "swanstation_Controller2_AxisScale" to "1.33",
        ),
        "fceumm" to mapOf(
            "fceumm_region" to "Auto", "fceumm_game_genie" to "disabled", "fceumm_overclocking" to "disabled",
            "fceumm_nospritelimit" to "disabled", "fceumm_up_down_allowed" to "disabled",
            "fceumm_turbo_enable" to "Player 1", "fceumm_turbo_delay" to "3",
        ),
        // audio_interpolation: the DSP hands the interpolated sample back to the game.
        "snes9x" to mapOf(
            "snes9x_region" to "auto", "snes9x_overclock_cycles" to "disabled", "snes9x_overclock_superfx" to "100%",
            "snes9x_superfx_timing" to "compat", "snes9x_reduce_sprite_flicker" to "disabled",
            "snes9x_block_invalid_vram_access" to "enabled", "snes9x_echo_buffer_hack" to "disabled",
            "snes9x_audio_interpolation" to "gaussian", "snes9x_up_down_allowed" to "disabled",
        ),
        "mednafen_supafaust" to mapOf(
            "supafaust_region" to "auto", "supafaust_frame_begin_vblank" to "enabled", "supafaust_run_ahead" to "disabled",
            "supafaust_multitap" to "disabled", "supafaust_cx4_clock_rate" to "100", "supafaust_superfx_clock_rate" to "100",
            "supafaust_superfx_icache" to "disabled",
        ),
        // The renderer, frame skip and sprite limit decide when sprite collisions and overflows are seen.
        "picodrive" to mapOf(
            "picodrive_region" to "Auto", "picodrive_smsmapper" to "Auto", "picodrive_ramcart" to "disabled",
            "picodrive_renderer" to "accurate", "picodrive_frameskip" to "disabled", "picodrive_sprlim" to "disabled",
            "picodrive_smsfm" to "off", "picodrive_sound_rate" to "44100", "picodrive_drc" to "enabled",
            "picodrive_overclk68k" to "disabled",
        ),
        // cart_size: the backup RAM cart is in no state and is not copied, so there is none.
        "genesis_plus_gx" to mapOf(
            "genesis_plus_gx_cart_size" to "disabled", "genesis_plus_gx_system_hw" to "auto",
            "genesis_plus_gx_region_detect" to "auto", "genesis_plus_gx_vdp_mode" to "auto",
            "genesis_plus_gx_bios" to "disabled", "genesis_plus_gx_add_on" to "auto",
            "genesis_plus_gx_lock_on" to "disabled", "genesis_plus_gx_frameskip" to "disabled",
            "genesis_plus_gx_no_sprite_limit" to "disabled", "genesis_plus_gx_overclock" to "100",
            "genesis_plus_gx_force_dtack" to "enabled", "genesis_plus_gx_addr_error" to "enabled",
            "genesis_plus_gx_cd_latency" to "enabled", "genesis_plus_gx_ym2413" to "auto",
            "genesis_plus_gx_ym2413_core" to "mame", "genesis_plus_gx_ym2612" to "mame (ym2612)",
        ),
        // samplerate and fm-interpolation: sound chips are stepped per output sample, and games read their flags.
        // hiscores: written into game RAM on the side that has them. The core lists it only for games that support it.
        "fbneo" to mapOf(
            "fbneo-cpu-speed-adjust" to "100%", "fbneo-force-60hz" to "disabled", "fbneo-fixed-frameskip" to "0",
            "fbneo-diagnostic-input" to "Hold Start", "fbneo-allow-patched-romsets" to "enabled",
            "fbneo-samplerate" to "48000", "fbneo-fm-interpolation" to "4-point 3rd order", "fbneo-analog-speed" to "100%",
            "fbneo-socd" to "3", "fbneo-neogeo-mode" to "DIPSWITCH", "fbneo-memcard-mode" to "disabled",
            "fbneo-hiscores" to "disabled",
        ),
    )

    /** The joiner's copy of the host's Sega CD saves holds one file per region; the host keeps its own files. */
    private val JOINER_ONLY: Map<String, Map<String, String>> = mapOf(
        "genesis_plus_gx" to mapOf("genesis_plus_gx_system_bram" to "per bios"),
    )

    /** Options named after the game (DIP switches, cheats, patches, IC cards): each runs on its own default. */
    private val PER_GAME: Map<String, List<String>> = mapOf(
        "fbneo" to listOf("fbneo-dipswitch-", "fbneo-cheat-", "fbneo-debug-dip-", "fbneo-ips-", "fbneo-romdata-", "fbneo-pgm2-ic-"),
        "fceumm" to listOf("fceumm_dipswitch_"),
    )

    /** What [core] runs with in a session as [role]; empty for a core without lockstep. */
    fun fixed(core: String, role: NetplayRole): Map<String, String> =
        FIXED[core].orEmpty() + if (role == NetplayRole.CLIENT) JOINER_ONLY[core].orEmpty() else emptyMap()

    /** The player's [values] as a session launches with them: [fixed] over them, and no per-game option (the core then uses its default). */
    fun apply(core: String, role: NetplayRole, values: Map<String, String>): Map<String, String> =
        values.filterKeys { !isPerGame(core, it) } + fixed(core, role)

    /** The keys [apply] takes from the player's [values]: a save keeps what the player stored for them. */
    fun unsaved(core: String, role: NetplayRole, values: Map<String, String>): Set<String> =
        fixed(core, role).keys + values.keys.filter { isPerGame(core, it) }

    private fun isPerGame(core: String, key: String): Boolean = PER_GAME[core].orEmpty().any { key.startsWith(it) }
}
