package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwitcherRefusalTest {
    private fun r(
        netplay: Boolean = false, inRoom: Boolean = false, ready: Boolean = true, resumePending: Boolean = false,
        quitting: Boolean = false, opening: Boolean = false, menuOpen: Boolean = false, ownTask: Boolean = true,
        saveOnQuit: Boolean = true, canSaveStates: Boolean = true,
    ) = switcherRefusal(netplay, inRoom, ready, resumePending, quitting, opening, menuOpen, ownTask, saveOnQuit, canSaveStates)

    @Test fun opens_when_nothing_is_in_the_way() = assertNull(r())

    @Test fun each_reason() {
        assertEquals(SwitcherRefusal.NETPLAY, r(netplay = true))
        assertEquals(SwitcherRefusal.WIRELESS_ROOM, r(inRoom = true))
        assertEquals(SwitcherRefusal.NOT_READY, r(ready = false))
        assertEquals(SwitcherRefusal.NOT_READY, r(resumePending = true))
        assertEquals(SwitcherRefusal.QUITTING, r(quitting = true))
        assertEquals(SwitcherRefusal.MENU_OPEN, r(menuOpen = true))
    }

    @Test fun a_second_press_during_the_shrink_is_refused() = assertEquals(SwitcherRefusal.OPENING, r(opening = true))

    @Test fun a_game_that_stays_alive_needs_no_resume_point() {
        assertNull(r(saveOnQuit = false))
        assertNull(r(canSaveStates = false))
    }

    @Test fun a_game_that_closes_needs_one() {
        assertEquals(SwitcherRefusal.NO_RESUME_POINT, r(ownTask = false, saveOnQuit = false))
        assertEquals(SwitcherRefusal.NO_RESUME_POINT, r(ownTask = false, canSaveStates = false))
        assertNull(r(ownTask = false))
    }

    /** Only the last one toasts: a press refused for another reason says nothing about saves. */
    @Test fun the_resume_point_is_asked_about_last() =
        assertEquals(SwitcherRefusal.NOT_READY, r(ready = false, ownTask = false, saveOnQuit = false))
}
