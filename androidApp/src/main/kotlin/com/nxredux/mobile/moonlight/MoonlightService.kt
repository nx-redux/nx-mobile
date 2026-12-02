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
    /** The menu's live activity: a stream started from it joins its task, which is what lets the two share a window. */
    @Volatile var menuActivity: java.lang.ref.WeakReference<android.app.Activity>? = null

    fun get(context: Context): MoonlightController =
        instance ?: synchronized(this) {
            instance ?: AndroidMoonlight(context.applicationContext, CoroutineScope(SupervisorJob() + Dispatchers.Default), pad(context), sinkInput, panelPrefs(context)).also { instance = it }
        }

    /** The one input into whichever stream is connected: the stream's panel and the menu's Controls page both use it. */
    internal val sinkInput by lazy { SinkInput() }
    /** The app's on-screen pad as the PC's controller: the menu's pad under a stream and the pad round a stream held sideways. */
    internal val gamepad by lazy { StreamGamepad(sinkInput) }
    @Volatile private var prefs: AndroidStreamPanelPrefs? = null

    internal fun panelPrefs(context: Context): AndroidStreamPanelPrefs =
        prefs ?: synchronized(this) { prefs ?: AndroidStreamPanelPrefs(context.applicationContext).also { prefs = it } }

    private fun pad(context: Context): AndroidPadButtons =
        pad ?: synchronized(this) { pad ?: AndroidPadButtons(context.applicationContext).also { pad = it } }

    /** Makes every Moonlight stream (its Game activity) get the app's bottom screen; at process start, before any can open. */
    fun installStreamHost(context: Context) {
        StreamBridge.install(StreamHost(context.applicationContext, pad(context), sinkInput, panelPrefs(context)).also { streamHost = it })
    }

    private var streamHost: StreamHost? = null

    /**
     * A row of the stream's menu chosen in the stream's window (the NX menu under it, Disconnect, Quit session): the menu's
     * Moonlight pages do it. Set by the menu's activity.
     */
    @Volatile var streamAction: ((com.nxredux.mobile.moonlight.StreamMenuAction) -> Unit)? = null

    /** The NX menu is up under the stream: the stream's controls again. Set by the menu's activity. */
    @Volatile var backToStream: (() -> Unit)? = null

    /** Ends the stream on this device (its window closes; the PC's session stays). */
    fun disconnect() { streamHost?.finishAll() }
}
