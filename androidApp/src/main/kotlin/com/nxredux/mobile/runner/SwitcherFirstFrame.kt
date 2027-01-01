package com.nxredux.mobile.runner

/**
 * Holds back the first frame of a menu created at [created] (uptime ms) for a running game's Game Switcher, until the
 * switcher is up: else the page it opens over would show for a moment first.
 */
internal class SwitcherFirstFrame(private val created: Long) {
    private var held = false
    private var after = 0

    /** Asked before each frame; [pending]: the game's request is not taken yet. */
    fun waits(pending: Boolean, now: Long): Boolean {
        if (now - created >= MAX_MS) return false
        if (pending) {
            held = true
            after = 0
            return true
        }
        // The request is taken as the switcher's state is set: it is drawn a frame or two later.
        return held && after++ < SETTLE_FRAMES
    }

    private companion object {
        /** A library slow to load: the menu shows itself, and the switcher comes over it. */
        const val MAX_MS = 3_000L
        const val SETTLE_FRAMES = 2
    }
}
