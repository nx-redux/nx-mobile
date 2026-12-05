package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.ui.keyboard.EntryFocus
import com.nxredux.mobile.ui.keyboard.Key
import com.nxredux.mobile.ui.keyboard.KeyPage
import com.nxredux.mobile.ui.keyboard.KeyPos
import com.nxredux.mobile.ui.keyboard.NxKeys

import com.nxredux.mobile.library.IndexedSystem
import com.nxredux.mobile.settings.SwitcherLayout
import com.nxredux.mobile.achievements.RaDownloadPhase
import com.nxredux.mobile.achievements.RaState
import com.nxredux.mobile.achievements.RaResponse
import com.nxredux.mobile.achievements.FakeRaHasher
import com.nxredux.mobile.achievements.FakeRaHttp
import com.nxredux.mobile.achievements.FakeRaStore
import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.achievements.RaHomeTree
import com.nxredux.mobile.achievements.RaPaths
import com.nxredux.mobile.achievements.RaConsoles
import com.nxredux.mobile.achievements.RaGamesCache
import com.nxredux.mobile.achievements.RaGamesSnapshotCodec
import com.nxredux.mobile.achievements.RaGamePointer
import com.nxredux.mobile.achievements.RaGamePointers
import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.achievements.fakePlatform
import com.nxredux.mobile.achievements.setsJson
import com.nxredux.mobile.gametime.FixedOffsetCalendar
import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.LocalCalendar
import com.nxredux.mobile.gametime.WindowTotals
import com.nxredux.mobile.gametime.GameTotal
import androidx.compose.ui.graphics.ImageBitmap
import com.nxredux.mobile.launcher.AppLauncher
import com.nxredux.mobile.launcher.InstalledApp
import com.nxredux.mobile.library.CollectionCountCache
import com.nxredux.mobile.library.CountingRomsSource
import com.nxredux.mobile.cheats.db.*
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.IndexedExtra
import com.nxredux.mobile.library.IndexedGame
import com.nxredux.mobile.library.LibraryIndex
import com.nxredux.mobile.library.LibraryIndexCodec
import com.nxredux.mobile.library.LibraryScanner
import com.nxredux.mobile.library.ListingFault
import com.nxredux.mobile.library.ListingUnavailable
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.Sidecars
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.library.fits
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.Companion
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.EmulatorRunner
import com.nxredux.mobile.runner.GameSession
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.ImportResult
import com.nxredux.mobile.settings.ImportSource
import com.nxredux.mobile.settings.SaveTransfer
import com.nxredux.mobile.settings.SaveTransferRules
import com.nxredux.mobile.settings.TransferReport
import com.nxredux.mobile.storage.AutoSlotGate
import com.nxredux.mobile.storage.AllFilesAccess
import com.nxredux.mobile.storage.FakeAllFilesAccess
import com.nxredux.mobile.storage.FakeNotificationAccess
import com.nxredux.mobile.storage.ImportSummary
import com.nxredux.mobile.storage.RetroArchFolders
import com.nxredux.mobile.storage.SkipReason
import com.nxredux.mobile.storage.SkippedFile
import com.nxredux.mobile.storage.NotificationAccess
import com.nxredux.mobile.storage.FakeLocalFiles
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.LocalFiles
import com.nxredux.mobile.storage.SaveFormat
import com.nxredux.mobile.storage.StateFormat
import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.WiiPad
import com.nxredux.mobile.skin.SkinTweak
import com.nxredux.mobile.skin.SkinTweaks
import com.nxredux.mobile.settings.AccentPreset
import com.nxredux.mobile.settings.SecondaryAccent
import com.nxredux.mobile.settings.SecondaryPreset
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.PadTheme
import com.nxredux.mobile.settings.PadVibration
import com.nxredux.mobile.settings.GameRumble
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.gpudriver.GpuDriver
import com.nxredux.mobile.gpudriver.GpuDriverChoice
import com.nxredux.mobile.gpudriver.GpuDriverCrash
import com.nxredux.mobile.gpudriver.GpuDriverStore
import com.nxredux.mobile.gpudriver.PackageCheck
import com.nxredux.mobile.settings.FolderPicker
import com.nxredux.mobile.settings.Sources
import com.nxredux.mobile.storage.LibraryIndexStore
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.storage.MemorySidecarStore
import com.nxredux.mobile.storage.NoUserData
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.Recents
import com.nxredux.mobile.storage.RecentsRecorder
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.Shortcuts
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import com.nxredux.mobile.scraper.AndroidArtStore
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.storage.ToolPins
import com.nxredux.mobile.storage.UserDataStore
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.NxSettingControl
import com.nxredux.mobile.ui.nx.control
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.HomeShelf
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.LauncherChrome
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxSettingEvent
import com.nxredux.mobile.ui.nx.NxSettingRow
import com.nxredux.mobile.ui.nx.nxTap
import com.nxredux.mobile.ui.nx.nxSettingRowTap
import com.nxredux.mobile.ui.nx.NxSettingRowTap
import com.nxredux.mobile.ui.nx.rowTap
import com.nxredux.mobile.ui.nx.flipped
import com.nxredux.mobile.ui.nx.fullInfo
import kotlin.jvm.JvmName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import com.nxredux.mobile.ui.nx.NxPadA
import com.nxredux.mobile.ui.nx.padA
import kotlin.test.assertSame
import kotlin.test.assertNotSame
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Every styled main menu tab on List ([AppStateTest]'s settings fixture); a test sets a tab with `LIST_TABS + mapOf(tab to style)`. */
private val LIST_TABS = mapOf(MenuCategory.HOME to MenuStyle.GRID, MenuCategory.CONSOLES to MenuStyle.LIST, MenuCategory.COLLECTIONS to MenuStyle.LIST, MenuCategory.TOOLS to MenuStyle.LIST)

@OptIn(ExperimentalCoroutinesApi::class)
class AppStateTest {
    // Pinned to List: the walks below step Consoles, Collections and Tools as lists; Home to Grid.
    // The real defaults (a missing tab is its MenuStyles.defaultStyleOf) are tested with menuStyles = emptyMap() ([freshSettings]).
    private class MemorySettings(treeRef: ContentRef? = null) :
        FakeAppSettings(treeRef, menuStyles = LIST_TABS, gameListStyle = MenuStyle.LIST) {
        override var androidKeyboard = false
        override var skinTweaks = ""
        override var overlayTweaks = ""
        override var debugLog = false
        override var playerName = ""
        override var secondScreen = true
        override var pauseWhenUnfocused = true
        override var saveOnQuit = true
        override var aResumes = true
        override var bottomScreen = com.nxredux.mobile.runner.BottomScreen.AUTO
        override var saveFormat = SaveFormat.DEFAULT
        override var stateFormat = StateFormat.DEFAULT
        override var useExtractedFileName = false
        override var mainMenuTipHidden = true   // the first-launch tips: hidden unless a test turns them on
        override var gameListTipHidden = true
        override var allFilesAsked = false
        override var onboardingDone: Boolean? = true   // done: tests of other things never meet onboarding ([freshInstall] does)
        override var onboardingStep: String? = null
        override var showGamesTab = true
        override var switcherLayout = com.nxredux.mobile.settings.SwitcherLayout.DEFAULT
        override var optionTextSize = com.nxredux.mobile.settings.OptionTextSize.DEFAULT
        override var gpuDriver = GpuDriverChoice.SYSTEM
        override var gpuDriverCrashes: String? = null
    }
    /** Settings → Emulation → GPU driver's platform side: [drivers] installed, [reason] its unavailableReason, [next] what Add driver's pick gives. */
    private class FakeGpuDrivers(var drivers: List<GpuDriver> = emptyList(), var reason: String? = null) : GpuDriverStore {
        var next: PackageCheck? = null
        val removed = ArrayList<String>()
        override fun unavailableReason(): String? = reason
        override fun installed(): List<GpuDriver> = drivers
        override suspend fun add(): PackageCheck? = next.also { r -> if (r is PackageCheck.Ok) drivers = (drivers + r.driver).sortedBy { it.name.lowercase() } }
        override fun remove(id: String) { removed += id; drivers = drivers.filter { it.id != id } }
    }
    /** [starts] false: the runner refuses every game (never reports a start); [started] holds the recents of games that did. */
    private class RecordingRunner(private val starts: Boolean = true) : EmulatorRunner {
        val launched = ArrayList<GameSession>()
        val started = ArrayList<Recent>()
        /** What the menu does with a started record (its LaunchRecords drain): record it; null when the test wires none. */
        var menu: RecentsRecorder? = null
        override suspend fun launch(session: GameSession, recent: Recent) {
            launched += session
            if (starts) { started += recent; menu?.record(recent) }
        }
    }
    private class NoopPicker : FolderPicker {
        var picks = 0; var extraPicks = 0; val forgotten = ArrayList<ContentRef>()
        override fun pickHome() { picks++ }
        override fun pickExtra() { extraPicks++ }
        override fun forget(ref: ContentRef) { forgotten += ref }
    }
    private class FakeLauncher(var apps: List<InstalledApp> = emptyList(), @set:JvmName("putHome") var home: Boolean = false) : AppLauncher {   // the setter's JVM name would clash with setHome()
        val launched = mutableListOf<String>()
        val homeRequests = mutableListOf<Boolean>()
        var missing = emptySet<String>()   // ids label() treats as uninstalled
        override suspend fun installedApps() = apps
        override fun label(id: String) = if (id in missing) null else apps.firstOrNull { it.id == id }?.label
        override fun launch(id: String): Boolean { launched += id; return id !in missing }
        override fun isHome() = home
        override fun setHome(on: Boolean) { homeRequests += on }
        val iconAsks = mutableListOf<String>()
        override suspend fun icon(id: String): ImageBitmap? { iconAsks += id; return null }   // no icon: tiles draw the generic app glyph
    }

    /** The RetroAchievements page with the highlight on Achievements (it opens on Profile, the row above), where these tests count their rows from. */
    private fun openRa(state: AppState) {
        state.openTools()
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.RETRO_ACHIEVEMENTS })
        state.openSelected()
        if (state.screen.value is Screen.RetroAchievements && state.selection.value.index == RaAction.entries.indexOf(RaAction.PROFILE)) {
            state.select(RaAction.entries.indexOf(RaAction.ACHIEVEMENTS))
        }
    }

    /** [openRa], then its Settings page: two rows below Achievements. */
    private fun openRaSettings(state: AppState) {
        openRa(state); state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.openSelected()
    }

    private val loose = ExtraFolder(Sources.idFor("Loose", ContentRef("sd/Loose")), ContentRef("sd/Loose"))

    private fun menuKinds(state: AppState) = state.screen.value.contextMenu?.items?.map { it.kind } ?: emptyList()

    /** Opens the context menu on the highlighted row and presses A on [kind]. */
    private fun choose(state: AppState, kind: ContextKind) {
        state.onButton(NxButton.MENU)
        val kinds = menuKinds(state)
        val at = kinds.indexOf(kind); assertTrue(at >= 0, "no $kind in $kinds")
        repeat(at) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A)
    }

    /** Tools -> Settings -> Library -> Unassigned games: a list the main menu does not carry. */
    private fun openUnassigned(state: AppState) {
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(rows.indexOfFirst { it.kind == SettingsKind.UNASSIGNED }); state.openSelected()
        assertTrue(assertIs<Screen.Games>(state.screen.value).system.unassigned)
    }

    private val source = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Nintendo DS (NDS)", "Commodore 64 (C64)", "Game Boy (GB)", "Game Boy Advance (GBA)"),
            "Home/Roms/Nintendo DS (NDS)" to listOf("Mario Kart DS.nds"),
            "Home/Roms/Commodore 64 (C64)" to listOf("Boulder Dash 2.chd"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
            "sd/Loose" to listOf("Kirby.gba", "thing.chd", "v.img"),
            "OldRoms" to listOf("Game Boy (GB)"),
            "OldRoms/Game Boy (GB)" to listOf("Tetris.gb"),
        ),
    )

    /** Settings as a fresh install has them: no home, onboarding never decided. */
    private fun freshInstall() = MemorySettings().apply { onboardingDone = null }

    /** The welcome's Get started, then the Text size page's Continue: on to the folder steps. */
    private fun AppState.getStarted() { onButton(NxButton.A); continueTextSize() }
    private fun AppState.continueTextSize() {
        assertEquals(OnboardingStep.TEXT_SIZE, assertIs<Screen.Onboarding>(screen.value).step)
        select(1); onButton(NxButton.A)
    }

    // An install that already has a home folder decided onboarding before it existed: it reads as done, never the welcome.
    @Test fun an_existing_install_with_a_home_counts_onboarding_as_done() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = null }
        val state = state(settings)
        state.load()
        assertEquals(true, settings.onboardingDone)
        assertIs<Screen.Systems>(state.screen.value)
    }

    // A fresh install (no home) decides it is not done.
    @Test fun a_fresh_install_has_onboarding_to_do() = runTest {
        val settings = freshInstall()
        state(settings).load()
        assertEquals(false, settings.onboardingDone)
    }

    @Test fun a_fresh_install_opens_on_the_welcome_then_the_folder_steps() = runTest {
        val settings = freshInstall()
        val state = state(settings)
        state.load()
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(OnboardingStep.WELCOME, s.step)
        state.getStarted()                                         // Get started
        assertIs<Screen.PickFolder>(state.screen.value)
    }

    @Test fun after_the_folder_steps_onboarding_continues_at_the_handheld_and_done_lands_on_home() = runTest {
        val settings = freshInstall()
        val state = state(settings)
        state.load(); state.getStarted()                           // welcome → pick folder
        state.setHomePast(ContentRef("Home"))
        state.skipFirstExtra()
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
        var guard = 0
        while ((state.screen.value as? Screen.Onboarding)?.step != OnboardingStep.DONE && guard++ < 30) {
            state.select((state.screen.value as Screen.Onboarding).rows.lastIndex); state.onButton(NxButton.A)   // the no / later choice, or Continue
        }
        assertEquals(OnboardingStep.DONE, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.onButton(NxButton.A)                                         // Start
        assertEquals(true, settings.onboardingDone)
        assertNull(settings.onboardingStep)
        val home = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, home.category)
    }

    // A built-in second screen (a dual-screen handheld's): setup asks which screen is the bottom one right after the text
    // size, before the folder steps. The main screen's button stores main, the second screen's stores second, Skip stores nothing.
    @Test fun a_built_in_second_screen_adds_the_bottom_screen_step_after_the_text_size() = runTest {
        for (pick in listOf("main", "second", "skip")) {
            val settings = freshInstall()
            val state = state(settings, builtInSecond = { true })
            state.load(); state.onButton(NxButton.A); state.continueTextSize()
            val s = assertIs<Screen.Onboarding>(state.screen.value)
            assertEquals(OnboardingStep.BOTTOM_SCREEN, s.step)
            assertTrue(s.canGoBack)
            assertEquals(listOf("This is the bottom screen", "Skip"), s.rows.map { it.label })
            state.onButton(NxButton.B)                                         // back to the text size, and on again
            assertEquals(OnboardingStep.TEXT_SIZE, assertIs<Screen.Onboarding>(state.screen.value).step, pick)
            state.continueTextSize()
            when (pick) {
                "main" -> { state.select(0); state.onButton(NxButton.A) }
                "second" -> state.onboardingBottomScreenOnSecond()
                else -> { state.select(1); state.onButton(NxButton.A) }
            }
            assertEquals(if (pick == "skip") "auto" else pick, settings.bottomScreen.value, pick)
            assertIs<Screen.PickFolder>(state.screen.value)
            state.onButton(NxButton.B)                                         // the first folder step goes back to it
            assertEquals(OnboardingStep.BOTTOM_SCREEN, assertIs<Screen.Onboarding>(state.screen.value).step, pick)
            state.select(1); state.onButton(NxButton.A)
            state.setHomePast(ContentRef("Home")); state.skipFirstExtra()
            assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step, pick)
            state.onButton(NxButton.B)                                         // the folder steps, not the bottom screen
            assertIs<Screen.AddFirstExtra>(state.screen.value)
        }
    }

    @Test fun without_a_built_in_second_screen_the_step_is_left_out() = runTest {
        val settings = freshInstall()
        val state = state(settings)
        state.load(); state.getStarted(); state.setHomePast(ContentRef("Home")); state.skipFirstExtra()
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.onboardingBottomScreenOnSecond()                                 // a stray tap: not on the step, nothing stored
        assertEquals("auto", settings.bottomScreen.value)
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    // B walks a first run back one page at a time: the handheld question → the ROMs folder → the home folder pick → the
    // text size question; going forward again comes back to the handheld question.
    @Test fun b_on_the_handheld_step_goes_back_through_the_folder_steps_to_the_welcome() = runTest {
        val settings = freshInstall()
        val state = state(settings)
        state.load(); state.getStarted(); state.setHomePast(ContentRef("Home")); state.skipFirstExtra()
        assertEquals(true, assertIs<Screen.Onboarding>(state.screen.value).canGoBack)
        state.onButton(NxButton.B)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertEquals(false, state.menuPadShown())
        state.onButton(NxButton.B)
        assertEquals(Recents.HOME, assertIs<Screen.FolderSummary>(state.screen.value).extraId)   // the home's page
        state.onButton(NxButton.B)
        assertIs<Screen.PickFolder>(state.screen.value)
        state.onButton(NxButton.B)
        assertEquals(OnboardingStep.TEXT_SIZE, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.continueTextSize()
        assertIs<Screen.PickFolder>(state.screen.value)
        state.setHomePast(ContentRef("Home"))
        state.select(1); state.onButton(NxButton.A)                        // Skip
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    // The folder steps are setup pages too: numbered with the rest, after Text size ("Setup · Step n/m", m the steps the
    // answers so far make: the home's page joins it once the scan found games), choices as rows.
    @Test fun the_folder_steps_are_numbered_with_the_rest_of_setup() = runTest {
        val settings = freshInstall()
        val state = state(settings, allFiles = FakeAllFilesAccess(declared = true, isGranted = false))
        state.load(); state.getStarted()
        assertIs<Screen.PermissionsStep>(state.screen.value)
        assertEquals("Setup · Step 2/11" to true, state.setupChrome())
        state.select(1); state.onButton(NxButton.A)                        // Skip
        assertIs<Screen.PickFolder>(state.screen.value)
        assertEquals("Setup · Step 3/11" to true, state.setupChrome())
        state.setHome(ContentRef("Home"))
        assertIs<Screen.FolderSummary>(state.screen.value)                 // the home's games: its page
        assertEquals("Setup · Step 4/12" to true, state.setupChrome())
        state.onButton(NxButton.A)                                         // Continue
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertEquals("Setup · Step 5/12" to true, state.setupChrome())
        assertEquals(ListSelection(0, 2), state.selection.value)
        state.select(1); state.onButton(NxButton.A)                        // Skip
        assertEquals("Setup · Step 6/12", assertIs<Screen.Onboarding>(state.screen.value).title)
        state.onButton(NxButton.B); state.onButton(NxButton.B); state.onButton(NxButton.B)
        assertIs<Screen.PickFolder>(state.screen.value)
        state.onButton(NxButton.B)
        assertIs<Screen.PermissionsStep>(state.screen.value)                  // still not granted: its step again
    }

    // Without an All files step (access granted, or not declared) the home folder pick follows Text size.
    @Test fun without_the_all_files_step_the_home_pick_is_step_one() = runTest {
        val state = state(freshInstall())
        state.load(); state.getStarted()
        assertEquals("Setup · Step 2/10" to true, state.setupChrome())
        state.onButton(NxButton.B)
        assertEquals(OnboardingStep.TEXT_SIZE, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    // Once setup is done, B on the home folder pick (a lost home) does not reopen the welcome.
    @Test fun b_on_the_home_folder_pick_after_setup_does_not_reopen_the_welcome() = runTest {
        val settings = MemorySettings().apply { onboardingDone = true }
        val state = state(settings)
        state.load()
        assertIs<Screen.PickFolder>(state.screen.value)
        state.onButton(NxButton.B)
        assertIs<Screen.PickFolder>(state.screen.value)
    }

    @Test fun a_killed_app_resumes_onboarding_at_the_saved_step() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = "ACCENT" }
        val state = state(settings)
        state.load()
        assertEquals(OnboardingStep.ACCENT, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    // The welcome is the name, the pitch and one Get started: setup is not skippable.
    @Test fun the_welcome_is_the_name_the_pitch_and_one_get_started() = runTest {
        val state = state(freshInstall())
        state.load()
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(listOf("NX Redux", "Ready when you are."), s.details)
        assertEquals(listOf("Get started"), s.rows.map { it.label })
        assertEquals(false, s.canGoBack)
    }

    // Text size is asked first, right after the welcome (every page after it reads at that size): its value row flips
    // Large / Small in place, Continue goes on to the folder steps, and B from the first folder step comes back to it.
    @Test fun setup_asks_the_text_size_right_after_the_welcome() = runTest {
        val settings = freshInstall()
        val state = state(settings)
        state.load(); state.onButton(NxButton.A)                           // Get started
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(OnboardingStep.TEXT_SIZE, s.step)
        assertEquals("Setup · Step 1/10", s.title)                            // the count starts here
        assertEquals(true, s.canGoBack)
        assertEquals(listOf("Size" to "Large", "Continue" to null), s.rows.map { it.label to it.secondary })
        // As on every settings page: A starts the change, LEFT / RIGHT make it, UP / DOWN wait, only A or B end it.
        state.select(0); state.onButton(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.OptionTextSize.LARGE, settings.optionTextSize)
        state.onButton(NxButton.A)
        assertEquals(com.nxredux.mobile.settings.OptionTextSize.LARGE, settings.optionTextSize)
        assertNotNull(state.rowEdit.value)
        state.onButton(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.OptionTextSize.SMALL, settings.optionTextSize)
        assertEquals("Small", assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)
        state.onButton(NxButton.DOWN)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.OptionTextSize.LARGE, settings.optionTextSize)
        state.onButton(NxButton.B)
        assertNull(state.rowEdit.value)
        assertEquals(OnboardingStep.TEXT_SIZE, assertIs<Screen.Onboarding>(state.screen.value).step)   // B ended the change, not the page
        state.select(1); state.onButton(NxButton.A)                        // Continue
        assertIs<Screen.PickFolder>(state.screen.value)
        assertNull(settings.onboardingStep?.takeIf { it == OnboardingStep.TEXT_SIZE.name })
        state.onButton(NxButton.B)
        assertEquals(OnboardingStep.TEXT_SIZE, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.onButton(NxButton.B)
        assertEquals(OnboardingStep.WELCOME, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    // Text size draws as the Settings rows block: its value row as Settings' (Large | Small, the current one picked),
    // Continue a plain row (drawn as the button under them); a tap on a segment sets the size in place.
    @Test fun the_text_size_page_is_settings_touch_rows() = runTest {
        val settings = freshInstall()
        val state = state(settings)
        state.load(); state.onButton(NxButton.A)                           // Get started
        val rows = assertNotNull(assertIs<Screen.Onboarding>(state.screen.value).touchRows)
        assertEquals(listOf("Large", "Small"), rows[0].choices)
        assertEquals(0, rows[0].index)
        assertEquals("", rows[0].detail)                                   // no info popup in setup
        assertEquals("Continue", rows[1].label)
        assertTrue(rows[1].choices.isEmpty())
        state.onboardingSettingEvent(com.nxredux.mobile.ui.nx.NxSettingEvent.Choose(0, 1))
        assertEquals(com.nxredux.mobile.settings.OptionTextSize.SMALL, settings.optionTextSize)
        assertEquals(1, assertNotNull(assertIs<Screen.Onboarding>(state.screen.value).touchRows)[0].index)
    }

    // Two buttons side by side (the customise question's answers): LEFT takes the first, RIGHT the second, as UP / DOWN.
    @Test fun left_and_right_move_between_two_buttons_side_by_side() = runTest {
        val (state, _) = atOnboardingStep(OnboardingStep.CUSTOMISE)
        assertEquals(2, setupButtons(assertNotNull(assertIs<Screen.Onboarding>(state.screen.value).touchRows), button = true))
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.selection.value.index)                        // no wrap past the second
        state.onButton(NxButton.LEFT)
        assertEquals(0, state.selection.value.index)
    }

    @Test fun the_customise_question_leaves_text_size_out() = runTest {
        val (state, _) = atCustomise(yes = false)
        assertTrue(assertIs<Screen.Onboarding>(state.screen.value).details.none { "text size" in it.lowercase() })
    }

    // The menu pad stays hidden through the welcome, the folder steps and onboarding up to its own step.
    @Test fun the_menu_pad_is_hidden_until_onboarding_asks_about_it() = runTest {
        val settings = freshInstall().apply { padSkin = true }
        val state = state(settings)
        state.load()
        assertEquals(false, state.menuPadShown())                          // welcome
        state.getStarted()
        assertIs<Screen.PickFolder>(state.screen.value)
        assertEquals(false, state.menuPadShown())
        state.setHomePast(ContentRef("Home")); state.skipFirstExtra()
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
        assertEquals(false, state.menuPadShown())
    }

    /** First setup up to "Add a ROMs folder?", then sd/Loose added: its summary page. */
    private fun TestScope.atFolderSummary(): Pair<AppState, MemorySettings> {
        val settings = freshInstall()
        val state = state(settings)
        state.load(); state.getStarted()
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.addExtra(ContentRef("sd/Loose"))
        return state to settings
    }

    // --- The home folder's own page: what it holds, and its games outside Roms moved in (On by default) ---

    private fun messyHome() = FakeRomsSource(
        dirs = mapOf(
            "M" to listOf("Roms", "Games"), "M/Roms" to listOf("Game Boy (GB)"), "M/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "M/Games" to listOf("Kirby.gba", "notes.txt"),
        ),
        bytes = mapOf("M/Games/Kirby.gba" to ByteArray(4)),
    )

    @Test fun a_home_with_games_shows_its_count_and_moves_the_outside_ones_by_default() = runTest {
        val src = messyHome()
        val state = state(freshInstall(), src = src)
        state.load(); state.getStarted()                           // welcome → pick
        state.setHome(ContentRef("M")); advanceUntilIdle()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        assertEquals(Recents.HOME, s.extraId)
        assertEquals(listOf("Found 2 games in M", "Game Boy (1)", "Game Boy Advance (1)", "", "1 of them is outside Roms."), folderSummaryDetails(s))
        assertEquals(SummaryRowKind.MOVE to "On", folderSummaryRows(s).first().let { it.kind to it.row.secondary })
        assertEquals("Setup · Step 3/11", state.setupChrome().first)
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)   // Continue: the move
        state.onButton(NxButton.A); advanceUntilIdle()   // the move's confirmation: Move
        assertTrue("Kirby.gba" in src.listChildren(ContentRef("M/Roms/Game Boy Advance (GBA)")).map { it.name })
        assertEquals(listOf("notes.txt"), src.listChildren(ContentRef("M/Games")).map { it.name })   // unrecognised: stays
        assertTrue("Moved 1 into M/Roms" in folderSummaryDetails(assertIs<Screen.FolderSummary>(state.screen.value)))
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertEquals("Setup · Step 4/11", state.setupChrome().first)
    }

    @Test fun a_home_whose_games_are_all_in_roms_has_no_move_row() = runTest {
        val state = state(freshInstall())
        state.load(); state.getStarted()
        state.setHome(ContentRef("Home")); advanceUntilIdle()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        assertEquals(listOf(SummaryRowKind.CONTINUE), folderSummaryRows(s).map { it.kind })
        state.onButton(NxButton.A)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
    }

    @Test fun an_empty_home_skips_the_page() = runTest {
        val state = state(freshInstall(), src = FakeRomsSource(dirs = mapOf("E" to emptyList())))
        state.load(); state.getStarted()
        state.setHome(ContentRef("E")); advanceUntilIdle()
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertEquals("Setup · Step 3/10", state.setupChrome().first)
    }

    @Test fun b_walks_from_the_home_page_to_the_pick_and_from_the_extra_offer_back_to_it() = runTest {
        val state = state(freshInstall(), src = messyHome())
        state.load(); state.getStarted()
        state.setHome(ContentRef("M")); advanceUntilIdle()
        state.onButton(NxButton.B)
        assertEquals(Screen.PickFolder, state.screen.value)
        state.setHome(ContentRef("M")); advanceUntilIdle()
        state.select(0); state.onButton(NxButton.A)                         // Move off
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.onButton(NxButton.B)
        assertEquals(Recents.HOME, assertIs<Screen.FolderSummary>(state.screen.value).extraId)
    }

    // A console split over two Roms folders (the handheld's GBA and MGBA) is merged by the home page's move, and every
    // line naming a moved game (a collection, a Recent, a pin, a hidden game) follows it.
    @Test fun the_home_page_merges_a_split_console_and_the_lines_follow() = runTest {
        val gba = "S/Roms/Game Boy Advance (GBA)"; val mgba = "S/Roms/Game Boy Advance (MGBA)"
        val src = FakeRomsSource(
            dirs = mapOf(
                "S" to listOf("Roms", "Collections"), "S/Roms" to listOf("Game Boy Advance (GBA)", "Game Boy Advance (MGBA)"),
                gba to listOf("A.gba"), mgba to listOf("K.gba"), "S/Collections" to listOf("Favs.txt"),
            ),
            texts = mapOf("S/Collections/Favs.txt" to "/Roms/Game Boy Advance (MGBA)/K.gba\n/Roms/Game Boy Advance (GBA)/A.gba\n"),
            bytes = mapOf("$mgba/K.gba" to ByteArray(4)),
        )
        val old = "/Roms/Game Boy Advance (MGBA)/K.gba"; val new = "/Roms/Game Boy Advance (GBA)/K.gba"
        val data = FakeUserData(recents = listOf(Recent(old)), pins = listOf(Shortcut(old, "Kirby")), hidden = listOf(old))
        val state = state(freshInstall(), src = src, data = data)
        state.load(); state.getStarted()
        state.setHome(ContentRef("S")); advanceUntilIdle()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        assertTrue("1 console has more than one folder; they are merged into one." in folderSummaryDetails(s))
        assertEquals(SummaryRowKind.MOVE to "On", folderSummaryRows(s).first().let { it.kind to it.row.secondary })
        state.select(folderSummaryRows(s).lastIndex); state.onButton(NxButton.A)
        state.onButton(NxButton.A); advanceUntilIdle()   // the move's confirmation: Move
        assertEquals(setOf("A.gba", "K.gba"), src.listChildren(ContentRef(gba)).map { it.name }.toSet())
        assertTrue("Game Boy Advance (MGBA)" !in src.listChildren(ContentRef("S/Roms")).map { it.name })   // emptied: gone
        assertEquals(listOf(Recent(new)), data.recents)
        assertEquals(listOf(Shortcut(new, "Kirby")), data.pins)
        assertEquals(listOf(new), data.hidden)
        assertEquals("$new\n/Roms/Game Boy Advance (GBA)/A.gba\n", src.readText(ContentRef("S/Collections/Favs.txt")))
    }

    // Play time is keyed by the game's path too: the merge moves it with the game.
    @Test fun the_home_page_merge_moves_the_play_time_of_moved_games() = runTest {
        val gba = "S/Roms/Game Boy Advance (GBA)"; val mgba = "S/Roms/Game Boy Advance (MGBA)"
        val src = FakeRomsSource(
            dirs = mapOf("S" to listOf("Roms"), "S/Roms" to listOf("Game Boy Advance (GBA)", "Game Boy Advance (MGBA)"),
                gba to listOf("A.gba"), mgba to listOf("K.gba")),
            bytes = mapOf("$mgba/K.gba" to ByteArray(4)),
        )
        val renamed = mutableMapOf<String, String>()
        val gameTime = object : GameTimeData by NoGameTime {
            override suspend fun renamePaths(map: Map<String, String>) { renamed += map }
        }
        val state = state(freshInstall(), src = src, gameTime = gameTime)
        state.load(); state.getStarted()
        state.setHome(ContentRef("S")); advanceUntilIdle()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        state.select(folderSummaryRows(s).lastIndex); state.onButton(NxButton.A)
        state.onButton(NxButton.A); advanceUntilIdle()   // the move's confirmation: Move
        assertEquals(mapOf("/Roms/Game Boy Advance (MGBA)/K.gba" to "/Roms/Game Boy Advance (GBA)/K.gba"), renamed)
    }

    // A long merge rewrites the lines of the games already moved every few seconds, so a process killed mid-merge does not
    // leave every moved game's Recents, pins and collection lines at the old paths.
    @Test fun a_merge_still_running_has_already_rewritten_the_lines_of_moved_games() = runTest {
        val gba = "S/Roms/Game Boy Advance (GBA)"; val mgba = "S/Roms/Game Boy Advance (MGBA)"
        val base = FakeRomsSource(
            dirs = mapOf("S" to listOf("Roms"), "S/Roms" to listOf("Game Boy Advance (GBA)", "Game Boy Advance (MGBA)"),
                gba to listOf("A.gba"), mgba to listOf("K.gba", "L.gba")),
            bytes = mapOf("$mgba/K.gba" to ByteArray(4), "$mgba/L.gba" to ByteArray(4)),
        )
        val stuck = kotlinx.coroutines.CompletableDeferred<Unit>()
        val src = object : RomsSource by base {
            override suspend fun moveFile(fromDir: ContentRef, name: String, toDir: ContentRef): Boolean {
                if (name == "L.gba") stuck.await()                            // the second game never finishes moving
                return base.moveFile(fromDir, name, toDir)
            }
        }
        val old = "/Roms/Game Boy Advance (MGBA)/K.gba"
        val data = FakeUserData(recents = listOf(Recent(old)))
        val state = state(freshInstall(), src = src, data = data)
        state.load(); state.getStarted()
        state.setHome(ContentRef("S")); advanceUntilIdle()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        state.select(folderSummaryRows(s).lastIndex); state.onButton(NxButton.A)
        state.onButton(NxButton.A)   // the move's confirmation: Move
        advanceTimeBy(6_000); runCurrent()
        assertEquals(listOf(Recent("/Roms/Game Boy Advance (GBA)/K.gba")), data.recents)
        stuck.complete(Unit); advanceUntilIdle()
    }

    @Test fun adding_a_folder_in_setup_shows_its_summary() = runTest {
        val (state, _) = atFolderSummary()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        assertEquals(3, s.summary.games)
        assertEquals(2, s.summary.unassigned)                              // thing.chd and v.img: nothing recognised
        assertEquals(listOf("Game Boy Advance" to 1), s.summary.byConsole)
        assertTrue("2 games need a console. Find them in Settings → Library → Unassigned games." in folderSummaryDetails(s))
        assertEquals("Setup · Step 5/12" to true, state.setupChrome())
        assertEquals(   // a line per console, then a blank line before what follows
            listOf("Found 3 games in ${s.name}", "Game Boy Advance (1)", "", "2 games need a console. Find them in Settings → Library → Unassigned games."),
            folderSummaryDetails(s),
        )
        // Only read: no Move, Continue alone (and selected).
        assertEquals(listOf(SummaryRowKind.CONTINUE), folderSummaryRows(s).map { it.kind })
        assertEquals(ListSelection(0, 1), state.selection.value)
        assertEquals(false, state.menuPadShown())
    }

    // Continue goes on, the folder exactly as it was: an extra folder is only read.
    @Test fun continue_goes_on_and_leaves_the_folder_as_it_was() = runTest {
        val (state, settings) = atFolderSummary()
        val before = source.listChildren(ContentRef("sd/Loose")).map { it.name }
        state.onButton(NxButton.A)                                                                                      // Continue
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
        assertEquals("Setup · Step 6/12", assertIs<Screen.Onboarding>(state.screen.value).title)
        assertEquals(listOf(ContentRef("sd/Loose")), settings.extraFolders.map { it.ref })
        assertEquals(before, source.listChildren(ContentRef("sd/Loose")).map { it.name })
        assertTrue("Kirby.gba" in before)
    }

    @Test fun b_on_the_summary_goes_back_to_the_roms_folder_step() = runTest {
        val (state, _) = atFolderSummary()
        state.onButton(NxButton.B)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
    }

    @Test fun adding_a_folder_from_settings_notices_its_unassigned_games() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        state.addExtra(ContentRef("sd/Loose"))
        assertEquals("2 games need a console: Library → Unassigned games.", state.notice.value)
    }

    /** A home already picked, onboarding resumed at [step] (HANDHELD for the handheld's own steps: answer Yes from there). */
    private fun TestScope.atOnboardingStep(step: OnboardingStep): Pair<AppState, MemorySettings> {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = step.name }
        val state = state(settings)
        state.load()
        return state to settings
    }

    // The count always shows its total, as the answers so far make it: a yes to customising adds the layout pages.
    @Test fun the_step_total_grows_with_a_yes_to_customising() = runTest {
        fun total(st: AppState) = assertIs<Screen.Onboarding>(st.screen.value).title.substringAfter("/").toInt()
        val (defaults, _) = atOnboardingStep(OnboardingStep.CUSTOMISE)
        val before = total(defaults)
        defaults.select(1); defaults.onButton(NxButton.A)                  // Use the defaults
        assertEquals(OnboardingStep.ACCENT, assertIs<Screen.Onboarding>(defaults.screen.value).step)
        assertEquals(before, total(defaults))
        val (custom, _) = atOnboardingStep(OnboardingStep.CUSTOMISE)
        custom.select(0); custom.onButton(NxButton.A)                      // Yes, customise
        assertTrue(total(custom) > before)                                 // the layout pages counted now
    }

    // Every page past the welcome is Settings' touch rows: a layout page's layout row as Settings' (a tap on a choice
    // sets the layout in place); a question's answers plain rows.
    @Test fun every_onboarding_page_is_settings_touch_rows() = runTest {
        val (state, settings) = atOnboardingStep(OnboardingStep.TAB_CONSOLES)
        val rows = assertNotNull(assertIs<Screen.Onboarding>(state.screen.value).touchRows)
        val styles = com.nxredux.mobile.settings.MenuStyles.MAIN_MENU_STYLES
        assertEquals(styles.map(::menuStyleLabel), rows[0].choices)
        val other = styles.indices.first { it != rows[0].index }
        state.onboardingSettingEvent(com.nxredux.mobile.ui.nx.NxSettingEvent.Choose(0, other))
        assertEquals(styles[other], com.nxredux.mobile.settings.MenuStyles.styleOf(settings.menuStyles, MenuCategory.CONSOLES))
        assertEquals(other, assertNotNull(assertIs<Screen.Onboarding>(state.screen.value).touchRows)[0].index)
        val (customise, _) = atOnboardingStep(OnboardingStep.CUSTOMISE)
        val answers = assertNotNull(assertIs<Screen.Onboarding>(customise.screen.value).touchRows)
        assertEquals(listOf("Yes, customise", "Use the defaults"), answers.map { it.label })
        assertTrue(answers.all { it.choices.isEmpty() })
    }

    // RetroAchievements comes right after artwork (its download runs while the layout is picked): no menu pad there yet.
    @Test fun retroachievements_follows_artwork_before_the_menu_pad_step() = runTest {
        val (state, settings) = atOnboardingStep(OnboardingStep.ARTWORK)
        settings.padSkin = true
        state.select(1); state.onButton(NxButton.A)                       // Later
        assertEquals(OnboardingStep.RA_SIGN_IN, assertIs<Screen.Onboarding>(state.screen.value).step)
        assertEquals(false, state.menuPadShown())
    }

    @Test fun yes_on_the_handheld_step_shows_its_formats_and_they_are_saved() = runTest {
        val (state, settings) = atOnboardingStep(OnboardingStep.HANDHELD)
        state.select(0); state.onButton(NxButton.A)
        assertEquals(OnboardingStep.SAVE_FORMATS, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.select(0); state.padStep(NxButton.RIGHT)
        assertEquals(SaveFormat.DEFAULT.step(1), settings.saveFormat)
        assertEquals(SaveFormat.DEFAULT.step(1).label, assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)
        state.select(1); state.padStep(NxButton.LEFT)
        assertEquals(StateFormat.DEFAULT.step(-1), settings.stateFormat)
        state.select(2); state.onButton(NxButton.A)
        assertEquals(true, settings.useExtractedFileName)
        assertEquals(2, state.selection.value.index)                       // a value change keeps the row
        state.select(3); state.onButton(NxButton.A)
        assertEquals(OnboardingStep.IMPORT_SAVES, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.select(3); state.onButton(NxButton.A)                        // Skip
        assertEquals(OnboardingStep.SYNC_OFFER, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    @Test fun no_on_the_handheld_step_goes_to_import_then_artwork() = runTest {
        val (state, _) = atOnboardingStep(OnboardingStep.HANDHELD)
        state.select(1); state.onButton(NxButton.A)
        assertEquals(OnboardingStep.IMPORT_SAVES, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.select(3); state.onButton(NxButton.A)                        // Skip
        assertEquals(OnboardingStep.ARTWORK, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    @Test fun the_accent_page_steps_both_accents_in_place_then_continues() = runTest {
        val (state, settings) = atOnboardingStep(OnboardingStep.ACCENT)
        val rows = assertIs<Screen.Onboarding>(state.screen.value).rows
        assertEquals(listOf("Accent", "Secondary accent", "Continue"), rows.map { it.label })
        assertEquals(0, state.selection.value.index)
        val before = state.screen.value
        state.padStep(NxButton.RIGHT)
        assertEquals(AccentPreset.DEFAULT.step(1), settings.accent)
        assertNotEquals(before, state.screen.value)                         // a new screen, so App re-reads the colours
        assertEquals(settings.accent, assertIs<Screen.Onboarding>(state.screen.value).accent)
        assertEquals(settings.accent.label, assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)
        state.padStep(NxButton.LEFT)
        assertEquals(AccentPreset.DEFAULT, settings.accent)
        val secondary = settings.secondaryAccent
        state.onButton(NxButton.DOWN)
        state.padStep(NxButton.RIGHT)
        assertEquals(secondary.step(1), settings.secondaryAccent)
        assertEquals(OnboardingStep.ACCENT, assertIs<Screen.Onboarding>(state.screen.value).step)   // a value row stays on the page
        state.onButton(NxButton.DOWN)
        state.onButton(NxButton.A)                                          // Continue
        assertEquals(OnboardingStep.DONE, assertIs<Screen.Onboarding>(state.screen.value).step)
        assertEquals(secondary.step(1), settings.secondaryAccent)
    }

    @Test fun start_on_the_last_page_finishes_setup_as_press_start_does() = runTest {
        val (state, settings) = atOnboardingStep(OnboardingStep.DONE)
        assertEquals("Press Start", assertIs<Screen.Onboarding>(state.screen.value).rows.single().label)
        state.onButton(NxButton.START)
        assertEquals(true, settings.onboardingDone)
        assertIs<Screen.Systems>(state.screen.value)
    }

    /** Onboarding at "Customise the layout?" on a device in [portrait] with or without a [controller]; Yes when [yes]. */
    private fun TestScope.atCustomise(portrait: Boolean = true, controller: Boolean = false, yes: Boolean = true): Pair<AppState, MemorySettings> {
        val (state, settings) = atOnboardingStep(OnboardingStep.CUSTOMISE)
        state.onPadContext(portrait, controller)
        assertEquals(OnboardingStep.CUSTOMISE, assertIs<Screen.Onboarding>(state.screen.value).step)
        if (yes) {
            state.select(0); state.onButton(NxButton.A)
        }
        return state to settings
    }

    private fun step(state: AppState) = assertIs<Screen.Onboarding>(state.screen.value).step

    // an app killed on a customise page resumes on it (portrait, no controller: the pad pages apply).
    @Test fun a_kill_on_the_pad_page_resumes_on_it() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = OnboardingStep.PAD.name }
        val state = state(settings)
        state.load()
        assertEquals(OnboardingStep.PAD, step(state))
    }

    // "Use the defaults" writes nothing, even over values an earlier run chose.
    @Test fun customise_no_goes_to_accent_and_writes_nothing() = runTest {
        val (state, settings) = atCustomise(yes = false)
        settings.menuPageTitle = false; settings.gameListStyle = MenuStyle.BACKDROP; settings.padSkin = false
        state.select(1); state.onButton(NxButton.A)                         // Use the defaults
        assertEquals(OnboardingStep.ACCENT, step(state))
        assertEquals(false, settings.menuPageTitle); assertEquals(MenuStyle.BACKDROP, settings.gameListStyle); assertEquals(false, settings.padSkin)
    }

    @Test fun customise_walks_its_pages_and_writes_each() = runTest {
        val (state, settings) = atCustomise()
        assertEquals(OnboardingStep.PAD, step(state))
        state.select(1); repeat(2) { state.padStep(NxButton.RIGHT) }   // the theme row: NX Carbon → NX Onyx → NX Obsidian
        state.select(2); state.onButton(NxButton.A)                         // Continue (the pad Show, as it is)
        assertEquals(OnboardingStep.TITLE, step(state))
        state.select(0); state.onButton(NxButton.A)                         // the page title: Hide (flips in place)
        state.select(2); state.onButton(NxButton.A)                         // Continue (the hints Hide, as they are)
        val tabs = listOf(OnboardingStep.TAB_HOME to MenuCategory.HOME, OnboardingStep.TAB_CONSOLES to MenuCategory.CONSOLES,
            OnboardingStep.TAB_COLLECTIONS to MenuCategory.COLLECTIONS, OnboardingStep.TAB_TOOLS to MenuCategory.TOOLS)
        for ((st, c) in tabs) {
            assertEquals(st, step(state))
            state.select(0)
            repeat(10) { if (MenuStyles.styleOf(settings.menuStyles, c) != MenuStyle.LIST) state.padStep(NxButton.RIGHT) }   // the layout row steps
            state.select(state.selection.value.count - 1); state.onButton(NxButton.A)   // Continue
        }
        assertEquals(OnboardingStep.GAME_LISTS, step(state))
        state.select(0)
        repeat(10) { if (settings.gameListStyle != MenuStyle.CAROUSEL) state.padStep(NxButton.RIGHT) }
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)   // Continue
        assertEquals(OnboardingStep.ACCENT, step(state))
        assertEquals(true, settings.padSkin); assertEquals(PadTheme.NX_OBSIDIAN, settings.padTheme)
        assertEquals(false, settings.menuPageTitle); assertEquals(true, settings.menuButtonHints)
        for ((_, c) in tabs) assertEquals(MenuStyle.LIST, MenuStyles.styleOf(settings.menuStyles, c))
        assertEquals(MenuStyle.BACKDROP, MenuStyles.drawnGameListStyle(settings.gameListStyle, settings.carouselArt))
    }

    // the pad off (no controller) leaves no buttons: theme, title and hints are skipped.
    // The pad row flips in place (A or a tap) so the pad can be compared; only Continue goes on.
    @Test fun the_pad_page_flips_in_place_and_off_skips_theme_title_and_hints() = runTest {
        val (state, settings) = atCustomise()
        assertEquals(listOf("Pad skin" to "On", "Pad theme" to "NX Carbon", "Continue" to null), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label to it.secondary })
        assertEquals(true, state.menuPadShown())
        val total = assertIs<Screen.Onboarding>(state.screen.value).title
        state.select(0); state.onButton(NxButton.A)                         // Off: the skin goes at once, the page stays
        assertEquals(OnboardingStep.PAD, step(state))
        assertEquals(false, settings.padSkin); assertEquals(false, state.menuPadShown())
        assertNotEquals(total, assertIs<Screen.Onboarding>(state.screen.value).title)   // the count follows at once
        state.padStep(NxButton.RIGHT)                                      // and back
        assertEquals(true, settings.padSkin)
        state.padStep(NxButton.LEFT)
        assertEquals(false, settings.padSkin)
        assertEquals(listOf("Pad skin", "Continue"), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label })   // no pad: no theme row
        state.select(1); state.onButton(NxButton.A)                         // Continue
        assertEquals(OnboardingStep.TAB_HOME, step(state))
    }

    // The theme is a second row on the pad page: it steps in place too.
    @Test fun the_pad_theme_row_steps_in_place() = runTest {
        val (state, settings) = atCustomise()
        val before = state.screen.value
        state.select(1); state.padStep(NxButton.RIGHT)                      // NX Carbon → NX Onyx, the page stays
        assertEquals(PadTheme.NX_ONYX, settings.padTheme)
        assertEquals(OnboardingStep.PAD, step(state))
        assertNotEquals(before, state.screen.value)                        // republished: App re-reads the theme
        state.padStep(NxButton.LEFT)
        assertEquals(PadTheme.NX_CARBON, settings.padTheme)
    }

    // A phone with no controller, set up in landscape, still gets the pad page: it uses the pad when held upright.
    @Test fun a_phone_without_a_controller_gets_the_pad_page_in_landscape_too() = runTest {
        val (state, _) = atCustomise(portrait = false)
        assertEquals(OnboardingStep.PAD, step(state))
        assertEquals("Turn your phone upright to see the pad.", assertIs<Screen.Onboarding>(state.screen.value).details.last())
        state.onPadContext(portrait = true, controller = false)            // turned upright: the pad shows, the line goes
        assertTrue("Turn your phone upright to see the pad." !in assertIs<Screen.Onboarding>(state.screen.value).details)
    }

    // A controller connected on the pad page (or a resumed pad step with one): the menu shows no pad, and the page says why.
    @Test fun the_pad_page_with_a_controller_says_to_disconnect_it() = runTest {
        val (state, _) = atCustomise()
        assertEquals(OnboardingStep.PAD, step(state))
        val line = "Disconnect your controller to see the pad."
        assertTrue(line !in assertIs<Screen.Onboarding>(state.screen.value).details)
        state.onPadContext(portrait = true, controller = true)
        assertEquals(OnboardingStep.PAD, step(state))
        assertEquals(line, assertIs<Screen.Onboarding>(state.screen.value).details.last())
        state.onPadContext(portrait = true, controller = false)            // disconnected: the pad shows, the line goes
        assertTrue(line !in assertIs<Screen.Onboarding>(state.screen.value).details)
    }

    // The page title and the button hints are value rows on one page (one picture above shows the pair): each flips in place.
    @Test fun the_page_title_and_hints_rows_flip_in_place() = runTest {
        val (state, settings) = atCustomise(controller = true)
        assertEquals(OnboardingStep.TITLE, step(state))
        assertEquals(listOf("Page title" to "Show", "Button hints" to "Show", "Continue" to null), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label to it.secondary })
        state.select(0); state.onButton(NxButton.A)
        assertEquals(false, settings.menuPageTitle)
        state.select(1); state.padStep(NxButton.RIGHT)
        assertEquals(false, settings.menuButtonHints)
        assertEquals(OnboardingStep.TITLE, step(state))
        assertEquals(1, state.selection.value.index)                       // the row stays selected
        state.select(2); state.onButton(NxButton.A)
        assertEquals(OnboardingStep.TAB_HOME, step(state))
    }

    // Setup shows the menu pad on its own page only: every other page has the full height; the menu then follows the choice.
    @Test fun the_menu_pad_shows_only_on_the_pad_page_during_setup() = runTest {
        val (state, settings) = atCustomise()
        assertEquals(true, settings.padSkin)
        assertEquals(true, state.menuPadShown())                           // PAD
        state.select(2); state.onButton(NxButton.A)                         // Continue
        assertEquals(OnboardingStep.TITLE, step(state))
        assertEquals(false, state.menuPadShown())
        while (step(state) != OnboardingStep.DONE) { state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }
        assertEquals(false, state.menuPadShown())                          // DONE too
        state.onButton(NxButton.A)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(true, state.menuPadShown())                           // the menu: the choice
    }

    // A layout page: the layout row above one picture of it. A then LEFT / RIGHT step the layout in place (applied at once,
    // the picture following); only Continue goes on.
    @Test fun a_layout_page_steps_its_layout_in_place_and_continue_goes_on() = runTest {
        val (state, settings) = atCustomise(controller = true)
        state.select(2); state.onButton(NxButton.A)                         // past the page title page
        assertEquals(OnboardingStep.TAB_HOME, step(state))
        val page = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(listOf("Layout" to "Grid", "Stats" to "Show", "Continue" to null), page.rows.map { it.label to it.secondary })   // named without the tab: the title says it
        assertEquals(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.GRID), page.shot)
        state.padStep(NxButton.RIGHT)                                      // Grid -> Carousel
        assertEquals(MenuStyle.CAROUSEL, settings.menuStyles[MenuCategory.HOME])
        assertEquals(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.CAROUSEL), assertIs<Screen.Onboarding>(state.screen.value).shot)
        state.padStep(NxButton.RIGHT)                                      // the next one, the page stays
        assertEquals(MenuStyle.MINIMAL, settings.menuStyles[MenuCategory.HOME])
        assertEquals(OnboardingStep.TAB_HOME, step(state))
        state.padStep(NxButton.LEFT)                                       // back to Carousel
        assertEquals(MenuStyle.CAROUSEL, settings.menuStyles[MenuCategory.HOME])
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)           // Home stats: Hide, the picture without the strip
        assertEquals(false, settings.menuHomeStats)
        assertEquals(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.CAROUSEL, stats = false), assertIs<Screen.Onboarding>(state.screen.value).shot)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)           // Continue
        assertEquals(OnboardingStep.TAB_CONSOLES, step(state))
    }

    // A tab's page: its orientation row while it is a Carousel, the picture standing on end with Vertical.
    @Test fun a_tab_layout_page_offers_the_carousels_orientation() = runTest {
        val (state, settings) = atCustomise(controller = true)
        while (step(state) != OnboardingStep.TAB_CONSOLES) { state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }
        state.select(0)
        repeat(10) { if (MenuStyles.styleOf(settings.menuStyles, MenuCategory.CONSOLES) != MenuStyle.LIST) state.padStep(NxButton.RIGHT) }
        assertEquals(listOf("Layout", "Continue"), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label })   // List: no orientation
        repeat(10) { if (MenuStyles.styleOf(settings.menuStyles, MenuCategory.CONSOLES) != MenuStyle.CAROUSEL) state.padStep(NxButton.RIGHT) }
        assertEquals(listOf("Layout" to "Carousel", "Orientation" to "Horizontal", "Continue" to null), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label to it.secondary })
        state.select(1); state.padStep(NxButton.RIGHT)
        assertEquals(MenuOrientation.VERTICAL, settings.menuOrientations[MenuCategory.CONSOLES])
        assertEquals(LayoutShot.Tab(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, vertical = true), assertIs<Screen.Onboarding>(state.screen.value).shot)
        assertEquals(1, state.selection.value.index)                       // the row stays selected
    }

    // The game lists' page: orientation for a Carousel or Backdrop, alignment once it stands on end; the picture follows.
    @Test fun the_game_lists_page_offers_orientation_and_alignment() = runTest {
        val (state, settings) = atCustomise(controller = true)
        while (step(state) != OnboardingStep.GAME_LISTS) { state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }
        state.select(0)
        repeat(10) { if (settings.gameListStyle != MenuStyle.BACKDROP) state.padStep(NxButton.RIGHT) }
        assertEquals(listOf("Layout", "Orientation", "Art type", "Backdrop", "Games tab", "Continue"), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label })
        state.select(1); state.padStep(NxButton.RIGHT)                    // Vertical: the alignment row comes
        assertEquals(listOf("Layout", "Orientation", "Alignment", "Art type", "Backdrop", "Games tab", "Continue"), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label })
        state.select(2); state.padStep(NxButton.RIGHT)                    // Right
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)
        assertEquals(LayoutShot.Games(MenuStyle.BACKDROP, vertical = true, right = true), assertIs<Screen.Onboarding>(state.screen.value).shot)
    }

    // A game list Carousel offers its orientation whatever its art type: cards and cut-outs both turn.
    @Test fun the_game_lists_page_offers_orientation_for_every_carousel_art() = runTest {
        for (art in CarouselArt.entries) {
            val (state, settings) = atCustomise(controller = true)
            settings.gameListStyle = MenuStyle.CAROUSEL; settings.carouselArt = art
            while (step(state) != OnboardingStep.GAME_LISTS) { state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }
            assertTrue("Orientation" in assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label }, "$art")
        }
    }

    @Test fun the_game_lists_page_steps_through_five_layouts() = runTest {
        val (state, settings) = atCustomise(controller = true)
        while (step(state) != OnboardingStep.GAME_LISTS) { state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }
        val page = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals("Layout", page.rows[0].label)
        val seen = mutableSetOf<MenuStyle>()
        state.select(0)
        repeat(MenuStyles.GAME_LIST_STYLES.size) { state.padStep(NxButton.RIGHT); seen += settings.gameListStyle }
        assertEquals(MenuStyles.GAME_LIST_STYLES.toSet(), seen)
        assertEquals(LayoutShot.Games(settings.gameListStyle), assertIs<Screen.Onboarding>(state.screen.value).shot)
    }

    @Test fun the_game_lists_onboarding_page_asks_about_the_games_tab() = runTest {
        val (state, settings) = atCustomise(controller = true)
        while (step(state) != OnboardingStep.GAME_LISTS) { state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }
        val page = assertIs<Screen.Onboarding>(state.screen.value)
        assertTrue("A tab that lists every game from every console." in page.details)
        assertEquals("Layout", page.rows[0].label)   // the existing rows keep their place
        val i = page.rows.lastIndex - 1
        assertEquals("Games tab" to "Show", page.rows[i].let { it.label to it.secondary })
        assertEquals("Continue", page.rows.last().label)
        assertEquals("Games tab", page.touchRows!![i].label)
        assertEquals("Continue", page.touchRows.last().label)
        state.select(i); state.padStep(NxButton.RIGHT)
        assertFalse(settings.showGamesTab)
        assertEquals("Hide", assertIs<Screen.Onboarding>(state.screen.value).rows[i].secondary)
        state.onButton(NxButton.A)                          // A steps it back
        assertTrue(settings.showGamesTab)
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)
        assertTrue(step(state) != OnboardingStep.GAME_LISTS)
    }

    @Test fun skipping_customise_leaves_the_games_tab_shown() = runTest {
        val (state, settings) = atCustomise(yes = false)
        state.select(1); state.onButton(NxButton.A)         // Use the defaults
        assertEquals(OnboardingStep.ACCENT, step(state))
        assertTrue(settings.showGamesTab)
    }

    // With a controller there is no pad page, but title and hints are offered.
    @Test fun a_controller_skips_the_pad_pages() = runTest {
        val (state, _) = atCustomise(portrait = true, controller = true)
        assertEquals(OnboardingStep.TITLE, step(state))
    }

    // B from the first customise page goes back to the question.
    @Test fun b_from_the_first_customise_page_returns_to_the_question() = runTest {
        val (state, _) = atCustomise()
        assertEquals(OnboardingStep.PAD, step(state))
        state.onButton(NxButton.B)
        assertEquals(OnboardingStep.CUSTOMISE, step(state))
    }

    // each page opens on the value in use.
    @Test fun customise_pages_open_on_the_current_values() = runTest {
        val (state, settings) = atCustomise(yes = false)
        settings.padSkin = false; settings.padTheme = PadTheme.NX_EMBER; settings.menuPageTitle = false
        settings.menuStyles = MenuCategory.entries.associateWith { MenuStyle.LIST }; settings.gameListStyle = MenuStyle.CAROUSEL; settings.carouselArt = CarouselArt.SQUARE
        state.select(0); state.onButton(NxButton.A)                         // Yes
        assertEquals("Off", assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)   // PAD shows the value in use
        state.select(0); state.onButton(NxButton.A)                         // On
        assertEquals("NX Ember", assertIs<Screen.Onboarding>(state.screen.value).rows[1].secondary)
        state.select(2); state.onButton(NxButton.A)                         // Continue
        assertEquals("Hide", assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)   // TITLE shows the value in use
        state.select(2); state.onButton(NxButton.A)                         // Continue
        assertEquals("List", assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)   // HOME on List
        repeat(4) { state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }   // each tab's Continue
        assertEquals(OnboardingStep.GAME_LISTS, step(state))
        assertEquals("Carousel", assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)
    }

    // A failed sign-in with a token already kept (signed in before) stays on the step with its error.
    @Test fun onboarding_sign_in_failure_with_an_old_token_still_stays() = runTest {
        val f = raOnboarding(); val state = f.state
        (state.settings as MemorySettings).raToken = "old"
        f.http.on("login2", body = """{"Success":false,"Error":"Bad password"}""")
        state.select(0); state.onButton(NxButton.A)
        state.onboardingDraftUser("me"); state.onboardingDraftPassword("wrong"); state.onButton(NxButton.A)
        advanceUntilIdle()
        if (state.error.value != null) state.onButton(NxButton.A)
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(OnboardingStep.RA_SIGN_IN, s.step)
        assertTrue(s.details.any { "Bad password" in it }, "${s.details}")
    }

    @Test fun without_a_tree_the_picker_screen_shows() = runTest {
        val picker = NoopPicker()
        val state = AppState(AppDeps(MemorySettings(), source, RecordingRunner(), picker, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        assertIs<Screen.PickFolder>(state.screen.value)
        state.pickHome()
        assertEquals(1, picker.picks)
    }

    @Test fun with_a_tree_systems_load_then_games_then_launch() = runTest {
        val runner = RecordingRunner()
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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

    /** A GBA header's first bytes with game code [code] (FP7E: Classic NES Series Pac-Man). */
    private fun gbaHead(code: String): ByteArray = ByteArray(0xC0).also { h ->
        code.encodeToByteArray().copyInto(h, 0xAC)
        h[0xB2] = 0x96.toByte()
    }

    private fun gbaSource(systemsTxt: String? = null) = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy Advance (GBA)"),
            "Home/Roms/Game Boy Advance (GBA)" to listOfNotNull("Pac-Man.gba", "Emerald.gba", "Zelda.zip", systemsTxt?.let { "systems.txt" }),
        ),
        texts = systemsTxt?.let { mapOf("Home/Roms/Game Boy Advance (GBA)/systems.txt" to it) }.orEmpty(),
        bytes = mapOf(
            "Home/Roms/Game Boy Advance (GBA)/Pac-Man.gba" to gbaHead("FP7E"),
            "Home/Roms/Game Boy Advance (GBA)/Emerald.gba" to gbaHead("BPEE"),
        ),
    )

    private fun TestScope.gbaState(src: FakeRomsSource, runner: RecordingRunner, defaultTag: String? = null) = AppState(
        AppDeps(
            MemorySettings(ContentRef("Home")).apply { defaultTag?.let { defaultTags = mapOf("gba" to it) } }, src, runner, NoopPicker(),
            compute = UnconfinedTestDispatcher(testScheduler),
            // Zelda.zip holds a Classic NES Series ROM.
            archiveHead = { ref, _, _, _ -> if (ref.value.endsWith("/Zelda.zip")) gbaHead("FZLE") else null },
        ),
        CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
    )

    private fun playGba(state: AppState, name: String) {
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.displayName == "Game Boy Advance" })
        state.play(assertIs<Screen.Games>(state.screen.value).games.first { it.fileName == name })
        state.back()
    }

    @Test fun a_classic_nes_series_cart_on_the_default_gpsp_runs_mgba_as_its_emulator_pick() = runTest {
        val src = gbaSource()
        val runner = RecordingRunner()
        val state = gbaState(src, runner)
        state.load()
        playGba(state, "Pac-Man.gba")
        assertEquals("MGBA", runner.launched.last().systemTag)
        assertEquals("mgba", runner.launched.last().core.id)
        // Recorded as the Emulator menu records a pick: states, Game Settings and resume follow MGBA from now on.
        assertEquals("Pac-Man.gba\tMGBA\n", src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
        assertTrue(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "MGBA" }.games.any { it.fileName == "Pac-Man.gba" })
        playGba(state, "Pac-Man.gba")
        assertEquals("MGBA", runner.launched.last().systemTag)
        playGba(state, "Zelda.zip")   // an archive's ROM header
        assertEquals("MGBA", runner.launched.last().systemTag)
        playGba(state, "Emerald.gba")   // any other game keeps the default
        assertEquals("GBA", runner.launched.last().systemTag)
        assertEquals("gpsp", runner.launched.last().core.id)
    }

    @Test fun a_per_game_gba_pick_keeps_a_classic_nes_series_cart_on_gpsp() = runTest {
        val src = gbaSource(systemsTxt = "Pac-Man.gba\tGBA\n")
        val runner = RecordingRunner()
        val state = gbaState(src, runner)
        state.load()
        playGba(state, "Pac-Man.gba")
        assertEquals("GBA", runner.launched.last().systemTag)
        assertEquals("gpsp", runner.launched.last().core.id)
        assertEquals("Pac-Man.gba\tGBA\n", src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
    }

    @Test fun a_default_of_mgba_runs_a_classic_nes_series_cart_as_listed() = runTest {
        val src = gbaSource()
        val runner = RecordingRunner()
        val state = gbaState(src, runner, defaultTag = "MGBA")
        state.load()
        playGba(state, "Pac-Man.gba")
        assertEquals("MGBA", runner.launched.last().systemTag)
        assertNull(src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))   // nothing to record
    }

    @Test fun y_opens_netplay_on_supported_game() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Super Nintendo (SFC)", "Game Boy Advance (MGBA)", "Virtual Boy (VB)"),
                "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario Kart (USA).sfc"),
                "Home/Roms/Game Boy Advance (MGBA)" to listOf("Pokemon Emerald (USA).gba"),
                "Home/Roms/Virtual Boy (VB)" to listOf("Wario Land (USA).vb"),
            ),
        )
        val runner = RecordingRunner()
        val np = com.nxredux.mobile.netplay.FakeNetplayPlatform()
        val state = AppState(
            // The (MGBA) folder names only the console: Default emulators puts its game on mGBA.
            AppDeps(MemorySettings(ContentRef("Home")).apply { defaultTags = mapOf("gba" to "MGBA") }, src, runner, NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler), netplay = np),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load()
        val systems = assertIs<Screen.Systems>(state.screen.value).systems
        val controller = assertNotNull(state.netplay)

        // An MGBA game without a Wi-Fi link mode and no cable: the sheet opens on the USB-cable-only page.
        state.openSystem(systems.first { it.tag == "MGBA" })
        state.onButton(NxButton.Y)
        assertEquals("mGBA links this game over the USB cable only, which this device does not have.", assertIs<NetplayPage.Error>(controller.page.value).text)
        state.onButton(NxButton.B)
        assertNull(controller.page.value)
        assertIs<Screen.Games>(state.screen.value)
        state.back()

        state.openSystem(systems.first { it.tag == "VB" })   // no netplay for the Virtual Boy at all: Y does nothing
        state.onButton(NxButton.Y)
        assertNull(controller.page.value)
        assertIs<Screen.Games>(state.screen.value)
        assertTrue(ContextKind.NETPLAY !in run { state.onButton(NxButton.MENU); menuKinds(state) })
        state.onButton(NxButton.B)
        state.back()

        state.openSystem(systems.first { it.tag == "SFC" })
        val games = assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.Y)
        assertEquals("Super Mario Kart", assertIs<NetplayPage.Role>(controller.page.value).title)   // the shown name
        val before = assertIs<NetplayPage.Role>(controller.page.value).selected
        state.onButton(NxButton.RIGHT)   // the sheet takes the pad, not the list: Host Game to Join Game
        assertEquals(before + 1, assertIs<NetplayPage.Role>(controller.page.value).selected)
        assertTrue(state.back())        // Back closes the sheet, the list stays
        assertNull(controller.page.value)
        assertSame(games, state.screen.value)

        choose(state, ContextKind.NETPLAY)   // the context menu's Netplay opens the same sheet
        assertNull(state.screen.value.contextMenu)
        assertIs<NetplayPage.Role>(controller.page.value)
        state.onButton(NxButton.B)
        assertNull(controller.page.value)

        val session = com.nxredux.mobile.netplay.NetplaySession(com.nxredux.mobile.netplay.NetplayRole.CLIENT, "10.0.0.1", "mednafen_supafaust", "snes9x")
        state.launchNetplay(games.entries[0], session)
        assertEquals("mednafen_supafaust", runner.launched.single().core.id)
        assertEquals(session, runner.launched.single().netplay)
        assertNull(runner.launched.single().resumeSlot)
        assertEquals("SFC", runner.launched.single().systemTag)
    }

    @Test fun without_a_netplay_platform_y_and_the_menu_offer_none() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Super Nintendo (SFC)"),
                "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario Kart (USA).sfc"),
            ),
        )
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), src, RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        assertNull(state.netplay)
        state.onButton(NxButton.Y)
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.MENU)
        assertTrue(ContextKind.NETPLAY !in menuKinds(state))
    }

    @Test fun library_clears_download_play_data_after_asking() = runTest {
        val data = object : com.nxredux.mobile.runner.DownloadPlayData {
            var size = 26_000_000L
            override fun sizeBytes(): Long = size
            override fun clear(): Long = size.also { size = 0 }
        }
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler), downloadPlayData = data), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val at = rows.indexOfFirst { it.kind == SettingsKind.CLEAR_DOWNLOAD_PLAY }
        assertTrue(at >= 0)
        assertEquals("Clear Download Play data", rows[at].label)
        assertEquals(formatBytes(26_000_000L), rows[at].secondary)
        state.select(at); state.openSelected()
        assertTrue(assertIs<Screen.Settings>(state.screen.value).confirmReset)   // asks first
        assertEquals(26_000_000L, data.size)
        state.onButton(NxButton.A)
        assertEquals(0L, data.size)
        val after = assertIs<Screen.Settings>(state.screen.value).rows.first { it.kind == SettingsKind.CLEAR_DOWNLOAD_PLAY }
        assertEquals(formatBytes(0L), after.secondary)
    }

    @Test fun a_transient_read_failure_keeps_the_tree_and_shows_the_picker() = runTest {
        val flaky = object : RomsSource {
            override suspend fun listChildren(dir: ContentRef): List<Entry> = throw IllegalStateException("boom")
            override suspend fun readText(file: ContentRef): String? = null
        }
        val settings = MemorySettings(ContentRef("Home"))
        val state = AppState(AppDeps(settings, flaky, RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        assertIs<Screen.PickFolder>(state.screen.value)
        assertNotNull(state.error.value)
        assertEquals(ContentRef("Home"), settings.treeRef)   // transient error must not force a re-pick
    }

    @Test fun a_hidden_listing_keeps_the_index_and_the_tree() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val picker = NoopPicker()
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

    /** The page holding [kind]'s row: Default emulators for the tags, Emulators and Second screen for theirs, else Library. */
    private fun libraryPageOf(kind: SettingsKind): SettingsSection = when (kind) {
        SettingsKind.DEFAULT_TAG -> SettingsSection.DEFAULT_EMULATORS
        SettingsKind.EMULATORS, SettingsKind.DEFAULTS -> SettingsSection.EMULATORS
        SettingsKind.SECOND_SCREEN_ENABLE, SettingsKind.BOTTOM_SCREEN -> SettingsSection.SECOND_SCREEN
        else -> SettingsSection.LIBRARY
    }

    /** Settings -> Library or Emulators (or a sub-page) with [kind]'s row selected; returns its index. */
    private fun openLibraryOn(st: AppState, kind: SettingsKind): Int {
        st.openSettings(libraryPageOf(kind))
        val row = assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == kind }
        st.select(row)
        return row
    }

    /** The Library page's game count ("3 games"), from its first row's "<n> games · <m> consoles" label. */
    private fun gamesLine(st: AppState): String {
        val s = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.LIBRARY, s.section)
        assertEquals(SettingsKind.RESCAN, s.rows[0].kind)
        return s.rows[0].label.substringBefore(" · ")
    }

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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        val systems = assertIs<Screen.Systems>(state.screen.value)
        assertTrue(systems.systems.map { it.tag }.containsAll(listOf("GB", "GBA", "NDS")))
        assertTrue(systems.systems.none { it.tag == "C64" })
        assertTrue(systems.systems.all { it.core != null })   // Commodore 64 (no core) is not shown
    }

    @Test fun buttons_move_the_selection_wrapping_to_the_bottom_and_a_opens_b_goes_back() = runTest {
        val runner = RecordingRunner()
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.select(1); assertEquals(1, state.selection.value.index)
        state.openSelected(); assertIs<Screen.Games>(state.screen.value)
    }

    private class FakeUserData(
        var recents: List<Recent> = emptyList(),
        val resumable: Map<Pair<String, String>, ResumeInfo> = emptyMap(),
        var pins: List<Shortcut> = emptyList(),
        var hidden: List<String> = emptyList(),
        var failWrites: Boolean = false,
    ) : UserDataStore {
        override suspend fun readRecents() = recents
        override suspend fun writeRecents(list: List<Recent>) { recents = list }
        override suspend fun readPins() = pins
        override suspend fun writePins(list: List<Shortcut>): Boolean { if (failWrites) return false; pins = list; return true }
        override suspend fun readHidden() = hidden
        override suspend fun writeHidden(list: List<String>): Boolean { if (failWrites) return false; hidden = list; return true }
        override suspend fun resumeInfo(tag: String, fileName: String) = resumable[tag to fileName] ?: ResumeInfo.NONE
        override suspend fun hiddenStateShot(tag: String, fileName: String) =
            resumable[tag to fileName]?.takeIf { it.slot == 9 }?.let { "file:///$fileName.9.png" }
    }

    private fun stateWith(userData: FakeUserData, runner: RecordingRunner, scope: CoroutineScope) =
        AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, NoopPicker(), userData, recents = RecentsRecorder(userData, scope).also { runner.menu = it }, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)

    // A in a game list resumes the game's save state (Play from start is in its menu); X does nothing there.
    @Test fun launching_adds_to_recents_and_a_resumes_from_the_slot() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(resumable = mapOf(("NDS" to "Mario Kart DS.nds") to ResumeInfo(9, "file:///p.bmp")))
        val state = stateWith(data, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "NDS" })   // Nintendo DS
        assertEquals(ResumeInfo(9, "file:///p.bmp"), state.resumeInfo.value)
        state.onButton(NxButton.X)
        assertTrue(runner.launched.isEmpty())
        state.onButton(NxButton.A)
        assertEquals(9, runner.launched.single().resumeSlot)
        assertEquals(listOf(Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds", "Mario Kart DS")), data.recents)
    }

    private fun ndsList(settings: MemorySettings, runner: RecordingRunner, scope: CoroutineScope, save: Boolean = true, slot: Int = 9): AppState {
        val fake = FakeUserData(resumable = if (save) mapOf(("NDS" to "Mario Kart DS.nds") to ResumeInfo(slot, "file:///p.bmp")) else emptyMap())
        val data = AutoSlotGate(fake) { settings.saveOnQuit }
        val state = AppState(AppDeps(settings, source, runner, NoopPicker(), data, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "NDS" })
        return state
    }

    @Test fun a_game_with_a_save_leads_its_menu_with_play_from_start_which_ignores_the_save() = runTest {
        for (hints in listOf(true, false)) {
            val runner = RecordingRunner()
            val state = ndsList(MemorySettings(ContentRef("Home")).apply { menuButtonHints = hints }, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
            state.onButton(NxButton.MENU)
            assertEquals(ContextKind.PLAY_FROM_START, menuKinds(state).first(), "hints $hints")
            state.onButton(NxButton.A)
            assertNull(state.screen.value.contextMenu)
            assertNull(runner.launched.single().resumeSlot)              // from the start, the save left alone
        }
    }

    @Test fun a_plays_fresh_when_a_resumes_is_off_and_the_menu_resumes() = runTest {
        val runner = RecordingRunner()
        val state = ndsList(MemorySettings(ContentRef("Home")).apply { aResumes = false; menuButtonHints = false }, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        assertFalse(state.resumeInfo.value.canResume)                    // A Play shows, not Resume
        state.onButton(NxButton.A)
        assertNull(runner.launched.single().resumeSlot)
        assertTrue(runner.launched.single().fresh)                        // never the suspended game where it was
        state.onForeground()
        state.onButton(NxButton.MENU)
        assertEquals(ContextKind.RESUME, menuKinds(state).first())
        assertTrue(ContextKind.PLAY_FROM_START !in menuKinds(state))
        state.onButton(NxButton.A)
        assertEquals(9, runner.launched[1].resumeSlot)
        assertFalse(runner.launched[1].fresh)
    }

    @Test fun save_on_quit_off_ignores_the_hidden_state_but_keeps_a_manual_slot() = runTest {
        val runner = RecordingRunner()
        val hidden = ndsList(MemorySettings(ContentRef("Home")).apply { saveOnQuit = false }, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        hidden.onButton(NxButton.A)
        assertNull(runner.launched.single().resumeSlot)
        val manual = RecordingRunner()
        val kept = ndsList(MemorySettings(ContentRef("Home")).apply { saveOnQuit = false }, manual, CoroutineScope(UnconfinedTestDispatcher(testScheduler)), slot = 3)
        kept.onButton(NxButton.A)
        assertEquals(3, manual.launched.single().resumeSlot)
    }

    @Test fun both_off_offers_neither_resume_nor_play_from_start() = runTest {
        val runner = RecordingRunner()
        val state = ndsList(MemorySettings(ContentRef("Home")).apply { aResumes = false; saveOnQuit = false; menuButtonHints = false }, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onButton(NxButton.MENU)
        assertTrue(ContextKind.RESUME !in menuKinds(state))
        assertTrue(ContextKind.PLAY_FROM_START !in menuKinds(state))
        state.onButton(NxButton.B)
        state.onButton(NxButton.A)
        assertNull(runner.launched.single().resumeSlot)
    }

    @Test fun turning_save_on_quit_off_drops_homes_hidden_state_frames_at_once() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val fake = FakeUserData(recents = listOf(Recent(tetris)), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9, "file:///t.png")))
        val state = state(settings, data = AutoSlotGate(fake) { settings.saveOnQuit })
        state.load(); advanceUntilIdle()
        val before = assertIs<MainRow.Continue>(state.screen.value.homeRows[0])
        assertEquals("file:///Tetris.gb.9.png", continueFrame(before))  // the hidden state's frame
        state.openSettingsMenu()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Emulation
        val emu = assertIs<Screen.Settings>(state.screen.value)
        repeat(emu.rows.indexOfFirst { it.kind == SettingsKind.SAVE_ON_QUIT }) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A); advanceUntilIdle()
        assertFalse(settings.saveOnQuit)
        state.onButton(NxButton.B); state.onButton(NxButton.B); advanceUntilIdle()
        repeat(5) { if ((state.screen.value as? Screen.Systems)?.category != MenuCategory.HOME) state.onButton(NxButton.L1) }
        advanceUntilIdle()
        val after = assertIs<MainRow.Continue>(state.screen.value.homeRows[0])
        assertNull(continueFrame(after))                                 // no hidden-state frame left over
    }

    @Test fun a_on_continue_plays_fresh_when_a_resumes_is_off() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(tetris)), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val state = state(MemorySettings(ContentRef("Home")).apply { aResumes = false }, data = data, runner = runner)
        state.load(); advanceUntilIdle()
        assertIs<MainRow.Continue>(state.screen.value.homeRows[0])
        state.onButton(NxButton.A)
        assertNull(runner.launched.single().resumeSlot)
    }

    // Wii U's core has no save states: a slot file left from before is never offered, so Continue is a plain launch.
    @Test fun continue_on_a_no_state_core_is_a_plain_launch() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val runner = RecordingRunner()
        val zelda = "/Roms/Nintendo Wii U (WIIU)/Zelda.wua"
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Nintendo Wii U (WIIU)"), "Home/Roms/Nintendo Wii U (WIIU)" to listOf("Zelda.wua")))
        val fake = FakeUserData(recents = listOf(Recent(zelda)), resumable = mapOf(("WIIU" to "Zelda.wua") to ResumeInfo(9, "file:///z.png")))
        val state = state(settings, src = src, runner = runner, data = AutoSlotGate(fake) { settings.saveOnQuit })
        state.load(); advanceUntilIdle()
        val cont = assertIs<MainRow.Continue>(state.screen.value.homeRows[0])
        assertFalse(cont.resume.canResume)
        assertNull(continueFrame(cont))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertNull(runner.launched.single().resumeSlot)
    }

    @Test fun a_game_without_a_save_offers_no_play_from_start() = runTest {
        val state = ndsList(MemorySettings(ContentRef("Home")).apply { menuButtonHints = false }, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), save = false)
        state.onButton(NxButton.MENU)
        assertTrue(ContextKind.PLAY_FROM_START !in menuKinds(state))
    }

    // The hint bar is text only on a touch-only screen, so Layouts → Button hints hides it there too.
    @Test fun hints_hidden_in_settings_are_hidden_on_a_touch_only_screen_too() = runTest {
        val state = ndsList(MemorySettings(ContentRef("Home")).apply { menuButtonHints = false }, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onFooterMode(FooterMode.BUTTONS)                           // no controller, no pad
        assertFalse(state.launcherChrome().buttonHints)
    }

    @Test fun a_home_game_with_a_save_offers_play_from_start() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Super Nintendo (SFC)"), "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario Kart (USA).sfc")),
        )
        val data = FakeUserData(
            recents = listOf(Recent("/Roms/Super Nintendo (SFC)/Super Mario Kart (USA).sfc")),
            resumable = mapOf(("SFC" to "Super Mario Kart (USA).sfc") to ResumeInfo(3)),
        )
        val runner = RecordingRunner()
        val state = AppState(
            AppDeps(MemorySettings(ContentRef("Home")), src, runner, NoopPicker(), data, compute = UnconfinedTestDispatcher(testScheduler)),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load(); advanceUntilIdle()
        state.selectHome { it is MainRow.Continue }
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.PLAY_FROM_START, ContextKind.PIN), menuKinds(state))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertNull(runner.launched.single().resumeSlot)
    }

    // Layouts → Recent / Search / Netplay hint. On the main menu (no hint bar) Netplay always leads a game's menu; a hidden
    // Recent or Search hint is an icon, never a menu item.
    @Test fun netplay_is_in_the_main_menus_game_menu_recent_and_search_never_are() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Super Nintendo (SFC)"), "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario Kart (USA).sfc")),
        )
        suspend fun homeMenu(configure: MemorySettings.() -> Unit): List<ContextKind> {
            val data = FakeUserData(recents = listOf(Recent("/Roms/Super Nintendo (SFC)/Super Mario Kart (USA).sfc")))
            val state = AppState(
                AppDeps(MemorySettings(ContentRef("Home")).apply(configure), src, RecordingRunner(), NoopPicker(), data, compute = UnconfinedTestDispatcher(testScheduler), netplay = com.nxredux.mobile.netplay.FakeNetplayPlatform()),
                CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
            )
            state.load(); advanceUntilIdle()
            state.selectHome { it is MainRow.Continue }
            state.onButton(NxButton.MENU)
            return menuKinds(state)
        }
        for (configure in listOf<MemorySettings.() -> Unit>({}, { menuButtonHints = false }, { menuButtonHints = true }, { showNetplayHint = false })) {
            assertEquals(listOf(ContextKind.NETPLAY, ContextKind.PIN), homeMenu(configure))
        }
    }

    // The Games tab is the main menu too and has no hint bar: Netplay leads its game's menu, once, whatever the hints.
    @Test fun netplay_leads_the_games_tabs_game_menu_whatever_the_hints() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Super Nintendo (SFC)"), "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario Kart (USA).sfc")),
        )
        suspend fun tabMenu(configure: MemorySettings.() -> Unit): List<ContextKind> {
            val state = AppState(
                AppDeps(MemorySettings(ContentRef("Home")).apply(configure), src, RecordingRunner(), NoopPicker(), NoUserData, compute = UnconfinedTestDispatcher(testScheduler), netplay = com.nxredux.mobile.netplay.FakeNetplayPlatform()),
                CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
            )
            state.load(); advanceUntilIdle()
            state.selectTab(1); state.gamesTab()
            state.onButton(NxButton.MENU)
            return menuKinds(state)
        }
        for (configure in listOf<MemorySettings.() -> Unit>({ menuButtonHints = true }, { menuButtonHints = false }, { showNetplayHint = false })) {
            val kinds = tabMenu(configure)
            assertEquals(ContextKind.NETPLAY, kinds.first(), kinds.toString())
            assertEquals(1, kinds.count { it == ContextKind.NETPLAY }, kinds.toString())
        }
    }

    // Recent and Search are always icons, so Title and hints has no rows for them; without netplay, no hint rows at all.
    @Test fun title_and_hints_has_no_recent_or_search_rows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuButtonHints = true }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_TITLE_HINTS)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(listOf(SettingsKind.PAGE_TITLE, SettingsKind.BUTTON_HINTS), rows.map { it.kind }.filter { it != SettingsKind.RESET_DEFAULTS })
    }

    @Test fun a_on_a_game_without_a_save_plays_from_the_start() = runTest {
        val runner = RecordingRunner()
        val state = stateWith(FakeUserData(), runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GB" })   // Game Boy
        assertEquals(ResumeInfo.NONE, state.resumeInfo.value)
        state.onButton(NxButton.A)
        assertNull(runner.launched.single().resumeSlot)
    }

    @Test fun select_opens_switcher_with_resumable_recents_and_a_resumes() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(
            recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb"), Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("NDS" to "Mario Kart DS.nds") to ResumeInfo(2)),
        )
        val state = stateWith(data, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.SELECT)
        val sw = assertIs<Screen.Switcher>(state.screen.value)
        assertEquals(listOf("Tetris.gb", "Mario Kart DS.nds"), sw.entries.map { it.game.fileName })
        state.onButton(NxButton.RIGHT)
        assertEquals(1, assertIs<Screen.Switcher>(state.screen.value).index)
        state.onButton(NxButton.RIGHT)   // no wrap
        assertEquals(1, assertIs<Screen.Switcher>(state.screen.value).index)
        state.onButton(NxButton.A)
        assertEquals(2, runner.launched.single().resumeSlot)
        assertEquals("Mario Kart DS.nds", runner.launched.single().fileName)
        val nav = state.nav.value
        assertIs<Screen.Switcher>(state.screen.value)         // up while the game opens over it
        state.onBackground()
        assertIs<Screen.Switcher>(state.screen.value)         // and through the game
        assertEquals(nav, state.nav.value)                    // no slide
        assertEquals("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds", data.recents.first().path)
    }

    @Test fun save_on_quit_off_keeps_every_recent_in_the_switcher_and_a_starts_hidden_ones_fresh() = runTest {
        val runner = RecordingRunner()
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = MemorySettings(ContentRef("Home")).apply { saveOnQuit = false }
        val fake = FakeUserData(
            recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb"), Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("NDS" to "Mario Kart DS.nds") to ResumeInfo(2)),
        )
        val data = AutoSlotGate(fake) { settings.saveOnQuit }
        val state = AppState(AppDeps(settings, source, runner, NoopPicker(), data, recents = RecentsRecorder(data, scope).also { runner.menu = it }, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)
        state.load()
        state.onButton(NxButton.SELECT)
        val sw = assertIs<Screen.Switcher>(state.screen.value)
        assertEquals(listOf("Tetris.gb", "Mario Kart DS.nds"), sw.entries.map { it.game.fileName })
        assertFalse(sw.entries[0].resume.canResume)                    // its hidden state ignored: A Start
        state.onButton(NxButton.A)
        assertNull(runner.launched.single().resumeSlot)
    }

    @Test fun a_resumes_off_starts_switcher_games_fresh_and_on_resumes_them() = runTest {
        for (aResumes in listOf(false, true)) {
            val runner = RecordingRunner()
            val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
            val settings = MemorySettings(ContentRef("Home")).apply { this.aResumes = aResumes }
            val data = FakeUserData(
                recents = listOf(Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")),
                resumable = mapOf(("NDS" to "Mario Kart DS.nds") to ResumeInfo(2, "file:///mk.2.bmp")),
            )
            val state = AppState(AppDeps(settings, source, runner, NoopPicker(), data, recents = RecentsRecorder(data, scope).also { runner.menu = it }, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)
            state.load()
            state.onButton(NxButton.SELECT)
            val entry = assertIs<Screen.Switcher>(state.screen.value).entries.single()
            assertEquals("file:///mk.2.bmp", entry.resume.previewPath)    // its picture stays either way
            assertEquals(if (aResumes) "Resume" else "Start", switcherHints(entry).single { it.button == NxButton.A }.label)
            state.onButton(NxButton.A)
            val launched = runner.launched.single()
            assertEquals(if (aResumes) 2 else null, launched.resumeSlot)
            assertEquals(!aResumes, launched.fresh)
        }
    }

    // A game whose core keeps no state comes back where it was on A: not a fresh start, which would lose its progress.
    @Test fun a_on_a_game_without_a_state_may_bring_back_the_suspended_game() = runTest {
        val runner = RecordingRunner()
        val state = ndsList(MemorySettings(ContentRef("Home")), runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)), save = false)
        state.onButton(NxButton.A)
        assertNull(runner.launched.single().resumeSlot)
        assertFalse(runner.launched.single().fresh)
    }

    @Test fun both_off_keeps_stateless_recents_in_the_switcher_and_starts_them_fresh() = runTest {
        val runner = RecordingRunner()
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = MemorySettings(ContentRef("Home")).apply { aResumes = false; saveOnQuit = false }
        val fake = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")))
        val data = AutoSlotGate(fake) { settings.saveOnQuit }
        val state = AppState(AppDeps(settings, source, runner, NoopPicker(), data, recents = RecentsRecorder(data, scope).also { runner.menu = it }, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)
        state.load()
        state.onButton(NxButton.SELECT)
        val entry = assertIs<Screen.Switcher>(state.screen.value).entries.single()
        assertEquals("Start", switcherHints(entry).single { it.button == NxButton.A }.label)
        state.onButton(NxButton.A)
        assertTrue(runner.launched.single().fresh)
    }

    @Test fun play_from_start_never_brings_back_the_suspended_game() = runTest {
        val runner = RecordingRunner()
        val state = ndsList(MemorySettings(ContentRef("Home")).apply { menuButtonHints = false }, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onButton(NxButton.MENU)
        assertEquals(ContextKind.PLAY_FROM_START, menuKinds(state).first())
        state.onButton(NxButton.A)
        assertTrue(runner.launched.single().fresh)
    }

    @Test fun save_on_quit_on_keeps_only_resumable_recents_in_the_switcher() = runTest {
        val data = FakeUserData(
            recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb"), Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")),
            resumable = mapOf(("NDS" to "Mario Kart DS.nds") to ResumeInfo(2)),
        )
        val state = stateWith(data, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.SELECT)
        assertEquals(listOf("Mario Kart DS.nds"), assertIs<Screen.Switcher>(state.screen.value).entries.map { it.game.fileName })
    }

    // A game resumed from the switcher ends back on the switcher (the menu comes to the front again), its game first
    // as the latest recent; the page under it is the one the switcher opened over.
    @Test fun quitting_a_game_resumed_from_the_switcher_returns_to_the_switcher() = runTest {
        val data = FakeUserData(
            recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb"), Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("NDS" to "Mario Kart DS.nds") to ResumeInfo(2)),
        )
        val state = stateWith(data, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GB" })
        val list = assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        state.onButton(NxButton.RIGHT)
        state.onButton(NxButton.A); advanceUntilIdle()
        val nav = state.nav.value
        state.onBackground()
        assertIs<Screen.Switcher>(state.screen.value)                    // up under the game the whole time
        state.onForeground(); advanceUntilIdle()                         // the game quit: the menu is back
        assertEquals(nav, state.nav.value)                               // the switcher was there already: no slide
        val sw = assertIs<Screen.Switcher>(state.screen.value)
        assertEquals("Mario Kart DS.nds", sw.entries[sw.index].game.fileName)
        state.onButton(NxButton.B); advanceUntilIdle()
        assertEquals(list.source, assertIs<Screen.Games>(state.screen.value).source)
        state.onForeground(); advanceUntilIdle()                         // only once
        assertIs<Screen.Games>(state.screen.value)
    }

    // The menu never went to the background under the game (it is on a second display): the switcher left up closes
    // when the game ends, then comes back as after any switcher game, over the page it opened from.
    @Test fun a_switcher_left_up_under_a_game_on_another_display_comes_back_over_its_page() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val runner = RecordingRunner()
        val state = stateWith(data, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GB" })
        val list = assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        assertIs<Screen.Switcher>(state.screen.value)                    // still up: no onBackground came
        state.onForeground(); advanceUntilIdle()                         // the game ended
        assertIs<Screen.Switcher>(state.screen.value)                    // the switcher again, read afresh
        state.onButton(NxButton.B); advanceUntilIdle()
        assertEquals(list.source, assertIs<Screen.Games>(state.screen.value).source)
        state.onBackground(); assertIs<Screen.Games>(state.screen.value)   // nothing left to close
    }

    // Over the main menu too: the switcher comes back over the tab it opened from.
    @Test fun the_switcher_comes_back_over_the_main_menu() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val state = stateWith(data, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        state.onButton(NxButton.A); advanceUntilIdle()
        state.onForeground(); advanceUntilIdle()
        assertIs<Screen.Switcher>(state.screen.value)
        state.onButton(NxButton.B); advanceUntilIdle()
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
    }

    // Home while the resumed game runs (launcher mode) lands on Home, and the switcher does not come back later.
    @Test fun home_during_a_switcher_game_drops_the_return() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val state = stateWith(data, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        state.onButton(NxButton.A); advanceUntilIdle()
        state.goHome(); state.onForeground(); advanceUntilIdle()
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
    }

    // Home's intent can arrive after the menu's start: the switcher that start reopens gives way to Home.
    @Test fun home_right_after_the_return_still_lands_on_home() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val state = stateWith(data, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        state.onButton(NxButton.A); advanceUntilIdle()
        state.onForeground(); state.goHome(); advanceUntilIdle()
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        state.onForeground(); advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
    }

    /** The switcher return as the runner keeps it on disk: set by a switcher launch, read by a menu started afresh. */
    private class MemorySwitcherMark(var set: Boolean = false) : com.nxredux.mobile.runner.SwitcherReturnMark {
        override fun switcherReturn() = set
        override fun clearSwitcherReturn() { set = false }
    }

    private fun stateWithMark(userData: FakeUserData, runner: RecordingRunner, scope: CoroutineScope, mark: MemorySwitcherMark) =
        AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, NoopPicker(), userData, recents = RecentsRecorder(userData, scope).also { runner.menu = it },
            compute = scope.coroutineContext[ContinuationInterceptor]!!, switcherReturns = mark), scope)

    // The menu process ended while a game resumed from the switcher ran: the menu started again opens the switcher once
    // its first screen has loaded, and only once.
    @Test fun a_menu_started_afresh_after_a_switcher_game_opens_the_switcher() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val mark = MemorySwitcherMark(set = true)
        val state = stateWithMark(data, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), mark)
        state.onForeground(); advanceUntilIdle()   // the menu's start, before its load: the return waits
        state.load(); advanceUntilIdle()
        assertIs<Screen.Switcher>(state.screen.value)
        assertFalse(mark.set)
        state.onButton(NxButton.B); advanceUntilIdle()
        state.onForeground(); advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
    }

    // The runner keeps the mark for a switcher launch; Home over that game drops it on disk too.
    @Test fun a_switcher_launch_is_marked_and_home_clears_the_mark() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val runner = RecordingRunner()
        val mark = MemorySwitcherMark()
        val state = stateWithMark(data, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)), mark)
        state.load(); advanceUntilIdle()
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        state.onButton(NxButton.A); advanceUntilIdle()
        assertTrue(runner.launched.single().fromSwitcher)
        mark.set = true   // as the runner writes it
        state.goHome(); advanceUntilIdle()
        assertFalse(mark.set)
    }

    // A game started from a list (not the switcher) ends on that list.
    @Test fun a_list_launch_does_not_open_the_switcher_on_return() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val state = stateWith(data, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GB" })
        state.onButton(NxButton.A); advanceUntilIdle()
        state.onForeground(); advanceUntilIdle()
        assertIs<Screen.Games>(state.screen.value)
    }

    @Test fun the_switcher_list_moves_on_up_and_down_wrapping_a_fresh_press_and_ignores_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { switcherLayout = com.nxredux.mobile.settings.SwitcherLayout.LIST }
        val runner = RecordingRunner()
        val data = FakeUserData(
            recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb"), Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("NDS" to "Mario Kart DS.nds") to ResumeInfo(2)),
        )
        val state = state(settings, runner = runner, data = data)
        state.load()
        state.onButton(NxButton.SELECT)
        fun index() = assertIs<Screen.Switcher>(state.screen.value).index
        assertTrue(assertIs<Screen.Switcher>(state.screen.value).list)
        state.onButton(NxButton.RIGHT); assertEquals(0, index())   // the List has no LEFT/RIGHT
        state.onButton(NxButton.UP); assertEquals(1, index())      // a fresh press wraps
        state.onButton(NxButton.DOWN, repeat = true); assertEquals(1, index())   // a held one stops at the end
        state.onButton(NxButton.DOWN); assertEquals(0, index())
        state.selectSwitcherRow(1); assertEquals(1, index())       // a row tap
        state.onButton(NxButton.A)
        assertEquals("Mario Kart DS.nds", runner.launched.single().fileName)
    }

    @Test fun the_switcher_list_labels_same_name_games_as_a_merged_list_and_extra_copies_by_folder() {
        fun e(tag: String, file: String, name: String, subtitle: String? = null) = SwitcherEntry(
            SystemFolder(tag, tag, null, emptyList()),
            GameEntry(ContentRef(file), file, name, folder = ContentRef(tag), sourceId = "home", relativeDir = "", subtitle = subtitle), ResumeInfo(1),
        )
        val rows = switcherListRows(listOf(
            e("FC", "Tetris.nes", "Tetris"), e("GB", "Tetris.gb", "Tetris"),          // different files, different tags
            e("GBA", "Zelda.gba", "Zelda"), e("GBA", "Zelda.gba", "Zelda", subtitle = "Extra"),   // one file twice: its folder tells
            e("NDS", "Mario.nds", "Mario"),
        ))
        assertEquals(listOf("Tetris.nes (FC)", "Tetris.gb (GB)", "Zelda", "Zelda", "Mario"), rows.map { it.label })   // the stems collide: whole file names
        assertEquals(listOf(null, null, null, "Extra", null), rows.map { it.secondary })
    }

    @Test fun a_tap_selects_a_switcher_list_row_but_not_a_full_screen_one() = runTest {
        val data = FakeUserData(
            recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb"), Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("NDS" to "Mario Kart DS.nds") to ResumeInfo(2)),
        )
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, data = data)
        state.load()
        state.onButton(NxButton.SELECT)
        val menuSelection = state.selection.value
        state.selectSwitcherRow(1); assertEquals(0, assertIs<Screen.Switcher>(state.screen.value).index)   // Full screen: no rows
        state.onButton(NxButton.B)
        settings.switcherLayout = com.nxredux.mobile.settings.SwitcherLayout.LIST
        state.onButton(NxButton.SELECT)
        state.selectSwitcherRow(1); assertEquals(1, assertIs<Screen.Switcher>(state.screen.value).index)
        state.selectSwitcherRow(5); assertEquals(1, assertIs<Screen.Switcher>(state.screen.value).index)   // out of range: kept
        assertEquals(menuSelection, state.selection.value)   // the menu's selection under it is untouched
    }

    @Test fun game_switcher_layout_cycles_full_screen_and_list() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val i = state.selectLayoutsRow(SettingsKind.SWITCHER_LAYOUT)
        assertEquals("Full screen", state.layoutsRows()[i].secondary)
        assertTrue(settingsNxRow(state.layoutsRows()[i]).cycleable)
        state.padStep(NxButton.RIGHT); assertEquals(com.nxredux.mobile.settings.SwitcherLayout.LIST, settings.switcherLayout)
        state.padStep(NxButton.RIGHT); assertEquals(com.nxredux.mobile.settings.SwitcherLayout.FULL, settings.switcherLayout)
        state.padStep(NxButton.LEFT); assertEquals("List", state.layoutsRows()[i].secondary)
    }

    @Test fun switcher_hides_unresolvable_and_non_resumable_recents() = runTest {
        val data = FakeUserData(
            recents = listOf(
                Recent("/Roms/Game Boy (GB)/Gone.gb"),                // ROM deleted
                Recent("/Roms/Missing (MS)/x.gb"),                     // system folder gone
                Recent("/Roms/Commodore 64 (C64)/Boulder Dash 2.chd"),       // no core
                Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds"),   // not resumable
                Recent("/Roms/Game Boy (GB)/Tetris.gb"),
            ),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(0), ("GB" to "Gone.gb") to ResumeInfo(9)),
        )
        val state = stateWith(data, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.SELECT)
        assertEquals(listOf("Tetris.gb"), assertIs<Screen.Switcher>(state.screen.value).entries.map { it.game.fileName })
        assertEquals(5, data.recents.size)   // hidden, not deleted
    }

    @Test fun remove_last_entry_shows_empty_state_and_b_returns() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val twoGames = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Dr. Mario.gb", "Tetris.gb")))
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), twoGames, RecordingRunner(), NoopPicker(), data, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GB" })
        state.select(1)
        state.onButton(NxButton.SELECT)
        state.onButton(NxButton.Y)
        state.onButton(NxButton.A)                          // confirm
        val sw = assertIs<Screen.Switcher>(state.screen.value)
        assertTrue(sw.entries.isEmpty())
        assertEquals(0, sw.index)
        assertTrue(data.recents.isEmpty())
        state.onButton(NxButton.B)
        assertIs<Screen.Games>(state.screen.value)          // back to where SELECT was pressed
        assertEquals(1, state.selection.value.index)        // games selection restored
        state.onButton(NxButton.SELECT)
        state.onButton(NxButton.SELECT)                     // SELECT also closes
        assertIs<Screen.Games>(state.screen.value)
    }

    @Test fun switcher_resolves_recents_without_listing_system_folders() = runTest {
        var listingAllowed = true
        val guarded = object : RomsSource by source {
            override suspend fun listChildren(dir: ContentRef): List<Entry> {
                check(listingAllowed) { "switcher listed ${dir.value}" }
                return source.listChildren(dir)
            }
            override suspend fun child(dir: ContentRef, name: String): Entry? = source.child(dir, name)
        }
        val data = FakeUserData(
            recents = listOf(Recent("/Roms/Game Boy (GB)/Gone.gb"), Recent("/Roms/Game Boy (GB)/Tetris.gb"), Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("GB" to "Gone.gb") to ResumeInfo(9), ("NDS" to "Mario Kart DS.nds") to ResumeInfo(1)),
        )
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), guarded, RecordingRunner(), NoopPicker(), data, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        listingAllowed = false
        state.onButton(NxButton.SELECT)
        val sw = assertIs<Screen.Switcher>(state.screen.value)
        assertEquals(listOf("Tetris.gb", "Mario Kart DS.nds"), sw.entries.map { it.game.fileName })   // Gone.gb hidden
        assertEquals(ContentRef("Home/Roms/Game Boy (GB)/Tetris.gb"), sw.entries[0].game.ref)
        assertEquals(3, data.recents.size)                  // hidden, not deleted
        assertNull(state.error.value)
    }

    private fun twoRecents() = FakeUserData(
        recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb"), Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")),
        resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("NDS" to "Mario Kart DS.nds") to ResumeInfo(2)),
    )

    @Test fun y_asks_before_removing_and_b_or_select_cancels() = runTest {
        val data = twoRecents()
        val runner = RecordingRunner()
        val state = stateWith(data, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.SELECT)
        state.onButton(NxButton.RIGHT)
        state.onButton(NxButton.Y)
        var sw = assertIs<Screen.Switcher>(state.screen.value)
        assertTrue(sw.confirmRemove)
        assertEquals(2, sw.entries.size)                    // nothing removed yet
        state.onButton(NxButton.LEFT)                       // ignored while confirming
        state.onButton(NxButton.X)
        assertEquals(1, assertIs<Screen.Switcher>(state.screen.value).index)
        state.onButton(NxButton.B)
        sw = assertIs<Screen.Switcher>(state.screen.value)
        assertTrue(!sw.confirmRemove)
        assertEquals(1, sw.index)                           // same entry still highlighted
        assertEquals(2, sw.entries.size)
        assertEquals(2, data.recents.size)                  // recent.txt untouched
        state.onButton(NxButton.Y)
        state.onButton(NxButton.SELECT)                     // SELECT cancels too (does not close the switcher)
        sw = assertIs<Screen.Switcher>(state.screen.value)
        assertTrue(!sw.confirmRemove)
        state.onButton(NxButton.Y)
        assertTrue(state.back())                            // system back dismisses the confirm first
        assertIs<Screen.Switcher>(state.screen.value).let { assertTrue(!it.confirmRemove) }
        assertTrue(runner.launched.isEmpty())
        assertEquals(2, data.recents.size)
    }

    @Test fun a_in_the_confirm_removes_and_writes_recents() = runTest {
        val data = twoRecents()
        val runner = RecordingRunner()
        val state = stateWith(data, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.SELECT)
        state.onButton(NxButton.Y)
        state.onButton(NxButton.A)
        val sw = assertIs<Screen.Switcher>(state.screen.value)
        assertTrue(!sw.confirmRemove)
        assertEquals(listOf("Mario Kart DS.nds"), sw.entries.map { it.game.fileName })
        assertEquals(listOf(Recent("/Roms/Nintendo DS (NDS)/Mario Kart DS.nds")), data.recents)
        assertTrue(runner.launched.isEmpty())               // A confirmed the removal, did not resume
    }

    @Test fun y_on_an_empty_switcher_does_nothing() = runTest {
        val state = stateWith(FakeUserData(), RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.SELECT)
        state.onButton(NxButton.Y)
        val sw = assertIs<Screen.Switcher>(state.screen.value)
        assertTrue(sw.entries.isEmpty() && !sw.confirmRemove)
    }

    /** readRecents suspends, so input can arrive while the switcher / a launch is still loading. */
    private class SlowUserData(
        var recents: List<Recent> = emptyList(),
        val resumable: Map<Pair<String, String>, ResumeInfo> = emptyMap(),
    ) : UserDataStore {
        var reads = 0
        override suspend fun readRecents(): List<Recent> { reads++; delay(100); return recents }
        override suspend fun writeRecents(list: List<Recent>) { recents = list }
        override suspend fun readPins(): List<Shortcut> = emptyList()
        override suspend fun writePins(list: List<Shortcut>) = true
        override suspend fun readHidden(): List<String> = emptyList()
        override suspend fun writeHidden(list: List<String>) = true
        override suspend fun resumeInfo(tag: String, fileName: String) = resumable[tag to fileName] ?: ResumeInfo.NONE
    }

    private fun slowState(data: SlowUserData, runner: RecordingRunner, scope: CoroutineScope) =
        AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, NoopPicker(), data, recents = RecentsRecorder(data, scope).also { runner.menu = it }, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)

    private val tetrisResumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9))

    /** Counts the main menu's row builds: each one reads the pins once, and the read takes a while. */
    private class CountingPinsData(val recents: List<Recent> = emptyList()) : UserDataStore {
        var pinReads = 0
        override suspend fun readRecents(): List<Recent> = recents
        override suspend fun writeRecents(list: List<Recent>) {}
        override suspend fun readPins(): List<Shortcut> { pinReads++; delay(100); return emptyList() }
        override suspend fun writePins(list: List<Shortcut>) = true
        override suspend fun readHidden(): List<String> = emptyList()
        override suspend fun writeHidden(list: List<String>) = true
        override suspend fun resumeInfo(tag: String, fileName: String) = ResumeInfo.NONE
    }

    @Test fun a_burst_of_returns_rebuilds_the_main_rows_once_plus_one_for_those_mid_build() = runTest {
        val data = CountingPinsData(listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")))
        val runner = RecordingRunner()
        val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, NoopPicker(), data, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)
        state.load(); advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
        val before = data.pinReads
        repeat(5) { state.onForeground() }
        advanceUntilIdle()
        assertEquals(before + 2, data.pinReads)   // the first trigger's build, then one for the four that came during it
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun select_twice_while_loading_opens_one_switcher() = runTest {
        val data = SlowUserData(listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), tetrisResumable)
        val state = slowState(data, RecordingRunner(), CoroutineScope(StandardTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        val before = data.reads                             // the main menu reads recents for its Recently Played row
        state.onButton(NxButton.SELECT)
        state.onButton(NxButton.SELECT)                     // still loading: ignored
        advanceUntilIdle()
        assertEquals(before + 1, data.reads)
        assertEquals(listOf("Tetris.gb"), assertIs<Screen.Switcher>(state.screen.value).entries.map { it.game.fileName })
        state.onButton(NxButton.B)
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun back_while_switcher_loads_cancels_it() = runTest {
        val data = SlowUserData(listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), tetrisResumable)
        val state = slowState(data, RecordingRunner(), CoroutineScope(StandardTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.onConsoles()
        state.onButton(NxButton.DOWN)                       // Nintendo DS
        state.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.SELECT)
        state.onButton(NxButton.B)                          // back to Systems before the switcher loads
        advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(1, state.selection.value.index)        // systems selection restored
    }

    @Test fun a_twice_launches_once() = runTest {
        val runner = RecordingRunner()
        val data = SlowUserData()
        val state = slowState(data, runner, CoroutineScope(StandardTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.select(assertIs<Screen.Systems>(state.screen.value).systems.indexOfFirst { it.tag == "GB" })
        state.onButton(NxButton.A); advanceUntilIdle()      // Game Boy
        state.onButton(NxButton.A)
        state.onButton(NxButton.A)                          // launch still in flight: ignored
        advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        assertEquals(listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb", "Tetris")), data.recents)
        state.onButton(NxButton.A); advanceUntilIdle()      // after it completes, launching works again
        assertEquals(2, runner.launched.size)
    }

    private fun TestScope.state(settings: MemorySettings, src: RomsSource = source, picker: NoopPicker = NoopPicker(), runner: RecordingRunner = RecordingRunner(), data: UserDataStore = NoUserData, store: LibraryIndexStore = MemoryLibraryIndexStore(), now: (() -> Long)? = null, gameTime: GameTimeData? = null, calendar: LocalCalendar = FixedOffsetCalendar(), launcher: AppLauncher? = null, rumblePreview: (GameRumble) -> Unit = {}, skinEditor: SkinEditorLauncher? = null, saveTransfer: SaveTransfer? = null, allFiles: AllFilesAccess? = null, mic: com.nxredux.mobile.runner.MicAccess? = null, localFiles: LocalFiles? = null, notifications: NotificationAccess? = null, builtInSecond: () -> Boolean = { false }, ownKeyboard: Boolean = false, onSecond: () -> Boolean = { false }, topFacts: TopFactsPlatform? = null, linkRomCache: com.nxredux.mobile.netplay.cablelink.LinkRomCache? = null, gpuDrivers: GpuDriverStore? = null, biosIntake: com.nxredux.mobile.bios.BiosIntake? = null, screenRotates: () -> Boolean = { true }, windowPx: () -> Pair<Int, Int>? = { null }, n3dsDownloadPlay: Boolean = false) =
        AppState(AppDeps(settings, src, runner, picker, data, n3dsDownloadPlay = n3dsDownloadPlay, gpuDrivers = gpuDrivers, topFacts = topFacts, ownKeyboard = ownKeyboard, promptOnSecondDisplay = onSecond, recents = RecentsRecorder(data, CoroutineScope(UnconfinedTestDispatcher(testScheduler))).also { runner.menu = it }, indexStore = store, now = now, gameTime = gameTime, compute = UnconfinedTestDispatcher(testScheduler), calendar = calendar, launcher = launcher, rumblePreview = rumblePreview, skinEditor = skinEditor, saveTransfer = saveTransfer, biosIntake = biosIntake, allFilesAccess = allFiles, micAccess = mic, linkRomCache = linkRomCache, localFiles = localFiles, notificationAccess = notifications, builtInSecondScreen = builtInSecond, screenRotates = screenRotates, windowPx = windowPx), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

    /** What a scan of [src] for [settings] stores, built without an AppState (so without the skeleton). */
    private suspend fun scannedIndex(settings: MemorySettings, src: RomsSource = source): LibraryIndex =
        LibraryScanner(src, Sidecars(src, MemorySidecarStore()) { settings.treeRef }).scan(settings.treeRef!!, settings.extraFolders, settings.defaultTags)

    private fun List<String>.listings() = filter { it.startsWith("listChildren:") }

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
        val picker = NoopPicker()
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
        val picker = NoopPicker()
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
        val picker = NoopPicker()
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
        val picker = NoopPicker()
        val throwing = object : RomsSource by source {
            override suspend fun listChildren(dir: ContentRef): List<Entry> = if (dir.value == "sd/Gone") throw IllegalArgumentException("gone") else source.listChildren(dir)
        }
        val state = state(settings, throwing, picker)
        state.load()
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
        assertEquals(listOf(ContentRef("sd/Gone")), picker.forgotten)
        assertEquals("Lost access to Gone; add it again in Tools → Settings → Library", state.notice.value)
        state.onButton(NxButton.DOWN)
        assertNull(state.notice.value)
    }

    /**
     * [src] with "sd/Loose" and "Home" on removable cards: an unmounted card lists as the provider answers for it (no
     * root row, so "Folder no longer exists", as for a deleted folder) and reports itself offline. [looseLag] /
     * [homeLag]: that many more listings fail the same way once mounted (the provider's roots lag the mount) while the
     * card no longer reports offline. [hold]: isOffline waits for it (a slow platform check).
     */
    private class CardSource(private val src: RomsSource, var looseMounted: Boolean = true, var homeMounted: Boolean = true) : RomsSource by src {
        var looseLag = 0
        var homeLag = 0
        var hold: CompletableDeferred<Unit>? = null
        private fun loose(ref: ContentRef) = ref.value.startsWith("sd/Loose")
        private fun home(ref: ContentRef) = ref.value.startsWith("Home")
        private fun out(ref: ContentRef) = (!looseMounted && loose(ref)) || (!homeMounted && home(ref))
        private fun lagging(ref: ContentRef) = (loose(ref) && looseLag > 0) || (home(ref) && homeLag > 0)
        override suspend fun listChildren(dir: ContentRef): List<Entry> {
            if (out(dir)) throw IllegalArgumentException("Folder no longer exists")
            if (lagging(dir)) {
                if (loose(dir)) looseLag-- else homeLag--
                throw IllegalArgumentException("Folder no longer exists")
            }
            return src.listChildren(dir)
        }
        override suspend fun child(dir: ContentRef, name: String): Entry? = if (out(dir) || lagging(dir)) null else src.child(dir, name)
        override suspend fun isOffline(tree: ContentRef): Boolean { hold?.await(); return out(tree) }
    }

    private fun gbaCount(st: AppState) = assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" }.gameCount

    @Test fun an_extra_on_an_unmounted_card_keeps_its_grant_and_its_games_return_once_it_is_back() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source)
        val picker = NoopPicker()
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
        val picker = NoopPicker()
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
        assertEquals("Lost access to Loose; add it again in Tools → Settings → Library", st.notice.value)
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
        val picker = NoopPicker()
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
        assertEquals("Lost access to Gone; add it again in Tools → Settings → Library. Loose is not available.", st.notice.value)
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

    private fun libraryRow(st: AppState, kind: SettingsKind) = assertIs<Screen.Settings>(st.screen.value).rows.first { it.kind == kind }

    /** The open Settings page's first [kind] row's index. */
    private fun rowIndex(st: AppState, kind: SettingsKind) = assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == kind }.also { assertTrue(it >= 0, "no $kind") }

    /** The open Settings page's rows the selection lands on, by kind (Library's group labels and gaps left out). */
    private fun selectableKinds(st: AppState) = assertIs<Screen.Settings>(st.screen.value).rows.filter { it.selectable }.map { it.kind }

    private fun pickRow(st: AppState, label: String) {
        val s = assertIs<Screen.FilePicker>(st.screen.value)
        val at = s.rows.indexOfFirst { it.label == label }
        assertTrue(at >= 0, "no $label in ${s.rows.map { it.label }}")
        st.select(at); st.onButton(NxButton.A)
    }

    private fun localFiles() = FakeLocalFiles(dirs = listOf("/storage/emulated/0/NXRedux", "/storage/emulated/0/Loose"))

    @Test fun with_all_files_access_first_setup_picks_a_file_home_in_the_list_picker() = runTest {
        val settings = MemorySettings().apply { allFilesAsked = true }
        val picker = NoopPicker()
        val st = state(settings, fileSource(), picker = picker, allFiles = FakeAllFilesAccess(isGranted = true), localFiles = localFiles())
        st.load()
        assertIs<Screen.PickFolder>(st.screen.value)
        st.onButton(NxButton.A)                                   // Pick folder
        assertEquals(0, picker.picks)                             // not Android's picker
        pickRow(st, "NXRedux"); pickRow(st, "Use NXRedux")          // one storage: the picker opens in it
        assertEquals(fileHome, settings.treeRef)
        assertIs<Screen.FolderSummary>(st.screen.value)           // setHome saw first setup: its next step (the home holds games)
    }

    // Pad skin On: the skin is round every page after setup, the tools (Settings among them) too; Off: none anywhere.
    @Test fun the_pad_skin_shows_on_the_menu_and_every_tool() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { padSkin = true }
        val state = state(settings)
        state.load()
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(true, state.menuPadShown())                           // the menu
        state.openSettingsMenu()
        assertEquals(true, state.menuPadShown())                           // Tools → Settings
        for (section in listOf(SettingsSection.LIBRARY, SettingsSection.EMULATORS, SettingsSection.MAIN_MENU, SettingsSection.LAYOUT_HOME, SettingsSection.SYSTEM,
            SettingsSection.CONTROLS, SettingsSection.BUTTON_LAYOUT, SettingsSection.APPEARANCE)) {
            state.openSettings(section)
            assertEquals(true, state.menuPadShown(), "$section")
        }
        settings.padSkin = false
        state.openSettings(SettingsSection.CONTROLS)
        assertEquals(false, state.menuPadShown())                          // off is off there too
    }

    // First setup's in-app folder picker is before onboarding asks about the menu pad: no pad there either.
    @Test fun the_menu_pad_stays_hidden_in_first_setups_folder_picker() = runTest {
        val settings = MemorySettings().apply { allFilesAsked = true; onboardingDone = null; padSkin = true }
        val st = state(settings, fileSource(), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = localFiles())
        st.load()
        st.getStarted()                                   // Get started
        st.onButton(NxButton.A)                                   // Pick folder
        assertIs<Screen.FilePicker>(st.screen.value)
        assertEquals(false, st.menuPadShown())
        pickRow(st, "NXRedux")                                    // one storage: the picker opens in it
        assertEquals(false, st.menuPadShown())
    }

    @Test fun b_out_of_the_picker_returns_to_the_pick_screen_with_nothing_set() = runTest {
        val settings = MemorySettings().apply { allFilesAsked = true }
        val st = state(settings, fileSource(), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = localFiles())
        st.load()
        st.onButton(NxButton.A)
        assertTrue(st.back())                                     // the volume list: cancel
        assertIs<Screen.PickFolder>(st.screen.value)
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
        val picker = NoopPicker()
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

    private val accessOff = "All files access is off. Turn it on in Settings → Library → All files access, or pick the home folder again."
    private val tree = "content://com.android.externalstorage.documents/tree/"
    private val fileHome = FileRefs.of("/storage/emulated/0/NXRedux")

    /** [fileHome] with one GB game and a Loose folder beside it, keyed as FileRomsSource's refs are. */
    private fun fileSource(extra: Map<String, List<String>> = emptyMap()) = FakeRomsSource(
        dirs = mapOf(
            fileHome.value to listOf("Roms"),
            "${fileHome.value}/Roms" to listOf("Game Boy (GB)"),
            "${fileHome.value}/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "file:///storage/emulated/0/Loose" to listOf("Kirby.gba"),
        ) + extra,
    )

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
        val picker = NoopPicker()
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
        val picker = NoopPicker()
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
        val picker = NoopPicker()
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

    // --- All files access ---

    // First setup's All files step: B goes back to the text size question, its Skip row on to the home pick.
    @Test fun b_on_the_all_files_step_goes_back_to_the_text_size_and_skip_goes_on() = runTest {
        val access = FakeAllFilesAccess(declared = true, isGranted = false)
        val settings = MemorySettings().apply { onboardingDone = null }
        val st = state(settings, allFiles = access)
        st.load()
        st.getStarted()                             // Get started
        assertIs<Screen.PermissionsStep>(st.screen.value)
        st.onButton(NxButton.B)
        assertEquals(OnboardingStep.TEXT_SIZE, assertIs<Screen.Onboarding>(st.screen.value).step)
        assertFalse(settings.allFilesAsked)
        st.continueTextSize()
        assertIs<Screen.PermissionsStep>(st.screen.value)
        assertTrue(st.back())                               // the system back likewise
        assertEquals(OnboardingStep.TEXT_SIZE, assertIs<Screen.Onboarding>(st.screen.value).step)
        st.continueTextSize()
        st.select(1); st.onButton(NxButton.A)               // Skip
        assertTrue(settings.allFilesAsked)
        assertIs<Screen.PickFolder>(st.screen.value)
        assertEquals(0, access.opened)
    }

    // The Permissions page: a row per permission this device uses, with its status; a row asks, Continue goes on.
    @Test fun first_setup_asks_for_its_permissions_once_before_the_home_pick() = runTest {
        val access = FakeAllFilesAccess(declared = true, isGranted = false)
        val settings = MemorySettings()
        val picker = NoopPicker()
        val st = state(settings, picker = picker, allFiles = access)
        st.load()
        assertEquals(Screen.PermissionsStep(allFiles = false, notifications = null), st.screen.value)
        assertEquals(ListSelection(0, 2), st.selection.value)         // All files access, Continue
        st.onButton(NxButton.A)                                         // All files access: Android's page
        assertEquals(1, access.opened)
        assertFalse(settings.allFilesAsked)
        st.onAllFilesAccessChanged()                                    // back, not granted: the page stays
        assertEquals(Screen.PermissionsStep(allFiles = false, notifications = null), st.screen.value)
        access.isGranted = true
        st.onAllFilesAccessChanged()                                    // granted: its row says so
        assertEquals(Screen.PermissionsStep(allFiles = true, notifications = null), st.screen.value)
        st.select(1); st.onButton(NxButton.A)                           // Continue
        assertTrue(settings.allFilesAsked)
        assertIs<Screen.PickFolder>(st.screen.value)
        val again = state(settings, allFiles = FakeAllFilesAccess(declared = true, isGranted = false))
        again.load()
        assertIs<Screen.PickFolder>(again.screen.value)                 // asked once
    }

    @Test fun notifications_are_asked_on_the_same_page() = runTest {
        val notifications = FakeNotificationAccess(isGranted = false)
        val settings = MemorySettings()
        val st = state(settings, allFiles = FakeAllFilesAccess(declared = true, isGranted = true), notifications = notifications)
        st.load()
        assertEquals(Screen.PermissionsStep(allFiles = true, notifications = false), st.screen.value)
        st.select(1); st.onButton(NxButton.A)                           // Notifications
        assertEquals(1, notifications.requests)
        notifications.isGranted = true
        st.onAllFilesAccessChanged()
        assertEquals(Screen.PermissionsStep(allFiles = true, notifications = true), st.screen.value)
        assertEquals(3, st.selection.value.count)
    }

    @Test fun no_permissions_page_when_everything_is_granted() = runTest {
        val st = state(MemorySettings(), allFiles = FakeAllFilesAccess(declared = true, isGranted = true), notifications = FakeNotificationAccess(isGranted = true))
        st.load()
        assertIs<Screen.PickFolder>(st.screen.value)
    }

    @Test fun skip_or_back_goes_on_to_the_home_pick_at_once() = runTest {
        val access = FakeAllFilesAccess(declared = true, isGranted = false)
        val settings = MemorySettings()
        val st = state(settings, allFiles = access)
        st.load()
        st.onButton(NxButton.B)
        assertIs<Screen.PickFolder>(st.screen.value)
        assertTrue(settings.allFilesAsked)
        assertEquals(0, access.opened)
        val other = state(MemorySettings(), allFiles = access)
        other.load()
        assertTrue(other.back())
        assertIs<Screen.PickFolder>(other.screen.value)
    }

    @Test fun no_step_where_the_permission_is_not_declared_or_already_granted() = runTest {
        for (access in listOf(FakeAllFilesAccess(declared = false), FakeAllFilesAccess(declared = true, isGranted = true), null)) {
            val st = state(MemorySettings(), allFiles = access)
            st.load()
            assertIs<Screen.PickFolder>(st.screen.value, "$access")
        }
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
        val picker = NoopPicker()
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

    @Test fun menu_opens_on_multi_tag_consoles_and_switching_writes_the_sidecar_and_moves_the_game() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        val systems = assertIs<Screen.Systems>(state.screen.value).systems
        state.openSystem(systems.first { it.tag == "GB" })
        state.onButton(NxButton.MENU)
        assertNotNull(assertIs<Screen.Games>(state.screen.value).menu)   // every console list has a menu
        assertTrue(ContextKind.EMULATOR !in menuKinds(state))          // GB has one emulator: no Emulator item
        state.onButton(NxButton.B)
        state.back()
        state.openSystem(systems.first { it.tag == "GBA" })
        state.onButton(NxButton.MENU)
        val menu = assertIs<Screen.Games>(state.screen.value).menu!!
        assertEquals("Mario", menu.entry!!.game.shownName)
        assertEquals(listOf(ContextKind.PIN, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS, ContextKind.EMULATOR), menu.items.map { it.kind })
        state.onButton(NxButton.B)
        choose(state, ContextKind.EMULATOR)              // open the Emulator submenu
        assertEquals(listOf("GBA", "MGBA"), assertIs<Screen.Games>(state.screen.value).menu!!.sub!!.values)
        state.onButton(NxButton.DOWN)
        state.onButton(NxButton.A)                       // choose MGBA
        assertEquals("Mario.gba\tMGBA\n", source.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("MGBA", games.system.tag)
        assertEquals(listOf("Mario"), games.games.map { it.shownName })
        assertNull(games.menu)
    }

    @Test fun the_main_menu_is_typed_rows_ending_with_tools_and_lists_carry_their_system() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        val main = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.TOOLS, main.tabs.last().category)
        val rows = main.rows                                             // no pins: the first tab is Consoles
        assertTrue(rows.all { it is MainRow.System })
        assertEquals(rows.size, state.selection.value.count)
        state.openSystem((rows[0] as MainRow.System).system)
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Console((rows[0] as MainRow.System).system), games.source)
        assertTrue(games.entries.all { it.system == (rows[0] as MainRow.System).system })
        state.onButton(NxButton.MENU)
        val menu = assertIs<Screen.Games>(state.screen.value).menu!!
        assertEquals(games.entries[0], menu.entry)
        assertEquals(ContextKind.PIN, menu.items[0].kind)     // every console list has a menu
        state.onButton(NxButton.A)                            // PIN closes the menu
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
    }

    @Test fun menu_closes_on_b_and_menu_and_long_press_opens_on_a_row() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        val gba = assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GBA" }
        state.openSystem(gba)
        state.openContextMenu(0)
        assertNotNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.B)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.MENU); state.onButton(NxButton.MENU)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        assertIs<Screen.Games>(state.screen.value)       // B with the menu closed would have gone back; MENU did not
    }

    @Test fun unassigned_games_get_a_console_menu_that_assigns_the_default_tag() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val state = state(settings)
        state.load()
        openUnassigned(state)
        choose(state, ContextKind.CONSOLE)                       // Console submenu
        val sub = assertIs<Screen.Games>(state.screen.value).menu!!.sub!!
        repeat(sub.values.indexOf("psp")) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A)
        assertEquals("thing.chd\tPSP\n", source.textAt("Home/Roms/.sources/${settings.extraFolders.single().id}/systems.txt"))
        assertTrue(source.written.none { it.startsWith("sd/") })   // nothing written inside the extra
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("PSP", games.system.tag)
        assertEquals(listOf("thing"), games.games.map { it.shownName })
    }

    @Test fun a_two_column_collection_picker_steps_across_with_left_and_right() = runTest {
        val names = (1..9).map { "C$it" }
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms", "Collections"),
                "Home/Roms" to listOf("Game Boy (GB)"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
                "Home/Collections" to names.map { "$it.txt" },
            ),
            texts = names.associate { "Home/Collections/$it.txt" to "" },
        )
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        state.select(0); state.onButton(NxButton.A)
        choose(state, ContextKind.ADD_TO_COLLECTION)
        fun sub() = assertIs<Screen.Games>(state.screen.value).menu!!.sub!!
        assertTrue(sub().values.size in 9..16, "picker: ${sub().values.size}")
        state.onButton(NxButton.RIGHT)
        assertEquals(0, sub().index)                 // one column: LEFT/RIGHT do nothing
        state.onMenuLayout(2)
        val perColumn = (sub().values.size + 1) / 2   // the columns balance ([menuColumnRows])
        state.onButton(NxButton.RIGHT)
        assertEquals(perColumn, sub().index)
        state.onButton(NxButton.UP)
        assertEquals(perColumn - 1, sub().index)     // the right column's top: on to the left column's foot
        state.onButton(NxButton.DOWN); state.onButton(NxButton.LEFT)
        assertEquals(0, sub().index)
        repeat(20) { state.onButton(NxButton.DOWN) }
        assertEquals(20 % sub().values.size, sub().index)   // DOWN loops round the picker
    }

    @Test fun an_unassigned_img_offers_only_the_playstation() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val state = state(settings)
        state.load()
        openUnassigned(state)
        val games = assertIs<Screen.Games>(state.screen.value)
        state.select(games.games.indexOfFirst { it.fileName == "v.img" })
        choose(state, ContextKind.CONSOLE)
        assertEquals(listOf("ps"), assertIs<Screen.Games>(state.screen.value).menu!!.sub!!.values)
        assertNull(state.error.value)
        assertNull(source.textAt("sd/Loose/systems.txt"))
    }

    @Test fun switching_emulator_never_prompts_and_switches_at_once() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), source)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GBA" })
        choose(state, ContextKind.EMULATOR); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        val games = assertIs<Screen.Games>(state.screen.value)
        assertNull(games.menu)
        assertNull(state.error.value)
        assertEquals("MGBA", games.system.tag)
        assertEquals("Mario.gba\tMGBA\n", source.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
    }

    @Test fun buttons_are_swallowed_while_the_sidecar_write_runs() = runTest {
        val gate = CompletableDeferred<Unit>()
        var writes = 0
        val gated = object : RomsSource by source {
            override suspend fun writeText(dir: ContentRef, name: String, text: String): Boolean { writes++; gate.await(); return source.writeText(dir, name, text) }
        }
        val state = state(MemorySettings(ContentRef("Home")), gated)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GBA" })
        choose(state, ContextKind.EMULATOR); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)   // choose MGBA: the write suspends
        val during = assertIs<Screen.Games>(state.screen.value)
        assertTrue(during.menu!!.busy)
        state.onButton(NxButton.A); state.onButton(NxButton.B); state.onButton(NxButton.DOWN); state.onButton(NxButton.MENU)
        state.menuSelect(0); state.menuOpen(); state.openContextMenu(0)
        assertTrue(state.back())                          // Back is swallowed too: the menu stays open
        assertEquals(during, state.screen.value)
        assertEquals(1, writes)
        gate.complete(Unit)
        val after = assertIs<Screen.Games>(state.screen.value)
        assertEquals("MGBA", after.system.tag)
        assertNull(after.menu)
        assertEquals(1, writes)
    }

    @Test fun first_home_pick_offers_an_extra_folder_then_skip_lands_on_systems() = runTest {
        val state = state(MemorySettings())
        state.load()
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.onButton(NxButton.B)
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun a_on_the_offer_opens_the_extra_picker_and_a_good_pick_lands_on_systems_with_its_consoles() = runTest {
        val settings = MemorySettings()
        val picker = NoopPicker()
        val state = state(settings, picker = picker)
        state.load()
        state.setHomePast(ContentRef("Home"))
        state.onButton(NxButton.A)
        assertEquals(1, picker.extraPicks)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.addExtra(ContentRef("sd/Loose"))
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)                                         // the summary's Continue
        val systems = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(2, systems.systems.first { it.tag == "GBA" }.gameCount)   // Mario (home) + Kirby (the extra)
        assertTrue(systems.systems.none { it.unassigned })
    }

    @Test fun an_overlapping_first_extra_keeps_the_offer_with_an_error() = runTest {
        val settings = MemorySettings()
        val state = state(settings)
        state.load()
        state.setHomePast(ContentRef("Home"))
        state.addExtra(ContentRef("Home"))
        assertEquals("That folder is your home folder.", state.error.value)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
    }

    @Test fun a_home_repick_from_settings_does_not_offer_an_extra() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to emptyList(), "Home2" to emptyList()))
        val state = state(MemorySettings(ContentRef("Home")), src)
        state.load()
        state.setHomePast(ContentRef("Home2"))
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun a_roms_folder_mispick_does_not_offer_an_extra() = runTest {
        val settings = MemorySettings()
        val state = state(settings)
        state.load()
        state.setHomePast(ContentRef("Home/Roms"))
        assertIs<Screen.PickFolder>(state.screen.value)
        assertTrue(state.error.value!!.contains("Pick its parent"))
        assertNull(settings.treeRef)
    }

    @Test fun back_on_the_offer_skips() = runTest {
        val state = state(MemorySettings())
        state.load()
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertTrue(state.back())
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun a_retry_after_a_failed_first_load_still_offers_an_extra() = runTest {
        var failing = true
        val flaky = object : RomsSource by source {
            override suspend fun listChildren(dir: ContentRef): List<Entry> = if (failing) throw IllegalStateException("boom") else source.listChildren(dir)
        }
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, flaky)
        state.load()                                   // transient failure: the tree is kept, the picker shows
        assertIs<Screen.PickFolder>(state.screen.value)
        assertEquals(ContentRef("Home"), settings.treeRef)
        state.dismissError()
        failing = false
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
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

    @Test fun switcher_entries_resolve_from_the_index_with_no_source_call() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting, data = twoRecents())
        st.load()
        counting.calls.clear()
        st.onButton(NxButton.SELECT)
        assertEquals(listOf("Tetris.gb", "Mario Kart DS.nds"), assertIs<Screen.Switcher>(st.screen.value).entries.map { it.game.fileName })
        assertEquals(emptyList<String>(), counting.calls)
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
        val picker = NoopPicker()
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
        val picker = NoopPicker()
        val st = state(settings, picker = picker)
        st.load()
        st.addExtra(ContentRef("Home"))
        assertEquals("That folder is your home folder.", st.error.value)
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
        assertFalse(ContentRef("Home") in picker.forgotten)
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

    /** [twoConsoles] with Home's pin on Mario, loaded, on the Games tab with Mario highlighted. */
    private fun TestScope.onGamesTabAtMario(src: FakeRomsSource, store: LibraryIndexStore = MemoryLibraryIndexStore()): AppState {
        val st = state(MemorySettings(ContentRef("Home")), src = src, data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"))), store = store)
        st.load()
        st.onButton(NxButton.R1)
        st.select(st.gamesTab().entries.indexOfFirst { it.game.shownName == "Mario" })
        return st
    }

    @Test fun an_emulator_pick_on_the_games_tab_keeps_the_tab_on_the_game_under_its_new_tag() = runTest {
        val src = twoConsoles()
        val store = MemoryLibraryIndexStore()
        val st = onGamesTabAtMario(src, store)
        choose(st, ContextKind.EMULATOR)
        val sub = assertNotNull(st.screen.value.contextMenu?.sub)
        assertEquals(listOf("GBA", "MGBA"), sub.values)
        assertEquals(0, sub.current)                                    // GBA, the game's own tag, marked
        st.onButton(NxButton.DOWN); st.onButton(NxButton.A)            // MGBA
        assertEquals("Mario.gba\tMGBA\n", src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
        val tab = st.gamesTab()
        assertNull(tab.menu)
        assertEquals("Mario", st.highlighted())
        assertEquals("MGBA", tab.entries[st.selection.value.index].system.tag)
        val saved = assertNotNull(store.text?.let(LibraryIndexCodec::decode))
        assertEquals(listOf("Mario.gba"), saved.systems.first { it.tag == "MGBA" }.games.map { it.file })
    }

    @Test fun picking_the_emulator_in_use_on_the_games_tab_only_closes_the_menu() = runTest {
        val src = twoConsoles()
        val st = onGamesTabAtMario(src)
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.A)       // GBA, already in use
        assertNull(st.gamesTab().menu)
        assertEquals("GBA", st.gamesTab().entries[st.selection.value.index].system.tag)
        assertNull(src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
    }

    @Test fun an_emulator_pick_in_search_results_stays_in_them_on_the_game() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), src = twoConsoles()).also { it.load() }
        st.showSearch("mario")
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)
        val list = assertIs<Screen.Games>(st.screen.value)
        assertEquals(ListSource.Search("mario"), list.source)
        assertNull(list.menu)
        val game = list.entries[st.selection.value.index]
        assertEquals("Mario", game.game.shownName)
        assertEquals("MGBA", game.system.tag)
    }

    @Test fun an_emulator_pick_in_a_collection_stays_in_it_on_the_game() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms", "Collections"),
                "Home/Roms" to listOf("Game Boy (GB)", "Game Boy Advance (GBA)"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
                "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
                "Home/Collections" to listOf("Mix.txt"),
            ),
            texts = mapOf("Home/Collections/Mix.txt" to "$tetris\n$mario\n"),
        )
        val st = state(MemorySettings(ContentRef("Home")), src = src).also { it.load() }
        assertEquals(listOf("Mix"), st.openCollectionsTab())
        st.onButton(NxButton.A)
        st.select(1)                                                    // Mario, after Tetris
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)
        assertEquals("Mario.gba\tMGBA\n", src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
        val list = assertIs<Screen.Games>(st.screen.value)
        assertEquals(ListSource.Collection("Mix"), list.source)
        assertNull(list.menu)
        assertEquals(1, st.selection.value.index)
        assertEquals("MGBA", list.entries[1].system.tag)
        assertEquals(listOf("Tetris", "Mario"), list.entries.map { it.game.shownName })
    }

    private fun gbHome(vararg files: String) = FakeRomsSource(
        dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to files.toList()),
    )

    private val psDir = "Home/Roms/Sony PlayStation (PS)"
    private fun psHome(files: List<String>, texts: Map<String, String>) = FakeRomsSource(
        dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Sony PlayStation (PS)"), psDir to files),
        texts = texts,
    )

    @Test fun a_cue_launches_with_its_tracks_as_companions() = runTest {
        val cue = "FILE \"Crash (Track 1).bin\" BINARY\n  TRACK 01 MODE2/2352\nFILE \"crash (track 2).bin\" BINARY\n  TRACK 02 AUDIO\n"
        val src = psHome(listOf("Crash.cue", "Crash (Track 1).bin", "Crash (Track 2).bin"), mapOf("$psDir/Crash.cue" to cue))
        val runner = RecordingRunner()
        val st = state(MemorySettings(ContentRef("Home")), src, runner = runner)
        st.load()
        val ps = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "PS" }
        assertEquals(listOf("Crash.cue"), ps.games.map { it.fileName })   // the tracks are not listed
        st.openSystem(ps)
        st.play(ps.games.single())
        val session = runner.launched.single()
        assertEquals("pcsx_rearmed", session.core.id)
        assertEquals(
            listOf(
                Companion("Crash (Track 1).bin", ContentRef("$psDir/Crash (Track 1).bin")),
                Companion("crash (track 2).bin", ContentRef("$psDir/Crash (Track 2).bin")),   // the cue's spelling, the file's ref
            ),
            session.companions,
        )
    }

    @Test fun a_cue_whose_bin_is_missing_fails_the_launch_and_writes_no_recent() = runTest {
        val src = psHome(listOf("Crash.cue"), mapOf("$psDir/Crash.cue" to "FILE \"Crash.bin\" BINARY\n"))
        val runner = RecordingRunner()
        val data = FakeUserData()
        val st = state(MemorySettings(ContentRef("Home")), src, runner = runner, data = data)
        st.load()
        val ps = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "PS" }
        st.openSystem(ps)
        st.play(ps.games.single())
        assertEquals("Missing Crash.bin next to Crash.cue", st.error.value)
        assertTrue(runner.launched.isEmpty())
        assertTrue(data.recents.isEmpty())
    }

    @Test fun only_fbneo_launches_look_up_arcade_companions() = runTest {
        // A flycast (Dreamcast/NAOMI) zip is loaded as is too, but fbneo's set table must not attach fbneo parents or BIOS to it.
        val table = com.nxredux.mobile.library.ArcadeSets.parse("mslug6\tMetal Slug 6\t\tneogeo\t\nneogeo\tNeo Geo\t\t\t1\n")
        var reads = 0
        val src = FakeRomsSource(dirs = mapOf(
            "Home" to listOf("Roms"), "Home/Roms" to listOf("Dreamcast (DC)", "Arcade (FBN)"),
            "Home/Roms/Dreamcast (DC)" to listOf("mslug6.zip", "neogeo.zip"),
            "Home/Roms/Arcade (FBN)" to listOf("mslug6.zip"),
        ))
        val runner = RecordingRunner()
        val st = AppState(
            AppDeps(MemorySettings(ContentRef("Home")), src, runner, NoopPicker(), arcadeSets = { reads++; table }, compute = UnconfinedTestDispatcher(testScheduler)),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        st.load()
        advanceUntilIdle()   // the scan reads the set table on deps.compute, the test scheduler
        val dc = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "DC" }
        val readsAfterScan = reads
        st.openSystem(dc)
        st.play(dc.games.single { it.fileName == "mslug6.zip" })
        advanceUntilIdle()
        val session = runner.launched.single()
        assertEquals("flycast", session.core.id)
        assertEquals(emptyList(), session.companions)
        assertEquals(emptyList(), session.systemSets)
        assertEquals(readsAfterScan, reads)   // the set table is not even read
        st.back()
        val fbn = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "FBN" }
        st.openSystem(fbn)
        st.play(fbn.games.single())
        advanceUntilIdle()
        assertEquals(listOf("neogeo"), runner.launched.last().systemSets)   // fbneo still looks its BIOS up
    }

    @Test fun a_naomi_clone_launches_with_its_parent_set_beside_it() = runTest {
        val naomi = com.nxredux.mobile.library.NaomiSets.parse(
            "mushik2e\t\tMushiking II\tnaomi\nmushik2k\tmushik2e\tMushiking II (Korea)\tnaomi\nmslug6\t\tMetal Slug 6\tawbios\n",
        )
        val dcDir = "Home/Roms/Dreamcast (DC)"
        suspend fun launch(files: List<String>, game: String): GameSession {
            val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Dreamcast (DC)"), dcDir to files))
            val runner = RecordingRunner()
            val st = AppState(
                AppDeps(MemorySettings(ContentRef("Home")), src, runner, NoopPicker(), naomiSets = { naomi }, compute = UnconfinedTestDispatcher(testScheduler)),
                CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
            )
            st.load()
            advanceUntilIdle()
            val dc = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "DC" }
            st.openSystem(dc)
            st.play(dc.games.single { it.fileName == game })
            advanceUntilIdle()
            return runner.launched.single()
        }
        // flycast opens /rom/<parent>.zip: the parent goes along, named in lowercase.
        assertEquals(
            listOf(Companion("mushik2e.zip", ContentRef("$dcDir/MUSHIK2E.ZIP"))),
            launch(listOf("mushik2k.zip", "MUSHIK2E.ZIP"), "mushik2k.zip").companions,
        )
        assertEquals(listOf("mushik2e.7z"), launch(listOf("mushik2k.zip", "mushik2e.7z"), "mushik2k.zip").companions.map { it.fileName })
        // A parent not beside it: launched anyway (a non-merged clone carries its parent's ROMs).
        assertEquals(emptyList(), launch(listOf("mushik2k.zip"), "mushik2k.zip").companions)
        // A parent set and a zipped disc take nothing.
        assertEquals(emptyList(), launch(listOf("mslug6.zip", "mushik2e.zip"), "mslug6.zip").companions)
        assertEquals(emptyList(), launch(listOf("Crazy Taxi.zip", "mushik2e.zip"), "Crazy Taxi.zip").companions)
    }

    @Test fun a_single_file_game_launches_without_companions() = runTest {
        val runner = RecordingRunner()
        val st = state(MemorySettings(ContentRef("Home")), runner = runner)
        st.load()
        val gb = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "GB" }
        st.openSystem(gb)
        st.play(gb.games.single())
        assertEquals(emptyList(), runner.launched.single().companions)
    }

    private val goneError = "Could not find Gone.gb. If it was moved or deleted, use Rescan in Settings → Library."

    @Test fun a_missing_file_shows_the_rescan_hint_and_neither_writes_recents_nor_launches() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings, gbHome("Gone.gb", "Tetris.gb"))))
        val data = FakeUserData()
        val runner = RecordingRunner()
        val st = state(settings, gbHome("Tetris.gb"), runner = runner, data = data, store = store)   // Gone.gb was deleted after the scan
        st.load()
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "GB" })
        val games = assertIs<Screen.Games>(st.screen.value).games
        assertEquals(listOf("Gone.gb", "Tetris.gb"), games.map { it.fileName })                 // still listed until a rescan
        st.play(games[0])
        assertEquals(goneError, st.error.value)
        assertTrue(runner.launched.isEmpty())
        assertTrue(data.recents.isEmpty())
        st.dismissError()
        st.play(games[1])
        assertEquals(listOf("Tetris.gb"), runner.launched.map { it.fileName })
    }

    @Test fun a_vanished_recent_still_shows_in_the_switcher_and_fails_at_launch() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings, gbHome("Gone.gb", "Tetris.gb"))))
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Gone.gb")), resumable = mapOf(("GB" to "Gone.gb") to ResumeInfo(9)))
        val runner = RecordingRunner()
        val st = state(settings, gbHome("Tetris.gb"), runner = runner, data = data, store = store)
        st.load()
        st.onButton(NxButton.SELECT)
        assertEquals(listOf("Gone.gb"), assertIs<Screen.Switcher>(st.screen.value).entries.map { it.game.fileName })
        st.onButton(NxButton.A)
        assertEquals(goneError, st.error.value)
        assertTrue(runner.launched.isEmpty())
        assertEquals(listOf(Recent("/Roms/Game Boy (GB)/Gone.gb")), data.recents)
    }

    // A switcher launch refused before the runner closes the switcher (the error lands on its page) and never arms the
    // return: the next foreground stays on that page.
    @Test fun a_refused_switcher_launch_closes_the_switcher_and_does_not_reopen_it() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings, gbHome("Gone.gb", "Tetris.gb"))))
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Gone.gb")), resumable = mapOf(("GB" to "Gone.gb") to ResumeInfo(9)))
        val st = state(settings, gbHome("Tetris.gb"), runner = RecordingRunner(), data = data, store = store)
        st.load(); advanceUntilIdle()
        val menu = assertIs<Screen.Systems>(st.screen.value)
        st.onButton(NxButton.SELECT); advanceUntilIdle()
        assertIs<Screen.Switcher>(st.screen.value)
        st.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(goneError, st.error.value)
        assertEquals(menu.category, assertIs<Screen.Systems>(st.screen.value).category)
        st.dismissError()
        st.onForeground(); advanceUntilIdle()
        assertIs<Screen.Systems>(st.screen.value)
    }

    @Test fun a_revoked_extra_keeps_its_games_until_a_rescan_and_fails_at_launch() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))
        val revoked = object : RomsSource by source {
            override suspend fun listChildren(dir: ContentRef): List<Entry> =
                if (dir.value.startsWith("sd/Loose")) throw IllegalArgumentException("revoked") else source.listChildren(dir)
            override suspend fun child(dir: ContentRef, name: String): Entry? =
                if (dir.value.startsWith("sd/Loose")) throw IllegalArgumentException("revoked") else source.child(dir, name)
        }
        val data = FakeUserData()
        val runner = RecordingRunner()
        val picker = NoopPicker()
        val st = state(settings, revoked, picker, runner, data, store)
        st.load()
        val gba = assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" }
        assertEquals(2, gba.gameCount)                                                           // extras are not probed at start
        st.openSystem(gba)
        st.play(gba.games.first { it.fileName == "Kirby.gba" })
        assertEquals("Could not find Kirby.gba. If it was moved or deleted, use Rescan in Settings → Library.", st.error.value)
        assertTrue(runner.launched.isEmpty())
        assertTrue(data.recents.isEmpty())
        st.dismissError()
        st.rescan()
        assertEquals("Lost access to Loose; add it again in Tools → Settings → Library", st.notice.value)
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
        assertEquals(listOf(ContentRef("sd/Loose")), picker.forgotten)
        assertEquals(1, assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" }.gameCount)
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

    /** A source whose listings wait on [gate] while [hold] is set: a rescan held mid-scan. */
    private class HeldSource(private val inner: RomsSource) : RomsSource by inner {
        var hold = false
        val gate = CompletableDeferred<Unit>()
        override suspend fun listChildren(dir: ContentRef): List<Entry> { if (hold) gate.await(); return inner.listChildren(dir) }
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
        val (st, _) = rescanTapped()
        assertFalse(st.loading.value)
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

    @Test fun a_throwing_sidecar_write_reports_and_closes_the_menu_without_moving_the_game() = runTest {
        var failing = false
        val throwing = object : RomsSource by source {
            override suspend fun writeText(dir: ContentRef, name: String, text: String): Boolean =
                if (failing) throw IllegalStateException("provider gone") else source.writeText(dir, name, text)
            override suspend fun createDirectory(parent: ContentRef, name: String): Entry? =
                if (failing) throw IllegalStateException("provider gone") else source.createDirectory(parent, name)
        }
        val store = MemoryLibraryIndexStore()
        val st = state(MemorySettings(ContentRef("Home")), throwing, store = store)
        st.load()
        val before = store.read()
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" })
        failing = true
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)   // choose MGBA
        assertEquals("Could not save the emulator choice", st.error.value)
        val games = assertIs<Screen.Games>(st.screen.value)
        assertNull(games.menu)
        assertEquals("GBA", games.system.tag)
        assertEquals(listOf("Mario.gba"), games.games.map { it.fileName })
        assertEquals(before, store.read())
    }

    @Test fun a_switch_whose_move_changes_nothing_rescans_instead_of_keeping_the_old_tag() = runTest {
        val gate = CompletableDeferred<Unit>()
        var gated = false
        val inner = object : RomsSource by source {
            override suspend fun writeText(dir: ContentRef, name: String, text: String): Boolean {
                if (gated) gate.await()
                return source.writeText(dir, name, text)
            }
        }
        val counting = CountingRomsSource(inner)
        val st = state(MemorySettings(ContentRef("Home")), counting)
        st.load()
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" })
        gated = true
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)   // choose MGBA: the write suspends
        // Meanwhile the library changes under the open list: Mario is no longer in GBA, so the stale list's move is a no-op.
        source.writeText(ContentRef("Home/Roms/Game Boy Advance (GBA)"), "systems.txt", "Mario.gba\tMGBA\n")
        st.rescan()
        assertEquals(listOf("MGBA"), assertIs<Screen.Systems>(st.screen.value).systems.filter { s -> s.games.any { it.fileName == "Mario.gba" } }.map { it.tag })
        counting.calls.clear()
        gate.complete(Unit)
        assertTrue("listChildren:Home/Roms" in counting.calls, counting.calls.toString())   // the scan fallback ran
        val games = assertIs<Screen.Games>(st.screen.value)
        assertEquals("MGBA", games.system.tag)
        assertEquals(listOf("Mario.gba"), games.games.map { it.fileName })
    }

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

    private fun cheatDb(fake: FakeCheatDbPlatform, scope: CoroutineScope) = CheatDbController(fake, setOf("N64"), scope, now = { 7L })

    private fun stateWithTools(fake: FakeCheatDbPlatform, scope: CoroutineScope, settings: MemorySettings = MemorySettings(ContentRef("Home"))): AppState =
        AppState(AppDeps(settings, source, RecordingRunner(), NoopPicker(), FakeUserData(), cheatDb = cheatDb(fake, scope), compute = scope.coroutineContext[ContinuationInterceptor]!!), scope).also { it.load() }

    private fun TestScope.toolPinState(files: MemoryPrivateFiles, data: FakeUserData = FakeUserData()): AppState {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), data, cheatDb = cheatDb(FakeCheatDbPlatform(), scope),
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
    }

    /** Home with Continue (Tetris), a pinned game (Mario) and every Tools tab tool pinned ([ToolPins.FILE] written before load). */
    private fun TestScope.homeFixture(
        settings: MemorySettings, runner: RecordingRunner = RecordingRunner(),
        data: FakeUserData = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"))),
        gameTime: GameTimeData? = null,
    ): AppState {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val files = MemoryPrivateFiles()
        val deps = { f: MemoryPrivateFiles -> AppDeps(settings, source, runner, NoopPicker(), data, cheatDb = cheatDb(FakeCheatDbPlatform(), scope), privateFiles = f, compute = UnconfinedTestDispatcher(testScheduler), gameTime = gameTime) }
        // The tool keys this fixture offers: a throwaway state's Tools tab.
        val keys = AppState(deps(MemoryPrivateFiles()), scope).also { it.load(); advanceUntilIdle(); it.openTools() }.screen.value.toolRows().map { it.pinKey }
        files.files[ToolPins.FILE] = ToolPins.encode(keys)
        return AppState(deps(files), scope).also { it.load(); advanceUntilIdle() }
    }

    @Test fun home_list_rows_put_the_tools_last_and_show_every_tool() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.LIST) }
        val state = homeFixture(settings)
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertIs<MainRow.Continue>(rows[0])
        assertIs<MainRow.Pin>(rows[1])
        assertEquals(state.toolPins.size, rows.count { it is MainRow.PinnedTool })   // every tool in the strip, after the games
        assertIs<MainRow.PinnedTool>(rows.last())
    }

    private fun gridHome() = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.GRID) }
    private val novaHome = HomeFrame(640f, 436f, false, insetStart = 38f, insetEnd = 38f)

    // Layouts → Home → Stats Hide: Home loses its This month card at once, back on the menu (not on the next rebuild).
    @Test fun hiding_home_stats_takes_the_cards_off_home_at_once() = runTest {
        val settings = gridHome()
        val state = homeFixture(settings)
        state.onHomeLayout(novaHome); advanceUntilIdle()
        assertTrue(MainRow.MonthCard in assertIs<Screen.Systems>(state.screen.value).rows)
        state.openSettings(SettingsSection.LAYOUT_HOME)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.HOME_STATS })
        state.padStep(NxButton.RIGHT); advanceUntilIdle()
        assertFalse(settings.menuHomeStats)
        repeat(4) { if (state.screen.value !is Screen.Systems) state.back() }
        advanceUntilIdle()
        assertTrue(MainRow.MonthCard !in assertIs<Screen.Systems>(state.screen.value).rows)
    }

    // Calm grid: Continue, This month, the pinned games, then the tools strip (no add square in its spare room).
    @Test fun grid_home_rows_are_the_unit_grid_then_the_strip() = runTest {
        val state = homeFixture(gridHome())
        state.onHomeLayout(novaHome); advanceUntilIdle()
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertIs<MainRow.Continue>(rows[0])
        assertEquals(MainRow.MonthCard, rows[1])
        assertIs<MainRow.Pin>(rows[2])
        val tools = state.toolPins.size
        assertTrue(tools in 1..7, "fixture tools: $tools")
        assertEquals(tools, rows.count { it is MainRow.PinnedTool })
        assertIs<MainRow.PinnedTool>(rows.last())
    }

    // UP from the first row wraps to the strip; DOWN from the strip wraps back to the first row.
    @Test fun grid_home_up_from_the_first_row_reaches_the_strip_and_down_wraps_back() = runTest {
        val state = homeFixture(gridHome())
        state.onHomeLayout(novaHome); advanceUntilIdle()
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        state.select(0)
        state.onButton(NxButton.UP)
        assertIs<MainRow.PinnedTool>(rows[state.selection.value.index])
        state.onButton(NxButton.DOWN)
        assertEquals(0, state.selection.value.index)
    }

    // A on This month opens Game Tracker.
    @Test fun grid_home_month_card_opens_game_tracker() = runTest {
        val tracker = object : GameTimeData by NoGameTime { override suspend fun totals() = emptyList<GameTotal>() }
        val state = homeFixture(gridHome(), gameTime = tracker)
        state.onHomeLayout(novaHome); advanceUntilIdle()
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOf(MainRow.MonthCard))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.GameTime>(state.screen.value)
    }

    // Most played whose game left the library: A opens Game Tracker, where its time still is.
    @Test fun grid_home_most_played_gone_opens_game_tracker() = runTest {
        val tracker = object : GameTimeData by NoGameTime {
            override suspend fun totals() = emptyList<GameTotal>()
            override suspend fun window(sinceMs: Long, nowMs: Long) = WindowTotals(3_600_000L, total("/Roms/Gone (GB)/Gone.gb", "Gone", 3_600_000L))
        }
        val state = homeFixture(gridHome(), gameTime = tracker)
        state.onHomeLayout(novaHome); advanceUntilIdle()
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertTrue(MainRow.MostPlayedCard in rows, "$rows")
        state.select(rows.indexOf(MainRow.MostPlayedCard))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.GameTime>(state.screen.value)
    }

    // Carousel's All games card: A opens the Games tab.
    @Test fun carousel_home_all_games_opens_games() = runTest {
        val state = homeFixture(carouselHome())
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOf(MainRow.AllGames))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
    }

    // Minimal Home: the games as names, then the tools strip. UP from the first name and DOWN from the last reach the
    // strip on a fresh press (a held key's repeat stops at the ends); from the strip DOWN wraps to the first name.
    @Test fun minimal_home_reaches_the_strip_on_a_fresh_press_and_a_held_key_stops_at_the_ends() = runTest {
        val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.MINIMAL) })
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertIs<MainRow.Continue>(rows[0])
        assertEquals(state.toolPins.size, rows.count { it is MainRow.PinnedTool })   // every tool in the strip
        val names = rows.indexOfFirst(::homeStripRow)
        state.select(names - 1)
        state.onButton(NxButton.DOWN, repeat = true)
        assertEquals(names - 1, state.selection.value.index)       // held: stops on the last name
        state.onButton(NxButton.DOWN)
        assertEquals(names, state.selection.value.index)           // fresh: the strip's first square
        state.onButton(NxButton.DOWN)
        assertEquals(0, state.selection.value.index)               // from the strip: the first name
        state.onButton(NxButton.UP, repeat = true)
        assertEquals(0, state.selection.value.index)               // held: stops on the first
        state.onButton(NxButton.UP)
        assertEquals(names, state.selection.value.index)           // fresh: the strip
    }

    /** Every tab and the game lists in Minimal, on the library of [with_a_tree_systems_load_then_games_then_launch]. */
    private fun TestScope.minimalEverywhere(runner: RecordingRunner, consoles: MenuStyle = MenuStyle.MINIMAL): AppState {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = MenuCategory.entries.associateWith { MenuStyle.MINIMAL } + (MenuCategory.CONSOLES to consoles)
            gameListStyle = MenuStyle.MINIMAL
        }
        return AppState(AppDeps(settings, source, runner, NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
            .also { it.load(); advanceUntilIdle() }
    }

    // A Minimal Consoles tab: A fades the other names on the console (its page the tab's: its list is Minimal too) and
    // opens its list by the morph once they have; the Minimal list's A launches its game at once.
    @Test fun minimal_tab_opens_after_its_fade_and_the_list_launches_at_once() = runTest {
        val runner = RecordingRunner()
        val state = minimalEverywhere(runner)
        val tabs = assertIs<Screen.Systems>(state.screen.value).tabs
        state.selectTab(tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        val consoles = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.CONSOLES, consoles.category)
        val nds = consoles.rows.indexOfFirst { (it as? MainRow.System)?.system?.tag == "NDS" }
        state.select(nds)
        state.onButton(NxButton.A)
        assertEquals(MinimalOpening(MenuCategory.CONSOLES, nds), state.minimalOpening.value)
        assertIs<Screen.Systems>(state.screen.value)   // not yet
        advanceTimeBy(MINIMAL_LEAVE_MS + 1)
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(NavMotion.MINIMAL_FORWARD, state.nav.value.motion)
        assertEquals(null, state.minimalOpening.value)   // the faded tab is gone
        assertEquals(listOf("Mario Kart DS"), games.games.map { it.shownName })
        state.onButton(NxButton.A)   // the game opens at once
        assertEquals(null, state.minimalOpening.value)
        advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        assertEquals("Mario Kart DS.nds", runner.launched[0].fileName)
    }

    // B on a Minimal list morphs back only to a Minimal tab; a List tab slides, and so does A from it into a Minimal list.
    @Test fun minimal_morphs_need_minimal_on_both_sides() = runTest {
        val state = minimalEverywhere(RecordingRunner())
        val tabs = assertIs<Screen.Systems>(state.screen.value).tabs
        state.selectTab(tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        val nds = assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { (it as? MainRow.System)?.system?.tag == "NDS" }
        state.select(nds)
        state.onButton(NxButton.A)
        advanceTimeBy(MINIMAL_LEAVE_MS + 1)
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.B)
        advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(NavMotion.MINIMAL_BACK, state.nav.value.motion)
        assertEquals(nds, state.selection.value.index)

        val list = minimalEverywhere(RecordingRunner(), consoles = MenuStyle.LIST)
        list.selectTab(assertIs<Screen.Systems>(list.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        list.select(assertIs<Screen.Systems>(list.screen.value).rows.indexOfFirst { (it as? MainRow.System)?.system?.tag == "NDS" })
        list.onButton(NxButton.A)
        advanceUntilIdle()
        assertIs<Screen.Games>(list.screen.value)
        assertEquals(NavMotion.FORWARD, list.nav.value.motion)
        list.onButton(NxButton.B)
        advanceUntilIdle()
        assertIs<Screen.Systems>(list.screen.value)
        assertEquals(NavMotion.BACK, list.nav.value.motion)
    }

    // A Minimal tab steps as a List: UP / DOWN wrap on a fresh press, a held key stops at the ends; LEFT / RIGHT switch tab.
    @Test fun a_minimal_tab_wraps_as_a_list() = runTest {
        val state = minimalEverywhere(RecordingRunner())
        val tabs = assertIs<Screen.Systems>(state.screen.value).tabs
        state.selectTab(tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        val count = assertIs<Screen.Systems>(state.screen.value).rows.size
        assertTrue(count > 1)
        state.select(count - 1)
        state.onButton(NxButton.DOWN, repeat = true)
        assertEquals(count - 1, state.selection.value.index)
        state.onButton(NxButton.DOWN)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)
        assertEquals(count - 1, state.selection.value.index)
        state.onButton(NxButton.RIGHT)
        assertTrue(assertIs<Screen.Systems>(state.screen.value).category != MenuCategory.CONSOLES)
    }

    // Minimal Home's tool: A opens it at once, as on any other page.
    @Test fun minimal_home_opens_a_tool_at_once() = runTest {
        val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.MINIMAL) })
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        val tool = rows.indexOfFirst { it is MainRow.PinnedTool }
        state.select(tool)
        state.onButton(NxButton.A)
        assertTrue(state.screen.value !is Screen.Systems)   // the tool opened
    }

    @Test fun switching_home_layout_keeps_the_focused_game() = runTest {
        // A pinned game, and a pinned tool: a top square on Grid, a row after the games and shelves on List, so its
        // index differs between the two and only finding it by row (homeFind) keeps it.
        for (focus in listOf<(MainRow) -> Boolean>({ it is MainRow.Pin }, { it is MainRow.PinnedTool })) {
            val settings = MemorySettings(ContentRef("Home"))
            val state = homeFixture(settings)
            val s = assertIs<Screen.Systems>(state.screen.value)
            val at = s.rows.indexOfFirst(focus)
            state.select(at)
            val focused = s.rows[at]
            state.openSettings(SettingsSection.MAIN_MENU)
            state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.HOME); state.padStep(NxButton.LEFT)   // Home layout: Grid -> List
            state.onButton(NxButton.B); state.onButton(NxButton.B); state.onButton(NxButton.B)                // back to Home
            val now = assertIs<Screen.Systems>(state.screen.value)
            assertEquals(MenuStyle.LIST, state.styleOf(now))
            if (focused is MainRow.PinnedTool) assertNotEquals(at, now.rows.indexOf(focused))   // the index moved
            assertEquals(focused, now.rows[state.selection.value.index])
        }
    }

    @Test fun list_home_shows_shelves_on_any_frame() = runTest {
        val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.LIST) })
        advanceUntilIdle()   // the game info read: shelves wait for it (gameInfoRead)
        // The fixture library has games never played (not Tetris, not Mario): Not started holds them on the stand-in frame.
        assertTrue(assertIs<Screen.Systems>(state.screen.value).rows.any { it is MainRow.Shelf && it.shelf == HomeShelf.NOT_STARTED })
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
        val st = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), FakeUserData(), cheatDb = cheatDb(FakeCheatDbPlatform(), scope),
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

    // A sideways swipe steps through the shown tabs as L1 / R1 do, wrapping both ways; the tab beside shows as it will.
    @Test fun a_tab_swipe_wraps_over_the_shown_tabs_and_slides() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        fun tab() = assertIs<Screen.Systems>(state.screen.value).category
        state.swipeTab(-1)                                             // before Home: the last shown tab
        assertEquals(MenuCategory.TOOLS, tab())
        state.swipeTab(1)                                              // past the last: Home
        assertEquals(MenuCategory.HOME, tab())
        assertEquals(MenuCategory.GAMES, state.tabPage(1)?.first?.menuTab)   // the page beside, before the swipe lands on it
        assertEquals(MenuCategory.CONSOLES, state.tabPage(2)?.first?.menuTab)
        state.swipeTab(1)
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)         // the Games tab: a game list
        assertEquals(MenuCategory.CONSOLES, state.tabPage(2)?.first?.menuTab)   // its page beside
        state.swipeTab(1)
        assertEquals(MenuCategory.CONSOLES, tab())
    }

    @Test fun grid_tab_moves_by_tiles_and_switches_tab_past_the_ends() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(3)
        assertEquals(3, state.selection.value.count)         // NDS, GB, GBA (a still grid, one row of 3)
        state.onButton(NxButton.RIGHT); assertEquals(1, state.selection.value.index); state.onButton(NxButton.LEFT)
        state.onButton(NxButton.LEFT)                        // past the first console: the previous tab (Games)
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
    }

    @Test fun grid_right_past_the_last_tile_switches_to_the_next_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(3)
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.RIGHT)
        assertEquals(2, state.selection.value.index)         // the last tile
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.RIGHT)                       // past it: the next tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun grid_down_steps_a_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(2)                                // 3 consoles in 2 columns: a still grid of two rows
        state.onButton(NxButton.DOWN)
        assertEquals(2, state.selection.value.index)         // index + columns
    }

    @Test fun grid_steps_by_the_reported_rows() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(1)                                // 3 consoles, 1 column: three rows
        state.onButton(NxButton.DOWN)                        // row 0 -> row 1
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.UP)                          // row 1 -> row 0
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)                          // the top row: stays, no wrap
        assertEquals(0, state.selection.value.index)
    }

    // The tall portrait's two columns of three rows: 3 consoles fit, so the grid is still, row by row.
    @Test fun tall_grid_of_two_columns_steps_rows_and_wraps() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(2)
        for (next in listOf(2, 0)) {                         // DOWN a row, wrapping in the column
            state.onButton(NxButton.DOWN)
            assertEquals(next, state.selection.value.index)
        }
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.UP)                          // the top row: stays
        assertEquals(1, state.selection.value.index)
    }

    @Test fun held_right_on_a_list_tab_does_not_cycle_tabs() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onConsoles()
        state.onButton(NxButton.RIGHT, repeat = true)        // a key repeat: no tab switch
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.LEFT, repeat = true)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.RIGHT)                       // a fresh press switches
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun held_right_on_a_grid_stops_at_the_rows_end_then_a_fresh_press_switches() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(3)                                // 3 consoles in one row of 3
        state.onButton(NxButton.RIGHT)                       // fresh press: the next tile in the row
        repeat(5) {                                          // held: stops at the row's end, never leaves the tab
            state.onButton(NxButton.RIGHT, repeat = true)
            assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
            assertEquals(2, state.selection.value.index)
        }
        state.onButton(NxButton.RIGHT)                       // a fresh press from the last column: the next tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun held_down_repeats_within_a_grid() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(2)
        state.onButton(NxButton.DOWN, repeat = true)         // repeats step as usual
        assertEquals(2, state.selection.value.index)
    }

    // Dual screen: the top screen has the game's details, so a game list never draws a vertical Carousel or Backdrop.
    @Test fun a_dual_screen_game_list_draws_a_vertical_carousel_or_backdrop_across() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.gameListStyle = MenuStyle.BACKDROP
        settings.gameListOrientation = MenuOrientation.VERTICAL
        state.openSelected()
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(MenuStyle.BACKDROP, state.styleOf(list))
        assertEquals(MenuOrientation.VERTICAL, state.orientationOf(list))
        state.onDualMenu(true)
        assertEquals(MenuStyle.BACKDROP, state.styleOf(list))
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(list))
        settings.gameListStyle = MenuStyle.CAROUSEL
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(list))
        settings.gameListStyle = MenuStyle.GRID
        assertEquals(MenuStyle.GRID, state.styleOf(list))
        settings.gameListStyle = MenuStyle.BACKDROP
        assertEquals(MenuStyle.BACKDROP, state.styleOf(list))
        assertEquals(MenuStyle.LIST, state.styleOf(Screen.Systems(emptyList())))   // the main menu tabs are not game lists
        state.onDualMenu(false)
        assertEquals(MenuStyle.BACKDROP, state.styleOf(list))   // the saved layout was never changed
        assertEquals(MenuOrientation.VERTICAL, state.orientationOf(list))
        assertEquals(MenuStyle.BACKDROP, settings.gameListStyle)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
    }

    @Test fun dual_screen_layouts_hide_the_vertical_carousel_and_backdrop_for_game_lists() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        fun row(kind: SettingsKind) = state.layoutsRows().firstOrNull { it.kind == kind }
        for (dual in listOf(false, true)) for (art in listOf(CarouselArt.SQUARE, CarouselArt.BOX3D)) for (style in MenuStyles.GAME_LIST_STYLES) for (o in MenuOrientation.entries) {
            state.onDualMenu(dual)
            settings.gameListStyle = style; settings.carouselArt = art; settings.gameListOrientation = o
            state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
            val shown = MenuStyles.drawnGameListStyle(style, art)
            val turns = !dual && MenuStyles.hasOrientation(shown)
            assertEquals(turns, row(SettingsKind.GAME_LIST_ORIENTATION) != null, "dual=$dual $style $o")
            assertEquals(turns && o == MenuOrientation.VERTICAL, row(SettingsKind.GAME_LIST_VERTICAL_ALIGNMENT) != null, "dual=$dual $style $o")
            assertEquals(menuStyleLabel(style), row(SettingsKind.GAME_LIST_STYLE)?.secondary, "dual=$dual $style $o")
            val vertical = !dual && turns && o == MenuOrientation.VERTICAL
            assertEquals(LayoutShot.Games(shown, vertical), assertIs<Screen.Settings>(state.screen.value).shot, "dual=$dual $style $o")
            assertEquals(style, settings.gameListStyle); assertEquals(o, settings.gameListOrientation)   // showing never saves
        }
        // Stepping the layout in dual: Grid, Carousel, Minimal.
        state.onDualMenu(true)
        settings.gameListStyle = MenuStyle.GRID
        state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.MINIMAL, settings.gameListStyle)
        settings.gameListStyle = MenuStyle.CAROUSEL
        state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.MINIMAL, settings.gameListStyle)
        // On one screen as well.
        state.onDualMenu(false)
        settings.gameListStyle = MenuStyle.CAROUSEL
        state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.MINIMAL, settings.gameListStyle)
    }

    @Test fun the_dual_screen_layout_dropdown_offers_no_vertical_carousel_or_backdrop() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; gameListOrientation = MenuOrientation.VERTICAL }
        val state = searchState(settings)
        state.onDualMenu(true)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        state.toggleLayoutMenu()
        assertEquals(3, assertIs<Screen.Games>(state.screen.value).layoutMenu)   // on the Backdrop the list is drawn as (across)
        state.onButton(NxButton.DOWN)
        assertEquals(3, assertIs<Screen.Games>(state.screen.value).layoutMenu)   // one row: DOWN stays
        repeat(5) { state.onButton(NxButton.RIGHT) }
        assertEquals(4, assertIs<Screen.Games>(state.screen.value).layoutMenu)   // Minimal, the last of five
        state.onButton(NxButton.A)
        assertEquals(MenuStyle.MINIMAL, settings.gameListStyle)
        state.toggleLayoutMenu()
        state.pickLayout(2)
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals(MenuOrientation.HORIZONTAL, settings.gameListOrientation)
        state.toggleLayoutMenu()
        state.pickLayout(3)
        assertEquals(MenuStyle.BACKDROP, MenuStyles.drawnGameListStyle(settings.gameListStyle, settings.carouselArt))
        assertEquals(MenuOrientation.HORIZONTAL, settings.gameListOrientation)
    }

    // SELECT + Left / Right: the page's previous or next layout as its Layout dropdown lists them, wrapping, the new one
    // named in a notice; a main menu tab's for that tab, a game list's for every game list. Layout options off: nothing.
    @Test fun select_left_right_steps_the_layout() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = searchState(settings)
        val cat = assertNotNull(assertIs<Screen.Systems>(state.screen.value).category)
        val tab = MenuTabLayouts.choices(cat)
        val from = MenuTabLayouts.indexOf(cat, MenuStyles.styleOf(settings.menuStyles, cat), MenuStyles.orientationOf(settings.menuOrientations, cat))
        val picks = state.layoutPicks.value
        state.stepLayout(1)
        assertEquals(picks + 1, state.layoutPicks.value)   // the page redraws though the screen is as it was
        val next = tab[(from + 1) % tab.size]
        assertEquals(next.style, MenuStyles.styleOf(settings.menuStyles, cat))
        assertEquals("Layout: ${next.label}", state.notice.value)
        state.stepLayout(-1)
        assertEquals(tab[from].style, MenuStyles.styleOf(settings.menuStyles, cat))
        repeat(tab.size) { state.stepLayout(1) }
        assertEquals(tab[from].style, MenuStyles.styleOf(settings.menuStyles, cat))   // round to where it started
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        val lists = GameListLayouts.choices(dual = false)
        val at = GameListLayouts.indexOf(settings.gameListStyle, settings.gameListOrientation, settings.gameListVerticalAlignment)
        state.stepLayout(-1)
        val prev = lists[(at - 1).mod(lists.size)]
        assertEquals(prev.style, settings.gameListStyle)
        assertEquals("Layout: ${prev.label}", state.notice.value)
        state.toggleLayoutMenu()                                    // the dropdown open: its own keys, no step
        state.stepLayout(1)
        assertEquals(prev.style, settings.gameListStyle)
        state.toggleLayoutMenu()
        settings.gameListLayoutOptions = false
        state.stepLayout(1)
        assertEquals(prev.style, settings.gameListStyle)
    }

    @Test fun style_of_follows_the_screen() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.gameListStyle = MenuStyle.GRID
        state.openSelected()
        assertEquals(settings.gameListStyle, state.styleOf(assertIs<Screen.Games>(state.screen.value)))
        settings.menuStyles = MenuCategory.entries.associateWith { MenuStyle.GRID }
        assertEquals(MenuStyle.LIST, state.styleOf(Screen.Systems(emptyList())))   // no category: List
    }

    @Test fun list_tab_left_right_switch_tabs_up_wraps_to_the_bottom() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onConsoles()
        state.onButton(NxButton.RIGHT)                       // List: RIGHT is the next tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.UP)                          // wraps to the bottom of Tools
        assertEquals(state.selection.value.count - 1, state.selection.value.index)
        state.onButton(NxButton.LEFT)                        // back to Consoles, its remembered row
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun grid_columns_do_not_leak_to_another_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)   // Tools stays List
        state.onGridLayout(3)
        state.onButton(NxButton.R1)                          // Tools: a List tab
        state.onButton(NxButton.DOWN)
        assertEquals(1, state.selection.value.index)         // List step, not a grid row of 3
        state.onButton(NxButton.L1); state.onButton(NxButton.L1)   // back to Home: its own grid, not the 3 columns reported
        state.onButton(NxButton.DOWN)
        assertTrue(state.selection.value.index in 0 until state.selection.value.count)
    }

    @Test fun home_up_from_the_top_stays_not_the_bottom() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onGridLayout(3)                                // ignored: Home is no Grid
        state.onButton(NxButton.UP)
        assertEquals(0, state.selection.value.index)
    }

    private fun AppState.category() = assertIs<Screen.Systems>(screen.value).category

    // A held key never switches tab nor crosses to the strip; a fresh UP reaches it.
    @Test fun carousel_home_held_keys_never_switch_tabs_and_a_fresh_up_reaches_the_strip() = runTest {
        val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL) })
        state.onButton(NxButton.LEFT, repeat = true); assertEquals(MenuCategory.HOME, state.category())
        val at = state.selection.value.index
        state.onButton(NxButton.UP, repeat = true); assertEquals(at, state.selection.value.index)
        state.onButton(NxButton.UP)
        assertTrue(homeStripRow(state.homeFocus()), "focus: ${state.homeFocus()}")
        assertEquals(MenuCategory.HOME, state.category())
    }

    // Carousel Home opens on Continue; LEFT reaches the stats card left of it; the tools are in the strip, DOWN reaches it.
    @Test fun carousel_home_starts_on_continue_and_left_reaches_the_stats_card() = runTest {
        val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL) })
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertEquals(MainRow.AllGames, rows[0])
        assertEquals(state.toolPins.size, rows.count { it is MainRow.PinnedTool })
        val contIdx = rows.indexOfFirst { it is MainRow.Continue }
        assertEquals(contIdx, state.selection.value.index)
        state.onButton(NxButton.LEFT)
        assertEquals(MainRow.MonthCard, rows[state.selection.value.index])
        state.onButton(NxButton.DOWN)
        assertTrue(homeStripRow(rows[state.selection.value.index]))
    }

    @Test fun list_and_carousel_home_taps_select_then_open_a_pinned_game() = runTest {
        for (style in listOf(MenuStyle.LIST, MenuStyle.CAROUSEL)) {
            val runner = RecordingRunner()
            val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to style) }, runner)
            val rows = assertIs<Screen.Systems>(state.screen.value).rows
            val pin = rows.indexOfFirst { it is MainRow.Pin }
            val opens = !mainRowTakesTwoTaps(rows[pin])
            assertFalse(opens)
            tap(state, pin, opens)                                       // a pinned game: the first tap selects
            assertEquals(pin, state.selection.value.index); assertTrue(runner.launched.isEmpty())
            tap(state, pin, opens)                                       // the second plays it
            assertEquals(1, runner.launched.size)
        }
    }

    @Test fun list_home_up_from_the_top_reaches_the_strip() = runTest {
        val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.LIST) })
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        state.onButton(NxButton.UP)
        assertEquals(rows.indexOfFirst(::homeStripRow), state.selection.value.index)   // the strip's first square
        state.select(0)
        state.onButton(NxButton.RIGHT); assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)   // the next tab
    }

    private fun carouselHome() = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL) }

    @Test fun carousel_home_remembers_pinned_tool_selection_across_tab_switches() = runTest {
        val state = homeFixture(carouselHome())
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        val tool = rows.indexOfFirst { it is MainRow.PinnedTool }
        assertTrue(tool >= 0)
        state.select(tool)
        state.onButton(NxButton.R1); state.onButton(NxButton.L1)         // Home left and back
        assertEquals(MenuCategory.HOME, state.category())
        assertEquals(tool, state.selection.value.index)                  // still on the pinned tool card
    }

    @Test fun carousel_home_switching_from_grid_follows_selected_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = homeFixture(settings)                                // Grid
        val pin = assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { it is MainRow.Pin }
        state.select(pin)
        settings.menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL)
        state.onButton(NxButton.R1); state.onButton(NxButton.L1)         // Home entered as Carousel, on Mario
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertIs<MainRow.Pin>(rows[state.selection.value.index])
        val contIdx = rows.indexOfFirst { it is MainRow.Continue }
        state.select(contIdx)
        assertEquals(contIdx, state.selection.value.index)
    }

    @Test fun carousel_home_unpinning_the_last_row_card_clamps_to_the_card_before_it() = runTest {
        // Every library game played (no Not started shelf) and two pinned: no shelf after the last pinned card.
        val boulder = "/Roms/Commodore 64 (C64)/Boulder Dash 2.chd"
        val data = FakeUserData(recents = listOf(Recent(tetris), Recent(mario), Recent(mk), Recent(boulder)), pins = listOf(Shortcut(mario, "Mario"), Shortcut(mk, "Mario Kart")))
        val state = homeFixture(carouselHome(), data = data)
        advanceUntilIdle()
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        assertTrue(rows.none { it is MainRow.Shelf }, "$rows")
        val last = homeGridEnd(rows, tv = false) - 1   // the row's last card (the strip follows it)
        assertEquals(mk, assertIs<MainRow.Pin>(rows[last]).entry.game.path)
        state.select(last)
        choose(state, ContextKind.UNPIN); advanceUntilIdle()
        val now = assertIs<Screen.Systems>(state.screen.value).rows
        assertTrue(now.none { it is MainRow.Pin && it.entry.game.path == mk })
        assertEquals(homeGridEnd(now, tv = false) - 1, state.selection.value.index)   // the card before it, not the strip
    }

    @Test fun list_and_carousel_home_pinning_a_shelf_game_follows_it_to_its_pin() = runTest {
        for (style in listOf(MenuStyle.LIST, MenuStyle.CAROUSEL)) {
            val state = homeFixture(MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to style) })
            advanceUntilIdle()
            val shelf = assertIs<MainRow.Shelf>(state.screen.value.homeRows.last { it is MainRow.Shelf })
            state.selectHome { it == shelf }
            choose(state, ContextKind.PIN); advanceUntilIdle()
            val focused = assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index]
            assertEquals(shelf.entry.game.path, assertIs<MainRow.Pin>(focused, "$style").entry.game.path)
        }
    }

    @Test fun list_and_carousel_home_moves_recompute_the_stats_on_a_new_day() = runTest {
        for (style in listOf(MenuStyle.LIST, MenuStyle.CAROUSEL)) {
            val day = 86_400_000L
            var clock = 100 * day + 15 * 3_600_000L
            val gameTime = HomeGameTime()
            val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.HOME to style) }
            val state = state(settings, data = FakeUserData(recents = listOf(Recent(mk)), pins = listOf(Shortcut(tetris, "Tetris"))), now = { clock }, gameTime = gameTime)
            state.load(); advanceUntilIdle()
            val move = if (style == MenuStyle.LIST) NxButton.DOWN else NxButton.RIGHT
            val back = if (style == MenuStyle.LIST) NxButton.UP else NxButton.LEFT
            val calls = gameTime.windowCalls
            state.onButton(move); state.onButton(back); advanceUntilIdle()
            assertEquals(calls, gameTime.windowCalls, "$style")          // the same day: nothing
            clock = 101 * day + 3_600_000L
            state.onButton(move); advanceUntilIdle()                     // a focus move on a new day
            assertEquals(calls + 1, gameTime.windowCalls, "$style")
        }
    }

    // --- List and stack wrap (a fresh press), Layouts -> Page title hidden ---

    @Test fun main_menu_list_wraps_on_a_fresh_press_and_a_held_key_stops_at_the_ends() = runTest {
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onConsoles()
        val last = state.selection.value.count - 1
        state.onButton(NxButton.UP, repeat = true)                       // held at the first: stays
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)                                      // a fresh press: the last row
        assertEquals(last, state.selection.value.index)
        state.onButton(NxButton.DOWN, repeat = true)                     // held at the last: stays
        assertEquals(last, state.selection.value.index)
        state.onButton(NxButton.DOWN)                                    // a fresh press: the first
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.DOWN, repeat = true)                     // repeats still step inside the list
        assertEquals(1, state.selection.value.index)
    }

    @Test fun game_list_list_wraps_on_a_fresh_press_and_a_held_key_stops_at_the_ends() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.LIST }
        val state = AppState(AppDeps(settings, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.UP, repeat = true); assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP); assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.DOWN, repeat = true); assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.DOWN); assertEquals(0, state.selection.value.index)
    }

    @Test fun vertical_stacks_wrap_on_a_fresh_press_and_a_held_key_stops_on_the_main_menu_and_in_game_lists() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
            menuOrientations = mapOf(MenuCategory.CONSOLES to MenuOrientation.VERTICAL)
        }
        val menu = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        menu.onConsoles()
        menu.onButton(NxButton.UP, repeat = true); assertEquals(0, menu.selection.value.index)
        menu.onButton(NxButton.UP); assertEquals(2, menu.selection.value.index)
        menu.onButton(NxButton.DOWN, repeat = true); assertEquals(2, menu.selection.value.index)
        menu.onButton(NxButton.DOWN); assertEquals(0, menu.selection.value.index)

        for (style in listOf(MenuStyle.CAROUSEL, MenuStyle.BACKDROP)) {
            val games = MemorySettings(ContentRef("Home")).apply { gameListStyle = style; gameListOrientation = MenuOrientation.VERTICAL }
            val list = AppState(AppDeps(games, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
            list.load(); list.onConsoles(); list.openSelected()
            assertIs<Screen.Games>(list.screen.value)
            list.onButton(NxButton.UP, repeat = true); assertEquals(0, list.selection.value.index, "$style")
            list.onButton(NxButton.UP); assertEquals(2, list.selection.value.index, "$style")
            list.onButton(NxButton.DOWN, repeat = true); assertEquals(2, list.selection.value.index, "$style")
            list.onButton(NxButton.DOWN); assertEquals(0, list.selection.value.index, "$style")
        }
    }

    @Test fun page_title_hidden_up_stays_and_l1_r1_and_edges_still_switch_tabs() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuPageTitle = false
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID, MenuCategory.TOOLS to MenuStyle.CAROUSEL)
        }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        state.onGridLayout(2)                                            // 0 1 / 2
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.UP)      // the Grid's top row: stays
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.R1)                                      // Tools: a Carousel row
        assertEquals(MenuCategory.TOOLS, state.category())
        val at = state.selection.value.index
        state.onButton(NxButton.UP); assertEquals(at, state.selection.value.index)
        state.onButton(NxButton.L1); assertEquals(MenuCategory.CONSOLES, state.category())
        state.onGridLayout(2)                                            // the Grid reports again
        state.onButton(NxButton.LEFT); state.onButton(NxButton.LEFT)     // past the Grid's start: the tab before
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
        state.onButton(NxButton.L1); assertEquals(MenuCategory.HOME, state.category())
        state.select(0); state.onButton(NxButton.UP)                     // Home's top: stays
        assertEquals(0, state.selection.value.index); assertEquals(MenuCategory.HOME, state.category())
    }

    // Page title off follows the footer mode: touch only, no bar and the icons at the top; a controller, its hints.
    // UP on a Carousel's row stays either way.
    @Test fun page_title_off_touch_only_then_with_a_controller() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuPageTitle = false; menuButtonHints = true; menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
        }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onFooterMode(FooterMode.BUTTONS)                           // no controller, no pad: touch only
        assertEquals(LauncherChrome(listTitle = false, buttonHints = true, noBar = true, netplayHint = false), state.launcherChrome())
        state.onConsoles()
        state.onButton(NxButton.UP); assertEquals(0, state.selection.value.index)   // a row's UP: stays
        state.onFooterMode(FooterMode.HINTS)                             // a controller connects: the tabs stay, the hints beside them
        assertEquals(LauncherChrome(listTitle = false, buttonHints = true), state.launcherChrome())
        state.onButton(NxButton.UP); assertEquals(0, state.selection.value.index)
    }

    @Test fun l1_r1_switch_tabs_from_the_content() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL) }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.TOOLS, state.category())
        state.onButton(NxButton.L1)
        assertEquals(MenuCategory.CONSOLES, state.category())
    }

    @Test fun game_lists_still_wrap_on_up_from_the_first_row() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.UP)
        assertEquals(2, state.selection.value.index)
    }

    @Test fun grid_up_from_the_top_row_stays() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        state.onGridLayout(2)                                // 0 1 / 2
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.UP)
        assertEquals(1, state.selection.value.index)         // the top row: stays, no wrap
        state.select(2)
        state.onButton(NxButton.UP); assertEquals(0, state.selection.value.index)   // the row above
        state.onButton(NxButton.UP); assertEquals(0, state.selection.value.index)   // then stays
        assertEquals(MenuCategory.CONSOLES, state.category())
    }

    @Test fun carousel_up_from_any_item_stays() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL) }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.DOWN)
        assertEquals(1, state.selection.value.index)         // DOWN in a row: nothing
        state.onButton(NxButton.UP)
        assertEquals(1, state.selection.value.index)         // UP too
        assertEquals(MenuCategory.CONSOLES, state.category())
    }
    // UP from the first row wraps to the tools strip (a held key stays); Home's edges still switch tabs.
    @Test fun home_up_from_the_top_reaches_the_strip_and_its_edges_still_switch_tabs() = runTest {
        val state = threeGamesTwoTools(); state.load(); advanceUntilIdle()
        state.onHomeLayout(PORT); advanceUntilIdle()
        state.select(0)
        state.onButton(NxButton.UP, repeat = true)           // held: stays
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)                          // fresh: the strip
        assertTrue(homeStripRow(state.homeFocus()), "focus: ${state.homeFocus()}")
        state.onButton(NxButton.DOWN)                        // back to the first row
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.LEFT)                        // past the row's start
        assertEquals(MenuCategory.TOOLS, state.category())
    }

    @Test fun game_list_left_right_never_switch_tabs() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        state.openSelected()                                 // the first console's games
        val list = assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.LEFT); state.onButton(NxButton.RIGHT)   // List: no-ops
        assertSame(list, state.screen.value)
        settings.gameListStyle = MenuStyle.GRID
        state.onGridLayout(3)
        state.onButton(NxButton.LEFT); state.onButton(NxButton.RIGHT)   // Grid: stops at the ends
        assertSame(list, state.screen.value)
        assertEquals(0, state.selection.value.index)
    }

    @Test fun carousel_left_right_step_and_switch_tab_only_on_a_fresh_press() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL) }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        val count = state.selection.value.count
        assertEquals(3, count)                                  // the fixture's consoles, as in the grid tests
        state.onButton(NxButton.RIGHT); assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.UP); state.onButton(NxButton.DOWN)
        assertEquals(1, state.selection.value.index)            // UP and DOWN stay: the row keeps its item
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.RIGHT, repeat = true)
        assertEquals(2, state.selection.value.index)            // held at the end: stays
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.RIGHT)                          // fresh press past the end: next tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun backdrop_game_list_stops_at_the_ends() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.BACKDROP }
        // The shared fixture has one game per console; a GB home with three games gives the row somewhere to go.
        val state = AppState(AppDeps(settings, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()                                    // the GB games
        val list = assertIs<Screen.Games>(state.screen.value)
        val count = state.selection.value.count
        assertEquals(3, count)
        state.onButton(NxButton.LEFT)                           // before the first: stays
        assertEquals(0, state.selection.value.index)
        repeat(count - 1) { state.onButton(NxButton.RIGHT) }
        assertEquals(count - 1, state.selection.value.index)    // the last
        state.onButton(NxButton.UP); state.onButton(NxButton.DOWN)
        assertEquals(count - 1, state.selection.value.index)    // UP/DOWN do nothing in a row (no List wrap)
        state.onButton(NxButton.RIGHT)                          // past the last: stays, no tab switch
        assertEquals(count - 1, state.selection.value.index)
        assertSame(list, state.screen.value)
    }

    @Test fun grid_then_carousel_tab_steps_by_one_and_both_keep_their_rows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID, MenuCategory.TOOLS to MenuStyle.CAROUSEL)
        }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        state.onGridLayout(3)                                   // Consoles: a still grid, one row of 3
        state.onButton(NxButton.RIGHT); assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.R1)                             // Tools: a Carousel tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(ListSelection(0, 2), state.selection.value)
        state.onButton(NxButton.RIGHT)                          // a row step of 1, not the grid's 3 columns
        assertEquals(1, state.selection.value.index)
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.UP)                             // UP in a row: stays, the item kept
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.L1)                             // back to the Grid tab: its row kept
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.R1)                             // and Tools kept its row
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(1, state.selection.value.index)
    }

    @Test fun one_item_carousel_tab_switches_only_on_a_fresh_press() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + mapOf(MenuCategory.COLLECTIONS to MenuStyle.CAROUSEL) }
        // The Co-op library gives a Collections tab with exactly one row.
        val state = state(settings, src = twoConsoles(coOp = true)).also { it.load() }
        state.openCollectionsTab()
        assertEquals(ListSelection(0, 1), state.selection.value)
        state.onButton(NxButton.RIGHT, repeat = true)           // held: stays put
        assertEquals(MenuCategory.COLLECTIONS, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.RIGHT)                          // a fresh press: the next tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun one_game_carousel_game_list_stays_put() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL }
        val state = AppState(AppDeps(settings, gbHome("Tetris.gb"), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()                                    // the GB games: one
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSelection(0, 1), state.selection.value)
        state.onButton(NxButton.RIGHT)
        assertEquals(0, state.selection.value.index)
        assertSame(list, state.screen.value)
        state.onButton(NxButton.RIGHT, repeat = true); state.onButton(NxButton.LEFT)
        assertEquals(0, state.selection.value.index)
        assertSame(list, state.screen.value)
    }

    @Test fun vertical_carousel_tab_steps_up_down_wraps_and_switches_tab_on_left_right() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
            menuOrientations = mapOf(MenuCategory.CONSOLES to MenuOrientation.VERTICAL)
        }
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings = settings)
        state.onConsoles()
        assertEquals(3, state.selection.value.count)
        state.onButton(NxButton.DOWN); assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.DOWN); assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.DOWN, repeat = true); assertEquals(2, state.selection.value.index)   // held at the last: stops
        state.onButton(NxButton.DOWN); assertEquals(0, state.selection.value.index)                  // a fresh press: wraps to the first
        state.onButton(NxButton.UP, repeat = true)                                                   // held at the first: stays
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)                                                                  // a fresh press: the last
        assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.UP)                                                                  // a step
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.RIGHT, repeat = true)                                                // held: no tab switch, no step
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.RIGHT)                                                               // a fresh press: the next tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.L1)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.LEFT)                                                                // a fresh LEFT: the tab before
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
    }

    @Test fun list_game_list_keeps_its_up_wrap_with_a_stored_vertical() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.LIST; gameListOrientation = MenuOrientation.VERTICAL }
        val state = AppState(AppDeps(settings, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()                                    // the GB games
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(3, state.selection.value.count)
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(list))
        state.onButton(NxButton.UP)                             // List: UP on the first wraps to the last
        assertEquals(2, state.selection.value.index)
        assertSame(list, state.screen.value)
    }

    @Test fun vertical_game_lists_wrap_on_a_fresh_press_and_ignore_left_right() = runTest {
        for (style in listOf(MenuStyle.BACKDROP, MenuStyle.CAROUSEL)) {
            val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = style; gameListOrientation = MenuOrientation.VERTICAL }
            val state = AppState(AppDeps(settings, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
            state.load()
            state.onConsoles()
            state.openSelected()                                    // the GB games
            val list = assertIs<Screen.Games>(state.screen.value)
            assertEquals(3, state.selection.value.count)
            state.onButton(NxButton.UP, repeat = true)              // held at the first: stays
            assertEquals(0, state.selection.value.index); assertSame(list, state.screen.value)
            state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN, repeat = true)
            assertEquals(2, state.selection.value.index, "$style")  // the last: a held key stops
            state.onButton(NxButton.LEFT); state.onButton(NxButton.RIGHT)
            assertEquals(2, state.selection.value.index)            // LEFT / RIGHT do nothing
            assertSame(list, state.screen.value)
        }
        // A Grid ignores a stored Vertical: RIGHT steps as the Grid's.
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.GRID; gameListOrientation = MenuOrientation.VERTICAL }
        val state = AppState(AppDeps(settings, gbHome("Dr. Mario.gb", "Tetris.gb", "Zelda.gb"), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.openSelected()
        state.onGridLayout(3)
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.selection.value.index)
    }

    @Test fun without_a_controller_the_tool_opens_nothing() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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
    @Test fun the_main_menu_ends_with_tools_and_has_no_settings_row() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        val main = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), main.tabs.map { it.category })   // Settings is a tool, not a tab
        state.onConsoles()
        val systems = main.systems
        assertEquals(systems.size, state.selection.value.count)
        state.select(systems.size + 1)                                  // past the end: clamped to the last console
        assertEquals(systems.size - 1, state.selection.value.index)
        state.onButton(NxButton.L1); state.onButton(NxButton.L1); state.onButton(NxButton.L1)   // past Games and Home: wraps to the last tab
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
        state.screen.value.toolRows()
    }

    @Test fun tools_settings_opens_the_section_menu_and_b_returns_to_the_settings_row() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openTools()
        assertEquals(listOf("Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        val menu = assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(listOf(SettingsSection.LIBRARY, SettingsSection.EMULATORS, SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU, SettingsSection.CONTROLS, SettingsSection.SYSTEM), menu.sections)
        assertEquals(listOf("Library", "Emulation", "Appearance", "Layouts", "Controls", "System"), menu.sections.map { it.label })
        assertEquals(ListSelection(0, 6), state.selection.value)
        state.onButton(NxButton.B)
        state.screen.value.toolRows()
        assertEquals(ListSelection(1, 2), state.selection.value)       // Settings stays highlighted
    }

    @Test fun emulation_page_ends_with_save_on_quit_and_a_resumes() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettingsMenu()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Emulation
        var emu = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.EMULATORS, emu.section)
        assertEquals(listOf(SettingsKind.SAVE_ON_QUIT, SettingsKind.A_RESUMES), emu.rows.takeLast(2).map { it.kind })
        assertEquals(listOf("Save on quit", "A resumes"), emu.rows.takeLast(2).map { it.label })
        assertEquals(listOf("On", "On"), emu.rows.takeLast(2).map { it.secondary })
        repeat(emu.rows.size - 2) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A)
        assertFalse(settings.saveOnQuit)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        assertFalse(settings.aResumes)
        emu = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("Off", "Off"), emu.rows.takeLast(2).map { it.secondary })
    }

    @Test fun each_section_opens_its_rows_and_b_returns_to_the_menu_on_that_section() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openTools()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Settings menu
        state.onButton(NxButton.A)                                      // Library
        val lib = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LIBRARY, lib.section)
        assertEquals(listOf("3 games · 3 consoles", "Home folder"), lib.rows.take(2).map { it.label })
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Emulators
        val emu = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.EMULATORS, emu.section)
        assertEquals(listOf("Default emulators", "Default settings", "Save on quit", "A resumes"), emu.rows.map { it.label })   // Saves under Library, Pause when unfocused under System
        state.onButton(NxButton.B)
        assertEquals(ListSelection(1, 6), state.selection.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Appearance
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        state.onButton(NxButton.B)
        assertEquals(ListSelection(2, 6), state.selection.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Layouts
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        state.onButton(NxButton.B)
        assertEquals(ListSelection(3, 6), state.selection.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Controls
        assertEquals(SettingsSection.CONTROLS, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(listOf("Pad vibration", "Game rumble", "Shortcuts", "System buttons", "Reset to defaults"), assertIs<Screen.Settings>(state.screen.value).rows.map { it.label })
        state.onButton(NxButton.B)
        assertEquals(ListSelection(4, 6), state.selection.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // System, the last
        val sys = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.SYSTEM, sys.section)
        assertEquals(listOf("About", "Licenses"), sys.rows.filter { it.kind == SettingsKind.SECTION }.map { it.label })   // its options one group, under the title
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(ListSelection(5, 6), state.selection.value)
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

    @Test fun default_emulators_explains_itself_and_left_right_a_cycle_the_tag() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val st = state(settings)
        st.load()
        openLibraryOn(st, SettingsKind.DEFAULTS)
        st.onButton(NxButton.A)
        val d = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.DEFAULT_EMULATORS, d.section)
        assertEquals(
            listOf("A game's own Emulator choice still wins. Saves and settings follow the tag."),
            d.details,
        )
        // Consoles with several emulators first, by console name; then the single-emulator ones (Game Boy, Nintendo DS, dimmed).
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.DEFAULT_TAG, "Game Boy Advance", "gpSP (GBA)", consoleId = "gba"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sega CD", "PicoDrive (SEGACD)", consoleId = "segacd"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sega Game Gear", "PicoDrive (GG)", consoleId = "gg"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sega Genesis", "PicoDrive (MD)", consoleId = "md"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sega Master System", "PicoDrive (SMS)", consoleId = "sms"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sega SG-1000", "PicoDrive (SG1000)", consoleId = "sg1000"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sony PlayStation", "PCSX-ReARMed (PS)", consoleId = "ps"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Super Nintendo ES", "Snes9x (SFC)", consoleId = "sfc"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Game Boy", "Gambatte (GB)", consoleId = "gb", enabled = false),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Nintendo DS", "melonDS DS (NDS)", consoleId = "nds", enabled = false),
            ),
            d.rows,
        )
        val value = { id: String -> assertIs<Screen.Settings>(st.screen.value).rows.first { it.consoleId == id }.secondary }
        val goTo = { id: String -> st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.consoleId == id }) }
        goTo("gb")
        st.onButton(NxButton.A); st.padStep(NxButton.RIGHT); st.padStep(NxButton.LEFT)   // Game Boy: one emulator, nothing moves
        assertEquals("Gambatte (GB)", value("gb"))
        assertEquals(emptyMap(), settings.defaultTags)
        goTo("gba")
        st.padStep(NxButton.RIGHT); assertEquals("mGBA (MGBA)", value("gba"))
        st.padStep(NxButton.LEFT); assertEquals("gpSP (GBA)", value("gba"))
        st.onButton(NxButton.A); st.onButton(NxButton.DOWN); st.onButton(NxButton.A); assertEquals("mGBA (MGBA)", value("gba"))   // A: the picker; DOWN, A pick the next
        assertEquals(mapOf("gba" to "MGBA"), settings.defaultTags)
        goTo("segacd")
        st.padStep(NxButton.RIGHT); assertEquals("Genesis Plus GX (GPGX)", value("segacd"))   // Sega CD: its GPGX_SEGACD, shown as GPGX
        assertEquals(mapOf("gba" to "MGBA", "segacd" to "GPGX_SEGACD"), settings.defaultTags)
        st.padStep(NxButton.LEFT); assertEquals("PicoDrive (SEGACD)", value("segacd"))
        goTo("md")
        st.padStep(NxButton.RIGHT); assertEquals("Genesis Plus GX (GPGX)", value("md"))   // Genesis: PicoDrive or Genesis Plus GX
        assertEquals("GPGX", settings.defaultTags["md"])
        st.padStep(NxButton.LEFT); assertEquals("PicoDrive (MD)", value("md"))
        goTo("ps")
        st.padStep(NxButton.RIGHT); assertEquals("SwanStation (PSX)", value("ps"))
        st.padStep(NxButton.LEFT); assertEquals("PCSX-ReARMed (PS)", value("ps"))
        goTo("sfc")
        st.padStep(NxButton.RIGHT); assertEquals("Supafaust (SUPA)", value("sfc"))
    }

    @Test fun b_from_default_emulators_rescans_only_after_a_change_and_lands_on_its_row() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting)
        st.load()
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        counting.calls.clear()
        st.onButton(NxButton.B)                                                                  // nothing changed: no scan
        assertTrue(counting.calls.isEmpty())
        var lib = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsKind.DEFAULTS, lib.rows[st.selection.value.index].kind)
        st.onButton(NxButton.A)
        st.padStep(NxButton.RIGHT)                                                              // GBA (row 0) -> MGBA
        st.onButton(NxButton.B)
        assertTrue("listChildren:Home/Roms" in counting.calls)                                   // rescanned, under the overlay
        lib = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.EMULATORS, lib.section)
        assertEquals(SettingsKind.DEFAULTS, lib.rows[st.selection.value.index].kind)
        assertEquals("Library rescanned: 3 games", st.notice.value)
    }

    // --- Settings -> Emulators: Default emulators and Emulator Settings ---

    @Test fun the_emulators_page_opens_default_emulators_and_b_returns_to_its_row() = runTest {
        val st = state(MemorySettings(ContentRef("Home")))
        st.load()
        st.onSecondScreenChanged(true)
        st.openTools(); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)                    // Settings
        st.onButton(NxButton.DOWN); st.onButton(NxButton.A)                                      // Emulators
        val e = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.EMULATORS, e.section)
        assertEquals(listOf(SettingsRow(SettingsKind.DEFAULTS, "Default emulators"), SettingsRow(SettingsKind.EMULATORS, "Default settings"), SettingsRow(SettingsKind.SAVE_ON_QUIT, "Save on quit", "On"), SettingsRow(SettingsKind.A_RESUMES, "A resumes", "On")), e.rows)   // Saves under Library, Pause when unfocused under System
        assertTrue(e.details.isEmpty())
        st.onButton(NxButton.A)                                                                  // Default emulators
        assertEquals(SettingsSection.DEFAULT_EMULATORS, assertIs<Screen.Settings>(st.screen.value).section)
        st.onButton(NxButton.DOWN)
        st.onButton(NxButton.B)
        val back = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.EMULATORS, back.section)
        assertEquals(SettingsKind.DEFAULTS, back.rows[st.selection.value.index].kind)
        st.onButton(NxButton.A)
        assertEquals(1, st.selection.value.index)                                                // the sub-page's row is remembered
        st.onButton(NxButton.B); st.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(st.screen.value)
        assertEquals(1, st.selection.value.index)                                                // B from Emulators: the menu on Emulators
    }

    @Test fun a_changed_default_from_the_emulators_category_rescans_on_b_and_lands_on_emulators() = runTest {
        val counting = CountingRomsSource(source)
        val settings = MemorySettings(ContentRef("Home"))
        val st = state(settings, counting)
        st.load()
        st.openSettingsMenu(); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)              // Emulators
        st.onButton(NxButton.A)                                                                  // Default emulators
        st.padStep(NxButton.RIGHT)                                                              // GBA (row 0) -> MGBA
        assertEquals(mapOf("gba" to "MGBA"), settings.defaultTags)
        counting.calls.clear()
        st.onButton(NxButton.B)
        assertTrue("listChildren:Home/Roms" in counting.calls)                                   // the index no longer fits: rescanned
        val e = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.EMULATORS, e.section)
        assertEquals(SettingsKind.DEFAULTS, e.rows[st.selection.value.index].kind)
        counting.calls.clear()
        st.onButton(NxButton.B)                                                                  // the index fits now: straight to the menu
        assertTrue(counting.calls.isEmpty())
        assertIs<Screen.SettingsMenu>(st.screen.value)
        assertEquals(1, st.selection.value.index)
    }

    @Test fun leaving_the_emulators_page_over_a_stale_library_reloads() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting)
        st.load()
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        st.cycleDefaultTag("gba")                                                                // the index no longer fits
        st.openSettingsMenu(); st.openSettings(SettingsSection.EMULATORS)                        // reached without B: no rescan yet
        counting.calls.clear()
        val log = screenLog(st)
        st.onButton(NxButton.B)
        assertTrue("listChildren:Home/Roms" in counting.calls)
        assertTrue(Screen.Loading in log, log.toString())
        assertIs<Screen.SettingsMenu>(st.screen.value)
    }

    @Test fun split_default_emulators_is_under_the_emulators_category() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.RIGHT)                            // Emulators, focused
        assertEquals(SettingsSection.EMULATORS, settingsCategoryOf(state.screen.value))
        state.onButton(NxButton.A)                                                               // Default emulators
        assertEquals(SettingsPane.RIGHT, settingsPane(state.screen.value))
        assertEquals(SettingsSection.EMULATORS, settingsCategoryOf(state.screen.value))
        state.onButton(NxButton.B)                                                               // up one level: Emulators
        assertEquals(SettingsSection.EMULATORS, assertIs<Screen.Settings>(state.screen.value).section)
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(1, state.selection.value.index)
        assertEquals(SettingsSection.EMULATORS, state.settingsSections()[state.selection.value.index])
    }

    @Test fun b_from_the_unassigned_list_and_emulator_settings_return_to_their_library_rows() = runTest {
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

    @Test fun the_appearance_rows() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.PAD_SKIN, "Pad skin", "On"),
                SettingsRow(SettingsKind.PAD_THEME, "Pad theme", "NX Carbon"),
                SettingsRow(SettingsKind.ACCENT, "Accent", "White"),
                SettingsRow(SettingsKind.SECONDARY_ACCENT, "Secondary accent", "Auto"),
                SettingsRow(SettingsKind.TEXT_SIZE, "Text size", "Large"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT, "Button layout", "Default"),
                SettingsRow(SettingsKind.UNSELECTED_ART, "Unselected art", "Row focus"),
                SettingsRow(SettingsKind.RESET_DEFAULTS, "Reset to defaults", note = appearanceResetScope(padShown = true)),
            ),
            assertIs<Screen.Settings>(state.screen.value).rows,
        )
    }

    @Test fun the_pad_theme_row_cycles_and_persists() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        assertEquals(SettingsRow(SettingsKind.PAD_THEME, "Pad theme", "NX Carbon"), assertIs<Screen.Settings>(state.screen.value).rows[1])
        state.select(1); state.padStep(NxButton.RIGHT)
        assertEquals(PadTheme.NX_ONYX, settings.padTheme)
        assertEquals("NX Onyx", assertIs<Screen.Settings>(state.screen.value).rows[1].secondary)
        for ((theme, label) in listOf(PadTheme.NX_OBSIDIAN to "NX Obsidian", PadTheme.NX_PLASMA to "NX Plasma", PadTheme.NX_EMBER to "NX Ember", PadTheme.NX_VOLT to "NX Volt", PadTheme.NX_TIDE to "NX Tide")) {
            state.padStep(NxButton.RIGHT)
            assertEquals(theme, settings.padTheme)
            assertEquals(label, assertIs<Screen.Settings>(state.screen.value).rows[1].secondary)
            assertEquals(ListSelection(1, 8), state.selection.value)
        }
        state.padStep(NxButton.RIGHT)                                       // past the last: back to the first
        assertEquals(PadTheme.NX_CARBON, settings.padTheme)
        assertEquals("NX Carbon", assertIs<Screen.Settings>(state.screen.value).rows[1].secondary)
        assertEquals(ListSelection(1, 8), state.selection.value)
    }

    @Test fun appearance_value_rows_step_on_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        state.select(1)
        state.padStep(NxButton.LEFT); assertEquals(PadTheme.NX_TIDE, settings.padTheme)
        state.padStep(NxButton.RIGHT); assertEquals(PadTheme.NX_CARBON, settings.padTheme)
        assertEquals(ListSelection(1, 8), state.selection.value)   // the row stays highlighted
    }

    // Pad skin On / Off: Off is the full-screen overlay pad, no skin, so Pad theme goes while it is Off; Reset turns it On.
    @Test fun the_pad_skin_row_turns_the_skin_off_and_hides_the_theme() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(SettingsRow(SettingsKind.PAD_SKIN, "Pad skin", "On"), rows()[0])
        assertEquals(SettingsKind.PAD_THEME, rows()[1].kind)
        state.select(0); state.onButton(NxButton.A)
        assertEquals(false, settings.padSkin)
        assertEquals(SettingsRow(SettingsKind.PAD_SKIN, "Pad skin", "Off"), rows()[0])
        assertEquals(null, rows().firstOrNull { it.kind == SettingsKind.PAD_THEME })
        state.select(rows().indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)   /* asks, then Reset */
        assertEquals(true, settings.padSkin)
        assertEquals(SettingsKind.PAD_THEME, rows()[1].kind)
    }

    // A controller hides the pad's rows: Reset to defaults names only what shows and leaves the pad's settings alone.
    @Test fun appearance_reset_with_a_controller_leaves_the_hidden_pad_settings() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onControllerConnected(true)
        state.openSettings(SettingsSection.APPEARANCE)
        settings.padSkin = false
        settings.skinTweaks = "kept"
        settings.optionTextSize = com.nxredux.mobile.settings.OptionTextSize.entries.first { it != com.nxredux.mobile.settings.OptionTextSize.DEFAULT }
        fun page() = assertIs<Screen.Settings>(state.screen.value)
        val reset = page().rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }
        assertEquals("Accent, Secondary accent, Text size and Unselected art go back to their defaults.", settingsResetAsk(page(), reset)?.text)
        state.select(reset); state.onButton(NxButton.A); state.onButton(NxButton.A)   /* asks, then Reset */
        assertEquals(false, settings.padSkin)
        assertEquals("kept", settings.skinTweaks)
        assertEquals(com.nxredux.mobile.settings.OptionTextSize.DEFAULT, settings.optionTextSize)
    }

    @Test fun layouts_rows_follow_the_handheld_order() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = MenuCategory.entries.associateWith { MenuStyle.CAROUSEL }; menuButtonHints = true
            gameListStyle = MenuStyle.CAROUSEL; gameListOrientation = MenuOrientation.VERTICAL
        }
        val state = state(settings)
        state.load()
        fun page(section: SettingsSection) = state.openLayoutsPage(section).map { it.label }
        assertEquals(
            listOf("Home", "Games", "Consoles", "Collections", "Tools", "Game lists", "Title and hints", "Game Switcher", "Extra info", "Game info", "Reset to defaults"),
            page(SettingsSection.MAIN_MENU),
        )
        assertEquals(listOf("Visible", "New shelf", "Not started shelf", "Most played shelf", "Stats", "Layout"), page(SettingsSection.LAYOUT_HOME))   // Home never has an orientation row
        assertEquals(listOf("Visible", "Layout", "Orientation", "Background"), page(SettingsSection.LAYOUT_CONSOLES))
        assertEquals(listOf("Visible", "Layout"), page(SettingsSection.LAYOUT_COLLECTIONS))   // only Consoles' Carousel turns
        assertEquals(listOf("Visible", "Layout", "App icons"), page(SettingsSection.LAYOUT_TOOLS))
        // Details panel without RetroAchievements too: the details alone are a panel.
        assertEquals(
            listOf("Layout options", "Details panel", "Alignment", "Layout", "Orientation", "Art type", "Backdrop"),   // the layout, its orientation, art and backdrop last, over the picture
            page(SettingsSection.LAYOUT_GAME_LISTS),
        )
        assertEquals(listOf("Page title", "Button hints"), page(SettingsSection.LAYOUT_TITLE_HINTS))
        assertEquals(listOf("Layout"), page(SettingsSection.LAYOUT_SWITCHER))
        settings.gameListStyle = MenuStyle.LIST
        assertEquals(listOf("List art", "Layout options", "Details panel", "Layout"), page(SettingsSection.LAYOUT_GAME_LISTS))
        settings.gameListStyle = MenuStyle.BACKDROP
        assertEquals(
            listOf("Layout options", "Details panel", "Alignment", "Layout", "Orientation", "Art type", "Backdrop"),
            page(SettingsSection.LAYOUT_GAME_LISTS).take(7),
        )
    }

    @Test fun a_tabs_rows_show_while_it_shows_and_its_orientation_only_on_carousel() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        for (c in listOf(MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS)) for (shown in listOf(true, false)) for (style in MenuStyles.MAIN_MENU_STYLES) {
            settings.menuStyles = LIST_TABS + (c to style)
            settings.setTabShown(c, shown)
            state.openSettings(layoutsPageOf(SettingsKind.TAB_SHOWN, c))
            val expected = buildList {
                add("Visible")
                if (shown) {
                    add("Layout")
                    if (style == MenuStyle.CAROUSEL && c == MenuCategory.CONSOLES) add("Orientation")   // only Consoles' Carousel turns
                    if (c == MenuCategory.CONSOLES && style != MenuStyle.GRID && style != MenuStyle.MINIMAL) add("Background")   // List and Carousel Consoles
                }
            }
            assertEquals(expected, state.layoutsRows().filter { it.category == c }.map { it.label }, "$c shown=$shown $style")
            settings.setTabShown(c, true)
        }
        for (shown in listOf(true, false)) {
            settings.showHomeTab = shown
            state.openSettings(SettingsSection.LAYOUT_HOME)
            assertEquals(if (shown) listOf("Visible", "Layout") else listOf("Visible"), state.layoutsRows().filter { it.category == MenuCategory.HOME }.map { it.label })
        }
        for (style in MenuStyle.entries) for (o in MenuOrientation.entries) {
            settings.gameListStyle = style; settings.gameListOrientation = o
            state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
            val labels = state.layoutsRows().map { it.label }
            val turns = style == MenuStyle.CAROUSEL || style == MenuStyle.BACKDROP
            assertEquals(turns, "Orientation" in labels, "$style $o")
            assertEquals(turns && o == MenuOrientation.VERTICAL, "Alignment" in labels, "$style $o")
            assertEquals(style == MenuStyle.LIST, "List art" in labels, "$style")
            assertEquals(turns, "Art type" in labels && "Backdrop" in labels, "$style")   // under Carousel only
        }
    }

    @Test fun hiding_a_tab_keeps_the_highlight_on_its_row() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.CONSOLES to MenuStyle.CAROUSEL) }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val at = state.selectLayoutsRow(SettingsKind.TAB_SHOWN, MenuCategory.CONSOLES)   // on the Consoles page
        val before = state.layoutsRows().size
        state.onButton(NxButton.A)
        assertFalse(settings.showConsolesTab)
        assertEquals(before - 3, state.layoutsRows().size)                 // its layout, orientation and background go
        assertEquals(at, state.selection.value.index)
        assertEquals(SettingsRow(SettingsKind.TAB_SHOWN, "Visible", "Hide", category = MenuCategory.CONSOLES), state.layoutsRows()[at])
        assertTrue(settingsNxRow(state.layoutsRows()[at]).cycleable)
        state.padStep(NxButton.RIGHT); assertTrue(settings.showConsolesTab)
        state.padStep(NxButton.LEFT); assertFalse(settings.showConsolesTab)
        assertEquals(at, state.selection.value.index)
    }

    @Test fun list_art_and_backdrop_art_cycle_their_values() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val i = state.selectLayoutsRow(SettingsKind.LIST_ART)
        assertEquals("Screenshot", state.layoutsRows()[i].secondary)
        assertEquals(listOf("Mix", "3D box art", "2D box art", "Wheel", "None", "Screenshot"), List(6) { state.padStep(NxButton.RIGHT); state.layoutsRows()[i].secondary })
        state.padStep(NxButton.LEFT); assertEquals(GameListArt.NONE, settings.gameListArt)
        state.padStep(NxButton.RIGHT); assertEquals(GameListArt.SCREENSHOT, settings.gameListArt)
        assertEquals(i, state.selection.value.index)
        settings.gameListStyle = MenuStyle.BACKDROP
        state.openSettings(SettingsSection.MAIN_MENU)
        val b = state.selectLayoutsRow(SettingsKind.CAROUSEL_ART)
        assertEquals(listOf("2D box art", "Wheel", "Mix"), List(3) { state.padStep(NxButton.RIGHT); state.layoutsRows()[b].secondary })
        state.padStep(NxButton.LEFT); assertEquals(CarouselArt.WHEEL, settings.carouselArt)
    }

    @Test fun leaving_list_drops_list_art_and_keeps_the_highlight_on_game_lists_layout() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListArt = GameListArt.MIX }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val at = state.selectLayoutsRow(SettingsKind.GAME_LIST_STYLE)
        state.padStep(NxButton.RIGHT)                                       // List -> Grid
        assertTrue(state.layoutsRows().none { it.kind == SettingsKind.LIST_ART })
        assertEquals(at - 1, state.selection.value.index)                    // List art above it went: the highlight follows the row
        assertEquals(SettingsKind.GAME_LIST_STYLE, state.layoutsRows()[state.selection.value.index].kind)
        assertEquals(GameListArt.MIX, settings.gameListArt)                  // kept while hidden
    }

    @Test fun layouts_home_row_cycles_the_home_style() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_HOME)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsRow(SettingsKind.TAB_SHOWN, "Visible", "Show", category = MenuCategory.HOME), page.rows[0])
        val layout = page.rows.lastIndex                                     // Home layout: the last row, over the picture
        assertEquals("Layout", page.rows[layout].label)
        assertEquals("Grid", page.rows[layout].secondary)
        state.select(layout); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.CAROUSEL, MenuStyles.styleOf(settings.menuStyles, MenuCategory.HOME))
        state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.MINIMAL, MenuStyles.styleOf(settings.menuStyles, MenuCategory.HOME))
        assertEquals("Minimal", assertIs<Screen.Settings>(state.screen.value).rows[layout].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.LIST, MenuStyles.styleOf(settings.menuStyles, MenuCategory.HOME))
        assertEquals("List", assertIs<Screen.Settings>(state.screen.value).rows[layout].secondary)
    }

    // Layouts groups its options: a row per tab, the game lists, the title and hints and the Game Switcher, each a page.
    @Test fun layouts_lists_its_groups_with_their_summaries() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuButtonHints = true }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(
            listOf("Home", "Games", "Consoles", "Collections", "Tools", "Game lists", "Title and hints", "Game Switcher", "Extra info", "Game info", RESET_DEFAULTS_LABEL),
            rows.map { it.label },
        )
        assertEquals("Grid", rows[0].secondary)                              // a shown tab: its layout
        assertEquals(menuStyleLabel(settings.gameListStyle), rows[5].secondary)
        assertEquals("Show", rows[6].secondary)                              // the title and the hints both shown
        assertEquals(settings.switcherLayout.label, rows[7].secondary)
        settings.showToolsTab = false; settings.menuButtonHints = false
        state.openSettings(SettingsSection.MAIN_MENU)
        val after = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals("Hidden", after[4].secondary)
        assertEquals("Title only", after[6].secondary)
    }

    @Test fun layouts_home_opens_its_page_with_the_picture_following_the_layout() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(0); state.onButton(NxButton.A)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LAYOUT_HOME, page.section)
        assertEquals(listOf("Visible", "New shelf", "Not started shelf", "Most played shelf", "Stats", "Layout"), page.rows.map { it.label })
        assertEquals(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.GRID), page.shot)
        state.select(page.rows.lastIndex); state.padStep(NxButton.RIGHT)    // Home layout, Grid -> Carousel: the picture follows
        assertEquals(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.CAROUSEL), assertIs<Screen.Settings>(state.screen.value).shot)
        state.onButton(NxButton.B)                                           // back on Home
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(0, state.selection.value.index)
        assertEquals("Carousel", assertIs<Screen.Settings>(state.screen.value).rows[0].secondary)
    }

    // Home's picture follows Home stats too: hidden, the capture without the strip.
    @Test fun layouts_home_picture_follows_home_stats() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_HOME)
        assertEquals(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.GRID, stats = true), assertIs<Screen.Settings>(state.screen.value).shot)
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.HOME_STATS }); state.padStep(NxButton.RIGHT)
        assertEquals(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.GRID, stats = false), assertIs<Screen.Settings>(state.screen.value).shot)
    }

    // A Carousel tab's picture follows its orientation: Vertical, the stood-on-end capture.
    @Test fun layouts_consoles_picture_follows_the_carousels_orientation() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL) }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_CONSOLES)
        assertEquals(false, assertIs<LayoutShot.Tab>(assertIs<Screen.Settings>(state.screen.value).shot).vertical)
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.MENU_ORIENTATION }); state.padStep(NxButton.RIGHT)
        assertEquals(LayoutShot.Tab(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, vertical = true), assertIs<Screen.Settings>(state.screen.value).shot)
    }

    // The Consoles picture follows Layouts → Consoles background (List and Carousel); the other tabs keep the default.
    @Test fun layouts_consoles_picture_follows_the_consoles_background() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL) }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_CONSOLES)
        fun shot() = assertIs<Screen.Settings>(state.screen.value).shot
        assertEquals(LayoutShot.Tab(MenuCategory.CONSOLES, MenuStyle.CAROUSEL), shot())
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.CONTROLLER_ART })
        state.padStep(NxButton.RIGHT)
        assertEquals(LayoutShot.Tab(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, art = ConsoleArt.BACKGROUND), shot())
        state.padStep(NxButton.RIGHT)
        assertEquals(LayoutShot.Tab(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, art = ConsoleArt.NONE), shot())
        state.openSettings(SettingsSection.LAYOUT_COLLECTIONS)
        assertEquals(ConsoleArt.CONTROLLER, assertIs<LayoutShot.Tab>(shot()).art)
    }

    // The game lists' picture follows a Carousel's or Backdrop's orientation and, standing on end, its alignment.
    @Test fun layouts_game_lists_picture_follows_orientation_and_alignment() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.BACKDROP }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
        assertEquals(LayoutShot.Games(MenuStyle.BACKDROP), assertIs<Screen.Settings>(state.screen.value).shot)
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_ORIENTATION }); state.padStep(NxButton.RIGHT)
        assertEquals(LayoutShot.Games(MenuStyle.BACKDROP, vertical = true), assertIs<Screen.Settings>(state.screen.value).shot)
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_VERTICAL_ALIGNMENT }); state.padStep(NxButton.RIGHT)
        assertEquals(LayoutShot.Games(MenuStyle.BACKDROP, vertical = true, right = true), assertIs<Screen.Settings>(state.screen.value).shot)
    }

    @Test fun layouts_group_b_goes_back_to_its_row() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(3); state.onButton(NxButton.A)                          // Collections
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LAYOUT_COLLECTIONS, page.section)
        assertEquals(MenuCategory.COLLECTIONS, assertIs<LayoutShot.Tab>(page.shot).category)
        assertEquals(listOf("Visible", "Layout"), page.rows.map { it.label }.take(2))
        state.onButton(NxButton.B)
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(3, state.selection.value.index)
    }

    @Test fun layouts_a_hidden_tab_shows_only_its_tab_row_and_no_picture() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_CONSOLES)
        state.select(0); state.padStep(NxButton.RIGHT)                      // Consoles tab: Show -> Hide
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("Visible" to "Hide"), page.rows.map { it.label to it.secondary })
        assertNull(page.shot)
    }

    @Test fun layouts_game_lists_page_has_the_list_options_and_its_picture() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        settings.gameListStyle = MenuStyle.LIST
        state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("List art", "Layout options", "Details panel", "Layout"), page.rows.map { it.label })
        assertEquals(LayoutShot.Games(MenuStyle.LIST), page.shot)
    }

    @Test fun layouts_title_and_hints_page_flips_and_the_picture_follows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuButtonHints = true }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_TITLE_HINTS)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("Page title", "Button hints"), page.rows.map { it.label })
        assertEquals(LayoutShot.Chrome(title = true, hints = true), page.shot)
        state.select(1); state.onButton(NxButton.A)                          // Button hints: Hide, its hint rows go
        val after = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("Page title", "Button hints"), after.rows.map { it.label })
        assertEquals(LayoutShot.Chrome(title = true, hints = false), after.shot)
    }

    @Test fun layouts_game_switcher_page_shows_its_layout() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.LAYOUT_SWITCHER)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("Layout"), page.rows.map { it.label })
        assertEquals(LayoutShot.Switcher(SwitcherLayout.FULL), page.shot)
        state.select(0); state.padStep(NxButton.RIGHT)                      // Full screen -> List: the picture follows
        assertEquals(LayoutShot.Switcher(SwitcherLayout.LIST), assertIs<Screen.Settings>(state.screen.value).shot)
    }

    // Layouts is a Settings category of its own, right after Appearance (NX Redux's main page).
    @Test fun layouts_is_a_category_after_appearance_and_b_leaves_it_for_the_settings_menu() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettingsMenu()
        val sections = assertIs<Screen.SettingsMenu>(state.screen.value).sections
        assertEquals(sections.indexOf(SettingsSection.APPEARANCE) + 1, sections.indexOf(SettingsSection.MAIN_MENU))
        state.select(sections.indexOf(SettingsSection.MAIN_MENU)); state.onButton(NxButton.A)
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(SettingsSection.MAIN_MENU, settingsCategoryOf(state.screen.value))
        state.onButton(NxButton.DOWN)
        state.onButton(NxButton.B)                                       // a category: back to the menu, on Layouts
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(sections.indexOf(SettingsSection.MAIN_MENU), state.selection.value.index)
        state.onButton(NxButton.A)                                       // its row remembered
        assertEquals(1, state.selection.value.index)
    }

    @Test fun layouts_page_title_and_button_hints_rows_flip_and_persist() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuButtonHints = true }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_TITLE_HINTS)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(
            listOf(SettingsKind.PAGE_TITLE, SettingsKind.BUTTON_HINTS),
            rows.map { it.kind },
        )
        assertEquals(SettingsRow(SettingsKind.PAGE_TITLE, "Page title", "Show"), rows[0])
        assertEquals(SettingsRow(SettingsKind.BUTTON_HINTS, "Button hints", "Show"), rows[1])
        val title = rows.indexOfFirst { it.kind == SettingsKind.PAGE_TITLE }
        state.select(title); state.onButton(NxButton.A)
        assertFalse(settings.menuPageTitle)
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows[title].secondary)
        state.padStep(NxButton.LEFT); assertTrue(settings.menuPageTitle)
        state.padStep(NxButton.RIGHT); assertFalse(settings.menuPageTitle)
        assertEquals(title, state.selection.value.index)
        state.select(title + 1); state.padStep(NxButton.RIGHT)
        assertFalse(settings.menuButtonHints)
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows[title + 1].secondary)
        state.onButton(NxButton.A); assertTrue(settings.menuButtonHints)
    }

    // Layouts → Extra info, after the Game Switcher row: Show by default, A, LEFT and RIGHT flip it, it persists and the
    // highlight stays on it; unlike Page title and Button hints it is in effect in every footer mode.
    @Test fun layouts_extra_info_row_flips_and_persists() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val extra = rows.indexOfFirst { it.kind == SettingsKind.EXTRA_INFO }
        assertEquals(rows.indexOfFirst { it.kind == SettingsKind.LAYOUT_SWITCHER } + 1, extra)   // after the groups, before Reset
        assertEquals(rows.indexOfFirst { it.kind == SettingsKind.GAME_INFO } - 1, extra)
        assertEquals(rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS } - 2, extra)
        assertEquals(SettingsRow(SettingsKind.EXTRA_INFO, "Extra info", "Show"), rows[extra])
        assertTrue(settingsNxRow(rows[extra]).cycleable)
        assertTrue(state.launcherChrome().extraInfo)
        state.select(extra); state.onButton(NxButton.A)
        assertFalse(settings.menuExtraInfo)
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows[extra].secondary)
        assertFalse(state.launcherChrome().extraInfo)
        state.onFooterMode(FooterMode.BUTTONS); assertFalse(state.launcherChrome().extraInfo)   // touch only too
        state.padStep(NxButton.LEFT); assertTrue(settings.menuExtraInfo)
        state.padStep(NxButton.RIGHT); assertFalse(settings.menuExtraInfo)
        assertEquals(extra, state.selection.value.index)
    }

    // Layouts → Home stats, under Home's shelf rows: Home's strip and cards' info, apart from Extra info (the
    // game lists'); every press flips it, in every footer mode.
    @Test fun layouts_home_stats_row_flips_apart_from_extra_info() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_HOME)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val home = rows.indexOfFirst { it.kind == SettingsKind.HOME_STATS }
        assertEquals(rows.indexOfFirst { it.label == "Most played shelf" } + 1, home)
        assertEquals(SettingsRow(SettingsKind.HOME_STATS, "Stats", "Show"), rows[home])
        assertTrue(settingsNxRow(rows[home]).cycleable)
        state.select(home); state.onButton(NxButton.A)
        assertFalse(settings.menuHomeStats); assertTrue(settings.menuExtraInfo)
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows[home].secondary)
        assertFalse(state.launcherChrome().homeStats); assertTrue(state.launcherChrome().extraInfo)
        state.onFooterMode(FooterMode.BUTTONS); assertFalse(state.launcherChrome().homeStats)   // touch only too
        state.padStep(NxButton.RIGHT); assertTrue(settings.menuHomeStats)
        assertEquals(home, state.selection.value.index)
    }


    @Test fun main_menu_page_sets_each_tabs_style_then_the_game_list_style() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)                   // Layouts
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.MAIN_MENU, page.section)
        assertEquals("Layouts", page.section.label)   // the page's title
        assertEquals(
            listOf("Home" to "Grid", "Games" to "List", "Consoles" to "List", "Collections" to "List", "Tools" to "List", "Game lists" to "List", "Title and hints" to "Show",
                "Game Switcher" to "Full screen", "Extra info" to "Show", "Game info" to "Achievements", "Reset to defaults" to null),
            page.rows.map { it.label to it.secondary },
        )
        fun group(section: SettingsSection) = state.openLayoutsPage(section).map { it.label to it.secondary }
        assertEquals(listOf("Visible" to "Show", "New shelf" to "Show", "Not started shelf" to "Show", "Most played shelf" to "Show", "Stats" to "Show", "Layout" to "Grid"), group(SettingsSection.LAYOUT_HOME))
        assertEquals(listOf("Visible" to "Show", "Layout" to "List", "Background" to settings.consoleArt.label), group(SettingsSection.LAYOUT_CONSOLES))
        assertEquals(listOf("Visible" to "Show", "Layout" to "List"), group(SettingsSection.LAYOUT_COLLECTIONS))
        assertEquals(listOf("Visible" to "Show", "Layout" to "List", "App icons" to "Minimal"), group(SettingsSection.LAYOUT_TOOLS))
        assertEquals(listOf("List art" to "Screenshot", "Layout options" to "Show", "Details panel" to "Show", "Layout" to "List"), group(SettingsSection.LAYOUT_GAME_LISTS))
        assertEquals(
            listOf("Page title" to "Show", "Button hints" to "Show"),
            group(SettingsSection.LAYOUT_TITLE_HINTS),
        )
        assertEquals(listOf("Layout" to "Full screen"), group(SettingsSection.LAYOUT_SWITCHER))
        state.openSettings(SettingsSection.MAIN_MENU)
        state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.CONSOLES); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.GRID, MenuStyles.styleOf(settings.menuStyles, MenuCategory.CONSOLES))
        state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.TOOLS); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.GRID, MenuStyles.styleOf(settings.menuStyles, MenuCategory.TOOLS))
        val games = state.selectLayoutsRow(SettingsKind.GAME_LIST_STYLE); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.GRID, settings.gameListStyle)
        state.padStep(NxButton.LEFT)
        assertEquals(MenuStyle.LIST, settings.gameListStyle)
        assertEquals(games, state.selection.value.index)
        assertEquals("List", state.layoutsRows()[games].secondary)
        state.onButton(NxButton.B)                        // the group: back to Layouts
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        state.onButton(NxButton.B)                        // a category: back to the Settings menu
        assertIs<Screen.SettingsMenu>(state.screen.value)
    }


    /** A tap on row [i] as every list draws it ([nxTap]): [opens] is the list's [LocalNxTapOpens] for it (false in game lists). */
    private fun tap(state: AppState, i: Int, opens: Boolean = true) =
        nxTap(i, i == state.selection.value.index, opens, state::select) { state.openSelected() }

    /** A tap on main menu row [i], as [MainMenuScreen] provides it: a game (Continue, a pin) or a Home pinned tool takes two taps. */
    private fun mainTap(state: AppState, i: Int) =
        tap(state, i, opens = !mainRowTakesTwoTaps(assertIs<Screen.Systems>(state.screen.value).rows.getOrNull(i)))

    @Test fun one_tap_opens_a_settings_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettingsMenu()
        tap(state, 2)                                                   // Appearance, opened at once
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        val size = settings.optionTextSize
        tap(state, 4)                                                   // Text size: highlighted and stepped, as A does
        assertEquals(4, state.selection.value.index)
        assertNotEquals(size, settings.optionTextSize)
    }

    @Test fun one_tap_opens_a_retroachievements_row() = runTest {
        val (state, _) = stateWithAchievements()
        openRa(state)
        assertIs<Screen.RetroAchievements>(state.screen.value)
        tap(state, raPageRow(Screen.RaSettings(emptyList()))!!)          // Settings, in one tap
        assertIs<Screen.RaSettings>(state.screen.value)
    }

    // The launch's library path is what lets a custom GPU driver load (and keeps its crash record): the row needs one too.
    @Test fun the_3ds_download_play_row_launches_with_its_library_path() = runTest {
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), runner = runner, n3dsDownloadPlay = true)
        state.load()
        val n3ds = assertIs<Screen.Systems>(state.screen.value).tabs.flatMap { it.rows }.filterIsInstance<MainRow.System>().first { s -> s.systems.single().tag == "3DS" }
        state.openList(ListSource.Console(n3ds.systems))
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(com.nxredux.mobile.runner.N3dsDownloadPlay.TITLE, games.entries[0].game.shownName)
        tap(state, 0, opens = false)
        assertEquals(games.entries[0].game.path, runner.launched.single().gamePath)
    }

    @Test fun a_game_list_row_takes_two_taps_to_play() = runTest {
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), runner = runner, data = FakeUserData(recents = listOf(Recent(mk), Recent(tetris))))
        state.load()
        state.openList(ListSource.Recent)
        val games = assertIs<Screen.Games>(state.screen.value)
        val i = 1
        assertEquals(0, state.selection.value.index)
        tap(state, i, opens = false)                                    // highlights only
        assertTrue(runner.launched.isEmpty()); assertEquals(i, state.selection.value.index)
        tap(state, i, opens = false)                                    // the highlighted game plays
        assertEquals(1, runner.launched.size)
        assertEquals(games.entries[i].game.path, runner.launched.single().gamePath)
    }

    @Test fun a_hidden_game_takes_two_taps_to_unhide() = runTest {
        val data = FakeUserData(hidden = listOf(mario, "/Roms/Commodore 64 (C64)/Boulder Dash 2.chd"))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        openHiddenList(state)
        assertEquals(0, state.selection.value.index)
        tap(state, 1, opens = false)                                    // highlights only
        assertEquals(2, data.hidden.size); assertEquals(1, state.selection.value.index)
        tap(state, 1, opens = false)                                    // the highlighted game unhides
        assertEquals(listOf(mario), data.hidden)
    }

    @Test fun a_context_menu_over_a_game_list_opens_on_one_tap() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GBA" })
        state.onButton(NxButton.MENU)
        val menu = assertIs<Screen.Games>(state.screen.value).menu!!
        val at = menu.items.indexOfFirst { it.kind == ContextKind.EMULATOR }
        assertNotEquals(menu.index, at)
        nxTap(at, at == menu.index, opens = true, state::menuSelect) { state.menuOpen() }   // the overlay is a one-tap list
        assertNotNull(assertIs<Screen.Games>(state.screen.value).menu!!.sub)   // the Emulator submenu, in one tap
    }

    @Test fun a_main_menu_console_opens_on_one_tap() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        val menu = assertIs<Screen.Systems>(state.screen.value)
        val gba = menu.rows.indexOfFirst { (it as? MainRow.System)?.system?.tag == "GBA" }
        if (state.selection.value.index == gba) state.select(if (gba == 0) 1 else 0)
        mainTap(state, gba)
        assertEquals("GBA", assertIs<ListSource.Console>(assertIs<Screen.Games>(state.screen.value).source).system.tag)
    }

    @Test fun home_continue_and_a_pinned_game_take_two_taps() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"), Shortcut(tetris, "Tetris")))
        val state = state(MemorySettings(ContentRef("Home")), runner = runner, data = data)
        state.load(); advanceUntilIdle()
        val rows = state.screen.value.homeRows
        val pin = rows.indexOfFirst { it is MainRow.Pin }
        assertIs<MainRow.Continue>(rows[0])
        state.select(0)
        mainTap(state, pin)                                             // highlights only
        assertTrue(runner.launched.isEmpty()); assertEquals(pin, state.selection.value.index)
        mainTap(state, pin); advanceUntilIdle()                         // the highlighted pin plays
        assertEquals(mario, runner.launched.single().gamePath)
        runner.launched.clear()
        while (state.screen.value !is Screen.Systems) state.onButton(NxButton.B)
        state.selectHome { it is MainRow.Pin }                          // Tetris, back as a pin
        mainTap(state, 0)                                               // Continue: highlights only
        assertTrue(runner.launched.isEmpty()); assertEquals(0, state.selection.value.index)
    }

    @Test fun a_home_pinned_tool_takes_two_taps() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "GAME_TIME" }   // Game Tracker pinned on Home
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), FakeUserData(recents = listOf(Recent(tetris))),
            gameTime = HomeGameTime(), privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        val tool = state.screen.value.homeRows.indexOfFirst { it is MainRow.PinnedTool }
        assertTrue(tool >= 0); state.select(0)
        mainTap(state, tool); advanceUntilIdle()                        // highlights only
        assertIs<Screen.Systems>(state.screen.value); assertEquals(tool, state.selection.value.index)
        mainTap(state, tool); advanceUntilIdle()                        // the highlighted tool opens
        assertIs<Screen.GameTime>(state.screen.value)
    }

    // A Tools tab tool opens on one tap.
    @Test fun a_tools_tab_tool_opens_on_one_tap() = runTest {
        val state = b2Home(games = 6, tools = 7); state.load(); advanceUntilIdle()
        state.onHomeLayout(TALL); advanceUntilIdle()
        assertEquals(7, state.homeSheetTools().size)
        while (state.screen.value.menuTab != MenuCategory.TOOLS) state.onButton(NxButton.R1)
        val tools = assertIs<Screen.Systems>(state.screen.value)
        val settings = tools.rows.indexOfFirst { (it as? MainRow.Tool)?.row?.kind == ToolKind.SETTINGS }
        assertTrue(settings >= 0)
        if (state.selection.value.index == settings) state.select(if (settings == 0) 1 else 0)
        mainTap(state, settings); advanceUntilIdle()                    // a Tools tab tool: opened at once
        assertIs<Screen.SettingsMenu>(state.screen.value)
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), FakeUserData(recents = listOf(Recent(tetris))),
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), src, RecordingRunner(), NoopPicker(), FakeUserData(),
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

    @Test fun split_one_tap_on_a_category_from_a_page_opens_it() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.onButton(NxButton.RIGHT)   // Appearance's page, focused
        nxTap(state.settingsSections().indexOf(SettingsSection.SYSTEM), selected = false, opens = true, state::settingsCategoryTap, state::settingsCategoryTap)   // System on the dimmed left
        assertEquals(SettingsSection.SYSTEM, assertIs<Screen.Settings>(state.screen.value).section)
    }

    // A preview row with a control: one tap opens its page focused on it, its value unchanged; an opener opens its page.
    @Test fun split_one_tap_on_a_preview_row_focuses_or_opens_it() = runTest {
        val (state, settings) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN)                                   // Appearance, previewed
        val skin = settings.padSkin
        val preview = state.settingsPreview(SettingsSection.APPEARANCE)
        nxSettingRowTap(settingsTouchRow(preview.rows[0], preview.choices[0], preview.section), 0, state::settingsPreviewTap, state::settingsPreviewTap)
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(0, state.selection.value.index)
        assertEquals(skin, settings.padSkin)
        state.back()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN)                                   // Controls, previewed
        assertIs<Screen.SettingsMenu>(state.screen.value)
        val controls = state.settingsPreview(SettingsSection.CONTROLS)
        val shortcuts = controls.rows.indexOfFirst { it.kind == SettingsKind.SHORTCUTS }
        nxSettingRowTap(settingsTouchRow(controls.rows[shortcuts], controls.choices[shortcuts], controls.section), shortcuts, state::settingsPreviewTap, state::settingsPreviewTap)
        assertEquals(SettingsSection.SHORTCUTS, assertIs<Screen.Settings>(state.screen.value).section)
    }

    @Test fun one_tap_beside_ra_settings_opens_that_row() = runTest {
        val (state, _) = stateWithAchievements()
        openRaSettings(state)
        assertIs<Screen.RaSettings>(state.screen.value)
        val tap = { i: Int -> state.raParentTap(Screen.RetroAchievements, i) }
        nxTap(RaAction.entries.indexOf(RaAction.ACHIEVEMENTS), selected = false, opens = true, tap, tap)   // Achievements on the dimmed left
        advanceUntilIdle()
        assertIs<Screen.RaConsoles>(state.screen.value)
    }

    // Layouts → Button hints Hide: RetroAchievements Settings beside its page draws no hint bar and keeps no row for one.
    @Test fun ra_settings_follows_button_hints() = runTest {
        val (state, _) = stateWithAchievements()
        state.settings.menuButtonHints = false
        state.onSettingsSplit(true)
        openRaSettings(state)
        assertIs<Screen.RaSettings>(state.screen.value)
        val hidden = pageHintBarHidden(state.screen.value, state.launcherChrome().buttonHints)
        assertTrue(hidden)
        assertFalse(com.nxredux.mobile.ui.nx.hintBarDrawn(FooterMode.HINTS, hidden, always = false))
        state.settings.menuButtonHints = true
        assertFalse(pageHintBarHidden(state.screen.value, state.launcherChrome().buttonHints))
    }

    private fun TestScope.splitSettings(): Pair<AppState, MemorySettings> {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onSettingsSplit(true)
        state.openSettingsMenu()
        return state to settings
    }

    /** The first row of the open Settings page that A starts changing in two panes ([NxPadA.EDIT]), and its value's index. */
    private fun editRow(state: AppState): Int {
        val s = assertIs<Screen.Settings>(state.screen.value)
        return s.rows.indices.first { settingsTouchRow(s.rows[it], s.choices.getOrNull(it), s.section).padA == NxPadA.EDIT }
    }

    private fun valueIndex(state: AppState, row: Int): Int {
        val s = assertIs<Screen.Settings>(state.screen.value)
        return settingsTouchRow(s.rows[row], s.choices.getOrNull(row), s.section).index
    }

    @Test fun split_a_starts_changing_a_row_left_right_step_it_and_b_stops() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)   // Appearance
        val row = editRow(state)
        state.select(row)
        val before = valueIndex(state, row)
        state.onButton(NxButton.A)                                         // changing it: nothing changed yet
        assertEquals(RowEdit(SettingsSection.APPEARANCE, row), state.rowEdit.value)
        assertEquals(before, valueIndex(state, row))
        state.onButton(NxButton.RIGHT)                                     // RIGHT steps it
        assertNotEquals(before, valueIndex(state, row))
        state.onButton(NxButton.LEFT)                                      // LEFT steps it back, still on the page
        assertEquals(before, valueIndex(state, row))
        state.onButton(NxButton.B)                                         // B stops changing, the page stays
        assertNull(state.rowEdit.value)
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        state.onButton(NxButton.RIGHT)                                     // not changing: RIGHT leaves it alone
        assertEquals(before, valueIndex(state, row))
    }

    @Test fun one_page_left_right_wait_for_a_then_change_the_row() = runTest {
        val (state, _) = splitSettings()
        state.onSettingsSplit(false)
        state.openSettings(SettingsSection.APPEARANCE)
        val row = editRow(state)
        state.select(row)
        val before = valueIndex(state, row)
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.LEFT)       // not changing: the sides do nothing
        assertEquals(before, valueIndex(state, row))
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        state.onButton(NxButton.A)
        assertEquals(RowEdit(SettingsSection.APPEARANCE, row), state.rowEdit.value)
        state.onButton(NxButton.RIGHT)
        assertNotEquals(before, valueIndex(state, row))
        state.onButton(NxButton.DOWN); state.onButton(NxButton.UP)          // only A or B end the change
        assertEquals(RowEdit(SettingsSection.APPEARANCE, row), state.rowEdit.value)
        assertEquals(row, state.selection.value.index)
        state.onButton(NxButton.B)                                         // done, still on the page
        assertNull(state.rowEdit.value)
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
    }

    @Test fun split_right_or_a_moves_into_the_category_and_b_comes_back_on_it() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN)   // Appearance, live in the right pane
        assertEquals(settingsPreviewRows(state, SettingsSection.APPEARANCE), state.settingsPreview(SettingsSection.APPEARANCE).rows)
        state.onButton(NxButton.RIGHT)                                  // into the right pane, on its first row
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN)
        state.onButton(NxButton.B)                                      // back to the left pane, same category
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(2, state.selection.value.index)
        state.onButton(NxButton.A)                                      // A goes in too, on the remembered row
        assertEquals(2, state.selection.value.index)
    }

    @Test fun without_the_split_right_on_the_menu_does_nothing() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettingsMenu()
        state.onButton(NxButton.RIGHT)
        assertIs<Screen.SettingsMenu>(state.screen.value)
    }

    private fun resetRow(state: AppState) =
        assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }

    @Test fun split_left_on_a_page_goes_back_to_the_sections() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        state.select(resetRow(state))                                   // no value
        state.onButton(NxButton.LEFT)                                   // two panes: LEFT is the left pane, as B
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(2, state.selection.value.index)                    // on Appearance
    }

    @Test fun split_right_on_a_page_opens_a_sub_page_row_and_leaves_any_other_row() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)   // Appearance
        state.select(resetRow(state))                                   // no value, opens nothing
        state.onButton(NxButton.RIGHT)
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        assertFalse(assertIs<Screen.Settings>(state.screen.value).confirmReset)   // not A
        state.onButton(NxButton.B)
        state.onButton(NxButton.UP); state.onButton(NxButton.A)         // Emulators
        state.select(0); state.onButton(NxButton.RIGHT)                 // Default emulators' ›: as A
        assertEquals(SettingsSection.DEFAULT_EMULATORS, assertIs<Screen.Settings>(state.screen.value).section)
    }

    @Test fun split_held_left_on_a_sub_page_goes_up_one_level_only() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.RIGHT)  // Emulators
        state.select(0); state.onButton(NxButton.A)                     // Default emulators
        state.onButton(NxButton.LEFT)                                   // up to Emulators
        repeat(3) { state.onButton(NxButton.LEFT, repeat = true) }      // the held press's repeats
        assertEquals(SettingsSection.EMULATORS, assertIs<Screen.Settings>(state.screen.value).section)
    }

    @Test fun split_sub_pages_open_in_the_right_pane_and_b_goes_up_one_level_then_left() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.RIGHT)  // Emulators
        state.select(0); state.onButton(NxButton.A)                     // Default emulators
        assertEquals(SettingsSection.DEFAULT_EMULATORS, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(SettingsPane.RIGHT, settingsPane(state.screen.value))
        assertEquals(SettingsSection.EMULATORS, settingsCategoryOf(state.screen.value))
        state.onButton(NxButton.B)
        assertEquals(SettingsSection.EMULATORS, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(0, state.selection.value.index)   // back on Default emulators
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(1, state.selection.value.index)
    }

    @Test fun split_layouts_is_a_category_of_its_own_beside_appearance() = runTest {
        val (state, _) = splitSettings()
        repeat(3) { state.onButton(NxButton.DOWN) }                     // Layouts, live in the right pane
        assertEquals(settingsPreviewRows(state, SettingsSection.MAIN_MENU), state.settingsPreview(SettingsSection.MAIN_MENU).rows)
        state.onButton(NxButton.RIGHT)
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(SettingsSection.MAIN_MENU, settingsCategoryOf(state.screen.value))
        state.onButton(NxButton.B)                                      // one B: the left pane, on Layouts
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(3, state.selection.value.index)
    }

    @Test fun turning_the_split_off_and_on_changes_what_right_does_on_a_category() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN)   // Appearance
        state.onSettingsSplit(false)
        state.onButton(NxButton.RIGHT)                                  // one page: RIGHT on the root does nothing
        assertIs<Screen.SettingsMenu>(state.screen.value); assertEquals(2, state.selection.value.index)
        state.onSettingsSplit(true)
        state.onButton(NxButton.RIGHT)                                  // two panes again: into the same category
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
    }

    @Test fun split_a_category_tap_waits_for_the_remove_confirm() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.addExtra(ContentRef("sd/Loose"))
        state.onSettingsSplit(true)
        state.openSettingsMenu()
        state.openSettings(SettingsSection.LIBRARY)
        state.select(rowIndex(state, SettingsKind.EXTRA)); state.openSelected()   // Remove folder?
        val confirm = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(settings.extraFolders[0], confirm.confirmRemove)
        state.settingsCategoryTap(1)
        assertEquals(confirm, state.screen.value)
        assertEquals(1, settings.extraFolders.size)
    }

    /** Every screen [state] shows from now on, in order (an unconfined collector sees each one). */
    private fun TestScope.screenLog(state: AppState): List<Screen> {
        val log = mutableListOf<Screen>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.screen.collect { log += it } }
        return log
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

    @Test fun a_category_tap_off_the_settings_panes_leaves_the_roots_row_alone() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN)   // Appearance
        state.onButton(NxButton.B)                                              // Tools: the root remembers Appearance
        state.settingsCategoryTap(3)                                            // a stale tap from a page drawn whole
        state.openSettingsMenu()
        assertEquals(2, state.selection.value.index)
    }

    // One tap on another section opens it, even from a sub-page; B then lands on the section list on it.
    @Test fun split_tapping_a_category_from_a_sub_page_opens_it() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.onButton(NxButton.RIGHT)
        state.select(2); state.onButton(NxButton.A)                     // a sub-page
        state.settingsCategoryTap(3)
        assertEquals(state.settingsSections()[3], assertIs<Screen.Settings>(state.screen.value).section)
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(3, state.selection.value.index)
    }

    // One tap on a section of the Settings root opens it (no select-then-open).
    @Test fun a_tap_on_a_section_opens_it_at_once() = runTest {
        val (state, _) = splitSettings()
        state.settingsCategoryTap(4)
        assertEquals(state.settingsSections()[4], assertIs<Screen.Settings>(state.screen.value).section)
    }

    @Test fun split_tapping_a_row_of_the_preview_opens_the_category_on_that_row() = runTest {
        val (state, _) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN)   // Appearance
        state.settingsPreviewTap(1)
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.B)
        assertEquals(2, state.selection.value.index)                    // the menu on Appearance
    }

    private fun settingsPreviewRows(state: AppState, section: SettingsSection): List<SettingsRow> {
        val back = state.screen.value to state.selection.value
        state.openSettings(section)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        state.onButton(NxButton.B)
        assertEquals(back.first, state.screen.value); assertEquals(back.second, state.selection.value)
        return rows
    }

    @Test fun game_lists_are_drawn_in_the_game_list_style() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.LIST }
        val state = state(settings)
        assertEquals(MenuStyle.LIST, state.styleOf(Screen.Games(ListSource.Recent, emptyList())))
    }

    @Test fun b_from_settings_lands_on_tools_and_r1_wraps_to_home() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, data = FakeUserData(recents = listOf(Recent(tetris))))
        state.load()
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.L1)                                     // Tools (wraps)
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }); state.onButton(NxButton.A)
        // By section and kind, not by DOWN presses, so the test does not depend on the category order.
        state.select(state.settingsSections().indexOf(SettingsSection.MAIN_MENU)); state.onButton(NxButton.A)   // Layouts
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.CONSOLES); state.padStep(NxButton.RIGHT)   // Consoles: Grid
        repeat(3) { state.onButton(NxButton.B) }                        // Layouts, the Settings menu, the main menu
        advanceUntilIdle()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.TOOLS, s.category)                    // B from the Settings menu lands on Tools
        assertTrue(state.selection.value.index in 0 until s.rows.size)
        state.onButton(NxButton.R1)                                     // wraps to the first tab: Home
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
    }

    /** System's About group: the rows between its label and the gap before Licenses. */
    private fun aboutGroup(st: AppState): List<SettingsRow> {
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        val from = rows.indexOfFirst { it.kind == SettingsKind.SECTION && it.label == "About" } + 1
        val to = rows.indexOfFirst { it.kind == SettingsKind.SECTION && it.label == "Licenses" } - 1
        return rows.subList(from, to)
    }

    private val aboutInfo = AppInfo(
        "1.2.3", 7, "abc1234-dirty", "2026-09-30T23:30:00+08:00", "Android 15 (API 35)", "Samsung SM-F956B", "Qualcomm SM8650", 16,
    )

    @Test fun the_about_rows_show_the_injected_info_and_info_rows_do_nothing_on_a() = runTest {
        val gpu = CompletableDeferred<String?>()
        var asked = 0
        val state = AppState(
            AppDeps(
                MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), appInfo = aboutInfo,
                deviceGpu = { asked++; gpu.await() }, compute = UnconfinedTestDispatcher(testScheduler),
            ),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load()
        assertEquals(0, asked)                                          // not at start: only when About shows
        state.openSettings(SettingsSection.SYSTEM)
        val released = formatInstallDate(isoEpochMillis("2026-09-30T23:30:00+08:00")!!)
        fun rows(gpuValue: String) = listOf(
            SettingsRow(SettingsKind.INFO, "NX Redux", "1.2.3 (7)"),
            SettingsRow(SettingsKind.INFO, "Build", "abc1234-dirty"),
            SettingsRow(SettingsKind.INFO, "Released", released),
            SettingsRow(SettingsKind.INFO, "Platform", "Android 15 (API 35)"),
            SettingsRow(SettingsKind.INFO, "Device", "Samsung SM-F956B"),
            SettingsRow(SettingsKind.INFO, "Chip", "Qualcomm SM8650"),
            SettingsRow(SettingsKind.INFO, "GPU", gpuValue),
            SettingsRow(SettingsKind.INFO, "Page size", "16 KB"),
            SettingsRow(SettingsKind.COPY_INFO, "Copy device info"),
        )
        assertEquals(rows("…"), aboutGroup(state))
        gpu.complete("Adreno (TM) 750")
        val s = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(rows("Adreno (TM) 750"), aboutGroup(state))        // the page re-reads its rows when the GPU lands
        state.select(s.rows.indexOfFirst { it.kind == SettingsKind.INFO })
        val on = state.screen.value
        state.onButton(NxButton.A); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        assertEquals(on, state.screen.value)
        assertNull(state.error.value)
        assertNull(state.notice.value)
        state.onButton(NxButton.B); state.openSettings(SettingsSection.SYSTEM)
        assertEquals(1, asked)                                          // asked once per AppState
    }

    @Test fun a_failed_gpu_query_reads_unknown() = runTest {
        val state = AppState(
            AppDeps(
                MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), appInfo = aboutInfo,
                deviceGpu = { throw IllegalStateException("no EGL") }, compute = UnconfinedTestDispatcher(testScheduler),
            ),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        assertEquals("Unknown", assertIs<Screen.Settings>(state.screen.value).rows.first { it.label == "GPU" }.secondary)
    }

    @Test fun copy_device_info_waits_for_the_gpu_then_copies_and_shows_a_notice() = runTest {
        val gpu = CompletableDeferred<String?>()
        val copied = mutableListOf<String>()
        val state = AppState(
            AppDeps(
                MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), appInfo = aboutInfo,
                deviceGpu = { gpu.await() }, copyText = { copied += it }, compute = UnconfinedTestDispatcher(testScheduler),
            ),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(SettingsKind.COPY_INFO, aboutGroup(state).last().kind)   // no updater: no update row
        state.select(rows.indexOfFirst { it.kind == SettingsKind.COPY_INFO })
        state.onButton(NxButton.A)
        assertEquals(emptyList(), copied)                               // the GPU is still being asked
        gpu.complete("Mali-G715")
        assertEquals(listOf(aboutCopyText(aboutInfo, "Mali-G715")), copied)
        assertEquals("Device info copied", state.notice.value)
        state.openSelected()                                            // a tap on the row copies too
        assertEquals(2, copied.size)
    }

    @Test fun the_main_menu_row_survives_tools_settings_and_a_section() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        val systems = assertIs<Screen.Systems>(state.screen.value).systems
        state.select(systems.size - 1)                                  // the last console
        state.onButton(NxButton.R1)                                     // Tools
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Settings
        repeat(2) { state.onButton(NxButton.DOWN) }; state.onButton(NxButton.A)   // Appearance
        state.onButton(NxButton.DOWN)
        repeat(2) { state.onButton(NxButton.B) }
        state.screen.value.toolRows()
        assertEquals(ListSelection(1, 2), state.selection.value)       // Tools: back on Settings
        state.onButton(NxButton.L1)                                     // Consoles: its row survived
        assertEquals(ListSelection(systems.size - 1, systems.size), state.selection.value)
        state.onButton(NxButton.R1)                                     // Tools again: still on Settings
        state.onButton(NxButton.A)
        assertEquals(ListSelection(2, 6), state.selection.value)       // Settings menu: back on Appearance
        state.onButton(NxButton.A)
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(1, state.selection.value.index)                    // the section's row is remembered too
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

    @Test fun adding_an_extra_from_the_first_setup_offer_lands_on_systems_after_its_summary() = runTest {
        val state = state(MemorySettings())
        state.load()
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.addExtra(ContentRef("sd/Loose"))
        assertIs<Screen.FolderSummary>(state.screen.value)
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)                                         // Continue
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun the_select_hint_shows_only_when_the_selected_row_acts() {
        val info = listOf(SettingsRow(SettingsKind.INFO, "NX Redux", "1"), SettingsRow(SettingsKind.INFO, "Platform", "x"))
        assertEquals(listOf(Hint(NxButton.B, "Back")), settingsHints(info, 0))
        assertEquals(listOf(Hint(NxButton.B, "Back")), settingsHints(info, -1))
        val about = info + SettingsRow(SettingsKind.COPY_INFO, "Copy device info")
        assertEquals(listOf(Hint(NxButton.B, "Back")), settingsHints(about, 1))
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Copy")), settingsHints(about, 2))
        val appearance = listOf(SettingsRow(SettingsKind.PAD_THEME, "Pad theme"), SettingsRow(SettingsKind.RESET_DEFAULTS, "Reset to defaults"))
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Select")), settingsHints(appearance, 1))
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

    // --- RetroAchievements tool ---

    private class RaFixture(val state: AppState, val store: FakeRaStore, val http: FakeRaHttp, val controller: RaController, val hasher: FakeRaHasher = FakeRaHasher())

    /** The Tools setup plus an achievements controller on fakes (no cheat DB controller). */
    private fun TestScope.raFixture(
        home: RaHomeTree? = null, index: LibraryIndex? = null, hasher: FakeRaHasher = FakeRaHasher(), roms: FakeRomsSource = source, ownKeyboard: Boolean = false,
        store: FakeRaStore = FakeRaStore(), settings: MemorySettings = MemorySettings(ContentRef("Home")),   // a home, so the main menu (and its Tools tab) is built
        files: PrivateFiles = MemoryPrivateFiles(), log: (String) -> Unit = {}, launcher: AppLauncher? = null,
    ): RaFixture {
        val http = FakeRaHttp()
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val controller = RaController(if (home == null) fakePlatform(store, http, hasher) else fakePlatform(store, http, hasher, home = home), settings, { index }, scope, now = { 0L })
        val deps = AppDeps(settings, roms, RecordingRunner(), NoopPicker(), achievements = controller, ownKeyboard = ownKeyboard, compute = UnconfinedTestDispatcher(testScheduler), privateFiles = files, log = log, launcher = launcher)
        return RaFixture(AppState(deps, scope).also { it.load() }, store, http, controller, hasher)
    }
    private fun TestScope.stateWithAchievements(): Pair<AppState, FakeRaStore> = raFixture().let { it.state to it.store }

    // Download all opens its progress page; B leaves it running (the page's row brings it back); Y pauses, X cancels after a confirm.
    @Test fun download_all_opens_its_progress_and_back_leaves_it_running() = runTest {
        val games = listOf("Zelda", "Metroid").map { IndexedGame("home", "d", "$it.gba", "r$it", "f", it) }
        val index = LibraryIndex(2, "home", emptyList(), emptyMap(), listOf(IndexedSystem("GBA", "GBA", games = games)))
        val hasher = FakeRaHasher().apply { hashes["Zelda.gba"] = "a".repeat(32); hashes["Metroid.gba"] = "b".repeat(32) }
        val f = raFixture(index = index, hasher = hasher); val state = f.state
        val held = CompletableDeferred<Unit>()
        f.http.responders["gameid"] = { held.await(); RaResponse(200, """{"Success":true,"GameID":0}""") }
        f.store.put(RaPaths.login(), """{"Success":true,"User":"me","Token":"tok","SoftcoreScore":1}""")
        state.settings.raToken = "tok"; state.settings.raUsername = "me"
        openRaSettings(state)
        state.select(state.raSettings().rows.indexOfFirst { it.kind == RaSettingKind.DOWNLOAD_ALL }); state.onButton(NxButton.A)
        assertIs<Screen.RaDownload>(state.screen.value)
        assertEquals(listOf("Zelda", "Metroid"), f.controller.download.value!!.items.map { it.name })
        state.onButton(NxButton.B)                                         // back: the download goes on
        assertIs<Screen.RetroAchievements>(state.screen.value)
        assertIs<RaState.Prefetching>(f.controller.state.value)
        val rows = raRows(f.controller.state.value, f.controller.download.value)
        assertEquals(RaAction.DOWNLOAD, rows.last())
        assertEquals("Progress (0/2)", raRowLabel(RaAction.DOWNLOAD, f.controller.download.value))
        state.select(rows.lastIndex); state.onButton(NxButton.A)          // the row: the page again
        assertIs<Screen.RaDownload>(state.screen.value)
        state.onButton(NxButton.Y)                                         // pause (after the game in flight)
        assertEquals(true, assertIs<RaState.Prefetching>(f.controller.state.value).paused)
        state.onButton(NxButton.X)                                         // cancel asks first
        assertEquals(true, assertIs<Screen.RaDownload>(state.screen.value).confirmCancel)
        state.onButton(NxButton.A)
        assertEquals(false, assertIs<Screen.RaDownload>(state.screen.value).confirmCancel)
        assertEquals(RaDownloadPhase.CANCELLED, f.controller.download.value!!.phase)
        assertIs<RaState.Idle>(f.controller.state.value)
        held.complete(Unit)
    }

    // A finished download's page offers Done: A clears it, back on the RetroAchievements page with no Progress row.
    @Test fun done_clears_a_finished_download_and_its_progress_row() = runTest {
        val games = listOf("Zelda").map { IndexedGame("home", "d", "$it.gba", "r$it", "f", it) }
        val index = LibraryIndex(2, "home", emptyList(), emptyMap(), listOf(IndexedSystem("GBA", "GBA", games = games)))
        val f = raFixture(index = index, hasher = FakeRaHasher()); val state = f.state   // unreadable: skipped at once
        f.store.put(RaPaths.login(), """{"Success":true,"User":"me","Token":"tok","SoftcoreScore":1}""")
        state.settings.raToken = "tok"; state.settings.raUsername = "me"
        openRaSettings(state)
        state.select(state.raSettings().rows.indexOfFirst { it.kind == RaSettingKind.DOWNLOAD_ALL }); state.onButton(NxButton.A)
        advanceUntilIdle()
        assertIs<Screen.RaDownload>(state.screen.value)                  // its page, though it ended at once
        assertEquals(RaDownloadPhase.DONE, f.controller.download.value!!.phase)
        state.onButton(NxButton.B)                                         // back: its row reopens it
        val rows = raRows(f.controller.state.value, f.controller.download.value)
        state.select(rows.indexOf(RaAction.DOWNLOAD)); state.onButton(NxButton.A)
        assertIs<Screen.RaDownload>(state.screen.value)
        state.onButton(NxButton.A)                                         // Done
        assertIs<Screen.RetroAchievements>(state.screen.value)
        assertNull(f.controller.download.value)
        assertTrue(RaAction.DOWNLOAD !in raRows(f.controller.state.value, f.controller.download.value))
    }

    /** An RA fixture with onboarding to do, resumed at RetroAchievements sign-in. */
    private fun TestScope.raOnboarding(): RaFixture {
        val store = FakeRaStore(); val http = FakeRaHttp()
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = OnboardingStep.RA_SIGN_IN.name }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val controller = RaController(fakePlatform(store, http), settings, { null }, scope, now = { 0L })
        return RaFixture(AppState(AppDeps(settings, source, RecordingRunner(), NoopPicker(), achievements = controller, compute = UnconfinedTestDispatcher(testScheduler)), scope).also { it.load() }, store, http, controller)
    }

    // a rotation or a controller while the sign-in prompt is open keeps the prompt and what was typed.
    @Test fun a_device_change_keeps_the_sign_in_prompt_and_its_typing() = runTest {
        val f = raOnboarding(); val state = f.state
        state.select(0); state.onButton(NxButton.A)
        state.onboardingDraftUser("someone")
        state.onPadContext(portrait = false, controller = true)
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertTrue(s.prompt)
        assertEquals("someone", s.draftUser)
    }

    // Onboarding's sign-in: a failed one stays with the error; a good one goes on to the download offer, which starts it.
    @Test fun onboarding_sign_in_failure_stays_and_success_offers_the_download() = runTest {
        val f = raOnboarding(); val state = f.state
        assertEquals(OnboardingStep.RA_SIGN_IN, assertIs<Screen.Onboarding>(state.screen.value).step)
        f.http.on("login2", body = """{"Success":false,"Error":"Bad password"}""")
        state.select(0); state.onButton(NxButton.A)
        assertTrue(assertIs<Screen.Onboarding>(state.screen.value).prompt)
        state.onboardingDraftUser("me"); state.onboardingDraftPassword("wrong"); state.onButton(NxButton.A)
        advanceUntilIdle()
        if (state.error.value != null) state.onButton(NxButton.A)          // the failure's own message, dismissed
        val failed = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(OnboardingStep.RA_SIGN_IN, failed.step)
        assertFalse(failed.prompt)
        assertTrue(failed.details.any { "Bad password" in it }, "${failed.details}")
        f.http.on("login2", body = """{"Success":true,"User":"Me","Token":"tok","Score":1,"SoftcoreScore":5}""")
        state.select(0); state.onButton(NxButton.A)
        state.onboardingDraftUser("me"); state.onboardingDraftPassword("right"); state.onButton(NxButton.A)
        advanceUntilIdle()
        val offer = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(OnboardingStep.RA_DOWNLOAD, offer.step)
        assertEquals(listOf("Download now", "Skip"), offer.rows.map { it.label })
    }

    // The setup sign-in prompt is a text box: the d-pad goes to its fields (DOWN to the password), not to the page.
    @Test fun the_onboarding_sign_in_prompt_takes_the_d_pad_as_text_entry() = runTest {
        val state = raOnboarding().state
        assertFalse(state.textEntryOpen)
        state.select(0); state.onButton(NxButton.A)
        assertTrue(state.textEntryOpen)
        state.onButton(NxButton.B)
        assertFalse(state.textEntryOpen)
    }

    // A sign-in still running when the user skips on still counts: once it succeeds, the download offer follows.
    @Test fun a_sign_in_that_ends_after_skip_still_offers_the_download() = runTest {
        val f = raOnboarding(); val state = f.state
        val answer = kotlinx.coroutines.CompletableDeferred<Unit>()
        f.http.responders["login2"] = { answer.await(); com.nxredux.mobile.achievements.RaResponse(200, """{"Success":true,"User":"Me","Token":"tok","Score":1,"SoftcoreScore":5}""") }
        state.select(0); state.onButton(NxButton.A)
        state.onboardingDraftUser("me"); state.onboardingDraftPassword("right"); state.onButton(NxButton.A)
        runCurrent()
        state.select(1); state.onButton(NxButton.A)                          // Skip while it signs in
        val next = assertIs<Screen.Onboarding>(state.screen.value).step
        assertTrue(next != OnboardingStep.RA_SIGN_IN && next != OnboardingStep.RA_DOWNLOAD)
        answer.complete(Unit); advanceUntilIdle()
        assertEquals(next, assertIs<Screen.Onboarding>(state.screen.value).step)   // the page stays
        state.onButton(NxButton.B)                                           // the download offer is a step now
        assertEquals(OnboardingStep.RA_DOWNLOAD, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    @Test fun onboarding_b_closes_the_sign_in_prompt() = runTest {
        val state = raOnboarding().state
        state.select(0); state.onButton(NxButton.A)
        state.onButton(NxButton.B)
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertFalse(s.prompt); assertEquals(OnboardingStep.RA_SIGN_IN, s.step)
    }
    private fun TestScope.stateWithAchievementsHttp(): Pair<AppState, FakeRaHttp> = raFixture().let { it.state to it.http }

    @Test fun the_page_opens_on_profile_and_back_returns_to_its_row() = runTest {
        val (state, _) = stateWithAchievements()
        state.openTools(); state.select(1); state.openSelected()
        assertIs<Screen.RetroAchievements>(state.screen.value)
        state.openSelected()                                                   // Profile, the first word
        assertEquals(Screen.RaProfile, state.screen.value)
        assertEquals(RaParent(Screen.RetroAchievements, RaAction.entries.indexOf(RaAction.PROFILE)), state.raParent(state.screen.value))
        state.onButton(NxButton.A); state.onButton(NxButton.DOWN)              // a page to read: nothing to open or move
        assertEquals(Screen.RaProfile, state.screen.value)
        state.onButton(NxButton.B)
        assertIs<Screen.RetroAchievements>(state.screen.value)
        assertEquals(RaAction.entries.indexOf(RaAction.PROFILE), state.selection.value.index)
        state.openSelected(); assertTrue(state.back())                         // the system back leaves it too
        assertIs<Screen.RetroAchievements>(state.screen.value)
    }

    @Test fun tools_lists_retroachievements_by_name_and_opens_its_page() = runTest {
        val (state, _) = stateWithAchievements()
        state.openTools()
        assertEquals(listOf("Cheats & Patches", "RetroAchievements", "NX Settings"), state.screen.value.toolRows().map { it.label })
        assertTrue(state.screen.value.toolRows().all { it.secondary == null })   // titles only
        state.select(1); state.openSelected()
        assertIs<Screen.RetroAchievements>(state.screen.value)
        assertEquals(RaAction.entries.indexOf(RaAction.PROFILE), state.selection.value.index)   // the page opens on Profile
        repeat(3) { state.onButton(NxButton.DOWN) }; state.openSelected()   // Settings
        assertIs<Screen.RaSettings>(state.screen.value)
        assertTrue(state.back()); assertIs<Screen.RetroAchievements>(state.screen.value)
        assertEquals(RaAction.entries.indexOf(RaAction.SETTINGS), state.selection.value.index)   // Settings stays highlighted
        assertTrue(state.back()); state.screen.value.toolRows()
        assertEquals(1, state.selection.value.index)   // RetroAchievements stays highlighted
    }

    /**
     * Three cached games, two achievements each: Alpha and Beta on Game Boy Advance, Gamma on Super Nintendo ES (by their
     * RetroAchievements consoles: no library pointer); on the RetroAchievements page.
     */
    private fun TestScope.raBrowser(): AppState = raBrowserWithStore().first
    private fun TestScope.raBrowserWithStore(): Pair<AppState, FakeRaStore> {
        val (state, store) = stateWithAchievements()
        for ((c, t, console) in listOf(Triple('a', "Alpha", RaConsoles.GBA), Triple('b', "Beta", RaConsoles.GBA), Triple('c', "Gamma", RaConsoles.SNES))) {
            store.put(RaPaths.sets(c.toString().repeat(32)), setsJson(c.code, title = t, consoleId = console, achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"},{"ID":2,"Title":"Second","Points":5,"BadgeName":"2"}"""))
        }
        openRa(state)
        assertIs<Screen.RetroAchievements>(state.screen.value)
        return state to store
    }

    @Test fun achievements_lists_consoles_then_a_consoles_games_then_a_games_achievements() = runTest {
        val (state, store) = raBrowserWithStore()
        state.openSelected()                                                              // Achievements
        val consoles = assertIs<Screen.RaConsoles>(state.screen.value)
        assertEquals(listOf("Game Boy Advance", "Super Nintendo ES"), consoles.consoles.map { it.name })
        assertEquals(listOf(2, 1), consoles.consoles.map { it.games.size })
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.DOWN)
        store.reads.clear(); store.beforeList = { error("no read opening a console") }
        state.openSelected()                                                              // Super Nintendo ES: from what was read
        val snes = assertIs<Screen.RaGames>(state.screen.value)
        assertEquals("Super Nintendo ES", snes.console); assertEquals(listOf("Gamma"), snes.games.map { it.title })
        assertTrue(store.reads.isEmpty()); assertFalse(state.loading.value)
        store.beforeList = {}
        state.openSelected()                                                              // Gamma
        assertEquals("Gamma", assertIs<Screen.RaGame>(state.screen.value).game.title)
        // B steps up one level at a time, each landing on the row it left.
        assertTrue(state.back()); assertEquals(snes, state.screen.value); assertEquals(0, state.selection.value.index)
        assertTrue(state.back()); assertIs<Screen.RaConsoles>(state.screen.value); assertEquals(1, state.selection.value.index)
        assertTrue(state.back()); assertIs<Screen.RetroAchievements>(state.screen.value)
        assertEquals(RaAction.entries.indexOf(RaAction.ACHIEVEMENTS), state.selection.value.index)
    }

    @Test fun no_cached_games_lists_no_consoles() = runTest {
        val (state, _) = stateWithAchievements()
        openRa(state); state.openSelected()
        assertEquals(emptyList(), assertIs<Screen.RaConsoles>(state.screen.value).consoles)
        assertTrue(state.back()); assertIs<Screen.RetroAchievements>(state.screen.value)
    }

    @Test fun a_on_a_game_page_opens_the_achievement_on_every_window() = runTest {
        val state = raBrowser()
        state.openSelected(); state.openSelected(); state.openSelected()   // Achievements → Game Boy Advance → Alpha
        assertIs<Screen.RaGame>(state.screen.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)   // A opens the detail
        assertEquals("Second", assertIs<Screen.RaAchievement>(state.screen.value).achievement.title)
    }

    @Test fun the_column_browser_left_pane_is_the_level_each_screen_came_from() = runTest {
        val state = raBrowser()
        assertNull(state.raParent(state.screen.value))                                   // the page: whole
        state.openSelected()                                                              // Achievements
        val consoles = assertIs<Screen.RaConsoles>(state.screen.value)
        assertEquals(RaParent(Screen.RetroAchievements, RaAction.entries.indexOf(RaAction.ACHIEVEMENTS)), state.raParent(consoles))
        state.openSelected()                                                              // Game Boy Advance
        val games = assertIs<Screen.RaGames>(state.screen.value)
        assertEquals(RaParent(consoles, 0), state.raParent(games))                        // the consoles, Game Boy Advance lit
        state.onButton(NxButton.DOWN); state.openSelected()                               // Beta
        val beta = assertIs<Screen.RaGame>(state.screen.value)
        assertEquals(RaParent(games, 1), state.raParent(beta))                            // the games list, Beta lit
        state.onButton(NxButton.Y); state.onButton(NxButton.DOWN); state.openSelected()   // locked only, Second
        val second = assertIs<Screen.RaAchievement>(state.screen.value)
        val parent = assertNotNull(state.raParent(second))
        assertTrue(assertIs<Screen.RaGame>(parent.screen).lockedOnly); assertEquals(1, parent.row)   // its list, filter and row
        // B steps back one level each time, the columns shifting right; the page is whole again at the end.
        assertTrue(state.back()); assertEquals(beta.copy(lockedOnly = true), state.screen.value); assertEquals(1, state.selection.value.index)
        assertTrue(state.back()); assertIs<Screen.RaGames>(state.screen.value); assertEquals(1, state.selection.value.index)
        assertTrue(state.back()); assertIs<Screen.RaConsoles>(state.screen.value); assertEquals(0, state.selection.value.index)
        assertTrue(state.back()); assertIs<Screen.RetroAchievements>(state.screen.value); assertNull(state.raParent(state.screen.value))
        // LEFT never leaves the focused pane.
        state.openSelected(); state.onButton(NxButton.LEFT); assertIs<Screen.RaConsoles>(state.screen.value)
        state.openSelected(); state.onButton(NxButton.LEFT); assertIs<Screen.RaGames>(state.screen.value)
        state.openSelected(); state.onButton(NxButton.LEFT); assertIs<Screen.RaGame>(state.screen.value)
        state.openSelected(); state.onButton(NxButton.LEFT); assertIs<Screen.RaAchievement>(state.screen.value)
    }

    @Test fun one_tap_on_the_dimmed_left_pane_opens_that_row_in_place() = runTest {
        val state = raBrowser()
        state.openSelected(); state.openSelected(); state.openSelected()                  // Achievements → Game Boy Advance → Alpha
        val games = assertNotNull(state.raParent(state.screen.value)).screen
        val onGames = { i: Int -> state.raParentTap(games, i) }
        val seen = mutableListOf<Screen>()
        val watch = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.screen.collect { seen += it } }
        nxTap(1, selected = false, opens = true, onGames, onGames)                         // Beta on the left
        advanceUntilIdle()
        assertEquals("Beta", assertIs<Screen.RaGame>(state.screen.value).game.title)
        // Straight from Alpha's page to Beta's: the games list never shows on the right in between.
        assertEquals(listOf("Alpha", "Beta"), seen.map { assertIs<Screen.RaGame>(it).game.title })
        assertEquals(1, assertNotNull(state.raParent(state.screen.value)).row)             // now lit on the left
        nxTap(1, selected = true, opens = true, onGames, onGames)                          // the lit one: already open
        assertEquals("Beta", assertIs<Screen.RaGame>(state.screen.value).game.title)
        state.openSelected()                                                              // First
        val list = assertNotNull(state.raParent(state.screen.value)).screen
        val onList = { i: Int -> state.raParentTap(list, i) }
        seen.clear()
        nxTap(1, selected = false, opens = true, onList, onList)                           // Second on the left
        assertEquals("Second", assertIs<Screen.RaAchievement>(state.screen.value).achievement.title)
        assertEquals(listOf("Second"), seen.map { assertIs<Screen.RaAchievement>(it).achievement.title })   // no game page between
        watch.cancel()
        assertEquals(1, assertNotNull(state.raParent(state.screen.value)).row)
        onGames(0); assertIs<Screen.RaAchievement>(state.screen.value)                     // a pane no longer beside it: nothing
        state.back(); state.back()                                                        // the games list
        val consoles = assertNotNull(state.raParent(state.screen.value)).screen
        val onConsoles = { i: Int -> state.raParentTap(consoles, i) }
        nxTap(1, selected = false, opens = true, onConsoles, onConsoles)                   // Super Nintendo ES on the left
        assertEquals("Super Nintendo ES", assertIs<Screen.RaGames>(state.screen.value).console)
        assertEquals(1, assertNotNull(state.raParent(state.screen.value)).row)
        state.back()                                                                      // the consoles
        val page = { i: Int -> state.raParentTap(Screen.RetroAchievements, i) }
        nxTap(raPageRow(Screen.RaSettings(emptyList()))!!, selected = false, opens = true, page, page)   // Settings on the page
        assertIs<Screen.RaSettings>(state.screen.value)                                   // RetroAchievements Settings, split
        nxTap(RaAction.entries.indexOf(RaAction.ACHIEVEMENTS), selected = false, opens = true, page, page)   // Achievements again
        advanceUntilIdle()
        assertIs<Screen.RaConsoles>(state.screen.value)
    }

    @Test fun achievements_browser_shows_cached_games_then_their_achievements() = runTest {
        val gba = "Game Boy Advance (GBA)"; val badgeDir = "home/Roms/$gba/.retroachievements/badges/42"
        val tree = RaHomeTree(FakeRomsSource(mapOf(
            "home" to listOf("Roms"), "home/Roms" to listOf(gba), "home/Roms/$gba" to listOf(".retroachievements"),
            "home/Roms/$gba/.retroachievements" to listOf("badges"), "home/Roms/$gba/.retroachievements/badges" to listOf("42"), badgeDir to listOf("1.png"),
        ))) { ContentRef("home") }
        val (state, store) = raFixture(tree).let { it.state to it.store }
        val h = "a".repeat(32)
        store.put(RaPaths.sets(h), setsJson(42, title = "Game", achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"}"""))
        store.put(RaPaths.game(h), """{"tag":"GBA","source":"home","dir":"Roms/$gba","file":"g.gba","title":"Game"}""")
        openRa(state); state.openSelected()   // Achievements
        assertEquals(listOf("Game Boy Advance"), assertIs<Screen.RaConsoles>(state.screen.value).consoles.map { it.name })
        state.openSelected()
        val games = assertIs<Screen.RaGames>(state.screen.value); assertEquals("Game", games.games.single().title)
        state.openSelected()
        val game = assertIs<Screen.RaGame>(state.screen.value); assertEquals("First", game.achievements.single().title)
        assertEquals(mapOf("1.png" to "$badgeDir/1.png"), game.badges)   // the game's badge folder, listed
        state.onButton(NxButton.Y); assertTrue((state.screen.value as Screen.RaGame).lockedOnly)
        assertEquals("Showing locked achievements only", state.notice.value)   // the filter says what it did (touch: an icon only)
        state.onButton(NxButton.Y); assertEquals("Showing all achievements", state.notice.value)
        state.onButton(NxButton.Y); assertTrue((state.screen.value as Screen.RaGame).lockedOnly)
        state.openSelected(); assertEquals(game.badges, assertIs<Screen.RaAchievement>(state.screen.value).badges)
        assertTrue(state.back()); assertTrue(state.back()); assertIs<Screen.RaGames>(state.screen.value)
        assertTrue(state.back()); assertIs<Screen.RaConsoles>(state.screen.value)
        assertTrue(state.back()); assertIs<Screen.RetroAchievements>(state.screen.value)
        assertEquals(RaAction.entries.indexOf(RaAction.ACHIEVEMENTS), state.selection.value.index)   // Achievements stays highlighted
    }

    // --- The Achievements snapshot: shown at once, refreshed quietly ---

    /** Alpha and Beta on Game Boy Advance, Gamma on Super Nintendo ES, signed in as "me"; on the RetroAchievements page. */
    private fun TestScope.raSnapshotFixture(
        store: FakeRaStore = FakeRaStore(), files: PrivateFiles = MemoryPrivateFiles(), user: String = "me", log: (String) -> Unit = {},
    ): RaFixture {
        val settings = MemorySettings(ContentRef("Home")).apply { raToken = "tok"; raUsername = user }
        val f = raFixture(store = store, settings = settings, files = files, log = log)
        for ((c, t, console) in listOf(Triple('a', "Alpha", RaConsoles.GBA), Triple('b', "Beta", RaConsoles.GBA), Triple('c', "Gamma", RaConsoles.SNES))) {
            if (RaPaths.sets(c.toString().repeat(32)) !in store.files) store.put(RaPaths.sets(c.toString().repeat(32)), setsJson(c.code, title = t, consoleId = console, achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"}"""))
        }
        openRa(f.state)
        return f
    }
    private fun FakeRaStore.hold(): CompletableDeferred<Unit> = CompletableDeferred<Unit>().also { held -> beforeList = { held.await() } }
    private fun RaFixture.openAchievements() { state.select(RaAction.entries.indexOf(RaAction.ACHIEVEMENTS)); state.openSelected() }

    @Test fun achievements_with_a_snapshot_opens_at_once_and_the_refresh_keeps_the_row_by_console_and_game() = runTest {
        val lines = mutableListOf<String>()
        val f = raSnapshotFixture(log = { lines += it }); val state = f.state
        f.openAchievements(); assertTrue(state.back())                                    // read once: the snapshot
        f.store.put(RaPaths.sets("d".repeat(32)), setsJson('d'.code, title = "Dot", consoleId = RaConsoles.GAMEBOY, achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"}"""))   // above the GBA row
        f.store.put(RaPaths.sets("e".repeat(32)), setsJson('e'.code, title = "Aaa", consoleId = RaConsoles.GBA, achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"}"""))
        val held = f.store.hold()
        f.openAchievements()
        val shown = assertIs<Screen.RaConsoles>(state.screen.value)                       // at once, as last read
        assertEquals(listOf("Game Boy Advance", "Super Nintendo ES"), shown.consoles.map { it.name })
        advanceTimeBy(1_000); assertFalse(state.loading.value)                             // no overlay while it refreshes
        state.openSelected(); state.onButton(NxButton.DOWN)                                // Game Boy Advance → Beta, from the snapshot
        assertEquals("Beta", assertIs<Screen.RaGames>(state.screen.value).games[state.selection.value.index].title)
        held.complete(Unit); advanceUntilIdle()
        val games = assertIs<Screen.RaGames>(state.screen.value)                           // refreshed in place
        assertEquals(listOf("Aaa", "Alpha", "Beta"), games.games.map { it.title })
        assertEquals("Beta", games.games[state.selection.value.index].title)               // the same game, not the same row
        assertTrue(state.back())
        val consoles = assertIs<Screen.RaConsoles>(state.screen.value)
        assertEquals(listOf("Game Boy", "Game Boy Advance", "Super Nintendo ES"), consoles.consoles.map { it.name })
        assertEquals(1, state.selection.value.index)                                       // still Game Boy Advance
        assertTrue(lines.any { "RA games refresh" in it && "5 games" in it }, "$lines")
    }

    @Test fun a_refresh_that_finds_nothing_new_leaves_the_rows_alone() = runTest {
        val f = raSnapshotFixture(); val state = f.state
        f.openAchievements(); state.onButton(NxButton.DOWN); assertTrue(state.back())
        val held = f.store.hold()
        f.openAchievements(); state.onButton(NxButton.DOWN)
        val shown = state.screen.value
        val seen = mutableListOf<Screen>()
        val watch = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.screen.drop(1).collect { seen += it } }
        held.complete(Unit); advanceUntilIdle(); watch.cancel()
        assertTrue(seen.isEmpty(), "$seen")                                                 // no new screen: no flicker
        assertSame(shown, state.screen.value); assertEquals(1, state.selection.value.index)
    }

    @Test fun achievements_with_no_snapshot_reads_under_the_overlay() = runTest {
        val f = raSnapshotFixture(); val state = f.state
        val held = f.store.hold()
        f.openAchievements()
        assertIs<Screen.RetroAchievements>(state.screen.value)
        advanceTimeBy(1_000); assertTrue(state.loading.value)
        held.complete(Unit); advanceUntilIdle()
        assertFalse(state.loading.value); assertEquals(2, assertIs<Screen.RaConsoles>(state.screen.value).consoles.size)
    }

    @Test fun the_snapshot_outlives_the_app_for_its_own_user_only() = runTest {
        val store = FakeRaStore(); val files = MemoryPrivateFiles()
        raSnapshotFixture(store, files).run { openAchievements(); advanceUntilIdle() }
        assertNotNull(files.files[RaGamesCache.FILE])
        val again = raSnapshotFixture(store, files)                                        // the next app start
        val held = store.hold()
        again.openAchievements()
        assertEquals(2, assertIs<Screen.RaConsoles>(again.state.screen.value).consoles.size)   // at once from the file
        held.complete(Unit); advanceUntilIdle()
        store.beforeList = {}
        val other = raSnapshotFixture(store, files, user = "someone")                     // another account on this phone
        val heldOther = store.hold()
        other.openAchievements()
        assertIs<Screen.RetroAchievements>(other.state.screen.value)                       // never the first user's list
        heldOther.complete(Unit); advanceUntilIdle()
        assertIs<Screen.RaConsoles>(other.state.screen.value)
    }

    @Test fun signing_out_drops_the_snapshot() = runTest {
        val store = FakeRaStore(); val files = MemoryPrivateFiles()
        val f = raSnapshotFixture(store, files); val state = f.state
        f.openAchievements(); assertTrue(state.back())
        state.select(RaAction.entries.indexOf(RaAction.SETTINGS)); state.openSelected()
        state.select(state.raSettings().rows.indexOfFirst { it.kind == RaSettingKind.SIGN_OUT })
        state.onButton(NxButton.A); state.onButton(NxButton.A)                              // Sign out, confirmed
        advanceUntilIdle()
        assertNull(state.settings.raToken)
        assertNull(RaGamesSnapshotCodec.decode(files.files[RaGamesCache.FILE], "me"))
        state.settings.raToken = "tok"                                                      // the same user signs in again
        assertTrue(state.back())
        val held = store.hold()
        f.openAchievements()
        assertIs<Screen.RetroAchievements>(state.screen.value)                             // read afresh, under the overlay
        held.complete(Unit); advanceUntilIdle()
        assertIs<Screen.RaConsoles>(state.screen.value)
    }

    // Back from a game shows the list as read, at once, the game's row counting the unlocks its page read; a game cached
    // meanwhile shows on the next Achievements.
    @Test fun the_games_list_returns_without_a_read_and_keeps_its_row() = runTest {
        val (state, store) = stateWithAchievements()
        for (c in listOf('a', 'b')) {
            store.put(RaPaths.sets(c.toString().repeat(32)), setsJson(c.code, title = "Game $c", achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"}"""))
        }
        openRa(state); state.openSelected(); state.openSelected()
        state.onButton(NxButton.DOWN)
        store.put(RaPaths.session('b'.code), """{"Success":true,"Unlocks":[{"ID":1,"When":100}]}""")   // unlocked since the list was read
        state.openSelected()
        assertEquals("Game b", assertIs<Screen.RaGame>(state.screen.value).game.title)
        store.put(RaPaths.sets("c".repeat(32)), setsJson(99, title = "Game c", achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"}"""))
        store.beforeList = { error("no read going back") }
        assertTrue(state.back())
        val games = assertIs<Screen.RaGames>(state.screen.value)
        assertEquals(listOf("Game a", "Game b"), games.games.map { it.title })
        assertEquals(1, games.games[1].unlocked)                                          // as its page showed
        assertEquals(1, state.selection.value.index)
        assertTrue(state.back())
        assertEquals(1, assertIs<Screen.RaConsoles>(state.screen.value).consoles.single().unlocked)   // the console's sum too
        store.beforeList = {}
        assertTrue(state.back()); state.openSelected()                                    // Achievements again: read afresh
        assertEquals(3, assertIs<Screen.RaConsoles>(state.screen.value).consoles.single().games.size)
    }

    // A RetroAchievements job (Download all, here a sign-out's reset) refreshes the menus' game info as it ends, not
    // only after a game is played. Signed out (the name kept, the token gone), no game shows its progress.
    @Test fun a_finished_retroachievements_job_refreshes_the_game_info() = runTest {
        val f = raFixture()
        f.state.settings.raUsername = "me"; f.state.settings.raToken = "t"
        val hash = "a".repeat(32)
        f.store.putGame('a')
        RaGamePointers.write(f.store, hash, RaGamePointer("GB", "home", "Roms/Game Boy (GB)", "Tetris.gb", "Tetris"))
        val path = GamePath.of(GameRef("home", "Roms/Game Boy (GB)", "Tetris.gb"))
        f.state.onForeground(); advanceUntilIdle()
        assertEquals(RaProgress(0, 1, "First"), f.state.gameInfo.value[path]?.ra)
        f.controller.signOut(); advanceUntilIdle()
        assertEquals("me", f.state.settings.raUsername)
        assertNull(f.state.gameInfo.value[path]?.ra)
    }

    // --- The Details panel over a game list (its info icon, X) ---

    /** A fixture signed in as "me" with Tetris.gb's two achievements cached, the game info read. */
    private fun TestScope.panelFixture(signedIn: Boolean = true, index: LibraryIndex? = null, hasher: FakeRaHasher = FakeRaHasher(), roms: FakeRomsSource = source, launcher: AppLauncher? = null, settings: MemorySettings = MemorySettings(ContentRef("Home"))): RaFixture {
        val f = raFixture(index = index, hasher = hasher, roms = roms, launcher = launcher, settings = settings)
        if (signedIn) { f.state.settings.raUsername = "me"; f.state.settings.raToken = "t" }
        val hash = "a".repeat(32)
        f.store.put(RaPaths.sets(hash), setsJson(1, title = "Tetris", achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"},{"ID":2,"Title":"Second","Points":10,"BadgeName":"2"}"""))
        kotlinx.coroutines.runBlocking { RaGamePointers.write(f.store, hash, RaGamePointer("GB", "home", "Roms/Game Boy (GB)", "Tetris.gb", "Tetris")) }
        f.state.onForeground(); advanceUntilIdle()   // reads the game info (and the panel's hashes) again
        return f
    }

    @Test fun x_opens_the_panel_on_the_highlighted_games_achievements() = runTest {
        val f = panelFixture()
        f.state.openConsole("GB")
        f.state.onButton(NxButton.X); advanceUntilIdle()
        val p = assertNotNull(f.state.raPanel.value)
        assertEquals(listOf("First", "Second"), p.visible.map { it.title })
        assertEquals("0 of 2", p.progress)
        f.state.onButton(NxButton.DOWN)
        assertEquals(1, f.state.raPanel.value?.row)
        assertIs<Screen.Games>(f.state.screen.value)   // the list stays put underneath
        f.state.onButton(NxButton.A)
        assertEquals(true, f.state.raPanel.value?.detail)
        assertTrue(f.state.back())   // the details' back: the list again
        assertEquals(false, f.state.raPanel.value?.detail)
        f.state.onButton(NxButton.Y)   // no filter: Y does nothing here
        assertEquals(2, f.state.raPanel.value?.visible?.size)
        f.state.onButton(NxButton.B)   // closes the panel, not the list
        assertNull(f.state.raPanel.value)
        assertIs<Screen.Games>(f.state.screen.value)
        f.state.toggleRaPanel(); advanceUntilIdle()   // the info icon
        assertNotNull(f.state.raPanel.value)
        f.state.openRaPanelRow(1)   // a tap on an achievement: its details
        assertEquals(1 to true, f.state.raPanel.value?.let { it.row to it.detail })
        f.state.onButton(NxButton.X)
        assertNull(f.state.raPanel.value)
    }

    // An Android game has no Details panel: X leaves it closed, its menu has no row for it with the icon hidden, and the
    // open panel closes when the selection moves onto it.
    @Test fun an_android_game_has_no_details_panel() = runTest {
        val f = panelFixture(launcher = FakeLauncher(listOf(gAlpha)), settings = androidSettings("a/A"))
        f.state.selectTab(1)
        val entries = f.state.gamesTab().entries
        val alpha = entries.indexOfFirst { it.system.android }
        val tetris = entries.indexOfFirst { it.game.shownName == "Tetris" }
        assertTrue(alpha >= 0 && tetris >= 0, "$entries")
        f.state.select(alpha)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNull(f.state.raPanel.value)
        f.state.settings.gameListAchievementsPanel = false
        f.state.openContextMenu(alpha)
        assertTrue(assertNotNull(assertIs<Screen.Games>(f.state.screen.value).menu).items.none { it.kind == ContextKind.ACHIEVEMENTS })
        f.state.closeContextMenu()
        f.state.openContextMenu(tetris)   // the GB game beside it still offers it
        assertTrue(assertNotNull(assertIs<Screen.Games>(f.state.screen.value).menu).items.any { it.kind == ContextKind.ACHIEVEMENTS })
        f.state.closeContextMenu()
        f.state.select(tetris)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        // The panel follows LEFT / RIGHT over the games between, then closes on Alpha.
        val toward = if (alpha < tetris) NxButton.LEFT else NxButton.RIGHT
        while (f.state.selection.value.index != alpha) {
            assertNotNull(f.state.raPanel.value, "open on ${entries[f.state.selection.value.index].game.shownName}")
            f.state.onButton(toward); advanceUntilIdle()
        }
        assertNull(f.state.raPanel.value)
    }

    // Signing out drops the token and keeps the name. Not signed in, the panel shows no achievements: the open panel
    // closes as the selection lands on a game with no details (the panel is not offered for it), and X does not open it.
    @Test fun signed_out_the_panel_closes_on_a_game_without_details() = runTest {
        val f = panelFixture()
        f.state.selectTab(1)
        val entries = f.state.gamesTab().entries
        val tetris = entries.indexOfFirst { it.game.shownName == "Tetris" }
        f.state.select(tetris)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertIs<RaPanelContent.Game>(f.state.raPanel.value?.content)
        f.state.settings.raToken = null   // signed out, the name kept
        f.state.select(if (tetris > 0) tetris - 1 else tetris + 1); advanceUntilIdle()
        assertNull(f.state.raPanel.value)
        f.state.select(tetris)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNull(f.state.raPanel.value)
    }

    // On two screens the panel is offered only for a game with a set: the open panel closes as the selection leaves
    // for a game without one.
    @Test fun the_dual_panel_closes_on_a_game_without_a_set() = runTest {
        val f = panelFixture()
        f.state.onDualMenu(true)
        f.state.selectTab(1)
        val entries = f.state.gamesTab().entries
        val tetris = entries.indexOfFirst { it.game.shownName == "Tetris" }
        f.state.select(tetris)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        f.state.select(if (tetris > 0) tetris - 1 else tetris + 1); advanceUntilIdle()
        assertNull(f.state.raPanel.value)
    }

    // On two screens the top screen's achievements follow the same signed-in test: a kept name alone shows none.
    @Test fun the_top_screen_shows_no_achievements_after_a_sign_out() = runTest {
        val f = panelFixture()
        f.state.settings.raToken = null   // signed out, the name kept
        f.state.onDualMenu(true)
        f.state.openConsole("GB"); runCurrent()
        assertNull(topTitles(f.state))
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

    // --- The top screen's details: achievements ---

    private fun topBlock(state: AppState) = state.topDetails.value?.let { com.nxredux.mobile.ui.nx.detailsAchievements(it.achievements, it.info?.ra) }

    private fun topTitles(state: AppState): List<String>? =
        (state.topDetails.value?.achievements as? com.nxredux.mobile.ui.nx.DetailsBody.Rows)?.achievements?.map { it.title }

    @Test fun the_details_show_the_highlighted_games_cached_achievements() = runTest {
        val f = panelFixture()
        f.state.onDualMenu(true)
        f.state.openConsole("GB"); runCurrent()   // no time advanced: cached data is read at once
        assertEquals(listOf("First", "Second"), topTitles(f.state))
        assertEquals(com.nxredux.mobile.ui.nx.DetailsAchievements(0, 2, "First"), topBlock(f.state))
    }

    // A played game with no achievement set (homebrew, a hack) still gets a pointer folder: not a set.
    @Test fun a_pointer_without_set_data_is_no_retroachievements_set() = runTest {
        val f = raFixture()
        f.state.settings.raUsername = "me"; f.state.settings.raToken = "t"
        kotlinx.coroutines.runBlocking { RaGamePointers.write(f.store, "a".repeat(32), RaGamePointer("GB", "home", "Roms/Game Boy (GB)", "Tetris.gb", "Tetris")) }
        f.state.onForeground(); advanceUntilIdle()
        f.state.onDualMenu(true)
        f.state.openConsole("GB"); runCurrent()
        assertNotNull(f.state.topDetails.value)
        assertNull(topBlock(f.state))
    }

    @Test fun the_skins_two_screens_feed_the_details_too() = runTest {
        val f = panelFixture()
        f.state.onSkinDualMenu(true)
        f.state.openConsole("GB"); runCurrent()
        assertEquals(listOf("First", "Second"), topTitles(f.state))
    }

    private val threeGbaRoms = FakeRomsSource(dirs = mapOf(
        "Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy Advance (GBA)"),
        "Home/Roms/Game Boy Advance (GBA)" to listOf("A.gba", "B.gba", "C.gba"),
    ))
    private val threeGbaIndex = LibraryIndex(2, "home", emptyList(), emptyMap(), listOf(IndexedSystem("GBA", "GBA", games =
        listOf("A", "B", "C").map { IndexedGame("home", "Roms/Game Boy Advance (GBA)", "$it.gba", "r$it", "f", it) })))
    private fun threeGbaHasher() = FakeRaHasher().apply { hashes["A.gba"] = "1".repeat(32); hashes["B.gba"] = "2".repeat(32); hashes["C.gba"] = "3".repeat(32) }

    @Test fun leaving_the_list_or_dual_mode_within_the_rest_downloads_nothing() = runTest {
        val f = panelFixture(index = threeGbaIndex, hasher = threeGbaHasher(), roms = threeGbaRoms)
        f.http.on("gameid", body = """{"Success":true,"GameID":0}""")
        f.state.onDualMenu(true)
        f.state.openConsole("GBA"); runCurrent()
        f.hasher.calls.clear()
        f.state.back(); advanceTimeBy(600); runCurrent()
        assertTrue(f.hasher.calls.isEmpty())
        f.state.openConsole("GBA"); runCurrent()
        f.state.onDualMenu(false); advanceTimeBy(600); runCurrent()
        assertTrue(f.hasher.calls.isEmpty())
        assertNull(f.state.topDetails.value)
    }

    @Test fun a_failed_details_download_is_tried_again_when_the_highlight_rests_on_it_again() = runTest {
        val f = panelFixture(index = threeGbaIndex, hasher = threeGbaHasher(), roms = threeGbaRoms)
        f.http.offline = true
        f.state.onDualMenu(true)
        f.state.openConsole("GBA"); runCurrent()
        f.hasher.calls.clear()
        advanceTimeBy(600); runCurrent()
        assertEquals(listOf("A.gba"), f.hasher.calls.toList())
        advanceTimeBy(2000); runCurrent()
        assertEquals(1, f.hasher.calls.size)   // no retry loop while it rests
        f.http.offline = false
        f.http.on("gameid", body = """{"Success":true,"GameID":0}""")
        f.state.onButton(NxButton.DOWN); f.state.onButton(NxButton.UP)
        advanceTimeBy(600); runCurrent()
        assertEquals(listOf("A.gba", "A.gba"), f.hasher.calls.toList())
    }

    @Test fun scrolling_past_games_downloads_only_where_the_highlight_rests() = runTest {
        val f = panelFixture(index = threeGbaIndex, hasher = threeGbaHasher(), roms = threeGbaRoms)
        f.http.on("gameid", body = """{"Success":true,"GameID":0}""")
        f.state.onDualMenu(true)
        f.state.openConsole("GBA"); advanceUntilIdle()
        f.hasher.calls.clear()
        f.state.onButton(NxButton.DOWN); advanceTimeBy(100)
        f.state.onButton(NxButton.DOWN); advanceTimeBy(100)
        assertTrue(f.hasher.calls.isEmpty())   // still scrolling: nothing requested
        advanceTimeBy(600); advanceUntilIdle()
        assertEquals(listOf("C.gba"), f.hasher.calls.toList())
    }

    @Test fun signed_out_details_have_no_achievements() = runTest {
        val f = panelFixture(signedIn = false)
        f.state.onDualMenu(true)
        f.state.openConsole("GB"); advanceUntilIdle()
        assertNotNull(f.state.topDetails.value)
        assertEquals(com.nxredux.mobile.ui.nx.DetailsBody.None, f.state.topDetails.value?.achievements)
    }

    @Test fun the_details_clear_off_the_game_list() = runTest {
        val f = panelFixture()
        f.state.onDualMenu(true)
        f.state.openConsole("GB"); advanceUntilIdle()
        assertNotNull(f.state.topDetails.value)
        assertTrue(f.state.back())
        assertNull(f.state.topDetails.value)   // a console row: its stats, not a game
    }

    /** The library index with Mario.gba (the test library's GBA game), hashed as [MARIO_HASH]. */
    private val marioIndex = LibraryIndex(2, "home", emptyList(), emptyMap(), listOf(
        IndexedSystem("GBA", "GBA", games = listOf(IndexedGame("home", "Roms/Game Boy Advance (GBA)", "Mario.gba", "rMario", "f", "Mario"))),
    ))
    private val MARIO_HASH = "c".repeat(32)
    private fun marioHasher() = FakeRaHasher().apply { hashes["Mario.gba"] = MARIO_HASH }

    @Test fun the_panel_follows_the_selection_and_shows_why_a_game_has_none() = runTest {
        val f = panelFixture(index = marioIndex, hasher = marioHasher())
        f.http.on("gameid", body = """{"Success":true,"GameID":0}""")
        f.state.openConsole("GBA")   // Mario.gba: never played, nothing downloaded, unknown to RetroAchievements
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertEquals(RaPanelContent.Unrecognised(MARIO_HASH), f.state.raPanel.value?.content)
        assertTrue(f.state.back())
        assertNull(f.state.raPanel.value)
        assertTrue(f.state.back())   // now B leaves the list
        f.state.openConsole("GB")
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertIs<RaPanelContent.Game>(f.state.raPanel.value?.content)
        f.state.onButton(NxButton.RIGHT)   // one game here: RIGHT stays on it, the panel too
        assertIs<RaPanelContent.Game>(f.state.raPanel.value?.content)
        f.state.back(); f.state.back()   // leaving the list closes the panel
        assertNull(f.state.raPanel.value)
    }

    // A game with no cached data downloads when the panel opens on it (in the background), then shows its achievements.
    @Test fun the_panel_downloads_a_game_it_has_no_data_for() = runTest {
        val f = panelFixture(index = marioIndex, hasher = marioHasher())
        val held = CompletableDeferred<Unit>()
        f.http.responders["gameid"] = { held.await(); RaResponse(200, """{"Success":true,"GameID":7}""") }
        f.http.on("achievementsets", body = setsJson(7, title = "Mario", achievements = """{"ID":9,"Title":"Jump","Points":5,"BadgeName":"9"}"""))
        f.http.on("unlocks", body = """{"Success":true,"GameID":7,"HardcoreMode":false,"UserUnlocks":[]}""")
        f.state.openConsole("GBA")
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertEquals(RaPanelContent.Downloading, f.state.raPanel.value?.content)
        held.complete(Unit); advanceUntilIdle()
        assertEquals(listOf("Jump"), f.state.raPanel.value?.visible?.map { it.title })
        val posts = f.http.posts.size
        f.state.onButton(NxButton.X); f.state.onButton(NxButton.X); advanceUntilIdle()   // closed and opened again: cached now
        assertEquals(listOf("Jump"), f.state.raPanel.value?.visible?.map { it.title })
        assertEquals(posts, f.http.posts.size)
    }

    // A file RetroAchievements does not know is marked with why: opening the panel again downloads nothing.
    @Test fun an_unrecognised_game_is_not_downloaded_again() = runTest {
        val f = panelFixture(index = marioIndex, hasher = marioHasher())
        f.http.on("gameid", body = """{"Success":true,"GameID":0}""")
        f.state.openConsole("GBA")
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertEquals(RaPanelContent.Unrecognised(MARIO_HASH), f.state.raPanel.value?.content)
        val posts = f.http.posts.size; val hashes = f.hasher.calls.size
        repeat(2) { f.state.onButton(NxButton.X); f.state.onButton(NxButton.X); advanceUntilIdle() }
        assertEquals(RaPanelContent.Unrecognised(MARIO_HASH), f.state.raPanel.value?.content)
        assertEquals(posts to hashes, f.http.posts.size to f.hasher.calls.size)
    }

    // A file that will not hash is marked too; a passing failure (no connection) is tried again on the next open.
    @Test fun an_unreadable_game_stays_marked_and_a_lost_connection_retries() = runTest {
        val f = panelFixture(index = marioIndex, hasher = FakeRaHasher().apply { hashes["Mario.gba"] = null })
        f.state.openConsole("GBA")
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertEquals(RaPanelContent.Unreadable, f.state.raPanel.value?.content)
        f.state.onButton(NxButton.X); f.state.onButton(NxButton.X); advanceUntilIdle()
        assertEquals(1, f.hasher.calls.size)

        val g = panelFixture(index = marioIndex, hasher = marioHasher())
        g.http.offline = true
        g.state.openConsole("GBA")
        g.state.onButton(NxButton.X); advanceUntilIdle()
        assertEquals(RaPanelContent.Failed("no connection"), g.state.raPanel.value?.content)
        g.http.offline = false
        g.http.on("gameid", body = """{"Success":true,"GameID":0}""")
        g.state.onButton(NxButton.X); g.state.onButton(NxButton.X); advanceUntilIdle()
        assertEquals(RaPanelContent.Unrecognised(MARIO_HASH), g.state.raPanel.value?.content)
    }

    // Signed out, a game without details has no panel: no icon or X hint, X and the icon do nothing, and its menu does
    // not offer it.
    @Test fun signed_out_a_game_without_details_has_no_panel() = runTest {
        val f = panelFixture(signedIn = false)
        f.state.openConsole("GB")
        assertFalse(f.state.hasAchievements)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNull(f.state.raPanel.value)
        f.state.toggleRaPanel(); advanceUntilIdle()
        assertNull(f.state.raPanel.value)
        f.state.settings.gameListAchievementsPanel = false   // hidden from the list: still not in the menu signed out
        f.state.onButton(NxButton.MENU); advanceUntilIdle()
        assertTrue(assertIs<Screen.Games>(f.state.screen.value).menu?.items.orEmpty().none { it.kind == ContextKind.ACHIEVEMENTS })
    }

    // Layouts → Layout options and Details panel. Hidden, the Layout dropdown does not open from a game list; the panel's icon and hint go, but X still opens it and a game's menu offers it.
    @Test fun layouts_hide_a_game_lists_layout_options_and_the_panels_icon() = runTest {
        val f = panelFixture()
        val settings = f.state.settings
        f.state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
        val labels = assertIs<Screen.Settings>(f.state.screen.value).rows.map { it.label }
        assertTrue("Layout options" in labels)
        assertTrue("Details panel" in labels)
        f.state.selectLayoutsRow(SettingsKind.LAYOUT_OPTIONS); f.state.onButton(NxButton.A)
        assertFalse(settings.gameListLayoutOptions)
        f.state.selectLayoutsRow(SettingsKind.ACHIEVEMENTS_PANEL); f.state.padStep(NxButton.RIGHT)
        assertFalse(settings.gameListAchievementsPanel)
        while (f.state.screen.value !is Screen.Systems) f.state.back()
        f.state.openConsole("GB")
        f.state.toggleLayoutMenu()
        assertNull(assertIs<Screen.Games>(f.state.screen.value).layoutMenu)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        f.state.onButton(NxButton.X)
        f.state.openContextMenu(0)
        val menu = assertNotNull(assertIs<Screen.Games>(f.state.screen.value).menu)
        val at = menu.items.indexOfFirst { it.kind == ContextKind.ACHIEVEMENTS }
        assertEquals(menu.items.lastIndex, at)
        f.state.menuSelect(at); f.state.menuOpen(); advanceUntilIdle()
        assertNull(assertIs<Screen.Games>(f.state.screen.value).menu)
        assertIs<RaPanelContent.Game>(f.state.raPanel.value?.content)
        // Shown (the default): the game's menu has no Achievements item.
        f.state.closeRaPanel(); settings.gameListAchievementsPanel = true
        f.state.openContextMenu(0)
        assertTrue(assertNotNull(assertIs<Screen.Games>(f.state.screen.value).menu).items.none { it.kind == ContextKind.ACHIEVEMENTS })
    }

    // --- The loading overlay over a slow screen load (ScreenLoader) ---

    private fun FakeRaStore.putGame(c: Char) =
        put(RaPaths.sets(c.toString().repeat(32)), setsJson(c.code, title = "Game $c", achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"}"""))

    @Test fun the_loading_overlay_shows_after_its_grace_period_and_clears_when_the_consoles_open() = runTest {
        val (state, store) = stateWithAchievements()
        store.putGame('a')
        val gate = CompletableDeferred<Unit>()
        store.beforeList = { gate.await() }
        openRa(state); state.openSelected()   // Achievements: the read waits on the gate
        assertIs<Screen.RetroAchievements>(state.screen.value)
        advanceTimeBy(100); assertFalse(state.loading.value)   // a fast load never flickers the overlay
        advanceTimeBy(100); assertTrue(state.loading.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A); state.openSelected()   // ignored while loading
        assertEquals(RaAction.entries.indexOf(RaAction.ACHIEVEMENTS), state.selection.value.index)
        gate.complete(Unit); runCurrent()
        assertIs<Screen.RaConsoles>(state.screen.value)
        assertFalse(state.loading.value)
    }

    @Test fun a_failed_load_hides_the_overlay_and_shows_the_error() = runTest {
        val (state, store) = stateWithAchievements()
        val gate = CompletableDeferred<Unit>()
        openRa(state)
        store.beforeList = { gate.await() }; store.failList = true   // after the Tools status read
        state.openSelected()
        advanceTimeBy(200); assertTrue(state.loading.value)
        gate.complete(Unit); runCurrent()
        assertFalse(state.loading.value)
        assertEquals("Couldn't read achievements", state.error.value)
        assertIs<Screen.RetroAchievements>(state.screen.value)
    }

    @Test fun b_cancels_a_load_and_stays_on_the_screen_underneath() = runTest {
        val (state, store) = stateWithAchievements()
        store.putGame('a')
        val gate = CompletableDeferred<Unit>()
        store.beforeList = { gate.await() }
        openRa(state); state.openSelected()
        advanceTimeBy(200); assertTrue(state.loading.value)
        state.onButton(NxButton.B)
        assertFalse(state.loading.value)
        gate.complete(Unit); runCurrent()
        assertIs<Screen.RetroAchievements>(state.screen.value)   // the abandoned read never lands
        assertNull(state.error.value)
        state.onButton(NxButton.B); state.screen.value.toolRows()   // the next B is an ordinary back
    }

    @Test fun a_games_achievements_load_under_the_overlay_and_back_cancels_it() = runTest {
        val (state, store) = stateWithAchievements()
        store.putGame('a')
        openRa(state); state.openSelected(); state.openSelected()   // Achievements → its console
        assertIs<Screen.RaGames>(state.screen.value)
        val gate = CompletableDeferred<Unit>()
        store.beforeRead = { gate.await() }
        state.openSelected()
        advanceTimeBy(200); assertTrue(state.loading.value)
        assertTrue(state.back())   // the system back gesture cancels like B
        assertFalse(state.loading.value)
        assertIs<Screen.RaGames>(state.screen.value)
        store.beforeRead = {}; gate.complete(Unit); runCurrent()
        assertIs<Screen.RaGames>(state.screen.value)
        state.openSelected()   // no wait now: opens at once, the overlay never shows
        assertIs<Screen.RaGame>(state.screen.value); assertFalse(state.loading.value)
    }

    @Test fun sync_row_needs_sign_in() = runTest {
        val (state, _) = stateWithAchievements()
        openRa(state); state.onButton(NxButton.DOWN); state.openSelected()   // Sync now, not signed in
        assertEquals("Sign in first", state.error.value)
    }

    @Test fun ra_settings_rows_reflect_the_settings_and_cycle_values() = runTest {
        val (state, _) = stateWithAchievements()
        state.settings.raToken = "tok"; state.settings.raUsername = "me"
        openRaSettings(state)
        val s = assertIs<Screen.RaSettings>(state.screen.value)
        assertEquals(
            listOf(
                "Account", "Sign out", "Enable achievements", "Download all game data", "",
                "Notifications", "Show notifications", "Notification duration", "Progress duration", "Unlock sound", "Screenshot on unlock", "",
                "Achievements", "Achievement sort order", "",
                "Reset", "Reset account data", "Erase all achievement data", "Reset settings to defaults",
            ),
            s.rows.map { it.label },
        )
        assertEquals("Signed in as me", s.rows[1].secondary); assertEquals("Off", s.rows[2].secondary); assertTrue(s.rows[2].enabled); assertTrue(s.rows[3].enabled)
        assertEquals("3 s", s.rows[7].secondary); assertEquals("1 s", s.rows[8].secondary); assertEquals("Unlocked first", s.rows[13].secondary)
        assertEquals("On", s.rows[9].secondary); assertEquals("Off", s.rows[10].secondary)   // the chime by default, the screenshot by choice
        assertEquals(SettingChoices(listOf("Off", "On"), 0), s.rows[2].choices)
        assertEquals(2, state.selection.value.index)   // opens on Enable, not Sign out
        state.openSelected()   // Enable → On: A flips the switch
        assertEquals("On", state.raSettings().rows[2].secondary); assertTrue(state.settings.raEnabled)
        val enable = raSettingsTouchRow(state.raSettings().rows[2])
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Toggle")), raSettingsHints(state.raSettings().rows[2], enable))
        repeat(4) { state.onButton(NxButton.DOWN) }; state.padStep(NxButton.RIGHT)   // past the gap and label: Progress duration 1 → 2
        assertEquals("2 s", state.raSettings().rows[8].secondary)
        repeat(2) { state.padStep(NxButton.LEFT) }   // → Off
        assertEquals("Off", state.raSettings().rows[8].secondary); assertEquals(0, state.settings.raProgressSeconds)
        // A on a picker row opens its picker; a pick sets it.
        state.openSelected()
        val picker = assertNotNull(state.chooser.value)
        assertEquals(listOf("Off", "1 s", "2 s", "3 s", "4 s", "5 s"), picker.labels); assertEquals(0, picker.current)
        state.chooseValue(5)
        assertEquals(5, state.settings.raProgressSeconds); assertEquals("5 s", state.raSettings().rows[8].secondary)
        // A touch on a switch sets it, selecting its row.
        state.settingEvent(NxSettingEvent.Choose(6, 0))
        assertFalse(state.settings.raShowNotifications); assertEquals(6, state.selection.value.index)
    }
    @Test fun signed_out_the_enable_and_download_rows_are_disabled() = runTest {
        val (state, store) = stateWithAchievements()
        store.put(RaPaths.sets("a".repeat(32)), setsJson(1))
        state.settings.raEnabled = true   // a stale flag from before a sign-out still reads Off
        openRaSettings(state)
        val s = state.raSettings()
        assertEquals(listOf("Account", "Sign in", "Enable achievements", "Download all game data"), s.rows.take(4).map { it.label })
        assertEquals("Not signed in", s.rows[1].secondary)
        assertEquals("Off", s.rows[2].secondary); assertFalse(s.rows[2].enabled); assertFalse(s.rows[3].enabled); assertEquals("1 games cached", s.rows[3].secondary)
        assertTrue(s.rows.drop(4).all { it.enabled })
        assertEquals(NxSettingRow("Enable achievements", info = "Needs a sign-in", detail = "Track achievements in games. Needs a sign-in.", value = "Off", enabled = false), raSettingsTouchRow(s.rows[2]))
        state.onButton(NxButton.DOWN); state.openSelected()   // Enable: nothing
        state.settingEvent(NxSettingEvent.Choose(2, 1)); assertEquals(s.rows, state.raSettings().rows)   // nor a touch
        assertEquals(s.rows, state.raSettings().rows); assertTrue(state.settings.raEnabled)
        assertEquals(listOf(Hint(NxButton.B, "Back")), raSettingsHints(s.rows[2]))
        state.onButton(NxButton.DOWN); state.openSelected()   // Download all: nothing, the page stays
        assertIs<Screen.RaSettings>(state.screen.value); assertIs<com.nxredux.mobile.achievements.RaState.Idle>(state.achievements!!.state.value)
        assertEquals(listOf(Hint(NxButton.B, "Back")), raSettingsHints(s.rows[3]))
    }
    private fun AppState.raSettings(): Screen.RaSettings = assertIs<Screen.RaSettings>(screen.value)
    /** Selects the RetroAchievements settings row of [kind]. */
    private fun AppState.raOn(kind: RaSettingKind) = select(raSettings().rows.indexOfFirst { it.kind == kind })
    @Test fun sign_in_opens_one_modal_and_signs_in_with_both_entries() = runTest {
        val (state, http) = stateWithAchievementsHttp()
        http.on("login2", body = """{"Success":true,"User":"Me","Token":"tok"}""")
        openRaSettings(state)
        state.openSelected()   // Sign in
        assertTrue(state.raSettings().signingIn)
        state.raDraftUser(" me "); state.onButton(NxButton.A)   // no password yet
        assertEquals("Enter a username and password", state.error.value); assertTrue(state.raSettings().signingIn); assertTrue(http.posts.isEmpty())
        state.onButton(NxButton.A)   // dismisses the error
        state.raDraftPassword("secret"); state.onButton(NxButton.A)
        assertEquals(listOf("r=login2&u=me&p=secret"), http.posts)
        val s = state.raSettings()
        assertFalse(s.signingIn); assertEquals("", s.draftUser); assertEquals("", s.draftPassword)
        assertEquals(RaSettingKind.SIGN_OUT, s.rows[1].kind); assertEquals("Sign out", s.rows[1].label); assertEquals("Signed in as Me", s.rows[1].secondary)
        assertEquals("tok", state.settings.raToken)
    }
    @Test fun sign_in_cannot_reopen_or_resubmit_while_a_login_runs() = runTest {
        val (state, http) = stateWithAchievementsHttp()
        val gate = CompletableDeferred<Unit>()
        http.responders["login2"] = { gate.await(); com.nxredux.mobile.achievements.RaResponse(200, """{"Success":true,"User":"Me","Token":"tok"}""") }
        openRaSettings(state)
        state.onButton(NxButton.A)   // open
        state.raDraftUser("me"); state.raDraftPassword("secret"); state.onButton(NxButton.A)   // login starts and waits
        assertFalse(state.raSettings().signingIn); assertEquals("Sign in", state.raSettings().rows[1].label)
        state.onButton(NxButton.A)   // the row again: busy, no modal
        assertEquals("Busy, try again", state.error.value); assertFalse(state.raSettings().signingIn)
        state.onButton(NxButton.A); state.onButton(NxButton.A)   // dismiss, then try once more
        assertFalse(state.raSettings().signingIn)
        state.onButton(NxButton.A)   // dismiss
        gate.complete(Unit)
        assertEquals(1, http.posts.count { it.startsWith("r=login2") })
        val s = state.raSettings()
        assertFalse(s.signingIn); assertEquals("", s.draftUser); assertEquals("", s.draftPassword); assertEquals("Sign out", s.rows[1].label)
    }
    @Test fun a_modal_open_when_a_sign_in_lands_closes() = runTest {
        val (state, _) = stateWithAchievements()
        state.settings.raUsername = "me"
        openRaSettings(state)
        state.onButton(NxButton.A); state.raDraftPassword("secret")
        assertTrue(state.raSettings().signingIn)
        state.settings.raToken = "tok"; state.achievements!!.refresh()   // a sign-in finished while the modal was up
        val s = state.raSettings()
        assertFalse(s.signingIn); assertEquals("", s.draftUser); assertEquals("", s.draftPassword); assertEquals("Sign out", s.rows[1].label)
    }
    @Test fun a_failed_server_login_shows_the_error_and_keeps_sign_in() = runTest {
        val (state, http) = stateWithAchievementsHttp()
        http.on("login2", body = """{"Success":false,"Error":"Invalid user/password combination. Please try again."}""")
        openRaSettings(state)
        state.onButton(NxButton.A)
        state.raDraftUser("me"); state.raDraftPassword("wrong"); state.onButton(NxButton.A)
        val s = state.raSettings()
        assertFalse(s.signingIn); assertEquals("", s.draftUser); assertEquals("", s.draftPassword)
        assertEquals(RaSettingKind.SIGN_IN, s.rows[1].kind); assertNull(state.settings.raToken)
        assertTrue(s.rows[1].secondary!!.contains("Invalid"), s.rows[1].secondary)
    }
    @Test fun sign_in_seeds_the_saved_username_and_an_empty_password() = runTest {
        val (state, _) = stateWithAchievements()
        state.settings.raUsername = "saved"
        openRaSettings(state)
        state.openSelected()
        val s = state.raSettings()
        assertTrue(s.signingIn); assertEquals("saved", s.draftUser); assertEquals("", s.draftPassword)
    }
    @Test fun text_entry_is_open_while_the_sign_in_modal_shows() = runTest {
        val (state, _) = stateWithAchievements()
        openRaSettings(state)
        assertFalse(state.textEntryOpen)
        state.openSelected(); assertTrue(state.textEntryOpen)
        state.onButton(NxButton.B); assertFalse(state.textEntryOpen)
    }
    @Test fun sign_in_b_and_menu_close_and_clear_the_drafts() = runTest {
        val (state, _) = stateWithAchievements()
        openRaSettings(state)
        for (button in listOf(NxButton.B, NxButton.MENU)) {
            state.openSelected()
            state.raDraftUser("me"); state.raDraftPassword("secret"); state.onButton(button)
            val s = state.raSettings()
            assertFalse(s.signingIn); assertEquals("", s.draftUser); assertEquals("", s.draftPassword); assertNull(state.settings.raToken)
        }
    }
    @Test fun ra_drafts_without_the_modal_change_nothing() = runTest {
        val (state, _) = stateWithAchievements()
        openRaSettings(state)
        val before = state.screen.value
        state.raDraftUser("x"); state.raDraftPassword("y")
        assertEquals(before, state.screen.value)
    }
    @Test fun sign_in_modal_ignores_dpad() = runTest {
        val (state, _) = stateWithAchievements()
        openRaSettings(state)
        state.openSelected()
        val sel = state.selection.value
        state.onButton(NxButton.DOWN); state.onButton(NxButton.LEFT)
        assertEquals(sel, state.selection.value); assertTrue(state.raSettings().signingIn)
    }
    @Test fun ra_settings_to_string_redacts_the_password() {
        val s = Screen.RaSettings(emptyList(), signingIn = true, draftUser = "me", draftPassword = "hunter2")
        assertEquals("RaSettings(rows=[], signingIn=true, confirm=null, draftUser=me, draftPassword=***)", s.toString())
        assertFalse("hunter2" in s.toString())
    }
    @Test fun sign_out_forgets_the_token_and_login_only() = runTest {
        val (state, store) = stateWithAchievements()
        state.settings.raToken = "tok"; state.settings.raUsername = "me"
        store.put(RaPaths.login(), "{}"); store.put(RaPaths.JOURNAL, "x\n")
        openRaSettings(state)
        assertEquals("Sign out", state.raSettings().rows[1].label)
        state.onButton(NxButton.UP); state.openSelected()   // Sign out: asks first
        assertEquals(RaConfirm.SIGN_OUT, state.raSettings().confirm); assertEquals("tok", state.settings.raToken)
        state.onButton(NxButton.A)
        assertNull(state.raSettings().confirm)
        assertNull(state.settings.raToken); assertFalse(state.settings.raEnabled); assertNull(store.text(RaPaths.login())); assertEquals("x\n", store.text(RaPaths.JOURNAL))
        assertEquals(RaSettingKind.SIGN_IN, state.raSettings().rows[1].kind); assertEquals("Signed out", state.notice.value)
    }
    @Test fun sign_out_asks_first_and_b_keeps_the_account() = runTest {
        val (state, store) = stateWithAchievements()
        state.settings.raToken = "tok"; state.settings.raUsername = "me"; state.settings.raEnabled = true
        store.put(RaPaths.login(), "{}")
        openRaSettings(state)
        state.onButton(NxButton.UP); state.onButton(NxButton.A)   // one stray A on Sign out
        assertEquals(RaConfirm.SIGN_OUT, state.raSettings().confirm)
        assertEquals("tok", state.settings.raToken); assertTrue(state.settings.raEnabled); assertEquals("{}", store.text(RaPaths.login()))
        state.onButton(NxButton.DOWN)   // the dialog takes the buttons
        assertEquals(RaSettingKind.SIGN_OUT, state.raSettings().rows[state.selection.value.index].kind); assertEquals(RaConfirm.SIGN_OUT, state.raSettings().confirm)
        state.onButton(NxButton.B)
        assertNull(state.raSettings().confirm); assertEquals("tok", state.settings.raToken); assertEquals("Sign out", state.raSettings().rows[1].label)
    }
    @Test fun ra_settings_never_opens_on_sign_out() = runTest {
        val (state, _) = stateWithAchievements()
        state.settings.raToken = "tok"
        openRaSettings(state)
        assertEquals(RaSettingKind.ENABLED, state.raSettings().rows[state.selection.value.index].kind)   // the row under Sign out
        state.onButton(NxButton.UP); assertTrue(state.back())   // left with Sign out highlighted
        state.openSelected()
        assertEquals(RaSettingKind.ENABLED, state.raSettings().rows[state.selection.value.index].kind)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); assertTrue(state.back())   // past the gap and group label; remembered
        state.openSelected()
        assertEquals(RaSettingKind.NOTIFICATIONS, state.raSettings().rows[state.selection.value.index].kind)
    }
    @Test fun signed_out_ra_settings_opens_on_sign_in() = runTest {
        val (state, _) = stateWithAchievements()
        openRaSettings(state)
        assertEquals(RaSettingKind.SIGN_IN, state.raSettings().rows[state.selection.value.index].kind)
    }
    @Test fun confirming_while_the_controller_is_busy_says_so_and_changes_nothing() = runTest {
        val (state, http) = stateWithAchievementsHttp()
        val gate = CompletableDeferred<Unit>()
        http.responders["login2"] = { gate.await(); com.nxredux.mobile.achievements.RaResponse(200, """{"Success":true,"User":"Me","Token":"tok"}""") }
        openRaSettings(state)
        state.onButton(NxButton.A); state.raDraftUser("me"); state.raDraftPassword("secret"); state.onButton(NxButton.A)   // login waits
        state.raOn(RaSettingKind.RESET_ACCOUNT); state.openSelected()
        assertEquals(RaConfirm.RESET_ACCOUNT, state.raSettings().confirm)
        state.onButton(NxButton.A)
        assertEquals("Busy, try again", state.error.value); assertNull(state.raSettings().confirm)
        state.onButton(NxButton.A)   // dismiss
        gate.complete(Unit)
        assertEquals("tok", state.settings.raToken)   // the login landed; nothing was reset
    }
    @Test fun destructive_rows_confirm_first() = runTest {
        val (state, _) = stateWithAchievements()
        state.settings.raToken = "tok"
        openRaSettings(state)
        state.raOn(RaSettingKind.RESET_ACCOUNT); state.openSelected()
        assertEquals(RaConfirm.RESET_ACCOUNT, (state.screen.value as Screen.RaSettings).confirm)
        state.onButton(NxButton.B); assertNull((state.screen.value as Screen.RaSettings).confirm)
        state.openSelected(); state.onButton(NxButton.A)
        assertNull(state.settings.raToken)
    }

    @Test fun the_on_off_rows_toggle_on_left_and_right() = runTest {
        val (state, _) = stateWithAchievements()
        openRaSettings(state)
        state.onButton(NxButton.DOWN)   // Enable achievements: dimmed while signed out
        state.padStep(NxButton.RIGHT); assertEquals(false, state.settings.raEnabled)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN)   // past the gap and group label: Show notifications, On
        state.padStep(NxButton.LEFT); assertEquals(false, state.settings.raShowNotifications)
        assertEquals("Off", (state.screen.value as Screen.RaSettings).rows[6].secondary)
        state.settings.raToken = "tok"
        state.padStep(NxButton.RIGHT); assertEquals(true, state.settings.raShowNotifications)   // the refresh sees the sign-in
        state.onButton(NxButton.UP); state.onButton(NxButton.UP)
        state.padStep(NxButton.RIGHT); assertEquals(true, state.settings.raEnabled)
        state.padStep(NxButton.LEFT); assertEquals(false, state.settings.raEnabled)
    }

    @Test fun a_tap_on_the_left_pane_beside_ra_settings_opens_that_row() = runTest {
        val (state, _) = stateWithAchievements()
        openRaSettings(state)
        val tap = { i: Int -> state.raParentTap(Screen.RetroAchievements, i) }
        tap(raPageRow(Screen.RaSettings(emptyList()))!!); assertIs<Screen.RaSettings>(state.screen.value)   // Settings is already open
        state.openSelected(); assertTrue(state.raSettings().signingIn)                           // Sign in: the prompt answers first
        tap(0); assertTrue(state.raSettings().signingIn)
        state.onButton(NxButton.B)
        tap(RaAction.entries.indexOf(RaAction.SYNC))                                              // Sync now: back on the page, run there
        assertIs<Screen.RetroAchievements>(state.screen.value)
        tap(0); assertIs<Screen.RetroAchievements>(state.screen.value)                           // only from a level beside the page
    }

    @Test fun the_duration_rows_leave_left_right_alone_and_a_opens_their_picker() = runTest {
        val (state, _) = stateWithAchievements()
        openRaSettings(state)
        state.raOn(RaSettingKind.NOTIFICATION_SECONDS)                                   // 3 s
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.LEFT)                    // a picker row: the sides change nothing
        assertEquals("3 s", state.raSettings().rows[7].secondary)
        repeat(2) { state.padStep(NxButton.RIGHT) }; assertEquals("5 s", state.raSettings().rows[7].secondary)
        state.onButton(NxButton.A)   // a picker row: A opens the picker, not a step
        assertEquals("5 s", state.raSettings().rows[7].secondary)
        assertEquals(4, assertNotNull(state.chooser.value).current)
        state.chooseValue(0); assertEquals("1 s", state.raSettings().rows[7].secondary); assertNull(state.chooser.value)
        state.onButton(NxButton.DOWN); repeat(4) { state.padStep(NxButton.RIGHT) }   // Progress duration 1 → 5
        assertEquals("5 s", state.raSettings().rows[8].secondary)
        state.onButton(NxButton.A); state.onButton(NxButton.B)   // the picker, closed: nothing changes
        assertEquals(5, state.settings.raProgressSeconds)
        val row = state.raSettings().rows[8]
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Choose")), raSettingsHints(row, raSettingsTouchRow(row)))
    }

    private val tetris = "/Roms/Game Boy (GB)/Tetris.gb"
    private val mario = "/Roms/Game Boy Advance (GBA)/Mario.gba"
    private val mk = "/Roms/Nintendo DS (NDS)/Mario Kart DS.nds"

    /** A home with a Collections folder holding RPGs (Mario Kart) and an empty Racing. */
    /** [broken]: also a Broken.txt that lists but gives no text (a failed read). */
    private fun sourceWithCollections(broken: Boolean = false) = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms", "Collections"),
            "Home/Roms" to listOf("Nintendo DS (NDS)", "Game Boy (GB)", "Game Boy Advance (GBA)"),
            "Home/Roms/Nintendo DS (NDS)" to listOf("Mario Kart DS.nds"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
            "Home/Collections" to listOf("RPGs.txt", "Racing.txt") + listOfNotNull("Broken.txt".takeIf { broken }),
        ),
        texts = mapOf("Home/Collections/RPGs.txt" to "$mk\n/Roms/Game Boy (GB)/missing.gb\n", "Home/Collections/Racing.txt" to ""),
    )

    /** Every tab in order as one list: Home's pins ("pin:<name>"), each console's tag, "collections", "tools". */
    private fun rowKinds(state: AppState) = assertIs<Screen.Systems>(state.screen.value).tabs.flatMap { tab ->
        when (tab.category) {
            MenuCategory.HOME -> tab.rows.filterIsInstance<MainRow.Pin>().map { "pin:${it.entry.game.shownName}" }
            MenuCategory.COLLECTIONS -> listOf("collections")
            MenuCategory.GAMES -> listOf("games")
            MenuCategory.TOOLS -> listOf("tools")
            MenuCategory.APPS -> listOf("apps")
            MenuCategory.CONSOLES -> tab.rows.map { (it as MainRow.System).system.tag }
        }
    }

    @Test fun home_shows_the_first_resolvable_recent_and_only_pins_that_resolve() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/gone.gb"), Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"), Shortcut("/Roms/Game Boy (GB)/gone.gb", "Gone")))
        val state = state(MemorySettings(ContentRef("Home")), src = sourceWithCollections(), data = data)
        state.load()
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS), assertIs<Screen.Systems>(state.screen.value).tabs.map { it.category })
        assertEquals(listOf("pin:Mario", "games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
        assertEquals("Tetris", assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.shownName)   // the gone recent is passed over
        assertEquals(mario, assertIs<MainRow.Pin>(state.screen.value.homeRows.filterNot { it is MainRow.Shelf }.last()).entry.game.path)   // the pins end the rows (before the shelves): no All pinned tile
        assertEquals(2, data.pins.size)                                   // an unresolvable pin is hidden, not dropped
        val bare = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/gone.gb"))))
        bare.load()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(bare))   // no resolvable recent, no Collections folder, no pins
        assertEquals(listOf(MainRow.PickAGame), bare.screen.value.homeRows.filterNot { it is MainRow.Shelf })
    }

    // A guest without 3DS games still gets 3DS Download Play: a Nintendo 3DS console holding just its row.
    @Test fun the_3ds_download_play_console_joins_the_consoles_when_switched_on() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), n3dsDownloadPlay = true)
        state.load()
        assertEquals(listOf("games", "GB", "GBA", "3DS", "NDS", "tools"), rowKinds(state))
    }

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

    // --- Page slides: only a user's move into or out of a list (and the switcher) steps the navigation ---

    @Test fun a_into_a_console_slides_forward_and_b_slides_back() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        assertEquals(NavStep(), state.nav.value)                         // start-up lands without a slide
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { it is MainRow.System && it.system.tag == "GB" })
        state.onButton(NxButton.A)
        assertIs<Screen.Games>(state.screen.value)
        assertEquals(NavStep(1, NavMotion.FORWARD), state.nav.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.UP)      // moves within the list do not slide
        assertEquals(1, state.nav.value.seq)
        state.onButton(NxButton.B)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(NavStep(2, NavMotion.BACK), state.nav.value)
    }

    @Test fun a_collection_list_slides_both_ways_and_the_tab_switch_does_not() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = sourceWithCollections())
        state.load()
        state.openCollectionsTab()                                       // a tab switch: no slide
        assertEquals(NavStep(), state.nav.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // RPGs
        assertIs<Screen.Games>(state.screen.value)
        assertEquals(NavStep(1, NavMotion.FORWARD), state.nav.value)
        state.onButton(NxButton.B)
        state.screen.value.collectionNames()
        assertEquals(NavStep(2, NavMotion.BACK), state.nav.value)
        state.onButton(NxButton.UP); state.onButton(NxButton.A)         // Racing is empty: nothing opens, nothing slides
        state.screen.value.collectionNames()
        assertEquals(2, state.nav.value.seq)
    }

    @Test fun select_slides_the_switcher_up_and_b_slides_it_down() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris)), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val state = stateWith(data, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.SELECT)
        assertIs<Screen.Switcher>(state.screen.value)
        assertEquals(NavStep(1, NavMotion.SWITCHER_OPEN), state.nav.value)
        state.onButton(NxButton.B)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(NavStep(2, NavMotion.SWITCHER_CLOSE), state.nav.value)
    }

    @Test fun refreshes_menus_and_settings_do_not_slide() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", "Zelda.gb")))
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)                                       // the GB list
        assertEquals(1, state.nav.value.seq)
        rename(state, "Zed Tetris")                                      // the list rebuilds in place
        assertIs<Screen.Games>(state.screen.value)
        assertEquals(1, state.nav.value.seq)
        state.onButton(NxButton.MENU); state.onButton(NxButton.B)        // a context menu opens and closes
        assertEquals(1, state.nav.value.seq)
        state.onButton(NxButton.B)
        assertEquals(2, state.nav.value.seq)
        state.openTools(); state.back()                                  // Tools and back: no slide
        state.openSettings(SettingsSection.LIBRARY); state.back()        // nor Settings
        assertEquals(2, state.nav.value.seq)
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

    @Test fun a_pin_rows_menu_button_opens_its_menu() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"))))
        state.load()
        state.selectHome { it is MainRow.Pin }
        state.onButton(NxButton.MENU)                                    // what a tap on the MENU hint sends
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
    }

    @Test fun a_pin_whose_game_is_hidden_or_coreless_is_not_shown() = runTest {
        val data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"), Shortcut("/Roms/Commodore 64 (C64)/Boulder Dash 2.chd", "Boulder")), hidden = listOf(mario))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        assertEquals(listOf("games", "GB", "NDS", "tools"), rowKinds(state))      // GBA's only game is hidden: the console goes too
        assertEquals(2, data.pins.size)
    }

    @Test fun continue_shows_the_last_game_and_follows_a_launch() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(mk, "MK alias"), Recent(tetris, "Tetris DX")))
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load()
        val menu = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, menu.category)                   // the first tab
        val last = assertIs<MainRow.Continue>(menu.rows[0]).entry
        assertEquals("NDS", last.system.tag)
        assertEquals("Mario Kart DS", last.game.shownName)               // the name from the index, not the recents alias
        state.onButton(NxButton.A)                                       // A launches: no list opens
        assertEquals("NDS", runner.launched.single().systemTag)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, back.category)
        assertIs<MainRow.Continue>(back.rows[state.selection.value.index])   // still on Continue
        state.onConsoles()
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { (it as MainRow.System).system.tag == "GB" })
        state.onButton(NxButton.A); state.onButton(NxButton.A)          // Game Boy -> Tetris
        assertEquals("Tetris.gb", runner.launched.last().fileName)
        state.onButton(NxButton.B); state.onButton(NxButton.L1); state.onButton(NxButton.L1)   // back on Home, past Games
        advanceUntilIdle()
        assertEquals("Tetris", assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.shownName)   // the launched game, now last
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

    @Test fun hidden_games_row_in_settings_opens_the_hidden_list_and_b_returns_there() = runTest {
        val data = FakeUserData(hidden = listOf(mario, "/Roms/Commodore 64 (C64)/Boulder Dash 2.chd"))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val hiddenRow = rows.first { it.kind == SettingsKind.HIDDEN }
        assertEquals("Hidden games", hiddenRow.label)
        assertEquals("2 games", hiddenRow.secondary)
        state.select(rows.indexOf(hiddenRow)); state.openSelected()
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Hidden, list.source)
        assertEquals(listOf("Mario", "Boulder Dash 2"), list.entries.map { it.game.shownName })   // coreless games are listed too
        assertTrue(state.back())
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(state.screen.value).section)
        val none = state(MemorySettings(ContentRef("Home")))
        none.load(); none.openSettings(SettingsSection.LIBRARY)
        assertTrue(assertIs<Screen.Settings>(none.screen.value).rows.none { it.kind == SettingsKind.HIDDEN })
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
        st = AppState(AppDeps(settings, counting, RecordingRunner(), NoopPicker(), indexStore = store, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        st.load()
        assertEquals(emptyList<String>(), early)                         // still no tree access before the first show
        assertTrue(MenuCategory.COLLECTIONS !in firstShow.single())
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(st))
        assertEquals(1, st.selection.value.index)                        // still on GBA
    }

    @Test fun a_launch_makes_continue_appear() = runTest {
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = RecordingRunner())
        state.load()
        assertEquals(listOf(MainRow.PickAGame), state.screen.value.homeRows.filterNot { it is MainRow.Shelf })
        state.onConsoles()
        state.onButton(NxButton.A); state.onButton(NxButton.A)           // GB -> Tetris
        assertTrue(state.back())
        state.onButton(NxButton.L1); state.onButton(NxButton.L1)          // Home, past Games
        assertEquals(tetris, assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.path)
    }

    @Test fun a_launch_the_runner_refuses_writes_no_recent() = runTest {
        val runner = RecordingRunner(starts = false)
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A); state.onButton(NxButton.A)           // GB -> Tetris, refused by the runner
        assertEquals("Tetris.gb", runner.launched.single().fileName)
        assertTrue(data.recents.isEmpty())
        assertTrue(state.back())
        state.onButton(NxButton.L1); state.onButton(NxButton.L1)          // Home, past Games
        assertEquals(listOf(MainRow.PickAGame), state.screen.value.homeRows.filterNot { it is MainRow.Shelf })   // no Continue
    }

    @Test fun a_launch_hands_the_recent_to_the_runner() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A); state.onButton(NxButton.A)           // GB -> Tetris
        assertEquals(listOf(Recent(tetris, "Tetris")), runner.started)   // the menu records it once the game screen reports the start
    }

    @Test fun a_launch_records_the_shown_name_as_the_recent_alias_replacing_a_stale_one() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(tetris, "Tetris (World)")))   // written when the list showed another name
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A); state.onButton(NxButton.A)           // GB -> Tetris
        assertEquals("Tetris.gb", runner.launched.single().fileName)
        assertEquals(listOf(Recent(tetris, "Tetris")), data.recents)   // as the Brick: Recents_setAlias(entry name) on every open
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

    @Test fun y_remove_in_the_switcher_moves_continue_past_the_game_on_close() = runTest {
        val data = FakeUserData(
            recents = listOf(Recent(tetris), Recent(mario)),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("GBA" to "Mario.gba") to ResumeInfo(9)),
        )
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        val before = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, before.category)
        assertEquals("Tetris", assertIs<MainRow.Continue>(before.rows[0]).entry.game.shownName)
        state.onButton(NxButton.SELECT)
        assertEquals("Tetris.gb", assertIs<Screen.Switcher>(state.screen.value).entries.first().game.fileName)
        state.onButton(NxButton.Y)
        state.onButton(NxButton.A)                                       // confirm: Tetris leaves recent.txt
        state.onButton(NxButton.B)
        advanceUntilIdle()
        val after = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, after.category)
        assertEquals("Mario", assertIs<MainRow.Continue>(after.rows[0]).entry.game.shownName)
        assertEquals(0, state.selection.value.index)                     // still on Continue
    }

    @Test fun a_launch_from_a_pin_row_brings_continue_in_and_focuses_it() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"), Shortcut(tetris, "Tetris")))
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()                     // landscape: Mario, Tetris row games
        assertEquals(listOf("pin:Mario", "pin:Tetris", "games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        state.selectHome { it is MainRow.Pin && it.entry.game.path == mario }; state.onButton(NxButton.A)   // the pin launches Mario
        assertEquals("GBA", runner.launched.single().systemTag)
        val home = state.screen.value.homeRows
        assertEquals(mario, assertIs<MainRow.Continue>(home[0]).entry.game.path)   // Pick a game became Continue
        assertEquals(listOf("pin:Tetris", "games", "GB", "GBA", "NDS", "tools"), rowKinds(state))   // Mario is Continue: out of the row
        assertEquals(0, state.selection.value.index)                     // the launched pin is Continue now: focus follows it
    }

    @Test fun a_switcher_launch_over_the_main_menu_returns_to_home_with_continue() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(tetris)), resumable = tetrisResumable)
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load()
        state.onButton(NxButton.SELECT); state.onButton(NxButton.A)
        assertEquals(9, runner.launched.single().resumeSlot)
        state.onBackground(); state.onForeground(); advanceUntilIdle()   // the game ends: the switcher, still up
        state.onButton(NxButton.B); advanceUntilIdle()
        assertEquals(tetris, assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.path)
    }

    @Test fun hiding_every_unassigned_game_drops_the_unassigned_row_and_unhiding_restores_it() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val data = FakeUserData()
        val state = state(settings, data = data)
        state.load()
        openUnassigned(state)
        var hides = 0
        while (state.screen.value is Screen.Games && hides < 10) { choose(state, ContextKind.HIDE); hides++ }
        assertTrue(hides in 1..9)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows    // the list emptied: back on Settings -> Library
        assertTrue(rows.none { it.kind == SettingsKind.UNASSIGNED })     // no empty Unassigned row
        state.select(rows.indexOfFirst { it.kind == SettingsKind.HIDDEN }); state.openSelected()
        assertEquals(hides, assertIs<Screen.Games>(state.screen.value).entries.size)
        state.onButton(NxButton.A)                                       // A unhides in the hidden list
        assertTrue(state.back())                                         // back from the hidden list, or Settings once it emptied
        assertTrue(assertIs<Screen.Settings>(state.screen.value).rows.any { it.kind == SettingsKind.UNASSIGNED })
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

    // Home hidden in Layouts: a pin has nowhere to show, so neither a game's menu nor a tool's offers one.
    @Test fun with_the_home_tab_hidden_no_menu_offers_a_pin() = runTest {
        fun kindsOn(settings: MemorySettings, open: (AppState) -> Unit): List<ContextKind> {
            val state = state(settings)
            state.load()
            open(state)
            state.onButton(NxButton.MENU)
            return menuKinds(state)
        }
        val gbList: (AppState) -> Unit = { it.onConsoles(); it.onButton(NxButton.A) }
        val shown = MemorySettings(ContentRef("Home"))
        val hidden = { MemorySettings(ContentRef("Home")).apply { showHomeTab = false } }
        assertTrue(ContextKind.PIN in kindsOn(shown, gbList))
        val game = kindsOn(hidden()) {}   // Home hidden: the menu opens on the Games tab, a game highlighted
        assertTrue(game.isNotEmpty() && ContextKind.PIN !in game && ContextKind.UNPIN !in game, "$game")
        assertTrue(ContextKind.PIN_TOOL in kindsOn(MemorySettings(ContentRef("Home"))) { it.openTools() })
        val tool = kindsOn(hidden()) { it.openTools() }
        assertTrue(ContextKind.PIN_TOOL !in tool && ContextKind.UNPIN_TOOL !in tool, "$tool")
    }

    @Test fun pin_writes_shortcuts_and_the_row_appears_unpin_from_the_row_removes_it() = runTest {
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)                                       // GB list
        choose(state, ContextKind.PIN)
        assertEquals(listOf(Shortcut(tetris, "Tetris")), data.pins)
        assertEquals("Pinned", state.notice.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.MENU)
        assertEquals(ContextKind.UNPIN, menuKinds(state)[0]); state.onButton(NxButton.B)
        assertTrue(state.back())
        assertEquals(listOf("pin:Tetris", "games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        state.selectTab(0); state.selectHome { it is MainRow.Pin }; choose(state, ContextKind.UNPIN)   // MENU on the pinned row (on Home)
        assertEquals(emptyList<Shortcut>(), data.pins)
        assertEquals("Unpinned", state.notice.value)
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
    }

    @Test fun a_full_pin_list_refuses_with_a_notice() = runTest {
        val data = FakeUserData(pins = (1..Shortcuts.MAX).map { Shortcut("/Roms/X (X)/$it.gb", "G$it") })
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A); choose(state, ContextKind.PIN)
        assertEquals(Shortcuts.MAX, data.pins.size)
        assertEquals("Pins are full (12). Unpin one first.", state.notice.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
    }

    @Test fun a_failed_pin_write_reports() = runTest {
        val data = FakeUserData(failWrites = true)
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A); choose(state, ContextKind.PIN)
        assertEquals("Could not save the pin", state.error.value)
    }

    @Test fun hide_drops_the_game_everywhere_and_the_last_game_leaves_the_console() = runTest {
        val data = FakeUserData(recents = listOf(Recent(mario)), pins = listOf(Shortcut(mario, "Mario")))
        val src = sourceWithCollections()
        src.writeText(ContentRef("Home/Collections"), "RPGs.txt", "$mario\n")     // RPGs holds Mario only
        val state = state(MemorySettings(ContentRef("Home")), src = src, data = data)
        state.load()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))   // Mario is Continue: not in the Pinned row
        state.onConsoles(); state.select(1); state.onButton(NxButton.A)  // GBA list: Mario only
        choose(state, ContextKind.HIDE)
        assertEquals(listOf(mario), data.hidden)
        assertEquals("Hidden. Unhide in Tools › Settings › Library", state.notice.value)
        assertIs<Screen.Systems>(state.screen.value)                     // the list emptied: back on the main menu
        assertEquals(listOf("games", "GB", "NDS", "collections", "tools"), rowKinds(state))   // no recent, no pin, no GBA
        assertTrue(state.selection.value.index in assertIs<Screen.Systems>(state.screen.value).rows.indices)
        state.openCollectionsTab(); state.select(1); state.onButton(NxButton.A)   // Collections -> RPGs
        state.screen.value.collectionNames()                             // RPGs resolves to nothing now: the tab stays
        assertEquals(listOf(Recent(mario)), data.recents)                // files untouched
        assertEquals(listOf(Shortcut(mario, "Mario")), data.pins)
    }

    /** Runs inline, but for the one dispatch after [arm]: that one waits for [release]. */
    private class HoldOneDispatcher : kotlinx.coroutines.CoroutineDispatcher() {
        private var armed = false
        private val held = ArrayList<kotlinx.coroutines.Runnable>()
        fun arm() { armed = true }
        fun release() { val r = held.toList(); held.clear(); r.forEach { it.run() } }
        override fun isDispatchNeeded(context: kotlin.coroutines.CoroutineContext) = armed
        override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: kotlinx.coroutines.Runnable) { armed = false; held += block }
    }

    /** An index store that arms [compute] on its next write: the refresh after that write waits in its pass over the games. */
    private class ArmingStore(private val compute: HoldOneDispatcher) : LibraryIndexStore {
        var armNext = false
        private val inner = MemoryLibraryIndexStore()
        override suspend fun read() = inner.read()
        override suspend fun write(text: String): Boolean = inner.write(text).also { if (armNext) { armNext = false; compute.arm() } }
        override suspend fun delete() = inner.delete()
    }

    @Test fun an_older_refresh_finishing_after_a_hide_does_not_bring_the_game_back() = runTest {
        val compute = HoldOneDispatcher()
        val store = ArmingStore(compute)
        val data = FakeUserData()
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)", "Game Boy Advance (GBA)"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"), "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
            ),
        )
        val ui = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), src, RecordingRunner(), NoopPicker(), data, indexStore = store, compute = compute), ui)
        state.load()
        assertTrue("GBA" in rowKinds(state))
        // Art added outside the app: coming back reads it into the index, whose refresh then reads the hidden list
        // (Mario not in it yet) and waits in its pass.
        src.writeBytes(src.ensurePath(ContentRef("Home"), listOf("Roms", "Game Boy (GB)", ".media", "boxart"))!!, "Tetris.png", byteArrayOf(1))
        store.armNext = true
        state.onForeground()
        state.onConsoles(); state.select(1); state.onButton(NxButton.A)   // GBA list: Mario only
        choose(state, ContextKind.HIDE)
        assertEquals(listOf(mario), data.hidden)
        assertFalse("GBA" in rowKinds(state))
        compute.release()   // the older refresh lands now
        advanceUntilIdle()
        assertFalse("GBA" in rowKinds(state), "${rowKinds(state)}")
    }

    @Test fun unhide_restores_the_game_and_an_emptied_hidden_list_returns_to_settings() = runTest {
        val data = FakeUserData(hidden = listOf(mario), pins = listOf(Shortcut(mario, "Mario")))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        assertEquals(listOf("games", "GB", "NDS", "tools"), rowKinds(state))
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(rows.indexOfFirst { it.kind == SettingsKind.HIDDEN }); state.openSelected()
        state.onButton(NxButton.A)                                       // A unhides in the hidden list
        assertEquals(emptyList<String>(), data.hidden)
        assertEquals("Unhidden", state.notice.value)
        val settings = assertIs<Screen.Settings>(state.screen.value)
        assertTrue(settings.rows.none { it.kind == SettingsKind.HIDDEN })
        assertTrue(state.back()); assertTrue(state.back())               // Settings menu -> the Tools tab of the main menu
        assertEquals(listOf("pin:Mario", "games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
    }

    private fun openHiddenList(state: AppState) {
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(rows.indexOfFirst { it.kind == SettingsKind.HIDDEN }); state.openSelected()
        assertEquals(ListSource.Hidden, assertIs<Screen.Games>(state.screen.value).source)
    }

    @Test fun a_in_the_hidden_list_unhides_and_never_launches() = runTest {
        val data = FakeUserData(hidden = listOf(mario))
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), runner = runner, data = data)
        state.load()
        openHiddenList(state)
        state.onButton(NxButton.A)
        assertEquals(emptyList<String>(), data.hidden)
        assertEquals("Unhidden", state.notice.value)
        assertTrue(runner.launched.isEmpty())
        val settings = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LIBRARY, settings.section)
        assertTrue(settings.rows.none { it.kind == SettingsKind.HIDDEN })
        while (state.screen.value !is Screen.Systems && state.back()) {}
        assertTrue("GBA" in rowKinds(state))
    }

    @Test fun menu_and_x_do_nothing_in_the_hidden_list() = runTest {
        val data = FakeUserData(hidden = listOf(mario), resumable = mapOf(("GBA" to "Mario.gba") to ResumeInfo(0, null)))
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), runner = runner, data = data)
        state.load()
        openHiddenList(state)
        state.onButton(NxButton.MENU)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.openContextMenu(0)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.X)
        assertTrue(runner.launched.isEmpty())
        assertEquals(ListSource.Hidden, assertIs<Screen.Games>(state.screen.value).source)
        state.refreshResume()
        assertFalse(state.resumeInfo.value.canResume)
        assertEquals(listOf(mario), data.hidden)
    }

    @Test fun remove_from_recently_played_keeps_the_list_open_on_the_next_row() = runTest {
        val data = FakeUserData(recents = listOf(Recent(mk), Recent(tetris)))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.openList(ListSource.Recent)                                // the Recently Played list (no main menu row)
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.REMOVE_RECENT), menuKinds(state))   // recents: only Remove
        state.onButton(NxButton.A)
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(listOf("Tetris"), list.entries.map { it.game.shownName })
        assertEquals(listOf(Recent(tetris)), data.recents)
        assertNull(state.notice.value)
        state.onButton(NxButton.MENU); state.onButton(NxButton.A)        // remove the last one
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
    }

    @Test fun collection_counts_come_after_the_menu_and_an_unreadable_file_gives_none() = runTest {
        val src = CountingRomsSource(sourceWithCollections(broken = true))
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), src = src, data = data)
        state.load()
        state.openCollectionsTab()
        val rows = assertIs<Screen.Systems>(state.screen.value).rows
        // RPGs: Mario Kart resolves, the missing line does not; Racing is empty; Broken would not read, so no count (not 0).
        assertEquals(listOf(MainRow.Collection("Broken", null), MainRow.Collection("Racing", 0), MainRow.Collection("RPGs", 1)), rows)
        assertEquals(emptyList(), collectionInfoLines(rows[0] as MainRow.Collection))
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
            AppDeps(settings, src, RecordingRunner(), NoopPicker(), indexStore = store, privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)),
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

    /** Opens Rename on the highlighted row, types [text] and presses A. */
    private fun rename(state: AppState, text: String) {
        choose(state, ContextKind.RENAME)
        val p = assertIs<MenuPrompt.Rename>((state.screen.value as Screen.Games).menu!!.prompt)
        state.menuDraft(text)
        assertEquals(text, assertIs<MenuPrompt.Rename>((state.screen.value as Screen.Games).menu!!.prompt).draft)
        assertEquals(p.initial, p.draft)
        state.onButton(NxButton.A)
    }

    @Test fun rename_writes_the_alias_updates_the_index_recents_and_pins_and_resorts_the_list() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", "Zelda.gb", "map.txt")),
            texts = mapOf("Home/Roms/Game Boy (GB)/map.txt" to "Zelda.gb\tLink's Awakening\n"),
        )
        val data = FakeUserData(recents = listOf(Recent(tetris, "Tetris")), pins = listOf(Shortcut(tetris, "Tetris")))
        val store = MemoryLibraryIndexStore()
        val state = state(MemorySettings(ContentRef("Home")), src = src, data = data, store = store)
        state.load()
        state.onConsoles(); state.onButton(NxButton.A)                   // GB list
        assertEquals(listOf("Link's Awakening", "Tetris"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
        state.onButton(NxButton.DOWN)
        rename(state, "  Zed Tetris ")
        assertEquals("Tetris.gb\tZed Tetris\nZelda.gb\tLink's Awakening\n", src.textAt("Home/Roms/Game Boy (GB)/map.txt"))
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(listOf("Link's Awakening", "Zed Tetris"), list.games.map { it.shownName })
        assertEquals(1, state.selection.value.index)                     // the row follows the renamed game
        assertNull(list.menu)
        assertEquals("Renamed", state.notice.value)
        assertEquals(listOf(Recent(tetris, "Zed Tetris")), data.recents)
        assertEquals(listOf(Shortcut(tetris, "Zed Tetris")), data.pins)
        assertTrue(LibraryIndexCodec.decode(store.text!!)!!.systems.first { it.tag == "GB" }.games.any { it.file == "Tetris.gb" && it.name == "Zed Tetris" })
        assertTrue(state.back())
        assertEquals(listOf("games", "GB", "tools"), rowKinds(state))             // Tetris is Continue: not in the Pinned row
    }

    @Test fun rename_with_a_blank_or_unchanged_name_writes_nothing() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)
        rename(state, "   ")
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        rename(state, " Tetris ")
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        rename(state, "a/b")
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        assertTrue(source.written.none { it.endsWith("map.txt") })
        assertNull(state.notice.value)
        choose(state, ContextKind.RENAME); state.onButton(NxButton.B)   // B cancels the prompt
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
    }

    @Test fun rename_a_home_disc_folder_keys_the_folder_name_in_the_parent_map() = runTest {
        val src = FakeRomsSource(dirs = mapOf(
            "Home" to listOf("Roms"), "Home/Roms" to listOf("PlayStation (PS)"),
            "Home/Roms/PlayStation (PS)" to listOf("FF7"), "Home/Roms/PlayStation (PS)/FF7" to listOf("FF7.m3u", "FF7 (Disc 1).cue", "FF7 (Disc 1).bin"),
        ), texts = mapOf("Home/Roms/PlayStation (PS)/FF7/FF7.m3u" to "FF7 (Disc 1).cue\n"))
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)
        rename(state, "Final Fantasy VII")
        assertEquals("FF7\tFinal Fantasy VII\n", src.textAt("Home/Roms/PlayStation (PS)/map.txt"))
        assertEquals(listOf("Final Fantasy VII"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
    }

    @Test fun rename_in_an_extra_writes_the_sources_copy() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val state = state(settings)
        state.load()
        state.onConsoles()
        state.select(1); state.onButton(NxButton.A)                      // GBA: Kirby (extra) and Mario (home)
        val list = assertIs<Screen.Games>(state.screen.value)
        state.select(list.games.indexOfFirst { it.fileName == "Kirby.gba" })
        rename(state, "Kirby's Dream Land")
        assertEquals("Kirby.gba\tKirby's Dream Land\n", source.textAt("Home/Roms/.sources/${settings.extraFolders.single().id}/map.txt"))
        assertTrue(source.written.none { it.startsWith("sd/") })
    }

    @Test fun text_entry_is_open_only_while_a_rename_or_new_collection_prompt_shows() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.onConsoles()
        assertFalse(state.textEntryOpen)
        state.select(1); state.onButton(NxButton.A)                      // GB list
        assertFalse(state.textEntryOpen)
        state.onButton(NxButton.MENU); assertFalse(state.textEntryOpen)  // the menu itself is a list
        state.onButton(NxButton.B)
        choose(state, ContextKind.RENAME); assertTrue(state.textEntryOpen)
        state.onButton(NxButton.B); assertFalse(state.textEntryOpen)
        choose(state, ContextKind.ADD_TO_COLLECTION); assertFalse(state.textEntryOpen)   // the collection submenu
        repeat(2) { state.onButton(NxButton.DOWN) }; state.onButton(NxButton.A)          // New collection…
        assertTrue(state.textEntryOpen)
        state.onButton(NxButton.B); assertFalse(state.textEntryOpen)
    }

    @Test fun a_failed_alias_write_reports_and_changes_nothing() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb")), readOnly = setOf("Home"))
        val refusing = object : com.nxredux.mobile.storage.SidecarStore {
            override suspend fun read(sourceId: String, relativeDir: String, file: String): String? = null
            override suspend fun write(sourceId: String, relativeDir: String, file: String, text: String) = false
            override suspend fun list(sourceId: String, relativeDir: String): List<String> = emptyList()
            override suspend fun delete(sourceId: String, relativeDir: String, file: String) = false
        }
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), src, RecordingRunner(), NoopPicker(), sidecarStore = refusing, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)
        rename(state, "New")
        assertEquals("Could not save the name", state.error.value)
        assertEquals(listOf("Tetris"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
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
        assertIs<MainRow.Collection>(assertIs<Screen.Systems>(screen.value).rows[selection.value.index])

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

    @Test fun back_from_a_console_list_lands_on_that_console_even_when_rows_were_inserted_above() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        state.select(2); state.onButton(NxButton.A)                      // NDS list
        choose(state, ContextKind.ADD_TO_COLLECTION); state.onButton(NxButton.A)   // New collection…
        state.menuDraft("Puzzle"); state.onButton(NxButton.A)
        assertTrue(state.back())
        assertEquals(listOf("games", "GB", "GBA", "NDS", "collections", "tools"), rowKinds(state))
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(2, state.selection.value.index)                     // NDS
    }

    // --- Consoles merged by display name (NX Redux collates sibling Roms/<Name> (<TAG>)/ folders) ---

    private val snes = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Super Nintendo ES (SFC)", "Super Nintendo ES (SUPA)", "Game Boy (GB)"),
            "Home/Roms/Super Nintendo ES (SFC)" to listOf("Zelda.sfc", "Mario World.sfc", "Contra (USA).sfc"),
            "Home/Roms/Super Nintendo ES (SUPA)" to listOf("aladdin.sfc", "Mario World.sfc", "Contra (Japan).sfc", "systems.txt"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
        ),
        // A folder's tag names only its console: these games are on Supafaust by their own Emulator pick.
        texts = mapOf("Home/Roms/Super Nintendo ES (SUPA)/systems.txt" to "aladdin.sfc\tSUPA\nMario World.sfc\tSUPA\nContra (Japan).sfc\tSUPA\n"),
    )

    private fun mergedRow(state: AppState) = assertIs<Screen.Systems>(state.screen.value).rows.filterIsInstance<MainRow.System>().first { it.system.displayName == "Super Nintendo ES" }

    @Test fun consoles_sharing_a_display_name_are_one_main_row_and_a_lone_tag_is_unchanged() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), snes)
        state.load()
        state.onConsoles()
        val rows = assertIs<Screen.Systems>(state.screen.value).rows.filterIsInstance<MainRow.System>()
        assertEquals(listOf(listOf("GB"), listOf("SFC", "SUPA")), rows.map { r -> r.systems.map { it.tag } })
        assertEquals("SFC", mergedRow(state).backdrop.tag)                   // the console's default tag gives the background
        state.openSystem(rows[0].system)                                     // Game Boy: one tag, unchanged
        val gb = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Console(rows[0].system), gb.source)
        assertEquals(listOf(null), gb.entries.map { it.label })
    }

    @Test fun a_merged_row_lists_every_tag_by_name_with_unique_labels_and_launches_under_the_game_tag() = runTest {
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), snes, runner = runner)
        state.load()
        state.onConsoles()
        val row = mergedRow(state)
        state.select(assertIs<Screen.Systems>(state.screen.value).rows.indexOf(row))
        state.openSelected()
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("Super Nintendo ES", games.source.title)
        assertEquals(listOf("SFC", "SUPA"), (games.source as ListSource.Console).systems.map { it.tag })
        assertEquals(
            listOf("aladdin", "Contra (USA) (SFC)", "Contra (Japan) (SUPA)", "Mario World (SFC)", "Mario World (SUPA)", "Zelda"),
            games.entries.map { it.shown },
        )
        assertEquals(listOf("SUPA", "SFC", "SUPA", "SFC", "SUPA", "SFC"), games.entries.map { it.system.tag })
        assertEquals("Mario World", games.entries[4].game.shownName)        // the label is display only
        state.select(4); state.openSelected()                               // Mario World (SUPA)
        assertEquals("SUPA", runner.launched.single().systemTag)
        assertEquals(ContentRef("Home/Roms/Super Nintendo ES (SUPA)/Mario World.sfc"), runner.launched.single().content)
        assertEquals("Mario World", runner.launched.single().displayName)
        assertTrue(state.back())                                            // back on the merged row
        assertEquals(mergedRow(state), assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index])
    }

    @Test fun the_emulator_switch_in_a_merged_list_moves_the_game_and_stays_in_the_merged_list() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), snes)
        state.load()
        state.onConsoles()
        state.openSystem(mergedRow(state).systems[1])                       // any of its systems opens the whole console
        val before = assertIs<Screen.Games>(state.screen.value)
        assertEquals(6, before.entries.size)
        state.select(0)                                                     // aladdin, a SUPA game
        choose(state, ContextKind.EMULATOR)
        val sub = assertIs<Screen.Games>(state.screen.value).menu!!.sub!!
        assertEquals(1, sub.current)                                        // its own tag highlighted, not the list's first
        state.onButton(NxButton.B); state.onButton(NxButton.B)              // the submenu, then the menu
        state.select(5)                                                     // Zelda, an SFC game
        choose(state, ContextKind.EMULATOR)
        assertEquals(0, assertIs<Screen.Games>(state.screen.value).menu!!.sub!!.current)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)          // -> SUPA
        assertEquals("Zelda.sfc\tSUPA\n", snes.textAt("Home/Roms/Super Nintendo ES (SFC)/systems.txt"))
        val after = assertIs<Screen.Games>(state.screen.value)
        assertNull(after.menu)
        assertEquals(listOf("SFC", "SUPA"), (after.source as ListSource.Console).systems.map { it.tag })
        assertEquals(6, after.entries.size)
        val zelda = after.entries[state.selection.value.index]              // the row stays on the moved game
        assertEquals("Zelda", zelda.shown)
        assertEquals("SUPA", zelda.system.tag)
        assertTrue(state.back())
        assertEquals(mergedRow(state), assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index])
    }

    @Test fun hiding_the_last_game_of_one_tag_keeps_the_merged_list_on_the_other() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Game Boy Advance (GBA)", "Game Boy Advance (MGBA)"),
                "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba", "Kirby.gba"),
                "Home/Roms/Game Boy Advance (MGBA)" to listOf("Zelda.gba", "systems.txt"),
            ),
            texts = mapOf("Home/Roms/Game Boy Advance (MGBA)/systems.txt" to "Zelda.gba\tMGBA\n"),
        )
        val state = state(MemorySettings(ContentRef("Home")), src, data = FakeUserData())
        state.load()
        state.onConsoles()
        state.openSystem(mergedRow2(state).system)
        assertEquals(listOf("Kirby", "Mario", "Zelda"), assertIs<Screen.Games>(state.screen.value).entries.map { it.shown })
        state.select(2)
        choose(state, ContextKind.HIDE)                                     // Zelda: MGBA's only game
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals(listOf("Kirby", "Mario"), games.entries.map { it.shown })
        assertEquals(listOf("GBA"), (games.source as ListSource.Console).systems.map { it.tag })
        assertTrue(state.back())
        val row = assertIs<MainRow.System>(assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index])
        assertEquals(listOf("GBA"), row.systems.map { it.tag })
    }

    private fun mergedRow2(state: AppState) = assertIs<Screen.Systems>(state.screen.value).rows.filterIsInstance<MainRow.System>().single()

    // --- Main menu tabs: L1/R1 step them, each keeps its row, every return lands on the right tab ---

    /** Two consoles (GB: Tetris, GBA: Mario); [coOp]: a Collections folder with "Co-op" holding Tetris. */
    private fun twoConsoles(coOp: Boolean = false) = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOfNotNull("Roms", "Collections".takeIf { coOp }),
            "Home/Roms" to listOf("Game Boy (GB)", "Game Boy Advance (GBA)"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
        ) + (if (coOp) mapOf("Home/Collections" to listOf("Co-op.txt")) else emptyMap()),
        texts = if (coOp) mapOf("Home/Collections/Co-op.txt" to "$tetris\n") else emptyMap(),
    )

    /** A library with two consoles and one pin (Mario), no collections, loaded. */
    private fun TestScope.pinnedLibrary(runner: RecordingRunner = RecordingRunner()): AppState =
        state(MemorySettings(ContentRef("Home")), src = twoConsoles(), runner = runner, data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"))))
            .also { it.load() }

    @Test fun the_main_menu_opens_on_the_first_tab_and_l1_r1_step_the_tabs_with_wrap() = runTest {
        val state = pinnedLibrary()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), s.tabs.map { it.category })
        assertEquals(MenuCategory.HOME, s.category)
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.L1); state.onButton(NxButton.L1); state.onButton(NxButton.L1)
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun each_tab_remembers_its_row() = runTest {
        val state = pinnedLibrary()                       // Consoles tab has two rows
        state.onButton(NxButton.R1)                       // Consoles
        state.onButton(NxButton.DOWN)                     // second console
        state.onButton(NxButton.R1); state.onButton(NxButton.L1)   // Tools and back
        assertEquals(1, state.selection.value.index)
        assertEquals(2, state.selection.value.count)
    }

    // --- The Games tab: every game as a game list, in the tab row between Home and Consoles ---

    /** One console (GB) of four games, Alpha to Delta. */
    private fun fourGames() = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Alpha.gb", "Bravo.gb", "Charlie.gb", "Delta.gb"),
        ),
    )

    /** The screen is the Games tab (a game list of every game, with the tab row). */
    private fun AppState.gamesTab(): Screen.Games =
        assertIs<Screen.Games>(screen.value).also { assertTrue(it.isTab, "not the Games tab: ${it.source}"); assertEquals(ListSource.AllGames, it.source) }
    private fun AppState.highlighted(): String = gamesTab().entries[selection.value.index].game.shownName

    @Test fun r1_from_home_lands_on_the_games_tab_as_a_game_list() = runTest {
        val state = pinnedLibrary()
        state.onButton(NxButton.R1)
        val g = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.AllGames, g.source)
        assertEquals(listOf("Mario", "Tetris"), g.entries.map { it.game.shownName })
        val bar = assertNotNull(g.tabBar)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), bar.categories)
        assertEquals(1, bar.index)
        assertEquals(ListSelection(0, 2), state.selection.value)
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.CONSOLES, state.category())
        state.onButton(NxButton.L1)
        state.gamesTab()
        state.onButton(NxButton.L1)
        assertEquals(MenuCategory.HOME, state.category())
    }

    @Test fun a_tab_tap_opens_the_games_tab() = runTest {
        val state = pinnedLibrary()
        state.selectTab(1)
        assertEquals(1, state.gamesTab().tabBar?.index)
        state.selectTab(2)
        assertEquals(MenuCategory.CONSOLES, state.category())
        state.selectTab(0)
        assertEquals(MenuCategory.HOME, state.category())
    }

    @Test fun the_games_tab_remembers_its_game_not_its_row() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = fourGames())
        state.load(); advanceUntilIdle()
        state.selectTab(1); state.select(2)
        assertEquals("Charlie", state.highlighted())
        state.onButton(NxButton.R1)                                          // Consoles
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.single())
        assertEquals("Alpha", assertIs<Screen.Games>(state.screen.value).entries[state.selection.value.index].game.shownName)
        choose(state, ContextKind.HIDE); advanceUntilIdle()                  // Alpha hidden: every game after it moves up a row
        state.onButton(NxButton.B)                                           // Consoles again
        state.onButton(NxButton.L1)
        assertEquals(listOf("Bravo", "Charlie", "Delta"), state.gamesTab().entries.map { it.game.shownName })
        assertEquals("Charlie", state.highlighted())                         // the game, not row 2 (Delta now)
    }

    @Test fun the_games_tab_survives_a_library_change_while_showing() = runTest {
        val src = fourGames()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load(); advanceUntilIdle()
        state.selectTab(1); state.select(1)
        assertEquals("Bravo", state.highlighted())
        src.writeBytes(ContentRef("Home/Roms/Game Boy (GB)"), "Aardvark.gb", byteArrayOf(1))   // sorts first
        state.rescan(); advanceUntilIdle()
        assertEquals(listOf("Aardvark", "Alpha", "Bravo", "Charlie", "Delta"), state.gamesTab().entries.map { it.game.shownName })
        assertEquals("Bravo", state.highlighted())                           // still Bravo, a row further down
        assertEquals(1, state.gamesTab().tabBar?.index)
        choose(state, ContextKind.HIDE); advanceUntilIdle()                  // Bravo hidden from the tab: the nearest row
        assertEquals(listOf("Aardvark", "Alpha", "Charlie", "Delta"), state.gamesTab().entries.map { it.game.shownName })
        assertEquals("Charlie", state.highlighted())
    }

    @Test fun the_last_game_gone_drops_the_tab() = runTest {
        val state = pinnedLibrary()                                          // Mario and Tetris
        state.selectTab(1)
        choose(state, ContextKind.HIDE); advanceUntilIdle()                  // Mario: the tab stays, on Tetris
        assertEquals(listOf("Tetris"), state.gamesTab().entries.map { it.game.shownName })
        assertEquals("Tetris", state.highlighted())
        choose(state, ContextKind.HIDE); advanceUntilIdle()                  // the last game: no Games (nor Consoles) tab
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertTrue(s.tabs.none { it.category == MenuCategory.GAMES }, s.tabs.map { it.category }.toString())
        assertEquals(MenuCategory.TOOLS, s.category)                         // the next tab there is

        // Remembered, not showing: the library emptied by a scan lands on the next tab too.
        val src = twoConsoles()
        val other = state(MemorySettings(ContentRef("Home")), src = src)
        other.load(); advanceUntilIdle()
        other.selectTab(1); other.gamesTab()
        src.delete("Home/Roms/Game Boy (GB)/Tetris.gb"); src.delete("Home/Roms/Game Boy Advance (GBA)/Mario.gba")
        other.rescan(); advanceUntilIdle()
        val t = assertIs<Screen.Systems>(other.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.TOOLS), t.tabs.map { it.category })
        assertEquals(MenuCategory.TOOLS, t.category)
    }

    @Test fun a_launch_from_the_games_tab_returns_to_it() = runTest {
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")), src = fourGames(), runner = runner, data = FakeUserData())
        state.load(); advanceUntilIdle()
        state.selectTab(1); state.select(2)
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals("Charlie.gb", runner.launched.single().fileName)
        state.onForeground(); advanceUntilIdle()                             // back from the game: the menu's rows rebuilt
        assertEquals(1, state.gamesTab().tabBar?.index)
        assertEquals("Charlie", state.highlighted())
    }

    @Test fun all_games_is_built_once_per_library_state() = runTest {
        val src = fourGames()
        val settings = androidSettings("a/A")
        val state = state(settings, src = src, launcher = FakeLauncher(listOf(gAlpha, gGamma)))
        state.load(); advanceUntilIdle()
        val first = state.allGames()
        assertEquals(listOf("Alpha", "Alpha", "Bravo", "Charlie", "Delta"), first.map { it.game.shownName })   // the Android Alpha too
        assertSame(first, state.allGames())
        state.selectTab(1); state.onButton(NxButton.L1); state.selectTab(1)   // tab switches build nothing
        assertSame(first, state.gamesTab().entries)
        assertSame(first, state.allGames())
        src.writeBytes(ContentRef("Home/Roms/Game Boy (GB)"), "Echo.gb", byteArrayOf(1))
        state.rescan(); advanceUntilIdle()                                   // a new library: rebuilt
        val rescanned = state.allGames()
        assertNotSame(first, rescanned)
        assertTrue(rescanned.any { it.game.shownName == "Echo" })
        assertSame(rescanned, state.allGames())
        settings.androidConsoleApps = listOf("a/A", "g/G")
        state.onForeground(); advanceUntilIdle()                             // a new Android console: rebuilt
        val more = state.allGames()
        assertNotSame(rescanned, more)
        assertEquals(listOf("Alpha", "Gamma"), more.filter { it.system.android }.map { it.game.shownName })
    }

    // --- The Games tab's keys ---

    /** One console (GB) of five games over three letters: Alpha, Apex, Bravo, Bust, Charlie. */
    private fun letteredGames() = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Alpha.gb", "Apex.gb", "Bravo.gb", "Bust.gb", "Charlie.gb"),
        ),
    )

    private fun TestScope.letteredTab(settings: MemorySettings = MemorySettings(ContentRef("Home"))): AppState =
        state(settings, src = letteredGames()).also { it.load(); advanceUntilIdle(); it.selectTab(1); it.gamesTab() }

    @Test fun in_the_games_tab_l2_r2_jump_by_letter_and_l1_r1_switch_tabs() = runTest {
        val state = letteredTab()
        assertEquals("Alpha", state.highlighted())
        state.onButton(NxButton.R2)
        assertEquals("Bravo", state.highlighted())                           // the first B game
        state.onButton(NxButton.R2)
        assertEquals("Charlie", state.highlighted())
        state.onButton(NxButton.L2)
        assertEquals("Bravo", state.highlighted())
        state.onButton(NxButton.L2)
        assertEquals("Alpha", state.highlighted())
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.CONSOLES, state.category())                // R1 leaves to Consoles
        state.onButton(NxButton.L1)
        state.gamesTab()
        state.onButton(NxButton.L1)
        assertEquals(MenuCategory.HOME, state.category())
    }

    // L2 / R2 do nothing on Home; a console's list jumps on them as on L1 / R1.
    @Test fun l2_r2_do_nothing_on_home() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = letteredGames())
        state.load(); advanceUntilIdle()
        val home = state.screen.value
        val homeAt = state.selection.value
        state.onButton(NxButton.R2); state.onButton(NxButton.L2)
        assertSame(home, state.screen.value)
        assertEquals(homeAt, state.selection.value)
        state.selectTab(2)                                                   // Consoles
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.single())
        val list = assertIs<Screen.Games>(state.screen.value)
        state.select(1)
        state.onButton(NxButton.R2)                                          // the next letter, as R1
        val afterR2 = state.selection.value.index
        state.select(1)
        state.onButton(NxButton.R1)
        assertEquals(state.selection.value.index, afterR2)
        assertSame(list, state.screen.value)
    }

    @Test fun left_right_in_the_games_tab_switch_tabs_in_a_list_and_move_in_a_grid() = runTest {
        val state = letteredTab()                                            // List
        state.onButton(NxButton.RIGHT)
        assertEquals(MenuCategory.CONSOLES, state.category())
        state.onButton(NxButton.LEFT)
        state.gamesTab()
        state.onButton(NxButton.LEFT)
        assertEquals(MenuCategory.HOME, state.category())

        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.GRID }
        val grid = letteredTab(settings)
        grid.onGridLayout(3)
        grid.onButton(NxButton.RIGHT)
        assertEquals("Apex", grid.highlighted())                             // one tile
        grid.onButton(NxButton.RIGHT)
        assertEquals("Bravo", grid.highlighted())
        grid.onButton(NxButton.RIGHT)                                        // the row's end: the next tab
        assertEquals(MenuCategory.CONSOLES, grid.category())
        grid.onButton(NxButton.LEFT)
        assertEquals("Bravo", grid.highlighted())                            // back on its game
        grid.onGridLayout(3)
        grid.onButton(NxButton.LEFT); grid.onButton(NxButton.LEFT)
        assertEquals("Alpha", grid.highlighted())
        grid.onButton(NxButton.LEFT)                                         // the row's start: the tab before
        assertEquals(MenuCategory.HOME, grid.category())

        // A console's List game list still pages with LEFT / RIGHT.
        val list = state(MemorySettings(ContentRef("Home")), src = letteredGames())
        list.load(); advanceUntilIdle()
        list.selectTab(2)
        list.openSystem(assertIs<Screen.Systems>(list.screen.value).systems.single())
        list.onPageRows(2)
        list.onButton(NxButton.RIGHT)
        assertEquals(2, list.selection.value.index)
        assertIs<Screen.Games>(list.screen.value)
    }

    @Test fun a_held_direction_or_shoulder_never_switches_tab_from_the_games_tab() = runTest {
        val state = letteredTab()
        for (b in listOf(NxButton.RIGHT, NxButton.LEFT, NxButton.R1, NxButton.L1)) {
            state.onButton(b, repeat = true)
            state.gamesTab()
        }
        state.onButton(NxButton.R2, repeat = true); state.onButton(NxButton.R2, repeat = true); state.onButton(NxButton.R2, repeat = true)
        assertEquals("Charlie", state.highlighted())                         // a held R2 stops on the last letter, in the tab
        state.onButton(NxButton.L2, repeat = true); state.onButton(NxButton.L2, repeat = true); state.onButton(NxButton.L2, repeat = true)
        assertEquals("Alpha", state.highlighted())

        val grid = letteredTab(MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.GRID })
        grid.onGridLayout(3)
        repeat(4) { grid.onButton(NxButton.RIGHT, repeat = true) }
        assertEquals("Bravo", grid.highlighted())                            // held: stops at the row's end
        grid.onButton(NxButton.LEFT, repeat = true); grid.onButton(NxButton.LEFT, repeat = true); grid.onButton(NxButton.LEFT, repeat = true)
        assertEquals("Alpha", grid.highlighted())

        val carousel = letteredTab(MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; gameListOrientation = MenuOrientation.VERTICAL })
        carousel.onButton(NxButton.RIGHT, repeat = true)
        carousel.gamesTab()
        carousel.onButton(NxButton.RIGHT)                                    // a vertical stack: a fresh press switches tab
        assertEquals(MenuCategory.CONSOLES, carousel.category())
    }

    @Test fun start_in_the_games_tab_is_the_global_search() = runTest {
        val state = letteredTab()
        state.select(2)                                                      // Bravo
        state.onButton(NxButton.START)
        assertEquals("", state.gamesTab().search)                            // the menu's search prompt, over the tab
        assertTrue(state.textEntryOpen)
        state.searchDraft("bu")
        state.onButton(NxButton.A)
        val results = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Search("bu"), results.source)                // the global search's results, not a Filtered list
        assertEquals(listOf("Bust"), results.entries.map { it.game.shownName })
        assertTrue(state.back())
        assertEquals("Bravo", state.highlighted())                           // back on the tab, on its game
        state.onButton(NxButton.START)
        assertEquals("bu", state.gamesTab().search)                          // the last search, as on any tab
        state.onButton(NxButton.START)                                       // START closes it again
        assertNull(state.gamesTab().search)
        state.onButton(NxButton.START)
        assertTrue(state.back())
        assertNull(state.gamesTab().search)
    }

    @Test fun the_global_search_draft_on_the_games_tab_survives_a_menu_rebuild() = runTest {
        val state = letteredTab()
        state.onButton(NxButton.START)
        state.searchDraft("ch")
        state.onForeground(); advanceUntilIdle()
        assertEquals("ch", state.gamesTab().search)
    }

    @Test fun the_games_tab_has_no_list_search() = runTest {
        val state = letteredTab(MemorySettings(ContentRef("Home")).apply { gameListLayoutOptions = true })
        state.openListSearch()
        assertNull(state.gamesTab().search)
        state.onButton(NxButton.START)                                       // the global prompt, never a Filtered list
        state.searchDraft("al"); state.onButton(NxButton.A)
        assertEquals(ListSource.Search("al"), assertIs<Screen.Games>(state.screen.value).source)
    }

    // The Layout icon opens the game lists' Layout dropdown on the tab too, as on a console's list.
    @Test fun the_layout_dropdown_works_on_the_games_tab_and_holds_the_tabs_keys() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            gameListLayoutOptions = true; gameListStyle = MenuStyle.LIST; gameListOrientation = MenuOrientation.HORIZONTAL
        }
        val state = letteredTab(settings)
        state.onButton(NxButton.R2)                                          // Bravo
        val at = state.selection.value.index
        state.toggleLayoutMenu()
        assertEquals(0, state.gamesTab().layoutMenu)                         // on the layout in use
        // Open, the tab's keys are the dropdown's: no tab switch, jump, search, menu or panel.
        for (b in listOf(NxButton.R1, NxButton.L1, NxButton.R2, NxButton.L2, NxButton.LEFT, NxButton.START, NxButton.X, NxButton.Y, NxButton.MENU)) {
            state.onButton(b)
            val tab = state.gamesTab()
            assertEquals(0, tab.layoutMenu, "$b closed the dropdown")
            assertNull(tab.search, "$b searched"); assertNull(tab.menu, "$b opened a menu")
            assertEquals(at, state.selection.value.index, "$b moved the highlight")
        }
        assertNull(state.raPanel.value)
        state.swipeTab(1); state.selectTab(2)                                // nor a swipe or a tap on the tab row
        assertEquals(0, state.gamesTab().layoutMenu)
        state.onButton(NxButton.RIGHT)                                       // the grid's next cell, not the list's page
        assertEquals(1, state.gamesTab().layoutMenu)
        assertEquals(at, state.selection.value.index)
        state.onButton(NxButton.LEFT)
        state.onButton(NxButton.DOWN)                                        // three wide: the row below
        assertEquals(3, state.gamesTab().layoutMenu)
        state.onButton(NxButton.A)                                           // Carousel, vertical left
        assertNull(state.gamesTab().layoutMenu)
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals(MenuOrientation.VERTICAL, state.currentOrientation())  // the tab redraws in it
        assertEquals("Bravo", state.highlighted())                           // on the same game
        state.toggleLayoutMenu()
        state.pickLayout(1)                                                  // a tap: Grid
        assertEquals(MenuStyle.GRID, settings.gameListStyle)
        assertEquals("Bravo", state.highlighted())
        state.toggleLayoutMenu()
        assertTrue(state.back())                                             // B closes the dropdown first
        assertNull(state.gamesTab().layoutMenu)
        state.toggleLayoutMenu()
        state.onButton(NxButton.B)
        assertNull(state.gamesTab().layoutMenu)
        state.toggleLayoutMenu(); state.toggleLayoutMenu()                   // the icon again closes it
        assertNull(state.gamesTab().layoutMenu)
        settings.gameListLayoutOptions = false                               // Layout options off: no dropdown
        state.toggleLayoutMenu()
        assertNull(state.gamesTab().layoutMenu)
    }

    @Test fun the_games_tabs_layout_dropdown_survives_a_menu_rebuild() = runTest {
        val settings = androidSettings("a/A").apply { gameListLayoutOptions = true }
        val state = state(settings, src = fourGames(), launcher = FakeLauncher(listOf(gAlpha, gGamma)))
        state.load(); advanceUntilIdle()
        state.selectTab(1)
        state.toggleLayoutMenu()
        state.onButton(NxButton.RIGHT)
        val before = state.gamesTab()
        settings.androidConsoleApps = listOf("a/A", "g/G")
        state.onForeground(); advanceUntilIdle()                             // a new Android console: the menu rebuilt
        val after = state.gamesTab()
        assertNotSame(before.entries, after.entries)
        assertTrue(after.entries.any { it.game.shownName == "Gamma" })
        assertEquals(1, after.layoutMenu)                                    // still open, on the same choice
    }

    @Test fun b_in_the_games_tab_is_the_menus_b() = runTest {
        val state = letteredTab()
        val tab = state.gamesTab()
        assertFalse(state.back())                                            // nothing to close, not pushed: the menu's B
        assertSame(tab, state.screen.value)
        state.openContextMenu()
        assertNotNull(state.gamesTab().menu)
        assertTrue(state.back())                                             // the game's menu closes first
        assertNull(state.gamesTab().menu)
        assertFalse(state.back())
        state.gamesTab()
    }

    @Test fun x_opens_the_achievements_panel_in_the_games_tab() = runTest {
        val f = panelFixture()
        f.state.selectTab(1)
        val at = f.state.gamesTab().entries.indexOfFirst { it.game.fileName == "Tetris.gb" }
        f.state.select(at)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertEquals(listOf("First", "Second"), assertNotNull(f.state.raPanel.value).visible.map { it.title })
        assertTrue(f.state.back())                                           // B closes the panel first
        assertNull(f.state.raPanel.value)
        assertFalse(f.state.back())
        f.state.gamesTab()
    }

    // --- The menu's duties on the Games tab ---

    @Test fun the_android_games_question_is_asked_over_the_games_tab() = runTest {
        val launcher = FakeLauncher()
        val state = state(MemorySettings(ContentRef("Home")), src = fourGames(), launcher = launcher)
        state.load(); advanceUntilIdle()
        state.selectTab(1); state.gamesTab()
        assertNull(state.androidGamesAsk.value)
        launcher.apps = listOf(gAlpha)                                       // a game installed while away
        state.onForeground(); advanceUntilIdle()
        assertEquals(listOf("a/A"), assertNotNull(state.androidGamesAsk.value).ids)
    }

    // A Systems tab never has a game list's panels; the Games tab has: the question waits until the panel closes.
    @Test fun the_android_games_question_waits_while_a_panel_is_open_on_the_games_tab() = runTest {
        val launcher = FakeLauncher()
        val f = panelFixture(launcher = launcher)
        f.state.selectTab(1); f.state.gamesTab()
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        launcher.apps = listOf(gAlpha)                                       // a game installed while away
        f.state.onForeground(); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        assertNull(f.state.androidGamesAsk.value)                            // not over the panel
        assertTrue(f.state.back()); advanceUntilIdle()                       // B closes the panel: the question now
        assertNull(f.state.raPanel.value)
        assertEquals(listOf("a/A"), assertNotNull(f.state.androidGamesAsk.value).ids)
    }

    @Test fun an_offline_extra_back_rescans_from_the_games_tab_and_lands_on_its_game() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val card = CardSource(source, looseMounted = false)
        val store = MemoryLibraryIndexStore()
        val st = state(settings, card, store = store)
        st.load()
        st.dismissNotice()
        st.selectTab(1)
        st.select(st.gamesTab().entries.indexOfFirst { it.game.shownName == "Tetris" })
        val writes = store.writes
        card.looseMounted = true
        st.onForeground(); advanceUntilIdle()
        assertEquals(writes + 1, store.writes)                               // rescanned
        assertTrue(st.gamesTab().entries.any { it.game.shownName == "Kirby" })
        assertEquals("Tetris", st.highlighted())                             // Kirby sorts before it: the same game, not the row
    }

    @Test fun a_grant_on_resume_reloads_the_games_tab() = runTest {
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
        st.selectTab(1)
        assertEquals(listOf("Mario"), st.gamesTab().entries.map { it.game.shownName })
        access.isGranted = true
        st.onAllFilesAccessChanged(); advanceUntilIdle()
        assertEquals(fileHome, settings.treeRef)
        assertEquals(listOf("Tetris"), st.gamesTab().entries.map { it.game.shownName })   // reloaded from the file home, on the tab
    }

    @Test fun android_games_coming_and_going_keep_the_games_tab_on_its_game() = runTest {
        val launcher = FakeLauncher(listOf(gAlpha))
        val state = state(androidSettings("a/A", "g/G"), src = fourGames(), launcher = launcher)
        state.load(); advanceUntilIdle()
        state.selectTab(1)
        state.select(state.gamesTab().entries.indexOfFirst { it.game.shownName == "Charlie" })
        launcher.apps = listOf(gAlpha, gGamma)                               // Gamma installed
        state.onForeground(); advanceUntilIdle()
        assertTrue(state.gamesTab().entries.any { it.game.shownName == "Gamma" })
        assertEquals("Charlie", state.highlighted())
        launcher.apps = listOf(gGamma)                                       // the Android Alpha uninstalled: a row above goes
        state.onForeground(); advanceUntilIdle()
        assertEquals(listOf("Alpha", "Bravo", "Charlie", "Delta", "Gamma"), state.gamesTab().entries.map { it.game.shownName })
        assertEquals(ListSource.AllGames, state.gamesTab().source)
        assertEquals("Charlie", state.highlighted())
    }

    @Test fun the_games_tab_list_is_not_rebuilt_on_a_return_with_the_same_apps() = runTest {
        val launcher = FakeLauncher(listOf(gAlpha))
        val state = state(androidSettings("a/A", "g/G"), src = fourGames(), launcher = launcher)
        state.load(); advanceUntilIdle()
        state.onForeground(); advanceUntilIdle()
        val first = state.allGames()
        state.onForeground(); advanceUntilIdle()
        assertSame(first, state.allGames())                                  // the same apps: the same list
        state.onForeground(); advanceUntilIdle()
        assertSame(first, state.allGames())
        launcher.apps = listOf(gAlpha, gGamma)
        state.onForeground(); advanceUntilIdle()
        assertNotSame(first, state.allGames())                               // a real change: rebuilt
    }

    @Test fun the_remembered_games_tab_losing_its_last_game_lands_on_the_next_tab() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb")))
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load(); advanceUntilIdle()
        state.selectTab(1); state.gamesTab()
        state.onButton(NxButton.START); state.searchDraft("tetris"); state.onButton(NxButton.A)   // a list off the tab, the tab remembered
        assertEquals(ListSource.Search("tetris"), assertIs<Screen.Games>(state.screen.value).source)
        choose(state, ContextKind.HIDE); advanceUntilIdle()                  // the library's last game
        while (state.screen.value !is Screen.Systems && state.back()) {}
        val s = assertIs<Screen.Systems>(state.screen.value)                 // never an empty Games tab
        assertTrue(s.tabs.none { it.category == MenuCategory.GAMES }, s.tabs.map { it.category }.toString())
        assertEquals(MenuCategory.TOOLS, s.category)
    }

    @Test fun b_from_a_console_list_lands_on_consoles_on_that_console() = runTest {
        val state = pinnedLibrary()
        state.onButton(NxButton.R1); state.onButton(NxButton.R1); state.onButton(NxButton.DOWN)   // Consoles (past Games), second console
        val chosen = assertIs<MainRow.System>(assertIs<Screen.Systems>(state.screen.value).rows[1])
        state.onButton(NxButton.A)
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.CONSOLES, back.category)
        assertEquals(chosen, back.rows[state.selection.value.index])
    }

    @Test fun a_pin_launch_returns_to_home_on_its_row() = runTest {
        val runner = RecordingRunner()
        // Two pins: the launched one becomes Continue and leaves the rows; focus follows it to Continue.
        val state = state(MemorySettings(ContentRef("Home")), src = twoConsoles(), runner = runner, data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"), Shortcut(tetris, "Tetris"))))
            .also { it.load() }
        state.selectHome { it is MainRow.Pin && it.entry.game.path == mario }
        state.onButton(NxButton.A)                                       // A launches the pin (RecordingRunner records it)
        assertEquals(1, runner.launched.size)
        state.load()   // returning from the game re-shows the library, as the host does
        advanceUntilIdle()
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        assertEquals(listOf(tetris), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.path })   // Mario is Continue now
        assertEquals(0, state.selection.value.index)                     // on Continue: the game just played
        assertEquals(mario, assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.path)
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

    // A pin or recent written for an extra copy the scan hides behind the home game (same file, loose):
    // it shows as the home game, and Unpin / Remove clear that line too.
    private suspend fun TestScope.hiddenCopyLibrary(data: FakeUserData, write: FakeUserData.(String) -> Unit): AppState {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Game Boy (GB)"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
                "sd/Loose" to listOf("Tetris.gb"),
            ),
        )
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val state = state(settings, src = src, data = data).also { it.load() }
        data.write("/Extra/${settings.extraFolders.single().id}/Tetris.gb")   // the copy's line (the folder's id is the app's)
        return state.also { it.load() }
    }

    @Test fun unpinning_a_pin_written_for_a_hidden_copy_removes_it() = runTest {
        val data = FakeUserData()
        val state = hiddenCopyLibrary(data) { pins = listOf(Shortcut(it, "Tetris")) }
        state.selectHome { it is MainRow.Pin }
        choose(state, ContextKind.UNPIN)
        advanceUntilIdle()
        assertEquals(emptyList(), data.pins)
    }

    @Test fun removing_a_recent_written_for_a_hidden_copy_removes_it() = runTest {
        val data = FakeUserData()
        val state = hiddenCopyLibrary(data) { recents = listOf(Recent(it)) }
        state.openList(ListSource.Recent)
        assertEquals(listOf("Tetris"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
        choose(state, ContextKind.REMOVE_RECENT)
        advanceUntilIdle()
        assertEquals(emptyList(), data.recents)
    }

    @Test fun unpinning_the_last_pin_stays_on_home() = runTest {
        val state = pinnedLibrary()
        state.selectHome { it is MainRow.Pin }
        choose(state, ContextKind.UNPIN)   // the one pin
        advanceUntilIdle()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), s.tabs.map { it.category })
        assertEquals(MenuCategory.HOME, s.category)
        assertEquals(listOf(MainRow.PickAGame), s.rows.filterNot { it is MainRow.Shelf })                  // nothing played, no pins left: a fresh Home
        assertTrue(state.selection.value.index in s.rows.indices)
    }

    @Test fun continue_resumes_from_its_slot_and_its_hint_says_resume_only_with_a_save() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(tetris), Recent(mk)), resumable = tetrisResumable)
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load()
        advanceUntilIdle()
        val menu = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, menu.category)
        assertTrue(state.resumeInfo.value.canResume)                     // Tetris has a save
        state.onButton(NxButton.X)                                       // X does nothing on the main menu
        assertTrue(runner.launched.isEmpty())
        state.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals(9, runner.launched.single().resumeSlot)
        assertEquals("GB", runner.launched.single().systemTag)
        data.recents = listOf(Recent(mk), Recent(tetris))                // Mario Kart DS played since (no save)
        state.onForeground(); advanceUntilIdle()
        assertEquals("Mario Kart DS.nds", assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.fileName)
        assertFalse(state.resumeInfo.value.canResume)                    // no save: A Play
    }

    @Test fun back_from_a_game_over_its_list_rebuilds_continue_for_the_menu_after_it() = runTest {
        val runner = RecordingRunner()
        val resumable = HashMap<Pair<String, String>, ResumeInfo>()
        val data = FakeUserData(recents = listOf(Recent(mk)), resumable = resumable)
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load(); advanceUntilIdle()
        state.openConsole("GB"); advanceUntilIdle()
        state.onButton(NxButton.A); advanceUntilIdle()                   // Tetris, from its list: no save yet
        data.recents = listOf(Recent(tetris), Recent(mk))
        resumable[("GB" to "Tetris.gb")] = ResumeInfo(9, "file:///Tetris.gb.9.bmp?v=2")   // Save & Quit wrote its screenshot
        state.onForeground(); advanceUntilIdle()                         // back from the game, on the list
        assertIs<Screen.Games>(state.screen.value)                       // the list is left as it was
        state.back(); advanceUntilIdle()                                 // B: the main menu
        state.selectTab(0); advanceUntilIdle()                           // Home
        val cont = assertIs<MainRow.Continue>(state.screen.value.homeRows[0])
        assertEquals("Tetris.gb", cont.entry.game.fileName)
        assertEquals("file:///Tetris.gb.9.bmp?v=2", cont.resume.previewPath)   // its new resume frame, not the art
    }

    @Test fun back_from_a_game_resumed_from_the_switcher_shows_its_new_resume_frame_there_and_on_home() = runTest {
        for (fromList in listOf(false, true)) {
            val runner = RecordingRunner()
            val resumable = HashMap(mapOf(("GB" to "Tetris.gb") to ResumeInfo(9, "file:///Tetris.gb.9.bmp?v=1")))
            val data = FakeUserData(recents = listOf(Recent(tetris)), resumable = resumable)
            val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
            state.load(); advanceUntilIdle()
            if (fromList) { state.openConsole("NDS"); advanceUntilIdle() }   // the switcher over a game list
            state.onButton(NxButton.SELECT); advanceUntilIdle()
            state.onButton(NxButton.A); advanceUntilIdle()               // resumes Tetris
            assertEquals(9, runner.launched.single().resumeSlot)
            resumable[("GB" to "Tetris.gb")] = ResumeInfo(9, "file:///Tetris.gb.9.bmp?v=2")   // a newer resume point
            state.onForeground(); advanceUntilIdle()                     // back from the game: the switcher again
            val sw = assertIs<Screen.Switcher>(state.screen.value)
            assertEquals("file:///Tetris.gb.9.bmp?v=2", sw.entries.single().resume.previewPath, "fromList=$fromList")
            state.onButton(NxButton.B); advanceUntilIdle()               // closed: what it opened over
            if (fromList) { assertIs<Screen.Games>(state.screen.value); state.back(); advanceUntilIdle() }
            state.selectTab(0); advanceUntilIdle()                       // Home
            val cont = assertIs<MainRow.Continue>(state.screen.value.homeRows[0])
            assertEquals("file:///Tetris.gb.9.bmp?v=2", cont.resume.previewPath, "fromList=$fromList")
        }
    }

    /** A Game Boy list of eight games over four letter groups: # (0), A (1-2), B (3), C (4-5), Z (6-7). */
    private val lettersSource = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("1942.gb", "Alleyway.gb", "Asteroids.gb", "Battletoads.gb", "Castlevania.gb", "Contra.gb", "Zelda.gb", "Zoids.gb"),
        ),
    )

    private fun TestScope.lettersList(style: MenuStyle, orientation: MenuOrientation = MenuStyles.DEFAULT_ORIENTATION): AppState {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = style; gameListOrientation = orientation }
        val state = state(settings, src = lettersSource)
        state.load()
        state.openConsole("GB")
        assertEquals(listOf("1942", "Alleyway", "Asteroids", "Battletoads", "Castlevania", "Contra", "Zelda", "Zoids"),
            assertIs<Screen.Games>(state.screen.value).entries.map { it.shown })
        return state
    }

    @Test fun l1_and_r1_jump_by_letter_in_a_console_list_in_every_layout() = runTest {
        for (style in MenuStyle.entries) for (orientation in MenuOrientation.entries) {
            val state = lettersList(style, orientation)
            val at = { state.selection.value.index }
            state.onButton(NxButton.R1); assertEquals(1, at(), "$style $orientation")       // # -> A
            state.onButton(NxButton.R1); assertEquals(3, at())                                // A -> B
            state.onButton(NxButton.R1, repeat = true); assertEquals(4, at())                 // held: on to C
            state.onButton(NxButton.DOWN)                                                     // Contra, inside C
            state.onButton(NxButton.L1); assertEquals(3, at())                                // the previous group: B
            state.select(7); state.onButton(NxButton.R1); assertEquals(7, at())               // the last group: stays
            assertIs<Screen.Games>(state.screen.value)                                        // no tab switched
        }
    }

    // L2 / R2 jump by letter in a console's list too, as L1 / R1 there and L2 / R2 on the Games tab.
    // Consoles, Collections and Tools: L2 / R2 move to the next or previous letter of the tab's names, as a game list's
    // jump ([ListJumps.letter]); the tab stays (L1 / R1 are the tabs').
    @Test fun l2_and_r2_jump_by_letter_on_the_consoles_and_tools_tabs() = runTest {
        val state = searchState(MemorySettings(ContentRef("Home")))
        for (category in listOf(MenuCategory.CONSOLES, MenuCategory.TOOLS)) {
            state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == category })
            val names = assertIs<Screen.Systems>(state.screen.value).rows.map {
                when (it) { is MainRow.System -> it.system.displayName; is MainRow.Tool -> it.row.label; else -> error("$it") }
            }
            assertTrue(names.map(ListJumps::group).distinct().size > 1, "$category $names")
            state.select(0)
            state.onButton(NxButton.R2)
            val at = state.selection.value.index
            assertEquals(ListJumps.letter(names, 0, 1), at, "$category")
            assertTrue(at > 0, "$category")
            state.onButton(NxButton.L2)
            assertEquals(ListJumps.letter(names, at, -1), state.selection.value.index, "$category")
            assertEquals(category, assertIs<Screen.Systems>(state.screen.value).category)
        }
    }

    @Test fun l2_and_r2_jump_by_letter_in_a_console_list() = runTest {
        val state = lettersList(MenuStyle.LIST, MenuStyles.DEFAULT_ORIENTATION)
        val at = { state.selection.value.index }
        state.onButton(NxButton.R2); assertEquals(1, at())                                    // # -> A
        state.onButton(NxButton.R2); assertEquals(3, at())                                    // A -> B
        state.onButton(NxButton.DOWN)                                                         // Castlevania: C
        state.onButton(NxButton.L2); assertEquals(3, at())                                    // the previous group: B
        assertIs<Screen.Games>(state.screen.value)
    }

    @Test fun recently_played_is_not_in_name_order_so_l1_and_r1_do_nothing() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris), Recent(mk), Recent(mario)))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        state.openList(ListSource.Recent); advanceUntilIdle()
        assertEquals(listOf("Tetris", "Mario Kart DS", "Mario"), assertIs<Screen.Games>(state.screen.value).entries.map { it.shown })
        state.onButton(NxButton.R1); assertEquals(0, state.selection.value.index)
        state.select(2); state.onButton(NxButton.L1); assertEquals(2, state.selection.value.index)
        assertIs<Screen.Games>(state.screen.value)
    }

    @Test fun left_and_right_page_by_the_rows_shown_in_list_minimal_and_the_vertical_stacks() = runTest {
        val layouts = listOf(
            MenuStyle.LIST to MenuStyles.DEFAULT_ORIENTATION, MenuStyle.MINIMAL to MenuStyles.DEFAULT_ORIENTATION,
            MenuStyle.CAROUSEL to MenuOrientation.VERTICAL, MenuStyle.BACKDROP to MenuOrientation.VERTICAL,
        )
        for ((style, orientation) in layouts) {
            val state = lettersList(style, orientation)
            val at = { state.selection.value.index }
            state.onPageRows(3)                                                               // the layout shows three rows
            state.onButton(NxButton.RIGHT); assertEquals(3, at(), "$style $orientation")
            state.onButton(NxButton.RIGHT, repeat = true); assertEquals(6, at())              // held: another page
            state.onButton(NxButton.RIGHT); assertEquals(7, at())                             // stops on the last
            state.onButton(NxButton.LEFT); assertEquals(4, at())
            state.onButton(NxButton.LEFT); state.onButton(NxButton.LEFT); assertEquals(0, at())   // stops on the first
            assertIs<Screen.Games>(state.screen.value)
        }
    }

    @Test fun left_and_right_still_step_one_tile_in_a_grid_and_a_horizontal_row() = runTest {
        for (style in listOf(MenuStyle.CAROUSEL, MenuStyle.BACKDROP)) {
            val state = lettersList(style, MenuOrientation.HORIZONTAL)
            state.onPageRows(3)
            state.onButton(NxButton.RIGHT); assertEquals(1, state.selection.value.index, "$style")
        }
        val grid = lettersList(MenuStyle.GRID)
        grid.onGridLayout(4); grid.onPageRows(3)
        grid.onButton(NxButton.RIGHT); assertEquals(1, grid.selection.value.index)
    }

    @Test fun a_tab_that_vanishes_lands_the_fallback_on_its_own_row() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src, data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"))))
        state.load()
        state.openCollectionsTab(); state.select(1)                      // Collections, the second collection
        src.delete("Home/Collections/RPGs.txt"); src.delete("Home/Collections/Racing.txt")   // outside the app
        state.rescan()                                                   // the Collections tab goes
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.TOOLS, s.category)                     // the next visible tab after Collections
        assertEquals(0, state.selection.value.index)                     // Tools' own row, not Collections' old index
    }

    @Test fun hidden_tabs_leave_the_tab_row() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.TOOLS), assertIs<Screen.Systems>(state.screen.value).tabs.map { it.category })
    }

    @Test fun with_home_hidden_the_menu_opens_on_the_first_visible_tab_and_home_rebuilds_are_harmless() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(MenuCategory.HOME, MenuCategory.GAMES, settings = settings, data = FakeUserData(recents = listOf(Recent(tetris))))
        fun s() = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.CONSOLES, MenuCategory.TOOLS), s().tabs.map { it.category })
        assertEquals(MenuCategory.CONSOLES, s().category)
        state.onHomeLayout(LAND); advanceUntilIdle()                          // a Home frame: Home rebuilt, not shown
        settings.menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL)
        state.onForeground(); advanceUntilIdle()                              // Home rebuilt in another layout
        assertEquals(MenuCategory.CONSOLES, s().category)
        assertTrue(s().tabs.none { it.category == MenuCategory.HOME })
        state.goHome()
        assertEquals(MenuCategory.CONSOLES, s().category)                     // Home pressed: the first visible tab
    }

    @Test fun with_only_home_hidden_the_menu_opens_on_the_games_tab_and_stays_on_its_game() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(MenuCategory.HOME, settings = settings, data = FakeUserData(recents = listOf(Recent(tetris))))
        val opened = state.gamesTab()
        assertEquals(0, assertNotNull(opened.tabBar).index)                  // the first visible tab
        assertEquals(listOf(MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), opened.tabBar.categories)
        state.select(1)
        val game = state.highlighted()
        state.onHomeLayout(LAND); advanceUntilIdle()                          // a Home frame: Home rebuilt, not shown
        assertEquals(0, state.gamesTab().tabBar?.index)
        assertEquals(game, state.highlighted())
        settings.menuStyles = LIST_TABS + (MenuCategory.HOME to MenuStyle.CAROUSEL)
        state.onForeground(); advanceUntilIdle()                              // Home rebuilt in another layout
        assertEquals(0, state.gamesTab().tabBar?.index)
        assertEquals(game, state.highlighted())
        state.goHome()                                                        // Home pressed: the first visible tab, this one
        assertEquals(0, state.gamesTab().tabBar?.index)
        state.onButton(NxButton.R1)
        assertEquals(MenuCategory.CONSOLES, state.category())
    }

    @Test fun a_single_tab_never_switches_and_up_stays() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.TOOLS to MenuStyle.CAROUSEL) }
        val state = hiddenTabsState(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, settings = settings)
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.TOOLS), s.tabs.map { it.category })
        assertEquals("NX Redux", mainMenuTitle(s))
        for (b in listOf(NxButton.L1, NxButton.R1)) { state.onButton(b); assertEquals(MenuCategory.TOOLS, state.category()) }
        state.select(0); state.onButton(NxButton.LEFT)                        // past the first item: no tab to switch to
        assertEquals(MenuCategory.TOOLS, state.category())
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.UP)                                           // a row's UP: stays
        assertEquals(0, state.selection.value.index); assertEquals(MenuCategory.TOOLS, state.category())
    }

    @Test fun the_current_tab_hidden_lands_on_the_next_visible_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(settings = settings)
        state.onConsoles()
        settings.showConsolesTab = false
        state.onForeground(); advanceUntilIdle()                              // the rows rebuilt and swapped in
        assertEquals(MenuCategory.TOOLS, state.category())                    // the next after Consoles, not Home
    }

    @Test fun b_from_a_collection_list_lands_on_collections_on_it() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = twoConsoles(coOp = true))
        state.load()                                      // a library with a collection "Co-op" holding one resolvable game
        val tabs = assertIs<Screen.Systems>(state.screen.value).tabs
        state.selectTab(tabs.indexOfFirst { it.category == MenuCategory.COLLECTIONS })
        state.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals(ListSource.Collection("Co-op"), assertIs<Screen.Games>(state.screen.value).source)
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.COLLECTIONS, back.category)
        assertEquals(MainRow.Collection("Co-op", count = 1), back.rows[state.selection.value.index])   // the count is what the list showed
    }

    private fun AppState.pushedMenu(): Screen.Systems = assertIs<Screen.Systems>(screen.value).also { assertTrue(it.pushed, "not pushed") }

    @Test fun a_hidden_tab_opens_over_the_tab_and_b_returns_where_it_was() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"))))
        state.select(1)
        val under = assertIs<Screen.Systems>(state.screen.value).rows[1]
        state.openHiddenTab(MenuCategory.CONSOLES)
        val pushed = state.pushedMenu()
        assertEquals(listOf(MenuCategory.CONSOLES), pushed.tabs.map { it.category })
        assertTrue(pushed.rows.all { it is MainRow.System })
        assertEquals(0, state.selection.value.index)                          // a push opens on its first item
        assertEquals("Consoles", mainMenuTitle(pushed))
        for (b in listOf(NxButton.L1, NxButton.R1, NxButton.LEFT, NxButton.RIGHT)) { state.onButton(b); assertTrue(state.pushedMenu().pushed, "$b") }
        state.openHiddenTab(MenuCategory.CONSOLES)                            // already pushed: nothing stacks
        assertEquals(1, state.pushedMenu().tabs.size)
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(back.pushed)
        assertEquals(MenuCategory.HOME, back.category)
        assertEquals(under, back.rows[state.selection.value.index])           // focus where it was
    }

    @Test fun a_visible_tab_is_never_pushed() = runTest {
        val state = hiddenTabsState()
        state.openHiddenTab(MenuCategory.CONSOLES)
        assertFalse(assertIs<Screen.Systems>(state.screen.value).pushed)
    }

    @Test fun a_hidden_home_is_never_pushed() = runTest {
        val state = hiddenTabsState(MenuCategory.HOME, MenuCategory.GAMES, data = FakeUserData(recents = listOf(Recent(tetris))))
        state.openHiddenTab(MenuCategory.HOME)
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.CONSOLES, s.category)
    }

    @Test fun a_console_opened_from_a_pushed_tab_returns_to_it() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)
        state.openHiddenTab(MenuCategory.CONSOLES)
        val gb = state.pushedMenu().rows.indexOfFirst { (it as MainRow.System).system.tag == "GB" }
        state.select(gb); state.onButton(NxButton.A)
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.B)
        assertEquals(gb, state.selection.value.index)
        assertEquals(MenuCategory.CONSOLES, state.pushedMenu().category)
    }

    @Test fun a_game_launched_from_a_pushed_tab_returns_to_the_main_menus_tab() = runTest {
        val runner = RecordingRunner()
        val state = state(MemorySettings(ContentRef("Home")).apply { showConsolesTab = false }, runner = runner).also { it.load() }
        state.openHiddenTab(MenuCategory.CONSOLES)
        val gb = state.pushedMenu().rows.indexOfFirst { (it as MainRow.System).system.tag == "GB" }
        state.select(gb); state.onButton(NxButton.A)
        state.play(assertIs<Screen.Games>(state.screen.value).games[0])
        assertEquals(1, runner.launched.size)
        state.onButton(NxButton.B)                                            // back from the game's list
        val menu = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(menu.pushed)                                              // the pushed tab is not restored
        assertEquals(MenuCategory.HOME, menu.category)
    }

    @Test fun a_pushed_grid_wraps_left_and_right_at_its_ends() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.CONSOLES to MenuStyle.GRID) }
        val state = hiddenTabsState(MenuCategory.CONSOLES, settings = settings)
        state.openHiddenTab(MenuCategory.CONSOLES)
        state.onGridLayout(3)
        val last = state.pushedMenu().rows.lastIndex
        state.select(0); state.onButton(NxButton.LEFT)
        assertEquals(last, state.selection.value.index)
        state.onButton(NxButton.RIGHT)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.LEFT, repeat = true)                          // a held key stops at the end
        assertEquals(0, state.selection.value.index)
        assertTrue(state.pushedMenu().pushed)
    }

    @Test fun a_pushed_tab_that_empties_drops_back_to_the_tab_underneath() = runTest {
        val src = sourceWithCollections()
        val state = hiddenTabsState(MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, src = src)
        state.openHiddenTab(MenuCategory.COLLECTIONS)
        state.openHiddenTab(MenuCategory.CONSOLES)                            // over a pushed tab: ignored
        assertEquals(MenuCategory.COLLECTIONS, state.pushedMenu().category)
        src.delete("Home/Collections/RPGs.txt"); src.delete("Home/Collections/Racing.txt")
        state.rescan(); advanceUntilIdle()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
    }

    /** Consoles hidden and pushed over Home, with Tetris (resumable) in the switcher; [gone]: Tetris deleted, so its launch fails. */
    private fun TestScope.switcherOverPushedConsoles(runner: RecordingRunner, gone: Boolean): AppState {
        val src = sourceWithCollections()
        val settings = MemorySettings(ContentRef("Home")).apply { showConsolesTab = false }
        val data = FakeUserData(recents = listOf(Recent(tetris)), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val state = state(settings, src = src, runner = runner, data = data).also { it.load(); advanceUntilIdle() }
        state.openHiddenTab(MenuCategory.CONSOLES)
        state.pushedMenu()
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        assertIs<Screen.Switcher>(state.screen.value)
        if (gone) src.delete("Home/Roms/Game Boy (GB)/Tetris.gb")
        state.onButton(NxButton.A); advanceUntilIdle()
        return state
    }

    @Test fun a_game_launched_from_the_switcher_over_a_pushed_tab_returns_to_the_tab_underneath() = runTest {
        val runner = RecordingRunner()
        val state = switcherOverPushedConsoles(runner, gone = false)
        assertEquals(1, runner.launched.size)
        state.onForeground(); advanceUntilIdle()
        assertIs<Screen.Switcher>(state.screen.value)   // back from the game: the switcher, over the tab underneath
        state.onButton(NxButton.B); advanceUntilIdle()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
    }

    @Test fun a_failed_switcher_launch_over_a_pushed_tab_returns_to_the_tab_underneath() = runTest {
        val runner = RecordingRunner()
        val state = switcherOverPushedConsoles(runner, gone = true)
        assertTrue(runner.launched.isEmpty())
        // A launch that never reaches the runner ends nothing: the push stays, B lands on the tab underneath.
        assertEquals(MenuCategory.CONSOLES, state.pushedMenu().category)
        state.dismissError()
        state.onButton(NxButton.B)
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
    }

    /** Collections hidden and pushed, its "Mixed" collection (Tetris) opened as a list. (A coreless game is not listed in a collection, so that guard has no pushed-list path.) */
    private fun pushedCollectionsSource() = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms", "Collections"),
                "Home/Roms" to listOf("Commodore 64 (C64)", "Game Boy (GB)"),
                "Home/Roms/Commodore 64 (C64)" to listOf("Boulder Dash 2.chd"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
                "Home/Collections" to listOf("Mixed.txt"),
            ),
            texts = mapOf("Home/Collections/Mixed.txt" to "/Roms/Commodore 64 (C64)/Boulder Dash 2.chd\n$tetris\n"),
        )

    private fun TestScope.listFromPushedCollections(runner: RecordingRunner, src: FakeRomsSource = pushedCollectionsSource()): AppState {
        val state = hiddenTabsState(MenuCategory.COLLECTIONS, src = src, runner = runner)
        state.openHiddenTab(MenuCategory.COLLECTIONS)
        state.pushedMenu()
        state.select(0); state.onButton(NxButton.A)
        assertIs<Screen.Games>(state.screen.value)
        return state
    }

    @Test fun a_vanished_game_in_a_list_from_a_pushed_tab_keeps_the_push() = runTest {
        val runner = RecordingRunner()
        val src = pushedCollectionsSource()
        val state = listFromPushedCollections(runner, src)
        val gb = assertIs<Screen.Games>(state.screen.value).entries.indexOfFirst { it.system.core != null }
        src.delete("Home/Roms/Game Boy (GB)/Tetris.gb")                       // gone from the tree, still listed
        state.select(gb); state.onButton(NxButton.A); advanceUntilIdle()
        assertTrue(runner.launched.isEmpty())
        assertNotNull(state.error.value)                                      // "Could not find ..."
        state.dismissError()
        state.onButton(NxButton.B)
        assertEquals(MenuCategory.COLLECTIONS, state.pushedMenu().category)
    }

    @Test fun a_game_that_launches_from_a_list_over_a_pushed_tab_ends_the_push() = runTest {
        val runner = RecordingRunner()
        val state = listFromPushedCollections(runner)
        val gb = assertIs<Screen.Games>(state.screen.value).entries.indexOfFirst { it.system.core != null }
        state.select(gb); state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        state.onButton(NxButton.B)
        assertFalse(assertIs<Screen.Systems>(state.screen.value).pushed)
    }

    @Test fun pick_a_game_opens_a_hidden_consoles_tab_pushed() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)                    // no recents: Home's first item is Pick a game
        assertEquals(MainRow.PickAGame, assertIs<Screen.Systems>(state.screen.value).rows[0])
        state.select(0); state.onButton(NxButton.A)
        assertEquals(MenuCategory.CONSOLES, state.pushedMenu().category)
        state.onButton(NxButton.B)                                            // back over Home, on Pick a game
        assertEquals(MenuCategory.HOME, state.category())
        assertEquals(MainRow.PickAGame, assertIs<Screen.Systems>(state.screen.value).rows[state.selection.value.index])
    }

    @Test fun all_pinned_tools_stay_directly_reachable_even_with_tools_tab_hidden() = runTest {
        val state = b2Home(games = 6, tools = 7, hidden = setOf(MenuCategory.TOOLS)); state.load(); advanceUntilIdle()
        state.onHomeLayout(TALL); advanceUntilIdle()
        assertTrue(assertIs<Screen.Systems>(state.screen.value).tabs.none { it.category == MenuCategory.TOOLS })
        val settings = state.screen.value.homeRows.indexOfFirst { (it as? MainRow.PinnedTool)?.row?.kind == ToolKind.SETTINGS }
        assertTrue(settings > 0)
        state.select(settings); state.onButton(NxButton.A)
        assertIs<Screen.SettingsMenu>(state.screen.value)
    }

    @Test fun menu_offers_hidden_tabs_after_the_items_own() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        state.select(0); state.onButton(NxButton.MENU)                        // Continue: Pin, then the hidden tab
        assertEquals(listOf(ContextKind.PIN, ContextKind.OPEN_CONSOLES), menuKinds(state))
        state.onButton(NxButton.B)
        choose(state, ContextKind.OPEN_CONSOLES)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).also { assertTrue(it.pushed) }.category)
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
    }

    @Test fun a_row_without_a_menu_gets_one_holding_just_the_hidden_tabs() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)                    // Home: Pick a game
        state.select(0); state.onButton(NxButton.MENU)
        val menu = assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals(listOf(ContextKind.OPEN_CONSOLES), menu.items.map { it.kind })
        assertEquals("NX Redux", menu.caption)
    }

    @Test fun an_app_on_the_top_screen_ends_the_main_menus_menu_with_its_actions() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, data = FakeUserData(recents = listOf(Recent(tetris))))
        val ran = mutableListOf<TopScreenAction>()
        state.topScreenAction = { ran += it; null }
        state.onScreenApps("Video", null)
        state.select(0); state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.PIN, ContextKind.OPEN_CONSOLES, ContextKind.MOVE_TOP_APP_DOWN, ContextKind.CLOSE_TOP_APP), menuKinds(state))
        val menu = assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals(listOf("Move Video to bottom screen", "Close Video"), menu.items.takeLast(2).map { it.label })
        state.onButton(NxButton.B)
        choose(state, ContextKind.CLOSE_TOP_APP)
        assertEquals(listOf(TopScreenAction.CLOSE), ran)
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        state.onScreenApps(null, null)
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.PIN, ContextKind.OPEN_CONSOLES), menuKinds(state))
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
        assertEquals(listOf(ContextKind.PIN, ContextKind.OPEN_CONSOLES, ContextKind.MOVE_BOTTOM_APP_UP), menuKinds(state))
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

    @Test fun a_long_press_on_pick_a_game_with_tools_hidden_offers_tools() = runTest {
        val state = hiddenTabsState(MenuCategory.TOOLS)                       // no recents: Home's first item is Pick a game
        val pick = assertIs<Screen.Systems>(state.screen.value).rows.indexOf(MainRow.PickAGame)
        assertTrue(pick >= 0)
        state.openContextMenu(pick)                                           // a touch-only long press: no title, no hints needed
        val menu = assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
        assertEquals(listOf(ContextKind.OPEN_TOOLS), menu.items.map { it.kind })
        assertEquals("NX Redux", menu.caption)
    }

    @Test fun nothing_hidden_keeps_todays_menus() = runTest {
        val state = hiddenTabsState()
        state.onConsoles(); state.onButton(NxButton.MENU)                     // a console row has no menu
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
        state.openTabMenu()                                                   // the long press: nothing to offer
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
    }

    @Test fun hiding_tools_never_locks_out_settings() = runTest {
        val state = hiddenTabsState(MenuCategory.TOOLS)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES), assertIs<Screen.Systems>(state.screen.value).tabs.map { it.category })
        state.openTabMenu()                                                   // a long press on the tab row
        assertEquals(listOf(ContextKind.OPEN_TOOLS), menuKinds(state))
        state.onButton(NxButton.A)
        val tools = assertIs<Screen.Systems>(state.screen.value).also { assertTrue(it.pushed) }
        val settingsRow = tools.rows.indexOfFirst { (it as? MainRow.Tool)?.row?.kind == ToolKind.SETTINGS }
        state.select(settingsRow); state.onButton(NxButton.A)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        state.onButton(NxButton.B)                                            // back to the pushed Tools, on Settings
        assertTrue(assertIs<Screen.Systems>(state.screen.value).pushed)
        assertEquals(settingsRow, state.selection.value.index)
        state.onButton(NxButton.B)
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).also { assertFalse(it.pushed) }.category)
    }

    @Test fun showing_tools_again_from_its_pushed_settings_lands_on_the_tab_underneath() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(MenuCategory.TOOLS, settings = settings)
        state.openHiddenTab(MenuCategory.TOOLS)
        val settingsRow = assertIs<Screen.Systems>(state.screen.value).rows.indexOfFirst { (it as? MainRow.Tool)?.row?.kind == ToolKind.SETTINGS }
        state.select(settingsRow); state.onButton(NxButton.A)
        state.openSettings(SettingsSection.MAIN_MENU)
        state.selectLayoutsRow(SettingsKind.TAB_SHOWN, MenuCategory.TOOLS); state.onButton(NxButton.A)
        assertTrue(settings.showToolsTab)
        state.onButton(NxButton.B); state.onButton(NxButton.B); state.onButton(NxButton.B)   // Layouts, the Settings menu, then the tab
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
        assertTrue(s.tabs.any { it.category == MenuCategory.TOOLS })
    }

    @Test fun a_pushed_tabs_items_keep_their_menu_without_the_hidden_tabs() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, src = sourceWithCollections())
        state.openHiddenTab(MenuCategory.COLLECTIONS)
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.RENAME_COLLECTION, ContextKind.DELETE_COLLECTION), menuKinds(state))
        state.onButton(NxButton.B)
        state.openTabMenu()                                                   // no long-press menu over a pushed tab
        assertNull(assertIs<Screen.Systems>(state.screen.value).menu)
    }

    @Test fun a_screen_lists_the_hidden_tabs_with_content_and_follows_a_rescan() = runTest {
        val src = sourceWithCollections()
        val state = hiddenTabsState(MenuCategory.COLLECTIONS, src = src)
        assertEquals(listOf(MenuCategory.COLLECTIONS), assertIs<Screen.Systems>(state.screen.value).hidden)
        state.openHiddenTab(MenuCategory.COLLECTIONS)
        assertEquals(emptyList(), state.pushedMenu().hidden)                  // none over a pushed tab
        state.onButton(NxButton.B)
        src.delete("Home/Collections/RPGs.txt"); src.delete("Home/Collections/Racing.txt")
        state.rescan(); advanceUntilIdle()
        assertEquals(emptyList(), assertIs<Screen.Systems>(state.screen.value).hidden)   // emptied: nothing left to open
    }

    @Test fun every_tab_hidden_leaves_home_and_offers_the_rest() = runTest {
        val state = hiddenTabsState(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS)
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME), s.tabs.map { it.category })
        assertEquals("NX Redux", mainMenuTitle(s))
        state.openTabMenu()
        assertEquals(listOf(ContextKind.OPEN_GAMES, ContextKind.OPEN_CONSOLES, ContextKind.OPEN_TOOLS), menuKinds(state))
    }

    @Test fun home_pressed_on_a_pushed_tab_lands_on_the_first_tab() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)
        state.openHiddenTab(MenuCategory.CONSOLES)
        state.goHome()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
    }

    /** The screen is the Games tab pushed over the menu: its one tab, titled Games, no hidden tabs offered. */
    private fun AppState.pushedGames(): Screen.Games = assertIs<Screen.Games>(screen.value).also {
        assertEquals(ListSource.AllGames, it.source)
        val bar = assertNotNull(it.tabBar)
        assertTrue(bar.pushed, "not pushed")
        assertEquals(listOf(MenuCategory.GAMES), bar.categories)
        assertEquals(emptyList(), bar.hidden)
    }

    @Test fun hiding_the_games_tab_takes_it_out_of_the_row_and_into_menu() = runTest {
        val state = hiddenTabsState(MenuCategory.GAMES, data = FakeUserData(recents = listOf(Recent(tetris))))
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.TOOLS), s.tabs.map { it.category })
        assertEquals(listOf(MenuCategory.GAMES), s.hidden)
        state.select(0); state.onButton(NxButton.MENU)                        // Continue: Pin, then Games
        assertEquals(listOf(ContextKind.PIN, ContextKind.OPEN_GAMES), menuKinds(state))
        assertEquals("Games", state.screen.value.contextMenu?.items?.last()?.label)
        state.onButton(NxButton.B)
        state.openTabMenu()                                                   // the long press on the tab row
        assertEquals(listOf(ContextKind.OPEN_GAMES), menuKinds(state))
    }

    @Test fun a_hidden_games_tab_opens_over_the_menu_and_b_returns() = runTest {
        val state = hiddenTabsState(MenuCategory.GAMES, data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(mario, "Mario"))))
        state.select(1)
        val under = assertIs<Screen.Systems>(state.screen.value).rows[1]
        choose(state, ContextKind.OPEN_GAMES)
        val pushed = state.pushedGames()
        assertNull(pushed.menu)
        assertEquals(0, state.selection.value.index)                          // a push opens on its first item
        assertEquals("Games", tabBarTitle(assertNotNull(pushed.tabBar)))      // the bottom row is the menu's title row
        assertTrue(pushed.entries.size > 2)
        state.select(1)
        for (b in listOf(NxButton.L1, NxButton.R1, NxButton.LEFT, NxButton.RIGHT)) { state.onButton(b); state.pushedGames() }
        state.swipeTab(1); state.pushedGames()                                // no tab to swipe to
        assertEquals(1, state.selection.value.index)
        val letter = { state.pushedGames().entries[state.selection.value.index].game.shownName.first().uppercaseChar() }
        val before = letter()
        state.onButton(NxButton.R2)                                           // L2 / R2 still jump by letter
        assertTrue(letter() > before, "R2 did not jump: still on $before")
        state.openHiddenTab(MenuCategory.CONSOLES)                            // over a pushed tab: nothing stacks (Consoles shows anyway)
        state.pushedGames()
        state.onButton(NxButton.MENU)                                         // the game's own menu, no hidden tabs
        assertTrue(menuKinds(state).isNotEmpty())
        assertTrue(menuKinds(state).none { it == ContextKind.OPEN_GAMES || it == ContextKind.OPEN_CONSOLES })
        state.onButton(NxButton.B)
        state.openTabMenu()                                                   // no long-press menu over a pushed tab
        assertNull(state.pushedGames().menu)
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(back.pushed)
        assertEquals(MenuCategory.HOME, back.category)
        assertEquals(under, back.rows[state.selection.value.index])           // the tab and row it was opened from
        assertEquals(listOf(MenuCategory.GAMES), back.hidden)
    }

    @Test fun a_game_launched_from_a_pushed_games_tab_ends_the_push() = runTest {
        val runner = RecordingRunner()
        val state = hiddenTabsState(MenuCategory.GAMES, runner = runner)
        state.openHiddenTab(MenuCategory.GAMES)
        state.select(state.pushedGames().entries.indexOfFirst { it.system.tag == "GB" })
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        val s = assertIs<Screen.Systems>(state.screen.value)                 // the tab underneath, in place
        assertFalse(s.pushed)
        assertEquals(MenuCategory.HOME, s.category)
    }

    @Test fun a_hidden_games_tab_opened_over_consoles_returns_to_its_row() = runTest {
        val state = hiddenTabsState(MenuCategory.GAMES)
        state.onConsoles(); state.select(2)
        state.openTabMenu()
        assertEquals(listOf(ContextKind.OPEN_GAMES), menuKinds(state))
        state.onButton(NxButton.A)
        state.pushedGames()
        state.onButton(NxButton.B)
        assertEquals(MenuCategory.CONSOLES, state.category())
        assertEquals(2, state.selection.value.index)
    }

    @Test fun a_hidden_tab_opened_over_the_games_tab_returns_to_its_game() = runTest {
        val state = hiddenTabsState(MenuCategory.CONSOLES)
        state.selectTab(1); state.select(2)
        val game = state.highlighted()
        assertEquals(listOf(MenuCategory.CONSOLES), state.gamesTab().tabBar?.hidden)
        state.onButton(NxButton.MENU)                                         // the game's items, then the hidden tab
        assertEquals(ContextKind.OPEN_CONSOLES, menuKinds(state).last())
        state.onButton(NxButton.B)
        state.openTabMenu()                                                   // the long press on the tab row: the hidden tab alone
        assertEquals(listOf(ContextKind.OPEN_CONSOLES), menuKinds(state))
        state.onButton(NxButton.A)
        assertEquals(MenuCategory.CONSOLES, state.pushedMenu().category)
        state.onButton(NxButton.B)
        assertEquals(1, state.gamesTab().tabBar?.index)
        assertEquals(game, state.highlighted())                               // the same game
    }

    @Test fun hiding_the_games_tab_while_it_shows_moves_to_the_next_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(settings = settings)
        state.selectTab(1); state.gamesTab()
        settings.showGamesTab = false
        state.onForeground(); advanceUntilIdle()                              // the rows rebuilt and swapped in
        assertEquals(MenuCategory.CONSOLES, state.category())                 // the next after Games, not Home
    }

    @Test fun hiding_the_remembered_games_tab_in_layouts_lands_on_the_next_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = hiddenTabsState(MenuCategory.TOOLS, settings = settings)
        state.selectTab(1); state.gamesTab()
        state.openTabMenu(); state.onButton(NxButton.A)                       // Tools pushed over the Games tab
        val settingsRow = state.pushedMenu().rows.indexOfFirst { (it as? MainRow.Tool)?.row?.kind == ToolKind.SETTINGS }
        state.select(settingsRow); state.onButton(NxButton.A)
        state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB)
        state.selectLayoutsRow(SettingsKind.TAB_SHOWN, MenuCategory.GAMES); state.onButton(NxButton.A)
        assertFalse(settings.showGamesTab)
        repeat(4) { if (state.screen.value !is Screen.Systems) state.onButton(NxButton.B) }
        assertEquals(MenuCategory.TOOLS, state.pushedMenu().category)         // back to the pushed Tools
        state.onButton(NxButton.B)                                            // the remembered tab, Games, is gone
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertFalse(s.pushed)
        assertEquals(MenuCategory.CONSOLES, s.category)
        assertEquals(listOf(MenuCategory.GAMES, MenuCategory.TOOLS), s.hidden)
    }

    // --- Home ---

    /** Game time answering the stats reads from [window] and [paths]; [gate] holds each window read until completed. */
    private class HomeGameTime(var window: WindowTotals = WindowTotals(0L, null), var paths: Set<String> = emptySet()) : GameTimeData by NoGameTime {
        var windowCalls = 0
        val windows = ArrayList<Pair<Long, Long>>()
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun window(sinceMs: Long, nowMs: Long): WindowTotals { windowCalls++; windows += sinceMs to nowMs; gate?.await(); return window }
        /** The Game Tracker page opened from a Home pin reads its list: empty, so the page loads without an error. */
        override suspend fun totals(): List<GameTotal> = emptyList()
        override suspend fun playedPaths(sinceMs: Long, nowMs: Long): Set<String> = paths
    }

    /** Home's body frames: a 960 × 344 landscape phone (the wide face: 3 games a row, 1–2 inline) and a 475 × 291 portrait one (the portrait type: 2 games a row). */
    private val LAND = HomeFrame(960f, 344f, false, 960f / 432f)
    private val PORT = HomeFrame(475f, 291f, true)
    /** A tall window without the pad (UNDER, one row of 3 tool tiles); the portrait type shows 8. */
    private val TALL = HomeFrame(360f, 423f, false)

    private val Screen.homeRows: List<MainRow> get() = assertIs<Screen.Systems>(this).also { assertEquals(MenuCategory.HOME, it.category) }.rows
    /** Home's stats strip as the screen shows it. */
    private val AppState.strip: HomeStrip get() = assertNotNull(homeView.value.strip)

    /** On Home: selects the first row matching [p]. */
    private fun AppState.selectHome(p: (MainRow) -> Boolean) {
        val at = screen.value.homeRows.indexOfFirst(p)
        assertTrue(at >= 0, "no such row in ${screen.value.homeRows}")
        select(at)
    }

    private fun total(path: String, name: String, ms: Long) = GameTotal(1, name, "GB", path, totalMs = ms, plays = 1, lastPlayedAt = 1L)

    @Test fun the_menu_opens_on_home_and_the_tabs_are_home_consoles_collections_tools() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), src = sourceWithCollections(), data = FakeUserData(recents = listOf(Recent(tetris))))
        state.load(); advanceUntilIdle()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS), s.tabs.map { it.category })
        assertEquals(MenuCategory.HOME, s.category)
        assertEquals("Tetris", assertIs<MainRow.Continue>(s.rows[0]).entry.game.shownName)
        assertEquals(0, state.selection.value.index)
        assertEquals(MenuStyle.GRID, state.currentStyle())   // Home's default
    }

    @Test fun a_on_continue_resumes_from_the_save_read_now_and_plays_without_one() = runTest {
        val runner = RecordingRunner()
        val resumable = HashMap(mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val data = FakeUserData(recents = listOf(Recent(tetris)), resumable = resumable)
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load(); advanceUntilIdle()
        assertIs<MainRow.Continue>(state.screen.value.homeRows[0])
        assertTrue(state.resumeInfo.value.canResume)                     // A Resume shows
        state.onButton(NxButton.A)
        assertEquals(9, runner.launched.single().resumeSlot)
        assertEquals("Tetris.gb", runner.launched.single().fileName)

        resumable.clear()                                                // the save is gone since the row was built
        state.select(0); state.onButton(NxButton.A)
        assertNull(runner.launched[1].resumeSlot)                        // plays: the row's slot is not used
        resumable[("GB" to "Tetris.gb")] = ResumeInfo(4)                 // a save made since
        state.select(0); state.onButton(NxButton.A)
        assertEquals(4, runner.launched[2].resumeSlot)
    }

    @Test fun a_pinned_game_on_home_resumes_its_save_or_plays() = runTest {
        val runner = RecordingRunner()
        val resumable = HashMap(mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))   // Tetris has a save, Mario none
        val data = FakeUserData(pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mario, "Mario")), resumable = resumable)
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()                     // landscape
        state.selectHome { it is MainRow.Pin && it.entry.game.path == tetris }; advanceUntilIdle()
        assertTrue(state.resumeInfo.value.canResume)
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(9, runner.launched.single().resumeSlot)             // resumed from its save
        state.onForeground(); advanceUntilIdle()                         // back from the game
        state.selectHome { it is MainRow.Pin && it.entry.game.path == mario }; advanceUntilIdle()
        assertFalse(state.resumeInfo.value.canResume)                    // no save: it plays
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals("Mario.gba", runner.launched[1].fileName)
        assertNull(runner.launched[1].resumeSlot)                        // played
        resumable[("GBA" to "Mario.gba")] = ResumeInfo(2)                // it saved while playing
        state.onForeground(); advanceUntilIdle()                         // back from the game: Mario is Continue, out of the row
        assertEquals(mario, assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.path)
        assertEquals(listOf(tetris), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.path })   // Tetris back
        state.select(0); advanceUntilIdle()
        assertTrue(state.resumeInfo.value.canResume)                     // its new save: it resumes
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(2, runner.launched[2].resumeSlot)
    }

    @Test fun menu_on_continue_offers_pin_and_pins_its_game() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris)))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.PIN), menuKinds(state))
        state.onButton(NxButton.A)
        assertEquals(listOf(tetris), data.pins.map { it.path })
        assertEquals(0, state.screen.value.homeRows.count { it is MainRow.Pin })   // Continue's game is the only pin: no pin row
        state.select(0); state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.UNPIN), menuKinds(state))       // a pinned game row's own menu
    }

    // No pins: the shelves follow Continue and the cards on the grid; RIGHT walks from Continue to them.
    @Test fun without_pins_the_shelves_follow_continue() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(tetris))), gameTime = HomeGameTime())
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertEquals(0, state.screen.value.homeRows.count { it is MainRow.Pin })   // Continue, no pins
        state.select(0)
        repeat(3) { if (state.homeFocus() !is MainRow.Shelf) state.onButton(NxButton.RIGHT) }   // past the cards
        assertIs<MainRow.Shelf>(state.homeFocus())
    }

    // The rows skip the Continue game; when Continue moves to another game, that one leaves the rows and the previous
    // one comes back on the rebuild. A focused pin still shown stays focused (the identity remap), and so does the
    // remembered one.
    @Test fun the_pinned_rows_skip_the_continue_game_and_follow_it() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mario, "Mario"), Shortcut(mk, "Mario Kart DS")))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        fun pinPaths() = state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.path }
        assertEquals(listOf(mario, mk), pinPaths())                                // Tetris is Continue
        state.selectHome { it is MainRow.Pin && it.entry.game.path == mk }
        data.recents = listOf(Recent(mario), Recent(tetris))                      // Mario played since
        state.onForeground(); advanceUntilIdle()
        assertEquals(mario, assertIs<MainRow.Continue>(state.screen.value.homeRows[0]).entry.game.path)
        assertEquals(listOf(tetris, mk), pinPaths())                               // Tetris is back, Mario skipped
        fun focused() = state.screen.value.homeRows[state.selection.value.index]
        assertEquals(mk, assertIs<MainRow.Pin>(focused()).entry.game.path)        // focus kept on Mario Kart
    }

    // Continue's game the only pin: the row disappears as with no pins; DOWN goes to the first shelf tile.
    @Test fun the_continue_game_as_the_only_pin_leaves_no_pinned_row() = runTest {
        val data = FakeUserData(recents = listOf(Recent(tetris)), pins = listOf(Shortcut(tetris, "Tetris")))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        assertEquals(0, state.screen.value.homeRows.count { it is MainRow.Pin })   // Continue, no pin row
        state.select(0)
        repeat(3) { if (state.homeFocus() !is MainRow.Shelf) state.onButton(NxButton.RIGHT) }   // past the cards
        assertIs<MainRow.Shelf>(state.homeFocus())
    }

    // Home left open past midnight: the next Home show or focus move on a new day recomputes the stats (a date compare);
    // moves on the same day do not. On the stand-in (wide) frame Tetris sits inline right of Continue, so the moves are
    // RIGHT / LEFT.
    @Test fun the_stats_recompute_when_home_is_used_on_a_new_day() = runTest {
        val day = 86_400_000L
        var clock = 100 * day + 15 * 3_600_000L                          // Saturday 15:00 (UTC)
        val gameTime = HomeGameTime()
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(mk)), pins = listOf(Shortcut(tetris, "Tetris"))), now = { clock }, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        assertEquals(1, gameTime.windowCalls)
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.LEFT); state.onButton(NxButton.RIGHT); advanceUntilIdle()   // Continue, Tetris
        assertEquals(1, gameTime.windowCalls)                            // the same day: nothing
        clock = 101 * day + 3_600_000L                                   // Sunday 01:00
        state.onButton(NxButton.LEFT); advanceUntilIdle()                // a focus move
        assertEquals(2, gameTime.windowCalls)
        assertEquals(90 * day, gameTime.windows.last().first)            // the same month (from 1 April 1970)
        state.onButton(NxButton.RIGHT); advanceUntilIdle()
        assertEquals(2, gameTime.windowCalls)
        clock = 120 * day + 3_600_000L                                   // 1 May 01:00: a new month
        state.onButton(NxButton.R1); state.onButton(NxButton.L1); advanceUntilIdle()   // Home shown again
        assertEquals(3, gameTime.windowCalls)
        assertEquals(120 * day, gameTime.windows.last().first)
    }

    @Test fun the_stats_card_follows_a_sign_in_made_in_a_tool_when_home_shows_again() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = MemorySettings(ContentRef("Home"))
        val gameTime = HomeGameTime()
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "GAME_TIME" }   // Game Tracker pinned on Home
        val state = AppState(AppDeps(settings, source, RecordingRunner(), NoopPicker(), FakeUserData(recents = listOf(Recent(tetris))),
            gameTime = gameTime, privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        assertNull(state.strip.achievements)   // signed out: "Sign in"
        val calls = gameTime.windowCalls
        state.selectHome { it is MainRow.PinnedTool }
        state.onButton(NxButton.A); advanceUntilIdle()                   // a tool (Game Tracker)
        assertIs<Screen.GameTime>(state.screen.value)
        settings.raToken = "tok"; settings.raUsername = "user"           // signed in meanwhile
        state.onButton(NxButton.B); advanceUntilIdle()                   // back to Home: the card refreshes
        assertEquals(calls + 1, gameTime.windowCalls)
        assertEquals("0", state.strip.achievements)
        state.onButton(NxButton.R1); state.onButton(NxButton.L1); advanceUntilIdle()   // no change: a tab switch does not recompute
        assertEquals(calls + 1, gameTime.windowCalls)
        state.selectHome { it is MainRow.PinnedTool }
        state.onButton(NxButton.A); advanceUntilIdle()
        settings.raToken = null                                          // signed out
        state.onButton(NxButton.B); advanceUntilIdle()
        assertNull(state.strip.achievements)   // signed out: "Sign in"
    }
    @Test fun a_on_pick_a_game_lands_on_consoles() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load(); advanceUntilIdle()
        assertEquals(listOf(MainRow.PickAGame), state.screen.value.homeRows.filterNot { it is MainRow.Shelf })   // nothing played, no pins
        state.onButton(NxButton.A)
        assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(state.screen.value).category)
    }

    @Test fun unpinning_the_focused_pin_moves_the_focus_to_the_next_item() = runTest {
        val data = FakeUserData(recents = listOf(Recent(mk)), pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mario, "Mario")))   // Continue: a game not pinned
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        state.selectHome { it is MainRow.Pin && it.entry.game.path == tetris }
        val at = state.selection.value.index
        choose(state, ContextKind.UNPIN)
        val rows = state.screen.value.homeRows
        assertEquals(at, state.selection.value.index)
        assertEquals(mario, assertIs<MainRow.Pin>(rows[at]).entry.game.path)   // the next pin, where the gone one was
        choose(state, ContextKind.UNPIN)                                 // the last pin: the rows go
        val after = state.screen.value.homeRows
        assertTrue(after.none { it is MainRow.Pin })
        assertEquals(minOf(at, after.lastIndex), state.selection.value.index)   // no pin left: the row now in its place
    }

    @Test fun the_main_menu_settings_page_has_style_rows_for_home_consoles_collections_and_tools() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = MenuStyles.decode("RECENT=CAROUSEL\nPINNED=GRID\nCONSOLES=GRID") }   // stored before Home
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        // No Pinned row; Home first. Home, Collections and Tools are unset (their defaults: Minimal, Minimal, and Grid).
        assertEquals(
            listOf("Home" to "Minimal", "Games" to "List", "Consoles" to "Grid", "Collections" to "Minimal", "Tools" to "Grid", "Game lists" to "List", "Title and hints" to "Show",
                "Game Switcher" to "Full screen", "Extra info" to "Show", "Game info" to "Achievements", "Reset to defaults" to null),
            state.layoutsRows().map { it.label to it.secondary },
        )
        // Every group's rows, in Layouts' order.
        val groups = listOf(SettingsSection.LAYOUT_HOME, SettingsSection.LAYOUT_GAMES_TAB, SettingsSection.LAYOUT_CONSOLES, SettingsSection.LAYOUT_COLLECTIONS, SettingsSection.LAYOUT_TOOLS,
            SettingsSection.LAYOUT_GAME_LISTS, SettingsSection.LAYOUT_TITLE_HINTS, SettingsSection.LAYOUT_SWITCHER)
        val rows = groups.flatMap { g -> state.openLayoutsPage(g) }
        assertEquals(listOf("Visible", "New shelf", "Not started shelf", "Most played shelf", "Stats", "Layout", "Visible", "Visible", "Layout", "Visible", "Layout", "Visible", "Layout", "App icons", "List art", "Layout options", "Details panel", "Layout", "Page title", "Button hints", "Layout"), rows.map { it.label })
        val styles = rows.filter { it.kind == SettingsKind.MENU_STYLE }
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS), styles.map { it.category })
        assertTrue(styles.all { it.enabled })
        assertEquals(1, rows.count { it.kind == SettingsKind.GAME_LIST_STYLE })
        assertEquals(listOf("Show", "Show", "Show", "Show", "Show", "Minimal", "Show", "Show", "Grid", "Show", "Minimal", "Show", "Grid", "Minimal", "Screenshot", "Show", "Show", "List", "Show", "Show", "Full screen"), rows.map { it.secondary })
    }

    @Test fun the_games_tabs_layouts_page_has_only_visible() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf(SettingsKind.TAB_SHOWN to "Visible"), page.rows.map { it.kind to it.label })
        assertEquals("Its layout follows Layouts \u2192 Game lists.", page.banner)
        state.selectLayoutsRow(SettingsKind.TAB_SHOWN, MenuCategory.GAMES); state.onButton(NxButton.A)
        assertFalse(settings.showGamesTab)
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows.single().secondary)
        state.openLayoutsPage(SettingsSection.MAIN_MENU)
        assertEquals("Hidden", assertIs<Screen.Settings>(state.screen.value).rows.first { it.kind == SettingsKind.LAYOUT_GAMES_TAB }.secondary)
    }

    @Test fun layouts_reset_shows_the_games_tab_again() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { showGamesTab = false }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.lastIndex); state.onButton(NxButton.A); state.onButton(NxButton.A)
        assertTrue(settings.showGamesTab)
    }

    @Test fun theGamesTabsLayoutsPageHasOnlyVisibleAndTheTabShowsByDefault() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = emptyMap() }
        val state = state(settings)
        state.load()
        assertTrue(settings.showGamesTab)   // this fake stores it (its override), starting shown
        assertEquals(state.openLayoutsPage(SettingsSection.LAYOUT_GAME_LISTS).let { assertIs<Screen.Settings>(state.screen.value).shot },
            state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB).let { assertIs<Screen.Settings>(state.screen.value).shot })   // the game lists' picture
        assertEquals(listOf("Visible"), state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB).map { it.label })
        assertEquals(MenuCategory.GAMES, SettingsSection.LAYOUT_GAMES_TAB.tab)
        state.selectLayoutsRow(SettingsKind.TAB_SHOWN, MenuCategory.GAMES); state.onButton(NxButton.A)
        assertFalse(settings.showGamesTab)
        assertEquals(listOf("Visible"), assertIs<Screen.Settings>(state.screen.value).rows.map { it.label })
        assertNull(assertIs<Screen.Settings>(state.screen.value).shot)   // hidden: no picture
        assertTrue(settings.menuStyles.isEmpty())
    }

    @Test fun layouts_page_defaults_to_carousel_tools_grid_and_cycles_four_main_menu_styles() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = emptyMap() }
        val state = state(settings)
        state.load()
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(listOf("Visible", "New shelf", "Not started shelf", "Most played shelf", "Stats", "Layout"), state.openLayoutsPage(SettingsSection.LAYOUT_HOME).map { it.label })
        assertEquals(listOf("Visible", "Layout", "Orientation", "Background"), state.openLayoutsPage(SettingsSection.LAYOUT_CONSOLES).map { it.label })
        assertEquals(listOf("Visible", "Layout"), state.openLayoutsPage(SettingsSection.LAYOUT_COLLECTIONS).map { it.label })
        assertEquals(listOf("Visible", "Layout", "App icons"), state.openLayoutsPage(SettingsSection.LAYOUT_TOOLS).map { it.label })
        assertEquals(listOf("List art", "Layout options", "Details panel", "Layout"), state.openLayoutsPage(SettingsSection.LAYOUT_GAME_LISTS).map { it.label })
        // Layouts' group rows carry each layout: Tools' own default is Grid, Home's and Collections' Minimal; the fixture's game list is List.
        assertEquals(listOf("Minimal", "List", "Carousel", "Minimal", "Grid"), state.openLayoutsPage(SettingsSection.MAIN_MENU).take(5).map { it.secondary })
        state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.CONSOLES); state.padStep(NxButton.RIGHT)   // Consoles: Carousel to Minimal, no Backdrop
        assertEquals(MenuStyle.MINIMAL, settings.menuStyles[MenuCategory.CONSOLES])
        state.padStep(NxButton.RIGHT)                                    // and Minimal wraps to List
        assertEquals(MenuStyle.LIST, settings.menuStyles[MenuCategory.CONSOLES])
        state.padStep(NxButton.LEFT)
        state.padStep(NxButton.LEFT)
        assertEquals(MenuStyle.CAROUSEL, settings.menuStyles[MenuCategory.CONSOLES])
        state.selectLayoutsRow(SettingsKind.GAME_LIST_STYLE)             // Game lists: all five
        val seen = List(5) { state.padStep(NxButton.RIGHT); rows().first { it.kind == SettingsKind.GAME_LIST_STYLE }.secondary }
        assertEquals(listOf("Grid", "Carousel", "Minimal", "List", "Grid"), seen)
    }

    @Test fun layouts_page_shows_an_orientation_row_under_carousel_and_backdrop_only() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
            gameListStyle = MenuStyle.BACKDROP
        }
        val state = state(settings)
        state.load()
        val home = state.openLayoutsPage(SettingsSection.LAYOUT_HOME)
        assertEquals(
            listOf(SettingsKind.TAB_SHOWN, SettingsKind.SHELF_SHOWN, SettingsKind.SHELF_SHOWN, SettingsKind.SHELF_SHOWN, SettingsKind.HOME_STATS, SettingsKind.MENU_STYLE),
            home.map { it.kind },
        )
        val consoles = state.openLayoutsPage(SettingsSection.LAYOUT_CONSOLES)
        assertEquals(listOf(SettingsKind.TAB_SHOWN, SettingsKind.MENU_STYLE, SettingsKind.MENU_ORIENTATION, SettingsKind.CONTROLLER_ART), consoles.map { it.kind })
        assertEquals(listOf("Visible", "Layout", "Orientation", "Background"), consoles.map { it.label })
        assertEquals(MenuCategory.CONSOLES, consoles[0].category)
        for (g in listOf(SettingsSection.LAYOUT_COLLECTIONS, SettingsSection.LAYOUT_TOOLS)) {
            val rows = state.openLayoutsPage(g)
            val tools = if (g == SettingsSection.LAYOUT_TOOLS) listOf(SettingsKind.APP_ICONS) else emptyList()   // Tools ends with App icons
            assertEquals(listOf(SettingsKind.TAB_SHOWN, SettingsKind.MENU_STYLE) + tools, rows.map { it.kind }, "$g")
            assertEquals(listOf("Visible", "Layout") + tools.map { "App icons" }, rows.map { it.label })
        }
        val games = state.openLayoutsPage(SettingsSection.LAYOUT_GAME_LISTS)
        assertEquals(
            listOf(SettingsKind.LAYOUT_OPTIONS, SettingsKind.ACHIEVEMENTS_PANEL, SettingsKind.GAME_LIST_STYLE, SettingsKind.GAME_LIST_ORIENTATION, SettingsKind.CAROUSEL_ART, SettingsKind.GAME_LIST_BACKDROP),
            games.map { it.kind },
        )
        assertEquals(listOf("Layout options", "Details panel", "Layout", "Orientation", "Art type", "Backdrop"), games.map { it.label })
        assertEquals(listOf("Horizontal", "Horizontal"), (consoles + games).filter { it.label == "Orientation" }.map { it.secondary })   // the default
    }

    @Test fun layouts_page_ends_with_extra_info_page_title_button_hints_then_reset() = runTest {
        val state = state(MemorySettings(ContentRef("Home")).apply { menuButtonHints = true })
        state.load()
        val rows = state.openLayoutsPage(SettingsSection.MAIN_MENU)
        assertEquals(SettingsKind.RESET_DEFAULTS, rows.last().kind)
        assertEquals(listOf(SettingsKind.LAYOUT_SWITCHER, SettingsKind.EXTRA_INFO, SettingsKind.GAME_INFO), rows.dropLast(1).takeLast(3).map { it.kind })
        assertTrue(settingsNxRow(rows.single { it.kind == SettingsKind.EXTRA_INFO }).cycleable)
        // The title and hints' page and the Game Switcher's: their value rows all cycle.
        val chrome = state.openLayoutsPage(SettingsSection.LAYOUT_TITLE_HINTS)
        assertEquals(listOf(SettingsKind.PAGE_TITLE, SettingsKind.BUTTON_HINTS), chrome.map { it.kind })
        val switcher = state.openLayoutsPage(SettingsSection.LAYOUT_SWITCHER)
        assertEquals(listOf(SettingsKind.SWITCHER_LAYOUT), switcher.map { it.kind })
        assertTrue((chrome + switcher).all { settingsNxRow(it).cycleable })
        val consoles = state.openLayoutsPage(SettingsSection.LAYOUT_CONSOLES)
        val controller = consoles.single { it.kind == SettingsKind.CONTROLLER_ART }
        assertEquals(SettingsRow(SettingsKind.CONTROLLER_ART, "Background", "Controller", category = MenuCategory.CONSOLES), controller)
        assertEquals(consoles.indexOfFirst { it.kind == SettingsKind.MENU_STYLE && it.category == MenuCategory.CONSOLES } + 1, consoles.indexOf(controller))   // List: no orientation row between
    }

    // The Consoles background row shows while the Consoles tab is shown and its layout is List or Carousel (not Grid).
    @Test fun the_consoles_background_row_shows_under_a_list_or_carousel_consoles_layout() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        for (style in MenuStyles.MAIN_MENU_STYLES) for (shown in listOf(true, false)) {
            settings.menuStyles = LIST_TABS + (MenuCategory.CONSOLES to style)
            settings.setTabShown(MenuCategory.CONSOLES, shown)
            state.openSettings(SettingsSection.LAYOUT_CONSOLES)
            assertEquals(shown && style != MenuStyle.GRID && style != MenuStyle.MINIMAL, state.layoutsRows().any { it.kind == SettingsKind.CONTROLLER_ART }, "$style shown=$shown")
        }
    }

    @Test fun the_accent_row_is_a_value_row_on_appearance_and_not_on_layouts() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        val accent = assertIs<Screen.Settings>(state.screen.value).rows.first { it.kind == SettingsKind.ACCENT }
        assertEquals(true, settingsNxRow(accent).cycleable)
        state.openSettings(SettingsSection.MAIN_MENU)
        assertTrue(assertIs<Screen.Settings>(state.screen.value).rows.none { it.kind == SettingsKind.ACCENT })   // not on Layouts
    }

    @Test fun accent_row_cycles_through_the_presets_and_keeps_the_selection() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val i = rows().indexOfFirst { it.kind == SettingsKind.ACCENT }
        state.select(i)
        val seen = mutableListOf<String?>()
        repeat(AccentPreset.entries.size) {
            seen += rows()[i].secondary
            state.padStep(NxButton.RIGHT)
        }
        assertEquals(listOf<String?>("White", "Red", "Orange", "Amber", "Lime", "Teal", "Sky", "Violet", "Pink"), seen)
        assertEquals(AccentPreset.WHITE, settings.accent)   // wrapped round
        assertEquals(i, state.selection.value.index)
        state.padStep(NxButton.LEFT)
        assertEquals(AccentPreset.PINK, settings.accent)
        assertEquals("Pink", rows()[i].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(AccentPreset.WHITE, settings.accent)
        state.padStep(NxButton.RIGHT)                                         // its swatches: A then RIGHT steps, no picker
        assertNull(state.chooser.value)
        assertEquals(AccentPreset.RED, settings.accent)
    }

    @Test fun secondary_accent_row_cycles_auto_then_the_presets_and_keeps_the_selection() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        assertEquals(SecondaryAccent.Auto, settings.secondaryAccent)   // a fresh store
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val i = rows().indexOfFirst { it.kind == SettingsKind.SECONDARY_ACCENT }
        assertEquals(rows().indexOfFirst { it.kind == SettingsKind.ACCENT } + 1, i)   // directly under Accent
        assertEquals(true, settingsNxRow(rows()[i]).cycleable)
        state.select(i)
        val seen = mutableListOf<String?>()
        repeat(SecondaryAccent.entries.size) {
            seen += rows()[i].secondary
            state.padStep(NxButton.RIGHT)
        }
        assertEquals(listOf<String?>("Auto", "Teal", "Red", "Rust", "Bronze", "Moss", "Navy", "Plum", "Wine", "Graphite"), seen)
        assertEquals(SecondaryAccent.Auto, settings.secondaryAccent)   // wrapped round
        assertEquals(i, state.selection.value.index)
        settings.secondaryAccent = SecondaryAccent.Auto
        state.padStep(NxButton.LEFT)
        assertEquals(SecondaryAccent.Preset(SecondaryPreset.GRAPHITE), settings.secondaryAccent)   // Auto <- Graphite
        assertEquals("Graphite", rows()[i].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(SecondaryAccent.Auto, settings.secondaryAccent)                        // Graphite -> Auto
        state.padStep(NxButton.RIGHT)
        assertEquals(SecondaryAccent.Preset(SecondaryPreset.TEAL), settings.secondaryAccent)
    }

    /** The rows of the Layouts page shown now: Layouts itself or one of its groups (the page must be open). */
    private fun AppState.layoutsRows(): List<SettingsRow> =
        assertIs<Screen.Settings>(screen.value).also {
            assertTrue(it.section == SettingsSection.MAIN_MENU || it.section.layoutGroup, "not a Layouts page: ${it.section}")
        }.rows

    /**
     * The Layouts page holding [kind]'s row: a tab's group for a tab's rows (of [category]; Consoles background:
     * Consoles), Home's for the shelves and Home stats, the game lists', the title and hints', the Game Switcher's;
     * else Layouts itself (its group rows, Extra info, Reset to defaults).
     */
    private fun layoutsPageOf(kind: SettingsKind, category: MenuCategory? = null): SettingsSection = when (kind) {
        SettingsKind.TAB_SHOWN, SettingsKind.MENU_STYLE, SettingsKind.MENU_ORIENTATION, SettingsKind.CONTROLLER_ART -> {
            val c = category ?: if (kind == SettingsKind.CONTROLLER_ART) MenuCategory.CONSOLES else error("$kind needs its tab")
            SettingsSection.entries.first { it.tab == c }
        }
        SettingsKind.SHELF_SHOWN, SettingsKind.HOME_STATS -> SettingsSection.LAYOUT_HOME
        SettingsKind.GAME_LIST_STYLE, SettingsKind.GAME_LIST_ORIENTATION, SettingsKind.GAME_LIST_VERTICAL_ALIGNMENT, SettingsKind.LIST_ART,
        SettingsKind.CAROUSEL_ART, SettingsKind.GAME_LIST_BACKDROP, SettingsKind.LAYOUT_OPTIONS, SettingsKind.ACHIEVEMENTS_PANEL -> SettingsSection.LAYOUT_GAME_LISTS
        SettingsKind.PAGE_TITLE, SettingsKind.BUTTON_HINTS, SettingsKind.HINT_SHOWN -> SettingsSection.LAYOUT_TITLE_HINTS
        SettingsKind.SWITCHER_LAYOUT -> SettingsSection.LAYOUT_SWITCHER
        else -> SettingsSection.MAIN_MENU
    }

    /** Opens Layouts' [section] page (Layouts or one of its groups) afresh and returns its rows. */
    private fun AppState.openLayoutsPage(section: SettingsSection): List<SettingsRow> {
        openSettings(section)
        return layoutsRows()
    }

    /**
     * Goes to Layouts' [section] page (Layouts or one of its groups) as a user does: from another group B back to
     * Layouts, then A on the group's row. A Layouts page must be open. Returns the page's rows.
     */
    private fun AppState.goToLayoutsPage(section: SettingsSection): List<SettingsRow> {
        fun here() = assertIs<Screen.Settings>(screen.value).section
        if (here() == section) return layoutsRows()
        if (here().layoutGroup) onButton(NxButton.B)
        assertEquals(SettingsSection.MAIN_MENU, here())
        if (section != SettingsSection.MAIN_MENU) {
            val i = layoutsRows().indexOfFirst { it.kind == section.opener }
            assertTrue(i >= 0, "no ${section.opener} row")
            select(i); onButton(NxButton.A)
            assertEquals(section, here())
        }
        return layoutsRows()
    }

    /** Highlights Layouts' [kind] row (of [category], for a tab's rows), going to the page holding it, and returns its index there. */
    private fun AppState.selectLayoutsRow(kind: SettingsKind, category: MenuCategory? = null): Int {
        goToLayoutsPage(layoutsPageOf(kind, category))
        val i = layoutsRows().indexOfFirst { it.kind == kind && (category == null || it.category == category) }
        assertTrue(i >= 0, "no $kind $category row")
        select(i)
        return i
    }

    /** A loaded state over [src] (the default library: Home, Consoles, Tools) with Layouts hiding [hidden]. */
    private fun TestScope.hiddenTabsState(
        vararg hidden: MenuCategory, settings: MemorySettings = MemorySettings(ContentRef("Home")),
        src: RomsSource = source, data: UserDataStore = NoUserData, runner: RecordingRunner = RecordingRunner(),
    ): AppState {
        for (c in hidden) settings.setTabShown(c, false)
        return state(settings, src = src, data = data, runner = runner).also { it.load(); advanceUntilIdle() }
    }

    /** Sets Layouts → [c] tab to Show ([shown]) or Hide. */
    private fun MemorySettings.setTabShown(c: MenuCategory, shown: Boolean) {
        when (c) {
            MenuCategory.HOME -> showHomeTab = shown
            MenuCategory.GAMES -> showGamesTab = shown
            MenuCategory.CONSOLES -> showConsolesTab = shown
            MenuCategory.COLLECTIONS -> showCollectionsTab = shown
            MenuCategory.TOOLS -> showToolsTab = shown
            MenuCategory.APPS -> Unit   // Kids Mode's: no Layouts setting
        }
    }

    /** A settings store as a fresh install has it: nothing stored, so every getter gives its named default. */
    private fun freshSettings() = MemorySettings(ContentRef("Home")).apply {
        menuStyles = emptyMap(); gameListStyle = MenuStyles.DEFAULT_GAME_LIST_STYLE
    }

    /** Every Appearance and Layouts option moved off its default. */
    private fun MemorySettings.changeEveryAppearanceOption() {
        padSkin = false; padTheme = PadTheme.NX_EMBER; accent = AccentPreset.RED; secondaryAccent = SecondaryAccent.Auto
        menuStyles = mapOf(MenuCategory.CONSOLES to MenuStyle.LIST, MenuCategory.COLLECTIONS to MenuStyle.GRID, MenuCategory.TOOLS to MenuStyle.CAROUSEL)
        menuOrientations = mapOf(MenuCategory.CONSOLES to MenuOrientation.VERTICAL, MenuCategory.COLLECTIONS to MenuOrientation.VERTICAL, MenuCategory.TOOLS to MenuOrientation.VERTICAL)
        gameListStyle = MenuStyle.GRID; gameListOrientation = MenuOrientation.VERTICAL
        gameListVerticalAlignment = VerticalListAlignment.RIGHT
        consoleArt = ConsoleArt.NONE; gameListArt = GameListArt.WHEEL; carouselArt = CarouselArt.BOX2D; gameListBackdrop = false
        showHomeTab = false; showConsolesTab = false; showCollectionsTab = false; showToolsTab = false
        menuPageTitle = false; menuButtonHints = true; menuExtraInfo = false; menuHomeStats = false
    }

    private fun assertAppearanceAtDefaults(settings: AppSettings) {
        assertEquals(true, settings.padSkin)
        assertEquals(PadTheme.NX_CARBON, settings.padTheme)
        assertEquals(AccentPreset.WHITE, settings.accent)
        assertEquals(SecondaryAccent.Auto, settings.secondaryAccent)
    }

    private fun assertLayoutsAtDefaults(settings: AppSettings) {
        assertEquals(MenuStyle.MINIMAL, MenuStyles.styleOf(settings.menuStyles, MenuCategory.HOME))
        assertEquals(MenuStyle.CAROUSEL, MenuStyles.styleOf(settings.menuStyles, MenuCategory.CONSOLES))
        assertEquals(MenuStyle.MINIMAL, MenuStyles.styleOf(settings.menuStyles, MenuCategory.COLLECTIONS))
        assertEquals(MenuStyle.GRID, MenuStyles.styleOf(settings.menuStyles, MenuCategory.TOOLS))
        for (c in listOf(MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS))
            assertEquals(MenuOrientation.HORIZONTAL, MenuStyles.orientationOf(settings.menuOrientations, c), c.name)
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals(MenuOrientation.HORIZONTAL, settings.gameListOrientation)
        assertEquals(VerticalListAlignment.LEFT, settings.gameListVerticalAlignment)
        assertEquals(ConsoleArt.CONTROLLER, settings.consoleArt)
        assertEquals(GameListArt.SCREENSHOT, settings.gameListArt)
        assertEquals(CarouselArt.BOX3D, settings.carouselArt)
        assertTrue(settings.gameListBackdrop)
        assertEquals(listOf(true, true, true, true), listOf(settings.showHomeTab, settings.showConsolesTab, settings.showCollectionsTab, settings.showToolsTab))
        assertEquals(true, settings.menuPageTitle)
        assertEquals(true, settings.menuButtonHints)
        assertEquals(true, settings.menuExtraInfo)
        assertEquals(true, settings.menuHomeStats)
    }

    @Test fun a_fresh_install_shows_every_appearance_and_layouts_default() = runTest {
        val settings = freshSettings()
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        assertEquals(listOf("On", "NX Carbon", "White"), assertIs<Screen.Settings>(state.screen.value).rows.take(3).map { it.secondary })
        fun page(section: SettingsSection) = state.openLayoutsPage(section).map { it.label to it.secondary }
        assertEquals(
            listOf(
                "Home" to "Minimal", "Games" to "Backdrop", "Consoles" to "Carousel", "Collections" to "Minimal", "Tools" to "Grid", "Game lists" to "Backdrop", "Title and hints" to "Show",
                "Game Switcher" to "Full screen", "Extra info" to "Show", "Game info" to "Achievements", "Reset to defaults" to null,
            ),
            page(SettingsSection.MAIN_MENU),
        )
        assertEquals(
            listOf("Visible" to "Show", "New shelf" to "Show", "Not started shelf" to "Show", "Most played shelf" to "Show", "Stats" to "Show", "Layout" to "Minimal"),
            page(SettingsSection.LAYOUT_HOME),
        )
        assertEquals(listOf("Visible" to "Show", "Layout" to "Carousel", "Orientation" to "Horizontal", "Background" to "Controller"), page(SettingsSection.LAYOUT_CONSOLES))
        assertEquals(
            listOf("Visible" to "Show", "Layout" to "Minimal"),
            page(SettingsSection.LAYOUT_COLLECTIONS),
        )
        assertEquals(listOf("Visible" to "Show", "Layout" to "Grid", "App icons" to "Minimal"), page(SettingsSection.LAYOUT_TOOLS))
        assertEquals(
            listOf("Layout options" to "Show", "Details panel" to "Show", "Layout" to "Carousel", "Orientation" to "Horizontal", "Art type" to "3D box art", "Backdrop" to "On"),
            page(SettingsSection.LAYOUT_GAME_LISTS),
        )
        assertEquals(
            listOf("Page title" to "Show", "Button hints" to "Show"),
            page(SettingsSection.LAYOUT_TITLE_HINTS),
        )
        assertEquals(listOf("Layout" to "Full screen"), page(SettingsSection.LAYOUT_SWITCHER))
        assertLayoutsAtDefaults(settings)
    }

    @Test fun appearance_and_layouts_end_with_reset_to_defaults() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        for (section in listOf(SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU)) {
            state.openSettings(section)
            val rows = assertIs<Screen.Settings>(state.screen.value).rows
            assertEquals(SettingsKind.RESET_DEFAULTS, rows.last().kind, section.name)
            assertEquals("Reset to defaults", rows.last().label, section.name)
            assertEquals(1, rows.count { it.kind == SettingsKind.RESET_DEFAULTS }, section.name)
            assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Select")), settingsHints(rows, rows.lastIndex))
        }
    }

    // Layouts is its own category, so Appearance's reset leaves it (NX Redux's neither recurses).
    @Test fun appearance_reset_puts_only_the_appearance_options_back() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { changeEveryAppearanceOption() }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        val reset = assertIs<Screen.Settings>(state.screen.value).rows.lastIndex
        state.select(reset); state.onButton(NxButton.A)
        assertTrue(assertIs<Screen.Settings>(state.screen.value).confirmReset)   // asks first
        state.onButton(NxButton.A)
        assertAppearanceAtDefaults(settings)
        assertEquals(MenuStyle.GRID, settings.gameListStyle)                // Layouts' options stay
        assertEquals(ConsoleArt.NONE, settings.consoleArt)
        assertEquals(false, settings.menuPageTitle)
        assertEquals(true, settings.menuButtonHints)
        assertEquals(false, settings.menuExtraInfo)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.APPEARANCE, page.section); assertFalse(page.confirmReset)   // the question gone, no page change
        assertEquals(listOf("On", "NX Carbon", "White"), page.rows.take(3).map { it.secondary })   // the rows re-read
        assertEquals(ListSelection(page.rows.lastIndex, page.rows.size), state.selection.value)   // still on the reset row (Pad theme back above it)
    }

    @Test fun layouts_reset_puts_only_the_layouts_options_back() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { changeEveryAppearanceOption() }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.lastIndex); state.onButton(NxButton.A); state.onButton(NxButton.A)   // asks, then Reset
        assertLayoutsAtDefaults(settings)                     // Page title and Button hints too
        assertEquals(PadTheme.NX_EMBER, settings.padTheme)       // Appearance's own options stay
        assertEquals(AccentPreset.RED, settings.accent)
        assertEquals(SecondaryAccent.Auto, settings.secondaryAccent)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.MAIN_MENU, page.section)
        // The orientation rows the defaults bring push the reset row down: the highlight follows it.
        assertEquals(SettingsKind.RESET_DEFAULTS, page.rows[state.selection.value.index].kind)
        assertEquals(ListSelection(page.rows.lastIndex, page.rows.size), state.selection.value)
    }

    // Controls is a category of its own right after Layouts.
    @Test fun controls_is_a_category_after_layouts_with_pad_vibration_and_reset() = runTest {
        val settings = freshSettings()
        val state = state(settings)
        state.load()
        state.openSettingsMenu()
        val sections = assertIs<Screen.SettingsMenu>(state.screen.value).sections
        assertEquals(sections.indexOf(SettingsSection.MAIN_MENU) + 1, sections.indexOf(SettingsSection.CONTROLS))
        state.openSettings(SettingsSection.CONTROLS)
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.PAD_VIBRATION, "Pad vibration", "Light"),
                SettingsRow(SettingsKind.GAME_RUMBLE, "Game rumble", "Medium"),
                SettingsRow(SettingsKind.SHORTCUTS, "Shortcuts"),
                SettingsRow(SettingsKind.SYSTEM_BUTTONS, "System buttons"),
                SettingsRow(SettingsKind.RESET_DEFAULTS, "Reset to defaults"),
            ),
            assertIs<Screen.Settings>(state.screen.value).rows,
        )
        assertEquals(PadVibration.LIGHT, settings.padVibration)
        assertEquals(GameRumble.MEDIUM, settings.gameRumble)
        assertTrue(settingsNxRow(assertIs<Screen.Settings>(state.screen.value).rows[0]).cycleable)
        assertTrue(settingsNxRow(assertIs<Screen.Settings>(state.screen.value).rows[1]).cycleable)
    }

    /** A [SkinEditorLauncher] that records what it was asked to open. */
    private class RecordingSkinEditor : SkinEditorLauncher {
        val opened = mutableListOf<Pair<SkinEditRequest, String>>()
        override fun open(request: SkinEditRequest, title: String) { opened += request to title }
    }

    /** The Button layout page, its Console row cycled to [name]. */
    private fun AppState.buttonLayoutOn(name: String) {
        openSettings(SettingsSection.BUTTON_LAYOUT)
        select(0)
        var guard = 0
        while (assertIs<Screen.Settings>(screen.value).rows[0].secondary != name) { padStep(NxButton.RIGHT); check(++guard < 200) { "no $name" } }
    }

    // Appearance → Button layout opens its page: Console, Portrait, Landscape, Reset console; B goes back to the row.
    @Test fun appearance_button_layout_row_opens_its_page() = runTest {
        val settings = freshSettings()
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(SettingsRow(SettingsKind.BUTTON_LAYOUT, "Button layout", "Default"), rows[5])
        assertEquals(SettingsKind.RESET_DEFAULTS, rows.last().kind)
        state.select(5)
        state.onButton(NxButton.A)
        assertEquals(SettingsSection.BUTTON_LAYOUT, assertIs<Screen.Settings>(state.screen.value).section)
        state.buttonLayoutOn("Game Boy Advance")
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.BUTTON_LAYOUT_CONSOLE, "Console", "Game Boy Advance"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Portrait", landscape = false),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Landscape", landscape = true),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_RESET, "Reset console"),
            ),
            assertIs<Screen.Settings>(state.screen.value).rows,
        )
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.APPEARANCE, back.section)
        assertEquals(SettingsKind.BUTTON_LAYOUT, back.rows[state.selection.value.index].kind)
    }

    // Auto-rotate off: only the window's own orientation is offered (the other's editor would get no rotation); switching
    // it back on brings both again once the page re-reads it.
    @Test fun button_layout_offers_only_the_current_orientation_while_rotation_is_locked() = runTest {
        var rotates = false
        var window = 1280 to 960
        val state = state(freshSettings(), screenRotates = { rotates }, windowPx = { window })
        state.load()
        state.buttonLayoutOn("Game Boy Advance")
        fun orientations() = assertIs<Screen.Settings>(state.screen.value).rows.filter { it.kind == SettingsKind.BUTTON_LAYOUT_ORIENTATION }
        assertEquals(listOf(SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Landscape", landscape = true)), orientations())
        window = 960 to 1280
        state.onRotationChanged()
        assertEquals(listOf(SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Portrait", landscape = false)), orientations())
        rotates = true
        state.onForeground()
        assertEquals(listOf(false, true), orientations().map { it.landscape })
    }

    @Test fun button_layout_orientations_follow_the_rotation_setting() {
        assertEquals(listOf(false, true), buttonLayoutOrientations(screenRotates = true, windowPx = 1280 to 960))
        assertEquals(listOf(true), buttonLayoutOrientations(screenRotates = false, windowPx = 1280 to 960))
        assertEquals(listOf(false), buttonLayoutOrientations(screenRotates = false, windowPx = 960 to 1280))
        assertEquals(listOf(false, true), buttonLayoutOrientations(screenRotates = false, windowPx = null))
    }

    // Every console, by name; the Wii adds its Controller row, which cycles Classic, Nunchuk, Sideways, Upright.
    @Test fun button_layout_console_cycles_every_console_and_the_wii_picks_its_controller() = runTest {
        val editor = RecordingSkinEditor()
        val state = state(freshSettings(), skinEditor = editor)
        state.load()
        state.openSettings(SettingsSection.BUTTON_LAYOUT)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val seen = mutableListOf<String>()
        state.select(0)
        repeat(CoreRegistry.consoles.size) { seen += rows()[0].secondary!!; state.padStep(NxButton.RIGHT) }
        assertEquals(CoreRegistry.consoles.map { it.displayName }.sortedBy { it.lowercase() }, seen)
        assertEquals(seen.first(), rows()[0].secondary)   // wraps
        state.buttonLayoutOn("Nintendo Wii")
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.BUTTON_LAYOUT_CONSOLE, "Console", "Nintendo Wii"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_WII_PAD, "Controller", "Classic"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Portrait", landscape = false),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Landscape", landscape = true),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_RESET, "Reset console"),
            ),
            rows(),
        )
        state.select(1)
        val pads = mutableListOf<String>()
        repeat(5) { pads += rows()[1].secondary!!; state.padStep(NxButton.RIGHT) }
        assertEquals(listOf("Classic", "Nunchuk", "Sideways", "Upright", "Classic"), pads)
        assertEquals("Nunchuk", rows()[1].secondary)                     // five steps: round once, then Nunchuk
        state.select(3)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("wii", true, WiiPad.NUNCHUK) to "Nintendo Wii · Nunchuk", editor.opened.single())
    }

    // The 3DS's Controller row: Regular (what most games resolve to) or New, carried in the request.
    @Test fun the_3ds_picks_regular_or_new_controls() = runTest {
        val editor = RecordingSkinEditor()
        val state = state(freshSettings(), skinEditor = editor)
        state.load()
        state.buttonLayoutOn("Nintendo 3DS")
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.BUTTON_LAYOUT_CONSOLE, "Console", "Nintendo 3DS"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_N3DS_PAD, "Controller", "Regular"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Portrait", landscape = false),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Landscape", landscape = true),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_RESET, "Reset console"),
            ),
            rows(),
        )
        state.select(2)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("3ds", false, null, n3dsNew = false) to "Nintendo 3DS · Regular", editor.opened.last())
        state.onSkinLayoutEdited()
        state.select(1)
        state.padStep(NxButton.RIGHT)
        assertEquals("New", rows()[1].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals("Regular", rows()[1].secondary)                     // two values, wraps
        state.padStep(NxButton.LEFT)
        state.select(2)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("3ds", false, null, n3dsNew = true) to "Nintendo 3DS · New", editor.opened.last())
        state.onSkinLayoutEdited()
        state.buttonLayoutOn("Game Boy Advance")                          // another console: no Controller row, never New
        assertTrue(rows().none { it.kind == SettingsKind.BUTTON_LAYOUT_N3DS_PAD })
        state.select(1)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("gba", false, null, n3dsNew = false), editor.opened.last().first)
    }

    @Test fun portrait_opens_the_editor_for_the_chosen_console_once() = runTest {
        val editor = RecordingSkinEditor()
        val state = state(freshSettings(), skinEditor = editor)
        state.load()
        state.buttonLayoutOn("Game Boy Advance")
        state.select(1)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("gba", false, null) to "Game Boy Advance", editor.opened.single())
        state.onButton(NxButton.A)                                       // a second quick press while it opens: no second editor
        assertEquals(1, editor.opened.size)
        state.onSkinLayoutEdited()
        state.select(2)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("gba", true, null), editor.opened.last().first)
    }

    @Test fun an_edit_landing_republishes_the_button_layout_row() = runTest {
        val settings = freshSettings()
        val state = state(settings, skinEditor = RecordingSkinEditor())
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        settings.skinTweaks = SkinTweaks.encode(mapOf("gba" to mapOf("grip" to mapOf("face" to SkinTweak(dx = 4f)))))   // the activity writes it
        state.onSkinLayoutEdited()
        assertEquals("Custom", assertIs<Screen.Settings>(state.screen.value).rows[5].secondary)
    }

    @Test fun reset_console_clears_only_that_consoles_tweaks() = runTest {
        val t = mapOf("face" to SkinTweak(dx = 4f))
        val settings = freshSettings().apply {
            skinTweaks = SkinTweaks.encode(mapOf("gba" to mapOf("grip" to t, "stack" to t), "gb" to mapOf("grip" to t)))
            overlayTweaks = SkinTweaks.encode(mapOf("gba" to mapOf("grip" to t), "gb" to mapOf("stack" to t)))
        }
        val state = state(settings)
        state.load()
        state.buttonLayoutOn("Game Boy Advance")
        state.select(3)
        state.onButton(NxButton.A)
        assertEquals(setOf("gba", "gb"), SkinTweaks.decode(settings.skinTweaks).keys)   // asked: nothing yet
        assertEquals("Reset button layout?", settingsResetAsk(assertIs<Screen.Settings>(state.screen.value), 3)?.title)
        state.onButton(NxButton.A)
        assertEquals(mapOf("gb" to mapOf("grip" to t)), SkinTweaks.decode(settings.skinTweaks))   // every gba layout, gb kept
        assertEquals(mapOf("gb" to mapOf("stack" to t)), SkinTweaks.decode(settings.overlayTweaks))   // the overlay's too
        assertEquals(SettingsKind.BUTTON_LAYOUT_RESET, assertIs<Screen.Settings>(state.screen.value).rows[state.selection.value.index].kind)
    }

    @Test fun appearance_reset_to_defaults_clears_every_button_layout() = runTest {
        val settings = freshSettings().apply { skinTweaks = SkinTweaks.encode(mapOf("gba" to mapOf("grip" to mapOf("face" to SkinTweak(scale = 1.1f))))) }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        assertEquals("Custom", assertIs<Screen.Settings>(state.screen.value).rows[5].secondary)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS })
        state.onButton(NxButton.A); state.onButton(NxButton.A)   // asks, then Reset
        assertEquals("", settings.skinTweaks)
        assertEquals("Default", assertIs<Screen.Settings>(state.screen.value).rows[5].secondary)
    }

    @Test fun overlay_tweaks_alone_read_custom_and_appearance_reset_clears_them() = runTest {
        val settings = freshSettings().apply { overlayTweaks = SkinTweaks.encode(mapOf("gba" to mapOf("grip" to mapOf("face" to SkinTweak(dx = 4f))))) }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        assertEquals("Custom", assertIs<Screen.Settings>(state.screen.value).rows[5].secondary)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS })
        state.onButton(NxButton.A); state.onButton(NxButton.A)
        assertEquals("", settings.overlayTweaks)
        assertEquals("Default", assertIs<Screen.Settings>(state.screen.value).rows[5].secondary)
    }

    @Test fun game_rumble_row_cycles_on_left_right_and_a_and_previews_each_level() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val previews = mutableListOf<GameRumble>()
        val state = state(settings, rumblePreview = { previews += it })
        state.load()
        state.openSettings(SettingsSection.CONTROLS)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(1)
        state.padStep(NxButton.RIGHT)
        assertEquals(GameRumble.STRONG, settings.gameRumble)
        assertEquals("Strong", rows()[1].secondary)
        assertEquals(ListSelection(1, 5), state.selection.value)
        state.padStep(NxButton.RIGHT)                                   // wraps
        assertEquals(GameRumble.OFF, settings.gameRumble)
        assertEquals("Off", rows()[1].secondary)
        state.padStep(NxButton.LEFT)
        assertEquals(GameRumble.STRONG, settings.gameRumble)
        state.padStep(NxButton.LEFT)
        assertEquals(GameRumble.MEDIUM, settings.gameRumble)
        assertEquals(listOf(GameRumble.STRONG, GameRumble.OFF, GameRumble.STRONG, GameRumble.MEDIUM), previews)
        assertEquals(PadVibration.LIGHT, settings.padVibration)      // the pad's row is its own
    }

    // Settings → Appearance → Pad skin, On by default; two values, so A, left and right each flip it.
    @Test fun pad_skin_row_flips_on_a_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        fun row() = assertIs<Screen.Settings>(state.screen.value).rows[0]
        assertEquals(SettingsRow(SettingsKind.PAD_SKIN, "Pad skin", "On"), row())
        assertTrue(settingsNxRow(row()).cycleable)
        state.select(0)
        state.onButton(NxButton.A)
        assertEquals(false, settings.padSkin)
        assertEquals("Off", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(true, settings.padSkin)
        state.padStep(NxButton.LEFT)
        assertEquals(false, settings.padSkin)
        assertEquals(ListSelection(0, 7), state.selection.value)   // Pad theme gone with the skin
    }

    // Settings → System → Debug log (its Developer group), Off by default; two values, so A, left and right each flip it.
    @Test fun debug_log_row_flips_on_a_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        fun row() = assertIs<Screen.Settings>(state.screen.value).rows.single { it.kind == SettingsKind.DEBUG_LOG }
        assertEquals("Debug log" to "Off", row().label to row().secondary)
        state.onButton(NxButton.DOWN)                 // from Player name to Pause when unfocused
        state.onButton(NxButton.DOWN)                 // then Screen care
        state.onButton(NxButton.DOWN)                 // then Debug log
        assertEquals(SettingsKind.DEBUG_LOG, assertIs<Screen.Settings>(state.screen.value).rows[state.selection.value.index].kind)
        state.onButton(NxButton.A)
        assertEquals(true, settings.debugLog)
        assertEquals("On", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(false, settings.debugLog)
        state.padStep(NxButton.LEFT)
        assertEquals(true, settings.debugLog)
        assertEquals("On", row().secondary)
    }

    // The Cable Link rows (delay, overlay, cache) are mGBA's (EmulatorSettingsControllerTest): neither Emulation nor System lists them.
    @Test fun cable_link_rows_are_in_neither_emulation_nor_system() = runTest {
        val cache = com.nxredux.mobile.netplay.cablelink.LinkRomCache(com.nxredux.mobile.netplay.cablelink.MemoryCacheStore())
        val state = state(MemorySettings(ContentRef("Home")), linkRomCache = cache)
        state.load()
        val cableKinds = setOf(SettingsKind.CABLE_LINK_DELAY, SettingsKind.CABLE_LINK_DELAY_OVERLAY, SettingsKind.CLEAR_LINK_ROMS)
        state.openSettings(SettingsSection.EMULATORS)
        assertEquals(listOf(SettingsKind.DEFAULTS, SettingsKind.EMULATORS, SettingsKind.SAVE_ON_QUIT, SettingsKind.A_RESUMES), assertIs<Screen.Settings>(state.screen.value).rows.map { it.kind })
        state.onButton(NxButton.B); state.openSettings(SettingsSection.SYSTEM)
        assertEquals(false, assertIs<Screen.Settings>(state.screen.value).rows.any { it.kind in cableKinds })
    }

    @Test fun find_local_rom_looks_only_in_gba_folders() = runTest {
        val gba = ByteArray(4096) { (it * 5).toByte() }
        val gb = ByteArray(4096) { (it * 11).toByte() }
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Game Boy (GB)", "Game Boy Advance (GBA)"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
                "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
            ),
            bytes = mapOf("Home/Roms/Game Boy Advance (GBA)/Mario.gba" to gba, "Home/Roms/Game Boy (GB)/Tetris.gb" to gb),
        )
        src.sizes["Home/Roms/Game Boy Advance (GBA)/Mario.gba"] = gba.size.toLong()
        src.sizes["Home/Roms/Game Boy (GB)/Tetris.gb"] = gb.size.toLong()
        val state = state(MemorySettings(ContentRef("Home")), src)
        state.load(); advanceUntilIdle()
        fun sha(x: ByteArray) = com.nxredux.mobile.netplay.cablelink.RomHash.sha1Hex(sequenceOf(x))
        assertEquals("Home/Roms/Game Boy Advance (GBA)/Mario.gba", state.findLocalRom(sha(gba), gba.size.toLong(), "GBA"))
        assertEquals("Home/Roms/Game Boy Advance (GBA)/Mario.gba", state.findLocalRom(sha(gba), gba.size.toLong(), "MGBA"))
        assertNull(state.findLocalRom(sha(gb), gb.size.toLong(), "GBA"))
        assertNull(state.findLocalRom(sha(gba), gba.size.toLong(), "GB"))
    }

    @Test fun player_name_row_opens_a_prompt_that_saves_ten_characters() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        fun page() = assertIs<Screen.Settings>(state.screen.value)
        fun row() = page().rows.single { it.kind == SettingsKind.PLAYER_NAME }
        assertEquals("Player name" to "Player", row().label to row().secondary)   // no saved name, no device name
        state.onButton(NxButton.A)
        assertEquals("Player", page().nameDraft)
        state.onButton(NxButton.A)                    // OK on the name as shown: nothing is saved, it keeps following the device
        assertEquals("", settings.playerName)
        state.onButton(NxButton.A)
        state.playerNameDraft("Mohammad Syuhada")
        assertEquals("Mohammad S", page().nameDraft)
        state.onButton(NxButton.B)                    // Cancel keeps the old name
        assertEquals(null, page().nameDraft)
        assertEquals("", settings.playerName)
        state.onButton(NxButton.A)
        state.playerNameDraft(" Syu ")
        state.onButton(NxButton.A)
        assertEquals(null, page().nameDraft)
        assertEquals("Syu", settings.playerName)
        assertEquals("Syu", row().secondary)
    }

    @Test fun pause_when_unfocused_row_flips_on_a_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        fun row() = assertIs<Screen.Settings>(state.screen.value).rows.single { it.kind == SettingsKind.PAUSE_UNFOCUSED }
        assertEquals("Pause when unfocused" to "On", row().label to row().secondary)
        assertEquals(0, state.selection.value.index)  // the first row (Player name): no group label above it
        state.onButton(NxButton.DOWN)
        state.onButton(NxButton.A)
        assertEquals(false, settings.pauseWhenUnfocused)
        assertEquals("Off", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(true, settings.pauseWhenUnfocused)
        state.padStep(NxButton.LEFT)
        assertEquals(false, settings.pauseWhenUnfocused)
    }

    // Settings → Second screen: a root section between Controls and System that exists only while a second screen is connected.
    @Test fun the_second_screen_section_is_on_the_root_only_while_a_second_screen_is_connected() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettingsMenu()
        fun sections() = assertIs<Screen.SettingsMenu>(state.screen.value).sections
        assertTrue(SettingsSection.SECOND_SCREEN !in sections())
        state.onSecondScreenChanged(true)                       // plugged in while the root is open
        val s = sections()
        assertEquals(SettingsSection.CONTROLS, s[s.indexOf(SettingsSection.SECOND_SCREEN) - 1])
        assertEquals(SettingsSection.SYSTEM, s[s.indexOf(SettingsSection.SECOND_SCREEN) + 1])
        state.onSecondScreenChanged(false)
        assertTrue(SettingsSection.SECOND_SCREEN !in sections())
        state.openSettings(SettingsSection.EMULATORS)
        state.onSecondScreenChanged(true)
        assertEquals(listOf("Default emulators", "Default settings", "Save on quit", "A resumes"), assertIs<Screen.Settings>(state.screen.value).rows.map { it.label })   // no row under Emulators
    }

    @Test fun the_second_screen_page_has_enable_then_bottom_screen_and_b_returns_to_the_root_on_it() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onSecondScreenChanged(true)
        state.openSettingsMenu()
        val sections = assertIs<Screen.SettingsMenu>(state.screen.value).sections
        state.select(sections.indexOf(SettingsSection.SECOND_SCREEN))
        state.onButton(NxButton.A)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.SECOND_SCREEN, page.section)
        assertEquals(listOf(SettingsRow(SettingsKind.SECOND_SCREEN_ENABLE, "Enable", "On"), SettingsRow(SettingsKind.BOTTOM_SCREEN, "Bottom screen", "Auto")), page.rows)
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(sections.indexOf(SettingsSection.SECOND_SCREEN), state.selection.value.index)
    }

    @Test fun the_second_screen_page_goes_back_to_the_root_when_the_screen_is_removed() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onSecondScreenChanged(true)
        state.openSettings(SettingsSection.SECOND_SCREEN)
        state.onSecondScreenChanged(false)
        val root = assertIs<Screen.SettingsMenu>(state.screen.value)
        assertTrue(SettingsSection.SECOND_SCREEN !in root.sections)
    }

    // Enable is On by default; two values, so A, left and right each flip it.
    @Test fun second_screen_enable_flips_on_a_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onSecondScreenChanged(true)
        state.openSettings(SettingsSection.SECOND_SCREEN)
        fun row() = assertIs<Screen.Settings>(state.screen.value).rows.single { it.kind == SettingsKind.SECOND_SCREEN_ENABLE }
        assertEquals("On", row().secondary)
        assertTrue(settingsNxRow(row()).cycleable)
        state.select(0)
        state.onButton(NxButton.A)
        assertEquals(false, settings.secondScreen)
        assertEquals("Off", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(true, settings.secondScreen)
        state.padStep(NxButton.LEFT)
        assertEquals(false, settings.secondScreen)
        assertEquals("Off", row().secondary)
    }

    // Bottom screen, right after Enable: Auto by default; A and RIGHT step on, LEFT back.
    @Test fun bottom_screen_row_defaults_to_auto_and_cycles() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onSecondScreenChanged(true)
        state.openSettings(SettingsSection.SECOND_SCREEN)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        fun row() = rows().single { it.kind == SettingsKind.BOTTOM_SCREEN }
        assertEquals(1, rows().indexOf(row()))
        assertEquals("Bottom screen", row().label)
        assertEquals("Auto", row().secondary)
        assertTrue(settingsNxRow(row()).cycleable)
        state.select(rows().indexOf(row()))
        state.padStep(NxButton.RIGHT)
        assertEquals("main", settings.bottomScreen.value)
        assertEquals("Main screen", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals("second", settings.bottomScreen.value)
        assertEquals("Second screen", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals("auto", settings.bottomScreen.value)
        state.padStep(NxButton.LEFT)
        assertEquals("second", settings.bottomScreen.value)
    }

    // Settings → Library → Saves, NX Redux's three save-naming settings with its labels and defaults.
    @Test fun saves_page_cycles_the_handheld_formats() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        val lib = assertIs<Screen.Settings>(state.screen.value)
        state.select(lib.rows.indexOfFirst { it.kind == SettingsKind.SAVES })
        state.onButton(NxButton.A)
        fun page() = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.SAVES, page().section)
        assertEquals(
            listOf(
                Triple(SettingsKind.SAVE_FORMAT, "Save format", "Retroarch (uncompressed)"),
                Triple(SettingsKind.STATE_FORMAT, "Save state format", "Retroarch (uncompressed)"),
                Triple(SettingsKind.EXTRACTED_NAME, "Use extracted file name", "Off"),
                Triple(SettingsKind.EXPORT_SAVES, "Export saves", null),
                Triple(SettingsKind.IMPORT_SAVES, "Import saves", null),
            ),
            page().rows.map { Triple(it.kind, it.label, it.secondary) },
        )
        state.padStep(NxButton.RIGHT)                                // Save format: RIGHT steps forward
        assertEquals(SaveFormat.GENERIC, settings.saveFormat)
        state.padStep(NxButton.RIGHT)                                // wraps to MinUI
        assertEquals(SaveFormat.MINUI, settings.saveFormat)
        assertEquals("MinUI", page().rows[0].secondary)
        state.onButton(NxButton.DOWN); state.padStep(NxButton.LEFT)  // Save state format: back one
        assertEquals(StateFormat.RETROARCH_COMPRESSED, settings.stateFormat)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)     // Use extracted file name
        assertEquals(true, settings.useExtractedFileName)
        assertEquals("On", page().rows[2].secondary)
        state.onButton(NxButton.B)                                    // back on Library's Saves row
        assertEquals(SettingsSection.LIBRARY, page().section)
        assertEquals(SettingsKind.SAVES, page().rows[state.selection.value.index].kind)
    }

    // Library's Saves group: after ROM folders, before Games; Emulators does not list it; B from Saves lands on it.
    @Test fun saves_is_a_library_row_and_b_from_it_returns_to_its_row() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), data = FakeUserData(hidden = listOf(mario)))   // a hidden game: its row follows
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        val at = rowIndex(st, SettingsKind.SAVES)
        assertEquals(SettingsRow(SettingsKind.SAVES, "Saves"), rows[at])
        assertEquals(SettingsKind.ADD_EXTRA, rows[at - 1].kind)                      // after Add ROM folder (no All files access here)
        assertTrue(rows.subList(at + 1, rows.size).all { it.kind == SettingsKind.UNASSIGNED || it.kind == SettingsKind.HIDDEN })   // then the game lists
        assertEquals(SettingsKind.HIDDEN, rows.last().kind)
        val touch = settingsTouchRow(rows[at], null, SettingsSection.LIBRARY)
        assertTrue(touch.opens)
        assertEquals("", touch.info)                                                    // compact: its text behind the info icon
        assertEquals("Save file formats, and export or import your saves", touch.detail)
        st.openSettings(SettingsSection.EMULATORS)
        assertTrue(assertIs<Screen.Settings>(st.screen.value).rows.none { it.kind == SettingsKind.SAVES })
        st.openSettings(SettingsSection.LIBRARY)
        st.select(at); st.onButton(NxButton.A)
        assertEquals(SettingsSection.SAVES, assertIs<Screen.Settings>(st.screen.value).section)
        st.onButton(NxButton.B)
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(st.screen.value).section)
        assertEquals(at, st.selection.value.index)
        st.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(st.screen.value)
        assertEquals(0, st.selection.value.index)                    // the menu on Library
    }

    // System's Licenses group: paragraphs the selection skips, then a row that opens the website's full list.
    @Test fun system_ends_with_licence_paragraphs_and_a_link_row_that_opens_the_full_list() = runTest {
        val opened = mutableListOf<String>()
        val st = AppState(
            AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), openUrl = { opened += it }, compute = UnconfinedTestDispatcher(testScheduler)),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        st.load()
        st.openSettings(SettingsSection.SYSTEM)
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        val label = rows.indexOfFirst { it.kind == SettingsKind.SECTION && it.label == "Licenses" }
        assertEquals(ABOUT_LICENSES.map { SettingsRow(SettingsKind.TEXT, it) }, rows.subList(label + 1, label + 1 + ABOUT_LICENSES.size))
        assertTrue(ABOUT_LICENSES.any { "MiSans" in it })
        assertEquals(SettingsRow(SettingsKind.LICENSES_LINK, "Full list of licenses", "https://nxredux.com/reference/licenses/"), rows.last())
        assertTrue(rows.filter { it.kind == SettingsKind.TEXT }.none { it.selectable })
        val paragraph = settingsTouchRow(rows[label + 1], null, SettingsSection.SYSTEM)
        assertTrue(paragraph.paragraph)
        val link = settingsTouchRow(rows.last(), null, SettingsSection.SYSTEM)
        assertEquals("", link.info); assertEquals(null, link.value)                    // the URL behind the info icon
        assertEquals("https://nxredux.com/reference/licenses/", link.detail)
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Open")), settingsHints(rows, rows.lastIndex))
        st.select(rows.indexOfFirst { it.kind == SettingsKind.COPY_INFO })
        st.onButton(NxButton.DOWN)                                   // past the label and the paragraphs
        assertEquals(rows.lastIndex, st.selection.value.index)
        st.onButton(NxButton.A)
        assertEquals(listOf("https://nxredux.com/reference/licenses/"), opened)
        st.openSelected()                                            // a tap opens it too
        assertEquals(2, opened.size)
        st.onButton(NxButton.UP)                                     // back up past the paragraphs
        assertEquals(SettingsKind.COPY_INFO, rows[st.selection.value.index].kind)
    }

    private class RecordingTransfer(private val result: ImportResult = ImportResult.Done(ImportSummary(saves = 1))) : SaveTransfer {
        val calls = mutableListOf<String>()
        override var importing = false
        override fun exportSaves(report: TransferReport) { calls += "export"; report("Exported 1 save and 0 states (0.0 MB)", true) }
        override fun importSaves(source: ImportSource, progress: (String) -> Unit, done: (ImportResult) -> Unit) { calls += "import $source"; done(result) }
    }

    /** Reports progress at once and keeps the result for the test to deliver ([finish]). */
    private class SlowTransfer : SaveTransfer {
        override var importing = false
        private var pending: ((ImportResult) -> Unit)? = null
        override fun exportSaves(report: TransferReport) = Unit
        override fun importSaves(source: ImportSource, progress: (String) -> Unit, done: (ImportResult) -> Unit) { importing = true; pending = done; progress("Working…") }
        fun finish(result: ImportResult) { importing = false; pending!!(result) }
    }

    @Test fun the_progress_notice_stays_until_the_summary_replaces_it() = runTest {
        val transfer = SlowTransfer()
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)                                             // From a folder
        assertEquals("Working…", st.notice.value)
        advanceTimeBy(60_000); runCurrent()
        assertEquals("Working…", st.notice.value)                          // no timeout
        st.onButton(NxButton.DOWN)
        assertEquals("Working…", st.notice.value)                          // nor does a press clear it
        transfer.finish(ImportResult.Done(ImportSummary(saves = 1)))
        assertNull(st.notice.value)                                         // the results page replaces it
        assertEquals(SettingsSection.IMPORT_RESULT, assertIs<Screen.Settings>(st.screen.value).section)
    }

    @Test fun a_game_does_not_start_while_an_import_runs() = runTest {
        val transfer = RecordingTransfer().apply { importing = true }
        val runner = RecordingRunner()
        val st = state(MemorySettings(ContentRef("Home")), runner = runner, saveTransfer = transfer)
        st.load()
        val systems = assertIs<Screen.Systems>(st.screen.value)
        st.openSystem(systems.systems.first { it.tag == "NDS" })
        val game = assertIs<Screen.Games>(st.screen.value).games[0]
        st.play(game)
        assertEquals(emptyList(), runner.launched)
        assertEquals("Importing saves… please wait", st.notice.value)
        transfer.importing = false
        st.play(game)
        assertEquals(1, runner.launched.size)
    }

    @Test fun import_and_launch_refusals() {
        assertEquals("Close the running game first, then import.", SaveTransferRules.importRefusal(gameScreenAlive = true))
        assertNull(SaveTransferRules.importRefusal(gameScreenAlive = false))
        assertEquals("Importing saves… please wait", SaveTransferRules.launchRefusal(importing = true))
        assertNull(SaveTransferRules.launchRefusal(importing = false))
    }

    // Appearance → Text size: Large (the default) or Small, flipping on A or LEFT / RIGHT; Reset to defaults brings Large back.
    @Test fun appearance_text_size_flips_and_resets() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val i = rows.indexOfFirst { it.kind == SettingsKind.TEXT_SIZE }
        assertEquals(SettingsRow(SettingsKind.TEXT_SIZE, "Text size", "Large"), rows[i])
        state.select(i); state.padStep(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.OptionTextSize.SMALL, settings.optionTextSize)
        assertEquals("Small", assertIs<Screen.Settings>(state.screen.value).rows[i].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.OptionTextSize.LARGE, settings.optionTextSize)
        state.padStep(NxButton.LEFT)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)   /* asks, then Reset */
        assertEquals(com.nxredux.mobile.settings.OptionTextSize.LARGE, settings.optionTextSize)
    }

    // Appearance → Unselected art: Row focus (the default), Full colour, Greyscale; Reset to defaults brings Row focus back.
    @Test fun appearance_unselected_art_cycles_and_resets() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        val i = assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.UNSELECTED_ART }
        state.select(i); state.padStep(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.UnselectedArt.FULL_COLOUR, settings.unselectedArt)
        assertEquals("Full colour", assertIs<Screen.Settings>(state.screen.value).rows[i].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.UnselectedArt.GREYSCALE, settings.unselectedArt)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)
        assertEquals(com.nxredux.mobile.settings.UnselectedArt.ROW_FOCUS, settings.unselectedArt)
    }

    // Layouts → Tools → App icons: Minimal (the default) or Original, shown with the tab hidden too; Layouts' Reset to
    // defaults brings Minimal back, Appearance's leaves it.
    @Test fun layouts_tools_app_icons_cycles_and_resets() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        settings.setTabShown(MenuCategory.TOOLS, false)
        state.openSettings(SettingsSection.LAYOUT_TOOLS)
        val i = assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.APP_ICONS }
        assertTrue(i >= 0)
        state.select(i); state.padStep(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.AppIconStyle.ORIGINAL, settings.appIconStyle)
        assertEquals("Original", assertIs<Screen.Settings>(state.screen.value).rows[i].secondary)
        state.openSettings(SettingsSection.APPEARANCE)
        assertTrue(assertIs<Screen.Settings>(state.screen.value).rows.none { it.kind == SettingsKind.APP_ICONS })
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)
        assertEquals(com.nxredux.mobile.settings.AppIconStyle.ORIGINAL, settings.appIconStyle)
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)
        assertEquals(com.nxredux.mobile.settings.AppIconStyle.MINIMAL, settings.appIconStyle)
    }

    // Touch only: a value row of three or more opens a chooser (every value, the current one marked); a pick applies it.
    @Test fun touch_a_multi_value_setting_opens_a_chooser_and_a_pick_applies() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onFooterMode(FooterMode.BUTTONS)
        state.openSettings(SettingsSection.APPEARANCE)
        state.settingEvent(NxSettingEvent.OpenPicker(3))                   // Secondary accent's picker
        val chooser = state.chooser.value ?: error("no chooser")
        assertEquals("Secondary accent", chooser.title)
        assertEquals(SecondaryAccent.entries.map { it.label }, chooser.labels)
        assertEquals(SecondaryAccent.entries.indexOf(settings.secondaryAccent), chooser.selected)
        assertEquals(SecondaryAccent.DEFAULT, settings.secondaryAccent)    // opening changes nothing
        val pick = (chooser.selected + 2) % chooser.labels.size
        state.chooseValue(pick)
        assertEquals(SecondaryAccent.entries[pick], settings.secondaryAccent)
        assertNull(state.chooser.value)
        assertEquals(chooser.labels[pick], assertIs<Screen.Settings>(state.screen.value).rows[3].secondary)
    }

    @Test fun touch_the_chooser_moves_picks_with_a_and_b_closes_it_unchanged() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onFooterMode(FooterMode.BUTTONS)
        state.openSettings(SettingsSection.APPEARANCE)
        state.settingEvent(NxSettingEvent.OpenPicker(2))                   // Accent's picker
        val before = settings.accent
        state.onButton(NxButton.DOWN)
        assertEquals((state.chooser.value!!.labels.indexOf(before.label) + 1) % state.chooser.value!!.labels.size, state.chooser.value!!.selected)
        state.onButton(NxButton.B)
        assertNull(state.chooser.value); assertEquals(before, settings.accent)
        state.settingEvent(NxSettingEvent.OpenPicker(2)); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        assertEquals(before.step(1), settings.accent)
    }

    @Test fun touch_a_two_value_setting_flips_and_a_controller_opens_the_picker() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onFooterMode(FooterMode.BUTTONS)
        state.openSettings(SettingsSection.SAVES)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.EXTRACTED_NAME }); state.openSelected()
        assertNull(state.chooser.value); assertEquals(true, settings.useExtractedFileName)   // two values: a tap flips
        state.onFooterMode(FooterMode.HINTS)
        state.openSettings(SettingsSection.APPEARANCE)
        val accent = settings.accent
        state.select(2); state.openSelected()                              // Accent: its swatches step on A
        assertNull(state.chooser.value); assertEquals(accent.step(1), settings.accent)
    }

    // Game lists' layout is segmented (all five styles side by side): A steps it, a segment sets it; Default emulators' rows pick.
    @Test fun touch_the_default_emulator_opens_a_chooser_and_game_lists_layout_is_segmented() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onFooterMode(FooterMode.BUTTONS)
        state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
        val page = assertIs<Screen.Settings>(state.screen.value)
        val layout = page.rows.indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }
        val touch = settingsTouchRow(page.rows[layout], page.choices[layout], page.section)
        assertEquals(listOf("List", "Grid", "Carousel", "Minimal"), touch.choices)
        assertEquals(NxSettingControl.SEGMENTED, touch.control)
        state.select(layout); state.openSelected()                        // A: a step, no picker
        assertNull(state.chooser.value); assertEquals(MenuStyle.GRID, settings.gameListStyle)
        state.settingEvent(NxSettingEvent.Choose(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }, 3))   // a segment
        assertEquals(MenuStyle.MINIMAL, settings.gameListStyle)
        state.openSettings(SettingsSection.DEFAULT_EMULATORS)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val i = rows.indexOfFirst { it.enabled && it.kind == SettingsKind.DEFAULT_TAG && (CoreRegistry.consoles.first { c -> c.id == it.consoleId }.tags.size > 2) }
        if (i >= 0) {
            state.select(i); state.openSelected()
            assertEquals(CoreRegistry.consoles.first { it.id == rows[i].consoleId }.tags.size, state.chooser.value!!.labels.size)
        }
    }

    // Touch rows (the in-game menu's): every value row carries its values and the current one, in LEFT / RIGHT order.
    @Test fun settings_value_rows_carry_their_choices_and_index() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, launcher = FakeLauncher(home = true))
        state.load()
        fun choices(section: SettingsSection, kind: SettingsKind): SettingChoices? {
            state.openSettings(section)
            val s = assertIs<Screen.Settings>(state.screen.value)
            assertEquals(s.rows.size, s.choices.size)
            return s.choices[s.rows.indexOfFirst { it.kind == kind }]
        }
        assertEquals(SettingChoices(listOf("NX Carbon", "NX Onyx", "NX Obsidian", "NX Plasma", "NX Ember", "NX Volt", "NX Tide"), 0), choices(SettingsSection.APPEARANCE, SettingsKind.PAD_THEME))
        assertEquals(SettingChoices(AccentPreset.entries.map { it.label }, 0), choices(SettingsSection.APPEARANCE, SettingsKind.ACCENT))
        assertEquals(SettingChoices(listOf("Large", "Small"), 0), choices(SettingsSection.APPEARANCE, SettingsKind.TEXT_SIZE))
        assertNull(choices(SettingsSection.APPEARANCE, SettingsKind.RESET_DEFAULTS))
        assertEquals(SettingChoices(listOf("Off", "On"), 0), choices(SettingsSection.SAVES, SettingsKind.EXTRACTED_NAME))
        assertEquals(SettingChoices(listOf("Off", "On"), 1), choices(SettingsSection.SYSTEM, SettingsKind.PAUSE_UNFOCUSED))
        assertEquals(SettingChoices(listOf("Hide", "Show"), 1), choices(SettingsSection.LAYOUT_TITLE_HINTS, SettingsKind.PAGE_TITLE))
        assertEquals(SettingChoices(listOf("List", "Grid", "Carousel", "Minimal"), 0), choices(SettingsSection.LAYOUT_GAME_LISTS, SettingsKind.GAME_LIST_STYLE))
        assertEquals(SettingChoices(listOf("Full screen", "List"), 0), choices(SettingsSection.LAYOUT_SWITCHER, SettingsKind.SWITCHER_LAYOUT))
        assertEquals(SettingChoices(listOf("Off", "On"), 1), choices(SettingsSection.SYSTEM, SettingsKind.HOME_SCREEN))   // Android answers it
        assertNull(choices(SettingsSection.APPEARANCE, SettingsKind.BUTTON_LAYOUT))                                          // a page, not a value
        // Default emulators: a console of several tags its emulators; one of a single tag none (dimmed).
        state.openSettings(SettingsSection.DEFAULT_EMULATORS)
        val d = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("gpSP (GBA)", "mGBA (MGBA)"), d.choices[d.rows.indexOfFirst { it.consoleId == "gba" }]?.labels)
        assertNull(d.choices[d.rows.indexOfFirst { it.consoleId == "gb" }])
        // Every page with a value row draws touch rows, Library, System (its About rows too) and Emulation; Import saves keeps its own.
        for (section in listOf(SettingsSection.IMPORT_SAVES)) assertFalse(settingsTouchPage(state.settingsPreview(section)), section.name)
        for (section in listOf(SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU, SettingsSection.LAYOUT_HOME, SettingsSection.CONTROLS, SettingsSection.SAVES, SettingsSection.SYSTEM, SettingsSection.DEFAULT_EMULATORS, SettingsSection.BUTTON_LAYOUT, SettingsSection.LIBRARY, SettingsSection.EMULATORS))
            assertTrue(settingsTouchPage(state.settingsPreview(section)), section.name)
    }

    // A touch pick sets the value by its index, as LEFT / RIGHT would step it there (side effects too); the row is selected.
    @Test fun choose_setting_sets_a_value_by_index_and_selects_its_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val previews = mutableListOf<GameRumble>()
        val launcher = FakeLauncher(home = false)
        val state = state(settings, rumblePreview = { previews += it }, launcher = launcher)
        state.load()
        state.openSettings(SettingsSection.CONTROLS)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val rumble = rows().indexOfFirst { it.kind == SettingsKind.GAME_RUMBLE }
        state.settingEvent(NxSettingEvent.Choose(rumble, 3))
        assertEquals(GameRumble.entries[3], settings.gameRumble)
        assertEquals(listOf(GameRumble.entries[3]), previews)                     // the preview pulse, as a step plays
        assertEquals(rumble, state.selection.value.index)
        state.chooseSetting(rumble, 3)
        assertEquals(1, previews.size)                                            // already the one: nothing
        state.openSettings(SettingsSection.APPEARANCE)
        val pad = rows().indexOfFirst { it.kind == SettingsKind.PAD_SKIN }
        state.settingEvent(NxSettingEvent.Choose(pad, 0))                         // the switch: Off
        assertFalse(settings.padSkin); assertEquals("Off", rows()[pad].secondary)
        state.chooseSetting(pad, 7)                                               // out of range
        assertFalse(settings.padSkin)
        state.openSettings(SettingsSection.SYSTEM)
        state.chooseSetting(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.HOME_SCREEN }, 1)
        assertEquals(listOf(true), launcher.homeRequests)                         // Android is asked, as A does
        state.openSettings(SettingsSection.DEFAULT_EMULATORS)
        val gb = assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.consoleId == "gb" }
        state.chooseSetting(gb, 1)                                                // dimmed (one emulator): nothing
        assertEquals(emptyMap(), settings.defaultTags)
    }

    // A picker row (many or long values) opens its picker on a tap or A; a segmented row steps after A; a switch flips.
    @Test fun picker_rows_open_the_picker_and_others_step_or_flip() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        state.settingEvent(NxSettingEvent.OpenPicker(2))                          // Accent
        val picker = state.chooser.value ?: error("no picker")
        assertEquals("Accent", picker.title); assertEquals(0, picker.current); assertEquals(0, picker.selected)
        state.onButton(NxButton.UP)                                               // wraps to the last
        assertEquals(AccentPreset.entries.lastIndex, state.chooser.value!!.selected)
        state.chooseValue(4)
        assertNull(state.chooser.value); assertEquals(AccentPreset.entries[4], settings.accent)
        state.openSettings(SettingsSection.CONTROLS)
        state.select(0); state.padStep(NxButton.RIGHT)                               // Pad vibration: segmented, A then RIGHT steps
        assertNull(state.chooser.value); assertEquals(PadVibration.DEFAULT.step(1), settings.padVibration)
        state.openSettings(SettingsSection.APPEARANCE)
        val pad = assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.PAD_SKIN }
        state.select(pad); state.onButton(NxButton.A)                             // a switch flips
        assertFalse(settings.padSkin)
    }

    /** Settings row [i] as the page draws it ([settingsTouchRow]). */
    private fun touchRowAt(state: AppState, i: Int): NxSettingRow {
        val s = assertIs<Screen.Settings>(state.screen.value)
        return settingsTouchRow(s.rows[i], s.choices.getOrNull(i), s.section)
    }

    /** A tap on row [i]'s own area (its name and description), as [com.nxredux.mobile.ui.nx.NxSettingsList] wires it. */
    private fun labelTap(state: AppState, i: Int) = nxSettingRowTap(touchRowAt(state, i), i, state::select) { state.openSelected() }

    // A tap on a row's label focuses it and changes nothing, however often; its control acts at once; an opener opens.
    @Test fun settings_label_tap_focuses_control_tap_acts_opener_opens() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val pad = rows().indexOfFirst { it.kind == SettingsKind.PAD_SKIN }
        val before = settings.padSkin
        assertEquals(NxSettingRowTap.FOCUS, touchRowAt(state, pad).rowTap)
        labelTap(state, pad)                                                      // focus: the row, its value unchanged
        assertEquals(pad, state.selection.value.index); assertEquals(before, settings.padSkin)
        labelTap(state, pad)                                                      // again, on the focused row: still nothing
        assertEquals(pad, state.selection.value.index); assertEquals(before, settings.padSkin)
        assertIs<Screen.Settings>(state.screen.value)
        state.select(0)
        state.settingEvent(NxSettingEvent.Choose(pad, touchRowAt(state, pad).flipped))   // the switch itself: flips, focused
        assertEquals(!before, settings.padSkin); assertEquals(pad, state.selection.value.index)
        state.openSettings(SettingsSection.CONTROLS)
        val vibration = rows().indexOfFirst { it.kind == SettingsKind.PAD_VIBRATION }   // segmented: the label focuses only
        val vib = settings.padVibration
        labelTap(state, vibration); labelTap(state, vibration)
        assertEquals(vib, settings.padVibration); assertEquals(vibration, state.selection.value.index)
        val shortcuts = rows().indexOfFirst { it.kind == SettingsKind.SHORTCUTS }
        assertEquals(NxSettingRowTap.OPEN, touchRowAt(state, shortcuts).rowTap)
        labelTap(state, shortcuts)                                                // a `›` row: one tap opens it
        assertEquals(SettingsSection.SHORTCUTS, assertIs<Screen.Settings>(state.screen.value).section)
    }

    // A long press shows any row's description, even a line that fits with nothing more behind it; a row without one: nothing.
    @Test fun settings_long_press_shows_a_description_that_fits_and_nothing_without_one() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_HOME)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val shelf = rows.indexOfFirst { it.kind == SettingsKind.SHELF_SHOWN && it.shelf == HomeShelf.NOT_STARTED }
        val touch = touchRowAt(state, shelf)
        assertTrue(touch.info.isNotBlank()); assertFalse(nxShowsInfo(touch, state.settingInfoTruncated.value))   // fits: no icon, no X Info
        state.settingEvent(NxSettingEvent.Info(shelf))                            // the long press
        assertEquals(touch.info, state.settingInfo.value?.text); assertEquals(shelf, state.selection.value.index)
        state.closeSettingInfo()
        state.openSettings(SettingsSection.SYSTEM)
        val version = assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.INFO }
        assertTrue(touchRowAt(state, version).fullInfo.isBlank())
        state.select(0)
        state.settingEvent(NxSettingEvent.Info(version))                          // no description: nothing
        assertNull(state.settingInfo.value); assertEquals(0, state.selection.value.index)
    }

    // Every Settings reset asks first: the row (A or a tap) shows the question and changes nothing; Reset (A) resets,
    // Cancel (B) or Back keeps everything. Layouts' Reset to defaults, Shortcuts' Clear all, the preview pane's tap too.
    @Test fun settings_resets_ask_first() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        fun page() = assertIs<Screen.Settings>(state.screen.value)
        settings.menuExtraInfo = false
        val reset = page().rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }
        labelTap(state, reset)                                                    // a tap: the question, nothing reset
        assertTrue(page().confirmReset); assertFalse(settings.menuExtraInfo)
        assertEquals("Reset to defaults?", settingsResetAsk(page(), state.selection.value.index)?.title)
        state.onButton(NxButton.DOWN)                                             // the dialog holds the pad
        assertEquals(reset, state.selection.value.index)
        state.onButton(NxButton.B)                                                // Cancel: kept
        assertFalse(page().confirmReset); assertFalse(settings.menuExtraInfo)
        state.onButton(NxButton.A)                                                // A on the row: asks again
        assertTrue(page().confirmReset)
        assertTrue(state.back())                                                  // Back: kept, still on the page
        assertFalse(page().confirmReset); assertFalse(settings.menuExtraInfo); assertEquals(SettingsSection.MAIN_MENU, page().section)
        state.onButton(NxButton.A); state.onButton(NxButton.A)                    // ask, then Reset
        assertFalse(page().confirmReset); assertTrue(settings.menuExtraInfo)
        // Shortcuts' Clear all asks with its own words.
        state.openSettings(SettingsSection.SHORTCUTS)
        val clear = page().rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }
        state.select(clear); state.onButton(NxButton.A)
        assertTrue(page().confirmReset)
        assertEquals("Clear all shortcuts?", settingsResetAsk(page(), clear)?.title)
        state.onButton(NxButton.B)
        assertFalse(page().confirmReset)
    }

    // Controls' reset question names what it puts back: Pad vibration and Game rumble, no pad layouts.
    @Test fun controls_reset_asks_with_its_settings() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.CONTROLS)
        val page = assertIs<Screen.Settings>(state.screen.value)
        val ask = assertNotNull(settingsResetAsk(page, page.rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }))
        assertEquals("Reset to defaults?", ask.title)
        assertTrue("Pad vibration" in ask.text && "Game rumble" in ask.text, ask.text)
        assertFalse("layout" in ask.text, ask.text)
    }

    @Test fun split_preview_tap_on_reset_asks_first() = runTest {
        val (state, settings) = splitSettings()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN)             // Appearance, previewed
        val theme = settings.padTheme
        val preview = state.settingsPreview(SettingsSection.APPEARANCE)
        val reset = preview.rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }
        nxSettingRowTap(settingsTouchRow(preview.rows[reset], preview.choices[reset], preview.section), reset, state::settingsPreviewTap, state::settingsPreviewTap)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.APPEARANCE, page.section); assertTrue(page.confirmReset)
        assertEquals(theme, settings.padTheme)
    }

    // A row's full description: its info icon or X (when its line is cut off or says less) opens it; A, B or X close it.
    @Test fun setting_info_popup_opens_on_the_icon_and_x() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val pause = rows.indexOfFirst { it.kind == SettingsKind.PAUSE_UNFOCUSED }
        state.settingEvent(NxSettingEvent.Info(pause))
        val info = state.settingInfo.value ?: error("no info")
        assertEquals("Pause when unfocused", info.title)
        assertEquals(settingsInfo(rows[pause], SettingsSection.SYSTEM).detail, info.text)
        state.onButton(NxButton.DOWN)
        assertEquals(1, state.settingInfo.value!!.scrollSeq)
        state.onButton(NxButton.A)
        assertNull(state.settingInfo.value)
        state.select(pause); state.onButton(NxButton.X)                           // a fuller text: X shows it
        assertNotNull(state.settingInfo.value)
        state.onButton(NxButton.X)
        assertNull(state.settingInfo.value)
        val copy = rows.indexOfFirst { it.kind == SettingsKind.COPY_INFO }
        state.select(copy); state.onButton(NxButton.X)                            // a compact row: X shows its text
        assertEquals(settingsInfo(rows[copy], SettingsSection.SYSTEM).detail, state.settingInfo.value?.text)
        state.onButton(NxButton.X)
        assertNull(state.settingInfo.value)
        val version = rows.indexOfFirst { it.kind == SettingsKind.INFO }
        state.select(version); state.onButton(NxButton.X)                         // no text at all: nothing
        assertNull(state.settingInfo.value)
        state.select(copy); state.onButton(NxButton.X)
        assertTrue(state.back())                                                  // Back closes it
        assertNull(state.settingInfo.value)
        assertIs<Screen.Settings>(state.screen.value)
    }

    // Saves live only inside the app; Export and Import are on the Saves page.
    @Test fun saves_page_has_export_import_and_the_note() = runTest {
        val transfer = RecordingTransfer()
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.SAVES)
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        assertEquals(
            listOf("Save format", "Save state format", "Use extracted file name", "Export saves", "Import saves"),
            rows.map { it.label },
        )
        // The note is the page's banner, under its title, not a row.
        assertEquals("Saves are stored inside the app. Export them before uninstalling or clearing app data.", assertIs<Screen.Settings>(st.screen.value).banner)
        st.select(rows.indexOfFirst { it.kind == SettingsKind.EXPORT_SAVES }); st.onButton(NxButton.A)
        assertEquals(listOf("export"), transfer.calls)
        assertEquals("Exported 1 save and 0 states (0.0 MB)", st.notice.value)
    }

    private class FakeBiosIntake(var result: com.nxredux.mobile.bios.BiosIntakeResult = com.nxredux.mobile.bios.BiosIntakeResult.Message("No BIOS found")) : com.nxredux.mobile.bios.BiosIntake {
        val calls = mutableListOf<com.nxredux.mobile.bios.BiosSource>()
        override val running = false
        override fun import(source: com.nxredux.mobile.bios.BiosSource, progress: (String) -> Unit, done: (com.nxredux.mobile.bios.BiosIntakeResult) -> Unit) { calls += source; progress("Working…"); done(result) }
    }

    private fun biosDone(): com.nxredux.mobile.bios.BiosIntakeResult {
        val plan = com.nxredux.mobile.bios.BiosIntakePlan(
            listOf(com.nxredux.mobile.bios.BiosWrite("gb_bios.bin", "GB", "gb_bios.bin", com.nxredux.mobile.bios.BiosOutcome.VERIFIED, bootChange = true)), emptyList(), 2,
        )
        return com.nxredux.mobile.bios.BiosIntakeResult.Done(com.nxredux.mobile.bios.BiosIntakeSummary(plan, emptyList()))
    }

    @Test fun library_has_import_bios_after_saves() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), biosIntake = FakeBiosIntake())
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val kinds = assertIs<Screen.Settings>(st.screen.value).rows.map { it.kind }
        assertEquals(kinds.indexOf(SettingsKind.SAVES) + 1, kinds.indexOf(SettingsKind.IMPORT_BIOS))
        val plain = state(MemorySettings(ContentRef("Home")))
        plain.load()
        plain.openSettings(SettingsSection.LIBRARY)
        assertFalse(assertIs<Screen.Settings>(plain.screen.value).rows.any { it.kind == SettingsKind.IMPORT_BIOS })
    }

    @Test fun import_bios_row_info() {
        assertEquals(
            "Copy BIOS in from a folder, files or a zip. You can also put them in Bios/ yourself.",
            settingsInfo(SettingsRow(SettingsKind.IMPORT_BIOS, "Import BIOS")).detail,
        )
    }

    @Test fun import_bios_page_has_four_sources() = runTest {
        val intake = FakeBiosIntake(biosDone())
        val st = state(MemorySettings(ContentRef("Home")), biosIntake = intake)
        st.load()
        fun page() = assertIs<Screen.Settings>(st.screen.value)
        st.openSettings(SettingsSection.IMPORT_BIOS)
        assertEquals(listOf("From a folder", "From files", "From a zip file", "From RetroArch"), page().rows.map { it.label })
        for ((i, source) in com.nxredux.mobile.bios.BiosSource.entries.withIndex()) {
            st.openSettings(SettingsSection.IMPORT_BIOS)
            st.select(i); st.onButton(NxButton.A)
            assertEquals(source, intake.calls.last())
            assertIs<Screen.BiosImportResult>(st.screen.value)
        }
    }

    @Test fun import_bios_done_shows_the_result_page_and_done_returns_to_library() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), biosIntake = FakeBiosIntake(biosDone()))
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.IMPORT_BIOS }); st.onButton(NxButton.A)
        assertEquals(SettingsSection.IMPORT_BIOS, assertIs<Screen.Settings>(st.screen.value).section)
        st.onButton(NxButton.A)                                             // From a folder
        val page = assertIs<Screen.BiosImportResult>(st.screen.value)
        assertNull(st.notice.value)
        assertEquals("Imported 1 BIOS", page.summary.headline())
        assertEquals(listOf("Game Boy: gb_bios.bin (verified, changes boot)", "", "2 other files skipped. Anything skipped can still go in Bios/<CONSOLE>/ by hand."), page.summary.lines())
        assertEquals(0, st.selection.value.index)                          // Done, the page's one button, has the highlight
        st.onButton(NxButton.DOWN)
        assertEquals(0, st.selection.value.index)                          // nothing else to select
        st.onButton(NxButton.A)                                             // Done
        val back = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.LIBRARY, back.section)
        assertEquals(SettingsKind.IMPORT_BIOS, back.rows[st.selection.value.index].kind)
    }

    @Test fun b_on_the_bios_result_page_returns_to_library() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), biosIntake = FakeBiosIntake(biosDone()))
        st.load()
        st.openSettings(SettingsSection.IMPORT_BIOS); st.onButton(NxButton.A)
        assertIs<Screen.BiosImportResult>(st.screen.value)
        st.onButton(NxButton.B)
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(st.screen.value).section)
    }

    @Test fun import_bios_message_is_a_notice() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), biosIntake = FakeBiosIntake())
        st.load()
        st.openSettings(SettingsSection.IMPORT_BIOS)
        st.onButton(NxButton.A)
        assertEquals("No BIOS found", st.notice.value)
        assertEquals(SettingsSection.IMPORT_BIOS, assertIs<Screen.Settings>(st.screen.value).section)
    }

    @Test fun import_bios_done_rereads_bios_badges() = runTest {
        var missing = true
        val facts = object : TopFactsPlatform {
            override suspend fun biosMissing(tag: String) = BiosMissing.REQUIRED.takeIf { tag == "GB" && missing }
        }
        val st = state(MemorySettings(ContentRef("Home")), src = bigSource(), topFacts = facts, biosIntake = FakeBiosIntake(biosDone())).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        st.openConsolesTab(); advanceUntilIdle()
        st.selectConsole("GB"); advanceUntilIdle()
        assertEquals(BiosMissing.REQUIRED, st.topStats.value?.bios)
        missing = false
        st.openSettings(SettingsSection.IMPORT_BIOS); st.onButton(NxButton.A); advanceUntilIdle()
        repeat(6) { if (st.screen.value !is Screen.Systems) { st.onButton(NxButton.B); advanceUntilIdle() } }
        st.openConsolesTab(); advanceUntilIdle()
        st.selectConsole("GBA"); advanceUntilIdle()
        st.selectConsole("GB"); advanceUntilIdle()
        assertNull(st.topStats.value?.bios)
    }

    @Test fun import_page_has_three_sources() = runTest {
        val transfer = RecordingTransfer()
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        fun page() = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(listOf("From a folder", "From a zip file", "From RetroArch"), page().rows.map { it.label })
        assertEquals(listOf(SettingsKind.IMPORT_FOLDER, SettingsKind.IMPORT_ZIP, SettingsKind.IMPORT_RETROARCH), page().rows.map { it.kind })
        for ((i, source) in listOf("FOLDER", "ZIP", "RETROARCH").withIndex()) {
            st.openSettings(SettingsSection.IMPORT_SAVES)
            st.select(i); st.onButton(NxButton.A)
            assertEquals("import $source", transfer.calls.last())
            assertEquals(SettingsSection.IMPORT_RESULT, page().section)
        }
    }

    @Test fun import_done_opens_results() = runTest {
        val summary = ImportSummary(saves = 1, skipped = listOf(SkippedFile("Zelda.srm", SkipReason.NO_GAME)))
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = RecordingTransfer(ImportResult.Done(summary)))
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        val page = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.IMPORT_RESULT, page.section)
        assertEquals(
            listOf(
                Triple(SettingsKind.INFO, "Imported 1 save and 0 states", null),
                Triple(SettingsKind.INFO, "1 skipped", null),
                Triple(SettingsKind.INFO, "Zelda.srm", "no matching game"),
                Triple(SettingsKind.IMPORT_DONE, "Done", null),
            ),
            page.rows.map { Triple(it.kind, it.label, it.secondary) },
        )
        assertEquals(0, st.selection.value.index)
        assertNull(st.notice.value)
    }

    @Test fun import_results_with_states_carry_the_states_note() = runTest {
        val summary = ImportSummary(states = 1, stateEmulators = setOf("mGBA"))
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = RecordingTransfer(ImportResult.Done(summary)))
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        assertEquals(summary.statesNote(), assertIs<Screen.Settings>(st.screen.value).details)
        val onboarding = atImportStep(RecordingTransfer(ImportResult.Done(summary)))
        onboarding.select(0); onboarding.onButton(NxButton.A)
        assertEquals(listOf("Bring your saves") + summary.lines() + summary.statesNote(), assertIs<Screen.Onboarding>(onboarding.screen.value).details)
    }

    @Test fun import_results_ambiguous_reason_names_the_consoles() = runTest {
        val skipped = SkippedFile("Pokemon.srm", SkipReason.AMBIGUOUS, "Game Boy and Game Boy Advance")
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = RecordingTransfer(ImportResult.Done(ImportSummary(skipped = listOf(skipped)))))
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        val row = assertIs<Screen.Settings>(st.screen.value).rows.first { it.label == "Pokemon.srm" }
        assertEquals("matches Game Boy and Game Boy Advance", row.secondary)
        assertEquals("Pokemon.srm: matches Game Boy and Game Boy Advance", skipped.text())
    }

    @Test fun import_results_done_and_back_go_to_saves() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = RecordingTransfer())
        st.load()
        fun page() = assertIs<Screen.Settings>(st.screen.value)
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        assertEquals(SettingsSection.IMPORT_RESULT, page().section)
        st.select(page().rows.indexOfFirst { it.kind == SettingsKind.IMPORT_DONE }); st.onButton(NxButton.A)   // Done
        assertEquals(SettingsSection.SAVES, page().section)
        assertEquals(SettingsKind.IMPORT_SAVES, page().rows[st.selection.value.index].kind)
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        assertEquals(SettingsSection.IMPORT_RESULT, page().section)
        assertEquals(0, st.selection.value.index)                                           // a fresh page starts at the top
        st.onButton(NxButton.B)                                                              // B: Saves too, not Import saves
        assertEquals(SettingsSection.SAVES, page().section)
        assertEquals(SettingsKind.IMPORT_SAVES, page().rows[st.selection.value.index].kind)
    }

    @Test fun an_import_message_shows_as_the_notice() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = RecordingTransfer(ImportResult.Message("Failed: boom")))
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        assertEquals("Failed: boom", st.notice.value)
    }

    @Test fun retroarch_not_found_message() = runTest {
        val transfer = RecordingTransfer(ImportResult.Message(RetroArchFolders.NOT_FOUND))
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.select(2); st.onButton(NxButton.A)                                                // From RetroArch
        assertEquals(listOf("import RETROARCH"), transfer.calls)
        assertEquals(RetroArchFolders.NOT_FOUND, st.notice.value)
        assertEquals(SettingsSection.IMPORT_SAVES, assertIs<Screen.Settings>(st.screen.value).section)
    }

    // A Settings import that ends with Import saves still shown opens the results; ended anywhere else, it is a notice.
    @Test fun a_settings_import_ending_on_import_saves_opens_the_results() = runTest {
        val transfer = SlowTransfer()
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        transfer.finish(ImportResult.Done(ImportSummary(saves = 1)))
        assertEquals(SettingsSection.IMPORT_RESULT, assertIs<Screen.Settings>(st.screen.value).section)
        assertNull(st.notice.value)
    }

    @Test fun a_settings_import_ending_elsewhere_shows_its_summary_as_a_notice() = runTest {
        val transfer = SlowTransfer()
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        st.openSettings(SettingsSection.APPEARANCE)                                          // left while it runs
        transfer.finish(ImportResult.Done(ImportSummary(saves = 1, skipped = listOf(SkippedFile("Zelda.srm", SkipReason.NO_GAME)))))
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(st.screen.value).section)
        assertEquals("Imported 1 save and 0 states; 1 skipped", st.notice.value)
    }

    /** Onboarding resumed at Bring your saves (no handheld answer: Artwork is next). */
    private fun TestScope.atImportStep(transfer: SaveTransfer?): AppState {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = OnboardingStep.IMPORT_SAVES.name }
        return state(settings, saveTransfer = transfer).also { it.load() }
    }

    @Test fun onboarding_import_page_offers_the_three_sources_and_skip() = runTest {
        val st = atImportStep(RecordingTransfer())
        val page = assertIs<Screen.Onboarding>(st.screen.value)
        assertEquals(OnboardingStep.IMPORT_SAVES, page.step)
        assertEquals(listOf("Bring your saves", "Copy battery saves and save states from another app. Nothing is moved or deleted."), page.details)
        assertEquals(listOf("From a folder", "From a zip file", "From RetroArch", "Skip"), page.rows.map { it.label })
    }

    @Test fun onboarding_import_shows_results_then_continue() = runTest {
        val summary = ImportSummary(saves = 1, skipped = listOf(SkippedFile("Zelda.srm", SkipReason.NO_GAME)))
        val transfer = RecordingTransfer(ImportResult.Done(summary))
        val st = atImportStep(transfer)
        st.select(0); st.onButton(NxButton.A)                                                // From a folder
        assertEquals(listOf("import FOLDER"), transfer.calls)
        val page = assertIs<Screen.Onboarding>(st.screen.value)
        assertEquals(OnboardingStep.IMPORT_SAVES, page.step)                                 // never the Settings results page
        assertEquals(listOf("Bring your saves", "Imported 1 save and 0 states", "1 skipped"), page.details)
        assertEquals(listOf("Zelda.srm: no matching game", "Continue"), page.rows.map { it.label })
        st.select(0); st.onButton(NxButton.A)                                                // a skipped file: inert
        assertEquals(OnboardingStep.IMPORT_SAVES, assertIs<Screen.Onboarding>(st.screen.value).step)
        st.select(1); st.onButton(NxButton.A)                                                // Continue
        assertEquals(OnboardingStep.ARTWORK, assertIs<Screen.Onboarding>(st.screen.value).step)
        st.onButton(NxButton.B)                                                              // back: the step shows fresh
        assertEquals(listOf("From a folder", "From a zip file", "From RetroArch", "Skip"), assertIs<Screen.Onboarding>(st.screen.value).rows.map { it.label })
    }

    @Test fun onboarding_import_skip() = runTest {
        val transfer = RecordingTransfer()
        val st = atImportStep(transfer)
        st.select(3); st.onButton(NxButton.A)                                                // Skip
        assertEquals(emptyList(), transfer.calls)
        assertEquals(OnboardingStep.ARTWORK, assertIs<Screen.Onboarding>(st.screen.value).step)
    }

    @Test fun onboarding_import_progress_shows_on_the_step_and_rows_wait() = runTest {
        val transfer = SlowTransfer()
        val st = atImportStep(transfer)
        st.select(1); st.onButton(NxButton.A)                                                // From a zip file
        var page = assertIs<Screen.Onboarding>(st.screen.value)
        assertEquals("Working…", page.details.last())
        assertNull(st.notice.value)                                                          // no sticky Settings notice
        st.select(3); st.onButton(NxButton.A)                                                // Skip: inert while it runs
        assertEquals(OnboardingStep.IMPORT_SAVES, assertIs<Screen.Onboarding>(st.screen.value).step)
        transfer.finish(ImportResult.Done(ImportSummary(saves = 2)))
        page = assertIs<Screen.Onboarding>(st.screen.value)
        assertEquals(listOf("Bring your saves", "Imported 2 saves and 0 states"), page.details)
        assertEquals(listOf("Continue"), page.rows.map { it.label })
    }

    @Test fun onboarding_import_message_keeps_the_sources() = runTest {
        val st = atImportStep(RecordingTransfer(ImportResult.Message(RetroArchFolders.NOT_FOUND)))
        st.select(2); st.onButton(NxButton.A)                                                // From RetroArch
        val page = assertIs<Screen.Onboarding>(st.screen.value)
        assertEquals(listOf("Bring your saves", RetroArchFolders.NOT_FOUND), page.details)
        assertEquals(listOf("From a folder", "From a zip file", "From RetroArch", "Skip"), page.rows.map { it.label })
        st.select(3); st.onButton(NxButton.A)
        assertEquals(OnboardingStep.ARTWORK, assertIs<Screen.Onboarding>(st.screen.value).step)
    }

    @Test fun onboarding_import_without_a_transfer_only_skips() = runTest {
        val st = atImportStep(null)
        st.select(0); st.onButton(NxButton.A)
        assertEquals(OnboardingStep.IMPORT_SAVES, assertIs<Screen.Onboarding>(st.screen.value).step)
        st.select(3); st.onButton(NxButton.A)
        assertEquals(OnboardingStep.ARTWORK, assertIs<Screen.Onboarding>(st.screen.value).step)
    }

    @Test fun pad_vibration_row_cycles_on_left_right_and_a_and_keeps_the_selection() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.CONTROLS)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(0)
        state.padStep(NxButton.RIGHT)
        assertEquals(PadVibration.MEDIUM, settings.padVibration)
        assertEquals("Medium", rows()[0].secondary)
        assertEquals(ListSelection(0, 5), state.selection.value)
        state.padStep(NxButton.RIGHT)
        assertEquals(PadVibration.STRONG, settings.padVibration)
        assertEquals("Strong", rows()[0].secondary)
        state.padStep(NxButton.RIGHT)                               // wraps
        assertEquals(PadVibration.OFF, settings.padVibration)
        assertEquals("Off", rows()[0].secondary)
        state.padStep(NxButton.LEFT)
        assertEquals(PadVibration.STRONG, settings.padVibration)
    }

    @Test fun controls_reset_puts_pad_vibration_back_and_leaves_the_others() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { changeEveryAppearanceOption(); padVibration = PadVibration.OFF; gameRumble = GameRumble.STRONG }
        val previews = mutableListOf<GameRumble>()
        val state = state(settings, rumblePreview = { previews += it })
        state.load()
        state.openSettings(SettingsSection.CONTROLS)
        state.select(4); state.onButton(NxButton.A); state.onButton(NxButton.A)   // asks, then Reset
        assertEquals(PadVibration.LIGHT, settings.padVibration)
        assertEquals(GameRumble.MEDIUM, settings.gameRumble)
        assertEquals(false, settings.padSkin)                          // Appearance's stays
        assertEquals(emptyList(), previews)                          // a reset plays no preview
        assertEquals(PadTheme.NX_EMBER, settings.padTheme)              // Appearance's stays
        assertEquals(ConsoleArt.NONE, settings.consoleArt)             // Layouts' stays
        assertEquals(SettingsSection.CONTROLS, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(ListSelection(4, 5), state.selection.value)
    }

    @Test fun appearance_and_layouts_resets_leave_pad_vibration() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { padVibration = PadVibration.STRONG; gameRumble = GameRumble.OFF }
        val state = state(settings)
        state.load()
        for (section in listOf(SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU)) {
            state.openSettings(section)
            state.select(assertIs<Screen.Settings>(state.screen.value).rows.lastIndex)
            state.onButton(NxButton.A); state.onButton(NxButton.A)   // ask, then confirm
            assertEquals(PadVibration.STRONG, settings.padVibration, section.name)
            assertEquals(GameRumble.OFF, settings.gameRumble, section.name)
        }
    }

    @Test fun controller_row_cycles_controller_background_none_and_keeps_the_selection() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_CONSOLES)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val i = rows().indexOfFirst { it.kind == SettingsKind.CONTROLLER_ART }
        state.select(i)
        assertEquals("Controller", rows()[i].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(ConsoleArt.BACKGROUND, settings.consoleArt)
        assertEquals("Background", rows()[i].secondary)
        state.padStep(NxButton.RIGHT); assertEquals(ConsoleArt.NONE, settings.consoleArt)
        state.padStep(NxButton.RIGHT); assertEquals(ConsoleArt.CONTROLLER, settings.consoleArt)
        state.padStep(NxButton.LEFT); assertEquals(ConsoleArt.NONE, settings.consoleArt)
        assertEquals(i, state.selection.value.index)
    }

    @Test fun orientation_rows_flip_and_keep_the_selection_on_the_cycled_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val consoles = state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.CONSOLES)
        assertEquals(3, rows().size)                                      // List: tab, layout, background; no orientation row
        assertTrue(rows().none { it.kind == SettingsKind.MENU_ORIENTATION })
        state.padStep(NxButton.RIGHT); state.padStep(NxButton.RIGHT)    // List, Grid, Carousel
        assertEquals(4, rows().size)                                      // the orientation row in, above the background row
        assertEquals(consoles, state.selection.value.index)              // the row appeared below: the highlight stays
        assertEquals(SettingsKind.MENU_ORIENTATION, rows()[consoles + 1].kind)
        state.select(consoles + 1); state.padStep(NxButton.RIGHT)
        assertEquals(MenuOrientation.VERTICAL, settings.menuOrientations[MenuCategory.CONSOLES])
        assertEquals("Vertical", rows()[consoles + 1].secondary)
        assertEquals(consoles + 1, state.selection.value.index)
        state.padStep(NxButton.RIGHT)
        assertEquals(MenuOrientation.HORIZONTAL, settings.menuOrientations[MenuCategory.CONSOLES])
        state.padStep(NxButton.LEFT)
        assertEquals(MenuOrientation.VERTICAL, settings.menuOrientations[MenuCategory.CONSOLES])
        state.select(consoles); state.padStep(NxButton.RIGHT); state.padStep(NxButton.RIGHT)   // Carousel to Minimal, wrapping to List: the row goes
        assertEquals(3, rows().size)
        assertTrue(rows().none { it.kind == SettingsKind.MENU_ORIENTATION })
        assertEquals(consoles, state.selection.value.index)
        assertEquals(MenuOrientation.VERTICAL, settings.menuOrientations[MenuCategory.CONSOLES])   // kept
        state.padStep(NxButton.RIGHT); state.padStep(NxButton.RIGHT)   // back to Carousel: it returns as it was
        assertEquals("Vertical", rows()[consoles + 1].secondary)
        fun at(kind: SettingsKind) = rows().indexOfFirst { it.kind == kind }
        state.selectLayoutsRow(SettingsKind.GAME_LIST_STYLE)
        state.padStep(NxButton.RIGHT); state.padStep(NxButton.RIGHT)   // List, Grid, Carousel
        assertEquals(at(SettingsKind.GAME_LIST_BACKDROP) - 2, at(SettingsKind.GAME_LIST_ORIENTATION))   // the orientation row in under the layout, above Art type and Backdrop
        assertEquals(at(SettingsKind.GAME_LIST_STYLE) + 1, at(SettingsKind.GAME_LIST_ORIENTATION))
        assertEquals(at(SettingsKind.GAME_LIST_STYLE), state.selection.value.index)   // List art above went: the highlight follows the row
        state.select(at(SettingsKind.GAME_LIST_ORIENTATION)); state.padStep(NxButton.RIGHT)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals("Vertical", rows()[at(SettingsKind.GAME_LIST_ORIENTATION)].secondary)
        state.select(at(SettingsKind.GAME_LIST_STYLE)); state.padStep(NxButton.RIGHT)   // Minimal: the rows go
        assertEquals(listOf(SettingsKind.LAYOUT_OPTIONS, SettingsKind.ACHIEVEMENTS_PANEL, SettingsKind.GAME_LIST_STYLE), rows().map { it.kind })   // Minimal: no List art, no orientation
        state.padStep(NxButton.RIGHT)                                   // List
        assertEquals(listOf(SettingsKind.LIST_ART, SettingsKind.LAYOUT_OPTIONS, SettingsKind.ACHIEVEMENTS_PANEL, SettingsKind.GAME_LIST_STYLE), rows().map { it.kind })
        assertEquals(at(SettingsKind.GAME_LIST_STYLE), state.selection.value.index)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
    }

    @Test fun vertical_alignment_row_shows_only_for_a_vertical_carousel_or_backdrop() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        fun alignmentRow() = rows().singleOrNull { it.kind == SettingsKind.GAME_LIST_VERTICAL_ALIGNMENT }
        for (style in MenuStyle.entries) for (o in MenuOrientation.entries) {
            settings.gameListStyle = style; settings.gameListOrientation = o
            state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
            val shown = (style == MenuStyle.CAROUSEL || style == MenuStyle.BACKDROP) && o == MenuOrientation.VERTICAL
            assertEquals(shown, alignmentRow() != null, "$style $o")
            if (shown) {
                val i = rows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }
                assertEquals(i - 1, rows().indexOf(alignmentRow()))   // directly above the layout and orientation rows
                assertEquals("Alignment", alignmentRow()!!.label)
                assertEquals("Left", alignmentRow()!!.secondary)   // the default
            }
        }
    }

    @Test fun vertical_alignment_row_flips_and_is_kept_while_hidden() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; gameListOrientation = MenuOrientation.VERTICAL }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val i = rows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_VERTICAL_ALIGNMENT }
        state.select(i)
        state.padStep(NxButton.RIGHT)
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)
        assertEquals("Right", rows()[i].secondary)
        assertEquals(i, state.selection.value.index)
        state.padStep(NxButton.LEFT)
        assertEquals(VerticalListAlignment.LEFT, settings.gameListVerticalAlignment)
        state.padStep(NxButton.RIGHT)
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)
        state.select(rows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_ORIENTATION }); state.padStep(NxButton.RIGHT)   // orientation to Horizontal: the row goes
        assertEquals(null, rows().firstOrNull { it.kind == SettingsKind.GAME_LIST_VERTICAL_ALIGNMENT })
        assertEquals(SettingsKind.GAME_LIST_ORIENTATION, rows()[state.selection.value.index].kind)   // the highlight follows its row
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)   // kept
        state.padStep(NxButton.RIGHT)                                       // back to Vertical: it returns as it was
        assertEquals("Right", rows()[i].secondary)
    }

    @Test fun orientation_of_screens_is_vertical_only_for_carousel_and_backdrop() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuOrientations = MenuCategory.entries.associateWith { MenuOrientation.VERTICAL }
            gameListOrientation = MenuOrientation.VERTICAL
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        }
        val state = state(settings)
        val consoles = Screen.Systems(listOf(MenuTab(MenuCategory.CONSOLES, emptyList())))
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(consoles))
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
        assertEquals(MenuOrientation.VERTICAL, state.orientationOf(consoles))
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(Screen.Systems(listOf(MenuTab(MenuCategory.HOME, emptyList())))))
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(Screen.Systems(emptyList())))
        val games = Screen.Games(ListSource.Recent, emptyList())
        settings.gameListStyle = MenuStyle.GRID
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(games))
        settings.gameListStyle = MenuStyle.LIST
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(games))
        settings.gameListStyle = MenuStyle.CAROUSEL
        assertEquals(MenuOrientation.VERTICAL, state.orientationOf(games))
        settings.gameListStyle = MenuStyle.BACKDROP
        assertEquals(MenuOrientation.VERTICAL, state.orientationOf(games))
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(Screen.Loading))
    }

    @Test fun stats_compute_on_the_first_show_and_on_foreground_but_not_on_a_tab_switch() = runTest {
        val gameTime = HomeGameTime(WindowTotals(3_600_000L, total(tetris, "Tetris (World)", 3_600_000L)))
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(tetris))), now = { 100 * 86_400_000L }, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        assertEquals(1, gameTime.windowCalls)
        // The calendar month so far: epoch day 100 is 11 April 1970, so from 1 April (day 90) 00:00 (UTC here) through now.
        assertEquals(90 * 86_400_000L to 100 * 86_400_000L, gameTime.windows.single())
        // Signed out: no count ("Sign in"); Most played by the library's name, not the tracker's.
        assertEquals(HomeStrip("1h 0m", false, null, HomeStripMost("Tetris", "1h 0m")), state.strip)
        state.onButton(NxButton.R1); state.onButton(NxButton.L1)
        assertEquals(1, gameTime.windowCalls)                            // a tab switch does not recompute
        state.onForeground(); advanceUntilIdle()
        assertEquals(2, gameTime.windowCalls)
    }


    /** The unfolded Fold's Home body: the large face (its discovery shelves under the pins). */
    private val FOLD = HomeFrame(933f, 572f, false, 933f / 660f)

    /** Home's shelf rows on screen. */
    private val AppState.shelfRows: List<MainRow.Shelf> get() = screen.value.homeRows.filterIsInstance<MainRow.Shelf>()

    // The page keys its animations on its layout, not on each Screen (App.kt): closing a menu swaps in what it held back
    // itself, without Home having to report its frame again.
    @Test fun closing_a_menu_swaps_in_the_home_rows_it_held_back() = runTest {
        val state = b2Home(games = 3, tools = 7, recent = 3); state.load(); advanceUntilIdle()   // Continue: G3; pins G1 G2
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertTrue(state.shelfRows.isNotEmpty())                         // every frame shows the shelves
        assertEquals(LAND, state.homeView.value.frame)
        val rows = state.screen.value.homeRows
        state.openContextMenu(rows.indices.first { rows[it] is MainRow.Continue }); advanceUntilIdle()   // its game menu
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).menu)
        state.onHomeLayout(PORT); advanceUntilIdle()                     // rebuilt behind the menu: held back
        assertEquals(rows, state.screen.value.homeRows)
        state.closeContextMenu(); advanceUntilIdle()
        assertTrue(rows != state.screen.value.homeRows)                  // the portrait frame's strip (fewer places) swapped in
        assertEquals(PORT, state.homeView.value.frame)
        assertTrue(state.shelfRows.isNotEmpty())
    }

    @Test fun shelves_show_on_the_large_frame() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))           // Tetris, Mario, Mario Kart: never played, no pins
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        val rows = state.screen.value.homeRows
        val tail = rows.takeLast(3).map { assertIs<MainRow.Shelf>(it) }  // the rows end with the shelves
        assertEquals(List(3) { HomeShelf.NOT_STARTED }, tail.map { it.shelf })
        assertEquals(setOf(tetris, mario, mk), tail.map { it.entry.game.path }.toSet())
        assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves)
    }

    // Grid Home on the portrait type shows the shelves too (under the pin rows), once the game info is read.
    @Test fun grid_home_on_a_portrait_frame_shows_shelves() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))           // Tetris, Mario, Mario Kart: never played, no pins
        state.load(); advanceUntilIdle()
        state.onHomeLayout(HomeFrame(400f, 700f, portrait = true)); advanceUntilIdle()
        val rows = state.screen.value.homeRows
        val tail = rows.takeLast(3).map { assertIs<MainRow.Shelf>(it) }
        assertEquals(List(3) { HomeShelf.NOT_STARTED }, tail.map { it.shelf })
        assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves)
    }

    @Test fun shelves_follow_the_frame() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        state.select(state.screen.value.homeRows.lastIndex); advanceUntilIdle()   // on the last shelf game
        // Every frame shows the shelves (Grid Home); the focus stays in range as the rows are rebuilt.
        for (f in listOf(LAND, PORT, FOLD)) {
            state.onHomeLayout(f); advanceUntilIdle()
            assertEquals(3, state.shelfRows.size, "$f")
            assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves, "$f")
            assertTrue(state.selection.value.index in state.screen.value.homeRows.indices, "$f")
        }
    }

    @Test fun layouts_hides_the_not_started_shelf_and_reset_brings_it_back() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves)
        state.openSettings(SettingsSection.LAYOUT_HOME)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(listOf("New shelf", "Not started shelf", "Most played shelf"), rows().filter { it.kind == SettingsKind.SHELF_SHOWN }.map { it.label })
        val i = rows().indexOfFirst { it.shelf == HomeShelf.NOT_STARTED }
        state.select(i); state.padStep(NxButton.RIGHT); advanceUntilIdle()
        assertFalse(settings.showNotStartedShelf)
        assertEquals("Hide", rows()[i].secondary)
        assertEquals(i, state.selection.value.index)
        assertEquals(emptyList(), state.homeView.value.shelves)          // hidden, and its games go to no other shelf
        state.onButton(NxButton.A); advanceUntilIdle()
        assertTrue(settings.showNotStartedShelf)
        assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves)
        settings.showNewShelf = false; settings.showNotStartedShelf = false
        state.onButton(NxButton.B)                                       // Reset to defaults is on Layouts itself
        state.select(rows().indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)   /* asks, then Reset */
        assertTrue(settings.showNewShelf && settings.showNotStartedShelf)
    }

    // Reset to defaults rebuilds Home as the single rows do: the shelf hidden by its row comes back on Home, not only in the setting.
    @Test fun reset_to_defaults_rebuilds_home_with_the_shelves_back() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        state.openSettings(SettingsSection.LAYOUT_HOME)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(rows().indexOfFirst { it.shelf == HomeShelf.NOT_STARTED }); state.padStep(NxButton.RIGHT); advanceUntilIdle()
        assertEquals(emptyList(), state.homeView.value.shelves)
        state.onButton(NxButton.B)                                       // Layouts
        state.select(rows().indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)   /* asks, then Reset */; advanceUntilIdle()
        assertTrue(settings.showNotStartedShelf)
        assertEquals(listOf(HomeShelf.NOT_STARTED to 3), state.homeView.value.shelves)   // Home rebuilt with it
    }

    @Test fun the_shelf_rows_show_only_with_the_home_tab() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { showHomeTab = false }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        assertTrue(assertIs<Screen.Settings>(state.screen.value).rows.none { it.kind == SettingsKind.SHELF_SHOWN })
    }

    @Test fun a_shelf_game_opens_like_a_pin() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(resumable = tetrisResumable)            // Tetris has a save, Mario none
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        state.selectHome { it is MainRow.Shelf && it.entry.game.path == tetris }; state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(9, runner.launched.single().resumeSlot)             // resumed from its save
        state.onForeground(); advanceUntilIdle()                         // back from the game
        state.selectHome { it is MainRow.Shelf && it.entry.game.path == mario }; state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals("Mario.gba", runner.launched[1].fileName)
        assertNull(runner.launched[1].resumeSlot)                        // played
    }

    @Test fun the_shelf_menu_offers_pin() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        val at = state.screen.value.homeRows.indexOfFirst { it is MainRow.Shelf }
        state.openContextMenu(at)                                        // a long-press on the shelf game
        assertEquals(ContextMenus.homeGameItems(pinned = false), state.screen.value.contextMenu?.items)
    }

    // A cold start on the Fold: no shelves until play time is read, then they come once, by it (Tetris, played 100 days
    // ago, is never in Not started). The scan dates the games at day 0; the read lands on day 100, so none is New.
    @Test fun shelves_wait_for_game_info() = runTest {
        val gate = CompletableDeferred<Unit>()
        val gameTime = object : GameTimeData by NoGameTime {
            override suspend fun byPath(): Map<String, GameTotal> { gate.await(); return mapOf(tetris to total(tetris, "Tetris", 60_000L)) }
        }
        var clock = 0L
        val state = state(MemorySettings(ContentRef("Home")), now = { clock }, gameTime = gameTime)
        state.onHomeLayout(FOLD)
        state.load(); advanceUntilIdle()
        clock = 100 * 86_400_000L
        assertTrue(state.shelfRows.isEmpty())                            // game info not read yet
        assertTrue(state.homeView.value.shelves.isEmpty())
        gate.complete(Unit); advanceUntilIdle()
        val notStarted = state.shelfRows.filter { it.shelf == HomeShelf.NOT_STARTED }.map { it.entry.game.path }.toSet()
        assertEquals(setOf(mario, mk), notStarted)
        assertEquals(listOf(tetris), state.shelfRows.filter { it.shelf == HomeShelf.MOST_PLAYED }.map { it.entry.game.path })   // played: Most played (first) has it
    }

    // A failed play time read is not a read: no shelves (every game would show as Not started) until one succeeds.
    @Test fun a_failed_play_time_read_shows_no_shelves_until_one_succeeds() = runTest {
        var fail = true
        val gameTime = object : GameTimeData by NoGameTime {
            override suspend fun byPath(): Map<String, GameTotal> { if (fail) throw IllegalStateException("db"); return mapOf(tetris to total(tetris, "Tetris", 60_000L)) }
        }
        var clock = 0L                                                   // scanned on day 0, so none is New on day 100
        val state = state(MemorySettings(ContentRef("Home")), now = { clock }, gameTime = gameTime)
        state.onHomeLayout(FOLD)
        state.load(); advanceUntilIdle()
        clock = 100 * 86_400_000L
        assertTrue(state.shelfRows.isEmpty())
        assertTrue(state.homeView.value.shelves.isEmpty())
        fail = false
        state.onForeground(); advanceUntilIdle()                         // the next read works
        assertEquals(listOf(tetris), state.shelfRows.filter { it.shelf == HomeShelf.MOST_PLAYED }.map { it.entry.game.path })   // played: Most played (first) has it
    }

    // A play time read that fails after one that worked keeps the last good times: Tetris stays in Pick up again
    // with its time, not back in Not started.
    @Test fun a_failed_play_time_read_keeps_the_last_good_times() = runTest {
        var fail = false
        val gameTime = object : GameTimeData by NoGameTime {
            override suspend fun byPath(): Map<String, GameTotal> { if (fail) throw IllegalStateException("db"); return mapOf(tetris to total(tetris, "Tetris", 60_000L)) }
        }
        var clock = 0L                                                   // scanned on day 0, so none is New on day 100
        val state = state(MemorySettings(ContentRef("Home")), now = { clock }, gameTime = gameTime)
        state.onHomeLayout(FOLD)
        state.load(); advanceUntilIdle()
        clock = 100 * 86_400_000L
        fail = true
        state.onForeground(); advanceUntilIdle()                         // this read fails
        assertEquals(listOf(tetris), state.shelfRows.filter { it.shelf == HomeShelf.MOST_PLAYED }.map { it.entry.game.path })   // played: Most played (first) has it
        assertEquals(60_000L, state.gameInfo.value[tetris]?.totalMs)
    }

    // RetroAchievements failing alone still lets the shelves show (play time read).
    @Test fun a_failed_ra_read_alone_still_shows_the_shelves() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = MemorySettings(ContentRef("Home")).apply { raUsername = "user"; raToken = "tok" }
        val store = FakeRaStore().apply { beforeList = { throw IllegalStateException("ra cache") } }   // not a RaStoreException: it escapes
        val controller = RaController(fakePlatform(store), settings, { null }, scope, now = { 0L })
        val gameTime = object : GameTimeData by NoGameTime {
            override suspend fun byPath(): Map<String, GameTotal> = mapOf(tetris to total(tetris, "Tetris", 60_000L))
        }
        var clock = 0L
        val state = AppState(AppDeps(settings, source, RecordingRunner(), NoopPicker(), achievements = controller, gameTime = gameTime,
            now = { clock }, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.onHomeLayout(FOLD)
        state.load(); advanceUntilIdle()
        clock = 100 * 86_400_000L
        state.onForeground(); advanceUntilIdle()
        assertEquals(listOf(tetris), state.shelfRows.filter { it.shelf == HomeShelf.MOST_PLAYED }.map { it.entry.game.path })   // played: Most played (first) has it
        assertEquals(setOf(mario, mk), state.shelfRows.filter { it.shelf == HomeShelf.NOT_STARTED }.map { it.entry.game.path }.toSet())
    }

    // Pinning a shelf game moves it to the pins; the focus goes with it.
    @Test fun pinning_a_shelf_game_keeps_its_focus() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData())
        state.load(); advanceUntilIdle()
        state.onHomeLayout(FOLD); advanceUntilIdle()
        val game = state.shelfRows.last().entry.game.path               // the last shelf game: no place lands on its pin
        state.selectHome { it is MainRow.Shelf && it.entry.game.path == game }
        choose(state, ContextKind.PIN); advanceUntilIdle()
        val focus = assertIs<MainRow.Pin>(state.homeFocus())
        assertEquals(game, focus.entry.game.path)
    }

    // The month's top game reaches the strip by its library name when it is still in the library.
    @Test fun the_top_game_reaches_the_strip_by_its_library_name() = runTest {
        val tops = listOf(total(tetris, "Tetris DX", 7_200_000L), total("/Roms/gone.gb", "Gone Game", 3_600_000L), total(mario, "Mario (USA)", 60_000L))
        val gameTime = HomeGameTime(WindowTotals(10_860_000L, tops.first(), tops))
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(tetris))), now = { 100 * 86_400_000L }, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        assertEquals(HomeStripMost("Tetris", "2h 0m"), state.strip.most)   // the library's "Tetris", not the tracker's "Tetris DX"
    }

    @Test fun stats_keep_their_values_while_a_new_computation_runs_and_show_dots_only_before_the_first() = runTest {
        val gameTime = HomeGameTime(WindowTotals(60_000L, total("/Roms/gone.gb", "Gone Game", 60_000L)))
        gameTime.gate = CompletableDeferred()
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(tetris))), now = { 0L }, gameTime = gameTime)
        state.load()
        assertEquals(HomeStrip("…", false, null, HomeStripMost("…", null)), state.strip)   // "…" before the first (signed out: "Sign in")
        gameTime.gate!!.complete(Unit); advanceUntilIdle()
        val first = state.strip
        assertEquals(HomeStripMost("Gone Game", "1m 0s"), first.most)    // not in the library: the tracker's name
        gameTime.gate = CompletableDeferred()
        gameTime.window = WindowTotals(0L, null)
        state.onForeground()
        assertEquals(first, state.strip)                                 // the old values while it runs
        gameTime.gate!!.complete(Unit); advanceUntilIdle()
        assertEquals(HomeStrip(NO_PLAY_YET, true, null, null), state.strip)   // nothing played: one line; signed out: Sign in
    }

    @Test fun a_played_games_unlock_in_the_window_counts_on_the_achievements_card() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = MemorySettings(ContentRef("Home")).apply { raUsername = "user"; raToken = "tok" }   // signed in (raEnabled off)
        val store = FakeRaStore()
        val hash = "a".repeat(32)
        // As GameActivity stores a played game's pointer: the parts of the path game time recorded (the session's gamePath).
        val ref = com.nxredux.mobile.storage.GamePath.split(tetris)!!
        store.put(RaPaths.game(hash), com.nxredux.mobile.achievements.RaJson.json.encodeToString(com.nxredux.mobile.achievements.RaGamePointer.serializer(),
            com.nxredux.mobile.achievements.RaGamePointer("GB", ref.sourceId, ref.relativeDir, ref.fileName, "Tetris")))
        store.put(RaPaths.sets(hash), setsJson(42, title = "Tetris", achievements = """{"ID":1,"Title":"First"},{"ID":2,"Title":"Second"}"""))
        val day = 86_400_000L
        val now = 100 * day
        store.put(RaPaths.session(42), """{"Success":true,"Unlocks":[{"ID":1,"When":${(now - day) / 1000}},{"ID":2,"When":${(now - 40 * day) / 1000}}]}""")   // one in the 5 weeks, one before
        val controller = RaController(fakePlatform(store), settings, { null }, scope, now = { now })
        val gameTime = HomeGameTime(WindowTotals(3_600_000L, total(tetris, "Tetris", 3_600_000L)), paths = setOf(tetris))
        val state = AppState(AppDeps(settings, source, RecordingRunner(), NoopPicker(), FakeUserData(recents = listOf(Recent(tetris))),
            achievements = controller, gameTime = gameTime, now = { now }, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        assertEquals("1", state.strip.achievements)
    }

    @Test fun a_held_right_on_the_last_item_of_a_pinned_row_stays_and_a_fresh_press_switches_tab() = runTest {
        val data = FakeUserData(recents = listOf(Recent(mk)), pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mario, "Mario")))
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(PORT)                                         // portrait: Tetris, Mario a row
        state.selectHome { it is MainRow.Pin && it.entry.game.path == tetris }
        state.onButton(NxButton.RIGHT)
        val last = state.screen.value.homeRows.lastIndex
        assertEquals(last, state.selection.value.index)                  // Mario, the row's last item
        state.onButton(NxButton.RIGHT, repeat = true)                    // held: stops at the edge
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)   // still on Home
        assertEquals(last, state.selection.value.index)
        state.onButton(NxButton.RIGHT)                                   // fresh: the next tab
        assertEquals(MenuCategory.GAMES, state.screen.value.menuTab)
        state.onButton(NxButton.L1)
        assertEquals(last, state.selection.value.index)                  // Home kept its place
    }

    @Test fun a_held_left_on_continue_stays_and_a_fresh_press_wraps_to_tools() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(tetris))))
        state.load(); advanceUntilIdle()
        state.onButton(NxButton.LEFT, repeat = true)
        assertEquals(0, state.selection.value.index)
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)   // still on Home
        state.onButton(NxButton.LEFT)
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(state.screen.value).category)
    }
    private fun TestScope.threeGamesTwoTools(): AppState {
        val pins = listOf(Shortcut(tetris, "Tetris"), Shortcut(mario, "Mario"), Shortcut(mk, "Mario Kart DS"))
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "CHEAT_DB\nSETTINGS" }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), FakeUserData(pins = pins),
            cheatDb = cheatDb(FakeCheatDbPlatform(), scope), privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
    }
    private fun AppState.homePin(): String = when (val r = screen.value.homeRows[selection.value.index]) {
        is MainRow.Pin -> r.entry.game.shownName
        is MainRow.PinnedTool -> r.row.kind.name
        else -> r::class.simpleName.orEmpty()
    }

    // Every pin is on Home whatever the frame, in the same order: every pinned game first, then the pinned tools.
    @Test fun every_pin_is_on_home_whatever_the_frame() = runTest {
        val state = threeGamesTwoTools(); state.load(); advanceUntilIdle()
        fun pins() = state.screen.value.homeRows.mapNotNull { (it as? MainRow.Pin)?.entry?.game?.shownName ?: (it as? MainRow.PinnedTool)?.row?.kind?.name }
        val expected = listOf("Tetris", "Mario", "Mario Kart DS", "CHEAT_DB", "SETTINGS")
        assertEquals(expected, pins())                                   // before Home reports its frame: the landscape stand-in
        state.onHomeLayout(LAND); assertEquals(expected, pins())
        state.onHomeLayout(PORT); assertEquals(expected, pins())
    }


    // A layout change keeps the focused tile by identity across orientation changes.
    @Test fun a_rotation_keeps_the_focused_tile() = runTest {
        val state = b2Home(games = 6, tools = 7); state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        state.selectHome { it is MainRow.Pin && it.entry.game.path == b2Path(4) }
        state.onHomeLayout(PORT); advanceUntilIdle()
        assertEquals(b2Path(4), assertIs<MainRow.Pin>(state.homeFocus()).entry.game.path)
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertEquals(b2Path(4), assertIs<MainRow.Pin>(state.homeFocus()).entry.game.path)
    }

    private val b2Path = { i: Int -> "/Roms/Game Boy Advance (GBA)/G$i.gba" }
    private val b2Source = FakeRomsSource(dirs = mapOf(
        "Home" to listOf("Roms"),
        "Home/Roms" to listOf("Game Boy Advance (GBA)"),
        "Home/Roms/Game Boy Advance (GBA)" to (1..6).map { "G$it.gba" },
    ))
    private val b2Apps = listOf(InstalledApp("a/A", "Alpha"), InstalledApp("b/B", "Beta"), InstalledApp("c/C", "Gamma"), InstalledApp("d/D", "Delta"), InstalledApp("e/E", "Epsilon"))

    /**
     * Home on six GBA games: [games] of them pinned (G1 first), [tools] of Cheats & Patches, Settings, Alpha, Beta,
     * Gamma, Delta, Epsilon pinned in that order (past 7, apps Extra 1, Extra 2… after them),
     * Continue on [recent] (null: Pick a game).
     */
    private fun TestScope.b2Home(
        games: Int, tools: Int, recent: Int? = null, runner: RecordingRunner = RecordingRunner(), hidden: Set<MenuCategory> = emptySet(),
        style: MenuStyle? = null,
    ): AppState {
        val apps = b2Apps + (1..(tools - 7).coerceAtLeast(0)).map { InstalledApp("x$it/X", "Extra $it") }
        val keys = (listOf("CHEAT_DB", "SETTINGS") + apps.map { "APP:${it.id}" }).take(tools)
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = keys.joinToString("\n") }
        val settings = MemorySettings(ContentRef("Home")).apply {
            toolApps = apps.map { it.id }; for (c in hidden) setTabShown(c, false)
            if (style != null) menuStyles = LIST_TABS + (MenuCategory.HOME to style)
        }
        val data = FakeUserData(recents = listOfNotNull(recent?.let { Recent(b2Path(it)) }), pins = (1..games).map { Shortcut(b2Path(it), "G$it") })
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return AppState(AppDeps(settings, b2Source, runner, NoopPicker(), data, launcher = FakeLauncher(apps),
            recents = RecentsRecorder(data, scope).also { runner.menu = it }, privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
    }

    private fun AppState.homeFocus(): MainRow = screen.value.homeRows[selection.value.index]


    // Six GBA games, none pinned or played: Not started picks 4. Grid Home shows what its board fits ([homeShelfCap]): 4
    // in portrait (two rows of 2) and on the large face (a row of 4), 3 on the wide face (a row of 3); List and Carousel
    // Home show 3 whatever the frame.
    @Test fun a_shelf_shows_four_on_grid_and_three_on_list_and_carousel() = runTest {
        val grid = b2Home(games = 0, tools = 0, style = MenuStyle.GRID); grid.load(); advanceUntilIdle()
        for ((f, n) in listOf(PORT to 4, LAND to 4, FOLD to 4)) {
            grid.onHomeLayout(f); advanceUntilIdle()
            assertEquals(listOf(HomeShelf.NOT_STARTED to n), grid.homeView.value.shelves, "grid $f")
            assertEquals(n, grid.shelfRows.size, "grid $f")
        }
        for (style in listOf(MenuStyle.LIST, MenuStyle.CAROUSEL)) {
            val state = b2Home(games = 0, tools = 0, style = style); state.load(); advanceUntilIdle()
            for (f in listOf(PORT, FOLD)) {
                state.onHomeLayout(f); advanceUntilIdle()
                assertEquals(3, state.shelfRows.size, "$style $f")
            }
        }
    }



    @Test fun tall_window_puts_the_pinned_tools_in_the_strip_after_the_games() = runTest {
        val state = b2Home(games = 1, tools = 7); state.load(); advanceUntilIdle()
        state.onHomeLayout(TALL); advanceUntilIdle()
        val rows = state.screen.value.homeRows
        assertEquals(MainRow.PickAGame, rows[0])
        assertIs<MainRow.Pin>(rows[1])
        val strip = rows.takeLastWhile(::homeStripRow)
        assertTrue(strip.last() is MainRow.MoreTools, "strip: $strip")   // seven tools: more than a tall window's places
        assertEquals(7, state.homeSheetTools().size)
    }

    // The view names the frame its rows were built for (none before the first report).
    @Test fun the_home_view_carries_the_frame_its_rows_were_built_for() = runTest {
        val state = b2Home(games = 3, tools = 2); state.load(); advanceUntilIdle()
        assertNull(state.homeView.value.frame)
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertEquals(LAND, state.homeView.value.frame)
        state.onHomeLayout(PORT); advanceUntilIdle()
        assertEquals(PORT, state.homeView.value.frame)
    }

    // A rebuild landing while the switcher is up publishes its own view; closing the switcher restores the older Home
    // rows, and their own view with them (frame, counts), not the newer one built meanwhile.
    @Test fun closing_the_switcher_restores_the_home_rows_own_view() = runTest {
        val state = b2Home(games = 3, tools = 7); state.load(); advanceUntilIdle()   // LAND (3 shelf items) vs PORT (4 shelf items)
        state.onHomeLayout(LAND); advanceUntilIdle()
        val landRows = state.screen.value.homeRows
        val landView = state.homeView.value
        state.openSwitcher(); advanceUntilIdle()
        assertIs<Screen.Switcher>(state.screen.value)
        state.onHomeLayout(PORT); advanceUntilIdle()                    // rebuilt for portrait off the menu
        assertEquals(PORT, state.homeView.value.frame)
        state.onButton(NxButton.B); advanceUntilIdle()
        assertEquals(landRows, state.screen.value.homeRows)              // the snapshot the switcher opened over
        assertEquals(landView, state.homeView.value)
        assertEquals(LAND, state.homeView.value.frame)
        state.onHomeLayout(PORT); advanceUntilIdle()                    // Home re-reports: the portrait rows swap in
        assertEquals(PORT, state.homeView.value.frame)
    }

    // A pinned tool sits in the tools strip after the grid: A opens the tool.
    @Test fun a_pinned_tool_tile_opens_its_tool() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val files = MemoryPrivateFiles().apply { this.files[ToolPins.FILE] = "GAME_TIME" }   // Game Tracker pinned on Home
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), NoopPicker(), FakeUserData(recents = listOf(Recent(tetris))),
            gameTime = HomeGameTime(), privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()
        val at = state.screen.value.homeRows.indexOfFirst { it is MainRow.PinnedTool }
        assertTrue(state.screen.value.homeRows.take(at).none(::homeStripRow))   // the strip's first square
        state.select(at); state.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.GameTime>(state.screen.value)
    }

    // Focus stays on the same pinned game across orientation changes, both on Home and when switching away and back.
    @Test fun a_rotation_keeps_focus_on_the_same_game() = runTest {
        val state = b2Home(games = 3, tools = 7); state.load(); advanceUntilIdle()
        val g1 = MainRow.Pin(state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().first { it.entry.game.path == b2Path(1) }.entry)
        state.onHomeLayout(TALL); advanceUntilIdle()
        assertEquals(1, state.screen.value.homeRows.indexOf(g1))
        state.select(1)
        state.onHomeLayout(PORT); advanceUntilIdle()
        assertEquals(1, state.screen.value.homeRows.indexOf(g1))
        assertEquals(g1, state.homeFocus())
        state.onButton(NxButton.R1)                                      // away from Home, rotated there, back
        state.onHomeLayout(LAND); advanceUntilIdle()
        state.onButton(NxButton.L1)
        assertEquals(g1, state.homeFocus())
        assertEquals(1, state.selection.value.index)
    }

    // Before Home's first report the rows are built on a stand-in frame; a move made then survives the
    // rebuild on the real frame, by identity.
    @Test fun the_first_layout_keeps_a_moved_selection() = runTest {
        val state = b2Home(games = 4, tools = 0, recent = 1); state.load(); advanceUntilIdle()
        state.onButton(NxButton.DOWN)                                    // Continue (G1) to the tile under it
        val moved = state.homeFocus()
        assertTrue(moved !is MainRow.Continue, "moved: $moved")
        state.onHomeLayout(LAND); advanceUntilIdle()
        assertEquals(moved, state.homeFocus())
        state.onHomeLayout(PORT); advanceUntilIdle()                     // the same rows on another board
        assertEquals(moved, state.homeFocus())
    }


    // A rotation keeps the focus on the same tool; one that moves behind the strip's +N lands on +N.
    @Test fun a_rotation_keeps_focus_on_the_same_tool() = runTest {
        val state = b2Home(games = 6, tools = 12); state.load(); advanceUntilIdle()
        state.onHomeLayout(LAND); advanceUntilIdle()                     // twelve places: every tool
        val delta = state.screen.value.homeRows.indexOfFirst { (it as? MainRow.PinnedTool)?.row?.label == "Delta" }
        assertTrue(delta >= 0)
        state.select(delta)
        state.onHomeLayout(FOLD); advanceUntilIdle()
        assertEquals("Delta", assertIs<MainRow.PinnedTool>(state.homeFocus()).row.label)
        state.onHomeLayout(TALL); advanceUntilIdle()                     // four places: Delta is behind +N
        assertIs<MainRow.MoreTools>(state.homeFocus())
    }

    // Minimal Home: A on the strip's +N opens the Pinned tools sheet at once, no folder fade first.
    @Test fun minimal_home_opens_more_tools_at_once() = runTest {
        val state = b2Home(games = 6, tools = 12, style = MenuStyle.MINIMAL); state.load(); advanceUntilIdle()
        state.onHomeLayout(TALL); advanceUntilIdle()
        val more = state.screen.value.homeRows.indexOfFirst { it is MainRow.MoreTools }
        assertTrue(more >= 0)
        state.select(more)
        state.onButton(NxButton.A)
        assertNull(state.minimalOpening.value)
        assertEquals(0, state.homeToolsSheet.value)
    }

    @Test fun a_taller_home_frame_keeps_all_pinned_tools_and_the_focus() = runTest {
        val state = b2Home(games = 6, tools = 12); state.load(); advanceUntilIdle()
        state.onHomeLayout(PORT); advanceUntilIdle()
        val target = state.screen.value.homeRows.indexOfFirst { (it as? MainRow.PinnedTool)?.row?.label == "Alpha" }
        state.select(target)
        val hidden = PORT.copy(h = PORT.h + 44f, titleHidden = true)
        state.onHomeLayout(hidden); advanceUntilIdle()
        assertEquals(hidden, state.homeView.value.frame)
        assertEquals(12, state.homeSheetTools().size)
        assertEquals("Alpha", assertIs<MainRow.PinnedTool>(state.homeFocus()).row.label)
    }

    // Unpinning a focused tool on the Tools tab clamps focus cleanly on Home when returning.
    @Test fun unpinning_a_tool_keeps_focus_valid_on_home() = runTest {
        val state = b2Home(games = 1, tools = 9); state.load(); advanceUntilIdle()
        state.onHomeLayout(PORT); advanceUntilIdle()
        val settingsIdx = state.screen.value.homeRows.indexOfFirst { (it as? MainRow.PinnedTool)?.row?.kind == ToolKind.SETTINGS }
        assertTrue(settingsIdx >= 0)
        state.select(settingsIdx)
        while (state.screen.value.menuTab != MenuCategory.TOOLS) state.onButton(NxButton.R1)
        state.select(state.screen.value.let { assertIs<Screen.Systems>(it) }.rows.indexOfFirst { it is MainRow.Tool && it.row.kind == ToolKind.SETTINGS })
        choose(state, ContextKind.UNPIN_TOOL); advanceUntilIdle()
        while (state.screen.value.menuTab != MenuCategory.HOME) state.onButton(NxButton.L1)   // back to Home
        assertEquals(8, state.homeSheetTools().size)
        assertTrue(homeStripRow(state.homeFocus()), "focus: ${state.homeFocus()}")
    }

    @Test fun a_failed_stats_read_on_foreground_keeps_the_stat_rows() = runTest {
        val gameTime = object : GameTimeData by NoGameTime {
            var calls = 0
            override suspend fun window(sinceMs: Long, nowMs: Long): WindowTotals {
                if (++calls >= 2) throw IllegalStateException("database gone")
                return WindowTotals(3_600_000L, total(tetris, "Tetris", 3_600_000L))
            }
        }
        val state = state(MemorySettings(ContentRef("Home")), data = FakeUserData(recents = listOf(Recent(tetris))), now = { 0L }, gameTime = gameTime)
        state.load(); advanceUntilIdle()
        val before = state.strip
        assertEquals("1h 0m", before.played)
        state.onForeground(); advanceUntilIdle()
        assertEquals(2, gameTime.calls)
        assertEquals(before, state.strip)
    }

    @Test fun launcher_group_and_android_games_show_only_with_a_launcher() = runTest {
        val none = state(MemorySettings(ContentRef("Home"))); none.load()
        none.openSettings(SettingsSection.SYSTEM)
        assertTrue(assertIs<Screen.Settings>(none.screen.value).rows.none { it.kind == SettingsKind.HOME_SCREEN })
        none.openSettings(SettingsSection.LIBRARY)
        assertTrue(assertIs<Screen.Settings>(none.screen.value).rows.none { it.kind == SettingsKind.ANDROID_GAMES })
        val with = state(MemorySettings(ContentRef("Home")), launcher = FakeLauncher(), gpuDrivers = FakeGpuDrivers()); with.load(); with.openSettingsMenu()
        val sections = listOf(SettingsSection.LIBRARY, SettingsSection.EMULATORS, SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU, SettingsSection.CONTROLS, SettingsSection.SYSTEM)
        assertEquals(sections, assertIs<Screen.SettingsMenu>(with.screen.value).sections)   // no Launcher category: its rows are on System and Library
        assertEquals(sections, with.settingsSections())   // the two-pane left pane lists the same
        with.openSettings(SettingsSection.SYSTEM)
        // System's options are one group (Player name, Pause when unfocused, Screen care, Use as home screen, Debug log), then About and Licenses.
        val sys = assertIs<Screen.Settings>(with.screen.value).rows
        assertEquals(listOf("About", "Licenses"), sys.filter { it.kind == SettingsKind.SECTION }.map { it.label })
        assertEquals(listOf(SettingsKind.PLAYER_NAME, SettingsKind.PAUSE_UNFOCUSED, SettingsKind.SCREEN_CARE, SettingsKind.HOME_SCREEN, SettingsKind.DEBUG_LOG), sys.take(5).map { it.kind })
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

    @Test fun launcher_page_toggles_the_home_screen() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A", "b/B") }
        val launcher = FakeLauncher()
        val state = state(settings, launcher = launcher)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        val page = assertIs<Screen.Settings>(state.screen.value)
        val at = rowIndex(state, SettingsKind.HOME_SCREEN)
        assertEquals(SettingsKind.SCREEN_CARE, page.rows[at - 1].kind)                         // right under Screen care, no group of its own
        assertEquals(SettingsRow(SettingsKind.HOME_SCREEN, "Use as home screen", "Off"), page.rows[at])
        state.select(at); state.onButton(NxButton.A)
        assertEquals(listOf(true), launcher.homeRequests)
        launcher.home = true; state.onLauncherChanged()                    // the role dialog came back
        assertEquals("On", libraryRow(state, SettingsKind.HOME_SCREEN).secondary)
        state.onButton(NxButton.A)
        assertEquals(listOf(true, false), launcher.homeRequests)
    }

    @Test fun a_refused_home_role_says_where_to_set_it() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), launcher = FakeLauncher())
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        state.onHomeRoleRefused()
        assertEquals("Set NX Redux as the home app in Android settings → Default apps", state.notice.value)
        assertEquals(SettingsSection.SYSTEM, assertIs<Screen.Settings>(state.screen.value).section)
    }

    @Test fun go_home_lands_on_the_first_tab() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), launcher = FakeLauncher(home = true))
        state.load()
        state.openTools()
        state.openSettings(SettingsSection.APPEARANCE)
        state.goHome()
        val menu = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(0, menu.tab)
        assertEquals(MenuCategory.HOME, menu.category)                   // Home is always the first tab
    }

    @Test fun go_home_from_default_emulators_after_a_change_rescans_then_lands_home() = runTest {
        val counting = CountingRomsSource(source)
        val settings = MemorySettings(ContentRef("Home"))
        val st = state(settings, counting, launcher = FakeLauncher(home = true))
        st.load()
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        st.onButton(NxButton.DOWN)
        st.padStep(NxButton.RIGHT)                                                              // GBA -> MGBA: the index no longer fits
        counting.calls.clear()
        st.goHome()
        assertTrue("listChildren:Home/Roms" in counting.calls)                                   // rescanned, as B would
        val menu = assertIs<Screen.Systems>(st.screen.value)
        assertEquals(MenuCategory.HOME, menu.category)
        counting.calls.clear()
        st.openSettings(SettingsSection.LIBRARY); st.back()                                      // the index fits now: no second scan
        assertTrue(counting.calls.isEmpty())
    }

    @Test fun go_home_from_an_unchanged_library_page_does_not_scan() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting, launcher = FakeLauncher(home = true))
        st.load()
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        counting.calls.clear()
        st.goHome()
        assertTrue(counting.calls.isEmpty())
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(st.screen.value).category)
    }

    @Test fun go_home_from_emulator_settings_over_a_changed_library_rescans() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting, launcher = FakeLauncher(home = true))
        st.load()
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        st.cycleDefaultTag("gba")                                                                // the index no longer fits
        st.openSettings(SettingsSection.EMULATORS)                                               // a tap on the left pane: no B, no rescan
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.EMULATORS }); st.onButton(NxButton.A)
        advanceUntilIdle()                                                                       // its rows build on deps.compute
        counting.calls.clear()
        st.goHome()
        assertTrue("listChildren:Home/Roms" in counting.calls)                                   // the reload B from Emulators makes
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(st.screen.value).category)
    }

    @Test fun go_home_during_the_library_rescan_stays_put() = runTest {
        val held = HeldSource(source)
        val st = state(MemorySettings(ContentRef("Home")), held, launcher = FakeLauncher(home = true))
        st.load()
        openLibraryOn(st, SettingsKind.RESCAN)
        held.hold = true
        st.onButton(NxButton.A)                                                                  // the counts row: rescan: not cancellable
        st.goHome()
        assertIs<Screen.Settings>(st.screen.value)                                               // the scan runs on
        held.gate.complete(Unit); runCurrent()
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(st.screen.value).section)   // and lands by itself
    }

    @Test fun go_home_from_the_switcher_applies_a_y_remove() = runTest {
        val data = FakeUserData(
            recents = listOf(Recent(tetris), Recent(mario)),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("GBA" to "Mario.gba") to ResumeInfo(9)),
        )
        val state = state(MemorySettings(ContentRef("Home")), data = data, launcher = FakeLauncher(home = true))
        state.load()
        state.onButton(NxButton.SELECT)
        state.onButton(NxButton.Y)
        state.onButton(NxButton.A)                                       // confirm: Tetris leaves recent.txt
        state.goHome()
        advanceUntilIdle()
        val after = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, after.category)
        assertEquals("Mario", assertIs<MainRow.Continue>(after.rows[0]).entry.game.shownName)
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
        assertEquals(listOf("All Apps", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    @Test fun go_home_waits_out_first_setup() = runTest {
        val state = state(MemorySettings(null), launcher = FakeLauncher(home = true))
        state.load()
        assertIs<Screen.PickFolder>(state.screen.value)
        state.goHome()
        assertIs<Screen.PickFolder>(state.screen.value)
    }

    private val alpha = InstalledApp("a/A", "Alpha")
    private val beta = InstalledApp("b/B", "Beta")

    /** Tools -> Apps: the app drawer. */
    private fun TestScope.openToolApps(state: AppState) {
        state.openTools()
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.APPS }); state.onButton(NxButton.A)
        testScheduler.advanceUntilIdle()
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
        assertEquals(listOf("All Apps", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
        openToolApps(state)
        val drawer = assertIs<Screen.ToolApps>(state.screen.value)
        assertEquals(AppPick.TOOLS, drawer.pick)
        assertEquals(listOf(ToolAppRow("a/A", "Alpha", false), ToolAppRow("b/B", "Beta", false)), drawer.apps)
        state.select(1); state.onButton(NxButton.A)                       // A opens Beta
        assertEquals(listOf("b/B"), launcher.launched)
        assertEquals(emptyList(), settings.toolApps)
        choose(state, ContextKind.ADD_TO_TOOLS)                           // Beta first
        assertEquals("Added to Tools", state.notice.value)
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
        assertEquals(listOf("All Apps", "Alpha", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    // Pin to Home from the drawer pins an app that is not in Tools; it opens from Home and unpins from the drawer again.
    @Test fun the_app_drawer_pins_an_app_on_home_without_tools() = runTest {
        val files = MemoryPrivateFiles()
        val settings = MemorySettings(ContentRef("Home"))
        val launcher = FakeLauncher(listOf(alpha, beta))
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = AppState(AppDeps(settings, source, RecordingRunner(), NoopPicker(), FakeUserData(), launcher = launcher,
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        openToolApps(state)
        state.select(1); choose(state, ContextKind.PIN_TOOL); advanceUntilIdle()
        assertEquals(listOf("APP:b/B"), state.toolPins)
        assertEquals(listOf(ContextKind.ADD_TO_TOOLS, ContextKind.UNPIN_TOOL), run { state.onButton(NxButton.MENU); menuKinds(state) })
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

    // An app tile in Tools offers Remove from Tools beside Pin; a built-in tool does not.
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
        assertEquals(listOf("All Apps", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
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

    private val gAlpha = InstalledApp("a/A", "Alpha", game = true)
    private val gBeta = InstalledApp("b/B", "Beta", game = false)
    private val gGamma = InstalledApp("g/G", "Gamma", game = true)

    /** Settings on Home with the Android console holding [ids] (in that order) and the onboarding question answered. */
    private fun androidSettings(vararg ids: String) = MemorySettings(ContentRef("Home")).apply { androidConsoleApps = ids.toList(); androidGamesAsked = true }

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
        assertEquals("All Apps", toolAppsTitle(AppPick.TOOLS)); assertEquals("Android games", toolAppsTitle(AppPick.GAMES))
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
        assertEquals(listOf("All Apps", "Alpha", "Beta", "Cheats & Patches", "NX Settings"), tools.map { it.label })
        assertEquals(ToolRow(ToolKind.APP, "Beta", null, appId = "b/B"), tools[2])
        state.select(2); state.onButton(NxButton.A)
        assertEquals(listOf("b/B"), launcher.launched)
    }

    @Test fun uninstalled_tool_app_is_skipped_but_kept() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A", "b/B") }
        val state = state(settings, launcher = FakeLauncher(listOf(alpha, beta)).apply { missing = setOf("a/A") })
        state.load()
        state.openTools()
        assertEquals(listOf("All Apps", "Beta", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
        assertEquals(listOf("a/A", "b/B"), settings.toolApps)
    }

    @Test fun an_app_pins_on_home_by_its_id() = runTest {
        val files = MemoryPrivateFiles()
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A", "b/B") }
        val launcher = FakeLauncher(listOf(alpha, beta))
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val state = AppState(AppDeps(settings, source, RecordingRunner(), NoopPicker(), FakeUserData(), launcher = launcher,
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
            AppDeps(androidSettings("a/A", "g/G"), androidSource, RecordingRunner(), NoopPicker(), launcher = FakeLauncher(listOf(gAlpha, gGamma)),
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
            AppDeps(androidSettings("a/A"), androidSource, RecordingRunner(), NoopPicker(), launcher = FakeLauncher(listOf(gAlpha)),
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
            AppDeps(androidSettings("a/A"), androidSource, RecordingRunner(), NoopPicker(), launcher = FakeLauncher(listOf(gAlpha)),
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
        assertEquals(listOf(ContextKind.PIN), menuKinds(state))
        state.onButton(NxButton.A)                                             // no idle wait: the notice clears itself
        assertEquals(listOf("a/A"), settings.androidPins)
        assertEquals(listOf(Shortcut(mk)), data.pins)                     // shortcuts.txt untouched
        assertEquals("Pinned", state.notice.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.UNPIN), menuKinds(state))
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
        assertEquals(listOf(ContextKind.UNPIN), menuKinds(state))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(emptyList(), settings.androidPins)
        assertEquals(listOf(Shortcut(mk)), data.pins)
        assertEquals(listOf("Mario Kart DS.nds"), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.fileName })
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

    // A restart during first setup's folder steps comes back to them (the home page, then the ROMs-folder offer), not
    // straight on to the onboarding steps.
    @Test fun a_restart_during_the_folder_steps_resumes_them() = runTest {
        val settings = freshInstall()
        val src = messyHome()
        val first = state(settings, src = src)
        first.load(); first.onButton(NxButton.A)
        first.setHome(ContentRef("M")); advanceUntilIdle()
        assertIs<Screen.FolderSummary>(first.screen.value)
        val again = state(settings, src = src)                             // the app killed and opened again
        again.load(); advanceUntilIdle()
        assertEquals(Recents.HOME, assertIs<Screen.FolderSummary>(again.screen.value).extraId)
        again.select(0); again.onButton(NxButton.A)                         // Move off
        again.select(again.selection.value.count - 1); again.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.AddFirstExtra>(again.screen.value)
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

    // First-launch tips: the main menu's on the main menu, then a game list's on a game list. A held button doesn't
    // answer them; Got it closes one for this launch, Don't show again (B) for good.
    @Test fun the_first_launch_tips_show_on_the_main_menu_then_on_a_game_list() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { mainMenuTipHidden = false; gameListTipHidden = false }
        val state = searchState(settings); runCurrent()
        assertEquals(FirstTip.MAIN_MENU, state.firstTip.value)
        state.onButton(NxButton.A); runCurrent()                               // a press from before: not an answer
        assertEquals(FirstTip.MAIN_MENU, state.firstTip.value)
        advanceTimeBy(ANDROID_ASK_GUARD_MILLIS + 1); runCurrent()
        state.onButton(NxButton.A); runCurrent()                               // Got it
        assertNull(state.firstTip.value)
        assertFalse(settings.mainMenuTipHidden)                                // shows again next launch
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" }); runCurrent()
        assertEquals(FirstTip.GAME_LIST, state.firstTip.value)
        advanceTimeBy(ANDROID_ASK_GUARD_MILLIS + 1); runCurrent()
        state.onButton(NxButton.B); runCurrent()                               // Don't show again
        assertNull(state.firstTip.value)
        assertTrue(settings.gameListTipHidden)
        state.back(); runCurrent()
        assertNull(state.firstTip.value)                                       // each once a launch
    }

    @Test fun a_hidden_tip_never_shows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { mainMenuTipHidden = true; gameListTipHidden = false }
        val state = searchState(settings); runCurrent()
        assertNull(state.firstTip.value)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" }); runCurrent()
        assertEquals(FirstTip.GAME_LIST, state.firstTip.value)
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
        AppState(AppDeps(settings, androidSource, RecordingRunner(), NoopPicker(), FakeUserData(), launcher = launcher,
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
        val state = AppState(AppDeps(settings, androidSource, RecordingRunner(), NoopPicker(), FakeUserData(), launcher = launcher,
            privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        assertEquals(listOf("b/B"), state.screen.value.homeRows.filterIsInstance<MainRow.PinnedTool>().map { it.row.appId })
        state.openTools()
        assertEquals(listOf("All Apps", "Beta", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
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
        assertEquals(listOf("All Apps", "Alpha", "Beta", "Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
    }

    private fun searchSource() = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Super Nintendo (SFC)", "Game Boy (GB)"),
            "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario World (USA).sfc", "Super Mario Kart (USA).sfc", "F-Zero (USA).sfc"),
            "Home/Roms/Game Boy (GB)" to listOf("Super Mario Land (World).gb", "Tetris (World).gb"),
        ),
    )

    @Test fun start_opens_the_search_prompt_and_a_confirms_it() = runTest {
        val runner = RecordingRunner()
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), runner, NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        assertTrue(state.canSearch)
        state.onButton(NxButton.START)
        assertEquals("", assertIs<Screen.Systems>(state.screen.value).search)
        assertTrue(state.textEntryOpen)
        state.onButton(NxButton.A)   // blank: the prompt stays
        assertEquals("", assertIs<Screen.Systems>(state.screen.value).search)
        state.searchDraft("tetris")
        state.onButton(NxButton.A)
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Search("tetris"), list.source)
        assertFalse(state.textEntryOpen)
        assertTrue(state.back())
        state.onButton(NxButton.START)   // prefilled with the last search
        assertEquals("tetris", assertIs<Screen.Systems>(state.screen.value).search)
    }

    @Test fun b_and_tab_keys_while_search_prompt_is_open() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        val tab = assertIs<Screen.Systems>(state.screen.value).tab
        state.onButton(NxButton.START)
        state.onButton(NxButton.R1); state.onButton(NxButton.RIGHT); state.onButton(NxButton.L1)
        val open = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(tab, open.tab)
        assertNotNull(open.search)
        state.selectTab((tab + 1) % open.tabs.size)   // a tap on a tab: ignored under the prompt
        assertEquals(tab, assertIs<Screen.Systems>(state.screen.value).tab)
        assertTrue(state.back())   // the Android back key: closes the prompt only
        assertNull(assertIs<Screen.Systems>(state.screen.value).search)
        state.onButton(NxButton.START)
        state.onButton(NxButton.B)
        assertNull(assertIs<Screen.Systems>(state.screen.value).search)
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun search_prompt_and_its_draft_survive_a_main_menu_rebuild() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.START)
        state.searchDraft("mar")
        state.onForeground(); advanceUntilIdle()   // rebuilds the rows (Continue may be new)
        assertEquals("mar", assertIs<Screen.Systems>(state.screen.value).search)
        state.onHomeLayout(LAND); advanceUntilIdle()   // a new frame rebuilds the Home tab
        assertEquals("mar", assertIs<Screen.Systems>(state.screen.value).search)
        state.onButton(NxButton.B)
        state.onForeground(); advanceUntilIdle()   // closed stays closed
        assertNull(assertIs<Screen.Systems>(state.screen.value).search)
    }

    @Test fun start_closes_the_open_search_prompt() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.START)
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).search)
        state.onButton(NxButton.START)
        assertNull(assertIs<Screen.Systems>(state.screen.value).search)
    }

    private fun TestScope.searchState(settings: MemorySettings = MemorySettings(ContentRef("Home"))) =
        AppState(AppDeps(settings, searchSource(), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler))).also { it.load() }

    // START (or the Search icon) in a game list searches that list's games alone.
    @Test fun start_inside_a_game_list_searches_that_list_only() = runTest {
        val state = searchState()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        state.onButton(NxButton.START)
        assertEquals("", assertIs<Screen.Games>(state.screen.value).search)
        assertTrue(state.textEntryOpen)
        state.onButton(NxButton.A)   // blank: the prompt stays
        assertEquals("", assertIs<Screen.Games>(state.screen.value).search)
        state.searchDraft("mario")
        state.onButton(NxButton.A)
        val results = assertIs<Screen.Games>(state.screen.value)
        val parent = assertIs<ListSource.Console>(assertIs<ListSource.Filtered>(results.source).parent)
        assertEquals("SFC", parent.system.tag)
        assertEquals(listOf("SFC", "SFC"), results.entries.map { it.system.tag })   // Super Mario Land (GB) is not in this list
        assertNull(results.search)
        assertFalse(state.textEntryOpen)
        state.onButton(NxButton.START)   // prefilled with the shown query; a new one searches the console again
        assertEquals("mario", assertIs<Screen.Games>(state.screen.value).search)
        state.searchDraft("zero")
        state.onButton(NxButton.A)
        val again = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Filtered(parent, "zero"), again.source)
        assertEquals(listOf("F-Zero"), again.entries.map { it.game.shownName.substringBefore(" (") })
    }

    @Test fun b_from_a_list_search_returns_to_the_list_on_the_game_it_had() = runTest {
        val state = searchState()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        val list = assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.START)
        assertTrue(state.back())   // the Android back key: closes the prompt only
        assertNull(assertIs<Screen.Games>(state.screen.value).search)
        state.onButton(NxButton.START); state.searchDraft("kart"); state.onButton(NxButton.A)
        val picked = assertIs<Screen.Games>(state.screen.value).entries.single()
        assertTrue(state.back())
        val back = assertIs<Screen.Games>(state.screen.value)
        assertEquals(list.source, back.source)
        assertEquals(picked.game.path, back.entries[state.selection.value.index].game.path)
        state.onButton(NxButton.DOWN)
        val row = state.selection.value.index
        state.onButton(NxButton.START); state.searchDraft("zelda"); state.onButton(NxButton.A)
        assertTrue(assertIs<Screen.Games>(state.screen.value).entries.isEmpty())   // "No results"
        assertTrue(state.back())
        assertEquals(list.source, assertIs<Screen.Games>(state.screen.value).source)
        assertEquals(row, state.selection.value.index)   // no game in the results: the row it was opened on
    }

    @Test fun a_search_result_list_cannot_be_searched_again_from_inside() = runTest {
        val state = searchState()
        state.showSearch("mario")
        val list = state.screen.value
        state.onButton(NxButton.START)
        state.openListSearch()
        assertSame(list, state.screen.value)
    }

    // The Layout dropdown sets the game list style and orientation for every game list.
    @Test fun the_layout_dropdown_sets_every_game_lists_style_and_orientation() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.LIST; gameListOrientation = MenuOrientation.HORIZONTAL }
        val state = searchState(settings)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        state.onButton(NxButton.DOWN)
        val row = state.selection.value.index
        state.toggleLayoutMenu()
        assertEquals(0, assertIs<Screen.Games>(state.screen.value).layoutMenu)   // on the layout in use
        state.onButton(NxButton.UP)
        assertEquals(0, assertIs<Screen.Games>(state.screen.value).layoutMenu)
        state.onButton(NxButton.DOWN)   // three wide: the row below
        assertEquals(3, assertIs<Screen.Games>(state.screen.value).layoutMenu)
        state.onButton(NxButton.A)   // Carousel, vertical left
        assertNull(assertIs<Screen.Games>(state.screen.value).layoutMenu)
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals(VerticalListAlignment.LEFT, settings.gameListVerticalAlignment)
        assertEquals(MenuOrientation.VERTICAL, state.currentOrientation())
        assertEquals(row, state.selection.value.index)   // the same game stays selected
        state.toggleLayoutMenu()
        assertEquals(3, assertIs<Screen.Games>(state.screen.value).layoutMenu)
        state.pickLayout(7)   // a tap on Backdrop, vertical right
        assertEquals(MenuStyle.BACKDROP, MenuStyles.drawnGameListStyle(settings.gameListStyle, settings.carouselArt))
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)
        state.toggleLayoutMenu()
        state.pickLayout(1)   // Grid: the orientation and alignment are kept for Carousel and Backdrop
        assertEquals(MenuStyle.GRID, settings.gameListStyle)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)
        state.toggleLayoutMenu()
        assertTrue(state.back())   // B closes the dropdown, not the list
        assertNull(assertIs<Screen.Games>(state.screen.value).layoutMenu)
        state.toggleLayoutMenu(); state.toggleLayoutMenu()   // the icon again closes it
        assertNull(assertIs<Screen.Games>(state.screen.value).layoutMenu)
    }

    // A game list Carousel draws its cut-out types as the Backdrop row and its card types as the Carousel row; the Backdrop
    // switch changes only the picture behind, never the drawing, its orientation or its row.
    @Test fun a_game_list_carousel_draws_by_art_type_and_the_backdrop_switch_never_moves_it() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; gameListOrientation = MenuOrientation.VERTICAL }
        val state = searchState(settings)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        for (art in CarouselArt.entries) {
            settings.carouselArt = art
            val drawn = if (art.card) MenuStyle.CAROUSEL else MenuStyle.BACKDROP
            for (backdrop in listOf(true, false)) {
                settings.gameListBackdrop = backdrop
                assertEquals(drawn, state.currentStyle(), "$art $backdrop")
                assertEquals(MenuOrientation.VERTICAL, state.currentOrientation(), "$art $backdrop")
                assertEquals(backdrop, PictureKind.BACKGROUND in state.picturesDrawn().getValue(MenuCategory.GAMES), "$art $backdrop")
            }
        }
        settings.carouselArt = CarouselArt.WHEEL
        assertEquals(MenuStyle.BACKDROP, state.currentStyle())
        settings.carouselArt = CarouselArt.LANDSCAPE
        assertEquals(MenuStyle.CAROUSEL, state.currentStyle())
    }

    // The screens read the art type and the Backdrop switch with Layouts' other art settings.
    @Test fun the_art_layout_carries_the_art_type_and_the_backdrop_switch() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { carouselArt = CarouselArt.LANDSCAPE; gameListBackdrop = false }
        val state = searchState(settings)
        assertEquals(CarouselArt.LANDSCAPE, state.artLayout.value.carousel)
        assertFalse(state.artLayout.value.picture)
        assertEquals(BackdropArt.BOX3D, state.artLayout.value.backdrop)
    }

    private fun layoutsLabels(state: AppState, section: SettingsSection = SettingsSection.LAYOUT_GAME_LISTS) = state.openLayoutsPage(section).map { it.label to it.secondary }

    @Test fun layouts_game_lists_carousel_has_orientation_art_type_and_backdrop_rows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL }
        val state = state(settings)
        state.load()
        assertEquals(
            listOf("Layout options" to "Show", "Details panel" to "Show", "Layout" to "Carousel", "Orientation" to "Horizontal", "Art type" to "3D box art", "Backdrop" to "On"),
            layoutsLabels(state),
        )
        settings.carouselArt = CarouselArt.SQUARE   // a card type: still a Carousel
        assertEquals("Carousel", layoutsLabels(state).first { it.first == "Layout" }.second)
        for (style in listOf(MenuStyle.LIST, MenuStyle.GRID, MenuStyle.MINIMAL)) {
            settings.gameListStyle = style
            val labels = layoutsLabels(state).map { it.first }
            assertTrue("Orientation" !in labels && "Art type" !in labels && "Backdrop" !in labels, "$style")
        }
    }

    @Test fun art_type_and_backdrop_rows_step_their_values_and_update_what_the_list_draws() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
        val a = state.selectLayoutsRow(SettingsKind.CAROUSEL_ART)
        val order = listOf("2D box art", "Wheel", "Mix", "Square art", "Landscape art", "Portrait art", "3D box art")
        assertEquals(order, List(7) { state.padStep(NxButton.RIGHT); state.layoutsRows()[a].secondary })
        state.padStep(NxButton.LEFT); assertEquals(CarouselArt.PORTRAIT, settings.carouselArt)
        assertEquals(CarouselArt.PORTRAIT, state.artLayout.value.carousel)   // the screens draw what the row says
        state.padStep(NxButton.RIGHT); assertEquals(CarouselArt.BOX3D, settings.carouselArt)
        val b = state.selectLayoutsRow(SettingsKind.GAME_LIST_BACKDROP)
        assertEquals("On", state.layoutsRows()[b].secondary)
        state.padStep(NxButton.RIGHT)
        assertFalse(settings.gameListBackdrop); assertFalse(state.artLayout.value.picture)
        assertEquals("Off", state.layoutsRows()[b].secondary)
        state.onButton(NxButton.A)
        assertTrue(settings.gameListBackdrop); assertTrue(state.artLayout.value.picture)
    }

    @Test fun the_game_list_style_row_cycles_list_grid_carousel_minimal_never_backdrop() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.LIST }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_GAME_LISTS)
        val i = state.selectLayoutsRow(SettingsKind.GAME_LIST_STYLE)
        assertEquals(listOf("Grid", "Carousel", "Minimal", "List"), List(4) { state.padStep(NxButton.RIGHT); state.layoutsRows().first { it.kind == SettingsKind.GAME_LIST_STYLE }.secondary })
        assertEquals(MenuStyle.LIST, settings.gameListStyle)
        assertTrue(i >= 0)
    }

    @Test fun reset_to_defaults_puts_back_carousel_3d_box_and_backdrop_on() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; carouselArt = CarouselArt.WHEEL; gameListBackdrop = false }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.lastIndex); state.onButton(NxButton.A); state.onButton(NxButton.A)   // asks, then Reset
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals(CarouselArt.BOX3D, settings.carouselArt)
        assertTrue(settings.gameListBackdrop)
        assertEquals(CarouselArt.BOX3D, state.artLayout.value.carousel); assertTrue(state.artLayout.value.picture)
    }

    // The Layout dropdown works on every main menu tab (Home, Consoles, Collections, Tools) and respects Layout options.
    @Test fun the_layout_dropdown_switches_every_main_menu_tabs_layout() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = emptyMap(); gameListLayoutOptions = true }
        val state = searchState(settings)
        // Home: default Minimal (index 3) -> Carousel (index 2) via d-pad, then List (index 0) via tap.
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        state.toggleLayoutMenu()
        assertEquals(3, assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        state.onButton(NxButton.R1)   // tab switching blocked while dropdown is open
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        state.openSearch()            // search blocked while dropdown is open
        assertNull(assertIs<Screen.Systems>(state.screen.value).search)
        state.onButton(NxButton.UP)   // one row: UP stays
        assertEquals(3, assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        state.onButton(NxButton.LEFT)
        assertEquals(2, assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        state.onButton(NxButton.A)    // Carousel
        assertNull(assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        assertEquals(MenuStyle.CAROUSEL, settings.menuStyles[MenuCategory.HOME])
        assertEquals(MenuStyle.CAROUSEL, state.currentStyle())
        state.toggleLayoutMenu()
        assertEquals(2, assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        state.pickLayout(0)           // List
        assertEquals(MenuStyle.LIST, settings.menuStyles[MenuCategory.HOME])
        // Consoles: Carousel -> Carousel, vertical (index 3), then B dismisses without changing.
        val consolesIdx = assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES }
        state.selectTab(consolesIdx)
        state.toggleLayoutMenu()
        assertEquals(2, assertIs<Screen.Systems>(state.screen.value).layoutMenu)   // default Carousel horizontal
        state.onButton(NxButton.RIGHT)
        assertEquals(3, assertIs<Screen.Systems>(state.screen.value).layoutMenu)   // Carousel, vertical
        state.onButton(NxButton.A)
        assertEquals(MenuStyle.CAROUSEL, settings.menuStyles[MenuCategory.CONSOLES])
        assertEquals(MenuOrientation.VERTICAL, settings.menuOrientations[MenuCategory.CONSOLES])
        assertEquals(MenuOrientation.VERTICAL, state.currentOrientation())
        state.toggleLayoutMenu()
        assertTrue(state.back())
        assertNull(assertIs<Screen.Systems>(state.screen.value).layoutMenu)
        // Layout options off: dropdown does not open on main tabs either.
        settings.gameListLayoutOptions = false
        state.toggleLayoutMenu()
        assertNull(assertIs<Screen.Systems>(state.screen.value).layoutMenu)
    }

    @Test fun search_lists_matches_across_consoles_and_a_launches() = runTest {
        val runner = RecordingRunner()
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), runner, NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        assertIs<Screen.Systems>(state.screen.value)
        state.showSearch("  mario ")
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Search("mario"), list.source)
        assertEquals("Search: mario", list.source.title)
        assertEquals("mario", state.lastSearch)
        assertEquals(setOf("SFC", "GB"), list.entries.map { it.system.tag }.toSet())
        assertEquals(3, list.entries.size)
        state.onButton(NxButton.A)
        assertEquals(1, runner.launched.size)
        assertEquals(list.entries[0].system.tag, runner.launched[0].systemTag)
    }

    @Test fun search_with_no_matches_shows_an_empty_list_and_b_returns_to_the_row() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.R1); state.onButton(NxButton.R1)   // another tab than the first (Consoles, past Games)
        val before = assertIs<Screen.Systems>(state.screen.value)
        state.onButton(NxButton.DOWN)
        val row = state.selection.value.index
        state.showSearch("zelda")
        val list = assertIs<Screen.Games>(state.screen.value)
        assertTrue(list.entries.isEmpty())
        assertTrue(state.back())
        val after = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(before.category, after.category)
        assertEquals(row, state.selection.value.index)
    }

    @Test fun a_blank_search_does_nothing() = runTest {
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), NoopPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        val menu = state.screen.value
        state.showSearch("   ")
        assertSame(menu, state.screen.value)
        assertEquals("", state.lastSearch)
    }

    // --- The main menu on the second screen: dual mode ---

    private fun bigSource() = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms", "Collections"),
            "Home/Roms" to listOf("Nintendo DS (NDS)", "Game Boy (GB)", "Game Boy Advance (GBA)"),
            "Home/Roms/Nintendo DS (NDS)" to listOf("Mario Kart DS.nds"),
            "Home/Roms/Game Boy (GB)" to listOf("Alleyway.gb", "Tetris.gb", "Wario Land.gb"),
            "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
            "Home/Collections" to listOf("RPGs.txt", "Zeta.txt"),
        ),
        texts = mapOf("Home/Collections/RPGs.txt" to "/Roms/Game Boy (GB)/Tetris.gb\n/Roms/Game Boy (GB)/Wario Land.gb\n", "Home/Collections/Zeta.txt" to "/Roms/Game Boy (GB)/Alleyway.gb\n"),
    )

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

    private fun AppState.selectConsole(tag: String) =
        select(assertIs<Screen.Systems>(screen.value).rows.indexOfFirst { it is MainRow.System && it.system.tag == tag })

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
    private fun AppState.openConsolesTab() = selectTab(assertIs<Screen.Systems>(screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })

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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), NoopPicker(), ownKeyboard = true, pasteText = { "te\ntris" }, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler))).also { it.load() }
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

/** The consoles on the main menu (every tab). */
private val Screen.Systems.systems: List<SystemFolder> get() = tabs.flatMap { it.rows }.flatMap { (it as? MainRow.System)?.systems.orEmpty() }   // a merged row: each of its systems

/** The main menu on the Tools tab: its tools. */
private fun Screen.toolRows(): List<ToolRow> =
    assertIs<Screen.Systems>(this).also { assertEquals(MenuCategory.TOOLS, it.category) }.rows.map { (it as MainRow.Tool).row }

/** The main menu's Collections tab rows (it opens that tab). */
private fun AppState.collectionRows(): List<MainRow> {
    openCollectionsTab()
    return assertIs<Screen.Systems>(screen.value).rows
}

/** The main menu on the Collections tab: its names. */
private fun Screen.collectionNames(): List<String> =
    assertIs<Screen.Systems>(this).also { assertEquals(MenuCategory.COLLECTIONS, it.category) }.rows.map { (it as MainRow.Collection).name }

/** On the main menu: shows the Consoles tab (a tap on it). */
private fun AppState.onConsoles() {
    selectTab(assertIs<Screen.Systems>(screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
    assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(screen.value).category)
}

/** On the main menu: shows the Collections tab (a tap on it) and returns its names. */
private fun AppState.openCollectionsTab(): List<String> {
    selectTab(assertIs<Screen.Systems>(screen.value).tabs.indexOfFirst { it.category == MenuCategory.COLLECTIONS })
    return screen.value.collectionNames()
}
private val Screen.Games.games: List<GameEntry> get() = entries.map { it.game }
private val Screen.Games.system: SystemFolder get() = (source as ListSource.Console).system

/** Game time that only answers the reads the menu makes (empty); every other call is a test bug. */
private object NoGameTime : GameTimeData {
    override suspend fun totals(): List<GameTotal> = error("unused")
    override suspend fun grandTotal(): Long = error("unused")
    override suspend fun members(target: Long): List<GameTotal> = error("unused")
    override suspend fun sessions(target: Long): com.nxredux.mobile.gametime.GameSessions = error("unused")
    override suspend fun mergeCandidates(target: Long): List<GameTotal> = error("unused")
    override suspend fun merge(from: Long, into: Long, name: String): Unit = error("unused")
    override suspend fun unmerge(gameId: Long): Unit = error("unused")
    override suspend fun delete(target: Long): Unit = error("unused")
    override suspend fun byPath(): Map<String, GameTotal> = emptyMap()
    override suspend fun window(sinceMs: Long, nowMs: Long): WindowTotals = WindowTotals(0L, null)
    override suspend fun playedPaths(sinceMs: Long, nowMs: Long): Set<String> = emptySet()
    override suspend fun renamePaths(map: Map<String, String>): Unit = error("unused")
}
