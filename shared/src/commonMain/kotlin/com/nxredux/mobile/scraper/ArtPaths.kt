package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.Sidecars
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.storage.GamePath

/** A game's `.media` folder ([mediaSegments], home-relative) and the base name of its art files. */
data class ArtTarget(val mediaSegments: List<String>, val base: String) {
    fun segments(slot: ArtSlot): List<String> = mediaSegments + slot.folder
    fun name(e: ArtEncoding) = "$base.${e.ext}"
    /** The home-relative path of [slot]'s file in [e] (the written-art log's key). */
    fun path(slot: ArtSlot, e: ArtEncoding): String = (segments(slot) + name(e)).joinToString("/")
    /** The home-relative path of the 2D box's file in [e] in its older folder ([LEGACY_BOX2D_FOLDER]; Reset). */
    fun legacyBox2dPath(e: ArtEncoding): String = (mediaSegments + LEGACY_BOX2D_FOLDER + name(e)).joinToString("/")
    /** The legacy untyped mix's path `.media/<name>.png` (neither written nor read; Reset deletes it when logged). */
    val legacyMixPath: String get() = (mediaSegments + "$base.png").joinToString("/")
    /** The game info file's folder (`.media/info/`) and its home-relative path (`<base>.json`). */
    val infoSegments: List<String> get() = mediaSegments + INFO_FOLDER
    val infoName: String get() = "$base.json"
    val infoPath: String get() = (infoSegments + infoName).joinToString("/")
}

/** The game info files' folder in `.media/` ([GameInfoStore]); never an art slot. */
const val INFO_FOLDER = "info"

/**
 * Where art for a library game goes (NX Redux `scraper_scan.c:50-61`). A home game's beside it; an extra folder's game's in
 * its home console folder's `.media` ([homeFolder]), named by its base name whatever subfolder it is in, so every copy of
 * a game under one console shares one set of art. Without a console folder it goes to the extra's home mirror
 * `Roms/.sources/<id>/`, which stays readable ([mirror]) until its files are moved home.
 */
object ArtPaths {
    fun target(sourceId: String, relativeDir: String, fileName: String, folderGame: Boolean, homeFolder: String? = null): ArtTarget {
        val dirParts = relativeDir.split('/').filter { it.isNotEmpty() }
        require(!folderGame || dirParts.isNotEmpty()) { "a folder game needs its disc folder in relativeDir" }
        // A folder game's art is named by the whole folder name (no extension strip): the scanner looks it up that way.
        val (ownerDir, base) = if (folderGame) dirParts.dropLast(1) to dirParts.last() else dirParts to Names.stripExtension(fileName)
        val root = when {
            sourceId == GamePath.HOME -> ownerDir
            homeFolder != null -> listOf("Roms", homeFolder)
            else -> listOf("Roms", Sidecars.SOURCES, sourceId) + ownerDir
        }
        return ArtTarget(root + ".media", base)
    }

    /** An extra folder's game's home mirror, read until its files are moved home ([ExtraArtMove]); null for a home game. */
    fun mirror(sourceId: String, relativeDir: String, fileName: String, folderGame: Boolean): ArtTarget? =
        if (sourceId == GamePath.HOME) null else target(sourceId, relativeDir, fileName, folderGame)

    /** [target] for [ref]; null for a folder game that names no disc folder. */
    fun targetOrNull(ref: LibraryGameRef): ArtTarget? = try {
        target(ref.sourceId, ref.relativeDir, ref.fileName, ref.folderGame, ref.homeFolder)
    } catch (_: IllegalArgumentException) {
        null
    }

    /** [mirror] for [ref]; null for a home game or a folder game that names no disc folder. */
    fun mirrorOrNull(ref: LibraryGameRef): ArtTarget? = try {
        mirror(ref.sourceId, ref.relativeDir, ref.fileName, ref.folderGame)
    } catch (_: IllegalArgumentException) {
        null
    }

    /**
     * The home folder under `Roms/` of [tag]'s console: [indexed] (the index's folder for it) when there is one, else the
     * console's canonical `<Name> (<first tag>)`, made by the first write into it; null for a tag of no console. The
     * library's other moves into the home pick the same folder ([com.nxredux.mobile.library.RomMover.planLoose]).
     */
    fun homeConsoleFolder(tag: String, indexed: String?): String? {
        indexed?.takeIf { it.isNotEmpty() }?.let { return it }
        val console = CoreRegistry.consoleOf(tag) ?: return null
        return Names.systemFolderName(console, console.defaultTag)
    }
}
