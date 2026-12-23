package com.nxredux.mobile.ui

import com.nxredux.mobile.library.LibraryIndexCodec
import com.nxredux.mobile.library.ListingFault
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.storage.FakeAllFilesAccess
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.components.flipped
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

/** Settings → Library: its counts and rows, where B lands, and when leaving it reloads the library. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateLibrarySettingsTest : AppStateRig() {
    @Test fun removing_an_extra_refreshes_the_library_count_after_the_background_scan() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val st = state(settings)
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals("6 games", gamesLine(st))           // NDS, GB, GBA + Kirby + two Unassigned
        val extraRow = openLibraryOn(st, SettingsKind.EXTRA)
        st.onButton(NxButton.A)                          // confirm prompt
        st.onButton(NxButton.A)                          // remove
        val after = assertIs<Screen.Settings>(st.screen.value)
        assertNull(after.confirmRemove)
        assertTrue(after.rows.none { it.kind == SettingsKind.EXTRA })
        assertEquals(extraRow, st.selection.value.index)
        assertEquals(SettingsKind.ADD_EXTRA, after.rows[st.selection.value.index].kind)   // the next row, Loose gone
        assertEquals("3 games", gamesLine(st))           // counted after the re-index
    }

    // --- Settings -> Library: one flat page; Default emulators under Emulators ---

    @Test fun the_library_page_shows_its_counts_then_one_flat_list_counting_a_merged_console_once() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), snes)
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val s = assertIs<Screen.Settings>(st.screen.value)
        assertTrue(s.details.isEmpty())                                                            // the counts are the first row
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.RESCAN, "7 games · 2 consoles"),                           // SFC + SUPA are one console; no clock, no Last scan
                SettingsRow(SettingsKind.HOME, "Home folder", "Home"),                              // no group labels or gaps
                SettingsRow(SettingsKind.ADD_EXTRA, "Add ROM folder"),
                SettingsRow(SettingsKind.SAVES, "Saves"),                                           // no Unassigned or Hidden game: no rows for them
            ),
            s.rows,
        )
        assertEquals(0, st.selection.value.index)                                                  // on the counts row
    }

    @Test fun the_library_page_adds_unassigned_then_hidden_only_when_they_hold_games() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val st = state(settings, data = FakeUserData(hidden = listOf(mario)))
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val s = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(
            listOf(SettingsKind.RESCAN, SettingsKind.HOME, SettingsKind.EXTRA, SettingsKind.ADD_EXTRA, SettingsKind.SAVES, SettingsKind.UNASSIGNED, SettingsKind.HIDDEN),
            selectableKinds(st),
        )
        assertEquals(SettingsRow(SettingsKind.UNASSIGNED, "Unassigned games", "2 games"), libraryRow(st, SettingsKind.UNASSIGNED))
        assertEquals(SettingsRow(SettingsKind.HIDDEN, "Hidden games", "1 game"), libraryRow(st, SettingsKind.HIDDEN))
        assertEquals(SettingsRow(SettingsKind.EXTRA, "ROM Folder: Loose", "ROM folder", extra = settings.extraFolders.single()), libraryRow(st, SettingsKind.EXTRA))
        assertEquals(rowIndex(st, SettingsKind.HOME) + 1, s.rows.indexOfFirst { it.kind == SettingsKind.EXTRA })   // right under the home, above Add ROM folder
    }

    @Test fun the_library_page_without_a_home_says_so() = runTest {
        val st = state(MemorySettings())
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals(SettingsRow(SettingsKind.RESCAN, "0 games · 0 consoles"), assertIs<Screen.Settings>(st.screen.value).rows[0])
        assertEquals(SettingsRow(SettingsKind.HOME, "Home folder", "No home folder"), libraryRow(st, SettingsKind.HOME))
    }

    @Test fun library_rows_show_a_file_folders_path() = runTest {
        val settings = MemorySettings(fileHome)
        val st = state(settings, fileSource(), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = localFiles())
        st.load()
        st.addExtra(FileRefs.of("/storage/emulated/0/Loose"))
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals("/storage/emulated/0/NXRedux", libraryRow(st, SettingsKind.HOME).secondary)
        assertEquals(SettingsRow(SettingsKind.EXTRA, "ROM Folder: Loose", "/storage/emulated/0/Loose", extra = settings.extraFolders.single()), libraryRow(st, SettingsKind.EXTRA))
        assertEquals("On", libraryRow(st, SettingsKind.ALL_FILES).secondary)
    }

    @Test fun library_up_and_down_walk_its_flat_list_and_wrap() = runTest {
        val st = state(MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) })
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        assertEquals(SettingsKind.RESCAN, rows[st.selection.value.index].kind)                    // starts on the counts row
        val seen = List(7) { st.onButton(NxButton.DOWN); rows[st.selection.value.index].kind }
        assertEquals(listOf(SettingsKind.HOME, SettingsKind.EXTRA, SettingsKind.ADD_EXTRA, SettingsKind.SAVES, SettingsKind.UNASSIGNED, SettingsKind.RESCAN, SettingsKind.HOME), seen)   // row by row; wraps to the top
        st.onButton(NxButton.UP); st.onButton(NxButton.UP)
        assertEquals(SettingsKind.UNASSIGNED, rows[st.selection.value.index].kind)
    }

    private class FakeMic(override val usable: Boolean = true, var isGranted: Boolean = false) : com.nxredux.mobile.runner.MicAccess {
        var requests = 0
        override fun granted() = isGranted
        override fun request() { requests++ }
    }

    @Test fun micRowAfterAllFiles() = runTest {
        val mic = FakeMic()
        val st = state(MemorySettings(ContentRef("Home")), allFiles = FakeAllFilesAccess(isGranted = true), mic = mic)
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        val at = rows.indexOfFirst { it.kind == SettingsKind.ALL_FILES }
        assertEquals(SettingsKind.MIC_ACCESS, rows[at + 1].kind)
        assertEquals("Microphone access", rows[at + 1].label)
        assertEquals("Off", rows[at + 1].secondary)
        mic.isGranted = true
        st.onAllFilesAccessChanged()
        assertEquals("On", libraryRow(st, SettingsKind.MIC_ACCESS).secondary)
    }

    @Test fun micRowHiddenWhenUnusable() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), mic = FakeMic(usable = false))
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        assertTrue(assertIs<Screen.Settings>(st.screen.value).rows.none { it.kind == SettingsKind.MIC_ACCESS })
        val none = state(MemorySettings(ContentRef("Home")))
        none.load()
        none.openSettings(SettingsSection.LIBRARY)
        assertTrue(assertIs<Screen.Settings>(none.screen.value).rows.none { it.kind == SettingsKind.MIC_ACCESS })
    }

    @Test fun micRowTapRequests() = runTest {
        val mic = FakeMic()
        val st = state(MemorySettings(ContentRef("Home")), mic = mic)
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        st.chooseSetting(rowIndex(st, SettingsKind.MIC_ACCESS), 1)
        assertEquals(1, mic.requests)
        st.select(rowIndex(st, SettingsKind.MIC_ACCESS))
        st.onButton(NxButton.A)
        assertEquals(2, mic.requests)
    }

    @Test fun the_all_files_switch_opens_androids_page_and_follows_the_grant() = runTest {
        val access = FakeAllFilesAccess(declared = true, isGranted = false)
        val st = state(MemorySettings(ContentRef("Home")), allFiles = access)
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val at = rowIndex(st, SettingsKind.ALL_FILES)
        val page = assertIs<Screen.Settings>(st.screen.value)
        val touch = settingsTouchRow(page.rows[at], page.choices[at], page.section)
        assertEquals(NxSettingControl.SWITCH, touch.control)
        assertEquals(0, touch.index)                                                               // Off
        assertEquals("", touch.info)                                                               // a line only for a warning
        assertEquals("Lets cores and saves use your home folder's real path", touch.detail)
        st.chooseSetting(at, 1)                                                                    // the switch flipped by a tap
        assertEquals(1, access.opened)
        assertEquals(at, st.selection.value.index)
        st.onButton(NxButton.A)                                                                    // and by A
        assertEquals(2, access.opened)
        access.isGranted = true
        st.onAllFilesAccessChanged()
        val after = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(1, after.choices[at]?.index)                                                  // On
        assertEquals(at, st.selection.value.index)
    }

    @Test fun library_touch_rows_describe_with_their_state_and_mark_a_problem() = runTest {
        val home = settingsTouchRow(SettingsRow(SettingsKind.HOME, "Home folder", "Not available", warning = true), null, SettingsSection.LIBRARY)
        assertEquals("Not available", home.info)
        assertTrue(home.warning)
        assertTrue(home.opens)
        assertNull(home.value)
        val hidden = settingsTouchRow(SettingsRow(SettingsKind.HIDDEN, "Hidden games", "2 games"), null, SettingsSection.LIBRARY)
        assertEquals("2 games", hidden.info)
        assertTrue(hidden.opens)
        assertFalse(hidden.warning)
        assertTrue(settingsTouchRow(SettingsRow(SettingsKind.SECTION, "Games"), null).section)
        assertTrue(settingsTouchRow(SettingsRow(SettingsKind.GAP, ""), null).spacer)
        assertTrue(settingsTouchPage(Screen.Settings(SettingsSection.LIBRARY, emptyList())))
    }

    @Test fun rescan_says_the_last_scan_and_the_page_gives_it_under_the_counts() = runTest {
        val clock = 1_000_000L
        val st = state(MemorySettings(ContentRef("Home")), now = { clock })
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val s = assertIs<Screen.Settings>(st.screen.value)
        assertTrue(s.details.isEmpty())
        assertEquals(SettingsRow(SettingsKind.RESCAN, "3 games · 3 consoles", "Last scan: ${formatDateTime(clock)}"), s.rows[0])   // under the counts
    }

    @Test fun b_from_hidden_games_lands_on_its_library_row() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), data = FakeUserData(hidden = listOf(mario)))
        st.load()
        val row = openLibraryOn(st, SettingsKind.HIDDEN)
        st.onButton(NxButton.A)
        assertEquals(ListSource.Hidden, assertIs<Screen.Games>(st.screen.value).source)
        st.onButton(NxButton.B)
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(st.screen.value).section)
        assertEquals(row, st.selection.value.index)
        st.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(st.screen.value)
        assertEquals(0, st.selection.value.index)                                                  // B from Library: the menu on Library
    }

    @Test fun the_remove_dialog_over_library_keeps_the_extras_row() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val st = state(settings)
        st.load()
        val row = openLibraryOn(st, SettingsKind.EXTRA)
        st.onButton(NxButton.A)
        assertEquals(loose, assertIs<Screen.Settings>(st.screen.value).confirmRemove)
        st.onButton(NxButton.B)                                                                    // keep it
        assertNull(assertIs<Screen.Settings>(st.screen.value).confirmRemove)
        assertEquals(row, st.selection.value.index)
        assertEquals(listOf(loose), settings.extraFolders)
    }

    @Test fun b_from_the_unassigned_list_returns_to_its_library_row() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val st = state(settings)
        st.load()
        openLibraryOn(st, SettingsKind.UNASSIGNED)
        st.onButton(NxButton.A)
        assertTrue(assertIs<Screen.Games>(st.screen.value).system.unassigned)
        st.onButton(NxButton.B)
        assertEquals(SettingsKind.UNASSIGNED, assertIs<Screen.Settings>(st.screen.value).rows[st.selection.value.index].kind)
    }

    @Test fun the_last_scan_time_is_recorded_on_a_good_scan_only() = runTest {
        var clock = 1_790_000_000_000L
        val store = MemoryLibraryIndexStore()
        val st = state(MemorySettings(ContentRef("Home")), store = store, now = { clock })
        st.load()                                                                                // first start: a scan
        val first = clock
        assertEquals(first, assertNotNull(store.text?.let(LibraryIndexCodec::decode)).scannedAt)
        openLibraryOn(st, SettingsKind.RESCAN)
        assertEquals("Last scan: ${formatDateTime(first)}", assertIs<Screen.Settings>(st.screen.value).rows[0].secondary)
        clock += 3_600_000
        source.listingFault = ListingFault.UNAVAILABLE
        st.onButton(NxButton.A)                                                                  // a failed rescan keeps the old time
        assertEquals("Last scan: ${formatDateTime(first)}", assertIs<Screen.Settings>(st.screen.value).rows[0].secondary)
        source.listingFault = null
        st.dismissNotice()
        st.onButton(NxButton.A)                                                                  // a good one moves it
        assertEquals("Last scan: ${formatDateTime(clock)}", assertIs<Screen.Settings>(st.screen.value).rows[0].secondary)
        assertEquals(clock, assertNotNull(store.text?.let(LibraryIndexCodec::decode)).scannedAt)
        val restarted = state(MemorySettings(ContentRef("Home")), store = store)                 // read back from the stored index
        restarted.load()
        restarted.openSettings(SettingsSection.LIBRARY)
        assertEquals("Last scan: ${formatDateTime(clock)}", assertIs<Screen.Settings>(restarted.screen.value).rows[0].secondary)
    }

    @Test fun leaving_an_unchanged_library_goes_straight_to_the_menu() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettingsMenu(); state.openSettings(SettingsSection.LIBRARY)
        val log = screenLog(state)
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertTrue(log.none { it == Screen.Loading }, log.toString())   // no reload: nothing blanks the page
    }

    @Test fun leaving_library_after_hiding_a_game_reloads_first() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GBA" })
        choose(state, ContextKind.HIDE)
        state.openSettingsMenu(); state.openSettings(SettingsSection.LIBRARY)
        val log = screenLog(state)
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertTrue(Screen.Loading in log, log.toString())
    }

    @Test fun a_rescan_after_adding_a_folder_leaves_library_clean() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettingsMenu(); state.openSettings(SettingsSection.LIBRARY)
        state.addExtra(ContentRef("sd/Loose"))                                  // rescans, back on Library
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(state.screen.value).section)
        val log = screenLog(state)
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertTrue(log.none { it == Screen.Loading }, log.toString())
    }

    @Test fun the_reindex_after_removing_a_folder_leaves_library_clean() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.addExtra(ContentRef("sd/Loose"))
        state.openSettingsMenu(); state.openSettings(SettingsSection.LIBRARY)
        state.select(rowIndex(state, SettingsKind.EXTRA)); state.openSelected(); state.onButton(NxButton.A)   // remove: re-indexed in the background
        val log = screenLog(state)
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertTrue(log.none { it == Screen.Loading }, log.toString())
    }

    @Test fun unassigned_is_a_library_settings_row_not_a_main_menu_row_and_b_returns_to_it() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val state = state(settings)
        state.load()
        assertTrue("" !in rowKinds(state))                               // no Unassigned on the main menu
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val row = rows.single { it.kind == SettingsKind.UNASSIGNED }
        assertEquals("Unassigned games", row.label)
        openUnassigned(state)
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(gamesLabel(games.entries.size), row.secondary)
        assertTrue(state.back())
        val back = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LIBRARY, back.section)
        assertEquals(back.rows.indexOfFirst { it.kind == SettingsKind.UNASSIGNED }, state.selection.value.index)
        val none = state(MemorySettings(ContentRef("Home")))
        none.load(); none.openSettings(SettingsSection.LIBRARY)
        assertTrue(assertIs<Screen.Settings>(none.screen.value).rows.none { it.kind == SettingsKind.UNASSIGNED })
    }
}
