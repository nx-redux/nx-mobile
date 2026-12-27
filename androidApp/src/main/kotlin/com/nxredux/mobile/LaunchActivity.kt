package com.nxredux.mobile

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.Intent
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.window.SplashScreen
import com.nxredux.mobile.launcher.ShortcutReturn
import com.nxredux.mobile.launcher.shortcutGame
import com.nxredux.mobile.runner.LiveGameStore

/**
 * The app icon's, shortcuts' and notifications' entry, invisible and in a throwaway task of its own. MainActivity is
 * singleTask, so launching it clears whatever sits above it in its task: outside launcher mode that is the running
 * game. So an existing menu task is brought forward as it is (a game in it stays on top); only without one is
 * MainActivity started, with this launch's intent. In launcher mode the menu lives in the home task: if
 * [ActivityManager.getAppTasks] lists it, it is brought forward; if not, MainActivity is started and hands over to the
 * home instance. Either way no second home instance stays. A game's own task (launcher mode) is never picked.
 */
@SuppressLint("CustomSplashScreen")   // an invisible trampoline, not a splash screen
class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (usbUnderGame(intent.action, gameAlive = { LiveGameStore.alive(this) })) leave() else bringMenu()
    }

    private fun bringMenu() {
        val tasks = runCatching { getSystemService(ActivityManager::class.java).appTasks }.getOrDefault(emptyList())
        val bases = tasks.map { t -> runCatching { t.taskInfo?.let { it.baseActivity ?: it.baseIntent.component }?.className }.getOrNull() }
        val main = mainTaskIndex(bases, MainActivity::class.java.name)
        // A phone shortcut's game reaches the menu through onNewIntent, only when the menu is on top
        // ([ShortcutReturn.forwards]); otherwise what is in front (a game, the skin editor) stays.
        val game = shortcutGame(intent)
        val top = main?.let { m -> runCatching { tasks[m].taskInfo?.topActivity?.className }.getOrNull() }
        val fresh = ShortcutReturn.startsFresh(hasTask = main != null, taskEmpty = top == null, shortcut = game != null)
        val forward = !fresh && game != null && ShortcutReturn.forwards(top == MainActivity::class.java.name, gameAlive = LiveGameStore.alive(this))
        // Forwarded, starting the menu brings its task forward with the cover up: moving it first would show the menu a moment.
        val brought = main != null && !fresh && (forward || runCatching { tasks[main].moveToFront() }.isSuccess)
        if (forward) startActivity(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtras(intent))
        if (!brought) {
            // Not this launch's own excludeFromRecents (Android sets the flag on its intent): the menu's task stays in Recents.
            val start = Intent(intent).setClass(this, MainActivity::class.java)
                .apply { removeFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS) }
            // A cold start keeps the icon splash (Android 13+ would show a plain one for a start from another activity).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                startActivity(start, ActivityOptions.makeBasic().setSplashScreenStyle(SplashScreen.SPLASH_SCREEN_STYLE_ICON).toBundle())
            } else startActivity(start)
        }
        leave()
    }

    private fun leave() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        else @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }
}

/**
 * A phone or handheld plugged in while a game is alive: what is in front stays, since in launcher mode the menu's task
 * would cover the game that is linking over that cable.
 */
internal fun usbUnderGame(action: String?, gameAlive: () -> Boolean): Boolean =
    (action == UsbManager.ACTION_USB_DEVICE_ATTACHED || action == UsbManager.ACTION_USB_ACCESSORY_ATTACHED) && gameAlive()

/** The index of the app's menu task: the first whose bottom activity is [mainClass] (a game's own task is not); null when none. */
internal fun mainTaskIndex(baseClassNames: List<String?>, mainClass: String): Int? =
    baseClassNames.indexOfFirst { it == mainClass }.takeIf { it >= 0 }
