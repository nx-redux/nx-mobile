package com.nxredux.mobile.ui

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.LibraryIndex
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.library.playableSystems
import com.nxredux.mobile.library.toSystems
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.scraper.ArtHave
import com.nxredux.mobile.scraper.ArtPaths
import com.nxredux.mobile.scraper.LibraryGameRef
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.storage.GamePath
import kotlinx.coroutines.withContext

/**
 * The library as the scraper sees it: [LibraryGameRef]s built from the index in memory, the hidden games as last read
 * ([hiddenPathsNow]) and the Android games console as it is now ([androidConsoleNow]). Reads only.
 */
internal class ArtworkLibrary(
    private val deps: AppDeps,
    private val libraryIndex: LibraryIndexHolder,
    private val hiddenPathsNow: () -> List<String>,
    private val androidConsoleNow: () -> SystemFolder?,
) {
    private val settings: AppSettings get() = deps.settings
    private val hiddenPaths: List<String> get() = hiddenPathsNow()
    private val androidConsole: SystemFolder? get() = androidConsoleNow()

    /**
     * The library as the scraper sees it: playable games (hidden ones left out unless [withHidden]) and Unassigned, then
     * the Android games console's games ([androidArtworkGames]) unless [withHidden] (Reset: their art is not in the home
     * tree's log). From memory.
     */
    fun artworkGames(
        ix: LibraryIndex?, withHidden: Boolean = false, datTitle: (tag: String, fileName: String) -> String? = { _, _ -> null },
    ): List<LibraryGameRef> =
        ix?.playableSystems(if (withHidden) emptySet() else hiddenPaths.toSet()).orEmpty().flatMap { s ->
            // An extra folder's games' art lives in their console's home folder.
            val homeFolder = if (s.unassigned) null else ArtPaths.homeConsoleFolder(s.tag, s.folderName)
            s.games.map { g -> artworkRef(s.tag, g, datTitle(s.tag, g.fileName), homeFolder) }
        } + if (withHidden) emptyList() else androidArtworkGames()

    /** [tag]'s console's home folder under `Roms/` ([ArtPaths.homeConsoleFolder]), as the index names it. */
    fun homeConsoleFolder(tag: String): String? =
        ArtPaths.homeConsoleFolder(tag, libraryIndex.snapshot?.systems?.firstOrNull { it.tag == tag }?.folderName)

    /** A console game [g] (tagged [tag]) as the scraper sees it; [homeFolder]: its console's home folder ([LibraryGameRef.homeFolder]). */
    fun artworkRef(tag: String, g: GameEntry, datTitle: String? = null, homeFolder: String? = null): LibraryGameRef {
        val art = ArtRefs(
            g.boxartRef?.value, g.box2dRef?.value, g.screenshotRef?.value,
            wheel = g.wheelRef?.value, mix = g.mixRef?.value, heroShot = g.heroShot, square = g.squareRef?.value,
            landscape = g.landscapeRef?.value, portrait = g.portraitRef?.value, hero = g.heroRef?.value,
        )
        return LibraryGameRef(
            gamePath = g.path, tag = tag, name = g.shownName, fileName = g.fileName, rom = g.ref, sourceId = g.sourceId,
            relativeDir = g.relativeDir, folderGame = g.lookupDir != g.relativeDir,
            have = ArtHave.of(art, needMix = settings.artMix), datTitle = datTitle, art = art,
            homeFolder = homeFolder.takeIf { g.sourceId != GamePath.HOME },
        )
    }

    /**
     * The scraper's games with each arcade set's raw DAT title (fbneo's table; flycast's for a DC zip/7z): libretro names
     * arcade art by it. Each table is read at most once per call, off the calling thread, and only when a system uses it.
     */
    suspend fun artworkGamesWithTitles(withHidden: Boolean): List<LibraryGameRef> {
        val ix = libraryIndex.current()
        val cores = ix?.systems.orEmpty().filter { it.games.isNotEmpty() }.associate { it.tag to CoreRegistry.forTag(it.tag)?.id }
        val arcade = if ("fbneo" in cores.values) withContext(deps.compute) { deps.arcadeSets() } else null
        val naomi = if ("flycast" in cores.values) withContext(deps.compute) { deps.naomiSets() } else null
        return artworkGames(ix, withHidden) { tag, fileName ->
            when (cores[tag]) {
                "fbneo" -> arcade?.title(Names.stripExtension(fileName))
                "flycast" -> if (Names.isArchive(fileName)) naomi?.title(Names.stripExtension(fileName)) else null
                else -> null
            }
        }
    }

    /**
     * [gamePath]'s game alone, as [artworkGamesWithTitles] without the hidden games holds it (the first with that path):
     * no ref is built for any other game, and a title table is read only when the game's own core uses it.
     */
    suspend fun artworkGameWithTitle(gamePath: String): LibraryGameRef? {
        for (s in libraryIndex.current()?.playableSystems(hiddenPaths.toSet()).orEmpty()) {
            val g = s.games.firstOrNull { it.path == gamePath } ?: continue
            val title = when (CoreRegistry.forTag(s.tag)?.id) {
                "fbneo" -> withContext(deps.compute) { deps.arcadeSets() }.title(Names.stripExtension(g.fileName))
                "flycast" -> if (Names.isArchive(g.fileName)) withContext(deps.compute) { deps.naomiSets() }.title(Names.stripExtension(g.fileName)) else null
                else -> null
            }
            return artworkRef(s.tag, g, title, if (s.unassigned) null else ArtPaths.homeConsoleFolder(s.tag, s.folderName))
        }
        return androidArtworkGames().firstOrNull { it.gamePath == gamePath }
    }

    /** The Android games console shown now (none without a game). */
    fun shownAndroidConsole(): SystemFolder? = androidConsole?.takeIf { it.games.isNotEmpty() }

    /**
     * The Android games console's games for the scraper: by app id and label, [ArtHave] with a screenshot when one is
     * stored (landscape art standing in for one, as a ROM's does) and, while Mix is on, its mix when it has an input,
     * with the store's pictures as their art. Its box is not in [ArtHave] (always "had"): the boxes and wheel an app
     * lacks are counted by the engine against what ScreenScraper was found to have none of
     * ([com.nxredux.mobile.scraper.androidWants]). The game path is the entry's own ([path]), as the game
     * menu's art panel names the game by it.
     */
    private fun androidArtworkGames(): List<LibraryGameRef> = shownAndroidConsole()?.games.orEmpty().map { g ->
        val art = ArtRefs(
            boxart = g.boxartRef?.value, box2d = g.box2dRef?.value, screenshot = g.screenshotRef?.value, wheel = g.wheelRef?.value, mix = g.mixRef?.value,
            heroShot = g.heroShot, square = g.squareRef?.value, landscape = g.landscapeRef?.value, portrait = g.portraitRef?.value,
            hero = g.heroRef?.value,
        )
        LibraryGameRef(
            gamePath = g.path, tag = ANDROID_TAG, name = g.shownName, fileName = g.fileName, rom = g.ref, sourceId = g.sourceId,
            relativeDir = g.relativeDir, folderGame = false,
            have = ArtHave.of(art, needMix = settings.artMix).copy(box = true),
            android = true, art = art,
        )
    }

    /**
     * Every extra folder game of [index] as the scraper sees it, hidden ones and those of Unassigned (no home console
     * folder) and of consoles with no emulator included: the art of each is read from its mirror until moved.
     */
    fun extraFolderGames(index: LibraryIndex): List<LibraryGameRef> = index.toSystems().flatMap { s ->
        val homeFolder = if (s.unassigned) null else ArtPaths.homeConsoleFolder(s.tag, s.folderName)
        s.games.filter { it.sourceId != GamePath.HOME }.map { g -> artworkRef(s.tag, g, homeFolder = homeFolder) }
    }
}
