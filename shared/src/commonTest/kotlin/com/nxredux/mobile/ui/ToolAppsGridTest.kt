package com.nxredux.mobile.ui

import kotlin.test.Test
import com.nxredux.mobile.ui.nx.NxButton
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ToolAppsGridTest {
    // As many tiles of at least the minimum width as fit inside the page insets, never fewer than one.
    @Test fun columnsFitTheWidth() {
        assertEquals(4, toolAppsColumns(412f, sides = 60f))    // a phone in portrait, 30 dp a side
        assertEquals(1, toolAppsColumns(60f, sides = 60f))     // narrower than a tile: still one
        assertEquals(5, toolAppsColumns(520f, sides = 60f))
        assertEquals(9, toolAppsColumns(870f, sides = 78f))    // a phone in landscape, the camera's 40 and 38
    }

    // Rows 100 px tall, 10 apart; the viewport's whole rows end at 400; row 2 is laid out first, at -30 (partly above).
    @Test fun scrollShowsTheSelectedRowJustWhole() {
        assertEquals(0f, toolAppsScrollDelta(3, 2, -30f, 100f, 10f, 400f))             // row 3 at 80..180: whole
        assertEquals(-30f, toolAppsScrollDelta(2, 2, -30f, 100f, 10f, 400f))           // row 2 cut at the top: to 0
        assertEquals(0f, toolAppsScrollDelta(5, 2, -30f, 100f, 10f, 400f))             // row 5 at 300..400: just whole
        assertEquals(110f, toolAppsScrollDelta(6, 2, -30f, 100f, 10f, 400f))           // row 6 at 410..510, below: its bottom to 400
        assertEquals(-250f, toolAppsScrollDelta(0, 2, -30f, 100f, 10f, 400f))          // a row above, not laid out: its top to 0
        // Under the scroll fade a row with more past it stops clear of the fade at that edge.
        assertEquals(-50f, toolAppsScrollDelta(2, 2, -30f, 100f, 10f, 400f, above = 20f))          // cut at the top: to 20
        assertEquals(-10f, toolAppsScrollDelta(3, 3, 10f, 100f, 10f, 400f, above = 20f))           // whole, but under the top fade
        assertEquals(0f, toolAppsScrollDelta(3, 3, 20f, 100f, 10f, 400f, above = 20f, below = 12f)) // clear of both
        assertEquals(12f, toolAppsScrollDelta(5, 2, -30f, 100f, 10f, 400f, below = 12f))           // whole at 300..400, its end under the bottom fade
        assertEquals(122f, toolAppsScrollDelta(6, 2, -30f, 100f, 10f, 400f, below = 12f))          // below: its bottom to 388
    }

    // The drawer: Y Icons and X Show hidden (Hide hidden while on) lead its hints; the games picker has neither.
    @Test fun drawerHintsOfferIconsAndHidden() {
        val off = toolAppsHints(drawer = true, showHidden = false)
        assertEquals(listOf("Icons", "Show hidden", "Options", "Back", "Open"), off.map { it.label })
        assertEquals(listOf(NxButton.Y, NxButton.X, NxButton.MENU, NxButton.B, NxButton.A), off.map { it.button })
        assertEquals("Hide hidden", toolAppsHints(drawer = true, showHidden = true)[1].label)
        assertEquals(listOf("Back", "Select"), toolAppsHints(drawer = false, showHidden = false).map { it.label })
    }

    // The drawer carries no in-Tools badge and fades hidden apps; the games picker badges and fades by membership.
    @Test fun drawerTilesFadeHiddenAppsAndCarryNoBadge() {
        val inTools = ToolAppRow("a", "A", shown = true)
        val hidden = ToolAppRow("b", "B", shown = false, hidden = true)
        assertFalse(toolAppBadged(drawer = true, inTools))
        assertTrue(toolAppBadged(drawer = false, inTools))
        assertFalse(toolAppDimmed(drawer = true, inTools))
        assertTrue(toolAppDimmed(drawer = true, hidden))
        assertTrue(toolAppDimmed(drawer = false, hidden))
    }

    // A hidden drawer app fades further than a picker app not yet added.
    @Test fun hiddenDrawerAppsFadeFurtherThanPickerApps() {
        val hidden = ToolAppRow("b", "B", shown = false, hidden = true)
        assertEquals(0.25f, toolAppAlpha(drawer = true, hidden))
        assertEquals(0.5f, toolAppAlpha(drawer = false, hidden))
        assertEquals(1f, toolAppAlpha(drawer = true, ToolAppRow("a", "A", shown = true)))
    }

    // An empty drawer whose apps are all hidden says so and offers X; otherwise nothing else is installed.
    @Test fun anEmptyDrawerOffersHiddenApps() {
        assertEquals("Every app is hidden", toolAppsEmpty(drawer = true, hasHidden = true).title)
        assertEquals(listOf(NxButton.X, NxButton.B), toolAppsEmpty(drawer = true, hasHidden = true).hints.map { it.button })
        assertEquals("No apps to show", toolAppsEmpty(drawer = true, hasHidden = false).title)
        assertEquals(listOf(NxButton.B), toolAppsEmpty(drawer = false, hasHidden = true).hints.map { it.button })
    }
}
