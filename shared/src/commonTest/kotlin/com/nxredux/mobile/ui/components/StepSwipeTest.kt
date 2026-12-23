package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

/** A swipe over items shown one at a time (the Game Switcher's picture, the save slot's card): its release rule, the item's shift past an end, and that shift inverted. */
class StepSwipeTest {
    private fun step(drag: Float, velocity: Float = 0f, previous: Boolean = true, next: Boolean = true) =
        stepSwipeStep(drag, velocity, threshold = 60f, fling = 1300f, hasPrevious = previous, hasNext = next)

    // Right to left is the next item, left to right the previous; the threshold itself is not past it.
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

    @Test fun the_first_and_last_item_stop_a_swipe() {
        assertEquals(0, step(200f, previous = false))
        assertEquals(0, step(5f, velocity = 5000f, previous = false))
        assertEquals(0, step(-200f, next = false))
        assertEquals(1, step(-200f, previous = false))   // the other way still moves
        assertEquals(-1, step(200f, next = false))
    }

    @Test fun the_item_follows_the_finger_towards_another() {
        assertEquals(-150f, stepSwipeShift(-150f, hasPrevious = true, hasNext = true, give = 100f))
        assertEquals(150f, stepSwipeShift(150f, hasPrevious = true, hasNext = true, give = 100f))
    }

    @Test fun the_item_resists_past_an_end() {
        assertEquals(50f, stepSwipeShift(100f, hasPrevious = false, hasNext = true, give = 100f))
        assertEquals(-50f, stepSwipeShift(-100f, hasPrevious = true, hasNext = false, give = 100f))
        assertEquals(-100f, stepSwipeShift(-100f, hasPrevious = false, hasNext = true, give = 100f))   // the free way: 1:1
    }

    @Test fun a_shift_gives_back_its_drag() {
        assertEquals(100f, stepSwipeDragFor(50f, hasPrevious = false, hasNext = true, give = 100f))
        assertEquals(-100f, stepSwipeDragFor(-50f, hasPrevious = true, hasNext = false, give = 100f))
        assertEquals(70f, stepSwipeDragFor(70f, hasPrevious = true, hasNext = true, give = 100f))
        assertEquals(0f, stepSwipeDragFor(0f, hasPrevious = false, hasNext = false, give = 100f))
    }

    // The save slots go round: a slot either way, so the card follows 1:1 and steps both ways.
    @Test fun items_that_go_round_never_resist() {
        assertEquals(300f, stepSwipeShift(300f, hasPrevious = true, hasNext = true, give = 100f))
        assertEquals(-300f, stepSwipeDragFor(-300f, hasPrevious = true, hasNext = true, give = 100f))
        assertEquals(-1, step(61f))
        assertEquals(1, step(-61f))
    }

    // One slot alone: it gives a little either way and never steps.
    @Test fun an_item_alone_resists_both_ways() {
        assertEquals(50f, stepSwipeShift(100f, hasPrevious = false, hasNext = false, give = 100f))
        assertEquals(-50f, stepSwipeShift(-100f, hasPrevious = false, hasNext = false, give = 100f))
        assertEquals(0, step(200f, previous = false, next = false))
        assertEquals(0, step(-5f, velocity = -5000f, previous = false, next = false))
    }
}
