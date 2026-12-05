package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.library.findDir
import com.nxredux.mobile.runner.ContentRef
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The one-time move of extra folder games' art and info from their older home mirrors (`Roms/.sources/<id>/…/.media/`)
 * into their home console folders' `.media` ([ArtPaths.targetOrNull]), where every copy of a game shares them. A file
 * moves only when it is a library game's (by its console and base name, [ArtPaths.mirrorOrNull]); anything else in a
 * mirror stays. Where the home already has a file of that kind and base name (any extension, any case) the home's wins
 * and the mirror's copy is deleted; nothing is ever written over. A name two consoles' games share in one mirror folder
 * goes to each. The written-art log, the moved heroes and the images Optimize images kept follow each file. An emptied
 * kind folder or `.media` in a mirror is removed; the mirror's other sidecars (`map.txt`) stay. An extra done without a
 * failure is recorded in the app-private [MARKER_FILE] (one extra id per line) and never looked at again; a failure
 * leaves it to try again on the next start.
 */
class ExtraArtMove(
    private val source: RomsSource, private val log: ArtLogStore, private val heroes: MovedHeroes, private val kept: OptimizeKept,
    private val host: ArtworkHost,
) {
    private val lock = Mutex()

    /**
     * Moves the mirrors' files of [games] of each extra in [listed] (the extras whose games are all in [games]: listed by
     * the last scan, not offline) not done yet. True when anything changed on disk. Never throws but for cancellation.
     */
    suspend fun run(home: ContentRef, games: List<LibraryGameRef>, listed: Set<String>): Boolean = lock.withLock {
        val marks = try {
            host.readPrivate(MARKER_FILE).orEmpty().lineSequence().filter { it.isNotEmpty() }.toMutableSet()
        } catch (e: CancellationException) { throw e } catch (_: Throwable) { return@withLock false }
        val todo = listed.filter { it !in marks }
        if (todo.isEmpty()) return@withLock false
        val pass = Pass(home)
        for (id in todo) {
            val ok = try {
                pass.extra(games.filter { it.sourceId == id && !it.android })
            } catch (e: CancellationException) { throw e } catch (_: Throwable) { false }
            if (ok) try {
                if (!host.appendPrivate(MARKER_FILE, "$id\n")) host.writePrivate(MARKER_FILE, (marks + id).joinToString("") { "$it\n" })
                marks += id
            } catch (e: CancellationException) { throw e } catch (_: Throwable) {}
        }
        pass.finish()
        pass.changed
    }

    /** One [run]'s moves: the home folders' names already taken, and the paths that moved ([finish]). */
    private inner class Pass(private val home: ContentRef) {
        var changed = false
        /** Per home folder (its segments), the base names (lowercase) its files take. */
        private val taken = HashMap<List<String>, MutableSet<String>>()
        /** Each moved or deleted file's old path and its new one (null: deleted), for the lists keyed by path. */
        private val moved = LinkedHashMap<String, String?>()

        /** Moves [games]' mirror files (one extra's); false when any file could not be moved or deleted. */
        suspend fun extra(games: List<LibraryGameRef>): Boolean {
            // Per mirror `.media`, each base name's home targets.
            val byMirror = LinkedHashMap<List<String>, LinkedHashMap<String, LinkedHashSet<ArtTarget>>>()
            for (g in games) {
                if (g.homeFolder == null) continue
                val mirror = ArtPaths.mirrorOrNull(g) ?: continue
                val target = ArtPaths.targetOrNull(g)?.takeIf { it != mirror } ?: continue
                byMirror.getOrPut(mirror.mediaSegments) { LinkedHashMap() }.getOrPut(mirror.base) { LinkedHashSet() } += target
            }
            var ok = true
            for ((segments, bases) in byMirror) if (!media(segments, bases)) ok = false
            return ok
        }

        /** One mirror `.media` at [segments]: the files named for [bases] go to those targets. */
        private suspend fun media(segments: List<String>, bases: Map<String, Set<ArtTarget>>): Boolean {
            val media = source.findDir(home, segments) ?: return true
            var ok = true
            for (e in source.listChildren(media)) {
                if (!e.isDirectory) {
                    bases[Names.stripExtension(e.name)]?.let { if (!file(media, segments, null, e.name, it)) ok = false }
                    continue
                }
                for (f in source.listChildren(e.ref)) {
                    if (f.isDirectory) continue
                    bases[Names.stripExtension(f.name)]?.let { if (!file(e.ref, segments, e.name, f.name, it)) ok = false }
                }
                if (source.deleteEmptyDirectory(media, e.name)) changed = true
            }
            source.findDir(home, segments.dropLast(1))?.let { if (source.deleteEmptyDirectory(it, segments.last())) changed = true }
            return ok
        }

        /**
         * The mirror file [name] in [dir] (the kind folder [kind] of the mirror `.media` at [mirror]; null: the `.media`
         * itself) into each of [targets]: copied to all but the last, moved to the last, or deleted when every target
         * has its own.
         */
        private suspend fun file(dir: ContentRef, mirror: List<String>, kind: String?, name: String, targets: Set<ArtTarget>): Boolean {
            val from = (mirror + listOfNotNull(kind) + name).joinToString("/")
            val origin = log.origin(from)
            val logged = log.contains(from)
            val base = Names.stripExtension(name).lowercase()
            // An old `grid/` file is the 2D box ([LegacyArtMove]).
            val into = if (kind == ArtSlot.GRID.folder) ArtSlot.BOX_2D.folder else kind
            val open = targets.filter { t -> base !in takenIn(t.mediaSegments, into) }
            for ((i, t) in open.withIndex()) {
                val segments = t.mediaSegments + listOfNotNull(into)
                val to = (segments + name).joinToString("/")
                val target = source.ensurePath(home, segments) ?: return false
                // Logged before the file lands, as every art write is: a move cut short still resets.
                if (logged) log.add(listOf(to to origin))
                val last = i == open.lastIndex
                val done = if (last) source.moveFile(dir, name, target) || (source.copyFile(dir, name, target) && source.delete(dir, name))
                else source.copyFile(dir, name, target)
                if (!done) {
                    if (logged) log.remove(to)
                    return false
                }
                changed = true
                takenIn(t.mediaSegments, into) += base
                if (last) { gone(from, to); return true }
            }
            // Every target has its own file: the home's wins.
            if (!source.delete(dir, name)) return false
            changed = true
            gone(from, null)
            return true
        }

        /** [from] is no more: the log drops it, the lists keyed by path follow it to [to] (null: deleted). */
        private suspend fun gone(from: String, to: String?) {
            log.remove(from)
            moved[from] = to
        }

        /**
         * The base names (lowercase) the home `.media` at [media] takes in the kind folder [kind] (null: `.media` itself);
         * the 2D box's in both its folders, the legacy `box2d/` one being shown too.
         */
        private suspend fun takenIn(media: List<String>, kind: String?): MutableSet<String> {
            val key = media + listOfNotNull(if (kind == LEGACY_BOX2D_FOLDER) ArtSlot.BOX_2D.folder else kind)
            return taken.getOrPut(key) {
                val folders = when (kind) {
                    null -> listOf(media)
                    ArtSlot.BOX_2D.folder, LEGACY_BOX2D_FOLDER -> listOf(media + ArtSlot.BOX_2D.folder, media + LEGACY_BOX2D_FOLDER)
                    else -> listOf(media + kind)
                }
                folders.flatMapTo(HashSet()) { f ->
                    source.findDir(home, f)?.let { source.listChildren(it) }.orEmpty().filter { !it.isDirectory }.map { Names.stripExtension(it.name).lowercase() }
                }
            }
        }

        /** The moved heroes and the kept images follow their files; a failure leaves them as they were. */
        suspend fun finish() {
            if (moved.isEmpty()) return
            try { heroes.moved(moved) } catch (e: CancellationException) { throw e } catch (_: Throwable) {}
            try { kept.moved(moved) } catch (e: CancellationException) { throw e } catch (_: Throwable) {}
        }
    }

    companion object {
        /** App-private: the extras whose mirrors' art is moved home. */
        const val MARKER_FILE = "extra_art_moved.txt"
    }
}
