package com.nxredux.mobile.runner

import androidx.core.content.edit
import com.nxredux.mobile.BuildConfig
import com.nxredux.mobile.DebugLogFile
import com.nxredux.mobile.DsDownloadPlayFiles
import com.nxredux.mobile.N3dsDownloadPlayFiles
import com.nxredux.mobile.R
import com.nxredux.mobile.cheats.CheatFolders
import com.nxredux.mobile.cheats.CheatSet
import com.nxredux.mobile.cheats.DolphinCheats
import com.nxredux.mobile.cheats.DolphinPatches
import com.nxredux.mobile.cheats.Ps2PatchSet
import com.nxredux.mobile.cheats.Ps2Patches
import com.nxredux.mobile.gametime.GameTimeRecorder
import com.nxredux.mobile.gametime.GameTimeService
import com.nxredux.mobile.gpudriver.AndroidGpuDrivers
import com.nxredux.mobile.gpudriver.GameCrashNotice
import com.nxredux.mobile.gpudriver.GpuDriver
import com.nxredux.mobile.gpudriver.GpuDriverChoice
import com.nxredux.mobile.gpudriver.GpuDriverCrash
import com.nxredux.mobile.gpudriver.GpuDriverCrashSettle
import com.nxredux.mobile.layout.DeviceTraits
import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.library.ArcadeCompanions
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.MsuSets
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.NaomiSets
import com.nxredux.mobile.library.disc.DiscProbe
import com.nxredux.mobile.lowLatencyWifiLock
import com.nxredux.mobile.netplay.DcNetplaySaves
import com.nxredux.mobile.netplay.GgpoSession
import com.nxredux.mobile.netplay.NetplayCoreOptions
import com.nxredux.mobile.netplay.NetplayCores
import com.nxredux.mobile.netplay.NetplayLinkKind
import com.nxredux.mobile.netplay.NetplayLinkOptions
import com.nxredux.mobile.netplay.NetplayPads
import com.nxredux.mobile.netplay.NetplaySession
import com.nxredux.mobile.netplay.NetplaySessionDir
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.netplay.WifiNetworks
import com.nxredux.mobile.netplay.cablelink.PairSaveCheckpoint
import com.nxredux.mobile.options.AudioOptions
import com.nxredux.mobile.options.ConfigSource
import com.nxredux.mobile.options.CoreConfig
import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.options.FrontendSettings
import com.nxredux.mobile.options.GpuDriverOptions
import com.nxredux.mobile.options.GraphicsApiOptions
import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.options.OverlayResolver
import com.nxredux.mobile.options.OverlaySets
import com.nxredux.mobile.options.PadOptions
import com.nxredux.mobile.options.Ps2Options
import com.nxredux.mobile.options.PspOptions
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.options.ShaderOptions
import com.nxredux.mobile.options.TurboValues
import com.nxredux.mobile.options.VulkanFallback
import com.nxredux.mobile.options.WiiOptions
import com.nxredux.mobile.options.WiiuOptions
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_COMPANION_NAMES
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_COMPANION_URIS
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_CONTENT_URI
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_CORE_FILE
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_CORE_ID
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_DISCS
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_FILE_NAME
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_FOLDER_URI
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_FORCE_GLES
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_GAME_PATH
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_LOAD_MODE
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_OPTIONS
import com.nxredux.mobile.runner.GameActivity.Companion.EXTRA_SYSTEM_SETS
import com.nxredux.mobile.runner.GameNetplay.Companion.EXTRA_NETPLAY_ROLE
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.AndroidDeviceInfo
import com.nxredux.mobile.settings.GameRumble
import com.nxredux.mobile.settings.PlayerName
import com.nxredux.mobile.settings.Prefs
import com.nxredux.mobile.shortcuts.Shortcuts
import com.nxredux.mobile.skin.GlassScreen
import com.nxredux.mobile.skin.SkinPlacement
import com.nxredux.mobile.storage.AndroidHomeLocator
import com.nxredux.mobile.storage.AndroidRefs
import com.nxredux.mobile.storage.AndroidRomsSources
import com.nxredux.mobile.storage.DataRoot
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.LibchdrSectors
import com.nxredux.mobile.storage.NdsDsvSave
import com.nxredux.mobile.storage.NxPaths
import com.nxredux.mobile.test.NxTestResults
import com.nxredux.mobile.tools.CheatsRoot
import com.nxredux.mobile.ui.ingame.InGameMenuModel
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import android.os.Build
import android.os.Process
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.LibretroDroid
import com.swordfish.libretrodroid.LibretroNetplay
import com.swordfish.libretrodroid.NxLog
import com.swordfish.libretrodroid.Variable
import com.swordfish.libretrodroid.VirtualFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What [LaunchPipeline] needs from [GameActivity]: its controllers, what the launch reads, and the state the launch
 * settles. Built by the activity for the pipeline alone, so these setters stay out of every other class's reach. Each
 * stage sets them in place, not at its end: later reads in the same stage, and a menu opened mid-load, rely on them.
 */
internal interface LaunchHost : GameScreenHost {
    val input: GameInputRouter
    val padLayout: PadLayoutController
    val renderer: FrontendRenderer
    val dual: DualScreenController
    val shortcuts: ShortcutsMicController
    val saves: SaveSession
    val wii: WiiDolphinController
    val cheats: GameCheats
    val n3dsSync: N3dsCoreSync
    val wiiuMotion: WiiuMotionController
    val res3d: Res3dController
    val gameNetplay: GameNetplay
    val speed: SpeedController
    val settings: AndroidAppSettings
    val refs: AndroidRefs
    val gameRumble: GameRumble
    val launchRecords: LaunchRecords
    val launchId: Long
    val intentTag: String?
    val intentTitle: String?
    val netplay: NetplaySession?
    val achievements: AchievementsBridge?
    val focusPaused: Boolean
    val gameReady: Boolean
    val menuOpen: Boolean
    val isDolphin: Boolean
    val isDc: Boolean
    val isN3ds: Boolean

    var dataRoot: File
    var overlayRoots: Overlays.Roots
    var shaderRoots: Shaders.Roots
    var paths: NxPaths
    var gameTag: String
    var gameCoreId: String
    var playerCount: Int
    var rumbles: Array<RumbleMotor>
    var canRewind: Boolean
    var canSaveStates: Boolean
    var padMap: PadMap
    var buttonMap: ButtonMap
    var segaPad: SegaPad?
    var segaHeader: SegaPad?
    var n3dsTitle: N3dsTitle?
    var n3dsNew: Boolean
    var ndsRenderMode: String?
    var ndsFellBack: Boolean
    /** The custom GPU driver this launch loads; null: the system driver, or not on Vulkan. */
    var launchedDriver: GpuDriver?
    var graphicsForcedOptions: Set<String>
    var frontendValues: Map<String, String>
    /** A Download Play row's own layout while its client shows the top screen alone ([DownloadPlayScreen]); null otherwise. */
    var downloadPlayLayout: Map<String, String>?
    var configStore: CoreConfigStore?
    var configSource: ConfigSource
    var lockedOptions: Set<String>
    var storedValues: Map<String, String>
    /** The core options this launch started the core with, forced ones included. */
    var launchCoreValues: Map<String, String>
    var restartOnlyOptions: Set<String>
    var forcedOptions: Set<String>
    var hiddenValues: Map<String, Set<String>>
    var descriptorDefaults: Map<String, String>

    /** The game's view exists: from here the saves, the quit and every controller act on it. */
    fun onViewCreated(view: GLRetroView)
    /** The first frame rendered: the battery save and the auto state may be written from here. */
    fun onGameReady()
    /** The core's stall watch, from the view's creation to the end of onDestroy, at [core]'s limits. */
    fun startCoreWatchdog(core: CoreDescriptor?, stalledMillis: () -> Long)
    /** Game time's session for this launch, as onStart and onStop keep it from here. */
    fun startGameTime(rec: GameTimeRecorder)

    fun fail(message: String, title: String = GameActivity.START_FAILED)
    /** A one-button notice the launch waits on; returns once the player has answered; false when the screen is gone and it was never shown. */
    suspend fun confirmNotice(message: String): Boolean
    /** [record] false: the core's Vulkan failure is not recorded (a custom driver failed); [notice]: the toast. */
    fun relaunchOnGles(record: Boolean = true, notice: String = VulkanFallback.NOTICE)
    /** The custom driver could not start: the same launch again on the system driver ([GameActivity.EXTRA_FORCE_SYSTEM_DRIVER]). */
    fun relaunchOnSystemDriver()
    /** The first frame is up: the crash marker goes after [GpuDriverCrash.CLEAR_AFTER_MS]. */
    fun clearDriverMarkerLater()
    /**
     * Writes the custom-driver crash marker ([GpuDriverCrash.encode]), blocking until it is on disk: off the main thread.
     * Nothing once the screen is destroyed; a write in flight then is cleared by it ([GpuDriverMarkerGuard]).
     */
    fun markDriverLaunch(marker: String): Boolean
    /** Clears the marker [markDriverLaunch] wrote (blocking, off the main thread): the driver failed its preflight. */
    fun clearDriverLaunchMarker()
    fun quitGame(chosen: Boolean, autoState: Boolean)
    fun isLandscape(): Boolean
    fun screenClass(): ScreenClass
    fun relayoutPad()
    fun dropPadProfile()
    fun applyFrontend(values: Map<String, String>)
    fun sendSegaPad(setting: String)
    fun offerLayoutTip()
    fun ensureNotificationsView()
    /** [GameNotices.launchNotice]. */
    fun launchNotice(msg: String)
    fun publishMenuFrontend()
    fun publishMenuShaders()
    fun withMenu(block: (InGameMenuModel) -> Unit)
    fun publishNds3d(model: InGameMenuModel)
    fun prepareAchievements(tag: String, romFileName: String, content: ContentRef, inner: File?)
    fun onAchievementEvent(e: RaEvent)
    /** A core's on-screen message, shown as the in-game toast when it is worth it ([CoreMessageToasts]). */
    fun showCoreMessage(m: GLRetroView.CoreMessage)
    /** The core's text entry (the Wii U software keyboard) opened or closed: the app's text box answers it. */
    fun onCoreTextInput(t: GLRetroView.TextInput)
}

/**
 * The game's start, from the launch intent to its first frame, in stages run in order on the main thread:
 * [resolveConfig] (the core, the config, the frontend values, the shortcuts, the 3DS layout options, a link session's
 * engine), [prepareContent] (the data root's saves, an archive's unpack, the BIOS checks, the headers read from the
 * content), [buildViewData] (the runner's data, a real-path copy), [attachView] (the view, its flows and observers) and
 * [onFirstFrame]. A refusal shows the could-not-start dialog ([GameActivity.fail]) and ends the run. Holds the RomCache
 * entries the launch took until the screen is destroyed ([onDestroy]). The state it sets is [host]'s.
 */
internal class LaunchPipeline(private val host: LaunchHost) {
    /** The Controller Type the core was launched with (Sega pad tags only), to catch up a change made during load. */
    private var launchedSegaSetting: String? = null
    /** This launch asked the core for Vulkan (Display → Graphics API): a failure to start it relaunches on GLES. */
    @Volatile private var launchedOnVulkan = false
    /** Auto is Vulkan for this launch's custom driver alone ([GraphicsApiOptions.autoForDriver]): its failure goes to OpenGL ES. */
    @Volatile private var launchedAutoForDriver = false
    @Volatile private var launchEnv: Map<String, String?> = emptyMap()   // Graphics API's core environment for this launch
    /** A 3DS launch's player name (Settings → System → Player name, else the device's). */
    private var playerName = ""
    /**
     * Held while a game may hold a local wireless room ([holdBroadcasts]): a sheet session and a PSP game on the automatic
     * route from launch, a DS or 3DS game on the automatic route only while its wireless is on ([dsWirelessChanged]).
     */
    private var broadcasts: WifiManager.MulticastLock? = null
    /** A Wii U game's local online (the server, or the device it plays on), for the session. */
    private var wiiuOnline: WiiuLocalOnline? = null
    /** Set by onDestroy: a Wii U election that ends after it stops at once. */
    private var destroyed = false
    /** Held while a DS, 3DS or PSP game is in a room outside a session ([dsRoomChanged]; a session's is [GameNetplay]'s). */
    private var dsWifi: WifiManager.WifiLock? = null
    /**
     * Follows the Wi-Fi for a linked game: the network the link's sockets are pinned to is a handle that dies when the
     * phone joins another access point, and a socket made after that would go unpinned.
     */
    private var wifiWatch: ConnectivityManager.NetworkCallback? = null

    private fun watchWifi() {
        if (wifiWatch != null) return
        val cm = host.activity.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return
        val watch = object : ConnectivityManager.NetworkCallback() {
            // The callback's own network: what the manager answers inside a callback can still be the old one.
            private var current: Network? = null
            override fun onAvailable(network: Network) {
                current = network
                LibretroNetplay.dsSetNetwork(network.networkHandle)
                pspAddressChanged(cm, network)
            }
            override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
                if (network == current) pspAddressChanged(cm, network)
            }
            override fun onLost(network: Network) {
                if (network != current) return
                current = null
                LibretroNetplay.dsSetNetwork(0L)
                if (pspWatched) host.activity.runOnUiThread { pspWifi = null }
            }
        }
        // The request's default NOT_VPN keeps the USB cable's VPN (it carries the Wi-Fi transport too) out of it.
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        runCatching { cm.registerNetworkCallback(request, watch) }.onSuccess { wifiWatch = watch }
    }

    /** A PSP game with its ad hoc link on (a sheet session's, or Local Wireless outside one): its Wi-Fi addresses are followed. */
    @Volatile private var pspWatched = false
    /**
     * A linked PSP game's Wi-Fi addresses (own, broadcast) as the Wi-Fi has them now; null while there is no Wi-Fi or it
     * has no address. Main thread, as the two below.
     */
    private var pspWifi: Pair<String, String>? = null
    /** The Wi-Fi addresses the runner was given last (null: none, as for a launch without Wi-Fi or a session on the cable). */
    private var pspGiven: Pair<String, String>? = null
    /**
     * A PSP sheet session over the USB cable, until its Disconnect: the runner runs on the cable's addresses, which a
     * Wi-Fi update would replace ([NetplayLinkOptions.pspWifiUpdate]).
     */
    private var pspOnCable = false
    /**
     * The game's first frame has come: the core is loaded, so a variables update stays. One queued before the core's
     * load is cleared by it, so a Wi-Fi address that came up while the game loaded waits for this ([onFirstFrame]).
     */
    private var pspRunning = false

    /**
     * A linked PSP game on a Wi-Fi that came up, went without an address or changed it (another access point, a new
     * lease): the addresses are recorded for a session's Disconnect ([leavePspSession]) and given to the runner
     * ([pspGive]). On the main thread, where that Disconnect reads and sends the same addresses, so the two queue to the
     * runner in order.
     */
    private fun pspAddressChanged(cm: ConnectivityManager, network: Network) {
        if (!pspWatched) return
        val link = WifiNetworks.address(cm, network)
        val self = link?.address?.hostAddress
        val broadcast = WifiNetworks.broadcast(link)?.hostAddress
        host.activity.runOnUiThread {
            pspWifi = if (self != null && broadcast != null) self to broadcast else null
            pspGive()
        }
    }

    /**
     * The runner gets the Wi-Fi's own address and broadcast as variables when they are new to it, so it stops hearing its
     * own announcements as another device's and this device's server is announced, and logged in to, at the new address;
     * a game launched without Wi-Fi starts serving and following on it. The runner takes a same-role change live. Only
     * once the game runs ([pspRunning]). Main thread.
     */
    private fun pspGive() {
        if (!pspRunning) return
        val wifi = pspWifi
        val update = NetplayLinkOptions.pspWifiUpdate(pspOnCable, pspGiven, wifi?.first, wifi?.second)
        if (update.isEmpty()) return
        val view = host.retroView ?: return
        pspGiven = wifi
        NxLog.i(TAG_LOG, "PSP link: the Wi-Fi address is now ${wifi?.first}")
        val variables = update.map { (key, value) -> Variable(key, value) }.toTypedArray()
        view.queueEvent {
            runCatching { view.updateVariables(*variables) }
                .onFailure { NxLog.w(TAG_LOG, "PSP link: giving the runner the new address failed", it) }
        }
    }

    private fun unwatchWifi() {
        val cm = host.activity.applicationContext.getSystemService(ConnectivityManager::class.java)
        wifiWatch?.let { runCatching { cm?.unregisterNetworkCallback(it) } }
        wifiWatch = null
    }

    /**
     * A DS, 3DS or PSP game with a local wireless link: a sheet session's, or Local Wireless on outside one. The runner's
     * link plumbing (presence, leave, the Wi-Fi it is pinned to) is the same for the three.
     */
    var dsLinked = false
        private set
    /**
     * [dsLinked] outside a sheet session: the game's own radio finds rooms (the automatic route). Also a DS, 3DS or PSP
     * game whose sheet session was left with Local Wireless on ([leaveLinkSession]).
     */
    var dsAutoRoute = false
        private set
    /** [dsAutoRoute] for a core whose link can use the phone-to-phone cable ([NetplayCores.cableAuto]): its watcher runs only then. */
    var dsCableAuto = false
        private set
    /** The launch's core starts its cable with the game ([NetplayCores.cableWithGame]): the watcher's rule, whenever it runs. */
    var dsCableWithGame = false
        private set
    /** 3DS Download Play: Azahar's user folder (the client's hand-off file) and the 3DS config folder (the title index). */
    var n3dsDownloadPlayDirs: Pair<File, File>? = null
        private set
    /** This launch is DS Download Play's client: GameActivity follows the game it receives. */
    var ndsDownloadPlay = false
        private set

    /**
     * The automatic route's low-latency Wi-Fi lock, only while in a room: the DS waits on every member's reply each frame,
     * and Wi-Fi power saving's late wake-ups would slow the room, but outside one it would only cost battery.
     */
    fun dsRoomChanged(inRoom: Boolean) {
        if (!dsAutoRoute) return
        if (inRoom) {
            if (dsWifi == null) dsWifi = lowLatencyWifiLock(host.activity, "nxredux:nds-wireless")?.also { runCatching { it.acquire() } }
        } else {
            dsWifi?.let { runCatching { if (it.isHeld) it.release() } }
            dsWifi = null
        }
    }

    /**
     * The automatic route's broadcasts lock, only while the game's wireless is on (seeking, or in a room): with it the
     * Wi-Fi chip passes up every broadcast on the network, which in solo play or in the background only costs battery.
     */
    fun dsWirelessChanged(on: Boolean) {
        if (!dsAutoRoute || broadcastsFromLaunch) return
        if (on) holdBroadcasts() else dropBroadcasts()
    }

    /**
     * A PSP game on the automatic route keeps the broadcasts lock from launch: its finder has a second to hear a server
     * once the game enters ad hoc, and the presence watcher would take the lock only up to half a second into that.
     */
    private var broadcastsFromLaunch = false

    /** A PSP launch's Local Wireless option, a sheet session's included: its Disconnect falls back to the automatic route on it. */
    private var pspLocalWireless = false

    /** The same for a DS or 3DS launch (the console's own option), as switched in the game since ([localWirelessSwitched]). */
    private var dsLocalWireless = false

    /** The DS or 3DS core whose link this launch runs outside a sheet session or may fall back to; null for any other. */
    private var dsLinkCore: String? = null

    /** The Wi-Fi network's broadcast address now, for a room search; null when it has none. */
    private fun wifiBroadcast(): String? =
        WifiNetworks.broadcast(WifiNetworks.address(host.activity.getSystemService(ConnectivityManager::class.java)))?.hostAddress

    /**
     * The console's Local Wireless switched in the game to [on]: the link variables to send for a DS or 3DS game on the
     * automatic route, the Wi-Fi's broadcast address read again for a search. Empty otherwise: a sheet session keeps its
     * room (its Disconnect reads the new value), and other consoles read the option at launch. Main thread.
     */
    fun localWirelessSwitched(on: Boolean): Map<String, String> {
        val core = dsLinkCore ?: return emptyMap()
        dsLocalWireless = on
        if (!dsAutoRoute) return emptyMap()
        val broadcastKey = if (core == "azahar") NetplayLinkOptions.N3DS_BROADCAST else NetplayLinkOptions.NDS_BROADCAST
        val broadcast = if (on) wifiBroadcast() else null
        return NetplayLinkOptions.soloLocalWireless(core, on) + listOfNotNull(broadcast?.let { broadcastKey to it })
    }

    /** A DS, 3DS or PSP launch's [NetplayCores.cableAuto], for the automatic route a sheet session may fall back to. */
    private var dsCableCore = false

    /**
     * A DS, 3DS or PSP sheet session's Disconnect: the link variables to send. When they are the automatic route's, this
     * launch runs as one launched on it from here (the caller starts what the screen runs for it: the cable watcher).
     * Main thread.
     */
    fun leaveLinkSession(kind: NetplayLinkKind): Map<String, String> {
        if (kind == NetplayLinkKind.PSPLINK) return leavePspSession()
        // Read now: the Wi-Fi may have changed since launch, and a session never read it.
        val broadcast = if (!dsLocalWireless) null else wifiBroadcast()
        val left = NetplayLinkOptions.dsSessionLeft(kind, dsLocalWireless, broadcast)
        if (left.isNotEmpty()) {
            // The automatic route from here. The session held the broadcasts lock from launch; the automatic route holds
            // it only while the game's wireless is on ([dsWirelessChanged]).
            dropBroadcasts()
            dsCableAuto = dsCableCore
            dsAutoRoute = true
        }
        return left
    }

    /**
     * A PSP sheet session's Disconnect: the link variables to send ([NetplayLinkOptions.pspSessionLeft]). When they are
     * the automatic route's, this launch runs as one launched on it from here: the presence watcher (already running)
     * drives the menu, the speed rules and the locks as for a game launched outside a session, the broadcasts lock (held
     * since launch) stays, and the caller starts the cable watcher, which adopts a cable the sheet brought up. The
     * addresses sent are the Wi-Fi's as known now, never a USB session's cable ones, and from here the Wi-Fi's changes
     * reach the runner again. Main thread.
     */
    private fun leavePspSession(): Map<String, String> {
        val addresses = pspWifi
        val left = NetplayLinkOptions.pspSessionLeft(pspLocalWireless, addresses?.first, addresses?.second, overUsb = pspOnCable)
        pspOnCable = false
        if (NetplayLinkOptions.PSP_SELF in left) pspGiven = addresses
        if (left[NetplayLinkOptions.PSP_MODE] == NetplayLinkOptions.N3DS_AUTO) {
            broadcastsFromLaunch = true
            holdBroadcasts()
            dsCableAuto = dsCableCore
            dsAutoRoute = true
        }
        return left
    }

    private fun dropBroadcasts() {
        broadcasts?.let { runCatching { if (it.isHeld) it.release() } }
        broadcasts = null
    }

    private fun holdBroadcasts() {
        if (broadcasts != null) return
        val wifi = host.activity.applicationContext.getSystemService(WifiManager::class.java)
        broadcasts = runCatching { wifi?.createMulticastLock("nx-3ds-wireless")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()
    }
    companion object {
        /** Cores that send a video view map (our core patches add it). */
        private val VIDEO_VIEW_CORES = setOf("melondsds", "azahar")
        private const val KEY_FCEUMM_TURBO_SINCE = "fceumm_turbo_since"
        private const val SIMULATE_VULKAN_FAIL = "simulate_vulkan_fail"   // test-hook builds only: see attachView
        private const val MUPEN64PLUS_NEXT_ID = "mupen64plus_next"
        /** Beside a real-path cache copy: what it was copied from ([realPathCopyStamp]). */
        private const val REAL_PATH_STAMP = ".nxstamp"
        /** The consoles a Sega CD disc lists under: its own, and the Mega Drive's (a cue in a Genesis folder runs too). */
        private val SEGA_CD_CONSOLES = setOf("segacd", "md")
        /** flycast's log lines from a Dreamcast session's start (the GGPO patch's "NX GGPO: ..."). */
        private const val GGPO_LOG = "NX GGPO"
    }

    /** What [resolveConfig] settled that the later stages read. */
    private class LaunchConfig(
        val coreFile: String,
        val np: NetplaySession?,
        val tag: String,
        val title: String,
        val coreId: String,
        val descriptor: CoreDescriptor?,
        val players: Int,
        val content: ContentRef,
        val romFileName: String,
        val home: ContentRef?,
        val sessionDir: File?,
        val extraction: kotlinx.coroutines.Deferred<Boolean>,
        val shaderExtraction: Job,
        val realPath: Boolean,
        val companions: List<Pair<String, ContentRef>>,
        /** A loose multi-disc set's discs in order, the content first ([com.nxredux.mobile.library.DiscSets]); empty for any other game. */
        val discs: List<String>,
        /** The file Dolphin loads, once known: an archive's unpacked disc names its built-in cheats ([prepareContent]). */
        val dolphinContent: CompletableDeferred<String>,
        val netplayPad: NetplayPads.Pad?,
        val options: List<Variable>,
        /** The keys a lockstep session decides ([NetplayCoreOptions.unsaved]). */
        val sessionOptions: Set<String>,
        val linkOptions: Map<String, String>,
        val frontend: FrontendSettings,
    ) {
        /** The DS menu with no game ([DsMenu]): no file to open, hash or keep states for. */
        val dsMenu: Boolean get() = DsMenu.isMenu(content.value)
        /** 3DS Download Play: our bundled client in place of a game file ([N3dsDownloadPlay]). */
        val n3dsDownloadPlay: Boolean get() = N3dsDownloadPlay.isRow(content.value)
        fun option(key: String): String? = options.firstOrNull { it.key == key }?.value
    }

    /** What [prepareContent] found that the view's data and the load-failure message read. */
    private class PreparedContent(
        /** An archive's unpacked file, which the core gets by real path; null for content loaded as is. */
        val inner: File?,
        val systemDir: File,
        val savesDir: File,
        val sram: ByteArray?,
        val rtc: ByteArray?,
        val segaSetting: String?,
        val biosPresent: Set<String>,
        val archiveAsIs: Boolean,
        val naomiSets: NaomiSets,
        val naomiBios: String?,
        /** Core options that make a core without its BIOS run its built-in one; empty when the BIOS is there. */
        val hleOptions: Map<String, String>,
        /** The notice for an HLE launch that has not been told yet, toasted once the launch is read. */
        val hleNotice: String?,
    )

    // RomCache entries this game uses (its extraction, or its real-path copies): held so no sweep deletes them; released in onDestroy.
    private val cacheHolds = java.util.concurrent.ConcurrentLinkedQueue<String>()
    @Volatile private var cacheHoldsDrained = false   // set in onDestroy; a hold kept later (an unpack/copy that outlived us) is released at once
    private var resumeCover: ResumeCover? = null   // the resume's screenshot over the game until its frame shows (main thread only)
    private var noCover = false   // this launch shows none: nothing to resume, no screenshot, or it ended first

    /** A resume's screenshot is on its way and not on screen yet. Main thread only. */
    val coverDue: Boolean get() = !noCover && host.saves.resumePending && resumeCover?.visible != true

    suspend fun start() {
        try {
            val cfg = resolveConfig() ?: return
            val prepared = prepareContent(cfg) ?: return
            val data = buildViewData(cfg, prepared) ?: return
            attachView(cfg, prepared, data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The caller's scope has no handler: uncaught, this would end the game's process with nothing said.
            NxLog.e(TAG_LOG, "launch failed", e)
            host.fail("${host.intentTitle ?: "The game"} could not start: ${e.javaClass.simpleName}")
        } finally {
            noCover = true
        }
    }

    private fun totalRam(): Long =
        ActivityManager.MemoryInfo().also { host.activity.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem

    private fun refuse(message: String, title: String = GameActivity.START_FAILED): Nothing? { host.fail(message, title); return null }

    private suspend fun resolveConfig(): LaunchConfig? {
        with(host) {
            val coreFile = activity.intent.getStringExtra(EXTRA_CORE_FILE) ?: return refuse("No core given")
            // netplay: extras that make no session must not start an ordinary game on the real saves; a recreated session is over.
            if (activity.intent.hasExtra(EXTRA_NETPLAY_ROLE) && netplay == null && !gameNetplay.local) return refuse(NetplayText.FAILED, NetplayText.FAILED)
            if (gameNetplay.restored) return refuse(NetplayText.ENDED, NetplayText.FAILED)
            val np = netplay
            val tag = intentTag ?: "UNKNOWN"
            val title = intentTitle ?: "game"
            val coreId = activity.intent.getStringExtra(EXTRA_CORE_ID) ?: coreFile.removePrefix("lib").substringBefore("_libretro")
            // The tag's own descriptor: a tag view (SGB) carries its own extensions and defaults; the id alone would give plain mgba.
            val descriptor = CoreRegistry.forTag(tag)?.takeIf { it.id == coreId } ?: CoreRegistry.forId(coreId)
            DebugLogFile.nameGame(tag, coreId)
            // A core with no OpenGL ES renderer on a phone without Vulkan: refused before anything is unpacked or loaded.
            withContext(Dispatchers.IO) { GraphicsApiOptions.vulkanRefusal(descriptor?.vulkan) { LibretroDroid.isVulkanSupported() } }
                ?.let { return refuse(it) }
            if (WiiuRamWarning.due(tag, totalRam(), settings.wiiuRamWarned) && confirmNotice(WiiuRamWarning.MESSAGE)) settings.wiiuRamWarned = true
            val players = CoreRegistry.playersFor(tag, descriptor)
            playerCount = players
            // netplay: no slots, so every pad and the touch pad drive native port 0, the engine's local word.
            input.slots = if (players > 1 && np == null) PlayerSlots(players) else null
            // onCreate laid out before the slots existed: a pad benched in an earlier game counted there. Lay out again (only
            // when a benched pad is attached: one player, slots null, never re-lays out here).
            if (padLayout.layoutControllerNames() != padLayout.controllerNames()) relayoutPad()
            // Kept for one player: a key held through the load keeps its recorded send.
            if (input.inputs.count != players) input.inputs = PortInputs(players)
            rumbles = Array(players) { RumbleMotor(activity, gameRumble, phoneFallback = it == 0) }
            // A core that ignores codes still takes RAM patches (ramCheats).
            val cheatsOk = descriptor?.let { it.cheats || it.ramCheats } ?: true
            cheats.cheatsSupported = np == null && cheatsOk   // netplay: cheats would desync the other device
            cheats.patchesSupported = np == null && descriptor?.patches != null
            // A SAF document URI, or a file ref with All files access: opened only through [refs], never Uri.parse.
            val content = ContentRef(activity.intent.getStringExtra(EXTRA_CONTENT_URI) ?: return refuse("No content given"))
            val romFileName = activity.intent.getStringExtra(EXTRA_FILE_NAME)
                ?: withContext(Dispatchers.IO) { runCatching { refs.displayName(content) }.getOrNull() } ?: title
            // Binder calls to the menu process, so off the main thread; a menu process that cannot answer fails the launch, not the app.
            dataRoot = withContext(Dispatchers.IO) {
                runCatching { DataRoot.settled(host.activity) }.onFailure { NxLog.w(TAG_LOG, "data root unavailable", it) }.getOrNull()
            } ?: return refuse("The game's storage could not be reached. Try again.")
            // Bundled overlays and shaders: app-private for good.
            val privateRoot = DataRoot.private(activity)
            overlayRoots = Overlays.Roots.of(privateRoot, dataRoot)
            shaderRoots = Shaders.Roots.of(privateRoot, dataRoot)
            cheats.cheatsFolder = CheatFolders.primary(tag, romFileName)
            // The battery-save, clock and state names follow the handheld's save settings. The save setup waits
            // for the unpack (after the inner-file check below), since Use extracted file name names them after the
            // archive's inner file; the config and marker names never depend on the settings.
            paths = NxPaths(tag, coreId, romFileName, settings.saveNaming)
            showResumeCover(tag)   // the screenshot's name needs no save setting: up long before the core loads
            val home = AndroidHomeLocator(activity).current()   // a SAF tree or a file ref (the media home without access): BiosImport picks the tree
            // netplay: a session on a copy never touches the real saves: its session folder is its own.
            val sessionDir = if (np?.onCopy == true) NetplaySessionDir.dir(activity.filesDir) else null
            gameTag = tag
            gameCoreId = coreId
            // MainActivity does it too, in the menu process; here for a game started before that copy is in place. Not
            // awaited: it is locked across both processes, and a first-run or post-update copy (~10 MB) must not hold up the
            // game. Re-read once it is done.
            val extraction = lifecycleScope.async(Dispatchers.IO) { Overlays.extractBundled(host.activity) }
            val shaderExtraction = lifecycleScope.launch(Dispatchers.IO) { Shaders.extractBundled(host.activity) }
            restartOnlyOptions = descriptor?.restartOnlyOptions ?: emptySet()
            forcedOptions = descriptor?.lockedOptions ?: emptySet()
            hiddenValues = descriptor?.hiddenValues ?: emptyMap()
            val realPath = activity.intent.getStringExtra(EXTRA_LOAD_MODE) == "REAL_PATH"
            val companionNames = activity.intent.getStringArrayExtra(EXTRA_COMPANION_NAMES) ?: emptyArray()
            val companionUris = activity.intent.getStringArrayExtra(EXTRA_COMPANION_URIS) ?: emptyArray()
            val companions = companionNames.zip(companionUris).map { (name, ref) -> name to ContentRef(ref) }
            val discs = activity.intent.getStringArrayExtra(EXTRA_DISCS)?.toList() ?: emptyList()
            descriptorDefaults = optionExtras(activity.intent.getStringArrayExtra(EXTRA_OPTIONS) ?: emptyArray())
            // melonDS DS: GPU where the device has GLES 3.2, as a lowest-priority default; a stored value wins, none is written.
            if (coreId == NdsRenderer.CORE_ID_MELONDSDS) {
                val gles = (activity.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).deviceConfigurationInfo.reqGlEsVersion
                descriptorDefaults = NdsRenderer.defaults(gles) + descriptorDefaults
            }
            // A DS / 3DS game with no Mic button choice of its own: the app-wide switch's (so Restore Defaults reads it too).
            descriptorDefaults = AudioOptions.micButtonDefaults(tag, settings.micButtonShown) + descriptorDefaults
            // Before the frontend values are read: a core that follows the GPU has defaults that do too (Res3dConsole.defaultCap),
            // and so may the options its 3D Resolution sets (Res3dConsole.followsGpu).
            if (descriptor?.vulkan?.followsGpu == true || Res3dConsole.forTag(tag)?.takeIf { it.coreId == coreId }?.followsGpu == true) {
                DeviceTraits.gpu = AndroidDeviceInfo.gpu()
            }
            val store = CoreConfigStore(File(dataRoot, paths.consoleConfig), File(dataRoot, paths.gameConfig)).also { configStore = it }
            val (resolvedPair, rawConfigs) = withContext(Dispatchers.IO) {
                // fceumm's turbo default (Player 1): a cfg saved before it holds the old None as if picked ([FceummTurbo])
                if (coreId == "fceumm") store.migrateFceummTurbo(fceummTurboSince())
                val (console, perGame) = store.read()
                // 3DS Download Play: its full-speed defaults, under what the player set for the row.
                val (consoleFile, gameFile) = if (!N3dsDownloadPlay.isRow(content.value)) console to perGame else {
                    val rowDefaults = n3dsDownloadPlayDefaults(AndroidDeviceInfo.gpu(),
                        AndroidGpuDrivers(AndroidGpuDrivers.root(activity.filesDir), Build.VERSION.SDK_INT).installed().map { it.id },
                        chosen = console?.values?.get(GpuDriverOptions.KEY), appWide = settings.gpuDriver)
                    n3dsDownloadPlayConfigs(rowDefaults, console, perGame)
                }
                // The mapping reads both files: a game file without its own lines keeps the console's.
                (CoreConfig.resolve(descriptorDefaults, consoleFile, gameFile, forcedOptions, hiddenValues) to ButtonMap.fromFiles(perGame, console, tag)) to (console to perGame)
            }
            val (resolved, storedMap) = resolvedPair
            val (rawConsole, rawGame) = rawConfigs
            configSource = resolved.source
            lockedOptions = resolved.locked
            storedValues = resolved.values
            ndsRenderMode = resolved.values[NdsRenderer.RENDER_MODE]
            input.n3dsCoreValues(resolved.values)
            val savedCheats = CheatSet.savedFrom(resolved.values, resolved.source)
            if (descriptor?.patches == PatchSource.PS2_CARD && cheats.patchesSupported) {
                // The retired Widescreen / No-Interlacing options' stored values: the resolve drops locked keys.
                val raw = Ps2Patches.layered(rawConsole?.values, rawGame?.values)
                cheats.patchSet = Ps2PatchSet.start(Ps2Patches.initialEnabled(Ps2Patches.savedFrom(resolved.values, resolved.source), raw))
            } else if (cheats.patchesSupported) {
                cheats.patchSet = Ps2PatchSet.dolphin(Ps2Patches.savedFrom(resolved.values, resolved.source))
            }
            val dolphinContent = CompletableDeferred<String>()
            // Off the critical path: deferred when the game explicitly saved all cheats off (and no dual panel is up);
            // when savedCheats is null, .cht files may still have cheatN_enable = true defaults to apply on first frame.
            val loadCheats = { lifecycleScope.launch {
                val extensions = descriptor?.extensions.orEmpty()
                val resolvedSet = withContext(Dispatchers.IO) {
                    Cheats.resolve(CheatsRoot.of(host.activity), tag, romFileName, title, extensions) {
                        // PSP cheat files are named by serial ("[ULUS-10466]"), read only when Cheats/PSP has .cht files.
                        if (descriptor?.id == "ppsspp" && PspSerial.readable(romFileName)) PspSerialReader.read(refs, content, romFileName) else null
                    }.let { if (descriptor?.cheats == false) it.ramPatchesOnly() else it }   // its codes would do nothing
                }
                val combined = if (isDolphin) {
                    cheats.dolphinBuiltInPath = DolphinCheats.builtInFile(activity.filesDir.absolutePath, CoreRegistry.contentName(tag, dolphinContent.await()))
                    val builtIn = cheats.readDolphinBuiltIn()
                    // Dolphin writes its list at boot, only if absent: a first launch has none yet (see the first-frame re-resolve).
                    if (builtIn == null) { cheats.dolphinPlayerCheats = resolvedSet; cheats.dolphinSavedCheats = savedCheats.orEmpty() }
                    DolphinCheats.combine(builtIn, resolvedSet)
                } else resolvedSet
                cheats.cheatSet = savedCheats?.let(combined::withSaved) ?: combined
                cheats.publishCheats()
                // A lazy load that finishes after first frame must stay in sync with the core.
                if (gameReady && !quitting && cheats.cheatSet.hasEnabled()) retroView?.let(cheats::applyCheats)
            } }
            if (np == null) {
                if (savedCheats != null && savedCheats.isEmpty() && !dual.panelShown()) {
                    cheats.pendingCheatsLoad = loadCheats
                } else {
                    cheats.cheatsLoad = loadCheats()
                }
            }
            // netplay link: the cheats come once the session has ended and the game is a local one.
            if (np?.endsAsLocalGame == true) gameNetplay.localCheats = { cheats.cheatsSupported = cheatsOk; loadCheats() }
            // Resolved and decoded before the view exists, so the first frame already has its overlay. Only the
            // configured one (none by default): the full list is scanned when the in-game menu opens.
            // A DS or Wii U game starts split (every layout draws its screens as regions), which shows no overlay: none is
            // preloaded, and it counts as split until its first frame says otherwise, so the configured one never flashes.
            val shape = activity.windowShape()
            val wide = OverlayResolver.preferWide(shape.widthPx, shape.heightPx)
            val ndsAtStart = NdsOptions.appliesTo(tag) || WiiuOptions.appliesTo(tag)
            val configuredOverlay = if (ndsAtStart) null else FrontendSettings.parse(FrontendOptions.fromConfig(resolved.values)).overlay
            val (sets, preloaded) = if (configuredOverlay == null) {
                OverlaySets() to null
            } else withContext(Dispatchers.IO) {
                val found = Overlays.setsForName(overlayRoots, tag, configuredOverlay)
                val file = OverlayResolver.resolve(tag, found, configuredOverlay, wide)
                found to file?.let(renderer::decodeOverlay)
            }
            renderer.overlaySets = sets
            renderer.overlayBitmap = preloaded
            renderer.ndsSplit = ndsAtStart
            // nx_* (and legacy minarch_*) keys are frontend settings: never passed to the core.
            frontendValues = FrontendOptions.fromConfig(resolved.values, tag).let {
                if (SystemRows.isRow(content.value)) DownloadPlayWireless.on(it, n3ds = N3dsDownloadPlay.isRow(content.value)) else it
            }
            // netplay: both devices run the host's Controller Type when both sides sent theirs (NetplaySession.segaPad), the
            // single-player path then picks the pad; else Auto here and the session's fixed pad (NetplayPads).
            val sessionPad = np?.segaPad?.takeIf { PadMap.isSegaPadTag(tag) }
            if (np != null && PadMap.isSegaPadTag(tag)) frontendValues = frontendValues + (PadOptions.SEGA_PAD to (sessionPad ?: SegaPadType.AUTO))
            // onCreate laid out by the launch's word ([EXTRA_PAD_HIDDEN]; none from a test hook): a pad the game's settings
            // hide or show against it goes or comes now, not after the load, and the second screen's picture follows.
            val padHidden = FrontendSettings.parse(frontendValues).touchControlsHidden
            if (padHidden != padLayout.padHidden) {
                padLayout.padHidden = padHidden
                relayoutPad()
                dual.recheckPictureOn()
            }
            canRewind = descriptor?.rewind == true
            // The DS menu has none either: a state would hold the game it downloaded, which a relaunch cannot fetch again.
            canSaveStates = descriptor?.saveStates != false && !SystemRows.isRow(content.value)
            speed.setSession(netplay = np != null)   // first: the touch buttons [ShortcutsMicController.launch] builds follow the session
            shortcuts.launch(
                microphone = descriptor?.microphone == true, netplay = np != null, tag, Shortcuts.fromConfig(resolved.values),
                TurboValues.fromConfig(resolved.values), saveStates = canSaveStates,
            )
            buttonMap = storedMap
            val netplayPad = if (np != null) NetplayPads.forSession(tag, descriptor?.id, sessionPad) else null
            renderer.shaderValues = ShaderOptions.fromConfig(resolved.values)
            renderer.presetNames = emptyList()   // listed lazily when the in-game menu opens
            // 3DS with a second display: Azahar starts in the split's fixed layout, which replaces the rows' values below; launched
            // half-folded, its swap is pinned likewise ([DualScreen.n3dsForcedOptions]). The core never runs the user's swap
            // values then, so leaving split (or unfolding) puts back the stored ones. Not under netplay: a session changes no
            // core option once it runs, so an unfold could never put them back; it runs the user's swap, as it launched.
            val launchDual = dual.dualModeNow()
            // 3DS under video views (not in a session that locks its options): Azahar stays at its unswapped Default, which keeps its views on; the app
            // draws the player's layout and does SWAP itself ([FrontendRenderer.n3dsComposition], [N3dsSwap]).
            val npLocks = np?.locksOptions == true
            val n3dsViews = N3dsOptions.appliesTo(tag) && !npLocks && LibretroDroid.videoViewsOffered()
            renderer.n3dsViews = n3dsViews
            if (n3dsViews) {
                n3dsSync.n3dsSwapMode = resolved.values[DualScreen.N3DS_SWAP_MODE_KEY] ?: "Toggle"
                renderer.n3dsSwapped = N3dsSwap.initial(resolved.values)
            }
            val n3dsSplit = if (!N3dsOptions.appliesTo(tag)) null
                else if (n3dsViews) DualScreen.N3DS_VIEWS_CORE
                else DualScreen.n3dsForcedOptions(launchDual, n3dsSync.n3dsSkinStack() && !npLocks)
            if (n3dsSplit != null && !n3dsViews) dual.n3dsSwapBeforeSplit = DualScreen.n3dsSwapRestore(null, resolved.values)
            n3dsSync.n3dsSwapPinnedHalfFolded = N3dsOptions.appliesTo(tag) && !npLocks && n3dsSync.n3dsHalfFoldedPin(launchDual)
            // netplay: the options a lockstep session fixes replace the player's ([NetplayCoreOptions]).
            val storedCore = FrontendOptions.coreValues(resolved.values)
            val sessionOptions = if (np == null) emptySet() else NetplayCoreOptions.unsaved(np.coreId, np.role, storedCore)
            val options = (if (np == null) storedCore else NetplayCoreOptions.apply(np.coreId, np.role, storedCore))
                .filterNot { (k, _) -> k == N3dsOptions.LAYOUT && N3dsOptions.appliesTo(tag) }   // set from the row below
                .filterNot { (k, _) -> n3dsSplit?.containsKey(k) == true }
                .map { (k, v) -> Variable(k, v) } +
                // 3DS Large screen: the touch screen at half size (onConfigurationChanged follows a rotation); in portrait the
                // first layout makes it fill the height left ([onN3dsPictureSpace]).
                if (N3dsOptions.appliesTo(tag)) listOf(
                    Variable(N3dsOptions.STACKED_SMALL_PROPORTION, n3dsSync.n3dsProportion()),
                    Variable(N3dsOptions.TOUCH_MAIN_ONLY, N3dsOptions.TOUCH_MAIN_ONLY_OFF),
                    Variable(N3dsOptions.CURSOR_VISIBLE, N3dsOptions.cursorVisible(false)),   // stylus mode is off at launch
                    Variable(N3dsOptions.ANALOG_FUNCTION, N3dsOptions.analogFunction(false)),   // the C-stick only until stylus mode (it maps the C-stick at load)
                    // The locked core layout ([N3dsOptions.LAYOUT]) from the row in use; the descriptor's default is replaced.
                    Variable(N3dsOptions.LAYOUT, N3dsOptions.coreLayoutFor(frontendValues, isLandscape(), renderer.ndsControllerMode(), screenClass(), n3dsSync.n3dsSkinStack())),
                ).withN3dsSplit(n3dsSplit) else emptyList()
            options.firstOrNull { it.key == N3dsOptions.STACKED_SMALL_PROPORTION }?.value?.let { renderer.n3dsProportion = it }
            if (n3dsViews) {
                renderer.n3dsProportion = n3dsSync.n3dsProportion()
                renderer.n3dsComposeLayout = N3dsOptions.coreLayoutFor(frontendValues, isLandscape(), renderer.ndsControllerMode(), screenClass(), n3dsSync.n3dsSkinStack())
            }
            // The options the DS / 3DS screens are laid out by are known: the resume cover can go where its screen will be.
            renderer.layoutOptionsKnown = true
            resumeCover?.place()
            // netplay link: gambatte and Azahar get their link options; a GBA link engine starts now, before the core loads, so
            // a joiner learns the host's gpsp_serial or mgba_link_mode from its READY and runs with it (the handheld reloads instead).
            // Outside a session mGBA gets the real cable (NetplayLinkOptions.forSolo). Cable Link: the pair core's variables
            // (both GBAs on this phone, NetplayLinkOptions.forPair), session-only like the others.
            val linkKind = np?.linkKind
            // 3DS: the player's name in Azahar's room. Outside a session the game's local wireless finds other devices
            // itself while the console's Local Wireless option is on ([N3dsOptions.LOCAL_WIRELESS]); the link's variables
            // go either way, so the option can be switched in the game.
            val isPsp = coreId == "ppsspp"
            if (coreId == "azahar" || coreId == "melondsds" || isPsp || coreId == "cemu") playerName = PlayerName.resolve(settings.playerName, AndroidDeviceInfo.deviceName(activity))
            val n3dsRoomName = if (coreId != "azahar" && coreId != "melondsds") null else NetplayLinkOptions.n3dsRoomName(playerName, kotlin.random.Random.nextInt(10000))
            dsLinkCore = coreId.takeIf { n3dsRoomName != null }
            dsLocalWireless = n3dsRoomName != null &&
                if (coreId == "melondsds") NdsOptions.localWireless(frontendValues) else N3dsOptions.localWireless(frontendValues)
            dsCableCore = NetplayCores.cableAuto(coreId)
            dsCableWithGame = NetplayCores.cableWithGame(coreId)
            // A room answers other devices' searches, which arrive as broadcasts: Android drops those without this lock.
            // A DS or 3DS game outside a session takes it when its wireless goes on ([dsWirelessChanged]), a PSP one at launch (below).
            if (linkKind == NetplayLinkKind.N3DSLINK || linkKind == NetplayLinkKind.NDSLINK || linkKind == NetplayLinkKind.PSPLINK) holdBroadcasts()
            val n3dsBroadcast = n3dsRoomName?.let { wifiBroadcast() }
            // A DS room runs under its own MAC (a seed kept per install) so rooms tell its members apart.
            val ndsMac = if (coreId == "melondsds" && (np == null || linkKind == NetplayLinkKind.NDSLINK)) NetplayLinkOptions.ndsMac(settings.ndsMacSeed) else null
            // PSP: the ad hoc link runs in a sheet session, or outside one while Local Wireless is on, with or without a Wi-Fi
            // address (without one it plays over the cable only; [NetplayLinkOptions.forPsp]); WLAN is never on without the
            // link variables.
            val pspLink = if (isPsp) WifiNetworks.address(activity.getSystemService(ConnectivityManager::class.java)) else null
            val pspSelf = pspLink?.address?.hostAddress
            val pspBroadcast = WifiNetworks.broadcast(pspLink)?.hostAddress
            val pspOptions = if (!isPsp) emptyMap() else NetplayLinkOptions.forPsp(
                sessionOptions = np?.takeIf { linkKind == NetplayLinkKind.PSPLINK }?.let { NetplayLinkOptions.forSession(it, null) },
                localWireless = np == null && PspOptions.localWireless(frontendValues),
                self = pspSelf, broadcast = pspBroadcast, macSeed = settings.ndsMacSeed,
            )
            if (isPsp) pspLocalWireless = PspOptions.localWireless(frontendValues)
            val pspLinked = NetplayLinkOptions.PSP_MODE in pspOptions
            if (pspLinked) {
                pspWatched = true
                pspOnCable = np?.overUsb == true
                pspWifi = if (pspSelf != null && pspBroadcast != null) pspSelf to pspBroadcast else null
                pspGiven = pspWifi.takeUnless { pspOnCable }
            }
            if (pspLinked && np == null) {
                broadcastsFromLaunch = true
                holdBroadcasts()
            }
            dsLinked = ndsMac != null || (coreId == "azahar" && (np == null || linkKind == NetplayLinkKind.N3DSLINK)) || pspLinked
            if (dsLinked) {
                LibretroNetplay.dsSetNetwork(WifiNetworks.network(activity.getSystemService(ConnectivityManager::class.java))?.networkHandle ?: 0L)
                watchWifi()
                // A sheet session on the USB cable has no cable watcher of its own (the sheet brought the cable up): the
                // link is told here, so its sockets leave the Wi-Fi for the cable's addresses.
                if (np != null && dsCableCore) LibretroNetplay.dsSetCable(if (np.overUsb) 2 else 0)
            }
            dsAutoRoute = dsLinked && np == null
            dsCableAuto = dsAutoRoute && dsCableCore
            val linkOptions: Map<String, String> = (if (np == null) NetplayLinkOptions.forSolo(coreId, n3dsRoomName, n3dsBroadcast, ndsMac, dsLocalWireless) else when (linkKind) {
                null -> NetplayLinkOptions.forPair(np)
                NetplayLinkKind.GBLINK -> NetplayLinkOptions.forSession(np, null)
                NetplayLinkKind.N3DSLINK -> NetplayLinkOptions.forSession(np, null, n3dsRoomName)
                NetplayLinkKind.NDSLINK -> NetplayLinkOptions.forSession(np, null, n3dsRoomName, ndsMac)
                NetplayLinkKind.NETPACKET -> {
                    val own = NetplayLinkOptions.modeKey(np.coreId)?.let { key -> options.firstOrNull { it.key == key }?.value }
                    val mode = gameNetplay.connectLink(np, own) ?: return refuse(NetplayText.FAILED_CONNECT, NetplayText.FAILED)
                    NetplayLinkOptions.forSession(np, mode)
                }
                NetplayLinkKind.PSPLINK -> emptyMap()   // pspOptions
                NetplayLinkKind.DOLPHINLINK -> NetplayLinkOptions.forSession(np, null)
            }) + pspOptions
            val frontend = FrontendSettings.parse(frontendValues)
            return LaunchConfig(
                coreFile, np, tag, title, coreId, descriptor, players, content, romFileName, home, sessionDir, extraction,
                shaderExtraction, realPath, companions, discs, dolphinContent, netplayPad, options, sessionOptions, linkOptions, frontend,
            )
        }
    }

    private suspend fun prepareContent(cfg: LaunchConfig): PreparedContent? {
        with(host) {
            // An arcade set's BIOS that was not beside it must be in the system dir (Bios/FBN/ is copied there); a missing parent is
            // not refused (a non-merged clone carries its parent's ROMs), so only BIOS sets arrive here.
            val systemSets = activity.intent.getStringArrayExtra(EXTRA_SYSTEM_SETS)?.toList() ?: emptyList()
            // flycast's set table: a DC zip/7z named after one of its NAOMI/Atomiswave sets is loaded as is and needs its BIOS
            // archive (naomi.zip, awbios.zip ...) in <system>/dc/; any other DC zip/7z (a zipped disc) is unpacked below.
            val naomiSets = if (cfg.descriptor?.id == "flycast" && Names.isArchive(cfg.romFileName)) {
                withContext(Dispatchers.IO) { NaomiSetsAsset.get(host.activity) }
            } else NaomiSets.EMPTY
            val archiveAsIs = CoreRegistry.loadsArchive(cfg.tag, cfg.romFileName, naomiSets)
            val naomiBios = if (archiveAsIs) naomiSets.biosFor(Names.stripExtension(cfg.romFileName)) else null
            // The files this launch needs, looked up by name when a Bios folder will not list.
            val requiredBios = CoreRegistry.requiredBios(cfg.tag, cfg::option)
            val biosNames = requiredBios.flatMap { it.anyOf } +
                (systemSets + listOfNotNull(naomiBios)).flatMap { listOf("$it.zip", "$it.7z") }
            // Usually a stamp check: MainActivity pre-warms the copy after an update; if it is still running, this waits on its lock.
            val systemDir = withContext(Dispatchers.IO) { SystemFiles.ensure(host.activity) }
            // Bios/<TAG>/ lands in the core's BIOS folder: the system dir, or a subfolder of it (flycast's <system>/dc/).
            val biosDir = BiosFolders.subdir(cfg.tag).let { if (it.isEmpty()) systemDir else File(systemDir, it) }
            withContext(Dispatchers.IO) { BiosImport.sync(host.activity, cfg.home, BiosFolders.forTag(cfg.tag), biosDir, biosNames) }
            if (cfg.descriptor?.id == "cemu") {
                withContext(Dispatchers.IO) { GraphicPacksImport.sync(File(biosDir, "customGraphicPacks")) }
                // Before the core starts: the file Cemu reads, and the watch for the game going online.
                // Not cancellable as a whole: an inner withContext that changes dispatcher drops its result on a
                // cancellation, so a back-out mid-prepare would lose the watcher it started.
                withContext(NonCancellable) {
                    val online = withContext(Dispatchers.IO) { WiiuLocalOnline.prepare(host.activity, biosDir, WiiuOptions.localOnline(frontendValues)) }
                    if (destroyed) online?.stop() else wiiuOnline = online
                }
            }
            // An archive is unpacked into the cache first; the core gets the inner file by real path, and everything keyed by
            // romFileName (config, cheats, thumbnails; saves and states unless Use extracted file name is on) keeps the archive
            // name, as on the Brick; unless the tag's core loads the archive as is (fbneo's romsets and flycast's known sets:
            // the zip is the game).
            // Only a real unpack outlasts the delay and shows the toast; it is taken down with the unpack, not left over the game.
            val unpacked: Unpacked? = if (!Names.isArchive(cfg.romFileName) || archiveAsIs) null else {
                var unpackToast: android.widget.Toast? = null
                val unpacking = lifecycleScope.launch { delay(400); unpackToast = toast("Unpacking ${cfg.romFileName}…") }
                try {
                    val romExtensions = cfg.descriptor?.extensions ?: CoreRegistry.coreExtensions
                    withContext(Dispatchers.IO) {
                        // flycast names the VMU after the file it is given: unpacked as <archive stem>.<ext>, the VMU is <stem>.A1.bin.
                        Archives.extract(host.activity, cfg.content, cfg.romFileName, romExtensions, cfg.descriptor?.savesNamedAfterContent == true)
                            .also { keepCacheHold(it.file.parentFile!!.name) }
                    }
                } catch (e: ArchiveException) {
                    NxLog.w(TAG_LOG, "unpack failed: ${e.kind}", e)
                    return refuse(e.message ?: "Could not unpack ${cfg.romFileName}")
                } finally {
                    unpacking.cancel()
                    unpackToast?.cancel()
                }
            }
            val inner: File? = unpacked?.file
            val unpackedEntry = unpacked?.entryName
            val loadedName = inner?.name ?: cfg.romFileName
            cfg.dolphinContent.complete(loadedName)   // Dolphin names its cheat file after the inner disc, not the archive
            if (inner != null && cfg.descriptor != null && Names.extensionOf(inner.name) !in cfg.descriptor.extensions) {
                // Name a tag of the same console whose core runs the file only when one exists; otherwise the file is in the wrong folder.
                val alt = CoreRegistry.consoleOf(cfg.tag)?.tags?.firstOrNull { t ->
                    t != cfg.tag && CoreRegistry.forTag(t)?.let { Names.extensionOf(inner.name) in it.extensions } == true
                }
                return refuse(
                    "${cfg.romFileName} holds ${inner.name}, which ${cfg.descriptor.id} does not run. " +
                        if (alt != null) "Pick ${CoreRegistry.handheldTag(alt)} from the game's Emulator menu." else "Move it to the folder of the console it belongs to.",
                )
            }
            // minarch names saves after the unpacked file when Use extracted file name is on (ma_game.c): known only now.
            paths = paths.withInner(inner?.let { unpackedEntry })
            saves.open(if (cfg.np == null && canSaveStates) SaveStates(dataRoot, paths) else null)
            if (!settings.saveOnQuit) saves.unlinkAuto()
            // Single-screen launches defer scanning save-state slots until the in-game menu opens; dual-screen needs the strip now.
            if (dual.panelShown()) saves.refreshSlots()
            cfg.np?.let { gameNetplay.prepareSaves(it, cfg.tag, cfg.romFileName, dataRoot, paths) }
            // netplay: on a copy the battery save is the session folder's (read only: writeBatterySave skips it), under the
            // default names (the folder is mobile's own), with no clock file.
            val sessionPaths = if (cfg.sessionDir != null) NxPaths(cfg.tag, cfg.coreId, cfg.romFileName) else null
            // melonDS DS: a handheld Saves/NDS/<rom>.dsv that is the game's only save is played in place (not on a netplay copy).
            val dsvStem = if (cfg.coreId == NdsDsvSave.CORE_ID && cfg.sessionDir == null) paths.saveStem else null
            val battery = BatterySaves(cfg.sessionDir ?: File(dataRoot, paths.savesDir), sessionPaths ?: paths, dsvStem)
            val clock = if (cfg.sessionDir != null) null else ClockSave(File(dataRoot, paths.clock))
            saves.attachBattery(battery, clock)
            val pairFiles = if (cfg.sessionDir != null) null else AndroidCheckpointFiles(PairSaveFiles.sessionFile(activity.filesDir, paths), battery)
            if (cfg.np?.savesAtCheckpoints == true && pairFiles != null) gameNetplay.attachCheckpoint(pairFiles)
            val (sram, rtc) = withContext(Dispatchers.IO) {
                // Cable Link: a game process that died mid-session left the last save both phones agreed on; it is the real
                // save from now on, whatever this launch is.
                pairFiles?.let { f ->
                    runCatching { f.promotePending(File(dataRoot, paths.saveRam)) }
                        .onSuccess {
                            when (it) {
                                PairSaveCheckpoint.Commit.Written -> NxLog.i(TAG_LOG, "promoted a Cable Link session's verified save")
                                PairSaveCheckpoint.Commit.NothingVerified -> Unit
                                is PairSaveCheckpoint.Commit.NotWritten -> NxLog.e(TAG_LOG, "could not promote a Cable Link session's save", it.error)
                            }
                        }
                        .onFailure { NxLog.e(TAG_LOG, "could not promote a Cable Link session's save", it) }
                }
                battery.load() to clock?.load()
            }
            NxLog.i(TAG_LOG, "battery save: ${battery.loadedFrom ?: "none"}")
            if (BuildConfig.TEST_HOOKS) NxTestResults.write(activity, "battery", "loadedFrom" to battery.loadedFrom, "bytes" to (sram?.size ?: 0))
            // A damaged configured file is set aside as a .bak at the first save, then the game saves again. Not said for a
            // netplay copy: it is never written, so the file stays as it is.
            if (battery.damaged && cfg.sessionDir == null) launchNotice("Save file is damaged — it will be kept as a .bak when the game saves")
            if (!battery.writable) launchNotice(if (battery.loadedFrom == null) "Save file is damaged — not loaded" else "Save file is damaged — loaded ${battery.loadedFrom}, not saving")
            // Sega Controller Type (Console Settings): the cart header's I/O field under Auto, else the forced pad.
            val segaSetting = if (PadMap.isSegaPadTag(cfg.tag)) frontendValues[PadOptions.SEGA_PAD] ?: SegaPadType.AUTO else null
            if (segaSetting != null) {
                val header = if (!SegaHeader.readable(loadedName)) null else withContext(Dispatchers.IO) {
                    runCatching {
                        (inner?.inputStream() ?: refs.openInput(cfg.content))?.use { SegaHeader.padType(it.readUpTo(SegaHeader.READ_LENGTH)) }
                    }.getOrNull()
                }
                segaHeader = header
                // The current value, not segaSetting: the menu may have changed it while the header was read.
                segaPad = cfg.netplayPad?.pad ?: SegaPadType.resolve(frontendValues[PadOptions.SEGA_PAD] ?: SegaPadType.AUTO, header)
                dropPadProfile()   // the profile follows the resolved pad
            }
            // New 3DS Controls (Console Settings): Auto reads the title from the file's NCSD / NCCH header, off the main thread.
            if (N3dsOptions.appliesTo(cfg.tag)) {
                n3dsTitle = if (!N3dsTitle.readable(loadedName)) null else withContext(Dispatchers.IO) {
                    runCatching { (inner?.inputStream() ?: refs.openInput(cfg.content))?.use(::readN3dsTitle) }
                        .onFailure { NxLog.w(TAG_LOG, "reading the 3DS header failed", it) }
                        .getOrNull()
                }
                NxLog.i(TAG_LOG, "3DS title: ${n3dsTitle?.titleId?.toString(16)} ${n3dsTitle?.productCode}")
                n3dsTitle?.titleId?.let { id -> withContext(Dispatchers.IO) { recordN3dsTitle(File(dataRoot, paths.configDir), id, cfg.romFileName) } }
                // The current value: the menu may have changed it while the header was read.
                val resolved = N3dsNewControls.resolve(frontendValues[N3dsOptions.NEW_CONTROLS], n3dsTitle)
                if (resolved != n3dsNew) {
                    n3dsNew = resolved
                    dropPadProfile()
                    relayoutPad()   // the pad was composed without them in onCreate
                }
            }
            // Wii Controller and Motion Controls (Console Settings): Auto reads the disc ID and looks it up in GameTDB's table.
            val wiiDisc = if (!WiiOptions.appliesTo(cfg.tag) || !WiiDiscId.readable(loadedName)) null else withContext(Dispatchers.IO) {
                inner?.let(WiiDiscIdReader::read) ?: WiiDiscIdReader.read(refs, cfg.content, cfg.romFileName)
            }
            wii.resolveAtLaunch(cfg.tag, wiiDisc)
            wiiuMotion.resolveAtLaunch(cfg.tag)
            padMap = if (isDc) PadMap.IDENTITY else PadMap.forTag(cfg.tag, segaPad)
            // Only 3-button draws differently from the six the pad was composed with in onCreate: recompose it.
            if (segaPad == SegaPad.THREE) relayoutPad()
            val contentExtension = Names.extensionOf(loadedName)
            // A missing required BIOS: say which file goes where instead of letting the core fail silently.
            val present = withContext(Dispatchers.IO) { systemDir.list()?.toSet() ?: emptySet() }
            val biosPresent = if (biosDir == systemDir) present else withContext(Dispatchers.IO) { biosDir.list()?.toSet() ?: emptySet() }
            // An MSU-MD set plays its music from a Sega CD: Genesis Plus GX needs that console's BIOS for it, as for a disc
            // (PicoDrive fakes the one check the MSU-MD driver makes).
            val msuMd = inner == null && msuMdSheet(cfg) != null && cfg.descriptor?.id == SegaPadType.GPGX
            val biosExtension = if (msuMd) "cue" else contentExtension
            // A Sega CD disc boots with its own region's BIOS only (an MSU-MD cartridge with its own region's): when its
            // header is read, that file is checked (under any name the core takes) in place of "any of the three". It is
            // read with every region's BIOS there too: the checksum check below judges only the region's file.
            val discRegion = if (msuMd) msuMdRegion(cfg) else segaCdRegion(cfg, inner, contentExtension)
            val needs = requiredBios.filterNot { discRegion != null && SegaCdBios.isSegaCdNeed(it) }
            val biosPlan = BiosCheck.plan(cfg.tag, needs, biosExtension, biosPresent, netplay = cfg.np != null)
            if (biosPlan is BiosPlan.Refuse) return refuse(biosPlan.message)
            if (biosPlan is BiosPlan.Hle) NxLog.i(TAG_LOG, "BIOS missing: HLE")
            if (cfg.n3dsDownloadPlay) {
                // The menu process copies the client out of the APK (once per install or update); this, the game
                // process, only finds the copy.
                if (N3dsDownloadPlay.dir == null) N3dsDownloadPlay.dir = withContext(Dispatchers.IO) { N3dsDownloadPlayFiles.current(activity) }
                if (N3dsDownloadPlay.appPath == null) return refuse("3DS Download Play is still being set up. Try again in a moment.")
            }
            if (cfg.dsMenu) {
                if (DsMenu.dir == null) DsMenu.dir = withContext(Dispatchers.IO) { DsDownloadPlayFiles.current(activity) }
                if (DsMenu.appPath == null) return refuse("DS Download Play is still being set up. Try again in a moment.")
            }
            discRegion?.let { region ->
                val core = cfg.descriptor?.id.orEmpty()
                SegaCdBios.missing(core, region, biosPresent)?.let { file ->
                    val folders = withContext(Dispatchers.IO) { biosFolderOf(cfg) }
                    return refuse(SegaCdBios.message(cfg.tag, core, region, file, biosPresent, folders::get, cartridge = msuMd))
                }
            }
            // A BIOS that is there but no known good dump: refused when the core cannot run with it, else said and launched.
            biosChecksumProblem(cfg, requiredBios, biosExtension, biosPresent, biosDir, discRegion)?.let { problem ->
                val folders = withContext(Dispatchers.IO) { biosFolderOf(cfg) }
                val message = BiosChecksum.message(problem, "Bios/${folders[problem.file.name] ?: CoreRegistry.consoleTag(cfg.tag)}/")
                NxLog.w(TAG_LOG, "BIOS checksum: $message")
                if (problem.refuses) return refuse(message) else launchNotice(message)
            }
            // A NAOMI/Atomiswave set's BIOS archive (flycast opens <system>/dc/<bios>.zip or .7z); an unknown set is not checked.
            if (archiveAsIs) naomiSets.missingBios(cfg.romFileName, biosPresent)?.let { return refuse(NaomiSets.biosMessage(cfg.title, it)) }
            if (systemSets.isNotEmpty()) {
                val fbneoFiles = withContext(Dispatchers.IO) { File(systemDir, "fbneo").list()?.toSet() ?: emptySet() }
                ArcadeCompanions.missing(systemSets, present, fbneoFiles)?.let { set ->
                    return refuse("${cfg.title} needs $set.zip: put it next to the game or in Bios/FBN/")
                }
            }
            val savesDir = (cfg.sessionDir ?: File(dataRoot, paths.savesDir)).apply { mkdirs() }
            if (cfg.n3dsDownloadPlay) n3dsDownloadPlayDirs = File(savesDir, "Azahar") to File(dataRoot, paths.configDir)
            ndsDownloadPlay = cfg.dsMenu
            // A Dreamcast session on a copy: flycast's console settings (dc_nvmem) are the host's, so the core gets the copy's
            // own system folder with this device's BIOS files beside them (the real BIOS only when both sides boot it).
            val launchSystemDir = if (cfg.np?.ggpo == true && cfg.sessionDir != null) {
                withContext(Dispatchers.IO) { ggpoSystemDir(cfg.sessionDir, biosDir, cfg.np.dcHle) }
            } else systemDir
            // netplay: a link session's game is the player's own, so it gets achievements as a normal launch; lockstep has none.
            if (!cfg.dsMenu && !cfg.n3dsDownloadPlay && (cfg.np == null || cfg.np.allowsAchievements)) prepareAchievements(cfg.tag, cfg.romFileName, cfg.content, inner)
            return PreparedContent(inner, launchSystemDir, savesDir, sram, rtc, segaSetting, biosPresent, archiveAsIs, naomiSets, naomiBios,
                (biosPlan as? BiosPlan.Hle)?.options.orEmpty(), BiosCheck.noticeDue(biosPlan, cfg.tag, settings.hleBiosNoticeShown))
        }
    }

    /**
     * The saved rows, whose widescreen ones start a Wii game 16:9: the game reads its shape only at boot. Dolphin's
     * default-on patches are not known before its list, which comes after the boot.
     */
    private fun wiiSavedRows(): DolphinPatches.SavedRows =
        if (!host.cheats.patchesSupported) DolphinPatches.SavedRows()
        else DolphinPatches.SavedRows(Ps2Patches.savedFrom(host.storedValues, host.configSource), CheatSet.savedFrom(host.storedValues, host.configSource))

    /**
     * A Dreamcast session copy's system folder, `<copy>/system/`, whose `dc/` already holds the host's console settings
     * (the sink put them there): this device's arcade BIOS sets and, unless the session boots the HLE BIOS ([hle]), its
     * Dreamcast BIOS are copied in from [biosDir] (flycast's `dc/` in the real system folder), as the handheld does.
     */
    private fun ggpoSystemDir(sessionDir: File, biosDir: File, hle: Boolean): File {
        val system = File(sessionDir, DcNetplaySaves.SESSION_SYSTEM)
        val dc = File(system, DcNetplaySaves.BIOS_SUBDIR).apply { mkdirs() }
        biosDir.listFiles().orEmpty().filter { it.isFile }.forEach { f ->
            val arcade = Names.isArchive(f.name)
            if (arcade || (!hle && f.name == DcNetplaySaves.BIOS_FILE)) f.copyTo(File(dc, f.name), overwrite = true)
        }
        return system
    }

    private suspend fun buildViewData(cfg: LaunchConfig, prepared: PreparedContent): GLRetroViewData? {
        with(host) {
            // A REAL_PATH core's copy into the cache gets the unpack's toast: only one that outlasts the delay shows it.
            var copyToast: android.widget.Toast? = null
            val copying = if (cfg.realPath && prepared.inner == null) lifecycleScope.launch { delay(400); copyToast = toast("Copying ${cfg.romFileName}…") } else null
            // What the core is launched with, read now (a change during the header read or the BIOS checks included); a
            // change after this reaches the core at the first frame.
            val launchSega = if (prepared.segaSetting != null) frontendValues[PadOptions.SEGA_PAD] ?: SegaPadType.AUTO else null
            val launchSegaPad = segaPad
            launchedSegaSetting = launchSega
            val nds3dLaunch = res3d.launchOption()   // read on the main thread: the window's size
            val wiiScreen = wii.screenOption(wiiSavedRows())   // on the main thread: it sets what the pointer and the Patches tab read there
            // PS2 BIOS row: the pick while its file is still in the folder, else Auto (the core's own choice).
            val ps2BiosOption = if (Ps2Options.appliesTo(cfg.tag)) {
                Ps2Options.biosOption(frontendValues[Ps2Options.BIOS], prepared.biosPresent.filter { it.endsWith(".bin", ignoreCase = true) })
            } else emptyMap()
            var driverCrashNotice: String? = null   // GpuDriverCrashSettle's, said once the launch is read
            var preflightNotice: String? = null   // a custom driver that failed its preflight (GpuDriverChoice.afterPreflight)
            val data = try {
                withContext(Dispatchers.IO) {
                    // The name the core sees: an arcade zip in lowercase (fbneo matches the driver name case-sensitively).
                    val fileName = CoreRegistry.contentName(cfg.tag, cfg.romFileName)
                    val gamePath = activity.intent.getStringExtra(EXTRA_GAME_PATH)
                    // No library path, no crash record to keep: such a launch stays on the system driver.
                    val driversAvailable = gamePath != null && AndroidGpuDrivers.unavailableReason(Build.VERSION.SDK_INT) == null
                    // A core whose Auto follows a custom driver (Dolphin on Mali, PS2 on Adreno) asks which one the game would load.
                    val customDriver = driversAvailable && cfg.descriptor?.vulkan?.customDriverDecidesAuto == true &&
                        GpuDriverChoice.resolve(
                            frontendValues[GpuDriverOptions.KEY], settings.gpuDriver,
                            AndroidGpuDrivers(AndroidGpuDrivers.root(activity.filesDir), Build.VERSION.SDK_INT).installed().mapTo(HashSet()) { it.id },
                            GpuDriverCrash.crashed(settings.gpuDriverCrashes, gamePath.orEmpty()),
                        ) != null
                    // Display → Graphics API: the core options for the API and whether the runner offers Vulkan.
                    // Vulkan that could not start here before, or this is the relaunch after it did: OpenGL ES
                    // (VulkanFallback). On Vulkan, a custom GPU driver may load instead of the system one
                    // (GpuDriverChoice); the relaunch after it could not start forces the system driver. Auto is Vulkan
                    // for a core that follows the GPU on a Mali phone; the driver rows below then apply as on Vulkan.
                    val apiValue = GraphicsApiOptions.effective(frontendValues[GraphicsApiOptions.KEY], cfg.descriptor?.vulkan, customDriver) { AndroidDeviceInfo.gpu() }
                    val mayLoadDriver = driversAvailable && apiValue == GraphicsApiOptions.VULKAN
                    // An earlier custom-driver launch whose process died (the menu has not seen it yet): recorded first, so
                    // a crash in this very game already counts below.
                    if (mayLoadDriver) driverCrashNotice = GpuDriverCrashSettle.settle(settings, setOf(Process.myPid()))
                    val driverStore = AndroidGpuDrivers(AndroidGpuDrivers.root(activity.filesDir), Build.VERSION.SDK_INT)
                    val drivers = if (mayLoadDriver) driverStore.installed() else emptyList()
                    // The driver's frames go through a swapchain on an image reader: what its preflight found it can do.
                    var driverReader = false
                    // A Vulkan-only core's recorded failure is ignored: it has no OpenGL ES to go to.
                    // Auto chose Vulkan for the custom driver alone: without that driver, OpenGL ES, never the system Vulkan driver.
                    val autoForDriver = customDriver &&
                        GraphicsApiOptions.autoForDriver(frontendValues[GraphicsApiOptions.KEY], cfg.descriptor.vulkan, AndroidDeviceInfo.gpu(), customDriver = true)
                    val coreFailedOnSystem = GraphicsApiOptions.recordedFailure(cfg.descriptor?.vulkan, cfg.descriptor?.id in settings.vulkanFailedCores) ||
                        autoForDriver
                    var launch = GpuDriverChoice.launch(
                        apiValue, frontendValues[GpuDriverOptions.KEY], settings.gpuDriver, drivers.mapTo(HashSet()) { it.id },
                        GpuDriverCrash.crashed(settings.gpuDriverCrashes, gamePath.orEmpty()), available = driversAvailable,
                        forceGles = activity.intent.getBooleanExtra(EXTRA_FORCE_GLES, false),
                        forceSystem = activity.intent.getBooleanExtra(GameActivity.EXTRA_FORCE_SYSTEM_DRIVER, false),
                        coreFailedOnSystem = coreFailedOnSystem,
                        netplayForcesGles = cfg.np != null && NetplayCores.forcesGles(cfg.descriptor?.id),
                    )
                    var graphics = GraphicsApiOptions.resolve(apiValue, cfg.descriptor?.vulkan, { LibretroDroid.isVulkanSupported() }, launch.vulkanFailed)
                    var driver = if (graphics.preferVulkan) drivers.firstOrNull { it.id == launch.driverId } else null
                    if (driver != null && gamePath != null) {
                        NxLog.i(TAG_LOG, "GPU driver: ${driver.name} (${driver.id}, ${driver.libraryName})")
                        // Committed before the view exists: on disk before this driver can take the process down. Also
                        // before the preflight below, so a driver that crashes the preflight is recorded like one that
                        // crashes its first frames.
                        markDriverLaunch(GpuDriverCrash.encode(GpuDriverCrash.Marker(Process.myPid(), gamePath, cfg.title, driver.id, driver.name)))
                        // Before any core is loaded: a driver that cannot start the bridge is caught here, and this same
                        // launch goes on without it (a core torn down after a failed start can crash: PPSSPP, mupen64plus).
                        // Retried on every launch. The in-process relaunch stays for what the preflight cannot see.
                        val handoff = GLRetroView.probeVulkanDriver(activity, driverStore.directory(driver.id).absolutePath + "/", driver.libraryName)
                        val ok = handoff != LibretroDroid.VULKAN_HANDOFF_NONE
                        driverReader = handoff == LibretroDroid.VULKAN_HANDOFF_READER
                        val after = GpuDriverChoice.afterPreflight(launch, ok, driver.name, coreFailedOnSystem)
                        if (after.clearMarker) clearDriverLaunchMarker()
                        if (after.launch != launch) {
                            NxLog.w(TAG_LOG, "the GPU driver ${driver.name} failed its preflight: this launch goes on without it")
                            launch = after.launch
                            graphics = GraphicsApiOptions.resolve(apiValue, cfg.descriptor?.vulkan, { LibretroDroid.isVulkanSupported() }, launch.vulkanFailed)
                            driver = null
                        }
                        preflightNotice = after.notice
                    }
                    launchedOnVulkan = graphics.preferVulkan
                    launchedAutoForDriver = autoForDriver
                    launchedDriver = driver
                    val launchGpu = if (graphics.preferVulkan) AndroidDeviceInfo.gpu() else null
                    // Overwritten by every launch: a crash's notice then speaks of the game that ended.
                    settings.lastLaunchMaliSystemVulkan = GameCrashNotice.onMaliSystemVulkan(graphics.preferVulkan, driver != null, launchGpu)
                    // A Dreamcast session's GGPO setup for flycast (GgpoSession), read by the core at load.
                    launchEnv = GraphicsApiOptions.envFor(graphics, cfg.descriptor?.vulkan, customDriver = driver != null, gpu = launchGpu) +
                        GgpoSession.env(cfg.descriptor?.id, cfg.np)
                    // ParaLLEl-RDP's upscaling follows the driver just picked (Auto stays native on the Adreno's own one).
                    val res3dAlso = res3d.launchAlsoSet(customDriver = driver != null, gpu = launchGpu ?: DeviceTraits.gpu)
                    // netplay link: the link options are this launch's too (a session's port, mode and peer; a solo mGBA's cable), as are
                    // those a lockstep session fixes: never saved.
                    graphicsForcedOptions = graphics.forcedOptions.keys + cfg.sessionOptions + cfg.linkOptions.keys + prepared.hleOptions.keys +
                        DownloadPlayScreen.unsavedOptions(cfg.dsMenu, cfg.n3dsDownloadPlay)
                    GLRetroViewData(host.activity).apply {
                        coreFilePath = cfg.coreFile
                        systemDirectory = prepared.systemDir.absolutePath
                        savesDirectory = prepared.savesDir.absolutePath
                        // netplay link: the session's options (NetplayLinkOptions) replace the user's, set even when absent.
                        // N64: Max High-Res VRAM Limit's Auto becomes a number for this device's memory (N64HiresPack.vramLimit).
                        val n64Vram = if (cfg.descriptor?.id == MUPEN64PLUS_NEXT_ID) {
                            val total = totalRam()
                            val limit = N64HiresPack.vramLimit(cfg.option(N64HiresPack.VRAM_KEY), total)
                            NxLog.i(TAG_LOG, "N64 hi-res VRAM limit: $limit MB (device ${total / (1024 * 1024)} MB)")
                            mapOf(N64HiresPack.VRAM_KEY to limit)
                        } else emptyMap()
                        val forced = cfg.linkOptions + wiiScreen + nds3dLaunch + res3dAlso + ps2BiosOption + n64Vram + prepared.hleOptions + graphics.forcedOptions +
                            (if (cfg.dsMenu) DsMenu.FORCED_OPTIONS else emptyMap()) +
                            (if (cfg.n3dsDownloadPlay) N3dsDownloadPlay.FORCED_OPTIONS else emptyMap())
                        variables = withForced(cfg.options, forced).toTypedArray()
                        rumbleEventsEnabled = gameRumble != GameRumble.OFF   // Game rumble Off: the runner does not even read the core's state
                        // DS / 3DS: the frontend feeds the core's mic ([ShortcutsMicController.applyMic] picks silence, the phone mic or noise).
                        enableMicrophone = shortcuts.canMic
                        // GL driver messages and a frame probe to tag NXGL, with Settings → System → Debug log on at
                        // launch.
                        glDebugOutput = NxLog.enabled
                        // Display → Graphics API ([graphics]): Vulkan frames are bridged into the GLES presentation.
                        preferVulkan = graphics.preferVulkan
                        vulkanSwapchainFrames = graphics.swapchainFrames
                        if (driver != null) {
                            vulkanDriverDir = driverStore.directory(driver.id).absolutePath + "/"
                            vulkanDriverLibrary = driver.libraryName
                            vulkanDriverReader = driverReader
                        }
                        // DS / 3DS: the core reports where each screen sits in its frame (video views), the layouts read it.
                        videoViews = gameCoreId in VIDEO_VIEW_CORES
                        // gpsp: never unload the core between games, so its recompiler cache stays mapped near it.
                        keepCoreLoaded = cfg.descriptor?.keepLoaded == true
                        // 3DS, DS, PSP and Wii U: the console's profile name is the player's (Settings → System → Player name);
                        // Cemu gives it to the account the game runs as, and its Mii
                        if (gameCoreId == "azahar" || gameCoreId == "melondsds" || gameCoreId == "ppsspp" || gameCoreId == "cemu") username = playerName
                        shader = renderer.shaderFor(cfg.frontend)
                        saveRAMState = prepared.sram
                        rtcState = prepared.rtc   // the clock file, applied after the battery save
                        // Set after load and before the first frame: pcsx_rearmed's DualShock (a gamepad's sticks reach the
                        // core), flycast's joypad (its ports start empty, so the BIOS and game would see no controller) with
                        // its unused ports set to none, which completes its device setup (the VMU in slot 1). Player 2+
                        // ports get the same device, as does a forced genesis_plus_gx Controller Type.
                        cfg.descriptor?.let { controllerPorts = it.controllerPortsFor(cfg.players) }
                        if (cfg.descriptor?.id == WiiDolphinController.DOLPHIN_ID || cfg.descriptor?.id == "cemu") controllerPorts = wii.launchPorts(cfg.players)
                        if (cfg.descriptor?.id == SegaPadType.GPGX) SegaPadType.gpgxPorts(launchSega, cfg.players)?.let { controllerPorts = it }
                        if (cfg.descriptor?.id == SegaPadType.PICODRIVE && launchSega != null) controllerPorts = SegaPadType.picodrivePorts(launchSega, launchSegaPad, cfg.players)
                        cfg.netplayPad?.ports?.takeIf { it.isNotEmpty() }?.let { controllerPorts = controllerPorts + it }   // netplay: ports 0-1
                        if (BuildConfig.TEST_HOOKS && launchSega != null) NxTestResults.write(host.activity, "pad",
                            "session" to cfg.np?.segaPad, "setting" to launchSega, "drawn" to launchSegaPad?.name,
                            "port0" to controllerPorts[0], "port1" to controllerPorts[1])
                        if (cfg.dsMenu) {
                            gameFilePath = DsMenu.appPath
                        } else if (cfg.n3dsDownloadPlay) {
                            gameFilePath = N3dsDownloadPlay.appPath
                        } else if (prepared.inner != null) {
                            gameFilePath = prepared.inner.absolutePath
                        } else if (cfg.realPath) {
                            // A file ref (All files access) is opened in place when it and its companions are readable there;
                            // a SAF game is copied: a disc set's files go next to its sheet in the cache, under the names the sheet uses.
                            val inPlace = RealPathLaunch.inPlace(cfg.content, fileName, cfg.companions)
                                ?.takeIf { p -> File(p).canRead() && cfg.companions.all { (name, _) -> File(File(p).parentFile, name).canRead() } }
                            gameFilePath = if (inPlace != null) {
                                inPlace
                            } else {
                                for ((name, ref) in cfg.companions) copyToCache(ref, name)
                                copyToCache(cfg.content, fileName).absolutePath
                            }
                        } else {
                            // With more than one virtual file the runner serves the core through its VFS (libretrodroid.cpp),
                            // so the core opens /rom/<track>.bin by the name its cue gives. The first file is the one loaded.
                            val files = vfsFiles(cfg, fileName)
                            val opened = ArrayList<VirtualFile>(files.size)
                            try {
                                for ((name, ref) in files) {
                                    opened += VirtualFile("/rom/$name", refs.openFd(ref, "r") ?: throw IOException("Cannot open $name"))
                                }
                            } catch (e: Exception) {
                                // The view never gets them: nothing else would close the ones already open.
                                opened.forEach { f -> runCatching { f.fileDescriptor.close() } }
                                throw e
                            }
                            gameVirtualFiles = opened
                        }
                        if (cfg.descriptor?.id == MUPEN64PLUS_NEXT_ID) {
                            val values = variables.mapNotNull { v -> v.key?.let { k -> v.value?.let { k to it } } }.toMap()
                            extraVirtualFiles = n64HiresPack(values, graphics.preferVulkan, cfg.content, prepared.inner, cfg.home)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e   // lifecycleScope cancelled mid-copy (a back-out, a destroy): not a launch failure to report
            } catch (e: Exception) {
                return refuse("Cannot open ${cfg.title}: ${e.javaClass.simpleName}: ${e.message}")
            } finally {
                copying?.cancel()
                copyToast?.cancel()
            }
            // Read on the main thread (the menu can open while the game loads), so set there.
            launchCoreValues = data.variables.mapNotNull { v -> v.key?.let { it to v.value.orEmpty() } }.toMap()
            // The core's card folder is named after the file it opens (/rom/<name>); Dolphin's list sits beside its built-in cheats.
            if (cheats.patchesSupported) cheats.patchListPath = when (cfg.descriptor?.patches) {
                PatchSource.DOLPHIN_CHEATS ->
                    DolphinPatches.listPath(activity.filesDir.absolutePath, CoreRegistry.contentName(cfg.tag, cfg.dolphinContent.await()))
                else -> Ps2Patches.listPath(prepared.savesDir.absolutePath, CoreRegistry.contentName(cfg.tag, cfg.romFileName), prepared.inner?.name)
            }
            driverCrashNotice?.let { launchNotice(it) }
            preflightNotice?.let { launchNotice(it) }
            prepared.hleNotice?.let {
                launchNotice(it)
                settings.hleBiosNoticeShown = settings.hleBiosNoticeShown + BiosCheck.noticeKey(cfg.tag)
            }
            return data
        }
    }

    /**
     * The region whose Sega CD BIOS [cfg]'s disc boots with, under PicoDrive or Genesis Plus GX: Genesis Plus GX's forced
     * region ([SegaCdBios.GPGX_REGION_KEY]), else the disc's header ([SegaCdBios.regionOf], read from its first data
     * sector through the launch's files: the unpacked [inner] disc, or the content and the tracks it was handed). The
     * header is read first, so a Mega Drive cartridge named `.bin` is never taken for a disc. Null for any other game, a
     * header that cannot be read (the generic check then stands).
     */
    private suspend fun segaCdRegion(cfg: LaunchConfig, inner: File?, contentExtension: String): DiscRegion? {
        val core = cfg.descriptor?.id ?: return null
        if (core != SegaPadType.PICODRIVE && core != SegaPadType.GPGX) return null
        if (CoreRegistry.consoleOf(cfg.tag)?.id !in SEGA_CD_CONSOLES || contentExtension !in SegaCdBios.DISC_EXTENSIONS) return null
        val disc = withContext(Dispatchers.IO) {
            val (file, dir) = if (inner != null) {
                val files = inner.parentFile?.listFiles().orEmpty().filter { it.isFile }.map { Entry(FileRefs.of(it.absolutePath), it.name, false, it.length()) }
                (files.firstOrNull { it.name == inner.name } ?: return@withContext null) to files
            } else {
                val content = Entry(cfg.content, cfg.romFileName, false, null)
                content to (listOf(content) + cfg.companions.map { (name, ref) -> Entry(ref, name, false, null) })
            }
            DiscProbe(AndroidRomsSources.of(host.activity), LibchdrSectors(host.activity.contentResolver)).firstDataSector(file, dir)
        }?.let(SegaCdBios::regionOf) ?: return null
        val forced = if (core == SegaPadType.GPGX) SegaCdBios.gpgxForced(cfg.option(SegaCdBios.GPGX_REGION_KEY)) else null
        return forced ?: disc
    }

    /**
     * The region whose Sega CD BIOS Genesis Plus GX loads for [cfg]'s MSU-MD cartridge: its forced region, else the
     * cartridge header's ([SegaCdBios.cartridgeRegion]). Null when the header cannot be read.
     */
    private suspend fun msuMdRegion(cfg: LaunchConfig): DiscRegion? {
        SegaCdBios.gpgxForced(cfg.option(SegaCdBios.GPGX_REGION_KEY))?.let { return it }
        val refs = host.refs
        return withContext(Dispatchers.IO) {
            runCatching {
                val size = refs.size(cfg.content) ?: return@runCatching null
                refs.openInput(cfg.content)?.use { SegaCdBios.cartridgeRegion(it.readUpTo(SegaCdBios.CARTRIDGE_HEAD), size) }
            }.getOrNull()
        }
    }

    /**
     * Each BIOS file name in the home's `Bios/` folders [cfg]'s launch gathers from ([BiosFolders.forTag]), with the folder
     * it is in (the last, in that order: the copy [BiosImport] keeps on a name clash); empty without a home or on a read
     * failure. Only read for a refusal's message.
     */
    private suspend fun biosFolderOf(cfg: LaunchConfig): Map<String, String> = try {
        val source = AndroidRomsSources.of(host.activity)
        val bios = cfg.home?.let { source.child(it, "Bios") }?.takeIf { it.isDirectory }
        val out = LinkedHashMap<String, String>()
        if (bios != null) for (folder in BiosFolders.forTag(cfg.tag)) {
            val dir = source.child(bios.ref, folder)?.takeIf { it.isDirectory } ?: continue
            for (e in source.listChildren(dir.ref)) if (!e.isDirectory) out[e.name] = folder
        }
        out
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyMap()
    }

    /**
     * The checksum problem of the required BIOS in [biosDir] that [needs] asks for ([BiosChecksum]), hashed off the main
     * thread and cached ([BiosHashes]); null when every file the core may load is a good dump or one the table does not know.
     */
    private suspend fun biosChecksumProblem(
        cfg: LaunchConfig, needs: List<BiosNeed>, ext: String, present: Set<String>, biosDir: File, region: DiscRegion?,
    ): BiosProblem? {
        val pick = if (Ps2Options.appliesTo(cfg.tag)) host.frontendValues[Ps2Options.BIOS] else null
        return withContext(Dispatchers.IO) { checksumProblem(cfg, needs, ext, present, biosDir, region, pick) }
    }

    private fun checksumProblem(
        cfg: LaunchConfig, needs: List<BiosNeed>, ext: String, present: Set<String>, biosDir: File, region: DiscRegion?, pick: String?,
    ): BiosProblem? {
        val known = KnownBiosAsset.get(host.activity)
        val groups = BiosChecksum.toCheck(known, cfg.tag, needs, ext, present, cfg.descriptor?.id.orEmpty(), region, pick)
        if (groups.isEmpty()) return null
        val files = BiosHashes.files(host.activity, biosDir, groups.flatten().mapTo(LinkedHashSet()) { it.name })
        return BiosChecksum.problem(known, groups, files::get)
    }

    /** The cue of [cfg]'s MSU-MD set, under the name it was handed to the core by; null when the game is none. */
    private fun msuMdSheet(cfg: LaunchConfig): String? =
        if (CoreRegistry.consoleOf(cfg.tag)?.id != "md") null else MsuSets.Folder(cfg.companions.map { it.first }).mdSheet(cfg.romFileName)

    /**
     * The files [cfg]'s launch serves under `/rom/`, by name, the loaded one first: the game as [fileName], then its
     * companions; PicoDrive's MSU-MD set from its cue ([MsuSets.picodriveOrder]).
     */
    private fun vfsFiles(cfg: LaunchConfig, fileName: String): List<Pair<String, ContentRef>> {
        val plain = listOf(fileName to cfg.content) + cfg.companions
        if (cfg.discs.size > 1) return listOf(discPlaylist(cfg.discs)) + plain
        if (cfg.descriptor?.id != SegaPadType.PICODRIVE || CoreRegistry.consoleOf(cfg.tag)?.id != "md") return plain
        return MsuSets.picodriveOrder(fileName, cfg.content, cfg.companions) ?: plain
    }

    /**
     * A playlist of a loose multi-disc set's [discs], loaded in place of the first disc so the core can swap discs. It
     * keeps the first disc's stem: a core that names its own saves after the content (flycast's VMU) finds the ones that
     * disc made. Written to the cache in its own folder, outside the ROM cache's sweep.
     */
    private fun discPlaylist(discs: List<String>): Pair<String, ContentRef> {
        val name = "${Names.stripExtension(discs.first())}.m3u"
        val file = File(File(host.activity.cacheDir, "disc-sets").apply { mkdirs() }, name)
        file.writeText(discs.joinToString("\n", postfix = "\n"))
        return name to FileRefs.of(file.absolutePath)
    }

    private suspend fun attachView(cfg: LaunchConfig, prepared: PreparedContent, data: GLRetroViewData) {
        with(host) {
            // Graphics API's process environment for the core (ParaLLEl-RDP's switches), before it loads; unset otherwise.
            launchEnv.forEach { (k, v) ->
                runCatching { if (v != null) android.system.Os.setenv(k, v, true) else android.system.Os.unsetenv(k) }
                    .onFailure { NxLog.w(TAG_LOG, "could not set $k", it) }
            }
            if (isN3ds) wii.offerN3dsMotion()
            val view = GLRetroView(activity, data)
            view.pictureHeld = true   // black until the first frame's layout places the picture ([PictureHold])
            onViewCreated(view)
            speed.apply()   // a speed set before the view existed (the launch's rows reach it again in applyFrontend)
            shortcuts.pushMicSource()   // a Mic toggle tapped before the view existed
            // Not in netplay: a link cable's step may wait out the peer's hold (sio_lockstep: up to 30 s), and the session
            // has its own timeouts.
            startCoreWatchdog(cfg.descriptor) { if (netplay == null) view.stepStalledMillis() else 0L }
            if (focusPaused) { view.frameSpeed = 0; view.audioEnabled = false }   // focus went to another app while loading
            // Collected before the view is added (its ON_CREATE) and long before the first frame: the runner reports a
            // change only, from an unbuffered flow, so a missed event would leave the motor wrong until the next one.
            if (gameRumble != GameRumble.OFF) lifecycleScope.launch {
                view.getRumbleEvents().collect { e -> if (!quitting) rumbles.getOrNull(e.port)?.onRumble(e.strengthWeak, e.strengthStrong) }
            }
            // The core asked to end (Dolphin: the game's HOME menu → Wii Menu, which is not installed): close as Quit does,
            // without a resume state, since the game has stopped itself by then. The resume point is HOME's ([WiiDolphinController.pressHome]).
            lifecycleScope.launch {
                view.getShutdownRequests().first()
                // A Dreamcast or Wii / GameCube session's core stops itself when the other device is gone: the session is
                // over (a Wii game's own Wii Menu included). After this side's Leave the quit is under way already.
                if (coreShutdownEndsSession(cfg.np)) { gameNetplay.coreSessionEnded(); return@launch }
                wii.endedByCore = true   // before the drop suspends: no slot 9 may queue behind it
                // Left without HOME this session (a game's own "Wii Menu", a channel launch): the resume point on disk is an
                // older session's, behind the game's own save on the NAND. Dropped, so the next launch boots fresh.
                if (WiiDolphinController.dropsResumePointOnCoreEnd(wii.homeSaved, settings.saveOnQuit)) saves.dropAutoInOrder()
                quitGame(chosen = true, autoState = false)
            }
            // Subscribed before the login (startSession, after the first frame): events are not replayed.
            achievements?.let { b ->
                b.attach(view)
                b.deliverEvents { onAchievementEvent(it) }
            }
            lifecycleScope.launch { view.getCoreMessages().collect(::showCoreMessage) }
            lifecycleScope.launch { view.getTextInputs().collect(::onCoreTextInput) }
            // The core loads the game on the GL thread once the view is added (SurfaceCreated follows): the waiting pads'
            // timeout counts from then, not through the load.
            lifecycleScope.launch {
                view.getGLRetroEvents().first { it is GLRetroView.GLRetroEvents.SurfaceCreated }
                padLayout.onCoreRunning()
                offerLayoutTip()
            }
            val container = activity.findViewById<FrameLayout>(R.id.gameContainer)
            container.addView(view)
            resumeCover?.follow(view)
            lifecycle.addObserver(view)
            // Added after the view: LifecycleRegistry sends ON_DESTROY newest-first, so this runs before the view's
            // LibretroDroid.destroy(). It waits for a quit's serialize in flight (one call, milliseconds) and stops the next.
            lifecycle.addObserver(LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_DESTROY) saves.onCoreDestroy() })
            renderer.ensureOverlayView()
            ensureNotificationsView()
            // Size changes (first layout, rotation, cutout margin) re-lay out the picture and the overlay box.
            container.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) container.post { renderer.relayoutFrontend() }
            }
            if (cfg.dsMenu || cfg.n3dsDownloadPlay) {
                downloadPlayLayout = frontendValues
                frontendValues = DownloadPlayScreen.single(frontendValues, n3ds = cfg.n3dsDownloadPlay)
            }
            applyFrontend(frontendValues)
            // Set before the first chain push: a chain built with the view reports its errors through this.
            view.onShaderError = { msg -> toast("Shader: $msg"); renderer.dropShaderChain() }
            // A stored preset reads the extracted files: on a first run or after an update, wait for the (~0.5 MB)
            // copy and swap rather than fail or read the tree mid-swap.
            if (ShaderOptions.preset(renderer.shaderValues) != null) cfg.shaderExtraction.join()
            renderer.applyShader(renderer.shaderValues)
            // First run or after an update: only re-check overlays if the bundled copy just swapped in while an
            // overlay is selected (or the in-game menu is open); never walk the overlay/shader trees eagerly.
            lifecycleScope.launch {
                val synced = cfg.extraction.await()
                if (!synced) return@launch
                val active = FrontendSettings.parse(frontendValues).overlay
                if (menuOpen) {
                    val found = withContext(Dispatchers.IO) { Overlays.sets(overlayRoots, cfg.tag) }
                    renderer.overlaySets = found
                    applyFrontend(frontendValues)
                    publishMenuFrontend()
                } else if (active != null) {
                    val found = withContext(Dispatchers.IO) { Overlays.setsForName(overlayRoots, cfg.tag, active) }
                    renderer.overlaySets = found
                    applyFrontend(frontendValues)
                }
            }
            lifecycleScope.launch {
                cfg.shaderExtraction.join()
                if (!menuOpen) return@launch
                renderer.presetNames = withContext(Dispatchers.IO) { Shaders.presets(shaderRoots) }
                publishMenuShaders()
            }
            lifecycleScope.launch {
                view.getGLRetroEvents().first { it is GLRetroView.GLRetroEvents.FrameRendered }
                onFirstFrame(cfg, view)
            }
            // A refused game: the core's own reason (flycast names the NAOMI/Atomiswave BIOS or ROM file it could not find).
            val naomiParent = if (prepared.archiveAsIs) prepared.naomiSets.parent(Names.stripExtension(cfg.romFileName)) else null
            observeErrors(view, cfg.coreFile) { lines ->
                // A Dreamcast session's load waits for the other device: refused, it never came (or the two did not agree).
                if (cfg.np?.ggpo == true && (lines.isEmpty() || lines.any { GGPO_LOG in it })) {
                    NetplayText.FAILED_CONNECT to NetplayText.FAILED
                } else LoadFailure.message(cfg.title, lines, cfg.romFileName.takeIf { prepared.archiveAsIs }, prepared.naomiBios, naomiParent, cfg.tag, Names.extensionOf(cfg.romFileName))
                    ?.let { it to GameActivity.START_FAILED }
            }
            // Debug builds: a file named simulate_vulkan_fail in the app's files dir makes a Vulkan launch take the fallback
            // as a failed bridge setup would (no phone at hand fails it): `adb shell run-as <package> touch files/simulate_vulkan_fail`.
            if (BuildConfig.TEST_HOOKS && launchedOnVulkan && (!activity.intent.hasExtra(EXTRA_NETPLAY_ROLE) || gameNetplay.local) && File(activity.filesDir, SIMULATE_VULKAN_FAIL).exists()) {
                relaunchOnGles()
            }
        }
    }

    /** The first rendered frame: the game runs; what waited for it (game time, a resume, the cheats, netplay) goes now. */
    private suspend fun onFirstFrame(cfg: LaunchConfig, view: GLRetroView) {
        with(host) {
            onGameReady()
            // A Wi-Fi address that came up while the game loaded was held back (pspGive): send it now.
            pspRunning = true
            pspGive()
            if (BuildConfig.TEST_HOOKS) NxTestResults.write(host.activity, "game", "state" to "running", "tag" to gameTag, "core" to gameCoreId)
            activity.intent.getStringExtra(EXTRA_GAME_PATH)?.let { path ->
                val tag = gameTag
                val name = intentTitle ?: path.substringAfterLast('/')
                lifecycleScope.launch {
                    val rec = withContext(Dispatchers.IO) { GameTimeService.recorder(host.activity) }
                    rec.start(path, tag, name)
                    startGameTime(rec)
                }
            }
            // A Controller Type change made while the game loaded was held back (applySegaPad): send it now.
            launchedSegaSetting?.let { launched ->
                val now = frontendValues[PadOptions.SEGA_PAD] ?: SegaPadType.AUTO
                if (now != launched) sendSegaPad(now)
            }
            clearDriverMarkerLater()   // a custom driver that keeps presenting is not blamed for a later crash
            wii.onFirstFrame(view)
            wiiuMotion.onFirstFrame()
            dual.pushSecondSurface()   // a presentation shown before the view ran
            if (dual.panelShown()) dual.refreshDiscs()   // a panel up before the game ran asked too early
            // A core may change its geometry later (SET_GEOMETRY), as Azahar does a frame or so after a layout switch: the
            // picture and the pad are laid out again from the new size and aspect (both displays in a dual mode, or the
            // second one keeps fitting the new frame at the old aspect). A core turning its picture (a WonderSwan game
            // held upright) moves the picture screen too. Collected before the first layout below, so no change falls
            // between the two.
            lifecycleScope.launch {
                view.getGameGeometryChanges().collect {
                    val g = view.getGameGeometry()
                    renderer.onCoreGeometry(g)
                    wii.followShape(g)
                }
            }
            renderer.relayoutFrontend()   // the core's geometry (a DS game's 256x384) is only known now
            // melonDS DS falls back to software when its GL renderer can't start: say so once (nothing is saved, the
            // next launch tries the GPU again). ~30 frames lets the core's first hardware frames arrive.
            if (NdsOptions.appliesTo(gameTag) && ndsRenderMode == NdsRenderer.OPENGL) {
                lifecycleScope.launch {
                    view.getGLRetroEvents().filter { it is GLRetroView.GLRetroEvents.FrameRendered }.take(30).collect {}
                    if (NdsRenderer.showFallbackNotice(ndsRenderMode, view.isHardwareRendered())) {
                        ndsFellBack = true
                        withMenu { publishNds3d(it) }
                        toast("GPU renderer unavailable — using software")
                    }
                }
            }
            // A frame means the core loaded the game (a load error aborts the view before any): the launcher may record it.
            if (launchRecords.started(launchId)) {
                activity.sendBroadcast(Intent(LaunchRecords.action(activity)).setPackage(activity.packageName))   // the menu records it
            }
            if (cfg.np != null && !gameNetplay.onFirstFrame(cfg.np, cfg.descriptor?.name ?: cfg.coreId)) return
            // Patches before the resume: they only set the core's enabled list, which a state load keeps, and a
            // widescreen group's aspect is then in place before the cover lifts.
            if (cheats.patchesSupported) cheats.applyPatches(view)
            saves.resumeAtFirstFrame(view, dataRoot, paths)
            dropResumeCover(view)
            // Single-screen launches warm the 9 save slots only after the first frame is on screen, never competing with ROM load.
            if (!dual.panelShown() && saves.slotsUi.value.isEmpty()) saves.refreshSlots()
            // Cheats sit on top of the resumed state, as minarch applies them after load.
            cheats.cheatsLoad?.join()
            cheats.refreshDolphinCheats()
            if (cheats.cheatSet.hasEnabled()) cheats.applyCheats(view)
            if (cheats.patchesSupported) {
                // The core lists the patches once the game's own code starts (seconds after a cold boot's BIOS, minutes
                // on a slow disc) and lists them again for another disc; the second-screen panel shows the tab all along.
                lifecycleScope.launch {
                    host.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        while (true) {
                            cheats.refreshPatchList()
                            delay(Ps2Patches.pollDelayMs(listed = cheats.patchSet.groups != null))
                        }
                    }
                }
            }
            achievements?.startSession()
        }
    }

    /**
     * The resume slot's screenshot over the game container from as soon as its name is known, while the core loads and
     * boots, until the resumed state's frame ([dropResumeCover]), as minarch shows it from its window's first moment.
     * Decoded off the main thread; nothing when the slot has none, or the resume already landed.
     */
    private fun showResumeCover(tag: String) {
        val saves = host.saves
        val slot = saves.resumeSlot?.takeIf { saves.resumePending && it != 8 } ?: run { noCover = true; return }   // slot 8 has no screenshot in minarch's scheme
        val file = File(host.dataRoot, host.paths.thumb(slot))
        host.lifecycleScope.launch {
            val (bmp, place) = withContext(Dispatchers.IO) {
                ResumeCover.decode(file)?.let { it to SaveStates.placeOf(file, File(host.dataRoot, host.paths.thumbPlace(slot))) }
            } ?: run { noCover = true; return@launch }
            if (!saves.resumePending || host.activity.isFinishing) return@launch
            host.renderer.resumeShot = ResumeShot(bmp.width, bmp.height, place)
            // Where the picture is drawn, or will be; else (before the game view, or a DS / 3DS before its first frame) the pad skin's glass for the picture the screenshot holds.
            val picture = { host.renderer.thumbnailPicture() ?: host.padLayout.takeIf { it.skinShown }?.skinPlacement()?.let(::coverGlass) }
            val twoScreens = DualScreenConsole.appliesTo(tag)
            val dual = host.dual
            // A DS / 3DS split with the picture on the second display: the screenshot's screen is drawn there.
            val spot: () -> CoverSpot? = if (!twoScreens) { { CoverSpot(ThumbnailDisplay.MAIN, picture()) } } else { {
                twoScreenCoverSpot(
                    pending = dual.dualSettling(),
                    onSecond = dual.dualMode == DualMode.SPLIT && dual.pictureOn == PictureOn.SECOND,
                    second = dual.splitPictureScreens(),
                    main = picture(),
                )
            } }
            resumeCover = ResumeCover(host.activity, host.activity.findViewById(R.id.gameContainer), twoScreens, spot, dual::coverLayer).also { cover ->
                host.renderer.onPictureLaidOut = { resumeCover?.place() }
                dual.onSecondChanged = { resumeCover?.place() }
                cover.show(bmp)
                host.retroView?.let(cover::follow)   // the game view came first
            }
        }
    }

    /**
     * The skin glass a resume screenshot belongs on: a one-screen game's picture glass, else the DS / 3DS top screen
     * (the screenshot is that screen alone): its own glass, or the top half of a stacked one.
     */
    private fun coverGlass(placement: SkinPlacement): PxRect? {
        placement.glass(GlassScreen.PICTURE)?.let { return it.rect }
        placement.glass(GlassScreen.TOP)?.let { return it.rect }
        return placement.glass(GlassScreen.STACK)?.rect?.let { it.copy(height = it.height / 2f) }
    }

    /**
     * The resume is done (or failed): the cover fades once [ResumeCover.SETTLE_FRAMES] of the game's frames in a row
     * keep the picture's shape ([CoverSettle]), so its own frame is on screen under it (the surface shows a drawn frame a
     * frame or two later).
     */
    private fun dropResumeCover(view: GLRetroView) {
        val cover = resumeCover ?: return
        host.lifecycleScope.launch {
            val settle = CoverSettle(ResumeCover.SETTLE_FRAMES, ResumeCover.SETTLE_MAX_FRAMES)
            view.getGLRetroEvents().filter { it is GLRetroView.GLRetroEvents.FrameRendered }
                .first { settle.frame(view.getGameGeometry().toList()) }
            cover.fadeOut()
            if (resumeCover === cover) resumeCover = null
        }
    }

    private fun observeErrors(view: GLRetroView, coreFile: String, loadFailure: (List<String>) -> Pair<String, String>?) {
        host.lifecycleScope.launch {
            view.getGLRetroErrors().flowWithLifecycle(host.lifecycle, Lifecycle.State.STARTED).collect { code ->
                if (code == GLRetroView.ERROR_LOAD_LIBRARY) {
                    val lines = runCatching { view.getRecentCoreErrors() }.getOrDefault(emptyList())
                    host.fail(CoreLoadFailure.message(coreFile, lines))
                    return@collect
                }
                val name = when (code) {
                    GLRetroView.ERROR_LOAD_GAME -> "ERROR_LOAD_GAME"
                    GLRetroView.ERROR_GL_NOT_COMPATIBLE -> "ERROR_GL_NOT_COMPATIBLE"
                    GLRetroView.ERROR_SERIALIZATION -> "ERROR_SERIALIZATION"
                    GLRetroView.ERROR_CHEAT -> "ERROR_CHEAT"
                    else -> "ERROR_GENERIC($code)"
                }
                if (code == GLRetroView.ERROR_LOAD_GAME) {
                    val lines = runCatching { view.getRecentCoreErrors() }.getOrDefault(emptyList())
                    lines.forEach { NxLog.i(TAG_LOG, "core said: $it") }
                    loadFailure(lines)?.let { (message, title) -> host.fail(message, title); return@collect }
                }
                if (code == GLRetroView.ERROR_GL_NOT_COMPATIBLE) {
                    // netplay: a relaunch would start without the session (it is gone), so the dialog says what to do. An
                    // ended link session's relaunch ([GameNetplay.local]) is a plain launch, which relaunches as any other.
                    val netplaySession = host.activity.intent.hasExtra(GameNetplay.EXTRA_NETPLAY_ROLE) && !host.gameNetplay.local
                    // A custom driver failed (to load, to create its device, or to share its frames): the system driver
                    // next, unless that failed here already; the system driver failed: OpenGL ES.
                    val driver = host.launchedDriver
                    val switch = CoreRegistry.forId(host.gameCoreId)?.vulkan
                    val next = GpuDriverChoice.afterStartFailure(
                        launchedOnVulkan, driver?.id,
                        GraphicsApiOptions.recordedFailure(switch, host.gameCoreId in host.settings.vulkanFailedCores) || launchedAutoForDriver,
                        netplaySession, vulkanOnly = switch?.vulkanOnly == true,
                    )
                    val gamePath = host.activity.intent.getStringExtra(EXTRA_GAME_PATH)
                    if (gamePath != null && driver != null && GpuDriverChoice.blamesDriver(next, driver.id, vulkanOnly = switch?.vulkanOnly == true)) {
                        host.settings.gpuDriverCrashes = GpuDriverCrash.record(host.settings.gpuDriverCrashes, gamePath, driver.id)
                    }
                    when (next) {
                        GpuDriverChoice.Next.SYSTEM_DRIVER -> host.relaunchOnSystemDriver()
                        GpuDriverChoice.Next.GLES_NO_RECORD ->
                            host.relaunchOnGles(record = false, notice = GpuDriverChoice.named(GpuDriverChoice.GLES_NOTICE, driver?.name.orEmpty()))
                        GpuDriverChoice.Next.GLES_RECORD -> host.relaunchOnGles()
                        GpuDriverChoice.Next.FAIL_MESSAGE -> host.fail(
                            if (driver != null) GpuDriverChoice.named(GpuDriverChoice.NETPLAY_FAIL, driver.name)
                            else if (switch?.vulkanOnly == true) GpuDriverChoice.VULKAN_ONLY_FAIL
                            else "Vulkan could not start for this game on this device. Set Display → Graphics API to OpenGL ES."
                        )
                        GpuDriverChoice.Next.SHOW_ERROR -> Unit
                    }
                    if (next != GpuDriverChoice.Next.SHOW_ERROR) return@collect
                }
                host.fail("The core reported $name")
            }
        }
    }

    /**
     * onDestroy: the Wii U local server stops, the resume cover goes, the Wi-Fi watch and locks are let go, and the
     * RomCache holds this game took go, as does one taken later (an unpack or copy that outlived the screen) at once.
     */
    fun onDestroy() {
        destroyed = true
        wiiuOnline?.let { o -> wiiuOnline = null; Thread { o.stop() }.start() }
        resumeCover?.remove()   // a quit before the resumed frame: nothing of it stays on either display
        resumeCover = null
        unwatchWifi()
        dropBroadcasts()
        dsWifi?.let { runCatching { if (it.isHeld) it.release() } }
        dsWifi = null
        cacheHoldsDrained = true
        releaseCacheHolds()
    }

    /**
     * Records a RomCache hold this game took, for onDestroy to release. The blocking unpack/copy that took it runs on
     * after a back-out cancels lifecycleScope, so it may land after onDestroy drained: then it is released here. Either
     * this sees [cacheHoldsDrained] after its add, or onDestroy's drain (after setting it) sees the add; poll releases once.
     */
    private fun keepCacheHold(name: String) {
        cacheHolds += name
        if (cacheHoldsDrained) releaseCacheHolds()
    }

    private fun releaseCacheHolds() {
        while (true) RomCache.release(host.activity, cacheHolds.poll() ?: break)
    }

    /** A 3DS game's title id against its file name, for 3DS Download Play's hand-off ([N3dsDownloadPlayHandoff]). */
    private fun recordN3dsTitle(configDir: File, titleId: Long, romFileName: String) = runCatching {
        val index = File(configDir.apply { mkdirs() }, N3dsDownloadPlayHandoff.INDEX_FILE)
        val text = if (index.isFile) index.readText() else ""
        if (N3dsDownloadPlayHandoff.titles(text)[titleId] != romFileName) index.writeText(N3dsDownloadPlayHandoff.withTitle(text, titleId, romFileName))
    }.onFailure { NxLog.w(TAG_LOG, "recording the 3DS title failed", it) }

    /**
     * A top-level RomCache entry, held for this game; a copy whose stamp still matches the source is reused (and touched:
     * its mtime is its last use). The stamp, `<file name>.nxstamp` beside it, is the source's size
     * and last-modified ([realPathCopyStamp]): a same-size patched ROM is copied again. The copy goes to `<file name>.part`
     * and is renamed into place, the old stamp dropped first, so a kill mid-copy leaves no torn copy that passes for whole.
     * A [fileName] with a folder part (a sheet's `.disk/<disc>`) is copied into that folder, which is the entry the sweep
     * sees: it is locked and held whole.
     */
    private fun copyToCache(ref: ContentRef, fileName: String): File {
        val refs = host.refs
        val root = RomCache.root(host.activity).apply { mkdirs() }
        val target = File(root, fileName)
        val dir = target.parentFile!!.apply { mkdirs() }
        val stampFile = File(dir, cacheSiblingName(target.name, REAL_PATH_STAMP))
        val part = File(dir, cacheSiblingName(target.name, ".part"))
        val entry = fileName.substringBefore('/')
        if (RomCache.isOwn(entry)) throw IOException("$fileName is in the cache's own folder")
        RomCache.withEntryLock(root, entry) {
            RomCache.hold(host.activity, entry); keepCacheHold(entry)
            if (dir == root) { RomCache.hold(host.activity, stampFile.name); keepCacheHold(stampFile.name) }   // a swept stamp would only cost a recopy, but keep it
            val size = refs.size(ref) ?: -1L
            val stamp = realPathCopyStamp(size, refs.lastModified(ref))
            val stored = runCatching { stampFile.takeIf { it.isFile }?.readSmallText() }.getOrNull()
            if (reuseRealPathCopy(target.isFile, target.length(), size, stored, stamp)) {
                RomCache.touch(stampFile)
                return target.also { RomCache.touch(File(root, entry), it) }
            }
            // The .part is its own top-level name to the sweep: held while it grows, so a big ISO's is never trimmed mid-copy.
            if (dir == root) RomCache.hold(host.activity, part.name)
            try {
                val input = refs.openInput(ref) ?: throw IOException("Cannot open input stream")
                input.use { source -> part.outputStream().use { source.copyTo(it, 1 shl 20) } }
                stampFile.delete()   // describes the copy being replaced; a kill before the new stamp only costs a recopy
                if (!part.renameTo(target)) throw IOException("Cannot move ${part.name} into place")
                // An unknown size never matches (reuseRealPathCopy), so its stamp is not worth writing.
                if (size >= 0) runCatching { stampFile.writeAtomically(stamp.encodeToByteArray()) }
                    .onFailure { NxLog.w(TAG_LOG, "could not stamp the cache copy of $fileName", it) }
            } finally {
                part.delete()
                if (dir == root) RomCache.release(host.activity, part.name)
            }
            return target
        }
    }

    /**
     * The N64 game's hi-res texture pack when Use High-Res textures is on (GLideN64 only): `<NAME>_HIRESTEXTURES.hts`, named
     * by the ROM header, in [home]'s `Textures/N64/` or else in `.cache/` in the game's folder, served to the core as a
     * read-only virtual file ([N64HiresPack]). Empty when there is none; a pack that cannot be found or opened only leaves
     * the original textures.
     */
    private suspend fun n64HiresPack(values: Map<String, String>, onVulkan: Boolean, content: ContentRef, inner: File?, home: ContentRef?): List<VirtualFile> {
        if (!N64HiresPack.wanted(values, onVulkan)) return emptyList()
        val refs = host.refs
        val head = runCatching { (inner?.inputStream() ?: refs.openInput(content))?.use { it.readUpTo(N64HiresPack.HEADER_BYTES) } }.getOrNull()
        val name = head?.let(N64HiresPack::headerName)
            ?: return emptyList<VirtualFile>().also { NxLog.w(TAG_LOG, "N64 hi-res pack: no ROM header name") }
        val source = AndroidRomsSources.of(host.activity)
        val fileName = N64HiresPack.fileName(name)
        suspend fun under(root: ContentRef?, path: List<String>) = runCatching {
            var dir = root ?: return@runCatching null
            for (part in path) dir = source.child(dir, part)?.takeIf { it.isDirectory }?.ref ?: return@runCatching null
            source.child(dir, fileName)?.takeIf { !it.isDirectory }
        }.getOrNull()
        val folder = host.activity.intent.getStringExtra(GameActivity.EXTRA_FOLDER_URI)?.takeIf { it.isNotEmpty() }?.let(::ContentRef)
        val pack = under(home, N64HiresPack.HOME_PATH) ?: under(folder, listOf(N64HiresPack.FOLDER))
            ?: return emptyList<VirtualFile>().also {
                NxLog.i(TAG_LOG, "N64 hi-res pack: no $fileName in ${N64HiresPack.HOME_PATH.joinToString("/")}/ or ${N64HiresPack.FOLDER}/")
            }
        val pfd = runCatching { refs.openFd(pack.ref, "r") }.getOrNull()
            ?: return emptyList<VirtualFile>().also { NxLog.w(TAG_LOG, "N64 hi-res pack: cannot open $fileName") }
        NxLog.i(TAG_LOG, "N64 hi-res pack: ${pack.ref.value}")
        return listOf(VirtualFile("${N64HiresPack.VIRTUAL_DIR}/$fileName", pfd))
    }

    /**
     * When this app first ran with fceumm's turbo on by default: cfg files written before then hold the old default
     * ([CoreConfigStore.migrateFceummTurbo]). Kept in its own prefs file, written once.
     */
    private fun fceummTurboSince(): Long {
        val prefs = Prefs.open(host.activity, "nx-migrations")
        prefs.getLong(KEY_FCEUMM_TURBO_SINCE, 0L).takeIf { it > 0L }?.let { return it }
        return System.currentTimeMillis().also { prefs.edit(commit = true) { putLong(KEY_FCEUMM_TURBO_SINCE, it) } }
    }
}

/**
 * The 3DS title from the start of [s] ([N3dsTitle.parse]): the first header, and for a cart image (NCSD) on to its
 * partition 0's NCCH header (0x4000 on dumped carts), a few KB in all.
 */
private fun readN3dsTitle(s: java.io.InputStream): N3dsTitle? {
    val head = s.readUpTo(N3dsTitle.HEADER)
    if (head.size < N3dsTitle.HEADER) return null
    val offset = N3dsTitle.ncchOffset(head) ?: return N3dsTitle.parse(head)
    // On to the end of the NCCH header at [offset], which starts at or past the NCSD header's end.
    return N3dsTitle.parse(head + s.readUpTo(offset.toInt()))
}

/**
 * What a real-path cache copy was made from ([LaunchPipeline.copyToCache]): the source's size and, when its provider
 * reports one, its last-modified. Without a last-modified it is size only.
 */
internal fun realPathCopyStamp(size: Long, lastModified: Long?): String = "$size:${lastModified ?: "?"}"

/**
 * `<file name><suffix>`, or `<hash of the name><suffix>` when that (plus writeAtomically's `.xxxxxxxx.tmp`) would pass
 * the 255-byte file-name limit: a long ROM name must not fail its copy over a sibling's name.
 */
internal fun cacheSiblingName(fileName: String, suffix: String): String =
    if ((fileName + suffix).encodeToByteArray().size + 14 <= 255) fileName + suffix
    else fileName.hashCode().toUInt().toString(16) + suffix

/** A cache copy is reused only when the source's size is known, the copy has it, and its stored stamp is [stamp]. */
internal fun reuseRealPathCopy(copyExists: Boolean, copyLength: Long, size: Long, storedStamp: String?, stamp: String): Boolean =
    copyExists && size >= 0 && copyLength == size && storedStamp?.trim() == stamp

/** The launch's EXTRA_OPTIONS (`key=value`, the value may hold `=`); an entry without a key is dropped, a later key wins. */
internal fun optionExtras(extras: Array<String>): Map<String, String> =
    extras.mapNotNull { kv -> kv.indexOf('=').takeIf { it > 0 }?.let { kv.substring(0, it) to kv.substring(it + 1) } }.toMap()

/** [options] with [forced]'s values in place of the same keys, in their order, then the forced keys [options] lacks. */
internal fun withForced(options: List<Variable>, forced: Map<String, String>): List<Variable> =
    options.map { v -> forced[v.key]?.let { Variable(v.key, it) } ?: v } +
        forced.filterKeys { k -> options.none { it.key == k } }.map { (k, v) -> Variable(k, v) }
