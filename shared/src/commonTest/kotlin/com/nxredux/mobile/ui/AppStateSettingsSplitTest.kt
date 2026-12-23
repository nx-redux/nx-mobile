package com.nxredux.mobile.ui

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.ui.components.NxPadA
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.components.nxSettingRowTap
import com.nxredux.mobile.ui.components.nxTap
import com.nxredux.mobile.ui.components.padA
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Settings in two panes: moving between the categories and the page, sub-pages, and taps on either side. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateSettingsSplitTest : AppStateRig() {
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
}
