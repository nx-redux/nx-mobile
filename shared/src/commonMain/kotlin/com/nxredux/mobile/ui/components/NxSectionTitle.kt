package com.nxredux.mobile.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.pinned

/** The room between a section's title and its first row. */
internal val NX_SECTION_GAP = 8.dp

/** The title over a group of rows on a page or a panel: small spaced capitals in the hint grey. */
@Composable
internal fun NxSectionTitle(text: String, modifier: Modifier = Modifier) {
    val size = NxTextSizes.sectionTitle.pinned()
    Text(
        text.uppercase(), modifier, color = LocalNxColors.current.hint,
        fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = size,
        letterSpacing = 1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}
