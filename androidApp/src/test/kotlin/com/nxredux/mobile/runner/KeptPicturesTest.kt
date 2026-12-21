package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeptPicturesTest {
    private val decoded = ArrayList<String>()
    private val pictures = KeptPictures { name -> decoded += name; name.takeIf { it != "missing" }?.let { "picture of $it" } }

    @Test fun aKeptPictureIsDecodedOnce() {
        repeat(3) { assertEquals("picture of portrait", pictures["portrait"]) }
        assertEquals(listOf("portrait"), decoded)
    }

    @Test fun onlyTheNamedPicturesStay() {
        pictures["portrait"]; pictures["parts"]
        pictures["landscape"]
        pictures.keepOnly(listOf("landscape", "parts"))
        decoded.clear()
        pictures["parts"]; pictures["landscape"]
        assertEquals(emptyList<String>(), decoded)
        pictures["portrait"]
        assertEquals(listOf("portrait"), decoded)
    }

    @Test fun aPictureThatCannotBeDecodedIsAskedForAgain() {
        assertNull(pictures["missing"])
        assertNull(pictures["missing"])
        assertEquals(listOf("missing", "missing"), decoded)
    }
}
