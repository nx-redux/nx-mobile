package com.nxredux.mobile.ui.components

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A progress page's one slot under its status line: the bar, or the spinner in its place ([nxProgressSlot]). */
class ProgressSlotTest {
    private fun near(want: Float, got: Dp) = assertEquals(want, got.value, 0.001f)

    // The slot is laid out the same for the bar and the spinner, so the status line keeps its place when they swap.
    @Test fun the_slot_is_the_status_gap_and_the_bar() {
        near(16.12f + 4f, nxProgressSlot(16.12.sp))
    }

    // Centred on the bar's line (2 above the slot's foot), clear of the status line above at every font size.
    @Test fun the_spinner_centres_on_the_bars_line() {
        for (scale in listOf(0.85f, 1f, 1.3f)) {
            val d = Density(2.625f, fontScale = scale)
            val status = 16.12.sp
            val top = nxProgressSpinnerTop(status, d)
            near(nxProgressSlot(status).value - 2f, top + nxSpinnerDiameter(status, d) / 2)
            assertTrue(top.value > 0f, "scale $scale: top $top")
        }
        near(20.12f - 2f - 19.344f / 2, nxProgressSpinnerTop(16.12.sp, Density(2.625f)))
    }
}
