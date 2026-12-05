package com.nxredux.mobile.runner

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Sharp X68000 on PX68K: its ROMs in <system>/keropi/, a zip loaded as is. */
class CoreRegistryX68000Test {
    private val px68k get() = CoreRegistry.forTag("X68000")!!

    @Test fun px68k_runs_the_x68000_folder() {
        assertEquals("libpx68k_libretro_android.so", px68k.libraryFileName)
        assertEquals("x68000", CoreRegistry.consoleOfFolder("Sharp X68000", "X68000")!!.id)
        assertEquals("x68000", CoreRegistry.consoleOfFolder("X68K Games", "X68K")!!.id)
        assertEquals("PX68K (X68000)", CoreRegistry.emulatorLabel("X68000"))
    }

    @Test fun its_bios_comes_from_keropi() {
        assertEquals("keropi", BiosFolders.subdir("X68000"))
        assertEquals(listOf("X68000"), BiosFolders.forTag("X68000"))
        val needs = CoreRegistry.requiredBios("X68000")
        assertEquals(emptyList(), BiosCheck.missing(needs, "dim", setOf("iplrom30.dat", "cgrom.dat")))
        assertEquals(listOf("cgrom.dat"), BiosCheck.missing(needs, "dim", setOf("iplrom.dat")).flatMap { it.anyOf })
        assertEquals("Sharp X68000 needs a BIOS: put iplrom.dat (or iplrom30.dat, iplromco.dat, iplromxv.dat) in Bios/X68000/",
            BiosCheck.message("X68000", needs.first()))
    }

    @Test fun a_zip_is_loaded_as_is_and_a_7z_is_unpacked() {
        assertTrue(CoreRegistry.loadsArchive("X68000", "Ys.zip"))
        assertFalse(CoreRegistry.loadsArchive("X68000", "Ys.7z"))
    }

    @Test fun a_zip_boots_with_two_disks_like_a_playlist() {
        assertEquals("Boot Only", px68k.defaultOptions["px68k_archive_floppies"])
        assertFalse("px68k_archive_floppies" in px68k.lockedOptions)
    }

    @Test fun no_cheats() {
        assertFalse(px68k.cheats)
        assertFalse("X68000" in CoreRegistry.cheatTags)
    }
}
