package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.OptionTextSize
import com.nxredux.mobile.ui.nx.HOME_LIST_GAP_ROWS
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.NX_HINT_BAR_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.homeListViewport
import com.nxredux.mobile.ui.nx.nxTextScale
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

// A console's game list (a collection's, search results, Hidden) on the Games tab's List grid: the same first row under the
// info header and the same last row over the bottom row, its hint bar row standing where the Games tab's tab row does.
class GameListGridTest {
    private fun frame(size: OptionTextSize, portrait: Boolean, fontScale: Float) =
        HomeFrame(0f, 0f, portrait, textScale = fontScale, stripScale = nxTextScale(size.ofListLabel))

    private class Rows(val firstTopPx: Int, val visible: Int)

    private fun px(dp: Float, density: Float) = (dp * density).roundToInt()

    /** A List's rows in a page [pagePx] tall over a bottom row taking [bottomPx], [density] px a dp. */
    private fun rows(f: HomeFrame, pagePx: Int, density: Float, pitch: Float, bottomPx: Int): Rows {
        val headerPx = px(gameListHeaderHeight(f, next = true), density)
        val pitchPx = px(pitch, density)
        val startPx = px(pitch * HOME_LIST_GAP_ROWS, density)
        val visible = homeListViewport(pagePx - headerPx - bottomPx - startPx, 1000 * pitchPx, pitchPx) / pitchPx
        return Rows(headerPx + startPx, visible)
    }

    // The Games tab: the main menu's bottom row, the tab row, in the room [MenuBottomRow] gives it.
    private fun gamesTab(f: HomeFrame, pagePx: Int, density: Float, pitch: Float) =
        rows(f, pagePx, density, pitch, bottomRowRoomPx(px(MENU_TAB_ROW_HEIGHT.value, density), px(MENU_BOTTOM_ROW_ROOM.value, density)))

    // A console's game list: its hint bar row in the room the screen gives the scaffold ([gameListBarRoom]); the bar is the
    // tab row's height ([com.nxredux.mobile.ui.nx.LocalNxHintBarHeight]), touch only's info row a glyph's.
    private fun consoleList(f: HomeFrame, pagePx: Int, density: Float, pitch: Float, touch: Boolean): Rows {
        val rowDp = if (touch) NX_HINT_BAR_ROW_HEIGHT else MENU_TAB_ROW_HEIGHT
        val room = gameListBarRoom(tabbed = false)
        return rows(f, pagePx, density, pitch, bottomRowRoomPx(px(rowDp.value, density), room?.let { px(it.value, density) }))
    }

    @Test fun a_console_list_shows_the_games_tabs_rows() {
        for (size in OptionTextSize.entries) for (portrait in listOf(false, true)) for (font in listOf(0.85f, 1f, 1.3f))
            for (density in listOf(2f, 2.625f, 3f)) for (pageDp in 300..1000 step 7) for (touch in listOf(false, true)) {
                val f = frame(size, portrait, font)
                val pitch = 36f * nxTextScale(size.ofListLabel)
                val pagePx = (pageDp * density).roundToInt()
                val games = gamesTab(f, pagePx, density, pitch)
                val console = consoleList(f, pagePx, density, pitch, touch)
                val case = "$size portrait=$portrait font=$font density=$density page=$pageDp touch=$touch"
                assertEquals(games.firstTopPx, console.firstTopPx, case)
                assertEquals(games.visible, console.visible, case)
            }
    }

    // The Nova, 1280×960 px at 2 px a dp, Large text: rows 72 px apart, the first under the header at 158 px, ten of them.
    @Test fun on_the_nova_a_console_list_shows_ten_rows() {
        val f = frame(OptionTextSize.LARGE, portrait = false, fontScale = 1f)
        for (touch in listOf(false, true)) {
            val console = consoleList(f, 960, 2f, 36f, touch)
            assertEquals(158, console.firstTopPx, "touch=$touch")
            assertEquals(10, console.visible, "touch=$touch")
            assertEquals(gamesTab(f, 960, 2f, 36f).visible, console.visible, "touch=$touch")
        }
    }

    // The Games tab's own bottom row takes the main menu's room already: its kept bar row keeps its own height.
    @Test fun the_games_tab_keeps_its_bar_rows_own_height() {
        assertEquals(null, gameListBarRoom(tabbed = true))
        assertEquals(30, bottomRowRoomPx(30, null))
    }
}
