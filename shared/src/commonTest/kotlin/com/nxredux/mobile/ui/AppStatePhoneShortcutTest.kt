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

/** Add to phone home screen in the game menus. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStatePhoneShortcutTest {
    private class MemorySettings(treeRef: ContentRef? = null) : FakeAppSettings(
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
        override var onboardingDone: Boolean? = true
        override var onboardingStep: String? = null
        override var switcherLayout = com.nxredux.mobile.settings.SwitcherLayout.DEFAULT
    }
    private class RecordingRunner : EmulatorRunner {
        val launched = ArrayList<GameSession>()
        override suspend fun launch(session: GameSession, recent: Recent) { launched += session }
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
        override fun canPin() = can
        override suspend fun pin(game: PhoneShortcut): Boolean { pinned += game; return pinOk }
        override suspend fun setRecents(games: List<PhoneShortcut>) { recents = games }
        override fun pinnedPaths() = pinnedOnLauncher
        override fun setMissing(missing: List<String>, present: List<String>) { this.missing = missing to present }
    }

    private val tetris = "/Roms/Game Boy (GB)/Tetris.gb"
    private val source = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
        ),
    )

    private class Rig(val state: AppState, val runner: RecordingRunner, val data: FakeUserData, val phone: FakePhone?)

    private fun TestScope.rig(phone: FakePhone? = FakePhone(), load: Boolean = true): Rig {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(tetris)))
        val deps = AppDeps(MemorySettings(ContentRef("Home")), source, runner, NoopFolderPicker, data, phoneShortcuts = phone,
            now = { testScheduler.currentTime }, compute = UnconfinedTestDispatcher(testScheduler))
        val state = AppState(deps, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        if (load) { state.load(); advanceUntilIdle() }
        return Rig(state, runner, data, phone)
    }

    private fun AppState.openTetrisList() {
        val s = assertIs<Screen.Systems>(screen.value)
        openSystem(s.tabs.flatMap { it.rows }.filterIsInstance<MainRow.System>().first { it.system.tag == "GB" }.system)
    }

    private fun AppState.menuKinds(): List<ContextKind> = screen.value.contextMenu?.items.orEmpty().map { it.kind }

    private fun TestScope.pick(state: AppState, kind: ContextKind) {
        val i = state.menuKinds().indexOf(kind)
        assertTrue(i >= 0, "no $kind in ${state.menuKinds()}")
        state.menuSelect(i); state.menuOpen(); runCurrent()   // not past the notice's own timeout
    }

    @Test fun menuOffersPhoneItemWhenPlatformCanPin() = runTest {
        val r = rig()
        r.state.openTetrisList(); advanceUntilIdle()
        r.state.openContextMenu(0); advanceUntilIdle()
        assertTrue(ContextKind.ADD_TO_PHONE in r.state.menuKinds())
    }

    @Test fun noPhoneItemWhenLauncherCannotPin() = runTest {
        val r = rig(FakePhone(can = false))
        r.state.openTetrisList(); advanceUntilIdle()
        r.state.openContextMenu(0); advanceUntilIdle()
        assertFalse(ContextKind.ADD_TO_PHONE in r.state.menuKinds())
    }

    @Test fun noPhoneItemWithoutPlatform() = runTest {
        val r = rig(phone = null)
        r.state.openTetrisList(); advanceUntilIdle()
        r.state.openContextMenu(0); advanceUntilIdle()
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
        r.state.openContextMenu(0); advanceUntilIdle()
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
        r.state.openContextMenu(0); advanceUntilIdle()
        pick(r.state, ContextKind.ADD_TO_PHONE)
        assertEquals("Could not add the shortcut", r.state.notice.value)
    }
}
