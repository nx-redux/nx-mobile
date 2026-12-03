package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.AppIconStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppIconStyleTest {
    // Layouts → Tools → App icons Original: an Android app's icon in its own colours; a built-in tool keeps its white glyph.
    @Test fun only_an_app_takes_its_own_colours_and_only_when_set() {
        assertTrue(appIconOriginal(AppIconStyle.ORIGINAL, "com.example.app"))
        assertFalse(appIconOriginal(AppIconStyle.ORIGINAL, null))
        assertFalse(appIconOriginal(AppIconStyle.MINIMAL, "com.example.app"))
    }

    // Minimal is the default; an unknown or missing stored value reads as it.
    @Test fun minimal_is_the_default() {
        assertEquals(AppIconStyle.MINIMAL, AppIconStyle.DEFAULT)
        assertEquals(AppIconStyle.MINIMAL, AppIconStyle.fromStored(null))
        assertEquals(AppIconStyle.MINIMAL, AppIconStyle.fromStored("PINK"))
        assertEquals(AppIconStyle.ORIGINAL, AppIconStyle.fromStored("ORIGINAL"))
    }
}
