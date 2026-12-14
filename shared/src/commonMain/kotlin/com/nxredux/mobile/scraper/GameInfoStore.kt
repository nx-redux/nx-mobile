package com.nxredux.mobile.scraper

import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.tryOr
import com.nxredux.mobile.tryOrNull
import com.nxredux.mobile.tryQuietly
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlin.concurrent.Volatile
import kotlinx.serialization.json.Json
import kotlin.coroutines.CoroutineContext

/**
 * A game's info file (`.media/info/<name>.json`): ScreenScraper's facts and when they were fetched (epoch millis; 0 =
 * never, a file holding only the game's [match]), and its ScreenScraper and SteamGridDB game ids ([GameMatch]).
 * [sgdbNone]: the SteamGridDB kinds ([ArtSlot.name]) SteamGridDB answered it has none of for this game, so a Fetch
 * missing art stops asking for them; an Android app's also holds the boxes and wheel no source had for it
 * ([ScrapeEngine.ANDROID_SS_KINDS]: ScreenScraper's one answer, and for the wheel SteamGridDB's logos too).
 */
@Serializable
data class StoredGameInfo(
    val synopsis: String? = null, val genre: String? = null, val year: String? = null, val publisher: String? = null,
    val lang: String? = null, val ssId: String? = null, val fetchedAt: Long = 0L,
    val sgdbId: String? = null, val ssPicked: Boolean = false, val sgdbPicked: Boolean = false,
    val sgdbNone: List<String> = emptyList(), val ssSystem: Int? = null,
) {
    companion object {
        fun of(info: SsGameInfo, ssId: String?, fetchedAt: Long) =
            StoredGameInfo(info.synopsis, info.genre, info.year, info.publisher, info.lang, ssId, fetchedAt)
    }

    val match: GameMatch get() = GameMatch(ssId, sgdbId, ssPicked, sgdbPicked, ssSystem)
    val hasFacts: Boolean get() = fetchedAt > 0L

    /** [sgdbNone] as kinds; a name this build does not know is left out. */
    val noneKinds: Set<ArtSlot> get() = sgdbNone.mapNotNullTo(HashSet()) { n -> ArtSlot.entries.firstOrNull { it.name == n } }

    fun withMatch(m: GameMatch) = copy(ssId = m.ssId, sgdbId = m.sgdbId, ssPicked = m.ssPicked, sgdbPicked = m.sgdbPicked, ssSystem = m.ssSystem)
}

/** Where the info files are: [ScrapeEngine]'s art-target resolution, so a game's info sits beside its art. */
interface GameInfoFiles {
    /** The info file's home-relative path for [ref] (the cache key), or null when [ref] has no art target. */
    fun path(ref: LibraryGameRef): String?
    /** The file's text; null when absent. Throws when the file is there but cannot be read. */
    suspend fun read(ref: LibraryGameRef): String?
    /** Writes the file (logged first, as the art is, so Reset deletes it); false when it cannot be written. */
    suspend fun write(ref: LibraryGameRef, text: String): Boolean
    /**
     * Deletes an Android game's file (its art store's, outside the written-art log); true when it is gone. A ROM game's
     * file is never deleted here: Reset deletes those through the written-art log.
     */
    suspend fun deleteAndroid(ref: LibraryGameRef): Boolean = false
}

/**
 * Game info beside the art, read through a per-file cache (the details page reads it on every highlight), and the games
 * ScreenScraper had no info for ([MISS_FILE], app-private so it works where the library folder can't be written; a
 * game path per line). Nothing here throws: an unreadable file is no info, an unwritable one no write.
 */
class GameInfoStore(
    private val files: GameInfoFiles, private val privateFiles: PrivateFiles,
    /** Where the reads and writes run; the main-process caller is on the UI thread. */
    private val work: CoroutineContext,
) {
    companion object {
        const val MISS_FILE = "info-misses.txt"
        /** Games whose answer could not be read, with how many times in a row: a tab, then the game path, per line. */
        const val UNREAD_FILE = "info-unread.txt"
        /** Unreadable answers in a row that make a game a miss: a fetch stops asking for it until Fetch all. */
        const val UNREAD_TRIES = 3
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }

    private val cacheLock = Mutex()
    /** Held across a read-modify-write, so a match saved and facts fetched at once both stay. */
    private val updateLock = Mutex()
    // Absent files are cached too: a highlight of a game without info must not query the provider each time.
    private val cache = HashMap<String, StoredGameInfo?>()
    /**
     * Each cached file's [StoredGameInfo.noneKinds] by key (empty for a file without any, or no file), for a caller that
     * cannot wait for a read ([knownSgdbNone]); changed under [cacheLock], read from any thread.
     */
    private val noneSeen = concurrentMap<String, Set<ArtSlot>>()
    /** Each cached file's [StoredGameInfo.hasFacts] by key, as [noneSeen] ([knownFacts]). */
    private val factsSeen = concurrentMap<String, Boolean>()

    /**
     * Bumped by each change of what [knownFacts], [knownMiss] or [knownSgdbNone] answer: a missing count made from them
     * is counted again only when it moved.
     */
    @Volatile var changes: Int = 0
        private set

    /** Puts [info] in the cache under [key] (the caller holds [cacheLock]). */
    private fun cachePut(key: String, info: StoredGameInfo?) {
        cache[key] = info
        noneSeen[key] = info?.noneKinds.orEmpty()
        factsSeen[key] = info?.hasFacts == true
        changes++
    }

    /** Drops [key] from the cache (the caller holds [cacheLock]). */
    private fun cacheDrop(key: String) {
        cache.remove(key)
        noneSeen.remove(key)
        factsSeen.remove(key)
        changes++
    }

    private val missLock = Mutex()
    private var misses: LinkedHashSet<String>? = null
    /** [misses] as a copy for a caller that cannot wait for a read ([knownMiss]); null until it is read. */
    @Volatile private var missSeen: Set<String>? = null
    /** The miss list could not be read: never saved over, as it may still hold more than this run knows. */
    private var missesUnread = false

    suspend fun read(ref: LibraryGameRef): StoredGameInfo? = withContext(work) { tryOrNull { load(ref) } }

    /**
     * The file through the cache; an undecodable one is no info. Throws when it is there but cannot be read (not
     * cached: read again next time), so a read-modify-write never saves over it.
     */
    private suspend fun load(ref: LibraryGameRef): StoredGameInfo? {
        val key = files.path(ref) ?: return null
        cacheLock.withLock { if (cache.containsKey(key)) return cache[key] }
        val info = files.read(ref)?.let { text -> tryOrNull { json.decodeFromString(StoredGameInfo.serializer(), text) } }
        return cacheLock.withLock { if (cache.containsKey(key)) cache[key] else info.also { cachePut(key, it) } }
    }

    private suspend fun write(ref: LibraryGameRef, info: StoredGameInfo): Boolean = withContext(work) {
        val key = files.path(ref) ?: return@withContext false
        val ok = tryOrNull { files.write(ref, json.encodeToString(StoredGameInfo.serializer(), info)) } == true
        // A failed write may have left the old file, or none: read it again next time.
        cacheLock.withLock { if (ok) cachePut(key, info) else cacheDrop(key) }
        ok
    }

    /** [ref]'s saved match; none without an info file. */
    suspend fun match(ref: LibraryGameRef): GameMatch = read(ref)?.match ?: GameMatch()

    /**
     * Saves [change] of [ref]'s match, keeping the file's facts (an ids-only file when there is none); nothing is
     * written when the match stays the same. False when it could not be written, or the file could not be read (it is
     * left as it is).
     */
    suspend fun updateMatch(ref: LibraryGameRef, change: (GameMatch) -> GameMatch): Boolean = withContext(work) {
        updateLock.withLock {
            val old = tryOr({ return@withContext false }) { load(ref) }
            val m = old?.match ?: GameMatch()
            val next = change(m)
            next == m || write(ref, (old ?: StoredGameInfo()).withMatch(next))
        }
    }

    /**
     * Saves fetched facts for [ref], keeping its saved match; [ssId] is the match ScreenScraper found ([GameMatch.found]).
     * False, the file left as it is, when it could not be read or written.
     */
    suspend fun writeFacts(ref: LibraryGameRef, info: SsGameInfo, ssId: String?, fetchedAt: Long): Boolean = withContext(work) {
        updateLock.withLock {
            val old = tryOr({ return@withContext false }) { load(ref) }
            val m = old?.match ?: GameMatch()
            val next = StoredGameInfo.of(info, null, fetchedAt).withMatch(ssId?.let { m.found(SourceId.SS, it) } ?: m)
            write(ref, next.copy(sgdbNone = old?.sgdbNone.orEmpty()))
        }
    }

    /**
     * Reset keeps [ref]'s info file: it holds a picked id ([GameMatch.pickedOnly]), or it is there but cannot be read, so
     * it may hold one.
     */
    suspend fun keptOnReset(ref: LibraryGameRef): Boolean =
        withContext(work) { tryOr({ true }) { load(ref)?.match?.pickedOnly() != null } }

    /**
     * Reset's rewrite of an info file holding a picked id: only the picked ids stay (facts and automatic ids go), so the
     * user's fix survives a Reset. Nothing is written for a file without one, or one that cannot be read.
     */
    suspend fun keepPickedOnly(ref: LibraryGameRef): Unit = withContext(work) {
        updateLock.withLock {
            val old = tryOr({ return@withContext }) { load(ref) } ?: return@withContext
            rewritePicked(ref, old)
        }
    }

    /** Writes [old] as only its picked ids (unless it is that already); false when it holds none. */
    private suspend fun rewritePicked(ref: LibraryGameRef, old: StoredGameInfo): Boolean {
        val kept = StoredGameInfo().withMatch(old.match.pickedOnly() ?: return false)
        if (kept != old) write(ref, kept)
        return true
    }

    /**
     * Reset of an Android game's file: kept with only its picked ids ([keepPickedOnly]), else deleted; true
     * when it was deleted.
     */
    suspend fun resetAndroid(ref: LibraryGameRef): Boolean = withContext(work) {
        updateLock.withLock {
            val old = tryOr({ return@withContext false }) { load(ref) } ?: return@withContext false
            if (rewritePicked(ref, old)) return@withContext false
            val gone = tryOrNull { files.deleteAndroid(ref) } == true
            files.path(ref)?.let { key -> cacheLock.withLock { cacheDrop(key) } }
            gone
        }
    }

    /** Drops every cached read (after a Reset deleted info files, or a Device Sync may have brought some). */
    suspend fun forgetCached() = cacheLock.withLock { cache.clear(); noneSeen.clear(); factsSeen.clear(); changes++ }

    /** The SteamGridDB kinds [ref]'s file remembers none of; none when it has no file or cannot be read. */
    suspend fun sgdbNone(ref: LibraryGameRef): Set<ArtSlot> = read(ref)?.noneKinds.orEmpty()

    /** [sgdbNone] as last read or written in this process, without a read; null when the file was not read yet. */
    fun knownSgdbNone(ref: LibraryGameRef): Set<ArtSlot>? = files.path(ref)?.let { noneSeen[it] }

    /** [ref]'s file holds fetched facts ([StoredGameInfo.hasFacts]), as last read or written; null when not read yet. */
    fun knownFacts(ref: LibraryGameRef): Boolean? = files.path(ref)?.let { factsSeen[it] }

    /** [path] is a remembered miss, as the miss list was last read or changed; null when it was not read yet. */
    fun knownMiss(path: String): Boolean? = missSeen?.contains(path)

    /**
     * Remembers [add] and forgets [remove] among [ref]'s [sgdbNone], keeping the rest of the file; nothing is written
     * when that changes nothing (no file is made to remember nothing). False when it could not be written, or the file
     * could not be read (it is left as it is).
     */
    suspend fun updateSgdbNone(ref: LibraryGameRef, add: Set<ArtSlot> = emptySet(), remove: Set<ArtSlot> = emptySet()): Boolean = withContext(work) {
        updateLock.withLock {
            val old = tryOr({ return@withContext false }) { load(ref) }
            val was = old?.noneKinds.orEmpty()
            val now = was - remove + add
            now == was || write(ref, (old ?: StoredGameInfo()).copy(sgdbNone = ArtSlot.entries.filter { it in now }.map { it.name }))
        }
    }

    /** Reads the miss list when it was not read yet ([knownMiss] answers after it). */
    suspend fun readMisses() { withContext(work) { missLock.withLock { loadMisses() } } }

    suspend fun isMiss(path: String): Boolean = withContext(work) { missLock.withLock { loadMisses().contains(path) } }

    suspend fun markMiss(path: String) = withContext(work) {
        missLock.withLock { forgetUnread(path); val m = loadMisses(); if (m.add(path)) { saveMisses(m); seeMisses(m) } }
    }

    suspend fun clearMiss(path: String) = withContext(work) {
        missLock.withLock { forgetUnread(path); val m = loadMisses(); if (m.remove(path)) { saveMisses(m); seeMisses(m) } }
    }

    /**
     * ScreenScraper's answer for [path] could not be read: the [UNREAD_TRIES]th time in a row it is remembered as a miss,
     * so Fetch missing details stops spending a request on it every run (Fetch all asks again).
     */
    suspend fun noteUnread(path: String) = withContext(work) {
        val reached = missLock.withLock {
            val u = loadUnread()
            val n = (u[path] ?: 0) + 1
            if (n < UNREAD_TRIES) { u[path] = n; saveUnread(u) }
            n >= UNREAD_TRIES
        }
        if (reached) markMiss(path)
    }

    private var unread: LinkedHashMap<String, Int>? = null
    private var unreadFileLost = false

    /** The caller holds [missLock]. */
    private suspend fun loadUnread(): LinkedHashMap<String, Int> = unread ?: run {
        val text = tryOr({ unreadFileLost = true; null }) { privateFiles.read(UNREAD_FILE) }
        val m = LinkedHashMap<String, Int>()
        for (line in text.orEmpty().lineSequence()) {
            val n = line.substringBefore('\t').toIntOrNull() ?: continue
            m[line.substringAfter('\t')] = n
        }
        m.also { unread = it }
    }

    /** The caller holds [missLock]. */
    private suspend fun forgetUnread(path: String) {
        val u = loadUnread()
        if (u.remove(path) != null) saveUnread(u)
    }

    private suspend fun saveUnread(u: Map<String, Int>) {
        if (!unreadFileLost) tryQuietly { privateFiles.write(UNREAD_FILE, u.entries.joinToString("") { "${it.value}\t${it.key}\n" }) }
    }

    private suspend fun loadMisses(): LinkedHashSet<String> = misses ?: run {
        val text = tryOr({ missesUnread = true; null }) { privateFiles.read(MISS_FILE) }
        text.orEmpty().lineSequence().map { it.trim() }.filterTo(LinkedHashSet()) { it.isNotEmpty() }.also { misses = it; seeMisses(it) }
    }

    private fun seeMisses(m: Set<String>) { missSeen = m.toHashSet(); changes++ }

    // A failed save keeps the list in memory: this run still skips the miss, a restart may try the game again.
    private suspend fun saveMisses(m: Set<String>) {
        if (!missesUnread) tryQuietly { privateFiles.write(MISS_FILE, m.joinToString("") { "$it\n" }) }
    }
}
