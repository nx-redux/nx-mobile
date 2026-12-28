package com.nxredux.mobile.library.disc

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiscSignaturesTest {
    private fun sector(at: Int = 0, text: String? = null, bytes: ByteArray? = null) = ByteArray(2048).also { s ->
        text?.encodeToByteArray()?.copyInto(s, at); bytes?.copyInto(s, at)
    }
    private fun pvd(system: String) = sector().also { s ->
        byteArrayOf(1, 'C'.code.toByte(), 'D'.code.toByte(), '0'.code.toByte(), '0'.code.toByte(), '1'.code.toByte()).copyInto(s, 0)
        system.padEnd(32).encodeToByteArray().copyInto(s, 8)
    }

    @Test fun psp_by_the_pvd_system_id() {
        assertEquals(DiscKind.PSP, DiscSignatures.identify(DataSectors(sector(), sector(), pvd("PSP GAME"))))
    }

    @Test fun sega_cd_dreamcast_and_saturn_by_sector_zero() {
        assertEquals(DiscKind.SEGACD, DiscSignatures.identify(DataSectors(sector(text = "SEGADISCSYSTEM  "), null, null)))
        assertEquals(DiscKind.DC, DiscSignatures.identify(DataSectors(sector(text = "SEGA SEGAKATANA "), null, null)))
        assertEquals(DiscKind.SATURN, DiscSignatures.identify(DataSectors(sector(text = "SEGA SEGASATURN "), null, null)))
        assertEquals("saturn", DiscKind.SATURN.consoleId)
    }

    @Test fun pc_engine_cd_by_sector_one() {
        assertEquals(DiscKind.PCE, DiscSignatures.identify(DataSectors(sector(), sector(32, "PC Engine CD-ROM SYSTEM"), null)))
    }

    @Test fun gamecube_and_wii_by_their_magic() {
        val gc = ByteArray(0x20).also { byteArrayOf(0xC2.toByte(), 0x33, 0x9F.toByte(), 0x3D).copyInto(it, 0x1C) }
        val wii = ByteArray(0x20).also { byteArrayOf(0x5D, 0x1C, 0x9E.toByte(), 0xA3.toByte()).copyInto(it, 0x18) }
        assertEquals(DiscKind.GC, DiscSignatures.nintendo(gc))
        assertEquals(DiscKind.WII, DiscSignatures.nintendo(wii))
    }

    // A cartridge .bin (a GBA header, or noise) has no disc signature.
    @Test fun a_cartridge_or_noise_is_nothing() {
        val gba = ByteArray(2048).also { "NINTENDO".encodeToByteArray().copyInto(it, 0xA0) }
        assertNull(DiscSignatures.identify(DataSectors(gba, gba, gba)))
        assertNull(DiscSignatures.identify(DataSectors(ByteArray(2048) { (it * 31).toByte() }, null, null)))
        assertNull(DiscSignatures.identify(DataSectors(null, null, null)))
        assertNull(DiscSignatures.nintendo(ByteArray(4)))
    }

    // PLAYSTATION is both consoles' system id: SYSTEM.CNF or a DVD's size says which.
    @Test fun a_playstation_disc_is_ps2_by_its_boot2_line_or_its_size() {
        val cd = pvd("PLAYSTATION").also { p -> val n = 300_000; for (i in 0..3) p[80 + i] = (n shr (8 * i)).toByte() }
        val dvd = pvd("PLAYSTATION").also { p -> val n = 2_000_000; for (i in 0..3) p[80 + i] = (n shr (8 * i)).toByte() }
        assertTrue(DiscSignatures.isPlaystation(cd)); assertFalse(DiscSignatures.isPlaystation(pvd("PSP GAME")))
        assertEquals(DiscKind.PS, DiscSignatures.playstation(cd, null))
        assertEquals(DiscKind.PS, DiscSignatures.playstation(cd, "BOOT = cdrom:\\BOOT2.EXE;1".encodeToByteArray()))
        assertEquals(DiscKind.PS2, DiscSignatures.playstation(cd, "BOOT2 = cdrom0:\\SLUS_200.62;1".encodeToByteArray()))
        assertEquals(DiscKind.PS2, DiscSignatures.playstation(dvd, null))
    }
}
