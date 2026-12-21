package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaSortOrder
import com.nxredux.mobile.cheats.CheatEntry
import com.nxredux.mobile.cheats.DolphinPatches
import com.nxredux.mobile.cheats.Ps2PatchSet
import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.options.OptionGroup
import com.nxredux.mobile.options.CoreOption
import com.nxredux.mobile.options.CoreOptionFilter
import com.nxredux.mobile.options.NdsView
import com.nxredux.mobile.options.ShaderBrowse
import com.nxredux.mobile.options.ShaderOptions
import com.nxredux.mobile.options.TurboOptions
import com.nxredux.mobile.options.TurboValues
import com.nxredux.mobile.runner.ButtonMap
import com.nxredux.mobile.runner.WiiPad
import com.nxredux.mobile.shaders.ShaderParam
import com.nxredux.mobile.shortcuts.ClaimedInput
import com.nxredux.mobile.shortcuts.ShortcutOverrides
import com.nxredux.mobile.shortcuts.ShortcutSet
import com.nxredux.mobile.shortcuts.Shortcuts

/**
 * The in-game pause menu as a page stack: root → Options → each [OptionGroup]'s page (Display → Shaders → Shader
 * Parameters; → Adjust), Core Options → category, and Save Changes (the cheats are the game panel's Cheats tab). Slots
 * are 0-based internally and 1-based in effects.
 *
 * Beside the root list (but for Save / Load, which show their slot, and Options, which previews its page:
 * [MenuState.preview]) sits the game panel ([panelState]): RIGHT enters it on its tab row, L1/R1 switch its tabs, LEFT at
 * its left edge or B comes back; a page push or pop leaves it. On Options RIGHT opens the page, as A (as Save / Load's
 * RIGHT works their card).
 *
 * The host builds a new model each time the menu opens and calls [setFrontend] and [setShaders] right away;
 * [MenuEffect.Close] does not reset the stack.
 */
class InGameMenuModel(private val gameTitle: String, private val slotCount: Int, initialSlot: Int = 0) {

    init {
        require(slotCount > 0) { "slotCount must be positive" }
    }

    /** The model as its parts use it. */
    private val core: MenuCore = object : MenuCore {
        override var state: MenuState
            get() = this@InGameMenuModel.state
            set(value) { this@InGameMenuModel.state = value }
        override val frontendTag: String get() = settings.frontendTag
        override val quitSaves: Boolean get() = this@InGameMenuModel.quitSaves
        override val sessionLocked: Boolean get() = this@InGameMenuModel.sessionLocked
        override val downloadPlayClient: Boolean get() = this@InGameMenuModel.downloadPlayClient
        override val panelBeside: Boolean get() = this@InGameMenuModel.panelBeside
        override val inPanel: Boolean get() = this@InGameMenuModel.inPanel
        override fun push(page: MenuPage) = this@InGameMenuModel.push(page)
        override fun popTo(kind: PageKind) = this@InGameMenuModel.popTo(kind)
        override fun rebuilt(old: MenuPage, new: MenuPage): MenuPage = this@InGameMenuModel.rebuilt(old, new)
        override fun message(title: String, text: String): MenuPage = this@InGameMenuModel.message(title, text)
        override fun refreshRoot() = this@InGameMenuModel.refreshRoot()
        override fun askReset() = this@InGameMenuModel.askReset()
        override fun adjustable(): Boolean = bindings.adjustable()
        override fun fixPanel() = panel.fixPanel()
    }

    private val settings = InGameMenuSettings(core)
    private val bindings = InGameMenuBindings(core)
    private val panel = InGameMenuPanel(core, gameTitle)

    /** The core's disc count and current disc (0-based), from [setDiscs]; the Disc row shows when [discCount] > 1. */
    private var discCount = 0
    private var discIndex = 0
    /** From [setSecondScreen]: an app holds the second display, so Use top screen shows on the root. */
    private var screenTaken = false
    /** The Reset dialog up was opened with the menu for it ([openResetDialog]): Cancel and B resume the game. */
    private var resetClosesOnCancel = false

    /**
     * Settings → Emulation → Save on quit: off, leaving writes no hidden save state, so the root's Quit is the plain
     * [MenuAction.QUIT_ONLY] with no Save & Quit to ask about. Set before the menu shows, then [refresh].
     */
    var saveOnQuit: Boolean = true

    /**
     * The core can save states ([com.nxredux.mobile.runner.CoreDescriptor.saveStates]): without, the root has no Save /
     * Load and its Quit is the plain [MenuAction.QUIT_ONLY], as no resume point is written. Set before the menu shows, then [refresh].
     */
    var saveStates: Boolean = true

    var state: MenuState = MenuState(listOf(rootPage()), initialSlot.coerceIn(0, slotCount - 1))
        private set(value) { field = withPreview(keptEdit(value)).let { if (it.inPanel != inPanel) it.copy(inPanel = inPanel) else it } }

    /** The option row A started changing ([MenuState.editing]), by key. */
    private var editKey: String? = null

    /**
     * [s] still changing only while its highlighted row is the one A started on: a rebuild that drops or hides that row
     * (a core option a change hid) moves the highlight to another, which LEFT / RIGHT must not change.
     */
    private fun keptEdit(s: MenuState): MenuState {
        if (!s.editing) return s
        val row = s.page.rows.getOrNull(s.page.selected) as? MenuRow.Option
        // Still the row A started on, and still segmented (a rebuild can turn it into a picker or one value).
        val kept = row != null && row.key == editKey && row.control == NxSettingControl.SEGMENTED
        return if (kept) s else s.copy(editing = false)
    }

    /** [s] with its [MenuState.preview] for the root's highlighted row (the Options page beside the Options row). */
    private fun withPreview(s: MenuState): MenuState {
        val previews = s.stack.size == 1 && (s.page.rows.getOrNull(s.page.selected) as? MenuRow.Submenu)?.target == PageKind.Options
        val preview = if (previews) settings.optionsPreview() else null
        // The same page object while its inputs hold, so the check is usually an identity one.
        return if (preview == s.preview) s else s.copy(preview = preview)
    }

    private var options: List<CoreOption> = emptyList()
    private var locked: Set<String> = emptySet()

    /**
     * netplay: a Wi-Fi netplay session is running, so the root page is only "Leave netplay?" (Continue / Leave): states,
     * options, cheats and the rest would desync the other device. Set before the menu shows, then [refresh].
     */
    var netplay: Boolean = false

    /**
     * netplay: the session is over and the game plays on alone: the root is the plain Continue / Quit (still no states,
     * options, cheats or discs). Quit leaves without an auto state (a netplay launch has no save states), so it is the
     * plain [MenuAction.QUIT_ONLY], with no Save & Quit.
     */
    var netplayEnded: Boolean = false

    /** Quitting writes a resume point: Save on quit is on and the core has save states. */
    private val quitSaves: Boolean get() = saveOnQuit && saveStates

    /**
     * netplay: the session is a link one (GB/GBC/GBA, each player on their own save): Leave ends the link and the game
     * plays on as a local one, which the root's footer says. Set with [netplay], then [refresh].
     */
    var netplayLink: Boolean = false

    /**
     * netplay: an ended Cable Link session ([netplayEnded] too): the game has stopped and its save is committed, so the
     * root is Quit alone and nothing closes the menu.
     */
    var netplayQuitOnly: Boolean = false

    /** Rebuilds the root page after a host-side flag ([netplay]) changed. */
    fun refresh() = refreshRoot()

    /**
     * A DS game's local wireless is on: the root is Continue / Disconnect / Quit, and what would break the link (speed,
     * reset, options, cheats, players) is hidden as in [netplay]. Set through [setDsWireless].
     */
    var dsWireless: Boolean = false
        private set

    /** Netplay's session-breaking things are hidden for a live session and for DS wireless alike. */
    private val sessionLocked: Boolean get() = netplay || dsWireless

    /**
     * The DS wireless went on or off. A sheet session ([netplay]) keeps its own root. Going on returns an open page to the
     * root, whose Options and Reset are gone; going off brings the full root back.
     */
    fun setDsWireless(on: Boolean) {
        if (on == dsWireless || netplay) return
        dsWireless = on
        if (on) { resetClosesOnCancel = false; popTo(PageKind.Root) }
        refreshRoot()
    }

    /**
     * A Download Play client is showing (until the game it receives starts): the root is Continue / Quit. The client has
     * no settings of its own, a reset only restarts it, and cheats mean nothing to it.
     */
    private var downloadPlayClient = false

    fun setDownloadPlayClient(on: Boolean) {
        if (on == downloadPlayClient) return
        downloadPlayClient = on
        if (on) popTo(PageKind.Root)
        refreshRoot()
    }

    /** A Download Play row's session: no Reset, which would boot its client again under the game it received. */
    private var downloadPlayRow = false

    fun setDownloadPlayRow(on: Boolean) {
        if (on == downloadPlayRow) return
        downloadPlayRow = on
        refreshRoot()
    }

    /** From [setKidsLocked]: Kids Mode is on without Parent mode, so the root has no Options (a kid changes no settings). */
    private var kidsLocked = false

    /** Kids Mode on without Parent mode ([kidsLocked]) or not: going on returns an open Options page (and what is under it) to the root. */
    fun setKidsLocked(on: Boolean) {
        if (on == kidsLocked) return
        kidsLocked = on
        if (on && state.stack.any { it.kind == PageKind.Options }) popTo(PageKind.Root)
        refreshRoot()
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
        refreshRoot()
        if (selected != null) state = state.copy(stack = state.stack.map { if (it.kind == PageKind.Root) it.copy(selected = selected) else it })
    }

    /**
     * netplay: the session ended. [local] (a link session, [com.nxredux.mobile.netplay.NetplaySession.endsAsLocalGame]):
     * the game is a normal local one from now on, so the full root and the panel beside it; otherwise the plain
     * Continue / Quit ([netplayEnded]), or Quit alone with [quitOnly] ([netplayQuitOnly]). The host sets [cheatsAvailable] first.
     */
    fun endNetplay(local: Boolean, quitOnly: Boolean = false) {
        if (!netplay) return
        if (local) { netplay = false; netplayEnded = false } else { netplayEnded = true; netplayQuitOnly = quitOnly }
        refreshRoot()
    }

    /**
     * The Save / Load slot shown, 0-based: what the constructor's initialSlot is for a menu that was open before the
     * game had save states (a netplay link session that became a local game).
     */
    fun showSlot(index: Int) {
        state = state.copy(slotIndex = index.coerceIn(0, slotCount - 1))
    }

    /**
     * The menu is drawn as two panes ([com.nxredux.mobile.ui.settingsSplit], set by the host's UI): RIGHT on a root row
     * that opens a page opens it, as A, and LEFT / RIGHT hold on a setting only off the two panes ([holdsSides]).
     */
    var split: Boolean = false

    /** An [MenuEffect.OpenCoreOptions] was emitted and its [showCoreOptions] has not arrived yet. */
    private var coreOptionsPending = false

    fun press(button: NxButton): MenuEffect? =
        pressMenu(button).takeUnless { it == MenuEffect.Close && netplayQuitOnly }
            .also { if (it == MenuEffect.Close) state = state.copy(panelFocus = null, popup = null, achievementDetail = null, panelEntry = null) }

    private fun pressMenu(button: NxButton): MenuEffect? {
        state.popup?.let { return pressPopup(it, button) }
        if (state.page.kind == PageKind.Message) {
            when (button) {
                NxButton.A, NxButton.B, NxButton.X -> { pop(); return null }
                NxButton.UP, NxButton.DOWN -> {
                    val p = state.page
                    replaceTop(p.copy(scrollSeq = p.scrollSeq + 1, scrollDir = if (button == NxButton.UP) -1 else 1))
                    return null
                }
                else -> Unit
            }
        }
        if (state.page.kind is PageKind.Adjust) return pressAdjust(button)
        if (state.editing) when (button) {
            NxButton.LEFT -> return change(-1)
            NxButton.RIGHT -> return change(1)
            NxButton.A, NxButton.B -> { state = state.copy(editing = false); return null }
            NxButton.UP, NxButton.DOWN -> return null   // only A or B end the change
            else -> Unit   // X its info, MENU closes
        }
        if (bindings.bindsShortcuts(state.page.kind)) {
            // Waiting for a press, the controller's keys are the capture's ([captureKey]); a touch B cancels, nothing
            // else (MENU included) does anything.
            if (bindings.capturing != null) { if (button == NxButton.B) bindings.cancelCapture(); return null }
            when (button) {
                // A turbo value has no None: X shows its info, as on any option row.
                NxButton.X -> if (bindings.turboKey(state.page.selected) == null) return bindings.clearShortcut(state.page.selected)
                NxButton.Y -> return bindings.defaultShortcut(state.page.selected)
                else -> Unit
            }
        }
        // B is a key to bind here: a pad's reaches [captureKey], so only a touch B cancels.
        if (bindings.mapCapture.waiting != null) { if (button == NxButton.B) bindings.cancelCapture(); return null }
        // Another tab than Menu hides the words: the input is the tab's (its tab row while nothing in it has the focus).
        if (state.panelFocus != null || panel.offMenuTab()) return panel.pressPanel(button)
        if ((button == NxButton.L1 || button == NxButton.R1) && panel.tabsShown()) { panel.stepTab(if (button == NxButton.L1) -1 else 1); return null }
        if (button == NxButton.X) {
            // A button press on Quit (a pad's, the on-screen pad's) picks the quit itself: X leaves the resume point as it is.
            if (selectedAction() == MenuAction.QUIT) return MenuEffect.QuitWithoutResume
            // X shows a row's full description when its row cuts it off or says less, also on visual rows where A adjusts.
            if (state.selectedShowsInfo) showInfo(state.page.selected)
            return null
        }
        // Quit Game and Reset game? draw their choices side by side ([NxChoiceDialog]): LEFT and RIGHT move between them too.
        if (state.page.kind == PageKind.QuitGame || state.page.kind == PageKind.ResetGame) {
            if (button == NxButton.LEFT) { move(-1); return null }
            if (button == NxButton.RIGHT) { move(1); return null }
        }
        val root = state.page.kind == PageKind.Root
        return when (button) {
            // The first word: UP goes up to the tab row over it (the words do not wrap there).
            NxButton.UP -> { if (root && panel.tabsShown() && state.page.selected == 0) state = state.copy(panelFocus = PanelFocus.Tabs) else move(-1); null }
            NxButton.DOWN -> { move(1); null }
            // Off the root LEFT / RIGHT never change a value: A starts that ([editsOnA]). LEFT goes back a page and RIGHT
            // opens a row's page, but a page drawn whole leaves a value row alone ([holdsSides]: no pane to go to). The
            // root's Disc row and Save / Load step at once.
            NxButton.LEFT -> when {
                root -> { intoAdjust(state.page.selected); change(-1) }
                holdsSides() -> null
                else -> back()
            }
            NxButton.RIGHT -> when {
                !root && opensPage(state.page.rows.getOrNull(state.page.selected)) -> activate(state.page.selected)
                !root -> null
                visualRow(state.page.selected) != null -> { intoAdjust(state.page.selected); change(1) }
                // Options moves into its preview, as A, whether or not the menu splits.
                (split || state.preview != null) && opensPage(state.page.rows.getOrNull(state.page.selected)) -> activate(state.page.selected)
                else -> change(1)
            }
            // A on Quit saves and quits; a touch tap ([activate]) asks how to quit instead. A on segments or swatches
            // starts changing it ([MenuState.editing]); a tap changes it at once.
            NxButton.A -> when {
                selectedAction() == MenuAction.QUIT -> MenuEffect.Quit
                editsOnA(state.page.selected) -> {
                    editKey = (state.page.rows[state.page.selected] as MenuRow.Option).key
                    state = state.copy(editing = true); null
                }
                else -> activate(state.page.selected)
            }
            NxButton.B -> back()
            NxButton.MENU -> MenuEffect.Close
            else -> null
        }
    }

    /**
     * Input while a popup shows: the picker's UP/DOWN move (wrapping), A picks, B closes; the info's A/B/X close it and
     * UP/DOWN scroll it. MENU closes the menu with it.
     */
    private fun pressPopup(popup: MenuPopup, button: NxButton): MenuEffect? {
        if (button == NxButton.MENU) return MenuEffect.Close
        when (popup) {
            is MenuPopup.Picker -> when (button) {
                NxButton.UP, NxButton.DOWN -> {
                    val n = popup.choices.size
                    if (n > 0) state = state.copy(popup = popup.copy(cursor = (popup.cursor + if (button == NxButton.UP) -1 else 1).mod(n)))
                }
                NxButton.A -> return pickChoice(popup.cursor)
                NxButton.B -> closePopup()
                else -> Unit
            }
            is MenuPopup.Info -> when (button) {
                NxButton.A, NxButton.B, NxButton.X -> closePopup()
                NxButton.UP, NxButton.DOWN ->
                    state = state.copy(popup = popup.copy(scrollSeq = popup.scrollSeq + 1, scrollDir = if (button == NxButton.UP) -1 else 1))
                else -> Unit
            }
        }
        return null
    }

    /** A touch on an options row's control, its info icon, or the popup over it. */
    fun optionEvent(event: OptionEvent): MenuEffect? = when (event) {
        is OptionEvent.Choose -> setChoice(event.row, event.index)
        is OptionEvent.OpenPicker -> { openPicker(event.row); null }
        is OptionEvent.Info -> { showInfo(event.row); null }
        is OptionEvent.Pick -> pickChoice(event.index)
        OptionEvent.ClosePopup -> { closePopup(); null }
    }

    /** Opens the picker for option row [index] of the top page (selecting it), its current value under the cursor. */
    fun openPicker(index: Int) {
        val row = state.page.rows.getOrNull(index) as? MenuRow.Option ?: return
        // The Shader row's list is the shader picker, a page of levels, not a popup of every preset.
        if (row.opensList && row.key == ShaderOptions.PRESET && state.page.kind == PageKind.Shaders) {
            select(index)
            push(settings.browsePage(""))
            return
        }
        if (row.choices.isEmpty() || state.page.kind is PageKind.Adjust) return
        if (intoAdjust(index)) return   // a visual row: its live preview, where LEFT/RIGHT step it, not a list
        select(index)
        state = state.copy(popup = MenuPopup.Picker(index, row.label, row.choices, row.index, row.index.coerceAtLeast(0)))
    }

    /** Shows row [index]'s full description ([fullInfo]) in the info popup (selecting it); nothing for a row without one. */
    fun showInfo(index: Int) {
        val row = state.page.rows.getOrNull(index) ?: return
        val text = row.fullInfo
        if (text.isBlank()) return
        select(index)
        state = state.copy(popup = MenuPopup.Info(row.label, text))
    }

    /** The open picker's choice [index]: closes it and sets the value ([setChoice]). */
    fun pickChoice(index: Int): MenuEffect? {
        val picker = state.popup as? MenuPopup.Picker ?: return null
        closePopup()
        // The option it opened on, wherever it is now: a core options re-read can show or hide rows above it.
        val rows = state.page.rows
        fun same(r: MenuRow?) = r is MenuRow.Option && r.label == picker.title && r.choices == picker.choices
        val row = picker.row.takeIf { same(rows.getOrNull(it)) } ?: rows.indexOfFirst(::same).takeIf { it >= 0 } ?: return null
        return setChoice(row, index)
    }

    fun closePopup() {
        if (state.popup != null) state = state.copy(popup = null)
    }

    /**
     * Sets option row [row] of the top page to its choice [index] ([MenuRow.Option.choices]), selecting it: the effect
     * the LEFT/RIGHT cycle would give for that value; null when it is already set or out of range.
     */
    fun setChoice(row: Int, index: Int): MenuEffect? {
        val r = state.page.rows.getOrNull(row) as? MenuRow.Option ?: return null
        if (index !in r.choices.indices) return null
        select(row)
        // A visual row: the value set, then its live preview comes up to show it.
        if (visualRow(row) != null) return setChoiceValue(r, index).also { intoAdjust(row) }
        return setChoiceValue(r, index)
    }

    /** [setChoice]'s value for [r] on the top page: the effect, null when [index] is already set. */
    private fun setChoiceValue(r: MenuRow.Option, index: Int): MenuEffect? {
        if (index == r.index) return null
        return when {
            r.key == DISC_KEY -> {
                if (index >= discCount) return null
                discIndex = index
                refreshRoot()
                MenuEffect.ChangeDisc(index)
            }
            state.page.kind == PageKind.Shortcuts -> bindings.touchSlot(r.key)?.let { slot ->
                bindings.touchChoices().let { if (index < it.size) bindings.setTouchOverride(slot, it[index]) else null }
            }
            state.page.kind == PageKind.Turbo -> TurboOptions.row(r.key, settings.frontendTag)?.values?.getOrNull(index)?.let { bindings.setTurboValue(r.key, it) }
            isSettingsPage(state.page.kind) -> settings.settingValues(r.key)?.getOrNull(index)?.let { settings.setFrontendValue(r.key, it) }
            else -> options.firstOrNull { it.key == r.key }?.let { o -> CoreOptionFilter.visibleValues(o).getOrNull(index)?.let { setCoreOption(o, it) } }
        }
    }

    /**
     * The UI laid out the selected row's description [info] on its row and it did ([truncated]) or did not fit. Keyed by the
     * text, so a report for a row that is no longer selected never counts for the new one.
     */
    fun setInfoTruncated(info: String, truncated: Boolean) {
        val next = if (truncated) info else state.truncatedInfo.takeIf { it != info }
        if (next != state.truncatedInfo) state = state.copy(truncatedInfo = next)
    }

    /** Highlights row [index] of the top page; on the root the focus comes back from the panel to the list. */
    fun select(index: Int) {
        if (index in state.page.rows.indices) {
            if (bindings.waiting() && index != state.page.selected) bindings.cancelCapture()   // another row: the wait ends
            val editing = state.editing && index == state.page.selected   // another row ends a change
            val top = state.page.copy(selected = index)
            state = state.copy(stack = state.stack.dropLast(1) + top, panelFocus = null, editing = editing)
        }
    }

    fun activate(index: Int): MenuEffect? {
        if (state.page.kind is PageKind.Adjust) return null
        // A tap while a Shortcuts row waits ends the wait, as B (a touch-only player can't press one).
        if (bindings.waiting()) { bindings.cancelCapture(); return null }
        val row = state.page.rows.getOrNull(index) ?: return null
        select(index)
        return when (row) {
            is MenuRow.Action -> actionEffect(row.action)
            is MenuRow.Slot -> if (row.action == SlotAction.SAVE) MenuEffect.SaveSlot(state.slotIndex + 1) else MenuEffect.LoadSlot(state.slotIndex + 1)
            is MenuRow.Submenu -> openSubmenu(row.target)
            is MenuRow.Option -> when {
                // A bind row waits for a press ([captureKey]).
                bindings.bindsShortcuts(state.page.kind) && row.choices.isEmpty() -> { bindings.bindAction(row.key)?.let(bindings::startCapture); null }
                state.page.kind == PageKind.ButtonMapping -> { if (row.enabled) bindings.mapJob(row.key)?.let(bindings::startMapping); null }
                // The root has no descriptions (Disc N/M): A shows it.
                state.page.kind == PageKind.Root -> { if (row.fullInfo.isNotBlank()) push(message(row.label, row.fullInfo)); null }
                row.visual && !inPanel -> { push(settings.adjustPage(row.key)); null }
                else -> when (row.control) {
                    NxSettingControl.SWITCH -> setChoice(index, 1 - row.index.coerceIn(0, 1))
                    NxSettingControl.PICKER -> { openPicker(index); null }
                    NxSettingControl.SEGMENTED -> change(1)
                    NxSettingControl.VALUE, NxSettingControl.SWATCHES -> null
                }
            }
        }
    }

    /**
     * A on row [index] of the top page starts changing it with LEFT / RIGHT ([MenuState.editing]): a segmented option
     * row, off the root, not a visual row (A adjusts it: its strip, in the panel in place) nor a Shortcuts row that binds.
     */
    private fun editsOnA(index: Int): Boolean {
        val row = state.page.rows.getOrNull(index) as? MenuRow.Option ?: return false
        val kind = state.page.kind
        // A visual row opens its live strip instead, except in the panel (no strip there: it changes as any other).
        if (kind == PageKind.Root || visualRow(index) != null) return false
        if (bindings.bindsShortcuts(kind) && row.choices.isEmpty()) return false
        return row.control == NxSettingControl.SEGMENTED
    }

    /**
     * LEFT / RIGHT do nothing on the top page's highlighted row: an option row of a page off the root drawn as one page
     * (not [split], or [underOptions]), where they have no pane to go to and change no value until A ([editsOnA]).
     */
    private fun holdsSides(): Boolean =
        (!split || underOptions(state)) && state.page.kind != PageKind.Root && state.page.rows.getOrNull(state.page.selected) is MenuRow.Option

    /** The action of the top page's highlighted row, or null for another row. */
    private fun selectedAction(): MenuAction? = (state.page.rows.getOrNull(state.page.selected) as? MenuRow.Action)?.action

    /** [row] of the top page opens a page of rows: a submenu. */
    private fun opensPage(row: MenuRow?): Boolean = row is MenuRow.Submenu

    /**
     * A tap on row [index] of the dimmed left pane, the page of kind [parent] under the top one ([menuPanes]): that level
     * comes back, as B would, on [index]; a row that opens a page opens it in place of the old one, as A there would. The
     * row already open, or a [parent] no longer under the top page, does nothing: a one-tap list ([nxTap]) calls this
     * twice, and the second call finds the row open (or the level focused).
     */
    fun tapParent(parent: PageKind, index: Int): MenuEffect? {
        val stack = state.stack
        if (stack.size < 2 || stack[stack.size - 2].kind != parent || state.page.kind is PageKind.Adjust) return null
        val under = stack[stack.size - 2]
        if (index !in under.rows.indices || index == under.selected) return null
        pop()
        select(index)
        return if (opensPage(state.page.rows[index])) activate(index) else null
    }

    /**
     * A tap on row [index] of the root's [MenuState.preview]: its page opens, as A on the root's row, with that row
     * highlighted. Nothing without a preview: a one-tap list ([nxTap]) may call this twice, and the second finds it open.
     */
    fun tapPreview(index: Int): MenuEffect? {
        val preview = state.preview ?: return null
        if (index !in preview.rows.indices) return null
        val effect = activate(state.page.selected)
        select(index)
        return effect
    }

    /**
     * Called by the host after [MenuEffect.OpenCoreOptions] with every option the core declared. Ignored when
     * nothing is pending or the user has left the Options page meanwhile (the host loads asynchronously).
     */
    fun showCoreOptions(all: List<CoreOption>, locked: Set<String>) {
        val pending = coreOptionsPending
        coreOptionsPending = false
        if (!pending || state.page.kind != PageKind.Options) return
        options = all
        this.locked = locked
        val page = coreOptionsPage()
        push(if (page.rows.isEmpty()) message(CoreOptionFilter.EMULATOR_LABEL, NO_LIVE_OPTIONS) else page)
    }

    /** Refreshes option pages after values or visibility changed, keeping selections in range. */
    fun updateOptions(all: List<CoreOption>) {
        options = all
        state = state.copy(stack = state.stack.map { p ->
            when (val k = p.kind) {
                PageKind.CoreOptions -> rebuilt(p, coreOptionsPage())
                is PageKind.Category -> rebuilt(p, categoryPage(k.key))
                else -> p
            }
        })
    }

    fun showMessage(title: String, text: String) = push(message(title, text))

    /**
     * The disc state the core reports (disk-control interface): with more than one disc the root page shows "Disc N/M"
     * under Continue. Called by the host after the menu opens; keeps the selected root row.
     */
    fun setDiscs(current: Int, count: Int) {
        discCount = count.coerceAtLeast(0)
        discIndex = current.coerceIn(0, (discCount - 1).coerceAtLeast(0))
        refreshRoot()
    }

    /**
     * A second display is [connected]; shows (or hides) Display's Bottom screen row, keeping the selection. [taken]: an
     * app the player opened holds it (Use top screen).
     */
    fun setSecondScreen(connected: Boolean, taken: Boolean = false) {
        val changed = connected != settings.secondConnected
        settings.secondConnected = connected
        screenTaken = taken
        refreshRoot()
        if (changed) settings.refreshFrontendPages()
    }

    /** The second-screen panel's All options: the menu on its Options page. Nothing in netplay (its root has no Options). */
    fun openOptions() {
        if (sessionLocked || kidsLocked) return
        popTo(PageKind.Root)
        push(settings.optionsPage())
    }

    /**
     * The second-screen panel's Shader row: the menu on the shader picker alone, one column ([MenuState.panelEntry]): its
     * levels go back one by one, and B on its top level closes the menu, back to the panel. Nothing in netplay, as
     * [openOptions].
     */
    fun openShaderPicker() {
        if (sessionLocked || kidsLocked) return
        popTo(PageKind.Root)
        push(settings.browsePage(""))
        state = state.copy(panelEntry = state.stack.size - 1)
    }

    /**
     * A Reset binding or the second-screen panel's Reset tile: the menu shows the Reset dialog, as its own panel's Reset
     * tile does. [closesOnCancel]: the menu opened for it, so Cancel and B close the menu and the game plays on (the
     * player never asked for the menu); otherwise they come back to the root. Nothing in netplay (reset would desync the
     * players) or while the dialog is already up.
     */
    fun openResetDialog(closesOnCancel: Boolean = false) {
        if (sessionLocked || state.page.kind == PageKind.ResetGame) return
        popTo(PageKind.Root)
        push(resetPage())
        resetClosesOnCancel = closesOnCancel
    }

    /** The Reset dialog over the page shown (the root's Reset row, the panel's Reset game button): Cancel and B come back to the root. */
    private fun askReset() { push(resetPage()); resetClosesOnCancel = false }

    /** Leaving the Reset dialog without a reset: the menu closes if it opened for the dialog, else back to the root. */
    private fun cancelReset(): MenuEffect? {
        val close = resetClosesOnCancel
        resetClosesOnCancel = false
        popTo(PageKind.Root)
        return if (close) MenuEffect.Close else null
    }

    private fun changeDisc(delta: Int): MenuEffect? {
        if (discCount < 2) return null
        discIndex = (discIndex + delta).mod(discCount)
        refreshRoot()
        return MenuEffect.ChangeDisc(discIndex)
    }

    /**
     * Rebuilds the root page, Options and Controls (Adjust buttons comes and goes on these), each keeping its selection
     * on the row with the same label, and the panel.
     */
    private fun refreshRoot() {
        state = state.copy(stack = state.stack.map { p ->
            val fresh = when (p.kind) {
                PageKind.Root -> rootPage()
                PageKind.Options -> settings.optionsPage()
                PageKind.Settings(OptionGroup.CONTROLS) -> settings.groupPage(OptionGroup.CONTROLS)
                else -> null
            }
            if (fresh == null) p else {
                val label = p.rows.getOrNull(p.selected)?.label
                fresh.copy(selected = fresh.rows.indexOfFirst { it.label == label }.coerceAtLeast(0))
            }
        })
        panel.fixPanel()
    }

    /**
     * Whether the root draws the game panel beside its list: not in netplay ([netplay], also once it ended), where the
     * menu is the game header over Continue / Leave (or Quit) and an empty right side.
     */
    val panelBeside: Boolean get() = !sessionLocked && !inPanel

    /** Hosted in the dual-screen panel ([setInPanel]): under the panel's header, no tabs, and visual rows change in place. */
    var inPanel: Boolean = false
        private set

    /**
     * The menu moves into the dual-screen panel (or out of it). The picture is on the other display there, so a visual
     * row's change shows on it as it is; a live preview strip already up gives way to its page.
     */
    fun setInPanel(on: Boolean) {
        inPanel = on
        var next = state
        if (on) {
            val i = next.stack.indexOfLast { it.kind !is PageKind.Adjust }
            if (i >= 0 && i < next.stack.size - 1) next = next.copy(stack = next.stack.take(i + 1), editing = false)
            if (next.panelFocus != null) next = next.copy(panelFocus = null)
        }
        state = next
        panel.fixPanel()
    }

    /** Row [index] of the top page when it is a visual option (it changes the picture) on a page that isn't its strip. */
    private fun visualRow(index: Int): MenuRow.Option? =
        (state.page.rows.getOrNull(index) as? MenuRow.Option)?.takeIf { it.visual && !inPanel && state.page.kind !is PageKind.Adjust }

    /**
     * Every change to a visual row happens in its live preview: LEFT/RIGHT, a tap on its control, A. When row [index] is
     * one, selects it and opens its strip over the paused frame (where the change then applies); false for any other row.
     */
    private fun intoAdjust(index: Int): Boolean {
        val row = visualRow(index) ?: return false
        select(index)
        push(settings.adjustPage(row.key))
        return true
    }

    private fun pressAdjust(button: NxButton): MenuEffect? = when (button) {
        NxButton.UP -> { stepVisual(-1); null }
        NxButton.DOWN -> { stepVisual(1); null }
        NxButton.LEFT -> change(-1)
        NxButton.RIGHT -> change(1)
        NxButton.B -> { pop(); null }
        NxButton.MENU -> MenuEffect.Close
        else -> null
    }

    private fun actionEffect(action: MenuAction): MenuEffect? = when (action) {
        MenuAction.CONTINUE -> MenuEffect.Close
        MenuAction.QUIT -> { push(quitPage()); null }
        MenuAction.SAVE_AND_QUIT -> MenuEffect.Quit
        MenuAction.QUIT_ONLY -> MenuEffect.QuitWithoutResume
        MenuAction.RESET -> { resetClosesOnCancel = false; popTo(PageKind.Root); MenuEffect.ResetGame }
        MenuAction.ASK_RESET -> { askReset(); null }
        MenuAction.CANCEL -> cancelReset()
        MenuAction.ADJUST_BUTTONS -> MenuEffect.AdjustButtons
        MenuAction.USE_TOP_SCREEN -> MenuEffect.UseTopScreen
        MenuAction.LEAVE_NETPLAY -> MenuEffect.LeaveNetplay
        MenuAction.DISCONNECT_DS -> MenuEffect.DisconnectDs
        MenuAction.SAVE_FOR_CONSOLE -> { popTo(PageKind.Options); MenuEffect.SaveForConsole }
        MenuAction.SAVE_FOR_GAME -> { popTo(PageKind.Options); MenuEffect.SaveForGame }
        // The overrides go with the file (Restore defaults drops them); the host sets the restored layer's after.
        MenuAction.RESTORE_DEFAULTS -> {
            popTo(PageKind.Options); bindings.dropOverrides()
            MenuEffect.RestoreDefaults
        }
        MenuAction.RESET_BUTTON_MAP -> bindings.setMap(ButtonMap.DEFAULT)
        MenuAction.RESET_SHADER_PARAMS -> settings.resetShaderParams()
    }

    private fun openSubmenu(target: PageKind): MenuEffect? {
        when (target) {
            PageKind.Options -> push(settings.optionsPage())
            is PageKind.Settings -> push(settings.groupPage(target.group))
            PageKind.Shortcuts -> push(bindings.shortcutsPage())
            PageKind.Turbo -> push(bindings.turboPage())
            PageKind.ButtonMapping -> push(bindings.buttonMappingPage())
            PageKind.Shaders -> push(settings.shadersPage())
            PageKind.ShaderParams -> push(settings.shaderParamsPage())
            is PageKind.ShaderBrowse -> push(settings.browsePage(target.path))
            is PageKind.ShaderPick -> return settings.pickShader(target.value)
            PageKind.CoreOptions -> {
                if (coreOptionsPending) return null
                coreOptionsPending = true
                return MenuEffect.OpenCoreOptions
            }
            PageKind.SaveChanges -> push(saveChangesPage())
            is PageKind.Category -> push(categoryPage(target.key))
            is PageKind.Adjust, PageKind.Root, PageKind.Message, PageKind.QuitGame, PageKind.ResetGame -> Unit
        }
        return null
    }

    private fun back(): MenuEffect? {
        if (state.stack.size == 1 || state.stack.size - 1 == state.panelEntry) return MenuEffect.Close
        if (state.page.kind == PageKind.ResetGame) return cancelReset()
        pop()
        return null
    }

    private fun change(delta: Int): MenuEffect? = when (val row = state.page.rows.getOrNull(state.page.selected)) {
        is MenuRow.Slot -> {
            state = state.copy(slotIndex = (state.slotIndex + delta).mod(slotCount))
            null
        }
        is MenuRow.Option -> when {
            row.key == DISC_KEY -> changeDisc(delta)
            state.page.kind == PageKind.Shortcuts -> bindings.touchSlot(row.key)?.let { slot ->
                val choices = bindings.touchChoices()
                bindings.setTouchOverride(slot, choices[(row.index.coerceAtLeast(0) + delta).mod(choices.size)])
            }
            state.page.kind == PageKind.Turbo -> TurboOptions.row(row.key, settings.frontendTag)?.let { o ->
                val i = o.values.indexOf(bindings.turboValue(o))
                bindings.setTurboValue(o.key, o.values[if (i < 0) 0 else (i + delta).mod(o.values.size)])
            }
            isSettingsPage(state.page.kind) -> settings.changeFrontend(row.key, delta)
            else -> {
                val option = options.firstOrNull { it.key == row.key }
                val next = option?.let { CoreOptionFilter.cycle(it, delta) }
                if (option == null || next == null) null else setCoreOption(option, next)
            }
        }
        else -> null
    }

    private fun setCoreOption(option: CoreOption, value: String): MenuEffect {
        updateOptions(options.map { if (it.key == option.key) it.copy(value = value) else it })
        return MenuEffect.SetOption(option.key, value)
    }

    /** Pages whose Option rows are console, frontend or shader settings (not core options). */
    private fun isSettingsPage(kind: PageKind) =
        kind is PageKind.Settings || kind == PageKind.Shaders || kind == PageKind.ShaderParams || kind is PageKind.Adjust

    /**
     * Adjust mode UP/DOWN: the previous/next visual row of the page the strip came from (a group page,
     * Shaders or Shader Parameters), wrapping.
     */
    private fun stepVisual(delta: Int) {
        val key = (state.page.kind as? PageKind.Adjust)?.key ?: return
        val ownerIndex = state.stack.indexOfLast { it.kind !is PageKind.Adjust }
        if (ownerIndex < 0) return
        val owner = state.stack[ownerIndex]
        val visual = owner.rows.indices.filter { (owner.rows[it] as? MenuRow.Option)?.visual == true }
        if (visual.isEmpty()) return
        val at = visual.indexOfFirst { (owner.rows[it] as MenuRow.Option).key == key }.coerceAtLeast(0)
        val target = visual[(at + delta).mod(visual.size)]
        val targetKey = (owner.rows[target] as MenuRow.Option).key
        state = state.copy(stack = state.stack.take(ownerIndex) + owner.copy(selected = target) + settings.adjustPage(targetKey))
    }

    private fun move(delta: Int) {
        val p = state.page
        if (p.rows.isEmpty()) return
        val top = p.copy(selected = (p.selected + delta).mod(p.rows.size))
        state = state.copy(stack = state.stack.dropLast(1) + top, editing = false)
    }

    /**
     * A push or pop leaves the panel (back on the root, the focus is on the list), closes a popup (it belonged to the
     * page it was over) and ends a Shortcuts or Button Mapping wait and a change ([MenuState.editing]): their row is no
     * longer on top. A push also closes an achievement's details: they belong to the root's Achievements tab.
     */
    private fun push(page: MenuPage) { bindings.endWait(); state = state.copy(stack = state.stack + page, panelFocus = null, popup = null, editing = false, achievementDetail = null) }
    private fun pop() { bindings.endWait(); if (state.stack.size > 1) state = state.copy(stack = state.stack.dropLast(1), panelFocus = null, popup = null, editing = false).forgetEntry() }
    private fun popTo(kind: PageKind) {
        bindings.endWait()
        val i = state.stack.indexOfLast { it.kind == kind }
        if (i >= 0) state = state.copy(stack = state.stack.take(i + 1), panelFocus = null, popup = null, editing = false).forgetEntry()
    }
    /** [MenuState.panelEntry] dropped once the stack is back under the page it named. */
    private fun MenuState.forgetEntry(): MenuState = if (panelEntry != null && panelEntry >= stack.size) copy(panelEntry = null) else this
    private fun replaceTop(page: MenuPage) { state = state.copy(stack = state.stack.dropLast(1) + page) }
    /** [new] with [old]'s title, keeping the selected row by identity (option key / submenu target) when it survives. */
    private fun rebuilt(old: MenuPage, new: MenuPage): MenuPage {
        val oldRow = old.rows.getOrNull(old.selected)
        val same = new.rows.indexOfFirst { sameRow(it, oldRow) }
        val selected = if (same >= 0) same else old.selected.coerceIn(0, (new.rows.size - 1).coerceAtLeast(0))
        val footer = if (new.rows.isNotEmpty()) "" else when (new.kind) {
            PageKind.CoreOptions -> NO_LIVE_OPTIONS
            PageKind.ShaderParams -> ShaderOptions.NO_PARAMS
            else -> NO_CATEGORY_OPTIONS
        }
        return new.copy(title = old.title, selected = selected, footer = footer)
    }

    private fun sameRow(a: MenuRow, b: MenuRow?): Boolean = when {
        a is MenuRow.Option && b is MenuRow.Option -> a.key == b.key
        a is MenuRow.Submenu && b is MenuRow.Submenu -> a.target == b.target
        else -> false
    }

    private fun rootPage() = if (netplay && netplayEnded && netplayQuitOnly) MenuPage(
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

    private fun saveChangesPage() = MenuPage(
        PageKind.SaveChanges, "Save Changes",
        listOf(
            MenuRow.Action("Save for console", MenuAction.SAVE_FOR_CONSOLE),
            MenuRow.Action("Save for game", MenuAction.SAVE_FOR_GAME),
            MenuRow.Action("Restore defaults", MenuAction.RESTORE_DEFAULTS),
        ),
    )

    private fun quitPage() = MenuPage(
        PageKind.QuitGame, "Quit Game",
        listOf(
            MenuRow.Action("Save & Quit", MenuAction.SAVE_AND_QUIT),
            MenuRow.Action("Quit", MenuAction.QUIT_ONLY),
        ),
        footer = QUIT_TEXT,
    )

    private fun resetPage() = MenuPage(
        PageKind.ResetGame, "Reset game?",
        listOf(MenuRow.Action("Reset", MenuAction.RESET), MenuRow.Action("Cancel", MenuAction.CANCEL)),
        footer = RESET_TEXT,
    )

    private fun coreOptionsPage(): MenuPage {
        val live = CoreOptionFilter.live(options, locked)
        val rows = CoreOptionFilter.categories(live).map { MenuRow.Submenu(it.label, PageKind.Category(it.key), detail = it.info) } +
            CoreOptionFilter.uncategorized(live).map { optionRow(it, inCategory = false) }
        return MenuPage(PageKind.CoreOptions, CoreOptionFilter.EMULATOR_LABEL, rows, intro = CORE_OPTIONS_INTRO)
    }

    private fun categoryPage(key: String): MenuPage {
        val live = CoreOptionFilter.live(options, locked)
        val title = CoreOptionFilter.categories(live).firstOrNull { it.key == key }?.label ?: key
        return MenuPage(PageKind.Category(key), title, CoreOptionFilter.inCategory(live, key).map { optionRow(it, inCategory = true) })
    }

    private fun optionRow(o: CoreOption, inCategory: Boolean): MenuRow.Option {
        val visible = CoreOptionFilter.visibleValues(o)
        return MenuRow.Option(
            CoreOptionFilter.rowLabel(o, inCategory), o.key, CoreOptionFilter.valueLabel(o), detail = o.info,   // the core's text: info icon only
            choices = visible.map { v -> CoreOptionFilter.valueLabel(o.copy(value = v)) }, index = visible.indexOf(o.value),
        )
    }

    private fun message(title: String, text: String) = MenuPage(PageKind.Message, title, emptyList(), footer = text)

    // ------------------------------------------------------------------ the app's settings and shaders ([InGameMenuSettings])

    var screen: ScreenClass? by settings::screen
    var wideWindow: Boolean by settings::wideWindow
    var displayMax3d: Int? by settings::displayMax3d
    var ndsView: NdsView? by settings::ndsView
    var layoutLocked: Set<String> by settings::layoutLocked
    var padSkinShown: Boolean by settings::padSkinShown
    val touchPreview: Boolean get() = settings.touchPreview

    fun setFrontend(values: Map<String, String>, overlays: List<String>, locked: Set<String>, tag: String = "", overlayAvailable: Boolean = true) =
        settings.setFrontend(values, overlays, locked, tag, overlayAvailable)
    fun showFrontendValue(key: String, value: String) = settings.showFrontendValue(key, value)
    fun setShaders(values: Map<String, String>, presets: List<String>, params: List<ShaderParam>) = settings.setShaders(values, presets, params)
    fun setNds3d(now: Int?, software: Boolean) = settings.setNds3d(now, software)
    fun setLocalWirelessNow(now: String?) = settings.setLocalWirelessNow(now)

    // ------------------------------------------------------------------ the game panel ([InGameMenuPanel])

    var cheatsAvailable: Boolean by panel::cheatsAvailable
    var patchesAvailable: Boolean by panel::patchesAvailable
    var dolphinPatchCodes: Boolean by panel::dolphinPatchCodes
    var launchNotes: DolphinPatches.LaunchNotes? by panel::launchNotes
    val achievementsLockedOnly: Boolean get() = panel.achievementsLockedOnly

    fun setPanelHeader(header: GamePanelHeader) = panel.setPanelHeader(header)
    fun setPlayers(slots: List<PlayerSlotRow>, pads: List<PlayerPadRow>) = panel.setPlayers(slots, pads)
    fun setCheats(entries: List<CheatEntry>, folder: String, expected: String) = panel.setCheats(entries, folder, expected)
    fun setPatches(set: Ps2PatchSet) = panel.setPatches(set)
    fun setAchievements(list: List<RaAchievement>?, summary: Pair<Int, Int>?, order: RaSortOrder, muted: Set<Int>, badges: Map<String, String>) =
        panel.setAchievements(list, summary, order, muted, badges)
    fun setAchievementsAvailable(available: Boolean) = panel.setAchievementsAvailable(available)
    fun isMuted(id: Int): Boolean = panel.isMuted(id)
    fun panelState(): GamePanelState = panel.panelState()
    fun panelEvent(event: GamePanelEvent): MenuEffect? = panel.panelEvent(event)

    // ------------------------------------------------------------------ Shortcuts, Turbo and Button Mapping ([InGameMenuBindings])

    val shortcutOverrides: ShortcutOverrides get() = bindings.shortcutOverrides
    val turboOverrides: TurboValues get() = bindings.turboOverrides
    val buttonMap: ButtonMap get() = bindings.buttonMap
    val capturingShortcut: Boolean get() = bindings.capturingShortcut

    fun setShortcuts(base: ShortcutSet, overrides: ShortcutOverrides, claimed: List<ClaimedInput>, canRewind: Boolean, canMic: Boolean = false, canSaveStates: Boolean = true) =
        bindings.setShortcuts(base, overrides, claimed, canRewind, canMic, canSaveStates)
    fun setTurbo(base: TurboValues, overrides: TurboValues) = bindings.setTurbo(base, overrides)
    fun setButtonMap(map: ButtonMap, wiiPad: WiiPad?, newControls: Boolean, gameCube: Boolean = false) = bindings.setButtonMap(map, wiiPad, newControls, gameCube)
    fun setPadDrawn(drawn: Boolean) = bindings.setPadDrawn(drawn)
    fun setControllerConnected(connected: Boolean) = bindings.setControllerConnected(connected)
    fun takesKey(keyCode: Int, down: Boolean): Boolean = bindings.takesKey(keyCode, down)
    fun captureKey(keyCode: Int, down: Boolean): MenuEffect? = bindings.captureKey(keyCode, down)

    companion object {
        const val SHORTCUTS_LABEL = "Shortcuts"
        const val USE_TOP_SCREEN_LABEL = "Use top screen"
        const val BIND_KEY_PREFIX = "nx:bind:"
        const val TOUCH_KEY_PREFIX = "nx:touch:"
        const val MAP_KEY_PREFIX = "nx:map:"
        const val MAP_COMBO_KEY_PREFIX = "nx:combo:"
        const val DISC_KEY = "nx:disc"
        const val DISC_LABEL = "Disc"
        const val DISC_INFO = "Left and right change the disc in the drive,\nas opening the lid and swapping it would."
        const val PLAYERS_FOOTER = "Close the menu, then press a button\non a new controller to join."
        const val ADJUST_BUTTONS_LABEL = "Adjust buttons"
        const val NO_LOCKED = "Everything unlocked.\nTurn off Locked only to see them all."
        const val LAYOUT_SKIN_LINE = "The pad skin places the screens"
        const val AT_LAUNCH_LINE = "Change in Game Settings: applies the next time the game starts"
        const val AT_LAUNCH_INFO = "The game reads this when it starts, so it can't change here. Set it for this game in " +
            "Game Settings (MENU on the game in the list), or for the console in Emulator Settings."
        const val LAYOUT_SKIN_INFO = "The pad skin lays the two screens out here.\nTurn Pad skin off to use this layout."
        const val SCALING_SKIN_LINE = "Turn Pad skin off to change scaling"
        const val SCALING_SKIN_INFO = "The pad skin sizes the screen to its frame.\nTurn Pad skin off in Appearance settings to change scaling."
        const val OVERLAY_SKIN_LINE = "Turn Pad skin off to use overlays"
        const val OVERLAY_SKIN_INFO = "The pad skin already frames the game.\nTurn Pad skin off in Appearance settings to use overlays."
        private const val RESET_TEXT = "Progress since your last save will be lost."
        private const val QUIT_TEXT = "Save & Quit keeps your place for next time. Quit keeps the last resume point."
        private const val NO_LIVE_OPTIONS = "This emulator has no options that\ncan be changed while running."

        internal const val CORE_OPTIONS_INTRO = "Only options that change while you play are listed. For the rest, which apply when a " +
            "game starts, use Game Settings in the game's context menu, or Apps → Settings → Emulation → Default settings."
        private const val NO_CATEGORY_OPTIONS = "This category has no options."
    }
}
