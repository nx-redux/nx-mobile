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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Between a name and the tag after it. The caller's to place: the pill carries no outer room of its own. */
internal val NX_TAG_GAP = 12.dp

// The word's size and line in sp at font scale 1: pinned, so they are dp on every device and the pill's height is fixed.
internal const val NX_TAG_TEXT_SP = 13f
internal const val NX_TAG_LINE_SP = 16f
internal val NX_TAG_PAD_X = 8.dp
internal val NX_TAG_PAD_Y = 2.dp
internal val NX_TAG_OUTLINE = 1.dp

/** A tag's height: its pinned line and its padding, so a text can keep room for one before it is drawn. */
internal val NX_TAG_HEIGHT = NX_TAG_LINE_SP.dp + NX_TAG_PAD_Y * 2

/** A tag's ink on the accent pill, of [NxColors.onAccent]. */
internal const val NX_TAG_ON_ACCENT = 0.70f

/**
 * A tag's one colour, its word and its outline alike: the secondary ink of what it sits on. [NxColors.inkDim] on the
 * menu's ground, a card or a panel; [NxColors.onAccent] at [NX_TAG_ON_ACCENT] on the accent selection pill
 * ([onAccentPill]). Never the accent itself: a tag says less than the name it follows.
 */
internal fun nxTagInk(colors: NxColors, onAccentPill: Boolean): Color =
    if (onAccentPill) colors.onAccent.copy(alpha = NX_TAG_ON_ACCENT) else colors.inkDim   // role: a tag on the accent pill

/**
 * A tag's word: [NX_TAG_TEXT_SP] on a [NX_TAG_LINE_SP] line, both divided by [fontScale] so the system font size does
 * not move it. The line is kept whole and the word centred in it, so the pill's height does not follow the font's own
 * line box.
 */
internal fun nxTagTextStyle(font: FontFamily, fontScale: Float): TextStyle = TextStyle(
    fontFamily = font, fontWeight = FontWeight.SemiBold,
    fontSize = (NX_TAG_TEXT_SP / fontScale).sp, lineHeight = (NX_TAG_LINE_SP / fontScale).sp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** [word]'s tag width in px, for a text that keeps the tag's room as an inline placeholder ([NX_TAG_HEIGHT] tall). */
internal fun nxTagWidthPx(word: String, measurer: TextMeasurer, font: FontFamily, density: Density): Int =
    measurer.measure(word, nxTagTextStyle(font, density.fontScale), maxLines = 1, softWrap = false).size.width +
        2 * with(density) { NX_TAG_PAD_X.roundToPx() }

/**
 * The app's one tag: [word] (why a game is on Home, a game's badge, an achievement's points) in a thin outlined full
 * pill with no fill, word and outline in [nxTagInk]. [colors]: the list's own when it swaps the pill's inks.
 */
@Composable
internal fun NxTagPill(word: String, modifier: Modifier = Modifier, onAccentPill: Boolean = false, colors: NxColors = LocalNxColors.current) {
    val ink = nxTagInk(colors, onAccentPill)
    BasicText(
        word,
        modifier.border(NX_TAG_OUTLINE, ink, RoundedCornerShape(percent = 50)).padding(horizontal = NX_TAG_PAD_X, vertical = NX_TAG_PAD_Y),
        style = nxTagTextStyle(LocalNxFont.current, LocalDensity.current.fontScale).copy(color = ink),
        maxLines = 1, softWrap = false,
    )
}
