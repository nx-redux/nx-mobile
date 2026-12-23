package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.update.AppRelease
import com.nxredux.mobile.update.UpdateController
import com.nxredux.mobile.update.UpdateState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The in-app updater's two dialogs (the Update available popup over the main menu, About's confirm), About's update
 * row and this state's turn as the updater's host. [netplayOpen]: the Netplay sheet is up (an install waits).
 * [refreshSystemPage]: Settings → System's rows are built again when it is the open page.
 */
internal class UpdatePromptController(
    private val scope: CoroutineScope,
    private val updater: UpdateController?,
    private val _androidGamesAsk: StateFlow<AndroidGamesAsk?>,
    private val _error: StateFlow<String?>,
    private val _screen: StateFlow<Screen>,
    private val _panelOpen: StateFlow<Boolean>,
    private val netplayOpen: () -> Boolean,
    private val refreshSystemPage: () -> Unit,
) {
    private var updateAskGuard: Job? = null   // as the Android games question's guard, for the update dialog (declared first: [updatePopup] may set it while built)
    private val _updateConfirm = MutableStateFlow<AppRelease?>(null)
    /** About's Update to: the release's notes with Update / Cancel before anything downloads; null when not showing. */
    val updateConfirm: StateFlow<AppRelease?> = _updateConfirm.asStateFlow()
    /**
     * The updater's Update available dialog over the main menu (A Update, B Not now); null when not showing. It waits behind
     * the Android games question, a Problem dialog and a context menu, and shows on the main menu only (not over onboarding).
     */
    val updatePopup: StateFlow<AppRelease?> = updater?.let { u ->
        var shown = false
        combine(u.popup, _androidGamesAsk, _error, _screen, _panelOpen) { release, ask, error, screen, panel -> release?.takeIf { !panel && updatePopupFits(ask, error, screen) } }
            .onEach {
                // Guarded from before it draws: the check lands while the menu is in use, so a press may be on its way.
                if (it != null && !shown) { updateAskGuard?.cancel(); updateAskGuard = scope.launch { delay(ANDROID_ASK_GUARD_MILLIS) } }
                shown = it != null
            }
            .stateIn(scope, SharingStarted.Eagerly, null)
    } ?: MutableStateFlow(null)
    /** About's update row's label ([appUpdateLabel] of the updater's state), set from init; null without an updater. */
    private val _updateLabel = MutableStateFlow<String?>(null)
    internal val updateLabel: StateFlow<String?> = _updateLabel.asStateFlow()   // the two-pane preview of About redraws on it, as on [gpu]

    /** This instance's [UpdateController.hostBusy], kept so [releaseUpdater] lets go of it only while still the updater's. */
    private val updateHost: () -> String? = { updateHostBusy() }

    /** The updater answers to this instance, and About's update row follows its state. From the host's init. */
    fun start() {
        updater?.let { u ->
            u.hostBusy = updateHost
            // About's update row follows the updater (a check, the download's percent, the wait), as the GPU row follows its
            // query; by its label, so a download's many progress reports redraw the page once a percent.
            scope.launch {
                u.state.collect { st ->
                    val label = appUpdateLabel(st)
                    if (label == _updateLabel.value) return@collect
                    _updateLabel.value = label
                    refreshSystemPage()
                }
            }
        }
    }

    /** The main menu showed: this instance becomes the updater's host again (another may have taken it, or let it go), then tells it. */
    fun updaterOnMainMenu() {
        val u = updater ?: return
        u.hostBusy = updateHost
        u.onMainMenu()
    }

    /**
     * The update dialog may show over [screen]: the main menu with no context menu, the Android games question or a Problem
     * over it (nor, on the Games tab, a panel: [updatePopup] waits on [_panelOpen] too).
     */
    private fun updatePopupFits(ask: AndroidGamesAsk?, error: String?, screen: Screen): Boolean =
        ask == null && error == null && screen.isMainMenu && screen.contextMenu == null

    /** The update dialog is drawn and still fits what shows now (so a press is its answer). */
    fun updatePopupShows(): Boolean =
        updatePopup.value != null && updatePopupFits(_androidGamesAsk.value, _error.value, _screen.value)

    /** An update dialog's pad: A answers yes, B no (its long notes scroll as any dialog's text, [DialogFocus]). */
    fun onUpdateDialogButton(button: NxButton, answer: (Boolean) -> Unit) {
        when (button) {
            NxButton.A -> answer(true)
            NxButton.B -> answer(false)
            else -> Unit
        }
    }

    /**
     * Update ([yes]) or Not now to the update dialog: Update downloads the release (its progress on About's row and in the
     * notification), Not now silences that version. Ignored in the dialog's first [ANDROID_ASK_GUARD_MILLIS], as the Android
     * games question is.
     */
    fun answerUpdate(yes: Boolean) {
        val u = updater ?: return
        if (!updatePopupShows() || updateAskGuard?.isActive == true) return
        if (yes) u.update() else u.notNow()
    }

    /** About's confirm: Update downloads (the controller ignores it if the release is no longer on offer); Cancel just closes it. */
    fun answerUpdateConfirm(yes: Boolean) {
        if (_updateConfirm.value == null || updateAskGuard?.isActive == true) return
        _updateConfirm.value = null
        if (yes) updater?.update()
    }

    /** Opens About's confirm for [release], guarded as the popup is: the A that opened it can't also answer it. */
    private fun confirmUpdate(release: AppRelease) {
        _updateConfirm.value = release
        updateAskGuard?.cancel()
        updateAskGuard = scope.launch { delay(ANDROID_ASK_GUARD_MILLIS) }
    }

    /**
     * The host is going away (its activity destroyed): the process-wide updater stops asking it, unless a newer instance
     * took over. With no host, an install waits as off the main menu ("Ready to install") until a menu shows again.
     */
    fun releaseUpdater() {
        val u = updater ?: return
        if (u.hostBusy === updateHost) u.hostBusy = { "" }
    }

    /**
     * What the host holds an install for: the Netplay sheet; "" off the main menu (a game list may be about to launch); null
     * when free, the Games tab included (it is the menu, as Home is, where A launches too).
     */
    private fun updateHostBusy(): String? = when {
        netplayOpen() -> "Close Netplay to install"
        !_screen.value.isMainMenu -> ""
        else -> null
    }

    /** A on About's update row: Check for updates (also after a failed check), Update to after one found a release, Ready to install installs; nothing while busy. */
    fun appUpdateRowA(u: UpdateController) {
        when (val s = u.state.value) {
            UpdateState.Idle, is UpdateState.UpToDate -> u.checkNow()
            is UpdateState.Failed -> if (s.release == null) u.checkNow() else confirmUpdate(s.release)
            is UpdateState.Available -> confirmUpdate(s.release)
            is UpdateState.Waiting -> u.installNow()
            else -> Unit
        }
    }
}
