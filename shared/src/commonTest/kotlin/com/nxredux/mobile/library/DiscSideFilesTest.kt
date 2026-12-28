package com.nxredux.mobile.library

import com.nxredux.mobile.runner.Companion
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class DiscSideFilesTest {
    private val folder = ContentRef("H/PS")
    private val ps = CoreRegistry.forTag("PS")

    private fun sbi(name: String, path: String = "H/PS/$name") = Companion(name, ContentRef(path))

    @Test fun a_disc_takes_the_sbi_of_its_own_name() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("H/PS" to listOf("Dino Crisis (Spain).cue", "Dino Crisis (Spain).bin", "Dino Crisis (Spain).sbi", "Medievil.chd", "Medievil.sbi", "Crash.chd", "Other.sbi")),
        )
        assertEquals(listOf(sbi("Dino Crisis (Spain).sbi")), DiscSideFiles.companions(src, folder, "Dino Crisis (Spain).cue", ps))
        assertEquals(listOf(sbi("Medievil.sbi")), DiscSideFiles.companions(src, folder, "Medievil.chd", ps))
        assertEquals(listOf(sbi("Medievil.sbi")), DiscSideFiles.companions(src, folder, "Medievil.chd", CoreRegistry.forTag("PSX")))
        assertEquals(emptyList(), DiscSideFiles.companions(src, folder, "Crash.chd", ps))
        assertEquals(0, src.listings)   // looked up by name: a launch never lists the folder for it
    }

    @Test fun only_an_emulator_that_reads_them_gets_them() = runTest {
        val src = FakeRomsSource(dirs = mapOf("H/PS" to listOf("Game.chd", "Game.sbi")))
        assertEquals(emptyList(), DiscSideFiles.companions(src, folder, "Game.chd", CoreRegistry.forTag("DC")))
        assertEquals(emptyList(), DiscSideFiles.companions(src, folder, "Game.chd", null))
        assertEquals(emptyList(), DiscSideFiles.loadedNames(src, folder, "Game.chd", "DC"))
        assertEquals(listOf("Game.sbi"), DiscSideFiles.loadedNames(src, folder, "Game.chd", "PS"))
    }

    @Test fun a_folder_of_that_name_is_no_side_file() = runTest {
        val src = FakeRomsSource(dirs = mapOf("H/PS" to listOf("Game.chd", "Game.sbi"), "H/PS/Game.sbi" to emptyList()))
        assertEquals(emptyList(), DiscSideFiles.companions(src, folder, "Game.chd", ps))
    }

    @Test fun a_playlist_takes_each_listed_discs_sbi_under_the_name_the_playlist_spells() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf(
                "H/PS" to listOf("FF8.m3u", "FF8 (Disc 1).chd", "FF8 (Disc 1).sbi", "FF8 (Disc 2).chd", ".disk", "FF8.sbi"),
                "H/PS/.disk" to listOf("FF8 (Disc 3).cue", "FF8 (Disc 3).bin", "FF8 (Disc 3).sbi", "FF8 (Disc 3) (Track 2).sbi"),
            ),
            texts = mapOf(
                "H/PS/FF8.m3u" to "# discs\nFF8 (Disc 1).chd\nFF8 (Disc 2).chd\n.disk/FF8 (Disc 3).cue\n",
                "H/PS/.disk/FF8 (Disc 3).cue" to "FILE \"FF8 (Disc 3).bin\" BINARY\nFILE \"FF8 (Disc 3) (Track 2).bin\" BINARY\n",
            ),
        )
        // Not the playlist's own name, nor a track's: the emulator asks by each disc's.
        assertEquals(
            listOf(sbi("FF8 (Disc 1).sbi"), sbi(".disk/FF8 (Disc 3).sbi", "H/PS/.disk/FF8 (Disc 3).sbi")),
            DiscSideFiles.companions(src, folder, "FF8.m3u", ps),
        )
        assertEquals(listOf("FF8 (Disc 1).sbi", ".disk/FF8 (Disc 3).sbi"), DiscSideFiles.loadedNames(src, folder, "FF8.m3u", "PS"))
    }

    @Test fun a_side_file_goes_to_the_emulator_as_asked_and_moves_as_listed() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("H/PS" to listOf("FF8.m3u", "FF8 (Disc 1).chd", "FF8 (Disc 1).sbi")),
            texts = mapOf("H/PS/FF8.m3u" to "ff8 (disc 1).chd\n"),
        )
        // A device's storage finds a name in any case.
        val anyCase = object : RomsSource by src {
            override suspend fun child(dir: ContentRef, name: String): Entry? = src.listChildren(dir).firstOrNull { it.name.equals(name, ignoreCase = true) }
        }
        assertEquals(listOf(sbi("ff8 (disc 1).sbi", "H/PS/FF8 (Disc 1).sbi")), DiscSideFiles.companions(anyCase, folder, "FF8.m3u", ps))
        assertEquals(listOf("FF8 (Disc 1).sbi"), DiscSideFiles.loadedNames(anyCase, folder, "FF8.m3u", "PS"))
    }

    @Test fun a_folders_playlists_reach_the_side_files_in_its_subfolders() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("H/PS" to listOf("FF8.m3u", "FF8.cue", "FF8.sbi", ".disk"), "H/PS/.disk" to listOf("FF8 (Disc 1).chd", "FF8 (Disc 1).sbi", "Other.sbi")),
            texts = mapOf("H/PS/FF8.m3u" to ".disk/FF8 (Disc 1).chd\n"),
        )
        val top = listOf("FF8.m3u", "FF8.cue", "FF8.sbi")
        assertEquals(listOf(".disk/FF8 (Disc 1).sbi"), DiscSideFiles.subfolderNames(src, folder, top, "PS"))
        assertEquals(emptyList(), DiscSideFiles.subfolderNames(src, folder, top, "DC"))
    }

    @Test fun a_loose_sets_lead_takes_every_discs_sbi() = runTest {
        val src = FakeRomsSource(dirs = mapOf("H/PS" to listOf("FF8 (Disc 1).chd", "FF8 (Disc 2).chd", "FF8 (Disc 1).sbi", "FF8 (Disc 2).sbi")))
        val set = listOf("FF8 (Disc 1).chd", "FF8 (Disc 2).chd")
        assertEquals(listOf(sbi("FF8 (Disc 1).sbi"), sbi("FF8 (Disc 2).sbi")), DiscSideFiles.companions(src, folder, "FF8 (Disc 1).chd", ps, set))
        assertEquals(listOf("FF8 (Disc 1).sbi", "FF8 (Disc 2).sbi"), DiscSideFiles.loadedNames(src, folder, "FF8 (Disc 1).chd", "PS"))
        assertEquals(listOf("FF8 (Disc 2).sbi"), DiscSideFiles.loadedNames(src, folder, "FF8 (Disc 2).chd", "PS"))   // not the lead: its own
    }

    @Test fun a_multi_disc_pbp_takes_its_numbered_sbis() = runTest {
        val src = FakeRomsSource(dirs = mapOf("H/PS" to listOf("FF8.pbp", "FF8_1.sbi", "FF8_2.sbi", "FF8_4.sbi", "Single.pbp", "Single.sbi", "Game.chd", "Game_1.sbi")))
        assertEquals(listOf(sbi("FF8_1.sbi"), sbi("FF8_2.sbi"), sbi("FF8_4.sbi")), DiscSideFiles.companions(src, folder, "FF8.pbp", ps))
        assertEquals(listOf(sbi("Single.sbi")), DiscSideFiles.companions(src, folder, "Single.pbp", ps))
        assertEquals(emptyList(), DiscSideFiles.companions(src, folder, "Game.chd", ps))
    }
}
