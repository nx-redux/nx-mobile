package com.nxredux.mobile.backup

import java.io.File

/**
 * Copies the per-core and per-game `.cfg` files between the data root and a staging folder that
 * Android Auto Backup can reach. The core folder rule mirrors `StorageLayout.androidKind`.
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

    /** Copies staged `.cfg` files into the data root where none exists yet; returns the count copied. */
    fun putBack(staging: File, dataRoot: File): Int {
        val dirs = staging.listFiles { f -> f.isDirectory } ?: return 0
        var count = 0
        for (dir in dirs) {
            val cfgs = dir.listFiles { f -> f.isFile && f.name.endsWith(".cfg") } ?: continue
            for (cfg in cfgs) {
                val target = File(File(dataRoot, "$ANDROID_DIR/${dir.name}"), cfg.name)
                if (target.exists()) continue
                if (copyAtomically(cfg, target)) count++
            }
        }
        return count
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
