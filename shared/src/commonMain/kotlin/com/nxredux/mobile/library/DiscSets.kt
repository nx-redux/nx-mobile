package com.nxredux.mobile.library

import com.nxredux.mobile.runner.Companion
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.LoadMode

/**
 * A multi-disc game left loose with no `.m3u`: files in one folder whose names differ only by a `(Disc N)` tag
 * (`(Disk N)`, `(CD N)`, `(Disc N of M)` too), the lowest disc first. The scan writes a playlist for it beside the discs
 * ([write]), which then lists as any `.m3u`, when the emulator takes one and every disc ([playlistFits]). Where it cannot
 * (a read-only extra folder, a different `.m3u` already holding the name), a core that loads through virtual files
 * ([leadsFor]) still gets one: the lowest disc is listed, the others go with it, and the launch puts a playlist in front.
 */
object DiscSets {
    private val TAG = Regex("""\s*\((?:disc|disk|cd)\s*(\d+)(?:\s*of\s*\d+)?\)""", RegexOption.IGNORE_CASE)

    /**
     * Disc images a set can be made of: what a core opens itself from a playlist. Not an archive (the app unpacks one
     * before the core sees it) nor a disc's side file (`.sbi`, `.sub`).
     */
    private val IMAGES = setOf("chd", "cue", "iso", "bin", "img", "pbp", "ccd", "toc", "mdf", "cbn", "gdi", "cdi", "cso", "zso", "rvz", "wbfs", "gcz", "ciso", "wia", "gcm") +
        setOf("dim", "d88", "88d", "hdm", "dup", "2hd", "xdf")   // X68000 floppies: px68k puts a playlist's first two in its drives

    /** [tag]'s emulator loads an `.m3u` and every disc of [set]: the scan may write a playlist for it. */
    fun playlistFits(tag: String?, set: List<String>): Boolean {
        val core = tag?.let(CoreRegistry::forTag) ?: return false
        return "m3u" in core.extensions && set.all { Names.extensionOf(it) in core.extensions }
    }

    /** [set] with no written playlist is still one game under [tag], its lead: the core loads through virtual files. */
    fun leadsFor(tag: String?, set: List<String>): Boolean =
        playlistFits(tag, set) && CoreRegistry.forTag(tag!!)?.loadMode == LoadMode.FILE_DESCRIPTOR

    /**
     * Writes [set]'s playlist into [dir] when none of [names] (the folder's listing) holds its name and the name is
     * still free right before the write (the listing may be minutes old, or partial): nothing is ever replaced. The new
     * file's entry, or null when the name was taken or the write failed.
     */
    suspend fun write(source: RomsSource, dir: ContentRef, set: List<String>, names: Collection<String>): Entry? {
        val name = playlistName(set.first())
        if (names.any { it.equals(name, ignoreCase = true) }) return null
        if (source.child(dir, name) != null) return null
        if (!source.writeText(dir, name, set.joinToString("\n", postfix = "\n"))) return null
        return source.child(dir, name)
    }

    /** The disc number [fileName] carries, or null. */
    internal fun discNumber(fileName: String): Int? = TAG.find(Names.stripExtension(fileName))?.groupValues?.get(1)?.toIntOrNull()

    /** The playlist name a set led by [lead] loads as: its name without the disc tag, as an `.m3u`. */
    fun playlistName(lead: String): String = "${TAG.replace(Names.stripExtension(lead), "").trim()}.m3u"

    /**
     * The sets among [names] (the files a folder lists, without those a sheet loads), each in disc order with its lead
     * first; only sets of two discs or more. Only disc images ([IMAGES]) with a disc tag are in one.
     */
    fun groups(names: Collection<String>): List<List<String>> =
        names.filter { Names.extensionOf(it) in IMAGES && discNumber(it) != null }
            .groupBy { TAG.replace(it, "").lowercase() }
            .values.map { set -> set.sortedBy { discNumber(it) }.distinctBy { discNumber(it) } }
            .filter { it.size > 1 }

    /** The lowercased names among [names] that a set's lead stands for under [tag] ([leadsFor]). */
    fun hidden(names: Collection<String>, tag: String?): Set<String> =
        groups(names).filter { leadsFor(tag, it) }.flatMap { it.drop(1) }.mapTo(HashSet()) { it.lowercase() }

    /** The set [fileName] leads in [folder] under [tag] ([leadsFor]), lead first; null when it leads none. */
    suspend fun discsOf(source: RomsSource, folder: ContentRef, fileName: String, tag: String?): List<Entry>? {
        if (discNumber(fileName) == null || CoreRegistry.forTag(tag ?: return null)?.loadMode != LoadMode.FILE_DESCRIPTOR) return null
        val files = source.listChildren(folder).filter { !it.isDirectory && !Names.isHidden(it.name) }
        val loaded = DiscSheet.hiddenIn(files) { source.readHead(it.ref, DiscSheet.HEAD_BYTES) }
        val shown = files.filter { it.name.lowercase() !in loaded }
        val set = groups(shown.map { it.name }).firstOrNull { it.first().equals(fileName, ignoreCase = true) && leadsFor(tag, it) } ?: return null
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
