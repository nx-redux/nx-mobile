package com.nxredux.mobile.netplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** The values the handheld computes for the same files (nx-redux test_wiz_game_check.c has the same cases). */
class GameFileCheckTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun file(name: String, data: ByteArray) = File(tmp.root, name).apply { parentFile!!.mkdirs(); writeBytes(data) }
    private fun file(name: String, text: String) = file(name, text.encodeToByteArray())
    private fun zip(name: String, vararg entries: Pair<String, String>, comment: String? = null) = File(tmp.root, name).apply {
        parentFile!!.mkdirs()
        ZipOutputStream(outputStream()).use { z ->
            comment?.let(z::setComment)
            entries.forEach { (n, text) -> z.putNextEntry(ZipEntry(n)); z.write(text.encodeToByteArray()); z.closeEntry() }
        }
    }

    private fun crc(data: ByteArray) = CRC32().apply { update(data) }.value
    private fun crc(text: String) = crc(text.encodeToByteArray())
    private fun rom(core: String, f: File) = f.inputStream().channel.use { GameFileCheck.rom(core, f.name, it) }

    /** As AndroidNetplay does: the neogeo.zip beside the game first. */
    private fun bios(core: String, f: File): String? {
        if (!f.inputStream().channel.use { GameFileCheck.needsBios(core, f.name, it) }) return null
        val beside = File(f.parentFile, GameFileCheck.NEOGEO).takeIf { core == "fbneo" && it.isFile }
        return GameFileCheck.bios(core, File(tmp.root, "Bios"), beside?.inputStream()?.channel?.use(GameFileCheck::crcSum))
    }

    @Test fun a_game_has_the_same_value_however_it_is_packed() {
        // the CRC-32 check value every implementation agrees on is cbf43926
        assertEquals("3926", rom("snes9x", file("a.sfc", "123456789")))
        assertEquals("3926", rom("snes9x", zip("a.zip", "readme.txt" to "hi", "a.sfc" to "123456789", "__MACOSX/._a.sfc" to "longer than the game")))
        assertEquals("3926", rom("snes9x", zip("comment.ZIP", "a.sfc" to "123456789", comment = "a comment after the directory")))
        assertEquals("%04x".format(crc("another version") and 0xFFFF), rom("snes9x", file("b.sfc", "another version")))
    }

    @Test fun files_that_cannot_be_compared_have_no_value() {
        assertNull(rom("fbneo", zip("set.zip", "a.bin" to "123456789")))   // an arcade set's name is its version
        assertNull(rom("picodrive", file("d.cue", "123456789")))
        assertNull(rom("picodrive", zip("disc.zip", "d.iso" to "123456789")))
        assertNull(rom("snes9x", file("a.7z", "123456789")))
        assertNull(rom("snes9x", file("bad.zip", "PK not a zip, really not a zip")))
        assertNull(rom("snes9x", file("empty.sfc", "")))
        val big = File(tmp.root, "big.n64")
        RandomAccessFile(big, "rw").use { it.setLength(64L * 1024 * 1024 + 1) }   // sparse
        assertNull(rom("mupen64plus_next", big))
    }

    @Test fun a_chd_has_its_headers_sum() {
        fun chd(version: Byte, sum: Boolean) = ByteArray(124).also {
            "MComprHD".encodeToByteArray().copyInto(it)
            it[15] = version
            if (sum) { it[64] = 0xab.toByte(); it[65] = 0x0c }
        }
        assertEquals("ab0c", rom("flycast", file("d.chd", chd(5, sum = true))))
        assertEquals("ab0c", rom("pcsx_rearmed", file("d.chd", chd(5, sum = true))))
        assertNull(rom("flycast", file("raw.chd", chd(5, sum = false))))
        assertNull(rom("flycast", file("old.chd", chd(4, sum = true))))
        assertNull(rom("flycast", file("short.chd", "MComprHD")))
    }

    @Test fun a_sega_cd_game_has_one_pair_per_region() {
        val disc = file("d.chd", "disc"); val sheet = file("d.cue", "disc")
        assertNull(bios("picodrive", disc))
        file("Bios/bios_CD_U.bin", "us bios"); file("Bios/bios_CD_J.bin", "jp bios")
        fun pair(text: String) = "%02x".format(crc(text) and 0xFF)
        val known = pair("us bios") + "--" + pair("jp bios")
        assertEquals(known, bios("picodrive", disc))
        assertEquals(known, bios("genesis_plus_gx", sheet))
        assertNull(bios("genesis_plus_gx", file("a.md", "a cartridge needs none")))
        // picodrive takes its other names first, zipped too; Genesis Plus GX knows one
        zip("Bios/us_scd1_9210.zip", "bios.bin" to "us bios model 1")
        assertEquals(known, bios("genesis_plus_gx", sheet))
        assertEquals(pair("us bios model 1") + "--" + pair("jp bios"), bios("picodrive", disc))
    }

    @Test fun a_famicom_disk_game_has_the_first_8_kb_of_its_bios() {
        val disk = file("g.fds", "disk")
        assertNull(bios("fceumm", disk))
        val data = ByteArray(8192 + 16) { 'f'.code.toByte() }
        file("Bios/disksys.rom", data)
        val want = "%06x".format(crc(data.copyOf(8192)) and 0xFFFFFF)
        assertEquals(want, bios("fceumm", disk))
        assertEquals(want, bios("fceumm", zip("g.zip", "g.fds" to "disk")))
        assertNull(bios("fceumm", file("a.nes", "a cartridge")))
    }

    @Test fun a_neo_geo_game_has_the_sum_of_its_bios_set_in_any_order() {
        val mslug = zip("mslug.zip", "201-p1.p1" to "p", "201-c1.c1" to "c")
        assertNull(bios("fbneo", mslug))
        zip("Bios/neogeo.zip", "sp-s2.sp1" to "one", "sm1.sm1" to "two")
        val want = "%06x".format((crc("one") + crc("two")) and 0xFFFFFF)
        assertEquals(want, bios("fbneo", mslug))
        assertNull(bios("fbneo", zip("sf2.zip", "sf2e_30g.11e" to "p", "buf1" to "b")))
        zip("neogeo.zip", "sm1.sm1" to "three")   // beside the game: FBNeo takes it first
        assertEquals("%06x".format(crc("three") and 0xFFFFFF), bios("fbneo", mslug))
        File(tmp.root, "neogeo.zip").delete(); File(tmp.root, "Bios/neogeo.zip").delete()
        zip("Bios/fbneo/neogeo.zip", "sm1.sm1" to "two", "sp-s2.sp1" to "one")
        assertEquals(want, bios("fbneo", mslug))
    }
}
