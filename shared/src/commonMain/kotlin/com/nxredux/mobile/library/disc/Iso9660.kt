package com.nxredux.mobile.library.disc

import com.nxredux.mobile.storage.Bytes

/** ISO 9660 directory records (§9.1), over sectors of 2048 bytes. */
object Iso9660 {
    const val SECTOR = 2048
    /** A directory past this many sectors is not one a game disc has. */
    private const val MAX_DIR_SECTORS = 64

    /** A file or directory: its first sector and its size in bytes. */
    class Extent(val lba: Long, val size: Long) {
        /** The sectors of a directory; none when its size is no directory's. */
        val dirSectors: LongRange get() = ((size + SECTOR - 1) / SECTOR).let { n -> if (n in 1..MAX_DIR_SECTORS) lba until lba + n else LongRange.EMPTY }
    }

    /** The root directory a primary volume descriptor names; null when [pvd] is cut short. */
    fun root(pvd: ByteArray): Extent? = if (pvd.size < 190) null else Extent(Bytes.le32(pvd, 156 + 2), Bytes.le32(pvd, 156 + 10))

    /** The entry named [name] (any case, its `;1` version dropped) in [block], one sector of a directory. */
    fun entryIn(block: ByteArray, name: String): Extent? {
        var p = 0
        while (p < block.size) {
            val len = block[p].toInt() and 0xFF
            if (len == 0) return null   // records never cross a sector; the rest of this one is padding
            if (p + 33 > block.size || p + len > block.size) return null
            val nameLen = block[p + 32].toInt() and 0xFF
            if (p + 33 + nameLen <= block.size && block.decodeToString(p + 33, p + 33 + nameLen).substringBefore(';').equals(name, ignoreCase = true)) {
                return Extent(Bytes.le32(block, p + 2), Bytes.le32(block, p + 10))
            }
            p += len
        }
        return null
    }

    /** The first sector of the root directory's file [name], on the disc of [pvd]; null when it is not there or not read. */
    suspend fun rootFileHead(pvd: ByteArray, name: String, sector: suspend (Long) -> ByteArray?): ByteArray? {
        for (n in root(pvd)?.dirSectors ?: return null) {
            entryIn(sector(n) ?: return null, name)?.let { return sector(it.lba) }
        }
        return null
    }
}
