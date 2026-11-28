package com.nxredux.mobile.runner

import android.content.Context
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import com.nxredux.mobile.netplay.WifiNetworks
import com.nxredux.mobile.nexlocal.LocalOnline
import com.nxredux.mobile.nexlocal.Log
import com.swordfish.libretrodroid.NxLog
import java.io.File
import kotlin.random.Random

/**
 * Wii U local online for one game session ([LocalOnline]): the devices on the Wi-Fi play on whichever of them serves,
 * found with no setup. Cemu reaches it through `nx_local_online.txt` in its folder, written before the game starts and
 * again whenever another device takes over (patches/cemu/0007 reads it again when it changed). Without Wi-Fi the file
 * is removed: the game's online mode then finds no server, as with no internet.
 */
internal class WiiuLocalOnline private constructor(private val online: LocalOnline, private val lock: WifiManager.MulticastLock?) {
    fun stop() {
        runCatching { online.stop() }
        lock?.let { runCatching { if (it.isHeld) it.release() } }
    }

    companion object {
        const val CONFIG = "nx_local_online.txt"
        private const val ID_FILE = "wiiu-online-id"
        private const val TAG = "WiiuOnline"

        /** Starts it for a game whose Cemu folder is [cemuDir]; blocks for the election (about 2–3 s). Background thread. */
        fun start(context: Context, cemuDir: File): WiiuLocalOnline? {
            val config = File(cemuDir, CONFIG)
            val cm = context.getSystemService(ConnectivityManager::class.java)
            val link = WifiNetworks.address(cm)
            val self = link?.address?.hostAddress
            val broadcast = WifiNetworks.broadcast(link)
            if (self == null || broadcast == null) {
                config.delete()
                NxLog.i(TAG, "no Wi-Fi: local online off")
                return null
            }
            val pid = playerId(context)
            val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
            val lock = runCatching { wifi?.createMulticastLock("nx-wiiu-online")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()
            val log = Log(verbose = false) { level, tag, msg ->
                when (level) {
                    "E" -> NxLog.e(TAG, "$tag: $msg")
                    "W" -> NxLog.w(TAG, "$tag: $msg")
                    else -> NxLog.i(TAG, "$tag: $msg")
                }
            }
            return runCatching {
                val online = LocalOnline(self, broadcast, pid.toLong(), log, onHost = { write(config, it, pid) })
                online.start()
                WiiuLocalOnline(online, lock)
            }.onFailure {
                NxLog.w(TAG, "local online did not start", it)
                lock?.let { l -> runCatching { l.release() } }
                config.delete()
            }.getOrNull()
        }

        private fun write(config: File, host: String, pid: Int) {
            runCatching {
                config.parentFile?.mkdirs()
                config.writeAtomically("host=$host\nport=60000\npid=$pid\n".encodeToByteArray())
            }.onFailure { NxLog.w(TAG, "writing $CONFIG failed", it) }
        }

        /** This install's player id: the principal id the server knows it by, and its id in the election. */
        private fun playerId(context: Context): Int {
            val file = File(context.filesDir, ID_FILE)
            file.takeIf { it.isFile }?.readText()?.trim()?.toIntOrNull()?.let { return it }
            val id = Random.nextInt(1000, Int.MAX_VALUE)
            runCatching { file.writeText(id.toString()) }
            return id
        }
    }
}
