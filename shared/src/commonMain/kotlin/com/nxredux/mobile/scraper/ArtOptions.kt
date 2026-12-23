package com.nxredux.mobile.scraper

import com.nxredux.mobile.storage.GamePath
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import kotlin.time.TimeSource

/** The slots whose candidate images are kept for Change art: every hit kind (the mix too: ScreenScraper's own). */
val OPTION_SLOTS: Set<ArtSlot> = ArtSlot.entries.toSet()

/**
 * One candidate picture a source returned for a game: its [slot] (the hit kind), link, [source] id, the source's ids
 * and [note], and [thumb], a small version's link when the source offers one (ScreenScraper's both without its login).
 */
@Serializable
data class ArtOption(
    val slot: ArtSlot,
    val url: String,
    val source: String,
    val gameId: String? = null,
    val assetId: String? = null,
    val note: String? = null,
    val thumb: String? = null,
) {
    /** Identifies the option within a game: the source, the slot and its asset id (or the link). */
    val key: String get() = "$source/${slot.name}/${assetId ?: url}"
    /** Where the picture came from, as the written-art log records it. */
    val origin: ArtOrigin get() = ArtOrigin(source, gameId, assetId)
}

/**
 * A game's saved options, in the order found; [complete] = per source id, the hit kinds whose whole list it has given
 * (Change art asks it only for the others); [picks] = the picked option's [ArtOption.key] per file slot
 * ([ArtSlot.fileSlot]: SCREENSHOT, BOX_2D, BOX_3D, WHEEL, MIX, SQUARE, LANDSCAPE, PORTRAIT, HERO), or
 * [ArtOptionStore.CLEARED] for a slot whose art the user deleted; each protected from fetches. [wide] is only read: the
 * older single file's mark that every list was complete, turned into [complete] when it is moved (heroes aside:
 * SteamGridDB was not asked for them then).
 */
@Serializable
data class GameOptions(
    val options: List<ArtOption> = emptyList(), val wide: Boolean = false, val picks: Map<ArtSlot, String> = emptyMap(),
    val complete: Map<String, Set<ArtSlot>> = emptyMap(),
)

/**
 * The per-game option links and picks, in app-private storage ([ArtworkHost.writePrivate]). The links grow with the
 * library, so each console folder's games have a file of their own ([fileOf]) and only the [KEPT] last used are in
 * memory, until [flush]. The picks, which the library scan and every fetch read, are few and stay in memory from their
 * one file. A bulk job's records are saved at most every [SAVE_EVERY_MS] per file ([clock]), when their file leaves
 * memory and at [flush]; every other change at once. An absent file is empty; a failed read ([ArtworkHost.readPrivate]
 * throws) is neither kept nor saved over: the call fails and the next one reads again.
 */
class ArtOptionStore(
    private val host: ArtworkHost,
    private val clock: () -> Long = TimeSource.Monotonic.markNow().let { start -> { start.elapsedNow().inWholeMilliseconds } },
) {
    companion object {
        /** A deferred [record] saves once this long passed since the last save. */
        const val SAVE_EVERY_MS = 60_000L
        const val DIR = "art_options"
        const val PICKS_FILE = "art_picks.json"
        /** Every game's options and picks in one file, as versions before the per-console files kept them ([moveOldFile]). */
        const val OLD_FILE = "art_options2.json"
        /** The pick of a slot whose art the user deleted: no option is current there, and no fetch fills it. */
        const val CLEARED = ""
        private val CURRENT_SOURCES = setOf(SourceId.SS, SourceId.LIBRETRO, SourceId.SGDB)
        /**
         * A fixed number of files, so [forget] reaches every one without a list of them; consoles sharing one do no
         * harm. A prime: like folder names' hashes differ by little, and would share files with a power of two.
         */
        private const val FILES = 251
        /** A console's home folder and its extra folders come mixed in one job: with one file kept, each game would rewrite two. */
        private const val KEPT = 4

        private fun file(n: Int) = "$DIR/$n.json"

        /** The file of [gamePath]'s console folder. */
        private fun fileOf(gamePath: String) = file(GamePath.consoleFolder(gamePath).hashCode().mod(FILES))
    }

    /** One console file in memory; [unsaved]: it holds records the file lacks yet ([record] deferred). */
    private class Loaded(val name: String, val games: MutableMap<String, GameOptions>, var savedAt: Long, var unsaved: Boolean = false)

    private val mutex = Mutex()
    /** The files in memory, the last used at the end. */
    private val loaded = ArrayList<Loaded>()
    private var picks: MutableMap<String, Map<ArtSlot, String>>? = null
    private val json = Json { ignoreUnknownKeys = true }
    private val optionsSerializer = serializer<Map<String, GameOptions>>()
    private val picksSerializer = serializer<Map<String, Map<ArtSlot, String>>>()

    /** [text] of the file [name] decoded; one that does not decode is kept aside and reads as empty. */
    private suspend fun <V> decode(name: String, text: String?, serializer: KSerializer<Map<String, V>>): Map<String, V> =
        if (text.isNullOrBlank()) emptyMap() else try {
            json.decodeFromString(serializer, text)
        } catch (e: SerializationException) {
            host.writePrivate(name.removeSuffix(".json") + ".bad.json", text)
            emptyMap()
        }

    private suspend fun loadPicks(): MutableMap<String, Map<ArtSlot, String>> = picks ?: run {
        val text = host.readPrivate(PICKS_FILE)
        val map = if (text == null) moveOldFile() else decode(PICKS_FILE, text, picksSerializer)
        map.mapValues { (_, p) -> p.filterValues(::current) }.filterValues { it.isNotEmpty() }.toMutableMap().also { picks = it }
    }

    /** Whether [pick] is a deleted slot's mark or an option of a source this build has. */
    private fun current(pick: String) = pick == CLEARED || pick.substringBefore('/') in CURRENT_SOURCES

    /**
     * Splits [OLD_FILE] into the consoles' files and returns its picks. The picks file is written last and marks the
     * move done: one cut short starts again from the old file, which is emptied only then.
     */
    private suspend fun moveOldFile(): Map<String, Map<ArtSlot, String>> {
        val text = host.readPrivate(OLD_FILE)
        if (text.isNullOrBlank()) return emptyMap()
        val old = decode(OLD_FILE, text, optionsSerializer)
        for ((name, games) in old.entries.groupBy { fileOf(it.key) }) {
            host.writePrivate(name, json.encodeToString(optionsSerializer, games.associate { (g, o) -> g to o.withoutWide().copy(picks = emptyMap()) }))
        }
        val picks = old.mapValues { it.value.picks }.filterValues { it.isNotEmpty() }
        host.writePrivate(PICKS_FILE, json.encodeToString(picksSerializer, picks))
        host.writePrivate(OLD_FILE, "")
        return picks
    }

    /**
     * ScreenScraper's lists always (its quota is the one that counts); another source's only when the file holds one of
     * its options, as it may have had no key or no game for it then.
     */
    private fun GameOptions.withoutWide(): GameOptions {
        if (!wide) return this
        val had = options.mapTo(HashSet()) { it.source } + SourceId.SS
        return copy(wide = false, complete = CURRENT_SOURCES.filter { it in had }.associateWith { ArtSlot.entries.toSet() - ArtSlot.HERO })
    }

    private suspend fun load(name: String): Loaded {
        loadPicks()   // the old file is moved first
        loaded.indexOfFirst { it.name == name }.takeIf { it >= 0 }?.let { at -> return loaded.removeAt(at).also { loaded += it } }
        if (loaded.size == KEPT) {
            if (loaded[0].unsaved) save(loaded[0])
            loaded.removeAt(0)
        }
        val games = decode(name, host.readPrivate(name), optionsSerializer)
            .mapValues { (_, g) -> g.copy(options = g.options.filter { it.source in CURRENT_SOURCES }) }
        return Loaded(name, games.toMutableMap(), clock()).also { loaded += it }
    }

    private suspend fun save(l: Loaded) {
        host.writePrivate(l.name, json.encodeToString(optionsSerializer, l.games))
        l.unsaved = false
        l.savedAt = clock()
    }

    private suspend fun savePicks(map: Map<String, Map<ArtSlot, String>>) = host.writePrivate(PICKS_FILE, json.encodeToString(picksSerializer, map))

    /** The game's saved options and picks, or null when it has none; those of a source this build no longer has are left out. */
    suspend fun get(gamePath: String): GameOptions? = mutex.withLock {
        val options = load(fileOf(gamePath)).games[gamePath]
        val picked = loadPicks()[gamePath] ?: return@withLock options
        (options ?: GameOptions()).copy(picks = picked)
    }

    /**
     * Merges [options] into the game's list by key (new ones last, existing order kept), and [complete] (per source, the
     * kinds whose whole list these are) into its complete lists. Nothing new: nothing is written. [defer]: saved later
     * (the class's rule).
     */
    suspend fun record(gamePath: String, options: List<ArtOption>, complete: Map<String, Set<ArtSlot>>, defer: Boolean = false) = mutex.withLock {
        val file = load(fileOf(gamePath))
        val old = file.games[gamePath]
        val known = old?.options.orEmpty().mapTo(HashSet()) { it.key }
        val added = options.filter { known.add(it.key) }
        val lists = old?.complete.orEmpty().toMutableMap()
        var grew = false
        for ((src, slots) in complete) {
            val had = lists[src].orEmpty()
            if (!had.containsAll(slots)) { lists[src] = had + slots; grew = true }
        }
        if (old != null && added.isEmpty() && !grew) return@withLock
        file.games[gamePath] = GameOptions(old?.options.orEmpty() + added, complete = lists)
        file.unsaved = true
        if (!defer || clock() - file.savedAt >= SAVE_EVERY_MS) save(file)
    }

    /** Saves the deferred records ([record]) and lets go of the options in memory. */
    suspend fun flush() = mutex.withLock {
        for (f in loaded) if (f.unsaved) save(f)
        loaded.clear()
    }

    /** [source]'s lists of the game are no longer complete (its game changed): Change art asks it again. */
    suspend fun forgetComplete(gamePath: String, source: String) = mutex.withLock {
        val file = load(fileOf(gamePath))
        val old = file.games[gamePath]?.takeIf { source in it.complete } ?: return@withLock
        file.games[gamePath] = old.copy(complete = old.complete - source)
        save(file)
    }

    /** Marks the option with [key] as the game's pick in [slot]'s file slot ([ArtSlot.fileSlot]); null: no pick there. */
    suspend fun setPick(gamePath: String, slot: ArtSlot, key: String?) = mutex.withLock {
        val map = loadPicks()
        val old = map[gamePath].orEmpty()
        map.putPicks(gamePath, if (key == null) old - slot.fileSlot else old + (slot.fileSlot to key))
        savePicks(map)
    }

    private fun MutableMap<String, Map<ArtSlot, String>>.putPicks(gamePath: String, p: Map<ArtSlot, String>) {
        if (p.isEmpty()) remove(gamePath) else put(gamePath, p)
    }

    /** The file slots each game has a pick in (games without one left out). */
    suspend fun picks(): Map<String, Set<ArtSlot>> = mutex.withLock { loadPicks().mapValues { it.value.keys.toSet() } }

    suspend fun pickedSlots(gamePath: String): Set<ArtSlot> = mutex.withLock { loadPicks()[gamePath]?.keys?.toSet().orEmpty() }

    /**
     * Drops [source]'s options of any game but [gameId] (the game the user just picked there); an option still picked
     * stays.
     */
    suspend fun dropOtherGames(gamePath: String, source: String, gameId: String) = mutex.withLock {
        val file = load(fileOf(gamePath))
        val old = file.games[gamePath] ?: return@withLock
        val picked = loadPicks()[gamePath]?.values.orEmpty()
        val kept = old.options.filter { it.source != source || it.gameId == gameId || it.key in picked }
        if (kept.size == old.options.size) return@withLock
        file.games[gamePath] = old.copy(options = kept)
        save(file)
    }

    /** Removes the option with [key]; a pick that was that option is cleared. */
    suspend fun dropOption(gamePath: String, key: String) = mutex.withLock {
        val file = load(fileOf(gamePath))
        file.games[gamePath]?.let { old ->
            file.games[gamePath] = old.copy(options = old.options.filter { it.key != key })
            save(file)
        }
        val map = loadPicks()
        val picked = map[gamePath]?.takeIf { key in it.values } ?: return@withLock
        map.putPicks(gamePath, picked.filterValues { it != key })
        savePicks(map)
    }

    /**
     * Drops the given games' picks (null = every game) in [slots]' file slots, [CLEARED] marks too, so a fetch may fill
     * them again; their options stay.
     */
    suspend fun forgetPicks(gamePaths: Set<String>?, slots: Set<ArtSlot>) = mutex.withLock {
        val map = loadPicks()
        val files = slots.mapTo(HashSet()) { it.fileSlot }
        val hit = map.filter { (g, p) -> (gamePaths == null || g in gamePaths) && p.keys.any { it in files } }
        for ((g, p) in hit) map.putPicks(g, p - files)
        if (hit.isNotEmpty()) savePicks(map)
    }

    /** Forgets the given games' options and picks (null = every game); returns the forgotten options' keys by game. */
    suspend fun forget(gamePaths: Set<String>?): Map<String, Set<String>> = mutex.withLock {
        val keys = HashMap<String, Set<String>>()
        for (name in gamePaths?.mapTo(HashSet(), ::fileOf) ?: (0 until FILES).map(::file)) {
            val file = load(name)
            val gone = file.games.keys.filter { gamePaths == null || it in gamePaths }
            for (g in gone) keys[g] = file.games.remove(g)?.options.orEmpty().mapTo(HashSet()) { it.key }
            if (gone.isNotEmpty()) save(file)
        }
        val map = loadPicks()
        if (map.keys.removeAll { gamePaths == null || it in gamePaths }) savePicks(map)
        keys
    }
}
