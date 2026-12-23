package com.nxredux.mobile.runner

import android.os.SystemClock
import androidx.lifecycle.lifecycleScope
import com.nxredux.mobile.achievements.AchievementsService
import com.nxredux.mobile.achievements.AndroidRaHasher
import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaBadgeFolders
import com.nxredux.mobile.achievements.RaConsoles
import com.nxredux.mobile.achievements.RaFingerprintKeys
import com.nxredux.mobile.achievements.RaGamePointer
import com.nxredux.mobile.achievements.RaLaunchFingerprint
import com.nxredux.mobile.achievements.RaLaunchHash
import com.nxredux.mobile.achievements.RaLaunchTarget
import com.nxredux.mobile.achievements.RaNotices
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.storage.AndroidLibraryIndexStore
import com.nxredux.mobile.storage.AndroidRomsSources
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.ui.components.NotificationQueue
import com.nxredux.mobile.ui.ingame.InGameMenuModel
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.io.File

/** What [GameAchievements] needs from [GameActivity]: the settings, the in-game notices and the open menu. */
internal interface GameAchievementsHost : GameScreenHost {
    val settings: AndroidAppSettings
    val notifications: NotificationQueue
    fun publishNotifications()
    fun withMenu(block: (InGameMenuModel) -> Unit)
}

/**
 * RetroAchievements on the game screen: this game's [AchievementsBridge] from the launch to the quit, its events as
 * in-game notices, the menu's and the panel's Achievements tab, and an unlock's chime and screenshot. Main thread.
 */
internal class GameAchievements(private val host: GameAchievementsHost, private val saves: SaveSession, private val dual: DualScreenController) {
    private val activity get() = host.activity
    private val intentTitle: String? get() = activity.intent.getStringExtra(GameActivity.EXTRA_TITLE)
    var achievements: AchievementsBridge? = null   // null: off, signed out, or a console RA does not cover
    private val unlockMoments by lazy { UnlockMoments(activity.applicationContext) }

    /**
     * Before the view exists: an RA console, signed in and enabled, gets a bridge and a background hash. An archive's
     * unpacked [inner] ROM is what is hashed, and its name refines the console.
     */
    fun prepareAchievements(tag: String, romFileName: String, content: ContentRef, inner: File?) {
        if (!host.settings.raEnabled || host.settings.raToken == null) return
        val consoleId = RaConsoles.consoleId(tag, inner?.name ?: romFileName) ?: return
        val controller = AchievementsService.controller(activity, host.settings, AndroidLibraryIndexStore(activity))
        val hasher = AndroidRaHasher(activity, AndroidRomsSources.of(activity))
        val folder = activity.intent.getStringExtra(GameActivity.EXTRA_FOLDER_URI) ?: ""
        val pointer = activity.intent.getStringExtra(GameActivity.EXTRA_GAME_PATH)?.let(GamePath::split)?.let { ref ->
            RaGamePointer(tag, ref.sourceId, ref.relativeDir, ref.fileName, intentTitle ?: ref.fileName)
        }
        // The launch's place in hashes.json; always completed (null on a failure) so the bridge's await never hangs.
        val launch = CompletableDeferred<RaLaunchFingerprint?>()
        val hashJob = activity.lifecycleScope.async(Dispatchers.IO) {
            try {
                val ref = content.value
                // The shared per-folder hashes.json, so a game is hashed once while its file is unchanged (a disc takes a while).
                val target = pointer?.let {
                    RaLaunchTarget(it, hasher.stamp(ref), consoleId, RaFingerprintKeys.storable(tag, romFileName, consoleId, unpacked = inner != null))
                }
                var computed = false
                val (h, l) = RaLaunchHash.of(controller.fingerprints, target) {
                    computed = true
                    if (inner != null) hasher.hashUnpacked(tag, inner) else hasher.hash(tag, ref, romFileName, folder)
                }
                launch.complete(l)
                NxLog.i(TAG_LOG, if (!computed) "RA hash: cached" else if (h == null) "RA hash: unidentified" else "RA hash: computed")
                h
            } finally {
                launch.complete(null)   // no-op once completed above
            }
        }
        achievements = AchievementsBridge(controller, host.settings, activity.lifecycleScope).also { it.prepare(consoleId, hashJob, pointer, launch) }
        if (host.settings.raUnlockSound) unlockMoments.prepare()
    }

    /** Idempotent; onDestroy and a finishing onStop both reach it (a quit detaches it itself: quitWithAutoState). */
    fun stopAchievements() {
        achievements?.stop()
        achievements = null
        unlockMoments.release()
    }

    /** The panel's Achievements tab: hidden without a session, "Not recognised" while there is no set. */
    fun applyAchievements(model: InGameMenuModel) {
        val b = achievements?.takeIf { it.available } ?: return model.setAchievementsAvailable(false)
        val summary = b.summary()
        model.setAchievements(if (summary != null) b.list() else null, summary, host.settings.raSortOrder, b.muted, b.badges)
    }

    private fun refreshMenuAchievements() {
        host.withMenu { applyAchievements(it) }
        dual.refreshDualPanel()
    }

    fun toggleMute(id: Int) {
        val b = achievements ?: return
        activity.lifecycleScope.launch {
            runCatching { b.toggleMute(id) }.onFailure { NxLog.w(TAG_LOG, "mute toggle failed", it) }
            refreshMenuAchievements()
        }
    }

    /** An unlock's chime and screenshot, each by its own setting (never tied to the toast's). Main thread. */
    private fun onUnlockMoment(a: RaAchievement) {
        if (host.settings.raUnlockSound) unlockMoments.play()
        if (!host.settings.raUnlockScreenshot) return
        val game = intentTitle ?: "Game"
        // The game's picture alone, at its own size: the toast is drawn over the view, never in its surface.
        saves.captureThumbnail(fullSize = true) { picture ->
            picture ?: return@captureThumbnail
            activity.lifecycleScope.launch(Dispatchers.IO) {
                try { unlockMoments.save(picture, game, a.title) } finally { picture.recycle() }
            }
        }
    }

    fun onAchievementEvent(e: RaEvent) {
        val b = achievements ?: return
        val now = SystemClock.elapsedRealtime()
        val toastMs = host.settings.raNotificationSeconds * 1000L
        fun badge(a: RaAchievement) = RaBadgeFolders.fileName(a.badge, locked = false)?.let(b.badges::get)
        fun notice(text: String) { host.notifications.push(text, null, toastMs, now) }
        // Off: only the session notices (loaded, unknown, sign-in, offline, first-time setup, synced) still show.
        val shown = host.settings.raShowNotifications
        when (e) {
            is RaEvent.Unlocked -> {
                if (shown) host.notifications.push("Achievement Unlocked\n${e.a.title}", badge(e.a), toastMs, now)
                onUnlockMoment(e.a)
            }
            is RaEvent.Progress -> if (shown) host.notifications.progress(e.a.title, e.a.progress ?: "", badge(e.a), host.settings.raProgressSeconds * 1000L, now)
            RaEvent.ProgressHide -> host.notifications.hideProgress()
            RaEvent.Mastered -> if (shown) notice("Game Mastered!")
            is RaEvent.ServerError -> if (shown) notice("RA server error: ${e.message}")
            RaEvent.Disconnected -> if (shown) notice("RetroAchievements: connection lost")
            RaEvent.Reconnected -> if (shown) notice("RetroAchievements: reconnected")
            is RaEvent.GameLoaded -> notice("${e.title} · ${e.unlocked}/${e.total} achievements")
            is RaEvent.GameUnknown -> notice(RaNotices.unknownGame(activity.intent.getStringExtra(GameActivity.EXTRA_FILE_NAME), e.hashUnknown))
            is RaEvent.LoginFailed -> notice("RetroAchievements sign-in failed")
            RaEvent.SessionOffline -> notice("RetroAchievements: offline")
            RaEvent.SessionDisabled -> notice("RetroAchievements needs a network connection for first-time setup")
            is RaEvent.Synced -> notice("${e.count} offline achievement${if (e.count == 1) "" else "s"} synced")
            RaEvent.BadgesReady -> Unit
        }
        // The session changed what the menu shows (row, summary, the set): refresh it if it is open.
        when (e) {
            is RaEvent.GameLoaded, is RaEvent.GameUnknown, is RaEvent.LoginFailed, RaEvent.SessionDisabled, RaEvent.SessionOffline,
            is RaEvent.Unlocked, is RaEvent.Synced, RaEvent.BadgesReady -> refreshMenuAchievements()
            else -> Unit
        }
        host.publishNotifications()
    }
}
