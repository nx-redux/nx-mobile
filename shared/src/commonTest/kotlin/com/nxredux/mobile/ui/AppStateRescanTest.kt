package com.nxredux.mobile.ui

import com.nxredux.mobile.library.CountingRomsSource
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.LibraryScanner
import com.nxredux.mobile.library.ListingFault
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** Rescans after the first load: the Rescan row and its overlay and notices, a listing the storage hides, and coming back to the app. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateRescanTest : AppStateRig() {
    private val listingHiddenNotice = "Storage did not list a folder just now; the library is unchanged. Use Rescan in Settings → Library in a moment."

    @Test fun a_hidden_listing_on_rescan_from_library_returns_to_the_rescan_row() = runTest {
        val store = MemoryLibraryIndexStore()
        val st = state(MemorySettings(ContentRef("Home")), store = store)
        st.load()
        val row = openLibraryOn(st, SettingsKind.RESCAN)
        val writes = store.writes
        source.listingFault = ListingFault.UNAVAILABLE
        st.onButton(NxButton.A)                                                                  // the counts row: rescan
        val s = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.LIBRARY, s.section)
        assertEquals(row, st.selection.value.index)
        assertEquals("3 games", gamesLine(st))                                                   // the old index, its count
        assertEquals(listingHiddenNotice, st.notice.value)
        assertNull(st.error.value)
        assertEquals(writes, store.writes)
    }

    @Test fun a_hidden_listing_on_a_tapped_rescan_returns_to_the_rescan_row() = runTest {
        val store = MemoryLibraryIndexStore()
        val st = state(MemorySettings(ContentRef("Home")), store = store)
        st.load()
        val row = openLibraryOn(st, SettingsKind.RESCAN)
        val writes = store.writes
        source.listingFault = ListingFault.UNAVAILABLE
        st.openSelected()                                                                        // the touch path
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(st.screen.value).section)
        assertEquals(row, st.selection.value.index)
        assertEquals(listingHiddenNotice, st.notice.value)
        assertEquals(writes, store.writes)
    }

    @Test fun an_offline_home_on_rescan_from_library_returns_to_the_rescan_row_with_the_error() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val card = CardSource(source)
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, store = store)
        st.load()
        val row = openLibraryOn(st, SettingsKind.RESCAN)
        val writes = store.writes
        card.homeMounted = false
        st.onButton(NxButton.A)
        val s = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.LIBRARY, s.section)
        assertEquals(row, st.selection.value.index)
        assertEquals("3 games", gamesLine(st))
        assertEquals("The home folder's storage is not available. Insert it, then use Rescan in Settings → Library.", st.error.value)
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertEquals(writes, store.writes)
    }

    @Test fun a_hidden_listing_on_a_home_pick_from_library_returns_to_the_home_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore()
        val st = state(settings, store = store)
        st.load()
        val row = openLibraryOn(st, SettingsKind.HOME)
        val writes = store.writes
        source.listingFault = ListingFault.UNAVAILABLE
        st.setHomePast(ContentRef("Home"))                                                           // the same folder picked again
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(st.screen.value).section)
        assertEquals(row, st.selection.value.index)
        assertEquals(listingHiddenNotice, st.notice.value)
        assertNull(st.error.value)
        assertEquals(writes, store.writes)
    }

    @Test fun a_plain_rescan_under_a_hidden_listing_still_lands_on_systems_even_from_library() = runTest {
        val st = state(MemorySettings(ContentRef("Home")))
        st.load()
        openLibraryOn(st, SettingsKind.RESCAN)
        source.listingFault = ListingFault.UNAVAILABLE
        st.rescan()                                                                              // no Settings caller: the start's landing
        assertIs<Screen.Systems>(st.screen.value)
        assertEquals(listingHiddenNotice, st.notice.value)
    }

    @Test fun the_rescan_row_scans_and_returns_to_settings_with_a_notice() = runTest {
        val counting = CountingRomsSource(source)
        val store = MemoryLibraryIndexStore()
        val st = state(MemorySettings(ContentRef("Home")), counting, store = store)
        st.load()
        source.writeText(ContentRef("Home/Roms/Game Boy (GB)"), "Dr. Mario.gb", "")   // added outside the app: not listed until a rescan
        st.openSettings(SettingsSection.LIBRARY)
        val s = assertIs<Screen.Settings>(st.screen.value)
        val row = s.rows.indexOfFirst { it.kind == SettingsKind.RESCAN }
        assertEquals(0, row)                                           // the counts row, first
        assertEquals(SettingsRow(SettingsKind.RESCAN, "3 games · 3 consoles"), s.rows[row])   // no scan stamped yet: no Last scan
        assertEquals("3 games", gamesLine(st))
        st.select(row)
        counting.calls.clear()
        st.onButton(NxButton.A)
        assertTrue("listChildren:Home/Roms" in counting.calls)
        assertEquals(row, st.selection.value.index)
        assertEquals("4 games", gamesLine(st))
        assertEquals("Library rescanned: 4 games", st.notice.value)
        assertEquals(2, store.writes)
        st.onButton(NxButton.DOWN)
        assertNull(st.notice.value)
    }

    @Test fun one_game_reads_1_game() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), gbHome("Tetris.gb"))
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        val row = rows.indexOfFirst { it.kind == SettingsKind.RESCAN }
        assertEquals("1 game", gamesLine(st))
        st.select(row)
        st.openSelected()
        assertEquals("Library rescanned: 1 game", st.notice.value)
    }

    @Test fun a_rescan_that_loses_the_home_shows_the_picker_with_the_error() = runTest {
        var gone = false
        val src = object : RomsSource by source {
            override suspend fun child(dir: ContentRef, name: String): Entry? = if (gone) throw IllegalArgumentException("Folder no longer exists") else source.child(dir, name)
        }
        val settings = MemorySettings(ContentRef("Home"))
        val st = state(settings, src)
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESCAN })
        gone = true
        st.openSelected()
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()                   // one retry first: a card's root can lag its mount
        assertIs<Screen.PickFolder>(st.screen.value)
        assertEquals("Could not read the home folder: Folder no longer exists", st.error.value)
        assertNull(settings.treeRef)
    }

    @Test fun a_second_tap_on_rescan_shows_the_new_count() = runTest {
        val st = state(MemorySettings(ContentRef("Home")))
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val row = assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESCAN }
        st.select(row)
        st.openSelected()                                                                   // the touch path: no onButton, so no notice dismissal
        assertEquals("Library rescanned: 3 games", st.notice.value)
        source.writeText(ContentRef("Home/Roms/Game Boy (GB)"), "Dr. Mario.gb", "")
        st.select(row)
        st.openSelected()
        assertEquals("4 games", gamesLine(st))
        assertEquals("Library rescanned: 4 games", st.notice.value)
    }

    private fun TestScope.rescanTapped(): Pair<AppState, Int> {
        val st = state(MemorySettings(ContentRef("Home")))
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val row = assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESCAN }
        st.select(row)
        st.openSelected()
        return st to row
    }

    @Test fun the_notice_clears_itself_after_three_seconds() = runTest {
        val (st, _) = rescanTapped()
        assertEquals("Library rescanned: 3 games", st.notice.value)
        advanceTimeBy(2_999); runCurrent()
        assertEquals("Library rescanned: 3 games", st.notice.value)
        advanceTimeBy(1); runCurrent()
        assertNull(st.notice.value)
    }

    @Test fun a_newer_notice_restarts_the_timer() = runTest {
        val (st, row) = rescanTapped()
        advanceTimeBy(2_000); runCurrent()
        source.writeText(ContentRef("Home/Roms/Game Boy (GB)"), "Dr. Mario.gb", "")
        st.select(row)
        st.openSelected()
        assertEquals("Library rescanned: 4 games", st.notice.value)
        advanceTimeBy(2_000); runCurrent()                                                  // 4 s: the first timer is gone
        assertEquals("Library rescanned: 4 games", st.notice.value)
        advanceTimeBy(1_000); runCurrent()                                                  // 5 s: three after the second
        assertNull(st.notice.value)
    }

    @Test fun the_rescan_row_scans_under_the_overlay_which_b_cannot_cancel() = runTest {
        val held = HeldSource(source)
        val store = MemoryLibraryIndexStore()
        val st = state(MemorySettings(ContentRef("Home")), held, store = store)
        st.load()
        val row = openLibraryOn(st, SettingsKind.RESCAN)
        source.writeText(ContentRef("Home/Roms/Game Boy (GB)"), "Dr. Mario.gb", "")
        val writes = store.writes
        held.hold = true
        st.onButton(NxButton.A)                                                                  // the counts row: rescan
        assertIs<Screen.Settings>(st.screen.value)                                               // Settings stays underneath
        advanceTimeBy(100); assertFalse(st.loading.value)
        advanceTimeBy(100); assertTrue(st.loading.value)
        assertEquals("Scanning library…", st.loadingMessage.value)
        st.onButton(NxButton.B); assertTrue(st.back())                                           // swallowed: the scan runs on
        assertTrue(st.loading.value)
        assertIs<Screen.Settings>(st.screen.value)
        held.gate.complete(Unit); runCurrent()
        assertFalse(st.loading.value)
        assertEquals(row, st.selection.value.index)
        assertEquals("4 games", gamesLine(st))
        assertEquals("Library rescanned: 4 games", st.notice.value)
        assertEquals(writes + 1, store.writes)
    }

    @Test fun a_hidden_listing_under_the_rescan_overlay_clears_it_and_keeps_the_library() = runTest {
        val held = HeldSource(source)
        val store = MemoryLibraryIndexStore()
        val st = state(MemorySettings(ContentRef("Home")), held, store = store)
        st.load()
        val row = openLibraryOn(st, SettingsKind.RESCAN)
        val writes = store.writes
        held.hold = true
        source.listingFault = ListingFault.UNAVAILABLE
        st.openSelected()
        advanceTimeBy(200); assertTrue(st.loading.value)
        held.gate.complete(Unit); runCurrent()
        assertFalse(st.loading.value)
        assertEquals(row, st.selection.value.index)
        assertEquals("3 games", gamesLine(st))
        assertEquals(listingHiddenNotice, st.notice.value)
        assertEquals(writes, store.writes)
    }

    @Test fun a_fast_rescan_never_flickers_the_overlay() = runTest {
        val st = state(MemorySettings(ContentRef("Home")))
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESCAN })
        val shown = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { st.loading.collect { shown += it } }
        st.openSelected(); runCurrent()
        assertEquals(listOf(false), shown)
        assertEquals("Library rescanned: 3 games", st.notice.value)
    }

    @Test fun a_button_still_clears_the_notice_at_once() = runTest {
        val (st, _) = rescanTapped()
        assertEquals("Library rescanned: 3 games", st.notice.value)
        st.onButton(NxButton.DOWN)
        assertNull(st.notice.value)
        advanceTimeBy(3_000); runCurrent()
        assertNull(st.notice.value)
    }

    @Test fun a_lost_access_notice_from_the_same_rescan_is_kept() = runTest {
        var gone = false
        val src = object : RomsSource by source {
            override suspend fun listChildren(dir: ContentRef): List<Entry> =
                if (gone && dir.value.startsWith("sd/Loose")) throw IllegalArgumentException("revoked") else source.listChildren(dir)
            override suspend fun child(dir: ContentRef, name: String): Entry? =
                if (gone && dir.value.startsWith("sd/Loose")) throw IllegalArgumentException("revoked") else source.child(dir, name)
        }
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val st = state(settings, src)
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESCAN })
        gone = true
        st.onButton(NxButton.A)
        assertIs<Screen.Settings>(st.screen.value)
        assertTrue(st.notice.value!!.startsWith("Lost access to"), st.notice.value)
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
    }

    @Test fun an_extras_art_listing_failure_keeps_the_home_and_lists_the_extras_games() = runTest {
        val src = FakeRomsSource(dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "sd/Loose" to listOf("Kirby.gba", ".media"),
            "sd/Loose/.media" to listOf("Kirby.png"),
        ))
        val throwing = object : RomsSource by src {
            override suspend fun listChildren(dir: ContentRef): List<Entry> =
                if (dir.value == "sd/Loose/.media") throw IllegalArgumentException("revoked") else src.listChildren(dir)
        }
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val st = state(settings, throwing)
        st.load()
        val systems = assertIs<Screen.Systems>(st.screen.value)
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertNull(st.error.value)
        assertEquals(listOf("Kirby.gba"), systems.systems.first { it.tag == "GBA" }.games.map { it.fileName })
        st.rescan()
        assertIs<Screen.Systems>(st.screen.value)
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertEquals(1, settings.extraFolders.size)
    }

    // Art deleted outside the app (a file manager) while away: coming back reads each game's art again, so the index and
    // the lists lose it without a rescan, and it stays in the stored index.
    @Test fun art_deleted_while_away_is_dropped_on_coming_back() = runTest {
        val gb = "Home/Roms/Game Boy (GB)/.media"
        val src = FakeRomsSource(dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", ".media"),
            gb to listOf("boxart"),
            "$gb/boxart" to listOf("Tetris.png"),
        ))
        val st = state(MemorySettings(ContentRef("Home")), src)
        st.load(); advanceUntilIdle()
        fun tetris() = assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GB" }.games.single()
        assertEquals(ContentRef("$gb/boxart/Tetris.png"), tetris().boxartRef)
        src.delete("$gb/boxart/Tetris.png")
        st.onForeground(); advanceUntilIdle()
        assertNull(tetris().boxartRef)
    }

    // Coming back lists only the art folders whose modified time moved since the scan read them: none on a return with
    // nothing changed; a deletion (which bumps its folder's time) is still dropped.
    @Test fun coming_back_lists_only_the_art_folders_that_changed() = runTest {
        val gb = "Home/Roms/Game Boy (GB)/.media"
        val fake = FakeRomsSource(dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", ".media"),
            gb to listOf("boxart", "screenshot"),
            "$gb/boxart" to listOf("Tetris.png"),
            "$gb/screenshot" to listOf("Tetris.png"),
        )).apply { stamps["$gb/boxart"] = 1_000L; stamps["$gb/screenshot"] = 1_000L }
        val src = CountingRomsSource(fake)
        val st = state(MemorySettings(ContentRef("Home")), src)
        st.load(); advanceUntilIdle()
        fun tetris() = assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GB" }.games.single()
        src.calls.clear()
        st.onForeground(); advanceUntilIdle()
        assertTrue(src.calls.listings().none { it.startsWith("listChildren:$gb/") }, "${src.calls}")
        fake.delete("$gb/boxart/Tetris.png")
        fake.stamps["$gb/boxart"] = 2_000L
        src.calls.clear()
        st.onForeground(); advanceUntilIdle()
        assertEquals(listOf("listChildren:$gb/boxart"), src.calls.listings().filter { it.startsWith("listChildren:$gb/") })
        assertNull(tetris().boxartRef)
        assertEquals(ContentRef("$gb/screenshot/Tetris.png"), tetris().screenshotRef)
    }
}
