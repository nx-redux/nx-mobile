package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.OptionTextSize
import com.nxredux.mobile.ui.nx.HOME_LIST_GAP_ROWS
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.homeListUnderHeader
import com.nxredux.mobile.ui.nx.homeListViewport
import com.nxredux.mobile.ui.nx.mainMenuListTop
import com.nxredux.mobile.ui.nx.homeStatsHeader
import com.nxredux.mobile.ui.nx.nxTextScale
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

// Every main menu List tab's rows (Home, Consoles, Tools, Collections) on the grid the Games tab's List keeps under its
// info header, so the rows stay put as L1 / R1 step between tabs.
class HomeListGridTest {
    private fun frame(size: OptionTextSize, portrait: Boolean, fontScale: Float) =
        HomeFrame(0f, 0f, portrait, textScale = fontScale, stripScale = nxTextScale(size.ofListLabel))

    /** The first row's top, dp from the body's top: under the stats header and the room under it, then the gap. */
    private fun homeFirstRow(f: HomeFrame, lines: Int, pitch: Float): Float {
        val header = homeStatsHeader(f.copy(titleHidden = true), lines)!!
        return header.height + homeListUnderHeader(f, header) + pitch * HOME_LIST_GAP_ROWS
    }

    private fun gamesFirstRow(f: HomeFrame, pitch: Float): Float = gameListHeaderHeight(f) + pitch * HOME_LIST_GAP_ROWS

    /** Consoles', Tools' and Collections' first row, as MainMenuScreen lays their List out. */
    private fun tabFirstRow(f: HomeFrame, pitch: Float): Float = mainMenuListTop(f) + pitch * HOME_LIST_GAP_ROWS

    /** The whole rows a List shows in a body [bodyPx] tall from its first row at [topPx], the tab row shown or hidden. */
    private fun visible(bodyPx: Int, topPx: Int, pitchPx: Int, tabRow: Boolean): Int =
        homeListViewport(bodyPx - topPx - (mainMenuListBottomRows(tabRow) * pitchPx).roundToInt(), 100 * pitchPx, pitchPx) / pitchPx

    @Test fun home_rows_start_where_the_games_tabs_do() {
        for (size in OptionTextSize.entries) for (portrait in listOf(false, true)) for (font in listOf(0.85f, 1f, 1.3f)) for (lines in 1..2) {
            val f = frame(size, portrait, font)
            val pitch = 36f * nxTextScale(size.ofListLabel)
            assertEquals(gamesFirstRow(f, pitch), homeFirstRow(f, lines, pitch), 0.001f, "$size portrait=$portrait font=$font lines=$lines")
        }
    }

    // The Nova, 1280×960 px at 2 px a dp, Large text: rows 72 px apart, the body ending on the tab row at 880 px.
    @Test fun on_the_nova_home_shows_the_games_tabs_rows() {
        val f = frame(OptionTextSize.LARGE, portrait = false, fontScale = 1f)
        val density = 2f
        val pitchPx = 72
        val bodyPx = 880
        val homeTop = (homeFirstRow(f, 2, 36f) * density).roundToInt()
        val gamesTop = (gamesFirstRow(f, 36f) * density).roundToInt()
        assertEquals(gamesTop, homeTop)
        val home = homeListViewport(bodyPx - homeTop - (mainMenuListBottomRows(tabRow = true) * pitchPx).roundToInt(), 100 * pitchPx, pitchPx) / pitchPx
        val games = homeListViewport(bodyPx - gamesTop, 100 * pitchPx, pitchPx) / pitchPx
        assertEquals(games, home)
        assertEquals(124, homeTop)
        assertEquals(10, home)
    }

    // The other tabs have no stats line: their rows still start where Home's and the Games tab's do, with the tab row
    // shown or hidden (Page title on or off), at every text size, so each shows as many whole rows.
    @Test fun every_list_tab_starts_where_home_and_the_games_tab_do() {
        for (size in OptionTextSize.entries) for (portrait in listOf(false, true)) for (font in listOf(0.85f, 1f, 1.3f)) for (lines in 1..2)
            for (tabRow in listOf(true, false)) for (density in listOf(2f, 2.625f, 3f)) {
                val f = frame(size, portrait, font)
                val pitch = 36f * nxTextScale(size.ofListLabel)
                val case = "$size portrait=$portrait font=$font lines=$lines tabRow=$tabRow density=$density"
                assertEquals(homeFirstRow(f, lines, pitch), tabFirstRow(f, pitch), 0.001f, case)
                assertEquals(gamesFirstRow(f, pitch), tabFirstRow(f, pitch), 0.001f, case)
                val pitchPx = (pitch * density).roundToInt()
                for (bodyDp in 300..1000 step 13) {
                    val bodyPx = (bodyDp * density).roundToInt()
                    val home = visible(bodyPx, (homeFirstRow(f, lines, pitch) * density).roundToInt(), pitchPx, tabRow)
                    val tab = visible(bodyPx, (tabFirstRow(f, pitch) * density).roundToInt(), pitchPx, tabRow)
                    assertEquals(home, tab, "$case body=$bodyDp")
                }
            }
    }

    // The Nova, Large text, the tab row shown: Consoles' rows where Home's are, ten of them, not eleven under the icons.
    @Test fun on_the_nova_consoles_shows_homes_rows() {
        val f = frame(OptionTextSize.LARGE, portrait = false, fontScale = 1f)
        val top = (tabFirstRow(f, 36f) * 2f).roundToInt()
        assertEquals(124, top)
        assertEquals(10, visible(880, top, 72, tabRow = true))
        assertEquals(visible(880, (homeFirstRow(f, 2, 36f) * 2f).roundToInt(), 72, tabRow = true), visible(880, top, 72, tabRow = true))
    }

    // Half a row off the bottom edge only while the tab row is hidden, for Home's List and the other tabs' alike.
    @Test fun lists_keep_room_under_their_last_row_only_with_the_tab_row_hidden() {
        assertEquals(0f, mainMenuListBottomRows(tabRow = true))
        assertEquals(0.5f, mainMenuListBottomRows(tabRow = false))
    }
}
