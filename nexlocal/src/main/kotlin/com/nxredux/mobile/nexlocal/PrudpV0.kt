package com.nxredux.mobile.nexlocal

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.security.SecureRandom

/**
 * PRUDP V0, which the Wii U friends server speaks (and Cemu's own friends client with it). Little endian:
 * src, dst, type and flags (u16), session id, a 4-byte signature, sequence id (u16); then per type a SYN's connection
 * signature, a CONNECT's payload, a DATA's fragment id (and a u16 size with FLAG_HAS_SIZE) and payload; a one-byte
 * checksum ends the packet. DATA payloads run through one RC4 stream each way ("CD&ML" on the authentication server,
 * the 16-byte Kerberos session key on the secure server).
 */
class PrudpV0Server(
    val name: String,
    val port: Int,
    accessKey: String,
    private val defaultKey: ByteArray?,
    val lock: Any,
    private val log: Log,
    /** A secure CONNECT's payload after the client's connection signature: sets the session key; false refuses. */
    private val onConnect: (PrudpConnection, ByteArray) -> Boolean,
    private val onMessage: (PrudpConnection, ByteArray) -> Unit,
    private val onDisconnect: (PrudpConnection) -> Unit,
) {
    private val keyBytes = accessKey.toByteArray(Charsets.US_ASCII)
    private val checksumBase = keyBytes.sumOf { it.toInt() and 0xFF } and 0xFF
    private val signatureKey = md5(keyBytes)
    private val socket = DatagramSocket(port)
    private val connections = HashMap<Pair<InetSocketAddress, Int>, PrudpConnection>()
    private val random = SecureRandom()
    @Volatile private var running = true
    private val serverPort = 0xA1

    private class Packet(
        val src: Int, val dst: Int, val type: Int, val flags: Int, val session: Int, val signature: Int, val seq: Int,
        val connSig: Int = 0, val fragment: Int = 0, val payload: ByteArray = ByteArray(0),
    ) {
        fun has(flag: Int) = flags and flag != 0
    }

    fun start() {
        Thread({ receiveLoop() }, "nex-$name-rx").apply { isDaemon = true }.start()
        Thread({ timerLoop() }, "nex-$name-timer").apply { isDaemon = true }.start()
        log.i(name, "listening on UDP $port (PRUDP V0)")
    }

    fun stop() { running = false; socket.close() }

    fun connections(): Collection<PrudpConnection> = connections.values

    private fun checksum(data: ByteArray, length: Int): Int {
        var words = 0L
        for (i in 0 until length / 4) {
            val o = i * 4
            words += (data[o].toLong() and 0xFF) or ((data[o + 1].toLong() and 0xFF) shl 8) or
                ((data[o + 2].toLong() and 0xFF) shl 16) or ((data[o + 3].toLong() and 0xFF) shl 24)
        }
        var sum = checksumBase
        for (i in (length and 3.inv()) until length) sum += data[i].toInt() and 0xFF
        val w = words and 0xFFFFFFFFL
        sum += (w and 0xFF).toInt() + ((w ushr 8) and 0xFF).toInt() + ((w ushr 16) and 0xFF).toInt() + ((w ushr 24) and 0xFF).toInt()
        return sum and 0xFF
    }

    private fun decode(data: ByteArray, length: Int): Packet? {
        if (length < 12 || checksum(data, length - 1) != (data[length - 1].toInt() and 0xFF)) return null
        val r = NexReader(data, 0, length - 1)
        val src = r.u8(); val dst = r.u8(); val tf = r.u16(); val session = r.u8(); val sig = r.u32(); val seq = r.u16()
        val type = tf and 0xF; val flags = tf ushr 4
        return when (type) {
            PrudpType.SYN -> Packet(src, dst, type, flags, session, sig, seq, connSig = if (r.remaining >= 4) r.u32() else 0)
            PrudpType.CONNECT -> Packet(src, dst, type, flags, session, sig, seq, payload = r.rest())
            PrudpType.DATA -> {
                if (r.remaining < 1) return null
                val frag = r.u8()
                if (flags and PrudpFlag.HAS_SIZE != 0 && r.remaining >= 2) r.u16()
                Packet(src, dst, type, flags, session, sig, seq, fragment = frag, payload = r.rest())
            }
            else -> Packet(src, dst, type, flags, session, sig, seq, payload = r.rest())
        }
    }

    private fun encode(p: Packet): ByteArray {
        val w = NexWriter().u8(p.src).u8(p.dst).u16((p.flags shl 4) or p.type).u8(p.session).u32(p.signature).u16(p.seq)
        when (p.type) {
            PrudpType.SYN -> w.u32(p.connSig)
            PrudpType.CONNECT -> w.bytes(p.payload)
            PrudpType.DATA -> w.u8(p.fragment).bytes(p.payload)
            else -> w.bytes(p.payload)
        }
        val body = w.toByteArray()
        return body + byteArrayOf(checksum(body, body.size).toByte())
    }

    private fun dataSignature(payload: ByteArray): Int =
        if (payload.isEmpty()) 0x12345678 else NexReader(hmacMd5(signatureKey, payload)).u32()

    private fun receiveLoop() {
        val buf = ByteArray(4096)
        while (running) {
            val dp = DatagramPacket(buf, buf.size)
            try { socket.receive(dp) } catch (e: Exception) { if (running) log.e(name, "receive: $e"); continue }
            val from = InetSocketAddress(dp.address, dp.port)
            val p = try { decode(dp.data, dp.length) } catch (e: Throwable) { null }
                ?: run { log.w(name, "bad V0 packet from $from (${dp.length} bytes)"); continue }
            synchronized(lock) {
                try { handle(from, p) } catch (e: Throwable) { log.e(name, "handling from $from: $e\n${e.stackTraceToString()}") }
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

    private fun handle(from: InetSocketAddress, p: Packet) {
        val key = from to p.src
        if (p.type == PrudpType.SYN && !p.has(PrudpFlag.ACK)) {
            connections[key]?.let(::drop)   // a client back on the same port: its old connection's player must log out
            val c = PrudpConnection(from, p.src, ByteArray(4).also { random.nextBytes(it) })
            connections[key] = c
            log.d(name, "$c SYN")
            // the SYN ack goes out with session id 0: a client takes nothing else before it is connected
            send(c, Packet(serverPort, p.src, PrudpType.SYN, PrudpFlag.ACK, 0, 0, p.seq, connSig = NexReader(c.serverSignature).u32()))
            return
        }
        val c = connections[key] ?: run { log.d(name, "packet from unknown $from type ${p.type}"); return }
        c.lastHeard = System.currentTimeMillis()
        when (p.type) {
            PrudpType.CONNECT -> if (!p.has(PrudpFlag.ACK)) connect(c, p)
            PrudpType.DATA -> data(c, p)
            PrudpType.PING -> if (p.has(PrudpFlag.NEED_ACK))
                send(c, Packet(serverPort, c.clientPort, PrudpType.PING, PrudpFlag.ACK, c.serverSessionId, 0, p.seq))
            PrudpType.DISCONNECT -> {
                if (!p.has(PrudpFlag.ACK)) repeat(3) { send(c, Packet(serverPort, c.clientPort, PrudpType.DISCONNECT, PrudpFlag.ACK, c.serverSessionId, 0, p.seq)) }
                log.i(name, "$c disconnected")
                drop(c)
            }
        }
    }

    private fun connect(c: PrudpConnection, p: Packet) {
        c.clientSessionId = p.session
        if (!c.connected) {
            val r = NexReader(p.payload)
            if (r.remaining >= 4) r.u32() // the client's connection signature
            if (defaultKey == null && !onConnect(c, r.rest())) {
                log.w(name, "$c: CONNECT refused"); connections.remove(c.address to c.clientPort); return
            }
            val key = if (c.sessionKey.isNotEmpty()) c.sessionKey else defaultKey!!
            c.rc4In = Rc4(key); c.rc4Out = Rc4(key)
            c.expectedSeq = (p.seq + 1) and 0xFFFF
            c.connected = true
            log.i(name, "$c connected")
        }
        send(c, Packet(serverPort, c.clientPort, PrudpType.CONNECT, PrudpFlag.ACK, c.serverSessionId, 0, p.seq,
            payload = NexWriter().u32(0).toByteArray()))
    }

    private fun data(c: PrudpConnection, p: Packet) {
        if (p.has(PrudpFlag.ACK)) { c.unacked.remove(p.seq); return }
        if (p.has(PrudpFlag.NEED_ACK))
            send(c, Packet(serverPort, c.clientPort, PrudpType.DATA, PrudpFlag.ACK, c.serverSessionId, 0x12345678, p.seq, fragment = p.fragment))
        if (p.payload.isEmpty() || !c.connected) return
        if (((p.seq - c.expectedSeq) and 0xFFFF) >= 0xC000) return // a resend of one already taken
        c.earlyV0[p.seq] = p.fragment to p.payload
        while (true) {
            val (frag, payload) = c.earlyV0.remove(c.expectedSeq) ?: break
            c.expectedSeq = (c.expectedSeq + 1) and 0xFFFF
            c.fragments.write(c.rc4In!!.crypt(payload))
            if (c.fragments.size() > MAX_MESSAGE) { c.fragments.reset(); throw IllegalStateException("message over $MAX_MESSAGE bytes") }
            if (frag == 0) {
                val message = c.fragments.toByteArray()
                c.fragments.reset()
                onMessage(c, message)
            }
        }
    }

    /** Sends one RMC message reliably, in fragments of at most 900 bytes. */
    fun sendData(c: PrudpConnection, message: ByteArray) {
        if (!c.connected) return
        val chunks = if (message.isEmpty()) listOf(message) else message.toList().chunked(900).map { it.toByteArray() }
        chunks.forEachIndexed { i, chunk ->
            val seq = c.nextSeq
            c.nextSeq = (c.nextSeq + 1) and 0xFFFF
            val enc = c.rc4Out!!.crypt(chunk)
            val bytes = encode(Packet(serverPort, c.clientPort, PrudpType.DATA, PrudpFlag.RELIABLE or PrudpFlag.NEED_ACK,
                c.serverSessionId, dataSignature(enc), seq, fragment = if (i == chunks.lastIndex) 0 else i + 1, payload = enc))
            c.unacked[seq] = PrudpConnection.Outgoing(bytes, System.currentTimeMillis())
            raw(c.address, bytes)
        }
    }

    private fun send(c: PrudpConnection, p: Packet) = raw(c.address, encode(p))

    private fun raw(to: InetSocketAddress, bytes: ByteArray) {
        try { socket.send(DatagramPacket(bytes, bytes.size, to)) } catch (e: Exception) { log.e(name, "send to $to: $e") }
    }

    private fun drop(c: PrudpConnection) {
        if (connections.remove(c.address to c.clientPort) != null) onDisconnect(c)
    }
}
