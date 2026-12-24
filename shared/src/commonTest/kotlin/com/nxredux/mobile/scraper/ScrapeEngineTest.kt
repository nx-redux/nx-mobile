package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.Scrape.OK_PNG
import com.nxredux.mobile.scraper.Scrape.found
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.PrivateFiles
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScrapeEngineTest {
    private class Rig(
        scope: TestScope, val fs: FakeRomsSource = Scrape.homeTree(), val hasher: FakeHasher = FakeHasher(), more: List<ArtSource> = emptyList(),
        logged: MutableSet<String> = mutableSetOf(), picked: Set<ArtSlot> = emptySet(),
        pickedBy: suspend (String) -> Set<ArtSlot> = { picked }, var extras: ArtExtras = ArtExtras(),
        source: RomsSource = fs, infoFiles: PrivateFiles? = null, home: ContentRef = Scrape.home,
    ) {
        val options = mutableListOf<Triple<String, List<ArtOption>, Map<String, Set<ArtSlot>>>>()
        /** Each early report ([ScrapeEngine.run]'s found) with the full-size downloads made by then. */
        val found = mutableListOf<Triple<String, List<ArtOption>, Int>>()
        val http = FakeHttp().apply { clock = { scope.testScheduler.currentTime } }
        var auth = ScraperAuth("DEV", "DEVPW")
        val arts = mutableListOf<Pair<String, ArtRefs>>()
        val written = mutableListOf<Pair<String, ArtOrigin?>>()
        val fitter = FakeFitter()
        val log = FakeLoggedArt(logged)
        val engine = ssEngine(
            http, fitter, hasher, source, home, { auth }, { scope.testScheduler.currentTime }, { delay(it) },
            onArt = { p, a -> arts += p to a }, onWritten = { written += it }, more = more, logged = log,
            onOptions = { p, o, w -> options += Triple(p, o, w) }, picked = pickedBy, extras = { extras }, infoFiles = infoFiles,
        )

        suspend fun run(games: List<LibraryGameRef>, start: ScrapeState = ScrapeState(items = games.map { Scrape.item(it) }), replace: Boolean = false, wide: Boolean = false) =
            engine.run(start, { p -> games.firstOrNull { it.gamePath == p } }, replace, wide = wide, found = { p, o -> found += Triple(p, o, http.count("https://m/")) }) {}
    }

    private val tetris = Scrape.homeGame("Tetris.gb")
    private val zelda = Scrape.homeGame("Zelda.gb")
    /** Every kind ScreenScraper's one answer carries: its whole list once it answered. */
    private val ssAll = ScraperMedia.SLOTS.toSet()

    @Test fun pacesApiCallsButNotImages() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png"))
        rig.http.on("romnom=Zelda.gb", found("ss" to "https://m/z-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris, zelda))
        assertEquals(JobPhase.DONE, end.phase)
        val calls = rig.http.calls
        val first = calls.indexOfFirst { it.contains("romnom=Tetris.gb") }
        val second = calls.indexOfFirst { it.contains("romnom=Zelda.gb") }
        val tImage = calls.indexOfFirst { it.contains("t-ss") }
        val zImage = calls.indexOfFirst { it.contains("z-ss") }
        assertTrue(rig.http.times[second] >= rig.http.times[first] + ScreenScraperSource.RATE_MS)
        assertEquals(rig.http.times[first], rig.http.times[tImage])     // images follow at once
        assertEquals(rig.http.times[second], rig.http.times[zImage])
    }

    @Test fun a_run_saves_the_ids_its_hits_came_from() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.GRID, ArtSlot.HERO))
        sgdb.offer("Tetris.gb", ArtSlot.GRID, "https://g/1.png", gameId = "35622")
        sgdb.offer("Tetris.gb", ArtSlot.HERO, "https://g/h.png", gameId = "999")
        val rig = Rig(this, more = listOf(sgdb), infoFiles = MemoryPrivateFiles())
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png"))
        rig.http.on("https://", OK_PNG)
        rig.run(listOf(tetris))
        assertEquals(GameMatch(ssId = "42", sgdbId = "35622"), rig.engine.info!!.match(tetris))
    }

    @Test fun a_run_passes_the_saved_match_to_sources() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.GRID, ArtSlot.HERO))
        val rig = Rig(this, more = listOf(sgdb), infoFiles = MemoryPrivateFiles())
        assertTrue(rig.engine.info!!.updateMatch(tetris) { it.found(SourceId.SGDB, "35622") })
        rig.run(listOf(tetris))
        assertEquals("35622", sgdb.refs.single().match.sgdbId)
    }

    @Test fun a_run_without_game_info_saves_no_ids() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.GRID, ArtSlot.HERO))
        sgdb.offer("Tetris.gb", ArtSlot.GRID, "https://g/1.png", gameId = "35622")
        val rig = Rig(this, more = listOf(sgdb))
        rig.http.on("https://", OK_PNG)
        rig.run(listOf(tetris))
        assertTrue(rig.written.none { it.first.contains("/info/") }, "${rig.written}")
        assertEquals(GameMatch(), sgdb.refs.single().match)
    }

    @Test fun a_fetched_game_still_asks_for_its_square_after_earlier_sources_filled_the_rest() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.HERO, ArtSlot.WHEEL)).apply { offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq.png") }
        val rig = Rig(this, more = listOf(sgdb))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://", OK_PNG)
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.DONE, item.status)
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.SQUARE, ArtSlot.HERO)), sgdb.asked)   // every kind it alone has
        assertTrue(rig.written.any { it.first == "Roms/GB/.media/square/Tetris.png" }, rig.written.toString())
        assertEquals("Home/Roms/GB/.media/square/Tetris.png", rig.arts.last().second.square)
    }

    @Test fun a_finished_game_without_its_square_asks_steamgriddb_alone_for_it() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.HERO, ArtSlot.WHEEL)).apply { offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq.png") }
        val rig = Rig(this, more = listOf(sgdb), extras = ArtExtras(wheel = true, box2d = true))
        rig.http.on("https://", OK_PNG)
        val item = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART))).items.single()
        assertEquals(ItemStatus.DONE to sgdb.shortLabel, item.status to item.reason)
        // Only the kind it lacks: no wheel or 2D box it would not be fetched for, and ScreenScraper is not asked.
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.SQUARE, ArtSlot.HERO)), sgdb.asked)   // every kind it alone has
        assertEquals(0, rig.http.count("romnom="))
        assertEquals(listOf("Roms/GB/.media/square/Tetris.png"), rig.written.map { it.first }.filter { !it.contains("/info/") })
    }

    @Test fun a_fetched_game_asks_once_for_its_missing_square_landscape_and_portrait() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.WHEEL)).apply {
            offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq.png"); offer("Tetris.gb", ArtSlot.LANDSCAPE, "https://g/la.png")
            offer("Tetris.gb", ArtSlot.PORTRAIT, "https://g/po.png")
        }
        val rig = Rig(this, more = listOf(sgdb), extras = ArtExtras(portrait = true))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://", OK_PNG)
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.DONE, item.status)
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)), sgdb.asked)   // one request set
        for (k in listOf("square", "landscape", "portrait")) {
            assertTrue(rig.written.any { it.first == "Roms/GB/.media/$k/Tetris.png" }, rig.written.toString())
        }
        val art = rig.arts.last().second
        assertEquals("Home/Roms/GB/.media/landscape/Tetris.png", art.landscape)
        assertEquals("Home/Roms/GB/.media/portrait/Tetris.png", art.portrait)
    }

    @Test fun only_the_kinds_still_missing_ride_along() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)).apply {
            offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq.png"); offer("Tetris.gb", ArtSlot.PORTRAIT, "https://g/po.png")
        }
        val rig = Rig(this, more = listOf(sgdb), extras = ArtExtras(portrait = true))
        rig.fs.putMedia("landscape", "Tetris.png", byteArrayOf(1))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://", OK_PNG)
        rig.run(listOf(tetris))
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.SQUARE, ArtSlot.PORTRAIT)), sgdb.asked)
    }

    @Test fun a_finished_game_is_not_asked_for_kinds_switched_off() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)).apply {
            offer("Tetris.gb", ArtSlot.LANDSCAPE, "https://g/la.png"); offer("Tetris.gb", ArtSlot.PORTRAIT, "https://g/po.png")
        }
        val rig = Rig(this, more = listOf(sgdb), extras = ArtExtras(square = false, landscape = false, portrait = false))
        rig.http.on("https://", OK_PNG)
        assertTrue(ArtHave.of(ArtRefs(box2d = "b", screenshot = "s")).complete)   // neither counts toward having art
        val item = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART))).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, item.status to item.reason)
        assertTrue(sgdb.asked.isEmpty())
    }

    @Test fun landscape_art_stands_in_for_a_missing_screenshot_in_completeness() {
        val have = ArtHave.of(ArtRefs(box2d = "b", landscape = "l"), needMix = true)
        assertTrue(have.screenshot && have.heroShot)
        assertTrue(ArtHave.of(ArtRefs(box2d = "b", landscape = "l")).complete)
        assertFalse(ArtHave.of(ArtRefs(landscape = "l"), needMix = true).mixInput)   // never a mix input
        // A real screenshot stays the game's screenshot, landscape art or not.
        assertFalse(ArtHave.of(ArtRefs(box2d = "b", screenshot = "s", landscape = "l")).heroShot)
    }

    @Test fun a_game_with_its_box_and_landscape_art_is_not_fetched_again() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT))
        val rig = Rig(this, more = listOf(sgdb), extras = ArtExtras(square = false, portrait = false))
        rig.fs.putMedia("boxart2d", "Tetris.png", byteArrayOf(1)); rig.fs.putMedia("landscape", "Tetris.png", byteArrayOf(2))
        rig.http.on("https://", OK_PNG)
        val art = ArtRefs(box2d = "Home/Roms/GB/.media/boxart2d/Tetris.png", landscape = "Home/Roms/GB/.media/landscape/Tetris.png")
        val item = rig.run(listOf(tetris.copy(have = ArtHave.of(art), art = art))).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, item.status to item.reason)
        assertTrue(sgdb.asked.isEmpty())
        assertEquals(0, rig.http.count("romnom="))
    }

    private fun lacksSgdbOnly(g: LibraryGameRef) = g.copy(have = Scrape.HAS_ART)

    @Test fun a_complete_game_asks_only_steamgriddb_and_only_for_the_kinds_it_lacks() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.WHEEL)).apply {
            offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq.png"); offer("Tetris.gb", ArtSlot.LANDSCAPE, "https://g/la.png")
        }
        val rig = Rig(this, more = listOf(sgdb), infoFiles = MemoryPrivateFiles())
        rig.fs.putMedia("portrait", "Tetris.png", byteArrayOf(1))   // hand-placed: had
        rig.http.on("romnom=", Scrape.BOTH)
        rig.http.on("https://", OK_PNG)
        val item = rig.run(listOf(lacksSgdbOnly(tetris))).items.single()
        assertEquals(ItemStatus.DONE, item.status)
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE)), sgdb.asked)
        assertEquals(0, rig.http.count("romnom="))   // no ScreenScraper request, no quota spent
        val art = rig.arts.last().second
        assertEquals("Home/Roms/GB/.media/square/Tetris.png", art.square)
        assertEquals("Home/Roms/GB/.media/landscape/Tetris.png", art.landscape)
        assertTrue(rig.written.none { it.first.contains("/boxart") || it.first.contains("/screenshot/") }, rig.written.toString())
    }

    @Test fun kinds_steamgriddb_has_none_of_are_remembered_and_not_asked_again() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)).apply {
            offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq.png")
        }
        val rig = Rig(this, more = listOf(sgdb), infoFiles = MemoryPrivateFiles())
        rig.http.on("https://", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(lacksSgdbOnly(tetris))).items.single().status)
        assertEquals(setOf(ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT), rig.engine.info!!.sgdbNone(tetris))
        val sq = ArtRefs(square = "Home/Roms/GB/.media/square/Tetris.png")
        val again = rig.run(listOf(lacksSgdbOnly(tetris).copy(art = sq))).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, again.status to again.reason)
        assertEquals(1, sgdb.asked.size)
    }

    @Test fun a_game_steamgriddb_has_nothing_for_is_not_found_once_and_then_skipped() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO))
        val rig = Rig(this, more = listOf(sgdb), infoFiles = MemoryPrivateFiles())
        val end = rig.run(listOf(lacksSgdbOnly(tetris)))
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(ItemStatus.NOT_FOUND, end.items.single().status)
        assertEquals(ScrapeEngine.RIDE_ALONG.toSet(), rig.engine.info!!.sgdbNone(tetris))
        assertEquals(ItemStatus.SKIPPED, rig.run(listOf(lacksSgdbOnly(tetris))).items.single().status)
        assertEquals(1, sgdb.asked.size)
    }

    @Test fun a_steamgriddb_stop_is_not_remembered_and_the_game_waits() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)).apply {
            fail = { SourceStop("busy") }
        }
        val rig = Rig(this, more = listOf(sgdb), infoFiles = MemoryPrivateFiles())
        val end = rig.run(listOf(lacksSgdbOnly(tetris)))
        assertEquals(JobPhase.PAUSED, end.phase)
        assertEquals(ItemStatus.WAITING, end.items.single().status)
        assertEquals(emptySet(), rig.engine.info!!.sgdbNone(tetris))
        sgdb.fail = { null }
        rig.run(listOf(lacksSgdbOnly(tetris)))   // a later run asks again
        assertEquals(2, sgdb.asked.size)
    }

    @Test fun a_game_fetched_for_its_box_does_not_ask_steamgriddb_for_kinds_remembered_as_none() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT))
        val rig = Rig(this, more = listOf(sgdb), infoFiles = MemoryPrivateFiles())
        assertTrue(rig.engine.info!!.updateSgdbNone(tetris, add = setOf(ArtSlot.LANDSCAPE)))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://", OK_PNG)
        rig.run(listOf(tetris))
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.SQUARE, ArtSlot.PORTRAIT)), sgdb.asked)
    }

    @Test fun replace_asks_every_kind_again_and_refreshes_the_memory() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)).apply {
            offer("Tetris.gb", ArtSlot.LANDSCAPE, "https://g/la.png")
        }
        val rig = Rig(this, more = listOf(sgdb), infoFiles = MemoryPrivateFiles())
        assertTrue(rig.engine.info!!.updateSgdbNone(tetris, add = setOf(ArtSlot.LANDSCAPE, ArtSlot.SQUARE)))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://", OK_PNG)
        rig.run(listOf(lacksSgdbOnly(tetris)), replace = true)
        assertTrue(sgdb.asked.all { ArtSlot.LANDSCAPE in it.second }, sgdb.asked.toString())
        assertEquals(setOf(ArtSlot.SQUARE, ArtSlot.PORTRAIT), rig.engine.info.sgdbNone(tetris))
    }

    @Test fun an_android_game_without_an_art_store_is_never_asked_for_steamgriddb_kinds() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO))
        val rig = Rig(this, more = listOf(sgdb))
        assertEquals(emptySet(), rig.engine.sgdbWants(Scrape.androidGame("com.a/.Main", "A")))
        assertEquals(ScrapeEngine.RIDE_ALONG.toSet(), rig.engine.sgdbWants(tetris))
        assertEquals(setOf(ArtSlot.SQUARE, ArtSlot.HERO), rig.engine.sgdbWants(tetris, none = setOf(ArtSlot.PORTRAIT), picks = setOf(ArtSlot.LANDSCAPE)))
        assertEquals(setOf(ArtSlot.SQUARE), rig.engine.sgdbWants(tetris, none = setOf(ArtSlot.PORTRAIT, ArtSlot.HERO), picks = setOf(ArtSlot.LANDSCAPE)))
        sgdb.on = false
        assertEquals(emptySet(), rig.engine.sgdbWants(tetris))   // no key: SteamGridDB off
    }

    @Test fun landscape_art_fetched_with_no_screenshot_found_makes_the_game_done() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)).apply {
            offer("Tetris.gb", ArtSlot.LANDSCAPE, "https://g/la.png")
        }
        val rig = Rig(this, more = listOf(sgdb))
        rig.http.on("romnom=Tetris.gb", found("box-2D" to "https://m/b.png"))
        rig.http.on("https://", OK_PNG)
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.DONE, item.status)
        assertTrue(item.reason!!.contains(ScrapeEngine.NO_SCREENSHOT), item.reason)   // noted as a stand-in
        val art = rig.arts.last().second
        assertNull(art.screenshot)
        assertEquals("Home/Roms/GB/.media/landscape/Tetris.png", art.landscape)
        assertTrue(ArtHave.of(art).complete)
    }

    // A single game's wide fetch (Change art) asks SteamGridDB for every kind it has once: the ride-along kinds it
    // carried are written from that answer, with no second request, and the landscape stands in for the screenshot.
    @Test fun a_wide_fetch_writes_the_ride_along_kinds_from_its_one_call() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.WHEEL)).apply {
            offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq.png"); offer("Tetris.gb", ArtSlot.LANDSCAPE, "https://g/la.png")
            offer("Tetris.gb", ArtSlot.PORTRAIT, "https://g/po.png")
        }
        val rig = Rig(this, more = listOf(sgdb), extras = ArtExtras(portrait = true))
        rig.http.on("romnom=Tetris.gb", found("box-2D" to "https://m/b.png"))
        rig.http.on("https://", OK_PNG)
        val item = rig.run(listOf(tetris), wide = true).items.single()
        assertEquals(ItemStatus.DONE, item.status)
        assertEquals(1, sgdb.asked.size)
        val art = rig.arts.last().second
        assertEquals("Home/Roms/GB/.media/square/Tetris.png", art.square)
        assertEquals("Home/Roms/GB/.media/landscape/Tetris.png", art.landscape)
        assertEquals("Home/Roms/GB/.media/portrait/Tetris.png", art.portrait)
        assertTrue(rig.options.single().second.any { it.slot == ArtSlot.LANDSCAPE })   // still listed as choices
    }

    @Test fun a_ride_along_kind_switched_off_is_neither_asked_for_nor_written() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)).apply {
            offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq.png"); offer("Tetris.gb", ArtSlot.LANDSCAPE, "https://g/la.png")
            offer("Tetris.gb", ArtSlot.PORTRAIT, "https://g/po.png")
        }
        val rig = Rig(this, more = listOf(sgdb), extras = ArtExtras(square = true, landscape = false, portrait = false))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris)).items.single().status)
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.SQUARE)), sgdb.asked)
        assertTrue(rig.written.any { it.first == "Roms/GB/.media/square/Tetris.png" }, rig.written.toString())
        assertTrue(rig.written.none { it.first.contains("/landscape/") || it.first.contains("/portrait/") }, rig.written.toString())
        assertEquals(0, rig.http.count("https://g/la.png") + rig.http.count("https://g/po.png"))
    }

    @Test fun every_ride_along_kind_off_leaves_steamgriddb_unasked() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)).apply {
            offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq.png")
        }
        val rig = Rig(this, more = listOf(sgdb), extras = ArtExtras(square = false, landscape = false, portrait = false))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris)).items.single().status)
        assertTrue(sgdb.asked.isEmpty(), sgdb.asked.toString())
    }

    @Test fun the_ride_along_defaults_are_all_on() {
        assertEquals(ArtExtras(square = true, landscape = true, portrait = true), ArtExtras())
    }

    @Test fun a_wide_fetch_does_not_ask_for_a_kind_switched_off() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.WHEEL)).apply {
            offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq.png"); offer("Tetris.gb", ArtSlot.LANDSCAPE, "https://g/la.png")
            offer("Tetris.gb", ArtSlot.PORTRAIT, "https://g/po.png")
        }
        val rig = Rig(this, more = listOf(sgdb), extras = ArtExtras(portrait = false))
        rig.http.on("romnom=Tetris.gb", found("box-2D" to "https://m/b.png"))
        rig.http.on("https://", OK_PNG)
        rig.run(listOf(tetris), wide = true)
        assertTrue(sgdb.asked.isNotEmpty() && sgdb.asked.none { ArtSlot.PORTRAIT in it.second }, sgdb.asked.toString())
        assertNull(rig.arts.last().second.portrait)
        assertNotNull(rig.arts.last().second.square)
    }

    @Test fun switching_a_kind_off_keeps_its_art_on_file_under_replace() = runTest {
        val sgdb = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)).apply {
            offer("Tetris.gb", ArtSlot.PORTRAIT, "https://g/po.png")
        }
        val rig = Rig(this, more = listOf(sgdb), extras = ArtExtras(portrait = false))
        rig.fs.putMedia("portrait", "Tetris.png", byteArrayOf(7))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://", OK_PNG)
        rig.run(listOf(tetris), replace = true)
        assertTrue(rig.fs.bytesAt("Home/Roms/GB/.media/portrait/Tetris.png")!!.contentEquals(byteArrayOf(7)))
        assertTrue(sgdb.asked.none { ArtSlot.PORTRAIT in it.second }, sgdb.asked.toString())
    }

    @Test fun replace_still_fetches_a_real_screenshot_beside_landscape_art() = runTest {
        val rig = Rig(this)
        rig.fs.putMedia("boxart2d", "Tetris.png", byteArrayOf(1)); rig.fs.putMedia("landscape", "Tetris.png", byteArrayOf(2))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://", OK_PNG)
        val art = ArtRefs(box2d = "Home/Roms/GB/.media/boxart2d/Tetris.png", landscape = "Home/Roms/GB/.media/landscape/Tetris.png")
        val item = rig.run(listOf(tetris.copy(have = ArtHave.of(art), art = art)), replace = true).items.single()
        assertEquals(ItemStatus.DONE, item.status)
        assertFalse(item.reason.orEmpty().contains(ScrapeEngine.NO_SCREENSHOT), item.reason)
        val now = rig.arts.last().second
        assertNotNull(now.screenshot)
        assertFalse(ArtHave.of(now).heroShot)
        assertEquals("Home/Roms/GB/.media/landscape/Tetris.png", now.landscape)   // kept beside it
    }

    @Test fun records_every_option_slot_hit_it_sees() = runTest {
        val sgdb = FakeSource("sgdb", setOf(ArtSlot.GRID, ArtSlot.HERO))
        sgdb.offer("Tetris.gb", ArtSlot.GRID, "https://g/1.png"); sgdb.offer("Tetris.gb", ArtSlot.GRID, "https://g/2.png")
        sgdb.offer("Tetris.gb", ArtSlot.HERO, "https://g/h.png")
        val rig = Rig(this, more = listOf(sgdb))
        val signed = "https://neoclone.screenscraper.fr/api2/mediaJeu.php?devid=D&devpassword=P&ssid=U&sspassword=W&jeuid=42"
        rig.http.on("romnom=Tetris.gb", Scrape.json(
            """{"response":{"jeu":{"id":"42","medias":[{"type":"ss","region":"us","url":"$signed&media=ss(us)"},{"type":"ss","region":"eu","url":"$signed&media=ss(eu)"},{"type":"box-2D","region":"us","url":"https://m/b.png"}]}}}""",
        ))
        rig.run(listOf(tetris))   // nothing downloads (404): every source is asked
        val (path, options, complete) = rig.options.single()
        assertEquals(tetris.gamePath, path)
        assertEquals(mapOf(SourceId.SS to ssAll, "sgdb" to setOf(ArtSlot.GRID, ArtSlot.HERO)), complete)
        assertEquals(listOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.SCREENSHOT, ArtSlot.GRID, ArtSlot.GRID, ArtSlot.HERO), options.map { it.slot })
        val shots = options.filter { it.slot == ArtSlot.SCREENSHOT }
        fun bare(u: String?) = u != null && "devid" !in u && "devpassword" !in u && "ssid" !in u && "sspassword" !in u && "jeuid=42" in u
        assertTrue(shots.all { bare(it.url) && bare(it.thumb) && "maxwidth=320&maxheight=320" in it.thumb!! }, shots.toString())
        assertEquals(listOf(SourceId.SS, SourceId.SS, SourceId.SS, "sgdb", "sgdb", "sgdb"), options.map { it.source })
    }

    @Test fun picked_screenshot_survives_replace() = runTest {
        val sgdb = FakeSource("sgdb", setOf(ArtSlot.GRID, ArtSlot.HERO))
        sgdb.offer("Tetris.gb", ArtSlot.HERO, "https://m/h.png")
        val rig = Rig(this, more = listOf(sgdb), picked = setOf(ArtSlot.SCREENSHOT))
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true)
        assertEquals(ItemStatus.DONE, end.items.single().status)
        assertTrue(rig.written.none { it.first.contains("screenshot") }, rig.written.toString())
        // The hero is its own slot, not the picked screenshot: written beside it.
        assertTrue(rig.written.any { it.first == "Roms/GB/.media/hero/Tetris.png" }, rig.written.toString())
        assertEquals(1, rig.http.count("t-3d"))   // the box is still fetched again
        assertEquals(0, rig.http.count("t-ss"))
        // ScreenScraper's one answer still lists its screenshots as choices.
        val options = rig.options.single().second
        assertTrue(options.any { it.source == SourceId.SS && it.slot == ArtSlot.SCREENSHOT }, "$options")
    }

    @Test fun pick_made_mid_run_is_not_overwritten() = runTest {
        var calls = 0
        val rig = Rig(this, pickedBy = { if (calls++ > 0) setOf(ArtSlot.SCREENSHOT) else emptySet() })   // the user picks after the game's first check
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true)
        assertTrue(calls > 1)
        assertTrue(rig.written.none { it.first.contains("screenshot") }, rig.written.toString())
        assertEquals(0, rig.http.count("t-ss"))
        assertEquals(1, rig.http.count("t-3d"))
        assertEquals(ItemStatus.DONE, end.items.single().status)
    }

    @Test fun options_reported_as_each_source_answers() = runTest {
        val alt = FakeSource("alt", setOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.GRID))
        alt.offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://t/s.png")
        val sgdb = FakeSource("sgdb", setOf(ArtSlot.GRID, ArtSlot.HERO))
        sgdb.offer("Tetris.gb", ArtSlot.HERO, "https://g/h.png")
        val rig = Rig(this, more = listOf(alt, sgdb))
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(tetris), wide = true)
        assertTrue(rig.found.all { it.first == tetris.gamePath })
        // ScreenScraper's two before any of its downloads, then each source's on top, in the order found.
        assertEquals(listOf(2, 3, 4), rig.found.map { it.second.size })
        assertEquals(0, rig.found.first().third)
        assertEquals(listOf(SourceId.SS, SourceId.SS), rig.found.first().second.map { it.source })
        assertEquals(rig.options.single().second, rig.found.last().second)   // the end's list is the last one reported
        assertEquals(setOf(SourceId.SS, "alt", "sgdb"), rig.options.single().third.keys)
    }

    @Test fun a_bulk_run_lists_every_kind_of_screenscrapers_answer_with_no_extra_request() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png", "box-2D" to "https://m/t-2d.png", "wheel" to "https://m/t-w.png", "mixrbv2" to "https://m/t-mix.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(tetris.copy(have = ArtHave(box = true))))   // lacks only its screenshot
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(listOf("https://m/t-ss.png"), rig.http.calls.filter { it.startsWith("https://m/") })   // only what it lacked is written
        val (_, options, complete) = rig.options.single()
        assertEquals(mapOf(SourceId.SS to ssAll), complete)
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.WHEEL), options.map { it.slot }.toSet() - ArtSlot.MIX)
    }

    @Test fun a_wide_run_asks_only_the_lists_not_listed_yet() = runTest {
        val alt = FakeSource("alt", setOf(ArtSlot.SCREENSHOT, ArtSlot.GRID))
        alt.offer("Tetris.gb", ArtSlot.GRID, "https://t/g.png")
        val rig = Rig(this, more = listOf(alt))
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png"))
        val game = tetris.copy(have = Scrape.HAS_ART)
        // ScreenScraper's whole list and the other source's screenshots are saved: only its grids are asked.
        rig.engine.run(ScrapeState(items = listOf(Scrape.item(game))), { game }, wide = true, listed = mapOf(SourceId.SS to ssAll, "alt" to setOf(ArtSlot.SCREENSHOT))) {}
        assertEquals(0, rig.http.count("jeuInfos"))
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.GRID)), alt.asked)
        assertEquals(mapOf("alt" to setOf(ArtSlot.GRID)), rig.options.single().third)
        // ScreenScraper with one kind missing from its list is asked for every kind (its answer costs the same).
        rig.engine.run(ScrapeState(items = listOf(Scrape.item(game))), { game }, wide = true, listed = mapOf(SourceId.SS to ssAll - ArtSlot.WHEEL, "alt" to alt.slots)) {}
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(1, alt.asked.size)
        assertEquals(mapOf(SourceId.SS to ssAll), rig.options.last().third)
        // Every list whole: no one is asked.
        rig.engine.run(ScrapeState(items = listOf(Scrape.item(game))), { game }, wide = true, listed = mapOf(SourceId.SS to ssAll, "alt" to alt.slots)) {}
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(1, alt.asked.size)
    }

    @Test fun bulk_run_reports_nothing_early_without_a_listener() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.engine.run(ScrapeState(items = listOf(Scrape.item(tetris))), { tetris }) {}   // no found listener
        assertEquals(1, rig.options.single().second.size)
        assertTrue(rig.found.isEmpty())
    }

    @Test fun no_options_reported_when_nothing_asked() = runTest {
        val rig = Rig(this)
        val end = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)))
        assertEquals(ItemStatus.SKIPPED, end.items.single().status)
        assertEquals(ScrapeEngine.HAS_ART, end.items.single().reason)
        assertTrue(rig.options.isEmpty())
    }

    @Test fun wide_asks_every_source_for_option_slots_without_writing() = runTest {
        val alt = FakeSource("alt", setOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.GRID))
        alt.offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://t/s.png"); alt.offer("Tetris.gb", ArtSlot.GRID, "https://t/g.png")
        val sgdb = FakeSource("sgdb", setOf(ArtSlot.GRID, ArtSlot.HERO))
        sgdb.offer("Tetris.gb", ArtSlot.HERO, "https://g/h.png")
        val rig = Rig(this, more = listOf(alt, sgdb))
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png"))
        val end = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), wide = true)
        val item = end.items.single()
        assertTrue(item.status != ItemStatus.SKIPPED || item.reason != ScrapeEngine.HAS_ART, item.toString())
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.GRID)), alt.asked)
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.GRID, ArtSlot.HERO)), sgdb.asked)
        assertTrue(rig.written.isEmpty() && rig.arts.isEmpty() && rig.http.count("m/t-") == 0, rig.written.toString())
        val (_, options, complete) = rig.options.single()
        assertEquals(mapOf(SourceId.SS to ssAll, "alt" to alt.slots, "sgdb" to sgdb.slots), complete)
        assertEquals(setOf(SourceId.SS, "alt", "sgdb"), options.map { it.source }.toSet())
        assertEquals(5, options.size)   // ScreenScraper's screenshot and 3D box, the other source's two, SteamGridDB's hero
    }

    @Test fun widePassAllSlots() = runTest {
        val rig = Rig(this)
        val signed = "https://neoclone.screenscraper.fr/api2/mediaJeu.php?devid=D&devpassword=P&ssid=U&sspassword=W&jeuid=42"
        rig.http.on("romnom=Tetris.gb", found("box-3D" to "$signed&media=box-3D", "box-2D" to "$signed&media=box-2D", "ss" to "$signed&media=ss", "wheel" to "$signed&media=wheel"))
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), wide = true)
        val (_, options, complete) = rig.options.single()
        assertEquals(mapOf(SourceId.SS to ssAll), complete)
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.WHEEL), options.map { it.slot }.toSet())
        for (o in options) {
            val thumb = assertNotNull(o.thumb)
            assertTrue("maxwidth=320" in thumb && "ssid" !in thumb && "devpassword" !in thumb && "jeuid=42" in thumb, thumb)
        }
        assertTrue(rig.written.isEmpty(), rig.written.toString())
    }

    @Test fun replaceKeepsPickedBox2d() = runTest {
        val fs = Scrape.homeTree()
        val box2d = fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "boxart2d"))!!
        fs.writeBytes(box2d, "Tetris.png", byteArrayOf(7))
        val rig = Rig(this, fs = fs, logged = mutableSetOf("Roms/GB/.media/boxart2d/Tetris.png"), picked = setOf(ArtSlot.BOX_2D))
        rig.http.on("romnom=Tetris.gb", found("box-3D" to "https://m/t-3d.png", "box-2D" to "https://m/t-2d.png", "ss" to "https://m/t-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true)
        assertContentEquals(OK_PNG.body, fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertContentEquals(byteArrayOf(7), fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
        assertEquals(0, rig.http.count("t-2d"))
        assertTrue(rig.written.none { "boxart2d" in it.first }, rig.written.toString())
        assertEquals(ItemStatus.DONE, end.items.single().status)
        // With only a 2D box offered, nothing is written over the pick, and the game still counts its box.
        val rig2 = Rig(this, fs = fs, logged = mutableSetOf("Roms/GB/.media/boxart2d/Tetris.png"), picked = setOf(ArtSlot.BOX_2D))
        rig2.http.on("romnom=Tetris.gb", found("box-2D" to "https://m/t-2d.png", "ss" to "https://m/t-ss.png"))
        rig2.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig2.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true).items.single().status)
        assertContentEquals(byteArrayOf(7), fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
        assertEquals(0, rig2.http.count("t-2d"))
    }

    @Test fun deletedBox2dStillGetsABox3d() = runTest {
        // The user deleted the 2D box (a pick with no file): the 3D one is fetched as the game's box, the 2D one never.
        val hits = arrayOf("box-2D" to "https://m/t-2d.png", "ss" to "https://m/t-ss.png")
        val rig = Rig(this, picked = setOf(ArtSlot.BOX_2D), extras = ArtExtras(box2d = true))
        rig.http.on("romnom=Tetris.gb", found("box-3D" to "https://m/t-3d.png", *hits))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris)).items.single().status)
        assertContentEquals(OK_PNG.body, rig.fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertEquals(0, rig.http.count("t-2d"))
        val rig2 = Rig(this, picked = setOf(ArtSlot.BOX_2D))
        rig2.http.on("romnom=Tetris.gb", found(*hits))
        rig2.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.PARTIAL, rig2.run(listOf(tetris)).items.single().status)
        assertEquals(0, rig2.http.count("t-2d"))
    }

    @Test fun pickedBox3dKeptUnderReplace() = runTest {
        val fs = Scrape.homeTree()
        val box = fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "boxart"))!!
        fs.writeBytes(box, "Tetris.png", byteArrayOf(7))
        val rig = Rig(this, fs = fs, logged = mutableSetOf("Roms/GB/.media/boxart/Tetris.png"), picked = setOf(ArtSlot.BOX_3D), extras = ArtExtras(box2d = true))
        rig.http.on("romnom=Tetris.gb", found("box-3D" to "https://m/t-3d.png", "box-2D" to "https://m/t-2d.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true)
        assertContentEquals(byteArrayOf(7), fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))   // the pick: neither written nor removed
        assertContentEquals(OK_PNG.body, fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))   // the 2D box is its own slot
        assertEquals(0, rig.http.count("t-3d"))
    }

    @Test fun boxPickedMidFetchStillDone() = runTest {
        // The 2D box is picked while the game is fetched: it leaves the count, and the 3D box written then is not counted
        // again (the game is DONE, not PARTIAL).
        var reads = 0
        val rig = Rig(this, pickedBy = { if (reads++ == 0) emptySet() else setOf(ArtSlot.BOX_2D) })
        rig.http.on("romnom=Tetris.gb", found("box-3D" to "https://m/t-3d.png", "box-2D" to "https://m/t-2d.png", "ss" to "https://m/t-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris))
        assertContentEquals(OK_PNG.body, rig.fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertEquals(0, rig.http.count("t-2d"))
        assertEquals(ItemStatus.DONE, end.items.single().status, end.items.single().reason)
    }

    @Test fun pickedWheelNotFetched() = runTest {
        val rig = Rig(this, picked = setOf(ArtSlot.WHEEL), extras = ArtExtras(wheel = true))
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png", "wheel" to "https://m/t-wheel.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true)
        assertTrue(rig.written.none { "wheel" in it.first }, rig.written.toString())
        assertEquals(0, rig.http.count("t-wheel"))
        assertEquals(1, rig.http.count("t-3d"))
    }

    @Test fun wide_does_not_reask_a_slot_already_asked() = runTest {
        val src = FakeSource("alt", setOf(ArtSlot.SCREENSHOT))
        val rig = Rig(this, more = listOf(src))
        rig.run(listOf(tetris.copy(have = ArtHave(box = true))), wide = true)
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.SCREENSHOT)), src.asked)
    }

    @Test fun wide_source_stop_keeps_status() = runTest {
        val sgdb = FakeSource("sgdb", setOf(ArtSlot.GRID, ArtSlot.HERO))
        sgdb.fail = { SourceStop("Key refused") }
        val rig = Rig(this, more = listOf(sgdb))
        val end = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), wide = true)
        assertEquals(ItemStatus.DONE, end.items.single().status)
        assertEquals("Key refused", end.notes["sgdb"])
    }

    @Test fun wide_source_stop_leaves_its_lists_incomplete() = runTest {
        val sgdb = FakeSource("sgdb", setOf(ArtSlot.GRID, ArtSlot.HERO))
        sgdb.fail = { SourceStop("Key refused") }
        val alt = FakeSource("alt", setOf(ArtSlot.SCREENSHOT))
        alt.offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://t/s.png")
        val rig = Rig(this, more = listOf(alt, sgdb))
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), wide = true)
        val (_, options, complete) = rig.options.single()
        assertEquals(setOf(SourceId.SS, "alt"), complete.keys)
        assertEquals(listOf("alt"), options.map { it.source })
    }

    @Test fun wide_pause_leaves_the_list_incomplete() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", HttpResult(-1, null))
        val end = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), wide = true)
        assertEquals(JobPhase.PAUSED, end.phase)
        assertTrue(rig.options.none { SourceId.SS in it.third }, "${rig.options}")
    }

    @Test fun wide_with_no_hits_reports_empty() = runTest {
        val rig = Rig(this)
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), wide = true)
        assertEquals(Triple(tetris.gamePath, emptyList<ArtOption>(), mapOf(SourceId.SS to ssAll)), rig.options.single())
    }

    @Test fun write_pick_replaces_screenshot_and_logs_origin() = runTest {
        val fs = Scrape.homeTree()
        val shot = fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "screenshot"))!!
        fs.writeBytes(shot, "Tetris.jpg", byteArrayOf(7))
        val rig = Rig(this, fs = fs)
        val origin = ArtOrigin("steamgriddb", "9", "77")
        val option = ArtOption(ArtSlot.SCREENSHOT, "https://x/shot", origin.source, origin.gameId, origin.assetId)
        val refs = rig.engine.writePick(tetris, ArtSlot.SCREENSHOT, OK_PNG.body!!, option)
        assertContentEquals(OK_PNG.body, fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
        assertNull(fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.jpg"))
        assertEquals(listOf<Pair<String, ArtOrigin?>>("Roms/GB/.media/screenshot/Tetris.png" to origin), rig.written)
        assertEquals("Home/Roms/GB/.media/screenshot/Tetris.png", refs?.screenshot)
    }

    /** Case-insensitive names over [fs], as /sdcard (FUSE) and exFAT cards are: a write over another case keeps the old name. */
    private class CaseFoldingSource(val fs: FakeRomsSource) : RomsSource by fs {
        private suspend fun real(dir: ContentRef, name: String) = fs.listChildren(dir).firstOrNull { it.name.equals(name, ignoreCase = true) }?.name
        override suspend fun child(dir: ContentRef, name: String): Entry? = real(dir, name)?.let { fs.child(dir, it) }
        override suspend fun writeBytes(dir: ContentRef, name: String, bytes: ByteArray): Boolean = fs.writeBytes(dir, real(dir, name) ?: name, bytes)
        override suspend fun delete(dir: ContentRef, name: String): Boolean = real(dir, name)?.let { fs.delete(dir, it) } ?: false
    }

    @Test fun write_pick_over_another_case_keeps_the_file_on_case_insensitive_storage() = runTest {
        val fs = Scrape.homeTree()
        val shot = fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "screenshot"))!!
        fs.writeBytes(shot, "Tetris.PNG", byteArrayOf(7))
        fs.writeBytes(shot, "Tetris.jpg", byteArrayOf(8))
        val rig = Rig(this, fs = fs, source = CaseFoldingSource(fs))
        val refs = rig.engine.writePick(tetris, ArtSlot.SCREENSHOT, OK_PNG.body!!, ArtOption(ArtSlot.SCREENSHOT, "https://x/shot", "x"))
        assertContentEquals(OK_PNG.body, fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.PNG"))
        assertNull(fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.jpg"))
        assertEquals("Home/Roms/GB/.media/screenshot/Tetris.PNG", refs?.screenshot)
    }

    @Test fun write_pick_of_garbage_is_null() = runTest {
        val rig = Rig(this)
        rig.fitter.undecodable = { true }
        assertNull(rig.engine.writePick(tetris, ArtSlot.SCREENSHOT, byteArrayOf(1, 2), ArtOption(ArtSlot.SCREENSHOT, "https://x/s", "x")))
        assertTrue(rig.written.isEmpty())
    }

    @Test fun a_pick_rewriting_the_same_file_gives_the_index_a_new_ref() = runTest {
        val home = ContentRef("file:///h")
        val fs = FakeRomsSource(dirs = mapOf("file:///h" to listOf("Roms"), "file:///h/Roms" to listOf("GB"), "file:///h/Roms/GB" to listOf("Tetris.gb")))
        val rig = Rig(this, fs = fs, home = home)
        val option = ArtOption(ArtSlot.SQUARE, "https://x/sq", SourceId.SGDB)
        fs.now = 1000L
        val first = assertNotNull(rig.engine.writePick(tetris, ArtSlot.SQUARE, OK_PNG.body!!, option)).square
        fs.now = 2000L
        val second = assertNotNull(rig.engine.writePick(tetris, ArtSlot.SQUARE, OK_PNG.body, option)).square
        assertEquals("file:///h/Roms/GB/.media/square/Tetris.png?v=1000", first)
        assertEquals("file:///h/Roms/GB/.media/square/Tetris.png?v=2000", second)   // the same file: a new ref, so every picture loads it again
    }

    @Test fun index_art_reads_a_versioned_ref_as_its_file() {
        val mirror = "file:///h/Roms/.sources/x1/Genesis/.media/screenshot/Sonic.png"
        val sonic = Scrape.extraGame("Sonic.md", "MD").copy(art = ArtRefs(screenshot = "$mirror?v=1"))
        // The index's ref is the mirror's file as an older listing stamped it, not the extra folder's own: the new stamp wins.
        assertEquals("$mirror?v=2", ScrapeEngine.indexArt(sonic, ArtRefs(screenshot = mirror), ArtRefs(screenshot = "$mirror?v=2")).screenshot)
    }

    @Test fun index_art_prefers_picked_mirror_screenshot() {
        val own = "Extra/Genesis/.media/screenshot/Sonic.png"
        val mirror = "Home/Roms/.sources/x1/Genesis/.media/screenshot/Sonic.png"
        val sonic = Scrape.extraGame("Sonic.md", "MD").copy(art = ArtRefs(screenshot = own))
        val after = ArtRefs(screenshot = mirror)
        assertEquals(own, ScrapeEngine.indexArt(sonic, ArtRefs(), after).screenshot)
        assertEquals(mirror, ScrapeEngine.indexArt(sonic, ArtRefs(), after, picked = setOf(ArtSlot.SCREENSHOT)).screenshot)
        // The hero flag follows the screenshot chosen.
        val heroAfter = after.copy(heroShot = true)
        assertEquals(false, ScrapeEngine.indexArt(sonic, ArtRefs(), heroAfter).heroShot)
        assertEquals(true, ScrapeEngine.indexArt(sonic, ArtRefs(), heroAfter, picked = setOf(ArtSlot.SCREENSHOT)).heroShot)
    }

    @Test fun tryTwoOnlyAfterTryOneFails() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE), Scrape.BOTH)
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris))
        assertEquals(ItemStatus.DONE, end.items.single().status)
        val lookups = rig.http.calls.filter { it.contains("jeuInfos") }
        assertEquals(2, lookups.size)
        assertTrue(!lookups[0].contains("&crc="))
        assertTrue(lookups[1].contains("&crc=00001234&romtaille=100"))
    }

    @Test fun anUnchangedRomIsHashedOnceAcrossRuns() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
        rig.hasher.stamps[tetris.rom.value] = RomStamp(100, 5_000)
        rig.run(listOf(tetris))
        rig.run(listOf(tetris))   // Resume / Fetch again: a new run
        assertEquals(1, rig.hasher.asked.size)
        assertEquals(2, rig.http.calls.count { it.contains("&crc=00001234&romtaille=100") })
        // Rewritten since: hashed again.
        rig.hasher.stamps[tetris.rom.value] = RomStamp(100, 6_000)
        rig.run(listOf(tetris))
        assertEquals(2, rig.hasher.asked.size)
        // A provider without modified times: never kept.
        rig.hasher.stamps.clear()
        rig.run(listOf(tetris)); rig.run(listOf(tetris))
        assertEquals(4, rig.hasher.asked.size)
    }

    @Test fun aFailedHashIsNotKept() = runTest {
        val rig = Rig(this, hasher = FakeHasher(null))
        rig.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
        rig.hasher.stamps[tetris.rom.value] = RomStamp(100, 5_000)
        rig.run(listOf(tetris))
        rig.hasher.result = 0x1234L to 100L
        rig.run(listOf(tetris))
        assertEquals(2, rig.hasher.asked.size)
        assertEquals(1, rig.http.calls.count { it.contains("&crc=") })
    }

    @Test fun bigRomSkipsTryTwo() = runTest {
        val rig = Rig(this, hasher = FakeHasher(null))
        rig.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
        val end = rig.run(listOf(tetris))
        assertEquals(ItemStatus.NOT_FOUND, end.items.single().status)
        assertEquals(1, rig.http.count("jeuInfos"))
    }

    @Test fun sheetsAndContainersAreNeverHashed() = runTest {
        for (file in listOf("Game.m3u", "Game.cue", "Game.gdi", "Game.ccd", "Game.CHD")) {
            val rig = Rig(this)
            rig.http.on("romnom=", Scrape.json(ScraperFixtures.GARBAGE))
            assertEquals(ItemStatus.NOT_FOUND, rig.run(listOf(Scrape.homeGame(file, tag = "MD"))).items.single().status, file)
            assertEquals(1, rig.http.count("jeuInfos"), file)   // no try 2: a sheet's CRC names no game
            assertTrue(rig.hasher.asked.isEmpty(), file)
        }
    }

    // A console game's zip: try 2 sends the ROM inside it (a zip's own CRC names no game); a 7z (not read) skips try 2.
    @Test fun aConsoleZipIsHashedInside() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=zz1.zip", Scrape.json(ScraperFixtures.GARBAGE), Scrape.BOTH)
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(Scrape.homeGame("zz1.zip"))).items.single().status)
        assertTrue(rig.http.calls.filter { it.contains("jeuInfos") }[1].contains("&crc=00005678&romtaille=200"))
        assertTrue(rig.hasher.asked.isEmpty())
        assertEquals(1, rig.hasher.askedInZip.size)
    }

    @Test fun aConsole7zSkipsTryTwo() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=", Scrape.json(ScraperFixtures.GARBAGE))
        assertEquals(ItemStatus.NOT_FOUND, rig.run(listOf(Scrape.homeGame("zz1.7z"))).items.single().status)
        assertEquals(1, rig.http.count("jeuInfos"))
        assertTrue(rig.hasher.asked.isEmpty() && rig.hasher.askedInZip.isEmpty())
    }

    // An arcade set's zip is the game itself (several ROMs, and possibly a BIOS): hashed whole.
    @Test fun anArcadeZipIsHashedWhole() = runTest {
        for ((file, tag) in listOf("mslug.zip" to "FBN", "mslug6.zip" to "DC")) {
            val rig = Rig(this)
            rig.http.on("romnom=", Scrape.json(ScraperFixtures.GARBAGE))
            rig.run(listOf(Scrape.homeGame(file, tag = tag)))
            assertTrue(rig.http.calls.filter { it.contains("jeuInfos") }[1].contains("&crc=00001234&romtaille=100"), file)
            assertTrue(rig.hasher.askedInZip.isEmpty(), file)
        }
    }

    @Test fun writesTypedFilesOnly() = runTest {
        val rig = Rig(this)
        val sonic = Scrape.extraGame("Sonic.md", "MD")
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png", "wheel" to "https://m/t-wheel.png"))
        rig.http.on("romnom=Sonic.md", found("ss" to "https://m/s-ss.png", "box-3D" to "https://m/s-3d.png", "box-2D" to "https://m/s-box.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris, sonic))
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), end.items.map { it.status })
        val fs = rig.fs
        assertNull(fs.bytesAt("Home/Roms/GB/.media/Tetris.png"))   // no mix
        assertContentEquals(OK_PNG.body, fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
        assertContentEquals(OK_PNG.body, fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
        assertNull(fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertNull(fs.bytesAt("Home/Roms/.sources/x1/Genesis/.media/Sonic.png"))
        assertNotNull(fs.bytesAt("Home/Roms/.sources/x1/Genesis/.media/screenshot/Sonic.png"))
        assertNotNull(fs.bytesAt("Home/Roms/.sources/x1/Genesis/.media/boxart/Sonic.png"))   // 3D first
        assertNull(fs.bytesAt("Home/Roms/.sources/x1/Genesis/.media/boxart2d/Sonic.png"))
        assertEquals(0, rig.http.count("s-box") + rig.http.count("t-wheel"))
        assertEquals(
            "/Roms/GB/Tetris.gb" to ArtRefs(box2d = "Home/Roms/GB/.media/boxart2d/Tetris.png", screenshot = "Home/Roms/GB/.media/screenshot/Tetris.png"),
            rig.arts[0],
        )
        assertEquals(sonic.gamePath to ArtRefs(boxart = "Home/Roms/.sources/x1/Genesis/.media/boxart/Sonic.png", screenshot = "Home/Roms/.sources/x1/Genesis/.media/screenshot/Sonic.png"), rig.arts[1])
        assertEquals(
            setOf("Roms/GB/.media/boxart2d/Tetris.png", "Roms/GB/.media/screenshot/Tetris.png", "Roms/.sources/x1/Genesis/.media/boxart/Sonic.png", "Roms/.sources/x1/Genesis/.media/screenshot/Sonic.png"),
            rig.written.map { it.first }.toSet(),
        )
    }

    @Test fun anExtraGamesArtGoesToItsHomeConsoleFolder() = runTest {
        val rig = Rig(this)
        val sonic = Scrape.extraGame("Sonic.md", "MD", dir = "Sega/Deep").copy(homeFolder = "MD")
        rig.http.on("romnom=Sonic.md", found("ss" to "https://m/s-ss.png", "box-3D" to "https://m/s-3d.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(sonic)).items.single().status)
        assertNotNull(rig.fs.bytesAt("Home/Roms/MD/.media/screenshot/Sonic.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/MD/.media/boxart/Sonic.png"))
        assertNull(rig.fs.childNames("Home/Roms/.sources"))
        assertEquals(setOf("Roms/MD/.media/boxart/Sonic.png", "Roms/MD/.media/screenshot/Sonic.png"), rig.written.map { it.first }.toSet())
        assertEquals(ArtRefs(boxart = "Home/Roms/MD/.media/boxart/Sonic.png", screenshot = "Home/Roms/MD/.media/screenshot/Sonic.png"), rig.arts.single().second)
    }

    @Test fun anExtraGamesMirrorArtIsReadUntilMovedAndDeletedWithTheSlot() = runTest {
        val rig = Rig(this)
        val sonic = Scrape.extraGame("Sonic.md", "MD").copy(homeFolder = "MD")
        val mirror = rig.fs.ensurePath(Scrape.home, listOf("Roms", ".sources", "x1", "Genesis", ".media", "wheel"))!!
        rig.fs.writeBytes(mirror, "Sonic.png", OK_PNG.body!!)
        rig.fs.writeBytes(rig.fs.ensurePath(Scrape.home, listOf("Roms", ".sources", "x1", "Genesis", ".media", "boxart"))!!, "Sonic.png", OK_PNG.body)
        rig.fs.writeBytes(rig.fs.ensurePath(Scrape.home, listOf("Roms", "MD", ".media", "boxart"))!!, "Sonic.jpg", OK_PNG.body)
        val disk = rig.engine.artOnDisk(sonic)
        assertEquals("Home/Roms/MD/.media/boxart/Sonic.jpg", disk.boxart)   // the home's file wins
        assertEquals("Home/Roms/.sources/x1/Genesis/.media/wheel/Sonic.png", disk.wheel)
        val after = assertNotNull(rig.engine.deleteSlot(sonic, ArtSlot.WHEEL))
        assertNull(after.wheel)
        assertNull(rig.fs.bytesAt("Home/Roms/.sources/x1/Genesis/.media/wheel/Sonic.png"))
    }

    @Test fun logsOriginPerFile() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", Scrape.json(
            """{"response":{"jeu":{"id":"42","medias":[{"type":"ss","region":"jp","url":"https://m/ss.png"},{"type":"box-3D","url":"https://m/3d.png"}]}}}""",
        ))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(tetris))
        assertEquals(
            listOf<Pair<String, ArtOrigin?>>(
                "Roms/GB/.media/boxart/Tetris.png" to ArtOrigin("screenscraper", "42", "box-3D"),
                "Roms/GB/.media/screenshot/Tetris.png" to ArtOrigin("screenscraper", "42", "ss/jp"),
            ),
            rig.written,
        )
    }

    @Test fun eachFileIsNamedByTheEncodingTheFitterWrote() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.jpg", "box-2D" to "https://m/t-box.jpg"))
        rig.http.on("https://m/", Scrape.OK_JPEG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris)).items.single().status)
        assertEquals(ArtRefs(box2d = "Home/Roms/GB/.media/boxart2d/Tetris.jpg", screenshot = "Home/Roms/GB/.media/screenshot/Tetris.jpg"), rig.arts.single().second)
        assertEquals(setOf("Roms/GB/.media/boxart2d/Tetris.jpg", "Roms/GB/.media/screenshot/Tetris.jpg"), rig.written.map { it.first }.toSet())
    }

    @Test fun eachDownloadIsFittedToItsSlotCap() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png"))
        rig.http.on("https://m/", Scrape.OK_JPEG)
        rig.run(listOf(tetris))
        assertEquals(listOf(ArtCaps.of(ArtSlot.BOX_3D), ArtCaps.of(ArtSlot.SCREENSHOT)), rig.fitter.caps)
        assertEquals(listOf(ArtEncoding.WEBP, ArtEncoding.WEBP_LOSSLESS), rig.fitter.caps.map { it.force })
    }

    @Test fun fetchesOnlyMissingKinds() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=", found("ss" to "https://m/ss.png", "box-3D" to "https://m/3d.png"))
        rig.http.on("https://m/", OK_PNG)
        val hasBox = tetris.copy(have = ArtHave(box = true))
        val hasShot = zelda.copy(have = ArtHave(screenshot = true))
        val end = rig.run(listOf(hasBox, hasShot))
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), end.items.map { it.status })
        assertEquals(listOf("https://m/ss.png", "https://m/3d.png"), rig.http.calls.filter { it.startsWith("https://m/") })
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Zelda.png"))
    }

    @Test fun keepsHandPlacedBox() = runTest {
        // A box placed after the last scan (the index does not know it yet): never overwritten without Replace.
        val fs = Scrape.homeTree()
        val box = fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "boxart"))!!
        fs.writeBytes(box, "Tetris.png", byteArrayOf(7))
        val rig = Rig(this, fs = fs)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris)).items.single().status)
        assertContentEquals(byteArrayOf(7), fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertEquals(0, rig.http.count("t-3d"))
        assertEquals(listOf("Roms/GB/.media/screenshot/Tetris.png"), rig.written.map { it.first })   // the hand-placed box is not logged
        assertEquals(ArtRefs(boxart = "Home/Roms/GB/.media/boxart/Tetris.png", screenshot = "Home/Roms/GB/.media/screenshot/Tetris.png"), rig.arts.single().second)
    }

    @Test fun replaceOverwrites() = runTest {
        val fs = Scrape.homeTree()
        val box = fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "boxart"))!!
        fs.writeBytes(box, "Tetris.png", byteArrayOf(7))
        val rig = Rig(this, fs = fs)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true).items.single().status)
        assertContentEquals(OK_PNG.body, fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
    }

    @Test fun replaceRemovesOtherExtension() = runTest {
        val fs = Scrape.homeTree()
        val shots = fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "screenshot"))!!
        fs.writeBytes(shots, "Tetris.png", byteArrayOf(7))
        fs.writeBytes(shots, "Tetris.jpeg", byteArrayOf(8))
        val rig = Rig(this, fs = fs)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.jpg"))
        rig.http.on("https://m/", Scrape.OK_JPEG)
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true)
        assertContentEquals(Scrape.OK_JPEG.body, fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.jpg"))
        assertNull(fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
        assertNull(fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.jpeg"))
        assertEquals(listOf("Tetris.jpg"), fs.listChildren(shots).map { it.name })
    }

    @Test fun withoutReplaceTheOtherExtensionIsNeverWritten() = runTest {
        // A hand-placed box2d/Tetris.jpg the index does not know yet: the game has a box, so no box is fetched at all.
        val fs = Scrape.homeTree()
        val box = fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "boxart2d"))!!
        fs.writeBytes(box, "Tetris.jpg", byteArrayOf(7))
        val rig = Rig(this, fs = fs)
        rig.http.on("romnom=Tetris.gb", found("box-3D" to "https://m/t-3d.png", "box-2D" to "https://m/t-box.png"))
        rig.http.on("https://m/", OK_PNG)
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.NOT_FOUND, item.status)   // only a screenshot was wanted, and there is none
        assertEquals(listOf("Tetris.jpg"), fs.listChildren(box).map { it.name })
        assertNull(fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertTrue(rig.written.isEmpty())
        assertTrue(rig.http.calls.none { it.startsWith("https://m/") })
    }

    @Test fun artOnDiskTheIndexMissedIsSkippedAndReported() = runTest {
        val fs = Scrape.homeTree()
        fs.putMedia("boxart2d", "Tetris.jpg", byteArrayOf(7))
        fs.putMedia("screenshot", "Tetris.png", byteArrayOf(8))
        val rig = Rig(this, fs = fs)
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.SKIPPED to "Has art", item.status to item.reason)
        assertTrue(rig.http.calls.isEmpty())
        assertEquals(tetris.gamePath to ArtRefs(box2d = "Home/Roms/GB/.media/boxart2d/Tetris.jpg", screenshot = "Home/Roms/GB/.media/screenshot/Tetris.png"), rig.arts.single())
    }

    @Test fun wheelIsNotFetched() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("wheel" to "https://m/t-wheel.png", "sstitle" to "https://m/t-title.png"))
        rig.http.on("https://m/", OK_PNG)
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.NOT_FOUND to null, item.status to item.reason)   // no source offered anything
        assertTrue(rig.http.calls.none { it.startsWith("https://m/") })
        assertTrue(rig.arts.isEmpty() && rig.written.isEmpty())
    }

    @Test fun imageDownloadFailureIsPartial() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        rig.http.on("t-box", HttpResult(500, null))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris))
        assertEquals(ItemStatus.PARTIAL, end.items.single().status)
        assertEquals(JobPhase.DONE, end.phase)   // an image 500 never pauses the job
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
    }

    @Test fun aFailedOrUndecodable3dBoxFallsBackTo2d() = runTest {
        val rig = Rig(this)
        rig.fitter.undecodable = { it.contentEquals(byteArrayOf(6)) }
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png", "box-2D" to "https://m/t-box.png"))
        rig.http.on("romnom=Zelda.gb", found("ss" to "https://m/z-ss.png", "box-3D" to "https://m/z-3d.png", "box-2D" to "https://m/z-box.png"))
        rig.http.on("t-3d", HttpResult(404, null))
        rig.http.on("z-3d", HttpResult(200, byteArrayOf(6)))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris, zelda))
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), end.items.map { it.status })
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart2d/Zelda.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart/Zelda.png"))
    }

    @Test fun imageServerErrorIsAskedAgainOnce() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        rig.http.on("t-box", HttpResult(503, null), OK_PNG)
        rig.http.on("t-ss", HttpResult(429, null))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris))
        assertEquals(ItemStatus.PARTIAL to ScrapeEngine.NO_SCREENSHOT, end.items.single().let { it.status to it.reason })
        assertEquals(2, rig.http.count("t-box"))
        assertEquals(2, rig.http.count("t-ss"))   // a second 429: that image is skipped, the job goes on
        assertTrue(testScheduler.currentTime >= 2 * ScrapeEngine.BUSY_RETRY_MS)
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
    }

    @Test fun imageWithoutAnAnswerIsTriedOnceMoreThenPausesKeepingWhatWasWritten() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        rig.http.on("romnom=Zelda.gb", found("ss" to "https://m/z-ss.png", "box-2D" to "https://m/z-box.png"))
        rig.http.on("t-ss", HttpResult(-1, null))
        rig.http.on("z-ss", HttpResult(-1, null), OK_PNG)   // one drop: the retry gets it
        rig.http.on("https://m/", OK_PNG)
        val paused = rig.run(listOf(zelda, tetris))
        assertEquals(JobPhase.PAUSED, paused.phase)
        assertEquals(ScrapeEngine.NO_CONNECTION, paused.pauseReason)
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.WAITING), paused.items.map { it.status })   // not "No artwork"
        assertEquals(2, rig.http.count("t-ss"))
        // Tetris's box was written before the drop: it is in the index, and Resume asks only for the screenshot.
        assertEquals(ArtRefs(box2d = "Home/Roms/GB/.media/boxart2d/Tetris.png"), rig.arts.last { it.first == tetris.gamePath }.second)
        rig.http.set("t-ss", OK_PNG)
        val end = rig.run(listOf(zelda, tetris), paused)
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), end.items.map { it.status })
        assertEquals(1, rig.http.count("t-box"))
    }

    @Test fun nothingDownloadsIsNotFound() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png"))
        rig.http.on("https://m/", HttpResult(500, null))
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.NOT_FOUND to "No artwork", item.status to item.reason)
        assertTrue(rig.arts.isEmpty())
    }

    @Test fun offlinePausesAndResumesWithoutRepeating() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        rig.http.on("romnom=Zelda.gb", HttpResult(-1, null), HttpResult(-1, null), HttpResult(-1, null))
        rig.http.on("https://m/", OK_PNG)
        val paused = rig.run(listOf(tetris, zelda))
        assertEquals(JobPhase.PAUSED, paused.phase)
        assertEquals("No connection", paused.pauseReason)
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.WAITING), paused.items.map { it.status })
        assertTrue(testScheduler.currentTime >= ScreenScraperSource.BACKOFF.sum())

        rig.http.set("romnom=Zelda.gb", found("ss" to "https://m/z-ss.png", "box-2D" to "https://m/z-box.png"))
        val end = rig.run(listOf(tetris, zelda), paused)
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), end.items.map { it.status })
        assertEquals(1, rig.http.count("t-ss"))
        assertEquals(1, rig.http.count("romnom=Tetris.gb"))
    }

    private fun text(status: Int, body: String) = HttpResult(status, body.encodeToByteArray())

    /** ScreenScraper alone stopped: every game stays waiting and the job pauses with its note (Resume retries). */
    private fun assertStopped(end: ScrapeState, note: String, msg: String? = null) {
        assertEquals(JobPhase.PAUSED, end.phase, msg)
        assertEquals(ScrapeEngine.ALL_STOPPED, end.pauseReason, msg)
        assertEquals(mapOf(SourceId.SS to note), end.notes, msg)
    }

    @Test fun devLoginRefusedStopsAsBuildRefused() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", text(403, ScraperFixtures.DEV_LOGIN_REFUSED))
        val end = rig.run(listOf(tetris, zelda))
        assertStopped(end, ScreenScraperSource.BUILD_REFUSED)
        assertEquals("This build's ScreenScraper access was refused", end.notes[SourceId.SS])
        assertEquals(listOf(ItemStatus.WAITING, ItemStatus.WAITING), end.items.map { it.status })   // not Not found
        assertEquals(1, rig.http.count("jeuInfos"))
    }

    @Test fun otherForbiddenStopsWithSignInMessage() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", text(403, ScraperFixtures.USER_LOGIN_REFUSED))
        val end = rig.run(listOf(tetris, zelda))
        assertStopped(end, ScreenScraperSource.SIGN_IN_FAILED)
        assertEquals(0, rig.http.count("romnom=Zelda.gb"))
    }

    @Test fun unknownRomIsNotFoundAndTheJobGoesOn() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", text(404, ScraperFixtures.ROM_NOT_FOUND))
        rig.http.on("romnom=Zelda.gb", Scrape.BOTH)
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris, zelda))
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(listOf(ItemStatus.NOT_FOUND, ItemStatus.DONE), end.items.map { it.status })
    }

    @Test fun documentedCodesStopScreenScraperWithTheirNotes() = runTest {
        val cases = mapOf(
            401 to "ScreenScraper is unavailable right now",   // API closed to non-members / inactive: not a bad login
            426 to "This app version is blocked by ScreenScraper — update the app",
            431 to "ScreenScraper's daily limit for unrecognised games reached; Fetch missing again tomorrow to ask it",
        )
        for ((code, reason) in cases) {
            val rig = Rig(this)
            rig.http.on("romnom=Tetris.gb", HttpResult(code, null))
            val end = rig.run(listOf(tetris, zelda))
            assertStopped(end, reason, "status $code")
            assertEquals(listOf(ItemStatus.WAITING, ItemStatus.WAITING), end.items.map { it.status }, "status $code")
            assertEquals(1, rig.http.count("jeuInfos"), "status $code")
        }
    }

    @Test fun quotaReachedAtStartStopsScreenScraper() = runTest {
        val rig = Rig(this)
        rig.auth = ScraperAuth("DEV", "DEVPW", user = "me", password = "pw")
        rig.http.on("ssuserInfos", Scrape.quota(100, 100))
        val end = rig.run(listOf(tetris))
        assertStopped(end, ScreenScraperSource.DAILY_LIMIT)
        assertEquals(ItemStatus.WAITING, end.items.single().status)
        assertEquals(SsQuota(100, 100), end.quota)
        assertEquals(0, rig.http.count("jeuInfos"))
    }

    @Test fun dailyLimitStopsScreenScraper() = runTest {
        // The daily limit stops ScreenScraper only; the job goes on with the next source.
        val other = FakeSource("other").apply {
            offer("Zelda.gb", ArtSlot.BOX_2D, "https://o/z-box"); offer("Zelda.gb", ArtSlot.SCREENSHOT, "https://o/z-ss")
        }
        val rig = Rig(this, more = listOf(other))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("romnom=Zelda.gb", HttpResult(430, null))
        rig.http.on("https://", OK_PNG)
        val end = rig.run(listOf(tetris, zelda, Scrape.homeGame("Mario.gb")))
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE, ItemStatus.NOT_FOUND), end.items.map { it.status })
        assertEquals(mapOf(SourceId.SS to ScreenScraperSource.DAILY_LIMIT), end.notes)
        assertEquals(0, rig.http.count("romnom=Mario.gb"))   // ScreenScraper is not asked again this job
        assertEquals(listOf("Zelda.gb", "Mario.gb"), other.asked.map { it.first })
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart2d/Zelda.png"))
    }

    @Test fun tooFastRetriesOnceThenQuotaStops() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", HttpResult(429, null), Scrape.BOTH)
        rig.http.on("romnom=Zelda.gb", HttpResult(430, null))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris, zelda))
        assertEquals(ItemStatus.DONE, end.items[0].status)
        assertStopped(end, ScreenScraperSource.DAILY_LIMIT)
        assertEquals(ItemStatus.WAITING, end.items[1].status)
        assertEquals(2, rig.http.count("romnom=Zelda.gb"))
    }

    @Test fun unavailableStops() = runTest {
        for (code in listOf(423, 503)) {
            val rig = Rig(this)
            rig.http.on("romnom=Tetris.gb", HttpResult(code, null))
            val end = rig.run(listOf(tetris))
            assertStopped(end, "ScreenScraper is unavailable right now", "status $code")
            assertEquals(1, rig.http.count("jeuInfos"))
        }
    }

    @Test fun unsupportedTagIsSkipped() = runTest {
        val rig = Rig(this)
        val ports = Scrape.homeGame("Doom.sh", tag = "PORTS")
        val unknown = Scrape.homeGame("x.bin", tag = "ZZZ")
        val end = rig.run(listOf(ports, unknown))
        assertEquals(listOf(ItemStatus.SKIPPED, ItemStatus.SKIPPED), end.items.map { it.status })
        assertEquals(JobPhase.DONE, end.phase)
        assertTrue(rig.http.calls.isEmpty())
    }

    /** A logged path is the app's to Reset or Replace: a write that failed leaves none for a file the user may place there. */
    @Test fun a_failed_write_drops_its_log_entry_unless_the_path_was_logged_before() = runTest {
        suspend fun failing(logged: MutableSet<String>): Rig {
            val fs = FakeRomsSource(
                dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("GB"), "Home/Roms/GB" to listOf("Tetris.gb")), writable = false,
            )
            val rig = Rig(this, fs = fs, logged = logged)
            rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png"))
            rig.http.on("https://m/", OK_PNG)
            assertEquals(ScrapeEngine.STORAGE, rig.run(listOf(tetris)).pauseReason)
            return rig
        }
        val fresh = failing(mutableSetOf())
        val path = fresh.written.single().first
        assertEquals(listOf(path), fresh.log.removed)
        assertEquals(emptyList(), failing(mutableSetOf(path)).log.removed)
    }

    @Test fun failedWritePausesWithStorageMessage() = runTest {
        // A read-only tree with an NX Redux mix: the failed write pauses, and the index keeps what is on disk (no art).
        val fs = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("GB"), "Home/Roms/GB" to listOf("Tetris.gb", ".media"), "Home/Roms/GB/.media" to listOf("Tetris.png")),
            bytes = mapOf("Home/Roms/GB/.media/Tetris.png" to byteArrayOf(5)), writable = false,
        )
        val rig = Rig(this, fs = fs)
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        val end = rig.run(listOf(tetris))
        assertEquals(JobPhase.PAUSED, end.phase)
        assertEquals(ScrapeEngine.STORAGE, end.pauseReason)
        assertEquals(ItemStatus.WAITING, end.items.single().status)
        assertEquals("/Roms/GB/Tetris.gb" to ArtRefs(), rig.arts.single())   // a mix is no art
        assertContentEquals(byteArrayOf(5), fs.bytesAt("Home/Roms/GB/.media/Tetris.png"))
    }

    @Test fun artThatAppearedIsSkippedUnlessReplace() = runTest {
        val rig = Rig(this)
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://m/", OK_PNG)
        val has = tetris.copy(have = Scrape.HAS_ART)
        val skipped = rig.run(listOf(has))
        assertEquals(ItemStatus.SKIPPED, skipped.items.single().status)
        assertEquals("Has art", skipped.items.single().reason)
        assertTrue(rig.http.calls.isEmpty())
        assertEquals(ItemStatus.DONE, rig.run(listOf(has), replace = true).items.single().status)
    }

    @Test fun quotaIsReadAtStartAndEveryFiftyGames() = runTest {
        val rig = Rig(this)
        rig.auth = ScraperAuth("DEV", "DEVPW", user = "me", password = "pw")
        rig.http.on("ssuserInfos", Scrape.quota(1, 1000), Scrape.quota(51, 1000))
        rig.http.on("romnom=", found("wheel" to "https://m/w.png"))
        rig.http.on("https://m/", OK_PNG)
        val games = (1..ScreenScraperSource.QUOTA_EVERY + 1).map { Scrape.homeGame("G$it.gb") }
        val end = rig.run(games)
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(2, rig.http.count("ssuserInfos"))
        val second = rig.http.calls.indexOfLast { it.contains("ssuserInfos") }
        assertEquals(ScreenScraperSource.QUOTA_EVERY, rig.http.calls.take(second).count { it.contains("jeuInfos") })
        assertEquals(SsQuota(51, 1000), end.quota)
    }

    @Test fun anExtrasOwnMediaStaysInTheIndexAfterAFetch() = runTest {
        // Sonic's box is in the extra folder's own .media (the index has its ref); the fetch writes only its screenshot to the mirror.
        val own = "Extra/Genesis/.media/boxart/Sonic.png"
        val sonic = Scrape.extraGame("Sonic.md", "MD").copy(have = ArtHave(box = true), art = ArtRefs(boxart = own))
        val rig = Rig(this)
        rig.http.on("romnom=Sonic.md", found("ss" to "https://m/s-ss.png", "box-2D" to "https://m/s-box.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.run(listOf(sonic)).items.single().status)
        assertEquals(sonic.gamePath to ArtRefs(boxart = own, screenshot = "Home/Roms/.sources/x1/Genesis/.media/screenshot/Sonic.png"), rig.arts.single())
    }

    @Test fun artOnDiskIsReadWithAnyExtensionCaseAndPngFirst() = runTest {
        val fs = Scrape.homeTree()
        fs.putMedia("boxart2d", "Tetris.JPEG", byteArrayOf(7))
        val shot = fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "screenshot"))!!
        fs.writeBytes(shot, "Tetris.jpeg", byteArrayOf(8)); fs.writeBytes(shot, "Tetris.jpg", byteArrayOf(9)); fs.writeBytes(shot, "Tetris.PNG", byteArrayOf(10))
        val rig = Rig(this, fs = fs)
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.SKIPPED to "Has art", item.status to item.reason)
        assertTrue(rig.http.calls.isEmpty())
        assertEquals(
            tetris.gamePath to ArtRefs(box2d = "Home/Roms/GB/.media/boxart2d/Tetris.JPEG", screenshot = "Home/Roms/GB/.media/screenshot/Tetris.PNG"),
            rig.arts.single(),
        )
    }

    @Test fun replaceRemovesAStaleLoggedHigherPriorityBoxOnly() = runTest {
        val fs = Scrape.homeTree()
        val box3d = fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "boxart"))!!
        fs.writeBytes(box3d, "Tetris.png", byteArrayOf(7))   // the app wrote it in an earlier run (logged)
        fs.writeBytes(box3d, "Zelda.png", byteArrayOf(7))    // hand-placed: never logged
        val logged = mutableSetOf("Roms/GB/.media/boxart/Tetris.png")
        val rig = Rig(this, fs = fs, logged = logged)
        rig.http.on("romnom=", found("box-2D" to "https://m/box.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART), zelda.copy(have = Scrape.HAS_ART)), replace = true)
        assertNull(fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertNotNull(fs.bytesAt("Home/Roms/GB/.media/boxart/Zelda.png"))
        assertNotNull(fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
        assertTrue("Roms/GB/.media/boxart/Tetris.png" !in logged)
        assertEquals(ArtRefs(box2d = "Home/Roms/GB/.media/boxart2d/Tetris.png"), rig.arts.first { it.first == tetris.gamePath }.second)
    }
}
