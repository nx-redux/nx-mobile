package com.nxredux.mobile.ui

import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope

/** The DS and 3DS Download Play consoles: their rows, the question over an empty one, and the switches that hide them. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateDownloadPlayTest : AppStateRig() {
    @Test fun library_clears_download_play_data_after_asking() = runTest {
        val data = object : com.nxredux.mobile.runner.DownloadPlayData {
            var size = 26_000_000L
            override fun sizeBytes(): Long = size
            override fun clear(): Long = size.also { size = 0 }
        }
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler), downloadPlayData = data), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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

    // A guest without 3DS games still gets 3DS Download Play: a Nintendo 3DS console holding just its row.
    @Test fun the_3ds_download_play_console_joins_the_consoles_when_switched_on() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), n3dsDownloadPlay = true)
        state.load()
        assertEquals(listOf("games", "GB", "GBA", "3DS", "NDS", "tools"), rowKinds(state))
    }

    private fun open3ds(state: AppState) {
        val n3ds = assertIs<Screen.Systems>(state.screen.value).tabs.flatMap { it.rows }.filterIsInstance<MainRow.System>().first { it.system.tag == "3DS" }
        state.openList(ListSource.Console(n3ds.systems))
    }

    // The empty console asks once whether to keep it; Keep stops the question and leaves everything as it was.
    @Test fun an_empty_3ds_console_asks_to_keep_download_play_and_keep_stops_asking() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, n3dsDownloadPlay = true)
        state.load()
        open3ds(state)
        assertEquals(DownloadPlayAsk("3DS"), state.downloadPlayAsk.value)
        state.onButton(NxButton.A)                                       // the A that opened it: ignored
        assertEquals(DownloadPlayAsk("3DS"), state.downloadPlayAsk.value)
        advanceTimeBy(ANDROID_ASK_GUARD_MILLIS + 1); runCurrent()
        state.onButton(NxButton.A)                                       // Keep, lit first
        assertNull(state.downloadPlayAsk.value)
        assertEquals(setOf("3DS"), settings.downloadPlayAsked)
        assertTrue(settings.downloadPlayOff.isEmpty())
        state.onButton(NxButton.B)
        open3ds(state)
        assertNull(state.downloadPlayAsk.value)
        assertEquals(listOf("games", "GB", "GBA", "3DS", "NDS", "tools"), rowKinds(state.also { it.onButton(NxButton.B) }))
    }

    @Test fun hide_drops_the_empty_3ds_console_and_says_where_to_turn_it_back_on() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, n3dsDownloadPlay = true)
        state.load()
        open3ds(state)
        advanceTimeBy(ANDROID_ASK_GUARD_MILLIS + 1); runCurrent()
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.downloadPlayAsk.value?.focus)
        state.onButton(NxButton.A)                                       // Hide
        assertIs<Screen.Systems>(state.screen.value)                      // the empty list closes at once, before the refresh
        runCurrent()
        assertNull(state.downloadPlayAsk.value)
        assertEquals(setOf("3DS"), settings.downloadPlayOff)
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))   // back on the menu, the console gone
        assertEquals("3DS Download Play is off.", state.notice.value)
    }

    @Test fun b_closes_the_download_play_question_unanswered_so_it_asks_again() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, n3dsDownloadPlay = true)
        state.load()
        open3ds(state)
        state.onButton(NxButton.B)
        assertNull(state.downloadPlayAsk.value)
        assertIs<Screen.Games>(state.screen.value)                        // the list stays under it
        assertTrue(settings.downloadPlayAsked.isEmpty())
        state.onButton(NxButton.B)
        open3ds(state)
        assertEquals(DownloadPlayAsk("3DS"), state.downloadPlayAsk.value)
    }

    @Test fun a_ds_console_with_games_never_asks_about_download_play() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), ndsDownloadPlay = true)
        state.load()
        val nds = assertIs<Screen.Systems>(state.screen.value).tabs.flatMap { it.rows }.filterIsInstance<MainRow.System>().first { it.system.tag == "NDS" }
        state.openList(ListSource.Console(nds.systems))
        assertNull(state.downloadPlayAsk.value)
        assertEquals(com.nxredux.mobile.runner.DsMenu.TITLE, assertIs<Screen.Games>(state.screen.value).entries[0].game.shownName)
    }

    // A console with games keeps its list object when its row comes or goes, so its cached rows must not outlive the switch.
    @Test fun the_switch_drops_the_row_from_a_ds_console_with_games_seen_before() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, ndsDownloadPlay = true)
        state.load()
        fun openDs() = state.openList(ListSource.Console(
            assertIs<Screen.Systems>(state.screen.value).tabs.flatMap { it.rows }.filterIsInstance<MainRow.System>().first { it.system.tag == "NDS" }.systems,
        ))
        openDs()
        assertEquals(com.nxredux.mobile.runner.DsMenu.TITLE, assertIs<Screen.Games>(state.screen.value).entries[0].game.shownName)
        state.onButton(NxButton.B)
        state.openSettingsMenu()
        repeat(1 - state.selection.value.index) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A)
        assertEquals(SettingsSection.EMULATORS, assertIs<Screen.Settings>(state.screen.value).section)
        repeat(assertIs<Screen.Settings>(state.screen.value).rows.size - 1 - state.selection.value.index) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A); runCurrent()                         // DS: off
        assertEquals(setOf("NDS"), settings.downloadPlayOff)
        state.onButton(NxButton.B); state.onButton(NxButton.B); runCurrent()
        openDs()
        assertTrue(assertIs<Screen.Games>(state.screen.value).entries.none { it.game.shownName == com.nxredux.mobile.runner.DsMenu.TITLE })
    }

    @Test fun only_an_empty_console_with_download_play_on_and_unanswered_is_asked_about() {
        assertNull(DownloadPlayAsk.askFor(listOf(SystemFolder("Nintendo 3DS", "3DS", null, emptyList())), { true }, setOf("3DS")))
        assertEquals(DownloadPlayAsk("3DS"), DownloadPlayAsk.askFor(listOf(SystemFolder("Nintendo 3DS", "3DS", null, emptyList())), { true }, emptySet()))
        assertNull(DownloadPlayAsk.askFor(listOf(SystemFolder("Nintendo 3DS", "3DS", null, emptyList())), { false }, emptySet()))
    }

    // The Download Play switch: off drops the row and the empty console, on brings them back; either way it is never asked.
    @Test fun the_emulators_switch_turns_3ds_download_play_off_and_on() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, n3dsDownloadPlay = true, ndsDownloadPlay = true)
        state.load()
        state.openSettingsMenu()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Emulators
        val emu = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("DS Download Play", "3DS Download Play"), emu.rows.takeLast(2).map { it.label })
        assertEquals(listOf("On", "On"), emu.rows.takeLast(2).map { it.secondary })
        repeat(emu.rows.size - 1) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A); runCurrent()                         // 3DS: off
        assertEquals(setOf("3DS"), settings.downloadPlayOff)
        assertEquals(setOf("3DS"), settings.downloadPlayAsked)
        assertEquals("Off", assertIs<Screen.Settings>(state.screen.value).rows.last().secondary)
        state.onButton(NxButton.B); state.onButton(NxButton.B); runCurrent()
        assertEquals(listOf("games", "GB", "GBA", "NDS", "tools"), rowKinds(state))
        state.openSettingsMenu()
        repeat(1 - state.selection.value.index) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A)
        assertEquals(SettingsSection.EMULATORS, assertIs<Screen.Settings>(state.screen.value).section)
        repeat(assertIs<Screen.Settings>(state.screen.value).rows.size - 1 - state.selection.value.index) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A); runCurrent()                         // 3DS: on again
        assertTrue(settings.downloadPlayOff.isEmpty())
        state.onButton(NxButton.B); state.onButton(NxButton.B); runCurrent()
        assertEquals(listOf("games", "GB", "GBA", "3DS", "NDS", "tools"), rowKinds(state))
        open3ds(state)
        assertNull(state.downloadPlayAsk.value)                          // set by the switch: not asked
    }
}
