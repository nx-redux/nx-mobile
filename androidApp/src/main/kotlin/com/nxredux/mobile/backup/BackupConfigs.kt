package com.nxredux.mobile.backup

import com.nxredux.mobile.storage.OldLayout
import java.io.File

/**
 * Copies the per-core and per-game `.cfg` files between the data root and a staging folder that
 * Android Auto Backup can reach.
 */
object BackupConfigs {
    private const val ANDROID_DIR = ".userdata/android"

    /** Replaces [staging] with the direct `.cfg` files of each core folder; returns the count. */
    fun stage(dataRoot: File, staging: File): Int {
        staging.deleteRecursively()
        staging.mkdirs()
        val dirs = File(dataRoot, ANDROID_DIR).listFiles { f -> f.isDirectory && isCoreFolder(f.name) }
            ?: return 0
        var count = 0
        for (dir in dirs) {
            val cfgs = dir.listFiles { f -> f.isFile && f.name.endsWith(".cfg") } ?: continue
            for (cfg in cfgs) {
                copyKeepingTime(cfg, File(File(staging, dir.name), cfg.name))
                count++
            }
        }
        return count
    }

    /**
     * Copies staged `.cfg` files into the data root where none exists yet; returns the count copied. A backup made
     * before the folders went by console lands under today's folder names ([OldLayout]); where two of its folders are
     * one now, the newer file is put back, as the move of a data root keeps it ([com.nxredux.mobile.storage.LayoutMove]).
     */
    fun putBack(staging: File, dataRoot: File): Int {
        val dirs = staging.listFiles { f -> f.isDirectory } ?: return 0
        val staged = dirs.flatMap { dir ->
            dir.listFiles { f -> f.isFile && f.name.endsWith(".cfg") }.orEmpty().mapNotNull { cfg ->
                OldLayout.current("$ANDROID_DIR/${dir.name}/${cfg.name}") { emptyMap() }?.let { File(dataRoot, it) to cfg }
            }
        }
        return staged.groupBy({ it.first }, { it.second }).count { (target, cfgs) -> !target.exists() && copyAtomically(cfgs.maxBy { it.lastModified() }, target) }
    }

    private fun isCoreFolder(name: String) = '-' in name && name != "ra" && name != "sidecars"

    /** A kill mid-copy must not leave a cut-off file under the real name: later runs skip a target that exists. */
    private fun copyAtomically(from: File, to: File): Boolean {
        to.parentFile?.mkdirs()
        val temp = File(to.parentFile, ".${to.name}.restoring")
        return try {
            from.copyTo(temp, overwrite = true)
            temp.setLastModified(from.lastModified())
            temp.renameTo(to)
        } finally {
            temp.delete()
        }
    }

    private fun copyKeepingTime(from: File, to: File) {
        to.parentFile?.mkdirs()
        from.copyTo(to, overwrite = true)
        to.setLastModified(from.lastModified())
    }
}
