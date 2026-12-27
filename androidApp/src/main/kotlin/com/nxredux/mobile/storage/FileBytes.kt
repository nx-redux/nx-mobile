package com.nxredux.mobile.storage

import java.io.InputStream

private const val BLOCK = 64 * 1024

/** True when [x] and [y] hold the same bytes to their ends. */
internal fun sameBytes(x: InputStream, y: InputStream): Boolean {
    val p = ByteArray(BLOCK)
    val q = ByteArray(BLOCK)
    while (true) {
        val n = readBlock(x, p)
        if (n != readBlock(y, q)) return false
        if (n == 0) return true
        for (i in 0 until n) if (p[i] != q[i]) return false
    }
}

/** Fills [buf] from [input] as far as it goes: the bytes read, short only at the end. */
internal fun readBlock(input: InputStream, buf: ByteArray): Int {
    var n = 0
    while (n < buf.size) {
        val r = input.read(buf, n, buf.size - n)
        if (r < 0) break
        n += r
    }
    return n
}
