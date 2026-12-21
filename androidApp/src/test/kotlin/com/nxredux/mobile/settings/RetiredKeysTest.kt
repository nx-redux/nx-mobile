package com.nxredux.mobile.settings

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.concurrent.Executor

class RetiredKeysTest {
    private var writes = 0

    /** An in-memory file behind the provider-backed wrapper, whose owner counts the writes sent to it. */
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
        return ProviderPreferences("p", { _, _, _ -> writes++; mapOf(PrefsProvider.RESULT_OK to true) }, local, Executor { it.run() })
    }

    @Test fun nothingIsWrittenWhenNoRetiredKeyIsStored() {
        val p = prefs("accent" to "blue")
        repeat(3) { AndroidAppSettings.dropRetiredKeys(p) }
        assertEquals(0, writes)
    }

    @Test fun aStoredRetiredKeyIsRemovedOnce() {
        val p = prefs("option_text_size" to "LARGE", "accent" to "blue")
        repeat(3) { AndroidAppSettings.dropRetiredKeys(p) }
        assertFalse(p.contains("option_text_size"))
        assertEquals("blue", p.getString("accent", null))
        assertEquals(1, writes)
    }
}
