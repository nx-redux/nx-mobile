package com.nxredux.mobile.moonlight

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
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
     * The menu shows a page of its own (not the stream's Controls page): the window is split, the menu below the stream. With
     * the Controls page up the stream has the whole window, drawn as a game is (its console skin round it, [StreamSkin]).
     */
    @Volatile var menuShown = true
        private set

    fun setMenuShown(shown: Boolean) {
        if (menuShown == shown) return
        menuShown = shown
        refresh()
    }

    /**
     * The fold's middle in the task window's px while the phone is half-folded, else null: the device is drawn split there, its
     * hinge between the two screens, as a game's is. Told by whichever of the two activities has the whole window (the fold is
     * not in both parts of a split), and by the stream's hinge sensor while split.
     */
    @Volatile var hinge: Float? = null
        private set

    fun setHinge(y: Float?) {
        if (hinge == y) return
        hinge = y
        refresh()
    }

    @Volatile private var splits: List<androidx.window.embedding.SplitInfo> = emptyList()
    private var appContext: Context? = null

    /** Follows the task's splits while [activity] lives, so [refresh] can lay them out again. */
    fun track(activity: androidx.activity.ComponentActivity) {
        activity.lifecycleScope.launch {
            SplitController.getInstance(activity).splitInfoList(activity).collect { splits = it }
        }
    }

    /** Whether a window of [bounds] is one the menu can share with the stream: tablet-class and upright. */
    fun canSplit(context: Context, bounds: android.graphics.Rect): Boolean =
        minOf(bounds.width(), bounds.height()) / context.resources.displayMetrics.density >= 600f && bounds.height() >= bounds.width()

    /** The menu came or went under a running stream: the splits in force are laid out for it. */
    private fun refresh() {
        val app = appContext ?: return
        val activity = MoonlightService.menuActivity?.get() ?: return
        activity.runOnUiThread {
            if (splits.isEmpty()) return@runOnUiThread
            val bounds = androidx.window.layout.WindowMetricsCalculator.getOrCreate().computeMaximumWindowMetrics(activity).bounds
            val expand = SplitAttributes.Builder().setSplitType(SplitAttributes.SplitType.SPLIT_TYPE_EXPAND).setAnimationParams(cut).build()
            val answer = decide(app, bounds, expand)
            runCatching { splits.forEach { SplitController.getInstance(app).updateSplitAttributes(it, answer) } }
                .onFailure { android.util.Log.w("MoonlightSplits", "update: ${it.message}") }
        }
    }

    /**
     * The split in force: the whole task window's size and the row where the stream's window ends and the menu's begins, so each
     * draws its part of one NX device ([SplitSkin]). Null while the stream is not above the menu.
     */
    data class Geometry(val width: Int, val totalHeight: Int, val splitY: Int, val hingeY: Float?)

    var geometry: Geometry? by androidx.compose.runtime.mutableStateOf<Geometry?>(null)
        private set

    /** The menu window's share of the device ([com.nxredux.mobile.ui.nx.HandheldShell]) when its window [height] is the lower part of the split in force. */
    fun splitSkinFor(height: Int): com.nxredux.mobile.ui.nx.SplitSkin? =
        geometry?.takeIf { kotlin.math.abs((it.totalHeight - it.splitY) - height) <= 8 }?.let { com.nxredux.mobile.ui.nx.SplitSkin(it.totalHeight, it.splitY, it.hingeY) }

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
        val fold = hinge?.takeIf { it > 0f && it < h }
        val placed = SkinChoice.placeMenu(pack.manifest, w, h, dpi, foldable = DeviceTraits.canHalfFold, tablet = true, hingeY = fold, twoScreens = true) ?: return null
        val glass = placed.glasses.firstOrNull { it.id == "menutop" }?.rect ?: return null
        val y = (glass.y + glass.height + glass.y).roundToInt().coerceIn(1, h - 1)
        return placed to Geometry(w, h, y, fold)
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
        appContext = app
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
        val split = streaming && menuShown && canSplit(app, bounds)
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
