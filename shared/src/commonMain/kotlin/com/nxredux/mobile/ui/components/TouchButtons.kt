package com.nxredux.mobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.pad.NxButton

/** A touch-only screen ([FooterMode.BUTTONS]): no controller, no on-screen pad, no hint bar. */
@Composable
fun touchOnly(): Boolean = LocalFooterMode.current == FooterMode.BUTTONS

/** An empty state's hints as buttons on touch: all but B Back (Android's back), A filled. */
fun emptyStateButtons(hints: List<Hint>): List<FooterAction> =
    hints.filterNot { it.button == NxButton.B && it.label == "Back" }.map { FooterAction(it.button, it.label, primary = it.button == NxButton.A) }

/** [actions] as pill buttons ([NxPillButton]), 8 dp apart; a tap sends the action's button. */
@Composable
fun NxTouchButtons(
    actions: List<FooterAction>, onHint: (NxButton) -> Unit, modifier: Modifier = Modifier,
    alignment: Alignment.Horizontal = Alignment.CenterHorizontally,
) {
    if (actions.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp, alignment), verticalAlignment = Alignment.CenterVertically) {
        actions.forEach { a ->
            NxPillButton(a.label, if (a.primary) NxPillWeight.MAIN else NxPillWeight.SECOND, padding = TouchButtonPad) { onHint(a.button) }
        }
    }
}

/** Each side of a touch page's button's word: wider than a modal's, whose buttons share the panel's width. */
private val TouchButtonPad = PaddingValues(horizontal = 18.dp)
