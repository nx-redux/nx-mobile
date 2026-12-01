package com.nxredux.mobile.ui

import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.nxMenuModalOverhead
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MenuColumnsTest {
    @Test fun columnsRule() {
        assertEquals(1, menuColumns(8, fitsTwo = true))
        assertEquals(2, menuColumns(9, fitsTwo = true))
        assertEquals(2, menuColumns(16, fitsTwo = true))
        assertEquals(1, menuColumns(17, fitsTwo = true))
        assertEquals(1, menuColumns(12, fitsTwo = false))
    }

    @Test fun twoColumnsBalance() {
        assertEquals(5, menuColumnRows(10, 2))   // 5 and 5
        assertEquals(5, menuColumnRows(9, 2))    // 5 and 4: the left holds the odd one
        assertEquals(8, menuColumnRows(16, 2))
        assertEquals(MODAL_ROWS, menuColumnRows(12, 1))
    }

    @Test fun tenItemsTwoColumns() {
        fun step(i: Int, b: NxButton) = menuStep(i, 10, 2, b)   // 5 a column
        assertEquals(5, step(4, NxButton.DOWN))   // the left column's foot: on to the right column's top
        assertEquals(4, step(3, NxButton.DOWN))
        assertEquals(4, step(5, NxButton.UP))     // the right column's top: back to the left column's foot
        assertEquals(6, step(5, NxButton.DOWN))
        assertEquals(0, step(9, NxButton.DOWN))   // the last item: round to the first
        assertEquals(9, step(0, NxButton.UP))     // the first: round to the last
        assertEquals(8, step(3, NxButton.RIGHT))
        assertEquals(6, step(1, NxButton.RIGHT))
        assertEquals(5, step(0, NxButton.RIGHT))
        assertEquals(9, step(9, NxButton.RIGHT))
        assertEquals(4, step(9, NxButton.LEFT))
        assertEquals(0, step(5, NxButton.LEFT))
        assertEquals(3, step(3, NxButton.LEFT))
    }

    @Test fun oneColumnLoops() {
        assertEquals(4, menuStep(0, 5, 1, NxButton.UP))     // the top: round to the bottom
        assertEquals(3, menuStep(2, 5, 1, NxButton.DOWN))
        assertEquals(0, menuStep(4, 5, 1, NxButton.DOWN))   // the bottom: round to the top
        assertEquals(2, menuStep(2, 5, 1, NxButton.LEFT))
        assertEquals(2, menuStep(2, 5, 1, NxButton.RIGHT))
    }

    @Test fun nineItemsSplitFiveAndFour() {
        for (i in 0..3) assertEquals(5 + i, menuStep(i, 9, 2, NxButton.RIGHT))
        assertEquals(8, menuStep(4, 9, 2, NxButton.RIGHT))   // the left's odd last row: onto the right column's last item
        assertEquals(3, menuStep(8, 9, 2, NxButton.LEFT))
        assertEquals(0, menuStep(8, 9, 2, NxButton.DOWN))
        assertEquals(7, menuStep(8, 9, 2, NxButton.UP))
    }

    private fun items(vararg k: ContextKind) = k.map { ContextItem(it, it.name) }

    /** Play (2) | Organise (4) | Set up (3): a console game's menu. */
    private val consoleMenu = items(
        ContextKind.PLAY_FROM_START, ContextKind.NETPLAY,
        ContextKind.PIN, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME,
        ContextKind.GAME_SETTINGS, ContextKind.CHANGE_ART, ContextKind.EMULATOR,
    )

    @Test fun columnBreakFallsBetweenGroups() {
        assertEquals(6, menuColumnBreak(consoleMenu))   // 6 and 3: Organise stays whole, not 5 and 4
    }

    @Test fun columnBreakTieGoesToTheLongerFirstColumn() {
        // Play (1) | Organise (3) | Set up (1): boundaries at 1 and 4 split 1/4 and 4/1.
        assertEquals(4, menuColumnBreak(items(ContextKind.PLAY_FROM_START, ContextKind.PIN, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS)))
    }

    @Test fun columnBreakWithOneGroupCutsInHalf() {
        assertEquals(5, menuColumnBreak(items(ContextKind.PIN, ContextKind.UNPIN, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.PIN_TOOL, ContextKind.UNPIN_TOOL, ContextKind.ADD_TO_TOOLS, ContextKind.REMOVE_FROM_TOOLS)))
        assertEquals(menuColumnRows(9, 2), menuColumnBreak(items(*Array(9) { ContextKind.GAME_SETTINGS })))
    }

    @Test fun columnBreakKeepsBothColumnsWithinAModal() {
        // Play (1) | Set up (10): the only boundary leaves a column taller than a modal, so the half cut stands.
        val lopsided = items(ContextKind.PLAY_FROM_START, *Array(10) { ContextKind.GAME_SETTINGS })
        assertEquals(menuColumnRows(11, 2), menuColumnBreak(lopsided))
    }

    @Test fun aColumnsHeightCountsItsNamesAndGaps() {
        assertEquals(5f, menuColumnHeight(rows = 5, names = 0))
        assertEquals(5.72f, menuColumnHeight(rows = 5, names = 1), 0.001f)   // the top name has no gap above it
        assertEquals(6f + 3 * 0.72f + 2 * (8f / 28f), menuColumnHeight(rows = 6, names = 3), 0.001f)
    }

    @Test fun columnBreakPrefersABoundaryWhereBothColumnsFit() {
        // Play (1) | Organise (2) | Set up (3) | This list (3): by rows 3/6 and 6/3 tie, and 6 (first column longer) would
        // stack three names over six rows (8.73 rows tall, past the cap); 3 leaves 4.73 and 7.73, both within it.
        val menu = items(
            ContextKind.PLAY_FROM_START, ContextKind.PIN, ContextKind.HIDE,
            ContextKind.GAME_SETTINGS, ContextKind.CHANGE_ART, ContextKind.EMULATOR,
            ContextKind.REMOVE_RECENT, ContextKind.REMOVE_FROM_COLLECTION, ContextKind.REMOVE_RECENT,
        )
        assertEquals(3, menuColumnBreak(menu))
    }

    @Test fun columnBreakWithNoFittingBoundaryBalancesHeights() {
        // Play (2) | Organise (2) | Set up (2) | This list (1) | Set up (3): no boundary fits both columns under the cap;
        // 4 and 6 balance best (5.73 | 8.73 and 8.73 | 5.73), the tie keeping the first column the longer.
        val menu = items(
            ContextKind.PLAY_FROM_START, ContextKind.NETPLAY, ContextKind.PIN, ContextKind.HIDE,
            ContextKind.GAME_SETTINGS, ContextKind.CHANGE_ART, ContextKind.REMOVE_RECENT,
            ContextKind.OPEN_GAMES, ContextKind.OPEN_CONSOLES, ContextKind.OPEN_TOOLS,
        )
        assertEquals(6, menuColumnBreak(menu))
    }

    @Test fun columnBreakOfASingleGroupMenuIsTheHalfCut() {
        assertEquals(menuColumnRows(12, 2), menuColumnBreak(items(*Array(12) { ContextKind.GAME_SETTINGS })))
    }

    @Test fun theMenuModalsOverheadIsItsFrame() {
        // 24 dp margins, 8 dp panel and 16 dp card padding, top and bottom; the caption's line and the 8 dp under it.
        assertEquals(125f, nxMenuModalOverhead(21.dp).value, 0.001f)
    }

    @Test fun aShortScreenGivesTheListWhatIsLeft() {
        val available = (360.dp - nxMenuModalOverhead(21.dp)).value.toInt()   // px at density 1: 235
        assertEquals(235, menuListCapPx(available, rowPx = 28))
        assertTrue(8 * 28 <= menuListCapPx(available, rowPx = 28))   // eight plain rows keep their own height
    }

    @Test fun aTallScreenFitsTheWorstRealColumn() {
        val available = (600.dp - nxMenuModalOverhead(21.dp)).value.toInt()
        val worst = 28f * menuColumnHeight(rows = 8, names = 3)   // 300.5
        assertTrue(menuListCapPx(available, rowPx = 28) >= worst)
    }

    @Test fun theWorstColumnFitsOnceTheScreenLeavesItsHeight() {
        val worst = kotlin.math.ceil(28f * menuColumnHeight(rows = 8, names = 3)).toInt()   // 301 px
        assertEquals(worst, menuListCapPx(worst, rowPx = 28))
        assertEquals(worst - 1, menuListCapPx(worst - 1, rowPx = 28))   // a px short: it scrolls by that px
    }

    @Test fun hugeTextOnAShortScreenNeverCapsBelowEightRows() {
        val available = (360.dp - nxMenuModalOverhead(40.dp)).value.toInt()
        assertEquals(8 * 60, menuListCapPx(available, rowPx = 60))
    }

    @Test fun unevenColumnsSixAndThree() {
        fun step(i: Int, b: NxButton) = menuStep(i, 9, 2, b, firstColumn = 6)
        assertEquals(6, step(0, NxButton.RIGHT))
        assertEquals(8, step(2, NxButton.RIGHT))
        assertEquals(8, step(3, NxButton.RIGHT))   // deeper than the right column: its last row
        assertEquals(8, step(5, NxButton.RIGHT))
        assertEquals(0, step(6, NxButton.LEFT))
        assertEquals(2, step(8, NxButton.LEFT))
        assertEquals(8, step(8, NxButton.RIGHT))
        assertEquals(3, step(3, NxButton.LEFT))
        assertEquals(6, step(5, NxButton.DOWN))   // the left column's foot: on to the right column's top
        assertEquals(5, step(6, NxButton.UP))
    }

    @Test fun unevenColumnsThreeAndSix() {
        fun step(i: Int, b: NxButton) = menuStep(i, 9, 2, b, firstColumn = 3)
        assertEquals(5, step(2, NxButton.RIGHT))
        assertEquals(0, step(3, NxButton.LEFT))
        assertEquals(2, step(5, NxButton.LEFT))
        assertEquals(2, step(8, NxButton.LEFT))    // deeper than the left column: its last row
        assertEquals(8, step(8, NxButton.RIGHT))
    }
}
