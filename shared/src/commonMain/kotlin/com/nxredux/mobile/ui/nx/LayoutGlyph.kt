package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.settings.MenuStyle

/** Where a vertical layout's stack sits: centred, or against the left or right edge. */
enum class LayoutGlyphSide { NONE, LEFT, RIGHT }

/** What a layout's [LayoutGlyph] draws: its [style], whether its cards stack top to bottom ([vertical]) and on which [side]. */
data class LayoutGlyphSpec(val style: MenuStyle, val vertical: Boolean, val side: LayoutGlyphSide)

/** The glyph's drawing box: every shape below is placed on it, and the box is scaled whole to fit [LayoutGlyph]'s bounds. */
private const val VIEW_W = 46f
private const val VIEW_H = 30f

/** A layout glyph's natural size: one dp per unit of its drawing box. */
val LAYOUT_GLYPH_WIDTH = 46.dp
val LAYOUT_GLYPH_HEIGHT = 30.dp

/** One rounded bar of a glyph, in drawing-box units, at [alpha] of the ink. */
private data class GlyphBar(val x: Float, val y: Float, val w: Float, val h: Float, val r: Float, val alpha: Float = 1f)

private val LIST = listOf(
    GlyphBar(4f, 4f, 38f, 5f, 2.5f),
    GlyphBar(4f, 12.5f, 30f, 5f, 2.5f, 0.5f),
    GlyphBar(4f, 21f, 34f, 5f, 2.5f, 0.5f),
)

/** Two rows of three tiles, the first one full. */
private val GRID = listOf(3f, 17f).flatMap { y -> listOf(5f, 18f, 31f).map { x -> y to x } }
    .mapIndexed { i, (y, x) -> GlyphBar(x, y, 10f, 11f, 2f, if (i == 0) 1f else 0.5f) }

private val CAROUSEL = listOf(
    GlyphBar(2f, 9f, 8f, 12f, 2f, 0.45f),
    GlyphBar(15f, 3f, 16f, 24f, 2.5f),
    GlyphBar(36f, 9f, 8f, 12f, 2f, 0.45f),
)

private val MINIMAL = listOf(
    GlyphBar(8f, 5f, 22f, 3f, 1.5f, 0.45f),
    GlyphBar(8f, 13f, 30f, 5f, 2.5f),
    GlyphBar(8f, 23f, 18f, 3f, 1.5f, 0.45f),
)

/** A vertical stack's cards against the left edge, with the name and facts lines on the open side. */
private val STACK = listOf(
    GlyphBar(6f, 1f, 12f, 6f, 1.5f, 0.45f),
    GlyphBar(3f, 9f, 18f, 12f, 2.5f),
    GlyphBar(6f, 23f, 12f, 6f, 1.5f, 0.45f),
)
private val TEXT = listOf(
    GlyphBar(25f, 11f, 16f, 3f, 1.5f, 0.7f),
    GlyphBar(25f, 17f, 11f, 2.5f, 1.25f, 0.45f),
)

/** [spec]'s shapes. A Backdrop is a Carousel to the player (the panel names it so), so it draws as one. */
private fun bars(spec: LayoutGlyphSpec): List<GlyphBar> = when (spec.style) {
    MenuStyle.LIST -> LIST
    MenuStyle.GRID -> GRID
    MenuStyle.MINIMAL -> MINIMAL
    MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> if (!spec.vertical) CAROUSEL else when (spec.side) {
        LayoutGlyphSide.LEFT -> STACK + TEXT
        LayoutGlyphSide.RIGHT -> (STACK + TEXT).map { it.copy(x = VIEW_W - it.x - it.w) }
        LayoutGlyphSide.NONE -> STACK.map { it.copy(x = it.x + 11f) }   // the 18-wide middle card on the box's centre line
    }
}

/**
 * A small drawing of a layout in one [ink], its fainter shapes at a share of it: no text and no image, so it follows
 * any theme. The 46 × 30 drawing is fitted whole and centred in [modifier]'s bounds.
 */
@Composable
fun LayoutGlyph(spec: LayoutGlyphSpec, ink: Color, modifier: Modifier = Modifier) {
    val shapes = bars(spec)
    Canvas(modifier) { shapes.forEach { draw(it, ink) } }
}

private fun DrawScope.draw(b: GlyphBar, ink: Color) {
    val u = minOf(size.width / VIEW_W, size.height / VIEW_H)
    val ox = (size.width - VIEW_W * u) / 2
    val oy = (size.height - VIEW_H * u) / 2
    drawRoundRect(ink, Offset(ox + b.x * u, oy + b.y * u), Size(b.w * u, b.h * u), CornerRadius(b.r * u), alpha = b.alpha)
}
