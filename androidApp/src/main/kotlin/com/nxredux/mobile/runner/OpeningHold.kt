package com.nxredux.mobile.runner

/**
 * Whether a game's screen waits with its first draw: while a resume's picture ([ResumeCover]) is due and not up yet, as
 * a draw before it shows black between the menu, still on screen under this one, and the picture. [maxMs] after the
 * first ask it draws anyway: a window that never draws takes no input either. Main thread.
 */
internal class OpeningHold(private val maxMs: Long) {
    private var since: Long? = null

    fun holds(coverDue: Boolean, now: Long): Boolean {
        val start = since ?: now.also { since = it }
        return coverDue && now - start < maxMs
    }
}
