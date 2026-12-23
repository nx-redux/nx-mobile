package com.nxredux.mobile.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** The models [KeepUntilLoaded] draws, bottom first: the one last [drawn] under [model] until [model] has loaded. */
internal fun keptModels(drawn: String, model: String): List<String> = if (drawn != model) listOf(drawn, model) else listOf(model)

/**
 * [content] for [model], with the picture last drawn kept under it until [model] has loaded (or failed), so a picture
 * read again under a new version shows no blank frame between. [content] gets the model to draw and the callback for
 * its load's end. A caller that must not show one thing's picture under another's wraps this in a `key` of that thing.
 */
@Composable
internal fun KeepUntilLoaded(model: String, content: @Composable (shown: String, done: () -> Unit) -> Unit) {
    var drawn by remember { mutableStateOf(model) }
    Box(Modifier.fillMaxSize()) {
        // One keyed loop: the picture drawn keeps its own composition (and its loaded image) as it moves under the new one.
        for (m in keptModels(drawn, model)) key(m) {
            content(m) { if (m == model) drawn = model }
        }
    }
}
