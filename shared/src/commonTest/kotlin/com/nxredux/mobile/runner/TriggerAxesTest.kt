package com.nxredux.mobile.runner

import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TriggerAxesTest {
    /** [TriggerAxes.onAxes]' changes as a list, L2 before R2, as [TriggerAxes.forEachChange] hands them out. */
    private fun TriggerAxes.axes(left: Float, right: Float): List<Pair<NxButton, Boolean>> {
        val out = ArrayList<Pair<NxButton, Boolean>>()
        TriggerAxes.forEachChange(onAxes(left, right)) { b, down -> out += b to down }
        return out
    }

    /** The analog values the core gets now. */
    private fun TriggerAxes.now() = analogLeft to analogRight

    private val l2Down = listOf(NxButton.L2 to true)
    private val l2Up = listOf(NxButton.L2 to false)

    @Test fun a_pull_past_the_threshold_presses_and_a_let_go_below_the_release_releases() {
        val t = TriggerAxes()
        assertEquals(emptyList(), t.axes(0.4f, 0f))
        assertEquals(l2Down, t.axes(0.6f, 0f))
        assertEquals(emptyList(), t.axes(1f, 0f))
        assertEquals(emptyList(), t.axes(0.4f, 0f))   // inside the hysteresis: still held
        assertEquals(l2Up, t.axes(0.2f, 0f))
        assertEquals(emptyList(), t.axes(0f, 0f))
    }

    @Test fun both_triggers_change_in_one_event() {
        val t = TriggerAxes()
        assertEquals(listOf(NxButton.L2 to true, NxButton.R2 to true), t.axes(1f, 1f))
        assertEquals(listOf(NxButton.R2 to false), t.axes(1f, 0f))
    }

    @Test fun a_trigger_that_came_as_a_key_ignores_its_axis_from_then_on() {
        val t = TriggerAxes()
        assertTrue(t.onKey(NxButton.L2, down = true))
        assertEquals(emptyList(), t.axes(1f, 0f))
        assertEquals(emptyList(), t.axes(0f, 0f))      // the axis does not release what the key holds
        assertTrue(t.onKey(NxButton.L2, down = false))
        assertEquals(emptyList(), t.axes(1f, 0f))
        assertEquals(listOf(NxButton.R2 to true), t.axes(0f, 1f))   // the other trigger still goes by its axis
    }

    @Test fun a_key_for_a_pull_its_axis_already_pressed_is_not_pressed_again() {
        val t = TriggerAxes()
        assertEquals(l2Down, t.axes(1f, 0f))
        assertFalse(t.onKey(NxButton.L2, down = true))   // already down in the core
        assertEquals(emptyList(), t.axes(0f, 0f))      // the key owns it now
        assertTrue(t.onKey(NxButton.L2, down = false))
        assertFalse(t.onKey(NxButton.L2, down = false))  // a stray second up
    }

    @Test fun release_all_forgets_what_is_held_so_a_pull_kept_through_the_menu_presses_again() {
        val t = TriggerAxes()
        t.axes(1f, 0f)
        t.releaseAll()
        assertEquals(l2Down, t.axes(1f, 0f))
    }

    @Test fun a_trigger_taken_by_a_shortcut_ignores_its_axis_for_that_pull() {
        val t = TriggerAxes()
        assertFalse(t.take(NxButton.R2))                   // the key came first: nothing was pressed
        assertEquals(emptyList(), t.axes(0f, 1f))       // the same pull's axis presses nothing
        t.untake(NxButton.R2)
        assertEquals(emptyList(), t.axes(0f, 0f))
        assertEquals(listOf(NxButton.L2 to true), t.axes(1f, 0f))   // the other trigger still goes by its axis
    }

    @Test fun a_take_after_the_axis_pressed_asks_for_the_release() {
        val t = TriggerAxes()
        assertEquals(listOf(NxButton.R2 to true), t.axes(0f, 1f))
        assertTrue(t.take(NxButton.R2))                    // the host sends the core R2 up
        assertEquals(emptyList(), t.axes(0f, 0f))       // no second release
        assertEquals(emptyList(), t.axes(0f, 1f))
    }

    @Test fun a_taken_analog_trigger_reads_at_rest_until_its_key_lets_go() {
        val t = TriggerAxes()
        assertEquals(0.4f to 0.8f, t.also { it.analog(0.4f, 0.8f) }.now())
        t.take(NxButton.R2)
        assertEquals(0.4f to 0f, t.now())            // sent at once: the core lets go of R2
        assertEquals(0.5f to 0f, t.also { it.analog(0.5f, 1f) }.now())
        t.untake(NxButton.R2)
        assertEquals(0.5f to 1f, t.also { it.analog(0.5f, 1f) }.now())
    }

    @Test fun release_all_ends_a_take() {
        val t = TriggerAxes()
        t.take(NxButton.R2)
        t.releaseAll()
        assertEquals(0f to 1f, t.also { it.analog(0f, 1f) }.now())
    }

    @Test fun no_change_reports_nothing() {
        val t = TriggerAxes()
        assertEquals(0, t.onAxes(0.2f, 0.2f))
        t.onAxes(1f, 1f)
        assertEquals(0, t.onAxes(0.9f, 0.9f))
    }

    @Test fun untake_all_ends_every_take_but_keeps_what_is_held() {
        val t = TriggerAxes()
        assertEquals(listOf(NxButton.L2 to true), t.axes(1f, 0f))
        t.take(NxButton.R2)
        t.untakeAll()   // the shortcut's key-up never came (the app went to the background)
        assertEquals(1f to 1f, t.also { it.analog(1f, 1f) }.now())
        assertEquals(emptyList(), t.axes(1f, 0f))   // L2 stays pressed: untakeAll releases nothing
    }
}
