package com.nxredux.mobile.options

import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.settings.stepFrom

/**
 * The Wii U's settings: frontend `nx_` keys, per game with a console default. Cemu always draws the TV over the
 * GamePad in one frame; the app places the two screens by the layout row in use, with the DS's layouts. Motion Controls
 * turns the phone's sensors into the GamePad's.
 */
object WiiuOptions {
    const val LAYOUT_PORTRAIT = "nx_wiiu_layout_portrait"
    const val LAYOUT_PORTRAIT_CONTROLLER = "nx_wiiu_layout_portrait_controller"
    const val LAYOUT_LANDSCAPE = "nx_wiiu_layout_landscape"
    const val BIG_SCREEN = "nx_wiiu_big_screen"
    const val MOTION = "nx_wiiu_motion"
    const val MOTION_ON = "on"
    const val MOTION_OFF = "off"
    /** Cemu's GamePad Motion: the core asks for the sensors when it turns on (and turns them off when it turns off). */
    const val CORE_MOTION = "cemu_gamepad_motion"

    val LAYOUT_KEYS: Set<String> = setOf(LAYOUT_PORTRAIT, LAYOUT_PORTRAIT_CONTROLLER, LAYOUT_LANDSCAPE)

    /** The rows left out until picked ([FrontendOptions.NO_PICK_KEYS]): the layouts. */
    val NO_PICK_KEYS: Set<String> = LAYOUT_KEYS

    fun appliesTo(tag: String): Boolean = tag.trim().uppercase() == "WIIU"

    /** Before a pick, the skin's sideways glass on a regular phone: the big screen alone, as without a skin ([defaultLayout]). */
    val SKIN_LANDSCAPE_DEFAULT = NdsLayoutChoice.SINGLE

    /**
     * Before a pick, on one display. Landscape: the big screen alone where it about fills the window ([wide],
     * [com.nxredux.mobile.layout.isWideWindow]), else Large screen, the squarer window having room under it. Portrait:
     * Large screen over the pad, Stacked with a controller ([controllerMode]), where both get the full width.
     * With a second display the rows are not used: the TV and the GamePad get one each.
     */
    fun defaultLayout(landscape: Boolean, controllerMode: Boolean, wide: Boolean): NdsLayoutChoice = when {
        !landscape -> if (controllerMode) NdsLayoutChoice.STACKED else NdsLayoutChoice.LARGE
        wide -> NdsLayoutChoice.SINGLE
        else -> NdsLayoutChoice.LARGE
    }

    private const val LAYOUT_INFO = "Large screen: the big one, the other at half its size\nunder it, or beside it where that leaves the big one bigger.\n" +
        "Stacked: one above the other, the same size.\nSingle screen: the big one only.\n" +
        "Picture in picture: the big one, the other small in its top right corner.\n" +
        "Side by side: next to each other, the same size.\nThe GamePad takes touch, except as the small picture-in-picture screen."

    private val screenLabels = listOf("TV", "GamePad")

    private fun layoutRow(key: String, label: String, default: NdsLayoutChoice, info: String, brief: String = "") = FrontendOption(
        key, label, NdsLayoutChoice.entries.map { it.value }, default.value, info, visual = true,
        valueLabels = NdsLayoutChoice.entries.map { it.label }, brief = brief,
    )

    val table: List<FrontendOption> = tableFor(wide = true)

    /** The rows, the landscape row's default [defaultLayout] for a [wide] window. */
    fun tableFor(wide: Boolean): List<FrontendOption> = listOf(
        layoutRow(LAYOUT_PORTRAIT, "Layout (portrait)", defaultLayout(landscape = false, controllerMode = false, wide), "How the TV and the GamePad share a portrait screen.\n$LAYOUT_INFO"),
        layoutRow(
            LAYOUT_PORTRAIT_CONTROLLER, "Layout (portrait, controller)", defaultLayout(landscape = false, controllerMode = true, wide),
            "The portrait layout while a controller that is not a clip-on\n(Pocket Taco, FlipPad) is connected and the pad is hidden.\n$LAYOUT_INFO",
            brief = "Used while a controller (not a clip-on) hides the pad",
        ),
        layoutRow(LAYOUT_LANDSCAPE, "Layout (landscape)", defaultLayout(landscape = true, controllerMode = false, wide), "How the TV and the GamePad share a landscape screen.\n$LAYOUT_INFO"),
        FrontendOption(
            BIG_SCREEN, "Big Screen", NdsScreen.entries.map { it.value }, NdsScreen.TOP.value,
            "The screen shown big in large screen, single screen and picture\nin picture, and first in stacked and side by side.\n" +
                "With a second display, the one on the picture display. SWAP swaps it.\n" +
                "Only the GamePad takes touches.",
            visual = true, valueLabels = screenLabels,
        ),
    )

    /**
     * Local Online (default off): a game's online mode plays with other NX Redux devices on the same Wi-Fi, on a server
     * one of them runs. Nothing starts until the game goes online. Applies from the next start.
     */
    const val LOCAL_ONLINE = "nx_wiiu_local_online"
    const val LOCAL_ONLINE_ON = "on"
    const val LOCAL_ONLINE_OFF = "off"

    val localOnlineRow = FrontendOption(
        LOCAL_ONLINE, "Local Online", listOf(LOCAL_ONLINE_ON, LOCAL_ONLINE_OFF), LOCAL_ONLINE_OFF,
        "A game's online mode plays with other NX Redux\ndevices on the same Wi-Fi: start the game on each\ndevice and go online in it. The first device to go\n" +
            "online runs the server for the others.\nNothing is sent until the game goes online.\nApplies the next time you start the game.\n" +
            "Turn it off on a network you share with people\nyou don't want to play with.",
        brief = "Online play with nearby devices",
        visual = false, valueLabels = listOf("On", "Off"), atLaunch = true,
    )

    fun localOnline(values: Map<String, String>): Boolean = values[LOCAL_ONLINE] == LOCAL_ONLINE_ON

    val motionRow = FrontendOption(
        MOTION, "Motion Controls", listOf(MOTION_ON, MOTION_OFF), MOTION_ON,
        "Tilt and turn the phone to move the GamePad,\nfor games that steer or aim with its gyroscope.",
        visual = false, valueLabels = listOf("On", "Off"),
    )

    /** The menu leaves Motion Controls out on a phone without both an accelerometer and a gyroscope. */
    fun hiddenMotionRows(hasSensors: Boolean): Set<String> = if (hasSensors) emptySet() else setOf(MOTION)

    /** The GamePad moves with the phone: both sensors there and the row not turned off (unset is the row's On). */
    fun motionOn(value: String?, hasSensors: Boolean): Boolean = hasSensors && value != MOTION_OFF

    fun motionOption(on: Boolean): Map<String, String> = mapOf(CORE_MOTION to if (on) "enabled" else "disabled")

    /**
     * The Wii U's screen settings as the DS layouts read them: the layout picks and the big screen, the inset as default.
     * Big Screen until picked: the TV, where the game plays; a game that needs the GamePad's touches takes a SWAP.
     */
    fun settings(values: Map<String, String>): NdsSettings = NdsSettings(
        portrait = layout(values[LAYOUT_PORTRAIT]),
        landscape = layout(values[LAYOUT_LANDSCAPE]),
        controller = layout(values[LAYOUT_PORTRAIT_CONTROLLER]),
        big = NdsScreen.entries.firstOrNull { it.value == values[BIG_SCREEN] } ?: NdsScreen.TOP,
    )

    private fun layout(value: String?): NdsLayoutChoice? = NdsLayoutChoice.entries.firstOrNull { it.value == value }

    /**
     * The layout drawn: the row in use's pick ([controllerMode]: the controller row in portrait), else [defaultLayout]
     * for the window ([wide]).
     */
    fun layoutShown(values: Map<String, String>, landscape: Boolean, controllerMode: Boolean, wide: Boolean): NdsLayoutChoice {
        val s = settings(values)
        val pick = if (landscape) s.landscape else if (controllerMode) s.controller else s.portrait
        return pick ?: defaultLayout(landscape, controllerMode, wide)
    }

    /** SELECT + Left (-1) / Right (+1): the row in use's next layout, from the one shown. */
    fun cycleLayout(values: Map<String, String>, landscape: Boolean, controllerMode: Boolean, delta: Int, wide: Boolean): Pair<String, String> {
        val key = if (landscape) LAYOUT_LANDSCAPE else if (controllerMode) LAYOUT_PORTRAIT_CONTROLLER else LAYOUT_PORTRAIT
        return key to NdsLayoutChoice.entries.stepFrom(layoutShown(values, landscape, controllerMode, wide), delta).value
    }

    /**
     * The layout the app draws under a pad skin: on a regular phone in [landscape] (as the DS's) the row in use's in the
     * skin's one glass, before a pick [SKIN_LANDSCAPE_DEFAULT] ([WiiuLayout.skinRegions]); null elsewhere (the Fold, a
     * tablet, portrait), where the skin's own TV over GamePad stays.
     */
    fun skinLayout(values: Map<String, String>, landscape: Boolean, screen: ScreenClass): NdsLayoutChoice? =
        if (!landscape || screen.isFoldShaped || screen.isTablet) null
        else settings(values).landscape ?: SKIN_LANDSCAPE_DEFAULT

    /** The layout rows a pad skin ([skinOn]) ignores on [screen], shown unavailable ([skinLayout] null there). */
    fun lockedLayoutRows(skinOn: Boolean, screen: ScreenClass): Set<String> = when {
        !skinOn -> emptySet()
        screen.isFoldShaped || screen.isTablet -> setOf(LAYOUT_PORTRAIT, LAYOUT_LANDSCAPE)
        else -> setOf(LAYOUT_PORTRAIT)
    }

    fun activeLayoutKey(view: NdsView): String = when {
        view.landscape -> LAYOUT_LANDSCAPE
        view.controllerMode -> LAYOUT_PORTRAIT_CONTROLLER
        else -> LAYOUT_PORTRAIT
    }

    /** The running game's rows: only the layout row in use on [view]; the rest pass through. */
    fun inGameRows(rows: List<FrontendOption>, view: NdsView): List<FrontendOption> {
        val active = activeLayoutKey(view)
        return rows.filter { it.key !in LAYOUT_KEYS || it.key == active }
    }

    /** SWAP: the other screen as the big one. */
    fun swapBigScreen(values: Map<String, String>): Pair<String, String> = BIG_SCREEN to settings(values).big.other.value
}
