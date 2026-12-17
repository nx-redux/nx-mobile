package com.nxredux.mobile.ui

import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import androidx.compose.ui.unit.DpSize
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

    @Test fun aSkinsWideGlassOnAnUprightPhoneCountsAsUpright() {
        // the Fold cover held upright with the skin: the glass is wider than tall, the window is not
        assertTrue(heldUpright(pagePortrait = false, window = DpSize(475.dp, 751.dp)))
        assertTrue(heldUpright(pagePortrait = true, window = DpSize(475.dp, 751.dp)))
        assertFalse(heldUpright(pagePortrait = false, window = DpSize(914.dp, 411.dp)))
        assertFalse(heldUpright(pagePortrait = false, window = DpSize.Zero))
    }
}
