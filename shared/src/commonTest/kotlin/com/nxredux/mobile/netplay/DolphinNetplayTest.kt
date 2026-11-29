package com.nxredux.mobile.netplay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DolphinNetplayTest {
    private fun session(role: NetplayRole, core: String) = NetplaySession(role, "192.168.1.7", core, core)

    @Test fun session_flags() {
        for (role in NetplayRole.entries) {
            val s = session(role, "dolphin")
            assertTrue(s.coreOwned, "$role coreOwned")
            assertFalse(s.endsAsLocalGame, "$role endsAsLocalGame")
            assertTrue(s.locksOptions, "$role locksOptions")
            assertFalse(s.onCopy, "$role onCopy")
            assertFalse(s.allowsAchievements, "$role allowsAchievements")
        }
        assertTrue(session(NetplayRole.HOST, "flycast").coreOwned)
        assertFalse(session(NetplayRole.HOST, "melondsds").coreOwned)
        assertTrue(session(NetplayRole.HOST, "melondsds").endsAsLocalGame)
    }

    @Test fun only_a_dolphin_joiner_keeps_its_own_resume_point() {
        assertTrue(session(NetplayRole.CLIENT, "dolphin").keepsOwnResume)
        assertFalse(session(NetplayRole.HOST, "dolphin").keepsOwnResume)
        assertFalse(session(NetplayRole.CLIENT, "melondsds").keepsOwnResume)
        assertFalse(session(NetplayRole.CLIENT, "flycast").keepsOwnResume)
    }

    @Test fun end_detail() {
        assertEquals(NetplayText.DOLPHIN_COPY_HOST, NetplayText.dolphinEndDetail(NetplayText.DOLPHIN_COPY_HOST))
        assertEquals(NetplayText.DOLPHIN_COPY_JOINER, NetplayText.dolphinEndDetail(NetplayText.DOLPHIN_COPY_JOINER))
        assertEquals(NetplayText.ENDED_DETAIL, NetplayText.dolphinEndDetail(null))
        assertEquals(NetplayText.ENDED_DETAIL, NetplayText.dolphinEndDetail(NetplayText.DOLPHIN_WAITING))
        assertEquals(NetplayText.ENDED_DETAIL, NetplayText.dolphinEndDetail(NetplayText.DOLPHIN_DESYNC))
    }

    @Test fun messages_match_the_core_patch() {
        assertEquals("Waiting for player 2...", NetplayText.DOLPHIN_WAITING)
        assertEquals("Player 2 has a different copy of this game.", NetplayText.DOLPHIN_COPY_HOST)
        assertEquals("The host has a different copy of this game.", NetplayText.DOLPHIN_COPY_JOINER)
        assertEquals("Out of sync. Leave and start the match again.", NetplayText.DOLPHIN_DESYNC)
    }
}
