package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Test

class NoticeInGameTest {
    @Test fun overTheRunningGameItIsTheInGameNotice() =
        assertEquals(true, noticeInGame(overlayUp = true, shown = true, menuOpen = false, leaving = false))

    @Test fun underTheOpenMenuItWouldBeHidden() =
        assertEquals(false, noticeInGame(overlayUp = true, shown = true, menuOpen = true, leaving = false))

    @Test fun beforeTheGameViewThereIsNoOverlay() =
        assertEquals(false, noticeInGame(overlayUp = false, shown = true, menuOpen = false, leaving = false))

    @Test fun aScreenAboutToGoWouldTakeItAlong() =
        assertEquals(false, noticeInGame(overlayUp = true, shown = true, menuOpen = false, leaving = true))

    @Test fun behindAnotherAppItWouldNotBeSeen() =
        assertEquals(false, noticeInGame(overlayUp = true, shown = false, menuOpen = false, leaving = false))
}
