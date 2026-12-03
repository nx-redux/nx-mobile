package com.nxredux.mobile.ui

import com.nxredux.mobile.library.Collections
import com.nxredux.mobile.library.GameDataRenamer
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.PlaylistMade
import com.nxredux.mobile.library.PlaylistWrites
import com.nxredux.mobile.library.Sidecars
import com.nxredux.mobile.library.findDir
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.ArtPaths
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import com.nxredux.mobile.tryQuietly
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Moves a disc set's game from its first disc to the playlist the scan wrote for it ([PlaylistMade]): the disc's data
 * files ([GameDataRenamer]), every saved line naming it ([rewriteGameLines]), its emulator choice and alias, and its art.
 * Nothing is deleted, and a name already taken keeps what it holds. No playlist is written while a game runs
 * ([GameDataRenamer.idle]), so no file is renamed under a running game.
 */
internal class PlaylistMigrator(
    private val deps: AppDeps,
    private val sidecars: Sidecars,
    private val collections: () -> Collections,
    private val recentsLock: () -> Mutex,
    private val home: () -> ContentRef?,
) {
    private val made = ArrayList<PlaylistMade>()
    private val madeLock = Mutex()

    val writes = PlaylistWrites(allowed = { deps.gameDataRenamer?.idle() ?: true }, made = ::migrate)

    /** The playlists written since the last call (one scan's), for its first-seen dates. */
    suspend fun takeMade(): List<PlaylistMade> = madeLock.withLock { made.toList().also { made.clear() } }

    private suspend fun migrate(m: PlaylistMade) {
        madeLock.withLock { made += m }
        deps.gameDataRenamer?.let { r -> tryQuietly { r.rename(m.tag, m.lead, m.playlist) } }
        tryQuietly {
            sidecars.read(m.sourceId, m.folder, m.relativeDir)[m.lead]?.let { sidecars.set(m.sourceId, m.folder, m.relativeDir, m.playlist, it) }
        }
        tryQuietly {
            sidecars.displayNames(m.sourceId, m.folder, m.relativeDir)[m.lead]?.let { sidecars.setName(m.sourceId, m.relativeDir, m.playlist, it) }
        }
        tryQuietly { moveArt(m) }
        val old = GamePath.of(GameRef(m.sourceId, m.relativeDir, m.lead))
        val new = GamePath.of(GameRef(m.sourceId, m.relativeDir, m.playlist))
        tryQuietly { rewriteGameLines(deps, recentsLock(), collections(), mapOf(old to new)) }
    }

    /** The lead's art files in each of its `.media` folders (the home's, or an extra's mirror) take the playlist's base name. */
    private suspend fun moveArt(m: PlaylistMade) {
        val h = home() ?: return
        val media = deps.source.findDir(h, ArtPaths.target(m.sourceId, m.relativeDir, m.lead, folderGame = false).mediaSegments) ?: return
        for (slot in deps.source.listChildren(media).filter { it.isDirectory }) {
            val files = deps.source.listChildren(slot.ref).filter { !it.isDirectory }
            val taken = files.mapTo(HashSet()) { it.name.lowercase() }
            for (f in files) {
                val base = Names.stripExtension(f.name)
                if (base != Names.stripExtension(m.lead)) continue
                val to = Names.stripExtension(m.playlist) + f.name.removePrefix(base)
                if (to.lowercase() !in taken) deps.source.rename(slot.ref, f.name, to)
            }
        }
    }
}
