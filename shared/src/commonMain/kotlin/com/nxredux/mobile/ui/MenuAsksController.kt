package com.nxredux.mobile.ui

import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.ui.nx.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the menu's asks need of the state that hosts them ([AppState]). */
internal interface MenuAsksHost {
    fun kidsToolsAllowed(): Boolean
    fun kidsLocked(): Boolean
    /** First setup has the screen. */
    fun firstSetup(): Boolean
    fun loaderActive(): Boolean
    /** The Netplay sheet is up. */
    fun netplayOpen(): Boolean
    /** [tag]'s ("NDS", "3DS") Download Play row shows. */
    fun downloadPlayOn(tag: String): Boolean
    fun back(): Boolean
    /** A Download Play switch changed: the consoles and the main menu follow. */
    suspend fun downloadPlayChanged()
    fun showNotice(text: String)
}

/** The first-launch tips and the "Keep Download Play?" question: when each shows, its guard and its answer. */
internal class MenuAsksController(
    private val scope: CoroutineScope,
    private val _screen: MutableStateFlow<Screen>,
    private val _error: StateFlow<String?>,
    private val _androidGamesAsk: StateFlow<AndroidGamesAsk?>,
    private val _panelOpen: StateFlow<Boolean>,
    private val deps: AppDeps,
    private val updates: UpdatePromptController,
    private val host: MenuAsksHost,
) {
    private val _firstTip = MutableStateFlow<FirstTip?>(null)
    /** The first-launch tip showing ([FirstTip]): a dialog over the main menu or a game list; null for none. */
    val firstTip: StateFlow<FirstTip?> = _firstTip.asStateFlow()
    /** The tips shown this launch: Got it closes one until the next launch. */
    private val tipsShown = HashSet<FirstTip>()
    private var tipGuard: Job? = null   // as the Android games question's guard: a button held from before the tip doesn't answer it
    private val _downloadPlayAsk = MutableStateFlow<DownloadPlayAsk?>(null)
    /** "Keep Download Play?" over an empty DS or 3DS console ([DownloadPlayAsk]); null when not showing. */
    val downloadPlayAsk: StateFlow<DownloadPlayAsk?> = _downloadPlayAsk.asStateFlow()
    private var downloadPlayGuard: Job? = null   // as the Android games question's guard: the A that opened the console doesn't answer it

    /**
     * Asks "Keep Download Play?" over a DS or 3DS console holding only its Download Play row, once an answer. Not in
     * Kids Mode (the answer changes a setting), nor over another dialog.
     */
    fun maybeAskDownloadPlay(systems: List<SystemFolder>) {
        if (!host.kidsToolsAllowed() || _downloadPlayAsk.value != null) return
        if (_androidGamesAsk.value != null || _firstTip.value != null || updates.updateConfirm.value != null || _error.value != null) return
        val ask = DownloadPlayAsk.askFor(systems, host::downloadPlayOn, deps.settings.downloadPlayAsked) ?: return
        downloadPlayGuard?.cancel()
        downloadPlayGuard = scope.launch { delay(ANDROID_ASK_GUARD_MILLIS) }
        _downloadPlayAsk.value = ask
    }

    /** The Download Play question's pad: LEFT / RIGHT light Keep or Hide, A answers the lit one, B closes it unanswered. */
    fun onDownloadPlayAskButton(ask: DownloadPlayAsk, button: NxButton) {
        when (button) {
            NxButton.LEFT -> _downloadPlayAsk.value = ask.copy(focus = 0)
            NxButton.RIGHT -> _downloadPlayAsk.value = ask.copy(focus = 1)
            NxButton.A -> answerDownloadPlay(keep = ask.focus == 0)
            NxButton.B -> dismissDownloadPlayAsk()
            else -> Unit
        }
    }

    /** B on the Download Play question: closed with no answer, so the console asks again next time. */
    fun dismissDownloadPlayAsk() { _downloadPlayAsk.value = null }

    /**
     * Keep: never asked again. Hide: that console's Download Play goes off (Settings → Emulation turns it back on), its
     * empty console leaves the menu (its open list goes back), and a notice says so. Ignored in the dialog's first
     * [ANDROID_ASK_GUARD_MILLIS], so the A that opened the console doesn't answer it.
     */
    fun answerDownloadPlay(keep: Boolean) {
        if (downloadPlayGuard?.isActive == true) return
        val ask = _downloadPlayAsk.value ?: return
        _downloadPlayAsk.value = null
        deps.settings.downloadPlayAsked = deps.settings.downloadPlayAsked + ask.tag
        if (keep) return
        deps.settings.downloadPlayOff = deps.settings.downloadPlayOff + ask.tag
        // Leave the list before the refresh, which can wait on a scan: until it lands, A there would still start the row.
        val list = _screen.value as? Screen.Games
        if (list != null && (list.source as? ListSource.Console)?.systems?.singleOrNull()?.tag == ask.tag) host.back()
        scope.launch {
            host.downloadPlayChanged()
            host.showNotice(ask.hidden)
        }
    }

    /**
     * Shows the first-launch tip the screen calls for, if it is due ([FirstTip]): the main menu's on a main menu tab, then a
     * game list's on a game list or the Games tab. Each once a launch, until its Don't show again; never over another
     * dialog, a context menu, a prompt or a panel, nor while first setup or Kids Mode has the screen.
     */
    fun maybeShowTip() {
        if (_firstTip.value != null || host.firstSetup() || host.loaderActive() || host.kidsLocked()) return
        if (_androidGamesAsk.value != null || updates.updateConfirm.value != null || _downloadPlayAsk.value != null || updates.updatePopupShows() || _error.value != null) return
        if (host.netplayOpen()) return
        val s = _screen.value
        val free = s.contextMenu == null && when (s) {
            is Screen.Systems -> s.isMainMenu && s.search == null && s.layoutMenu == null
            is Screen.Games -> s.search == null && s.layoutMenu == null && !_panelOpen.value
            else -> false
        }
        if (!free) return
        fun due(t: FirstTip) = t !in tipsShown && !when (t) {
            FirstTip.MAIN_MENU -> deps.settings.mainMenuTipHidden
            FirstTip.GAME_LIST -> deps.settings.gameListTipHidden
        }
        val tip = when {
            s.isMainMenu && due(FirstTip.MAIN_MENU) -> FirstTip.MAIN_MENU
            s is Screen.Games && due(FirstTip.GAME_LIST) -> FirstTip.GAME_LIST
            else -> return
        }
        tipsShown += tip
        tipGuard?.cancel()
        tipGuard = scope.launch { delay(ANDROID_ASK_GUARD_MILLIS) }
        _firstTip.value = tip
    }

    /** The tip's answer: Got it closes it until the next launch; [hide] (Don't show again) never shows it again. */
    fun answerTip(hide: Boolean) {
        if (tipGuard?.isActive == true) return
        val tip = _firstTip.value ?: return
        if (hide) when (tip) {
            FirstTip.MAIN_MENU -> deps.settings.mainMenuTipHidden = true
            FirstTip.GAME_LIST -> deps.settings.gameListTipHidden = true
        }
        _firstTip.value = null
        maybeShowTip()   // the Games tab: its own tip next
    }
}
