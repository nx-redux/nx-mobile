package com.nxredux.mobile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxColors
import com.nxredux.mobile.ui.theme.NxTextSizes

/** How much a button asks for the eye: its surface's one main action, another beside it, or a plain word. */
internal enum class NxPillWeight { MAIN, SECOND, QUIET }

/** What a pill button is drawn on: the accent, a ring, or nothing. */
internal enum class NxPillLook { FILLED, RINGED, BARE }

/**
 * A button's look: the main action is filled, and so is any button while it is [lit] (a surface that shows the pad's
 * place by filling the button it is on); otherwise the second one wears a ring and the quiet one nothing.
 */
internal fun nxPillLook(weight: NxPillWeight, lit: Boolean = false): NxPillLook = when {
    lit || weight == NxPillWeight.MAIN -> NxPillLook.FILLED
    weight == NxPillWeight.SECOND -> NxPillLook.RINGED
    else -> NxPillLook.BARE
}

internal val NxPillShape = RoundedCornerShape(50)

/** Each side of a button's word. */
internal val NxPillButtonPad = PaddingValues(horizontal = 12.dp)

/**
 * A pill button's ground for its [look]: the accent, or a [ring] (none given: 1 dp in the ink's ring alpha) over
 * [under] (a fill for a ringed button that sits on a picture), or nothing.
 */
internal fun Modifier.nxPillGround(colors: NxColors, look: NxPillLook, ring: BorderStroke? = null, under: Color? = null): Modifier = when (look) {
    NxPillLook.FILLED -> background(colors.accent, NxPillShape)
    NxPillLook.RINGED -> (if (under != null) background(under, NxPillShape) else this).border(ring ?: BorderStroke(1.dp, colors.inkRing), NxPillShape)
    NxPillLook.BARE -> this
}

/** A pill button's text for its [look]: the accent's own text when filled, else [rest]. */
internal fun nxPillInk(colors: NxColors, look: NxPillLook, rest: Color = colors.listText): Color =
    if (look == NxPillLook.FILLED) colors.onAccent else rest

/**
 * The app's button: a full pill at least [minHeight] tall, its [label] in Button type ([textSize]). [weight] sets its
 * look ([nxPillLook]); [lit]: the pad is on it, on a surface that fills the button the pad is on; [padRing]: the pad is
 * on it, on a surface that rings it ([nxPadRing], whose room is kept whenever this is not null). [ring], [under] and
 * [restInk] are a surface's own ring, fill under the ring and unfilled text; [leading] is drawn before the word in the
 * button's ink, with its own gap. A tap presses it ([nxPress]); [onClick] null: it takes no tap.
 */
@Composable
internal fun NxPillButton(
    label: String, weight: NxPillWeight, modifier: Modifier = Modifier,
    lit: Boolean = false, padRing: Boolean? = null,
    minHeight: Dp = NxModalControlHeight, padding: PaddingValues = NxPillButtonPad, textSize: TextUnit = NxTextSizes.button,
    ring: BorderStroke? = null, under: Color? = null, restInk: Color? = null,
    leading: (@Composable (ink: Color) -> Unit)? = null,
    onLongPress: (() -> Unit)? = null, onClick: (() -> Unit)?,
) {
    val colors = LocalNxColors.current
    val look = nxPillLook(weight, lit)
    val ink = nxPillInk(colors, look, restInk ?: colors.listText)
    Row(
        (if (padRing == null) modifier else modifier.nxPadRing(padRing))
            .heightIn(min = minHeight).clip(NxPillShape).nxPressOrHold(onClick, onLongPress).nxPillGround(colors, look, ring, under).padding(padding),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke(ink)
        Text(label, color = ink, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = textSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
