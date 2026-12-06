package com.nxredux.mobile.ui

import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MainMenuTopRowTest {
    @Test fun theWordsEndShortOfTheIcons() {
        assertEquals(38.dp, menuTopWordsEnd(0, 38.dp))
        assertEquals(38.dp - TOP_ICON_INSET + 44.dp * 3 + 12.dp, menuTopWordsEnd(3, 38.dp))
    }

    @Test fun theWordsSitOnTheIconsLine() {
        assertEquals(16.dp, MENU_TOP_WORDS_TOP)
        assertEquals(MENU_TAB_ROW_HEIGHT, MENU_TOP_ROW_ROOM)
        assertEquals(16.dp, MENU_TOP_ROW_COVER)   // the words reach 16 dp into the body pushed one line down
    }

    @Test fun anUprightPhoneKeepsOnlyTheLayoutIcon() {
        assertTrue(topIconsLayoutOnly(small = false, portrait = true))
        assertTrue(topIconsLayoutOnly(small = true, portrait = false))
        assertFalse(topIconsLayoutOnly(small = false, portrait = false))
    }
}
