package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.GameSession
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.ToolPins
import com.nxredux.mobile.ui.components.nxTap
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred

/** Play time in the menu: Game Tracker and the game info the lists carry. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateGameTimeTest : AppStateRig() {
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), FakeUserData(recents = listOf(Recent(tetris))),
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), src, RecordingRunner(), RecordingPicker(), FakeUserData(),
            indexStore = store, gameTime = data, privateFiles = files, compute = UnconfinedTestDispatcher(testScheduler)), scope)
        state.load(); advanceUntilIdle()
        assertNull(store.text)
        state.selectHome { it is MainRow.PinnedTool }
        state.onButton(NxButton.A); advanceUntilIdle()
        assertEquals("$media/boxart/Tetris.png", assertIs<Screen.GameTime>(state.screen.value).rows.single().art)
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
}
