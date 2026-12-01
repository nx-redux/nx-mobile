package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.OptionTextSize
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.ListTop
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.homeListViewport
import com.nxredux.mobile.ui.nx.launcherChromeFor
import com.nxredux.mobile.ui.nx.nxOptionsRowHeight
import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.titledListTop
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every List (Home, the Games tab, Consoles, Tools, Collections, and a console's own game list) keeps one first row,
 * one count of whole rows and one last-row bottom whatever the stats, Extra info, two screens, Home stats or Button
 * hints say: the room for a missing line stays empty. Page title Off is the one exception: a game list with no title
 * runs up into the title's room.
 */
class ListRowsAlignTest {
    private enum class Lists { HOME, CONSOLES, TOOLS, COLLECTIONS, GAMES_TAB, CONSOLE_LIST }

    /** One List as laid out: its [top], the bottom room under its body (px) and the row pitches kept over that. */
    private class Laid(val top: ListTop, val bottomPx: Int, val bottomRows: Float)

    /** A List's rows: the first row's top and the last whole row's bottom, px from the page's top, and the count. */
    private data class Rows(val first: Int, val count: Int, val last: Int)

    private fun px(dp: Float, d: Float) = (dp * d).roundToInt()

    /** As the screens build it ([MainMenuScreen], [HomeListScreen], [GameListFrame]) for the settings given. */
    private fun laid(
        list: Lists, f: HomeFrame, d: Float, pageTitle: Boolean, touch: Boolean, buttonHints: Boolean, extraInfo: Boolean,
        dual: Boolean, homeStats: Boolean,
    ): Laid {
        val chrome = launcherChromeFor(pageTitle, buttonHints, if (touch) FooterMode.BUTTONS else FooterMode.HINTS, extraInfo, homeStats = homeStats)
        val tabRowPx = px(MENU_BOTTOM_ROW_ROOM.value, d)
        return when (list) {
            Lists.HOME, Lists.CONSOLES, Lists.TOOLS, Lists.COLLECTIONS ->
                Laid(titledListTop(f), if (chrome.tabRow) tabRowPx else 0, mainMenuListBottomRows(chrome.tabRow))
            Lists.GAMES_TAB, Lists.CONSOLE_LIST -> {
                val gl = gameListChrome(chrome, dual)
                val icons = touch || gl.topIcons
                val top = gameListListTop(f, titled = gl.listTitle, iconsUp = !gl.listTitle && icons)
                val tabbed = list == Lists.GAMES_TAB
                val bottom = when {
                    tabbed && gl.tabRow -> tabRowPx
                    // The Games tab with Page title Off: its kept bar row, its own height.
                    tabbed -> bottomRowRoomPx(px(MENU_TAB_ROW_HEIGHT.value, d), gameListBarRoom(tabbed = true)?.let { px(it.value, d) })
                    // A console's list: the hint bar's row, shown or kept hidden, in the bottom row's room.
                    else -> bottomRowRoomPx(px(MENU_TAB_ROW_HEIGHT.value, d), gameListBarRoom(tabbed = false)?.let { px(it.value, d) })
                }
                Laid(top, bottom, 0f)
            }
        }
    }

    /** [l]'s rows on a page [pagePx] tall, rows [pitch] dp apart, as [com.nxredux.mobile.ui.nx.MainListBody] places them. */
    private fun rows(l: Laid, pagePx: Int, pitch: Float, d: Float): Rows {
        val pitchPx = px(pitch, d)
        val room = px(l.top.room, d)
        val start = px(l.top.top + pitch * l.top.gapRows, d)
        val band = pagePx - room - l.bottomPx - px(l.top.top + pitch * l.top.gapRows + pitch * l.bottomRows, d)
        val count = homeListViewport(band, 1000 * pitchPx, pitchPx) / pitchPx
        return Rows(room + start, count, room + start + count * pitchPx)
    }

    private fun frame(size: OptionTextSize, portrait: Boolean, font: Float) =
        HomeFrame(0f, 0f, portrait, textScale = font, stripScale = nxTextScale(size.ofListLabel))

    private val flags = listOf(false, true)

    @Test fun every_list_keeps_its_rows_whatever_the_stats_and_hints() {
        for (size in OptionTextSize.entries) for (portrait in flags) for (font in listOf(0.85f, 1f, 1.3f))
            for (d in listOf(1.5f, 2f, 2.625f, 2.75f, 3f)) for (pageDp in 300..1000 step 29) {
                val f = frame(size, portrait, font)
                val pitch = nxOptionsRowHeight(36.dp, size.ofListLabel).value
                val pagePx = px(pageDp.toFloat(), d)
                var seen: Rows? = null
                for (touch in flags) for (hints in flags) for (extra in flags) for (dual in flags) for (stats in flags) for (list in Lists.entries) {
                    val r = rows(laid(list, f, d, pageTitle = true, touch, hints, extra, dual, stats), pagePx, pitch, d)
                    val case = "$size portrait=$portrait font=$font d=$d page=$pageDp touch=$touch hints=$hints extra=$extra dual=$dual stats=$stats $list"
                    seen?.let { assertEquals(it, r, case) } ?: run { seen = r }
                }
            }
    }

    // Page title Off: the main menu's tabs keep their first row; a game list with no title runs up into the title's
    // room (beside the icons, or to the top without them), so its first row is higher.
    @Test fun page_title_off_is_the_one_exception() {
        for (size in OptionTextSize.entries) for (portrait in flags) for (d in listOf(2f, 2.625f, 3f)) for (touch in flags) for (hints in flags) {
            val f = frame(size, portrait, 1f)
            val pitch = nxOptionsRowHeight(36.dp, size.ofListLabel).value
            val on = rows(laid(Lists.HOME, f, d, pageTitle = true, touch, hints, true, false, true), px(480f, d), pitch, d)
            val home = rows(laid(Lists.HOME, f, d, pageTitle = false, touch, hints, true, false, true), px(480f, d), pitch, d)
            assertEquals(on.first, home.first)
            for (list in listOf(Lists.GAMES_TAB, Lists.CONSOLE_LIST)) {
                val r = rows(laid(list, f, d, pageTitle = false, touch, hints, true, false, true), px(480f, d), pitch, d)
                assertTrue(r.first < on.first, "$size portrait=$portrait d=$d touch=$touch hints=$hints $list: ${r.first} vs ${on.first}")
            }
        }
    }

    // The 640×480 dp handheld at 2 px a dp, Large text: the first row at 124 px, ten whole rows, the last ending at 844 px.
    @Test fun on_the_handheld_every_list_shows_ten_rows_from_124_px() {
        val f = frame(OptionTextSize.LARGE, portrait = false, font = 1f)
        for (list in Lists.entries) for (extra in flags) for (stats in flags) for (hints in flags) {
            assertEquals(Rows(124, 10, 844), rows(laid(list, f, 2f, pageTitle = true, touch = false, hints, extra, dual = false, stats), 960, 36f, 2f), "$list")
        }
    }
}
