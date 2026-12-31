package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.FakeRaHasher
import com.nxredux.mobile.achievements.FakeRaHttp
import com.nxredux.mobile.achievements.FakeRaStore
import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.achievements.RaGamePointer
import com.nxredux.mobile.achievements.RaGamePointers
import com.nxredux.mobile.achievements.RaHomeTree
import com.nxredux.mobile.achievements.RaPaths
import com.nxredux.mobile.achievements.fakePlatform
import com.nxredux.mobile.achievements.setsJson
import com.nxredux.mobile.cheats.db.*
import com.nxredux.mobile.gametime.FixedOffsetCalendar
import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.gametime.LocalCalendar
import com.nxredux.mobile.gpudriver.GpuDriverChoice
import com.nxredux.mobile.gpudriver.GpuDriverStore
import com.nxredux.mobile.launcher.AppLauncher
import com.nxredux.mobile.launcher.InstalledApp
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.LibraryIndex
import com.nxredux.mobile.library.LibraryScanner
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.Sidecars
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.SwitcherHandOver
import com.nxredux.mobile.settings.AccentPreset
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GameRumble
import com.nxredux.mobile.settings.InfoElement
import com.nxredux.mobile.settings.InfoKey
import com.nxredux.mobile.settings.InfoPage
import com.nxredux.mobile.settings.MemoryAppSettings
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.PadTheme
import com.nxredux.mobile.settings.SaveTransfer
import com.nxredux.mobile.settings.SecondaryAccent
import com.nxredux.mobile.settings.Sources
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.storage.AllFilesAccess
import com.nxredux.mobile.storage.AutoSlotGate
import com.nxredux.mobile.storage.FakeLocalFiles
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.LibraryIndexStore
import com.nxredux.mobile.storage.LocalFiles
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.MemorySidecarStore
import com.nxredux.mobile.storage.NoUserData
import com.nxredux.mobile.storage.NotificationAccess
import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.RecentsRecorder
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.ToolPins
import com.nxredux.mobile.storage.UserDataStore
import com.nxredux.mobile.ui.components.NxSettingRow
import com.nxredux.mobile.ui.components.nxSettingRowTap
import com.nxredux.mobile.ui.components.nxTap
import com.nxredux.mobile.ui.layouts.HomeFrame
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineScope

/**
 * What the AppState test classes share: the settings and the library a test starts from, and the builders and steps
 * more than one of them uses. A base class and not top-level functions because [source] is one per test: tests change
 * it, and [state] scans it unless told otherwise.
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class AppStateRig {
    // Pinned to List: the walks below step Consoles, Collections and Tools as lists; Home to Grid.
    // The real defaults (a missing tab is its MenuStyles.defaultStyleOf) are tested with menuStyles = emptyMap() ([freshSettings]).
    internal class MemorySettings(treeRef: ContentRef? = null) :
        MemoryAppSettings(treeRef, menuStyles = LIST_TABS, gameListStyle = MenuStyle.LIST) {
        override var androidKeyboard = false
        override var skinTweaks = ""
        override var overlayTweaks = ""
        override var playerName = ""
        override var saveOnQuit = true
        override var aResumes = true
        override var mainMenuTipHidden = true   // the first-launch tips: hidden unless a test turns them on
        override var gameListTipHidden = true
        override var showGamesTab = true
        override var gpuDriver = GpuDriverChoice.SYSTEM
        override var gpuDriverCrashes: String? = null
    }

    /** The RetroAchievements page with the highlight on Achievements (it opens on Profile, the row above), where these tests count their rows from. */
    internal fun openRa(state: AppState) {
        state.openTools()
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.RETRO_ACHIEVEMENTS })
        state.openSelected()
        if (state.screen.value is Screen.RetroAchievements && state.selection.value.index == RaAction.entries.indexOf(RaAction.PROFILE)) {
            state.select(RaAction.entries.indexOf(RaAction.ACHIEVEMENTS))
        }
    }

    /** [openRa], then its Settings page: two rows below Achievements. */
    internal fun openRaSettings(state: AppState) {
        openRa(state); state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.openSelected()
    }

    internal val loose = ExtraFolder(Sources.idFor("Loose", ContentRef("sd/Loose")), ContentRef("sd/Loose"))

    internal fun menuKinds(state: AppState) = state.screen.value.contextMenu?.items?.map { it.kind } ?: emptyList()

    /** Steps an already-open context menu (across tabs when tabbed) to [kind] and presses A. */
    internal fun pickOpenMenu(state: AppState, kind: ContextKind) {
        val menu = assertNotNull(state.screen.value.contextMenu)
        val at = menu.items.indexOfFirst { it.kind == kind }
        assertTrue(at >= 0, "no $kind in ${menu.items.map { it.kind }}")
        val tabs = contextMenuTabs(menu.items)
        if (tabs.size > 1) {
            val targetTab = tabs.indexOfFirst { at in it.indices }
            val startTab = tabs.indexOfFirst { menu.index in it.indices }.coerceAtLeast(0)
            repeat((targetTab - startTab + tabs.size) % tabs.size) { state.onButton(NxButton.RIGHT) }
            val inTab = tabs[targetTab].indices
            val startLocal = inTab.indexOf(state.screen.value.contextMenu!!.index)
            val targetLocal = inTab.indexOf(at)
            repeat((targetLocal - startLocal + inTab.size) % inTab.size) { state.onButton(NxButton.DOWN) }
        } else {
            val start = menu.index
            repeat((at - start + menu.items.size) % menu.items.size) { state.onButton(NxButton.DOWN) }
        }
        state.onButton(NxButton.A)
    }

    /** Opens the context menu on the highlighted row and presses A on [kind]. */
    internal fun choose(state: AppState, kind: ContextKind) {
        state.onButton(NxButton.MENU)
        pickOpenMenu(state, kind)
    }

    /** Apps -> Settings -> Library -> Unassigned games: a list the main menu does not carry. */
    internal fun openUnassigned(state: AppState) {
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(rows.indexOfFirst { it.kind == SettingsKind.UNASSIGNED }); state.openSelected()
        assertTrue(assertIs<Screen.Games>(state.screen.value).system.unassigned)
    }

    internal val source = FakeRomsSource(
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
    internal fun freshInstall() = MemorySettings().apply { onboardingDone = null }

    /** The welcome's Get started: on to the folder steps. */
    internal fun AppState.getStarted() {
        assertEquals(OnboardingStep.WELCOME, assertIs<Screen.Onboarding>(screen.value).step)
        onButton(NxButton.A)
    }

    /** A home whose only game is a beta, never suggested: nothing to suggest, so a first run shows Pick a game. */
    internal fun nothingToSuggest() = FakeRomsSource(mapOf(
        "Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris (Beta).gb"),
    ))

    internal fun messyHome() = FakeRomsSource(
        dirs = mapOf(
            "M" to listOf("Roms", "Games"), "M/Roms" to listOf("Game Boy (GB)"), "M/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "M/Games" to listOf("Kirby.gba", "notes.txt"),
        ),
        bytes = mapOf("M/Games/Kirby.gba" to ByteArray(4)),
    )

    /** The page holding [kind]'s row: Default emulators for the tags, Emulators and Second screen for theirs, else Library. */
    internal fun libraryPageOf(kind: SettingsKind): SettingsSection = when (kind) {
        SettingsKind.DEFAULT_TAG -> SettingsSection.DEFAULT_EMULATORS
        SettingsKind.EMULATORS, SettingsKind.DEFAULTS -> SettingsSection.EMULATORS
        SettingsKind.SECOND_SCREEN_ENABLE, SettingsKind.BOTTOM_SCREEN -> SettingsSection.SECOND_SCREEN
        else -> SettingsSection.LIBRARY
    }

    /** Settings -> Library or Emulators (or a sub-page) with [kind]'s row selected; returns its index. */
    internal fun openLibraryOn(st: AppState, kind: SettingsKind): Int {
        st.openSettings(libraryPageOf(kind))
        val row = assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == kind }
        st.select(row)
        return row
    }

    /** The Library page's game count ("3 games"), from its first row's "<n> games · <m> consoles" label. */
    internal fun gamesLine(st: AppState): String {
        val s = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.LIBRARY, s.section)
        assertEquals(SettingsKind.RESCAN, s.rows[0].kind)
        return s.rows[0].label.substringBefore(" · ")
    }

    internal fun stateWith(userData: FakeUserData, runner: RecordingRunner, scope: CoroutineScope, handOver: SwitcherHandOver? = null) =
        AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, RecordingPicker(), userData, recents = RecentsRecorder(userData, scope).also { runner.menu = it }, compute = scope.coroutineContext[ContinuationInterceptor]!!, switcherHandOver = handOver), scope)

    internal fun ndsList(settings: MemorySettings, runner: RecordingRunner, scope: CoroutineScope, save: Boolean = true, slot: Int = 9): AppState {
        val fake = FakeUserData(resumable = if (save) mapOf(("NDS" to "Mario Kart DS.nds") to ResumeInfo(slot, "file:///p.bmp")) else emptyMap())
        val data = AutoSlotGate(fake) { settings.saveOnQuit }
        val state = AppState(AppDeps(settings, source, runner, RecordingPicker(), data, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "NDS" })
        return state
    }

    internal fun slowState(data: SlowUserData, runner: RecordingRunner, scope: CoroutineScope) =
        AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, RecordingPicker(), data, recents = RecentsRecorder(data, scope).also { runner.menu = it }, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)

    internal val tetrisResumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9))

    internal fun TestScope.state(settings: MemorySettings, src: RomsSource = source, picker: RecordingPicker = RecordingPicker(), runner: RecordingRunner = RecordingRunner(), data: UserDataStore = NoUserData, store: LibraryIndexStore = MemoryLibraryIndexStore(), now: (() -> Long)? = null, gameTime: GameTimeData? = null, calendar: LocalCalendar = FixedOffsetCalendar(), launcher: AppLauncher? = null, rumblePreview: (GameRumble) -> Unit = {}, skinEditor: SkinEditorLauncher? = null, saveTransfer: SaveTransfer? = null, allFiles: AllFilesAccess? = null, mic: com.nxredux.mobile.runner.MicAccess? = null, localFiles: LocalFiles? = null, notifications: NotificationAccess? = null, builtInSecond: () -> Boolean = { false }, ownKeyboard: Boolean = false, onSecond: () -> Boolean = { false }, topFacts: TopFactsPlatform? = null, linkRomCache: com.nxredux.mobile.netplay.cablelink.LinkRomCache? = null, gpuDrivers: GpuDriverStore? = null, biosIntake: com.nxredux.mobile.bios.BiosIntake? = null, screenRotates: () -> Boolean = { true }, windowPx: () -> Pair<Int, Int>? = { null }, n3dsDownloadPlay: Boolean = false, ndsDownloadPlay: Boolean = false) =
        AppState(AppDeps(settings, src, runner, picker, data, n3dsDownloadPlay = n3dsDownloadPlay, ndsDownloadPlay = ndsDownloadPlay, gpuDrivers = gpuDrivers, topFacts = topFacts, ownKeyboard = ownKeyboard, promptOnSecondDisplay = onSecond, recents = RecentsRecorder(data, CoroutineScope(UnconfinedTestDispatcher(testScheduler))).also { runner.menu = it }, indexStore = store, now = now, gameTime = gameTime, compute = UnconfinedTestDispatcher(testScheduler), calendar = calendar, launcher = launcher, rumblePreview = rumblePreview, skinEditor = skinEditor, saveTransfer = saveTransfer, biosIntake = biosIntake, allFilesAccess = allFiles, micAccess = mic, linkRomCache = linkRomCache, localFiles = localFiles, notificationAccess = notifications, builtInSecondScreen = builtInSecond, screenRotates = screenRotates, windowPx = windowPx), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

    /** What a scan of [src] for [settings] stores, built without an AppState (so without the skeleton). */
    internal suspend fun scannedIndex(settings: MemorySettings, src: RomsSource = source): LibraryIndex =
        LibraryScanner(src, Sidecars(src, MemorySidecarStore()) { settings.treeRef }).scan(settings.treeRef!!, settings.extraFolders, settings.defaultTags)

    internal fun List<String>.listings() = filter { it.startsWith("listChildren:") }

    internal fun libraryRow(st: AppState, kind: SettingsKind) = assertIs<Screen.Settings>(st.screen.value).rows.first { it.kind == kind }

    /** The open Settings page's first [kind] row's index. */
    internal fun rowIndex(st: AppState, kind: SettingsKind) = assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == kind }.also { assertTrue(it >= 0, "no $kind") }

    /** The open Settings page's rows the selection lands on, by kind (Library's group labels and gaps left out). */
    internal fun selectableKinds(st: AppState) = assertIs<Screen.Settings>(st.screen.value).rows.filter { it.selectable }.map { it.kind }

    internal fun pickRow(st: AppState, label: String) {
        val s = assertIs<Screen.FilePicker>(st.screen.value)
        val at = s.rows.indexOfFirst { it.label == label }
        assertTrue(at >= 0, "no $label in ${s.rows.map { it.label }}")
        st.select(at); st.onButton(NxButton.A)
    }

    internal fun localFiles() = FakeLocalFiles(dirs = listOf("/storage/emulated/0/NXRedux", "/storage/emulated/0/Loose"))

    internal val tree = "content://com.android.externalstorage.documents/tree/"
    internal val fileHome = FileRefs.of("/storage/emulated/0/NXRedux")

    /** [fileHome] with one GB game and a Loose folder beside it, keyed as FileRomsSource's refs are. */
    internal fun fileSource(extra: Map<String, List<String>> = emptyMap()) = FakeRomsSource(
        dirs = mapOf(
            fileHome.value to listOf("Roms"),
            "${fileHome.value}/Roms" to listOf("Game Boy (GB)"),
            "${fileHome.value}/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "file:///storage/emulated/0/Loose" to listOf("Kirby.gba"),
        ) + extra,
    )

    internal fun gbHome(vararg files: String) = FakeRomsSource(
        dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to files.toList()),
    )

    internal val goneError = "Could not find Gone.gb. If it was moved or deleted, use Rescan in Settings → Library."

    internal fun cheatDb(fake: FakeCheatDbPlatform, scope: CoroutineScope) = CheatDbController(fake, setOf("N64"), scope, now = { 7L })

    internal fun stateWithTools(fake: FakeCheatDbPlatform, scope: CoroutineScope, settings: MemorySettings = MemorySettings(ContentRef("Home"))): AppState =
        AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), FakeUserData(), cheatDb = cheatDb(fake, scope), compute = scope.coroutineContext[ContinuationInterceptor]!!), scope).also { it.load() }

    internal fun AppState.category() = assertIs<Screen.Systems>(screen.value).category


    /** A tap on row [i] as every list draws it ([nxTap]): [opens] is the list's [LocalNxTapOpens] for it (false in game lists). */
    internal fun tap(state: AppState, i: Int, opens: Boolean = true) =
        nxTap(i, i == state.selection.value.index, opens, state::select) { state.openSelected() }

    /** Every screen [state] shows from now on, in order (an unconfined collector sees each one). */
    internal fun TestScope.screenLog(state: AppState): List<Screen> {
        val log = mutableListOf<Screen>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.screen.collect { log += it } }
        return log
    }

    /** The Tools setup plus an achievements controller on fakes (no cheat DB controller). */
    internal fun TestScope.raFixture(
        home: RaHomeTree? = null, index: LibraryIndex? = null, hasher: FakeRaHasher = FakeRaHasher(), roms: FakeRomsSource = source, ownKeyboard: Boolean = false,
        store: FakeRaStore = FakeRaStore(), settings: MemorySettings = MemorySettings(ContentRef("Home")),   // a home, so the main menu (and its Apps tab) is built
        files: PrivateFiles = MemoryPrivateFiles(), log: (String) -> Unit = {}, launcher: AppLauncher? = null,
        userData: UserDataStore = NoUserData,
    ): RaFixture {
        val http = FakeRaHttp()
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val controller = RaController(if (home == null) fakePlatform(store, http, hasher) else fakePlatform(store, http, hasher, home = home), settings, { index }, scope, now = { 0L })
        val deps = AppDeps(settings, roms, RecordingRunner(), RecordingPicker(), userData, achievements = controller, ownKeyboard = ownKeyboard, compute = UnconfinedTestDispatcher(testScheduler), privateFiles = files, log = log, launcher = launcher)
        return RaFixture(AppState(deps, scope).also { it.load() }, store, http, controller, hasher)
    }
    internal fun TestScope.stateWithAchievements(): Pair<AppState, FakeRaStore> = raFixture().let { it.state to it.store }

    /** A fixture signed in as "me" with Tetris.gb's two achievements cached, the game info read. */
    internal fun TestScope.panelFixture(signedIn: Boolean = true, index: LibraryIndex? = null, hasher: FakeRaHasher = FakeRaHasher(), roms: FakeRomsSource = source, launcher: AppLauncher? = null, settings: MemorySettings = MemorySettings(ContentRef("Home")), userData: UserDataStore = NoUserData): RaFixture {
        val f = raFixture(index = index, hasher = hasher, roms = roms, launcher = launcher, settings = settings, userData = userData)
        if (signedIn) { f.state.settings.raUsername = "me"; f.state.settings.raToken = "t" }
        val hash = "a".repeat(32)
        f.store.put(RaPaths.sets(hash), setsJson(1, title = "Tetris", achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"},{"ID":2,"Title":"Second","Points":10,"BadgeName":"2"}"""))
        kotlinx.coroutines.runBlocking { RaGamePointers.write(f.store, hash, RaGamePointer("GB", "home", "Roms/Game Boy (GB)", "Tetris.gb", "Tetris")) }
        f.state.onForeground(); advanceUntilIdle()   // reads the game info (and the panel's hashes) again
        return f
    }

    internal fun AppState.raSettings(): Screen.RaSettings = assertIs<Screen.RaSettings>(screen.value)

    internal val tetris = "/Roms/Game Boy (GB)/Tetris.gb"
    internal val mario = "/Roms/Game Boy Advance (GBA)/Mario.gba"
    internal val mk = "/Roms/Nintendo DS (NDS)/Mario Kart DS.nds"

    /**
     * A home with a Collections folder holding RPGs (Mario Kart) and an empty Racing; [broken] adds a Broken.txt that
     * lists but gives no text (a failed read).
     */
    internal fun sourceWithCollections(broken: Boolean = false) = FakeRomsSource(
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
    internal fun rowKinds(state: AppState) = assertIs<Screen.Systems>(state.screen.value).tabs.flatMap { tab ->
        when (tab.category) {
            MenuCategory.HOME -> tab.rows.filterIsInstance<MainRow.Pin>().map { "pin:${it.entry.game.shownName}" }
            MenuCategory.COLLECTIONS -> listOf("collections")
            MenuCategory.GAMES -> listOf("games")
            MenuCategory.TOOLS -> listOf("tools")
            MenuCategory.APPS -> listOf("apps")
            MenuCategory.WIDGETS -> listOf("widgets")
            MenuCategory.CONSOLES -> tab.rows.map { (it as MainRow.System).system.tag }
        }
    }

    internal fun openHiddenList(state: AppState) {
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(rows.indexOfFirst { it.kind == SettingsKind.HIDDEN }); state.openSelected()
        assertEquals(ListSource.Hidden, assertIs<Screen.Games>(state.screen.value).source)
    }

    /** Opens Rename on the highlighted row, types [text] and presses A. */
    internal fun rename(state: AppState, text: String) {
        choose(state, ContextKind.RENAME)
        val p = assertIs<MenuPrompt.Rename>((state.screen.value as Screen.Games).menu!!.prompt)
        state.menuDraft(text)
        assertEquals(text, assertIs<MenuPrompt.Rename>((state.screen.value as Screen.Games).menu!!.prompt).draft)
        assertEquals(p.initial, p.draft)
        state.onButton(NxButton.A)
    }

    internal val snes = FakeRomsSource(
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

    /** Two consoles (GB: Tetris, GBA: Mario); [coOp]: a Collections folder with "Co-op" holding Tetris. */
    internal fun twoConsoles(coOp: Boolean = false) = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOfNotNull("Roms", "Collections".takeIf { coOp }),
            "Home/Roms" to listOf("Game Boy (GB)", "Game Boy Advance (GBA)"),
            "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
        ) + (if (coOp) mapOf("Home/Collections" to listOf("Co-op.txt")) else emptyMap()),
        texts = if (coOp) mapOf("Home/Collections/Co-op.txt" to "$tetris\n") else emptyMap(),
    )

    /** A library with two consoles and one pin (Mario), no collections, loaded. */
    internal fun TestScope.pinnedLibrary(runner: RecordingRunner = RecordingRunner()): AppState =
        state(MemorySettings(ContentRef("Home")), src = twoConsoles(), runner = runner, data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"))))
            .also { it.load() }

    /** The screen is the Games tab (a game list of every game, with the tab row). */
    internal fun AppState.gamesTab(): Screen.Games =
        assertIs<Screen.Games>(screen.value).also { assertTrue(it.isTab, "not the Games tab: ${it.source}"); assertEquals(ListSource.AllGames, it.source) }
    internal fun AppState.highlighted(): String = gamesTab().entries[selection.value.index].game.shownName

    /** One console (GB) of five games over three letters: Alpha, Apex, Bravo, Bust, Charlie. */
    internal fun letteredGames() = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy (GB)"),
            "Home/Roms/Game Boy (GB)" to listOf("Alpha.gb", "Apex.gb", "Bravo.gb", "Bust.gb", "Charlie.gb"),
        ),
    )

    internal fun TestScope.letteredTab(settings: MemorySettings = MemorySettings(ContentRef("Home"))): AppState =
        state(settings, src = letteredGames()).also { it.load(); advanceUntilIdle(); it.selectTab(1); it.gamesTab() }

    /** Home's body frames: a 960 × 344 landscape phone (the wide face: 3 games a row, 1–2 inline) and a 475 × 291 portrait one (the portrait type: 2 games a row). */
    internal val LAND = HomeFrame(960f, 344f, false)

    /** A tall window without the pad (UNDER, one row of 3 tool tiles); the portrait type shows 8. */
    internal val TALL = HomeFrame(360f, 423f, false)

    internal val Screen.homeRows: List<MainRow> get() = assertIs<Screen.Systems>(this).also { assertEquals(MenuCategory.HOME, it.category) }.rows

    /** On Home: selects the first row matching [p]. */
    internal fun AppState.selectHome(p: (MainRow) -> Boolean) {
        val at = screen.value.homeRows.indexOfFirst(p)
        assertTrue(at >= 0, "no such row in ${screen.value.homeRows}")
        select(at)
    }

    internal fun total(path: String, name: String, ms: Long) = GameTotal(1, name, "GB", path, totalMs = ms, plays = 1, lastPlayedAt = 1L)

    /** The rows of the Layouts page shown now: Layouts itself or one of its groups (the page must be open). */
    internal fun AppState.layoutsRows(): List<SettingsRow> =
        assertIs<Screen.Settings>(screen.value).also {
            assertTrue(it.section == SettingsSection.MAIN_MENU || it.section.layoutGroup, "not a Layouts page: ${it.section}")
        }.rows

    /**
     * The Layouts page holding [kind]'s row: a tab's group for a tab's rows (of [category]; Consoles background:
     * Consoles), Home's for the shelves and Home stats, the game lists', the title and hints';
     * else Layouts itself (its group rows, Reset to defaults).
     */
    internal fun layoutsPageOf(kind: SettingsKind, category: MenuCategory? = null): SettingsSection = when (kind) {
        SettingsKind.TAB_SHOWN, SettingsKind.MENU_STYLE, SettingsKind.MENU_ORIENTATION, SettingsKind.CONTROLLER_ART -> {
            val c = category ?: if (kind == SettingsKind.CONTROLLER_ART) MenuCategory.CONSOLES else error("$kind needs its tab")
            SettingsSection.entries.first { it.tab == c }
        }
        SettingsKind.SHELF_SHOWN, SettingsKind.HOME_STATS -> SettingsSection.LAYOUT_HOME
        SettingsKind.GAME_LIST_STYLE, SettingsKind.GAME_LIST_ORIENTATION, SettingsKind.LIST_ART,
        SettingsKind.CAROUSEL_ART, SettingsKind.GRID_ART, SettingsKind.GAME_LIST_BACKDROP -> SettingsSection.LAYOUT_GAMES_TAB
        SettingsKind.TAB_WORDS, SettingsKind.LAYOUT_OPTIONS, SettingsKind.ACHIEVEMENTS_PANEL -> SettingsSection.LAYOUT_TOP_ROW
        SettingsKind.BUTTON_HINTS, SettingsKind.HINT_SHOWN -> SettingsSection.LAYOUT_BUTTON_HINTS
        else -> SettingsSection.MAIN_MENU
    }

    /** Opens Layouts' [section] page (Layouts or one of its groups) afresh and returns its rows. */
    internal fun AppState.openLayoutsPage(section: SettingsSection): List<SettingsRow> {
        openSettings(section)
        return layoutsRows()
    }

    /**
     * Goes to Layouts' [section] page (Layouts or one of its groups) as a user does: from another group B back to
     * Layouts, then A on the group's row. A Layouts page must be open. Returns the page's rows.
     */
    internal fun AppState.goToLayoutsPage(section: SettingsSection): List<SettingsRow> {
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
    internal fun AppState.selectLayoutsRow(kind: SettingsKind, category: MenuCategory? = null): Int {
        goToLayoutsPage(layoutsPageOf(kind, category))
        val i = layoutsRows().indexOfFirst { it.kind == kind && (category == null || it.category == category) }
        assertTrue(i >= 0, "no $kind $category row")
        select(i)
        return i
    }

    /** A loaded state over [src] (the default library: Home, Consoles, Tools) with Layouts hiding [hidden]. */
    internal fun TestScope.hiddenTabsState(
        vararg hidden: MenuCategory, settings: MemorySettings = MemorySettings(ContentRef("Home")),
        src: RomsSource = source, data: UserDataStore = NoUserData, runner: RecordingRunner = RecordingRunner(),
    ): AppState {
        for (c in hidden) settings.setTabShown(c, false)
        return state(settings, src = src, data = data, runner = runner).also { it.load(); advanceUntilIdle() }
    }

    /** Sets Layouts → [c] tab to Show ([shown]) or Hide. */
    internal fun MemorySettings.setTabShown(c: MenuCategory, shown: Boolean) {
        when (c) {
            MenuCategory.HOME -> showHomeTab = shown
            MenuCategory.GAMES -> showGamesTab = shown
            MenuCategory.CONSOLES -> showConsolesTab = shown
            MenuCategory.COLLECTIONS -> showCollectionsTab = shown
            MenuCategory.TOOLS -> showToolsTab = shown
            MenuCategory.APPS -> Unit   // Kids Mode's: no Layouts setting
            MenuCategory.WIDGETS -> showWidgetsPage = shown
        }
    }

    /** A settings store as a fresh install has it: nothing stored, so every getter gives its named default. */
    internal fun freshSettings() = MemorySettings(ContentRef("Home")).apply {
        menuStyles = emptyMap(); gameListStyle = MenuStyles.DEFAULT_GAME_LIST_STYLE
    }

    /** Every Appearance and Layouts option moved off its default. */
    internal fun MemorySettings.changeEveryAppearanceOption() {
        padSkin = false; padTheme = PadTheme.NX_EMBER; accent = AccentPreset.RED; secondaryAccent = SecondaryAccent.Auto
        menuStyles = mapOf(MenuCategory.CONSOLES to MenuStyle.LIST, MenuCategory.COLLECTIONS to MenuStyle.GRID, MenuCategory.TOOLS to MenuStyle.CAROUSEL)
        menuOrientations = mapOf(MenuCategory.CONSOLES to MenuOrientation.VERTICAL, MenuCategory.COLLECTIONS to MenuOrientation.VERTICAL, MenuCategory.TOOLS to MenuOrientation.VERTICAL)
        gameListStyle = MenuStyle.GRID; gameListOrientation = MenuOrientation.VERTICAL
        gameListVerticalAlignment = VerticalListAlignment.RIGHT
        homeCarouselAlignment = VerticalListAlignment.RIGHT
        consoleArt = ConsoleArt.NONE; gameListArt = GameListArt.WHEEL; carouselArt = CarouselArt.BOX2D; gameListBackdrop = false
        showHomeTab = false; showConsolesTab = false; showCollectionsTab = false; showToolsTab = false
        titleHidden = com.nxredux.mobile.settings.InfoToggles.titleHiddenAfterPageTitle(false); menuButtonHints = true; menuHomeStats = false
        menuTabWords = false; menuTabName = false; infoHidden = setOf(InfoKey(InfoPage.HOME, InfoElement.DESCRIPTION))
    }

    /** Settings row [i] as the page draws it ([settingsTouchRow]). */
    internal fun touchRowAt(state: AppState, i: Int): NxSettingRow {
        val s = assertIs<Screen.Settings>(state.screen.value)
        return settingsTouchRow(s.rows[i], s.choices.getOrNull(i), s.section)
    }

    /** A tap on row [i]'s own area (its name and description), as [com.nxredux.mobile.ui.components.NxSettingsList] wires it. */
    internal fun labelTap(state: AppState, i: Int) = nxSettingRowTap(touchRowAt(state, i), i, state::select) { state.openSelected() }


    /** The unfolded Fold's Home body: the large face (its discovery shelves under the pins). */
    internal val FOLD = HomeFrame(933f, 572f, false)

    internal val b2Path = { i: Int -> "/Roms/Game Boy Advance (GBA)/G$i.gba" }
    internal val b2Source = FakeRomsSource(dirs = mapOf(
        "Home" to listOf("Roms"),
        "Home/Roms" to listOf("Game Boy Advance (GBA)"),
        "Home/Roms/Game Boy Advance (GBA)" to (1..6).map { "G$it.gba" },
    ))
    internal val b2Apps = listOf(InstalledApp("a/A", "Alpha"), InstalledApp("b/B", "Beta"), InstalledApp("c/C", "Gamma"), InstalledApp("d/D", "Delta"), InstalledApp("e/E", "Epsilon"))

    /**
     * Home on six GBA games: [games] of them pinned (G1 first), [tools] of Cheats & Patches, Settings, Alpha, Beta,
     * Gamma, Delta, Epsilon pinned in that order (past 7, apps Extra 1, Extra 2… after them),
     * Continue on [recent] (null: Pick a game).
     */
    internal fun TestScope.b2Home(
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
        return AppState(AppDeps(settings, b2Source, runner, RecordingPicker(), data, launcher = FakeLauncher(apps),
            recents = RecentsRecorder(data, scope).also { runner.menu = it }, privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
    }

    internal val alpha = InstalledApp("a/A", "Alpha")
    internal val beta = InstalledApp("b/B", "Beta")

    /** Apps -> App Drawer: the app drawer. */
    internal fun TestScope.openToolApps(state: AppState) {
        state.openTools()
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.APPS }); state.onButton(NxButton.A)
        testScheduler.advanceUntilIdle()
    }

    internal val gAlpha = InstalledApp("a/A", "Alpha", game = true)
    internal val gBeta = InstalledApp("b/B", "Beta", game = false)
    internal val gGamma = InstalledApp("g/G", "Gamma", game = true)

    /** Settings on Home with the Android console holding [ids] (in that order) and the onboarding question answered. */
    internal fun androidSettings(vararg ids: String) = MemorySettings(ContentRef("Home")).apply { androidConsoleApps = ids.toList(); androidGamesAsked = true }

    internal fun searchSource() = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Super Nintendo (SFC)", "Game Boy (GB)"),
            "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario World (USA).sfc", "Super Mario Kart (USA).sfc", "F-Zero (USA).sfc"),
            "Home/Roms/Game Boy (GB)" to listOf("Super Mario Land (World).gb", "Tetris (World).gb"),
        ),
    )

    internal fun TestScope.searchState(settings: MemorySettings = MemorySettings(ContentRef("Home"))) =
        AppState(AppDeps(settings, searchSource(), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler))).also { it.load() }

    internal fun bigSource() = FakeRomsSource(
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

    internal fun AppState.selectConsole(tag: String) =
        select(assertIs<Screen.Systems>(screen.value).rows.indexOfFirst { it is MainRow.System && it.system.tag == tag })

    internal fun AppState.openConsolesTab() = selectTab(assertIs<Screen.Systems>(screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
}
