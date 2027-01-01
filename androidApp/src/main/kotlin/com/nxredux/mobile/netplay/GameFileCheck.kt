package com.nxredux.mobile.netplay

import com.nxredux.mobile.runner.DiscRegion
import com.nxredux.mobile.runner.SegaCdBios
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.zip.CRC32

/**
 * The check values of a same-screen session's game and BIOS files ([GameCheck]), the same bytes as the handheld's
 * (nx-redux wiz_game_check.c): CRC-32s, a zip's from its directory, so nothing is unpacked.
 */
internal object GameFileCheck {
    const val NEOGEO = "neogeo.zip"

    /** A bigger game file gets no value: it would be read whole. The largest cartridge (N64) is 64 MiB. */
    private const val ROM_MAX = 64L * 1024 * 1024
    private const val FDS_BIOS = "disksys.rom"
    private const val FDS_BIOS_SIZE = 8192L

    /** What starts a disc game: not the whole game, or the same disc has another value as a .chd. */
    private val DISC_IMAGES = setOf("cue", "iso", "img", "ccd", "mdf", "toc", "cbn", "m3u", "pbp", "gdi", "cdi")

    /** Each region's names, in the order of the pairs in [bios]: US, EU, JP. */
    private val SEGA_CD_BIOS = listOf(DiscRegion.US, DiscRegion.EU, DiscRegion.JP).map(SegaCdBios::stems)
    /** 201-p1.p1, 268-c1c.c1: a dash, then the letter the extension starts with. */
    private val NEOGEO_FILE = Regex("""^[^-]*-([pscmv]).*\.\1[0-9][^.]*$""", RegexOption.IGNORE_CASE)

    private fun extension(name: String) = name.substringAfterLast('/').substringAfterLast('.', "").lowercase()

    /**
     * 4 hex digits that are the same for the same game file, zipped or not; null when there is none: an arcade set (its
     * file name is its version), a disc image other than .chd, a .7z, or a file over [ROM_MAX].
     */
    fun rom(core: String, name: String, file: FileChannel): String? {
        if (core == "fbneo") return null
        val ext = extension(name)
        if (ext == "chd") return chd(file)
        if (core == NetplayCores.GGPO_CORE || ext == "7z" || ext in DISC_IMAGES) return null
        val crc = if (ext == "zip") {
            val rom = largest(file)?.takeIf { it.size <= ROM_MAX } ?: return null
            if (extension(rom.name).let { it == "chd" || it in DISC_IMAGES }) return null
            rom.crc
        } else {
            if (file.size() !in 1..ROM_MAX) return null
            crc(file, ROM_MAX) ?: return null
        }
        return "%04x".format(crc and 0xFFFF)
    }

    /** The start of the raw data's SHA-1 in a version 5 .chd's header; null when it holds none. */
    private fun chd(file: FileChannel): String? {
        val h = read(file, 0, 124) ?: return null
        if (String(h, 0, 8, Charsets.ISO_8859_1) != "MComprHD" || ByteBuffer.wrap(h).getInt(12) != 5) return null
        if ((64 until 84).all { h[it] == 0.toByte() }) return null
        return "%02x%02x".format(h[64], h[65])
    }

    /** [core] opens a BIOS for the game [name]: a Sega CD disc, a Famicom disk, a Neo Geo set. */
    fun needsBios(core: String, name: String, file: FileChannel): Boolean {
        val ext = extension(name)
        return when (core) {
            "picodrive", "genesis_plus_gx" -> ext == "chd" || ext in DISC_IMAGES
            "fceumm" -> ext == "fds" || (ext == "zip" && largest(file)?.let { extension(it.name) } == "fds")
            "fbneo" -> ext == "zip" && entries(file).orEmpty().any { NEOGEO_FILE.matches(it.name) }
            else -> false
        }
    }

    /** The files [bios] may read, as the import's names to look up. */
    fun biosNames(core: String): List<String> = when (core) {
        "picodrive" -> SEGA_CD_BIOS.flatten().flatMap { listOf("$it.bin", "$it.zip") }
        "genesis_plus_gx" -> SEGA_CD_BIOS.map { "${it.last()}.bin" }
        "fceumm" -> listOf(FDS_BIOS)
        "fbneo" -> listOf(NEOGEO)
        else -> emptyList()
    }

    /**
     * 3 pairs of hex digits for the BIOS files [core] opens in [systemDir], for a game that [needsBios]; null when none is
     * there. [beside]: the sum of the neogeo.zip beside an arcade game, which FBNeo takes first.
     */
    fun bios(core: String, systemDir: File, beside: Long?): String? = when (core) {
        "picodrive", "genesis_plus_gx" -> {
            val crcs = SEGA_CD_BIOS.map { names -> segaCdBios(systemDir, names, core == "picodrive") }
            if (crcs.all { it == null }) null else crcs.joinToString("") { crc -> crc?.let { "%02x".format(it and 0xFF) } ?: "--" }
        }
        "fceumm" -> open(File(systemDir, FDS_BIOS)) { crc(it, FDS_BIOS_SIZE) }?.let(::pairs)
        "fbneo" -> (beside ?: open(File(systemDir, "fbneo/$NEOGEO"), ::crcSum) ?: open(File(systemDir, NEOGEO), ::crcSum))?.let(::pairs)
        else -> null
    }

    private fun pairs(crc: Long) = "%06x".format(crc and 0xFFFFFF)

    private fun segaCdBios(dir: File, names: List<String>, picodrive: Boolean): Long? {
        if (!picodrive) return open(File(dir, "${names.last()}.bin")) { crc(it, ROM_MAX) }
        return names.firstNotNullOfOrNull { n ->
            open(File(dir, "$n.bin")) { crc(it, ROM_MAX) } ?: open(File(dir, "$n.zip")) { largest(it)?.crc }
        }
    }

    /** The sum of every file's CRC-32 in a zip; null when it is not one. */
    fun crcSum(file: FileChannel): Long? = entries(file)?.sumOf { it.crc }?.and(0xFFFFFFFFL)

    private fun <T> open(file: File, block: (FileChannel) -> T?): T? = try {
        if (file.isFile) file.inputStream().channel.use(block) else null
    } catch (_: IOException) {
        null
    }

    /** The CRC-32 of [file]'s first [max] bytes; null when it is empty. */
    private fun crc(file: FileChannel, max: Long): Long? {
        val crc = CRC32()
        val buf = ByteBuffer.allocate(256 * 1024)
        var at = 0L
        while (at < max) {
            buf.clear().limit(minOf(buf.capacity().toLong(), max - at).toInt())
            val n = file.read(buf, at)
            if (n <= 0) break
            crc.update(buf.array(), 0, n)
            at += n
        }
        return crc.value.takeIf { at > 0 }
    }

    private class Entry(val name: String, val crc: Long, val size: Long)

    /** The zip's largest file (the first of equal ones), macOS's `._` companions left out. */
    private fun largest(file: FileChannel): Entry? =
        entries(file)?.filter { !it.name.substringAfterLast('/').startsWith("._") }?.maxByOrNull { it.size }?.takeIf { it.size > 0 }

    /** The files in the zip's directory, without folders; null when it is not a plain zip (a Zip64 included). */
    private fun entries(file: FileChannel): List<Entry>? {
        val size = file.size()
        val tail = read(file, maxOf(0, size - TAIL_MAX), minOf(size, TAIL_MAX).toInt())?.let(::little) ?: return null
        val end = (tail.capacity() - END_LEN downTo 0).firstOrNull { tail.getInt(it) == END_MARK } ?: return null
        val dirLen = tail.getInt(end + 12).toLong() and 0xFFFFFFFFL
        val dirAt = tail.getInt(end + 16).toLong() and 0xFFFFFFFFL
        if (dirLen > DIR_MAX || dirAt + dirLen > size) return null
        val dir = little(read(file, dirAt, dirLen.toInt()) ?: return null)
        val out = ArrayList<Entry>()
        var at = 0
        while (at + ENTRY_LEN <= dir.capacity()) {
            if (dir.getInt(at) != ENTRY_MARK) return null
            fun len(offset: Int) = dir.getShort(at + offset).toInt() and 0xFFFF
            val next = at + ENTRY_LEN + len(28) + len(30) + len(32)
            if (next > dir.capacity()) return null
            val name = String(dir.array(), at + ENTRY_LEN, len(28), Charsets.ISO_8859_1)
            if (!name.endsWith('/')) out += Entry(name, dir.getInt(at + 16).toLong() and 0xFFFFFFFFL, dir.getInt(at + 24).toLong() and 0xFFFFFFFFL)
            at = next
        }
        return out
    }

    private fun little(b: ByteArray): ByteBuffer = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)

    /** [length] bytes from [at]; null when the file ends before. */
    private fun read(file: FileChannel, at: Long, length: Int): ByteArray? {
        val buf = ByteBuffer.allocate(length)
        while (buf.hasRemaining()) if (file.read(buf, at + buf.position()) <= 0) return null
        return buf.array()
    }

    private const val END_MARK = 0x06054b50
    private const val ENTRY_MARK = 0x02014b50
    private const val END_LEN = 22
    private const val ENTRY_LEN = 46
    private const val TAIL_MAX = 22L + 0xFFFF
    private const val DIR_MAX = 16L * 1024 * 1024
}
