package com.nxredux.mobile.ui.components

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.theme.NxTextSizes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The spinner's one measure: the text it sits with ([nxSpinnerDiameter], [nxSpinnerGap]). */
class NxSpinnerTest {
    private val at1 = Density(2.625f, fontScale = 1f)
    private fun near(want: Float, got: Dp) = assertEquals(want, got.value, 0.001f)

    @Test fun the_spinner_is_a_fifth_taller_than_its_text_and_sits_three_quarters_of_it_above() {
        near(19.2f, nxSpinnerDiameter(16.sp, at1))
        near(12f, nxSpinnerGap(16.sp, at1))
        near(14.4f, nxSpinnerDiameter(NxTextSizes.modalSmall, at1))
        assertEquals(0.1f, NX_SPINNER_STROKE_OF_DIAMETER)
    }

    @Test fun the_loading_overlays_spinner_follows_the_list_label() {
        val label = nxListLabelSize()
        near(label.value * 1.2f, nxSpinnerDiameter(label, at1))
        near(label.value * 0.75f, nxSpinnerGap(label, at1))
    }

    // Through the density, as the text is: a larger system font size grows the spinner and its gap with the words.
    @Test fun the_spinner_and_its_gap_follow_the_font_scale() {
        val small = Density(2.625f, fontScale = 0.85f)
        near(16f * 0.85f * 1.2f, nxSpinnerDiameter(16.sp, small))
        near(16f * 0.85f * 0.75f, nxSpinnerGap(16.sp, small))
        val large = Density(2.625f, fontScale = 1.3f)
        val text = with(large) { 16.sp.toDp() }
        assertTrue(text.value > 16f)
        near(text.value * 1.2f, nxSpinnerDiameter(16.sp, large))
        near(text.value * 0.75f, nxSpinnerGap(16.sp, large))
    }
}
