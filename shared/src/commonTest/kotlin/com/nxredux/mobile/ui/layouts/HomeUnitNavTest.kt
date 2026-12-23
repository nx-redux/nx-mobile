package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeUnitNavTest {
    private val nova = homeUnits(HomeFrame(640f, 436f, false, insetStart = 38f, insetEnd = 38f))
    // Continue, This month, Most played, then four games; the strip: seven tools (rows 7..13).
    private val widths = listOf(4, 2, 2, 2, 2, 2, 2)
    private val shape = homeNavShape(widths, strip = (7..13).toList(), u = nova)
    private val bare = homeNavShape(widths, strip = emptyList(), u = nova)

    @Test fun rightAlongRow() = assertEquals(HomeMove.To(2), homeGridStep(1, shape, NxButton.RIGHT))
    @Test fun rightPastEndSwitchesTab() {
        assertEquals(HomeMove.SwitchTab(1), homeGridStep(2, shape, NxButton.RIGHT))
        assertEquals(HomeMove.SwitchTab(-1), homeGridStep(0, shape, NxButton.LEFT))
    }
    @Test fun downFromContinueGoesUnderIt() = assertEquals(HomeMove.To(3), homeGridStep(0, shape, NxButton.DOWN))
    @Test fun upFromFirstRowWrapsToStrip() = assertEquals(HomeMove.To(13), homeGridStep(2, shape, NxButton.UP))
    // The tools step 40 dp from the inset on the bottom row (32 squares, 8 apart): the one nearest a game in x, not the one under its column.
    @Test fun downFromLastRowGoesToStrip() = assertEquals(HomeMove.To(12), homeGridStep(4, shape, NxButton.DOWN))
    @Test fun downFromStripWrapsToFirstRow() = assertEquals(HomeMove.To(0), homeGridStep(7, shape, NxButton.DOWN))
    @Test fun upFromStripGoesToLastRow() = assertEquals(HomeMove.To(4), homeGridStep(13, shape, NxButton.UP))
    @Test fun stripLeftRight() {
        assertEquals(HomeMove.To(7), homeGridStep(8, shape, NxButton.LEFT))
        assertEquals(HomeMove.SwitchTab(-1), homeGridStep(7, shape, NxButton.LEFT))
        assertEquals(HomeMove.SwitchTab(1), homeGridStep(13, shape, NxButton.RIGHT))
    }
    // No pinned tools: the grid wraps on itself, UP from the first row to the last, DOWN from the last to the first.
    @Test fun noStripWrapsTheGrid() {
        assertEquals(HomeMove.To(5), homeGridStep(1, bare, NxButton.UP))
        assertEquals(HomeMove.To(1), homeGridStep(5, bare, NxButton.DOWN))
        assertEquals(HomeMove.To(5), homeGridStep(1, bare, NxButton.DOWN))
    }
    @Test fun otherButtonsStay() = assertEquals(HomeMove.Stay, homeGridStep(1, shape, NxButton.A))

    private val novaGrid = homeGridGeometry(nova, hasTools = true)

    @Test fun scrollFirstRowIsZero() {
        assertEquals(0f, homeGridScroll(0, rows = 4, u = nova, g = novaGrid))
        assertEquals(0f, homeGridScroll(null, rows = 4, u = nova, g = novaGrid))
    }
    @Test fun scrollRowTwoCentres() = assertEquals(180f, homeGridScroll(2, rows = 4, u = nova, g = novaGrid), 0.01f)
    @Test fun scrollClampsAtEnd() = assertEquals(231f, homeGridScroll(3, rows = 4, u = nova, g = novaGrid), 0.01f)
    private val tablet = homeUnits(HomeFrame(1316f, 779f, false, insetStart = 38f, insetEnd = 38f))
    @Test fun tvScrollCentresBetweenDetailsAndDock() {
        val g = homeGridGeometry(tablet, hasTools = true)
        assertEquals(300f, g.top); assertEquals(294f, g.viewTop); assertEquals(651f, g.viewBottom)
        val tile = tablet.span(2)
        val expected = 300f + tile + 12f - (294f + (651f - 294f - tile) / 2)
        assertEquals(expected, homeGridScroll(1, rows = 3, u = tablet, g = g), 0.01f)
    }
}
