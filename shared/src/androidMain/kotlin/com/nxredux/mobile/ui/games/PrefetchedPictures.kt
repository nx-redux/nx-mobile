package com.nxredux.mobile.ui.games

import com.nxredux.mobile.ui.pad.SkinPictureStore
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A [SkinPictureStore] whose prefetched pictures [decode] on [background] (one thread, low priority: the menu's frames
 * come first). Each name has one decode, run by whichever comes first, the frame asking or the background turn: a
 * frame asking for a picture the background is decoding waits for that decode rather than starting its own, and one
 * asking before its turn decodes it there, the turn then doing nothing. Every picture decoded is kept, and so is a
 * frame's own failed decode (a picture that will not read stays missing); a [release] drops only those no frame has
 * asked for yet. A failed background decode is not kept (memory may have been short just then), so the frame asking for
 * it decodes it again itself. While a frame waits on a background decode, [urgency] lifts the background thread to the
 * frame's priority: a low-priority thread on a small core could otherwise take longer than decoding on the main thread
 * would.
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

        /** The background turn ran it. */
        @Volatile var behind = false
            private set

        /** A frame has asked for it: something drawn may hold the picture. */
        var asked = false

        /** Decodes unless another caller has, [background] for the background turn; false when it did not. */
        fun run(background: Boolean = false): Boolean {
            if (!claimed.compareAndSet(false, true)) return false
            behind = background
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
        task.asked = true
        val result = if (task.run() || task.finished) task.await() else {
            urgency.raise()
            try { task.await() } finally { urgency.lower() }
        }
        if (result != null || !task.behind) return result
        val again = Decode(name, decode).also { it.asked = true; kept[name] = it }
        again.run()
        return again.await()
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

    override fun release() {
        kept.entries.removeAll { (_, task) -> !task.asked && (task.finished || task.cancel()) }
    }

    private fun queue() {
        for (name in wanted) {
            if (name in kept) continue
            val task = Decode(name, decode)
            try {
                background.execute { task.run(background = true) }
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
