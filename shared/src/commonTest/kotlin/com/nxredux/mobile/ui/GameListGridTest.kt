package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.OptionTextSize
import com.nxredux.mobile.ui.nx.HOME_LIST_GAP_ROWS
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.homeListViewport
import com.nxredux.mobile.ui.nx.nxTextScale
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

// A console's game list (a collection's, search results, Hidden) on the Games tab's List grid: the same first row under the
// info header and the same last row over the bottom row, its hint bar standing where the Games tab's tab row does.
class GameListGridTest {
    private fun frame(size: OptionTextSize, portrait: Boolean, fontScale: Float) =
        HomeFrame(0f, 0f, portrait, textScale = fontScale, stripScale = nxTextScale(size.ofListLabel))

    private class Rows(val firstTopPx: Int, val visible: Int)

    /** A List's rows in a page [pagePx] tall over a bottom row [bottomRoom] dp tall as laid out, [density] px a dp. */
    private fun rows(f: HomeFrame, pagePx: Int, density: Float, pitch: Float, bottomRoom: Float): Rows {
        val headerPx = (gameListHeaderHeight(f, next = true) * density).roundToInt()
        val pitchPx = (pitch * density).roundToInt()
        val startPx = (pitch * HOME_LIST_GAP_ROWS * density).roundToInt()
        val bodyPx = pagePx - headerPx - (bottomRoom * density).roundToInt()
        val visible = homeListViewport(bodyPx - startPx, 1000 * pitchPx, pitchPx) / pitchPx
        return Rows(headerPx + startPx, visible)
    }

    // The Games tab's bottom row is the tab row, giving its top to the page ([MenuBottomRow]).
    private fun gamesTab(f: HomeFrame, pagePx: Int, density: Float, pitch: Float) =
        rows(f, pagePx, density, pitch, MENU_TAB_ROW_HEIGHT.value - TAB_ROW_PULL.value)

    // A console's game list: its hint bar, the tab row's height ([com.nxredux.mobile.ui.nx.LocalNxHintBarHeight]).
    private fun consoleList(f: HomeFrame, pagePx: Int, density: Float, pitch: Float) =
        rows(f, pagePx, density, pitch, MENU_TAB_ROW_HEIGHT.value - gameListBarPull(tabbed = false, touch = false).value)

    @Test fun a_console_list_shows_the_games_tabs_rows() {
        for (size in OptionTextSize.entries) for (portrait in listOf(false, true)) for (font in listOf(0.85f, 1f, 1.3f))
            for (density in listOf(2f, 2.625f, 3f)) for (pageDp in 300..1000 step 7) {
                val f = frame(size, portrait, font)
                val pitch = 36f * nxTextScale(size.ofListLabel)
                val pagePx = (pageDp * density).roundToInt()
                val games = gamesTab(f, pagePx, density, pitch)
                val console = consoleList(f, pagePx, density, pitch)
                val case = "$size portrait=$portrait font=$font density=$density page=$pageDp"
                assertEquals(games.firstTopPx, console.firstTopPx, case)
                assertEquals(games.visible, console.visible, case)
            }
    }

    // The Nova, 1280×960 px at 2 px a dp, Large text: rows 72 px apart, the first under the header at 158 px, ten of them.
    @Test fun on_the_nova_a_console_list_shows_ten_rows() {
        val f = frame(OptionTextSize.LARGE, portrait = false, fontScale = 1f)
        val console = consoleList(f, 960, 2f, 36f)
        assertEquals(158, console.firstTopPx)
        assertEquals(10, console.visible)
        assertEquals(gamesTab(f, 960, 2f, 36f).visible, console.visible)
    }

    // The Games tab's own bottom row pulls already, and a touch-only bar row is a glyph's height, not the tab row's.
    @Test fun only_a_standalone_lists_hint_bar_gives_its_top() {
        assertEquals(TAB_ROW_PULL, gameListBarPull(tabbed = false, touch = false))
        assertEquals(0f, gameListBarPull(tabbed = true, touch = false).value)
        assertEquals(0f, gameListBarPull(tabbed = false, touch = true).value)
    }
}
