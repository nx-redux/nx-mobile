package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.ui.TOOLS_TAB_TILE
import com.nxredux.mobile.ui.components.HOME_RING_OUT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GamesGridTest {
    private fun list(w: Float, h: Float, rows: Int, art: GridArt = GridArt.LANDSCAPE, tv: Boolean = false, centred: Boolean = false) =
        ListGridPlan(gamesGridUnits(homeUnits(HomeFrame(w, h, h > w, insetStart = 16f, insetEnd = 16f, edge = 12f, twoLineName = true)), art), rows, details = tv, centred = centred)

    @Test fun a_list_rests_on_whole_rows_clear_of_the_name_and_the_hints() {
        for ((w, h) in listOf(640f to 436f, 411f to 780f, 1280f to 756f)) for (art in GridArt.entries) {
            val p = list(w, h, rows = 40, art = art)
            if (p.peek) continue
            assertTrue(p.top > p.foot && p.blockEnd <= p.bottom + 8f, "$w x $h $art")
            assertTrue(p.blockEnd + p.pitch > p.bottom - 2 * (p.top - p.foot), "$w x $h $art: another row fits")
            // A row out of view to the page's foot, then back up: each only as far as it has to go.
            assertEquals(1, p.topRow(HomeCell(0, 0, p.page, 4), 0))
            assertEquals(1, p.topRow(HomeCell(0, 0, 1, 4), 1))
            assertEquals(40 - p.page, p.topRow(HomeCell(0, 0, 39, 4), 0))
            assertEquals(p.scrollEnd, p.offset(p.lastTop), 0.01f)
            assertEquals(3, p.nearestTop(3.4f * p.pitch))
            assertEquals(4, p.nearestTop(3.6f * p.pitch))
        }
    }

    @Test fun the_bottom_fade_eases_in_over_the_hints_while_a_tight_list_moves() {
        // Two rows that end right over the hints.
        val u = gamesGridUnits(homeUnits(HomeFrame(427f, 272f, false, insetStart = 20f, insetEnd = 20f, edge = 6f, twoLineName = true)), GridArt.LANDSCAPE)
        val p = (200..320).map { ListGridPlan(u.copy(h = it.toFloat()), 10) }.first { it.page == 2 }
        assertTrue(p.blockEnd + u.gap >= p.bottom)
        assertTrue(p.bottomFade(-p.pitch / 2).let { it[1].first - it[0].first } > 20f)
        assertTrue(p.bottomFade(0f)[0].first >= p.blockEnd)
    }

    @Test fun a_short_list_does_not_scroll_and_apps_sit_in_the_middle() {
        val p = list(640f, 436f, rows = 1)
        assertEquals(0f, p.scrollEnd); assertEquals(0, p.lastTop)
        val apps = list(640f, 436f, rows = 1, centred = true)
        assertEquals(apps.top - apps.foot, apps.bottom - apps.blockEnd, 0.01f)
    }

    @Test fun a_low_screen_shows_one_whole_row_and_ends_over_the_hints() {
        val p = (200..260).map { list(480f, it.toFloat(), rows = 10) }.first { it.peek && it.scrollEnd % it.pitch in 24f..it.pitch - 24f }
        assertTrue(p.peek)
        assertEquals(1, p.page)
        assertEquals(p.bottom - HOME_STRIP_MARGIN, p.top + 10 * p.pitch - p.u.gap - p.scrollEnd, 0.01f)
        // At the end the row cut under the name melts away there; a whole first row is never shaded.
        assertTrue(p.topFade(p.scrollEnd).last().first - p.foot > 20f)
        assertEquals(p.topFade(0f), p.topFade(p.pitch))
    }

    @Test fun two_rows_a_hair_too_tall_are_still_both_in_view() {
        val u = homeUnits(HomeFrame(1280f, 756f, false, insetStart = 16f, insetEnd = 16f, edge = 12f))
        val tight = ListGridPlan(u, 10, details = true).let { p -> ListGridPlan(u.copy(h = u.h - (p.bottom - p.foot) + 2 * p.pitch - u.gap - 2f), 10, details = true) }
        assertEquals(2, tight.page)
        assertTrue(!tight.peek && tight.blockEnd <= tight.bottom + 8f)
    }

    @Test fun only_the_rows_near_the_page_are_drawn() {
        val p = list(640f, 436f, rows = 100)
        assertEquals(0, p.rowsShown(0f).first)
        val mid = p.rowsShown(p.offset(50))
        assertTrue(50 in mid && 50 + p.page in mid && mid.count() <= p.page + 4, "$mid")
        assertEquals(99, p.rowsShown(p.scrollEnd).last)
        assertTrue(list(640f, 436f, rows = 0).rowsShown(0f).isEmpty())
    }

    @Test fun tileWidthsAndColumnsByArtType() {
        assertEquals(4, gamesGridColumns(8, GridArt.SQUARE))
        assertEquals(2, gamesGridColumns(8, GridArt.LANDSCAPE))
        assertEquals(2 to 1, gamesGridColumns(4, GridArt.SQUARE) to gamesGridColumns(4, GridArt.LANDSCAPE))
        val nova = homeUnits(HomeFrame(640f, 436f, false, insetStart = 38f, insetEnd = 38f))
        assertEquals(2 * nova.span(2) + nova.gap, nova.span(gamesGridTileUnits(GridArt.LANDSCAPE)), 0.01f)
        assertEquals(nova.span(2), nova.span(gamesGridTileUnits(GridArt.SQUARE)), 0.01f)
    }

    @Test fun landscapeGridRescalesToFillWidthWithAtLeastTwoColumns() {
        fun home(w: Float, h: Float, portrait: Boolean, inset: Float? = null) =
            homeUnits(HomeFrame(w, h, portrait, insetStart = inset, insetEnd = inset))
        // Narrow screens (portrait phones, Pocket) rescale to at least 2 landscape columns across the same width.
        for (u in listOf(home(411f, 780f, true), home(393f, 700f, true), home(480f, 316f, false, 30f))) {
            assertEquals(1, gamesGridColumns(u.cols, GridArt.LANDSCAPE))
            val g = gamesGridUnits(u, GridArt.LANDSCAPE)
            assertEquals(2, gamesGridColumns(g.cols, GridArt.LANDSCAPE))
            assertEquals(u.span(u.cols), g.span(g.cols), 0.01f)
            assertEquals(u.gap, g.gap)
            val tileW = g.span(gamesGridTileUnits(GridArt.LANDSCAPE))
            assertEquals(2 * g.span(2) + g.gap, tileW, 0.01f)
            assertTrue(tileW < u.span(4))
            assertEquals(u, gamesGridUnits(u, GridArt.SQUARE))
        }
        // Landscape phone (10 units) rescales to 3 whole landscape tiles ending flush on the grid edge.
        val phone = home(844f, 346f, false, 38f)
        val phoneLand = gamesGridUnits(phone, GridArt.LANDSCAPE)
        assertEquals(5 to 3, gamesGridColumns(phone.cols, GridArt.SQUARE) to gamesGridColumns(phoneLand.cols, GridArt.LANDSCAPE))
        assertEquals(phone.span(phone.cols), phoneLand.span(phoneLand.cols), 0.01f)
        assertEquals(phone.gap, phoneLand.gap)
        // Nova (8 units) and tablet (12 units) divide cleanly into 4-unit tiles and keep Home's units unchanged.
        for ((w, h, expectedCols) in listOf(Triple(640f, 436f, 4 to 2), Triple(1316f, 779f, 6 to 3))) {
            val u = home(w, h, false, 38f)
            assertEquals(u, gamesGridUnits(u, GridArt.LANDSCAPE))
            assertEquals(expectedCols, gamesGridColumns(u.cols, GridArt.SQUARE) to gamesGridColumns(u.cols, GridArt.LANDSCAPE))
        }
    }

    @Test fun a_row_under_the_bottom_fade_is_not_counted() {
        assertEquals(2, toolsRowsFit(223f, TOOLS_TAB_TILE))
        assertEquals(4, toolsColumns(8, maxColumns = 5, rowsFit = toolsRowsFit(223f, TOOLS_TAB_TILE)))
        assertEquals(3, toolsRowsFit(223f + HOME_FADE + HOME_RING_OUT, TOOLS_TAB_TILE))
    }
}
