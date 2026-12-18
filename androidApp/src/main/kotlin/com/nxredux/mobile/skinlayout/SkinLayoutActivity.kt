package com.nxredux.mobile.skinlayout

import com.nxredux.mobile.skin.withStripSwap
import com.nxredux.mobile.skin.withoutEmptyStrip
import com.nxredux.mobile.shortcuts.Shortcuts
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import kotlinx.coroutines.delay
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.window.layout.WindowMetricsCalculator
import com.nxredux.mobile.layout.DeviceTraits
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.runner.Console
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.MIN_TOUCH_DP
import com.nxredux.mobile.runner.PadSkinPack
import com.nxredux.mobile.runner.SystemButtonKeys
import com.nxredux.mobile.runner.WiiPad
import com.nxredux.mobile.runner.goImmersive
import com.nxredux.mobile.runner.windowShape
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.PadTheme
import com.nxredux.mobile.skin.DcGames
import com.nxredux.mobile.skin.SkinChoice
import com.nxredux.mobile.skin.SkinPlacement
import com.nxredux.mobile.ui.SkinEditRequest
import com.nxredux.mobile.ui.nx.NxTheme
import com.nxredux.mobile.ui.nx.PadProfile
import com.nxredux.mobile.ui.nx.nxColorsFor
import com.nxredux.mobile.ui.skinlayout.SkinEditorState
import com.nxredux.mobile.ui.skinlayout.SkinLayoutEdit
import com.nxredux.mobile.ui.skinlayout.SkinLayoutEditor

/**
 * Appearance → Button layout's editor: one console's pad skin buttons, held in the requested orientation, laid out as a
 * game would lay them out on this screen (the console's default emulator, its default stick or d-pad). Saves the tweaks
 * for that layout straight to the settings; the menu re-reads them when it returns
 * ([com.nxredux.mobile.ui.AppState.onSkinLayoutEdited]).
 */
class SkinLayoutActivity : ComponentActivity() {
    private var editor: SkinEditorState? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        val landscape = intent.getBooleanExtra(EXTRA_LANDSCAPE, false)
        requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        super.onCreate(savedInstanceState)
        // Full screen like the game: the buttons are edited where they will be drawn, under no system bars.
        window.goImmersive()
        val console = CoreRegistry.consoles.firstOrNull { it.id == intent.getStringExtra(EXTRA_CONSOLE) } ?: return finish()
        val wiiPad = WiiPad.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_WII_PAD) }
        val n3dsNew = intent.getBooleanExtra(EXTRA_N3DS_NEW, false)
        val segaThree = intent.getBooleanExtra(EXTRA_SEGA_THREE, false)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: console.displayName
        val settings = AndroidAppSettings(this)
        // the pad theme's pack, as the game reads it; NX Carbon when the theme has none or it can't be read
        val pack = settings.padTheme.skin?.let { PadSkinPack.builtIn(this, it) } ?: PadSkinPack.builtIn(this, PadTheme.NX_CARBON.skin!!)
            ?: return noLayout()
        val tag = console.defaultTagFor(settings.defaultTags[console.id])
        setContent {
            val colors = remember { nxColorsFor(settings.accent, settings.secondaryAccent) }
            NxTheme(colors = colors) {
                BackHandler { back() }
                BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
                    val w = constraints.maxWidth
                    val h = constraints.maxHeight
                    if (w <= 0 || h <= 0) return@BoxWithConstraints
                    // until the window has turned to the asked orientation, nothing to place; a screen that never
                    // turns (a landscape-only handheld asked for portrait) and doesn't letterbox closes with the message
                    if ((w > h) != landscape) {
                        LaunchedEffect(Unit) { delay(TURN_WAIT_MS); turnFailed(landscape) }
                        return@BoxWithConstraints
                    }
                    // a display held in the other orientation (a forced rotation) letterboxes this window instead of
                    // turning: a layout edited there is not the one a game on this screen draws
                    val refused = remember(w, h) {
                        val max = WindowMetricsCalculator.getOrCreate().computeMaximumWindowMetrics(this@SkinLayoutActivity).bounds
                        turnRefused(landscape, max.width(), max.height())
                    }
                    if (refused) { LaunchedEffect(Unit) { turnFailed(landscape) }; return@BoxWithConstraints }
                    // a new window size (folded, unfolded) is another layout: start again on it
                    val made = remember(w, h) { place(pack, console, tag, wiiPad, n3dsNew, segaThree, w, h, settings) }
                    if (made == null) { LaunchedEffect(Unit) { noLayout() }; return@BoxWithConstraints }
                    val (state, spec) = made
                    SideEffect { editor = state }
                    SkinLayoutEditor(
                        state, spec.picture, spec.parts, spec.bare, backdrop = null, title = SkinLayoutEdit.title(title, spec.bare),
                        onSave = { saved -> SkinLayoutEdit.save(AndroidAppSettings(this@SkinLayoutActivity), console.id, spec.layoutId, saved); setResult(RESULT_OK); finish() },
                        onClose = ::finish,
                    )
                }
            }
        }
    }

    /** The placed layout's pictures and id, beside the editor's state; [bare]: its bare buttons, as the game draws them. */
    private class Placed(val layoutId: String, val picture: ImageBitmap, val parts: ImageBitmap?, val bare: Boolean)

    /**
     * [console]'s layout for a [w] x [h] window as the game places it, its stick or d-pad as the game starts it, with
     * the stored tweaks for it: with Pad skin On the skin where one of its layouts fits ([SkinChoice.place]), else its
     * bare buttons from the closest layout ([SkinChoice.placeClosest], so a tight window still opens), their own
     * (overlay) layout; null when none fits or its picture can't be read.
     */
    private fun place(pack: PadSkinPack, console: Console, tag: String, wiiPad: WiiPad?, n3dsNew: Boolean, segaThree: Boolean, w: Int, h: Int, settings: AppSettings): Pair<SkinEditorState, Placed>? {
        val base = CoreRegistry.baseTag(tag)
        val nds = NdsOptions.appliesTo(tag)
        val ds = SkinLayoutEdit.twoScreens(tag)
        // the 3DS: the regular pad or the New 3DS's (ZL / ZR, the C-stick), as asked
        val profile = PadProfile.forTag(tag, n3dsNew = n3dsNew, wii = wiiPad)
        val variant = SkinChoice.variantFor(base, nds, arcadeSet = false, gameCube = profile.kind == PadProfile.Kind.GC, wiiPad = wiiPad, n3dsNew = profile.cStick, segaThree = segaThree)
        // a one-screen console's glass at 4:3, as the game places it before its first frame (the shape never changes
        // which layout a window gets, SkinPictureAspectTest)
        val picture = if (ds) null else (4f / 3f * 240f) to 240f
        val dpi = resources.displayMetrics.densityDpi
        val tablet = windowShape().screenClass.isTablet
        // The game's own checks that this can't make are left out: a game starts every Dual screen mode with the skin
        // allowed ([com.nxredux.mobile.skin.SkinDual.skinAllowed]; only flipping the panel up drops it), and its hinge
        // is placed only while half-folded in a game. The title says which layout this is ([SkinLayoutEdit.title]).
        // as a game draws it: SWAP in the strip, the mic button as a game with no Mic button choice of its own shows it
        // (opened with no game), so a nudge saved here is keyed on the group that game draws
        val manifest = if (ds) pack.manifest.withStripSwap(micHidden = !settings.micButtonShown) else pack.manifest
        // the skin without its strip's band where no touch shortcut is set, as a game draws it (the bare buttons keep it);
        // only the base shortcuts are known here, not a console's own
        val skinManifest = if (ds || Shortcuts.decodeBase(settings.shortcuts).touch.isNotEmpty()) manifest else manifest.withoutEmptyStrip()
        val skin = if (!settings.padSkin) null else SkinChoice.place(
            skinManifest, w, h, dpi, tablet, ds, picture, hingeY = null, topInset = 0, foldable = DeviceTraits.canHalfFold, variant = variant,
        )
        // the game's rule: the bare buttons wherever the skin is not drawn
        val bare = skin == null
        val placed: SkinPlacement = skin ?: SkinChoice.placeClosest(
            manifest, w, h, dpi, tablet, ds, picture, hingeY = null, topInset = 0, foldable = DeviceTraits.canHalfFold, variant = variant,
        ) ?: return null
        val stick = profile.stickByDefault || DcGames.stickFirst(base, arcadeSet = false) || profile.kind == PadProfile.Kind.GC
        val image = pack.picture(placed.spec.image)?.asImageBitmap() ?: return null
        val parts = placed.spec.parts?.let { pack.picture(it) }?.asImageBitmap()
        val minTouchPx = resources.displayMetrics.density * MIN_TOUCH_DP
        return SkinLayoutEdit.state(settings, console.id, placed, w, h, overlay = bare, minTouchPx = minTouchPx, useStick = stick) to Placed(placed.spec.id, image, parts, bare)
    }

    /** No layout fits this window (or the pack can't be read): say so and leave. */
    private fun noLayout() {
        Toast.makeText(this, "No button layout fits this screen", Toast.LENGTH_SHORT).show()
        finish()
    }

    /** The screen kept the other orientation: say so and leave. */
    private fun turnFailed(landscape: Boolean) {
        Toast.makeText(this, "The screen won't turn to ${if (landscape) "landscape" else "portrait"}", Toast.LENGTH_SHORT).show()
        finish()
    }

    /** While the "Discard changes?" prompt shows, Back / B keep editing; only the prompt's Discard leaves. */
    private fun back() {
        val e = editor ?: return finish()
        if (e.confirmDiscard) e.keepEditing() else if (e.requestCancel()) finish()
    }

    /** A bound SELECT / START / MENU button as its role ([SystemButtonKeys]), as in the menu and games. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean = super.dispatchKeyEvent(SystemButtonKeys.translate(this, event))

    /** A controller's B is Back here (the editor itself is touch-driven); MainActivity maps the same key code to B. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BUTTON_B) { if (event.repeatCount == 0) back(); return true }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        private const val EXTRA_CONSOLE = "console"
        private const val EXTRA_LANDSCAPE = "landscape"
        /** Long enough for a slow device to turn its screen; a window still the other shape then never turns. */
        private const val TURN_WAIT_MS = 2_500L
        private const val EXTRA_WII_PAD = "wii_pad"
        private const val EXTRA_N3DS_NEW = "n3ds_new"
        private const val EXTRA_SEGA_THREE = "sega_three"
        private const val EXTRA_TITLE = "title"

        fun intent(context: Context, request: SkinEditRequest, title: String): Intent = Intent(context, SkinLayoutActivity::class.java)
            .putExtra(EXTRA_CONSOLE, request.consoleId)
            .putExtra(EXTRA_LANDSCAPE, request.landscape)
            .putExtra(EXTRA_WII_PAD, request.wiiPad?.name)
            .putExtra(EXTRA_N3DS_NEW, request.n3dsNew)
            .putExtra(EXTRA_SEGA_THREE, request.segaThree)
            .putExtra(EXTRA_TITLE, title)
    }
}

/**
 * The editor asked for [landscape] but the screen's whole area ([maxW] x [maxH], window px) is the other shape: the
 * display kept its rotation and the window is letterboxed inside it. A square area refuses neither.
 */
internal fun turnRefused(landscape: Boolean, maxW: Int, maxH: Int): Boolean =
    maxW > 0 && maxH > 0 && maxW != maxH && (maxW > maxH) != landscape
