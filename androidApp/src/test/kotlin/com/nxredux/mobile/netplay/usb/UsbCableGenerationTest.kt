package com.nxredux.mobile.netplay.usb

import org.junit.Assert.assertFalse
import org.junit.Test

class UsbCableGenerationTest {
    @Test fun a_newer_start_leaves_an_older_screens_stop_a_no_op() {
        val g = UsbCableGeneration()
        g.bump()
        val old = g.current
        g.bump()   // the sheet started the cable again for a newer session
        assertFalse(g.isCurrent(old))
    }
}
