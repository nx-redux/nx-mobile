package com.nxredux.mobile.ui.keyboard

import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KeyboardHintsTest {
    private val entry = TextEntry(listOf(EntryField("Username", ""), EntryField("Password", "", password = true)))

    @Test fun keysHints() {
        val hints = keyboardHints(entry, "Sign in")
        // START and B answer the box from anywhere: in the row, since the box has no buttons.
        assertEquals(listOf(NxButton.A, NxButton.X, NxButton.Y, NxButton.START, NxButton.B), hints.map { it.button })
        assertEquals(listOf("Type", "Delete", "Space", "Sign in", "Cancel"), hints.map { it.label })
    }

    @Test fun fieldHints() {
        val hints = keyboardHints(entry.copy(focus = EntryFocus.Field), "Sign in")
        assertEquals("Move cursor", hints.first().label)
        assertTrue(hints.first().button == NxButton.LEFT || hints.first().button == NxButton.RIGHT)
        assertTrue(hints.none { it.label == "Type" })
    }

    @Test fun fieldHintsKeepTheAnswers() {
        val hints = keyboardHints(entry.copy(focus = EntryFocus.Field), "Sign in")
        assertEquals("Sign in", hints.single { it.button == NxButton.START }.label)
        assertEquals("Cancel", hints.single { it.button == NxButton.B }.label)
    }

    @Test fun passwordFieldHintsShowOrHide() {
        val onPassword = entry.copy(active = 1, cursor = 0, focus = EntryFocus.Field)
        assertEquals("Show", keyboardHints(onPassword, "Sign in").single { it.button == NxButton.A }.label)
        assertEquals("Hide", keyboardHints(onPassword.copy(reveal = true), "Sign in").single { it.button == NxButton.A }.label)
        assertTrue(keyboardHints(entry.copy(focus = EntryFocus.Field), "Sign in").none { it.button == NxButton.A })
    }
}
