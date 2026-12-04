package com.nxredux.mobile.ui

/**
 * The pictures waiting to be drawn at full size and kept on disk, by key, at most [cap]: the newest is taken first and
 * past the cap the oldest goes, as the tiles asked for last are the ones on screen now. Nothing is queued while the
 * menu is out of sight, and a take while it is drops every pending one: the work never competes with a game, and a
 * picture dropped is drawn small again and queued anew the next time it is shown. Not thread-safe: callers lock.
 */
internal class ArtKeepQueue<K, T>(private val cap: Int) {
    private val pending = LinkedHashMap<K, T>()   // oldest first

    /** Queues [item] under [key] as the newest (replacing one queued under it); false, and nothing queued, unless [inFront]. */
    fun offer(key: K, item: T, inFront: Boolean): Boolean {
        if (!inFront) return false
        pending.remove(key)
        pending[key] = item
        while (pending.size > cap) pending.remove(pending.keys.first())
        return true
    }

    /** The newest pending item, removed; null when none, or when not [inFront] (every pending one dropped). */
    fun take(inFront: Boolean): T? {
        if (!inFront) { pending.clear(); return null }
        val key = pending.keys.lastOrNull() ?: return null
        return pending.remove(key)
    }
}
