package com.nxredux.mobile.ui.ingame

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.options.OptionGroup
import com.nxredux.mobile.ui.components.menuTabWordCentre
import com.nxredux.mobile.ui.components.nxRowCountFor
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.settingsSplit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The two-pane in-game menu: the Settings / RetroAchievements split rule on the overlay's own area, the root
 * beside the game panel (or the slot card), a deeper page beside its parent (column browser), and the split-only input.
 */
class InGameMenuSplitTest {
    private val tag = "N64"

    private fun model(split: Boolean = true) = InGameMenuModel("Tetris", slotCount = 8, initialSlot = 2).apply {
        setFrontend(FrontendOptions.defaults(tag), emptyList(), emptySet(), tag)
        this.split = split
    }

    private fun InGameMenuModel.onRow(label: String) = select(state.page.rows.indexOfFirst { it.label == label })

    // The window, as Settings decides, not the overlay's band-reduced area: portrait never splits.
    @Test fun theMenuSplitsOnTheWindowByTheSettingsRule() {
        assertTrue(settingsSplit(DpSize(933.dp, 704.dp)))    // the unfolded Fold in landscape
        assertTrue(settingsSplit(DpSize(800.dp, 360.dp)))    // a phone in landscape
        assertFalse(settingsSplit(DpSize(412.dp, 915.dp)))   // a phone in portrait
        assertFalse(settingsSplit(DpSize(673.dp, 841.dp)))   // the unfolded Fold in portrait
    }

    @Test fun theRootSitsBesideTheGamePanelTheSlotCardOrTheOptionsPreview() {
        for (split in listOf(true, false)) {
            val m = model(split)
            m.onRow("Save")
            assertEquals(MenuPanes(m.state.stack[0], MenuPaneContent.Slots, focusLeft = true), menuPanes(m.state, split))
            m.onRow("Options")
            val preview = assertIs<MenuPaneContent.Page>(menuPanes(m.state, split)!!.right).page
            assertEquals(m.state.preview, preview)
            assertEquals(PageKind.Options, preview.kind)
            assertTrue(menuPanes(m.state, split)!!.focusLeft)
            for (row in listOf("Continue", "Quit")) {
                m.onRow(row)
                assertEquals(MenuPanes(m.state.stack[0], MenuPaneContent.Panel, focusLeft = true), menuPanes(m.state, split))
            }
            assertEquals(1, m.state.stack.size)
        }
    }

    // Portrait too: the Options page beside the dimmed root, in the root's columns; a category from it draws whole.
    @Test fun theOptionsPageSitsBesideTheRootInBothOrientations() {
        for (split in listOf(true, false)) {
            val m = model(split)
            m.onRow("Options"); m.press(NxButton.A)
            val panes = menuPanes(m.state, split)!!
            assertFalse(panes.focusLeft)
            assertEquals(PageKind.Root, panes.left.kind)
            assertEquals("Options", panes.left.rows[panes.left.selected].label)
            assertEquals(m.state.page, assertIs<MenuPaneContent.Page>(panes.right).page)
            m.onRow("Display"); m.press(NxButton.A)
            assertEquals(PageKind.Settings(OptionGroup.DISPLAY), m.state.page.kind)
            assertNull(menuPanes(m.state, split))
        }
    }

    // A narrow portrait (the Flip): the Options words don't fit beside the root's, so the shortcuts stay and the page opens whole.
    @Test fun inPortraitAnOptionsPageThatDoesNotFitBesideTheRootKeepsThePanelAndOpensWhole() {
        val m = model(split = false)
        m.onRow("Options")
        assertEquals(MenuPaneContent.Panel, menuPanes(m.state, split = false, optionsBeside = false)!!.right)
        assertTrue(menuTabsShown(m.state))
        m.press(NxButton.A)                                  // A opens it
        assertEquals(PageKind.Options, m.state.page.kind)
        assertNull(menuPanes(m.state, split = false, optionsBeside = false))   // drawn whole
        // Split, the rule never applies.
        assertIs<MenuPaneContent.Page>(menuPanes(m.state, split = true, optionsBeside = false)!!.right)
    }

    // Display, Controls, Gameplay, Audio, Emulator, Save Changes and their pages: one column, the full width, split or not.
    @Test fun aPageUnderOptionsDrawsWholeOnAWideWindowToo() {
        val m = model()
        m.onRow("Options"); m.press(NxButton.A)
        for (group in listOf("Display", "Controls", "Gameplay", "Audio")) {
            m.onRow(group); m.press(NxButton.A)
            assertIs<PageKind.Settings>(m.state.page.kind)
            assertNull(menuPanes(m.state))
            m.press(NxButton.B)
        }
    }

    @Test fun adjustAndMessagePagesDrawWhole() {
        val m = model()
        m.onRow("Options"); m.press(NxButton.A)
        m.onRow("Display"); m.press(NxButton.A)
        val visual = m.state.page.rows.indexOfFirst { (it as? MenuRow.Option)?.visual == true }
        m.activate(visual)
        assertIs<PageKind.Adjust>(m.state.page.kind)
        assertNull(menuPanes(m.state))
        m.showMessage("Hello", "World")
        assertNull(menuPanes(m.state))
    }

    @Test fun rightOnTheRootOpensARowThatOpensAPageDeeper() {
        val m = model()
        m.onRow("Continue")
        assertNull(m.press(NxButton.RIGHT))                  // no shortcut tiles to enter: RIGHT stays on the words
        assertEquals(PageKind.Root, m.state.page.kind)
        assertNull(m.state.panelFocus)
        m.onRow("Options")
        m.press(NxButton.RIGHT)
        assertEquals(PageKind.Options, m.state.page.kind)
        m.onRow("Display")
        m.press(NxButton.RIGHT)
        assertEquals(PageKind.Settings(OptionGroup.DISPLAY), m.state.page.kind)
    }

    @Test fun rightStillChangesValuesWhenSplit() {
        val m = model()
        m.onRow("Save")
        m.press(NxButton.RIGHT)
        assertEquals(3, m.state.slotIndex)
        assertEquals(1, m.state.stack.size)
    }

    // Options previews its page, not the panel: RIGHT moves into it, as A (as Save / Load's RIGHT works their card).
    @Test fun rightOnTheOptionsRowOpensItsPageWhenNotSplit() {
        val m = model(split = false)
        m.onRow("Options")
        assertNull(m.press(NxButton.RIGHT))
        assertEquals(PageKind.Options, m.state.page.kind)
        assertEquals(0, m.state.page.selected)
        assertNull(m.state.panelFocus)
    }

    // LEFT/RIGHT go between pages whether or not the menu splits: RIGHT opens a row's page, LEFT comes back.
    @Test fun rightOpensASubmenuDeeperAndBComesBackWhenNotSplit() {
        val m = model(split = false)
        m.onRow("Options"); m.press(NxButton.A)
        m.onRow("Display")
        assertNull(m.press(NxButton.RIGHT))
        assertEquals(PageKind.Settings(OptionGroup.DISPLAY), m.state.page.kind)
        assertNull(m.press(NxButton.B))   // one page: LEFT / RIGHT change its rows, B comes back
        assertEquals(PageKind.Options, m.state.page.kind)
        assertEquals("Display", m.state.page.rows[m.state.page.selected].label)
    }

    // A page under Options draws whole when split too: LEFT on a setting holds (no pane to go to); on the Options page
    // beside the root it comes back to the root.
    @Test fun leftOnASettingRowUnderOptionsHoldsAndOnOptionsComesBackWhenSplit() {
        val m = model()
        m.onRow("Options"); m.press(NxButton.RIGHT)
        m.onRow("Display"); m.press(NxButton.RIGHT)
        assertEquals(PageKind.Settings(OptionGroup.DISPLAY), m.state.page.kind)
        m.select(m.state.page.rows.indexOfFirst { it is MenuRow.Option && !it.visual })
        assertNull(m.press(NxButton.RIGHT))                  // a setting: nothing (A changes it)
        assertNull(m.press(NxButton.LEFT))
        assertEquals(PageKind.Settings(OptionGroup.DISPLAY), m.state.page.kind)
        assertNull(m.press(NxButton.B))
        assertEquals(PageKind.Options, m.state.page.kind)
        assertNull(m.press(NxButton.LEFT))
        assertEquals(PageKind.Root, m.state.page.kind)
        assertEquals("Options", m.state.page.rows[m.state.page.selected].label)
    }

    @Test fun aTapOnTheParentPaneOpensThatRowInPlaceOfTheCurrentPage() {
        val m = model()
        m.onRow("Options"); m.press(NxButton.A)
        m.onRow("Display"); m.press(NxButton.A)
        val controls = m.state.stack[1].rows.indexOfFirst { it.label == "Controls" }
        m.tapParent(PageKind.Options, controls)
        assertEquals(listOf(PageKind.Root, PageKind.Options, PageKind.Settings(OptionGroup.CONTROLS)), m.state.stack.map { it.kind })
        assertEquals(controls, m.state.stack[1].selected)
        // nxTap's second call (and a tap on the row already open) finds it open: nothing changes.
        m.tapParent(PageKind.Options, controls)
        assertEquals(listOf(PageKind.Root, PageKind.Options, PageKind.Settings(OptionGroup.CONTROLS)), m.state.stack.map { it.kind })
    }

    @Test fun aTapOnAParentRowThatOpensNothingFocusesThatLevel() {
        val m = model()
        m.onRow("Options"); m.press(NxButton.A)
        val quit = m.state.stack[0].rows.indexOfFirst { it.label == "Quit" }
        assertNull(m.tapParent(PageKind.Root, quit))
        assertEquals(listOf(PageKind.Root), m.state.stack.map { it.kind })
        assertEquals(quit, m.state.page.selected)
        // The second call of the same tap: the root is no longer a parent pane, so it does not quit.
        assertNull(m.tapParent(PageKind.Root, quit))
        assertEquals(1, m.state.stack.size)
    }

    @Test fun aOnAPanelTabRowOpensNoPageBesideTheRoot() {
        val m = model()
        m.setPlayers(listOf(PlayerSlotRow("a", "Pad A", connected = true), PlayerSlotRow(null, "", connected = false)), listOf(PlayerPadRow("a", "Pad A"), PlayerPadRow("b", "Pad B")))
        val continueRow = m.state.page.rows.indexOfFirst { it.label == "Continue" }
        m.select(continueRow)
        m.panelEvent(GamePanelEvent.SelectTab(GamePanelTab.PLAYERS))
        assertNull(m.press(NxButton.A))                     // off the Menu tab no focus is its tab row: the rows are the tab's own
        assertEquals(listOf(PageKind.Root), m.state.stack.map { it.kind })
        assertEquals(continueRow, m.state.page.selected)
    }

    @Test fun root_list_narrower_in_portrait() {
        assertTrue(rootListShare(portrait = true) < rootListShare(portrait = false))
        assertEquals(0.34f, rootListShare(portrait = false))
    }

    @Test fun root_list_top_pad_centres_first_pill_on_tab_words() {
        val short = 24.dp
        assertEquals(menuTabWordCentre() - short / 2, rootListTopPad(short))
        assertEquals(0.dp, rootListTopPad(80.dp))   // a taller row starts right under the header
    }

    @Test fun portrait_rows_are_never_taller_than_landscape_rows() {
        val own = menuRowHeight(400.dp, null)
        assertEquals(400.dp / nxRowCountFor(400.dp), own)
        val land = 360.dp / nxRowCountFor(360.dp)
        assertEquals(minOf(own, land), menuRowHeight(400.dp, 360.dp))
        assertTrue(menuRowHeight(400.dp, 360.dp) <= own)
    }

    @Test fun breadcrumb_shows_path_on_whole_width_submenus_only() {
        val m = model()
        assertEquals(emptyList(), menuBreadcrumb(m.state, hasPanes = true))
        m.onRow("Options"); m.press(NxButton.A)
        assertEquals(emptyList(), menuBreadcrumb(m.state, hasPanes = true))
        assertEquals(listOf("Options"), menuBreadcrumb(m.state, hasPanes = false))
        m.onRow("Display"); m.press(NxButton.A)
        assertEquals(listOf("Options", "Display"), menuBreadcrumb(m.state, hasPanes = false))
        m.onRow("Shaders"); m.press(NxButton.A)
        assertEquals(listOf("Options", "Display", "Shaders"), menuBreadcrumb(m.state, hasPanes = false))
        m.showMessage("Hello", "World")
        assertEquals(emptyList(), menuBreadcrumb(m.state, hasPanes = false))
    }
}
