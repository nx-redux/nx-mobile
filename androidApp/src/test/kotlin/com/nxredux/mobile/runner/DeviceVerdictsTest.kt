package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceVerdictsTest {
    @Test fun asksOncePerDevice() {
        val verdicts = DeviceVerdicts()
        var asked = 0
        repeat(100) { assertTrue(verdicts.of(7) { asked++; true }) }
        repeat(100) { assertFalse(verdicts.of(8) { asked++; false }) }
        assertEquals(2, asked)
    }

    @Test fun asksAgainAfterTheDeviceChanged() {
        val verdicts = DeviceVerdicts()
        var asked = 0
        assertFalse(verdicts.of(7) { asked++; false })
        verdicts.forget(7)
        assertTrue(verdicts.of(7) { asked++; true })
        assertTrue(verdicts.of(7) { asked++; false })
        assertEquals(2, asked)
    }
}
