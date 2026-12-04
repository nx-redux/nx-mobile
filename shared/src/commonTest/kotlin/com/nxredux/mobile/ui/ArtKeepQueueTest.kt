package com.nxredux.mobile.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArtKeepQueueTest {
    private fun ArtKeepQueue<String, String>.drain(): List<String> = generateSequence { take(inFront = true) }.toList()

    // The tiles asked for last are the ones on screen now: they are kept first.
    @Test fun theNewestIsKeptFirst() {
        val q = ArtKeepQueue<String, String>(cap = 8)
        q.offer("a", "A", inFront = true); q.offer("b", "B", inFront = true); q.offer("c", "C", inFront = true)
        assertEquals(listOf("C", "B", "A"), q.drain())
    }

    // Past the cap the oldest goes: a tile scrolled past long ago draws small again if it is ever shown.
    @Test fun pastTheCapTheOldestIsDropped() {
        val q = ArtKeepQueue<String, String>(cap = 3)
        for (k in listOf("a", "b", "c", "d")) q.offer(k, k.uppercase(), inFront = true)
        assertEquals(listOf("D", "C", "B"), q.drain())
    }

    // A picture asked for again is queued once, as the newest.
    @Test fun aPictureAskedAgainMovesToTheFront() {
        val q = ArtKeepQueue<String, String>(cap = 8)
        q.offer("a", "A", inFront = true); q.offer("b", "B", inFront = true); q.offer("a", "A2", inFront = true)
        assertEquals(listOf("A2", "B"), q.drain())
    }

    // Nothing is queued while the menu is out of sight.
    @Test fun nothingIsQueuedWhileHidden() {
        val q = ArtKeepQueue<String, String>(cap = 8)
        assertFalse(q.offer("a", "A", inFront = false))
        assertTrue(q.offer("b", "B", inFront = true))
        assertEquals(listOf("B"), q.drain())
    }

    // Hidden when the next would start: every pending one is dropped, not kept for later.
    @Test fun hiddenAtTheNextDropsEveryPendingOne() {
        val q = ArtKeepQueue<String, String>(cap = 8)
        q.offer("a", "A", inFront = true); q.offer("b", "B", inFront = true)
        assertNull(q.take(inFront = false))
        assertNull(q.take(inFront = true))
    }
}
