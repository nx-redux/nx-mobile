package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.launch

internal const val NX_OVERLAY_SCRIM_MS = 150
internal const val NX_OVERLAY_PANEL_MS = 180
internal const val NX_OVERLAY_SCALE_FROM = 0.96f

/** An overlay opening this soon after another closed is the same moment to the eye (a menu handing over to its prompt). */
internal const val NX_OVERLAY_CHAIN_MS = 100L

private var overlaysLive = 0
private var overlayLeft: TimeMark? = null

/**
 * Whether an overlay opening now fades in: not over another one still showing ([live]) nor straight after one
 * closed ([sinceLeftMs], null for never), where a second fade would blink the scrim.
 */
internal fun overlayEnters(live: Int, sinceLeftMs: Long?): Boolean =
    live == 0 && (sinceLeftMs == null || sinceLeftMs > NX_OVERLAY_CHAIN_MS)

/** An overlay's enter: [scrim] and [panel] run 0 to 1 once when it first shows ([rememberOverlayEnter]). */
@Stable
internal class NxOverlayEnter(val scrim: Animatable<Float, *>, val panel: Animatable<Float, *>)

/**
 * The enter of a scrim and its panel: the scrim fades in (linear), the panel fades and grows from
 * [NX_OVERLAY_SCALE_FROM] over [panelMs] ([NxMenuEasing]). There is no exit: the callers stop composing the overlay.
 */
@Composable
internal fun rememberOverlayEnter(panelMs: Int = NX_OVERLAY_PANEL_MS): NxOverlayEnter {
    val enter = remember {
        val from = if (overlayEnters(overlaysLive, overlayLeft?.elapsedNow()?.inWholeMilliseconds)) 0f else 1f
        NxOverlayEnter(Animatable(from), Animatable(from))
    }
    DisposableEffect(Unit) {
        overlaysLive++
        onDispose { overlaysLive--; overlayLeft = TimeSource.Monotonic.markNow() }
    }
    LaunchedEffect(enter) {
        launch { enter.scrim.animateTo(1f, tween(NX_OVERLAY_SCRIM_MS, easing = LinearEasing)) }
        launch { enter.panel.animateTo(1f, tween(panelMs, easing = NxMenuEasing)) }
    }
    return enter
}

/** The scrim [color] behind an overlay, at its [enter]'s strength. */
internal fun Modifier.overlayScrim(color: Color, enter: NxOverlayEnter): Modifier =
    drawBehind { drawRect(color.copy(alpha = color.alpha * enter.scrim.value)) }   // role: the scrim, fading in

/** An overlay's panel at its [enter]: fading in and growing from [origin]. */
internal fun Modifier.overlayPanel(enter: NxOverlayEnter, origin: TransformOrigin = TransformOrigin.Center): Modifier =
    graphicsLayer {
        val p = enter.panel.value
        alpha = p
        val s = NX_OVERLAY_SCALE_FROM + (1f - NX_OVERLAY_SCALE_FROM) * p
        scaleX = s; scaleY = s
        transformOrigin = origin
    }
