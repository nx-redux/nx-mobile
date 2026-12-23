package com.nxredux.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.keyboard.EntryFocus
import com.nxredux.mobile.ui.keyboard.LocalPromptKeyboard
import com.nxredux.mobile.ui.keyboard.NxEntryField
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.nxModalText

/**
 * NX-styled one-line text prompt (Rename, New collection): a text field in the shared modal frame that takes focus
 * and the soft keyboard on open. Done on the keyboard or A confirms [value] as the host holds it; B or the scrim cancels.
 * [buttonFocus]: the button the host's pad focus is on (0 OK, 1 Cancel), lit; -1 the field, none lit. [scrimDismisses]
 * false: a scrim tap does nothing. In the platform's field: [placeholder] shows dim while it is empty, and it takes
 * [maxLength] characters at most (0: any).
 */
@Composable
fun NxTextPrompt(
    title: String, value: String, onValueChange: (String) -> Unit, onConfirm: () -> Unit, onCancel: () -> Unit, buttonFocus: Int = -1,
    placeholder: String = "", maxLength: Int = 0, scrimDismisses: Boolean = true,
) {
    val keyboard = LocalPromptKeyboard.current
    keyboard.entry?.let { entry ->
        // The NX keyboard types: the field is drawn from its entry; its Done key confirms, a tap outside cancels.
        NxModal(
            caption = title, kind = ModalKind.PROMPT, actions = false, scrimDismisses = scrimDismisses, onButton = { keyboard.answer(if (it == NxButton.B) NxButton.B else NxButton.A) },
        ) {
            NxEntryField(
                entry.fields[0].value, entry.fields[0].password, entry.cursor, entry.focus == EntryFocus.Field, onTap = { keyboard.tapField(0) },
                placeholder = title.takeIf { LocalModalTight.current },
            )
        }
        return
    }
    if (keyboard.nx) return   // its entry is a frame away: never the platform's field in between
    val colors = LocalNxColors.current
    val focus = remember { FocusRequester() }
    // The field keeps its own cursor, starting at the end; a [value] the host changed itself (not an echo of our edit) re-seeds it.
    var field by rememberNxPromptField(value)
    LaunchedEffect(Unit) { focus.requestFocus() }
    NxModal(caption = title, kind = ModalKind.PROMPT, onButton = { if (it == NxButton.B) onCancel() else onConfirm() }, buttonFocus = buttonFocus, scrimDismisses = scrimDismisses) {
        BasicTextField(
            value = field,
            onValueChange = { new ->
                field = nxPromptEdit(field, new, maxLength)
                onValueChange(field.text)
            },
            singleLine = true,
            textStyle = TextStyle(color = colors.listText, fontFamily = LocalNxFont.current, fontSize = nxModalText()),
            cursorBrush = SolidColor(colors.listText),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onConfirm() }),
            // The one field, and always the one typed in: outlined as the NX keyboard's active field.
            modifier = Modifier.fillMaxWidth().focusRequester(focus).background(colors.fieldGround, RoundedCornerShape(12.dp))
                .border(2.dp, colors.inkOpen, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
            decorationBox = { text ->
                val name = placeholder.ifEmpty { if (LocalModalTight.current) title else "" }
                if (field.text.isEmpty() && name.isNotEmpty()) {
                    Text(name, color = colors.hint, fontFamily = LocalNxFont.current, fontSize = nxModalText(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                text()
            },
        )
    }
}

/**
 * The prompt's field after the edit [new] of [old]: on one line, and [maxLength] characters at most (0: any). What goes
 * over comes off the end of the text just put in, before the cursor, never off the text that was there.
 */
internal fun nxPromptEdit(old: TextFieldValue, new: TextFieldValue, maxLength: Int = 0): TextFieldValue {
    val line = oneLine(new.text)
    val over = if (maxLength > 0) line.length - maxLength else 0
    // A text already too long may still be shortened.
    if (over <= 0 || line.length < old.text.length) return if (line == new.text) new else new.copy(text = line)
    val end = oneLine(new.text.take(new.selection.max)).length
    val start = old.text.commonPrefixWith(line).length.coerceAtMost(end)
    val cut = (end - over).coerceAtLeast(start)
    val text = line.removeRange(cut, end)
    // Nothing of it fits: the field as it was, the keyboard's word in progress with it.
    return if (text == old.text || text.length > maxLength) old else TextFieldValue(text, TextRange(cut))
}

private fun oneLine(text: String): String = text.filter { it != '\n' && it != '\r' && it != '\t' }

/**
 * Whether a prompt field showing [fieldText] re-seeds from the host's [value], [last] being the value it last saw: only
 * when [value] itself moved and is not the field's own text. A host lagging a keystroke behind (still holding the old
 * text while the field already has the new one) is not a change, so typing is never undone.
 */
internal fun nxPromptReseeds(fieldText: String, last: String, value: String): Boolean = value != last && value != fieldText

/**
 * A prompt field's own state (text and cursor, starting at the end of [value]), re-seeded per [nxPromptReseeds]. The
 * last seen value is recorded once the composition applies, so a discarded composition re-seeds again.
 */
@Composable
internal fun rememberNxPromptField(value: String): MutableState<TextFieldValue> {
    val field = remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val last = remember { arrayOf(value) }
    if (nxPromptReseeds(field.value.text, last[0], value)) field.value = TextFieldValue(value, TextRange(value.length))
    SideEffect { last[0] = value }
    return field
}
