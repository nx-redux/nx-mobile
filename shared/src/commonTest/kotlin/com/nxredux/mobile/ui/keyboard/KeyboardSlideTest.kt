package com.nxredux.mobile.ui.keyboard

import com.nxredux.mobile.ui.nx.NxMotion
import com.nxredux.mobile.ui.nx.modalDrawnAtOnce
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The keyboard's slide over the page, and the top a prompt's box keeps clear of meanwhile. */
class KeyboardSlideTest {
    @Test fun it_starts_its_own_height_under_its_place_and_rests_on_it() {
        assertEquals(300f, keyboardSlideY(1f, 300f))
        assertEquals(150f, keyboardSlideY(0.5f, 300f))
        assertEquals(0f, keyboardSlideY(0f, 300f))
    }

    @Test fun it_never_rises_over_its_place_nor_drops_past_its_height() {
        assertEquals(0f, keyboardSlideY(-0.1f, 300f))
        assertEquals(300f, keyboardSlideY(1.2f, 300f))
    }

    @Test fun a_prompt_clears_the_resting_top_while_the_keyboard_is_up() {
        assertEquals(420f, keyboardTopFor(420f, leaving = false))
    }

    @Test fun a_leaving_keyboard_holds_no_room() {
        assertNull(keyboardTopFor(420f, leaving = true))
    }

    @Test fun no_top_before_the_keyboard_is_placed() {
        assertNull(keyboardTopFor(null, leaving = false))
    }

    @Test fun it_leaves_quicker_than_it_arrives() {
        assertTrue(NxMotion.SETTLE < NxMotion.TRAVEL)
    }

    @Test fun a_typed_prompt_and_a_box_over_the_keyboard_wait_a_frame_for_their_place() {
        assertFalse(modalDrawnAtOnce(typed = true, keyboardUp = false))
        assertFalse(modalDrawnAtOnce(typed = false, keyboardUp = true))
        assertTrue(modalDrawnAtOnce(typed = false, keyboardUp = false))
    }
}
