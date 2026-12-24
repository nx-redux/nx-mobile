package com.nxredux.mobile.ui

import com.nxredux.mobile.library.of
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.scraper.ArtworkController
import com.nxredux.mobile.scraper.JobPhase
import com.nxredux.mobile.scraper.KeyResult
import com.nxredux.mobile.scraper.OptimizePlan
import com.nxredux.mobile.scraper.SignInResult
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.tryOrAny
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.components.NxSettingEvent
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext

/** Under SteamGridDB's kinds in Art to fetch while no key is set. */
internal const val NEEDS_SGDB_KEY = "Needs a SteamGridDB key"

/**
 * Whether Art to fetch still has [kind] on, so Reset's confirm can say the next fetch brings it back: the 2D box, wheel
 * and mix by their switches; SteamGridDB's kinds by theirs only while its key is set (without one nothing fetches them);
 * the screenshot and 3D box are always fetched, so never named.
 */
internal fun artFetchedOn(kind: ArtSlot?, settings: AppSettings, sgdbKeySet: Boolean): Boolean = when (kind) {
    ArtSlot.BOX_2D -> settings.artBox2d
    ArtSlot.WHEEL -> settings.artWheel
    ArtSlot.MIX -> settings.artMix
    ArtSlot.SQUARE -> sgdbKeySet && settings.artSquare
    ArtSlot.LANDSCAPE -> sgdbKeySet && settings.artLandscape
    ArtSlot.PORTRAIT -> sgdbKeySet && settings.artPortrait
    ArtSlot.HERO -> sgdbKeySet && settings.artHero
    else -> false
}

/** The error shown when an artwork action fails outside the controller's own handling (a full or failing store). */
internal const val ARTWORK_STORAGE_ERROR = "Couldn't save artwork data"

/**
 * Runs an artwork action; a failure other than cancellation becomes [ARTWORK_STORAGE_ERROR] instead of an uncaught
 * throw on the UI scope (which has no handler), as ContextMenuController.menuAction does.
 */
internal suspend fun guardArtwork(error: MutableStateFlow<String?>, block: suspend () -> Unit) {
    tryOrAny({ error.value = ARTWORK_STORAGE_ERROR }) { block() }
}

/**
 * Apps → Artwork → Settings: Replace existing art, the optional art (2D box art, Wheel, Mix, SteamGridDB's kinds), the art
 * sources' accounts (ScreenScraper sign-in modal and the SteamGridDB key prompt, drafts in the screen, as
 * RetroAchievements), Clear unused images, Optimize images and Reset artwork. [showPage] goes back to the Artwork page on
 * a row; [pageChanged] redraws the Artwork page when it is open (what Optimize images would convert is in it).
 */
internal class ArtworkAccountSettings(
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val error: MutableStateFlow<String?>,
    private val settings: AppSettings,
    private val loader: ScreenLoader,
    private val controller: ArtworkController,
    private val host: ArtworkScreenHost,
    private val openUrl: (String) -> Unit,
    private val showPage: (ArtworkAction?) -> Unit,
    private val pageChanged: () -> Unit,
) {
    /** The Change art preview cache's size, read when the page opens and after a clear (the rows are built synchronously). */
    private var cacheBytes = 0L

    private fun refreshCacheSize() {
        scope.launch { quietly { cacheBytes = controller.optionCacheSize() }; refreshSettings() }
    }

    private val signedIn: Boolean get() = settings.ssUsername.isNotEmpty() && settings.ssPassword != null

    /**
     * In groups: Art to fetch (Replace existing art and the optional art: 2D box art, Wheel, Mix, then Square, Landscape,
     * Portrait and Hero art when the build offers SteamGridDB, then Fetch while browsing with ScreenScraper; only when fetching
     * is available), then one group per account the build offers: ScreenScraper's
     * login / logout row, the SteamGridDB key row (the key prompt, or once set Remove), each with its sign-up link under it
     * while that account is not set up; then Storage (Clear unused images, Optimize images when fetching is available, Reset
     * artwork). SteamGridDB's kinds show without a key so the switches can be found, dimmed with [NEEDS_SGDB_KEY] under
     * them, as only that key fetches them.
     */
    private fun settingRows(): List<ArtworkSettingRow> = buildList {
        if (controller.available) {
            add(ArtworkSettingRow(ArtworkSettingKind.SECTION, "Art to fetch"))
            add(ArtworkSettingRow(ArtworkSettingKind.REPLACE, "Replace existing art", onOff(settings.artReplaceExisting)))
            add(ArtworkSettingRow(ArtworkSettingKind.BOX2D, "2D box art", onOff(settings.artBox2d)))
            add(ArtworkSettingRow(ArtworkSettingKind.WHEEL, "Wheel", onOff(settings.artWheel)))
            add(ArtworkSettingRow(ArtworkSettingKind.MIX, "Mix", onOff(settings.artMix)))
            if (controller.sgdbAvailable) {
                val key = controller.sgdbKeySet
                fun sgdbRow(kind: ArtworkSettingKind, label: String, on: Boolean) =
                    add(ArtworkSettingRow(kind, label, onOff(on), enabled = key, hint = NEEDS_SGDB_KEY.takeUnless { key }))
                sgdbRow(ArtworkSettingKind.SQUARE, "Square art", settings.artSquare)
                sgdbRow(ArtworkSettingKind.LANDSCAPE, "Landscape art", settings.artLandscape)
                sgdbRow(ArtworkSettingKind.PORTRAIT, "Portrait art", settings.artPortrait)
                sgdbRow(ArtworkSettingKind.HERO, "Hero art", settings.artHero)
            }
            if (controller.ssAvailable) add(ArtworkSettingRow(ArtworkSettingKind.FETCH_INFO, "Fetch while browsing", onOff(settings.fetchGameInfo)))
        }
        fun section(label: String) {
            if (isNotEmpty()) add(ArtworkSettingRow(ArtworkSettingKind.GAP, ""))
            add(ArtworkSettingRow(ArtworkSettingKind.SECTION, label))
        }
        // ScreenScraper: signed in, a logout row with today's requests (the name and password not shown); signed out,
        // login and Create an account.
        if (controller.ssAvailable) {
            section("ScreenScraper account")
            // Login and logout are dimmed while art is downloading (the job runs under the login it started with).
            val idle = controller.state.value.phase != JobPhase.RUNNING
            if (signedIn) add(ArtworkSettingRow(
                ArtworkSettingKind.SS_LOGOUT, "ScreenScraper logout", controller.state.value.quota?.let { "${quotaText(it)} today" } ?: "—",
                enabled = idle,
            ))
            else {
                add(ArtworkSettingRow(ArtworkSettingKind.SS_LOGIN, "ScreenScraper login", enabled = idle))
                add(ArtworkSettingRow(ArtworkSettingKind.SS_SIGNUP, "Create an account"))
            }
        }
        if (controller.sgdbAvailable) {
            section("SteamGridDB account")
            val set = controller.sgdbKeySet
            // Dimmed while art is downloading, as ScreenScraper's logout: the job is asking SteamGridDB with this key.
            if (set) add(ArtworkSettingRow(ArtworkSettingKind.SGDB_REMOVE, "Remove SteamGridDB key", enabled = controller.state.value.phase != JobPhase.RUNNING))
            else {
                add(ArtworkSettingRow(ArtworkSettingKind.SGDB_KEY, "SteamGridDB API key", "Not set"))
                add(ArtworkSettingRow(ArtworkSettingKind.SGDB_GET, "Get a key"))
            }
        }
        if (isNotEmpty()) section("Storage")   // alone on the page it needs no heading
        add(ArtworkSettingRow(ArtworkSettingKind.CLEAR_CACHE, "Clear unused images", formatBytes(cacheBytes)))
        if (controller.available) add(optimizeRow())
        add(ArtworkSettingRow(ArtworkSettingKind.RESET, "Reset artwork"))
    }

    /**
     * The Settings page as it would open now (no modal), for the wide stage's preview ([ArtworkScreenController.preview]).
     * What Optimize images would convert is counted the first time it is previewed: the count lists every art folder.
     */
    fun settingsPage(): Screen.ArtworkSettings {
        if (optimizePlan == null && !planLoading) loadOptimizePlan()
        return Screen.ArtworkSettings(settingRows())
    }

    /** The key prompt was opened from the Artwork page's card: Cancel goes back there. */
    private var keyFromCard = false

    fun openSettings(on: ArtworkSettingKind? = null) {
        keyFromCard = false
        val rows = settingRows()
        screen.value = Screen.ArtworkSettings(rows)
        selection.value = ListSelection(on?.let { k -> rows.indexOfFirst { it.kind == k } }?.coerceAtLeast(0) ?: 0, rows.size)
            .landOn { rows[it].selectable }
        refreshCacheSize()
        loadOptimizePlan()
        // The quota row follows through [refreshSettings]; a failed read keeps "—".
        if (controller.ssAvailable && signedIn) scope.launch { quietly { controller.refreshQuota() } }
    }

    /** Settings with the SteamGridDB key prompt open, from the Artwork page's tip. */
    fun openKeyPrompt() {
        openSettings(ArtworkSettingKind.SGDB_KEY)
        keyFromCard = true
        (screen.value as? Screen.ArtworkSettings)?.let { screen.value = it.copy(editingKey = true, draftKey = "") }
    }

    private suspend fun quietly(block: suspend () -> Unit) = tryOrAny({}) { block() }

    /** Rebuilds the Settings rows in place (an open modal kept), the highlight kept on its row ([keepRow]). */
    fun refreshSettings() {
        val s = screen.value as? Screen.ArtworkSettings ?: return
        showRows(s.copy(rows = settingRows(), confirmOptimize = s.confirmOptimize && optimizeCanStart()), s.rows)
    }

    /** Shows [next], its rows rebuilt from [before]'s, the highlight kept on the same row ([keepRow]). */
    private fun showRows(next: Screen.ArtworkSettings, before: List<ArtworkSettingRow>) {
        screen.value = next
        selection.value = ListSelection(keepRow(before, selection.value.index, next.rows), next.rows.size)
    }

    /**
     * Where the highlight goes when the rows change, so a second A never lands on another action: the same row kind
     * when it is still there; ScreenScraper's login for its logout (and back), a source's key row for its Remove row (and
     * back); otherwise the nearest row above it that stays, or the first. Never a group label or gap.
     */
    private fun keepRow(before: List<ArtworkSettingRow>, index: Int, rows: List<ArtworkSettingRow>): Int {
        fun at(kind: ArtworkSettingKind) = rows.indexOfFirst { it.kind == kind && it.selectable }.takeIf { it >= 0 }
        val first = rows.indexOfFirst { it.selectable }.coerceAtLeast(0)
        val kind = before.getOrNull(index)?.takeIf { it.selectable }?.kind
            ?: return ListSelection(index, rows.size).clampedTo(rows.size).landOn { rows[it].selectable }.index
        at(kind)?.let { return it }
        when (kind) {
            ArtworkSettingKind.SS_LOGOUT -> at(ArtworkSettingKind.SS_LOGIN)
            ArtworkSettingKind.SS_LOGIN, ArtworkSettingKind.SS_SIGNUP -> at(ArtworkSettingKind.SS_LOGOUT)
            ArtworkSettingKind.SGDB_KEY, ArtworkSettingKind.SGDB_GET -> at(ArtworkSettingKind.SGDB_REMOVE)
            ArtworkSettingKind.SGDB_REMOVE -> at(ArtworkSettingKind.SGDB_KEY)
            else -> null
        }?.let { return it }
        return (index - 1 downTo 0).firstNotNullOfOrNull { i -> before[i].takeIf { it.selectable }?.let { at(it.kind) } } ?: first
    }

    fun draftUser(text: String) {
        val s = screen.value as? Screen.ArtworkSettings ?: return
        if (s.signingIn) screen.value = s.copy(draftUser = text)
    }

    fun draftPassword(text: String) {
        val s = screen.value as? Screen.ArtworkSettings ?: return
        if (s.signingIn) screen.value = s.copy(draftPassword = text)
    }

    fun draftKey(text: String) {
        val s = screen.value as? Screen.ArtworkSettings ?: return
        if (s.editingKey) screen.value = s.copy(draftKey = text)
    }

    private fun closeKey(s: Screen.ArtworkSettings) {
        keyFromCard = false
        showRows(s.copy(rows = settingRows(), editingKey = false, draftKey = ""), s.rows)
    }

    /**
     * Checks the typed key under the loader; the source's answer decides whether it is saved
     * ([ArtworkController.setSgdbKey]).
     */
    private fun submitKey(s: Screen.ArtworkSettings) {
        val key = s.draftKey.trim()
        if (key.isEmpty()) { error.value = "Enter a SteamGridDB API key"; return }
        closeKey(s)
        loader.start(message = "Checking key…", cancellable = false) {
            guardArtwork(error) {
                val result = controller.setSgdbKey(key)
                if (result == KeyResult.OK) host.showNotice(keyResultText(result)) else error.value = keyResultText(result)
            }
            refreshSettings()
        }
    }

    private fun closeSignIn(s: Screen.ArtworkSettings) {
        showRows(s.copy(rows = settingRows(), signingIn = false, draftUser = "", draftPassword = ""), s.rows)
    }

    private fun submitSignIn(s: Screen.ArtworkSettings) {
        if (s.draftUser.isBlank() || s.draftPassword.isBlank()) { error.value = "Enter a username and password"; return }
        val user = s.draftUser.trim()
        val password = s.draftPassword
        closeSignIn(s)
        // A fetch that started while the prompt was open keeps its login: the row is dimmed now, as logout's.
        if (controller.state.value.phase == JobPhase.RUNNING) return
        loader.start(message = "Signing in…", cancellable = false) {
            guardArtwork(error) {
                val result = controller.signIn(user, password)
                if (result == SignInResult.OK) host.showNotice(signInText(result)) else error.value = signInText(result)
            }
            refreshSettings()
        }
    }

    fun onSettingsButton(s: Screen.ArtworkSettings, button: NxButton) {
        if (s.signingIn) {
            when (button) {
                NxButton.A -> submitSignIn(s)
                NxButton.B, NxButton.MENU -> closeSignIn(s)
                else -> Unit
            }
            return
        }
        if (s.confirmLogout) {
            when (button) {
                NxButton.A -> {
                    screen.value = s.copy(confirmLogout = false)
                    // A fetch that started while the dialog was open keeps the login.
                    if (controller.state.value.phase != JobPhase.RUNNING) { controller.signOut(); refreshSettings(); host.showNotice("Signed out") }
                    else refreshSettings()
                }
                NxButton.B, NxButton.MENU -> screen.value = s.copy(confirmLogout = false)
                else -> Unit
            }
            return
        }
        if (s.confirmClearCache) {
            when (button) {
                NxButton.A -> {
                    screen.value = s.copy(confirmClearCache = false)
                    scope.launch {
                        guardArtwork(error) {
                            val freed = controller.clearOptionCache()
                            cacheBytes = 0
                            host.showNotice("Cleared ${formatBytes(freed)}")
                        }
                        refreshSettings()
                    }
                }
                NxButton.B, NxButton.MENU -> screen.value = s.copy(confirmClearCache = false)
                else -> Unit
            }
            return
        }
        if (s.confirmOptimize) {
            when (button) {
                NxButton.A -> { screen.value = s.copy(confirmOptimize = false); if (optimizeCanStart()) runOptimize() }
                NxButton.B, NxButton.MENU -> screen.value = s.copy(confirmOptimize = false)
                else -> Unit
            }
            return
        }
        if (s.editingKey) {
            when (button) {
                NxButton.A -> submitKey(s)
                NxButton.B, NxButton.MENU -> if (keyFromCard) showPage(null) else closeKey(s)
                else -> Unit
            }
            return
        }
        val row = s.rows.getOrNull(selection.value.index)
        when (button) {
            NxButton.UP, NxButton.DOWN -> selection.value = selection.value.step(if (button == NxButton.UP) -1 else 1) { s.rows.getOrNull(it)?.selectable == true }
            NxButton.A -> if (row?.enabled == true) when (row.kind) {
                ArtworkSettingKind.REPLACE, ArtworkSettingKind.BOX2D, ArtworkSettingKind.WHEEL, ArtworkSettingKind.MIX,
                ArtworkSettingKind.SQUARE, ArtworkSettingKind.LANDSCAPE, ArtworkSettingKind.PORTRAIT, ArtworkSettingKind.HERO,
                ArtworkSettingKind.FETCH_INFO -> toggle(row.kind)
                ArtworkSettingKind.SS_LOGIN ->
                    screen.value = s.copy(signingIn = true, draftUser = settings.ssUsername, draftPassword = "")
                ArtworkSettingKind.SS_LOGOUT -> screen.value = s.copy(confirmLogout = true)
                ArtworkSettingKind.SGDB_KEY -> screen.value = s.copy(editingKey = true, draftKey = "")
                ArtworkSettingKind.SS_SIGNUP -> openUrl(SS_SIGNUP_URL)
                ArtworkSettingKind.SGDB_GET -> openUrl(SGDB_KEY_URL)
                ArtworkSettingKind.SGDB_REMOVE -> { controller.clearSgdbKey(); refreshSettings(); host.showNotice("SteamGridDB key removed") }
                ArtworkSettingKind.CLEAR_CACHE -> screen.value = s.copy(confirmClearCache = true)
                ArtworkSettingKind.OPTIMIZE -> if (optimizeProgress != null) stopOptimize() else screen.value = s.copy(confirmOptimize = true)
                ArtworkSettingKind.RESET -> openReset()
                ArtworkSettingKind.SECTION, ArtworkSettingKind.GAP -> Unit
            }
            NxButton.B -> showPage(ArtworkAction.SETTINGS)
            else -> Unit
        }
    }

    /**
     * A touch on a Settings row's switch ([com.nxredux.mobile.ui.components.NxSettingsList]), selecting it: an On/Off row set to
     * choice [NxSettingEvent.Choose.index] (Off, On), flipped only when that is not its value already. Nothing under an
     * open prompt or dialog; the info icon is [AppState]'s.
     */
    fun onSettingEvent(s: Screen.ArtworkSettings, event: NxSettingEvent) {
        if (s.dialogOpen || event !is NxSettingEvent.Choose) return
        val row = s.rows.getOrNull(event.row)?.takeIf { it.selectable && it.enabled } ?: return
        selection.value = selection.value.copy(index = event.row)
        if (row.kind.toggle && (event.index == 1) != (row.secondary == "On")) toggle(row.kind)
    }

    private fun onOff(on: Boolean) = if (on) "On" else "Off"

    /** Flips an On/Off row's setting (the Wheel and the Mix are independent). */
    private fun toggle(kind: ArtworkSettingKind) {
        when (kind) {
            ArtworkSettingKind.REPLACE -> settings.artReplaceExisting = !settings.artReplaceExisting
            ArtworkSettingKind.BOX2D -> settings.artBox2d = !settings.artBox2d
            ArtworkSettingKind.WHEEL -> settings.artWheel = !settings.artWheel
            ArtworkSettingKind.MIX -> settings.artMix = !settings.artMix
            ArtworkSettingKind.SQUARE -> settings.artSquare = !settings.artSquare
            ArtworkSettingKind.LANDSCAPE -> settings.artLandscape = !settings.artLandscape
            ArtworkSettingKind.PORTRAIT -> settings.artPortrait = !settings.artPortrait
            ArtworkSettingKind.HERO -> settings.artHero = !settings.artHero
            ArtworkSettingKind.FETCH_INFO -> settings.fetchGameInfo = !settings.fetchGameInfo
            else -> return
        }
        refreshSettings()
    }

    // --- Optimize images ---

    /** What Optimize images would convert, as last counted; null before and while counted again. */
    var optimizePlan: OptimizePlan? = null
        private set
    /** Images done and in all while Optimize images runs; null otherwise. */
    private var optimizeProgress: Pair<Int, Int>? = null
    /** Set by A on the row while it runs: it stops after the current image. */
    @Volatile private var optimizeStop = false

    /** Something to convert, no art fetch running and not running already: the row's A asks, the confirm's runs. */
    private fun optimizeCanStart() = optimizeProgress == null && !jobRunning() && (optimizePlan?.files ?: 0) > 0

    /**
     * Optimize images in Storage: what it would convert, or its progress while it runs. Dimmed with nothing to convert or
     * while art is downloading (the run is refused then); while it runs A stops it, dimmed once asked.
     */
    private fun optimizeRow(): ArtworkSettingRow {
        val running = optimizeProgress != null
        val fetching = !running && jobRunning()
        return ArtworkSettingRow(
            ArtworkSettingKind.OPTIMIZE, OPTIMIZE_TITLE, optimizeRowText(optimizePlan, optimizeProgress),
            enabled = if (running) !optimizeStop else optimizeCanStart(),
            hint = RESET_RUNNING_LINE.takeIf { fetching }, action = "Stop".takeIf { running },
        )
    }

    /**
     * Counts what Optimize images would convert, off the main thread; Settings or the Artwork page (its Settings preview)
     * shows it. Not while it runs: the count follows its end.
     */
    fun loadOptimizePlan() {
        if (!controller.available || optimizeProgress != null) return
        planLoading = true
        scope.launch {
            val plan = try {
                tryOrAny({ null }) { controller.optimizePlan() }
            } finally {
                planLoading = false
            } ?: return@launch
            if (optimizeProgress != null) return@launch
            optimizePlan = plan
            refreshSettings()
            pageChanged()
        }
    }

    /** [loadOptimizePlan] is counting. */
    private var planLoading = false

    private fun stopOptimize() {
        if (optimizeStop) return
        optimizeStop = true
        refreshSettings()
    }

    /**
     * Runs Optimize images in this controller's scope, so it carries on when Settings is left; its progress moves the row
     * on (on this scope's own dispatcher). Then its notice, and Storage's sizes read again.
     */
    private fun runOptimize() {
        optimizeStop = false
        optimizeProgress = 0 to (optimizePlan?.files ?: 0)
        refreshSettings()
        scope.launch {
            val ui = currentCoroutineContext()[ContinuationInterceptor] ?: EmptyCoroutineContext
            guardArtwork(error) {
                val result = controller.optimizeArt(stop = { optimizeStop }) { done, total ->
                    withContext(ui) {
                        if (optimizeProgress != null) { optimizeProgress = done to total; refreshSettings() }
                    }
                }
                host.showNotice(optimizeResultText(result))
            }
            optimizeProgress = null
            optimizeStop = false
            optimizePlan = null
            refreshSettings()
            refreshCacheSize()
            loadOptimizePlan()
        }
    }

    // --- Reset ---

    private fun openReset() {
        // SteamGridDB's kinds are fetched only with its key; without one each is offered while any game still has some.
        val games = if (controller.sgdbKeySet) emptyList() else host.games()
        val offered = RESET_KINDS.filter { k -> k !in SGDB_KINDS || controller.sgdbKeySet || games.any { it.art.of(k) != null } }
        val s = Screen.ArtworkReset(offered, running = jobRunning())
        screen.value = s
        selection.value = ListSelection(0, resetRows(s).size)
        loadResetSizes()
    }

    private fun jobRunning() = controller.state.value.phase == JobPhase.RUNNING

    /** Reset's sizes, read off the main thread; shown if Reset is still open. */
    private fun loadResetSizes() {
        scope.launch {
            val sizes = tryOrAny({ null }) { controller.resetSizes() } ?: return@launch
            (screen.value as? Screen.ArtworkReset)?.let { screen.value = it.copy(sizes = sizes) }
        }
    }

    /** The job moved on: Reset's rows follow whether a fetch runs (a confirm open as one starts closes). */
    fun refreshReset() {
        val s = screen.value as? Screen.ArtworkReset ?: return
        val running = jobRunning()
        if (running != s.running) screen.value = s.copy(running = running, confirm = s.confirm && !running)
    }

    fun onResetButton(s: Screen.ArtworkReset, button: NxButton) {
        if (s.confirm) {
            when (button) {
                NxButton.LEFT -> screen.value = s.copy(choice = 0)
                NxButton.RIGHT -> screen.value = s.copy(choice = RESET_CHOICES.lastIndex)
                NxButton.A -> if (s.choice == 0) runReset(s) else screen.value = s.copy(confirm = false)
                NxButton.B -> screen.value = s.copy(confirm = false)
                else -> Unit
            }
            return
        }
        val rows = resetRows(s)
        val row = rows.getOrNull(selection.value.index)
        when (button) {
            NxButton.UP, NxButton.DOWN -> selection.value = selection.value.step(if (button == NxButton.UP) -1 else 1) { rows.getOrNull(it) != ResetRow.Gap }
            NxButton.A -> if (row != null && resetEnabled(s, row)) {
                val kind = (row as? ResetRow.Kind)?.slot
                screen.value = s.copy(confirm = true, kind = kind, stillOn = artFetchedOn(kind, settings, controller.sgdbKeySet), choice = 0)
            }
            NxButton.B -> openSettings(ArtworkSettingKind.RESET)
            else -> Unit
        }
    }

    /** A tap on the confirm's button [choice] ([RESET_CHOICES]). */
    fun chooseReset(s: Screen.ArtworkReset, choice: Int) {
        if (s.confirm) onResetButton(s.copy(choice = choice), NxButton.A)
    }

    /** Deletes the confirm's kind (or all art) for every console, then reads the sizes again. */
    private fun runReset(s: Screen.ArtworkReset) {
        screen.value = s.copy(confirm = false)
        loader.start(message = "Deleting art…", cancellable = false) {
            guardArtwork(error) {
                host.showNotice(resetText(controller.resetArt(null, s.kind?.let(::setOf))))
            }
            loadResetSizes()
        }
    }
}
