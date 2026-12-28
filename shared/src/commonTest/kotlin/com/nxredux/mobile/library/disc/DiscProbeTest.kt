package com.nxredux.mobile.library.disc

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal fun ps1BinBytes(): ByteArray = ByteArray(17 * 2352).also { b ->
    val at = 16 * 2352 + 24
    b[at] = 1; "CD001".encodeToByteArray().copyInto(b, at + 1); "PLAYSTATION".encodeToByteArray().copyInto(b, at + 8)
    b[0] = 0; for (i in 1..10) b[i] = 0xFF.toByte(); b[15] = 2
}

private fun ByteArray.putLe32(at: Int, v: Int) { for (i in 0..3) this[at + i] = (v ushr (8 * i)).toByte() }

/** One ISO 9660 directory record at [at]; returns its length. */
private fun ByteArray.putRecord(at: Int, name: String, lba: Int, size: Int): Int {
    val len = 33 + name.length + (if (name.length % 2 == 0) 1 else 0)
    this[at] = len.toByte(); putLe32(at + 2, lba); putLe32(at + 10, size)
    this[at + 32] = name.length.toByte()
    name.encodeToByteArray().copyInto(this, at + 33)
    return len
}

/** A 2048-byte-sector image: the volume at 16 ([system], [volume] sectors), its root at 18, SYSTEM.CNF ([cnf]) at 19. */
internal fun discIso(system: String, cnf: String? = null, volume: Int = 300_000): ByteArray = ByteArray(20 * 2048).also { b ->
    val pvd = 16 * 2048
    b[pvd] = 1; "CD001".encodeToByteArray().copyInto(b, pvd + 1); system.padEnd(32).encodeToByteArray().copyInto(b, pvd + 8)
    b.putLe32(pvd + 80, volume)
    b.putRecord(pvd + 156, "\u0000", 18, 2048)
    var at = 18 * 2048
    at += b.putRecord(at, "\u0000", 18, 2048)
    at += b.putRecord(at, "\u0001", 18, 2048)
    if (cnf != null) {
        b.putRecord(at, "SYSTEM.CNF;1", 19, cnf.length)
        cnf.encodeToByteArray().copyInto(b, 19 * 2048)
    }
}

/** An EBOOT: a PARAM.SFO holding [category] (null: none), then a DATA.PSAR starting [psar]. */
internal fun pbpBytes(category: String?, psar: String): ByteArray {
    val key = if (category != null) "CATEGORY" else "TITLE"
    val sfo = ByteArray(20 + 16 + 12 + 4).also { s ->
        "PSF".encodeToByteArray().copyInto(s, 1)
        s.putLe32(8, 36); s.putLe32(12, 48); s.putLe32(16, 1)
        s.putLe32(24, 3); s.putLe32(28, 4)
        key.encodeToByteArray().copyInto(s, 36); (category ?: "XX").encodeToByteArray().copyInto(s, 48)
    }
    val out = ByteArray(0x28 + sfo.size + psar.length)
    "PBP".encodeToByteArray().copyInto(out, 1)
    out.putLe32(0x08, 0x28); for (at in 0x0C..0x24 step 4) out.putLe32(at, 0x28 + sfo.size)
    sfo.copyInto(out, 0x28); psar.encodeToByteArray().copyInto(out, 0x28 + sfo.size)
    return out
}

/** Serves [image]'s sectors as a CHD's; [asked] counts them. */
private fun sectorsOf(image: ByteArray, asked: MutableList<Int> = ArrayList()) = ChdSectors { _, wanted ->
    asked += wanted
    wanted.map { n -> if ((n + 1) * 2048 <= image.size) image.copyOfRange(n * 2048, (n + 1) * 2048) else null }
}

class DiscProbeTest {
    private suspend fun probeOne(name: String, bytes: ByteArray, chd: ChdSectors? = null): ProbeResult {
        val src = FakeRomsSource(mapOf("d" to listOf(name)), bytes = mapOf("d/$name" to bytes))
        val dir = src.listChildren(ContentRef("d"))
        return DiscProbe(src, chd).probe(dir.single(), dir)
    }

    @Test fun a_pbp_is_ps1_by_its_category_or_its_disc_data() = runTest {
        assertEquals(ProbeResult("ps", read = true), probeOne("G.pbp", pbpBytes("ME", "PSISOIMG0000")))
        assertEquals("ps", probeOne("G.pbp", pbpBytes("ME", "")).console)
        assertEquals("ps", probeOne("G.pbp", pbpBytes(null, "PSISOIMG0000")).console)
        assertEquals("ps", probeOne("G.pbp", pbpBytes(null, "PSTITLEIMG000000")).console)   // several discs in one file
    }

    @Test fun any_other_pbp_is_psp() = runTest {
        assertEquals(ProbeResult("psp", read = true), probeOne("EBOOT.PBP", pbpBytes("EG", "NPUMDIMG")))
        assertEquals(ProbeResult("psp", read = true), probeOne("EBOOT.PBP", pbpBytes("MG", "")))   // homebrew: no DATA.PSAR
    }

    // Never left unplaced, but asked again next scan.
    @Test fun an_unreadable_pbp_is_psp_and_not_kept() = runTest {
        assertEquals(ProbeResult("psp", read = false), probeOne("G.pbp", ByteArray(4)))
        val src = FakeRomsSource(mapOf("d" to listOf("G.pbp")))
        val dir = src.listChildren(ContentRef("d"))
        assertEquals(ProbeResult("psp", read = false), DiscProbe(src).probe(dir.single(), dir))
    }

    @Test fun a_pbp_with_a_broken_category_is_psp() = runTest {
        val bytes = pbpBytes("ME", "NOT A PS1 DISC..").also { it.putLe32(0x28 + 24, Int.MAX_VALUE) }   // the entry's length
        assertEquals(ProbeResult("psp", read = true), probeOne("G.pbp", bytes))
    }

    @Test fun ps1_and_ps2_discs_by_system_cnf() = runTest {
        assertEquals("ps", probeOne("G.iso", discIso("PLAYSTATION", "BOOT = cdrom:\\SLUS_005.94;1\r\n")).console)
        assertEquals("ps2", probeOne("G.iso", discIso("PLAYSTATION", "BOOT2 = cdrom0:\\SLUS_200.62;1\r\nVER = 1.00\r\n")).console)
        assertEquals("ps2", probeOne("G.iso", discIso("PLAYSTATION", "VER = 1.00\r\nboot2=cdrom0:\\SLUS_200.62;1\r\n")).console)
        assertEquals("ps", probeOne("G.iso", discIso("PLAYSTATION")).console)                   // no SYSTEM.CNF: PS1 boots PSX.EXE
        assertEquals("ps2", probeOne("G.iso", discIso("PLAYSTATION", volume = 2_000_000)).console)   // PS1 has no DVDs
        assertEquals("psp", probeOne("G.iso", discIso("PSP GAME")).console)
    }

    @Test fun a_cd_chd_tells_ps1_from_ps2() = runTest {
        val cd = chdBytes("CHT2")
        assertEquals("ps", probeOne("G.chd", cd, sectorsOf(discIso("PLAYSTATION", "BOOT = cdrom:\\SLUS_005.94;1"))).console)
        assertEquals("ps2", probeOne("G.chd", cd, sectorsOf(discIso("PLAYSTATION", "BOOT2 = cdrom0:\\SLUS_200.62;1"))).console)
    }

    // A disc whose SYSTEM.CNF failed to read may be either: placed as before, asked again next scan.
    @Test fun a_failed_read_of_system_cnf_is_not_kept() = runTest {
        val image = discIso("PLAYSTATION", "BOOT2 = cdrom0:\\SLUS_200.62;1")
        val whole = sectorsOf(image)
        val r = probeOne("G.chd", chdBytes("CHT2")) { f, wanted -> if (19 in wanted) null else whole.read(f, wanted) }
        assertEquals(ProbeResult("ps", read = false), r)
        val damaged = probeOne("G.chd", chdBytes("CHT2")) { f, wanted -> if (19 in wanted) listOf(null) else whole.read(f, wanted) }
        assertEquals(ProbeResult("ps", read = false), damaged)   // the CHD opens, that sector does not
    }

    @Test fun a_dvd_chd_tells_psp_from_ps2() = runTest {
        val dvd = chdBytes("DVD ")
        assertEquals(ProbeResult("ps2", read = true), probeOne("G.chd", dvd, sectorsOf(discIso("PLAYSTATION"))))
        assertEquals(ProbeResult("psp", read = true), probeOne("G.chd", dvd, sectorsOf(discIso("PSP GAME"))))
        assertEquals(ProbeResult("psp", read = false), probeOne("G.chd", dvd))              // no CHD reader
        assertEquals(ProbeResult("psp", read = false), probeOne("G.chd", dvd) { _, _ -> null })   // it would not open
        assertEquals(ProbeResult("psp", read = false), probeOne("G.chd", dvd) { _, _ -> listOf(null) })   // sector 16 is damaged
    }

    @Test fun a_ps1_bin_and_its_cue() = runTest {
        val src = FakeRomsSource(mapOf("d" to listOf("G.bin", "G.cue")), texts = mapOf("d/G.cue" to "FILE \"G.bin\" BINARY\n TRACK 01 MODE2/2352\n  INDEX 01 00:00:00\n"), bytes = mapOf("d/G.bin" to ps1BinBytes()))
        val dir = src.listChildren(ContentRef("d"))
        val probe = DiscProbe(src)
        assertEquals("ps", probe.probe(dir.first { it.name == "G.bin" }, dir).console)
        assertEquals("ps", probe.probe(dir.first { it.name == "G.cue" }, dir).console)
    }

    // An m3u whose discs sit in .disk: found through the folder listing (a scan) and by path (a launch's companions).
    @Test fun an_m3u_s_disc_in_a_subfolder_is_read() = runTest {
        val src = FakeRomsSource(
            mapOf("d" to listOf("G.m3u", ".disk"), "d/.disk" to listOf("G (Disc 1).cue", "G (Disc 1).bin")),
            texts = mapOf("d/G.m3u" to ".disk\\G (Disc 1).cue\n", "d/.disk/G (Disc 1).cue" to "FILE \"G (Disc 1).bin\" BINARY\n TRACK 01 MODE2/2352\n  INDEX 01 00:00:00\n"),
            bytes = mapOf("d/.disk/G (Disc 1).bin" to ps1BinBytes()),
        )
        val dir = src.listChildren(ContentRef("d"))
        val probe = DiscProbe(src)
        val m3u = dir.first { it.name == "G.m3u" }
        assertEquals("ps", probe.probe(m3u, dir).console)
        val disk = src.listChildren(dir.first { it.name == ".disk" }.ref)
        val companions = disk.map { it.copy(name = ".disk/${it.name}") }
        assertEquals("ps", probe.probe(m3u, listOf(m3u) + companions).console)
        assertEquals(2048, probe.firstDataSector(m3u, listOf(m3u) + companions)?.size)
    }

    @Test fun saturn_disc_is_placed() = runTest {
        val sat = ByteArray(2048 * 17).also { "SEGA SEGASATURN ".encodeToByteArray().copyInto(it, 0) }
        val src = FakeRomsSource(mapOf("d" to listOf("S.iso", "M.cue")), texts = mapOf("d/M.cue" to "FILE \"gone.bin\" BINARY\n TRACK 01 MODE1/2352\n"), bytes = mapOf("d/S.iso" to sat))
        val dir = src.listChildren(ContentRef("d"))
        assertEquals("saturn", DiscProbe(src).probe(dir.first { it.name == "S.iso" }, dir).console)
    }

    @Test fun unknowns_stay_unplaced() = runTest {
        val src = FakeRomsSource(mapOf("d" to listOf("M.cue")), texts = mapOf("d/M.cue" to "FILE \"gone.bin\" BINARY\n TRACK 01 MODE1/2352\n"))
        val dir = src.listChildren(ContentRef("d"))
        assertNull(DiscProbe(src).probe(dir.first { it.name == "M.cue" }, dir).console)      // its bin is missing
    }

    @Test fun chd_by_metadata_then_by_its_sectors() = runTest {
        val gd = chdBytes("CHGD"); val cd = chdBytes("CHT2")
        val src = FakeRomsSource(mapOf("d" to listOf("D.chd", "S.chd")), bytes = mapOf("d/D.chd" to gd, "d/S.chd" to cd))
        val dir = src.listChildren(ContentRef("d"))
        val segaZero = ByteArray(2048).also { "SEGADISCSYSTEM  ".encodeToByteArray().copyInto(it, 0) }
        val probe = DiscProbe(src) { _, _ -> listOf(segaZero, null, null) }
        assertEquals("dc", probe.probe(dir.first { it.name == "D.chd" }, dir).console)
        assertEquals("segacd", probe.probe(dir.first { it.name == "S.chd" }, dir).console)
        assertNull(DiscProbe(src).probe(dir.first { it.name == "S.chd" }, dir).console)       // no CHD reader: a CD CHD stays unplaced
    }

    // A cue a Windows editor saved with a UTF-8 byte order mark: its first line is still its FILE.
    @Test fun a_cue_with_a_bom_finds_its_bin() = runTest {
        val cue = "\uFEFFFILE \"G.bin\" BINARY\n TRACK 01 MODE2/2352\n  INDEX 01 00:00:00\n"
        val src = FakeRomsSource(mapOf("d" to listOf("G.bin", "G.cue")), bytes = mapOf("d/G.cue" to cue.encodeToByteArray(), "d/G.bin" to ps1BinBytes()))
        val dir = src.listChildren(ContentRef("d"))
        assertEquals("ps", DiscProbe(src).probe(dir.first { it.name == "G.cue" }, dir).console)
    }

    // A Windows-1252 cue whose FILE differs in case and code page from the bin on disk: read as the scanner reads it.
    @Test fun a_legacy_cue_finds_its_bin() = runTest {
        val cue = "FILE \"pok\u00e9mon.BIN\" BINARY\n TRACK 01 MODE2/2352\n  INDEX 01 00:00:00\n"
        val src = FakeRomsSource(
            mapOf("d" to listOf("Pok\u00e9mon.bin", "P.cue")),
            texts = mapOf("d/P.cue" to cue.replace('\u00e9', '\uFFFD')),
            bytes = mapOf("d/P.cue" to ByteArray(cue.length) { cue[it].code.toByte() }, "d/Pok\u00e9mon.bin" to ps1BinBytes()),
        )
        val dir = src.listChildren(ContentRef("d"))
        val r = DiscProbe(src).probe(dir.first { it.name == "P.cue" }, dir)
        assertEquals("ps", r.console)
        assertEquals("Pok\u00e9mon.bin", r.data?.name)
    }
}
