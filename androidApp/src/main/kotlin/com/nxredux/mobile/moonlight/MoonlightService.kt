package com.nxredux.mobile.moonlight

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * The process's one Moonlight engine ([AndroidMoonlight]): the menu's activity can be recreated while the process lives,
 * and Moonlight's service binding, discovery and the app list it follows belong to the process, not to one of them.
 */
object MoonlightService {
    @Volatile private var instance: AndroidMoonlight? = null

    fun get(context: Context): MoonlightController =
        instance ?: synchronized(this) {
            instance ?: AndroidMoonlight(context.applicationContext, CoroutineScope(SupervisorJob() + Dispatchers.Default)).also { instance = it }
        }
}
