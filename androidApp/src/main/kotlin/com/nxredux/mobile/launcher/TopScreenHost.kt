package com.nxredux.mobile.launcher

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import com.swordfish.libretrodroid.NxLog
import java.lang.ref.WeakReference

/**
 * Dual mode's stand-in on the top screen while an app opened there runs ([AndroidAppLauncher.launch]). Our window on
 * that display (a presentation) sits above every app window, so it goes down while the app runs, and Android tells no
 * one when another app's task leaves a display. This invisible activity, in a task of its own on that display, starts
 * the app over itself; when it shows again (the app finished, went to the back or crashed) the app has left the top
 * screen: [onChange] brings the menu's top screen back, and it closes. A newer host closes the older one. Which app
 * is on top and which was last opened on the bottom ([topApp], [bottomApp]) live in the companion, not in a host; the
 * bottom app outlives a freed top, and is forgotten when it moves up, when another app takes the bottom, or when the top
 * screen itself goes ([release]).
 * Something else covering the host (a home on that display) is not seen this way: [recheck], [release] and [reclaim]
 * are the other ways back. An app the top screen has let go of (cleared by [reclaim], displaced by a newer [start],
 * gone to the back by itself) is never left in front there: a [TopScreenCover] goes in front of it, and a later host
 * goes above that cover.
 *
 * The menu's window on that display goes down before the host starts ([start]): over it, the system never shows the
 * translucent host (Samsung DeX left it invisible and never created). A host not created within [HOST_TIMEOUT_MS] is
 * removed and the app opens there directly ([direct]).
 */
class TopScreenHost : Activity() {
    private val watch = CoverWatch()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {   // recreated behind the app: it was started already
            // The top screen was let go of meanwhile, or the process came back without it: the app over this host would be
            // left in front, so it is covered. With [direct] the app opened without a host and is still held: no cover.
            if (!active) coverStartedDisplay()
            if (!active || direct) return close()
            current = WeakReference(this)
            watch.covered()
            return
        }
        // Only the host [start] waits for: one created after its time ran out ([hostLate]) closes.
        if (intent.getIntExtra(EXTRA_TOKEN, -1) != token || waiting == null) return close()
        main.removeCallbacks(waiting!!)
        waiting = null
        current = WeakReference(this)
        @Suppress("DEPRECATION")
        val app = intent.getParcelableExtra<Intent>(EXTRA_APP) ?: return free()
        val wanted = intent.getIntExtra(EXTRA_DISPLAY, Display.INVALID_DISPLAY)
        val fallback = intent.getIntExtra(EXTRA_FALLBACK, Display.DEFAULT_DISPLAY)
        // Landed on another display than asked (the system may place it elsewhere): the normal launch on the menu's
        // display, and no host.
        if (currentDisplayId() != wanted) return fallBack(app, fallback)
        if (!launch(this, app, wanted, fullBounds = true)) fallBack(app, fallback)   // the app refuses this display
    }

    /** The normal launch on the menu's display; no "Could not open" reaches the menu from here (launch() said yes). */
    private fun fallBack(app: Intent, fallback: Int) {
        if (!launch(this, app, fallback, fullBounds = false)) NxLog.w("NXAPP", "top screen app: the fallback launch failed too")
        free()
    }

    override fun onResume() {
        super.onResume()
        if (watch.resumed()) free(appLeft = true)
    }

    override fun onPause() { watch.covered(); super.onPause() }

    override fun onStop() { watch.covered(); super.onStop() }

    override fun onDestroy() {
        // Closed some other way (swiped from Recents): the screen is free too. Destroyed without finishing ("Don't keep
        // activities") it comes back through savedInstanceState when the app leaves, and frees then.
        if (current?.get() === this) { if (active && isFinishing) free() else current = null }
        super.onDestroy()
    }

    /**
     * [appLeft]: the app over this host is gone from in front of it. Back on a root activity sends its task to the back
     * (Android 12+) rather than finishing it, so with this host closed the app could be the display's front task again,
     * resumed: a cover goes there first.
     */
    private fun free(appLeft: Boolean = false) {
        if (current?.get() === this) {   // not a host that was let go of ([removeHostTasks]): a newer start may be on its way
            current = null
            if (active) {
                if (appLeft) coverStartedDisplay()
                active = false
                onChange()
            }
        }
        close()
    }

    /**
     * A cover on the display this host was started for, while it is still there ([freedHostCover]). A detached display
     * hands its tasks to the default display: a cover started there would stand over the menu with nothing to let it go.
     */
    private fun coverStartedDisplay() {
        freedHostCover(intent.getIntExtra(EXTRA_DISPLAY, Display.INVALID_DISPLAY), currentDisplayId())
            ?.let { TopScreenCover.cover(this, it) }
    }

    private fun close() {
        if (isFinishing) return
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        else @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    companion object {
        private const val EXTRA_APP = "app"
        private const val EXTRA_DISPLAY = "display"
        private const val EXTRA_FALLBACK = "fallback"
        private const val EXTRA_TOKEN = "token"
        private const val HOST_TIMEOUT_MS = 2000L
        private var current: WeakReference<TopScreenHost>? = null
        private val main = Handler(Looper.getMainLooper())
        /** [start]'s count: the host it waits for carries it. */
        private var token = 0
        /** [hostLate], pending while the started host is not created yet. */
        private var waiting: Runnable? = null

        /**
         * The host never came ([hostLate]): the app was opened on the top screen directly, with no host to say when it
         * leaves; the menu regaining focus ([recheck]) takes the top screen back.
         */
        private var direct = false

        private val held = HeldApps()

        /**
         * An app opened on the top screen is there: from [start] until its host shows again. Main thread only. Letting go
         * of it also forgets [topApp], whichever way it happens; [bottomApp] stays, so it can be moved up.
         */
        var active = false
            private set(value) {
                field = value
                if (!value) held.topFreed()
            }

        /** The app on the top screen while [active]: its id as [AndroidAppLauncher.launch] got it. */
        val topApp: String? get() = held.top

        /** The app last opened on the bottom while another held the top screen, or moved down from it. */
        val bottomApp: String? get() = held.bottom

        /** [id] was opened on the bottom screen: the menu hears of it ([onChange]). */
        fun noteBottomApp(id: String) {
            held.bottomOpened(id)
            onChange()
        }

        /** The display [active] holds. */
        var heldDisplay = Display.INVALID_DISPLAY
            private set

        /** [active] changed: the menu's window on the top screen goes down or comes back. Set once by MainActivity; main thread. */
        var onChange: () -> Unit = {}

        /**
         * The menu is in front again: a host whose task is gone (closed without showing again: killed, cleared) frees the
         * top screen. Only this app's own tasks are visible ([ActivityManager.getAppTasks]): whether the app is still
         * above a living host cannot be read, so a host covered by something else waits for [release]. The app may
         * still be on that display (always so with [direct]): a cover goes in front of it, and an activity calling keeps
         * the front, as with [reclaim].
         */
        fun recheck(context: Context) {
            if (!active || waiting != null) return   // a host still starting has its own timeout
            if (!direct && hostTasks(context).isNotEmpty()) return
            val display = heldDisplay
            active = false
            direct = false
            TopScreenCover.cover(context, display, front = context as? Activity)
            onChange()
        }

        /**
         * The top screen's display went away, or dual mode was turned off: no host waits any more, and [bottomApp] is
         * forgotten with it. The caller re-syncs.
         */
        fun release(context: Context) {
            TopScreenCover.uncover(context)
            letGo(context)
            held.letGo()
        }

        /** [active] ends and every host goes, covers untouched. False when nothing held the top screen. */
        private fun letGo(context: Context): Boolean {
            if (!active) return false
            active = false
            direct = false
            stopWaiting()
            current = null
            removeHostTasks(context)
            return true
        }

        /**
         * The menu takes the top screen back from the app there (Home, Close, Kids Mode's guard, a game taking the top):
         * the menu's window comes back over it, and a [TopScreenCover] in front of the app stops it (under that window it
         * would stay resumed). Home only reaches the menu's display, so nothing else would ever free the top screen.
         * A cover already there stays until the new one replaces it, so the app is never in front between the two; an
         * activity calling keeps the front ([TopScreenCover.cover]'s front). [quiet]: the app is closed, its sound stops
         * too; an app about to open on the bottom keeps it. False when nothing held it.
         */
        fun reclaim(context: Context, quiet: Boolean = true): Boolean {
            val display = heldDisplay
            if (!letGo(context)) return false
            TopScreenCover.cover(context, display, front = context as? Activity, quiet = quiet)
            onChange()
            return true
        }

        private fun stopWaiting() {
            waiting?.let(main::removeCallbacks)
            waiting = null
        }

        private fun hostTasks(context: Context): List<ActivityManager.AppTask> = context.appTasksOf(TopScreenHost::class.java)

        /** Every host task goes, without a word to the menu ([current] is cleared first, so no host frees on its way out). */
        private fun removeHostTasks(context: Context) {
            current = null
            hostTasks(context).forEach { runCatching { it.finishAndRemoveTask() } }
        }

        /**
         * [app] on [display]: launch display named and, with [fullBounds], the whole display as its bounds (a freeform
         * desktop such as DeX opens it as a window that size; elsewhere bounds are ignored). False when refused.
         */
        private fun launch(from: Context, app: Intent, display: Int, fullBounds: Boolean): Boolean = try {
            val options = ActivityOptions.makeBasic().setLaunchDisplayId(display)
            if (fullBounds) boundsOf(from, display)?.let(options::setLaunchBounds)
            from.startActivity(app, options.toBundle())
            true
        } catch (e: RuntimeException) {   // ActivityNotFound, Security, IllegalArgument: the display or the app said no
            NxLog.w("NXAPP", "top screen app on display $display: ${e.message}")
            false
        }

        private fun boundsOf(context: Context, display: Int): Rect? {
            val d = context.getSystemService(DisplayManager::class.java)?.getDisplay(display) ?: return null
            val size = Point().also { @Suppress("DEPRECATION") d.getRealSize(it) }
            return Rect(0, 0, size.x, size.y).takeIf { !it.isEmpty }
        }

        /**
         * The host was not created in time (an invisible host never is): its task goes, and the app opens on [display]
         * directly, the top screen taken until the menu has focus again ([direct]); refused there, the normal launch on
         * [fallback] and the top screen back.
         */
        private fun hostLate(from: WeakReference<Activity>, app: Intent, display: Int, fallback: Int) {
            waiting = null
            val context = from.get()
            NxLog.w("NXAPP", "top screen host not shown in ${HOST_TIMEOUT_MS} ms: the app opens directly")
            if (context != null) removeHostTasks(context)
            if (context != null && launch(context, app, display, fullBounds = true)) { direct = true; return }
            if (context != null && !launch(context, app, fallback, fullBounds = false)) NxLog.w("NXAPP", "top screen app: the fallback launch failed too")
            active = false
            onChange()
        }

        /**
         * Starts a host on [display] that opens [app] (the app [id]) there; [fallback] is the display for the
         * normal launch should the host land elsewhere or the app refuse [display]. Earlier hosts go first; the menu's
         * window on [display] goes down before the host starts ([active], a frame of the empty display shows). Another
         * app holding the top screen gets a [TopScreenCover] before the host ([coverBeforeHost]); covers already there
         * stay, so an app that leaves by itself lands on one rather than on an app the top screen let go of. False when
         * [display] takes no activity from this app (the caller then launches as usual, the window comes back).
         */
        fun start(from: Activity, app: Intent, id: String, display: Int, fallback: Int): Boolean {
            val displaces = coverBeforeHost(active, id == topApp)
            stopWaiting()
            removeHostTasks(from)
            direct = false
            active = true
            heldDisplay = display
            onChange()
            if (displaces) TopScreenCover.cover(from, display)   // first: the display reads displaced app, cover, host, new app
            val host = Intent(from, TopScreenHost::class.java)
                .putExtra(EXTRA_APP, app).putExtra(EXTRA_DISPLAY, display).putExtra(EXTRA_FALLBACK, fallback).putExtra(EXTRA_TOKEN, ++token)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            val started = try {
                from.startActivity(host, ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle())
                true
            } catch (e: SecurityException) {
                NxLog.w("NXAPP", "top screen display $display: ${e.message}"); false
            } catch (e: IllegalArgumentException) {
                NxLog.w("NXAPP", "top screen display $display: ${e.message}"); false
            }
            if (!started) { active = false; onChange(); return false }
            // Only now: a refused start leaves the app where it was, the bottom app still remembered.
            held.topOpened(id)
            onChange()
            val late = WeakReference(from).let { ref -> Runnable { hostLate(ref, app, display, fallback) } }
            waiting = late
            main.postDelayed(late, HOST_TIMEOUT_MS)
            return true
        }
    }
}

/**
 * The host's lifecycle read: its first showing is itself, before the app it started covers it; once covered (paused or
 * stopped), the next showing means the app has gone.
 */
internal class CoverWatch {
    private var covered = false
    fun covered() { covered = true }
    /** True when this showing comes after the app covered the host. */
    fun resumed(): Boolean = covered
}

/**
 * Where an app opens in dual mode: the top screen's display, the one without the menu. Null outside dual mode or with no
 * second display: launch as usual.
 */
internal fun topScreenDisplay(dual: Boolean, menuOnSecond: Boolean, own: Int, second: Int?): Int? = when {
    !dual || second == null -> null
    menuOnSecond -> own
    else -> second
}

/** The display a freeing host started for [startedFor] covers while it is [on] it; null when it is elsewhere or not known. */
internal fun freedHostCover(startedFor: Int, on: Int): Int? = startedFor.takeIf { it != Display.INVALID_DISPLAY && it == on }

/** [held]: an app is on the top screen; [sameApp]: it is the one being opened. Another app there is covered before the host. */
internal fun coverBeforeHost(held: Boolean, sameApp: Boolean): Boolean = held && !sameApp

/** How [AndroidAppLauncher.launch] starts an app. */
internal enum class LaunchRoute {
    /** Not dual mode: as always. */
    USUAL,
    /** The top screen is the launching activity's display: there, named as the launch display. */
    HERE,
    /** The top screen is another display: through a [TopScreenHost] there. */
    HOST,
    /** The top is another display and another app holds it: the app opens on the menu's own display. */
    BOTTOM,
}

/**
 * [held]: an app is on the top screen; [isTopApp]: it is the one being opened, which opens there again rather than
 * taking the bottom.
 */
internal fun launchRoute(top: Int?, own: Int, held: Boolean = false, isTopApp: Boolean = false): LaunchRoute = when (top) {
    null -> LaunchRoute.USUAL
    own -> LaunchRoute.HERE
    else -> if (held && !isTopApp) LaunchRoute.BOTTOM else LaunchRoute.HOST
}

/**
 * [menuWasStopped]: an app (or Recents) fully covered the menu when Home was pressed. Then the top screen's app is left
 * running; with the menu shown (or only paused under a dialog or a floating window) the press clears the top screen.
 */
internal fun homeClearsTop(menuWasStopped: Boolean): Boolean = !menuWasStopped

/** The display [this] activity is on now. */
fun Activity.currentDisplayId(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display?.displayId ?: Display.DEFAULT_DISPLAY
    else @Suppress("DEPRECATION") windowManager.defaultDisplay.displayId
