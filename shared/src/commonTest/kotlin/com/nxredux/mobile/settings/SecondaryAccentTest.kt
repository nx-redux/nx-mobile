package com.nxredux.mobile.settings

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Secondary accent setting (the bar behind a selected option's value): Auto (the accent at 45 % brightness), then its
 * own dark presets; stored by id, Auto (the default) when missing or unknown, an old Accent preset id as the dark colour
 * of its hue.
 */
class SecondaryAccentTest {
    // Auto, which on the default White accent is dark gray (Graphite).
    @Test fun theDefaultIsAutoGraphiteOnWhite() {
        assertEquals(SecondaryAccent.Auto, SecondaryAccent.DEFAULT)
        assertEquals(0x222223, SecondaryAccent.DEFAULT.rgb(AccentPreset.DEFAULT))
        assertEquals(0xDCDCDC, SecondaryAccent.DEFAULT.onRgb())
    }

    @Test fun autoThenItsOwnPresetsInOrder() {
        assertEquals(
            listOf(
                "Auto" to null, "Teal" to 0x07201D, "Red" to 0x251111, "Rust" to 0x261C11, "Bronze" to 0x261D05, "Moss" to 0x182308,
                "Navy" to 0x081C25, "Plum" to 0x1D1B26, "Wine" to 0x251920, "Graphite" to 0x222223,
            ),
            SecondaryAccent.entries.map { it.label to (it as? SecondaryAccent.Preset)?.rgb(AccentPreset.SKY) },
        )
    }

    @Test fun everyIdParsesBackAndUnknownIsAuto() {
        for (s in SecondaryAccent.entries) assertEquals(s, SecondaryAccent.fromId(s.id))
        assertEquals(SecondaryAccent.Auto, SecondaryAccent.fromId(null))
        assertEquals(SecondaryAccent.Auto, SecondaryAccent.fromId(""))
        assertEquals(SecondaryAccent.Auto, SecondaryAccent.fromId("green"))
    }

    // Stored before the Secondary accent had its own presets: the Accent ids read as the dark colour of the same hue.
    @Test fun oldAccentIdsReadAsTheirDarkHue() {
        fun of(id: String) = (SecondaryAccent.fromId(id) as SecondaryAccent.Preset).preset
        assertEquals(
            listOf(SecondaryPreset.RUST, SecondaryPreset.BRONZE, SecondaryPreset.MOSS, SecondaryPreset.NAVY, SecondaryPreset.PLUM, SecondaryPreset.WINE, SecondaryPreset.GRAPHITE),
            listOf("orange", "amber", "lime", "sky", "violet", "pink", "white").map(::of),
        )
        assertEquals(SecondaryPreset.TEAL, of("teal"))
        assertEquals(SecondaryPreset.RED, of("red"))
    }

    @Test fun stepWrapsBothWays() {
        assertEquals(SecondaryAccent.Preset(SecondaryPreset.TEAL), SecondaryAccent.Auto.step(1))
        assertEquals(SecondaryAccent.Auto, SecondaryAccent.Preset(SecondaryPreset.GRAPHITE).step(1))
        assertEquals(SecondaryAccent.Preset(SecondaryPreset.GRAPHITE), SecondaryAccent.Auto.step(-1))
    }

    /** Each channel times 0.15, rounded to the nearest (half up), matching each preset's Auto pair. */
    @Test fun autoIsTheAccentAt15PercentWhiteGivesGraphite() {
        assertEquals(0x251111, SecondaryAccent.Auto.rgb(AccentPreset.RED))     // (248, 113, 113) -> (37.2, 16.95, 16.95) -> (37, 17, 17)
        assertEquals(0x081C25, SecondaryAccent.Auto.rgb(AccentPreset.SKY))     // (56, 189, 248) -> (8.4, 28.35, 37.2) -> (8, 28, 37)
        assertEquals(0x222223, SecondaryAccent.Auto.rgb(AccentPreset.WHITE))   // (228, 228, 231) -> (34.2, 34.2, 34.65) -> (34, 34, 35)
    }

    @Test fun theTextOnTheBarIsAlwaysLight() {
        for (s in SecondaryAccent.entries) assertEquals(0xDCDCDC, s.onRgb(), s.label)
    }
}
