package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.flow.collectLatest

internal const val NX_PRESS_SCALE = 0.97f
internal const val NX_PRESS_DOWN_MS = 120
internal const val NX_PRESS_UP_MS = 160

/**
 * A touch button's tap ([onClick]) with its pressed state: it shrinks to [NX_PRESS_SCALE] under the finger and eases
 * back on release ([NxMenuEasing]). Drawn only, so its tap target keeps its size.
 */
@Composable
internal fun Modifier.nxPress(onClick: () -> Unit): Modifier = nxPressOrHold(onClick, null)

/**
 * [nxPress] for a control that may take no tap ([onTap] null) and may take a long press ([onLongPress]); neither:
 * [this] as it is.
 */
@Composable
internal fun Modifier.nxPressOrHold(onTap: (() -> Unit)?, onLongPress: (() -> Unit)?): Modifier {
    if (onTap == null && onLongPress == null) return this
    val source = remember { MutableInteractionSource() }
    val scale = remember { Animatable(1f) }
    // Read from the interactions, not as state: a press then redraws the button alone, not the row that holds it.
    LaunchedEffect(source) {
        source.interactions.collectLatest {
            if (it is PressInteraction.Press) scale.animateTo(NX_PRESS_SCALE, tween(NX_PRESS_DOWN_MS, easing = NxMenuEasing))
            else if (it is PressInteraction.Release || it is PressInteraction.Cancel) scale.animateTo(1f, tween(NX_PRESS_UP_MS, easing = NxMenuEasing))
        }
    }
    val dip = graphicsLayer { scaleX = scale.value; scaleY = scale.value }
    return if (onLongPress != null) dip.combinedClickable(source, indication = null, onLongClick = onLongPress, onClick = onTap ?: {})
    else dip.clickable(source, indication = null, onClick = onTap ?: {})
}

/**
 * A tap ([onTap]) and, when given, a long press ([onLongPress]) with no pressed look: for a row or a tile of a set one
 * is chosen from, whose moving selection is its answer to the finger.
 */
internal fun Modifier.nxPlainTap(onLongPress: (() -> Unit)? = null, onTap: () -> Unit): Modifier =
    if (onLongPress != null) combinedClickable(interactionSource = null, indication = null, onLongClick = onLongPress, onClick = onTap)
    else clickable(interactionSource = null, indication = null, onClick = onTap)

/** Taps on this surface end here, so a panel's own ground does not pass them to the scrim or the page under it. */
internal fun Modifier.swallowTaps(): Modifier = pointerInput(Unit) { detectTapGestures { } }

/** Every touch on this surface ends here, whatever the gesture: a cover over a layer that must not be touched now. */
internal fun Modifier.inert(): Modifier = pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
