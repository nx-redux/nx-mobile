package com.nxredux.mobile.netplay

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

/** Two connected in-memory channels for handshake tests: bytes written on one end are read on the other. */
class PipeChannel private constructor(
    private val inbox: Channel<Byte>, private val outbox: Channel<Byte>, override val remoteAddress: String,
) : NetplayChannel {
    var closed = false; private set
    override suspend fun readLine(timeoutMs: Long): String {
        val sb = StringBuilder()
        while (true) {
            val b = receive(timeoutMs)
            if (b == '\n'.code.toByte()) return sb.toString().removeSuffix("\r")
            sb.append(b.toInt().toChar())   // fixtures are ASCII + 0x1F
        }
    }
    override suspend fun writeLine(line: String) {
        if (closed) throw NetplayIoException("closed")
        (line + "\n").encodeToByteArray().forEach { outbox.send(it) }
    }
    override suspend fun readBytes(into: ByteArray, offset: Int, length: Int, timeoutMs: Long) {
        for (i in 0 until length) into[offset + i] = receive(timeoutMs)
    }
    override suspend fun writeBytes(bytes: ByteArray, offset: Int, length: Int) {
        if (closed) throw NetplayIoException("closed")
        for (i in offset until offset + length) outbox.send(bytes[i])
    }
    /** The next byte; what was sent before the other end closed still arrives, as on a socket. */
    private suspend fun receive(timeoutMs: Long): Byte =
        (withTimeoutOrNull(timeoutMs) { inbox.receiveCatching() } ?: throw NetplayIoException("timeout")).getOrNull() ?: throw NetplayIoException("closed by the other end")
    override fun close() { closed = true; outbox.close() }
    companion object {
        /** [hostSees]: the host end's remoteAddress (the client); [clientSees]: the client end's (the host). */
        fun pair(hostSees: String = "10.0.0.2", clientSees: String = "10.0.0.1"): Pair<PipeChannel, PipeChannel> {
            val a = Channel<Byte>(Channel.UNLIMITED); val b = Channel<Byte>(Channel.UNLIMITED)
            return PipeChannel(a, b, hostSees) to PipeChannel(b, a, clientSees)
        }
    }
}
