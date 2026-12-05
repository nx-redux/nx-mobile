package com.nxredux.mobile.scraper

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The images Optimize images left as they are for good ([ScrapeEngine.OptimizedImage.settled]: no smaller as WebP,
 * undecodable), kept in the app-private [FILE] beside the written-art log, one `path<TAB>bytes<TAB>modified` per line
 * (modified empty when the provider reports none). Without it such a file would count in the row's size and be read
 * again on every run. Keyed by size and modified time too, so a file replaced at the same path is looked at again.
 */
class OptimizeKept(private val host: ArtworkHost) {
    private data class Key(val path: String, val bytes: Long, val modified: Long?)

    private val mutex = Mutex()
    private var keys: MutableSet<Key>? = null

    private fun keyOf(c: ScrapeEngine.OptimizeCandidate) = Key(c.path, c.bytes, c.modified)

    private suspend fun load(): MutableSet<Key> = keys ?: host.readPrivate(FILE).orEmpty().lineSequence().mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 3) return@mapNotNull null
        Key(parts[0], parts[1].toLongOrNull() ?: return@mapNotNull null, parts[2].toLongOrNull())
    }.toMutableSet().also { keys = it }

    private suspend fun save(set: Set<Key>) =
        host.writePrivate(FILE, set.joinToString("") { "${it.path}\t${it.bytes}\t${it.modified ?: ""}\n" })

    /** [all] without the files kept as they are now; entries no longer matching a file (gone or changed) are dropped. */
    suspend fun filter(all: List<ScrapeEngine.OptimizeCandidate>): List<ScrapeEngine.OptimizeCandidate> = mutex.withLock {
        val set = load()
        if (set.isEmpty()) return@withLock all
        val listed = all.mapTo(HashSet(), ::keyOf)
        if (set.retainAll(listed)) save(set)
        all.filter { keyOf(it) !in set }
    }

    /** A kept image at [from] is kept at [to] too: a copy of it about to land there (same size and time). */
    suspend fun alsoAt(from: String, to: String) = mutex.withLock {
        val set = load()
        val hit = set.filter { it.path == from }
        if (hit.isNotEmpty() && set.addAll(hit.map { it.copy(path = to) })) save(set)
    }

    /** The image at [path] is no longer kept (moved away or deleted). */
    suspend fun forget(path: String) = mutex.withLock {
        val set = load()
        if (set.removeAll { it.path == path }) save(set)
    }

    suspend fun add(items: List<ScrapeEngine.OptimizeCandidate>) = mutex.withLock {
        val set = load()
        if (set.addAll(items.map(::keyOf))) save(set)
    }

    companion object {
        const val FILE = "optimize_kept.txt"
    }
}
