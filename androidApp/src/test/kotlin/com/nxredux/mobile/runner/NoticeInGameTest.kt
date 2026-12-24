package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Test

class NoticeInGameTest {
    @Test fun overTheRunningGameItIsTheInGameNotice() =
        assertEquals(true, noticeInGame(overlayUp = true, shown = true, leaving = false))

    @Test fun beforeTheGameViewThereIsNoOverlay() =
        assertEquals(false, noticeInGame(overlayUp = false, shown = true, leaving = false))

    @Test fun aScreenAboutToGoWouldTakeItAlong() =
        assertEquals(false, noticeInGame(overlayUp = true, shown = true, leaving = true))

    @Test fun behindAnotherAppItWouldNotBeSeen() =
        assertEquals(false, noticeInGame(overlayUp = true, shown = false, leaving = false))
}
