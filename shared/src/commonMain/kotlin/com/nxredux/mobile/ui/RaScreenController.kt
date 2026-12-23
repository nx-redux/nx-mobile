package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.achievements.RaConsoleGroups
import com.nxredux.mobile.achievements.RaConsoleView
import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.achievements.RaDownloadPhase
import com.nxredux.mobile.achievements.RaGameFetch
import com.nxredux.mobile.achievements.RaGameView
import com.nxredux.mobile.achievements.RaGamesCache
import com.nxredux.mobile.achievements.RaPrefetch
import com.nxredux.mobile.achievements.RaProfile
import com.nxredux.mobile.achievements.RaProfileUnlock
import com.nxredux.mobile.achievements.RaProfiles
import com.nxredux.mobile.achievements.RaSortOrder
import com.nxredux.mobile.achievements.RaState
import com.nxredux.mobile.achievements.RaStoreException
import com.nxredux.mobile.achievements.sortedBy
import com.nxredux.mobile.library.LibraryIndex
import com.nxredux.mobile.library.path
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.tryOr
import com.nxredux.mobile.tryOrNull
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.NxSettingEvent
import com.nxredux.mobile.ui.components.ScrollPresses
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/** The top screen's achievements download only after the highlight has stayed on a game this long. */
private const val DETAIL_RA_REST_MS = 500L

/** What the RetroAchievements screens need from [AppState]: its notice, the Tools page, the menus' game info, the chooser. */
internal interface RaScreenHost {
    fun showNotice(text: String)
    fun showTools()
    /** Opens the highlighted row, as a tap on it ([AppState.openSelected]). */
    fun openSelected()
    fun refreshResume()
    /** The menus' play time and achievement progress read again ([AppState.gameInfo]). */
    fun refreshGameInfo()
    /** Signed in to RetroAchievements: a token and a user name. */
    fun raSignedIn(): Boolean
    /** The library index in memory; null before it has loaded. */
    fun libraryIndex(): LibraryIndex?
    /** A value row's picker popup titled [title]: [labels], [current] under the cursor; [apply] takes the picked index. */
    fun openPicker(title: String, labels: List<String>, current: Int, apply: (Int) -> Unit)
    /** The game's stored ScreenScraper info as the menus hold it in memory ([AppState.gameMeta]); null when not read. */
    fun storedGameInfo(path: String): StoredGameInfo?
    /** [entry]'s stored ScreenScraper info read from the info store, off the main thread; null when it has none. */
    suspend fun readStoredGameInfo(entry: Listed): StoredGameInfo?
    /** The menu is on the second screen: the top one shows the highlighted game's details. */
    fun dualMenu(): Boolean
    /** The game's play time and achievement progress, unfiltered by the Info toggles ([AppState.gameInfo]). */
    fun gameInfo(path: String): GameInfo?
}

/**
 * RetroAchievements in the launcher: the Details panel over a game list ([raPanel]), and the Tools pages (the main
 * page, the game data download, the games browser, a game's achievements, one achievement, and the settings page).
 * [achievements] null: a platform without it. [games] holds the browser's last read so Achievements opens at once;
 * [log] takes the refresh's timing.
 */
internal class RaScreenController(
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val error: MutableStateFlow<String?>,
    private val settings: AppSettings,
    private val loader: ScreenLoader,
    private val achievements: RaController?,
    private val games: RaGamesCache,
    private val log: (String) -> Unit,
    private val host: RaScreenHost,
) {
    /** The cached RetroAchievements games' hashes by library path, read with the game info (for the panel). */
    var raHashes: Map<String, String> = emptyMap()
    /**
     * The panel's one-game downloads this run, by library path: null while one runs, else how it ended. Only a passing
     * failure is tried again (on the panel's next open); an unrecognised or unreadable file stays marked, so reopening the
     * panel never downloads it again (and in a later run its cached GameID 0 answers without a request).
     */
    private val raFetches = HashMap<String, RaGameFetch?>()
    private val _raPanel = MutableStateFlow<RaPanel?>(null)
    /** The Details panel over a game list; null while closed. */
    val raPanel: StateFlow<RaPanel?> = _raPanel.asStateFlow()
    private var raPanelJob: Job? = null
    private val _raPanelScroll = MutableSharedFlow<PanelScroll>(extraBufferCapacity = 8)
    /** The open panel's presses that scroll its Details tab or an achievement's details ([onRaPanelButton]). */
    val raPanelScroll: SharedFlow<PanelScroll> = _raPanelScroll
    /** UP and DOWN on a browser page that is read, not moved through (the Profile, one achievement): its scroll's steps. */
    val raReadScroll = ScrollPresses()
    private val _detailsRa = MutableStateFlow<RaPanel?>(null)
    /**
     * The top screen's game details' achievements ([followRaDetails]'s game, signed in): the panel's contents, without its
     * row or detail state; else null. A game with no cached data downloads only once the highlight has rested on it for
     * [DETAIL_RA_REST_MS], so scrolling past games requests nothing.
     */
    val detailsRa: StateFlow<RaPanel?> = _detailsRa.asStateFlow()
    private var raDetailJob: Job? = null
    private var detailsEntry: Listed? = null

    // --- The Details panel over a game list ---

    /** The platform has RetroAchievements and the user is signed in: the panel has achievements to show. */
    val hasAchievements: Boolean get() = achievements != null && host.raSignedIn()

    /** Whether [path]'s game has details for the panel, from what is already in memory. */
    private fun hasDetails(path: String?): Boolean = path != null && panelDetailsShown(host.storedGameInfo(path), host.dualMenu())?.isEmpty == false

    /** Whether the panel opens on [entry]'s game ([panelOffered]: never an Android game, on two screens only a game with a set). */
    fun offersPanel(entry: Listed?): Boolean {
        val path = entry?.game?.path
        return panelOffered(hasAchievements, hasDetails(path), host.dualMenu(), entry?.system?.android == true, path?.let(host::gameInfo))
    }

    /** Whether [s] takes the panel: a game list, or Home (its games). */
    private fun panelScreen(s: Screen): Boolean = s is Screen.Games || s is Screen.Systems && s.category == MenuCategory.HOME

    /** The game the panel shows: a game list's highlighted one, or Home's highlighted game (Continue, a pin, a shelf game). */
    private fun panelEntry(): Listed? = when (val s = screen.value) {
        is Screen.Games -> s.entries.getOrNull(selection.value.index)
        is Screen.Systems -> s.rows.getOrNull(selection.value.index).takeIf { s.category == MenuCategory.HOME }.listed()
        else -> null
    }

    /** The panel's icon: opens the panel on the highlighted game, or closes it. */
    fun toggleRaPanel() { if (_raPanel.value != null) closeRaPanel() else openRaPanel() }

    /**
     * X (or the panel's icon, or the top screen's achievements) on a game list: the panel on its highlighted game, where
     * it has something to show ([panelOffered]: on two screens only a game with a set). Not over its menu, search or
     * Layout dropdown.
     */
    fun openRaPanel() {
        val s = screen.value
        if (!panelScreen(s)) return
        val busy = when (s) {
            is Screen.Games -> s.menu != null || s.search != null || s.layoutMenu != null
            is Screen.Systems -> s.menu != null || s.search != null || s.layoutMenu != null
            else -> true
        }
        if (busy) return
        if (!offersPanel(panelEntry())) return
        raFetches.values.removeAll { it is RaGameFetch.Failed }   // opened again: a failed download is tried once more
        _raPanel.value = RaPanel(null, "", RaPanelContent.Loading)
        followRaPanel(force = true)
    }

    fun closeRaPanel() {
        raPanelJob?.cancel(); raPanelJob = null
        _raPanel.value = null
    }

    /** [p] on its tab, with the player's [chosen] one carried on ([panelOnTab]). */
    private fun withTab(p: RaPanel, chosen: PanelTab?): RaPanel = panelOnTab(p, chosen)

    /** The menus' stored info changed: the open panel shows its game's details from it. */
    fun followRaPanelDetails() {
        val p = _raPanel.value ?: return
        val details = p.path?.let { panelDetailsShown(host.storedGameInfo(it), host.dualMenu()) }
        if (details != p.details) _raPanel.value = withTab(p.copy(details = details), p.chosen)
    }

    /**
     * The open panel on the game list's highlighted game: when that game changed (or [force]), its cached achievements are
     * read again. Not signed in or no game: the game's details alone, or a message. A game with no cached data downloads in the background
     * ([RaController.fetchGame], not cancelled by the panel moving on); the panel shows it once it is cached.
     */
    fun followRaPanel(force: Boolean = false) = followRa(false, force)

    /**
     * [followRaPanel] for the top screen's details ([detailsRa]) on [entry] (null: none shown, the feed stops). The same
     * game again reads nothing unless [force]; an Android game has no set.
     */
    fun followRaDetails(entry: Listed?, force: Boolean = false) {
        val moved = detailsEntry?.game?.path != entry?.game?.path
        detailsEntry = entry
        followRa(true, force || moved)
    }

    /** [followRaDetails] on its game again (the cache may have its data now). */
    fun refreshRaDetails() = followRa(true, force = true)

    /** One feed for both: the panel's ([details] false) or the details'. The details wait [DETAIL_RA_REST_MS] before starting a download. */
    private fun followRa(details: Boolean, force: Boolean, rested: Boolean = false) {
        val target = if (details) _detailsRa else _raPanel
        val onPanelScreen = panelScreen(screen.value)
        // A Download Play row has no file and no achievements: as no game.
        val entry = (if (details) detailsEntry?.takeUnless { it.system.android } else panelEntry())
            ?.takeUnless { com.nxredux.mobile.runner.SystemRows.isRow(it.game.ref.value) }
        if (details && (entry == null || !hasAchievements)) {
            raDetailJob?.cancel(); raDetailJob = null
            target.value = null
            return
        }
        val p = target.value ?: (if (details) RaPanel(null, "", RaPanelContent.Loading) else return)
        if (!details && !onPanelScreen) return
        // The selection moved onto a game the panel is not offered for: it closes, unless that hangs on details not
        // read yet (they are read after the highlight lands), which it reads first.
        if (!details && !offersPanel(entry)) {
            if (entry != null && detailsUnread(entry)) followUnreadDetails(entry) else closeRaPanel()
            return
        }
        val path = entry?.game?.path
        val badge = entry?.game?.badge
        val console = entry?.system?.displayName
        if (!force && p.path == path && p.badge == badge && p.console == console) return
        if (details && !rested && path != null) {
            if (force && raDetailJob?.isActive == true && p.path == path && path !in raFetches) return   // still resting on it: keep the window
            if (p.path != path && raFetches[path] is RaGameFetch.Failed) raFetches.remove(path)   // the highlight came back: a failed download is tried once more
        }
        (if (details) raDetailJob else raPanelJob)?.cancel()
        val title = entry?.shown.orEmpty()
        // The panel carries the game's details too, but not on two screens: the top screen's page has them.
        val gameDetails = if (details || path == null) null else panelDetailsShown(host.storedGameInfo(path), host.dualMenu())
        val gameArt = if (details) null else entry?.game?.let(::detailsArt)   // refs the list already holds: no I/O
        // The tab the player chose stays with the panel as it follows the list.
        val keep = { content: RaPanelContent -> withTab(RaPanel(path, title, content, details = gameDetails, art = gameArt, badge = badge, console = console), p.chosen) }
        if (entry == null) { target.value = keep(RaPanelContent.NoData); return }
        // Not signed in: no achievements to show and none fetched; the panel holds the game's details alone.
        val c = achievements?.takeIf { host.raSignedIn() } ?: run { if (!details) target.value = keep(RaPanelContent.NoData); return }
        val hash = raHashes[path] ?: (raFetches[path] as? RaGameFetch.Cached)?.hash ?: run {
            if (details && !rested && entry.game.path !in raFetches) {
                // Not asked for yet: the highlight must rest on this game before it is downloaded.
                target.value = keep(RaPanelContent.Loading)
                raDetailJob = scope.launch { delay(DETAIL_RA_REST_MS); followRa(true, force = true, rested = true) }
                return
            }
            val content = raFetchContent(c, entry.game.path) ?: return followRa(details, force = true, rested = true)   // cached at once: read it
            target.value = keep(content)
            return
        }
        // A re-read of the game shown keeps its rows (no Loading flash); a new game starts on its first achievement.
        val same = p.path == path && p.content is RaPanelContent.Game
        if (!same) target.value = keep(RaPanelContent.Loading)
        val job = scope.launch {
            val list = tryOr({ emptyList() }) { c.achievements(hash).sortedBy(settings.raSortOrder) }
            val badges = tryOr({ emptyMap() }) { c.badgeListing(hash) }
            val now = target.value ?: return@launch
            if (now.path != path) return@launch   // the selection moved on meanwhile
            val content = RaPanelContent.Game(hash, list, badges)
            target.value = withTab(
                if (same) now.copy(content = content).let { it.copy(row = it.row.coerceAtMost((it.visible.size - 1).coerceAtLeast(0))) }
                else now.copy(content = content, row = 0, detail = false),
                now.chosen,
            )
        }
        if (details) raDetailJob = job else raPanelJob = job
    }

    /**
     * Whether the panel's offer on [entry] hangs on its stored details and the menus have not read them yet: one screen,
     * no achievements to show, not an Android game.
     */
    private fun detailsUnread(entry: Listed): Boolean =
        !host.dualMenu() && !hasAchievements && !entry.system.android && host.storedGameInfo(entry.game.path) == null

    /**
     * The open panel, as it is, while [entry]'s stored details are read; then the game on its Details tab, or closed
     * when it has none. A read the selection has moved on from changes nothing.
     */
    private fun followUnreadDetails(entry: Listed) {
        val path = entry.game.path
        raPanelJob?.cancel()
        raPanelJob = scope.launch {
            val stored = host.readStoredGameInfo(entry)
            if (panelEntry()?.game?.path != path) return@launch
            val p = _raPanel.value ?: return@launch
            val details = panelDetailsShown(stored, dual = false)?.takeUnless { it.isEmpty }
            if (details == null) { closeRaPanel(); return@launch }
            _raPanel.value = withTab(RaPanel(path, entry.shown, RaPanelContent.NoData, details = details, art = detailsArt(entry.game), badge = entry.game.badge, console = entry.system.displayName), p.chosen)
        }
    }

    /**
     * The panel's content for [path], a game with no cached data: its download's state, the download started when there
     * is none. Null once it is cached (a download that ended at once): the panel reads the game.
     */
    private fun raFetchContent(c: RaController, path: String): RaPanelContent? {
        if (path !in raFetches) {
            raFetches[path] = null
            var started = false   // set once this returns: a download ending before that is shown by the return instead
            scope.launch {
                val o = tryOr({ RaGameFetch.Failed(RaPrefetch.NO_REPLY) }) { c.fetchGame(path) }
                raFetches[path] = o
                if (o is RaGameFetch.Cached) { raHashes = raHashes + (path to o.hash); host.refreshGameInfo(); raDataChanged() }   // its progress in the menus and Achievements too
                if (started && _raPanel.value?.path == path) followRaPanel(force = true)
                if (started && _detailsRa.value?.path == path) refreshRaDetails()
            }
            started = true
        }
        return when (val o = raFetches[path]) {
            null -> RaPanelContent.Downloading
            is RaGameFetch.Cached -> null
            is RaGameFetch.Failed -> RaPanelContent.Failed(o.reason)
            is RaGameFetch.Unrecognised -> RaPanelContent.Unrecognised(o.hash)
            RaGameFetch.Unreadable -> RaPanelContent.Unreadable
            RaGameFetch.NotSupported -> RaPanelContent.NoData   // a console RetroAchievements lacks
        }
    }

    /** B on a game list with the panel open: back from an achievement's details, else the panel closes. False when it is closed. */
    fun backRaPanel(): Boolean {
        val p = _raPanel.value ?: return false
        if (p.detail) _raPanel.value = p.copy(detail = false) else closeRaPanel()
        return true
    }

    /** A tap on the panel's [tab] word: that tab, out of any achievement's details. */
    fun selectRaPanelTab(tab: PanelTab) {
        val p = _raPanel.value ?: return
        if (tab in panelTabs(p)) _raPanel.value = p.copy(tab = tab, chosen = tab, detail = false)
    }

    /** A tap on the panel's achievement [index] (of the shown rows): its details. */
    fun openRaPanelRow(index: Int) {
        val p = _raPanel.value ?: return
        if (index in p.visible.indices) _raPanel.value = p.copy(row = index, detail = true)
    }

    /**
     * The open panel has the pad ([panelPress]): L1 / R1 its tabs, UP / DOWN scroll the Details tab or move over the
     * achievements, A opens one's details, LEFT / RIGHT to the previous / next
     * game (the panel follows), B back from an achievement's details or closes, X closes.
     */
    fun onRaPanelButton(p: RaPanel, button: NxButton) {
        when (button) {
            NxButton.UP, NxButton.DOWN, NxButton.A, NxButton.L1, NxButton.R1 -> when (val press = panelPress(p, button)) {
                PanelPress.None -> Unit
                is PanelPress.Row -> _raPanel.value = p.copy(row = press.row)
                is PanelPress.Scroll -> _raPanelScroll.tryEmit(press.to)
                PanelPress.Detail -> _raPanel.value = p.copy(detail = true)
                is PanelPress.Tab -> _raPanel.value = p.copy(tab = press.tab, chosen = press.tab)
            }
            NxButton.LEFT -> { selection.value = selection.value.up(wrap = false); host.refreshResume() }
            NxButton.RIGHT -> { selection.value = selection.value.down(wrap = false); host.refreshResume() }
            NxButton.B -> if (p.detail) _raPanel.value = p.copy(detail = false) else closeRaPanel()
            NxButton.X -> closeRaPanel()
            else -> Unit
        }
    }

    // --- RetroAchievements: main page, games browser, a game's achievements, one achievement ---

    private var raSelection = ListSelection(0, 0)        // the main page's row, remembered while in the browser or settings
    private var raConsolesSelection = ListSelection(0, 0)   // the consoles list's row, remembered while in a console
    private var raConsolesScreen: Screen.RaConsoles? = null // the consoles as read on Achievements: a console opens from them, no read
    private var raGamesSelection = ListSelection(0, 0)   // the games list's row, remembered while in a game
    private var raGamesScreen: Screen.RaGames? = null    // the games list a game was opened from (the left pane beside it)
    private var raGameScreen: Screen.RaGame? = null      // the game page (list and filter) an achievement was opened from
    private var raGameSelection = ListSelection(0, 0)    // its row, remembered while on that achievement

    private val _raProfile = MutableStateFlow<RaProfile?>(null)
    /** The signed-in player's summary beside the RetroAchievements page ([RaProfile]); null signed out or before its first read. */
    val raProfile: StateFlow<RaProfile?> = _raProfile.asStateFlow()
    private val _raProfileFailed = MutableStateFlow(false)
    /** The last read of [raProfile] failed while signed in: with no summary yet, the page says so in place of a wait. */
    val raProfileFailed: StateFlow<Boolean> = _raProfileFailed.asStateFlow()
    private var raProfileJob: Job? = null

    /** The summary is on screen: beside the page, or as its own page. */
    private fun profileShown(): Boolean = screen.value.let { it is Screen.RetroAchievements || it is Screen.RaProfile }

    /** The RetroAchievements page on the row last used there. */
    fun showRetroAchievements() {
        val c = achievements ?: run { host.showTools(); return }
        screen.value = Screen.RetroAchievements
        selection.value = raSelection.clampedTo(raRows(c.state.value, c.download.value).size)
        refreshRaProfile()   // reads the games' snapshot too, so Achievements opens from it at once
    }

    /**
     * Reads the profile again in the background: the cached games (the browser's snapshot, else a read of its own)
     * and the latest unlocks, each with its points and badge from its game's set. A failed read keeps what is shown and
     * marks [raProfileFailed]; a read skipped because the account or the data changed meanwhile marks nothing.
     */
    private fun refreshRaProfile() {
        if (!host.raSignedIn()) { raProfileJob?.cancel(); _raProfile.value = null; _raProfileFailed.value = false; return }
        val c = achievements ?: run { _raProfileFailed.value = true; return }
        val user = settings.raUsername
        raProfileJob?.cancel()
        _raProfileFailed.value = false
        raProfileJob = scope.launch {
            val gen = games.generation
            val read = tryOrNull {
                // With no snapshot the games are read for the sums alone: Achievements still makes its own first read.
                val list = games.peek(user) ?: games.load(user) ?: readRaGames(c)
                val sets = HashMap<String, Pair<Map<Int, RaAchievement>, Map<String, String>>>()   // a game's set and badge listing, read once
                val recent = c.recentUnlocks(RaProfiles.RECENT).map { u ->
                    val (byId, badges) = sets.getOrPut(u.hash) {
                        tryOr({ emptyList() }) { c.achievements(u.hash) }.associateBy { it.id } to tryOr({ emptyMap() }) { c.badgeListing(u.hash) }
                    }
                    val a = byId[u.id]
                    RaProfileUnlock(u.title, u.game, u.at, a?.points ?: 0, a?.let { raBadgeModel(badges, it) })
                }
                RaProfiles.of(list, recent)
            }
            if (settings.raUsername != user || gen != games.generation) return@launch
            if (read != null) _raProfile.value = read else _raProfileFailed.value = true
        }
    }

    /** The game data download's progress page, on its first row. */
    private fun openRaDownload() {
        val c = achievements ?: return
        screen.value = Screen.RaDownload()
        selection.value = ListSelection(0, c.download.value?.items?.size ?: 0)
    }

    /**
     * The download page: UP / DOWN move through its games, Y pauses or resumes, X cancels (after "Cancel download?"), A
     * (Done, once it has ended) clears it, B goes back to the RetroAchievements page on its Progress row, the download
     * running on.
     */
    fun onRaDownloadButton(s: Screen.RaDownload, button: NxButton) {
        val c = achievements ?: run { host.showTools(); return }
        if (s.confirmCancel) {
            when (button) {
                NxButton.A -> { c.cancel(); screen.value = s.copy(confirmCancel = false) }
                NxButton.B -> screen.value = s.copy(confirmCancel = false)
                else -> Unit
            }
            return
        }
        val phase = c.download.value?.phase
        val ongoing = phase == RaDownloadPhase.RUNNING || phase == RaDownloadPhase.PAUSED
        when (button) {
            NxButton.UP -> selection.value = selection.value.clampedTo(c.download.value?.items?.size ?: 0).up()
            NxButton.DOWN -> selection.value = selection.value.clampedTo(c.download.value?.items?.size ?: 0).down()
            NxButton.Y -> if (phase == RaDownloadPhase.RUNNING) c.pause() else if (phase == RaDownloadPhase.PAUSED) c.resume()
            // Done: an ended download is cleared, the page's Progress row with it.
            NxButton.A -> if (!ongoing) { c.clearDownload(); raSelection = ListSelection(0, 0); showRetroAchievements() }
            NxButton.X -> if (ongoing) screen.value = s.copy(confirmCancel = true)
            NxButton.B -> {
                raSelection = ListSelection(raRows(c.state.value, c.download.value).indexOf(RaAction.DOWNLOAD).coerceAtLeast(0), 0)
                showRetroAchievements()
            }
            else -> Unit
        }
    }

    // --- RetroAchievements settings page ---

    private var raSettingsSelection = ListSelection(0, 0)
    private val RA_BUSY = "Busy, try again"
    private val RA_READ_FAILED = "Couldn't read achievements"

    /**
     * The settings page's rows, from the settings and the controller's last status, in groups: Account (Sign in or Sign
     * out with the status under it, Enable achievements, Download all game data), Notifications (with an unlock's sound and screenshot), Achievements (the sort
     * order) and Reset. Each value row carries its values ([raSettingValue]).
     */
    private fun raSettingsRows(): List<RaSettingsRow> {
        val st = (achievements?.state?.value as? RaState.Idle)?.status
        val s = settings
        val signedIn = s.raToken != null   // enabling achievements and downloading game data need an account
        fun value(kind: RaSettingKind, label: String, text: String, enabled: Boolean = true) = RaSettingsRow(
            kind, label, text, enabled = enabled,
            choices = raSettingValue(kind)?.let { v -> v.labels?.let { SettingChoices(it, v.index) } },
        )
        val status = st?.lastError ?: if (signedIn) "Signed in as ${s.raUsername}" else "Not signed in"
        return listOf(
            RaSettingsRow(RaSettingKind.SECTION, "Account"),
            if (signedIn) RaSettingsRow(RaSettingKind.SIGN_OUT, "Sign out", status, warning = st?.lastError != null)
            else RaSettingsRow(RaSettingKind.SIGN_IN, "Sign in", status, warning = st?.lastError != null),
            value(RaSettingKind.ENABLED, "Enable achievements", if (signedIn && s.raEnabled) "On" else "Off", enabled = signedIn),
            RaSettingsRow(RaSettingKind.DOWNLOAD_ALL, "Download all game data", st?.let { "${it.cachedGames} games cached" }, enabled = signedIn),
            RaSettingsRow(RaSettingKind.GAP, ""),
            RaSettingsRow(RaSettingKind.SECTION, "Notifications"),
            value(RaSettingKind.NOTIFICATIONS, "Show notifications", if (s.raShowNotifications) "On" else "Off"),
            value(RaSettingKind.NOTIFICATION_SECONDS, "Notification duration", "${s.raNotificationSeconds} s"),
            value(RaSettingKind.PROGRESS_SECONDS, "Progress duration", if (s.raProgressSeconds == 0) "Off" else "${s.raProgressSeconds} s"),
            value(RaSettingKind.UNLOCK_SOUND, "Unlock sound", if (s.raUnlockSound) "On" else "Off"),
            value(RaSettingKind.UNLOCK_SCREENSHOT, "Screenshot on unlock", if (s.raUnlockScreenshot) "On" else "Off"),
            RaSettingsRow(RaSettingKind.GAP, ""),
            RaSettingsRow(RaSettingKind.SECTION, "Achievements"),
            value(RaSettingKind.SORT_ORDER, "Achievement sort order", s.raSortOrder.label),
            RaSettingsRow(RaSettingKind.GAP, ""),
            RaSettingsRow(RaSettingKind.SECTION, "Reset"),
            RaSettingsRow(RaSettingKind.RESET_ACCOUNT, "Reset account data"),
            RaSettingsRow(RaSettingKind.ERASE_ALL, "Erase all achievement data"),
            RaSettingsRow(RaSettingKind.RESET_SETTINGS, "Reset settings to defaults"),
        )
    }

    /**
     * The settings page's value row [kind] as a [SettingValue] ([settingValue]'s table for this page): the two durations
     * (LEFT / RIGHT stop at their ends, A wraps), the sort order, and the On / Off rows. Each re-renders the page after a
     * change. Null for a row that is not a value row.
     */
    private fun raSettingValue(kind: RaSettingKind?): SettingValue<*>? {
        val s = settings
        fun <T> cycle(values: List<T>, current: T, label: (T) -> String, clamps: Boolean = false, set: (T) -> Unit) =
            SettingValue(values, current, set, label, clamps) { refreshRaSettings() }
        val onOff = { on: Boolean -> if (on) "On" else "Off" }
        return when (kind) {
            RaSettingKind.NOTIFICATION_SECONDS -> cycle((1..5).toList(), s.raNotificationSeconds, { "$it s" }, clamps = true) { s.raNotificationSeconds = it }
            RaSettingKind.PROGRESS_SECONDS -> cycle((0..5).toList(), s.raProgressSeconds, { if (it == 0) "Off" else "$it s" }, clamps = true) { s.raProgressSeconds = it }
            RaSettingKind.SORT_ORDER -> cycle(RaSortOrder.entries, s.raSortOrder, { it.label }) { s.raSortOrder = it }
            RaSettingKind.ENABLED -> cycle(listOf(false, true), s.raEnabled, onOff) { s.raEnabled = it }
            RaSettingKind.NOTIFICATIONS -> cycle(listOf(false, true), s.raShowNotifications, onOff) { s.raShowNotifications = it }
            RaSettingKind.UNLOCK_SOUND -> cycle(listOf(false, true), s.raUnlockSound, onOff) { s.raUnlockSound = it }
            RaSettingKind.UNLOCK_SCREENSHOT -> cycle(listOf(false, true), s.raUnlockScreenshot, onOff) { s.raUnlockScreenshot = it }
            else -> null
        }
    }

    /**
     * Opens on the remembered row, but never on Sign out (nor a group label): the page lands on the row under it
     * instead, so a stray A never signs out.
     */
    private fun openRaSettings() {
        val rows = raSettingsRows()
        screen.value = Screen.RaSettings(rows)
        val sel = raSettingsSelection.clampedTo(rows.size).landOn { rows[it].selectable }
        selection.value = if (rows.getOrNull(sel.index)?.kind != RaSettingKind.SIGN_OUT) sel
            else sel.copy(index = sel.index + 1).clampedTo(rows.size).landOn { rows[it].selectable }
    }

    /** Re-renders the rows, keeping an open sign-in modal or confirm. */
    private fun refreshRaSettings() {
        (screen.value as? Screen.RaSettings)?.let { screen.value = it.copy(rows = raSettingsRows()) }
    }

    /** The controller went idle on the settings page: the rows follow, and a sign-in modal left open over a finished sign-in closes. */
    private fun onRaSettingsIdle() {
        val s = screen.value as? Screen.RaSettings ?: return
        if (s.signingIn && settings.raToken != null) closeRaSignIn(s) else refreshRaSettings()
    }

    /**
     * The controller's state [s] moved while a RetroAchievements page shows ([AppState]'s collector): the page lands on the
     * row that started the job once it is idle again, and the settings page's rows follow.
     */
    fun onRaState(s: RaState, c: RaController) {
        when (screen.value) {
            // Busy shows no rows; back to idle it lands on the row that started the job.
            is Screen.RetroAchievements -> selection.value = (if (selection.value.count == 0) raSelection else selection.value).clampedTo(raRows(s, c.download.value).size)
            is Screen.RaSettings -> if (s is RaState.Idle) onRaSettingsIdle()   // the rows after a sign-in, sign-out or reset
            else -> Unit
        }
    }

    /** The sign-in modal's live username (the composable reports every change), so A can sign in with it. */
    fun raDraftUser(text: String) {
        val s = screen.value as? Screen.RaSettings ?: return
        if (s.signingIn) screen.value = s.copy(draftUser = text)
    }

    /** The sign-in modal's live password; never saved, only sent with the sign-in. */
    fun raDraftPassword(text: String) {
        val s = screen.value as? Screen.RaSettings ?: return
        if (s.signingIn) screen.value = s.copy(draftPassword = text)
    }

    /** Closes the sign-in modal and forgets what was typed. */
    private fun closeRaSignIn(s: Screen.RaSettings) {
        screen.value = s.copy(rows = raSettingsRows(), signingIn = false, draftUser = "", draftPassword = "")
    }

    /** The sign-in modal's A: signs in with the typed entries; a blank one keeps the modal open. */
    private fun submitRaSignIn(s: Screen.RaSettings, c: RaController) {
        if (s.draftUser.isBlank() || s.draftPassword.isBlank()) { error.value = "Enter a username and password"; return }
        if (c.busy) { error.value = RA_BUSY; return }
        closeRaSignIn(s)
        c.login(s.draftUser.trim(), s.draftPassword)
        if (!c.busy) refreshRaSettings()   // finished without suspending
    }

    /** Back to the RetroAchievements page; anything typed is dropped. */
    private fun leaveRaSettings() {
        raSettingsSelection = selection.value
        showRetroAchievements()
    }

    /**
     * The level the left pane shows beside [screen] in the RetroAchievements column browser ([raSplitView]): the screen it
     * was opened from and the row that opened it. The page beside its Settings and the consoles; the consoles beside a
     * console's games; the games beside a game; the game's achievements (its filter kept) beside one achievement. Null
     * for any other screen.
     */
    fun raParent(screen: Screen): RaParent? = when (screen) {
        is Screen.RaSettings, is Screen.RaConsoles, Screen.RaProfile -> RaParent(Screen.RetroAchievements, raPageRow(screen) ?: 0)
        is Screen.RaGames -> raConsolesScreen?.let { RaParent(it, raConsolesSelection.index) }
        is Screen.RaGame -> raGamesScreen?.let { RaParent(it, raGamesSelection.index) }
        is Screen.RaAchievement -> RaParent(raGameScreen ?: Screen.RaGame(screen.game, listOf(screen.achievement), badges = screen.badges), raGameSelection.index)
        else -> null
    }

    /**
     * A tap on row [index] of the dimmed left pane showing [parent] ([raParent]): that level's row opens in place of the
     * current one, as B then A there would (another game's achievements, RetroAchievements Settings beside its page, Sync
     * on the page). The row already open, an open sign-in or confirm, a loading screen, or a pane no longer beside the
     * current level do nothing: a one-tap list ([com.nxredux.mobile.ui.components.nxTap]) calls this twice, and the second call
     * finds the row open (or the screen moved on).
     */
    fun raParentTap(parent: Screen, index: Int) {
        val here = screen.value
        val p = raParent(here) ?: return
        if (p.screen::class != parent::class || index == p.row || loader.active) return
        if (here is Screen.RaSettings) {
            if (here.signingIn || here.confirm != null) return
            raSettingsSelection = selection.value
        }
        when (val ps = p.screen) {
            is Screen.RetroAchievements -> {
                raSelection = ListSelection(index, RaAction.entries.size); showRetroAchievements()
                if (selection.value.index == index) host.openSelected()
            }
            is Screen.RaConsoles -> ps.consoles.getOrNull(index)?.let { openRaConsole(it, ps, ListSelection(index, ps.consoles.size)) }
            // Straight to the tapped game or achievement: the right pane changes, the list never shows on it in between.
            is Screen.RaGames -> ps.games.getOrNull(index)?.let { openRaGame(it, ps, ListSelection(index, ps.games.size)) }
            is Screen.RaGame -> openRaAchievement(ps, ListSelection(index, visibleAchievements(ps).size))
            else -> return
        }
    }

    /** UP/DOWN move, LEFT/RIGHT change a value row, A acts, B closes a dialog or leaves; an open sign-in modal takes A (sign in) and B or MENU (cancel). */
    fun onRaSettingsButton(s: Screen.RaSettings, button: NxButton) {
        val c = achievements ?: run { host.showTools(); return }
        if (s.signingIn) {
            when (button) {
                NxButton.A -> submitRaSignIn(s, c)
                NxButton.B, NxButton.MENU -> closeRaSignIn(s)
                else -> Unit
            }
            return
        }
        if (s.confirm != null) {
            when (button) {
                NxButton.A -> {
                    screen.value = s.copy(confirm = null)
                    if (c.busy) { error.value = RA_BUSY; return }   // a sign-in or other job is still running: nothing would happen
                    forgetRaGames(); when (s.confirm) { RaConfirm.SIGN_OUT -> c.signOut(); RaConfirm.RESET_ACCOUNT -> c.resetAccount(); RaConfirm.ERASE_ALL -> c.eraseAll() }
                    refreshRaSettings()
                }
                NxButton.B -> screen.value = s.copy(confirm = null)
                else -> Unit
            }
            return
        }
        val row = s.rows.getOrNull(selection.value.index)
        when (button) {
            NxButton.UP, NxButton.DOWN -> selection.value = selection.value.step(if (button == NxButton.UP) -1 else 1) { s.rows.getOrNull(it)?.selectable == true }
            // Heard only on a row A started changing ([SettingsController.onRowEditButton]); it steps either way (NX Redux
            // ITEM_CYCLE): a duration stops at its ends, the rest wrap.
            NxButton.LEFT, NxButton.RIGHT -> if (row?.enabled != false) raSettingValue(row?.kind)?.let { v ->
                v.change(if (button == NxButton.RIGHT) 1 else -1, wrap = !v.clamps)
            }
            NxButton.A -> if (row?.enabled == false) Unit else when (row?.kind) {
                // A value row as on Settings: a picker row (many or long values) opens its picker, the others step
                // forward with wrap-around.
                RaSettingKind.ENABLED, RaSettingKind.NOTIFICATIONS, RaSettingKind.NOTIFICATION_SECONDS, RaSettingKind.PROGRESS_SECONDS,
                RaSettingKind.UNLOCK_SOUND, RaSettingKind.UNLOCK_SCREENSHOT, RaSettingKind.SORT_ORDER -> raSettingValue(row.kind)?.let { v ->
                    if (raSettingsTouchRow(row).control == NxSettingControl.PICKER) openRaPicker(row) else v.change(1)
                }
                RaSettingKind.SIGN_IN ->
                    if (c.busy) error.value = RA_BUSY   // a sign-in (or other job) is still running
                    else screen.value = s.copy(signingIn = true, draftUser = settings.raUsername, draftPassword = "")
                RaSettingKind.SIGN_OUT -> screen.value = s.copy(confirm = RaConfirm.SIGN_OUT)
                RaSettingKind.DOWNLOAD_ALL -> {
                    val before = c.download.value
                    c.prefetchAll()
                    // Its progress page (B from there: the RetroAchievements page), even when it ended at once (every game
                    // cached already); a download that could not start goes back to that page.
                    if (c.download.value.let { it != null && it !== before }) { raSettingsSelection = selection.value; openRaDownload() } else leaveRaSettings()
                }
                RaSettingKind.RESET_ACCOUNT -> screen.value = s.copy(confirm = RaConfirm.RESET_ACCOUNT)
                RaSettingKind.ERASE_ALL -> screen.value = s.copy(confirm = RaConfirm.ERASE_ALL)
                RaSettingKind.RESET_SETTINGS -> {
                    // The non-credential defaults; the username and token stay.
                    settings.raEnabled = false; settings.raShowNotifications = true
                    settings.raNotificationSeconds = 3; settings.raProgressSeconds = 1; settings.raSortOrder = RaSortOrder.DEFAULT
                    settings.raUnlockSound = true; settings.raUnlockScreenshot = false
                    refreshRaSettings()
                }
                RaSettingKind.SECTION, RaSettingKind.GAP, null -> Unit
            }
            NxButton.B -> leaveRaSettings()
            else -> Unit
        }
    }

    /**
     * A touch on a settings row's control ([com.nxredux.mobile.ui.components.NxSettingsList]), selecting it: a segment or the
     * switch sets that value ([SettingValue.changeTo]), a picker row opens its picker. Nothing on a dimmed row or under
     * an open sign-in or confirm. The info icon is [AppState]'s ([AppState.showSettingInfo]).
     */
    fun onRaSettingEvent(s: Screen.RaSettings, event: NxSettingEvent) {
        if (s.signingIn || s.confirm != null) return
        val i = event.row
        val row = s.rows.getOrNull(i)?.takeIf { it.selectable && it.enabled } ?: return
        selection.value = selection.value.copy(index = i)
        when (event) {
            is NxSettingEvent.Choose -> raSettingValue(row.kind)?.changeTo(event.index)
            is NxSettingEvent.OpenPicker -> openRaPicker(row)
            is NxSettingEvent.Info -> Unit
        }
    }

    /** [row]'s picker: every value, the current one under the cursor; a pick sets it, the row found again by its kind. */
    private fun openRaPicker(row: RaSettingsRow) {
        val c = row.choices?.takeIf { it.labels.size >= 2 } ?: return
        host.openPicker(row.label, c.labels, c.index) { picked ->
            if (screen.value is Screen.RaSettings) raSettingValue(row.kind)?.changeTo(picked)
        }
    }

    /**
     * Lists the cached games' consoles, on the first row. With a snapshot of the last read ([games]) they show at once and
     * are read again quietly ([refreshRaGames]); with none they are read under the loading overlay. The games are kept
     * with them ([raConsolesScreen]), so a console's games open without another read.
     */
    private fun openRaConsoles() {
        val c = achievements ?: return
        val user = settings.raUsername
        games.peek(user)?.let { showRaConsoles(it); refreshRaGames(c, user); return }
        val here = screen.value
        loader.start {
            games.load(user)?.let { held ->
                if (screen.value === here) { showRaConsoles(held); refreshRaGames(c, user) }
                return@start
            }
            val gen = games.generation
            val read = try { readRaGames(c) } catch (e: RaStoreException) { error.value = RA_READ_FAILED; return@start }
            if (settings.raUsername == user) games.put(user, read, gen)
            if (screen.value !== here) return@start   // the user moved on meanwhile
            showRaConsoles(read)
        }
    }

    private fun showRaConsoles(list: List<RaGameView>) {
        val consoles = Screen.RaConsoles(RaConsoleGroups.of(list))
        raConsolesScreen = consoles; raGamesScreen = null
        screen.value = consoles
        selection.value = ListSelection(0, consoles.consoles.size)
    }

    /** Every cached game, timed for the debug log (the read the snapshot spares the open). */
    private suspend fun readRaGames(c: RaController): List<RaGameView> {
        val start = TimeSource.Monotonic.markNow()
        return c.games(host.libraryIndex()).also { log("RA games refresh: ${it.size} games in ${start.elapsedNow().inWholeMilliseconds} ms") }
    }

    private var raRefreshJob: Job? = null
    private var raGamesStale = false   // a change came in during a refresh's read: read once more after it

    /**
     * Reads the games again in the background, off the main thread, and when they differ from the snapshot saves them and
     * updates the browser in place ([applyRaGames]). A failed read keeps what is shown. One at a time.
     */
    private fun refreshRaGames(c: RaController, user: String) {
        raGamesStale = true
        if (raRefreshJob?.isActive == true) return
        raRefreshJob = scope.launch {
            while (raGamesStale) {
                raGamesStale = false
                val gen = games.generation
                val read = tryOrNull { readRaGames(c) } ?: return@launch
                if (gen != games.generation || settings.raUsername != user) return@launch   // signed out or reset meanwhile
                if (read == games.peek(user)) continue
                games.put(user, read, gen)
                applyRaGames(read)
                if (profileShown()) refreshRaProfile()   // its sums are these games'
            }
        }
    }

    /**
     * The RetroAchievements data changed (a job ended, a game's set was cached): a snapshot held this run is read again
     * now, so the next Achievements opens right. Nothing is read while no snapshot is held.
     */
    fun raDataChanged() {
        val c = achievements ?: return
        if (profileShown()) refreshRaProfile()   // a sync just ended: the summary on screen takes it at once
        val user = settings.raUsername
        if (games.peek(user) != null) refreshRaGames(c, user)
    }

    /** Sign-out, reset or erase: the snapshot belongs to the data and account going away. */
    private fun forgetRaGames() {
        games.clear()
        raFetches.values.removeAll { it is RaGameFetch.Cached }   // their data may be gone: the panel downloads the game again
        raRefreshJob?.cancel(); raRefreshJob = null
        raProfileJob?.cancel(); _raProfile.value = null; _raProfileFailed.value = false
        raConsolesScreen = null; raGamesScreen = null
    }

    /**
     * A refresh's [list] into the browser: the consoles and a console's games shown, or kept for B, are replaced, each
     * highlight staying on the same console or game. Nothing changes when the consoles read the same.
     */
    private fun applyRaGames(list: List<RaGameView>) {
        val old = raConsolesScreen ?: return
        val new = Screen.RaConsoles(RaConsoleGroups.of(list))
        if (new == old) return
        raConsolesScreen = new
        fun consoleRow(sel: ListSelection) = ListSelection(RaConsoleGroups.keptIndex(old.consoles, sel.index, new.consoles) { it.name }, new.consoles.size)
        fun regames(gs: Screen.RaGames, sel: ListSelection): Pair<Screen.RaGames, ListSelection>? {
            val now = new.consoles.firstOrNull { it.name == gs.console }?.games ?: return null
            if (now == gs.games) return null
            return gs.copy(games = now) to ListSelection(RaConsoleGroups.keptIndex(gs.games, sel.index, now) { it.hash }, now.size)
        }
        raConsolesSelection = consoleRow(raConsolesSelection)
        raGamesScreen?.let { gs -> regames(gs, raGamesSelection)?.let { (g, row) -> raGamesScreen = g; raGamesSelection = row } }
        when (val s = screen.value) {
            is Screen.RaConsoles -> { val row = consoleRow(selection.value); screen.value = new; selection.value = row }
            is Screen.RaGames -> regames(s, selection.value)?.let { (g, row) -> screen.value = g; selection.value = row }
            else -> Unit
        }
    }

    /** [console]'s games from [consoles] on row [row] (the consoles, or a console's games beside them), on the first row. */
    private fun openRaConsole(console: RaConsoleView, consoles: Screen.RaConsoles, row: ListSelection) {
        raConsolesScreen = consoles; raConsolesSelection = row
        screen.value = Screen.RaGames(console.name, console.games)
        selection.value = ListSelection(0, console.games.size)
    }

    /**
     * Back from [page] to the games it was opened from, on its row, at once: the game's row and its console's sums take
     * the unlocks its page read; anything else cached since shows on the next Achievements.
     */
    private fun returnToRaGames(page: Screen.RaGame) {
        val games = raGamesScreen ?: return openRaConsoles()
        val list = page.achievements
        val read = page.game.copy(
            unlocked = list.count { it.state != RaAchievementState.LOCKED }, total = list.size,
            pending = list.count { it.state == RaAchievementState.PENDING },
        )
        fun List<RaGameView>.withRead() = map { if (it.hash == read.hash) read else it }
        val updated = games.copy(games = games.games.withRead())
        raGamesScreen = updated
        raConsolesScreen = raConsolesScreen?.let { cs -> cs.copy(consoles = cs.consoles.map { if (it.name == games.console) it.copy(games = it.games.withRead()) else it }) }
        this.games.patch(settings.raUsername, read)
        screen.value = updated
        selection.value = raGamesSelection.clampedTo(updated.games.size)
    }

    /** Back from a console's games to the consoles, on the console's row. */
    private fun returnToRaConsoles() {
        val consoles = raConsolesScreen ?: return openRaConsoles()
        screen.value = consoles
        selection.value = raConsolesSelection.clampedTo(consoles.consoles.size)
    }

    /**
     * Opens [game]'s achievements from [games] on row [row] (the list, or a game page beside it in the column browser:
     * that page stays until the new one has loaded, so the list never shows in between).
     */
    private fun openRaGame(game: RaGameView, games: Screen.RaGames, row: ListSelection) {
        val c = achievements ?: return
        val here = screen.value
        loader.start {
            val list = try { c.achievements(game.hash) } catch (e: RaStoreException) { error.value = RA_READ_FAILED; return@start }
            val badges = try { c.badgeListing(game.hash) } catch (e: RaStoreException) { emptyMap() }
            // A refresh may have replaced the list meanwhile: still there, and the game's row is found in the new one.
            val now = screen.value
            val refreshed = (now as? Screen.RaGames)?.takeIf { here is Screen.RaGames && it.console == here.console }
            if (now !== here && refreshed == null) return@start   // the user moved on meanwhile
            val from = refreshed ?: raGamesScreen?.takeIf { it.console == games.console && here !is Screen.RaGames } ?: games
            raGamesScreen = from
            raGamesSelection = from.games.indexOfFirst { it.hash == game.hash }.takeIf { it >= 0 }?.let { ListSelection(it, from.games.size) } ?: row
            screen.value = Screen.RaGame(game, list.sortedBy(settings.raSortOrder), badges = badges)
            selection.value = ListSelection(0, list.size)
        }
    }

    /** UP/DOWN move over the action rows; A runs the highlighted one; B cancels a running job or goes back. */
    fun onRaButton(button: NxButton) {
        val c = achievements ?: run { host.showTools(); return }
        when (button) {
            NxButton.UP -> selection.value = selection.value.up()
            NxButton.DOWN -> selection.value = selection.value.down()
            NxButton.A -> {
                val action = raRows(c.state.value, c.download.value).getOrNull(selection.value.index) ?: return
                raSelection = selection.value
                when (action) {
                    RaAction.PROFILE -> { screen.value = Screen.RaProfile; selection.value = ListSelection(0, 0); refreshRaProfile() }
                    RaAction.ACHIEVEMENTS -> openRaConsoles()
                    RaAction.SYNC -> c.syncNow()
                    RaAction.SETTINGS -> openRaSettings()
                    RaAction.DOWNLOAD -> openRaDownload()
                }
            }
            // B cancels a sync (its progress fills the page); beside a download, or idle, it leaves (the download runs on).
            // A sign-in or reset runs to its end.
            NxButton.B -> when (c.state.value) {
                is RaState.Syncing -> c.cancel()
                is RaState.Idle, is RaState.Prefetching -> { raSelection = selection.value; host.showTools() }
                else -> Unit
            }
            else -> Unit
        }
    }

    /** [game]'s achievement on row [row], from that page (or from the achievement beside it in the column browser). */
    private fun openRaAchievement(game: Screen.RaGame, row: ListSelection) {
        val a = visibleAchievements(game).getOrNull(row.index) ?: return
        raGameScreen = game; raGameSelection = row
        screen.value = Screen.RaAchievement(game.game, a, game.badges)
    }

    /** The browser screens: UP/DOWN move (or scroll a page that is only read), A opens, Y (a game) toggles locked-only, B goes up one level. */
    fun onRaBrowserButton(s: Screen, button: NxButton) {
        if (s is Screen.RaProfile || s is Screen.RaAchievement) { if (button == NxButton.B) raBack(s) else raReadScroll.press(button); return }   // a page to read: Back, and its scroll
        when (button) {
            NxButton.UP -> selection.value = selection.value.up()
            NxButton.DOWN -> selection.value = selection.value.down()
            NxButton.A -> when (s) {
                is Screen.RaConsoles -> s.consoles.getOrNull(selection.value.index)?.let { openRaConsole(it, s, selection.value) }
                is Screen.RaGames -> s.games.getOrNull(selection.value.index)?.let { openRaGame(it, s, selection.value) }
                is Screen.RaGame -> openRaAchievement(s, selection.value)
                else -> Unit
            }
            NxButton.Y -> (s as? Screen.RaGame)?.let {
                val toggled = it.copy(lockedOnly = !it.lockedOnly)
                screen.value = toggled
                selection.value = selection.value.clampedTo(visibleAchievements(toggled).size)
                // On touch the filter is an icon only, so it says what it did.
                host.showNotice(if (toggled.lockedOnly) "Showing locked achievements only" else "Showing all achievements")
            }
            NxButton.B -> raBack(s)
            else -> Unit
        }
    }

    /** One level up the RetroAchievements screens, each landing on the row it was left on; Achievements reads afresh. */
    fun raBack(s: Screen) {
        when (s) {
            is Screen.RaAchievement -> {
                // Back to the game page it came from, with the same filter and row.
                val g = raGameScreen ?: Screen.RaGame(s.game, listOf(s.achievement), badges = s.badges)
                screen.value = g
                selection.value = raGameSelection.clampedTo(visibleAchievements(g).size)
            }
            is Screen.RaGame -> returnToRaGames(s)
            is Screen.RaGames -> returnToRaConsoles()
            is Screen.RaConsoles, Screen.RaProfile -> showRetroAchievements()
            is Screen.RaSettings -> onRaSettingsButton(s, NxButton.B)
            Screen.RetroAchievements -> onRaButton(NxButton.B)
            else -> Unit
        }
    }
}
