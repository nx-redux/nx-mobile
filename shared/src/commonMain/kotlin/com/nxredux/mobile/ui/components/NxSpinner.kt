package com.nxredux.mobile.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.nxredux.mobile.ui.theme.LocalNxColors

/** The spinner's diameter as a share of the text it sits with: a little taller than the words, so it reads as their mark. */
internal const val NX_SPINNER_OF_TEXT = 1.2f

/** The arc's stroke as a share of the diameter. */
internal const val NX_SPINNER_STROKE_OF_DIAMETER = 0.1f

/** The room between the spinner and the text under it, as a share of that text. */
internal const val NX_SPINNER_GAP_OF_TEXT = 0.75f

/** The arc: three quarters of the ring, so the open quarter shows it turning. */
private const val NX_SPINNER_SWEEP = 270f

/** One turn, at a constant speed: a wait of unknown length neither starts nor arrives, so nothing eases. */
private const val NX_SPINNER_TURN_MS = 1000

/**
 * The spinner's diameter beside text of [textSize]. Through [density], so it grows with the system font size as the
 * text does.
 */
internal fun nxSpinnerDiameter(textSize: TextUnit, density: Density): Dp = with(density) { textSize.toDp() } * NX_SPINNER_OF_TEXT

/** The room between the spinner and text of [textSize] under it, through [density] as the diameter. */
internal fun nxSpinnerGap(textSize: TextUnit, density: Density): Dp = with(density) { textSize.toDp() } * NX_SPINNER_GAP_OF_TEXT

/**
 * The app's one spinner: something is awaited and how long is not known. One arc with round ends turning at a constant
 * speed, with no ring behind it, in the hint grey on every ground (the accent is the selection's alone). Its one
 * measure is the size of the text it sits with ([textSize], [nxSpinnerDiameter]); a site gives no diameter or stroke.
 *
 * A wait shows it with its words; an empty state never does.
 */
@Composable
internal fun NxSpinner(textSize: TextUnit, modifier: Modifier = Modifier) {
    val color = LocalNxColors.current.hint
    val diameter = nxSpinnerDiameter(textSize, LocalDensity.current)
    val angle = rememberInfiniteTransition().animateFloat(0f, 360f, infiniteRepeatable(tween(NX_SPINNER_TURN_MS, easing = LinearEasing)))
    // The angle is read while drawing: a turn recomposes and lays out nothing. A screen reader hears it as a wait.
    Canvas(modifier.progressSemantics().size(diameter)) {
        val stroke = size.minDimension * NX_SPINNER_STROKE_OF_DIAMETER
        drawArc(
            color, startAngle = angle.value - 90f, sweepAngle = NX_SPINNER_SWEEP, useCenter = false,
            // The stroke is centred on the arc's path: half of it inside the box on every side.
            topLeft = Offset(stroke / 2, stroke / 2), size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/** [NxSpinner] and the room under it ([nxSpinnerGap]), in a column over a wait's words of [textSize]. */
@Composable
internal fun NxSpinnerAbove(textSize: TextUnit) {
    NxSpinner(textSize)
    Spacer(Modifier.height(nxSpinnerGap(textSize, LocalDensity.current)))
}
