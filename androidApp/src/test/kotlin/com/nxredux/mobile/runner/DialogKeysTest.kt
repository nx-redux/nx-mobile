package com.nxredux.mobile.runner

import android.view.KeyEvent
import com.nxredux.mobile.ui.pad.NxButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which keys an in-game dialog takes, and when they act ([DialogKeys]). */
class DialogKeysTest {
    private val heard = mutableListOf<NxButton>()
    private val moved = mutableListOf<NxButton>()
    private val message = DialogKeys(onDirection = { moved += it }) { heard += it }
    private val typed = DialogKeys { heard += it }

    private fun DialogKeys.down(key: Int, repeat: Int = 0) = key(key, KeyEvent.ACTION_DOWN, repeat)
    private fun DialogKeys.up(key: Int) = key(key, KeyEvent.ACTION_UP, 0)

    @Test fun aButtonActsOnItsRelease() {
        assertTrue(message.down(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(emptyList<NxButton>(), heard)
        assertTrue(message.up(KeyEvent.KEYCODE_BUTTON_A))
        message.down(KeyEvent.KEYCODE_BUTTON_B); message.up(KeyEvent.KEYCODE_BUTTON_B)
        assertEquals(listOf(NxButton.A, NxButton.B), heard)
    }

    @Test fun aButtonHeldFromTheGameDoesNotAct() {
        assertTrue(message.down(KeyEvent.KEYCODE_BUTTON_A, repeat = 3))
        assertTrue(message.up(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(emptyList<NxButton>(), heard)
    }

    @Test fun aMessageTakesTheDpadAndEnter() {
        assertTrue(message.down(KeyEvent.KEYCODE_DPAD_DOWN))
        assertTrue(message.down(KeyEvent.KEYCODE_DPAD_DOWN, repeat = 1))
        assertTrue(message.up(KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(listOf(NxButton.DOWN, NxButton.DOWN), moved)
        for (key in listOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_DPAD_CENTER)) { message.down(key); message.up(key) }
        assertEquals(List(3) { NxButton.A }, heard)
    }

    @Test fun aTextFieldKeepsItsDpadAndEnter() {
        for (key in listOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER)) {
            assertFalse(typed.down(key)); assertFalse(typed.up(key))
        }
        assertEquals(emptyList<NxButton>(), heard)
    }

    @Test fun otherKeysPassOn() {
        assertFalse(message.down(KeyEvent.KEYCODE_VOLUME_UP))
        assertFalse(message.down(KeyEvent.KEYCODE_BACK))   // the window's own Back
    }
}
