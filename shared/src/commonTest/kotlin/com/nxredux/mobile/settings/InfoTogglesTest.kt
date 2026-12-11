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
}
