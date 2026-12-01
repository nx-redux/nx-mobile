package com.nxredux.mobile.ui

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * The places the app keeps decoded pictures in (the image loader's memory cache, and any cache of its own), each with a
 * way to let them go, so one memory signal from the system empties them all. A holder registers once, by name, when
 * it first holds anything; registering the same name again replaces it, so a holder built twice is still released once.
 *
 * A release may come at any moment on the main thread: between frames, while a load is in flight. A holder's release
 * therefore only drops its references (a picture on screen stays drawn by whatever already holds it, and is decoded
 * again the next time it is asked for) and never recycles a bitmap. Registering and releasing are safe from any thread.
 */
@OptIn(ExperimentalAtomicApi::class)
class PictureHolderSet {
    private val holders = AtomicReference<Map<String, () -> Unit>>(emptyMap())

    /** Adds [release] under [name], replacing a holder already registered by that name. */
    fun register(name: String, release: () -> Unit) {
        while (true) {
            val now = holders.load()
            if (holders.compareAndSet(now, now + (name to release))) return
        }
    }

    /** Removes the holder registered as [name], if any. */
    fun unregister(name: String) {
        while (true) {
            val now = holders.load()
            if (name !in now || holders.compareAndSet(now, now - name)) return
        }
    }

    /** Removes [name]'s entry only while it is still [release] (a newer holder under that name stays). */
    fun unregister(name: String, release: () -> Unit) {
        while (true) {
            val now = holders.load()
            if (now[name] !== release || holders.compareAndSet(now, now - name)) return
        }
    }

    /**
     * Calls the holder registered as [name] alone, for a release while the menu shows: the other holders may keep
     * pictures on screen. False when none is registered by that name. One that throws is passed to [onError], as in
     * [releaseAll]: a release comes from the main thread, where a cache failing to empty must not end the app.
     */
    fun release(name: String, onError: (name: String, error: Throwable) -> Unit = { _, _ -> }): Boolean {
        val release = holders.load()[name] ?: return false
        try {
            release()
        } catch (e: Throwable) {
            onError(name, e)
        }
        return true
    }

    /**
     * Calls every holder registered now. One that throws is passed to [onError] and the rest still run: a picture cache
     * failing to empty must not keep the others full.
     */
    fun releaseAll(onError: (name: String, error: Throwable) -> Unit = { _, _ -> }) {
        for ((name, release) in holders.load()) {
            try {
                release()
            } catch (e: Throwable) {
                onError(name, e)
            }
        }
    }

    /**
     * The system's memory signal at [level] (its trim levels): everything is released once the app's screens are all
     * hidden (a game in front, the app in the background); while a screen is visible the pictures stay, so the menu
     * never decodes what it shows again for nothing. True when it released.
     */
    fun onTrim(level: Int, onError: (name: String, error: Throwable) -> Unit = { _, _ -> }): Boolean {
        if (level < TRIM_RELEASE_FROM) return false
        releaseAll(onError)
        return true
    }
}

/** The lowest trim level that releases the pictures: the platform's "UI hidden"; every level below it is sent while visible. */
private const val TRIM_RELEASE_FROM = 20

/** The process's picture holders, released together by the app's memory callback. */
val PictureHolders = PictureHolderSet()
