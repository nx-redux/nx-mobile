package com.nxredux.mobile.runner

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PicturePlaceTest {
    @Test
    fun round_trip() {
        val p = PicturePlace(1080, 2400, 0f, 120.5f, 1080f, 810f)
        assertEquals(p, PicturePlace.decode(p.encode()))
    }

    @Test
    fun damaged_text_is_no_place() {
        val damaged = listOf(
            "", "1080 2400 0 0", "a b c d e f", "1080 2400 0 0 0 810", "1080 2400 0 0 1080 810 9",
            "0 2400 0 0 1080 810", "1080 2400 NaN 0 1080 810", "1080 2400 0 0 Infinity 810",
        )
        for (t in damaged) assertNull(PicturePlace.decode(t), t)
    }
}
