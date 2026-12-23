package com.nxredux.mobile.runner

import com.nxredux.mobile.shortcuts.ShortcutAction
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TurboControlTest {
    @Test fun startsWithNone() {
        assertEquals(emptySet(), TurboControl().buttons)
    }

    @Test fun toggleFlipsOneButton() {
        val t = TurboControl()
        assertEquals(true, t.toggle(NxButton.A))
        assertEquals(true, t.toggle(NxButton.R2))
        assertEquals(setOf(NxButton.A, NxButton.R2), t.buttons)
        assertEquals(false, t.toggle(NxButton.A))
        assertEquals(setOf(NxButton.R2), t.buttons)
    }

    @Test fun netplayClearsAndIgnores() {
        val t = TurboControl()
        t.toggle(NxButton.B)
        assertTrue(t.allowed)
        t.setSession(netplay = true)
        assertFalse(t.allowed)
        assertEquals(emptySet(), t.buttons)
        assertNull(t.toggle(NxButton.B))
        assertEquals(emptySet(), t.buttons)
        t.setSession(netplay = false)
        assertTrue(t.allowed)
        assertEquals(true, t.toggle(NxButton.B))
    }

    @Test fun shortcutsCoverTheHandheldButtons() {
        val turbo = ShortcutAction.entries.filter { it.turbo != null }
        assertEquals(
            listOf("Toggle Turbo A", "Toggle Turbo B", "Toggle Turbo X", "Toggle Turbo Y", "Toggle Turbo L", "Toggle Turbo L2", "Toggle Turbo R", "Toggle Turbo R2"),
            turbo.map { it.label },
        )
        assertEquals(
            listOf(NxButton.A, NxButton.B, NxButton.X, NxButton.Y, NxButton.L1, NxButton.L2, NxButton.R1, NxButton.R2),
            turbo.map { it.turbo },
        )
        assertTrue((turbo + ShortcutAction.HOLD_TURBO).all { it.touch && it.offered(canRewind = false, canMic = false, canSaveStates = false) })
        assertEquals(ShortcutAction.entries.size, ShortcutAction.entries.map { it.key }.toSet().size)
    }
}
