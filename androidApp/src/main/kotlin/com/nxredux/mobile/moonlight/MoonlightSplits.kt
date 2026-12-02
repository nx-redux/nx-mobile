package com.nxredux.mobile.moonlight

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.window.embedding.EmbeddingAnimationParams
import androidx.window.embedding.EmbeddingAspectRatio
import androidx.window.embedding.RuleController
import androidx.window.embedding.SplitAttributes
import androidx.window.embedding.SplitController
import androidx.window.embedding.SplitPairFilter
import androidx.window.embedding.SplitPairRule
import androidx.window.embedding.SplitRule
import com.limelight.Game
import com.nxredux.mobile.MainActivity
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.layout.DeviceTraits
import com.nxredux.mobile.runner.PadSkinPack
import com.nxredux.mobile.skin.SkinChoice
import kotlin.math.roundToInt

/**
 * A tablet-class window held upright (a Fold's inner screen, flat or half-folded) shows the NX device as the menu does: the
 * stream in its top screen, the NX menu in the screen below. Moonlight's [Game] and the menu are one task, and Jetpack's
 * activity embedding splits that task's window where the top screen's frame ends while a stream runs. Held sideways, or on a
 * phone, the stream expands over the menu (with the NX pad over it, [StreamPadOverlay]).
 */
object MoonlightSplits {
    /** A stream's window is open. */
    @Volatile var streaming = false

    /**
     * The split in force: the whole task window's size and the row where the stream's window ends and the menu's begins, so each
     * draws its part of one NX device ([SplitSkin]). Null while the stream is not above the menu.
     */
    class Geometry(val width: Int, val totalHeight: Int, val splitY: Int)

    var geometry: Geometry? by androidx.compose.runtime.mutableStateOf<Geometry?>(null)
        private set

    /** The menu window's share of the device ([com.nxredux.mobile.ui.nx.HandheldShell]) when its window [height] is the lower part of the split in force. */
    fun splitSkinFor(height: Int): com.nxredux.mobile.ui.nx.SplitSkin? =
        geometry?.takeIf { kotlin.math.abs((it.totalHeight - it.splitY) - height) <= 8 }?.let { com.nxredux.mobile.ui.nx.SplitSkin(it.totalHeight, it.splitY) }

    private var packCache: Pair<String, PadSkinPack?>? = null

    /**
     * The NX menu's two-screen layout for a [w] x [h] window ([SkinChoice.placeMenu], as the menu draws it on a tablet-class
     * window) and where its top screen's frame ends: the stream's window takes down to there. Null with no readable skin.
     */
    internal fun layout(app: Context, w: Int, h: Int): Pair<com.nxredux.mobile.skin.SkinPlacement, Geometry>? {
        val settings = AndroidAppSettings(app)
        val id = (if (settings.padSkin) settings.padTheme.skin else null) ?: return null
        val pack = packCache?.takeIf { it.first == id }?.second ?: PadSkinPack.builtIn(app, id).also { packCache = id to it } ?: return null
        val dpi = (app.resources.displayMetrics.density * 160f).roundToInt()
        val placed = SkinChoice.placeMenu(pack.manifest, w, h, dpi, foldable = DeviceTraits.canHalfFold, tablet = true, hingeY = null, twoScreens = true) ?: return null
        val glass = placed.glasses.firstOrNull { it.id == "menutop" }?.rect ?: return null
        val y = (glass.y + glass.height + glass.y).roundToInt().coerceIn(1, h - 1)
        return placed to Geometry(w, h, y)
    }

    private var installed = false

    /**
     * No window animation when the stream's window comes, goes or changes size: the two windows draw one device, so the stream
     * appears in its top screen and nothing slides or scales over the menu (where the system has such cuts; else its own animation).
     */
    private val cut: EmbeddingAnimationParams = EmbeddingAnimationParams.Builder()
        .setOpenAnimation(EmbeddingAnimationParams.AnimationSpec.JUMP_CUT)
        .setCloseAnimation(EmbeddingAnimationParams.AnimationSpec.JUMP_CUT)
        .setChangeAnimation(EmbeddingAnimationParams.AnimationSpec.JUMP_CUT)
        .build()

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        runCatching {
            val filter = SplitPairFilter(ComponentName(app, MainActivity::class.java), ComponentName(app, Game::class.java), null)
            val expand = SplitAttributes.Builder().setSplitType(SplitAttributes.SplitType.SPLIT_TYPE_EXPAND).setAnimationParams(cut).build()
            val rule = SplitPairRule.Builder(setOf(filter))
                .setDefaultSplitAttributes(expand)
                .setMinWidthDp(0).setMinHeightDp(0).setMinSmallestWidthDp(0)
                .setMaxAspectRatioInPortrait(EmbeddingAspectRatio.ALWAYS_ALLOW)
                .setMaxAspectRatioInLandscape(EmbeddingAspectRatio.ALWAYS_ALLOW)
                .setFinishPrimaryWithSecondary(SplitRule.FinishBehavior.NEVER)
                .setFinishSecondaryWithPrimary(SplitRule.FinishBehavior.ALWAYS)
                .setClearTop(false)
                .build()
            RuleController.getInstance(app).setRules(setOf(rule))
            // Asked when a split is made and whenever its window changes (a turn of the phone).
            SplitController.getInstance(app).setSplitAttributesCalculator { params ->
                decide(app, params.parentWindowMetrics.bounds, params.defaultSplitAttributes)
            }
        }.onFailure { android.util.Log.w("MoonlightSplits", "activity embedding unavailable: ${it.message}") }
    }

    /** The split for a parent window of [bounds]: the stream above the menu on a tablet-class window held upright, else [default] (expanded). */
    private fun decide(app: Context, bounds: android.graphics.Rect, default: SplitAttributes): SplitAttributes {
        val tabletClass = minOf(bounds.width(), bounds.height()) / app.resources.displayMetrics.density >= 600f
        val split = streaming && tabletClass && bounds.height() >= bounds.width()
        val g = if (split) layout(app, bounds.width(), bounds.height())?.second else null
        geometry = g
        android.util.Log.i("MoonlightSplits", "decide streaming=$streaming split=$split bounds=$bounds splitY=${g?.splitY}")
        if (!split) return default
        // The stream (secondary) above, the menu (primary) below: bottom to top. The menu's share is what is under the top
        // screen's frame ([layout]); with no skin, half.
        val menuShare = g?.let { (it.totalHeight - it.splitY).toFloat() / it.totalHeight } ?: 0.5f
        return SplitAttributes.Builder()
            .setSplitType(SplitAttributes.SplitType.ratio(menuShare))
            .setLayoutDirection(SplitAttributes.LayoutDirection.BOTTOM_TO_TOP)
            .setAnimationParams(cut)
            .build()
    }
}
