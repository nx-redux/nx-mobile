package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text

/**
 * A stream's connection state in the NX look, in the screen where the picture goes (the top glass of the device, or the whole
 * window): the stage the connection is at with a spinner while it connects ([onDismiss] null), or an error ([onDismiss]: its OK).
 * It replaces Moonlight's own dialogs, which opened over the app in the system's style.
 */
@Composable
fun StreamStatus(title: String, message: String, onDismiss: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (onDismiss == null) Spinner(colors.main)
            Text(title, color = colors.listText, fontFamily = font, fontSize = 20.sp, textAlign = TextAlign.Center)
            Text(message, color = colors.hint, fontFamily = font, fontSize = 14.sp, textAlign = TextAlign.Center)
            if (onDismiss != null) {
                Box(
                    Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(50)).nxButtonRing(colors).clickable(onClick = onDismiss)
                        .padding(horizontal = 28.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("OK", color = colors.listText, fontFamily = font, fontSize = 14.sp) }
            }
        }
    }
}

@Composable
private fun Spinner(color: androidx.compose.ui.graphics.Color) {
    val turn by rememberInfiniteTransition(label = "stream-spinner").animateFloat(
        0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart), label = "turn",
    )
    Canvas(Modifier.size(36.dp)) {
        val stroke = 3.dp.toPx()
        drawArc(
            color, startAngle = turn, sweepAngle = 100f, useCenter = false, topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}
