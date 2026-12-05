package com.nxredux.mobile.scraper

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScreenScraperSourceTest {
    private val http = FakeHttp()
    private val ss = ScreenScraperSource(http, FakeHasher(), { ScraperAuth("DEV", "DEVPW") }, { 0L }) {}
    private val tetris = Scrape.homeGame("Tetris.gb")
    private fun saved(id: String, picked: Boolean = false) = tetris.copy(match = GameMatch(ssId = id, ssPicked = picked))
    private fun info(year: String) = """{"response":{"jeu":{"id":"85118","dates":[{"region":"us","text":"$year-01-01"}],"medias":[]}}}"""

    @Test fun a_saved_id_asks_by_gameid() = runTest {
        http.on("gameid=42", Scrape.found("ss" to "https://m/ss.png"))
        val (hits, _) = ss.findWithInfo(saved("42"), ScraperMedia.SLOTS.toSet())
        val first = http.calls.first { it.contains("jeuInfos") }
        assertTrue(first.contains("gameid=42") && first.contains("romnom=Tetris.gb") && first.contains("systemeid=9"), first)
        assertEquals(1, http.count("jeuInfos"))
        assertEquals(listOf("https://m/ss.png"), hits.map { it.url })
    }

    @Test fun an_automatic_id_not_found_falls_back() = runTest {
        http.on("gameid=85118", HttpResult(404, ScraperFixtures.ROM_NOT_FOUND.encodeToByteArray()))
        http.on("romnom=Tetris.gb", Scrape.json(info("1989")))
        val r = assertIs<InfoResult.Found>(ss.info(saved("85118")))
        assertEquals("1989", r.info.year)
        assertEquals(2, http.count("jeuInfos"))
        assertTrue(!http.calls.last().contains("gameid="))
    }

    @Test fun an_unreadable_answer_for_a_saved_id_keeps_it() = runTest {
        http.on("gameid=85118", HttpResult(200, ScraperFixtures.GARBAGE.encodeToByteArray()))
        assertIs<InfoResult.Failed>(ss.info(saved("85118")))
        assertEquals(1, http.count("jeuInfos"))
    }

    @Test fun a_picked_id_not_found_stays() = runTest {
        http.on("gameid=85118", HttpResult(404, ScraperFixtures.ROM_NOT_FOUND.encodeToByteArray()))
        http.on("romnom=Tetris.gb", Scrape.json(info("1989")))
        assertIs<InfoResult.Missing>(ss.info(saved("85118", picked = true)))
        assertEquals(1, http.count("jeuInfos"))
        assertTrue(ss.findWithInfo(saved("85118", picked = true), ScraperMedia.SLOTS.toSet()).first.isEmpty())
    }

    @Test fun an_automatic_id_answered_by_another_game_falls_back() = runTest {
        http.on("gameid=7", Scrape.json(info("1990")))
        http.on("romnom=Tetris.gb", Scrape.json(info("1989").replace("85118", "9")))
        val r = assertIs<InfoResult.Found>(ss.info(saved("7")))
        assertEquals("9", r.ssId)
        assertEquals(2, http.count("jeuInfos"))
        assertTrue(!http.calls.last().contains("gameid="))
    }

    @Test fun a_picked_id_answered_by_another_game_is_not_found() = runTest {
        http.on("gameid=7", Scrape.json(info("1990")))
        assertIs<InfoResult.Missing>(ss.info(saved("7", picked = true)))
        assertEquals(1, http.count("jeuInfos"))
        assertTrue(ss.findWithInfo(saved("7", picked = true), ScraperMedia.SLOTS.toSet()).first.isEmpty())
    }

    @Test fun games_lists_choices_on_the_system() = runTest {
        http.on("jeuRecherche", Scrape.json(SEARCH))
        val games = ss.games(tetris, "Tetris (USA)")
        val call = http.calls.single()
        assertTrue(call.contains("jeuRecherche") && call.contains("systemeid=9") && call.contains("recherche=Tetris&"), call)
        assertEquals(listOf(GameChoice(SourceId.SS, "3", "Tetris", "1986"), GameChoice(SourceId.SS, "7", "Tetris DX", null)), games)
    }

    @Test fun games_is_null_when_screenscraper_cannot_be_asked() = runTest {
        http.on("jeuRecherche", HttpResult(-1, null))
        assertNull(ss.games(tetris, "Tetris"))
        assertNull(ScreenScraperSource(http, FakeHasher(), { ScraperAuth("", "") }, { 0L }) {}.games(tetris, "Tetris"))
        assertNull(ss.games(Scrape.homeGame("a.zzz", tag = "NOPE"), "a"))
    }

    @Test fun games_is_empty_when_none_found() = runTest {
        http.on("jeuRecherche", Scrape.json("""{"response":{"jeux":[{}]}}"""))
        assertEquals(emptyList(), ss.games(tetris, "Tetris"))
    }

    companion object {
        val SEARCH = """{"response":{"jeux":[
          {"id":"3","noms":[{"region":"wor","text":"Tetris"}],"systeme":{"id":"9"},"dates":[{"region":"eu","text":"1990-09-28"},{"region":"jp","text":"1986"}],"medias":[]},
          {"id":"7","noms":[{"region":"us","text":"Tetris DX"}],"medias":[]},
          {"noms":[{"region":"us","text":"No id"}],"medias":[]}
        ]}}"""
    }
}
