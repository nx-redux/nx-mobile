package com.nxredux.mobile.launcher

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppIconFillTest {
    // A fill bright enough that white text would not read takes dark text: white, yellow and light grey are light;
    // black, blue, red and mid grey are dark.
    @Test fun aFillIsLightWhenWhiteTextWouldNotRead() {
        assertTrue(appIconFillLight(0xFFFFFFFF.toInt()))
        assertTrue(appIconFillLight(0xFFFFEB3B.toInt()))
        assertTrue(appIconFillLight(0xFFE0E0E0.toInt()))
        assertFalse(appIconFillLight(0xFF000000.toInt()))
        assertFalse(appIconFillLight(0xFF1A73E8.toInt()))
        assertFalse(appIconFillLight(0xFFD32F2F.toInt()))
        assertFalse(appIconFillLight(0xFF757575.toInt()))
    }
}
