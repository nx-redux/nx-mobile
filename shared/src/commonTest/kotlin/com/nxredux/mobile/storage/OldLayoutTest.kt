package com.nxredux.mobile.storage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OldLayoutTest {
    private val games = mapOf(
        "MD" to setOf("Sonic.md", "Sonic.zip", "Shared.zip"),
        "SMS" to setOf("Alex Kidd.sms", "Sonic.zip.sms", "Shared.zip"),
        "GG" to setOf("Columns.gg"),
        "SEGACD" to setOf("Sonic CD.chd"),
    )
    private fun now(path: String) = OldLayout.current(path) { games }

    @Test fun a_state_folder_takes_its_consoles_name() {
        assertEquals(".userdata/shared/GBA-mgba/Pac-Man.state.auto", now(".userdata/shared/MGBA-mgba/Pac-Man.state.auto"))
        assertEquals(".userdata/shared/SFC-mednafen_supafaust/Zelda.sfc.st0", now(".userdata/shared/SUPA-mednafen_supafaust/Zelda.sfc.st0"))
        assertEquals(".userdata/shared/PS-swanstation/Crash/memcard.bin", now(".userdata/shared/PSX-swanstation/Crash/memcard.bin"))
    }

    @Test fun a_folder_already_named_by_its_console_and_one_of_no_console_stay() {
        for (p in listOf(
            ".userdata/shared/GBA-mgba/Pac-Man.state.auto", ".userdata/shared/GBA-gpsp/x.state", ".userdata/shared/SGB-mgba/x.state",
            ".userdata/shared/PORTS-portmaster/x", ".userdata/shared/music-player/list.m3u", ".userdata/shared/game_time.db",
            ".userdata/shared/noDash/x", "Saves/MGBA/x.srm", "Roms/x", ".userdata/android/hidden.txt",
            ".userdata/android/ra/cache/login.json", ".userdata/android/.import-staging/0.bmp", ".userdata/android/GBA-gpsp/minarch.cfg",
        )) assertEquals(p, now(p), p)
    }

    @Test fun pictures_and_markers_join_the_states_of_their_tags_own_emulator() {
        assertEquals(".userdata/shared/GBA-mgba/Pac-Man.gba.9.bmp", now(".userdata/shared/.minui/MGBA/Pac-Man.gba.9.bmp"))
        assertEquals(".userdata/shared/GBA-gpsp/Pac-Man.gba.txt", now(".userdata/shared/.minui/GBA/Pac-Man.gba.txt"))
        assertEquals(".userdata/shared/PS-swanstation/Crash.chd.0.bmp", now(".userdata/shared/.minui/PSX/Crash.chd.0.bmp"))
        assertEquals(".userdata/shared/MD-picodrive/Sonic.md.txt", now(".userdata/shared/.minui/MD/Sonic.md.txt"))
        assertEquals(".userdata/shared/GB-gambatte/Tetris.gb.3.bmp", now(".userdata/shared/.minui/GB/Tetris.gb.3.bmp"))
    }

    @Test fun the_recents_and_pins_become_this_phones_own() {
        assertEquals(NxPaths.RECENTS, now(".userdata/shared/.minui/recent.txt"))
        assertEquals(NxPaths.SHORTCUTS, now(".userdata/shared/.minui/shortcuts.txt"))
    }

    @Test fun a_minui_file_with_no_place_now_has_none() {
        assertNull(now(".userdata/shared/.minui/PORTS/Celeste.sh.txt"))
        assertNull(now(".userdata/shared/.minui/placeholders/x.png"))
        assertNull(now(".userdata/shared/.minui/game_switcher.txt"))
    }

    @Test fun a_file_of_the_shared_gpgx_folder_goes_to_its_games_console() {
        assertEquals(".userdata/shared/SMS-genesis_plus_gx/Alex Kidd.sms.st0", now(".userdata/shared/GPGX-genesis_plus_gx/Alex Kidd.sms.st0"))
        assertEquals(".userdata/shared/SMS-genesis_plus_gx/Alex Kidd.state.auto", now(".userdata/shared/GPGX-genesis_plus_gx/Alex Kidd.state.auto"))
        assertEquals(".userdata/shared/MD-genesis_plus_gx/Sonic.state1", now(".userdata/shared/GPGX-genesis_plus_gx/Sonic.state1"))
        assertEquals(".userdata/shared/SEGACD-genesis_plus_gx/Sonic CD.chd.9.bmp", now(".userdata/shared/.minui/GPGX/Sonic CD.chd.9.bmp"))
        assertEquals(".userdata/shared/GG-genesis_plus_gx/Columns.gg.txt", now(".userdata/shared/.minui/GPGX/Columns.gg.txt"))
        // the longest ROM name the file is named after: `Sonic.zip.sms`'s, not `Sonic.zip`'s
        assertEquals(".userdata/shared/SMS-genesis_plus_gx/Sonic.zip.sms.st0", now(".userdata/shared/GPGX-genesis_plus_gx/Sonic.zip.sms.st0"))
    }

    // Two consoles' games of one name: a file with the ROM's extension in its name is that game's, however long the other's name.
    @Test fun a_shared_file_named_after_a_whole_rom_name_is_that_games() {
        val pair = mapOf("MD" to setOf("Sonic.md"), "SMS" to setOf("Sonic.sms"))
        fun at(path: String) = OldLayout.current(path) { pair }
        assertEquals(".userdata/shared/MD-genesis_plus_gx/Sonic.md.txt", at(".userdata/shared/.minui/GPGX/Sonic.md.txt"))
        assertEquals(".userdata/shared/MD-genesis_plus_gx/Sonic.md.st0", at(".userdata/shared/GPGX-genesis_plus_gx/Sonic.md.st0"))
        assertEquals(".userdata/shared/SMS-genesis_plus_gx/Sonic.sms.9.bmp", at(".userdata/shared/.minui/GPGX/Sonic.sms.9.bmp"))
        // the stem alone is both games': the one file they shared goes to Genesis
        assertEquals(".userdata/shared/MD-genesis_plus_gx/Sonic.state.auto", at(".userdata/shared/GPGX-genesis_plus_gx/Sonic.state.auto"))
    }

    @Test fun the_markers_of_a_shared_folder_name_their_games_by_console() {
        val names = listOf("Alex Kidd.sms.txt", "Alex Kidd.sms.9.bmp", "Columns.gg.0.bmp", "Sonic.md.txt", "notes", "Unknown.xyz.txt")
        assertEquals(
            mapOf("SMS" to setOf("Alex Kidd.sms"), "GG" to setOf("Columns.gg"), "MD" to setOf("Sonic.md")),
            OldLayout.gamesOfMarkers("GPGX", names),
        )
        assertEquals(emptyMap(), OldLayout.gamesOfMarkers("GBA", listOf("Wars.gba.txt")))
    }

    @Test fun a_shared_file_of_no_library_game_goes_by_its_rom_extension_then_to_genesis() {
        assertEquals(".userdata/shared/GG-genesis_plus_gx/Inner Name.gg.st0", now(".userdata/shared/GPGX-genesis_plus_gx/Inner Name.gg.st0"))
        assertEquals(".userdata/shared/SEGACD-genesis_plus_gx/Lunar.cue.txt", now(".userdata/shared/.minui/GPGX/Lunar.cue.txt"))
        assertEquals(".userdata/shared/MD-genesis_plus_gx/Unknown.state.auto", now(".userdata/shared/GPGX-genesis_plus_gx/Unknown.state.auto"))
        // a name two consoles' games share tells nothing
        assertEquals(".userdata/shared/MD-genesis_plus_gx/Shared.zip.st0", now(".userdata/shared/GPGX-genesis_plus_gx/Shared.zip.st0"))
    }

    @Test fun a_settings_folder_takes_its_consoles_name_and_was_never_shared() {
        assertEquals(".userdata/android/GBA-mgba/minarch.cfg", now(".userdata/android/MGBA-mgba/minarch.cfg"))
        assertEquals(".userdata/android/PS-swanstation/Crash.chd.cfg", now(".userdata/android/PSX-swanstation/Crash.chd.cfg"))
        assertEquals(".userdata/android/MD-genesis_plus_gx/Alex Kidd.sms.cfg", now(".userdata/android/GPGX-genesis_plus_gx/Alex Kidd.sms.cfg"))
        assertEquals(".userdata/android/SMS-genesis_plus_gx/minarch.cfg", now(".userdata/android/GPGX_SMS-genesis_plus_gx/minarch.cfg"))
        assertEquals(".userdata/android/SEGACD-genesis_plus_gx/minarch.cfg", now(".userdata/android/GPGX_SEGACD-genesis_plus_gx/minarch.cfg"))
    }

    @Test fun the_library_is_asked_only_for_a_shared_folder() {
        var asked = 0
        val ask = { asked++; games }
        OldLayout.current(".userdata/shared/MGBA-mgba/x.state", ask)
        OldLayout.current(".userdata/shared/.minui/GBA/x.gba.txt", ask)
        OldLayout.current(".userdata/android/GPGX-genesis_plus_gx/minarch.cfg", ask)
        assertEquals(0, asked)
        OldLayout.current(".userdata/shared/GPGX-genesis_plus_gx/x.state", ask)
        assertEquals(1, asked)
    }

    @Test fun old_folders_are_the_ones_named_by_an_emulator_tag() {
        for (name in listOf("MGBA-mgba", "SUPA-mednafen_supafaust", "PSX-swanstation", "GPGX-genesis_plus_gx", "GPGX_SMS-genesis_plus_gx"))
            assertTrue(OldLayout.isOldFolder(name), name)
        for (name in listOf("GBA-mgba", "GBA-gpsp", "MD-genesis_plus_gx", "SGB-mgba", "PORTS-portmaster", "music-player", "ra", ".minui", "-x"))
            assertFalse(OldLayout.isOldFolder(name), name)
    }
}
