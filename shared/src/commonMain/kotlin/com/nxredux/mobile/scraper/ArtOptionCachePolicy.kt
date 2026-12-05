package com.nxredux.mobile.scraper

/**
 * What the Change art preview cache keeps. Previews are only a download away (the links stay in [ArtOptionStore]), so
 * the cache is bounded instead of growing with every game browsed: a month unseen means the player is done with it, and
 * 50 MB is room for a few hundred previews yet small beside the art the library itself holds.
 */
object ArtOptionCachePolicy {
    const val MAX_AGE_MS: Long = 30L * 24 * 60 * 60 * 1000
    const val MAX_BYTES: Long = 50L * 1024 * 1024

    /**
     * How often a shown preview's last-shown time is renewed. A renewal changes the preview's uri version, so an
     * on-screen image reloads once; a day keeps that rare and is far finer than [MAX_AGE_MS].
     */
    const val TOUCH_INTERVAL_MS: Long = 24L * 60 * 60 * 1000

    class Entry(val name: String, val size: Long, val lastShown: Long)

    /** The names to delete at [now]: the unseen for [MAX_AGE_MS], then the longest unseen until the rest fit [MAX_BYTES]. */
    fun evict(entries: Collection<Entry>, now: Long, maxBytes: Long = MAX_BYTES): List<String> {
        val (stale, fresh) = entries.partition { now - it.lastShown > MAX_AGE_MS }
        val doomed = stale.mapTo(ArrayList()) { it.name }
        var total = fresh.sumOf { it.size }
        for (e in fresh.sortedBy { it.lastShown }) {
            if (total <= maxBytes) break
            doomed += e.name
            total -= e.size
        }
        return doomed
    }

    /** Whether a preview last shown at [lastShown] is due its renewal at [now]. */
    fun dueTouch(lastShown: Long, now: Long): Boolean = now - lastShown >= TOUCH_INTERVAL_MS
}
