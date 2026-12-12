package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.gameListHeaderLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameCarouselPlaceTest {
    // The default text size's caption: an 18 sp name line (≈ 21.1 dp), 14.4 sp info rows (≈ 16.9 dp).
    private val nameH = 21.1f
    private val rowH = 16.9f

    /** A Games tab screen: its box (the screen less the 44 dp title room and the tab row's 36). */
    private data class Screen(val name: String, val w: Float, val h: Float) {
        val box = h - HOME_TOP_ROW - MENU_TAB_ROW_HEIGHT.value
    }

    private val nova = Screen("Nova", 640f, 480f)
    private val phone = Screen("phone", 914f, 411f)
    private val small = Screen("small", 427f, 320f)
    private val tablet = Screen("tablet", 1280f, 800f)
    private val screens = listOf(nova, phone, small, tablet)
    private val arts = listOf(CarouselArt.PORTRAIT, CarouselArt.SQUARE, CarouselArt.LANDSCAPE)

    private fun rows(s: Screen, art: CarouselArt) = gameCaptionRowCount(s.box, s.w, carouselCardAspect(art), nameH, rowH)
    private fun place(s: Screen, art: CarouselArt) =
        gameCarouselPlace(s.box, s.w, carouselCardAspect(art), gameCaptionH(nameH, rowH, rows(s, art)), gameCaptionH(nameH, rowH, 1))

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
            val captionBottom = p.captionTop + gameCaptionH(nameH, rowH, rows(s, art))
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
        val usual = carouselRowPlace(nova.box, CAPTION_GAP + gameCaptionH(nameH, rowH, rows(nova, CarouselArt.PORTRAIT)), nova.w,
            cardAspect = carouselCardAspect(CarouselArt.PORTRAIT)).g
        assertEquals(usual, p.g)
        // The small screen's shrinks to fit its block, its gaps and neighbours with it.
        val sm = place(small, CarouselArt.PORTRAIT)
        val smUsual = carouselRowPlace(small.box, CAPTION_GAP + gameCaptionH(nameH, rowH, 1), small.w,
            cardAspect = carouselCardAspect(CarouselArt.PORTRAIT)).g
        assertTrue(sm.g.itemH < smUsual.itemH)
        assertEquals(smUsual.gap / smUsual.itemH, sm.g.gap / sm.g.itemH, 1e-4f)
        assertEquals(smUsual.scale, sm.g.scale)
        assertTrue(sm.g.itemH < p.g.itemH)
    }

    // The info rows a screen keeps, for Portrait cards: the phone and the small screen the title's one line, the
    // Nova and a tablet more. Every screen keeps the margin over and under its block, and the card at its usual size
    // wherever one row leaves the margin.
    @Test fun each_screen_keeps_the_rows_it_has_room_for() {
        assertEquals(1, rows(phone, CarouselArt.PORTRAIT))
        assertEquals(1, rows(small, CarouselArt.PORTRAIT))
        assertEquals(3, rows(nova, CarouselArt.PORTRAIT))
        assertTrue(rows(tablet, CarouselArt.PORTRAIT) >= 2)
        for (s in screens) for (art in arts) {
            val n = rows(s, art)
            val p = place(s, art)
            val label = "${s.name} $art"
            val under = s.box - (p.captionTop + gameCaptionH(nameH, rowH, n))
            assertTrue(p.selTop - CAROUSEL_BLOCK_DROP >= CAROUSEL_BLOCK_MARGIN - 1e-3f && under + CAROUSEL_BLOCK_DROP >= CAROUSEL_BLOCK_MARGIN - 1e-3f, label)
            val usual = carouselRowPlace(s.box, CAPTION_GAP + gameCaptionH(nameH, rowH, 1), s.w, cardAspect = carouselCardAspect(art)).g
            if (n > 1) assertEquals(usual, p.g, label)
            if (n < GAME_CAPTION_MAX_ROWS) {
                val more = (s.box - usual.itemH - CAPTION_GAP - gameCaptionH(nameH, rowH, n + 1)) / 2
                assertTrue(more < CAROUSEL_BLOCK_MARGIN, "$label: another row would still leave $more")
            }
        }
    }

    // A screen keeping more than one row centres the block on the caption the selected game draws: fewer rows drawn
    // leave as much room over the card as under them, the card's size (the reserve's) unchanged; a one-row screen keeps
    // its place whatever is drawn.
    @Test fun the_block_centres_on_the_caption_drawn() {
        for (s in screens) for (art in arts) {
            val n = rows(s, art)
            val p = place(s, art)
            val label = "${s.name} $art"
            assertEquals(n > 1, p.perGame, label)
            assertEquals(0f, p.shift(0f), label)   // nothing measured yet: the reserve's place
            assertEquals(0f, p.shift(gameCaptionH(nameH, rowH, n)), 1e-4f, label)
            for (drawn in 0..n) {
                val h = gameCaptionH(nameH, rowH, drawn)
                val top = p.selTop + p.shift(h)
                val over = top - CAROUSEL_BLOCK_DROP
                val under = s.box - (top + p.g.itemH + CAPTION_GAP + h) + CAROUSEL_BLOCK_DROP
                if (n > 1) assertEquals(over, under, 1e-3f, "$label drawing $drawn")
                else assertEquals(0f, p.shift(h), "$label drawing $drawn")
                assertTrue(under >= CAROUSEL_BLOCK_MARGIN - 1e-3f, "$label drawing $drawn: under $under")
            }
        }
        // The Nova's unplayed game (two rows of three) sits half a row lower than a played one.
        val p = place(nova, CarouselArt.PORTRAIT)
        assertEquals((STACK_CAPTION_GAP.value + rowH) / 2, p.shift(gameCaptionH(nameH, rowH, 2)), 1e-3f)
    }

    private val time = InfoLine(InfoKind.TIME, "4m 0s · 2 days ago")
    private val ach = InfoLine(InfoKind.ACHIEVEMENTS, "3 of 20")
    private val next = InfoLine(InfoKind.NEXT, "Next: Boss")
    private val genre = InfoLine(InfoKind.GENRE, "Platform")
    private val release = InfoLine(InfoKind.RELEASE, "2003 · Konami")

    private fun shown(info: List<InfoLine>, facts: List<InfoLine>, max: Int) =
        gameCaptionRows(stackCaptionRows(info), gameListHeaderLine(facts), max)

    // At one row the caption is the page title's line: played, the play time; else the details, else the
    // achievements; nothing on, the name alone.
    @Test fun one_row_is_the_page_titles_line() {
        val facts = listOf(genre, release, ach, next)
        assertEquals(listOf(listOf(time)), shown(listOf(genre, release, ach, next, time), facts + time, max = 1))
        assertEquals(listOf(listOf(genre, release)), shown(listOf(genre, release, ach, next), facts, max = 1))
        assertEquals(listOf(listOf(ach, next)), shown(listOf(ach, next), listOf(ach, next), max = 1))
        assertEquals(emptyList(), shown(emptyList(), emptyList(), max = 1))
    }

    // Short of room the release goes first, then the genre; the play time and the achievements stay; all fit, all show.
    @Test fun the_details_go_before_the_stats() {
        val details = listOf(genre, release, time)
        val facts = listOf(genre, release, time)
        assertEquals(listOf(listOf(genre), listOf(release), listOf(time)), shown(details, facts, max = 3))
        assertEquals(listOf(listOf(genre), listOf(time)), shown(details, facts, max = 2))
        // Unplayed: the details are the title's line, both kept.
        assertEquals(listOf(listOf(genre), listOf(release)), shown(listOf(genre, release), listOf(genre, release), max = 2))
        // Achievements and the play time: two rows, both kept at two.
        assertEquals(listOf(listOf(ach, next), listOf(time)), shown(listOf(ach, next, time), listOf(ach, next, time), max = 2))
    }

    // Every Info toggle off: no info and no line, so the caption is the name alone at any row count.
    @Test fun every_toggle_off_draws_the_name_alone() {
        for (max in 1..3) assertEquals(emptyList(), gameCaptionRows(emptyList(), emptyList(), max))
    }

    // On the phone the row runs past both edges: an item drawn at rest reaches past the screen's edge, more than
    // the three a side the row used to stop at, and the last one drawn is off the screen.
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

    // The main menu's rows keep their own layout.
    @Test fun main_menu_rows_are_unchanged() {
        val g = RowGeometry(itemW = 200f, itemH = 140f, scale = 0.75f, gap = 16f, top = 0f, taper = 0.8f)
        assertTrue(rowItem(RowStyle.CAROUSEL, 3.5f, g).visible)
        assertEquals(0.5f, rowItem(RowStyle.CAROUSEL, 3.5f, g).alpha, 1e-4f)
        assertTrue(!rowItem(RowStyle.CAROUSEL, 4f, g).visible)
        assertEquals(0..7, rowComposeWindow(3f, 20))
    }

    // A horizontal caption keeps synopsis lines only where its box has the room: none on a phone held sideways, some on a
    // tall box, never more than ten, and a reserve that leaves the usual card its size.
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

    // The Games tab's console line over a caption's name keeps its room while its Name is hidden (drawn empty), so the
    // name and the card never move; off the tab, or with no name, there is none.
    @Test fun a_row_without_a_console_line_keeps_no_room() {
        assertEquals(false, captionOverReserved(GameCaption(over = { null }, oneRow = false), title = "Sonic"))   // Home's All games card
        assertEquals(true, captionOverReserved(GameCaption(over = { "Mega Drive" }, oneRow = false), title = "Sonic"))
        assertEquals(false, captionOverReserved(GameCaption(over = null, oneRow = false), title = "Sonic"))
        assertEquals(false, captionOverReserved(null, title = "Sonic"))
        assertEquals(false, captionOverReserved(GameCaption(over = { "Mega Drive" }, oneRow = false), title = null))
    }

    // The head a caption is placed by: only the console line and name it draws, a gap between; none, minus the gap
    // the first info row would put after it, so the rows start at the caption's top.
    @Test fun a_caption_head_counts_only_its_shown_lines() {
        assertEquals(20f + 6f + 30f, captionHeadH(listOf(20f, 30f), gap = 6f))
        assertEquals(30f, captionHeadH(listOf(30f), gap = 6f))
        assertEquals(-6f, captionHeadH(emptyList(), gap = 6f))
        assertEquals(18f, captionDrawnHeight(captionHeadH(emptyList(), gap = 6f), listOf(18f), gap = 6f))
    }

    // A hidden console line or game name is not drawn: the caption's lines close up under the card.
    @Test fun hidden_caption_lines_close_up() {
        assertEquals(CaptionLines(over = false, name = false), captionLines(GameCaption(over = { null }, oneRow = false, nameShown = false), title = "Sonic"))
        assertEquals(CaptionLines(over = true, name = true), captionLines(GameCaption(over = { "Mega Drive" }, oneRow = false), title = "Sonic"))
        assertEquals(CaptionLines(over = false, name = true), captionLines(null, title = "Sonic"))
    }
}
