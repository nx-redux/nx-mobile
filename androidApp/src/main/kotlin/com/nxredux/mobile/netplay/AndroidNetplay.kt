package com.nxredux.mobile.netplay

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.edit
import com.nxredux.mobile.settings.AndroidDeviceInfo
import com.nxredux.mobile.library.NaomiSets
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.netplay.usb.NetplayLink
import com.nxredux.mobile.netplay.usb.UsbCable
import com.nxredux.mobile.netplay.usb.UsbCables
import com.nxredux.mobile.netplay.wizard.CableLinkOffer
import com.nxredux.mobile.netplay.wizard.HostSaves
import com.nxredux.mobile.netplay.wizard.SaveSink
import com.nxredux.mobile.options.CoreConfig
import com.nxredux.mobile.options.PadOptions
import com.nxredux.mobile.runner.AndroidEmulatorConfigStore
import com.nxredux.mobile.runner.Archives
import com.nxredux.mobile.runner.BiosFolders
import com.nxredux.mobile.runner.BiosImport
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.NaomiSetsAsset
import com.nxredux.mobile.runner.SegaHeader
import com.nxredux.mobile.runner.SegaPad
import com.nxredux.mobile.runner.SegaPadType
import com.nxredux.mobile.runner.SystemFiles
import com.nxredux.mobile.runner.readUpTo
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.Prefs
import com.nxredux.mobile.storage.AndroidHomeLocator
import com.nxredux.mobile.storage.AndroidRefs
import com.nxredux.mobile.storage.ImportTree
import com.nxredux.mobile.storage.NxPaths
import com.nxredux.mobile.storage.findSave
import com.nxredux.mobile.storage.readSaveDecoded
import com.swordfish.libretrodroid.LibretroNetplay
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.channels.FileChannel
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * The Android [NetplayPlatform]: Wi-Fi state from ConnectivityManager, discovery over UDP broadcast (MulticastLock
 * held while browsing), the control channel over TCP, and the save files under [sdRoot] (the data root, asked per use).
 * Every socket call runs off the main thread.
 */
class AndroidNetplay(context: Context, private val sdRoot: () -> File) : NetplayPlatform {
    private val context = context.applicationContext
    private val connectivity = this.context.getSystemService(ConnectivityManager::class.java)
    private val prefs = Prefs.open(this.context, "netplay")

    override var lastLink: NetplayLink
        get() = prefs.getString(KEY_LINK, null).let { name -> NetplayLink.entries.firstOrNull { it.name == name } } ?: NetplayLink.WIFI
        set(value) { prefs.edit { putString(KEY_LINK, value.name) } }

    override val usb: UsbCable get() = UsbCables.get(context)

    /** Set by MainActivity: toggles FLAG_KEEP_SCREEN_ON on its window (false restores the menu's own rule). */
    @Volatile var screenOn: (Boolean) -> Unit = {}

    /** The saves staged for the current (or last) joiner, closed before the next joiner's are staged. */
    private val servingLock = Any()
    private var serving: RsyncHostSaves? = null
    /** Bumped by each [hostSaves] call (under [servingLock]); names its staging `serve/<n>`, and a superseded call stops. */
    private var hostGeneration = 0L

    override fun wifi(): WifiInfo? {
        val ip = WifiNetworks.address(connectivity)?.address?.hostAddress ?: return null
        return WifiInfo(ip, AndroidDeviceInfo.deviceName(context) ?: Build.MODEL)
    }

    override fun openWifiSettings() {
        runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    override fun advertise(game: String): Advert = advert(game, "nx-netplay-advert", { DatagramSocket().apply { broadcast = true } }) { socket ->
        var bound: Network? = null
        return@advert {
            val network = WifiNetworks.network(connectivity)
            if (network != null && network != bound) {
                runCatching { network.bindSocket(socket) }
                bound = network
            }
            WifiNetworks.broadcast(WifiNetworks.address(connectivity, network)) ?: InetAddress.getByName("255.255.255.255")
        }
    }

    override fun advertiseTo(game: String, ip: String): Advert = advert(game, "nx-netplay-advert-to", { DatagramSocket() }) { socket ->
        UsbCables.get(context).network?.let { n -> runCatching { n.bindSocket(socket) } }   // leave from the cable address
        val target = InetAddress.getByName(ip)
        return@advert { target }
    }

    /**
     * [game]'s discovery packet sent every [ADVERT_INTERVAL_MS] from its own thread until stopped. [prepare] sets the
     * socket up once and returns where each round's packet goes.
     */
    private fun advert(game: String, threadName: String, open: () -> DatagramSocket, prepare: (DatagramSocket) -> () -> InetAddress): Advert {
        val packet = NetplayWire.encodeDiscovery(game)
        val running = AtomicBoolean(true)
        val worker = thread(name = threadName, isDaemon = true) {
            val socket = try {
                open()
            } catch (e: IOException) {
                NxLog.w(TAG, "advert socket failed: ${e.message}")
                return@thread
            }
            try {
                val target = prepare(socket)
                while (running.get()) {
                    val to = target()
                    try {
                        socket.send(DatagramPacket(packet, packet.size, to, NetplayWire.DISCOVERY_PORT))
                    } catch (e: IOException) {
                        NxLog.w(TAG, "advert send failed: ${e.message}")
                    }
                    try { Thread.sleep(ADVERT_INTERVAL_MS) } catch (_: InterruptedException) { break }
                }
            } finally {
                socket.close()
            }
        }
        return object : Advert {
            override fun stop() {
                if (running.getAndSet(false)) worker.interrupt()
            }
        }
    }

    override fun browse(): Flow<FoundHost> = callbackFlow {
        val wifiManager = context.getSystemService(WifiManager::class.java)
        val lock = runCatching { wifiManager?.createMulticastLock("nx-netplay")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()
        val socket = try {
            DatagramSocket(null)
        } catch (e: IOException) {
            runCatching { lock?.release() }
            throw e
        }
        try {
            socket.reuseAddress = true
            socket.broadcast = true
            socket.soTimeout = BROWSE_POLL_MS
            socket.bind(InetSocketAddress(NetplayWire.DISCOVERY_PORT))
        } catch (e: IOException) {
            socket.close()   // an unbound socket still holds its fd
            runCatching { lock?.release() }
            throw e
        }
        launch(Dispatchers.IO) {
            val ownIp = wifi()?.ip
            val buf = ByteArray(NetplayWire.PACKET_SIZE + 16)   // a longer packet then reads as too long, not as a valid prefix
            while (isActive) {
                val p = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(p)
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (e: IOException) {
                    break   // closed by awaitClose, or the socket failed
                }
                val ip = p.address?.hostAddress ?: continue
                send(NetplayDiscovery.accept(buf, p.length, ip, ownIp) ?: continue)
            }
            close()   // a failed socket ends the flow instead of leaving it silent
        }
        awaitClose {
            socket.close()
            runCatching { lock?.release() }
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun accept(): NetplayChannel = withContext(Dispatchers.IO) {
        val server = try {
            ServerSocket()
        } catch (e: IOException) {
            throw NetplayIoException(PORT_BUSY)
        }
        try {
            server.reuseAddress = true
            server.bind(InetSocketAddress(NetplayWire.CONTROL_PORT), 1)
        } catch (e: IOException) {
            server.close()   // an unbound socket still holds its fd
            throw NetplayIoException(PORT_BUSY)
        }
        try {
            SocketChannel(blockingClosedOnCancel(server) { server.accept() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw NetplayIoException(NetplayIoException.CLOSED)
        } finally {
            server.close()
        }
    }

    override suspend fun connect(ip: String, link: NetplayLink): NetplayChannel = withContext(Dispatchers.IO) {
        val socket = Socket()
        try {
            when (link) {
                NetplayLink.WIFI, NetplayLink.CABLE_LINK_WIFI -> WifiNetworks.network(connectivity)?.let { n -> runCatching { n.bindSocket(socket) } }
                NetplayLink.USB -> UsbCables.get(context).network?.let { n -> runCatching { n.bindSocket(socket) } }
            }
            blockingClosedOnCancel(socket) { socket.connect(InetSocketAddress(ip, NetplayWire.CONTROL_PORT), CONNECT_TIMEOUT_MS) }
            SocketChannel(socket)
        } catch (e: CancellationException) {
            socket.close()
            throw e
        } catch (e: Exception) {
            socket.close()
            throw NetplayIoException(NetplayIoException.CLOSED)
        }
    }

    override suspend fun hostSaves(tag: String, romFileName: String, content: ContentRef, core: String): HostSaves {
        val made = AtomicReference<RsyncHostSaves?>()
        val gen = synchronized(servingLock) { ++hostGeneration }
        /** A newer call started (B, Host again while this one sat in the blocking import): this one touches nothing more. */
        fun superseded() = CancellationException("netplay: a newer joiner's saves are being staged")
        try {
            return withContext(Dispatchers.IO) {
                // The runner names saves after an unpacked archive's inner file under Use extracted file name: the same
                // entry here, from the archive's listing (no unpack). Unlistable: the archive name, and the lookup's
                // cross-setting candidates.
                val dc = CoreRegistry.forTag(tag)?.id?.let(NetplayCores::ggpo) == true
                val naomiSets = if (dc && Names.isArchive(romFileName)) NaomiSetsAsset.get(context) else NaomiSets.EMPTY
                val inner = NetplaySaves.hostInnerFileName(tag, romFileName, naomiSets) { Archives.entryNames(context, content, romFileName) }
                val paths = NxPaths(tag, "", romFileName, AndroidAppSettings(context).saveNaming, inner)
                // One joiner at a time: the previous joiner's daemon and staging go first (the driver closed them already
                // unless its coroutine is still unwinding; a second close waits for the first), so 18731 never has two daemons.
                synchronized(servingLock) {
                    if (gen != hostGeneration) throw superseded()
                    serving.also { serving = null }
                }?.close()
                val work = File(context.cacheDir, "netplay")
                // Each call stages in its own serve/<n>, so an older instance's close never deletes a newer joiner's files;
                // stale siblings (closed instances, a killed process's) go now.
                val serveRoot = File(work, "serve")
                val stage = File(serveRoot, gen.toString())
                serveRoot.listFiles().orEmpty().filter { it != stage }.forEach { it.deleteRecursively() }
                stage.deleteRecursively()
                try {
                    if (!stage.mkdirs()) throw IOException("cannot create ${stage.name}")
                    // The save under any handheld name, RZIP decoded; nothing staged when none exists or it is malformed.
                    // A Dreamcast game sends flycast's own files instead: its cards (or arcade saves) and console settings.
                    val found = if (dc) null else paths.findSave(sdRoot())
                    val bytes = found?.readSaveDecoded()
                    val savesDir = File(sdRoot(), paths.savesDir)
                    val names = if (dc) {
                        val arcade = CoreRegistry.loadsArchive(tag, romFileName, naomiSets)
                        stageDcFiles(stage, romFileName, arcade, savesDir)
                    } else buildList {
                        if (found != null && bytes != null) {
                            val wire = if (found.name.endsWith(".srm")) "nxsave.srm" else "nxsave.sav"
                            File(stage, wire).writeBytes(bytes)
                            add(wire)
                        }
                        // A host that plays on a copy has no backup memory there: none to send.
                        val onCopy = NetplaySaves.playsOnCopy(NetplayRole.HOST, core, CoreRegistry.forTag(tag)?.id.orEmpty())
                        if (core == NetplaySaves.SEGA_CD_CORE && !onCopy) addAll(stageSegaCdFiles(stage, tag, romFileName, savesDir))
                    }
                    RsyncHostSaves(names, Rsync.find(context), stage, work).also {
                        made.set(it)
                        synchronized(servingLock) {
                            if (gen != hostGeneration) throw superseded()   // the outer catch closes it (made)
                            serving = it
                        }
                    }
                } catch (e: Throwable) {
                    stage.deleteRecursively()   // a half-staged set is never served
                    throw e
                }
            }
        } catch (e: Throwable) {
            // Staged but never handed back (cancelled on the way out of withContext): nobody else would close it.
            made.get()?.let { h ->
                synchronized(servingLock) { if (serving === h) serving = null }
                withContext(NonCancellable + Dispatchers.IO) { h.close() }
            }
            throw e
        }
    }

    /**
     * A Dreamcast host's files under their wire names ([DcNetplaySaves.hostFiles]): from the game's save folder [savesDir]
     * and flycast's `dc/` in the system directory (what the runner's last launch left there). Missing ones are not sent:
     * the joiner's flycast then starts a blank card or default settings, as the host's own did.
     */
    private fun stageDcFiles(stage: File, romFileName: String, arcade: Boolean, savesDir: File): List<String> {
        val systemDc = File(SystemFiles.ensure(context), DcNetplaySaves.BIOS_SUBDIR)
        return DcNetplaySaves.hostFiles(romFileName, arcade).mapNotNull { f ->
            val src = File(if (f.inSystem) systemDc else savesDir, f.path).takeIf { it.isFile } ?: return@mapNotNull null
            src.copyTo(File(stage, f.wire), overwrite = true)
            f.wire
        }.sorted()
    }

    /** A Sega CD host's backup memory files ([NetplaySaves.segaCdFiles]) that exist in [savesDir], staged under their wire names. */
    private suspend fun stageSegaCdFiles(stage: File, tag: String, romFileName: String, savesDir: File): List<String> {
        val option = setting(tag, NetplaySaves.SEGA_CD_CORE, romFileName, "genesis_plus_gx_system_bram")
        return NetplaySaves.segaCdFiles(romFileName, perGame = option == "per game").mapNotNull { (wire, name) ->
            val src = File(savesDir, name).takeIf { it.isFile } ?: return@mapNotNull null
            src.copyTo(File(stage, wire), overwrite = true)
            wire
        }
    }

    override suspend fun gameCheck(tag: String, core: String, romFileName: String, content: ContentRef, folder: ContentRef): GameCheck = withContext(Dispatchers.IO) {
        val refs = AndroidRefs(context.contentResolver)
        fun <T> ContentRef.read(block: (FileChannel) -> T): T? = runCatching {
            refs.openFd(this, "r")?.use { fd -> FileInputStream(fd.fileDescriptor).channel.use(block) }
        }.onFailure { NxLog.w(TAG, "game check read failed", it) }.getOrNull()

        val rom = content.read { GameFileCheck.rom(core, romFileName, it) }
        val bios = content.read { game ->
            if (!GameFileCheck.needsBios(core, romFileName, game)) return@read null
            // The launch's own import: the BIOS a game here would open, so both sides compare what they will run.
            val systemDir = SystemFiles.ensure(context)
            BiosImport.sync(context, AndroidHomeLocator(context).current(), BiosFolders.forTag(tag), systemDir, GameFileCheck.biosNames(core))
            val beside = if (core == "fbneo") ImportTree.of(context.contentResolver, folder).child(folder, GameFileCheck.NEOGEO)?.ref else null
            GameFileCheck.bios(core, systemDir, beside?.read(GameFileCheck::crcSum))
        }
        GameCheck(rom, bios)
    }

    private fun md5Hex(f: File): String {
        val md = MessageDigest.getInstance("MD5")
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    override suspend fun dcBios(): String = withContext(Dispatchers.IO) {
        val systemDir = SystemFiles.ensure(context)
        // The launch's own import: the BIOS a Dreamcast game here would boot, so both sides compare what they will run.
        BiosImport.sync(context, AndroidHomeLocator(context).current(), BiosFolders.forTag("DC"), File(systemDir, DcNetplaySaves.BIOS_SUBDIR), listOf(DcNetplaySaves.BIOS_FILE))
        val bios = File(systemDir, "${DcNetplaySaves.BIOS_SUBDIR}/${DcNetplaySaves.BIOS_FILE}")
        DcNetplaySaves.fingerprint(runCatching { if (bios.isFile) md5Hex(bios) else null }.getOrNull())
    }

    override suspend fun gbaLinkMode(romFileName: String, content: ContentRef): String {
        // The runner unpacks an archive; the probe reads only a bare ROM, so an archived game has no link mode.
        if (Names.isArchive(romFileName)) return GbaWifiLink.NONE
        // A SAF document reads through its descriptor's /proc path, which the native probe opens like a file.
        return withContext(Dispatchers.IO) {
            runCatching {
                AndroidRefs(context.contentResolver).openFd(content, "r")?.use { LibretroNetplay.gbaLinkMode("/proc/self/fd/${it.fd}") }
            }.onFailure { NxLog.w(TAG, "GBA link mode probe failed", it) }.getOrNull() ?: GbaWifiLink.NONE
        }
    }

    override suspend fun segaPadSetting(tag: String, coreId: String, romFileName: String, content: ContentRef): String {
        // An unreadable config is Auto, still settled: picodrive must never hand the handshake an unsettled Auto.
        val setting = setting(tag, coreId, romFileName, PadOptions.SEGA_PAD)
        return settledSegaPad(setting?.takeIf { it in SegaPadType.SETTINGS } ?: SegaPadType.AUTO, coreId, romFileName, content)
    }

    /** The game's own value of [key], else the console's, else [coreId]'s default here; null when there is none or it can't be read. */
    private suspend fun setting(tag: String, coreId: String, romFileName: String, key: String): String? = try {
        val (console, game) = AndroidEmulatorConfigStore(sdRoot).read(tag, coreId, romFileName)
        CoreConfig.resolve(CoreRegistry.forId(coreId)?.defaultOptions.orEmpty(), console, game).values[key]
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        NxLog.w(TAG, "netplay: reading $key failed", e)
        CoreRegistry.forId(coreId)?.defaultOptions?.get(key)
    }

    /** [setting] as [segaPadSetting] hands it to the handshake: picodrive's Auto settled from [content]'s header. */
    suspend fun settledSegaPad(setting: String, coreId: String, romFileName: String, content: ContentRef): String {
        if (setting != SegaPadType.AUTO || coreId != SegaPadType.PICODRIVE) return setting
        val head = withContext(Dispatchers.IO) {
            runCatching {
                when {
                    Names.isArchive(romFileName) -> Archives.head(context, content, romFileName,
                        CoreRegistry.forId(coreId)?.extensions.orEmpty(), SegaHeader.READ_LENGTH)
                    SegaHeader.readable(romFileName) -> AndroidRefs(context.contentResolver).openInput(content)?.use { it.readUpTo(SegaHeader.READ_LENGTH) }
                    else -> null
                }
            }.onFailure { NxLog.w(TAG, "Sega header read failed", it) }.getOrNull()
        }
        // picodrive's own Auto (SegaPadType.picodrivePorts): no header is the 6-button pad.
        return if (SegaPadType.resolve(setting, head?.let(SegaHeader::padType)) == SegaPad.THREE) SegaPadType.THREE else SegaPadType.SIX
    }

    override fun clientSink(romFileName: String): SaveSink = NetplaySessionDir.sink(context.filesDir, romFileName, Rsync.find(context))

    override fun keepScreenOn(on: Boolean) = screenOn(on)

    override val cableLinkAvailable: Boolean get() = true

    override suspend fun cableLinkOffer(
        tag: String, romFileName: String, content: ContentRef, findLibraryRom: suspend (hash: String, sizeBytes: Long) -> String?,
    ): CableLinkOffer = AndroidCableLink.offer(context, sdRoot(), tag, romFileName, content, findLibraryRom)

    /** Runs blocking [block] (on the caller's IO thread) and closes [resource] if the coroutine is cancelled meanwhile. */
    private suspend fun <T> blockingClosedOnCancel(resource: Closeable, block: () -> T): T =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { runCatching { resource.close() } }
            val result = runCatching(block)
            result.fold(
                onSuccess = { value -> cont.resume(value) { _, v, _ -> (v as? Closeable)?.let { c -> runCatching { c.close() } } } },
                onFailure = { cont.resumeWithException(it) },
            )
        }

    companion object {
        private const val TAG = "NxNetplay"
        private const val ADVERT_INTERVAL_MS = 1000L
        private const val BROWSE_POLL_MS = 1000
        private const val CONNECT_TIMEOUT_MS = 5000
        private const val KEY_LINK = "link"
        /** accept()'s error when the control port cannot be bound (another listener holds it). */
        const val PORT_BUSY = "busy"
    }
}
