package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

internal const val NX_PRESS_SCALE = 0.97f
internal const val NX_PRESS_DOWN_MS = 120
internal const val NX_PRESS_UP_MS = 160

/**
 * A touch button's tap ([onClick]) with its pressed state: it shrinks to [NX_PRESS_SCALE] under the finger and eases
 * back on release ([NxMenuEasing]). Drawn only, so its tap target keeps its size.
 */
@Composable
internal fun Modifier.nxPress(onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed) {
        scale.animateTo(if (pressed) NX_PRESS_SCALE else 1f, tween(if (pressed) NX_PRESS_DOWN_MS else NX_PRESS_UP_MS, easing = NxMenuEasing))
    }
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .clickable(source, indication = null, onClick = onClick)
}
