package com.nxredux.mobile.options

import com.nxredux.mobile.ui.pad.NxButton

/**
 * Turbo fire's values, for every console, as RetroArch's Turbo Button (here Hold Turbo Button), Turbo Period and
 * Turbo Duty Cycle: the button the Hold Turbo shortcut fires, the frames one turbo press and release take, and how many
 * of them the button is pressed (Half Period: half, rounded down). Set app-wide, an emulator's or game's own over them
 * ([TurboValues]), and applied live. Compact rows, as [SpeedOptions].
 */
object TurboOptions {
    const val LABEL = "Turbo"
    const val BUTTON = "nx_turbo_button"
    const val PERIOD = "nx_turbo_period"
    const val DUTY_CYCLE = "nx_turbo_duty_cycle"
    const val HALF_PERIOD = "Half Period"
    const val SOURCE = "nx_turbo_source"
    const val SOURCE_EMULATOR = "Emulator"
    const val SOURCE_APP = "App"

    /**
     * The buttons an emulator fires turbo with itself (gambatte, gpSP, mGBA and fceumm read RetroPad X / Y as Turbo A / B,
     * mGBA also L2 / R2 as Turbo L / R; gpSP's R2 is its fast-forward), each with the button it pulses; empty for one without.
     */
    fun coreTurbo(tag: String?): Map<NxButton, NxButton> = when (tag) {
        "GB", "GBC", "SGB", "GBA", "FC", "FDS" -> mapOf(NxButton.X to NxButton.A, NxButton.Y to NxButton.B)
        "MGBA" -> mapOf(NxButton.X to NxButton.A, NxButton.Y to NxButton.B, NxButton.L2 to NxButton.L1, NxButton.R2 to NxButton.R1)
        else -> emptyMap()
    }

    /** The Hold Turbo Button's values, named as the Toggle Turbo shortcuts name them. */
    internal val buttons = linkedMapOf(
        "A" to NxButton.A, "B" to NxButton.B, "X" to NxButton.X, "Y" to NxButton.Y,
        "L" to NxButton.L1, "L2" to NxButton.L2, "R" to NxButton.R1, "R2" to NxButton.R2,
    )
    // RetroArch's default.
    internal const val DEFAULT_BUTTON = "B"

    // The handheld's cadence: half of it pressed, half released.
    internal const val DEFAULT_PERIOD = 4
    private const val MIN_PERIOD = 2
    private const val MAX_PERIOD = 30

    internal val periods = MIN_PERIOD..MAX_PERIOD
    internal val dutyCycles = 1..MAX_PERIOD

    private fun frames(n: Int) = if (n == 1) "1 frame" else "$n frames"

    /** The value rows, in the order every turbo page lists them; [rows] picks a console's. */
    val table: List<FrontendOption> = listOf(
        FrontendOption(
            BUTTON, "Hold Turbo Button", buttons.keys.toList(), DEFAULT_BUTTON,
            "The button the Hold Turbo shortcut fires\nrepeatedly while held. This button itself\nstays a normal one.",
            visual = false,
        ),
        FrontendOption(
            SOURCE, "TA / TB Turbo", listOf(SOURCE_EMULATOR, SOURCE_APP), SOURCE_EMULATOR,
            "Who fires the pad's turbo buttons: the\nemulator at its own speed, or the app at\nTurbo Period and Turbo Duty Cycle.",
            visual = false,
        ),
        FrontendOption(
            PERIOD, "Turbo Period", periods.map(Int::toString), DEFAULT_PERIOD.toString(),
            "How many frames one turbo press and release\ntake together. Lower fires faster; a game may\nmiss presses that come too fast.",
            visual = false, valueLabels = periods.map(::frames),
        ),
        FrontendOption(
            DUTY_CYCLE, "Turbo Duty Cycle", listOf(HALF_PERIOD) + dutyCycles.map(Int::toString), HALF_PERIOD,
            "How many frames of the Turbo Period the button\nstays pressed. As long as the period or longer,\nit never lets go.",
            visual = false, valueLabels = listOf("") + dutyCycles.map(::frames),
        ),
    )

    /** The row stored as [key]; null for any other key. */
    fun row(key: String): FrontendOption? = table.firstOrNull { it.key == key }

    /** The row stored as [key] as [tag]'s page offers it ([rows]); null when that page has no such row. */
    fun row(key: String, tag: String?): FrontendOption? = rows(tag).firstOrNull { it.key == key }

    /**
     * The value rows [tag]'s turbo page lists (null: the app-wide page): TA / TB Turbo only where the core has its own
     * turbo ([coreTurbo]), whose buttons leave Hold Turbo Button's choices, as turbo of a turbo button.
     */
    fun rows(tag: String?): List<FrontendOption> {
        val core = coreTurbo(tag)
        if (core.isEmpty()) return table.filter { it.key != SOURCE }
        return table.map { o -> if (o.key == BUTTON) o.copy(values = o.values.filter { buttons[it] !in core }) else o }
    }
}

/**
 * One level's turbo values (app-wide, a console's or a game's) by [TurboOptions] key: a present key sets that value here,
 * an absent one inherits the level under it, the app-wide level its row's default. Kept in row order.
 */
data class TurboValues(val values: Map<String, String> = emptyMap()) {
    /** [key] set to [value] here; an unknown key changes nothing. */
    fun with(key: String, value: String): TurboValues =
        TurboValues(TurboOptions.table.mapNotNull { o -> (if (o.key == key) value else values[o.key])?.let { o.key to it } }.toMap())

    /** [key] inherits again. */
    fun inheriting(key: String): TurboValues = TurboValues(values - key)

    /** These values over [base]'s: turbo fire as the game reads it. */
    fun over(base: TurboValues): TurboSettings = TurboSettings.parse(base.values + values)

    companion object {
        val NONE = TurboValues()

        /** The turbo keys of [values] that hold a value their row offers; any other value is as absent. */
        fun fromConfig(values: Map<String, String>): TurboValues =
            TurboValues(TurboOptions.table.mapNotNull { o -> values[o.key]?.takeIf { it in o.values }?.let { o.key to it } }.toMap())

        fun toConfig(v: TurboValues): List<Pair<String, String>> = v.values.toList()

        /**
         * For a config save writing [v] ([toConfig]): drops every turbo line it doesn't write, since the cfg render keeps
         * any line it isn't given, and a value given back must inherit again rather than stay in the file.
         */
        fun droppedOnSave(v: TurboValues): (String) -> Boolean = { key -> TurboOptions.row(key) != null && key !in v.values }

        /** One line for a pref: `nx_turbo_period=6;nx_turbo_button=A`. */
        fun encode(v: TurboValues): String = v.values.entries.joinToString(";") { (k, x) -> "$k=$x" }

        fun decode(s: String): TurboValues =
            fromConfig(s.split(';').associate { it.substringBefore('=', "").trim() to it.substringAfter('=', "").trim() })
    }
}

/**
 * Turbo fire as the game reads it: the cadence, pressed the first [pressedFrames] of every [period] frames, the
 * [button] Hold Turbo fires, and who fires the core's own turbo buttons ([appTurbo]).
 */
data class TurboSettings(
    val period: Int = TurboOptions.DEFAULT_PERIOD,
    val pressedFrames: Int = period / 2,
    val button: NxButton = TurboOptions.buttons.getValue(TurboOptions.DEFAULT_BUTTON),
    /** TA / TB Turbo is App: the core's own turbo buttons ([TurboOptions.coreTurbo]) fire the app's turbo instead. */
    val appTurbo: Boolean = false,
) {
    companion object {
        /** From saved [values]; anything unknown is the default. */
        fun parse(values: Map<String, String>): TurboSettings {
            val period = values[TurboOptions.PERIOD]?.toIntOrNull()?.takeIf { it in TurboOptions.periods }
                ?: TurboOptions.DEFAULT_PERIOD
            val duty = values[TurboOptions.DUTY_CYCLE]?.toIntOrNull()?.takeIf { it in TurboOptions.dutyCycles }
            val button = TurboOptions.buttons[values[TurboOptions.BUTTON]] ?: TurboOptions.buttons.getValue(TurboOptions.DEFAULT_BUTTON)
            return TurboSettings(period, duty ?: period / 2, button, values[TurboOptions.SOURCE] == TurboOptions.SOURCE_APP)
        }
    }
}
