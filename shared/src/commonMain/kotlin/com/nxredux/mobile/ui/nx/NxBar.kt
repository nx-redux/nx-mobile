package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The thickness of a bar that is only read (a job's progress, a game's achievements). */
internal val NX_BAR = 4.dp

/** How wide a bar's fill is for [share] of [width], both ends round at [height]: never under a dot, so a little still shows. */
internal fun nxBarFill(share: Float, width: Float, height: Float): Float {
    val fill = width * share.coerceIn(0f, 1f)
    return if (fill > 0f) maxOf(fill, height) else 0f
}

/**
 * The app's one bar: how much of a whole is done or in use, filled from the left in the ink over [NxColors.barTrack],
 * both with round ends. Never in the accent, which is the selection's alone. [share] (0 to 1) is read while drawing,
 * so a value that glides or follows a finger recomposes nothing; how it moves is the site's. [height]: only a bar that
 * is also touched is thicker than [NX_BAR].
 */
@Composable
internal fun NxBar(share: () -> Float, modifier: Modifier = Modifier, height: Dp = NX_BAR) {
    val colors = LocalNxColors.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(colors.barTrack, cornerRadius = round)
        val fill = nxBarFill(share(), size.width, size.height)
        if (fill > 0f) drawRoundRect(colors.listText, size = Size(fill, size.height), cornerRadius = round)
    }
}
