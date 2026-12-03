package com.nxredux.mobile.storage

import android.content.Context
import com.nxredux.mobile.library.GameDataRenamer
import com.nxredux.mobile.library.GameRename
import com.swordfish.libretrodroid.NxLog
import com.nxredux.mobile.runner.LiveGameStore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** [GameDataRenamer] over the data root ([DataRoot.of]): plain file renames, idle while no game process is live. */
class AndroidGameDataRenamer(context: Context) : GameDataRenamer {
    private val app = context.applicationContext

    override fun idle(): Boolean = !LiveGameStore.alive(app)

    override suspend fun rename(tag: String, from: String, to: String) = withContext(Dispatchers.IO) {
        val root = DataRoot.of(app)
        for ((old, new) in GameRename.plan(tag, from, to) { File(root, it).list()?.toList().orEmpty() }) {
            if (!File(root, old).renameTo(File(root, new))) NxLog.w(TAG, "could not rename $old to $new")
        }
    }

    private companion object {
        const val TAG = "GameDataRenamer"
    }
}
