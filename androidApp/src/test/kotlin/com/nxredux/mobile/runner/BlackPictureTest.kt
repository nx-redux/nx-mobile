package com.nxredux.mobile.runner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackPictureTest {
    private fun row(vararg rgb: Int) = IntArray(rgb.size) { rgb[it] or (0xff shl 24) }

    @Test fun black_and_video_black_are_black() = assertTrue(isBlack(row(0x000000, 0x101010, 0x080004)))

    @Test fun one_lit_pixel_in_any_channel_is_not() {
        for (lit in listOf(0x400000, 0x004000, 0x000040)) assertFalse(isBlack(row(0, lit, 0)))
    }
}
