package com.nxredux.mobile.cheats

/**
 * Dolphin's Patches tab: the game's `[OnFrame]` patches, which the core lists beside its cheats file, and the built-in
 * `.cht` codes that move the frame rate or the aspect.
 */
object DolphinPatches {
    const val FRESH_START_NOTE = "Takes effect when the game starts fresh"
    private const val LIST_SUFFIX = ".nx-patches.txt"

    private val WIDESCREEN = Regex("""widescreen|16\s*:\s*(9|10)|aspect\s*ratio""", RegexOption.IGNORE_CASE)
    private val FRAME_RATE = Regex("""60\s*fps|60\s*hz|frame\s*rate""", RegexOption.IGNORE_CASE)

    /** Only 60 FPS and widescreen codes belong here; the rest stay with Cheats. */
    fun isPatchCode(desc: String): Boolean = isWidescreen(desc) || FRAME_RATE.containsMatchIn(desc)

    fun isWidescreen(name: String): Boolean = WIDESCREEN.containsMatchIn(name)

    /** The core writes the list next to the game's built-in `.cht`. */
    fun listPath(filesDir: String, romFileName: String): String =
        DolphinCheats.builtInFile(filesDir, romFileName).removeSuffix(".cht") + LIST_SUFFIX

    /** GameCube: Dolphin's Aspect Ratio, set to Force Wide while a widescreen row is on. */
    const val ASPECT_KEY = "dolphin_aspect_ratio"
    const val FORCE_WIDE = "1"
    /** The core's default, Stretch (assets/core-options/dolphin.json): what a game without a stored value goes back to. */
    private const val CORE_ASPECT = "3"

    /** Whether any widescreen row is on: one of the listed patches ([set]) or of the Patches tab's [codes]. */
    fun wantsWide(set: Ps2PatchSet, codes: List<CheatEntry>): Boolean {
        val listed = set.groups?.map { it.name }?.toSet()
        return set.enabled.any { (listed == null || it in listed) && isWidescreen(it) } || codes.any { it.enabled && isWidescreen(it.desc) }
    }

    fun aspectValue(wide: Boolean, stored: String?): String = if (wide) FORCE_WIDE else stored ?: CORE_ASPECT

    /** Whether the saved rows want 16:9 at launch: the saved patch names and the saved built-in codes' keys ("Built-in: <desc>"). */
    fun launchWide(savedPatches: Collection<String>, savedCheats: List<String>?): Boolean =
        savedPatches.any(::isWidescreen) || savedCheats.orEmpty().any { it.startsWith(DolphinCheats.BUILT_IN) && isWidescreen(it.removePrefix(DolphinCheats.BUILT_IN)) }

    /**
     * The core's list says each patch's state as the core has it, so it needs an answer only where the wanted state
     * differs (a saved "off" for a default-on fix included). Sent only on a changed list, so it cannot loop.
     */
    fun resendAfterList(after: Ps2PatchSet): Boolean = after.groups.orEmpty().any { after.isOn(it.name) != it.defaultOn }

    /**
     * A Wii game's shape at launch: what Wii Screen chose ([settingWide]) and whether a saved widescreen row added 16:9
     * ([patchWide]). The game reads it only at boot, so a widescreen row that would change the next start's shape says so.
     */
    data class WiiLaunchShape(val settingWide: Boolean, val patchWide: Boolean) {
        fun note(name: String, nowWide: Boolean): String =
            if (isWidescreen(name) && !settingWide && nowWide != patchWide) FRESH_START_NOTE else ""
    }
}

