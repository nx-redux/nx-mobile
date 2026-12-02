package com.nxredux.mobile.moonlight

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import com.limelight.R
import com.limelight.binding.PlatformBinding
import com.limelight.computers.ComputerManagerListener
import com.limelight.computers.ComputerManagerService
import com.limelight.nvstream.http.ComputerDetails
import com.limelight.nvstream.http.HostHttpResponseException
import com.limelight.nvstream.http.NvApp
import com.limelight.nvstream.http.NvHTTP
import com.limelight.nvstream.http.PairingManager
import com.limelight.nvstream.jni.MoonBridge
import com.limelight.nvstream.wol.WakeOnLanSender
import com.limelight.preferences.GlPreferences
import com.limelight.utils.CacheHelper
import com.limelight.utils.ServerHelper
import com.nxredux.mobile.runner.BottomScreen
import com.nxredux.mobile.runner.DualScreen
import com.nxredux.mobile.runner.PictureOn
import com.nxredux.mobile.runner.SecondScreens
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.AndroidDeviceInfo
import com.nxredux.mobile.tryOrNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParserException
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.StringReader
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.URI
import java.net.URISyntaxException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

/**
 * Moonlight's engine (the vendored `:moonlight` module: [ComputerManagerService] and the nvstream HTTP client) behind
 * [MoonlightController], for the NX Redux menu. Everything Moonlight's own PC and app screens did (discovery and polling
 * through the service, pairing, Wake-on-LAN, quitting a session, the app list and its box art, hidden apps, adding a PC by
 * address) is here; [start] hands a stream to Moonlight's Game activity.
 *
 * The service's calls are made on one lane ([serial]) so start, stop, open and close apply in the order they were asked.
 */
class AndroidMoonlight(context: Context, private val scope: CoroutineScope, override val pad: PadButtons,
    override val input: StreamInput, override val panelPrefs: StreamPanelPrefs) : MoonlightController {
    private val app = context.applicationContext
    private val io = Dispatchers.IO
    private val serial = Dispatchers.IO.limitedParallelism(1)

    override val settings: MoonlightSettings = AndroidMoonlightSettings(app)

    // --- The service ---

    @Volatile private var binder: ComputerManagerService.ComputerManagerBinder? = null
    private var binderReady = CompletableDeferred<ComputerManagerService.ComputerManagerBinder>()
    private var bound = false
    private val bindLock = Any()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            val b = service as ComputerManagerService.ComputerManagerBinder
            binder = b
            synchronized(bindLock) { binderReady.complete(b) }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            // The service's process died: its polling went with it. The connection stays (BIND_AUTO_CREATE) and restarts it.
            binder = null
            synchronized(bindLock) { binderReady = CompletableDeferred() }
            pollingRunning = false
        }
    }

    /** The service's binder, bound on first use, once its discovery side is ready. */
    private suspend fun ensureBinder(): ComputerManagerService.ComputerManagerBinder {
        val ready = synchronized(bindLock) {
            if (!bound) bound = app.bindService(Intent(app, ComputerManagerService::class.java), connection, Context.BIND_AUTO_CREATE)
            binderReady
        }
        val b = ready.await()
        withContext(io) { b.waitForReady() }
        return b
    }

    // --- Hosts ---

    private val _hosts = MutableStateFlow<List<MoonlightHost>>(emptyList())
    override val hosts: StateFlow<List<MoonlightHost>> = _hosts.asStateFlow()
    private val known = HashMap<String, MoonlightHost>()

    private fun publishHosts() {
        _hosts.value = synchronized(known) { known.values.sortedWith(compareBy({ it.name.lowercase() }, { it.uuid })) }
    }

    /** The service's listener: every poll's result, from its threads. */
    private val listener = ComputerManagerListener { details -> onDetails(details) }

    private fun onDetails(d: ComputerDetails) {
        val uuid = d.uuid ?: return
        val host = d.toHost()
        synchronized(known) { known[uuid] = host }
        publishHosts()
        onAppDetails(d, host)
    }

    private fun ComputerDetails.toHost(): MoonlightHost {
        fun text(v: Any?) = v?.toString() ?: "None"
        return MoonlightHost(
            uuid = uuid,
            name = name.orEmpty(),
            state = when (state) {
                ComputerDetails.State.ONLINE -> MoonlightHostState.ONLINE
                ComputerDetails.State.OFFLINE -> MoonlightHostState.OFFLINE
                else -> MoonlightHostState.UNKNOWN
            },
            paired = pairState == PairingManager.PairState.PAIRED,
            address = activeAddress?.address,
            runningAppId = runningGameId,
            canWake = !macAddress.isNullOrEmpty(),
            gameStream = nvidiaServer,
            details = listOf(
                "Name" to text(name), "State" to text(state), "Active address" to text(activeAddress), "UUID" to text(uuid),
                "Local address" to text(localAddress), "Remote address" to text(remoteAddress), "IPv6 address" to text(ipv6Address),
                "Manual address" to text(manualAddress), "MAC address" to text(macAddress), "Pair state" to text(pairState),
                "Running app ID" to runningGameId.toString(), "HTTPS port" to httpsPort.toString(),
            ),
        )
    }

    @Volatile private var updating = false
    private var pollingRunning = false   // only touched on [serial]
    private var poller: ComputerManagerService.ApplistPoller? = null   // only touched on [serial]

    override fun startUpdates() {
        updating = true
        scope.launch(serial) { startPolling() }
    }

    override fun stopUpdates() {
        updating = false
        scope.launch(serial) { stopPolling() }
    }

    private suspend fun startPolling() {
        val b = ensureBinder()
        if (!updating || pollingRunning) return
        pollingRunning = true
        b.startPolling(listener)
        poller?.start()
    }

    private fun stopPolling() {
        if (!pollingRunning) return
        pollingRunning = false
        poller?.stop()
        binder?.stopPolling()
    }

    // --- Adding a PC ---

    override suspend fun addHost(address: String): MoonlightAddResult = withContext(io) {
        val b = ensureBinder()
        val uri = parseAddress(address)
        val host = uri?.host?.takeIf { it.isNotEmpty() }
            ?: return@withContext MoonlightAddResult.Failed(app.getString(R.string.addpc_unknown_host))
        val details = ComputerDetails()
        val success = try {
            details.manualAddress = ComputerDetails.AddressTuple(host, uri.port.takeIf { it != -1 } ?: NvHTTP.DEFAULT_HTTP_PORT)
            b.addComputerBlocking(details)
        } catch (e: IllegalArgumentException) {
            // OkHttp refusing a host name that does not canonicalize.
            return@withContext MoonlightAddResult.Failed(app.getString(R.string.addpc_unknown_host))
        }
        if (success) {
            onDetails(details)
            return@withContext MoonlightAddResult.Added(details.name.orEmpty())
        }
        if (isWrongSubnetSiteLocalAddress(host)) return@withContext MoonlightAddResult.Failed(app.getString(R.string.addpc_wrong_sitelocal))
        val ports = MoonBridge.testClientConnectivity(ServerHelper.CONNECTION_TEST_SERVER, 443, MoonBridge.ML_PORT_FLAG_TCP_47984 or MoonBridge.ML_PORT_FLAG_TCP_47989)
        MoonlightAddResult.Failed(
            app.getString(if (ports != MoonBridge.ML_TEST_RESULT_INCONCLUSIVE && ports != 0) R.string.nettest_text_blocked else R.string.addpc_fail)
        )
    }

    /** `127.0.0.1:47989`, `[::1]:47989`, `host` or a bare IPv6 literal, as a URI (Moonlight's own parse); null when it is none of them. */
    private fun parseAddress(raw: String): URI? {
        try {
            val uri = URI("moonlight://$raw")
            if (!uri.host.isNullOrEmpty()) return uri
        } catch (_: URISyntaxException) {}
        try {
            val uri = URI("moonlight://[$raw]")
            if (!uri.host.isNullOrEmpty()) return uri
        } catch (_: URISyntaxException) {}
        return null
    }

    /** A private IPv4 address that matches none of this device's networks: the person typed the PC's LAN address from elsewhere. */
    private fun isWrongSubnetSiteLocalAddress(address: String): Boolean = try {
        val target = InetAddress.getByName(address)
        if (target !is Inet4Address || !target.isSiteLocalAddress) false
        else {
            val targetBytes = target.address
            val onSubnet = NetworkInterface.getNetworkInterfaces().toList().any { iface ->
                iface.interfaceAddresses.any { a ->
                    val ours = a.address
                    ours is Inet4Address && ours.isSiteLocalAddress && (0 until a.networkPrefixLength.toInt()).all { i ->
                        (ours.address[i / 8].toInt() and (1 shl (i % 8))) == (targetBytes[i / 8].toInt() and (1 shl (i % 8)))
                    }
                }
            }
            !onSubnet
        }
    } catch (e: Exception) {
        false   // some broken devices throw from inside getNetworkInterfaces()
    }

    // --- Pairing ---

    @Volatile private var pairing: NvHTTP? = null
    @Volatile private var pairCancelled = false

    override fun newPin(): String = PairingManager.generatePinString()

    override suspend fun pair(uuid: String, pin: String): MoonlightPairResult {
        val b = ensureBinder()
        val computer = b.getComputer(uuid) ?: return MoonlightPairResult.Error(app.getString(R.string.error_pc_offline))
        if (computer.state == ComputerDetails.State.OFFLINE || computer.activeAddress == null) return MoonlightPairResult.Offline
        pairCancelled = false
        // Polling stops while pairing and waits for the polls in flight, as Moonlight's PC list did.
        withContext(serial) { stopPolling(); b.waitForPollingStopped() }
        try {
            return withContext(io) { runPairing(b, computer, pin) }
        } finally {
            pairing = null
            withContext(NonCancellable + serial) { if (updating) startPolling() }
        }
    }

    private fun runPairing(b: ComputerManagerService.ComputerManagerBinder, computer: ComputerDetails, pin: String): MoonlightPairResult {
        return try {
            val http = NvHTTP(
                ServerHelper.getCurrentAddressFromComputer(computer), computer.httpsPort, b.uniqueId, computer.serverCert,
                PlatformBinding.getCryptoProvider(app),
            )
            if (http.pairState == PairingManager.PairState.PAIRED) return MoonlightPairResult.Paired
            pairing = http
            if (pairCancelled) return MoonlightPairResult.Cancelled
            val pm = http.pairingManager
            when (pm.pair(http.getServerInfo(true), pin)) {
                PairingManager.PairState.PIN_WRONG -> MoonlightPairResult.WrongPin
                PairingManager.PairState.FAILED -> MoonlightPairResult.Failed(sessionRunning = computer.runningGameId != 0)
                PairingManager.PairState.ALREADY_IN_PROGRESS -> MoonlightPairResult.AlreadyInProgress
                PairingManager.PairState.PAIRED -> {
                    // Pin this certificate for later HTTPS use, and force a refresh before the pair state is read again.
                    b.getComputer(computer.uuid)?.serverCert = pm.pairedCert
                    b.invalidateStateForComputer(computer.uuid)
                    MoonlightPairResult.Paired
                }
                else -> MoonlightPairResult.Error(app.getString(R.string.pair_fail))
            }
        } catch (e: UnknownHostException) {
            MoonlightPairResult.Error(app.getString(R.string.error_unknown_host))
        } catch (e: FileNotFoundException) {
            MoonlightPairResult.Error(app.getString(R.string.error_404))
        } catch (e: IOException) {
            if (pairCancelled) MoonlightPairResult.Cancelled else MoonlightPairResult.Error(e.message ?: app.getString(R.string.pair_fail))
        } catch (e: XmlPullParserException) {
            MoonlightPairResult.Error(e.message ?: app.getString(R.string.pair_fail))
        }
    }

    override fun cancelPairing() {
        pairCancelled = true
        pairing?.cancelPendingRequests()
    }

    // --- Waking, deleting, quitting, testing ---

    override suspend fun wake(uuid: String): MoonlightOutcome = withContext(io) {
        val computer = binder?.getComputer(uuid) ?: return@withContext MoonlightOutcome(false, app.getString(R.string.error_pc_offline))
        if (computer.state == ComputerDetails.State.ONLINE) return@withContext MoonlightOutcome(true, app.getString(R.string.wol_pc_online))
        if (computer.macAddress == null) return@withContext MoonlightOutcome(false, app.getString(R.string.wol_no_mac))
        try {
            WakeOnLanSender.sendWolPacket(computer)
            MoonlightOutcome(true, app.getString(R.string.wol_waking_msg).replace(WHITESPACE, " ").trim())
        } catch (e: IOException) {
            MoonlightOutcome(false, app.getString(R.string.wol_fail))
        }
    }

    override fun delete(uuid: String) {
        synchronized(known) { known.remove(uuid) }
        publishHosts()
        scope.launch(serial) {
            val b = ensureBinder()
            b.getComputer(uuid)?.let(b::removeComputer)
            withContext(io) {
                CacheHelper.openPath(false, app.cacheDir, "boxart", uuid).listFiles()?.forEach { it.delete() }
                CacheHelper.deleteCacheFile(app.cacheDir, "applist", uuid)
                app.getSharedPreferences(HIDDEN_APPS_PREFS, Context.MODE_PRIVATE).edit().remove(uuid).apply()
            }
        }
    }

    override suspend fun quit(uuid: String): MoonlightOutcome = withContext(io) {
        val b = ensureBinder()
        val computer = b.getComputer(uuid) ?: return@withContext MoonlightOutcome(false, app.getString(R.string.error_pc_offline))
        val name = _apps.value?.takeIf { it.hostUuid == uuid }?.apps?.firstOrNull { it.id == computer.runningGameId }?.name ?: "app"
        try {
            val http = NvHTTP(
                ServerHelper.getCurrentAddressFromComputer(computer), computer.httpsPort, b.uniqueId, computer.serverCert,
                PlatformBinding.getCryptoProvider(app),
            )
            val ok = http.quitApp()
            scope.launch(serial) { poller?.pollNow() }
            MoonlightOutcome(ok, app.getString(if (ok) R.string.applist_quit_success else R.string.applist_quit_fail) + " " + name)
        } catch (e: HostHttpResponseException) {
            MoonlightOutcome(false, if (e.errorCode == 599) QUIT_NOT_OURS + " (Error code: ${e.errorCode})" else e.message.orEmpty())
        } catch (e: UnknownHostException) {
            MoonlightOutcome(false, app.getString(R.string.error_unknown_host))
        } catch (e: FileNotFoundException) {
            MoonlightOutcome(false, app.getString(R.string.error_404))
        } catch (e: IOException) {
            MoonlightOutcome(false, e.message ?: app.getString(R.string.applist_quit_fail))
        } catch (e: XmlPullParserException) {
            MoonlightOutcome(false, e.message ?: app.getString(R.string.applist_quit_fail))
        }
    }

    override suspend fun testNetwork(): String = withContext(io) {
        val ret = MoonBridge.testClientConnectivity(ServerHelper.CONNECTION_TEST_SERVER, 443, MoonBridge.ML_PORT_FLAG_ALL)
        when (ret) {
            MoonBridge.ML_TEST_RESULT_INCONCLUSIVE -> app.getString(R.string.nettest_text_inconclusive)
            0 -> app.getString(R.string.nettest_text_success)
            else -> app.getString(R.string.nettest_text_failure) + MoonBridge.stringifyPortFlags(ret, "\n")
        }
    }

    // --- Apps ---

    private val _apps = MutableStateFlow<MoonlightApps?>(null)
    override val apps: StateFlow<MoonlightApps?> = _apps.asStateFlow()

    // Only touched under [appsLock]: the open PC, its app list as last read, the raw text it came from, and the hidden ids.
    private val appsLock = Any()
    private var appsUuid: String? = null
    private var appsName = ""
    private var appList: List<NvApp> = emptyList()
    private var appsLoaded = false
    private var lastRaw: String? = null
    private var runningId = 0
    private var hidden: Set<Int> = emptySet()
    private var appsEnd: MoonlightAppsEnd? = null

    private fun hiddenIds(uuid: String): Set<Int> =
        app.getSharedPreferences(HIDDEN_APPS_PREFS, Context.MODE_PRIVATE).getStringSet(uuid, emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()

    override fun openApps(uuid: String) {
        scope.launch(serial) {
            val b = ensureBinder()
            val computer = b.getComputer(uuid) ?: return@launch
            val cached = withContext(io) {
                tryOrNull { CacheHelper.readInputStreamToString(CacheHelper.openCacheFileForInput(app.cacheDir, "applist", uuid)) }
            }
            val parsed = cached?.let(::parseApps)
            synchronized(appsLock) {
                appsUuid = uuid
                appsName = computer.name.orEmpty()
                appList = parsed.orEmpty()
                appsLoaded = parsed != null
                lastRaw = cached.takeIf { parsed != null }
                runningId = computer.runningGameId
                hidden = hiddenIds(uuid)
                appsEnd = null
                publishApps()
            }
            parsed?.let { fetchArt(uuid, it) }
            poller?.stop()
            poller = b.createAppListPoller(computer).also { if (pollingRunning) it.start() }
        }
    }

    override fun disconnect() = MoonlightService.disconnect()

    override fun closeApps() {
        scope.launch(serial) {
            poller?.stop()
            poller = null
            synchronized(appsLock) { appsUuid = null; appList = emptyList(); lastRaw = null; appsEnd = null; _apps.value = null }
        }
    }

    override fun setHidden(uuid: String, appId: Int, hidden: Boolean) {
        synchronized(appsLock) {
            if (appsUuid != uuid) return
            this.hidden = if (hidden) this.hidden + appId else this.hidden - appId
            app.getSharedPreferences(HIDDEN_APPS_PREFS, Context.MODE_PRIVATE).edit()
                .putStringSet(uuid, this.hidden.mapTo(HashSet()) { it.toString() }).apply()
            publishApps()
        }
    }

    private fun parseApps(raw: String): List<NvApp>? =
        try { NvHTTP.getAppListByReader(StringReader(raw)) } catch (e: XmlPullParserException) { null } catch (e: IOException) { null }

    /** A poll of the open PC: it going offline or unpaired ends the list; a new app list or running app updates it. */
    private fun onAppDetails(d: ComputerDetails, host: MoonlightHost) {
        var fetch: List<NvApp>? = null
        synchronized(appsLock) {
            if (appsUuid != d.uuid) return
            when {
                d.state == ComputerDetails.State.OFFLINE -> appsEnd = MoonlightAppsEnd.OFFLINE
                d.state == ComputerDetails.State.ONLINE && d.pairState != PairingManager.PairState.PAIRED -> appsEnd = MoonlightAppsEnd.UNPAIRED
                else -> {
                    val raw = d.rawAppList
                    val running = d.runningGameId
                    if (raw != null && raw != lastRaw) {
                        val parsed = parseApps(raw) ?: return
                        lastRaw = raw
                        appList = parsed
                        appsLoaded = true
                        fetch = parsed
                    } else if (running == runningId) return
                    runningId = running
                }
            }
            appsName = host.name
            publishApps()
        }
        fetch?.let { fetchArt(d.uuid, it) }
    }

    /** Called with [appsLock] held. */
    private fun publishApps() {
        val uuid = appsUuid ?: return
        _apps.value = MoonlightApps(
            hostUuid = uuid, hostName = appsName,
            apps = appList.map { a ->
                MoonlightApp(a.appId, a.appName, a.isHdrSupported, running = a.appId == runningId, hidden = a.appId in hidden, art = artFile(uuid, a.appId).takeIf { it.exists() }?.let { "file://${it.absolutePath}" })
            },
            loaded = appsLoaded, runningAppId = runningId, end = appsEnd,
        )
    }

    // --- Box art ---

    private val artGate = Semaphore(3)
    private val artRequested = ConcurrentHashMap.newKeySet<String>()

    private fun artFile(uuid: String, appId: Int): File = CacheHelper.openPath(false, app.cacheDir, "boxart", uuid, "$appId.png")

    /** Fetches the box art [apps] lack from [uuid] (three at a time), then publishes the list again with it. */
    private fun fetchArt(uuid: String, apps: List<NvApp>) {
        for (a in apps) {
            if (artFile(uuid, a.appId).exists() || !artRequested.add("$uuid/${a.appId}")) continue
            scope.launch(io) {
                artGate.withPermit {
                    val ok = tryOrNull {
                        val b = binder ?: return@tryOrNull false
                        val computer = b.getComputer(uuid) ?: return@tryOrNull false
                        val http = NvHTTP(ServerHelper.getCurrentAddressFromComputer(computer), computer.httpsPort, b.uniqueId, computer.serverCert, PlatformBinding.getCryptoProvider(app))
                        http.getBoxArt(a).use { input ->
                            val file = artFile(uuid, a.appId)
                            file.parentFile?.mkdirs()
                            val part = File(file.parentFile, "${a.appId}.part")
                            part.outputStream().use { out -> CacheHelper.writeInputStreamToOutputStream(input, out, MAX_ART_BYTES) }
                            part.renameTo(file)
                        }
                    } == true
                    if (ok) synchronized(appsLock) { if (appsUuid == uuid) publishApps() }
                    else artRequested.remove("$uuid/${a.appId}")   // asked again when the list next changes
                }
            }
        }
    }

    // --- Streaming ---

    override fun start(uuid: String, appId: Int): String? {
        val b = binder ?: return app.getString(R.string.error_manager_not_running)
        val computer = b.getComputer(uuid) ?: return app.getString(R.string.error_pc_offline)
        if (computer.state == ComputerDetails.State.OFFLINE || computer.activeAddress == null) return app.getString(R.string.pair_pc_offline)
        val listed = _apps.value?.takeIf { it.hostUuid == uuid }?.apps?.firstOrNull { it.id == appId }
        val target = NvApp(listed?.name ?: "app", appId, listed?.hdr ?: false)
        ensureGlRenderer()
        val intent = ServerHelper.createStartIntent(app, target, computer, b).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val display = streamDisplay()
        MoonlightSplits.streaming = true   // before the window opens: the split is decided as it does
        val menu = MoonlightService.menuActivity?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }
        val options = display?.let { ActivityOptions.makeBasic().setLaunchDisplayId(it).toBundle() }
        // From the menu's own activity the stream lands in its task, beside it (a half-folded phone splits the window).
        if (menu != null && display == null) menu.startActivity(intent.apply { flags = flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv() })
        else if (options != null) app.startActivity(intent, options)
        else app.startActivity(intent)
        return null
    }

    /**
     * The display the stream goes on when a handheld has a second screen and the bottom screen's panel is to use the other:
     * the picture screen, as for a game ([DualScreen.pictureOn]: the wider one, or what Settings → Second screen → Bottom
     * screen says). Null: the display this app is on, as usual.
     */
    @Suppress("DEPRECATION")
    private fun streamDisplay(): Int? {
        val settings = AndroidAppSettings(app)
        if (!settings.secondScreen || !AndroidStreamPanelPrefs(app).enabled) return null
        val second = SecondScreens(app).builtInNow() ?: return null
        val dm = app.getSystemService(android.hardware.display.DisplayManager::class.java)
        val main = dm.getDisplay(android.view.Display.DEFAULT_DISPLAY) ?: return null
        val a = android.graphics.Point().also { main.getRealSize(it) }
        val b = android.graphics.Point().also { second.getRealSize(it) }
        val picture = DualScreen.pictureOn(
            maxOf(a.x, a.y), minOf(a.x, a.y), maxOf(b.x, b.y), minOf(b.x, b.y),
            BottomScreen.resolve(null, settings.bottomScreen),
        )
        return if (picture == PictureOn.SECOND) second.displayId else null
    }

    /**
     * Moonlight's decoder choices depend on the GPU's name ([com.limelight.binding.video.MediaCodecHelper]); its PC list used
     * to read it from a GL surface and keep it. The menu's own probe ([AndroidDeviceInfo.gpu]) gives the same string.
     */
    private fun ensureGlRenderer() {
        val gl = GlPreferences.readPreferences(app)
        if (gl.savedFingerprint == Build.FINGERPRINT && gl.glRenderer.isNotEmpty()) return
        scope.launch(io) {
            val renderer = AndroidDeviceInfo.gpu() ?: return@launch
            val prefs = GlPreferences.readPreferences(app)
            prefs.glRenderer = renderer
            prefs.savedFingerprint = Build.FINGERPRINT
            prefs.writePreferences()
        }
    }

    init { ensureGlRenderer() }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        const val HIDDEN_APPS_PREFS = "HiddenApps"
        const val MAX_ART_BYTES = 5L * 1024 * 1024
        const val QUIT_NOT_OURS = "This session wasn't started by this device, so it cannot be quit. End streaming on the original device or the PC itself."
    }
}
