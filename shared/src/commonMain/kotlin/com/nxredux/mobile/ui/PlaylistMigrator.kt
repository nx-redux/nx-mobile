package com.nxredux.mobile.ui

import com.nxredux.mobile.library.Collections
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.PlaylistMade
import com.nxredux.mobile.library.PlaylistWrites
import com.nxredux.mobile.library.Sidecars
import com.nxredux.mobile.library.findDir
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.ArtPaths
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import com.nxredux.mobile.tryOr
import com.nxredux.mobile.tryQuietly
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Moves a disc set's game from its first disc to the playlist the scan wrote for it ([PlaylistMade]): the disc's data
 * files ([com.nxredux.mobile.library.GameDataRenamer]), every saved line naming it ([rewriteGameLines]), its emulator
 * choice and alias, and its art. Nothing is deleted, and a name already taken keeps what it holds. No playlist is written
 * while a game runs or a launch is on its way ([idle]). A move is kept in [PENDING] until its files and lines have moved,
 * so one cut short (the app killed, a failed write) is done again before the next scan: once the playlist exists, no
 * later scan would report it.
 */
internal class PlaylistMigrator(
    private val deps: AppDeps,
    private val sidecars: Sidecars,
    private val collections: () -> Collections,
    private val recentsLock: () -> Mutex,
    private val home: () -> ContentRef?,
    /** A console tag's home folder under `Roms/`, where an extra folder's games' art lives ([ArtPaths.homeConsoleFolder]). */
    private val homeFolder: (tag: String) -> String? = { null },
    private val idle: () -> Boolean,
) {
    private val lock = Mutex()
    private val made = ArrayList<PlaylistMade>()

    val writes = PlaylistWrites(allowed = { idle() }, made = ::onMade)

    /** Every playlist written in this process, for the first-seen dates of whichever scan's index lists it first. */
    suspend fun made(): List<PlaylistMade> = lock.withLock { made.toList() }

    /** Moves left unfinished by an earlier run; none while a game runs. */
    suspend fun retryPending() {
        if (!idle()) return
        for (m in readPending()) if (move(m)) dropPending(m)
    }

    private suspend fun onMade(m: PlaylistMade) {
        lock.withLock { made += m }
        tryQuietly { lock.withLock { writePending(readPending() + m) } }
        if (move(m)) dropPending(m)
    }

    private suspend fun dropPending(m: PlaylistMade) = tryQuietly { lock.withLock { writePending(readPending() - m) } }

    /** True once the files and the lines have moved; the choice, alias and art are best effort. */
    private suspend fun move(m: PlaylistMade): Boolean {
        val files = tryOr({ false }) { deps.gameDataRenamer?.rename(m.tag, m.lead, m.playlist); true }
        // A move done again must not undo a choice or a name the player has given the playlist since.
        tryQuietly {
            val tags = sidecars.read(m.sourceId, m.folder, m.relativeDir)
            if (m.playlist !in tags) tags[m.lead]?.let { sidecars.set(m.sourceId, m.folder, m.relativeDir, m.playlist, it) }
        }
        tryQuietly {
            val names = sidecars.displayNames(m.sourceId, m.folder, m.relativeDir)
            if (m.playlist !in names) names[m.lead]?.let { sidecars.setName(m.sourceId, m.relativeDir, m.playlist, it) }
        }
        tryQuietly { moveArt(m) }
        val old = GamePath.of(GameRef(m.sourceId, m.relativeDir, m.lead))
        val new = GamePath.of(GameRef(m.sourceId, m.relativeDir, m.playlist))
        val lines = tryOr({ false }) { rewriteGameLines(deps, recentsLock(), collections(), mapOf(old to new)); true }
        return files && lines
    }

    /**
     * The lead's art files in each of its `.media` folders (the home's; an extra's game's home console folder and its
     * mirror) take the playlist's base name. A home console folder holding a home copy of the lead keeps the lead's art
     * there: it is that copy's too.
     */
    private suspend fun moveArt(m: PlaylistMade) {
        val h = home() ?: return
        val target = ArtPaths.target(m.sourceId, m.relativeDir, m.lead, folderGame = false, homeFolder(m.tag))
        val mirror = ArtPaths.mirror(m.sourceId, m.relativeDir, m.lead, folderGame = false)?.takeIf { it != target }
        val shared = mirror != null && deps.source.findDir(h, target.mediaSegments.dropLast(1))?.let { deps.source.child(it, m.lead) } != null
        for (t in listOfNotNull(target.takeIf { !shared }, mirror)) {
            deps.source.findDir(h, t.mediaSegments)?.let { moveArt(it, m) }
        }
    }

    private suspend fun moveArt(media: ContentRef, m: PlaylistMade) {
        val from = Names.stripExtension(m.lead)
        for (slot in deps.source.listChildren(media).filter { it.isDirectory }) {
            val files = deps.source.listChildren(slot.ref).filter { !it.isDirectory }
            val taken = files.mapTo(HashSet()) { it.name.lowercase() }
            for (f in files) {
                val base = Names.stripExtension(f.name)
                if (!base.equals(from, ignoreCase = true)) continue
                val to = Names.stripExtension(m.playlist) + f.name.removePrefix(base)
                if (to.lowercase() !in taken) deps.source.rename(slot.ref, f.name, to)
            }
        }
    }

    /** An unreadable file is none: a scan must never fail on it. */
    private suspend fun readPending(): List<PlaylistMade> =
        tryOr({ null }) { deps.privateFiles.read(PENDING) }.orEmpty().lines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size == 6) PlaylistMade(p[0], p[1], ContentRef(p[2]), p[3], p[4], p[5]) else null
        }

    private suspend fun writePending(list: List<PlaylistMade>) =
        deps.privateFiles.write(PENDING, list.distinct().joinToString("") { "${it.sourceId}\t${it.relativeDir}\t${it.folder.value}\t${it.tag}\t${it.lead}\t${it.playlist}\n" })

    private companion object {
        const val PENDING = "playlist-moves.txt"
    }
}
