package com.nxredux.mobile.backup

import android.content.Context
import com.nxredux.mobile.AppProcess
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.storage.AndroidAllFilesAccess
import com.nxredux.mobile.storage.DataRoot
import com.nxredux.mobile.storage.FileRefs
import com.swordfish.libretrodroid.NxLog
import java.io.File

/**
 * Emulator settings restored by Auto Backup wait in the staging folder until the data root is reachable (a restored
 * phone has no folder access yet); then they are copied in. The marker lives outside the backed-up files.
 */
object RestoredConfigs {
    private fun marker(context: Context) = File(context.noBackupFilesDir, "restored-configs")
    private fun staging(context: Context) = File(context.filesDir, NxBackupAgent.STAGING)

    /** True while restored settings wait for a place to go; a backup then keeps them rather than restaging. */
    fun isWaiting(context: Context): Boolean = marker(context).exists()

    fun markWaiting(context: Context) {
        marker(context).apply { parentFile?.mkdirs() }.writeText("1")
    }

    /** Main process only, off the main thread; returns at once with nothing waiting or no place to put it yet. */
    @Synchronized
    fun putBackIfDue(context: Context) {
        // Under the lock: the start-up thread, the menu's resume and the folder pick can all arrive together, and a
        // second copy would race the first's cleanup.
        if (AppProcess.isGame() || !marker(context).exists()) return
        // Until the move runs, the data root answers the private root, which the move would then carry off.
        if (!DataRoot.isDone(context)) return
        val tree = AndroidAppSettings(context).treeRef?.value
        val treeDirWritable = tree?.let { ContentRef(it) }?.takeIf { FileRefs.isFile(it) }
            ?.let { File(FileRefs.path(it)).let { dir -> dir.exists() && dir.canWrite() } } ?: false
        val target = RestoreRules.putBackTarget(tree, AndroidAllFilesAccess.isGranted(), treeDirWritable, DataRoot.of(context))
            ?: return
        runCatching {
            BackupConfigs.putBack(staging(context), target)
            staging(context).deleteRecursively()
            marker(context).delete()
        }.onFailure { NxLog.w("RestoredConfigs", "putting the restored emulator settings back failed: $it") }
    }
}
