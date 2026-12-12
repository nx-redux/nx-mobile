package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.InfoElement
import com.nxredux.mobile.settings.InfoKey
import com.nxredux.mobile.settings.InfoPage
import com.nxredux.mobile.settings.TitleElement
import com.nxredux.mobile.settings.TitleKey
import com.nxredux.mobile.settings.TitlePage
import kotlin.test.Test
import kotlin.test.assertEquals

class LayoutTogglesTest {
    @Test fun hidden_keys_turn_their_element_off_on_their_page_only() {
        val t = layoutToggles(setOf(InfoKey(InfoPage.HOME, InfoElement.DESCRIPTION)), emptySet(), tabWords = true, recentIcon = true, searchIcon = true)
        assertEquals(InfoShown.ALL.copy(description = false), t.home)
        assertEquals(InfoShown.ALL, t.games)
        assertEquals(InfoShown.ALL, t.switcher)
    }

    @Test fun title_parts_hide_per_page() {
        val t = layoutToggles(emptySet(), setOf(TitleKey(TitlePage.TOOLS, TitleElement.COUNT)), tabWords = true, recentIcon = true, searchIcon = true)
        assertEquals(TitleShown(name = true, count = false), t.title(TitlePage.TOOLS))
        assertEquals(TitleShown.ALL, t.title(TitlePage.GAMES))
    }

    @Test fun the_top_row_switches_ride_along() {
        val t = layoutToggles(emptySet(), emptySet(), tabWords = false, recentIcon = false, searchIcon = true, tabName = false)
        assertEquals(Triple(false, false, true), Triple(t.tabWords, t.recentIcon, t.searchIcon))
        assertEquals(false, t.tabName)
    }

    @Test fun toggles_show_everything_off_a_single_phone_screen() {
        val every = InfoPage.entries.flatMap { p -> p.elements.map { InfoKey(p, it) } }.toSet()
        val t = layoutToggles(every, emptySet(), tabWords = false, recentIcon = true, searchIcon = true)
        assertEquals(InfoShown.NONE, t.phone(single = true).home)
        val off = t.phone(single = false)
        assertEquals(listOf(InfoShown.ALL, InfoShown.ALL, InfoShown.ALL), listOf(off.home, off.games, off.switcher))
        assertEquals(false, off.tabWords)
    }
}
