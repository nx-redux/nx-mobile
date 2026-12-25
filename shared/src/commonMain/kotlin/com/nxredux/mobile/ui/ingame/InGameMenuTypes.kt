package com.nxredux.mobile.ui.ingame

import com.nxredux.mobile.options.ConsoleSettings
import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.options.OptionGroup
import com.nxredux.mobile.options.TurboValues
import com.nxredux.mobile.runner.ButtonMap
import com.nxredux.mobile.shortcuts.ShortcutOverrides
import com.nxredux.mobile.ui.components.NxDescribedRow
import com.nxredux.mobile.ui.components.NxSettingControl
import com.nxredux.mobile.ui.components.control
import com.nxredux.mobile.ui.components.hasMoreInfo
import com.nxredux.mobile.ui.components.nxSettingControl

enum class MenuAction { CONTINUE, QUIT, SAVE_AND_QUIT, QUIT_ONLY, LEAVE_NETPLAY, DISCONNECT_DS, SAVE_FOR_CONSOLE, SAVE_FOR_GAME, RESTORE_DEFAULTS, RESET_SHADER_PARAMS, RESET_BUTTON_MAP, RESET, ASK_RESET, CANCEL, ADJUST_BUTTONS, USE_TOP_SCREEN }
enum class SlotAction { SAVE, LOAD }

/** After the picker word of the shader preset in use. */
const val IN_USE_MARK = "✓"

sealed interface PageKind {
    data object Root : PageKind
    data object Options : PageKind
    /**
     * One [OptionGroup]'s app settings: this console's rows ([ConsoleSettings]) and the frontend rows
     * ([FrontendOptions.table]) in it, saved with Save Changes.
     */
    data class Settings(val group: OptionGroup) : PageKind
    /**
     * This console's or game's shortcut overrides over Controls → Shortcuts ([InGameMenuModel.setShortcuts]): A binds by
     * press, X sets None here, Y goes back to the default; saved with Save Changes like the other rows.
     */
    data object Shortcuts : PageKind
    /**
     * This console's or game's turbo fire ([InGameMenuModel.setTurbo]): the turbo shortcuts as on [Shortcuts] and the
     * turbo values over Controls → Turbo, Y giving a value back to it; saved with Save Changes like the other rows.
     */
    data object Turbo : PageKind
    /**
     * Which physical key does each of the console's buttons ([InGameMenuModel.setButtonMap]): A waits for the key, applied
     * at once; saved with Save Changes like the other rows.
     */
    data object ButtonMapping : PageKind
    data object Shaders : PageKind
    data object ShaderParams : PageKind
    /**
     * The shader picker at [path] ([ShaderBrowse.entries]: "" its top level, a bundled group, one of the user's folders):
     * a row opens the level below it, or uses a preset ([ShaderPick]).
     */
    data class ShaderBrowse(val path: String) : PageKind
    /**
     * A picker row's target, never a page of its own: the preset [value] is used, and its live preview strip
     * ([Adjust] of the preset) comes up over the picker, LEFT / RIGHT stepping through that level's presets.
     */
    data class ShaderPick(val value: String) : PageKind
    /** Live adjust of one visual setting (frontend or shader) over the paused frame (the menu collapses to a strip). */
    data class Adjust(val key: String) : PageKind
    data object CoreOptions : PageKind
    data class Category(val key: String) : PageKind
    data object SaveChanges : PageKind
    /** Quit's choice: Save & Quit (the resume point) or Quit (the last resume point stays), drawn as a dialog ([menuDialog]). */
    data object QuitGame : PageKind
    /** Reset's confirm (reset always asks first): Reset or Cancel, drawn as a dialog over the root ([menuDialog]). */
    data object ResetGame : PageKind
    data object Message : PageKind
}

sealed interface MenuRow : NxDescribedRow {
    val label: String
    override val info: String
    /** The full text the info popup shows when [info] is a short line of it, or none (a compact row); empty: [info] is all. */
    override val detail: String get() = ""
    data class Action(override val label: String, val action: MenuAction, override val info: String = "") : MenuRow
    data class Slot(override val label: String, val action: SlotAction, override val info: String = "") : MenuRow
    data class Submenu(override val label: String, val target: PageKind, override val info: String = "", override val detail: String = "") : MenuRow
    /**
     * [visual]: the setting changes the picture, so A enters adjust mode. [choices]: every value's label, in cycle order
     * (empty when not known); [index]: the current one's, -1 when it is none of them. They pick the row's control
     * ([nxSettingControl]) and let the picker or a segment set a value ([InGameMenuModel.setChoice]).
     */
    data class Option(
        override val label: String,
        val key: String,
        val valueLabel: String,
        override val info: String = "",
        val visual: Boolean = false,
        val choices: List<String> = emptyList(),
        val index: Int = -1,
        override val detail: String = "",
        /** The row opens a list page of its own to choose from (the shader picker), drawn and pressed as a picker row. */
        val opensList: Boolean = false,
        /** False: shown dimmed and takes no change (a Button Mapping key the console keeps, a built-in combo). */
        val enabled: Boolean = true,
    ) : MenuRow
}

/** A shader picker row that uses its preset (A), as opposed to a folder that opens the level below. */
val MenuRow.Submenu.usesPreset: Boolean get() = target is PageKind.ShaderPick

/** The control of [row] ([nxSettingControl] of its choices); a picker for a row with its own list page. */
val MenuRow.Option.control: NxSettingControl get() = if (opensList) NxSettingControl.PICKER else nxSettingControl(choices)

/** A popup over the menu's page, taking the input while it shows. */
sealed interface MenuPopup {
    /** Every value of option row [row] of the top page: [current] the one set (-1 none), [cursor] the d-pad's. */
    data class Picker(val row: Int, val title: String, val choices: List<String>, val current: Int, val cursor: Int) : MenuPopup
    /** A row's full description; [scrollSeq] / [scrollDir] as [MenuPage]'s (UP/DOWN scroll a long one). */
    data class Info(val title: String, val text: String, val scrollSeq: Int = 0, val scrollDir: Int = 0) : MenuPopup
}

/** A touch on an options row or its popup ([InGameMenuModel.optionEvent]). */
sealed interface OptionEvent {
    /** Set row [row]'s value to choice [index] (a segment, the switch). */
    data class Choose(val row: Int, val index: Int) : OptionEvent
    data class OpenPicker(val row: Int) : OptionEvent
    /** The row's info icon. */
    data class Info(val row: Int) : OptionEvent
    /** A value in the open picker. */
    data class Pick(val index: Int) : OptionEvent
    data object ClosePopup : OptionEvent
}

/** A player slot for the Players tab ([InGameMenuModel.setPlayers]): [key] null = Empty; [connected] false = held for [name]. */
data class PlayerSlotRow(val key: String?, val name: String, val connected: Boolean)

/**
 * A connected physical pad, one a player slot can be set to ([benched] ones included: choosing one puts it back in play);
 * [name] already numbered when two share one ([com.nxredux.mobile.runner.PadNames]).
 */
data class PlayerPadRow(val key: String, val name: String, val benched: Boolean = false)

/** One menu screen. [footer] is the page's static text (status line, or the message of a Message page). */
data class MenuPage(
    val kind: PageKind,
    val title: String,
    val rows: List<MenuRow>,
    val selected: Int = 0,
    val footer: String = "",
    /** Plain text an options page shows above its rows (Shortcuts with no controller); not a row, never selected. */
    val intro: String = "",
    /**
     * Message pages only: UP/DOWN ask the UI to scroll the text one step. [scrollSeq] counts the requests (the UI
     * scrolls once per new value), [scrollDir] is the latest one's direction (-1 up, +1 down).
     */
    val scrollSeq: Int = 0,
    val scrollDir: Int = 0,
)

/**
 * [truncatedInfo]: the last info text the UI reported cut off in the list's info area (see [InGameMenuModel.setInfoTruncated]).
 * [panelFocus]: where the controller is in the root's game panel, null on the menu list; [panelTab]: the panel's tab.
 * [panelVersion] counts changes to the panel's other inputs (players, second screen, achievements, header), which the
 * pages do not show, so a host publishing this state on every change still sees a new value.
 * [preview]: the page the root's highlighted row opens, drawn dimmed on the right in place of the game panel: the Options
 * page while the root's Options row is highlighted, else null (the model keeps it current). [achievementDetail]: the id
 * of the achievement the Achievements tab shows in full in place of its list, null for the list.
 */
data class MenuState(
    val stack: List<MenuPage>,
    val slotIndex: Int,
    val truncatedInfo: String? = null,
    val panelFocus: PanelFocus? = null,
    val panelTab: GamePanelTab = GamePanelTab.SHORTCUTS,
    val panelVersion: Int = 0,
    val popup: MenuPopup? = null,
    val preview: MenuPage? = null,
    /**
     * The top page's selected option row is being changed with the pad ([NxPadA.EDIT]): LEFT / RIGHT step it, A or B
     * stop. A move, a tap on another row, a push or a pop ends it.
     */
    val editing: Boolean = false,
    /** Hosted in the dual-screen panel ([InGameMenuModel.inPanel]): a visual row changes in place there, as any other, with no strip. */
    val inPanel: Boolean = false,
    val achievementDetail: Int? = null,
    /** Y on the Achievements tab: hide unlocked (and pending) achievements. */
    val achievementsLockedOnly: Boolean = false,
    /** The open achievement's details: UP/DOWN ask the UI to scroll them one step, counted and aimed as [MenuPage.scrollSeq] and [MenuPage.scrollDir]. */
    val detailScrollSeq: Int = 0,
    val detailScrollDir: Int = 0,
    /**
     * The stack index of a page the second-screen panel opened straight onto (its Shader row's picker): it and the pages
     * over it draw alone, one column, and B on it closes the menu, back to the panel it came from. Null: none.
     */
    val panelEntry: Int? = null,
) {
    val page: MenuPage get() = stack.last()

    /** The selected row's description is cut off on its row: X shows it whole (an options page; the root has none). */
    val selectedInfoTruncated: Boolean
        get() = page.kind != PageKind.Root && page.rows.getOrNull(page.selected)?.info?.let { it.isNotBlank() && it == truncatedInfo } == true

    /** X opens the selected row's info popup: its line is cut off, or it has a fuller detail text ([hasMoreInfo]). */
    val selectedShowsInfo: Boolean
        get() = selectedInfoTruncated || (page.kind != PageKind.Root && page.rows.getOrNull(page.selected)?.hasMoreInfo == true)
}

/**
 * The top page's highlighted row changes the picture live (a visual option, or its preview strip): on dual screen the
 * picture's display lifts its dim meanwhile, so the change shows there as it is made.
 */
fun livePreviewRow(state: MenuState): Boolean {
    val page = state.page
    if (page.kind is PageKind.Adjust) return true
    return (page.rows.getOrNull(page.selected) as? MenuRow.Option)?.visual == true
}

/** What the host must do in response to input; the model never touches the platform or the core. */
sealed interface MenuEffect {
    data object Close : MenuEffect
    /** Quit, writing the auto state (the resume point). */
    data object Quit : MenuEffect
    /** Quit without the auto state: the last resume point stays as it is (the battery save is still written). */
    data object QuitWithoutResume : MenuEffect
    /**
     * netplay: Leave on the "Leave netplay?" root. Lockstep: the host ends the session and quits without an auto state.
     * A link session ([InGameMenuModel.netplayLink], its Disconnect): the host ends the link and the game plays on, the menu open on the
     * normal root once the host calls [InGameMenuModel.endNetplay].
     */
    data object LeaveNetplay : MenuEffect
    /** Disconnect on the root shown while a DS game's local wireless is on ([InGameMenuModel.dsWireless]): the wireless ends, the game plays on. */
    data object DisconnectDs : MenuEffect
    data class SaveSlot(val slot: Int) : MenuEffect
    data class LoadSlot(val slot: Int) : MenuEffect
    /** Load the core's options, then call [InGameMenuModel.showCoreOptions]. */
    data object OpenCoreOptions : MenuEffect
    data class SetOption(val key: String, val value: String) : MenuEffect
    /** Apply a frontend (display) setting now; persisted only by Save Changes. */
    data class SetFrontend(val key: String, val value: String) : MenuEffect
    /** Apply a shader setting (preset or parameter) now; persisted only by Save Changes. */
    data class SetShader(val key: String, val value: String) : MenuEffect
    /** Apply several shader settings at once (Reset Parameters). */
    data class SetShaders(val entries: List<Pair<String, String>>) : MenuEffect
    /** Turn one cheat on/off now (the host re-applies the whole enabled set); persisted only by Save Changes > For game. */
    data class SetCheat(val index: Int, val enabled: Boolean) : MenuEffect
    /** Turn PS2 patch group [name] on/off now; by name, as the core's list can arrive under the player. Saved as cheats are. */
    data class SetPatch(val name: String, val on: Boolean) : MenuEffect
    /** Put disc [index] (0-based) in the drive now; not persisted. [toast]: the panel's Swap disc, which says "Disc N of M". */
    data class ChangeDisc(val index: Int, val toast: Boolean = false) : MenuEffect
    /** Flip achievement [id]'s notification mute (already flipped in the model); the host persists it. */
    data class ToggleMute(val id: Int) : MenuEffect
    /**
     * Put pad [key] in player [slot] (0-based), swapping as the host's slot model does and back in play if benched; null
     * empties it, benching the pad that was there (persisted by the host).
     */
    data class SetPlayer(val slot: Int, val key: String?) : MenuEffect
    data object SaveForConsole : MenuEffect
    data object SaveForGame : MenuEffect
    data object RestoreDefaults : MenuEffect
    /**
     * The in-game Shortcuts page changed this console's or game's [overrides]: the host's bindings follow now; persisted
     * only by Save Changes, which writes the overridden rows alone (overrides inherit).
     */
    data class ShortcutsChanged(val overrides: ShortcutOverrides) : MenuEffect
    /**
     * The Turbo page changed this console's or game's turbo [values]: the game fires with them now; persisted only by Save
     * Changes, which writes the overridden values alone (they inherit Controls → Turbo).
     */
    data class TurboChanged(val values: TurboValues) : MenuEffect
    /** The Button Mapping page changed this console's or game's [map]: the game's keys follow now; persisted only by Save Changes. */
    data class SetButtonMap(val map: ButtonMap) : MenuEffect
    /**
     * The panel's Fast forward or Rewind tile: set the toggles ([ff], [rewind]; null leaves one alone), then close the
     * menu so the game runs with it on. Turning one on turns the other off, as a Toggle binding does.
     */
    data class SetSpeed(val ff: Boolean?, val rewind: Boolean?) : MenuEffect
    /** The panel's Mic tile: the pad's mic button [shown] or hidden, then close the menu. */
    data class SetMicButton(val shown: Boolean) : MenuEffect
    /** The Reset dialog's Reset: restart the game, then close the menu. */
    data object ResetGame : MenuEffect
    /** Adjust buttons: the host opens the skin layout editor over the paused game; the menu stays as it is under it. */
    data object AdjustButtons : MenuEffect
    /** Use top screen: the game moves onto the display it left to an app opened there, then the menu closes. */
    data object UseTopScreen : MenuEffect
}
