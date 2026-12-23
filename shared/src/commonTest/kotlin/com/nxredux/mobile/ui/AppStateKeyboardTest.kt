package com.nxredux.mobile.ui

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.ui.keyboard.EntryFocus
import com.nxredux.mobile.ui.keyboard.Key
import com.nxredux.mobile.ui.keyboard.KeyPage
import com.nxredux.mobile.ui.keyboard.KeyPos
import com.nxredux.mobile.ui.keyboard.NxKeys
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope

/** The app's own keyboard under the menu's prompts. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateKeyboardTest : AppStateRig() {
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
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), searchSource(), RecordingRunner(), RecordingPicker(), ownKeyboard = true, pasteText = { "te\ntris" }, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler))).also { it.load() }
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
