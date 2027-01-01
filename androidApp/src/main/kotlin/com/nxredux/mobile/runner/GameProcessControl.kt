package com.nxredux.mobile.runner

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import com.nxredux.mobile.AppProcess
import com.swordfish.libretrodroid.NxLog

/** The broadcast that asks the game process to quit its game (auto state, saves) and end; [EndGameReceiver] gets it. */
fun endGameAction(context: Context): String = context.packageName + ".END_GAME"

/** Extra on the END_GAME broadcast: Kids Mode locks the game; it quits without its auto state (battery save still written). */
const val EXTRA_KIDS_LOCK = "kids_lock"

/** Extra on the END_GAME broadcast: the player left the game for another in the Game Switcher, so it resumes from here, as after Save & Quit. */
const val EXTRA_MOVE_RESUME = "move_resume"

/** What an END_GAME broadcast carries; plain data so it is testable without an Intent. */
data class EndGameSpec(val action: String, val packageName: String, val kidsLock: Boolean, val moveResume: Boolean)

fun endGameSpec(packageName: String, kidsLock: Boolean, moveResume: Boolean = false) =
    EndGameSpec("$packageName.END_GAME", packageName, kidsLock, moveResume)

private fun endGameIntent(spec: EndGameSpec): Intent =
    Intent(spec.action).setPackage(spec.packageName).putExtra(EXTRA_KIDS_LOCK, spec.kidsLock).putExtra(EXTRA_MOVE_RESUME, spec.moveResume)

/** The Kids Mode lock's end request: the game process quits, writes its battery save, and skips the auto state. */
fun kidsLockIntent(context: Context): Intent = endGameIntent(endGameSpec(context.packageName, kidsLock = true))

/**
 * The menu's side of the game process, before every launch: at most one game runs, and a new one never starts beside
 * (or inside) the old one's process. The game still paused in the background is brought back when it is the very one
 * picked ([canBringBack]); any other is asked to quit ([sendEnd]: it writes its auto state and saves, then its process
 * ends), its resume point moving to where the player left it when another game was picked in the Game Switcher. A slow quit
 * (a PS2 or GameCube memory card on a weak device) is never cut short while it shows life: the ending game beats its
 * [heartbeat] ([GameHeartbeat]), and it is killed only once that has not moved for [STALL_MS], or after [CAP_MS] in all.
 * Gone means Android has also handled its death ([gameProcessListed]), so the next launch never lands in the dying
 * process. Blocking: never on the main thread.
 */
class GameProcessControl(
    private val store: LiveGameStore,
    private val sendEnd: (moveResume: Boolean) -> Unit,
    private val killPid: (Int) -> Unit,
    private val bringToFront: () -> Boolean,
    private val sleep: (Long) -> Unit,
    private val heartbeat: () -> String?,
    private val gameProcessListed: () -> Boolean,
    /** Keeps the game process out of Android's cached apps ([GameInUseService]); what it returns lets go. */
    private val holdInUse: (allProcessors: Boolean) -> () -> Unit,
) {
    enum class Decision { START, BROUGHT_BACK }

    fun prepare(session: GameSession): Decision {
        val live = store.current() ?: return Decision.START
        if (live.canBringBack(session) && bringToFront()) return Decision.BROUGHT_BACK
        NxLog.i(TAG_LOG, "ending the game process ${live.pid} before the next launch")
        val another = live.gamePath == null || live.gamePath != session.gamePath
        val letGo = holdInUse(live.coreId != PROCESSOR_BOUND_CORE)
        try {
            sendEnd(session.fromSwitcher && another)
            if (!awaitEnd(live.pid)) {
                killPid(live.pid)
                awaitGone(live.pid, KILL_WAIT_MS)   // a kill is asynchronous: its memory should be back before the next core loads
            }
        } finally {
            letGo()
        }
        awaitUnlisted()
        return Decision.START
    }

    /** True once [pid] is gone; false when its heartbeat stalled for [STALL_MS] or it has had [CAP_MS]. */
    private fun awaitEnd(pid: Int): Boolean {
        var last = heartbeat()   // an earlier game's beat, or this one's from before the ask: only a change counts
        var waited = 0L
        var lastLife = 0L
        while (true) {
            if (store.current()?.pid != pid) return true
            if (waited - lastLife >= STALL_MS || waited >= CAP_MS) {
                NxLog.w(TAG_LOG, "the game process $pid has not ended after $waited ms (last sign of life at $lastLife ms): killing it")
                return false
            }
            sleep(POLL_MS)
            waited += POLL_MS
            val beat = heartbeat()
            if (beat != last) { last = beat; lastLife = waited }
        }
    }

    /** The pid can be gone before Android drops its process record: wait for that, bounded. */
    private fun awaitUnlisted() {
        var waited = 0L
        while (waited < UNLISTED_WAIT_MS && gameProcessListed()) { sleep(POLL_MS); waited += POLL_MS }
    }

    /** True once [pid]'s record is gone (cleared at its final release, or stale with its process). */
    private fun awaitGone(pid: Int, limitMs: Long): Boolean {
        var waited = 0L
        while (true) {
            if (store.current()?.pid != pid) return true
            if (waited >= limitMs) return false
            sleep(POLL_MS)
            waited += POLL_MS
        }
    }

    companion object {
        private const val POLL_MS = 100L
        /** No heartbeat for this long: the ending game is stuck (it beats every [GameHeartbeat.INTERVAL_MS]). */
        const val STALL_MS = 5_000L
        /** However alive it looks, a quit gets no longer than this. */
        const val CAP_MS = 60_000L
        private const val KILL_WAIT_MS = 1_000L
        private const val UNLISTED_WAIT_MS = 2_000L
        /** ARMSX2 plans its threads anew when a paused game is given more processors, and can crash in its last save. */
        private const val PROCESSOR_BOUND_CORE = "armsx2"

        fun of(context: Context): GameProcessControl {
            val app = context.applicationContext
            val store = LiveGameStore.of(app)
            return GameProcessControl(
                store,
                // Foreground: a background broadcast can wait in the queue for many seconds, all of it counted as a stall.
                sendEnd = { moveResume ->
                    app.sendBroadcast(endGameIntent(endGameSpec(app.packageName, kidsLock = false, moveResume)).addFlags(Intent.FLAG_RECEIVER_FOREGROUND))
                },
                killPid = { android.os.Process.killProcess(it) },
                bringToFront = { store.current()?.let { bringGameToFront(app, it.launchId) } == true },
                sleep = { Thread.sleep(it) },
                heartbeat = GameHeartbeat.reader(app),
                gameProcessListed = { gameProcessListed(app) },
                holdInUse = { allProcessors -> GameInUseService.hold(app, allProcessors) },
            )
        }

        private fun gameProcessListed(context: Context): Boolean {
            val name = context.packageName + AppProcess.GAME_SUFFIX
            val procs = runCatching { context.getSystemService(ActivityManager::class.java).runningAppProcesses }.getOrNull() ?: return false
            return procs.any { it.processName == name }
        }

        /**
         * The living game's task to the front, its process and screen as they were ([gameTaskReturn]). False when there is
         * none, as when the game shares the menu's task and the menu itself is on top of it now. The game's own task
         * (launcher mode) by a start with NO_ANIMATION, the one switch Android honours on a task change
         * (AppTask.moveToFront slides). [launchId] is the living screen's, which then ignores it ([GameActivity.onNewIntent]).
         */
        private fun bringGameToFront(context: Context, launchId: Long): Boolean {
            val tasks = runCatching { context.getSystemService(ActivityManager::class.java).appTasks }.getOrNull() ?: return false
            val (task, how) = tasks.map { it to returnOf(it) }.firstOrNull { it.second != GameTaskReturn.NONE } ?: return false
            if (how == GameTaskReturn.START) {
                // No action, data or package: with any, Android would not take it for the root intent ([LibretroRunner]'s).
                val back = Intent(context, GameActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    .putExtra(GameActivity.EXTRA_LAUNCH_ID, launchId)
                if (runCatching { context.startActivity(back) }.onFailure { NxLog.w(TAG_LOG, "could not start the game's task again", it) }.isSuccess) return true
            }
            return runCatching { task.moveToFront() }.onFailure { NxLog.w(TAG_LOG, "could not bring the game back", it) }.isSuccess
        }

        private fun returnOf(task: ActivityManager.AppTask): GameTaskReturn = runCatching {
            val info = task.taskInfo ?: return@runCatching GameTaskReturn.NONE
            gameTaskReturn(info.baseActivity?.className ?: info.baseIntent.component?.className, info.topActivity?.className, GameActivity::class.java.name)
        }.getOrDefault(GameTaskReturn.NONE)
    }
}

/** How a task comes back to the front with the living game in it; [NONE]: the game is not in it. */
internal enum class GameTaskReturn { START, MOVE_TO_FRONT, NONE }

/**
 * For a task with [base] at its root and [top] on top, [game] being the game screen's class. Only the game's own task can
 * be started again: Android finds a task by its root, so for a game on top of the menu's task (launcher mode turned on
 * after it started) a start would open a second game screen.
 */
internal fun gameTaskReturn(base: String?, top: String?, game: String): GameTaskReturn = when (game) {
    base -> GameTaskReturn.START
    top -> GameTaskReturn.MOVE_TO_FRONT
    else -> GameTaskReturn.NONE
}
