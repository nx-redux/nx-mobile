package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.OptionTextSize
import com.nxredux.mobile.ui.nx.HOME_LIST_GAP_ROWS
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.homeListUnderHeader
import com.nxredux.mobile.ui.nx.homeListViewport
import com.nxredux.mobile.ui.nx.homeStatsHeader
import com.nxredux.mobile.ui.nx.nxTextScale
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

// List Home's rows on the grid the Games tab's List keeps under its info header, so the page does not jump between tabs.
class HomeListGridTest {
    private fun frame(size: OptionTextSize, portrait: Boolean, fontScale: Float) =
        HomeFrame(0f, 0f, portrait, textScale = fontScale, stripScale = nxTextScale(size.ofListLabel))

    /** The first row's top, dp from the body's top: under the stats header and the room under it, then the gap. */
    private fun homeFirstRow(f: HomeFrame, lines: Int, pitch: Float): Float {
        val header = homeStatsHeader(f.copy(titleHidden = true), lines)!!
        return header.height + homeListUnderHeader(f, header) + pitch * HOME_LIST_GAP_ROWS
    }

    private fun gamesFirstRow(f: HomeFrame, pitch: Float): Float = gameListHeaderHeight(f, next = true) + pitch * HOME_LIST_GAP_ROWS

    @Test fun home_rows_start_where_the_games_tabs_do() {
        for (size in OptionTextSize.entries) for (portrait in listOf(false, true)) for (font in listOf(0.85f, 1f, 1.3f)) for (lines in 1..2) {
            val f = frame(size, portrait, font)
            val pitch = 36f * nxTextScale(size.ofListLabel)
            assertEquals(gamesFirstRow(f, pitch), homeFirstRow(f, lines, pitch), 0.001f, "$size portrait=$portrait font=$font lines=$lines")
        }
    }

    // The Nova, 1280×960 px at 2 px a dp, Large text: rows 72 px apart, the body ending on the tab row at 880 px (where
    // Consoles' eleven rows under the icons' 88 px end).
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
        assertEquals(158, homeTop)
        assertEquals(10, home)
    }

    // Half a row off the bottom edge only while the tab row is hidden, for Home's List and the other tabs' alike.
    @Test fun lists_keep_room_under_their_last_row_only_with_the_tab_row_hidden() {
        assertEquals(0f, mainMenuListBottomRows(tabRow = true))
        assertEquals(0.5f, mainMenuListBottomRows(tabRow = false))
    }
}
