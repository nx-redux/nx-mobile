package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Rect
import com.nxredux.mobile.settings.UnselectedArt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Appearance → Unselected art, for Home's pictures and every game list's Grid. */
val LocalUnselectedArt = compositionLocalOf { UnselectedArt.DEFAULT }

/**
 * Whether a carousel's side items go grey by Appearance → Unselected art ([mode]): Full colour never, Greyscale always,
 * Row focus while the row does not hold the selection ([rowFocused] false: Home's bottom row has it).
 */
internal fun unselectedGreys(mode: UnselectedArt, rowFocused: Boolean): Boolean = when (mode) {
    UnselectedArt.FULL_COLOUR -> false
    UnselectedArt.GREYSCALE -> true
    UnselectedArt.ROW_FOCUS -> !rowFocused
}

/** Whether a drained tile's unlit picture goes grey ([nxDrain]); a carousel sets it by [unselectedGreys]. */
val LocalDrainGrey = compositionLocalOf { true }

/** A picture's colour ([saturation], 0 greyscale to 1 full) and [brightness] (1 as drawn). */
data class ArtTint(val saturation: Float, val brightness: Float)

private val FULL = ArtTint(1f, 1f)
private const val ROW_GREY = 0.6f        // Row focus: another row's game art
private const val ALL_GREY = 0.45f       // Greyscale: every unselected picture
private const val ROW_FADE_MS = 150

/**
 * How a Home picture draws in [mode]: only [gameArt] ever greys (tools, the stats cards and text never do), and never
 * the [selected] one. Row focus greys the rows that do not hold the selection ([inFocusRow] false).
 */
internal fun homeArtTint(mode: UnselectedArt, selected: Boolean, inFocusRow: Boolean, gameArt: Boolean): ArtTint = when {
    !gameArt || selected -> FULL
    mode == UnselectedArt.FULL_COLOUR -> FULL
    mode == UnselectedArt.GREYSCALE -> ArtTint(0f, ALL_GREY)
    inFocusRow -> FULL
    else -> ArtTint(0f, ROW_GREY)
}

/**
 * Draws the content at [tint], easing to a new one over 150 ms, or at once when [instant] (a held key steps faster
 * than the fade). Reads the eased values at draw time, so a fade redraws, never recomposes. The content draws through
 * a layer while it is tinted: for several pictures and their ground together; a single picture takes [rememberArtFade].
 */
@Composable
internal fun Modifier.homeArt(tint: ArtTint, instant: Boolean): Modifier {
    val sat = remember { Animatable(tint.saturation) }
    val bright = remember { Animatable(tint.brightness) }
    LaunchedEffect(tint, instant) {
        if (instant) { sat.snapTo(tint.saturation); bright.snapTo(tint.brightness); return@LaunchedEffect }
        coroutineScope {
            launch { sat.animateTo(tint.saturation, tween(ROW_FADE_MS)) }
            launch { bright.animateTo(tint.brightness, tween(ROW_FADE_MS)) }
        }
    }
    return artLayer(sat, bright)
}

/** The content through a layer filtered to the eased [sat] and [bright], read at draw time; none at full colour. */
private fun Modifier.artLayer(sat: Animatable<Float, *>, bright: Animatable<Float, *>): Modifier = composed {
    val paint = remember { Paint() }
    drawWithContent {
        val s = sat.value
        val b = bright.value
        if (s >= 0.999f && b >= 0.999f) { drawContent(); return@drawWithContent }
        paint.colorFilter = ColorFilter.colorMatrix(artMatrix(s, b))
        drawIntoCanvas { c ->
            c.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
            drawContent()
            c.restore()
        }
    }
}

/**
 * One picture's tint: [filter] for the picture's own draw and [layer] for its modifier. At rest the filter tints the
 * bitmap as it draws, so a greyed tile costs no layer while the grid scrolls; the layer draws only during a fade.
 */
@Immutable
internal class ArtFade(val filter: ColorFilter?, val layer: Modifier)

/**
 * A single picture's [tint], eased as [homeArt] eases it. The filter and the layer change together, in composition,
 * so no frame draws the picture tinted twice.
 */
@Composable
internal fun rememberArtFade(tint: ArtTint, instant: Boolean): ArtFade {
    val sat = remember { Animatable(tint.saturation) }
    val bright = remember { Animatable(tint.brightness) }
    var rest by remember { mutableStateOf<ArtTint?>(tint) }
    LaunchedEffect(tint, instant) {
        if (rest == tint) return@LaunchedEffect
        if (instant) { sat.snapTo(tint.saturation); bright.snapTo(tint.brightness); rest = tint; return@LaunchedEffect }
        rest = null
        coroutineScope {
            launch { sat.animateTo(tint.saturation, tween(ROW_FADE_MS)) }
            launch { bright.animateTo(tint.brightness, tween(ROW_FADE_MS)) }
        }
        rest = tint
    }
    val at = if (instant) tint else rest
    return remember(at) { ArtFade(at?.let(::restFilter), if (at == null) Modifier.artLayer(sat, bright) else Modifier) }
}

/** A resting [tint]'s filter for a bitmap draw; none at full colour. */
internal fun restFilter(tint: ArtTint): ColorFilter? =
    if (tint.saturation >= 0.999f && tint.brightness >= 0.999f) null else ColorFilter.colorMatrix(artMatrix(tint.saturation, tint.brightness))

/** A saturation then brightness colour matrix (Rec. 709 luma weights). */
private fun artMatrix(saturation: Float, brightness: Float): ColorMatrix {
    val m = ColorMatrix().apply { setToSaturation(saturation) }
    m.timesAssign(ColorMatrix(floatArrayOf(
        brightness, 0f, 0f, 0f, 0f,
        0f, brightness, 0f, 0f, 0f,
        0f, 0f, brightness, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )))
    return m
}
