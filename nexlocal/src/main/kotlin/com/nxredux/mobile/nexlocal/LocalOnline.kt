package com.nxredux.mobile.nexlocal

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import kotlin.random.Random

/**
 * A device serving the local network, as it announces itself: its address, for how long it has served (a duration, as
 * the devices' clocks differ), how many play on it, its id.
 */
data class HostAnnounce(val address: String, val servingMs: Long, val players: Int, val id: Long) {
    fun encode(): ByteArray = "$MAGIC $address $servingMs $players $id".toByteArray()

    companion object {
        const val MAGIC = "NXWIIU1"

        fun decode(data: ByteArray, length: Int = data.size): HostAnnounce? {
            val parts = String(data, 0, length).split(' ')
            if (parts.size != 5 || parts[0] != MAGIC) return null
            return HostAnnounce(parts[1], parts[2].toLongOrNull() ?: return null, parts[3].toIntOrNull() ?: return null,
                parts[4].toLongOrNull() ?: return null)
        }
    }
}

/**
 * Which of two serving devices the others play on: the one more players are logged in to (moving them would cut them
 * off), then the one serving longest, then the higher id. Every device applies the same rule, so all pick the same one.
 */
object HostElection {
    fun better(a: HostAnnounce, b: HostAnnounce): Boolean = when {
        a.players != b.players -> a.players > b.players
        // a second's difference is within an announcement's age: closer than that, the id decides
        kotlin.math.abs(a.servingMs - b.servingMs) > LocalOnline.ANNOUNCE_MS -> a.servingMs > b.servingMs
        else -> a.id > b.id
    }

    fun best(heard: Collection<HostAnnounce>): HostAnnounce? = heard.reduceOrNull { x, y -> if (better(x, y)) x else y }
}

/**
 * Local online for one game session, with no setup: the devices on the Wi-Fi play on whichever of them serves. [start]
 * listens for a serving device for [listenMs] (plus a random part, so two devices starting together rarely both serve);
 * hearing one, it follows it, else it serves itself, announcing on [broadcast]. While running it keeps watching: a
 * serving device that hears a better one ([HostElection]) stops and follows it, and a follower whose server is gone
 * looks again. [onHost] gets the address the game is to reach (also on every change); the server is [server]'s. A server
 * nobody has been logged in to for [idleMs] (its own device's game left online too) stops, and [onIdle] is told.
 */
class LocalOnline(
    private val self: String,
    private val broadcast: InetAddress,
    private val id: Long,
    private val log: Log,
    private val onHost: (String) -> Unit,
    private val server: (String) -> Serving = { Serving.marioKart8(it, log) },
    private val port: Int = PORT,
    /** Where announcements go: [port] on the broadcast address, another port only in tests (two on one machine). */
    private val announcePort: Int = port,
    private val listenMs: Long = 2000,
    /** Up to this much more listening, at random: two devices starting together rarely both serve. */
    private val listenJitterMs: Long = 1000,
    private val idleMs: Long = 2 * 60_000L,
    private val onIdle: () -> Unit = {},
    /** Serving failed (a port taken) with no other device serving: the game has no server until a retry works. */
    private val onNoServer: () -> Unit = {},
    /** A steady clock: a wall-clock change (network time) must not end a server's idle time or skew the election. */
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    /** A running server: [players] for the announcement, [stop] when another device takes over. */
    interface Serving {
        fun players(): Int
        fun stop()

        companion object {
            fun marioKart8(host: String, log: Log): Serving = of(GameServerConfig.marioKart8(host), log)

            /** A game's server ([config]), the NAT check and the friends server, all at the config's host. */
            fun of(config: GameServerConfig, log: Log): Serving {
                val host = config.host
                val game = GameServer(config, log)
                val nat = runCatching { NatCheck(host, log) }.onFailure { game.stop() }.getOrThrow()
                val friends = runCatching { FriendsServer(host, log) }.onFailure { game.stop(); nat.stop() }.getOrThrow()
                game.start(); nat.start(); friends.start()
                return object : Serving {
                    // logged in to either: a game in the friends server only still uses this one
                    override fun players() = game.players() + friends.players()
                    override fun stop() { game.stop(); nat.stop(); friends.stop() }
                }
            }
        }
    }

    private val socket = DatagramSocket(null).also {
        it.reuseAddress = true
        it.broadcast = true
        it.soTimeout = 250
        it.bind(InetSocketAddress(port))
    }
    private val heard = HashMap<String, Pair<HostAnnounce, Long>>()
    // Both are set on start()'s thread and read by a stop() from another.
    @Volatile private var serving: Serving? = null
    private var startedAt = 0L
    private var lastBusy = 0L
    /** When serving last failed (a port taken): tried again only after [RETRY_MS]. */
    private var serveFailedAt = Long.MIN_VALUE / 2
    @Volatile private var running = true
    @Volatile var host: String? = null
        private set
    @Volatile private var thread: Thread? = null

    /**
     * Listens, then follows the best serving device or serves; the address the game is to reach, or null when this
     * device could not serve and none other does (or [stop] came meanwhile). Blocking.
     */
    fun start(): String? {
        val until = now() + listenMs + (if (listenJitterMs > 0) Random.nextLong(listenJitterMs) else 0)
        while (running && now() < until) receive()
        if (!running) return null
        val found = alive()
        if (found != null) follow(found.address) else serve()
        thread = Thread({ loop() }, "nexlocal-election").apply { isDaemon = true; start() }
        return host
    }

    fun stop() {
        running = false
        socket.close()   // ends a receive in progress
        thread?.join(1000)
        serving?.stop()
        serving = null
    }

    private fun loop() {
        var lastAnnounce = 0L
        while (running) {
            receive()
            val t = now()
            val mine = serving?.let { HostAnnounce(self, t - startedAt, it.players(), id) }
            if (mine != null && mine.players > 0) lastBusy = t
            if (mine != null && t - lastBusy > idleMs) {
                log.i("online", "nobody logged in for ${idleMs / 1000} s: the server stops")
                serving?.stop(); serving = null
                running = false
                socket.close()
                onIdle()
                return
            }
            if (mine != null && t - lastAnnounce >= ANNOUNCE_MS) {
                lastAnnounce = t
                val bytes = mine.encode()
                runCatching { socket.send(DatagramPacket(bytes, bytes.size, broadcast, announcePort)) }
                    .onFailure { log.w("online", "announcing failed: ${it.message}") }
            }
            val best = alive()
            when {
                mine != null && best != null && HostElection.better(best, mine) -> {
                    log.i("online", "${best.address} serves too, with ${best.players} players: following it")
                    serving?.stop(); serving = null
                    follow(best.address)
                }
                mine == null && best == null && t - serveFailedAt >= RETRY_MS -> {
                    if (host != null) log.i("online", "$host stopped serving: serving here")
                    serve()
                }
                mine == null && best != null && best.address != host -> follow(best.address)
            }
        }
    }

    /** The best device heard serving lately, this one left out, its serving time brought up to now. */
    private fun alive(): HostAnnounce? {
        val t = now()
        heard.values.removeAll { t - it.second > LOST_MS }
        return HostElection.best(heard.values.map { (a, seen) -> a.copy(servingMs = a.servingMs + (t - seen)) })
    }

    private fun receive() {
        val buf = ByteArray(256)
        val p = DatagramPacket(buf, buf.size)
        try {
            socket.receive(p)
        } catch (_: SocketTimeoutException) {
            return
        } catch (e: Exception) {
            if (running) log.w("online", "listening failed: ${e.message}")
            if (running) Thread.sleep(250)   // a socket that keeps failing must not spin
            return
        }
        val a = HostAnnounce.decode(p.data, p.length) ?: return
        if (a.address == self || a.id == id) return
        heard[a.address] = a to now()
    }

    private fun follow(address: String) {
        log.i("online", "playing on $address")
        host = address
        onHost(address)
    }

    private fun serve() {
        if (!running) return
        startedAt = now()
        lastBusy = startedAt
        serving = runCatching { server(self) }.onFailure { log.e("online", "the server did not start: ${it.message}") }.getOrNull()
        if (serving == null) {
            serveFailedAt = startedAt
            if (host != null) { host = null; onNoServer() }
            return
        }
        if (!running) { serving?.stop(); serving = null; return }   // a stop came while it started
        log.i("online", "serving at $self")
        host = self
        onHost(self)
    }

    companion object {
        const val PORT = 60098
        const val ANNOUNCE_MS = 1000L
        /** Silence after which a serving device counts as gone: announcements get lost on a busy or power-saving Wi-Fi. */
        const val LOST_MS = 10_000L
        const val RETRY_MS = 5_000L
    }
}
