package com.nxredux.mobile.ui

import kotlin.test.Test
import kotlin.test.assertEquals

// The bottom rows under a List: the main menu's ([mainMenuListBottomRows]) and a game list's kept bar row ([gameListBarRoom]).
// Where every List's rows land is [ListRowsAlignTest]'s.
class GameListGridTest {
    // Half a row off the bottom edge only while the tab row is hidden, for Home's List and the other tabs' alike.
    @Test fun lists_keep_room_under_their_last_row_only_with_the_tab_row_hidden() {
        assertEquals(0f, mainMenuListBottomRows(tabRow = true))
        assertEquals(0.5f, mainMenuListBottomRows(tabRow = false))
    }

    // The Games tab's own bottom row takes the main menu's room already: its kept bar row keeps its own height.
    @Test fun the_games_tab_keeps_its_bar_rows_own_height() {
        assertEquals(null, gameListBarRoom(tabbed = true))
        assertEquals(30, bottomRowRoomPx(30, null))
    }
}
