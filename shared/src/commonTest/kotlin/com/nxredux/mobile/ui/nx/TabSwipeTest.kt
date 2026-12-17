package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuCategory.CONSOLES
import com.nxredux.mobile.settings.MenuCategory.GAMES
import com.nxredux.mobile.settings.MenuCategory.HOME
import com.nxredux.mobile.settings.MenuCategory.TOOLS
import com.nxredux.mobile.settings.MenuCategory.WIDGETS
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The main menu's tab swipe: its axis lock, commit rule, target, and settle velocity clamping. */
class TabSwipeTest {
    // The first travel decides: within 30° of horizontal a tab swipe, else the list scrolls.
    @Test fun the_axis_locks_on_the_first_travel() {
        assertNull(tabSwipeAxis(10f, 0f, lockPx = 16f))
        assertEquals(true, tabSwipeAxis(16f, 0f, 16f))
        assertEquals(true, tabSwipeAxis(-20f, 11f, 16f))    // ~29°
        assertEquals(false, tabSwipeAxis(-20f, 12f, 16f))   // ~31°
        assertEquals(false, tabSwipeAxis(0f, 20f, 16f))
    }

    // Past 30% of the width, or a fling the drag's way: right to left is the next tab, left to right the previous.
    @Test fun a_release_commits_past_thirty_percent_or_on_a_fling() {
        assertEquals(1, tabSwipeStep(-31f, 100f, 0f, flingPx = 500f))
        assertEquals(-1, tabSwipeStep(31f, 100f, 0f, flingPx = 500f))
        assertEquals(0, tabSwipeStep(-29f, 100f, 0f, flingPx = 500f))
        assertEquals(1, tabSwipeStep(-5f, 100f, -600f, 500f))   // a fling
        assertEquals(0, tabSwipeStep(-5f, 100f, 600f, 500f))    // flung back: stays
        assertEquals(0, tabSwipeStep(0f, 100f, -600f, 500f))
    }

    // Settling a commit slides the outgoing page one full width off-screen; a cancel returns to 0.
    @Test fun settle_target_matches_step_and_width() {
        assertEquals(-1000f, tabSwipeTarget(1, 1000f))
        assertEquals(1000f, tabSwipeTarget(-1, 1000f))
        assertEquals(0f, tabSwipeTarget(0, 1000f))
    }

    // Release velocity is preserved when safe, clamped against overshoot past target, and never pulls backward on a commit.
    @Test fun settle_velocity_preserves_momentum_without_overshoot() {
        // Stiffness 900 -> omega = 30. Drag -400 -> target -1000 => d = +600, bound = -18000.
        assertEquals(-2500f, tabSwipeSettleVelocity(-400f, -1000f, -2500f, stiffness = 900f, commit = true))
        // Near target (-950 -> -1000 => d = +50, bound = -1500): fast flick is clamped so it never overshoots -1000.
        assertEquals(-1500f, tabSwipeSettleVelocity(-950f, -1000f, -6000f, stiffness = 900f, commit = true))
        // Reverse velocity on a committed swipe is zeroed so it never tugs back before sliding forward.
        assertEquals(0f, tabSwipeSettleVelocity(-400f, -1000f, 400f, stiffness = 900f, commit = true))
        // Previous tab (+400 -> +1000 => d = -600, bound = +18000).
        assertEquals(2500f, tabSwipeSettleVelocity(400f, 1000f, 2500f, stiffness = 900f, commit = true))
        assertEquals(1500f, tabSwipeSettleVelocity(950f, 1000f, 6000f, stiffness = 900f, commit = true))
        // Cancel (-100 -> 0 => d = -100, bound = +3000): fling back is preserved up to bound, never overshooting past 0.
        assertEquals(2000f, tabSwipeSettleVelocity(-100f, 0f, 2000f, stiffness = 900f, commit = false))
        assertEquals(3000f, tabSwipeSettleVelocity(-100f, 0f, 5000f, stiffness = 900f, commit = false))
        assertTrue(tabSwipeSettleVelocity(-100f, 0f, -200f, stiffness = 900f, commit = false) == -200f)
        // Already at target: zero velocity.
        assertEquals(0f, tabSwipeSettleVelocity(0f, 0f, -500f, stiffness = 900f, commit = false))
    }

    private fun views(count: Int, tab: Int, drag: Float, dragFrom: Int = tab) =
        (0 until count).map { tabPageView(count, tab, it, drag, dragFrom) }

    // At rest only the tab showing is in view: the pages laid out either side of it are hidden.
    @Test fun at_rest_only_the_tab_showing_is_in_view() {
        assertEquals(listOf(PageView.HIDDEN, PageView.HIDDEN, PageView.SHOWING, PageView.HIDDEN, PageView.HIDDEN), views(5, 2, 0f))
    }

    // A drag uncovers one page: the next tab's when the finger goes left, the previous tab's when it goes right.
    @Test fun a_drag_brings_the_page_it_uncovers_into_view() {
        assertEquals(listOf(PageView.HIDDEN, PageView.HIDDEN, PageView.SHOWING, PageView.PEEKING, PageView.HIDDEN), views(5, 2, -40f))
        assertEquals(listOf(PageView.HIDDEN, PageView.PEEKING, PageView.SHOWING, PageView.HIDDEN, PageView.HIDDEN), views(5, 2, 40f))
    }

    // The drag wraps over the shown tabs as L1 / R1 do.
    @Test fun a_drag_wraps_at_either_end() {
        assertEquals(listOf(PageView.SHOWING, PageView.HIDDEN, PageView.HIDDEN, PageView.PEEKING), views(4, 0, 40f))
        assertEquals(listOf(PageView.PEEKING, PageView.HIDDEN, PageView.HIDDEN, PageView.SHOWING), views(4, 3, -40f))
    }

    // With two tabs the other page sits on whichever side the drag uncovers.
    @Test fun with_two_tabs_the_other_page_peeks_from_either_side() {
        assertEquals(listOf(PageView.SHOWING, PageView.PEEKING), views(2, 0, -40f))
        assertEquals(listOf(PageView.SHOWING, PageView.PEEKING), views(2, 0, 40f))
        assertEquals(listOf(PageView.SHOWING, PageView.HIDDEN), views(2, 0, 0f))
    }

    // L1 / R1 or a tap on a tab, however far: the new tab alone, the one left hidden at once.
    @Test fun a_tab_change_shows_the_new_tab_alone() {
        assertEquals(listOf(PageView.HIDDEN, PageView.HIDDEN, PageView.HIDDEN, PageView.HIDDEN, PageView.SHOWING), views(5, 4, 0f, dragFrom = 1))
        assertEquals(listOf(PageView.HIDDEN, PageView.SHOWING, PageView.HIDDEN), views(3, 1, 0f, dragFrom = 0))
        // A tap on a far tab while a swipe's drag is still under way: the drag belongs to the old tab and uncovers nothing.
        assertEquals(listOf(PageView.HIDDEN, PageView.HIDDEN, PageView.HIDDEN, PageView.HIDDEN, PageView.SHOWING), views(5, 4, -40f, dragFrom = 1))
        assertEquals(listOf(PageView.HIDDEN, PageView.HIDDEN, PageView.HIDDEN, PageView.HIDDEN, PageView.SHOWING), views(5, 4, 40f, dragFrom = 1))
    }

    // A swipe released short of the commit settles back to exactly 0: the page it uncovered is hidden again.
    @Test fun a_settle_back_to_rest_hides_the_page_again() {
        assertEquals(PageView.PEEKING, tabPageView(5, 2, 3, -0.5f, dragFrom = 2))
        assertEquals(PageView.HIDDEN, tabPageView(5, 2, 3, 0f, dragFrom = 2))
    }

    // A drag reversing across the centre swaps which page is uncovered, never both at once.
    @Test fun a_drag_reversing_across_the_centre_swaps_the_page_uncovered() {
        assertEquals(listOf(PageView.SHOWING, PageView.PEEKING, PageView.HIDDEN), views(3, 0, -30f))
        assertEquals(listOf(PageView.SHOWING, PageView.HIDDEN, PageView.HIDDEN), views(3, 0, 0f))
        assertEquals(listOf(PageView.SHOWING, PageView.HIDDEN, PageView.PEEKING), views(3, 0, 30f))
    }

    // A committed swipe's drag still at full width when the new tab first shows uncovers nothing beside it.
    @Test fun a_drag_left_from_the_tab_before_uncovers_nothing() {
        assertEquals(listOf(PageView.HIDDEN, PageView.HIDDEN, PageView.HIDDEN, PageView.SHOWING, PageView.HIDDEN), views(5, 3, -1000f, dragFrom = 2))
    }

    // A single tab (never paged, but the rule holds): it shows, a drag uncovers nothing else.
    @Test fun a_single_tab_shows_alone() {
        assertEquals(listOf(PageView.SHOWING), views(1, 0, -40f))
    }

    // A horizontal Carousel keeps its swipes; one that starts settled on its last item goes on to the next tab, one
    // settled on its first back to the previous.
    @Test fun a_swipe_past_the_last_item_goes_to_the_next_tab() {
        assertEquals(1, endSwipeStep(atFirst = false, atLast = true, towardNext = true))
        assertEquals(null, endSwipeStep(atFirst = false, atLast = true, towardNext = false))   // back along the row
    }

    @Test fun a_swipe_back_from_the_first_item_goes_to_the_previous_tab() {
        assertEquals(-1, endSwipeStep(atFirst = true, atLast = false, towardNext = false))
        assertEquals(null, endSwipeStep(atFirst = true, atLast = false, towardNext = true))
    }

    // The swipe that brings the row to its end started off the end: it scrolls, it never switches.
    @Test fun the_swipe_that_reaches_the_end_stays() {
        assertEquals(null, endSwipeStep(atFirst = false, atLast = false, towardNext = true))
        assertEquals(null, endSwipeStep(atFirst = false, atLast = false, towardNext = false))
    }

    @Test fun a_one_item_row_goes_either_way() {
        assertEquals(1, endSwipeStep(atFirst = true, atLast = true, towardNext = true))
        assertEquals(-1, endSwipeStep(atFirst = true, atLast = true, towardNext = false))
    }

    // A row counts as at an end only once it has rested there: a selection that just moved is still settling.
    @Test fun the_ends_count_only_once_the_row_has_settled() {
        assertEquals(false to true, carouselEnds(selection = 4, count = 5, msSinceMove = CAROUSEL_SETTLE_MS))
        assertEquals(true to false, carouselEnds(selection = 0, count = 5, msSinceMove = 10_000))
        assertEquals(false to false, carouselEnds(selection = 4, count = 5, msSinceMove = CAROUSEL_SETTLE_MS - 1))
        assertEquals(false to false, carouselEnds(selection = 2, count = 5, msSinceMove = 10_000))
        assertEquals(true to true, carouselEnds(selection = 0, count = 0, msSinceMove = 0))   // nothing to swipe through
    }

    private val loop = listOf(WIDGETS, HOME, GAMES, CONSOLES, TOOLS)

    private fun fixed(tabs: List<MenuCategory>, tab: Int, drag: Float, dragFrom: Int = tab) =
        tabs.indices.map { tabFixedParts(tabs, tab, it, drag, dragFrom) }

    // Home showing, the drag uncovering the Widgets page on its left: Home's row leaves with it, the Widgets page's parts come with it.
    @Test fun toward_the_widgets_page_the_fixed_parts_travel() {
        assertEquals(
            listOf(FixedParts.TRAVELS, FixedParts.TRAVELS, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN),
            fixed(loop, 1, 40f),
        )
    }

    // Home showing, the drag uncovering Games: two top rows alike, so Home's stays still and alone.
    @Test fun between_two_ordinary_tabs_the_fixed_parts_stay_still() {
        assertEquals(
            listOf(FixedParts.HIDDEN, FixedParts.STILL, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN),
            fixed(loop, 1, -40f),
        )
        assertEquals(
            listOf(FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.STILL, FixedParts.HIDDEN, FixedParts.HIDDEN),
            fixed(loop, 2, 40f),
        )
    }

    // The Widgets page showing: toward Home or (wrapping) toward the last page, that page's parts come in with it.
    @Test fun from_the_widgets_page_the_incoming_page_brings_its_fixed_parts() {
        assertEquals(
            listOf(FixedParts.TRAVELS, FixedParts.TRAVELS, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN),
            fixed(loop, 0, -40f),
        )
        assertEquals(
            listOf(FixedParts.TRAVELS, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.TRAVELS),
            fixed(loop, 0, 40f),
        )
        // The last page showing, toward the Widgets page past the loop's end.
        assertEquals(
            listOf(FixedParts.TRAVELS, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.TRAVELS),
            fixed(loop, 4, -40f),
        )
    }

    // At rest, and for a drag a commit has just ended (made from another tab), only the tab showing's, still.
    @Test fun without_a_drag_the_fixed_parts_stay_still() {
        assertEquals(
            listOf(FixedParts.HIDDEN, FixedParts.STILL, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN),
            fixed(loop, 1, 0f),
        )
        assertEquals(
            listOf(FixedParts.STILL, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN),
            fixed(loop, 0, 0f),
        )
        assertEquals(
            listOf(FixedParts.HIDDEN, FixedParts.STILL, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN),
            fixed(loop, 1, 40f, dragFrom = 2),
        )
    }

    // Widgets and Home alone: each is the other's neighbour on both sides, so either way travels.
    @Test fun with_two_pages_both_ways_travel() {
        val two = listOf(WIDGETS, HOME)
        assertEquals(listOf(FixedParts.TRAVELS, FixedParts.TRAVELS), fixed(two, 1, 40f))
        assertEquals(listOf(FixedParts.TRAVELS, FixedParts.TRAVELS), fixed(two, 1, -40f))
        assertEquals(listOf(FixedParts.TRAVELS, FixedParts.TRAVELS), fixed(two, 0, 40f))
        assertEquals(listOf(FixedParts.TRAVELS, FixedParts.TRAVELS), fixed(two, 0, -40f))
        assertEquals(listOf(FixedParts.HIDDEN, FixedParts.STILL), fixed(two, 1, 0f))
    }

    // The Widgets page off: every swipe keeps the row still, wrapping too.
    @Test fun without_the_widgets_page_nothing_travels() {
        val tabs = listOf(HOME, GAMES, CONSOLES, TOOLS)
        assertEquals(listOf(FixedParts.STILL, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN), fixed(tabs, 0, 40f))
        assertEquals(listOf(FixedParts.STILL, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN), fixed(tabs, 0, -40f))
        assertEquals(listOf(FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.HIDDEN, FixedParts.STILL), fixed(tabs, 3, -40f))
        assertEquals(listOf(FixedParts.STILL, FixedParts.HIDDEN), fixed(listOf(HOME, GAMES), 0, 40f))
    }
}
