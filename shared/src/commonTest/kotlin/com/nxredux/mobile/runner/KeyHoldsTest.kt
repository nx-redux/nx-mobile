package com.nxredux.mobile.runner

import com.nxredux.mobile.runner.KeyHolds.Send
import kotlin.test.Test
import kotlin.test.assertEquals

class KeyHoldsTest {
    private val up = Send(down = false)
    private val plain = Send(down = true)
    private val turbo = Send(down = true, turbo = true)

    @Test fun a_lone_press_and_release_go_through() {
        val k = KeyHolds()
        assertEquals(listOf(plain), k.press(0, 96, "a", turbo = false))
        assertEquals(listOf(up), k.release(0, 96, "a"))
    }

    @Test fun a_repeat_sends_nothing() {
        val k = KeyHolds()
        k.press(0, 96, "a", turbo = false)
        assertEquals(emptyList(), k.press(0, 96, "a", turbo = false))
    }

    @Test fun letting_go_of_turbo_keeps_a_held_plain_press() {
        val k = KeyHolds()
        k.press(0, 96, "cap", turbo = false)
        assertEquals(listOf(turbo), k.press(0, 96, "ta", turbo = true))
        assertEquals(listOf(up, plain), k.release(0, 96, "ta"))
        assertEquals(listOf(up), k.release(0, 96, "cap"))
    }

    @Test fun letting_go_of_plain_keeps_a_held_turbo_press_pulsing() {
        val k = KeyHolds()
        k.press(0, 96, "cap", turbo = false)
        k.press(0, 96, "ta", turbo = true)
        assertEquals(listOf(up, turbo), k.release(0, 96, "cap"))
    }

    @Test fun two_plain_presses_release_on_the_last() {
        val k = KeyHolds()
        k.press(0, 97, "key", turbo = false)
        assertEquals(emptyList(), k.press(0, 97, "cap", turbo = false))
        assertEquals(emptyList(), k.release(0, 97, "key"))
        assertEquals(listOf(up), k.release(0, 97, "cap"))
    }

    @Test fun a_holder_turning_turbo_mid_hold_switches_over() {
        val k = KeyHolds()
        k.press(0, 96, "key", turbo = false)
        assertEquals(listOf(up, turbo), k.press(0, 96, "key", turbo = true))
    }

    @Test fun an_untracked_release_still_goes_through() {
        assertEquals(listOf(up), KeyHolds().release(0, 96, "a"))
    }

    @Test fun ports_and_codes_are_separate() {
        val k = KeyHolds()
        k.press(0, 96, "a", turbo = false)
        assertEquals(listOf(plain), k.press(1, 96, "a", turbo = false))
        assertEquals(listOf(plain), k.press(0, 97, "a", turbo = false))
    }

    @Test fun clear_forgets_holds() {
        val k = KeyHolds()
        k.press(0, 96, "a", turbo = false)
        k.press(1, 96, "b", turbo = false)
        k.clear(0)
        assertEquals(listOf(plain), k.press(0, 96, "a", turbo = false))
        assertEquals(emptyList(), k.press(1, 96, "b", turbo = false))
        k.clear()
        assertEquals(listOf(plain), k.press(1, 96, "b", turbo = false))
    }
}
