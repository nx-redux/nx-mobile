package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

/** The hint bar's own width: the space it is given, or its hints' when asked unbounded (an intrinsic width). */
class HintBarWidthTest {
    @Test fun aBoundedBarTakesItsWidth() {
        assertEquals(1000, hintBarWidth(bounded = true, maxWidth = 1000, hints = 420))
    }

    // NxEmptyState sizes its bar to the hints (IntrinsicSize.Max): unbounded, the bar is its hints' width, never Int.MAX.
    @Test fun anUnboundedBarIsItsHintsWidth() {
        assertEquals(420, hintBarWidth(bounded = false, maxWidth = Int.MAX_VALUE, hints = 420))
    }

    // Every bar starts its hints at its start edge unless a row asks for its end (something else holds the start).
    @Test fun hintsStartAtTheBarsStartUnlessAskedForTheEnd() {
        assertEquals(0, hintBarStartX(alignEnd = false, bounded = true, maxWidth = 1000, hints = 420))
        assertEquals(580, hintBarStartX(alignEnd = true, bounded = true, maxWidth = 1000, hints = 420))
        assertEquals(0, hintBarStartX(alignEnd = true, bounded = false, maxWidth = 1000, hints = 420))   // an intrinsic width: nothing to push against
        assertEquals(0, hintBarStartX(alignEnd = true, bounded = true, maxWidth = 300, hints = 420))
    }
}
