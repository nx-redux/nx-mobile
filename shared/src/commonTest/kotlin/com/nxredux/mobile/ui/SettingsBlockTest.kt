package com.nxredux.mobile.ui

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.NxSettingRow
import com.nxredux.mobile.ui.nx.hintBarDrawn
import com.nxredux.mobile.ui.nx.NxFooterKeep
import com.nxredux.mobile.ui.nx.nxFooterKeep
import com.nxredux.mobile.ui.nx.nxKeepRowPx
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Settings section block's geometry: size classes, gutters, the section size, when Back is drawn. */
class SettingsBlockTest {
    @Test fun sizeClasses() {
        assertEquals(SettingsSizeClass.PHONE_UPRIGHT, settingsSizeClass(412f, 915f))
        assertEquals(SettingsSizeClass.PHONE_LANDSCAPE, settingsSizeClass(915f, 412f))
        assertEquals(SettingsSizeClass.TABLET, settingsSizeClass(673f, 841f))
        assertEquals(SettingsSizeClass.TABLET, settingsSizeClass(841f, 673f))
    }

    // The root block rests on the bottom while the room above it is a quarter of the page or more; tighter, it starts near
    // the top, so a short screen doesn't leave a band of nothing over it and the words crowding the foot.
    @Test fun root_block_drops_to_the_bottom_only_with_room_to_spare() {
        assertEquals(380, settingsRootBlockY(total = 700, block = 320, topGap = 40))   // a phone held sideways: on the bottom
        assertEquals(175, settingsRootBlockY(total = 700, block = 525, topGap = 40))   // exactly a quarter left: still on the bottom
        assertEquals(40, settingsRootBlockY(total = 720, block = 600, topGap = 40))    // nx_333: the gap from the top
        assertEquals(10, settingsRootBlockY(total = 720, block = 710, topGap = 40))    // less room than the gap: all of it
        assertEquals(0, settingsRootBlockY(total = 500, block = 900, topGap = 40))     // taller than the page: from the top, scrolling
    }

    // One size on every screen, a phone held upright too.
    @Test fun sectionSize() {
        assertEquals(26.sp, SETTINGS_SECTION_SIZE)
    }

    @Test fun blockPages() {
        assertTrue(settingsBlockPage(Screen.SettingsMenu(settingsCategories())))
        assertTrue(settingsBlockPage(Screen.Settings(SettingsSection.LIBRARY, emptyList())))
        assertTrue(settingsBlockPage(Screen.Settings(SettingsSection.MAIN_MENU, emptyList())))   // Layouts itself
        assertTrue(settingsBlockPage(Screen.Settings(SettingsSection.SAVES, emptyList())))       // a sub-page
        assertTrue(settingsBlockPage(Screen.EmulatorList(emptyList())))
        // A Layouts group too, narrow or wide (its picture under the rows); the Android games picker keeps its grid.
        assertTrue(settingsBlockPage(Screen.Settings(SettingsSection.LAYOUT_HOME, emptyList())))
        assertFalse(settingsBlockPage(Screen.ToolApps(emptyList(), AppPick.GAMES)))
    }

    // A narrow page's first line names every page above it, so a Layouts group's "Home" doesn't read as the Home tab.
    @Test fun narrow_crumb_is_the_whole_path() {
        assertEquals("Settings", settingsNarrowCrumb(Screen.Settings(SettingsSection.LIBRARY, emptyList())))
        assertEquals("Settings / Layouts", settingsNarrowCrumb(Screen.Settings(SettingsSection.LAYOUT_HOME, emptyList())))
        assertEquals("Settings / Library / Saves", settingsNarrowCrumb(Screen.Settings(SettingsSection.IMPORT_SAVES, emptyList())))
        assertEquals("Settings", settingsNarrowCrumb(Screen.EmulatorList(emptyList())))
    }

    @Test fun frameWidthAndLeft() {
        // Room to spare: 560 dp, the right edge at the gutter.
        assertEquals(560.dp, settingsFrameWidth(1200.dp, sectionRight = 250.dp, gutter = 48.dp))
        assertEquals(1200.dp - 48.dp - 560.dp, settingsFrameLeft(1200.dp, sectionRight = 250.dp, gutter = 48.dp))
        // A narrower wide window: the frame gives way, 24 dp clear of the section block.
        assertEquals(800.dp - 48.dp - 250.dp - 24.dp, settingsFrameWidth(800.dp, sectionRight = 250.dp, gutter = 48.dp))
        assertEquals(250.dp + 24.dp, settingsFrameLeft(800.dp, sectionRight = 250.dp, gutter = 48.dp))
        // Too little room: the pane keeps its least width rather than vanishing (and never passes the gutter).
        assertEquals(SETTINGS_FRAME_MIN, settingsFrameWidth(400.dp, sectionRight = 250.dp, gutter = 24.dp))
        assertEquals(200.dp - 24.dp, settingsFrameWidth(200.dp, sectionRight = 250.dp, gutter = 24.dp))
    }

    @Test fun pictureUnderRowsHeight() {
        // The Layouts picture under the rows: the capture's aspect kept inside the mat, at the rows' width.
        assertEquals((8f + 8f + 200f).dp, framedPictureHeight(416.dp, aspect = 2f, mat = 8.dp))
        assertEquals(0.dp, framedPictureHeight(0.dp, aspect = 2f, mat = 8.dp))
    }

    @Test fun layoutPictureWidthBySizeClass() {
        // A phone upright: the window inside the 16 dp gutters.
        assertEquals(412.dp - 32.dp, settingsLayoutPictureWidth(SettingsSizeClass.PHONE_UPRIGHT, 412.dp, sectionRight = 0.dp, gutter = 16.dp))
        // A phone on its side (the wide stage): from the section block's right edge + 24 dp to the right gutter,
        // wider than the 560 dp rows pane.
        val side = settingsLayoutPictureWidth(SettingsSizeClass.PHONE_LANDSCAPE, 915.dp, sectionRight = 180.dp, gutter = 24.dp)
        assertEquals(915.dp - 24.dp - 180.dp - 24.dp, side)
        assertTrue(side!! > settingsFrameWidth(915.dp, sectionRight = 180.dp, gutter = 24.dp))
        // A tablet-class window: the rows' width.
        assertEquals(null, settingsLayoutPictureWidth(SettingsSizeClass.TABLET, 1200.dp, sectionRight = 250.dp, gutter = 48.dp))
        // Never below zero.
        assertEquals(0.dp, settingsLayoutPictureWidth(SettingsSizeClass.PHONE_UPRIGHT, 20.dp, sectionRight = 0.dp, gutter = 16.dp))
    }

    // A touch scroll takes the selected last row out of view: its last laid-out height stands, not the two-line estimate,
    // so the footer decision holds and the list isn't pulled back.
    @Test fun keepUsesTheSelectedRowsLastHeightWhileItIsOutOfView() {
        assertEquals(100, nxKeepRowPx(measured = 100, last = 80, estimate = 160))
        assertEquals(100, nxKeepRowPx(measured = null, last = 100, estimate = 160))   // scrolled out: as last laid out
        assertEquals(160, nxKeepRowPx(measured = null, last = null, estimate = 160))  // never laid out yet
        val rows = listOf(NxSettingRow("A"), NxSettingRow("B", info = "Line"))
        val px = nxKeepRowPx(measured = null, last = 100, estimate = 160)
        assertEquals(NxFooterKeep.FOOTER, nxFooterKeep(rows, 1, footer = true, footerPx = 400, rowPx = px, edge = 60, viewportPx = 620))
        // The estimate would have flipped it.
        assertEquals(NxFooterKeep.ROW_AT_TOP, nxFooterKeep(rows, 1, footer = true, footerPx = 400, rowPx = 160, edge = 60, viewportPx = 620))
    }

    @Test fun padKeepsThePictureInView() {
        val rows = listOf(
            NxSettingRow("Group", section = true), NxSettingRow("A"), NxSettingRow("B"),
            NxSettingRow("", spacer = true),
        )
        // The last row that can be selected (B, index 2) with a footer that fits under it (and the fade edges): the footer.
        assertEquals(NxFooterKeep.FOOTER, nxFooterKeep(rows, 2, footer = true, footerPx = 400, rowPx = 100, edge = 60, viewportPx = 620))
        // Too tall to show whole with the row: the row at the top, the picture as far as fits.
        assertEquals(NxFooterKeep.ROW_AT_TOP, nxFooterKeep(rows, 2, footer = true, footerPx = 900, rowPx = 100, edge = 60, viewportPx = 620))
        assertEquals(NxFooterKeep.ROW_AT_TOP, nxFooterKeep(rows, 2, footer = true, footerPx = 401, rowPx = 100, edge = 60, viewportPx = 620))
        // Any other row, no footer, or nothing selected: the row as any list.
        assertEquals(NxFooterKeep.ROW, nxFooterKeep(rows, 1, footer = true, footerPx = 400, rowPx = 100, edge = 60, viewportPx = 620))
        assertEquals(NxFooterKeep.ROW, nxFooterKeep(rows, 2, footer = false, footerPx = 0, rowPx = 100, edge = 60, viewportPx = 620))
        assertEquals(NxFooterKeep.ROW, nxFooterKeep(rows, -1, footer = true, footerPx = 400, rowPx = 100, edge = 60, viewportPx = 620))
        // A row above taller than the fade is kept whole too, so it does not fit with the picture.
        assertEquals(NxFooterKeep.FOOTER, nxFooterKeep(rows, 2, footer = true, footerPx = 400, rowPx = 100, edge = 60, viewportPx = 620, above = 60))
        assertEquals(NxFooterKeep.ROW_AT_TOP, nxFooterKeep(rows, 2, footer = true, footerPx = 400, rowPx = 100, edge = 60, viewportPx = 620, above = 90))
    }

    @Test fun narrowBlockPages() {
        // The root is the section block alone; a page below it is the rows block, one level at a time.
        assertFalse(settingsNarrowBlock(Screen.SettingsMenu(settingsCategories())))
        assertTrue(settingsNarrowBlock(Screen.Settings(SettingsSection.LIBRARY, emptyList())))
        assertTrue(settingsNarrowBlock(Screen.Settings(SettingsSection.SAVES, emptyList())))
        assertTrue(settingsNarrowBlock(Screen.EmulatorList(emptyList())))
        assertTrue(settingsNarrowBlock(Screen.Settings(SettingsSection.LAYOUT_HOME, emptyList())))   // its picture under the rows
        // The Android games picker draws whole.
        assertFalse(settingsNarrowBlock(Screen.ToolApps(emptyList(), AppPick.GAMES)))
    }

    @Test fun blockLine() {
        assertEquals("Settings / Library", settingsBlockLine("Settings", "Library"))
        assertEquals("Library", settingsBlockLine(null, "Library"))
        assertEquals("Settings", settingsBlockLine("Settings", null))
        assertEquals("", settingsBlockLine(null, ""))
    }

    // Content (a word block, a list's end) sits on a drawn bar row with no inset and rests 16 dp up without one; a skin
    // takes the same rule, there being no skin input.
    @Test fun contentOnTheBarRow() {
        assertTrue(settingsBarRow(hintBar = true, footer = FooterMode.HINTS, hidden = false))
        assertEquals(0.dp, settingsContentBottom(barRow = true))
        assertEquals(16.dp, settingsContentBottom(barRow = false))
    }

    // Button hints hidden, or a touch-only screen: no row, the content's end 16 dp above the foot.
    @Test fun contentWithoutABarRow() {
        assertFalse(settingsBarRow(hintBar = true, footer = FooterMode.HINTS, hidden = true))
        assertFalse(settingsBarRow(hintBar = true, footer = FooterMode.BUTTONS, hidden = false))
        assertFalse(settingsBarRow(hintBar = false, footer = FooterMode.HINTS, hidden = false))
        assertEquals(16.dp, settingsContentBottom(settingsBarRow(hintBar = true, footer = FooterMode.HINTS, hidden = true)))
    }

    // Through the page's own inputs: Button hints shown keep a row on a Tools page (0 dp), hidden take it away (16 dp).
    @Test fun contentFollowsButtonHints() {
        fun bottom(buttonHints: Boolean) = settingsContentBottom(settingsBarRow(true, FooterMode.HINTS, pageHintBarHidden(Screen.RaProfile, buttonHints)))
        assertEquals(0.dp, bottom(buttonHints = true))
        assertEquals(16.dp, bottom(buttonHints = false))
    }

    // A list that ends on the row: its last row, selected, is brought to the viewport's end and no further, with the
    // bottom inset a gap under the viewport (no end padding to scroll in, so the end fade is off over it).
    @Test fun selectedLastRowEndsOnTheViewport() {
        val viewportEnd = 400
        val (_, after) = com.nxredux.mobile.ui.nx.nxKeepRoom(itemSize = 50, before = 50, after = null, fade = 24, viewport = viewportEnd)
        assertEquals(0, after)
        // The last row half under the viewport's end: scrolled by exactly what is under it.
        assertEquals(com.nxredux.mobile.ui.nx.NxKeepInView.By(25), com.nxredux.mobile.ui.nx.nxKeepInViewScroll(9, itemOffset = 375, itemSize = 50, viewportStart = 0, viewportEnd = viewportEnd, lastVisible = 9, rowHeight = 50))
    }

    // A titled list that runs to the foot takes the title's balance too; others keep it under them.
    @Test fun titledBodyToTheFoot() {
        assertEquals(60 to 340, com.nxredux.mobile.ui.nx.nxTitledBodySlot(height = 400, headHeight = 60, shift = 8, toFoot = true))
        assertEquals(60 to 332, com.nxredux.mobile.ui.nx.nxTitledBodySlot(height = 400, headHeight = 60, shift = 8, toFoot = false))
        assertEquals(68 to 332, com.nxredux.mobile.ui.nx.nxTitledBodySlot(height = 400, headHeight = 60, shift = -8, toFoot = false))
    }
}
