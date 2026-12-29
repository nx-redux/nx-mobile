package com.nxredux.mobile.runner

/**
 * Whether [SwitcherExit] is under way ([opening]) and holds the core ([holding]). The hold outlives the exit while the
 * game is not on screen: a core released there would play its sound and rumble behind the menu. Main thread only.
 */
internal class SwitcherHold {
    /** From the press until the game is off the screen, or the exit is given up. */
    var opening = false
        private set
    /** Until the game plays on: also behind the menu. */
    var holding = false
        private set

    fun begin() { opening = true; holding = true }

    fun stop() { opening = false }

    /** The exit is off; true: the game plays on now. Not [resumed], it does at the next [resume]. */
    fun giveUp(resumed: Boolean): Boolean {
        opening = false
        if (resumed) holding = false
        return resumed
    }

    /** The game's screen resumes; true: it plays on. Not after a mere pause on the way out, nor while [quitting]. */
    fun resume(quitting: Boolean): Boolean {
        if (!holding || opening || quitting) return false
        holding = false
        return true
    }
}
