package com.nxredux.mobile.ui.pad

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Turns pad/keyboard events into presses; held directions auto-repeat through [onRepeat] (default: [onPress]), and
 * with [repeatShoulders] (the main menu, for its jumps by letter) a held L1 / R1 / L2 / R2 too.
 * [menuChord] (the main menu): SELECT and START press on their release, and both held together are MENU, pressed
 * once when the second goes down, neither release pressing anything (a pad with no MENU button opens the context
 * menu so; alone, SELECT and START keep their jobs). With SELECT held, Left / Right step the page's layout through
 * [onLayoutStep] (-1 / +1, once a press), as SELECT + Left / Right steps a DS, 3DS or Wii U game's; nothing else presses.
 */
class InputRouter(
    private val scope: CoroutineScope,
    private val onPress: (NxButton) -> Unit,
    private val initialDelayMs: Long = 400,
    private val repeatMs: Long = 90,
    private val onRepeat: (NxButton) -> Unit = onPress,
    private val menuChord: Boolean = false,
    private val onLayoutStep: ((Int) -> Unit)? = null,
    private val repeatShoulders: Boolean = false,
) {
    private val held = HashMap<NxButton, Job?>()

    /** SELECT / START down now ([menuChord]), and whether they made the chord (their releases then press nothing). */
    private val chordHeld = HashSet<NxButton>()
    private var chordFired = false

    fun onEvent(event: PadEvent) {
        if (menuChord && (event.button == NxButton.SELECT || event.button == NxButton.START)) return onChordKey(event)
        val step = onLayoutStep
        // Downs only: a direction held from before SELECT still needs its release to stop its repeat.
        if (step != null && event is PadEvent.Down && NxButton.SELECT in chordHeld && (event.button == NxButton.LEFT || event.button == NxButton.RIGHT)) {
            chordFired = true
            step(if (event.button == NxButton.RIGHT) 1 else -1)
            return
        }
        when (event) {
            is PadEvent.Down -> {
                // A Down for an already-held button (e.g. a stale hold whose Up was lost)
                // re-arms as a fresh press: drop the stale repeat job, then press again.
                held.remove(event.button)?.cancel()
                onPress(event.button)
                held[event.button] = if (event.button.isDirection || (repeatShoulders && event.button.isShoulder)) scope.launch {
                    delay(initialDelayMs)
                    while (true) { onRepeat(event.button); delay(repeatMs) }
                } else null
            }
            is PadEvent.Up -> held.remove(event.button)?.cancel()
        }
    }

    private fun onChordKey(event: PadEvent) {
        when (event) {
            is PadEvent.Down -> {
                chordHeld += event.button
                if (chordHeld.size == 2 && !chordFired) { chordFired = true; onPress(NxButton.MENU) }
            }
            is PadEvent.Up -> {
                if (!chordHeld.remove(event.button)) return
                if (!chordFired) onPress(event.button)
                if (chordHeld.isEmpty()) chordFired = false
            }
        }
    }

    fun releaseAll() { held.values.forEach { it?.cancel() }; held.clear(); chordHeld.clear(); chordFired = false }
}
