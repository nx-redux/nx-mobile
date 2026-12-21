package com.nxredux.mobile.scraper

import android.content.Context
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.NxStorage
import com.nxredux.mobile.runner.writeAtomically
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The Android games console's pictures at `filesDir/android-art/`, by package (the app id before `/`): the screenshot
 * `<package>.png`, the 2D box `<package>.box2d.png`, the wheel `<package>.wheel.png`, the app-built mix
 * `<package>.mix.png`, SteamGridDB's square, landscape, portrait and hero art `<package>.square.png`, `.landscape.png`,
 * `.portrait.png` and `.hero.png`, and an empty `<package>.hero` while the screenshot is a SteamGridDB hero; the info files in
 * [infoDir] as `<package>.json`. Used only without a home tree ([HomeAndroidArt], which moves them in once there is
 * one). A stored one's ref is a `file://` uri (Coil's model) with the file's version, `?v=<lastModified>`: a replaced
 * picture gets a new ref, so Coil's memory cache (keyed by the uri) loads it afresh and the console, compared by refs,
 * is rebuilt. Coil opens the uri's path, without the query.
 */
class AndroidArtFiles(
    private val dir: File, private val infoDir: File,
    /** A package is installed: tells which app a file name read more than one way belongs to ([stored]). */
    private val installed: (String) -> Boolean = { false },
) : PrivateAndroidArt {
    constructor(context: Context) : this(
        File(context.applicationContext.filesDir, DIR), File(NxStorage.root(context.applicationContext), INFO_DIR),
        context.applicationContext.packageManager.let { pm -> { pkg: String -> runCatching { pm.getApplicationInfo(pkg, 0) }.isSuccess } },
    )

    companion object {
        const val DIR = "android-art"
        /**
         * The info files' folder without a home tree, beside the artwork job's
         * ([com.nxredux.mobile.storage.AndroidPrivateFiles]).
         */
        const val INFO_DIR = ".userdata/android/" + ScrapeEngine.ANDROID_INFO_DIR
        private const val INFO = ".json"
        /** [writeAtomically]'s temp files, left by a write the process did not live to finish. */
        private val TEMP = Regex(".*\\.[0-9a-f]+\\.tmp")
        private const val TAG = "AndroidArtFiles"
        private const val HERO = ".hero"
        private val PACKAGE = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*")
        private fun suffix(slot: ArtSlot): String? = when (slot) {
            ArtSlot.SCREENSHOT -> ".png"
            ArtSlot.BOX_3D -> ".boxart.png"
            ArtSlot.BOX_2D -> ".box2d.png"
            ArtSlot.WHEEL -> ".wheel.png"
            ArtSlot.MIX -> ".mix.png"
            ArtSlot.SQUARE -> ".square.png"
            ArtSlot.LANDSCAPE -> ".landscape.png"
            ArtSlot.PORTRAIT -> ".portrait.png"
            ArtSlot.HERO -> ".hero.png"
            else -> null
        }
        /** The longest suffix first, so `.box2d.png` is never read as a screenshot's `.png`. */
        private val SUFFIXES: List<Pair<String, ArtSlot>> =
            AndroidArtStore.STORED.mapNotNull { s -> suffix(s)?.let { it to s } }.sortedByDescending { it.first.length }
    }

    /** [appId]'s package, or null for an id whose package is not a package name (nothing outside [dir] is ever named). */
    private fun pkg(appId: String): String? = appId.substringBefore('/').takeIf { PACKAGE.matches(it) }

    /** [appId]'s file for [slot]; null for a slot the store has no picture for, or a bad id ([pkg]). */
    private fun file(appId: String, slot: ArtSlot): File? {
        val end = suffix(slot) ?: return null
        return pkg(appId)?.let { File(dir, it + end) }
    }

    private fun heroFile(appId: String): File? = pkg(appId)?.let { File(dir, it + HERO) }

    override fun art(appId: String, slot: ArtSlot): ContentRef? =
        file(appId, slot)?.takeIf { it.isFile }?.let { ContentRef("file://${it.absolutePath}?v=${it.lastModified()}") }

    override fun heroShot(appId: String): Boolean = heroFile(appId)?.isFile == true

    override suspend fun write(appId: String, slot: ArtSlot, bytes: ByteArray, hero: Boolean): ContentRef? = withContext(Dispatchers.IO) {
        val f = file(appId, slot) ?: return@withContext null
        runCatching { f.writeAtomically(bytes) }
            .onFailure { NxLog.w(TAG, "write failed (${it::class.java.simpleName})") }
            .getOrNull() ?: return@withContext null
        if (slot == ArtSlot.SCREENSHOT) heroFile(appId)?.let { mark ->
            runCatching { if (hero) mark.createNewFile() else mark.delete() }
                .onFailure { NxLog.w(TAG, "hero mark failed (${it::class.java.simpleName})") }
        }
        art(appId, slot)
    }

    override suspend fun read(appId: String, slot: ArtSlot): ByteArray? = withContext(Dispatchers.IO) {
        val f = file(appId, slot)?.takeIf { it.isFile } ?: return@withContext null
        runCatching { f.readBytes() }.onFailure { NxLog.w(TAG, "read failed (${it::class.java.simpleName})") }.getOrNull()
    }

    override suspend fun delete(appId: String, slot: ArtSlot): Boolean = withContext(Dispatchers.IO) {
        val f = file(appId, slot) ?: return@withContext false
        val gone = runCatching { !f.exists() || f.delete() }.getOrDefault(false)
        if (!gone) { NxLog.w(TAG, "delete failed"); return@withContext false }
        if (slot == ArtSlot.SCREENSHOT) heroFile(appId)?.let { mark -> runCatching { mark.delete() } }
        true
    }

    override suspend fun size(appId: String, slot: ArtSlot): Long = withContext(Dispatchers.IO) {
        file(appId, slot)?.takeIf { it.isFile }?.length() ?: 0L
    }

    /**
     * Deletes every file in [dir] (hero marks, and a temp file left by an interrupted write, too); counts only the
     * pictures deleted (`.png`: every slot's picture).
     */
    override suspend fun deleteAll(): Int = withContext(Dispatchers.IO) {
        val files = dir.listFiles().orEmpty().filter { it.isFile }
        files.count { f ->
            val gone = runCatching { f.delete() }.getOrDefault(false)
            if (!gone) NxLog.w(TAG, "delete failed")
            gone && f.name.endsWith(".png")
        }
    }

    private fun infoFile(appId: String): File? = pkg(appId)?.let { File(infoDir, it + INFO) }

    override suspend fun readInfo(appId: String): String? = withContext(Dispatchers.IO) {
        val f = infoFile(appId) ?: return@withContext null
        if (f.isFile) f.readText() else null
    }

    override suspend fun writeInfo(appId: String, text: String): Boolean = withContext(Dispatchers.IO) {
        val f = infoFile(appId) ?: return@withContext false
        runCatching { f.writeAtomically(text.encodeToByteArray()) }
            .onFailure { NxLog.w(TAG, "info write failed (${it::class.java.simpleName})") }.isSuccess
    }

    override suspend fun deleteInfo(appId: String): Boolean = withContext(Dispatchers.IO) {
        val f = infoFile(appId) ?: return@withContext false
        runCatching { !f.exists() || f.delete() }.getOrDefault(false)
    }

    /**
     * Every stored file. A name that reads more than one way (`com.foo.wheel.png`: com.foo's wheel, or the screenshot
     * of an app named com.foo.wheel) is the installed app's, each reading listed when both are installed (the store
     * showed it for both); with neither installed, the longest suffix's.
     */
    override suspend fun stored(): List<PrivateAndroidArt.Stored> = withContext(Dispatchers.IO) {
        val pictures = dir.listFiles().orEmpty().filter { it.isFile }.flatMap { f ->
            val readings = SUFFIXES.filter { (end, _) -> f.name.endsWith(end) }.mapNotNull { (end, slot) ->
                f.name.removeSuffix(end).takeIf { PACKAGE.matches(it) }?.let { it to slot }
            }
            val chosen = if (readings.size <= 1) readings else readings.filter { installed(it.first) }.ifEmpty { readings.take(1) }
            chosen.map { (p, slot) -> PrivateAndroidArt.Stored(p, slot, f.lastModified(), f.name.takeIf { chosen.size > 1 }) }
        }
        val infos = infoDir.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(INFO) }.mapNotNull { f ->
            f.name.removeSuffix(INFO).takeIf { PACKAGE.matches(it) }?.let { PrivateAndroidArt.Stored(it, null, f.lastModified()) }
        }
        pictures + infos
    }

    /** Deletes hero marks whose screenshot is gone and interrupted writes' temp files, then each folder left empty. */
    override suspend fun tidy() = withContext(Dispatchers.IO) {
        for (f in dir.listFiles().orEmpty()) {
            if (!f.isFile) continue
            val strayHero = f.name.endsWith(HERO) && !File(dir, f.name.removeSuffix(HERO) + ".png").isFile
            if (strayHero || TEMP.matches(f.name)) runCatching { f.delete() }
        }
        for (d in listOf(dir, infoDir)) if (d.list()?.isEmpty() == true) runCatching { d.delete() }
        Unit
    }
}
