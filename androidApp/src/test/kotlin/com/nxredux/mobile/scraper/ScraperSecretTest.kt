package com.nxredux.mobile.scraper

import com.nxredux.mobile.BuildConfig
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScraperSecretTest {
    /**
     * build.gradle.kts's encodedSecret, written out again (SHA-256("nx-mobile/<name>/<value>") as the repeated XOR key)
     * and never through [ScraperSecret], so a decoder that drifts from it fails here.
     */
    private fun encode(name: String, value: String): Pair<ByteArray, ByteArray> {
        val plain = value.toByteArray(Charsets.UTF_8)
        if (plain.isEmpty()) return ByteArray(0) to ByteArray(0)
        val key = MessageDigest.getInstance("SHA-256").digest("nx-mobile/$name/$value".toByteArray(Charsets.UTF_8))
        return ByteArray(plain.size) { i -> (plain[i].toInt() xor key[i % key.size].toInt()).toByte() } to key
    }

    /** The build script's own encoder against the app's decoder: the vector's plain text is public, its bytes are not ours. */
    @Test fun decodesTheBuildScriptsVector() {
        val plain = "nx-mobile secret vector: ünïcödé ✓ 日本 0123456789"
        assertTrue("the vector must be longer than the key", BuildConfig.SECRET_VECTOR_ENC.size > BuildConfig.SECRET_VECTOR_KEY.size)
        assertEquals(plain, ScraperSecret.decode(BuildConfig.SECRET_VECTOR_ENC, BuildConfig.SECRET_VECTOR_KEY))
        val (enc, key) = encode("SECRET_VECTOR", plain)
        assertArrayEquals(enc, BuildConfig.SECRET_VECTOR_ENC)
        assertArrayEquals(key, BuildConfig.SECRET_VECTOR_KEY)
    }

    @Test fun decodeOfEncodeIsTheValue() {
        for (value in listOf("a", "ZZtestSecretZZ", "p@ss\"w\\rd with spaces", "ünïcödé ✓ 日本", "x".repeat(100))) {
            val (enc, key) = encode("SS_DEV_PASSWORD", value)
            assertEquals(value, ScraperSecret.decode(enc, key))
            assertFalse("plain bytes must not survive", enc.contentEquals(value.toByteArray(Charsets.UTF_8)))
        }
    }

    @Test fun emptySecretIsEmpty() {
        val (enc, key) = encode("SS_DEV_ID", "")
        assertEquals(0, enc.size)
        assertEquals("", ScraperSecret.decode(enc, key))
        assertEquals("", ScraperSecret.decode(ByteArray(0), ByteArray(0)))
    }

    @Test fun xorIsItsOwnInverse() {
        val data = ByteArray(70) { it.toByte() }
        val key = byteArrayOf(-1, 0, 90, 127, -128)
        assertArrayEquals(data, ScraperSecret.xor(ScraperSecret.xor(data, key), key))
    }

    @Test fun buildConfigFieldsAreWellFormed() {
        for ((enc, key) in listOf(
            BuildConfig.SS_DEV_ID_ENC to BuildConfig.SS_DEV_ID_KEY,
            BuildConfig.SS_DEV_PASSWORD_ENC to BuildConfig.SS_DEV_PASSWORD_KEY,
        )) {
            assertTrue(if (enc.isEmpty()) key.isEmpty() else key.size == 32)
            assertEquals(enc.size, ScraperSecret.decode(enc, key).toByteArray(Charsets.UTF_8).size)
        }
    }
}
