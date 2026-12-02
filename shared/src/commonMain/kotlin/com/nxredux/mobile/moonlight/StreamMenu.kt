package com.nxredux.mobile.moonlight

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nxredux.mobile.ui.nx.NxButton

/** What a stream's own menu offers ([StreamMenuState]), in display order. */
enum class StreamMenuAction(val label: String) {
    /** The menu shuts: the pad is the PC's again. */
    RESUME("Back to stream"),
    /** The NX menu under the stream, which keeps running. */
    NX_MENU("NX menu"),
    /** This device leaves the stream; the app stays up on the PC, to resume. */
    DISCONNECT("Disconnect"),
    /** The app on the PC is closed. Asked twice ([StreamMenuState.confirming]): what is unsaved there is lost. */
    QUIT("Quit session"),
}

/**
 * A stream's menu, as a game's in-game menu: the Menu tab of the stream's panel ([com.nxredux.mobile.ui.nx.StreamPanel]),
 * under the picture, which keeps running. While it is [open] the pad is the menu's ([onButton]); MENU or B shuts it and the
 * pad is the PC's again. A chosen row shuts the menu and goes to [onAction] ([StreamMenuAction.RESUME] too: shut is all it asks).
 */
class StreamMenuState(actions: List<StreamMenuAction>, private val onAction: (StreamMenuAction) -> Unit) {
    var actions by mutableStateOf(actions)
    var open by mutableStateOf(false)
        private set
    /** The pad's row; null while only a finger has been on the menu (no row is lit). */
    var focus by mutableStateOf<Int?>(null)
        private set
    /** Quit session was chosen once: the next choice of it quits, anything else lets it go. */
    var confirming by mutableStateOf(false)
        private set

    /** [pad]: opened from a button, so the first row is lit. */
    fun open(pad: Boolean) {
        open = true
        focus = if (pad) 0 else null
        confirming = false
    }

    fun close() {
        open = false
        focus = null
        confirming = false
    }

    /** A press of the pad while the menu is open. */
    fun onButton(button: NxButton) {
        val last = actions.lastIndex
        if (last < 0) return close()
        fun move(by: Int) {
            focus = focus?.let { (it + by).takeIf { i -> i in 0..last } ?: it } ?: 0
            confirming = false
        }
        when (button) {
            NxButton.UP -> move(-COLUMNS)
            NxButton.DOWN -> move(COLUMNS)
            NxButton.LEFT -> move(-1)
            NxButton.RIGHT -> move(1)
            NxButton.A -> focus.let { if (it == null) move(0) else activate(it) }
            NxButton.B, NxButton.MENU -> close()
            else -> Unit
        }
    }

    /** A tap on row [index], or A on it. */
    fun activate(index: Int) {
        val action = actions.getOrNull(index) ?: return
        if (action == StreamMenuAction.QUIT && !confirming) { confirming = true; return }
        close()
        onAction(action)
    }

    /** What row [action] reads as: Quit session asks for its second press. */
    fun label(action: StreamMenuAction): String = if (action == StreamMenuAction.QUIT && confirming) QUIT_CONFIRM else action.label

    companion object {
        /** The rows are laid out this many to a line: UP and DOWN move by it. */
        const val COLUMNS = 2
        const val QUIT_CONFIRM = "Quit? Press again"
    }
}
