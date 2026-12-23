package com.nxredux.mobile.ui.components

import com.nxredux.mobile.ui.layouts.homeListKeepScroll
import com.nxredux.mobile.ui.toolAppsKeepScroll
import com.nxredux.mobile.ui.toolAppsScrollDelta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What each keep-in-view call site scrolls by, through the one effect ([NxKeepInViewEffect]). */
class KeepInViewPlanTest {
    // A pill list: 30 rows of 20 px in a 200 px viewport, [first] on the top line less [cut] px.
    private fun rows(first: Int, cut: Int = 0, count: Int = 30, viewport: Int = 200, size: Int = 20): List<NxKeepItem> =
        (first until count).map { NxKeepItem(it, (it - first) * size - cut, size) }.filter { it.offset < viewport }

    private fun plan(selected: Int, first: Int, cut: Int = 0, margin: Int = 0, fade: Int = 0, count: Int = 30, viewport: Int = 200) =
        nxKeepInViewPlan(selected, count, margin, fade, rows(first, cut, count, viewport), 0, viewport)

    @Test fun aPlainListScrollsOnlyAsFarAsTheRowNeeds() {
        assertEquals(NxKeepInView.None, plan(3, first = 0))                          // whole in view
        assertEquals(NxKeepInView.None, plan(5, first = 5))                          // the first placement, the list opened on it
        assertEquals(NxKeepInView.By(10), plan(10, first = 0, cut = 10))             // cut at the bottom: by its overflow
        assertEquals(NxKeepInView.By(-10), plan(0, first = 0, cut = 10))             // cut at the top
        assertEquals(NxKeepInView.ToItem(10, -180), plan(10, first = 0))             // a step past the last line: onto it
        assertEquals(NxKeepInView.ToItem(25, -180), plan(25, first = 0))             // a far jump down: onto the last line
        assertEquals(NxKeepInView.ToItem(4, 0), plan(4, first = 12))                 // a far jump up: onto the top line
        assertEquals(NxKeepInView.ToItem(0, 0), plan(0, first = 20))                 // a wrap to the first row
        assertEquals(NxKeepInView.ToItem(29, -180), plan(29, first = 0))             // a wrap to the last row
    }

    @Test fun aListShorterThanItsViewportNeverScrolls() {
        for (selected in 0 until 4) {
            assertEquals(NxKeepInView.None, plan(selected, first = 0, count = 4))
            assertEquals(NxKeepInView.None, plan(selected, first = 0, count = 4, margin = 1))
            assertEquals(NxKeepInView.None, plan(selected, first = 0, count = 4, fade = 8))
        }
    }

    @Test fun aRowMarginKeepsTheNextRowInView() {
        assertEquals(NxKeepInView.None, plan(8, first = 0, margin = 1))
        assertEquals(NxKeepInView.ToItem(10, -180), plan(9, first = 0, margin = 1))  // on the last line: the row below comes in
        assertEquals(NxKeepInView.ToItem(4, 0), plan(5, first = 5, margin = 1))      // on the top line: the row above comes in
        assertEquals(NxKeepInView.ToItem(26, -180), plan(25, first = 0, margin = 1)) // a far jump: one row in from the end
        assertEquals(NxKeepInView.ToItem(0, 0), plan(0, first = 20, margin = 1))     // a wrap to the first row: the top line
        assertEquals(NxKeepInView.None, plan(29, first = 20, margin = 1))            // the last row: nothing past it
        // Under three rows on screen the margin is dropped: the row itself.
        assertEquals(NxKeepInView.ToItem(2, -20), plan(2, first = 0, margin = 1, viewport = 40))
    }

    @Test fun aFadeKeepsTheNeighbourOrTheFadeInView() {
        assertEquals(NxKeepInView.None, plan(8, first = 0, fade = 8))
        assertEquals(NxKeepInView.By(20), plan(9, first = 0, fade = 8))              // on the last line: the row below whole
        assertEquals(NxKeepInView.By(-20), plan(5, first = 5, fade = 8))             // on the top line: the row above whole
        assertEquals(NxKeepInView.None, plan(0, first = 0, fade = 8))                // the first row: no fade over it
        assertEquals(NxKeepInView.ToItem(25, -160), plan(25, first = 0, fade = 8))   // a far jump down: a row clear of the end
        assertEquals(NxKeepInView.ToItem(4, -20), plan(4, first = 12, fade = 8))     // a far jump up: a row clear of the top
        assertEquals(NxKeepInView.ToItem(0, 0), plan(0, first = 20, fade = 8))       // a wrap to the first row
        assertEquals(NxKeepInView.ToItem(29, -180), plan(29, first = 0, fade = 8))   // a wrap to the last row
    }

    // A footer (a picture under the rows) is no row: the row height comes from the rows, and it is kept in view as the
    // last row's neighbour as far as the viewport allows.
    @Test fun aFooterIsNotTakenForARow() {
        val items = listOf(NxKeepItem(27, 0, 20), NxKeepItem(28, 20, 20), NxKeepItem(29, 40, 20), NxKeepItem(30, 60, 300, footer = true))
        assertEquals(NxKeepInView.By(20), nxKeepInViewPlan(29, 31, 0, 8, items, 0, 200))
        assertEquals(NxKeepInView.ToItem(3, -20), nxKeepInViewPlan(3, 31, 0, 8, items, 0, 200))   // an unseen neighbour: a 20 px row
    }

    private val options = NxOptionsGeometry.of(List(30) { false }, rowPx = 20, gapPx = 10, viewportPx = 200)

    @Test fun anOptionsListScrollsToARowTop() {
        assertEquals(NxKeepInView.None, nxOptionsKeepScroll(3, 0, options, 20))
        assertEquals(NxKeepInView.By(20), nxOptionsKeepScroll(9, 0, options, 20))     // on the last line: the row below comes in
        assertEquals(NxKeepInView.By(-20), nxOptionsKeepScroll(5, 100, options, 20))  // on the top line: the row above comes in
        assertEquals(NxKeepInView.By(340), nxOptionsKeepScroll(25, 0, options, 20))   // a far jump down
        assertEquals(NxKeepInView.By(-400), nxOptionsKeepScroll(0, 400, options, 20)) // a wrap to the first row
        assertEquals(NxKeepInView.By(400), nxOptionsKeepScroll(29, 0, options, 20))   // a wrap to the last row
        assertEquals(NxKeepInView.By(20), nxOptionsKeepScroll(10, 0, options, 0))     // no margin (under three rows on screen)
        val short = NxOptionsGeometry.of(List(4) { false }, rowPx = 20, gapPx = 10, viewportPx = 200)
        for (selected in 0 until 4) assertEquals(NxKeepInView.None, nxOptionsKeepScroll(selected, 0, short, 20))
    }

    // List Home: 30 rows of 36 px in 360, a row and the 20 px fade kept past the selection.
    private fun home(selected: Int, current: Int, count: Int = 30, viewport: Int = 360) =
        homeListKeepScroll(count, 36, selected, viewport, current, clear = 20)

    @Test fun listHomeJumpsToTheNearestOffsetThatClearsARow() {
        assertEquals(NxKeepInView.None, home(5, 0))
        assertEquals(NxKeepInView.None, home(8, 0))
        assertEquals(NxKeepInView.ToItem(1, 0), home(9, 0))        // on the last line: the row below comes in
        assertEquals(NxKeepInView.ToItem(4, 0), home(5, 180))      // on the top line: the row above comes in
        assertEquals(NxKeepInView.ToItem(17, 0), home(25, 0))      // a far jump down
        assertEquals(NxKeepInView.ToItem(0, 0), home(0, 720))      // a wrap to the first row
        assertEquals(NxKeepInView.ToItem(20, 0), home(29, 0))      // a wrap to the last row: the list's end
        for (selected in 0 until 4) assertEquals(NxKeepInView.None, home(selected, 0, count = 4))
        // A viewport too short for a row either side: the selection centred.
        assertEquals(NxKeepInView.ToItem(4, 18), home(5, 0, viewport = 72))
    }

    // The app grid: rows 100 px tall, 10 apart, the whole rows ending at 400; row 2 laid out first, 30 px above the top.
    private fun grid(row: Int) = toolAppsKeepScroll(toolAppsScrollDelta(row, 2, -30f, 100f, 10f, 400f), 400f)

    @Test fun theAppGridStepsAnimatedAndJumpsAtOnce() {
        assertEquals(NxKeepInView.None, grid(3))
        assertEquals(NxKeepInView.Px(110f, atOnce = false), grid(6))
        assertEquals(NxKeepInView.Px(-250f, atOnce = false), grid(0))
        assertEquals(NxKeepInView.Px(1210f, atOnce = true), grid(16))   // a wrap: over a screen away
        assertEquals(NxKeepInView.Px(400f, atOnce = false), toolAppsKeepScroll(400f, 400f))   // a screen exactly: still a step
        assertEquals(NxKeepInView.Px(-400.5f, atOnce = true), toolAppsKeepScroll(-400.5f, 400f))
    }

    @Test fun aListsFirstPlacementSnapsAndLaterMovesAnimate() {
        for (scroll in listOf(NxKeepInView.By(20), NxKeepInView.ToItem(4, 0))) {
            assertFalse(nxKeepInViewAnimates(firstSnaps = true, placed = false, scroll))
            assertTrue(nxKeepInViewAnimates(firstSnaps = true, placed = true, scroll))
        }
    }

    @Test fun theAppGridAnimatesFromItsFirstMoveExceptAJump() {
        assertTrue(nxKeepInViewAnimates(firstSnaps = false, placed = false, NxKeepInView.Px(110f, atOnce = false)))
        assertTrue(nxKeepInViewAnimates(firstSnaps = false, placed = true, NxKeepInView.Px(110f, atOnce = false)))
        assertFalse(nxKeepInViewAnimates(firstSnaps = false, placed = false, NxKeepInView.Px(1210f, atOnce = true)))
        assertFalse(nxKeepInViewAnimates(firstSnaps = false, placed = true, NxKeepInView.Px(1210f, atOnce = true)))
    }
}
