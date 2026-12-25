package com.nxredux.mobile.ui.ingame

import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.ui.ingame.InGameMenuModel.Companion.DISC_INFO
import com.nxredux.mobile.ui.ingame.InGameMenuModel.Companion.DISC_KEY
import com.nxredux.mobile.ui.ingame.InGameMenuModel.Companion.DISC_LABEL
import com.nxredux.mobile.ui.ingame.InGameMenuModel.Companion.USE_TOP_SCREEN_LABEL

/**
 * What the game's session lets the in-game menu's root offer ([InGameMenuModel] owns it): netplay, a DS game's local
 * wireless, Download Play, Kids Mode, save states and the discs, the root page they give, and the Quit and Reset dialogs.
 */
internal class InGameMenuSession(private val menu: MenuCore, private val gameTitle: String) {

    private var state: MenuState
        get() = menu.state
        set(value) { menu.state = value }

    /** The core's disc count and current disc (0-based), from [setDiscs]; the Disc row shows when [discCount] > 1. */
    private var discCount = 0
    private var discIndex = 0
    /** From [InGameMenuModel.setSecondScreen]: an app holds the second display, so Use top screen shows on the root. */
    var screenTaken = false
    /** The Reset dialog up was opened with the menu for it ([openResetDialog]): Cancel and B resume the game. */
    var resetClosesOnCancel = false

    /** Where the pad was in the game panel when its Reset game row asked: leaving the dialog goes back there. */
    private var resetFrom: PanelFocus? = null

    /**
     * Settings → Emulation → Save on quit: off, leaving writes no hidden save state, so the root's Quit is the plain
     * [MenuAction.QUIT_ONLY] with no Save & Quit to ask about. Set before the menu shows, then
     * [InGameMenuModel.refresh].
     */
    var saveOnQuit: Boolean = true

    /**
     * The core can save states ([com.nxredux.mobile.runner.CoreDescriptor.saveStates]): without, the root has no Save /
     * Load and its Quit is the plain [MenuAction.QUIT_ONLY], as no resume point is written. Set before the menu shows, then
     * [InGameMenuModel.refresh].
     */
    var saveStates: Boolean = true

    /**
     * netplay: a Wi-Fi netplay session is running, so the root page is only "Leave netplay?" (Continue / Leave): states,
     * options, cheats and the rest would desync the other device. Set before the menu shows, then
     * [InGameMenuModel.refresh].
     */
    var netplay: Boolean = false

    /**
     * netplay: the session is over and the game plays on alone: the root is the plain Continue / Quit (still no states,
     * options, cheats or discs). Quit leaves without an auto state (a netplay launch has no save states), so it is the
     * plain [MenuAction.QUIT_ONLY], with no Save & Quit.
     */
    var netplayEnded: Boolean = false

    /** Quitting writes a resume point: Save on quit is on and the core has save states. */
    val quitSaves: Boolean get() = saveOnQuit && saveStates

    /**
     * netplay: the session is a link one (GB/GBC/GBA, each player on their own save): Leave ends the link and the game
     * plays on as a local one, which the root's footer says. Set with [netplay], then [InGameMenuModel.refresh].
     */
    var netplayLink: Boolean = false

    /**
     * netplay: an ended Cable Link session ([netplayEnded] too): the game has stopped and its save is committed, so the
     * root is Quit alone and nothing closes the menu.
     */
    var netplayQuitOnly: Boolean = false

    /**
     * A DS game's local wireless is on: the root is Continue / Disconnect / Quit, and what would break the link (speed,
     * reset, options, cheats, players) is hidden as in [netplay]. Set through [setDsWireless].
     */
    var dsWireless: Boolean = false
        private set

    /** Netplay's session-breaking things are hidden for a live session and for DS wireless alike. */
    val sessionLocked: Boolean get() = netplay || dsWireless

    /**
     * The DS wireless went on or off. A sheet session ([netplay]) keeps its own root. Going on returns an open page to the
     * root, whose Options and Reset are gone; going off brings the full root back.
     */
    fun setDsWireless(on: Boolean) {
        if (on == dsWireless || netplay) return
        dsWireless = on
        if (on) { resetClosesOnCancel = false; menu.popTo(PageKind.Root) }
        menu.refreshRoot()
    }

    /**
     * A Download Play client is showing (until the game it receives starts): the root is Continue / Quit. The client has
     * no settings of its own, a reset only restarts it, and cheats mean nothing to it.
     */
    var downloadPlayClient = false
        private set

    fun setDownloadPlayClient(on: Boolean) {
        if (on == downloadPlayClient) return
        downloadPlayClient = on
        if (on) menu.popTo(PageKind.Root)
        menu.refreshRoot()
    }

    /** A Download Play row's session: no Reset, which would boot its client again under the game it received. */
    private var downloadPlayRow = false

    fun setDownloadPlayRow(on: Boolean) {
        if (on == downloadPlayRow) return
        downloadPlayRow = on
        menu.refreshRoot()
    }

    /** From [setKidsLocked]: Kids Mode is on without Parent mode, so the root has no Options (a kid changes no settings). */
    var kidsLocked = false
        private set

    /** Kids Mode on without Parent mode ([kidsLocked]) or not: going on returns an open Options page (and what is under it) to the root. */
    fun setKidsLocked(on: Boolean) {
        if (on == kidsLocked) return
        kidsLocked = on
        if (on && state.stack.any { it.kind == PageKind.Options }) menu.popTo(PageKind.Root)
        menu.refreshRoot()
    }

    /**
     * Seconds until a menu left open in a DS room leaves it by itself, shown on the Disconnect row; null when nothing
     * counts down.
     */
    var idleSeconds: Int? = null
        private set

    fun setIdleSeconds(seconds: Int?) {
        if (seconds == idleSeconds) return
        idleSeconds = seconds
        // The Disconnect row's label carries the count, and a refreshed root finds its selected row by label.
        val selected = state.stack.firstOrNull { it.kind == PageKind.Root }?.selected
        menu.refreshRoot()
        if (selected != null) state = state.copy(stack = state.stack.map { if (it.kind == PageKind.Root) it.copy(selected = selected) else it })
    }

    /**
     * netplay: the session ended. [local] (a link session, [com.nxredux.mobile.netplay.NetplaySession.endsAsLocalGame]):
     * the game is a normal local one from now on, so the full root and the panel beside it; otherwise the plain
     * Continue / Quit ([netplayEnded]), or Quit alone with [quitOnly] ([netplayQuitOnly]). The host sets
     * [InGameMenuModel.cheatsAvailable] first.
     */
    fun endNetplay(local: Boolean, quitOnly: Boolean) {
        if (!netplay) return
        if (local) { netplay = false; netplayEnded = false } else { netplayEnded = true; netplayQuitOnly = quitOnly }
        menu.refreshRoot()
    }

    /**
     * The disc state the core reports (disk-control interface): with more than one disc the root page shows "Disc N/M"
     * under Continue. Called by the host after the menu opens; keeps the selected root row.
     */
    fun setDiscs(current: Int, count: Int) {
        discCount = count.coerceAtLeast(0)
        discIndex = current.coerceIn(0, (discCount - 1).coerceAtLeast(0))
        menu.refreshRoot()
    }

    fun changeDisc(delta: Int): MenuEffect? = if (discCount < 2) null else setDisc((discIndex + delta).mod(discCount))

    /** Disc [index] (0-based) put in the drive; null past the last one. */
    fun setDisc(index: Int): MenuEffect? {
        if (index >= discCount) return null
        discIndex = index
        menu.refreshRoot()
        return MenuEffect.ChangeDisc(index)
    }

    /**
     * A Reset binding or the second-screen panel's Reset tile: the menu shows the Reset dialog, as its own panel's Reset
     * tile does. [closesOnCancel]: the menu opened for it, so Cancel and B close the menu and the game plays on (the
     * player never asked for the menu); otherwise they come back to the root. Nothing in netplay (reset would desync the
     * players) or while the dialog is already up.
     */
    fun openResetDialog(closesOnCancel: Boolean) {
        if (sessionLocked || state.page.kind == PageKind.ResetGame) return
        menu.popTo(PageKind.Root)
        askReset()
        resetClosesOnCancel = closesOnCancel
    }

    /** The Reset dialog over the page shown (the root's Reset row, the panel's Reset game button): Cancel and B come back to the row that asked. */
    fun askReset() {
        resetFrom = state.panelFocus
        menu.push(resetPage())
        resetClosesOnCancel = false
    }

    /** Leaving the Reset dialog without a reset: the menu closes if it opened for the dialog, else back to the row that asked. */
    fun cancelReset(): MenuEffect? {
        val close = resetClosesOnCancel
        resetClosesOnCancel = false
        menu.popTo(PageKind.Root)
        if (close) return MenuEffect.Close
        state = state.copy(panelFocus = resetFrom)
        menu.fixPanel()   // the panel may have changed under the dialog
        return null
    }

    fun rootPage() = if (netplay && netplayEnded && netplayQuitOnly) MenuPage(
        PageKind.Root, gameTitle, listOf(MenuRow.Action("Quit", MenuAction.QUIT_ONLY)), footer = NetplayText.CABLE_LINK_ENDED,
    ) else if (netplay && netplayEnded) MenuPage(
        PageKind.Root, gameTitle,
        // No save states after netplay, so no resume point to choose about: Quit quits.
        listOf(MenuRow.Action("Continue", MenuAction.CONTINUE), MenuRow.Action("Quit", MenuAction.QUIT_ONLY)),
    ) else if (netplay && netplayLink) MenuPage(
        // A link session, each player on their own game and save: the root a DS game's own wireless gets ([dsWireless]).
        // Disconnect ends the link here; a DS room's idle count shows on it.
        PageKind.Root, gameTitle,
        listOf(
            MenuRow.Action(NetplayText.CONTINUE, MenuAction.CONTINUE),
            MenuRow.Action(idleSeconds?.let { NetplayText.dsDisconnectIn(it) } ?: NetplayText.DS_DISCONNECT, MenuAction.LEAVE_NETPLAY),
            // No resume point from a linked game: resumed alone, it would be in the middle of the link.
            MenuRow.Action("Quit", MenuAction.QUIT_ONLY),
        ),
        footer = NetplayText.LINK_DISCONNECT_TEXT,
    ) else if (netplay) MenuPage(
        PageKind.Root, NetplayText.LEAVE_TITLE,
        listOf(MenuRow.Action(NetplayText.CONTINUE, MenuAction.CONTINUE), MenuRow.Action(NetplayText.LEAVE, MenuAction.LEAVE_NETPLAY)),
        footer = NetplayText.LEAVE_TEXT,
    ) else if (downloadPlayClient) MenuPage(
        PageKind.Root, gameTitle,
        listOf(MenuRow.Action("Continue", MenuAction.CONTINUE), MenuRow.Action("Quit", MenuAction.QUIT_ONLY)),
    ) else if (dsWireless) MenuPage(
        PageKind.Root, gameTitle,
        listOf(
            MenuRow.Action(NetplayText.CONTINUE, MenuAction.CONTINUE),
            MenuRow.Action(idleSeconds?.let { NetplayText.dsDisconnectIn(it) } ?: NetplayText.DS_DISCONNECT, MenuAction.DISCONNECT_DS),
            // No save states mid-session, so no resume point to choose about: Quit quits.
            MenuRow.Action("Quit", MenuAction.QUIT_ONLY),
        ),
        footer = NetplayText.DS_WIRELESS_TEXT,
    ) else MenuPage(
        PageKind.Root, gameTitle,
        buildList {
            add(MenuRow.Action("Continue", MenuAction.CONTINUE))
            if (discCount > 1) add(MenuRow.Option(DISC_LABEL, DISC_KEY, "${discIndex + 1}/$discCount", choices = (1..discCount).map { "Disc $it" }, index = discIndex, detail = DISC_INFO))
            if (saveStates) {
                add(MenuRow.Slot("Save", SlotAction.SAVE))
                add(MenuRow.Slot("Load", SlotAction.LOAD))
            }
            if (!downloadPlayRow) add(MenuRow.Action("Reset", MenuAction.ASK_RESET))   // asks first ([resetPage])
            if (screenTaken) add(MenuRow.Action(USE_TOP_SCREEN_LABEL, MenuAction.USE_TOP_SCREEN))
            if (!kidsLocked) add(MenuRow.Submenu("Options", PageKind.Options))
            add(MenuRow.Action("Quit", if (quitSaves) MenuAction.QUIT else MenuAction.QUIT_ONLY))
        },
    )

    fun quitPage() = MenuPage(
        PageKind.QuitGame, "Quit Game",
        listOf(
            MenuRow.Action("Save & Quit", MenuAction.SAVE_AND_QUIT),
            MenuRow.Action("Quit", MenuAction.QUIT_ONLY),
        ),
        footer = QUIT_TEXT,
    )

    fun resetPage() = MenuPage(
        PageKind.ResetGame, "Reset game?",
        listOf(MenuRow.Action("Reset", MenuAction.RESET), MenuRow.Action("Cancel", MenuAction.CANCEL)),
        footer = RESET_TEXT,
    )

    private companion object {
        const val RESET_TEXT = "Progress since your last save will be lost."
        const val QUIT_TEXT = "Save & Quit keeps your place for next time. Quit keeps the last resume point."
    }
}
