package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.options.FrontendOption
import com.nxredux.mobile.options.TurboOptions
import com.nxredux.mobile.options.TurboValues
import com.nxredux.mobile.runner.ButtonMap
import com.nxredux.mobile.runner.ButtonMapCapture
import com.nxredux.mobile.runner.ButtonMapRows
import com.nxredux.mobile.runner.MapCaptureResult
import com.nxredux.mobile.runner.MapKey
import com.nxredux.mobile.runner.WiiPad
import com.nxredux.mobile.shortcuts.CaptureResult
import com.nxredux.mobile.shortcuts.ClaimedInput
import com.nxredux.mobile.shortcuts.ConsoleHotkeys
import com.nxredux.mobile.shortcuts.EffectiveShortcuts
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
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.BIND_KEY_PREFIX
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.MAP_COMBO_KEY_PREFIX
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.MAP_KEY_PREFIX
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.SHORTCUTS_LABEL
import com.nxredux.mobile.ui.nx.InGameMenuModel.Companion.TOUCH_KEY_PREFIX

/**
 * The in-game menu's Shortcuts, Turbo and Button Mapping pages ([InGameMenuModel] owns it): this console's or game's
 * overrides, the rows they show as, and press to bind ([takesKey], [captureKey]).
 */
internal class InGameMenuBindings(private val menu: MenuCore) {

    private var state: MenuState
        get() = menu.state
        set(value) { menu.state = value }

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
    var capturing: ShortcutAction? = null
        private set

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
    val mapCapture = ButtonMapCapture()

    // ------------------------------------------------------------------ Options → Controls → Shortcuts

    /**
     * Controls → Shortcuts ([base]), this console's or game's [overrides] over it (the resolved config's `nx_bind_*`, or
     * what this page set since launch), the console's hotkeys ([claimed]: [ConsoleHotkeys.claimed]) and whether the core
     * can rewind, hear a mic and save states (no rows for what it can't). Refreshes an open Shortcuts page.
     */
    fun setShortcuts(base: ShortcutSet, overrides: ShortcutOverrides, claimed: List<ClaimedInput>, canRewind: Boolean, canMic: Boolean, canSaveStates: Boolean) {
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
        menu.refreshRoot()
    }

    /** Whether a controller is [connected]; one going away ends a wait. Refreshes an open Shortcuts page. */
    fun setControllerConnected(connected: Boolean) {
        if (connected == controllerConnected) return
        controllerConnected = connected
        if (!connected) endWait()
        refreshShortcutsPage()
        refreshButtonMappingPage()
        menu.refreshRoot()   // Adjust buttons comes and goes with it
    }

    /** Adjust buttons is offered: the pad skin or its bare buttons are drawn and no controller is attached. */
    fun adjustable() = padDrawn && !controllerConnected

    /**
     * Whether the host should give this raw key's press ([down]) or release to [captureKey] instead of the menu: every
     * key while a row waits, and the release of one pressed since ([ShortcutCapture.takes]), so MENU's release after
     * MENU+R1 or B's after a cancel never reach the menu. A key repeat it takes the host drops.
     */
    fun takesKey(keyCode: Int, down: Boolean): Boolean = capture.takes(keyCode, down) || mapCapture.takes(keyCode, down)

    /**
     * A raw key the host gave press to bind ([takesKey]): [MenuEffect.ShortcutsChanged] when it bound the waiting row. A
     * button or combo the console's hotkeys use (or the SELECT+START menu chord) is refused, saying which hotkey has it
     * (built-in hotkeys win); B or Back alone cancels. On the Button Mapping page a pad key binds the waiting row
     * ([MenuEffect.SetButtonMap]); any other key (and one the console keeps: [ButtonMap.binds]) is
     * refused, and Back cancels (B is a key to bind there).
     */
    fun captureKey(keyCode: Int, down: Boolean): MenuEffect? {
        if (mapCapture.takes(keyCode, down)) return captureMapKey(keyCode, down)
        val result = capture.onKey(keyCode, down) ?: return null
        val action = capturing ?: return null
        capturing = null
        return when (result) {
            is CaptureResult.Bound -> setBindOverride(shortcutOverrides.withBinding(action, result.binding))
            is CaptureResult.Refused -> { refreshShortcutsPage(); menu.push(menu.message(action.label(menu.quitSaves), result.reason)); null }
            CaptureResult.Cancelled -> { refreshShortcutsPage(); null }
        }
    }

    fun startCapture(action: ShortcutAction) {
        capture.start()
        capturing = action
        refreshShortcutsPage()
    }

    fun cancelCapture() {
        endWait()
        refreshShortcutsPage()
        refreshButtonMappingPage()
    }

    fun waiting() = capturing != null || mapCapture.waiting != null

    /** Ends a wait without a binding; the keys already down keep their releases swallowed ([takesKey]). */
    fun endWait() {
        mapCapture.cancel()
        if (capturing == null) return
        capture.cancel()
        capturing = null
    }

    /** X: row [index]'s action or touch button set to None here. */
    fun clearShortcut(index: Int): MenuEffect? {
        val key = (state.page.rows.getOrNull(index) as? MenuRow.Option)?.key ?: return null
        bindAction(key)?.let { a ->
            if (a in shortcutOverrides.bindings && shortcutOverrides.bindings[a] == null) return null
            return setBindOverride(shortcutOverrides.withBinding(a, null))
        }
        return touchSlot(key)?.let { setTouchOverride(it, null) }
    }

    /** Y: row [index] follows Controls → Shortcuts or Controls → Turbo again (its override dropped); null when it already does. */
    fun defaultShortcut(index: Int): MenuEffect? {
        val key = (state.page.rows.getOrNull(index) as? MenuRow.Option)?.key ?: return null
        turboKey(index)?.let { k -> return if (k in turboOverrides.values) setTurboOverride(turboOverrides.inheriting(k)) else null }
        val next = bindAction(key)?.takeIf { it in shortcutOverrides.bindings }?.let(shortcutOverrides::inheriting)
            ?: touchSlot(key)?.takeIf { it in shortcutOverrides.touch }?.let(shortcutOverrides::inheriting)
            ?: return null
        return setBindOverride(next)
    }

    fun setTouchOverride(slot: TouchSlot, action: ShortcutAction?): MenuEffect? {
        if (slot in shortcutOverrides.touch && shortcutOverrides.touch[slot] == action) return null
        return setBindOverride(shortcutOverrides.withTouch(slot, action))
    }

    private fun setBindOverride(next: ShortcutOverrides): MenuEffect {
        shortcutOverrides = next
        refreshShortcutsPage()
        return MenuEffect.ShortcutsChanged(next)
    }

    /** Turbo value [key] set to [value] here; null when it already is. */
    fun setTurboValue(key: String, value: String): MenuEffect? =
        if (turboOverrides.values[key] == value) null else setTurboOverride(turboOverrides.with(key, value))

    private fun setTurboOverride(next: TurboValues): MenuEffect {
        turboOverrides = next
        refreshShortcutsPage()
        return MenuEffect.TurboChanged(next)
    }

    /** [o]'s value in effect: set here, else Controls → Turbo's, else its default. */
    fun turboValue(o: FrontendOption): String = turboOverrides.values[o.key] ?: turboBase.values[o.key] ?: o.default

    /** The turbo value key of row [index] on the Turbo page; null for any other row or page. */
    fun turboKey(index: Int): String? = (state.page.rows.getOrNull(index) as? MenuRow.Option)?.key
        ?.takeIf { state.page.kind == PageKind.Turbo && TurboOptions.row(it, menu.frontendTag) != null }

    /** The pages whose rows bind shortcuts by press: Shortcuts and Turbo. */
    fun bindsShortcuts(kind: PageKind) = kind == PageKind.Shortcuts || kind == PageKind.Turbo

    fun bindAction(key: String): ShortcutAction? =
        if (key.startsWith(BIND_KEY_PREFIX)) ShortcutAction.fromKey(key.removePrefix(BIND_KEY_PREFIX)) else null

    fun touchSlot(key: String): TouchSlot? =
        if (key.startsWith(TOUCH_KEY_PREFIX)) TouchSlot.entries.firstOrNull { it.key == key.removePrefix(TOUCH_KEY_PREFIX) } else null

    /**
     * What a touch button can do here: None, then every action the core has (no rewind ones without rewind, no save-state
     * ones without save states) a touch button can do.
     */
    fun touchChoices(): List<ShortcutAction?> =
        listOf<ShortcutAction?>(null) + ShortcutAction.entries.filter { (shortcutRewind || !it.rewind) && (shortcutStates || !it.saveState) && it.touch }

    private fun refreshShortcutsPage() {
        state = state.copy(stack = state.stack.map { p ->
            when (p.kind) {
                PageKind.Shortcuts -> menu.rebuilt(p, shortcutsPage())
                PageKind.Turbo -> menu.rebuilt(p, turboPage())
                else -> p
            }
        })
    }

    private fun effectiveShortcuts() = Shortcuts.effective(shortcutBase, shortcutOverrides, shortcutClaimed, shortcutRewind, shortcutMic, shortcutStates)

    private fun shown(value: String, inherited: Boolean) = if (inherited) "$value${ShortcutCapture.DEFAULT_SUFFIX}" else value

    /**
     * [a]'s bind row: what fires here, marked "(default)" while it inherits Controls → Shortcuts; on a button the
     * console's hotkeys use, Unavailable with the hotkey as its line (built-in hotkeys win); waiting, a prompt.
     */
    private fun bindRow(a: ShortcutAction, effective: EffectiveShortcuts): MenuRow.Option {
        val key = BIND_KEY_PREFIX + a.key
        val blocked = effective.blocked[a]
        return when {
            a == capturing -> MenuRow.Option(a.label(menu.quitSaves), key, SHORTCUT_PROMPT, ShortcutCapture.CAPTURE_LINE)
            blocked != null -> MenuRow.Option(a.label(menu.quitSaves), key, ShortcutCapture.UNAVAILABLE, blocked.note)
            else -> MenuRow.Option(a.label(menu.quitSaves), key, shown(effective.bindings[a]?.let(KeyLabels::label) ?: NONE_LABEL, a !in shortcutOverrides.bindings))
        }
    }

    /**
     * One bind row per action but turbo fire's (no rewind rows without rewind), then the touch buttons, each marked
     * "(default)" while it inherits Controls → Shortcuts. With no controller the bind rows give way to
     * [SHORTCUTS_NO_CONTROLLER] as the page's intro; their overrides stay.
     */
    fun shortcutsPage(): MenuPage {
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
        return MenuPage(PageKind.Shortcuts, SHORTCUTS_LABEL, binds + touch, intro = if (controllerConnected) "" else SHORTCUTS_NO_CONTROLLER)
    }

    /**
     * Hold Turbo's bind row, the turbo values (each marked "(default)" while it inherits Controls → Turbo), then the Toggle
     * Turbo bind rows. With no controller only the values, [TURBO_NO_CONTROLLER] as the page's intro; the bindings stay.
     */
    fun turboPage(): MenuPage {
        val effective = effectiveShortcuts()
        fun binds(actions: List<ShortcutAction>) = if (controllerConnected) actions.map { bindRow(it, effective) } else emptyList()
        val values = TurboOptions.rows(menu.frontendTag).map { o ->
            val value = turboValue(o)
            MenuRow.Option(
                o.label, o.key, shown(o.labelOf(value), o.key !in turboOverrides.values), o.brief,
                choices = o.values.map(o::labelOf), index = o.values.indexOf(value), detail = o.info,
            )
        }
        val rows = binds(listOf(ShortcutAction.HOLD_TURBO)) + values + binds(ShortcutAction.turboToggles(menu.frontendTag))
        return MenuPage(PageKind.Turbo, TurboOptions.LABEL, rows, intro = if (controllerConnected) "" else TURBO_NO_CONTROLLER)
    }

    // ------------------------------------------------------------------ Options → Controls → Button Mapping

    /**
     * This console's or game's button [map] (the resolved config's `nx_map_*`, or what the page set since launch), and
     * the Wii controller ([wiiPad]) and New 3DS controls ([newControls]) the rows are labelled for; [gameCube]: a
     * GameCube disc under the Wii tag, which gets the GameCube's rows. Refreshes an open Button Mapping page.
     */
    fun setButtonMap(map: ButtonMap, wiiPad: WiiPad?, newControls: Boolean, gameCube: Boolean) {
        mapWiiPad = wiiPad
        mapNewControls = newControls
        mapGameCube = gameCube
        buttonMap = map.keeping(ButtonMap.locked(mapTag()))
        refreshButtonMappingPage()
    }

    fun startMapping(job: MapKey) {
        mapCapture.start(job)
        refreshButtonMappingPage()
    }

    private fun captureMapKey(keyCode: Int, down: Boolean): MenuEffect? = when (val result = mapCapture.onKey(keyCode, down, mapTag())) {
        null -> null
        MapCaptureResult.Cancelled, MapCaptureResult.Refused -> { refreshButtonMappingPage(); null }
        is MapCaptureResult.Bound -> setMap(buttonMap.bind(result.job, result.key)) ?: run { refreshButtonMappingPage(); null }
    }

    fun setMap(next: ButtonMap): MenuEffect? {
        if (next == buttonMap) return null
        buttonMap = next
        refreshButtonMappingPage()
        return MenuEffect.SetButtonMap(next)
    }

    fun mapJob(key: String): MapKey? =
        if (key.startsWith(MAP_KEY_PREFIX)) MapKey.entries.firstOrNull { it.name == key.removePrefix(MAP_KEY_PREFIX) } else null

    private fun mapTag() = if (mapGameCube) "GC" else menu.frontendTag

    private fun mapRows() = ButtonMapRows.rowsFor(mapTag(), mapWiiPad, mapNewControls)

    private fun refreshButtonMappingPage() {
        state = state.copy(stack = state.stack.map { p -> if (p.kind == PageKind.ButtonMapping) menu.rebuilt(p, buttonMappingPage()) else p })
    }

    /**
     * One row per button the console has, showing the physical key that does its job (dimmed where the console keeps the
     * key); the row waiting for a key says so. Then the console's built-in combos, dimmed, and Reset to default.
     */
    fun buttonMappingPage(): MenuPage {
        val rows = mapRows().map { r ->
            val key = MAP_KEY_PREFIX + r.job.name
            if (r.job == mapCapture.waiting) {
                MenuRow.Option(r.label, key, SHORTCUT_PROMPT, if (mapCapture.refused) ButtonMapCapture.refusedLine(mapTag()) else ButtonMapCapture.CAPTURE_LINE)
            } else {
                MenuRow.Option(r.label, key, buttonMap.keyFor(r.job).label, enabled = !r.locked)
            }
        }
        val combos = ButtonMapRows.combos(mapTag()).mapIndexed { i, c ->
            MenuRow.Option(c.label, MAP_COMBO_KEY_PREFIX + i, c.keys(buttonMap), enabled = false)
        }
        return MenuPage(
            PageKind.ButtonMapping, ButtonMapCapture.LABEL,
            rows + combos + MenuRow.Action(ButtonMapCapture.RESET_LABEL, MenuAction.RESET_BUTTON_MAP),
        )
    }

    /** Restore defaults: every override set here is dropped. */
    fun dropOverrides() { shortcutOverrides = ShortcutOverrides.NONE; turboOverrides = TurboValues.NONE; buttonMap = ButtonMap.DEFAULT }

    private companion object {
        const val NONE_LABEL = "None"
    }
}
