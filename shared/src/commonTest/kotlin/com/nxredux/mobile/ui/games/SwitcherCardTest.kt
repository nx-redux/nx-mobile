package com.nxredux.mobile.ui.games

import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.runner.PicturePlace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SwitcherCardTest {
    private val area = PxRect(0f, 0f, 1000f, 500f)

    @Test
    fun a_4_3_picture_is_limited_by_the_room_above_the_rows() {
        val r = switcherCardRect(area, 4f / 3f, density = 1f) // room: 500 - 12 - 76 = 412 high
        assertEquals(412f, r.height, 0.01f)
        assertEquals(549.33f, r.width, 0.01f)
        assertEquals(12f, r.y, 0.01f)
        assertEquals(225.33f, r.x, 0.01f) // held to the top, centred
    }

    @Test
    fun a_wide_picture_leaves_room_for_the_cards_beside_it() {
        val r = switcherCardRect(area, 3f, density = 1f)
        assertEquals(888f, r.width, 0.01f)
        assertEquals(296f, r.height, 0.01f)
        assertEquals(56f, r.x, 0.01f)
    }

    @Test
    fun the_area_offset_and_density_carry_through() {
        val r = switcherCardRect(PxRect(100f, 50f, 1000f, 500f), 3f, density = 2f) // top 24, rows 152
        assertEquals(776f, r.width, 0.01f)
        assertEquals(212f, r.x, 0.01f)
        assertEquals(74f, r.y, 0.01f)
    }

    @Test
    fun the_rows_room_scales_with_density() {
        val r = switcherCardRect(PxRect(0f, 0f, 1000f, 324f), 4f / 3f, density = 2f) // room: 324 - 24 - 152 = 148 high
        assertEquals(148f, r.height, 0.01f)
        assertEquals(197.33f, r.width, 0.01f)
    }

    @Test
    fun an_area_narrower_than_the_side_room_has_an_empty_card() {
        val r = switcherCardRect(PxRect(0f, 0f, 100f, 500f), 4f / 3f, density = 1f)
        assertEquals(0f, r.width)
        assertEquals(0f, r.height)
        assertEquals(50f, r.x, 0.01f)
    }

    @Test
    fun a_bad_aspect_takes_the_areas() {
        assertEquals(switcherCardRect(area, 2f, 1f), switcherCardRect(area, 0f, 1f))
        assertEquals(switcherCardRect(area, 2f, 1f), switcherCardRect(area, Float.NaN, 1f))
    }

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

    @Test
    fun a_card_not_loaded_yet_takes_the_shape_before_it() {
        assertEquals(listOf(4f / 3f, 1.5f, 1.5f, 1f), switcherAspects(listOf(null, 1.5f, null, 1f)))
    }

    private fun row(vararg aspects: Float) = SwitcherRow(area, aspects.toList(), density = 1f)

    @Test
    fun the_card_in_focus_is_exactly_on_its_rectangle() {
        val r = row(1.37f, 1.5f, 3f, 0.7f)
        for (i in r.cards.indices) assertEquals(0f, r.shift(i, i.toFloat()))
        assertEquals(switcherCardRect(area, 1.37f, 1f), r.cards[0])
    }

    @Test
    fun cards_lie_one_gap_apart_wherever_the_row_is() {
        val r = row(1.37f, 1.5f, 3f, 0.7f)
        for (at in listOf(0f, 0.4f, 2f, 3f)) for (i in 0..2) {
            val end = r.cards[i].x + r.cards[i].width + r.shift(i, at)
            assertEquals(SWITCHER_CARD_GAP.value, r.cards[i + 1].x + r.shift(i + 1, at) - end, 0.01f)
        }
    }

    @Test
    fun a_tap_finds_the_card_under_it() {
        val r = row(4f / 3f, 4f / 3f, 4f / 3f) // 549.33 wide, from 225.33; the next from 782.67
        assertEquals(1, r.cardAt(500f, 200f, at = 1f, drag = 0f))
        assertEquals(2, r.cardAt(900f, 200f, 1f, 0f))
        assertEquals(0, r.cardAt(100f, 200f, 1f, 0f))
        assertNull(r.cardAt(778f, 200f, 1f, 0f)) // the gap
        assertNull(r.cardAt(500f, 450f, 1f, 0f)) // under the card
        assertNull(r.cardAt(100f, 200f, 0f, 0f)) // nothing before the first
        assertEquals(1, r.cardAt(900f, 200f, 1f, 300f)) // dragged along
    }

    @Test
    fun the_cards_in_view_and_one_more_each_way_are_kept() {
        val r = row(*FloatArray(9) { 4f / 3f })
        assertEquals(0..2, r.near(at = 0f, drag = 0f))
        assertEquals(2..6, r.near(4f, 0f))
        assertEquals(6..8, r.near(8f, 0f))
    }

    @Test
    fun an_edge_fades_only_with_a_card_beyond_it_and_never_into_the_focused_card() {
        val r = row(4f / 3f, 4f / 3f, 4f / 3f)
        assertTrue(r.startRoom(at = 0f, drag = 0f, inset = 12f) <= 12f)
        assertEquals(225.33f, r.endRoom(0f, 0f, 12f), 0.01f)
        assertEquals(225.33f, r.startRoom(1f, 0f, 12f), 0.01f)
        assertTrue(r.endRoom(2f, 0f, 12f) <= 12f)
        val wide = row(3f, 3f) // from 56 to 944
        assertEquals(56f, wide.endRoom(0f, 0f, 12f), 0.01f)
        assertTrue(row(3f).endRoom(0f, 0f, 12f) <= 12f)
    }

    @Test
    fun the_name_is_under_the_card_upright_and_over_the_rows_sideways() {
        assertEquals(424f, row(4f / 3f, 3f).nameTop(1f), 0.01f)
        val upright = SwitcherRow(PxRect(0f, 0f, 500f, 1000f), listOf(1f, 3f), 1f) // 388 wide
        assertEquals(400f, upright.nameTop(0f), 0.01f)
        assertEquals(141.33f, upright.nameTop(1f), 0.01f)
        assertEquals(270.67f, upright.nameTop(0.5f), 0.01f)
    }
}
