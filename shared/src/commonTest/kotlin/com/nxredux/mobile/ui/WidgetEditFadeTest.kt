package com.nxredux.mobile.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Edit's fade on the Widgets page: where it starts, and how its controls ease along it. */
class WidgetEditFadeTest {
    @Test fun a_page_that_opens_in_edit_shows_it_whole() {
        assertEquals(1f, widgetEditFadeStart(editing = true))
    }

    @Test fun a_page_out_of_edit_starts_with_none_of_it() {
        assertEquals(0f, widgetEditFadeStart(editing = false))
    }

    @Test fun a_control_is_gone_at_the_fades_start_and_whole_at_its_end() {
        assertEquals(0f, widgetControlFade(0f))
        assertEquals(1f, widgetControlFade(1f))
    }

    @Test fun a_control_runs_ahead_of_the_plain_fade() {
        assertTrue(widgetControlFade(0.5f) > 0.5f)
    }

    @Test fun a_fade_past_its_ends_is_held_to_them() {
        assertEquals(0f, widgetControlFade(-0.2f))
        assertEquals(1f, widgetControlFade(1.2f))
    }
}
