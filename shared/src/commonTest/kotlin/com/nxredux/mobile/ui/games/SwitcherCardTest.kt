package com.nxredux.mobile.ui.games

import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.runner.PicturePlace
import kotlin.test.Test
import kotlin.test.assertEquals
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
    fun the_card_in_focus_is_exactly_on_its_rectangle() {
        val r = row(4)
        for (i in 0..3) assertEquals(0f, r.shift(i, i.toFloat()))
        assertEquals(switcherCardSlot(area, 1f), r.slot)
    }

    @Test
    fun cards_lie_one_slot_and_a_gap_apart() {
        val r = row(4)
        val step = switcherCardSlot(area, 1f).width + SWITCHER_CARD_GAP.value
        for (at in listOf(0f, 0.4f, 2f, 3f)) for (i in 0..2) assertEquals(step, r.shift(i + 1, at) - r.shift(i, at), 0.01f)
    }

    @Test
    fun a_tap_finds_the_card_under_it() {
        val r = row(3) // slots 480 wide, from 260; the next from 748
        assertEquals(1, r.cardAt(500f, 200f, at = 1f, drag = 0f))
        assertEquals(2, r.cardAt(900f, 200f, 1f, 0f))
        assertEquals(0, r.cardAt(100f, 200f, 1f, 0f))
        assertNull(r.cardAt(744f, 200f, 1f, 0f)) // the gap
        assertNull(r.cardAt(500f, 450f, 1f, 0f)) // under the card
        assertNull(r.cardAt(100f, 200f, 0f, 0f)) // nothing before the first
        assertEquals(1, r.cardAt(900f, 200f, 1f, 300f)) // dragged along
    }

    @Test
    fun the_cards_in_view_and_one_more_each_way_are_kept() {
        val r = row(9)
        assertEquals(0..2, r.near(at = 0f, drag = 0f))
        assertEquals(2..6, r.near(4f, 0f))
        assertEquals(6..8, r.near(8f, 0f))
    }

    @Test
    fun an_edge_fades_only_with_a_card_beyond_it_and_never_into_the_focused_card() {
        val r = row(3)
        assertTrue(r.startRoom(at = 0f, drag = 0f, inset = 12f) <= 12f)
        assertEquals(260f, r.endRoom(0f, 0f, 12f), 0.01f)
        assertEquals(252f, r.startRoom(1f, 0f, 12f), 0.01f) // the first card runs 240 under the frame
        assertTrue(r.endRoom(2f, 0f, 12f) <= 12f)
        assertTrue(row(1).endRoom(0f, 0f, 12f) <= 12f)
    }
}
