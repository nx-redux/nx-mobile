package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.components.NxTagKind
import com.nxredux.mobile.ui.components.nxTagColors
import com.nxredux.mobile.ui.theme.NxColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MinimalListTest {
    @Test fun the_window_is_a_screen_around_the_position_whatever_the_list() {
        assertEquals(4990..5011, minimalWindow(5000f, 10_000, above = 10, below = 10))
        assertEquals(4990..5011, minimalWindow(5000.6f, 10_000, above = 10, below = 10))
        assertEquals(0..11, minimalWindow(0f, 10_000, above = 10, below = 10))
        assertEquals(9989..9999, minimalWindow(9999f, 10_000, above = 10, below = 10))
        assertEquals(0..0, minimalWindow(-0.4f, 1, above = 10, below = 10))
        assertTrue(minimalWindow(0f, 0, above = 10, below = 10).isEmpty())
    }

    // A name is drawn twice, outlined and (the selection) solid in the accent; each copy carries the tag in its own colours.
    @Test fun the_outlined_name_carries_a_grey_tag_and_the_solid_one_an_accent_tag() {
        val colors = NxColors()
        assertEquals(NxTagKind.LABEL, minimalTagKind(solid = false))
        assertEquals(NxTagKind.NAME_BADGE, minimalTagKind(solid = true))
        assertEquals(colors.inkDim, nxTagColors(colors, minimalTagKind(solid = false)).word)
        assertEquals(colors.accent, nxTagColors(colors, minimalTagKind(solid = true)).word)
    }
}
