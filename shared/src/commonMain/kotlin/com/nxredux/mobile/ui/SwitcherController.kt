package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.SwitcherHandOver
import com.nxredux.mobile.runner.SwitcherLive
import com.nxredux.mobile.runner.SwitcherRequest
import com.nxredux.mobile.runner.SwitcherReturnMark
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.storage.Recents
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.UserDataStore
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/** What the Game Switcher needs from [AppState]: launches, the main menu to fall back on, its rows, and the recents' lock. */
internal interface SwitcherHost {
    fun kidsLocked(): Boolean
    fun navStep(motion: NavMotion)
    /** A recents line resolved against the playable cache; null when hidden, coreless or not indexed. */
    fun resolveOne(path: String): Listed?
    /** A game started from the switcher ([LaunchController.launchFromSwitcher]); null when refused before it started. */
    fun launch(entry: Listed, fresh: Boolean): Job?
    /** A launch is already on its way. */
    fun launching(): Boolean
    /** The main menu on its current tab with that tab's remembered row: where a switcher with no snapshot closes to. */
    fun menuWithItsRow(): Pair<Screen, ListSelection>
    /** Home's own view for the rows on screen now. */
    fun publishHomeView()
    fun swapMainRows()
    fun refreshResume()
    suspend fun refreshMainRows()
    suspend fun rebuildMainRows()
    /** recent.txt's read-modify-write lock, shared with every other writer. */
    val recentsLock: Mutex
}

/** What a launch tells the switcher ([LaunchController]): a load still under way stops, and the runner's call sets the return. */
internal interface LaunchSwitcher {
    /** A switcher still loading is abandoned (a launch, Home or B came first). */
    fun cancelLoad()
    /** The runner is being called for a game; [fromSwitcher]: it was resumed from the switcher, whose return is armed only here (a refused launch never arms it). */
    fun onRunnerCalled(fromSwitcher: Boolean)
}

/** A game takes the screen within a second or two of its launch; past this it never covered the menu, which shows again. */
const val GAME_STALL_MS = 10_000L

/** How often a live card's game is looked for: it may be ended behind the menu at any time. */
private const val LIVE_CHECK_MS = 1_000L

/**
 * The Game Switcher (SELECT on the menu or a list, or a running game's request, [openFromGame]): the resumable recents as
 * cards, a game opened over it (it stays up under the game and comes back after), Y Remove, and reopening it after a game
 * resumed from it ([returns], kept on disk so a menu process started later reopens it too).
 */
internal class SwitcherController(
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val settings: AppSettings,
    private val userData: UserDataStore,
    private val returns: SwitcherReturnMark?,
    private val handOver: SwitcherHandOver?,
    private val host: SwitcherHost,
    private val compute: CoroutineContext,
) : LaunchSwitcher {
    private var beforeSwitcher: Pair<Screen, ListSelection>? = null
    private var switcherJob: Job? = null   // switcher entries loading
    private var switcherRemoval: Job? = null   // the switcher's last Y Remove write (chained after the one before)
    private var growing: String? = null   // the game whose launch waits for its card's grow ([onSwitcherGrown])
    private var inFront = true   // the menu is on screen ([onForeground], [onBackground])
    private var covered = false   // the menu left the screen since the switcher's last launch
    private var stall: Job? = null   // the wait for that ([letGoUncovered])
    private var liveCheck: Job? = null   // the live card's game being looked for ([watchLive])
    private var switcherReturn = false   // a game resumed from the switcher is running: the menu's next foreground reopens it

    /** [switcherReturn] came from disk (this menu started while, or after, such a game ran): it waits for the first loaded screen. */
    private var switcherRestored = false

    /** A game resumed from the switcher ended: the switcher opens again, once (a list or the main menu; elsewhere, nothing). */
    fun reopenSwitcher() {
        if (!switcherReturn || switcherRestored) return   // a restored one opens once the first screen has loaded ([restoreReturn])
        dropSwitcherReturn()
        openSwitcher()
    }

    /** [switcherReturn] used or overruled: on disk too, so a menu started again later does not reopen the switcher. */
    fun dropSwitcherReturn() {
        switcherReturn = false
        switcherRestored = false
        returns?.clearSwitcherReturn()
    }

    fun openSwitcher() {
        if (host.kidsLocked()) return   // Kids Mode: no game while Locked
        switcherUnderGame = false   // a refused launch's flag never closes a switcher opened since
        val here = screen.value
        if (here !is Screen.Systems && here !is Screen.Games) return
        if (switcherJob?.isActive == true) return   // already loading
        val sel = selection.value
        switcherJob = scope.launch {
            val entries = switcherEntries()
            if (screen.value !== here) return@launch   // user navigated or launched meanwhile
            beforeSwitcher = here to sel
            host.navStep(NavMotion.SWITCHER_OPEN)
            screen.value = Screen.Switcher(entries, 0)
        }
    }

    /**
     * A running game asked for the switcher: it opens over whatever page is up, that game's card first and live
     * ([Screen.Switcher.live]). A cut, as the game's own picture is what moves. A switcher that stayed up under the game
     * is refreshed in place, over the page it already had.
     */
    fun openFromGame(request: SwitcherRequest) {
        if (host.kidsLocked()) { handOver?.taken(request.id); return }   // Kids Mode: no game while Locked
        // The menu's return to the front, before or after this, must neither reload these cards nor open the switcher again.
        switcherUnderGame = false
        dropSwitcherReturn()
        switcherJob?.cancel()
        val job = scope.launch {
            var first: SwitcherEntry?
            var entries: List<SwitcherEntry>
            do {   // a rescan begun during the read: its library is the one to read
                screen.first { it !is Screen.Loading }
                first = host.resolveOne(request.gamePath)?.takeUnless { it.system.android }
                    ?.let { SwitcherEntry(it.system, it.game, userData.resumeInfo(it.system.tag, it.game.fileName)) }
                entries = switcherEntries()
            } while (screen.value is Screen.Loading)
            if (host.kidsLocked()) return@launch   // locked during the read
            val live = first?.let { SwitcherLive(it.game.path, request.frame, reload = !request.alive, place = request.place) }
            if (screen.value !is Screen.Switcher) beforeSwitcher = screen.value to selection.value
            stall?.cancel()   // the last launch's card is gone
            screen.value = Screen.Switcher(listOfNotNull(first) + entries.filter { it.game.path != first?.game?.path }, 0, live = live)
            watchLive(live)
            rebuildRowsBehind()
        }
        switcherJob = job
        job.invokeOnCompletion { handOver?.taken(request.id) }   // up, or dropped: the game must not wait on either
    }

    /** [entry] is the game the switcher was opened from, still there to go back to. */
    fun isLive(s: Screen.Switcher, entry: SwitcherEntry): Boolean = s.live?.gamePath == entry.game.path

    /** The switcher on screen, while [live] is its live card. */
    private fun switcherWith(live: SwitcherLive): Screen.Switcher? = (screen.value as? Screen.Switcher)?.takeIf { it.live === live }

    /**
     * Looks for [live]'s game while its card is up; once it is gone the card is a recent like the others, with the resume
     * point the game left. A game that closed at the combo is not looked for, nor any while the menu is in the background
     * ([onForeground] looks again). The look reads a file and asks Android for its processes: off the main thread.
     */
    private fun watchLive(live: SwitcherLive?) {
        liveCheck?.cancel()
        if (live == null || live.reload || handOver == null || !inFront) return
        liveCheck = scope.launch {
            do {
                delay(LIVE_CHECK_MS)
                if (switcherWith(live) == null) return@launch   // another page took over
            } while (withContext(compute) { handOver.gameAlive(live.gamePath) })
            val card = switcherWith(live)?.let { s -> s.entries.firstOrNull { isLive(s, it) } }
            val left = card?.let { it.copy(resume = shownResume(userData.resumeInfo(it.system.tag, it.game.fileName))) }
            val s = switcherWith(live) ?: return@launch
            screen.value = s.copy(entries = s.entries.map { if (left != null && isLive(s, it)) left else it }, live = null)
            rebuildRowsBehind()
        }
    }

    /** [info] as a card holds it: with A resumes off, A starts every game fresh, so the slot goes and its picture stays. */
    private fun shownResume(info: ResumeInfo): ResumeInfo = if (settings.aResumes) info else info.copy(slot = null)

    /** Each recent resolved against the index by [matches], with no SAF call. A recent not in the index is hidden, not dropped from recent.txt. */
    private suspend fun switcherEntries(): List<SwitcherEntry> =
        userData.readRecents().mapNotNull { recent ->
            val e = host.resolveOne(recent.path)?.takeUnless { it.system.android } ?: return@mapNotNull null   // never one (not recorded): kept out anyway
            val info = userData.resumeInfo(e.system.tag, e.game.fileName)
            // Without Save on quit no game keeps a hidden state: every recent stays, and A starts it fresh.
            if (info.canResume || !settings.saveOnQuit) SwitcherEntry(e.system, e.game, shownResume(info)) else null
        }.distinctBy { it.game.path }   // a hidden copy's line and its home game's are one game

    /**
     * A game was opened from the switcher, which stays up under it the whole game: the game opens over it and Save & Quit
     * cuts back to it, with no slide either way ([refreshSwitcher] on the way back).
     */
    private var switcherUnderGame = false

    /** Home's rows were rebuilt after a game the switcher stayed up over: its close swaps them in ([closeSwitcher]). */
    private var switcherRowsRebuilt = false

    override fun onRunnerCalled(fromSwitcher: Boolean) {
        switcherReturn = fromSwitcher
        liveCheck?.cancel()
        (screen.value as? Screen.Switcher)?.let { screen.value = it.copy(live = null, held = (it.live ?: it.held).takeIf { inFront }, launched = it.grown) }
    }

    /**
     * Back in the foreground: when the switcher stayed up over the game, the action that takes it back (read now, run
     * by the caller once its other returns are done); else null. The flag is used up either way.
     */
    fun onForeground(): (() -> Unit)? {
        inFront = true
        endGrow()
        watchLive((screen.value as? Screen.Switcher)?.live)
        val back = switcherUnderGame && screen.value is Screen.Switcher
        switcherUnderGame = false
        return if (back) ::backUnderGame else null
    }

    /**
     * The menu is in front again, or its game never covered it: the grown card is back in its row, the card of the game
     * before it is a recent's, and a launch still waiting on the grow is dropped.
     */
    private fun endGrow() {
        growing = null
        stall?.cancel()
        (screen.value as? Screen.Switcher)?.takeIf { it.grown || it.held != null }?.let { screen.value = it.copy(grown = false, launched = false, held = null) }
    }

    /**
     * A launched game's screen went, or never came, without covering the menu: as [endGrow], and the cards are read again,
     * as the launch had the game before it save and end. The switcher's return stays: the game may play on another display.
     */
    fun onGameNotShown() {
        val called = switcherUnderGame && switcherReturn
        endGrow()
        if (called) refreshSwitcher(stay = true)
    }

    /**
     * Back from the game the switcher stayed up over: its return is used up, Home's rows are rebuilt behind it (swapped
     * in at its close), and its cards read again in place.
     */
    private fun backUnderGame() {
        dropSwitcherReturn()
        rebuildRowsBehind()
        refreshSwitcher()
    }

    /** Home's rows follow the game just played, behind the switcher: swapped in at its close. */
    private fun rebuildRowsBehind() {
        switcherRowsRebuilt = true
        scope.launch { host.rebuildMainRows() }
    }

    /**
     * A on card [index]: a card whose picture is the game's own frame grows to the game's place first ([onSwitcherGrown]
     * launches it then); any other launches now.
     */
    private fun open(s: Screen.Switcher, index: Int) {
        val entry = s.entries.getOrNull(index) ?: return
        val at = s.copy(index = index)
        if (grows(at, entry)) {
            growing = entry.game.path
            screen.value = at.copy(grown = true)
        } else {
            screen.value = at
            launchFromSwitcher(at, entry)
        }
    }

    /**
     * [entry]'s card shows what its game opens on: the running game's frame, or that of the save it resumes. A game still
     * running that came with no frame (a second display in use) shows an older save's, so it opens at once.
     */
    private fun grows(s: Screen.Switcher, entry: SwitcherEntry): Boolean {
        val live = s.live?.takeIf { isLive(s, entry) }
        if (live != null && !live.reload) return live.frame != null
        return live?.frame != null || entry.resume.canResume && entry.resume.previewPath != null
    }

    /** The grown card is at its game's place: the launch it waited for, once. */
    fun onSwitcherGrown() {
        val path = growing ?: return
        growing = null
        val s = (screen.value as? Screen.Switcher)?.takeIf { it.grown } ?: return
        // The live game may have gone meanwhile, and its frame with it.
        val entry = s.entries.getOrNull(s.index)?.takeIf { it.game.path == path && grows(s, it) }
        if (entry == null || host.launching()) endGrow() else launchFromSwitcher(s, entry)
    }

    /**
     * The game opens over the switcher, which stays ([switcherUnderGame]), on the save it has by then, which may be newer
     * than its card's. A launch that never reaches the runner (the game gone, a transfer running: its refusals) is
     * [refused]. The live card never starts fresh, whatever A resumes says: that would replace the game it goes back to.
     */
    private fun launchFromSwitcher(s: Screen.Switcher, entry: SwitcherEntry) {
        switcherUnderGame = true
        covered = false
        stall?.cancel()
        switcherReturn = false   // an earlier game's, that never took the menu away: this launch's own is set at the runner's call
        val job = host.launch(Listed(entry.system, entry.game), fresh = !settings.aResumes && !isLive(s, entry)) ?: return refused()
        scope.launch {
            job.join()
            if (switcherUnderGame && !switcherReturn) refused()   // it never reached the runner
            else letGoUncovered()
        }
    }

    /**
     * The launch is over: a card still grown, or held as the game's before it, is let go [GAME_STALL_MS] later with the
     * menu never covered. Its game opened on another display, or never came forward, and nothing else would tell. From
     * the launch's end, as the game before it may take a minute to end.
     */
    private fun letGoUncovered() {
        val s = screen.value as? Screen.Switcher ?: return
        if (covered || !s.launched && s.held == null) return
        stall = scope.launch {
            delay(GAME_STALL_MS)
            if (!covered) onGameNotShown()
        }
    }

    /**
     * The menu left the screen: under its game, if one was launched. A held card's frame, a whole window's picture, would
     * stay in memory for that game's whole session.
     */
    fun onBackground() {
        inFront = false
        covered = true
        liveCheck?.cancel()
        (screen.value as? Screen.Switcher)?.takeIf { it.held != null }?.let { screen.value = it.copy(held = null) }
    }

    /** A grown card shrinks back into its row, the error over it. Otherwise the switcher closes, so B and the error land on its page. */
    private fun refused() {
        if ((screen.value as? Screen.Switcher)?.grown != true) return closeSwitcher()
        switcherUnderGame = false
        endGrow()
    }

    /**
     * The switcher back on screen after its game: its cards read again (the game just played first, the latest recent),
     * in place; none left resumable, it closes. [stay]: the menu was in sight all along, so the selection and its question
     * stay on their game.
     */
    private fun refreshSwitcher(stay: Boolean = false) {
        val here = screen.value as? Screen.Switcher ?: return
        switcherJob?.cancel()
        switcherJob = scope.launch {
            val entries = switcherEntries()
            if (screen.value !== here) return@launch   // the user moved on meanwhile
            if (entries.isEmpty()) return@launch closeSwitcher(slide = false)
            val selected = here.entries.getOrNull(here.index)?.game?.path
            val at = if (stay) entries.indexOfFirst { it.game.path == selected } else -1
            screen.value = here.copy(entries = entries, index = at.coerceAtLeast(0), confirmRemove = here.confirmRemove && at >= 0, held = null)
        }
    }

    /** Back to the page the switcher opened over; [slide]: the switcher's slide down (none: an instant swap). */
    fun closeSwitcher(slide: Boolean = true) {
        val (back, backSelection) = beforeSwitcher ?: host.menuWithItsRow()
        beforeSwitcher = null
        switcherUnderGame = false
        growing = null
        stall?.cancel()
        liveCheck?.cancel()
        if (slide) host.navStep(NavMotion.SWITCHER_CLOSE)
        screen.value = back
        host.publishHomeView()   // the restored Home rows' own view, not one built while the switcher was up
        selection.value = backSelection
        // After a game the switcher stayed up over, the tabs were rebuilt (Continue's new resume frame): those, not the
        // snapshot. Otherwise the snapshot stays, with its own Home view ([publishHomeView] above).
        if (switcherRowsRebuilt) { switcherRowsRebuilt = false; host.swapMainRows() }
        host.refreshResume()
        // A Y Remove changed recent.txt: once written, rebuild the tabs, so Home's Continue moves past the game (the
        // snapshot above still shows it); the highlight stays on its row where that row is still there.
        switcherRemoval?.let { removal ->
            switcherRemoval = null
            scope.launch { removal.join(); host.refreshMainRows() }
        }
    }

    /** A swipe or a tap picked card [index]; nothing moves where LEFT and RIGHT do nothing ([onSwitcherButton]). */
    fun selectCard(index: Int) {
        val s = screen.value as? Screen.Switcher ?: return
        if (s.grown || s.confirmRemove || host.launching() || index !in s.entries.indices) return
        screen.value = s.copy(index = index)
    }

    fun onSwitcherButton(s: Screen.Switcher, button: NxButton) {
        if (s.grown || host.launching()) return   // its game is on the way
        if (s.confirmRemove) {
            when (button) {
                NxButton.A -> removeFromSwitcher(s)
                NxButton.B, NxButton.SELECT -> screen.value = s.copy(confirmRemove = false)
                else -> Unit
            }
            return
        }
        val at = ListSelection(s.index, s.entries.size)
        when (button) {
            NxButton.LEFT -> screen.value = s.copy(index = at.up(wrap = false).index)
            NxButton.RIGHT -> screen.value = s.copy(index = at.down(wrap = false).index)
            // The switcher stays up while the game opens over it (no slide back to the menu first) and through the game.
            NxButton.A -> open(s, s.index)
            NxButton.Y -> if (s.entries.getOrNull(s.index)?.let { !isLive(s, it) } == true) screen.value = s.copy(confirmRemove = true)
            // Opened from a running game: back is that game, whichever card is selected.
            NxButton.B, NxButton.SELECT -> s.entries.indexOfFirst { isLive(s, it) }.let { live -> if (live >= 0) open(s, live) else closeSwitcher() }
            else -> Unit
        }
    }

    private fun removeFromSwitcher(s: Screen.Switcher) {
        val e = s.entries.getOrNull(s.index) ?: run { screen.value = s.copy(confirmRemove = false); return }
        val remaining = s.entries - e
        screen.value = s.copy(entries = remaining, index = s.index.coerceAtMost((remaining.size - 1).coerceAtLeast(0)), confirmRemove = false)
        val path = e.game.path
        val previous = switcherRemoval
        switcherRemoval = scope.launch { previous?.join(); host.recentsLock.withLock { userData.writeRecents(Recents.remove(userData.readRecents(), path)) } }
    }

    /**
     * A game resumed from the switcher, launched by an earlier menu process: its end reopens the switcher here too,
     * once this menu's first screen has loaded (a list or the main menu; anywhere else it is dropped).
     */
    fun restoreReturn() {
        if (returns?.switcherReturn() == true) {
            switcherReturn = true
            switcherRestored = true
            scope.launch {
                val first = screen.first { it !is Screen.Loading }
                if (!switcherRestored) return@launch
                switcherRestored = false
                if ((first is Screen.Systems && first.menu == null) || first is Screen.Games) reopenSwitcher() else dropSwitcherReturn()
            }
        }
    }

    override fun cancelLoad() { switcherJob?.cancel() }

    /** The page the switcher is up over; null when it is not up, or has no snapshot (it closes to the main menu). */
    val pageUnder: Screen? get() = if (screen.value is Screen.Switcher) beforeSwitcher?.first else null

    /** The page under the switcher was a hidden tab pushed over the menu, now dropped: the snapshot goes with it. */
    fun dropPushedSnapshot() {
        if (beforeSwitcher?.first?.menuPushed == true) beforeSwitcher = null
    }
}

data class SwitcherEntry(val system: SystemFolder, val game: GameEntry, val resume: ResumeInfo)
