package com.nxredux.mobile.tools

import android.content.Context
import android.os.StatFs
import com.nxredux.mobile.cheats.db.CheatDatabase
import com.nxredux.mobile.cheats.db.CheatDbArchive
import com.nxredux.mobile.cheats.db.CheatDbCommit
import com.nxredux.mobile.cheats.db.CheatDbDates
import com.nxredux.mobile.cheats.db.CheatDbException
import com.nxredux.mobile.cheats.db.CheatDbInstall
import com.nxredux.mobile.cheats.db.CheatDbInstallResult
import com.nxredux.mobile.cheats.db.CheatDbManifest
import com.nxredux.mobile.cheats.db.CheatDbPlatform
import com.nxredux.mobile.cheats.db.CheatDbSource
import com.nxredux.mobile.runner.writeAtomically
import com.swordfish.libretrodroid.NxLog
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.util.zip.ZipException
import java.util.zip.ZipFile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Cheats & Patches tool on Android: HttpURLConnection into the cache, java.util.zip into `Cheats/<TAG>/` (and PCSX2's
 * patches into `Cheats/<TAG>/Patches/`) under [CheatsRoot]. That root is a real path in every build (the Play build's
 * home is `Android/media/<package>/`), so the PS2 core reads the same folders straight from its save directory.
 */
class AndroidCheatDb(context: Context) : CheatDbPlatform {
    private val app = context.applicationContext
    // Read at each use: the home folder or All files access can change while the process lives.
    private val sdRoot: File get() = CheatsRoot.of(app)
    private val cacheDir: File get() = File(app.cacheDir, "cheatdb").apply { mkdirs() }

    override fun freeBytes(): Long = runCatching { StatFs(sdRoot.path).availableBytes }.getOrDefault(Long.MAX_VALUE)

    override suspend fun remoteStamp(source: CheatDbSource): String? = withContext(Dispatchers.IO) {
        runCatching {
            val c = open("HEAD", source)
            // A present-but-blank header is as good as none: the manifest cannot round-trip an empty stamp.
            try {
                if (c.responseCode in 200..299) c.getHeaderField("Last-Modified")?.takeIf { it.isNotBlank() } else null
            } finally { c.disconnect() }
        }.onFailure { if (it is CancellationException) throw it; NxLog.w(TAG, "update check failed", it) }.getOrNull()
    }

    override suspend fun latestChtCommit(): CheatDbCommit? = withContext(Dispatchers.IO) {
        runCatching {
            val c = (URL(CheatDatabase.COMMITS_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000   // short: the zip download waits on this, and a miss only costs the commit guard
                readTimeout = 5_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "NXReduxMobile")   // GitHub refuses requests without one
            }
            try {
                if (c.responseCode in 200..299) CheatDbFiles.parseChtCommit(c.inputStream.bufferedReader().use { it.readText() }) else null
            } finally { c.disconnect() }
        }.onFailure { if (it is CancellationException) throw it; NxLog.w(TAG, "cht commit check failed", it) }.getOrNull()
    }

    override suspend fun download(source: CheatDbSource, onProgress: (Long, Long) -> Unit): CheatDbArchive = withContext(Dispatchers.IO) {
        // Each attempt owns its file names, so a cancelled attempt still unwinding can never delete a newer
        // attempt's files. Sweep what earlier attempts or a killed process left of this source (another source's
        // archive may be waiting for the install): unlinking a file an old attempt still holds open is harmless,
        // that attempt is cancelled and only ever touches its own names.
        val prefix = "${source.name.lowercase()}."
        cacheDir.listFiles()?.filter { it.name.startsWith(prefix) }?.forEach { it.delete() }
        val id = Random.nextInt().toUInt().toString(16)
        val partFile = File(cacheDir, "$prefix$id.zip.part")
        val zipFile = File(cacheDir, "$prefix$id.zip")
        val c = try { open("GET", source) } catch (e: IOException) { throw CheatDbException(CheatDbException.Kind.NETWORK, e) }
        // A read blocked on a stalled socket never sees ensureActive(), so a cancel closes the socket from this
        // watcher and the read throws at once. (Job.invokeOnCompletion would only fire after the body returns.)
        // UNDISPATCHED: the body reaches awaitCancellation() before launch returns, so a cancel can never skip the finally.
        val watchdog = launch(start = CoroutineStart.UNDISPATCHED) { try { awaitCancellation() } finally { c.disconnect() } }
        try {
            if (c.responseCode !in 200..299) throw CheatDbException(CheatDbException.Kind.NETWORK, IOException("HTTP ${c.responseCode}"))
            val total = c.contentLengthLong   // -1 when the server sends no Content-Length
            val stamp = c.getHeaderField("Last-Modified")?.takeIf { it.isNotBlank() }
            var done = 0L
            var reported = 0L
            c.inputStream.use { input ->
                partFile.outputStream().use { out ->
                    val buffer = ByteArray(CHUNK)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        // Every callback becomes a main-thread state update, so report per 256 KB, not per chunk.
                        if (done - reported >= PROGRESS_STEP) { reported = done; onProgress(done, total) }
                    }
                    out.fd.sync()
                }
            }
            onProgress(done, total)   // the final done == total always reaches the UI
            currentCoroutineContext().ensureActive()   // a cancelled attempt must not publish an archive
            if (!partFile.renameTo(zipFile)) throw IOException("rename failed")
            CheatDbArchive(zipFile.path, stamp, source)
        } catch (e: CheatDbException) {
            partFile.delete(); throw e
        } catch (e: IOException) {
            partFile.delete()
            currentCoroutineContext().ensureActive()   // the watchdog's disconnect surfaces as cancellation, not NETWORK
            throw CheatDbException(CheatDbException.Kind.NETWORK, e)
        } catch (e: Throwable) {
            partFile.delete(); throw e   // cancellation included: never leave a .part behind
        } finally {
            watchdog.cancel()
            c.disconnect()
        }
    }

    override suspend fun install(installs: List<CheatDbInstall>, onUndo: (Int, Int) -> Unit, onProgress: (String, Int, Int) -> Unit): CheatDbInstallResult = withContext(Dispatchers.IO) {
        CheatDbFiles.install(CheatsRoot.settled(app), installs, onUndo, onProgress)   // one root for every file: a home change must not split the install
    }

    override suspend fun discard(archive: CheatDbArchive) = withContext(Dispatchers.IO) { File(archive.path).delete(); Unit }

    override suspend fun readManifest(): String? = withContext(Dispatchers.IO) {
        File(sdRoot, CheatDbManifest.PATH).takeIf { it.exists() }?.let { f -> runCatching { f.readText() }.getOrNull() }
    }

    override suspend fun writeManifest(text: String) = withContext(Dispatchers.IO) {
        try { File(sdRoot, CheatDbManifest.PATH).writeAtomically(text.encodeToByteArray()) } catch (e: IOException) { throw CheatDbException(CheatDbException.Kind.STORAGE, e) }
    }

    override suspend fun deleteInstalled(files: List<String>, onProgress: (Int, Int) -> Unit) = withContext(Dispatchers.IO) {
        val root = sdRoot
        CheatDbFiles.remove(root, files, onProgress)
        File(root, CheatDbManifest.PATH).delete()
        Unit
    }

    override suspend fun deleteFiles(files: List<String>) = withContext(Dispatchers.IO) { CheatDbFiles.delete(sdRoot, files) }

    override suspend fun emptyTrash() = withContext(Dispatchers.IO) { CheatDbFiles.emptyTrash(sdRoot) }

    /** GitHub's release link answers with a redirect to its asset host (https to https, followed); buildbot answers directly. */
    private fun open(method: String, source: CheatDbSource): HttpURLConnection = (URL(source.url).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 15_000
        readTimeout = 30_000
        instanceFollowRedirects = true
    }

    private companion object {
        const val TAG = "CheatDb"
        const val CHUNK = 64 * 1024
        const val PROGRESS_STEP = 256 * 1024L
    }
}

/** The archive and folder work of [AndroidCheatDb], on a given root (no Context: unit-tested on a temp folder). */
internal object CheatDbFiles {
    private const val TAG = "CheatDb"
    private val SHA = Regex("\"sha\"\\s*:\\s*\"([0-9a-fA-F]{40})\"")
    private val COMMITTED = Regex("\"committer\"\\s*:\\s*\\{[^}]*?\"date\"\\s*:\\s*\"([^\"]+)\"")

    /**
     * The newest commit in GitHub's commits-list [json]: its first `sha` (the commit's own, ahead of its tree's) and the
     * committer date after it; null when there is no sha.
     */
    fun parseChtCommit(json: String): CheatDbCommit? {
        val sha = SHA.find(json) ?: return null
        val date = COMMITTED.find(json, sha.range.first)?.groupValues?.get(1)?.let(CheatDbDates::parseIso)
        return CheatDbCommit(sha.groupValues[1].lowercase(), date)
    }

    /**
     * Where taken-back files wait for [emptyTrash]: under the same root as `Cheats/` (one volume, so a folder moves in
     * one rename), in `.userdata/android/` (not synced) and without a dash (a dashed folder there moves with the home).
     */
    const val TRASH = ".userdata/android/cheatdb_trash"
    /** Files deleted one by one between progress reports: each report is a main-thread state update. */
    private const val UNDO_STEP = 200

    /** [CheatDbPlatform.install] into [sdRoot]. */
    suspend fun install(
        sdRoot: File, installs: List<CheatDbInstall>, onUndo: (Int, Int) -> Unit = { _, _ -> }, onProgress: (String, Int, Int) -> Unit,
    ): CheatDbInstallResult {
        val written = ArrayList<String>()
        // Targets that did not exist before this attempt wrote them: the only files a failure may take back.
        val created = ArrayList<File>()
        val failed = ArrayList<CheatDbSource>()
        val count = installs.sumOf { it.folders.size }
        var index = 0
        try {
            for (install in installs) {
                val writtenBefore = written.size
                val createdBefore = created.size
                val indexBefore = index
                try {
                    installOne(sdRoot, install, written, created, count, index, onProgress)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!install.optional) throw e
                    // Best effort: take back this archive's new files only; the others' stay and the call goes on.
                    NxLog.w(TAG, "optional ${install.archive.source} install failed", e)
                    val mine = created.subList(createdBefore, created.size)
                    takeBack(sdRoot, mine.toList(), onUndo)
                    mine.clear()
                    written.subList(writtenBefore, written.size).clear()
                    failed += install.archive.source
                }
                index = indexBefore + install.folders.size
            }
        } catch (e: Throwable) {
            // Cancellation included. Pre-existing files (a previous install, or same-named user files) stay.
            takeBack(sdRoot, created, onUndo)
            throw e
        }
        return CheatDbInstallResult(written, failed)
    }

    /** One archive of [install]: its files into [written] (and the new ones into [created]); progress from [startIndex] of [count]. */
    private suspend fun installOne(
        sdRoot: File, install: CheatDbInstall, written: MutableList<String>, created: MutableList<File>, count: Int, startIndex: Int,
        onProgress: (String, Int, Int) -> Unit,
    ) {
        var index = startIndex
        val source = install.archive.source
        val zip = try { ZipFile(install.archive.path) } catch (e: ZipException) { throw CheatDbException(CheatDbException.Kind.CORRUPT, e) } catch (e: IOException) { throw CheatDbException(CheatDbException.Kind.CORRUPT, e) }
        zip.use {
            val entries = zip.entries().toList().filter { !it.isDirectory }
            for ((tag, tagFolders) in install.folders) {
                onProgress(tag, ++index, count)
                val taken = HashSet<String>()   // a name in two of the tag's folders: the first folder's file stays
                for (folder in tagFolders) {
                    val prefix = if (folder.isEmpty()) "" else "$folder/"   // "": the archive's top level
                    for (entry in entries) {
                        currentCoroutineContext().ensureActive()
                        val name = entry.name
                        if (!name.startsWith(prefix)) continue
                        val base = name.removePrefix(prefix)
                        if (base.contains('/') || !base.endsWith(source.extension, ignoreCase = true)) continue   // flat files only
                        if (!taken.add(base)) continue
                        val relative = source.target(tag, base)
                        val target = File(sdRoot, relative)
                        val existed = target.exists()
                        val bytes = try {
                            zip.getInputStream(entry).use { it.readBytes() }
                        } catch (e: ZipException) {
                            throw CheatDbException(CheatDbException.Kind.CORRUPT, e)   // before IOException: a ZipException is one
                        } catch (e: IOException) {
                            throw CheatDbException(CheatDbException.Kind.STORAGE, e)
                        }
                        try {
                            target.writeAtomically(bytes)
                        } catch (e: IOException) {
                            throw CheatDbException(CheatDbException.Kind.STORAGE, e)
                        }
                        if (!existed) created += target
                        written += relative
                    }
                }
            }
        }
    }

    /**
     * Deletes the manifest's [files] (relative to [sdRoot]), then the folders under `Cheats/` they emptied. A path that
     * is not one the tool writes, or that resolves (links followed) outside `Cheats/`, is refused: the manifest is a plain
     * file on shared storage.
     */
    fun delete(sdRoot: File, files: List<String>) {
        val targets = listed(sdRoot, files)
        for (f in targets) {
            if (f.exists() && !f.delete()) NxLog.w(TAG, "could not delete ${f.path}")
        }
        pruneFolders(targets, sdRoot)
    }

    /** [delete] for a whole install: the manifest's [files] are taken out of `Cheats/` by [takeBack]. */
    fun remove(sdRoot: File, files: List<String>, onProgress: (Int, Int) -> Unit) = takeBack(sdRoot, listed(sdRoot, files), onProgress)

    /** The manifest's [files] that are paths the tool writes and resolve inside `Cheats/`; the rest are refused. */
    private fun listed(sdRoot: File, files: List<String>): List<File> {
        val cheats = File(sdRoot, "Cheats").canonicalFile
        return files.mapNotNull { rel ->
            val f = File(sdRoot, rel)
            val inside = CheatDbManifest.isInstalledPath(rel) && runCatching { f.canonicalFile.path.startsWith(cheats.path + File.separator) }.getOrDefault(false)
            if (!inside) NxLog.w(TAG, "refused to delete $rel")
            f.takeIf { inside }
        }
    }

    /**
     * Takes [files] out of `Cheats/` under [sdRoot] at once where it can: a folder below `Cheats/` that holds only
     * these files (no other file, no link) is renamed into [TRASH] whole, so a fresh install's ~16k files leave in a
     * few renames. What is left (folders shared with the user's files or a previous install's, or a rename the
     * storage refused) is deleted one by one, with [onProgress] (done, total). Emptied folders are pruned. Every other
     * file stays: the user's own sit beside these.
     */
    fun takeBack(sdRoot: File, files: Collection<File>, onProgress: (Int, Int) -> Unit) {
        val root = sdRoot.absoluteFile.normalize()
        val cheats = File(root, "Cheats")
        val left = files.mapTo(LinkedHashSet()) { it.absoluteFile.normalize() }
        val all = left.toList()
        val total = left.size
        if (total == 0) return
        var done = 0
        val cheatsReal = runCatching { cheats.canonicalPath }.getOrNull()
        val batch = File(root, "$TRASH/${Random.nextInt().toUInt().toString(16)}")
        val moved = ArrayList<File>()
        // Shallowest first: Cheats/<TAG>/ whole before its Patches/.
        val dirs = left.flatMap { f -> generateSequence(f.parentFile) { it.parentFile }.takeWhile { it.path.startsWith(cheats.path + File.separator) }.toList() }
            .distinct().sortedBy { it.path.length }
        for (dir in dirs) {
            if (moved.any { dir.path.startsWith(it.path + File.separator) }) continue
            if (cheatsReal == null || isLink(dir) || !dir.isDirectory) continue
            if (runCatching { !dir.canonicalPath.startsWith(cheatsReal + File.separator) }.getOrDefault(true)) continue
            val inside = onlyTheseFiles(dir, left) ?: continue
            if (inside.isEmpty()) continue
            val to = File(batch, dir.relativeTo(root).path)
            to.parentFile?.mkdirs()
            if (!dir.renameTo(to)) { NxLog.w(TAG, "could not move ${dir.path} to the trash"); continue }
            moved += dir
            left.removeAll(inside.toSet())
            done += inside.size
            onProgress(done, total)
        }
        var step = 0
        for (f in left) {
            if (f.exists() && !f.delete()) NxLog.w(TAG, "could not delete ${f.path}")
            done++
            if (++step >= UNDO_STEP) { step = 0; onProgress(done, total) }
        }
        if (step > 0) onProgress(done, total)
        pruneFolders(all, root)
    }

    /** The files under [dir] when every one is in [these] and nothing under it is a link; else null. */
    private fun onlyTheseFiles(dir: File, these: Set<File>): List<File>? {
        val found = ArrayList<File>()
        for (child in dir.listFiles() ?: return null) {
            when {
                isLink(child) -> return null
                child.isDirectory -> found += onlyTheseFiles(child, these) ?: return null
                child in these -> found += child
                else -> return null
            }
        }
        return found
    }

    /** Deletes everything in [TRASH] under [sdRoot]; a link inside is deleted, never followed. */
    fun emptyTrash(sdRoot: File) {
        val trash = File(sdRoot, TRASH)
        if (trash.exists()) deleteTree(trash)
    }

    private fun deleteTree(f: File) {
        if (!isLink(f) && f.isDirectory) f.listFiles()?.forEach(::deleteTree)
        f.delete()
    }

    private fun isLink(f: File): Boolean = runCatching { Files.isSymbolicLink(f.toPath()) }.getOrDefault(false)

    /**
     * Removes the folders of [files] that are empty now, and their emptied parents up to (not including) `Cheats/`:
     * `Cheats/<TAG>/Patches/`, then `Cheats/<TAG>/`. Delete only succeeds when empty: the user's own files keep a folder.
     */
    fun pruneFolders(files: Collection<File>, sdRoot: File) {
        val stop = File(sdRoot, "Cheats")
        val dirs = LinkedHashSet<File>()
        for (f in files) {
            var dir = f.parentFile
            while (dir != null && dir != stop && dir.path.startsWith(stop.path + File.separator)) { dirs += dir; dir = dir.parentFile }
        }
        dirs.sortedByDescending { it.path.length }.forEach { it.delete() }   // deepest first
    }
}
