package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.OptionTextSize
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.homeListViewport
import com.nxredux.mobile.ui.nx.homeStatsHeader
import com.nxredux.mobile.ui.nx.nxOptionsRowHeight
import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.titledListTop
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The layout every List is built from (Home, the Games tab, Consoles, Tools, Collections, a console's own game list):
 * the title's room above ([titledListTop]) and the bottom row's room ([MENU_BOTTOM_ROW_ROOM]: the tab row's, or a game
 * list's bar row's) below, each laid out in whole px. Pins where its rows land.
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

    // Whole rows, none left out that would fit over the bottom row's room.
    @Test fun the_rows_rest_whole_over_the_bottom_room() {
        for (size in OptionTextSize.entries) for (portrait in listOf(false, true)) for (font in listOf(0.85f, 1f, 1.3f))
            for (d in listOf(1.5f, 2f, 2.625f, 2.75f, 3f)) for (pageDp in 300..1000 step 29) {
                val f = frame(size, portrait, font)
                val pitch = nxOptionsRowHeight(36.dp, size.ofListLabel).value
                val pagePx = px(pageDp.toFloat(), d)
                val case = "$size portrait=$portrait font=$font d=$d page=$pageDp"
                val shown = rows(f, pagePx, pitch, d)
                assertTrue(pagePx - px(MENU_BOTTOM_ROW_ROOM.value, d) - shown.last < px(pitch, d), case)
            }
    }

    // The 640×480 dp handheld at 2 px a dp, Large text: the first row at 124 px, ten whole rows, the last ending at 844 px.
    @Test fun on_the_handheld_every_list_shows_ten_rows_from_124_px() {
        val f = frame(OptionTextSize.LARGE, portrait = false, font = 1f)
        assertEquals(Rows(124, 10, 844), rows(f, 960, 36f, 2f))
    }

    // Home's stats header (two lines, the most it draws) fits inside the title's room, so Home's rows never sit lower
    // than the others'; the game list header fills it exactly.
    @Test fun the_headers_fit_the_titles_room() {
        for (size in OptionTextSize.entries) for (portrait in listOf(false, true)) for (font in listOf(0.85f, 1f, 1.3f, 2f)) {
            val f = frame(size, portrait, font)
            val case = "$size portrait=$portrait font=$font"
            assertEquals(gameListHeaderHeight(f), titledListTop(f).room, case)
            assertTrue(homeStatsHeader(f.copy(titleHidden = true), 2)!!.height <= titledListTop(f).room, case)
        }
    }
}
