package com.nxredux.mobile.moonlight

import android.view.ViewGroup
import android.widget.FrameLayout
import com.limelight.Game
import com.nxredux.mobile.layout.DeviceTraits
import com.nxredux.mobile.runner.PadSkinPack
import com.nxredux.mobile.runner.PadSkinView
import com.nxredux.mobile.runner.SkinAction
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.PadVibration
import com.nxredux.mobile.skin.GlassScreen
import com.nxredux.mobile.skin.PlacedGlass
import com.nxredux.mobile.skin.SkinChoice
import com.nxredux.mobile.skin.SkinVariant
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.PadEvent

/**
 * A stream drawn as an emulator's game is: the NX device ([PadSkinView], the whole skin) round the picture, which takes the
 * skin's picture glass, and the skin's buttons as the PC's controller ([StreamGamepad]). The console's skin is the player's
 * choice ([variant]: the PlayStation's, the Classic Controller's...). Upright on a tablet-class window the skin is the fold
 * board, as a one-screen game's: the picture's screen above, the pad below round a second glass (the game panel's place: the
 * stream's trackpad and keys go there), split at the hinge while the phone is half-folded ([hinge]). [onGlass] says where the
 * two glasses are. A touch off the buttons stays the stream's own; MENU is [onMenu]'s, and while the stream's menu is open
 * ([menuOpen]) the buttons are the menu's ([onMenuPad]) and the sticks rest.
 */
internal class StreamSkin(
    private val game: Game,
    private val pack: PadSkinPack,
    private val settings: AndroidAppSettings,
    private val gamepad: StreamGamepad,
    private val variant: SkinVariant,
    /** The hinge's row in the window while the phone is half-folded, else null. */
    private val hinge: () -> Float?,
    /** The picture's glass and the panel's (null: the layout has none), or both null with the skin gone or none fitting. */
    private val onGlass: (PlacedGlass?, PlacedGlass?) -> Unit,
    private val onMenu: () -> Unit,
    private val menuOpen: () -> Boolean,
    private val onMenuPad: (NxButton) -> Unit,
) {
    private var view: PadSkinView? = null

    val shown: Boolean get() = view != null

    fun show(root: ViewGroup) {
        if (view != null) return
        val v = PadSkinView(
            game, pack, ::onPad, ::onAction, settings.padVibration != PadVibration.OFF,
            onResized = { root.post(::place) },
            onStick = { x, y -> if (!menuOpen()) gamepad.leftStick(x, y) },
            onCStick = { x, y -> if (!menuOpen()) gamepad.rightStick(x, y) },
        )
        view = v
        v.stripHidden = true   // the panel's glass has the stream's own controls: no save / load strip under it
        root.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        v.post(::place)
        game.setStockControllerHidden(true)
    }

    fun hide(root: ViewGroup) {
        val v = view ?: return
        view = null
        root.removeView(v)
        gamepad.release()
        game.setStockControllerHidden(false)
        onGlass(null, null)
    }

    /** The hinge came, went or moved: laid out again. */
    fun relayout() { view?.post(::place) }

    /** The skin laid out for the window as it is now, its glass shaped for the stream's picture. */
    private fun place() {
        val v = view ?: return
        val w = v.width
        val h = v.height
        if (w <= 0 || h <= 0) return
        val dpi = game.resources.displayMetrics.densityDpi
        val tablet = minOf(w, h) / (dpi / 160f) >= 600f
        val (sw, sh) = game.streamSize.let { it[0] to it[1] }
        val aspect = if (sw > 0 && sh > 0) sw.toFloat() / sh else 16f / 9f
        val placed = SkinChoice.placeClosest(
            pack.manifest, w, h, dpi, tablet, ds = false, picture = (aspect * 240f) to 240f, hingeY = hinge(),
            foldable = DeviceTraits.canHalfFold, variant = variant,
        )
        v.placement = placed
        onGlass(placed?.let { it.glass(GlassScreen.PICTURE) ?: it.glasses.firstOrNull() }, placed?.glass(GlassScreen.PANEL))
    }

    private fun onPad(e: PadEvent) {
        when {
            e.button == NxButton.MENU -> if (e is PadEvent.Down) onMenu()
            menuOpen() -> if (e is PadEvent.Down) onMenuPad(e.button)
            else -> gamepad.onPad(e)
        }
    }

    private fun onAction(action: SkinAction, down: Boolean) {
        // the stick or the d-pad on a tight layout: the cap swaps them
        if (action == SkinAction.STICK_SWAP && down) view?.let { gamepad.release(); it.useStick = !it.useStick }
    }
}
