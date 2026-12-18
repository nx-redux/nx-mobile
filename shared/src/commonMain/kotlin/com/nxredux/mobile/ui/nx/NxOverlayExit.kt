package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput

internal const val NX_OVERLAY_EXIT_MS = 120

/** True inside an overlay its host has closed, while it fades out ([NxOverlayExit]): it must hold nothing (the pad's focus) meanwhile. */
val LocalOverlayLeaving = compositionLocalOf { false }

/** What [NxOverlayExit] draws: the live [value], or with none the one [kept] from before, as leaving (second true). */
internal fun <T : Any> overlayShown(value: T?, kept: T?): Pair<T, Boolean>? =
    if (value != null) value to false else kept?.let { it to true }

/**
 * An overlay drawn while [value] is set ([content]), then kept for a short fade once it is null: the last value,
 * taking no touches, [LocalOverlayLeaving] true inside it. A new value during the fade shows at once.
 */
@Composable
fun <T : Any> NxOverlayExit(value: T?, content: @Composable (T) -> Unit) {
    var kept by remember { mutableStateOf<T?>(null) }
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(value) {
        if (value != null) { kept = value; alpha.snapTo(1f) }
        else if (kept != null) { alpha.animateTo(0f, tween(NX_OVERLAY_EXIT_MS, easing = NxMenuEasing)); kept = null }
    }
    val (shown, leaving) = overlayShown(value, kept) ?: return
    Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = if (leaving) alpha.value else 1f }) {
        CompositionLocalProvider(LocalOverlayLeaving provides leaving) { content(shown) }
        // Closed already: a tap now would answer for state that is gone.
        if (leaving) Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
    }
}
