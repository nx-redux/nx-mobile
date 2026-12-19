package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.nxredux.mobile.options.CoreOptionFilter
import com.nxredux.mobile.options.TurboOptions
import com.nxredux.mobile.runner.ButtonMapCapture
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.shortcuts.ShortcutCapture
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.NxScreenScaffold
import com.nxredux.mobile.ui.nx.NX_EDIT_HINTS
import com.nxredux.mobile.ui.nx.valueHints
import com.nxredux.mobile.ui.nx.NxSettingEvent
import com.nxredux.mobile.ui.nx.NxSettingRow
import com.nxredux.mobile.ui.nx.NxSettingsPage

private val LIST_HINTS = listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Select"))

/**
 * Settings -> Emulation -> Default settings: one row per core, its tags as the secondary text. [split]: the Settings rows
 * block (on the wide stage beside Emulation, or narrow after it), titled "Default settings"; a whole page keeps "Emulator Settings".
 */
@Composable
fun EmulatorListScreen(
    screen: Screen.EmulatorList, selectedIndex: Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier, onHint: ((NxButton) -> Unit)? = null,
    split: Boolean = false,
) {
    NxScreenScaffold(
        rows = remember(screen.rows) { screen.rows.map { NxRow(it.emulator, secondary = emulatorListTags(it)) } },   // not per d-pad move
        selectedIndex = selectedIndex, showArt = false,
        hints = LIST_HINTS, onSelect = onSelect, onOpen = onOpen, onHint = onHint, title = emulatorListTitle(split), modifier = modifier,
    )
}

/** A core row's tags as the handheld names them, each once ("GPGX" for Genesis Plus GX on every Sega console). */
internal fun emulatorListTags(row: EmulatorListRow): String = row.tags.map(CoreRegistry::handheldTag).distinct().joinToString(" · ")

/** The core list's title: "Default settings" in the two-pane right pane (under Emulation on the left), else "Emulator Settings". */
internal fun emulatorListTitle(split: Boolean): String = if (split) "Default settings" else "Emulator Settings"

/** The console picker of a core serving several tags. */
@Composable
fun EmulatorConsolesScreen(
    screen: Screen.EmulatorConsoles, selectedIndex: Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier, onHint: ((NxButton) -> Unit)? = null,
) {
    NxScreenScaffold(
        rows = screen.tags.map { NxRow(CoreRegistry.consoleOf(it)?.displayName ?: it, secondary = CoreRegistry.handheldTag(it)) },
        selectedIndex = selectedIndex, showArt = false,
        hints = LIST_HINTS, onSelect = onSelect, onOpen = onOpen, onHint = onHint, title = screen.emulator, modifier = modifier,
    )
}

/**
 * One tag's (or game's) settings: Display, Controls, Gameplay, Multiplayer and Audio, then Emulator (the core's), then
 * the app's own rows the page hosts (mGBA's Cable Link), as touch rows ([emulatorTouchRow], the in-game
 * menu's options); LEFT/RIGHT change a value, written at once. [onSetting] takes the controls' and info icons' taps.
 */
@Composable
fun EmulatorOptionsScreen(
    screen: Screen.EmulatorOptions, selectedIndex: Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier, onHint: ((NxButton) -> Unit)? = null,
    onSetting: (NxSettingEvent) -> Unit = {}, onTruncated: (String, Boolean) -> Unit = { _, _ -> },
    truncated: String? = null,   // the selected row's description the UI reported cut off ([AppState.settingInfoTruncated])
    editing: Int = -1,   // the row the pad is changing ([AppState.rowEdit]); -1 none
    dialog: Boolean = true,   // draws Reset to defaults' question itself (the two-pane Settings draws it over its stage)
) {
    val rows = remember(screen.rows, editing) {   // not per d-pad move
        screen.rows.mapIndexed { i, r -> emulatorTouchRow(r).let { if (i == editing) it.copy(editing = true) else it } }
    }
    Box(modifier.fillMaxSize()) {
        NxSettingsPage(
            emulatorOptionsTitle(screen), rows, selectedIndex,
            hints = if (editing >= 0) NX_EDIT_HINTS
                else emulatorOptionsHints(screen.rows.getOrNull(selectedIndex), rows.getOrNull(selectedIndex), truncated),
            onSelect = { i -> if (screen.rows.getOrNull(i)?.selectable == true) onSelect(i) },   // headers and notices take no tap
            onOpen = { i -> if (screen.rows.getOrNull(i)?.selectable == true) onOpen(i) },
            onEvent = { e -> if (screen.rows.getOrNull(e.row)?.selectable == true) onSetting(e) },
            onHint = onHint,
            onTruncated = onTruncated,
        )
        if (dialog && screen.confirmReset) SettingsResetDialog(EMULATOR_RESET_ASK, onHint)
    }
}

internal val NxSettingEvent.row: Int get() = when (this) {
    is NxSettingEvent.Choose -> row
    is NxSettingEvent.OpenPicker -> row
    is NxSettingEvent.Info -> row
}

/**
 * An Emulator Settings / Game Settings row as a touch row: a console row its brief line (none: compact)
 * and values, a core option compact with its visible values; the full text (a core's own description) behind the info
 * icon. A category `›`; a group label grey, the gap empty, a notice its text; a hosted Settings row as Settings draws it.
 */
internal fun emulatorTouchRow(row: EmulatorRow): NxSettingRow = when (row) {
    is EmulatorRow.Header -> NxSettingRow(row.label, section = true)
    EmulatorRow.UseEmulatorSettings -> NxSettingRow("Use emulator settings", info = USE_EMULATOR_SETTINGS_INFO, detail = USE_EMULATOR_SETTINGS_DETAIL)
    EmulatorRow.ResetDefaults -> NxSettingRow(RESET_DEFAULTS_LABEL, info = EMULATOR_RESET_INFO, detail = EMULATOR_RESET_DETAIL)
    is EmulatorRow.Console -> row.row.option.let { o ->
        val note = row.row.disabledNote
        if (note != null) NxSettingRow(o.label, info = note, enabled = false)
        else NxSettingRow(
            o.label, info = o.brief, detail = o.info,
            choices = o.values.map(o::labelOf), index = o.values.indexOf(row.row.value),
        )
    }
    is EmulatorRow.Core -> row.option.let { o ->
        val visible = CoreOptionFilter.visibleValues(o)
        NxSettingRow(
            CoreOptionFilter.rowLabel(o, row.inCategory), detail = o.info,
            choices = visible.map { v -> CoreOptionFilter.valueLabel(o.copy(value = v)) }, index = visible.indexOf(o.value),
        )
    }
    is EmulatorRow.Category -> NxSettingRow(row.label, opens = true)
    is EmulatorRow.Notice -> NxSettingRow(row.text)
    EmulatorRow.Gap -> NxSettingRow("", spacer = true)
    is EmulatorRow.App -> settingsTouchRow(row.row, row.choices, SettingsSection.EMULATORS)
    EmulatorRow.ButtonMapping -> NxSettingRow(ButtonMapCapture.LABEL, opens = true)
    is EmulatorRow.MapBind ->
        if (row.locked) NxSettingRow(row.label, value = row.key.label, enabled = false)
        else if (row.waiting) NxSettingRow(row.label, info = row.waitLine, value = SHORTCUT_PROMPT)
        else NxSettingRow(row.label, value = row.key.label)
    is EmulatorRow.MapCombo -> NxSettingRow(row.label, value = row.keys, enabled = false)
    EmulatorRow.ResetButtonMap -> NxSettingRow(ButtonMapCapture.RESET_LABEL)
    EmulatorRow.Turbo -> NxSettingRow(TurboOptions.LABEL, opens = true)
    is EmulatorRow.TurboBind -> when {
        row.waiting -> NxSettingRow(row.action.label, info = ShortcutCapture.CAPTURE_LINE, value = SHORTCUT_PROMPT)
        row.blockedNote != null -> NxSettingRow(row.action.label, info = row.blockedNote, value = ShortcutCapture.UNAVAILABLE)
        else -> NxSettingRow(row.action.label, value = inherited(row.value, row.inherited))
    }
    // The picker shows [NxSettingRow.value] with no current choice: the value with its default mark.
    is EmulatorRow.TurboValue -> row.option.let { o ->
        NxSettingRow(o.label, info = o.brief, detail = o.info, choices = o.values.map(o::labelOf), value = inherited(o.labelOf(row.value), row.inherited))
    }
}

/** A Turbo list's [value], marked while [inherited] from Controls → Shortcuts or Turbo. */
private fun inherited(value: String, inherited: Boolean) = if (inherited) value + ShortcutCapture.DEFAULT_SUFFIX else value

/** Reset to defaults' line on the emulator's page (as every Settings page's) and its fuller text. */
internal const val EMULATOR_RESET_INFO = "Resets every setting on this page"
internal const val EMULATOR_RESET_DETAIL = "Put this console's settings, its in-game shortcuts and its button mapping back to their defaults; games with their own settings keep them"

/** Reset to defaults' question on the emulator's page ([Screen.EmulatorOptions.confirmReset]). */
internal val EMULATOR_RESET_ASK = SettingsResetAsk(
    "Reset to defaults?", "Every setting saved for this console, its in-game shortcuts and button mapping included, goes back to its default. Games with their own settings keep them.", "Reset",
)

/** Use emulator settings' line (what A does) and its fuller text. */
internal const val USE_EMULATOR_SETTINGS_INFO = "Deletes this game's own settings"
internal const val USE_EMULATOR_SETTINGS_DETAIL = "Delete this game's settings, so it follows the emulator's again"

/**
 * "<emulator> — <console> (<TAG>)", or the game's name for Game Settings; an open category is appended. Button Mapping
 * belongs to the console or the game, not the emulator, so its title leaves the emulator out and fits beside the logo.
 */
internal fun emulatorOptionsTitle(s: Screen.EmulatorOptions): String {
    val p = s.page
    val console = "${CoreRegistry.consoleOf(p.tag)?.displayName ?: p.tag} (${CoreRegistry.handheldTag(p.tag)})"
    if (s.buttonMapping) return "${s.game?.game?.shownName ?: console} › ${ButtonMapCapture.LABEL}"
    if (s.turbo) return "${s.game?.game?.shownName ?: console} › ${TurboOptions.LABEL}"
    val base = s.game?.game?.shownName ?: "${p.emulator} — $console"
    val category = s.category?.let { key -> p.core.orEmpty().firstOrNull { it.category == key }?.categoryLabel?.ifEmpty { null } ?: key }
    return if (category == null) base else "$base › $category"
}

/**
 * The page's hints for [row]: on a value row, with its touch row ([touch]), A's Toggle on a switch, Choose on a picker or
 * Change on segments ([padAHint]); X Info while its description is cut off ([truncated]) or says more.
 */
internal fun emulatorOptionsHints(row: EmulatorRow?, touch: NxSettingRow? = null, truncated: String? = null): List<Hint> {
    val info = touch != null && nxShowsInfo(touch, truncated)
    val x = if (info) listOf(Hint(NxButton.X, "Info")) else emptyList()
    fun valueRow() = listOf(Hint(NxButton.B, "Back")) + (touch?.valueHints ?: listOf(Hint(NxButton.A, "Select"))) + x
    return when (row) {
        is EmulatorRow.Console, is EmulatorRow.Core -> valueRow()
        // A hosted Settings row: a value row hints as a console row; Clear link ROM cache A Select, as on Settings.
        is EmulatorRow.App -> if (touch != null && touch.choices.size >= 2) valueRow() else LIST_HINTS + x
        is EmulatorRow.Category, EmulatorRow.UseEmulatorSettings, EmulatorRow.ResetDefaults, EmulatorRow.ButtonMapping, EmulatorRow.ResetButtonMap, EmulatorRow.Turbo -> LIST_HINTS + x
        // Waiting, the pad's B binds and the row's line says Back cancels, so no hints.
        is EmulatorRow.MapBind -> if (row.waiting) emptyList() else if (row.locked) listOf(Hint(NxButton.B, "Back")) else listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Bind"))
        // Waiting, B cancels; else X None here, Y back to Controls → Shortcuts or Turbo.
        is EmulatorRow.TurboBind -> if (row.waiting) listOf(Hint(NxButton.B, "Cancel"))
            else listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Bind"), Hint(NxButton.X, "None"), Hint(NxButton.Y, "Default"))
        is EmulatorRow.TurboValue -> valueRow() + Hint(NxButton.Y, "Default")
        else -> listOf(Hint(NxButton.B, "Back"))
    }
}
