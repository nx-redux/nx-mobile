package com.nxredux.mobile.backup

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.storage.FileRefs
import java.io.File

/** What to delete from and rewrite in the restored settings. */
data class Cleanup(val remove: Set<String>, val put: Map<String, String>)

/** Rules applied after a restore: values tied to the old phone are dropped, the rest is kept. */
object RestoreRules {
    /** Settings that describe the old phone (ids, driver state, grants asked), not the player's choices. */
    val PER_PHONE_KEYS: Set<String> = setOf(
        AndroidAppSettings.KEY_GAME_TIME_DEVICE,
        AndroidAppSettings.KEY_NDS_MAC_SEED,
        AndroidAppSettings.KEY_GPU_DRIVER,
        AndroidAppSettings.KEY_GPU_DRIVER_MARKER,
        AndroidAppSettings.KEY_GPU_DRIVER_CRASHES,
        AndroidAppSettings.KEY_VULKAN_FAILURES,
        AndroidAppSettings.KEY_LAST_LAUNCH_MALI_SYSTEM_VULKAN,
        AndroidAppSettings.KEY_WIIU_RAM_WARNED,
        AndroidAppSettings.KEY_KIDS_UNLOCK_UNTIL,
        AndroidAppSettings.KEY_KIDS_FLAG_HOME,
        AndroidAppSettings.KEY_ALL_FILES_ASKED,
        AndroidAppSettings.KEY_MIC_ASKED,
        AndroidAppSettings.KEY_WIDGET_LIST,
    )

    /** Picked-folder (SAF) links need a grant the new phone lacks; file paths survive. */
    fun cleanup(entries: Map<String, Any?>): Cleanup {
        val remove = PER_PHONE_KEYS.filterTo(mutableSetOf()) { it in entries }
        val tree = entries[AndroidAppSettings.KEY_TREE] as? String
        if (tree != null && isSaf(tree)) remove += AndroidAppSettings.KEY_TREE
        val put = mutableMapOf<String, String>()
        val extras = entries[AndroidAppSettings.KEY_EXTRAS] as? String
        if (extras != null) {
            val kept = extras.split('\n')
                .filter { it.isNotBlank() && !isSaf(it.substringAfter('\t', "")) }
                .joinToString("\n")
            if (kept != extras) put[AndroidAppSettings.KEY_EXTRAS] = kept
        }
        return Cleanup(remove, put)
    }

    /** The folder to copy staged files into, or null while a file-path home is not readable yet. */
    fun putBackTarget(tree: String?, allFilesGranted: Boolean, treeDirWritable: Boolean, dataRoot: File): File? {
        if (tree == null || isSaf(tree)) return dataRoot
        return if (allFilesGranted && treeDirWritable) dataRoot else null
    }

    private fun isSaf(ref: String): Boolean = !FileRefs.isFile(ContentRef(ref))
}
