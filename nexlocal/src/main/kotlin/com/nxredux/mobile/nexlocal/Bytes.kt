package com.nxredux.mobile.nexlocal

import java.io.ByteArrayOutputStream

/** NEX's little-endian stream encoding. [structHeaders]: NEX 3.5 and later put a version and a length before every structure. */
class NexWriter(private val structHeaders: Boolean = true) {
    private val out = ByteArrayOutputStream()

    fun u8(v: Int) = apply { out.write(v and 0xFF) }
    fun bool(v: Boolean) = u8(if (v) 1 else 0)
    fun u16(v: Int) = apply { u8(v); u8(v ushr 8) }
    fun u32(v: Int) = apply { u16(v); u16(v ushr 16) }
    fun u32(v: Long) = u32(v.toInt())
    fun u64(v: Long) = apply { u32(v.toInt()); u32((v ushr 32).toInt()) }
    fun bytes(b: ByteArray) = apply { out.write(b) }

    fun string(s: String) = apply {
        val b = s.toByteArray(Charsets.UTF_8)
        u16(b.size + 1); bytes(b); u8(0)
    }

    fun buffer(b: ByteArray) = apply { u32(b.size); bytes(b) }
    fun qbuffer(b: ByteArray) = apply { u16(b.size); bytes(b) }
    fun result(code: Int) = u32(code)
    fun pid(p: Int) = u32(p)
    fun dateTime(v: Long) = u64(v)

    fun <T> list(items: List<T>, each: NexWriter.(T) -> Unit) = apply {
        u32(items.size); items.forEach { each(it) }
    }

    /** A structure of [version]; [body] writes its fields. */
    fun struct(version: Int = 0, body: NexWriter.() -> Unit) = apply {
        val inner = NexWriter(structHeaders).apply(body).toByteArray()
        if (structHeaders) { u8(version); u32(inner.size) }
        bytes(inner)
    }

    /** AnyDataHolder: the type name and the object, here already encoded (its structures with their headers). */
    fun anyData(typeName: String, data: ByteArray) = apply {
        string(typeName); u32(data.size + 4); u32(data.size); bytes(data)
    }

    fun toByteArray(): ByteArray = out.toByteArray()
    val size: Int get() = out.size()
}

class NexReader(private val data: ByteArray, private var pos: Int = 0, private val end: Int = data.size, val structHeaders: Boolean = true) {
    val remaining: Int get() = end - pos
    val position: Int get() = pos

    private fun need(n: Int) { if (pos + n > end) throw NexDecodeException("need $n bytes at $pos, have ${end - pos}") }

    fun u8(): Int { need(1); return data[pos++].toInt() and 0xFF }
    fun bool(): Boolean = u8() != 0
    fun u16(): Int = u8() or (u8() shl 8)
    fun u32(): Int = u16() or (u16() shl 16)
    fun u32L(): Long = u32().toLong() and 0xFFFFFFFFL
    fun u64(): Long = u32L() or (u32L() shl 32)
    fun bytes(n: Int): ByteArray { need(n); return data.copyOfRange(pos, pos + n).also { pos += n } }
    fun rest(): ByteArray = bytes(remaining)
    fun copyRange(from: Int, to: Int): ByteArray = data.copyOfRange(from, to)

    fun string(): String {
        val n = u16()
        if (n == 0) return ""
        val b = bytes(n)
        val len = if (b.last() == 0.toByte()) n - 1 else n
        return String(b, 0, len, Charsets.UTF_8)
    }

    fun buffer(): ByteArray = bytes(u32())
    fun qbuffer(): ByteArray = bytes(u16())
    fun pid(): Int = u32()

    /** A count the message cannot hold (every item takes a byte at least) is refused before anything is allocated. */
    fun <T> list(each: NexReader.() -> T): List<T> {
        val n = u32()
        require(n in 0..remaining) { "list of $n items in $remaining bytes" }
        return List(n) { each() }
    }

    /** A structure: [body] reads its fields from a reader bounded by its length; fields it leaves unread are skipped. */
    fun <T> struct(body: NexReader.(version: Int) -> T): T {
        if (!structHeaders) return body(0)
        val version = u8()
        val len = u32()
        need(len)
        val inner = NexReader(data, pos, pos + len, structHeaders)
        val v = inner.body(version)
        pos += len
        return v
    }

    /** A structure's raw content (header dropped). */
    fun structRaw(): Pair<Int, ByteArray> = if (structHeaders) u8() to bytes(u32()) else 0 to rest()

    /** AnyDataHolder: the type name and the object bytes. */
    fun anyData(): Pair<String, ByteArray> {
        val name = string()
        u32()
        val len = u32()
        return name to bytes(len)
    }
}

class NexDecodeException(message: String) : Exception(message)

fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }

/** NEX's DateTime bit fields. */
fun nexDateTime(t: java.time.ZonedDateTime = java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC)): Long =
    (t.second.toLong()) or (t.minute.toLong() shl 6) or (t.hour.toLong() shl 12) or (t.dayOfMonth.toLong() shl 17) or
        (t.monthValue.toLong() shl 22) or (t.year.toLong() shl 26)
