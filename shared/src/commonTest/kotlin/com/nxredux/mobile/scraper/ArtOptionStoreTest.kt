package com.nxredux.mobile.scraper

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArtOptionStoreTest {
    private val a = ArtOption(ArtSlot.SCREENSHOT, "http://x/a", SourceId.SS, gameId = "1", assetId = "us")
    private val b = ArtOption(ArtSlot.SCREENSHOT, "http://x/b", SourceId.SS, gameId = "1", assetId = "eu")
    private val c = ArtOption(ArtSlot.GRID, "http://x/c", SourceId.SGDB, assetId = "7")

    private val gb = "/Roms/Game Boy (GB)/Tetris.gb"
    private val gba = "/Roms/Game Boy Advance (GBA)/Metroid.gba"
    private val extra = "/Extra/abc/SNES/Zelda.sfc"

    private fun host() = FakeHost(emptyList())

    private companion object {
        val NONE = emptyMap<String, Set<ArtSlot>>()
        val ALL = mapOf(SourceId.SS to setOf(ArtSlot.SCREENSHOT), SourceId.SGDB to setOf(ArtSlot.GRID))
    }

    @Test fun complete_lists_merge_per_source_and_kind() = runTest {
        val h = host()
        val s = ArtOptionStore(h)
        s.record("g", listOf(a), mapOf(SourceId.SS to setOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D)))
        s.record("g", listOf(c), mapOf(SourceId.SGDB to setOf(ArtSlot.SQUARE), SourceId.SS to setOf(ArtSlot.WHEEL)))
        val g = ArtOptionStore(h).get("g")!!   // read back from the saved file
        assertEquals(mapOf(SourceId.SS to setOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.WHEEL), SourceId.SGDB to setOf(ArtSlot.SQUARE)), g.complete)
        s.forgetComplete("g", SourceId.SGDB)
        assertEquals(setOf(SourceId.SS), ArtOptionStore(h).get("g")!!.complete.keys)
        assertEquals(listOf(a, c), s.get("g")!!.options)
    }

    @Test fun an_older_file_marked_wide_reads_as_every_list_complete_but_the_heroes() = runTest {
        val h = host().apply {
            files[ArtOptionStore.OLD_FILE] = """{"g":{"options":[{"slot":"SCREENSHOT","url":"http://x/a","source":"screenscraper"}],"wide":true},"h":{"options":[],"wide":false},""" +
                """"k":{"options":[{"slot":"GRID","url":"http://x/c","source":"steamgriddb"}],"wide":true}}"""
        }
        val s = ArtOptionStore(h)
        val g = s.get("g")!!
        // SteamGridDB was never asked for heroes then: Change art asks for them.
        val wide = ArtSlot.entries.toSet() - ArtSlot.HERO
        assertEquals(mapOf(SourceId.SS to wide), g.complete)
        // ScreenScraper always (its quota); another source only when the file holds one of its options, as it may
        // have had no key or no game then.
        assertEquals(mapOf(SourceId.SS to wide, SourceId.SGDB to wide), s.get("k")!!.complete)
        assertEquals(1, g.options.size)
        assertTrue(s.get("h")!!.complete.isEmpty())
        s.record("h", emptyList(), NONE)   // saved in the new shape, read again the same
        val again = ArtOptionStore(h)
        assertEquals(g.complete, again.get("g")!!.complete)
        assertTrue(again.get("h")!!.complete.isEmpty())
    }

    @Test fun record_merges_by_key_keeps_order_and_pick() = runTest {
        val s = ArtOptionStore(host())
        s.record("g", listOf(a, b), NONE)
        s.setPick("g", ArtSlot.SCREENSHOT, a.key)
        s.record("g", listOf(b, c), ALL)
        val g = s.get("g")!!
        assertEquals(listOf(a, b, c), g.options)
        assertEquals(ALL, g.complete)
        assertEquals(mapOf(ArtSlot.SCREENSHOT to a.key), g.picks)
        assertTrue(ArtSlot.SCREENSHOT in s.pickedSlots("g"))
        assertFalse(ArtSlot.BOX_2D in s.pickedSlots("g"))
        s.record("h", listOf(c), NONE)
        assertEquals(mapOf("g" to setOf(ArtSlot.SCREENSHOT)), s.picks())
    }

    @Test fun an_option_from_a_dropped_source_is_not_returned() = runTest {
        val h = host()
        ArtOptionStore(h).record("g", listOf(ArtOption(ArtSlot.BOX_2D, "https://t/a.png", "thegamesdb"), ArtOption(ArtSlot.BOX_2D, "https://s/b.png", SourceId.SS)), ALL)
        assertEquals(listOf(SourceId.SS), ArtOptionStore(h).get("g")!!.options.map { it.source })
    }

    @Test fun a_pick_on_a_dropped_source_is_not_returned() = runTest {
        val h = host()
        val s = ArtOptionStore(h)
        val old = ArtOption(ArtSlot.BOX_2D, "https://t/a.png", "thegamesdb")
        s.record("g", listOf(old), NONE)
        s.setPick("g", ArtSlot.BOX_2D, old.key)
        assertTrue(ArtOptionStore(h).get("g")!!.picks.isEmpty())
    }

    @Test fun a_dropped_source_pick_does_not_count_as_picked() = runTest {
        val h = host()
        val s = ArtOptionStore(h)
        val old = ArtOption(ArtSlot.BOX_2D, "https://t/a.png", "thegamesdb")
        s.record("g", listOf(old), NONE)
        s.setPick("g", ArtSlot.BOX_2D, old.key)
        val fresh = ArtOptionStore(h)   // read back from the saved file
        assertEquals(emptySet<ArtSlot>(), fresh.pickedSlots("g"))
        assertFalse(ArtSlot.BOX_2D in fresh.pickedSlots("g"))
        assertTrue(fresh.picks().isEmpty())
    }

    @Test fun a_grid_and_hero_with_one_asset_id_are_both_kept() = runTest {
        val s = ArtOptionStore(host())
        val hero = c.copy(slot = ArtSlot.HERO, url = "http://x/h")
        s.record("g", listOf(c, hero), NONE)
        assertEquals(listOf(c, hero), s.get("g")!!.options)
    }

    @Test fun persists_across_instances() = runTest {
        val h = host()
        ArtOptionStore(h).apply { record("g", listOf(a, c), ALL); setPick("g", ArtSlot.BOX_2D, c.key) }
        assertEquals(GameOptions(listOf(a, c), picks = mapOf(ArtSlot.BOX_2D to c.key), complete = ALL), ArtOptionStore(h).get("g"))
    }

    @Test fun drop_option_clears_pick_when_it_was_the_pick() = runTest {
        val s = ArtOptionStore(host())
        s.record("g", listOf(a, b), NONE)
        s.setPick("g", ArtSlot.SCREENSHOT, a.key)
        s.setPick("g", ArtSlot.BOX_2D, c.key)
        s.dropOption("g", a.key)
        assertEquals(listOf(b), s.get("g")!!.options)
        assertEquals(mapOf(ArtSlot.BOX_2D to c.key), s.get("g")!!.picks)
    }

    @Test fun picksPerSlot() = runTest {
        val h = host()
        val s = ArtOptionStore(h)
        s.setPick("g", ArtSlot.BOX_2D, c.key)
        s.setPick("g", ArtSlot.SCREENSHOT, ArtOptionStore.CLEARED)
        assertEquals(setOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT), s.pickedSlots("g"))
        s.setPick("g", ArtSlot.BOX_2D, null)
        assertEquals(setOf(ArtSlot.SCREENSHOT), s.pickedSlots("g"))
        assertEquals(setOf(ArtSlot.SCREENSHOT), ArtOptionStore(h).pickedSlots("g"))
        assertEquals(emptySet<ArtSlot>(), s.pickedSlots("other"))
        s.setPick("g", ArtSlot.HERO, c.key)   // the hero is its own file slot, not the screenshot's
        assertEquals(setOf(ArtSlot.SCREENSHOT, ArtSlot.HERO), s.pickedSlots("g"))
        assertTrue(ArtSlot.HERO in s.pickedSlots("g"))
    }

    @Test fun forget_scope_and_all() = runTest {
        val s = ArtOptionStore(host())
        s.record("g1", listOf(a, b), NONE)
        s.record("g2", listOf(c), NONE)
        assertEquals(mapOf("g1" to setOf(a.key, b.key)), s.forget(setOf("g1")))
        assertNull(s.get("g1"))
        assertEquals(listOf(c), s.get("g2")!!.options)
        assertEquals(mapOf("g2" to setOf(c.key)), s.forget(null))
        assertNull(s.get("g2"))
    }

    @Test fun unreadable_file_is_not_saved_over() = runTest {
        val h = host().apply { failRead = true }
        val s = ArtOptionStore(h)
        assertFailsWith<IllegalStateException> { s.record("g", listOf(a), NONE) }
        assertTrue(h.writes.isEmpty())
    }

    @Test fun a_record_that_adds_nothing_writes_nothing() = runTest {
        val h = host()
        val s = ArtOptionStore(h)
        s.record("g", listOf(a, c), ALL)
        val writes = h.writes.size
        s.record("g", listOf(c, a), ALL)
        s.record("g", listOf(a), NONE)
        assertEquals(writes, h.writes.size)
        s.record("g", listOf(b), NONE)
        assertEquals(writes + 1, h.writes.size)
    }

    @Test fun deferred_records_are_saved_once_the_interval_passed_or_on_flush() = runTest {
        val h = host()
        val (g, h2, k) = listOf("g", "h", "k").map { "/Roms/Game Boy (GB)/$it.gb" }
        var now = 0L
        val s = ArtOptionStore(h, clock = { now })
        s.record(g, listOf(a), ALL, defer = true)
        s.record(h2, listOf(b), NONE, defer = true)
        assertTrue(h.writes.isEmpty())
        assertEquals(listOf(a), s.get(g)!!.options)   // in memory at once
        now += ArtOptionStore.SAVE_EVERY_MS
        s.record(k, listOf(c), NONE, defer = true)
        assertEquals(1, h.writes.size)
        assertEquals(setOf(g, h2, k), listOf(g, h2, k).filter { ArtOptionStore(h).get(it) != null }.toSet())
        s.record(g, listOf(b), NONE, defer = true)
        assertEquals(1, h.writes.size)
        s.flush()
        assertEquals(2, h.writes.size)
        assertEquals(listOf(a, b), ArtOptionStore(h).get(g)!!.options)
        s.flush()   // nothing new
        assertEquals(2, h.writes.size)
    }

    @Test fun a_console_whose_folders_come_mixed_is_not_saved_per_game() = runTest {
        val h = host()
        val s = ArtOptionStore(h, clock = { 0L })
        for (n in 1..5) {
            s.record("/Roms/Game Boy Advance (GBA)/$n.gba", listOf(a), NONE, defer = true)
            s.record("/Extra/abc/GBA/$n.gba", listOf(a), NONE, defer = true)
        }
        assertTrue(h.writes.isEmpty())
        s.flush()
        assertEquals(2, h.writes.size)
    }

    @Test fun a_deferred_record_is_saved_when_its_file_leaves_memory() = runTest {
        val h = host()
        val s = ArtOptionStore(h, clock = { 0L })
        s.record(gba, listOf(a), NONE, defer = true)
        assertTrue(h.writes.isEmpty())
        for (console in listOf("A", "B", "C", "D", "E")) assertNull(s.get("/Roms/$console/x"))
        assertEquals(listOf(a), ArtOptionStore(h).get(gba)!!.options)
        assertEquals(listOf(a), s.get(gba)!!.options)
    }

    @Test fun a_console_has_its_own_file_and_picks_read_no_options() = runTest {
        val h = host()
        val s = ArtOptionStore(h)
        s.record(gb, listOf(a), NONE)
        s.record("/Roms/Game Boy (GB)/Disc set/x.gb", listOf(b), NONE)
        s.record(gba, listOf(c), NONE)
        s.record(extra, listOf(a, c), NONE)
        assertEquals(3, h.files.size)
        s.setPick(gb, ArtSlot.SCREENSHOT, a.key)
        h.reads.clear()
        val fresh = ArtOptionStore(h)
        assertEquals(mapOf(gb to setOf(ArtSlot.SCREENSHOT)), fresh.picks())
        assertEquals(setOf(ArtSlot.SCREENSHOT), fresh.pickedSlots(gb))
        assertEquals(listOf(ArtOptionStore.PICKS_FILE), h.reads)
        fresh.get(gba)
        assertEquals(2, h.reads.size)
    }

    @Test fun the_android_apps_share_one_file() = runTest {
        val h = host()
        val s = ArtOptionStore(h)
        for (app in listOf("com.a/.Main", "com.b/.Main", "com.c")) s.record("/Extra/android/$app", listOf(a), NONE)
        assertEquals(1, h.files.size)
    }

    @Test fun forgetting_reaches_every_console() = runTest {
        val h = host()
        val s = ArtOptionStore(h)
        for (g in listOf(gb, gba, extra)) { s.record(g, listOf(a), NONE); s.setPick(g, ArtSlot.SCREENSHOT, a.key) }
        assertEquals(setOf(gb, extra), s.forget(setOf(gb, extra)).keys)
        assertEquals(setOf(gba), ArtOptionStore(h).picks().keys)
        s.forget(null)
        val fresh = ArtOptionStore(h)
        for (g in listOf(gb, gba, extra)) assertNull(fresh.get(g), g)
    }

    private val oldFile = """{"$gb":{"options":[{"slot":"SCREENSHOT","url":"http://x/a","source":"screenscraper","gameId":"1","assetId":"us"},""" +
        """{"slot":"BOX_2D","url":"https://t/a.png","source":"thegamesdb"}],"picks":{"SCREENSHOT":"screenscraper/SCREENSHOT/us","BOX_2D":"thegamesdb/BOX_2D/https://t/a.png","WHEEL":""}},""" +
        """"$gba":{"options":[{"slot":"GRID","url":"http://x/c","source":"steamgriddb","assetId":"7"}],"complete":{"steamgriddb":["GRID"]}}}"""

    @Test fun the_older_single_file_moves_into_the_consoles_files_once() = runTest {
        val h = host().apply { files[ArtOptionStore.OLD_FILE] = oldFile }
        assertEquals(mapOf(gb to setOf(ArtSlot.SCREENSHOT, ArtSlot.WHEEL)), ArtOptionStore(h).picks())
        assertEquals("", h.files[ArtOptionStore.OLD_FILE])   // its space is given back
        val fresh = ArtOptionStore(h)
        assertEquals(GameOptions(listOf(a), picks = mapOf(ArtSlot.SCREENSHOT to a.key, ArtSlot.WHEEL to ArtOptionStore.CLEARED)), fresh.get(gb))
        assertEquals(GameOptions(listOf(c), complete = mapOf(SourceId.SGDB to setOf(ArtSlot.GRID))), fresh.get(gba))
        fresh.setPick(gb, ArtSlot.WHEEL, null)
        assertEquals(setOf(ArtSlot.SCREENSHOT), ArtOptionStore(h).pickedSlots(gb))
    }

    @Test fun a_move_cut_short_starts_again_from_the_older_file() = runTest {
        val h = host().apply { files[ArtOptionStore.OLD_FILE] = oldFile; failWrite = { it == ArtOptionStore.PICKS_FILE } }
        assertFailsWith<IllegalStateException> { ArtOptionStore(h).get(gb) }
        assertEquals(oldFile, h.files[ArtOptionStore.OLD_FILE])
        h.failWrite = { false }
        val again = ArtOptionStore(h)
        assertEquals(listOf(a), again.get(gb)!!.options)
        assertEquals(setOf(ArtSlot.SCREENSHOT, ArtSlot.WHEEL), again.pickedSlots(gb))
    }

    @Test fun corrupt_file_is_kept_aside_then_store_starts_empty() = runTest {
        val h = host().apply { files[ArtOptionStore.OLD_FILE] = "not json" }
        ArtOptionStore(h).record("g", listOf(a), NONE)
        assertEquals("not json", h.files["art_options2.bad.json"])
        assertEquals(listOf(a), ArtOptionStore(h).get("g")!!.options)
        val file = h.files.keys.single { it.startsWith("${ArtOptionStore.DIR}/") }
        h.files[file] = "cut {"
        assertNull(ArtOptionStore(h).get("g"))
        assertEquals("cut {", h.files[file.removeSuffix(".json") + ".bad.json"])
    }
}
