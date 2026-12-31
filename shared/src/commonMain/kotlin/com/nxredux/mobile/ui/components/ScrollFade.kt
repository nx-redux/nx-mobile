package com.nxredux.mobile.ui.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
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
fun Modifier.nxScrollFade(state: ScrollableState, start: Boolean = true, end: Boolean = true): Modifier =
    nxEdgeFades(vertical = true, start = { start && state.canScrollBackward }, end = { end && state.canScrollForward })

/**
 * The one edge mask, along the height ([vertical]) or the width: what this modifier wraps fades to transparent over
 * [NX_SCROLL_FADE] at its first edge while [start] says more lies before it, and at its last edge while [end] does.
 * [inset]: both fades begin that far inside the edges, nothing drawn in the margin (a screen's solid frame). [cross]:
 * the band across the other axis the fades are held to (px, from the top or the left), the rest left whole. Dithered,
 * as every fade over art: a fade over a dark picture spans only a few of the screen's shades. [room]: how far from the
 * first edge (true) or the last the fade may reach, px, read as it draws: with less than its whole length it moves out
 * past the edge, at the same length, so it never covers what must stay whole there.
 */
internal fun Modifier.nxEdgeFades(
    vertical: Boolean, start: () -> Boolean, end: () -> Boolean,
    inset: Dp = 0.dp, cross: (Density.() -> ClosedFloatingPointRange<Float>)? = null, room: ((first: Boolean) -> Float)? = null,
): Modifier = composed {
    // The masks need the content in a buffer of its own; with neither showing it draws straight, clipped as the buffer clips.
    // The draw masks only once the layer has taken the buffer: a mask drawn without one would erase what is behind the list.
    val buffered = remember { booleanArrayOf(false) }
    graphicsLayer {
        val masked = start() || end()
        buffered[0] = masked
        compositingStrategy = if (masked) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        clip = true
    }
        .drawWithCache {
            val length = if (vertical) size.height else size.width
            val (margin, fade) = nxEdgeFadeSpan(length, inset.toPx(), NX_SCROLL_FADE.toPx())
            val band = cross?.invoke(this) ?: 0f..(if (vertical) size.width else size.height)
            fun along(from: Float, to: Float) = if (vertical) Rect(band.start, from, band.endInclusive, to) else Rect(from, band.start, to, band.endInclusive)
            val first = ditheredEdgeMask(FADE_FROM_START, vertical, margin, margin + fade, along(0f, margin + fade))
            val last = ditheredEdgeMask(FADE_FROM_END, vertical, length - margin - fade, length - margin, along(length - margin - fade, length))
            fun out(first: Boolean) = if (room == null) 0f else (margin + fade - room(first)).coerceIn(0f, margin + fade)
            onDrawWithContent {
                drawContent()
                // Read before the buffer's check: a draw that reads neither is not run again when one of them changes.
                val atStart = start()
                val atEnd = end()
                if (!buffered[0]) return@onDrawWithContent
                if (atStart) out(true).let { translate(if (vertical) 0f else -it, if (vertical) -it else 0f) { first() } }
                if (atEnd) out(false).let { translate(if (vertical) 0f else it, if (vertical) it else 0f) { last() } }
            }
        }
}

/**
 * An edge fade's margin and length (px) on a side [length] long, for an [inset] and the standard [fade]: the margin at
 * most a quarter of the side, the two fades never past its middle.
 */
internal fun nxEdgeFadeSpan(length: Float, inset: Float, fade: Float): Pair<Float, Float> {
    val margin = inset.coerceIn(0f, (length / 4).coerceAtLeast(0f))
    return margin to fade.coerceIn(0f, (length / 2 - margin).coerceAtLeast(0f))
}

private val FADE_FROM_START = nxFadeRamp(edge = 0f, inner = 1f)
private val FADE_FROM_END = nxFadeRamp(edge = 1f, inner = 0f)

/**
 * Every edge fade's mask stops, from transparent at [edge] to opaque at [inner] (gradient positions, either way round):
 * one smoothstep curve ([smoothFadeStops]), flat at both ends, so a fade has no visible start or end line.
 */
internal fun nxFadeRamp(edge: Float, inner: Float): List<Pair<Float, Color>> =
    smoothFadeStops(Color.Black, 0f, 1f).map { (t, c) -> (edge + (inner - edge) * t) to c }.let { if (inner < edge) it.reversed() else it }   // role: a fade mask's stops
