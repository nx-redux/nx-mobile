package com.nxredux.mobile.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.nxredux.mobile.ui.pad.NxButton

/** How far one d-pad press moves every text the pad scrolls: about three lines of it. */
internal val NX_SCROLL_STEP = 72.dp

/** The hint a pad-scrolled text leads its key hints with while there is more of it than shows ([withScrollHint]). */
internal val NX_SCROLL_HINT = Hint(NxButton.DOWN, "Scroll")

/** These hints with [NX_SCROLL_HINT] while the text they sit under scrolls ([canScroll], [StepScroll.canScroll]); the bar puts the d-pad first. */
internal fun List<Hint>.withScrollHint(canScroll: Boolean): List<Hint> = if (canScroll) listOf(NX_SCROLL_HINT) + this else this

/**
 * A controller's UP and DOWN for a text on screen to scroll by: the page it shows collects [steps] (-1 up, +1 down)
 * into its [rememberStepScroll].
 */
class ScrollPresses {
    private val _steps = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    val steps: SharedFlow<Int> = _steps

    /** One step: [dir] -1 up, +1 down. */
    fun step(dir: Int) { _steps.tryEmit(dir) }

    /** [button] as a step; false for any button but UP and DOWN, which is the caller's still. */
    fun press(button: NxButton): Boolean {
        step(when (button) { NxButton.UP -> -1; NxButton.DOWN -> 1; else -> return false })
        return true
    }
}

/**
 * A text to read that a controller's UP / DOWN step by [NX_SCROLL_STEP] a press: counted presses ([seq], [dir] -1 up,
 * +1 down) or a host's stream of them ([steps]). Each press cancels the last animation part-way and heads for a running
 * target instead of from where that animation stopped, so a held key still moves a whole step a press and stops when it
 * is let go (a press never waits behind earlier ones). A touch drag drops the target, so the next press steps from where
 * the finger left it. The text wears it with [nxStepScroll]; its key hints lead with Scroll while [StepScroll.canScroll].
 */
@Composable
internal fun rememberStepScroll(seq: Int = 0, dir: Int = 0, steps: Flow<Int>? = null): StepScroll {
    val step = with(LocalDensity.current) { NX_SCROLL_STEP.toPx() }
    val state = rememberScrollState()
    val scope = rememberCoroutineScope()
    val scroll = remember(state, scope, step) { StepScroll(state, scope, step) }
    LaunchedEffect(scroll) {
        state.interactionSource.interactions.collect { if (it is DragInteraction.Start) scroll.dropTarget() }
    }
    LaunchedEffect(seq) { if (seq > 0) scroll.stepBy(dir) }
    LaunchedEffect(steps) { steps?.collect { scroll.stepBy(it) } }
    return scroll
}

/** The standard scroll of a text to read: [scroll]'s, under the one scroll fade ([nxScrollFade]). */
internal fun Modifier.nxStepScroll(scroll: StepScroll): Modifier = nxScrollFade(scroll.state).verticalScroll(scroll.state)

/** A [rememberStepScroll] scroll: its [state] for the scrolling content, and the presses and Scroll hint that move it. */
@Stable
internal class StepScroll(val state: ScrollState, private val scope: CoroutineScope, private val step: Float) {
    /** Where the scroll is headed; null while it rests. */
    private var target: Int? = null
    private var job: Job? = null

    /**
     * There is more of the text than shows: the pad's presses move it, so its hints say Scroll. Not before the text is
     * laid out: its scroll's most is Int.MAX_VALUE until then, and a short text's page would say Scroll for a frame.
     */
    val canScroll: Boolean get() = state.maxValue in 1..<Int.MAX_VALUE

    /** One press: [dir] -1 up, +1 down. */
    fun stepBy(dir: Int) = go(stepScrollTarget(target ?: state.value, dir, step, state.maxValue))

    /** The Scroll hint's tap: a step down, or back to the top once at the end. */
    fun onScrollHint() = go(scrollHintTarget(target ?: state.value, step, state.maxValue))

    internal fun dropTarget() { target = null }

    private fun go(to: Int) {
        target = to
        job?.cancel()
        job = scope.launch {
            state.animateScrollTo(to)
            // Arrived: the next press starts from the scroll itself (its end may have moved meanwhile).
            target = null
        }
    }
}

/** The scroll [step] px on from [from] toward [dir], within 0..[max]. */
internal fun stepScrollTarget(from: Int, dir: Int, step: Float, max: Int): Int =
    (from + (dir * step).roundToInt()).coerceIn(0, max.coerceAtLeast(0))

/** The Scroll hint's target from [from]: [step] px down, or 0 once at [max]. */
internal fun scrollHintTarget(from: Int, step: Float, max: Int): Int =
    if (from >= max) 0 else stepScrollTarget(from, 1, step, max)
