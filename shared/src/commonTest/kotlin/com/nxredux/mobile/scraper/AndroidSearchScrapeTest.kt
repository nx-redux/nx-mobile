package com.nxredux.mobile.scraper

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.Scrape.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** A game looked up by name and platform ([ArtSearch]): ScreenScraper's `jeuRecherche` on the platform's system. */
class AndroidSearchScrapeTest {
    private fun source(http: FakeHttp) = ScreenScraperSource(http, FakeHasher(), { ScraperAuth("DEV", "DEVPW") }, { 0L }) {}

    private fun ref(name: String, platform: String = "SWITCH", strict: Boolean = true) = LibraryGameRef(
        gamePath = "app:lookup", tag = platform, name = name, fileName = name, rom = ContentRef("app:lookup"),
        sourceId = "android", relativeDir = "", folderGame = false, have = ArtHave(), android = false, search = ArtSearch(name, platform, strict),
    )

    /** A jeuRecherche body: each game its id, names and one 2D box and screenshot. */
    private fun answer(vararg games: Pair<String, String>) = json(
        """{"response":{"jeux":[${games.joinToString(",") { (id, name) ->
            """{"id":"$id","noms":[{"region":"wor","text":"$name"}],"medias":[{"type":"box-2D","region":"us","url":"https://m/$id-box.png"},{"type":"ss","region":"us","url":"https://m/$id-ss.png"}]}"""
        }}]}}""",
    )

    private val wanted = setOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT)

    @Test fun searchedRefUsesJeuRechercheOnTheSystem() = runTest {
        val http = FakeHttp().apply { on("jeuRecherche", answer("1" to "Pokémon Shield")) }
        val (_, info) = source(http).findWithInfo(ref("Pokémon Shield"), wanted)
        val call = http.calls.single()
        assertTrue(call.contains("/jeuRecherche.php?"), call)
        assertTrue(call.contains("recherche=Pok%C3%A9mon+Shield"), call)
        assertTrue(call.contains("systemeid=225"), call)
        assertEquals(0, http.count("jeuInfos"))
        assertEquals(null, info)
    }

    @Test fun strictUsesOnlyANormalisedExactName() = runTest {
        val http = FakeHttp().apply { on("jeuRecherche", answer("1" to "Pokemon Sword", "2" to "Pokémon Shield")) }
        val hits = source(http).find(ref("pokemon shield"), wanted)
        assertEquals(setOf("https://m/2-box.png", "https://m/2-ss.png"), hits.map { it.url }.toSet())
        assertTrue(hits.none { it.optionOnly })
    }

    @Test fun wideOffersUpToFiveGamesAndWritesOnlyExact() = runTest {
        val games = (1..7).map { "$it" to if (it == 6) "Pokémon Shield" else "Other $it" }
        val http = FakeHttp().apply { on("jeuRecherche", answer(*games.toTypedArray())) }
        val hits = source(http).find(ref("Pokémon Shield", strict = false), wanted)
        val ids = hits.map { it.origin.gameId }.distinct()
        assertEquals(listOf("6", "1", "2", "3", "4"), ids)
        assertTrue(hits.filter { it.origin.gameId == "6" }.none { it.optionOnly })
        assertTrue(hits.filter { it.origin.gameId != "6" }.all { it.optionOnly })
        assertEquals(1, http.count("jeuRecherche"))
    }

    @Test fun searchOptionKeysDifferAcrossGames() = runTest {
        val http = FakeHttp().apply { on("jeuRecherche", answer("1" to "Game A", "2" to "Game B")) }
        val hits = source(http).find(ref("Game", strict = false), setOf(ArtSlot.BOX_2D)).map { h ->
            ArtOption(h.slot, h.url.substringBeforeLast('/') + "/same.png", h.origin.source, h.origin.gameId, h.origin.assetId)
        }
        assertEquals(2, hits.size)
        assertNotEquals(hits[0].key, hits[1].key)
    }
}
