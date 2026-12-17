package com.nxredux.mobile.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

/**
 * A [WidgetHost] in memory: the system knows the ids in [known], [apps] maps a provider to its launchable app (a
 * provider missing from it has none), and [add] gives [nextAdd] (bound at once, as the platform allocates it first);
 * with [deferAdd] it answers only when [finishAdd] is called. [adds], [removed] and [listeningCalls] record what was asked.
 */
class FakeWidgetHost(
    val known: MutableSet<Int> = mutableSetOf(),
    var apps: Map<String, String?> = emptyMap(),
    var providers: List<WidgetProvider> = emptyList(),
) : WidgetHost {
    var nextAdd: Int? = null
    var deferAdd = false
    private var pendingAdd: (() -> Unit)? = null
    val adds = mutableListOf<String>()
    val removed = mutableListOf<Int>()
    val listeningCalls = mutableListOf<Boolean>()
    val listening: Boolean get() = listeningCalls.lastOrNull() == true

    override suspend fun providers(): List<WidgetProvider> = providers
    override suspend fun preview(provider: String): ImageBitmap? = null
    override fun add(provider: String, onDone: (Int?) -> Unit) {
        adds += provider
        nextAdd?.let { known += it }
        val answer = { onDone(nextAdd) }
        if (deferAdd) pendingAdd = answer else answer()
    }

    /** The deferred add answers now. */
    fun finishAdd() { pendingAdd?.also { pendingAdd = null }?.invoke() }
    override fun remove(id: Int) { removed += id; known -= id }
    override fun known(id: Int): Boolean = id in known
    override fun boundIds(): List<Int> = known.toList()
    override fun appOf(provider: String): String? = apps[provider]
    override fun setListening(on: Boolean) { listeningCalls += on }
    @Composable override fun Widget(id: Int, widthDp: Float, heightDp: Float, modifier: Modifier) {}
}
