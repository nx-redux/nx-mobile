package com.nxredux.mobile.ui

import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope

/** Search: the prompt, the global results and a search inside one list. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateSearchTest : AppStateRig() {
    @Test fun start_opens_the_search_prompt_and_a_confirms_it() = runTest {
        val runner = RecordingRunner()
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), runner, RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onButton(NxButton.START)
        assertNotNull(assertIs<Screen.Systems>(state.screen.value).search)
        state.onButton(NxButton.START)
        assertNull(assertIs<Screen.Systems>(state.screen.value).search)
    }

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

    @Test fun start_on_the_search_results_searches_every_game_again() = runTest {
        val state = searchState()
        state.showSearch("kart")
        state.onButton(NxButton.START)
        assertEquals("kart", assertIs<Screen.Games>(state.screen.value).search)
        state.searchDraft(" mario "); state.onButton(NxButton.A)
        val again = assertIs<Screen.Games>(state.screen.value)
        assertEquals(ListSource.Search("mario"), again.source)
        assertEquals(setOf("SFC", "GB"), again.entries.map { it.system.tag }.toSet())
        assertEquals("mario", state.lastSearch)
        assertTrue(state.back())   // one step: the results replaced the first ones
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun search_lists_matches_across_consoles_and_a_launches() = runTest {
        val runner = RecordingRunner()
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), runner, RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        val menu = state.screen.value
        state.showSearch("   ")
        assertSame(menu, state.screen.value)
        assertEquals("", state.lastSearch)
    }
}
