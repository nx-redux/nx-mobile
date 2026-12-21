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
            files["art_options2.json"] = """{"g":{"options":[{"slot":"SCREENSHOT","url":"http://x/a","source":"screenscraper"}],"wide":true},"h":{"options":[],"wide":false},""" +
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
        s.setPick("g", ArtSlot.BOX_2D, "k1")
        s.setPick("g", ArtSlot.SCREENSHOT, "k2")
        assertEquals(setOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT), s.pickedSlots("g"))
        s.setPick("g", ArtSlot.BOX_2D, null)
        assertEquals(setOf(ArtSlot.SCREENSHOT), s.pickedSlots("g"))
        assertEquals(setOf(ArtSlot.SCREENSHOT), ArtOptionStore(h).pickedSlots("g"))
        assertEquals(emptySet<ArtSlot>(), s.pickedSlots("other"))
        s.setPick("g", ArtSlot.HERO, "k3")   // the hero is its own file slot, not the screenshot's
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
        var now = 0L
        val s = ArtOptionStore(h, clock = { now })
        s.record("g", listOf(a), ALL, defer = true)
        s.record("h", listOf(b), NONE, defer = true)
        assertTrue(h.writes.isEmpty())
        assertEquals(listOf(a), s.get("g")!!.options)   // in memory at once
        now += ArtOptionStore.SAVE_EVERY_MS
        s.record("k", listOf(c), NONE, defer = true)
        assertEquals(1, h.writes.size)
        assertEquals(setOf("g", "h", "k"), listOf("g", "h", "k").filter { ArtOptionStore(h).get(it) != null }.toSet())
        s.record("g", listOf(b), NONE, defer = true)
        assertEquals(1, h.writes.size)
        s.flush()
        assertEquals(2, h.writes.size)
        assertEquals(listOf(a, b), ArtOptionStore(h).get("g")!!.options)
        s.flush()   // nothing new
        assertEquals(2, h.writes.size)
    }

    @Test fun any_saving_change_takes_the_deferred_records_with_it() = runTest {
        val h = host()
        val s = ArtOptionStore(h, clock = { 0L })
        s.record("g", listOf(a), NONE, defer = true)
        s.setPick("h", ArtSlot.BOX_2D, "k")
        assertEquals(listOf(a), ArtOptionStore(h).get("g")!!.options)
        s.flush()
        assertEquals(1, h.writes.size)
    }

    @Test fun corrupt_file_is_kept_aside_then_store_starts_empty() = runTest {
        val h = host().apply { files["art_options2.json"] = "not json" }
        ArtOptionStore(h).record("g", listOf(a), NONE)
        assertEquals("not json", h.files["art_options2.bad.json"])
        assertEquals(listOf(a), ArtOptionStore(h).get("g")!!.options)
    }
}
