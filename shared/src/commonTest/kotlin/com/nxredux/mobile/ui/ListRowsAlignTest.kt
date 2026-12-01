package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.OptionTextSize
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.homeListViewport
import com.nxredux.mobile.ui.nx.homeStatsHeader
import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.titledListTop
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The layout every List is built from (Home, the Games tab, Consoles, Tools, Collections, a console's own game list):
 * the title's room above ([titledListTop]) and the bottom row's room ([MENU_BOTTOM_ROW_ROOM]: the tab row's, or a game
 * list's bar row's) below. Checks that the headers drawn in the title's room fit it, and the rows a model of that
 * layout ([rows], each part in whole px as Compose lays it out) gives on one screen.
 */
class ListRowsAlignTest {
    /** A List's rows: the first row's top and the last whole row's bottom, px from the page's top, and the count. */
    private data class Rows(val first: Int, val count: Int, val last: Int)

    private fun px(dp: Float, d: Float) = (dp * d).roundToInt()

    /**
     * The rows on a page [pagePx] tall, rows [pitch] dp apart, [d] px a dp, as Compose lays the parts out: the title's
     * room, the bottom room and the gap inside the body ([com.nxredux.mobile.ui.nx.MainListBody]) each in whole px.
     */
    private fun rows(f: HomeFrame, pagePx: Int, pitch: Float, d: Float): Rows {
        val t = titledListTop(f)
        val pitchPx = px(pitch, d)
        val room = px(t.room, d)
        val start = px(t.top + pitch * t.gapRows, d)
        val band = pagePx - room - px(MENU_BOTTOM_ROW_ROOM.value, d) - start
        val count = homeListViewport(band, 1000 * pitchPx, pitchPx) / pitchPx
        return Rows(room + start, count, room + start + count * pitchPx)
    }

    private fun frame(size: OptionTextSize, portrait: Boolean, font: Float) =
        HomeFrame(0f, 0f, portrait, textScale = font, stripScale = nxTextScale(size.ofListLabel))

    // A 640 × 480 dp screen at 2 px a dp, Large text: the first row at 124 px, ten whole rows, the last ending at 844 px.
    @Test fun a_640_by_480_screen_shows_ten_rows_from_124_px() {
        val f = frame(OptionTextSize.LARGE, portrait = false, font = 1f)
        assertEquals(Rows(124, 10, 844), rows(f, 960, 36f, 2f))
    }

    // Home's stats header (two lines, the most it draws) fits inside the title's room.
    @Test fun homes_header_fits_the_titles_room() {
        for (size in OptionTextSize.entries) for (portrait in listOf(false, true)) for (font in listOf(0.85f, 1f, 1.3f, 2f)) {
            val f = frame(size, portrait, font)
            val case = "$size portrait=$portrait font=$font"
            assertTrue(homeStatsHeader(f.copy(titleHidden = true), 2)!!.height <= titledListTop(f).room, case)
        }
    }
}
