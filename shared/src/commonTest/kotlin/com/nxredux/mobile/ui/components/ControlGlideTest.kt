package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Where a segmented button's pill is mid-glide, and which label is lit. */
class ControlGlideTest {
    private val a = SegmentSpan(0f, 40f)
    private val b = SegmentSpan(40f, 80f)

    @Test fun the_pill_rests_on_its_segment() {
        assertEquals(b, segmentPill(null, b, 1f))
        assertEquals(b, segmentPill(a, b, 1f))
    }

    @Test fun the_pill_starts_where_it_was() {
        assertEquals(a, segmentPill(a, b, 0f))
    }

    @Test fun the_pill_moves_and_stretches_between_two_segments() {
        assertEquals(SegmentSpan(20f, 60f), segmentPill(a, b, 0.5f))
    }

    @Test fun no_pill_before_its_segment_is_laid_out() {
        assertNull(segmentPill(a, null, 0.5f))
    }

    @Test fun the_label_the_pill_covers_most_of_is_lit() {
        assertEquals(0, segmentLit(0, 2, 0f))
        assertEquals(0, segmentLit(0, 2, 0.49f))
        assertEquals(2, segmentLit(0, 2, 0.5f))
        assertEquals(2, segmentLit(0, 2, 1f))
    }
}
