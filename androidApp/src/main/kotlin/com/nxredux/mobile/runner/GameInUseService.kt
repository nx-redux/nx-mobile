package com.nxredux.mobile.runner

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.IBinder
import com.swordfish.libretrodroid.NxLog

/**
 * In the game process, with nothing to do: while the menu is bound to it, Android counts the ending game as in use. A
 * closed game screen otherwise makes the process a cached app at once, and Android (11 and later) may then compress its
 * memory: a large game stands still for seconds in the middle of its teardown, with the next one waiting for it.
 */
class GameInUseService : Service() {
    private val binder = Binder()

    override fun onBind(intent: Intent): IBinder = binder

    companion object {
        /**
         * Holds the game process in use until the returned call. Let go once it has died: Android starts a bound service
         * again. [allProcessors]: lifted off the few slow processors Android leaves a paused game, where a 3DS game's last
         * save takes three times as long.
         */
        fun hold(context: Context, allProcessors: Boolean): () -> Unit {
            val connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName, service: IBinder) {}
                override fun onServiceDisconnected(name: ComponentName) {}
            }
            val flags = if (allProcessors) Context.BIND_AUTO_CREATE else Context.BIND_AUTO_CREATE or Context.BIND_NOT_FOREGROUND
            // A failed bind only means a slower end; its connection is still to be unbound.
            val bound = runCatching { context.bindService(Intent(context, GameInUseService::class.java), connection, flags) }
                .getOrDefault(false)
            if (!bound) NxLog.w("NXAPP", "could not hold the ending game process in use")
            return { runCatching { context.unbindService(connection) } }
        }
    }
}
