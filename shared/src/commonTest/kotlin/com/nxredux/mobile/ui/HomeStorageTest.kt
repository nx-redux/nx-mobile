package com.nxredux.mobile.ui

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.settings.MemoryAppSettings
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.FakeAllFilesAccess
import com.nxredux.mobile.storage.FakeLocalFiles
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.HomeChoice
import com.nxredux.mobile.storage.HomeLocator
import com.nxredux.mobile.storage.LocalVolume
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings' Home folder: the storage choice, which moves nothing, and the notes that say where the saves are. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeStorageTest {
    private class MemorySettings(treeRef: ContentRef? = null) :
        MemoryAppSettings(treeRef, gameListStyle = MenuStyle.LIST)
    /** The platform's choice ([HomeChoice.effective]) on the settings now, over the folders [files] holds. */
    private class Homes(val settings: AppSettings, val access: FakeAllFilesAccess, val files: FakeLocalFiles, override val media: ContentRef) : HomeLocator {
        override fun current(): ContentRef? =
            HomeChoice.effective(settings.treeRef, access.granted(), { it == media || FileRefs.path(it) in files.dirs }, media)
    }

    private val phone = LocalVolume("Internal storage", "/storage/emulated/0", primary = true)
    private val card = LocalVolume("SD card", "/storage/1234-ABCD")
    private val media = FileRefs.of("/storage/emulated/0/Android/media/com.nxredux.mobile.dev")
    private val fileHome = FileRefs.of("/storage/emulated/0/NXRedux")
    private val cardHome = FileRefs.of("/storage/1234-ABCD/NXRedux")
    private val custom = FileRefs.of("/storage/emulated/0/Games")
    private val saf = ContentRef("content://com.android.externalstorage.documents/tree/primary%3ANXRedux")

    /** Every root holds one GB game in Roms. */
    private val source = FakeRomsSource(
        listOf(media.value, fileHome.value, cardHome.value, custom.value, saf.value).flatMap { r ->
            listOf(r to listOf("Roms"), "$r/Roms" to listOf("Game Boy (GB)"), "$r/Roms/Game Boy (GB)" to listOf("Tetris.gb"))
        }.toMap(),
    )

    private class Rig(val state: AppState, val settings: MemorySettings, val access: FakeAllFilesAccess, val files: FakeLocalFiles, val picker: RecordingPicker)

    private fun TestScope.rig(
        saved: ContentRef?, granted: Boolean = false, volumes: List<LocalVolume> = listOf(phone), dirs: List<ContentRef> = listOfNotNull(saved?.takeIf(FileRefs::isFile)),
    ): Rig {
        val settings = MemorySettings(saved)
        val access = FakeAllFilesAccess(declared = true, isGranted = granted)
        val picker = RecordingPicker()
        val files = FakeLocalFiles(volumes = volumes, dirs = dirs.map(FileRefs::path))
        val state = AppState(
            AppDeps(
                settings, source, NoopRunner, picker, compute = UnconfinedTestDispatcher(testScheduler), allFilesAccess = access,
                localFiles = files, homes = Homes(settings, access, files, media),
            ),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        return Rig(state, settings, access, files, picker)
    }

    /** A on Library's Home folder row. */
    private fun Rig.homeRow() {
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        state.pickHome()
    }

    @Test fun theSavesNoteNamesWhereTheSavesAre() = runTest {
        val r = rig(fileHome, granted = true)
        r.state.load()
        r.state.openSettings(SettingsSection.SAVES)
        assertEquals("Saves are in your home folder.", assertIs<Screen.Settings>(r.state.screen.value).banner)
    }

    // A picker home's files have no path, so its saves are kept in the app's media folder.
    @Test fun underAPickerHomeTheSavesNoteNamesTheMediaFolder() = runTest {
        val r = rig(saf)
        r.state.load()
        r.state.openSettings(SettingsSection.SAVES)
        assertEquals(
            "Saves are in Android/media/com.nxredux.mobile.dev/. Uninstalling the app removes them.",
            assertIs<Screen.Settings>(r.state.screen.value).banner,
        )
    }

    // Access off: no notice at each start; Library's All files row says where the games are and the two ways back to them.
    @Test fun accessOffIsSaidOnTheAllFilesRowNotAtEachStart() = runTest {
        val r = rig(fileHome)
        r.state.load()
        assertNull(r.state.notice.value)
        r.state.openSettings(SettingsSection.LIBRARY)
        val row = assertIs<Screen.Settings>(r.state.screen.value).rows.first { it.kind == SettingsKind.ALL_FILES }
        assertEquals(
            "Off: your home folder can't be read, so Android/media/com.nxredux.mobile.dev/ is used. " +
                "Turn it on again, or copy what is in /storage/emulated/0/NXRedux there.",
            row.note,
        )
    }

    // Without access no picker home is ever saved: the Home folder row asks for All files access instead.
    @Test fun withoutAccessTheHomeFolderRowAsksForAccess() = runTest {
        val r = rig(null)
        r.state.pickHome()
        assertEquals(0, r.picker.picks)
        assertEquals(1, r.access.opened)
    }

    // The home goes to another storage's NXRedux folder: made there, used from then on, and nothing is moved into it.
    @Test fun theHomeFolderRowOffersTheOtherStorageAndMakesItsFolder() = runTest {
        val r = rig(fileHome, granted = true, volumes = listOf(phone, card))
        r.homeRow()
        val choice = assertIs<Screen.HomeStorage>(r.state.screen.value)
        assertEquals(listOf("Use SD card"), homeStorageRows(choice))
        assertTrue("stay in /storage/emulated/0/NXRedux until you move them yourself" in r.state.homeStorageText(choice).second.last())
        r.state.onButton(NxButton.A)
        assertEquals(cardHome, r.settings.treeRef)
        assertTrue(FileRefs.path(cardHome) in r.files.dirs)
        val done = assertIs<Screen.HomeStorage>(r.state.screen.value)
        assertEquals(listOf("OK"), homeStorageRows(done))
        val (headline, lines) = r.state.homeStorageText(done)
        assertEquals("Home folder changed", headline)
        assertEquals("NX Redux now uses /storage/1234-ABCD/NXRedux.", lines.first())
        assertTrue("still in /storage/emulated/0/NXRedux" in lines.last(), lines.last())
        r.state.onButton(NxButton.A)
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(r.state.screen.value).section)
    }

    // A folder inside an extra ROM folder is refused before it is made: an extra is only ever read.
    @Test fun aStorageHeldByAnExtraFolderIsRefusedBeforeAnythingIsMade() = runTest {
        val r = rig(fileHome, granted = true, volumes = listOf(phone, card))
        r.settings.extraFolders = listOf(ExtraFolder("x", FileRefs.of("/storage/1234-ABCD")))
        r.homeRow()
        r.state.onButton(NxButton.A)
        assertTrue("overlaps" in r.state.error.value.orEmpty(), r.state.error.value.orEmpty())
        assertTrue(FileRefs.path(cardHome) !in r.files.dirs)
        assertEquals(fileHome, r.settings.treeRef)
    }

    // A folder used before shows its own games: the page does not tell the player to move the old ones over them.
    @Test fun aFolderUsedBeforeIsTakenAsItIs() = runTest {
        val r = rig(fileHome, granted = true, volumes = listOf(phone, card), dirs = listOf(fileHome, cardHome, FileRefs.child(cardHome, ".userdata")))
        r.homeRow()
        r.state.onButton(NxButton.A)
        val lines = r.state.homeStorageText(assertIs<Screen.HomeStorage>(r.state.screen.value)).second
        assertEquals("It was used before, so its own games and saves show now. What was in /storage/emulated/0/NXRedux is still there.", lines.last())
    }

    // A home no storage offers cannot be chosen again, and a picker home's saves are not beside its games: both are said.
    @Test fun leavingAHomeFromAnEarlierVersionSaysWhatItMeans() = runTest {
        val r = rig(custom, granted = true)
        r.homeRow()
        val text = r.state.homeStorageText(assertIs<Screen.HomeStorage>(r.state.screen.value)).second
        assertEquals("/storage/emulated/0/Games can't be chosen as the home again after this.", text.last())

        val picker = rig(saf, granted = true)
        picker.homeRow()
        val line = picker.state.homeStorageText(assertIs<Screen.HomeStorage>(picker.state.screen.value)).second[1]
        assertTrue("your saves and settings in Android/media/com.nxredux.mobile.dev/" in line, line)
    }

    // The media home to the phone's own folder on a phone with one storage: nowhere else to go from there.
    @Test fun afterAChangeThatLeavesNoOtherStorageTheRowOpensNothing() = runTest {
        val r = rig(null, granted = true)
        r.homeRow()
        r.state.onButton(NxButton.A)
        r.state.onButton(NxButton.A)
        val row = assertIs<Screen.Settings>(r.state.screen.value).rows.first { it.kind == SettingsKind.HOME }
        assertTrue(row.fixed)
    }

    @Test fun withNoOtherStorageTheHomeFolderRowOnlySaysSo() = runTest {
        val r = rig(fileHome, granted = true)
        r.homeRow()
        assertEquals(NO_OTHER_STORAGE, r.state.notice.value)
        assertIs<Screen.Settings>(r.state.screen.value)
        assertEquals(fileHome, r.settings.treeRef)
    }

    // With nowhere else to go the row shows no page behind it; with a card it does.
    @Test fun theHomeFolderRowOpensNothingWithNoOtherStorage() = runTest {
        fun Rig.row() = assertIs<Screen.Settings>(state.screen.value).rows.first { it.kind == SettingsKind.HOME }
        val one = rig(fileHome, granted = true)
        one.state.load(); one.state.openSettings(SettingsSection.LIBRARY)
        assertTrue(one.row().fixed)
        assertFalse(settingsTouchRow(one.row(), null).opens)
        val two = rig(fileHome, granted = true, volumes = listOf(phone, card))
        two.state.load(); two.state.openSettings(SettingsSection.LIBRARY)
        assertFalse(two.row().fixed)
        assertTrue(settingsTouchRow(two.row(), null).opens)
    }

    @Test fun bLeavesTheChoiceWithTheHomeAsItWas() = runTest {
        val r = rig(fileHome, granted = true, volumes = listOf(phone, card))
        r.homeRow()
        assertIs<Screen.HomeStorage>(r.state.screen.value)
        assertTrue(r.state.back())
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(r.state.screen.value).section)
        assertEquals(fileHome, r.settings.treeRef)
        assertTrue(FileRefs.path(cardHome) !in r.files.dirs)
    }

    // Access granted after a start without it: the games are in the media folder, and the phone's own folder is offered.
    @Test fun fromTheMediaHomeThePhonesFolderIsOffered() = runTest {
        val r = rig(null, granted = true)
        r.homeRow()
        val choice = assertIs<Screen.HomeStorage>(r.state.screen.value)
        assertEquals(listOf("Use Internal storage"), homeStorageRows(choice))
        r.state.onButton(NxButton.A)
        assertEquals(fileHome, r.settings.treeRef)
        val lines = r.state.homeStorageText(assertIs<Screen.HomeStorage>(r.state.screen.value)).second
        assertTrue("still in Android/media/com.nxredux.mobile.dev/" in lines.last(), lines.last())
    }

    // A home picked as any folder by an earlier version keeps working, and can only go to a storage's NXRedux folder.
    @Test fun aHomeInAnotherFolderIsOfferedEveryStorage() = runTest {
        val r = rig(custom, granted = true, volumes = listOf(phone, card))
        r.homeRow()
        assertEquals(listOf("Internal storage", "SD card"), homeStorageRows(assertIs<Screen.HomeStorage>(r.state.screen.value)))
    }

    @Test fun aFolderThatCannotBeMadeKeepsTheHome() = runTest {
        val r = rig(fileHome, granted = true, volumes = listOf(phone, card))
        r.files.mkdirFails = true
        r.homeRow()
        r.state.onButton(NxButton.A)
        assertEquals("Could not make an NXRedux folder on SD card.", r.state.error.value)
        assertEquals(fileHome, r.settings.treeRef)
        assertNull(assertIs<Screen.HomeStorage>(r.state.screen.value).made)
    }
}
