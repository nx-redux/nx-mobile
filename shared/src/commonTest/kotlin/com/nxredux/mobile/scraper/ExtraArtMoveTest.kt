package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.ensurePath
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ExtraArtMoveTest {
    private val ss = ArtOrigin(SourceId.SS, "42", "ss/us")
    private val sgdb = ArtOrigin(SourceId.SGDB, "7", "11")
    private val mirror = "Home/Roms/.sources/x1/Genesis/.media"
    private val md = "Home/Roms/Sega Genesis (MD)/.media"
    private val sonic = Scrape.extraGame("Sonic.md", "MD").copy(homeFolder = "Sega Genesis (MD)")

    private class Rig(dirs: Map<String, List<String>>, bytes: Map<String, ByteArray> = emptyMap(), readOnly: Set<String> = emptySet()) {
        val src = FakeRomsSource(dirs, bytes = bytes, readOnly = readOnly)
        val host = FakeHost(emptyList())
        val log = ArtLogStore(host, ArtworkController.LOG_FILE)
        val heroes = MovedHeroes(host)
        val kept = OptimizeKept(host)
        val move = ExtraArtMove(src, log, heroes, kept, host)
        suspend fun run(games: List<LibraryGameRef>, listed: Set<String> = setOf("x1")) = move.run(Scrape.home, games, listed)
        fun marker(): String? = host.files[ExtraArtMove.MARKER_FILE]
    }

    private fun tree(vararg extra: Pair<String, List<String>>) = mapOf(
        "Home" to listOf("Roms"),
        "Home/Roms" to listOf(".sources"),
        "Home/Roms/.sources" to listOf("x1"),
        "Home/Roms/.sources/x1" to listOf("Genesis"),
        "Home/Roms/.sources/x1/Genesis" to listOf("map.txt", ".media"),
    ) + extra

    @Test fun movesEveryKindHomeAndTheLogFollows() = runTest {
        val r = Rig(
            tree(
                mirror to listOf("boxart", "screenshot", "grid", "info", "Sonic.png"),
                "$mirror/boxart" to listOf("Sonic.png"), "$mirror/screenshot" to listOf("Sonic.jpg"),
                "$mirror/grid" to listOf("Sonic.png"), "$mirror/info" to listOf("Sonic.json"),
            ),
            bytes = mapOf("$mirror/boxart/Sonic.png" to byteArrayOf(7)),
        )
        r.log.add(listOf(
            "Roms/.sources/x1/Genesis/.media/boxart/Sonic.png" to ss,
            "Roms/.sources/x1/Genesis/.media/screenshot/Sonic.jpg" to sgdb,
            "Roms/.sources/x1/Genesis/.media/info/Sonic.json" to null,
            "Roms/.sources/x1/Genesis/.media/Sonic.png" to null,
        ))
        assertTrue(r.run(listOf(sonic)))
        assertContentEquals(byteArrayOf(7), r.src.bytesAt("$md/boxart/Sonic.png"))
        assertEquals(listOf("Sonic.jpg"), r.src.childNames("$md/screenshot"))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/boxart2d"))   // an old grid is the 2D box
        assertEquals(listOf("Sonic.json"), r.src.childNames("$md/info"))
        assertTrue("Sonic.png" in r.src.childNames(md)!!)                     // the old untyped mix too
        assertEquals(ss, r.log.origin("Roms/Sega Genesis (MD)/.media/boxart/Sonic.png"))
        assertEquals(sgdb, r.log.origin("Roms/Sega Genesis (MD)/.media/screenshot/Sonic.jpg"))
        assertTrue(r.log.contains("Roms/Sega Genesis (MD)/.media/info/Sonic.json"))
        assertTrue(r.log.contains("Roms/Sega Genesis (MD)/.media/Sonic.png"))
        assertFalse(r.log.contains("Roms/.sources/x1/Genesis/.media/boxart/Sonic.png"))
        assertFalse(r.log.contains("Roms/.sources/x1/Genesis/.media/screenshot/Sonic.jpg"))
        // The emptied mirror `.media` goes; the folder's other sidecars stay.
        assertEquals(listOf("map.txt"), r.src.childNames("Home/Roms/.sources/x1/Genesis"))
        assertEquals("Home|x1\n", r.marker())
    }

    @Test fun theHomesFileWinsAndTheMirrorsCopyGoes() = runTest {
        val r = Rig(
            tree(
                mirror to listOf("boxart", "boxart2d"), "$mirror/boxart" to listOf("Sonic.png"), "$mirror/boxart2d" to listOf("Sonic.png"),
                "Home/Roms" to listOf(".sources", "Sega Genesis (MD)"), "Home/Roms/Sega Genesis (MD)" to listOf("Sonic.md", ".media"),
                md to listOf("boxart", "box2d"), "$md/boxart" to listOf("SONIC.jpg"), "$md/box2d" to listOf("Sonic.jpeg"),
            ),
            bytes = mapOf("$md/boxart/SONIC.jpg" to byteArrayOf(1)),
        )
        r.log.add(listOf("Roms/.sources/x1/Genesis/.media/boxart/Sonic.png" to ss, "Roms/.sources/x1/Genesis/.media/boxart2d/Sonic.png" to ss))
        assertTrue(r.run(listOf(sonic)))
        assertEquals(listOf("SONIC.jpg"), r.src.childNames("$md/boxart"))   // any extension, any case: taken
        assertContentEquals(byteArrayOf(1), r.src.bytesAt("$md/boxart/SONIC.jpg"))
        assertNull(r.src.childNames("$md/boxart2d"))                          // the legacy box2d/ cover is the 2D box too
        assertNull(r.src.childNames(mirror))
        assertFalse(r.log.contains("Roms/.sources/x1/Genesis/.media/boxart/Sonic.png"))
        assertFalse(r.log.contains("Roms/Sega Genesis (MD)/.media/boxart/Sonic.png"))
        assertEquals("Home|x1\n", r.marker())
    }

    @Test fun aDoneExtraIsNeverLookedAtAgain() = runTest {
        val r = Rig(tree(mirror to listOf("boxart"), "$mirror/boxart" to listOf("Sonic.png")))
        assertTrue(r.run(listOf(sonic)))
        r.src.listings = 0
        assertFalse(r.run(listOf(sonic)))
        assertEquals(0, r.src.listings)
        assertEquals("Home|x1\n", r.marker())
        // Run again without the marker (a lost file): nothing left to move, nothing changes.
        r.host.files.remove(ExtraArtMove.MARKER_FILE)
        assertFalse(r.run(listOf(sonic)))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/boxart"))
    }

    @Test fun aFailureLeavesTheFileForTheNextStart() = runTest {
        val dirs = tree(
            mirror to listOf("boxart"), "$mirror/boxart" to listOf("Sonic.png"),
            "Home/Roms" to listOf(".sources", "Sega Genesis (MD)"), "Home/Roms/Sega Genesis (MD)" to emptyList(),
        )
        val r = Rig(dirs, readOnly = setOf("Home/Roms/Sega Genesis (MD)"))
        r.log.add(listOf("Roms/.sources/x1/Genesis/.media/boxart/Sonic.png" to ss))
        assertFalse(r.run(listOf(sonic)))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$mirror/boxart"))
        assertEquals(ss, r.log.origin("Roms/.sources/x1/Genesis/.media/boxart/Sonic.png"))
        assertNull(r.marker())
        // Writable again: the next start moves it.
        val again = ExtraArtMove(FakeRomsSource(dirs), r.log, r.heroes, r.kept, r.host)
        assertTrue(again.run(Scrape.home, listOf(sonic), setOf("x1")))
        assertEquals("Home|x1\n", r.marker())
        assertEquals(ss, r.log.origin("Roms/Sega Genesis (MD)/.media/boxart/Sonic.png"))
    }

    @Test fun aProviderWithoutAMoveCopiesThenDeletes() = runTest {
        val r = Rig(tree(mirror to listOf("boxart"), "$mirror/boxart" to listOf("Sonic.png")))
        r.src.moveRefused = true
        assertTrue(r.run(listOf(sonic)))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/boxart"))
        assertNull(r.src.childNames(mirror))
        assertEquals("Home|x1\n", r.marker())
    }

    @Test fun heroesAndKeptImagesFollowTheirFiles() = runTest {
        val r = Rig(tree(mirror to listOf("screenshot", "square"), "$mirror/screenshot" to listOf("Sonic.jpg"), "$mirror/square" to listOf("Sonic.png")))
        r.host.files[MovedHeroes.FILE] = "Roms/.sources/x1/Genesis/.media/screenshot/Sonic.jpg\nRoms/GB/.media/screenshot/T.jpg\n"
        r.host.files[OptimizeKept.FILE] = "Roms/.sources/x1/Genesis/.media/square/Sonic.png\t1\t\n"
        assertTrue(r.run(listOf(sonic)))
        assertEquals(setOf("Roms/Sega Genesis (MD)/.media/screenshot/Sonic.jpg", "Roms/GB/.media/screenshot/T.jpg"), r.heroes.all())
        assertEquals("Roms/Sega Genesis (MD)/.media/square/Sonic.png\t1\t\n", r.host.files[OptimizeKept.FILE])
    }

    @Test fun nothingButTheLibrarysGamesArtIsTouched() = runTest {
        val own = "sd/Ext/Genesis/.media"
        val other = "Home/Roms/.sources/x2/Genesis/.media"
        val r = Rig(
            tree(
                mirror to listOf("boxart", "bg.png"), "$mirror/boxart" to listOf("Sonic.png", "Gone.png"),
                "Home/Roms/.sources" to listOf("x1", "x2"), "Home/Roms/.sources/x2" to listOf("Genesis"),
                "Home/Roms/.sources/x2/Genesis" to listOf(".media"), other to listOf("boxart"), "$other/boxart" to listOf("Ecco.png"),
                "sd/Ext" to listOf("Genesis"), "sd/Ext/Genesis" to listOf("Sonic.md", ".media"), own to listOf("boxart"), "$own/boxart" to listOf("Sonic.png"),
            ),
        )
        val ecco = Scrape.extraGame("Ecco.md", "MD", id = "x2").copy(homeFolder = "Sega Genesis (MD)")
        assertTrue(r.run(listOf(sonic, ecco), listed = setOf("x1")))   // x2 is offline: not moved, not marked
        assertEquals(listOf("Gone.png"), r.src.childNames("$mirror/boxart"))   // no such game in the library
        assertEquals(listOf("boxart", "bg.png"), r.src.childNames(mirror))
        assertEquals(listOf("Ecco.png"), r.src.childNames("$other/boxart"))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$own/boxart"))   // an extra folder is only read
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/boxart"))
        assertEquals("Home|x1\n", r.marker())
    }

    @Test fun copiesOfAGameInTwoExtrasMeetInOneFile() = runTest {
        val two = "Home/Roms/.sources/x2/Deep/Sega/.media"
        val r = Rig(
            tree(
                mirror to listOf("boxart"), "$mirror/boxart" to listOf("Sonic.png"),
                "Home/Roms/.sources" to listOf("x1", "x2"), "Home/Roms/.sources/x2" to listOf("Deep"), "Home/Roms/.sources/x2/Deep" to listOf("Sega"),
                "Home/Roms/.sources/x2/Deep/Sega" to listOf(".media"), two to listOf("boxart", "wheel"),
                "$two/boxart" to listOf("Sonic.jpg"), "$two/wheel" to listOf("Sonic.png"),
            ),
        )
        val copy = Scrape.extraGame("Sonic.md", "MD", id = "x2", dir = "Deep/Sega").copy(homeFolder = "Sega Genesis (MD)")
        assertTrue(r.run(listOf(sonic, copy), listed = setOf("x1", "x2")))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/boxart"))   // the first moved wins
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/wheel"))
        assertNull(r.src.childNames(mirror))
        assertNull(r.src.childNames(two))
        assertEquals("Home|x1\nHome|x2\n", r.marker())
    }

    @Test fun aNameTwoConsolesShareInOneFolderGoesToBoth() = runTest {
        val r = Rig(tree(mirror to listOf("boxart"), "$mirror/boxart" to listOf("Tetris.png")))
        r.log.add(listOf("Roms/.sources/x1/Genesis/.media/boxart/Tetris.png" to ss))
        val gb = Scrape.extraGame("Tetris.gb", "GB").copy(homeFolder = "Game Boy (GB)")
        val gba = Scrape.extraGame("Tetris.gba", "GBA").copy(homeFolder = "Game Boy Advance (GBA)")
        assertTrue(r.run(listOf(gb, gba)))
        assertEquals(listOf("Tetris.png"), r.src.childNames("Home/Roms/Game Boy (GB)/.media/boxart"))
        assertEquals(listOf("Tetris.png"), r.src.childNames("Home/Roms/Game Boy Advance (GBA)/.media/boxart"))
        assertNull(r.src.childNames(mirror))
        assertEquals(ss, r.log.origin("Roms/Game Boy (GB)/.media/boxart/Tetris.png"))
        assertEquals(ss, r.log.origin("Roms/Game Boy Advance (GBA)/.media/boxart/Tetris.png"))
        assertFalse(r.log.contains("Roms/.sources/x1/Genesis/.media/boxart/Tetris.png"))
    }

    @Test fun aDiscFoldersArtIsNamedByTheFolder() = runTest {
        val ps = "Home/Roms/.sources/x1/PS/.media"
        val r = Rig(
            tree(
                "Home/Roms/.sources/x1" to listOf("PS"), "Home/Roms/.sources/x1/PS" to listOf(".media"),
                ps to listOf("boxart"), "$ps/boxart" to listOf("Final Fantasy VII.png"),
            ),
        )
        val ff7 = Scrape.extraGame("FF7.m3u", "PS", dir = "PS/Final Fantasy VII").copy(folderGame = true, homeFolder = "Sony PlayStation (PS)")
        assertTrue(r.run(listOf(ff7)))
        assertEquals(listOf("Final Fantasy VII.png"), r.src.childNames("Home/Roms/Sony PlayStation (PS)/.media/boxart"))
    }

    @Test fun noMirrorsMarksTheExtrasWithGamesDone() = runTest {
        val r = Rig(mapOf("Home" to listOf("Roms"), "Home/Roms" to emptyList()))
        assertFalse(r.run(listOf(sonic), listed = setOf("x1", "x2")))
        // x2 has no game in the index (yet): looked at again on the next start.
        assertEquals("Home|x1\n", r.marker())
    }

    @Test fun theCoverShownMovesAndTheOneItHidesStays() = runTest {
        for (order in listOf(listOf("box2d", "boxart2d"), listOf("boxart2d", "box2d"))) {
            val r = Rig(tree(mirror to order, "$mirror/box2d" to listOf("Sonic.png"), "$mirror/boxart2d" to listOf("Sonic.webp")))
            r.log.add(listOf("Roms/.sources/x1/Genesis/.media/boxart2d/Sonic.webp" to ss))
            assertTrue(r.run(listOf(sonic)), "$order")
            assertEquals(listOf("Sonic.webp"), r.src.childNames("$md/boxart2d"), "$order")
            assertNull(r.src.childNames("$md/box2d"), "$order")
            assertEquals(listOf("Sonic.png"), r.src.childNames("$mirror/box2d"), "$order")
            assertEquals(ss, r.log.origin("Roms/Sega Genesis (MD)/.media/boxart2d/Sonic.webp"))
            assertEquals("Home|x1\n", r.marker(), "$order")
        }
    }

    @Test fun aLegacyBox2dCoverAloneMovesIntoTheHomesBox2d() = runTest {
        val r = Rig(tree(mirror to listOf("box2d"), "$mirror/box2d" to listOf("Sonic.png")))
        assertTrue(r.run(listOf(sonic)))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/box2d"))
        assertNull(r.src.childNames(mirror))
    }

    @Test fun aPngIsShownOverAJpgSoThePngMoves() = runTest {
        for (order in listOf(listOf("Sonic.jpg", "Sonic.png"), listOf("Sonic.png", "Sonic.jpg"))) {
            val r = Rig(tree(mirror to listOf("screenshot"), "$mirror/screenshot" to order))
            r.log.add(listOf("Roms/.sources/x1/Genesis/.media/screenshot/Sonic.jpg" to sgdb))
            assertTrue(r.run(listOf(sonic)), "$order")
            assertEquals(listOf("Sonic.png"), r.src.childNames("$md/screenshot"), "$order")
            assertEquals(listOf("Sonic.jpg"), r.src.childNames("$mirror/screenshot"), "$order")
            assertTrue(r.log.contains("Roms/.sources/x1/Genesis/.media/screenshot/Sonic.jpg"))
            assertEquals("Home|x1\n", r.marker(), "$order")
        }
    }

    @Test fun aGridBesideA2dBoxStaysAndAGridAloneIsThe2dBox() = runTest {
        for (order in listOf(listOf("grid", "boxart2d"), listOf("boxart2d", "grid"))) {
            val r = Rig(tree(mirror to order, "$mirror/grid" to listOf("Sonic.png"), "$mirror/boxart2d" to listOf("Sonic.jpg")))
            assertTrue(r.run(listOf(sonic)), "$order")
            assertEquals(listOf("Sonic.jpg"), r.src.childNames("$md/boxart2d"), "$order")
            assertEquals(listOf("Sonic.png"), r.src.childNames("$mirror/grid"), "$order")
            assertEquals("Home|x1\n", r.marker(), "$order")
        }
        val r = Rig(tree(mirror to listOf("grid"), "$mirror/grid" to listOf("Sonic.png")))
        assertTrue(r.run(listOf(sonic)))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/boxart2d"))
    }

    @Test fun aGameWithNoHomeFolderKeepsItsMirrorArtAndItsExtraUnmarked() = runTest {
        val r = Rig(tree(mirror to listOf("boxart"), "$mirror/boxart" to listOf("Sonic.png", "Odd.png")))
        val odd = Scrape.extraGame("Odd.bin", "")
        assertTrue(r.run(listOf(sonic, odd)))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/boxart"))
        assertEquals(listOf("Odd.png"), r.src.childNames("$mirror/boxart"))
        assertNull(r.marker())
    }

    @Test fun aHeroFollowsEveryCopy() = runTest {
        val r = Rig(tree(mirror to listOf("screenshot"), "$mirror/screenshot" to listOf("Tetris.jpg")))
        r.host.files[MovedHeroes.FILE] = "Roms/.sources/x1/Genesis/.media/screenshot/Tetris.jpg\n"
        val gb = Scrape.extraGame("Tetris.gb", "GB").copy(homeFolder = "Game Boy (GB)")
        val gba = Scrape.extraGame("Tetris.gba", "GBA").copy(homeFolder = "Game Boy Advance (GBA)")
        assertTrue(r.run(listOf(gb, gba)))
        assertEquals(
            setOf("Roms/Game Boy (GB)/.media/screenshot/Tetris.jpg", "Roms/Game Boy Advance (GBA)/.media/screenshot/Tetris.jpg"),
            r.heroes.all(),
        )
    }

    @Test fun aMovedHeroIsKeptWhenTheMoveIsCutShortAfterIt() = runTest {
        val r = Rig(tree(mirror to listOf("screenshot", "boxart"), "$mirror/screenshot" to listOf("Sonic.jpg"), "$mirror/boxart" to listOf("Sonic.png")))
        r.host.files[MovedHeroes.FILE] = "Roms/.sources/x1/Genesis/.media/screenshot/Sonic.jpg\n"
        var moves = 0
        r.src.onMove = { if (++moves == 2) throw kotlinx.coroutines.CancellationException("killed") }
        assertFailsWith<kotlinx.coroutines.CancellationException> { r.run(listOf(sonic)) }
        assertEquals(listOf("Sonic.jpg"), r.src.childNames("$md/screenshot"))
        assertEquals(setOf("Roms/Sega Genesis (MD)/.media/screenshot/Sonic.jpg"), MovedHeroes(r.host).all())
    }

    @Test fun aCopyThatLandsStaysLoggedWhenTheMirrorsFileWontGo() = runTest {
        val dirs = tree(mirror to listOf("boxart"), "$mirror/boxart" to listOf("Sonic.png"))
        val r = Rig(dirs, readOnly = setOf(mirror))
        r.src.moveRefused = true
        r.log.add(listOf("Roms/.sources/x1/Genesis/.media/boxart/Sonic.png" to ss))
        assertTrue(r.run(listOf(sonic)))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/boxart"))
        assertEquals(ss, r.log.origin("Roms/Sega Genesis (MD)/.media/boxart/Sonic.png"))
        assertNull(r.marker())
        // Next start: the home has it, so the mirror's copy goes.
        val again = ExtraArtMove(FakeRomsSource(dirs + ("Home/Roms" to listOf(".sources", "Sega Genesis (MD)")) +
            ("Home/Roms/Sega Genesis (MD)" to listOf(".media")) + (md to listOf("boxart")) + ("$md/boxart" to listOf("Sonic.png"))), r.log, r.heroes, r.kept, r.host)
        assertTrue(again.run(Scrape.home, listOf(sonic), setOf("x1")))
        assertFalse(r.log.contains("Roms/.sources/x1/Genesis/.media/boxart/Sonic.png"))
        assertEquals(ss, r.log.origin("Roms/Sega Genesis (MD)/.media/boxart/Sonic.png"))
        assertEquals("Home|x1\n", r.marker())
    }

    @Test fun eachFileMovesUnderTheLocksAndAFetchStartingStopsTheRun() = runTest {
        val r = Rig(tree(mirror to listOf("screenshot", "boxart"), "$mirror/screenshot" to listOf("Sonic.png"), "$mirror/boxart" to listOf("Sonic.png")))
        var held = 0
        val move = ExtraArtMove(r.src, r.log, r.heroes, r.kept, r.host, locked = { block -> if (++held == 2) false else { block(); true } })
        assertTrue(move.run(Scrape.home, listOf(sonic), setOf("x1")))
        assertEquals(2, held)
        assertEquals(listOf("Sonic.png"), r.src.childNames("$md/screenshot"))
        assertEquals(listOf("Sonic.png"), r.src.childNames("$mirror/boxart"))
        assertNull(r.marker())
    }

    @Test fun aHomeWrittenBetweenFilesIsReadAgain() = runTest {
        val r = Rig(tree(mirror to listOf("boxart"), "$mirror/boxart" to listOf("Ecco.png", "Sonic.png")))
        val ecco = Scrape.extraGame("Ecco.md", "MD").copy(homeFolder = "Sega Genesis (MD)")
        var epoch = 0L
        var held = 0
        val move = ExtraArtMove(r.src, r.log, r.heroes, r.kept, r.host, locked = { block ->
            // A pick lands Sonic's box at home between the two files.
            if (++held == 2) { r.src.writeBytes(r.src.ensurePath(Scrape.home, listOf("Roms", "Sega Genesis (MD)", ".media", "boxart"))!!, "Sonic.webp", byteArrayOf(5)); epoch++ }
            block(); true
        }, homeEpoch = { epoch })
        assertTrue(move.run(Scrape.home, listOf(ecco, sonic), setOf("x1")))
        assertEquals(listOf("Ecco.png", "Sonic.webp"), r.src.childNames("$md/boxart"))
        assertNull(r.src.childNames(mirror))
    }

    @Test fun anotherHomeFoldersMirrorsAreLookedAtToo() = runTest {
        val r = Rig(tree(mirror to listOf("boxart"), "$mirror/boxart" to listOf("Sonic.png")) +
            mapOf("Other" to listOf("Roms"), "Other/Roms" to listOf(".sources"), "Other/Roms/.sources" to listOf("x1"),
                "Other/Roms/.sources/x1" to listOf("Genesis"), "Other/Roms/.sources/x1/Genesis" to listOf(".media"),
                "Other/Roms/.sources/x1/Genesis/.media" to listOf("boxart"), "Other/Roms/.sources/x1/Genesis/.media/boxart" to listOf("Sonic.png")))
        assertTrue(r.run(listOf(sonic)))
        assertTrue(r.move.run(com.nxredux.mobile.runner.ContentRef("Other"), listOf(sonic), setOf("x1")))
        assertEquals(listOf("Sonic.png"), r.src.childNames("Other/Roms/Sega Genesis (MD)/.media/boxart"))
    }
}
