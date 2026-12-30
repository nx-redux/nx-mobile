package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeUnitNavTest {
    private val nova = homeUnits(HomeFrame(640f, 436f, false, insetStart = 38f, insetEnd = 38f))
    // Continue, This month, Most played, then four games; a dock under them: seven squares 40 apart (rows 7..13).
    private val widths = listOf(4, 2, 2, 2, 2, 2, 2)
    private val cells = homePack(widths.map { HomeSpan(it) }, nova.cols)
    private val shape = homeNavShape(cells, nova, strip = (7..13).toList(), stripX = List(7) { 54f + 40f * it })
    private val bare = homeNavShape(cells, nova)

    @Test fun rightAlongRow() = assertEquals(HomeMove.To(2), homeGridStep(1, shape, NxButton.RIGHT))
    @Test fun pastARowsEndsStays() {
        assertEquals(HomeMove.Stay, homeGridStep(2, shape, NxButton.RIGHT))
        assertEquals(HomeMove.Stay, homeGridStep(0, shape, NxButton.LEFT))
    }
    @Test fun downFromContinueGoesUnderIt() = assertEquals(HomeMove.To(3), homeGridStep(0, shape, NxButton.DOWN))
    @Test fun upFromFirstRowWrapsToTheDock() = assertEquals(HomeMove.To(13), homeGridStep(2, shape, NxButton.UP))
    // The square nearest a game in x, not the one under its column.
    @Test fun downFromLastRowGoesToTheDock() = assertEquals(HomeMove.To(12), homeGridStep(4, shape, NxButton.DOWN))
    @Test fun downFromTheDockWrapsToFirstRow() = assertEquals(HomeMove.To(0), homeGridStep(7, shape, NxButton.DOWN))
    @Test fun upFromTheDockGoesToLastRow() = assertEquals(HomeMove.To(4), homeGridStep(13, shape, NxButton.UP))
    @Test fun dockLeftRight() {
        assertEquals(HomeMove.To(7), homeGridStep(8, shape, NxButton.LEFT))
        assertEquals(HomeMove.Stay, homeGridStep(7, shape, NxButton.LEFT))
        assertEquals(HomeMove.Stay, homeGridStep(13, shape, NxButton.RIGHT))
    }
    // No dock: the grid wraps on itself, UP from the first row to the last, DOWN from the last to the first.
    @Test fun noDockWrapsTheGrid() {
        assertEquals(HomeMove.To(5), homeGridStep(1, bare, NxButton.UP))
        assertEquals(HomeMove.To(1), homeGridStep(5, bare, NxButton.DOWN))
        assertEquals(HomeMove.To(5), homeGridStep(1, bare, NxButton.DOWN))
    }
    @Test fun otherButtonsStay() = assertEquals(HomeMove.Stay, homeGridStep(1, shape, NxButton.A))

    private val novaGrid = homeHandheldGeometry(nova, homeViewBottom(nova))

    @Test fun scrollFirstRowIsZero() {
        assertEquals(0f, homeGridScroll(0, rows = 4, u = nova, g = novaGrid))
        assertEquals(0f, homeGridScroll(null, rows = 4, u = nova, g = novaGrid))
    }
    @Test fun scrollRowTwoCentres() = assertEquals(180f, homeGridScroll(2, rows = 4, u = nova, g = novaGrid), 0.01f)
    @Test fun scrollClampsAtEnd() = assertEquals(231f, homeGridScroll(3, rows = 4, u = nova, g = novaGrid), 0.01f)

    // The big tile (0) two rows tall, four tiles beside it, then a row of four.
    private val tall = homeNavShape(homePack(listOf(HomeSpan(4, 2)) + List(8) { HomeSpan(2) }, 8), nova)
    @Test fun theBigTileIsBesideBothItsRows() {
        assertEquals(HomeMove.To(0), homeGridStep(1, tall, NxButton.LEFT))
        assertEquals(HomeMove.To(0), homeGridStep(3, tall, NxButton.LEFT))
        assertEquals(HomeMove.To(1), homeGridStep(0, tall, NxButton.RIGHT))
        assertEquals(HomeMove.To(5), homeGridStep(0, tall, NxButton.DOWN))
        assertEquals(HomeMove.To(0), homeGridStep(6, tall, NxButton.UP))
        assertEquals(HomeMove.To(3), homeGridStep(1, tall, NxButton.DOWN))
        assertEquals(HomeMove.To(3), homeGridStep(7, tall, NxButton.UP))
        assertEquals(HomeMove.To(5), homeGridStep(0, tall, NxButton.UP))   // round to the last row
    }
    // One tile beside the big one: DOWN from it goes on to the next row, not sideways to the big tile.
    @Test fun downNeverGoesSideways() {
        val few = homeNavShape(homePack(listOf(HomeSpan(4, 2), HomeSpan(2)), 8), nova)
        assertEquals(HomeMove.To(0), homeGridStep(1, few, NxButton.LEFT))
        assertEquals(HomeMove.To(1), homeGridStep(1, few, NxButton.DOWN))
    }
}
