package com.nxredux.mobile.ui

import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import kotlin.test.Test
import kotlin.test.assertEquals

class TopIconsRoomTest {
    // Recent / Search as icons at the top: the page keeps their row clear, so no row sits under them; none without them.
    @Test fun a_page_keeps_the_top_clear_where_the_icons_sit() {
        assertEquals(MENU_TAB_ROW_HEIGHT, mainMenuIconsRoom(topIcons = true))
        assertEquals(0.dp, mainMenuIconsRoom(topIcons = false))
    }
}
