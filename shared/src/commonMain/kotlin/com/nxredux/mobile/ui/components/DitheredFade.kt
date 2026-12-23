package com.nxredux.mobile.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * A vertical gradient over the full width from [top], [height] px tall, through [stops] (0 to 1, a colour each), with
 * [blendMode] (SrcOver, or DstIn for a mask), as a draw to keep and call: built once per size (`drawWithCache`), since
 * it sits over scrolling content and so draws on every frame of a scroll. Dithered: a fade over a dark picture spans
 * only a few of the screen's shades, which a plain gradient shows as bands.
 */
internal expect fun ditheredVerticalGradient(stops: List<Pair<Float, Color>>, top: Float, height: Float, blendMode: BlendMode = BlendMode.SrcOver): DrawScope.() -> Unit

/**
 * A mask over [rect] (DstIn), as a draw to keep and call: [stops] (0 to 1) along the height ([vertical]) or the width
 * from [from] to [to] px, the end stops held past them, so a rect that runs on past the gradient (an edge's margin) is
 * erased or kept whole there. Dithered, as [ditheredVerticalGradient].
 */
internal expect fun ditheredEdgeMask(stops: List<Pair<Float, Color>>, vertical: Boolean, from: Float, to: Float, rect: Rect): DrawScope.() -> Unit

/**
 * [color] fading from [from] alpha to [to] alpha along a smoothstep curve: flat at both ends, so the fade meets the
 * clear content and the solid ground with no visible edge.
 */
internal fun smoothFadeStops(color: Color, from: Float, to: Float): List<Pair<Float, Color>> = (0..SMOOTH_STEPS).map { i ->
    val t = i.toFloat() / SMOOTH_STEPS
    val s = t * t * (3f - 2f * t)
    t to color.copy(alpha = from + (to - from) * s)   // role: a fade gradient's stops
}

private const val SMOOTH_STEPS = 16
