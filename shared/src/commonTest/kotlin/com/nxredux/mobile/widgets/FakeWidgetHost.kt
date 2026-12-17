package com.nxredux.mobile.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

/**
 * A [WidgetHost] in memory: the system knows the ids in [known], [apps] maps a provider to its launchable app (a
 * provider missing from it has none), and [add] gives [nextAdd]. [removed] and [listeningCalls] record what was asked.
 */
class FakeWidgetHost(
    val known: MutableSet<Int> = mutableSetOf(),
    var apps: Map<String, String?> = emptyMap(),
    var providers: List<WidgetProvider> = emptyList(),
) : WidgetHost {
    var nextAdd: Int? = null
    val removed = mutableListOf<Int>()
    val listeningCalls = mutableListOf<Boolean>()
    val listening: Boolean get() = listeningCalls.lastOrNull() == true

    override suspend fun providers(): List<WidgetProvider> = providers
    override suspend fun preview(provider: String): ImageBitmap? = null
    override fun add(provider: String, onDone: (Int?) -> Unit) {
        nextAdd?.let { known += it }
        onDone(nextAdd)
    }
    override fun remove(id: Int) { removed += id; known -= id }
    override fun known(id: Int): Boolean = id in known
    override fun appOf(provider: String): String? = apps[provider]
    override fun setListening(on: Boolean) { listeningCalls += on }
    @Composable override fun Widget(id: Int, widthDp: Float, heightDp: Float, modifier: Modifier) {}
}
