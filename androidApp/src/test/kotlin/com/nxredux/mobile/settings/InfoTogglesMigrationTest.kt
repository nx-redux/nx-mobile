package com.nxredux.mobile.settings

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

class InfoTogglesMigrationTest {
    /** An in-memory file: the provider-backed wrapper with an owner that keeps entries and writes applied at once. */
    private fun prefs(vararg entries: Pair<String, Any>): SharedPreferences {
        val local = object : SharedPreferences {
            val data = entries.toMap()
            override fun getAll(): MutableMap<String, *> = HashMap(data)
            override fun getString(key: String, defValue: String?) = data[key] as? String ?: defValue
            override fun getStringSet(key: String, defValues: MutableSet<String>?) = defValues
            override fun getInt(key: String, defValue: Int) = defValue
            override fun getLong(key: String, defValue: Long) = defValue
            override fun getFloat(key: String, defValue: Float) = defValue
            override fun getBoolean(key: String, defValue: Boolean) = data[key] as? Boolean ?: defValue
            override fun contains(key: String) = data.containsKey(key)
            override fun edit(): SharedPreferences.Editor = error("read only")
            override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
            override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
        }
        return ProviderPreferences("p", { _, _, _ -> mapOf(PrefsProvider.RESULT_OK to true) }, local, Executor { it.run() })
    }

    private fun SharedPreferences.hidden() = getStringSet("info_hidden", null)

    @Test fun extraInfoOffBecomesEveryToggleHiddenOnce() {
        val p = prefs("menu_extra_info" to false)
        AndroidAppSettings.moveExtraInfoToInfoToggles(p)
        assertEquals(InfoToggles.hiddenAfterExtraInfo(false).map { it.stored }.toSet(), p.hidden())
        // A toggle shown again after the move survives a second run.
        val shownAgain = p.hidden()!! - InfoKey(InfoPage.HOME, InfoElement.DETAILS).stored
        p.edit().putStringSet("info_hidden", shownAgain.toMutableSet()).apply()
        AndroidAppSettings.moveExtraInfoToInfoToggles(p)
        assertEquals(shownAgain, p.hidden())
    }

    @Test fun gameInfoOnDetailsHidesTheAchievements() {
        val p = prefs("menu_info_achievements" to false)
        AndroidAppSettings.moveExtraInfoToInfoToggles(p)
        assertEquals(InfoToggles.hiddenAfterExtraInfo(true, achievements = false).map { it.stored }.toSet(), p.hidden())
    }

    @Test fun pageTitleOffBecomesEveryPageTitleHiddenOnce() {
        val p = prefs("menu_page_title" to false)
        AndroidAppSettings.moveExtraInfoToInfoToggles(p)
        assertEquals(InfoToggles.titleHiddenAfterPageTitle(false).map { it.stored }.toSet(), p.getStringSet("title_hidden", null))
        assertEquals(false, p.getBoolean("menu_tab_name", true))   // a list's title follows Tab name now
        p.edit().putStringSet("title_hidden", mutableSetOf()).putBoolean("menu_tab_name", true).apply()
        AndroidAppSettings.moveExtraInfoToInfoToggles(p)
        assertEquals(emptySet<String>(), p.getStringSet("title_hidden", null))
        assertEquals(true, p.getBoolean("menu_tab_name", false))
    }

    @Test fun unsetOrOnExtraInfoLeavesEverythingShownAndMarksTheMoveDone() {
        for (p in listOf(prefs(), prefs("menu_extra_info" to true))) {
            AndroidAppSettings.moveExtraInfoToInfoToggles(p)
            assertTrue(p.contains("info_hidden"))
            assertEquals(emptySet<String>(), p.hidden())
            assertEquals(InfoToggles.DEFAULT_TITLE_HIDDEN.map { it.stored }.toSet(), p.getStringSet("title_hidden", null))
        }
    }
}
