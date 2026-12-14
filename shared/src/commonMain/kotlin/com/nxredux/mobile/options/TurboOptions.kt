package com.nxredux.mobile.options

import com.nxredux.mobile.ui.nx.NxButton

/**
 * Turbo fire's values, for every console, as RetroArch's Turbo Button, Turbo Period and Turbo Duty Cycle: the button
 * the Hold Turbo shortcut fires, the frames one turbo press and release take, and how many of them the button is
 * pressed (Half Period: half, rounded down). Set app-wide, a console's or game's own over them ([TurboValues]), and
 * applied live. Compact rows, as [SpeedOptions].
 */
object TurboOptions {
    const val BUTTON = "nx_turbo_button"
    const val PERIOD = "nx_turbo_period"
    const val DUTY_CYCLE = "nx_turbo_duty_cycle"
    const val HALF_PERIOD = "Half Period"

    /** The Turbo Button's values, named as the Toggle Turbo shortcuts name them. */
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

    /** The value rows, in the order every turbo page lists them. */
    val table: List<FrontendOption> = listOf(
        FrontendOption(
            BUTTON, "Turbo Button", buttons.keys.toList(), DEFAULT_BUTTON,
            "The button the Hold Turbo shortcut fires\nrepeatedly while held. This button itself\nstays a normal one.",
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
 * Turbo fire as the game reads it: the cadence, pressed the first [pressedFrames] of every [period] frames, and the
 * [button] Hold Turbo fires.
 */
data class TurboSettings(
    val period: Int = TurboOptions.DEFAULT_PERIOD,
    val pressedFrames: Int = period / 2,
    val button: NxButton = TurboOptions.buttons.getValue(TurboOptions.DEFAULT_BUTTON),
) {
    companion object {
        /** From saved [values]; anything unknown is the default. */
        fun parse(values: Map<String, String>): TurboSettings {
            val period = values[TurboOptions.PERIOD]?.toIntOrNull()?.takeIf { it in TurboOptions.periods }
                ?: TurboOptions.DEFAULT_PERIOD
            val duty = values[TurboOptions.DUTY_CYCLE]?.toIntOrNull()?.takeIf { it in TurboOptions.dutyCycles }
            val button = TurboOptions.buttons[values[TurboOptions.BUTTON]] ?: TurboOptions.buttons.getValue(TurboOptions.DEFAULT_BUTTON)
            return TurboSettings(period, duty ?: period / 2, button)
        }
    }
}
