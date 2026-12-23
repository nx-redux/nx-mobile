package com.nxredux.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.pinned

private val MARK_DISC = 22.dp

/**
 * A page's note in an alert box under its title, above its rows (Settings → Library → Saves): a "!" badge and [text]
 * in the warning colour's tint, at the list's inset.
 */
@Composable
fun NxBanner(text: String, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.fillMaxWidth().padding(start = nxListInset(), end = nxListInset(), top = 8.dp, bottom = 20.dp)   // more room under it, before the rows
            .background(colors.warning.copy(alpha = 0.12f), shape).border(1.dp, colors.warning.copy(alpha = 0.45f), shape)   // role: the warning banner's tint and ring
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(MARK_DISC).background(colors.warning, CircleShape), contentAlignment = Alignment.Center) {
            Text("!", color = colors.background, fontFamily = LocalNxFont.current, fontWeight = FontWeight.Bold, fontSize = NxTextSizes.badge(MARK_DISC).pinned())
        }
        Text(text, color = colors.listText, fontFamily = LocalNxFont.current, fontSize = NxTextSizes.notice)
    }
}
