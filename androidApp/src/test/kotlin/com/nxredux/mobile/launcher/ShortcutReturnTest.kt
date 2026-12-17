package com.nxredux.mobile.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutReturnTest {
    private val view = "android.intent.action.VIEW"

    // Recents, or the app icon bringing back a task with no activity left, relaunch the task's first intent.
    @Test fun aRelaunchFromHistoryStartsNoGame() {
        assertNull(shortcutGame(view, "/Roms/GB/Tetris.gb", fromHistory = true))
        assertEquals("/Roms/GB/Tetris.gb", shortcutGame(view, "/Roms/GB/Tetris.gb", fromHistory = false))
    }

    // Starting the singleTask menu closes whatever is above it: the skin editor, a picker, a game still starting.
    @Test fun theGameIsPassedOnOnlyWhenTheMenuIsOnTop() {
        assertTrue(ShortcutReturn.forwards(menuOnTop = true, gameAlive = false))
        assertFalse(ShortcutReturn.forwards(menuOnTop = false, gameAlive = false))
        assertFalse(ShortcutReturn.forwards(menuOnTop = true, gameAlive = true))
    }

    @Test fun homeOnlyWhileTheMenuIsInFrontWithNothingToRead() {
        assertTrue(ShortcutReturn.leaves(leave = true, inFront = true, noticeShown = false))
        assertFalse(ShortcutReturn.leaves(leave = true, inFront = false, noticeShown = false))   // a new game covers it now
        assertFalse(ShortcutReturn.leaves(leave = true, inFront = true, noticeShown = true))
        assertFalse(ShortcutReturn.leaves(leave = false, inFront = true, noticeShown = false))
    }

    // The game ended before it ever covered the menu (no stop): nothing to come home from.
    @Test fun aGameThatNeverCoveredTheMenuDropsTheReturn() {
        assertFalse(ShortcutReturn.keeps(leave = true, launching = true, stopped = false))
        assertTrue(ShortcutReturn.keeps(leave = true, launching = true, stopped = true))
        assertFalse(ShortcutReturn.keeps(leave = false, launching = false, stopped = true))
    }

    // The cover comes down back from its game; a cover still waiting for its game (a tap brought the menu forward) stays.
    @Test fun theCoverEndsOnlyBackFromItsGame() {
        assertTrue(ShortcutReturn.coverEnds(back = true, launched = true))
        assertFalse(ShortcutReturn.coverEnds(back = true, launched = false))
        assertFalse(ShortcutReturn.coverEnds(back = false, launched = true))
    }

    // Back at the menu's root finishes it and leaves an empty task: bringing that forward replays its first intent,
    // never the shortcut's, so a shortcut starts the menu afresh with its game.
    @Test fun aShortcutStartsTheMenuAfreshOverAnEmptyTask() {
        assertTrue(ShortcutReturn.startsFresh(hasTask = false, taskEmpty = false, shortcut = false))
        assertTrue(ShortcutReturn.startsFresh(hasTask = true, taskEmpty = true, shortcut = true))
        assertFalse(ShortcutReturn.startsFresh(hasTask = true, taskEmpty = true, shortcut = false))
        assertFalse(ShortcutReturn.startsFresh(hasTask = true, taskEmpty = false, shortcut = true))
    }
}
