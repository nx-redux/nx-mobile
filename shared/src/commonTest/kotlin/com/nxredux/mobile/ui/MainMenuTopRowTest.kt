package com.nxredux.mobile.ui

import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import androidx.compose.ui.unit.DpSize
import com.nxredux.mobile.settings.MenuCategory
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

    @Test fun theWidgetsPageNamesItselfWithTheTabWordsOff() {
        val onWidgets = tabBarWords(listOf(MenuCategory.WIDGETS, MenuCategory.HOME, MenuCategory.TOOLS), 0)
        val alone = pageWords(onWidgets, "WIDGETS", 0, tabWords = false)
        assertEquals(listOf("WIDGETS") to 0, topRowWords(alone.labels, alone.selected, tabWords = false, tabName = true))
        assertEquals(emptyList<String>() to 0, topRowWords(alone.labels, alone.selected, tabWords = false, tabName = false))
        assertEquals(0, alone.tabOf(0))   // its word is its own tab
        // The tab words on: the other pages' words, none lit.
        val all = pageWords(onWidgets, "WIDGETS", 0, tabWords = true)
        assertEquals(listOf("HOME", "TOOLS") to -1, topRowWords(all.labels, all.selected, tabWords = true, tabName = true))
    }
}
