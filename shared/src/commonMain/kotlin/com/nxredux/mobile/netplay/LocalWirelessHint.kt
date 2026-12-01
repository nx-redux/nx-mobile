package com.nxredux.mobile.netplay

import com.nxredux.mobile.options.ConsoleSettings
import com.nxredux.mobile.options.NdsOptions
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

    /**
     * The note for a game of [tag] whose Local Wireless is [value] (its effective value; null: unread, so the default,
     * off), naming where Game Settings lists the row; null for a game the sheet has no netplay for or without the row.
     */
    fun text(tag: String, value: String?): String? {
        if (!NetplayCores.supported(tag)) return null
        val key = keyFor(tag) ?: return null
        // The DS, 3DS and PSP rows share their values.
        return NetplayText.localWirelessHint("Game Settings → ${OptionGroup.of(key).label}", on = value == NdsOptions.LOCAL_WIRELESS_ON)
    }
}
