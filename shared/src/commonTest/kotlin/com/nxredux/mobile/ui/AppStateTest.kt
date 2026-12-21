package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.keyboard.EntryFocus
import com.nxredux.mobile.ui.keyboard.Key
import com.nxredux.mobile.ui.keyboard.KeyPage
import com.nxredux.mobile.ui.keyboard.KeyPos
import com.nxredux.mobile.ui.keyboard.NxKeys

import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.library.CountingRomsSource
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.IndexedExtra
import com.nxredux.mobile.library.IndexedGame
import com.nxredux.mobile.library.LibraryIndex
import com.nxredux.mobile.library.LibraryIndexCodec
import com.nxredux.mobile.library.LibraryScanner
import com.nxredux.mobile.library.ListingFault
import com.nxredux.mobile.library.RomsSource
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
import com.nxredux.mobile.storage.NoUserData
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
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
