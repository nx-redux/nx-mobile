package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.keyboard.EntryFocus
import com.nxredux.mobile.ui.keyboard.Key
import com.nxredux.mobile.ui.keyboard.KeyPage
import com.nxredux.mobile.ui.keyboard.KeyPos
import com.nxredux.mobile.ui.keyboard.NxKeys

import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.launcher.AppLauncher
import com.nxredux.mobile.launcher.InstalledApp
import com.nxredux.mobile.library.CountingRomsSource
import com.nxredux.mobile.cheats.db.*
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.IndexedExtra
import com.nxredux.mobile.library.IndexedGame
import com.nxredux.mobile.library.LibraryIndex
import com.nxredux.mobile.library.LibraryIndexCodec
import com.nxredux.mobile.library.LibraryScanner
import com.nxredux.mobile.library.ListingFault
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.fits
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.GameSession
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.gpudriver.GpuDriver
import com.nxredux.mobile.gpudriver.GpuDriverChoice
import com.nxredux.mobile.gpudriver.GpuDriverCrash
import com.nxredux.mobile.gpudriver.PackageCheck
import com.nxredux.mobile.settings.Sources
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.settings.AppIconStyle
import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.storage.NoUserData
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.Shortcuts
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import com.nxredux.mobile.scraper.AndroidArtStore
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.storage.ToolPins
import com.nxredux.mobile.storage.UserDataStore
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.nxTap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class AppStateTest : AppStateRig() {
    @Test fun without_a_tree_the_picker_screen_shows() = runTest {
        val picker = RecordingPicker()
        val state = AppState(AppDeps(MemorySettings(), source, RecordingRunner(), picker, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        assertIs<Screen.PickFolder>(state.screen.value)
        state.pickHome()
        assertEquals(1, picker.picks)
    }

    @Test fun with_a_tree_systems_load_then_games_then_launch() = runTest {
        val runner = RecordingRunner()
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        val systems = assertIs<Screen.Systems>(state.screen.value)
        assertTrue(systems.systems.map { it.tag }.containsAll(listOf("GB", "GBA", "NDS")))
        assertTrue(systems.systems.none { it.tag == "PSP" })   // skeleton console with no games is hidden
        assertEquals(1, systems.systems.first { it.tag == "GB" }.gameCount)

        state.openSystem(systems.systems.first { it.tag == "NDS" })
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(listOf("Mario Kart DS"), games.games.map { it.shownName })

        state.play(games.games[0])
        assertEquals(1, runner.launched.size)
        assertEquals("NDS", runner.launched[0].systemTag)
        assertEquals("melondsds", runner.launched[0].core.id)
        assertEquals(ContentRef("Home/Roms/Nintendo DS (NDS)/Mario Kart DS.nds"), runner.launched[0].content)
        assertEquals("Mario Kart DS.nds", runner.launched[0].fileName)
        assertEquals(games.games[0].path, runner.launched.last().gamePath)

        assertTrue(state.back())
        assertIs<Screen.Systems>(state.screen.value)
        assertTrue(!state.back())
    }

    @Test fun a_transient_read_failure_keeps_the_tree_and_shows_the_picker() = runTest {
        val flaky = object : RomsSource {
            override suspend fun listChildren(dir: ContentRef): List<Entry> = throw IllegalStateException("boom")
            override suspend fun readText(file: ContentRef): String? = null
        }
        val settings = MemorySettings(ContentRef("Home"))
        val state = AppState(AppDeps(settings, flaky, RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        assertIs<Screen.PickFolder>(state.screen.value)
        assertNotNull(state.error.value)
        assertEquals(ContentRef("Home"), settings.treeRef)   // transient error must not force a re-pick
    }

    @Test fun back_closes_a_problem_dialog_and_keeps_the_page() = runTest {
        val flaky = object : RomsSource {
            override suspend fun listChildren(dir: ContentRef): List<Entry> = throw IllegalStateException("boom")
            override suspend fun readText(file: ContentRef): String? = null
        }
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), flaky, RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        assertNotNull(state.error.value)
        assertTrue(state.back())
        assertNull(state.error.value)
        assertIs<Screen.PickFolder>(state.screen.value)
    }

    @Test fun a_hidden_listing_keeps_the_index_and_the_tree() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val picker = RecordingPicker()
        val store = MemoryLibraryIndexStore()
        val st = state(settings, picker = picker, store = store)
        st.load()
        val before = assertIs<Screen.Systems>(st.screen.value).systems
        val writes = store.writes
        source.listingFault = ListingFault.UNAVAILABLE
        st.rescan()
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertEquals(listOf(loose), settings.extraFolders)
        assertTrue(picker.forgotten.isEmpty())
        assertEquals(before, assertIs<Screen.Systems>(st.screen.value).systems)
        assertEquals(writes, store.writes)                                                       // the stored index is not replaced
        assertEquals("Storage did not list a folder just now; the library is unchanged. Use Rescan in Settings → Library in a moment.", st.notice.value)
        assertNull(st.error.value)
    }

    @Test fun a_hidden_listing_with_no_index_keeps_the_tree_and_says_to_reopen() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        source.listingFault = ListingFault.UNAVAILABLE
        val st = state(settings)
        st.load()
        assertIs<Screen.PickFolder>(st.screen.value)
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertEquals("Storage did not list the library folders just now. Reopen the app in a moment.", st.error.value)
    }

    @Test fun a_hidden_listing_at_the_start_probe_keeps_the_shown_index_and_says_so() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore()
        state(settings, store = store).load()
        val writes = store.writes
        source.listingFault = ListingFault.UNAVAILABLE
        val st = state(settings, store = store)
        st.load()                                                                                // shows the stored index, then probes the home
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertIs<Screen.Systems>(st.screen.value)
        assertEquals(writes, store.writes)
        assertEquals("Storage did not list a folder just now; the library is unchanged. Use Rescan in Settings → Library in a moment.", st.notice.value)
        assertNull(st.error.value)
    }

    @Test fun coreless_systems_are_hidden_from_the_list() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        val systems = assertIs<Screen.Systems>(state.screen.value)
        assertTrue(systems.systems.map { it.tag }.containsAll(listOf("GB", "GBA", "NDS")))
        assertTrue(systems.systems.none { it.tag == "C64" })
        assertTrue(systems.systems.all { it.core != null })   // Commodore 64 (no core) is not shown
    }

    @Test fun buttons_move_the_selection_wrapping_to_the_bottom_and_a_opens_b_goes_back() = runTest {
        val runner = RecordingRunner()
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        val systems = assertIs<Screen.Systems>(state.screen.value).systems
        val nds = systems.indexOfFirst { it.tag == "NDS" }
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)                         // wraps to the last row (the last console; Tools is a tab)
        assertEquals(systems.size - 1, state.selection.value.index)
        repeat(systems.size - 1 - nds) { state.onButton(NxButton.UP) }   // up to Nintendo DS
        assertEquals(nds, state.selection.value.index)
        state.onButton(NxButton.A)
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("NDS", games.system.tag)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.A)                          // opens Mario Kart DS
        assertEquals(1, runner.launched.size)
        state.onButton(NxButton.B)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(nds, state.selection.value.index)      // remembered
    }
    @Test fun tap_selects_then_opens() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.select(1); assertEquals(1, state.selection.value.index)
        state.openSelected(); assertIs<Screen.Games>(state.screen.value)
    }

    @Test fun the_skeleton_is_created_on_load_and_the_list_ends_with_tools() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to emptyList()))
        val state = state(MemorySettings(ContentRef("Home")), src)
        state.load()
        assertTrue("Home/Roms/Game Boy (GB)" in src.written)
        assertTrue("Home/Bios/GB" in src.written)
        assertTrue("Home/Saves" !in src.written)   // saves live inside the app: the home folder gets no Saves/
        val systems = assertIs<Screen.Systems>(state.screen.value)
        assertTrue(systems.systems.isEmpty())                // every skeleton console is empty, so all are hidden
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.TOOLS), systems.tabs.map { it.category })   // Home and the Tools tab
        state.onButton(NxButton.A)                           // Pick a game: no Consoles tab, stays
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.R1)
        assertEquals(2, state.selection.value.count)         // Cheats & Patches, Settings
        state.onButton(NxButton.UP)                          // wraps to the last row (Settings)
        state.onButton(NxButton.A)
        assertIs<Screen.SettingsMenu>(state.screen.value)
    }

    @Test fun a_re_picked_home_gets_its_skeleton_too() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to emptyList(), "Home2" to emptyList()))
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, src)
        state.load()
        settings.treeRef = ContentRef("Home2")
        state.load()
        assertTrue("Home2/Roms" in src.written)
        assertTrue("Home2/Bios" in src.written)
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun opening_a_system_makes_no_source_call() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting)
        st.load()
        counting.calls.clear()
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "NDS" })
        assertEquals(listOf("Mario Kart DS"), assertIs<Screen.Games>(st.screen.value).games.map { it.shownName })
        assertEquals(emptyList<String>(), counting.calls)
    }

    @Test fun a_usable_index_shows_systems_before_any_source_call() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))
        lateinit var st: AppState
        val early = ArrayList<String>()
        val counting = CountingRomsSource(source) { if (st.screen.value !is Screen.Systems) early += it }
        st = state(settings, counting, store = store)
        st.load()
        assertEquals(listOf("GB", "GBA", "NDS"), assertIs<Screen.Systems>(st.screen.value).systems.map { it.tag })
        assertEquals(emptyList<String>(), early)                               // nothing touched the tree before the list showed
        // then only the background home probe lists, and the skeleton lists Roms once (this home misses console folders)
        assertEquals(listOf("listChildren:Home", "listChildren:Home/Roms"), counting.calls.listings())
        assertEquals(0, store.writes)
    }

    @Test fun a_missing_garbled_old_or_mismatched_index_scans_and_writes_a_fresh_one() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val good = scannedIndex(settings)
        val cases = listOf(
            null,
            "{ not json",
            LibraryIndexCodec.encode(good.copy(version = 1)),
            LibraryIndexCodec.encode(good.copy(version = LibraryIndex.VERSION + 1)),
            LibraryIndexCodec.encode(good.copy(home = "Elsewhere")),
            LibraryIndexCodec.encode(good.copy(defaultTags = mapOf("gba" to "MGBA"))),
            LibraryIndexCodec.encode(good.copy(extras = listOf(IndexedExtra("Loose-d116b9e3", "sd/Loose")))),
        )
        for (stored in cases) {
            val store = MemoryLibraryIndexStore(stored)
            val counting = CountingRomsSource(source)
            val st = state(settings, counting, store = store)
            st.load()
            assertIs<Screen.Systems>(st.screen.value)
            assertTrue("listChildren:Home/Roms" in counting.calls, "no scan for $stored")
            val written = assertNotNull(store.text?.let(LibraryIndexCodec::decode))
            assertTrue(written.fits(ContentRef("Home"), settings.extraFolders, settings.defaultTags))
            assertEquals(1, store.writes)
        }
    }

    @Test fun extras_in_another_order_keep_the_index_but_a_changed_default_tag_rescans_on_back() = runTest {
        val a = ExtraFolder(Sources.idFor("Loose", ContentRef("sd/Loose")), ContentRef("sd/Loose"))
        val b = ExtraFolder(Sources.idFor("Mixed", ContentRef("sd/Mixed")), ContentRef("sd/Mixed"))   // no such folder: scans empty
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(a, b) }
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))
        settings.extraFolders = listOf(b, a)
        val counting = CountingRomsSource(source)
        val st = state(settings, counting, store = store)
        st.load()
        assertEquals(listOf("listChildren:Home", "listChildren:Home/Roms"), counting.calls.listings())   // same set of extras: no scan (probe + skeleton only)
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.consoleId == "gba" })
        st.padStep(NxButton.RIGHT)                                             // GBA -> MGBA
        counting.calls.clear()
        st.onButton(NxButton.B)
        assertTrue("listChildren:Home/Roms" in counting.calls)                  // the index no longer fits: scanned
        assertEquals("MGBA", assertNotNull(store.text?.let(LibraryIndexCodec::decode)).defaultTags["gba"])
        val lib = assertIs<Screen.Settings>(st.screen.value)                    // back on Emulators, on Default emulators
        assertEquals(SettingsSection.EMULATORS, lib.section)
        assertEquals(SettingsKind.DEFAULTS, lib.rows[st.selection.value.index].kind)
        counting.calls.clear()
        st.onButton(NxButton.B)
        assertTrue("listChildren:Home/Roms" !in counting.calls)                 // the rescan's index fits: no second scan
        assertIs<Screen.SettingsMenu>(st.screen.value)                          // B from Emulators lands on the Settings menu
        st.onButton(NxButton.B); st.onButton(NxButton.B)                        // Tools, then the main menu
        assertTrue(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "MGBA" }.games.any { it.fileName == "Kirby.gba" })
    }

    @Test fun load_after_skipping_the_first_extra_reads_the_index_without_a_scan() = runTest {
        val counting = CountingRomsSource(source)
        val store = MemoryLibraryIndexStore()
        val st = state(MemorySettings(), counting, store = store)
        st.load()
        st.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(st.screen.value)
        assertEquals(1, store.writes)
        counting.calls.clear()
        st.onButton(NxButton.B)
        assertIs<Screen.Systems>(st.screen.value)
        assertEquals(listOf("listChildren:Home"), counting.calls.listings())
        assertEquals(1, store.writes)
    }

    @Test fun the_home_probe_clears_a_gone_home_and_ignores_a_transient_failure() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val stored = LibraryIndexCodec.encode(scannedIndex(settings))
        val store = MemoryLibraryIndexStore(stored)
        val gone = object : RomsSource by source {
            override suspend fun listChildren(dir: ContentRef): List<Entry> = throw IllegalArgumentException("Folder no longer exists")
        }
        val st = state(settings, gone, store = store)
        st.load()
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()                   // one retry first: a card's root can lag its mount
        assertIs<Screen.PickFolder>(st.screen.value)
        assertNull(settings.treeRef)
        assertNull(store.text)
        assertEquals("Could not read the home folder: Folder no longer exists", st.error.value)

        val flakySettings = MemorySettings(ContentRef("Home"))
        val flaky = object : RomsSource by source {
            override suspend fun listChildren(dir: ContentRef): List<Entry> = throw IllegalStateException("busy")
        }
        val st2 = state(flakySettings, flaky, store = MemoryLibraryIndexStore(stored))
        st2.load()
        assertIs<Screen.Systems>(st2.screen.value)
        assertEquals(ContentRef("Home"), flakySettings.treeRef)
        assertNull(st2.error.value)
    }

    @Test fun a_failed_index_write_deletes_the_older_index() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))   // an older copy that still fits
        store.failWrites = true
        val st = state(settings, store = store)
        st.rescan()
        assertIs<Screen.Systems>(st.screen.value)
        assertNull(store.text)                                                   // the next start scans instead of trusting it
        assertEquals(1, store.deletes)
    }

    @Test fun removing_an_extra_rewrites_the_index_and_back_goes_straight_to_the_menu() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val store = MemoryLibraryIndexStore()
        val counting = CountingRomsSource(source)
        val st = state(settings, counting, store = store)
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        st.select(rowIndex(st, SettingsKind.EXTRA)); st.openSelected(); st.onButton(NxButton.A)   // remove Loose
        assertEquals(2, store.writes)
        assertEquals(emptyList<IndexedExtra>(), assertNotNull(store.text?.let(LibraryIndexCodec::decode)).extras)
        counting.calls.clear()
        st.onButton(NxButton.B)                                                 // Library -> menu: the re-index is current, no reload
        assertEquals(emptyList<String>(), counting.calls.listings())
        assertIs<Screen.SettingsMenu>(st.screen.value)
        st.onButton(NxButton.B); st.onButton(NxButton.B)
        assertTrue(assertIs<Screen.Systems>(st.screen.value).systems.none { it.unassigned })
    }

    @Test fun a_tag_change_moves_the_game_in_the_index_without_a_scan() = runTest {
        val store = MemoryLibraryIndexStore()
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting, store = store)
        st.load()
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" })
        counting.calls.clear()
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)   // Emulator -> MGBA
        val games = assertIs<Screen.Games>(st.screen.value)
        assertEquals("MGBA", games.system.tag)
        assertEquals(listOf("Mario"), games.games.map { it.shownName })
        assertEquals(emptyList<String>(), counting.calls.listings())
        val saved = assertNotNull(store.text?.let(LibraryIndexCodec::decode))
        assertEquals(listOf("Mario.gba"), saved.systems.first { it.tag == "MGBA" }.games.map { it.file })
        assertEquals(emptyList<IndexedGame>(), saved.systems.first { it.tag == "GBA" }.games)   // kept at 0: it has a home folder
        assertEquals(2, store.writes)
        st.back()
        val systems = assertIs<Screen.Systems>(st.screen.value).systems
        assertTrue(systems.none { it.tag == "GBA" })                                            // empty: hidden from the list
        assertEquals(systems.indexOfFirst { it.tag == "MGBA" }, st.selection.value.index)
        assertEquals(systems.size, st.selection.value.count)       // the Consoles tab (Tools is a tab of its own)
    }

    @Test fun assigning_the_last_unassigned_game_removes_unassigned_from_the_list() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to emptyList(), "sd/One" to listOf("thing.chd")))
        val one = ExtraFolder(Sources.idFor("One", ContentRef("sd/One")), ContentRef("sd/One"))
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(one) }
        val st = state(settings, src)
        st.load()
        assertEquals(emptyList(), assertIs<Screen.Systems>(st.screen.value).systems)             // the skeleton consoles are all empty
        openUnassigned(st)
        choose(st, ContextKind.CONSOLE)                                     // Console submenu
        val sub = assertIs<Screen.Games>(st.screen.value).menu!!.sub!!
        repeat(sub.values.indexOf("psp")) { st.onButton(NxButton.DOWN) }
        st.onButton(NxButton.A)
        assertEquals("thing.chd\tPSP\n", src.textAt("Home/Roms/.sources/${one.id}/systems.txt"))
        assertEquals("PSP", assertIs<Screen.Games>(st.screen.value).system.tag)
        st.back()
        assertEquals(listOf("PSP"), assertIs<Screen.Systems>(st.screen.value).systems.map { it.tag })
        assertEquals(ListSelection(0, 1), st.selection.value)                                   // PSP, the Consoles tab's only row
        st.openSettings(SettingsSection.LIBRARY)
        assertTrue(assertIs<Screen.Settings>(st.screen.value).rows.none { it.kind == SettingsKind.UNASSIGNED })   // nothing left to assign
    }

    @Test fun a_failed_index_write_after_a_move_deletes_the_index_and_the_next_start_scans() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore()
        val st = state(settings, store = store)
        st.load()
        assertNotNull(store.text)
        store.failWrites = true
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" })
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)
        assertEquals("MGBA", assertIs<Screen.Games>(st.screen.value).system.tag)                // the in-memory index has the move
        assertNull(store.text)
        store.failWrites = false
        val counting = CountingRomsSource(source)
        val next = state(settings, counting, store = store)
        next.load()
        assertTrue("listChildren:Home/Roms" in counting.calls)
        assertTrue(assertIs<Screen.Systems>(next.screen.value).systems.first { it.tag == "MGBA" }.games.any { it.fileName == "Mario.gba" })
    }

    private fun TestScope.toolPinState(files: MemoryPrivateFiles, data: FakeUserData = FakeUserData()): AppState {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), data, cheatDb = cheatDb(FakeCheatDbPlatform(), scope),
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
    }

    @Test fun a_tool_row_pins_and_unpins_into_the_private_file_never_shortcuts() = runTest {
        val files = MemoryPrivateFiles()
        val data = FakeUserData()
        val state = toolPinState(files, data)
        state.load(); advanceUntilIdle()
        state.openTools()
        assertEquals(ToolKind.CHEAT_DB, state.screen.value.toolRows()[0].kind)
        state.onButton(NxButton.MENU)
        val menu = assertIs<Screen.Systems>(state.screen.value).menu!!
        assertEquals(listOf(ContextItem(ContextKind.PIN_TOOL, "Pin to Home")), menu.items)
        assertEquals("Cheats & Patches", menu.tool?.label)
        state.onButton(NxButton.A)                                       // Unconfined: the write and rebuild run now
        assertEquals("Pinned", state.notice.value)                      // before its auto-clear
        assertEquals(listOf("CHEAT_DB"), state.toolPins)
        assertEquals("CHEAT_DB", files.files[ToolPins.FILE])
        assertEquals(setOf(ToolPins.FILE), files.files.keys.filter { !it.endsWith(".json") }.toSet())   // no shortcuts.txt beside it
        assertEquals(emptyList(), data.pins)                                                           // and no game pin written
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)

        state.openContextMenu(1)                                         // a long press on Settings
        assertEquals(1, state.selection.value.index)
        assertEquals(listOf(ContextKind.PIN_TOOL), menuKinds(state))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals("CHEAT_DB\nSETTINGS", files.files[ToolPins.FILE])

        state.select(0)
        assertEquals(listOf(ContextKind.UNPIN_TOOL), run { state.onButton(NxButton.MENU); menuKinds(state) })
        assertEquals("Unpin from Home", assertIs<Screen.Systems>(state.screen.value).menu!!.items[0].label)
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(listOf("SETTINGS"), state.toolPins)
        assertEquals("SETTINGS", files.files[ToolPins.FILE])
        assertEquals(emptyList(), data.pins)
    }

    @Test fun tool_pins_load_from_the_private_file_and_a_bad_read_is_empty() = runTest {
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "SETTINGS\nBOGUS\nSETTINGS\n" }
        val state = toolPinState(files)
        state.load(); advanceUntilIdle()
        assertEquals(listOf("SETTINGS"), state.toolPins)
        state.openTools(); state.select(1)
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.UNPIN_TOOL), menuKinds(state))

        val broken = object : PrivateFiles {
            override suspend fun read(name: String): String? = throw IllegalStateException("unreadable")
            override suspend fun write(name: String, text: String) = throw IllegalStateException("read-only")
        }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val st = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), FakeUserData(), cheatDb = cheatDb(FakeCheatDbPlatform(), scope),
            privateFiles = broken, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        st.load(); advanceUntilIdle()
        assertEquals(emptyList(), st.toolPins)
        st.openTools()
        choose(st, ContextKind.PIN_TOOL); advanceUntilIdle()
        assertEquals(emptyList(), st.toolPins)                            // the write failed: nothing pinned
        assertEquals("Could not save the pin", st.error.value)
        assertNull(assertIs<Screen.Systems>(st.screen.value).menu)
    }

    @Test fun tools_tab_follows_the_consoles_and_lists_the_tools() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        val main = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), main.tabs.map { it.category })
        state.onConsoles()
        assertEquals(main.systems.size, state.selection.value.count)   // the Consoles tab: one row per console
        state.onButton(NxButton.R1)
        assertEquals(listOf(ToolRow(ToolKind.CHEAT_DB, "Cheats & Patches", null), ToolRow(ToolKind.SETTINGS, "NX Settings", null)), state.screen.value.toolRows())
        assertEquals(ListSelection(0, 2), state.selection.value)
        state.onButton(NxButton.R1)                                    // wraps back to Home
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun without_a_controller_the_tool_opens_nothing() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.openTools()
        assertNull(state.screen.value.toolRows()[0].secondary)
        state.openSelected()
        state.screen.value.toolRows()   // A does nothing: still on the Tools tab
    }

    @Test fun tools_page_state_follows_the_controller() = runTest {
        val fake = FakeCheatDbPlatform().apply { downloadGate = CompletableDeferred() }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = stateWithTools(fake, scope)
        state.openTools()
        state.cheatDb!!.download()
        assertIs<CheatDbState.Downloading>(state.cheatDb!!.state.value)
        fake.downloadGate!!.complete(Unit)
        assertIs<CheatDbState.Installed>(state.cheatDb!!.state.value)
        assertEquals("Cheats & Patches installed: 1 files for 1 systems", state.notice.value)
        state.onButton(NxButton.DOWN)
        assertNull(state.notice.value)   // the next button clears the pill
    }

    @Test fun cheat_db_page_actions_dispatch_to_the_controller() = runTest {
        val fake = FakeCheatDbPlatform()
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = stateWithTools(fake, scope)
        state.openTools()
        state.openSelected()                                          // Cheats & Patches
        assertEquals(Screen.CheatDb(), state.screen.value)
        assertEquals(ListSelection(0, 1), state.selection.value)   // one row: Download
        state.onButton(NxButton.A)                                    // Download
        assertIs<CheatDbState.Installed>(state.cheatDb!!.state.value)
        assertEquals(ListSelection(0, 2), state.selection.value)   // rows re-counted after the state change
        state.onButton(NxButton.DOWN)                                 // Remove
        state.onButton(NxButton.A)
        assertEquals(Screen.CheatDb(confirmRemove = true), state.screen.value)
        state.onButton(NxButton.B)
        assertEquals(Screen.CheatDb(), state.screen.value)           // B closes the confirm first
        state.onButton(NxButton.A); state.onButton(NxButton.A)        // confirm
        assertEquals(CheatDbState.NotInstalled, state.cheatDb!!.state.value)
        assertEquals("Cheats & Patches removed", state.notice.value)
        state.onButton(NxButton.B)
        state.screen.value.toolRows()
    }

    @Test fun b_while_busy_cancels_and_stays() = runTest {
        val fake = FakeCheatDbPlatform().apply { downloadGate = CompletableDeferred() }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = stateWithTools(fake, scope)
        state.openTools(); state.openSelected()
        state.onButton(NxButton.A)
        assertIs<CheatDbState.Downloading>(state.cheatDb!!.state.value)
        state.onButton(NxButton.B)
        assertEquals(CheatDbState.NotInstalled, state.cheatDb!!.state.value)
        assertEquals(Screen.CheatDb(), state.screen.value)
    }

    @Test fun a_failure_shows_the_problem_dialog() = runTest {
        val fake = FakeCheatDbPlatform().apply { downloadError = CheatDbException(CheatDbException.Kind.NETWORK) }
        val state = stateWithTools(fake, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.openTools(); state.openSelected()
        state.onButton(NxButton.A)
        assertEquals("Download failed (check Wi-Fi)", state.error.value)
        state.onButton(NxButton.B)   // dismisses the dialog only
        assertNull(state.error.value)
        assertEquals(Screen.CheatDb(), state.screen.value)
    }

    /** Game Tracker (pinned on Home) open on two games, Tetris and Kirby; [sessions] answers each game id's sessions read. */
    private suspend fun TestScope.gameTracker(sessions: MutableList<Long>): AppState {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "GAME_TIME" }   // Game Tracker pinned on Home
        val data = object : GameTimeData by NoGameTime {
            override suspend fun totals() = listOf(total(tetris, "Tetris", 60_000L), total("/Roms/kirby.gb", "Kirby", 30_000L))
            override suspend fun sessions(target: Long): com.nxredux.mobile.gametime.GameSessions {
                sessions += target
                return com.nxredux.mobile.gametime.GameSessions(listOf(com.nxredux.mobile.gametime.GameSession("s$target", target, "dev", "Fold", 1_000L, 61_000L, 60_000L)))
            }
        }
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), FakeUserData(recents = listOf(Recent(tetris))),
            gameTime = data, privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        state.selectHome { it is MainRow.PinnedTool }
        state.onButton(NxButton.A); advanceUntilIdle()
        advanceUntilIdle()   // the art map decodes on deps.compute, the test scheduler
        return state
    }

    // The index in memory is the one shown: a write that failed must not leave Game Tracker without the library's art.
    @Test fun game_tracker_art_comes_from_the_index_in_memory_even_when_it_was_not_stored() = runTest {
        val media = "Home/Roms/Game Boy (GB)/.media"
        val src = FakeRomsSource(dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", ".media"),
            media to listOf("boxart"),
            "$media/boxart" to listOf("Tetris.png"),
        ))
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "GAME_TIME" }
        val store = MemoryLibraryIndexStore().apply { failWrites = true }
        val data = object : GameTimeData by NoGameTime { override suspend fun totals() = listOf(total(tetris, "Tetris", 60_000L)) }
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), src, RecordingRunner(), RecordingPicker(), FakeUserData(),
            indexStore = store, gameTime = data, privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        assertNull(store.text)
        state.selectHome { it is MainRow.PinnedTool }
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals("$media/boxart/Tetris.png", assertIs<Screen.GameTime>(state.screen.value).rows.single().art)
    }

    // A console's list (for a merged console, sorted and labelled over all its games) is built once per library, not on
    // every open or, in dual screen, every highlight.
    @Test fun a_consoles_list_is_built_once_per_library() = runTest {
        val src = FakeRomsSource(dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy Advance (GBA)", "Game Boy (GB)"),
            "Home/Roms/Game Boy Advance (GBA)" to listOf("Zelda.gba", "Mario.gba"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
        ))
        val st = state(MemorySettings(ContentRef("Home")), src)
        st.load(); advanceUntilIdle()
        fun open(): List<Listed> {
            st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" })
            return assertIs<Screen.Games>(st.screen.value).entries.also { st.onButton(NxButton.B) }
        }
        val first = open()
        assertEquals(listOf("Mario.gba", "Zelda.gba"), first.map { it.game.fileName })
        assertSame(first, open())
        src.delete("Home/Roms/Game Boy Advance (GBA)/Zelda.gba")
        st.rescan(); advanceUntilIdle()
        assertEquals(listOf("Mario.gba"), open().map { it.game.fileName })   // the new library's list
    }

    private fun AppState.sessionsOf(): String = assertIs<Screen.GameTimeSessions>(screen.value).game.name

    @Test fun game_tracker_a_opens_a_games_sessions_and_b_returns_to_its_row() = runTest {
        val reads = mutableListOf<Long>()
        val state = gameTracker(reads)
        state.onButton(NxButton.DOWN)
        state.onButton(NxButton.A); advanceUntilIdle()                                   // A: Kirby's sessions
        assertEquals("Kirby", state.sessionsOf())
        val parent = state.gameTimeParent(state.screen.value)!!                          // the left pane beside them: the list, Kirby lit
        assertEquals(1, parent.row); assertEquals(listOf("Tetris", "Kirby"), parent.screen.rows.map { it.total.name })
        state.onButton(NxButton.A); state.onButton(NxButton.MENU); advanceUntilIdle()    // read-only rows
        assertEquals("Kirby", state.sessionsOf()); assertEquals(1, reads.size)
        state.onButton(NxButton.B); advanceUntilIdle()                                   // B: back to the list, on Kirby
        assertNull(assertIs<Screen.GameTime>(state.screen.value).modal); assertEquals(1, state.selection.value.index)
        assertNull(state.gameTimeParent(state.screen.value))
        state.onButton(NxButton.B); advanceUntilIdle()                                   // B again leaves the tool
        assertTrue(state.screen.value !is Screen.GameTime)
    }

    @Test fun game_tracker_one_tap_opens_sessions_and_the_row_menu_opens_on_menu_only() = runTest {
        val state = gameTracker(mutableListOf())
        state.onButton(NxButton.MENU); advanceUntilIdle()                                // MENU (and a long press, which sends MENU)
        assertIs<GameTimeModal.Options>(assertIs<Screen.GameTime>(state.screen.value).modal)
        state.onButton(NxButton.B); advanceUntilIdle()                                   // B closes the menu
        assertNull(assertIs<Screen.GameTime>(state.screen.value).modal)
        nxTap(1, selected = false, opens = true, state::select) { state.openSelected() }   // one tap on another row: its sessions
        advanceUntilIdle()
        assertEquals("Kirby", state.sessionsOf())
        nxTap(0, selected = false, opens = true, state::select) { state.openSelected() }   // a tap on a session row: nothing
        advanceUntilIdle()
        assertEquals("Kirby", state.sessionsOf()); assertEquals(0, state.selection.value.index)
    }

    @Test fun game_tracker_split_a_tap_on_another_game_on_the_left_opens_its_sessions_directly() = runTest {
        val reads = mutableListOf<Long>()
        val state = gameTracker(reads)
        state.onButton(NxButton.A); advanceUntilIdle()                                   // Tetris's sessions, the list on the left
        assertEquals("Tetris", state.sessionsOf())
        val tap = { i: Int -> nxTap(i, selected = i == state.gameTimeParent(state.screen.value)?.row, opens = true, state::gameTimeParentTap, state::gameTimeParentTap) }
        tap(0); advanceUntilIdle()                                                       // the game already open: nothing
        assertEquals("Tetris", state.sessionsOf()); assertEquals(1, reads.size)
        tap(1); advanceUntilIdle()                                                       // Kirby: straight to its sessions, one read
        assertEquals("Kirby", state.sessionsOf()); assertEquals(2, reads.size)
        assertEquals(1, state.gameTimeParent(state.screen.value)!!.row)
        state.onButton(NxButton.B); advanceUntilIdle()                                   // B: the list, on Kirby
        assertIs<Screen.GameTime>(state.screen.value); assertEquals(1, state.selection.value.index)
    }

    @Test fun an_index_from_version_1_is_rescanned_once_after_the_update() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings).copy(version = 1)))
        val counting = CountingRomsSource(source)
        val st = state(settings, counting, store = store)
        st.load()
        assertIs<Screen.Systems>(st.screen.value)
        assertTrue("listChildren:Home/Roms/Game Boy (GB)" in counting.calls)   // scanned
        assertEquals(LibraryIndex.VERSION, LibraryIndexCodec.decode(store.text!!)!!.version)
        assertEquals(1, store.writes)
        val again = CountingRomsSource(source)
        state(settings, again, store = store).load()
        assertTrue("listChildren:Home/Roms/Game Boy (GB)" !in again.calls)    // once: the next start uses the new index
    }

    // --- The menu on the second display ---

    @Test fun skinDualMenuTurnsTheDualMenuOn() = runTest {
        val f = panelFixture()
        f.state.onSkinDualMenu(true)
        assertTrue(f.state.dualMenu.value)
        assertFalse(f.state.displayDualMenu.value)
    }

    @Test fun displayOffKeepsSkinDual() = runTest {
        val f = panelFixture()
        f.state.onSkinDualMenu(true)
        f.state.onDualMenu(false)   // the second display's sync, no display there
        assertTrue(f.state.dualMenu.value)
        f.state.onDualMenu(true)
        assertTrue(f.state.displayDualMenu.value)
        f.state.onDualMenu(false); f.state.onSkinDualMenu(false)
        assertFalse(f.state.dualMenu.value)
    }

    @Test fun game_info_joins_game_time_by_path_and_refreshes_when_a_game_is_recorded() = runTest {
        val path = mario   // a game the test library holds
        var total = GameTotal(1, "Mario", "GBA", path, totalMs = 7_200_000, plays = 3, lastPlayedAt = 123L)
        val data = object : GameTimeData by NoGameTime { override suspend fun byPath() = mapOf(path to total) }
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"))), gameTime = data)
        state.load(); advanceUntilIdle()
        assertEquals(GameInfo(123L, 7_200_000, null, 3L), state.gameInfo.value[path])
        total = total.copy(totalMs = 9_000_000, plays = 4, lastPlayedAt = 456L)
        state.selectHome { it is MainRow.Pin }; state.onButton(NxButton.A); advanceUntilIdle()   // the pin launches Mario: recorded
        assertEquals(GameInfo(456L, 9_000_000, null, 4L), state.gameInfo.value[path])
    }

    @Test fun game_info_carries_play_counts() = runTest {
        val path = mario
        val total = GameTotal(1, "Mario", "GBA", path, totalMs = 1_000, plays = 23, lastPlayedAt = 1L)
        val data = object : GameTimeData by NoGameTime { override suspend fun byPath() = mapOf(path to total) }
        val state = state(MemorySettings(ContentRef("Home")), gameTime = data)
        state.load(); advanceUntilIdle()
        assertEquals(23L, state.gameInfo.value[path]?.plays)
    }

    @Test fun a_game_info_refresh_asked_for_during_one_runs_once_after_it_not_in_parallel() = runTest {
        val path = mario
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        var active = 0
        var maxActive = 0
        var total = GameTotal(1, "Mario", "GBA", path, totalMs = 1_000, plays = 1, lastPlayedAt = 1L)
        val data = object : GameTimeData by NoGameTime {
            override suspend fun byPath(): Map<String, GameTotal> {
                calls++; active++; maxActive = maxOf(maxActive, active)
                val seen = total
                if (calls == 1) gate.await()   // the first read is slow
                active--
                return mapOf(path to seen)
            }
        }
        val state = state(MemorySettings(ContentRef("Home")), gameTime = data)
        state.load()                                                     // the first refresh starts and waits
        total = total.copy(totalMs = 2_000, lastPlayedAt = 2L)
        state.onForeground(); state.onForeground()                       // asked for twice while it runs
        assertEquals(1, calls)                                           // not started beside it
        gate.complete(Unit); advanceUntilIdle()
        assertEquals(2, calls)                                           // one re-run for both asks, not lost
        assertEquals(1, maxActive)
        assertEquals(GameInfo(2L, 2_000, null, 1L), state.gameInfo.value[path])   // the re-run's (newer) answer
    }

    @Test fun tools_is_a_tab_and_b_from_a_tool_page_lands_back_on_it() = runTest {
        val state = pinnedLibrary()
        state.openTools()
        val tools = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.TOOLS, tools.category)
        val settingsAt = tools.rows.indexOfFirst { (it as MainRow.Tool).row.kind == ToolKind.SETTINGS }
        state.select(settingsAt); state.onButton(NxButton.A)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.TOOLS, back.category)
        assertEquals(settingsAt, state.selection.value.index)
    }

    @Test fun an_app_on_the_top_screen_ends_the_main_menus_menu_with_its_actions() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        val ran = mutableListOf<TopScreenAction>()
        state.topScreenAction = { ran += it; null }
        state.onScreenApps("Video", null)
        state.select(0); state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.OPEN_CONSOLES, ContextKind.MOVE_TOP_APP_DOWN, ContextKind.CLOSE_TOP_APP), menuKinds(state).takeLast(3))
        val menu = assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals(listOf("Move Video to bottom screen", "Close Video"), menu.items.takeLast(2).map { it.label })
        state.onButton(NxButton.B)
        choose(state, ContextKind.CLOSE_TOP_APP)
        assertEquals(listOf(TopScreenAction.CLOSE), ran)
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        state.onScreenApps(null, null)
        state.onButton(NxButton.MENU)
        assertEquals(ContextKind.OPEN_CONSOLES, menuKinds(state).last())
        state.onButton(NxButton.B)
        state.onScreenApps("Video", null)
        state.selectTab(1); state.gamesTab()                                  // the Games tab: its game's menu ends with them too
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.MOVE_TOP_APP_DOWN, ContextKind.CLOSE_TOP_APP), menuKinds(state).takeLast(2), menuKinds(state).toString())
    }

    @Test fun an_app_on_each_screen_offers_swap_and_both_moves() {
        assertEquals(
            listOf(ContextItem(ContextKind.SWAP_SCREENS, "Swap screens"), ContextItem(ContextKind.MOVE_TOP_APP_DOWN, "Move Video to bottom screen"),
                ContextItem(ContextKind.MOVE_BOTTOM_APP_UP, "Move Racer to top screen"), ContextItem(ContextKind.CLOSE_TOP_APP, "Close Video")),
            topScreenItems("Video", "Racer"),
        )
        assertEquals(emptyList(), topScreenItems(null, null))
    }

    @Test fun a_bottom_app_with_the_top_free_offers_only_its_move_up() =
        assertEquals(listOf(ContextItem(ContextKind.MOVE_BOTTOM_APP_UP, "Move Racer to top screen")), topScreenItems(null, "Racer"))

    @Test fun the_touch_button_moves_the_bottom_app_up_while_the_top_is_free() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        val ran = mutableListOf<TopScreenAction>()
        state.topScreenAction = { ran += it; null }
        assertFalse(state.topScreenActions.value)
        state.onScreenApps(null, "Racer")
        assertTrue(state.topScreenActions.value)
        assertTrue(state.openTopScreenMenu())
        assertEquals(listOf(ContextKind.MOVE_BOTTOM_APP_UP), menuKinds(state))
        state.onButton(NxButton.A)
        assertEquals(listOf(TopScreenAction.BOTTOM_TO_TOP), ran)
        state.onScreenApps(null, null)
        assertFalse(state.topScreenActions.value)
    }

    @Test fun a_bottom_app_with_the_top_free_ends_the_main_menus_menu() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        state.onScreenApps(null, "Racer")
        state.select(0); state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.OPEN_CONSOLES, ContextKind.MOVE_BOTTOM_APP_UP), menuKinds(state).takeLast(2))
    }

    @Test fun each_action_kind_runs_its_action() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        val ran = mutableListOf<TopScreenAction>()
        state.topScreenAction = { ran += it; null }
        state.onScreenApps("Video", "Racer")
        for (kind in listOf(ContextKind.SWAP_SCREENS, ContextKind.MOVE_TOP_APP_DOWN, ContextKind.MOVE_BOTTOM_APP_UP, ContextKind.CLOSE_TOP_APP)) choose(state, kind)
        assertEquals(listOf(TopScreenAction.SWAP, TopScreenAction.TOP_TO_BOTTOM, TopScreenAction.BOTTOM_TO_TOP, TopScreenAction.CLOSE), ran)
    }

    @Test fun an_action_whose_app_cannot_open_says_so() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        state.topScreenAction = { "Racer" }
        state.onScreenApps("Video", "Racer")
        choose(state, ContextKind.SWAP_SCREENS)
        assertEquals("Could not open Racer", state.notice.value)
    }

    @Test fun the_touch_button_opens_the_top_screen_actions_alone() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        assertFalse(state.openTopScreenMenu())
        state.onScreenApps("Video", null)
        assertTrue(state.openTopScreenMenu())
        assertEquals(listOf(ContextKind.MOVE_TOP_APP_DOWN, ContextKind.CLOSE_TOP_APP), menuKinds(state))
    }

    @Test fun the_touch_button_works_over_a_pushed_hidden_tab() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)
        state.onScreenApps("Video", null)
        state.openHiddenTab(MenuCategory.CONSOLES)
        assertTrue(assertIs<Screen.Systems>(state.screen.value).pushed)
        assertTrue(state.openTopScreenMenu())
        assertEquals(listOf(ContextKind.MOVE_TOP_APP_DOWN, ContextKind.CLOSE_TOP_APP), menuKinds(state))
    }

    @Test fun the_touch_button_waits_while_search_is_open() = runTest {
        val state = searchState()
        state.onScreenApps("Video", null)
        state.openSearch()
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).search)
        assertFalse(state.openTopScreenMenu())
        assertNull(state.screen.value.contextMenu)
    }

    @Test fun the_touch_button_waits_while_the_layout_dropdown_is_open() = runTest {
        val state = searchState(MemorySettings(ContentRef("Home")).apply { gameListLayoutOptions = true })
        state.onScreenApps("Video", null)
        state.toggleLayoutMenu()
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        assertFalse(state.openTopScreenMenu())
        assertNull(state.screen.value.contextMenu)
    }

    private val turnip = GpuDriver("t1", "Turnip", "v25.1", "K11MCH1", "", "libvulkan_freedreno.so", 28)
    private val malisx2 = GpuDriver("m2", "malisx2", "0.5.0", "", "", "libvulkan_malisx2.so", 0)

    /** Emulation → GPU driver's sub-page, opened from its row. */
    private fun openGpuDriverPage(st: AppState) {
        st.openSettings(SettingsSection.EMULATORS)
        st.select(rowIndex(st, SettingsKind.GPU_DRIVER)); st.onButton(NxButton.A)
        assertEquals(SettingsSection.GPU_DRIVER, assertIs<Screen.Settings>(st.screen.value).section)
    }

    @Test fun gpu_driver_row_sits_under_default_settings_and_names_the_driver_in_use() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val st = state(settings, gpuDrivers = FakeGpuDrivers(listOf(malisx2, turnip))); st.load()
        st.openSettings(SettingsSection.EMULATORS)
        val at = rowIndex(st, SettingsKind.GPU_DRIVER)
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        assertEquals(SettingsKind.EMULATORS, rows[at - 1].kind)
        assertEquals(SettingsRow(SettingsKind.GPU_DRIVER, "GPU driver", "System driver"), rows[at])
        settings.gpuDriver = "t1"
        st.openSettings(SettingsSection.EMULATORS)
        assertEquals("Turnip", libraryRow(st, SettingsKind.GPU_DRIVER).secondary)
        settings.gpuDriver = "gone"                                       // a driver no longer installed: the system one runs
        st.openSettings(SettingsSection.EMULATORS)
        assertEquals("System driver", libraryRow(st, SettingsKind.GPU_DRIVER).secondary)
    }

    @Test fun gpu_driver_row_is_absent_with_the_feature_off_or_without_a_store() = runTest {
        val off = state(MemorySettings(ContentRef("Home")), gpuDrivers = FakeGpuDrivers(reason = "")); off.load()
        off.openSettings(SettingsSection.EMULATORS)
        assertTrue(assertIs<Screen.Settings>(off.screen.value).rows.none { it.kind == SettingsKind.GPU_DRIVER })
        val none = state(MemorySettings(ContentRef("Home"))); none.load()
        none.openSettings(SettingsSection.EMULATORS)
        assertTrue(assertIs<Screen.Settings>(none.screen.value).rows.none { it.kind == SettingsKind.GPU_DRIVER })
    }

    @Test fun gpu_driver_row_on_an_old_android_shows_why_and_does_nothing() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), gpuDrivers = FakeGpuDrivers(listOf(turnip), reason = "Custom drivers need Android 9 or later")); st.load()
        st.openSettings(SettingsSection.EMULATORS)
        val row = libraryRow(st, SettingsKind.GPU_DRIVER)
        assertEquals("Custom drivers need Android 9 or later", row.secondary)
        assertFalse(row.enabled)
        st.select(rowIndex(st, SettingsKind.GPU_DRIVER)); st.onButton(NxButton.A)
        assertEquals(SettingsSection.EMULATORS, assertIs<Screen.Settings>(st.screen.value).section)
        assertNull(st.chooser.value)
    }

    @Test fun gpu_driver_page_lists_the_system_driver_then_each_driver_with_the_one_in_use_marked() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gpuDriver = "t1" }
        val st = state(settings, gpuDrivers = FakeGpuDrivers(listOf(malisx2, turnip))); st.load()
        openGpuDriverPage(st)
        val page = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(listOf("System driver", "malisx2", "Turnip", "Add driver"), page.rows.map { it.label })
        assertEquals(listOf("0.5.0", "v25.1 · K11MCH1"), page.rows.subList(1, 3).map { it.secondary })   // a blank author is left out
        assertEquals(listOf(false, false, true, false), page.rows.map { it.current })
        assertEquals(listOf(null, null, "In use", null), page.rows.indices.map { settingsTouchRow(page.rows[it], page.choices[it], page.section).value })
        assertEquals("Replaces the phone's Vulkan driver in games set to Vulkan. Drivers are third-party code: install only ones you trust.", page.banner)
        st.onButton(NxButton.B)                                                          // back to Emulation, on its GPU driver row
        assertEquals(SettingsKind.GPU_DRIVER, assertIs<Screen.Settings>(st.screen.value).rows[st.selection.value.index].kind)
    }

    @Test fun choosing_a_gpu_driver_sets_the_app_wide_driver() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val st = state(settings, gpuDrivers = FakeGpuDrivers(listOf(malisx2, turnip))); st.load()
        openGpuDriverPage(st)
        st.select(2); st.onButton(NxButton.A)                                            // Turnip: its options
        assertEquals(listOf("Use this driver", "Remove"), st.chooser.value?.labels)
        assertEquals("Turnip", st.chooser.value?.title)
        st.chooseValue(0)
        assertEquals("t1", settings.gpuDriver)
        assertTrue(assertIs<Screen.Settings>(st.screen.value).rows[2].current)
        st.select(0); st.onButton(NxButton.A)                                            // System driver: at once
        assertNull(st.chooser.value)
        assertEquals(GpuDriverChoice.SYSTEM, settings.gpuDriver)
        assertTrue(assertIs<Screen.Settings>(st.screen.value).rows[0].current)
    }

    @Test fun a_refused_gpu_driver_package_says_why() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = FakeGpuDrivers().apply { next = PackageCheck.Rejected("This zip has no meta.json, so it isn't a driver package.") }
        val st = state(settings, gpuDrivers = store); st.load()
        openGpuDriverPage(st)
        st.select(rowIndex(st, SettingsKind.GPU_DRIVER_ADD)); st.onButton(NxButton.A)
        assertEquals("This zip has no meta.json, so it isn't a driver package.", st.error.value)
        assertEquals(listOf("System driver", "Add driver"), assertIs<Screen.Settings>(st.screen.value).rows.map { it.label })
    }

    @Test fun an_added_gpu_driver_is_listed_but_not_chosen() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = FakeGpuDrivers(listOf(malisx2)).apply { next = PackageCheck.Ok(turnip) }
        val st = state(settings, gpuDrivers = store); st.load()
        openGpuDriverPage(st)
        st.select(rowIndex(st, SettingsKind.GPU_DRIVER_ADD)); st.onButton(NxButton.A)
        assertEquals(listOf("System driver", "malisx2", "Turnip", "Add driver"), assertIs<Screen.Settings>(st.screen.value).rows.map { it.label })
        assertEquals(GpuDriverChoice.SYSTEM, settings.gpuDriver)
        assertEquals("Added Turnip", st.notice.value)
        assertNull(st.error.value)
        store.next = null                                                                // a cancelled pick: nothing
        st.onButton(NxButton.A)
        assertNull(st.error.value)
    }

    @Test fun removing_the_gpu_driver_in_use_goes_back_to_the_system_driver_and_drops_its_crashes() = runTest {
        val crashes = GpuDriverCrash.record(GpuDriverCrash.record(null, "Home/Roms/PS2/a.iso", "t1"), "Home/Roms/PS2/b.iso", "m2")
        val settings = MemorySettings(ContentRef("Home")).apply { gpuDriver = "t1"; gpuDriverCrashes = crashes }
        val store = FakeGpuDrivers(listOf(malisx2, turnip))
        val st = state(settings, gpuDrivers = store); st.load()
        openGpuDriverPage(st)
        st.select(2); st.onButton(NxButton.A); st.chooseValue(1)                         // Turnip → Remove: asks first
        assertEquals(turnip, assertIs<Screen.Settings>(st.screen.value).confirmDriver)
        st.onButton(NxButton.B)                                                          // kept
        assertNull(assertIs<Screen.Settings>(st.screen.value).confirmDriver)
        assertEquals("t1", settings.gpuDriver)
        assertTrue(store.removed.isEmpty())
        st.onButton(NxButton.A); st.chooseValue(1); st.onButton(NxButton.A)              // removed
        assertEquals(listOf("t1"), store.removed)
        assertEquals(GpuDriverChoice.SYSTEM, settings.gpuDriver)
        assertEquals(GpuDriverCrash.dropDriver(crashes, "t1"), settings.gpuDriverCrashes)
        assertEquals(setOf("m2"), GpuDriverCrash.crashed(settings.gpuDriverCrashes, "Home/Roms/PS2/b.iso"))
        val page = assertIs<Screen.Settings>(st.screen.value)
        assertNull(page.confirmDriver)
        assertEquals(listOf("System driver", "malisx2", "Add driver"), page.rows.map { it.label })
        assertTrue(page.rows[0].current)
    }

    @Test fun removing_another_gpu_driver_keeps_the_one_in_use() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gpuDriver = "t1" }
        val st = state(settings, gpuDrivers = FakeGpuDrivers(listOf(malisx2, turnip))); st.load()
        openGpuDriverPage(st)
        st.select(1); st.onButton(NxButton.A); st.chooseValue(1); st.onButton(NxButton.A)
        assertEquals("t1", settings.gpuDriver)
        assertEquals(listOf("System driver", "Turnip", "Add driver"), assertIs<Screen.Settings>(st.screen.value).rows.map { it.label })
    }

    @Test fun a_tool_app_that_fails_to_open_says_so() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B") }
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(settings, launcher = launcher)
        state.load()
        state.openTools()
        state.select(1)                                                   // Beta, after Apps
        launcher.missing = setOf("b/B")                                   // uninstalled since the menu was built
        state.onButton(NxButton.A)
        assertEquals("Could not open Beta", state.notice.value)
        assertEquals(listOf("App Drawer", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    // Dual screen: a tool opened from Tools is the bottom screen's page; the top screen shows the backdrop; B returns to
    // the tool's row. An app tool only launches.
    @Test fun on_dual_a_tool_opens_on_the_bottom() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A") }
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(settings, launcher = launcher)
        state.load()
        state.onDualMenu(true)
        state.openTools()
        val settingsAt = state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }
        state.select(settingsAt); state.onButton(NxButton.A)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(TopContent.Backdrop, DualMenu.top(state.screen.value, state.selection.value.index))
        state.onButton(NxButton.B)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(settingsAt, state.selection.value.index)                 // B lands on the Settings row
        state.select(1); state.onButton(NxButton.A)                           // Alpha (after All Apps), an app: launched
        assertEquals(listOf("a/A"), launcher.launched)
    }

    // Dual screen: opening a console lists its games on the bottom; the top screen has the highlighted game's details.
    @Test fun on_dual_a_console_opens_its_list_on_the_bottom_with_details_on_top() = runTest {
        val state = dualState()
        state.openConsolesTab(); advanceUntilIdle()
        val gb = state.consoleRows().indexOfFirst { it.system.tag == "GB" }
        state.select(gb)
        assertEquals(TopContent.ConsoleStats(state.consoleRows()[gb].systems), DualMenu.top(state.screen.value, state.selection.value.index))
        state.onButton(NxButton.A); advanceUntilIdle()
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(TopContent.GameDetails(games.entries[0]), DualMenu.top(games, state.selection.value.index))
        state.onButton(NxButton.DOWN)
        assertEquals(TopContent.GameDetails(games.entries[1]), DualMenu.top(games, state.selection.value.index))
    }

    // The skin's two screens: a tool opened from the menu keeps the menu pad (the skin) shown.
    @Test fun a_tool_keeps_the_skin_two_screens_through_its_pages() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { padSkin = true; onboardingDone = true }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        state.onSkinDualMenu(true)
        assertTrue(state.menuPadShown())
        state.openTools()
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }); state.onButton(NxButton.A)
        assertTrue(state.menuPadShown())                                     // Settings' root: the skin stays
        state.onButton(NxButton.B)
        state.onSkinDualMenu(false)
        state.openTools()
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }); state.onButton(NxButton.A)
        assertTrue(state.menuPadShown())                                     // one screen: the skin round the tool too
    }

    // Dual screen: Settings opened from Tools stays through a Library rescan.
    @Test fun a_rescan_from_settings_keeps_settings_on_the_bottom() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onDualMenu(true)
        state.openTools()
        val settingsAt = state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }
        state.select(settingsAt); state.onButton(NxButton.A)
        val row = openLibraryOn(state, SettingsKind.RESCAN)
        state.onButton(NxButton.A)                                                                  // rescan
        advanceUntilIdle()
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(row, state.selection.value.index)
    }

    // Dual screen: leaving a Settings page over a stale library reloads it; Settings stays after.
    @Test fun a_reload_on_leaving_a_settings_page_keeps_settings() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onDualMenu(true)
        state.openTools()
        val settingsAt = state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }
        state.select(settingsAt); state.onButton(NxButton.A)
        state.openSettings(SettingsSection.DEFAULT_EMULATORS)
        state.cycleDefaultTag("gba")                                                             // the index no longer fits
        state.openSettingsMenu(); state.openSettings(SettingsSection.EMULATORS)
        state.onButton(NxButton.B)                                                               // reloads, back on Settings
        advanceUntilIdle()
        assertIs<Screen.SettingsMenu>(state.screen.value)
    }

    // Dual screen: highlighting the Apps tile shows the backdrop on top; A opens the drawer on the bottom. An app added
    // meanwhile sorts before Apps: B still lands on Apps.
    @Test fun the_drawer_opens_on_the_bottom_only_with_a() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        state.onDualMenu(true)
        state.openTools()
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.APPS }); advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(TopContent.Backdrop, DualMenu.top(state.screen.value, state.selection.value.index))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.ToolApps>(state.screen.value)
        state.select(0); choose(state, ContextKind.ADD_TO_TOOLS); advanceUntilIdle()   // Alpha into Tools, before Apps
        state.onButton(NxButton.B)
        assertEquals(ToolKind.APPS, state.screen.value.toolRows()[state.selection.value.index].kind)
    }

    @Test fun the_app_drawer_opens_apps_and_adds_them_to_tools() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(settings, launcher = launcher)
        state.load()
        state.openTools()
        assertEquals(listOf("App Drawer", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
        openToolApps(state)
        val drawer = assertIs<Screen.ToolApps>(state.screen.value)
        assertEquals(AppPick.TOOLS, drawer.pick)
        assertEquals(listOf(ToolAppRow("a/A", "Alpha", false), ToolAppRow("b/B", "Beta", false)), drawer.apps)
        state.select(1); state.onButton(NxButton.A)                       // A opens Beta
        assertEquals(listOf("b/B"), launcher.launched)
        assertEquals(emptyList(), settings.toolApps)
        choose(state, ContextKind.ADD_TO_TOOLS)                           // Beta first
        assertEquals("Added to Apps", state.notice.value)
        advanceUntilIdle()
        state.select(0); choose(state, ContextKind.ADD_TO_TOOLS); advanceUntilIdle()   // then Alpha
        assertEquals(listOf("b/B", "a/A"), settings.toolApps)             // in the order added
        assertEquals(listOf(true, true), assertIs<Screen.ToolApps>(state.screen.value).apps.map { it.shown })
        assertNull(assertIs<Screen.ToolApps>(state.screen.value).menu)   // the menu closed on the drawer
        state.onButton(NxButton.RIGHT)                                    // a grid: LEFT/RIGHT move
        assertEquals(1, state.selection.value.index)
        choose(state, ContextKind.REMOVE_FROM_TOOLS); advanceUntilIdle()  // Beta out again
        assertEquals(listOf("a/A"), settings.toolApps)
        state.onButton(NxButton.B)                                        // back on the Apps tile
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(ToolKind.APPS, state.screen.value.toolRows()[state.selection.value.index].kind)
        assertEquals(listOf("App Drawer", "Alpha", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    // Pin to Home from the drawer pins an app that is not in Tools; it opens from Home and unpins from the drawer again.
    @Test fun the_app_drawer_pins_an_app_on_home_without_tools() = runTest {
        val files = MemoryPrivateFiles()
        val settings = MemorySettings(ContentRef("Home"))
        val launcher = FakeLauncher(listOf(alpha, beta))
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), FakeUserData(), launcher = launcher,
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.PIN_TOOL); advanceUntilIdle()
        assertEquals(listOf("APP:b/B"), state.toolPins)
        assertEquals(listOf(ContextKind.ADD_TO_TOOLS, ContextKind.UNPIN_TOOL, ContextKind.HIDE_APP), run { state.onButton(NxButton.MENU); menuKinds(state) })
        assertEquals("Unpin from Home", assertIs<Screen.ToolApps>(state.screen.value).menu?.items?.get(1)?.label)
        state.onButton(NxButton.B)                                        // closes the menu, not the drawer
        assertIs<Screen.ToolApps>(state.screen.value)
        state.goHome()
        state.selectHome { it is MainRow.PinnedTool }
        assertEquals(ToolRow(ToolKind.APP, "Beta", null, appId = "b/B"), assertIs<MainRow.PinnedTool>(state.screen.value.homeRows[state.selection.value.index]).row)
        state.onButton(NxButton.A)
        assertEquals(listOf("b/B"), launcher.launched)
        assertEquals(emptyList(), settings.toolApps)                      // pinned on Home only
        openToolApps(state)
        state.select(1); choose(state, ContextKind.UNPIN_TOOL); advanceUntilIdle()
        assertEquals(emptyList(), state.toolPins)
    }

    /** A drawer state with pins written to memory, so Pin to Home works. */
    private fun TestScope.pinningState(settings: MemorySettings, launcher: FakeLauncher): AppState {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), FakeUserData(), launcher = launcher,
            privateFiles = MemoryPrivateFiles(), compute = UnconfinedTestDispatcher(testScheduler)), scope)
    }

    private fun drawer(state: AppState) = assertIs<Screen.ToolApps>(state.screen.value)

    @Test fun the_drawer_hides_an_app_at_once_when_it_is_nowhere_else() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.HIDE_APP)
        assertEquals("Hidden", state.notice.value)
        assertNull(drawer(state).menu)
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })
        assertEquals(listOf("b/B"), settings.hiddenApps)
        assertEquals(0, state.selection.value.index)
    }

    @Test fun hiding_an_app_in_tools_and_home_asks_first() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B") }
        val state = pinningState(settings, FakeLauncher(listOf(alpha, beta)))
        state.load(); advanceUntilIdle()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.PIN_TOOL); advanceUntilIdle()
        assertEquals(listOf("APP:b/B"), state.toolPins)
        choose(state, ContextKind.HIDE_APP)
        assertEquals(MenuPrompt.HideApp("b/B", "Beta", inTools = true, pinned = true), drawer(state).menu?.prompt)
        state.onButton(NxButton.B); advanceUntilIdle()                    // Cancel: nothing changes
        assertNull(drawer(state).menu)
        assertEquals(listOf("b/B"), settings.toolApps)
        assertEquals(emptyList(), settings.hiddenApps)
        choose(state, ContextKind.HIDE_APP)
        val confirm = state.dialogFocus.opened(check = true)             // the confirm shows, as NxDialog registers it
        state.onButton(NxButton.X)                                        // ticks Don't show this again
        assertEquals(true, (drawer(state).menu?.prompt as MenuPrompt.HideApp).dontAsk)
        state.onButton(NxButton.A)
        state.dialogFocus.closed(confirm)
        assertEquals("Hidden, and taken out of Apps and Home", state.notice.value)
        advanceUntilIdle()
        assertEquals(emptyList(), settings.toolApps)
        assertEquals(emptyList(), state.toolPins)
        assertEquals(listOf("b/B"), settings.hiddenApps)
        assertTrue(settings.hideAppConfirmOff)
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })
    }

    @Test fun dont_show_again_skips_the_confirm() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B"); hideAppConfirmOff = true }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.HIDE_APP)
        assertEquals("Hidden, and taken out of Apps", state.notice.value)
        assertNull(drawer(state).menu)
        assertEquals(emptyList(), settings.toolApps)
        assertEquals(listOf("b/B"), settings.hiddenApps)
    }

    @Test fun cancel_does_not_save_dont_show_again() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B") }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.HIDE_APP)
        state.onButton(NxButton.X); state.onButton(NxButton.B); advanceUntilIdle()
        assertFalse(settings.hideAppConfirmOff)
        assertEquals(listOf("b/B"), settings.toolApps)
    }

    @Test fun x_shows_hidden_apps_faded_and_unhide_brings_them_back() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { hiddenApps = listOf("b/B") }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })
        state.onButton(NxButton.X)
        assertTrue(drawer(state).showHidden)
        assertEquals(listOf(ToolAppRow("a/A", "Alpha", false), ToolAppRow("b/B", "Beta", false, hidden = true)), drawer(state).apps)
        state.select(1); state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.UNHIDE_APP), menuKinds(state))
        state.onButton(NxButton.A)
        assertEquals("Unhidden", state.notice.value)
        assertEquals(emptyList(), settings.hiddenApps)
        assertEquals(listOf(ToolAppRow("a/A", "Alpha", false), ToolAppRow("b/B", "Beta", false)), drawer(state).apps)
        assertFalse(drawer(state).showHidden)                             // the last hidden app is back: nothing left to show
        settings.hiddenApps = listOf("a/A")
        state.onButton(NxButton.B)                                        // leave and reopen: Show hidden is off again
        openToolApps(state)
        assertFalse(drawer(state).showHidden)
        assertEquals(listOf("b/B"), drawer(state).apps.map { it.id })
    }

    @Test fun hiding_with_show_hidden_on_keeps_the_app_faded() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        state.onButton(NxButton.X)
        state.select(1); choose(state, ContextKind.HIDE_APP); advanceUntilIdle()
        assertEquals(listOf(false, true), drawer(state).apps.map { it.hidden })
        assertEquals(1, state.selection.value.index)
    }

    @Test fun hiding_the_last_app_leaves_an_empty_drawer() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, launcher = FakeLauncher(listOf(alpha)))
        state.load()
        openToolApps(state)
        assertFalse(drawer(state).hasHidden)
        choose(state, ContextKind.HIDE_APP); advanceUntilIdle()
        assertEquals(emptyList(), drawer(state).apps)
        assertTrue(drawer(state).hasHidden)                               // the empty drawer offers X, not "nothing installed"
        state.onButton(NxButton.X)
        assertEquals(listOf("a/A"), drawer(state).apps.map { it.id })
        state.onButton(NxButton.X)
        state.onButton(NxButton.B)
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun y_switches_the_app_icon_style() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { appIconStyle = AppIconStyle.MINIMAL }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        assertEquals(AppIconStyle.MINIMAL, drawer(state).iconStyle)
        state.onButton(NxButton.Y)
        assertEquals(AppIconStyle.ORIGINAL, settings.appIconStyle)
        assertEquals(AppIconStyle.ORIGINAL, drawer(state).iconStyle)
        assertEquals("App icons: Original", state.notice.value)
        state.onButton(NxButton.Y)
        assertEquals(AppIconStyle.MINIMAL, settings.appIconStyle)
        assertEquals("App icons: Minimal", state.notice.value)
    }

    // An app tile in Tools offers Remove from Apps beside Pin; a built-in tool does not.
    @Test fun an_app_tool_can_leave_tools_from_its_own_menu() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A") }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        state.openTools()
        state.select(2); state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.PIN_TOOL), menuKinds(state))     // Cheats & Patches: All Apps, Alpha, Cheats & Patches
        state.onButton(NxButton.B)
        state.select(1); choose(state, ContextKind.REMOVE_FROM_TOOLS); advanceUntilIdle()   // Alpha
        assertEquals(emptyList(), settings.toolApps)
        assertEquals(listOf("App Drawer", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    @Test fun no_launcher_no_apps_tool() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openTools()
        assertEquals(listOf("Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    @Test fun tool_apps_picker_moves_as_a_grid() = runTest {
        val apps = (0 until 7).map { InstalledApp("p$it/A", "App $it") }
        val launcher = FakeLauncher(apps)
        val state = state(MemorySettings(ContentRef("Home")), launcher = launcher)
        state.load()
        openToolApps(state)
        assertIs<Screen.ToolApps>(state.screen.value)
        state.onToolAppsLayout(3)                                          // rows 0 1 2 / 3 4 5 / 6
        fun press(b: NxButton) { state.onButton(b) }
        press(NxButton.RIGHT); assertEquals(1, state.selection.value.index)
        press(NxButton.DOWN); assertEquals(4, state.selection.value.index)
        press(NxButton.DOWN); assertEquals(6, state.selection.value.index) // the last row is short: its last tile
        press(NxButton.DOWN); assertEquals(0, state.selection.value.index) // wraps to the top, in 6's column
        press(NxButton.UP); assertEquals(6, state.selection.value.index)   // and back up to the bottom
        press(NxButton.RIGHT); assertEquals(6, state.selection.value.index) // the last tile: RIGHT stops
        press(NxButton.LEFT); assertEquals(5, state.selection.value.index)
        press(NxButton.A)
        assertEquals(listOf("p5/A"), launcher.launched)                    // A opens the selected tile's app
        state.select(0); press(NxButton.LEFT); assertEquals(0, state.selection.value.index)   // the first tile: LEFT stops
    }

    // Icons stay cached after the drawer closes, so reopening it loads none again; an app uninstalled meanwhile loses its icon.
    @Test fun the_drawer_keeps_app_icons_until_an_app_is_uninstalled() = runTest {
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(MemorySettings(ContentRef("Home")), launcher = launcher)
        state.load()
        val icons = assertNotNull(state.appIcons)
        openToolApps(state)
        icons.load("a/A"); icons.load("b/B")                              // the drawer's tiles
        state.onButton(NxButton.B)
        openToolApps(state)
        icons.load("a/A"); icons.load("b/B")
        assertEquals(listOf("a/A", "b/B"), launcher.iconAsks)             // reopened: both from the cache
        state.goHome()
        launcher.apps = listOf(beta)                                       // Alpha uninstalled
        openToolApps(state)
        assertNull(icons.cached("a/A")); icons.load("b/B")
        assertEquals(listOf("a/A", "b/B"), launcher.iconAsks)
    }

    // Before the grid lays out (no column count yet) it steps as one column: UP/DOWN and LEFT/RIGHT go one tile.
    @Test fun tool_apps_picker_steps_singly_before_layout() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), launcher = FakeLauncher(listOf(alpha, beta)))
        state.load()
        openToolApps(state)
        state.onButton(NxButton.DOWN); assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.LEFT); assertEquals(0, state.selection.value.index)
    }

    @Test fun android_console_members_come_from_the_list_only() {
        val installed = listOf(gGamma, gBeta, gAlpha)
        assertEquals(listOf(gBeta, gGamma), androidConsoleMembers(installed, listOf("g/G", "gone/X", "b/B")))   // label order; an uninstalled member skipped
        assertEquals(emptyList(), androidConsoleMembers(installed, emptyList()))                                // a detected game never joins by itself
        assertEquals(listOf(InstalledApp("a/A", "alpha", true), InstalledApp("b/B", "Beta", true)),
            androidConsoleMembers(listOf(InstalledApp("b/B", "Beta", true), InstalledApp("a/A", "alpha", true)), listOf("b/B", "a/A")))   // case-insensitive
    }

    @Test fun android_games_pick_order_lists_detected_games_first() {
        val other = InstalledApp("c/C", "aardvark")
        assertEquals(listOf(gAlpha, gGamma, other, gBeta), androidGamesPickOrder(listOf(gGamma, gBeta, other, gAlpha)))
    }

    @Test fun games_count_label_counts() {
        assertEquals("None", gamesCountLabel(0)); assertEquals("1 game", gamesCountLabel(1)); assertEquals("3 games", gamesCountLabel(3))
    }

    @Test fun library_lists_android_games_right_after_saves() = runTest {
        val state = state(androidSettings("b/B"), launcher = FakeLauncher(listOf(gAlpha, gBeta, gGamma)))
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        testScheduler.advanceUntilIdle()
        val page = assertIs<Screen.Settings>(state.screen.value)
        val at = rowIndex(state, SettingsKind.ANDROID_GAMES)
        assertEquals(SettingsKind.SAVES, page.rows[at - 1].kind)                             // after Saves, before the other game lists
        assertEquals(SettingsRow(SettingsKind.ANDROID_GAMES, "Android games", "1 game"), page.rows[at])
    }

    @Test fun android_games_count_waits_for_the_first_load() = runTest {
        val gate = CompletableDeferred<Unit>()
        val launcher = object : AppLauncher by FakeLauncher(listOf(gAlpha)) {
            override suspend fun installedApps(): List<InstalledApp> { gate.await(); return listOf(gAlpha) }
        }
        val state = state(androidSettings("a/A"), launcher = launcher)
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        assertEquals("…", libraryRow(state, SettingsKind.ANDROID_GAMES).secondary)
        gate.complete(Unit); testScheduler.advanceUntilIdle()
        assertEquals("1 game", libraryRow(state, SettingsKind.ANDROID_GAMES).secondary)
    }

    @Test fun android_games_picker_adds_and_removes_console_apps() = runTest {
        val settings = androidSettings("b/B")
        val state = state(settings, launcher = FakeLauncher(listOf(gAlpha, gBeta, gGamma)))
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        state.select(rowIndex(state, SettingsKind.ANDROID_GAMES)); state.onButton(NxButton.A)
        testScheduler.advanceUntilIdle()
        val picker = assertIs<Screen.ToolApps>(state.screen.value)
        assertEquals(AppPick.GAMES, picker.pick)
        // Detected games first (Alpha, Gamma), then the rest; checked = in the console, detected or not.
        assertEquals(listOf(ToolAppRow("a/A", "Alpha", false), ToolAppRow("g/G", "Gamma", false), ToolAppRow("b/B", "Beta", true)), picker.apps)
        fun shown() = assertIs<Screen.ToolApps>(state.screen.value).apps.map { it.shown }
        state.select(0); state.onButton(NxButton.A)                       // Alpha in: appended
        assertEquals(listOf("b/B", "a/A"), settings.androidConsoleApps)
        assertEquals(listOf(true, false, true), shown())
        state.select(2); state.onButton(NxButton.A)                       // Beta out
        assertEquals(listOf("a/A"), settings.androidConsoleApps)
        assertEquals(listOf(true, false, false), shown())
        state.onButton(NxButton.A)                                        // Beta in again: last
        assertEquals(listOf("a/A", "b/B"), settings.androidConsoleApps)
        assertEquals(emptyList(), settings.toolApps)                      // the Tools list is untouched
        state.onButton(NxButton.B)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LIBRARY, page.section)                // B: back on Library's Android games row
        assertEquals(SettingsKind.ANDROID_GAMES, page.rows[state.selection.value.index].kind)
        assertEquals("2 games", libraryRow(state, SettingsKind.ANDROID_GAMES).secondary)
    }

    @Test fun tool_apps_picker_is_the_tools_pick() = runTest {
        val state = state(androidSettings(), launcher = FakeLauncher(listOf(gAlpha, gBeta)))
        state.load()
        openToolApps(state)
        assertEquals(AppPick.TOOLS, assertIs<Screen.ToolApps>(state.screen.value).pick)
        assertEquals("App Drawer", toolAppsTitle(AppPick.TOOLS)); assertEquals("Android games", toolAppsTitle(AppPick.GAMES))
        assertEquals(listOf(false, false), assertIs<Screen.ToolApps>(state.screen.value).apps.map { it.shown })   // detected games are not Tools apps
    }

    // Added Beta first, then Alpha: they sort by name after All Apps and before the other tools.
    @Test fun tool_apps_sort_by_name_before_the_tools_and_launch() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("b/B", "a/A") }
        val launcher = FakeLauncher(listOf(alpha, beta))
        val state = state(settings, launcher = launcher)
        state.load()
        state.openTools()
        val tools = state.screen.value.toolRows()
        assertEquals(listOf("App Drawer", "Alpha", "Beta", "Cheats & Patches", "NX Settings"), tools.map { it.label })
        assertEquals(ToolRow(ToolKind.APP, "Beta", null, appId = "b/B"), tools[2])
        state.select(2); state.onButton(NxButton.A)
        assertEquals(listOf("b/B"), launcher.launched)
    }

    @Test fun uninstalled_tool_app_is_skipped_but_kept() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A", "b/B") }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)).apply { missing = setOf("a/A") })
        state.load()
        state.openTools()
        assertEquals(listOf("App Drawer", "Beta", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
        assertEquals(listOf("a/A", "b/B"), settings.toolApps)
    }

    @Test fun an_app_pins_on_home_by_its_id() = runTest {
        val files = MemoryPrivateFiles()
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A", "b/B") }
        val launcher = FakeLauncher(listOf(alpha, beta))
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), FakeUserData(), launcher = launcher,
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        state.openTools()
        state.select(2)                                                    // Beta: Alpha, Apps, Beta, Cheats & Patches, Settings
        choose(state, ContextKind.PIN_TOOL); advanceUntilIdle()
        assertEquals(listOf("APP:b/B"), state.toolPins)
        assertEquals("APP:b/B", files.files[ToolPins.FILE])
        state.goHome()
        state.selectHome { it is MainRow.PinnedTool }
        assertEquals(ToolRow(ToolKind.APP, "Beta", null, appId = "b/B"), assertIs<MainRow.PinnedTool>(state.screen.value.homeRows[state.selection.value.index]).row)
        state.onButton(NxButton.A)
        assertEquals(listOf("b/B"), launcher.launched)
        launcher.missing = setOf("b/B")                                   // uninstalled: the pin hides, the file keeps it
        state.onForeground(); advanceUntilIdle()
        assertTrue(state.screen.value.homeRows.none { it is MainRow.PinnedTool })
        assertEquals("APP:b/B", files.files[ToolPins.FILE])
    }

    // --- Consoles -> Android ---

    private val androidSource = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Nintendo DS (NDS)", "Game Boy (GB)"),
            "Home/Roms/Nintendo DS (NDS)" to listOf("Mario Kart DS.nds"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
        ),
    )

    /** The Consoles tab's display names, from whichever tab the main menu shows. */
    private fun consoleNames(state: AppState): List<String> =
        assertIs<Screen.Systems>(state.screen.value).tabs.firstOrNull { it.category == MenuCategory.CONSOLES }?.rows.orEmpty()
            .map { (it as MainRow.System).system.displayName }

    /** The Android console row's system on the main menu, or null. */
    private fun androidRow(state: AppState): SystemFolder? =
        assertIs<Screen.Systems>(state.screen.value).tabs.flatMap { it.rows }.filterIsInstance<MainRow.System>().map { it.system }.firstOrNull { it.android }

    @Test fun android_console_appears_among_consoles_by_name() = runTest {
        val state = state(androidSettings("g/G", "b/B", "a/A"), src = androidSource, launcher = FakeLauncher(listOf(gGamma, gBeta, gAlpha)))
        state.load(); advanceUntilIdle()
        assertEquals(listOf("Android", "Game Boy", "Nintendo DS"), consoleNames(state))
        val android = assertNotNull(androidRow(state))
        assertTrue(android.android)
        assertEquals(ANDROID_TAG, android.tag)
        assertNull(android.core)
        assertEquals(listOf("Alpha", "Beta", "Gamma"), android.games.map { it.shownName })
        assertEquals(listOf("a/A", "b/B", "g/G"), android.games.map { it.fileName })
        assertTrue(android.games.all { it.boxartRef == null && it.screenshotRef == null })   // no art store: no art

        // Detected but never added: no console (an empty list means no Android row).
        val unadded = state(androidSettings(), src = androidSource, launcher = FakeLauncher(listOf(gAlpha, gGamma)))
        unadded.load(); advanceUntilIdle()
        assertEquals(listOf("Game Boy", "Nintendo DS"), consoleNames(unadded))

        val gone = state(androidSettings("x/X"), src = androidSource, launcher = FakeLauncher(listOf(gBeta)))
        gone.load(); advanceUntilIdle()
        assertEquals(listOf("Game Boy", "Nintendo DS"), consoleNames(gone))
    }

    @Test fun android_console_takes_screenshots_from_the_art_store() = runTest {
        val art = object : AndroidArtStore {
            override fun art(appId: String, slot: ArtSlot): ContentRef? = when {
                appId != "a/A" -> null
                slot == ArtSlot.SCREENSHOT -> ContentRef("file:///art/a.png")
                slot == ArtSlot.BOX_2D -> ContentRef("file:///art/a.box2d.png")
                slot == ArtSlot.WHEEL -> ContentRef("file:///art/a.wheel.png")
                slot == ArtSlot.SQUARE -> ContentRef("file:///art/a.square.png")
                slot == ArtSlot.LANDSCAPE -> ContentRef("file:///art/a.landscape.png")
                slot == ArtSlot.PORTRAIT -> ContentRef("file:///art/a.portrait.png")
                else -> null
            }
            override fun heroShot(appId: String): Boolean = appId == "a/A"
            override suspend fun write(appId: String, slot: ArtSlot, bytes: ByteArray, hero: Boolean): ContentRef? = null
            override suspend fun read(appId: String, slot: ArtSlot): ByteArray? = null
            override suspend fun deleteAll(): Int = 0
        }
        val state = AppState(
            AppDeps(androidSettings("a/A", "g/G"), androidSource, RecordingRunner(), RecordingPicker(), launcher = FakeLauncher(listOf(gAlpha, gGamma)),
                compute = UnconfinedTestDispatcher(testScheduler), androidArtStore = art),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load(); advanceUntilIdle()
        val games = assertNotNull(androidRow(state)).games
        assertEquals(listOf(ContentRef("file:///art/a.png"), null), games.map { it.screenshotRef })
        assertEquals(listOf(ContentRef("file:///art/a.box2d.png"), null), games.map { it.box2dRef })
        assertEquals(listOf(ContentRef("file:///art/a.wheel.png"), null), games.map { it.wheelRef })
        assertEquals(listOf(true, false), games.map { it.heroShot })
        assertEquals(listOf(null, null), games.map { it.boxartRef })
        assertEquals(listOf(ContentRef("file:///art/a.square.png"), null), games.map { it.squareRef })
        assertEquals(listOf(ContentRef("file:///art/a.landscape.png"), null), games.map { it.landscapeRef })
        assertEquals(listOf(ContentRef("file:///art/a.portrait.png"), null), games.map { it.portraitRef })
    }

    @Test fun a_replaced_screenshot_with_a_new_ref_rebuilds_the_console_row() = runTest {
        var ref = ContentRef("file:///art/a.png?v=1")
        val art = object : AndroidArtStore {
            override fun art(appId: String, slot: ArtSlot): ContentRef? = ref.takeIf { appId == "a/A" && slot == ArtSlot.SCREENSHOT }
            override fun heroShot(appId: String): Boolean = false
            override suspend fun write(appId: String, slot: ArtSlot, bytes: ByteArray, hero: Boolean): ContentRef? = null
            override suspend fun read(appId: String, slot: ArtSlot): ByteArray? = null
            override suspend fun deleteAll(): Int = 0
        }
        val state = AppState(
            AppDeps(androidSettings("a/A"), androidSource, RecordingRunner(), RecordingPicker(), launcher = FakeLauncher(listOf(gAlpha)),
                compute = UnconfinedTestDispatcher(testScheduler), androidArtStore = art),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load(); advanceUntilIdle()
        assertEquals(ref, assertNotNull(androidRow(state)).games.single().screenshotRef)
        ref = ContentRef("file:///art/a.png?v=2")                              // the same file, rewritten (AndroidArtFiles)
        state.onForeground(); advanceUntilIdle()
        assertEquals(ContentRef("file:///art/a.png?v=2"), assertNotNull(androidRow(state)).games.single().screenshotRef)
    }

    @Test fun the_console_reads_the_art_store_once_loaded_and_loads_it_afresh_on_return() = runTest {
        val loads = mutableListOf<Boolean>()
        val art = object : AndroidArtStore {
            override suspend fun load(fresh: Boolean) { loads += fresh }
            override fun art(appId: String, slot: ArtSlot): ContentRef? =
                ContentRef("file:///art/a.png?v=${loads.size}").takeIf { loads.isNotEmpty() && slot == ArtSlot.SCREENSHOT }
            override fun heroShot(appId: String): Boolean = false
            override suspend fun write(appId: String, slot: ArtSlot, bytes: ByteArray, hero: Boolean): ContentRef? = null
            override suspend fun read(appId: String, slot: ArtSlot): ByteArray? = null
            override suspend fun deleteAll(): Int = 0
        }
        val state = AppState(
            AppDeps(androidSettings("a/A"), androidSource, RecordingRunner(), RecordingPicker(), launcher = FakeLauncher(listOf(gAlpha)),
                compute = UnconfinedTestDispatcher(testScheduler), androidArtStore = art),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load(); advanceUntilIdle()
        assertNotNull(assertNotNull(androidRow(state)).games.single().screenshotRef)
        val before = loads.size
        state.onForeground(); advanceUntilIdle()
        assertTrue(true in loads.drop(before))   // a file manager may have changed the folder meanwhile
        assertEquals(ContentRef("file:///art/a.png?v=${loads.size}"), assertNotNull(androidRow(state)).games.single().screenshotRef)
    }

    @Test fun android_console_follows_the_settings_and_installs() = runTest {
        val settings = androidSettings("a/A", "g/G")
        val launcher = FakeLauncher(listOf(gAlpha, gBeta, gGamma))
        val state = state(settings, src = androidSource, launcher = launcher)
        state.load(); advanceUntilIdle()
        assertEquals(listOf("Alpha", "Gamma"), androidRow(state)?.games?.map { it.shownName })
        state.openSettings(SettingsSection.LIBRARY); advanceUntilIdle()
        state.select(rowIndex(state, SettingsKind.ANDROID_GAMES)); state.onButton(NxButton.A); advanceUntilIdle()        // the games picker: Alpha, Gamma, Beta
        state.select(2); state.onButton(NxButton.A)                            // Beta added
        state.goHome()
        assertEquals(listOf("Alpha", "Beta", "Gamma"), androidRow(state)?.games?.map { it.shownName })
        state.openSettings(SettingsSection.LIBRARY); advanceUntilIdle()
        state.select(rowIndex(state, SettingsKind.ANDROID_GAMES)); state.onButton(NxButton.A); advanceUntilIdle()
        repeat(3) { state.select(it); state.onButton(NxButton.A) }             // all three out
        assertEquals(emptyList(), settings.androidConsoleApps)
        state.goHome()
        assertNull(androidRow(state))                                          // empty: hidden
        settings.androidConsoleApps = listOf("a/A", "b/B", "g/G")
        launcher.apps = listOf(gAlpha)                                         // two apps uninstalled meanwhile
        state.onForeground(); advanceUntilIdle()
        assertEquals(listOf("Alpha"), androidRow(state)?.games?.map { it.shownName })
        assertEquals(listOf("a/A", "b/B", "g/G"), settings.androidConsoleApps)   // skipped, kept
    }

    // Leaving the games picker keeps every installed app's icon, a console game's or not: none loads again.
    @Test fun leaving_the_picker_keeps_the_console_games_icons() = runTest {
        val launcher = FakeLauncher(listOf(gAlpha, gBeta, gGamma))
        val state = state(androidSettings("a/A"), src = androidSource, launcher = launcher)
        state.load(); advanceUntilIdle()
        val icons = assertNotNull(state.appIcons)
        icons.load("a/A"); icons.load("b/B")
        state.openSettings(SettingsSection.LIBRARY); advanceUntilIdle()
        state.select(rowIndex(state, SettingsKind.ANDROID_GAMES)); state.onButton(NxButton.A); advanceUntilIdle()
        state.onButton(NxButton.B)
        icons.load("a/A"); icons.load("b/B")
        assertEquals(1, launcher.iconAsks.count { it == "a/A" })   // a console game's icon is kept
        assertEquals(1, launcher.iconAsks.count { it == "b/B" })   // and so is an app in neither list
    }

    @Test fun opening_an_android_game_launches_it_and_records_nothing() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(tetris)))
        val launcher = FakeLauncher(listOf(gAlpha, gGamma))
        val state = state(androidSettings("a/A", "g/G"), src = androidSource, runner = runner, data = data, launcher = launcher)
        state.load(); advanceUntilIdle()
        state.onConsoles()
        state.onButton(NxButton.A)                                             // the Android row: first by name
        val games = assertIs<Screen.Games>(state.screen.value)
        assertTrue(games.system.android)
        assertEquals(listOf("Alpha", "Gamma"), games.entries.map { it.shown })
        state.onButton(NxButton.A)
        assertEquals(listOf("a/A"), launcher.launched)
        assertTrue(runner.launched.isEmpty())
        assertEquals(listOf(Recent(tetris)), data.recents)
        assertNull(state.error.value)
        launcher.missing = setOf("a/A")
        state.onButton(NxButton.A)
        assertEquals("Could not open Alpha", state.notice.value)
        assertNull(state.error.value)
        assertTrue(runner.launched.isEmpty())
        assertEquals(listOf(Recent(tetris)), data.recents)
        assertTrue(state.back())
        assertEquals("Android", assertIs<Screen.Systems>(state.screen.value).let { (it.rows[state.selection.value.index] as MainRow.System).system.displayName })
    }

    @Test fun android_game_menu_is_pin_or_unpin_and_pins_on_home() = runTest {
        val settings = androidSettings("a/A", "g/G")
        val runner = RecordingRunner()
        val mk = "/Roms/Nintendo DS (NDS)/Mario Kart DS.nds"
        val data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mk)))
        val launcher = FakeLauncher(listOf(gAlpha, gGamma))
        val state = state(settings, src = androidSource, runner = runner, data = data, launcher = launcher)
        state.load(); advanceUntilIdle()
        state.openSystem(assertNotNull(androidRow(state)))
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.PIN, ContextKind.RENAME), menuKinds(state))
        state.onButton(NxButton.A)                                             // no idle wait: the notice clears itself
        assertEquals(listOf("a/A"), settings.androidPins)
        assertEquals(listOf(Shortcut(mk)), data.pins)                     // shortcuts.txt untouched
        assertEquals("Pinned", state.notice.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.UNPIN, ContextKind.RENAME), menuKinds(state))
        state.onButton(NxButton.B)

        state.goHome()
        val pins = state.screen.value.homeRows.filterIsInstance<MainRow.Pin>()
        assertEquals(listOf("Mario Kart DS.nds", "a/A"), pins.map { it.entry.game.fileName })   // after the ROM pins
        assertTrue(pins[1].entry.system.android)
        state.selectHome { it is MainRow.Pin && it.entry.system.android }
        assertEquals(ResumeInfo.NONE, state.resumeInfo.value)
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(listOf("a/A"), launcher.launched)                         // opened through the app launcher
        assertTrue(runner.launched.isEmpty())
        assertEquals(listOf(Recent(tetris)), data.recents)                     // no recent
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.UNPIN, ContextKind.RENAME), menuKinds(state))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(emptyList(), settings.androidPins)
        assertEquals(listOf(Shortcut(mk)), data.pins)
        assertEquals(listOf("Mario Kart DS.nds"), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.fileName })
    }

    private fun TestScope.androidState(settings: MemorySettings, vararg apps: InstalledApp, data: FakeUserData = FakeUserData()): AppState =
        state(settings, src = androidSource, data = data, launcher = FakeLauncher(apps.toList()))

    private fun androidNames(state: AppState) = assertNotNull(state.androidConsole).games.map { it.shownName }

    @Test fun androidRenameChangesShownNameAndSort() = runTest {
        val settings = androidSettings("a/A", "g/G")
        val state = androidState(settings, gAlpha, gGamma)
        state.load(); advanceUntilIdle()
        state.openSystem(assertNotNull(androidRow(state)))
        assertEquals(listOf("Alpha", "Gamma"), androidNames(state))
        rename(state, "  Zeta ")                                                   // Alpha, the first row
        assertEquals(mapOf("a/A" to "Zeta"), settings.androidNames)
        assertEquals(listOf("Gamma", "Zeta"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
        assertEquals(listOf("Gamma", "Zeta"), androidNames(state))
        assertEquals("Renamed", state.notice.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
    }

    @Test fun androidRenameToLabelRemovesIt() = runTest {
        val settings = androidSettings("a/A").apply { androidNames = mapOf("a/A" to "Zeta", "x/X" to "Kept") }
        val state = androidState(settings, gAlpha)
        state.load(); advanceUntilIdle()
        state.openSystem(assertNotNull(androidRow(state)))
        choose(state, ContextKind.RENAME)
        assertEquals("Zeta", assertIs<MenuPrompt.Rename>((state.screen.value as Screen.Games).menu!!.prompt).initial)   // the shown name
        state.menuDraft("Alpha"); state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(mapOf("x/X" to "Kept"), settings.androidNames)
        assertEquals(listOf("Alpha"), androidNames(state))
    }

    @Test fun androidRenameBlankRemovesIt() = runTest {
        val settings = androidSettings("a/A").apply { androidNames = mapOf("a/A" to "Zeta") }
        val state = androidState(settings, gAlpha)
        state.load(); advanceUntilIdle()
        state.openSystem(assertNotNull(androidRow(state)))
        rename(state, "   "); advanceUntilIdle()
        assertEquals(emptyMap(), settings.androidNames)
        assertEquals(listOf("Alpha"), androidNames(state))
    }

    @Test fun androidRenameThatChangesNothingIsQuiet() = runTest {
        val settings = androidSettings("a/A")
        val state = androidState(settings, gAlpha)
        state.load(); advanceUntilIdle()
        state.openSystem(assertNotNull(androidRow(state)))
        rename(state, "   "); advanceUntilIdle()                                   // blank on an app never renamed
        assertEquals(emptyMap(), settings.androidNames)
        assertNull(state.notice.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
    }

    @Test fun androidRenameKeepsPins() = runTest {
        val settings = androidSettings("a/A", "g/G").apply { androidPins = listOf("a/A") }
        val data = FakeUserData()
        val state = androidState(settings, gAlpha, gGamma, data = data)
        state.load(); advanceUntilIdle()
        state.openSystem(assertNotNull(androidRow(state)))
        rename(state, "Zeta"); advanceUntilIdle()
        assertEquals(listOf("a/A"), settings.androidPins)
        assertTrue(data.pins.isEmpty())                                            // no ROM sidecar or index write
        state.goHome()
        assertEquals(listOf("Zeta"), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.shown })
    }

    @Test fun an_android_pin_out_of_the_console_is_skipped_but_kept() = runTest {
        val settings = androidSettings("a/A").apply { androidPins = listOf("g/G", "a/A") }
        val state = state(settings, src = androidSource, launcher = FakeLauncher(listOf(gAlpha, gGamma)))
        state.load(); advanceUntilIdle()
        assertEquals(listOf("a/A"), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.fileName })
        assertEquals(listOf("g/G", "a/A"), settings.androidPins)
    }

    @Test fun the_pin_cap_counts_rom_and_android_pins() = runTest {
        val settings = androidSettings("a/A", "g/G").apply { androidPins = listOf("g/G") }
        val data = FakeUserData(pins = List(Shortcuts.MAX - 1) { Shortcut("/Roms/X (X)/g$it.x") })
        val state = state(settings, src = androidSource, data = data, launcher = FakeLauncher(listOf(gAlpha, gGamma)))
        state.load(); advanceUntilIdle()
        state.openSystem(assertNotNull(androidRow(state)))
        choose(state, ContextKind.PIN)                                         // Alpha: 11 + 1 pins already
        assertEquals("Pins are full (${Shortcuts.MAX}). Unpin one first.", state.notice.value)
        assertEquals(listOf("g/G"), settings.androidPins)
        state.back()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GB" })
        choose(state, ContextKind.PIN)                                         // Tetris: a ROM pin, the same cap
        assertEquals("Pins are full (${Shortcuts.MAX}). Unpin one first.", state.notice.value)
        assertEquals(Shortcuts.MAX - 1, data.pins.size)
    }

    @Test fun x_and_switcher_ignore_android_games() = runTest {
        val runner = RecordingRunner()
        val androidPath = GamePath.of(GameRef("android", "", "a/A"))
        val data = FakeUserData(
            recents = listOf(Recent(androidPath), Recent(tetris)),
            resumable = mapOf((ANDROID_TAG to "a/A") to ResumeInfo(3), ("GB" to "Tetris.gb") to ResumeInfo(9)),
        )
        val launcher = FakeLauncher(listOf(gAlpha, gGamma))
        val state = state(androidSettings("a/A", "g/G"), src = androidSource, runner = runner, data = data, launcher = launcher)
        state.load(); advanceUntilIdle()
        state.openSystem(assertNotNull(androidRow(state)))
        assertEquals(ResumeInfo.NONE, state.resumeInfo.value)                 // no X Resume hint
        state.onButton(NxButton.X); advanceUntilIdle()
        assertTrue(launcher.launched.isEmpty())
        assertTrue(runner.launched.isEmpty())
        assertNull(state.error.value)
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        val sw = assertIs<Screen.Switcher>(state.screen.value)
        assertEquals(listOf("Tetris.gb"), sw.entries.map { it.game.fileName })
        assertTrue(sw.entries.none { it.system.android })
    }

    @Test fun android_console_rows_stay_out_of_library_counts() = runTest {
        fun TestScope.counts(launcher: AppLauncher?): String {
            val state = state(androidSettings("a/A", "g/G"), src = androidSource, launcher = launcher)
            state.load(); testScheduler.advanceUntilIdle()
            state.openSettings(SettingsSection.LIBRARY)
            return assertIs<Screen.Settings>(state.screen.value).rows[0].label
        }
        val with = counts(FakeLauncher(listOf(gAlpha, gGamma)))
        assertEquals(counts(null), with)
        assertEquals("2 games · 2 consoles", with)
    }

    // --- Android games onboarding ---

    @Test fun android_games_ask_text() {
        val ask = AndroidGamesAsk(listOf("a/A", "g/G"), listOf("Alpha", "Gamma"))
        assertEquals("Android games", ask.title)
        assertEquals("Add 2 Android games to Consoles?\n\nAlpha\nGamma", ask.text)
        assertEquals("Add 1 Android game to Consoles?\n\nAlpha", AndroidGamesAsk(listOf("a/A"), listOf("Alpha")).text)
    }

    @Test fun a_long_android_games_ask_lists_the_first_games_and_how_many_more() {
        fun ask(n: Int) = AndroidGamesAsk((1..n).map { "g$it/G" }, (1..n).map { "Game $it" })
        assertEquals("Add 6 Android games to Consoles?\n\n" + (1..6).joinToString("\n") { "Game $it" }, ask(6).text)   // all fit
        assertEquals("Add 7 Android games to Consoles?\n\n" + (1..5).joinToString("\n") { "Game $it" } + "\nand 2 more", ask(7).text)
        assertEquals("Add 40 Android games to Consoles?\n\n" + (1..5).joinToString("\n") { "Game $it" } + "\nand 35 more", ask(40).text)
    }

    // First setup: B on the Android games step goes back to the ROMs-folder offer (its hint says Back), not "Not now".
    @Test fun first_setup_b_on_the_android_games_step_goes_back() = runTest {
        val settings = freshInstall()
        val state = state(settings, src = messyHome(), launcher = FakeLauncher(listOf(gAlpha)))
        state.load(); state.getStarted()
        state.setHome(ContentRef("M")); advanceUntilIdle()
        state.select(0); state.onButton(NxButton.A)                         // Move off
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.select(1); state.onButton(NxButton.A); advanceUntilIdle()      // Skip
        assertIs<Screen.AndroidGamesStep>(state.screen.value)
        state.onButton(NxButton.B); advanceUntilIdle()
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertFalse(settings.androidGamesAsked)
    }

    // Landscape lists more of them (three columns): the cap is the caller's, the last line still says how many more.
    @Test fun an_android_games_ask_lists_up_to_a_given_cap() {
        fun ask(n: Int) = AndroidGamesAsk((1..n).map { "g$it/G" }, (1..n).map { "Game $it" })
        assertEquals((1..12).map { "Game $it" }, ask(12).shown(12))
        assertEquals((1..11).map { "Game $it" } + "and 29 more", ask(40).shown(12))
        assertEquals("Add 40 Android games to Consoles?", ask(40).question)
    }

    @Test fun first_setup_asks_about_detected_games_after_the_folder_steps_and_yes_adds_them() = runTest {
        val settings = MemorySettings()
        val state = state(settings, launcher = FakeLauncher(listOf(gGamma, gBeta, gAlpha)))
        state.load()
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertNull(state.androidGamesAsk.value)
        state.onButton(NxButton.B); advanceUntilIdle()                        // Skip
        val step = assertIs<Screen.AndroidGamesStep>(state.screen.value)
        assertEquals(AndroidGamesAsk(listOf("a/A", "g/G"), listOf("Alpha", "Gamma")), step.ask)
        assertFalse(settings.androidGamesAsked)
        state.onButton(NxButton.A); advanceUntilIdle()                        // Yes
        assertEquals(listOf("a/A", "g/G"), settings.androidConsoleApps)
        assertTrue(settings.androidGamesAsked)
        assertIs<Screen.Systems>(state.screen.value)
        assertNotNull(androidRow(state))
        assertNull(state.androidGamesAsk.value)                                // not asked again as a dialog
        state.onForeground(); advanceUntilIdle()
        assertNull(state.androidGamesAsk.value)
    }

    @Test fun first_setup_not_now_adds_nothing_and_is_not_asked_again() = runTest {
        val settings = MemorySettings()
        val state = state(settings, launcher = FakeLauncher(listOf(gAlpha)))
        state.load()
        state.setHomePast(ContentRef("Home"))
        state.onButton(NxButton.B); advanceUntilIdle()
        assertIs<Screen.AndroidGamesStep>(state.screen.value)
        state.onButton(NxButton.B); advanceUntilIdle()                        // Not now
        assertEquals(emptyList(), settings.androidConsoleApps)
        assertTrue(settings.androidGamesAsked)
        assertIs<Screen.Systems>(state.screen.value)
        assertNull(androidRow(state))
        assertNull(state.androidGamesAsk.value)
        state.load(); advanceUntilIdle()
        assertNull(state.androidGamesAsk.value)
    }

    // The step's rows take the d-pad: DOWN to Not now, then A chooses it.
    @Test fun first_setup_android_games_step_moves_with_the_d_pad() = runTest {
        val settings = MemorySettings()
        val state = state(settings, launcher = FakeLauncher(listOf(gAlpha)))
        state.load()
        state.setHomePast(ContentRef("Home"))
        state.onButton(NxButton.B); advanceUntilIdle()
        assertIs<Screen.AndroidGamesStep>(state.screen.value)
        state.onButton(NxButton.DOWN)
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.UP); state.onButton(NxButton.UP)              // round to Not now again
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.A); advanceUntilIdle()                        // Not now
        assertEquals(emptyList(), settings.androidConsoleApps)
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun first_setup_asks_after_an_added_extra_too() = runTest {
        val settings = MemorySettings()
        val state = state(settings, launcher = FakeLauncher(listOf(gAlpha)))
        state.load()
        state.setHomePast(ContentRef("Home"))
        state.addExtra(ContentRef("sd/Loose")); advanceUntilIdle()
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A); advanceUntilIdle()                     // the summary's Continue
        assertIs<Screen.AndroidGamesStep>(state.screen.value)
        state.onButton(NxButton.A); advanceUntilIdle()
        val systems = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(2, systems.systems.first { it.tag == "GBA" }.gameCount)   // the extra was scanned
        assertEquals(listOf("a/A"), settings.androidConsoleApps)
        assertNotNull(androidRow(state))
    }

    @Test fun no_question_without_a_detected_game_or_a_launcher() = runTest {
        val noGames = MemorySettings()
        val a = state(noGames, launcher = FakeLauncher(listOf(gBeta)))
        a.load(); a.setHomePast(ContentRef("Home"))
        a.onButton(NxButton.B); advanceUntilIdle()
        assertIs<Screen.Systems>(a.screen.value)
        assertNull(a.androidGamesAsk.value)
        assertFalse(noGames.androidGamesAsked)                                // stays unasked until a game is detected

        val noLauncher = MemorySettings()
        val b = state(noLauncher)
        b.load(); b.setHomePast(ContentRef("Home"))
        b.onButton(NxButton.B); advanceUntilIdle()
        assertIs<Screen.Systems>(b.screen.value)
        assertNull(b.androidGamesAsk.value)
        assertFalse(noLauncher.androidGamesAsked)
    }

    @Test fun an_existing_install_is_asked_once_over_the_menu() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val launcher = FakeLauncher(listOf(gBeta))
        val state = state(settings, src = androidSource, launcher = launcher)
        state.load(); advanceUntilIdle()
        assertNull(state.androidGamesAsk.value)                                // nothing detected: nothing asked
        assertFalse(settings.androidGamesAsked)
        launcher.apps = listOf(gGamma, gBeta, gAlpha)                         // games installed since
        state.onForeground(); advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(AndroidGamesAsk(listOf("a/A", "g/G"), listOf("Alpha", "Gamma")), state.androidGamesAsk.value)
        state.onButton(NxButton.DOWN)                                          // the dialog takes the buttons
        assertEquals(AndroidGamesAsk(listOf("a/A", "g/G"), listOf("Alpha", "Gamma")), state.androidGamesAsk.value)
        state.onButton(NxButton.A); advanceUntilIdle()                        // Yes
        assertNull(state.androidGamesAsk.value)
        assertTrue(settings.androidGamesAsked)
        assertEquals(listOf("a/A", "g/G"), settings.androidConsoleApps)
        assertEquals(listOf("Alpha", "Gamma"), androidRow(state)?.games?.map { it.shownName })
        state.onForeground(); advanceUntilIdle()
        assertNull(state.androidGamesAsk.value)
    }

    @Test fun an_existing_install_not_now_adds_nothing() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, src = androidSource, launcher = FakeLauncher(listOf(gAlpha)))
        state.load(); advanceUntilIdle()
        assertNotNull(state.androidGamesAsk.value)
        state.onButton(NxButton.B); advanceUntilIdle()                        // Not now
        assertNull(state.androidGamesAsk.value)
        assertTrue(settings.androidGamesAsked)
        assertEquals(emptyList(), settings.androidConsoleApps)
        assertNull(androidRow(state))
        state.load(); advanceUntilIdle()
        assertNull(state.androidGamesAsk.value)
    }

    @Test fun the_games_question_ignores_a_and_b_just_after_it_shows() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val launcher = FakeLauncher(listOf(gBeta))
        val state = state(settings, src = androidSource, launcher = launcher)
        state.load(); advanceUntilIdle()
        launcher.apps = listOf(gAlpha, gBeta)
        state.onForeground(); runCurrent()                                     // the dialog shows now
        val ask = assertNotNull(state.androidGamesAsk.value)
        state.onButton(NxButton.A); state.onButton(NxButton.B)                // a stray press meant for the menu
        assertTrue(state.back())                                               // B taken, not answered
        state.answerAndroidGames(true); state.answerAndroidGames(false)        // a tap on its buttons
        assertEquals(ask, state.androidGamesAsk.value)
        assertFalse(settings.androidGamesAsked)
        advanceTimeBy(ANDROID_ASK_GUARD_MILLIS - 1); runCurrent()
        state.onButton(NxButton.B)
        assertEquals(ask, state.androidGamesAsk.value)                         // still within the guard
        advanceTimeBy(2); runCurrent()
        state.onButton(NxButton.A); advanceUntilIdle()                        // past it: Yes
        assertNull(state.androidGamesAsk.value)
        assertEquals(listOf("a/A"), settings.androidConsoleApps)
    }

    @Test fun the_first_setup_step_is_not_guarded() = runTest {
        val settings = MemorySettings()
        val state = state(settings, launcher = FakeLauncher(listOf(gAlpha)))
        state.load()
        state.setHomePast(ContentRef("Home"))
        state.onButton(NxButton.B); runCurrent()
        assertIs<Screen.AndroidGamesStep>(state.screen.value)
        state.onButton(NxButton.A); advanceUntilIdle()                        // its own page: no stray press to catch
        assertEquals(listOf("a/A"), settings.androidConsoleApps)
    }

    // --- An app joining the console keeps its Home pin ---

    private fun TestScope.pinState(settings: MemorySettings, files: MemoryPrivateFiles, launcher: FakeLauncher) =
        AppState(AppDeps(settings, androidSource, RecordingRunner(), RecordingPicker(), FakeUserData(), launcher = launcher,
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

    @Test fun joining_by_the_picker_moves_its_tools_pin_to_an_android_pin() = runTest {
        val files = MemoryPrivateFiles().apply { files[ToolPins.FILE] = "CHEAT_DB\nAPP:a/A\nAPP:b/B" }
        val settings = androidSettings().apply { toolApps = listOf("a/A", "b/B"); androidPins = listOf("g/G") }
        val state = pinState(settings, files, FakeLauncher(listOf(gAlpha, gBeta, gGamma)))
        state.load(); advanceUntilIdle()
        assertEquals(listOf("a/A", "b/B"), state.screen.value.homeRows.filterIsInstance<MainRow.PinnedTool>().mapNotNull { it.row.appId })
        state.openSettings(SettingsSection.LIBRARY)
        state.select(rowIndex(state, SettingsKind.ANDROID_GAMES)); state.onButton(NxButton.A); advanceUntilIdle()      // the games picker: Alpha, Gamma, Beta
        state.select(0); state.onButton(NxButton.A); advanceUntilIdle()      // Alpha in
        assertEquals(listOf("g/G", "a/A"), settings.androidPins)              // appended
        assertEquals("CHEAT_DB\nAPP:b/B", files.files[ToolPins.FILE])
        assertEquals(listOf("CHEAT_DB", "APP:b/B"), state.toolPins)
        state.goHome()
        assertEquals(listOf("a/A"), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.fileName })   // g/G not in the console
        assertEquals(listOf("b/B"), state.screen.value.homeRows.filterIsInstance<MainRow.PinnedTool>().mapNotNull { it.row.appId })

        state.openSettings(SettingsSection.LIBRARY)
        state.select(rowIndex(state, SettingsKind.ANDROID_GAMES)); state.onButton(NxButton.A); advanceUntilIdle()
        state.select(0); state.onButton(NxButton.A); advanceUntilIdle()      // Alpha out: the pin stays an Android pin
        assertEquals(listOf("g/G", "a/A"), settings.androidPins)
        assertEquals("CHEAT_DB\nAPP:b/B", files.files[ToolPins.FILE])
        state.onButton(NxButton.A); advanceUntilIdle()                        // in again: not doubled
        assertEquals(listOf("g/G", "a/A"), settings.androidPins)
    }

    @Test fun joining_by_the_question_moves_tools_pins_and_not_now_keeps_them() = runTest {
        val files = MemoryPrivateFiles().apply { files[ToolPins.FILE] = "APP:g/G\nAPP:b/B\nAPP:a/A" }
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A", "b/B", "g/G"); androidPins = listOf("a/A") }
        val state = pinState(settings, files, FakeLauncher(listOf(gAlpha, gBeta, gGamma)))
        state.load(); advanceUntilIdle()
        assertNotNull(state.androidGamesAsk.value)
        state.onButton(NxButton.A); advanceUntilIdle()                        // Yes: Alpha and Gamma
        assertEquals(listOf("a/A", "g/G"), settings.androidPins)              // a/A already there: not doubled
        assertEquals("APP:b/B", files.files[ToolPins.FILE])
        state.goHome()
        assertEquals(listOf("a/A", "g/G"), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.fileName })

        val keepFiles = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "APP:a/A" }
        val keep = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A") }
        val other = pinState(keep, keepFiles, FakeLauncher(listOf(gAlpha)))
        other.load(); advanceUntilIdle()
        other.onButton(NxButton.B); advanceUntilIdle()                        // Not now
        assertEquals("APP:a/A", keepFiles.files[ToolPins.FILE])
        assertEquals(emptyList(), keep.androidPins)
    }

    @Test fun joining_in_first_setup_moves_tools_pins_before_the_load() = runTest {
        val files = MemoryPrivateFiles().apply { files[ToolPins.FILE] = "APP:a/A\nSETTINGS" }
        val settings = MemorySettings().apply { toolApps = listOf("a/A") }
        val state = pinState(settings, files, FakeLauncher(listOf(gAlpha)))
        state.load()
        state.setHomePast(ContentRef("Home"))
        state.onButton(NxButton.B); advanceUntilIdle()
        assertIs<Screen.AndroidGamesStep>(state.screen.value)
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(listOf("a/A"), settings.androidPins)
        assertEquals("SETTINGS", files.files[ToolPins.FILE])
        assertEquals(listOf("SETTINGS"), state.toolPins)                       // the load read the moved file
    }

    // --- No duplicates with Tools ---

    @Test fun console_apps_leave_the_tools_tab_its_pins_and_the_tools_picker() = runTest {
        val files = MemoryPrivateFiles().apply { files[ToolPins.FILE] = "APP:a/A\nAPP:b/B" }
        val settings = androidSettings("a/A").apply { toolApps = listOf("a/A", "b/B") }
        val launcher = FakeLauncher(listOf(gAlpha, gBeta))
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = AppState(AppDeps(settings, androidSource, RecordingRunner(), RecordingPicker(), FakeUserData(), launcher = launcher,
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        assertEquals(listOf("b/B"), state.screen.value.homeRows.filterIsInstance<MainRow.PinnedTool>().map { it.row.appId })
        state.openTools()
        assertEquals(listOf("App Drawer", "Beta", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
        openToolApps(state)
        assertEquals(listOf("b/B"), assertIs<Screen.ToolApps>(state.screen.value).apps.map { it.id })
        state.onButton(NxButton.B)
        assertEquals(listOf("a/A", "b/B"), settings.toolApps)                  // kept

        state.openSettings(SettingsSection.LIBRARY)
        state.select(rowIndex(state, SettingsKind.ANDROID_GAMES)); state.onButton(NxButton.A); advanceUntilIdle()      // the games picker
        state.select(0); state.onButton(NxButton.A)                           // Alpha out of the console
        assertEquals(emptyList(), settings.androidConsoleApps)
        state.goHome()
        assertEquals(listOf("a/A", "b/B"), state.screen.value.homeRows.filterIsInstance<MainRow.PinnedTool>().map { it.row.appId })
        state.openTools()
        assertEquals(listOf("App Drawer", "Alpha", "Beta", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    // --- The main menu on the second screen: dual mode ---

    private fun TestScope.dualState(): AppState =
        state(MemorySettings(ContentRef("Home")), src = bigSource()).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }

    // The top screen's details: entry 0's slow resume read lands after the highlight moved on; entry 1 stays.
    @Test fun details_follow_the_highlight_and_never_paint_a_stale_game() = runTest {
        val gate = CompletableDeferred<Unit>()
        val data = object : UserDataStore by NoUserData {
            override suspend fun resumeInfo(tag: String, fileName: String): ResumeInfo {
                if (fileName == "Alleyway.gb") withContext(NonCancellable) { gate.await() }   // ignores the move's cancel: only the sameGame guard stops it
                return ResumeInfo(0, "file:///$fileName.png", 1L)
            }
        }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), data = data).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.select(state.consoleRows().indexOfFirst { it.system.tag == "GB" }); state.onButton(NxButton.A); advanceUntilIdle()
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("Alleyway.gb", games.entries[0].game.fileName)
        assertEquals(games.entries[0].game, state.topDetails.value?.entry?.game)   // its page at once; the pictures still reading
        state.onButton(NxButton.DOWN); advanceUntilIdle()
        val entry1 = games.entries[1]
        assertEquals(entry1.game, state.topDetails.value?.entry?.game)
        assertEquals("file:///Tetris.gb.png", state.topDetails.value?.resume?.previewPath)
        gate.complete(Unit); advanceUntilIdle()
        assertEquals(entry1.game, state.topDetails.value?.entry?.game)
        assertEquals("file:///Tetris.gb.png", state.topDetails.value?.resume?.previewPath)
        state.onDualMenu(false)
        assertNull(state.topDetails.value)   // one screen: no top page
    }

    // --- The top screen's stats ---

    @Test fun stats_refresh_after_a_game_is_played() = runTest {
        val tetris = "/Roms/Game Boy (GB)/Tetris.gb"
        var total = GameTotal(1, "Tetris", "GB", tetris, totalMs = 3_600_000, plays = 2, lastPlayedAt = 1L)
        val data = object : GameTimeData by NoGameTime { override suspend fun byPath() = mapOf(tetris to total) }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), gameTime = data).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.selectConsole("GB"); advanceUntilIdle()
        assertEquals("Game Boy", state.topStats.value!!.title)
        assertEquals(3, state.topStats.value!!.games)
        assertEquals(3_600_000L, state.topStats.value!!.playedMs)
        total = total.copy(totalMs = 7_200_000, plays = 3)
        state.onForeground(); advanceUntilIdle()   // back from the game: play time read again
        assertEquals(7_200_000L, state.topStats.value!!.playedMs)
    }

    @Test fun collection_stats_follow_the_highlighted_collection() = runTest {
        val state = dualState()
        state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.COLLECTIONS }); advanceUntilIdle()
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { it is MainRow.Collection && it.name == "RPGs" }); advanceUntilIdle()
        val s = assertNotNull(state.topStats.value)
        assertEquals("RPGs", s.title)
        assertEquals(2, s.games)
        assertEquals(1, s.consoles)
        state.onDualMenu(false)
        assertNull(state.topStats.value)   // one screen: no top page
    }

    @Test fun console_stats_read_the_bios_from_the_platform() = runTest {
        val facts = object : TopFactsPlatform {
            override suspend fun biosMissing(tag: String) = BiosMissing.REQUIRED.takeIf { tag == "GB" }
        }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), topFacts = facts).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.selectConsole("GB"); advanceUntilIdle()
        assertEquals(BiosMissing.REQUIRED, state.topStats.value?.bios)
    }

    @Test fun shelf_games_carry_their_resume_pictures() = runTest {
        val data = object : UserDataStore by NoUserData {
            override suspend fun resumeInfo(tag: String, fileName: String) = if (fileName == "Tetris.gb") ResumeInfo(9, "file:///tetris.png") else ResumeInfo.NONE
        }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), data = data).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.selectConsole("GB"); advanceUntilIdle()
        val shelf = assertNotNull(state.topStats.value).shelf.associate { it.entry.game.fileName to it.resume }
        assertEquals(mapOf("Alleyway.gb" to null, "Tetris.gb" to "file:///tetris.png", "Wario Land.gb" to null), shelf)
    }

    private fun TestScope.dualConsoleState(runner: RecordingRunner): AppState {
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), runner = runner).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.selectConsole("GB"); advanceUntilIdle()
        return state
    }

    @Test fun a_top_tap_launches_and_quit_returns_to_the_console_row() = runTest {
        val runner = RecordingRunner()
        val state = dualConsoleState(runner)
        val row = state.selection.value.index
        val tile = assertNotNull(state.topStats.value).shelf.first().entry
        assertNotNull(state.launchFromTop(tile)); advanceUntilIdle()
        assertEquals(listOf(tile.game.path), runner.launched.map { it.gamePath })
        state.onForeground(); advanceUntilIdle()   // the game quit
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(row, state.selection.value.index)
        assertEquals("GB", assertIs<MainRow.System>(back.rows[row]).system.tag)
    }

    @Test fun a_top_tap_does_nothing_while_a_context_menu_or_prompt_is_open() = runTest {
        val runner = RecordingRunner()
        val state = dualConsoleState(runner)
        val tile = assertNotNull(state.topStats.value).shelf.first().entry
        state.openSearch(); advanceUntilIdle()
        assertTrue(state.textEntryOpen)
        assertNull(state.launchFromTop(tile)); advanceUntilIdle()
        assertTrue(runner.launched.isEmpty())
        state.back()
        state.selectConsole("GBA"); advanceUntilIdle()   // the shelf shown belongs to another console now
        assertNull(state.launchFromTop(tile)); advanceUntilIdle()
        assertTrue(runner.launched.isEmpty())
    }

    @Test fun a_top_tap_does_nothing_while_the_layout_panel_a_dialog_or_a_message_has_the_bottom() = runTest {
        val runner = RecordingRunner()
        val state = dualConsoleState(runner)
        val tile = assertNotNull(state.topStats.value).shelf.first().entry
        state.toggleLayoutMenu()
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        assertNull(state.launchFromTop(tile)); advanceUntilIdle()
        state.closeLayoutMenu()
        val dialog = state.dialogFocus.opened()
        assertNull(state.launchFromTop(tile)); advanceUntilIdle()
        state.dialogFocus.closed(dialog)
        assertTrue(runner.launched.isEmpty())
        assertNotNull(state.launchFromTop(tile)); advanceUntilIdle()
    }

    // GB's BIOS read finishes after the highlight moved to GBA, ignoring the move's cancel: GBA's page must stay.
    @Test fun stats_never_paint_a_console_the_highlight_left() = runTest {
        val gate = CompletableDeferred<Unit>()
        val facts = object : TopFactsPlatform {
            override suspend fun biosMissing(tag: String): BiosMissing? {
                if (tag == "GB") withContext(NonCancellable) { gate.await() }
                return null
            }
        }
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource(), topFacts = facts).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        state.openConsolesTab(); advanceUntilIdle()
        state.selectConsole("GB"); advanceUntilIdle()
        state.selectConsole("GBA"); advanceUntilIdle()
        assertEquals("Game Boy Advance", state.topStats.value?.title)
        gate.complete(Unit); advanceUntilIdle()
        assertEquals("Game Boy Advance", state.topStats.value?.title)
    }

    // App moving to the other display (a new App instance) must not load again: the open list and its highlight stay.
    @Test fun a_second_load_once_leaves_the_open_list_alone() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = bigSource())
        state.loadOnce(); advanceUntilIdle()
        state.openConsolesTab(); advanceUntilIdle()
        state.openSystem(state.consoleRows().first().system)
        state.onButton(NxButton.DOWN)
        val before = state.screen.value
        state.loadOnce(); advanceUntilIdle()
        assertSame(before, state.screen.value)
        assertEquals(1, state.selection.value.index)
    }

    private fun AppState.consoleRows() = assertIs<Screen.Systems>(screen.value).rows.filterIsInstance<MainRow.System>()

    @Test fun an_open_achievements_panel_closes_when_dual_mode_turns_on() = runTest {
        val f = panelFixture()
        f.state.openConsole("GB")
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        f.state.onDualMenu(true)
        assertNull(f.state.raPanel.value)
    }

    // A console and a collection open on one tap through nxTap (select, then openSelected): dual mode must not open it a
    // second time (the list's first game would launch).
    @Test fun a_one_tap_console_or_collection_opens_once_in_dual_mode() = runTest {
        for (style in listOf(MenuStyle.LIST, MenuStyle.GRID, MenuStyle.CAROUSEL, MenuStyle.BACKDROP)) {
            val settings = MemorySettings(ContentRef("Home")).apply {
                menuStyles = LIST_TABS + (MenuCategory.CONSOLES to style) + (MenuCategory.COLLECTIONS to style)
            }
            val runner = RecordingRunner()
            val state = state(settings, src = bigSource(), runner = runner).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
            state.openConsolesTab(); advanceUntilIdle()
            val rows = assertIs<Screen.Systems>(state.screen.value).rows
            state.select(1); state.openSelected(); advanceUntilIdle()
            val list = assertIs<Screen.Games>(state.screen.value, "$style")
            assertEquals((rows[1] as MainRow.System).system.tag, (list.source as ListSource.Console).system.tag, "$style")
            assertTrue(runner.launched.isEmpty(), "$style launched ${runner.launched}")
            assertTrue(state.back()); advanceUntilIdle()
            state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.COLLECTIONS }); advanceUntilIdle()
            state.select(1); state.openSelected(); advanceUntilIdle()
            assertEquals(ListSource.Collection("Zeta"), assertIs<Screen.Games>(state.screen.value, "$style").source, "$style")
            assertTrue(runner.launched.isEmpty(), "$style launched ${runner.launched}")
        }
    }

    // Dual: the bottom screen's game list opens the panel as one screen does: its trophy icon, the top screen's tap, X,
    // the game's menu (Details panel Hide); B closes it.
    @Test fun the_dual_game_list_opens_the_panel() = runTest {
        val f = panelFixture()
        f.state.onDualMenu(true)
        f.state.openConsole("GB")
        f.state.toggleRaPanel(); advanceUntilIdle()   // the trophy icon
        assertEquals(listOf("First", "Second"), assertNotNull(f.state.raPanel.value).visible.map { it.title })
        f.state.onButton(NxButton.B)
        assertNull(f.state.raPanel.value)
        assertIs<Screen.Games>(f.state.screen.value)   // the list stays
        f.state.openRaPanel(); advanceUntilIdle()   // the top screen's achievements tap
        assertNotNull(f.state.raPanel.value)
        f.state.onButton(NxButton.B)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        f.state.onButton(NxButton.B)
        assertNull(f.state.raPanel.value)
        f.state.settings.gameListAchievementsPanel = false   // Hide: the game's menu carries Achievements
        f.state.openContextMenu(0)
        assertTrue(assertNotNull(assertIs<Screen.Games>(f.state.screen.value).menu).items.any { it.kind == ContextKind.ACHIEVEMENTS })
    }

    // Dual, Details panel Hide: a game without a set has no Achievements row, as X opens nothing for it there.
    @Test fun the_dual_menu_offers_achievements_only_for_a_game_with_a_set() = runTest {
        val f = raFixture()
        f.state.settings.raUsername = "me"; f.state.settings.raToken = "t"
        f.state.onForeground(); advanceUntilIdle()
        f.state.onDualMenu(true)
        f.state.settings.gameListAchievementsPanel = false
        f.state.openConsole("GB")
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNull(f.state.raPanel.value)
        f.state.openContextMenu(0)
        assertTrue(assertNotNull(assertIs<Screen.Games>(f.state.screen.value).menu).items.none { it.kind == ContextKind.ACHIEVEMENTS })
    }

    // NX keyboard: every text prompt types through it while the app has its own keyboard (AppDeps.ownKeyboard).
    private fun TestScope.keyboardSearchState(settings: MemorySettings = MemorySettings(ContentRef("Home")), onSecond: () -> Boolean = { false }) =
        state(settings, src = searchSource(), ownKeyboard = true, onSecond = onSecond).also { it.load() }

    @Test fun keyboard_search_types_through_it() = runTest {
        val state = keyboardSearchState()
        state.onButton(NxButton.START)
        assertNotNull(state.textEntry.value)
        state.onButton(NxButton.A)   // the highlight starts on g
        assertEquals("g", assertIs<Screen.Systems>(state.screen.value).search)
    }

    @Test fun keyboard_search_on_the_games_tab_is_the_global_search() = runTest {
        val state = keyboardSearchState()
        state.selectTab(1); state.gamesTab()
        state.onButton(NxButton.START)
        assertNotNull(state.textEntry.value)
        assertEquals("Search", state.textEntryConfirmLabel)
        state.onButton(NxButton.A)   // the highlight starts on g
        assertEquals("g", state.gamesTab().search)
        state.onButton(NxButton.START)   // the keyboard's START confirms: the global search's results
        assertEquals(ListSource.Search("g"), assertIs<Screen.Games>(state.screen.value).source)
        assertNull(state.textEntry.value)
    }

    @Test fun keyboard_start_submits_search_as_a_did() = runTest {
        val state = keyboardSearchState()
        state.onButton(NxButton.START)
        state.searchDraft("tetris")
        state.onButton(NxButton.START)
        assertEquals(ListSource.Search("tetris"), assertIs<Screen.Games>(state.screen.value).source)
        assertNull(state.textEntry.value)
    }

    @Test fun keyboard_menu_cancels_rename_with_text() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", "Zelda.gb")))
        val state = state(MemorySettings(ContentRef("Home")), src = src, ownKeyboard = true)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)
        choose(state, ContextKind.RENAME)
        val before = assertIs<MenuPrompt.Rename>((state.screen.value as Screen.Games).menu!!.prompt).initial
        state.onButton(NxButton.MENU)
        val games = assertIs<Screen.Games>(state.screen.value)
        assertNull(games.menu?.prompt)
        assertEquals(before, games.entries[state.selection.value.index].shown)
    }

    @Test fun keyboard_new_prompt_starts_fresh() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", "Zelda.gb")))
        val state = state(MemorySettings(ContentRef("Home")), src = src, ownKeyboard = true)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)
        state.onButton(NxButton.START)   // the list's search
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.A)
        state.onButton(NxButton.MENU)    // closes it
        assertNull(state.textEntry.value)
        choose(state, ContextKind.RENAME)
        val entry = assertNotNull(state.textEntry.value)
        assertEquals(EntryFocus.Keys(NxKeys.HOME), entry.focus)
        assertEquals(entry.fields[0].value.length, entry.cursor)
    }

    @Test fun keyboard_android_setting_turns_it_off() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { androidKeyboard = true }
        val state = keyboardSearchState(settings)
        state.onButton(NxButton.START)
        assertNull(state.textEntry.value)
        state.onButton(NxButton.A)   // A confirms as with Android's keyboard; blank, so the prompt stays and nothing is typed
        assertEquals("", assertIs<Screen.Systems>(state.screen.value).search)
    }

    @Test fun keyboard_second_display_always_nx() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { androidKeyboard = true }
        val state = keyboardSearchState(settings, onSecond = { true })
        state.onButton(NxButton.START)
        assertNotNull(state.textEntry.value)
    }

    @Test fun keyboard_ra_sign_in_select_then_start_signs_in() = runTest {
        val f = raFixture(ownKeyboard = true); val state = f.state
        f.http.on("login2", body = """{"Success":true,"User":"Me","Token":"tok"}""")
        openRaSettings(state)
        state.openSelected()   // Sign in
        assertTrue(state.raSettings().signingIn)
        state.keyboardType("me")
        state.onButton(NxButton.SELECT)
        state.keyboardType("secret")
        assertEquals("me", state.raSettings().draftUser)
        state.onButton(NxButton.START)
        assertEquals(listOf("r=login2&u=me&p=secret"), f.http.posts)
    }

    @Test fun keyboard_paste_inserts_clipboard_text() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), RecordingPicker(), ownKeyboard = true, pasteText = { "te\ntris" }, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler))).also { it.load() }
        state.onButton(NxButton.START)
        state.keyboardTapKey(KeyPos(4, NxKeys.rows(KeyPage.LETTERS, twoFields = false)[4].indexOf(Key.Paste)))
        assertEquals("tetris", assertIs<Screen.Systems>(state.screen.value).search)
    }

    @Test fun keyboard_taps_wait_under_an_error() = runTest {
        val state = keyboardSearchState()
        state.onButton(NxButton.START)
        state.showError("Something went wrong")
        state.keyboardTapKey(NxKeys.HOME)
        state.keyboardType("x")
        assertEquals("", assertIs<Screen.Systems>(state.screen.value).search)
    }

    @Test fun keyboard_prompt_leaving_the_second_display_follows_the_setting_again() = runTest {
        var onSecond = true
        val settings = MemorySettings(ContentRef("Home")).apply { androidKeyboard = true }
        val state = keyboardSearchState(settings, onSecond = { onSecond })
        state.onButton(NxButton.START)
        assertNotNull(state.textEntry.value)
        onSecond = false
        state.refreshKeyboard()
        assertNull(state.textEntry.value)
    }

    @Test fun keyboard_onboarding_art_prompts_count_as_text_entry() =
        assertTrue(textEntryOpen(Screen.Onboarding(OnboardingStep.entries.first(), "", emptyList(), emptyList(), artSignIn = true)))

    @Test fun keyboard_row_in_system_settings() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, ownKeyboard = true)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val at = rows.indexOfFirst { it.kind == SettingsKind.KEYBOARD }
        assertEquals("Keyboard", rows[at].label); assertEquals("NX", rows[at].secondary)
        state.select(at); state.padStep(NxButton.RIGHT)
        assertTrue(settings.androidKeyboard)
        assertEquals("Android", assertIs<Screen.Settings>(state.screen.value).rows[at].secondary)
    }
}
