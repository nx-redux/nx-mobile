package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.MemoryPrivateFiles
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tools → Artwork → Optimize images: the app's own SteamGridDB art re-encoded to the current caps (WebP). */
class ArtOptimizeTest {
    private val tetris = Scrape.homeGame("Tetris.gb")
    private val zelda = Scrape.homeGame("Zelda.gb")
    private val media = "Home/Roms/GB/.media"

    /**
     * Fits every forced-WebP cap to [WEBP] (12 bytes) and anything else as it came, as [FakeFitter]; [undecodable] ones
     * are null; [webp] false: SteamGridDB's kinds come out as PNG, as before WebP. [wait]: virtual time per fit.
     */
    private class ShrinkFitter(var undecodable: (ByteArray) -> Boolean = { false }) : ImageFitter {
        var webp = true
        var wait = 0L
        val fitted = mutableListOf<ByteArray>()
        override suspend fun fit(image: ByteArray, cap: ArtCap): FittedImage? {
            if (wait > 0) delay(wait)
            if (image.isEmpty() || undecodable(image)) return null
            fitted += image
            if (cap.force == ArtEncoding.WEBP) return if (webp) FittedImage(WEBP, ArtEncoding.WEBP) else FittedImage(image, ArtEncoding.PNG)
            val type = imageTypeOf(image)
            return FittedImage(image, ArtFit.encoding(type, hasAlpha = type != ImageType.JPEG, cap))
        }
        companion object { val WEBP = "RIFF\u0000\u0000\u0000\u0000WEBP".encodeToByteArray() }
    }

    private class Rig(scope: TestScope, games: List<LibraryGameRef>, val fs: FakeRomsSource = Scrape.homeTree(), more: List<ArtSource> = emptyList(), creds: FakeCredentials = FakeCredentials()) {
        val http = FakeHttp().apply { clock = { scope.testScheduler.currentTime } }
        val host = FakeHost(games)
        val art = FakeArtStore()
        val fitter = ShrinkFitter()
        var androidRefreshed = 0
        val controller = ArtworkController(
            host,
            { auth, onArt, onWritten, _, logged, onOptions, picked ->
                ssEngine(
                    http, fitter, FakeHasher(), fs, Scrape.home, auth, { scope.testScheduler.currentTime }, { delay(it) }, onArt, onWritten,
                    art, { androidRefreshed++ }, more, logged, onOptions, picked, infoFiles = MemoryPrivateFiles(),
                )
            },
            creds, FakeRunner(), scope, clock = { scope.testScheduler.currentTime },
        )
        fun log(vararg lines: String) { host.files[ArtworkController.LOG_FILE] = lines.joinToString("") { "$it\n" } }
        fun logged(): Map<String, ArtOrigin?> = WrittenArtLog.decode(host.files[ArtworkController.LOG_FILE]).let { l -> l.entries.associateWith { l.origin(it) } }
    }

    /** A large PNG: 40 bytes, more than [ShrinkFitter.WEBP]. */
    private fun bigPng(b: Int) = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47) + ByteArray(36) { b.toByte() }

    @Test fun the_plan_counts_only_the_apps_steamgriddb_art_that_is_not_webp_yet() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))
        rig.fs.putMedia("portrait", "Tetris.jpg", bigPng(2))
        rig.fs.putMedia("landscape", "Tetris.webp", ShrinkFitter.WEBP)   // already WebP
        rig.fs.putMedia("screenshot", "Tetris.png", bigPng(3))           // not a WebP kind
        rig.fs.putMedia("square", "Zelda.png", bigPng(4))                // hand-placed: never logged
        rig.log(
            "Roms/GB/.media/square/Tetris.png\tsteamgriddb\t5\t6", "Roms/GB/.media/portrait/Tetris.jpg\tsteamgriddb\t5\t7",
            "Roms/GB/.media/landscape/Tetris.webp\tsteamgriddb\t5\t8", "Roms/GB/.media/screenshot/Tetris.png\tscreenscraper\t42\tss",
            "Roms/GB/.media/square/Gone.png\tsteamgriddb\t9\t9",          // logged, not on disk
        )
        val plan = rig.controller.optimizePlan()
        assertEquals(2, plan.files)
        assertTrue(plan.bytes > 0, "$plan")
        assertEquals(rig.controller.resetSizes().let { it.of(ArtSlot.SQUARE) + it.of(ArtSlot.PORTRAIT) }, plan.bytes)
        assertEquals(OptimizePlan(0, 0), Rig(this, listOf(tetris)).controller.optimizePlan())
    }

    @Test fun optimize_converts_logged_files_keeps_their_origin_and_updates_the_index() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))
        rig.fs.putMedia("portrait", "Tetris.jpg", bigPng(2))
        rig.fs.putMedia("screenshot", "Tetris.png", bigPng(3))
        rig.fs.putMedia("square", "Zelda.png", bigPng(4))   // hand-placed
        rig.log(
            "Roms/GB/.media/square/Tetris.png\tsteamgriddb\t5\t6", "Roms/GB/.media/portrait/Tetris.jpg\tsteamgriddb\t5\t7",
            "Roms/GB/.media/screenshot/Tetris.png\tscreenscraper\t42\tss",
        )
        val steps = mutableListOf<Pair<Int, Int>>()
        val r = rig.controller.optimizeArt { done, total -> steps += done to total }
        assertEquals(OptimizeResult(converted = 2, saved = 2L * (40 - ShrinkFitter.WEBP.size)), r)
        assertEquals(listOf(0 to 2, 1 to 2, 2 to 2), steps)
        assertContentEquals(ShrinkFitter.WEBP, rig.fs.bytesAt("$media/square/Tetris.webp"))
        assertContentEquals(ShrinkFitter.WEBP, rig.fs.bytesAt("$media/portrait/Tetris.webp"))
        assertNull(rig.fs.bytesAt("$media/square/Tetris.png"))
        assertNull(rig.fs.bytesAt("$media/portrait/Tetris.jpg"))
        assertContentEquals(bigPng(3), rig.fs.bytesAt("$media/screenshot/Tetris.png"))
        assertContentEquals(bigPng(4), rig.fs.bytesAt("$media/square/Zelda.png"))
        assertEquals(
            mapOf(
                "Roms/GB/.media/square/Tetris.webp" to ArtOrigin(SourceId.SGDB, "5", "6"),
                "Roms/GB/.media/portrait/Tetris.webp" to ArtOrigin(SourceId.SGDB, "5", "7"),
                "Roms/GB/.media/screenshot/Tetris.png" to ArtOrigin(SourceId.SS, "42", "ss"),
            ),
            rig.logged(),
        )
        val now = rig.host.games.first { it.gamePath == tetris.gamePath }.art
        assertEquals("$media/square/Tetris.webp", now.square)
        assertEquals("$media/portrait/Tetris.webp", now.portrait)
        assertEquals("$media/screenshot/Tetris.png", now.screenshot)
        assertEquals(OptimizePlan(0, 0), rig.controller.optimizePlan())
        assertEquals(OptimizeResult(0, 0), rig.controller.optimizeArt())   // nothing left to do
    }

    @Test fun a_file_that_would_not_get_smaller_is_kept_and_an_undecodable_one_skipped() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        val small = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1)   // 5 bytes: smaller than its WebP
        val broken = bigPng(9)
        rig.fs.putMedia("square", "Tetris.png", small)
        rig.fs.putMedia("square", "Zelda.png", broken)
        rig.fitter.undecodable = { it.contentEquals(broken) }
        rig.log("Roms/GB/.media/square/Tetris.png\tsteamgriddb\t5\t6", "Roms/GB/.media/square/Zelda.png\tsteamgriddb\t5\t7")
        assertEquals(OptimizeResult(converted = 0, saved = 0, skipped = 1), rig.controller.optimizeArt())
        assertContentEquals(small, rig.fs.bytesAt("$media/square/Tetris.png"))
        assertContentEquals(broken, rig.fs.bytesAt("$media/square/Zelda.png"))
        assertNull(rig.fs.bytesAt("$media/square/Tetris.webp"))
        assertEquals(setOf("Roms/GB/.media/square/Tetris.png", "Roms/GB/.media/square/Zelda.png"), rig.logged().keys)
    }

    @Test fun a_hand_placed_webp_beside_the_logged_file_is_never_written_over() = runTest {
        val rig = Rig(this, listOf(tetris))
        val mine = byteArrayOf(7, 7)
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))
        rig.fs.putMedia("square", "Tetris.webp", mine)
        rig.log("Roms/GB/.media/square/Tetris.png\tsteamgriddb\t5\t6")
        assertEquals(0, rig.controller.optimizeArt().converted)
        assertContentEquals(mine, rig.fs.bytesAt("$media/square/Tetris.webp"))
        assertNotNull(rig.fs.bytesAt("$media/square/Tetris.png"))
    }

    @Test fun an_extra_folders_own_art_is_kept_and_its_home_mirror_converted() = runTest {
        val own = "Extra/Genesis/.media/square/Sonic.png"
        val tree = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("GB"), "Home/Roms/GB" to listOf("Tetris.gb"),
                "Extra" to listOf("Genesis"), "Extra/Genesis" to listOf("Sonic.md", "Ecco.md", ".media"), "Extra/Genesis/.media" to listOf("square"),
                "Extra/Genesis/.media/square" to listOf("Sonic.png"),
            ),
            bytes = mapOf(own to bigPng(5)),
        )
        val sonic = Scrape.extraGame("Sonic.md", "MD").copy(art = ArtRefs(square = own))
        val ecco = Scrape.extraGame("Ecco.md", "MD")
        val rig = Rig(this, listOf(sonic, ecco), fs = tree)
        val mirror = tree.ensurePathFor("Home/Roms/.sources/x1/Genesis/.media/portrait")
        tree.writeBytes(mirror, "Ecco.png", bigPng(6))
        rig.log("Roms/.sources/x1/Genesis/.media/portrait/Ecco.png\tsteamgriddb\t5\t6")
        assertEquals(1, rig.controller.optimizeArt().converted)
        assertContentEquals(bigPng(5), tree.bytesAt(own))
        assertContentEquals(ShrinkFitter.WEBP, tree.bytesAt("Home/Roms/.sources/x1/Genesis/.media/portrait/Ecco.webp"))
        assertEquals("Home/Roms/.sources/x1/Genesis/.media/portrait/Ecco.webp", rig.host.games.first { it.gamePath == ecco.gamePath }.art.portrait)
        assertEquals(own, rig.host.games.first { it.gamePath == sonic.gamePath }.art.square)
    }

    @Test fun stop_ends_after_the_current_file_and_keeps_what_is_done() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))
        rig.fs.putMedia("square", "Zelda.png", bigPng(2))
        rig.log("Roms/GB/.media/square/Tetris.png\tsteamgriddb\t5\t6", "Roms/GB/.media/square/Zelda.png\tsteamgriddb\t5\t7")
        var stop = false
        val r = rig.controller.optimizeArt(stop = { stop }) { done, _ -> if (done == 1) stop = true }
        assertEquals(OptimizeResult(converted = 1, saved = 40L - ShrinkFitter.WEBP.size, stopped = true), r)
        assertEquals(1, listOf("Tetris", "Zelda").count { rig.fs.bytesAt("$media/square/$it.webp") != null })
        assertEquals(1, listOf("Tetris", "Zelda").count { rig.fs.bytesAt("$media/square/$it.png") != null })
        assertEquals(1, rig.controller.optimizePlan().files)
    }

    @Test fun optimize_is_refused_while_an_art_fetch_runs() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.http.on("romnom=", Scrape.BOTH)
        rig.http.on("https://m/", Scrape.OK_PNG)
        rig.http.latency = 100
        rig.fs.putMedia("square", "Zelda.png", bigPng(2))
        rig.log("Roms/GB/.media/square/Zelda.png\tsteamgriddb\t5\t7")
        rig.controller.fetchConsole(setOf("GB"))
        testScheduler.runCurrent()
        assertEquals(JobPhase.RUNNING, rig.controller.state.value.phase)
        assertEquals(OptimizeResult(0, 0, refused = true), rig.controller.optimizeArt())
        assertNotNull(rig.fs.bytesAt("$media/square/Zelda.png"))
        advanceUntilIdle()
        assertEquals(1, rig.controller.optimizeArt().converted)
    }

    @Test fun a_fetch_asked_for_while_optimizing_waits_for_it_to_end() = runTest {
        val rig = Rig(this, listOf(tetris.copy(have = Scrape.HAS_ART), zelda))
        rig.http.on("romnom=", Scrape.BOTH)
        rig.http.on("https://m/", Scrape.OK_PNG)
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))
        rig.log("Roms/GB/.media/square/Tetris.png\tsteamgriddb\t5\t6")
        rig.fitter.wait = 1_000
        var ended = -1L
        launch { rig.controller.optimizeArt(); ended = testScheduler.currentTime }
        testScheduler.runCurrent()
        rig.controller.fetchMissing()
        testScheduler.advanceTimeBy(500); testScheduler.runCurrent()
        assertTrue(rig.http.calls.isEmpty(), "${rig.http.calls}")   // the job waits
        advanceUntilIdle()
        assertTrue(ended >= 1_000)
        assertTrue(rig.http.times.isNotEmpty() && rig.http.times.first() >= ended, "${rig.http.times} after $ended")
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertNotNull(rig.fs.bytesAt("$media/square/Tetris.webp"))
    }

    @Test fun android_apps_stored_steamgriddb_art_is_converted_too() = runTest {
        val a = Scrape.androidGame("com.a", "A", hasShot = true)
        val rig = Rig(this, listOf(a))
        rig.art.others["com.a" to ArtSlot.SQUARE] = bigPng(1)
        rig.art.others["com.a" to ArtSlot.PORTRAIT] = ShrinkFitter.WEBP   // already WebP
        rig.art.others["com.a" to ArtSlot.WHEEL] = bigPng(2)               // not a WebP kind
        rig.art.files["com.a"] = bigPng(3)
        assertEquals(OptimizePlan(1, 40), rig.controller.optimizePlan())
        assertEquals(1, rig.controller.optimizeArt().converted)
        assertContentEquals(ShrinkFitter.WEBP, rig.art.others["com.a" to ArtSlot.SQUARE])
        assertContentEquals(bigPng(2), rig.art.others["com.a" to ArtSlot.WHEEL])
        assertContentEquals(bigPng(3), rig.art.files["com.a"])
        assertEquals(1, rig.androidRefreshed)   // the console shows the new pictures
        assertEquals(OptimizePlan(0, 0), rig.controller.optimizePlan())
    }

    @Test fun change_art_still_knows_the_converted_file_as_the_fetched_option() = runTest {
        val sg = FakeSource(SourceId.SGDB, slots = setOf(ArtSlot.SQUARE)).apply { offer("Tetris.gb", ArtSlot.SQUARE, "https://g/sq", assetId = "77") }
        val creds = FakeCredentials(devId = "").apply { sgdbKey = "KEY" }
        val rig = Rig(this, listOf(tetris.copy(have = Scrape.HAS_ART)), more = listOf(sg), creds = creds)
        rig.http.on("https://g/", HttpResult(200, bigPng(1)))
        rig.fitter.webp = false   // fetched before WebP: a PNG
        val before = rig.controller.artOptions(tetris.gamePath, replaceExisting = false)
        assertNotNull(rig.fs.bytesAt("$media/square/Tetris.png"))
        val key = assertNotNull(before.currentKeys[ArtSlot.SQUARE])
        rig.fitter.webp = true
        assertEquals(1, rig.controller.optimizeArt().converted)
        assertEquals(key, rig.controller.artOptions(tetris.gamePath, replaceExisting = false).currentKeys[ArtSlot.SQUARE])
    }
}

/** The folder at the slash path [path] (`Home/...`), made as needed. */
private suspend fun FakeRomsSource.ensurePathFor(path: String): ContentRef = ensurePath(Scrape.home, path.removePrefix("Home/").split('/'))!!
