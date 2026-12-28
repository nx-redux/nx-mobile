package com.nxredux.mobile.runner

enum class LoadMode { FILE_DESCRIPTOR, REAL_PATH }

/**
 * How a core switches between OpenGL ES and Vulkan (Display → Graphics API): the core options forced for each,
 * whether they are locked in Emulator Settings, and whether it renders into a swapchain on the bridge's surface (Dolphin).
 */
data class VulkanSwitch(
    val gles: Map<String, String> = emptyMap(),
    val vulkan: Map<String, String> = emptyMap(),
    val lock: Boolean = true,
    val swapchainFrames: Boolean = false,
    /** Process environment the core reads on Vulkan (set before it loads; cleared on any other launch). */
    val vulkanEnv: Map<String, String> = emptyMap(),
    /** More of it on an Adreno GPU running its own driver, not a custom one ([com.nxredux.mobile.options.GraphicsApiOptions.envFor]). */
    val adrenoSystemDriverEnv: Map<String, String> = emptyMap(),
    /**
     * Graphics API "Auto" is Vulkan on an Arm Mali GPU, for a core its OpenGL ES driver runs slower than its Vulkan one
     * (measured on a Mali-G76: PS2 far slower, Wii short of full speed). Not for a core that is as fast on either (N64,
     * PSP, PS1, Dreamcast). The 3DS holds full speed on either there too; it takes Vulkan only with a custom driver.
     */
    val autoOnMali: Boolean = false,
    /**
     * [autoOnMali] only with a custom GPU driver in use. Dolphin on the stock Mali driver draws some games (Mario Kart:
     * Double Dash!!) under a dark blue tint: Mali has no dual-source blending and the stock driver no framebuffer fetch,
     * and Dolphin's Vulkan backend has no other way to blend them. Azahar on the stock driver loses the device in some
     * games (Mario Kart 7, `DeviceLost` at any scale on a Mali-G76). malisx2 runs both; OpenGL ES is right on either.
     */
    val maliNeedsCustomDriver: Boolean = false,
    /**
     * Graphics API "Auto" is Vulkan on a Samsung Xclipse GPU, whose OpenGL ES is ANGLE over Vulkan: for a core it draws
     * wrong (3DS geometry shaders, PS2's God of War II) or slower (GameCube), or as fast either way (PSP, PSX, Dreamcast).
     * Not N64 or Wii, which run slower on Vulkan there (measured on the Tab S10 FE and Galaxy Z Flip 8).
     */
    val autoOnXclipse: Boolean = false,
    /**
     * Graphics API "Auto" is Vulkan on an Adreno GPU with a custom GPU driver in use, OpenGL ES without one. PS2 on
     * Turnip holds full speed where the Adreno's OpenGL ES falls behind (Need for Speed Underground 2's races at about
     * 40 of 60 frames a second on a Retroid Pocket Nova); the stock Vulkan driver is no better than its OpenGL ES.
     */
    val adrenoAutoWithCustomDriver: Boolean = false,
    /**
     * Graphics API "Auto" is Vulkan on an Adreno GPU, whatever its driver. The 3DS's OpenGL ES stutters in heavy games
     * on older Adreno (Super Mario 3D Land, Mario Kart 7 on a Snapdragon 865) where Vulkan, with its shaders built off
     * the render thread, keeps up; Azahar's own Android app uses Vulkan there too.
     */
    val autoOnAdreno: Boolean = false,
    /**
     * The core has no OpenGL ES renderer (Cemu): no Graphics API row, a phone without Vulkan is refused before the core
     * loads, and a Vulkan start failure ends the launch instead of relaunching on OpenGL ES or recording the core.
     */
    val vulkanOnly: Boolean = false,
) {
    /** Auto depends on the GPU: [autoIsVulkan][com.nxredux.mobile.options.GraphicsApiOptions.autoIsVulkan] needs its name. */
    val followsGpu: Boolean get() = autoOnMali || autoOnXclipse || autoOnAdreno || adrenoAutoWithCustomDriver

    /** A custom GPU driver can turn Auto into Vulkan on some GPU ([maliNeedsCustomDriver], [adrenoAutoWithCustomDriver]). */
    val customDriverDecidesAuto: Boolean get() = maliNeedsCustomDriver || adrenoAutoWithCustomDriver
}

data class CoreDescriptor(
    /** minarch's core name (the handheld `.so` basename cut at its last `_`); keys the state/config dirs. */
    val id: String,
    /** The core's file in jniLibs: lib-prefixed, since Android 14 and older extract only lib*.so at install. */
    val libraryFileName: String,
    val extensions: Set<String>,
    val loadMode: LoadMode = LoadMode.FILE_DESCRIPTOR,
    /**
     * Extensions of the files the core opens itself beside a disc, under the disc's name
     * ([com.nxredux.mobile.library.DiscSideFiles]): a launch hands them over with the disc.
     */
    val discSideFiles: Set<String> = emptySet(),
    val defaultOptions: Map<String, String> = emptyMap(),
    /**
     * System-directory files or folders the core reads, relative to the system dir. Their names keep BIOS files out of
     * game lists ([CoreRegistry.biosFileNames]); required ones are [CoreRegistry.requiredBios].
     */
    val biosFiles: List<String> = emptyList(),
    /** Options the core only applies at game start although its labels don't say so; hidden from the in-game menu. */
    val restartOnlyOptions: Set<String> = emptySet(),
    /**
     * The libretro device set on port 0 after the game loads and before its first frame (a core such as flycast plugs
     * no pad in otherwise); null keeps the core's default.
     */
    val controllerPort0: Int? = null,
    /**
     * How many ports the frontend sets when [controllerPort0] is non-null (ignored otherwise): those past the session's
     * players get `RETRO_DEVICE_NONE` ([controllerPortsFor]). flycast finishes its device setup (input descriptors, the
     * VMU slot options) only once all four of its ports are set, as RetroArch does.
     */
    val controllerPortCount: Int = 1,
    /**
     * The players its native controller ports give (local multiplayer, one physical pad each; slot N = port N). No
     * multitap or adapter: pce_fast's is always emulated, so it counts. 1 = a one-player core. See [CoreRegistry.playersFor].
     */
    val players: Int = 1,
    /**
     * Keys of [defaultOptions] the app fixes: hidden from the in-game Core Options page, and a value for them in a `.cfg`
     * is ignored ([com.nxredux.mobile.options.CoreConfig.resolve]'s `forced`), e.g. melonDS DS's layout keys, so nothing
     * fights the frontend's DS screen layouts.
     */
    val lockedOptions: Set<String> = emptySet(),
    /**
     * Single values the app never offers, per option key: skipped when cycling the in-game Core Options page, and a stored
     * one in a `.cfg` is ignored ([com.nxredux.mobile.options.CoreConfig.resolve]'s `hidden`). Values are the core's exact strings.
     * A key needs a [defaultOptions] entry with a value that is not hidden, unless the core's own default is the one wanted.
     */
    val hiddenValues: Map<String, Set<String>> = emptyMap(),
    /**
     * False when the core ignores retro_cheat_set (fbneo, flycast, gearcoleco, ...): code cheats do nothing there, and
     * the in-game menu has no Cheats row unless [ramCheats].
     */
    val cheats: Boolean = true,
    /**
     * For a core with no [cheats]: its database files hold RetroArch RAM patches (handler 1), which the frontend applies
     * to the core's system RAM, so its Cheats row lists those and Cheats & Patches installs its folder.
     */
    val ramCheats: Boolean = false,
    /** The in-game panel's Patches tab: the core lists the game's patch groups and takes `patch:<name>` codes. Null = no tab. */
    val patches: PatchSource? = null,
    /** The system-dir subfolder the core reads its BIOS from (flycast's `<system>/dc/`); empty = the system dir itself. */
    val biosSubdir: String = "",
    /**
     * The core names save files after the content file it is given (flycast's `<content>.A1.bin` VMU): a ROM unpacked
     * from an archive is then named after the archive ([com.nxredux.mobile.library.ArchiveEntries.unpackedName]), so its
     * saves carry the game's stem. Other cores keep the inner file's own name.
     */
    val savesNamedAfterContent: Boolean = false,
    /**
     * The runner never unloads the core's library once it has run a game, so the next game on it finds the core at the
     * same address. gpsp maps its 10.5 MB recompiler cache within 128 MB of its own code once and reuses it; reloaded
     * elsewhere in a busy process it may find no room and cannot start a game.
     */
    val keepLoaded: Boolean = false,
    /**
     * How long one frame may run, until the game's first frame has rendered, before the runner treats the core as hung
     * and closes the game; null = the runner's default, which also applies from the first frame on. For a core whose
     * game start is one long frame that grows with play (what a limit above a minute gives up: CoreWatchdog.LIMIT_MILLIS).
     */
    val hangLimitMillis: Long? = null,
    /**
     * Options whose probed values describe the probe machine, not the core (melonDS DS's firmware and NAND paths, its
     * network interface): never shown or written outside a game ([com.nxredux.mobile.options.EmulatorSettings.page]).
     */
    val offlineHiddenOptions: Set<String> = emptySet(),
    /** How the core switches API under Display → Graphics API; null = no Vulkan path, the console has no row. */
    val vulkan: VulkanSwitch? = null,
    /**
     * Whether the core can rewind (libretro docs feature table). False for cores that don't support it, and for those
     * whose states are too large to snapshot every frame on a phone (Dolphin).
     */
    val rewind: Boolean = true,
    /**
     * Whether the core can save and load states. False: no save-state slots, rows or shortcuts, and no resume point, so
     * Quit only quits and Continue starts the game afresh.
     */
    val saveStates: Boolean = true,
    /** The core reads the libretro mic interface; the app shows the Mic toggle and offers the interface. */
    val microphone: Boolean = false,
    /**
     * The emulator's name as the UI shows it (the core's retro_get_system_info library_name: "Genesis Plus GX", "gpSP").
     * One source for Emulator Settings and Default emulators; the id when unset.
     */
    val name: String = id,
) {
    /**
     * port -> libretro device, in port order, set after load and before the first frame; empty keeps the core's
     * defaults. Ports below [players] (the session's player count) get [controllerPort0]'s device, so player 2+ is
     * plugged in (flycast starts its ports empty; pcsx_rearmed's are digital); the rest up to [controllerPortCount] get NONE.
     */
    fun controllerPortsFor(players: Int): Map<Int, Int> {
        val pad = controllerPort0 ?: return emptyMap()
        return (0 until maxOf(controllerPortCount, players)).associateWith { if (it < players) pad else NONE }
    }

    companion object {
        /** `RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_ANALOG, 1)`: pcsx_rearmed's DualShock (`frontend/libretro.c:869`). */
        const val PS_DUALSHOCK = 517
        /**
         * `RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_ANALOG, 0)`: SwanStation's DualShock (`libretro_host_interface.cpp:207`).
         * Its 517 is the Analog Joystick (flight stick), which starts in analog mode and which most games ignore.
         */
        const val SWANSTATION_DUALSHOCK = 261
        /**
         * `RETRO_DEVICE_JOYPAD`: flycast's Dreamcast controller on port 1. flycast's libretro port state (`device_type[]`)
         * starts at -1, so it plugs no pad in until the frontend sets the port.
         */
        const val JOYPAD = 1
        /** Dolphin's `RETRO_DEVICE_WIIMOTE_SW` (`(2 << 8) | RETRO_DEVICE_JOYPAD`, DolphinLibretro/Input.cpp): a sideways Wiimote. */
        const val WIIMOTE_SIDEWAYS = (2 shl 8) or JOYPAD
        /** Cemu's `RETRO_DEVICE_PRO` (`RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 1)`, CemuLibretro.cpp): a Wii U Pro Controller. */
        const val WIIU_PRO = (2 shl 8) or JOYPAD
        /** `RETRO_DEVICE_NONE`: nothing plugged in. */
        const val NONE = 0
    }
}

/** Where a core's patch list comes from. */
enum class PatchSource {
    /** ARMSX2: the list beside the game's memory card. */
    PS2_CARD,
    /** Dolphin: the list beside the built-in cheats file. */
    DOLPHIN_CHEATS,
}
