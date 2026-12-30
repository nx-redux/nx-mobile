package com.nxredux.mobile.runner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwitcherHoldTest {
    private val hold = SwitcherHold().apply { begin() }

    @Test fun givenUpOnScreenItPlaysOnNow() {
        assertTrue(hold.giveUp(resumed = true))
        assertFalse(hold.opening)
        assertFalse(hold.holding)
    }

    @Test fun givenUpWhilePausedItWaitsForTheResume() {
        assertFalse(hold.giveUp(resumed = false))
        assertFalse(hold.opening)
        assertTrue(hold.holding)
        assertTrue(hold.resume(quitting = false))
        assertFalse(hold.holding)
    }

    @Test fun aPauseOnTheWayOutChangesNothing() {
        assertFalse(hold.resume(quitting = false))
        assertTrue(hold.opening)
        assertTrue(hold.holding)
    }

    @Test fun stoppedItIsHeldUntilTheResume() {
        hold.stop()
        assertFalse(hold.opening)
        assertTrue(hold.holding)
        assertTrue(hold.resume(quitting = false))
        assertFalse(hold.resume(quitting = false))   // once
    }

    @Test fun aQuittingGameNeverPlaysOn() {
        hold.stop()
        assertFalse(hold.resume(quitting = true))
        assertTrue(hold.holding)
    }
}
