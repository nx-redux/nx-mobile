package com.nxredux.mobile.library

import com.nxredux.mobile.runner.ContentRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class LibraryScannerOutsideTest {
    // A home's games outside Roms are found as an extra folder's are; Bios, Saves and Collections are not walked.
    @Test fun games_outside_roms_are_found_and_the_home_folders_skipped() = runTest {
        val src = FakeRomsSource(mapOf(
            "H" to listOf("Roms", "Bios", "Saves", "Collections", "Game Boy Advance", "notes.txt", "README.md", "Tetris.gb"),
            "H/Roms" to listOf("Game Boy (GB)"), "H/Roms/Game Boy (GB)" to listOf("Zelda.gb"),
            "H/Bios" to listOf("GBA"), "H/Bios/GBA" to listOf("gba_bios.bin", "Bios.gba"),
            "H/Saves" to listOf("GBA"), "H/Saves/GBA" to listOf("Kirby.sav", "Kirby.gba"),
            "H/Collections" to listOf("Favs.txt"),
            "H/Game Boy Advance" to listOf("Kirby.gba", "readme.md"),
        ))
        val files = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap())
        assertEquals(setOf("Tetris.gb" to "GB", "Kirby.gba" to "GBA"), files.filter { it.tag != null }.map { it.entry.name to it.tag }.toSet())
        assertEquals(setOf("", "Game Boy Advance"), files.map { it.relativeDir }.toSet())
    }

    // In Roms, a folder not named "<Console (TAG)>" and a file beside the folders are outside a console folder too.
    @Test fun games_in_a_plain_roms_folder_are_found() = runTest {
        val src = FakeRomsSource(mapOf(
            "H" to listOf("Roms", "Loose"),
            "H/Roms" to listOf("Game Boy (GB)", "GBA", "bios", "Tetris.gb", ".media"), "H/Roms/bios" to listOf("x.gb"),
            "H/Roms/Game Boy (GB)" to listOf("Zelda.gb"), "H/Roms/.media" to listOf("x.gb"),
            "H/Roms/GBA" to listOf("Kirby.gba", "gba_bios.bin", "readme.md", "Hacks"), "H/Roms/GBA/Hacks" to listOf("Mother 3.gba"),
            "H/Loose" to listOf("Pokemon.gb"),
        ))
        suspend fun found(romsOnly: Boolean) = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap(), romsOnly)
            .filter { it.tag != null }.map { "${it.relativeDir}/${it.entry.name}" to it.tag }.toSet()
        val inRoms = setOf("Roms/Tetris.gb" to "GB", "Roms/GBA/Kirby.gba" to "GBA", "Roms/GBA/Hacks/Mother 3.gba" to "GBA")
        assertEquals(inRoms, found(romsOnly = true))
        assertEquals(inRoms + ("Loose/Pokemon.gb" to "GB"), found(romsOnly = false))
    }

    // A home at a card's root: the handheld's own folders (Emus, Tools ...), Android's and dot folders are not walked.
    @Test fun a_card_roots_system_and_handheld_folders_are_skipped() = runTest {
        val src = FakeRomsSource(mapOf(
            "H" to listOf("Roms", "Emus", "Tools", "Cheats", "Overlays", "Android", "DCIM", ".userdata", "Loose"),
            "H/Roms" to emptyList(),
            "H/Emus" to listOf("GBA.pak"), "H/Emus/GBA.pak" to listOf("test.gba"),
            "H/Tools" to listOf("tool.gb"), "H/Cheats" to listOf("x.gba"), "H/Overlays" to listOf("o.gb"),
            "H/Android" to listOf("data"), "H/Android/data" to listOf("a.gba"),
            "H/DCIM" to listOf("b.gb"), "H/.userdata" to listOf("c.gb"),
            "H/Loose" to listOf("Tetris.gb"),
        ))
        val files = LibraryScanner(src).scanOutsideConsoles(ContentRef("H"), emptyMap())
        assertEquals(listOf("Tetris.gb"), files.map { it.entry.name })
    }
}
