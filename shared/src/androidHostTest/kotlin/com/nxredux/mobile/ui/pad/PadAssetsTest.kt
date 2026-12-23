package com.nxredux.mobile.ui.pad

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** [padPixels] against the bundled pictures themselves, read from their WebP headers. */
class PadAssetsTest {
    private val drawables = File("src/commonMain/composeResources/drawable")

    @Test fun everyBundledPadHasItsRealPixelSize() {
        val files = drawables.listFiles { f -> f.name.startsWith("menu_pad_") && f.name.endsWith(".webp") }.orEmpty()
        assertTrue(files.isNotEmpty(), "no pads under ${drawables.absolutePath}")
        val real = files.associate { it.name.removePrefix("menu_pad_").removeSuffix(".webp") to webpPixels(it.readBytes()) }
        assertEquals(real.keys.sorted(), padPixels.keys.sorted(), "pads bundled vs pads in the table")
        for ((name, size) in real) assertEquals(size, padPixels[name], name)
    }

    /** A WebP's canvas size from its first chunk (VP8X, VP8L or VP8). */
    private fun webpPixels(b: ByteArray): PadPixels {
        fun u(i: Int) = b[i].toInt() and 0xff
        fun le(i: Int, n: Int) = (0 until n).sumOf { u(i + it) shl (8 * it) }
        assertEquals("RIFF", String(b, 0, 4)); assertEquals("WEBP", String(b, 8, 4))
        return when (String(b, 12, 4)) {
            "VP8X" -> PadPixels(1 + le(24, 3), 1 + le(27, 3))
            "VP8L" -> le(21, 4).let { PadPixels((it and 0x3fff) + 1, ((it shr 14) and 0x3fff) + 1) }
            "VP8 " -> PadPixels(le(26, 2) and 0x3fff, le(28, 2) and 0x3fff)
            else -> error("not a still WebP")
        }
    }
}
