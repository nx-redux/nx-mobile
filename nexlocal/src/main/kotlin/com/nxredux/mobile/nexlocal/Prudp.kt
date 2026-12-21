package com.nxredux.mobile.nexlocal

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.security.SecureRandom

object PrudpType { const val SYN = 0; const val CONNECT = 1; const val DATA = 2; const val DISCONNECT = 3; const val PING = 4 }

object PrudpFlag { const val ACK = 0x1; const val RELIABLE = 0x2; const val NEED_ACK = 0x4; const val HAS_SIZE = 0x8; const val MULTI_ACK = 0x200 }

/** A PRUDP V1 packet (all Wii U games). */
class PrudpPacket(
    val source: Int,
    val dest: Int,
    val type: Int,
    val flags: Int,
    val sessionId: Int,
    val seq: Int,
    val payload: ByteArray = ByteArray(0),
    val substream: Int = 0,
    val supportedFunctions: Int? = null,
    val connectionSignature: ByteArray? = null,
    val fragmentId: Int? = null,
    val unreliableSeq: Int? = null,
    val maxSubstream: Int? = null,
) {
    fun has(flag: Int) = flags and flag != 0

    fun encodeOptions(): ByteArray = NexWriter().apply {
        supportedFunctions?.let { u8(0); u8(4); u32(it) }
        connectionSignature?.let { u8(1); u8(16); bytes(it) }
        fragmentId?.let { u8(2); u8(1); u8(it) }
        unreliableSeq?.let { u8(3); u8(2); u16(it) }
        maxSubstream?.let { u8(4); u8(1); u8(it) }
    }.toByteArray()

    /** Bytes 0x0..0xC after the magic; the signature covers 0x4..0xC. */
    fun encodeHeader(optionsSize: Int): ByteArray = NexWriter()
        .u8(1).u8(optionsSize).u16(payload.size).u8(source).u8(dest).u16((flags shl 4) or type)
        .u8(sessionId).u8(substream).u16(seq).toByteArray()

    override fun toString(): String {
        val t = listOf("SYN", "CONNECT", "DATA", "DISCONNECT", "PING").getOrElse(type) { "T$type" }
        val f = buildList {
            if (has(PrudpFlag.ACK)) add("ACK"); if (has(PrudpFlag.RELIABLE)) add("REL"); if (has(PrudpFlag.NEED_ACK)) add("NEED_ACK")
            if (has(PrudpFlag.MULTI_ACK)) add("MULTI_ACK")
        }.joinToString("|")
        return "$t[$f] seq=$seq frag=${fragmentId ?: "-"} len=${payload.size}"
    }

    companion object {
        /** Every packet in one datagram (V1 lets several share it). */
        fun decodeAll(data: ByteArray, length: Int): List<PrudpPacket> {
            val out = ArrayList<PrudpPacket>()
            val r = NexReader(data, 0, length)
            while (r.remaining >= 30) {
                if (r.u8() != 0xEA || r.u8() != 0xD0) throw NexDecodeException("bad PRUDP magic")
                if (r.u8() != 1) throw NexDecodeException("not PRUDP V1")
                val optLen = r.u8()
                val payloadLen = r.u16()
                val src = r.u8(); val dst = r.u8()
                val tf = r.u16()
                val session = r.u8(); val substream = r.u8(); val seq = r.u16()
                r.bytes(16)
                val opts = NexReader(r.bytes(optLen))
                var supported: Int? = null; var sig: ByteArray? = null; var frag: Int? = null; var unrel: Int? = null; var maxSub: Int? = null
                while (opts.remaining >= 2) {
                    val id = opts.u8(); val size = opts.u8()
                    val v = NexReader(opts.bytes(size))
                    when (id) {
                        0 -> supported = v.u32(); 1 -> sig = v.rest(); 2 -> frag = v.u8(); 3 -> unrel = v.u16(); 4 -> maxSub = v.u8()
                    }
                }
                out += PrudpPacket(src, dst, tf and 0xF, tf ushr 4, session, seq, r.bytes(payloadLen), substream, supported, sig, frag, unrel, maxSub)
            }
            return out
        }
    }
}

/** One client's connection to a [PrudpServer]. */
class PrudpConnection(val address: InetSocketAddress, val clientPort: Int, val serverSignature: ByteArray) {
    var sessionKey = ByteArray(0)
    var clientSignature = ByteArray(0)
    var clientSessionId = 0
    val serverSessionId = SecureRandom().nextInt(255) + 1
    var supportedFunctions = 0
    var connected = false
    var pid = 0
    var cid = 0
    var lastHeard = System.currentTimeMillis()
    internal var connectResponse = ByteArray(0)

    internal var rc4In: Rc4? = null
    internal var rc4Out: Rc4? = null
    internal var expectedSeq = 1
    internal val early = HashMap<Int, PrudpPacket>()
    internal val earlyV0 = HashMap<Int, Pair<Int, ByteArray>>()
    internal val fragments = java.io.ByteArrayOutputStream()
    internal var nextSeq = 1
    internal val unacked = LinkedHashMap<Int, Outgoing>()
    internal var pingSeq = 1

    internal class Outgoing(val bytes: ByteArray, var sentAt: Long, var tries: Int = 1)

    val ip: String get() = address.address.hostAddress
    val port: Int get() = address.port
    override fun toString() = "$ip:$port" + if (pid != 0) " pid=$pid" else ""
}

/**
 * A PRUDP V1 server on one UDP port. [onConnect] checks a CONNECT payload and returns its ACK payload (null refuses);
 * [onMessage] gets every reassembled, decrypted DATA message; [onDisconnect] a dropped connection.
 * Everything runs under [lock], shared with the other servers of the same game server.
 */
class PrudpServer(
    val name: String,
    val port: Int,
    accessKey: String,
    private val defaultKey: ByteArray?,
    val lock: Any,
    private val log: Log,
    private val onConnect: (PrudpConnection, ByteArray) -> ByteArray?,
    private val onMessage: (PrudpConnection, ByteArray) -> Unit,
    private val onDisconnect: (PrudpConnection) -> Unit,
) {
    private val keyBytes = accessKey.toByteArray(Charsets.US_ASCII)
    private val signatureKey = md5(keyBytes)
    private val signatureBase = NexWriter().u32(keyBytes.sumOf { it.toInt() and 0xFF }).toByteArray()
    private val socket = DatagramSocket(port)
    private val connections = HashMap<Pair<InetSocketAddress, Int>, PrudpConnection>()
    @Volatile private var running = true

    private val serverPort = 0xA1 // stream type RVSecure, port 1

    fun start() {
        Thread({ receiveLoop() }, "nex-$name-rx").apply { isDaemon = true }.start()
        Thread({ timerLoop() }, "nex-$name-timer").apply { isDaemon = true }.start()
        log.i(name, "listening on UDP $port")
    }

    fun stop() { running = false; socket.close() }

    private fun receiveLoop() {
        val buf = ByteArray(2048)
        while (running) {
            val dp = DatagramPacket(buf, buf.size)
            try { socket.receive(dp) } catch (e: Exception) { if (running) log.e(name, "receive: $e"); continue }
            val from = InetSocketAddress(dp.address, dp.port)
            val packets = try { PrudpPacket.decodeAll(dp.data, dp.length) } catch (e: Throwable) {
                log.w(name, "undecodable datagram from $from (${dp.length} bytes): $e"); continue
            }
            synchronized(lock) {
                for (p in packets) try { handle(from, p) } catch (e: Throwable) { log.e(name, "handling $p from $from: $e\n${e.stackTraceToString()}") }
            }
        }
    }

    private fun timerLoop() {
        while (running) {
            Thread.sleep(250)
            synchronized(lock) {
                val now = System.currentTimeMillis()
                for (c in connections.values.toList()) {
                    if (now - c.lastHeard > 60_000) { log.i(name, "$c timed out"); drop(c); continue }
                    for ((seq, o) in c.unacked) {
                        if (now - o.sentAt < 1000) continue
                        if (o.tries >= 20) { log.w(name, "$c: seq $seq never acknowledged"); drop(c); break }
                        o.tries++; o.sentAt = now
                        raw(c.address, o.bytes)
                    }
                }
            }
        }
    }

    private fun handle(from: InetSocketAddress, p: PrudpPacket) {
        val key = from to p.source
        if (p.type == PrudpType.SYN && !p.has(PrudpFlag.ACK)) {
            val sig = hmacMd5(signatureKey, from.address.address, NexWriter().u16(from.port).toByteArray())
            connections[key]?.let(::drop)   // a client back on the same port: its old connection's player must log out
            val c = PrudpConnection(from, p.source, sig)
            connections[key] = c
            c.supportedFunctions = p.supportedFunctions ?: 0
            log.d(name, "$c SYN functions=%x".format(c.supportedFunctions))
            send(c, PrudpPacket(serverPort, p.source, PrudpType.SYN, PrudpFlag.ACK or PrudpFlag.HAS_SIZE, 0, p.seq,
                supportedFunctions = c.supportedFunctions, connectionSignature = sig, maxSubstream = 0))
            return
        }
        val c = connections[key] ?: run { log.d(name, "packet from unknown $from: $p"); return }
        c.lastHeard = System.currentTimeMillis()
        when (p.type) {
            PrudpType.CONNECT -> if (!p.has(PrudpFlag.ACK)) connect(c, p)
            PrudpType.DATA -> data(c, p)
            PrudpType.PING -> if (p.has(PrudpFlag.NEED_ACK)) ack(c, p)
            PrudpType.DISCONNECT -> {
                if (!p.has(PrudpFlag.ACK)) repeat(3) { ack(c, p) }
                log.i(name, "$c disconnected")
                drop(c)
            }
        }
    }

    private fun connect(c: PrudpConnection, p: PrudpPacket) {
        c.clientSignature = p.connectionSignature ?: ByteArray(16)
        c.clientSessionId = p.sessionId
        if (!c.connected) c.connectResponse = onConnect(c, p.payload) ?: run {
            log.w(name, "$c: CONNECT refused"); connections.remove(c.address to c.clientPort); return
        }

        val key = if (c.sessionKey.isNotEmpty()) c.sessionKey else defaultKey!!
        // CONNECT is the first packet of the reliable stream, DATA follows it
        if (!c.connected) { c.rc4In = Rc4(key); c.rc4Out = Rc4(key); c.expectedSeq = (p.seq + 1) and 0xFFFF }
        c.connected = true
        log.i(name, "$c connected")
        // The CONNECT ack is signed without the session key (a Wii U client refuses it otherwise); later packets use it.
        send(c, false, PrudpPacket(serverPort, c.clientPort, PrudpType.CONNECT, PrudpFlag.ACK or PrudpFlag.HAS_SIZE, c.serverSessionId, p.seq,
            c.connectResponse, supportedFunctions = c.supportedFunctions, connectionSignature = ByteArray(16),
            unreliableSeq = p.unreliableSeq ?: 0, maxSubstream = 0))
    }

    private fun data(c: PrudpConnection, p: PrudpPacket) {
        if (p.has(PrudpFlag.ACK) || p.has(PrudpFlag.MULTI_ACK)) {
            if (p.has(PrudpFlag.MULTI_ACK)) multiAck(c, p) else c.unacked.remove(p.seq)
            return
        }
        if (p.has(PrudpFlag.NEED_ACK)) ack(c, p)
        if (!p.has(PrudpFlag.RELIABLE)) { log.d(name, "$c unreliable DATA ignored"); return }
        if (seqBefore(p.seq, c.expectedSeq)) return // a resend of one already taken
        c.early[p.seq] = p
        while (true) {
            val next = c.early.remove(c.expectedSeq) ?: break
            c.expectedSeq = (c.expectedSeq + 1) and 0xFFFF
            c.fragments.write(c.rc4In!!.crypt(next.payload))
            if (c.fragments.size() > MAX_MESSAGE) { c.fragments.reset(); throw IllegalStateException("message over $MAX_MESSAGE bytes") }
            if ((next.fragmentId ?: 0) == 0) {
                val message = c.fragments.toByteArray()
                c.fragments.reset()
                onMessage(c, message)
            }
        }
    }

    private fun multiAck(c: PrudpConnection, p: PrudpPacket) {
        val r = NexReader(p.payload)
        if ((c.supportedFunctions and 0xFF) >= 2) {
            r.u8()
            val extra = r.u8()
            val upTo = r.u16()
            c.unacked.keys.removeAll { !seqBefore(upTo, it) }
            repeat(extra) { c.unacked.remove(r.u16()) }
        } else {
            c.unacked.keys.removeAll { !seqBefore(p.seq, it) }
            while (r.remaining >= 2) c.unacked.remove(r.u16())
        }
    }

    private fun ack(c: PrudpConnection, p: PrudpPacket) {
        send(c, PrudpPacket(serverPort, c.clientPort, p.type, PrudpFlag.ACK or PrudpFlag.HAS_SIZE, c.serverSessionId, p.seq,
            substream = p.substream, fragmentId = if (p.type == PrudpType.DATA) p.fragmentId ?: 0 else null))
    }

    /** Sends one RMC message reliably, in fragments of at most 1300 bytes. */
    fun sendData(c: PrudpConnection, message: ByteArray) {
        if (!c.connected) return
        val chunks = if (message.isEmpty()) listOf(message) else message.toList().chunked(1300).map { it.toByteArray() }
        chunks.forEachIndexed { i, chunk ->
            val frag = if (i == chunks.lastIndex) 0 else i + 1
            val seq = c.nextSeq
            c.nextSeq = (c.nextSeq + 1) and 0xFFFF
            val p = PrudpPacket(serverPort, c.clientPort, PrudpType.DATA,
                PrudpFlag.RELIABLE or PrudpFlag.NEED_ACK or PrudpFlag.HAS_SIZE, c.serverSessionId, seq,
                c.rc4Out!!.crypt(chunk), fragmentId = frag)
            val bytes = encode(c, p)
            c.unacked[seq] = PrudpConnection.Outgoing(bytes, System.currentTimeMillis())
            raw(c.address, bytes)
        }
    }

    private fun send(c: PrudpConnection, p: PrudpPacket) = raw(c.address, encode(c, p))
    private fun send(c: PrudpConnection, withKey: Boolean, p: PrudpPacket) = raw(c.address, encode(c, p, withKey))

    private fun encode(c: PrudpConnection, p: PrudpPacket, withKey: Boolean = true): ByteArray {
        val options = p.encodeOptions()
        val header = p.encodeHeader(options.size)
        val key = if (withKey) c.sessionKey else ByteArray(0)
        val signature = hmacMd5(signatureKey, header.copyOfRange(4, 12), key, signatureBase, c.clientSignature, options, p.payload)
        return byteArrayOf(0xEA.toByte(), 0xD0.toByte()) + header + signature + options + p.payload
    }

    private fun raw(to: InetSocketAddress, bytes: ByteArray) {
        try { socket.send(DatagramPacket(bytes, bytes.size, to)) } catch (e: Exception) { log.e(name, "send to $to: $e") }
    }

    private fun drop(c: PrudpConnection) {
        if (connections.remove(c.address to c.clientPort) != null) onDisconnect(c)
    }

    fun connections(): Collection<PrudpConnection> = connections.values
}

/** [a] comes before [b] in the 16-bit sequence ids, which wrap. */
private fun seqBefore(a: Int, b: Int) = ((a - b) and 0xFFFF) >= 0x8000

/** The largest RMC message a client may send in fragments: a game's are a few kilobytes; more is a broken or hostile peer. */
internal const val MAX_MESSAGE = 256 * 1024
