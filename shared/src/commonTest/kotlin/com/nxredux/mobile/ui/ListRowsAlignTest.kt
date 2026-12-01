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
 * Every List (Home, the Games tab, Consoles, Tools, Collections, and a console's own game list) lands its rows in one
 * place whatever Page title, the stats, Extra info, two screens, Home stats, Button hints or touch say: the title's
 * room above ([titledListTop]), empty where no title or line fills it, and the bottom row's room below, empty where
 * no tab row or hint bar fills it. The rows here go through the rooms the screens lay out, so a screen that drops one
 * moves its rows and fails.
 */
class ListRowsAlignTest {
    /** A List's rows: the first row's top and the last whole row's bottom, px from the page's top, and the count. */
    private data class Rows(val first: Int, val count: Int, val last: Int)

    private fun px(dp: Float, d: Float) = (dp * d).roundToInt()

    /** The room under a List's body, dp: the main menu's tab row ([MenuBottomRow]'s own room) and its kept room, or a game list's bar row. */
    private fun bottomRoom(mainMenu: Boolean, tabRow: Boolean): Float =
        if (mainMenu) (if (tabRow) MENU_BOTTOM_ROW_ROOM.value else 0f) + mainMenuListBottomRoom(tabRow).value
        else MENU_BOTTOM_ROW_ROOM.value

    /**
     * The rows on a page [pagePx] tall, rows [pitch] dp apart, [d] px a dp, as Compose lays the parts out: the title's
     * room, the bottom room and the gap inside the body ([com.nxredux.mobile.ui.nx.MainListBody]) each in whole px.
     */
    private fun rows(f: HomeFrame, mainMenu: Boolean, tabRow: Boolean, pagePx: Int, pitch: Float, d: Float): Rows {
        val t = titledListTop(f)
        val pitchPx = px(pitch, d)
        val room = px(t.room, d)
        val start = px(t.top + pitch * t.gapRows, d)
        val band = pagePx - room - px(bottomRoom(mainMenu, tabRow), d) - start
        val count = homeListViewport(band, 1000 * pitchPx, pitchPx) / pitchPx
        return Rows(room + start, count, room + start + count * pitchPx)
    }

    private fun frame(size: OptionTextSize, portrait: Boolean, font: Float) =
        HomeFrame(0f, 0f, portrait, textScale = font, stripScale = nxTextScale(size.ofListLabel))

    // The main menu's List keeps the tab row's room empty while the row is hidden (Page title Off), none over the row.
    @Test fun the_main_menus_list_keeps_the_tab_rows_room() {
        assertEquals(0.dp, mainMenuListBottomRoom(tabRow = true))
        assertEquals(MENU_BOTTOM_ROW_ROOM, mainMenuListBottomRoom(tabRow = false))
    }

    // The main menu's Lists with the tab row shown or hidden and a game list: the same rows, whole, none cut at the bottom.
    @Test fun every_list_lands_its_rows_in_one_place() {
        for (size in OptionTextSize.entries) for (portrait in listOf(false, true)) for (font in listOf(0.85f, 1f, 1.3f))
            for (d in listOf(1.5f, 2f, 2.625f, 2.75f, 3f)) for (pageDp in 300..1000 step 29) {
                val f = frame(size, portrait, font)
                val pitch = nxOptionsRowHeight(36.dp, size.ofListLabel).value
                val pagePx = px(pageDp.toFloat(), d)
                val case = "$size portrait=$portrait font=$font d=$d page=$pageDp"
                val shown = rows(f, mainMenu = true, tabRow = true, pagePx, pitch, d)
                assertEquals(shown, rows(f, mainMenu = true, tabRow = false, pagePx, pitch, d), "$case tab row hidden")
                assertEquals(shown, rows(f, mainMenu = false, tabRow = false, pagePx, pitch, d), "$case game list")
                // Whole rows down to the bottom room: none left out that would fit.
                assertTrue(pagePx - px(MENU_BOTTOM_ROW_ROOM.value, d) - shown.last < px(pitch, d), case)
            }
    }

    // The 640×480 dp handheld at 2 px a dp, Large text: the first row at 124 px, ten whole rows, the last ending at 844 px.
    @Test fun on_the_handheld_every_list_shows_ten_rows_from_124_px() {
        val f = frame(OptionTextSize.LARGE, portrait = false, font = 1f)
        for (mainMenu in listOf(true, false)) for (tabRow in listOf(true, false))
            assertEquals(Rows(124, 10, 844), rows(f, mainMenu, tabRow, 960, 36f, 2f), "mainMenu=$mainMenu tabRow=$tabRow")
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
