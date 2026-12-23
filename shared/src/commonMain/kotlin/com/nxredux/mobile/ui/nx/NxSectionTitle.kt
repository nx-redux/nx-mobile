package com.nxredux.mobile.ui.nx

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The room between a section's title and its first row. */
internal val NX_SECTION_GAP = 8.dp

/** The title over a group of rows on a page or a panel: small spaced capitals in the quiet section grey. */
@Composable
internal fun NxSectionTitle(text: String, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val size = NxTextSizes.sectionTitle.pinned()
    Text(
        text.uppercase(), modifier, color = if (LocalOnPanel.current) colors.sectionHeaderOnPanel else colors.sectionHeader,
        fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = size,
        letterSpacing = 1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}
