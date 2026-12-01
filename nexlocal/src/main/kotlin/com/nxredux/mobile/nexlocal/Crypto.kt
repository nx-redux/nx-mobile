package com.nxredux.mobile.nexlocal

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** RC4 as one running stream: every call continues where the last stopped, as PRUDP's per-direction streams do. */
class Rc4(key: ByteArray) {
    private val s = IntArray(256) { it }
    private var i = 0
    private var j = 0

    init {
        var k = 0
        for (n in 0 until 256) {
            k = (k + s[n] + (key[n % key.size].toInt() and 0xFF)) and 0xFF
            val t = s[n]; s[n] = s[k]; s[k] = t
        }
    }

    fun crypt(data: ByteArray): ByteArray {
        val out = ByteArray(data.size)
        for (n in data.indices) {
            i = (i + 1) and 0xFF
            j = (j + s[i]) and 0xFF
            val t = s[i]; s[i] = s[j]; s[j] = t
            out[n] = (data[n].toInt() xor s[(s[i] + s[j]) and 0xFF]).toByte()
        }
        return out
    }
}

fun md5(vararg parts: ByteArray): ByteArray = MessageDigest.getInstance("MD5").run { parts.forEach { update(it) }; digest() }

fun hmacMd5(key: ByteArray, vararg parts: ByteArray): ByteArray =
    Mac.getInstance("HmacMD5").run { init(SecretKeySpec(key, "HmacMD5")); parts.forEach { update(it) }; doFinal() }

/** Kerberos on 3DS / Wii U servers: the password MD5-hashed 65000 + pid % 1024 times. */
fun kerberosKey(password: String, pid: Int): ByteArray {
    var key = password.toByteArray(Charsets.UTF_8)
    repeat(65000 + (pid.toLong() and 0xFFFFFFFFL).rem(1024).toInt()) { key = md5(key) }
    return key
}

/** NEX's Kerberos encryption: RC4, then the HMAC-MD5 of the encrypted data appended. */
fun kerberosEncrypt(key: ByteArray, data: ByteArray): ByteArray {
    val enc = Rc4(key).crypt(data)
    return enc + hmacMd5(key, enc)
}

/** The reverse of [kerberosEncrypt]; null when the HMAC does not match. */
fun kerberosDecrypt(key: ByteArray, data: ByteArray): ByteArray? {
    if (data.size < 16) return null
    val enc = data.copyOfRange(0, data.size - 16)
    val mac = data.copyOfRange(data.size - 16, data.size)
    if (!MessageDigest.isEqual(mac, hmacMd5(key, enc))) return null
    return Rc4(key).crypt(enc)
}
