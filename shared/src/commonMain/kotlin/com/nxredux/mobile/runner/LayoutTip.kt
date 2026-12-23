package com.nxredux.mobile.runner

import com.nxredux.mobile.layout.DsKind

/**
 * The tip that SELECT + Left / Right changes the DS / 3DS / Wii U screen layout (first-time players do not know the
 * chord), and where multiplayer with nearby devices is turned on (off by default), on each launch until the player hides
 * it for good from its button ([ACTION]).
 */
object LayoutTip {
    /** A Download Play row's: the layout chord and the swap of the screens; its Local Wireless is always on. */
    const val DOWNLOAD_PLAY_TEXT = "SELECT + Left / Right changes the screen layout\nL3 or SELECT + L swaps the screens"
    /** The layout chord, the swap of the screens and Local Wireless, the same on the DS and the 3DS. */
    const val TEXT = "$DOWNLOAD_PLAY_TEXT\nPlay with nearby devices: Options → Multiplayer → Local Wireless"
    /** The Wii U's: L3 is a GamePad button there, so only the SELECT chord swaps; its multiplayer row is Local Online. */
    const val WIIU_TEXT = "SELECT + Left / Right changes the screen layout\nSELECT + L swaps the screens\n" +
        "Play online with nearby devices: Game Settings → Multiplayer → Local Online"
    /**
     * The PSP's, which has no screen layouts: only where its Local Wireless is turned on (read at launch, as the Wii U's
     * Local Online: Game Settings, not the running game's menu).
     */
    const val PSP_TEXT = "Play with nearby devices: Game Settings → Multiplayer → Local Wireless"
    const val ACTION = "Don't show again"

    fun text(wiiu: Boolean, downloadPlayRow: Boolean): String =
        if (wiiu) WIIU_TEXT else if (downloadPlayRow) DOWNLOAD_PLAY_TEXT else TEXT

    /** Each console dismisses its own tip: a tip hidden on one says nothing about the others. */
    fun hidden(console: DsKind, ds: Boolean, n3ds: Boolean, wiiu: Boolean): Boolean = when (console) {
        DsKind.DS -> ds
        DsKind.N3DS -> n3ds
        DsKind.WIIU -> wiiu
    }

    /**
     * Due on a DS, 3DS or Wii U game ([n3ds]: any of them) unless [hidden], where the chord works: with no skin, or a
     * skin that lays the screens out by the layout ([skinLayouts]: a regular phone's landscape); a skin placing the
     * screens itself ([skinShown] without it) keeps the chord from the core.
     */
    fun due(n3ds: Boolean, skinShown: Boolean, skinLayouts: Boolean, hidden: Boolean): Boolean =
        n3ds && !hidden && (!skinShown || skinLayouts)
}
