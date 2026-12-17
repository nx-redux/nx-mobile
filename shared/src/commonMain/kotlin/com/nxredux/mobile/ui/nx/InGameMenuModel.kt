package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.achievements.RaSortOrder
import com.nxredux.mobile.achievements.sortedBy
import com.nxredux.mobile.cheats.CheatEntry
import com.nxredux.mobile.cheats.DolphinPatches
import com.nxredux.mobile.cheats.Ps2PatchSet
import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.options.ConfigSource
import com.nxredux.mobile.options.BottomScreenOptions
import com.nxredux.mobile.options.ConsoleSettings
import com.nxredux.mobile.options.OptionGroup
import com.nxredux.mobile.options.CoreOption
import com.nxredux.mobile.options.CoreOptionFilter
import com.nxredux.mobile.options.FrontendOption
import com.nxredux.mobile.options.FrontendOptions
import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.WiiuOptions
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.options.NdsView
import com.nxredux.mobile.options.ShaderBrowse
import com.nxredux.mobile.options.ShaderOptions
import com.nxredux.mobile.options.TurboOptions
import com.nxredux.mobile.options.TurboValues
import com.nxredux.mobile.options.shownFor
import com.nxredux.mobile.runner.ButtonMap
import com.nxredux.mobile.runner.ButtonMapRows
import com.nxredux.mobile.runner.MapKey
import com.nxredux.mobile.runner.Nds3dMode
import com.nxredux.mobile.runner.Res3dConsole
import com.nxredux.mobile.runner.WiiPad
import com.nxredux.mobile.settings.stepFrom
import com.nxredux.mobile.shaders.ShaderParam
import com.nxredux.mobile.shortcuts.CaptureResult
import com.nxredux.mobile.shortcuts.ClaimedInput
import com.nxredux.mobile.shortcuts.ConsoleHotkeys
import com.nxredux.mobile.shortcuts.EffectiveShortcuts
import com.nxredux.mobile.shortcuts.KeyCodes
import com.nxredux.mobile.shortcuts.KeyLabels
import com.nxredux.mobile.shortcuts.ShortcutAction
import com.nxredux.mobile.shortcuts.ShortcutCapture
import com.nxredux.mobile.shortcuts.ShortcutOverrides
import com.nxredux.mobile.shortcuts.ShortcutSet
import com.nxredux.mobile.shortcuts.Shortcuts
import com.nxredux.mobile.shortcuts.TouchSlot
import com.nxredux.mobile.ui.SHORTCUTS_NO_CONTROLLER
import com.nxredux.mobile.ui.SHORTCUT_PROMPT
import com.nxredux.mobile.ui.TURBO_NO_CONTROLLER

enum class MenuAction { CONTINUE, QUIT, SAVE_AND_QUIT, QUIT_ONLY, LEAVE_NETPLAY, DISCONNECT_DS, SAVE_FOR_CONSOLE, SAVE_FOR_GAME, RESTORE_DEFAULTS, RESET_SHADER_PARAMS, RESET_BUTTON_MAP, RESET, ASK_RESET, CANCEL, ADJUST_BUTTONS, USE_TOP_SCREEN }
enum class SlotAction { SAVE, LOAD }

/** After the picker word of the shader preset in use. */
const val IN_USE_MARK = "✓"

sealed interface PageKind {
    data object Root : PageKind
    data object Options : PageKind
    /**
     * One [OptionGroup]'s app settings (Display, Controls, Gameplay, Audio): this console's rows ([ConsoleSettings]) and
     * the frontend rows ([FrontendOptions.table]) in it, saved with Save Changes.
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

/**
 * The in-game pause menu as a page stack: root (Continue/Save/Load/Options/Quit) → Options → Display (→ Shaders →
 * Shader Parameters, → Adjust), Controls, Gameplay, Audio (each but Display and Controls only with rows to show; → Adjust),
 * Core Options → category, and Save Changes (the cheats are the game panel's Cheats tab). Slots are 0-based internally and 1-based
 * in effects.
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

    /** The core's disc count and current disc (0-based), from [setDiscs]; the Disc row shows when [discCount] > 1. */
    private var discCount = 0
    private var discIndex = 0
    /** From [setSecondScreen]: a second display is connected. */
    private var secondConnected = false
    /** From [setSecondScreen]: an app holds the second display, so Use top screen shows on the root. */
    private var screenTaken = false
    /** From [setSpeedTiles]: the panel's Fast forward and Rewind tiles' live state; [speedRewind] null: no Rewind tile. */
    private var speedFf = false
    private var speedRewind: Boolean? = null
    /** From [setMicTile]: the panel's Mic tile's state (the pad's mic button shown); null: no tile (not a mic console). */
    private var micTile: Boolean? = null
    /** The Reset dialog up was opened with the menu for it ([openResetDialog]): Cancel and B resume the game. */
    private var resetClosesOnCancel = false
    /** From [setPlayers]; the panel shows its Players tab as [GamePanelModel.playersShown] says. */
    private var playerSlots: List<PlayerSlotRow> = emptyList()
    private var playerPads: List<PlayerPadRow> = emptyList()
    /** From [setPanelHeader]; until then the panel's header is the game's title alone. */
    private var panelHeader: GamePanelHeader? = null

    /** The Options page [optionsPreview] last built, and the inputs it was built from. */
    private var previewPage: Pair<OptionsPreviewInputs, MenuPage>? = null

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
        // Still the row A started on, and still segments or swatches (a rebuild can turn it into a picker or one value).
        val kept = row != null && row.key == editKey && (row.control == NxSettingControl.SEGMENTED || row.control == NxSettingControl.SWATCHES)
        return if (kept) s else s.copy(editing = false)
    }

    /** [s] with its [MenuState.preview] for the root's highlighted row (the Options page beside the Options row). */
    private fun withPreview(s: MenuState): MenuState {
        val previews = s.stack.size == 1 && (s.page.rows.getOrNull(s.page.selected) as? MenuRow.Submenu)?.target == PageKind.Options
        val preview = if (previews) optionsPreview() else null
        // The same page object while its inputs hold, so the check is usually an identity one.
        return if (preview == s.preview) s else s.copy(preview = preview)
    }

    /** What [optionsPage] reads: the group rows' inputs ([consoleRows]) and the footer's [status]. */
    private data class OptionsPreviewInputs(val tag: String, val locked: Set<String>, val second: Boolean, val status: ConfigSource, val screen: ScreenClass?)

    /** [optionsPage], rebuilt only when one of its inputs has changed since the last call. */
    private fun optionsPreview(): MenuPage {
        val inputs = OptionsPreviewInputs(frontendTag, frontendLocked, secondConnected, status, screen)
        previewPage?.let { (key, page) -> if (key == inputs) return page }
        return optionsPage().also { previewPage = inputs to it }
    }

    private var options: List<CoreOption> = emptyList()
    private var locked: Set<String> = emptySet()
    private var status: ConfigSource = ConfigSource.NONE

    private var frontend: Map<String, String> = FrontendOptions.defaults()
    private var overlays: List<String> = emptyList()
    private var frontendLocked: Set<String> = emptySet()
    private var frontendTag = ""                 // the console's tag: selects the console's own rows
    private var overlayAvailable = true          // false while the app places the DS / 3DS screens: no overlay, no offsets

    /**
     * The game window's [ScreenClass] (null: unknown): the DS and 3DS layout rows offer that screen's values and show its
     * defaults ([ConsoleSettings.tableFor]). Set before the menu's pages are built.
     */
    var screen: ScreenClass? = null

    /** The game window is a wide one ([com.nxredux.mobile.layout.isWideWindow]): the Wii U landscape row's default. Set with [screen]. */
    var wideWindow: Boolean = true

    /**
     * The biggest DS or 3DS 3D scale this display reaches (null: unknown): the 3D Resolution rows offer scales up to it. Set before
     * the menu's pages are built; a change while open (a rotation, a fold) rebuilds open group/Adjust pages.
     */
    var displayMax3d: Int? = null
        set(value) {
            if (value == field) return
            field = value
            refreshFrontendPages()
        }

    /**
     * How the running DS or 3DS game is shown (null: unknown, neither): Display then lists only the layout row in
     * use ([NdsOptions.inGameRows], [N3dsOptions.inGameRows]) and, on the DS, the inset rows only in Picture in picture. A change while open (a rotation, a
     * controller) rebuilds the open pages.
     */
    var ndsView: NdsView? = null
        set(value) {
            if (value == field) return
            field = value
            refreshFrontendPages()
        }

    /** The 3DS layout rows the pad skin ignores here (N3dsOptions.lockedLayoutRows, host-set): shown unavailable. */
    var layoutLocked: Set<String> = emptySet()
        set(value) {
            if (value == field) return
            field = value
            refreshFrontendPages()
        }

    private var nds3dNow: Int? = null            // the DS 3D scale in use (null: unknown / not DS)
    private var nds3dSoftware = false            // the core renders in software: the 3D Resolution rows take no effect
    private var localWirelessNow: String? = null

    /** Where local wireless stands ("linked with 1 device"), shown beside Local Wireless while it is On; null: nothing. */
    fun setLocalWirelessNow(now: String?) {
        if (now == localWirelessNow) return
        localWirelessNow = now
        refreshFrontendPages()
    }

    /**
     * The DS or 3DS 3D scale in use ([now], null: unknown) and whether the core renders in [software] (DS only: the 3D Resolution rows are
     * then static, with a note). Refreshes open group/Adjust pages.
     */
    fun setNds3d(now: Int?, software: Boolean) {
        if (now == nds3dNow && software == nds3dSoftware) return
        nds3dNow = now
        nds3dSoftware = software
        refreshFrontendPages()
    }

    private fun softwareLocked(key: String) = nds3dSoftware && key in NdsOptions.RESOLUTION_KEYS

    // Options → Controls → Shortcuts ([setShortcuts]): Controls → Shortcuts, this console's or game's overrides over it, the
    // console's hotkeys (they win: a row on one is Unavailable, press to bind refuses one), whether the core rewinds.
    private var shortcutBase = ShortcutSet.EMPTY
    /** This console's or game's overrides as edited on the Shortcuts page (absent: inherits Controls → Shortcuts). */
    var shortcutOverrides: ShortcutOverrides = ShortcutOverrides.NONE
        private set
    private var shortcutClaimed: List<ClaimedInput> = ConsoleHotkeys.always
    private var shortcutRewind = false
    private var shortcutMic = false
    private var shortcutStates = true
    /** A controller is connected ([setControllerConnected]): without one the page has no bind rows (the on-screen pad binds nothing). */
    private var controllerConnected = true
    /** A pad skin or its bare buttons are drawn ([setPadDrawn]). */
    private var padDrawn = false
    /** Press to bind on the Shortcuts page; the host hands it raw key codes ([takesKey], [captureKey]). */
    private var capture = ShortcutCapture(shortcutClaimed)
    private var capturing: ShortcutAction? = null

    /** A Shortcuts row waits for a press: the host gives raw keys to [captureKey] first ([takesKey]). */
    val capturingShortcut: Boolean get() = capturing != null

    // Options → Controls → Turbo ([setTurbo]): Controls → Turbo's values, this console's or game's over them.
    private var turboBase = TurboValues.NONE
    /** This console's or game's turbo values as edited on the Turbo page (absent: inherits Controls → Turbo). */
    var turboOverrides: TurboValues = TurboValues.NONE
        private set

    /** This console's or game's button mapping as the Button Mapping page shows and edits it ([setButtonMap]). */
    var buttonMap: ButtonMap = ButtonMap.DEFAULT
        private set
    private var mapWiiPad: WiiPad? = null
    private var mapNewControls = false
    private var mapGameCube = false
    /** The job whose Button Mapping row waits for a physical key ([captureKey]). */
    private var mapping: MapKey? = null
    private var mapRefused = false   // the wait took a key that can't bind: its row says which can
    /** Keys pressed since a Button Mapping row started waiting: their releases stay the page's ([takesKey]). */
    private val mapHeld = HashSet<Int>()

    private var shaders: Map<String, String> = ShaderOptions.fromConfig(emptyMap())
    private var presets: List<String> = emptyList()
    private var params: List<ShaderParam> = emptyList()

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

    /**
     * Settings → Emulation → Save on quit: off, leaving writes no hidden save state, so the root's Quit is the plain
     * [MenuAction.QUIT_ONLY] with no Save & Quit to ask about. Set before the menu shows, then [refresh].
     */
    var saveOnQuit: Boolean
        get() = !quitSaveOff
        set(value) { quitSaveOff = !value }

    // Inverted so the root built during construction, before this line's initializer runs, already reads it as on.
    private var quitSaveOff = false

    /**
     * The core can save states ([com.nxredux.mobile.runner.CoreDescriptor.saveStates]): without, the root has no Save /
     * Load and its Quit is the plain [MenuAction.QUIT_ONLY], as no resume point is written. Set before the menu shows, then [refresh].
     */
    var saveStates: Boolean
        get() = !statesOff
        set(value) { statesOff = !value }

    // Inverted as [quitSaveOff] is.
    private var statesOff = false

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
        if (bindsShortcuts(state.page.kind)) {
            // Waiting for a press, the controller's keys are the capture's ([captureKey]); a touch B cancels, nothing
            // else (MENU included) does anything.
            if (capturing != null) { if (button == NxButton.B) cancelCapture(); return null }
            when (button) {
                // A turbo value has no None: X shows its info, as on any option row.
                NxButton.X -> if (turboKey(state.page.selected) == null) return clearShortcut(state.page.selected)
                NxButton.Y -> return defaultShortcut(state.page.selected)
                else -> Unit
            }
        }
        // B is a key to bind here: a pad's reaches [captureKey], so only a touch B cancels.
        if (mapping != null) { if (button == NxButton.B) cancelCapture(); return null }
        // Another tab than Menu hides the words: the input is the tab's (its tab row while nothing in it has the focus).
        if (state.panelFocus != null || offMenuTab()) return pressPanel(button)
        if ((button == NxButton.L1 || button == NxButton.R1) && tabsShown()) { stepTab(if (button == NxButton.L1) -1 else 1); return null }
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
            NxButton.UP -> { if (root && tabsShown() && state.page.selected == 0) state = state.copy(panelFocus = PanelFocus.Tabs) else move(-1); null }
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
            push(browsePage(""))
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
            state.page.kind == PageKind.Shortcuts -> touchSlot(r.key)?.let { slot ->
                touchChoices().let { if (index < it.size) setTouchOverride(slot, it[index]) else null }
            }
            state.page.kind == PageKind.Turbo -> TurboOptions.row(r.key, frontendTag)?.values?.getOrNull(index)?.let { setTurboValue(r.key, it) }
            isSettingsPage(state.page.kind) -> settingValues(r.key)?.getOrNull(index)?.let { setFrontendValue(r.key, it) }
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
            if (waiting() && index != state.page.selected) cancelCapture()   // another row: the wait ends
            val editing = state.editing && index == state.page.selected   // another row ends a change
            replaceTop(state.page.copy(selected = index))
            state = state.copy(panelFocus = null, editing = editing)
        }
    }

    fun activate(index: Int): MenuEffect? {
        if (state.page.kind is PageKind.Adjust) return null
        // A tap while a Shortcuts row waits ends the wait, as B (a touch-only player can't press one).
        if (waiting()) { cancelCapture(); return null }
        val row = state.page.rows.getOrNull(index) ?: return null
        select(index)
        return when (row) {
            is MenuRow.Action -> actionEffect(row.action)
            is MenuRow.Slot -> if (row.action == SlotAction.SAVE) MenuEffect.SaveSlot(state.slotIndex + 1) else MenuEffect.LoadSlot(state.slotIndex + 1)
            is MenuRow.Submenu -> openSubmenu(row.target)
            is MenuRow.Option -> when {
                // A bind row waits for a press ([captureKey]).
                bindsShortcuts(state.page.kind) && row.choices.isEmpty() -> { bindAction(row.key)?.let(::startCapture); null }
                state.page.kind == PageKind.ButtonMapping -> { if (row.enabled) mapJob(row.key)?.let(::startMapping); null }
                // The root has no descriptions (Disc N/M): A shows it.
                state.page.kind == PageKind.Root -> { if (row.fullInfo.isNotBlank()) push(message(row.label, row.fullInfo)); null }
                row.visual && !inPanel -> { push(adjustPage(row.key)); null }
                else -> when (row.control) {
                    NxSettingControl.SWITCH -> setChoice(index, 1 - row.index.coerceIn(0, 1))
                    NxSettingControl.PICKER -> { openPicker(index); null }
                    NxSettingControl.SEGMENTED, NxSettingControl.SWATCHES -> change(1)
                    NxSettingControl.VALUE -> null
                }
            }
        }
    }

    /**
     * A on row [index] of the top page starts changing it with LEFT / RIGHT ([MenuState.editing]): an option row of
     * segments or swatches, off the root, not a visual row (A adjusts it: its strip, in the panel in
     * place) nor a Shortcuts row that binds.
     */
    private fun editsOnA(index: Int): Boolean {
        val row = state.page.rows.getOrNull(index) as? MenuRow.Option ?: return false
        val kind = state.page.kind
        // A visual row opens its live strip instead, except in the panel (no strip there: it changes as any other).
        if (kind == PageKind.Root || visualRow(index) != null) return false
        if (bindsShortcuts(kind) && row.choices.isEmpty()) return false
        return row.control == NxSettingControl.SEGMENTED || row.control == NxSettingControl.SWATCHES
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
        push(if (page.rows.isEmpty()) message(EMULATOR_LABEL, NO_LIVE_OPTIONS) else page)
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

    /** A frontend value the game changed, not the menu (Disconnect turns Local Wireless off). */
    fun showFrontendValue(key: String, value: String) {
        if (frontend[key] == value) return
        frontend = frontend + (key to value)
        refreshFrontendPages()
    }

    /**
     * The frontend values in use (missing keys take their defaults for [overlays] and [tag]), the overlay file names
     * offered for the Overlay setting, the config's locked keys (locked frontend settings are hidden), the console's
     * [tag] (it selects the console's own rows, shown in the Options groups), and whether overlays can show
     * ([overlayAvailable] is false while the DS screens are split). Refreshes open group/Adjust pages.
     */
    fun setFrontend(values: Map<String, String>, overlays: List<String>, locked: Set<String>, tag: String = "", overlayAvailable: Boolean = true) {
        val tagChanged = tag != frontendTag
        val hadGroups = shownGroups()
        frontendTag = tag
        this.overlayAvailable = overlayAvailable
        frontend = FrontendOptions.fromConfig(values, tag)
        this.overlays = overlays
        frontendLocked = locked
        // A new lock set (Restore defaults, the Wii's sensors once known) or console may lock or free every row of a
        // group: an open Options page offers a group only while it leads somewhere, never to an empty page.
        if (shownGroups() != hadGroups) rebuildOptions()
        refreshFrontendPages()
        if (tagChanged) fixPanel()   // the panel's header falls back to the console's logo
    }

    /**
     * The shader values in use (preset + stored parameters), the presets offered, and the active preset's
     * parameters. Refreshes open Shaders/ShaderParams/Adjust pages.
     */
    fun setShaders(values: Map<String, String>, presets: List<String>, params: List<ShaderParam>) {
        shaders = ShaderOptions.fromConfig(values)
        this.presets = presets
        this.params = params
        refreshFrontendPages()
    }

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

    fun setStatus(source: ConfigSource) {
        status = source
        state = state.copy(stack = state.stack.map {
            if (it.kind == PageKind.Options || it.kind == PageKind.SaveChanges) it.copy(footer = statusText()) else it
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
        val changed = connected != secondConnected
        secondConnected = connected
        screenTaken = taken
        refreshRoot()
        if (changed) refreshFrontendPages()
    }

    /** The session's mic is on ([on]) or off; null where this isn't a mic console (DS/3DS): no Mic tile. */
    fun setMicTile(on: Boolean?) {
        micTile = on
        fixPanel()
    }

    /**
     * Fast forward runs now ([ff]) and rewinding does ([rewind]; null where this game can't rewind: the core or its Rewind
     * row): the panel's tiles show it, so a toggle a binding left on (or one removed live) can be turned off here.
     */
    fun setSpeedTiles(ff: Boolean, rewind: Boolean?) {
        speedFf = ff
        speedRewind = rewind
        fixPanel()
    }

    /** The second-screen panel's All options: the menu on its Options page. Nothing in netplay (its root has no Options). */
    fun openOptions() {
        if (sessionLocked || kidsLocked) return
        popTo(PageKind.Root)
        push(optionsPage())
    }

    /**
     * The second-screen panel's Shader row: the menu on the shader picker alone, one column ([MenuState.panelEntry]): its
     * levels go back one by one, and B on its top level closes the menu, back to the panel. Nothing in netplay, as
     * [openOptions].
     */
    fun openShaderPicker() {
        if (sessionLocked || kidsLocked) return
        popTo(PageKind.Root)
        push(browsePage(""))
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

    /** Leaving the Reset dialog without a reset: the menu closes if it opened for the dialog, else back to the root. */
    private fun cancelReset(): MenuEffect? {
        val close = resetClosesOnCancel
        resetClosesOnCancel = false
        popTo(PageKind.Root)
        return if (close) MenuEffect.Close else null
    }

    /** Open Options pages built again (the groups offered or not), keeping the selected row and the status footer. */
    private fun rebuildOptions() {
        state = state.copy(stack = state.stack.map { p ->
            if (p.kind == PageKind.Options) rebuilt(p, optionsPage()).copy(footer = statusText()) else p
        })
    }

    private fun changeDisc(delta: Int): MenuEffect? {
        if (discCount < 2) return null
        discIndex = (discIndex + delta).mod(discCount)
        refreshRoot()
        return MenuEffect.ChangeDisc(discIndex)
    }

    /**
     * The host's player slots and connected pads. Called when the menu opens and after every [MenuEffect.SetPlayer] the
     * host applied; refreshes the panel.
     */
    fun setPlayers(slots: List<PlayerSlotRow>, pads: List<PlayerPadRow>) {
        playerSlots = slots
        playerPads = pads
        refreshRoot()
    }

    private fun changePlayer(slot: Int, delta: Int): MenuEffect =
        MenuEffect.SetPlayer(slot, GamePanelModel.cyclePlayer(slot, delta, playerSlots, playerPads))

    /** Rebuilds the root page, keeping the selection on the row with the same label (root labels are unique), and the panel. */
    private fun refreshRoot() {
        // the root, Options and Controls (Adjust buttons comes and goes on these), each keeping its selected row by label
        state = state.copy(stack = state.stack.map { p ->
            val fresh = when (p.kind) {
                PageKind.Root -> rootPage()
                PageKind.Options -> optionsPage()
                PageKind.Settings(OptionGroup.CONTROLS) -> groupPage(OptionGroup.CONTROLS)
                else -> null
            }
            if (fresh == null) p else {
                val label = p.rows.getOrNull(p.selected)?.label
                fresh.copy(selected = fresh.rows.indexOfFirst { it.label == label }.coerceAtLeast(0))
            }
        })
        fixPanel()
    }

    // ------------------------------------------------------------------ the game panel

    /** The panel's header: the game, its art and times ([GamePanelHeader]), the clock and battery. Shown at the next draw. */
    fun setPanelHeader(header: GamePanelHeader) {
        panelHeader = header
        fixPanel()
    }

    /**
     * What the root's game panel draws: the header (the achievement count from [setAchievements] while there is a set),
     * the tabs that apply (the Menu tab has no tiles: the menu's words stand there), the achievements as the tab lists them
     * ([visibleAchievements]) with the one open in full and the muted ones, the cheats, the player slots with how a new
     * controller joins ([PLAYERS_FOOTER]), and the controller's [MenuState.panelFocus].
     */
    fun panelState(): GamePanelState {
        // Asked on every recomposition of the menu: rebuilt (the achievements sorted again) only when an input changed.
        val key = listOf(
            state.panelTab, state.panelFocus, panelHeader, achievements, achievementsAvailable, achievementSummary, achievementOrder,
            achievementsLockedOnly, muted, state.achievementDetail, badges, playerSlots, playerPads, sessionLocked, frontendTag,
            cheats, cheatsAvailable, cheatsFolder, cheatsExpected,
            patches, patchesAvailable, dolphinPatchCodes, launchNotes,
        )
        panelCache?.takeIf { it.first == key }?.let { return it.second }
        return buildPanelState().also { panelCache = key to it }
    }

    private var panelCache: Pair<List<Any?>, GamePanelState>? = null

    private fun buildPanelState(): GamePanelState {
        val tabs = panelTabs()
        val ra = achievementSummary.takeIf { GamePanelTab.ACHIEVEMENTS in tabs }
        val header = panelHeader ?: GamePanelHeader(gameTitle, null, frontendTag, 0L, null, "", null)
        return GamePanelState(
            header.copy(ra = ra), tabs, GamePanelModel.resolveTab(state.panelTab, tabs),
            // No tiles: the skin's touch strip holds the shortcuts, Reset is a root row and the Disc row swaps discs (the
            // second-screen panel keeps its own, [GamePanelModel.shortcuts]).
            emptyList(), visibleAchievements(),
            badges, playerSlots, playerPads, panelCheats(),
            GamePanelModel.noCheatsText(cheatsFolder, cheatsExpected),
            patches = panelPatches(), patchesText = GamePanelModel.patchesText(patches, patchCodeEntries(), dolphinPatchCodes).orEmpty(), patchesReset = patches.needsReset(),
            focus = state.panelFocus,
            achievementDetail = state.achievementDetail?.let(::achievementWithId), mutedAchievements = muted, achievementsEmptyText = NO_LOCKED, achievementsOpen = true,
            playersNote = PLAYERS_FOOTER,
        )
    }

    /**
     * A tap on the panel (or A on its focused item): Swap disc and Second screen as the menu's own effects, an
     * achievement's details in place of the tab's list, a player slot set to a pad, a cheat switched, a tab shown, a
     * Fast forward / Rewind toggle ([MenuEffect.SetSpeed]: the host closes the menu), or the Reset dialog pushed.
     */
    fun panelEvent(event: GamePanelEvent): MenuEffect? {
        // A tap moves the controller's focus (while it is in the panel) to the item tapped; A's own item is already there.
        if (state.panelFocus != null) panelItemIndex(event)?.let { state = state.copy(panelFocus = PanelFocus.Item(it)) }
        return panelEffect(event)
    }

    private fun panelEffect(event: GamePanelEvent): MenuEffect? = when (event) {
        GamePanelEvent.SwapDisc -> (changeDisc(1) as? MenuEffect.ChangeDisc)?.copy(toast = true)
        // The second-screen panel's own: this menu's panel has none of them.
        is GamePanelEvent.Touch, is GamePanelEvent.SelectSlot, is GamePanelEvent.SetVolume, is GamePanelEvent.SetQuick, GamePanelEvent.OpenOptions, GamePanelEvent.OpenShaders -> null
        is GamePanelEvent.SelectTab -> {
            // A tap leaves a touch player's focus nowhere: off the Menu tab that reads as the tab row ([pressPanel]). The
            // tab row also shows over the Options page beside the root ([menuTabsShown]): a tab there goes back to the root.
            if (event.tab in panelTabs()) {
                if (state.stack.size > 1 && state.stack.first().kind == PageKind.Root) popTo(PageKind.Root)
                state = state.copy(panelTab = event.tab, panelFocus = state.panelFocus?.let { PanelFocus.Tabs }, achievementDetail = null)
            }
            null
        }
        // Only a row the tab lists now: a stale tap (the filter or the set changed under it) does nothing.
        is GamePanelEvent.OpenAchievement -> {
            if (offMenuTab() && panelTab() == GamePanelTab.ACHIEVEMENTS && visibleAchievements().any { it.id == event.id }) {
                state = state.copy(achievementDetail = event.id)
            }
            null
        }
        GamePanelEvent.CloseAchievement -> { state = state.copy(achievementDetail = null); null }
        is GamePanelEvent.SetPlayer -> MenuEffect.SetPlayer(event.slot, event.key)
        is GamePanelEvent.SetCheat -> setCheat(event.index, event.on)
        is GamePanelEvent.SetPatch -> setPatch(event.index, event.on)
        GamePanelEvent.ShowGame -> null
        // The tiles are hidden in netplay; a stale tap there does nothing.
        is GamePanelEvent.SetFastForward -> if (sessionLocked) null else GamePanelModel.speedEffect(event)
        is GamePanelEvent.SetRewind -> if (sessionLocked || speedRewind == null) null else GamePanelModel.speedEffect(event)
        is GamePanelEvent.SetMicButton -> if (netplay || micTile == null) null else MenuEffect.SetMicButton(event.shown)
        GamePanelEvent.Reset -> { if (!sessionLocked) { push(resetPage()); resetClosesOnCancel = false }; null }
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
        state = state.copy()   // the state carries it ([MenuState.inPanel])
        if (on) {
            val i = state.stack.indexOfLast { it.kind !is PageKind.Adjust }
            if (i >= 0 && i < state.stack.size - 1) state = state.copy(stack = state.stack.take(i + 1), editing = false)
            if (state.panelFocus != null) state = state.copy(panelFocus = null)
        }
        fixPanel()
    }

    /** The menu's tab row is up and live: the root on top with the panel ([panelBeside]); see [menuTabsShown]. */
    private fun tabsShown(): Boolean = panelBeside && state.stack.size == 1 && state.page.kind == PageKind.Root

    /** Another tab than Menu is shown: it takes the whole width, the words hidden. */
    private fun offMenuTab(): Boolean = tabsShown() && panelTab() != GamePanelTab.SHORTCUTS

    /**
     * Achievements with a set; Cheats for a core that takes them (none for the game: the tab says how to add some); Players
     * as [GamePanelModel.playersShown] says. Never Cheats or Players in netplay (the root has no Options or Players row there).
     */
    private fun panelTabs(): List<GamePanelTab> = GamePanelModel.tabs(
        raAvailable = achievementsAvailable && !achievements.isNullOrEmpty(),
        players = !sessionLocked && !downloadPlayClient && GamePanelModel.playersShown(playerSlots, playerPads),
        cheats = cheatsAvailable && !sessionLocked && !downloadPlayClient,
        patches = patchesAvailable && !sessionLocked,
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
     * an item, UP from the first to the tab row, LEFT one back (a Players row: LEFT / RIGHT step its pad); B back to the
     * Menu tab's words; A the item (an achievement: its details, [pressAchievements]). Off the Menu tab no focus reads as
     * the tab row.
     */
    private fun pressPanel(button: NxButton): MenuEffect? {
        val tab = panelTab()
        val onMenu = tab == GamePanelTab.SHORTCUTS
        val count = panelItemCount(tab)
        val at = (state.panelFocus as? PanelFocus.Item)?.index
        if (tab == GamePanelTab.ACHIEVEMENTS) pressAchievements(button, at)?.let { return it.effect }
        val player = at?.takeIf { tab == GamePanelTab.PLAYERS && it < playerSlots.size }
        val focus: PanelFocus? = when (button) {
            NxButton.L1, NxButton.R1 -> { stepTab(if (button == NxButton.L1) -1 else 1); return null }
            NxButton.MENU -> return MenuEffect.Close
            NxButton.A -> when {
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
                player != null -> return changePlayer(player, -1)
                at > 0 -> PanelFocus.Item(at - 1)
                else -> PanelFocus.Item(at)
            }
            NxButton.RIGHT -> when {
                at == null -> { stepTab(1); return null }
                player != null -> return changePlayer(player, 1)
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
     * While one's details show ([MenuState.achievementDetail]) B closes them on its row, X mutes it, L1 / R1 close them
     * and step the tab, MENU closes the menu, and nothing else does anything. On the list Y switches Locked only and X
     * mutes the focused row.
     */
    private fun pressAchievements(button: NxButton, at: Int?): Handled? {
        val open = state.achievementDetail
        if (open != null) return when (button) {
            NxButton.B -> { state = state.copy(achievementDetail = null); Handled(null) }
            NxButton.X -> Handled(toggleMute(open))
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
    private fun stepTab(delta: Int) {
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
        GamePanelTab.PLAYERS -> if (index < playerSlots.size) GamePanelModel.nextPlayer(index, playerSlots, playerPads) else null
    }

    /**
     * After the panel's data changed: [MenuState.panelVersion] moves on, a tab no longer shown goes back to Shortcuts, an
     * item focus stays in range, and an achievement's details close once the tab no longer lists it.
     */
    private fun fixPanel() {
        state = state.copy(panelVersion = state.panelVersion + 1)
        val tab = panelTab()
        val focus = when (val f = state.panelFocus) {
            is PanelFocus.Item -> panelItemCount(tab).let { n -> if (n == 0) PanelFocus.Tabs else PanelFocus.Item(f.index.coerceAtMost(n - 1)) }
            else -> f
        }
        val detail = state.achievementDetail?.takeIf { id ->
            offMenuTab() && tab == GamePanelTab.ACHIEVEMENTS && visibleAchievements().any { it.id == id }
        }
        if (tab != state.panelTab || focus != state.panelFocus || detail != state.achievementDetail) {
            state = state.copy(panelTab = tab, panelFocus = focus, achievementDetail = detail)
        }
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
        push(adjustPage(row.key))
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
        MenuAction.ASK_RESET -> { push(resetPage()); resetClosesOnCancel = false; null }
        MenuAction.CANCEL -> cancelReset()
        MenuAction.ADJUST_BUTTONS -> MenuEffect.AdjustButtons
        MenuAction.USE_TOP_SCREEN -> MenuEffect.UseTopScreen
        MenuAction.LEAVE_NETPLAY -> MenuEffect.LeaveNetplay
        MenuAction.DISCONNECT_DS -> MenuEffect.DisconnectDs
        MenuAction.SAVE_FOR_CONSOLE -> { popTo(PageKind.Options); MenuEffect.SaveForConsole }
        MenuAction.SAVE_FOR_GAME -> { popTo(PageKind.Options); MenuEffect.SaveForGame }
        // The overrides go with the file (Restore defaults drops them); the host sets the restored layer's after.
        MenuAction.RESTORE_DEFAULTS -> {
            popTo(PageKind.Options); shortcutOverrides = ShortcutOverrides.NONE; turboOverrides = TurboValues.NONE; buttonMap = ButtonMap.DEFAULT
            MenuEffect.RestoreDefaults
        }
        MenuAction.RESET_BUTTON_MAP -> setMap(ButtonMap.DEFAULT)
        MenuAction.RESET_SHADER_PARAMS -> {
            val entries = ShaderOptions.resetEntries(params)
            shaders = shaders + entries
            refreshFrontendPages()
            push(message("Shaders", ShaderOptions.RESET_DONE))
            MenuEffect.SetShaders(entries)
        }
    }

    private fun openSubmenu(target: PageKind): MenuEffect? {
        when (target) {
            PageKind.Options -> push(optionsPage())
            is PageKind.Settings -> push(groupPage(target.group))
            PageKind.Shortcuts -> push(shortcutsPage())
            PageKind.Turbo -> push(turboPage())
            PageKind.ButtonMapping -> push(buttonMappingPage())
            PageKind.Shaders -> push(shadersPage())
            PageKind.ShaderParams -> push(shaderParamsPage())
            is PageKind.ShaderBrowse -> push(browsePage(target.path))
            is PageKind.ShaderPick -> return pickShader(target.value)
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
            state.page.kind == PageKind.Shortcuts -> touchSlot(row.key)?.let { slot ->
                val choices = touchChoices()
                setTouchOverride(slot, choices[(row.index.coerceAtLeast(0) + delta).mod(choices.size)])
            }
            state.page.kind == PageKind.Turbo -> TurboOptions.row(row.key, frontendTag)?.let { o ->
                val i = o.values.indexOf(turboValue(o))
                setTurboValue(o.key, o.values[if (i < 0) 0 else (i + delta).mod(o.values.size)])
            }
            isSettingsPage(state.page.kind) -> changeFrontend(row.key, delta)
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

    private fun changeFrontend(key: String, delta: Int): MenuEffect? {
        if (key == ShaderOptions.PRESET) {
            // Only in a preset's preview over the picker, and only through the presets of the level it was picked from.
            val level = (state.stack.getOrNull(state.stack.size - 2)?.kind as? PageKind.ShaderBrowse) ?: return null
            if (state.page.kind !is PageKind.Adjust) return null
            val scope = ShaderBrowse.entries(presets, level.path).filterIsInstance<ShaderBrowse.Preset>().filter { it.value != ShaderOptions.NONE }
            if (scope.isEmpty()) return null
            val current = shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE
            val at = scope.indexOfFirst { ShaderBrowse.isCurrent(it, current) }
            return setFrontendValue(key, scope[(at + delta).mod(scope.size)].value)
        }
        if (ShaderOptions.isShaderKey(key)) {
            val current = shaderValue(key) ?: return null
            return ShaderOptions.cycle(key, current, delta, presets, params)?.let { setFrontendValue(key, it) }
        }
        if (key in layoutLocked) return null
        if (softwareLocked(key)) return null
        if (optionFor(key)?.atLaunch == true) return null
        // An unset DS layout row (no stored value) cycles from its shown default, like frontendRow shows it.
        val option = optionFor(key)
        val current = ConsoleSettings.fitted(option ?: return null, frontend[key] ?: option.default).second
        val values = settingValues(key) ?: return null
        return CoreOptionFilter.cycle(CoreOption(key, current, values = values), delta)?.let { setFrontendValue(key, it) }
    }

    /** A shader key's value: stored, else (an unstored Shader Input or parameter) its default, which it cycles from too. */
    private fun shaderValue(key: String): String? = shaders[key]
        ?: ShaderOptions.INPUT_AUTO.takeIf { key == ShaderOptions.INPUT }
        ?: params.firstOrNull { ShaderOptions.paramKey(it.id) == key }?.let { ShaderOptions.format2(it.default) }

    /** Sets a frontend or shader setting to [value] now; null when it already is. */
    private fun setFrontendValue(key: String, value: String): MenuEffect? {
        if (ShaderOptions.isShaderKey(key)) {
            if (value == shaderValue(key)) return null
            shaders = shaders + (key to value)
            refreshFrontendPages()
            return MenuEffect.SetShader(key, value)
        }
        if (value == frontend[key]) return null
        frontend = frontend + (key to value)
        refreshFrontendPages()
        return MenuEffect.SetFrontend(key, value)
    }

    /** The raw values a frontend or shader row offers, in [MenuRow.Option.choices]' order; null for an unknown key. */
    private fun settingValues(key: String): List<String>? = when {
        ShaderOptions.isShaderKey(key) -> ShaderOptions.choices(key, presets, params)
        key in layoutLocked -> emptyList()
        key == FrontendOptions.OVERLAY -> FrontendOptions.choices(key, overlays)
        else -> optionFor(key)?.values
    }

    /** The row for [key]: this console's on this [screen] (the DS / 3DS layout rows differ per screen), else the table's. */
    private fun optionFor(key: String): FrontendOption? = consoleRows().firstOrNull { it.key == key } ?: FrontendOptions.option(key)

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
        state = state.copy(stack = state.stack.take(ownerIndex) + owner.copy(selected = target) + adjustPage(targetKey))
    }

    /**
     * Rebuilds open group (Display, Controls…)/Shaders/ShaderParams/Adjust pages from the current values. A group page
     * left with no rows (a new lock set took its last one) closes, with any page above it: back to Options, which no
     * longer offers it.
     */
    private fun refreshFrontendPages() {
        val stack = mutableListOf<MenuPage>()
        for (p in state.stack) {
            val page = when (val k = p.kind) {
                is PageKind.Settings -> rebuilt(p, groupPage(k.group))
                PageKind.Shaders -> rebuilt(p, shadersPage())
                PageKind.ShaderParams -> rebuilt(p, shaderParamsPage())
                // The highlight follows the preset in use (stepped to in its preview strip) when this level lists it.
                is PageKind.ShaderBrowse -> browsePage(k.path).let { fresh ->
                    rebuilt(p, fresh).let { if (inUseOn(k.path) >= 0) it.copy(selected = fresh.selected) else it }
                }
                // A row its page no longer lists (a parameter the new preset lacks; a DS layout or inset row after a
                // rotation or a controller): close its strip rather than adjust a row that is not shown.
                // A preset's strip stands over the picker level it was picked from, which has no row of that key.
                is PageKind.Adjust -> when {
                    k.key == ShaderOptions.PRESET -> adjustPage(k.key).takeIf { stack.lastOrNull()?.kind is PageKind.ShaderBrowse }
                    isVanishedParam(k.key) || stack.lastOrNull()?.rows?.none { (it as? MenuRow.Option)?.key == k.key } == true -> null
                    else -> adjustPage(k.key)
                }
                else -> p
            }
            if (page != null) stack += page
        }
        val empty = stack.indexOfFirst { it.kind is PageKind.Settings && it.rows.isEmpty() }
        state = state.copy(stack = if (empty > 0) stack.take(empty) else stack)
    }

    private fun isVanishedParam(key: String) =
        ShaderOptions.paramId(key) != null && params.none { ShaderOptions.paramKey(it.id) == key }

    private fun move(delta: Int) {
        val p = state.page
        if (p.rows.isEmpty()) return
        replaceTop(p.copy(selected = (p.selected + delta).mod(p.rows.size)))
        state = state.copy(editing = false)
    }

    // A push or pop leaves the panel: back on the root, the focus is on the list.
    // A push or pop also closes a popup: it belonged to the page it was over.
    // A push or pop also ends a Shortcuts or Button Mapping wait: its row is no longer on top.
    // A push or pop also ends a change ([MenuState.editing]): its row is no longer on top.
    // A push also closes an achievement's details: they belong to the root's Achievements tab.
    private fun push(page: MenuPage) { endWait(); state = state.copy(stack = state.stack + page, panelFocus = null, popup = null, editing = false, achievementDetail = null) }
    private fun pop() { endWait(); if (state.stack.size > 1) state = state.copy(stack = state.stack.dropLast(1), panelFocus = null, popup = null, editing = false).forgetEntry() }
    private fun popTo(kind: PageKind) {
        endWait()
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

    private fun optionsPage() = MenuPage(
        PageKind.Options, "Options",
        buildList {
            // The app's settings by what they are for (Display, Controls, Gameplay, Audio), each only with rows to show.
            shownGroups().forEach { add(MenuRow.Submenu(it.label, PageKind.Settings(it))) }
            add(MenuRow.Submenu(EMULATOR_LABEL, PageKind.CoreOptions))   // the core's own options
            add(MenuRow.Submenu("Save Changes", PageKind.SaveChanges))
        },
        footer = statusText(),
    )

    /**
     * Group [group]'s page ([OptionGroup]): its rows of this console's ([consoleRows]: the DS screens, the 3DS and Wii
     * controls, the graphics API, the pad, speed, audio) then of the frontend's ([frontendRows]), locked ones hidden.
     * Display holds Shaders (with Shader Screens), above Debug HUD, which stays last.
     */
    private fun groupPage(group: OptionGroup) = MenuPage(
        PageKind.Settings(group), group.label,
        settingRows().filter { OptionGroup.of(it.key) == group && it.key != NdsOptions.SHADER_SCREENS }.map(::frontendRow)
            .let { rows -> if (group == OptionGroup.DISPLAY) withShaders(rows) else rows } +
            (if (group == OptionGroup.CONTROLS) listOf(MenuRow.Submenu(SHORTCUTS_LABEL, PageKind.Shortcuts), MenuRow.Submenu(TURBO_LABEL, PageKind.Turbo), MenuRow.Submenu(BUTTON_MAPPING_LABEL, PageKind.ButtonMapping)) else emptyList()) +
            // Controls ends with Adjust buttons, only while the pad skin's buttons are drawn (a controller draws none)
            (if (group == OptionGroup.CONTROLS && adjustable()) listOf(MenuRow.Action(ADJUST_BUTTONS_LABEL, MenuAction.ADJUST_BUTTONS)) else emptyList()),
    )

    private fun withShaders(rows: List<MenuRow>): List<MenuRow> {
        val hud = rows.indexOfFirst { (it as? MenuRow.Option)?.key == FrontendOptions.DEBUG_HUD }.let { if (it < 0) rows.size else it }
        return rows.take(hud) + MenuRow.Submenu("Shaders", PageKind.Shaders) + rows.drop(hud)
    }

    /** Adjust buttons is offered: the pad skin or its bare buttons are drawn and no controller is attached. */
    private fun adjustable() = padDrawn && !controllerConnected

    /** Every app setting the running game shows: this console's rows, then the frontend's. */
    private fun settingRows(): List<FrontendOption> = consoleRows() + frontendRows()

    /** The groups with rows to show, in order; Display (Shaders) and Controls (Button Mapping) always. */
    private fun shownGroups(): List<OptionGroup> =
        (OptionGroup.grouped(settingRows()) { it.key }.map { it.first } + OptionGroup.DISPLAY + OptionGroup.CONTROLS).distinct().sortedBy { it.ordinal }

    /**
     * This console's own rows, locked ones left out, and Bottom screen while no second display is [secondConnected]. The
     * ones read only at launch ([FrontendOption.atLaunch]) are shown dimmed ([frontendRow]): set in Game Settings.
     */
    private fun consoleRows() = ConsoleSettings.tableFor(frontendTag, screen, displayMax3d, wiiuWide = wideWindow).filter {
        it.key !in frontendLocked && (secondConnected || it.key != BottomScreenOptions.KEY)
    }.shownFor(frontend).let { rows ->
        val view = ndsView
        when {
            view == null -> rows
            NdsOptions.appliesTo(frontendTag) -> NdsOptions.inGameRows(rows, frontend, view, screen)
            N3dsOptions.appliesTo(frontendTag) -> N3dsOptions.inGameRows(rows, view)
            WiiuOptions.appliesTo(frontendTag) -> WiiuOptions.inGameRows(rows, view)
            else -> rows
        }
    }.map { ConsoleSettings.fitted(it, frontend[it.key] ?: it.default).first }

    /**
     * The frontend's rows ([FrontendOptions.table]: scaling, sharpness, overlay, offsets, pad opacity, Debug HUD), locked
     * ones left out, and Overlay and the offsets while the app places the DS / 3DS screens ([overlayAvailable] false).
     */
    private fun frontendRows() = FrontendOptions.table.filter { it.key !in frontendLocked && (overlayAvailable || it.key !in PLACED_SCREENS_HIDE) }

    private fun shadersPage() = MenuPage(
        PageKind.Shaders, "Shaders",
        buildList {
            add(presetRow())
            // Where a shader draws can be set before one is picked; only the parameters belong to the shader in use.
            // Shader Input only where the picture can be bigger than the console's own: elsewhere both choices feed the same picture.
            if (Res3dConsole.forTag(frontendTag) != null) {
                val input = shaders[ShaderOptions.INPUT] ?: ShaderOptions.INPUT_AUTO
                add(MenuRow.Option(
                    ShaderOptions.INPUT_LABEL, ShaderOptions.INPUT, input,
                    choices = ShaderOptions.INPUT_VALUES, index = ShaderOptions.INPUT_VALUES.indexOf(input), detail = ShaderOptions.INPUT_INFO,
                ))
            }
            settingRows().firstOrNull { it.key == NdsOptions.SHADER_SCREENS }?.let { add(frontendRow(it)) }
            // With the preset None there is nothing to tune or reset.
            if ((shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE) != ShaderOptions.NONE) {
                add(MenuRow.Submenu(ShaderOptions.PARAMS_LABEL, PageKind.ShaderParams))
                add(MenuRow.Action(ShaderOptions.RESET_LABEL, MenuAction.RESET_SHADER_PARAMS))
            }
        },
    )

    private fun shaderParamsPage(): MenuPage {
        val rows = params.map(::paramRow)
        return MenuPage(PageKind.ShaderParams, ShaderOptions.PARAMS_LABEL, rows, footer = if (rows.isEmpty()) ShaderOptions.NO_PARAMS else "")
    }

    /** The Shaders page's Shader row: the preset in use by its name ([ShaderBrowse.label]); A opens the picker. */
    private fun presetRow(): MenuRow.Option {
        val value = shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE
        return MenuRow.Option(ShaderOptions.PRESET_LABEL, ShaderOptions.PRESET, ShaderBrowse.label(value, presets), detail = ShaderOptions.PRESET_INFO, opensList = true)
    }

    /** The row of a preset's live preview strip: its name between the arrows. */
    private fun presetStripRow(): MenuRow.Option {
        val value = shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE
        return MenuRow.Option(ShaderOptions.PRESET_LABEL, ShaderOptions.PRESET, ShaderBrowse.label(value, presets), visual = true)
    }

    /**
     * The picker's level at [path]: a row per folder (a group with what its shaders do) and per preset, the one in use
     * marked and, when it is on this level, highlighted; a group's description stands over its presets.
     */
    private fun browsePage(path: String): MenuPage {
        val current = shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE
        val entries = ShaderBrowse.entries(presets, path)
        val rows = entries.map { entry ->
            when (entry) {
                is ShaderBrowse.Folder -> MenuRow.Submenu(entry.label, PageKind.ShaderBrowse(entry.path), entry.info)
                is ShaderBrowse.Preset ->
                    MenuRow.Submenu(if (ShaderBrowse.isCurrent(entry, current)) "${entry.label}  $IN_USE_MARK" else entry.label, PageKind.ShaderPick(entry.value))
            }
        }
        val selected = inUseOn(path).takeIf { it >= 0 } ?: ShaderBrowse.holding(presets, path, current).coerceAtLeast(0)
        return MenuPage(PageKind.ShaderBrowse(path), ShaderBrowse.title(path), rows, selected = selected, intro = ShaderBrowse.intro(path))
    }

    /** The row of the preset in use on the picker's level at [path], or -1 when it is not there. */
    private fun inUseOn(path: String): Int {
        val current = shaders[ShaderOptions.PRESET] ?: ShaderOptions.NONE
        return ShaderBrowse.entries(presets, path).indexOfFirst { it is ShaderBrowse.Preset && ShaderBrowse.isCurrent(it, current) }
    }

    /**
     * A on a picker preset: it is used now, and (but for None, which has nothing to look at) its preview strip comes up
     * so the picture shows undimmed ([previewsShader]); B there comes back to the list.
     */
    private fun pickShader(value: String): MenuEffect? {
        val effect = setFrontendValue(ShaderOptions.PRESET, value)
        if (value != ShaderOptions.NONE && state.page.kind is PageKind.ShaderBrowse && previewsShader()) push(adjustPage(ShaderOptions.PRESET))
        return effect
    }

    /**
     * A picked shader gets the preview strip: not in the dual-screen panel, where the picture is on the other display and
     * shows the pick as it is, unless a DS or 3DS game shades its touch screen too (Shader Screens Both), which is the
     * panel's own display.
     */
    private fun previewsShader(): Boolean = !inPanel || shadesTouchScreen()

    /** A DS or 3DS game whose shader draws on its touch screen too (Shader Screens Both). */
    private fun shadesTouchScreen(): Boolean =
        consoleRows().any { it.key == NdsOptions.SHADER_SCREENS } && frontend[NdsOptions.SHADER_SCREENS] == NdsOptions.SHADER_BOTH

    /**
     * The shader's preview strip is up over a touch screen it shades: on a DS / 3DS split the host gives the touch screen
     * back to its display meanwhile, so the shader shows on both screens while one is picked.
     */
    val touchPreview: Boolean get() = state.page.kind == PageKind.Adjust(ShaderOptions.PRESET) && shadesTouchScreen()

    private fun paramRow(p: ShaderParam): MenuRow.Option {
        val value = shaders[ShaderOptions.paramKey(p.id)] ?: ShaderOptions.format2(p.default)
        val choices = ShaderOptions.paramChoices(p)
        return MenuRow.Option(p.label, ShaderOptions.paramKey(p.id), value, visual = true, choices = choices, index = choices.indexOf(value))   // compact: no line
    }

    /** The one row an Adjust page shows for [key]: a frontend setting, the preset, or a parameter. */
    private fun adjustPage(key: String): MenuPage {
        val row = when {
            key == ShaderOptions.PRESET -> presetStripRow()
            ShaderOptions.paramId(key) != null ->
                paramRow(checkNotNull(params.firstOrNull { ShaderOptions.paramKey(it.id) == key }) { "not an active parameter: $key" })
            else -> frontendRow(checkNotNull(optionFor(key)) { "not a frontend key: $key" })
        }
        return MenuPage(PageKind.Adjust(key), row.label, listOf(row))
    }

    private fun frontendRow(o: FrontendOption): MenuRow.Option =
        if (o.key in layoutLocked) {
            MenuRow.Option(o.label, o.key, UNAVAILABLE, LAYOUT_SKIN_LINE, detail = LAYOUT_SKIN_INFO)
        } else if (softwareLocked(o.key)) {
            val value = ConsoleSettings.fitted(o, frontend[o.key] ?: o.default).second
            MenuRow.Option(o.label, o.key, o.labelOf(value), NdsOptions.SOFTWARE_NOTE)
        } else if (o.atLaunch) {
            // A change would do nothing until the next start, and is lost then unless saved: changed in Game Settings. Its
            // description stays there too: some depend on the phone (Graphics API's Auto), which this menu doesn't know.
            val value = ConsoleSettings.fitted(o, frontend[o.key] ?: o.default).second
            MenuRow.Option(o.label, o.key, o.labelOf(value), AT_LAUNCH_LINE, detail = AT_LAUNCH_INFO, enabled = false)
        } else {
            val value = ConsoleSettings.fitted(o, frontend[o.key] ?: o.default).second
            val values = if (o.key == FrontendOptions.OVERLAY) FrontendOptions.choices(o.key, overlays) else o.values
            // The row's brief line (none: compact); the full text in its info popup.
            val now = nds3dNow
            val wireless = localWirelessNow
            val shown = when {
                o.key == Res3dConsole.forTag(frontendTag)?.modeKey && now != null && value != Nds3dMode.PERFORMANCE.value -> "${o.labelOf(value)} · ${now}x now"
                o.key in LOCAL_WIRELESS_KEYS && wireless != null && value == N3dsOptions.LOCAL_WIRELESS_ON -> "${o.labelOf(value)} · $wireless"
                else -> o.labelOf(value)
            }
            MenuRow.Option(
                o.label, o.key, shown, o.brief, visual = o.visual,
                choices = values.map(o::labelOf), index = values.indexOf(value), detail = o.info,
            )
        }

    // ------------------------------------------------------------------ Options → Controls → Shortcuts

    /**
     * Controls → Shortcuts ([base]), this console's or game's [overrides] over it (the resolved config's `nx_bind_*`, or
     * what this page set since launch), the console's hotkeys ([claimed]: [ConsoleHotkeys.claimed]) and whether the core
     * can rewind, hear a mic and save states (no rows for what it can't). Refreshes an open Shortcuts page.
     */
    fun setShortcuts(base: ShortcutSet, overrides: ShortcutOverrides, claimed: List<ClaimedInput>, canRewind: Boolean, canMic: Boolean = false, canSaveStates: Boolean = true) {
        shortcutBase = base
        shortcutOverrides = overrides
        shortcutRewind = canRewind
        shortcutMic = canMic
        shortcutStates = canSaveStates
        // A new capture only for new hotkeys: the old one's held keys must keep their releases swallowed.
        if (claimed != shortcutClaimed) { shortcutClaimed = claimed; capture.cancel(); capture = ShortcutCapture(claimed); capturing = null }
        refreshShortcutsPage()
    }

    /**
     * Controls → Turbo's values ([base]) and this console's or game's [overrides] over them (the resolved config's
     * `nx_turbo_*`, or what the Turbo page set since launch). Refreshes an open Turbo page.
     */
    fun setTurbo(base: TurboValues, overrides: TurboValues) {
        turboBase = base
        turboOverrides = overrides
        refreshShortcutsPage()
    }

    /**
     * A pad skin or its bare buttons are drawn ([drawn]): with no controller attached Options → Controls offers Adjust
     * buttons (the editor for the layout being played). Rebuilds the pages it shows on.
     */
    fun setPadDrawn(drawn: Boolean) {
        if (drawn == padDrawn) return
        padDrawn = drawn
        refreshRoot()
    }

    /** Whether a controller is [connected]; one going away ends a wait. Refreshes an open Shortcuts page. */
    fun setControllerConnected(connected: Boolean) {
        if (connected == controllerConnected) return
        controllerConnected = connected
        if (!connected) endWait()
        refreshShortcutsPage()
        refreshButtonMappingPage()
        refreshRoot()   // Adjust buttons comes and goes with it
    }

    /**
     * Whether the host should give this raw key's press ([down]) or release to [captureKey] instead of the menu: every
     * key while a row waits, and the release of one pressed since ([ShortcutCapture.takes]), so MENU's release after
     * MENU+R1 or B's after a cancel never reach the menu. A key repeat it takes the host drops.
     */
    fun takesKey(keyCode: Int, down: Boolean): Boolean = capture.takes(keyCode, down) || takesMapKey(keyCode, down)

    private fun takesMapKey(keyCode: Int, down: Boolean): Boolean =
        keyCode !in ShortcutCapture.SYSTEM && (keyCode in mapHeld || (down && mapping != null))

    /**
     * A raw key the host gave press to bind ([takesKey]): [MenuEffect.ShortcutsChanged] when it bound the waiting row. A
     * button or combo the console's hotkeys use (or the SELECT+START menu chord) is refused, saying which hotkey has it
     * (built-in hotkeys win); B or Back alone cancels. On the Button Mapping page a pad key binds the waiting row
     * ([MenuEffect.SetButtonMap]); any other key (and one the console keeps: [ButtonMap.binds]) is
     * refused, and Back cancels (B is a key to bind there).
     */
    fun captureKey(keyCode: Int, down: Boolean): MenuEffect? {
        if (takesMapKey(keyCode, down)) return captureMapKey(keyCode, down)
        val result = capture.onKey(keyCode, down) ?: return null
        val action = capturing ?: return null
        capturing = null
        return when (result) {
            is CaptureResult.Bound -> setBindOverride(shortcutOverrides.withBinding(action, result.binding))
            is CaptureResult.Refused -> { refreshShortcutsPage(); push(message(action.label(quitSaves), result.reason)); null }
            CaptureResult.Cancelled -> { refreshShortcutsPage(); null }
        }
    }

    private fun startCapture(action: ShortcutAction) {
        capture.start()
        capturing = action
        refreshShortcutsPage()
    }

    private fun cancelCapture() {
        endWait()
        refreshShortcutsPage()
        refreshButtonMappingPage()
    }

    private fun waiting() = capturing != null || mapping != null

    /** Ends a wait without a binding; the keys already down keep their releases swallowed ([takesKey]). */
    private fun endWait() {
        mapping = null
        mapRefused = false
        if (capturing == null) return
        capture.cancel()
        capturing = null
    }

    /** X: row [index]'s action or touch button set to None here. */
    private fun clearShortcut(index: Int): MenuEffect? {
        val key = (state.page.rows.getOrNull(index) as? MenuRow.Option)?.key ?: return null
        bindAction(key)?.let { a ->
            if (a in shortcutOverrides.bindings && shortcutOverrides.bindings[a] == null) return null
            return setBindOverride(shortcutOverrides.withBinding(a, null))
        }
        return touchSlot(key)?.let { setTouchOverride(it, null) }
    }

    /** Y: row [index] follows Controls → Shortcuts or Controls → Turbo again (its override dropped); null when it already does. */
    private fun defaultShortcut(index: Int): MenuEffect? {
        val key = (state.page.rows.getOrNull(index) as? MenuRow.Option)?.key ?: return null
        turboKey(index)?.let { k -> return if (k in turboOverrides.values) setTurboOverride(turboOverrides.inheriting(k)) else null }
        val next = bindAction(key)?.takeIf { it in shortcutOverrides.bindings }?.let(shortcutOverrides::inheriting)
            ?: touchSlot(key)?.takeIf { it in shortcutOverrides.touch }?.let(shortcutOverrides::inheriting)
            ?: return null
        return setBindOverride(next)
    }

    private fun setTouchOverride(slot: TouchSlot, action: ShortcutAction?): MenuEffect? {
        if (slot in shortcutOverrides.touch && shortcutOverrides.touch[slot] == action) return null
        return setBindOverride(shortcutOverrides.withTouch(slot, action))
    }

    private fun setBindOverride(next: ShortcutOverrides): MenuEffect {
        shortcutOverrides = next
        refreshShortcutsPage()
        return MenuEffect.ShortcutsChanged(next)
    }

    /** Turbo value [key] set to [value] here; null when it already is. */
    private fun setTurboValue(key: String, value: String): MenuEffect? =
        if (turboOverrides.values[key] == value) null else setTurboOverride(turboOverrides.with(key, value))

    private fun setTurboOverride(next: TurboValues): MenuEffect {
        turboOverrides = next
        refreshShortcutsPage()
        return MenuEffect.TurboChanged(next)
    }

    /** [o]'s value in effect: set here, else Controls → Turbo's, else its default. */
    private fun turboValue(o: FrontendOption): String = turboOverrides.values[o.key] ?: turboBase.values[o.key] ?: o.default

    /** The turbo value key of row [index] on the Turbo page; null for any other row or page. */
    private fun turboKey(index: Int): String? = (state.page.rows.getOrNull(index) as? MenuRow.Option)?.key
        ?.takeIf { state.page.kind == PageKind.Turbo && TurboOptions.row(it, frontendTag) != null }

    /** The pages whose rows bind shortcuts by press: Shortcuts and Turbo. */
    private fun bindsShortcuts(kind: PageKind) = kind == PageKind.Shortcuts || kind == PageKind.Turbo

    private fun bindAction(key: String): ShortcutAction? =
        if (key.startsWith(BIND_KEY_PREFIX)) ShortcutAction.fromKey(key.removePrefix(BIND_KEY_PREFIX)) else null

    private fun touchSlot(key: String): TouchSlot? =
        if (key.startsWith(TOUCH_KEY_PREFIX)) TouchSlot.entries.firstOrNull { it.key == key.removePrefix(TOUCH_KEY_PREFIX) } else null

    /**
     * What a touch button can do here: None, then every action the core has (no rewind ones without rewind, no save-state
     * ones without save states) a touch button can do.
     */
    private fun touchChoices(): List<ShortcutAction?> =
        listOf<ShortcutAction?>(null) + ShortcutAction.entries.filter { (shortcutRewind || !it.rewind) && (shortcutStates || !it.saveState) && it.touch }

    private fun refreshShortcutsPage() {
        state = state.copy(stack = state.stack.map { p ->
            when (p.kind) {
                PageKind.Shortcuts -> rebuilt(p, shortcutsPage()).copy(footer = SHORTCUTS_FOOTER)
                PageKind.Turbo -> rebuilt(p, turboPage()).copy(footer = SHORTCUTS_FOOTER)
                else -> p
            }
        })
    }

    private fun effectiveShortcuts() = Shortcuts.effective(shortcutBase, shortcutOverrides, shortcutClaimed, shortcutRewind, shortcutMic, shortcutStates)

    private fun shown(value: String, inherited: Boolean) = if (inherited) "$value$DEFAULT_SUFFIX" else value

    /**
     * [a]'s bind row: what fires here, marked "(default)" while it inherits Controls → Shortcuts; on a button the
     * console's hotkeys use, Unavailable with the hotkey as its line (built-in hotkeys win); waiting, a prompt.
     */
    private fun bindRow(a: ShortcutAction, effective: EffectiveShortcuts): MenuRow.Option {
        val key = BIND_KEY_PREFIX + a.key
        val blocked = effective.blocked[a]
        return when {
            a == capturing -> MenuRow.Option(a.label(quitSaves), key, SHORTCUT_PROMPT, CAPTURE_LINE)
            blocked != null -> MenuRow.Option(a.label(quitSaves), key, UNAVAILABLE, blocked.note)
            else -> MenuRow.Option(a.label(quitSaves), key, shown(effective.bindings[a]?.let(KeyLabels::label) ?: NONE_LABEL, a !in shortcutOverrides.bindings))
        }
    }

    /**
     * One bind row per action but turbo fire's (no rewind rows without rewind), then the touch buttons, each marked
     * "(default)" while it inherits Controls → Shortcuts. With no controller the bind rows give way to
     * [SHORTCUTS_NO_CONTROLLER] as the page's intro; their overrides stay.
     */
    private fun shortcutsPage(): MenuPage {
        val effective = effectiveShortcuts()
        val binds = if (!controllerConnected) emptyList()
        else ShortcutAction.entries.filter { !it.firesTurbo && it.offered(shortcutRewind, shortcutMic, shortcutStates) }.map { bindRow(it, effective) }
        val choices = touchChoices()
        val touch = TouchSlot.entries.map { t ->
            val action = effective.touch[t]
            MenuRow.Option(
                t.label, TOUCH_KEY_PREFIX + t.key, shown(action?.label ?: NONE_LABEL, t !in shortcutOverrides.touch),
                choices = choices.map { it?.label ?: NONE_LABEL }, index = choices.indexOf(action),
            )
        }
        return MenuPage(PageKind.Shortcuts, SHORTCUTS_LABEL, binds + touch, footer = SHORTCUTS_FOOTER, intro = if (controllerConnected) "" else SHORTCUTS_NO_CONTROLLER)
    }

    /**
     * Hold Turbo's bind row, the turbo values (each marked "(default)" while it inherits Controls → Turbo), then the Toggle
     * Turbo bind rows. With no controller only the values, [TURBO_NO_CONTROLLER] as the page's intro; the bindings stay.
     */
    private fun turboPage(): MenuPage {
        val effective = effectiveShortcuts()
        fun binds(actions: List<ShortcutAction>) = if (controllerConnected) actions.map { bindRow(it, effective) } else emptyList()
        val values = TurboOptions.rows(frontendTag).map { o ->
            val value = turboValue(o)
            MenuRow.Option(
                o.label, o.key, shown(o.labelOf(value), o.key !in turboOverrides.values), o.brief,
                choices = o.values.map(o::labelOf), index = o.values.indexOf(value), detail = o.info,
            )
        }
        val rows = binds(listOf(ShortcutAction.HOLD_TURBO)) + values + binds(ShortcutAction.turboToggles(frontendTag))
        return MenuPage(PageKind.Turbo, TURBO_LABEL, rows, footer = SHORTCUTS_FOOTER, intro = if (controllerConnected) "" else TURBO_NO_CONTROLLER)
    }

    // ------------------------------------------------------------------ Options → Controls → Button Mapping

    /**
     * This console's or game's button [map] (the resolved config's `nx_map_*`, or what the page set since launch), and
     * the Wii controller ([wiiPad]) and New 3DS controls ([newControls]) the rows are labelled for; [gameCube]: a
     * GameCube disc under the Wii tag, which gets the GameCube's rows. Refreshes an open Button Mapping page.
     */
    fun setButtonMap(map: ButtonMap, wiiPad: WiiPad?, newControls: Boolean, gameCube: Boolean = false) {
        mapWiiPad = wiiPad
        mapNewControls = newControls
        mapGameCube = gameCube
        buttonMap = map.keeping(ButtonMap.locked(mapTag()))
        refreshButtonMappingPage()
    }

    private fun startMapping(job: MapKey) {
        mapping = job
        mapRefused = false
        refreshButtonMappingPage()
    }

    private fun captureMapKey(keyCode: Int, down: Boolean): MenuEffect? {
        if (!down) { mapHeld -= keyCode; return null }
        mapHeld += keyCode
        val job = mapping ?: return null
        if (keyCode == KeyCodes.BACK) { endWait(); refreshButtonMappingPage(); return null }
        val physical = MapKey.ofKeyCode(keyCode)?.takeIf { ButtonMap.binds(mapTag(), it) }
        if (physical == null) { mapRefused = true; refreshButtonMappingPage(); return null }
        mapping = null
        mapRefused = false
        return setMap(buttonMap.bind(job, physical)) ?: run { refreshButtonMappingPage(); null }
    }

    private fun setMap(next: ButtonMap): MenuEffect? {
        if (next == buttonMap) return null
        buttonMap = next
        refreshButtonMappingPage()
        return MenuEffect.SetButtonMap(next)
    }

    private fun mapJob(key: String): MapKey? =
        if (key.startsWith(MAP_KEY_PREFIX)) MapKey.entries.firstOrNull { it.name == key.removePrefix(MAP_KEY_PREFIX) } else null

    private fun mapTag() = if (mapGameCube) "GC" else frontendTag

    private fun mapRows() = ButtonMapRows.rowsFor(mapTag(), mapWiiPad, mapNewControls)

    private fun refreshButtonMappingPage() {
        state = state.copy(stack = state.stack.map { p -> if (p.kind == PageKind.ButtonMapping) rebuilt(p, buttonMappingPage()).copy(footer = SHORTCUTS_FOOTER) else p })
    }

    /**
     * One row per button the console has, showing the physical key that does its job (dimmed where the console keeps the
     * key); the row waiting for a key says so. Then the console's built-in combos, dimmed, and Reset to default.
     */
    private fun buttonMappingPage(): MenuPage {
        val rows = mapRows().map { r ->
            val key = MAP_KEY_PREFIX + r.job.name
            if (r.job == mapping) MenuRow.Option(r.label, key, SHORTCUT_PROMPT, if (mapRefused) mapRefusedLine(mapTag()) else MAP_CAPTURE_LINE)
            else MenuRow.Option(r.label, key, buttonMap.keyFor(r.job).label, enabled = !r.locked)
        }
        val combos = ButtonMapRows.combos(mapTag()).mapIndexed { i, c ->
            MenuRow.Option(c.label, MAP_COMBO_KEY_PREFIX + i, c.keys(buttonMap), enabled = false)
        }
        return MenuPage(
            PageKind.ButtonMapping, BUTTON_MAPPING_LABEL,
            rows + combos + MenuRow.Action(RESET_BUTTON_MAP_LABEL, MenuAction.RESET_BUTTON_MAP),
            footer = SHORTCUTS_FOOTER,
        )
    }

    private fun saveChangesPage() = MenuPage(
        PageKind.SaveChanges, "Save Changes",
        listOf(
            MenuRow.Action("Save for console", MenuAction.SAVE_FOR_CONSOLE),
            MenuRow.Action("Save for game", MenuAction.SAVE_FOR_GAME),
            MenuRow.Action("Restore defaults", MenuAction.RESTORE_DEFAULTS),
        ),
        footer = statusText(),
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
        return MenuPage(PageKind.CoreOptions, EMULATOR_LABEL, rows, intro = CORE_OPTIONS_INTRO)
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

    private fun statusText() = when (status) {
        ConfigSource.NONE -> "Using defaults."
        ConfigSource.CONSOLE -> "Using console config."
        ConfigSource.GAME -> "Using game config."
    }

    companion object {
        const val SHORTCUTS_LABEL = "Shortcuts"
        const val TURBO_LABEL = "Turbo"
        const val USE_TOP_SCREEN_LABEL = "Use top screen"
        const val SHORTCUTS_FOOTER = "Changes here apply to this console or game. Save them with Save Changes."
        const val BIND_KEY_PREFIX = "nx:bind:"
        const val TOUCH_KEY_PREFIX = "nx:touch:"
        const val BUTTON_MAPPING_LABEL = "Button Mapping"
        const val MAP_KEY_PREFIX = "nx:map:"
        /** A built-in combo's row on the Button Mapping page: shown, never bound. */
        const val MAP_COMBO_KEY_PREFIX = "nx:combo:"
        const val RESET_BUTTON_MAP_LABEL = "Reset to default"
        /** The waiting Button Mapping row's line: B binds there, so Back cancels. */
        const val MAP_CAPTURE_LINE = "Press Back to cancel"
        /** The refusal of a key the Button Mapping page can't bind: the keys [tag]'s page binds ([ButtonMap.binds]). */
        fun mapPickNote(tag: String): String {
            val keys = MapKey.PHYSICAL.filter { ButtonMap.binds(tag, it) }.map { it.label }
            return "Pick ${keys.dropLast(1).joinToString(", ")} or ${keys.last()}"
        }
        /** The waiting row's line after a key that can't bind: the wait goes on. */
        fun mapRefusedLine(tag: String): String = "${mapPickNote(tag)}. Back cancels."
        /** A Shortcuts or Turbo row inheriting Controls → Shortcuts or Controls → Turbo. */
        const val DEFAULT_SUFFIX = " (default)"
        private val LOCAL_WIRELESS_KEYS = setOf(NdsOptions.LOCAL_WIRELESS, N3dsOptions.LOCAL_WIRELESS)
        private const val NONE_LABEL = "None"
        const val UNAVAILABLE = "Unavailable"
        /** The waiting bind row's line: B cancels (the hint says so). */
        const val CAPTURE_LINE = "Hold MENU for a combo"
        const val DISC_KEY = "nx:disc"
        const val DISC_LABEL = "Disc"
        const val DISC_INFO = "Left and right change the disc in the drive,\nas opening the lid and swapping it would."
        // Presses while the menu is open never claim a slot.
        const val PLAYERS_FOOTER = "Close the menu, then press a button\non a new controller to join."
        const val ADJUST_BUTTONS_LABEL = "Adjust buttons"
        const val NO_LOCKED = "Everything unlocked.\nTurn off Locked only to see them all."
        /** A layout row the pad skin ignores ([layoutLocked]): its line and its info. */
        const val LAYOUT_SKIN_LINE = "The pad skin places the screens"
        const val AT_LAUNCH_LINE = "Change in Game Settings: applies the next time the game starts"
        const val AT_LAUNCH_INFO = "The game reads this when it starts, so it can't change here. Set it for this game in " +
            "Game Settings (MENU on the game in the list), or for the console in Emulator Settings."
        const val LAYOUT_SKIN_INFO = "The pad skin lays the two screens out here.\nTurn Pad skin off to use this layout."
        private const val RESET_TEXT = "Progress since your last save will be lost."
        private const val QUIT_TEXT = "Save & Quit keeps your place for next time. Quit keeps the last resume point."
        private val PLACED_SCREENS_HIDE = setOf(FrontendOptions.OVERLAY, FrontendOptions.OFFSET_X, FrontendOptions.OFFSET_Y)
        private const val NO_LIVE_OPTIONS = "This emulator has no options that\ncan be changed while running."

        /** The core's options, on the Options page and outside the game: "Emulator" (the app's word for a core). */
        const val EMULATOR_LABEL = "Emulator"

        /** The Emulator page's line (the core's options): only live options are here, and where the ones read at start are. */
        internal const val CORE_OPTIONS_INTRO = "Only options that change while you play are listed. For the rest, which apply when a " +
            "game starts, use Game Settings in the game's context menu, or Tools → Settings → Emulation → Default settings."
        private const val NO_CATEGORY_OPTIONS = "This category has no options."
    }
}
