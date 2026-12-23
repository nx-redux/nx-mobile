package com.nxredux.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxColors

// The one tag size, for every kind and beside every name: small enough to read as a mark on the smallest name it
// follows (a 16 sp name line), and the same beside a bigger one so tags look alike across screens. The word's size and
// line are sp at font scale 1: pinned, so they are dp on every device and the pill's height is fixed.
internal const val NX_TAG_TEXT_SP = 10.4f
internal const val NX_TAG_LINE_SP = 12.8f
internal val NX_TAG_PAD_X = 6.4.dp
internal val NX_TAG_PAD_Y = 1.6.dp
internal val NX_TAG_OUTLINE = 1.dp

/** Between a name and the tag after it. The caller's to place ([NxTagSize.gap]): the pill carries no outer room of its own. */
internal val NX_TAG_GAP = 9.6.dp

/** The tag's height: its pinned line and its padding. */
internal val NX_TAG_HEIGHT = NX_TAG_LINE_SP.dp + NX_TAG_PAD_Y * 2

/**
 * The font's own line (ascent and descent) as a share of its size (MiSans: 1044 + 282 of 1000 units): how tall a one-line
 * text is drawn when its style does not hold it to a whole line of its own.
 */
internal const val NX_FONT_LINE = 1.326f

/**
 * What a tag says, which alone picks its colours ([nxTagColors]). Every kind is the same pill: one shape, one size.
 */
internal enum class NxTagKind {
    /** A word about a row or a plain name: why a game is on Home, a console's folder, MATCHED, an achievement's points. */
    LABEL,
    /** A tag after the selection's name where that name is drawn in the accent: a game's badge (Hack, MSU-1), Minimal's selected name's tag. */
    NAME_BADGE,
    /** A game's genre among the words of its info line. */
    GENRE,
}

/**
 * A tag's measures ([nxTagSize]): its word's size and line (sp at font scale 1, drawn pinned), its padding, and the
 * [gap] the caller leaves between the name and the pill.
 */
internal data class NxTagSize(val textSp: Float, val lineSp: Float, val padX: Dp, val padY: Dp, val gap: Dp) {
    /** The pill's height: its pinned line and its padding, so a text can keep room for one before it is drawn. */
    val height: Dp get() = lineSp.dp + padY * 2
}

/**
 * The height of the text row a tag sits in ([nxTagSize]'s cap), as drawn: a one-line text of [fontSize] is as tall as
 * the font's own line, unless its style keeps a whole line of [wholeLine] (a line height with no trimming). Through
 * [density], so a text that follows the system font size gives the row it has at that size, where the tag is pinned.
 */
internal fun nxTagRowHeight(fontSize: TextUnit, density: Density, wholeLine: TextUnit = TextUnit.Unspecified): Dp =
    with(density) { if (wholeLine.isSpecified) wholeLine.toDp() else fontSize.toDp() * NX_FONT_LINE }

/** [nxTagRowHeight] of a text drawn in [style]. */
internal fun nxTagRowHeight(style: TextStyle, density: Density): Dp = nxTagRowHeight(
    style.fontSize, density,
    if (style.lineHeight.isSp && style.lineHeightStyle?.trim == LineHeightStyle.Trim.None) style.lineHeight else TextUnit.Unspecified,
)

/**
 * A tag's room as inline content of a text: [width] px ([nxTagWidthPx], with any room the text adds before the pill) by
 * the pill's height in whole px as it measures itself, so the room and the pill never differ by a rounding.
 */
internal fun nxTagPlaceholder(width: Int, size: NxTagSize, density: Density, align: PlaceholderVerticalAlign): Placeholder =
    with(density) { Placeholder(width.toSp(), size.height.roundToPx().toSp(), align) }

/**
 * The tag's measures: the one size, or, in a text row shorter than the pill ([rowHeight], [nxTagRowHeight]), the whole
 * tag scaled down to that row (word, line, padding and gap alike), so a tag never grows a line or reaches out of it.
 * It never scales up: beside a big name it is the same tag.
 */
internal fun nxTagSize(rowHeight: Dp = Dp.Unspecified): NxTagSize {
    val k = if (rowHeight.isSpecified && rowHeight < NX_TAG_HEIGHT) rowHeight / NX_TAG_HEIGHT else 1f
    return NxTagSize(NX_TAG_TEXT_SP * k, NX_TAG_LINE_SP * k, NX_TAG_PAD_X * k, NX_TAG_PAD_Y * k, NX_TAG_GAP * k)
}

/**
 * The font's capital height as a share of its size (MiSans: 759 of 1000 units), which the pill centres: a tag holds
 * capitals and digits ("Hack", "25", "3h 32m"), so the middle of the line box, which also counts the room kept for
 * tails under the baseline, would sit the word low. Text layout reports the baseline but not the capitals' height.
 */
private const val NX_TAG_CAP_HEIGHT = 0.759f

/** A tag's ink on the accent pill, of [NxColors.onAccent]. */
private const val NX_TAG_ON_ACCENT = 0.70f

/** A name badge's outline against its word, a little under it so the word leads. */
private const val NX_TAG_BADGE_OUTLINE = 0.7f

/**
 * A [NxTagKind.LABEL]'s one colour, its word and its outline alike: the secondary ink of what it sits on.
 * [NxColors.inkDim] on the menu's ground, a card or a panel; [NxColors.onAccent] at [NX_TAG_ON_ACCENT] on the accent
 * selection pill ([onAccentPill]). Never the accent itself: a label says less than the name it follows.
 */
internal fun nxTagInk(colors: NxColors, onAccentPill: Boolean): Color =
    if (onAccentPill) colors.onAccent.copy(alpha = NX_TAG_ON_ACCENT) else colors.inkDim   // role: a tag on the accent pill

/** A tag's colours ([nxTagColors]): its [word], and its [outline] or its [fill] (a tag has one or the other). */
internal data class NxTagColors(val word: Color, val outline: Color?, val fill: Color?)

/**
 * A tag's colours by its [kind] alone. A label: outlined in [nxTagInk]. A name badge: outlined in the accent of the
 * name it follows. A genre: solid ([NxColors.tagFill], its word [NxColors.tagInk]) whatever its line's grey, so it
 * reads as a label among the line's words, not as one more of them. [alpha]: the strength of the text the tag sits in,
 * so a line drawn see-through (an unselected Grid tile's) fades its tag with it.
 */
internal fun nxTagColors(colors: NxColors, kind: NxTagKind, onAccentPill: Boolean = false, alpha: Float = 1f): NxTagColors {
    val full = when (kind) {
        NxTagKind.LABEL -> nxTagInk(colors, onAccentPill).let { NxTagColors(it, it, null) }
        NxTagKind.NAME_BADGE -> NxTagColors(colors.accent, colors.accent.copy(alpha = NX_TAG_BADGE_OUTLINE), null)   // role: a name badge's outline
        NxTagKind.GENRE -> NxTagColors(colors.tagInk, null, colors.tagFill)
    }
    if (alpha >= 1f) return full
    fun Color.faded() = copy(alpha = this.alpha * alpha)   // role: a tag fading with its see-through line
    return NxTagColors(full.word.faded(), full.outline?.faded(), full.fill?.faded())
}

/**
 * A tag's word at [size], divided by [fontScale] so the system font size does not move it. The line is kept whole, so
 * the word's measured box does not follow the font's own; [NxTagPill] places it by its baseline.
 */
internal fun nxTagTextStyle(font: FontFamily, fontScale: Float, size: NxTagSize = nxTagSize()): TextStyle = TextStyle(
    fontFamily = font, fontWeight = FontWeight.SemiBold,
    fontSize = (size.textSp / fontScale).sp, lineHeight = (size.lineSp / fontScale).sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** [word]'s tag width in px at [size], for a text that keeps the tag's room as an inline placeholder ([nxTagPlaceholder]). */
internal fun nxTagWidthPx(word: String, measurer: TextMeasurer, font: FontFamily, density: Density, size: NxTagSize = nxTagSize()): Int =
    measurer.measure(word, nxTagTextStyle(font, density.fontScale, size), maxLines = 1, softWrap = false).size.width +
        2 * with(density) { size.padX.roundToPx() }

/**
 * Where the word's text box goes down from the pill's top, px: its capitals' box (from [baseline], measured from the
 * text box's top, up [capitals]) in the middle of [height]. From the baseline as laid out, so where the platform puts
 * the word inside its line box makes no difference.
 */
internal fun nxTagWordTop(height: Int, capitals: Float, baseline: Int): Int = ((height + capitals) / 2).roundToInt() - baseline

private val NxTagShape = RoundedCornerShape(percent = 50)

/**
 * The app's one tag: [word] in a full pill, its colours by its [kind] ([nxTagColors]), its one size held to the text
 * row it sits in ([rowHeight], [nxTagSize]). [colors]: the list's own when it swaps the pill's inks.
 */
@Composable
internal fun NxTagPill(
    word: String, modifier: Modifier = Modifier, kind: NxTagKind = NxTagKind.LABEL, onAccentPill: Boolean = false,
    colors: NxColors = LocalNxColors.current, rowHeight: Dp = Dp.Unspecified, alpha: Float = 1f,
) {
    val ink = nxTagColors(colors, kind, onAccentPill, alpha)
    val font = LocalNxFont.current
    val fontScale = LocalDensity.current.fontScale
    // Kept across recompositions: a List row recomposes as the selection passes, and a new style or measure policy
    // would lay its tag out again each time.
    val size = remember(rowHeight) { nxTagSize(rowHeight) }
    val style = remember(font, fontScale, size, ink.word) { nxTagTextStyle(font, fontScale, size).copy(color = ink.word) }
    val place = remember(size) {
        MeasurePolicy { measurables, _ ->
            val text = measurables.first().measure(Constraints())
            val height = size.height.roundToPx()
            val pad = size.padX.roundToPx()
            val capitals = size.textSp.dp.toPx() * NX_TAG_CAP_HEIGHT
            val baseline = text[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: ((text.height + capitals) / 2).roundToInt()
            layout(text.width + 2 * pad, height) { text.place(pad, nxTagWordTop(height, capitals, baseline)) }
        }
    }
    Layout(
        content = { BasicText(word, style = style, maxLines = 1, softWrap = false) },
        modifier = modifier.then(if (ink.fill != null) Modifier.background(ink.fill, NxTagShape) else Modifier)
            .then(if (ink.outline != null) Modifier.border(NX_TAG_OUTLINE, ink.outline, NxTagShape) else Modifier),
        measurePolicy = place,
    )
}
