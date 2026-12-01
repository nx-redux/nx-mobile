package com.nxredux.mobile.ui.nx

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The menu skin's memory rules: one pack kept, only the pictures one window draws, and no picture past the cap. */
class SkinPicturesTest {
    @Test
    fun aPackAskedAgainIsNotBuiltAgain() {
        val built = mutableListOf<String>()
        val slot = SkinPackSlot { id: String -> built += id; "pack $id" }
        assertEquals("pack carbon", slot["carbon"])
        assertEquals("pack carbon", slot["carbon"])
        assertEquals(listOf("carbon"), built)
    }

    @Test
    fun anotherPackLetsTheKeptOneGo() {
        val built = mutableListOf<String>()
        val slot = SkinPackSlot { id: String -> built += id; "pack $id" }
        slot["carbon"]; slot["onyx"]; slot["carbon"]
        assertEquals(listOf("carbon", "onyx", "carbon"), built)
    }

    @Test
    fun anUnreadablePackIsAskedOnceWhileKept() {
        var builds = 0
        val slot = SkinPackSlot { _: String -> builds++; null }
        assertNull(slot["broken"]); assertNull(slot["broken"])
        assertEquals(1, builds)
    }

    @Test
    fun aPictureIsDecodedOnceWhileKept() {
        val loads = mutableListOf<String>()
        val pictures = SkinPictures { name: String -> loads += name; "bitmap $name" }
        assertEquals("bitmap parts", pictures["parts"])
        assertEquals("bitmap parts", pictures["parts"])
        assertEquals(listOf("parts"), loads)
    }

    @Test
    fun keepingOneWindowsPicturesDropsTheOtherOrientation() {
        val loads = mutableListOf<String>()
        val pictures = SkinPictures { name: String -> loads += name; name }
        pictures["portrait"]; pictures["parts"]
        pictures["landscape"]; pictures["parts"]
        pictures.keepOnly(setOf("landscape", "parts"))
        pictures["landscape"]; pictures["parts"]
        assertEquals(listOf("portrait", "parts", "landscape"), loads)
        pictures["portrait"]
        assertEquals(listOf("portrait", "parts", "landscape", "portrait"), loads)
    }

    @Test
    fun keepingNothingDropsEveryPicture() {
        val loads = mutableListOf<String>()
        val pictures = SkinPictures { name: String -> loads += name; name }
        pictures["portrait"]; pictures["parts"]
        pictures.keepOnly(emptySet())
        pictures["parts"]
        assertEquals(listOf("portrait", "parts", "parts"), loads)
    }

    @Test
    fun anUnreadablePictureIsAskedOnceWhileKept() {
        var loads = 0
        val pictures = SkinPictures { _: String -> loads++; null }
        assertNull(pictures["missing"]); assertNull(pictures["missing"])
        assertEquals(1, loads)
    }

    @Test
    fun theCapTakesTheLargestBoardAndRefusesFourTimesIt() {
        assertTrue(skinPictureFits(1848, 3024))
        assertFalse(skinPictureFits(1848 * 2, 3024 * 2))
    }

    @Test
    fun theCapRefusesAPictureWithNoSize() {
        assertFalse(skinPictureFits(-1, -1))   // the platform's size for a header it cannot read
        assertFalse(skinPictureFits(0, 1700))
        assertFalse(skinPictureFits(900, 0))
    }

    @Test
    fun theCapCountsSizesPastWhatAnIntHolds() {
        assertFalse(skinPictureFits(65536, 65536))   // 4 * 2^32 bytes: wraps to 0 in Int arithmetic
        assertFalse(skinPictureFits(Int.MAX_VALUE, Int.MAX_VALUE))
    }

    @Test
    fun everyShippedPackPictureFitsTheCap() {
        val skins = File("../androidApp/src/main/assets/skins").listFiles()!!.filter { it.isDirectory }
        assertTrue(skins.isNotEmpty())
        for (pack in skins) for (picture in pack.listFiles()!!.filter { it.extension == "webp" }) {
            val (w, h) = webpSize(picture)
            assertTrue(skinPictureFits(w, h), "${pack.name}/${picture.name} is ${w}x$h")
        }
    }

    /** A WebP's canvas size from its header (the extended, lossy and lossless forms). */
    private fun webpSize(file: File): Pair<Int, Int> {
        val b = file.inputStream().use { it.readNBytes(30) }
        fun u(i: Int) = b[i].toInt() and 0xFF
        return when (String(b, 12, 4, Charsets.US_ASCII)) {
            "VP8X" -> (1 + (u(24) or (u(25) shl 8) or (u(26) shl 16))) to (1 + (u(27) or (u(28) shl 8) or (u(29) shl 16)))
            "VP8 " -> ((u(26) or (u(27) shl 8)) and 0x3FFF) to ((u(28) or (u(29) shl 8)) and 0x3FFF)
            "VP8L" -> {
                val v = u(21) or (u(22) shl 8) or (u(23) shl 16) or (u(24) shl 24)
                ((v and 0x3FFF) + 1) to (((v shr 14) and 0x3FFF) + 1)
            }
            else -> error("${file.name}: not a WebP")
        }
    }
}
