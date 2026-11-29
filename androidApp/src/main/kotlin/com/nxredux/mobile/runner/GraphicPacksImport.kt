package com.nxredux.mobile.runner

import com.swordfish.libretrodroid.NxLog
import java.io.File
import java.util.zip.ZipFile

/**
 * The player's own Cemu graphic packs go in `Bios/WIIU/customGraphicPacks/`, which the BIOS import copies into Cemu's
 * `customGraphicPacks/` like the rest of `Bios/WIIU/` (a pack there at the same path as a bundled one replaces it). Pack
 * folders need nothing more; a release zip of packs, as the community packs ship, is unpacked here beside it, again only
 * when the zip changed, and what a zip unpacked is removed once the zip is gone. Run after the BIOS import. Blocking.
 */
object GraphicPacksImport {
    fun sync(packs: File) {
        runCatching {
            val records = File(packs.parentFile, RECORDS)
            val zips = packs.listFiles()?.filter { it.isFile && it.name.endsWith(".zip", ignoreCase = true) }.orEmpty()
            val kept = HashSet<String>()
            for (zip in zips) {
                val record = File(records, zip.name + RECORD)
                val old = record.takeIf { it.isFile }?.readLines().orEmpty()
                val stamp = "${zip.length()} ${zip.lastModified()}"
                val files = if (old.firstOrNull() == stamp) old.drop(1) else unpack(zip, packs) ?: continue
                if (old.firstOrNull() != stamp) {
                    val now = files.toSet()
                    old.drop(1).filter { it !in now }.forEach { File(packs, it).delete() }
                    records.mkdirs()
                    record.writeText((listOf(stamp) + files).joinToString("\n"))
                }
                kept += record.name
            }
            // A zip that is gone: what it unpacked goes with it.
            records.listFiles()?.filter { it.name !in kept }?.forEach { record ->
                record.readLines().drop(1).forEach { File(packs, it).delete() }
                record.delete()
                NxLog.i(TAG, "${record.name.removeSuffix(RECORD)} is gone: its packs removed")
            }
            packs.walkBottomUp().filter { it != packs && it.isDirectory && it.list()?.isEmpty() == true }.forEach { it.delete() }
        }.onFailure { NxLog.w(TAG, "graphic pack zips failed", it) }
    }

    /** Unpacks [zip] into [packs]; the files it wrote, by path, or null when it could not be read. */
    private fun unpack(zip: File, packs: File): List<String>? = runCatching {
        val base = packs.canonicalFile
        ZipFile(zip).use { z ->
            z.entries().asSequence().filter { !it.isDirectory && !it.name.contains("__MACOSX") }.mapNotNull { e ->
                val out = File(base, e.name).canonicalFile
                if (!out.path.startsWith(base.path + File.separator)) return@mapNotNull null   // an entry outside the folder is not unpacked
                out.parentFile?.mkdirs()
                z.getInputStream(e).use { input -> out.outputStream().use { input.copyTo(it) } }
                out.relativeTo(base).invariantSeparatorsPath
            }.toList()
        }.also { NxLog.i(TAG, "${zip.name}: ${it.size} files unpacked") }
    }.onFailure { NxLog.w(TAG, "${zip.name} could not be unpacked", it) }.getOrNull()

    private const val RECORDS = ".customGraphicPacksZips"
    private const val RECORD = ".files"
    private const val TAG = "GraphicPacks"
}
