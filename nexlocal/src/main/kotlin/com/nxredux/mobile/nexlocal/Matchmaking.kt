package com.nxredux.mobile.nexlocal

import java.security.SecureRandom

/** Gathering + MatchmakeSession (NEX 3.5 layout); fields past the known ones are kept as they came ([tail]). */
class MatchmakeSession(
    var id: Int = 0,
    var owner: Int = 0,
    var host: Int = 0,
    var minParticipants: Int = 0,
    var maxParticipants: Int = 0,
    var participationPolicy: Int = 0,
    var policyArgument: Int = 0,
    var flags: Int = 0,
    var state: Int = 0,
    var description: String = "",
    var gameMode: Int = 0,
    var attribs: List<Int> = emptyList(),
    var openParticipation: Boolean = true,
    var systemType: Int = 0,
    var applicationBuffer: ByteArray = ByteArray(0),
    var progressScore: Int = 0,
    var sessionKey: ByteArray = ByteArray(0),
    var option0: Int = 0,
    var tail: ByteArray = ByteArray(0),
    var gatheringVersion: Int = 0,
    var sessionVersion: Int = 0,
) {
    val participants = LinkedHashSet<Int>()

    /** The two structures as they follow each other (a Data<Gathering> holds them, a Detail call returns them bare). */
    fun encode(w: NexWriter) {
        w.struct(gatheringVersion) {
            u32(id); pid(owner); pid(host); u16(minParticipants); u16(maxParticipants)
            u32(participationPolicy); u32(policyArgument); u32(flags); u32(state); string(description)
        }
        w.struct(sessionVersion) {
            u32(gameMode); list(attribs) { u32(it) }; bool(openParticipation); u32(systemType); buffer(applicationBuffer)
            u32(participants.size); u8(progressScore); buffer(sessionKey); u32(option0); bytes(tail)
        }
    }

    fun encodeAny(structHeaders: Boolean): ByteArray {
        val inner = NexWriter(structHeaders).also { encode(it) }.toByteArray()
        return NexWriter(structHeaders).anyData("MatchmakeSession", inner).toByteArray()
    }

    override fun toString() =
        "gid=$id owner=$owner host=$host mode=$gameMode type=$systemType ${participants.size}/$maxParticipants open=$openParticipation attribs=$attribs"

    companion object {
        /** A Data<Gathering> the client sent; null for another gathering type. */
        fun decodeAny(typeName: String, data: ByteArray, structHeaders: Boolean): MatchmakeSession? {
            if (typeName != "MatchmakeSession") return null
            val s = MatchmakeSession()
            val r = NexReader(data, structHeaders = structHeaders)
            r.struct { v ->
                s.gatheringVersion = v
                s.id = u32(); s.owner = pid(); s.host = pid(); s.minParticipants = u16(); s.maxParticipants = u16()
                s.participationPolicy = u32(); s.policyArgument = u32(); s.flags = u32(); s.state = u32(); s.description = string()
            }
            r.struct { v ->
                s.sessionVersion = v
                s.gameMode = u32(); s.attribs = list { u32() }; s.openParticipation = bool(); s.systemType = u32()
                s.applicationBuffer = buffer(); u32()
                if (remaining > 0) s.progressScore = u8()
                if (remaining > 0) s.sessionKey = buffer()
                if (remaining > 0) s.option0 = u32()
                s.tail = rest()
            }
            return s
        }
    }
}

/** The sessions of one game server. [notify] sends a NotificationEvent to a player. */
class Matchmaking(private val log: Log, private val notify: (toPid: Int, type: Int, source: Int, p1: Int, p2: Int, str: String, p3: Int) -> Unit) {
    private val sessions = LinkedHashMap<Int, MatchmakeSession>()
    private var nextGid = 0x100
    private val random = SecureRandom()

    operator fun get(gid: Int): MatchmakeSession? = sessions[gid]

    fun create(pid: Int, template: MatchmakeSession): MatchmakeSession {
        template.id = nextGid++
        template.owner = pid
        template.host = pid
        template.sessionKey = ByteArray(32).also { random.nextBytes(it) }
        template.openParticipation = true
        sessions[template.id] = template
        log.i("match", "created $template")
        return template
    }

    /** An open session with room that matches [wanted]'s game mode and type, or a new one from it. */
    fun autoMatchmake(pid: Int, wanted: MatchmakeSession, message: String): MatchmakeSession {
        val found = sessions.values.firstOrNull {
            it.openParticipation && pid !in it.participants && it.participants.size < it.maxParticipants &&
                it.gameMode == wanted.gameMode && it.systemType == wanted.systemType
        }
        log.i("match", "auto-matchmake pid=$pid mode=${wanted.gameMode} type=${wanted.systemType} attribs=${wanted.attribs}: " +
            (found?.let { "joins gid=${it.id}" } ?: "creates"))
        val s = found ?: create(pid, wanted)
        join(s, pid, message)
        return s
    }

    fun join(s: MatchmakeSession, pid: Int, message: String) {
        if (!s.participants.add(pid)) return
        log.i("match", "pid=$pid joined $s")
        if (s.owner != pid) notify(s.owner, 3001, pid, s.id, pid, message, s.participants.size)
    }

    fun leave(gid: Int, pid: Int, disconnected: Boolean, message: String = "") {
        val s = sessions[gid] ?: return
        if (!s.participants.remove(pid)) return
        log.i("match", "pid=$pid left gid=$gid${if (disconnected) " (disconnected)" else ""}")
        if (s.participants.isEmpty()) { sessions.remove(gid); log.i("match", "gid=$gid closed"); return }
        if (s.owner == pid) {
            if (s.flags and 0x10 == 0) {
                sessions.remove(gid)
                s.participants.forEach { notify(it, 109000, pid, gid, 0, "", 0) }
                log.i("match", "gid=$gid closed with its owner")
                return
            }
            val next = s.participants.first()
            s.owner = next
            s.participants.forEach { notify(it, 4000, pid, gid, next, "", 0) }
        } else {
            notify(s.owner, if (disconnected) 3007 else 3008, pid, gid, pid, message, 0)
        }
        if (s.host == pid) s.host = s.owner
    }

    fun leaveAll(pid: Int) = sessions.values.filter { pid in it.participants }.map { it.id }.forEach { leave(it, pid, true) }

    fun remove(gid: Int) { sessions.remove(gid) }

    /** The session [pid] plays in, if any (a friend's, for joining it). */
    fun sessionOf(pid: Int): MatchmakeSession? = sessions.values.lastOrNull { pid in it.participants }
}
