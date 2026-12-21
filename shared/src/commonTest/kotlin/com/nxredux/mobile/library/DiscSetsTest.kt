package com.nxredux.mobile.library

import com.nxredux.mobile.runner.Companion
import com.nxredux.mobile.runner.ContentRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class DiscSetsTest {
    @Test fun discs_that_differ_only_by_their_disc_tag_form_a_set_in_disc_order() {
        val names = listOf(
            "FF7 (USA) (Disc 2).chd", "FF7 (USA) (Disc 1).chd", "FF7 (USA) (Disc 3).chd",
            "MGS (Disk 1 of 2) [!].chd", "MGS (disk 2 of 2) [!].chd",
            "Crash.chd", "Lone (Disc 1).chd", "Mixed (Disc 1).chd", "Mixed (Disc 2).pbp", "Old (Disc 1).m3u", "Old (Disc 2).m3u",
        )
        assertEquals(
            setOf(
                listOf("FF7 (USA) (Disc 1).chd", "FF7 (USA) (Disc 2).chd", "FF7 (USA) (Disc 3).chd"),
                listOf("MGS (Disk 1 of 2) [!].chd", "MGS (disk 2 of 2) [!].chd"),
            ),
            DiscSets.groups(names).toSet(),
        )
        assertEquals(setOf("ff7 (usa) (disc 2).chd", "ff7 (usa) (disc 3).chd", "mgs (disk 2 of 2) [!].chd"), DiscSets.hidden(names, "PS"))
        assertEquals(emptySet(), DiscSets.hidden(names, "SATURN"))   // a real-path core: no virtual playlist
    }

    @Test fun only_disc_images_the_emulator_opens_form_a_set() {
        val names = listOf("FF7 (Disc 1).zip", "FF7 (Disc 2).zip", "FF7 (Disc 1).sbi", "FF7 (Disc 2).sbi", "FF7 (Disc 1).png", "FF7 (Disc 2).png")
        assertEquals(emptyList(), DiscSets.groups(names))
        assertEquals(false, DiscSets.playlistFits("PS", listOf("A (Disc 1).rvz", "A (Disc 2).rvz")))   // PS's emulator cannot open them
        assertEquals(true, DiscSets.playlistFits("PS", listOf("A (Disc 1).chd", "A (Disc 2).chd")))
    }

    @Test fun x68000_floppies_form_a_set() {
        val names = listOf("Ys (1987)(Falcom)(Disk 1 of 2).dim", "Ys (1987)(Falcom)(Disk 2 of 2).dim", "Ys (1987)(Falcom)(Disk 1 of 2).png")
        val set = listOf("Ys (1987)(Falcom)(Disk 1 of 2).dim", "Ys (1987)(Falcom)(Disk 2 of 2).dim")
        assertEquals(listOf(set), DiscSets.groups(names))
        assertEquals(true, DiscSets.playlistFits("X68000", set))
        assertEquals(setOf("ys (1987)(falcom)(disk 2 of 2).dim"), DiscSets.hidden(names, "X68000"))
    }

    @Test fun a_playlist_is_named_for_the_game_without_its_disc_tag() {
        assertEquals("FF7 (USA).m3u", DiscSets.playlistName("FF7 (USA) (Disc 1).chd"))
        assertEquals("MGS [!].m3u", DiscSets.playlistName("MGS (Disk 1 of 2) [!].chd"))
    }

    @Test fun the_lead_takes_the_other_discs_and_their_tracks_and_only_on_a_console_with_sets() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("H/PS" to listOf("FF7 (Disc 1).cue", "FF7 (Disc 1).bin", "FF7 (Disc 2).cue", "FF7 (Disc 2).bin", "Crash.chd")),
            texts = mapOf(
                "H/PS/FF7 (Disc 1).cue" to "FILE \"FF7 (Disc 1).bin\" BINARY\n",
                "H/PS/FF7 (Disc 2).cue" to "FILE \"FF7 (Disc 2).bin\" BINARY\n",
            ),
        )
        val folder = ContentRef("H/PS")
        assertEquals(
            CompanionLookup.Found(listOf(
                Companion("FF7 (Disc 1).bin", ContentRef("H/PS/FF7 (Disc 1).bin")),
                Companion("FF7 (Disc 2).cue", ContentRef("H/PS/FF7 (Disc 2).cue")),
                Companion("FF7 (Disc 2).bin", ContentRef("H/PS/FF7 (Disc 2).bin")),
            )),
            DiscSets.companions(src, folder, "FF7 (Disc 1).cue", "PS"),
        )
        assertEquals(listOf("FF7 (Disc 1).cue", "FF7 (Disc 2).cue"), DiscSets.discsOf(src, folder, "FF7 (Disc 1).cue", "PSX")?.map { it.name })
        assertNull(DiscSets.discsOf(src, folder, "FF7 (Disc 2).cue", "PS"))   // not the lead
        assertNull(DiscSets.discsOf(src, folder, "Crash.chd", "PS"))
        assertNull(DiscSets.discsOf(src, folder, "FF7 (Disc 1).cue", "SATURN"))
        assertEquals(CompanionLookup.Found(emptyList()), DiscSets.companions(src, folder, "FF7 (Disc 1).cue", "SATURN"))
    }

    @Test fun discs_an_m3u_already_lists_are_no_set() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("H/PS" to listOf("FF7.m3u", "FF7 (Disc 1).chd", "FF7 (Disc 2).chd")),
            texts = mapOf("H/PS/FF7.m3u" to "FF7 (Disc 1).chd\nFF7 (Disc 2).chd\n"),
        )
        assertNull(DiscSets.discsOf(src, ContentRef("H/PS"), "FF7 (Disc 1).chd", "PS"))
    }

    @Test fun a_playlist_is_written_only_where_its_name_is_free() = runTest {
        val set = listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd")
        val src = FakeRomsSource(dirs = mapOf("H/PS" to set))
        assertEquals("FF7.m3u", DiscSets.write(src, ContentRef("H/PS"), set, set)?.name)
        assertEquals("FF7 (Disc 1).chd\nFF7 (Disc 2).chd\n", src.textAt("H/PS/FF7.m3u"))
        assertNull(DiscSets.write(src, ContentRef("H/PS"), set, set + "ff7.M3U"))
    }

    /** The listing was taken before the write: a playlist that arrived since is kept as it is. */
    @Test fun a_playlist_the_listing_missed_is_not_replaced() = runTest {
        val set = listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd")
        val src = FakeRomsSource(
            dirs = mapOf("X/PS" to set + "FF7.m3u"),
            texts = mapOf("X/PS/FF7.m3u" to "FF7 (Disc 2).chd\n"),
        )
        assertNull(DiscSets.write(src, ContentRef("X/PS"), set, set))
        assertEquals("FF7 (Disc 2).chd\n", src.textAt("X/PS/FF7.m3u"))
        assertEquals(emptyList(), src.written)
    }

    @Test fun a_missing_track_of_another_disc_is_reported() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("H/PS" to listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).cue")),
            texts = mapOf("H/PS/FF7 (Disc 2).cue" to "FILE \"FF7 (Disc 2).bin\" BINARY\n"),
        )
        // A cue and a chd are different types: no set, so nothing is missing.
        assertEquals(CompanionLookup.Found(emptyList()), DiscSets.companions(src, ContentRef("H/PS"), "FF7 (Disc 1).chd", "PS"))
        val cues = FakeRomsSource(
            dirs = mapOf("H/PS" to listOf("FF7 (Disc 1).cue", "FF7 (Disc 1).bin", "FF7 (Disc 2).cue")),
            texts = mapOf(
                "H/PS/FF7 (Disc 1).cue" to "FILE \"FF7 (Disc 1).bin\" BINARY\n",
                "H/PS/FF7 (Disc 2).cue" to "FILE \"FF7 (Disc 2).bin\" BINARY\n",
            ),
        )
        assertEquals(CompanionLookup.Missing("FF7 (Disc 2).bin", "FF7 (Disc 2).cue"), DiscSets.companions(cues, ContentRef("H/PS"), "FF7 (Disc 1).cue", "PS"))
    }
}
