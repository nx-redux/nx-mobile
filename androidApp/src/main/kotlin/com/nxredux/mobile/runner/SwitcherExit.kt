package com.nxredux.mobile.runner

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Looper
import android.widget.FrameLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.nxredux.mobile.R
import com.nxredux.mobile.launcher.bringHomeTaskToFront
import com.nxredux.mobile.netplay.NetplaySession
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.settings.PrefsProvider
import com.nxredux.mobile.skin.GlassScreen
import com.nxredux.mobile.ui.games.SWITCHER_CARD_CORNER_DP
import com.nxredux.mobile.ui.games.switcherCardSlot
import com.nxredux.mobile.ui.games.switcherSharesScreen
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.LibretroNetplay
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.math.abs

/** What [SwitcherExit] needs from [GameActivity]: what refuses the switcher, and holding, playing on and quitting. */
internal interface SwitcherExitHost : GameScreenHost {
    val settings: AndroidAppSettings
    val gameReady: Boolean
    val menuOpen: Boolean
    val canSaveStates: Boolean
    val netplayNow: NetplaySession?
    val dualMode: DualMode
    /** Stops the core and lets go of the game's held input, as the menu does. */
    fun holdForSwitcher()
    /** Plays on, unless something else holds the game too. */
    fun playOnAfterSwitcher()
    fun quitGame(chosen: Boolean, autoState: Boolean)
    /** Says over the card that the game is saving; the result takes the notice away. */
    fun showSwitcherSaving(): () -> Unit
}

/**
 * The running game's way into the menu's Game Switcher. The game is held and a copy of its picture shrinks to the
 * switcher's card while the menu's process puts the switcher up with this game as its first card; then the game leaves
 * the screen with no animation, the card on the same pixels. Where a skin has the menu in another window than the
 * picture, the copy stays on the picture and that is a plain cut. In launcher mode it stays alive behind the menu. Sharing
 * the menu's task it writes its resume point first, the card holding meanwhile, and only once that is on disk asks the
 * menu and quits, the menu being what lies under it; a game whose save failed plays on. Main thread only.
 */
internal class SwitcherExit(
    private val host: SwitcherExitHost,
    private val saves: SaveSession,
    private val renderer: FrontendRenderer,
    private val padLayout: PadLayoutController,
) {
    private val activity get() = host.activity
    private val root: FrameLayout by lazy { activity.findViewById(R.id.root) }
    private val shrink by lazy { SwitcherShrink(activity, root) }
    private val ownTask get() = activity.intent.getBooleanExtra(GameActivity.EXTRA_OWN_TASK, false)

    private val hold = SwitcherHold()
    private val opening get() = hold.opening
    private var leaving = false      // [opening] in the shared task: the quit under way is this exit's
    private var shrunk = false       // the copy is on its card (or there is none)
    private var answered = false     // the menu's call is over, with an answer or not
    private var menuUp = false       // it took the request: the switcher is up
    private var card: PxRect? = null
    private var finish: (() -> Unit)? = null   // the quit's finish, kept until the two are in ([holdFinish])
    private var steps: Job? = null    // the call to the menu, then the wait to be hidden
    private var uncover: Job? = null
    private var saveFailed = false   // to be said once the game plays on
    private var savingWait: Job? = null
    private var dropSaving: (() -> Unit)? = null   // the saving notice is up
    private var turns = 0   // a capture or a save that ends after a stop belongs to no later press

    /** The core is held for the switcher: also behind the menu, until the game is back on screen. */
    val holding: Boolean get() = hold.holding

    /** The finish now is a cut: the menu under this screen has the switcher up, its card where the copy is. */
    val cutsToMenu: Boolean get() = leaving && menuUp

    fun open() {
        // Without a library path (the DS menu, a Download Play row) the switcher has no card for this game.
        val gamePath = activity.intent.getStringExtra(GameActivity.EXTRA_GAME_PATH) ?: return
        // A game that was a netplay session's may have no states to save, whatever its core can do.
        val canSaveStates = host.canSaveStates && saves.saveStates != null
        val refusal = switcherRefusal(
            netplay = host.netplayNow != null, inRoom = LibretroNetplay.dsInRoom(), ready = host.gameReady, resumePending = saves.resumePending,
            quitting = host.quitting, opening = opening, menuOpen = host.menuOpen, ownTask = ownTask,
            saveOnQuit = host.settings.saveOnQuit, canSaveStates = canSaveStates,
        )
        if (refusal != null) {
            if (refusal == SwitcherRefusal.NO_RESUME_POINT) {
                host.toast(if (canSaveStates) "Turn on Save on quit to use the Game Switcher" else "The Game Switcher needs save states")
            }
            return
        }
        val turn = ++turns
        hold.begin()
        saveFailed = false
        shrunk = false
        answered = false
        menuUp = false
        card = null
        uncover?.cancel()
        shrink.remove()
        host.holdForSwitcher()
        // With a second display in use the picture and the menu may be on different screens: a plain cut.
        val from = if (host.dualMode == DualMode.OFF) pictureInRoot() else null
        if (from == null) return depart(gamePath, null, null, null)
        val menuArea = host.lifecycleScope.async { askArea() }
        var gone = false
        val go = { frame: Bitmap? ->
            if (!gone) {
                gone = true
                host.lifecycleScope.launch {
                    val area = menuArea.await()
                    if (opening && turn == turns && !host.quitting) depart(gamePath, frame, from.takeIf { frame != null }, area)
                }
            }
        }
        val noFrame = host.lifecycleScope.launch {
            delay(FRAME_WAIT_MS)
            go(null)
        }
        saves.captureThumbnail(fullSize = true) { frame ->
            noFrame.cancel()
            go(frame)
        }
    }

    /** [menuArea]: where the switcher will be, when the menu said so for this window. */
    private fun depart(gamePath: String, frame: Bitmap?, from: PxRect?, menuArea: PxRect?) {
        shrunk = true
        if (frame != null && from != null) {
            shrink.show(frame, from, gameArea())   // also with no card to shrink to: it covers the game's way back
            cardFor(menuArea ?: cardArea(), from)?.let(::shrinkTo)
        }
        if (ownTask) return askForSwitcher(gamePath, frame, from, alive = true)
        val turn = turns
        savingWait = host.lifecycleScope.launch {
            delay(SAVING_NOTICE_MS)
            dropSaving = host.showSwitcherSaving()
        }
        saves.writeBeforeSwitcher { written -> if (turn == turns) afterSave(written, gamePath, frame, from) }
    }

    /** Nothing of the quit has begun until here, nor has the menu heard of it: a failed save has only the hold to undo. */
    private fun afterSave(written: Boolean, gamePath: String, frame: Bitmap?, from: PxRect?) {
        when (afterSwitcherSave(written, opening, host.quitting)) {
            SwitcherSaveStep.CLOSE -> {
                savingWait?.cancel()   // a notice already up stays until the screen goes
                leaving = true
                host.quitGame(chosen = true, autoState = false)   // the resume point just written is kept
                askForSwitcher(gamePath, frame, from, alive = false)
            }
            SwitcherSaveStep.STAY -> {
                saveFailed = true
                giveUp()
            }
            SwitcherSaveStep.NOTHING -> Unit
        }
    }

    private fun endSavingNotice() {
        savingWait?.cancel()
        dropSaving?.invoke()
        dropSaving = null
    }

    private fun askForSwitcher(gamePath: String, frame: Bitmap?, from: PxRect?, alive: Boolean) {
        val place = from?.let { PicturePlace(root.width, root.height, it.x, it.y, it.width, it.height) }
        steps = host.lifecycleScope.launch {
            val answer = askMenu(gamePath, frame, alive, place)
            answered = true
            menuUp = answer?.taken == true
            if (answer == null) return@launch giveUp()
            val area = answer.areaHere()
            if (area != null && from != null && shrink.shown) cardFor(area, from)?.takeUnless { it.sameAs(card) }?.let(::shrinkTo)
            leaveWhenReady()
        }
    }

    /** The menu's own area (its skin may not be the game's), if it is known for this very window. */
    private fun SwitcherAnswer.areaHere(): PxRect? = area?.takeIf { windowW == root.width && windowH == root.height }

    /** [areaHere] before anything moves; null when the menu is not there to say it in [AREA_WAIT_MS]. */
    private suspend fun askArea(): PxRect? {
        val app = activity.applicationContext
        return withTimeoutOrNull(AREA_WAIT_MS) {
            CoroutineScope(Dispatchers.IO).async { PrefsProvider.switcherArea(app) }.await()
        }?.areaHere()
    }

    /** Null when the call failed or gave no answer in [ANSWER_WAIT_MS]; the call blocks, so it runs apart from the wait. */
    private suspend fun askMenu(gamePath: String, frame: Bitmap?, alive: Boolean, place: PicturePlace?): SwitcherAnswer? {
        val app = activity.applicationContext
        return withTimeoutOrNull(ANSWER_WAIT_MS) {
            CoroutineScope(Dispatchers.IO).async {
                PrefsProvider.switcherOpen(app, gamePath, frame?.let { writeFrame(File(app.cacheDir, FRAME_DIR), it) }, alive, place)
            }.await()
        }
    }

    private fun writeFrame(dir: File, frame: Bitmap): String? = runCatching {
        val file = nextFrameFile(dir)
        check(file.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, FRAME_QUALITY, it) }) { "not encoded" }
        file.absolutePath
    }.onFailure { NxLog.w(TAG_LOG, "could not write the switcher's frame", it) }.getOrNull()

    private fun shrinkTo(to: PxRect) {
        card = to
        shrunk = false
        shrink.shrinkTo(to, SWITCHER_CARD_CORNER_DP * density) {
            shrunk = true
            leaveWhenReady()
        }
    }

    private fun leaveWhenReady() {
        if (!opening || !shrunk || !answered) return
        if (leaving) return runFinish()
        if (host.quitting) return   // its finish leaves the screen
        activity.bringHomeTaskToFront()
        steps = host.lifecycleScope.launch {
            delay(HIDDEN_WAIT_MS)
            giveUp()   // still on screen: the menu never covered the game
        }
    }

    /**
     * No switcher after all: the copy goes and the game plays on, or its quit ends as a plain Save & Quit. A game not
     * resumed (a menu slow to start is still coming over it) stays held under its card until [onResume].
     */
    private fun giveUp() {
        if (!leaving && !host.quitting && !hold.giveUp(host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))) return endSavingNotice()
        shrink.remove()
        shrunk = true
        if (leaving) runFinish() else if (!host.quitting) playOn()
    }

    /**
     * True while a shared-task exit still waits for the shrink or the menu: [run] is kept and called once both are in.
     * Never off the main thread: a hung core's finish ([GameActivity.finish]) comes with the main thread stuck.
     */
    fun holdFinish(run: () -> Unit): Boolean {
        if (Looper.myLooper() != Looper.getMainLooper()) return false
        if (!leaving || (shrunk && answered)) return false
        finish = run
        return true
    }

    private fun runFinish() {
        val run = finish ?: return
        finish = null
        run()
    }

    /** Off the screen: behind the menu, or the player left some other way in the middle of it. */
    fun onStop() {
        steps?.cancel()
        uncover?.cancel()
        endSavingNotice()
        if (holding) shrink.restore() else shrink.remove()
        hold.stop()
        leaving = false
        runFinish()
    }

    /** Back on screen, not only paused for a moment on the way out: the game plays on. */
    fun onResume() {
        if (!hold.resume(host.quitting)) return
        shrink.restore()   // still on its card when the game was only paused
        playOn()
    }

    /** The hold is off ([hold]) and the screen resumed, or resuming. */
    private fun playOn() {
        endSavingNotice()
        host.playOnAfterSwitcher()
        if (saveFailed) host.toast("Could not save resume point")
        saveFailed = false
        if (!shrink.shown) return
        val view = host.retroView ?: return shrink.remove()
        uncover = host.lifecycleScope.launch {
            val settle = CoverSettle(ResumeCover.SETTLE_FRAMES, ResumeCover.SETTLE_MAX_FRAMES)
            withTimeoutOrNull(UNCOVER_WAIT_MS) {
                view.getGLRetroEvents().filter { it is GLRetroView.GLRetroEvents.FrameRendered }
                    .first { settle.frame(view.getGameGeometry().toList()) }
            }
            shrink.fadeOut()
        }
    }

    private val density get() = activity.resources.displayMetrics.density

    /** Where the frame a full-size capture keeps is drawn: the picture, cut to the game view as the copy is. */
    private fun pictureInRoot(): PxRect? {
        val view = host.retroView?.takeIf { it.width > 0 && it.height > 0 } ?: return null
        val crop = thumbnailCrop(renderer.thumbnailSource().picture, view.width, view.height)
        val at = crop?.let { Rect(it.x, it.y, it.x + it.width, it.y + it.height) } ?: Rect(0, 0, view.width, view.height)
        root.offsetDescendantRectToMyCoords(view, at)
        return at.toPxRect()
    }

    private fun gameArea(): PxRect {
        val game = activity.findViewById<FrameLayout>(R.id.gameContainer)
        return Rect(game.left, game.top, game.right, game.bottom).toPxRect()
    }

    /** The menu's area as far as this screen can tell: its skin's screen, else the game's whole area. */
    private fun cardArea(): PxRect {
        val skin = padLayout.takeIf { it.skinShown }?.skinPlacement() ?: return gameArea()
        return CARD_GLASSES.firstNotNullOfOrNull { skin.glass(it)?.rect } ?: gameArea()
    }

    /** The card in [area] for the picture at [from]; null in an area too small for one, or in another window than it. */
    private fun cardFor(area: PxRect, from: PxRect): PxRect? =
        switcherCardSlot(area, density).takeIf { it.width >= 1f && it.height >= 1f && switcherSharesScreen(area, from) }

    private companion object {
        const val FRAME_DIR = "switcher"
        const val FRAME_QUALITY = 95
        /** A capture that has not answered by then goes without its picture: a plain cut. */
        const val FRAME_WAIT_MS = 1_000L
        /** How long the save may take before a notice says so: a quick one shows nothing. */
        const val SAVING_NOTICE_MS = 300L
        /** Past this the press would feel late: the game's own guess at the menu's area does ([cardArea]). */
        const val AREA_WAIT_MS = 150L
        /** The menu's process may have to start first. */
        const val ANSWER_WAIT_MS = 3_000L
        /** A game still on screen this long after asking for the menu plays on. */
        const val HIDDEN_WAIT_MS = 1_500L
        /** The copy goes even when no frame comes (the game held by something else). */
        const val UNCOVER_WAIT_MS = 1_000L
        val CARD_GLASSES = listOf(GlassScreen.PICTURE, GlassScreen.TOP, GlassScreen.STACK)

        fun Rect.toPxRect() = PxRect(left.toFloat(), top.toFloat(), width().toFloat(), height().toFloat())

        fun PxRect.sameAs(other: PxRect?): Boolean =
            other != null && abs(x - other.x) < 1f && abs(y - other.y) < 1f && abs(width - other.width) < 1f && abs(height - other.height) < 1f
    }
}

/**
 * A new file in [dir] for a frame on its way to the menu. A call given up on may still be reading its own, so no file is
 * written twice and the newest one stays; the ones before it go.
 */
internal fun nextFrameFile(dir: File): File {
    dir.mkdirs()
    dir.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(1).forEach { it.delete() }
    return File.createTempFile("live", ".jpg", dir)
}
