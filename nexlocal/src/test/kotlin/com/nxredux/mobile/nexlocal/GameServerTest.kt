package com.nxredux.mobile.nexlocal

import java.net.BindException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A console's side of PRUDP and the login, as little as reaching the secure server and matchmaking takes. */
private class TestClient(private val port: Int, accessKey: String) {
    private val socket = DatagramSocket().apply { soTimeout = 3000 }
    private val keyBytes = accessKey.toByteArray()
    private val sigKey = md5(keyBytes)
    private val sigBase = NexWriter().u32(keyBytes.sumOf { it.toInt() and 0xFF }).toByteArray()
    private val server = InetSocketAddress("127.0.0.1", port)
    private var serverSig = ByteArray(0)
    var sessionKey = ByteArray(0)
    /** The next reliable packet's sequence id; set before [connect] to start near the 16-bit wrap. */
    var seq = 1
    private var callId = 1
    private lateinit var rc4Out: Rc4
    private lateinit var rc4In: Rc4
    val notifications = ArrayList<ByteArray>()

    private fun send(p: PrudpPacket) {
        val options = p.encodeOptions()
        val header = p.encodeHeader(options.size)
        val sig = hmacMd5(sigKey, header.copyOfRange(4, 12), sessionKey, sigBase, serverSig, options, p.payload)
        val bytes = byteArrayOf(0xEA.toByte(), 0xD0.toByte()) + header + sig + options + p.payload
        socket.send(DatagramPacket(bytes, bytes.size, server))
    }

    /** The server's packets carry a signature this client checks, as a console would. */
    private fun receive(): PrudpPacket {
        val buf = ByteArray(2048)
        val dp = DatagramPacket(buf, buf.size)
        socket.receive(dp)
        val p = PrudpPacket.decodeAll(dp.data, dp.length).single()
        val options = p.encodeOptions()
        val expected = hmacMd5(sigKey, p.encodeHeader(options.size).copyOfRange(4, 12), sessionKey, sigBase, sentSig, options, p.payload)
        assertContentEquals(expected, dp.data.copyOfRange(14, 30), "signature of $p")
        return p
    }

    private val ourSig = ByteArray(16) { (it + 1).toByte() }
    private var sentSig = ByteArray(0)

    fun connect(connectPayload: ByteArray = ByteArray(0), key: ByteArray): ByteArray {
        send(PrudpPacket(0xAF, 0xA1, PrudpType.SYN, PrudpFlag.NEED_ACK, 0, 0, supportedFunctions = 4, connectionSignature = ByteArray(16), maxSubstream = 0))
        val synAck = receive()
        assertEquals(PrudpType.SYN, synAck.type)
        serverSig = synAck.connectionSignature!!
        // From here the client signs with the server's signature; the server signs with ours.
        send(PrudpPacket(0xAF, 0xA1, PrudpType.CONNECT, PrudpFlag.RELIABLE or PrudpFlag.NEED_ACK, 7, seq++, connectPayload,
            supportedFunctions = 4, connectionSignature = ourSig, unreliableSeq = 0, maxSubstream = 0))
        sentSig = ourSig
        // the CONNECT ack is signed without the session key, as the Wii U accepts it; everything after with it
        val connectAck = receive()
        assertEquals(PrudpType.CONNECT, connectAck.type)
        sessionKey = key.takeIf { connectPayload.isNotEmpty() } ?: ByteArray(0)
        rc4Out = Rc4(key); rc4In = Rc4(key)
        return connectAck.payload
    }

    /** One call; notifications that arrive first are kept in [notifications]. */
    fun call(protocol: Int, method: Int, params: ByteArray): NexReader {
        val id = callId++
        send(PrudpPacket(0xAF, 0xA1, PrudpType.DATA, PrudpFlag.RELIABLE or PrudpFlag.NEED_ACK, 7, seq++,
            rc4Out.crypt(Rmc.request(protocol, id, method, params)), fragmentId = 0))
        while (true) {
            val message = nextMessage()
            val r = NexReader(message)
            r.u32()
            val p = r.u8()
            if (p and 0x80 != 0) { notifications += message; continue }
            assertEquals(1, r.u8(), "call $protocol.$method failed")
            assertEquals(id, r.u32())
            assertEquals(method or 0x8000, r.u32())
            return NexReader(message, r.position)
        }
    }

    fun nextMessage(): ByteArray {
        while (true) {
            val p = receive()
            if (p.type != PrudpType.DATA || p.has(PrudpFlag.ACK)) continue
            send(PrudpPacket(0xAF, 0xA1, PrudpType.DATA, PrudpFlag.ACK, 7, p.seq, fragmentId = 0))
            return rc4In.crypt(p.payload)
        }
    }

    /** Two calls whose packets arrive in the reverse order; both are answered. */
    fun callsArrivingSwapped(protocol: Int, method: Int, params: ByteArray) {
        val packets = List(2) {
            PrudpPacket(0xAF, 0xA1, PrudpType.DATA, PrudpFlag.RELIABLE or PrudpFlag.NEED_ACK, 7, seq++ and 0xFFFF,
                rc4Out.crypt(Rmc.request(protocol, callId++, method, params)), fragmentId = 0)
        }
        packets.reversed().forEach(::send)
        repeat(2) { nextMessage() }
    }

    /** A new SYN from this client's address and port. */
    fun sendSyn() = send(PrudpPacket(0xAF, 0xA1, PrudpType.SYN, PrudpFlag.NEED_ACK, 0, 0, supportedFunctions = 4, connectionSignature = ByteArray(16), maxSubstream = 0))

    fun close() = socket.close()
}

class GameServerTest {
    private val config = GameServerConfig("127.0.0.1", "25dbf96a", "build:test", authPort = 0, securePort = 0)
    private val servers = ArrayList<GameServer>()

    @AfterTest fun stop() = servers.forEach { it.stop() }

    private fun freePort() = DatagramSocket(0).use { it.localPort }

    private fun start(): Pair<Int, Int> {
        val auth = freePort(); val secure = freePort()
        GameServer(GameServerConfig("127.0.0.1", config.accessKey, config.buildName, auth, secure), Log(verbose = false))
            .also { servers += it; it.start() }
        return auth to secure
    }

    /** Login on the auth server and connection to the secure server, as a console with [pid] does it. */
    private fun login(ports: Pair<Int, Int>, pid: Int): TestClient {
        val auth = TestClient(ports.first, config.accessKey)
        auth.connect(key = "CD&ML".toByteArray())
        val r = auth.call(10, 1, NexWriter().string(pid.toString()).toByteArray())
        assertEquals(NexResult.SUCCESS, r.u32())
        assertEquals(pid, r.pid())
        val ticket = kerberosDecrypt(kerberosKey(GameServer.PASSWORD, pid), r.buffer())
        assertNotNull(ticket, "ticket decrypts with the pid's key")
        val url = r.struct { string() }
        assertTrue(url.contains("port=${ports.second}"), url)
        auth.close()

        val t = NexReader(ticket)
        val sessionKey = t.bytes(32)
        assertEquals(GameServer.SECURE_PID, t.pid())
        val internal = t.buffer()
        val request = kerberosEncrypt(sessionKey, NexWriter().pid(pid).u32(5).u32(0x1234).toByteArray())
        val secure = TestClient(ports.second, config.accessKey)
        val ack = secure.connect(NexWriter().buffer(internal).buffer(request).toByteArray(), sessionKey)
        assertEquals(0x1235, NexReader(NexReader(ack).buffer()).u32(), "check value + 1")
        val reg = secure.call(11, 4, NexWriter().list(listOf("prudp:/address=10.0.0.$pid;port=1234;sid=15;type=2")) { string(it) }
            .anyData("NintendoLoginData", NexWriter().string("nxlocal").toByteArray()).toByteArray())
        assertEquals(NexResult.SUCCESS, reg.u32())
        return secure
    }

    private fun session(mode: Int) = MatchmakeSession(maxParticipants = 12, gameMode = mode, systemType = 1, attribs = listOf(1, 2, 3))

    @Test fun twoPlayersMatchIntoOneSession() {
        val ports = start()
        val a = login(ports, 1001)
        val b = login(ports, 1002)
        val search = NexWriter().list(listOf(0)) { struct { } }.toByteArray()

        val ra = a.call(109, 15, search + session(4).encodeAny(true) + NexWriter().string("hi").toByteArray())
        val sa = ra.anyData().let { MatchmakeSession.decodeAny(it.first, it.second, true)!! }
        assertEquals(1001, sa.owner)

        val rb = b.call(109, 15, search + session(4).encodeAny(true) + NexWriter().string("hi").toByteArray())
        val sb = rb.anyData().let { MatchmakeSession.decodeAny(it.first, it.second, true)!! }
        assertEquals(sa.id, sb.id, "the second player joins the first one's session")
        assertContentEquals(sa.sessionKey, sb.sessionKey)

        // the owner hears of the new participant (notification 3001)
        val note = NexReader(a.nextMessage())
        note.u32(); assertEquals(14 or 0x80, note.u8()); note.u32(); assertEquals(1, note.u32())
        note.struct { assertEquals(1002, pid()); assertEquals(3001, u32()); assertEquals(sa.id, u32()) }

        val urls = b.call(21, 41, NexWriter().u32(sa.id).toByteArray()).list { string() }
        assertTrue(urls.any { it.contains("10.0.0.1") }, "the host's urls: $urls")
        a.close(); b.close()
    }

    @Test fun aNewSynFromALoggedInClientTakesItsPlayerOutOfTheSession() {
        val ports = start()
        val a = login(ports, 1001)
        val b = login(ports, 1002)
        val search = NexWriter().list(listOf(0)) { struct { } }.toByteArray()
        a.call(109, 15, search + session(4).encodeAny(true) + NexWriter().string("hi").toByteArray())
        a.sendSyn()
        val rb = b.call(109, 15, search + session(4).encodeAny(true) + NexWriter().string("hi").toByteArray())
        val sb = rb.anyData().let { MatchmakeSession.decodeAny(it.first, it.second, true)!! }
        assertEquals(1002, sb.owner, "the first player's session went with its connection")
        a.close(); b.close()
    }

    @Test fun packetsSwappedAcrossTheSequenceWrapAreBothTaken() {
        val ports = start()
        val c = TestClient(ports.first, config.accessKey)
        c.seq = 0xFFFE
        c.connect(key = "CD&ML".toByteArray())
        c.callsArrivingSwapped(10, 1, NexWriter().string("1001").toByteArray())   // sequence ids 0xFFFF and 0
        c.close()
    }

    @Test fun aTakenSecurePortLeavesTheAuthPortFree() {
        val auth = freePort()
        DatagramSocket(0).use { taken ->
            assertFailsWith<BindException> { GameServer(GameServerConfig("127.0.0.1", config.accessKey, config.buildName, auth, taken.localPort), Log(verbose = false)) }
        }
        DatagramSocket(auth).close()
    }

    @Test fun differentGameModesDoNotMatch() {
        val ports = start()
        val a = login(ports, 1001)
        val b = login(ports, 1002)
        val search = NexWriter().list(listOf(0)) { struct { } }.toByteArray()
        val ga = a.call(109, 15, search + session(4).encodeAny(true) + NexWriter().string("").toByteArray()).anyData()
        val gb = b.call(109, 15, search + session(5).encodeAny(true) + NexWriter().string("").toByteArray()).anyData()
        val ida = MatchmakeSession.decodeAny(ga.first, ga.second, true)!!.id
        val idb = MatchmakeSession.decodeAny(gb.first, gb.second, true)!!.id
        assertTrue(ida != idb)
        a.close(); b.close()
    }
}

class CryptoTest {
    @Test fun kerberosRoundTrip() {
        val key = kerberosKey("pw", 1001)
        val enc = kerberosEncrypt(key, "hello".toByteArray())
        assertContentEquals("hello".toByteArray(), kerberosDecrypt(key, enc))
        enc[0] = (enc[0] + 1).toByte()
        assertEquals(null, kerberosDecrypt(key, enc))
    }

    @Test fun rc4MatchesTheJdk() {
        val key = "CD&ML".toByteArray()
        val data = ByteArray(300) { it.toByte() }
        val jdk = javax.crypto.Cipher.getInstance("ARCFOUR").apply { init(javax.crypto.Cipher.ENCRYPT_MODE, javax.crypto.spec.SecretKeySpec(key, "ARCFOUR")) }.doFinal(data)
        val ours = Rc4(key).let { it.crypt(data.copyOfRange(0, 100)) + it.crypt(data.copyOfRange(100, 300)) }
        assertContentEquals(jdk, ours)
    }

    @Test fun dateTimeFields() {
        val t = nexDateTime(java.time.ZonedDateTime.of(2026, 11, 28, 10, 30, 15, 0, java.time.ZoneOffset.UTC))
        assertEquals(2026L, t ushr 26); assertEquals(11L, (t ushr 22) and 0xF); assertEquals(15L, t and 0x3F)
    }

    @Test fun stationUrlKeepsFields() {
        val u = StationUrl.parse("prudps:/address=1.2.3.4;port=60001;PID=2")
        assertEquals("1.2.3.4", u["address"]); assertEquals(2, u.int("PID")); assertEquals("prudps:/address=1.2.3.4;port=60001;PID=2", u.toString())
    }
}
