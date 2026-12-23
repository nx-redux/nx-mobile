package com.nxredux.mobile.runner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.nxredux.mobile.kids.AndroidKidsPlatform
import com.nxredux.mobile.kids.KIDS_WARNING
import com.nxredux.mobile.kids.KIDS_WARN_SHOWN
import com.nxredux.mobile.kids.KidsAlarmReceiver
import com.nxredux.mobile.kids.KidsAlarms
import com.nxredux.mobile.kids.KidsSchedule
import com.nxredux.mobile.kids.kidsGameBlocked
import com.nxredux.mobile.kids.kidsInputDue
import com.nxredux.mobile.kids.kidsWarnAction
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.PrefsProvider
import com.nxredux.mobile.ui.components.NotificationQueue
import com.nxredux.mobile.ui.ingame.InGameMenuModel
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What [GameKidsMode] needs from [GameActivity]: this process's settings copy, the in-game notices and the open menu. */
internal interface GameKidsHost : GameScreenHost {
    val settings: AndroidAppSettings
    val notifications: NotificationQueue
    fun publishNotifications()
    fun withMenu(block: (InGameMenuModel) -> Unit)
}

/**
 * Kids Mode on the game screen: the lock check before a game starts, the game's settings hidden from a kid, input
 * reported for Parent mode's idle time, and the 10-minute warning. What only the main process knows (Parent mode) is
 * asked of it ([PrefsProvider]). Main thread.
 */
internal class GameKidsMode(private val host: GameKidsHost, private val dual: DualScreenController) {
    private val activity get() = host.activity

    /**
     * Kids Mode's own check in the game process: the stored state (this process's copy of the settings, read at its
     * start) says Locked, and the main process does not hold Parent mode (asked only then; no answer counts as none).
     */
    suspend fun kidsLockedHere(): Boolean {
        val settings = host.settings
        if (!settings.kidsEnabled) return false
        val app = activity.applicationContext
        return withContext(Dispatchers.IO) {
            kidsGameBlocked(true, AndroidKidsPlatform.localNow(), KidsSchedule.decode(settings.kidsSchedule), settings.kidsUnlockUntil) {
                runCatching { PrefsProvider.kidsParent(app) }.onFailure { NxLog.w(TAG_LOG, "Kids Mode: no answer on Parent mode", it) }.getOrDefault(false)
            }
        }
    }

    /**
     * Kids Mode hides this game's settings from a kid (the menu's Options, the second-screen Settings tab): this process's
     * stored copy at first, then the main process's answer ([refreshKidsSettings]), which alone knows Parent mode.
     */
    val kidsSettingsHidden: Boolean get() = kidsHidden ?: host.settings.kidsEnabled
    private var kidsHidden: Boolean? = null
    private var kidsSettingsJob: Job? = null

    /** Asks the main process again (a resume, a menu opening: Parent mode or Kids Mode may have changed meanwhile). */
    fun refreshKidsSettings() {
        if (kidsSettingsJob?.isActive == true) return
        val app = activity.applicationContext
        kidsSettingsJob = activity.lifecycleScope.launch {
            val hidden = withContext(Dispatchers.IO) {
                runCatching { PrefsProvider.kidsSettingsHidden(app) }.onFailure { NxLog.w(TAG_LOG, "Kids Mode: no answer on game settings", it) }.getOrNull()
            } ?: return@launch
            if (hidden == kidsHidden || activity.isDestroyed) return@launch
            kidsHidden = hidden
            host.withMenu { it.setKidsLocked(hidden) }
            dual.refreshDualPanel()
        }
    }

    /** Kids Mode is on: input here is reported to the main process for Parent mode's idle time ([kidsInputSeen]). */
    var kidsReportsInput = false
    private var kidsInputAt = -1L

    /** Input in the game: at most every 30 s ([kidsInputDue]) the main process hears it, so a parent playing stays Parent. */
    fun kidsInputSeen() {
        if (!kidsReportsInput) return
        val now = SystemClock.elapsedRealtime()
        if (!kidsInputDue(kidsInputAt, now)) return
        kidsInputAt = now
        runCatching { activity.sendBroadcast(Intent(activity, KidsAlarmReceiver::class.java).setAction(KidsAlarms.ACTION_GAME_INPUT)) }
    }

    /**
     * Kids Mode's 10-minute warning from the main process ([com.nxredux.mobile.kids.AndroidKids.warn]), an ordered
     * broadcast: only while this screen is resumed (in front) is it the overlay's toast, answered [KIDS_WARN_SHOWN];
     * otherwise the main process posts a notification.
     */
    private val kidsWarn = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
            resultCode = KIDS_WARN_SHOWN
            host.notifications.push(KIDS_WARNING, null, KIDS_WARNING_MS, SystemClock.elapsedRealtime())
            host.publishNotifications()
        }
    }

    /** From onCreate to onDestroy: the warning is answered only while the screen is resumed ([kidsWarn]). */
    fun registerWarning() {
        ContextCompat.registerReceiver(activity, kidsWarn, IntentFilter(kidsWarnAction(activity)), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun unregisterWarning() {
        runCatching { activity.unregisterReceiver(kidsWarn) }
    }

    private companion object {
        /** Kids Mode's "Games close in 10 minutes" toast stays this long. */
        const val KIDS_WARNING_MS = 6000L
    }
}
