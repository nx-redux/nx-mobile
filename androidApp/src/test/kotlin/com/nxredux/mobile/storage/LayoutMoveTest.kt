package com.nxredux.mobile.storage

import com.nxredux.mobile.writeFile
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LayoutMoveTest {
    @get:Rule val tmp = TemporaryFolder()
    private val t0 = 1_700_000_000_000L
    private val shared = ".userdata/shared"
    private val settings = ".userdata/android"

    private fun file(root: File, path: String, text: String, mtime: Long = t0) = writeFile(root, path, text, mtime)

    private fun files(root: File): Set<String> =
        root.walkTopDown().filter { it.isFile }.map { it.relativeTo(root).invariantSeparatorsPath }.toSet()

    private fun folders(root: File, parent: String): Set<String> = File(root, parent).list().orEmpty().toSet()

    private fun run(root: File, games: Map<String, Set<String>> = emptyMap()) = LayoutMove.run(root) { games }

    @Test fun an_old_root_ends_in_todays_layout_with_no_minui_folder() {
        val root = tmp.newFolder("sd")
        file(root, "$shared/MGBA-mgba/Pac-Man.state.auto", "state")
        file(root, "$shared/.minui/MGBA/Pac-Man.gba.9.bmp", "picture")
        file(root, "$shared/.minui/MGBA/Pac-Man.gba.txt", "9")
        file(root, "$shared/GBA-gpsp/Wars.state.auto", "wars")
        file(root, "$shared/.minui/GBA/Wars.gba.txt", "9")
        file(root, "$shared/SUPA-mednafen_supafaust/Zelda.sfc.st0", "zelda")
        file(root, "$shared/PSX-swanstation/Crash.state1", "crash")
        file(root, "$shared/.minui/PSX/Crash.chd.1.bmp", "crash picture")
        file(root, "$shared/.minui/recent.txt", "/Roms/a")
        file(root, "$shared/.minui/shortcuts.txt", "/Roms/b")
        file(root, "$shared/game_time.db", "db")
        file(root, "$settings/MGBA-mgba/minarch.cfg", "mgba")
        file(root, "$settings/GPGX_SMS-genesis_plus_gx/Alex Kidd.sms.cfg", "alex")
        file(root, "$settings/hidden.txt", "h")
        file(root, "Saves/GBA/Pac-Man.srm", "sram")

        assertTrue(LayoutMove.due(root))
        assertEquals(11, run(root))

        assertEquals(
            setOf(
                "$shared/GBA-mgba/Pac-Man.state.auto", "$shared/GBA-mgba/Pac-Man.gba.9.bmp", "$shared/GBA-mgba/Pac-Man.gba.txt",
                "$shared/GBA-gpsp/Wars.state.auto", "$shared/GBA-gpsp/Wars.gba.txt",
                "$shared/SFC-mednafen_supafaust/Zelda.sfc.st0",
                "$shared/PS-swanstation/Crash.state1", "$shared/PS-swanstation/Crash.chd.1.bmp",
                "$shared/game_time.db",
                "$settings/recent.txt", "$settings/shortcuts.txt", "$settings/hidden.txt",
                "$settings/GBA-mgba/minarch.cfg", "$settings/SMS-genesis_plus_gx/Alex Kidd.sms.cfg",
                "Saves/GBA/Pac-Man.srm",
            ),
            files(root),
        )
        assertEquals(setOf("GBA-mgba", "GBA-gpsp", "SFC-mednafen_supafaust", "PS-swanstation", "game_time.db"), folders(root, shared))
        assertEquals(setOf("GBA-mgba", "SMS-genesis_plus_gx", "recent.txt", "shortcuts.txt", "hidden.txt"), folders(root, settings))
        assertEquals("/Roms/a", File(root, NxPaths.RECENTS).readText())
        assertEquals(t0, File(root, "$shared/GBA-mgba/Pac-Man.state.auto").lastModified() / 1000 * 1000)
        assertFalse(LayoutMove.due(root))
        assertEquals(0, run(root))
    }

    @Test fun a_root_already_in_todays_layout_is_not_due() {
        val root = tmp.newFolder("sd")
        file(root, "$shared/GBA-mgba/Pac-Man.state.auto", "state")
        file(root, "$shared/MD-genesis_plus_gx/Sonic.state", "state")
        file(root, "$settings/recent.txt", "r")
        file(root, "$settings/GBA-mgba/minarch.cfg", "cfg")
        assertFalse(LayoutMove.due(root))
        assertFalse(LayoutMove.due(tmp.newFolder("empty")))
    }

    @Test fun where_both_places_hold_a_name_the_newer_file_stays_and_the_other_goes() {
        val root = tmp.newFolder("sd")
        file(root, "$shared/MGBA-mgba/Newer.state", "old folder, newer", t0)
        file(root, "$shared/GBA-mgba/Newer.state", "new folder, older", t0 - 60_000)
        file(root, "$shared/MGBA-mgba/Older.state", "old folder, older", t0 - 60_000)
        file(root, "$shared/GBA-mgba/Older.state", "new folder, newer", t0)
        file(root, "$shared/MGBA-mgba/Tie.state", "old folder", t0)
        file(root, "$shared/GBA-mgba/Tie.state", "new folder", t0)
        file(root, "$shared/.minui/MGBA/Newer.gba.txt", "5", t0)
        file(root, "$shared/GBA-mgba/Newer.gba.txt", "2", t0 - 60_000)
        file(root, "$settings/MGBA-mgba/minarch.cfg", "mine", t0)
        file(root, "$settings/GBA-mgba/minarch.cfg", "link session's", t0 - 60_000)
        file(root, "$shared/.minui/recent.txt", "old list", t0 - 60_000)
        file(root, NxPaths.RECENTS, "new list", t0)

        run(root)

        assertEquals("old folder, newer", File(root, "$shared/GBA-mgba/Newer.state").readText())
        assertEquals("new folder, newer", File(root, "$shared/GBA-mgba/Older.state").readText())
        assertEquals("new folder", File(root, "$shared/GBA-mgba/Tie.state").readText())
        assertEquals("5", File(root, "$shared/GBA-mgba/Newer.gba.txt").readText())
        assertEquals("mine", File(root, "$settings/GBA-mgba/minarch.cfg").readText())
        assertEquals("new list", File(root, NxPaths.RECENTS).readText())
        assertEquals(setOf("GBA-mgba"), folders(root, shared))
        assertEquals(setOf("GBA-mgba", "recent.txt"), folders(root, settings))
        assertEquals(6, files(root).size)
    }

    @Test fun the_shared_gpgx_folder_splits_by_console() {
        val root = tmp.newFolder("sd")
        file(root, "$shared/GPGX-genesis_plus_gx/Sonic.state.auto", "md")
        file(root, "$shared/GPGX-genesis_plus_gx/Alex Kidd.state.auto", "sms")
        file(root, "$shared/GPGX-genesis_plus_gx/Columns.gg.st0", "gg")
        file(root, "$shared/GPGX-genesis_plus_gx/Lost Game.state.auto", "unknown")
        file(root, "$shared/.minui/GPGX/Alex Kidd.sms.9.bmp", "sms picture")
        file(root, "$shared/.minui/GPGX/Sonic CD.chd.txt", "9")
        file(root, "$settings/GPGX-genesis_plus_gx/minarch.cfg", "genesis settings")

        run(root, mapOf("MD" to setOf("Sonic.md"), "SMS" to setOf("Alex Kidd.sms"), "SEGACD" to setOf("Sonic CD.chd")))

        assertEquals(
            setOf(
                "$shared/MD-genesis_plus_gx/Sonic.state.auto", "$shared/MD-genesis_plus_gx/Lost Game.state.auto",
                "$shared/SMS-genesis_plus_gx/Alex Kidd.state.auto", "$shared/SMS-genesis_plus_gx/Alex Kidd.sms.9.bmp",
                "$shared/GG-genesis_plus_gx/Columns.gg.st0",
                "$shared/SEGACD-genesis_plus_gx/Sonic CD.chd.txt",
                "$settings/MD-genesis_plus_gx/minarch.cfg",
            ),
            files(root),
        )
    }

    // No library to ask (the home's card was out at the last scan, a reinstall): a state named without the ROM's
    // extension still lands beside the marker that names its game.
    @Test fun without_the_library_a_shared_state_follows_its_marker() {
        val root = tmp.newFolder("sd")
        file(root, "$shared/GPGX-genesis_plus_gx/Alex Kidd.state.auto", "sms")
        file(root, "$shared/GPGX-genesis_plus_gx/Sonic.state.auto", "md")
        file(root, "$shared/.minui/GPGX/Alex Kidd.sms.txt", "9")
        file(root, "$shared/.minui/GPGX/Alex Kidd.sms.9.bmp", "sms picture")

        run(root)

        assertEquals(
            setOf(
                "$shared/SMS-genesis_plus_gx/Alex Kidd.state.auto", "$shared/SMS-genesis_plus_gx/Alex Kidd.sms.txt",
                "$shared/SMS-genesis_plus_gx/Alex Kidd.sms.9.bmp", "$shared/MD-genesis_plus_gx/Sonic.state.auto",
            ),
            files(root),
        )
    }

    // A listing that fails is not an empty folder: `.minui` stays with what did not move, and the next run finishes.
    @Test fun a_folder_that_will_not_list_keeps_minui_for_the_next_run() {
        val root = tmp.newFolder("sd")
        file(root, "$shared/.minui/GB/Tetris.gb.txt", "9")
        file(root, "$shared/.minui/recent.txt", "recents")
        val locked = File(root, "$shared/.minui/GB")
        org.junit.Assume.assumeTrue(locked.setReadable(false) && locked.listFiles() == null)
        try {
            run(root)
            assertTrue(File(root, "$shared/.minui/GB").isDirectory)
            assertTrue(File(root, "$settings/recent.txt").isFile)
        } finally {
            locked.setReadable(true)
        }
        assertTrue(LayoutMove.due(root))
        run(root)
        assertEquals(setOf("$shared/GB-gambatte/Tetris.gb.txt", "$settings/recent.txt"), files(root))
        assertFalse(File(root, "$shared/.minui").exists())
    }

    @Test fun the_library_is_read_only_for_a_shared_folder() {
        val root = tmp.newFolder("sd")
        file(root, "$shared/MGBA-mgba/Pac-Man.state.auto", "state")
        file(root, "$shared/.minui/GBA/Wars.gba.txt", "9")
        LayoutMove.run(root) { error("no shared folder here") }
        assertTrue(File(root, "$shared/GBA-mgba/Pac-Man.state.auto").isFile)
    }

    @Test fun minui_files_with_no_place_now_go_with_the_folder() {
        val root = tmp.newFolder("sd")
        file(root, "$shared/.minui/PORTS/Celeste.sh.txt", "1")
        file(root, "$shared/.minui/placeholders/x.png", "p")
        file(root, "$shared/.minui/game_switcher.txt", "g")
        file(root, "$shared/.minui/GB/Tetris.gb.0.bmp", "picture")
        file(root, "$shared/PORTS-portmaster/keep.txt", "k")

        assertEquals(1, run(root))

        assertEquals(setOf("$shared/GB-gambatte/Tetris.gb.0.bmp", "$shared/PORTS-portmaster/keep.txt"), files(root))
        assertFalse(File(root, "$shared/.minui").exists())
    }

    @Test fun a_folder_inside_an_old_folder_merges_into_the_new_one() {
        val root = tmp.newFolder("sd")
        file(root, "$shared/PSX-swanstation/cards/Crash.mcd", "old folder's", t0)
        file(root, "$shared/PSX-swanstation/cards/Spyro.mcd", "spyro")
        file(root, "$shared/PS-swanstation/cards/Crash.mcd", "new folder's", t0 - 60_000)
        file(root, "$shared/PS-swanstation/cards/Tekken.mcd", "tekken")

        run(root)

        assertEquals(setOf("PS-swanstation"), folders(root, shared))
        assertEquals(setOf("Crash.mcd", "Spyro.mcd", "Tekken.mcd"), folders(root, "$shared/PS-swanstation/cards"))
        assertEquals("old folder's", File(root, "$shared/PS-swanstation/cards/Crash.mcd").readText())
    }
}
