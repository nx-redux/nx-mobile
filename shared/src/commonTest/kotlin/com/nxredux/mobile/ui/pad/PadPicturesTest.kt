package com.nxredux.mobile.ui.pad

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PadPicturesTest {
    private fun near(expected: Float, actual: Int) = assertTrue(abs(expected - actual) <= 1f, "$actual, not $expected")

    @Test fun everyConsolesPadHasItsPixelSize() {
        val missing = (consolePadsById.values + androidPad).map { it.name }.filter { it !in padPixels }
        assertTrue(missing.isEmpty(), "no pixel size for $missing")
    }

    @Test fun aPadIsDecodedAtItsUsesShareOfItsDrawnSize() {
        val wide = PadPixels(640, 320)
        // Fit in 400 × 400: drawn 400 × 200, decoded at the share of that.
        for (share in listOf(CAROUSEL_PAD_DECODE_SHARE, LIST_PAD_DECODE_SHARE)) {
            val (w, h) = padDecodeSize(wide, 400, 400, share)
            near(400 * share, w)
            near(200 * share, h)
        }
    }

    @Test fun aTallPadIsHeldToTheBoxsHeight() {
        val (w, h) = padDecodeSize(PadPixels(160, 640), 600, 320, LIST_PAD_DECODE_SHARE)   // drawn 80 × 320
        near(80 * LIST_PAD_DECODE_SHARE, w)
        near(320 * LIST_PAD_DECODE_SHARE, h)
    }

    @Test fun aPadIsNeverDecodedLargerThanItsFile() {
        assertEquals(640 to 320, padDecodeSize(PadPixels(640, 320), 4000, 4000, CAROUSEL_PAD_DECODE_SHARE))
    }

    @Test fun aPadIsNeverDecodedToNothing() {
        val (w, h) = padDecodeSize(PadPixels(155, 640), 1, 1, LIST_PAD_DECODE_SHARE)
        assertTrue(w >= 1 && h >= 1)
    }

    @Test fun onlyTheNeighboursWithinReachArePrefetchedNearestFirst() {
        val pads = listOf("a", "b", "c", "d", "e", "f", "g", "h", "i", "j")
        assertEquals(listOf("f", "d", "g", "c", "h", "b"), padPrefetchOrder(pads, 4, 3))
    }

    @Test fun thePrefetchNeverHoldsMoreThanTheReachEachSide() {
        val pads = (0 until 40).map { "p$it" }
        for (at in pads.indices) assertTrue(padPrefetchOrder(pads, at, 3).size <= 6, "at $at")
    }

    @Test fun theSelectionsOwnPadIsLeftToItsPainter() {
        val pads = listOf("a", "x", "a", null, "b")
        assertEquals(listOf("x", "b"), padPrefetchOrder(pads, 2, 2))   // 3 (none), 1 (x), 4 (b), 0 (a: the selection's own)
    }

    @Test fun onlyAnErrorCountsAsFailed() {
        assertEquals(PadFetch.FAILED, padFetchOutcome(cancelled = false, error = true, kept = false))
        assertEquals(PadFetch.KEPT, padFetchOutcome(cancelled = false, error = false, kept = true))
        // Decoded, but the cache kept nothing (it holds none while the menu is hidden): not a failure.
        assertEquals(PadFetch.UNKEPT, padFetchOutcome(cancelled = false, error = false, kept = false))
        assertEquals(PadFetch.DROPPED, padFetchOutcome(cancelled = true, error = false, kept = false))
    }

    @Test fun theNextPadIsTheNearestNeitherHeldNorFailed() {
        val held = setOf("b")
        assertEquals("c", padPrefetchNext(listOf("a", "b", "c"), { it in held }, failed = setOf("a"), stalled = false))
        assertEquals(null, padPrefetchNext(listOf("a", "b"), { it in held }, failed = setOf("a"), stalled = false))
    }

    @Test fun nothingMoreIsDecodedOnceTheCacheKeepsNothing() {
        // Until the window changes or the menu shows again, a decode the cache would drop is not made.
        assertEquals(null, padPrefetchNext(listOf("a", "b", "c"), { false }, failed = emptySet(), stalled = true))
    }
}
