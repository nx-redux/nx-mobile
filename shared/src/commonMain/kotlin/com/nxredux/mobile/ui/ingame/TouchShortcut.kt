package com.nxredux.mobile.ui.ingame

import com.nxredux.mobile.shortcuts.EffectiveShortcuts
import com.nxredux.mobile.shortcuts.ShortcutAction
import com.nxredux.mobile.shortcuts.SpeedOutput
import com.nxredux.mobile.shortcuts.TouchSlot
import com.nxredux.mobile.ui.pad.NxButton

/** A touch shortcut button the pad draws: its [action], and [on] for a toggle that is running now (drawn pressed in). */
data class TouchShortcut(val action: ShortcutAction, val on: Boolean)

/** What a touch shortcut button reads: short, since it is a MENU-sized pill. */
fun touchShortcutLabel(a: ShortcutAction): String = when (a) {
    ShortcutAction.TOGGLE_FF -> "FF"
    ShortcutAction.HOLD_FF -> "Hold FF"
    ShortcutAction.TOGGLE_REWIND -> "RW"
    ShortcutAction.HOLD_REWIND -> "Hold RW"
    ShortcutAction.RESET -> "Reset"
    ShortcutAction.SAVE_STATE -> "Save"
    ShortcutAction.LOAD_STATE -> "Load"
    ShortcutAction.SAVE_AND_QUIT -> "Quit"   // never a touch button ([ShortcutAction.touch]); named for completeness
    ShortcutAction.GAME_SWITCHER -> "Switcher"
    ShortcutAction.TOGGLE_MIC -> "Mic"   // never drawn: not offered for the touch slots
    ShortcutAction.TOGGLE_TURBO_A, ShortcutAction.TOGGLE_TURBO_B, ShortcutAction.TOGGLE_TURBO_X, ShortcutAction.TOGGLE_TURBO_Y,
    ShortcutAction.TOGGLE_TURBO_L, ShortcutAction.TOGGLE_TURBO_L2, ShortcutAction.TOGGLE_TURBO_R, ShortcutAction.TOGGLE_TURBO_R2,
    -> a.label.removePrefix("Toggle ")
    ShortcutAction.HOLD_TURBO -> "Hold Turbo"
}

/**
 * The touch buttons to draw: the slots [effective] gives an action (it already leaves out rewind on a core that can't),
 * none during a netplay or link session ([netplay]: the actions would desync the players), and none before the launch
 * read the shortcuts (null). A rewind action also goes while the console's Rewind row is off ([rewind] false), as the
 * panel's Rewind tile does: it would do nothing. A toggle is [TouchShortcut.on] while [output] runs it, or a Toggle
 * Turbo while its button is in [turbo]; a hold shows only its press, and the Toggle FF button lights for a held FF too,
 * as the panel's Fast forward tile does.
 */
fun visibleTouchShortcuts(
    effective: EffectiveShortcuts?,
    output: SpeedOutput,
    netplay: Boolean,
    rewind: Boolean = true,
    turbo: Set<NxButton> = emptySet(),
): Map<TouchSlot, TouchShortcut> {
    if (effective == null || netplay) return emptyMap()
    return effective.touch.filterValues { rewind || !it.rewind }.mapValues { (_, a) ->
        val on = when (a) {
            ShortcutAction.TOGGLE_FF -> output.ffSpeed > 0
            ShortcutAction.TOGGLE_REWIND -> output.rewinding
            else -> a.turbo in turbo
        }
        TouchShortcut(a, on)
    }
}
