package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.components.launcherTopActions
import com.nxredux.mobile.ui.layouts.LayoutToggles
import kotlin.test.Test
import kotlin.test.assertEquals

/** Layouts → Top row: the tab words and the Recent and Search icons. */
class TopRowTest {
    // Tabs hidden: the current tab's name alone stands at the start, lit; shown, every word.
    @Test fun the_tab_words_hide_but_the_current_name() {
        val labels = listOf("HOME", "GAMES", "TOOLS")
        assertEquals(listOf("GAMES") to 0, topRowWords(labels, 1, tabWords = false, tabName = true))
        assertEquals(labels to 1, topRowWords(labels, 1, tabWords = true, tabName = true))
        assertEquals(labels to 1, topRowWords(labels, 1, tabWords = true, tabName = false))   // the tabs name it already
        assertEquals(emptyList<String>() to 0, topRowWords(emptyList(), 0, tabWords = false, tabName = true))
    }

    // Tabs and Tab name both hidden: the top row holds its icons alone, its room kept.
    @Test fun the_tab_name_hides_with_the_tabs() {
        assertEquals(emptyList<String>() to 0, topRowWords(listOf("HOME", "GAMES"), 0, tabWords = false, tabName = false))
    }

    @Test fun hidden_icons_leave_the_rest_in_order() {
        fun main(t: LayoutToggles) = launcherTopActions({}, canSearch = true, onLayout = {}, toggles = t).map { it.description }
        assertEquals(listOf("Recent", "Search", "Layout"), main(LayoutToggles.ALL))
        assertEquals(listOf("Search", "Layout"), main(LayoutToggles.ALL.copy(recentIcon = false)))
        assertEquals(listOf("Recent", "Layout"), main(LayoutToggles.ALL.copy(searchIcon = false)))
    }
}
