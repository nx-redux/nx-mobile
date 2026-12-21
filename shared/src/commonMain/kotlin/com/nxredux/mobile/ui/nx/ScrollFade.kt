package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * The height of every "more this way" fade at a scroll edge: a hint that more is there, short enough never to hide a
 * row's worth of what is in view.
 */
val NX_SCROLL_FADE = 20.dp

/**
 * The app's "more this way" cue for a vertical scroll: while [state] can scroll further down, the bottom
 * [NX_SCROLL_FADE] of what this modifier wraps fades to transparent; while it can scroll back up, the top does too, so
 * a cut-off line reads as continuing. Place it after the container's background and before its `verticalScroll` (or on a lazy list), so only
 * the scrolled content fades, not the surface.
 */
fun Modifier.nxScrollFade(state: ScrollableState, start: Boolean = true, end: Boolean = true): Modifier = composed {
    // The masks need the content in a buffer of its own; with neither showing it draws straight, clipped as the buffer clips.
    // The draw masks only once the layer has taken the buffer: a mask drawn without one would erase what is behind the list.
    val buffered = remember { booleanArrayOf(false) }
    graphicsLayer {
        val masked = start && state.canScrollBackward || end && state.canScrollForward
        buffered[0] = masked
        compositingStrategy = if (masked) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        clip = true
    }
        .drawWithCache {
            val fade = NX_SCROLL_FADE.toPx().coerceAtMost(size.height / 2)
            val top = ditheredVerticalGradient(FADE_FROM_TOP, 0f, fade, BlendMode.DstIn)
            val bottom = ditheredVerticalGradient(FADE_FROM_BOTTOM, size.height - fade, fade, BlendMode.DstIn)
            onDrawWithContent {
                drawContent()
                if (!buffered[0]) return@onDrawWithContent
                if (start && state.canScrollBackward) top()
                if (end && state.canScrollForward) bottom()
            }
        }
}

private val FADE_FROM_TOP = nxFadeRamp(edge = 0f, inner = 1f)
private val FADE_FROM_BOTTOM = nxFadeRamp(edge = 1f, inner = 0f)

/**
 * Every edge fade's mask stops, from transparent at [edge] to opaque at [inner] (gradient positions, either way round):
 * one smoothstep curve ([smoothFadeStops]), flat at both ends, so a fade has no visible start or end line.
 */
internal fun nxFadeRamp(edge: Float, inner: Float): List<Pair<Float, Color>> =
    smoothFadeStops(Color.Black, 0f, 1f).map { (t, c) -> (edge + (inner - edge) * t) to c }.let { if (inner < edge) it.reversed() else it }   // role: a fade mask's stops

/** A horizontal edge fade's mask: transparent at x [edge], opaque from [inner] on (either side). */
internal fun nxFadeBrushX(edge: Float, inner: Float): Brush =
    Brush.horizontalGradient(*nxFadeRamp(0f, 1f).toTypedArray(), startX = edge, endX = inner)

/** A vertical edge fade's mask: transparent at y [edge], opaque from [inner] on (either side). */
internal fun nxFadeBrushY(edge: Float, inner: Float): Brush =
    Brush.verticalGradient(*nxFadeRamp(0f, 1f).toTypedArray(), startY = edge, endY = inner)
