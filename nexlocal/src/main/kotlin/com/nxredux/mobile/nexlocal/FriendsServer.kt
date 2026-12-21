package com.nxredux.mobile.nexlocal

import java.security.SecureRandom

/**
 * The Wii U friends server for the local network: every player on it is everyone's friend, online, with the presence
 * their console last sent (which carries the game session a friend can join). PRUDP V0, access key ridfebb9, plain
 * structures (no version headers), a 16-byte Kerberos session key. Players' info and presence are kept as the bytes
 * their console sent and handed to the others as they are.
 */
class FriendsServer(private val host: String, private val log: Log, val authPort: Int = 60100, val securePort: Int = 60101) {
    private val lock = Any()
    private val random = SecureRandom()
    private val secureKey = kerberosKey(SECURE_PASSWORD, GameServer.SECURE_PID)
    private var nextCid = 1
    private var nextCallId = 1

    private class Player(val pid: Int, val conn: PrudpConnection, var info: ByteArray, var presence: ByteArray, val since: Long)
    private val players = LinkedHashMap<Int, Player>()

    private val auth = PrudpV0Server("fr-auth", authPort, ACCESS_KEY, "CD&ML".toByteArray(), lock, log,
        onConnect = { _, _ -> true }, onMessage = ::authMessage, onDisconnect = {})

    // A taken secure port must not leave the auth port held: the next try would fail on it.
    private val secure = try {
        PrudpV0Server("fr-secure", securePort, ACCESS_KEY, null, lock, log,
            onConnect = ::secureConnect, onMessage = ::secureMessage, onDisconnect = ::disconnected)
    } catch (e: Exception) {
        auth.stop()
        throw e
    }

    fun start() { auth.start(); secure.start() }
    fun stop() { auth.stop(); secure.stop() }

    /** The players logged in (a game logs in to friends at boot, before its own server). */
    fun players(): Int = synchronized(lock) { players.size }

    // ---- Authentication ----------------------------------------------------------------------------------------

    private fun authMessage(c: PrudpConnection, message: ByteArray) {
        val req = Rmc.parseRequest(message) ?: return
        val r = NexReader(req.params, structHeaders = false)
        log.i("fr-auth", "$c ${NexNames.protocol(req.protocol)}.${req.method}")
        val w = NexWriter(false)
        when {
            req.protocol == 10 && (req.method == 1 || req.method == 2) -> {
                val pid = r.string().toLongOrNull()?.toInt() ?: 0
                val url = StationUrl.of("prudps", "address" to host, "port" to securePort, "CID" to 1, "PID" to GameServer.SECURE_PID,
                    "sid" to 1, "stream" to 10, "type" to 2).toString()
                w.result(if (pid != 0) NexResult.SUCCESS else NexResult.RV_INVALID_USERNAME).pid(pid).buffer(ByteArray(0))
                    .string(url).u32(0).string("").string("branch:origin/feature/45925_FixAutoReconnect build:3_10_11_2006_0")
            }
            req.protocol == 10 && req.method == 3 -> { val source = r.pid(); r.pid(); w.result(NexResult.SUCCESS).buffer(ticket(source)) }
            else -> return auth.sendData(c, Rmc.error(req.protocol, req.callId, NexResult.CORE_NOT_IMPLEMENTED))
        }
        auth.sendData(c, Rmc.success(req.protocol, req.callId, req.method, w.toByteArray()))
    }

    /** The friends server's ticket: a 16-byte session key, the secure server's pid, the internal ticket. */
    private fun ticket(pid: Int): ByteArray {
        val sessionKey = ByteArray(16).also { random.nextBytes(it) }
        val internal = kerberosEncrypt(secureKey, NexWriter().dateTime(nexDateTime()).pid(pid).bytes(sessionKey).toByteArray())
        val plain = NexWriter().bytes(sessionKey).pid(GameServer.SECURE_PID).buffer(internal).toByteArray()
        return kerberosEncrypt(kerberosKey(GameServer.PASSWORD, pid), plain)
    }

    private fun secureConnect(c: PrudpConnection, payload: ByteArray): Boolean {
        val r = NexReader(payload)
        val internal = kerberosDecrypt(secureKey, r.buffer()) ?: run { log.w("fr-secure", "$c: ticket does not decrypt"); return false }
        val ir = NexReader(internal)
        ir.u64()
        c.pid = ir.pid()
        c.sessionKey = ir.bytes(16)
        return true
    }

    // ---- Secure server: secure connection (11), friends (102) -------------------------------------------------

    private fun secureMessage(c: PrudpConnection, message: ByteArray) {
        val req = Rmc.parseRequest(message) ?: return // responses to the notifications sent below
        val r = NexReader(req.params, structHeaders = false)
        val w = NexWriter(false)
        val name = "${NexNames.protocol(req.protocol)}.${req.method}"
        try {
            when (req.protocol) {
                11 -> when (req.method) {
                    1, 4 -> { val cid = nextCid++; c.cid = cid; w.result(NexResult.SUCCESS).u32(cid).string("prudp:/address=${c.ip};port=${c.port};sid=15;type=3") }
                    else -> {}
                }
                102 -> friends(c, req.method, r, w)
                else -> {}
            }
        } catch (e: Exception) {
            log.e("fr-secure", "$c $name failed: $e (params ${req.params.hex()})")
        }
        log.i("fr-secure", "$c $name (${w.size} bytes)")
        secure.sendData(c, Rmc.success(req.protocol, req.callId, req.method, w.toByteArray()))
    }

    private fun friends(c: PrudpConnection, method: Int, r: NexReader, w: NexWriter) {
        when (method) {
            1 -> { // UpdateAndGetAllInformation: this player's info and presence in, every other player as a friend out
                val info = slice(r) { nnaInfo(it) }
                val presence = slice(r) { presence(it) }
                val me = Player(c.pid, c, info, presence, nexDateTime())
                val isNew = players[c.pid]?.conn !== c
                players[c.pid] = me
                val others = players.values.filter { it.pid != c.pid }
                w.u8(1).u8(1).u8(0)            // preference: show online, show game, friend requests not blocked
                comment(w)
                w.list(others) { friendInfo(this, it) }
                w.u32(0).u32(0).u32(0)          // friend requests out, in; blocklist
                w.u8(0)
                w.u32(0)                        // persistent notifications
                w.u8(0)                         // preferences are set
                log.i("friends", "pid=${c.pid} online, friends ${others.map { it.pid }}")
                if (isNew) for (o in others) notify(o, 0x1E, c.pid, "FriendInfo", NexWriter(false).also { friendInfo(it, me) }.toByteArray())
            }
            13 -> { // UpdatePresence
                val presence = slice(r) { presence(it) }
                players[c.pid]?.presence = presence
                log.i("friends", "pid=${c.pid} presence ${presence.hex()}")
                for (o in players.values) if (o.pid != c.pid) notify(o, 0x18, c.pid, "NintendoPresenceV2", presence)
            }
            else -> log.d("friends", "pid=${c.pid} method $method answered empty")
        }
    }

    private fun friendInfo(w: NexWriter, p: Player) {
        w.bytes(p.info).bytes(p.presence)
        comment(w)
        w.dateTime(p.since).dateTime(nexDateTime()).u64(0)
    }

    private fun comment(w: NexWriter) { w.u8(0).string("").u64(0) }

    private fun notify(to: Player, type: Int, pid: Int, typeName: String, data: ByteArray) {
        val params = NexWriter(false).u32(type).pid(pid).anyData(typeName, data).toByteArray()
        log.i("friends", "notify pid=${to.pid} type 0x%x about pid=$pid".format(type))
        secure.sendData(to.conn, Rmc.request(100, nextCallId++, 1, params))
    }

    private fun disconnected(c: PrudpConnection) {
        val p = players[c.pid] ?: return
        if (p.conn !== c) return
        players.remove(c.pid)
        log.i("friends", "pid=${c.pid} offline")
        val general = NexWriter(false).u32(0).u64(0).u64(0).string("").toByteArray()
        for (o in players.values) notify(o, 0x0A, c.pid, "NintendoNotificationEventGeneral", general)
    }

    // NNAInfo: PrincipalBasicInfo (pid, nnid, MiiV2 (name, u8, u8, Mii data, u64), region), country, subcountry
    private fun nnaInfo(r: NexReader) { r.pid(); r.string(); r.string(); r.u8(); r.u8(); r.buffer(); r.u64(); r.u8(); r.u8(); r.u8() }

    // NintendoPresenceV2 as Cemu writes it (iosu_fpd / nexFriends.h)
    private fun presence(r: NexReader) {
        r.u32(); r.u8(); r.u64(); r.u16(); r.u8(); r.string(); r.u32(); r.u8(); r.u32(); r.u32(); r.u32(); r.u32(); r.buffer(); r.u8(); r.u8(); r.u8()
    }

    /** The bytes [read] consumes, as they came. */
    private fun slice(r: NexReader, read: (NexReader) -> Unit): ByteArray {
        val start = r.position
        read(r)
        return r.copyRange(start, r.position)
    }

    companion object {
        const val ACCESS_KEY = "ridfebb9"
        const val SECURE_PASSWORD = "nxredux-friends"
    }
}
