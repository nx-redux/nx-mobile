package com.nxredux.mobile.moonlight

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrackpadEngineTest {

    private sealed interface Call {
        data class Move(val dx: Int, val dy: Int) : Call
        data class Button(val button: MouseButton, val down: Boolean) : Call
        data class Scroll(val vertical: Int, val horizontal: Int) : Call
    }

    private class RecordingInput : StreamInput {
        val calls = mutableListOf<Call>()
        override val streaming: StateFlow<Boolean> = MutableStateFlow(true)
        override fun mouseMove(dx: Int, dy: Int) { calls += Call.Move(dx, dy) }
        override fun mouseButton(button: MouseButton, down: Boolean) { calls += Call.Button(button, down) }
        override fun scroll(vertical: Int, horizontal: Int) { calls += Call.Scroll(vertical, horizontal) }
        override fun key(vk: Int, down: Boolean) { error("unexpected key") }
        override fun text(text: String) { error("unexpected text") }
        override fun toggleKeyboard() { error("unexpected keyboard") }
    }

    private val input = RecordingInput()
    private var settings = TrackpadSettings()
    private val engine = TrackpadEngine(input) { settings }

    private val moves get() = input.calls.filterIsInstance<Call.Move>()
    private val buttons get() = input.calls.filterIsInstance<Call.Button>()
    private val scrolls get() = input.calls.filterIsInstance<Call.Scroll>()

    private fun click(button: MouseButton): List<Call> = listOf(Call.Button(button, true), Call.Button(button, false))

    /** One finger tapped at ([x], [y]) from [at] for 80 ms. */
    private fun tap(id: Long, x: Float, y: Float, at: Long) {
        engine.down(id, x, y, at)
        engine.up(id, x, y, at + 80)
    }

    @Test
    fun slowMovePassesDeltasOneToOne() {
        engine.down(1, 0f, 0f, 0)
        for (i in 1..10) engine.move(1, i * 1f, i * -1f, i * 16L)
        assertEquals(10, moves.sumOf { it.dx })
        assertEquals(-10, moves.sumOf { it.dy })
        assertTrue(moves.all { abs(it.dx) <= 1 && abs(it.dy) <= 1 })
    }

    @Test
    fun subPixelRemaindersAreCarried() {
        engine.down(1, 0f, 0f, 0)
        for (i in 1..8) engine.move(1, i * 0.5f, 0f, i * 16L)
        assertEquals(listOf<Call>(Call.Move(1, 0), Call.Move(1, 0), Call.Move(1, 0), Call.Move(1, 0)), input.calls)
    }

    @Test
    fun speedTwoDoublesTheMotion() {
        settings = TrackpadSettings(speed = 2f)
        engine.down(1, 0f, 0f, 0)
        for (i in 1..10) engine.move(1, i * 1f, 0f, i * 16L)
        assertEquals(20, moves.sumOf { it.dx })
    }

    @Test
    fun fastMoveAccelerates() {
        engine.down(1, 0f, 0f, 0)
        for (i in 1..10) engine.move(1, i * 40f, 0f, i * 8L)
        assertTrue(moves.sumOf { it.dx } > 600, "fast finger travel of 400 px should move more than 1.5x")
    }

    @Test
    fun quickTapClicksLeft() {
        tap(1, 50f, 50f, 0)
        assertEquals(click(MouseButton.LEFT), input.calls)
    }

    @Test
    fun noClicksWithoutTapToClick() {
        settings = TrackpadSettings(tapToClick = false)
        tap(1, 50f, 50f, 0)
        engine.down(1, 100f, 100f, 0)
        engine.down(2, 150f, 100f, 20)
        engine.up(1, 100f, 100f, 80)
        engine.up(2, 150f, 100f, 90)
        tap(3, 50f, 50f, 1000)
        engine.down(3, 50f, 50f, 1150)
        engine.move(3, 52f, 50f, 1170)
        engine.up(3, 52f, 50f, 1300)
        assertTrue(buttons.isEmpty(), "got ${input.calls}")
    }

    @Test
    fun longPressWithoutMoveDoesNotClick() {
        engine.down(1, 50f, 50f, 0)
        engine.up(1, 50f, 50f, 500)
        assertTrue(input.calls.isEmpty())
    }

    @Test
    fun tapThatMovesFarDoesNotClick() {
        engine.down(1, 50f, 50f, 0)
        engine.move(1, 80f, 50f, 50)
        engine.up(1, 80f, 50f, 100)
        assertTrue(buttons.isEmpty())
    }

    @Test
    fun twoFingerTapClicksRight() {
        engine.down(1, 100f, 100f, 0)
        engine.down(2, 200f, 100f, 30)
        engine.up(1, 101f, 100f, 100)
        engine.up(2, 200f, 101f, 120)
        assertEquals(click(MouseButton.RIGHT), input.calls)
    }

    @Test
    fun twoFingersLandingFarApartInTimeDoNotClick() {
        engine.down(1, 100f, 100f, 0)
        engine.down(2, 200f, 100f, 180)
        engine.up(1, 100f, 100f, 200)
        engine.up(2, 200f, 100f, 210)
        assertTrue(buttons.isEmpty())
    }

    @Test
    fun threeFingerTapClicksMiddle() {
        engine.down(1, 100f, 100f, 0)
        engine.down(2, 150f, 100f, 20)
        engine.down(3, 200f, 100f, 40)
        engine.up(2, 150f, 100f, 110)
        engine.up(1, 100f, 100f, 120)
        engine.up(3, 200f, 100f, 130)
        assertEquals(click(MouseButton.MIDDLE), input.calls)
    }

    @Test
    fun tapThenDragHoldsLeftUntilLift() {
        tap(1, 100f, 100f, 0)
        engine.down(2, 104f, 102f, 200)
        for (i in 1..30) engine.move(2, 104f + i * 2f, 102f, 200 + i * 16L)
        engine.up(2, 164f, 102f, 800)
        assertEquals(click(MouseButton.LEFT) + click(MouseButton.LEFT), buttons)
        val pressAt = input.calls.lastIndexOf(Call.Button(MouseButton.LEFT, true))
        assertEquals(Call.Button(MouseButton.LEFT, false), input.calls.last())
        val dragged = input.calls.subList(pressAt + 1, input.calls.lastIndex).filterIsInstance<Call.Move>()
        assertEquals(60, dragged.sumOf { it.dx })
    }

    @Test
    fun touchLongAfterATapIsNoDrag() {
        tap(1, 100f, 100f, 0)
        engine.down(2, 100f, 100f, 600)
        engine.move(2, 140f, 100f, 900)
        engine.up(2, 140f, 100f, 1000)
        assertEquals(click(MouseButton.LEFT), buttons)
    }

    /** Fingers 1 and 2 at (100, 100) and (200, 100), each moved [steps] times by ([dx], [dy]), turn about. */
    private fun twoFingerDrag(dx: Float, dy: Float, steps: Int = 12) {
        engine.down(1, 100f, 100f, 0)
        engine.down(2, 200f, 100f, 10)
        var t = 10L
        for (i in 1..steps) {
            t += 10; engine.move(1, 100f + i * dx, 100f + i * dy, t)
            t += 10; engine.move(2, 200f + i * dx, 100f + i * dy, t)
        }
    }

    @Test
    fun twoFingersDownScrollWheelDownByDefault() {
        // 48 px each; the first 12+ px (until a finger passes the slop, at 16 px) start the scroll: 36 px = 1.5 notches.
        twoFingerDrag(0f, 4f)
        assertTrue(moves.isEmpty())
        assertTrue(scrolls.isNotEmpty() && scrolls.all { it.vertical < 0 && it.horizontal == 0 })
        assertEquals(-180, scrolls.sumOf { it.vertical })
    }

    @Test
    fun naturalScrollFlipsTheSign() {
        settings = TrackpadSettings(naturalScroll = true)
        twoFingerDrag(0f, 4f)
        assertTrue(moves.isEmpty())
        assertEquals(180, scrolls.sumOf { it.vertical })
    }

    @Test
    fun twoFingersRightScrollRightByDefaultAndLeftWhenNatural() {
        twoFingerDrag(4f, 0f)
        assertEquals(180, scrolls.sumOf { it.horizontal })
        assertTrue(scrolls.all { it.vertical == 0 })
        input.calls.clear()
        engine.cancel()
        settings = TrackpadSettings(naturalScroll = true)
        twoFingerDrag(4f, 0f)
        assertEquals(-180, scrolls.sumOf { it.horizontal })
    }

    @Test
    fun secondFingerMidMoveScrollsAndLiftingItDoesNotJump() {
        engine.down(1, 0f, 0f, 0)
        for (i in 1..5) engine.move(1, i * 2f, 0f, i * 16L)
        assertEquals(10, moves.sumOf { it.dx })
        engine.down(2, 100f, 0f, 100)
        for (i in 1..10) {
            engine.move(1, 10f, i * 4f, 100 + i * 20L)
            engine.move(2, 100f, i * 4f, 110 + i * 20L)
        }
        assertEquals(10, moves.sumOf { it.dx }, "no pointer motion while scrolling")
        assertTrue(scrolls.isNotEmpty())
        engine.up(2, 100f, 40f, 400)
        input.calls.clear()
        engine.move(1, 12f, 40f, 420)
        assertEquals(listOf<Call>(Call.Move(2, 0)), input.calls)
    }

    @Test
    fun cancelWhileDraggingReleasesLeft() {
        tap(1, 100f, 100f, 0)
        engine.down(2, 100f, 100f, 150)
        engine.move(2, 110f, 100f, 200)
        engine.cancel()
        engine.move(2, 120f, 100f, 220)
        engine.up(2, 120f, 100f, 240)
        assertEquals(click(MouseButton.LEFT) + click(MouseButton.LEFT), buttons)
        assertEquals(Call.Button(MouseButton.LEFT, false), input.calls.last())
    }

    @Test
    fun unknownIdsAreIgnored() {
        engine.move(7, 10f, 10f, 0)
        engine.up(7, 10f, 10f, 10)
        engine.down(1, 0f, 0f, 20)
        engine.up(8, 5f, 5f, 30)
        engine.move(8, 50f, 50f, 40)
        assertTrue(input.calls.isEmpty())
        engine.up(1, 0f, 0f, 60)
        assertEquals(click(MouseButton.LEFT), input.calls)
    }

    private fun abs(v: Int) = if (v < 0) -v else v
}
