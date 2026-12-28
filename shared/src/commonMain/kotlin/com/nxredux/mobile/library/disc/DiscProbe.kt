package com.nxredux.mobile.library.disc

import com.nxredux.mobile.library.DiscSheet
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.ListingUnavailable
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.tryOrAny

/**
 * A CD CHD's first data track, or a DVD CHD, read through the platform's CHD decoder: [sectors] (relative to its start) as 2048
 * bytes of user data each (null: unreadable), or null when [file] cannot be opened as a CHD.
 */
fun interface ChdSectors {
    suspend fun read(file: ContentRef, sectors: List<Int>): List<ByteArray?>?
}

/**
 * A probe's answer: the [console] (null: nothing recognised), whether the image could be [read] at all (a missing track
 * file or a failed read is not an answer to keep), and the [data] file read for a sheet (its answer depends on it).
 */
data class ProbeResult(val console: String?, val read: Boolean, val data: Entry? = null)

/**
 * Which console a disc image or a `.pbp` is, by its own bytes ([DiscSignatures], [Pbp]): a console id, or null when nothing
 * is recognised. Reads a few sectors through [RomsSource.readRange]; a CD or DVD CHD needs [chd] (without it only a GD CHD
 * is placed for good, by its metadata). Never throws.
 */
class DiscProbe(private val source: RomsSource, private val chd: ChdSectors? = null) {
    /**
     * [file]'s console, with whether [file] (and the data file a sheet names) could be read; [dir] is its folder's
     * listing (a cue's, gdi's or m3u's files are found there, [named]).
     */
    suspend fun probe(file: Entry, dir: List<Entry>): ProbeResult =
        tryOrAny({ ProbeResult(null, read = false) }) { resultOf(file, dir, followM3u = true) }

    /** [at]: the folder below [dir] that [file] is in (`.disk/`, an m3u's disc in a subfolder), where its sheet's names start. */
    private suspend fun resultOf(file: Entry, dir: List<Entry>, followM3u: Boolean, at: String = ""): ProbeResult = when (Names.extensionOf(file.name)) {
        "iso" -> {
            val head = source.readRange(file.ref, 0, 0x20) ?: return UNREAD
            DiscSignatures.nintendo(head)?.let { ProbeResult(it.consoleId, read = true) } ?: sectorsOf(file.ref, DiscImages.rawTrack(file.name, ByteArray(0)), null)
        }
        "bin", "img" -> source.readRange(file.ref, 0, 16)?.let { sectorsOf(file.ref, DiscImages.rawTrack(file.name, it), null) } ?: UNREAD
        "cue" -> sheet(file, dir, at) { DiscImages.cueTrack(it) }
        "gdi" -> sheet(file, dir, at) { DiscImages.gdiTrack(it) }
        "chd" -> chdResult(file.ref)
        "pbp" -> Pbp.isPs1 { at, length -> source.readRange(file.ref, at, length) }
            .let { ps1 -> ProbeResult((if (ps1 == true) DiscKind.PS else DiscKind.PSP).consoleId, read = ps1 != null) }
        "m3u" -> {
            val text = if (followM3u) DiscSheet.readSheet(source, file.ref) ?: return UNREAD else return ProbeResult(null, read = true)
            val path = DiscSheet.references(file.name, text).firstOrNull() ?: return UNREAD
            val first = named(dir, path) ?: return UNREAD
            resultOf(first, dir, followM3u = false, at = folderOf(path)).let { it.copy(data = it.data ?: first) }
        }
        else -> ProbeResult(null, read = true)
    }

    /** A cue or gdi: its [track] file, found in [dir] below [at], read from the track's start. */
    private suspend fun sheet(file: Entry, dir: List<Entry>, at: String, track: (String) -> DataTrack?): ProbeResult {
        val text = DiscSheet.readSheet(source, file.ref) ?: return UNREAD
        val t = track(text) ?: return ProbeResult(null, read = true)   // no data track: an answer
        val data = DiscSheet.below(t.file)?.let { named(dir, at + it) } ?: return UNREAD   // its file is not there (yet)
        return sectorsOf(data.ref, t, data)
    }

    private suspend fun chdResult(ref: ContentRef): ProbeResult {
        val head = source.readHead(ref, CHD_HEAD) ?: return UNREAD
        return when (ChdHeader.media(head)) {
            ChdMedia.GD -> ProbeResult(DiscKind.DC.consoleId, read = true)
            ChdMedia.DVD -> {
                // PSP when nothing says PS2 or it cannot be read, so it is never left unassigned.
                val s = chd?.read(ref, listOf(16)) ?: return ProbeResult(DiscKind.PSP.consoleId, read = false)
                ProbeResult((if (DiscSignatures.isPlaystation(s.firstOrNull())) DiscKind.PS2 else DiscKind.PSP).consoleId, read = true)
            }
            ChdMedia.CD -> {
                val reader = chd ?: return UNREAD   // no decoder here: ask again where there is one
                val s = reader.read(ref, listOf(0, 1, 16)) ?: return UNREAD
                kindOf(DataSectors(s.getOrNull(0), s.getOrNull(1), s.getOrNull(2)), null) { n -> reader.read(ref, listOf(n.toInt()))?.let { it.firstOrNull() ?: MISSING } }
            }
            else -> ProbeResult(null, read = true)
        }
    }

    /** Sectors 0, 1 and 16 of [t] in [ref]; a sector past the end reads as missing, a failed open as unread. */
    private suspend fun sectorsOf(ref: ContentRef, t: DataTrack, data: Entry?): ProbeResult {
        suspend fun read(n: Long): ByteArray? = source.readRange(ref, t.start + n * t.sectorSize + t.dataOffset, 2048)
        val head = listOf(0L, 1L, 16L).map { read(it) }
        val s = head.map { b -> b?.takeIf { it.size == 2048 } }
        val r = kindOf(DataSectors(s[0], s[1], s[2]), data, ::read)
        return if (r.console == null && head.any { it == null }) UNREAD.copy(data = data) else r
    }

    /**
     * The console of a disc with [d]'s sectors; a PlayStation one's SYSTEM.CNF is read through [sector] (null: a failed
     * read, short: past the end). Not [ProbeResult.read] when that failed: PS1 is then only a guess.
     */
    private suspend fun kindOf(d: DataSectors, data: Entry?, sector: suspend (Long) -> ByteArray?): ProbeResult {
        val pvd = d.s16
        if (pvd == null || !DiscSignatures.isPlaystation(pvd)) return ProbeResult(DiscSignatures.identify(d)?.consoleId, read = true, data = data)
        var failed = false
        val cnf = if (DiscSignatures.isDvd(pvd)) null else Iso9660.rootFileHead(pvd, "SYSTEM.CNF") { n ->
            sector(n).also { if (it == null) failed = true }
        }
        return ProbeResult(DiscSignatures.playstation(pvd, cnf).consoleId, read = !failed, data = data)
    }

    /**
     * The 2048 bytes of user data in sector 0 of [file]'s first data track (a disc's header: Sega CD's IP, with its
     * region), as [probe] finds the track: a bare iso/bin/img, a cue's first data track, a CD CHD's, an m3u's first disc.
     * Null when it cannot be read, has no data track, or is not a CD image. Never throws.
     */
    suspend fun firstDataSector(file: Entry, dir: List<Entry>): ByteArray? =
        tryOrAny({ null }) { sector0(file, dir, followM3u = true) }

    private suspend fun sector0(file: Entry, dir: List<Entry>, followM3u: Boolean, at: String = ""): ByteArray? = when (Names.extensionOf(file.name)) {
        "iso" -> sector0Of(file.ref, DiscImages.rawTrack(file.name, ByteArray(0)))
        "bin", "img" -> source.readRange(file.ref, 0, 16)?.let { sector0Of(file.ref, DiscImages.rawTrack(file.name, it)) }
        "cue" -> DiscSheet.readSheet(source, file.ref)?.let(DiscImages::cueTrack)
            ?.let { t -> DiscSheet.below(t.file)?.let { named(dir, at + it) }?.let { sector0Of(it.ref, t) } }
        "chd" -> source.readHead(file.ref, CHD_HEAD)?.takeIf { ChdHeader.media(it) == ChdMedia.CD }?.let { chd?.read(file.ref, listOf(0))?.firstOrNull() }
        "m3u" -> if (!followM3u) null else DiscSheet.readSheet(source, file.ref)
            ?.let { DiscSheet.references(file.name, it).firstOrNull() }?.let { p -> named(dir, p)?.let { sector0(it, dir, followM3u = false, at = folderOf(p)) } }
        else -> null
    }

    private suspend fun sector0Of(ref: ContentRef, t: DataTrack): ByteArray? =
        source.readRange(ref, t.start + t.dataOffset, 2048)?.takeIf { it.size == 2048 }

    /**
     * [name], a path below [dir], as a launch finds it ([DiscSheet.Listing]: any case, or another code page's spelling):
     * listed under that path (a launch's companions are), else in its subfolders, found in [dir] and listed.
     */
    private suspend fun named(dir: List<Entry>, name: String): Entry? {
        DiscSheet.Listing(dir.filter { !it.isDirectory }).find(name)?.let { return it }
        var listing = dir
        val parts = name.split('/')
        for (part in parts.dropLast(1)) {
            val sub = listing.firstOrNull { it.isDirectory && it.name.equals(part, ignoreCase = true) } ?: return null
            listing = try { source.listChildren(sub.ref) } catch (e: ListingUnavailable) { return null }
        }
        return if (parts.size == 1) null else DiscSheet.Listing(listing.filter { !it.isDirectory }).find(parts.last())
    }

    private fun folderOf(path: String): String = path.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }

    private companion object {
        /** A CHD's header and the metadata chained from it (chdman writes it right after the 124-byte header). */
        const val CHD_HEAD = 64 * 1024
        val UNREAD = ProbeResult(null, read = false)
        val MISSING = ByteArray(0)
    }
}
