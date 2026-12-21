package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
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

// The tag at its largest, beside a name of 20 sp or more: the look every smaller tag is scaled down from. The word's
// size and line are sp at font scale 1: pinned, so they are dp on every device and the pill's height is fixed.
internal const val NX_TAG_TEXT_SP = 13f
internal const val NX_TAG_LINE_SP = 16f
internal val NX_TAG_PAD_X = 8.dp
internal val NX_TAG_PAD_Y = 2.dp
internal val NX_TAG_OUTLINE = 1.dp

/** Between a name and the largest tag after it. The caller's to place ([NxTagSize.gap]): the pill carries no outer room of its own. */
internal val NX_TAG_GAP = 12.dp

/** The largest tag's height: its pinned line and its padding. */
internal val NX_TAG_HEIGHT = NX_TAG_LINE_SP.dp + NX_TAG_PAD_Y * 2

/**
 * What a tag says, which alone picks its colours ([nxTagColors]) and its size against the text it sits with
 * ([nxTagSize]). Every kind is the same pill: one shape, one set of proportions.
 */
internal enum class NxTagKind(
    /** The word's size against the text the tag sits with, so it always reads as the smaller of the two. */
    val ofText: Float,
) {
    /** A word about a row or a plain name: why a game is on Home, a console's folder, MATCHED, an achievement's points. */
    LABEL(0.65f),
    /** A game's badge (Hack, MSU-1) after its name where that name is the selection's, drawn in the accent. */
    NAME_BADGE(0.65f),
    /** A game's genre among the words of its info line: larger against its line, as the line is already small text. */
    GENRE(0.78f),
}

// Never over the largest tag's word and never too small to read.
private const val NX_TAG_MIN_SP = 9f
private val NX_TAG_MIN_PAD_Y = 1.dp

/**
 * The font's capital height as a share of its size (MiSans: 759 of 1000 units), which the pill centres: a tag holds
 * capitals and digits ("Hack", "25", "3h 32m"), so the middle of the line box, which also counts the room kept for
 * tails under the baseline, would sit the word low. Text layout reports the baseline but not the capitals' height.
 */
private const val NX_TAG_CAP_HEIGHT = 0.759f

/** A tag's ink on the accent pill, of [NxColors.onAccent]. */
internal const val NX_TAG_ON_ACCENT = 0.70f

/**
 * A tag's measures beside one name ([nxTagSize]): its word's size and line (sp at font scale 1, drawn pinned), its
 * padding, and the [gap] the caller leaves between the name and the pill.
 */
internal data class NxTagSize(val textSp: Float, val lineSp: Float, val padX: Dp, val padY: Dp, val gap: Dp) {
    /** The pill's height: its pinned line and its padding, so a text can keep room for one before it is drawn. */
    val height: Dp get() = lineSp.dp + padY * 2
}

/**
 * The tag of [kind] for a name or a line of [nameSize] (sp at font scale 1, not a pinned size): its word
 * [NxTagKind.ofText] of that text, held between [NX_TAG_MIN_SP] and [NX_TAG_TEXT_SP]; its line, padding and gap scaled
 * with the word from the largest tag's, so every tag is the same shape. No [nameSize] (a tag with no name beside it):
 * the largest tag.
 */
internal fun nxTagSize(nameSize: TextUnit = TextUnit.Unspecified, kind: NxTagKind = NxTagKind.LABEL): NxTagSize {
    val text = if (nameSize.isSpecified) (nameSize.value * kind.ofText).coerceIn(NX_TAG_MIN_SP, NX_TAG_TEXT_SP) else NX_TAG_TEXT_SP
    val k = text / NX_TAG_TEXT_SP
    return NxTagSize(text, NX_TAG_LINE_SP * k, NX_TAG_PAD_X * k, maxOf(NX_TAG_PAD_Y * k, NX_TAG_MIN_PAD_Y), NX_TAG_GAP * k)
}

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

/** [word]'s tag width in px at [size], for a text that keeps the tag's room as an inline placeholder ([NxTagSize.height] tall). */
internal fun nxTagWidthPx(word: String, measurer: TextMeasurer, font: FontFamily, density: Density, size: NxTagSize = nxTagSize()): Int =
    measurer.measure(word, nxTagTextStyle(font, density.fontScale, size), maxLines = 1, softWrap = false).size.width +
        2 * with(density) { size.padX.roundToPx() }

/**
 * The app's one tag: [word] in a full pill, its colours by its [kind] ([nxTagColors]), sized by the name or line it
 * sits with ([nameSize], [nxTagSize]). [colors]: the list's own when it swaps the pill's inks.
 */
@Composable
internal fun NxTagPill(
    word: String, modifier: Modifier = Modifier, kind: NxTagKind = NxTagKind.LABEL, onAccentPill: Boolean = false,
    colors: NxColors = LocalNxColors.current, nameSize: TextUnit = TextUnit.Unspecified, alpha: Float = 1f,
) {
    val ink = nxTagColors(colors, kind, onAccentPill, alpha)
    val size = nxTagSize(nameSize, kind)
    val shape = RoundedCornerShape(percent = 50)
    val style = nxTagTextStyle(LocalNxFont.current, LocalDensity.current.fontScale, size).copy(color = ink.word)
    Layout(
        content = { BasicText(word, style = style, maxLines = 1, softWrap = false) },
        modifier = modifier.then(if (ink.fill != null) Modifier.background(ink.fill, shape) else Modifier)
            .then(if (ink.outline != null) Modifier.border(NX_TAG_OUTLINE, ink.outline, shape) else Modifier),
    ) { measurables, _ ->
        val text = measurables.first().measure(Constraints())
        val height = size.height.roundToPx()
        val capitals = size.textSp.dp.toPx() * NX_TAG_CAP_HEIGHT
        // The capitals' box (baseline up to the cap height) in the pill's middle, from the baseline as laid out: where
        // the platform puts the word inside its line box then makes no difference.
        val baseline = text[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: ((text.height + capitals) / 2).roundToInt()
        layout(text.width + 2 * size.padX.roundToPx(), height) {
            text.place(size.padX.roundToPx(), ((height + capitals) / 2).roundToInt() - baseline)
        }
    }
}
