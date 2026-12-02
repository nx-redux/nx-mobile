package com.nxredux.mobile.moonlight

import kotlinx.coroutines.flow.StateFlow

/**
 * Moonlight inside NX Redux: the PCs running NVIDIA GameStream or Sunshine that this device streams from. The platform
 * (Android: the vendored Moonlight engine, `:moonlight`) implements [MoonlightController]; the menu (Tools → Moonlight,
 * Settings → Moonlight) draws and drives it. Nothing here knows about a screen.
 */

/** How the last poll of a PC went: [UNKNOWN] until one has answered, [OFFLINE] after several that did not. */
enum class MoonlightHostState { UNKNOWN, ONLINE, OFFLINE }

/**
 * A PC as the menu shows it. [paired]: this device may stream from it (meaningful while [state] is
 * [MoonlightHostState.ONLINE]). [address]: where it answers now, null while it does not. [runningAppId]: the app
 * running on it, a session to resume (0: none). [canWake]: its MAC address is known, so Wake-on-LAN can work.
 * [gameStream]: NVIDIA GameStream (discontinued) rather than Sunshine. [details]: the label and value of every fact
 * View details lists.
 */
data class MoonlightHost(
    val uuid: String,
    val name: String,
    val state: MoonlightHostState,
    val paired: Boolean,
    val address: String?,
    val runningAppId: Int,
    val canWake: Boolean,
    val gameStream: Boolean,
    val details: List<Pair<String, String>> = emptyList(),
) {
    val online: Boolean get() = state == MoonlightHostState.ONLINE
}

/** An app a paired PC streams. [art]: its box art as a `file://` path once fetched, else null. */
data class MoonlightApp(val id: Int, val name: String, val hdr: Boolean, val running: Boolean, val hidden: Boolean, val art: String?)

/** Why an app list can no longer be shown: its PC went offline, or no longer lists this device as paired. */
enum class MoonlightAppsEnd { OFFLINE, UNPAIRED }

/**
 * The open PC's apps. [loaded]: the PC answered with its list (false while the first request is out, an empty
 * [apps] then is "not here yet" rather than "no apps"). [end]: the list has to close ([MoonlightAppsEnd]).
 */
data class MoonlightApps(
    val hostUuid: String,
    val hostName: String,
    val apps: List<MoonlightApp>,
    val loaded: Boolean,
    val runningAppId: Int,
    val end: MoonlightAppsEnd? = null,
)

/** An action's result in words for the menu's pill ([ok]) or its Problem dialog (not [ok]). */
data class MoonlightOutcome(val ok: Boolean, val message: String)

/** How a pairing ended. */
sealed interface MoonlightPairResult {
    data object Paired : MoonlightPairResult
    data object WrongPin : MoonlightPairResult
    data object AlreadyInProgress : MoonlightPairResult
    /** The PC refused: with [sessionRunning] a running session blocks pairing, else it simply failed. */
    data class Failed(val sessionRunning: Boolean) : MoonlightPairResult
    data object Offline : MoonlightPairResult
    /** [cancelPairing] ended the wait for the PIN. */
    data object Cancelled : MoonlightPairResult
    data class Error(val message: String) : MoonlightPairResult
}

/** How adding a PC by its address ended. */
sealed interface MoonlightAddResult {
    /** [name]: the PC that answered. */
    data class Added(val name: String) : MoonlightAddResult
    data class Failed(val message: String) : MoonlightAddResult
}

/**
 * The Moonlight engine as the menu needs it. One instance per process. [startUpdates] and [stopUpdates] bracket a time
 * the menu shows PCs or apps: discovery and polling run only then. Every `suspend` function may run off the main
 * thread; the StateFlows are safe to read from any.
 */
interface MoonlightController {
    /** Every known PC (discovered or added), sorted by name: updated while updates run. */
    val hosts: StateFlow<List<MoonlightHost>>

    /** The PC whose apps are open ([openApps]), null with none. */
    val apps: StateFlow<MoonlightApps?>

    /** Starts discovery and polling of the known PCs (idempotent). */
    fun startUpdates()

    /** Stops them; the PCs found so far stay in [hosts]. */
    fun stopUpdates()

    /** Adds the PC at [address] (an IP, a name, optionally `:port`); it joins [hosts] once it answers. */
    suspend fun addHost(address: String): MoonlightAddResult

    /** A fresh PIN for [pair]: four digits the person types on the PC. */
    fun newPin(): String

    /** Pairs with [uuid] showing [pin] to be typed on the PC; returns once the PC's side finished, or [cancelPairing]. */
    suspend fun pair(uuid: String, pin: String): MoonlightPairResult

    /** Ends the wait of a running [pair] for the PIN. */
    fun cancelPairing()

    /** Sends Wake-on-LAN to [uuid]. */
    suspend fun wake(uuid: String): MoonlightOutcome

    /** Forgets [uuid]: it leaves [hosts] (a PC on the network is found again) with its box art and hidden apps. */
    fun delete(uuid: String)

    /** Starts watching [uuid]'s apps into [apps]: the saved list at once, the PC's list as it answers. */
    fun openApps(uuid: String)

    fun closeApps()

    /** Hides or shows one of [uuid]'s apps in its list (a hidden one still lists under Show hidden apps). */
    fun setHidden(uuid: String, appId: Int, hidden: Boolean)

    /** Streams [appId] of [uuid] (the running app: resume); null once Moonlight's screen opened, else why not. */
    fun start(uuid: String, appId: Int): String?

    /** Ends the session running on [uuid]. */
    suspend fun quit(uuid: String): MoonlightOutcome

    /** Moonlight's connection test (the ports its streams need, against its test server): the result in words. */
    suspend fun testNetwork(): String

    val settings: MoonlightSettings

    /** The bottom screen's Keys tab: its buttons and macros, edited in the menu ([PadButtons]). */
    val pad: PadButtons

    /** Input into the stream in progress ([StreamInput.streaming]: one is connected), and what the trackpad panel reads: the menu's own Controls page. */
    val input: StreamInput
    val panelPrefs: StreamPanelPrefs

    /** Ends this device's stream; the app keeps running on the PC, to resume later. */
    fun disconnect()
}
