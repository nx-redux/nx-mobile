package com.nxredux.mobile.runner

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.nxredux.mobile.netplay.LocalWirelessText
import com.nxredux.mobile.netplay.NetplayLinkKind
import com.nxredux.mobile.options.CoreConfig
import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.ui.ingame.InGameMenuModel
import com.swordfish.libretrodroid.LibretroNetplay
import com.swordfish.libretrodroid.NxLog
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * What [LocalWirelessController] needs from [GameActivity]: the game, menu and focus state it reads, the core's hold,
 * the frontend values and the quit.
 */
internal interface LocalWirelessHost : GameScreenHost {
    val gameCoreId: String
    val isNds: Boolean
    val isN3ds: Boolean
    val frontendValues: Map<String, String>
    val menuOpen: Boolean
    val focusPaused: Boolean
    val speed: SpeedController
    val gameNetplay: GameNetplay
    fun corePaused(): Boolean
    /** Stops the core as the menu or a focus pause holds it ([GameActivity.holdCore]). */
    fun holdCore()
    fun withMenu(block: (InGameMenuModel) -> Unit)
    fun applyFrontend(values: Map<String, String>)
    /** One frontend value shown for this launch without applying the rest ([LocalWirelessController.localWirelessShownOff]). */
    fun putFrontendValue(key: String, value: String)
    /** Core options locked for the rest of the session, added to the launch's ([GameActivity.graphicsForcedOptions]). */
    fun addForcedOptions(keys: Set<String>)
    fun quitGame(chosen: Boolean, autoState: Boolean)
}

/**
 * DS, 3DS and PSP local wireless on the game screen: the room watcher and what a presence change moves (the menu, the
 * shortcuts, the Wi-Fi locks through [LaunchPipeline]), the cable watcher, the menu's cap, the Local Wireless row, and
 * Download Play (the client's one screen, the child's start, its host leaving). The activity's lifecycle callbacks
 * call in; nothing here registers for them. Main thread, but the two Download Play watch loops (IO).
 */
internal class LocalWirelessController(
    private val host: LocalWirelessHost,
    private val launchPipeline: LaunchPipeline,
    private val dual: DualScreenController,
    private val shortcuts: ShortcutsMicController,
) {
    private val activity get() = host.activity
    val dsRoom = DsRoomWatcher(activity.lifecycleScope, { DsPresence.of(LibretroNetplay.dsPresence()) }, ::onDsPresenceChanged,
        readOthers = { LibretroNetplay.dsOthers() }, onOthers = ::onDsOthersChanged)
    val ownNetworks by lazy { OwnNetworksWatcher(activity, activity) }
    val dsCable = DsCable(activity, activity.lifecycleScope)
    // The cap is the Disconnect row pressed for the player: the automatic route leaves the room, a sheet session ends its link.
    val dsMenuCap = DsMenuCap(activity.lifecycleScope, onTick = { seconds -> host.withMenu { it.setIdleSeconds(seconds) } }) {
        if (launchPipeline.dsAutoRoute) disconnectDs() else host.gameNetplay.leave()
    }

    /** The player's layout while a Download Play client shows the top screen alone ([DownloadPlayScreen]). */
    var downloadPlayLayout: Map<String, String>? = null

    /**
     * The automatic route plays as a session: DS or 3DS with another device in the room (alone in one plays as on its
     * own), PSP whenever it is in ad hoc (its core refuses states there anyway).
     */
    val dsWireless: Boolean get() = launchPipeline.dsAutoRoute &&
        if (host.gameCoreId == "ppsspp") dsRoom.current != DsPresence.OUT else dsRoom.current == DsPresence.ROOM
    val dsIdleSeconds: Int? get() = dsMenuCap.secondsLeft
    /** Beside the Local Wireless row on the automatic route (DS, 3DS); null elsewhere (PSP, a sheet session, no link). */
    val localWirelessNow: String? get() = if (!launchPipeline.dsAutoRoute || host.gameCoreId == "ppsspp") null else
        LocalWirelessText.now(dsRoom.current == DsPresence.ROOM, dsRoom.current == DsPresence.SEEKING, dsRoom.others)
    /**
     * DS, 3DS and PSP local wireless: the game's radio went out, seeking (hosting or looking for a room, or alone in one) or
     * into a room with another device. The low-latency Wi-Fi lock is held only in a room and the broadcasts lock only while
     * not out; a sheet session has both from its launch, a PSP game on the automatic route the broadcasts lock. On the
     * automatic route a room ([dsWireless]; for PSP seeking too) plays as a session (no save, load, speed or reset
     * shortcuts: they would break it for every member) and the menu is Continue, Disconnect, Quit; otherwise the full
     * menu and shortcuts. A menu open meanwhile holds the core the way the room now asks: running for the members, or
     * paused once alone.
     */
    private fun onDsPresenceChanged(presence: DsPresence) {
        launchPipeline.dsRoomChanged(presence == DsPresence.ROOM)
        host.retroView?.runWhilePaused = keepsRoomWhilePaused
        launchPipeline.dsWirelessChanged(presence != DsPresence.OUT)
        if (launchPipeline.dsAutoRoute) {
            if (launchPipeline.dsCableAuto) dsCable.wireless = presence != DsPresence.OUT
            host.speed.setSession(netplay = dsWireless)
            shortcuts.refreshTouchShortcuts()
            host.withMenu { it.setDsWireless(dsWireless) }
        }
        if (host.corePaused() && !host.quitting) host.holdCore()
        syncDsMenuCap()
        host.withMenu { it.setLocalWirelessNow(localWirelessNow) }
    }

    /** DS: a toast as devices join and leave the room (the 3DS core sends its own, with names). */
    private fun onDsOthersChanged(before: Int, now: Int) {
        if (launchPipeline.dsAutoRoute && host.gameCoreId == "melondsds") LocalWirelessText.change(before, now)?.let(dual::pictureToast)
        followDownloadPlayHost(now)
        dual.refreshDualPanel()   // the session card says how many are linked
        host.withMenu { it.setLocalWirelessNow(localWirelessNow) }
    }

    /** 3DS or DS Download Play: the downloaded game has started; its host is all it can play with. */
    @Volatile private var downloadPlayChildStarted = false
    private var downloadPlayHostGone: Job? = null

    /**
     * A Download Play child with no host left can only show its communication error, so the session ends as a quit:
     * when the core says the host left the room (other guests may stay), or once the room has stayed empty a few
     * seconds (a host restarting its wireless comes back within that). Not after the player's own Disconnect (the cap's
     * too), nor while the app is in the background, which leaves the room too, or lost the focus: back, the room is
     * checked afresh ([recheckDownloadPlayHost]), as a host that left meanwhile is never seen leaving.
     */
    private fun followDownloadPlayHost(others: Int) {
        if (!downloadPlayChildStarted || host.quitting) return
        if (others > 0) { downloadPlayHostGone?.cancel(); downloadPlayHostGone = null; return }
        if (downloadPlayHostGone?.isActive == true) return
        downloadPlayHostGone = activity.lifecycleScope.launch { endDownloadPlaySession(DOWNLOAD_PLAY_HOST_GONE_MS) }
    }

    private suspend fun endDownloadPlaySession(afterMs: Long) {
        delay(afterMs)
        if (host.quitting || host.focusPaused || !localWirelessShownOn() || !host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        NxLog.i(TAG_LOG, "Download Play: the host left, quitting")
        dual.pictureToast("The host left")
        delay(1500)
        if (!host.quitting) host.quitGame(chosen = false, autoState = false)
    }

    val keepsRoomWhilePaused: Boolean get() = host.isN3ds && dsRoom.current == DsPresence.ROOM

    fun syncDsMenuCap() = dsMenuCap.sync(dsHeldInRoom(host.menuOpen, host.focusPaused, host.quitting, dsRoom.current == DsPresence.ROOM))

    /**
     * The room again after a leave for the background or a lost focus (a system dialog, such as the USB cable's). On the
     * automatic route only while Local Wireless shows On: a session that fell back to it shows Off ([leaveLinkSession])
     * and may still be a session in Azahar until its next frame, where a rejoin would put it back in the room it left.
     */
    fun rejoinSessionRoom() {
        if (!launchPipeline.dsAutoRoute || localWirelessShownOn()) LibretroNetplay.dsRejoin()
        recheckDownloadPlayHost()
    }

    /**
     * The empty-room wait again, since one that ended while the focus was gone did nothing: a rejoin that finds the host
     * cancels it ([followDownloadPlayHost]).
     */
    fun recheckDownloadPlayHost() {
        downloadPlayHostGone?.cancel(); downloadPlayHostGone = null
        followDownloadPlayHost(dsRoom.others)
    }

    fun localWirelessShownOn(): Boolean = when {
        host.isNds -> NdsOptions.localWireless(host.frontendValues)
        host.isN3ds -> N3dsOptions.localWireless(host.frontendValues)
        else -> false
    }

    /**
     * 3DS Download Play: the client names the child it is about to start ([N3dsDownloadPlayHandoff.PICK_FILE]); the full
     * game's own core options go to the core before the restart, then the answer lets the client go on. A game never
     * launched here, or one with no settings of its own, starts on the row's.
     */
    fun watchDownloadPlayPick(azahar: File, config: File) {
        val pick = File(azahar, N3dsDownloadPlayHandoff.PICK_FILE)
        val failed = File(azahar, N3dsDownloadPlayHandoff.FAILED_FILE)
        activity.lifecycleScope.launch(Dispatchers.IO) {
            pick.delete()   // a stale one from a session that ended mid-hand-off
            failed.delete()
            var hostLeft = -1
            while (isActive) {
                if (downloadPlayChildStarted) hostLeft = checkDownloadPlayHostLeft(hostLeft)
                // The named game did not start: the client is back, on its one screen.
                if (failed.isFile) {
                    failed.delete()
                    if (downloadPlayChildStarted) {
                        downloadPlayChildStarted = false
                        withContext(Dispatchers.Main) { showDownloadPlayClient() }
                    }
                }
                if (pick.isFile) {
                    val child = runCatching { pick.readText() }.getOrDefault("")
                    pick.delete()
                    val live = N3dsDownloadPlayHandoff.parentOf(child)?.let { parent ->
                        val name = runCatching { N3dsDownloadPlayHandoff.titles(File(config, N3dsDownloadPlayHandoff.INDEX_FILE).readText())[parent] }.getOrNull()
                        val game = name?.let { File(config, "$it.cfg") }?.takeIf { it.isFile }
                        game?.let { NxLog.i(TAG_LOG, "3DS Download Play: ${it.name}'s own settings for the child") }
                        game?.let { N3dsDownloadPlayHandoff.liveOptions(CoreConfig.parse(it.readText()).values) }
                    }.orEmpty()
                    val ack = { runCatching { File(azahar, N3dsDownloadPlayHandoff.ACK_FILE).apply { parentFile?.mkdirs() }.writeText("ok") } }
                    // The ack lets the client restart into the child: only once the options are with the core, which
                    // reads them at its next frame's start, before the restart that frame can run.
                    val queued = live.isNotEmpty() && withContext(Dispatchers.Main) {
                        val view = host.retroView ?: return@withContext false
                        // The full game's values, for this session only: a save keeps the row's own.
                        host.addForcedOptions(live.keys)
                        view.queueEvent {
                            runCatching { view.updateVariables(*live.map { (k, v) -> Variable(k, v) }.toTypedArray()) }
                            ack()
                        }
                        true
                    }
                    if (!queued) ack()
                    downloadPlayChildStarted = true
                    withContext(Dispatchers.Main) { restoreDownloadPlayLayout() }
                }
                delay(250)
            }
        }
    }

    /** DS Download Play: the core says when the game it received booted; from then on its host is followed as on 3DS. */
    fun watchDsDownloadPlay() {
        activity.lifecycleScope.launch(Dispatchers.IO) {
            var hostLeft = -1
            while (isActive) {
                if (!downloadPlayChildStarted && LibretroNetplay.dsDownloadPlayStarted()) {
                    downloadPlayChildStarted = true
                    withContext(Dispatchers.Main) { restoreDownloadPlayLayout() }
                }
                if (downloadPlayChildStarted) hostLeft = checkDownloadPlayHostLeft(hostLeft)
                delay(250)
            }
        }
    }

    val downloadPlayClientShowing: Boolean get() = downloadPlayLayout != null
    val downloadPlayRow: Boolean get() = launchPipeline.ndsDownloadPlay || launchPipeline.n3dsDownloadPlayDirs != null

    fun frontendValuesToSave(): Map<String, String> =
        DownloadPlayScreen.toSave(host.frontendValues, downloadPlayLayout, n3ds = host.isN3ds).let {
            if (downloadPlayRow) DownloadPlayWireless.toSave(it, n3ds = host.isN3ds) else it
        }

    /** The frontend values to apply when the menu restores the [stored] ones. */
    fun frontendValuesRestored(stored: Map<String, String>): Map<String, String> =
        if (downloadPlayRow) DownloadPlayWireless.restored(stored, now = host.frontendValues, n3ds = host.isN3ds) else stored

    /** The client again (a game that did not start): its one screen and its menu, the player's layout kept aside. */
    private fun showDownloadPlayClient() {
        if (downloadPlayLayout != null) return
        downloadPlayLayout = host.frontendValues
        host.applyFrontend(DownloadPlayScreen.single(host.frontendValues, n3ds = host.isN3ds))
        host.withMenu { it.setDownloadPlayClient(true) }
    }

    /** The received game plays on both screens, as the player lays them out. */
    private fun restoreDownloadPlayLayout() {
        val stored = downloadPlayLayout ?: return
        downloadPlayLayout = null
        host.applyFrontend(DownloadPlayScreen.restored(host.frontendValues, stored, n3ds = host.isN3ds))
        host.withMenu { it.setDownloadPlayClient(false) }
    }

    /** The core's count of hosts gone, against the last one [seen]: a new one ends the session at once. The count now. */
    private suspend fun checkDownloadPlayHostLeft(seen: Int): Int {
        val now = LibretroNetplay.dsHostLeft()
        if (seen in 0 until now) withContext(Dispatchers.Main) {
            downloadPlayHostGone?.cancel()
            downloadPlayHostGone = activity.lifecycleScope.launch { endDownloadPlaySession(0) }
        }
        return now
    }

    /** Leaves the room with the game running: on the automatic route, Local Wireless switched off (PSP has no row). */
    fun disconnectDs() {
        val values = if (launchPipeline.dsAutoRoute) localWirelessShownOff() else null
        if (values != null) return switchLocalWireless(values)
        LibretroNetplay.dsLeaveNow()
        dsRoom.check()
    }

    /** The DS or 3DS console's Local Wireless row key; null for any other console. */
    val localWirelessKey: String? get() = when { host.isNds -> NdsOptions.LOCAL_WIRELESS; host.isN3ds -> N3dsOptions.LOCAL_WIRELESS; else -> null }

    /**
     * A leave shows Local Wireless Off for this launch (the stored setting untouched), so switching it on joins again.
     * The new values; null with no row, or one already off.
     */
    private fun localWirelessShownOff(): Map<String, String>? {
        val key = localWirelessKey ?: return null
        if (host.frontendValues[key] == N3dsOptions.LOCAL_WIRELESS_OFF) return null
        host.putFrontendValue(key, N3dsOptions.LOCAL_WIRELESS_OFF)
        host.withMenu { it.showFrontendValue(key, N3dsOptions.LOCAL_WIRELESS_OFF) }
        return host.frontendValues
    }

    /**
     * Local Wireless switched in the game: the new mode reaches the core on its next frame; off also leaves the room at
     * once, so the menu and locks follow now.
     */
    fun switchLocalWireless(values: Map<String, String>) {
        val on = if (host.isNds) NdsOptions.localWireless(values) else N3dsOptions.localWireless(values)
        val vars = launchPipeline.localWirelessSwitched(on)
        if (vars.isEmpty()) return
        if (!on) {
            LibretroNetplay.dsLeaveNow()
            dsRoom.check()
        }
        host.retroView?.let { view ->
            view.queueEvent { runCatching { view.updateVariables(*vars.map { (k, v) -> Variable(k, v) }.toTypedArray()) }.onFailure { NxLog.w(TAG_LOG, "switching local wireless failed", it) } }
        }
        // Directly: the menu holds frames, so an off and on there (or Disconnect then on) reach the core as no change.
        if (on) LibretroNetplay.dsRejoin()
        NxLog.i(TAG_LOG, "local wireless switched ${if (on) "on" else "off"}")
    }

    /**
     * The launch's link state (Local Wireless, the Wi-Fi addresses, the route) lives in the pipeline. A DS or 3DS game that
     * falls back to the automatic route leaves its room now: Azahar reads the new mode only on its next frame, which an
     * open menu holds back, and until then its session would still count as in a room for the menu, states and locks
     * ([rejoinSessionRoom] keeps it out meanwhile). The check lands the presence at once, and the cable watcher a launch
     * on that route starts (once) starts here. A PSP game is not taken out here: the runner takes it out of ad hoc on
     * the variables sent, and its presence going out and back in tells the watcher when the game's wireless is on.
     */
    fun leaveLinkSession(kind: NetplayLinkKind): Map<String, String> {
        val left = launchPipeline.leaveLinkSession(kind)
        if (kind != NetplayLinkKind.PSPLINK && launchPipeline.dsAutoRoute) {
            localWirelessShownOff()
            LibretroNetplay.dsLeaveNow()
            dsRoom.check()
            if (launchPipeline.dsCableAuto) dsCable.watch(launchPipeline.dsCableWithGame)
        }
        if (kind == NetplayLinkKind.PSPLINK && launchPipeline.dsCableAuto) dsCable.watch(launchPipeline.dsCableWithGame)
        return left
    }

    private companion object {
        const val DOWNLOAD_PLAY_HOST_GONE_MS = 4_000L   // a host restarting its wireless between menus is back within this
    }
}
