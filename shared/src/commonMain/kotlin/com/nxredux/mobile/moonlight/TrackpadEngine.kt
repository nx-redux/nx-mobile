package com.nxredux.mobile.moonlight

import kotlin.math.hypot

/**
 * The bottom screen's trackpad, as a laptop's: raw touches in, mouse moves, clicks and scrolls out through [input].
 *
 * - One finger moving moves the pointer: [TrackpadSettings.speed] stream pixels per pad pixel, times an acceleration
 *   that grows with the finger's speed (1x slow, up to [MAX_GAIN] fast). Sub-pixel remainders are carried, so a slow
 *   finger still moves the pointer.
 * - With [TrackpadSettings.tapToClick], a quick tap ([TAP_MS], under [TAP_SLOP] px of travel per finger) clicks: one
 *   finger LEFT, two RIGHT, three MIDDLE (fingers landing within [MULTI_DOWN_MS] of the first).
 * - A one-finger tap then a touch within [DRAG_GAP_MS] near it ([DRAG_NEAR] px) holds LEFT while that finger moves and
 *   lets go when it lifts (a quick second tap is a double-click).
 * - Two (or more) fingers moving scroll, in 1/120 notches: one notch per [PX_PER_NOTCH] px of the fingers' average
 *   travel, remainders carried; the pointer stays put. Scrolling starts once a finger has moved [TAP_SLOP] px, so a
 *   two-finger tap does not nudge the page.
 *
 * Scroll sign ([StreamInput.scroll]: vertical positive = wheel up = the view goes toward the top of the page):
 * - [TrackpadSettings.naturalScroll] false (mouse wheel / classic trackpad): fingers moving UP scroll the view up
 *   (positive vertical); fingers moving RIGHT scroll the view right (positive horizontal).
 * - [TrackpadSettings.naturalScroll] true (phone): the content follows the fingers, so fingers moving DOWN scroll the
 *   view up (positive vertical) and fingers moving RIGHT scroll the view left (negative horizontal).
 *
 * Fed from the main thread; [settings] is read on each event, so a change applies at once.
 */
class TrackpadEngine(private val input: StreamInput, private val settings: () -> TrackpadSettings) {

    private class Finger(val startX: Float, val startY: Float, val downMs: Long, var x: Float, var y: Float, var lastMs: Long) {
        var moved = false
    }

    private enum class Mode { NONE, POINTER, SCROLL, DRAG }

    private val fingers = LinkedHashMap<Long, Finger>()
    private var mode = Mode.NONE
    private var dragId = 0L

    // The touch from the first finger down to the last up: what a tap is judged on.
    private var sessionStartMs = 0L
    private var sessionFingers = 0
    private var tapSpoiled = false

    // The last one-finger tap, for tap-then-drag.
    private var lastTapUpMs = 0L
    private var lastTapX = 0f
    private var lastTapY = 0f
    private var hasLastTap = false

    // Pointer motion: carried sub-pixels and the finger's smoothed speed (px/ms).
    private var carryX = 0f
    private var carryY = 0f
    private var velocity = 0f
    private var hasVelocity = false

    // Scroll: carried 1/120 units, and whether the fingers have moved enough to start.
    private var carryV = 0f
    private var carryH = 0f
    private var scrolling = false

    /** A finger [id] lands at ([x], [y]) pad px at [timeMs]. */
    fun down(id: Long, x: Float, y: Float, timeMs: Long) {
        if (id in fingers) return
        val first = fingers.isEmpty()
        fingers[id] = Finger(x, y, timeMs, x, y, timeMs)
        if (first) {
            sessionStartMs = timeMs
            sessionFingers = 1
            tapSpoiled = false
            resetMotion()
            val s = settings()
            val dragging = s.tapToClick && hasLastTap && timeMs - lastTapUpMs <= DRAG_GAP_MS &&
                hypot(x - lastTapX, y - lastTapY) <= DRAG_NEAR
            hasLastTap = false
            if (dragging) {
                mode = Mode.DRAG
                dragId = id
                tapSpoiled = true
                input.mouseButton(MouseButton.LEFT, true)
            } else {
                mode = Mode.POINTER
            }
            return
        }
        sessionFingers = maxOf(sessionFingers, fingers.size)
        if (timeMs - sessionStartMs > MULTI_DOWN_MS) tapSpoiled = true
        // A drag keeps its finger; another one landing does not turn it into a scroll.
        if (mode != Mode.DRAG && mode != Mode.NONE) {
            mode = Mode.SCROLL
            scrolling = false
            carryV = 0f
            carryH = 0f
        }
    }

    /** Finger [id] is now at ([x], [y]). Unknown ids (or any after [cancel]) are ignored. */
    fun move(id: Long, x: Float, y: Float, timeMs: Long) {
        val f = fingers[id] ?: return
        val dx = x - f.x
        val dy = y - f.y
        val dt = (timeMs - f.lastMs).coerceAtLeast(1L)
        f.x = x
        f.y = y
        f.lastMs = timeMs
        if (!f.moved && hypot(x - f.startX, y - f.startY) > TAP_SLOP) {
            f.moved = true
            tapSpoiled = true
        }
        if (dx == 0f && dy == 0f) return
        when (mode) {
            Mode.POINTER -> if (fingers.size == 1) pointer(dx, dy, dt)
            Mode.DRAG -> if (id == dragId) pointer(dx, dy, dt)
            Mode.SCROLL -> if (fingers.size >= 2) scroll(f, dx / fingers.size, dy / fingers.size)
            Mode.NONE -> {}
        }
    }

    /**
     * Finger [id] lifts at ([x], [y]). The lift's position only counts toward the tap's slop: it never moves the
     * pointer or scrolls (a finger rolling off the glass jitters). Unknown ids (or any after [cancel]) are ignored.
     */
    fun up(id: Long, x: Float, y: Float, timeMs: Long) {
        val f = fingers.remove(id) ?: return
        if (f.moved || hypot(x - f.startX, y - f.startY) > TAP_SLOP || timeMs - f.downMs >= TAP_MS) tapSpoiled = true
        when {
            mode == Mode.DRAG && id == dragId -> {
                input.mouseButton(MouseButton.LEFT, false)
                mode = Mode.NONE
            }
            // Back to one finger: it moves the pointer from where it is now, so nothing jumps.
            mode == Mode.SCROLL && fingers.size == 1 -> {
                mode = Mode.POINTER
                resetMotion()
            }
        }
        if (fingers.isEmpty()) endSession(x, y, timeMs)
    }

    /** All fingers lifted by the system: lets go of a drag's LEFT and forgets every finger until new downs. */
    fun cancel() {
        if (mode == Mode.DRAG) input.mouseButton(MouseButton.LEFT, false)
        fingers.clear()
        mode = Mode.NONE
        hasLastTap = false
        tapSpoiled = true
        resetMotion()
    }

    private fun endSession(x: Float, y: Float, timeMs: Long) {
        val tapped = settings().tapToClick && !tapSpoiled
        mode = Mode.NONE
        resetMotion()
        if (!tapped) return
        val button = when (sessionFingers) {
            1 -> MouseButton.LEFT
            2 -> MouseButton.RIGHT
            3 -> MouseButton.MIDDLE
            else -> return
        }
        input.mouseButton(button, true)
        input.mouseButton(button, false)
        if (button == MouseButton.LEFT) {
            hasLastTap = true
            lastTapUpMs = timeMs
            lastTapX = x
            lastTapY = y
        }
    }

    private fun pointer(dx: Float, dy: Float, dtMs: Long) {
        val instant = hypot(dx, dy) / dtMs
        velocity = if (hasVelocity) velocity * (1 - VELOCITY_SMOOTHING) + instant * VELOCITY_SMOOTHING else instant
        hasVelocity = true
        val t = ((velocity - SLOW_PX_PER_MS) / (FAST_PX_PER_MS - SLOW_PX_PER_MS)).coerceIn(0f, 1f)
        val gain = settings().speed * (1f + (MAX_GAIN - 1f) * t * t * (3f - 2f * t))
        carryX += dx * gain
        carryY += dy * gain
        val outX = carryX.toInt()
        val outY = carryY.toInt()
        carryX -= outX
        carryY -= outY
        if (outX != 0 || outY != 0) input.mouseMove(outX, outY)
    }

    private fun scroll(f: Finger, avgDx: Float, avgDy: Float) {
        if (!scrolling) {
            if (!f.moved) return
            scrolling = true
        }
        val natural = settings().naturalScroll
        val sign = if (natural) 1f else -1f
        carryV += sign * avgDy * UNITS_PER_PX
        carryH += -sign * avgDx * UNITS_PER_PX
        val v = carryV.toInt()
        val h = carryH.toInt()
        carryV -= v
        carryH -= h
        if (v != 0 || h != 0) input.scroll(v, h)
    }

    private fun resetMotion() {
        carryX = 0f
        carryY = 0f
        velocity = 0f
        hasVelocity = false
        carryV = 0f
        carryH = 0f
        scrolling = false
    }

    companion object {
        /** A tap: each finger down shorter than this. */
        const val TAP_MS = 220L
        /** A tap: each finger travels less than this (pad px). */
        const val TAP_SLOP = 12f
        /** A multi-finger tap: every finger lands within this of the first. */
        const val MULTI_DOWN_MS = 120L
        /** Tap-then-drag: the second touch lands within this of the tap's lift... */
        const val DRAG_GAP_MS = 300L
        /** ...and within this of where the tap lifted (pad px). */
        const val DRAG_NEAR = 64f
        /** Finger travel (pad px, the fingers' average) for one wheel notch. */
        const val PX_PER_NOTCH = 24f
        /** The fastest finger's acceleration. */
        const val MAX_GAIN = 2.5f

        private const val UNITS_PER_PX = 120f / PX_PER_NOTCH
        /** Below this finger speed (px/ms) the pointer moves 1:1 (times the speed setting). */
        private const val SLOW_PX_PER_MS = 0.4f
        /** At this finger speed (px/ms) and over, [MAX_GAIN]. */
        private const val FAST_PX_PER_MS = 3f
        private const val VELOCITY_SMOOTHING = 0.4f
    }
}
