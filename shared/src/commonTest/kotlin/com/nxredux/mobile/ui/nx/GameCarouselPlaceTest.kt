package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.MENU_BOTTOM_ROW_ROOM
import com.nxredux.mobile.ui.gameListHeaderLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameCarouselPlaceTest {
    // The default text size's caption: an 18 sp name line (≈ 21.1 dp), 14.4 sp info rows (≈ 16.9 dp).
    private val nameH = 21.1f
    private val rowH = 16.9f

    /** A Games tab screen: its box (the screen less the 44 dp title room and the tab row's 36) and its centre line in it. */
    private data class Screen(val name: String, val w: Float, val h: Float) {
        val box = h - MENU_TAB_ROW_HEIGHT.value - MENU_BOTTOM_ROW_ROOM.value
        val centre = h / 2 - MENU_TAB_ROW_HEIGHT.value
    }

    private val nova = Screen("Nova", 640f, 480f)
    private val phone = Screen("phone", 914f, 411f)
    private val small = Screen("small", 427f, 320f)
    private val screens = listOf(nova, phone, small)
    private val arts = listOf(CarouselArt.PORTRAIT, CarouselArt.SQUARE, CarouselArt.LANDSCAPE)

    private fun rows(s: Screen, art: CarouselArt) = gameCaptionRowCount(s.box, s.w, carouselCardAspect(art), nameH, rowH)
    private fun place(s: Screen, art: CarouselArt) =
        gameCarouselPlace(s.box, s.w, carouselCardAspect(art), gameCaptionH(nameH, rowH, rows(s, art)), s.centre)

    /** The lowest card bottom anywhere in a slide: the selection, its neighbours, and every item between two rests. */
    private fun lowestBottom(p: GameCarouselPlace): Float {
        val g = p.g
        var lowest = 0f
        var d = 0f
        while (d <= 4f) {
            val top = rowItemTop(p.nbTop, p.selTop, d)
            val scale = rowItem(RowStyle.CAROUSEL, d, g).scale
            lowest = maxOf(lowest, top + g.itemH / 2 + g.itemH * scale / 2)
            d += 0.05f
        }
        return lowest
    }

    // The caption starts the gap under the lowest card, selection or side card, at rest or sliding, on every screen and
    // card shape; its reserve ends over the tab row; the selection keeps its ring's room under the title row.
    @Test fun the_caption_clears_every_card_and_the_tab_row() {
        for (s in screens) for (art in arts) {
            val p = place(s, art)
            val label = "${s.name} $art"
            assertTrue(p.g.itemH > 1f, label)
            assertTrue(p.captionTop >= lowestBottom(p) + CAPTION_GAP - 1e-3f, "$label: ${p.captionTop} vs ${lowestBottom(p)}")
            val bottom = p.captionTop + gameCaptionH(nameH, rowH, rows(s, art))
            assertTrue(bottom <= s.box, "$label: caption bottom $bottom over the tab row at ${s.box}")
            assertTrue(p.selTop >= GRID_RING_ROOM, "$label: selection top ${p.selTop}")
        }
    }

    // The row keeps its place: the neighbours centred on the screen's centre line, the selection raised half its caption
    // and the gap over them.
    @Test fun the_neighbours_sit_on_the_centre_line_and_the_selection_is_raised() {
        for (s in screens) for (art in arts) {
            val p = place(s, art)
            assertEquals(s.centre, p.nbTop + p.g.itemH / 2, 1e-3f)
            assertEquals((CAPTION_GAP + gameCaptionH(nameH, rowH, rows(s, art))) / 2, p.nbTop - p.selTop, 1e-3f)
        }
    }

    // Where the caption fits, the card keeps the row's usual size: a phone's Portrait card is today's.
    @Test fun a_card_shrinks_only_where_the_caption_needs_it() {
        val p = place(phone, CarouselArt.PORTRAIT)
        val usual = carouselRowPlace(phone.box, CAPTION_GAP + gameCaptionH(nameH, rowH, rows(phone, CarouselArt.PORTRAIT)), phone.w,
            cardAspect = carouselCardAspect(CarouselArt.PORTRAIT)).g
        assertEquals(usual, p.g)
        // The small screen's shrinks, its gaps and neighbours with it.
        val sm = place(small, CarouselArt.PORTRAIT)
        val smUsual = carouselRowPlace(small.box, CAPTION_GAP + gameCaptionH(nameH, rowH, 1), small.w,
            cardAspect = carouselCardAspect(CarouselArt.PORTRAIT)).g
        assertTrue(sm.g.itemH < smUsual.itemH)
        assertEquals(smUsual.gap / smUsual.itemH, sm.g.gap / sm.g.itemH, 1e-4f)
        assertEquals(smUsual.scale, sm.g.scale)
    }

    // The info rows a screen keeps, for Portrait cards: the Nova all three, the phone two, the small screen the title's
    // one line. More rows never take the card under its share of the box.
    @Test fun each_screen_keeps_the_rows_it_has_room_for() {
        assertEquals(3, rows(nova, CarouselArt.PORTRAIT))
        assertEquals(2, rows(phone, CarouselArt.PORTRAIT))
        assertEquals(1, rows(small, CarouselArt.PORTRAIT))
        for (s in screens) for (art in arts) {
            val n = rows(s, art)
            if (n > 1) {
                val one = gameCarouselPlace(s.box, s.w, carouselCardAspect(art), gameCaptionH(nameH, rowH, 1)).g.itemH
                val h = gameCarouselPlace(s.box, s.w, carouselCardAspect(art), gameCaptionH(nameH, rowH, n)).g.itemH
                assertTrue(h >= minOf(one, GAME_CARD_MIN_SHARE * s.box) - 0.01f, "${s.name} $art")
            }
        }
    }

    private val time = InfoLine(InfoKind.TIME, "4m 0s · 2 days ago")
    private val ach = InfoLine(InfoKind.ACHIEVEMENTS, "3 of 20")
    private val next = InfoLine(InfoKind.NEXT, "Next: Boss")
    private val genre = InfoLine(InfoKind.GENRE, "Platform")
    private val release = InfoLine(InfoKind.RELEASE, "2003 · Konami")

    private fun shown(info: List<InfoLine>, facts: List<InfoLine>, achievements: Boolean, max: Int) =
        gameCaptionRows(stackCaptionRows(info), gameListHeaderLine(facts, achievements), max)

    // At one row the caption is the page title's line: played, the play time; else Game info's choice, the
    // achievements, or the details where the achievements have none; nothing known, the "Game" tag.
    @Test fun one_row_is_the_page_titles_line() {
        val facts = listOf(ach, next, genre, release)
        assertEquals(listOf(listOf(time)), shown(listOf(ach, next, time), facts + time, achievements = true, max = 1))
        assertEquals(listOf(listOf(ach, next)), shown(listOf(ach, next), facts, achievements = true, max = 1))
        assertEquals(listOf(listOf(genre, release)), shown(listOf(genre, release), facts, achievements = false, max = 1))
        assertEquals(listOf(listOf(genre, release)), shown(emptyList(), listOf(genre, release), achievements = true, max = 1))
        assertEquals(listOf(listOf(InfoLine(InfoKind.GENRE, "Game"))), shown(emptyList(), emptyList(), achievements = false, max = 1))
    }

    // Short of room the release goes first, then the genre; the play time and the achievements stay; all fit, all show.
    @Test fun the_details_go_before_the_stats() {
        val details = listOf(genre, release, time)
        val facts = listOf(genre, release, time)
        assertEquals(listOf(listOf(genre), listOf(release), listOf(time)), shown(details, facts, achievements = false, max = 3))
        assertEquals(listOf(listOf(genre), listOf(time)), shown(details, facts, achievements = false, max = 2))
        // Unplayed: the details are the title's line, both kept.
        assertEquals(listOf(listOf(genre), listOf(release)), shown(listOf(genre, release), listOf(genre, release), achievements = false, max = 2))
        // Achievements and the play time: two rows, both kept at two.
        assertEquals(listOf(listOf(ach, next), listOf(time)), shown(listOf(ach, next, time), listOf(ach, next, time), achievements = true, max = 2))
    }

    // Extra info off: no info and no line, so the caption is the name alone at any row count.
    @Test fun extra_info_off_draws_the_name_alone() {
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

    // Home's Carousel and the main menu's rows keep their own layout.
    @Test fun home_and_main_menu_rows_are_unchanged() {
        assertEquals(176f, homeCarouselX(1f, 200f, 120f), 1e-4f)
        assertEquals(312f, homeCarouselX(2f, 200f, 120f), 1e-4f)
        val g = RowGeometry(itemW = 200f, itemH = 140f, scale = 0.75f, gap = 16f, top = 0f, taper = 0.8f)
        assertTrue(rowItem(RowStyle.CAROUSEL, 3.5f, g).visible)
        assertEquals(0.5f, rowItem(RowStyle.CAROUSEL, 3.5f, g).alpha, 1e-4f)
        assertTrue(!rowItem(RowStyle.CAROUSEL, 4f, g).visible)
        assertEquals(0..7, rowComposeWindow(3f, 20))
    }
}
