package com.nxredux.mobile.nexlocal

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.nio.ByteBuffer

/**
 * Nintendo's NAT check servers, which the game asks for its external address and NAT type before peer-to-peer play.
 * The console wants two of them (nncs1, nncs2) at two different addresses; with one address here, nncs2 is the same
 * machine on ports shifted by [NNCS2_PORT_OFFSET], which Cemu's local mode presents to the game as another address
 * (NxLocalOnline.h). Each server has its primary port (10025), its secondary port (10125) and a third one to answer
 * "from another port" (10200). Messages are big endian: type, external port, external IP, server IP.
 */
class NatCheck(private val host: String, private val log: Log) {
    private inner class Server(val name: String, offset: Int) {
        val primary = bind(10025 + offset)
        val secondary = bind(10125 + offset)
        val alternate = bind(10200 + offset)
    }

    private val sockets = ArrayList<DatagramSocket>()
    private val nncs1: Server
    private val nncs2: Server
    // nncs1 also gets messages on these that are never answered; the ports only have to be open
    private val sinks: List<DatagramSocket>
    private val serverIp = InetAddress.getByName(host).address

    init {
        // A port that is taken must not leave the ones bound before it held: the next try would fail on those.
        try {
            nncs1 = Server("nncs1", 0)
            nncs2 = Server("nncs2", NNCS2_PORT_OFFSET)
            sinks = listOf(bind(33334), bind(33335))
        } catch (e: Exception) {
            sockets.forEach { it.close() }
            throw e
        }
    }

    private fun bind(port: Int) = DatagramSocket(port).also { sockets += it }
    @Volatile private var running = true

    fun start() {
        for (server in listOf(nncs1, nncs2)) for (socket in listOf(server.primary, server.secondary)) {
            Thread({ loop(server, socket) }, "nncs-${socket.localPort}").apply { isDaemon = true }.start()
        }
        for (socket in sinks) Thread({ sink(socket) }, "nncs-${socket.localPort}").apply { isDaemon = true }.start()
        log.i("nncs", "nncs1 on UDP 10025/10125, nncs2 on ${10025 + NNCS2_PORT_OFFSET}/${10125 + NNCS2_PORT_OFFSET}, sinks 33334/33335")
    }

    fun stop() {
        running = false
        sockets.forEach { it.close() }
    }

    private fun loop(server: Server, socket: DatagramSocket) {
        val buf = ByteArray(64)
        while (running) {
            val dp = DatagramPacket(buf, buf.size)
            try { socket.receive(dp) } catch (e: Exception) { continue }
            if (dp.length < 16 || dp.address !is Inet4Address) continue   // the reply has room for an IPv4 address only
            val type = ByteBuffer.wrap(dp.data, 0, 4).int
            val other = if (server === nncs1) nncs2 else nncs1
            // "Answer from another port" (3, 102) goes unanswered: every console then sees port-dependent filtering
            // (natf=2). When the reply did arrive, a host measured open filtering and the consoles' NAT traversal
            // failed (both kept probing, neither answered); with natf=2 on the host it went through every time.
            if (type == 3 || type == 102) { log.d("nncs", "${server.name}: type $type left unanswered"); continue }
            val from = when (type) {
                1, 4, 5, 101, 103 -> socket // from the address and port it was sent to
                2 -> other.alternate // another address and port
                else -> { log.w("nncs", "${server.name}: unknown type $type"); continue }
            }
            log.d("nncs", "${server.name}:${socket.localPort} type $type from ${dp.address.hostAddress}:${dp.port}, answered from :${from.localPort}")
            try {
                val reply = ByteBuffer.allocate(16).putInt(type).putInt(dp.port).put(dp.address.address).put(serverIp).array()
                from.send(DatagramPacket(reply, reply.size, dp.address, dp.port))
            } catch (e: Exception) {
                log.e("nncs", "$e")
            }
        }
    }

    private fun sink(socket: DatagramSocket) {
        val buf = ByteArray(256)
        while (running) {
            val dp = DatagramPacket(buf, buf.size)
            try { socket.receive(dp) } catch (e: Exception) { continue }
            log.d("nncs", "sink :${socket.localPort} ${dp.length} bytes from ${dp.address.hostAddress}:${dp.port}")
        }
    }

    companion object {
        /** Cemu's NxLocalOnline::kNncs2PortOffset. */
        const val NNCS2_PORT_OFFSET = 10000
    }
}
