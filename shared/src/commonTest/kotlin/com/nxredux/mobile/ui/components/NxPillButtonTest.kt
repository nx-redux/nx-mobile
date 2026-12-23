package com.nxredux.mobile.ui.components

import com.nxredux.mobile.ui.theme.NxDefaults
import kotlin.test.Test
import kotlin.test.assertEquals

class NxPillButtonTest {
    private val colors = NxDefaults.colors

    @Test fun the_main_action_is_filled_the_second_ringed_the_quiet_one_bare() {
        assertEquals(NxPillLook.FILLED, nxPillLook(NxPillWeight.MAIN))
        assertEquals(NxPillLook.RINGED, nxPillLook(NxPillWeight.SECOND))
        assertEquals(NxPillLook.BARE, nxPillLook(NxPillWeight.QUIET))
    }

    @Test fun the_pad_on_a_button_fills_it_whatever_its_weight() {
        for (weight in NxPillWeight.entries) assertEquals(NxPillLook.FILLED, nxPillLook(weight, lit = true), "$weight")
    }

    @Test fun a_filled_button_has_the_accents_text_and_any_other_its_own() {
        assertEquals(colors.onAccent, nxPillInk(colors, NxPillLook.FILLED))
        assertEquals(colors.onAccent, nxPillInk(colors, NxPillLook.FILLED, rest = colors.hint))
        assertEquals(colors.listText, nxPillInk(colors, NxPillLook.RINGED))
        assertEquals(colors.listText, nxPillInk(colors, NxPillLook.BARE))
        assertEquals(colors.hint, nxPillInk(colors, NxPillLook.BARE, rest = colors.hint))
    }
}
