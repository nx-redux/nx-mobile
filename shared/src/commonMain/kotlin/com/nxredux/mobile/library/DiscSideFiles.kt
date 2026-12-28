package com.nxredux.mobile.library

import com.nxredux.mobile.runner.Companion
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreDescriptor
import com.nxredux.mobile.runner.CoreRegistry

/**
 * A disc's side files: what an emulator opens itself beside a disc image, under the image's name with another
 * extension ([CoreDescriptor.discSideFiles]), so no sheet names them. PS1's `.sbi` holds the subchannel data a
 * LibCrypt-protected PAL game checks: `<disc>.sbi`, or `<disc>_<n>.sbi` for disc n of a multi-disc `.pbp`.
 */
object DiscSideFiles {
    /** The most discs one `.pbp` holds. */
    private const val PBP_DISCS = 5

    /**
     * The side files [core] reads on a launch of [fileName] in [folder], each under the name the emulator asks for:
     * the game's own, those of each disc an `.m3u` lists, or of each disc of the loose [set] it leads
     * ([DiscSets.discsOf]). Only the ones that are there: a game runs without them. Each is looked up by name, so a
     * launch never lists the folder for a file most games do not have.
     */
    suspend fun companions(source: RomsSource, folder: ContentRef, fileName: String, core: CoreDescriptor?, set: List<String> = emptyList()): List<Companion> =
        found(source, folder, fileName, core, set).map { (name, _, entry) -> Companion(name, entry.ref) }

    /** [companions]' files under their names in [folder], for [tag]'s emulator: what a move or a sync of the game takes along. */
    suspend fun loadedNames(source: RomsSource, folder: ContentRef, fileName: String, tag: String?): List<String> {
        val core = reader(tag) ?: return emptyList()
        val set = DiscSets.discsOf(source, folder, fileName, tag).orEmpty().map { it.name }
        return found(source, folder, fileName, core, set).map { it.second }
    }

    /**
     * The side files in [folder]'s subfolders that its playlists among [names] reach (`.disk/<disc>.sbi`), under their
     * names as listed: what a move of the whole folder takes beside its own files.
     */
    suspend fun subfolderNames(source: RomsSource, folder: ContentRef, names: List<String>, tag: String?): List<String> {
        val core = reader(tag) ?: return emptyList()
        return names.filter { Names.extensionOf(it) == "m3u" }.flatMap { n -> found(source, folder, n, core, emptyList()).map { it.second } }
            .filter { '/' in it }.distinctBy { it.lowercase() }
    }

    /** [tag]'s emulator when it reads side files. */
    private fun reader(tag: String?): CoreDescriptor? = tag?.let(CoreRegistry::forTag)?.takeIf { it.discSideFiles.isNotEmpty() }

    /** Each side file there is: the name the emulator asks for, its path as [folder] lists it, and its entry. */
    private suspend fun found(source: RomsSource, folder: ContentRef, fileName: String, core: CoreDescriptor?, set: List<String>): List<Triple<String, String, Entry>> {
        val extensions = core?.discSideFiles.orEmpty()
        if (extensions.isEmpty()) return emptyList()
        val out = ArrayList<Triple<String, String, Entry>>()
        for (disc in discs(source, folder, fileName, set)) for (name in names(disc, extensions)) {
            locate(source, folder, name)?.let { (path, entry) -> out += Triple(name, path, entry) }
        }
        return out.distinctBy { it.first.lowercase() }
    }

    /** The discs a launch of [fileName] plays, as paths below its folder: the loose [set], what an `.m3u` lists, or itself. */
    private suspend fun discs(source: RomsSource, folder: ContentRef, fileName: String, set: List<String>): List<String> = when {
        set.isNotEmpty() -> set
        Names.extensionOf(fileName) == "m3u" ->
            source.child(folder, fileName)?.let { DiscSheet.readSheet(source, it.ref) }?.let { DiscSheet.references(fileName, it) }.orEmpty()
        else -> listOf(fileName)
    }

    /** The names an emulator asks for beside [disc] (a path below the game's folder), for each of [extensions]. */
    private fun names(disc: String, extensions: Set<String>): List<String> {
        val dot = disc.lastIndexOf('.')
        val stem = if (dot > disc.lastIndexOf('/') + 1) disc.substring(0, dot) else disc
        val numbered = if (Names.extensionOf(disc) == "pbp") (1..PBP_DISCS).map { "_$it" } else emptyList()
        return extensions.flatMap { ext -> (listOf("") + numbered).map { "$stem$it.$ext" } }
    }

    /** The file at [path] below [folder] with that path as listed, each part looked up by name; null when it is not there. */
    private suspend fun locate(source: RomsSource, folder: ContentRef, path: String): Pair<String, Entry>? {
        var dir = folder
        val listed = ArrayList<String>()
        val parts = path.split('/')
        for (part in parts.dropLast(1)) {
            val sub = source.child(dir, part)?.takeIf { it.isDirectory } ?: return null
            listed += sub.name
            dir = sub.ref
        }
        val file = source.child(dir, parts.last())?.takeIf { !it.isDirectory } ?: return null
        return (listed + file.name).joinToString("/") to file
    }
}
