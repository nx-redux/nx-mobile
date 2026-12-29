package com.nxredux.mobile.shortcuts

import com.nxredux.mobile.options.TurboOptions
import com.nxredux.mobile.ui.pad.NxButton

/**
 * What a bound button (or touch button) does in game. [key] is the stable config name; [rewind] actions vanish where a
 * core can't rewind, [mic] ones where it has no microphone, [saveState] ones where it has no save states; [touch] false:
 * a controller's only, never a touch button (Save & Quit: a touch would quit unasked; Toggle mic: the pad's own mic
 * button covers touch). [turbo]: the pad button a Toggle Turbo action turns turbo fire on or off for.
 */
enum class ShortcutAction(
    val label: String, val key: String, val rewind: Boolean, val mic: Boolean = false, val touch: Boolean = true, val saveState: Boolean = false,
    val turbo: NxButton? = null,
) {
    TOGGLE_FF("Toggle FF", "toggle_ff", false),
    HOLD_FF("Hold FF", "hold_ff", false),
    TOGGLE_REWIND("Toggle Rewind", "toggle_rewind", true),
    HOLD_REWIND("Hold Rewind", "hold_rewind", true),
    RESET("Reset Game", "reset", false),
    /** Save state / Load state: the save-state slot last used (as the in-game menu's), on the press. */
    SAVE_STATE("Save State", "save_state", false, saveState = true),
    LOAD_STATE("Load State", "load_state", false, saveState = true),
    /** The in-game menu's Save & Quit; unbound unless the player binds it (a MENU combo, say: SELECT is never one). */
    SAVE_AND_QUIT("Save & Quit", "save_and_quit", false, touch = false),
    /** The menu's Game Switcher over the running game; MENU + SELECT always fires it too. */
    GAME_SWITCHER("Game Switcher", "game_switcher", rewind = false),
    TOGGLE_MIC("Toggle mic", "toggle_mic", rewind = false, mic = true, touch = false),
    // Labels as the handheld's.
    TOGGLE_TURBO_A("Toggle Turbo A", "toggle_turbo_a", false, turbo = NxButton.A),
    TOGGLE_TURBO_B("Toggle Turbo B", "toggle_turbo_b", false, turbo = NxButton.B),
    TOGGLE_TURBO_X("Toggle Turbo X", "toggle_turbo_x", false, turbo = NxButton.X),
    TOGGLE_TURBO_Y("Toggle Turbo Y", "toggle_turbo_y", false, turbo = NxButton.Y),
    TOGGLE_TURBO_L("Toggle Turbo L", "toggle_turbo_l", false, turbo = NxButton.L1),
    TOGGLE_TURBO_L2("Toggle Turbo L2", "toggle_turbo_l2", false, turbo = NxButton.L2),
    TOGGLE_TURBO_R("Toggle Turbo R", "toggle_turbo_r", false, turbo = NxButton.R1),
    TOGGLE_TURBO_R2("Toggle Turbo R2", "toggle_turbo_r2", false, turbo = NxButton.R2),
    /** Fires the game's Hold Turbo Button ([com.nxredux.mobile.options.TurboSettings.button]) as turbo while held. */
    HOLD_TURBO("Hold Turbo", "hold_turbo", false);

    /** A turbo fire action: a Toggle Turbo or Hold Turbo. */
    val firesTurbo: Boolean get() = turbo != null || this == HOLD_TURBO

    /** Whether a core with these abilities offers this action at all. */
    fun offered(canRewind: Boolean, canMic: Boolean, canSaveStates: Boolean): Boolean =
        (canRewind || !rewind) && (canMic || !mic) && (canSaveStates || !saveState)

    /** The shown name: without Save on quit (or save states), Save & Quit only quits, so it says so. */
    fun label(saveOnQuit: Boolean): String = if (this == SAVE_AND_QUIT && !saveOnQuit) "Quit" else label

    companion object {
        fun fromKey(key: String): ShortcutAction? = entries.firstOrNull { it.key == key }

        /** The Toggle Turbo actions [tag]'s pages offer: none for a button its core already fires as turbo ([TurboOptions.coreTurbo]). */
        fun turboToggles(tag: String?): List<ShortcutAction> {
            val core = TurboOptions.coreTurbo(tag)
            return entries.filter { it.turbo != null && it.turbo !in core }
        }
    }
}

/**
 * The on-screen touch buttons a console or game can give an action: all four on a pad skin's strip under its screen,
 * and in the screen's bottom-right corner where no pad is drawn ([com.nxredux.mobile.ui.ingame.cornerShortcuts]).
 */
enum class TouchSlot(val key: String) {
    ONE("touch_1"),
    TWO("touch_2"),
    THREE("touch_3"),
    FOUR("touch_4"),
    ;

    /** Its row's name. */
    val label: String get() = "Touch button ${ordinal + 1}"
}
