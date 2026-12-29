package com.nxredux.mobile.runner

enum class SwitcherRefusal { NETPLAY, WIRELESS_ROOM, NOT_READY, QUITTING, OPENING, MENU_OPEN, NO_RESUME_POINT }

/** Why MENU + SELECT does nothing now; null: it may open. [ownTask]: launcher mode, where the game stays alive. */
fun switcherRefusal(
    netplay: Boolean, inRoom: Boolean, ready: Boolean, resumePending: Boolean, quitting: Boolean, opening: Boolean,
    menuOpen: Boolean, ownTask: Boolean, saveOnQuit: Boolean, canSaveStates: Boolean,
): SwitcherRefusal? = when {
    netplay -> SwitcherRefusal.NETPLAY
    inRoom -> SwitcherRefusal.WIRELESS_ROOM
    !ready || resumePending -> SwitcherRefusal.NOT_READY
    quitting -> SwitcherRefusal.QUITTING
    opening -> SwitcherRefusal.OPENING
    menuOpen -> SwitcherRefusal.MENU_OPEN
    !ownTask && (!saveOnQuit || !canSaveStates) -> SwitcherRefusal.NO_RESUME_POINT
    else -> null
}
