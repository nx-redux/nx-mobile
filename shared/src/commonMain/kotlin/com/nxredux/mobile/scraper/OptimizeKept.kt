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

    /** Each kept image at a path in [paths] now at its value, or forgotten when that is null (deleted). */
    suspend fun moved(paths: Map<String, String?>) = mutex.withLock {
        val set = load()
        val hit = set.filter { it.path in paths }
        if (hit.isEmpty()) return@withLock
        for (k in hit) { set.remove(k); paths[k.path]?.let { set += k.copy(path = it) } }
        save(set)
    }

    suspend fun add(items: List<ScrapeEngine.OptimizeCandidate>) = mutex.withLock {
        val set = load()
        if (set.addAll(items.map(::keyOf))) save(set)
    }

    companion object {
        const val FILE = "optimize_kept.txt"
    }
}
