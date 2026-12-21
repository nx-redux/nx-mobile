package com.nxredux.mobile.ui.nx

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals

class NxTagPillTest {
    private val colors = NxColors()

    @Test fun off_the_pill_a_tag_is_the_secondary_ink() {
        assertEquals(colors.inkDim, nxTagInk(colors, onAccentPill = false))
        assertEquals(Color(0xFFD8D8D8).copy(alpha = 0.38f), nxTagInk(colors, onAccentPill = false))
    }

    @Test fun on_the_accent_pill_a_tag_is_the_on_pill_ink_at_70_percent() {
        assertEquals(colors.onAccent.copy(alpha = 0.70f), nxTagInk(colors, onAccentPill = true))
    }

    @Test fun a_tag_never_takes_the_accent() {
        val red = NxColors(accent = Color.Red)
        assertEquals(nxTagInk(colors, onAccentPill = false), nxTagInk(red, onAccentPill = false))
        assertEquals(nxTagInk(colors, onAccentPill = true), nxTagInk(red, onAccentPill = true))
    }

    @Test fun the_word_is_13_on_a_16_line_whatever_the_font_scale() {
        for (scale in listOf(0.85f, 1f, 1.3f)) {
            val style = nxTagTextStyle(FontFamily.Default, scale)
            assertEquals(13f, style.fontSize.value * scale, 0.001f)
            assertEquals(16f, style.lineHeight.value * scale, 0.001f)
        }
        assertEquals(13.sp, nxTagTextStyle(FontFamily.Default, 1f).fontSize)
    }

    @Test fun the_pill_is_20_tall_padded_8_by_2_and_12_after_its_name() {
        assertEquals(20.dp, NX_TAG_HEIGHT)
        assertEquals(8.dp, NX_TAG_PAD_X)
        assertEquals(2.dp, NX_TAG_PAD_Y)
        assertEquals(1.dp, NX_TAG_OUTLINE)
        assertEquals(12.dp, NX_TAG_GAP)
    }
}
