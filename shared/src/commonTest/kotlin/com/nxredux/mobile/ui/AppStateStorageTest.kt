package com.nxredux.mobile.ui

import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.LibraryIndexCodec
import com.nxredux.mobile.library.LibraryScanner
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.fits
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.Sources
import com.nxredux.mobile.storage.FakeAllFilesAccess
import com.nxredux.mobile.storage.FakeLocalFiles
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.LocalVolume
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CompletableDeferred

/** The home folder and extra ROM folders: picks, the file picker, cards that are out, and All files access. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateStorageTest : AppStateRig() {
    @Test fun adding_a_folder_from_settings_notices_its_unassigned_games() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        state.addExtra(ContentRef("sd/Loose"))
        assertEquals("2 games need a console: Library → Unassigned games.", state.notice.value)
    }

    @Test fun an_old_roms_pick_is_cleared_with_an_explanation() = runTest {
        val settings = MemorySettings(ContentRef("OldRoms"))
        val state = state(settings)
        state.load()
        assertIs<Screen.PickFolder>(state.screen.value)
        assertNull(settings.treeRef)
        assertTrue(state.error.value!!.contains("Pick its parent"))
    }

    @Test fun extras_add_with_overlap_check_and_list_in_settings() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val picker = RecordingPicker()
        val state = state(settings, picker = picker)
        state.load()
        state.addExtra(ContentRef("Home/Roms"))
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
        assertTrue(state.error.value!!.contains("overlaps"))
        state.dismissError()
        state.addExtra(ContentRef("sd/Loose"))
        assertEquals(1, settings.extraFolders.size)
        assertEquals("Loose-d116b9e3", settings.extraFolders[0].id)
        val systems = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(2, systems.systems.first { it.tag == "GBA" }.gameCount)   // Mario (home) + Kirby (loose)
        assertTrue(systems.systems.none { it.unassigned })                      // Unassigned lives in Settings -> Library
        state.openSettings(SettingsSection.LIBRARY)
        assertEquals(
            listOf(SettingsKind.RESCAN, SettingsKind.HOME, SettingsKind.EXTRA, SettingsKind.ADD_EXTRA, SettingsKind.SAVES, SettingsKind.UNASSIGNED),
            selectableKinds(state),
        )
        state.openSettings(SettingsSection.DEFAULT_EMULATORS)
        val d = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(List(10) { SettingsKind.DEFAULT_TAG }, d.rows.map { it.kind })
        // By console name; the Sega consoles have a choice (PicoDrive or Genesis Plus GX), games or not.
        assertEquals(listOf("gba", "segacd", "gg", "md", "sms", "sg1000", "ps", "sfc", "gb", "nds"), d.rows.map { it.consoleId })
        assertEquals("gpSP (GBA)", d.rows[0].secondary)
        state.cycleDefaultTag("gba")
        assertEquals(mapOf("gba" to "MGBA"), settings.defaultTags)
        assertEquals("mGBA (MGBA)", assertIs<Screen.Settings>(state.screen.value).rows[0].secondary)
        state.openSettings(SettingsSection.LIBRARY)
        assertEquals("ROM Folder: Loose", libraryRow(state, SettingsKind.EXTRA).label)
        state.select(rowIndex(state, SettingsKind.EXTRA)); state.openSelected()
        assertEquals(settings.extraFolders[0], assertIs<Screen.Settings>(state.screen.value).confirmRemove)
        state.onButton(NxButton.A)
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
        assertEquals(listOf(ContentRef("Home/Roms"), ContentRef("sd/Loose")), picker.forgotten)   // the refused pick's grant was released too
    }

    @Test fun a_home_pick_that_overlaps_an_extra_is_refused_and_its_grant_released() = runTest {
        val src = FakeRomsSource(dirs = mapOf(
            "sd" to listOf("Parent"),
            "sd/Parent" to listOf("Home", "Loose"),
            "sd/Parent/Home" to listOf("Roms"),
            "sd/Parent/Home/Roms" to listOf("Game Boy (GB)"),
            "sd/Parent/Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "sd/Parent/Loose" to listOf("Kirby.gba"),
        ))
        val settings = MemorySettings(ContentRef("sd/Parent/Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Parent/Loose"))) }
        val picker = RecordingPicker()
        val state = state(settings, src, picker)
        state.load()
        state.setHomePast(ContentRef("sd/Parent"))
        assertEquals("That folder overlaps Loose; remove that extra folder first", state.error.value)
        assertEquals(ContentRef("sd/Parent/Home"), settings.treeRef)
        assertEquals(listOf(ContentRef("sd/Parent")), picker.forgotten)
        assertTrue(src.written.none { it.startsWith("sd/Parent/Roms") || it == "sd/Parent/Bios" })   // no skeleton in the parent
    }

    @Test fun a_new_home_replaces_the_old_and_releases_its_grant() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to emptyList(), "Home2" to emptyList()))
        val settings = MemorySettings(ContentRef("Home"))
        val picker = RecordingPicker()
        val state = state(settings, src, picker)
        state.load()
        state.setHomePast(ContentRef("Home2"))
        assertNull(state.error.value)
        assertEquals(ContentRef("Home2"), settings.treeRef)
        assertEquals(listOf(ContentRef("Home")), picker.forgotten)
        assertIs<Screen.Systems>(state.screen.value)
        assertTrue("Home2/Roms" in src.written)
        state.setHomePast(ContentRef("Home2"))                // the same folder again keeps its grant
        assertEquals(listOf(ContentRef("Home")), picker.forgotten)
    }

    @Test fun a_revoked_extra_is_dropped_with_a_notice() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Gone"))) }
        val picker = RecordingPicker()
        val throwing = object : RomsSource by source {
            override suspend fun listChildren(dir: ContentRef): List<Entry> = if (dir.value == "sd/Gone") throw IllegalArgumentException("gone") else source.listChildren(dir)
        }
        val state = state(settings, throwing, picker)
        state.load()
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
        assertEquals(listOf(ContentRef("sd/Gone")), picker.forgotten)
        assertEquals("Lost access to Gone; add it again in Apps → NX Settings → Library", state.notice.value)
        state.onButton(NxButton.DOWN)
        assertNull(state.notice.value)
    }

    private fun gbaCount(st: AppState) = assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" }.gameCount

    @Test fun an_extra_on_an_unmounted_card_keeps_its_grant_and_its_games_return_once_it_is_back() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source)
        val picker = RecordingPicker()
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, picker, store = store)
        st.load()
        assertEquals(2, gbaCount(st))
        card.looseMounted = false
        st.rescan()
        assertEquals(listOf(loose), settings.extraFolders)                                       // kept, grant not released
        assertTrue(picker.forgotten.isEmpty())
        assertEquals("Loose is not available. Insert its storage, then use Rescan in Settings → Library.", st.notice.value)
        assertEquals(1, gbaCount(st))                                                            // its games are left out
        val saved = assertNotNull(LibraryIndexCodec.decode(store.text!!))
        assertEquals(listOf(loose.id), saved.offline)
        assertTrue(saved.fits(ContentRef("Home"), settings.extraFolders, settings.defaultTags))

        // A start while the card is still out shows the index as it is: no scan, no notice.
        val writes = store.writes
        val st2 = state(settings, card, picker, store = store)
        st2.load()
        assertEquals(writes, store.writes)
        assertEquals(1, gbaCount(st2))
        assertNull(st2.notice.value)

        // Back in: the next return to the library rescans by itself, with no re-pick.
        card.looseMounted = true
        st.load()
        assertEquals(writes + 1, store.writes)
        assertEquals(2, gbaCount(st))
        assertEquals(emptyList(), assertNotNull(LibraryIndexCodec.decode(store.text!!)).offline)
        assertTrue(picker.forgotten.isEmpty())
    }

    @Test fun a_stored_index_with_an_offline_extra_rescans_at_start_once_the_card_is_back() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val store = MemoryLibraryIndexStore()
        state(settings, card, store = store).load()
        assertEquals(listOf(loose.id), assertNotNull(LibraryIndexCodec.decode(store.text!!)).offline)
        card.looseMounted = true
        val st = state(settings, card, store = store)
        st.load()
        assertEquals(2, gbaCount(st))
        assertEquals(2, store.writes)
    }

    @Test fun coming_back_to_the_app_on_the_main_menu_rescans_once_an_offline_extra_is_mounted() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, store = store)
        st.load()
        st.dismissNotice()
        val writes = store.writes
        st.onForeground()                                                                        // still out: nothing
        assertEquals(writes, store.writes)
        card.looseMounted = true
        val gba = assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" }
        st.openSystem(gba)
        st.onForeground()                                                                        // in a list: left alone
        assertIs<Screen.Games>(st.screen.value)
        assertEquals(writes, store.writes)
        st.back()
        st.onForeground()
        assertEquals(writes + 1, store.writes)
        assertEquals(2, gbaCount(st))
    }

    @Test fun an_offline_extra_mounted_over_the_main_menu_rescans_at_once() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, store = store, allFiles = FakeAllFilesAccess(isGranted = true))
        st.load()
        val writes = store.writes
        st.onStorageMounted()                                                                    // another storage: nothing
        assertEquals(writes, store.writes)
        card.looseMounted = true
        st.onStorageMounted()
        assertEquals(writes + 1, store.writes)
        assertEquals(2, gbaCount(st))
    }

    @Test fun an_offline_extra_mounted_under_a_list_rescans_once_the_list_is_left() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, store = store, allFiles = FakeAllFilesAccess(isGranted = true))
        st.load()
        val writes = store.writes
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" })
        card.looseMounted = true
        st.onStorageMounted()
        assertIs<Screen.Games>(st.screen.value)
        assertEquals(writes, store.writes)
        st.back()
        assertEquals(writes + 1, store.writes)
        assertEquals(2, gbaCount(st))
    }

    @Test fun coming_back_to_the_app_once_the_home_is_mounted_runs_the_skipped_probe() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))
        val card = CardSource(source, homeMounted = false)
        val st = state(settings, card, store = store)
        st.load()
        st.dismissError()
        st.onForeground()
        assertTrue("Home/Bios" !in source.written)
        card.homeMounted = true
        st.onForeground()
        assertTrue("Home/Bios" in source.written)
        assertNull(st.error.value)
    }

    @Test fun an_extra_that_still_fails_on_its_second_mounted_scan_is_dropped() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val picker = RecordingPicker()
        val st = state(settings, card, picker)
        st.load()
        card.looseMounted = true
        card.looseLag = Int.MAX_VALUE                                                            // deleted while the card was out
        st.dismissNotice()
        st.onForeground()
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()
        assertEquals(listOf(loose), settings.extraFolders)                                       // first mounted failure: kept
        st.onForeground()
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()
        assertEquals(emptyList(), settings.extraFolders)                                         // second: dropped, grant released
        assertEquals(listOf(loose.ref), picker.forgotten)
        assertEquals("Lost access to Loose; add it again in Apps → NX Settings → Library", st.notice.value)
    }

    @Test fun a_return_and_a_load_during_the_lag_share_one_home_probe() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))
        val card = CardSource(source, homeMounted = false)
        val st = state(settings, card, store = store)
        st.load()
        st.dismissError()
        card.homeMounted = true
        card.homeLag = Int.MAX_VALUE
        st.onForeground()                                                                        // probe fails, waits to retry
        st.load()                                                                                // leaving Settings meanwhile: joins it
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()
        assertEquals(ContentRef("Home"), settings.treeRef)                                       // one probe, one grace: kept
        assertNotNull(store.text)
        assertEquals(0, store.deletes)
    }

    @Test fun a_first_scan_inside_the_lag_retries_before_dropping_the_home() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore()                                                    // no fitting index (say, after a version bump)
        val card = CardSource(source).apply { homeLag = 1 }
        val st = state(settings, card, store = store)
        st.load()
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertIs<Screen.Systems>(st.screen.value)
        assertNotNull(store.text)
        assertNull(st.error.value)
    }

    @Test fun an_extra_mounted_again_before_its_provider_root_is_back_is_kept_not_forgotten() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val picker = RecordingPicker()
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, picker, store = store)
        st.load()
        st.dismissNotice()
        card.looseMounted = true
        card.looseLag = Int.MAX_VALUE                                                            // mounted, the provider has no root yet
        st.onForeground()
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()
        assertEquals(listOf(loose), settings.extraFolders)
        assertTrue(picker.forgotten.isEmpty())
        assertEquals("Loose is not ready yet; use Rescan in Settings → Library in a moment.", st.notice.value)
        val saved = assertNotNull(LibraryIndexCodec.decode(store.text!!))
        assertEquals(listOf(loose.id), saved.offline)                                            // still recorded offline
        card.looseLag = 0
        st.onForeground()
        assertEquals(2, gbaCount(st))
        assertEquals(emptyList(), assertNotNull(LibraryIndexCodec.decode(store.text!!)).offline)
        assertTrue(picker.forgotten.isEmpty())
    }

    @Test fun a_home_mounted_again_before_its_provider_root_is_back_is_kept_once() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))
        val card = CardSource(source, homeMounted = false)
        val st = state(settings, card, store = store)
        st.load()
        st.dismissError()
        card.homeMounted = true
        card.homeLag = Int.MAX_VALUE
        st.onForeground()
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()
        assertEquals(ContentRef("Home"), settings.treeRef)                                       // not yet back: kept, index too
        assertNotNull(store.text)
        assertEquals(0, store.deletes)
        assertIs<Screen.Systems>(st.screen.value)
        assertNull(st.error.value)
        st.onForeground()                                                                        // mounted and still gone: dropped
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()
        assertNull(settings.treeRef)
        assertIs<Screen.PickFolder>(st.screen.value)
    }

    @Test fun a_home_whose_root_lags_at_start_is_probed_again_after_a_pause() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))
        val card = CardSource(source).apply { homeLag = 1 }
        val st = state(settings, card, store = store)
        st.load()
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertNull(st.error.value)
        assertTrue("Home/Bios" in source.written)                                               // the retry read it: skeleton ensured
    }

    @Test fun a_home_back_after_a_rescan_found_it_offline_gets_its_probe_on_return() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val card = CardSource(source)
        val st = state(settings, card)
        st.load()
        assertFalse(MenuCategory.COLLECTIONS in assertIs<Screen.Systems>(st.screen.value).tabs.map { it.category })
        card.homeMounted = false
        st.rescan()
        assertEquals("The home folder's storage is not available. Insert it, then use Rescan in Settings → Library.", st.error.value)
        st.dismissError()
        st.load()                                                                                // already said: not repeated
        assertNull(st.error.value)
        val dir = assertNotNull(source.createDirectory(ContentRef("Home"), "Collections"))      // added while the card was out
        source.writeText(dir.ref, "Faves.txt", "/Roms/Game Boy (GB)/Tetris.gb\n")
        card.homeMounted = true
        st.onForeground()
        assertTrue(MenuCategory.COLLECTIONS in assertIs<Screen.Systems>(st.screen.value).tabs.map { it.category })   // the skipped probe ran
        card.homeMounted = false
        st.load()
        assertEquals("The home folder's storage is not available. Insert it, then reopen the app.", st.error.value)   // back, then out again: said again
    }

    @Test fun an_offline_extra_and_a_dropped_one_in_the_same_scan_share_one_notice() = runTest {
        val gone = ExtraFolder("g1", ContentRef("sd/Gone"))
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(gone, loose) }
        val inner = CardSource(source, looseMounted = false)
        val card = object : RomsSource by inner {
            override suspend fun listChildren(dir: ContentRef): List<Entry> = if (dir.value == "sd/Gone") throw IllegalArgumentException("gone") else inner.listChildren(dir)
        }
        val st = state(settings, card)
        st.load()
        assertEquals("Lost access to Gone; add it again in Apps → NX Settings → Library. Loose is not available.", st.notice.value)
        assertEquals(listOf(loose), settings.extraFolders)
    }

    @Test fun a_second_return_while_the_first_check_runs_starts_no_second_scan_nor_one_on_a_new_screen() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, store = store)
        st.load()
        card.looseMounted = true
        val writes = store.writes
        card.hold = CompletableDeferred()
        st.onForeground()
        st.onForeground()
        card.hold!!.complete(Unit)
        assertEquals(writes + 1, store.writes)                                                   // one scan
        assertEquals(2, gbaCount(st))

        card.looseMounted = false
        st.rescan()                                                                              // offline again
        val writes2 = store.writes
        card.looseMounted = true
        card.hold = CompletableDeferred()
        st.onForeground()
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" })   // the user moves on meanwhile
        card.hold!!.complete(Unit)
        assertIs<Screen.Games>(st.screen.value)
        assertEquals(writes2, store.writes)
    }

    // The home is a storage's NXRedux folder and nothing else: the pick lists storages, never a folder picker.
    @Test fun with_all_files_access_the_home_pick_takes_a_storages_nxredux_folder() = runTest {
        val settings = MemorySettings().apply { allFilesAsked = true }
        val picker = RecordingPicker()
        val st = state(settings, fileSource(), picker = picker, allFiles = FakeAllFilesAccess(isGranted = true), localFiles = localFiles())
        st.load()
        assertEquals(listOf("Internal storage"), pickFolderRows(assertIs<Screen.PickFolder>(st.screen.value)))
        st.select(0); st.onButton(NxButton.A)
        assertEquals(0, picker.picks)                             // not Android's picker
        assertEquals(fileHome, settings.treeRef)
        assertIs<Screen.FolderSummary>(st.screen.value)           // setHome saw first setup: its next step (the home holds games)
    }

    private val phone = LocalVolume("Internal storage", "/storage/emulated/0", primary = true)
    private val card = LocalVolume("SD card", "/storage/1234-ABCD")

    @Test fun first_setup_with_only_the_phones_storage_takes_its_nxredux_folder_without_a_pick() = runTest {
        val settings = MemorySettings().apply { allFilesAsked = true; onboardingDone = null }
        val files = FakeLocalFiles(volumes = listOf(phone))
        val st = state(settings, FakeRomsSource(dirs = emptyMap()), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = files)
        st.load()
        st.getStarted()
        assertTrue("/storage/emulated/0/NXRedux" in files.dirs)                      // made
        assertEquals(FileRefs.of("/storage/emulated/0/NXRedux"), settings.treeRef)
        assertEquals(Screen.AddFirstExtra, st.screen.value)                         // an empty home: straight to the ROMs folder offer
        assertEquals("Your home folder is Internal storage/NXRedux.", st.setupNote())
        val (title, _) = st.setupChrome()
        assertTrue(title.startsWith("Setup · Step 1/"), title)                      // the skipped pick is not a step
        // B: the pick, with the storage; going on from it again never skips it.
        assertTrue(st.back())
        assertEquals(listOf("Internal storage"), pickFolderRows(assertIs<Screen.PickFolder>(st.screen.value)))
        assertTrue(st.back())
        st.getStarted()
        assertIs<Screen.PickFolder>(st.screen.value)
    }

    @Test fun first_setup_reuses_an_nxredux_folder_already_on_the_phone() = runTest {
        val settings = MemorySettings().apply { allFilesAsked = true; onboardingDone = null }
        val files = FakeLocalFiles(volumes = listOf(phone), dirs = listOf("/storage/emulated/0/NXRedux"))
        val st = state(settings, FakeRomsSource(dirs = emptyMap()), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = files)
        st.load()
        st.getStarted()
        assertEquals(FileRefs.of("/storage/emulated/0/NXRedux"), settings.treeRef)
    }

    @Test fun with_a_card_the_home_pick_offers_each_storage_and_makes_nxredux_on_the_chosen_one() = runTest {
        val settings = MemorySettings().apply { allFilesAsked = true; onboardingDone = null }
        val labelled = LocalVolume("Games", "/storage/1234-ABCD")                  // a card its owner named
        val files = FakeLocalFiles(volumes = listOf(phone, labelled))
        val st = state(settings, FakeRomsSource(dirs = emptyMap()), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = files)
        st.load()
        st.getStarted()
        val s = assertIs<Screen.PickFolder>(st.screen.value)
        assertEquals(listOf("Internal storage", "Games"), pickFolderRows(s))
        assertEquals(listOf(null, "SD card"), storageValues(s.volumes))
        assertEquals(listOf(null, null), storageValues(listOf(phone, card)))   // its name says it already
        st.select(1); st.onButton(NxButton.A)
        assertEquals(FileRefs.of("/storage/1234-ABCD/NXRedux"), settings.treeRef)
        assertEquals(Screen.AddFirstExtra, st.screen.value)
        assertNull(st.setupNote())                                                  // picked, not taken for the user
    }

    @Test fun a_storage_whose_nxredux_folder_cannot_be_made_keeps_the_pick_and_says_so() = runTest {
        val settings = MemorySettings().apply { allFilesAsked = true; onboardingDone = null }
        val files = FakeLocalFiles(volumes = listOf(phone)).apply { mkdirFails = true }
        val st = state(settings, FakeRomsSource(dirs = emptyMap()), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = files)
        st.load()
        st.getStarted()
        assertEquals(listOf("Internal storage"), pickFolderRows(assertIs<Screen.PickFolder>(st.screen.value)))
        assertEquals("Could not make an NXRedux folder on Internal storage.", st.error.value)
        assertNull(settings.treeRef)
    }

    @Test fun add_rom_folder_starts_beside_the_file_home_and_returns_to_library() = runTest {
        val settings = MemorySettings(fileHome)
        val st = state(settings, fileSource(), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = localFiles())
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.ADD_EXTRA }); st.openSelected()
        assertEquals("/storage/emulated/0", assertIs<Screen.FilePicker>(st.screen.value).dir)
        pickRow(st, "Loose"); pickRow(st, "Use Loose")
        assertEquals(FileRefs.of("/storage/emulated/0/Loose"), settings.extraFolders.single().ref)
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(st.screen.value).section)
    }

    @Test fun a_save_transfer_pick_comes_back_to_its_caller_and_the_screen_it_left() = runTest {
        val st = state(MemorySettings(fileHome), fileSource(), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = localFiles())
        st.load()
        val before = st.screen.value
        val got = ArrayList<ContentRef?>()
        st.pickFile(FilePickMode.Export("nx-mobile-saves.zip")) { got += it }
        assertEquals("/storage/emulated/0/NXRedux", assertIs<Screen.FilePicker>(st.screen.value).dir)   // the home itself
        st.onButton(NxButton.X)
        assertTrue(st.textEntryOpen)                              // New folder's field sees the d-pad first
        st.filePickerDraft("Exports"); st.onButton(NxButton.A)
        assertFalse(st.textEntryOpen)
        pickRow(st, "Save in Exports")
        assertEquals(listOf<ContentRef?>(FileRefs.of("/storage/emulated/0/NXRedux/Exports/nx-mobile-saves.zip")), got)
        assertSame(before, st.screen.value)
        st.pickFile(FilePickMode.ImportZip) { got += it }
        repeat(3) { st.onButton(NxButton.B) }                     // up, up to the volumes, cancel
        assertNull(got.last())
    }

    @Test fun without_access_the_pickers_are_androids_even_with_local_files() = runTest {
        val picker = RecordingPicker()
        val st = state(MemorySettings(ContentRef("Home")), picker = picker, allFiles = FakeAllFilesAccess(isGranted = false), localFiles = localFiles())
        st.load()
        st.pickHome(); st.pickExtra()
        assertEquals(1, picker.picks); assertEquals(1, picker.extraPicks)
    }

    @Test fun a_second_pick_while_the_picker_is_open_is_cancelled_and_leaves_the_first_alone() = runTest {
        val st = state(MemorySettings(fileHome), fileSource(), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = localFiles())
        st.load()
        val before = st.screen.value
        val first = ArrayList<ContentRef?>(); val second = ArrayList<ContentRef?>()
        st.pickFile(FilePickMode.ImportFolder) { first += it }
        val open = st.screen.value
        st.pickFile(FilePickMode.ImportZip) { second += it }
        assertEquals(listOf<ContentRef?>(null), second)
        assertSame(open, st.screen.value)
        pickRow(st, "Use NXRedux")
        assertEquals(listOf<ContentRef?>(fileHome), first)
        assertSame(before, st.screen.value)
    }

    @Test fun while_the_new_folder_prompt_is_open_the_list_and_the_screen_underneath_do_not_move() = runTest {
        val st = state(MemorySettings(fileHome), fileSource(), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = localFiles())
        st.load()
        st.pickFile(FilePickMode.ImportFolder) {}
        st.onButton(NxButton.X)
        val prompt = assertIs<Screen.FilePicker>(st.screen.value)
        val at = st.selection.value
        listOf(NxButton.DOWN, NxButton.UP, NxButton.X).forEach { st.onButton(it) }
        assertEquals(at, st.selection.value)
        assertEquals(prompt, st.screen.value)
        st.onButton(NxButton.B)                                   // cancels the prompt, not the picker
        assertNull(assertIs<Screen.FilePicker>(st.screen.value).prompt)
    }

    @Test fun while_the_replace_dialog_is_open_the_list_and_the_screen_underneath_do_not_move() = runTest {
        val files = FakeLocalFiles(dirs = listOf("/storage/emulated/0/NXRedux", "/storage/emulated/0/NXRedux/A"), files = listOf("/storage/emulated/0/NXRedux/saves.zip"))
        val st = state(MemorySettings(fileHome), fileSource(), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = files)
        st.load()
        val got = ArrayList<ContentRef?>()
        st.pickFile(FilePickMode.Export("saves.zip")) { got += it }
        pickRow(st, "Save in NXRedux")
        val replace = assertIs<Screen.FilePicker>(st.screen.value)
        assertNotNull(replace.replace)
        val at = st.selection.value
        listOf(NxButton.DOWN, NxButton.UP, NxButton.X).forEach { st.onButton(it) }
        assertEquals(at, st.selection.value)
        assertEquals(replace, st.screen.value)
        assertTrue(got.isEmpty())
        st.onButton(NxButton.A)
        assertEquals(listOf<ContentRef?>(FileRefs.of("/storage/emulated/0/NXRedux/saves.zip")), got)
    }

    private val accessOff = "All files access is off. Turn it on in Settings → Library → All files access."

    /** [src] as FileRomsSource reads it: file refs only while [access] is granted, offline (never gone) without it. */
    private class AccessSource(private val src: RomsSource, private val access: FakeAllFilesAccess) : RomsSource by src {
        private fun off(ref: ContentRef) = FileRefs.isFile(ref) && !access.isGranted
        override suspend fun listChildren(dir: ContentRef): List<Entry> = if (off(dir)) throw IllegalStateException("Permission denied") else src.listChildren(dir)
        override suspend fun child(dir: ContentRef, name: String): Entry? = if (off(dir)) null else src.child(dir, name)
        override suspend fun isOffline(tree: ContentRef): Boolean = off(tree)
    }

    /** Like [AccessSource], but a revoked file ref lists EMPTY instead of failing (File.listFiles() on shared storage may). */
    private class EmptyWhenOffSource(private val src: RomsSource, private val access: FakeAllFilesAccess) : RomsSource by src {
        private fun off(ref: ContentRef) = FileRefs.isFile(ref) && !access.isGranted
        override suspend fun listChildren(dir: ContentRef): List<Entry> = if (off(dir)) emptyList() else src.listChildren(dir)
        override suspend fun child(dir: ContentRef, name: String): Entry? = if (off(dir)) null else src.child(dir, name)
        override suspend fun isOffline(tree: ContentRef): Boolean = off(tree)
    }

    @Test fun with_all_files_access_a_saf_home_and_extra_become_file_refs_keeping_ids_and_grants() = runTest {
        val src = fileSource()
        val looseSaf = ContentRef("${tree}primary%3ALoose")
        val download = ContentRef("content://com.android.providers.downloads.documents/tree/raw%3A%2Fx")
        val loose = ExtraFolder(Sources.idFor(src.displayName(looseSaf), looseSaf), looseSaf)
        val other = ExtraFolder(Sources.idFor(src.displayName(download), download), download)
        val settings = MemorySettings(ContentRef("${tree}primary%3ANXRedux")).apply { extraFolders = listOf(loose, other); allFilesAsked = true }
        val picker = RecordingPicker()
        val files = FakeLocalFiles(dirs = listOf("/storage/emulated/0/NXRedux", "/storage/emulated/0/Loose"))
        val st = state(settings, src, picker = picker, allFiles = FakeAllFilesAccess(isGranted = true), localFiles = files)
        st.load()
        assertEquals(fileHome, settings.treeRef)
        assertEquals(listOf(loose.copy(ref = FileRefs.of("/storage/emulated/0/Loose")), other), settings.extraFolders)   // ids kept; Downloads has no path
        assertTrue(picker.forgotten.isEmpty())                                                                          // the SAF grants are kept
        assertTrue(assertIs<Screen.Systems>(st.screen.value).systems.any { it.tag == "GB" })
        st.load()                                                                                                      // a later start: the id stays
        assertEquals(loose.id, settings.extraFolders.first().id)
    }

    @Test fun without_access_nothing_converts() = runTest {
        val settings = MemorySettings(ContentRef("${tree}primary%3ANXRedux"))
        val files = FakeLocalFiles(dirs = listOf("/storage/emulated/0/NXRedux"))
        val st = state(settings, FakeRomsSource(dirs = emptyMap()), allFiles = FakeAllFilesAccess(isGranted = false), localFiles = files)
        st.load()
        assertEquals(ContentRef("${tree}primary%3ANXRedux"), settings.treeRef)
    }

    @Test fun a_grant_on_resume_converts_and_reloads_the_main_menu() = runTest {
        val saf = ContentRef("${tree}primary%3ANXRedux")
        val src = fileSource(mapOf(
            saf.value to listOf("Roms"),
            "${saf.value}/Roms" to listOf("Game Boy Advance (GBA)"),
            "${saf.value}/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
        ))
        val access = FakeAllFilesAccess(isGranted = false)
        val settings = MemorySettings(saf)
        val st = state(settings, src, allFiles = access, localFiles = FakeLocalFiles(dirs = listOf("/storage/emulated/0/NXRedux")))
        st.load()
        assertTrue(assertIs<Screen.Systems>(st.screen.value).systems.any { it.tag == "GBA" })   // read through SAF
        access.isGranted = true
        st.onAllFilesAccessChanged()
        assertEquals(fileHome, settings.treeRef)
        val systems = assertIs<Screen.Systems>(st.screen.value).systems
        assertTrue(systems.any { it.tag == "GB" }); assertTrue(systems.none { it.tag == "GBA" })   // rescanned from the file home
    }

    @Test fun with_access_revoked_a_file_home_shows_its_index_and_the_access_message_and_is_back_on_a_grant() = runTest {
        val access = FakeAllFilesAccess(isGranted = true)
        val src = AccessSource(fileSource(), access)
        val settings = MemorySettings(fileHome).apply { allFilesAsked = true }
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings, src)))
        access.isGranted = false
        val st = state(settings, src, store = store, allFiles = access)
        st.load()
        assertTrue(assertIs<Screen.Systems>(st.screen.value).systems.any { it.tag == "GB" })      // the index, as for an unmounted card
        assertEquals(accessOff, st.error.value)
        assertEquals(fileHome, settings.treeRef)
        assertEquals(0, store.deletes)
        st.dismissError()
        access.isGranted = true
        st.load()                                                                                  // back to the library with access on
        assertNull(st.error.value)
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals("/storage/emulated/0/NXRedux", libraryRow(st, SettingsKind.HOME).secondary)   // its path
    }

    @Test fun with_access_revoked_and_no_index_the_home_pick_says_so_and_keeps_the_home() = runTest {
        val access = FakeAllFilesAccess(isGranted = false)
        val settings = MemorySettings(fileHome).apply { allFilesAsked = true }
        val st = state(settings, AccessSource(fileSource(), access), allFiles = access)
        st.load()
        assertIs<Screen.PickFolder>(st.screen.value)
        assertEquals(accessOff, st.error.value)
        assertEquals(fileHome, settings.treeRef)
    }

    @Test fun with_access_revoked_a_file_extra_is_skipped_as_offline_and_kept() = runTest {
        val access = FakeAllFilesAccess(isGranted = false)
        val looseRef = FileRefs.of("/storage/emulated/0/Loose")
        val loose = ExtraFolder(Sources.idFor("Loose", looseRef), looseRef)
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val picker = RecordingPicker()
        val st = state(settings, AccessSource(source, access), picker = picker, allFiles = access)
        st.load()
        assertIs<Screen.Systems>(st.screen.value)
        assertEquals(listOf(loose), settings.extraFolders)
        assertTrue(picker.forgotten.isEmpty())
        assertNull(st.notice.value)   // no notice: Library says it
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals("All files access off", libraryRow(st, SettingsKind.EXTRA).secondary)
        assertTrue(libraryRow(st, SettingsKind.EXTRA).warning)
        assertEquals("Off: some ROM folders can't be read", libraryRow(st, SettingsKind.ALL_FILES).note)
        assertTrue(libraryRow(st, SettingsKind.ALL_FILES).warning)
    }

    @Test fun an_offline_file_extra_with_access_granted_keeps_the_unmounted_card_wording() = runTest {
        val access = FakeAllFilesAccess(isGranted = true)
        val looseRef = FileRefs.of("/storage/emulated/0/Loose")
        val loose = ExtraFolder(Sources.idFor("Loose", looseRef), looseRef)
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val cardOut = object : RomsSource by source {
            override suspend fun isOffline(tree: ContentRef): Boolean = FileRefs.isFile(tree)
        }
        val st = state(settings, cardOut, allFiles = access)
        st.load()
        assertEquals("Loose is not available. Insert its storage, then use Rescan in Settings → Library.", st.notice.value)
    }

    @Test fun with_access_revoked_an_empty_listing_of_the_file_home_never_clears_the_home_or_the_index() = runTest {
        val access = FakeAllFilesAccess(isGranted = true)
        val full = fileSource()
        val looseRef = FileRefs.of("/storage/emulated/0/Loose")
        val loose = ExtraFolder(Sources.idFor("Loose", looseRef), looseRef)
        val settings = MemorySettings(fileHome).apply { extraFolders = listOf(loose); allFilesAsked = true }
        val picker = RecordingPicker()
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings, full)))
        val stored = store.text
        access.isGranted = false
        val st = state(settings, EmptyWhenOffSource(full, access), picker = picker, store = store, allFiles = access)
        st.load()                                                                                  // a start from the index
        assertTrue(assertIs<Screen.Systems>(st.screen.value).systems.any { it.tag == "GB" })
        assertEquals(accessOff, st.error.value)
        st.dismissError()
        st.rescan()                                                                                // a scan that would read the empty listing
        assertTrue(assertIs<Screen.Systems>(st.screen.value).systems.any { it.tag == "GB" })
        assertEquals(accessOff, st.error.value)
        assertEquals(fileHome, settings.treeRef)
        assertEquals(listOf(loose), settings.extraFolders)
        assertTrue(picker.forgotten.isEmpty())
        assertEquals(0, store.deletes)
        assertEquals(stored, store.text)                                                           // the library cache is not overwritten
    }

    @Test fun with_access_revoked_a_file_extra_that_lists_empty_stays_offline_and_comes_back_with_its_games_on_a_regrant() = runTest {
        val access = FakeAllFilesAccess(isGranted = true)
        val base = FakeRomsSource(dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to emptyList(),
            "file:///storage/emulated/0/Loose" to listOf("Kirby.gba"),
        ))
        val looseRef = FileRefs.of("/storage/emulated/0/Loose")
        val loose = ExtraFolder(Sources.idFor("Loose", looseRef), looseRef)
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val before = scannedIndex(settings, base)
        assertTrue(before.systems.any { s -> s.games.isNotEmpty() })
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(before))
        access.isGranted = false
        val st = state(settings, EmptyWhenOffSource(base, access), store = store, allFiles = access)
        st.load()
        st.rescan()
        val after = LibraryIndexCodec.decode(store.text!!)!!
        assertEquals(listOf(loose.id), after.offline)
        assertEquals(listOf(loose), settings.extraFolders)
        access.isGranted = true   // a re-grant: the offline record sends the next load to a scan, so the games are back with no manual Rescan
        st.load()
        assertEquals(before.systems.sumOf { it.games.size }, LibraryIndexCodec.decode(store.text!!)!!.systems.sumOf { it.games.size })
    }

    @Test fun with_access_revoked_and_no_index_an_empty_listing_keeps_the_home_and_stores_nothing() = runTest {
        val access = FakeAllFilesAccess(isGranted = false)
        val settings = MemorySettings(fileHome).apply { allFilesAsked = true }
        val store = MemoryLibraryIndexStore()
        val st = state(settings, EmptyWhenOffSource(fileSource(), access), store = store, allFiles = access)
        st.load()
        assertIs<Screen.PickFolder>(st.screen.value)
        assertEquals(accessOff, st.error.value)
        assertEquals(fileHome, settings.treeRef)
        assertEquals(0, store.writes)
        assertEquals(0, store.deletes)
    }

    @Test fun library_shows_all_files_access_after_add_rom_folder_where_declared() = runTest {
        val access = FakeAllFilesAccess(declared = true, isGranted = false)
        val st = state(MemorySettings(ContentRef("Home")), allFiles = access)
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals(listOf(SettingsKind.RESCAN, SettingsKind.HOME, SettingsKind.ADD_EXTRA, SettingsKind.ALL_FILES, SettingsKind.SAVES), assertIs<Screen.Settings>(st.screen.value).rows.map { it.kind })
        assertEquals(SettingsRow(SettingsKind.ALL_FILES, "All files access", "Off"), libraryRow(st, SettingsKind.ALL_FILES))
        st.select(rowIndex(st, SettingsKind.ALL_FILES)); st.openSelected()
        assertEquals(1, access.opened)
        access.isGranted = true
        st.onAllFilesAccessChanged()                        // the resume after Android's page
        assertEquals("On", libraryRow(st, SettingsKind.ALL_FILES).secondary)
        val plain = state(MemorySettings(ContentRef("Home")), allFiles = FakeAllFilesAccess(declared = false))
        plain.load()
        plain.openSettings(SettingsSection.LIBRARY)
        assertTrue(assertIs<Screen.Settings>(plain.screen.value).rows.none { it.kind == SettingsKind.ALL_FILES })
    }

    @Test fun library_marks_an_extra_on_an_unmounted_card_until_it_is_back() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val st = state(settings, card)
        st.load()
        st.dismissNotice()
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals(SettingsRow(SettingsKind.EXTRA, "ROM Folder: Loose", "Not available", extra = loose, warning = true), libraryRow(st, SettingsKind.EXTRA))
        card.looseMounted = true
        st.load()                                                                                // Back: the card is found, rescanned in
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals(SettingsRow(SettingsKind.EXTRA, "ROM Folder: Loose", "ROM folder", extra = loose), libraryRow(st, SettingsKind.EXTRA))
    }

    @Test fun library_says_an_extra_mounted_but_not_listing_yet_is_not_ready_yet() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val st = state(settings, card)
        st.load()
        card.looseMounted = true
        card.looseLag = Int.MAX_VALUE
        st.dismissNotice()
        st.onForeground()
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals("Not ready yet", libraryRow(st, SettingsKind.EXTRA).secondary)
    }

    @Test fun a_stored_not_ready_yet_extra_reads_as_not_available_after_a_restart() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, store = store)
        st.load()
        card.looseMounted = true
        card.looseLag = Int.MAX_VALUE
        st.dismissNotice()
        st.onForeground()
        advanceTimeBy(LibraryScanner.REMOUNT_RETRY_MILLIS + 1); runCurrent()
        assertEquals(listOf(loose.id), assertNotNull(LibraryIndexCodec.decode(store.text!!)).lateMount)
        card.looseMounted = false                                                                // pulled; the app restarts
        card.looseLag = 0
        val st2 = state(settings, card, store = store)
        st2.load()                                                                               // from the stored index, no scan
        st2.openSettings(SettingsSection.LIBRARY)
        assertEquals("Not available", libraryRow(st2, SettingsKind.EXTRA).secondary)
    }

    @Test fun rescanning_from_library_updates_an_extra_row_that_went_offline() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source)
        val st = state(settings, card)
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals("ROM folder", libraryRow(st, SettingsKind.EXTRA).secondary)
        card.looseMounted = false
        openLibraryOn(st, SettingsKind.RESCAN)
        st.onButton(NxButton.A)                                                                  // the counts row: rescan
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals("Not available", libraryRow(st, SettingsKind.EXTRA).secondary)
    }

    @Test fun an_offline_extra_can_still_be_removed_from_library() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val picker = RecordingPicker()
        val st = state(settings, CardSource(source, looseMounted = false), picker)
        st.load()
        st.dismissNotice()
        st.openSettings(SettingsSection.LIBRARY)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.EXTRA })
        st.onButton(NxButton.A)                                                                  // confirm prompt
        assertEquals(loose, assertIs<Screen.Settings>(st.screen.value).confirmRemove)
        st.onButton(NxButton.A)                                                                  // remove
        assertEquals(emptyList(), settings.extraFolders)
        assertEquals(listOf(loose.ref), picker.forgotten)
        assertTrue(assertIs<Screen.Settings>(st.screen.value).rows.none { it.kind == SettingsKind.EXTRA })
    }

    @Test fun library_marks_a_home_known_offline_until_it_reads_again() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))
        val card = CardSource(source, homeMounted = false)
        val st = state(settings, card, store = store)
        st.load()
        st.dismissError()
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals(SettingsRow(SettingsKind.HOME, "Home folder", "Not available", warning = true), libraryRow(st, SettingsKind.HOME))
        card.homeMounted = true
        st.onButton(NxButton.B)                                                                  // Back from Library: load, the probe reads it
        assertIs<Screen.SettingsMenu>(st.screen.value)
        st.openSettings(SettingsSection.LIBRARY)
        assertEquals(SettingsRow(SettingsKind.HOME, "Home folder", "Home"), libraryRow(st, SettingsKind.HOME))
    }

    @Test fun a_start_with_the_home_on_an_unmounted_card_keeps_the_home_and_shows_the_index() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))
        val card = CardSource(source, homeMounted = false)
        val st = state(settings, card, store = store)
        st.load()
        assertEquals(1, gbaCount(st))                                                            // Mario.gba, from the index
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertNotNull(store.text)
        assertEquals(0, store.deletes)
        assertEquals("The home folder's storage is not available. Insert it, then reopen the app.", st.error.value)
        st.dismissError()
        st.load()                                                                                // a return to the library: said once
        assertNull(st.error.value)
        card.homeMounted = true
        st.load()
        assertNull(st.error.value)
        assertTrue("Home/Bios" in source.written)                                               // the skeleton, now it is readable
    }

    @Test fun a_rescan_with_the_home_on_an_unmounted_card_keeps_the_library_as_it_was() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val card = CardSource(source)
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, store = store)
        st.load()
        val before = store.text
        card.homeMounted = false
        st.rescan()
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertEquals(before, store.text)
        assertEquals(0, store.deletes)
        assertEquals(1, gbaCount(st))
        assertEquals("The home folder's storage is not available. Insert it, then use Rescan in Settings → Library.", st.error.value)
    }

    @Test fun a_first_scan_with_the_home_on_an_unmounted_card_keeps_the_home_for_the_next_start() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore()
        val st = state(settings, CardSource(source, homeMounted = false), store = store)
        st.load()
        assertIs<Screen.PickFolder>(st.screen.value)
        assertEquals(ContentRef("Home"), settings.treeRef)
        assertEquals("The home folder's storage is not available. Insert it, then reopen the app.", st.error.value)
    }

    @Test fun a_re_added_extra_gets_the_same_id() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val st = state(settings)
        st.addExtra(ContentRef("sd/Loose"))
        val first = settings.extraFolders.single()
        st.removeExtra(first)
        st.addExtra(ContentRef("sd/Loose"))
        assertEquals(first, settings.extraFolders.single())
    }

    @Test fun a_colliding_id_gets_a_suffix() = runTest {
        // Another folder already holds the id sd/Loose would get (a hash collision): no load() first, so nothing migrates it.
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("Loose-d116b9e3", ContentRef("sd/Other"))) }
        state(settings).addExtra(ContentRef("sd/Loose"))
        assertEquals(listOf("Loose-d116b9e3", "Loose-d116b9e3-2"), settings.extraFolders.map { it.id })
    }

    @Test fun re_adding_an_existing_extra_says_it_is_already_added_and_keeps_the_grant() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val picker = RecordingPicker()
        val st = state(settings, picker = picker)
        st.load()
        st.addExtra(ContentRef("sd/Loose"))
        val before = settings.extraFolders
        st.addExtra(ContentRef("sd/Loose"))
        assertEquals("That folder is already added.", st.error.value)
        assertEquals(before, settings.extraFolders)
        assertFalse(ContentRef("sd/Loose") in picker.forgotten)
        st.dismissError()
        st.addExtra(ContentRef("sd"))                                                             // a parent of the extra still nests
        assertEquals("That folder overlaps Loose; files would list twice.", st.error.value)
        assertEquals(before, settings.extraFolders)
    }

    @Test fun adding_the_home_as_an_extra_says_it_is_the_home_and_keeps_the_grant() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val picker = RecordingPicker()
        val st = state(settings, picker = picker)
        st.load()
        st.addExtra(ContentRef("Home"))
        assertEquals("That folder is your home folder.", st.error.value)
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
        assertFalse(ContentRef("Home") in picker.forgotten)
    }

    @Test fun a_home_repick_from_library_returns_to_library() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to emptyList(), "Home2" to emptyList()))
        val state = state(MemorySettings(ContentRef("Home")), src)
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        state.onButton(NxButton.DOWN)                                   // past the counts row
        state.onButton(NxButton.A)                                      // Home folder: the platform picker opens
        state.setHomePast(ContentRef("Home2"))
        val s = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LIBRARY, s.section)
        assertEquals(SettingsRow(SettingsKind.HOME, "Home folder", "Home2"), s.rows[1])
        assertEquals(1, state.selection.value.index)
    }

    @Test fun adding_an_extra_from_library_returns_to_library_with_its_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        state.select(rowIndex(state, SettingsKind.ADD_EXTRA)); state.onButton(NxButton.A)   // Add ROM folder
        state.addExtra(ContentRef("sd/Loose"))
        val s = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LIBRARY, s.section)
        assertEquals(SettingsRow(SettingsKind.EXTRA, "ROM Folder: Loose", "ROM folder", extra = settings.extraFolders.single()), s.rows[2])   // right under the home
        assertEquals(3, state.selection.value.index)                    // still on Add ROM folder, now below Loose
        assertEquals("6 games", gamesLine(state))                       // counted after the rescan
        state.addExtra(ContentRef("Home/Roms"))                         // an overlap is refused and stays on Library
        assertTrue(state.error.value!!.contains("overlaps"))
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(state.screen.value).section)
    }
}
