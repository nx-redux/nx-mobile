package com.nxredux.mobile.runner

import android.app.AlertDialog
import android.content.DialogInterface
import android.os.Build
import android.text.InputFilter
import android.view.KeyEvent
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.window.OnBackInvokedDispatcher
import com.nxredux.mobile.ui.components.NotificationQueue
import com.nxredux.mobile.ui.pad.NxButton
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.CompletableDeferred

/**
 * The game screen's platform dialogs: the could-not-start dialog, a notice the launch waits on, and the text box for a
 * core's own text entry. Main thread.
 */
internal class GameDialogs(private val host: GameScreenHost, private val input: GameInputRouter) {
    private val activity get() = host.activity

    /** The could-not-start dialog ([GameActivity.fail]): it only leaves by finishing the screen. */
    fun showFailure(title: String, message: String) {
        // A controller's A only focuses the button (Android clicks on ENTER): A, B and BACK leave ([releaseKeyListener]).
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton("Back") { _, _ -> activity.finish() }
            .setOnKeyListener(releaseKeyListener(back = true) { dialog, _ -> dialog.dismiss(); activity.finish() })
            .show()
            .also { dialog ->
                // Android 16+ (targetSdk 36) sends Back to the dialog's callbacks, not its key listener: leave the same way.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) dialog.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_OVERLAY,
                ) { dialog.dismiss(); activity.finish() }
            }
    }

    /**
     * A dialog's controller keys: A or B (and BACK with [back]) act on release, given the button (null for BACK). A
     * release needs its press here first, so a button held from the game as the dialog opens does not act unseen.
     */
    private fun releaseKeyListener(back: Boolean, onRelease: (DialogInterface, NxButton?) -> Unit): DialogInterface.OnKeyListener {
        var pressed = -1
        return DialogInterface.OnKeyListener { dialog, keyCode, event ->
            val button = PadKeymap.buttonFor(keyCode).takeIf { it == NxButton.A || it == NxButton.B }
            if (button == null && !(back && keyCode == KeyEvent.KEYCODE_BACK)) return@OnKeyListener false
            when (event.action) {
                KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) pressed = keyCode
                KeyEvent.ACTION_UP -> if (pressed == keyCode) onRelease(dialog, button)
            }
            true
        }
    }

    /** A one-button notice the launch waits on; false when it was not shown. A controller's A or B leaves ([releaseKeyListener]). */
    suspend fun confirmNotice(message: String): Boolean {
        if (activity.isFinishing || activity.isDestroyed) return false
        val answered = CompletableDeferred<Unit>()
        val dialog = AlertDialog.Builder(activity)
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton("OK") { _, _ -> answered.complete(Unit) }
            .setOnKeyListener(releaseKeyListener(back = true) { dialog, _ -> dialog.dismiss(); answered.complete(Unit) })
            .setOnDismissListener { answered.complete(Unit) }
            .show()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) dialog.onBackInvokedDispatcher.registerOnBackInvokedCallback(
            OnBackInvokedDispatcher.PRIORITY_OVERLAY,
        ) { dialog.dismiss() }
        try { answered.await() } finally { if (dialog.isShowing) dialog.dismiss() }
        return true
    }

    /** The core's text entry open now (its box may be down, after Cancel); null: none. */
    private var coreTextInput: GLRetroView.TextInput? = null
    private var coreTextBox: AlertDialog? = null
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
     * back. A controller's A answers OK and B cancels ([releaseKeyListener]).
     */
    private fun showCoreTextBox(t: GLRetroView.TextInput) {
        if (activity.isFinishing || activity.isDestroyed) return
        val field = EditText(activity).apply {
            setSingleLine(true)
            setText(t.text)
            setSelection(text.length)
            if (t.name.isNotEmpty()) hint = t.name
            imeOptions = EditorInfo.IME_ACTION_DONE
            if (t.maxLength > 0) filters = arrayOf(InputFilter.LengthFilter(t.maxLength))
        }
        val pad = (20 * activity.resources.displayMetrics.density).toInt()
        val frame = FrameLayout(activity).apply { setPadding(pad, pad / 2, pad, 0); addView(field) }
        var settled = false
        lateinit var dialog: AlertDialog
        val answer = { ok: Boolean ->
            if (!settled) {
                settled = true
                if (coreTextBox === dialog) coreTextBox = null
                dialog.dismiss()
                if (ok) {
                    val keys = CoreTextInput.keys(t.text, CoreTextInput.answer(field.text.toString(), t.name, t.maxLength))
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
        field.setOnEditorActionListener { _, action, _ -> (action == EditorInfo.IME_ACTION_DONE).also { if (it) answer(true) } }
        dialog = AlertDialog.Builder(activity)
            .setTitle("Keyboard")
            .setView(frame)
            .setPositiveButton("OK") { _, _ -> answer(true) }
            .setNegativeButton("Cancel") { _, _ -> answer(false) }
            .setOnCancelListener { answer(false) }
            .setOnKeyListener(releaseKeyListener(back = false) { _, button -> answer(button == NxButton.A) })
            .create()
        dialog.setCanceledOnTouchOutside(false)
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        coreTextBox = dialog
        // The box takes key focus mid-press (a game opens its keyboard on A's press): the release would not reach the core.
        input.releaseAllGameInput()
        dialog.show()
        field.requestFocus()
    }

    private companion object {
        /** After the core text box's Cancel: the game's keyboard is still waiting. */
        const val CORE_TEXT_CANCELLED = "The game's keyboard is still open. Start on the pad answers with the account's name."
    }
}
