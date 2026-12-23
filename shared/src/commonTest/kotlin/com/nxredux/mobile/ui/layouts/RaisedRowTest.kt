package com.nxredux.mobile.ui.layouts

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RaisedRowTest {
    // The lifted item takes 80% of a narrow box's width; it and the strip under it keep the block margins, centred.
    @Test fun the_lifted_item_is_most_of_the_width_and_the_block_fits() {
        val g = raisedGeometry(560f, 300f, 2f / 3f)
        assertTrue(g.bigW <= RAISED_SHARE * 300f + 0.01f)
        val blockH = g.bigH * (1 + RAISED_STRIP_SCALE) + RAISED_GAP
        assertTrue(blockH <= 560f - 2 * CAROUSEL_BLOCK_MARGIN + 0.01f, "$blockH")
        assertEquals(560f - (g.bigTop + blockH), g.bigTop, 0.01f)
        // A wide item on the same box keeps the 80% width: the height has room.
        assertEquals(RAISED_SHARE * 300f, raisedGeometry(560f, 300f, 2.5f).bigW, 0.01f)
    }

    // The selection sits lifted at full size; a neighbour one step out sits in the strip, a pitch beside the hole the
    // selection left, at the strip's scale; halfway it is between the two.
    @Test fun an_item_rises_from_the_strip_as_it_becomes_the_selection() {
        val g = raisedGeometry(560f, 300f, 1f)
        assertEquals(Triple(0f, g.bigCentreY, 1f), raisedPlace(g, 0f))
        val (x1, y1, s1) = raisedPlace(g, 1f)
        assertEquals(g.pitch, x1, 0.01f); assertEquals(g.stripCentreY, y1, 0.01f); assertEquals(RAISED_STRIP_SCALE, s1, 0.01f)
        assertEquals(-2 * g.pitch, raisedPlace(g, -2f).first, 0.01f)
        val (_, yHalf, sHalf) = raisedPlace(g, 0.5f)
        assertEquals((g.bigCentreY + g.stripCentreY) / 2, yHalf, 0.01f)
        assertEquals((1f + RAISED_STRIP_SCALE) / 2, sHalf, 0.01f)
    }
}
