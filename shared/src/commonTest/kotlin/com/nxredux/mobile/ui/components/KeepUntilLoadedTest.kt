package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

/** Which pictures a holder draws while a new one loads. */
class KeepUntilLoadedTest {
    @Test fun a_loaded_picture_is_drawn_alone() {
        assertEquals(listOf("a"), keptModels("a", "a"))
    }

    @Test fun the_picture_last_drawn_stays_under_a_new_one() {
        assertEquals(listOf("a", "b"), keptModels("a", "b"))
    }
}
