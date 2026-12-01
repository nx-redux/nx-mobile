package com.nxredux.mobile.netplay

import com.nxredux.mobile.options.ConsoleSettings
import com.nxredux.mobile.options.OptionGroup

/**
 * The Netplay sheet's note that a game with a Local Wireless row also plays with nearby devices through its own
 * multiplayer: players reach for the sheet without knowing that.
 */
object LocalWirelessHint {
    private const val LABEL = "Local Wireless"

    /** The key of [tag]'s Local Wireless row, as Game Settings lists it; null for a console without one. */
    fun keyFor(tag: String): String? =
        ConsoleSettings.tableFor(tag).firstOrNull { it.label == LABEL && OptionGroup.of(it.key) == OptionGroup.MULTIPLAYER }?.key

    /** The note for a game of [tag], naming where Game Settings lists the row; null without netplay or without the row. */
    fun text(tag: String): String? {
        if (!NetplayCores.supported(tag)) return null
        val key = keyFor(tag) ?: return null
        return NetplayText.localWirelessHint("Game Settings → ${OptionGroup.of(key).label}")
    }
}
