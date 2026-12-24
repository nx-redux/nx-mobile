package com.nxredux.mobile.ui.ingame

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaSortOrder
import com.nxredux.mobile.cheats.CheatEntry
import com.nxredux.mobile.cheats.DolphinPatches
import com.nxredux.mobile.cheats.Ps2PatchSet
import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.options.CoreOption
import com.nxredux.mobile.options.CoreOptionFilter
import com.nxredux.mobile.options.NdsView
import com.nxredux.mobile.options.OptionGroup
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
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.components.fullInfo
import com.nxredux.mobile.ui.pad.NxButton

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
 *
 * The model holds the page stack and takes the keys and the touches. What the pages show is held by its parts, each
 * reached through the functions at the end of this class: the session and its root page ([InGameMenuSession]), the app's
 * settings and shaders ([InGameMenuSettings]), the core's options ([InGameMenuCoreOptions]), Shortcuts, Turbo and Button
 * Mapping ([InGameMenuBindings]) and the game panel ([InGameMenuPanel]).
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
        override val quitSaves: Boolean get() = session.quitSaves
        override val sessionLocked: Boolean get() = session.sessionLocked
        override val downloadPlayClient: Boolean get() = session.downloadPlayClient
        override val panelBeside: Boolean get() = this@InGameMenuModel.panelBeside
        override val inPanel: Boolean get() = this@InGameMenuModel.inPanel
        override fun push(page: MenuPage) = this@InGameMenuModel.push(page)
        override fun popTo(kind: PageKind) = this@InGameMenuModel.popTo(kind)
        override fun rebuilt(old: MenuPage, new: MenuPage): MenuPage = this@InGameMenuModel.rebuilt(old, new)
        override fun rebuildPages(fresh: (PageKind) -> MenuPage?) {
            state = state.copy(stack = state.stack.map { p -> fresh(p.kind)?.let { rebuilt(p, it) } ?: p })
        }
        override fun message(title: String, text: String): MenuPage = this@InGameMenuModel.message(title, text)
        override fun refreshRoot() = this@InGameMenuModel.refreshRoot()
        override fun askReset() = session.askReset()
        override fun adjustable(): Boolean = bindings.adjustable()
        override fun fixPanel() = panel.fixPanel()
    }

    private val session = InGameMenuSession(core, gameTitle)
    private val settings = InGameMenuSettings(core)
    private val coreOptions = InGameMenuCoreOptions(core)
    private val bindings = InGameMenuBindings(core)
    private val panel = InGameMenuPanel(core, gameTitle)

    var state: MenuState = MenuState(listOf(session.rootPage()), initialSlot.coerceIn(0, slotCount - 1))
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

    /** Rebuilds the root page after a host-side flag ([netplay]) changed. */
    fun refresh() = refreshRoot()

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

    fun press(button: NxButton): MenuEffect? =
        pressMenu(button).takeUnless { it == MenuEffect.Close && session.netplayQuitOnly }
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
    private fun setChoiceValue(r: MenuRow.Option, index: Int): MenuEffect? = if (index == r.index) null else rowValue(r)?.set(index)

    /**
     * How an option row's value changes: [step] to the one a LEFT / RIGHT press reaches (each kind of row from its own
     * current value, in its own way), [set] to its choice by index ([MenuRow.Option.choices]).
     */
    private class RowValue(val step: (delta: Int) -> MenuEffect?, val set: (index: Int) -> MenuEffect?)

    /**
     * The [RowValue] of [row] on the top page, by what the row holds: the disc, a touch button's action, a turbo value, an
     * app or shader setting, else a core option. Null for a row that holds none (a bind row, a key the page no longer has).
     */
    private fun rowValue(row: MenuRow.Option): RowValue? = when {
        row.key == DISC_KEY -> RowValue(session::changeDisc, session::setDisc)
        state.page.kind == PageKind.Shortcuts -> bindings.touchSlot(row.key)?.let { slot ->
            val choices = bindings.touchChoices()
            RowValue(
                step = { delta -> bindings.setTouchOverride(slot, choices[(row.index.coerceAtLeast(0) + delta).mod(choices.size)]) },
                set = { index -> if (index < choices.size) bindings.setTouchOverride(slot, choices[index]) else null },
            )
        }
        state.page.kind == PageKind.Turbo -> TurboOptions.row(row.key, settings.frontendTag)?.let { o ->
            RowValue(
                step = { delta ->
                    val i = o.values.indexOf(bindings.turboValue(o))
                    bindings.setTurboValue(o.key, o.values[if (i < 0) 0 else (i + delta).mod(o.values.size)])
                },
                set = { index -> o.values.getOrNull(index)?.let { bindings.setTurboValue(o.key, it) } },
            )
        }
        isSettingsPage(state.page.kind) -> RowValue(
            step = { delta -> settings.changeFrontend(row.key, delta) },
            set = { index -> settings.settingValues(row.key)?.getOrNull(index)?.let { settings.setFrontendValue(row.key, it) } },
        )
        else -> coreOptions.options.firstOrNull { it.key == row.key }?.let { o ->
            RowValue(
                step = { delta -> CoreOptionFilter.cycle(o, delta)?.let { coreOptions.setCoreOption(o, it) } },
                set = { index -> CoreOptionFilter.visibleValues(o).getOrNull(index)?.let { coreOptions.setCoreOption(o, it) } },
            )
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

    fun showMessage(title: String, text: String) = push(message(title, text))

    /**
     * A second display is [connected]; shows (or hides) Display's Bottom screen row, keeping the selection. [taken]: an
     * app the player opened holds it (Use top screen).
     */
    fun setSecondScreen(connected: Boolean, taken: Boolean = false) {
        val changed = connected != settings.secondConnected
        settings.secondConnected = connected
        session.screenTaken = taken
        refreshRoot()
        if (changed) settings.refreshFrontendPages()
    }

    /** The second-screen panel's All options: the menu on its Options page. Nothing in netplay (its root has no Options). */
    fun openOptions() {
        if (session.sessionLocked || session.kidsLocked) return
        popTo(PageKind.Root)
        push(settings.optionsPage())
    }

    /**
     * The second-screen panel's Shader row: the menu on the shader picker alone, one column ([MenuState.panelEntry]): its
     * levels go back one by one, and B on its top level closes the menu, back to the panel. Nothing in netplay, as
     * [openOptions].
     */
    fun openShaderPicker() {
        if (session.sessionLocked || session.kidsLocked) return
        popTo(PageKind.Root)
        push(settings.browsePage(""))
        state = state.copy(panelEntry = state.stack.size - 1)
    }

    /**
     * Rebuilds the root page, Options and Controls (Adjust buttons comes and goes on these), each keeping its selection
     * on the row with the same label, and the panel.
     */
    private fun refreshRoot() {
        state = state.copy(stack = state.stack.map { p ->
            val fresh = when (p.kind) {
                PageKind.Root -> session.rootPage()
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
    val panelBeside: Boolean get() = !session.sessionLocked && !inPanel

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
        MenuAction.QUIT -> { push(session.quitPage()); null }
        MenuAction.SAVE_AND_QUIT -> MenuEffect.Quit
        MenuAction.QUIT_ONLY -> MenuEffect.QuitWithoutResume
        MenuAction.RESET -> { session.resetClosesOnCancel = false; popTo(PageKind.Root); MenuEffect.ResetGame }
        MenuAction.ASK_RESET -> { session.askReset(); null }
        MenuAction.CANCEL -> session.cancelReset()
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
                if (coreOptions.coreOptionsPending) return null
                coreOptions.coreOptionsPending = true
                return MenuEffect.OpenCoreOptions
            }
            PageKind.SaveChanges -> push(saveChangesPage())
            is PageKind.Category -> push(coreOptions.categoryPage(target.key))
            is PageKind.Adjust, PageKind.Root, PageKind.Message, PageKind.QuitGame, PageKind.ResetGame -> Unit
        }
        return null
    }

    private fun back(): MenuEffect? {
        if (state.stack.size == 1 || state.stack.size - 1 == state.panelEntry) return MenuEffect.Close
        if (state.page.kind == PageKind.ResetGame) return session.cancelReset()
        pop()
        return null
    }

    private fun change(delta: Int): MenuEffect? = when (val row = state.page.rows.getOrNull(state.page.selected)) {
        is MenuRow.Slot -> {
            state = state.copy(slotIndex = (state.slotIndex + delta).mod(slotCount))
            null
        }
        is MenuRow.Option -> rowValue(row)?.step(delta)
        else -> null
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

    private fun saveChangesPage() = MenuPage(
        PageKind.SaveChanges, "Save Changes",
        listOf(
            MenuRow.Action("Save for console", MenuAction.SAVE_FOR_CONSOLE),
            MenuRow.Action("Save for game", MenuAction.SAVE_FOR_GAME),
            MenuRow.Action("Restore defaults", MenuAction.RESTORE_DEFAULTS),
        ),
    )

    private fun message(title: String, text: String) = MenuPage(PageKind.Message, title, emptyList(), footer = text)

    // ------------------------------------------------------------------ the session and its root page ([InGameMenuSession])

    var saveOnQuit: Boolean by session::saveOnQuit
    var saveStates: Boolean by session::saveStates
    var netplay: Boolean by session::netplay
    var netplayEnded: Boolean by session::netplayEnded
    var netplayLink: Boolean by session::netplayLink
    var netplayQuitOnly: Boolean by session::netplayQuitOnly
    val dsWireless: Boolean get() = session.dsWireless
    val idleSeconds: Int? get() = session.idleSeconds

    fun endNetplay(local: Boolean, quitOnly: Boolean = false) = session.endNetplay(local, quitOnly)
    fun setDsWireless(on: Boolean) = session.setDsWireless(on)
    fun setDownloadPlayClient(on: Boolean) = session.setDownloadPlayClient(on)
    fun setDownloadPlayRow(on: Boolean) = session.setDownloadPlayRow(on)
    fun setKidsLocked(on: Boolean) = session.setKidsLocked(on)
    fun setIdleSeconds(seconds: Int?) = session.setIdleSeconds(seconds)
    fun setDiscs(current: Int, count: Int) = session.setDiscs(current, count)
    fun openResetDialog(closesOnCancel: Boolean = false) = session.openResetDialog(closesOnCancel)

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

    // ------------------------------------------------------------------ the core's options ([InGameMenuCoreOptions])

    fun showCoreOptions(all: List<CoreOption>, locked: Set<String>) = coreOptions.showCoreOptions(all, locked)
    fun updateOptions(all: List<CoreOption>) = coreOptions.updateOptions(all)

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
        internal const val NO_LIVE_OPTIONS = "This emulator has no options that\ncan be changed while running."

        internal const val CORE_OPTIONS_INTRO = "Only options that change while you play are listed. For the rest, which apply when a " +
            "game starts, use Game Settings in the game's context menu, or Apps → NX Settings → Emulation → Default settings."
        private const val NO_CATEGORY_OPTIONS = "This category has no options."
    }
}
