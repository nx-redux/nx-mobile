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

    // The top row stays while anything in it shows: a word (the tabs, the tab's name, a list's title), an icon the
    // device draws (touchscreen only; Recent and Search not on a small screen), or Kids Mode's lock. Settings decide,
    // never the selection, so the content never jumps as the selection moves.
    @Test fun the_top_row_drops_only_with_nothing_in_it() {
        val none = LayoutToggles.ALL.copy(tabWords = false, tabName = false, recentIcon = false, searchIcon = false, layoutIcon = false, detailsIcon = false)
        assertEquals(false, none.topRowShown(words = false, touchscreen = true, small = false, kidsLock = false))
        assertEquals(true, none.topRowShown(words = true, touchscreen = true, small = false, kidsLock = false))
        assertEquals(true, none.topRowShown(words = false, touchscreen = true, small = false, kidsLock = true))
        assertEquals(true, none.copy(detailsIcon = true).topRowShown(words = false, touchscreen = true, small = false, kidsLock = false))
        assertEquals(false, none.copy(detailsIcon = true).topRowShown(words = false, touchscreen = false, small = false, kidsLock = false))   // no icons drawn
        assertEquals(false, none.copy(recentIcon = true, searchIcon = true).topRowShown(words = false, touchscreen = true, small = true, kidsLock = false))
        assertEquals(true, none.copy(searchIcon = true).topRowShown(words = false, touchscreen = true, small = false, kidsLock = false))
        assertEquals(true, LayoutToggles.ALL.topRowShown(words = false, touchscreen = true, small = false, kidsLock = false))
    }
}
