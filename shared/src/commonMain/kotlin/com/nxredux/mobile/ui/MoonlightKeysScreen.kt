package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.moonlight.MacroParse
import com.nxredux.mobile.moonlight.MacroScript
import com.nxredux.mobile.moonlight.PadButton
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nav_icon_add
import com.nxredux.mobile.shared.res.nav_icon_key
import com.nxredux.mobile.ui.nx.*

/** A button's second line: its script as typed, or what is wrong with it (then in the warning tone). */
internal fun moonlightKeysLine(button: PadButton): MoonlightLine {
    val error = (MacroScript.parse(button.script) as? MacroParse.Error)?.message
    return if (error != null) MoonlightLine(error, NxTone.WARNING) else MoonlightLine(button.script.replace('\n', ' '), NxTone.DIM)
}

/**
 * Tools → Moonlight → Bottom screen: the buttons of the bottom screen's Keys tab as a list, then Add. While a stream
 * runs on a dual-screen handheld or a half-folded phone, the second screen (or the lower half) is a trackpad and these
 * buttons; here is where they are made.
 */
@Composable
fun MoonlightKeysScreen(
    screen: Screen.MoonlightKeys, selectedIndex: Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit,
    onModalSelect: (Int) -> Unit, onDraft: (String) -> Unit, modifier: Modifier = Modifier, onHint: (NxButton) -> Unit,
) {
    val onAdd = selectedIndex >= screen.buttons.size
    NxRichListBody(
        title = subPageTitle(ToolKind.MOONLIGHT, "Bottom screen"),
        rows = remember(screen.buttons) {   // not per d-pad move
            screen.buttons.map { b ->
                val line = moonlightKeysLine(b)
                NxRichRow(b.label, line.text, subtitleTone = line.tone, placeholder = Res.drawable.nav_icon_key)
            } + NxRichRow("Add button", "Keys or a macro", placeholder = Res.drawable.nav_icon_add)
        },
        selectedIndex = selectedIndex,
        hints = buildList {
            add(Hint(NxButton.A, if (onAdd) "Add" else "Edit"))
            add(Hint(NxButton.MENU, "Options"))
            if (!onAdd) add(Hint(NxButton.X, "Add"))
            add(Hint(NxButton.Y, "Help"))
            add(Hint(NxButton.B, "Back"))
        },
        onSelect = onSelect, onOpen = onOpen, modifier = modifier, onHint = onHint,
        onLongPress = { i -> onSelect(i); onHint(NxButton.MENU) },
    )
    MoonlightKeysModalLayer(screen, onModalSelect, onDraft, onHint)
}

@Composable
private fun MoonlightKeysModalLayer(screen: Screen.MoonlightKeys, onModalSelect: (Int) -> Unit, onDraft: (String) -> Unit, onHint: (NxButton) -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    when (val m = screen.modal) {
        null -> Unit
        is MoonlightKeysModal.Menu -> MoonlightModalList(
            screen.buttons.getOrNull(m.position)?.label ?: "Bottom screen", m.actions.map { it.label }, m.index, onHint, onModalSelect,
        )
        is MoonlightKeysModal.Edit -> NxTextPrompt(m.title, m.draft, onDraft, onConfirm = { onHint(NxButton.A) }, onCancel = { onHint(NxButton.B) })
        is MoonlightKeysModal.Confirm -> when (m.what) {
            MoonlightKeysConfirm.DELETE -> NxDialog(
                "Delete button", "Delete ${screen.buttons.getOrNull(m.position)?.label.orEmpty()}?",
                onConfirm = { onHint(NxButton.A) }, confirmLabel = "Delete", onCancel = { onHint(NxButton.B) },
            )
            MoonlightKeysConfirm.RESET -> NxDialog(
                "Reset buttons", "Your buttons and macros are replaced by the ones Moonlight starts with.",
                onConfirm = { onHint(NxButton.A) }, confirmLabel = "Reset", onCancel = { onHint(NxButton.B) },
            )
        }
        MoonlightKeysModal.Help -> NxModal(caption = "Keys and macros", kind = ModalKind.INFO, onButton = onHint) {
            MOONLIGHT_KEYS_HELP.forEach { (label, value) ->
                Text(if (label.isEmpty()) value else "$label: $value", color = colors.listText, fontFamily = font, fontSize = nxDialogBody(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
