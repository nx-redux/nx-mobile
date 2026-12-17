package com.nxredux.mobile.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** The Game Switcher's swipe: its release rule, the picture's shift past an end, and that shift inverted. */
class SwitcherSwipeTest {
    private fun step(drag: Float, velocity: Float = 0f, previous: Boolean = true, next: Boolean = true) =
        switcherSwipeStep(drag, velocity, threshold = 60f, fling = 1300f, hasPrevious = previous, hasNext = next)

    // Right to left is the next game, left to right the previous; the threshold itself is not past it.
    @Test fun a_release_past_the_threshold_moves() {
        assertEquals(1, step(-61f))
        assertEquals(-1, step(61f))
        assertEquals(0, step(-60f))
        assertEquals(0, step(60f))
        assertEquals(0, step(0f))
    }

    @Test fun a_fling_the_drags_way_moves_whatever_the_distance() {
        assertEquals(1, step(-5f, velocity = -1300f))
        assertEquals(-1, step(5f, velocity = 1300f))
        assertEquals(0, step(-5f, velocity = -1299f))
        assertEquals(0, step(-5f, velocity = 1300f))   // flung back: stays
        assertEquals(0, step(0f, velocity = -5000f))
    }

    @Test fun the_first_and_last_game_stop_a_swipe() {
        assertEquals(0, step(200f, previous = false))
        assertEquals(0, step(5f, velocity = 5000f, previous = false))
        assertEquals(0, step(-200f, next = false))
        assertEquals(1, step(-200f, previous = false))   // the other way still moves
        assertEquals(-1, step(200f, next = false))
    }

    @Test fun the_picture_follows_the_finger_towards_a_game() {
        assertEquals(-150f, switcherSwipeShift(-150f, hasPrevious = true, hasNext = true, give = 100f))
        assertEquals(150f, switcherSwipeShift(150f, hasPrevious = true, hasNext = true, give = 100f))
    }

    @Test fun the_picture_resists_past_an_end() {
        assertEquals(50f, switcherSwipeShift(100f, hasPrevious = false, hasNext = true, give = 100f))
        assertEquals(-50f, switcherSwipeShift(-100f, hasPrevious = true, hasNext = false, give = 100f))
        assertEquals(-100f, switcherSwipeShift(-100f, hasPrevious = false, hasNext = true, give = 100f))   // the free way: 1:1
    }

    @Test fun a_shift_gives_back_its_drag() {
        assertEquals(100f, switcherSwipeDragFor(50f, hasPrevious = false, hasNext = true, give = 100f))
        assertEquals(-100f, switcherSwipeDragFor(-50f, hasPrevious = true, hasNext = false, give = 100f))
        assertEquals(70f, switcherSwipeDragFor(70f, hasPrevious = true, hasNext = true, give = 100f))
        assertEquals(0f, switcherSwipeDragFor(0f, hasPrevious = false, hasNext = false, give = 100f))
    }
}
