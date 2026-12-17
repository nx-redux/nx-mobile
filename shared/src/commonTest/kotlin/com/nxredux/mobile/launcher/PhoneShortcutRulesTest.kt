package com.nxredux.mobile.launcher

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.DsMenu
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.ui.Listed
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhoneShortcutRulesTest {
    private fun entry(tag: String, file: String, unassigned: Boolean = false, android: Boolean = false, core: Boolean = true): Listed {
        val s = SystemFolder(tag, tag, if (core) CoreRegistry.forTag(tag) else null, emptyList(), unassigned = unassigned, android = android)
        val g = GameEntry(ContentRef("Home/Roms/X ($tag)/$file"), file, Names.stripExtension(file), folder = ContentRef("Home/Roms/X ($tag)"), sourceId = GamePath.HOME, relativeDir = "Roms/X ($tag)")
        return Listed(s, g)
    }

    @Test fun idRoundTripsOddPaths() {
        for (p in listOf("ROMS/GBA/Pokémon (USA) [b].gba", "a b/c d.zip", "home:Roms/ゲーム/ドラクエ.sfc")) {
            assertEquals(p, PhoneShortcutRules.pathOf(PhoneShortcutRules.idFor(p)))
        }
        assertNull(PhoneShortcutRules.pathOf("other"))
    }

    @Test fun offeredOnlyForLaunchableGames() {
        val rom = entry("GB", "Tetris.gb")
        assertTrue(PhoneShortcutRules.offered(rom, kidsOn = false, canPin = true))
        assertFalse(PhoneShortcutRules.offered(rom, kidsOn = true, canPin = true))
        assertFalse(PhoneShortcutRules.offered(rom, kidsOn = false, canPin = false))
        assertFalse(PhoneShortcutRules.offered(entry("", "thing.chd", unassigned = true, core = false), kidsOn = false, canPin = true))
        assertFalse(PhoneShortcutRules.offered(entry("APPS", "com.example.game", android = true, core = false), kidsOn = false, canPin = true))
        assertFalse(PhoneShortcutRules.offered(entry("GB", "Tetris.gb", core = false).let { it.copy(system = it.system.copy(tag = "NOPE")) }, kidsOn = false, canPin = true))
        val dsRow = rom.copy(game = rom.game.copy(ref = ContentRef(DsMenu.CONTENT), fileName = DsMenu.FILE_NAME))
        assertFalse(PhoneShortcutRules.offered(dsRow, kidsOn = false, canPin = true))
    }

    @Test fun recentsForSkipsGoneAndCaps() {
        val a = entry("GB", "A.gb"); val b = entry("GB", "B.gb"); val c = entry("GB", "C.gb")
        val app = entry("APPS", "com.example.game", android = true, core = false)
        val known = listOf(a, b, c, app).associateBy { it.game.path }
        val recents = listOf(Recent("gone"), Recent(app.game.path), Recent(a.game.path), Recent(a.game.path), Recent(b.game.path), Recent(c.game.path))
        assertEquals(listOf(a, b), PhoneShortcutRules.recentsFor(recents, known::get, max = 2))
    }

    @Test fun missingListsUnresolved() {
        val a = entry("GB", "A.gb")
        val known = mapOf(a.game.path to a)
        assertEquals(listOf("gone"), PhoneShortcutRules.missing(listOf(a.game.path, "gone"), known::get))
    }
}
