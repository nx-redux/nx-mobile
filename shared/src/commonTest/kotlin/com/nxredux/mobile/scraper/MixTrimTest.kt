package com.nxredux.mobile.scraper

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MixTrimTest {
    /** A [w] x [h] picture, clear but for [argb] in the rectangle (left, top, right, bottom; exclusive ends). */
    private fun picture(w: Int, h: Int, l: Int, t: Int, r: Int, b: Int, argb: Int = 0xFF336699.toInt()): ArgbImage {
        val img = ArgbImage(w, h)
        for (y in t until b) for (x in l until r) img.pixels[y * w + x] = argb
        return img
    }

    // The clear room around a Mix goes on every side, unevenly; what is drawn stays pixel for pixel.
    @Test fun a_mixs_clear_sides_are_cut_off() {
        val src = picture(384, 288, 40, 10, 350, 270)
        src.pixels[20 * 384 + 41] = 0xFF00FF00.toInt()
        val out = MixCompositor.trimClear(src)!!
        assertEquals(310, out.width)
        assertEquals(260, out.height)
        assertEquals(0xFF00FF00.toInt(), out[1, 10])
        assertEquals(0xFF336699.toInt(), out[0, 0])
    }

    // A shadow's faint fringe (a lossy encode's alpha noise) is not drawn, a hard shadow is.
    @Test fun a_faint_fringe_is_clear_a_shadow_is_drawn() {
        val src = picture(100, 50, 10, 10, 90, 40)
        src.pixels[5 * 100 + 50] = 0x04000000            // faint
        src.pixels[45 * 100 + 50] = 0x64000000           // the box shadow's alpha 100
        val out = MixCompositor.trimClear(src)!!
        assertEquals(80, out.width)
        assertEquals(36, out.height)
    }

    // Nothing clear at the edges, or nothing drawn: nothing to cut.
    @Test fun a_full_or_empty_picture_is_not_cut() {
        assertNull(MixCompositor.trimClear(picture(100, 50, 0, 0, 100, 50)))
        assertNull(MixCompositor.trimClear(ArgbImage(100, 50)))
    }
}
