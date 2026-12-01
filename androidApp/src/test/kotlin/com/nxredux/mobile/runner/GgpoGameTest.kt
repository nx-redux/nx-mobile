package com.nxredux.mobile.runner

import com.nxredux.mobile.netplay.GgpoSession
import com.nxredux.mobile.netplay.NetplayRole
import com.nxredux.mobile.netplay.NetplaySession
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GgpoGameTest {
    private val dolphin = NetplaySession(NetplayRole.CLIENT, "127.0.0.1", "dolphin", "dolphin")

    @Test fun without_goodbye_pause_still_leaves_after_the_grace() = runTest {
        var over = 0
        val game = GgpoGame(dolphin, this, onPeerLeft = {}, onGraceOver = { over++ }, goodbye = false)
        assertTrue(game.start())
        game.pause()
        advanceTimeBy(GgpoSession.LEAVE_GRACE_MS + 1)
        runCurrent()
        assertEquals(1, over)
        game.detach()
    }

    @Test fun resume_inside_the_grace_cancels_it() = runTest {
        var over = 0
        val game = GgpoGame(dolphin, this, onPeerLeft = {}, onGraceOver = { over++ }, goodbye = false)
        game.start()
        game.pause()
        advanceTimeBy(GgpoSession.LEAVE_GRACE_MS / 2)
        game.resume()
        advanceTimeBy(GgpoSession.LEAVE_GRACE_MS)
        runCurrent()
        assertEquals(0, over)
        game.detach()
    }

    @Test fun leave_without_goodbye_sends_nothing() = runTest {
        val game = GgpoGame(dolphin, this, onPeerLeft = {}, onGraceOver = {}, goodbye = false)
        game.start()
        assertFalse(game.listening)
        game.leave()
        assertFalse(game.live)
    }

    @Test fun core_shutdown_ends_a_core_owned_session_only() {
        assertTrue(coreShutdownEndsSession(dolphin))
        assertTrue(coreShutdownEndsSession(NetplaySession(NetplayRole.HOST, "10.0.0.2", "flycast", "flycast")))
        assertFalse(coreShutdownEndsSession(NetplaySession(NetplayRole.HOST, "10.0.0.2", "melondsds", "melondsds")))
        assertFalse(coreShutdownEndsSession(null))
    }
}
