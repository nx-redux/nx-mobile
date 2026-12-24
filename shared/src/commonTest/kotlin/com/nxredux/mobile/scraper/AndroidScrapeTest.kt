package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.scraper.Scrape.OK_PNG
import com.nxredux.mobile.scraper.Scrape.found
import com.nxredux.mobile.scraper.Scrape.search
import com.nxredux.mobile.storage.MemoryPrivateFiles
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Apps -> Artwork for the Android games console: lookup by label, then search; only `ss`, written to the art store. */
class AndroidScrapeTest {
    private class Rig(
        scope: TestScope, val store: AndroidArtStore? = FakeArtStore(), sgdbKey: String? = null, var mix: Boolean = false,
        auth: ScraperAuth = ScraperAuth("DEV", "DEVPW"), val infoFiles: MemoryPrivateFiles? = null, more: List<ArtSource> = emptyList(),
        var kinds: ArtExtras = ArtExtras(),
    ) {
        val http = FakeHttp().apply { clock = { scope.testScheduler.currentTime } }
        val options = mutableListOf<Triple<String, List<ArtOption>, Map<String, Set<ArtSlot>>>>()
        /** Each early report ([ScrapeEngine.run]'s found) with the full-size downloads made by then. */
        val found = mutableListOf<Pair<List<ArtOption>, Int>>()
        val picks = mutableMapOf<String, Set<ArtSlot>>()
        val hasher = FakeHasher()
        val arts = mutableListOf<Pair<String, ArtRefs>>()
        val written = mutableListOf<Pair<String, ArtOrigin?>>()
        val fitter = FakeFitter()
        var refreshed = 0
        val pixels = FakePixels()
        val engine = ssEngine(
            http, fitter, hasher, Scrape.homeTree(), Scrape.home, { auth }, { scope.testScheduler.currentTime }, { delay(it) },
            onArt = { p, a -> arts += p to a }, onWritten = { written += it },
            androidArt = store, onAndroidArt = { refreshed++ },
            more = listOfNotNull(sgdbKey?.let { k -> SteamGridDbSource(http, { k }, { scope.testScheduler.currentTime }) { delay(it) } }) + more,
            onOptions = { p, o, w -> options += Triple(p, o, w) }, picked = { picks[it].orEmpty() },
            extras = { kinds.copy(mix = mix) }, pixels = pixels, infoFiles = infoFiles,
        )
        val files get() = (store as FakeArtStore).files
        val others get() = (store as FakeArtStore).others

        suspend fun run(games: List<LibraryGameRef>, replace: Boolean = false, wide: Boolean = false) =
            engine.run(
                ScrapeState(items = games.map { Scrape.item(it) }), { p -> games.firstOrNull { it.gamePath == p } }, replace, wide = wide,
                found = { _, o -> found += o to http.count("https://m/") },
            ) {}

        /** The API calls in order (image downloads left out). */
        val api get() = http.calls.filter { it.startsWith(ScraperRequest.API) }
    }

    private val pgo = Scrape.androidGame("com.nianticlabs.pokemongo/com.unity.Main", "Pokémon GO")
    private val minecraft = Scrape.androidGame("com.mojang.minecraftpe/.MainActivity", "Minecraft")

    @Test fun normalisedTitles() {
        assertEquals("pokemon go", normaliseTitle("Pokémon GO™"))
        assertEquals(normaliseTitle("Monument Valley: Ida's Dream"), normaliseTitle("Monument Valley - Ida's Dream"))
        assertEquals(normaliseTitle("Cut The Rope - Experiments"), normaliseTitle("Cut the Rope : Experiments"))
        assertEquals("temple run 2", normaliseTitle("  Temple \t Run   2 "))
        assertEquals("angry birds", normaliseTitle("Angry Birds® ©"))
        assertEquals("spider-man", normaliseTitle("Spider-Man"))   // a hyphen inside a word stays
        assertNotEquals(normaliseTitle("Minecraft"), normaliseTitle("Minecraft Pocket Edition"))
        assertEquals("ida's dream", normaliseTitle("Ida\u2019s Dream"))   // a curly apostrophe is a straight one
        assertEquals(normaliseTitle("Assassin's Creed"), normaliseTitle("Assassin\u2019s Creed"))
    }

    @Test fun androidGamesUseTheAndroidSystemOnly() {
        assertEquals(ScraperSystems.ANDROID, pgo.systemId())
        assertEquals(63, ScraperSystems.ANDROID)
        assertNull(Scrape.homeGame("Thing.apk", tag = "ANDROID").systemId())   // a ROM folder tagged ANDROID is not this console
        assertNull(ScraperSystems.baseIdFor("ANDROID"))
    }

    @Test fun androidGameIdsAreKeptInTheArtStore() = runTest {
        val rig = Rig(this, infoFiles = MemoryPrivateFiles())
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(pgo))
        assertEquals(GameMatch(ssId = "42"), rig.engine.info!!.match(pgo))
        assertNotNull((rig.store as FakeArtStore).infos["com.nianticlabs.pokemongo"])
        assertTrue(rig.infoFiles!!.files.keys.none { it.endsWith(".json") })
        assertTrue(rig.written.isEmpty())   // never the home tree
    }

    @Test fun nameLookupHitIsUsedAndOnlyItsScreenshotStored() = runTest {
        val rig = Rig(this)
        rig.http.on("jeuInfos", found("wheel" to "https://m/pgo-wheel.png", "ss" to "https://m/pgo-ss.png", "fanart" to "https://m/pgo-fan.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(pgo))
        assertEquals(ItemStatus.DONE, end.items.single().status)
        val call = rig.api.single()
        assertTrue(call.contains("/jeuInfos.php?"), call)
        assertTrue(call.contains("romnom=Pok%C3%A9mon+GO.apk&systemeid=63&"), call)
        assertEquals(listOf("https://m/pgo-ss.png"), rig.http.calls.filter { it.startsWith("https://m/") })
        assertContentEquals(OK_PNG.body, rig.files[pgo.fileName])
        assertTrue(rig.hasher.asked.isEmpty())
        assertTrue(rig.arts.isEmpty() && rig.written.isEmpty())               // not the index or the home tree
        assertEquals(1, rig.refreshed)
        assertEquals(listOf(ArtCaps.of(ArtSlot.SCREENSHOT)), rig.fitter.caps)
    }

    @Test fun notFoundByNameThenAnExactSearchHitOnAndroid() = runTest {
        val rig = Rig(this)
        rig.http.on(
            "recherche=Minecraft&systemeid=63",
            search(listOf("Minecraft Pocket Edition") to listOf("ss" to "https://m/mcpe-ss.png"), listOf("MINECRAFT") to listOf("ss" to "https://m/mc-ss.png")),
        )
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(minecraft)).items.single().status)
        assertEquals(2, rig.api.size)
        assertTrue(rig.api[0].contains("/jeuInfos.php?") && rig.api[0].contains("romnom=Minecraft.apk"))
        assertTrue(rig.api[1].contains("/jeuRecherche.php?") && rig.api[1].contains("&systemeid=63"))
        assertEquals(listOf("https://m/mc-ss.png"), rig.http.calls.filter { it.startsWith("https://m/") })   // the exact one, not the first
        assertTrue(minecraft.fileName in rig.files)
    }

    @Test fun aNonExactAndroidHitIsSkippedForAnExactOneOnAnySystem() = runTest {
        val rig = Rig(this)
        rig.http.on("recherche=Minecraft&systemeid=63", search(listOf("Minecraft Pocket Edition") to listOf("ss" to "https://m/mcpe-ss.png")))
        rig.http.on("recherche=Minecraft&output", search(listOf("Minecraft: Story Mode") to listOf("ss" to "https://m/sm.png"), listOf("Minecraft") to listOf("ss" to "https://m/x360-ss.png")))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(minecraft)).items.single().status)
        assertEquals(3, rig.api.size)
        assertTrue(!rig.api[2].contains("systemeid"), rig.api[2])
        assertEquals(listOf("https://m/x360-ss.png"), rig.http.calls.filter { it.startsWith("https://m/") })
    }

    @Test fun anyNameOfAnEntryMatches() = runTest {
        val rig = Rig(this)
        val rope = Scrape.androidGame("com.zeptolab.ctrexperiments/.Main", "Cut the Rope: Experiments")
        rig.http.on("systemeid=63", search(listOf("Cut The Rope - Experiments", "Cut the Rope : Experiments") to listOf("ss" to "https://m/ctr.png")))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(rope)).items.single().status)
    }

    @Test fun noExactMatchAnywhereIsNoArt() = runTest {
        val rig = Rig(this)
        rig.http.on("jeuRecherche", search(listOf("Minecraft Pocket Edition") to listOf("ss" to "https://m/mcpe-ss.png")))
        val end = rig.run(listOf(minecraft))
        assertEquals(ItemStatus.NOT_FOUND, end.items.single().status)
        assertEquals(3, rig.api.size)
        assertTrue(rig.http.calls.none { it.startsWith("https://m/") })
        assertTrue(rig.files.isEmpty())
        assertEquals(0, rig.refreshed)
    }

    @Test fun aMatchWithoutAScreenshotFallsThroughToTheNextStep() = runTest {
        val rig = Rig(this)
        val mv = Scrape.androidGame("com.ustwo.monumentvalley/.Main", "Monument Valley")
        rig.http.on("jeuInfos", found("wheel" to "https://m/mv-wheel.png", "fanart" to "https://m/mv-fan.png"))
        rig.http.on("systemeid=63", search(listOf("Monument Valley") to listOf("wheel" to "https://m/mv-wheel.png")))
        rig.http.on("recherche=Monument+Valley&output", search(listOf("Monument Valley") to listOf("ss" to "https://m/switch-ss.png")))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(mv)).items.single().status)
        assertEquals(listOf("https://m/switch-ss.png"), rig.http.calls.filter { it.startsWith("https://m/") })
    }

    @Test fun onlyScreenshotsCountNotTitleScreens() = runTest {
        val rig = Rig(this)
        rig.http.on("jeuInfos", found("sstitle" to "https://m/title.png", "wheel" to "https://m/w.png"))
        val end = rig.run(listOf(pgo))
        assertEquals(ItemStatus.NOT_FOUND, end.items.single().status)
        assertEquals("No artwork", end.items.single().reason)   // a match, but no screenshot
        assertTrue(rig.http.calls.none { it.startsWith("https://m/") })
    }

    @Test fun lookupsArePaced() = runTest {
        val rig = Rig(this)
        rig.http.on("jeuRecherche", search())
        rig.run(listOf(minecraft, pgo))
        val apiTimes = rig.http.calls.indices.filter { rig.http.calls[it].startsWith(ScraperRequest.API) }.map { rig.http.times[it] }
        assertEquals(6, apiTimes.size)
        apiTimes.zipWithNext().forEach { (a, b) -> assertTrue(b >= a + ScreenScraperSource.RATE_MS, "$apiTimes") }
    }

    @Test fun storedArtIsSkippedUnlessReplace() = runTest {
        val rig = Rig(this)
        rig.files[pgo.fileName] = byteArrayOf(7); rig.others[pgo.fileName to ArtSlot.BOX_2D] = byteArrayOf(5)
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        val skipped = rig.run(listOf(pgo)).items.single()
        assertEquals(ItemStatus.SKIPPED to "Has art", skipped.status to skipped.reason)
        assertTrue(rig.api.isEmpty())
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo), replace = true).items.single().status)
        assertContentEquals(OK_PNG.body, rig.files[pgo.fileName])
    }

    @Test fun aFailedStoreWriteIsAnErrorAndTheJobGoesOn() = runTest {
        val rig = Rig(this, FakeArtStore(fail = true))
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(pgo, minecraft))
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(listOf(ItemStatus.ERROR, ItemStatus.ERROR), end.items.map { it.status })
        assertEquals(0, rig.refreshed)
    }

    @Test fun withoutAStoreAndroidGamesAreSkipped() = runTest {
        val rig = Rig(this, store = null)
        val item = rig.run(listOf(pgo)).items.single()
        assertEquals(ItemStatus.SKIPPED, item.status)
        assertTrue(rig.api.isEmpty())
    }

    @Test fun androidFetchRecordsOptions() = runTest {
        val rig = Rig(this)
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png", "box-2D" to "https://m/pgo-box.png", "wheel" to "https://m/pgo-wheel.png", "box-3D" to "https://m/pgo-3d.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo)).items.single().status)
        val store = rig.store as FakeArtStore
        assertEquals(setOf(pgo.fileName), rig.files.keys)
        assertEquals(setOf(pgo.fileName to ArtSlot.BOX_3D), store.others.keys)              // its box; 2D box and wheel off
        assertEquals(listOf("https://m/pgo-3d.png", "https://m/pgo-ss.png"), rig.http.calls.filter { it.startsWith("https://m/") })
        val (path, options, complete) = rig.options.single()
        assertEquals(pgo.gamePath, path)
        assertEquals(mapOf(SourceId.SS to ScraperMedia.SLOTS.toSet()), complete)   // its one lookup carries every kind
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.SCREENSHOT, ArtSlot.BOX_2D, ArtSlot.WHEEL), options.map { it.slot }.toSet())
        assertTrue(options.all { it.source == SourceId.SS && it.gameId == "42" && it.thumb != null })
        assertEquals("https://m/pgo-box.png", options.single { it.slot == ArtSlot.BOX_2D }.url)
    }

    @Test fun androidWithoutAScreenshotStillRecordsOptions() = runTest {
        val rig = Rig(this)
        rig.http.on("jeuInfos", found("box-2D" to "https://m/pgo-box.png"))
        assertEquals(ItemStatus.NOT_FOUND, rig.run(listOf(pgo)).items.single().status)
        assertEquals(listOf(ArtSlot.BOX_2D), rig.options.single().second.map { it.slot })
    }

    @Test fun androidWideAsksSgdb() = runTest {
        val rig = Rig(this, sgdbKey = "K")
        val tetris = Scrape.androidGame("com.tetris.app/.Main", "Tetris", hasShot = true)
        (rig.store as FakeArtStore).files[tetris.fileName] = byteArrayOf(7)
        rig.http.on("jeuInfos", found("ss" to "https://m/t-ss.png"))
        rig.http.on("search/autocomplete/", Scrape.json(SgdbFixtures.autocomplete))
        rig.http.on("grids/game/", Scrape.json(SgdbFixtures.grids))
        rig.http.on("logos/game/", Scrape.json(SgdbFixtures.logos))
        rig.http.on("heroes/game/", Scrape.json(SgdbFixtures.heroes))
        rig.http.on("https://cdn2.", OK_PNG)
        rig.run(listOf(tetris), wide = true)
        assertTrue(rig.http.calls.any { it.contains("search/autocomplete/Tetris") })
        val (_, options, complete) = rig.options.single()
        assertEquals(
            mapOf(SourceId.SS to ScraperMedia.SLOTS.toSet(), SourceId.SGDB to setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO, ArtSlot.WHEEL)),
            complete,
        )
        // Each SteamGridDB kind in its own tab, as a ROM game's; logos and heroes too.
        assertEquals(
            setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO, ArtSlot.WHEEL),
            options.filter { it.source == SourceId.SGDB }.map { it.slot }.toSet(),
        )
        assertEquals(
            listOf("https://cdn2.steamgriddb.com/hero/60.png", "https://cdn2.steamgriddb.com/hero/61.png"),
            options.filter { it.slot == ArtSlot.HERO }.map { it.url },
        )
        assertEquals(
            listOf("https://cdn2.steamgriddb.com/grid/11.png", "https://cdn2.steamgriddb.com/grid/13.png"),
            options.filter { it.slot == ArtSlot.LANDSCAPE }.map { it.url },
        )
        assertTrue(options.any { it.source == SourceId.SS && it.slot == ArtSlot.SCREENSHOT })
        assertContentEquals(byteArrayOf(7), rig.files[tetris.fileName])                    // the screenshot is kept
        assertFalse(rig.store.heroShot(tetris.fileName))
        assertNotNull(rig.store.art(tetris.fileName, ArtSlot.LANDSCAPE))                  // the missing kinds written, as a ROM's
        assertNotNull(rig.store.art(tetris.fileName, ArtSlot.HERO))
        assertTrue(rig.http.calls.none { it.startsWith("https://m/") })
    }

    @Test fun androidOptionsReportedAsEachSourceAnswers() = runTest {
        val rig = Rig(this, sgdbKey = "K")
        val tetris = Scrape.androidGame("com.tetris.app/.Main", "Tetris")
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png", "box-2D" to "https://m/pgo-box.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.http.on("search/autocomplete/", Scrape.json(SgdbFixtures.autocomplete))
        rig.http.on("grids/game/", Scrape.json(SgdbFixtures.grids))
        rig.http.on("logos/game/", Scrape.json(SgdbFixtures.logos))
        rig.run(listOf(tetris), wide = true)
        assertEquals(2, rig.found.size)
        val (first, downloads) = rig.found.first()
        assertEquals(0, downloads)                                                         // before the screenshot's download
        assertTrue(first.all { it.source == SourceId.SS })
        assertTrue(rig.found.last().first.any { it.source == SourceId.SGDB })
        assertEquals(rig.options.single().second, rig.found.last().first)
        assertEquals(1, rig.http.count("https://m/pgo-ss.png"))
    }

    private fun sgFake() = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO, ArtSlot.WHEEL))

    @Test fun androidFetchAsksSgdbForTheMissingKindsIntoTheirOwnSlots() = runTest {
        val sg = sgFake().apply {
            offer(pgo.fileName, ArtSlot.SQUARE, "https://g/sq.png"); offer(pgo.fileName, ArtSlot.LANDSCAPE, "https://g/la.png")
            offer(pgo.fileName, ArtSlot.PORTRAIT, "https://g/po.png"); offer(pgo.fileName, ArtSlot.WHEEL, "https://g/wh.png")
            offer(pgo.fileName, ArtSlot.HERO, "https://g/he.png")
        }
        val rig = Rig(this, more = listOf(sg))
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png"))
        rig.http.on("https://", OK_PNG)
        val item = rig.run(listOf(pgo)).items.single()
        assertEquals(ItemStatus.DONE, item.status)
        assertEquals(listOf(pgo.fileName to ScrapeEngine.RIDE_ALONG.toSet()), sg.asked)   // no wheel outside Change art
        assertContentEquals(OK_PNG.body, rig.files[pgo.fileName])
        assertFalse(rig.store!!.heroShot(pgo.fileName))
        for (k in ScrapeEngine.RIDE_ALONG) assertNotNull(rig.store.art(pgo.fileName, k), "$k")
        assertNull(rig.store.art(pgo.fileName, ArtSlot.WHEEL))
        assertEquals(listOf(ArtCaps.of(ArtSlot.SCREENSHOT)) + ScrapeEngine.RIDE_ALONG.map { ArtCaps.of(it) }, rig.fitter.caps)
        assertTrue(rig.arts.isEmpty() && rig.written.isEmpty())                            // never the index or the home tree
    }

    @Test fun androidLandscapeWithNoScreenshotGoesToItsOwnSlotAndStandsIn() = runTest {
        val sg = sgFake().apply { offer(pgo.fileName, ArtSlot.LANDSCAPE, "https://g/la.png") }
        val rig = Rig(this, more = listOf(sg), infoFiles = MemoryPrivateFiles())
        rig.http.on("jeuInfos", found("box-2D" to "https://m/pgo-box.png"))
        rig.http.on("https://", OK_PNG)
        val item = rig.run(listOf(pgo)).items.single()
        assertEquals(ItemStatus.DONE, item.status)
        assertTrue(item.reason!!.contains(ScrapeEngine.NO_SCREENSHOT), item.reason)
        assertNull(rig.store!!.art(pgo.fileName, ArtSlot.SCREENSHOT))                    // never written as a hero screenshot
        assertFalse(rig.store.heroShot(pgo.fileName))
        assertNotNull(rig.store.art(pgo.fileName, ArtSlot.LANDSCAPE))
        // Its landscape stands in for the screenshot: the app has art now.
        val withLandscape = pgo.copy(art = ArtRefs(landscape = "l"), have = ArtHave.of(ArtRefs(landscape = "l")).copy(box = true))
        assertEquals(ItemStatus.SKIPPED, rig.run(listOf(withLandscape)).items.single().status)
    }

    @Test fun androidAppLackingOnlySgdbKindsAsksSgdbAloneAndRemembersItsNone() = runTest {
        val sg = sgFake().apply { offer(pgo.fileName, ArtSlot.SQUARE, "https://g/sq.png") }
        val rig = Rig(this, more = listOf(sg), infoFiles = MemoryPrivateFiles())
        val app = pgo.copy(have = ArtHave(box = true, screenshot = true))
        rig.files[app.fileName] = byteArrayOf(7); rig.others[app.fileName to ArtSlot.BOX_2D] = byteArrayOf(5)
        rig.http.on("https://", OK_PNG)
        val item = rig.run(listOf(app)).items.single()
        assertEquals(ItemStatus.DONE, item.status)
        assertTrue(rig.api.isEmpty())                                                       // no ScreenScraper request
        assertEquals(listOf(app.fileName to ScrapeEngine.RIDE_ALONG.toSet()), sg.asked)
        assertNotNull(rig.store!!.art(app.fileName, ArtSlot.SQUARE))
        assertContentEquals(byteArrayOf(7), rig.files[app.fileName])
        assertEquals(setOf(ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO), rig.engine.info!!.sgdbNone(app))
        assertNotNull((rig.store as FakeArtStore).infos["com.nianticlabs.pokemongo"])
        assertTrue(rig.infoFiles!!.files.keys.none { it.endsWith(".json") })
        // Its square shown now: the kinds SteamGridDB has none of are not asked for again.
        val again = rig.run(listOf(app.copy(art = ArtRefs(square = "s")))).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, again.status to again.reason)
        assertEquals(1, sg.asked.size)
    }

    @Test fun androidAppSgdbHasNothingForIsNotFoundOnceThenSkipped() = runTest {
        val sg = sgFake()
        val rig = Rig(this, more = listOf(sg), infoFiles = MemoryPrivateFiles())
        val app = pgo.copy(have = ArtHave(box = true, screenshot = true))
        rig.files[app.fileName] = byteArrayOf(7); rig.others[app.fileName to ArtSlot.BOX_2D] = byteArrayOf(5)
        assertEquals(ItemStatus.NOT_FOUND, rig.run(listOf(app)).items.single().status)
        assertEquals(ScrapeEngine.RIDE_ALONG.toSet(), rig.engine.info!!.sgdbNone(app))
        assertEquals(ItemStatus.SKIPPED, rig.run(listOf(app)).items.single().status)
        assertEquals(1, sg.asked.size)
    }

    @Test fun androidSgdbStopWaitsTheAppLackingOnlyItsKinds() = runTest {
        val sg = sgFake().apply { fail = { SourceStop("busy") } }
        val rig = Rig(this, more = listOf(sg), infoFiles = MemoryPrivateFiles())
        val app = pgo.copy(have = ArtHave(box = true, screenshot = true))
        rig.files[app.fileName] = byteArrayOf(7); rig.others[app.fileName to ArtSlot.BOX_2D] = byteArrayOf(5)
        val end = rig.run(listOf(app))
        assertEquals(JobPhase.PAUSED, end.phase)
        assertEquals(ItemStatus.WAITING, end.items.single().status)
        assertEquals(emptySet(), rig.engine.info!!.sgdbNone(app))
    }

    @Test fun androidSgdbKindsFollowTheirSwitchesAndPicks() = runTest {
        val sg = sgFake()
        val rig = Rig(this, more = listOf(sg), kinds = ArtExtras(square = false, portrait = false, hero = false))
        assertEquals(setOf(ArtSlot.LANDSCAPE), rig.engine.sgdbWants(pgo))
        assertEquals(emptySet(), rig.engine.sgdbWants(pgo, picks = setOf(ArtSlot.LANDSCAPE)))
        assertEquals(emptySet(), rig.engine.sgdbWants(pgo.copy(art = ArtRefs(landscape = "l"))))
        val app = pgo.copy(have = ArtHave(box = true, screenshot = true))
        rig.files[app.fileName] = byteArrayOf(7); rig.others[app.fileName to ArtSlot.BOX_2D] = byteArrayOf(5)
        rig.picks[app.gamePath] = setOf(ArtSlot.LANDSCAPE)                                  // deleted by the user: not filled
        assertEquals(ItemStatus.SKIPPED, rig.run(listOf(app)).items.single().status)
        assertTrue(sg.asked.isEmpty())
        sg.on = false
        assertEquals(emptySet(), rig.engine.sgdbWants(pgo))                                  // no key
        assertEquals(emptySet(), Rig(this, store = null, more = listOf(sgFake())).engine.sgdbWants(pgo))   // no store
    }

    @Test fun androidStoredHeroScreenshotStaysWhenLandscapeArrives() = runTest {
        val sg = sgFake().apply { offer(pgo.fileName, ArtSlot.LANDSCAPE, "https://g/la.png") }
        val rig = Rig(this, more = listOf(sg))
        val store = rig.store as FakeArtStore
        rig.files[pgo.fileName] = byteArrayOf(7); store.heroes += pgo.fileName
        val app = pgo.copy(have = ArtHave(box = true, screenshot = true, heroShot = true))
        rig.http.on("https://", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(app)).items.single().status)
        assertContentEquals(byteArrayOf(7), rig.files[pgo.fileName])
        assertTrue(store.heroShot(pgo.fileName))
        assertNotNull(store.art(pgo.fileName, ArtSlot.LANDSCAPE))
    }

    @Test fun androidWithSgdbOnlyStillFetchesItsKinds() = runTest {
        val sg = sgFake().apply { offer(pgo.fileName, ArtSlot.PORTRAIT, "https://g/po.png") }
        val rig = Rig(this, auth = ScraperAuth("", ""), more = listOf(sg))
        rig.http.on("https://", OK_PNG)
        assertEquals(listOf(SourceId.SGDB), rig.engine.sourcesFor(pgo).map { it.id })
        assertEquals(ItemStatus.PARTIAL, rig.run(listOf(pgo)).items.single().status)
        assertTrue(rig.api.isEmpty())
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.PORTRAIT))
        // Every kind switched off: SteamGridDB has nothing to fetch for the app.
        rig.kinds = ArtExtras(square = false, landscape = false, portrait = false, hero = false)
        assertTrue(rig.engine.sourcesFor(pgo).isEmpty())
    }

    @Test fun androidPickOfASgdbKindWritesItsSlotAndDeleteClearsIt() = runTest {
        val rig = Rig(this, mix = true)
        rig.files[pgo.fileName] = byteArrayOf(7)
        val option = ArtOption(ArtSlot.LANDSCAPE, "https://cdn2.steamgriddb.com/grid/11.png", SourceId.SGDB, "5247", "11")
        assertEquals(ArtRefs(), rig.engine.writePick(pgo, ArtSlot.LANDSCAPE, OK_PNG.body!!, option))
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.LANDSCAPE))
        assertFalse(rig.store.heroShot(pgo.fileName))
        assertEquals(listOf(ArtCaps.of(ArtSlot.LANDSCAPE)), rig.fitter.caps)
        assertTrue(rig.pixels.decoded.isEmpty())                                             // not a mix input
        assertEquals(1, rig.refreshed)
        assertEquals(ArtRefs(), rig.engine.deleteSlot(pgo, ArtSlot.LANDSCAPE))
        assertNull(rig.store.art(pgo.fileName, ArtSlot.LANDSCAPE))
        assertNotNull(rig.store.art(pgo.fileName, ArtSlot.SCREENSHOT))
    }

    @Test fun androidKindsResetDeletesOnlyThatKind() = runTest {
        val rig = Rig(this)
        rig.files[pgo.fileName] = byteArrayOf(1)
        rig.others[pgo.fileName to ArtSlot.LANDSCAPE] = byteArrayOf(2); rig.others[pgo.fileName to ArtSlot.SQUARE] = byteArrayOf(3)
        assertEquals(1, rig.engine.deleteAndroidArt(setOf(ArtSlot.LANDSCAPE), listOf(pgo.fileName)))
        assertNull(rig.store!!.art(pgo.fileName, ArtSlot.LANDSCAPE))
        assertNotNull(rig.store.art(pgo.fileName, ArtSlot.SQUARE))
        assertNotNull(rig.store.art(pgo.fileName, ArtSlot.SCREENSHOT))
    }

    @Test fun androidPickBox() = runTest {
        val rig = Rig(this)
        val option = ArtOption(ArtSlot.GRID, "https://cdn2.steamgriddb.com/grid/10.png", SourceId.SGDB, "5247", "10")
        assertEquals(ArtRefs(), rig.engine.writePick(pgo, ArtSlot.BOX_2D, OK_PNG.body!!, option))
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.BOX_2D))
        assertNull(rig.store.art(pgo.fileName, ArtSlot.SCREENSHOT))
        assertEquals(1, rig.refreshed)
        assertEquals(listOf(ArtCaps.of(ArtSlot.GRID)), rig.fitter.caps)
        assertTrue(rig.written.isEmpty())                                                  // never the home tree's log
    }

    @Test fun androidPickHeroGoesToItsOwnSlot() = runTest {
        val rig = Rig(this)
        val hero = ArtOption(ArtSlot.HERO, "https://cdn2.steamgriddb.com/hero/30.png", SourceId.SGDB, "5247", "30")
        assertNull(rig.engine.writePick(pgo, ArtSlot.SCREENSHOT, OK_PNG.body!!, hero))   // never the screenshot
        assertEquals(ArtRefs(), rig.engine.writePick(pgo, ArtSlot.HERO, OK_PNG.body, hero))
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.HERO))
        assertNull(rig.store.art(pgo.fileName, ArtSlot.SCREENSHOT))
        assertFalse(rig.store.heroShot(pgo.fileName))
        assertEquals(listOf(ArtCaps.of(ArtSlot.HERO)), rig.fitter.caps)
        val shot = ArtOption(ArtSlot.SCREENSHOT, "https://m/pgo-ss.png", SourceId.SS, "42")
        assertNotNull(rig.engine.writePick(pgo, ArtSlot.SCREENSHOT, OK_PNG.body, shot))
        assertFalse(rig.store.heroShot(pgo.fileName))
        assertNull(rig.engine.writePick(pgo, ArtSlot.MIX, OK_PNG.body, ArtOption(ArtSlot.MIX, "https://m/mix.png", SourceId.SS)))
    }

    @Test fun androidPickedShotNotRefetched() = runTest {
        val rig = Rig(this)
        rig.files[pgo.fileName] = byteArrayOf(7)
        rig.picks[pgo.gamePath] = setOf(ArtSlot.SCREENSHOT)
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png", "box-2D" to "https://m/pgo-box.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(pgo), replace = true)
        assertContentEquals(byteArrayOf(7), rig.files[pgo.fileName])
        assertEquals(listOf("https://m/pgo-box.png"), rig.http.calls.filter { it.startsWith("https://m/") })   // its box only
        assertEquals(setOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_2D), rig.options.single().second.map { it.slot }.toSet())
    }

    @Test fun androidResetDeletesEveryPicture() = runTest {
        val rig = Rig(this)
        val store = rig.store as FakeArtStore
        rig.files[pgo.fileName] = byteArrayOf(1); store.others[pgo.fileName to ArtSlot.WHEEL] = byteArrayOf(2); store.heroes += pgo.fileName
        assertEquals(2, rig.engine.deleteAndroidArt())
        assertNull(store.art(pgo.fileName, ArtSlot.WHEEL))
        assertFalse(store.heroShot(pgo.fileName))
        assertEquals(1, rig.refreshed)
    }

    @Test fun androidResetDeletesTheMixToo() = runTest {
        val rig = Rig(this)
        val store = rig.store as FakeArtStore
        rig.files[pgo.fileName] = byteArrayOf(1); store.others[pgo.fileName to ArtSlot.WHEEL] = byteArrayOf(2); store.heroes += pgo.fileName
        store.others[pgo.fileName to ArtSlot.MIX] = byteArrayOf(3)
        assertEquals(3, rig.engine.deleteAndroidArt())
        assertNull(store.art(pgo.fileName, ArtSlot.WHEEL))
        assertNull(store.art(pgo.fileName, ArtSlot.MIX))
        assertFalse(store.heroShot(pgo.fileName))
        assertEquals(1, rig.refreshed)
    }

    @Test fun androidFetchBuildsAMixWhenMixIsOn() = runTest {
        val rig = Rig(this, mix = true)
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo)).items.single().status)
        assertContentEquals(OK_PNG.body, rig.files[pgo.fileName])
        assertContentEquals(FakePixels.MIX_WEBP, rig.others[pgo.fileName to ArtSlot.MIX])
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.MIX))
        assertEquals(listOf(OK_PNG.body!!.toList()), rig.pixels.decoded.map { it.toList() })   // made from the stored screenshot
        assertEquals(1, rig.refreshed)                                                        // the console rebuilt once
        assertTrue(rig.arts.isEmpty() && rig.written.isEmpty())                              // never the index or the home tree
    }

    @Test fun androidMixOffBuildsNone() = runTest {
        val rig = Rig(this, infoFiles = MemoryPrivateFiles())
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo)).items.single().status)
        assertTrue(pgo.fileName in rig.files)
        assertNull(rig.store!!.art(pgo.fileName, ArtSlot.MIX))
        assertTrue(rig.pixels.decoded.isEmpty())
        // A stored screenshot without a mix has art while Mix is off (ScreenScraper had no box: remembered).
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, rig.run(listOf(pgo)).items.single().let { it.status to it.reason })
    }

    @Test fun androidGameWithArtButNoMixGetsOneWithoutARequest() = runTest {
        val rig = Rig(this, mix = true)
        rig.files[pgo.fileName] = byteArrayOf(7); rig.others[pgo.fileName to ArtSlot.BOX_2D] = byteArrayOf(5)
        val item = rig.run(listOf(pgo)).items.single()
        assertEquals(ItemStatus.DONE to null, item.status to item.reason)
        assertEquals(0, rig.http.calls.size)                                                   // built locally: no request
        assertContentEquals(FakePixels.MIX_WEBP, rig.others[pgo.fileName to ArtSlot.MIX])
        assertEquals(1, rig.refreshed)
        assertEquals(ItemStatus.SKIPPED, rig.run(listOf(pgo)).items.single().status)            // now it has art

        // ScreenScraper stopped for the job: the mix is still built locally.
        val other = Rig(this, mix = true)
        other.files[pgo.fileName] = byteArrayOf(7); other.others[pgo.fileName to ArtSlot.BOX_2D] = byteArrayOf(5)
        val ss = other.engine.sources.first().id
        val end = other.engine.run(ScrapeState(items = listOf(Scrape.item(pgo)), notes = mapOf(ss to "stopped")), { pgo }) {}
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(ItemStatus.DONE, end.items.single().status)
        assertEquals(0, other.http.calls.size)
        assertNotNull(other.store!!.art(pgo.fileName, ArtSlot.MIX))
    }

    @Test fun androidMixIsBuiltWithoutScreenScraper() = runTest {
        // A build without ScreenScraper (no dev credentials): no source for the game, yet its mix is made from its art.
        val rig = Rig(this, mix = true, auth = ScraperAuth("", ""))
        assertTrue(rig.engine.sourcesFor(pgo).isEmpty())
        rig.files[pgo.fileName] = byteArrayOf(7)
        val end = rig.run(listOf(pgo))
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(ItemStatus.DONE to null, end.items.single().let { it.status to it.reason })
        assertEquals(0, rig.http.calls.size)
        assertContentEquals(FakePixels.MIX_WEBP, rig.others[pgo.fileName to ArtSlot.MIX])
        assertEquals(1, rig.refreshed)
        // With Mix off there is nothing to build: still no source.
        val off = Rig(this, auth = ScraperAuth("", ""))
        off.files[pgo.fileName] = byteArrayOf(7)
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.NO_SOURCE, off.run(listOf(pgo)).items.single().let { it.status to it.reason })
    }

    @Test fun androidPickOfABoxRebuildsTheMix() = runTest {
        val rig = Rig(this, mix = true)
        rig.files[pgo.fileName] = byteArrayOf(7)
        rig.others[pgo.fileName to ArtSlot.MIX] = byteArrayOf(9)
        val option = ArtOption(ArtSlot.GRID, "https://cdn2.steamgriddb.com/grid/10.png", SourceId.SGDB, "5247", "10")
        assertEquals(ArtRefs(), rig.engine.writePick(pgo, ArtSlot.BOX_2D, OK_PNG.body!!, option))
        assertContentEquals(FakePixels.MIX_WEBP, rig.others[pgo.fileName to ArtSlot.MIX])        // built again
        assertEquals(listOf(listOf<Byte>(7), OK_PNG.body.toList()), rig.pixels.decoded.map { it.toList() })   // the screenshot and the new box
        assertEquals(1, rig.refreshed)

        rig.mix = false
        rig.others[pgo.fileName to ArtSlot.MIX] = byteArrayOf(9)
        assertNotNull(rig.engine.writePick(pgo, ArtSlot.BOX_2D, OK_PNG.body, option))
        assertContentEquals(byteArrayOf(9), rig.others[pgo.fileName to ArtSlot.MIX])          // Mix off: left as it is
    }

    @Test fun androidHeroScreenshotIsLeftOutOfTheMix() = runTest {
        val rig = Rig(this, mix = true)
        val store = rig.store as FakeArtStore
        rig.files[pgo.fileName] = byteArrayOf(7); store.heroes += pgo.fileName
        rig.others[pgo.fileName to ArtSlot.BOX_2D] = byteArrayOf(5)
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo)).items.single().status)
        assertEquals(listOf(listOf<Byte>(5)), rig.pixels.decoded.map { it.toList() })          // the box only
        assertNotNull(store.art(pgo.fileName, ArtSlot.MIX))

        // A hero with nothing else is no mix input: the game has art.
        val lone = Rig(this, mix = true, infoFiles = MemoryPrivateFiles())
        lone.files[pgo.fileName] = byteArrayOf(7); (lone.store as FakeArtStore).heroes += pgo.fileName
        lone.engine.info!!.updateSgdbNone(pgo, add = setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D))   // no box to be had
        assertEquals(ItemStatus.SKIPPED, lone.run(listOf(pgo)).items.single().status)
        assertTrue(lone.pixels.decoded.isEmpty())
    }

    @Test fun androidOptionsNeverIncludeAMix() = runTest {
        val rig = Rig(this, mix = true)
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png", "mixrbv2" to "https://m/pgo-mix.png", "mixrbv1" to "https://m/pgo-mix1.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(pgo))
        val options = rig.options.single().second
        assertTrue(options.isNotEmpty())
        assertTrue(options.none { it.slot == ArtSlot.MIX }, "$options")
        assertTrue(rig.http.calls.none { it.contains("pgo-mix") })                               // never downloaded
    }

    /** Only the box kinds' switches: SteamGridDB's own kinds off, so it is asked for nothing but its logos. */
    private val boxKinds = ArtExtras(box2d = true, wheel = true, square = false, landscape = false, portrait = false, hero = false)

    @Test fun androidFetchWritesEveryKindSwitchedOnFromOneScreenScraperAnswer() = runTest {
        val sg = sgFake().apply { offer(pgo.fileName, ArtSlot.WHEEL, "https://g/wh.png") }
        val rig = Rig(this, more = listOf(sg), kinds = boxKinds, mix = true)
        rig.http.on("jeuInfos", found("ss" to "https://m/ss.png", "box-3D" to "https://m/3d.png", "box-2D" to "https://m/2d.png", "wheel" to "https://m/wh.png"))
        rig.http.on("https://", OK_PNG)
        val item = rig.run(listOf(pgo)).items.single()
        assertEquals(ItemStatus.DONE, item.status)
        assertEquals(1, rig.api.size)                                                         // one lookup, every kind in it
        assertTrue(sg.asked.isEmpty())                                                        // ScreenScraper had the wheel: no logos
        assertContentEquals(OK_PNG.body, rig.files[pgo.fileName])
        for (k in listOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL)) assertNotNull(rig.store!!.art(pgo.fileName, k), "$k")
        assertEquals(
            listOf("https://m/3d.png", "https://m/2d.png", "https://m/wh.png", "https://m/ss.png"),
            rig.http.calls.filter { it.startsWith("https://m/") },
        )
        // The mix once, from the screenshot, the 3D box and the wheel.
        assertContentEquals(FakePixels.MIX_WEBP, rig.others[pgo.fileName to ArtSlot.MIX])
        assertEquals(3, rig.pixels.decoded.size)
        assertEquals(1, rig.refreshed)
        assertTrue(rig.arts.isEmpty() && rig.written.isEmpty())                               // the art store, never the index
        assertEquals(ItemStatus.SKIPPED, rig.run(listOf(pgo)).items.single().status)          // nothing lacked now
        assertEquals(1, rig.api.size)
    }

    @Test fun androidWheelComesFromSteamGridDbLogosOnlyWhenScreenScraperHasNone() = runTest {
        val sg = sgFake().apply { offer(pgo.fileName, ArtSlot.WHEEL, "https://g/wh.png") }
        val rig = Rig(this, more = listOf(sg), kinds = boxKinds.copy(box2d = false))
        rig.http.on("jeuInfos", found("ss" to "https://m/ss.png", "box-2D" to "https://m/2d.png"))
        rig.http.on("https://", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo)).items.single().status)
        assertEquals(1, rig.api.size)
        assertEquals(listOf(pgo.fileName to setOf(ArtSlot.WHEEL)), sg.asked)
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.WHEEL))
        assertNotNull(rig.store.art(pgo.fileName, ArtSlot.BOX_2D))                          // its box: no 3D one, so the 2D one
        assertNull(rig.store.art(pgo.fileName, ArtSlot.BOX_3D))
    }

    @Test fun androidKindsSwitchedOffAreNotWritten() = runTest {
        val sg = sgFake().apply { offer(pgo.fileName, ArtSlot.WHEEL, "https://g/wh.png") }
        val rig = Rig(this, more = listOf(sg), kinds = boxKinds.copy(box2d = false, wheel = false, square = true))
        rig.http.on("jeuInfos", found("ss" to "https://m/ss.png", "box-3D" to "https://m/3d.png", "box-2D" to "https://m/2d.png", "wheel" to "https://m/wh.png"))
        rig.http.on("https://", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo)).items.single().status)
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.BOX_3D))                        // the box is always fetched, as a ROM's
        assertNull(rig.store.art(pgo.fileName, ArtSlot.BOX_2D))
        assertNull(rig.store.art(pgo.fileName, ArtSlot.WHEEL))
        assertEquals(listOf(pgo.fileName to setOf(ArtSlot.SQUARE)), sg.asked)                // never its logos
        assertTrue(rig.http.calls.none { it.contains("2d.png") || it.contains("wh.png") })
    }

    @Test fun androidKindsNoSourceHasAreRememberedAndNotAskedAgain() = runTest {
        val sg = sgFake()
        val rig = Rig(this, more = listOf(sg), kinds = boxKinds, infoFiles = MemoryPrivateFiles())
        rig.files[pgo.fileName] = byteArrayOf(7)
        val app = pgo.copy(have = ArtHave(box = true, screenshot = true))
        rig.http.on("jeuInfos", found("ss" to "https://m/ss.png"))
        assertTrue(rig.engine.androidWants(app).containsAll(ScrapeEngine.ANDROID_SS_KINDS))
        rig.run(listOf(app))
        assertEquals(1, rig.api.size)
        assertEquals(listOf(app.fileName to setOf(ArtSlot.WHEEL)), sg.asked)
        assertEquals(ScrapeEngine.ANDROID_SS_KINDS.toSet(), rig.engine.info!!.sgdbNone(app))
        assertContentEquals(byteArrayOf(7), rig.files[app.fileName])                          // its screenshot kept
        val again = rig.run(listOf(app)).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, again.status to again.reason)
        assertEquals(1, rig.api.size)
        assertEquals(1, sg.asked.size)
        assertEquals(emptySet(), rig.engine.androidWants(app, none = rig.engine.info.sgdbNone(app)))
    }

    @Test fun androidWheelIsNotRememberedWhileSteamGridDbIsUnasked() = runTest {
        val sg = sgFake().apply { fail = { SourceStop("busy") } }
        val rig = Rig(this, more = listOf(sg), kinds = boxKinds.copy(box2d = false), infoFiles = MemoryPrivateFiles())
        rig.files[pgo.fileName] = byteArrayOf(7)
        rig.http.on("jeuInfos", found("ss" to "https://m/ss.png"))
        rig.run(listOf(pgo.copy(have = ArtHave(box = true, screenshot = true))))
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D), rig.engine.info!!.sgdbNone(pgo))   // the boxes only: logos not asked
    }

    @Test fun androidWheelSteamGridDbHasNoneOfIsRememberedWithoutScreenScraper() = runTest {
        val sg = sgFake()
        val rig = Rig(this, auth = ScraperAuth("", ""), more = listOf(sg), kinds = boxKinds.copy(box2d = false), infoFiles = MemoryPrivateFiles())
        rig.files[pgo.fileName] = byteArrayOf(7)
        val app = pgo.copy(have = ArtHave(box = true, screenshot = true))
        assertEquals(setOf(ArtSlot.WHEEL), rig.engine.androidWants(app))
        rig.run(listOf(app))
        assertEquals(listOf(app.fileName to setOf(ArtSlot.WHEEL)), sg.asked)
        assertEquals(setOf(ArtSlot.WHEEL), rig.engine.info!!.sgdbNone(app))
        assertEquals(ItemStatus.SKIPPED, rig.run(listOf(app)).items.single().status)
        assertEquals(1, sg.asked.size)
    }

    @Test fun androidScreenScraperAnswerThatCouldNotBeReadIsNoListAndNoNone() = runTest {
        val rig = Rig(this, kinds = boxKinds.copy(wheel = false, box2d = false), infoFiles = MemoryPrivateFiles())
        rig.files[pgo.fileName] = byteArrayOf(7)
        val app = pgo.copy(have = ArtHave(box = true, screenshot = true))
        rig.http.on("jeuRecherche", HttpResult(200, "<html>busy</html>".encodeToByteArray()))
        rig.run(listOf(app))
        assertEquals(3, rig.api.size)
        assertEquals(emptySet(), rig.engine.info!!.sgdbNone(app))
        assertTrue(rig.options.none { SourceId.SS in it.third }, "${rig.options}")
        // Asked again next time, and a readable miss is then remembered.
        rig.http.set("jeuRecherche", Scrape.json("""{"response":{"jeux":[{}]}}"""))
        rig.run(listOf(app))
        assertEquals(6, rig.api.size)
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D), rig.engine.info.sgdbNone(app))
        assertEquals(setOf(SourceId.SS), rig.options.last().third.keys)
    }

    @Test fun androidAppWithoutAScreenshotAndNoSourceForItIsNoSourceNotHasArt() = runTest {
        val sg = sgFake()
        val rig = Rig(this, auth = ScraperAuth("", ""), more = listOf(sg), kinds = ArtExtras(landscape = false, portrait = false, hero = false))
        rig.others[pgo.fileName to ArtSlot.SQUARE] = byteArrayOf(5)
        val item = rig.run(listOf(pgo)).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.NO_SOURCE, item.status to item.reason)
        assertTrue(sg.asked.isEmpty())
    }

    @Test fun androidScreenScraperAskedOnlyForABoxItHasNoneOfIsNotFound() = runTest {
        val rig = Rig(this, kinds = boxKinds.copy(wheel = false, box2d = false))
        rig.files[pgo.fileName] = byteArrayOf(7)
        rig.http.on("jeuInfos", found("ss" to "https://m/ss.png"))
        val item = rig.run(listOf(pgo.copy(have = ArtHave(box = true, screenshot = true)))).items.single()
        assertEquals(ItemStatus.NOT_FOUND, item.status)
        assertTrue(rig.http.calls.none { it.startsWith("https://m/") })
    }

    @Test fun androidReplaceWritingOnlyThe2dBoxRemovesTheOld3dBox() = runTest {
        val rig = Rig(this, kinds = boxKinds.copy(wheel = false, box2d = false))
        rig.files[pgo.fileName] = byteArrayOf(7)
        rig.others[pgo.fileName to ArtSlot.BOX_3D] = byteArrayOf(3)
        rig.http.on("jeuInfos", found("ss" to "https://m/ss.png", "box-2D" to "https://m/2d.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo), replace = true).items.single().status)
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.BOX_2D))
        assertNull(rig.store.art(pgo.fileName, ArtSlot.BOX_3D))
        // One the user put there by hand stays.
        rig.others[pgo.fileName to ArtSlot.BOX_3D] = byteArrayOf(3)
        (rig.store as FakeArtStore).handPlaced += pgo.fileName to ArtSlot.BOX_3D
        rig.run(listOf(pgo), replace = true)
        assertNotNull(rig.store.art(pgo.fileName, ArtSlot.BOX_3D))
    }

    @Test fun androidFetchedBoxRebuildsTheMixFromIt() = runTest {
        val rig = Rig(this, mix = true)
        rig.files[pgo.fileName] = byteArrayOf(7)
        rig.others[pgo.fileName to ArtSlot.MIX] = byteArrayOf(9)                              // made from the screenshot alone
        rig.http.on("jeuInfos", found("ss" to "https://m/ss.png", "box-2D" to "https://m/2d.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo.copy(have = ArtHave(box = true, screenshot = true)))).items.single().status)
        assertEquals(listOf("https://m/2d.png"), rig.http.calls.filter { it.startsWith("https://m/") })   // the screenshot stays
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.BOX_2D))
        assertContentEquals(FakePixels.MIX_WEBP, rig.others[pgo.fileName to ArtSlot.MIX])
        assertEquals(listOf(listOf<Byte>(7), OK_PNG.body!!.toList()), rig.pixels.decoded.map { it.toList() })
        assertEquals(1, rig.refreshed)
    }

    @Test fun androidPickOrReplaceOfTheBoxes() = runTest {
        val rig = Rig(this, kinds = boxKinds.copy(wheel = false))
        rig.files[pgo.fileName] = byteArrayOf(7)
        // Its 2D box deleted by the user: a 3D one is still wanted, until ScreenScraper had none.
        assertEquals(setOf(ArtSlot.BOX_3D), rig.engine.androidWants(pgo, picks = setOf(ArtSlot.BOX_2D)))
        assertEquals(emptySet(), rig.engine.androidWants(pgo, none = setOf(ArtSlot.BOX_3D), picks = setOf(ArtSlot.BOX_2D)))
        rig.picks[pgo.gamePath] = setOf(ArtSlot.BOX_2D, ArtSlot.BOX_3D)                      // both deleted: none wanted
        assertEquals(ItemStatus.SKIPPED, rig.run(listOf(pgo.copy(have = ArtHave(box = true, screenshot = true)))).items.single().status)
        assertTrue(rig.api.isEmpty())
        // A 3D box can be picked and deleted as a ROM's.
        assertEquals(ArtRefs(), rig.engine.writePick(pgo, ArtSlot.BOX_3D, OK_PNG.body!!, ArtOption(ArtSlot.BOX_3D, "https://m/3d.png", SourceId.SS)))
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.BOX_3D))
        assertEquals(ArtRefs(), rig.engine.deleteSlot(pgo, ArtSlot.BOX_3D))
        assertNull(rig.store.art(pgo.fileName, ArtSlot.BOX_3D))
    }

    @Test fun searchResponsesParse() {
        val games = ScraperResponse.parseSearch(200, """{"response":{"jeux":[{},{"noms":[{"region":"ss","text":"A"},{"region":"us","text":"B"}],"medias":[{"type":"ss","region":"wor","url":"u"}]}]}}""")
        assertEquals(listOf(listOf("B", "A")), games.map { it.names })   // us before ScreenScraper's own
        assertEquals(listOf(SsMedia("ss", "wor", "u")), games.single().medias)
        assertTrue(ScraperResponse.parseSearch(404, "Erreur").isEmpty())
        assertTrue(ScraperResponse.parseSearch(200, ScraperFixtures.TRUNCATED).isEmpty())
    }
}
