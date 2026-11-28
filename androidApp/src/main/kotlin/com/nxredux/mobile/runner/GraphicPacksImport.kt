package com.nxredux.mobile.runner

import android.content.Context
import com.nxredux.mobile.storage.AndroidAllFilesAccess
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.ImportTree
import com.nxredux.mobile.storage.MediaHome
import com.swordfish.libretrodroid.NxLog
import java.io.File
import java.util.zip.ZipFile

/**
 * `GraphicPacks/WIIU/` in the home holds the player's own Cemu graphic packs: pack folders (each with its `rules.txt`), or
 * a release zip of them as the community packs ship. Before a Wii U launch the folder is mirrored into Cemu's
 * `customGraphicPacks/`, where a pack at the same path as a bundled one replaces it: folders are copied, a zip is unpacked
 * there (again only when the zip changed), and what is gone from the home folder is removed. Blocking: Dispatchers.IO.
 */
object GraphicPacksImport {
    const val FOLDER = "GraphicPacks"

    fun sync(context: Context, home: ContentRef?, tag: String, target: File) {
        home ?: return
        val own = FileRefs.isFile(home) && MediaHome.owns(MediaHome.cachedDir(context), File(FileRefs.path(home)))
        if (!own && FileRefs.accessOff(home, AndroidAllFilesAccess.isGranted())) return
        runCatching {
            val tree = ImportTree.of(context.contentResolver, home)
            val root = tree.child(home, FOLDER)?.let { tree.child(it.ref, tag) }?.takeIf { it.isDirectory }
            if (root == null) {
                // No folder: the packs it held are gone too, unless the home is not there at all (unmounted).
                if (target.exists() && tree.child(home, "Roms") != null) clear(target)
                return
            }
            val zips = File(target.parentFile, ZIPS)
            val sync = TreeSync(tree)
            val found = TreeSync.Found()
            sync.importDir(root.ref, target, accept = { !isZip(it) }, recursive = true, whenDiffers = true, found = found)
            val zipFound = TreeSync.Found()
            sync.importDir(root.ref, zips, accept = ::isZip, recursive = false, whenDiffers = true, found = zipFound)
            val keep = HashSet(found.seen)
            for (name in zipFound.seen) keep += unpack(File(zips, name), target)
            if (!found.complete || !zipFound.complete) return
            zips.listFiles()?.filter { it.name.removeSuffix(STAMP) !in zipFound.seen }?.forEach { it.delete() }
            prune(target, keep)
        }.onFailure { NxLog.w(TAG, "graphic pack import failed", it) }
    }

    /** Unpacks [zip] into [target] when it changed since the last unpack; returns the files it holds, by path. */
    private fun unpack(zip: File, target: File): Set<String> = runCatching {
        val stamp = File(zip.parentFile, zip.name + STAMP)
        val now = "${zip.length()} ${zip.lastModified()}"
        ZipFile(zip).use { z ->
            val base = target.canonicalFile
            val entries = z.entries().asSequence().filter { !it.isDirectory && !it.name.contains("__MACOSX") }.toList()
            val fresh = stamp.takeIf { it.isFile }?.readText() != now
            val names = HashSet<String>()
            for (e in entries) {
                val out = File(base, e.name).canonicalFile
                if (!out.path.startsWith(base.path + File.separator)) continue   // an entry outside the folder is not unpacked
                names += out.relativeTo(base).invariantSeparatorsPath
                if (!fresh && out.isFile && out.length() == e.size) continue
                out.parentFile?.mkdirs()
                z.getInputStream(e).use { input -> out.outputStream().use { input.copyTo(it) } }
            }
            stamp.writeText(now)
            NxLog.i(TAG, "${zip.name}: ${names.size} files${if (fresh) " unpacked" else ""}")
            names
        }
    }.onFailure { NxLog.w(TAG, "${zip.name} could not be unpacked", it) }.getOrDefault(emptySet())

    /** Removes the files under [dir] that are not in [keep], and the folders left empty. */
    private fun prune(dir: File, keep: Set<String>) {
        dir.walkBottomUp().forEach { f ->
            if (f == dir) return@forEach
            if (f.isFile && f.relativeTo(dir).invariantSeparatorsPath !in keep) f.delete()
            else if (f.isDirectory && f.list()?.isEmpty() == true) f.delete()
        }
    }

    private fun clear(dir: File) {
        dir.deleteRecursively()
        File(dir.parentFile, ZIPS).deleteRecursively()
        NxLog.i(TAG, "no GraphicPacks folder: the copied packs removed")
    }

    private fun isZip(name: String) = name.endsWith(".zip", ignoreCase = true)

    private const val ZIPS = ".customGraphicPacksZips"
    private const val STAMP = ".unpacked"
    private const val TAG = "GraphicPacks"
}
