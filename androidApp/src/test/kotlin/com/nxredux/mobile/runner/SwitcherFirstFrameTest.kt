package com.nxredux.mobile.runner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwitcherFirstFrameTest {
    private val first = SwitcherFirstFrame(created = 1_000)

    @Test fun a_start_without_a_game_asking_is_never_held() {
        assertFalse(first.waits(pending = false, now = 1_010))
    }

    @Test fun it_waits_for_the_request_and_then_for_the_switcher_to_be_drawn() {
        assertTrue(first.waits(pending = true, now = 1_010))
        assertTrue(first.waits(pending = true, now = 1_500))
        assertTrue(first.waits(pending = false, now = 1_516))
        assertTrue(first.waits(pending = false, now = 1_532))
        assertFalse(first.waits(pending = false, now = 1_548))
    }

    @Test fun a_slow_library_does_not_hold_the_menu_for_ever() {
        assertTrue(first.waits(pending = true, now = 3_999))
        assertFalse(first.waits(pending = true, now = 4_000))
    }
}
