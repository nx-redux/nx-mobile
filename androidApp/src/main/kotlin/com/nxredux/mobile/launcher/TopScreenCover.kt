package com.nxredux.mobile.launcher

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import com.nxredux.mobile.runner.SecondScreenScale
import com.nxredux.mobile.runner.goImmersive
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.ui.IdleTopScreen
import com.nxredux.mobile.ui.theme.nxColorsFor
import com.swordfish.libretrodroid.NxLog
import java.lang.ref.WeakReference

/**
 * The cover in front of an app the top screen has let go of: cleared ([TopScreenHost.reclaim]), displaced by another
 * app ([TopScreenHost.start]) or under a game that took the top screen. The menu's or the game's window there hides the
 * app but leaves it resumed (a video plays on, it shows again whenever that window goes down, and Recents could move it
 * to the other display without a new resume for Kids Mode's guard to see); this opaque activity in front of it on that
 * display stops it. A host started later goes above it, so an app that leaves by itself lands on the cover, not on the
 * one it displaced. One cover per display; they all stay until the top screen is let go of ([uncover], [letGo]).
 * A cover found on another display than the one it was started for goes at once ([leaveIfMisplaced]).
 * It shows what the menu's top screen shows with nothing to say ([IdleTopScreen]), in the Appearance accents, laid out
 * as that window is on a second display: an empty top screen looks the same whichever window is in front.
 */
class TopScreenCover : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The system has one focused display: the pad stays with the menu or the game on the other one.
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        if (leaveIfMisplaced()) return
        val display = currentDisplayId()
        covers.mapNotNull { it.get() }.filter { it !== this && it.currentDisplayId() == display }.forEach { it.finishAndRemoveTask() }
        covers += WeakReference(this)
        unswept = true
        // Edge to edge with the bars hidden, as the menu's own window there: a desktop mode's taskbar must not sit over it.
        window.goImmersive()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        val colors = AndroidAppSettings(this).let { nxColorsFor(it.accent, it.secondaryAccent) }
        setContent {
            val size = LocalWindowInfo.current.containerSize
            val current = LocalDensity.current
            val scaled = SecondScreenScale.density(size.width, size.height, current.density)
            CompositionLocalProvider(LocalDensity provides Density(scaled, fontScale = current.fontScale)) { IdleTopScreen(colors) }
        }
    }

    override fun onStart() {
        super.onStart()
        leaveIfMisplaced()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        leaveIfMisplaced()
    }

    /**
     * A display that goes away hands its tasks to the default display, this cover's with them: there it would stand
     * opaque over the menu, an app or a game, so it goes. True when it went.
     */
    private fun leaveIfMisplaced(): Boolean {
        if (isFinishing) return true
        if (!coverMisplaced(intent.getIntExtra(EXTRA_DISPLAY, Display.INVALID_DISPLAY), currentDisplayId())) return false
        finishAndRemoveTask()
        return true
    }

    override fun onDestroy() {
        covers.removeAll { it.get() == null || it.get() === this }
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_DISPLAY = "display"

        /** Main thread only. */
        private val covers = mutableListOf<WeakReference<TopScreenCover>>()

        /**
         * A cover task may be there that [covers] does not list: one left by an earlier process, or one whose activity
         * was destroyed and not yet recreated. Cleared by a sweep of this app's tasks, so that sweep runs once per process
         * when nothing was covered since.
         */
        private var unswept = true

        /**
         * A cover on [display]. Starting it moves that display's task to the front, which takes the top resumed
         * activity from [front] (a game pauses as unfocused, the menu loses the pad): [front]'s own task goes back to
         * the front right after. Started as no user action: a video app told its user is leaving goes to
         * picture-in-picture instead of stopping, and plays on under the menu's window. [quiet] when the app there is
         * closed: its sound stops too ([quiet]).
         */
        fun cover(context: Context, display: Int, front: Activity? = null, quiet: Boolean = false) {
            val intent = Intent(context, TopScreenCover::class.java).putExtra(EXTRA_DISPLAY, display)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_NO_USER_ACTION,
                )
            runCatching { context.startActivity(intent, ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle()) }
                .onFailure { NxLog.w("NXAPP", "top screen cover on display $display: ${it::class.java.simpleName}"); return }
            if (front != null) runCatching { front.ownAppTask()?.moveToFront() }
                .onFailure { NxLog.w("NXAPP", "front back after the top screen cover: ${it.message}") }
            if (quiet) quiet(context)
        }

        /**
         * The closed app's sound ends with it: a stopped activity does not stop a player that plays in the background.
         * Audio focus taken and given back at once is a lasting loss to every app holding or waiting for focus, which
         * pauses all of them, an app on the bottom screen too: so only a close does it, never a move. Nothing in this
         * app holds focus, so a running game plays on.
         */
        private fun quiet(context: Context) {
            val audio = context.getSystemService(AudioManager::class.java) ?: return
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .build()
            runCatching { audio.requestAudioFocus(request); audio.abandonAudioFocusRequest(request) }
                .onFailure { NxLog.w("NXAPP", "quiet under the top screen cover: ${it.message}") }
        }

        /** The top screen is let go of: every cover goes. */
        fun uncover(context: Context) = letGo(context, secondScreen = false, second = null)

        /** The covers that do not stay ([coverStays]) with Second screen [secondScreen] and the second display [second]. */
        fun letGo(context: Context, secondScreen: Boolean, second: Int?) {
            covers.mapNotNull { it.get() }.filter { !coverStays(secondScreen, second, it.currentDisplayId()) }.forEach { it.finishAndRemoveTask() }
            covers.removeAll { it.get()?.isFinishing != false }
            // A cover task with no live activity has no display to read: it goes only when every cover does.
            if (!unswept || coverStays(secondScreen, second, null)) return
            unswept = false
            context.appTasksOf(TopScreenCover::class.java).forEach { runCatching { it.finishAndRemoveTask() } }
        }
    }
}

/**
 * A cover on [coverDisplay] (null: not known) stays while Second screen is on and [second] is the second display, and only
 * on that display.
 */
internal fun coverStays(secondScreen: Boolean, second: Int?, coverDisplay: Int?): Boolean =
    secondScreen && second != null && (coverDisplay == null || coverDisplay == second)

/** A cover started for [meant] ([Display.INVALID_DISPLAY]: not known) is out of place on [on]. */
internal fun coverMisplaced(meant: Int, on: Int): Boolean = meant != Display.INVALID_DISPLAY && meant != on

/**
 * The second display as read can let covers and the held app go: the menu is in front ([inFront]) and its display
 * reading runs ([watching]). A stopped reading says no display, which is not a display gone.
 */
internal fun secondScreenKnown(inFront: Boolean, watching: Boolean): Boolean = inFront && watching

/**
 * The top screen and the remembered bottom app go ([TopScreenHost.release]) once the second display is read ([known]):
 * with Second screen off ([secondScreen]) or no second display ([second]), or while [active] holds a display ([held])
 * other than the second one.
 */
internal fun releasesTop(known: Boolean, secondScreen: Boolean, second: Int?, active: Boolean, held: Int): Boolean =
    known && (!secondScreen || second == null || (active && second != held))
