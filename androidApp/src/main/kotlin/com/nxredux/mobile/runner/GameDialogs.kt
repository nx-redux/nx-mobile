package com.nxredux.mobile.runner

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nxredux.mobile.KeyboardWithoutPage
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.ui.components.DialogFocus
import com.nxredux.mobile.ui.components.LocalDialogFocus
import com.nxredux.mobile.ui.components.LocalFooterMode
import com.nxredux.mobile.ui.components.NotificationQueue
import com.nxredux.mobile.ui.components.NxDialog
import com.nxredux.mobile.ui.components.NxTextPrompt
import com.nxredux.mobile.ui.components.footerModeFor
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.NxTheme
import com.nxredux.mobile.ui.theme.nxColorsFor
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.CompletableDeferred

/** What [GameDialogs] needs from [GameActivity]: the settings its modals take their accent from. */
internal interface GameDialogsHost : GameScreenHost {
    val settings: AndroidAppSettings
}

/**
 * The game screen's modals, each in its own window ([GameDialogWindow]): the could-not-start dialog, a notice the launch
 * waits on, and the text box for a core's own text entry. Main thread.
 */
internal class GameDialogs(private val host: GameDialogsHost, private val input: GameInputRouter, private val padLayout: PadLayoutController) {
    private val activity get() = host.activity

    /** The could-not-start dialog ([GameActivity.fail]): it only leaves by finishing the screen. */
    fun showFailure(title: String, message: String) {
        lateinit var window: GameDialogWindow
        window = messageWindow(title, message, "Back") { window.dismiss(); activity.finish() }
        window.show()
    }

    /** A one-button notice the launch waits on; false when it was not shown. */
    suspend fun confirmNotice(message: String): Boolean {
        if (activity.isFinishing || activity.isDestroyed) return false
        val answered = CompletableDeferred<Unit>()
        val window = messageWindow(null, message, "OK") { answered.complete(Unit) }
        window.show()
        try { answered.await() } finally { window.dismiss() }
        return true
    }

    /**
     * The resume point holds another save than the game's save file ([SaveSession]): true to resume with the state's,
     * false to start from the file's. The save file is the lit choice, A's and Back's: a press carried over from the
     * launch never replaces a save. False when the screen is going and it was not shown.
     */
    suspend fun askResumeSave(): Boolean {
        if (activity.isFinishing || activity.isDestroyed) return false
        val resume = CompletableDeferred<Boolean>()
        val focus = DialogFocus()
        val keys = DialogKeys(onDirection = { focus.press(it) }) { resume.complete(focus.press(it) == NxButton.B) }
        val window = GameDialogWindow(activity, onBack = { resume.complete(false) }, keys = keys) {
            Themed {
                CompositionLocalProvider(LocalDialogFocus provides focus) {
                    NxDialog(
                        RESUME_SAVE_TITLE, RESUME_SAVE_TEXT, onConfirm = { resume.complete(false) }, confirmLabel = RESUME_SAVE_FILE,
                        onCancel = { resume.complete(true) }, cancelLabel = RESUME_SAVE_STATE, scrimDismisses = false,
                    )
                }
            }
        }
        window.show()
        try { return resume.await() } finally { window.dismiss() }
    }

    /** A message with the one button [label]: a tap on it, a controller's A or B, and Back all [onClose]. */
    private fun messageWindow(title: String?, message: String, label: String, onClose: () -> Unit): GameDialogWindow {
        val focus = DialogFocus()
        return GameDialogWindow(activity, onBack = onClose, keys = DialogKeys(onDirection = { focus.press(it) }) { onClose() }) {
            Themed {
                CompositionLocalProvider(LocalDialogFocus provides focus) {
                    NxDialog(title, message, onConfirm = onClose, confirmLabel = label, scrimDismisses = false)
                }
            }
        }
    }

    /** The menu's colours; the pad's ring only with a controller, the on-screen pad being under the window. */
    @Composable
    private fun Themed(content: @Composable () -> Unit) = NxTheme(nxColorsFor(host.settings.accent, host.settings.secondaryAccent)) {
        CompositionLocalProvider(LocalFooterMode provides footerModeFor(padLayout.controllerConnected.value, padVisible = false), content = content)
    }

    /** The core's text entry open now (its box may be down, after Cancel); null: none. */
    private var coreTextInput: GLRetroView.TextInput? = null
    private var coreTextBox: GameDialogWindow? = null
    /** The notice after the box's Cancel; -1: none up. */
    private var coreTextNotice = -1L

    /** The core's text entry opened or closed: its box comes up, or goes with it (answered elsewhere, as by Start). */
    fun onCoreTextInput(t: GLRetroView.TextInput) {
        coreTextInput = t.takeIf { it.open }
        coreTextBox?.let { coreTextBox = null; it.dismiss() }
        dropCoreTextNotice()
        if (t.open) showCoreTextBox(t)
    }

    private fun dropCoreTextNotice() {
        if (coreTextNotice >= 0) input.onNoticeDismiss(coreTextNotice)
        coreTextNotice = -1L
    }

    /**
     * The text box for the core's open entry: OK types the answer into the core ([CoreTextInput]: the account's name with
     * nothing typed); Cancel leaves the game's keyboard open, its Start still answering, with a notice to bring the box
     * back. A controller's A answers OK and B cancels.
     */
    private fun showCoreTextBox(t: GLRetroView.TextInput) {
        if (activity.isFinishing || activity.isDestroyed) return
        var typed by mutableStateOf(t.text)
        var settled = false
        lateinit var window: GameDialogWindow
        val answer = { ok: Boolean ->
            if (!settled) {
                settled = true
                if (coreTextBox === window) coreTextBox = null
                window.dismiss()
                if (ok) {
                    val keys = CoreTextInput.keys(t.text, CoreTextInput.answer(typed, t.name, t.maxLength))
                    host.retroView?.sendKeyboardKeys(keys.map { it.keycode }.toIntArray(), keys.map { it.character }.toIntArray())
                } else {
                    // Up until the keyboard is answered (Start in the game), the box is back, or it is closed.
                    coreTextNotice = input.showNotice(CORE_TEXT_CANCELLED, NotificationQueue.UNTIL_CLOSED, "Type") {
                        coreTextNotice = -1L
                        coreTextInput?.takeIf { coreTextBox == null }?.let(::showCoreTextBox)
                    }
                }
            }
        }
        window = GameDialogWindow(activity, onBack = { answer(false) }, keys = DialogKeys { answer(it == NxButton.A) }) {
            Themed {
                KeyboardWithoutPage {
                    NxTextPrompt(
                        "Keyboard", typed, { typed = it }, onConfirm = { answer(true) }, onCancel = { answer(false) },
                        placeholder = t.name, maxLength = t.maxLength, scrimDismisses = false,
                    )
                }
            }
        }
        coreTextBox = window
        // The box takes key focus mid-press (a game opens its keyboard on A's press): the release would not reach the core.
        input.releaseAllGameInput()
        window.show(typed = true)
    }

    private companion object {
        const val RESUME_SAVE_TITLE = "Older save in the resume point"
        const val RESUME_SAVE_TEXT = "This resume point holds an older save than the game's own. Start from the game's save, or resume anyway and replace it."
        const val RESUME_SAVE_FILE = "Game's save"
        const val RESUME_SAVE_STATE = "Resume anyway"
        /** After the core text box's Cancel: the game's keyboard is still waiting. */
        const val CORE_TEXT_CANCELLED = "The game's keyboard is still open. Start on the pad answers with the account's name."
    }
}
