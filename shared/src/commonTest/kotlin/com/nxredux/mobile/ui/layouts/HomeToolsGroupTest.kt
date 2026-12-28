package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.ToolKind
import com.nxredux.mobile.ui.ToolRow
import com.nxredux.mobile.ui.homeCardUnits
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomeToolsGroupTest {
    private fun tool(i: Int) = MainRow.PinnedTool(ToolRow(ToolKind.APP, "App $i", null, "app.$i"))

    // Three cards, four tools on rows 3..6, then two more.
    private val cards = HomeCards(rows = 9, group = 3..6)

    @Test fun theToolsRowsAreOneCard() {
        assertEquals(6, cards.count)
        assertEquals(listOf(0, 1, 2, 3, 3, 3, 3, 4, 5), (0 until 9).map(cards::cardOf))
        assertEquals(listOf(0, 1, 2, 3, 7, 8), (0 until 6).map(cards::rowOf))
    }
    @Test fun noToolsIsACardARow() {
        val bare = HomeCards(rows = 4)
        assertEquals(4, bare.count); assertEquals(-1, bare.groupCard); assertEquals(0, bare.tools)
        assertEquals((0 until 4).toList(), (0 until 4).map(bare::cardOf)); assertEquals((0 until 4).toList(), (0 until 4).map(bare::rowOf))
    }
    @Test fun oneToolIsStillTheGroup() {
        val one = HomeCards(rows = 3, group = 1..1)
        assertEquals(3, one.count); assertEquals(1, one.groupCard); assertEquals(1, one.tools)
        assertEquals(listOf(0, 1, 2), (0 until 3).map(one::cardOf))
    }
    // A tablet's tools are in the dock: its cards end before them, and none is a group.
    @Test fun aTabletHasNoGroup() {
        val rows = listOf(MainRow.PickAGame, tool(1), tool(2), MainRow.MonthCard)
        assertEquals(HomeCards(rows = 1), homeCards(rows, tv = true))
        assertEquals(HomeCards(rows = 4, group = 1..2), homeCards(rows, tv = false))
    }

    @Test fun insideTheGroupTheDpadGoesFromSquareToSquare() {
        assertEquals(listOf(1, null, 3, null), (0 until 4).map { homeGroupStep(it, 4, NxButton.RIGHT) })
        assertEquals(listOf(null, 0, null, 2), (0 until 4).map { homeGroupStep(it, 4, NxButton.LEFT) })
        assertEquals(listOf(2, 3, null, null), (0 until 4).map { homeGroupStep(it, 4, NxButton.DOWN) })
        assertEquals(listOf(null, null, 0, 1), (0 until 4).map { homeGroupStep(it, 4, NxButton.UP) })
        assertNull(homeGroupStep(0, 4, NxButton.A))
    }
    // An empty place is stepped over: to the last tool under it, or out of the group.
    @Test fun emptyPlacesAreNeverLandedOn() {
        assertEquals(2, homeGroupStep(1, 3, NxButton.DOWN))
        assertNull(homeGroupStep(2, 3, NxButton.RIGHT))
        assertNull(homeGroupStep(0, 2, NxButton.DOWN))
        assertNull(homeGroupStep(0, 1, NxButton.RIGHT))
        for (n in 1..4) for (b in listOf(NxButton.LEFT, NxButton.RIGHT, NxButton.UP, NxButton.DOWN)) for (right in listOf(false, true))
            assertEquals(true, homeGroupEntry(n, b, right) in 0 until n, "$n $b $right")
    }
    @Test fun theGroupIsEnteredAtTheSideComeFrom() {
        assertEquals(0, homeGroupEntry(4, NxButton.RIGHT, right = true))
        assertEquals(1, homeGroupEntry(4, NxButton.LEFT, right = false))
        assertEquals(listOf(0, 1), listOf(false, true).map { homeGroupEntry(4, NxButton.DOWN, it) })
        assertEquals(listOf(2, 3), listOf(false, true).map { homeGroupEntry(4, NxButton.UP, it) })
        assertEquals(2, homeGroupEntry(3, NxButton.UP, right = true))
    }

    // --- Grid: Continue, This month, Most played / the group (rows 3..6), then three games (7..9) / two more (10, 11) ---

    private val nova = homeUnits(HomeFrame(640f, 436f, false, insetStart = 38f, insetEnd = 38f))
    private val grid = HomeCards(rows = 12, group = 3..6)
    private val shape = homeNavShape(listOf(4, 2, 2, 2, 2, 2, 2, 2, 2), nova)
    private fun from(row: Int, button: NxButton) = homeGridRowStep(row, grid, shape, button)

    @Test fun gridEntersTheGroupAtTheNearestSquare() {
        assertEquals(HomeMove.To(4), from(7, NxButton.LEFT))
        assertEquals(HomeMove.To(4), from(0, NxButton.DOWN))   // Continue's middle is right of the group's
        assertEquals(HomeMove.To(5), from(10, NxButton.UP))    // straight under it: a tie goes left
        assertEquals(HomeMove.To(7), from(11, NxButton.UP))
    }
    @Test fun gridLeavesTheGroupPastItsSides() {
        assertEquals(HomeMove.To(7), from(4, NxButton.RIGHT))
        assertEquals(HomeMove.To(7), from(6, NxButton.RIGHT))
        assertEquals(HomeMove.Stay, from(3, NxButton.LEFT))    // the grid row's start
        assertEquals(HomeMove.To(0), from(3, NxButton.UP))
        assertEquals(HomeMove.To(10), from(6, NxButton.DOWN))
        assertEquals(HomeMove.To(5), from(3, NxButton.DOWN))
    }
    @Test fun gridWithoutToolsIsTheCardsMove() =
        assertEquals(HomeMove.To(3), homeGridRowStep(0, HomeCards(rows = 7), homeNavShape(listOf(4, 2, 2, 2, 2, 2, 2), nova), NxButton.DOWN))

    // With Landscape games every card is four units, the group too, so it leaves no hole beside it.
    @Test fun theGroupIsAsWideAsAGame() {
        val rows = listOf(MainRow.PickAGame, tool(1), tool(2))
        assertEquals(listOf(4, 2), homeCardUnits(rows, homeCards(rows, tv = false), tv = false, landscape = false))
        assertEquals(listOf(4, 4), homeCardUnits(rows, homeCards(rows, tv = false), tv = false, landscape = true))
    }

    // --- Carousel: three stat cards, the group (rows 3..6), Continue (7), a game (8) ---

    private fun row(at: Int, button: NxButton, fresh: Boolean = true) = homeCardsStep(at, cards, button, fresh, vertical = false)
    private fun stack(at: Int, button: NxButton) = homeCardsStep(at, cards, button, fresh = true, vertical = true)

    @Test fun carouselWalksThroughTheGroup() {
        assertEquals(HomeCarouselMove.To(4), row(7, NxButton.LEFT))
        assertEquals(HomeCarouselMove.To(3), row(4, NxButton.LEFT))
        assertEquals(HomeCarouselMove.To(2), row(3, NxButton.LEFT))
        assertEquals(HomeCarouselMove.To(3), row(2, NxButton.RIGHT))
        assertEquals(HomeCarouselMove.To(7), row(6, NxButton.RIGHT))
        assertEquals(HomeCarouselMove.To(5), row(3, NxButton.DOWN))
        assertEquals(HomeCarouselMove.Stay, row(5, NxButton.DOWN))
        assertEquals(HomeCarouselMove.Stay, row(7, NxButton.DOWN))
        assertEquals(HomeCarouselMove.To(0), row(8, NxButton.RIGHT))   // a fresh press goes round
        assertEquals(HomeCarouselMove.Stay, row(8, NxButton.RIGHT, fresh = false))
    }
    // A vertical stack: UP / DOWN go through the group; LEFT / RIGHT move in it, and switch tab past its sides or on a card.
    @Test fun aVerticalStackSwitchesTabOnlyPastTheGroupsSides() {
        assertEquals(HomeCarouselMove.To(5), stack(7, NxButton.UP))
        assertEquals(HomeCarouselMove.To(3), stack(5, NxButton.UP))
        assertEquals(HomeCarouselMove.To(2), stack(3, NxButton.UP))
        assertEquals(HomeCarouselMove.To(3), stack(2, NxButton.DOWN))
        assertEquals(HomeCarouselMove.To(7), stack(6, NxButton.DOWN))
        assertEquals(HomeCarouselMove.To(4), stack(3, NxButton.RIGHT))
        assertEquals(HomeCarouselMove.SwitchTab(1), stack(4, NxButton.RIGHT))
        assertEquals(HomeCarouselMove.SwitchTab(-1), stack(3, NxButton.LEFT))
        assertEquals(HomeCarouselMove.SwitchTab(-1), stack(8, NxButton.LEFT))
        assertEquals(HomeCarouselMove.Stay, stack(8, NxButton.DOWN))   // the last card: no wrap
        assertEquals(HomeCarouselMove.Stay, stack(0, NxButton.UP))
    }
}
