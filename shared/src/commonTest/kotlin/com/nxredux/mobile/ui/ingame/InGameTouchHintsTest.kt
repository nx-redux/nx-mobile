package com.nxredux.mobile.ui.ingame

import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.HintGlyphs
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.pad.PadProfile
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * No controller and no pad on screen (the full-screen menu of a game without a skin): the hint bar keeps only the hints
 * a tap cannot stand in for ([touchOnlyHints]); everything else is a tap on the row, or Back.
 */
class InGameTouchHintsTest {
    private val root = MenuPage(PageKind.Root, "", emptyList())

    @Test fun rowHintsGoOnTouch() {
        val hints = listOf(Hint(NxButton.A, "Select"), Hint(NxButton.B, "Resume"))
        assertEquals(emptyList<Hint>(), touchOnlyHints(root, hints))
        val quit = listOf(Hint(NxButton.A, "Save & Quit"), Hint(NxButton.X, "Quit"), Hint(NxButton.B, "Resume"))
        assertEquals(emptyList<Hint>(), touchOnlyHints(root, quit))   // a tap on Quit opens the dialog with both
    }

    @Test fun theAchievementsTabKeepsItsFilterAndMute() {
        val l1 = Hint(NxButton.L1, "Tab"); val r1 = Hint(NxButton.R1, "Tab"); val back = Hint(NxButton.B, "Back")
        val y = Hint(NxButton.Y, "Locked only"); val x = Hint(NxButton.X, "Mute")
        val ach = GamePanelTab.ACHIEVEMENTS
        // The tab row (a touch player's focus): Locked only.
        val tabRow = hintsFor(root, null, panelFocus = PanelFocus.Tabs, panelTab = ach)
        assertEquals(listOf(l1, y, back, r1), tabRow)
        assertEquals(listOf(y), touchOnlyHints(root, tabRow, ach))
        // A row: Mute too (a tap on it opens its details).
        assertEquals(listOf(y, x), touchOnlyHints(root, hintsFor(root, null, panelFocus = PanelFocus.Item(0), panelTab = ach), ach))
        // The details: Mute, and Back, which the root's bar has no empty space to stand in for.
        val detail = hintsFor(root, null, panelFocus = PanelFocus.Tabs, panelTab = ach, achievementDetail = true)
        assertEquals(listOf(x, back), touchOnlyHints(root, detail, ach, achievementDetail = true))
    }

    @Test fun otherPanelTabsKeepNone() {
        val players = hintsFor(root, null, panelFocus = PanelFocus.Item(0), panelTab = GamePanelTab.PLAYERS)
        assertEquals(emptyList<Hint>(), touchOnlyHints(root, players, GamePanelTab.PLAYERS))   // a tap on the row steps it
    }

    @Test fun shortcutsKeepNoneAndDefault() {
        val page = MenuPage(PageKind.Shortcuts, "Shortcuts", emptyList())
        val hints = listOf(Hint(NxButton.LEFT, "Change"), Hint(NxButton.X, "None"), Hint(NxButton.Y, "Default"), Hint(NxButton.B, "Back"))
        assertEquals(listOf(Hint(NxButton.X, "None"), Hint(NxButton.Y, "Default")), touchOnlyHints(page, hints))
    }

    @Test fun tabHintsNeedBothButtonsOnThePad() {
        val hints = hintsFor(root, null, panelFocus = PanelFocus.Tabs, panelTab = GamePanelTab.ACHIEVEMENTS)
        val rest = hints.filterNot { it.label == "Tab" }
        fun on(vararg drawn: NxButton) = tabHintsAsDrawn(hints, HintGlyphs.forPad(PadProfile.forTag("FDS"), drawn.toSet()))
        assertEquals(hints, tabHintsAsDrawn(hints, HintGlyphs.STANDARD))   // a controller
        assertEquals(hints, on(NxButton.L1, NxButton.R1))
        assertEquals(rest, on(NxButton.L1))   // the disk system's DISK alone
        assertEquals(rest, on())
    }
}
