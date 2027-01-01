package com.nxredux.mobile.runner

import android.content.Context
import androidx.compose.ui.graphics.asImageBitmap
import com.nxredux.mobile.options.PxRect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * The menu's content area as last laid out, px of its [windowW] x [windowH] window; [area] null: it has not been yet.
 * [taken]: the menu took the request in time; else it still shows the page it had.
 */
data class SwitcherAnswer(val area: PxRect?, val windowW: Int, val windowH: Int, val taken: Boolean = false)

/**
 * The menu process's end of a game's way into the Game Switcher: the game's call ([open], through
 * [com.nxredux.mobile.settings.PrefsProvider]) becomes the request the menu follows.
 */
object SwitcherHandOverHub : SwitcherHandOver {
    /** How long a game's call waits for the menu to have the switcher up. */
    private const val TAKEN_WAIT_MS = 400L

    private class Waiting(val id: Long, val up: CountDownLatch)

    private val ids = AtomicLong()
    private val asked = MutableStateFlow<SwitcherRequest?>(null)
    @Volatile private var waiting: Waiting? = null
    @Volatile private var menu = SwitcherAnswer(null, 0, 0)
    @Volatile private var liveGame: LiveGameStore? = null

    override val requests: StateFlow<SwitcherRequest?> = asked

    /** The menu's area alone: nothing is asked of it. */
    val menuNow: SwitcherAnswer get() = menu

    fun attach(context: Context) { liveGame = LiveGameStore.of(context) }

    /**
     * Asks the menu for the switcher and waits for it, at most [waitMs]. A request nobody took by then stays: a
     * menu that is only starting takes it once its first screen has loaded. Blocking (a Binder thread).
     */
    fun open(gamePath: String, framePath: String?, alive: Boolean, place: PicturePlace?, waitMs: Long = TAKEN_WAIT_MS): SwitcherAnswer {
        val frame = framePath?.let { ResumeCover.decode(File(it)) }?.asImageBitmap()
        val wait = Waiting(ids.incrementAndGet(), CountDownLatch(1))
        waiting = wait
        asked.value = SwitcherRequest(wait.id, gamePath, frame, alive, place)
        val taken = wait.up.await(waitMs, TimeUnit.MILLISECONDS)
        return menu.copy(taken = taken)
    }

    /** The request goes with it, or a menu created again later would open the switcher for it once more. */
    override fun taken(id: Long) {
        asked.update { request -> request?.takeIf { it.id != id } }
        waiting?.takeIf { it.id == id }?.up?.countDown()
    }

    override fun gameAlive(gamePath: String): Boolean = liveGame?.current()?.let { it.gamePath == gamePath && !it.closing } == true

    override fun menuArea(area: PxRect, windowW: Int, windowH: Int) { menu = SwitcherAnswer(area, windowW, windowH) }
}
