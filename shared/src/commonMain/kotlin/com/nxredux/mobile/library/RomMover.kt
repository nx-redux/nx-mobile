package com.nxredux.mobile.library

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * One game to move: [files] (its sheet first, then what the sheet loads) from [fromDir] into the home's
 * `Roms/<[targetFolder]>`. A disc folder moves as a folder: [subdir] is its name (made inside the target) and
 * [fromParent] the folder holding it, which loses it once it is empty.
 */
data class MoveItem(
    val fromDir: ContentRef, val files: List<String>, val targetFolder: String,
    val subdir: String? = null, val fromParent: ContentRef? = null,
    val relativeDir: String? = null,   // a game outside the console folders: its folder from the home ([planLoose])
)

/**
 * How a move went: games [moved]; [clashed] (a name already in the target: left in place); [failed] (no target folder,
 * or a file that would not move: left in place); and whether it was [cancelled] before the rest.
 */
data class MoveResult(val moved: Int = 0, val clashed: Int = 0, val failed: Int = 0, val cancelled: Boolean = false)

/**
 * Moves the home's games outside its console folders into its `Roms/<Console (TAG)>` folders, the handheld's layout. A
 * game moves whole (a cue with its bins) or not at all; an unassigned game is never moved. A provider move is tried first, then a
 * copy and a delete of the original. Never used on an extra folder: those are only read.
 */
class RomMover(private val source: RomsSource, private val home: ContentRef) {
    /**
     * A home's games outside its console folders ([LibraryScanner.scanOutsideConsoles]), placed ones only, each into its
     * console's folder: the one [index] names for it, else `<Console> (<first tag>)`. A disc folder's game is the folder,
     * whole; a game that needs the folder it is in ([needsItsFolder]) is left there.
     */
    suspend fun planLoose(files: List<LooseFile>, index: LibraryIndex): List<MoveItem> {
        val folders = index.systems.filter { !it.unassigned && it.folderName.isNotEmpty() }
            .associate { CoreRegistry.consoleTag(it.tag) to it.folderName }
        val items = ArrayList<MoveItem>()
        for (f in files) {
            val tag = f.tag ?: continue
            if (needsItsFolder(f, files)) continue
            val console = CoreRegistry.consoleOf(tag) ?: continue
            val target = folders[CoreRegistry.consoleTag(tag)] ?: Names.systemFolderName(console, console.defaultTag)
            if (f.lookupFolder != f.folder) {
                val top = source.listChildren(f.folder).filter { !it.isDirectory }.map { it.name }
                val all = top + DiscSheet.subfolderNames(source, f.folder, top) + DiscSideFiles.subfolderNames(source, f.folder, top, tag)
                items += MoveItem(f.folder, all, target, subdir = f.relativeDir.substringAfterLast('/'), fromParent = f.lookupFolder, relativeDir = f.relativeDir)
            } else {
                val set = (listOf(f.entry.name) + DiscSheet.loadedNames(source, f.folder, f.entry.name) + MsuSets.loadedNames(source, f.folder, f.entry.name, f.badge) +
                    DiscSets.loadedNames(source, f.folder, f.entry.name, tag) + DiscSideFiles.loadedNames(source, f.folder, f.entry.name, tag)).distinctBy { it.lowercase() }
                // A playlist of discs that are in a console folder already: they are that folder's games.
                if (set.any { name -> name.split('/').dropLast(1).any { Names.parseSystemFolder(it) != null } }) continue
                items += MoveItem(f.folder, set, target, relativeDir = f.relativeDir)
            }
        }
        return items
    }

    /**
     * Removes the home's folders [relativeDirs] (and their parents, up to the home itself) that a move left empty,
     * deepest first; a folder holding anything stays, and `Roms/` always does. A folder that is or holds one of [keep]
     * (where a game or another file stayed) is never tried: a listing that wrongly comes back empty would otherwise
     * delete it with the file in it.
     */
    suspend fun pruneEmpty(home: ContentRef, relativeDirs: Collection<String>, keep: Collection<String> = emptyList()) {
        val all = relativeDirs.filter { it.isNotEmpty() }.flatMap { d ->
            val parts = d.split('/')
            parts.indices.map { i -> parts.take(i + 1).joinToString("/") }
        }
        for (dir in (all.toSet() - LibraryScanner.ROMS).sortedByDescending { d -> d.count { it == '/' } }) {
            if (keep.any { it.equals(dir, true) || it.startsWith("$dir/", true) }) continue
            val parent = source.findDir(home, dir.substringBeforeLast('/', "").split('/').filter { it.isNotEmpty() }) ?: continue
            source.deleteIfSurelyEmpty(parent, dir.substringAfterLast('/'))
        }
    }

    /** Moves [items] in order, [onProgress] after each; [cancelled] is asked before each, so a cancel stops between games. */
    suspend fun run(
        items: List<MoveItem>, onProgress: (done: Int, total: Int) -> Unit,
        onMoved: (MoveItem) -> Unit = {},   // each item that moved whole
        cancelled: () -> Boolean,
    ): MoveResult {
        var r = MoveResult()
        val roms = source.createDirectory(home, "Roms")?.ref
        for ((i, item) in items.withIndex()) {
            if (cancelled()) return r.copy(cancelled = true)
            // One game at a time, whole: a coroutine cancelled mid-set (the app closing) still finishes or undoes it.
            val outcome = withContext(NonCancellable) {
                val folder = roms?.let { source.createDirectory(it, item.targetFolder)?.ref }
                // A disc folder moves as a folder: one of its name already there is a clash, never merged into.
                val taken = item.subdir != null && folder != null && source.child(folder, item.subdir) != null
                val target = if (taken) null else item.subdir?.let { s -> folder?.let { source.createDirectory(it, s)?.ref } } ?: folder.takeIf { item.subdir == null }
                when {
                    taken -> Outcome.CLASHED
                    target == null -> Outcome.FAILED
                    else -> moveWhole(item, target).also { o ->
                        // A disc folder all moved: its old folder goes; one that did not: the new one made for it goes.
                        if (item.subdir != null) {
                            if (o == Outcome.MOVED) item.fromParent?.let { source.deleteIfSurelyEmpty(it, item.subdir) }
                            else folder?.let { source.deleteIfSurelyEmpty(it, item.subdir) }
                        }
                    }
                }
            }
            r = when (outcome) {
                Outcome.MOVED -> { onMoved(item); r.copy(moved = r.moved + 1) }
                Outcome.CLASHED -> r.copy(clashed = r.clashed + 1)
                Outcome.FAILED -> r.copy(failed = r.failed + 1)
            }
            onProgress(i + 1, items.size)
            currentCoroutineContext().ensureActive()
        }
        return r
    }

    private enum class Outcome { MOVED, CLASHED, FAILED }

    /**
     * All of [item]'s files into [target], or none: a name taken there refuses it, and a file that fails puts back what
     * moved. A file in a subfolder (a sheet's `.disk/<disc>`) goes into the same subfolder of [target]; a subfolder the
     * move empties goes.
     */
    private suspend fun moveWhole(item: MoveItem, target: ContentRef): Outcome {
        val taken = try { source.listChildren(target).map { it.name.lowercase() }.toSet() } catch (e: Exception) { return Outcome.FAILED }
        if (item.files.any { it.lowercase() in taken }) return Outcome.CLASHED
        // A set with a file missing would move and be put back: nothing of it is touched.
        val there = try { source.listChildren(item.fromDir).map { it.name.lowercase() }.toSet() } catch (e: Exception) { return Outcome.FAILED }
        if (item.files.any { if ('/' in it) fileAt(item.fromDir, it) == null else it.lowercase() !in there }) return Outcome.FAILED
        if (item.files.any { '/' in it && fileAt(target, it) != null }) return Outcome.CLASHED
        val done = ArrayList<String>()
        for (name in item.files) {
            if (moveOne(item.fromDir, name, target)) { done += name; continue }
            for (back in done.asReversed()) moveOne(target, back, item.fromDir)
            pruneSubfolders(target, item.files)
            return Outcome.FAILED
        }
        pruneSubfolders(item.fromDir, item.files)
        return Outcome.MOVED
    }

    /** [name] from [from] into [to] (its subfolders made there); any error is a failure (false), never a throw. */
    private suspend fun moveOne(from: ContentRef, name: String, to: ContentRef): Boolean = try {
        val dirs = name.split('/').dropLast(1)
        if (dirs.isEmpty()) moveOrCopy(from, name, to) else {
            val src = source.findDir(from, dirs)
            val dst = src?.let { source.ensureDirs(to, dirs) }
            src != null && dst != null && moveOrCopy(src, name.substringAfterLast('/'), dst)
        }
    } catch (e: Exception) {
        false
    }

    /** What is at [path] below [dir], each part matched in any case as the top-level clash check is. */
    private suspend fun fileAt(dir: ContentRef, path: String): Entry? {
        var at = dir
        val parts = path.split('/')
        for ((i, part) in parts.withIndex()) {
            val e = source.child(at, part)
                ?: (try { source.listChildren(at) } catch (e: ListingUnavailable) { emptyList() }).firstOrNull { it.name.equals(part, ignoreCase = true) }
                ?: return null
            if (i == parts.lastIndex) return e
            at = e.takeIf { it.isDirectory }?.ref ?: return null
        }
        return null
    }

    /** The subfolders of [dir] that [names] are in, deepest first, each removed when surely empty. */
    private suspend fun pruneSubfolders(dir: ContentRef, names: List<String>) {
        val folders = names.filter { '/' in it }.flatMap { n ->
            val parts = n.split('/').dropLast(1)
            parts.indices.map { i -> parts.take(i + 1) }
        }.distinct().sortedByDescending { it.size }
        for (path in folders) {
            val parent = source.findDir(dir, path.dropLast(1)) ?: continue
            runCatching { source.deleteIfSurelyEmpty(parent, path.last()) }
        }
    }

    private suspend fun moveOrCopy(from: ContentRef, name: String, to: ContentRef): Boolean {
        if (source.moveFile(from, name, to)) return true
        if (!source.copyFile(from, name, to)) return false
        if (source.delete(from, name)) return true
        source.delete(to, name)   // the original would not go: no second copy
        return false
    }
}

/** Files a core runs out of a game's own folder, beside its data: the folder is part of the game. */
private val FOLDER_BOUND = setOf("pbp", "elf", "prx", "rpx", "gdi")

/**
 * Whether [f] cannot leave its folder for a console's: one of a dump or a disc whose files have the same names in every
 * game (`EBOOT.PBP`, `disc.gdi` and its tracks), or an arcade disc in its set's folder (`ikaruga/gdl-0010.chd` beside
 * `ikaruga.zip`). A disc folder named as its sheet moves whole, so it is none. [all]: the scan's files, [f] among them.
 */
private fun needsItsFolder(f: LooseFile, all: List<LooseFile>): Boolean {
    if (f.lookupFolder != f.folder) return false
    val name = f.relativeDir.substringAfterLast('/')
    if (name.isEmpty() || f.relativeDir == LibraryScanner.ROMS) return false
    if (Names.parseSystemFolder(name) != null || CoreRegistry.consoleForFolderName(name) != null) return false
    return when (Names.extensionOf(f.entry.name)) {
        in FOLDER_BOUND -> true
        "chd" -> all.any { it.relativeDir == f.relativeDir.substringBeforeLast('/', "") && it.entry.name.equals("$name.zip", ignoreCase = true) }
        else -> false
    }
}
