package com.nxredux.mobile.scraper

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The [WrittenArtLog] kept in the app-private file [name], loaded once. New entries and removals are appended
 * ([ArtworkHost.appendPrivate]; a removal as [WrittenArtLog.removedLine]): under Replace a removal comes per game, and
 * rewriting a large log each time would wear the flash. The file is rewritten whole on a [move], an [edit], a host that
 * cannot append, or once the appended lines outnumber the log ([COMPACT_MIN] at least), which folds a path's repeated
 * lines and removals away. A torn last line (a crash or failure mid-append) is dropped on load: an entry whose file
 * was never written, or a removal not recorded (its path stays logged, as when the crash came between the delete and
 * the log's write), and the next change rewrites the file. An absent file is an empty log; a failed read ([ArtworkHost.readPrivate] throws) is
 * neither cached nor saved over: the call fails and the next one reads again.
 */
class ArtLogStore(private val host: ArtworkHost, private val name: String) : LoggedArt {
    private val mutex = Mutex()
    private var log: WrittenArtLog? = null
    /** Lines appended since the file was last written whole. */
    private var appended = 0
    /** The file on disk may not match [log] line for line (a torn tail, a failed write): the next change rewrites it. */
    private var rewrite = false

    private suspend fun load(): WrittenArtLog = log ?: run {
        val text = host.readPrivate(name)   // a throw: not cached
        val torn = text != null && text.isNotEmpty() && !text.endsWith("\n")
        val kept = if (torn) text.substringBeforeLast('\n', "") else text
        rewrite = torn
        WrittenArtLog.decode(kept).also { l ->
            // Earlier sessions' appends are still in the file: they count toward the next compaction.
            appended = maxOf(0, kept.orEmpty().lineSequence().count { it.isNotBlank() } - l.size)
            log = l
        }
    }

    /** Adds (path, origin) entries; appended (or saved) when anything changed. */
    suspend fun add(entries: List<Pair<String, ArtOrigin?>>) = mutex.withLock {
        val l = load()
        val lines = StringBuilder()
        var changed = 0
        for ((path, origin) in entries) if (l.add(path, origin)) { lines.append(WrittenArtLog.line(path, l.origin(path))); changed++ }
        if (changed > 0) append(l, lines.toString(), changed)
    }

    /** [lines] ([count] of them, already applied to [l]) appended, or the file rewritten when it is due or the host cannot append. */
    private suspend fun append(l: WrittenArtLog, lines: String, count: Int) {
        if (rewrite || appended + count > maxOf(COMPACT_MIN, l.size)) { save(l); return }
        val ok = try {
            host.appendPrivate(name, lines)
        } catch (e: Throwable) {
            rewrite = true   // a part may have landed
            throw e
        }
        if (ok) appended += count else save(l)
    }

    override suspend fun contains(path: String): Boolean = mutex.withLock { path in load() }

    /** Where the logged file at [path] came from; null when unknown or not logged. */
    override suspend fun origin(path: String): ArtOrigin? = mutex.withLock { load().origin(path) }

    override suspend fun remove(path: String) = remove(listOf(path))

    override suspend fun remove(paths: Collection<String>) = mutex.withLock {
        val l = load()
        val gone = paths.filter { it in l }.distinct()
        if (gone.isEmpty()) return@withLock
        l.remove(gone)
        append(l, gone.joinToString("") { WrittenArtLog.removedLine(it) }, gone.size)
    }

    /** The entry at [from] now at [to], its origin kept, in one save; nothing when [from] is not logged. */
    suspend fun move(from: String, to: String) = mutex.withLock {
        val l = load()
        if (from !in l) return@withLock
        val origin = l.origin(from)
        l.remove(listOf(from))
        l.remove(listOf(to))   // [to]'s origin is [from]'s, even an unknown one
        l.add(to, origin)
        save(l)
    }

    /** [block]'s answer from the log under its lock, nothing saved. */
    suspend fun <T> read(block: (WrittenArtLog) -> T): T = mutex.withLock { block(load()) }

    /** Runs [block] on the log under its lock, then saves it. */
    suspend fun <T> edit(block: suspend (WrittenArtLog) -> T): T = mutex.withLock {
        val l = load()
        block(l).also { save(l) }
    }

    /** Writes the log whole (atomically); a failure leaves [rewrite] set so the next change tries again. */
    private suspend fun save(l: WrittenArtLog) {
        rewrite = true
        host.writePrivate(name, l.encode())
        rewrite = false; appended = 0
    }

    companion object {
        /** Appended lines allowed before a rewrite, however small the log. */
        const val COMPACT_MIN = 256
    }
}
