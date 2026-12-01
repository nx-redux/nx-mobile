package com.nxredux.mobile

import org.junit.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class MenuHidingTest {
    private val wait = MENU_HIDDEN_RELEASE_MS

    @Test fun nothingIsDueWhileAScreenIsStarted() {
        val h = MenuHiding(wait)
        h.started()
        assertFalse(h.releaseDue(10 * wait))
        h.started(); h.stopped(0L)   // two screens (a second display), one stops: the other still shows the menu
        assertFalse(h.releaseDue(10 * wait))
    }

    @Test fun theLastScreenStoppingReleasesOnceAfterTheWait() {
        val h = MenuHiding(wait)
        h.started(); h.stopped(1_000L)
        assertFalse(h.releaseDue(1_000L + wait - 1))
        assertTrue(h.releaseDue(1_000L + wait))
        assertFalse(h.releaseDue(1_000L + 2 * wait))   // once per hiding
    }

    // A rotation, an activity handing over to another, a quick Home and back: a screen starts within the wait.
    @Test fun aScreenStartingWithinTheWaitReleasesNothing() {
        val h = MenuHiding(wait)
        h.started(); h.stopped(0L); h.started()
        assertFalse(h.releaseDue(wait))
        // Hidden again later: the wait counts from that stop, not the first.
        h.stopped(wait - 100)
        assertFalse(h.releaseDue(wait))
        assertTrue(h.releaseDue(2 * wait - 100))
    }

    @Test fun eachHidingReleasesAgain() {
        val h = MenuHiding(wait)
        h.started(); h.stopped(0L)
        assertTrue(h.releaseDue(wait))
        h.started(); h.stopped(10 * wait)
        assertTrue(h.releaseDue(11 * wait))
    }

    // A process that never started a screen (a game started from another launcher in the menu's process) has nothing to release.
    @Test fun nothingIsDueBeforeAnyScreenStopped() {
        assertFalse(MenuHiding(wait).releaseDue(10 * wait))
    }

    // One collection per hiding, whichever signal released first (the system's trim or the wait); a start ends the hiding.
    @Test fun oneCollectionPerHiding() {
        val h = MenuHiding(wait)
        h.started(); h.stopped(0L)
        assertTrue(h.collectOnce())
        assertTrue(h.releaseDue(wait))
        assertFalse(h.collectOnce())
        h.started()
        assertTrue(h.collectOnce())
    }
}
