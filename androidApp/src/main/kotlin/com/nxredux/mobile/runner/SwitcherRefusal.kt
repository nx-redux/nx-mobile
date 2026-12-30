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

/** What a shared-task exit does once its resume save has ended. */
enum class SwitcherSaveStep { CLOSE, STAY, NOTHING }

/**
 * The game closes for the switcher only on a resume save that was [written]; else it stays and plays on. Nothing when the
 * exit is over already: the player left another way (not [opening]), or a quit of its own has begun ([quitting]).
 */
fun afterSwitcherSave(written: Boolean, opening: Boolean, quitting: Boolean): SwitcherSaveStep = when {
    !opening || quitting -> SwitcherSaveStep.NOTHING
    written -> SwitcherSaveStep.CLOSE
    else -> SwitcherSaveStep.STAY
}
