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

/** Settings → Storage → Optimize images: every picture of a kind with its own folder in the home tree re-encoded to the current caps (WebP). */
class ArtOptimizeTest {
    private val tetris = Scrape.homeGame("Tetris.gb")
    private val zelda = Scrape.homeGame("Zelda.gb")
    private val media = "Home/Roms/GB/.media"

    private class Rig(
        scope: TestScope, games: List<LibraryGameRef>, val fs: FakeRomsSource = Scrape.homeTree(), more: List<ArtSource> = emptyList(),
        creds: FakeCredentials = FakeCredentials(), pixels: PixelCodec? = null,
    ) {
        val http = FakeHttp().apply { clock = { scope.testScheduler.currentTime } }
        val host = FakeHost(games)
        val art = FakeArtStore()
        val fitter = WebpFitter()
        var androidRefreshed = 0
        val controller = ArtworkController(
            host,
            { auth, onArt, onWritten, _, logged, onOptions, picked ->
                ssEngine(
                    http, fitter, FakeHasher(), fs, Scrape.home, auth, { scope.testScheduler.currentTime }, { delay(it) }, onArt, onWritten,
                    art, { androidRefreshed++ }, more, logged, onOptions, picked, infoFiles = MemoryPrivateFiles(), pixels = pixels,
                )
            },
            creds, FakeRunner(), scope, clock = { scope.testScheduler.currentTime },
        )
        fun log(vararg lines: String) { host.files[ArtworkController.LOG_FILE] = lines.joinToString("") { "$it\n" } }
        fun logged(): Map<String, ArtOrigin?> = WrittenArtLog.decode(host.files[ArtworkController.LOG_FILE]).let { l -> l.entries.associateWith { l.origin(it) } }
    }

    private fun bigPng(b: Int) = WebpFitter.bigPng(b)

    @Test fun the_plan_counts_every_picture_in_the_home_that_is_not_webp_yet() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))
        rig.fs.putMedia("portrait", "Tetris.jpg", bigPng(2))
        rig.fs.putMedia("landscape", "Tetris.webp", WebpFitter.WEBP)   // already WebP
        rig.fs.putMedia("screenshot", "Tetris.png", bigPng(3))
        rig.fs.putMedia("box2d", "Tetris.png", bigPng(3))                // the legacy 2D box folder: never written to
        rig.fs.putMedia("square", "Zelda.png", bigPng(4))                // hand-placed: counted too
        rig.log(
            "Roms/GB/.media/square/Tetris.png\tsteamgriddb\t5\t6", "Roms/GB/.media/portrait/Tetris.jpg\tsteamgriddb\t5\t7",
            "Roms/GB/.media/landscape/Tetris.webp\tsteamgriddb\t5\t8", "Roms/GB/.media/screenshot/Tetris.png\tscreenscraper\t42\tss",
            "Roms/GB/.media/square/Gone.png\tsteamgriddb\t9\t9",          // logged, not on disk
        )
        rig.fs.sizes["$media/square/Zelda.png"] = 100
        val plan = rig.controller.optimizePlan()
        assertEquals(4, plan.files)
        assertEquals(rig.controller.resetSizes().let { it.of(ArtSlot.SQUARE) + it.of(ArtSlot.PORTRAIT) + it.of(ArtSlot.SCREENSHOT) } + 100, plan.bytes)
        assertEquals(OptimizePlan(0, 0), Rig(this, listOf(tetris)).controller.optimizePlan())
    }

    @Test fun optimize_converts_logged_files_keeps_their_origin_and_updates_the_index_and_the_users_files_stay_unlogged() = runTest {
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
        assertEquals(OptimizeResult(converted = 4, saved = 4L * (40 - WebpFitter.WEBP.size)), r)
        assertEquals(listOf(0 to 4, 1 to 4, 2 to 4, 3 to 4, 4 to 4), steps)
        assertContentEquals(WebpFitter.WEBP, rig.fs.bytesAt("$media/square/Tetris.webp"))
        assertContentEquals(WebpFitter.WEBP, rig.fs.bytesAt("$media/portrait/Tetris.webp"))
        assertNull(rig.fs.bytesAt("$media/square/Tetris.png"))
        assertNull(rig.fs.bytesAt("$media/portrait/Tetris.jpg"))
        assertContentEquals(WebpFitter.WEBP, rig.fs.bytesAt("$media/screenshot/Tetris.webp"))   // ScreenScraper's
        assertNull(rig.fs.bytesAt("$media/screenshot/Tetris.png"))
        assertNull(rig.fs.bytesAt("$media/square/Zelda.png"))
        assertContentEquals(WebpFitter.WEBP, rig.fs.bytesAt("$media/square/Zelda.webp"))   // the user's, still unlogged
        assertEquals(
            mapOf(
                "Roms/GB/.media/square/Tetris.webp" to ArtOrigin(SourceId.SGDB, "5", "6"),
                "Roms/GB/.media/portrait/Tetris.webp" to ArtOrigin(SourceId.SGDB, "5", "7"),
                "Roms/GB/.media/screenshot/Tetris.webp" to ArtOrigin(SourceId.SS, "42", "ss"),
            ),
            rig.logged(),
        )
        val now = rig.host.games.first { it.gamePath == tetris.gamePath }.art
        assertEquals("$media/square/Tetris.webp", now.square)
        assertEquals("$media/portrait/Tetris.webp", now.portrait)
        assertEquals("$media/screenshot/Tetris.webp", now.screenshot)
        assertEquals("$media/square/Zelda.webp", rig.host.games.first { it.gamePath == zelda.gamePath }.art.square)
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

    @Test fun a_kept_or_undecodable_file_is_not_counted_again_until_it_changes() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        val small = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1)
        val broken = bigPng(9)
        rig.fs.putMedia("landscape", "Tetris.png", small)   // the user's, smaller than its WebP
        rig.fs.putMedia("square", "Zelda.png", broken)
        rig.fitter.undecodable = { it.contentEquals(broken) }
        assertEquals(2, rig.controller.optimizePlan().files)
        assertEquals(OptimizeResult(converted = 0, saved = 0, skipped = 1), rig.controller.optimizeArt())
        assertEquals(OptimizePlan(0, 0), rig.controller.optimizePlan())
        assertEquals(OptimizeResult(0, 0), rig.controller.optimizeArt())
        assertTrue(rig.host.files[OptimizeKept.FILE].orEmpty().contains("Roms/GB/.media/landscape/Tetris.png\t"))
        // Remembered across a restart.
        val again = ArtworkController(rig.host, { a, o, w, _, l, op, p ->
            ssEngine(rig.http, rig.fitter, FakeHasher(), rig.fs, Scrape.home, a, { 0L }, { }, o, w, rig.art, { }, emptyList(), l, op, p, infoFiles = MemoryPrivateFiles())
        }, FakeCredentials(), FakeRunner(), this)
        assertEquals(OptimizePlan(0, 0), again.optimizePlan())
        // A file replaced at the same path is looked at again.
        rig.fs.putMedia("landscape", "Tetris.png", bigPng(1))
        rig.fs.stamps["$media/landscape/Tetris.png"] = 99L
        assertEquals(OptimizePlan(1, 1), rig.controller.optimizePlan())
        assertEquals(1, rig.controller.optimizeArt().converted)
        assertNotNull(rig.fs.bytesAt("$media/landscape/Tetris.webp"))
    }

    @Test fun a_converted_user_file_takes_an_app_file_of_the_new_name_as_the_users() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))       // the user's, shown before the app's WebP
        rig.fs.putMedia("square", "Tetris.webp", byteArrayOf(1, 2, 3))
        rig.log("Roms/GB/.media/square/Tetris.webp\tsteamgriddb\t5\t6")
        assertEquals(1, rig.controller.optimizeArt().converted)
        assertContentEquals(WebpFitter.WEBP, rig.fs.bytesAt("$media/square/Tetris.webp"))
        assertNull(rig.fs.bytesAt("$media/square/Tetris.png"))
        assertTrue(rig.logged().isEmpty(), "${rig.logged()}")
    }

    @Test fun pictures_in_game_subfolders_are_found_through_the_library() = runTest {
        val tree = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("GB"), "Home/Roms/GB" to listOf("Hacks"), "Home/Roms/GB/Hacks" to listOf("Mario.gb")),
        )
        val mario = Scrape.homeGame("Mario.gb", dir = "Roms/GB/Hacks")
        val rig = Rig(this, listOf(mario), fs = tree)
        tree.writeBytes(tree.ensurePathFor("Home/Roms/GB/Hacks/.media/portrait"), "Mario.jpg", bigPng(1))
        assertEquals(1, rig.controller.optimizePlan().files)
        assertEquals(1, rig.controller.optimizeArt().converted)
        assertNotNull(tree.bytesAt("Home/Roms/GB/Hacks/.media/portrait/Mario.webp"))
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
        tree.writeBytes(mirror, "Sonic.png", bigPng(7))   // put in the mirror by hand
        rig.log("Roms/.sources/x1/Genesis/.media/portrait/Ecco.png\tsteamgriddb\t5\t6")
        assertEquals(2, rig.controller.optimizeArt().converted)
        assertNotNull(tree.bytesAt("Home/Roms/.sources/x1/Genesis/.media/portrait/Sonic.webp"))
        assertEquals(setOf("Roms/.sources/x1/Genesis/.media/portrait/Ecco.webp"), rig.logged().keys)
        assertContentEquals(bigPng(5), tree.bytesAt(own))
        assertContentEquals(WebpFitter.WEBP, tree.bytesAt("Home/Roms/.sources/x1/Genesis/.media/portrait/Ecco.webp"))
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
        assertEquals(OptimizeResult(converted = 1, saved = 40L - WebpFitter.WEBP.size, stopped = true), r)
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

    @Test fun a_fetch_started_while_optimizing_stops_it_after_the_current_image() = runTest {
        val rig = Rig(this, listOf(tetris.copy(have = Scrape.HAS_ART), zelda))
        rig.http.on("romnom=", Scrape.BOTH)
        rig.http.on("https://m/", Scrape.OK_PNG)
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))
        rig.fs.putMedia("portrait", "Tetris.png", bigPng(2))
        rig.log("Roms/GB/.media/square/Tetris.png\tsteamgriddb\t5\t6", "Roms/GB/.media/portrait/Tetris.png\tsteamgriddb\t5\t7")
        rig.fitter.wait = 1_000
        var result: OptimizeResult? = null
        launch { result = rig.controller.optimizeArt() }
        testScheduler.runCurrent()
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(OptimizeResult(converted = 1, saved = 40L - WebpFitter.WEBP.size, stopped = true), result)
        assertTrue(rig.http.times.isNotEmpty() && rig.http.times.first() in 1_000L until 2_000L, "${rig.http.times}")
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertEquals(1, rig.controller.optimizePlan().files)
    }

    @Test fun reset_asked_for_while_optimizing_waits_only_for_the_current_image() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))
        rig.fs.putMedia("square", "Zelda.png", bigPng(2))
        rig.fs.putMedia("portrait", "Zelda.png", bigPng(3))
        rig.log(
            "Roms/GB/.media/square/Tetris.png\tsteamgriddb\t5\t6", "Roms/GB/.media/square/Zelda.png\tsteamgriddb\t5\t7",
            "Roms/GB/.media/portrait/Zelda.png\tsteamgriddb\t5\t8",
        )
        rig.fitter.wait = 1_000
        var result: OptimizeResult? = null
        launch { result = rig.controller.optimizeArt() }
        testScheduler.runCurrent()
        var resetAt = -1L
        launch { rig.controller.resetArt(null); resetAt = testScheduler.currentTime }
        advanceUntilIdle()
        assertEquals(1_000L, resetAt)
        // The files the Reset deleted are not counted as failures.
        assertEquals(OptimizeResult(converted = 1, saved = 40L - WebpFitter.WEBP.size), result)
        assertTrue(rig.logged().isEmpty(), "${rig.logged()}")
    }

    @Test fun a_change_art_fetch_while_optimizing_waits_only_for_the_current_image() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.http.on("romnom=", Scrape.BOTH)
        rig.http.on("https://m/", Scrape.OK_PNG)
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))
        rig.fs.putMedia("portrait", "Tetris.png", bigPng(2))
        rig.fitter.wait = 1_000
        var result: OptimizeResult? = null
        launch { result = rig.controller.optimizeArt() }
        testScheduler.runCurrent()
        launch { rig.controller.fetchGame(zelda.gamePath, replaceExisting = false, wide = false) {} }
        advanceUntilIdle()
        assertTrue(rig.http.times.isNotEmpty() && rig.http.times.first() in 1_000L until 2_000L, "${rig.http.times}")
        assertEquals(2, result?.converted)
    }

    @Test fun a_picture_with_another_non_webp_file_of_its_name_is_left_as_it_is() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.fs.putMedia("square", "Tetris.png", bigPng(1))     // shown
        rig.fs.putMedia("square", "Tetris.jpg", bigPng(2))     // shown in place of a new WebP once the .png went
        rig.fs.putMedia("portrait", "Tetris.jpg", bigPng(3))
        rig.fs.putMedia("portrait", "Tetris.JPEG", bigPng(4))
        rig.log("Roms/GB/.media/square/Tetris.png\tsteamgriddb\t5\t6", "Roms/GB/.media/portrait/Tetris.jpg\tsteamgriddb\t5\t7")
        assertEquals(OptimizePlan(0, 0), rig.controller.optimizePlan())
        assertEquals(OptimizeResult(0, 0), rig.controller.optimizeArt())
        assertContentEquals(bigPng(1), rig.fs.bytesAt("$media/square/Tetris.png"))
        assertContentEquals(bigPng(2), rig.fs.bytesAt("$media/square/Tetris.jpg"))
        assertContentEquals(bigPng(3), rig.fs.bytesAt("$media/portrait/Tetris.jpg"))
        assertContentEquals(bigPng(4), rig.fs.bytesAt("$media/portrait/Tetris.JPEG"))
        assertNull(rig.fs.bytesAt("$media/square/Tetris.webp"))
        assertNull(rig.fs.bytesAt("$media/portrait/Tetris.webp"))
    }

    @Test fun a_jpeg_or_upper_case_picture_converted_is_shown_as_its_webp_at_once() = runTest {
        val t = tetris.copy(art = ArtRefs(square = "$media/square/Tetris.jpeg", portrait = "$media/portrait/Tetris.PNG"))
        val rig = Rig(this, listOf(t))
        rig.fs.putMedia("square", "Tetris.jpeg", bigPng(1))
        rig.fs.putMedia("portrait", "Tetris.PNG", bigPng(2))
        assertEquals(2, rig.controller.optimizeArt().converted)
        val now = rig.host.games.first { it.gamePath == t.gamePath }.art
        assertEquals("$media/square/Tetris.webp", now.square)
        assertEquals("$media/portrait/Tetris.webp", now.portrait)
    }

    @Test fun without_lossless_webp_screenshots_are_left_as_they_are() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.fitter.lossless = false
        rig.fs.putMedia("screenshot", "Tetris.png", bigPng(1))
        rig.fs.putMedia("square", "Tetris.png", bigPng(2))
        rig.log("Roms/GB/.media/screenshot/Tetris.png\tscreenscraper\t42\tss")
        assertEquals(1, rig.controller.optimizePlan().files)
        assertEquals(1, rig.controller.optimizeArt().converted)
        assertContentEquals(bigPng(1), rig.fs.bytesAt("$media/screenshot/Tetris.png"))
        assertNull(rig.fs.bytesAt("$media/screenshot/Tetris.webp"))
        // Not remembered as kept: with lossless WebP it converts.
        rig.fitter.lossless = true
        assertEquals(1, rig.controller.optimizePlan().files)
    }

    @Test fun android_games_pictures_are_converted_too_and_stay_whose_they_were() = runTest {
        val a = Scrape.androidGame("com.a", "A", hasShot = true)
        val rig = Rig(this, listOf(a))
        rig.art.others["com.a" to ArtSlot.SQUARE] = bigPng(1)
        rig.art.others["com.a" to ArtSlot.PORTRAIT] = WebpFitter.WEBP   // already WebP
        rig.art.others["com.a" to ArtSlot.WHEEL] = bigPng(2)
        rig.art.files["com.a"] = bigPng(3)                                  // the screenshot
        rig.art.others["com.a" to ArtSlot.LANDSCAPE] = bigPng(4)
        rig.art.handPlaced += "com.a" to ArtSlot.LANDSCAPE                 // the user's: converted, still the user's
        rig.art.others["com.gone" to ArtSlot.SQUARE] = bigPng(5)            // no such game in the library
        assertEquals(OptimizePlan(5, 200), rig.controller.optimizePlan())
        assertEquals(5, rig.controller.optimizeArt().converted)
        assertContentEquals(WebpFitter.WEBP, rig.art.others["com.a" to ArtSlot.SQUARE])
        assertContentEquals(WebpFitter.WEBP, rig.art.others["com.a" to ArtSlot.WHEEL])
        assertContentEquals(WebpFitter.WEBP, rig.art.files["com.a"])
        assertContentEquals(WebpFitter.WEBP, rig.art.others["com.a" to ArtSlot.LANDSCAPE])
        assertContentEquals(WebpFitter.WEBP, rig.art.others["com.gone" to ArtSlot.SQUARE])
        assertTrue(("com.a" to ArtSlot.LANDSCAPE) in rig.art.handPlaced)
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

    @Test fun screenScrapers_box_wheel_mix_and_screenshot_are_optimized_and_a_tiny_screenshot_stays_png() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        val tiny = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1)   // a small pixel-art PNG: its WebP would be larger
        for (folder in listOf("boxart", "boxart2d", "wheel", "mix")) rig.fs.putMedia(folder, "Tetris.png", bigPng(1))
        rig.fs.putMedia("screenshot", "Tetris.png", bigPng(2))
        rig.fs.putMedia("screenshot", "Zelda.png", tiny)
        rig.log(
            "Roms/GB/.media/boxart/Tetris.png\tscreenscraper\t42\tbox-3D", "Roms/GB/.media/mix/Tetris.png\tdevice",
            "Roms/GB/.media/screenshot/Zelda.png\tscreenscraper\t43\tss",
        )
        assertEquals(6, rig.controller.optimizePlan().files)
        assertEquals(OptimizeResult(converted = 5, saved = 5L * (40 - WebpFitter.WEBP.size)), rig.controller.optimizeArt())
        for (folder in listOf("boxart", "boxart2d", "wheel", "mix", "screenshot")) {
            assertEquals(listOf("Tetris.webp"), rig.fs.childNames("$media/$folder")!!.filter { it.startsWith("Tetris") }, folder)
        }
        assertContentEquals(tiny, rig.fs.bytesAt("$media/screenshot/Zelda.png"))
        assertEquals(ArtOrigin(ScrapeEngine.MIX_ORIGIN), rig.logged()["Roms/GB/.media/mix/Tetris.webp"])
        assertEquals(ArtOrigin(SourceId.SS, "42", "box-3D"), rig.logged()["Roms/GB/.media/boxart/Tetris.webp"])
        assertTrue("Roms/GB/.media/boxart2d/Tetris.webp" !in rig.logged())   // the user's
        val art = rig.host.games.first { it.gamePath == tetris.gamePath }.art
        assertEquals("$media/mix/Tetris.webp", art.mix)
        assertEquals("$media/screenshot/Tetris.webp", art.screenshot)
        assertEquals(OptimizePlan(0, 0), rig.controller.optimizePlan())   // the tiny one is remembered
    }

    @Test fun a_hero_and_a_grid_keep_their_own_caps_and_a_moved_hand_placed_hero_is_left_alone() = runTest {
        val fitter = object : ImageFitter {
            val caps = mutableListOf<ArtCap>()
            override suspend fun fit(image: ByteArray, cap: ArtCap): FittedImage? { caps += cap; return FittedImage(WebpFitter.WEBP, cap.force!!) }
        }
        val fs = Scrape.homeTree()
        val host = FakeHost(listOf(tetris, zelda))
        val controller = ArtworkController(host, { a, o, w, _, l, op, p ->
            ssEngine(FakeHttp(), fitter, FakeHasher(), fs, Scrape.home, a, { 0L }, { }, o, w, FakeArtStore(), { }, emptyList(), l, op, p, infoFiles = MemoryPrivateFiles())
        }, FakeCredentials(), FakeRunner(), this)
        fs.putMedia("screenshot", "Tetris.jpg", bigPng(1))   // SteamGridDB's hero
        fs.putMedia("boxart2d", "Tetris.jpg", bigPng(2))     // SteamGridDB's grid
        fs.putMedia("screenshot", "Zelda.jpg", bigPng(3))    // a hand-placed hero the one-time move kept
        fs.putMedia("hero", "Zelda.png", bigPng(4))          // the hero kind's own file, the user's
        host.files[ArtworkController.LOG_FILE] = "Roms/GB/.media/screenshot/Tetris.jpg\tsteamgriddb\t5\th\nRoms/GB/.media/boxart2d/Tetris.jpg\tsteamgriddb\t5\tg\n"
        host.files[MovedHeroes.FILE] = "Roms/GB/.media/screenshot/Zelda.jpg\n"
        assertEquals(3, controller.optimizeArt().converted)
        assertEquals(listOf(ArtCaps.of(ArtSlot.GRID), ArtCaps.of(ArtSlot.HERO), ArtCaps.of(ArtSlot.HERO)), fitter.caps.sortedBy { it.maxW })
        assertEquals(ArtCap(1920, 620, ArtEncoding.WEBP, 80), ArtCaps.of(ArtSlot.HERO))
        assertNotNull(fs.bytesAt("$media/hero/Zelda.webp"))
        assertNull(fs.bytesAt("$media/hero/Zelda.png"))
        assertNotNull(fs.bytesAt("$media/screenshot/Zelda.jpg"))
        assertEquals(OptimizePlan(0, 0), controller.optimizePlan())
    }

    /**
     * Mix pictures by their last byte: [MARGINS] decodes to a Mix with clear sides, [TIGHT] to one without; what it
     * encodes is [TRIMMED], a WebP that decodes tight.
     */
    private class MixPixels : PixelCodec {
        val encoded = mutableListOf<ArgbImage>()
        override suspend fun decode(image: ByteArray): ArgbImage {
            val img = ArgbImage(MixCompositor.W, MixCompositor.H)
            val margin = if (image.last() == MARGINS) 40 else 0
            for (y in 0 until img.height) for (x in margin until img.width - margin) img.pixels[y * img.width + x] = -1
            return img
        }
        override suspend fun encodeWebp(image: ArgbImage, quality: Int): ByteArray { encoded += image; return TRIMMED }
        companion object {
            const val MARGINS: Byte = 'M'.code.toByte()
            const val TIGHT: Byte = 'T'.code.toByte()
            fun webp(last: Byte) = WebpFitter.WEBP + ByteArray(30) + last
            val TRIMMED = webp(TIGHT)
        }
    }

    // An already-WebP Mix is looked at only for its clear sides: counted apart from the bytes to save, trimmed in place
    // when it has them, and remembered either way so the next run doesn't decode it again.
    @Test fun a_webp_mix_is_trimmed_in_place_once_and_remembered() = runTest {
        val pixels = MixPixels()
        val rig = Rig(this, listOf(tetris, zelda), pixels = pixels)
        rig.fs.putMedia("mix", "Tetris.webp", MixPixels.webp(MixPixels.MARGINS))
        rig.fs.putMedia("mix", "Zelda.webp", MixPixels.webp(MixPixels.TIGHT))
        assertEquals(OptimizePlan(2, 0, trims = 2), rig.controller.optimizePlan())
        val r = rig.controller.optimizeArt()
        assertEquals(1, r.converted)
        assertContentEquals(MixPixels.TRIMMED, rig.fs.bytesAt("$media/mix/Tetris.webp"))
        assertEquals(MixCompositor.W - 80, pixels.encoded.single().width)
        assertContentEquals(MixPixels.webp(MixPixels.TIGHT), rig.fs.bytesAt("$media/mix/Zelda.webp"))   // never re-encoded
        assertEquals(listOf("Tetris.webp", "Zelda.webp"), rig.fs.childNames("$media/mix")!!.sorted())
        assertEquals(OptimizePlan(0, 0), rig.controller.optimizePlan())
    }

    // A Mix in PNG is placed on the mix canvas, its clear sides cut, and saved as WebP.
    @Test fun a_png_mix_becomes_a_trimmed_webp() = runTest {
        val pixels = MixPixels()
        val rig = Rig(this, listOf(tetris), pixels = pixels)
        rig.fs.putMedia("mix", "Tetris.png", bigPng(1) + MixPixels.MARGINS)
        assertEquals(1, rig.controller.optimizeArt().converted)
        assertEquals(listOf("Tetris.webp"), rig.fs.childNames("$media/mix"))
        assertEquals(MixCompositor.W - 80, pixels.encoded.single().width)
        assertEquals(OptimizePlan(0, 0), rig.controller.optimizePlan())
    }
}

/** The folder at the slash path [path] (`Home/...`), made as needed. */
private suspend fun FakeRomsSource.ensurePathFor(path: String): ContentRef = ensurePath(Scrape.home, path.removePrefix("Home/").split('/'))!!
