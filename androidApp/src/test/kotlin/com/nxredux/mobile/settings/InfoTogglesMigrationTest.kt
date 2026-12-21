package com.nxredux.mobile.settings

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InfoTogglesMigrationTest {
    private fun SharedPreferences.hidden() = getStringSet("info_hidden", null)

    @Test fun extraInfoOffBecomesEveryToggleHiddenOnce() {
        val p = memoryPrefs("menu_extra_info" to false)
        AndroidAppSettings.moveExtraInfoToInfoToggles(p)
        assertEquals(InfoToggles.hiddenAfterExtraInfo(false).map { it.stored }.toSet(), p.hidden())
        // A toggle shown again after the move survives a second run.
        val shownAgain = p.hidden()!! - InfoKey(InfoPage.HOME, InfoElement.DETAILS).stored
        p.edit().putStringSet("info_hidden", shownAgain.toMutableSet()).apply()
        AndroidAppSettings.moveExtraInfoToInfoToggles(p)
        assertEquals(shownAgain, p.hidden())
    }

    @Test fun gameInfoOnDetailsHidesTheAchievements() {
        val p = memoryPrefs("menu_info_achievements" to false)
        AndroidAppSettings.moveExtraInfoToInfoToggles(p)
        assertEquals(InfoToggles.hiddenAfterExtraInfo(true, achievements = false).map { it.stored }.toSet(), p.hidden())
    }

    @Test fun pageTitleOffBecomesEveryPageTitleHiddenOnce() {
        val p = memoryPrefs("menu_page_title" to false)
        AndroidAppSettings.moveExtraInfoToInfoToggles(p)
        assertEquals(InfoToggles.titleHiddenAfterPageTitle(false).map { it.stored }.toSet(), p.getStringSet("title_hidden", null))
        assertEquals(false, p.getBoolean("menu_tab_name", true))   // a list's title follows Tab name now
        p.edit().putStringSet("title_hidden", mutableSetOf()).putBoolean("menu_tab_name", true).apply()
        AndroidAppSettings.moveExtraInfoToInfoToggles(p)
        assertEquals(emptySet<String>(), p.getStringSet("title_hidden", null))
        assertEquals(true, p.getBoolean("menu_tab_name", false))
    }

    @Test fun unsetOrOnExtraInfoLeavesEverythingShownAndMarksTheMoveDone() {
        for (p in listOf(memoryPrefs(), memoryPrefs("menu_extra_info" to true))) {
            AndroidAppSettings.moveExtraInfoToInfoToggles(p)
            assertTrue(p.contains("info_hidden"))
            assertEquals(emptySet<String>(), p.hidden())
            assertEquals(InfoToggles.DEFAULT_TITLE_HIDDEN.map { it.stored }.toSet(), p.getStringSet("title_hidden", null))
        }
    }
}
