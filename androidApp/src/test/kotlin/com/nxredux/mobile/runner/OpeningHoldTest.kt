package com.nxredux.mobile.runner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningHoldTest {
    private val hold = OpeningHold(maxMs = 2_000)

    @Test fun a_screen_with_no_picture_due_draws_at_once() = assertFalse(hold.holds(coverDue = false, now = 5_000))

    @Test fun a_screen_waits_for_its_picture_then_draws() {
        assertTrue(hold.holds(true, 5_000))
        assertTrue(hold.holds(true, 5_050))
        assertFalse(hold.holds(false, 5_066))
    }

    @Test fun a_picture_that_never_comes_holds_it_to_the_cap() {
        assertTrue(hold.holds(true, 5_000))
        assertTrue(hold.holds(true, 6_999))
        assertFalse(hold.holds(true, 7_000))
    }
}
