package com.nxredux.mobile

import android.app.Activity
import android.app.Application
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.nxredux.mobile.layout.DeviceTraits
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.storage.DataRoot
import com.nxredux.mobile.ui.NxImages
import com.nxredux.mobile.ui.PictureHolders
import com.nxredux.mobile.ui.initComposeResources
import com.swordfish.libretrodroid.NxLog
import java.io.File

/**
 * Applies Settings → System → Debug log (and its file in the home folder) when the process starts, whichever activity
 * starts it (a game launched from another launcher starts at GameActivity), moves the saves, states, settings and
 * cheats an earlier version kept in private storage into the home folder when it can do so quietly, and clears an
 * earlier run's in-app update download. Installs the image loader every screen shares, and in the menu process lets
 * go of every decoded picture once its screens are all hidden ([MenuHiding]).
 */
class NxApplication : Application() {
    companion object {
        // Written on the main thread only (the lifecycle callbacks run there); read by the picture collection's thread.
        @Volatile private var startedActivities = 0

        /**
         * Some activity of the app is started (visible). Android lets a visible app open activities from the background
         * (the updater's install confirm screen, from its receiver); a hidden one is blocked silently. Main thread only.
         */
        val foreground: Boolean get() = startedActivities > 0
    }

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) { startedActivities++; hiding.started() }
            override fun onActivityStopped(activity: Activity) {
                startedActivities = (startedActivities - 1).coerceAtLeast(0)
                hiding.stopped(SystemClock.uptimeMillis())
                // The game process's screen is the game's own: it keeps its loader's behaviour.
                if (!hiding.shown && !AppProcess.isGame()) {
                    mainHandler.removeCallbacks(hiddenCheck)
                    mainHandler.postDelayed(hiddenCheck, MENU_HIDDEN_RELEASE_MS)
                }
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
        // Off the main thread, as both touch storage: drops an earlier run's update download (its .part, or an APK the
        // installer already took or the user cancelled), then starts moving older private data into the home folder.
        // Not in the game process: the menu process owns this, and a second run would race it.
        val game = AppProcess.isGame()
        // The streams' bottom screen (trackpad and key buttons) joins Moonlight's Game from here.
        if (!game) com.nxredux.mobile.moonlight.MoonlightService.installStreamHost(this)
        if (!game) com.nxredux.mobile.moonlight.MoonlightSplits.install(this)
        // Only the menu lists the row. The stamp check is quick, so the first list already has its art; the copy (once per
        // install or update) runs off the main thread, and lists built after it have the art.
        if (!game) {
            com.nxredux.mobile.runner.DsMenu.dir = DsDownloadPlayFiles.current(this)
                ?: null.also { Thread({ com.nxredux.mobile.runner.DsMenu.dir = DsDownloadPlayFiles.copy(this) }, "nds-dlp-files").start() }
            com.nxredux.mobile.runner.N3dsDownloadPlay.dir = N3dsDownloadPlayFiles.current(this)
                ?: null.also { Thread({ com.nxredux.mobile.runner.N3dsDownloadPlay.dir = N3dsDownloadPlayFiles.copy(this) }, "n3ds-dlp-files").start() }
        }
        if (!game) {
            Thread({
                File(cacheDir, "update").deleteRecursively()
                DataRoot.startIfDue(this)
            }, "data-root").start()
        }
        // Compose resources find their context through a provider, and providers start only in the main process: the game
        // process's in-game menu (its console logos) would throw on its first resource.
        if (game) initComposeResources(this)
        NxImages.install()   // before any screen: a game started from another launcher never composes App
        // A hinge to half-fold at: the half-folded texts and the Half-folded pad layout show only on such a device.
        DeviceTraits.canHalfFold = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
        // A dead process's install wait notice: that wait ended with it.
        if (!game) getSystemService(NotificationManager::class.java)?.cancel(NotificationIds.APP_UPDATE_WAIT)
        // Off is both flags' default: only On needs setting, so a launcher-only start never loads the native library.
        if (!AndroidAppSettings(this).debugLog) return
        try {
            NxLog.enabled = true
        } catch (e: UnsatisfiedLinkError) {
            // The Kotlin flag is already set (the setter sets it first); a game launch hits the same load failure.
            NxLog.e("NXAPP", "native log flag not set", e)
        }
        DebugLogFile.start(this)
    }

    // Main thread only (the lifecycle callbacks, the trim and the check all run there).
    private val hiding = MenuHiding(MENU_HIDDEN_RELEASE_MS)
    private val mainHandler = Handler(Looper.getMainLooper())
    // No screen started since the wait began: the release the system's trim would have asked for.
    private val hiddenCheck = Runnable {
        if (!hiding.releaseDue(SystemClock.uptimeMillis())) return@Runnable
        PictureHolders.releaseAll(::releaseFailed)
        collectReleased()
    }

    private fun releaseFailed(name: String, e: Throwable) = NxLog.e("NXAPP", "picture holder $name did not release", e)

    /**
     * The menu process releases its pictures ([PictureHolders.onTrim]); the game process keeps its own loader's
     * behaviour. The system may hold this back while a foreground service runs in the process, so [hiddenCheck]
     * releases too once no screen has been started for a while.
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (AppProcess.isGame()) return
        if (PictureHolders.onTrim(level, ::releaseFailed)) collectReleased()
    }

    /**
     * Once every screen is hidden (a game in front) the dropped bitmaps are freed only by a collection, and an idle
     * hidden menu allocates too little for one to come, so one is asked for, off the main thread: nothing is drawn
     * meanwhile, and the memory goes back to the game while it plays rather than whenever the menu next allocates.
     * Once per hiding ([MenuHiding.collectOnce]): a later release finds nothing new to free, and a menu shown again by the
     * time the thread runs is drawing, so it skips the collection.
     */
    private fun collectReleased() {
        if (!hiding.collectOnce()) return
        Thread({ if (startedActivities == 0) Runtime.getRuntime().gc() }, "picture-gc").start()
    }
}
