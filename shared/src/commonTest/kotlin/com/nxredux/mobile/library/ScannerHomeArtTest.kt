package com.nxredux.mobile.library

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import com.nxredux.mobile.storage.MemorySidecarStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** An extra folder's games read their art from the home console folder's `.media`, as the home's own games do. */
class ScannerHomeArtTest {
    private val home = ContentRef("Home")
    private val x1 = ExtraFolder("x1", ContentRef("sd/Ext"))
    private val x2 = ExtraFolder("x2", ContentRef("sd/Two"))
    private val md = "Home/Roms/Sega Genesis (MD)"
    private val mirror = "Home/Roms/.sources/x1/Sega/Deep/.media"

    private fun scanner(src: FakeRomsSource, picked: Map<String, Set<ArtSlot>> = emptyMap()) =
        LibraryScanner(src, Sidecars(src, MemorySidecarStore()) { home }, picks = { picked })

    private suspend fun scan(src: FakeRomsSource, extras: List<ExtraFolder> = listOf(x1), picked: Map<String, Set<ArtSlot>> = emptyMap()): Pair<LibraryScanner, LibraryIndex> {
        val s = scanner(src, picked)
        return s to s.scan(home, extras, emptyMap())
    }

    private fun LibraryIndex.game(source: String, file: String) = toSystems().flatMap { it.games }.single { it.sourceId == source && it.fileName == file }

    @Test fun anExtraGameInASubfolderReadsTheHomeConsoleMedia() = runTest {
        val src = FakeRomsSource(
            mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("Sega Genesis (MD)"),
                md to listOf(".media"), "$md/.media" to listOf("boxart", "screenshot"),
                "$md/.media/boxart" to listOf("Sonic.png"), "$md/.media/screenshot" to listOf("Sonic.jpg"),
                "sd/Ext" to listOf("Sega"), "sd/Ext/Sega" to listOf("Deep"), "sd/Ext/Sega/Deep" to listOf("Sonic.md"),
                "sd/Two" to listOf("Sonic.md"),
            ),
        )
        val (scanner, index) = scan(src, listOf(x1, x2))
        for (id in listOf("x1", "x2")) {
            val g = index.game(id, "Sonic.md")
            assertEquals(ContentRef("$md/.media/boxart/Sonic.png"), g.boxartRef, id)
            assertEquals(ContentRef("$md/.media/screenshot/Sonic.jpg"), g.screenshotRef, id)
        }
        val art = scanner.readArt(index)
        assertEquals("$md/.media/boxart/Sonic.png", art.getValue(Triple("x1", "Sega/Deep", "Sonic.md")).boxart)
        assertEquals("$md/.media/boxart/Sonic.png", art.getValue(Triple("x2", "", "Sonic.md")).boxart)
    }

    @Test fun homeMediaWinsOverTheMirrorWhichStillFillsWhatItLacks() = runTest {
        val src = FakeRomsSource(
            mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf(".sources", "Sega Genesis (MD)"),
                md to listOf(".media"), "$md/.media" to listOf("boxart"), "$md/.media/boxart" to listOf("Sonic.png"),
                "Home/Roms/.sources" to listOf("x1"), "Home/Roms/.sources/x1" to listOf("Sega"),
                "Home/Roms/.sources/x1/Sega" to listOf("Deep"), "Home/Roms/.sources/x1/Sega/Deep" to listOf(".media"),
                mirror to listOf("boxart", "wheel"), "$mirror/boxart" to listOf("Sonic.png"), "$mirror/wheel" to listOf("Sonic.png"),
                "sd/Ext" to listOf("Sega"), "sd/Ext/Sega" to listOf("Deep"), "sd/Ext/Sega/Deep" to listOf("Sonic.md"),
            ),
        )
        val (scanner, index) = scan(src)
        val g = index.game("x1", "Sonic.md")
        assertEquals(ContentRef("$md/.media/boxart/Sonic.png"), g.boxartRef)
        assertEquals(ContentRef("$mirror/wheel/Sonic.png"), g.wheelRef)   // not moved yet: still shown
        val art = scanner.readArt(index).getValue(Triple("x1", "Sega/Deep", "Sonic.md"))
        assertEquals("$md/.media/boxart/Sonic.png", art.boxart)
        assertEquals("$mirror/wheel/Sonic.png", art.wheel)
    }

    @Test fun aPickInTheHomeMediaWinsOverTheExtrasOwnFile() = runTest {
        val own = "sd/Ext/Sega/Deep/.media"
        val src = FakeRomsSource(
            mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("Sega Genesis (MD)"),
                md to listOf(".media"), "$md/.media" to listOf("screenshot"), "$md/.media/screenshot" to listOf("Sonic.png", "Ecco.png"),
                "sd/Ext" to listOf("Sega"), "sd/Ext/Sega" to listOf("Deep"), "sd/Ext/Sega/Deep" to listOf("Sonic.md", "Ecco.md", ".media"),
                own to listOf("screenshot"), "$own/screenshot" to listOf("Sonic.png", "Ecco.png"),
            ),
        )
        val picked = mapOf(GamePath.of(GameRef("x1", "Sega/Deep", "Sonic.md")) to setOf(ArtSlot.SCREENSHOT))
        val (scanner, index) = scan(src, picked = picked)
        assertEquals(ContentRef("$md/.media/screenshot/Sonic.png"), index.game("x1", "Sonic.md").screenshotRef)
        assertEquals(ContentRef("$own/screenshot/Ecco.png"), index.game("x1", "Ecco.md").screenshotRef)   // not picked: the folder's own
        val art = scanner.readArt(index)
        assertEquals("$md/.media/screenshot/Sonic.png", art.getValue(Triple("x1", "Sega/Deep", "Sonic.md")).screenshot)
        assertEquals("$own/screenshot/Ecco.png", art.getValue(Triple("x1", "Sega/Deep", "Ecco.md")).screenshot)
    }

    @Test fun theConsolesOwnHomeFolderIsUsedWhateverItIsCalled() = runTest {
        val gen = "Home/Roms/Genesis (MD)"
        val src = FakeRomsSource(
            mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("Genesis (MD)"),
                gen to listOf(".media"), "$gen/.media" to listOf("boxart"), "$gen/.media/boxart" to listOf("Sonic.png"),
                "sd/Two" to listOf("Sonic.md"),
            ),
        )
        val (_, index) = scan(src, listOf(x2))
        assertEquals(ContentRef("$gen/.media/boxart/Sonic.png"), index.game("x2", "Sonic.md").boxartRef)
        assertEquals("Genesis (MD)", index.systems.single { it.tag == "MD" }.folderName)
    }

    @Test fun aHomeConsoleFolderHoldingOnlyMediaIsNoConsole() = runTest {
        val src = FakeRomsSource(
            mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("Sega Genesis (MD)", "Game Boy (GB)"),
                md to listOf(".media"), "$md/.media" to listOf("boxart"), "$md/.media/boxart" to listOf("Sonic.png"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
            ),
        )
        val (_, index) = scan(src, emptyList())
        assertEquals(listOf("GB"), index.playableSystems().map { it.tag })
        // Once an extra holds its game, the console lists that game with the shared art.
        val withExtra = FakeRomsSource(
            mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("Sega Genesis (MD)"),
                md to listOf(".media"), "$md/.media" to listOf("boxart"), "$md/.media/boxart" to listOf("Sonic.png"),
                "sd/Two" to listOf("Sonic.md"),
            ),
        )
        val (_, both) = scan(withExtra, listOf(x2))
        assertTrue(both.playableSystems().any { it.tag == "MD" })
        assertEquals(ContentRef("$md/.media/boxart/Sonic.png"), both.game("x2", "Sonic.md").boxartRef)
    }
}
