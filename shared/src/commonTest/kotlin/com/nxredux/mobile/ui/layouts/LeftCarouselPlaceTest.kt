package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.components.FRAMED_SCREEN_EDGE
import com.nxredux.mobile.ui.components.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.components.PAGE_INSET_TOUCH
import com.nxredux.mobile.ui.components.SCREEN_EDGE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LeftCarouselPlaceTest {
    // The caption's sample measures: a name line of 21.1 dp, info rows of 16.9 dp.
    private val nameH = 21.1f
    private val rowH = 16.9f
    private val inset = PAGE_INSET_TOUCH

    private fun box(h: Float) = h - 2 * MENU_TAB_ROW_HEIGHT.value
    private val smallW = 427f
    private val smallBox = box(320f)
    private val arts = CarouselArt.entries.filter { it == CarouselArt.PORTRAIT || it == CarouselArt.SQUARE || it == CarouselArt.LANDSCAPE }
    // The cards whose caption sits beside them on the small screen.
    private val besideArts = arts - CarouselArt.LANDSCAPE

    private fun place(art: CarouselArt, box: Float = smallBox, w: Float = smallW) =
        leftCarouselPlace(box, w, carouselCardAspect(art), inset, nameH, rowH)

    // Only the small screen's box is short enough: the phone sideways (its box with and without the title room), the
    // Nova's frame and its full screen, a tablet keep the centred row.
    @Test fun only_the_small_screen_is_left_anchored() {
        assertTrue(carouselLeftAnchored(smallBox))
        for (h in listOf(box(411f), 287f, 312f, box(480f), box(800f))) assertFalse(carouselLeftAnchored(h), "box $h")
    }

    // Every chrome a screen can have reads as a controller's (no edge, hints and top row in): a controller, the pad
    // or a Layouts toggle coming or going never switches the layout. The small screen stays left-anchored, a phone
    // sideways centred.
    @Test fun the_chrome_never_switches_the_layout() {
        for ((w, h, left) in listOf(Triple(smallW, 320f, true), Triple(860f, 411f, false), Triple(840f, 360f, false))) {
            val chromes = listOf(
                HomeFrame(w, h, false, edge = FRAMED_SCREEN_EDGE),                                   // a controller
                HomeFrame(w, h, false, edge = SCREEN_EDGE, hints = false),                           // touch only
                HomeFrame(w, h, false, edge = FRAMED_SCREEN_EDGE, hints = false),                    // Button hints off
                HomeFrame(w, h, false, edge = FRAMED_SCREEN_EDGE, hints = false, topRow = false),    // the tab words off too
            )
            for (f in chromes) {
                val u = homeUnits(f)
                val area = homeViewBottom(u) - homeUntitledTop(u)
                assertEquals(box(h), area - homeCarouselBoxSlack(u), 1e-3f, "$f")
                assertEquals(left, carouselLeftAnchored(area, homeCarouselBoxSlack(u)), "$f")
            }
        }
        assertEquals(0f, homeCarouselBoxSlack(homeUnits(HomeFrame(smallW, 320f, false))), 1e-3f)
    }

    // The selected card fills the box less its margins (held to half the width, then centred), at the
    // page inset; the caption starts beside it, under its top; the side cards all one size, their bottoms on its bottom.
    @Test fun the_small_screens_places() {
        for (art in besideArts) {
            val p = place(art)
            val label = "$art"
            assertEquals(inset, p.left, 1e-3f, label)
            assertEquals(p.selW / p.selH, carouselCardAspect(art), 1e-3f, label)
            assertTrue(p.selW <= LEFT_CARD_MAX_SHARE * smallW + 1e-3f, label)
            assertEquals(smallBox - p.selBottom, p.selTop, 1e-3f, label)   // centred
            if (art == CarouselArt.PORTRAIT) assertEquals(LEFT_CARD_MARGIN, p.selTop, 1e-3f, label)
            assertEquals(p.left + p.selW + LEFT_FIRST_GAP, p.captionLeft, 1e-3f, label)
            assertEquals(p.captionLeft, p.itemLeft(1f), 1e-3f, label)
            assertEquals(p.selTop + LEFT_CAPTION_DROP, p.captionTop, 1e-3f, label)
            assertEquals(p.rowTop - LEFT_CAPTION_ROW_GAP, p.captionBottom, 1e-3f, label)   // the caption sits on the side cards
            assertTrue(p.side >= LEFT_SIDE_MIN - 1e-3f && p.side <= LEFT_SIDE_SCALE + 1e-3f, label)
            for (d in 1..4) {
                val dd = d.toFloat()
                assertEquals(p.selBottom, p.itemTop(dd) + p.selH * p.scale(dd), 1e-3f, "$label at $d")
                assertEquals(p.side, p.scale(dd), 1e-3f, "$label at $d")
                if (d > 1) assertEquals(p.selW * p.side + LEFT_SIDE_GAP, p.itemLeft(dd) - p.itemLeft(dd - 1f), 1e-3f, "$label at $d")
            }
        }
        val portrait = place(CarouselArt.PORTRAIT)
        assertEquals(smallBox - 2 * LEFT_CARD_MARGIN, portrait.selH, 1e-3f)
        assertEquals(LEFT_NAME_LINES, portrait.nameLines)   // two name lines and the info row
    }

    // A caption beside the card (the name and the info row) ends above the side cards, on every art and box; the side
    // cards shrink for it.
    @Test fun the_caption_never_overlaps_the_row() {
        for (art in arts) for (box in listOf(smallBox, 200f, 150f, 100f, 70f)) {
            val p = place(art, box)
            if (p.under) continue
            val captionBottom = p.captionTop + p.nameLines * nameH + STACK_CAPTION_GAP.value + rowH
            assertTrue(captionBottom + LEFT_CAPTION_ROW_GAP <= p.rowTop + 1e-3f, "$art $box: $captionBottom over ${p.rowTop}")
        }
        val tight = place(CarouselArt.PORTRAIT)   // two name lines and the info row: the side cards shrink for them
        assertTrue(tight.side < LEFT_SIDE_SCALE, "side ${tight.side}")
    }

    // A card too wide to leave the info row room beside it takes the caption under the row; Portrait and Square stay
    // beside on the small screen.
    @Test fun a_wide_card_takes_the_caption_under_the_row() {
        assertTrue(place(CarouselArt.LANDSCAPE).under)
        assertFalse(place(CarouselArt.PORTRAIT).under)
        assertFalse(place(CarouselArt.SQUARE).under)
        // The place a beside caption would have had: one name line and no info row.
        val (w, h) = cardInRoom(LEFT_CARD_MAX_SHARE * smallW, smallBox - 2 * LEFT_CARD_MARGIN, carouselCardAspect(CarouselArt.LANDSCAPE))
        assertTrue(w / h > 1f)
    }

    // Under the row: the card at the inset, a share of the height that fills the box, the caption at its left under it
    // with one name line and the info row kept, the three gaps (title to card, card to name, info to tabs) alike, the
    // side cards' bottoms on the card's.
    @Test fun the_wide_cards_places() {
        for (box in listOf(smallBox, 220f, 200f)) {
            val p = place(CarouselArt.LANDSCAPE, box)
            val label = "box $box"
            assertTrue(p.under, label)
            assertEquals(inset, p.left, 1e-3f, label)
            assertEquals(inset, p.captionLeft, 1e-3f, label)
            assertEquals(1, p.nameLines, label)
            assertEquals(carouselCardAspect(CarouselArt.LANDSCAPE), p.selW / p.selH, 1e-3f, label)
            val top = LEFT_CARD_MARGIN
            val caption = LEFT_UNDER_NAME_GAP + nameH + STACK_CAPTION_GAP.value + rowH
            val fit = box - top - caption - LEFT_UNDER_BOTTOM
            assertEquals(fit * LEFT_WIDE_CARD_SHARE, p.selH, 1e-3f, label)
            val spare = p.selTop - top
            assertTrue(spare > 0f, label)
            assertEquals(spare, p.captionTop - LEFT_UNDER_NAME_GAP - p.selBottom, 1e-3f, label)
            val captionBottom = p.captionTop + nameH + STACK_CAPTION_GAP.value + rowH
            assertEquals(spare, box - LEFT_UNDER_BOTTOM - captionBottom, 1e-3f, label)
            for (d in listOf(-1f, 1f, 2f, 3f)) assertEquals(p.selBottom, p.itemTop(d) + p.selH * p.scale(d), 1e-3f, "$label at $d")
            assertTrue(p.side >= LEFT_SIDE_MIN - 1e-3f && p.side <= LEFT_SIDE_SCALE + 1e-3f, label)
        }
        // The 427 x 320 dp screen's card: about 140 dp tall, the gaps about 8 dp over the page's rhythm each.
        val p = place(CarouselArt.LANDSCAPE)
        assertTrue(p.selH in 135f..145f, "card ${p.selH}")
        // On a narrow body the card is held to the body less both insets.
        val narrow = place(CarouselArt.LANDSCAPE, w = 300f)
        assertEquals(300f - 2 * inset, narrow.selW, 1e-3f)
    }

    // The selection is drawn at the left anchor; one step moves an item smoothly between the anchor and the side places
    // on either side.
    @Test fun the_row_slides_to_the_anchor() {
        val p = place(CarouselArt.PORTRAIT)
        assertEquals(p.left, p.itemLeft(0f), 1e-3f)
        assertEquals(p.selTop, p.itemTop(0f), 1e-3f)
        assertEquals(1f, p.scale(0f), 1e-3f)
        // Halfway to the previous place: half shrunk, halfway along, bottom level, fully drawn.
        assertEquals((1f + p.side) / 2, p.scale(-0.5f), 1e-3f)
        assertEquals((p.left + p.itemLeft(-1f)) / 2, p.itemLeft(-0.5f), 1e-3f)
        assertEquals(p.selBottom, p.itemTop(-0.5f) + p.selH * p.scale(-0.5f), 1e-3f)
        assertEquals(1f, p.alpha(-0.5f), 1e-3f)
        assertEquals(p.side, p.scale(-1f), 1e-3f)
        assertTrue(p.visible(-1f))
        assertFalse(p.visible(-2f))
        val mid = p.itemLeft(0.5f)
        assertTrue(mid > p.left && mid < p.itemLeft(1f))
        assertEquals(p.selBottom, p.itemTop(0.5f) + p.selH * p.scale(0.5f), 1e-3f)
        // The row runs off the right edge: the last item laid out is past it.
        assertTrue(p.itemLeft(p.reach - 1f) >= smallW)
    }

    // The right edge fades while more games follow off the screen, not when the last one is in view.
    @Test fun the_end_fade_shows_while_the_row_overflows() {
        val p = place(CarouselArt.PORTRAIT)
        assertTrue(p.moreAfter(0f, 10))
        assertTrue(p.moreAfter(5f, 10))
        assertFalse(p.moreAfter(9f, 10))
        assertFalse(p.moreAfter(0f, 2))
    }

    // The previous game is a side card in the page inset: its bottom on the selected card's, its right edge the side gap
    // left of it, cut by the left edge (the inset less the gap showing: 15 dp, the 27 dp touch-only inset less 12).
    @Test fun the_previous_game_sits_in_the_inset_cut_by_the_left_edge() {
        for (art in arts) {
            val p = place(art)
            val s = p.scale(-1f)
            val l = p.itemLeft(-1f)
            assertEquals(p.side, s, 1e-3f, "$art")
            assertEquals(p.selBottom, p.itemTop(-1f) + p.selH * s, 1e-3f, "$art")
            assertEquals(p.left - LEFT_SIDE_GAP, l + p.selW * s, 1e-3f, "$art")
            assertTrue(l < 0f, "$art: $l")
            assertEquals(inset - LEFT_SIDE_GAP, l + p.selW * s, 1e-3f, "$art")
            assertTrue(p.visible(-1f), "$art")
        }
    }

    // The first game has none before it: nothing at the previous place and no left fade; from the second on, the left
    // edge fades over the previous card.
    @Test fun the_left_fade_shows_while_a_previous_game_is_cut() {
        val p = place(CarouselArt.PORTRAIT)
        assertFalse(p.moreBefore(0f, 10))
        assertTrue(p.moreBefore(1f, 10))
        assertTrue(p.moreBefore(9f, 10))
        assertFalse(p.moreBefore(0f, 0))
        // With the first game selected, no index lands at the previous place: every item is at d = index ≥ 0.
        assertTrue((0 until 10).none { p.itemLeft(it - 0f) < p.left })
    }

    // At rest the small screen's right edge cuts a side card, part of it showing and part hidden, so the edge's fade
    // lies over the next game, never over a gap or a sliver.
    @Test fun the_right_edge_cuts_a_side_card() {
        for (art in arts) {
            val w = smallW
            val p = place(art)
            val cardW = p.selW * p.side
            val cut = (1..24).first { p.itemLeft(it.toFloat()) + cardW > w }
            val shown = w - p.itemLeft(cut.toFloat())
            assertTrue(shown >= LEFT_PEEK - 1e-3f && shown <= cardW - LEFT_PEEK + 1e-3f, "$art $w: $shown of $cardW (side ${p.side})")
        }
        // No size from the caption's cap down to the least side card cuts one: the cap stays.
        assertEquals(LEFT_SIDE_SCALE, leftSidePeekScale(LEFT_SIDE_SCALE, 200f, 146f), 1e-3f)
    }

    // The small screen keeps the first genre and the year: the publisher and further genres don't fit beside the cover.
    @Test fun the_small_screens_info_line_keeps_the_first_genre_the_year_and_the_count() {
        val line = listOf(InfoLine(InfoKind.GENRE, "Shooter / Run and Gun"), InfoLine(InfoKind.RELEASE, "1994 · Konami"))
        assertEquals(listOf(InfoLine(InfoKind.GENRE, "Shooter"), InfoLine(InfoKind.RELEASE, "1994")), leftCaptionLine(line))
        assertEquals(emptyList(), leftCaptionLine(listOf(InfoLine(InfoKind.RELEASE, "Konami"))))
        val time = listOf(InfoLine(InfoKind.TIME, "4m 6s · Today"))
        assertEquals(time, leftCaptionLine(time))
        val ra = listOf(InfoLine(InfoKind.ACHIEVEMENTS, "3 of 22"), InfoLine(InfoKind.NEXT, "Next: Boss"))
        assertEquals(listOf(InfoLine(InfoKind.ACHIEVEMENTS, "3 of 22")), leftCaptionLine(ra))
    }
    // Cut-outs on the small screen: a box kind is LEFT_CUTOUT_SHARE of the Portrait card, centred in its room, every
    // cut-out its height on one bottom line; equal widths are the card row exactly.
    @Test fun the_small_screens_cut_outs() {
        val portrait = place(CarouselArt.PORTRAIT)
        for (art in listOf(CarouselArt.BOX3D, CarouselArt.BOX2D)) {
            val p = leftCarouselPlace(smallBox, smallW, cutOutKindAspect(art), inset, nameH, rowH, share = LEFT_CUTOUT_SHARE)
            assertFalse(p.under, "$art")
            assertEquals(portrait.selH * LEFT_CUTOUT_SHARE, p.selH, 1e-3f, "$art")
            assertEquals(p.selTop - portrait.selTop, portrait.selBottom - p.selBottom, 1e-3f, "$art")
            assertTrue(p.selTop > portrait.selTop, "$art")
            val aspects = listOf(0.78f, 0.72f, 0.9f, 2f / 3f, 0.8f, 0.75f, 0.7f)
            val sizes = aspects.map { p.cutOutSize(it) }
            for ((a, wh) in aspects.zip(sizes)) {
                assertEquals(p.selH, wh.second, 1e-3f, "$art $a")
                assertEquals(p.selH * a, wh.first, 1e-3f, "$art $a")
            }
            val widths = FloatArray(sizes.size) { sizes[it].first }
            for (k in 1..4) {
                val at = k.toFloat()
                fun l(i: Int) = p.cutOutLeft(i, at, widths)
                assertEquals(p.left, l(k), 1e-3f)
                assertEquals(p.cutOutCaptionLeft(widths[k]), l(k + 1), 1e-3f)
                assertEquals(p.left + widths[k] + LEFT_FIRST_GAP, l(k + 1), 1e-3f)
                assertEquals(LEFT_SIDE_GAP, l(k + 2) - (l(k + 1) + widths[k + 1] * p.side), 1e-3f)
                assertEquals(LEFT_SIDE_GAP, p.left - (l(k - 1) + widths[k - 1] * p.side), 1e-3f)
                for (i in 0 until sizes.size) {
                    val d = i - at
                    assertEquals(p.selBottom, p.cutOutTop(d, sizes[i].second) + sizes[i].second * p.scale(d), 1e-3f)
                }
                // Through the rest the edges move on without a jump.
                for (i in 0 until sizes.size) assertEquals(p.cutOutLeft(i, at - 1e-4f, widths), p.cutOutLeft(i, at + 1e-4f, widths), 0.05f)
            }
            val even = FloatArray(6) { p.selW }
            for (i in 0 until 6) for (at in listOf(0f, 1.5f, 2f, 3.25f)) assertEquals(p.itemLeft(i - at), p.cutOutLeft(i, at, even), 1e-3f)
        }
        // Wheel leaves no room beside it: caption goes under the row.
        val wheel = leftCarouselPlace(smallBox, smallW, cutOutKindAspect(CarouselArt.WHEEL), inset, nameH, rowH, share = LEFT_CUTOUT_SHARE)
        assertTrue(wheel.under)
        assertEquals(wheel.captionLeft, wheel.cutOutCaptionLeft(wheel.selW * 0.8f), 1e-3f)
        assertEquals(wheel.selH, wheel.cutOutSize(cutOutKindAspect(CarouselArt.WHEEL)).second, 1e-3f)
    }

    // A square card is drawn a little smaller than its room, the freed height split over and under it.
    @Test fun a_square_card_takes_its_share() {
        val full = leftCarouselPlace(smallBox, smallW, 1f, inset, nameH, rowH)
        val small = leftCarouselPlace(smallBox, smallW, 1f, inset, nameH, rowH, share = LEFT_SQUARE_SHARE)
        assertEquals(full.selH * LEFT_SQUARE_SHARE, small.selH, 1e-3f)
        assertEquals(small.selW, small.selH, 1e-3f)
        assertEquals(smallBox - small.selBottom, small.selTop, 1e-3f)
    }

    // A logo wider than a Landscape card is no wider than one, so it reads at the Landscape card's size, not the width's.
    @Test fun a_wheel_is_no_wider_than_a_landscape_card() {
        val card = place(CarouselArt.LANDSCAPE)
        val wheel = leftCarouselPlace(smallBox, smallW, cutOutKindAspect(CarouselArt.WHEEL), inset, nameH, rowH, share = LEFT_CUTOUT_SHARE)
        assertEquals(card.selW, wheel.selW, 1e-3f)
        assertEquals(card.selW / WHEEL_TYPICAL_ASPECT, wheel.selH, 1e-3f)
        assertEquals(card.selW, wheel.cutOutSize(3.5f).first, 1e-3f)   // a wider logo than the usual too
        assertEquals(smallBox - wheel.captionTop, smallBox - card.captionTop + (card.selH - wheel.selH) / 3, 1e-3f)
    }

    // A Mix keeps its caption beside it as a Square card does: at the half width's full size, the side items a little
    // smaller than a card's ([LEFT_MIX_SIDE_MIN]) so the two name lines and the info line fit over them.
    @Test fun a_mix_takes_the_caption_beside_it() {
        val p = leftCarouselPlace(
            smallBox, smallW, cutOutKindAspect(CarouselArt.MIX), inset, nameH, rowH, sideMin = LEFT_MIX_SIDE_MIN,
        )
        assertFalse(p.under)
        assertEquals(LEFT_CARD_MAX_SHARE * smallW, p.selW, 1e-3f)
        assertEquals(LEFT_NAME_LINES, p.nameLines)
        assertTrue(p.side >= LEFT_MIX_SIDE_MIN - 1e-4f)
    }

    // Carousel Home's row: a lower card further in, so the card before it shows between it and the page's edge.
    @Test fun aPeekKeepsRoomForTheCardBefore() {
        val p = leftCarouselPlace(268f, smallW, cutOutKindAspect(CarouselArt.BOX3D), inset, nameH, rowH, share = LEFT_CUTOUT_SHARE, peek = true)
        assertEquals(LEFT_PEEK_CARD_H, p.selH, 0.01f)
        assertFalse(p.under)
        val widths = FloatArray(3) { p.selW }
        assertTrue(p.cutOutVisible(0, 1f, widths))
        assertTrue(p.cutOutLeft(0, 1f, widths) + p.selW * p.side > LEFT_BEFORE_ROOM)
    }

    // A wide card there has its caption nearer the card, and the room over and under the two is even once the drop is off.
    @Test fun aPeeksWideCardKeepsItsCaptionNear() {
        fun at(peek: Boolean) = leftCarouselPlace(268f, smallW, cutOutKindAspect(CarouselArt.WHEEL), inset, nameH, rowH, share = LEFT_CUTOUT_SHARE, peek = peek)
        fun gap(p: LeftCarouselPlace) = p.captionTop - p.selBottom - LEFT_UNDER_NAME_GAP
        val p = at(true)
        assertTrue(p.under)
        assertTrue(gap(p) < gap(at(false)))
        val foot = 268f - (p.captionTop + nameH + 3f + rowH) - LEFT_UNDER_BOTTOM
        val drop = LEFT_PEEK_DROP - LEFT_UNDER_BOTTOM
        assertEquals(p.selTop - LEFT_CARD_MARGIN - drop, foot + drop, 0.01f)
        assertEquals(smallW - (p.left + p.selW), p.left, 0.01f)   // in the middle, its caption at its left edge
        assertEquals(p.left, p.captionLeft)
        // The console in the info line, or over the name: the same card.
        val over = leftCarouselPlace(268f, smallW, cutOutKindAspect(CarouselArt.WHEEL), inset, nameH, rowH, share = LEFT_CUTOUT_SHARE, overH = rowH + STACK_CAPTION_GAP.value, peek = true)
        assertEquals(over.selH, p.selH, 0.01f)
        assertTrue(foot > -LEFT_UNDER_BOTTOM)   // the caption still ends in its box
    }
}
