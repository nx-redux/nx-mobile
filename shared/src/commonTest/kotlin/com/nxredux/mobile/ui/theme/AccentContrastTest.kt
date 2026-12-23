package com.nxredux.mobile.ui.theme

import androidx.compose.ui.graphics.Color
import com.nxredux.mobile.settings.AccentPreset
import kotlin.test.Test
import kotlin.test.assertEquals

/** Text on the accent is always black (every preset is light); the default is the #E4E4E7 pill. */
class AccentContrastTest {
    @Test fun theUiWhiteIsTheD8InkAndTheAccentOneStepBrighter() {
        val c = NxColors()
        assertEquals(Color(0xFFD8D8D8), c.main)
        assertEquals(Color(0xFFD8D8D8), c.listText)
        assertEquals(Color(0xFFE4E4E7), c.accent)   // White, Tailwind zinc-200
        assertEquals(Color.Black, c.onAccent)
        assertEquals(Color.Black, c.listTextSelected)
        assertEquals(Color(0xFF000000), c.background)
    }

    @Test fun theDefaultAccentKeepsBlackTextAndItsMutedShade() {
        val c = NxColors()
        assertEquals(Color(0x8C000000), c.onAccentMuted)            // 55% black
        assertEquals(Color(0xFF006666), c.optionBar)               // NX teal
    }

    @Test fun aCopiedAccentKeepsBlackText() {
        val red = NxColors().copy(accent = Color(0xFFE60012))
        assertEquals(Color.Black, red.onAccent)
        assertEquals(Color.Black.copy(alpha = 0.55f), red.onAccentMuted)
    }

    @Test fun everyPresetGetsBlackText() {
        for (p in AccentPreset.entries) {
            val c = nxColorsFor(p)
            assertEquals(Color(p.argb), c.accent)
            assertEquals(Color.Black, c.onAccent, p.label)
            assertEquals(Color.Black.copy(alpha = 0.55f), c.onAccentMuted, p.label)
        }
    }

    @Test fun toneColoursOnTheAccentAreTheDarkOnes() {
        for (p in AccentPreset.entries) {
            val c = nxColorsFor(p)
            assertEquals(Color(0xFF237A2E), c.successOnAccent, p.label)
            assertEquals(Color(0xFF9A6500), c.warningOnAccent, p.label)
        }
    }
}
