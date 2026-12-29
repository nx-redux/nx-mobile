package com.nxredux.mobile.library

import com.nxredux.mobile.runner.ContentRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaylistMigrationTest {
    @Test fun a_data_file_named_after_the_full_name_or_the_stem_takes_the_playlists_name() {
        val from = "FF7 (Disc 1).chd"
        val to = "FF7.m3u"
        assertEquals("FF7.m3u.sav", GameRename.renamed("FF7 (Disc 1).chd.sav", from, to))
        assertEquals("FF7.m3u.st0", GameRename.renamed("FF7 (Disc 1).chd.st0", from, to))
        assertEquals("FF7.m3u.9.bmp", GameRename.renamed("FF7 (Disc 1).chd.9.bmp", from, to))
        assertEquals("FF7.m3u.9.bmp.place", GameRename.renamed("FF7 (Disc 1).chd.9.bmp.place", from, to))
        assertEquals("FF7.srm", GameRename.renamed("FF7 (Disc 1).srm", from, to))
        assertEquals("FF7.state.auto", GameRename.renamed("FF7 (Disc 1).state.auto", from, to))
        assertEquals("FF7", GameRename.renamed("FF7 (Disc 1)", from, to))   // a core's own folder (PS2's memory card)
        assertNull(GameRename.renamed("FF7 (Disc 2).chd.sav", from, to))
        assertNull(GameRename.renamed("FF7 (Disc 10).srm", from, to))
        assertNull(GameRename.renamed("Crash.srm", from, to))
    }

    @Test fun console_folders_are_found_by_any_tag_and_core() {
        assertTrue(GameRename.consoleFolder("PS", "PSX"))
        assertTrue(GameRename.consoleFolder("PSX-swanstation", "PS"))
        assertTrue(GameRename.consoleFolder("PS-pcsx_rearmed", "PS"))
        assertFalse(GameRename.consoleFolder("PS2-armsx2", "PS"))
        assertFalse(GameRename.consoleFolder("PSP", "PS"))
    }

    @Test fun the_plan_renames_every_console_folders_files_and_leaves_a_taken_name() {
        val tree = mapOf(
            "Saves" to listOf("PS", "PSP"),
            "Saves/PS" to listOf("FF7 (Disc 1).chd.sav", "FF7 (Disc 2).chd.sav", "FF7 (Disc 1).srm", "FF7.srm"),
            "Saves/PSP" to listOf("FF7 (Disc 1).chd.sav"),
            ".userdata/shared" to listOf("PS-pcsx_rearmed", "PS-swanstation", "PSP-ppsspp"),
            ".userdata/shared/PS-pcsx_rearmed" to listOf("FF7 (Disc 1).chd.st0", "FF7 (Disc 1).chd.st9", "FF7 (Disc 1).chd.txt", "FF7 (Disc 1).chd.9.bmp"),
            ".userdata/shared/PS-swanstation" to listOf("FF7 (Disc 1).chd.st1"),
            ".userdata/shared/PSP-ppsspp" to listOf("FF7 (Disc 1).chd.txt"),
            ".userdata/android" to listOf("PS-pcsx_rearmed", "hidden.txt", "recent.txt"),
            ".userdata/android/PS-pcsx_rearmed" to listOf("FF7 (Disc 1).chd.cfg"),
        )
        assertEquals(
            setOf(
                "Saves/PS/FF7 (Disc 1).chd.sav" to "Saves/PS/FF7.m3u.sav",
                ".userdata/shared/PS-pcsx_rearmed/FF7 (Disc 1).chd.st0" to ".userdata/shared/PS-pcsx_rearmed/FF7.m3u.st0",
                ".userdata/shared/PS-pcsx_rearmed/FF7 (Disc 1).chd.st9" to ".userdata/shared/PS-pcsx_rearmed/FF7.m3u.st9",
                ".userdata/shared/PS-swanstation/FF7 (Disc 1).chd.st1" to ".userdata/shared/PS-swanstation/FF7.m3u.st1",
                ".userdata/shared/PS-pcsx_rearmed/FF7 (Disc 1).chd.txt" to ".userdata/shared/PS-pcsx_rearmed/FF7.m3u.txt",
                ".userdata/shared/PS-pcsx_rearmed/FF7 (Disc 1).chd.9.bmp" to ".userdata/shared/PS-pcsx_rearmed/FF7.m3u.9.bmp",
                ".userdata/android/PS-pcsx_rearmed/FF7 (Disc 1).chd.cfg" to ".userdata/android/PS-pcsx_rearmed/FF7.m3u.cfg",
            ),   // FF7 (Disc 1).srm stays: FF7.srm is taken
            GameRename.plan("PS", "FF7 (Disc 1).chd", "FF7.m3u") { tree[it].orEmpty() }.toSet(),
        )
    }

    @Test fun the_playlist_keeps_its_leads_first_seen_date() {
        val previous = LibraryIndex(
            LibraryIndex.VERSION, "H", emptyList(), emptyMap(),
            listOf(IndexedSystem("PS", "Sony PlayStation", games = listOf(IndexedGame("home", "Roms/PS", "FF7 (Disc 1).chd", "r", "f", "FF7", firstSeen = 5L)))),
        )
        val made = PlaylistMade("home", "Roms/PS", ContentRef("f"), "PS", "FF7 (Disc 1).chd", "FF7.m3u")
        assertEquals(listOf("FF7.m3u" to 5L), previous.withPlaylists(listOf(made)).systems.single().games.map { it.file to it.firstSeen })
    }
}
