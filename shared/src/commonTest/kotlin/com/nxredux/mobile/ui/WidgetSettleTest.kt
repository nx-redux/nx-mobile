package com.nxredux.mobile.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals

/** A released widget's way to its cell, and a neighbour's glide to a new one. */
class WidgetSettleTest {
    private val size = Size(100f, 100f)

    @Test fun a_release_on_the_cell_settles_nothing() {
        assertEquals(false, widgetSettles(Offset(10f, 10f), size, Offset(10.2f, 10f), size))
    }

    @Test fun a_release_away_from_the_cell_settles() {
        assertEquals(true, widgetSettles(Offset(40f, 10f), size, Offset(10f, 10f), size))
    }

    @Test fun a_frame_let_go_at_another_size_settles() {
        assertEquals(true, widgetSettles(Offset(10f, 10f), Size(130f, 100f), Offset(10f, 10f), size))
    }

    @Test fun a_slow_finger_hands_its_own_speed_to_the_settle() {
        assertEquals(Offset(-300f, 150f), widgetDropVelocity(Offset(100f, 0f), Offset(0f, 100f), Offset(-300f, 150f)))
    }

    @Test fun a_flick_is_held_to_what_cannot_pass_the_cell() {
        // 20 rad/s over 100 px: 2000 px/s on each axis.
        assertEquals(Offset(-2000f, 2000f), widgetDropVelocity(Offset(100f, 0f), Offset(0f, 100f), Offset(-9000f, 9000f)))
    }

    @Test fun a_block_is_drawn_where_it_was_until_it_has_glided_to_its_cell() {
        assertEquals(Offset(-68f, 0f), widgetGlideShift(Offset(0f, 0f), Offset(68f, 0f), held = false))
        assertEquals(Offset.Zero, widgetGlideShift(Offset(68f, 0f), Offset(68f, 0f), held = false))
    }

    @Test fun a_block_a_drag_places_is_not_shifted() {
        assertEquals(Offset.Zero, widgetGlideShift(Offset(0f, 0f), Offset(68f, 0f), held = true))
    }
}
