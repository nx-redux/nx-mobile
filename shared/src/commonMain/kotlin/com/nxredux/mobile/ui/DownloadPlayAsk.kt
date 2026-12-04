package com.nxredux.mobile.ui

import com.nxredux.mobile.library.SystemFolder

/**
 * "Keep Download Play?" over a DS or 3DS console that holds only its Download Play row. Keep and Hide answer it for
 * good; B closes it unanswered, so it comes back on the next visit. [focus]: the lit button, 0 Keep, 1 Hide.
 */
data class DownloadPlayAsk(val tag: String, val focus: Int = 0) {
    val console: String get() = shortName(tag)
    val title: String get() = "Keep Download Play?"
    val text: String get() = "You have no $console games. Keep the $console console here so you can join a friend's Download Play game?"
    /** The notice after Hide: where the switch is. */
    val hidden: String get() = "$console Download Play is off. Turn it back on in Settings → Emulators."

    companion object {
        const val KEEP = "Keep"
        const val HIDE = "Hide"

        /** "DS" or "3DS", as the Emulators page's switches are named. */
        fun shortName(tag: String): String = if (tag == "3DS") "3DS" else "DS"

        /**
         * The console [systems] open as, when it is the one to ask about: a lone DS or 3DS system with no games, whose
         * Download Play is [on] and was never [asked] about.
         */
        fun askFor(systems: List<SystemFolder>, on: (String) -> Boolean, asked: Set<String>): DownloadPlayAsk? {
            val s = systems.singleOrNull() ?: return null
            if (s.unassigned || s.games.isNotEmpty() || s.tag !in TAGS || s.tag in asked || !on(s.tag)) return null
            return DownloadPlayAsk(s.tag)
        }

        val TAGS = listOf("NDS", "3DS")

        /** The Emulators page's label for [tag]'s switch. */
        fun switchLabel(tag: String): String = "${shortName(tag)} Download Play"
    }
}
