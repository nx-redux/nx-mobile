package com.nxredux.mobile.cheats

/** Dolphin's Patches tab: the built-in cheat codes that move the frame rate or the aspect, listed by the core beside its cheats file. */
object DolphinPatches {
    const val FRESH_START_NOTE = "Takes effect when the game starts fresh"
    private const val LIST_SUFFIX = ".nx-patches.txt"

    private val WIDESCREEN = Regex("""widescreen|\b16\s*:\s*(9|10)\b""", RegexOption.IGNORE_CASE)
    private val FRAME_RATE = Regex("""\b60\s*(fps|hz)\b|unlock\w*\s+(the\s+)?(frame\s*rate|fps)""", RegexOption.IGNORE_CASE)

    /** Only 60 FPS and widescreen codes belong here; the rest stay with Cheats. */
    fun isPatchCode(desc: String): Boolean = isWidescreen(desc) || FRAME_RATE.containsMatchIn(desc)

    fun isWidescreen(name: String): Boolean = WIDESCREEN.containsMatchIn(name)

    /** The core writes the list next to the game's built-in `.cht`. */
    fun listPath(filesDir: String, romFileName: String): String =
        DolphinCheats.builtInFile(filesDir, romFileName).removeSuffix(".cht") + LIST_SUFFIX
}
