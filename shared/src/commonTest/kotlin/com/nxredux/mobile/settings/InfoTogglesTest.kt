package com.nxredux.mobile.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InfoTogglesTest {
    private val allKeys = InfoPage.entries.flatMap { p -> p.elements.map { InfoKey(p, it) } }

    @Test fun extra_info_shown_hides_nothing() =
        assertEquals(emptySet(), InfoToggles.hiddenAfterExtraInfo(true))

    @Test fun extra_info_hidden_hides_every_toggle() {
        val hidden = InfoToggles.hiddenAfterExtraInfo(false)
        assertEquals(11, hidden.size)
        assertEquals(allKeys.toSet(), hidden)
        assertTrue(InfoKey(InfoPage.SWITCHER, InfoElement.PLAY_TIME) in hidden)
    }

    @Test fun each_page_lists_its_own_elements() {
        assertEquals(listOf(InfoElement.DETAILS, InfoElement.DESCRIPTION, InfoElement.ACHIEVEMENTS, InfoElement.PLAY_TIME), InfoPage.HOME.elements)
        assertEquals(InfoPage.HOME.elements, InfoPage.GAMES.elements)
        assertEquals(listOf(InfoElement.DETAILS, InfoElement.ACHIEVEMENTS, InfoElement.PLAY_TIME), InfoPage.SWITCHER.elements)
        assertEquals(listOf("Details", "Description", "Achievements", "Play time"), InfoElement.entries.map { it.label })
    }

    @Test fun keys_round_trip_and_unknown_is_null() {
        allKeys.forEach { assertEquals(it, InfoKey.fromStored(it.stored)) }
        assertEquals("HOME.DETAILS", InfoKey(InfoPage.HOME, InfoElement.DETAILS).stored)
        assertNull(InfoKey.fromStored("HOME.NOPE"))
        assertNull(InfoKey.fromStored("SWITCHER.DESCRIPTION"))   // not one of the Switcher's
        assertNull(InfoKey.fromStored("garbage"))
    }

    @Test fun page_title_keys_round_trip_and_page_title_off_hides_them_all() {
        val all = TitlePage.entries.flatMap { p -> TitleElement.entries.map { TitleKey(p, it) } }
        assertEquals(8, all.size)
        all.forEach { assertEquals(it, TitleKey.fromStored(it.stored)) }
        assertEquals("TOOLS.COUNT", TitleKey(TitlePage.TOOLS, TitleElement.COUNT).stored)
        assertNull(TitleKey.fromStored("HOME.NAME"))
        assertEquals(listOf("Name", "Count"), TitleElement.entries.map { it.label })
        assertEquals(emptySet(), InfoToggles.titleHiddenAfterPageTitle(true))
        assertEquals(all.toSet(), InfoToggles.titleHiddenAfterPageTitle(false))
        val s = FakeAppSettings()
        assertTrue(s.titleHidden.isEmpty() && s.menuRecentIcon && s.menuSearchIcon)
        s.setTitleShown(TitleKey(TitlePage.TOOLS, TitleElement.NAME), false)
        assertFalse(s.titleShown(TitleKey(TitlePage.TOOLS, TitleElement.NAME)))
        assertTrue(s.titleShown(TitleKey(TitlePage.CONSOLES, TitleElement.NAME)))
    }

    @Test fun fake_defaults_and_one_toggle_flips_alone() {
        val s = FakeAppSettings()
        assertTrue(s.infoHidden.isEmpty())
        assertTrue(s.menuTabWords)
        val home = InfoKey(InfoPage.HOME, InfoElement.DESCRIPTION)
        s.setInfoShown(home, false)
        assertFalse(s.infoShown(home))
        assertTrue(s.infoShown(InfoKey(InfoPage.GAMES, InfoElement.DESCRIPTION)))
        s.setInfoShown(home, true)
        assertTrue(s.infoShown(home))
    }

    // Every game list takes the Games page's Page title; the other tabs their own; Home has none.
    @Test fun each_tab_has_its_title_page() {
        assertEquals(TitlePage.GAMES, titlePageOf(MenuCategory.GAMES))
        assertEquals(TitlePage.CONSOLES, titlePageOf(MenuCategory.CONSOLES))
        assertEquals(TitlePage.COLLECTIONS, titlePageOf(MenuCategory.COLLECTIONS))
        assertEquals(TitlePage.TOOLS, titlePageOf(MenuCategory.TOOLS))
        assertEquals(null, titlePageOf(MenuCategory.HOME))
    }
}
