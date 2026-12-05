package com.nxredux.mobile.scraper

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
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
 * [ArtOptionStore.CLEARED] for a slot whose art the user deleted; each protected from fetches. [wide] is only read: an
 * older file's mark that every list was complete, turned into [complete] when loaded (heroes aside: SteamGridDB was not
 * asked for them then).
 */
@Serializable
data class GameOptions(
    val options: List<ArtOption> = emptyList(), val wide: Boolean = false, val picks: Map<ArtSlot, String> = emptyMap(),
    val complete: Map<String, Set<ArtSlot>> = emptyMap(),
)

/**
 * The per-game option links, one JSON file in app-private storage ([ArtworkHost.writePrivate]), loaded once and saved
 * whole on every change, but for a deferred [record]: the file grows with the library, so a bulk job's records are saved
 * at most every [SAVE_EVERY_MS] ([clock]) and at [flush]. An absent file is empty; a failed read
 * ([ArtworkHost.readPrivate] throws) is neither cached nor saved over: the call fails and the next one reads again.
 */
class ArtOptionStore(
    private val host: ArtworkHost, private val name: String = FILE,
    private val clock: () -> Long = TimeSource.Monotonic.markNow().let { start -> { start.elapsedNow().inWholeMilliseconds } },
) {
    companion object {
        /** A deferred [record] saves once this long passed since the last save. */
        const val SAVE_EVERY_MS = 60_000L
        const val FILE = "art_options2.json"
        /** The pick of a slot whose art the user deleted: no option is current there, and no fetch fills it. */
        const val CLEARED = ""
        private val CURRENT_SOURCES = setOf(SourceId.SS, SourceId.LIBRETRO, SourceId.SGDB)
    }

    private val mutex = Mutex()
    private val BAD_NAME = name.removeSuffix(".json") + ".bad.json"
    private var games: MutableMap<String, GameOptions>? = null
    /** Records in memory that the file lacks yet ([record] deferred). */
    private var unsaved = false
    private var savedAt = 0L
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), GameOptions.serializer())

    private suspend fun load(): MutableMap<String, GameOptions> = games ?: run {
        val text = host.readPrivate(name)   // a throw: not cached
        val map = if (text.isNullOrBlank()) emptyMap() else try {
            json.decodeFromString(serializer, text)
        } catch (e: SerializationException) {
            host.writePrivate(BAD_NAME, text)   // keep the unreadable file aside; a throw here: not cached
            emptyMap()
        }
        savedAt = clock()
        map.mapValues { (_, g) -> g.withoutDroppedSources().withoutWide() }.toMutableMap().also { games = it }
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

    private fun GameOptions.withoutDroppedSources(): GameOptions {
        val (kept, dropped) = options.partition { it.source in CURRENT_SOURCES }
        val droppedKeys = dropped.mapTo(HashSet()) { it.key }
        return copy(options = kept, picks = picks.filterValues { it !in droppedKeys })
    }

    private suspend fun save(map: Map<String, GameOptions>) {
        host.writePrivate(name, json.encodeToString(serializer, map))
        unsaved = false
        savedAt = clock()
    }

    /** The game's saved options, or null when it has none; options of a source this build no longer has, and picks of them, are dropped when loaded. */
    suspend fun get(gamePath: String): GameOptions? = mutex.withLock { load()[gamePath] }

    /**
     * Merges [options] into the game's list by key (new ones last, existing order and picks kept), and [complete] (per
     * source, the kinds whose whole list these are) into its complete lists. Nothing new: nothing is written. [defer]:
     * saved with the next save, at most [SAVE_EVERY_MS] from the last one, or at [flush].
     */
    suspend fun record(gamePath: String, options: List<ArtOption>, complete: Map<String, Set<ArtSlot>>, defer: Boolean = false) = mutex.withLock {
        val map = load()
        val old = map[gamePath]
        val known = old?.options.orEmpty().mapTo(HashSet()) { it.key }
        val added = options.filter { known.add(it.key) }
        val lists = old?.complete.orEmpty().toMutableMap()
        var grew = false
        for ((src, slots) in complete) {
            val had = lists[src].orEmpty()
            if (!had.containsAll(slots)) { lists[src] = had + slots; grew = true }
        }
        if (old != null && added.isEmpty() && !grew) return@withLock
        map[gamePath] = (old ?: GameOptions()).copy(options = old?.options.orEmpty() + added, complete = lists)
        unsaved = true
        if (!defer || clock() - savedAt >= SAVE_EVERY_MS) save(map)
    }

    /** Saves the deferred records ([record]) the file lacks; nothing when it has them all. */
    suspend fun flush() = mutex.withLock {
        val map = games ?: return@withLock
        if (unsaved) save(map)
    }

    /** [source]'s lists of the game are no longer complete (its game changed): Change art asks it again. */
    suspend fun forgetComplete(gamePath: String, source: String) = mutex.withLock {
        val map = load()
        val old = map[gamePath]?.takeIf { source in it.complete } ?: return@withLock
        map[gamePath] = old.copy(complete = old.complete - source)
        save(map)
    }

    /** Marks the option with [key] as the game's pick in [slot]'s file slot ([ArtSlot.fileSlot]); null: no pick there. */
    suspend fun setPick(gamePath: String, slot: ArtSlot, key: String?) = mutex.withLock {
        val map = load()
        val old = map[gamePath] ?: GameOptions()
        val file = slot.fileSlot
        map[gamePath] = old.copy(picks = if (key == null) old.picks - file else old.picks + (file to key))
        save(map)
    }

    /** The file slots each game has a pick in (games without one left out). */
    suspend fun picks(): Map<String, Set<ArtSlot>> = mutex.withLock {
        load().mapNotNull { (g, o) -> o.picks.keys.takeIf { it.isNotEmpty() }?.let { g to it.toSet() } }.toMap()
    }

    suspend fun pickedSlots(gamePath: String): Set<ArtSlot> = mutex.withLock { load()[gamePath]?.picks?.keys?.toSet().orEmpty() }

    /** True when the game has a pick in [slot]'s file slot. */
    suspend fun picked(gamePath: String, slot: ArtSlot): Boolean = mutex.withLock { load()[gamePath]?.picks?.containsKey(slot.fileSlot) == true }

    /**
     * Drops [source]'s options of any game but [gameId] (the game the user just picked there); an option still picked
     * stays.
     */
    suspend fun dropOtherGames(gamePath: String, source: String, gameId: String) = mutex.withLock {
        val map = load()
        val old = map[gamePath] ?: return@withLock
        val picked = old.picks.values.toSet()
        val kept = old.options.filter { it.source != source || it.gameId == gameId || it.key in picked }
        if (kept.size == old.options.size) return@withLock
        map[gamePath] = old.copy(options = kept)
        save(map)
    }

    /** Removes the option with [key]; a pick that was that option is cleared. */
    suspend fun dropOption(gamePath: String, key: String) = mutex.withLock {
        val map = load()
        val old = map[gamePath] ?: return@withLock
        map[gamePath] = old.copy(options = old.options.filter { it.key != key }, picks = old.picks.filterValues { it != key })
        save(map)
    }

    /**
     * Drops the given games' picks (null = every game) in [slots]' file slots, [CLEARED] marks too, so a fetch may fill
     * them again; their options stay.
     */
    suspend fun forgetPicks(gamePaths: Set<String>?, slots: Set<ArtSlot>) = mutex.withLock {
        val map = load()
        val files = slots.mapTo(HashSet()) { it.fileSlot }
        var changed = false
        for (e in map.entries) {
            if (gamePaths != null && e.key !in gamePaths || e.value.picks.keys.none { it in files }) continue
            e.setValue(e.value.copy(picks = e.value.picks - files)); changed = true
        }
        if (changed) save(map)
    }

    /** Forgets the given games' options (null = every game); returns the forgotten options' keys by game. */
    suspend fun forget(gamePaths: Set<String>?): Map<String, Set<String>> = mutex.withLock {
        val map = load()
        val gone = map.keys.filter { gamePaths == null || it in gamePaths }
        val keys = gone.associateWith { g -> map.getValue(g).options.mapTo(HashSet()) { it.key } }
        if (gone.isNotEmpty()) { gone.forEach { map.remove(it) }; save(map) }
        keys
    }
}
