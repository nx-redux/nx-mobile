package com.nxredux.mobile.ui.games

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The menu skin's boards: the drawn one decoded at once, the rest one at a time behind it, each decoded once and kept,
 * but for a failed background decode, which the frame asking tries again.
 */
class PrefetchedPicturesTest {
    /** Runs what it is handed only when the test says. */
    private class Queue : Executor {
        val pending = ArrayDeque<Runnable>()
        override fun execute(command: Runnable) { pending.addLast(command) }
        fun runAll() { while (pending.isNotEmpty()) pending.removeFirst().run() }
    }

    private val decoded = mutableListOf<String>()
    private val queue = Queue()
    private val pictures = PrefetchedPictures({ name: String -> synchronized(decoded) { decoded += name }; "bitmap $name" }, queue)

    @Test
    fun theDrawnBoardDecodesWhereItIsAsked() {
        assertEquals("bitmap portrait", pictures.picture("portrait"))
        assertEquals(listOf("portrait"), decoded)
        assertTrue(queue.pending.isEmpty())
    }

    @Test
    fun prefetchedBoardsDecodeBehindTheFrameEachOnce() {
        pictures.picture("portrait")
        pictures.prefetch(setOf("portrait", "landscape", "parts"))
        assertEquals(listOf("portrait"), decoded)
        assertEquals(2, queue.pending.size)   // one task a board, the drawn one not again
        queue.runAll()
        assertEquals(listOf("portrait", "landscape", "parts"), decoded)
        assertEquals("bitmap landscape", pictures.picture("landscape"))
        assertEquals(3, decoded.size)
    }

    @Test
    fun aBoardAskedBeforeItsTurnDecodesThereAndItsTurnDoesNothing() {
        pictures.prefetch(setOf("landscape"))
        assertEquals("bitmap landscape", pictures.picture("landscape"))
        queue.runAll()
        assertEquals(listOf("landscape"), decoded)
    }

    @Test
    fun aBoardAskedWhileItDecodesBehindWaitsForThatDecode() {
        val inDecode = CountDownLatch(1)
        val release = CountDownLatch(1)
        val count = java.util.concurrent.atomic.AtomicInteger()
        val worker = Executors.newSingleThreadExecutor()
        val urgency = mutableListOf<String>()
        val raised = CountDownLatch(1)
        try {
            val slow = PrefetchedPictures({ name: String -> count.incrementAndGet(); inDecode.countDown(); release.await(5, TimeUnit.SECONDS); "bitmap $name" }, worker,
                object : DecodeUrgency {
                    override fun raise() { synchronized(urgency) { urgency += "raise" }; raised.countDown() }
                    override fun lower() { synchronized(urgency) { urgency += "lower" } }
                })
            slow.prefetch(setOf("fold"))
            assertTrue(inDecode.await(5, TimeUnit.SECONDS))
            var got: String? = null
            val asker = Thread { got = slow.picture("fold") }.apply { start() }
            assertTrue(raised.await(5, TimeUnit.SECONDS))   // waiting on the decode under way, not decoding its own
            assertTrue(asker.isAlive)
            release.countDown()
            asker.join(5000)
            assertEquals("bitmap fold", got)
            assertEquals(1, count.get())
            assertEquals(listOf("raise", "lower"), urgency)   // the decode waited on runs at the frame's priority, then back
        } finally {
            worker.shutdownNow()
        }
    }

    @Test
    fun noWaitNoUrgency() {
        val urgency = mutableListOf<String>()
        val p = PrefetchedPictures({ name: String -> name }, queue, object : DecodeUrgency {
            override fun raise() { urgency += "raise" }
            override fun lower() { urgency += "lower" }
        })
        p.prefetch(setOf("landscape"))
        p.picture("landscape")   // before its turn: decoded here
        queue.runAll()
        p.picture("landscape")   // loaded
        p.picture("portrait")    // never queued
        assertEquals(emptyList(), urgency)
    }

    @Test
    fun theWorkerGoesBackDownWhenTheDecodeWaitedOnFails() {
        val urgency = mutableListOf<String>()
        val inDecode = CountDownLatch(1)
        val release = CountDownLatch(1)
        val raised = CountDownLatch(1)
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val worker = Executors.newSingleThreadExecutor()
        try {
            // The background's decode throws; the frame's own, after it, reads the board.
            val failing = PrefetchedPictures({ name: String ->
                if (calls.incrementAndGet() > 1) return@PrefetchedPictures "bitmap $name"
                inDecode.countDown(); release.await(5, TimeUnit.SECONDS); throw IllegalStateException("bad picture")
            }, worker,
                object : DecodeUrgency {
                    override fun raise() { synchronized(urgency) { urgency += "raise" }; raised.countDown() }
                    override fun lower() { synchronized(urgency) { urgency += "lower" } }
                })
            failing.prefetch(setOf("fold"))
            assertTrue(inDecode.await(5, TimeUnit.SECONDS))
            var got: String? = "unset"
            val asker = Thread { got = failing.picture("fold") }.apply { start() }
            assertTrue(raised.await(5, TimeUnit.SECONDS))
            release.countDown()
            asker.join(5000)
            assertEquals("bitmap fold", got)
            assertEquals(listOf("raise", "lower"), synchronized(urgency) { urgency.toList() })
        } finally {
            worker.shutdownNow()
        }
    }

    // A background decode that fails (memory short then) is not kept: the frame asking decodes the board itself, and
    // what that gives is kept.
    @Test
    fun aFailedBackgroundDecodeIsTriedAgainByTheFrame() {
        var calls = 0
        val p = PrefetchedPictures({ name: String -> calls++; if (calls == 1) null else "bitmap $name" }, queue)
        p.prefetch(setOf("fold"))
        queue.runAll()
        assertEquals("bitmap fold", p.picture("fold"))
        assertEquals("bitmap fold", p.picture("fold"))
        assertEquals(2, calls)
    }

    // The frame's own decode failing is kept as missing, as is the frame's retry of a failed background decode.
    @Test
    fun aFailedFrameDecodeStaysMissing() {
        var calls = 0
        val p = PrefetchedPictures({ _: String -> calls++; null }, queue)
        assertNull(p.picture("fold"))
        assertNull(p.picture("fold"))
        assertEquals(1, calls)
        p.prefetch(setOf("landscape"))
        queue.runAll()
        assertNull(p.picture("landscape"))
        assertNull(p.picture("landscape"))
        assertEquals(3, calls)
    }

    @Test
    fun loadedBoardsStayWhatEverIsPrefetchedNext() {
        pictures.prefetch(setOf("portrait", "landscape"))
        queue.runAll()
        pictures.prefetch(emptySet())
        pictures.picture("portrait"); pictures.picture("landscape")
        assertEquals(listOf("portrait", "landscape"), decoded)
    }

    @Test
    fun nothingWantedCancelsWhatHasNotStarted() {
        pictures.prefetch(setOf("landscape", "fold"))
        pictures.prefetch(emptySet())
        queue.runAll()
        assertEquals(emptyList(), decoded)
        pictures.picture("fold")
        assertEquals(listOf("fold"), decoded)
    }

    @Test
    fun pausingCancelsWhatHasNotStartedAndResumingQueuesItAgain() {
        pictures.prefetch(setOf("landscape", "fold"))
        pictures.pause()
        queue.runAll()
        assertEquals(emptyList(), decoded)
        pictures.prefetch(setOf("landscape", "fold"))   // asked again while hidden: still nothing queued
        assertTrue(queue.pending.isEmpty())
        pictures.resume()
        queue.runAll()
        assertEquals(listOf("landscape", "fold"), decoded)
    }

    @Test
    fun releasingDropsTheBoardsNoFrameAskedForAndResumingDecodesThemAgain() {
        pictures.picture("portrait")
        pictures.prefetch(setOf("portrait", "landscape", "fold"))
        queue.runAll()
        pictures.picture("fold")   // drawn once (a fold): a frame may still hold it, so it stays
        pictures.pause()
        pictures.release()
        decoded.clear()
        pictures.resume()
        queue.runAll()
        assertEquals(listOf("landscape"), decoded)
        pictures.picture("portrait"); pictures.picture("fold")
        assertEquals(listOf("landscape"), decoded)
    }

    @Test
    fun aRefusedQueueLeavesTheBoardToItsFirstAsk() {
        val refusing = PrefetchedPictures({ name: String -> decoded += name; name }, Executor { throw java.util.concurrent.RejectedExecutionException() })
        refusing.prefetch(setOf("landscape"))
        assertEquals("landscape", refusing.picture("landscape"))
        assertEquals(listOf("landscape"), decoded)
    }
}
