package com.nxredux.mobile.runner

import android.content.Context
import com.nxredux.mobile.AppProcess
import java.io.File

/**
 * The [LiveGame] record on disk, written by the game screen and read by the menu (another process). A record whose
 * process is gone (killed, crashed) is stale: [current] deletes it. [write] is atomic, so a reader never sees half a record.
 * A file over [MAX_BYTES] is no record (a damaged file system, a foreign file): it is deleted unread, since the menu reads
 * it on every start and a huge one read whole would run the heap out each time.
 */
class LiveGameStore(private val file: File, private val isAlive: (Int) -> Boolean) {
    fun write(game: LiveGame) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(game.encode())
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    /**
     * Removes the record [pid] wrote, not a newer game's from another pid. [launchId] narrows it further for one process
     * holding two screens in turn: a record a newer launch rewrote stays.
     */
    fun clear(pid: Int, launchId: Long? = null) {
        val game = read() ?: return
        if (game.pid == pid && (launchId == null || game.launchId == launchId)) file.delete()
    }

    /** [pid]'s record for [launchId] now says closing ([LiveGame.closing]); a newer launch's record is left alone. */
    fun markClosing(pid: Int, launchId: Long) {
        val game = read() ?: return
        if (game.pid == pid && game.launchId == launchId && !game.closing) write(game.copy(closing = true))
    }

    /** The game alive now, or null; a stale record is deleted. */
    fun current(): LiveGame? {
        val game = read() ?: return null
        if (isAlive(game.pid)) return game
        file.delete()
        return null
    }

    private fun read(): LiveGame? {
        val bytes = try { file.inputStream().use { it.readUpTo(MAX_BYTES + 1) } } catch (e: java.io.IOException) { return null }
        if (bytes.size > MAX_BYTES) { file.delete(); return null }
        return LiveGame.decode(bytes.decodeToString())
    }

    companion object {
        /** Far above any record [LiveGame.encode] writes (a few hundred bytes; a long escaped path stays well under this). */
        const val MAX_BYTES = 64 * 1024

        fun of(context: Context): LiveGameStore {
            val app = context.applicationContext
            val gameName = app.packageName + AppProcess.GAME_SUFFIX
            // Only the game process may take its own pid as live: the menu's pid in a record is never a game.
            val own = if (AppProcess.isGame()) android.os.Process.myPid() else -1
            // A live pid the system does not name is a hung or crashing game: still alive.
            return LiveGameStore(File(app.filesDir, "game-process/live")) { pid ->
                pid == own || (AppProcess.exists(pid) && AppProcess.nameOf(app, pid).let { it == null || it == gameName })
            }
        }

        /**
         * A game screen is alive (playing, suspended in its own task, or closing): the record spans claim to final
         * release, or to the end of the game process.
         */
        fun alive(context: Context): Boolean = of(context).current() != null
    }
}
