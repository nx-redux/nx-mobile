package com.nxredux.mobile.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** The PIN prompt's filled dots: the live count, a wrong entry's kept while its shake runs. */
class KidsPinDotsTest {
    @Test fun no_shake_draws_the_live_count() {
        assertEquals(0, pinDotsShown(live = 0, held = null))
        assertEquals(4, pinDotsShown(live = 4, held = null))
        assertEquals(KIDS_PIN_LENGTH, pinDotsShown(live = KIDS_PIN_LENGTH, held = null))
    }

    @Test fun a_shake_keeps_the_wrong_entrys_dots() {
        assertEquals(6, pinDotsShown(live = 0, held = 6))
    }

    @Test fun a_digit_typed_during_the_shake_shows_at_once() {
        assertEquals(1, pinDotsShown(live = 1, held = 6))   // never hidden behind the held row
        assertEquals(2, pinDotsShown(live = 2, held = 6))
    }
}
