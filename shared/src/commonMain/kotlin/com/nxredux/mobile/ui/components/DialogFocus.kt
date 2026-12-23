package com.nxredux.mobile.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.nxredux.mobile.ui.pad.NxButton

/**
 * The pad's place among an open dialog's buttons ([NxDialog]): 0 the confirm (A's, where every dialog opens), 1 the
 * cancel (an info dialog has the one). A dialog registers while it shows ([opened], [closed]); the host runs each press through
 * [press] first, so the dialog has the focus alone and every screen's own A and B handling serves it unchanged. UP and
 * DOWN are the text's of the dialog in front, a step each: a text taller than its card is read with the pad wherever
 * the dialog is shown from.
 */
class DialogFocus {
    /** One open dialog, as [opened] registered it: what [closed] takes back. */
    class Shown internal constructor(internal val buttons: Int, internal val check: Boolean, internal val scroll: (Int) -> Unit)

    // The open dialogs, newest last (its buttons and checkbox are the ones the pad has): one closing over another hands its X back.
    private val shown = mutableStateListOf<Shown>()
    /** A dialog is open: the screen under it hears only what [press] passes on. */
    val isOpen: Boolean get() = shown.isNotEmpty()
    /** The lit button: 0 the confirm, 1 the cancel. */
    var index by mutableIntStateOf(0)
        private set

    /** A dialog with [count] buttons shows; [check]: X passes, for its checkbox; [scroll]: its text's step for an UP (-1) or a DOWN (+1). */
    fun opened(count: Int = 2, check: Boolean = false, scroll: (Int) -> Unit = {}): Shown = Shown(count, check, scroll).also { shown += it; index = 0 }
    /** [dialog] went: its own entry, whichever of the open ones it was. */
    fun closed(dialog: Shown) { shown.remove(dialog); index = 0 }

    /** A tap on the confirm: it lights, so the A it sends confirms even where the pad had lit the cancel. */
    fun lightConfirm() { index = 0 }

    /** [button] as the screen under an open dialog should hear it (null: the dialog took it, [dialogFocusPress]); unchanged with none open. */
    fun press(button: NxButton): NxButton? {
        val top = shown.lastOrNull() ?: return button
        if (button == NxButton.UP) top.scroll(-1) else if (button == NxButton.DOWN) top.scroll(1)
        val (next, out) = dialogFocusPress(index, button, top.buttons, top.check)
        index = next
        return out
    }
}

/**
 * A press on a two-button dialog lit at [index], the dialog having the focus alone: LEFT and RIGHT move the light, A on
 * the cancel is B, B passes; X passes only for one with a [check]box; every other button is taken (null), UP and DOWN
 * too (the dialog's own text scrolls by them, [DialogFocus.press]), so nothing under the dialog moves. Returns the new
 * index and the button to pass on.
 */
internal fun dialogFocusPress(index: Int, button: NxButton, count: Int = 2, check: Boolean = false): Pair<Int, NxButton?> = when (button) {
    NxButton.LEFT -> 0 to null
    NxButton.RIGHT -> (count - 1).coerceIn(0, 1) to null
    NxButton.A -> index to (if (index == 1) NxButton.B else NxButton.A)
    NxButton.B -> index to NxButton.B
    NxButton.X -> index to button.takeIf { check }
    else -> index to null
}

/** The launcher's [DialogFocus] ([com.nxredux.mobile.ui.AppState.dialogFocus]); null where no host runs presses through one. */
val LocalDialogFocus = staticCompositionLocalOf<DialogFocus?> { null }
