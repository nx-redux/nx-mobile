package com.nxredux.mobile.runner

import com.nxredux.mobile.layout.DsKind

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The tip that SELECT + Left / Right changes the 3DS screen layout ([LayoutTip.due]): each launch until hidden. */
class LayoutTipTest {
    @Test fun dueOnAFirst3dsGameWhereTheChordWorks() {
        assertTrue(LayoutTip.due(n3ds = true, skinShown = false, skinLayouts = false, hidden = false))   // no skin
        assertTrue(LayoutTip.due(n3ds = true, skinShown = true, skinLayouts = true, hidden = false))     // a regular phone's landscape skin
    }

    @Test fun notWhereTheChordDoesNothingOrOnceShown() {
        assertFalse(LayoutTip.due(n3ds = true, skinShown = true, skinLayouts = false, hidden = false))   // the Fold's skin places the screens
        assertFalse(LayoutTip.due(n3ds = true, skinShown = false, skinLayouts = false, hidden = true))   // hidden for good from its button
        assertFalse(LayoutTip.due(n3ds = false, skinShown = false, skinLayouts = false, hidden = false)) // not a 3DS game
    }

    @Test fun namesTheLayoutChordAndTheSwap() {
        assertTrue(LayoutTip.TEXT.startsWith("SELECT + Left / Right"))
        assertTrue("L3 or SELECT + L swaps" in LayoutTip.TEXT)
        assertTrue("Multiplayer → Local Wireless" in LayoutTip.TEXT)
    }

    @Test fun thePspTipNamesOnlyItsLocalWireless() {
        assertEquals("Play with nearby devices: Game Settings → Multiplayer → Local Wireless", LayoutTip.PSP_TEXT)
    }

    @Test fun theWiiuTipNamesItsChordsWithoutL3() {
        assertTrue(LayoutTip.WIIU_TEXT.startsWith("SELECT + Left / Right changes the screen layout\nSELECT + L swaps the screens\n"))
        assertTrue("Multiplayer → Local Online" in LayoutTip.WIIU_TEXT)
        assertFalse("L3" in LayoutTip.WIIU_TEXT)
        assertEquals(LayoutTip.WIIU_TEXT, LayoutTip.text(wiiu = true, downloadPlayRow = false))
        assertEquals(LayoutTip.TEXT, LayoutTip.text(wiiu = false, downloadPlayRow = false))
    }

    @Test fun aDownloadPlayRowsTipLeavesLocalWirelessOut() {
        val tip = LayoutTip.text(wiiu = false, downloadPlayRow = true)
        assertTrue("SELECT + Left / Right" in tip && "swaps the screens" in tip)
        assertFalse("Local Wireless" in tip)
    }

    @Test fun eachConsoleHidesOnlyItsOwnTip() {
        for (console in DsKind.entries) {
            val flags = DsKind.entries.associateWith { it == console }
            for (asked in DsKind.entries) {
                assertEquals(
                    asked == console,
                    LayoutTip.hidden(asked, ds = flags.getValue(DsKind.DS), n3ds = flags.getValue(DsKind.N3DS), wiiu = flags.getValue(DsKind.WIIU)),
                    "$asked with only $console hidden",
                )
            }
        }
    }
}
