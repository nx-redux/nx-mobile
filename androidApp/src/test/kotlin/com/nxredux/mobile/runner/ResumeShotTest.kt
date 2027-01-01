package com.nxredux.mobile.runner

import com.nxredux.mobile.options.ScreenScaling
import com.nxredux.mobile.options.frontendLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResumeShotTest {
    private val place = PicturePlace(1280, 960, 160f, 48f, 960f, 864f)

    @Test fun native_lays_out_at_the_size_it_was_drawn_at_with_the_offset_set_now() {
        val (w, h) = ResumeShot(640, 576, place).frame(ScreenScaling.NATIVE, 1280, 960)!!
        fun content(frameW: Int, frameH: Int) =
            frontendLayout(1280f, 960f, frameW, frameH, 160f / 144f, ScreenScaling.NATIVE, 32, -32, null).content
        assertEquals(content(160, 144), content(w, h))
    }

    @Test fun native_in_another_window_or_without_a_place_is_not_known() {
        assertNull(ResumeShot(960, 864, place).frame(ScreenScaling.NATIVE, 960, 1280))
        assertNull(ResumeShot(960, 864, null).frame(ScreenScaling.NATIVE, 1280, 960))
    }

    @Test fun the_other_scalings_go_by_the_screenshots_shape() {
        for (scaling in ScreenScaling.entries - ScreenScaling.NATIVE) {
            assertEquals(640 to 576, ResumeShot(640, 576, null).frame(scaling, 1280, 960))
        }
        assertNull(ResumeShot(0, 576, place).frame(ScreenScaling.AUTO, 1280, 960))
    }
}
