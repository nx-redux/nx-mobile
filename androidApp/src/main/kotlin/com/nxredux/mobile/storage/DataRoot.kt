package com.nxredux.mobile.storage

import android.annotation.SuppressLint
import android.content.Context
import com.nxredux.mobile.AppProcess
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.NxStorage
import com.nxredux.mobile.settings.PrefsProvider
import com.swordfish.libretrodroid.NxLog
import java.io.File

/**
 * The root saves, states, configs, game time, recents and cheats are read and written under: the home folder
 * ([AndroidHomeLocator]) when it is a plain folder, else the app's media home ([MediaHome]: no All files access, the
 * home's card out, a picker home whose files have no path). Caches and credentials stay under [private] for good.
 */
object DataRoot {
    private const val TAG = "DataRoot"
    /** The root [ensureLayout] has settled in this process. */
    @Volatile private var layoutRoot: String? = null
    private val layoutLock = Any()
    /** One home locator for the process: [of] is called per store call. */
    @SuppressLint("StaticFieldLeak")   // holds the application context only
    @Volatile private var locator: AndroidHomeLocator? = null

    /** The data root now: a settings read and a stat, plus the layout check the first time ([ensureLayout]); off the main thread. */
    fun of(context: Context): File {
        val app = context.applicationContext
        val root = resolve(locator(app).current(), MediaHome.cachedDir(app))
        ensureLayout(app, root)
        return root
    }

    /** [of]'s choice: the [effective] home ([HomeChoice.effective]) when it is a plain folder, else the [media] home. */
    internal fun resolve(effective: ContentRef?, media: File): File =
        effective?.takeIf { FileRefs.isFile(it) }?.let { File(FileRefs.path(it)) } ?: media

    private fun locator(app: Context): AndroidHomeLocator = locator ?: AndroidHomeLocator(app).also { locator = it }

    /**
     * Brings [root] to today's folder layout ([LayoutMove]) the first time this process answers it, before any reader
     * has it: one reading the new places of a root still in the old layout would find nothing, and its next write would
     * then win over the file that has not moved yet. Another root (a new home, the media home while the home is away) is
     * checked in its turn, and one that cannot be read now (its card out, access off) when it can. Never from the game process: the
     * menu process owns the root, and a game gets it from there ([settled]).
     */
    private fun ensureLayout(app: Context, root: File) {
        if (layoutRoot == root.path || AppProcess.isGame()) return
        synchronized(layoutLock) {
            if (layoutRoot == root.path) return
            val data = File(root, ".userdata")
            if (!data.isDirectory || !data.canRead()) return
            if (LayoutMove.due(root)) moveLayout(app, root)
            layoutRoot = root.path
        }
    }

    /** [LayoutMove] on [root] now; a failure is logged and the root is tried again by the next process. */
    private fun moveLayout(app: Context, root: File) {
        runCatching {
            val moved = LayoutMove.run(root) { SharedSaves.gamesByConsole(AndroidLibraryIndexStore.current(app)) }
            NxLog.i(TAG, "moved $moved files of ${root.path} to the folders by console")
        }.onFailure { NxLog.w(TAG, "moving ${root.path} to the folders by console failed", it) }
    }

    /**
     * One root for a whole session. The game process asks the menu process, which owns the home choice and has brought
     * the root to today's layout: a Binder call, so never on the main thread.
     */
    fun settled(context: Context): File =
        if (AppProcess.isGame()) File(PrefsProvider.channel(context).call(PrefsProvider.METHOD_DATA_ROOT_SETTLED, "data-root", emptyMap())[PrefsProvider.RESULT_PATH] as String)
        else of(context)

    /** App-private storage: caches, credentials and art. */
    fun private(context: Context): File = NxStorage.root(context)
}
