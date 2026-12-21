package com.nxredux.mobile.nexlocal

import java.security.SecureRandom

/**
 * One game's NEX server for the local network. [host] is the address the players reach this device at. Every player is
 * accepted: the username is the pid, and every pid has the same password as Cemu's local mode (NxLocalOnline.h).
 */
class GameServerConfig(
    val host: String,
    val accessKey: String,
    val buildName: String,
    val authPort: Int = 60000,
    val securePort: Int = 60001,
    /** NEX 3.5 and later version their structures. */
    val structHeaders: Boolean = true,
) {
    companion object {
        fun marioKart8(host: String) = GameServerConfig(host, "25dbf96a", "branch:origin/project/wup-amk build:3_5_16_2011_0")

        /** Mario Kart 8 (Japan, USA, Europe): its game server's access key is the same in every region. */
        private val MARIO_KART_8 = setOf(0x000500001010EB00L, 0x000500001010EC00L, 0x000500001010ED00L)

        /** The server for the game [titleId] at [host]; null for a game this server does not answer. */
        fun forTitle(titleId: Long, host: String): GameServerConfig? = if (titleId in MARIO_KART_8) marioKart8(host) else null

        fun supports(titleId: Long): Boolean = forTitle(titleId, "") != null
    }
}

class GameServer(private val config: GameServerConfig, private val log: Log) {
    private val lock = Any()
    private val random = SecureRandom()
    private val secureKey = kerberosKey(SECURE_PASSWORD, SECURE_PID)
    private val urls = HashMap<Int, MutableList<String>>()
    private var nextCid = 1
    private var nextCallId = 1
    private var nextUniqueId = 1L
    private val h = config.structHeaders

    private val auth = PrudpServer("auth", config.authPort, config.accessKey, "CD&ML".toByteArray(), lock, log,
        onConnect = { _, _ -> ByteArray(0) }, onMessage = ::authMessage, onDisconnect = {})

    // A taken secure port must not leave the auth port held: the next try would fail on it.
    private val secure = try {
        PrudpServer("secure", config.securePort, config.accessKey, null, lock, log,
            onConnect = ::secureConnect, onMessage = ::secureMessage, onDisconnect = ::secureDisconnect)
    } catch (e: Exception) {
        auth.stop()
        throw e
    }

    private val matchmaking = Matchmaking(log) { to, type, source, p1, p2, str, p3 ->
        val c = byPid(to) ?: return@Matchmaking
        log.i("notify", "pid=$to type=$type source=$source p1=$p1 p2=$p2")
        val event = NexWriter(h).struct { pid(source); u32(type); u32(p1); u32(p2); string(str); u32(p3) }.toByteArray()
        secure.sendData(c, Rmc.request(14, nextCallId++, 1, event))
    }

    fun start() { auth.start(); secure.start() }
    fun stop() { auth.stop(); secure.stop() }

    /** The players logged in to the secure server. */
    fun players(): Int = synchronized(lock) { secure.connections().count { it.connected } }

    // ---- Authentication server (protocol 10) -------------------------------------------------------------------

    private fun authMessage(c: PrudpConnection, message: ByteArray) {
        val req = Rmc.parseRequest(message) ?: return
        val r = NexReader(req.params, structHeaders = h)
        log.i("auth", "$c ${NexNames.protocol(req.protocol)}.${req.method}")
        if (req.protocol != 10) return auth.sendData(c, Rmc.error(req.protocol, req.callId, NexResult.CORE_NOT_IMPLEMENTED))
        val w = NexWriter(h)
        when (req.method) {
            1, 2 -> { // Login, LoginEx: the username is the pid
                val name = r.string()
                val pid = name.toLongOrNull()?.toInt() ?: 0
                if (pid == 0) {
                    log.w("auth", "username '$name' is not a pid")
                    w.result(NexResult.RV_INVALID_USERNAME).pid(0).buffer(ByteArray(0))
                        .struct(1) { string(""); u32(0); string(""); dateTime(0) }.string("")
                } else {
                    log.i("auth", "login pid=$pid")
                    w.result(NexResult.SUCCESS).pid(pid).buffer(ticket(pid))
                        .struct(1) {
                            string(secureUrl()); u32(0); string("prudp:/"); dateTime(nexDateTime())
                        }
                        .string(config.buildName)
                }
            }
            3 -> { // RequestTicket
                val source = r.pid(); r.pid()
                w.result(NexResult.SUCCESS).buffer(ticket(source))
            }
            4 -> w.pid(r.string().toLongOrNull()?.toInt() ?: 0) // GetPID
            5 -> w.string(r.pid().toLong().and(0xFFFFFFFFL).toString()) // GetName
            else -> return auth.sendData(c, Rmc.error(req.protocol, req.callId, NexResult.CORE_NOT_IMPLEMENTED))
        }
        auth.sendData(c, Rmc.success(req.protocol, req.callId, req.method, w.toByteArray()))
    }

    private fun secureUrl() = StationUrl.of("prudps", "address" to config.host, "port" to config.securePort,
        "CID" to 1, "PID" to SECURE_PID, "sid" to 1, "stream" to 10, "type" to 2).toString()

    /** The Kerberos ticket for [pid] to reach the secure server, encrypted with the pid's key. */
    private fun ticket(pid: Int): ByteArray {
        val sessionKey = ByteArray(32).also { random.nextBytes(it) }
        val internal = kerberosEncrypt(secureKey, NexWriter().dateTime(nexDateTime()).pid(pid).bytes(sessionKey).toByteArray())
        val plain = NexWriter().bytes(sessionKey).pid(SECURE_PID).buffer(internal).toByteArray()
        return kerberosEncrypt(kerberosKey(PASSWORD, pid), plain)
    }

    // ---- Secure server ---------------------------------------------------------------------------------------

    private fun secureConnect(c: PrudpConnection, payload: ByteArray): ByteArray? {
        val r = NexReader(payload)
        val ticket = r.buffer()
        val request = r.buffer()
        val internal = kerberosDecrypt(secureKey, ticket) ?: run { log.w("secure", "$c: ticket does not decrypt"); return null }
        val ir = NexReader(internal)
        ir.u64()
        val pid = ir.pid()
        val sessionKey = ir.bytes(32)
        val plain = kerberosDecrypt(sessionKey, request) ?: run { log.w("secure", "$c: request does not decrypt"); return null }
        val rr = NexReader(plain)
        val requestPid = rr.pid()
        rr.u32()
        val check = rr.u32()
        if (requestPid != pid) log.w("secure", "$c: request pid $requestPid, ticket pid $pid")
        byPid(pid)?.let { old -> if (old !== c) log.w("secure", "pid=$pid connected again from $c (was $old)") }
        c.pid = pid
        c.sessionKey = sessionKey
        return NexWriter().buffer(NexWriter().u32(check + 1).toByteArray()).toByteArray()
    }

    private fun secureDisconnect(c: PrudpConnection) {
        if (c.pid == 0 || byPid(c.pid)?.let { it !== c } == true) return
        matchmaking.leaveAll(c.pid)
        urls.remove(c.pid)
    }

    private fun byPid(pid: Int): PrudpConnection? = secure.connections().lastOrNull { it.pid == pid && it.connected }

    private fun secureMessage(c: PrudpConnection, message: ByteArray) {
        val req = Rmc.parseRequest(message) ?: return
        val name = "${NexNames.protocol(req.protocol)}.${req.method}"
        val out = try {
            handle(c, req, NexReader(req.params, structHeaders = h))
        } catch (e: Exception) {
            log.e("secure", "$c $name failed: $e (params ${req.params.hex()})\n${e.stackTraceToString()}"); null
        }
        if (req.protocol == 14) return // notifications are never answered
        if (out == null) {
            log.w("secure", "$c $name NOT IMPLEMENTED (params ${req.params.size} bytes: ${req.params.take(256).toByteArray().hex()})")
            secure.sendData(c, Rmc.error(req.protocol, req.callId, NexResult.CORE_NOT_IMPLEMENTED))
        } else {
            log.i("secure", "$c $name ok (${out.size} bytes)")
            secure.sendData(c, Rmc.success(req.protocol, req.callId, req.method, out))
        }
    }

    /** The response data of one call, or null for a method this server does not have. */
    private fun handle(c: PrudpConnection, req: RmcRequest, r: NexReader): ByteArray? {
        val w = NexWriter(h)
        when (req.protocol) {
            11 -> when (req.method) { // Secure connection
                1, 4 -> { // Register, RegisterEx
                    // The console's own (local) url, and a public one as this server sees it when the console sent none;
                    // both carry its pid and connection id (RVCID), which NAT traversal names its targets by.
                    val mine = r.list { string() }.map { StationUrl.parse(it) }
                    val cid = nextCid++
                    c.cid = cid
                    val isPublic = { u: StationUrl -> (u.int("type") ?: 0) and 2 != 0 }
                    val local = mine.firstOrNull { !isPublic(it) } ?: mine.firstOrNull()
                        ?: StationUrl.of("prudp", "address" to c.ip, "port" to c.port, "sid" to 15)
                    val public = mine.firstOrNull(isPublic) ?: StationUrl.parse(local.toString()).apply {
                        fields["address"] = c.ip; fields["port"] = c.port.toString()
                        fields["natf"] = "0"; fields["natm"] = "0"; fields["type"] = "3"
                    }
                    for (u in listOf(local, public)) { u.fields["PID"] = c.pid.toLong().and(0xFFFFFFFFL).toString(); u.fields["RVCID"] = cid.toString() }
                    urls[c.pid] = mutableListOf(local.toString(), public.toString())
                    log.i("secure", "$c registered cid=$cid urls=${urls[c.pid]}")
                    w.result(NexResult.SUCCESS).u32(cid).string(public.toString())
                }
                2 -> { // RequestConnectionData
                    r.u32(); val pid = r.pid()
                    val list = urls[pid].orEmpty()
                    w.bool(list.isNotEmpty()).list(list) { url -> struct { string(url); u32(byPid(pid)?.cid ?: 0) } }
                }
                3 -> { r.u32(); val pid = r.pid(); val list = urls[pid].orEmpty(); w.bool(list.isNotEmpty()).list(list) { string(it) } }
                5 -> {} // TestConnectivity
                6 -> { urls[c.pid] = r.list { string() }.toMutableList(); log.i("secure", "$c UpdateURLs ${urls[c.pid]}") }
                7 -> { // ReplaceURL: the url with the old one's address and port becomes the new one
                    val old = r.string(); val new = r.string()
                    val o = StationUrl.parse(old)
                    val list = urls.getOrPut(c.pid) { mutableListOf() }
                    val i = list.indexOfFirst { it == old }.takeIf { it >= 0 }
                        ?: list.indexOfFirst { StationUrl.parse(it).let { u -> u["address"] == o["address"] && u["port"] == o["port"] } }
                    if (i >= 0) list[i] = new else list += new
                    log.i("secure", "$c ReplaceURL $old -> $new; urls=$list")
                }
                8 -> { val id = r.u32(); val data = r.qbuffer(); log.i("secure", "$c SendReport id=$id ${data.hex()}") } // SendReport
                else -> return null
            }
            3 -> when (req.method) { // NAT traversal
                1 -> probe(c, r.list { string() }, urls[c.pid]?.lastOrNull() ?: "")
                2 -> {}
                3 -> { val targets = r.list { string() }; probe(c, targets, r.string()) }
                4 -> log.i("nat", "$c traversal result cid=${r.u32()} ok=${r.bool()} rtt=${if (r.remaining >= 4) r.u32() else -1}")
                5 -> log.i("nat", "$c NAT properties mapping=${r.u32()} filtering=${r.u32()} rtt=${r.u32()}")
                7 -> log.i("nat", "$c traversal result detail cid=${r.u32()} ok=${r.bool()} detail=${r.u32()} rtt=${r.u32()}")
                6 -> w.u32(0).dateTime(nexDateTime()).string("").u16(0).u32(0).u32(0)
                else -> return null
            }
            109 -> return matchmakeExtension(c, req.method, r, w)
            21 -> when (req.method) { // Match making
                2 -> { matchmaking.remove(r.u32()); w.bool(true) } // UnregisterGathering
                13 -> w.list(matchmaking[r.u32()]?.participants?.toList().orEmpty()) { pid(it) }
                21 -> { val s = matchmaking[r.u32()]; w.bool(s != null); if (s != null) w.bytes(s.encodeAny(h)) else w.anyData("", ByteArray(0)) }
                26, 27, 30, 31, 43 -> w.bool(true)
                28 -> w.bool(true).string("")
                40 -> matchmaking[r.u32()]?.host = c.pid // UpdateSessionHostV1
                41 -> { // GetSessionURLs
                    val s = matchmaking[r.u32()]
                    val list = s?.let { urls[it.host] }.orEmpty()
                    log.i("match", "session urls of gid=${s?.id} host=${s?.host}: $list")
                    w.list(list) { string(it) }
                }
                42 -> { // UpdateSessionHost
                    val s = matchmaking[r.u32()]; val migrateOwner = r.bool()
                    if (s != null) { s.host = c.pid; if (migrateOwner) s.owner = c.pid }
                }
                else -> return null
            }
            50 -> when (req.method) { // Match making ext
                1 -> { val gid = r.u32(); matchmaking.leave(gid, c.pid, false, r.string()); w.bool(true) } // EndParticipation
                2 -> w.list(matchmaking[r.u32()]?.participants?.toList().orEmpty()) { pid(it) }
                4 -> { // GetParticipantsURLs
                    val gids = r.list { u32() }
                    w.list(gids) { gid ->
                        val pids = matchmaking[gid]?.participants?.toList().orEmpty()
                        struct { u32(gid); list(pids.flatMap { urls[it].orEmpty() }) { string(it) } }
                    }
                }
                else -> return null
            }
            112 -> when (req.method) { // Ranking: uploads are taken and dropped (no leaderboards on a local server)
                1, 2, 3, 4, 5, 7, 8 -> {}
                else -> return null
            }
            110 -> when (req.method) { // Utility
                1 -> w.u64(nextUniqueId++) // AcquireNexUniqueId
                else -> return null
            }
            14 -> log.d("secure", "$c notification from client")
            else -> return null
        }
        return w.toByteArray()
    }

    private fun matchmakeExtension(c: PrudpConnection, method: Int, r: NexReader, w: NexWriter): ByteArray? {
        fun gathering(): MatchmakeSession {
            val (type, data) = r.anyData()
            return MatchmakeSession.decodeAny(type, data, h) ?: throw NexDecodeException("gathering type $type not handled")
        }
        when (method) {
            1 -> matchmaking[r.u32()]?.openParticipation = false // CloseParticipation
            2 -> matchmaking[r.u32()]?.openParticipation = true // OpenParticipation
            3 -> { val g = gathering(); w.bytes(matchmaking.autoMatchmake(c.pid, g, r.string()).encodeAny(h)) } // AutoMatchmake_Postpone
            6 -> { // CreateMatchmakeSession
                val g = gathering(); val message = r.string()
                val s = matchmaking.create(c.pid, g); matchmaking.join(s, c.pid, message)
                w.u32(s.id).buffer(s.sessionKey)
            }
            7, 30 -> { // JoinMatchmakeSession, JoinMatchmakeSessionEx
                val s = matchmaking[r.u32()] ?: throw NexDecodeException("no such gathering")
                matchmaking.join(s, c.pid, r.string()); w.buffer(s.sessionKey)
            }
            34 -> log.i("match", "$c progress score gid=${r.u32()} score=${r.u8()}")
            8, 9, 11, 12, 23 -> {} // attribute, notification data, application buffer, privacy updates
            10, 13, 24 -> w.u32(0) // friend notification data, block list: none
            16 -> { // GetPlayingSession: the sessions these players (friends) are in
                val found = r.list { pid() }.mapNotNull { p -> matchmaking.sessionOf(p)?.let { p to it } }
                log.i("match", "playing sessions: ${found.map { "${it.first}->${it.second.id}" }}")
                w.list(found) { (p, s) -> struct { pid(p); bytes(s.encodeAny(h)) } }
            }
            31 -> { // GetSimplePlayingSession
                val pids = r.list { pid() }
                val found = pids.mapNotNull { p -> matchmaking.sessionOf(p)?.let { p to it } }
                log.i("match", "simple playing sessions of $pids: ${found.map { "${it.first}->${it.second.id}" }}")
                w.list(found) { (p, s) -> struct { pid(p); u32(s.id); u32(s.gameMode); u32(s.attribs.firstOrNull() ?: 0) } }
            }
            14 -> { // UpdateMatchmakeSession
                val g = gathering(); val s = matchmaking[g.id]
                if (s != null) {
                    s.attribs = g.attribs; s.applicationBuffer = g.applicationBuffer; s.openParticipation = g.openParticipation
                    s.description = g.description; s.state = g.state
                }
            }
            15 -> { // AutoMatchmakeWithSearchCriteria_Postpone
                val criteria = r.list { structRaw() }
                val g = gathering()
                log.i("match", "${criteria.size} search criteria")
                w.bytes(matchmaking.autoMatchmake(c.pid, g, r.string()).encodeAny(h))
            }
            33 -> { // AutoMatchmakeWithGatheringId_Postpone
                val gids = r.list { u32() }; val g = gathering(); val message = r.string()
                val s = gids.firstNotNullOfOrNull { matchmaking[it] }
                w.bytes((if (s != null) s.also { matchmaking.join(it, c.pid, message) } else matchmaking.autoMatchmake(c.pid, g, message)).encodeAny(h))
            }
            40 -> { // Mario Kart 8's JoinMatchmakeSessionWithExtraParticipants: joining a friend's session
                val gid = r.u32(); val message = r.string(); r.bool(); r.u16(); r.u32()
                val s = matchmaking[gid] ?: throw NexDecodeException("no such gathering $gid")
                matchmaking.join(s, c.pid, message); w.buffer(s.sessionKey)
            }
            41 -> { val s = matchmaking[r.u32()] ?: throw NexDecodeException("no such gathering"); s.encode(w) } // FindMatchmakeSessionByGatheringIdDetail
            else -> return null
        }
        return w.toByteArray()
    }

    /** NAT traversal: each target is asked to probe [probe] (InitiateProbe), so the two consoles punch through. */
    private fun probe(c: PrudpConnection, targets: List<String>, probe: String) {
        for (t in targets) {
            val url = StationUrl.parse(t)
            val target = url.int("RVCID")?.let { cid -> secure.connections().lastOrNull { it.cid == cid && it.connected } }
                ?: url.int("PID")?.let { byPid(it) }
            val pid = target?.pid
            log.i("nat", "$c asks ${pid ?: "?"} to probe $probe")
            if (target != null) secure.sendData(target, Rmc.request(3, nextCallId++, 2, NexWriter(h).string(probe).toByteArray()))
        }
    }

    companion object {
        const val PASSWORD = "nxredux-local"
        const val SECURE_PASSWORD = "nxredux-secure"
        const val SECURE_PID = 2
    }
}
