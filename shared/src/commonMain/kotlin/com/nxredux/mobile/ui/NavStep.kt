package com.nxredux.mobile.ui



/**
 * How a page change moves on screen: NextUI's folder slides (A in, B out) and its game switcher slide (up, down). Between
 * two Minimal pages a folder morphs instead ([MINIMAL_FORWARD]: the name flies into the new list's title as its names
 * rise in; [MINIMAL_BACK]: the title drops back into its row); a page that isn't Minimal slides ([landing]). Setup's
 * last page hands over to Home in a fade ([SETUP_DONE]).
 */
enum class NavMotion {
    NONE, FORWARD, BACK, SWITCHER_OPEN, SWITCHER_CLOSE, MINIMAL_FORWARD, MINIMAL_BACK, SETUP_DONE;

    /** The slide a Minimal morph falls back to. */
    val slide: NavMotion get() = when (this) { MINIMAL_FORWARD -> FORWARD; MINIMAL_BACK -> BACK; else -> this }
}

/** The last animated page change: [seq] moves only on one, so any other screen change (a refresh, Settings) is instant. */
data class NavStep(val seq: Int = 0, val motion: NavMotion = NavMotion.NONE)
