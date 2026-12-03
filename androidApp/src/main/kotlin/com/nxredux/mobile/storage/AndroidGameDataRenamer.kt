package com.nxredux.mobile.storage

import android.content.Context
import com.nxredux.mobile.library.GameDataRenamer
import com.nxredux.mobile.library.GameRename
import com.swordfish.libretrodroid.NxLog
import com.nxredux.mobile.runner.LiveGameStore
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** [GameDataRenamer] over the data root ([DataRoot.settled], as every other writer of it): plain file renames, idle while no game process is live. */
class AndroidGameDataRenamer(context: Context) : GameDataRenamer {
    private val app = context.applicationContext

    override fun idle(): Boolean = !LiveGameStore.alive(app)

    /** Throws when a rename failed, so the move is tried again; the ones done stay done (their new names are then taken). */
    override suspend fun rename(tag: String, from: String, to: String) = withContext(Dispatchers.IO) {
        val root = DataRoot.settled(app)
        val failed = GameRename.plan(tag, from, to) { File(root, it).list()?.toList().orEmpty() }
            .filter { (old, new) -> !File(root, old).renameTo(File(root, new)) }
        failed.forEach { (old, new) -> NxLog.w(TAG, "could not rename $old to $new") }
        if (failed.isNotEmpty()) throw IOException("${failed.size} of $from's files kept their names")
    }

    private companion object {
        const val TAG = "GameDataRenamer"
    }
}
