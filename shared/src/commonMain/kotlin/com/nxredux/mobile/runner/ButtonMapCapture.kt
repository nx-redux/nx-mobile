package com.nxredux.mobile.runner

import com.nxredux.mobile.shortcuts.KeyCodes
import com.nxredux.mobile.shortcuts.ShortcutCapture

/** How a Button Mapping press-to-bind ended: [Bound] to a physical key, [Refused], or [Cancelled]. */
sealed interface MapCaptureResult {
    data class Bound(val job: MapKey, val key: MapKey) : MapCaptureResult
    data object Refused : MapCaptureResult
    data object Cancelled : MapCaptureResult
}

/**
 * Press-to-bind for Button Mapping, shared by the in-game menu and Emulator / Game Settings.
 * A physical key that [ButtonMap.binds] for the console binds [waiting]; Back cancels (B is a key to bind);
 * any other non-system key sets [refused] and keeps waiting. Keys pressed since [start] keep their releases
 * swallowed ([takes]) so releases after bind or cancel never reach the menu underneath.
 */
class ButtonMapCapture {
    var waiting: MapKey? = null
        private set
    var refused: Boolean = false
        private set
    private val held = HashSet<Int>()

    fun start(job: MapKey) {
        waiting = job
        refused = false
    }

    fun cancel() {
        waiting = null
        refused = false
    }

    fun reset() {
        cancel()
        held.clear()
    }

    fun takes(keyCode: Int, down: Boolean): Boolean =
        keyCode !in ShortcutCapture.SYSTEM && (keyCode in held || (down && waiting != null))

    fun onKey(keyCode: Int, down: Boolean, tag: String): MapCaptureResult? {
        if (!down) {
            held.remove(keyCode)
            return null
        }
        held += keyCode
        val job = waiting ?: return null
        if (keyCode == KeyCodes.BACK) {
            cancel()
            return MapCaptureResult.Cancelled
        }
        val physical = MapKey.ofKeyCode(keyCode)?.takeIf { ButtonMap.binds(tag, it) }
        if (physical == null) {
            refused = true
            return MapCaptureResult.Refused
        }
        cancel()
        return MapCaptureResult.Bound(job, physical)
    }

    companion object {
        const val LABEL = "Button Mapping"
        const val RESET_LABEL = "Reset to default"
        const val CAPTURE_LINE = "Press Back to cancel"

        fun pickNote(tag: String): String {
            val keys = MapKey.PHYSICAL.filter { ButtonMap.binds(tag, it) }.map { it.label }
            return "Pick ${keys.dropLast(1).joinToString(", ")} or ${keys.last()}"
        }

        fun refusedLine(tag: String): String = "${pickNote(tag)}. Back cancels."
    }
}
