package com.nxredux.mobile.ui.ingame

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.achievements.RaSortOrder
import com.nxredux.mobile.achievements.sortedBy
import com.nxredux.mobile.cheats.CheatEntry
import com.nxredux.mobile.cheats.DolphinPatches
import com.nxredux.mobile.cheats.Ps2PatchSet
import com.nxredux.mobile.settings.stepFrom
import com.nxredux.mobile.ui.ingame.InGameMenuModel.Companion.NO_LOCKED
import com.nxredux.mobile.ui.ingame.InGameMenuModel.Companion.PLAYERS_FOOTER
import com.nxredux.mobile.ui.pad.NxButton

/**
 * The game panel beside the in-game menu's root ([InGameMenuModel] owns it): the cheats, patches, achievements and
 * players its tabs list, which tabs show, and the controller's focus in it ([pressPanel]).
 */
internal class InGameMenuPanel(private val menu: MenuCore, private val gameTitle: String) {

    private var state: MenuState
        get() = menu.state
        set(value) { menu.state = value }

    /** From [setPlayers]; the panel shows its Players tab as [GamePanelModel.playersShown] says. */
    private var playerSlots: List<PlayerSlotRow> = emptyList()
    private var playerPads: List<PlayerPadRow> = emptyList()

    /** From [setPanelHeader]; until then the panel's header is the game's title alone. */
    private var panelHeader: GamePanelHeader? = null

    /** True for a core that takes cheats (the host sets it as the menu opens): the panel's Cheats tab. */
    var cheatsAvailable: Boolean = false
        set(value) { field = value; fixPanel() }

    /** True for a PS2, GameCube or Wii game (the host sets it as the menu opens): the panel's Patches tab. */
    var patchesAvailable: Boolean = false
        set(value) { field = value; fixPanel() }

    /**
     * True for a GameCube or Wii game (the host sets it with [patchesAvailable]): its 60 FPS and widescreen codes
     * move from the Cheats tab to the Patches tab.
     */
    var dolphinPatchCodes: Boolean = false
        set(value) { field = value; fixPanel() }

    /** When a GameCube / Wii game's widescreen switches show (the host's, set with [dolphinPatchCodes] and after each switch). */
    var launchNotes: DolphinPatches.LaunchNotes? = null
        set(value) { field = value; fixPanel() }

    /** The game's patch switches ([setPatches]): the panel's Patches tab. */
    private var patches: Ps2PatchSet = Ps2PatchSet.EMPTY

    /** The game's cheats ([setCheats]): the panel's Cheats tab. */
    private var cheats: List<CheatEntry> = emptyList()
    private var cheatsFolder = ""     // "Cheats/<TAG>", for the empty tab's text
    private var cheatsExpected = ""   // the first file name looked for; blank until the host has resolved

    /** Null while the game is not recognised; the panel's Achievements tab shows only with a set once [achievementsAvailable]. */
    private var achievements: List<RaAchievement>? = null
    private var achievementsAvailable = false
    private var achievementSummary: Pair<Int, Int>? = null
    private var achievementOrder = RaSortOrder.DEFAULT
    private var muted: Set<Int> = emptySet()
    private var badges: Map<String, String> = emptyMap()

    /** Y on the Achievements tab: hide unlocked (and pending) achievements. */
    var achievementsLockedOnly = false
        private set

    /** The host's patch switches (a dual-screen toggle and the core's list arriving included). Refreshes the panel. */
    fun setPatches(set: Ps2PatchSet) {
        patches = set
        fixPanel()
    }

    /**
     * The cheats resolved for this game (the host's set, a toggle from the dual-screen panel included), the folder they
     * were looked for in and the first file name tried (both only for the empty Cheats tab's text). Refreshes the panel.
     */
    fun setCheats(entries: List<CheatEntry>, folder: String, expected: String) {
        cheats = entries
        cheatsFolder = folder
        cheatsExpected = expected
        fixPanel()
    }

    /**
     * This game's achievements ([list] null: the game is not recognised), the (unlocked, total) [summary] for the
     * panel's header, the sort [order], the [muted] ids and the [badges] listing (file name -> image model). Makes the
     * panel's Achievements tab visible (with a set); details open on one the new set still shows stay open.
     */
    fun setAchievements(list: List<RaAchievement>?, summary: Pair<Int, Int>?, order: RaSortOrder, muted: Set<Int>, badges: Map<String, String>) {
        achievements = list
        achievementSummary = summary
        achievementOrder = order
        this.muted = muted
        this.badges = badges
        achievementsAvailable = true
        fixPanel()
    }

    /** Shows or hides the panel's Achievements tab (hidden when RetroAchievements is off or signed out). */
    fun setAchievementsAvailable(available: Boolean) {
        achievementsAvailable = available
        fixPanel()
    }

    fun isMuted(id: Int): Boolean = id in muted

    /**
     * The host's player slots and connected pads. Called when the menu opens and after every [MenuEffect.SetPlayer] the
     * host applied; refreshes the panel.
     */
    fun setPlayers(slots: List<PlayerSlotRow>, pads: List<PlayerPadRow>) {
        playerSlots = slots
        playerPads = pads
        menu.refreshRoot()
    }

    private fun changePlayer(slot: Int, delta: Int): MenuEffect =
        MenuEffect.SetPlayer(slot, GamePanelModel.cyclePlayer(slot, delta, playerSlots, playerPads))

    /** The panel's header: the game, its art and times ([GamePanelHeader]), the clock and battery. Shown at the next draw. */
    fun setPanelHeader(header: GamePanelHeader) {
        panelHeader = header
        fixPanel()
    }

    private data class PanelCacheKey(val version: Int, val tab: GamePanelTab, val focus: PanelFocus?, val detail: Int?)

    /**
     * What the root's game panel draws: the header (the achievement count from [setAchievements] while there is a set),
     * the tabs that apply (the Menu tab has no tiles: the menu's words stand there), the achievements as the tab lists them
     * ([visibleAchievements]) with the one open in full and the muted ones, the cheats, the player slots with how a new
     * controller joins ([PLAYERS_FOOTER]), and the controller's [MenuState.panelFocus].
     */
    fun panelState(): GamePanelState {
        // Every panel data mutation bumps [MenuState.panelVersion] via [fixPanel].
        val key = PanelCacheKey(state.panelVersion, state.panelTab, state.panelFocus, state.achievementDetail)
        panelCache?.takeIf { it.first == key }?.let { return it.second }
        return buildPanelState().also { panelCache = key to it }
    }

    private var panelCache: Pair<PanelCacheKey, GamePanelState>? = null

    private fun buildPanelState(): GamePanelState {
        val tabs = panelTabs()
        val ra = achievementSummary.takeIf { GamePanelTab.ACHIEVEMENTS in tabs }
        val header = panelHeader ?: GamePanelHeader(gameTitle, null, menu.frontendTag, 0L, null, "", null)
        return GamePanelState(
            header.copy(ra = ra), tabs, GamePanelModel.resolveTab(state.panelTab, tabs),
            // No tiles: the skin's touch strip holds the shortcuts, Reset is a root row and the Disc row swaps discs (the
            // second-screen panel keeps its own, [GamePanelModel.shortcuts]).
            emptyList(), visibleAchievements(),
            badges, playerSlots, playerPads, panelCheats(),
            GamePanelModel.noCheatsText(cheatsFolder, cheatsExpected),
            patches = panelPatches(), patchesText = GamePanelModel.patchesText(patches, patchCodeEntries(), dolphinPatchCodes).orEmpty(), patchesReset = patches.needsReset(),
            focus = state.panelFocus,
            achievementDetail = state.achievementDetail?.let(::achievementWithId), mutedAchievements = muted, achievementsEmptyText = NO_LOCKED,
            playersNote = PLAYERS_FOOTER,
        )
    }

    /**
     * A tap on the panel (or A on its focused item): an achievement's details in place of the tab's list, a player slot
     * set to a pad, a cheat or patch switched, a tab shown, or the Reset dialog pushed (from the Patches tab).
     */
    fun panelEvent(event: GamePanelEvent): MenuEffect? {
        // A tap moves the controller's focus (while it is in the panel) to the item tapped; A's own item is already there.
        if (state.panelFocus != null) panelItemIndex(event)?.let { state = state.copy(panelFocus = PanelFocus.Item(it)) }
        return panelEffect(event)
    }

    private fun panelEffect(event: GamePanelEvent): MenuEffect? = when (event) {
        // The second-screen panel's own: this menu's panel has no Shortcuts or Settings tiles.
        GamePanelEvent.SwapDisc, GamePanelEvent.ShowGame,
        is GamePanelEvent.Touch, is GamePanelEvent.SelectSlot, is GamePanelEvent.SetVolume, is GamePanelEvent.SetQuick,
        GamePanelEvent.OpenOptions, GamePanelEvent.OpenShaders,
        is GamePanelEvent.SetFastForward, is GamePanelEvent.SetRewind, is GamePanelEvent.SetMicButton -> null
        is GamePanelEvent.SelectTab -> {
            // A tap leaves a touch player's focus nowhere: off the Menu tab that reads as the tab row ([pressPanel]). The
            // tab row also shows over the Options page beside the root ([menuTabsShown]): a tab there goes back to the root.
            if (event.tab in panelTabs()) {
                if (state.stack.size > 1 && state.stack.first().kind == PageKind.Root) menu.popTo(PageKind.Root)
                state = state.copy(panelTab = event.tab, panelFocus = state.panelFocus?.let { PanelFocus.Tabs }, achievementDetail = null)
            }
            null
        }
        // Only a row the tab lists now: a stale tap (the filter or the set changed under it) does nothing.
        is GamePanelEvent.OpenAchievement -> {
            if (offMenuTab() && panelTab() == GamePanelTab.ACHIEVEMENTS && visibleAchievements().any { it.id == event.id }) {
                state = state.copy(achievementDetail = event.id, detailScrollSeq = 0)   // read from its top
            }
            null
        }
        GamePanelEvent.CloseAchievement -> { state = state.copy(achievementDetail = null); null }
        is GamePanelEvent.SetPlayer -> MenuEffect.SetPlayer(event.slot, event.key)
        is GamePanelEvent.SetCheat -> setCheat(event.index, event.on)
        is GamePanelEvent.SetPatch -> setPatch(event.index, event.on)
        GamePanelEvent.Reset -> { if (!menu.sessionLocked) menu.askReset(); null }
    }

    /** The menu's tab row is up and live: the root on top with the panel ([InGameMenuModel.panelBeside]); see [menuTabsShown]. */
    fun tabsShown(): Boolean = menu.panelBeside && state.stack.size == 1 && state.page.kind == PageKind.Root

    /** Another tab than Menu is shown: it takes the whole width, the words hidden. */
    fun offMenuTab(): Boolean = tabsShown() && panelTab() != GamePanelTab.SHORTCUTS

    /**
     * Achievements with a set; Cheats for a core that takes them (none for the game: the tab says how to add some); Players
     * as [GamePanelModel.playersShown] says. Never Cheats or Players in netplay (the root has no Options or Players row there).
     */
    private fun panelTabs(): List<GamePanelTab> = GamePanelModel.tabs(
        raAvailable = achievementsAvailable && !achievements.isNullOrEmpty(),
        players = !menu.sessionLocked && !menu.downloadPlayClient && GamePanelModel.playersShown(playerSlots, playerPads),
        cheats = cheatsAvailable && !menu.sessionLocked && !menu.downloadPlayClient,
        patches = patchesAvailable && !menu.sessionLocked,
    )

    private fun panelCheats(): List<CheatRow> = GamePanelModel.cheatTabRows(cheats, dolphinPatchCodes)

    /** The Cheats tab's rows' places in the cheat list: a toggle names the cheat, not the row. */
    private fun cheatSetIndices(): List<Int> = GamePanelModel.cheatSetIndices(cheats, dolphinPatchCodes)

    private fun patchCodeEntries(): List<CheatEntry> = GamePanelModel.patchCodes(cheats, dolphinPatchCodes).map { it.value }

    private fun panelPatches(): List<PatchRow> = GamePanelModel.patchTabRows(patches, cheats, dolphinPatchCodes, launchNotes)

    /** The Patches tab's items: its rows, then the Reset game button while a row waits for a reset. */
    private fun patchItemCount(): Int = panelPatches().size + if (patches.needsReset()) 1 else 0

    private fun panelTab(): GamePanelTab = GamePanelModel.resolveTab(state.panelTab, panelTabs())

    private fun panelItemCount(tab: GamePanelTab): Int = when (tab) {
        GamePanelTab.SHORTCUTS -> 0   // the Menu tab: its words, no items
        GamePanelTab.SETTINGS -> 0    // the second-screen panel's only
        GamePanelTab.ACHIEVEMENTS -> visibleAchievements().size
        GamePanelTab.CHEATS -> panelCheats().size
        GamePanelTab.PATCHES -> patchItemCount()
        GamePanelTab.PLAYERS -> playerSlots.size
    }

    /**
     * Input while the focus is in the panel, or on another tab than Menu: L1/R1 tabs; on the tab row LEFT/RIGHT step the
     * tabs too and DOWN goes into the tab (the Menu tab: its words; another: its first item); in a tab's list UP/DOWN step
     * an item, UP from the first to the tab row, LEFT one back; B back to the Menu tab's words; A the item (an
     * achievement: its details, [pressAchievements]; a Players row: A starts changing its pad, [PanelFocus.Item.editing],
     * then LEFT / RIGHT step it and A or B stop, as an option row). Off the Menu tab no focus reads as the tab row.
     */
    fun pressPanel(button: NxButton): MenuEffect? {
        val tab = panelTab()
        val onMenu = tab == GamePanelTab.SHORTCUTS
        val count = panelItemCount(tab)
        val at = (state.panelFocus as? PanelFocus.Item)?.index
        if (tab == GamePanelTab.ACHIEVEMENTS) pressAchievements(button, at)?.let { return it.effect }
        val player = at?.takeIf { tab == GamePanelTab.PLAYERS && it < playerSlots.size }
        if (player != null && (state.panelFocus as? PanelFocus.Item)?.editing == true) when (button) {
            NxButton.LEFT -> return changePlayer(player, -1)
            NxButton.RIGHT -> return changePlayer(player, 1)
            NxButton.A, NxButton.B -> { state = state.copy(panelFocus = PanelFocus.Item(player)); return null }
            NxButton.UP, NxButton.DOWN -> return null   // only A or B end the change
            else -> Unit   // L1 / R1 the tabs, MENU closes
        }
        val focus: PanelFocus? = when (button) {
            NxButton.L1, NxButton.R1 -> { stepTab(if (button == NxButton.L1) -1 else 1); return null }
            NxButton.MENU -> return MenuEffect.Close
            NxButton.A -> when {
                player != null -> PanelFocus.Item(player, editing = true)
                at != null -> return panelItemEvent(tab, at)?.let(::panelEvent)
                onMenu -> null
                else -> state.panelFocus   // another tab's row opens nothing
            }
            NxButton.B -> { if (!onMenu) state = state.copy(panelTab = GamePanelTab.SHORTCUTS); null }
            NxButton.UP -> if (at != null && at > 0) PanelFocus.Item(at - 1) else PanelFocus.Tabs
            NxButton.DOWN -> when {
                at == null -> if (onMenu) null else if (count > 0) PanelFocus.Item(0) else PanelFocus.Tabs
                at + 1 < count -> PanelFocus.Item(at + 1)
                else -> PanelFocus.Item(at)
            }
            NxButton.LEFT -> when {
                at == null -> { stepTab(-1); return null }
                at > 0 -> PanelFocus.Item(at - 1)
                else -> PanelFocus.Item(at)
            }
            NxButton.RIGHT -> when {
                at == null -> { stepTab(1); return null }
                else -> PanelFocus.Item(at)
            }
            else -> state.panelFocus
        }
        state = state.copy(panelFocus = focus)
        return null
    }

    /** A press [pressAchievements] took, with its [effect]. */
    private class Handled(val effect: MenuEffect?)

    /**
     * The Achievements tab's own keys, with item [at] focused (null: none); null for a press it leaves to [pressPanel].
     * While one's details show ([MenuState.achievementDetail]) B closes them on its row, X mutes it, UP / DOWN scroll
     * them ([MenuState.detailScrollSeq]), L1 / R1 close them and step the tab, MENU closes the menu, and nothing else
     * does anything. On the list Y switches Locked only and X mutes the focused row.
     */
    private fun pressAchievements(button: NxButton, at: Int?): Handled? {
        val open = state.achievementDetail
        if (open != null) return when (button) {
            NxButton.B -> { state = state.copy(achievementDetail = null); Handled(null) }
            NxButton.X -> Handled(toggleMute(open))
            NxButton.UP, NxButton.DOWN -> {
                state = state.copy(detailScrollSeq = state.detailScrollSeq + 1, detailScrollDir = if (button == NxButton.UP) -1 else 1)
                Handled(null)
            }
            NxButton.L1, NxButton.R1 -> { state = state.copy(achievementDetail = null); stepTab(if (button == NxButton.L1) -1 else 1); Handled(null) }
            NxButton.MENU -> Handled(MenuEffect.Close)
            else -> Handled(null)
        }
        return when (button) {
            NxButton.Y -> { toggleLockedOnly(); Handled(null) }
            NxButton.X -> Handled(at?.let { visibleAchievements().getOrNull(it) }?.let { toggleMute(it.id) })
            else -> null
        }
    }

    /**
     * Y on the Achievements tab: Locked only on or off, a focused row kept on its achievement while it is still listed (else
     * on the row at its place), the tab row once none is left.
     */
    private fun toggleLockedOnly() {
        val before = visibleAchievements()
        val focusedId = (state.panelFocus as? PanelFocus.Item)?.let { before.getOrNull(it.index)?.id }
        achievementsLockedOnly = !achievementsLockedOnly
        val after = visibleAchievements()
        val f = state.panelFocus
        if (f is PanelFocus.Item) {
            val same = after.indexOfFirst { it.id == focusedId }
            val focus = when {
                after.isEmpty() -> PanelFocus.Tabs
                same >= 0 -> PanelFocus.Item(same)
                else -> PanelFocus.Item(f.index.coerceAtMost(after.size - 1))
            }
            state = state.copy(panelFocus = focus)
        }
        fixPanel()
    }

    /**
     * L1/R1 (and LEFT/RIGHT on the tab row): the previous/next shown tab, wrapping. Focus on an item lands on the new tab's
     * first (its tab row if empty; on the Menu tab its words); otherwise on the tab row.
     */
    fun stepTab(delta: Int) {
        val tabs = panelTabs()
        if (tabs.size < 2) return
        val next = tabs.stepFrom(panelTab(), delta)
        val focus = when {
            state.panelFocus !is PanelFocus.Item -> PanelFocus.Tabs
            next == GamePanelTab.SHORTCUTS -> null   // the Menu tab's words
            panelItemCount(next) > 0 -> PanelFocus.Item(0)
            else -> PanelFocus.Tabs
        }
        state = state.copy(panelTab = next, panelFocus = focus, achievementDetail = null)
    }

    /** The shown tab's item that asks for [event] ([panelItemEvent] backwards); null for a tab, the Game pill, or none. */
    private fun panelItemIndex(event: GamePanelEvent): Int? = when (panelTab()) {
        GamePanelTab.SHORTCUTS, GamePanelTab.SETTINGS -> null   // no items
        GamePanelTab.ACHIEVEMENTS -> (event as? GamePanelEvent.OpenAchievement)?.let { e -> visibleAchievements().indexOfFirst { it.id == e.id } }
        GamePanelTab.CHEATS -> (event as? GamePanelEvent.SetCheat)?.let { cheatSetIndices().indexOf(it.index) }
        GamePanelTab.PATCHES -> when (event) {
            is GamePanelEvent.SetPatch -> event.index
            is GamePanelEvent.SetCheat -> GamePanelModel.patchCodes(cheats, dolphinPatchCodes).indexOfFirst { it.index == event.index }
                .takeIf { it >= 0 }?.let { (patches.groups?.size ?: 0) + it }
            GamePanelEvent.Reset -> panelPatches().size
            else -> null
        }
        GamePanelTab.PLAYERS -> (event as? GamePanelEvent.SetPlayer)?.slot
    }?.takeIf { it >= 0 }

    /** What A on item [index] of [tab] asks for, as a tap there would ([GamePanel]); null for a disabled shortcut. */
    private fun panelItemEvent(tab: GamePanelTab, index: Int): GamePanelEvent? = when (tab) {
        GamePanelTab.SHORTCUTS, GamePanelTab.SETTINGS -> null
        GamePanelTab.ACHIEVEMENTS -> visibleAchievements().getOrNull(index)?.let { GamePanelEvent.OpenAchievement(it.id) }
        GamePanelTab.CHEATS -> GamePanelModel.cheatEvent(index, panelCheats())
        GamePanelTab.PATCHES -> panelPatches().let { rows ->
            if (index == rows.size && patches.needsReset()) GamePanelEvent.Reset else GamePanelModel.patchEvent(index, rows)
        }
        GamePanelTab.PLAYERS -> null   // A starts a change instead ([pressPanel])
    }

    /**
     * After the panel's data changed: [MenuState.panelVersion] moves on, a tab no longer shown goes back to Shortcuts, an
     * item focus stays in range, and an achievement's details close once the tab no longer lists it.
     */
    fun fixPanel() {
        val tab = panelTab()
        val focus = when (val f = state.panelFocus) {
            is PanelFocus.Item -> panelItemCount(tab).let { n ->
                // A change under way holds while its row is still there (each step comes back as new slots).
                if (n == 0) PanelFocus.Tabs
                else if (f.editing && tab == GamePanelTab.PLAYERS && f.index < playerSlots.size) f
                else PanelFocus.Item(f.index.coerceAtMost(n - 1))
            }
            else -> f
        }
        val detail = state.achievementDetail?.takeIf { id ->
            offMenuTab() && tab == GamePanelTab.ACHIEVEMENTS && visibleAchievements().any { it.id == id }
        }
        state = state.copy(panelVersion = state.panelVersion + 1, panelTab = tab, panelFocus = focus, achievementDetail = detail)
    }

    /** The panel's patch switch: row [index] [on] or off now (a group, or past them a patch code, switched as a cheat); null when it already is. */
    private fun setPatch(index: Int, on: Boolean): MenuEffect? {
        val name = when (val target = GamePanelModel.patchTarget(index, patches, cheats, dolphinPatchCodes)) {
            null -> return null
            is GamePanelModel.PatchTarget.Code -> return setCheat(target.index, on)
            is GamePanelModel.PatchTarget.Group -> target.name
        }
        if (patches.isOn(name) == on) return null
        patches = patches.toggle(name, on)
        fixPanel()
        return MenuEffect.SetPatch(name, on)
    }

    /** The panel's cheat switch: cheat [index] [on] or off now (the host applies the enabled set); null when it already is. */
    private fun setCheat(index: Int, on: Boolean): MenuEffect? {
        val entry = cheats.getOrNull(index) ?: return null
        if (entry.enabled == on) return null
        cheats = cheats.mapIndexed { i, e -> if (i == index) e.copy(enabled = on) else e }
        fixPanel()
        return MenuEffect.SetCheat(index, on)
    }

    /** The Achievements tab's rows: the achievements in the chosen order, locked ones only while [achievementsLockedOnly]. */
    private fun visibleAchievements(): List<RaAchievement> {
        val sorted = achievements.orEmpty().sortedBy(achievementOrder)
        return if (achievementsLockedOnly) sorted.filter { it.state == RaAchievementState.LOCKED } else sorted
    }

    private fun achievementWithId(id: Int): RaAchievement? = achievements?.firstOrNull { it.id == id }

    /** Flips the mute locally so the row's Muted mark and the details follow now; the host persists it via the effect. */
    private fun toggleMute(id: Int): MenuEffect {
        muted = if (id in muted) muted - id else muted + id
        fixPanel()
        return MenuEffect.ToggleMute(id)
    }
}
