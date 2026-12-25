package com.nxredux.mobile.ui

import com.nxredux.mobile.library.CollectionCountCache
import com.nxredux.mobile.library.CountingRomsSource
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.LibraryIndexCodec
import com.nxredux.mobile.library.ListingFault
import com.nxredux.mobile.library.ListingUnavailable
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.LibraryIndexStore
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CompletableDeferred

/** Collections: the tab and its counts, adding and removing games, and renaming and deleting a collection. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateCollectionsTest : AppStateRig() {
    @Test fun a_rescan_after_every_collection_file_went_drops_the_tab() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
        src.delete("Home/Collections/RPGs.txt"); src.delete("Home/Collections/Racing.txt")   // outside the app
        state.rescan()                                                   // Collections/ is listed again: no names now
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
    }

    @Test fun a_rescan_after_a_collection_appeared_brings_the_tab_in() = runTest {
        val src = sourceWithCollections().apply { delete("Home/Collections/RPGs.txt"); delete("Home/Collections/Racing.txt") }
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        src.writeText(ContentRef("Home/Collections"), "RPGs.txt", "$mk\n")   // outside the app
        state.rescan()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
        assertEquals(listOf("RPGs"), state.openCollectionsTab())
    }

    @Test fun a_hidden_collections_listing_keeps_the_collections_row() = runTest {
        val src = sourceWithCollections()
        var hide = false
        val hiding = object : RomsSource by src {
            override suspend fun listChildren(dir: ContentRef): List<Entry> =
                if (hide && dir.value == "Home/Collections") throw ListingUnavailable(dir.value) else src.listChildren(dir)
        }
        val state = state(MemorySettings(ContentRef("Home")), src = hiding)
        state.load()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
        hide = true
        state.rescan()                                                   // the scan lists; only Collections/ is hidden
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
        assertEquals(listOf("Racing", "RPGs"), state.openCollectionsTab())   // no proof there is nothing: the names as last listed
        src.listingFault = ListingFault.UNAVAILABLE                      // every listing hidden: the Collections tab stays too
        state.rescan()
        state.dismissError()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
    }

    @Test fun collections_row_opens_the_names_then_a_collection_lists_its_resolvable_games() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = sourceWithCollections())
        state.load()
        assertEquals(listOf("Racing", "RPGs"), state.openCollectionsTab())
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Collection("RPGs"), list.source)
        assertEquals(listOf("Mario Kart DS"), list.entries.map { it.game.shownName })   // the missing line is skipped
        assertTrue(state.back())
        assertEquals(1, state.selection.value.index)                     // back on RPGs
        state.screen.value.collectionNames()                             // on the Collections tab
        state.select(0); state.onButton(NxButton.A)                      // Racing (empty)
        state.screen.value.collectionNames()                             // an empty collection cannot open: stays on the tab
    }

    @Test fun on_an_index_start_the_collections_row_joins_after_the_home_probe_keeping_the_highlighted_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val src = sourceWithCollections()
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings, src)))
        lateinit var st: AppState
        val firstShow = ArrayList<List<MenuCategory>>()
        val early = ArrayList<String>()
        val counting = CountingRomsSource(src) {
            val shown = st.screen.value as? Screen.Systems
            if (shown == null) early += it
            else if (firstShow.isEmpty()) { firstShow += shown.tabs.map { it.category }; st.onConsoles(); st.select(1) }   // the home probe: the menu is up; the user moves to GBA
        }
        st = AppState(AppDeps(settings, counting, RecordingRunner(), RecordingPicker(), indexStore = store, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        st.load()
        assertEquals(emptyList<String>(), early)                         // still no tree access before the first show
        assertTrue(MenuCategory.COLLECTIONS !in firstShow.single())
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(st))
        assertEquals(1, st.selection.value.index)                        // still on GBA
    }

    @Test fun collection_counts_come_after_the_menu_and_an_unreadable_file_gives_none() = runTest {
        val src = CountingRomsSource(sourceWithCollections(broken = true))
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), src = src, data = data)
        state.load()
        state.openCollectionsTab()
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        // RPGs: Mario Kart resolves, the missing line does not; Racing is empty; Broken would not read, so no count (not 0).
        assertEquals(listOf(MainRow.Collection("Broken", null), MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 1)), rows.map { (it as MainRow.Collection).copy(previews = emptyList()) })
        // The tile shows the first games' pictures: RPGs' one resolved game; none for an empty or unreadable one.
        assertEquals(listOf(0, 0, 1), rows.map { (it as MainRow.Collection).previews.size })
        // A rebuild that changes no collection (a pin) counts from the cache: no collection file is read again.
        val reads = src.calls.count { it.startsWith("readText:Home/Collections/") }
        assertTrue(reads > 0)
        state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        state.onButton(NxButton.A)
        choose(state, ContextKind.PIN)
        assertEquals(1, data.pins.size)
        assertEquals(reads, src.calls.count { it.startsWith("readText:Home/Collections/") })
        assertEquals(rows, state.back().let { state.openCollectionsTab(); assertIs<Screen.Systems>(state.screen.value).rows })
    }

    @Test fun a_count_pass_that_went_stale_while_reading_is_dropped_and_counted_again() = runTest {
        val inner = sourceWithCollections()
        val gate = CompletableDeferred<Unit>()
        var held = false
        // The pass's first read of RPGs.txt takes the text, then waits: the file changes before the pass stores its count.
        val src = object : RomsSource by inner {
            override suspend fun readText(file: ContentRef): String? {
                val text = inner.readText(file)
                if (file.value == "Home/Collections/RPGs.txt" && !held) { held = true; gate.await() }
                return text
            }
        }
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()                                                     // the pass is waiting inside its RPGs read
        state.onConsoles()
        assertTrue(held)
        state.select(0); state.onButton(NxButton.A)                      // GB list
        choose(state, ContextKind.ADD_TO_COLLECTION)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)        // Tetris into RPGs: its count is stale
        assertEquals("Added to RPGs", state.notice.value)
        gate.complete(Unit)                                              // the old read (Mario Kart alone: 1) comes back
        assertTrue(state.back())
        // The stale 1 was dropped: RPGs was read again and counts Mario Kart and Tetris.
        assertEquals(listOf(MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 2)), state.collectionRows())
    }

    @Test fun adding_to_a_collection_recounts_only_that_one() = runTest {
        val src = CountingRomsSource(sourceWithCollections())
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        assertEquals(listOf(MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 1)), state.collectionRows())
        state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        fun reads(name: String) = src.calls.count { it == "readText:Home/Collections/$name.txt" }
        val racing = reads("Racing")
        state.select(0); state.onButton(NxButton.A)                      // GB list
        choose(state, ContextKind.ADD_TO_COLLECTION)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)        // Tetris into RPGs
        assertTrue(state.back())
        assertEquals(listOf(MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 2)), state.collectionRows())
        assertEquals(racing, reads("Racing"))                            // Racing's count came from the cache
    }

    /** [sourceWithCollections] with its collection files written at [at], so the provider reports a stamp for each. */
    private suspend fun stampedCollections(broken: Boolean = false, at: Long = 100L) = sourceWithCollections(broken).apply {
        now = at
        writeText(ContentRef("Home/Collections"), "RPGs.txt", textAt("Home/Collections/RPGs.txt")!!)
        writeText(ContentRef("Home/Collections"), "Racing.txt", "")
    }

    private fun TestScope.countState(settings: MemorySettings, src: RomsSource, files: PrivateFiles, store: LibraryIndexStore) =
        AppState(
            AppDeps(settings, src, RecordingRunner(), RecordingPicker(), indexStore = store, privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )

    /** A first run that counts every collection and stores the counts; its index and cache are what the next start finds. */
    private suspend fun TestScope.firstRun(settings: MemorySettings, src: RomsSource, files: MemoryPrivateFiles, store: LibraryIndexStore) {
        val first = countState(settings, src, files, store)
        first.load()
        assertEquals(listOf(MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 1)), first.collectionRows().filter { (it as MainRow.Collection).name != "Broken" })
        advanceUntilIdle()   // the coalesced cache write
        assertNotNull(files.files[CollectionCountCache.FILE])
    }

    private fun CountingRomsSource.collectionReads() = calls.filter { it.startsWith("readText:Home/Collections/") }

    @Test fun a_cold_start_with_a_valid_count_cache_reads_no_collection_file() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val src = stampedCollections()
        val files = MemoryPrivateFiles()
        val store = MemoryLibraryIndexStore()
        firstRun(settings, src, files, store)
        val counting = CountingRomsSource(src)
        val state = countState(settings, counting, files, store)
        state.load(); advanceUntilIdle()
        assertEquals(listOf(MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 1)), state.collectionRows())
        assertEquals(emptyList(), counting.collectionReads())
    }

    @Test fun a_cold_start_shows_the_last_runs_collections_before_any_tree_access() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val src = stampedCollections()
        val files = MemoryPrivateFiles()
        val store = MemoryLibraryIndexStore()
        firstRun(settings, src, files, store)
        lateinit var state: AppState
        val firstShow = ArrayList<List<Any>>()
        val counting = CountingRomsSource(src) { if (firstShow.isEmpty()) firstShow += state.collectionRows() }
        state = countState(settings, counting, files, store)
        state.load(); advanceUntilIdle()
        assertEquals(listOf(MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 1)), firstShow.single())
    }

    @Test fun collections_deleted_between_runs_leave_after_the_probe_and_stay_away() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val src = stampedCollections()
        val files = MemoryPrivateFiles()
        val store = MemoryLibraryIndexStore()
        firstRun(settings, src, files, store)
        src.delete("Home/Collections/RPGs.txt"); src.delete("Home/Collections/Racing.txt")
        val state = countState(settings, src, files, store)
        state.load(); advanceUntilIdle()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        assertEquals(emptySet(), com.nxredux.mobile.library.CollectionCountCodec.decode(files.files[CollectionCountCache.FILE]).keys)
    }

    @Test fun a_changed_collection_file_is_the_only_one_counted_again() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val src = stampedCollections()
        val files = MemoryPrivateFiles()
        val store = MemoryLibraryIndexStore()
        firstRun(settings, src, files, store)
        src.now = 200L
        src.writeText(ContentRef("Home/Collections"), "RPGs.txt", "$mk\n$tetris\n")   // on the handheld, between runs
        val counting = CountingRomsSource(src)
        val state = countState(settings, counting, files, store)
        state.load(); advanceUntilIdle()
        assertEquals(listOf(MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 2)), state.collectionRows())
        assertEquals(listOf("readText:Home/Collections/RPGs.txt"), counting.collectionReads())
        advanceUntilIdle()
        // The new count is stored: the start after that reads nothing.
        val again = CountingRomsSource(src)
        countState(settings, again, files, store).apply { load(); advanceUntilIdle() }
        assertEquals(emptyList(), again.collectionReads())
    }

    @Test fun a_changed_library_counts_every_collection_again() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val src = stampedCollections()
        val files = MemoryPrivateFiles()
        firstRun(settings, src, files, MemoryLibraryIndexStore())
        src.delete("Home/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")      // gone between runs; the next start scans
        val counting = CountingRomsSource(src)
        val state = countState(settings, counting, files, MemoryLibraryIndexStore())
        state.load(); advanceUntilIdle()
        assertEquals(listOf(MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 0)), state.collectionRows())
        assertEquals(setOf("readText:Home/Collections/RPGs.txt", "readText:Home/Collections/Racing.txt"), counting.collectionReads().toSet())
    }

    @Test fun an_unreadable_collection_is_not_cached_and_is_read_again_next_start() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val src = stampedCollections(broken = true)
        val files = MemoryPrivateFiles()
        val store = MemoryLibraryIndexStore()
        firstRun(settings, src, files, store)
        val counting = CountingRomsSource(src)
        val state = countState(settings, counting, files, store)
        state.load(); advanceUntilIdle()
        assertEquals(listOf(MainRow.Collection("Broken", null), MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 1)), state.collectionRows())
        assertEquals(listOf("readText:Home/Collections/Broken.txt"), counting.collectionReads())
    }

    @Test fun a_corrupt_count_cache_is_ignored_and_rewritten() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val src = stampedCollections()
        val files = MemoryPrivateFiles().apply { files[CollectionCountCache.FILE] = "{\"version\":1,\"entries\":[{\"name\":" }
        val state = countState(settings, src, files, MemoryLibraryIndexStore())
        state.load(); advanceUntilIdle()
        assertEquals(listOf(MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 1)), state.collectionRows())
        assertEquals(setOf("Racing", "RPGs"), com.nxredux.mobile.library.CollectionCountCodec.decode(files.files[CollectionCountCache.FILE]).keys)
    }

    @Test fun remove_from_collection_rewrites_the_file_and_an_emptied_collection_returns_to_the_page() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.openCollectionsTab(); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)   // Collections -> RPGs
        choose(state, ContextKind.REMOVE_FROM_COLLECTION)
        assertEquals("/Roms/Game Boy (GB)/missing.gb\n", src.textAt("Home/Collections/RPGs.txt"))
        assertEquals("Removed from RPGs", state.notice.value)
        assertEquals(MainRow.Collection("RPGs", count = 0), assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index])   // the Collections tab on RPGs; its one line resolves to nothing
        state.screen.value.collectionNames()
    }

    @Test fun add_to_collection_lists_the_names_then_new_collection_prompts_and_creates_the_file() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.onConsoles()
        state.select(0); state.onButton(NxButton.A)                      // GB list
        choose(state, ContextKind.ADD_TO_COLLECTION)
        val sub = assertIs<Screen.Games>(state.screen.value).menu!!.sub!!
        assertEquals(listOf("Racing", "RPGs", "New collection…"), sub.labels)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)        // RPGs
        assertEquals("$mk\n/Roms/Game Boy (GB)/missing.gb\n$tetris\n", src.textAt("Home/Collections/RPGs.txt"))
        assertEquals("Added to RPGs", state.notice.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        choose(state, ContextKind.ADD_TO_COLLECTION)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)        // RPGs again
        assertEquals("Already in RPGs", state.notice.value)
        choose(state, ContextKind.ADD_TO_COLLECTION)
        repeat(2) { state.onButton(NxButton.DOWN) }; state.onButton(NxButton.A)   // New collection…
        assertIs<MenuPrompt.NewCollection>(assertIs<Screen.Games>(state.screen.value).menu!!.prompt)
        state.menuDraft("Puzzle"); state.onButton(NxButton.A)
        assertEquals("$tetris\n", src.textAt("Home/Collections/Puzzle.txt"))
        assertEquals("Added to Puzzle", state.notice.value)
        assertTrue(state.back())
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
        assertEquals(listOf("Puzzle", "Racing", "RPGs"), state.openCollectionsTab())   // the new collection is re-listed
    }

    @Test fun a_bad_collection_name_is_refused_and_a_first_collection_creates_the_folder() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)
        choose(state, ContextKind.ADD_TO_COLLECTION)
        assertEquals(listOf("New collection…"), assertIs<Screen.Games>(state.screen.value).menu!!.sub!!.labels)
        state.onButton(NxButton.A)
        state.menuDraft("a:b"); state.onButton(NxButton.A)
        assertEquals("Names cannot be empty, start with a dot or contain / \\ : * ? \" < > |", state.error.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.dismissError()
        choose(state, ContextKind.ADD_TO_COLLECTION); state.onButton(NxButton.A)
        state.menuDraft("Favourites"); state.onButton(NxButton.A)
        assertEquals("$tetris\n", source.textAt("Home/Collections/Favourites.txt"))
        assertTrue(state.back())
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
    }

    // --- Collections tab: Rename and Delete ---

    private fun AppState.collectionsMenu(): ContextMenu = assertNotNull(assertIs<Screen.Systems>(screen.value).menu)

    private fun AppState.highlightedCollection(): MainRow.Collection =
        assertIs<MainRow.Collection>(assertIs<Screen.Systems>(screen.value).rows[selection.value.index]).copy(previews = emptyList())

    /** On the Collections tab: Rename on the highlighted collection, [text] typed, A pressed. */
    private fun renameCollection(state: AppState, text: String) {
        choose(state, ContextKind.RENAME_COLLECTION)
        val p = assertIs<MenuPrompt.RenameCollection>(state.collectionsMenu().prompt)
        assertEquals(state.highlightedCollection().name, p.initial)      // prefilled with the current name
        assertEquals(p.initial, p.draft)
        assertTrue(state.textEntryOpen)
        state.menuDraft(text)
        state.onButton(NxButton.A)
    }

    @Test fun menu_or_a_long_press_on_a_collection_offers_rename_and_delete() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = sourceWithCollections())
        state.load()
        assertEquals(listOf("Racing", "RPGs"), state.openCollectionsTab())
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.RENAME_COLLECTION, ContextKind.DELETE_COLLECTION), menuKinds(state))
        assertEquals(listOf("Rename", "Delete"), state.collectionsMenu().items.map { it.label })
        assertEquals("Racing", state.collectionsMenu().caption)
        state.onButton(NxButton.B)
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        state.openContextMenu(1)                                         // a long press on RPGs
        assertEquals(1, state.selection.value.index)
        assertEquals("RPGs", state.collectionsMenu().caption)
        assertEquals("RPGs", state.collectionsMenu().collection)
    }

    @Test fun rename_collection_renames_the_file_keeps_its_games_and_stays_on_the_row() = runTest {
        val src = CountingRomsSource(sourceWithCollections())
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.openCollectionsTab()
        state.select(1)                                                  // RPGs
        val before = assertNotNull(src.readText(ContentRef("Home/Collections/RPGs.txt")))
        renameCollection(state, "  Adventures ")
        assertEquals(before, src.readText(ContentRef("Home/Collections/Adventures.txt")))   // same lines, same order
        assertNull(src.readText(ContentRef("Home/Collections/RPGs.txt")))
        assertEquals(listOf("rename:Home/Collections/RPGs.txt>Adventures.txt"), src.calls.filter { it.startsWith("rename:") })
        assertEquals(listOf("Adventures", "Racing"), state.screen.value.collectionNames())
        assertEquals(MainRow.Collection("Adventures", 1), state.highlightedCollection())   // re-sorted to the top, still highlighted, counted
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertFalse(state.textEntryOpen)
        assertEquals("Renamed", state.notice.value)
        assertNull(state.error.value)
        state.onButton(NxButton.A)                                       // it opens under its new name
        assertEquals(ListSource.Collection("Adventures"), assertIs<Screen.Games>(state.screen.value).source)
        assertEquals(listOf("Mario Kart DS"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
        assertTrue(state.back())
        assertEquals(MainRow.Collection("Adventures", 1), state.highlightedCollection())
        renameCollection(state, "adventures")                            // only the case changes: allowed
        assertEquals(listOf("adventures", "Racing"), state.screen.value.collectionNames())
        assertEquals("adventures", state.highlightedCollection().name)
    }

    @Test fun rename_collection_refuses_bad_and_taken_names_and_the_same_name_is_a_no_op() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.openCollectionsTab()
        state.select(1)                                                  // RPGs
        val written = src.written.size
        val invalid = "Names cannot be empty, start with a dot or contain / \\ : * ? \" < > |"
        for (bad in listOf("   ", "a:b", "x/y", ".hidden", "map")) {
            renameCollection(state, bad)
            assertEquals(invalid, state.error.value, bad)
            assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
            state.dismissError()
        }
        renameCollection(state, " racing ")                              // another collection's name, in another case
        assertEquals("There is already a collection named racing", state.error.value)
        state.dismissError()
        renameCollection(state, " RPGs  ")                               // the same name once trimmed: nothing happens
        assertNull(state.error.value)
        assertNull(state.notice.value)
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals(written, src.written.size)
        assertEquals(listOf("Racing", "RPGs"), state.screen.value.collectionNames())
        assertEquals("RPGs", state.highlightedCollection().name)
    }

    @Test fun rename_collection_cancels_with_b_or_menu() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.openCollectionsTab()
        val written = src.written.size
        for (cancel in listOf(NxButton.B, NxButton.MENU)) {
            choose(state, ContextKind.RENAME_COLLECTION)
            state.menuDraft("Other")
            state.onButton(cancel)
            assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
            assertFalse(state.textEntryOpen)
        }
        assertEquals(written, src.written.size)
        assertEquals(listOf("Racing", "RPGs"), state.screen.value.collectionNames())
    }

    @Test fun a_failed_collection_rename_reports_and_changes_nothing() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.openCollectionsTab()
        src.writable = false                                             // a read-only grant
        renameCollection(state, "Speed")
        assertEquals("Could not rename the collection", state.error.value)
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals(listOf("Racing", "RPGs"), state.screen.value.collectionNames())
    }

    @Test fun delete_collection_asks_then_removes_only_its_file_and_lands_on_the_next_row() = runTest {
        val src = CountingRomsSource(sourceWithCollections(broken = true))
        val data = FakeUserData(pins = listOf(Shortcut(mk, "Mario Kart DS")), recents = listOf(Recent(tetris)))
        val state = state(MemorySettings(ContentRef("Home")), src = src, data = data)
        state.load()
        assertEquals(listOf("Broken", "Racing", "RPGs"), state.openCollectionsTab())
        state.select(1)                                                  // Racing
        choose(state, ContextKind.DELETE_COLLECTION)
        assertEquals(MenuPrompt.DeleteCollection("Racing"), state.collectionsMenu().prompt)
        assertFalse(state.textEntryOpen)
        val mark = src.calls.size
        state.onButton(NxButton.A)                                       // Delete
        assertEquals(listOf("delete:Home/Collections/Racing.txt"), src.calls.drop(mark).filter { it.startsWith("delete:") || it.startsWith("rename:") || it.startsWith("write") })
        assertEquals(listOf("Broken", "RPGs"), state.screen.value.collectionNames())
        assertEquals("RPGs", state.highlightedCollection().name)         // the row after it
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals("Deleted Racing", state.notice.value)
        assertEquals(listOf(Shortcut(mk, "Mario Kart DS")), data.pins)   // other user data untouched
        assertEquals(listOf(Recent(tetris)), data.recents)
        choose(state, ContextKind.DELETE_COLLECTION); state.onButton(NxButton.A)   // RPGs, the last row
        assertEquals(listOf("Broken"), state.screen.value.collectionNames())
        assertEquals("Broken", state.highlightedCollection().name)       // the row before it
        assertTrue(listOf("GB", "GBA", "NDS").all { it in rowKinds(state) })   // the games stay in the library
    }

    @Test fun deleting_the_last_collection_drops_the_tab() = runTest {
        val src = sourceWithCollections().apply { delete("Home/Collections/Racing.txt") }
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        assertEquals(listOf("RPGs"), state.openCollectionsTab())
        choose(state, ContextKind.DELETE_COLLECTION); state.onButton(NxButton.A)
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertNull(s.menu)
        assertTrue(s.category != MenuCategory.COLLECTIONS)
        assertEquals("Deleted RPGs", state.notice.value)
        assertNull(state.error.value)
    }

    @Test fun delete_collection_cancels_with_b_and_a_failed_delete_reports() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.openCollectionsTab()
        choose(state, ContextKind.DELETE_COLLECTION)
        state.onButton(NxButton.B)
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals("", src.textAt("Home/Collections/Racing.txt"))
        src.writable = false
        choose(state, ContextKind.DELETE_COLLECTION); state.onButton(NxButton.A)
        assertEquals("Could not delete the collection", state.error.value)
        assertEquals(listOf("Racing", "RPGs"), state.screen.value.collectionNames())
    }
}

/** The Collections tab's rows with their names and counts (it opens that tab). */
private fun AppState.collectionRows(): List<MainRow> {
    openCollectionsTab()
    return assertIs<Screen.Systems>(screen.value).rows.map { (it as? MainRow.Collection)?.copy(previews = emptyList()) ?: it }
}
