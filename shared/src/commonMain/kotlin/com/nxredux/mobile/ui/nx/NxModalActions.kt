package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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

/** The pad's ring is drawn only where there is a pad to move it with. */
@Composable
internal fun nxPadRings(): Boolean = LocalFooterMode.current == FooterMode.HINTS

/**
 * A modal's actions side by side on its panel, under the card: the first is the main one, the rest beside it. [focus]:
 * the one the pad is on (none: -1).
 */
@Composable
internal fun NxModalActionRow(labels: List<String>, focus: Int, onPress: (Int) -> Unit) {
    val rings = nxPadRings()
    // The rings' own room makes most of the gap between two buttons.
    Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        labels.forEachIndexed { i, label ->
            NxPillButton(
                label, if (i == 0) NxPillWeight.MAIN else NxPillWeight.SECOND, Modifier.weight(1f), padRing = rings && i == focus,
            ) { onPress(i) }
        }
    }
}
