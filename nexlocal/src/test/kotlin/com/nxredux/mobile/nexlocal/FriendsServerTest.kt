package com.nxredux.mobile.nexlocal

import java.net.BindException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Cemu's friends client (src/Cemu/nex/prudp.cpp, nex.cpp, nexFriends.cpp), as far as logging in and the friend list go. */
private class V0Client(port: Int, private val key: String = FriendsServer.ACCESS_KEY) {
    private val socket = DatagramSocket().apply { soTimeout = 3000 }
    private val server = InetSocketAddress("127.0.0.1", port)
    private val base = key.toByteArray().sumOf { it.toInt() and 0xFF } and 0xFF
    private var serverSession = 0
    private var seq = 2
    private var callId = 1
    private lateinit var rc4Out: Rc4
    private lateinit var rc4In: Rc4
    val requests = ArrayList<ByteArray>()

    private fun checksum(d: ByteArray): Int {
        var words = 0L
        for (i in 0 until d.size / 4) words += NexReader(d, i * 4, i * 4 + 4).u32L()
        var s = base
        for (i in (d.size and 3.inv()) until d.size) s += d[i].toInt() and 0xFF
        val w = words and 0xFFFFFFFFL
        s += (w and 0xFF).toInt() + ((w ushr 8) and 0xFF).toInt() + ((w ushr 16) and 0xFF).toInt() + ((w ushr 24) and 0xFF).toInt()
        return s and 0xFF
    }

    private fun send(type: Int, flags: Int, session: Int, seq: Int, body: NexWriter.() -> Unit) {
        val d = NexWriter().u8(0xAF).u8(0xA1).u16((flags shl 4) or type).u8(session).u32(0).u16(seq).apply(body).toByteArray()
        val p = d + byteArrayOf(checksum(d).toByte())
        socket.send(DatagramPacket(p, p.size, server))
    }

    /** A packet: type, flags, session, sequence id, and what follows the header (checksum checked and dropped). */
    private fun receive(): List<Any> {
        val buf = ByteArray(4096)
        val dp = DatagramPacket(buf, buf.size)
        socket.receive(dp)
        val d = dp.data.copyOf(dp.length)
        assertEquals(checksum(d.copyOf(d.size - 1)), d.last().toInt() and 0xFF, "checksum")
        val r = NexReader(d, 0, d.size - 1)
        r.u8(); r.u8(); val tf = r.u16(); val session = r.u8(); r.u32(); val s = r.u16()
        return listOf(tf and 0xF, tf ushr 4, session, s, r.rest())
    }

    fun connect(conPayload: ByteArray, key: ByteArray) {
        send(PrudpType.SYN, PrudpFlag.NEED_ACK, 0, 0) { u32(0) }
        val syn = receive()
        assertEquals(PrudpType.SYN, syn[0]); assertEquals(0, syn[2], "SYN ack on session 0")
        send(PrudpType.CONNECT, PrudpFlag.NEED_ACK or PrudpFlag.RELIABLE, 0x55, 1) { u32(0x11223344); bytes(conPayload) }
        val con = receive()
        assertEquals(PrudpType.CONNECT, con[0])
        serverSession = con[2] as Int
        rc4Out = Rc4(key); rc4In = Rc4(key)
    }

    fun call(protocol: Int, method: Int, params: ByteArray): NexReader {
        val id = callId++
        val enc = rc4Out.crypt(Rmc.request(protocol, id, method, params))
        send(PrudpType.DATA, PrudpFlag.RELIABLE or PrudpFlag.NEED_ACK, 0x55, seq++) { u8(0); bytes(enc) }
        while (true) {
            val message = next()
            val r = NexReader(message)
            r.u32()
            if (r.u8() and 0x80 != 0) { requests += message; continue }
            assertEquals(1, r.u8(), "call $protocol.$method failed")
            assertEquals(id, r.u32()); r.u32()
            return NexReader(message, r.position, structHeaders = false)
        }
    }

    fun next(): ByteArray {
        while (true) {
            val p = receive()
            if (p[0] != PrudpType.DATA || (p[1] as Int) and PrudpFlag.ACK != 0) continue
            assertEquals(serverSession, p[2], "server session id")
            send(PrudpType.DATA, PrudpFlag.ACK, 0x55, p[3] as Int) { u8(0) }
            return rc4In.crypt((p[4] as ByteArray).copyOfRange(1, (p[4] as ByteArray).size))
        }
    }

    /** A DATA packet that ends after its header: no fragment id, no payload. */
    fun sendHeaderOnlyData() = send(PrudpType.DATA, 0, 0, 0) { }

    /** A new SYN from this client's address and port, and its ack. */
    fun syn() {
        send(PrudpType.SYN, PrudpFlag.NEED_ACK, 0, 0) { u32(0) }
        do { val type = receive()[0] } while (type != PrudpType.SYN)
    }

    fun close() = socket.close()
}

class FriendsServerTest {
    private val servers = ArrayList<FriendsServer>()
    @AfterTest fun stop() = servers.forEach { it.stop() }

    private fun freePort() = DatagramSocket(0).use { it.localPort }

    private fun nnaInfo(pid: Int) = NexWriter(false).pid(pid).string("nx$pid").string("Player$pid").u8(0).u8(0)
        .buffer(ByteArray(0x60) { pid.toByte() }).u64(0).u8(2).u8(1).u8(0).toByteArray()

    private fun presence(gid: Int) = NexWriter(false).u32(1).u8(1).u64(0x000500001010EC00).u16(81).u8(1).string("")
        .u32(0).u8(1).u32(0x1010EB00).u32(0).u32(1001).u32(gid).buffer(ByteArray(0x14)).u8(3).u8(1).u8(3).toByteArray()

    /** Logs [pid] in through the authentication server and connects to the secure server, as Cemu's client does. */
    private fun login(auth: Int, secure: Int, pid: Int): V0Client {
        val a = V0Client(auth)
        a.connect(ByteArray(0), "CD&ML".toByteArray())
        val l = a.call(10, 1, NexWriter(false).string(pid.toString()).toByteArray())
        assertEquals(NexResult.SUCCESS, l.u32()); assertEquals(pid, l.pid()); l.buffer()
        assertTrue(l.string().contains("port=$secure")); assertEquals(0, l.u32()); l.string(); l.string()
        val t = a.call(10, 3, NexWriter(false).pid(pid).pid(GameServer.SECURE_PID).toByteArray())
        assertEquals(NexResult.SUCCESS, t.u32())
        val ticket = assertNotNull(kerberosDecrypt(kerberosKey(GameServer.PASSWORD, pid), t.buffer()))
        a.close()
        val tr = NexReader(ticket)
        val sessionKey = tr.bytes(16); tr.u32(); val internal = tr.buffer()
        val s = V0Client(secure)
        s.connect(NexWriter().buffer(internal).buffer(kerberosEncrypt(sessionKey, NexWriter().pid(pid).u32(1).u32(7).toByteArray())).toByteArray(), sessionKey)
        assertEquals(NexResult.SUCCESS, s.call(11, 4, NexWriter(false).list(listOf("prudp:/port=1")) { string(it) }
            .anyData("NintendoLoginData", NexWriter(false).string("nxlocal").toByteArray()).toByteArray()).u32())
        return s
    }

    @Test fun aDataPacketCutAfterItsHeaderIsDroppedAndTheServerKeepsAnswering() {
        val auth = freePort()
        servers += FriendsServer("127.0.0.1", Log(verbose = false), auth, freePort()).also { it.start() }
        val c = V0Client(auth)
        c.sendHeaderOnlyData()
        c.connect(ByteArray(0), "CD&ML".toByteArray())
        c.close()
    }

    @Test fun aNewSynFromALoggedInClientLogsItsPlayerOut() {
        val auth = freePort(); val secure = freePort()
        val server = FriendsServer("127.0.0.1", Log(verbose = false), auth, secure).also { servers += it; it.start() }
        val a = login(auth, secure, 1001)
        a.call(102, 1, nnaInfo(1001) + presence(0) + NexWriter().u64(0x1f18420000).toByteArray())
        assertEquals(1, server.players())
        a.syn()
        assertEquals(0, server.players())
        a.close()
    }

    @Test fun aTakenSecurePortLeavesTheAuthPortFree() {
        val auth = freePort()
        DatagramSocket(0).use { taken ->
            assertFailsWith<BindException> { FriendsServer("127.0.0.1", Log(verbose = false), auth, taken.localPort) }
        }
        DatagramSocket(auth).close()
    }

    @Test fun playersSeeEachOtherAsFriends() {
        val auth = freePort(); val secure = freePort()
        servers += FriendsServer("127.0.0.1", Log(verbose = false), auth, secure).also { it.start() }
        val a = login(auth, secure, 1001)
        val ra = a.call(102, 1, nnaInfo(1001) + presence(0) + NexWriter().u64(0x1f18420000).toByteArray())
        ra.bytes(3); ra.u8(); ra.string(); ra.u64()
        assertEquals(0, ra.u32(), "nobody else online yet")

        val b = login(auth, secure, 1002)
        val rb = b.call(102, 1, nnaInfo(1002) + presence(0) + NexWriter().u64(0x1f18420000).toByteArray())
        rb.bytes(3); rb.u8(); rb.string(); rb.u64()
        assertEquals(1, rb.u32(), "the first player is a friend")
        assertEquals(1001, rb.pid())

        // the first player hears of the second (FriendInfo), then of its presence with a session to join
        val added = NexReader(a.next(), structHeaders = false)
        added.u32(); assertEquals(100 or 0x80, added.u8()); added.u32(); assertEquals(1, added.u32())
        assertEquals(0x1E, added.u32()); assertEquals(1002, added.pid()); assertEquals("FriendInfo", added.anyData().first)

        b.call(102, 13, presence(0x105))
        val change = NexReader(a.next(), structHeaders = false)
        change.u32(); change.u8(); change.u32(); change.u32()
        assertEquals(0x18, change.u32()); assertEquals(1002, change.pid())
        val (name, data) = change.anyData()
        assertEquals("NintendoPresenceV2", name)
        val p = NexReader(data); p.u32(); p.u8(); p.u64(); p.u16(); p.u8(); p.string(); p.u32(); p.u8(); p.u32(); p.u32(); p.u32()
        assertEquals(0x105, p.u32(), "the session id travels in the presence")
        a.close(); b.close()
    }
}
