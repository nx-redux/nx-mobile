package com.nxredux.mobile.runner

import kotlin.test.Test
import kotlin.test.assertEquals

class WiiuPortsTest {
    @Test
    fun theGamePadAloneUntilASlotIsClaimed() {
        assertEquals(mapOf(0 to CoreDescriptor.JOYPAD, 1 to 0, 2 to 0, 3 to 0), wiiuPorts(emptySet(), 4))
    }

    @Test
    fun claimedSlotsArePlayersProControllers() {
        assertEquals(mapOf(0 to CoreDescriptor.JOYPAD, 1 to 513, 2 to 0, 3 to 513), wiiuPorts(setOf(0, 1, 3), 4))
    }
}
