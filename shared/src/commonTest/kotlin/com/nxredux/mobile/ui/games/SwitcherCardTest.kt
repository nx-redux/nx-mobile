package com.nxredux.mobile.ui.games

import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.runner.PicturePlace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SwitcherCardTest {
    private val area = PxRect(0f, 0f, 1000f, 500f)

    private fun assertRect(x: Float, y: Float, width: Float, height: Float, r: PxRect) {
        assertEquals(x, r.x, 0.01f)
        assertEquals(y, r.y, 0.01f)
        assertEquals(width, r.width, 0.01f)
        assertEquals(height, r.height, 0.01f)
    }

    @Test
    fun the_slot_is_limited_by_the_room_above_the_rows() = // room: 400 - 12 - 76 = 312 high
        assertRect(292f, 12f, 416f, 312f, switcherCardSlot(PxRect(0f, 0f, 1000f, 400f), density = 1f))

    @Test
    fun a_picture_is_cut_evenly_to_fill_the_card() {
        val card = PxRect(100f, 12f, 400f, 300f)
        assertRect(75f, 12f, 450f, 300f, switcherCropRect(card, 240f, 160f)) // 3:2: the sides
        assertRect(100f, -38f, 400f, 400f, switcherCropRect(card, 50f, 50f)) // 1:1: top and bottom
        assertRect(100f, 12f, 400f, 300f, switcherCropRect(card, 640f, 480f)) // 4:3: none of it
    }

    @Test
    fun a_picture_in_bounds_of_its_own_shape_is_whole() { // where the game's copy starts from
        val place = PxRect(37f, 5f, 900f, 600f)
        assertRect(37f, 5f, 900f, 600f, switcherCropRect(place, 900f, 600f))
    }

    @Test
    fun a_narrow_areas_slot_is_60_percent_wide_and_centred_in_its_room() = // room: 12 to 924
        assertRect(100f, 355.5f, 300f, 225f, switcherCardSlot(PxRect(0f, 0f, 500f, 1000f), density = 1f))

    @Test
    fun a_large_areas_slot_is_capped_and_centred_in_its_room_at_any_density() {
        assertRect(260f, 38f, 480f, 360f, switcherCardSlot(area, density = 1f))
        assertRect(760f, 788f, 480f, 360f, switcherCardSlot(PxRect(0f, 0f, 2000f, 2000f), density = 1f))
        assertRect(1520f, 1576f, 960f, 720f, switcherCardSlot(PxRect(0f, 0f, 4000f, 4000f), density = 2f))
    }

    @Test
    fun the_area_offset_carries_through() =
        assertRect(200f, 405.5f, 300f, 225f, switcherCardSlot(PxRect(100f, 50f, 500f, 1000f), density = 1f))

    @Test
    fun the_rows_room_scales_with_density() = // room: 324 - 24 - 152 = 148 high
        assertRect(401.33f, 24f, 197.33f, 148f, switcherCardSlot(PxRect(0f, 0f, 1000f, 324f), density = 2f))

    @Test
    fun an_area_with_no_room_has_an_empty_slot() =
        assertRect(500f, 12f, 0f, 0f, switcherCardSlot(PxRect(0f, 0f, 1000f, 60f), density = 1f))

    @Test
    fun grow_goes_to_the_place_written_for_this_window() {
        val place = PicturePlace(1000, 500, 100f, 0f, 800f, 500f)
        assertEquals(PxRect(100f, 0f, 800f, 500f), switcherGrowRect(area, 1000, 500, place, 1.6f))
    }

    @Test
    fun grow_is_a_centred_fit_when_the_window_changed_or_no_place_is_known() {
        val fit = PxRect(166.67f, 0f, 666.67f, 500f) // 4:3 in 1000 x 500
        val stale = PicturePlace(500, 1000, 0f, 0f, 500f, 375f)
        for (p in listOf(stale, null)) {
            val r = switcherGrowRect(area, 1000, 500, p, 4f / 3f)
            assertEquals(fit.x, r.x, 0.01f)
            assertEquals(fit.y, r.y, 0.01f)
            assertEquals(fit.width, r.width, 0.01f)
            assertEquals(fit.height, r.height, 0.01f)
        }
    }

    @Test
    fun grow_stays_in_its_own_window_when_the_picture_is_in_another() {
        // A skin that splits the Fold's inner screen: the game above, the switcher below.
        val below = PxRect(500f, 1400f, 850f, 980f)
        val place = PicturePlace(1848, 2448, 52f, 90f, 1744f, 1163f)
        assertRect(500f, 1606.67f, 850f, 566.67f, switcherGrowRect(below, 1848, 2448, place, 1.5f))
    }

    @Test
    fun a_picture_shares_the_screen_its_middle_is_on() {
        val menu = PxRect(44f, 104f, 1160f, 980f)
        assertTrue(switcherSharesScreen(menu, PxRect(44f, 48f, 1160f, 696f)))   // starts above the menu's area
        assertFalse(switcherSharesScreen(menu, PxRect(300f, 1100f, 600f, 450f)))
    }

    @Test
    fun a_growing_card_goes_evenly_from_its_box_to_the_place_in_its_own_area() {
        val inWindow = PxRect(40f, 30f, 1000f, 500f) // the area, moved in its window
        val card = PxRect(260f, 38f, 480f, 360f)
        val place = PicturePlace(1200, 600, 140f, 30f, 800f, 500f)
        fun grown(share: Float) = switcherGrownBox(card, inWindow, 1200, 600, place, 1.6f, share)
        assertEquals(card, grown(0f))
        assertRect(100f, 0f, 800f, 500f, grown(1f))
        assertRect(180f, 19f, 640f, 430f, grown(0.5f))
        // Its own shape at the end, so nothing of the picture is cut any more.
        assertRect(100f, 0f, 800f, 500f, switcherCropRect(grown(1f), 640f, 400f))
    }

    @Test
    fun a_growing_card_with_no_place_ends_fitted_in_its_area() {
        val card = PxRect(260f, 38f, 480f, 360f)
        assertRect(166.67f, 0f, 666.67f, 500f, switcherGrownBox(card, PxRect(40f, 30f, 1000f, 500f), 1200, 600, null, 4f / 3f, 1f))
    }

    @Test
    fun card_state() {
        val now = 10_000_000_000L
        assertEquals("Playing now", switcherCardState(live = true, savedAt = null, now))
        assertNull(switcherCardState(false, null, now))
        assertEquals("Saved just now", switcherCardState(false, now - 59_000, now))
        assertEquals("Saved 1 min ago", switcherCardState(false, now - 60_000, now))
        assertEquals("Saved 11 min ago", switcherCardState(false, now - 11 * 60_000, now))
        assertEquals("Saved 2 h ago", switcherCardState(false, now - 2 * 3_600_000, now))
        assertEquals("Saved 3 d ago", switcherCardState(false, now - 3 * 86_400_000L, now))
        assertEquals("Saved just now", switcherCardState(false, now + 5_000, now)) // a clock that moved back
    }

    @Test
    fun the_saved_label_turns_at_the_next_whole_unit() {
        val now = 10_000_000_000L
        fun turns(savedAt: Long) {
            val next = nextSavedChange(now, listOf(savedAt))!!
            assertTrue(next > now)
            assertEquals(switcherCardState(false, savedAt, now), switcherCardState(false, savedAt, next - 1))
            assertTrue(switcherCardState(false, savedAt, now) != switcherCardState(false, savedAt, next))
        }
        for (age in listOf(-5_000L, 0L, 59_999L, 60_000L, 59 * 60_000L, 3_600_000L, 5 * 3_600_000L + 7, 86_400_000L, 3 * 86_400_000L + 1)) turns(now - age)
        assertEquals(now + 50_000, nextSavedChange(now, listOf(now - 3 * 3_600_000L, now - 10_000))) // the soonest
        assertNull(nextSavedChange(now, emptyList()))
    }

    private fun row(count: Int) = SwitcherRow(area, count, density = 1f)

    @Test
    fun the_card_in_focus_is_exactly_the_slot() {
        val r = row(4)
        for (i in 0..3) assertEquals(switcherCardSlot(area, 1f), r.box(i, i.toFloat()))
    }

    @Test
    fun the_cards_beside_it_are_smaller_and_centred_on_its_line_one_gap_apart() { // slot 480 x 360 at (260, 38)
        val r = row(4)
        assertRect(748f, 56f, 432f, 324f, r.box(2, 1f))
        assertRect(1188f, 56f, 432f, 324f, r.box(3, 1f))
        assertRect(-180f, 56f, 432f, 324f, r.box(0, 1f))
    }

    @Test
    fun halfway_through_a_step_the_two_cards_are_equal_and_symmetric() {
        val r = row(4)
        assertRect(40f, 47f, 456f, 342f, r.box(1, 1.5f))
        assertRect(504f, 47f, 456f, 342f, r.box(2, 1.5f))
    }

    @Test
    fun the_gap_holds_and_nothing_jumps_all_through_a_step() {
        val r = row(5)
        var before = (0..4).map { r.box(it, 1f) }
        for (k in 1..200) {
            val now = (0..4).map { r.box(it, 1f + k / 100f) }
            for (i in 0..3) assertEquals(SWITCHER_CARD_GAP.value, now[i + 1].x - now[i].x - now[i].width, 0.01f)
            for (i in 0..4) {
                assertEquals(before[i].x, now[i].x, 5f) // a hundredth of a step
                assertEquals(before[i].width, now[i].width, 0.5f)
            }
            before = now
        }
    }

    @Test
    fun a_swipe_keeps_the_card_under_the_finger_past_its_neighbours_too() {
        val r = row(6)
        for (drag in listOf(-200f, -700f, -1300f)) {
            val b = r.box(1, 1f + r.swipeMove(drag))
            assertEquals(500f + drag, b.x + b.width / 2f, 0.01f)
        }
        assertEquals(-r.swipeMove(-700f), r.swipeMove(700f))
    }

    @Test
    fun a_swipe_let_go_carries_on_and_rests_on_a_card() { // a card and its gap: 464 px, then 440
        val r = row(8)
        assertEquals(2, r.swipeTarget(2f, -100f, 0f, flick = 500f))      // let go near its own card
        assertEquals(3, r.swipeTarget(2f, -300f, 0f, flick = 500f))
        assertEquals(3, r.swipeTarget(2f, -30f, -600f, flick = 500f))    // a short flick is a card
        assertEquals(1, r.swipeTarget(2f, 30f, 600f, flick = 500f))
        assertEquals(5, r.swipeTarget(2f, -200f, -4500f, flick = 500f))  // a hard one several
        assertEquals(7, r.swipeTarget(2f, -200f, -20000f, flick = 500f)) // up to the last
        assertEquals(0, r.swipeTarget(2f, 200f, 20000f, flick = 500f))
        assertEquals(2, r.swipeTarget(2f, -100f, 600f, flick = 500f))    // flicked back the other way
    }

    @Test
    fun a_tap_finds_the_card_drawn_under_it() {
        val r = row(3)
        assertEquals(1, r.cardAt(500f, 200f, at = 1f))
        assertEquals(2, r.cardAt(900f, 200f, 1f))
        assertEquals(0, r.cardAt(100f, 200f, 1f))
        assertEquals(1, r.cardAt(500f, 45f, 1f))
        assertNull(r.cardAt(900f, 45f, 1f)) // over a smaller card
        assertNull(r.cardAt(744f, 200f, 1f)) // the gap
        assertNull(r.cardAt(500f, 450f, 1f)) // under the card
        assertNull(r.cardAt(100f, 200f, 0f)) // nothing before the first
        assertEquals(1, r.cardAt(900f, 200f, 1f + r.swipeMove(300f))) // dragged along
    }

    @Test
    fun the_cards_in_view_and_one_more_each_way_are_kept() {
        val r = row(9)
        assertEquals(0..2, r.near(0f))
        assertEquals(2..6, r.near(4f))
        assertEquals(6..8, r.near(8f))
    }

    @Test
    fun with_no_room_for_a_card_only_the_one_in_focus_is_kept() {
        val r = SwitcherRow(PxRect(0f, 0f, 1000f, 80f), 9, density = 1f)
        assertTrue(r.slot.width < 1f)
        assertEquals(4..4, r.near(4f))
        assertEquals(5..5, r.near(4.6f))
        assertEquals(0..0, r.near(-0.7f))
        assertEquals(8..8, r.near(8.7f))
    }

    @Test
    fun an_edge_fades_only_with_a_card_beyond_it_and_never_into_the_focused_card() {
        val r = row(3)
        assertTrue(r.startRoom(at = 0f, inset = 12f) <= 12f)
        assertEquals(260f, r.endRoom(0f, 12f), 0.01f)
        assertEquals(204f, r.startRoom(1f, 12f), 0.01f) // the first card runs 192 under the frame
        assertTrue(r.endRoom(2f, 12f) <= 12f)
        assertTrue(row(1).endRoom(0f, 12f) <= 12f)
    }
}
