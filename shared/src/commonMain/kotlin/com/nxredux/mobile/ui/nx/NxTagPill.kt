package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

// A tag's word against the name it follows, so it always reads as the smaller of the two; never over the largest tag's
// and never too small to read.
private const val NX_TAG_OF_NAME = 0.65f
private const val NX_TAG_MIN_SP = 9f
private val NX_TAG_MIN_PAD_Y = 1.dp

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
 * The tag for a name of [nameSize] (sp at font scale 1, not a pinned size): its word [NX_TAG_OF_NAME] of the name,
 * held between [NX_TAG_MIN_SP] and [NX_TAG_TEXT_SP]; its line, padding and gap scaled with the word from the largest
 * tag's, so every tag is the same shape. No [nameSize] (a tag with no name beside it): the largest tag.
 */
internal fun nxTagSize(nameSize: TextUnit = TextUnit.Unspecified): NxTagSize {
    val text = if (nameSize.isSpecified) (nameSize.value * NX_TAG_OF_NAME).coerceIn(NX_TAG_MIN_SP, NX_TAG_TEXT_SP) else NX_TAG_TEXT_SP
    val k = text / NX_TAG_TEXT_SP
    return NxTagSize(text, NX_TAG_LINE_SP * k, NX_TAG_PAD_X * k, maxOf(NX_TAG_PAD_Y * k, NX_TAG_MIN_PAD_Y), NX_TAG_GAP * k)
}

/**
 * A tag's one colour, its word and its outline alike: the secondary ink of what it sits on. [NxColors.inkDim] on the
 * menu's ground, a card or a panel; [NxColors.onAccent] at [NX_TAG_ON_ACCENT] on the accent selection pill
 * ([onAccentPill]). Never the accent itself: a tag says less than the name it follows.
 */
internal fun nxTagInk(colors: NxColors, onAccentPill: Boolean): Color =
    if (onAccentPill) colors.onAccent.copy(alpha = NX_TAG_ON_ACCENT) else colors.inkDim   // role: a tag on the accent pill

/**
 * A tag's word at [size], divided by [fontScale] so the system font size does not move it. The line is kept whole and
 * the word centred in it, so the pill's height does not follow the font's own line box.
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
 * The app's one tag: [word] (why a game is on Home, a game's badge, an achievement's points) in a thin outlined full
 * pill with no fill, word and outline in [nxTagInk], sized by the name it follows ([nameSize], [nxTagSize]).
 * [colors]: the list's own when it swaps the pill's inks.
 */
@Composable
internal fun NxTagPill(
    word: String, modifier: Modifier = Modifier, onAccentPill: Boolean = false, colors: NxColors = LocalNxColors.current,
    nameSize: TextUnit = TextUnit.Unspecified,
) {
    val ink = nxTagInk(colors, onAccentPill)
    val size = nxTagSize(nameSize)
    BasicText(
        word,
        modifier.border(NX_TAG_OUTLINE, ink, RoundedCornerShape(percent = 50)).padding(horizontal = size.padX, vertical = size.padY),
        style = nxTagTextStyle(LocalNxFont.current, LocalDensity.current.fontScale, size).copy(color = ink),
        maxLines = 1, softWrap = false,
    )
}
