package com.nxredux.mobile.library

import com.nxredux.mobile.runner.Companion
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.LoadMode

/**
 * A multi-disc game left loose with no `.m3u`: files in one folder whose names differ only by a `(Disc N)` tag
 * (`(Disk N)`, `(CD N)`, `(Disc N of M)` too), the lowest disc first. The scan writes a playlist for it beside the discs
 * ([write]), which then lists as any `.m3u`, for a console whose emulator takes one ([takesPlaylist]). Where it cannot
 * (a read-only extra folder, a different `.m3u` already holding the name), a core that loads through virtual files
 * ([appliesTo]) still gets one: the lowest disc is listed, the others go with it, and the launch puts a playlist in front.
 */
object DiscSets {
    private val TAG = Regex("""\s*\((?:disc|disk|cd)\s*(\d+)(?:\s*of\s*\d+)?\)""", RegexOption.IGNORE_CASE)

    /** [tag]'s emulator loads an `.m3u`: the scan may write one for its disc sets. */
    fun takesPlaylist(tag: String?): Boolean = tag != null && CoreRegistry.forTag(tag)?.extensions?.contains("m3u") == true

    /** A set with no written playlist is still one game under [tag]: its core loads through virtual files. */
    fun appliesTo(tag: String?): Boolean =
        tag != null && CoreRegistry.forTag(tag)?.let { "m3u" in it.extensions && it.loadMode == LoadMode.FILE_DESCRIPTOR } == true

    /**
     * Writes [set]'s playlist into [dir] when no file there holds its name (nothing is ever replaced); the new file's
     * entry, or null when one was there or the write failed.
     */
    suspend fun write(source: RomsSource, dir: ContentRef, set: List<String>): Entry? {
        val name = playlistName(set.first())
        if (source.listChildren(dir).any { it.name.equals(name, ignoreCase = true) }) return null
        if (!source.writeText(dir, name, set.joinToString("\n", postfix = "\n"))) return null
        return source.child(dir, name)
    }

    /**
     * [write] for each set among [files] (a folder's files, without the [loaded] ones a sheet loads): the sets written,
     * lead first, each with its playlist's name.
     */
    suspend fun writeAll(source: RomsSource, dir: ContentRef, files: List<Entry>, loaded: Set<String>): List<Pair<List<String>, String>> =
        groups(files.map { it.name }.filter { it.lowercase() !in loaded }).mapNotNull { set -> write(source, dir, set)?.let { set to it.name } }

    /** The disc number [fileName] carries, or null. */
    internal fun discNumber(fileName: String): Int? = TAG.find(Names.stripExtension(fileName))?.groupValues?.get(1)?.toIntOrNull()

    /** The playlist name a set led by [lead] loads as: its name without the disc tag, as an `.m3u`. */
    fun playlistName(lead: String): String = "${TAG.replace(Names.stripExtension(lead), "").trim()}.m3u"

    /**
     * The sets among [names] (the files a folder lists, without those a sheet loads), each in disc order with its lead
     * first; only sets of two discs or more. A name with no disc tag, or an `.m3u`, is in none.
     */
    fun groups(names: Collection<String>): List<List<String>> =
        names.filter { Names.extensionOf(it) != "m3u" && discNumber(it) != null }
            .groupBy { TAG.replace(it, "").lowercase() }
            .values.map { set -> set.sortedBy { discNumber(it) }.distinctBy { discNumber(it) } }
            .filter { it.size > 1 }

    /** The lowercased names among [names] that a set's lead stands for. */
    fun hidden(names: Collection<String>): Set<String> = groups(names).flatMap { it.drop(1) }.mapTo(HashSet()) { it.lowercase() }

    /** The set [fileName] leads in [folder], lead first; null when it leads none or [tag]'s core takes no virtual playlist. */
    suspend fun discsOf(source: RomsSource, folder: ContentRef, fileName: String, tag: String?): List<Entry>? {
        if (!appliesTo(tag) || discNumber(fileName) == null) return null
        val files = source.listChildren(folder).filter { !it.isDirectory && !Names.isHidden(it.name) }
        val loaded = DiscSheet.hiddenIn(files) { source.readHead(it.ref, DiscSheet.HEAD_BYTES) }
        val shown = files.filter { it.name.lowercase() !in loaded }
        val set = groups(shown.map { it.name }).firstOrNull { it.first().equals(fileName, ignoreCase = true) } ?: return null
        return set.map { name -> shown.first { it.name == name } }
    }

    /**
     * What a launch of [fileName] hands the core beside it as a set's lead: every other disc and the files each disc's
     * sheet loads. `Found(emptyList())` when it leads no set.
     */
    suspend fun companions(source: RomsSource, folder: ContentRef, fileName: String, tag: String?): CompanionLookup =
        companionsOf(source, folder, discsOf(source, folder, fileName, tag).orEmpty())

    /** [companions] of a set already found ([discsOf]); none for an empty [discs]. */
    suspend fun companionsOf(source: RomsSource, folder: ContentRef, discs: List<Entry>): CompanionLookup {
        val out = ArrayList<Companion>()
        for ((i, disc) in discs.withIndex()) {
            if (i > 0) out += Companion(disc.name, disc.ref)
            when (val tracks = DiscSheet.companions(source, folder, disc.name)) {
                is CompanionLookup.Missing -> return tracks
                is CompanionLookup.Found -> out += tracks.companions
            }
        }
        return CompanionLookup.Found(out.distinctBy { it.fileName.lowercase() })
    }

    /** The names beside [fileName] that go where it goes (a move, a sync): [companions] by name. */
    suspend fun loadedNames(source: RomsSource, folder: ContentRef, fileName: String, tag: String?): List<String> =
        (companions(source, folder, fileName, tag) as? CompanionLookup.Found)?.companions.orEmpty().map { it.fileName }
}
