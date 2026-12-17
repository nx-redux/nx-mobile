package com.nxredux.mobile.ui

import com.nxredux.mobile.launcher.PhoneShortcut
import com.nxredux.mobile.launcher.PhoneShortcuts
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.EmulatorRunner
import com.nxredux.mobile.runner.GameSession
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.SaveFormat
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.StateFormat
import com.nxredux.mobile.storage.UserDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Add home screen icon in the game menus. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStatePhoneShortcutTest {
    private class MemorySettings(treeRef: ContentRef? = null, onboarded: Boolean = true) : FakeAppSettings(
        treeRef, menuStyles = MenuCategory.entries.associateWith { MenuStyle.LIST }, gameListStyle = MenuStyle.LIST,
    ) {
        override var debugLog = false
        override var secondScreen = true
        override var pauseWhenUnfocused = true
        override var bottomScreen = com.nxredux.mobile.runner.BottomScreen.AUTO
        override var saveFormat = SaveFormat.DEFAULT
        override var stateFormat = StateFormat.DEFAULT
        override var useExtractedFileName = false
        override var allFilesAsked = false
        override var onboardingDone: Boolean? = onboarded
        override var onboardingStep: String? = null
        override var switcherLayout = com.nxredux.mobile.settings.SwitcherLayout.DEFAULT
    }
    private class RecordingRunner : EmulatorRunner {
        val launched = ArrayList<GameSession>()
        var gate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        override suspend fun launch(session: GameSession, recent: Recent) { launched += session; gate?.await() }
    }
    private class FakeUserData(var recents: List<Recent> = emptyList()) : UserDataStore {
        var resume = ResumeInfo.NONE
        override suspend fun readRecents() = recents
        override suspend fun writeRecents(list: List<Recent>) { recents = list }
        override suspend fun readPins() = emptyList<Shortcut>()
        override suspend fun writePins(list: List<Shortcut>) = true
        override suspend fun readHidden() = emptyList<String>()
        override suspend fun writeHidden(list: List<String>) = true
        override suspend fun resumeInfo(tag: String, fileName: String) = resume
    }
    class FakePhone(var can: Boolean = true, var pinOk: Boolean = true) : PhoneShortcuts {
        val pinned = ArrayList<PhoneShortcut>()
        var recents: List<PhoneShortcut>? = null
        var pinnedOnLauncher: List<String> = emptyList()
        var missing: Pair<List<String>, List<String>>? = null
        /** Set: [setRecents] suspends until it completes (icons being read). */
        var recentsGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        override fun canPin() = can
        override suspend fun pin(game: PhoneShortcut): Boolean { pinned += game; return pinOk }
        override suspend fun setRecents(games: List<PhoneShortcut>) { recentsGate?.await(); recents = games }
        override suspend fun pinnedPaths() = pinnedOnLauncher
        override suspend fun setMissing(missing: List<String>, present: List<String>) { this.missing = missing to present }
    }

    private val tetris = "/Roms/Game Boy (GB)/Tetris.gb"
    private val source = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", "Alpha.gb"),
        ),
    )

    private class Rig(val settings: MemorySettings, val state: AppState, val runner: RecordingRunner, val data: FakeUserData, val phone: FakePhone?, val recorder: com.nxredux.mobile.storage.RecentsRecorder)

    private fun TestScope.rig(phone: FakePhone? = FakePhone(), load: Boolean = true, onboarded: Boolean = true, tree: ContentRef? = ContentRef("Home")): Rig {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(tetris)))
        val settings = MemorySettings(tree, onboarded)
        val recorder = com.nxredux.mobile.storage.RecentsRecorder(data, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        val deps = AppDeps(settings, source, runner, NoopFolderPicker, data, phoneShortcuts = phone, recents = recorder,
            now = { testScheduler.currentTime }, compute = UnconfinedTestDispatcher(testScheduler))
        val state = AppState(deps, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        if (load) { state.load(); advanceUntilIdle() }
        return Rig(settings, state, runner, data, phone, recorder)
    }

    private fun AppState.openTetrisList() {
        val s = assertIs<Screen.Systems>(screen.value)
        openSystem(s.tabs.flatMap { it.rows }.filterIsInstance<MainRow.System>().first { it.system.tag == "GB" }.system)
    }

    private fun AppState.tetrisRow(): Int = assertIs<Screen.Games>(screen.value).entries.indexOfFirst { it.game.fileName == "Tetris.gb" }

    private fun AppState.menuKinds(): List<ContextKind> = screen.value.contextMenu?.items.orEmpty().map { it.kind }

    private fun TestScope.pick(state: AppState, kind: ContextKind) {
        val i = state.menuKinds().indexOf(kind)
        assertTrue(i >= 0, "no $kind in ${state.menuKinds()}")
        state.menuSelect(i); state.menuOpen(); runCurrent()   // not past the notice's own timeout
    }

    @Test fun menuOffersPhoneItemWhenPlatformCanPin() = runTest {
        val r = rig()
        r.state.openTetrisList(); advanceUntilIdle()
        r.state.openContextMenu(r.state.tetrisRow()); advanceUntilIdle()
        assertTrue(ContextKind.ADD_TO_PHONE in r.state.menuKinds())
    }

    @Test fun noPhoneItemWhenLauncherCannotPin() = runTest {
        val r = rig(FakePhone(can = false))
        r.state.openTetrisList(); advanceUntilIdle()
        r.state.openContextMenu(r.state.tetrisRow()); advanceUntilIdle()
        assertFalse(ContextKind.ADD_TO_PHONE in r.state.menuKinds())
    }

    @Test fun noPhoneItemWithoutPlatform() = runTest {
        val r = rig(phone = null)
        r.state.openTetrisList(); advanceUntilIdle()
        r.state.openContextMenu(r.state.tetrisRow()); advanceUntilIdle()
        assertFalse(ContextKind.ADD_TO_PHONE in r.state.menuKinds())
    }

    @Test fun homeContinueCardOffersPhoneItem() = runTest {
        val r = rig()
        val s = assertIs<Screen.Systems>(r.state.screen.value)
        val at = s.rows.indexOfFirst { it is MainRow.Continue }
        assertTrue(at >= 0, "no Continue row in ${s.rows}")
        r.state.openContextMenu(at); advanceUntilIdle()
        assertTrue(ContextKind.ADD_TO_PHONE in r.state.menuKinds())
    }

    @Test fun pickingPhoneItemPinsWithPathNameArt() = runTest {
        val r = rig()
        r.state.openTetrisList(); advanceUntilIdle()
        r.state.openContextMenu(r.state.tetrisRow()); advanceUntilIdle()
        pick(r.state, ContextKind.ADD_TO_PHONE)
        val pinned = r.phone!!.pinned.single()
        assertEquals(tetris, pinned.path)
        assertEquals("Tetris", pinned.name)
        assertNull(r.state.screen.value.contextMenu)
        assertNull(r.state.notice.value)
    }

    @Test fun pinFailureShowsNotice() = runTest {
        val r = rig(FakePhone(pinOk = false))
        r.state.openTetrisList(); advanceUntilIdle()
        r.state.openContextMenu(r.state.tetrisRow()); advanceUntilIdle()
        pick(r.state, ContextKind.ADD_TO_PHONE)
        assertEquals("Could not add the shortcut", r.state.notice.value)
    }

    @Test fun shortcutLaunchesLikeA() = runTest {
        val r = rig()
        r.data.resume = ResumeInfo(slot = 3)
        r.state.launchFromShortcut(tetris); advanceUntilIdle()
        val session = r.runner.launched.single()
        assertEquals("Tetris.gb", session.fileName)
        assertTrue(session.fromShortcut)
        assertEquals(3, session.resumeSlot)
    }

    @Test fun pendingShortcutWaitsForLibrary() = runTest {
        val r = rig(load = false)
        r.state.launchFromShortcut(tetris); advanceUntilIdle()
        assertTrue(r.runner.launched.isEmpty())
        assertNull(r.state.error.value)
        r.state.load(); advanceUntilIdle()
        assertTrue(r.runner.launched.single().fromShortcut)
    }

    @Test fun shortcutDuringOnboardingIsDropped() = runTest {
        val r = rig(load = false, onboarded = false)
        r.state.launchFromShortcut(tetris)
        r.state.load(); advanceUntilIdle()
        assertTrue(r.runner.launched.isEmpty())
    }

    @Test fun missingGameShowsLaunchError() = runTest {
        val r = rig()
        r.state.launchFromShortcut("/Roms/Game Boy (GB)/Nope.gb"); advanceUntilIdle()
        assertTrue(r.runner.launched.isEmpty())
        assertEquals("Could not find Nope.gb. If it was moved or deleted, use Rescan in Settings → Library.", r.state.error.value)
    }

    @Test fun refusedShortcutLaunchDoesNotMarkLaterLaunch() = runTest {
        val r = rig()
        r.state.launchFromShortcut("/Roms/Game Boy (GB)/Nope.gb"); advanceUntilIdle()
        r.state.dismissError()   // the player reads the problem and goes on
        r.state.openTetrisList(); advanceUntilIdle()
        r.state.onButton(com.nxredux.mobile.ui.nx.NxButton.A); advanceUntilIdle()
        assertFalse(r.runner.launched.single().fromShortcut)
    }

    @Test fun secondShortcutWhileInFlightIsIgnored() = runTest {
        val r = rig()
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>().also { r.runner.gate = it }
        r.state.launchFromShortcut(tetris); advanceUntilIdle()
        r.state.launchFromShortcut(tetris); advanceUntilIdle()
        assertEquals(1, r.runner.launched.size)
        gate.complete(Unit)
    }

    private val alpha = "/Roms/Game Boy (GB)/Alpha.gb"

    @Test fun recentsPushedAfterLoad() = runTest {
        val r = rig()
        assertEquals(listOf(PhoneShortcut(tetris, "Tetris", null)), r.phone!!.recents)
    }

    @Test fun recentsFollowAPlayedGame() = runTest {
        val r = rig()
        r.recorder.record(Recent(alpha)); advanceUntilIdle()
        assertEquals(listOf(alpha, tetris), r.phone!!.recents!!.map { it.path })
    }

    @Test fun missingPinsReportedAfterScan() = runTest {
        val phone = FakePhone().apply { pinnedOnLauncher = listOf(tetris, "/Roms/Game Boy (GB)/Gone.gb") }
        rig(phone)
        assertEquals(listOf("/Roms/Game Boy (GB)/Gone.gb") to listOf(tetris), phone.missing)
    }

    @Test fun phoneSyncDoesNotHoldUpLoading() = runTest {
        val phone = FakePhone().apply { recentsGate = kotlinx.coroutines.CompletableDeferred() }
        val r = rig(phone, load = false)
        var loaded = false
        r.state.load { loaded = true }; advanceUntilIdle()
        assertTrue(loaded)   // the menu's follow-up steps ran while the icons are still being read
        phone.recentsGate!!.complete(Unit); advanceUntilIdle()
        assertEquals(listOf(tetris), phone.recents!!.map { it.path })
    }

    @Test fun shortcutWhileTheHomeIsMissingIsDroppedForGood() = runTest {
        val r = rig(load = false, tree = null)
        r.state.launchFromShortcut(tetris)
        r.state.load(); advanceUntilIdle()
        assertTrue(r.state.screen.value !is Screen.Systems)   // the folder to pick, no library yet
        r.settings.treeRef = ContentRef("Home")   // picked minutes later
        r.state.load(); advanceUntilIdle()
        assertTrue(r.runner.launched.isEmpty())
    }

    private val wheel = "file:///Home/Roms/Game Boy (GB)/.media/wheel/Tetris.png"

    @Test fun shortcutCoverShowsUntilTheGameStarts() = runTest {
        val r = rig(load = false)
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>().also { r.runner.gate = it }
        r.state.launchFromShortcut(tetris, "Tetris", wheel)
        assertEquals(LaunchCover("Tetris", wheel), r.state.launchCover.value)   // up before the library has loaded
        r.state.load(); advanceUntilIdle()
        assertEquals(LaunchCover("Tetris", wheel, launched = true), r.state.launchCover.value)
        gate.complete(Unit)
    }

    @Test fun aShortcutsSlowLaunchKeepsToItsCover() = runTest {
        val r = rig()
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>().also { r.runner.gate = it }
        r.state.launchFromShortcut(tetris, "Tetris", wheel); advanceUntilIdle()
        assertEquals(1, r.runner.launched.size)
        assertFalse(r.state.launchWaiting.value)   // the cover has its own spinner
        gate.complete(Unit)
    }

    @Test fun shortcutCoverNamesTheFileWithoutAName() = runTest {
        val r = rig(load = false)
        r.state.launchFromShortcut(tetris)
        assertEquals(LaunchCover("Tetris", null), r.state.launchCover.value)
    }

    @Test fun shortcutCoverGoesWhenTheGameIsGone() = runTest {
        val r = rig()
        r.state.launchFromShortcut("/Roms/Game Boy (GB)/Nope.gb", "Nope", null); advanceUntilIdle()
        assertNull(r.state.launchCover.value)
    }

    @Test fun shortcutCoverGoesWhenTheLaunchFails() = runTest {
        val r = rig()
        source.delete("Home/Roms/Game Boy (GB)/Tetris.gb")   // still listed, no longer on the card
        r.state.launchFromShortcut(tetris, "Tetris", null); advanceUntilIdle()
        assertTrue(r.runner.launched.isEmpty())
        assertNull(r.state.launchCover.value)
        assertTrue(r.state.error.value != null)
    }

    @Test fun shortcutCoverGoesWhenTheShortcutIsDropped() = runTest {
        val r = rig(load = false, onboarded = false)
        r.state.launchFromShortcut(tetris, "Tetris", null)
        r.state.load(); advanceUntilIdle()
        assertNull(r.state.launchCover.value)
    }

    @Test fun endLaunchCoverTakesItDown() = runTest {
        val r = rig()
        r.state.launchFromShortcut(tetris, "Tetris", null); advanceUntilIdle()
        r.state.endLaunchCover()
        assertNull(r.state.launchCover.value)
    }

    @Test fun aReturnedCoverKeepsOnlyTheBlack() = runTest {
        val r = rig()
        r.state.launchFromShortcut(tetris, "Tetris", wheel); advanceUntilIdle()
        val back = r.state.launchCoverReturned()
        assertEquals(LaunchCover("Tetris", wheel, launched = true, returned = true), back)
        assertTrue(r.state.launchCover.value === back)   // the menu takes down this very cover
    }

    @Test fun aTapAfterTheReturnPutsUpItsOwnCover() = runTest {
        val r = rig()
        r.state.launchFromShortcut(tetris, "Tetris", wheel); advanceUntilIdle()
        r.state.launchCoverReturned()
        r.state.launchFromShortcut(tetris, "Tetris", wheel); advanceUntilIdle()
        assertEquals(LaunchCover("Tetris", wheel, launched = true), r.state.launchCover.value)   // its own, spinner and all
        assertEquals(2, r.runner.launched.size)
    }

    @Test fun noCoverNothingReturns() = runTest {
        assertNull(rig().state.launchCoverReturned())
    }

    @Test fun pinnedShortcutCarriesTheWheel() = runTest {
        val r = rig()
        r.state.openTetrisList(); advanceUntilIdle()
        r.state.openContextMenu(r.state.tetrisRow()); advanceUntilIdle()
        pick(r.state, ContextKind.ADD_TO_PHONE)
        assertEquals(null, r.phone!!.pinned.single().wheel)   // the fake library has no wheel art
    }

    @Test fun shortcutCoverGoesWhenTheHomeCannotBeRead() = runTest {
        val r = rig(load = false)
        source.listingFault = com.nxredux.mobile.library.ListingFault.UNAVAILABLE   // the home cannot be listed, no index yet
        r.state.launchFromShortcut(tetris, "Tetris", null)
        r.state.load(); advanceUntilIdle()
        assertTrue(r.state.screen.value !is Screen.Systems)
        assertNull(r.state.launchCover.value)
    }

    @Test fun recentsBeforeTheLibraryLeavePinsAlone() = runTest {
        val phone = FakePhone().apply { pinnedOnLauncher = listOf(tetris) }
        val r = rig(phone, load = false)
        r.recorder.record(Recent(alpha)); advanceUntilIdle()   // a game the menu learns of before its library is read
        assertNull(phone.missing)
        assertNull(phone.recents)
    }

    @Test fun backUnderTheCoverCancelsTheShortcut() = runTest {
        val r = rig(load = false)
        r.state.launchFromShortcut(tetris, "Tetris", null)
        assertTrue(r.state.back())
        assertNull(r.state.launchCover.value)
        r.state.load(); advanceUntilIdle()
        assertTrue(r.runner.launched.isEmpty())
    }

    @Test fun padPressesDoNotReachTheMenuUnderTheCover() = runTest {
        val r = rig()
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>().also { r.runner.gate = it }
        r.state.launchFromShortcut(tetris, "Tetris", null); advanceUntilIdle()
        val before = r.state.selection.value
        r.state.onButton(com.nxredux.mobile.ui.nx.NxButton.DOWN); advanceUntilIdle()
        assertEquals(before, r.state.selection.value)
        gate.complete(Unit)
    }

    @Test fun aSecondShortcutWaitsBehindTheFirst() = runTest {
        val r = rig(load = false)
        r.state.launchFromShortcut(tetris, "Tetris", null)
        r.state.launchFromShortcut(alpha, "Alpha", null)
        assertEquals(LaunchCover("Tetris", null), r.state.launchCover.value)
        r.state.load(); advanceUntilIdle()
        assertEquals("Tetris.gb", r.runner.launched.single().fileName)
    }
}
