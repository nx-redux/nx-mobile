package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a closing overlay's holder draws: the live value, else the kept one as leaving, else nothing. */
class OverlayExitTest {
    @Test fun a_live_value_shows_as_it_is() {
        assertEquals("a" to false, overlayShown("a", null))
    }

    @Test fun a_new_value_replaces_the_kept_one_at_once() {
        assertEquals("b" to false, overlayShown("b", "a"))
    }

    @Test fun the_kept_value_shows_as_leaving_once_the_live_one_is_gone() {
        assertEquals("a" to true, overlayShown(null, "a"))
    }

    @Test fun nothing_shows_with_neither() {
        assertNull(overlayShown<String>(null, null))
    }
}
