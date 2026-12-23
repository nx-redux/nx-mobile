package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.FakeRaHasher
import com.nxredux.mobile.achievements.FakeRaHttp
import com.nxredux.mobile.achievements.FakeRaStore
import com.nxredux.mobile.achievements.RaConsoles
import com.nxredux.mobile.achievements.RaDownloadPhase
import com.nxredux.mobile.achievements.RaGamePointer
import com.nxredux.mobile.achievements.RaGamePointers
import com.nxredux.mobile.achievements.RaGamesCache
import com.nxredux.mobile.achievements.RaGamesSnapshotCodec
import com.nxredux.mobile.achievements.RaHomeTree
import com.nxredux.mobile.achievements.RaPaths
import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.achievements.RaResponse
import com.nxredux.mobile.achievements.RaState
import com.nxredux.mobile.achievements.setsJson
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.IndexedGame
import com.nxredux.mobile.library.IndexedSystem
import com.nxredux.mobile.library.LibraryIndex
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.ui.components.FooterMode
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.NxSettingEvent
import com.nxredux.mobile.ui.components.NxSettingRow
import com.nxredux.mobile.ui.components.nxTap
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CompletableDeferred

/** RetroAchievements: its page, sign-in and settings, the achievements browser, downloads, and the Details panel over a game list. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateRaTest : AppStateRig() {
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
        assertFalse(com.nxredux.mobile.ui.components.hintBarDrawn(FooterMode.HINTS, hidden, always = false))
        state.settings.menuButtonHints = true
        assertFalse(pageHintBarHidden(state.screen.value, state.launcherChrome().buttonHints))
    }

    // --- RetroAchievements tool ---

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

    // A summary taller than the screen is read with the pad: UP and DOWN are its scroll's steps, and it stays the page.
    @Test fun up_and_down_on_the_profile_scroll_it() = runTest {
        val (state, _) = stateWithAchievements()
        state.openTools(); state.select(1); state.openSelected(); state.openSelected()
        assertEquals(Screen.RaProfile, state.screen.value)
        val steps = ArrayList<Int>()
        val seen = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.raReadScroll.collect { steps += it } }
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.onButton(NxButton.UP)
        state.onButton(NxButton.A); state.onButton(NxButton.LEFT)              // nothing to open or move
        assertEquals(listOf(1, 1, -1), steps)
        assertEquals(Screen.RaProfile, state.screen.value)
        seen.cancel()
    }

    // One achievement in full is read too: UP and DOWN scroll a long one, and B still returns to the row it was opened from.
    @Test fun up_and_down_on_an_achievement_scroll_it() = runTest {
        val state = raBrowser()
        state.openSelected(); state.openSelected(); state.openSelected()                  // Achievements → Game Boy Advance → Alpha
        state.onButton(NxButton.DOWN); state.openSelected()
        val page = assertIs<Screen.RaAchievement>(state.screen.value)
        val steps = ArrayList<Int>()
        val seen = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.raReadScroll.collect { steps += it } }
        state.onButton(NxButton.DOWN); state.onButton(NxButton.UP); state.onButton(NxButton.A)
        assertEquals(listOf(1, -1), steps)
        assertEquals(page, state.screen.value)
        state.onButton(NxButton.B)
        assertIs<Screen.RaGame>(state.screen.value); assertEquals(1, state.selection.value.index)
        seen.cancel()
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

    // A failed first read of the profile says so in place of the wait; opening the page again reads again, the wait back
    // until it lands.
    @Test fun a_failed_profile_read_says_so_and_a_new_read_waits_again() = runTest {
        val store = FakeRaStore(); val held = store.hold()
        val state = raSnapshotFixture(store).state
        assertNull(state.raProfile.value); assertFalse(state.raProfileFailed.value)          // reading
        store.failList = true; held.complete(Unit); advanceUntilIdle()
        assertNull(state.raProfile.value); assertTrue(state.raProfileFailed.value)
        store.failList = false
        val again = store.hold()
        state.select(RaAction.entries.indexOf(RaAction.PROFILE)); state.openSelected()
        assertEquals(Screen.RaProfile, state.screen.value)
        assertFalse(state.raProfileFailed.value)                                            // reading again
        again.complete(Unit); advanceUntilIdle()
        assertNotNull(state.raProfile.value); assertFalse(state.raProfileFailed.value)
    }

    @Test fun a_profile_read_that_lands_shows_the_summary() = runTest {
        val store = FakeRaStore(); val held = store.hold()
        val state = raSnapshotFixture(store).state
        assertNull(state.raProfile.value)
        held.complete(Unit); advanceUntilIdle()
        assertNotNull(state.raProfile.value); assertFalse(state.raProfileFailed.value)
    }

    // A read that fails after the account changed belongs to the old account: nothing is marked.
    @Test fun a_profile_read_for_an_account_gone_meanwhile_marks_no_failure() = runTest {
        val store = FakeRaStore(); val held = store.hold()
        val state = raSnapshotFixture(store).state
        state.settings.raUsername = "other"
        store.failList = true; held.complete(Unit); advanceUntilIdle()
        assertNull(state.raProfile.value); assertFalse(state.raProfileFailed.value)
    }

    @Test fun signed_out_the_profile_never_fails() = runTest {
        val (state, store) = stateWithAchievements()
        store.failList = true
        openRa(state); advanceUntilIdle()
        assertNull(state.settings.raToken)
        assertNull(state.raProfile.value); assertFalse(state.raProfileFailed.value)
    }

    @Test fun the_profile_pages_line_waits_only_while_a_read_is_on_its_way() {
        assertEquals(RaProfileNote.SIGNED_OUT, raProfileNote(signedOut = true, failed = true))
        assertEquals(RaProfileNote.FAILED, raProfileNote(signedOut = false, failed = true))
        assertEquals(RaProfileNote.READING, raProfileNote(signedOut = false, failed = false))
        assertEquals(listOf(RaProfileNote.READING), RaProfileNote.entries.filter { it.wait })
        assertEquals("Couldn't read your achievements.", RaProfileNote.FAILED.text)
    }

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

    @Test fun the_panel_closes_on_another_page() = runTest {
        val f = panelFixture(userData = FakeUserData(recents = listOf(Recent(GamePath.of(GameRef("home", "Roms/Game Boy (GB)", "Tetris.gb"))))))
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        val bar = assertIs<Screen.Systems>(f.state.screen.value).tabs
        f.state.selectTab(bar.indexOfFirst { it.category == MenuCategory.GAMES })   // a tap on its tab word
        assertIs<Screen.Games>(f.state.screen.value)
        assertNull(f.state.raPanel.value)
    }

    @Test fun homes_panel_closes_with_b_and_a_tap_outside() = runTest {
        val f = panelFixture(userData = FakeUserData(recents = listOf(Recent(GamePath.of(GameRef("home", "Roms/Game Boy (GB)", "Tetris.gb"))))))   // Tetris on Home, its Continue
        val home = assertIs<Screen.Systems>(f.state.screen.value)
        assertEquals(MenuCategory.HOME, home.category)
        assertIs<MainRow.Continue>(home.rows[f.state.selection.value.index])
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        f.state.onButton(NxButton.B)
        assertNull(f.state.raPanel.value)
        assertIs<Screen.Systems>(f.state.screen.value)
        f.state.toggleRaPanel(); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        f.state.onButton(NxButton.X)   // a tap outside the panel
        assertNull(f.state.raPanel.value)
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
        f.state.toggleRaPanel(); advanceUntilIdle()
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
        stepUntil({ f.state.selection.value.index == alpha }) {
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

    // --- The top screen's details: achievements ---

    private fun topBlock(state: AppState) = state.topDetails.value?.let { com.nxredux.mobile.ui.topscreen.detailsAchievements(it.achievements, it.info?.ra) }

    private fun topTitles(state: AppState): List<String>? =
        (state.topDetails.value?.achievements as? com.nxredux.mobile.ui.topscreen.DetailsBody.Rows)?.achievements?.map { it.title }

    @Test fun the_details_show_the_highlighted_games_cached_achievements() = runTest {
        val f = panelFixture()
        f.state.onDualMenu(true)
        f.state.openConsole("GB"); runCurrent()   // no time advanced: cached data is read at once
        assertEquals(listOf("First", "Second"), topTitles(f.state))
        assertEquals(com.nxredux.mobile.ui.topscreen.DetailsAchievements(0, 2, "First"), topBlock(f.state))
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
        assertEquals(com.nxredux.mobile.ui.topscreen.DetailsBody.None, f.state.topDetails.value?.achievements)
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
        assertTrue(state.settings.raEnabled)
        assertEquals(listOf(Hint(NxButton.B, "Back")), raSettingsHints(s.rows[2]))
        state.onButton(NxButton.DOWN); state.openSelected()   // Download all: nothing, the page stays
        assertIs<Screen.RaSettings>(state.screen.value); assertIs<com.nxredux.mobile.achievements.RaState.Idle>(state.achievements!!.state.value)
        assertEquals(listOf(Hint(NxButton.B, "Back")), raSettingsHints(s.rows[3]))
    }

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
}
