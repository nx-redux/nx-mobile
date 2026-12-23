package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PillGlideTest {
    @Test fun aNearbyMoveStartsWhereThePillIs() {
        assertEquals(3f, nxPillGlideStart(3f, from = 3, to = 4, count = 20, visibleRows = 8))
        assertEquals(3.4f, nxPillGlideStart(3.4f, from = 4, to = 2, count = 20, visibleRows = 8))   // retarget mid-glide
    }

    @Test fun aWrapEntersFromOneRowBeyondTheNearEdge() {
        assertEquals(-1f, nxPillGlideStart(19f, from = 19, to = 0, count = 20, visibleRows = 8))    // drops in from above
        assertEquals(20f, nxPillGlideStart(0f, from = 0, to = 19, count = 20, visibleRows = 8))     // rises from below
        assertEquals(0f, nxPillGlideStart(0f, from = 0, to = 0, count = 1, visibleRows = 8))        // one row: no wrap
    }

    // The selection under the list (its actions) wraps with the first row: no sweep through every row either way.
    @Test fun aWrapBetweenTheFirstRowAndWhatSitsUnderTheListDoesNotCrossTheRows() {
        assertEquals(-1f, nxPillGlideStart(5f, from = 5, to = 0, count = 5, visibleRows = 8))   // drops in from above
        assertEquals(5f, nxPillGlideStart(0f, from = 0, to = 5, count = 5, visibleRows = 8))    // gone at once
        assertEquals(1f, nxPillGlideStart(1f, from = 1, to = 0, count = 1, visibleRows = 8))    // one row: its neighbour
    }

    @Test fun aFarJumpEntersFromOneRowOffTheTargetInItsDirection() {
        assertEquals(11f, nxPillGlideStart(2f, from = 2, to = 12, count = 40, visibleRows = 8))
        assertEquals(13f, nxPillGlideStart(30f, from = 30, to = 12, count = 40, visibleRows = 8))
    }

    // A page's scrolling rows between its pinned rows and its actions: the pill leaves towards where the selection went.
    @Test fun theScrollingRowsPillLeavesUpToThePinnedRowsAndDownToTheActions() {
        assertEquals(-1, nxScrollingRowsSelection(listSelected = 1, pinned = 2, count = 5))    // a pinned row, above
        assertEquals(-1, nxScrollingRowsSelection(listSelected = -1, pinned = 0, count = 5))   // a title action: none of the body's rows
        assertEquals(0, nxScrollingRowsSelection(listSelected = 2, pinned = 2, count = 5))
        assertEquals(4, nxScrollingRowsSelection(listSelected = 6, pinned = 2, count = 5))
        assertEquals(5, nxScrollingRowsSelection(listSelected = 7, pinned = 2, count = 5))     // an action under the rows: past the last
        assertEquals(4f, nxPillGlideStart(4f, from = 4, to = 5, count = 5, visibleRows = 8))   // from the last row: a one-row step out, from where the pill is
    }

    @Test fun rowTopFollowsTheScroll() {
        assertEquals(60f, nxPillRowTop(3f, firstIndex = 0, firstOffset = 0, pitch = 20))
        assertEquals(15f, nxPillRowTop(3f, firstIndex = 2, firstOffset = 5, pitch = 20))
        assertEquals(-20f, nxPillRowTop(-1f, firstIndex = 0, firstOffset = 0, pitch = 20))
        assertEquals(50f, nxPillRowTop(2.5f, firstIndex = 0, firstOffset = 0, pitch = 20))
    }

    // The in-game menu's Disc row changes its value in place: still the same list, so the pill does not snap.
    @Test fun aRowValueChangeKeepsTheListAndALabelChangeDoesNot() {
        val disc1 = listOf(NxRow("Resume"), NxRow("Disc", secondary = "1/3", cycleable = true))
        val disc2 = listOf(NxRow("Resume"), NxRow("Disc", secondary = "2/3", cycleable = true))
        assertEquals(nxPillListIdentity(disc1), nxPillListIdentity(disc2))
        assertNotEquals(nxPillListIdentity(disc1), nxPillListIdentity(listOf(NxRow("Resume"), NxRow("Reset"))))
        assertEquals(
            nxPillListIdentity(listOf(NxRichRow("Mario", subtitle = "1h"))),
            nxPillListIdentity(listOf(NxRichRow("Mario", subtitle = "2h"))),
        )
    }

    @Test fun aShorterListDropsTheSizesPastItsEnd() {
        val sizes = mapOf(0 to 1, 1 to 1, 4 to 1, 7 to 1)
        assertEquals(listOf(4, 7), nxStaleSizeKeys(sizes, count = 4).sorted())
        assertEquals(emptyList(), nxStaleSizeKeys(sizes, count = 8))
    }

    // Rows 40 px apart, a 300 px card between rows 2 and 3; rows 1 to 4 are laid out.
    private val tops = mapOf(1 to 0f, 2 to 40f, 3 to 380f, 4 to 420f)
    private fun among(position: Float) = nxPillTopAmong(position, pitch = 40) { tops[it] }

    @Test fun aPillAmongUnevenRowsSitsOnItsRowsTop() {
        assertEquals(40f, among(2f))
        assertEquals(380f, among(3f))
        assertEquals(null, among(0f))    // its row is off screen
        assertEquals(null, among(5f))
    }

    @Test fun aPillAmongUnevenRowsGlidesBetweenTheirTops() {
        assertEquals(20f, among(1.5f))
        assertEquals(210f, among(2.5f))  // across the card between them
        assertEquals(125f, among(2.25f))
    }

    // A row that is not laid out is a row's pitch from its neighbour: the pill enters and leaves past the edge rows.
    @Test fun aPillAmongUnevenRowsEntersFromARowOffTheLaidOutOnes() {
        assertEquals(-20f, among(0.5f))  // half way in from above row 1
        assertEquals(440f, among(4.5f))  // half way out below row 4
        assertEquals(null, among(5.5f))
        assertEquals(-40f, nxPillTopAmong(-1f + 0.0001f, 40) { if (it == 0) 0f else null }!!, 0.01f)   // a wrap: from row -1
    }
}
