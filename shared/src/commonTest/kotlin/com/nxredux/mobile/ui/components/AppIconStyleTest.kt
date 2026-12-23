package com.nxredux.mobile.ui.components

import com.nxredux.mobile.settings.AppIconStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppIconStyleTest {
    // Layouts → Apps → App icons Original: an Android app's icon in its own colours; a built-in tool keeps its white glyph.
    @Test fun only_an_app_takes_its_own_colours_and_only_when_set() {
        assertTrue(appIconOriginal(AppIconStyle.ORIGINAL, "com.example.app"))
        assertFalse(appIconOriginal(AppIconStyle.ORIGINAL, null))
        assertFalse(appIconOriginal(AppIconStyle.MINIMAL, "com.example.app"))
    }

    // Original is the default; an unknown or missing stored value reads as it.
    @Test fun original_is_the_default() {
        assertEquals(AppIconStyle.ORIGINAL, AppIconStyle.DEFAULT)
        assertEquals(AppIconStyle.ORIGINAL, AppIconStyle.fromStored(null))
        assertEquals(AppIconStyle.ORIGINAL, AppIconStyle.fromStored("PINK"))
        assertEquals(AppIconStyle.MINIMAL, AppIconStyle.fromStored("MINIMAL"))
    }
}
