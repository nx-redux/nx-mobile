package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.nxredux.mobile.settings.MenuStyle

/** Where a vertical layout's stack sits: centred, or against the left or right edge. */
enum class LayoutGlyphSide { NONE, LEFT, RIGHT }

/** What a layout's [LayoutGlyph] draws: its [style], whether its cards stack top to bottom ([vertical]) and on which [side]. */
data class LayoutGlyphSpec(val style: MenuStyle, val vertical: Boolean, val side: LayoutGlyphSide)

/** The glyph's drawing grid: every shape below is placed on a 24 × 24 box and scaled to [LayoutGlyph]'s size. */
private const val GRID = 24f

/** A pushed stack keeps this share of its width, so the empty side reads at a glance. */
private const val SIDE_SQUEEZE = 0.7f

/** A small drawing of a layout in one [ink]: no text and no image, so it follows any theme and reads at a top icon's size (22 dp). */
@Composable
fun LayoutGlyph(spec: LayoutGlyphSpec, ink: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / GRID
        val stroke = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun line(y: Float, x0: Float, x1: Float, width: Float = 2f) =
            drawLine(ink, Offset(x0 * u, y * u), Offset(x1 * u, y * u), strokeWidth = width * u, cap = StrokeCap.Round)
        when (spec.style) {
            MenuStyle.LIST -> for (y in listOf(6f, 12f, 18f)) line(y, 4f, 20f)
            MenuStyle.GRID -> for (x in listOf(4f, 14f)) for (y in listOf(4f, 14f)) box(Rect(x, y, x + 6f, y + 6f), u, ink, stroke)
            MenuStyle.MINIMAL -> {
                line(7f, 4f, 20f, width = 4f)
                line(13f, 4f, 16f)
                line(18f, 4f, 16f)
            }
            MenuStyle.CAROUSEL -> cards(Rect(2f, 2f, 22f, 22f), spec, u, ink, centre = stroke)
            MenuStyle.BACKDROP -> {
                box(Rect(3f, 5f, 21f, 19f), u, ink, stroke)
                cards(Rect(6f, 7f, 18f, 17f), spec, u, ink, centre = Fill)
            }
        }
    }
}

/**
 * A carousel's cards in [area]: a tall centre card ([centre]: outlined or filled) with a short filled one each side, or
 * turned for a vertical stack, which a [LayoutGlyphSide] pushes to that edge.
 */
private fun DrawScope.cards(area: Rect, spec: LayoutGlyphSpec, u: Float, ink: Color, centre: DrawStyle) {
    // In the area's own fractions, laid out as a row; a vertical stack swaps the axes.
    val row = listOf(Rect(0.35f, 0.1f, 0.65f, 0.9f), Rect(0f, 0.25f, 0.2f, 0.75f), Rect(0.8f, 0.25f, 1f, 0.75f))
    row.forEachIndexed { i, f ->
        val r = if (spec.vertical) Rect(f.top, f.left, f.bottom, f.right) else f
        val x = when (spec.side) {
            LayoutGlyphSide.NONE -> r.left to r.right
            LayoutGlyphSide.LEFT -> r.left * SIDE_SQUEEZE to r.right * SIDE_SQUEEZE
            LayoutGlyphSide.RIGHT -> 1f - (1f - r.left) * SIDE_SQUEEZE to 1f - (1f - r.right) * SIDE_SQUEEZE
        }
        val placed = Rect(
            area.left + x.first * area.width, area.top + r.top * area.height,
            area.left + x.second * area.width, area.top + r.bottom * area.height,
        )
        box(placed, u, ink, if (i == 0) centre else Fill)
    }
}

/** [r] (in grid units) as a rounded rectangle. */
private fun DrawScope.box(r: Rect, u: Float, ink: Color, style: DrawStyle) =
    drawRoundRect(ink, Offset(r.left * u, r.top * u), Size(r.width * u, r.height * u), CornerRadius(1.5f * u), style = style)
