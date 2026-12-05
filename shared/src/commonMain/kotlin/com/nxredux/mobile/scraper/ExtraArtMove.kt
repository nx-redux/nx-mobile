package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.library.findDir
import com.nxredux.mobile.runner.ContentRef
import kotlinx.coroutines.CancellationException

/**
 * Moves extra folder games' art and info from their home mirrors (`Roms/.sources/<id>/…/.media/`) into their home
 * console folders' `.media` ([ArtPaths.targetOrNull]), where every copy of a game shares them.
 *
 * Per game and kind only the one file the app shows moves, chosen as the scanner chooses it: `.png`, then `.jpg`,
 * `.jpeg`, `.webp`; for the 2D box `boxart2d/`, then the legacy `box2d/` (which stays `box2d/` at home), then an old
 * `grid/` file (which [LegacyArtMove] would move to `boxart2d/` where neither has the name). A mirror file is deleted
 * only when it moved, or when the home already holds that kind for that name (any extension, any case: the home's is
 * the one shown); a hand-placed `grid/` file stays then, as [LegacyArtMove] leaves it. Every other file of the same kind
 * and name stays in the mirror: it was hidden and stays hidden. Nothing is ever written over. A name two consoles'
 * games share in one mirror folder goes to each.
 *
 * The written-art log, the moved heroes and the images Optimize images kept follow each file as it moves: the new path
 * is recorded before the file lands and the old one dropped after, so a move cut short never loses a file's entries.
 *
 * Each file moves inside [locked], so a pick, Delete, Reset or Optimize waits for one file at most; [locked] answering
 * false (an art fetch started) stops the run. An extra is recorded done in the app-private [MARKER_FILE] (one
 * `<home>|<extra id>` per line) only when none of its indexed games' art is still read from its mirror; one with no game in the index, or with
 * a game that has no home console folder, is looked at again on the next start.
 */
class ExtraArtMove(
    private val source: RomsSource, private val log: ArtLogStore, private val heroes: MovedHeroes, private val kept: OptimizeKept,
    private val host: ArtworkHost,
    private val locked: suspend (suspend () -> Unit) -> Boolean = { it(); true },
    /** Changes when anything else may have written into the home tree since: the home listings kept are read again. */
    private val homeEpoch: () -> Long = { 0L },
) {
    /**
     * Moves the mirror files of [games] (the index's extra folder games, hidden and Unassigned ones included) of each
     * extra in [listed] (listed by the last scan, not offline) not done yet. True when anything changed on disk. Never
     * throws but for cancellation.
     */
    suspend fun run(home: ContentRef, games: List<LibraryGameRef>, listed: Set<String>): Boolean {
        val marks = try {
            host.readPrivate(MARKER_FILE).orEmpty().lineSequence().filter { it.isNotEmpty() }.toMutableSet()
        } catch (e: CancellationException) { throw e } catch (_: Throwable) { return false }
        // Per home: another home folder may hold mirrors of the same extras.
        fun mark(id: String) = "${home.value}|$id"
        val todo = listed.filter { mark(it) !in marks }
        if (todo.isEmpty()) return false
        val pass = Pass(home)
        for (id in todo) {
            val mine = games.filter { it.sourceId == id && !it.android }
            if (mine.isEmpty()) continue
            val ok = try {
                pass.extra(mine)
            } catch (e: CancellationException) { throw e } catch (_: Throwable) { false }
            if (pass.stopped) break
            if (ok) try {
                if (!host.appendPrivate(MARKER_FILE, "${mark(id)}\n")) host.writePrivate(MARKER_FILE, (marks + mark(id)).joinToString("") { "$it\n" })
                marks += mark(id)
            } catch (e: CancellationException) { throw e } catch (_: Throwable) {}
        }
        return pass.changed
    }

    /** One file in a mirror's kind folder [folder] (null: the `.media` itself), named for the game base name [base]. */
    private class Found(val dir: ContentRef, val folder: String?, val name: String, val base: String) {
        /** The scanner's preference among one kind's files of one name: lowest first. */
        val rank: Int = FOLDER_RANK.indexOf(folder).coerceAtLeast(0) * EXT_RANK.size + EXT_RANK.indexOf(name.substring(base.length + 1).lowercase())
    }

    /** One [run]'s moves, with the home folders' names already taken. */
    private inner class Pass(private val home: ContentRef) {
        var changed = false
        /** An art fetch started: the run stops. */
        var stopped = false
        /** Per home `.media` and kind, the base names (lowercase) its files take. */
        private val taken = HashMap<Pair<List<String>, String?>, MutableSet<String>>()
        private var epoch = homeEpoch()

        /** Moves [games]' mirror files (one extra's); false when any of their art is still read from a mirror. */
        suspend fun extra(games: List<LibraryGameRef>): Boolean {
            // Per mirror `.media`, each base name's home targets (none: no home console folder to move it to).
            val byMirror = LinkedHashMap<List<String>, LinkedHashMap<String, LinkedHashSet<ArtTarget>>>()
            for (g in games) {
                val mirror = ArtPaths.mirrorOrNull(g) ?: continue
                val targets = byMirror.getOrPut(mirror.mediaSegments) { LinkedHashMap() }.getOrPut(mirror.base) { LinkedHashSet() }
                if (g.homeFolder != null) ArtPaths.targetOrNull(g)?.takeIf { it != mirror }?.let { targets += it }
            }
            var ok = true
            for ((segments, bases) in byMirror) {
                if (!media(segments, bases)) ok = false
                if (stopped) return false
            }
            return ok
        }

        /** One mirror `.media` at [segments]: the file shown of each kind of each of [bases] goes to that name's targets. */
        private suspend fun media(segments: List<String>, bases: Map<String, Set<ArtTarget>>): Boolean {
            val media = source.findDir(home, segments) ?: return true
            val top = source.listChildren(media)
            val groups = LinkedHashMap<Pair<String?, String>, MutableList<Found>>()
            fun add(dir: ContentRef, folder: String?, e: Entry) {
                if (e.isDirectory) return
                val base = baseOf(e.name)?.takeIf { it in bases } ?: return
                groups.getOrPut(kindOf(folder) to base) { ArrayList() } += Found(dir, folder, e.name, base)
            }
            for (e in top) {
                if (e.isDirectory) for (f in source.listChildren(e.ref)) add(e.ref, e.name, f) else add(media, null, e)
            }
            var ok = true
            for ((key, found) in groups) {
                val targets = bases.getValue(key.second)
                // Still read from the mirror for as long as the game has no home to move it to.
                if (targets.isEmpty()) { ok = false; continue }
                val shown = found.minBy { it.rank }
                var done = false
                if (!locked { done = file(shown, segments, key.first, targets) }) { stopped = true; return false }
                if (!done) ok = false
            }
            for (e in top) if (e.isDirectory && source.deleteEmptyDirectory(media, e.name)) changed = true
            source.findDir(home, segments.dropLast(1))?.let { if (source.deleteEmptyDirectory(it, segments.last())) changed = true }
            return ok
        }

        /**
         * [f] (of the kind [kind] in the mirror `.media` at [mirror]) into each of [targets] not holding that kind for its
         * name: copied to all but the last, moved to the last; deleted when every target holds it.
         */
        private suspend fun file(f: Found, mirror: List<String>, kind: String?, targets: Set<ArtTarget>): Boolean {
            homeEpoch().let { if (it != epoch) { taken.clear(); epoch = it } }
            val from = (mirror + listOfNotNull(f.folder) + f.name).joinToString("/")
            val logged = log.contains(from)
            val base = f.base.lowercase()
            val open = targets.filter { t -> base !in takenIn(t.mediaSegments, kind) }
            if (open.isEmpty()) {
                // The home's file is the one shown. A hand-placed grid stays, as the legacy move leaves it.
                if (f.folder == ArtSlot.GRID.folder && !logged) return true
                if (!source.delete(f.dir, f.name)) return false
                changed = true
                forget(from)
                return true
            }
            val origin = log.origin(from)
            val into = if (f.folder == ArtSlot.GRID.folder) ArtSlot.BOX_2D.folder else f.folder
            var gone = false
            for ((i, t) in open.withIndex()) {
                val segments = t.mediaSegments + listOfNotNull(into)
                val to = (segments + f.name).joinToString("/")
                val dir = source.ensurePath(home, segments) ?: return false
                // Recorded before the file lands, as every art write is: a move cut short still resets.
                if (logged) log.add(listOf(to to origin))
                heroes.alsoAt(from, to)
                kept.alsoAt(from, to)
                val landed = if (i == open.lastIndex) {
                    source.moveFile(f.dir, f.name, dir).also { gone = it } || source.copyFile(f.dir, f.name, dir)
                } else source.copyFile(f.dir, f.name, dir)
                if (!landed) {
                    if (logged) log.remove(to)
                    heroes.forget(to)
                    kept.forget(to)
                    return false
                }
                changed = true
                takenIn(t.mediaSegments, kind) += base
            }
            // A copy landed but the original won't go: the copy stays the home's (logged), the next start deletes the
            // original as the home holds it.
            if (!gone && !source.delete(f.dir, f.name)) return false
            forget(from)
            return true
        }

        /** [from] is gone: the lists keyed by path drop it. */
        private suspend fun forget(from: String) {
            log.remove(from)
            heroes.forget(from)
            kept.forget(from)
        }

        /**
         * The base names (lowercase) the home `.media` at [media] takes in [kind] (null: `.media` itself); the 2D box's in
         * both its folders, the legacy `box2d/` one being shown too.
         */
        private suspend fun takenIn(media: List<String>, kind: String?): MutableSet<String> = taken.getOrPut(media to kind) {
            val folders = when (kind) {
                null -> listOf(media)
                ArtSlot.BOX_2D.folder -> listOf(media + ArtSlot.BOX_2D.folder, media + LEGACY_BOX2D_FOLDER)
                else -> listOf(media + kind)
            }
            folders.flatMapTo(HashSet()) { f ->
                source.findDir(home, f)?.let { source.listChildren(it) }.orEmpty().filter { !it.isDirectory }.mapNotNull { baseOf(it.name)?.lowercase() }
            }
        }
    }

    companion object {
        /** App-private: the extras whose mirrors' art is moved home. */
        const val MARKER_FILE = "extra_art_moved.txt"
        /** The extensions read, in the order one name's files are preferred; the info file's last. */
        private val EXT_RANK = listOf("png", "jpg", "jpeg", "webp", "json")
        /** The 2D box's folders, in the order they are shown. */
        private val FOLDER_RANK = listOf(ArtSlot.BOX_2D.folder, LEGACY_BOX2D_FOLDER, ArtSlot.GRID.folder)

        /** The kind a mirror folder holds: the 2D box's three folders are one. */
        private fun kindOf(folder: String?): String? = if (folder in FOLDER_RANK) ArtSlot.BOX_2D.folder else folder

        /** [name] without its extension when the app reads that extension, else null. */
        private fun baseOf(name: String): String? {
            val dot = name.lastIndexOf('.')
            if (dot <= 0 || name.substring(dot + 1).lowercase() !in EXT_RANK) return null
            return name.substring(0, dot)
        }
    }
}
