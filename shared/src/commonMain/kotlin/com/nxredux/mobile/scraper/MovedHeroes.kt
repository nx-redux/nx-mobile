package com.nxredux.mobile.scraper

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The hand-placed `hero/` files an earlier one-time move put in `screenshot/`, as home-relative paths
 * (`Roms/GB/.media/screenshot/Tetris.jpg`), kept in the app-private [FILE] (one per line): still heroes (drawn as one)
 * though not in the written-art log, so Reset never deletes them. A file written over one (a fetch or a pick: any
 * extension of its base name) leaves the list ([overwritten]).
 */
class MovedHeroes(private val host: ArtworkHost) {
    private val mutex = Mutex()
    private var paths: MutableSet<String>? = null

    private suspend fun load(): MutableSet<String> = paths
        ?: host.readPrivate(FILE).orEmpty().lineSequence().filter { it.isNotEmpty() }.toMutableSet().also { paths = it }

    private suspend fun save(set: Set<String>) = host.writePrivate(FILE, set.joinToString("") { "$it\n" })

    suspend fun all(): Set<String> = mutex.withLock { load().toSet() }

    suspend fun contains(path: String): Boolean = mutex.withLock { path in load() }

    /** When [from] is listed, [to] (home-relative) is listed too: a copy of it about to land there. */
    suspend fun alsoAt(from: String, to: String) = mutex.withLock {
        val set = load()
        if (from in set && set.add(to)) save(set)
    }

    /** [path] leaves the list (its file moved away or deleted). */
    suspend fun forget(path: String) = mutex.withLock {
        val set = load()
        if (set.remove(path)) save(set)
    }

    /** [written] files (home-relative) were written: the listed files of their base names are no longer heroes. */
    suspend fun overwritten(written: List<String>) = mutex.withLock {
        val set = load()
        if (set.isEmpty()) return@withLock
        val bases = written.mapTo(HashSet(), ::withoutExt)
        if (set.removeAll { withoutExt(it) in bases }) save(set)
    }

    companion object {
        const val FILE = "moved_heroes.txt"
        private fun withoutExt(path: String): String {
            val slash = path.lastIndexOf('/')
            val dot = path.lastIndexOf('.')
            return if (dot > slash + 1) path.substring(0, dot) else path
        }
    }
}
