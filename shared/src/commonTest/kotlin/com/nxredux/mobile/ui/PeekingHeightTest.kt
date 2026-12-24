package com.nxredux.mobile.ui

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class PeekingHeightTest {
    // Whole rows only would end a scrolling list in a gap, with nothing to say it goes on.
    @Test fun a_scrolling_list_ends_half_way_down_a_row() {
        assertEquals(260.dp, peekingHeight(280.dp, 40.dp))
        assertEquals(260.dp, peekingHeight(299.dp, 40.dp))
        assertEquals(300.dp, peekingHeight(300.dp, 40.dp))
        assertEquals(60.dp, peekingHeight(80.dp, 40.dp))
    }
}
