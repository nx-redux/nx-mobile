package com.nxredux.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.games.NX_CARD_CORNER
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes

/**
 * A box where a list's rows or tiles would be, in the tiles' look (their corner, the picture ground, a thin edge), at
 * least [minHeight] tall and filling what [modifier] gives it, its content centred: a tab with nothing to list, or
 * nothing yet (Change art's, a game panel tab's).
 */
@Composable
private fun NxEmptyBox(modifier: Modifier, minHeight: Dp, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalNxColors.current
    val shape = RoundedCornerShape(NX_CARD_CORNER.dp)
    Column(
        modifier.fillMaxWidth().heightIn(min = minHeight.coerceAtLeast(0.dp)).clip(shape).background(colors.pictureGround)
            .border(1.dp, colors.inkEdge, shape).padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, content = content,
    )
}

/**
 * [NxEmptyBox] saying why there is nothing: [title], [body] under it, and [hints] as its ways out (touch only: buttons,
 * as an empty page's, [NxEmptyState]; none: no row of them). [wait]: the rows or tiles are still coming, so the spinner
 * sits over the title; an empty box never has it.
 */
@Composable
internal fun NxEmptyBoxMessage(
    title: String, body: String, modifier: Modifier = Modifier, minHeight: Dp = 0.dp, wait: Boolean = false,
    hints: List<Hint> = emptyList(), onHint: (NxButton) -> Unit = {},
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val titleSize = NxTextSizes.emptyBoxTitle
    val bodySize = NxTextSizes.emptyBoxBody
    NxEmptyBox(modifier, minHeight) {
        if (wait) NxSpinnerAbove(titleSize)
        Text(title, color = colors.listText, fontFamily = font, fontSize = titleSize, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        if (body.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                body, Modifier.widthIn(max = 420.dp), color = colors.hint, fontFamily = font, fontSize = bodySize,
                textAlign = TextAlign.Center, lineHeight = NxTextSizes.line(bodySize),
            )
        }
        if (hints.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            NxEmptyActions(hints, onHint, scrim = Color.Transparent)
        }
    }
}
