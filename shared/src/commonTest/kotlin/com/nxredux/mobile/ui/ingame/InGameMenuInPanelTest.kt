package com.nxredux.mobile.ui.ingame

import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.options.OptionGroup
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The in-game menu hosted in the dual-screen panel ([InGameMenuModel.setInPanel]): the header and the menu's pages only. */
class InGameMenuInPanelTest {
    private val tag = "GBA"
    private fun model(inPanel: Boolean = true) = InGameMenuModel("Tetris", slotCount = 8, initialSlot = 2).apply {
        setFrontend(FrontendOptions.defaults(tag), listOf("Aspect.png"), emptySet(), tag)
        setInPanel(inPanel)
    }

    private fun InGameMenuModel.openDisplay(): InGameMenuModel {
        val options = state.page.rows.indexOfFirst { it.label == "Options" }
        select(options); activate(options)
        activate(state.page.rows.indexOfFirst { it.label == "Display" })
        assertEquals(PageKind.Settings(OptionGroup.DISPLAY), state.page.kind)
        return this
    }

    @Test fun in_the_panel_the_menu_has_no_tabs() {
        val m = model()
        m.setCheats(emptyList(), "", "Tetris.gb.cht"); m.cheatsAvailable = true
        assertFalse(m.panelBeside)
        assertFalse(menuTabsShown(m.state, m.panelBeside))
        m.press(NxButton.UP)                                 // the first word: no tab row to go up to
        assertNull(m.state.panelFocus)
        m.press(NxButton.R1)                                 // no tab to step to
        assertEquals(GamePanelTab.SHORTCUTS, m.state.panelTab)
        assertEquals(PageKind.Root, m.state.page.kind)
    }

    @Test fun out_of_the_panel_the_tabs_come_back() {
        val m = model()
        m.setInPanel(false)
        assertTrue(m.panelBeside)
        assertTrue(menuTabsShown(m.state, m.panelBeside))
    }

    @Test fun in_the_panel_b_on_the_root_closes() {
        assertEquals(MenuEffect.Close, model().press(NxButton.B))
    }

    @Test fun in_the_panel_a_visual_row_changes_in_place() {
        val m = model().openDisplay()
        assertTrue((m.state.page.rows[0] as MenuRow.Option).visual)   // Screen Scaling
        assertNull(m.press(NxButton.RIGHT))                                         // the sides wait for A
        m.press(NxButton.A)                                                         // its picker, in place
        assertTrue(m.state.popup is MenuPopup.Picker)
        assertEquals(PageKind.Settings(OptionGroup.DISPLAY), m.state.page.kind)   // no live preview strip
        m.closePopup()
        m.setChoice(0, 0)
        assertEquals(PageKind.Settings(OptionGroup.DISPLAY), m.state.page.kind)
    }

    @Test fun in_the_panel_a_or_a_tap_on_a_visual_row_opens_no_live_preview() {
        val display = PageKind.Settings(OptionGroup.DISPLAY)
        for (i in model().openDisplay().state.page.rows.indices) {
            val m = model().openDisplay()
            if ((m.state.page.rows[i] as? MenuRow.Option)?.visual != true) continue
            m.select(i)
            m.press(NxButton.A)
            m.state.popup?.let { m.closePopup() }
            assertEquals(display, m.state.page.kind, "A on row $i")
            m.activate(i)
            m.state.popup?.let { m.closePopup() }
            assertEquals(display, m.state.page.kind, "tap on row $i")
            m.openPicker(i)
            m.state.popup?.let { m.closePopup() }
            assertEquals(display, m.state.page.kind, "picker on row $i")
            m.press(NxButton.LEFT)
            assertEquals(display, m.state.page.kind, "LEFT on row $i")
        }
    }

    // No strip in the panel: a visual row of segments changes as any other, A first, then LEFT / RIGHT either way, B done.
    @Test fun in_the_panel_a_starts_changing_a_visual_row_of_segments() {
        val m = model().openDisplay()
        val i = m.state.page.rows.indexOfFirst { it is MenuRow.Option && it.visual && it.control == NxSettingControl.SEGMENTED }
        assertTrue(i >= 0, "a visual row of segments on Display")
        m.select(i)
        assertEquals(Hint(NxButton.A, "Change"), hintsFor(m.state.page, m.state.page.rows[i], inPanel = m.state.inPanel).first())
        val start = (m.state.page.rows[i] as MenuRow.Option).index
        m.press(NxButton.A)
        assertTrue(m.state.editing)
        assertEquals(start, (m.state.page.rows[i] as MenuRow.Option).index)   // A changes nothing yet
        m.press(NxButton.RIGHT)
        assertNotEquals(start, (m.state.page.rows[i] as MenuRow.Option).index)
        m.press(NxButton.LEFT)
        assertEquals(start, (m.state.page.rows[i] as MenuRow.Option).index)   // and back
        m.press(NxButton.B)
        assertFalse(m.state.editing)
        assertEquals(PageKind.Settings(OptionGroup.DISPLAY), m.state.page.kind)
    }

    @Test fun moving_into_the_panel_leaves_a_live_preview() {
        val m = model(inPanel = false).openDisplay()
        m.press(NxButton.A)
        assertTrue(m.state.page.kind is PageKind.Adjust)
        m.setInPanel(true)
        assertEquals(PageKind.Settings(OptionGroup.DISPLAY), m.state.page.kind)
    }

    @Test fun the_picture_shows_undimmed_on_a_visual_row() {
        val m = model().openDisplay()
        assertTrue(livePreviewRow(m.state))                 // Screen Scaling: its change shows on the picture
        val plain = m.state.page.rows.indexOfFirst { it is MenuRow.Option && !it.visual }
        m.select(plain)
        assertFalse(livePreviewRow(m.state))
        m.press(NxButton.B)
        assertFalse(livePreviewRow(m.state))                 // the Options page
    }
}
