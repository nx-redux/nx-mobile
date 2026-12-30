package com.nxredux.mobile.runner

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import com.nxredux.mobile.R
import com.nxredux.mobile.netplay.usb.UsbCables
import com.nxredux.mobile.options.CoreConfig
import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.options.FrontendSettings
import com.nxredux.mobile.storage.DataRoot
import com.nxredux.mobile.storage.Recent
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Android EmulatorRunner: hands the session to GameActivity. The only place that starts GameActivity.
 * [ownTask] is read per launch: true while the menu runs as the home screen (launcher mode), see [gameLaunchFlags].
 */
class LibretroRunner(private val context: Context, private val ownTask: () -> Boolean) : EmulatorRunner {
    /** A game screen is alive (playing, suspended in its own task, or closing): the live-game record. Import saves waits for it. */
    val gameScreenAlive: Boolean get() = LiveGameStore.alive(context)

    /**
     * Runs first in every [launch], on the main thread: the menu clears the second display for the game. Returns a display
     * the game must leave alone (an app the player opened there stays), or null.
     */
    var beforeLaunch: (GameSession) -> Int? = { null }

    /** The launch threw after [beforeLaunch] (the activity could not start); the error is rethrown after it. */
    var launchFailed: () -> Unit = {}

    /** False: launches leave no launch record, so they never reach Recently Played (the debug test hook). */
    internal var recordLaunches = true

    /**
     * The game process comes first ([GameProcessControl], off the main thread): the paused game picked again comes back
     * as it was (already recorded when it started), any other is ended. Then, on the main thread, the game screen starts
     * in a fresh game process with a pending launch record. Called on the main thread.
     */
    override suspend fun launch(session: GameSession, recent: Recent) {
        val leave = beforeLaunch(session)
        val app = context.applicationContext
        val decision = withContext(Dispatchers.IO) {
            runCatching { GameProcessControl.of(app).prepare(session) }
                .onFailure { NxLog.e(TAG_LOG, "could not check the game process", it) }
                .getOrDefault(GameProcessControl.Decision.START)
                .also { d ->
                    // Brought back: the running game's launch now ends on the switcher, or not, as this pick says.
                    if (d == GameProcessControl.Decision.BROUGHT_BACK) LiveGameStore.of(app).current()?.let {
                        LaunchRecords.of(app).markSwitcherReturn(it.launchId, session.fromSwitcher)
                    }
                }
        }
        if (decision != GameProcessControl.Decision.START) return
        val padHidden = padHidden(session)
        withContext(Dispatchers.Main.immediate) { start(session, recent, leave, padHidden) }
    }

    /**
     * Whether [session]'s settings hide the touch controls: read here since the game's screen is laid out before it can
     * read them itself, and would flash the pad. False when they can't be read: the game settles it.
     */
    private suspend fun padHidden(session: GameSession): Boolean = runCatching {
        val (console, game) = AndroidEmulatorConfigStore { DataRoot.of(context) }.read(session.systemTag, session.core.id, session.fileName)
        val values = CoreConfig.resolve(session.core.defaultOptions, console, game).values
        FrontendSettings.parse(FrontendOptions.fromConfig(values, session.systemTag)).touchControlsHidden
    }.onFailure { NxLog.w(TAG_LOG, "could not read the game's touch controls", it) }.getOrDefault(false)

    private fun start(session: GameSession, recent: Recent, leave: Int?, padHidden: Boolean) {
        val records = LaunchRecords.of(context)
        // The DS menu is no file: a Recents entry for it could not be opened again.
        val launchId = if (recordLaunches && !SystemRows.isRow(session.content.value)) records.pending(recent) else LaunchRecords.NONE
        records.markSwitcherReturn(launchId, session.fromSwitcher)   // on disk: this menu process may not see the game end
        val intent = Intent(context, GameActivity::class.java)
            .putExtra(GameActivity.EXTRA_LAUNCH_ID, launchId)
            .putExtra(GameActivity.EXTRA_CORE_FILE, session.core.libraryFileName)
            .putExtra(GameActivity.EXTRA_CORE_ID, session.core.id)
            .putExtra(GameActivity.EXTRA_TAG, session.systemTag)
            .apply { leave?.let { putExtra(GameActivity.EXTRA_LEAVE_DISPLAY, it) } }
            .putExtra(GameActivity.EXTRA_TITLE, session.displayName)
            .putExtra(GameActivity.EXTRA_FILE_NAME, session.fileName)
            .putExtra(GameActivity.EXTRA_CONTENT_URI, session.content.value)
            .putExtra(GameActivity.EXTRA_FOLDER_URI, session.folder.value)
            .putExtra(GameActivity.EXTRA_LOAD_MODE, session.core.loadMode.name)
            .putExtra(GameActivity.EXTRA_PAD_HIDDEN, padHidden)
            .putExtra(GameActivity.EXTRA_OPTIONS, session.core.defaultOptions.map { "${it.key}=${it.value}" }.toTypedArray())
            .putExtra(GameActivity.EXTRA_COMPANION_NAMES, session.companions.map { it.fileName }.toTypedArray())
            .putExtra(GameActivity.EXTRA_COMPANION_URIS, session.companions.map { it.ref.value }.toTypedArray())
            .putExtra(GameActivity.EXTRA_DISCS, session.discs.toTypedArray())
            .putExtra(GameActivity.EXTRA_SYSTEM_SETS, session.systemSets.toTypedArray())
            .apply { session.resumeSlot?.let { putExtra(GameActivity.EXTRA_RESUME_SLOT, it) } }
            .apply { session.gamePath?.let { putExtra(GameActivity.EXTRA_GAME_PATH, it) } }
            .apply { session.artPath?.let { putExtra(GameActivity.EXTRA_ART_PATH, it) } }
            .putExtras(postureSeedExtras())   // the game's process has no PostureHint of its own
            .apply {
                session.netplay?.let {
                    putExtra(GameNetplay.EXTRA_NETPLAY_ROLE, it.role.name)
                    putExtra(GameNetplay.EXTRA_NETPLAY_PEER, it.peerIp)
                    putExtra(GameNetplay.EXTRA_NETPLAY_FOLDER_CORE, it.folderCoreId)
                    putExtra(GameNetplay.EXTRA_NETPLAY_EMPTY_SAVES, it.emptySaves)
                    putExtra(GameNetplay.EXTRA_NETPLAY_USB, it.overUsb)
                    putExtra(GameNetplay.EXTRA_NETPLAY_MIXED, it.mixed)
                    it.peerWl?.let { wl -> putExtra(GameNetplay.EXTRA_NETPLAY_PEER_WL, wl) }
                    it.peerName?.let { name -> putExtra(GameNetplay.EXTRA_NETPLAY_PEER_NAME, name) }
                    it.segaPad?.let { pad -> putExtra(GameNetplay.EXTRA_NETPLAY_SEGA_PAD, pad) }
                    if (it.ggpo) putExtra(GameNetplay.EXTRA_NETPLAY_DC_HLE, it.dcHle)
                    if (it.cableLink) {
                        putExtra(GameNetplay.EXTRA_NETPLAY_CABLE_LINK, true)
                        putExtra(GameNetplay.EXTRA_NETPLAY_OTHER_ROM, it.otherRomPath)
                        it.otherSavePath?.let { p -> putExtra(GameNetplay.EXTRA_NETPLAY_OTHER_SAVE, p) }
                        putExtra(GameNetplay.EXTRA_NETPLAY_LOCAL_SLOT, it.localSlot)
                        putExtra(GameNetplay.EXTRA_NETPLAY_BIOS, it.biosMode)
                        putExtra(GameNetplay.EXTRA_NETPLAY_RTC, it.rtcEpoch)
                    }
                    // The cable lives in this process: the game's stop names this start, sent back here (PrefsProvider).
                    if (it.overUsb) putExtra(GameNetplay.EXTRA_NETPLAY_USB_TOKEN, UsbCables.get(context).token())
                }
            }
            .addFlags(gameLaunchFlags(ownTask()))
            .putExtra(GameActivity.EXTRA_OWN_TASK, ownTask())
        val still = opensWithNoAnimation(session.fromSwitcher, session.resumeSlot)
        if (still) intent.putExtra(GameActivity.EXTRA_NO_OPEN_ANIMATION, true)
        try {
            context.startActivity(intent, gameOpenAnimation(still))
        } catch (e: Throwable) {
            LaunchRecords.of(context).drop(launchId)
            launchFailed()
            throw e
        }
    }

    /**
     * The game's open animation, given with the start: the game runs in its own process ([GameActivity] in `:game`), so
     * the system picks the animation while that process is still starting, before GameActivity.onCreate could override
     * it, and falls back to the default slide. The game fades in over the menu, which holds still under it, or with
     * [still] is there at once ([opensWithNoAnimation]); null in launcher mode: Android ignores an app's animation for a
     * task change.
     */
    private fun gameOpenAnimation(still: Boolean): android.os.Bundle? = when {
        ownTask() -> null
        still -> ActivityOptions.makeCustomAnimation(context, 0, 0).toBundle()
        else -> ActivityOptions.makeCustomAnimation(context, R.anim.game_open_in, R.anim.game_open_out).toBundle()
    }
}

/** A game resumed from the Game Switcher opens as a cut: its card and the resume's cover are the same picture, so a fade would only dip it. */
internal fun opensWithNoAnimation(fromSwitcher: Boolean, resumeSlot: Int?): Boolean = fromSwitcher && resumeSlot != null

/**
 * The game's own task only in launcher mode. There Home brings the home task forward and leaves the game
 * suspended in its own task; a new launch replaces a suspended game (its auto-state was written on stop). Otherwise
 * the game shares the menu's task (no NEW_TASK, so the manifest taskAffinity is ignored), the only way the game's
 * fade in can run: Android ignores an app's custom animation (ActivityOptions or overrideActivityTransition) for a
 * task change. Android does animate that task change (a slide), so it opens with NO_ANIMATION, the one switch it honours
 * there: the menu stays up until the game screen's first frame covers it (the pad sits on the same pixels in both, so only
 * the top changes).
 */
internal fun gameLaunchFlags(ownTask: Boolean): Int =
    if (ownTask) Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION else 0
