package com.nxredux.mobile.moonlight

import android.view.ViewGroup
import android.widget.FrameLayout
import com.limelight.Game
import com.limelight.nvstream.input.ControllerPacket
import com.nxredux.mobile.options.FrontendSettings
import com.nxredux.mobile.runner.MIN_TOUCH_DP
import com.nxredux.mobile.runner.PadSkinPack
import com.nxredux.mobile.runner.PadSkinView
import com.nxredux.mobile.runner.bareLayout
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.PadVibration
import com.nxredux.mobile.skin.SkinChoice
import com.nxredux.mobile.skin.SkinVariant
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.PadEvent
import kotlin.math.roundToInt

/**
 * The NX pad over a stream held sideways, as it is over an emulator: the skin's bare buttons (the Wii Classic Controller's
 * set: stick or d-pad, A B X Y, L ZL ZR R, the right stick, - HOME +), see-through at Pad Opacity, in [PadSkinView]. They are
 * one controller for the PC ([StreamBridge.Sink.gamepad]); a touch off the buttons stays the stream's own. A B X Y go by
 * position (the Xbox layout: the bottom button is A), as a Switch pad does on a PC.
 */
internal class StreamPadOverlay(private val game: Game, private val pack: PadSkinPack, private val settings: AndroidAppSettings) {
    private var view: PadSkinView? = null
    private var buttons = 0
    private var leftX = 0f
    private var leftY = 0f
    private var rightX = 0f
    private var rightY = 0f
    private var leftTrigger = 0
    private var rightTrigger = 0

    val shown: Boolean get() = view != null

    fun show(root: ViewGroup) {
        if (view != null) return
        val v = PadSkinView(
            game, pack, ::onPad, { _, _ -> }, settings.padVibration != PadVibration.OFF,
            onResized = { root.post(::place) },
            onStick = { x, y -> leftX = x; leftY = y; send() },
            onCStick = { x, y -> rightX = x; rightY = y; send() },
            bare = true,
        )
        v.bareAlpha = FrontendSettings().padLandscapeAlpha
        view = v
        root.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        v.post(::place)
        game.setStockControllerHidden(true)
    }

    fun hide(root: ViewGroup) {
        val v = view ?: return
        view = null
        root.removeView(v)
        buttons = 0; leftX = 0f; leftY = 0f; rightX = 0f; rightY = 0f; leftTrigger = 0; rightTrigger = 0
        send()
        game.setStockControllerHidden(false)
    }

    /** The buttons laid out for the window as it is now: the closest layout, as the emulators' overlay places its own. */
    private fun place() {
        val v = view ?: return
        val w = v.width
        val h = v.height
        if (w <= 0 || h <= 0) return
        val dpi = game.resources.displayMetrics.densityDpi
        val tablet = minOf(w, h) / (dpi / 160f) >= 600f
        val placed = SkinChoice.placeClosest(
            pack.manifest, w, h, dpi, tablet, ds = false, picture = (16f / 9f * 240f) to 240f, foldable = false,
            variant = SkinVariant.WII_CLASSIC,
        ) ?: return
        v.placement = bareLayout(placed, emptyMap(), emptyMap(), w, h, game.resources.displayMetrics.density * MIN_TOUCH_DP).placement
    }

    private fun onPad(e: PadEvent) {
        val down = e is PadEvent.Down
        when (e.button) {
            NxButton.L2 -> leftTrigger = if (down) 255 else 0
            NxButton.R2 -> rightTrigger = if (down) 255 else 0
            NxButton.MENU -> { if (down) game.onBackPressedDispatcher.onBackPressed(); return }   // the stream's menu is the NX menu
            else -> flag(e.button)?.let { buttons = if (down) buttons or it else buttons and it.inv() }
        }
        send()
    }

    private fun send() {
        val sink = game.inputSink
        sink.gamepad(buttons, stick(leftX), stick(-leftY), stick(rightX), stick(-rightY), leftTrigger, rightTrigger)
    }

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
