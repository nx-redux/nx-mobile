package com.nxredux.mobile.backup

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.core.content.edit
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.storage.DataRoot
import com.swordfish.libretrodroid.NxLog
import java.io.File

/**
 * Full backup only: the manifest rules pick the settings files and [STAGING], which holds the emulator settings copied
 * from the data root just before the backup runs.
 */
class NxBackupAgent : BackupAgent() {
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit

    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

    override fun onFullBackup(data: FullBackupDataOutput?) {
        // Restaging would replace the restored settings still waiting for a folder with the current (empty) set.
        if (!RestoredConfigs.isWaiting(this)) {
            runCatching { BackupConfigs.stage(DataRoot.of(this), File(filesDir, STAGING)) }
                .onFailure { NxLog.w("NxBackupAgent", "staging the emulator settings failed: $it") }
        }
        super.onFullBackup(data)
    }

    /** Some Android versions set a restored file's date from the archive's seconds as if they were milliseconds. */
    override fun onRestoreFile(
        data: ParcelFileDescriptor?,
        size: Long,
        destination: File?,
        type: Int,
        mode: Long,
        mtime: Long,
    ) {
        super.onRestoreFile(data, size, destination, type, mode, mtime)
        if (type == TYPE_FILE && mtime > 0) destination?.setLastModified(mtime * 1000)
    }

    /** Runs in restricted mode: no Application, so the settings file is opened directly. */
    override fun onRestoreFinished() {
        val prefs = getSharedPreferences(AndroidAppSettings.PREFS_NAME, Context.MODE_PRIVATE)
        val cleanup = RestoreRules.cleanup(prefs.all)
        prefs.edit(commit = true) {
            cleanup.remove.forEach { remove(it) }
            cleanup.put.forEach { (key, value) -> putString(key, value) }
        }
        if (File(filesDir, STAGING).walkTopDown().any { it.isFile }) RestoredConfigs.markWaiting(this)
        // The marker is not restored, so without this the first start races the upgrade check with the data-root thread.
        runCatching { DataRoot.markIfEmpty(this) }
            .onFailure { NxLog.w("NxBackupAgent", "marking the storage move done failed: $it") }
    }

    companion object {
        const val STAGING = "backup/cfg"
    }
}
