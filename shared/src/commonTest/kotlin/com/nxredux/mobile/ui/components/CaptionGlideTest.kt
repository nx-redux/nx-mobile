package com.nxredux.mobile.ui.components

import androidx.compose.animation.core.Animatable
import kotlin.test.Test
import kotlin.test.assertEquals

class CaptionGlideTest {

    @Test
    fun a_caption_that_goes_leaves_no_height_to_place_the_row_by() {
        val glide = CaptionGlide()
        val caption = Animatable(40f)
        glide.enter(caption)
        assertEquals(40f, glide.value())
        glide.leave(caption)
        assertEquals(0f, glide.value())
    }

    @Test
    fun a_caption_replaced_by_another_does_not_take_its_height_away() {
        val glide = CaptionGlide()
        val old = Animatable(40f)
        glide.enter(old)
        glide.enter(Animatable(80f))   // composed before the old one's effect is disposed
        glide.leave(old)
        assertEquals(80f, glide.value())
    }
}
