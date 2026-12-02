package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals

class HomeUnitNavTest {
    private val nova = homeUnits(HomeFrame(640f, 436f, false, insetStart = 38f, insetEnd = 38f))
    // Continue, This month, Most played, then four games; the strip: six tools and the dashed + (rows 7..13).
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
    @Test fun downFromLastRowGoesToStrip() = assertEquals(HomeMove.To(9), homeGridStep(4, shape, NxButton.DOWN))
    @Test fun downFromStripWrapsToFirstRow() = assertEquals(HomeMove.To(0), homeGridStep(7, shape, NxButton.DOWN))
    @Test fun upFromStripGoesToLastRow() = assertEquals(HomeMove.To(6), homeGridStep(13, shape, NxButton.UP))
    @Test fun stripLeftRight() {
        assertEquals(HomeMove.To(7), homeGridStep(8, shape, NxButton.LEFT))
        assertEquals(HomeMove.SwitchTab(-1), homeGridStep(7, shape, NxButton.LEFT))
        assertEquals(HomeMove.SwitchTab(1), homeGridStep(13, shape, NxButton.RIGHT))
    }
    @Test fun noStripUpStays() {
        assertEquals(HomeMove.Stay, homeGridStep(1, bare, NxButton.UP))
        assertEquals(HomeMove.Stay, homeGridStep(5, bare, NxButton.DOWN))
        assertEquals(HomeMove.To(5), homeGridStep(1, bare, NxButton.DOWN))
    }
    @Test fun otherButtonsStay() = assertEquals(HomeMove.Stay, homeGridStep(1, shape, NxButton.A))

    @Test fun scrollFirstRowIsZero() {
        assertEquals(0f, homeGridScroll(0, rows = 4, u = nova, hasTools = true))
        assertEquals(0f, homeGridScroll(null, rows = 4, u = nova, hasTools = true))
    }
    @Test fun scrollRowTwoCentres() = assertEquals(222f, homeGridScroll(2, rows = 4, u = nova, hasTools = true), 0.01f)
    // The last row stops clear of the bottom fade, its ring too: content end 648 − (368 − 20 − 5).
    @Test fun scrollClampsAtEnd() = assertEquals(305f, homeGridScroll(3, rows = 4, u = nova, hasTools = true), 0.01f)
}
