package com.nxredux.mobile.library.disc

import com.nxredux.mobile.runner.PspSerial
import com.nxredux.mobile.storage.Bytes

/** A `.pbp` (EBOOT): the PSP's package, which also holds PS1 discs. Its header lists where each part starts. */
object Pbp {
    private const val HEADER = 0x28
    private const val MAX_SFO = 64 * 1024

    /**
     * Whether it holds PS1 discs: its PARAM.SFO's CATEGORY is ME, or its DATA.PSAR starts as one disc's or a multi-disc
     * set's does. [read]: (offset, length) to bytes, short past the end, null on a failed read. Null when it cannot tell.
     */
    suspend fun isPs1(read: suspend (Long, Int) -> ByteArray?): Boolean? {
        val head = read(0, HEADER)?.takeIf { it.size == HEADER } ?: return null
        if (head[0].toInt() != 0 || !Bytes.startsWithAscii(head, "PBP", at = 1)) return null
        val psar = read(Bytes.le32(head, 0x24), 16) ?: return null
        if (Bytes.startsWithAscii(psar, "PSISOIMG0000") || Bytes.startsWithAscii(psar, "PSTITLEIMG000000")) return true
        val sfoAt = Bytes.le32(head, 0x08)
        val sfoSize = Bytes.le32(head, 0x0C) - sfoAt
        if (sfoSize !in 1..MAX_SFO) return false
        val sfo = read(sfoAt, sfoSize.toInt()) ?: return null
        return PspSerial.sfoString(sfo, "CATEGORY") == "ME"
    }
}
