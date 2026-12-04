package com.nxredux.mobile.library

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.storage.minarchStem

/**
 * A playlist the scan wrote for a disc set ([DiscSets.write]) in [folder] ([relativeDir] of [sourceId]): the game listed as
 * [lead], its first disc, is now [playlist], under [tag].
 */
data class PlaylistMade(val sourceId: String, val relativeDir: String, val folder: ContentRef, val tag: String, val lead: String, val playlist: String)

/**
 * The scan's playlist writes: none while [allowed] says no (a game is running or starting, whose files the move of its
 * data could race), and [made] hears of each one written, before the scan builds that game's entry.
 */
class PlaylistWrites(val allowed: suspend () -> Boolean = { true }, val made: suspend (PlaylistMade) -> Unit = {})

/** The platform side of a game's move to a new file name: its files under the data root (saves, states, their pictures, its options). */
interface GameDataRenamer {
    /** True when no game process is live, so no file it holds can be renamed under it. */
    fun idle(): Boolean

    /** Gives every data file [from] has under [tag]'s console the name [to] gives ([GameRename.renamed]); a name already taken is left as it is. */
    suspend fun rename(tag: String, from: String, to: String)
}

object GameRename {
    /**
     * [name], a data file or folder of the game [from], as the game [to]'s: named after the full file name (`<from>.sav`,
     * `<from>.st0`, `<from>.cfg`) or after its stem as minarch strips it (`<stem>.srm`, the `<stem>` folder a core keeps).
     * Null when [name] is not [from]'s.
     */
    fun renamed(name: String, from: String, to: String): String? {
        if (name == from || name.startsWith("$from.")) return to + name.removePrefix(from)
        val stem = minarchStem(from)
        if (name == stem || name.startsWith("$stem.")) return minarchStem(to) + name.removePrefix(stem)
        return null
    }

    /**
     * True when the data-root folder [dirName] holds data of [tag]'s console: `Saves/<TAG>`, `.minui/<TAG>`, or a
     * `<TAG>-<core>` states or options folder, for any tag of the console (as the handheld spells it too).
     */
    fun consoleFolder(dirName: String, tag: String): Boolean {
        val console = CoreRegistry.consoleOf(tag)
        val tags = (console?.tags ?: listOf(tag)).flatMap { listOf(it, CoreRegistry.handheldTag(it)) }.toSet()
        return tags.any { t -> dirName.equals(t, ignoreCase = true) || dirName.startsWith("$t-", ignoreCase = true) }
    }

    /** The data-root folders whose console folders ([consoleFolder]) hold a game's files. */
    private val DATA_PARENTS = listOf("Saves", ".userdata/shared", ".userdata/shared/.minui", ".userdata/android")

    /**
     * The renames, data-root-relative old path → new, that move [from]'s files under [tag]'s console to [to]'s names
     * ([renamed]); one whose new name is taken there, in any case, is left out. [list] gives a folder's child names (none when it is missing).
     */
    fun plan(tag: String, from: String, to: String, list: (String) -> List<String>): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        for (parent in DATA_PARENTS) for (dir in list(parent)) {
            if (!consoleFolder(dir, tag)) continue
            val children = list("$parent/$dir")
            val taken = children.mapTo(HashSet()) { it.lowercase() }
            for (c in children) {
                val next = renamed(c, from, to) ?: continue
                if (next.lowercase() !in taken) out += "$parent/$dir/$c" to "$parent/$dir/$next"
            }
        }
        return out
    }
}

/** [this] with each [made] lead's entry under its playlist's name, so the playlist keeps the lead's first-seen date. */
fun LibraryIndex.withPlaylists(made: List<PlaylistMade>): LibraryIndex {
    if (made.isEmpty()) return this
    val moved = made.associate { Triple(it.sourceId, it.relativeDir, it.lead) to it.playlist }
    return copy(systems = systems.map { s -> s.copy(games = s.games.map { g -> moved[Triple(g.source, g.dir, g.file)]?.let { g.copy(file = it) } ?: g }) })
}
