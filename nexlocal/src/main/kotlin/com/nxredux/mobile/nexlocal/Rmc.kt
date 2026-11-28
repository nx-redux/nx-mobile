package com.nxredux.mobile.nexlocal

/** NEX result codes the server answers with. */
object NexResult {
    const val SUCCESS = 0x00010001
    const val CORE_NOT_IMPLEMENTED = 0x80010002.toInt()
    const val CORE_ACCESS_DENIED = 0x80010006.toInt()
    const val RV_INVALID_USERNAME = 0x80030064.toInt()
}

class RmcRequest(val protocol: Int, val callId: Int, val method: Int, val params: ByteArray)

object Rmc {
    /** A client's call; null for a response (to a call the server made, which nothing here waits on). */
    fun parseRequest(message: ByteArray): RmcRequest? {
        val r = NexReader(message)
        r.u32()
        val p = r.u8()
        val isRequest = p and 0x80 != 0
        val protocol = (p and 0x7F).let { if (it == 0x7F) r.u16() else it }
        if (!isRequest) return null
        return RmcRequest(protocol, r.u32(), r.u32(), r.rest())
    }

    fun success(protocol: Int, callId: Int, method: Int, data: ByteArray): ByteArray =
        frame(protocol, false) { u8(1); u32(callId); u32(method or 0x8000); bytes(data) }

    fun error(protocol: Int, callId: Int, code: Int): ByteArray =
        frame(protocol, false) { u8(0); u32(code); u32(callId) }

    fun request(protocol: Int, callId: Int, method: Int, params: ByteArray): ByteArray =
        frame(protocol, true) { u32(callId); u32(method); bytes(params) }

    private fun frame(protocol: Int, request: Boolean, body: NexWriter.() -> Unit): ByteArray {
        val inner = NexWriter().apply {
            if (protocol < 0x7F) u8(protocol or (if (request) 0x80 else 0)) else { u8(0x7F or (if (request) 0x80 else 0)); u16(protocol) }
            body()
        }.toByteArray()
        return NexWriter().u32(inner.size).bytes(inner).toByteArray()
    }
}

/** Names for the log: protocol id to name, and the method names worth reading in a trace. */
object NexNames {
    private val protocols = mapOf(
        3 to "NATTraversal", 10 to "Authentication", 11 to "Secure", 14 to "Notification", 18 to "Health", 19 to "Monitoring",
        21 to "MatchMaking", 50 to "MatchMakingExt", 109 to "MatchmakeExtension", 110 to "Utility", 112 to "Ranking",
        115 to "DataStore", 121 to "Subscriber",
    )
    fun protocol(id: Int) = protocols[id] ?: "Protocol$id"
}

/** The server's log: to stdout with the seconds since start, or to [sink] (level, tag, message), as the app's log. */
class Log(private val verbose: Boolean = true, private val sink: ((String, String, String) -> Unit)? = null) {
    private val start = System.currentTimeMillis()
    private fun line(level: String, tag: String, msg: String) {
        sink?.let { return it(level, tag, msg) }
        val t = (System.currentTimeMillis() - start) / 1000.0
        println("%8.3f %s %-8s %s".format(t, level, tag, msg))
    }
    fun d(tag: String, msg: String) { if (verbose) line("D", tag, msg) }
    fun i(tag: String, msg: String) = line("I", tag, msg)
    fun w(tag: String, msg: String) = line("W", tag, msg)
    fun e(tag: String, msg: String) = line("E", tag, msg)
}
