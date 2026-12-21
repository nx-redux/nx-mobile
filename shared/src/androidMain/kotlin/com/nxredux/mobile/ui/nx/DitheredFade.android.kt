package com.nxredux.mobile.ui.nx

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

internal actual fun ditheredVerticalGradient(stops: List<Pair<Float, Color>>, top: Float, height: Float, blendMode: BlendMode): DrawScope.() -> Unit {
    if (height <= 0f || stops.size < 2) return {}
    val paint = Paint().apply {
        isDither = true
        shader = LinearGradient(
            0f, top, 0f, top + height,
            IntArray(stops.size) { stops[it].second.toArgb() }, FloatArray(stops.size) { stops[it].first }, Shader.TileMode.CLAMP,
        )
        if (blendMode == BlendMode.DstIn) xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    return { drawIntoCanvas { it.nativeCanvas.drawRect(0f, top, size.width, top + height, paint) } }
}
