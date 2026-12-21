package com.nxredux.mobile.settings

import android.content.SharedPreferences
import java.util.concurrent.Executor

/** This process's own copy of the file, as read at launch; read-only here (the wrapper never edits it). */
internal class LocalFile(val data: Map<String, Any?>) : SharedPreferences {
    override fun getAll(): MutableMap<String, *> = HashMap(data)
    override fun getString(key: String, defValue: String?) = data[key] as? String ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?) = (data[key] as? Set<String>)?.toMutableSet() ?: defValues
    override fun getInt(key: String, defValue: Int) = data[key] as? Int ?: defValue
    override fun getLong(key: String, defValue: Long) = data[key] as? Long ?: defValue
    override fun getFloat(key: String, defValue: Float) = data[key] as? Float ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = data[key] as? Boolean ?: defValue
    override fun contains(key: String) = data.containsKey(key)
    override fun edit(): SharedPreferences.Editor = error("the game process never writes the file itself")
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
}

/** An in-memory file: the provider-backed wrapper over [entries], with an owner that takes every write and sends applied at once. */
internal fun memoryPrefs(
    vararg entries: Pair<String, Any>,
    owner: PrefsChannel = PrefsChannel { _, _, _ -> mapOf(PrefsProvider.RESULT_OK to true) },
): SharedPreferences = ProviderPreferences("p", owner, LocalFile(entries.toMap()), Executor { it.run() })
