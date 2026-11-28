package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.scraper.Scrape.OK_PNG
import com.nxredux.mobile.scraper.Scrape.found
import com.nxredux.mobile.scraper.Scrape.search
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

/** Tools -> Artwork for the Android games console: lookup by label, then search; only `ss`, written to the art store. */
class AndroidScrapeTest {
    private class Rig(scope: TestScope, val store: AndroidArtStore? = FakeArtStore(), sgdbKey: String? = null, var mix: Boolean = false, auth: ScraperAuth = ScraperAuth("DEV", "DEVPW")) {
        val http = FakeHttp().apply { clock = { scope.testScheduler.currentTime } }
        val options = mutableListOf<Triple<String, List<ArtOption>, Boolean>>()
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
            more = listOfNotNull(sgdbKey?.let { k -> SteamGridDbSource(http, { k }, { scope.testScheduler.currentTime }) { delay(it) } }),
            onOptions = { p, o, w -> options += Triple(p, o, w) }, picked = { picks[it].orEmpty() },
            extras = { ArtExtras(mix = mix) }, pixels = pixels,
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
        rig.files[pgo.fileName] = byteArrayOf(7)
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
        assertTrue(store.others.isEmpty())                                                // only the screenshot is written
        assertEquals(listOf("https://m/pgo-ss.png"), rig.http.calls.filter { it.startsWith("https://m/") })
        val (path, options, wide) = rig.options.single()
        assertEquals(pgo.gamePath, path)
        assertEquals(false, wide)
        assertEquals(setOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_2D, ArtSlot.BOX_3D, ArtSlot.WHEEL), options.map { it.slot }.toSet())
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
        rig.http.on("heroes/game/", Scrape.json(SgdbFixtures.heroes))
        rig.http.on("logos/game/", Scrape.json(SgdbFixtures.logos))
        rig.run(listOf(tetris), wide = true)
        assertTrue(rig.http.calls.any { it.contains("search/autocomplete/Tetris") })
        val (_, options, wide) = rig.options.single()
        assertEquals(true, wide)
        assertEquals(setOf(ArtSlot.GRID, ArtSlot.HERO, ArtSlot.WHEEL), options.filter { it.source == SourceId.SGDB }.map { it.slot }.toSet())
        assertTrue(options.any { it.source == SourceId.SS && it.slot == ArtSlot.SCREENSHOT })
        assertContentEquals(byteArrayOf(7), rig.files[tetris.fileName])                    // the wide pass writes nothing
        assertTrue(rig.http.calls.none { it.startsWith("https://m/") || it.startsWith("https://cdn2.") })
    }

    @Test fun androidOptionsReportedAsEachSourceAnswers() = runTest {
        val rig = Rig(this, sgdbKey = "K")
        val tetris = Scrape.androidGame("com.tetris.app/.Main", "Tetris")
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png", "box-2D" to "https://m/pgo-box.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.http.on("search/autocomplete/", Scrape.json(SgdbFixtures.autocomplete))
        rig.http.on("grids/game/", Scrape.json(SgdbFixtures.grids))
        rig.http.on("heroes/game/", Scrape.json(SgdbFixtures.heroes))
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

    @Test fun androidBulkFetchNeverAsksSgdb() = runTest {
        val rig = Rig(this, sgdbKey = "K")
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(pgo))
        assertTrue(rig.http.calls.none { it.startsWith(Sgdb.API) })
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

    @Test fun androidPickHeroMarksTheScreenshot() = runTest {
        val rig = Rig(this)
        val hero = ArtOption(ArtSlot.HERO, "https://cdn2.steamgriddb.com/hero/30.png", SourceId.SGDB, "5247", "30")
        assertEquals(ArtRefs(), rig.engine.writePick(pgo, ArtSlot.SCREENSHOT, OK_PNG.body!!, hero))
        assertTrue(rig.store!!.heroShot(pgo.fileName))
        val shot = ArtOption(ArtSlot.SCREENSHOT, "https://m/pgo-ss.png", SourceId.SS, "42")
        assertNotNull(rig.engine.writePick(pgo, ArtSlot.SCREENSHOT, OK_PNG.body!!, shot))
        assertFalse(rig.store.heroShot(pgo.fileName))
    }

    @Test fun androidPickBox3d() = runTest {
        val rig = Rig(this)
        assertEquals(ArtRefs(), rig.engine.writePick(pgo, ArtSlot.BOX_3D, OK_PNG.body!!, ArtOption(ArtSlot.BOX_3D, "https://m/3d.png", SourceId.SS)))
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.BOX_3D))
        assertNull(rig.store.art(pgo.fileName, ArtSlot.BOX_2D))
        assertEquals(1, rig.refreshed)
    }

    @Test fun androidMixPrefers3dBox() = runTest {
        val rig = Rig(this, mix = true)
        rig.files[pgo.fileName] = byteArrayOf(7)
        rig.others[pgo.fileName to ArtSlot.BOX_2D] = byteArrayOf(2)
        rig.others[pgo.fileName to ArtSlot.BOX_3D] = byteArrayOf(3)
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo)).items.single().status)
        assertContentEquals(FakePixels.MIX_PNG, rig.others[pgo.fileName to ArtSlot.MIX])
        assertEquals(listOf(listOf<Byte>(7), listOf<Byte>(3)), rig.pixels.decoded.map { it.toList() })   // the 3D box, not the 2D one
    }

    @Test fun androidFetchedMixIsNeverRebuilt() = runTest {
        val rig = Rig(this, mix = true)
        rig.files[pgo.fileName] = byteArrayOf(7)
        val mix = ArtOption(ArtSlot.MIX, "https://m/pgo-mix.png", SourceId.SS, "42")
        assertNotNull(rig.engine.writePick(pgo, ArtSlot.MIX, OK_PNG.body!!, mix))
        assertTrue(rig.store!!.fetchedMix(pgo.fileName))
        val stored = rig.others[pgo.fileName to ArtSlot.MIX]!!.toList()
        val decodedByPick = rig.pixels.decoded.size                                                // the pick's own fit
        val shot = ArtOption(ArtSlot.SCREENSHOT, "https://m/pgo-ss.png", SourceId.SS, "42")
        assertNotNull(rig.engine.writePick(pgo, ArtSlot.SCREENSHOT, OK_PNG.body!!, shot))
        assertEquals(stored, rig.others[pgo.fileName to ArtSlot.MIX]!!.toList())
        assertEquals(decodedByPick, rig.pixels.decoded.size)
        assertEquals(ItemStatus.SKIPPED, rig.run(listOf(pgo)).items.single().status)
    }

    @Test fun androidOldMixStillRebuilt() = runTest {
        val rig = Rig(this, mix = true)
        rig.files[pgo.fileName] = byteArrayOf(7)
        rig.others[pgo.fileName to ArtSlot.MIX] = byteArrayOf(9)                                  // stored without the mark
        assertFalse(rig.store!!.fetchedMix(pgo.fileName))
        val option = ArtOption(ArtSlot.GRID, "https://cdn2.steamgriddb.com/grid/10.png", SourceId.SGDB, "5247", "10")
        assertNotNull(rig.engine.writePick(pgo, ArtSlot.BOX_2D, OK_PNG.body!!, option))
        assertContentEquals(FakePixels.MIX_PNG, rig.others[pgo.fileName to ArtSlot.MIX])
        assertFalse(rig.store.fetchedMix(pgo.fileName))
    }

    @Test fun androidOptionsIncludeA3dBoxWhenOffered() = runTest {
        val rig = Rig(this)
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png", "box-3D" to "https://m/pgo-3d.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(pgo))
        assertEquals("https://m/pgo-3d.png", rig.options.single().second.single { it.slot == ArtSlot.BOX_3D }.url)
        assertTrue(rig.http.calls.none { it.contains("pgo-3d") })                                  // offered, not downloaded
    }

    @Test fun androidPickedShotNotRefetched() = runTest {
        val rig = Rig(this)
        rig.files[pgo.fileName] = byteArrayOf(7)
        rig.picks[pgo.gamePath] = setOf(ArtSlot.SCREENSHOT)
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png", "box-2D" to "https://m/pgo-box.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(pgo), replace = true)
        assertContentEquals(byteArrayOf(7), rig.files[pgo.fileName])
        assertTrue(rig.http.calls.none { it.startsWith("https://m/") })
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
        assertContentEquals(FakePixels.MIX_PNG, rig.others[pgo.fileName to ArtSlot.MIX])
        assertNotNull(rig.store!!.art(pgo.fileName, ArtSlot.MIX))
        assertEquals(listOf(OK_PNG.body!!.toList()), rig.pixels.decoded.map { it.toList() })   // made from the stored screenshot
        assertEquals(1, rig.refreshed)                                                        // the console rebuilt once
        assertTrue(rig.arts.isEmpty() && rig.written.isEmpty())                              // never the index or the home tree
    }

    @Test fun androidMixOffBuildsNone() = runTest {
        val rig = Rig(this)
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(pgo)).items.single().status)
        assertTrue(pgo.fileName in rig.files)
        assertNull(rig.store!!.art(pgo.fileName, ArtSlot.MIX))
        assertTrue(rig.pixels.decoded.isEmpty())
        // A stored screenshot without a mix has art while Mix is off.
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, rig.run(listOf(pgo)).items.single().let { it.status to it.reason })
    }

    @Test fun androidGameWithArtButNoMixGetsOneWithoutARequest() = runTest {
        val rig = Rig(this, mix = true)
        rig.files[pgo.fileName] = byteArrayOf(7)
        val item = rig.run(listOf(pgo)).items.single()
        assertEquals(ItemStatus.DONE to null, item.status to item.reason)
        assertEquals(0, rig.http.calls.size)                                                   // built locally: no request
        assertContentEquals(FakePixels.MIX_PNG, rig.others[pgo.fileName to ArtSlot.MIX])
        assertEquals(1, rig.refreshed)
        assertEquals(ItemStatus.SKIPPED, rig.run(listOf(pgo)).items.single().status)            // now it has art

        // ScreenScraper stopped for the job: the mix is still built locally.
        val other = Rig(this, mix = true)
        other.files[pgo.fileName] = byteArrayOf(7)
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
        assertContentEquals(FakePixels.MIX_PNG, rig.others[pgo.fileName to ArtSlot.MIX])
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
        assertContentEquals(FakePixels.MIX_PNG, rig.others[pgo.fileName to ArtSlot.MIX])        // built again
        assertEquals(listOf(listOf<Byte>(7), OK_PNG.body!!.toList()), rig.pixels.decoded.map { it.toList() })   // the screenshot and the new box
        assertEquals(1, rig.refreshed)

        rig.mix = false
        rig.others[pgo.fileName to ArtSlot.MIX] = byteArrayOf(9)
        assertNotNull(rig.engine.writePick(pgo, ArtSlot.BOX_2D, OK_PNG.body!!, option))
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
        val lone = Rig(this, mix = true)
        lone.files[pgo.fileName] = byteArrayOf(7); (lone.store as FakeArtStore).heroes += pgo.fileName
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

    @Test fun searchResponsesParse() {
        val games = ScraperResponse.parseSearch(200, """{"response":{"jeux":[{},{"noms":[{"region":"ss","text":"A"},{"region":"us","text":"B"}],"medias":[{"type":"ss","region":"wor","url":"u"}]}]}}""")
        assertEquals(listOf(listOf("A", "B")), games.map { it.names })
        assertEquals(listOf(SsMedia("ss", "wor", "u")), games.single().medias)
        assertTrue(ScraperResponse.parseSearch(404, "Erreur").isEmpty())
        assertTrue(ScraperResponse.parseSearch(200, ScraperFixtures.TRUNCATED).isEmpty())
    }
}
