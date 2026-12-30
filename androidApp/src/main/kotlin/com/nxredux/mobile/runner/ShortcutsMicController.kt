package com.nxredux.mobile.runner

import com.nxredux.mobile.R
import com.nxredux.mobile.options.AudioOptions
import com.nxredux.mobile.options.TurboOptions
import com.nxredux.mobile.options.TurboSettings
import com.nxredux.mobile.options.TurboValues
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.shortcuts.ClaimedInput
import com.nxredux.mobile.shortcuts.ConsoleHotkeys
import com.nxredux.mobile.shortcuts.EffectiveShortcuts
import com.nxredux.mobile.shortcuts.ShortcutAction
import com.nxredux.mobile.shortcuts.ShortcutOverrides
import com.nxredux.mobile.shortcuts.ShortcutSet
import com.nxredux.mobile.shortcuts.Shortcuts
import com.nxredux.mobile.shortcuts.SpeedEffect
import com.nxredux.mobile.shortcuts.TouchSlot
import com.nxredux.mobile.ui.ingame.GamePanelModel
import com.nxredux.mobile.ui.ingame.InGameMenuModel
import com.nxredux.mobile.ui.ingame.TouchShortcut
import com.nxredux.mobile.ui.ingame.touchShortcutLabel
import com.nxredux.mobile.ui.ingame.visibleTouchShortcuts
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.pad.PadMic
import android.os.SystemClock
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What [ShortcutsMicController] needs from [GameActivity]: the state its shortcuts and mic follow, and the actions a
 * shortcut runs (speed, reset, quit, slots), which stay the activity's.
 */
internal interface ShortcutsMicHost : GameScreenHost {
    val settings: AndroidAppSettings
    val speed: SpeedController
    val menuOpen: Boolean
    /** The game is held for the Game Switcher, its picture on a card. */
    val switcherHolds: Boolean
    fun corePaused(): Boolean
    val canRewind: Boolean
    val saveStates: SaveStates?
    var lastSlotCache: Int?
    fun askReset()
    fun quitGame(chosen: Boolean, autoState: Boolean)
    fun saveToSlot(slot: Int)
    fun loadFromSlot(slot: Int)
    fun openSwitcher()
    /** Shows [text] over the picture for [ms]. */
    fun showNotice(text: String, ms: Long)
    /** Presses the game's Hold Turbo Button as turbo while [down]; the release lets go of what the press pressed. */
    fun holdTurbo(down: Boolean)
    /** The game's frontend values: its Game Settings → Audio → Mic button ([AudioOptions.MIC_BUTTON]) among them. */
    val frontendValues: Map<String, String>
    fun applyFrontend(values: Map<String, String>)
    fun persistGameKey(key: String, value: String, failure: String)
}

/**
 * The game's shortcuts (bound keys, the touch shortcut buttons, a pad skin's SAVE / LOAD / REWIND / FAST), the DS / 3DS
 * Mic toggle and the turbo fire toggles. Built at launch ([launch]); the actions themselves (speed, reset, quit, slots)
 * stay [host]'s. Main thread. Constructed with the activity: [micPrompt] must be registered before it is created.
 */
internal class ShortcutsMicController(
    private val host: ShortcutsMicHost,
    private val padLayout: PadLayoutController,
    private val renderer: FrontendRenderer,
    private val menu: InGameMenuController,
    private val dual: DualScreenController,
) {
    /** The core hears a mic ([CoreDescriptor.microphone]: DS, DSi, 3DS); false until the launch resolves the core. */
    var canMic = false
        private set
    // The core saves states ([CoreDescriptor.saveStates]): without, no save-state shortcut, touch button or panel tile.
    private var canSaveStates = true
    /**
     * The session's Mic toggle ([MicControl]), made at launch for a mic core only; null for every other core, so every
     * mic path (pad button, tile, binding, source) is inert. Off at every launch; [applyMic] pushes it everywhere.
     */
    private var mic: MicControl? = null
    /** The pad's mic button, snapshot state read in the pads' composition ([padMic]): set by [applyMic]. */
    private val padMicState = mutableStateOf<PadMic?>(null)
    // RECORD_AUDIO, asked from the Mic toggle only ([setMic]): the answer is pushed at once, so a denial gives noise.
    private val micPrompt = host.activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        mic?.setGranted(granted)
        applyMic()
    }
    private val micAccess by lazy { AndroidMicAccess(host.activity) { micPrompt.launch(android.Manifest.permission.RECORD_AUDIO) } }
    /** The session's turbo fire ([TurboControl]): none at every launch. */
    private var turbo = TurboControl()
    // What [applyShortcuts] last built: the touch buttons' actions ([refreshTouchShortcuts]).
    private var effectiveShortcuts: EffectiveShortcuts? = null
    /** The touch shortcut buttons the pads draw: snapshot state, read in the pads' composition. */
    private val touchShortcuts = mutableStateOf<Map<TouchSlot, TouchShortcut>>(emptyMap())
    // Each touch button's action while its press lasts: the release ends what the press started, even if the slot's
    // action changed meanwhile.
    private val touchHeld = HashMap<TouchSlot, ShortcutAction>()
    /** Controls → Shortcuts with this console's and game's `nx_bind_*` over it, read at launch; null before. */
    var shortcutKeys: ShortcutKeys? = null
        private set
    // What [shortcutKeys] is built from ([applyShortcuts]): Controls → Shortcuts and the console's hotkeys, read at launch
    // (neither can change while the game runs), and this console's or game's overrides, which the in-game Shortcuts page
    // edits live and Save Changes writes.
    private var shortcutBase = ShortcutSet.EMPTY
    private var shortcutClaimed: List<ClaimedInput> = ConsoleHotkeys.always
    var shortcutOverrides: ShortcutOverrides = ShortcutOverrides.NONE
        private set
    // Controls → Turbo's values, read at launch, and this console's or game's over them, edited live.
    private var turboBase = TurboValues.NONE
    var turboOverrides: TurboValues = TurboValues.NONE
        private set

    /** Turbo fire as the game reads it now: the cadence and the button Hold Turbo fires. */
    val turboSettings: TurboSettings get() = turboOverrides.over(turboBase)

    /**
     * The launch's shortcuts and Mic toggle. Shortcuts: the base with this console's and game's [overrides], less what a
     * built-in hotkey owns. netplay: they stay bound but do nothing, as fast forward, rewind and reset would desync the
     * players. A link session's end turns them back on ([onSessionEnded]); a lockstep session's does not: the game played
     * on alone after it keeps them off, as it has no save states. DS / 3DS: the Mic toggle, off; netplay hides it (as the
     * speed shortcuts) until a link session's end. Turbo fire: none; netplay ignores its toggles until a link session's end;
     * its values: Controls → Turbo's with this console's and game's [turboValues] over them.
     */
    fun launch(microphone: Boolean, netplay: Boolean, tag: String, overrides: ShortcutOverrides, turboValues: TurboValues, saveStates: Boolean) {
        canMic = microphone
        canSaveStates = saveStates
        mic = if (canMic) MicControl(micAccess.usable).apply {
            setGranted(micAccess.granted())
            setAsked(host.settings.micAsked)
            setSession(netplay = netplay)
        } else null
        turbo = TurboControl().apply { setSession(netplay = netplay) }
        coreTurbo = TurboOptions.coreTurbo(tag)
        coreTurboCodes = coreTurbo.entries.mapNotNull { (from, to) ->
            val f = PadKeymap.keyCodeFor(from) ?: return@mapNotNull null
            val t = PadKeymap.keyCodeFor(to) ?: return@mapNotNull null
            f to t
        }.toMap()
        shortcutBase = Shortcuts.decodeBase(host.settings.shortcuts)
        shortcutClaimed = ConsoleHotkeys.claimed(tag)
        turboBase = TurboValues.decode(host.settings.turbo)
        applyShortcuts(overrides)
        applyTurbo(turboValues)
        applyMic()
    }

    /** A link session ended and the game is a local one: the Mic toggle shows again, off, and turbo toggles work. */
    fun onSessionEnded() {
        mic?.setSession(netplay = false)
        turbo.setSession(netplay = false)
        applyMic()
        refreshTouchShortcuts()
    }

    /** The permission may have been granted or revoked in Android's settings meanwhile: live or noise again. */
    fun onResume() {
        mic?.setGranted(micAccess.granted())
        pushMicSource(foreground = true)
    }

    /** A bound button's or a touch shortcut's press or release: held for the Game Switcher, the game takes no press, as under its menu. */
    fun onShortcut(action: ShortcutAction, down: Boolean) {
        if (down && host.switcherHolds) return   // a release always goes through: a held action must not stick
        // Hidden, nothing on the pad would show the mic is on: the binding says where to show it instead.
        if (action == ShortcutAction.TOGGLE_MIC) {
            if (down && mic != null) { if (buttonShown()) toggleMic() else host.toast("Show the mic button in Game Settings → Audio or from the Mic tile first") }
            return
        }
        action.turbo?.let { button ->
            // The core already fires this button as turbo: the pages offer no such toggle, an app-wide binding does nothing.
            if (down && button !in coreTurbo) toggleTurbo(action, button)
            return
        }
        if (action == ShortcutAction.HOLD_TURBO) {
            if (!down || turbo.allowed) host.holdTurbo(down)
            return
        }
        when (host.speed.onAction(action, down)) {
            SpeedEffect.AskReset -> host.askReset()
            SpeedEffect.SaveAndQuit -> host.quitGame(chosen = true, autoState = true)   // the menu's Save & Quit
            SpeedEffect.SaveState -> quickState(save = true)
            SpeedEffect.LoadState -> quickState(save = false)
            SpeedEffect.GameSwitcher -> host.openSwitcher()
            null -> Unit
        }
    }

    /** Whether [button]'s presses fire turbo now (its Toggle Turbo shortcut turned it on). */
    fun isTurbo(button: NxButton): Boolean = button in turbo.buttons

    // The game's core turbo buttons ([TurboOptions.coreTurbo]) and their keycodes, each with the one it pulses.
    private var coreTurbo: Map<NxButton, NxButton> = emptyMap()
    private var coreTurboCodes: Map<Int, Int> = emptyMap()

    /** The button Hold Turbo fires: a core turbo button set as Hold Turbo Button fires the button it pulses. */
    val holdTurboButton: NxButton get() = turboSettings.button.let { coreTurbo[it] ?: it }

    /**
     * The core turbo buttons' keycodes the app fires as turbo instead, each with the keycode it pulses: only while TA / TB
     * Turbo is App and turbo may fire (netplay leaves them to the core, the same on both sides).
     */
    val appTurboCodes: Map<Int, Int> get() = if (coreTurboCodes.isNotEmpty() && turbo.allowed && turboSettings.appTurbo) coreTurboCodes else emptyMap()

    private fun toggleTurbo(action: ShortcutAction, button: NxButton) {
        val on = turbo.toggle(button) ?: return
        host.showNotice("${touchShortcutLabel(action)} ${if (on) "on" else "off"}", TURBO_NOTICE_MS)
        refreshTouchShortcuts()
    }

    /** Save state / Load state from a shortcut: the save-state slot last used, as the in-game menu's. */
    private fun quickState(save: Boolean) {
        if (host.quitting) return   // the quit's resume point is being written: no slot moves under it
        val ss = host.saveStates ?: run { host.toast("Save states are off here"); return }
        val go = { slot: Int -> if (save) host.saveToSlot(slot) else host.loadFromSlot(slot) }
        host.lastSlotCache?.let { return go(it) }
        // Cold cache (the launch's strip refresh has not landed): the pointer file is read off the main thread.
        host.lifecycleScope.launch {
            val slot = withContext(Dispatchers.IO) { ss.lastSlot() }
            go(host.lastSlotCache ?: slot.also { host.lastSlotCache = it })
        }
    }

    val padShortcuts: Map<TouchSlot, TouchShortcut> get() = touchShortcuts.value

    /**
     * A touch button is set for this game (a rewind one only with the Rewind row on), shown or not: a netplay session
     * hides them but keeps the skin's strip, so the screen does not move as one starts.
     */
    var stripUsed: Boolean = false
        private set

    /** A pad skin's SAVE / LOAD (the last-used slot), REWIND (held) or FAST (toggled), as the touch shortcuts go. */
    fun onSkinShortcut(action: SkinAction, down: Boolean) {
        if (down && (host.menuOpen || host.quitting)) return   // a release always goes through: a held REWIND must not stick
        when (action) {
            SkinAction.SAVE, SkinAction.LOAD -> if (down) quickState(save = action == SkinAction.SAVE)
            SkinAction.REWIND -> onShortcut(ShortcutAction.HOLD_REWIND, down)
            SkinAction.FAST -> onShortcut(ShortcutAction.TOGGLE_FF, down)
            else -> Unit   // MIC, SWAP: the pad layout's own; the strip's slots go to [onPadShortcut]
        }
    }

    /**
     * A touch shortcut button goes through [onShortcut] as a bound button does: hold while down, toggle on the press.
     * Not while the in-game menu is open (the portrait band stays up and drives it): the menu took the shortcuts.
     */
    fun onPadShortcut(slot: TouchSlot, down: Boolean) {
        if (down) {
            if (host.menuOpen) return
            val action = touchShortcuts.value[slot]?.action ?: return
            touchHeld[slot] = action
            onShortcut(action, true)
        } else {
            touchHeld.remove(slot)?.let { onShortcut(it, false) }
        }
    }

    /** The touch buttons the second-screen panel shows a tile for ([GamePanelModel.panelTouchActions]). */
    fun panelTouchActions(): List<ShortcutAction> =
        GamePanelModel.panelTouchActions(effectiveShortcuts?.touch.orEmpty(), host.speed.rewindShown, canSaveStates)

    /**
     * A panel tile's press or release, as the touch button's: not while the in-game menu is open (it took the shortcuts).
     * Save and Load go to [slot], the one picked on the panel's strip (null: the last used one).
     */
    fun onPanelTouch(action: ShortcutAction, down: Boolean, slot: Int?) {
        if (down && (host.menuOpen || host.quitting)) return   // a release always goes through: a held action must not stick
        val save = action == ShortcutAction.SAVE_STATE
        if (slot != null && (save || action == ShortcutAction.LOAD_STATE)) {
            if (!down) return
            if (host.saveStates == null) { host.toast("Save states are off here"); return }
            if (save) host.saveToSlot(slot) else host.loadFromSlot(slot)
            return
        }
        onShortcut(action, down)
    }

    /**
     * The touch buttons to draw now: after the shortcuts are built ([applyShortcuts]), a session starts or ends, and the
     * speed's tiles change (a toggle's look, the Rewind row).
     */
    fun refreshTouchShortcuts() {
        val speed = host.speed
        val before = touchShortcuts.value.keys
        val stripBefore = stripUsed
        touchShortcuts.value = visibleTouchShortcuts(effectiveShortcuts, speed.output, speed.inSession, rewind = speed.rewindShown, turbo = turbo.buttons)
        stripUsed = visibleTouchShortcuts(effectiveShortcuts, speed.output, netplay = false, rewind = speed.rewindShown).isNotEmpty()
        // A held button that went or changed never sends its release: a Hold Turbo or Hold Rewind must not stick.
        touchHeld.entries.filter { (slot, action) -> touchShortcuts.value[slot]?.action != action }.forEach { (slot, action) ->
            touchHeld.remove(slot)
            onShortcut(action, false)
        }
        padLayout.refreshSkinShortcuts()
        dual.refreshDualPanel()   // its touch buttons' tiles
        // A button coming or going changes the landscape pad's second row, so its height and reach: lay out again. The
        // skin's strip coming or going may leave its layout not fitting: the bare buttons then.
        val root = host.activity.findViewById<View?>(R.id.root)
        if (stripUsed != stripBefore) root?.post { padLayout.onStripChanged() }
        else if (touchShortcuts.value.keys != before) root?.post { renderer.relayoutFrontend() }
    }

    /**
     * This console's or game's shortcut [overrides] now (launch, the in-game Shortcuts page, Restore defaults): the keys
     * are built again. Only while no shortcut key is held: the menu that changes them released them all as it opened.
     */
    fun applyShortcuts(overrides: ShortcutOverrides) {
        shortcutOverrides = overrides
        val effective = Shortcuts.effective(shortcutBase, overrides, shortcutClaimed, host.canRewind, canMic = canMic, canSaveStates = canSaveStates)
        effectiveShortcuts = effective
        shortcutKeys = ShortcutKeys(effective, shortcutClaimed, SystemClock::uptimeMillis)
        refreshTouchShortcuts()
    }

    /** This console's or game's turbo [values] from now on; the core's cadence follows at once. */
    fun applyTurbo(values: TurboValues) {
        turboOverrides = values
        host.retroView?.let { v -> turboSettings.let { v.setTurboCadence(it.period, it.pressedFrames) } }
    }

    /** Hands [model] the shortcuts and turbo values in effect: the bases, this console's or game's overrides, the hotkeys. */
    fun publishShortcuts(model: InGameMenuModel) {
        model.setShortcuts(shortcutBase, shortcutOverrides, shortcutClaimed, host.canRewind, canMic, canSaveStates)
        model.setTurbo(turboBase, turboOverrides)
    }

    /**
     * The pad's fixed mic button ([PadMic]): the session's Mic toggle on DS / 3DS while the game's Mic button row
     * ([AudioOptions.MIC_BUTTON]) shows it, hidden in netplay; null otherwise.
     */
    fun padMic(): PadMic? = padMicState.value

    /** The panels' Mic tile: the mic button shown; null (no tile) off DS / 3DS and in netplay ([MicControl.shown]). */
    fun micTile(): Boolean? = mic?.takeIf { it.shown }?.let { buttonShown() }

    /** The game's Mic button row: the pad's mic button shown. */
    private fun buttonShown(): Boolean = AudioOptions.micButtonShown(host.frontendValues)

    /** The Mic tile: the game's Mic button row set to [shown] and saved to the game, as the row itself would be. */
    fun setMicButton(shown: Boolean) {
        if (mic == null) return
        val value = AudioOptions.micButtonValue(shown)
        host.applyFrontend(host.frontendValues + (AudioOptions.MIC_BUTTON to value))
        host.persistGameKey(AudioOptions.MIC_BUTTON, value, "Could not save the mic button")
    }

    /**
     * The game's Mic button changed (the row or the tile): hidden turns the mic off (the Toggle mic binding waits for the
     * button too) and the skin closes its row up without the button ([PadLayoutController] re-places it).
     */
    fun onMicButtonChanged() {
        if (mic == null) return
        if (!buttonShown()) setMic(false) else applyMic()
        host.activity.findViewById<View?>(R.id.root)?.post { renderer.relayoutFrontend() }
    }

    /**
     * The one way the Mic toggle changes (the pad's mic button, the Mic tile in the menu or the dual-screen panel, the
     * Toggle mic binding). The first turn on of the install asks for RECORD_AUDIO; meanwhile, and after a denial, the game
     * hears noise. Ignored in netplay ([MicControl.setOn]).
     */
    fun setMic(on: Boolean) {
        val m = mic ?: return
        if (m.setOn(on)) {
            host.settings.micAsked = true
            m.setAsked(true)
            micPrompt.launch(android.Manifest.permission.RECORD_AUDIO)   // the prompt only: never the settings page
        }
        applyMic()
    }

    private fun toggleMic() { mic?.let { setMic(!it.on) } }

    /**
     * What the core hears now: the toggle's source while the game runs in front, else silence, which closes the phone
     * mic ([com.swordfish.libretrodroid.GLRetroView.microphoneSource]). [foreground]: as the motion sensors' sync.
     */
    fun pushMicSource(foreground: Boolean = host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
        val m = mic ?: return
        val run = !host.corePaused() && !host.quitting && foreground
        host.retroView?.microphoneSource = (if (run) m.source else MicSource.SILENCE).native
    }

    /** The Mic toggle changed (or its permission or session): the source, the pad's button and the panel's tile. */
    fun applyMic() {
        val m = mic ?: return
        pushMicSource()
        padMicState.value = if (m.shown && buttonShown()) PadMic(m.on, ::toggleMic) else null
        dual.refreshDualPanel()
    }

    private companion object {
        const val TURBO_NOTICE_MS = 1500L   // "Turbo A on" / "Turbo A off"
    }
}
