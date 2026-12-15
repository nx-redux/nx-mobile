package com.nxredux.mobile.runner

import android.annotation.SuppressLint
import com.nxredux.mobile.options.SpeedSettings
import com.nxredux.mobile.shortcuts.ShortcutAction
import com.nxredux.mobile.shortcuts.SpeedControl
import com.nxredux.mobile.shortcuts.SpeedEffect
import com.nxredux.mobile.shortcuts.SpeedIndicator
import com.nxredux.mobile.shortcuts.SpeedOutput
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.RewindStatus
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The game's fast forward and rewind: owns the [SpeedControl] the shortcuts drive and puts its [SpeedOutput] on the view
 * ([GLRetroView.fastForward], [GLRetroView.rewinding] and their audio; [GLRetroView.rewindEnabled] from the console's
 * Rewind row). Pause is the view's frameSpeed, which this never touches, so a toggled FF is still on when the menu
 * closes. While rewind is offered, a 100 ms tick reads [GLRetroView.rewindStatus]. Rewinding, EMPTY (latched by the
 * engine until rewinding goes off) ends a toggled rewind ([SpeedControl.onRewindEmpty]), and OFF (no buffer built yet)
 * ends the rewind, as the press did nothing ([SpeedControl.onRewindOff]). UNAVAILABLE at any time (the engine gave up on
 * this game: melonDS DS in DSi mode, a state size that changes, refused serializes) hides rewind for the session
 * ([SpeedControl.onRewindUnavailable]): the tiles and touch buttons follow through [onTiles]. OFF alone is never read
 * as unavailable: it is also the status before the first capture. Around a save state's write or read
 * ([aroundState]) FF and rewind are forced off, then put back. [onTiles] runs when the game panel's tiles
 * ([tiles]) change, whatever changed them (a shortcut, the panel, the buffer running out, a speed row, a session).
 * Main thread, but for [aroundState].
 */
internal class SpeedController(
    private val scope: CoroutineScope,
    /** The tick runs only while this is RESUMED: no wake-ups in the background. */
    private val lifecycle: Lifecycle,
    private val onTiles: () -> Unit = {},
    private val view: () -> GLRetroView?,
) {
    private val control = SpeedControl()
    private var netplay = false
    private var lastTiles: Pair<Boolean, Boolean?>? = null
    private var stateDepth = 0   // save-state reads/writes in flight ([aroundState]); nested ones count
    private var tick: Job? = null

    val output: SpeedOutput get() = control.output

    /** The on-screen mark to draw now (fast forward, rewind, or none): snapshot state the notifications overlay reads. */
    val indicator = androidx.compose.runtime.mutableStateOf<SpeedIndicator?>(null)

    /** The console's (or game's) speed rows, applied live; [canRewind] is the core's. */
    fun configure(s: SpeedSettings, canRewind: Boolean) {
        control.configure(s, canRewind)
        apply()
    }

    /** A shortcut's press or release; [SpeedEffect.AskReset] is the host's to show. */
    fun onAction(a: ShortcutAction, down: Boolean): SpeedEffect? = control.onAction(a, down).also { apply() }

    /**
     * The game panel's Fast forward / Rewind tile: the toggles set directly ([SpeedControl.setToggle]; null leaves one
     * alone), from the tile's live state, so a toggle a binding left on (or one whose binding was removed) goes off here.
     */
    fun setToggle(ff: Boolean? = null, rewind: Boolean? = null) { control.setToggle(ff, rewind); apply() }

    /**
     * What the panel's tiles show: fast forward running, and rewinding (null: no Rewind tile, the core or the console's
     * Rewind row can't, or a session plays). Holds count too, though the panel only shows once they are released.
     */
    fun tiles(): Pair<Boolean, Boolean?> {
        val o = control.output
        return (o.ffSpeed > 0) to o.rewinding.takeIf { rewindShown }
    }

    /** The fast-forward speed the panel's Fast forward tile shows. */
    val ffSpeed: Int get() = control.ffSpeed

    /** Rewind is offered now: the core can, the console's Rewind row is on, the engine hasn't given up, no session plays. */
    val rewindShown: Boolean get() = control.rewindOn && !netplay

    /** A netplay or GBA link session plays ([setSession]): every shortcut does nothing. */
    val inSession: Boolean get() = netplay

    /** Focus or the menu took the buttons: holds end, toggles stay. */
    fun releaseHolds() { control.releaseHolds(); apply() }

    /** A netplay or GBA link session plays now ([netplay]), or no longer does. */
    fun setSession(netplay: Boolean) {
        this.netplay = netplay
        control.setSession(netplay)
        apply()
    }

    /** Puts the current output on the view (again): after [configure], an action, a new view, a state read or write. */
    fun apply() {
        indicator.value = control.output.indicator
        tiles().takeIf { it != lastTiles }?.let { lastTiles = it; onTiles() }
        val v = view() ?: return
        val o = control.output
        val inState = stateDepth > 0
        v.fastForwardAudio = o.ffAudio
        v.fastForward = if (inState) 0 else o.ffSpeed
        v.rewindAudio = o.rewindAudio
        v.rewindEnabled = rewindShown
        v.rewinding = !inState && o.rewinding
        syncTick(!inState && rewindShown)
    }

    /**
     * Runs [block] (a save state's serialize or unserialize) with FF and rewind off on the engine, then puts them back.
     * Callable from any dispatcher: the view is set on main before [block] queues its own GL-thread event, so the engine
     * sees FF off first (the GL thread runs its queue in order).
     */
    suspend fun <T> aroundState(block: suspend () -> T): T {
        withContext(Dispatchers.Main.immediate) { enterState() }
        try {
            return block()
        } finally {
            withContext(NonCancellable + Dispatchers.Main.immediate) { exitState() }
        }
    }

    /** [aroundState] for a caller already on main that serializes synchronously (onStop's auto state). */
    fun <T> aroundStateNow(block: () -> T): T {
        enterState()
        try { return block() } finally { exitState() }
    }

    /** A save state's serialize or unserialize is under way ([aroundState]): it holds the core's lock. Main thread. */
    val inState: Boolean get() = stateDepth > 0

    private fun enterState() { stateDepth++; apply() }

    private fun exitState() { stateDepth--; apply() }

    // Lint sees a repeatOnLifecycle reachable from onStart; the running-tick check keeps it to one coroutine.
    @SuppressLint("RepeatOnLifecycleWrongUsage")
    private fun syncTick(on: Boolean) {
        if (!on) { tick?.cancel(); tick = null; return }
        if (tick?.isActive == true) return
        tick = scope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {   // backgrounded: no wake-ups; back in front, it resumes
                while (isActive) {
                    delay(REWIND_TICK_MS)
                    val rewinding = control.output.rewinding
                    when (view()?.rewindStatus()) {
                        RewindStatus.UNAVAILABLE -> control.onRewindUnavailable()   // rewind hidden: this tick stops
                        RewindStatus.EMPTY -> if (rewinding) control.onRewindEmpty() else continue
                        RewindStatus.OFF -> if (rewinding) control.onRewindOff() else continue
                        else -> continue
                    }
                    apply()
                }
            }
        }
    }

    private companion object {
        const val REWIND_TICK_MS = 100L
    }
}
