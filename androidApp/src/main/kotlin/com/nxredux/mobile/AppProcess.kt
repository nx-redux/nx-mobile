package com.nxredux.mobile

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.system.ErrnoException
import android.system.Os
import java.io.File

/**
 * Which of the app's processes this is. The game screen runs in its own `:game` process, whose Application must not
 * start work the menu process owns (moving data, clearing the update download and its notice).
 */
object AppProcess {
    const val GAME_SUFFIX = ":game"

    @Volatile private var game: Boolean? = null

    /** [processName] is the game process's (the package name plus [GAME_SUFFIX]). */
    fun isGameName(processName: String): Boolean = processName.endsWith(GAME_SUFFIX)

    /** This process is the game process. Cached: the name never changes while the process lives. */
    fun isGame(): Boolean {
        game?.let { return it }
        val result = isGameName(processName())
        game = result
        return result
    }

    private fun processName(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) return Application.getProcessName() ?: ""
        // NUL-terminated: the name is followed by padding zeros.
        return try {
            File("/proc/self/cmdline").readBytes().toString(Charsets.UTF_8).substringBefore('\u0000')
        } catch (e: java.io.IOException) {
            ""
        }
    }

    /**
     * A process of this app is at [pid]. Signal 0 delivers nothing and only says whether this app may signal the pid:
     * not one that is gone, nor another app's after the pid was recycled. A build that is not debuggable cannot read
     * its other process's `/proc` entry, so that cannot be the test.
     */
    fun exists(pid: Int): Boolean = try {
        Os.kill(pid, 0)
        true
    } catch (e: ErrnoException) {
        false
    }

    /**
     * The name the system has for this app's process [pid], or null when it lists none. A live process can be
     * unlisted: the system leaves out one that is hung or crashing, so null alone does not mean gone ([exists] does).
     */
    fun nameOf(context: Context, pid: Int): String? {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return runCatching { am.runningAppProcesses }.getOrNull()?.firstOrNull { it.pid == pid }?.processName
    }

    /** A process of this app (the menu's or the game's) by pid, or this very one. */
    fun aliveCheck(): (Int) -> Boolean {
        val mine = android.os.Process.myPid()
        return { pid -> pid == mine || exists(pid) }
    }
}
