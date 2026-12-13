package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.Scrape.OK_PNG
import com.nxredux.mobile.storage.MemoryPrivateFiles
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameMatchTest {
    private class Rig(scope: TestScope, val fs: FakeRomsSource = Scrape.homeTree(), source: RomsSource = fs) {
        val http = FakeHttp().apply { clock = { scope.testScheduler.currentTime } }
        val written = mutableListOf<String>()
        val engine = ssEngine(
            http, FakeFitter(), FakeHasher(), source, Scrape.home, { ScraperAuth("DEV", "DEVPW") },
            { scope.testScheduler.currentTime }, { delay(it) }, onArt = { _, _ -> }, onWritten = { w -> written += w.map { it.first } },
            infoFiles = MemoryPrivateFiles(),
        )
        val store get() = engine.info!!

        suspend fun run(vararg games: LibraryGameRef) =
            engine.run(ScrapeState(items = games.map { Scrape.item(it) }), { p -> games.firstOrNull { it.gamePath == p } }) {}
    }

    private val tetris = Scrape.homeGame("Tetris.gb")
    private val facts = StoredGameInfo("Blocks fall.", "Puzzle", "1989", "Nintendo", "en", "85118", 1_000L)

    @Test fun old_info_file_reads_with_no_match() = runTest {
        val rig = Rig(this)
        rig.fs.writeText(
            rig.fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "info"))!!, "Tetris.json",
            """{"synopsis":"Blocks fall.","genre":"Puzzle","year":"1989","publisher":"Nintendo","lang":"en","ssId":"85118","fetchedAt":1000}""",
        )
        val stored = assertNotNull(rig.store.read(tetris))
        assertEquals(GameMatch(ssId = "85118"), stored.match)
        assertTrue(stored.hasFacts)
        assertEquals(GameMatch(ssId = "85118"), rig.store.match(tetris))
    }

    @Test fun ids_written_keep_the_facts() = runTest {
        val rig = Rig(this)
        assertTrue(rig.store.put(tetris, facts))
        assertTrue(rig.store.updateMatch(tetris) { it.found(SourceId.SGDB, "35622") })
        val again = assertNotNull(Rig(this, rig.fs).store.read(tetris))
        assertEquals("Blocks fall.", again.synopsis)
        assertEquals(1_000L, again.fetchedAt)
        assertEquals("35622", again.sgdbId)
        assertEquals("85118", again.ssId)
    }

    @Test fun facts_written_keep_ids_and_picks() = runTest {
        val rig = Rig(this)
        assertTrue(rig.store.updateMatch(tetris) { it.picked(SourceId.SGDB, "1") })
        rig.http.on("romnom=Tetris.gb", Scrape.json(
            """{"response":{"jeu":{"id":"9","synopsis":[{"langue":"en","text":"Blocks fall."}],"medias":[{"type":"ss","region":"us","url":"https://m/s.png"}]}}}""",
        ))
        rig.http.on("https://m/", OK_PNG)
        rig.run(tetris)
        val stored = assertNotNull(rig.store.read(tetris))
        assertEquals("Blocks fall.", stored.synopsis)
        assertEquals(GameMatch(ssId = "9", sgdbId = "1", sgdbPicked = true), stored.match)
    }

    @Test fun found_never_replaces_a_picked_id() {
        assertEquals("1", GameMatch(sgdbId = "1", sgdbPicked = true).found(SourceId.SGDB, "2").sgdbId)
        assertEquals("1", GameMatch(ssId = "1", ssPicked = true).found(SourceId.SS, "2").ssId)
        assertEquals("2", GameMatch(sgdbId = "1").found(SourceId.SGDB, "2").sgdbId)
        assertEquals(GameMatch(ssId = "3", ssPicked = true), GameMatch(ssId = "1").picked(SourceId.SS, "3"))
        assertEquals(GameMatch(), GameMatch().found(SourceId.LIBRETRO, "x"))
    }

    @Test fun ids_only_file_has_no_facts() = runTest {
        val rig = Rig(this)
        assertTrue(rig.store.updateMatch(tetris) { it.found(SourceId.SS, "85118") })
        val stored = assertNotNull(rig.store.read(tetris))
        assertFalse(stored.hasFacts)
        assertEquals(GameMatch(ssId = "85118"), stored.match)
        assertNotNull(rig.fs.readText(ContentRef("Home/Roms/GB/.media/info/Tetris.json")))
    }

    @Test fun an_unchanged_match_is_not_written() = runTest {
        val rig = Rig(this)
        assertTrue(rig.store.updateMatch(tetris) { it.found(SourceId.SS, "85118") })
        rig.written.clear()
        assertTrue(rig.store.updateMatch(tetris) { it.found(SourceId.SS, "85118") })
        assertTrue(rig.written.isEmpty())
    }

    @Test fun a_file_that_cannot_be_read_is_never_saved_over() = runTest {
        val writes = mutableListOf<String>()
        val failing = object : GameInfoFiles {
            override fun path(ref: LibraryGameRef) = "info/${ref.gamePath}"
            override suspend fun read(ref: LibraryGameRef): String? = error("I/O error")
            override suspend fun write(ref: LibraryGameRef, text: String): Boolean { writes += text; return true }
        }
        val store = GameInfoStore(failing, MemoryPrivateFiles(), EmptyCoroutineContext)
        assertFalse(store.updateMatch(tetris) { it.picked(SourceId.SGDB, "1") })
        assertFalse(store.writeFacts(tetris, SsGameInfo("Blocks fall.", null, null, null, "en"), "9", 1_000L))
        assertTrue(writes.isEmpty())
        assertNull(store.read(tetris))   // readers see no info
    }

    @Test fun an_unreadable_info_file_in_the_library_keeps_its_facts_and_picks() = runTest {
        val fs = Scrape.homeTree()
        val text = """{"synopsis":"Blocks fall.","ssId":"85118","fetchedAt":1000,"sgdbId":"1","sgdbPicked":true}"""
        fs.writeText(fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "info"))!!, "Tetris.json", text)
        val unreadable = object : RomsSource by fs {
            override suspend fun readText(file: ContentRef): String? = if (file.value.endsWith(".json")) null else fs.readText(file)
        }
        val rig = Rig(this, fs, unreadable)
        assertFalse(rig.store.updateMatch(tetris) { it.found(SourceId.SGDB, "2") })
        assertTrue(rig.written.isEmpty())
        assertEquals(text, fs.readText(ContentRef("Home/Roms/GB/.media/info/Tetris.json")))
        // Readable again (a failed read is not cached as absent): the saved match is there.
        assertEquals(GameMatch(ssId = "85118", sgdbId = "1", sgdbPicked = true), Rig(this, fs).store.match(tetris))
    }

    @Test fun extra_folder_match_goes_to_the_mirror() = runTest {
        val rig = Rig(this)
        val extra = Scrape.extraGame("Sonic.md", tag = "MD")
        assertTrue(rig.store.updateMatch(extra) { it.found(SourceId.SGDB, "5") })
        assertTrue(rig.written.single().startsWith("Roms/.sources/x1/"), "${rig.written}")
        assertEquals("5", rig.store.match(extra).sgdbId)
    }

    @Test fun a_picked_game_keeps_its_console_until_an_automatic_match_or_another_pick() {
        val picked = GameMatch().picked(SourceId.SS, "7", 60)
        assertEquals(60, picked.ssSystem)
        assertEquals(picked, picked.found(SourceId.SS, "9"))   // a picked id stays, console and all
        assertEquals(60, picked.pickedOnly()?.ssSystem)
        assertNull(picked.picked(SourceId.SS, "8").ssSystem)   // picked on the game's own console
        assertNull(GameMatch(ssId = "1", ssSystem = 60).found(SourceId.SS, "2").ssSystem)
        assertEquals(60, StoredGameInfo().withMatch(picked).match.ssSystem)
    }
}
