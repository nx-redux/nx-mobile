package com.nxredux.mobile.moonlight

import android.content.Context
import com.limelight.StreamBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * The process's one Moonlight engine ([AndroidMoonlight]): the menu's activity can be recreated while the process lives,
 * and Moonlight's service binding, discovery and the app list it follows belong to the process, not to one of them.
 * The pad's buttons ([AndroidPadButtons]) are one too: the menu edits them and every stream's bottom screen reads them.
 */
object MoonlightService {
    @Volatile private var instance: AndroidMoonlight? = null
    @Volatile private var pad: AndroidPadButtons? = null

    fun get(context: Context): MoonlightController =
        instance ?: synchronized(this) {
            instance ?: AndroidMoonlight(context.applicationContext, CoroutineScope(SupervisorJob() + Dispatchers.Default), pad(context)).also { instance = it }
        }

    private fun pad(context: Context): AndroidPadButtons =
        pad ?: synchronized(this) { pad ?: AndroidPadButtons(context.applicationContext).also { pad = it } }

    /** Makes every Moonlight stream (its Game activity) get the app's bottom screen; at process start, before any can open. */
    fun installStreamHost(context: Context) {
        StreamBridge.install(StreamHost(context.applicationContext, pad(context)))
    }
}
