package com.nxredux.mobile.runner

import com.nxredux.mobile.ui.pad.NxButton

/**
 * The session's turbo fire: the pad buttons whose presses pulse in the core while held, each flipped by its Toggle Turbo
 * shortcut. Starts with none, never persisted. Netplay clears them and allows no turbo ([setSession]).
 */
class TurboControl {
    private var netplay = false

    var buttons: Set<NxButton> = emptySet()
        private set

    /** Whether turbo may fire at all: not in netplay. */
    val allowed: Boolean get() = !netplay

    /** Flips [button]: true when it fires turbo now, null when ignored (netplay). */
    fun toggle(button: NxButton): Boolean? {
        if (netplay) return null
        buttons = if (button in buttons) buttons - button else buttons + button
        return button in buttons
    }

    fun setSession(netplay: Boolean) {
        this.netplay = netplay
        if (netplay) buttons = emptySet()
    }
}
