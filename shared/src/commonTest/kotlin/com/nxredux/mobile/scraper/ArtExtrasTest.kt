package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.library.FakeRomsSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tools → Artwork → Settings' optional art (NX Redux `scraper_core.c`): the 2D box beside the 3D one, the wheel, the mix. */
class ArtExtrasTest {
    private class Rig(
        vararg val sources: FakeSource, var extras: ArtExtras = ArtExtras(), val fs: FakeRomsSource = Scrape.homeTree(),
        fitter: ImageFitter = FakeFitter(),
    ) {
        val http = FakeHttp()
        val pixels = FakePixels()
        val arts = mutableListOf<Pair<String, ArtRefs>>()
        val written = mutableListOf<Pair<String, ArtOrigin?>>()
        val warns = mutableListOf<String>()
        val logged = mutableSetOf<String>()
        val log = FakeLoggedArt(logged)
        val engine = ScrapeEngine(
            http, fitter, fs, Scrape.home, sources.toList(), onArt = { p, a -> arts += p to a }, onWritten = { written += it; log.record(it) },
            logged = log, extras = { extras }, pixels = pixels, warn = { warns += it },
        )

        suspend fun run(games: List<LibraryGameRef>, replace: Boolean = false) =
            engine.run(ScrapeState(items = games.map { Scrape.item(it) }), { p -> games.firstOrNull { it.gamePath == p } }, replace) {}

        fun put(folder: String, name: String, bytes: ByteArray) = suspend {
            fs.putMedia(folder, name, bytes)
        }
    }

    private val tetris = Scrape.homeGame("Tetris.gb")
    private val all = setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.WHEEL)
    private fun ss() = FakeSource("ss", slots = all)
    /** A source with the mix slot (ScreenScraper's). */
    private fun ssMix() = FakeSource("ss", slots = all + ArtSlot.MIX)
    private val media = "Home/Roms/GB/.media"

    @Test fun extrasOffKeepTheOldFlow() = runTest {
        val a = ss().apply { offer("Tetris.gb", ArtSlot.BOX_3D, "https://a/3d"); offer("Tetris.gb", ArtSlot.BOX_2D, "https://a/2d"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss"); offer("Tetris.gb", ArtSlot.WHEEL, "https://a/w") }
        val rig = Rig(a)
        rig.http.on("https://a/", Scrape.png(1))
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris)).items.single().status)
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT), a.asked.single().second)
        assertEquals(listOf("https://a/3d", "https://a/ss"), rig.http.calls)   // no 2D beside the 3D box, no wheel, no mix
        assertNull(rig.fs.bytesAt("$media/mix/Tetris.png"))
    }

    @Test fun a_square_hit_is_written_to_square_and_indexed() = runTest {
        val a = FakeSource("sgdb", slots = setOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.SQUARE)).apply {
            offer("Tetris.gb", ArtSlot.BOX_2D, "https://a/2d"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss"); offer("Tetris.gb", ArtSlot.SQUARE, "https://a/sq")
        }
        val rig = Rig(a, fitter = WebpFitter())
        rig.http.on("https://a/", Scrape.png(1))
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris)).items.single().status)
        assertNotNull(rig.fs.bytesAt("$media/square/Tetris.webp"))
        assertEquals("$media/square/Tetris.webp", rig.arts.single().second.square)
    }

    @Test fun a_missing_square_never_makes_a_game_incomplete() = runTest {
        val a = FakeSource("sgdb", slots = setOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.SQUARE)).apply { offer("Tetris.gb", ArtSlot.SQUARE, "https://a/sq") }
        val rig = Rig(a)
        rig.http.on("https://a/", Scrape.png(1))
        assertTrue(ArtHave.of(ArtRefs(box2d = "b", screenshot = "s")).complete)
        val item = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART))).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, item.status to item.reason)
        assertTrue(a.asked.isEmpty())
    }

    @Test fun box2dOnIsFetchedBesideThe3dBox() = runTest {
        val a = ss().apply { offer("Tetris.gb", ArtSlot.BOX_3D, "https://a/3d"); offer("Tetris.gb", ArtSlot.BOX_2D, "https://a/2d"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss") }
        val rig = Rig(a, extras = ArtExtras(box2d = true))
        rig.http.on("https://a/3d", Scrape.png(1)); rig.http.on("https://a/2d", Scrape.png(2)); rig.http.on("https://a/ss", Scrape.png(3))
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.DONE to "ss", item.status to item.reason)
        assertContentEquals(Scrape.png(1).body, rig.fs.bytesAt("$media/boxart/Tetris.png"))
        assertContentEquals(Scrape.png(2).body, rig.fs.bytesAt("$media/boxart2d/Tetris.png"))   // NX Redux's folder
        assertEquals(
            ArtRefs(boxart = "$media/boxart/Tetris.png", box2d = "$media/boxart2d/Tetris.png", screenshot = "$media/screenshot/Tetris.png"),
            rig.arts.single().second,
        )
    }

    @Test fun box2dOnWithoutA3dBoxIsTheBoxAndNoGridIsAsked() = runTest {
        val a = ss().apply { offer("Tetris.gb", ArtSlot.BOX_2D, "https://a/2d"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss") }
        val grids = FakeSource("sgdb", slots = setOf(ArtSlot.GRID, ArtSlot.HERO)).apply { offer("Tetris.gb", ArtSlot.GRID, "https://g/1") }
        val rig = Rig(a, grids, extras = ArtExtras(box2d = true))
        rig.http.on("https://", Scrape.png(1))
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris)).items.single().status)
        assertNotNull(rig.fs.bytesAt("$media/boxart2d/Tetris.png"))
        assertTrue(grids.asked.isEmpty())
    }

    @Test fun box2dAndWheelNeverMakeAGameWithArtFetched() = runTest {
        val a = ss().apply { offer("Tetris.gb", ArtSlot.BOX_2D, "https://a/2d"); offer("Tetris.gb", ArtSlot.WHEEL, "https://a/w") }
        val rig = Rig(a, extras = ArtExtras(box2d = true, wheel = true))
        val item = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART))).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, item.status to item.reason)
        assertTrue(a.asked.isEmpty())
    }

    @Test fun wheelOnComesFromTheFirstSourceWithOne() = runTest {
        val a = ss().apply { offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss"); offer("Tetris.gb", ArtSlot.BOX_3D, "https://a/3d") }
        val b = FakeSource("b", slots = setOf(ArtSlot.WHEEL)).apply { offer("Tetris.gb", ArtSlot.WHEEL, "https://b/w1"); offer("Tetris.gb", ArtSlot.WHEEL, "https://b/w2") }
        val rig = Rig(a, b, extras = ArtExtras(wheel = true))
        rig.http.on("https://b/w1", HttpResult(404, null))
        rig.http.on("https://", Scrape.png(4))
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.DONE to "ss, b", item.status to item.reason)
        assertContentEquals(Scrape.png(4).body, rig.fs.bytesAt("$media/wheel/Tetris.png"))
        assertEquals("Roms/GB/.media/wheel/Tetris.png" to ArtOrigin("b", "Tetris.gb", "https://b/w2"), rig.written.last())
        assertEquals("$media/wheel/Tetris.png", rig.arts.single().second.wheel)
        assertNull(rig.fs.bytesAt("$media/mix/Tetris.png"))   // the wheel alone makes no mix
    }

    @Test fun screenScraperWheelHdFirst() = runTest {
        val fs = Scrape.homeTree()
        val http = FakeHttp()
        val written = mutableListOf<Pair<String, ArtOrigin?>>()
        val ss = ScreenScraperSource(http, FakeHasher(), { ScraperAuth("DEV", "DEVPW") }, { 0L }) {}
        assertTrue(ArtSlot.WHEEL in ss.slots)
        val engine = ScrapeEngine(http, FakeFitter(), fs, Scrape.home, listOf(ss), { _, _ -> }, { written += it }, extras = { ArtExtras(wheel = true) })
        http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/ss.png", "box-3D" to "https://m/3d.png", "wheel" to "https://m/w.png", "wheel-hd" to "https://m/whd.png"))
        http.on("https://m/", Scrape.png(1))
        val end = engine.run(ScrapeState(items = listOf(Scrape.item(tetris))), { tetris }) {}
        assertEquals(ItemStatus.DONE, end.items.single().status)
        assertEquals(listOf("https://m/3d.png", "https://m/ss.png", "https://m/whd.png"), http.calls.filter { it.startsWith("https://m/") })
        assertEquals("Roms/GB/.media/wheel/Tetris.png" to ArtOrigin(SourceId.SS, "42", "wheel-hd/us"), written.last())
        assertNotNull(fs.bytesAt("$media/wheel/Tetris.png"))
    }

    @Test fun aWideRunAsksScreenScraperOnceForAGameLackingOnlyItsWheel() = runTest {
        val fs = Scrape.homeTree()
        val http = FakeHttp()
        val options = mutableListOf<ArtOption>()
        val ss = ScreenScraperSource(http, FakeHasher(), { ScraperAuth("DEV", "DEVPW") }, { 0L }) {}
        val engine = ScrapeEngine(
            http, FakeFitter(), fs, Scrape.home, listOf(ss), { _, _ -> }, { }, extras = { ArtExtras(wheel = true) },
            onOptions = { _, o, _ -> options += o },
        )
        http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/ss.png", "box-3D" to "https://m/3d.png", "wheel" to "https://m/w.png"))
        http.on("https://m/", Scrape.png(1))
        val game = tetris.copy(have = Scrape.HAS_ART)
        engine.run(ScrapeState(items = listOf(Scrape.item(game))), { game }, wide = true) {}
        assertEquals(1, http.count("jeuInfos"))   // the wide pass's slots rode on the wheel's lookup
        assertTrue(options.any { it.slot == ArtSlot.SCREENSHOT && it.source == SourceId.SS }, "$options")
        assertNotNull(fs.bytesAt("$media/wheel/Tetris.png"))
        assertNull(fs.bytesAt("$media/screenshot/Tetris.png"))   // the screenshot hit is only recorded
    }

    @Test fun screenScraperFallsBackToThePlainWheelWhenWheelHdFails() = runTest {
        val fs = Scrape.homeTree()
        val http = FakeHttp()
        val written = mutableListOf<Pair<String, ArtOrigin?>>()
        val ss = ScreenScraperSource(http, FakeHasher(), { ScraperAuth("DEV", "DEVPW") }, { 0L }) {}
        val other = FakeSource("sgdb", slots = setOf(ArtSlot.GRID, ArtSlot.WHEEL)).apply { offer("Tetris.gb", ArtSlot.WHEEL, "https://s/logo") }
        val engine = ScrapeEngine(http, FakeFitter(), fs, Scrape.home, listOf(ss, other), { _, _ -> }, { written += it }, extras = { ArtExtras(wheel = true) })
        http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/ss.png", "box-3D" to "https://m/3d.png", "wheel" to "https://m/w.png", "wheel-hd" to "https://m/whd.png"))
        http.on("https://m/whd.png", HttpResult(404, null))
        http.on("https://", Scrape.png(1))
        assertEquals(ItemStatus.DONE, engine.run(ScrapeState(items = listOf(Scrape.item(tetris))), { tetris }) {}.items.single().status)
        assertEquals(1, http.count("jeuInfos"))   // the same answer, no second lookup
        assertEquals("Roms/GB/.media/wheel/Tetris.png" to ArtOrigin(SourceId.SS, "42", "wheel/us"), written.last())
        assertTrue(other.asked.isEmpty())
    }

    @Test fun aGameLackingItsMixAndWheelAsksForBothThenBuildsTheMixWhenNoneCame() = runTest {
        val rig = Rig(ssMix().apply {
            offer("Tetris.gb", ArtSlot.BOX_3D, "https://a/3d"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss"); offer("Tetris.gb", ArtSlot.WHEEL, "https://a/w")
        }, extras = ArtExtras(wheel = true, mix = true))
        rig.put("boxart", "Tetris.png", byteArrayOf(11))()
        rig.put("screenshot", "Tetris.png", byteArrayOf(12))()
        rig.http.on("https://a/w", Scrape.png(13))
        val item = rig.run(listOf(tetris.copy(have = Scrape.HAS_ART))).items.single()   // has art, but no mix: fetched
        assertEquals(ItemStatus.DONE to "ss", item.status to item.reason)
        assertEquals(setOf(ArtSlot.WHEEL, ArtSlot.MIX), rig.sources[0].asked.single().second)   // no mix offered: built
        assertEquals(listOf("https://a/w"), rig.http.calls)                        // no box or screenshot downloaded again
        assertEquals(listOf(listOf<Byte>(12), listOf<Byte>(11), Scrape.png(13).body!!.toList()), rig.pixels.decoded.map { it.toList() })
        assertContentEquals(FakePixels.MIX_WEBP, rig.fs.bytesAt("$media/mix/Tetris.webp"))
        assertEquals("Roms/GB/.media/mix/Tetris.webp" to ArtOrigin(ScrapeEngine.MIX_ORIGIN), rig.written.last())
        assertEquals(
            ArtRefs(boxart = "$media/boxart/Tetris.png", screenshot = "$media/screenshot/Tetris.png", wheel = "$media/wheel/Tetris.png", mix = "$media/mix/Tetris.webp"),
            rig.arts.single().second,
        )
        // Now it has its mix: a game with art again.
        val again = rig.run(listOf(tetris.copy(have = ArtHave.of(rig.arts.single().second, needMix = true)))).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, again.status to again.reason)
    }

    @Test fun mixUsesTheJustDownloadedArtThe3dBoxBeforeThe2dAndAGridAs2dBox() = runTest {
        val a = ss().apply {
            offer("Tetris.gb", ArtSlot.BOX_3D, "https://a/3d"); offer("Tetris.gb", ArtSlot.BOX_2D, "https://a/2d"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss")
        }
        val rig = Rig(a, extras = ArtExtras(box2d = true, mix = true))
        rig.http.on("https://a/3d", Scrape.png(1)); rig.http.on("https://a/2d", Scrape.png(2)); rig.http.on("https://a/ss", Scrape.png(3))
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris)).items.single().status)
        assertEquals(listOf(Scrape.png(3).body!!.toList(), Scrape.png(1).body!!.toList()), rig.pixels.decoded.map { it.toList() })   // no wheel anywhere: left out
        assertNotNull(rig.fs.bytesAt("$media/mix/Tetris.webp"))
        // A grid as the box: written as the 2D box, so it is the mix's box layer.
        val grid = FakeSource("sgdb", slots = setOf(ArtSlot.GRID)).apply { offer("Tetris.gb", ArtSlot.GRID, "https://g/1") }
        val shots = FakeSource("b", slots = setOf(ArtSlot.SCREENSHOT)).apply { offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://b/ss") }
        val rig2 = Rig(shots, grid, extras = ArtExtras(mix = true))
        rig2.http.on("https://g/", Scrape.png(7)); rig2.http.on("https://b/", Scrape.png(8))
        assertEquals(ItemStatus.DONE, rig2.run(listOf(tetris)).items.single().status)
        assertEquals(listOf(Scrape.png(8).body!!.toList(), Scrape.png(7).body!!.toList()), rig2.pixels.decoded.map { it.toList() })
    }

    @Test fun aMixThatFailsNeverFailsTheGame() = runTest {
        val a = ss().apply { offer("Tetris.gb", ArtSlot.BOX_3D, "https://a/3d"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss") }
        val rig = Rig(a, extras = ArtExtras(mix = true))
        rig.pixels.failEncode = true
        rig.http.on("https://a/", Scrape.png(1))
        assertEquals(ItemStatus.DONE, rig.run(listOf(tetris)).items.single().status)
        assertNull(rig.fs.bytesAt("$media/mix/Tetris.png"))
        assertEquals(1, rig.warns.size)
        assertTrue(rig.written.none { it.first.contains("/mix/") })
    }

    @Test fun aGameLackingOnlyItsMixWithNothingToMakeItFromIsNotFound() = runTest {
        // A box and a screenshot that do not decode: nothing to make the mix from.
        val a = ssMix()   // asked for the mix, has none
        val rig = Rig(a, extras = ArtExtras(mix = true))
        rig.pixels.undecodable = { true }
        rig.put("boxart2d", "Tetris.jpg", byteArrayOf(1))()
        rig.put("screenshot", "Tetris.png", byteArrayOf(2))()
        val item = rig.run(listOf(tetris.copy(have = ArtHave(box = true, box2d = true, screenshot = true)))).items.single()
        assertEquals(ItemStatus.NOT_FOUND to ScrapeEngine.NO_MIX, item.status to item.reason)
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.MIX)), a.asked)
        assertEquals(listOf(listOf<Byte>(2), listOf<Byte>(1)), rig.pixels.decoded.map { it.toList() })
        assertNull(rig.fs.bytesAt("$media/mix/Tetris.png"))
        assertEquals(2, rig.warns.size)
    }

    @Test fun replaceRemakesTheAppsMixButNotAHandPlacedOne() = runTest {
        fun source() = ss().apply { offer("Tetris.gb", ArtSlot.BOX_3D, "https://a/3d"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss") }
        val game = tetris.copy(have = ArtHave(box = true, screenshot = true, mix = true))
        val rig = Rig(source(), extras = ArtExtras(mix = true))
        rig.put("mix", "Tetris.png", byteArrayOf(9))()
        rig.logged += "Roms/GB/.media/mix/Tetris.png"
        rig.log.origins["Roms/GB/.media/mix/Tetris.png"] = ArtOrigin(ScrapeEngine.MIX_ORIGIN)
        rig.http.on("https://a/", Scrape.png(1))
        rig.run(listOf(game), replace = true)
        assertContentEquals(FakePixels.MIX_WEBP, rig.fs.bytesAt("$media/mix/Tetris.webp"))
        // Not in the log: hand-placed, kept (the build never overwrites it, Replace included).
        val rig2 = Rig(source(), extras = ArtExtras(mix = true))
        rig2.put("mix", "Tetris.png", byteArrayOf(9))()
        rig2.http.on("https://a/", Scrape.png(1))
        rig2.run(listOf(game), replace = true)
        assertContentEquals(byteArrayOf(9), rig2.fs.bytesAt("$media/mix/Tetris.png"))
    }

    @Test fun theLegacyBox2dFolderIsStillReadAndBoxart2dWins() = runTest {
        val rig = Rig(ss())
        rig.put("box2d", "Tetris.jpg", byteArrayOf(1))()
        rig.put("screenshot", "Tetris.png", byteArrayOf(2))()
        val item = rig.run(listOf(tetris)).items.single()
        assertEquals(ItemStatus.SKIPPED to ScrapeEngine.HAS_ART, item.status to item.reason)
        assertEquals("$media/box2d/Tetris.jpg", rig.arts.single().second.box2d)
        rig.put("boxart2d", "Tetris.png", byteArrayOf(3))()
        assertEquals("$media/boxart2d/Tetris.png", rig.engine.artOnDisk(tetris).box2d)
    }

    @Test fun replaceWithAGridRemovesTheAppsLegacy2dBox() = runTest {
        val grid = FakeSource("sgdb", slots = setOf(ArtSlot.GRID)).apply { offer("Tetris.gb", ArtSlot.GRID, "https://g/1") }
        val rig = Rig(grid)
        rig.put("box2d", "Tetris.jpg", byteArrayOf(1))()
        rig.logged += "Roms/GB/.media/box2d/Tetris.jpg"
        rig.http.on("https://g/", Scrape.png(1))
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true)
        assertNull(rig.fs.bytesAt("$media/box2d/Tetris.jpg"))
        assertEquals("$media/boxart2d/Tetris.png", rig.arts.single().second.box2d)
    }

    @Test fun a_square_written_as_webp_under_replace_removes_the_older_png_and_jpg() = runTest {
        val a = FakeSource("sgdb", slots = setOf(ArtSlot.SQUARE)).apply { offer("Tetris.gb", ArtSlot.SQUARE, "https://a/sq") }
        val rig = Rig(a, fitter = WebpFitter())
        rig.put("square", "Tetris.png", byteArrayOf(7))()
        rig.put("square", "Tetris.jpg", byteArrayOf(8))()
        rig.http.on("https://a/", Scrape.png(1))
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART, art = ArtRefs(square = "$media/square/Tetris.png"))), replace = true)
        assertNotNull(rig.fs.bytesAt("$media/square/Tetris.webp"))
        assertNull(rig.fs.bytesAt("$media/square/Tetris.png"))
        assertNull(rig.fs.bytesAt("$media/square/Tetris.jpg"))
        assertEquals("$media/square/Tetris.webp", rig.arts.single().second.square)
        assertTrue("Roms/GB/.media/square/Tetris.webp" in rig.written.map { it.first })
    }

    @Test fun a_webp_square_on_disk_counts_and_png_wins_over_it() = runTest {
        val a = FakeSource(SourceId.SGDB, slots = setOf(ArtSlot.SQUARE)).apply { offer("Tetris.gb", ArtSlot.SQUARE, "https://a/sq") }
        val rig = Rig(a)
        rig.put("square", "Tetris.webp", byteArrayOf(7))()
        rig.http.on("https://a/", Scrape.png(1))
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)))
        // Without Replace a slot with a file in any read extension is never written over.
        assertEquals(byteArrayOf(7).toList(), rig.fs.bytesAt("$media/square/Tetris.webp")?.toList())
        assertEquals("$media/square/Tetris.webp", rig.arts.single().second.square)
        rig.put("square", "Tetris.png", byteArrayOf(8))()
        assertEquals("$media/square/Tetris.png", rig.engine.artOnDisk(tetris).square)
    }

    @Test fun screenScrapers_box_wheel_and_screenshot_are_written_as_webp_and_replace_their_older_files() = runTest {
        val a = ss().apply {
            offer("Tetris.gb", ArtSlot.BOX_3D, "https://a/3d"); offer("Tetris.gb", ArtSlot.BOX_2D, "https://a/2d")
            offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss"); offer("Tetris.gb", ArtSlot.WHEEL, "https://a/w")
        }
        val fitter = WebpFitter()
        val rig = Rig(a, extras = ArtExtras(box2d = true, wheel = true), fitter = fitter)
        for (folder in listOf("boxart", "boxart2d", "screenshot", "wheel")) rig.put(folder, "Tetris.png", byteArrayOf(9))()
        rig.put("screenshot", "Tetris.jpg", byteArrayOf(8))()
        rig.http.on("https://a/", Scrape.png(1))
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true)
        for (folder in listOf("boxart", "boxart2d", "screenshot", "wheel")) {
            assertContentEquals(WebpFitter.WEBP, rig.fs.bytesAt("$media/$folder/Tetris.webp"), folder)
            assertEquals(listOf("Tetris.webp"), rig.fs.childNames("$media/$folder"), folder)
        }
        assertEquals(
            ArtRefs(boxart = "$media/boxart/Tetris.webp", box2d = "$media/boxart2d/Tetris.webp", screenshot = "$media/screenshot/Tetris.webp", wheel = "$media/wheel/Tetris.webp"),
            rig.arts.single().second,
        )
    }

    @Test fun the_screenshot_is_fitted_lossless_and_the_others_lossy() = runTest {
        val a = ss().apply { offer("Tetris.gb", ArtSlot.BOX_3D, "https://a/3d"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss") }
        val fitter = FakeFitter()
        val rig = Rig(a, fitter = fitter)
        rig.http.on("https://a/", Scrape.png(1))
        rig.run(listOf(tetris))
        assertEquals(setOf(ArtEncoding.WEBP, ArtEncoding.WEBP_LOSSLESS), fitter.caps.mapNotNull { it.force }.toSet())
        assertEquals(ArtEncoding.WEBP_LOSSLESS, fitter.caps.single { it.maxW == 1280 }.force)
    }

    @Test fun an_app_built_webp_mix_is_found_as_the_apps_and_made_again_when_an_input_changes() = runTest {
        val a = ss().apply { offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://a/ss") }
        val rig = Rig(a, extras = ArtExtras(mix = true))
        rig.put("boxart", "Tetris.png", byteArrayOf(11))()
        rig.put("screenshot", "Tetris.png", byteArrayOf(12))()
        rig.put("mix", "Tetris.webp", FakePixels.MIX_WEBP)()
        rig.logged += "Roms/GB/.media/mix/Tetris.webp"
        rig.log.origins["Roms/GB/.media/mix/Tetris.webp"] = ArtOrigin(ScrapeEngine.MIX_ORIGIN)
        rig.http.on("https://a/ss", Scrape.png(13))
        rig.run(listOf(tetris.copy(have = Scrape.HAS_ART)), replace = true)
        assertEquals(listOf(Scrape.png(13).body!!.toList(), listOf<Byte>(11)), rig.pixels.decoded.map { it.toList() })
        assertEquals("Roms/GB/.media/mix/Tetris.webp" to ArtOrigin(ScrapeEngine.MIX_ORIGIN), rig.written.last())
        assertEquals(listOf("Tetris.webp"), rig.fs.childNames("$media/mix"))
    }
}
