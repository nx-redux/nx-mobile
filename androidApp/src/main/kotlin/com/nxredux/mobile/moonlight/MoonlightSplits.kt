package com.nxredux.mobile.moonlight

import android.content.ComponentName
import android.content.Context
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
import com.swordfish.libretrodroid.NxLog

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

    private var installed = false
    private var rules: Set<SplitPairRule> = emptySet()

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        runCatching {
            val filter = SplitPairFilter(ComponentName(app, MainActivity::class.java), ComponentName(app, Game::class.java), null)
            val expand = SplitAttributes.Builder().setSplitType(SplitAttributes.SplitType.SPLIT_TYPE_EXPAND).build()
            val rule = SplitPairRule.Builder(setOf(filter))
                .setDefaultSplitAttributes(expand)
                .setMinWidthDp(0).setMinHeightDp(0).setMinSmallestWidthDp(0)
                .setMaxAspectRatioInPortrait(EmbeddingAspectRatio.ALWAYS_ALLOW)
                .setMaxAspectRatioInLandscape(EmbeddingAspectRatio.ALWAYS_ALLOW)
                .setFinishPrimaryWithSecondary(SplitRule.FinishBehavior.NEVER)
                .setFinishSecondaryWithPrimary(SplitRule.FinishBehavior.ALWAYS)
                .setClearTop(false)
                .build()
            rules = setOf(rule)
            RuleController.getInstance(app).setRules(rules)
            setCalculator(app)
        }.onFailure { NxLog.w("MoonlightSplits", "activity embedding unavailable: ${it.message}") }
    }

    private fun setCalculator(app: Context) {
        SplitController.getInstance(app).setSplitAttributesCalculator { params ->
            val bounds = params.parentWindowMetrics.bounds
            val split = streaming && HingeAngles.laptop(app) && bounds.height() >= bounds.width()
            NxLog.i("MoonlightSplits", "calc streaming=$streaming split=$split bounds=$bounds")
            if (split) {
                // The stream (secondary) above, the menu (primary) below: bottom to top.
                SplitAttributes.Builder()
                    .setSplitType(SplitAttributes.SplitType.ratio(0.5f))
                    .setLayoutDirection(SplitAttributes.LayoutDirection.BOTTOM_TO_TOP)
                    .build()
            } else params.defaultSplitAttributes
        }
    }

    /** The angle or the stream changed: the calculator decides again. */
    fun refresh(context: Context) {
        if (!installed) return
        // Setting the calculator again makes the window manager ask it again (invalidateTopVisibleSplitAttributes is not in
        // this version of the library).
        runCatching { setCalculator(context.applicationContext) }
            .onFailure { NxLog.w("MoonlightSplits", "refresh: ${it.message}") }
    }
}
