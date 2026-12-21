package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.AccentPreset
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.UnselectedArt
import com.nxredux.mobile.settings.AppIconStyle
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GameRumble
import com.nxredux.mobile.settings.InfoToggles
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.PadTheme
import com.nxredux.mobile.settings.PadVibration
import com.nxredux.mobile.settings.SecondaryAccent
import com.nxredux.mobile.settings.SwitcherLayout
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxPadA
import com.nxredux.mobile.ui.nx.NxSettingRow
import com.nxredux.mobile.ui.nx.fullInfo
import com.nxredux.mobile.ui.nx.padA
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.nxredux.mobile.settings.PlayerName
import com.nxredux.mobile.shortcuts.ShortcutAction
import com.nxredux.mobile.shortcuts.ShortcutBinding

/**
 * What Settings' pages need from [AppState]: the menu row to come back to, leaving a page, and what a reset touches
 * beyond the settings.
 */
internal interface SettingsHost {
    fun kidsToolsAllowed(): Boolean
    fun loaderActive(): Boolean
    /** A Minimal open is under way: input waits ([LaunchController.minimalPending]). */
    fun minimalPending(): Boolean
    /** A second display is connected: its category shows. */
    fun secondConnected(): Boolean
    fun select(index: Int)
    fun openSelected()
    fun back(): Boolean
    fun rememberMenuSelection()
    fun refreshInstalled()
    /** The art layout the screens draw follows the settings again. */
    fun syncArtLayout()
    fun rebuildHomeTab()
    fun clearShortcuts()
    fun resetTurbo()
    fun resetSystemButtons()
    /** Removes the extra ROM folder [extra] (its confirm's A). */
    fun removeExtra(extra: ExtraFolder)
    /** A Shortcuts bind row's binding; null: back to None. */
    fun setShortcut(action: ShortcutAction, binding: ShortcutBinding?)
}

/**
 * Settings' pages as screens: the section menu and each page (built from [SettingsRows.settingsRows]), the row each
 * remembers, a sub-page and back, a refresh keeping the highlight on its row, the two-pane taps and the row edit, the
 * value chooser and a row's info popup, and Reset to defaults.
 */
internal class SettingsController(
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    /** The row being changed ([AppState.rowEdit]); AppState clears it when the screen changes. */
    private val rowEdit: MutableStateFlow<RowEdit?>,
    private val deps: AppDeps,
    /** Kids Mode can run here: its category shows. */
    private val kidsAvailable: Boolean,
    /** Every page's rows and values. */
    private val content: SettingsRows,
    private val host: SettingsHost,
) {
    private val sectionSelections = HashMap<SettingsSection, ListSelection>()   // each section's row, remembered across visits
    private var settingsMenuSelection = ListSelection(0, 0)

    /** [sel] is [section]'s row on its next visit. */
    fun rememberSection(section: SettingsSection, sel: ListSelection) { sectionSelections[section] = sel }

    /** [section]'s next visit starts on its first row. */
    fun forgetSection(section: SettingsSection) { sectionSelections.remove(section) }

    /** [sel] is the section menu's row on its next show. */
    fun rememberSettingsMenu(sel: ListSelection) { settingsMenuSelection = sel }
    var settingsSplit = false   // the UI draws Settings as two panes ([onSettingsSplit])
        private set

    /** A pick made from Library returns there after its rescan: keeps the row and names the page. */
    fun rememberLibraryPage(): SettingsSection? {
        val s = screen.value as? Screen.Settings ?: return null
        if (!s.section.library) return null
        sectionSelections[s.section] = selection.value
        return s.section
    }
    private val _chooser = MutableStateFlow<ValueChooser?>(null)

    /**
     * A value row's picker ([com.nxredux.mobile.ui.nx.NxSettingPicker]): every value, the current one marked; a pick
     * applies it ([chooseValue]), B or a tap outside closes it ([closeChooser]).
     */
    val chooser: StateFlow<ValueChooser?> = _chooser.asStateFlow()
    private var chooserApply: ((Int) -> Unit)? = null

    /** The chooser's value [index] picked: it closes, then the value applies (unchanged when it was already the one). */
    fun chooseValue(index: Int) {
        val c = _chooser.value ?: return
        val apply = chooserApply
        closeChooser()
        if (index in c.labels.indices) apply?.invoke(index)
    }

    fun closeChooser() { _chooser.value = null; chooserApply = null }

    /** The chooser takes the pad while open: UP / DOWN move (wrapping), A picks, B closes. */
    private fun onChooserButton(c: ValueChooser, button: NxButton) {
        when (button) {
            NxButton.UP, NxButton.DOWN -> _chooser.value = c.copy(selected = (c.selected + if (button == NxButton.UP) -1 else 1).mod(c.labels.size))
            NxButton.A -> chooseValue(c.selected)
            NxButton.B, NxButton.MENU -> closeChooser()
            else -> Unit
        }
    }

    /** A value row's picker ([ValueChooser]) titled [title]: [labels], [current] under the cursor (-1: none); [apply] takes a pick. */
    fun openPicker(title: String, labels: List<String>, current: Int, apply: (Int) -> Unit) {
        _chooser.value = ValueChooser(title, labels, current.coerceAtLeast(0), current = current)
        chooserApply = apply
    }

    /**
     * Settings row [row] set to its choice [index] ([Screen.Settings.choices]), selecting it: the value as LEFT / RIGHT
     * would step it there, with the same side effects ([SettingValue.changeTo]); nothing when it is already the one or
     * the row is dimmed. Use as home screen asks Android, as A does.
     */
    fun chooseSetting(row: Int, index: Int) {
        val s = screen.value as? Screen.Settings ?: return
        val r = s.rows.getOrNull(row)?.takeIf { it.enabled } ?: return
        host.select(row)
        if (r.kind == SettingsKind.MIC_ACCESS) { deps.micAccess?.request(); return }   // the answer follows on resume
        if (r.kind == SettingsKind.ALL_FILES) { deps.allFilesAccess?.openSettings(); return }   // Android's page; the switch follows on resume
        if (r.kind == SettingsKind.HOME_SCREEN) {
            deps.launcher?.takeIf { (index == 1) != it.isHome() }?.let { it.setHome(index == 1); refreshSettings() }
            return
        }
        content.settingValue(r)?.changeTo(index)
    }

    /** Settings row [row]'s picker ([ValueChooser]): every value, the current one under the cursor; a pick sets it ([chooseSetting]). */
    fun openSettingPicker(row: Int) {
        val s = screen.value as? Screen.Settings ?: return
        if (s.rows.getOrNull(row)?.enabled != true) return
        val c = s.choices.getOrNull(row)?.takeIf { it.labels.size >= 2 } ?: return
        host.select(row)
        val label = s.rows[row].label
        // By its label: a refresh while the picker is open can move the rows (a dependent row shown or hidden).
        openPicker(label, c.labels, c.index) { i ->
            ((screen.value as? Screen.Settings)?.rows?.let { rows -> row.takeIf { rows.getOrNull(it)?.label == label } ?: rows.indexOfFirst { it.label == label } })
                ?.takeIf { it >= 0 }?.let { chooseSetting(it, i) }
        }
    }
    private val _settingInfo = MutableStateFlow<SettingInfoPopup?>(null)

    /** A Settings row's full description over the page (its info icon, or X); A, B, X or a tap close it, UP / DOWN scroll it. */
    val settingInfo: StateFlow<SettingInfoPopup?> = _settingInfo.asStateFlow()
    private val _settingInfoTruncated = MutableStateFlow<String?>(null)

    /** The selected Settings row's description the UI reported cut off on its row (keyed by its text): X and its hint read it. */
    val settingInfoTruncated: StateFlow<String?> = _settingInfoTruncated.asStateFlow()

    /** The UI laid out the selected row's description [info] and it did ([truncated]) or did not fit. */
    fun onSettingInfoTruncated(info: String, truncated: Boolean) {
        _settingInfoTruncated.value = if (truncated) info else _settingInfoTruncated.value.takeIf { it != info }
    }

    /** Row [row]'s touch row as the page draws it ([settingsTouchRow], [emulatorTouchRow]); null off those pages. */
    fun settingTouchRow(row: Int): NxSettingRow? = when (val s = screen.value) {
        is Screen.Settings -> s.rows.getOrNull(row)?.let { settingsTouchRow(it, s.choices.getOrNull(row), s.section) }
        is Screen.EmulatorOptions -> s.rows.getOrNull(row)?.takeIf { it.selectable }?.let(::emulatorTouchRow)
        is Screen.RaSettings -> s.rows.getOrNull(row)?.takeIf { it.selectable }?.let(::raSettingsTouchRow)
        is Screen.ArtworkSettings -> s.rows.getOrNull(row)?.takeIf { it.selectable }?.let(::artworkSettingTouchRow)
        is Screen.Onboarding -> s.touchRows?.getOrNull(row)
        else -> null
    }

    /**
     * The pad on a page of setting rows ([rowEditKey]). A on a row of segments, swatches or a stepped value
     * ([NxPadA.EDIT]) starts changing it: then LEFT / RIGHT step it (the page's own LEFT / RIGHT), only A or B stop (UP / DOWN
     * do nothing meanwhile). A switch's A flips it and a picker's opens it (the page's own A). Until A, LEFT / RIGHT never change a
     * value: drawn beside another page ([rowEditTwoPane]) they go between pages (LEFT as B; RIGHT opens a `›` row, as A),
     * on one page they do nothing on a value row. Returns the press the page hears ([button] itself, or LEFT's B and
     * RIGHT's A); null when it is taken here.
     */
    fun onRowEditButton(s: Screen, button: NxButton): NxButton? {
        val key = rowEditKey(s) ?: return button
        if (rowEditBlocked(s)) return button
        val i = selection.value.index
        if (rowEdit.value == RowEdit(key, i)) return when (button) {
            NxButton.A, NxButton.B -> { rowEdit.value = null; null }
            NxButton.UP, NxButton.DOWN -> null   // only A or B end the change
            // LEFT / RIGHT: the page steps the value, while the row still steps (a refresh can leave another row here).
            NxButton.LEFT, NxButton.RIGHT -> if (settingTouchRow(i)?.padA == NxPadA.EDIT) button else { rowEdit.value = null; null }
            else -> button   // X: its info
        }
        rowEdit.value = null
        if (button != NxButton.A && button != NxButton.LEFT && button != NxButton.RIGHT) return button
        val row = settingTouchRow(i)
        if (button == NxButton.A) return if (row?.padA == NxPadA.EDIT) { rowEdit.value = RowEdit(key, i); null } else button
        return when {
            !rowEditTwoPane(s, settingsSplit) -> if (row != null && row.padA != NxPadA.NONE) null else button
            button == NxButton.LEFT -> NxButton.B
            // A `›` row has no values (its A opens), so its A never starts an edit here.
            row?.opens == true -> NxButton.A
            else -> null
        }
    }

    /** Whether X opens the selected Settings row's info: its line is cut off on the row, or a fuller text is behind it. */
    fun selectedSettingShowsInfo(): Boolean {
        val r = settingTouchRow(selection.value.index) ?: return false
        return nxShowsInfo(r, _settingInfoTruncated.value)
    }

    /** Shows Settings row [row]'s full description ([fullInfo]), selecting it; nothing for a row without one. */
    fun showSettingInfo(row: Int) {
        val r = settingTouchRow(row) ?: return
        if (r.fullInfo.isBlank()) return
        host.select(row)
        _settingInfo.value = SettingInfoPopup(r.label, r.fullInfo)
    }

    fun closeSettingInfo() { _settingInfo.value = null }

    /** The info popup takes the pad while open: A, B and X close it, UP / DOWN scroll it. */
    private fun onSettingInfoButton(p: SettingInfoPopup, button: NxButton) {
        when (button) {
            NxButton.A, NxButton.B, NxButton.X, NxButton.MENU -> closeSettingInfo()
            NxButton.UP, NxButton.DOWN -> _settingInfo.value = p.copy(scrollSeq = p.scrollSeq + 1, scrollDir = if (button == NxButton.UP) -1 else 1)
            else -> Unit
        }
    }

    /** Tools -> Settings: the section menu, on the section last opened. */
    fun openSettingsMenu() {
        if (!host.kidsToolsAllowed()) return   // Kids Mode: Settings only for a parent
        showSettingsMenu()
    }

    /** The Settings root's categories on this platform ([settingsCategories]); the two-pane left pane lists the same. */
    internal fun settingsSections(): List<SettingsSection> = settingsCategories(secondScreen = host.secondConnected(), kids = kidsAvailable)

    fun showSettingsMenu() {
        val sections = settingsSections()   // sub-pages open from their section
        screen.value = Screen.SettingsMenu(sections)
        selection.value = settingsMenuSelection.clampedTo(sections.size)
    }

    fun openSettings(section: SettingsSection) {
        if (!host.kidsToolsAllowed()) return   // Kids Mode: Settings only for a parent
        when (screen.value) {
            is Screen.Systems, is Screen.Games -> host.rememberMenuSelection()   // the main menu's tab (a game list's: nothing)
            is Screen.SettingsMenu -> settingsMenuSelection = selection.value
            else -> Unit
        }
        val page = settingsPage(section)
        screen.value = page
        selection.value = selectableOn(page, sectionSelections[section] ?: ListSelection(0, 0))
        if (section == SettingsSection.LIBRARY) host.refreshInstalled()   // the Android games count: the cached one until it lands
    }

    /** Opens [to] from [from], keeping [from]'s highlighted row for the return. */
    fun openSubPage(from: Screen.Settings, to: SettingsSection) {
        sectionSelections[from.section] = selection.value
        openSettings(to)
    }

    /**
     * The UI reports whether Settings is drawn as two panes ([settingsSplit] of the window). The screen and selection do
     * not change: the Settings root is the left pane and its pages the right, so a rotation keeps the page and row.
     */
    fun onSettingsSplit(split: Boolean) { settingsSplit = split }

    /**
     * A tap on the section list's [index]: one tap opens that section. From a right-pane page the pane's own back stack
     * unwinds as B would (each page keeping its row; a Library reload or rescan lands on the root by itself), then the
     * tapped section opens.
     */
    fun settingsCategoryTap(index: Int) {
        if (host.loaderActive()) return
        if ((screen.value as? Screen.Settings)?.let(::rowEditBlocked) == true) return   // a dialog answers first
        // One tap opens the section, from the root or from another section's page.
        if (screen.value is Screen.SettingsMenu) {
            host.select(index)
            if (!host.minimalPending()) openHighlightedSection()
            return
        }
        if (settingsPane(screen.value) != SettingsPane.RIGHT) return   // a stale tap from a page drawn whole: the root's row stays
        val count = settingsSections().size
        settingsMenuSelection = ListSelection(index, count).clampedTo(count)
        repeat(SETTINGS_MAX_DEPTH) {
            if (host.loaderActive()) return
            if (settingsPane(screen.value) != SettingsPane.RIGHT) {
                if (screen.value is Screen.SettingsMenu) { host.select(index); if (!host.minimalPending()) openHighlightedSection() }
                return
            }
            host.back()
        }
    }

    /** The section menu's highlighted section opens; the caller has checked that input is not waiting. */
    fun openHighlightedSection() {
        (screen.value as? Screen.SettingsMenu)?.sections?.getOrNull(selection.value.index)?.let(::openSettings)
    }

    /**
     * A tap on [row] of the unfocused right pane: opens the highlighted category, focused on that row. A one-tap list
     * ([com.nxredux.mobile.ui.nx.nxTap]) calls this twice: the second call, on the page it opened, acts on that row (A).
     */
    fun settingsPreviewTap(row: Int) {
        if (host.loaderActive()) return
        if (screen.value is Screen.Settings && row == selection.value.index) { host.openSelected(); return }
        val s = screen.value as? Screen.SettingsMenu ?: return
        val section = s.sections.getOrNull(selection.value.index) ?: return
        openSettings(section)
        host.select(row)
    }

    /** [section]'s page as it stands now; [confirm]: the remove dialog over it. */
    fun settingsPage(section: SettingsSection, confirm: ExtraFolder? = null): Screen.Settings {
        val rows = content.settingsRows(section)
        return Screen.Settings(section, rows, confirm, content.settingsDetails(section), null, content.settingsBanner(section), rows.map(::settingChoices))
    }

    /** [row]'s values for its touch control: its [settingValue]'s labels and current one; Use as home screen's and All files access's Off / On. */
    fun settingChoices(row: SettingsRow): SettingChoices? {
        if (row.kind == SettingsKind.HOME_SCREEN) return deps.launcher?.let { SettingChoices(ON_OFF, if (it.isHome()) 1 else 0) }
        if (row.kind == SettingsKind.ALL_FILES || row.kind == SettingsKind.MIC_ACCESS) return SettingChoices(ON_OFF, if (row.secondary == "On") 1 else 0)   // as granted when the row was built
        val v = content.settingValue(row) ?: return null
        return v.labels?.let { SettingChoices(it, v.index) }
    }

    /** Shows [section]'s page on its first row of [kind] (the first row when there is none). */
    fun showSettingsOn(section: SettingsSection, kind: SettingsKind) {
        val page = settingsPage(section)
        screen.value = page
        selection.value = selectableOn(page, ListSelection(page.rows.indexOfFirst { it.kind == kind }.coerceAtLeast(0), page.rows.size))
    }

    /** [sel] on [page], clamped and moved off a group label or gap to the next row that takes it (else the one before). */
    fun selectableOn(page: Screen.Settings, sel: ListSelection): ListSelection {
        val rows = page.rows
        val at = sel.clampedTo(rows.size)
        if (rows.getOrNull(at.index)?.selectable != false) return at
        val i = (at.index until rows.size).firstOrNull { rows[it].selectable } ?: (at.index downTo 0).firstOrNull { rows[it].selectable } ?: at.index
        return at.copy(index = i)
    }

    /** One selectable row up ([delta] -1) or down from [sel] on [rows], wrapping past group labels and gaps. */
    fun settingsStep(rows: List<SettingsRow>, sel: ListSelection, delta: Int): ListSelection =
        sel.step(delta) { rows.getOrNull(it)?.selectable != false }

    /**
     * A page's "Reset to defaults" (Shortcuts' Clear all, System buttons' Reset), once confirmed: the page's own options
     * back to their defaults. Layouts' tab styles and orientations are unset, so [MenuStyles.styleOf] and
     * [MenuStyles.orientationOf] give theirs. The page is republished like any cycled row's, the highlight kept on the
     * reset row, which the orientation rows coming or going may have moved.
     */
    private fun resetToDefaults(section: SettingsSection) {
        val s = deps.settings
        if (section == SettingsSection.SHORTCUTS) {
            host.clearShortcuts()   // Clear all: written with the rest when the page closes
        } else if (section == SettingsSection.TURBO) {
            host.resetTurbo()
        } else if (section == SettingsSection.SYSTEM_BUTTONS) {
            host.resetSystemButtons()
        } else if (section == SettingsSection.APPEARANCE) {
            if (!content.controllerConnected) {   // the pad's rows hidden: a reset leaves what the page doesn't show
                s.padSkin = true
                s.padTheme = PadTheme.DEFAULT
                s.skinTweaks = ""
                s.overlayTweaks = ""
            }
            s.accent = AccentPreset.DEFAULT
            s.secondaryAccent = SecondaryAccent.DEFAULT
            s.unselectedArt = UnselectedArt.DEFAULT
        } else if (section == SettingsSection.MAIN_MENU) {
            s.appIconStyle = AppIconStyle.DEFAULT
            s.menuStyles = emptyMap()
            s.menuOrientations = emptyMap()
            s.gameListStyle = MenuStyles.DEFAULT_GAME_LIST_STYLE
            s.gameListOrientation = MenuStyles.DEFAULT_ORIENTATION
            s.gameListVerticalAlignment = VerticalListAlignment.DEFAULT; s.homeCarouselAlignment = VerticalListAlignment.DEFAULT
            s.showHomeTab = MenuStyles.DEFAULT_TAB_SHOWN; s.showConsolesTab = MenuStyles.DEFAULT_TAB_SHOWN; s.showGamesTab = MenuStyles.DEFAULT_TAB_SHOWN
            s.showCollectionsTab = MenuStyles.DEFAULT_TAB_SHOWN; s.showToolsTab = MenuStyles.DEFAULT_TAB_SHOWN
            if (s.showWidgetsPage) deps.widgets?.setListening(false)
            s.showWidgetsPage = false   // the widgets stay stored: turned on again, the page comes back as it was
            s.lockWidgets = false
            s.showNewShelf = true; s.showNotStartedShelf = true; s.showMostPlayedShelf = true; s.showPickUpShelf = true
            s.showNetplayHint = true
            s.consoleArt = ConsoleArt.DEFAULT; s.gameListArt = GameListArt.DEFAULT; s.homeListArt = GameListArt.DEFAULT; s.homeGridArt = GridArt.DEFAULT; s.homeCarouselArt = CarouselArt.DEFAULT; s.homeCarouselBackdrop = true; s.carouselArt = CarouselArt.DEFAULT; s.gameListGridArt = GridArt.DEFAULT; s.gameListBackdrop = true
            host.syncArtLayout()
            s.menuButtonHints = MenuStyles.DEFAULT_BUTTON_HINTS
            s.menuTabWords = MenuStyles.DEFAULT_TAB_WORDS
            s.menuTabName = true
            s.infoHidden = emptySet()
            s.titleHidden = InfoToggles.DEFAULT_TITLE_HIDDEN
            s.menuRecentIcon = true; s.menuSearchIcon = true
            s.menuHomeStats = MenuStyles.DEFAULT_HOME_STATS
            s.gameListLayoutOptions = true
            s.gameListAchievementsPanel = true
            s.switcherLayout = SwitcherLayout.DEFAULT
            // As the single rows do: Home's rows follow its style and shelves.
            host.rebuildHomeTab()
        } else if (section == SettingsSection.CONTROLS) {
            s.padVibration = PadVibration.DEFAULT
            s.gameRumble = GameRumble.DEFAULT
        }
        showSettingsOn(section, SettingsKind.RESET_DEFAULTS)
    }

    /** Rebuilds the open page's rows in place (selection clamped). */
    fun refreshSettings(confirm: ExtraFolder? = null) {
        host.syncArtLayout()
        val old = screen.value as? Screen.Settings
        val section = old?.section ?: SettingsSection.LIBRARY
        val page = settingsPage(section, confirm)
        screen.value = page
        // The selected row moved (a row above it came or went, as Game lists' art row as its layout steps): the highlight follows it.
        val sel = selection.value
        val moved = old?.rows?.getOrNull(sel.index)?.takeIf { old.section == section }?.let { was ->
            page.rows.indices.filter { sameSettingsRow(page.rows[it], was) }.singleOrNull()
        }
        selection.value = selectableOn(page, if (moved != null && moved != sel.index) sel.copy(index = moved) else sel)
        followRowEdit(section, sel.index, moved)
    }

    /**
     * Page [key] rebuilt with the selection's row, at [from] before, now at [to] (null: gone, or no longer found once): the
     * row being changed goes with it, or the change ends rather than land on another row.
     */
    fun followRowEdit(key: Any?, from: Int, to: Int?) {
        rowEdit.value?.takeIf { it.key == key }?.let { e ->
            rowEdit.value = if (e.index == from && to != null) e.copy(index = to) else null
        }
    }

    /** Whether [a] and [b] are the same Settings row across a refresh: its kind and what it is for, not its value or label. */
    private fun sameSettingsRow(a: SettingsRow, b: SettingsRow): Boolean =
        a.kind == b.kind && a.category == b.category && a.shelf == b.shelf && a.hint == b.hint && a.consoleId == b.consoleId &&
            a.shortcut == b.shortcut && a.touchSlot == b.touchSlot && a.systemRole == b.systemRole && a.landscape == b.landscape && a.extra?.id == b.extra?.id && a.gpuDriver == b.gpuDriver

    /** The confirmed reset of [page]'s selected row: Reset to defaults (Shortcuts' Clear all) or Button layout's Reset console. */
    fun runSettingsReset(page: Screen.Settings) {
        when (page.rows.getOrNull(selection.value.index)?.kind) {
            SettingsKind.RESET_DEFAULTS -> resetToDefaults(page.section)
            SettingsKind.BUTTON_LAYOUT_RESET -> content.resetButtonLayoutConsole()
            SettingsKind.CLEAR_DOWNLOAD_PLAY -> { deps.downloadPlayData?.clear(); refreshSettings() }
            else -> Unit
        }
    }

    /** A press while the chooser or the info popup is open: theirs, and true. False with neither open. */
    fun onPopupButton(button: NxButton): Boolean {
        _chooser.value?.let { onChooserButton(it, button); return true }
        _settingInfo.value?.let { onSettingInfoButton(it, button); return true }
        return false
    }

    /** Back with the chooser or the info popup open: it closes, and true. False with neither open. */
    fun closePopup(): Boolean {
        if (_chooser.value != null) { closeChooser(); return true }
        if (_settingInfo.value != null) { closeSettingInfo(); return true }
        return false
    }

    /** Settings sections and the section menu: UP/DOWN move, A opens or acts, B goes back. */
    fun onSettingsButton(s: Screen, button: NxButton) {
        (s as? Screen.Settings)?.takeIf { it.nameDraft != null }?.let { page ->
            when (button) {
                // An emptied name goes back to the device's; the device's own name left as it was shown is not saved, so
                // the name keeps following the device.
                NxButton.A -> {
                    val typed = PlayerName.clean(page.nameDraft)
                    if (typed != PlayerName.resolve(deps.settings.playerName, deps.deviceName())) deps.settings.playerName = typed
                    screen.value = page.copy(nameDraft = null)
                    refreshSettings()
                }
                NxButton.B -> screen.value = page.copy(nameDraft = null)
                else -> Unit
            }
            return
        }
        (s as? Screen.Settings)?.takeIf { it.confirmReset }?.let { page ->
            when (button) {
                NxButton.A -> { screen.value = page.copy(confirmReset = false); runSettingsReset(page) }
                NxButton.B -> screen.value = page.copy(confirmReset = false)
                else -> Unit
            }
            return
        }
        (s as? Screen.Settings)?.confirmDriver?.let { driver ->
            when (button) {
                NxButton.A -> content.removeGpuDriver(driver)
                NxButton.B -> screen.value = s.copy(confirmDriver = null)
                else -> Unit
            }
            return
        }
        (s as? Screen.Settings)?.confirmRemove?.let { extra ->
            when (button) {
                NxButton.A -> host.removeExtra(extra)
                NxButton.B -> refreshSettings()
                else -> Unit
            }
            return
        }
        when (button) {
            // Past System's group labels and gaps.
            NxButton.UP, NxButton.DOWN -> selection.value = if (s is Screen.Settings) settingsStep(s.rows, selection.value, if (button == NxButton.UP) -1 else 1)
                else if (button == NxButton.UP) selection.value.up() else selection.value.down()
            NxButton.A -> host.openSelected()
            NxButton.B -> host.back()
            NxButton.X -> (s as? Screen.Settings)?.rows?.getOrNull(selection.value.index)?.let { row ->
                if (row.kind == SettingsKind.SHORTCUT_BIND) row.shortcut?.let { host.setShortcut(it, null) }   // back to None
                else if (selectedSettingShowsInfo()) showSettingInfo(selection.value.index)
            }
            // A value row being changed ([onRowEditButton], after A) steps on LEFT/RIGHT; a default emulator steps through
            // its console's tags.
            NxButton.LEFT, NxButton.RIGHT -> if (s is Screen.SettingsMenu) {
                // Two panes: RIGHT on a category moves into its page, like A. One page has no pane to go to.
                if (settingsSplit && button == NxButton.RIGHT) host.openSelected()
            } else (s as? Screen.Settings)?.rows?.getOrNull(selection.value.index)?.let { row ->
                if (row.enabled) content.settingValue(row)?.change(if (button == NxButton.LEFT) -1 else 1)   // a dimmed row (one tag) stays
            }
            else -> Unit
        }
    }
}

/**
 * The deepest a Settings right pane goes below its category (Library -> Emulator Settings -> consoles -> options), with
 * room to spare.
 */
private const val SETTINGS_MAX_DEPTH = 6
