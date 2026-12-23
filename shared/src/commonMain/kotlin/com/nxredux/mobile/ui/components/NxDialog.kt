package com.nxredux.mobile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.LocalNxFontWeights
import com.nxredux.mobile.ui.theme.nxDialogBody

/**
 * A confirm (with [onCancel]: B cancels, A confirms) or an info dialog (A or a scrim tap dismisses), in the shared modal
 * frame. [scrimDismisses] false: a scrim tap does nothing (an answer the user must choose). [buttonFocus]: the button the
 * caller's pad focus is on, lit; null: the host's ([DialogFocus]: LEFT and RIGHT move it, A on Cancel cancels, UP and
 * DOWN scroll a text taller than the room, [NxModal]), else the first (the confirm, A's). [check]: a checkbox under the
 * text, which the host toggles on X.
 */
@Composable
fun NxDialog(
    title: String?, text: String, onConfirm: () -> Unit, confirmLabel: String = "OK", onCancel: (() -> Unit)? = null, cancelLabel: String = "Cancel",
    scrimDismisses: Boolean = true, buttonFocus: Int? = null, check: DialogCheck? = null,
) {
    val colors = LocalNxColors.current
    // The dialog registers with the host's pad focus ([LocalDialogFocus]) while it shows, unless the caller lights its own.
    // One fading out after its host closed it has let go of the pad.
    val focus = LocalDialogFocus.current?.takeIf { buttonFocus == null }
    val host = focus?.takeIf { !LocalOverlayLeaving.current }
    // The button it last lit: a dialog fading out keeps it, the host's focus being gone by then.
    val lit = remember { intArrayOf(0) }
    if (host != null) lit[0] = host.index
    val count = if (onCancel != null) 2 else 1
    val checks = check != null
    val scroll = remember { ScrollPresses() }
    if (host != null) DisposableEffect(host, count, checks) { val shown = host.opened(count, checks, scroll::step); onDispose { host.closed(shown) } }
    NxModal(
        caption = title, kind = if (onCancel != null) ModalKind.CONFIRM else ModalKind.INFO, confirmLabel = confirmLabel, cancelLabel = cancelLabel, scrimDismisses = scrimDismisses,
        // One fading out keeps its Scroll word, as it keeps its light.
        scrollSteps = scroll.steps.takeIf { focus != null }, buttonFocus = buttonFocus ?: lit[0],
        onButton = { if (it == NxButton.B) onCancel?.invoke() else { host?.lightConfirm(); onConfirm() } },
    ) {
        Text(text, color = colors.listText, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal, fontSize = nxDialogBody())   // Regular, as a Settings row's description
        check?.let { DialogCheckRow(it) }
    }
}

/** A tick in [ink] across this square: a checkbox's, a badge's. */
internal fun DrawScope.drawNxTick(ink: Color) {
    val w = size.width
    val tick = Path().apply { moveTo(w * 0.24f, w * 0.52f); lineTo(w * 0.42f, w * 0.70f); lineTo(w * 0.77f, w * 0.32f) }
    drawPath(tick, ink, style = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A dialog's checkbox: [label], ticked when [checked]; a tap (or X, routed by the host) calls [onToggle]. */
data class DialogCheck(val label: String, val checked: Boolean, val onToggle: () -> Unit)

@Composable
private fun DialogCheckRow(check: DialogCheck) {
    val colors = LocalNxColors.current
    Row(
        Modifier.padding(top = 14.dp).clip(RoundedCornerShape(6.dp)).nxPress(check.onToggle).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(
            Modifier.size(20.dp).clip(RoundedCornerShape(4.dp))
                .then(if (check.checked) Modifier.background(colors.accent) else Modifier.border(2.dp, colors.listText, RoundedCornerShape(4.dp))),
        ) {
            if (check.checked) {
                drawNxTick(colors.onAccent)
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(check.label, color = colors.listText, fontFamily = LocalNxFont.current, fontSize = nxDialogBody())
        if (LocalFooterMode.current == FooterMode.HINTS) {
            Spacer(Modifier.width(8.dp))
            NxButtonGlyph(NxButton.X, 20.dp)
        }
    }
}

/**
 * A choice among [choices], side by side on the panel under the card ([NxModalActionRow]: the first the accent's, the
 * rest outlined) in the shared modal frame: a tap on one calls [onChoose] with its index, a tap on the scrim (or B)
 * [onCancel]. [selected] is the one the pad is on (its ring), held by the caller so a pad-driven host moves it with its
 * own input (LEFT/RIGHT or UP/DOWN, A [onChoose]); a menu, it has no hints. [text], when not blank, is the card's.
 */
@Composable
fun NxChoiceDialog(title: String, text: String, choices: List<String>, selected: Int, onChoose: (Int) -> Unit, onCancel: () -> Unit) {
    val colors = LocalNxColors.current
    NxModal(
        caption = title, kind = ModalKind.MENU,
        onButton = { if (it == NxButton.B) onCancel() else if (it == NxButton.A && selected in choices.indices) onChoose(selected) },
        below = { NxModalActionRow(choices, selected, onPress = onChoose) },
    ) {
        if (text.isNotBlank()) Text(text, color = colors.listText, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal, fontSize = nxDialogBody())
    }
}
