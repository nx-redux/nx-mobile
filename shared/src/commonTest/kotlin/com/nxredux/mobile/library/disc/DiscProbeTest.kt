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

class DiscProbeTest {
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
