package com.nxredux.mobile.scraper

import com.nxredux.mobile.scraper.Scrape.OK_PNG
import com.nxredux.mobile.storage.MemoryPrivateFiles
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * An Artwork run's game info: from the art lookup's own answer; in a Fetch missing details run ([ScrapeEngine.run]'s
 * details), a game with its art but no info gets one info-only lookup.
 */
class ScrapeEngineInfoTest {
    private class Rig(scope: TestScope, withInfo: Boolean = true, more: List<ArtSource> = emptyList()) {
        val http = FakeHttp().apply { clock = { scope.testScheduler.currentTime } }
        val files = MemoryPrivateFiles()
        val engine = ssEngine(
            http, FakeFitter(), FakeHasher(), Scrape.homeTree(), Scrape.home, { ScraperAuth("DEV", "DEVPW") },
            { scope.testScheduler.currentTime }, { delay(it) }, onArt = { _, _ -> }, onWritten = {},
            more = more, infoFiles = if (withInfo) files else null,
        )
        val store get() = engine.info!!

        suspend fun run(vararg games: LibraryGameRef, retryMisses: Boolean = false, details: Boolean = false, replace: Boolean = false) =
            engine.run(
                ScrapeState(items = games.map { Scrape.item(it) }), { p -> games.firstOrNull { it.gamePath == p } },
                replace = replace, retryMisses = retryMisses, details = details,
            ) {}
    }

    private val tetris = Scrape.homeGame("Tetris.gb")
    private val tetrisHasArt = Scrape.homeGame("Tetris.gb", have = Scrape.HAS_ART)

    /** A jeuInfos answer (game id 42) with a synopsis and a year, and the given media. */
    private fun withInfo(vararg media: Pair<String, String>) = Scrape.json(
        """{"response":{"jeu":{"id":"42","synopsis":[{"langue":"en","text":"Blocks fall."}],"dates":[{"region":"us","text":"1989-06-14"}],""" +
            """"medias":[${media.joinToString(",") { (t, u) -> """{"type":"$t","region":"us","url":"$u"}""" }}]}}}""",
    )

    @Test fun a_run_stores_info_from_the_art_lookup_without_extra_requests() = runTest {
        val calls = listOf(true, false).map { info ->
            val rig = Rig(this, withInfo = info)
            rig.http.on("romnom=Tetris.gb", withInfo("ss" to "https://m/s.png", "box-2D" to "https://m/b.png"))
            rig.http.on("https://m/", OK_PNG)
            assertEquals(ItemStatus.DONE, rig.run(tetris).items.single().status)
            if (info) {
                val stored = assertNotNull(rig.store.read(tetris))
                assertEquals("Blocks fall.", stored.synopsis)
                assertEquals("1989", stored.year)
                assertEquals("42", stored.ssId)
            }
            rig.http.calls.toList()
        }
        assertEquals(calls[1], calls[0])
    }

    @Test fun outside_a_details_run_an_art_complete_game_is_not_asked_for_its_info() = runTest {
        for (retry in listOf(false, true)) {
            val rig = Rig(this)
            rig.http.on("romnom=Tetris.gb", withInfo("ss" to "https://m/s.png", "box-2D" to "https://m/b.png"))
            val end = rig.run(tetrisHasArt, retryMisses = retry)
            assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, end.items.single().let { it.status to it.reason })
            assertTrue(rig.http.calls.isEmpty(), "${rig.http.calls}")
            assertNull(rig.store.read(tetris))
        }
    }

    @Test fun not_found_marks_a_miss_and_errors_do_not() = runTest {
        // Not found (try 1 and try 2 both 404), and found without any info field: misses.
        for (answer in listOf<HttpResult?>(null, Scrape.found("ss" to "https://m/s.png"))) {
            val rig = Rig(this)
            answer?.let { rig.http.on("romnom=Tetris.gb", it) }
            rig.http.on("https://m/", OK_PNG)
            rig.run(tetris)
            assertTrue(rig.store.isMiss(tetris.gamePath), "$answer")
            // Found without info: only the game's id is kept.
            assertEquals(answer?.let { GameMatch(ssId = "42") }, rig.store.read(tetris)?.match)
            assertFalse(rig.store.read(tetris)?.hasFacts == true)
        }
        // A 5xx, no connection and an unreadable answer: never a miss.
        for (answer in listOf(HttpResult(500, null), HttpResult(-1, null), Scrape.json(ScraperFixtures.GARBAGE))) {
            val rig = Rig(this)
            rig.http.on("romnom=Tetris.gb", answer)
            rig.run(tetris)
            assertFalse(rig.store.isMiss(tetris.gamePath), "${answer.status}")
            assertNull(rig.store.read(tetris))
        }
    }

    @Test fun only_a_run_that_retries_misses_clears_one_before_the_lookup() = runTest {
        // An unreadable answer neither marks nor clears a miss: what is left is the run's own doing.
        for (retry in listOf(false, true)) {
            val rig = Rig(this)
            rig.store.markMiss(tetris.gamePath)
            rig.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
            rig.run(tetris, retryMisses = retry)
            assertTrue(rig.http.count("romnom=Tetris.gb") > 0, "retry=$retry")
            assertEquals(!retry, rig.store.isMiss(tetris.gamePath), "retry=$retry")
        }
    }

    @Test fun info_in_the_art_answer_clears_a_miss_in_any_run() = runTest {
        for (retry in listOf(false, true)) {
            val rig = Rig(this)
            rig.store.markMiss(tetris.gamePath)
            rig.http.on("romnom=Tetris.gb", withInfo("ss" to "https://m/s.png", "box-2D" to "https://m/b.png"))
            rig.http.on("https://m/", OK_PNG)
            rig.run(tetris, retryMisses = retry)
            assertFalse(rig.store.isMiss(tetris.gamePath), "retry=$retry")
            assertEquals("Blocks fall.", rig.store.read(tetris)?.synopsis)
        }
    }

    @Test fun a_game_lacking_only_its_info_gets_one_info_lookup_without_downloads() = runTest {
        delay(1_000)   // stored info is told by its fetch time ([StoredGameInfo.hasFacts]): not the clock's zero
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", withInfo("ss" to "https://m/s.png", "box-2D" to "https://m/b.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(tetrisHasArt, details = true)
        assertEquals(ItemStatus.DONE to ScrapeEngine.INFO, end.items.single().let { it.status to it.reason })
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(0, rig.http.count("https://m/"))
        assertEquals("Blocks fall.", rig.store.read(tetris)?.synopsis)
        // Its info is there now: the next run asks nothing.
        rig.http.calls.clear()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, rig.run(tetrisHasArt, details = true).items.single().let { it.status to it.reason })
        assertTrue(rig.http.calls.isEmpty(), "${rig.http.calls}")
    }

    @Test fun an_info_miss_is_not_found_and_remembered_so_not_asked_again() = runTest {
        val rig = Rig(this)
        val end = rig.run(tetrisHasArt, details = true)   // try 1 and try 2 both 404
        assertEquals(ItemStatus.NOT_FOUND, end.items.single().status)
        assertTrue(rig.store.isMiss(tetris.gamePath))
        rig.http.calls.clear()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, rig.run(tetrisHasArt, details = true).items.single().let { it.status to it.reason })
        assertTrue(rig.http.calls.isEmpty(), "${rig.http.calls}")
    }

    @Test fun an_unreadable_info_answer_is_an_error_asked_again_next_time() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
        val end = rig.run(tetrisHasArt, details = true)
        assertEquals(ItemStatus.ERROR to ScrapeEngine.INFO_UNREAD, end.items.single().let { it.status to it.reason })
        assertFalse(rig.store.isMiss(tetris.gamePath))
        rig.http.calls.clear()
        rig.http.set("romnom=Tetris.gb", withInfo())
        assertEquals(ItemStatus.DONE, rig.run(tetrisHasArt, details = true).items.single().status)
        assertEquals(1, rig.http.count("romnom=Tetris.gb"))
    }

    @Test fun an_info_answer_unreadable_three_times_is_remembered_as_a_miss() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
        repeat(3) {
            assertFalse(rig.store.isMiss(tetris.gamePath))
            assertEquals(ItemStatus.ERROR to ScrapeEngine.INFO_UNREAD, rig.run(tetrisHasArt, details = true).items.single().let { it.status to it.reason })
        }
        assertTrue(rig.store.isMiss(tetris.gamePath))
        rig.http.calls.clear()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, rig.run(tetrisHasArt, details = true).items.single().let { it.status to it.reason })
        assertTrue(rig.http.calls.isEmpty(), "${rig.http.calls}")
    }

    @Test fun a_readable_answer_between_unreadable_ones_starts_the_count_again() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
        repeat(2) { rig.run(tetrisHasArt, details = true) }
        rig.http.set("romnom=Tetris.gb", HttpResult(404, null))
        rig.run(tetrisHasArt, details = true)   // a miss
        rig.store.clearMiss(tetris.gamePath)
        rig.http.set("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
        rig.run(tetrisHasArt, details = true)
        assertFalse(rig.store.isMiss(tetris.gamePath))
    }

    @Test fun screenscraper_stopping_on_an_info_lookup_leaves_the_game_waiting() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", HttpResult(430, null))
        val end = rig.run(tetrisHasArt, details = true)
        assertEquals(ItemStatus.WAITING, end.items.single().status)
        assertEquals(JobPhase.PAUSED to ScrapeEngine.ALL_STOPPED, end.phase to end.pauseReason)
        assertEquals(ScreenScraperSource.DAILY_LIMIT, end.notes[SourceId.SS])
        assertFalse(rig.store.isMiss(tetris.gamePath))
        // A later game lacking only its info waits too, without a request.
        val zelda = Scrape.homeGame("Zelda.gb", have = Scrape.HAS_ART)
        rig.http.calls.clear()
        val chained = rig.engine.run(
            end.copy(items = end.items + Scrape.item(zelda)), { p -> listOf(tetrisHasArt, zelda).firstOrNull { it.gamePath == p } },
            startSources = false, details = true,
        ) {}
        assertEquals(listOf(ItemStatus.WAITING, ItemStatus.WAITING), chained.items.map { it.status })
        assertTrue(rig.http.calls.isEmpty(), "${rig.http.calls}")
    }

    @Test fun no_connection_on_an_info_lookup_pauses_the_job() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", HttpResult(-1, null))
        val end = rig.run(tetrisHasArt, details = true)
        assertEquals(ItemStatus.WAITING, end.items.single().status)
        assertEquals(JobPhase.PAUSED to ScrapeEngine.NO_CONNECTION, end.phase to end.pauseReason)
    }

    @Test fun stored_info_or_a_miss_means_no_info_lookup() = runTest {
        val rig = Rig(this)
        rig.store.markMiss(tetris.gamePath)
        assertEquals(ItemStatus.SKIPPED, rig.run(tetrisHasArt, details = true).items.single().status)
        rig.store.clearMiss(tetris.gamePath)
        assertTrue(rig.store.writeFacts(tetris, SsGameInfo("x", null, null, null, null), "42", 1L))
        assertEquals(ItemStatus.SKIPPED, rig.run(tetrisHasArt, details = true).items.single().status)
        assertTrue(rig.http.calls.isEmpty(), "${rig.http.calls}")
        // Without info files there is nowhere to keep it: never asked.
        val none = Rig(this, withInfo = false)
        assertEquals(ItemStatus.SKIPPED, none.run(tetrisHasArt, details = true).items.single().status)
        assertTrue(none.http.calls.isEmpty(), "${none.http.calls}")
    }

    @Test fun a_game_fetched_for_art_is_never_looked_up_again_for_its_info() = runTest {
        // Info, none (a miss) and an unreadable answer: the art lookup's answer is the only request.
        for (answer in listOf(withInfo("ss" to "https://m/s.png", "box-2D" to "https://m/b.png"), Scrape.found("ss" to "https://m/s.png", "box-2D" to "https://m/b.png"))) {
            val rig = Rig(this)
            rig.http.on("romnom=Tetris.gb", answer)
            rig.http.on("https://m/", OK_PNG)
            assertEquals(ItemStatus.DONE, rig.run(tetris, details = true).items.single().status)
            assertEquals(1, rig.http.count("jeuInfos"))
        }
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
        rig.run(tetris, details = true)
        val unreadable = rig.http.count("jeuInfos")
        val plain = Rig(this)
        plain.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
        plain.run(tetris)
        assertEquals(plain.http.count("jeuInfos"), unreadable)
    }

    @Test fun a_game_fetched_from_steamgriddb_alone_gets_its_info_lookup_too() = runTest {
        val sg = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)).apply {
            offer("Tetris.gb", ArtSlot.SQUARE, "https://m/sq.png")
        }
        val rig = Rig(this, more = listOf(sg))
        rig.http.on("romnom=Tetris.gb", withInfo("ss" to "https://m/s.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(tetrisHasArt, details = true)
        assertEquals(ItemStatus.DONE, end.items.single().status)
        assertEquals(1, sg.asked.size)
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(1, rig.http.count("https://m/"))   // the square only
        assertEquals("Blocks fall.", rig.store.read(tetris)?.synopsis)
    }

    @Test fun replace_asks_every_game_once_for_art_and_info() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", withInfo("ss" to "https://m/s.png", "box-2D" to "https://m/b.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(tetrisHasArt, details = true, replace = true, retryMisses = true).items.single().status)
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(2, rig.http.count("https://m/"))
        assertEquals("Blocks fall.", rig.store.read(tetris)?.synopsis)
    }
}
