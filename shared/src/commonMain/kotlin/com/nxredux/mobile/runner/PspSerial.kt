package com.nxredux.mobile.runner

import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.disc.Iso9660
import com.nxredux.mobile.library.disc.Iso9660.Extent
import com.nxredux.mobile.storage.Bytes

/**
 * A PSP game's serial ("ULUS-10466"), the id libretro's PSP cheat files carry in brackets (`Tekken 6 [US] [ULUS-10466].cht`).
 * A UMD image names it in `UMD_DATA.BIN` at the disc root ("ULUS-10466|…"), and `PSP_GAME/PARAM.SFO` holds it as
 * DISC_ID ("ULUS10466"); an EBOOT (`.pbp`) carries the PARAM.SFO at the offset its header gives. Pure parsing over a
 * reader of the image's bytes; the platform opens the file (and inflates a `.cso` into that reader).
 */
object PspSerial {
    private const val SECTOR = 2048L
    private const val PVD_LBA = 16L
    private val SERIAL = Regex("^([A-Z]{4})-?([0-9]{5})$")

    /** Extensions the platform can hand a reader for: plain and CISO-compressed images, and EBOOTs. */
    val READABLE = setOf("iso", "cso", "pbp")

    fun readable(fileName: String): Boolean = Names.extensionOf(fileName, dotFile = true) in READABLE

    /** "ULUS10466" or "ulus-10466" → "ULUS-10466"; null when it is no serial. */
    fun normalise(raw: String): String? {
        val m = SERIAL.find(raw.trim().uppercase()) ?: return null
        return "${m.groupValues[1]}-${m.groupValues[2]}"
    }

    /**
     * The serial of an ISO 9660 image whose bytes [read] returns (offset, length; null or short past the end):
     * `UMD_DATA.BIN`, else `PSP_GAME/PARAM.SFO`'s DISC_ID. Null when neither is found.
     */
    fun fromIso(read: (offset: Long, length: Int) -> ByteArray?): String? {
        val pvd = read(PVD_LBA * SECTOR, SECTOR.toInt())?.takeIf { it.size >= 190 } ?: return null
        if (pvd[0].toInt() != 1 || pvd.decodeToString(1, 6) != "CD001") return null
        val root = Iso9660.root(pvd) ?: return null
        find(read, root, "UMD_DATA.BIN")?.let { umd ->
            val text = read(umd.lba * SECTOR, minOf(umd.size, 64L).toInt())?.decodeToString() ?: return@let
            normalise(text.substringBefore('|'))?.let { return it }
        }
        val game = find(read, root, "PSP_GAME") ?: return null
        val sfo = find(read, game, "PARAM.SFO") ?: return null
        if (sfo.size > 64 * 1024) return null
        return read(sfo.lba * SECTOR, sfo.size.toInt())?.let(::fromSfo)
    }

    /** The serial of an EBOOT whose bytes [read] returns (its PARAM.SFO lies between the first two header offsets). */
    fun fromPbp(read: (offset: Long, length: Int) -> ByteArray?): String? {
        val head = read(0, 0x28)?.takeIf { it.size >= 0x28 } ?: return null
        if (head[0].toInt() != 0 || head.decodeToString(1, 4) != "PBP") return null
        val start = Bytes.le32(head, 0x08)
        val end = Bytes.le32(head, 0x0C)
        if (end <= start || end - start > 64 * 1024) return null
        return read(start, (end - start).toInt())?.let(::fromSfo)
    }

    /** DISC_ID from a PARAM.SFO. */
    fun fromSfo(sfo: ByteArray): String? = sfoString(sfo, "DISC_ID")?.let(::normalise)

    /** [name]'s text in a PARAM.SFO (psdevwiki: a key table and a data table, entries of 16 bytes after a 20-byte header). */
    fun sfoString(sfo: ByteArray, name: String): String? {
        if (sfo.size < 20 || sfo.decodeToString(1, 4) != "PSF" || sfo[0].toInt() != 0) return null
        val keys = Bytes.le32(sfo, 8).toInt()
        val data = Bytes.le32(sfo, 12).toInt()
        val count = Bytes.le32(sfo, 16).toInt()
        for (i in 0 until minOf(count, 256)) {
            val e = 20 + i * 16
            if (e + 16 > sfo.size) return null
            val keyAt = keys + Bytes.le16(sfo, e)
            val key = cString(sfo, keyAt) ?: continue
            if (key != name) continue
            val len = Bytes.le32(sfo, e + 4).toInt()
            val at = data + Bytes.le32(sfo, e + 12).toInt()
            if (at < 0 || len <= 0 || len > sfo.size - at) return null
            return sfo.decodeToString(at, at + len).trimEnd('\u0000')
        }
        return null
    }

    /** The entry named [name] in the directory [dir]. */
    private fun find(read: (Long, Int) -> ByteArray?, dir: Extent, name: String): Extent? {
        for (n in dir.dirSectors) {
            val block = read(n * SECTOR, SECTOR.toInt()) ?: return null
            Iso9660.entryIn(block, name)?.let { return it }
        }
        return null
    }

    private fun cString(b: ByteArray, at: Int): String? {
        if (at < 0 || at >= b.size) return null
        var end = at
        while (end < b.size && b[end].toInt() != 0) end++
        return b.decodeToString(at, end)
    }
}
