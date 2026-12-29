package com.nxredux.mobile.ui.games

import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.runner.PicturePlace
import kotlin.test.Test
import kotlin.test.assertEquals

class SwitcherCardTest {
    private val area = PxRect(0f, 0f, 1000f, 500f)

    @Test
    fun a_4_3_picture_is_limited_by_the_room_above_the_rows() {
        val r = switcherCardRect(area, 4f / 3f, density = 1f) // room: 500 - 12 - 76 = 412 high
        assertEquals(412f, r.height, 0.01f)
        assertEquals(549.33f, r.width, 0.01f)
        assertEquals(12f, r.y, 0.01f)
        assertEquals(225.33f, r.x, 0.01f) // held to the top, centred
    }

    @Test
    fun a_wide_picture_stops_at_93_percent_of_the_width() {
        val r = switcherCardRect(area, 3f, density = 1f)
        assertEquals(930f, r.width, 0.01f)
        assertEquals(310f, r.height, 0.01f)
        assertEquals(35f, r.x, 0.01f)
    }

    @Test
    fun the_area_offset_and_density_carry_through() {
        val r = switcherCardRect(PxRect(100f, 50f, 1000f, 500f), 3f, density = 2f) // top 24, rows 152
        assertEquals(135f, r.x, 0.01f)
        assertEquals(74f, r.y, 0.01f)
    }

    @Test
    fun a_bad_aspect_takes_the_areas() {
        assertEquals(switcherCardRect(area, 2f, 1f), switcherCardRect(area, 0f, 1f))
        assertEquals(switcherCardRect(area, 2f, 1f), switcherCardRect(area, Float.NaN, 1f))
    }

    @Test
    fun grow_goes_to_the_place_written_for_this_window() {
        val place = PicturePlace(1000, 500, 100f, 0f, 800f, 500f)
        assertEquals(PxRect(100f, 0f, 800f, 500f), switcherGrowRect(area, 1000, 500, place, 1.6f))
    }

    @Test
    fun grow_is_a_centred_fit_when_the_window_changed_or_no_place_is_known() {
        val fit = PxRect(166.67f, 0f, 666.67f, 500f) // 4:3 in 1000 x 500
        val stale = PicturePlace(500, 1000, 0f, 0f, 500f, 375f)
        for (p in listOf(stale, null)) {
            val r = switcherGrowRect(area, 1000, 500, p, 4f / 3f)
            assertEquals(fit.x, r.x, 0.01f)
            assertEquals(fit.y, r.y, 0.01f)
            assertEquals(fit.width, r.width, 0.01f)
            assertEquals(fit.height, r.height, 0.01f)
        }
    }
}
