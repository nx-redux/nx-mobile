package com.nxredux.mobile.options

import com.nxredux.mobile.layout.DeviceTraits
import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.runner.Nds3dMode
import com.nxredux.mobile.runner.Res3dConsole
import com.nxredux.mobile.runner.Nds3dResolution
import com.nxredux.mobile.runner.NdsRegion
import com.nxredux.mobile.settings.stepFrom

/** A DS setting's stored [value] and what the menu and hotkey labels show. */
interface NdsChoice {
    val value: String
    val label: String
}

/** How the two DS screens share the game area, in either orientation. The stored [value] is the same in both. */
enum class NdsLayoutChoice(override val value: String, override val label: String) : NdsChoice {
    LARGE("large", "Large screen"), STACKED("stacked", "Stacked"), SINGLE("single", "Single screen"),
    PIP("pip", "Picture in picture"), SIDE_BY_SIDE("side-by-side", "Side by side"),
}

/**
 * The layout a screen starts with before the player picks one: large screen on the near-square shapes (Fold-shaped,
 * tablets) and in portrait, single screen on a regular phone in landscape. The controller row uses the portrait default.
 */
fun ndsDefault(screen: ScreenClass, landscape: Boolean): NdsLayoutChoice =
    if (landscape && !screen.isFoldShaped && !screen.isTablet) NdsLayoutChoice.SINGLE else NdsLayoutChoice.LARGE

/** Side by side is not offered in landscape on a Fold-shaped screen: the two screens would be tiny there. */
internal fun offers(choice: NdsLayoutChoice, landscape: Boolean, screen: ScreenClass?): Boolean =
    !(choice == NdsLayoutChoice.SIDE_BY_SIDE && landscape && screen?.isFoldShaped == true)

enum class NdsScreen(override val value: String, override val label: String) : NdsChoice {
    TOP("top", "Top screen"), BOTTOM("bottom", "Bottom screen");

    val other: NdsScreen get() = if (this == TOP) BOTTOM else TOP
}

enum class PipCorner(override val value: String, override val label: String) : NdsChoice {
    TOP_LEFT("top-left", "Top left"), TOP_RIGHT("top-right", "Top right"),
    BOTTOM_LEFT("bottom-left", "Bottom left"), BOTTOM_RIGHT("bottom-right", "Bottom right"),
}

/** [fraction]: the small screen's width as a share of the big screen's width (picture in picture). */
enum class PipSize(override val value: String, override val label: String, val fraction: Float) : NdsChoice {
    SMALL("small", "Small", 0.25f), MEDIUM("medium", "Medium", 0.33f), LARGE("large", "Large", 0.40f),
}

/** [alpha]: how opaque the inset is drawn over the big screen. */
enum class PipOpacity(override val value: String, override val label: String) : NdsChoice {
    FULL("100", "100%"), THREE_QUARTERS("75", "75%"), HALF("50", "50%");

    val alpha: Float get() = value.toInt() / 100f
}

/** How a running DS game is shown: in [landscape], and in portrait whether a non-clip-on controller hides the pad ([controllerMode]). */
data class NdsView(val landscape: Boolean, val controllerMode: Boolean)

/**
 * The DS screen settings in effect; unknown stored values read as no pick. A null [portrait], [landscape] or [controller] is
 * "not chosen yet": the screen's default applies ([layoutShown]). [controller] is the portrait layout used instead of
 * [portrait] while a non-clip-on controller has dropped the pad band.
 */
data class NdsSettings(
    val portrait: NdsLayoutChoice? = null,
    val landscape: NdsLayoutChoice? = null,
    val big: NdsScreen = NdsScreen.TOP,
    val corner: PipCorner = PipCorner.TOP_RIGHT,
    val size: PipSize = PipSize.MEDIUM,
    val opacity: PipOpacity = PipOpacity.FULL,
    val controller: NdsLayoutChoice? = null,
) {
    /**
     * The layout drawn on [screen]: the pick for the orientation ([controller] in [controllerMode] in portrait), else
     * [ndsDefault]. A saved Side by side in landscape on a Fold-shaped screen shows as Large screen (the stored pick is kept).
     */
    fun layoutShown(inLandscape: Boolean, controllerMode: Boolean, screen: ScreenClass): NdsLayoutChoice {
        val pick = if (inLandscape) landscape else if (controllerMode) controller else portrait
        val layout = pick ?: ndsDefault(screen, inLandscape)
        return if (offers(layout, inLandscape, screen)) layout else NdsLayoutChoice.LARGE
    }

    companion object {
        fun parse(values: Map<String, String>): NdsSettings {
            val d = NdsSettings()
            return NdsSettings(
                portrait = layoutPick(values, NdsOptions.LAYOUT_PORTRAIT),
                landscape = layoutPick(values, NdsOptions.LAYOUT_LANDSCAPE),
                big = pick(values[NdsOptions.BIG_SCREEN], NdsScreen.entries) ?: d.big,
                corner = pick(values[NdsOptions.PIP_CORNER], PipCorner.entries) ?: d.corner,
                size = pick(values[NdsOptions.PIP_SIZE], PipSize.entries) ?: d.size,
                opacity = pick(values[NdsOptions.PIP_OPACITY], PipOpacity.entries) ?: d.opacity,
                controller = layoutPick(values, NdsOptions.LAYOUT_PORTRAIT_CONTROLLER),
            )
        }

        /** A layout row's pick: its current key, else the old key's value unless that was the old default (no pick). */
        private fun layoutPick(values: Map<String, String>, key: String): NdsLayoutChoice? {
            return pick(NdsOptions.layoutValue(values, key), NdsLayoutChoice.entries)
        }

        private fun <E : NdsChoice> pick(value: String?, all: List<E>): E? = all.firstOrNull { it.value == value }
    }
}

/**
 * The DS screen settings: frontend `nx_` keys, per game with a console default, stripped before the
 * core sees them, shown on the Options → Console Settings page for NDS only ([ConsoleSettings.tableFor]).
 */
object NdsOptions {
    // The layout keys are versioned because the defaults changed (per screen, no Auto): an old value that was just the
    // old default reads as no pick, so the new default applies ([OLD_LAYOUT_KEYS]).
    const val LAYOUT_PORTRAIT = "nx_nds_layout_portrait_v3"
    const val LAYOUT_PORTRAIT_CONTROLLER = "nx_nds_layout_portrait_controller_v2"
    const val LAYOUT_LANDSCAPE = "nx_nds_layout_landscape_v2"
    const val BIG_SCREEN = "nx_nds_big_screen"
    const val PIP_CORNER = "nx_nds_pip_corner"
    const val PIP_SIZE = "nx_nds_pip_size"
    const val PIP_OPACITY = "nx_nds_pip_opacity"
    const val CORE_RESOLUTION = "melonds_opengl_resolution"
    const val MODE_3D = "nx_nds_3d_resolution"
    const val MAX_SCALE_3D = "nx_nds_3d_max_scale"
    const val SCALE_3D = "nx_nds_3d_scale"

    /** The note on the 3D Resolution rows while the core renders in software (they take no effect there). */
    const val SOFTWARE_NOTE = "Needs Render Mode → OpenGL"

    /** Each layout key to its previous key and that key's old default. */
    val OLD_LAYOUT_KEYS: Map<String, Pair<String, String>> = mapOf(
        LAYOUT_PORTRAIT to ("nx_nds_layout_portrait_v2" to "auto"),
        LAYOUT_PORTRAIT_CONTROLLER to ("nx_nds_layout_portrait_controller" to "stacked"),
        LAYOUT_LANDSCAPE to ("nx_nds_layout_landscape" to "stacked"),
    )

    /**
     * The stored value of layout row [key] in [values]: its own, else the old key's unless that was the old default; null
     * (no pick) when neither is set or the value is not a layout (a migrated old "auto").
     */
    fun layoutValue(values: Map<String, String>, key: String): String? {
        val (oldKey, oldDefault) = OLD_LAYOUT_KEYS.getValue(key)
        return FrontendOptions.migrateKey(values, key, oldKey, oldDefault)?.takeIf { v -> NdsLayoutChoice.entries.any { it.value == v } }
    }

    /** The keys that can be absent ("no pick"): left out of [FrontendOptions.defaults] and of a config read when unset. */
    val NO_PICK_KEYS: Set<String> = OLD_LAYOUT_KEYS.keys

    /** The three layout rows' keys. */
    val LAYOUT_KEYS: Set<String> = setOf(LAYOUT_PORTRAIT, LAYOUT_PORTRAIT_CONTROLLER, LAYOUT_LANDSCAPE)

    /** The picture-in-picture inset's rows: they only change the picture in Picture in picture. */
    val INSET_KEYS: Set<String> = setOf(PIP_CORNER, PIP_SIZE, PIP_OPACITY)

    /**
     * The layout row in use on [view]: landscape's, else the controller row while a controller that is not a clip-on
     * hides the pad ([NdsView.controllerMode]), else portrait's.
     */
    fun activeLayoutKey(view: NdsView): String = when {
        view.landscape -> LAYOUT_LANDSCAPE
        view.controllerMode -> LAYOUT_PORTRAIT_CONTROLLER
        else -> LAYOUT_PORTRAIT
    }

    /**
     * The running game's DS rows of [rows]: only the layout row in use on [view] ([activeLayoutKey]), and the inset rows
     * only while the layout shown there ([values], [screen]: an unset row's default) is Picture in picture. The rest
     * pass through. Game Settings and Emulator Settings keep every row: they set up every orientation at once.
     */
    fun inGameRows(rows: List<FrontendOption>, values: Map<String, String>, view: NdsView, screen: ScreenClass?): List<FrontendOption> {
        val active = activeLayoutKey(view)
        val pip = layoutShown(values, view.landscape, view.controllerMode, screen ?: ScreenClass.REGULAR_PHONE) == NdsLayoutChoice.PIP
        return rows.filter { (it.key !in LAYOUT_KEYS || it.key == active) && (it.key !in INSET_KEYS || pip) }
    }

    /** Shader Screens (DS and 3DS): the shader on the top screen alone, or on the touch screen too. */
    const val SHADER_SCREENS = "nx_shader_screens"
    const val SHADER_TOP = "top"
    const val SHADER_BOTH = "both"

    val shaderScreensRow = FrontendOption(
        SHADER_SCREENS, "Shader Screens", listOf(SHADER_TOP, SHADER_BOTH), SHADER_TOP,
        "Which screens the shader draws on.\nThe touch screen is left plain by default: a shader that curves or moves the picture " +
            "would put what you see away from where your finger lands.",
        visual = true, valueLabels = listOf("Top screen", "Both screens"),
    )

    /** [region] with Shader Screens Both in [values] also shading the touch screen; a picture-in-picture inset stays plain. */
    fun shaded(region: NdsRegion, values: Map<String, String>): NdsRegion =
        if (region.shaded || region.inset || values[SHADER_SCREENS] != SHADER_BOTH) region else region.copy(shaded = true)

    private const val SPLIT_NOTE = "Screen Scaling and the screen offsets do not apply to the DS screens."

    /** The DS / 3DS layout rows' note: half-folded, the fold places the screens and SELECT + Left/Right does nothing. */
    const val FOLD_NOTE = "This is the layout when not half-folded:\nhalf-folded, the fold sets it."

    /** [FOLD_NOTE] on its own line for a device that [canHalfFold]; nothing elsewhere, where it never applies. */
    fun foldNote(canHalfFold: Boolean): String = if (canHalfFold) "\n$FOLD_NOTE" else ""

    /**
     * Local Wireless (default off): a game's local multiplayer finds other NX Redux devices on the same network, through the
     * core's own room. Switched in the game too: off leaves the room at once.
     */
    const val LOCAL_WIRELESS = "nx_nds_local_wireless"
    const val LOCAL_WIRELESS_ON = "on"
    const val LOCAL_WIRELESS_OFF = "off"

    val localWirelessRow = localWirelessRowFor(LOCAL_WIRELESS)

    /** The DS and 3DS Local Wireless row, stored under [key]. */
    internal fun localWirelessRowFor(key: String): FrontendOption = FrontendOption(
        key, "Local Wireless", listOf(LOCAL_WIRELESS_ON, LOCAL_WIRELESS_OFF), LOCAL_WIRELESS_OFF,
        "A game's local multiplayer finds other NX Redux\ndevices on the same Wi-Fi: start the game on each\ndevice and use its local play menu.\n" +
            "Nothing is sent until a game turns its wireless on.\nA save state can't be loaded while another device\nis linked. Switched off in a game, it leaves at once\n(Disconnect switches it off); switched on, it joins again.\n" +
            "Turn it off on a network you share with people\nyou don't want to play with.",
        brief = "Local multiplayer with nearby devices",
        visual = false, valueLabels = listOf("On", "Off"),
    )

    fun localWireless(values: Map<String, String>): Boolean = values[LOCAL_WIRELESS] == LOCAL_WIRELESS_ON

    fun appliesTo(tag: String): Boolean = tag.trim().uppercase() == "NDS"

    private fun <E : NdsChoice> row(key: String, label: String, all: List<E>, default: E, info: String, brief: String = "") =
        FrontendOption(key, label, all.map { it.value }, default.value, info, visual = true, valueLabels = all.map { it.label }, brief = brief)

    /**
     * The three layout rows for [screen] (null: unknown, so every value and the regular phone's defaults). The row default
     * is the screen's [ndsDefault], shown while nothing is stored. Landscape omits Side by side on a Fold-shaped screen.
     */
    fun layoutRows(screen: ScreenClass?, canHalfFold: Boolean = DeviceTraits.canHalfFold): List<FrontendOption> {
        val fold = foldNote(canHalfFold)
        val known = screen ?: ScreenClass.REGULAR_PHONE
        val portraitDefault = ndsDefault(known, false)
        val landscapeAll = NdsLayoutChoice.entries.filter { offers(it, true, screen) }
        return listOf(
            row(
                LAYOUT_PORTRAIT, "Layout (portrait)", NdsLayoutChoice.entries, portraitDefault,
                "How the two screens share a portrait screen.\n" +
                    "Large screen: the big one, the other centred below it at\nleast half its size; under 2x, it fills the leftover height up to 2x.\n" +
                    "Stacked: one above the other.\nSingle screen: the big one only.\n" +
                    "Picture in picture: one big, the other small in a corner.\n" +
                    "Side by side: half the width each.\nThe screens use whole-number sizes, except the picture-in-picture\ninset and, a Large screen's touch screen filling leftover height in portrait.\n" +
                    "SELECT + Left/Right cycles it, or Layout (portrait, controller)\nwhile a controller hides the pad.\n$SPLIT_NOTE$fold",
            ),
            row(
                LAYOUT_PORTRAIT_CONTROLLER, "Layout (portrait, controller)", NdsLayoutChoice.entries, portraitDefault,
                "The portrait layout while a controller that is not a clip-on\n(Pocket Taco, FlipPad) is connected and the pad is hidden.\n" +
                    "SELECT + Left/Right cycles it then.\n$SPLIT_NOTE$fold",
                brief = "Used while a controller (not a clip-on) hides the pad",
            ),
            row(
                LAYOUT_LANDSCAPE, "Layout (landscape)", landscapeAll, ndsDefault(known, true),
                "How the two screens share a landscape screen.\nLarge screen: the big one, the other centred below it at\nleast half its size.\n" +
                    "Stacked: one above the other, the same size.\nSingle screen: the big one, centred.\n" +
                    "Picture in picture: the big one centred, the other small in a corner.\n" +
                    (if (NdsLayoutChoice.SIDE_BY_SIDE in landscapeAll) "Side by side: half the width each.\n" else "") +
                    "The screens use whole-number sizes, except the picture-in-picture\ninset and, a Large screen's touch screen filling leftover height in portrait.\nSELECT + Left/Right cycles it.\n$SPLIT_NOTE$fold",
            ),
        )
    }

    private val otherRows: List<FrontendOption> = listOf(
        row(
            BIG_SCREEN, "Big Screen", NdsScreen.entries, NdsScreen.TOP,
            "The screen shown big in picture in picture, large screen\nand single screen, and first in stacked and side by side.\nL3 swaps it.",
        ),
        row(
            PIP_CORNER, "Inset Corner", PipCorner.entries, PipCorner.TOP_RIGHT,
            "Where the small screen sits in picture in picture\n(large screen keeps it centred below). SELECT + Up/Down moves it to the next corner.",
        ),
        row(
            PIP_SIZE, "Inset Size", PipSize.entries, PipSize.MEDIUM,
            "The small screen's width in picture in picture:\n25%, 33% or 40% of the big screen's width.",
        ),
        row(
            PIP_OPACITY, "Inset Opacity", PipOpacity.entries, PipOpacity.FULL,
            "How opaque the small screen is: below 100%,\nthe big screen shows through it.",
        ),
    )

    /** [resolutionRows] for the DS. */
    fun resolutionRows(displayMax: Int?): List<FrontendOption> = resolutionRows(Res3dConsole.DS, displayMax)

    /** The keys of [resolutionRows]. */
    val RESOLUTION_KEYS: Set<String> = setOf(MODE_3D, MAX_SCALE_3D, SCALE_3D)

    /**
     * The page's rows for [screen] (null: unknown): the layout rows, the 3D Resolution rows for a display that reaches
     * [displayMax] (null: unknown), then the rest.
     */
    fun tableFor(screen: ScreenClass?, canHalfFold: Boolean = DeviceTraits.canHalfFold, displayMax: Int? = null): List<FrontendOption> =
        layoutRows(screen, canHalfFold) + resolutionRows(displayMax) + otherRows

    /**
     * Every row with every layout value ([tableFor] an unknown screen). Built when read, so the info text follows
     * [com.nxredux.mobile.layout.DeviceTraits.canHalfFold] whenever it is set.
     */
    val table: List<FrontendOption> get() = tableFor(null)

    /**
     * SELECT + Left/Right: the next layout ([delta] steps, wrapping) to set, as key to value: [LAYOUT_LANDSCAPE], else
     * [LAYOUT_PORTRAIT_CONTROLLER] in [controllerMode], else [LAYOUT_PORTRAIT]. It steps from the layout showing on [screen]
     * ([NdsSettings.layoutShown]), so an unset row moves from its default and the value saved is always a pick. Side by
     * side is skipped in landscape on a Fold-shaped screen.
     */
    fun cycleLayout(values: Map<String, String>, landscape: Boolean, controllerMode: Boolean, delta: Int, screen: ScreenClass): Pair<String, String> {
        val showing = layoutShown(values, landscape, controllerMode, screen)
        val next = NdsLayoutChoice.entries.filter { offers(it, landscape, screen) }.stepFrom(showing, delta)
        val key = if (landscape) LAYOUT_LANDSCAPE else if (controllerMode) LAYOUT_PORTRAIT_CONTROLLER else LAYOUT_PORTRAIT
        return key to next.value
    }

    /**
     * The layout the app draws under a pad skin: on a regular phone in [landscape] (as the 3DS's) the player's
     * ([layoutShown], Single screen unless picked) in the skin's one glass; null elsewhere (the Fold, a tablet, portrait),
     * where the skin's own top over touch screen stays.
     */
    fun skinLayout(values: Map<String, String>, landscape: Boolean, controllerMode: Boolean, screen: ScreenClass): NdsLayoutChoice? =
        if (!landscape || screen.isFoldShaped || screen.isTablet) null else layoutShown(values, landscape, controllerMode, screen)

    /**
     * The layout rows a pad skin ([skinOn]) ignores on [screen], shown unavailable: portrait's, and landscape's on
     * the Fold or a tablet ([skinLayout] null there). Portrait with a controller keeps its row: no skin is drawn then.
     */
    fun lockedLayoutRows(skinOn: Boolean, screen: ScreenClass): Set<String> = when {
        !skinOn -> emptySet()
        screen.isFoldShaped || screen.isTablet -> setOf(LAYOUT_PORTRAIT, LAYOUT_LANDSCAPE)
        else -> setOf(LAYOUT_PORTRAIT)
    }

    /** The layout drawn for the row in use on [screen] ([NdsSettings.layoutShown] of the parsed [values]). */
    fun layoutShown(values: Map<String, String>, landscape: Boolean, controllerMode: Boolean, screen: ScreenClass): NdsLayoutChoice =
        NdsSettings.parse(values).layoutShown(landscape, controllerMode, screen)

    /** Clockwise, the order SELECT + Down (+1) / Up (-1) walks. */
    private val CLOCKWISE = listOf(PipCorner.TOP_LEFT, PipCorner.TOP_RIGHT, PipCorner.BOTTOM_RIGHT, PipCorner.BOTTOM_LEFT)

    /** SELECT + Up/Down: the inset corner [delta] steps clockwise (wrapping) to set; saved even when PiP is not showing. */
    fun cycleCorner(values: Map<String, String>, delta: Int): Pair<String, String> {
        val next = CLOCKWISE.stepFrom(NdsSettings.parse(values).corner, delta)
        return PIP_CORNER to next.value
    }

    /** L2 (or L3, SELECT + L1): the other screen as the big one. */
    fun swapBigScreen(values: Map<String, String>): Pair<String, String> = BIG_SCREEN to NdsSettings.parse(values).big.other.value

    /** The label a hotkey shows for its new value ("Bottom screen", "Stacked"). */
    fun valueLabel(key: String, value: String): String = FrontendOptions.option(key)?.labelOf(value) ?: value
}

private fun scales(console: Res3dConsole, max: Int): List<String> {
    val top = max.coerceIn(1, console.coreMax)
    return (1..top).filter { console.scaleSteps?.contains(it) ?: true }.map { it.toString() }
}

/**
 * [console]'s 3D Resolution row and its two sub-rows: Max Scale (Auto) and Scale (Performance). [displayMax] is the biggest
 * scale the display reaches (null, unknown, offers every scale the core has); [cap] the Max Scale an unset game starts
 * with. Not [visual][FrontendOption.visual]: the core is paused while the menu shows, so an Adjust strip over the frozen
 * frame could never show the 3D change.
 */
fun resolutionRows(console: Res3dConsole, displayMax: Int?, cap: Int = console.defaultCap): List<FrontendOption> {
    val maxScales = scales(console, displayMax ?: console.coreMax)
    val perfScales = scales(console, displayMax?.let { Nds3dResolution.performanceCeiling(it, console) } ?: console.coreMax)
    val screen = when (console) {
        Res3dConsole.DS -> "DS"
        Res3dConsole.N3DS -> "3DS"
        Res3dConsole.PS2 -> "PS2"
        Res3dConsole.PSP -> "PSP"
        Res3dConsole.DOLPHIN -> "console"
        Res3dConsole.PS1, Res3dConsole.PCSX -> "PS1"
        Res3dConsole.DC -> "Dreamcast"
        Res3dConsole.N64 -> "N64"
        Res3dConsole.SATURN -> "Saturn"
        Res3dConsole.CEMU -> "console"
    }
    // what the scale draws: the PS2 and PSP cores draw the whole picture at it, the DS and 3DS ones only the 3D
    val drawn = if (console.wholePicture) "the game" else "3D"
    return listOfNotNull(
        FrontendOption(
            console.modeKey, "3D Resolution", Nds3dMode.entries.map { it.value }, Nds3dMode.AUTO.value,
            (if (console.wholePicture) "How sharply the game is drawn. The screen's size doesn't change."
            else "How sharply 3D models are drawn. 2D art, text and the screen's size don't change.") +
                (if (console.autoNative) "\nAuto draws at Native (1x). Quality and Performance can draw above it, which breaks some games' graphics (black areas, missing effects)." +
                    " A change applies the next time the game starts."
                else "\nWhile a shader takes the console's own picture (Shader Input, on the in-game Shaders page), Auto draws at 1x."),
            visual = false, valueLabels = Nds3dMode.entries.map { it.label },
        ),
        // Auto at native size: no cap to pick.
        if (console.autoNative) null else FrontendOption(
            console.maxScaleKey, "Max Scale", maxScales, cap.toString(),
            if (console.wholePicture) "The most Auto draws the game at, as a multiple of the $screen's own resolution."
            else "The most Auto draws 3D at, as a multiple of the $screen screen.",
            visual = false, valueLabels = maxScales.map { "${it}x" }, shownWhen = console.modeKey to setOf(Nds3dMode.AUTO.value),
        ),
        // Performance at native size: no scale to pick.
        if (console.nativePerformance) null else FrontendOption(
            console.scaleKey, "Scale", perfScales, console.defaultScale.toString(),
            "The fixed resolution Performance draws $drawn at, as a multiple of the $screen screen.",
            visual = false, valueLabels = perfScales.map { "${it}x" }, shownWhen = console.modeKey to setOf(Nds3dMode.PERFORMANCE.value),
        ),
    )
}
