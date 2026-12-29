package com.nxredux.mobile.ui

import com.nxredux.mobile.library.CountingRomsSource
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.LibraryIndexCodec
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.PicturePlace
import com.nxredux.mobile.runner.SwitcherLive
import com.nxredux.mobile.runner.SwitcherRequest
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.AutoSlotGate
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.RecentsRecorder
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineScope

/** Resuming a game (Save on quit, A resumes, Play from start, Continue) and the Game Switcher. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateSwitcherTest : AppStateRig() {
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
            AppDeps(MemorySettings(ContentRef("Home")), src, runner, RecordingPicker(), data, compute = UnconfinedTestDispatcher(testScheduler)),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load(); advanceUntilIdle()
        state.selectHome { it is MainRow.Continue }
        state.onButton(NxButton.MENU)
        assertEquals(listOf(ContextKind.PLAY_FROM_START, ContextKind.PIN), menuKinds(state).take(2))
        assertTrue(ContextKind.GAME_SETTINGS in menuKinds(state))
        state.onButton(NxButton.A); advanceUntilIdle()
        assertNull(runner.launched.single().resumeSlot)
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
        state.onSwitcherSelect(0)        // a swipe's or a tap's pick
        assertEquals(0, assertIs<Screen.Switcher>(state.screen.value).index)
        state.onSwitcherSelect(2)        // no such card
        assertEquals(0, assertIs<Screen.Switcher>(state.screen.value).index)
        state.onSwitcherSelect(1)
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
        val state = AppState(AppDeps(settings, source, runner, RecordingPicker(), data, recents = RecentsRecorder(data, scope).also { runner.menu = it }, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)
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
            val state = AppState(AppDeps(settings, source, runner, RecordingPicker(), data, recents = RecentsRecorder(data, scope).also { runner.menu = it }, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)
            state.load()
            state.onButton(NxButton.SELECT)
            val entry = assertIs<Screen.Switcher>(state.screen.value).entries.single()
            assertEquals("file:///mk.2.bmp", entry.resume.previewPath)    // its picture stays either way
            assertEquals(if (aResumes) "Resume" else "Start", switcherHints(entry).single { it.button == NxButton.A }.label)
            state.onButton(NxButton.A)
            if (aResumes) state.onSwitcherGrown()                         // its frame grows first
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
        val state = AppState(AppDeps(settings, source, runner, RecordingPicker(), data, recents = RecentsRecorder(data, scope).also { runner.menu = it }, compute = scope.coroutineContext[ContinuationInterceptor]!!), scope)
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
        AppState(AppDeps(MemorySettings(ContentRef("Home")), source, runner, RecordingPicker(), userData, recents = RecentsRecorder(userData, scope).also { runner.menu = it },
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

    @Test fun up_and_down_do_nothing_in_the_switcher() = runTest {
        val data = FakeUserData(
            recents = listOf(Recent(tetris), Recent(mk)),
            resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9), ("NDS" to "Mario Kart DS.nds") to ResumeInfo(2)),
        )
        val state = state(MemorySettings(ContentRef("Home")), data = data)
        state.load()
        state.onButton(NxButton.SELECT)
        for (at in 0..1) {
            assertEquals(at, state.switcher().index)
            for (repeat in listOf(false, true)) for (b in listOf(NxButton.UP, NxButton.DOWN)) {
                state.onButton(b, repeat)
                assertEquals(at, state.switcher().index, "$b repeat=$repeat")
            }
            state.onButton(NxButton.RIGHT)
        }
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), twoGames, RecordingRunner(), RecordingPicker(), data, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), guarded, RecordingRunner(), RecordingPicker(), data, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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
        state.onSwitcherSelect(0)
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

    @Test fun switcher_entries_resolve_from_the_index_with_no_source_call() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting, data = twoRecents())
        st.load()
        counting.calls.clear()
        st.onButton(NxButton.SELECT)
        assertEquals(listOf("Tetris.gb", "Mario Kart DS.nds"), assertIs<Screen.Switcher>(st.screen.value).entries.map { it.game.fileName })
        assertEquals(emptyList<String>(), counting.calls)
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

    // A second A (a double tap on a card) while the first launch is still on its way is that same launch: the switcher
    // stays up under the game instead of sliding shut as for a refused one.
    @Test fun a_second_a_during_a_switcher_launch_keeps_the_switcher_under_the_game() = runTest {
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb")), resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9)))
        val runner = RecordingRunner()
        val state = stateWith(data, runner, CoroutineScope(StandardTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        assertIs<Screen.Switcher>(state.screen.value)
        state.onButton(NxButton.A)
        state.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        assertIs<Screen.Switcher>(state.screen.value)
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
            state.onButton(NxButton.A); state.onSwitcherGrown(); advanceUntilIdle()   // resumes Tetris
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

    // --- The card grows before the launch ---

    /** Tetris (a saved frame) and Mario Kart DS (its art) as the switcher's cards. */
    private fun frameAndArt() = FakeUserData(
        recents = listOf(Recent(tetris), Recent(mk)),
        resumable = mapOf(("GB" to "Tetris.gb") to ResumeInfo(9, "file:///p.bmp"), ("NDS" to "Mario Kart DS.nds") to ResumeInfo(2)),
    )

    private fun TestScope.menuSwitcher(runner: RecordingRunner, data: FakeUserData = frameAndArt(), settings: MemorySettings = MemorySettings(ContentRef("Home"))): AppState {
        val state = state(settings, data = data, runner = runner)
        state.load(); advanceUntilIdle()
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        assertIs<Screen.Switcher>(state.screen.value)
        return state
    }

    @Test fun a_on_a_frame_card_grows_first_and_launches_when_grown() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner)
        state.onButton(NxButton.A)
        assertTrue(state.switcher().grown)
        assertTrue(runner.launched.isEmpty())
        state.onSwitcherGrown()
        assertEquals(9, runner.launched.single().resumeSlot)
        assertTrue(runner.launched.single().fromSwitcher)
        assertTrue(state.switcher().grown)                               // holds until the game covers the menu
    }

    @Test fun an_art_card_launches_at_once() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner)
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.A)
        assertEquals("Mario Kart DS.nds", runner.launched.single().fileName)
        assertFalse(state.switcher().grown)
    }

    @Test fun back_does_not_close_the_switcher_under_a_game_on_its_way() = runTest {
        val runner = RecordingRunner()
        for (press in listOf<(AppState) -> Unit>({ it.back() }, { it.onButton(NxButton.B) }, { it.onButton(NxButton.SELECT) })) {
            val state = menuSwitcher(runner)
            val gate = CompletableDeferred<Unit>().also { runner.gate = it }
            state.onButton(NxButton.RIGHT); state.onButton(NxButton.A)   // an art card: nothing grows
            press(state)
            assertEquals(1, state.switcher().index)
            gate.complete(Unit); runCurrent()
            state.onBackground(); state.onForeground(); advanceUntilIdle()
            press(state)                                                 // back from the game it closes as ever
            assertIs<Screen.Systems>(state.screen.value)
        }
    }

    // Started fresh, the game opens on its boot, not on the picture.
    @Test fun a_frame_card_started_fresh_launches_at_once() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner, settings = MemorySettings(ContentRef("Home")).apply { aResumes = false })
        state.onButton(NxButton.A)
        assertTrue(runner.launched.single().fresh)
        assertFalse(state.switcher().grown)
    }

    @Test fun a_grown_card_takes_no_buttons_and_launches_once() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner)
        state.onButton(NxButton.A)
        val grown = state.switcher()
        for (b in listOf(NxButton.A, NxButton.B, NxButton.SELECT, NxButton.LEFT, NxButton.RIGHT, NxButton.Y)) state.onButton(b)
        state.onSwitcherSelect(1)
        assertTrue(state.back())
        assertEquals(grown, state.switcher())
        assertTrue(runner.launched.isEmpty())
        state.onSwitcherGrown(); state.onSwitcherGrown()
        state.onButton(NxButton.A); state.onSwitcherGrown()
        assertEquals(1, runner.launched.size)
    }

    @Test fun a_grow_ending_after_the_switcher_closed_or_with_none_asked_launches_nothing() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner)
        state.onSwitcherGrown()                                          // nothing grew
        assertTrue(runner.launched.isEmpty())
        state.onButton(NxButton.A)
        state.goHome(); advanceUntilIdle()
        state.onSwitcherGrown()
        assertIs<Screen.Systems>(state.screen.value)
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        state.onSwitcherGrown()                                          // a new switcher: not grown
        assertTrue(runner.launched.isEmpty())
    }

    // The player left in the middle of it (Home): the launch goes with the grow.
    @Test fun a_grow_cut_short_by_leaving_the_app_is_dropped() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner)
        state.onButton(NxButton.A)
        state.onBackground(); state.onForeground(); advanceUntilIdle()
        assertFalse(state.switcher().grown)
        state.onSwitcherGrown()
        assertTrue(runner.launched.isEmpty())
        state.onButton(NxButton.A); state.onSwitcherGrown()
        assertEquals(1, runner.launched.size)
    }

    @Test fun a_refused_launch_lets_the_card_shrink_back() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings, gbHome("Gone.gb", "Tetris.gb"))))
        val data = FakeUserData(recents = listOf(Recent("/Roms/Game Boy (GB)/Gone.gb")), resumable = mapOf(("GB" to "Gone.gb") to ResumeInfo(9, "file:///p.bmp")))
        val runner = RecordingRunner()
        val state = state(settings, gbHome("Tetris.gb"), runner = runner, data = data, store = store)
        state.load(); advanceUntilIdle()
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        state.onButton(NxButton.A); state.onSwitcherGrown(); advanceUntilIdle()
        assertEquals(goneError, state.error.value)
        assertFalse(state.switcher().grown)
        assertFalse(state.switcher().launched)                           // so the card is seen to shrink
        assertTrue(runner.launched.isEmpty())
        state.dismissError()
        state.onButton(NxButton.B); advanceUntilIdle()                   // and its buttons are back
        assertIs<Screen.Systems>(state.screen.value)
        state.onForeground(); advanceUntilIdle()                         // the refused launch armed no return
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun back_from_the_game_the_row_is_there_again() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner)
        state.onButton(NxButton.A); state.onSwitcherGrown(); runCurrent()
        assertTrue(state.switcher().launched)
        state.onBackground(); state.onForeground()
        assertFalse(state.switcher().grown || state.switcher().launched)
        advanceUntilIdle()
        assertFalse(state.switcher().grown)
        state.onButton(NxButton.A); state.onSwitcherGrown()
        assertEquals(2, runner.launched.size)
    }

    // The game's screen went before it had covered the menu, which never left the foreground.
    @Test fun a_game_that_never_covered_the_menu_gives_the_row_back() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner)
        state.onButton(NxButton.A); state.onSwitcherGrown(); runCurrent()
        state.onGameNotShown()
        assertFalse(state.switcher().grown || state.switcher().launched)
        state.onButton(NxButton.A); state.onSwitcherGrown()
        assertEquals(2, runner.launched.size)
    }

    // The card's picture is on screen, so only a start that drags says so.
    @Test fun a_switcher_launch_says_it_waits_only_after_three_seconds() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner)
        val gate = CompletableDeferred<Unit>().also { runner.gate = it }
        state.onButton(NxButton.A); state.onSwitcherGrown(); runCurrent()
        assertEquals(1, runner.launched.size)
        advanceTimeBy(300); runCurrent()
        assertFalse(state.launchWaiting.value)
        advanceTimeBy(2_699); runCurrent()
        assertFalse(state.launchWaiting.value)
        advanceTimeBy(1); runCurrent()
        assertTrue(state.launchWaiting.value)
        gate.complete(Unit); runCurrent()
        assertFalse(state.launchWaiting.value)
    }

    // An art card does not grow, so the row is still there to press while its game is on the way.
    @Test fun the_row_takes_no_buttons_while_a_game_is_on_its_way() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner, data = FakeUserData(recents = listOf(Recent(mk), Recent(tetris)), resumable = frameAndArt().resumable))
        val gate = CompletableDeferred<Unit>().also { runner.gate = it }
        state.onButton(NxButton.A)
        val pressed = state.switcher()
        for (b in listOf(NxButton.RIGHT, NxButton.Y, NxButton.A, NxButton.B, NxButton.SELECT)) state.onButton(b)
        assertTrue(state.back())
        assertEquals(pressed, state.switcher())
        assertEquals(1, runner.launched.size)
        gate.complete(Unit); runCurrent()
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.switcher().index)
    }

    // It opened on another display, or Android dropped it: neither a stop nor a resume of the menu tells.
    @Test fun a_grown_card_whose_game_never_covers_the_menu_lets_go() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner)
        runner.gate = CompletableDeferred()                              // the game before it takes its time to end
        state.onButton(NxButton.A); state.onSwitcherGrown()
        advanceTimeBy(60_000)
        assertTrue(state.switcher().grown)                               // still on its way
        runner.gate!!.complete(Unit); runCurrent()
        advanceTimeBy(GAME_STALL_MS - 1)
        assertTrue(state.switcher().grown)
        advanceTimeBy(2)
        assertFalse(state.switcher().grown || state.switcher().launched)
        state.onButton(NxButton.B); advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun a_grown_card_behind_its_game_stays_as_it_is() = runTest {
        val runner = RecordingRunner()
        for (stopsFirst in listOf(true, false)) {                        // the game brought back may cover the menu before its launch ends
            val state = menuSwitcher(runner)
            val gate = CompletableDeferred<Unit>().also { runner.gate = it }
            state.onButton(NxButton.A); state.onSwitcherGrown()
            if (stopsFirst) { state.onBackground(); gate.complete(Unit) } else { gate.complete(Unit); runCurrent(); state.onBackground() }
            advanceTimeBy(2 * GAME_STALL_MS)
            assertTrue(state.switcher().grown, "stopsFirst=$stopsFirst")
        }
    }

    // The wait is its own launch's: one begun since is not cut short by it.
    @Test fun a_later_launch_has_its_whole_wait() = runTest {
        val runner = RecordingRunner()
        val state = menuSwitcher(runner)
        state.onButton(NxButton.A); state.onSwitcherGrown()
        advanceTimeBy(GAME_STALL_MS - 1_000)
        state.onGameNotShown()
        state.onButton(NxButton.A); state.onSwitcherGrown()
        advanceTimeBy(2_000)
        assertTrue(state.switcher().grown)
        advanceTimeBy(GAME_STALL_MS)
        assertFalse(state.switcher().grown)
    }

    // A game that never covered the menu leaves its return armed: the next launch's refusal must still be seen.
    @Test fun a_launch_refused_after_a_game_that_never_showed_shrinks_back_too() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings, gbHome("Gone.gb", "Tetris.gb"))))
        val frame = ResumeInfo(9, "file:///p.bmp")
        val data = FakeUserData(recents = listOf(Recent(tetris), Recent("/Roms/Game Boy (GB)/Gone.gb")), resumable = mapOf(("GB" to "Tetris.gb") to frame, ("GB" to "Gone.gb") to frame))
        val runner = RecordingRunner()
        val state = state(settings, gbHome("Tetris.gb"), runner = runner, data = data, store = store)
        state.load(); advanceUntilIdle()
        state.onButton(NxButton.SELECT); advanceUntilIdle()
        state.onButton(NxButton.A); state.onSwitcherGrown(); advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        state.onGameNotShown()
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.A); state.onSwitcherGrown(); advanceUntilIdle()
        assertEquals(goneError, state.error.value)
        assertFalse(state.switcher().grown)
    }

    @Test fun back_and_a_grow_the_live_card_whichever_is_selected() = runTest {
        for (alive in listOf(true, false)) for (press in listOf<(AppState) -> Unit>({ it.back() }, { it.onButton(NxButton.SELECT) }, { it.onButton(NxButton.LEFT); it.onButton(NxButton.A) })) {
            val handOver = FakeHandOver()
            val runner = RecordingRunner()
            val state = overSettings(handOver, runner)
            handOver.requests.value = SwitcherRequest(1, mk, FakeFrame, alive = alive)
            state.onButton(NxButton.RIGHT)
            press(state)
            assertEquals(0, state.switcher().index)
            assertTrue(state.switcher().grown)
            assertEquals(mk, state.switcher().live?.gamePath)
            assertTrue(runner.launched.isEmpty())
            state.onSwitcherGrown()
            assertEquals("Mario Kart DS.nds", runner.launched.single().fileName)
            assertEquals(2, runner.launched.single().resumeSlot)
            assertEquals(mk, state.switcher().held?.gamePath)
            assertTrue(state.switcher().grown)
        }
    }

    // With a second display in use no frame comes with the request. A game still running opens where it is, not on its
    // last save's picture; one that closed has just written that save.
    @Test fun a_live_card_without_its_frame_grows_only_where_the_game_resumes_its_picture() = runTest {
        for (alive in listOf(true, false)) {
            val handOver = FakeHandOver()
            val runner = RecordingRunner()
            val state = overSettings(handOver, runner, frameAndArt())
            handOver.requests.value = SwitcherRequest(1, tetris, null, alive = alive)
            state.onButton(NxButton.B)
            assertEquals(!alive, state.switcher().grown, "alive=$alive")
            state.onSwitcherGrown()
            assertEquals("Tetris.gb", runner.launched.single().fileName, "alive=$alive")
            state.onBackground(); state.onForeground(); advanceUntilIdle()
            assertFalse(state.switcher().grown, "alive=$alive")
        }
    }

    // Another game's request while the grown card still holds: that game's card, at rest.
    @Test fun a_games_request_takes_a_grown_switcher_back_to_its_row() = runTest {
        val handOver = FakeHandOver()
        val runner = RecordingRunner()
        val state = overSettings(handOver, runner, frameAndArt())
        handOver.requests.value = SwitcherRequest(1, mk, FakeFrame, alive = true)
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.A); state.onSwitcherGrown()
        assertEquals("Tetris.gb", runner.launched.single().fileName)
        handOver.requests.value = SwitcherRequest(2, tetris, FakeFrame, alive = true)
        assertEquals(tetris, state.switcher().live?.gamePath)
        assertFalse(state.switcher().grown || state.switcher().launched)
        state.onSwitcherGrown()
        assertEquals(1, runner.launched.size)
    }

    // The game the switcher was opened from ends as another starts, and saves as it does: with the menu never covered its
    // card is still a recent like the others, on its new save.
    @Test fun a_game_that_never_covered_the_menu_leaves_no_card_playing() = runTest {
        for (frame in listOf("file:///p.bmp", null)) for (gone in listOf<(AppState) -> Unit>({ advanceTimeBy(GAME_STALL_MS + 1) }, { it.onGameNotShown() })) {
            val handOver = FakeHandOver()
            val runner = RecordingRunner()
            val resumable = hashMapOf(("GB" to "Tetris.gb") to ResumeInfo(9, frame), ("NDS" to "Mario Kart DS.nds") to ResumeInfo(2))
            val state = overSettings(handOver, runner, FakeUserData(listOf(Recent(tetris), Recent(mk)), resumable))
            handOver.requests.value = SwitcherRequest(1, mk, FakeFrame, alive = true)
            state.onButton(NxButton.RIGHT); state.onButton(NxButton.A); state.onSwitcherGrown(); runCurrent()
            assertEquals("Tetris.gb", runner.launched.single().fileName)
            assertEquals(mk, state.switcher().held?.gamePath)
            val saved = ResumeInfo(9, "file:///mk.bmp")
            resumable["NDS" to "Mario Kart DS.nds"] = saved
            gone(state); runCurrent()
            val s = state.switcher()
            assertNull(s.live ?: s.held, "frame=$frame")
            assertFalse(s.grown || s.launched)
            assertEquals(tetris, s.entries[s.index].game.path)           // still on the card that was opened
            val at = s.entries.indexOfFirst { it.game.path == mk }
            assertEquals(saved, s.entries[at].resume)
            repeat(at - s.index) { state.onButton(NxButton.RIGHT) }
            state.onButton(NxButton.A); state.onSwitcherGrown(); runCurrent()
            assertEquals("Mario Kart DS.nds", runner.launched.last().fileName)
            assertEquals(9, runner.launched.last().resumeSlot)
        }
    }

    // A game may save after its card was read: it opens on the save it has when A is pressed.
    @Test fun a_card_opens_on_the_save_its_game_has_now() = runTest {
        val runner = RecordingRunner()
        val resumable = hashMapOf(("GB" to "Tetris.gb") to ResumeInfo(2))
        val state = menuSwitcher(runner, FakeUserData(listOf(Recent(tetris)), resumable))
        resumable["GB" to "Tetris.gb"] = ResumeInfo(9)
        state.onButton(NxButton.A); runCurrent()
        assertEquals(9, runner.launched.single().resumeSlot)
    }

    @Test fun a_live_game_first_saved_after_it_asked_opens_on_that_save() = runTest {
        val handOver = FakeHandOver()
        val runner = RecordingRunner()
        val resumable = HashMap<Pair<String, String>, ResumeInfo>()
        val state = overSettings(handOver, runner, FakeUserData(resumable = resumable))
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
        assertFalse(state.switcher().entries.single().resume.canResume)
        resumable["NDS" to "Mario Kart DS.nds"] = ResumeInfo(9)
        state.onButton(NxButton.A); runCurrent()
        assertEquals(9, runner.launched.single().resumeSlot)
        assertFalse(runner.launched.single().fresh)
    }

    // The frame is a whole window's picture: not kept while the game plays over the menu.
    @Test fun the_live_games_frame_goes_once_the_menu_is_covered() = runTest {
        for (coveredFirst in listOf(true, false)) {
            val handOver = FakeHandOver()
            val runner = RecordingRunner()
            val state = overSettings(handOver, runner)
            handOver.requests.value = SwitcherRequest(1, mk, FakeFrame, alive = true)
            state.onButton(NxButton.A)
            if (coveredFirst) { val grown = state.switcher(); state.onBackground(); assertEquals(grown, state.switcher()) }   // left before the launch: the live card's still
            state.onSwitcherGrown(); runCurrent()
            if (!coveredFirst) { assertEquals(FakeFrame, state.switcher().held?.frame); state.onBackground() }
            assertNull(state.switcher().live ?: state.switcher().held, "coveredFirst=$coveredFirst")
            assertTrue(state.switcher().grown && state.switcher().launched)   // the card stays where its game is
        }
    }

    // --- Opened from a running game ---

    /** The library loaded, with Tetris then Mario Kart DS played and resumable, and Settings open over the menu. */
    private fun TestScope.overSettings(handOver: FakeHandOver, runner: RecordingRunner = RecordingRunner(), data: FakeUserData = twoRecents()): AppState {
        val state = stateWith(data, runner, CoroutineScope(UnconfinedTestDispatcher(testScheduler)), handOver)
        state.load(); advanceUntilIdle()
        state.openSettings(SettingsSection.LIBRARY); advanceUntilIdle()
        assertIs<Screen.Settings>(state.screen.value)
        return state
    }

    private fun AppState.switcher() = assertIs<Screen.Switcher>(screen.value)

    @Test fun a_request_from_a_game_opens_the_switcher_over_any_page_with_the_game_first() = runTest {
        val handOver = FakeHandOver()
        val runner = RecordingRunner()
        val state = overSettings(handOver, runner)
        val nav = state.nav.value
        val place = PicturePlace(1920, 1080, 240f, 0f, 1440f, 1080f)
        handOver.requests.value = SwitcherRequest(1, mk, frame = null, alive = true, place = place)
        val s = state.switcher()
        assertEquals(listOf(mk, tetris), s.entries.map { it.game.path })
        assertEquals(0, s.index)
        assertEquals(SwitcherLive(mk, null, reload = false, place = place), s.live)
        assertEquals(nav, state.nav.value)                               // a cut
        assertEquals(listOf(1L), handOver.taken)
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.switcher().index)
        state.onButton(NxButton.B)                                       // from another card too
        assertEquals("Mario Kart DS.nds", runner.launched.single().fileName)
        assertNull(state.switcher().live)                                // up under the game, as after A
        assertEquals(SwitcherLive(mk, null, reload = false, place = place), state.switcher().held)   // its card as it was until the game covers it
        state.onForeground(); advanceUntilIdle()
        assertNull(state.switcher().held)                                // back from the game: a recent like the others
    }

    @Test fun back_and_select_go_back_to_the_game_too() = runTest {
        for (press in listOf<(AppState) -> Unit>({ it.back() }, { it.onButton(NxButton.SELECT) }, { it.onButton(NxButton.A) })) {
            val handOver = FakeHandOver()
            val runner = RecordingRunner()
            val state = overSettings(handOver, runner)
            handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
            press(state)
            assertEquals("Mario Kart DS.nds", runner.launched.single().fileName)
        }
    }

    @Test fun b_closes_to_the_page_under_it_once_the_game_is_gone() = runTest {
        val handOver = FakeHandOver()
        val runner = RecordingRunner()
        val state = overSettings(handOver, runner)
        val page = state.screen.value
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
        advanceTimeBy(5_001)
        assertEquals(mk, state.switcher().live?.gamePath)                // alive: still its card
        handOver.alive = false
        advanceTimeBy(1_000)
        assertNull(state.switcher().live)
        assertNull(state.switcher().held)                                // its frame is no longer where A goes
        state.onButton(NxButton.B)
        assertEquals(page, state.screen.value)
        assertTrue(runner.launched.isEmpty())
    }

    // A game first saved after it asked: its card resumes that save once the game is gone.
    @Test fun a_gone_games_card_reads_its_resume_point_again() = runTest {
        val handOver = FakeHandOver()
        val runner = RecordingRunner()
        val resumable = HashMap<Pair<String, String>, ResumeInfo>()
        val state = overSettings(handOver, runner, FakeUserData(resumable = resumable))
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
        assertFalse(state.switcher().entries.single().resume.canResume)
        resumable["NDS" to "Mario Kart DS.nds"] = ResumeInfo(9, "file:///p.bmp")
        handOver.alive = false
        advanceTimeBy(1_001)
        assertEquals(ResumeInfo(9, "file:///p.bmp"), state.switcher().entries.single().resume)
        state.onButton(NxButton.A); state.onSwitcherGrown()
        assertEquals(9, runner.launched.single().resumeSlot)
    }

    @Test fun the_alive_check_ends_with_the_switcher_or_the_launch() = runTest {
        for (leave in listOf<(AppState) -> Unit>({ it.goHome() }, { it.onButton(NxButton.B) })) {
            val handOver = FakeHandOver()
            val state = overSettings(handOver)
            handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
            advanceTimeBy(1_001)
            assertEquals(1, handOver.checks)
            leave(state)
            advanceUntilIdle()                                           // returns: nothing re-arms
            assertEquals(1, handOver.checks)
        }
    }

    // Back at the game through Android's Recents, the menu keeps its live card but looks for nothing.
    @Test fun the_alive_check_rests_while_the_menu_is_in_the_background() = runTest {
        val handOver = FakeHandOver()
        val state = overSettings(handOver)
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
        advanceTimeBy(1_001)
        assertEquals(1, handOver.checks)
        state.onBackground()
        advanceTimeBy(10_000)
        assertEquals(1, handOver.checks)
        assertEquals(mk, state.switcher().live?.gamePath)
        state.onForeground()
        advanceTimeBy(1_001)
        assertEquals(2, handOver.checks)
        handOver.alive = false
        advanceTimeBy(1_000)
        assertNull(state.switcher().live)
    }

    // Asked for behind the game still on screen: the check begins as the menu comes forward.
    @Test fun a_switcher_put_up_in_the_background_checks_once_in_front() = runTest {
        val handOver = FakeHandOver()
        val state = overSettings(handOver)
        state.onBackground()
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
        advanceTimeBy(5_000)
        assertEquals(0, handOver.checks)
        state.onForeground()
        advanceTimeBy(1_001)
        assertEquals(1, handOver.checks)
    }

    @Test fun a_new_game_with_no_resume_point_and_no_recents_is_the_one_card() = runTest {
        val handOver = FakeHandOver()
        val state = overSettings(handOver, data = FakeUserData())
        handOver.requests.value = SwitcherRequest(1, mario, null, alive = true)
        assertEquals(listOf(mario), state.switcher().entries.map { it.game.path })
        assertEquals(mario, state.switcher().live?.gamePath)
    }

    @Test fun y_does_nothing_on_the_live_card() = runTest {
        val handOver = FakeHandOver()
        val state = overSettings(handOver)
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
        state.onButton(NxButton.Y)
        assertFalse(state.switcher().confirmRemove)
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.Y)
        assertTrue(state.switcher().confirmRemove)                       // another card's Remove as ever
    }

    @Test fun a_closed_game_is_still_the_live_card_and_b_reloads_it() = runTest {
        val handOver = FakeHandOver().apply { alive = false }
        val runner = RecordingRunner()
        val state = overSettings(handOver, runner, FakeUserData(recents = listOf(Recent(mk)), resumable = mapOf(("NDS" to "Mario Kart DS.nds") to ResumeInfo(9))))
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = false)
        advanceTimeBy(5_001)
        assertEquals(true, state.switcher().live?.reload)
        assertEquals(0, handOver.checks)
        state.onButton(NxButton.B)
        assertEquals(9, runner.launched.single().resumeSlot)
    }

    // A resumes off starts games fresh, which would replace the running game: going back to it is never a fresh start.
    @Test fun going_back_to_the_game_is_no_fresh_start_with_a_resumes_off() = runTest {
        for (alive in listOf(true, false)) {
            val handOver = FakeHandOver()
            val runner = RecordingRunner()
            val state = overSettings(handOver, runner)
            state.settings.aResumes = false
            handOver.requests.value = SwitcherRequest(1, mk, null, alive = alive)
            state.onButton(NxButton.B)
            val launched = runner.launched.single()
            assertFalse(launched.fresh)
            assertEquals(2, launched.resumeSlot)
        }
    }

    @Test fun a_path_the_library_does_not_know_opens_the_switcher_without_a_live_card() = runTest {
        val handOver = FakeHandOver()
        val runner = RecordingRunner()
        val state = overSettings(handOver, runner)
        val page = state.screen.value
        handOver.requests.value = SwitcherRequest(1, "/Roms/Game Boy (GB)/Unknown.gb", null, alive = true)
        assertNull(state.switcher().live)
        assertEquals(listOf(tetris, mk), state.switcher().entries.map { it.game.path })
        assertEquals(listOf(1L), handOver.taken)
        state.onButton(NxButton.B)
        assertEquals(page, state.screen.value)
        assertTrue(runner.launched.isEmpty())
    }

    @Test fun a_later_request_replaces_the_live_card_and_keeps_the_page_under_it() = runTest {
        val handOver = FakeHandOver()
        val state = overSettings(handOver)
        val page = state.screen.value
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
        handOver.requests.value = SwitcherRequest(2, tetris, null, alive = true)
        assertEquals(tetris, state.switcher().live?.gamePath)
        assertEquals(listOf(tetris, mk), state.switcher().entries.map { it.game.path })
        assertEquals(listOf(1L, 2L), handOver.taken)
        advanceTimeBy(1_001)
        assertEquals(1, handOver.checks)                                 // the first game's check is over
        handOver.alive = false
        advanceTimeBy(1_000)
        state.onButton(NxButton.B)
        assertEquals(page, state.screen.value)
    }

    @Test fun a_request_before_the_library_is_loaded_waits_for_the_first_screen() = runTest {
        val handOver = FakeHandOver()
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
        val state = stateWith(twoRecents(), RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), handOver)
        assertIs<Screen.Loading>(state.screen.value)
        assertTrue(handOver.taken.isEmpty())
        state.load(); runCurrent()
        assertEquals(mk, state.switcher().live?.gamePath)
        assertEquals(listOf(1L), handOver.taken)
        state.goHome()
        assertIs<Screen.Systems>(state.screen.value)
    }

    // The game was opened from the switcher, which stayed up under it: its request may come before or after the menu's
    // own return to the front, and the switcher keeps the game's card live either way.
    @Test fun a_request_and_the_menus_return_come_in_either_order() = runTest {
        for (requestFirst in listOf(true, false)) {
            val handOver = FakeHandOver()
            val state = stateWith(twoRecents(), RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), handOver)
            state.load(); advanceUntilIdle()
            state.openConsole("GB"); advanceUntilIdle()
            state.onButton(NxButton.SELECT); state.onButton(NxButton.A); advanceUntilIdle()
            val request = SwitcherRequest(1, tetris, null, alive = true)
            if (requestFirst) { handOver.requests.value = request; state.onForeground() } else { state.onForeground(); handOver.requests.value = request }
            runCurrent()
            assertEquals(tetris, state.switcher().live?.gamePath, "requestFirst=$requestFirst")
            handOver.alive = false
            advanceTimeBy(1_001)
            state.onButton(NxButton.B); advanceUntilIdle()
            assertIs<Screen.Games>(state.screen.value)
            state.onForeground(); advanceUntilIdle()                     // the return was used up
            assertIs<Screen.Games>(state.screen.value)
        }
    }

    /** An AppState over [src] and [settings] whose games can ask for the switcher; not loaded. */
    private fun TestScope.asking(handOver: FakeHandOver, settings: MemorySettings, src: RomsSource = source) = AppState(
        AppDeps(settings, src, RecordingRunner(), RecordingPicker(), twoRecents(), compute = UnconfinedTestDispatcher(testScheduler), switcherHandOver = handOver),
        CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
    )

    // Home over a requested switcher is Home from the page under it: a changed library is read again, as B there would.
    @Test fun home_from_a_switcher_over_a_changed_library_page_rescans() = runTest {
        for (changed in listOf(true, false)) {
            val handOver = FakeHandOver()
            val counting = CountingRomsSource(source)
            val state = asking(handOver, MemorySettings(ContentRef("Home")), counting)
            state.load(); advanceUntilIdle()
            state.openSettings(SettingsSection.DEFAULT_EMULATORS)
            if (changed) state.cycleDefaultTag("gba")                    // the index no longer fits
            handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
            assertEquals(mk, state.switcher().live?.gamePath)
            counting.calls.clear()
            state.goHome(); advanceUntilIdle()
            assertEquals(changed, "listChildren:Home/Roms" in counting.calls, "changed=$changed")
            assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        }
    }

    // A setup step Home never leaves is not left through a switcher over it either.
    @Test fun home_from_a_switcher_over_a_setup_step_lands_back_on_it() = runTest {
        val handOver = FakeHandOver()
        val state = asking(handOver, MemorySettings(null))
        state.load(); advanceUntilIdle()
        val step = assertIs<Screen.PickFolder>(state.screen.value)
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
        state.switcher()
        state.goHome(); advanceUntilIdle()
        assertEquals(step, state.screen.value)
        state.goHome(); advanceUntilIdle()
        assertEquals(step, state.screen.value)
    }

    // B while its cards are being read drops the request, and the game is told.
    @Test fun a_request_dropped_while_its_cards_load_is_taken() = runTest {
        val handOver = FakeHandOver()
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val data = SlowUserData(recents = listOf(Recent(mk)))
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), data, compute = UnconfinedTestDispatcher(testScheduler), switcherHandOver = handOver), scope)
        state.load(); advanceUntilIdle()
        handOver.requests.value = SwitcherRequest(1, mk, null, alive = true)
        assertTrue(handOver.taken.isEmpty())
        state.back()
        assertEquals(listOf(1L), handOver.taken)
        advanceUntilIdle()
        assertIs<Screen.Systems>(state.screen.value)
    }
}
