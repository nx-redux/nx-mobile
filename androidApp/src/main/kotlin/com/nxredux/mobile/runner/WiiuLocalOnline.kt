package com.nxredux.mobile.runner

import android.content.Context
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import com.nxredux.mobile.lowLatencyWifiLock
import com.nxredux.mobile.nexlocal.GameServerConfig
import com.nxredux.mobile.netplay.OwnNetworks
import com.nxredux.mobile.netplay.WifiNetworks
import com.nxredux.mobile.nexlocal.LocalOnline
import com.nxredux.mobile.nexlocal.Log
import com.swordfish.libretrodroid.NxLog
import java.io.File
import kotlin.random.Random

/**
 * Wii U Local Online for one game session ([com.nxredux.mobile.options.WiiuOptions.LOCAL_ONLINE]): the devices on the
 * Wi-Fi play on whichever of them serves, found with no setup. Nothing runs until the game goes online: Cemu reads
 * `nx_local_online.txt` (written here without a host at launch) and, when the game first needs its server, leaves
 * `nx_local_online.want`; only then is a server looked for, or started ([LocalOnline]), and its address written in, again
 * whenever another device takes over (patches/cemu/0007 reads the file again when it changed). A server nobody uses for
 * two minutes stops, and the next request looks again.
 */
internal class WiiuLocalOnline private constructor(private val context: Context, cemuDir: File) {
    private val config = File(cemuDir, CONFIG)
    private val want = File(cemuDir, WANT)
    private val pid = playerId(context)
    @Volatile private var running = true
    @Volatile private var online: LocalOnline? = null
    private var lock: WifiManager.MulticastLock? = null
    /** The radio kept out of power save while online: it would drop the announcements and delay the game's packets. */
    private var wifiLock: WifiManager.WifiLock? = null
    private val log = Log(verbose = false) { level, tag, msg ->
        when (level) {
            "E" -> NxLog.e(TAG, "$tag: $msg")
            "W" -> NxLog.w(TAG, "$tag: $msg")
            else -> NxLog.i(TAG, "$tag: $msg")
        }
    }
    private val watcher = Thread({ watch() }, "wiiu-online-watch").apply { isDaemon = true }

    private fun watch() {
        while (running) {
            if (want.exists()) {
                val text = runCatching { want.readSmallText() }.getOrDefault("")?.trim()   // null: too large to be a title
                // Cemu renames it into place written, but a half-written one waits for the next look
                if (text != null && text.isEmpty()) { try { Thread.sleep(POLL_MS) } catch (_: InterruptedException) { return }; continue }
                val title = text?.toULongOrNull(16)?.toLong()
                want.delete()
                when {
                    online != null -> {}
                    title == null || !GameServerConfig.supports(title) -> {
                        NxLog.i(TAG, "no local server for title ${title?.toULong()?.toString(16)?.padStart(16, '0') ?: "?"}")
                        write(null, noServer = true)
                    }
                    else -> elect(title)
                }
            }
            try { Thread.sleep(POLL_MS) } catch (_: InterruptedException) { return }
        }
    }

    /**
     * The game [title] asked for a server: follow the one serving on the Wi-Fi, or serve its own; "no server" when there is
     * no network or nothing could serve, so the game is told at once. Blocks for the election.
     */
    private fun elect(title: Long) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val link = WifiNetworks.address(cm)
        // a phone running its own hotspot is on no Wi-Fi network: it serves the hotspot's
        val own = if (link == null) OwnNetworks.address(cm) else null
        val self = link?.address?.hostAddress ?: own?.first?.hostAddress
        val broadcast = WifiNetworks.broadcast(link) ?: own?.second
        if (self == null || broadcast == null) {
            NxLog.i(TAG, "the game went online with no Wi-Fi or hotspot: no server")
            return write(null, noServer = true)
        }
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
        lock = runCatching { wifi?.createMulticastLock("nx-wiiu-online")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()
        wifiLock = runCatching { lowLatencyWifiLock(context, "nx-wiiu-online")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()
        val started = runCatching {
            val o = LocalOnline(self, broadcast, pid.toLong(), log, onHost = { write(it) }, onIdle = ::idle, onNoServer = { write(null, noServer = true) },
                server = { host -> LocalOnline.Serving.of(GameServerConfig.forTitle(title, host)!!, log) })
            online = o
            o.start()
        }.onFailure { NxLog.w(TAG, "local online did not start", it) }.getOrNull()
        when {
            !running -> stop()   // the game ended during the election
            started == null -> {
                online?.let { runCatching { it.stop() } }
                online = null
                releaseLock()
                write(null, noServer = true)
            }
        }
    }

    /** The server stopped unused: back to waiting for the game to ask, with no host. */
    private fun idle() {
        releaseLock()
        write(null)
        online = null   // last: a new request may elect once this is null
    }

    fun stop() {
        running = false
        watcher.interrupt()
        online?.let { runCatching { it.stop() } }
        online = null
        releaseLock()
    }

    private fun releaseLock() {
        lock?.let { runCatching { if (it.isHeld) it.release() } }
        lock = null
        wifiLock?.let { runCatching { if (it.isHeld) it.release() } }
        wifiLock = null
    }

    private fun write(host: String?, noServer: Boolean = false) {
        runCatching {
            config.parentFile?.mkdirs()
            val lines = (host?.let { "host=$it\n" } ?: "") + "port=60000\npid=$pid\n" + (if (noServer) "noserver=1\n" else "")
            config.writeAtomically(lines.encodeToByteArray())
        }.onFailure { NxLog.w(TAG, "writing $CONFIG failed", it) }
    }

    companion object {
        const val CONFIG = "nx_local_online.txt"
        private const val WANT = "nx_local_online.want"
        private const val ID_FILE = "wiiu-online-id"
        private const val POLL_MS = 250L
        private const val TAG = "WiiuOnline"

        /**
         * Before a game starts whose Cemu folder is [cemuDir]: with Local Online [on], the file Cemu reads (no host yet) and
         * the watch for its request; off, neither, and Cemu's online mode stays off.
         */
        fun prepare(context: Context, cemuDir: File, on: Boolean): WiiuLocalOnline? {
            File(cemuDir, WANT).delete()
            if (!on) {
                File(cemuDir, CONFIG).delete()
                return null
            }
            return WiiuLocalOnline(context, cemuDir).also { it.write(null); it.watcher.start() }
        }

        /** This install's player id: the principal id the server knows it by, and its id in the election. */
        private fun playerId(context: Context): Int {
            val file = File(context.filesDir, ID_FILE)
            file.takeIf { it.isFile }?.readSmallText()?.trim()?.toIntOrNull()?.let { return it }
            val id = Random.nextInt(1000, Int.MAX_VALUE)
            runCatching { file.writeText(id.toString()) }
            return id
        }
    }
}
