package com.nxredux.mobile.ui

import com.nxredux.mobile.scraper.ArtworkController
import com.nxredux.mobile.scraper.JobPhase
import com.nxredux.mobile.scraper.KeyResult
import com.nxredux.mobile.scraper.SignInResult
import com.nxredux.mobile.scraper.LibraryGameRef
import com.nxredux.mobile.scraper.ScrapeState
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.tryQuietly
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxSettingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.nxredux.mobile.scraper.OptimizePlan
import com.nxredux.mobile.tryOrAny
import kotlin.concurrent.Volatile
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext

/** What the Artwork pages need from [AppState]: its notice, the Tools page and the library as it stands. */
internal interface ArtworkScreenHost {
    fun showNotice(text: String)
    fun showTools()
    /** The library games the controller works on (from memory, no I/O). */
    fun games(): List<LibraryGameRef>
    /**
     * What [games] is built from (the index, the hidden set, the Android games console), compared by identity: while the
     * same instances come back, so would the same games.
     */
    fun gamesInputs(): List<Any?>
    /** The main menu's console groups: display name and tags, in menu order. */
    fun consoles(): List<Pair<String, Set<String>>>
}

/**
 * Tools → Artwork: the page, Fetch by console and Progress; Settings (with the accounts) and Reset are in
 * [ArtworkAccountSettings]. Long actions run under [loader].
 */
internal class ArtworkScreenController(
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val error: MutableStateFlow<String?>,
    private val settings: AppSettings,
    private val loader: ScreenLoader,
    private val controller: ArtworkController,
    private val host: ArtworkScreenHost,
    private val openUrl: (String) -> Unit,
) {
    private var restored = false
    private var pageSelection = ListSelection(0, 0)
    private val more = ArtworkAccountSettings(scope, screen, selection, error, settings, loader, controller, host, openUrl, ::showPage)

    fun open() {
        showPage(null)
        loadOptimizePlan()
        // Whether games have their info, and the SteamGridDB kinds they were found to have none of, are in their info
        // files: read before the counts need them (Fetch missing details' notice, Fetch by console).
        if (controller.available) scope.launch {
            tryQuietly { controller.loadDetailsMemory(host.games()) }
            (screen.value as? Screen.ArtworkConsoles)?.let { consolesInputs = emptyList(); refreshConsoles(it) }
        }
        if (!restored && controller.available) {
            restored = true
            scope.launch {   // a persisted paused job: its Resume row
                guardArtwork(error) { controller.restorePending() }
                refreshPage()
            }
        }
    }

    // --- The Artwork page ---

    /** The page as it stands; [progress]: with its Progress row even before the job is there (beside a starting fetch). */
    private fun page(progress: Boolean = false): Screen.Artwork {
        val state = controller.state.value
        val rows = artworkRows(controller.available, state, settings.artReplaceExisting, progress)
        return Screen.Artwork(artworkDetails(controller.available, state), rows, tip = keyTip(), optimize = optimizePlan)
    }

    private fun keyTip() = controller.available && controller.sgdbAvailable && !controller.sgdbKeySet && !settings.sgdbTipHidden

    /** The job as it moves ([AppState.artworkJob]: the stage's words are drawn again on each emission). */
    val job: StateFlow<ScrapeState> get() = controller.state

    /** The sign-in and key prompts' live text ([ArtworkAccountSettings]). */
    fun draftUser(text: String) = more.draftUser(text)
    fun draftPassword(text: String) = more.draftPassword(text)
    fun draftKey(text: String) = more.draftKey(text)

    /** The page on the row of [on] (null: the row last used). */
    private fun showPage(on: ArtworkAction?) {
        val p = page()
        screen.value = p
        val at = on?.let { a -> p.rows.indexOfFirst { it.action == a } }?.takeIf { it >= 0 }
        selection.value = (if (at != null) ListSelection(at, p.rows.size) else pageSelection).clampedTo(p.rows.size)
    }

    /** Rebuilds the open page in place, the highlight kept on the same row when it is still there. */
    private fun refreshPage() {
        val s = screen.value as? Screen.Artwork ?: return
        val on = s.rows.getOrNull(selection.value.index)?.action
        val p = page().let { if (it.tip) it.copy(tipFocus = s.tipFocus) else it }
        screen.value = p
        val at = p.rows.indexOfFirst { it.action == on }
        selection.value = (if (at >= 0) ListSelection(at, p.rows.size) else selection.value).clampedTo(p.rows.size)
    }

    /** The library's art changed outside a fetch ([AppState]'s art check): Fetch by console's counts follow. */
    fun libraryChanged() = onState(controller.state.value)

    /**
     * The job moved on: the page, Fetch by console's counts, Progress or Settings follows. A starting Progress waits for
     * its job ([startFetch]); the cancel dialog closes once the job is no longer running or paused.
     */
    fun onState(state: ScrapeState) {
        when (val s = screen.value) {
            is Screen.Artwork -> refreshPage()
            is Screen.ArtworkConsoles -> refreshConsoles(s)
            is Screen.ArtworkProgress -> if (!s.starting) {
                val active = state.phase == JobPhase.RUNNING || state.phase == JobPhase.PAUSED
                screen.value = s.copy(job = state, confirmCancel = s.confirmCancel && active)
                selection.value = selection.value.clampedTo(artworkProgressRows(state).size)
            }
            is Screen.ArtworkSettings -> more.refreshSettings()
            is Screen.ArtworkReset -> more.refreshReset()
            is Screen.ArtworkOptimize -> refreshOptimize(s)
            else -> Unit
        }
    }

    private fun onPageButton(s: Screen.Artwork, button: NxButton) {
        if (s.tipFocus >= 0) return onTipButton(s, button)
        when (button) {
            // Above the first row is the key card, not the last row.
            NxButton.UP -> if (s.tip && selection.value.index == 0) screen.value = s.copy(tipFocus = 0) else selection.value = selection.value.up()
            NxButton.DOWN -> selection.value = selection.value.down()
            NxButton.A -> {
                val row = s.rows.getOrNull(selection.value.index) ?: return
                pageSelection = selection.value
                when (row.action) {
                    ArtworkAction.FETCH_MISSING -> fetchMissing()
                    ArtworkAction.FETCH_BY_CONSOLE -> openConsoles()
                    ArtworkAction.OPTIMIZE -> openOptimize()
                    ArtworkAction.PROGRESS -> openProgress()
                    ArtworkAction.SETTINGS -> more.openSettings()
                }
            }
            NxButton.B -> { pageSelection = selection.value; host.showTools() }
            else -> Unit
        }
    }

    /** The key card's buttons: LEFT / RIGHT light one, A presses it; DOWN or B go back to the first row. */
    private fun onTipButton(s: Screen.Artwork, button: NxButton) {
        when (button) {
            NxButton.LEFT -> screen.value = s.copy(tipFocus = 0)
            NxButton.RIGHT -> screen.value = s.copy(tipFocus = SGDB_TIP_BUTTONS.lastIndex)
            NxButton.A -> pressTip(s.tipFocus)
            NxButton.DOWN, NxButton.B -> leaveTip(s)
            else -> Unit
        }
    }

    private fun leaveTip(s: Screen.Artwork) {
        screen.value = s.copy(tipFocus = -1)
        selection.value = ListSelection(0, s.rows.size)
    }

    /** The key card's button [index] ([SGDB_TIP_BUTTONS]): Add key opens the key prompt, Not now hides the card for good. */
    private fun pressTip(index: Int) {
        val s = screen.value as? Screen.Artwork ?: return
        pageSelection = ListSelection(0, s.rows.size)
        when (index) {
            0 -> more.openKeyPrompt()
            1 -> {
                settings.sgdbTipHidden = true
                val p = page()
                screen.value = p
                selection.value = ListSelection(0, p.rows.size)
            }
        }
    }

    /** A tap on the key card's button [index]; from a page beside it on the wide stage, as on the Artwork page. */
    fun tipTap(index: Int) {
        if (loader.active || dialogOpen(screen.value)) return
        if (screen.value !is Screen.Artwork) showPage(null)
        pressTip(index)
    }

    /** A tap on the key card's link: where a key is made. */
    fun tipLink() = openUrl(SGDB_KEY_URL)

    /** Whether any artwork source is set up to fetch from. */
    val available: Boolean get() = controller.available

    /**
     * Setup's artwork step: the sources' accounts it offers, as Settings' account groups ([ArtworkAccountSettings]):
     * ScreenScraper's sign-in (a build with its credentials), the SteamGridDB key.
     */
    val ssOffered: Boolean get() = controller.ssAvailable
    val ssUser: String? get() = settings.ssUsername.takeIf { it.isNotEmpty() && settings.ssPassword != null }
    val sgdbOffered: Boolean get() = controller.sgdbAvailable
    val sgdbKeySet: Boolean get() = controller.sgdbKeySet

    /** ScreenScraper's sign-in, checked with it ([ArtworkController.signIn]); kept only when it answers OK. */
    suspend fun signIn(user: String, password: String): SignInResult = controller.signIn(user, password)

    /** The SteamGridDB [key], checked with it and kept only when it answers OK. */
    suspend fun setKey(key: String): KeyResult = controller.setSgdbKey(key)

    /**
     * Onboarding's Fetch now: the library's art fetched as the Artwork page's Fetch would (every game with Replace
     * existing, else the missing), in the background with no progress page. False with no source to fetch from.
     */
    fun fetchInBackground(): Boolean {
        if (!controller.available) return false
        if (settings.artReplaceExisting) controller.fetchAll(true) else controller.fetchMissing()
        return true
    }

    private fun fetchMissing() {
        val replace = settings.artReplaceExisting
        if (!replace && controller.missingCount(host.games()) == 0) { host.showNotice("Every game has its details"); return }
        startFetch { if (replace) controller.fetchAll(true) else controller.fetchMissing() }
    }

    /** Bumped by each [startFetch]: only the latest one's queuing ends its starting Progress. */
    private var fetchStarts = 0

    /**
     * Starts a fetch ([fetch] returns its queuing, [ArtworkController.fetchMissing]) and opens Progress on it. Joining a
     * running or paused job shows that job at once; otherwise the new job is not there yet (the library is read first),
     * so Progress opens starting, empty rather than on the last job's rows, until the queuing ends.
     */
    private fun startFetch(fetch: () -> Job?) {
        val before = controller.state.value
        val queuing = fetch()
        if (queuing == null || before.phase == JobPhase.RUNNING || before.phase == JobPhase.PAUSED) { openProgress(); return }
        val start = ++fetchStarts
        screen.value = Screen.ArtworkProgress(ScrapeState(), starting = true)
        selection.value = ListSelection(0, 0)
        scope.launch {
            queuing.join()
            val s = screen.value as? Screen.ArtworkProgress
            if (s?.starting == true && start == fetchStarts) openProgress()
        }
    }

    // --- Fetch by console ---

    private fun consoleRows(): List<ArtworkConsole> {
        val games = host.games()
        return host.consoles().mapNotNull { (name, tags) ->
            val up = tags.mapTo(HashSet()) { it.uppercase() }
            val mine = games.filter { it.tag.uppercase() in up }
            if (mine.none { controller.fetchable(it) }) null else ArtworkConsole(name, up, controller.missingCount(mine))
        }
    }

    /**
     * The library behind Fetch by console's counts ([ArtworkScreenHost.gamesInputs]) and what the info files told of
     * them ([ArtworkController.detailsChanges]): counted again only when either changed.
     */
    private var consolesInputs: List<Any?> = emptyList()
    private var consolesChanges = 0

    private fun openConsoles() {
        val rows = consoleRows()
        consolesInputs = host.gamesInputs()
        consolesChanges = controller.detailsChanges
        screen.value = Screen.ArtworkConsoles(rows)
        selection.value = ListSelection(0, rows.size)
    }

    /** Fetch by console's missing counts follow a running fetch, the highlight kept on the same console. */
    private fun refreshConsoles(s: Screen.ArtworkConsoles) {
        val inputs = host.gamesInputs()
        val changes = controller.detailsChanges
        if (changes == consolesChanges && inputs.size == consolesInputs.size && inputs.indices.all { inputs[it] === consolesInputs[it] }) return
        consolesInputs = inputs
        consolesChanges = changes
        val on = s.rows.getOrNull(selection.value.index)?.name
        val rows = consoleRows()
        screen.value = Screen.ArtworkConsoles(rows)
        val at = rows.indexOfFirst { it.name == on }
        selection.value = (if (at >= 0) ListSelection(at, rows.size) else selection.value).clampedTo(rows.size)
    }

    private fun onConsolesButton(s: Screen.ArtworkConsoles, button: NxButton) {
        when (button) {
            NxButton.UP -> selection.value = selection.value.up()
            NxButton.DOWN -> selection.value = selection.value.down()
            NxButton.A -> {
                val c = s.rows.getOrNull(selection.value.index) ?: return
                val replace = settings.artReplaceExisting
                if (!replace && c.missing == 0) { host.showNotice("Every ${c.name} game has its details"); return }
                startFetch { controller.fetchConsole(c.tags, replace) }
            }
            NxButton.B -> showPage(ArtworkAction.FETCH_BY_CONSOLE)
            else -> Unit
        }
    }

    // --- Progress ---

    private fun openProgress() {
        val state = controller.state.value
        screen.value = Screen.ArtworkProgress(state)
        selection.value = ListSelection(0, artworkProgressRows(state).size)
    }

    private fun onProgressButton(s: Screen.ArtworkProgress, button: NxButton) {
        if (s.confirmCancel) {
            when (button) {
                NxButton.A -> { screen.value = s.copy(confirmCancel = false); controller.cancel() }
                NxButton.B -> screen.value = s.copy(confirmCancel = false)
                else -> Unit
            }
            return
        }
        val phase = controller.state.value.phase
        when (button) {
            NxButton.UP -> selection.value = selection.value.up()
            NxButton.DOWN -> selection.value = selection.value.down()
            NxButton.Y -> when (phase) {
                JobPhase.RUNNING -> controller.pause()
                JobPhase.PAUSED -> controller.resume()
                else -> Unit
            }
            NxButton.X -> if (phase == JobPhase.RUNNING || phase == JobPhase.PAUSED) screen.value = s.copy(confirmCancel = true)
            // Done: a finished job is cleared, its Progress row with it.
            NxButton.A -> if (phase == JobPhase.DONE || phase == JobPhase.CANCELLED) scope.launch { controller.clear(); showPage(ArtworkAction.FETCH_MISSING) }
            NxButton.B -> showPage(ArtworkAction.PROGRESS)
            else -> Unit
        }
    }

    // --- Optimize images ---

    /** What Optimize images would convert, as last counted (null before): the page and its preview start from it. */
    private var optimizePlan: OptimizePlan? = null
    /** Set by B while Optimize images runs: it stops after the current image. */
    @Volatile private var optimizeStop = false

    private fun jobRunning() = controller.state.value.phase == JobPhase.RUNNING

    private fun openOptimize() {
        screen.value = Screen.ArtworkOptimize(plan = optimizePlan, fetching = jobRunning())
        selection.value = ListSelection(0, 1)
        loadOptimizePlan()
    }

    /** Counts what Optimize images would convert, off the main thread; the open page (or the Artwork page) shows it. */
    private fun loadOptimizePlan() {
        if (!controller.available) return
        scope.launch {
            val plan = tryOrAny({ null }) { controller.optimizePlan() } ?: return@launch
            optimizePlan = plan
            when (val s = screen.value) {
                is Screen.ArtworkOptimize -> if (s.progress == null) screen.value = s.copy(plan = plan)
                is Screen.Artwork -> refreshPage()
                else -> Unit
            }
        }
    }

    /** The job moved on: the page follows whether a fetch runs (a confirm open as one starts closes). */
    private fun refreshOptimize(s: Screen.ArtworkOptimize) {
        val fetching = jobRunning()
        if (fetching != s.fetching) screen.value = s.copy(fetching = fetching, confirm = s.confirm && !fetching)
    }

    private fun onOptimizeButton(s: Screen.ArtworkOptimize, button: NxButton) {
        if (s.progress != null) {
            if (button == NxButton.B && !s.stopping) { optimizeStop = true; screen.value = s.copy(stopping = true) }
            return
        }
        if (s.confirm) {
            when (button) {
                NxButton.LEFT -> screen.value = s.copy(choice = 0)
                NxButton.RIGHT -> screen.value = s.copy(choice = OPTIMIZE_CHOICES.lastIndex)
                NxButton.A -> if (s.choice == 0 && optimizeEnabled(s)) runOptimize(s) else screen.value = s.copy(confirm = false)
                NxButton.B -> screen.value = s.copy(confirm = false)
                else -> Unit
            }
            return
        }
        when (button) {
            NxButton.A -> if (optimizeEnabled(s)) screen.value = s.copy(confirm = true, choice = 0)
            NxButton.B -> showPage(ArtworkAction.OPTIMIZE)
            else -> Unit
        }
    }

    /** A tap on the confirm's button [choice] ([OPTIMIZE_CHOICES]). */
    fun chooseOptimize(choice: Int) {
        val s = screen.value as? Screen.ArtworkOptimize ?: return
        if (s.confirm) onOptimizeButton(s.copy(choice = choice), NxButton.A)
    }

    /**
     * Runs Optimize images with its progress on the page (moved on here, on the page's own dispatcher), then its notice
     * and the count again. B meanwhile stops it after the current image.
     */
    private fun runOptimize(s: Screen.ArtworkOptimize) {
        optimizeStop = false
        screen.value = s.copy(confirm = false, progress = 0 to (s.plan?.files ?: 0), stopping = false)
        scope.launch {
            val ui = currentCoroutineContext()[ContinuationInterceptor] ?: EmptyCoroutineContext
            guardArtwork(error) {
                val result = controller.optimizeArt(stop = { optimizeStop }) { done, total ->
                    withContext(ui) {
                        (screen.value as? Screen.ArtworkOptimize)?.takeIf { it.progress != null }?.let { screen.value = it.copy(progress = done to total) }
                    }
                }
                host.showNotice(optimizeResultText(result))
            }
            (screen.value as? Screen.ArtworkOptimize)?.let { screen.value = it.copy(progress = null, stopping = false, fetching = jobRunning()) }
            loadOptimizePlan()
        }
    }

    // --- Settings' wide stage ([artworkSplitView]) ---

    /** The words last drawn beside a page ([stagePage]): a word tap finds its word by what it does there. */
    private var drawnWords: List<ArtworkRow> = emptyList()

    /**
     * The Artwork page the stage's word block shows beside [s]: [s] itself on the root, else the page as it stands, with
     * its Progress word even before the job is there (beside a starting fetch). Remembered as drawn ([wordTap]).
     */
    fun stagePage(s: Screen): Screen.Artwork =
        (s as? Screen.Artwork ?: page(progress = s is Screen.ArtworkProgress)).also { drawnWords = it.rows }

    /** The stage's word lit for page [s] (open grey, with its "›"): Reset is under Settings. Null on the root and elsewhere. */
    fun wordOf(s: Screen): ArtworkAction? = when (s) {
        is Screen.ArtworkConsoles -> ArtworkAction.FETCH_BY_CONSOLE
        is Screen.ArtworkOptimize -> ArtworkAction.OPTIMIZE
        is Screen.ArtworkProgress -> ArtworkAction.PROGRESS
        is Screen.ArtworkSettings, is Screen.ArtworkReset -> ArtworkAction.SETTINGS
        else -> null
    }

    /**
     * A tap on the stage's word [index]. On the root it selects and opens the word (as A). On a page that word's page
     * opens in its place, as B then A would (Fetch missing details starting its job); from Reset, Settings' word goes back
     * to the Settings rows on Reset. The word is found by what it does as drawn, so a word gone since (Resume) does
     * nothing. The open page's own word, an open dialog or prompt, or a loading screen do nothing.
     */
    fun wordTap(index: Int) {
        if (loader.active) return
        when (val here = screen.value) {
            is Screen.Artwork -> {
                if (index !in here.rows.indices) return
                val page = here.copy(tipFocus = -1)
                screen.value = page
                selection.value = ListSelection(index, here.rows.size)
                onPageButton(page, NxButton.A)
            }
            else -> {
                val open = wordOf(here) ?: return
                if (dialogOpen(here)) return
                val action = drawnWords.getOrNull(index)?.action ?: return
                if (action == open) {
                    if (here is Screen.ArtworkReset) more.openSettings(ArtworkSettingKind.RESET)
                    return
                }
                if (page().rows.none { it.action == action }) return
                showPage(action)
                (screen.value as? Screen.Artwork)?.let { onPageButton(it, NxButton.A) }
            }
        }
    }

    /**
     * The page the root previews in the right frame while [action] is highlighted: Fetch by console's consoles,
     * Optimize images (as last counted), Progress, the Settings rows. Fetch missing details and Resume have no page: null (an empty frame).
     */
    fun preview(action: ArtworkAction): Screen? = when (action) {
        ArtworkAction.FETCH_BY_CONSOLE -> Screen.ArtworkConsoles(consoleRows())
        ArtworkAction.OPTIMIZE -> Screen.ArtworkOptimize(plan = optimizePlan, fetching = jobRunning())
        ArtworkAction.PROGRESS -> Screen.ArtworkProgress(controller.state.value)
        ArtworkAction.SETTINGS -> more.settingsPage()
        ArtworkAction.FETCH_MISSING -> null
    }

    /**
     * A tap on [row] of the root's preview: opens the highlighted word's page on that row, without acting on it. A
     * one-tap list ([com.nxredux.mobile.ui.nx.nxTap]) calls this twice: the second call, on the page it opened with
     * [row] selected, acts on it (A), as Settings' preview ([AppState.settingsPreviewTap]).
     */
    fun previewTap(row: Int) {
        if (loader.active) return
        val here = screen.value
        if (here !is Screen.Artwork) {
            if (wordOf(here) != null && !dialogOpen(here) && row == selection.value.index) onButton(here, NxButton.A)
            return
        }
        val action = here.rows.getOrNull(selection.value.index)?.action ?: return
        pageSelection = selection.value
        when (action) {
            ArtworkAction.FETCH_BY_CONSOLE -> { openConsoles(); selectRow(row) }
            ArtworkAction.OPTIMIZE -> { openOptimize(); selectRow(row) }
            ArtworkAction.PROGRESS -> { openProgress(); selectRow(row) }
            ArtworkAction.SETTINGS -> more.openSettings(more.settingsPage().rows.getOrNull(row)?.kind)
            ArtworkAction.FETCH_MISSING -> Unit
        }
    }

    /** The open page's selection moved to [row], kept within its rows. */
    private fun selectRow(row: Int) { selection.value = selection.value.copy(index = row).clampedTo(selection.value.count) }

    /** A dialog or prompt open on an Artwork page: it takes every input, the stage's word and preview taps included. */
    private fun dialogOpen(s: Screen): Boolean = when (s) {
        is Screen.ArtworkSettings -> s.dialogOpen
        is Screen.ArtworkReset -> s.confirm
        is Screen.ArtworkProgress -> s.confirmCancel
        is Screen.ArtworkOptimize -> s.confirm || s.progress != null
        else -> false
    }

    // --- Dispatch ---

    /** Handles [button] on an Artwork screen; false for any other screen. */
    fun onButton(s: Screen, button: NxButton): Boolean {
        when (s) {
            is Screen.Artwork -> onPageButton(s, button)
            is Screen.ArtworkConsoles -> onConsolesButton(s, button)
            is Screen.ArtworkProgress -> onProgressButton(s, button)
            is Screen.ArtworkSettings -> more.onSettingsButton(s, button)
            is Screen.ArtworkReset -> more.onResetButton(s, button)
            is Screen.ArtworkOptimize -> onOptimizeButton(s, button)
            else -> return false
        }
        return true
    }

    /** A tap on Reset artwork's confirm button [choice] ([ArtworkAccountSettings.chooseReset]). */
    fun chooseReset(choice: Int) { (screen.value as? Screen.ArtworkReset)?.let { more.chooseReset(it, choice) } }

    /** A touch on an Artwork Settings row's control ([ArtworkAccountSettings.onSettingEvent]). */
    fun onSettingEvent(s: Screen.ArtworkSettings, event: NxSettingEvent) = more.onSettingEvent(s, event)

    // --- The game context menu's Fetch art / Change art ---

    /**
     * None for a game no enabled art source knows (excluded tags never); Change art when it has any art (3D or 2D
     * box, screenshot, wheel, mix, square; written by the app or placed by hand: [hasAnyArt]), else Fetch art.
     */
    fun artMenu(entry: Listed): ArtMenuItem {
        if (!controller.available || entry.system.unassigned || !controller.canFetch(entry.system.tag, entry.game.fileName, entry.system.android)) return ArtMenuItem.NONE
        return if (hasAnyArt(entry.game)) ArtMenuItem.CHANGE else ArtMenuItem.FETCH
    }
}
