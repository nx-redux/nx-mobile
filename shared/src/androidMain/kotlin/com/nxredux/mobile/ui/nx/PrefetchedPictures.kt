package com.nxredux.mobile.ui.nx

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A [SkinPictureStore] whose prefetched pictures [decode] on [background] (one thread, low priority: the menu's frames
 * come first). Each name has one decode, run by whichever comes first, the frame asking or the background turn: a
 * frame asking for a picture the background is decoding waits for that decode rather than starting its own, and one
 * asking before its turn decodes it there, the turn then doing nothing. Every picture decoded is kept. While a frame
 * waits on a background decode, [urgency] lifts the background thread to the frame's priority: a low-priority thread
 * on a small core could otherwise take longer than decoding on the main thread would.
 */
class PrefetchedPictures<P : Any>(
    private val decode: (String) -> P?,
    private val background: Executor,
    private val urgency: DecodeUrgency = DecodeUrgency.None,
) : SkinPictureStore<P> {
    private class Decode<P : Any>(private val name: String, private val decode: (String) -> P?) {
        private val claimed = AtomicBoolean(false)
        private val done = CountDownLatch(1)
        @Volatile private var result: P? = null

        /** Decodes unless another caller has; false when it did not. */
        fun run(): Boolean {
            if (!claimed.compareAndSet(false, true)) return false
            try { result = decode(name) } finally { done.countDown() }
            return true
        }

        /** Takes it from the background turn before it starts: true when it had not. */
        fun cancel(): Boolean = claimed.compareAndSet(false, true).also { if (it) done.countDown() }

        val finished: Boolean get() = done.count == 0L

        fun await(): P? { done.await(); return result }
    }

    private val kept = HashMap<String, Decode<P>>()
    private var wanted: Set<String> = emptySet()
    private var paused = false

    override fun picture(name: String): P? {
        val task = kept.getOrPut(name) { Decode(name, decode) }
        if (task.run() || task.finished) return task.await()
        urgency.raise()
        try {
            return task.await()
        } finally {
            urgency.lower()
        }
    }

    override fun prefetch(names: Set<String>) {
        wanted = names
        dropUnstarted { it !in names }
        if (!paused) queue()
    }

    override fun pause() {
        paused = true
        dropUnstarted { true }
    }

    override fun resume() {
        paused = false
        queue()
    }

    private fun queue() {
        for (name in wanted) {
            if (name in kept) continue
            val task = Decode(name, decode)
            try {
                background.execute { task.run() }
                kept[name] = task
            } catch (_: RejectedExecutionException) {
                return   // no background (the screen is going): each is decoded where it is first asked for
            }
        }
    }

    /** Drops the queued decodes of the names [drop] picks that have not started; the loaded and running ones stay. */
    private fun dropUnstarted(drop: (String) -> Boolean) {
        kept.entries.removeAll { (name, task) -> drop(name) && task.cancel() }
    }
}

/** Lifts the background decoding thread while a frame waits on it ([raise]) and puts it back afterwards ([lower]). */
interface DecodeUrgency {
    fun raise()
    fun lower()

    object None : DecodeUrgency {
        override fun raise() = Unit
        override fun lower() = Unit
    }
}
