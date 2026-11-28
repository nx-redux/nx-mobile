package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.Scrape.OK_PNG
import com.nxredux.mobile.scraper.Scrape.json
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    private val app = Scrape.androidGame("com.example.chain/.Main", "Chain App")
    private fun searched(name: String = "Astral Chain", platform: String = "SWITCH") = app.copy(search = ArtSearch(name, platform))

    /** The engine with the real sources over one fake network: ScreenScraper, TheGamesDB, libretro, SteamGridDB. */
    private class SourcesRig(scope: TestScope) {
        val http = FakeHttp().apply { clock = { scope.testScheduler.currentTime } }
        val store = FakeArtStore()
        private val now = { scope.testScheduler.currentTime }
        val engine = ssEngine(
            http, FakeFitter(), FakeHasher(), Scrape.homeTree(), Scrape.home, { ScraperAuth("DEV", "DEVPW") }, now, { delay(it) },
            onArt = { _, _ -> }, onWritten = {}, androidArt = store,
            more = listOf(
                TheGamesDbSource(http, { "K" }, now) { delay(it) }, LibretroThumbnails(http, now) { delay(it) },
                SteamGridDbSource(http, { "G" }, now) { delay(it) },
            ),
        )
        suspend fun run(game: LibraryGameRef, wide: Boolean = false) =
            engine.run(ScrapeState(items = listOf(Scrape.item(game))), { p -> game.takeIf { it.gamePath == p } }, wide = wide) {}
    }

    /** The engine with one fake source answering by file name (a searched app's lookup is named by its search). */
    private class StoreRig(
        val store: FakeArtStore = FakeArtStore(), extras: ArtExtras = ArtExtras(),
        val src: FakeSource = FakeSource("FAKE", setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.WHEEL)),
        val pixels: FakePixels? = null,
    ) {
        val tree = Scrape.homeTree()
        val arts = mutableListOf<Pair<String, ArtRefs>>()
        val written = mutableListOf<Pair<String, ArtOrigin?>>()
        var refreshed = 0
        val engine = ScrapeEngine(
            HttpOk, FakeFitter(), tree, Scrape.home, listOf(src), { p, a -> arts += p to a }, { written += it },
            androidArt = store, onAndroidArt = { refreshed++ }, extras = { extras }, pixels = pixels,
        )
        suspend fun run(game: LibraryGameRef, replace: Boolean = false) =
            engine.run(ScrapeState(items = listOf(Scrape.item(game))), { p -> game.takeIf { it.gamePath == p } }, replace) {}
    }

    private object HttpOk : ScraperHttp {
        override suspend fun get(url: String, headers: Map<String, String>) = OK_PNG
    }

    @Test fun consoleSearchAsksTgdbLibretroSgdbWithThePlatform() = runTest {
        val rig = SourcesRig(this)
        rig.run(searched("Astral Chain", "SWITCH"))
        val calls = rig.http.calls
        assertTrue(calls.any { it.contains("/jeuRecherche.php?") && it.contains("systemeid=225") }, "$calls")
        assertTrue(calls.any { it.contains("/Games/ByGameName?") && it.contains("name=Astral+Chain") && it.contains("filter%5Bplatform%5D=4971") }, "$calls")
        assertTrue(calls.any { it.startsWith(Sgdb.API) && it.contains("Astral") }, "$calls")
        assertTrue(calls.none { it.startsWith(Libretro.BASE) }, "$calls")   // no Switch set
        assertTrue(calls.none { it.contains("Chain+App") || it.contains("Chain%20App") }, "$calls")   // never the app's label
        // A searched app never gets a game-info lookup: its ref is the app's, not a ROM's.
        assertEquals(0, rig.http.count("jeuInfos"))

        val x360 = SourcesRig(this)
        x360.run(searched("Halo 3", "X360"))
        assertTrue(x360.http.calls.any { it.startsWith(Libretro.BASE) && it.contains("Microsoft%20-%20Xbox%20360") }, "${x360.http.calls}")
        assertEquals(0, x360.http.count("jeuInfos"))
    }

    @Test fun box3dAndExtrasFollowArtSettings() = runTest {
        val rig = StoreRig(extras = ArtExtras(box2d = true, wheel = true))
        for ((slot, url) in listOf(ArtSlot.BOX_3D to "https://m/3d.png", ArtSlot.BOX_2D to "https://m/2d.png", ArtSlot.SCREENSHOT to "https://m/ss.png", ArtSlot.WHEEL to "https://m/w.png")) {
            rig.src.offer("Astral Chain", slot, url)
        }
        assertEquals(ItemStatus.DONE, rig.run(searched()).items.single().status)
        assertEquals("Astral Chain", rig.src.asked.single().first)
        for (slot in listOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL)) assertTrue((app.fileName to slot) in rig.store.others, "$slot")
        assertTrue(app.fileName in rig.store.files)
        assertEquals(1, rig.refreshed)
    }

    @Test fun hasArtUsesTheRomRule() = runTest {
        val shotOnly = StoreRig().apply { store.files[app.fileName] = byteArrayOf(1); src.offer("Astral Chain", ArtSlot.BOX_2D, "https://m/2d.png") }
        assertEquals(ItemStatus.DONE, shotOnly.run(searched()).items.single().status)
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D), shotOnly.src.asked.single().second)   // only the box it lacks
        assertTrue((app.fileName to ArtSlot.BOX_2D) in shotOnly.store.others)

        val both = StoreRig().apply { store.files[app.fileName] = byteArrayOf(1); store.others[app.fileName to ArtSlot.BOX_2D] = byteArrayOf(2) }
        val item = both.run(searched()).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, item.status to item.reason)
        assertTrue(both.src.asked.isEmpty())
    }

    @Test fun writesGoToTheStoreNotTheTree() = runTest {
        val rig = StoreRig().apply {
            src.offer("Astral Chain", ArtSlot.BOX_2D, "https://m/2d.png"); src.offer("Astral Chain", ArtSlot.SCREENSHOT, "https://m/ss.png")
        }
        assertEquals(ItemStatus.DONE, rig.run(searched()).items.single().status)
        assertTrue(rig.tree.written.isEmpty(), "${rig.tree.written}")
        assertTrue(rig.arts.isEmpty() && rig.written.isEmpty())   // not the index or the written-art log
        assertTrue(app.fileName in rig.store.files && (app.fileName to ArtSlot.BOX_2D) in rig.store.others)
    }

    @Test fun replaceDropsStale3dAfter2d() = runTest {
        val rig = StoreRig().apply {
            store.files[app.fileName] = byteArrayOf(1); store.others[app.fileName to ArtSlot.BOX_3D] = byteArrayOf(3)
            src.offer("Astral Chain", ArtSlot.BOX_2D, "https://m/2d.png")
        }
        rig.run(searched(), replace = true)
        assertTrue((app.fileName to ArtSlot.BOX_2D) in rig.store.others)
        assertFalse((app.fileName to ArtSlot.BOX_3D) in rig.store.others)
    }

    @Test fun storeFailureIsAnError() = runTest {
        val rig = StoreRig(store = FakeArtStore(fail = true)).apply { src.offer("Astral Chain", ArtSlot.BOX_2D, "https://m/2d.png") }
        val end = rig.run(searched())
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(ItemStatus.ERROR to "Couldn't save the art", end.items.single().status to end.items.single().reason)
    }

    @Test fun androidPlatformSearchUsesTypedName() = runTest {
        val rig = SourcesRig(this)
        rig.http.on("jeuInfos", Scrape.found("ss" to "https://m/ps-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(searched("Pokémon Shield", ArtPlatforms.ANDROID), wide = true).items.single().status)
        val ss = rig.http.calls.filter { it.startsWith(ScraperRequest.API) }
        assertTrue(ss.first().contains("romnom=Pok%C3%A9mon+Shield.apk&systemeid=63&"), "$ss")
        assertTrue(rig.http.calls.any { it.startsWith(Sgdb.API) && it.contains("Shield") }, "${rig.http.calls}")
        assertTrue(rig.http.calls.none { it.contains("Chain") }, "${rig.http.calls}")
        assertTrue(app.fileName in rig.store.files)
    }

    @Test fun unsearchedAppUnchanged() = runTest {
        val rig = SourcesRig(this)
        rig.http.on("jeuInfos", Scrape.found("ss" to "https://m/app-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(app).items.single().status)
        val api = rig.http.calls.filter { it.startsWith(ScraperRequest.API) }
        assertEquals(1, api.size, "$api")
        assertTrue(api.single().contains("romnom=Chain+App.apk&systemeid=63&"), api.single())
        assertTrue(rig.http.calls.none { it.startsWith(Sgdb.API) || it.startsWith(Libretro.BASE) || it.contains("/Games/ByGameName") }, "${rig.http.calls}")
        assertTrue(app.fileName in rig.store.files)
    }

    @Test fun aSteamGridDbHeroIsStoredAsAHero() = runTest {
        val rig = StoreRig(src = FakeSource(SourceId.SGDB, setOf(ArtSlot.GRID, ArtSlot.HERO))).apply {
            src.offer("Astral Chain", ArtSlot.GRID, "https://m/grid.png"); src.offer("Astral Chain", ArtSlot.HERO, "https://m/hero.png")
        }
        rig.run(searched())
        assertTrue(app.fileName in rig.store.files)
        assertTrue(app.fileName in rig.store.heroes)
        assertTrue((app.fileName to ArtSlot.BOX_2D) in rig.store.others)   // the grid as the 2D box
    }

    @Test fun aFetchedMixIsStoredAsFetchedAndNeverRebuilt() = runTest {
        val store = FakeArtStore()
        val pixels = FakePixels()
        val first = StoreRig(
            store, ArtExtras(mix = true), FakeSource("FAKE", setOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.MIX)), pixels,
        ).apply {
            src.offer("Astral Chain", ArtSlot.BOX_2D, "https://m/2d.png"); src.offer("Astral Chain", ArtSlot.SCREENSHOT, "https://m/ss.png")
            src.offer("Astral Chain", ArtSlot.MIX, "https://m/mix.png")
        }
        assertEquals(ItemStatus.DONE, first.run(searched()).items.single().status)
        assertTrue(app.fileName in store.fetchedMixes)
        val mix = store.others.getValue(app.fileName to ArtSlot.MIX)
        val encodes = pixels.encoded.size

        // A new screenshot under Replace, from a source without mixes: the fetched mix is not the app's to rebuild.
        val again = StoreRig(store, ArtExtras(mix = true), FakeSource("FAKE", setOf(ArtSlot.SCREENSHOT)), pixels).apply {
            src.offer("Astral Chain", ArtSlot.SCREENSHOT, "https://m/ss2.png")
        }
        again.run(searched(), replace = true)
        assertEquals(encodes, pixels.encoded.size)
        assertTrue(mix.contentEquals(store.others.getValue(app.fileName to ArtSlot.MIX)))
        assertTrue(app.fileName in store.fetchedMixes)
    }
}
