package com.nxredux.mobile.ui

import androidx.compose.ui.unit.dp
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

    @Test fun anUprightPhoneKeepsOnlyTheLayoutIcon() {
        assertTrue(topIconsLayoutOnly(small = false, portrait = true))
        assertTrue(topIconsLayoutOnly(small = true, portrait = false))
        assertFalse(topIconsLayoutOnly(small = false, portrait = false))
    }
}
