package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.OptionTextSize
import kotlin.test.Test
import kotlin.test.assertEquals

class CaptionTextFloorTest {
    private val small = nxTextScale(OptionTextSize.SMALL.ofListLabel)
    private val large = nxTextScale(OptionTextSize.LARGE.ofListLabel)

    // Small on a small screen: the name 16 → 14 sp, the details stay at 12 sp.
    @Test fun small_on_a_small_screen_keeps_14_and_12() {
        assertEquals(14f, flooredTextSp(CARD_NAME_LARGE * LEFT_NAME_SHARE, small, CAPTION_NAME_FLOOR), 1e-3f)
        assertEquals(12f, flooredTextSp(CARD_NAME_LARGE * LEFT_NAME_SHARE * SMALL_CAPTION_INFO_SHARE, small, CAPTION_INFO_FLOOR), 1e-3f)
    }

    // Small on a phone: the name 18 → 14 sp (not 13.5), the details 14.4 → 12 sp (not 10.8).
    @Test fun small_on_a_phone_keeps_14_and_12() {
        assertEquals(14f, flooredTextSp(CARD_NAME_LARGE, small, CAPTION_NAME_FLOOR), 1e-3f)
        assertEquals(12f, flooredTextSp(CARD_NAME_LARGE * STACK_INFO_SHARE, small, CAPTION_INFO_FLOOR), 1e-3f)
    }

    // Large is untouched, and a size already under the floor at Large is never raised.
    @Test fun large_and_tiny_sizes_stay_as_they_are() {
        assertEquals(CARD_NAME_LARGE, flooredTextSp(CARD_NAME_LARGE, large, CAPTION_NAME_FLOOR), 1e-3f)
        assertEquals(11f, flooredTextSp(11f, large, CAPTION_INFO_FLOOR), 1e-3f)
        assertEquals(11f, flooredTextSp(11f, small, CAPTION_INFO_FLOOR), 1e-3f)
    }
}
