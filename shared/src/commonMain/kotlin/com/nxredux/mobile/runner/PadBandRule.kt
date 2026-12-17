package com.nxredux.mobile.runner

/**
 * Whether portrait keeps its bottom virtual-pad band. A connected controller drops it so the game gets the full height,
 * except for a clip-on controller (it sits over the band's place on the phone).
 */
object PadBandRule {
    /** Clip-on controllers (GameSir Pocket Taco, 8BitDo FlipPad): name fragments [isClipOn] looks for. */
    val ClipOnNames: List<String> = listOf(
        "GameSir-Pocket 1", // GameSir Pocket Taco: InputDevice name observed on hardware
        "pocket taco", // GameSir Pocket Taco: assumed marketing name, not seen on hardware
        "flippad", // 8BitDo FlipPad: assumed name, not seen on hardware
    )

    private fun squash(s: String): String = s.lowercase().filterNot { it == ' ' || it == '-' || it == '_' }

    /** True if the device [name] contains a [ClipOnNames] entry, ignoring case, spaces, hyphens and underscores. */
    fun isClipOn(name: String): Boolean = squash(name).let { n -> ClipOnNames.any { squash(it) in n } }

    /** False only in [portrait] with a controller connected and none of them clip-on. */
    fun keepPadBand(portrait: Boolean, controllerNames: List<String>): Boolean =
        !portrait || controllerNames.isEmpty() || controllerNames.any(::isClipOn)

    /** The game draws no on-screen pad: a controller is attached, or the pad is hidden ([padHidden], Touch Controls Hide). */
    fun noPad(controllerNames: List<String>, padHidden: Boolean): Boolean = controllerNames.isNotEmpty() || padHidden

    /** The pad is hidden ([padHidden]) and no controller stands in for it: the player has the touch screen and Back only. */
    fun hiddenAlone(controllerNames: List<String>, padHidden: Boolean): Boolean = padHidden && controllerNames.isEmpty()

    /** Whether to say the pad is hidden: when it is [hiddenAlone], except with the menu open ([menuOpen]), where the player has just chosen it. */
    fun announceHidden(controllerNames: List<String>, padHidden: Boolean, menuOpen: Boolean): Boolean =
        hiddenAlone(controllerNames, padHidden) && !menuOpen

    /**
     * True when a dual-screen [tag]'s band drops ([keepPadBand] false while in [portrait], or the pad hidden with no
     * controller, [padHidden]): the DS screens then use the controller portrait layout
     * (`nx_nds_layout_portrait_controller`) instead of the normal one. With a controller attached [padHidden] changes nothing.
     */
    fun controllerLayout(tag: String, portrait: Boolean, controllerNames: List<String>, padHidden: Boolean = false): Boolean =
        portrait && DualScreenConsole.appliesTo(tag) &&
            (if (controllerNames.isEmpty()) padHidden else !keepPadBand(portrait, controllerNames))
}
