package com.nxredux.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.ui.theme.LocalNxColors

private const val HEART = "M12 20.6C5.6 15.9 2.6 12.6 2.6 8.8C2.6 5.9 4.8 3.8 7.5 3.8C9.3 3.8 11 4.7 12 6.3C13 4.7 14.7 3.8 16.5 3.8C19.2 3.8 21.4 5.9 21.4 8.8C21.4 12.6 18.4 15.9 12 20.6Z"
private const val CHECK = "M4 12.8L9.6 18.2L20 6.6"
private const val CHECK_STROKE = 3.2f

/** The marks' glyphs in drawing order, each with what a screen reader says for it. */
private enum class MarkGlyph(val path: String, val stroked: Boolean, val word: String) { FAVOURITE(HEART, false, "Favourite"), FINISHED(CHECK, true, "Finished") }

private val GameMarks.glyphs: List<MarkGlyph>
    get() = listOfNotNull(MarkGlyph.FAVOURITE.takeIf { favourite }, MarkGlyph.FINISHED.takeIf { finished })

@Composable
private fun NxMarkGlyph(glyph: MarkGlyph, size: Dp, color: Color, outline: Dp? = null) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(Modifier.requiredSize(size).semantics { contentDescription = glyph.word }) {
        scale(this.size.width / 24f, this.size.height / 24f, pivot = Offset.Zero) {
            if (glyph.stroked) drawPath(path, color, style = Stroke(CHECK_STROKE, cap = StrokeCap.Round, join = StrokeJoin.Round))
            else if (outline != null) drawPath(path, color, style = Stroke(outline.toPx() * 24f / this@Canvas.size.width, join = StrokeJoin.Round))
            else drawPath(path, color)
        }
    }
}

private val MARK_DISC = 20.dp
private val MARK_DISC_GLYPH = 12.dp
private val MARK_DISC_GAP = 4.dp
private val MARK_DISC_INSET = 6.dp
private const val MARK_DISC_SHADE = 0.6f

/**
 * A game picture's marks, for its top right corner: each on a dark see-through disc, so it reads over any picture. The check takes
 * the ink: a green one reads as the accent, the selection.
 */
@Composable
internal fun NxArtMarks(marks: GameMarks, modifier: Modifier = Modifier) {
    if (marks.none) return
    val colors = LocalNxColors.current
    Row(modifier.padding(MARK_DISC_INSET), horizontalArrangement = Arrangement.spacedBy(MARK_DISC_GAP)) {
        marks.glyphs.forEach { g ->
            Box(Modifier.size(MARK_DISC).background(Color.Black.copy(alpha = MARK_DISC_SHADE), CircleShape), contentAlignment = Alignment.Center) {   // role: a mark's disc on a picture
                NxMarkGlyph(g, MARK_DISC_GLYPH, if (g == MarkGlyph.FAVOURITE) colors.favourite else colors.main)
            }
        }
    }
}

/** A mark beside a name, of the name's size: under it, so the name leads. */
private const val NAME_MARK_SHARE = 0.78f
private val NAME_MARK_GAP = 5.dp

/** What follows a row's name: its [tag]'s pill, then its [marks] in the name's own ink. */
internal data class NxNameTail(val tag: String?, val marks: GameMarks) {
    /** The tail in words, which an inline placeholder stands for. */
    val words: String get() = (listOfNotNull(tag) + marks.glyphs.map { it.word }).joinToString(" ")
}

/** [this] row's tail; null for a name with nothing after it. */
internal val NxRow.tail: NxNameTail? get() = if (tag == null && marks.none) null else NxNameTail(tag, marks)

/** [tail] after a name of [nameSize]; the gap before it is the caller's ([NxTagSize.gap]). [pill] draws the tag in the caller's colours; [outline], the line of a name that is outlined, which its heart then is too. */
@Composable
internal fun NxNameTailRow(tail: NxNameTail, nameSize: TextUnit, ink: Color, modifier: Modifier = Modifier, outline: Dp? = null, pill: @Composable (String) -> Unit) {
    val glyph = with(LocalDensity.current) { nameSize.toDp() } * NAME_MARK_SHARE
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(NAME_MARK_GAP), verticalAlignment = Alignment.CenterVertically) {
        tail.tag?.let { pill(it) }
        tail.marks.glyphs.forEach { NxMarkGlyph(it, glyph, ink, outline) }
    }
}

/** [NxNameTailRow]'s width in px, for a text that keeps its room as an inline placeholder. */
internal fun nxNameTailWidthPx(tail: NxNameTail, nameSize: TextUnit, measurer: TextMeasurer, font: FontFamily, density: Density, size: NxTagSize): Int = with(density) {
    val marks = tail.marks.glyphs.size
    val parts = marks + if (tail.tag != null) 1 else 0
    (tail.tag?.let { nxTagWidthPx(it, measurer, font, density, size) } ?: 0) +
        marks * (nameSize.toDp() * NAME_MARK_SHARE).roundToPx() + (parts - 1).coerceAtLeast(0) * NAME_MARK_GAP.roundToPx()
}
