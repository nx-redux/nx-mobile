package com.nxredux.mobile.scraper

import android.content.Context
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.writeAtomically
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * The Change art option previews at `filesDir/art-options/<sha1 of the key>`, app-private: never the home tree. A stored
 * one's ref is a versioned `file://` uri (`?v=<lastModified>`), as [AndroidArtFiles] gives, so Coil loads a rewritten
 * preview afresh. A key is hashed, so no key can name a file outside [dir].
 */
class AndroidArtOptionCache(
    private val dir: File,
    private val now: () -> Long = System::currentTimeMillis,
    private val maxBytes: Long = ArtOptionCachePolicy.MAX_BYTES,
) : ArtOptionCache {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, DIR))

    /** The bytes held, counted from the folder once and then kept up to date, so a write needn't list it; -1 until counted. */
    private var tracked = -1L
    private val lock = Any()

    companion object {
        const val DIR = "art-options"
        private const val TAG = "AndroidArtOptionCache"
    }

    private fun file(key: String): File {
        val hex = MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, hex)
    }

    override fun ref(key: String): ContentRef? =
        file(key).takeIf { it.isFile }?.let { shown(it); ContentRef("file://${it.absolutePath}?v=${it.lastModified()}") }

    /** The file's modified time is its last-shown time: renewed at most daily, so the uri version it feeds stays steady. */
    private fun shown(f: File) {
        val t = now()
        if (ArtOptionCachePolicy.dueTouch(f.lastModified(), t)) runCatching { f.setLastModified(t) }
    }

    override suspend fun read(key: String): ByteArray? = withContext(Dispatchers.IO) {
        val f = file(key)
        if (!f.isFile) return@withContext null
        shown(f)
        runCatching { f.readBytes() }
            .onFailure { NxLog.w(TAG, "read failed (${it::class.java.simpleName})") }
            .getOrNull()
    }

    override suspend fun write(key: String, bytes: ByteArray): ContentRef? = withContext(Dispatchers.IO) {
        val f = file(key)
        val before = if (f.isFile) f.length() else 0L
        runCatching { f.writeAtomically(bytes) }
            .onFailure { NxLog.w(TAG, "write failed (${it::class.java.simpleName})") }
            .getOrNull() ?: return@withContext null
        val over = synchronized(lock) {
            if (tracked < 0) tracked = listed().sumOf { it.length() } else tracked += f.length() - before
            tracked > maxBytes
        }
        if (over) trim()
        ref(key)
    }

    private fun listed(): List<File> = dir.listFiles().orEmpty().filter { it.isFile }

    /** Deletes the previews unseen for the policy's age, then the longest unseen while over the cap. Blocking: off the main thread. */
    fun trim() {
        synchronized(lock) {
            val files = listed()
            val doomed = ArtOptionCachePolicy.evict(files.map { ArtOptionCachePolicy.Entry(it.name, it.length(), it.lastModified()) }, now(), maxBytes)
                .toSet()
            for (f in files) if (f.name in doomed && !runCatching { f.delete() }.getOrDefault(false)) NxLog.w(TAG, "delete failed")
            tracked = listed().sumOf { it.length() }
        }
    }

    override suspend fun size(): Long = withContext(Dispatchers.IO) {
        listed().sumOf { it.length() }
    }

    override suspend fun remove(keys: Collection<String>) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            keys.forEach { k ->
                val f = file(k)
                val len = f.length()
                if (!f.exists()) return@forEach
                if (runCatching { f.delete() }.getOrDefault(false)) { if (tracked >= 0) tracked -= len } else NxLog.w(TAG, "delete failed")
            }
        }
    }

    /** Deletes every file in [dir] (a temp file left by an interrupted write too); returns the bytes freed. */
    override suspend fun clear(): Long = withContext(Dispatchers.IO) {
        synchronized(lock) {
            var freed = 0L
            for (f in listed()) {
                val len = f.length()
                if (runCatching { f.delete() }.getOrDefault(false)) freed += len else NxLog.w(TAG, "delete failed")
            }
            tracked = listed().sumOf { it.length() }
            freed
        }
    }
}
