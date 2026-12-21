package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.AppState.ArtActionResult
import com.nxredux.mobile.ui.AppState.ArtDumpEntry
import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.path
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.scraper.ArtworkController
import com.nxredux.mobile.scraper.ExtraArtMove
import com.nxredux.mobile.scraper.ItemStatus
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import com.nxredux.mobile.scraper.fileSlot

/** Debug builds' adb art hooks ([AppState]'s `art…ForTest`): the index's art refs and the art panel's actions for one game. */
internal class ArtTestHooks(
    private val deps: AppDeps,
    private val libraryIndex: LibraryIndexHolder,
    private val artworkController: ArtworkController?,
) {
    /** Every game of the library index whose file name without its extension is [name] (any case), with its art refs as the index holds them. */
    fun artDumpForTest(name: String): List<ArtDumpEntry> =
        libraryIndex.snapshot?.systems.orEmpty().flatMap { s ->
            s.games.filter { Names.stripExtension(it.file).equals(name, ignoreCase = true) }.flatMap { g ->
                val art = ArtRefs(g.boxart, g.box2d, g.screenshot, g.wheel, g.mix, g.heroShot, g.square, g.landscape, g.portrait, g.hero)
                listOf(ArtDumpEntry(GamePath.of(GameRef(g.source, g.dir, g.file)), g.source, s.tag, false, art)) +
                    g.hiddenCopies.map { c -> ArtDumpEntry(c, GamePath.split(c)?.sourceId ?: "", s.tag, true, art) }
            }
        }

    /** The game the art panel opens for [path]: a hidden copy opens by the home game that hides it, as in the lists. */
    private fun artPanelPath(path: String): String =
        libraryIndex.snapshot?.systems.orEmpty().firstNotNullOfOrNull { s ->
            s.games.firstOrNull { path in it.hiddenCopies }?.let { GamePath.of(GameRef(it.source, it.dir, it.file)) }
        } ?: path

    /** The panel's pick of the [index]th (1-based) option of [slot]'s tab for the game [path] (debug builds' adb hook). */
    suspend fun artPickForTest(path: String, slot: ArtSlot, index: Int): ArtActionResult {
        val c = artworkController ?: return ArtActionResult(false, "no artwork controller", path)
        val via = artPanelPath(path)
        val options = c.artOptions(via, deps.settings.artReplaceExisting).options.distinctBy { it.key }.filter { it.slot.fileSlot == slot.fileSlot }
        val option = options.getOrNull(index - 1) ?: return ArtActionResult(false, "${options.size} options, none at $index", via)
        val ok = c.pickOption(via, option)
        if (ok) libraryIndex.flushArt()
        return ArtActionResult(ok, if (ok) option.key else "the pick failed: ${option.key}", via)
    }

    /** The panel's Fetch art for the game [path], with Replace existing art as [replace] (debug builds' adb hook). */
    suspend fun artFetchForTest(path: String, replace: Boolean): ArtActionResult {
        val c = artworkController ?: return ArtActionResult(false, "no artwork controller", path)
        val via = artPanelPath(path)
        val r = c.fetchGame(via, replace, wide = true)
        libraryIndex.flushArt()
        return ArtActionResult(r.status != ItemStatus.ERROR, "${r.status}${r.reason?.let { ": $it" }.orEmpty()}", via)
    }

    /**
     * Fetch by console's start for [tag] as the Artwork page runs it (the extra folders' art moves before the queue is
     * built), then the job is cancelled at once so no request is spent; debug builds' adb hook. [ArtActionResult.detail]
     * is the queue's size and the phase the job was left in.
     */
    suspend fun artBulkForTest(tag: String): ArtActionResult {
        val c = artworkController ?: return ArtActionResult(false, "no artwork controller", tag)
        val phase = c.state.value.phase
        if (phase == com.nxredux.mobile.scraper.JobPhase.RUNNING || phase == com.nxredux.mobile.scraper.JobPhase.PAUSED) {
            return ArtActionResult(false, "a fetch job is already $phase", tag)
        }
        c.fetchConsole(setOf(tag))?.join()
        val queued = c.state.value.items.size
        c.cancel()
        val left = withTimeoutOrNull(15_000) { c.state.first { it.phase != com.nxredux.mobile.scraper.JobPhase.RUNNING } }
        return ArtActionResult(left != null, "$queued queued, then ${left?.phase ?: "still running"}", tag)
    }

    /** The app's marker of the extra folders whose art is moved home, as stored; [clear] empties it first (debug builds' adb hook). */
    suspend fun artMovedForTest(clear: Boolean): String {
        if (clear) deps.privateFiles.write(ExtraArtMove.MARKER_FILE, "")
        return deps.privateFiles.read(ExtraArtMove.MARKER_FILE).orEmpty()
    }

    /** The panel's Delete of the art in [slot] for the game [path] (debug builds' adb hook). */
    suspend fun artDeleteForTest(path: String, slot: ArtSlot): ArtActionResult {
        val c = artworkController ?: return ArtActionResult(false, "no artwork controller", path)
        val via = artPanelPath(path)
        val ok = c.deleteArt(via, slot)
        if (ok) libraryIndex.flushArt()
        return ArtActionResult(ok, if (ok) "deleted" else "the delete failed", via)
    }
}
