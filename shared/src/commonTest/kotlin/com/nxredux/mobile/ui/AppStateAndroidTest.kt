package com.nxredux.mobile.ui

import com.nxredux.mobile.launcher.AppLauncher
import com.nxredux.mobile.launcher.InstalledApp
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.Shortcuts
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import com.nxredux.mobile.scraper.AndroidArtStore
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.storage.ToolPins
import com.nxredux.mobile.ui.nx.NxButton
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
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred

/** Android games: the Android console, its picker, renames and pins, and the question that offers detected games. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateAndroidTest : AppStateRig() {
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
        assertEquals(listOf(ContextKind.PIN, ContextKind.RENAME, ContextKind.REMOVE_FROM_ANDROID_GAMES), menuKinds(state))
        state.onButton(NxButton.A)                                             // no idle wait: the notice clears itself
        assertEquals(listOf("a/A"), settings.androidPins)
        assertEquals(listOf(Shortcut(mk)), data.pins)                     // shortcuts.txt untouched
        assertEquals("Pinned", state.notice.value)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.UNPIN, ContextKind.RENAME, ContextKind.REMOVE_FROM_ANDROID_GAMES), menuKinds(state))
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
        assertEquals(listOf(ContextKind.UNPIN, ContextKind.RENAME, ContextKind.REMOVE_FROM_ANDROID_GAMES), menuKinds(state))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals(emptyList(), settings.androidPins)
        assertEquals(listOf(Shortcut(mk)), data.pins)
        assertEquals(listOf("Mario Kart DS.nds"), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.fileName })
    }

    private fun TestScope.androidState(settings: MemorySettings, vararg apps: InstalledApp, data: FakeUserData = FakeUserData()): AppState =
        state(settings, src = androidSource, data = data, launcher = FakeLauncher(apps.toList()))

    @Test fun remove_from_android_games_takes_the_app_out_of_the_console_and_into_the_drawer() = runTest {
        val settings = androidSettings("a/A", "g/G")
        val state = androidState(settings, gAlpha, gGamma)
        state.load(); advanceUntilIdle()
        state.openSystem(assertNotNull(androidRow(state)))
        choose(state, ContextKind.REMOVE_FROM_ANDROID_GAMES)
        assertEquals("Removed from Android games", state.notice.value)
        advanceUntilIdle()
        assertEquals(listOf("g/G"), settings.androidConsoleApps)
        assertEquals(listOf("g/G"), assertIs<Screen.Games>(state.screen.value).games.map { it.fileName })
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        choose(state, ContextKind.REMOVE_FROM_ANDROID_GAMES); advanceUntilIdle()   // the last one: the emptied list leaves
        assertEquals(emptyList(), settings.androidConsoleApps)
        assertFalse(state.screen.value is Screen.Games)
        openToolApps(state)
        assertEquals(listOf("a/A", "g/G"), assertIs<Screen.ToolApps>(state.screen.value).apps.map { it.id })    // apps in the drawer again
    }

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
        state.select(0); state.onButton(NxButton.A); advanceUntilIdle()      // Alpha out: its pin is an app's again
        assertEquals(listOf("g/G"), settings.androidPins)
        assertEquals("CHEAT_DB\nAPP:b/B\nAPP:a/A", files.files[ToolPins.FILE])
        state.onButton(NxButton.A); advanceUntilIdle()                        // in again: not doubled
        assertEquals(listOf("g/G", "a/A"), settings.androidPins)
        assertEquals("CHEAT_DB\nAPP:b/B", files.files[ToolPins.FILE])
    }

    @Test fun remove_from_android_games_keeps_its_home_pin_as_an_app() = runTest {
        val files = MemoryPrivateFiles()
        val settings = androidSettings("a/A", "g/G").apply { androidPins = listOf("a/A") }
        val state = pinState(settings, files, FakeLauncher(listOf(gAlpha, gGamma)))
        state.load(); advanceUntilIdle()
        state.openSystem(assertNotNull(androidRow(state)))
        choose(state, ContextKind.REMOVE_FROM_ANDROID_GAMES); advanceUntilIdle()   // Alpha, the first row
        assertEquals(emptyList(), settings.androidPins)
        assertEquals(listOf("APP:a/A"), state.toolPins)
        state.goHome()
        assertEquals(emptyList(), state.screen.value.homeRows.filterIsInstance<MainRow.Pin>().map { it.entry.game.fileName })
        assertEquals(listOf("a/A"), state.screen.value.homeRows.filterIsInstance<MainRow.PinnedTool>().mapNotNull { it.row.appId })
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
}
