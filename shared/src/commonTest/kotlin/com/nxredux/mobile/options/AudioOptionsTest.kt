package com.nxredux.mobile.options

import kotlin.test.assertFalse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AudioOptionsTest {
    @Test fun defaultsToHigh() {
        assertEquals("High", AudioOptions.row.default)
        assertEquals(AudioOptions.HIGH, AudioOptions.qualityOf(emptyMap()))
    }

    @Test fun levelsAreTheHandheldsInOrder() {
        assertEquals(listOf("Low", "Medium", "High", "Max"), AudioOptions.row.values)
        assertEquals(listOf(0, 1, 2, 3), AudioOptions.row.values.map { AudioOptions.qualityOf(mapOf(AudioOptions.RESAMPLING to it)) })
    }

    @Test fun unknownValueIsHigh() {
        assertEquals(AudioOptions.HIGH, AudioOptions.qualityOf(mapOf(AudioOptions.RESAMPLING to "Ultra")))
    }

    @Test fun everyConsoleHasTheRowAfterTheSpeedRows() {
        for (tag in listOf("GBA", "NDS", "PS", "3DS", "DC", "")) {
            val rows = ConsoleSettings.tableFor(tag)
            assertEquals(AudioOptions.rowsFor(tag), rows.takeLast(AudioOptions.rowsFor(tag).size), tag)
            assertTrue(ConsoleSettings.all.containsAll(AudioOptions.rows), tag)
        }
    }

    @Test fun rowIsCompactWithItsTextBehindInfo() {
        assertEquals("", AudioOptions.row.brief)
        assertTrue(AudioOptions.row.info.isNotBlank())
    }

    // Audio Buffer: Auto is the runner's own size (0); a size in ms otherwise; read at launch.
    @Test fun theBufferRowGivesTheRunnerItsSize() {
        assertEquals(listOf("Auto", "50 ms", "75 ms", "100 ms"), AudioOptions.bufferRow.values.map(AudioOptions.bufferRow::labelOf))
        assertEquals(0, AudioOptions.bufferMsOf(emptyMap(), "GBA"))
        assertEquals(0, AudioOptions.bufferMsOf(mapOf(AudioOptions.BUFFER to "auto"), "SNES"))
        assertEquals(75, AudioOptions.bufferMsOf(mapOf(AudioOptions.BUFFER to "75"), "GBA"))
        assertEquals(0, AudioOptions.bufferMsOf(mapOf(AudioOptions.BUFFER to "huge"), "GBA"))
        // Auto is 50 ms on the heavy consoles (Wii, GameCube, PS2); a chosen size wins there too.
        for (tag in listOf("WII", "GC", "PS2")) assertEquals(AudioOptions.HEAVY_BUFFER_MS, AudioOptions.bufferMsOf(emptyMap(), tag), tag)
        assertEquals(50, AudioOptions.bufferMsOf(mapOf(AudioOptions.BUFFER to "auto"), "WII"))
        assertEquals(100, AudioOptions.bufferMsOf(mapOf(AudioOptions.BUFFER to "100"), "PS2"))
        assertTrue(AudioOptions.bufferRow.atLaunch)
    }

    // Fill Audio Gaps: Auto (with Frame Skip Off), On, Off as the runner's 0, 1, 2; live.
    @Test fun theFillGapsRowGivesTheRunnerItsMode() {
        assertEquals(listOf("Auto", "On", "Off"), AudioOptions.fillGapsRow.values.map(AudioOptions.fillGapsRow::labelOf))
        assertEquals(listOf(0, 1, 2), AudioOptions.fillGapsRow.values.map { AudioOptions.fillGapsOf(mapOf(AudioOptions.FILL_GAPS to it)) })
        assertEquals(0, AudioOptions.fillGapsOf(emptyMap()))
        assertEquals(0, AudioOptions.fillGapsOf(mapOf(AudioOptions.FILL_GAPS to "sometimes")))
        assertEquals(false, AudioOptions.fillGapsRow.atLaunch)
    }

    // The pad's mic button, per game, on the two consoles with a mic: DS and 3DS.
    @Test fun the_mic_button_row_is_ds_and_3ds_only() {
        assertTrue(AudioOptions.MIC_BUTTON in AudioOptions.rowsFor("NDS").map { it.key })
        assertTrue(AudioOptions.MIC_BUTTON in AudioOptions.rowsFor("3DS").map { it.key })
        assertTrue(AudioOptions.MIC_BUTTON !in AudioOptions.rowsFor("GBA").map { it.key })
        assertTrue(AudioOptions.MIC_BUTTON !in FrontendOptions.defaults("GBA"))
        assertEquals("hide", FrontendOptions.defaults("NDS")[AudioOptions.MIC_BUTTON])
        assertEquals(OptionGroup.AUDIO, OptionGroup.of(AudioOptions.MIC_BUTTON))
    }

    @Test fun the_mic_button_is_hidden_unless_shown() {
        assertEquals("hide", AudioOptions.micButtonRow.default)
        assertFalse(AudioOptions.micButtonShown(emptyMap()))
        assertFalse(AudioOptions.micButtonShown(mapOf(AudioOptions.MIC_BUTTON to "hide")))
        assertTrue(AudioOptions.micButtonShown(mapOf(AudioOptions.MIC_BUTTON to "show")))
        assertEquals("show", AudioOptions.micButtonToggled(true))
        assertEquals("hide", AudioOptions.micButtonToggled(false))
    }

    // The old switch (one for every DS / 3DS game) on: games without their own choice show the button, as before.
    @Test fun the_old_switch_on_seeds_show() {
        assertEquals(mapOf(AudioOptions.MIC_BUTTON to "show"), AudioOptions.micButtonDefaults("NDS", legacyShown = true))
        assertEquals(mapOf(AudioOptions.MIC_BUTTON to "show"), AudioOptions.micButtonDefaults("3DS", legacyShown = true))
        assertEquals(emptyMap(), AudioOptions.micButtonDefaults("NDS", legacyShown = false))
        assertEquals(emptyMap(), AudioOptions.micButtonDefaults("GBA", legacyShown = true))
        val ds = com.nxredux.mobile.runner.CoreRegistry.forTag("NDS")!!
        val page = EmulatorSettings.page("NDS", ds, null, ds.defaultOptions + AudioOptions.micButtonDefaults("NDS", true), null, null, forGame = true)
        assertEquals("show", page.console.first { it.option.key == AudioOptions.MIC_BUTTON }.value)
    }

    // The Mic button is a game's choice: a save for the console (the in-game Save for Console) leaves it out, so no
    // console-wide value the Emulator Settings page can't show is written.
    @Test fun a_console_save_leaves_the_mic_button_out() {
        val values = listOf(AudioOptions.RESAMPLING to "High", AudioOptions.MIC_BUTTON to "hide")
        assertEquals(listOf(AudioOptions.RESAMPLING to "High"), AudioOptions.forConsoleSave(values))
    }
}
