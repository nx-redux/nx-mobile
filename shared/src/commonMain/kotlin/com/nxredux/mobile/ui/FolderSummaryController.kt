package com.nxredux.mobile.ui

import com.nxredux.mobile.library.Collections
import com.nxredux.mobile.library.FolderMerge
import com.nxredux.mobile.library.FolderSummary
import com.nxredux.mobile.library.LibraryIndex
import com.nxredux.mobile.library.LibraryScanner
import com.nxredux.mobile.library.LooseFile
import com.nxredux.mobile.library.MoveItem
import com.nxredux.mobile.library.MoveResult
import com.nxredux.mobile.library.RomMover
import com.nxredux.mobile.library.SidecarTxt
import com.nxredux.mobile.library.Sidecars
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.carryBelongings
import com.nxredux.mobile.library.folderSummary
import com.nxredux.mobile.library.homeSummary
import com.nxredux.mobile.library.splitFolders
import com.nxredux.mobile.library.unassignedHint
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.Sources
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import com.nxredux.mobile.storage.Recents
import com.nxredux.mobile.tryOr
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/** What first setup's folder summaries need from [AppState]: the home, a scan, the ROMs folder offer and the steps' end. */
internal interface FolderSummaryHost {
    fun home(): ContentRef?
    /** Scans [root] and shows the library, then runs [then] after a good scan ([AppState]'s scanNow). */
    suspend fun scanNow(root: ContentRef, then: ((List<SystemFolder>) -> Unit)?)
    /** First setup's ROMs folder offer: Add folder, Skip. */
    fun showAddFirstExtra()
    /** The folder steps are over: on to the rest of onboarding, then the library loads. */
    fun finishFolderSteps()
    /** The library changed (a folder emptied by a move is no longer a source): leaving Library reloads. */
    fun markLibraryDirty()
    /** recent.txt's read-modify-write lock, shared with every other writer. */
    val recentsLock: Mutex
}

/**
 * First setup's folder summaries: the home page after the home pick (what the home holds in its console folders and
 * outside them, and the move that tidies it), and an added ROMs folder's summary (only read: no move). A move's progress
 * shows on the page; B stops it after the current game ([moveCancelled]). A Rescan's own tidying of `Roms/` too
 * ([tidyRoms]).
 */
internal class FolderSummaryController(
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val deps: AppDeps,
    private val scanner: LibraryScanner,
    private val library: LibraryIndexHolder,
    private val collections: Collections,
    private val host: FolderSummaryHost,
) {
    var homePage: Screen.FolderSummary? = null   // first setup's home page, when the home held games: B on the next step returns to it
    var homeOutside: List<LooseFile> = emptyList()   // that home's games outside its console folders
    @Volatile var moveCancelled = false   // B while a summary's move runs: it stops after the current game
        private set

    /** First setup starts over: no home page to return to and no outside games planned. */
    fun reset() {
        homePage = null
        homeOutside = emptyList()
    }

    fun cancelMove() {
        moveCancelled = true
    }
    /**
     * First setup's home page after the pick's scan: what [home] holds, in its console folders and outside them
     * (its outside games found as an extra folder's are). A home with no game skips it, to the ROMs folder offer.
     */
    fun showHomePage(home: ContentRef) {
        screen.value = Screen.Loading
        scope.launch {
            val outside = tryOr({ emptyList() }) { scanner.scanOutsideConsoles(home, deps.settings.defaultTags) }
            val index = library.snapshot ?: return@launch host.showAddFirstExtra()
            homeOutside = outside
            val summary = homeSummary(index, outside).copy(split = splitFolders(index).size)
            if (summary.games == 0) { homePage = null; return@launch host.showAddFirstExtra() }
            showHomeSummary(summary)
        }
    }

    /** The home page with [summary] (after a move: what the home held before it, and the move's [result]). */
    private fun showHomeSummary(summary: FolderSummary, result: MoveResult? = null) {
        val name = host.home()?.let { deps.source.displayName(it) } ?: ""
        val s = Screen.FolderSummary(Recents.HOME, name, name, summary, move = result == null && homeTidy(summary), result = result)
        homePage = s
        screen.value = s
        selection.value = ListSelection(0, folderSummaryRows(s).size)
    }

    /** Whether the home page has anything to move: games outside the console folders, or a console split over several folders. */
    private fun homeTidy(summary: FolderSummary) = summary.outside > 0 || summary.split > 0

    /**
     * The home page's move: its outside games into `Roms/` (the folders they empty removed), then each split console's
     * other folders merged into its main one, every line naming a merged game rewritten (Recents, pins, hidden games,
     * collections), then a rescan and the result.
     */
    private fun moveHomeOutside(s: Screen.FolderSummary) {
        val home = host.home() ?: return
        val index = library.snapshot ?: return
        moveCancelled = false
        screen.value = s.copy(progress = 0 to 0)
        selection.value = ListSelection(0, 0)
        scope.launch {
            val mover = RomMover(deps.source, home)
            // Each merged game's old line → new, filled as it moves: whatever ends the move (a stop, an error, the app
            // closing), every line naming a game that did move is rewritten to it.
            val moved = LinkedHashMap<String, String>()
            // The lines of the games moved so far, rewritten every few seconds too: a process killed mid-merge leaves
            // only the last few seconds' games at their old paths, not all of them.
            val rewritten = HashSet<String>()
            suspend fun flushLines() {
                val fresh = moved.filterKeys { it !in rewritten }
                if (fresh.isEmpty()) return
                runCatching { rewriteHomeLines(fresh) }.onSuccess { rewritten += fresh.keys }
            }
            val flusher = launch { while (true) { delay(LINES_FLUSH_MS); withContext(NonCancellable) { flushLines() } } }
            var outside = MoveResult()
            val outsideMoved = LinkedHashSet<MoveItem>()
            val result = try {
                outside = moveLoose(mover, home, homeOutside, index, outsideMoved, ::moveProgress) { moveCancelled }
                val merged = if (outside.cancelled) MoveResult() else FolderMerge(deps.source, home).merge(index, splitFolders(index), moved, ::moveProgress) { moveCancelled }.first
                MoveResult(outside.moved + merged.moved, outside.clashed + merged.clashed, outside.failed + merged.failed, outside.cancelled || merged.cancelled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // What moved is counted; the rest (outside and merge) stays where it was.
                outside.copy(moved = outsideMoved.size + moved.size, failed = outside.failed + 1)
            } finally {
                flusher.cancel()
                withContext(NonCancellable) { flushLines() }
            }
            homeOutside = emptyList()
            host.scanNow(home, then = { showHomeSummary(s.summary, result) })
        }
    }

    /**
     * Moves [loose]'s placed games into their console folders with what belongs to them (art, names, every saved line),
     * and removes the folders that empties. A game that moved is in [moved] whatever ends the move.
     */
    private suspend fun moveLoose(
        mover: RomMover, home: ContentRef, loose: List<LooseFile>, index: LibraryIndex, moved: MutableSet<MoveItem>,
        onProgress: (Int, Int) -> Unit, cancelled: () -> Boolean,
    ): MoveResult {
        // A folder where a game or any other file stays is never tried for removal: a wrong empty listing must not delete it.
        val held = HashMap<String, List<String>>()
        for (f in loose) if (f.relativeDir !in held) {
            held[f.relativeDir] = deps.source.listChildren(f.folder).filter { !it.isDirectory && it.name !in CARRIED_FILES }.map { it.name }
        }
        val result = try {
            mover.run(mover.planLoose(loose, index), onProgress, onMoved = { moved += it }, cancelled = cancelled)
        } finally {
            withContext(NonCancellable) { tryOr({ }) { followMoved(home, loose, moved) } }
        }
        val gone = moved.groupBy { it.relativeDir }.mapValues { (_, items) -> items.flatMap { it.files }.toSet() }
        mover.pruneEmpty(home, loose.map { it.relativeDir }, keep = held.filter { (dir, files) -> gone[dir].orEmpty().let { g -> files.any { it !in g } } }.keys)
        return result
    }

    /** The art, names and saved lines of the [moved] games of [loose] follow them ([carryBelongings], [rewriteGameLines]). */
    private suspend fun followMoved(home: ContentRef, loose: List<LooseFile>, moved: Set<MoveItem>) {
        if (moved.isEmpty()) return
        val lines = LinkedHashMap<String, String>()
        for (f in loose) {
            val item = moved.firstOrNull { it.relativeDir == f.relativeDir && (it.subdir != null || f.entry.name in it.files) } ?: continue
            val to = "${LibraryScanner.ROMS}/${item.targetFolder}" + (item.subdir?.let { "/$it" } ?: "")
            lines[GamePath.of(GameRef(Recents.HOME, f.relativeDir, f.entry.name))] = GamePath.of(GameRef(Recents.HOME, to, f.entry.name))
        }
        rewriteHomeLines(lines)
        val roms = deps.source.child(home, LibraryScanner.ROMS)?.ref ?: return
        for ((folders, items) in moved.groupBy { (it.fromParent ?: it.fromDir) to it.targetFolder }) {
            val (from, target) = folders
            if (from == roms || from == home) continue   // their own .media is the consoles' art
            val into = deps.source.child(roms, target)?.ref ?: continue
            deps.source.carryBelongings(from, into, items.flatMap { i -> i.subdir?.let { listOf(it) } ?: i.files }.map { it.lowercase() }.toSet())
        }
    }

    /**
     * Before a scan: the games in [home]'s `Roms/` outside a console folder ("Roms/GBA"), which no scan lists there. On a
     * [byUser] one they move into their console's folder, so this scan finds them; any other scan moves nothing and only
     * says they are there. The notice to show, or null.
     */
    suspend fun tidyRoms(home: ContentRef, byUser: Boolean): String? {
        // An extra folder is only read: none can be added over the home, and one that is all the same keeps its games.
        if (deps.settings.extraFolders.any { Sources.overlaps(it.ref, home) || Sources.overlaps(home, it.ref) }) return null
        val loose = tryOr({ emptyList() }) { scanner.scanOutsideConsoles(home, deps.settings.defaultTags, romsOnly = true) }
        val placed = loose.count { it.tag != null }
        if (placed == 0) return null
        val mover = RomMover(deps.source, home)
        val index = library.snapshot ?: LibraryIndex(LibraryIndex.VERSION, home.value, emptyList(), emptyMap(), emptyList())
        val movable = tryOr({ 0 }) { mover.planLoose(loose, index).size }
        // Without a library no folder names are known, so a move could make a console's second folder.
        if (!byUser || library.snapshot == null) return if (movable == 0) null else
            "${gamesLabel(movable)} in Roms ${if (movable == 1) "is" else "are"} not in a console folder. Rescan in Settings → Library moves ${if (movable == 1) "it" else "them"}."
        val moved = LinkedHashSet<MoveItem>()
        val result = tryOr({ MoveResult(moved.size, failed = 1) }) { moveLoose(mover, home, loose, index, moved, { _, _ -> }) { false } }
        return tidiedText(result.copy(failed = result.failed + placed - movable), moved)
    }

    /** A move's progress, on the summary page while it shows. */
    private fun moveProgress(done: Int, total: Int) {
        (screen.value as? Screen.FolderSummary)?.let { screen.value = it.copy(progress = done to total) }
    }

    /** Every saved line naming a game the merge [moved] (old path → new) follows it ([rewriteGameLines]). */
    private suspend fun rewriteHomeLines(moved: Map<String, String>) = rewriteGameLines(deps, host.recentsLock, collections, moved)

    /**
     * First setup's summary of the folder [extraId] just added, from the library its scan stored: what was found, then
     * Continue. An extra folder is only read: nothing in it is moved, renamed or written.
     */
    fun showFolderSummary(extraId: String) {
        val index = library.snapshot ?: return host.finishFolderSteps()
        val extra = deps.settings.extraFolders.firstOrNull { it.id == extraId }
        val name = extra?.let { deps.source.displayName(it.ref) } ?: ""
        val home = host.home()?.let { deps.source.displayName(it) } ?: ""
        val s = Screen.FolderSummary(extraId, name, home, folderSummary(index, extraId))
        screen.value = s
        selection.value = ListSelection(0, folderSummaryRows(s).size)   // Continue
    }

    /**
     * A or a tap on the summary's row [index]: the home's Move toggles; Continue with Move on asks first
     * ([Screen.FolderSummary.confirmMove]), else goes on.
     */
    fun folderSummaryRow(s: Screen.FolderSummary, index: Int) {
        if (s.progress != null) return
        when (folderSummaryRows(s).getOrNull(index)?.kind) {
            SummaryRowKind.MOVE -> { screen.value = s.copy(move = !s.move); return }
            SummaryRowKind.CONTINUE, null -> Unit
        }
        if (folderMoveAsk(s) != null) { screen.value = s.copy(confirmMove = true); return }
        folderSummaryContinue(s)
    }

    /** The summary's Continue: the move when it is on (and confirmed), else on to the next step. */
    private fun folderSummaryContinue(s: Screen.FolderSummary) {
        if (s.extraId == Recents.HOME) {
            if (s.move && s.result == null && homeTidy(s.summary)) moveHomeOutside(s) else host.showAddFirstExtra()
            return
        }
        host.finishFolderSteps()
    }

    /** The move's confirmation over the summary: A moves, B goes back to the page (Move stays on). */
    fun onFolderMoveConfirm(s: Screen.FolderSummary, button: NxButton) {
        when (button) {
            NxButton.A -> folderSummaryContinue(s.copy(confirmMove = false))
            NxButton.B -> screen.value = s.copy(confirmMove = false)
            else -> Unit
        }
    }
}

/** The notice for games moved out of `Roms/`'s plain folders: from and to while one folder each, and what had to stay. */
internal fun tidiedText(result: MoveResult, moved: Set<MoveItem>): String {
    val from = moved.mapNotNullTo(HashSet()) { it.relativeDir }.singleOrNull()
    val to = moved.mapTo(HashSet()) { it.targetFolder }.singleOrNull()
    val stayed = result.clashed + result.failed
    return listOfNotNull(
        when {
            moved.isEmpty() -> null
            from != null && to != null -> "Moved ${gamesLabel(result.moved)} from $from to Roms/$to."
            else -> "Moved ${gamesLabel(result.moved)} in Roms into their console folders."
        },
        when {
            stayed == 0 -> null
            result.failed == 0 -> "${gamesLabel(stayed)} in Roms could not be moved: the console folder has a file of the same name."
            else -> "${gamesLabel(stayed)} in Roms could not be moved into a console folder."
        },
    ).joinToString(" ")
}

/** A folder's files that go with its games ([carryBelongings]). */
private val CARRIED_FILES = setOf(Sidecars.MAP_TXT, SidecarTxt.FILE)

/** How often a home move rewrites the lines of the games it moved so far. */
private const val LINES_FLUSH_MS = 3_000L

/** A summary page row: the Move choice or Continue. */
internal enum class SummaryRowKind { MOVE, CONTINUE }

internal data class SummaryRow(val kind: SummaryRowKind, val row: NxRow)

/**
 * The summary page's rows: the home's Move choice (only when it has games to tidy and nothing ran yet) and Continue. None
 * while a move runs. An extra folder has Continue alone: it is only read, never changed.
 */
internal fun folderSummaryRows(s: Screen.FolderSummary): List<SummaryRow> = buildList {
    if (s.progress != null) return@buildList
    val movable = s.extraId == Recents.HOME && (s.summary.outside > 0 || s.summary.split > 0)
    if (s.result == null && movable) {
        add(SummaryRow(SummaryRowKind.MOVE, NxRow("Move them into ${s.home}/Roms", secondary = onOff(s.move), cycleable = true)))
    }
    add(SummaryRow(SummaryRowKind.CONTINUE, NxRow("Continue")))
}

/**
 * The move's confirmation for [s] (title, text), or null when Continue moves nothing: Move off, already run, nothing to
 * move, or an extra folder (only read, never moved from). The home's games outside its console folders move in and a
 * console's extra folders merge into one.
 */
internal fun folderMoveAsk(s: Screen.FolderSummary): Pair<String, String>? {
    if (!s.move || s.result != null || s.progress != null || s.extraId != Recents.HOME) return null
    val sum = s.summary
    if (sum.outside == 0 && sum.split == 0) return null
    val parts = listOfNotNull(
        if (sum.outside > 0) "${gamesLabel(sum.outside)} will be moved into the console folders in ${s.home}/Roms" else null,
        if (sum.split > 0) (if (sum.split == 1) "1 console's folders will be merged into one" else "${sum.split} consoles' folders will be merged into one") else null,
    )
    return "Move games?" to (parts.joinToString(", and ") + ". Folders left empty are removed.")
}

/** The summary page's headline and lines: what was found, per console, where the unassigned are; the move's progress or result. */
internal fun folderSummaryDetails(s: Screen.FolderSummary): List<String> = buildList {
    val sum = s.summary
    add(if (sum.games == 0) "No games found in ${s.name}" else "Found ${gamesLabel(sum.games)} in ${s.name}")
    sum.byConsole.forEach { (name, n) -> add("$name ($n)") }   // a line each, largest first
    val after = ArrayList<String>()
    val progress = s.progress
    if (progress != null) after += if (progress.second == 0) "Moving…" else "Moving ${progress.first} of ${progress.second}…"
    else s.result?.let { r ->
        after += (listOfNotNull(
            "Moved ${r.moved} into ${s.home}/Roms",
            if (r.clashed > 0) "${r.clashed} left in place (same name already in Roms)" else null,
            if (r.failed > 0) "${r.failed} could not be moved" else null,
            if (r.cancelled) "Stopped" else null,
        ).joinToString(" · "))
    }
    if (progress == null) unassignedHint(sum.unassigned)?.let { after += it }
    // The home: how many lie outside its console folders (moved in by the Move row).
    if (progress == null && s.result == null && sum.outside > 0) after += if (sum.outside == 1) "1 of them is not in a console folder." else "${sum.outside} of them are not in a console folder."
    if (progress == null && s.result == null && sum.split > 0) {
        after += if (sum.split == 1) "1 console has more than one folder; they are merged into one."
        else "${sum.split} consoles have more than one folder; they are merged into one."
    }
    if (after.isNotEmpty() && sum.byConsole.isNotEmpty()) add("")   // a blank line between the console list and what follows
    addAll(after)
}
