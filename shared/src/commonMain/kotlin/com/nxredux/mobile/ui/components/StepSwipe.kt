package com.nxredux.mobile.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The most a swiped item shifts past the first or last one: it nears this and never reaches it. */
private val STEP_SWIPE_EDGE_GIVE = 48.dp

/** Where the item a swipe moved to starts from, on the side the finger was heading for: a short slide in, not a page's. */
private val STEP_SWIPE_ARRIVE = 24.dp

/** The settle spring's frequency (rad/s): the square root of its stiffness ([Spring.StiffnessMediumLow], 400). */
private const val STEP_SWIPE_SETTLE_OMEGA = 20f

/**
 * The item a released swipe moves to: 1 the next (the finger went left), -1 the previous, 0 none. A [drag] (px) past
 * [threshold], or a release at [fling] px/s or faster the drag's own way, moves; never where there is no item that way.
 */
internal fun stepSwipeStep(drag: Float, velocity: Float, threshold: Float, fling: Float, hasPrevious: Boolean, hasNext: Boolean): Int {
    val step = when {
        drag < -threshold || (drag < 0f && velocity <= -fling) -> 1
        drag > threshold || (drag > 0f && velocity >= fling) -> -1
        else -> 0
    }
    return if ((step == 1 && !hasNext) || (step == -1 && !hasPrevious)) 0 else step
}

/** The item's shift (px) for a finger [drag]: the drag itself towards another item, resisted where there is none ([swipeRubber], [give]). */
internal fun stepSwipeShift(drag: Float, hasPrevious: Boolean, hasNext: Boolean, give: Float): Float =
    swipeRubber(drag, if (hasNext) Float.NEGATIVE_INFINITY else 0f, if (hasPrevious) Float.POSITIVE_INFINITY else 0f, give)

/** [stepSwipeShift] inverted: the drag that shows [shift], so a finger landing on a settling item takes it from where it is. */
internal fun stepSwipeDragFor(shift: Float, hasPrevious: Boolean, hasNext: Boolean, give: Float): Float {
    val free = if (shift > 0f) hasPrevious else hasNext
    if (free || shift == 0f || give <= 0f) return shift
    val eased = abs(shift).coerceAtMost(give * 0.95f)   // the resistance never shows the whole give
    val over = give * eased / (give - eased)
    return if (shift > 0f) over else -over
}

/**
 * A sideways swipe over items shown one at a time (a recent game's picture, a save slot's card): [offset] (px, the
 * item's shift, drawn by the caller) follows the finger, resisted where there is no item that way ([hasPrevious],
 * [hasNext]); released past [threshold] of this finger's own travel, or flung, [onStep] moves (1 the next, the finger
 * went left) and the new item arrives in a short slide from the side the finger was heading for; else the item springs
 * back, without bounce, at the finger's speed. A finger landing on a settling item takes it from where it is.
 * [scope] runs the settles, so they outlive the gesture. [arrive]: where [offset] starts from after a step (px), for a
 * row whose next item is on screen already: the row carries on from under the finger, at its speed.
 */
internal suspend fun PointerInputScope.detectStepSwipe(
    offset: Animatable<Float, AnimationVector1D>, scope: CoroutineScope, threshold: Dp,
    hasPrevious: () -> Boolean, hasNext: () -> Boolean, arrive: ((step: Int) -> Float)? = null, onStep: (Int) -> Unit,
) {
    var dx = 0f
    // This finger's own travel: the release is judged on it, not on where a settling item was caught.
    var travel = 0f
    val swipe = threshold.toPx()   // the same finger travel on every screen density
    val fling = TAB_SWIPE_FLING_DP.dp.toPx()
    val give = STEP_SWIPE_EDGE_GIVE.toPx()
    val shortSlide = STEP_SWIPE_ARRIVE.toPx()
    val tracker = VelocityTracker()
    val settle = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = TAB_SWIPE_VISIBILITY_PX)
    // Back to rest from where the item is, at the speed it was moving, held so it cannot pass rest.
    fun rest(velocity: Float) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            offset.animateTo(0f, settle, swipeSettleVelocity(offset.value, 0f, velocity, STEP_SWIPE_SETTLE_OMEGA))
        }
    }
    try {
        detectHorizontalDragGestures(
            onDragStart = {
                tracker.resetTracking()
                travel = 0f
                // An item still settling is taken from where it is on screen.
                dx = stepSwipeDragFor(offset.value, hasPrevious(), hasNext(), give)
                scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.stop() }
            },
            onDragEnd = {
                val velocity = tracker.calculateVelocity().x
                val step = stepSwipeStep(travel, velocity, swipe, fling, hasPrevious(), hasNext())
                if (step == 0) {
                    // The item's own speed: the finger's, slowed as the resistance slows it past an end.
                    val slope = swipeRubberSlope(dx, if (hasNext()) Float.NEGATIVE_INFINITY else 0f, if (hasPrevious()) Float.POSITIVE_INFINITY else 0f, give)
                    rest(velocity * slope)
                } else scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    // Undispatched: the offset and the item change in the same frame, so the new item is never
                    // drawn where the old one was dragged to.
                    val from = arrive?.invoke(step) ?: (step * shortSlide)
                    offset.snapTo(from)
                    onStep(step)
                    offset.animateTo(0f, settle, if (arrive == null) 0f else swipeSettleVelocity(from, 0f, velocity, STEP_SWIPE_SETTLE_OMEGA))
                }
            },
            onDragCancel = { rest(0f) },
        ) { change, amount ->
            tracker.addPointerInputChange(change)
            dx += amount
            travel += amount
            val shift = stepSwipeShift(dx, hasPrevious(), hasNext(), give)
            scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.snapTo(shift) }
        }
    } finally {
        // The detector stopped mid-drag (its items changed): the item is not left where the finger had it.
        if (scope.isActive && !offset.isRunning && offset.value != 0f) rest(0f)
    }
}
