package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.components.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.gameListHeaderLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameCarouselPlaceTest {
    // The caption's sample measures: a name line of 21.1 dp, info rows of 16.9 dp.
    private val nameH = 21.1f
    private val rowH = 16.9f

    /** A Games tab screen: its box (the screen less the 44 dp title room and the 44 dp tab row). */
    private data class Screen(val name: String, val w: Float, val h: Float) {
        val box = h - 2 * MENU_TAB_ROW_HEIGHT.value
    }

    private val nova = Screen("Nova", 640f, 480f)
    private val phone = Screen("phone", 914f, 411f)
    private val small = Screen("small", 427f, 320f)
    private val tablet = Screen("tablet", 1280f, 800f)
    private val screens = listOf(nova, phone, small, tablet)
    private val arts = listOf(CarouselArt.PORTRAIT, CarouselArt.SQUARE, CarouselArt.LANDSCAPE)

    private val captionH = gameCaptionH(nameH, rowH, 1)
    private fun place(s: Screen, art: CarouselArt) =
        gameCarouselPlace(s.box, s.w, carouselCardAspect(art), captionH)

    /** The centre of the card [d] steps from the selection as drawn: its unscaled box's top, plus half of it (scaled about its centre). */
    private fun centre(p: GameCarouselPlace, d: Float) = p.cardTop(d) + p.g.itemH / 2
    private fun bottom(p: GameCarouselPlace, d: Float) = centre(p, d) + p.g.itemH * p.g.sideScale(d) / 2

    // The selected card and its caption are one block, centred in the box: as much room over the card as under the
    // caption's reserve; the caption starts the gap under the card and ends over the tab row.
    @Test fun the_block_is_centred_and_the_caption_follows_the_card() {
        for (s in screens) for (art in arts) {
            val p = place(s, art)
            val label = "${s.name} $art"
            assertTrue(p.g.itemH > 1f, label)
            val captionBottom = p.captionTop + captionH
            assertEquals(p.selTop - CAROUSEL_BLOCK_DROP, s.box - captionBottom + CAROUSEL_BLOCK_DROP, 1f, label)   // centred, then dropped
            assertEquals(p.selTop + p.g.itemH + CAPTION_GAP, p.captionTop, 1e-3f, label)
            assertTrue(captionBottom <= s.box, "$label: caption bottom $captionBottom over the tab row at ${s.box}")
            assertTrue(p.selTop - CAROUSEL_BLOCK_DROP >= CAROUSEL_BLOCK_MARGIN - 1e-3f, "$label: margin over the block ${p.selTop}")
            assertTrue(s.box - captionBottom + CAROUSEL_BLOCK_DROP >= CAROUSEL_BLOCK_MARGIN - 1e-3f, "$label: margin under the block")
        }
    }

    // Side cards stand centred on a line a little under the selected card's centre, so the smaller the card the higher
    // its bottom; none is under the selected card's, at rest or sliding, so none reaches the caption.
    @Test fun the_side_cards_centre_a_little_under_the_selected_cards_centre() {
        for (s in screens.take(3)) for (art in arts) {
            val p = place(s, art)
            val label = "${s.name} $art"
            val selBottom = p.selTop + p.g.itemH
            val line = p.selTop + p.g.itemH * (0.5f + CAROUSEL_SIDE_DROP)
            assertEquals(p.selTop + p.g.itemH / 2, centre(p, 0f), 1e-3f, label)
            var d = 0f
            while (d <= 4f) {
                assertTrue(bottom(p, d) <= selBottom + 1e-3f, "$label at $d")
                assertTrue(bottom(p, d) <= p.captionTop - CAPTION_GAP + 1e-3f, "$label at $d")
                d += 0.05f
            }
            for (n in listOf(1f, 2f, 3f, 3.5f)) assertEquals(line, centre(p, n), 1e-3f, "$label at $n")
            // The row's scale has a floor past a few steps, where the cards stop shrinking and so stop rising.
            var last = selBottom
            for (n in listOf(1f, 2f, 3f)) {
                assertTrue(bottom(p, n) < last - 1e-3f, "$label at $n: ${bottom(p, n)} not above $last")
                last = bottom(p, n)
            }
            assertTrue(bottom(p, 3.5f) <= last + 1e-3f, label)
        }
    }

    // Where the caption fits, the card keeps the row's usual size: the Nova's Portrait card is the row's usual.
    @Test fun a_card_shrinks_only_where_the_caption_needs_it() {
        val p = place(nova, CarouselArt.PORTRAIT)
        val usual = carouselRowPlace(nova.box, CAPTION_GAP + captionH, nova.w,
            cardAspect = carouselCardAspect(CarouselArt.PORTRAIT)).g
        assertEquals(usual, p.g)
        // The small screen's shrinks to fit its block, its gaps and neighbours with it.
        val sm = place(small, CarouselArt.PORTRAIT)
        val smUsual = carouselRowPlace(small.box, CAPTION_GAP + captionH, small.w,
            cardAspect = carouselCardAspect(CarouselArt.PORTRAIT)).g
        assertTrue(sm.g.itemH < smUsual.itemH)
        assertEquals(smUsual.gap / smUsual.itemH, sm.g.gap / sm.g.itemH, 1e-4f)
        assertEquals(smUsual.scale, sm.g.scale)
        assertTrue(sm.g.itemH < p.g.itemH)
    }

    private val time = InfoLine(InfoKind.TIME, "4m 0s · 2 days ago")
    private val ach = InfoLine(InfoKind.ACHIEVEMENTS, "3 of 20")
    private val next = InfoLine(InfoKind.NEXT, "Next: Boss")
    private val genre = InfoLine(InfoKind.GENRE, "Platform")
    private val release = InfoLine(InfoKind.RELEASE, "2003 · Konami")

    // The one row under the name: played, the play time; else the details, else the achievements; nothing on, none.
    @Test fun the_info_row_is_the_page_titles_line() {
        assertEquals(listOf(time), gameListHeaderLine(listOf(genre, release, ach, next, time)))
        assertEquals(listOf(genre, release), gameListHeaderLine(listOf(genre, release, ach, next)))
        assertEquals(listOf(ach, next), gameListHeaderLine(listOf(ach, next)))
        assertEquals(emptyList(), gameListHeaderLine(emptyList()))
    }

    // Every game draws the same one row, so without a synopsis the block keeps its place whatever the game; with room
    // kept for a synopsis it centres on the caption the game draws.
    @Test fun the_block_moves_only_for_a_synopsis() {
        for (s in screens) for (art in arts) assertEquals(0f, place(s, art).shift(captionH - 5f), "${s.name} $art")
        val reserve = captionH + 60f
        val p = gameCarouselPlace(tablet.box, tablet.w, carouselCardAspect(CarouselArt.PORTRAIT), reserve, captionH)
        assertEquals(0f, p.shift(0f))   // nothing measured yet: the reserve's place
        assertEquals(30f, p.shift(captionH), 1e-3f)
    }

    // A handheld has no room for a synopsis: its caption is the console, the name and the info row.
    @Test fun a_handheld_keeps_no_synopsis() {
        val over = rowH + STACK_CAPTION_GAP.value
        for (s in listOf(nova, phone, small)) for (art in arts) {
            assertEquals(0, gameSynopsisLines(s.box, s.w, carouselCardAspect(art), gameCaptionH(nameH + over, rowH, CAPTION_SYNOPSIS_ROOM_ROWS), captionH + over, 20f), "${s.name} $art")
        }
    }

    // On the phone the row runs past both edges: an item drawn at rest reaches past the screen's edge, more than
    // ROW_REACH a side, and the last one drawn is off the screen.
    @Test fun the_phones_neighbours_reach_both_edges() {
        val g = place(phone, CarouselArt.PORTRAIT).g
        val half = phone.w / 2
        val reach = carouselReach(g, half)
        assertTrue(reach > ROW_REACH, "reach $reach")
        val outer = (1 until reach.toInt()).filter { d -> rowItem(RowStyle.CAROUSEL, d.toFloat(), g, reach).let { it.visible && it.alpha == 1f } }
        assertTrue(outer.any { d -> g.restDx(d.toFloat()) + g.itemW * g.sideScale(d.toFloat()) / 2 >= half })
        val last = reach.toInt() - 1
        assertTrue(g.restDx(last.toFloat()) - g.itemW * g.sideScale(last.toFloat()) / 2 >= half)
        assertTrue(!rowItem(RowStyle.CAROUSEL, reach, g, reach).visible)
    }

    // Horizontal caption keeps synopsis lines where box has room, capped at CAPTION_SYNOPSIS_MAX.
    @Test fun the_synopsis_room_comes_from_the_box() {
        val name = 24f; val row = 19f; val line = 26f
        val one = gameCaptionH(name, row, 1)
        assertEquals(0, gameSynopsisLines(290f, 914f, 2f / 3f, one, one, line))   // a phone held sideways
        val tall = gameSynopsisLines(650f, 475f, 2f / 3f, gameCaptionH(name, row, 3), one, line)   // the Fold cover upright
        assertTrue(tall in CAPTION_SYNOPSIS_MIN..CAPTION_SYNOPSIS_MAX, "$tall")
        assertEquals(CAPTION_SYNOPSIS_MAX, gameSynopsisLines(2000f, 475f, 2f / 3f, one, one, line))
        val usual = gameCarouselPlace(650f, 475f, 2f / 3f, gameCaptionH(name, row, 3), one).g.itemH
        assertEquals(usual, gameCarouselPlace(650f, 475f, 2f / 3f, gameCaptionH(name, row, 3) + gameSynopsisH(tall, line), one).g.itemH)
        assertEquals(0f, gameSynopsisH(0, line))
    }

    // With no caption (two screens) the card grows into the caption's room: larger than with one, never wider than the
    // tile share of the body, clear of the box's margins, centred.
    @Test fun a_captionless_card_takes_the_caption_room() {
        for ((area, w) in listOf(560f to 300f, 340f to 914f, 700f to 420f)) for (aspect in listOf(920f / 430f, 1f, 2f / 3f)) {
            val one = gameCaptionH(24f, 19f, 1)
            val with = gameCarouselPlace(area, w, aspect, one, one).g
            val none = gameCarouselPlace(area, w, aspect, 0f, 0f)
            assertTrue(none.g.itemH >= with.itemH - 0.01f, "$area $w $aspect")
            assertTrue(none.g.itemW <= maxOf(CAROUSEL_TILE_MAX_SHARE * w, with.itemW) + 0.01f, "$area $w $aspect")
            assertTrue(none.g.itemH <= maxOf(area - 2 * CAROUSEL_BLOCK_MARGIN, with.itemH) + 0.01f, "$area $w $aspect")
            assertEquals((area - none.g.itemH) / 2, none.selTop, 0.01f)
        }
    }

    @Test fun a_caption_head_counts_only_its_shown_lines() {
        assertEquals(20f + 6f + 30f, captionHeadH(listOf(20f, 30f), gap = 6f))
        assertEquals(30f, captionHeadH(listOf(30f), gap = 6f))
        assertEquals(-6f, captionHeadH(emptyList(), gap = 6f))
        assertEquals(18f, captionDrawnHeight(captionHeadH(emptyList(), gap = 6f), listOf(18f), gap = 6f))
    }

    @Test fun hidden_caption_lines_close_up() {
        assertEquals(CaptionLines(over = false, name = false), captionLines(GameCaption(over = { null }, nameShown = false), title = "Sonic"))
        assertEquals(CaptionLines(over = true, name = true), captionLines(GameCaption(over = { "Mega Drive" }), title = "Sonic"))
        assertEquals(CaptionLines(over = false, name = true), captionLines(GameCaption(over = null), title = "Sonic"))
        assertEquals(CaptionLines(over = false, name = true), captionLines(null, title = "Sonic"))
        assertEquals(CaptionLines(over = false, name = true), captionLines(GameCaption(over = { "Mega Drive" }), title = null))
    }
}
