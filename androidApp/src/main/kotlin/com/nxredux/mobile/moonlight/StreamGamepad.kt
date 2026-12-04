package com.nxredux.mobile.moonlight

import com.limelight.nvstream.input.ControllerPacket
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.PadEvent
import kotlin.math.roundToInt

/**
 * The app's on-screen pad as one controller for the PC: the NX buttons held and the sticks, sent whole on every change
 * ([SinkInput.gamepad]). A B X Y go by position (the Xbox layout: the bottom button is A), as a Switch pad does on a PC. MENU
 * is never the PC's: whoever draws the pad gives it its own job.
 */
internal class StreamGamepad(private val input: SinkInput) {
    private var buttons = 0
    private var leftX = 0f
    private var leftY = 0f
    private var rightX = 0f
    private var rightY = 0f
    private var leftTrigger = 0
    private var rightTrigger = 0

    fun onPad(e: PadEvent) {
        val down = e is PadEvent.Down
        when (e.button) {
            NxButton.L2 -> leftTrigger = if (down) 255 else 0
            NxButton.R2 -> rightTrigger = if (down) 255 else 0
            // the N64 skin's C buttons: the right stick pushed that way
            NxButton.C_UP -> rightY = if (down) -1f else 0f
            NxButton.C_DOWN -> rightY = if (down) 1f else 0f
            NxButton.C_LEFT -> rightX = if (down) -1f else 0f
            NxButton.C_RIGHT -> rightX = if (down) 1f else 0f
            else -> flag(e.button)?.let { buttons = if (down) buttons or it else buttons and it.inv() } ?: return
        }
        send()
    }

    /** x right, y down, -1..1 (the skin's stick). */
    fun leftStick(x: Float, y: Float) { leftX = x; leftY = y; send() }
    fun rightStick(x: Float, y: Float) { rightX = x; rightY = y; send() }

    /** Nothing held any more (the pad went away, or is the menu's again). */
    fun release() {
        if (buttons == 0 && leftX == 0f && leftY == 0f && rightX == 0f && rightY == 0f && leftTrigger == 0 && rightTrigger == 0) return
        buttons = 0; leftX = 0f; leftY = 0f; rightX = 0f; rightY = 0f; leftTrigger = 0; rightTrigger = 0
        send()
    }

    private fun send() = input.gamepad(buttons, stick(leftX), stick(-leftY), stick(rightX), stick(-rightY), leftTrigger, rightTrigger)

    private fun stick(v: Float) = (v.coerceIn(-1f, 1f) * 32767f).roundToInt()

    private fun flag(b: NxButton): Int? = when (b) {
        NxButton.UP -> ControllerPacket.UP_FLAG
        NxButton.DOWN -> ControllerPacket.DOWN_FLAG
        NxButton.LEFT -> ControllerPacket.LEFT_FLAG
        NxButton.RIGHT -> ControllerPacket.RIGHT_FLAG
        NxButton.B -> ControllerPacket.A_FLAG      // bottom
        NxButton.A -> ControllerPacket.B_FLAG      // right
        NxButton.Y -> ControllerPacket.X_FLAG      // left
        NxButton.X -> ControllerPacket.Y_FLAG      // top
        NxButton.L1 -> ControllerPacket.LB_FLAG
        NxButton.R1 -> ControllerPacket.RB_FLAG
        NxButton.START -> ControllerPacket.PLAY_FLAG
        NxButton.SELECT -> ControllerPacket.BACK_FLAG
        NxButton.HOME -> ControllerPacket.SPECIAL_BUTTON_FLAG
        NxButton.L3 -> ControllerPacket.LS_CLK_FLAG
        NxButton.R3 -> ControllerPacket.RS_CLK_FLAG
        else -> null
    }
}
