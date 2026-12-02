package com.nxredux.mobile.moonlight

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.window.embedding.EmbeddingAspectRatio
import androidx.window.embedding.RuleController
import androidx.window.embedding.SplitAttributes
import androidx.window.embedding.SplitController
import androidx.window.embedding.SplitPairFilter
import androidx.window.embedding.SplitPairRule
import androidx.window.embedding.SplitRule
import com.limelight.Game
import com.nxredux.mobile.BuildConfig
import com.nxredux.mobile.MainActivity
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.Prefs
import com.nxredux.mobile.layout.DeviceTraits
import com.nxredux.mobile.runner.PadSkinPack
import com.nxredux.mobile.skin.SkinChoice
import com.swordfish.libretrodroid.NxLog
import kotlin.math.roundToInt

/**
 * The hinge angle as the stream's window last read it (degrees; null: none yet or no sensor). Samsung's Folds hide their
 * half-opened state from apps, so the sensor is what says the phone stands like a laptop. A debug build can force an angle
 * with the `debug_hinge_angle` preference (adb run-as), to try the split on a flat phone.
 */
object HingeAngles {
    @Volatile var angle: Float? = null
        private set

    fun update(context: Context, value: Float?) {
        if (angle == value) return
        angle = value
        MoonlightSplits.refresh(context)
    }

    /** The phone stands like a laptop: the hinge between 30 and 150 degrees (or the debug override says so). */
    fun laptop(context: Context): Boolean {
        val forced = if (BuildConfig.DEBUG) Prefs.open(context, AndroidAppSettings.PREFS_NAME).getInt("debug_hinge_angle", -1) else -1
        val a = if (forced >= 0) forced.toFloat() else angle ?: return false
        return a in 30f..150f
    }
}

/**
 * A half-folded phone (laptop posture) shows the stream in the upper half and the NX Redux menu in the lower: Moonlight's
 * [Game] and the menu are one task, and Jetpack's activity embedding splits that task's window at its middle (the hinge
 * on a Fold held with the hinge across it) while a stream runs. Otherwise the stream expands over the menu as before.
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
    private var rules: Set<SplitPairRule> = emptySet()

    private fun rule(minHeightDp: Int): SplitPairRule {
        val filter = SplitPairFilter(ComponentName(appContext!!, MainActivity::class.java), ComponentName(appContext!!, Game::class.java), null)
        val expand = SplitAttributes.Builder().setSplitType(SplitAttributes.SplitType.SPLIT_TYPE_EXPAND).build()
        return SplitPairRule.Builder(setOf(filter))
            .setDefaultSplitAttributes(expand)
            .setMinWidthDp(0).setMinHeightDp(minHeightDp).setMinSmallestWidthDp(0)
            .setMaxAspectRatioInPortrait(EmbeddingAspectRatio.ALWAYS_ALLOW)
            .setMaxAspectRatioInLandscape(EmbeddingAspectRatio.ALWAYS_ALLOW)
            .setFinishPrimaryWithSecondary(SplitRule.FinishBehavior.NEVER)
            .setFinishSecondaryWithPrimary(SplitRule.FinishBehavior.ALWAYS)
            .setClearTop(false)
            .build()
    }

    private var appContext: Context? = null
    private val menuActivity: Context? get() = MoonlightService.menuActivity?.get()
    private var flip = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        appContext = app
        runCatching {
            rules = setOf(rule(0))
            RuleController.getInstance(app).setRules(rules)
            setCalculator(app)
            // A debug build takes its hinge angle from adb too: `am broadcast -a com.nxredux.moonlight.HINGE --ei angle 90` (-1: the sensor).
            if (BuildConfig.DEBUG) {
                val receiver = object : android.content.BroadcastReceiver() {
                    override fun onReceive(c: Context, i: android.content.Intent) {
                        Prefs.open(app, AndroidAppSettings.PREFS_NAME).edit().putInt("debug_hinge_angle", i.getIntExtra("angle", -1)).apply()
                        refresh(app)
                    }
                }
                androidx.core.content.ContextCompat.registerReceiver(
                    app, receiver, android.content.IntentFilter("com.nxredux.moonlight.HINGE"), androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
                )
            }
        }.onFailure { android.util.Log.w("MoonlightSplits", "activity embedding unavailable: ${it.message}") }
    }

    /** The split for a parent window of [bounds]: the stream above the menu in a laptop posture, else [default] (expanded). */
    private fun decide(app: Context, bounds: android.graphics.Rect, default: SplitAttributes): SplitAttributes {
        val split = streaming && HingeAngles.laptop(app) && bounds.height() >= bounds.width()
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
            .build()
    }

    private fun setCalculator(app: Context) {
        SplitController.getInstance(app).setSplitAttributesCalculator { params ->
            decide(app, params.parentWindowMetrics.bounds, params.defaultSplitAttributes)
        }
    }

    @Volatile private var splits: List<androidx.window.embedding.SplitInfo> = emptyList()

    /** Follows the task's splits while [activity] lives, so a change of angle can lay them out again ([refresh]). */
    fun track(activity: androidx.activity.ComponentActivity) {
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.CREATED) {
                SplitController.getInstance(activity).splitInfoList(activity).collect { splits = it }
            }
        }
    }

    /**
     * The angle or the stream changed: the calculator decides again. The window manager asks it when a split is made or its window
     * changes, not on a hinge it cannot see, so the rules are set again with a different minimum height (a change it takes as new
     * rules and lays the splits out again) and the calculator with them (invalidateTopVisibleSplitAttributes is not in this library).
     */
    fun refresh(context: Context) {
        if (!installed) return
        val app = context.applicationContext
        // The window manager asks the calculator when a split is made or its window changes, not when a hinge it cannot see
        // moves: so the splits in force are given the answer directly (extension 3 and up).
        if (androidx.window.WindowSdkExtensions.getInstance().extensionVersion >= 3 && splits.isNotEmpty()) {
            val bounds = androidx.window.layout.WindowMetricsCalculator.getOrCreate()
                .computeMaximumWindowMetrics(menuActivity ?: return).bounds
            val expand = SplitAttributes.Builder().setSplitType(SplitAttributes.SplitType.SPLIT_TYPE_EXPAND).build()
            val answer = decide(app, bounds, expand)
            val ok = runCatching { splits.forEach { SplitController.getInstance(app).updateSplitAttributes(it, answer) } }
                .onFailure { android.util.Log.w("MoonlightSplits", "update: ${it.message}") }.isSuccess
            if (ok) return
        }
        runCatching {
            flip = !flip
            rules = setOf(rule(if (flip) 1 else 0))
            RuleController.getInstance(app).setRules(rules)
            setCalculator(app)
        }.onFailure { android.util.Log.w("MoonlightSplits", "refresh: ${it.message}") }
    }
}
