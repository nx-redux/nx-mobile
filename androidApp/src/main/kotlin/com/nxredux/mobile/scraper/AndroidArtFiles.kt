package com.nxredux.mobile.scraper

import android.content.Context
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.writeAtomically
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The Android games console's pictures at `filesDir/android-art/`, by package (the app id before `/`): the screenshot
 * `<package>.png`, the 2D box `<package>.box2d.png`, the 3D box `<package>.box3d.png`, the wheel `<package>.wheel.png`, the mix
 * `<package>.mix.png`, an empty `<package>.hero` while the screenshot is a SteamGridDB hero, and an empty
 * `<package>.mixsrc` while the mix was downloaded or picked rather than built. App-private: never
 * the home tree, which holds only ROM data. A stored one's ref is a `file://` uri (Coil's model) with the file's
 * version, `?v=<lastModified>`: a replaced picture gets a new ref, so Coil's memory cache (keyed by the uri) loads it
 * afresh and the console, compared by refs, is rebuilt. Coil opens the uri's path, without the query.
 */
class AndroidArtFiles(private val dir: File) : AndroidArtStore {
    constructor(context: Context) : this(File(context.applicationContext.filesDir, DIR))

    companion object {
        const val DIR = "android-art"
        private const val TAG = "AndroidArtFiles"
        private const val HERO = ".hero"
        private const val MIX_SOURCE = ".mixsrc"
        private val PACKAGE = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*")
        private fun suffix(slot: ArtSlot): String? = when (slot) {
            ArtSlot.SCREENSHOT -> ".png"
            ArtSlot.BOX_2D -> ".box2d.png"
            ArtSlot.BOX_3D -> ".box3d.png"
            ArtSlot.WHEEL -> ".wheel.png"
            ArtSlot.MIX -> ".mix.png"
            else -> null
        }
    }

    /** [appId]'s package, or null for an id whose package is not a package name (nothing outside [dir] is ever named). */
    private fun pkg(appId: String): String? = appId.substringBefore('/').takeIf { PACKAGE.matches(it) }

    /** [appId]'s file for [slot]; null for a slot the store has no picture for, or a bad id ([pkg]). */
    private fun file(appId: String, slot: ArtSlot): File? {
        val end = suffix(slot) ?: return null
        return pkg(appId)?.let { File(dir, it + end) }
    }

    private fun heroFile(appId: String): File? = pkg(appId)?.let { File(dir, it + HERO) }

    private fun mixSourceFile(appId: String): File? = pkg(appId)?.let { File(dir, it + MIX_SOURCE) }

    /** Sets or clears [mark] (an empty file); a failure is logged and leaves it as it was. */
    private fun setMark(mark: File?, on: Boolean) {
        mark ?: return
        runCatching { if (on) mark.createNewFile() else mark.delete() }
            .onFailure { NxLog.w(TAG, "mark failed (${it::class.java.simpleName})") }
    }

    override fun art(appId: String, slot: ArtSlot): ContentRef? =
        file(appId, slot)?.takeIf { it.isFile }?.let { ContentRef("file://${it.absolutePath}?v=${it.lastModified()}") }

    override fun heroShot(appId: String): Boolean = heroFile(appId)?.isFile == true

    override fun fetchedMix(appId: String): Boolean = mixSourceFile(appId)?.isFile == true

    override suspend fun write(appId: String, slot: ArtSlot, bytes: ByteArray, hero: Boolean, fetched: Boolean): ContentRef? = withContext(Dispatchers.IO) {
        val f = file(appId, slot) ?: return@withContext null
        runCatching { f.writeAtomically(bytes) }
            .onFailure { NxLog.w(TAG, "write failed (${it::class.java.simpleName})") }
            .getOrNull() ?: return@withContext null
        if (slot == ArtSlot.SCREENSHOT) setMark(heroFile(appId), hero)
        if (slot == ArtSlot.MIX) setMark(mixSourceFile(appId), fetched)
        art(appId, slot)
    }

    override suspend fun delete(appId: String, slot: ArtSlot): Boolean = withContext(Dispatchers.IO) {
        val f = file(appId, slot) ?: return@withContext false
        val gone = runCatching { !f.exists() || f.delete() }.getOrDefault(false)
        if (!gone) NxLog.w(TAG, "delete failed")
        else when (slot) {
            ArtSlot.SCREENSHOT -> setMark(heroFile(appId), false)
            ArtSlot.MIX -> setMark(mixSourceFile(appId), false)
            else -> {}
        }
        gone
    }

    override suspend fun read(appId: String, slot: ArtSlot): ByteArray? = withContext(Dispatchers.IO) {
        val f = file(appId, slot)?.takeIf { it.isFile } ?: return@withContext null
        runCatching { f.readBytes() }.onFailure { NxLog.w(TAG, "read failed (${it::class.java.simpleName})") }.getOrNull()
    }

    /**
     * Deletes every file in [dir] (marks, and a temp file left by an interrupted write, too); counts only the
     * pictures deleted (`.png`: screenshots, boxes, wheels and mixes).
     */
    override suspend fun deleteAll(): Int = withContext(Dispatchers.IO) {
        val files = dir.listFiles().orEmpty().filter { it.isFile }
        files.count { f ->
            val gone = runCatching { f.delete() }.getOrDefault(false)
            if (!gone) NxLog.w(TAG, "delete failed")
            gone && f.name.endsWith(".png")
        }
    }
}
