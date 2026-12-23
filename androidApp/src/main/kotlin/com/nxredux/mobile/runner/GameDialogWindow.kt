package com.nxredux.mobile.runner

import android.content.DialogInterface
import android.os.Build
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.activity.addCallback
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import com.nxredux.mobile.R
import com.nxredux.mobile.ui.pad.NxButton

/**
 * One of the app's modals ([content]) in a window of its own over the whole game screen: every key goes to it, never the
 * game, and it needs no game view under it (a launch that failed has none). [onBack]: Back, as a key or a gesture, and
 * a keyboard's Escape.
 */
internal class GameDialogWindow(
    activity: ComponentActivity, onBack: () -> Unit, keys: DialogInterface.OnKeyListener, content: @Composable () -> Unit,
) {
    private val dialog = ComponentDialog(activity, R.style.Theme_NxMobile_Modal).apply {
        setContentView(ComposeView(activity).apply { setContent(content) })
        setOnKeyListener(keys)
        onBackPressedDispatcher.addCallback(this) { onBack() }
        setOnCancelListener { onBack() }   // a keyboard's Escape: Android 15+ cancels the window without asking Back
    }

    /** [typed]: the modal has a text field, the phone's keyboard up with it. */
    fun show(typed: Boolean = false) {
        dialog.window?.let { w ->
            w.goImmersive()
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) w.attributes = w.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            // Resize: before Android 11 the keyboard's height reaches the modal only this way.
            @Suppress("DEPRECATION")
            if (typed) w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dialog.show()
    }

    fun dismiss() = dialog.dismiss()
}

/**
 * A dialog's keys: a controller's A and B act on release ([onRelease]). A release needs its press here first, so a button
 * held from the game as the dialog opens does not act unseen. [onDirection]: the d-pad's presses, repeats too, a
 * keyboard's Enter and a remote's centre then being A; null leaves all of them to the content (a text field's).
 */
internal class DialogKeys(private val onDirection: ((NxButton) -> Unit)? = null, private val onRelease: (NxButton) -> Unit) : DialogInterface.OnKeyListener {
    private var pressed = -1

    override fun onKey(dialog: DialogInterface?, keyCode: Int, event: KeyEvent): Boolean = key(keyCode, event.action, event.repeatCount)

    fun key(keyCode: Int, action: Int, repeat: Int): Boolean {
        val enter = keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER
        when (val button = if (enter && onDirection != null) NxButton.A else PadKeymap.buttonFor(keyCode)) {
            NxButton.A, NxButton.B ->
                if (action == KeyEvent.ACTION_DOWN && repeat == 0) pressed = keyCode
                else if (action == KeyEvent.ACTION_UP && pressed == keyCode) onRelease(button)
            NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT -> {
                if (onDirection == null) return false
                if (action == KeyEvent.ACTION_DOWN) onDirection.invoke(button)
            }
            else -> return false
        }
        return true
    }
}
