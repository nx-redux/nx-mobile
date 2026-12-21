package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.runner.ContentRef
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the controller needs from the app: the library, index updates (through AppState) and app-private files. */
interface ArtworkHost {
    /** The current index (playable + unassigned), hidden games left out. */
    suspend fun libraryGames(): List<LibraryGameRef>
    /**
     * [gamePath]'s game as [libraryGames] holds it (the first with that path), null when it is not there. A host that
     * can find one game without building the whole list overrides this: a single game's art action asks several times.
     */
    suspend fun libraryGame(gamePath: String): LibraryGameRef? = libraryGames().firstOrNull { it.gamePath == gamePath }
    /** As [libraryGames] with the hidden games too (Reset clears their art as well). */
    suspend fun allLibraryGames(): List<LibraryGameRef>
    /** AppState: indexLock + setArt in memory; the write and the refresh are batched until [flushArt]. */
    suspend fun applyArt(gamePath: String, art: ArtRefs)
    /** Writes and shows the [applyArt] results still waiting: called when a fetch, a single fetch or a Reset ends. */
    suspend fun flushArt() {}
    /** The extra folders' art not moved home yet moves, and the index reads it ([ArtworkController.moveExtraArt]): a bulk fetch waits for it. */
    suspend fun moveExtraArt() {}
    /** An Android game's screenshot was stored: the Android games console is rebuilt so its entries show it. */
    suspend fun refreshAndroidConsole() {}
    /**
     * `.userdata/android/` files: null only when [name] is absent; a file that is there but can't be read throws (the
     * written-art log must never take an unreadable log for an empty one and save over it).
     */
    suspend fun readPrivate(name: String): String?
    suspend fun writePrivate(name: String, text: String)
    /**
     * Appends [text] to the file durably (created when absent); false when this host cannot append, and the caller
     * rewrites the whole file instead. A failure part-way throws and may leave a torn last line.
     */
    suspend fun appendPrivate(name: String, text: String): Boolean = false
}

/**
 * Builds the engine (its sources in order, ScreenScraper with the controller's live auth) and its art/log callbacks
 * ([onAndroidArt]: an Android game's screenshot stored; [logged]: the written-art log's queries; [onOptions] and
 * [picked]: the Change art option list, as [ScrapeEngine] takes them).
 */
typealias ScrapeEngineFactory = (
    auth: () -> ScraperAuth,
    onArt: suspend (gamePath: String, art: ArtRefs) -> Unit,
    onWritten: suspend (List<Pair<String, ArtOrigin?>>) -> Unit,
    onAndroidArt: suspend () -> Unit,
    logged: LoggedArt,
    onOptions: suspend (gamePath: String, options: List<ArtOption>, complete: Map<String, Set<ArtSlot>>) -> Unit,
    picked: suspend (gamePath: String) -> Set<ArtSlot>,
) -> ScrapeEngine

/**
 * A sign-in check: only [BAD_LOGIN] clears the stored login. [BUILD_REFUSED] is an [UNAVAILABLE] whose cause is this
 * build's developer login (ScreenScraper refused the app, not the user).
 */
enum class SignInResult { OK, BAD_LOGIN, OFFLINE, UNAVAILABLE, BUILD_REFUSED }

/** One game's fetch: its status and why (the item's reason, or the pause reason when the fetch was stopped). */
data class FetchResult(val status: ItemStatus, val reason: String? = null)

/**
 * A game's Change art list: its saved [options] in the order found, [currentKeys] per file slot ([ArtSlot.fileSlot]) the
 * option that slot's file came from (no entry for a hand-placed file, an extra folder's own, or none), and [note] why
 * some or every source is missing from it (stopped sources, a pause).
 */
data class ArtOptionsResult(val options: List<ArtOption>, val currentKeys: Map<ArtSlot, String>, val note: String? = null)

/** An option's preview: its [ref], or null when there is none to show; [dropped]: the link is dead and left the list. */
data class OptionImage(val ref: ContentRef?, val dropped: Boolean = false)

/** What [ArtOptionsPort.quietMatch] did. */
enum class QuietMatch {
    /** A SteamGridDB game matched the name and its id is saved (not as picked). */
    MATCHED,
    /** SteamGridDB was asked and no game matched the name: the user picks one. */
    NOT_FOUND,
    /** SteamGridDB could not be asked (no connection, the key refused, busy). */
    OFFLINE,
    /** Nothing to match: SteamGridDB is off, an id is saved already, or the game is an Android app. */
    NOT_NEEDED,
}

/**
 * "Which game is this?" for one source: its [choices], the game's [current] id there (null: none saved), and [offline]
 * when the source could not be asked; [system]: the ScreenScraper system searched (null for SteamGridDB).
 */
data class GameChoicesResult(val choices: List<GameChoice>, val current: String?, val offline: Boolean = false, val system: Int? = null)

/** What the art panel asks of the artwork controller ([ArtworkController] implements it; the defaults are its own). */
interface ArtOptionsPort {
    /**
     * One game's fetch; [wide]: also every source's candidates of every option kind, but the lists the game already has
     * whole. [found]: the options so far,
     * each time a source's answer adds some while this call's own run goes on (shown only, not the saved list).
     */
    suspend fun fetchGame(
        gamePath: String, replaceExisting: Boolean = false, wide: Boolean = false, found: suspend (List<ArtOption>) -> Unit = {},
    ): FetchResult
    /**
     * The game's Change art list; [searchAgain]: the wide search runs again first. [autoSearch] false: the saved list
     * as it is, never searched for (the read right after the panel's own Fetch art). [found]: as [fetchGame]'s, while
     * the search runs (the saved list first, then the search's additions).
     */
    suspend fun artOptions(
        gamePath: String, replaceExisting: Boolean, searchAgain: Boolean = false, autoSearch: Boolean = true,
        found: suspend (List<ArtOption>) -> Unit = {},
    ): ArtOptionsResult
    /** [option]'s preview; [OptionImage.dropped] when its link is dead and the option was dropped from the list. */
    suspend fun optionImage(gamePath: String, option: ArtOption): OptionImage
    /** Writes [option] into its file slot (2D box, 3D box, wheel or screenshot); false when it could not. */
    suspend fun pickOption(gamePath: String, option: ArtOption): Boolean
    /** The user's SteamGridDB key is set (the source is on). */
    val sgdbOn: Boolean
    /** Without a saved SteamGridDB id, matches the game by its name (the strict tier) and saves the id found, not as picked. */
    suspend fun quietMatch(gamePath: String): QuietMatch
    /**
     * The sources "Which game is this?" lists for the game, in tab order: SteamGridDB while it is on, then ScreenScraper
     * while it is on and has the game's system (an Android app's: Android).
     */
    suspend fun gameSources(gamePath: String): List<String>
    /**
     * The games [source] ([SourceId]) finds for [name] (null: the game's own name), ScreenScraper's on [system] (null:
     * the game's own), and the game's saved id there; none for a source not in [gameSources].
     */
    suspend fun gameChoices(gamePath: String, source: String, name: String? = null, system: Int? = null): GameChoicesResult
    /**
     * Saves [choice] as the game's picked match at its source, searches its options again, and puts each art kind on
     * ([kindsOn]) that the user has not picked or deleted to the new game's top choice; false for a source not in
     * [gameSources] or when the match could not be saved.
     */
    suspend fun pickGame(gamePath: String, choice: GameChoice): Boolean
    /**
     * Deletes the game's art in [slot] and keeps it deleted (no fetch fills it until the user picks one); false when
     * the art in use is an extra folder's own file (never touched) or a file could not be deleted.
     */
    suspend fun deleteArt(gamePath: String, slot: ArtSlot): Boolean
    /**
     * The art kinds Change art shows for the game, in tab order: screenshot, 3D box, then the 2D box, wheel and mix as
     * Artwork settings have them on, then square, landscape, portrait and hero while SteamGridDB is on. An Android app: its
     * 2D box always, as an app's box is most often a 2D one.
     */
    suspend fun kindsOn(gamePath: String): List<ArtSlot>
}

/** A Reset artwork: how many files it deleted; [refused]: an art fetch was running, so nothing was deleted. */
data class ResetResult(val deleted: Int, val refused: Boolean = false)

/**
 * What Optimize images would convert: how many images, and the bytes those it converts take now; [trims] of the images
 * are Mixes already in WebP, looked at only to cut their clear sides (not in [bytes]: they save next to nothing).
 */
data class OptimizePlan(val files: Int, val bytes: Long, val trims: Int = 0)

/**
 * An Optimize images run: [converted] images written smaller, [saved] bytes less; [skipped] could not be read or
 * decoded (left as they are); [stopped] the user stopped it (what was done stays); [refused] an art fetch was running.
 */
data class OptimizeResult(
    val converted: Int, val saved: Long, val skipped: Int = 0, val stopped: Boolean = false, val refused: Boolean = false,
)

/**
 * What a Reset artwork would delete, in bytes: [kinds] by file slot ([ArtSlot.fileSlot]), [all] everything a Reset of
 * every kind deletes (the info files too).
 */
data class ResetSizes(val kinds: Map<ArtSlot, Long>, val all: Long) {
    fun of(kind: ArtSlot): Long = kinds[kind.fileSlot] ?: 0L
}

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
