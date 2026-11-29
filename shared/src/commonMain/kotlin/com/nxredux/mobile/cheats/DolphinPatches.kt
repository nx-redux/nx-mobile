package com.nxredux.mobile.cheats

/**
 * Dolphin's Patches tab: the game's `[OnFrame]` patches, which the core lists beside its cheats file, and the built-in
 * `.cht` codes that move the frame rate or the aspect.
 */
object DolphinPatches {
    const val FRESH_START_NOTE = "Takes effect when the game starts fresh"
    const val SAVE_THEN_FRESH_NOTE = "Takes effect after Save for game and a fresh start"
    const val NEXT_AREA_NOTE = "Takes effect at the next area or a fresh start"
    private const val LIST_SUFFIX = ".nx-patches.txt"

    private val WIDESCREEN = Regex("""widescreen|16\s*:\s*(9|10)|aspect\s*ratio""", RegexOption.IGNORE_CASE)
    private val FRAME_RATE = Regex("""60\s*fps|60\s*hz|frame\s*rate""", RegexOption.IGNORE_CASE)

    /** Only 60 FPS and widescreen codes belong here; the rest stay with Cheats. */
    fun isPatchCode(desc: String): Boolean = isWidescreen(desc) || FRAME_RATE.containsMatchIn(desc)

    fun isWidescreen(name: String): Boolean = WIDESCREEN.containsMatchIn(name)

    /** The core writes the list next to the game's built-in `.cht`. */
    fun listPath(filesDir: String, romFileName: String): String =
        DolphinCheats.builtInFile(filesDir, romFileName).removeSuffix(".cht") + LIST_SUFFIX

    /** Whether any widescreen row is on: one of the listed patches ([set]) or of the Patches tab's [codes]. */
    fun wantsWide(set: Ps2PatchSet, codes: List<CheatEntry>): Boolean {
        val listed = set.groups?.map { it.name }?.toSet()
        return set.enabled.any { (listed == null || it in listed) && isWidescreen(it) } || codes.any { it.enabled && isWidescreen(it.desc) }
    }

    /** Whether the saved rows want 16:9 at launch: the saved patch names and the saved built-in codes' keys ("Built-in: <desc>"). */
    fun launchWide(savedPatches: Collection<String>, savedCheats: List<String>?): Boolean =
        savedPatches.any(::isWidescreen) || savedCheats.orEmpty().any { it.startsWith(DolphinCheats.BUILT_IN) && isWidescreen(it.removePrefix(DolphinCheats.BUILT_IN)) }

    /**
     * [launchWide] of the saved lines as a fresh start reads them: [savedPatches] as [Ps2PatchSet.savedKeys] writes them
     * (a saved "off" never widens), [savedCheats] as [CheatSet.savedFrom] gives them. Those lines are changes from the
     * list's [defaults], which the core turns on by itself, so a default-on patch counts unless saved off.
     */
    fun savedWide(savedPatches: List<String>?, savedCheats: List<String>?, defaults: Set<String> = emptySet()): Boolean {
        val saved = Ps2PatchSet.dolphin(savedPatches)
        val off = saved.savedOff.map(CheatSet::normalise).toSet()
        return launchWide(saved.enabled + defaults.filter { CheatSet.normalise(it) !in off }, savedCheats)
    }

    /** The saved patch and cheat lines a fresh start reads ([savedWide]); null where none is saved. */
    data class SavedRows(val patches: List<String>? = null, val cheats: List<String>? = null)

    /**
     * The core's list says each patch's state as the core has it, so it needs an answer only where the wanted state
     * differs (a saved "off" for a default-on fix included). Sent only on a changed list, so it cannot loop.
     */
    fun resendAfterList(after: Ps2PatchSet): Boolean = after.groups.orEmpty().any { after.isOn(it.name) != it.defaultOn }

    /**
     * A Wii game's shape at launch: what Wii Screen chose ([settingWide]) and whether a saved widescreen row added 16:9
     * ([patchWide]). The game reads it only at boot, so a widescreen row that would change the next start's shape says so.
     * A fresh start reads only the [saved] rows, on top of the list's [defaults], so rows that differ from them say a
     * save is needed first, a switched-back row included.
     */
    data class WiiLaunchShape(
        val settingWide: Boolean,
        val patchWide: Boolean,
        val saved: SavedRows = SavedRows(),
        val defaults: Set<String> = emptySet(),
    ) : LaunchNotes {
        private val savedWide: Boolean get() = savedWide(saved.patches, saved.cheats, defaults)

        fun note(name: String, nowWide: Boolean): String = when {
            !isWidescreen(name) || settingWide -> ""
            nowWide != savedWide -> SAVE_THEN_FRESH_NOTE
            nowWide != patchWide -> FRESH_START_NOTE
            else -> ""
        }

        fun saved(rows: SavedRows): WiiLaunchShape = copy(saved = rows)

        /** The list's default-on names ([Ps2PatchSet.defaults]), known once the core has listed them. */
        fun withDefaults(defaults: Set<String>?): WiiLaunchShape = copy(defaults = defaults.orEmpty())

        override fun groupNote(name: String, on: Boolean, nowWide: Boolean): String = note(name, nowWide)
        override fun codeNote(index: Int, desc: String, on: Boolean, nowWide: Boolean): String = note(desc, nowWide)
    }

    /**
     * A GameCube game's widescreen rows as they were before this session first switched them: listed patches by name,
     * codes by their place in the cheats (a code can share a patch's name). The game widens its view only when it sets
     * up a camera, so a row switched from its launch state says the change waits; Dolphin's own detection then
     * reshapes the picture.
     */
    data class GameCubeSwitches(val groups: Map<String, Boolean> = emptyMap(), val codes: Map<Int, Boolean> = emptyMap()) : LaunchNotes {
        fun group(name: String, wasOn: Boolean): GameCubeSwitches =
            if (!isWidescreen(name) || name in groups) this else copy(groups = groups + (name to wasOn))

        fun code(index: Int, desc: String, wasOn: Boolean): GameCubeSwitches =
            if (!isWidescreen(desc) || index in codes) this else copy(codes = codes + (index to wasOn))

        override fun groupNote(name: String, on: Boolean, nowWide: Boolean): String = note(groups[name], on)
        override fun codeNote(index: Int, desc: String, on: Boolean, nowWide: Boolean): String = note(codes[index], on)

        private fun note(launchOn: Boolean?, on: Boolean) = if (launchOn != null && launchOn != on) NEXT_AREA_NOTE else ""
    }

    /** What a GameCube / Wii game's Patches tab rows say about when a switch shows ([nowWide]: any widescreen row on). */
    sealed interface LaunchNotes {
        fun groupNote(name: String, on: Boolean, nowWide: Boolean): String
        fun codeNote(index: Int, desc: String, on: Boolean, nowWide: Boolean): String
    }
}

