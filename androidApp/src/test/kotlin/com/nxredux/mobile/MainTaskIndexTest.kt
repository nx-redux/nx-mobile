package com.nxredux.mobile

import android.content.Intent
import android.hardware.usb.UsbManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainTaskIndexTest {
    private val main = "com.nxredux.mobile.MainActivity"
    private val game = "com.nxredux.mobile.runner.GameActivity"

    @Test fun noTasksIsAColdStart() = assertNull(mainTaskIndex(emptyList(), main))

    @Test fun aGamesOwnTaskIsNotTheMenus() = assertNull(mainTaskIndex(listOf(game, null), main))

    @Test fun theMenuTaskIsFoundAmongOthers() = assertEquals(1, mainTaskIndex(listOf(game, main, null), main))

    @Test fun aCablePluggedInLeavesAGameInFront() {
        for (usb in listOf(UsbManager.ACTION_USB_DEVICE_ATTACHED, UsbManager.ACTION_USB_ACCESSORY_ATTACHED)) {
            assertTrue(usbUnderGame(usb) { true })
            assertFalse(usbUnderGame(usb) { false })
        }
        assertFalse(usbUnderGame(Intent.ACTION_MAIN) { true })
        assertFalse(usbUnderGame(null) { true })
    }
}
