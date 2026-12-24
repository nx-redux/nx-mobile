package com.nxredux.mobile.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes

/** A modal button's and a segmented control's tap target. */
internal val NxModalControlHeight = 40.dp
/** The pad's ring: its stroke, and its gap from the control. */
private val RingStroke = 2.dp
private val RingGap = 3.dp
/** The room a control keeps round it for the ring, shown or not, so nothing moves when the pad arrives. */
internal val NxPadRingRoom = RingStroke + RingGap

/**
 * A modal's colours by job: the accent is the one thing the modal is for (its main action), the ink marks a pick, and
 * the pad's place is this ring round a control of [corner] (null: a pill). The ring's room is kept whether it shows or
 * not.
 */
@Composable
internal fun Modifier.nxPadRing(shown: Boolean, corner: Dp? = null): Modifier {
    val shape = if (corner == null) RoundedCornerShape(50) else RoundedCornerShape(corner + NxPadRingRoom)
    return (if (shown) border(RingStroke, LocalNxColors.current.main, shape) else this).padding(NxPadRingRoom)
}

/** Between two of a modal's buttons: the rings' own room makes most of the gap. */
private val ActionGap = 2.dp

/** The pad's ring is drawn only where there is a pad to move it with. */
@Composable
internal fun nxPadRings(): Boolean = LocalFooterMode.current == FooterMode.HINTS

/**
 * A modal's actions side by side on its panel, under the card: the first is the main one, the rest beside it. [focus]:
 * the one the pad is on (none: -1). They are one width; when that would cut a word, each is as wide as
 * its word asks and the longest takes the rest. When even that would, [spare] (none: -1) is left out, its work shown
 * another way; a narrow screen still too small for the rest has them under each other.
 */
@Composable
internal fun NxModalActionRow(labels: List<String>, focus: Int, spare: Int = -1, onPress: (Int) -> Unit) {
    val rings = nxPadRings()
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.button)
    val density = LocalDensity.current
    val needs = remember(labels, style, density) {
        // 1 dp over: each of these is rounded to a pixel on its own as it is drawn.
        val around = NxPadRingRoom * 2 + NxPillButtonPad.calculateLeftPadding(LayoutDirection.Ltr) * 2 + 1.dp
        labels.map { with(density) { measurer.measure(it, style, maxLines = 1).size.width.toDp() } + around }
    }
    BoxWithConstraints(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp)) {
        fun oneRow(of: List<Int>) = of.fold(ActionGap * (of.size - 1)) { sum, i -> sum + needs[i] } <= maxWidth
        val shown = labels.indices.toList().let { all -> if (oneRow(all)) all else all - spare }
        val even = (maxWidth - ActionGap * (shown.size - 1)) / shown.size
        val fits = shown.all { needs[it] <= even }
        val longest = shown.maxByOrNull { needs[it] }
        val button: @Composable (Int, Modifier) -> Unit = { i, width ->
            NxPillButton(labels[i], if (i == 0) NxPillWeight.MAIN else NxPillWeight.SECOND, width, padRing = rings && i == focus) { onPress(i) }
        }
        if (oneRow(shown)) Row(horizontalArrangement = Arrangement.spacedBy(ActionGap)) {
            shown.forEach { button(it, if (fits || it == longest) Modifier.weight(1f) else Modifier) }
        } else Column(verticalArrangement = Arrangement.spacedBy(ActionGap)) {
            shown.forEach { button(it, Modifier.fillMaxWidth()) }
        }
    }
}
