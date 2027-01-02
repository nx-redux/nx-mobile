package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.LibraryScanner
import com.nxredux.mobile.library.Sidecars
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.scraper.Scrape.OK_PNG
import com.nxredux.mobile.scraper.Scrape.found
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.MemorySidecarStore
import com.nxredux.mobile.ui.stepUntil
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class ArtworkControllerTest {
    private val tetris = Scrape.homeGame("Tetris.gb")
    private val zelda = Scrape.homeGame("Zelda.gb")
    private val sonic = Scrape.homeGame("Sonic.md", tag = "MD")

    private class Rig(
        scope: TestScope, games: List<LibraryGameRef>, val creds: FakeCredentials = FakeCredentials(), more: List<ArtSource> = emptyList(),
        jobClock: () -> Long = { scope.testScheduler.currentTime }, val fs: FakeRomsSource = Scrape.homeTree(),
        pixels: PixelCodec? = null, engineClock: () -> Long = { scope.testScheduler.currentTime },
        extras: () -> ArtExtras = { ArtExtras() }, home: ContentRef = Scrape.home,
    ) {
        val http = FakeHttp().apply { clock = { scope.testScheduler.currentTime } }
        val host = FakeHost(games)
        val runner = FakeRunner()
        val art = FakeArtStore()
        var androidRefreshed = 0
        val cache = FakeOptionCache()
        val failures = ArrayList<Throwable>()
        val controller = ArtworkController(
            host,
            { auth, onArt, onWritten, _, logged, onOptions, picked ->
                ssEngine(
                    http, FakeFitter(), FakeHasher(), fs, home, auth, engineClock, { delay(it) }, onArt, onWritten,
                    art, { androidRefreshed++ }, more, logged, onOptions, picked, extras = extras, pixels = pixels, infoFiles = MemoryPrivateFiles(),
                )
            },
            creds, runner, scope, clock = jobClock, optionCache = cache, onFailure = { failures += it },
        )

        /** [games]' info remembered as ScreenScraper's misses, so a game with its art is missing no details. */
        suspend fun infoKnown(vararg games: LibraryGameRef) { for (g in games) controller.info!!.markMiss(g.gamePath) }

        /** Every game is found with a screenshot and a 2D box, and every picture downloads. */
        fun answerAll() {
            http.on("romnom=", Scrape.BOTH)
            http.on("https://m/", OK_PNG)
        }
    }

    @Test fun persistedQueueResumes() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        val half = ScrapeState(JobPhase.RUNNING, listOf(Scrape.item(tetris, ItemStatus.DONE), Scrape.item(zelda, ItemStatus.SEARCHING)))
        rig.host.files[ArtworkController.JOB_FILE] = ScrapeJobCodec.encode(half, replace = false)
        rig.http.on("romnom=Zelda.gb", found("ss" to "https://m/z-ss.png", "box-2D" to "https://m/z-box.png"))
        rig.http.on("https://m/", OK_PNG)

        assertTrue(rig.controller.restorePending())
        assertEquals(JobPhase.PAUSED, rig.controller.state.value.phase)
        assertEquals(ItemStatus.WAITING, rig.controller.state.value.items[1].status)

        rig.controller.resume()
        advanceUntilIdle()
        val end = rig.controller.state.value
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), end.items.map { it.status })
        assertEquals(0, rig.http.count("romnom=Tetris.gb"))
        assertEquals(JobPhase.DONE, ScrapeJobCodec.decode(rig.host.files.getValue(ArtworkController.JOB_FILE))!!.first.phase)
        assertEquals(zelda.gamePath to ArtRefs(box2d = "Home/Roms/GB/.media/boxart2d/Zelda.png", screenshot = "Home/Roms/GB/.media/screenshot/Zelda.png"), rig.host.applied.single())
        assertTrue(rig.runner.calls.any { it.first && it.second == "Fetching details 1/2" })
        assertEquals(false to null, rig.runner.calls.last())
        assertFalse(rig.controller.restorePending())   // a finished job is not offered again
    }

    private fun jobSaves(rig: Rig) = rig.host.writes.filter { it.first == ArtworkController.JOB_FILE }.map { ScrapeJobCodec.decode(it.second)!!.first }

    @Test fun aRunningJobIsSavedEveryFewGamesNotPerGame() = runTest {
        val games = (1..12).map { Scrape.homeGame("G$it.gb") }
        val rig = Rig(this, games, jobClock = { 0L })   // no time passes: only the count saves
        rig.answerAll()
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        // The start, the tenth game, the end: not twelve saves.
        assertEquals(listOf(0, ArtworkController.SAVE_EVERY_ITEMS, 12), jobSaves(rig).map { it.done })
    }

    private fun optionSaves(rig: Rig) = rig.host.writes.count { it.first.startsWith("${ArtOptionStore.DIR}/") }

    @Test fun a_jobs_change_art_lists_are_saved_at_its_end_not_per_game() = runTest {
        val games = (1..12).map { Scrape.homeGame("G$it.gb") }
        val rig = Rig(this, games, jobClock = { 0L })
        rig.answerAll()
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertEquals(1, optionSaves(rig))
        val store = ArtOptionStore(rig.host)
        for (g in games) assertNotNull(store.get(g.gamePath), g.gamePath)
    }

    @Test fun a_running_jobs_change_art_lists_reach_the_file_when_the_app_stops_and_on_pause() = runTest {
        val rig = Rig(this, listOf(tetris, zelda, sonic), jobClock = { 0L })
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchMissing()
        stepUntil({ rig.controller.state.value.done >= 1 }) { testScheduler.advanceTimeBy(50) }
        assertEquals(0, optionSaves(rig))
        rig.controller.flushOptions()
        assertNotNull(ArtOptionStore(rig.host).get(tetris.gamePath))
        stepUntil({ rig.controller.state.value.done >= 2 }) { testScheduler.advanceTimeBy(50) }
        rig.controller.pause()
        advanceUntilIdle()
        assertNotNull(ArtOptionStore(rig.host).get(zelda.gamePath))
    }

    @Test fun aSlowJobIsSavedAfterSomeSecondsEvenBeforeTenGames() = runTest {
        var now = 0L
        val rig = Rig(this, listOf(tetris, zelda, sonic), jobClock = { now += ArtworkController.SAVE_EVERY_MS; now })   // each game outlasts the interval
        rig.answerAll()
        rig.controller.fetchMissing()
        advanceUntilIdle()
        val saves = jobSaves(rig)
        // The start, each game once the next one is fetched, then the end (the last game's finish is shown with it).
        assertEquals(listOf(0, 1, 2, 3), saves.map { it.done })
        assertEquals(JobPhase.PAUSED, saves[1].phase)   // saved running: decoded as paused
        assertEquals(JobPhase.DONE, saves.last().phase)
    }

    @Test fun pauseSavesTheJobAtOnce() = runTest {
        val rig = Rig(this, listOf(tetris, zelda, sonic))
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchMissing()
        stepUntil({ rig.controller.state.value.done >= 1 }) { testScheduler.advanceTimeBy(50) }
        rig.controller.pause()
        advanceUntilIdle()
        val last = jobSaves(rig).last()
        assertEquals(JobPhase.PAUSED, last.phase); assertTrue(last.done >= 1)
    }

    @Test fun aNewJobIsPersistedBeforeItsFirstGameFinishes() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.host.files[ArtworkController.JOB_FILE] = ScrapeJobCodec.encode(ScrapeState(JobPhase.DONE, listOf(Scrape.item(sonic, ItemStatus.DONE))), replace = false)
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchMissing()
        testScheduler.runCurrent()
        assertEquals(0, rig.controller.state.value.done)
        // The process dies here: the saved queue is the new job's, offered again as paused.
        val (saved, _) = ScrapeJobCodec.decode(rig.host.files.getValue(ArtworkController.JOB_FILE))!!
        assertEquals(listOf(tetris.gamePath, zelda.gamePath), saved.items.map { it.gamePath })
        assertEquals(JobPhase.PAUSED, saved.phase)
    }

    @Test fun resetDeletesOnlyLoggedFiles() = runTest {
        val rig = Rig(this, listOf(tetris, sonic))
        val media = rig.fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media"))!!
        rig.fs.writeBytes(media, "Other.png", byteArrayOf(7))   // hand-placed
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        rig.http.on("romnom=Sonic.md", found("ss" to "https://m/s-ss.png", "box-2D" to "https://m/s-box.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        val logged = rig.host.files.getValue(ArtworkController.LOG_FILE).lines().filter { it.isNotBlank() }
        assertEquals(6, logged.size)   // two pictures and the info file (its saved match) per game
        assertTrue("Roms/GB/.media/boxart2d/Tetris.png\tscreenscraper\t42\tbox-2D/us" in logged, "$logged")
        assertTrue("Roms/GB/.media/info/Tetris.json" in logged, "$logged")

        assertEquals(ResetResult(3), rig.controller.resetArt(setOf("MD")))
        assertNull(rig.fs.bytesAt("Home/Roms/MD/.media/boxart2d/Sonic.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/MD/.media/screenshot/Sonic.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
        assertEquals(sonic.gamePath to ArtRefs(), rig.host.applied.last())

        assertEquals(ResetResult(3), rig.controller.resetArt(null))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/Other.png"))
        assertEquals(tetris.gamePath to ArtRefs(), rig.host.applied.last())
        assertEquals("", rig.host.files.getValue(ArtworkController.LOG_FILE).trim())
        assertEquals(ResetResult(0), rig.controller.resetArt(null))
    }

    @Test fun resetDeletesTypedAndLegacyMix() = runTest {
        // A log from before the mix was dropped (path-only lines) plus typed lines (a 2D box in the legacy box2d/, the
        // wheel, the device-made mix); one screenshot was never logged. By console, so every path must be a known one.
        val rig = Rig(this, listOf(tetris))
        val media = rig.fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media"))!!
        rig.fs.writeBytes(media, "Tetris.png", byteArrayOf(1))
        rig.fs.putMedia("boxart", "Tetris.png", byteArrayOf(2))
        rig.fs.putMedia("box2d", "Tetris.jpg", byteArrayOf(3))
        rig.fs.putMedia("screenshot", "Tetris.png", byteArrayOf(4))
        rig.fs.putMedia("boxart2d", "Tetris.png", byteArrayOf(5))
        rig.fs.putMedia("wheel", "Tetris.png", byteArrayOf(6))
        rig.fs.putMedia("mix", "Tetris.png", byteArrayOf(7))
        rig.host.files[ArtworkController.LOG_FILE] =
            "Roms/GB/.media/Tetris.png\nRoms/GB/.media/boxart/Tetris.png\nRoms/GB/.media/box2d/Tetris.jpg\tscreenscraper\t42\tbox-2D/us\n" +
                "Roms/GB/.media/boxart2d/Tetris.png\tscreenscraper\t42\tbox-2D/us\nRoms/GB/.media/wheel/Tetris.png\tsteamgriddb\t5\t6\n" +
                "Roms/GB/.media/mix/Tetris.png\tdevice\t\t\n"
        assertEquals(ResetResult(6), rig.controller.resetArt(setOf("GB")))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/box2d/Tetris.jpg"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/wheel/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/mix/Tetris.png"))
        assertEquals("", rig.host.files.getValue(ArtworkController.LOG_FILE).trim())
        assertEquals(listOf("screenshot"), rig.fs.childNames("Home/Roms/GB/.media"))   // the emptied slot folders went
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
        assertEquals(tetris.gamePath to ArtRefs(screenshot = "Home/Roms/GB/.media/screenshot/Tetris.png"), rig.host.applied.single())
    }

    /** Tetris with a logged screenshot, wheel and mix (the app's) on disk. */
    private suspend fun TestScope.loggedShotWheelMix(): Rig {
        val rig = Rig(this, listOf(tetris))
        rig.fs.putMedia("screenshot", "Tetris.png", byteArrayOf(1))
        rig.fs.putMedia("wheel", "Tetris.png", byteArrayOf(2))
        rig.fs.putMedia("mix", "Tetris.png", byteArrayOf(3))
        rig.host.files[ArtworkController.LOG_FILE] =
            "Roms/GB/.media/screenshot/Tetris.png\tscreenscraper\t42\tss\nRoms/GB/.media/wheel/Tetris.png\tsteamgriddb\t5\t6\n" +
                "Roms/GB/.media/mix/Tetris.png\tdevice\t\t\n"
        return rig
    }

    @Test fun reset_deletes_only_the_chosen_kinds() = runTest {
        val rig = loggedShotWheelMix()
        assertEquals(ResetResult(1), rig.controller.resetArt(setOf("GB"), setOf(ArtSlot.WHEEL)))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/wheel/Tetris.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
        assertEquals(
            setOf("Roms/GB/.media/screenshot/Tetris.png", "Roms/GB/.media/mix/Tetris.png"),
            WrittenArtLog.decode(rig.host.files.getValue(ArtworkController.LOG_FILE)).entries,
        )
        // Every console: the same kinds only.
        assertEquals(ResetResult(1), rig.controller.resetArt(null, setOf(ArtSlot.SCREENSHOT)))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
    }

    @Test fun reset_sizes_and_deletes_landscape_and_portrait_art_by_kind() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.fs.putMedia("landscape", "Tetris.png", byteArrayOf(1))
        rig.fs.putMedia("portrait", "Tetris.png", byteArrayOf(2))
        rig.host.files[ArtworkController.LOG_FILE] =
            "Roms/GB/.media/landscape/Tetris.png\tsteamgriddb\t5\t6\nRoms/GB/.media/portrait/Tetris.png\tsteamgriddb\t5\t7\n"
        val sizes = rig.controller.resetSizes()
        assertTrue(sizes.of(ArtSlot.LANDSCAPE) > 0 && sizes.of(ArtSlot.PORTRAIT) > 0, "$sizes")
        assertEquals(0L, sizes.of(ArtSlot.SCREENSHOT))   // never counted as a screenshot
        assertEquals(ResetResult(1), rig.controller.resetArt(null, setOf(ArtSlot.LANDSCAPE)))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/landscape/Tetris.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/portrait/Tetris.png"))
        assertNull(rig.host.applied.last().second.landscape)
        assertEquals("Home/Roms/GB/.media/portrait/Tetris.png", rig.host.applied.last().second.portrait)
        assertEquals(ResetResult(1), rig.controller.resetArt(null, setOf(ArtSlot.PORTRAIT)))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/portrait/Tetris.png"))
    }

    @Test fun reset_by_console_sizes_and_deletes_logged_webp_art() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.fs.putMedia("square", "Tetris.webp", byteArrayOf(1, 2))
        rig.fs.putMedia("portrait", "Tetris.webp", byteArrayOf(3))   // hand-placed: never logged
        rig.host.files[ArtworkController.LOG_FILE] = "Roms/GB/.media/square/Tetris.webp\tsteamgriddb\t5\t6\n"
        assertTrue(rig.controller.resetSizes().of(ArtSlot.SQUARE) > 0)
        assertEquals(ResetResult(1), rig.controller.resetArt(setOf("GB"), setOf(ArtSlot.SQUARE)))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/square/Tetris.webp"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/portrait/Tetris.webp"))
        assertEquals("Home/Roms/GB/.media/portrait/Tetris.webp", rig.host.applied.last().second.portrait)
        assertEquals(listOf("portrait"), rig.fs.childNames("Home/Roms/GB/.media"))   // the emptied square/ went
    }

    @Test fun delete_removes_every_extension_webp_included() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.fs.putMedia("square", "Tetris.webp", byteArrayOf(1))
        rig.fs.putMedia("square", "Tetris.png", byteArrayOf(2))
        assertTrue(rig.controller.deleteArt(tetris.gamePath, ArtSlot.SQUARE))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/square/Tetris.webp"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/square/Tetris.png"))
        assertNull(rig.host.applied.last().second.square)
    }

    @Test fun reset_keeps_hand_placed_art() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.fs.putMedia("wheel", "Tetris.png", byteArrayOf(1))
        rig.fs.putMedia("wheel", "Zelda.png", byteArrayOf(2))   // hand-placed: never logged
        rig.host.files[ArtworkController.LOG_FILE] = "Roms/GB/.media/wheel/Tetris.png\tsteamgriddb\t5\t6\n"
        assertEquals(ResetResult(1), rig.controller.resetArt(null, setOf(ArtSlot.WHEEL)))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/wheel/Tetris.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/wheel/Zelda.png"))
    }

    @Test fun a_mix_stays_unless_chosen() = runTest {
        val rig = loggedShotWheelMix()
        assertEquals(ResetResult(1), rig.controller.resetArt(setOf("GB"), setOf(ArtSlot.SCREENSHOT)))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/mix/Tetris.png"))
        assertEquals(ResetResult(1), rig.controller.resetArt(setOf("GB"), setOf(ArtSlot.MIX)))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/mix/Tetris.png"))
    }

    @Test fun a_kinds_reset_keeps_info_files_and_clears_only_those_kinds_picks() = runTest {
        val rig = loggedShotWheelMix()
        val info = rig.controller.info!!
        assertTrue(info.put(tetris, StoredGameInfo(synopsis = "Blocks fall.", ssId = "42", fetchedAt = 1L)))
        val store = ArtOptionStore(rig.host)
        store.setPick(tetris.gamePath, ArtSlot.WHEEL, ArtOptionStore.CLEARED)
        store.setPick(tetris.gamePath, ArtSlot.SCREENSHOT, "${SourceId.SS}/SCREENSHOT/us")
        rig.controller.resetArt(null, setOf(ArtSlot.WHEEL))
        assertEquals("Blocks fall.", info.read(tetris)?.synopsis)
        assertEquals(setOf(ArtSlot.SCREENSHOT), ArtOptionStore(rig.host).pickedSlots(tetris.gamePath))
    }

    @Test fun reset_of_every_kind_keeps_only_the_picked_match_ids() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        val info = rig.controller.info!!
        assertTrue(info.put(tetris, StoredGameInfo(synopsis = "Blocks fall.", ssId = "42", fetchedAt = 1L, sgdbId = "7", sgdbPicked = true)))
        assertTrue(info.put(zelda, StoredGameInfo(synopsis = "A link.", ssId = "9", fetchedAt = 1L)))
        assertEquals(ResetResult(1), rig.controller.resetArt(setOf("GB")))   // Zelda's; Tetris's is rewritten, not deleted
        assertEquals(StoredGameInfo(sgdbId = "7", sgdbPicked = true), info.read(tetris))
        assertNull(info.read(zelda))
        assertTrue("Roms/GB/.media/info/Tetris.json" in WrittenArtLog.decode(rig.host.files.getValue(ArtworkController.LOG_FILE)).entries)
    }

    @Test fun reset_of_every_kind_keeps_an_info_file_it_cannot_read() = runTest {
        val rig = Rig(this, listOf(tetris))
        assertTrue(rig.controller.info!!.put(tetris, StoredGameInfo(ssId = "42", ssPicked = true)))
        val path = "Home/Roms/GB/.media/info/Tetris.json"
        rig.fs.unreadable += path   // it may hold a picked id: never deleted unseen
        rig.controller.info!!.forgetCached()   // read from disk, not the write's cached copy
        assertEquals(ResetResult(0), rig.controller.resetArt(null))
        rig.fs.unreadable -= path
        assertEquals(StoredGameInfo(ssId = "42", ssPicked = true), rig.controller.info!!.read(tetris))
        assertTrue("Roms/GB/.media/info/Tetris.json" in WrittenArtLog.decode(rig.host.files.getValue(ArtworkController.LOG_FILE)).entries)
    }

    @Test fun reset_of_android_keeps_only_its_picked_match_ids() = runTest {
        val a = Scrape.androidGame("com.a/.Main", "A")
        val b = Scrape.androidGame("com.b/.Main", "B")
        val rig = Rig(this, listOf(tetris, a, b))
        val info = rig.controller.info!!
        assertTrue(info.put(a, StoredGameInfo(ssId = "1", ssPicked = true, sgdbId = "2")))
        assertTrue(info.put(b, StoredGameInfo(ssId = "3", sgdbId = "4")))
        rig.controller.resetArt(setOf(ANDROID_CONSOLE_TAG), setOf(ArtSlot.SCREENSHOT))   // a kinds reset: ids untouched
        assertEquals(StoredGameInfo(ssId = "3", sgdbId = "4"), info.read(b))
        rig.controller.resetArt(setOf(ANDROID_CONSOLE_TAG))
        assertEquals(StoredGameInfo(ssId = "1", ssPicked = true), info.read(a))
        assertNull(info.read(b))
    }

    @Test fun a_kinds_reset_of_android_deletes_only_those_pictures() = runTest {
        val a = Scrape.androidGame("com.a/.Main", "A")
        val rig = Rig(this, listOf(tetris, a))
        rig.art.files[a.fileName] = byteArrayOf(1)
        rig.art.others[a.fileName to ArtSlot.WHEEL] = byteArrayOf(2)
        assertEquals(ResetResult(1), rig.controller.resetArt(setOf(ANDROID_CONSOLE_TAG), setOf(ArtSlot.WHEEL)))
        assertNotNull(rig.art.files[a.fileName])
        assertNull(rig.art.others[a.fileName to ArtSlot.WHEEL])
        assertEquals(1, rig.androidRefreshed)
    }

    @Test fun resetRemovesTheSlotFoldersItEmptiedAndMediaWhenNothingIsLeft() = runTest {
        val rig = Rig(this, listOf(tetris, sonic))
        rig.http.on("romnom=", found("ss" to "https://m/ss.png", "box-2D" to "https://m/box.png"))
        rig.http.on("https://m/", OK_PNG)
        val gbMedia = rig.fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media"))!!
        rig.fs.putMedia("screenshot", "Mine.png", byteArrayOf(1))   // hand-placed
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(ResetResult(6), rig.controller.resetArt(null))   // with each game's info file
        fun names(path: String) = rig.fs.childNames(path)
        assertEquals(listOf("Sonic.md"), names("Home/Roms/MD"))           // MD's .media held only art: gone
        assertEquals(listOf("screenshot"), names(gbMedia.value))          // boxart2d/ emptied and removed; the user's file kept
        assertEquals(listOf("Mine.png"), names("Home/Roms/GB/.media/screenshot"))
    }

    @Test fun aFileResetCouldNotDeleteStaysLoggedAndUncounted() = runTest {
        val wheel = "Home/Roms/GB/.media/wheel"
        val fs = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("GB"), "Home/Roms/GB" to listOf("Tetris.gb", ".media"),
                "Home/Roms/GB/.media" to listOf("wheel", "boxart"), wheel to listOf("Tetris.png"), "Home/Roms/GB/.media/boxart" to listOf("Tetris.png"),
            ),
            bytes = mapOf("$wheel/Tetris.png" to byteArrayOf(1), "Home/Roms/GB/.media/boxart/Tetris.png" to byteArrayOf(2)),
            readOnly = setOf(wheel),
        )
        val rig = Rig(this, listOf(tetris), fs = fs)
        rig.host.files[ArtworkController.LOG_FILE] =
            "Roms/GB/.media/wheel/Tetris.png\tsteamgriddb\t5\t6\nRoms/GB/.media/boxart/Tetris.png\tscreenscraper\t42\tbox-3D/us\n"
        assertEquals(ResetResult(1), rig.controller.resetArt(null))
        assertNotNull(fs.bytesAt("$wheel/Tetris.png"))
        assertNull(fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertEquals("Roms/GB/.media/wheel/Tetris.png\tsteamgriddb\t5\t6", rig.host.files.getValue(ArtworkController.LOG_FILE).trim())
        assertEquals(listOf("wheel"), fs.childNames("Home/Roms/GB/.media"))   // still holds the file: kept
        // Still the app's: the next Reset tries it again.
        assertEquals(ResetResult(0), rig.controller.resetArt(null))
        assertEquals("Roms/GB/.media/wheel/Tetris.png\tsteamgriddb\t5\t6", rig.host.files.getValue(ArtworkController.LOG_FILE).trim())
    }

    /** Each run kind on Tetris (art missing, a remembered info miss, an unreadable answer): true when the miss is left. */
    private suspend fun TestScope.missLeftBy(label: String, start: suspend (ArtworkController) -> Unit): Boolean {
        val rig = Rig(this, listOf(tetris))
        rig.controller.info!!.markMiss(tetris.gamePath)
        rig.http.on("romnom=Tetris.gb", Scrape.json(ScraperFixtures.GARBAGE))
        start(rig.controller)
        advanceUntilIdle()
        assertTrue(rig.http.count("romnom=Tetris.gb") > 0, "$label: ${rig.http.calls}")
        return rig.controller.info!!.isMiss(tetris.gamePath)
    }

    @Test fun only_fetch_all_and_replace_runs_ask_a_remembered_info_miss_again() = runTest {
        assertTrue(missLeftBy("Fetch missing") { it.fetchMissing() }, "Fetch missing")
        assertTrue(missLeftBy("console") { it.fetchConsole(setOf("GB")) }, "console")
        assertFalse(missLeftBy("Fetch all") { it.fetchAll(replaceExisting = false) }, "Fetch all")
        assertFalse(missLeftBy("Fetch all, Replace") { it.fetchAll(replaceExisting = true) }, "Fetch all, Replace")
        assertFalse(missLeftBy("console, Replace") { it.fetchConsole(setOf("GB"), replaceExisting = true) }, "console, Replace")
        assertTrue(missLeftBy("one game") { it.fetchGame(tetris.gamePath) }, "one game")
    }

    @Test fun reset_deletes_info_files() = runTest {
        val rig = Rig(this, listOf(tetris, sonic))
        val info = StoredGameInfo("Blocks fall.", "Puzzle", "1989", "Nintendo", "en", "42", 1L)
        val store = rig.controller.info!!
        assertTrue(store.put(tetris, info))
        assertTrue(store.put(sonic, info))
        val handPlaced = rig.fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "info"))!!
        rig.fs.writeText(handPlaced, "Mine.json", "{}")
        assertEquals(info, store.read(tetris))

        assertEquals(ResetResult(1), rig.controller.resetArt(setOf("MD")))
        assertNull(rig.fs.readText(ContentRef("Home/Roms/MD/.media/info/Sonic.json")))
        assertEquals(listOf("Sonic.md"), rig.fs.childNames("Home/Roms/MD"))   // info/ and .media emptied: removed
        assertNull(store.read(sonic))
        assertEquals(info, store.read(tetris))

        assertEquals(ResetResult(1), rig.controller.resetArt(null))
        assertNull(rig.fs.readText(ContentRef("Home/Roms/GB/.media/info/Tetris.json")))
        assertNull(store.read(tetris))
        assertEquals(listOf("Mine.json"), rig.fs.childNames("Home/Roms/GB/.media/info"))
    }

    @Test fun resetByConsoleDeletesOnlyItsGamesArtAndKeepsWhatElseIsOnDisk() = runTest {
        val switched = Scrape.homeGame("Zelda.gb", tag = "GBC", dir = "Roms/GB")   // tag-switched: GBC in GB's folder
        val mario = Scrape.homeGame("Mario.gb")                                      // hidden by reset time
        val rig = Rig(this, listOf(tetris, switched, mario))
        val box = rig.fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media", "boxart"))!!
        rig.fs.writeBytes(box, "Tetris.png", byteArrayOf(7))   // hand-placed variant: never logged
        rig.http.on("romnom=", found("ss" to "https://m/ss.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        rig.host.hidden = listOf(mario); rig.host.games = rig.host.games - mario
        rig.host.applied.clear()

        assertEquals(ResetResult(4), rig.controller.resetArt(setOf("GB")))   // Tetris's and hidden Mario's screenshot and info file
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Zelda.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Mario.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertEquals(
            setOf(tetris.gamePath to ArtRefs(boxart = "Home/Roms/GB/.media/boxart/Tetris.png"), mario.gamePath to ArtRefs()),
            rig.host.applied.toSet(),   // the hand-placed box stays in the index; the GBC game is not touched
        )
        assertEquals(
            setOf("Roms/GB/.media/screenshot/Zelda.png", "Roms/GB/.media/info/Zelda.json"),
            WrittenArtLog.decode(rig.host.files.getValue(ArtworkController.LOG_FILE)).entries,
        )
    }

    @Test fun resetOfAndroidOrAllDeletesTheStoredScreenshotsAndRefreshesTheConsole() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.art.files["com.a/.Main"] = byteArrayOf(1); rig.art.files["com.b/.Main"] = byteArrayOf(2)
        assertEquals(ResetResult(0), rig.controller.resetArt(setOf("GB")))
        assertEquals(2, rig.art.files.size)
        assertEquals(0, rig.androidRefreshed)

        assertEquals(ResetResult(2), rig.controller.resetArt(setOf(ANDROID_CONSOLE_TAG)))
        assertTrue(rig.art.files.isEmpty())
        assertEquals(1, rig.androidRefreshed)

        rig.art.files["com.c/.Main"] = byteArrayOf(3)
        assertEquals(ResetResult(1), rig.controller.resetArt(null))
        assertTrue(rig.art.files.isEmpty())
        assertEquals(2, rig.androidRefreshed)
        assertEquals(ResetResult(0), rig.controller.resetArt(null))   // nothing left: no refresh
        assertEquals(2, rig.androidRefreshed)
    }

    @Test fun resetOfAndroidForgetsItsPicksAndPreviewsSoAFetchWritesAgain() = runTest {
        // As the app's host: the Android games are in libraryGames only, not allLibraryGames.
        val pgo = Scrape.androidGame("com.nianticlabs.pokemongo/com.unity.Main", "Pokémon GO")
        val rig = Rig(this, listOf(tetris, pgo))
        val store = ArtOptionStore(rig.host)
        val shot = ArtOption(ArtSlot.SCREENSHOT, "https://m/pgo-ss.png", SourceId.SS, assetId = "ss/us")
        store.record(pgo.gamePath, listOf(shot), ALL_LISTS)
        store.setPick(pgo.gamePath, ArtSlot.SCREENSHOT, shot.key)
        rig.cache.files["${pgo.gamePath}\n${shot.key}"] = byteArrayOf(1)
        rig.art.files[pgo.fileName] = byteArrayOf(9)
        rig.controller.resetArt(setOf(ANDROID_CONSOLE_TAG))
        assertTrue(rig.art.files.isEmpty())
        assertEquals(emptySet(), ArtOptionStore(rig.host).pickedSlots(pgo.gamePath))
        assertFalse("${pgo.gamePath}\n${shot.key}" in rig.cache.files)
        rig.http.on("jeuInfos", found("ss" to "https://m/pgo-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.controller.fetchGame(pgo.gamePath).status)
        assertContentEquals(OK_PNG.body, rig.art.files[pgo.fileName])
    }

    @Test fun androidCurrentKeysAreItsPicksOnlyNeverAMirrorFile() = runTest {
        val app = Scrape.androidGame("com.a", "A")
        val rig = Rig(this, listOf(app))
        val shot = ArtOption(ArtSlot.SCREENSHOT, "https://m/a-ss.png", SourceId.SS, assetId = "ss/us")
        val box = ArtOption(ArtSlot.BOX_2D, "https://m/a-box.png", SourceId.SS, assetId = "box-2D/us")
        // A file and log entry where ArtPaths would put a ROM named like the app id: never the app's art.
        rig.fs.writeBytes(rig.fs.ensurePath(Scrape.home, listOf("Roms", ".sources", "android", ".media", "screenshot"))!!, "com.png", byteArrayOf(1))
        ArtLogStore(rig.host, ArtworkController.LOG_FILE).add(listOf("Roms/.sources/android/.media/screenshot/com.png" to shot.origin))
        val store = ArtOptionStore(rig.host)
        store.record(app.gamePath, listOf(shot, box), ALL_LISTS)
        store.setPick(app.gamePath, ArtSlot.BOX_2D, box.key)
        val r = rig.controller.artOptions(app.gamePath, replaceExisting = false, autoSearch = false)
        assertEquals(mapOf(ArtSlot.BOX_2D to box.key), r.currentKeys)
    }

    @Test fun resetIsRefusedWhileAJobRuns() = runTest {
        val rig = Rig(this, listOf(tetris, zelda, sonic))
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchConsole(setOf("MD"))
        testScheduler.runCurrent()
        assertEquals(JobPhase.RUNNING, rig.controller.state.value.phase)
        assertEquals(ResetResult(0, refused = true), rig.controller.resetArt(null))
        assertEquals(ResetResult(0, refused = true), rig.controller.resetArt(setOf("GB"), setOf(ArtSlot.SCREENSHOT)))
        assertEquals(JobPhase.RUNNING, rig.controller.state.value.phase)   // left running
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertEquals(ResetResult(3), rig.controller.resetArt(null))   // Sonic's box, screenshot and info file; nothing running
    }

    @Test fun resetWorksWhileAJobIsPaused() = runTest {
        val rig = Rig(this, listOf(tetris, sonic))
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchConsole(setOf("MD"))
        advanceUntilIdle()
        rig.controller.fetchConsole(setOf("GB"))
        testScheduler.runCurrent()
        rig.controller.pause(); testScheduler.runCurrent()
        assertEquals(JobPhase.PAUSED, rig.controller.state.value.phase)
        assertTrue(rig.controller.resetArt(null).let { !it.refused && it.deleted > 0 })
        assertEquals(JobPhase.PAUSED, rig.controller.state.value.phase)
    }

    @Test fun resetSizesSumTheLoggedFilesByKind() = runTest {
        val rig = Rig(this, listOf(tetris, sonic))
        rig.answerAll()
        assertEquals(ResetSizes(emptyMap(), 0), rig.controller.resetSizes())
        rig.controller.fetchMissing()
        advanceUntilIdle()
        val sizes = rig.controller.resetSizes()
        assertTrue(sizes.of(ArtSlot.SCREENSHOT) > 0, "$sizes")
        assertEquals(0L, sizes.of(ArtSlot.WHEEL))
        assertEquals(0L, sizes.of(ArtSlot.HERO))   // its own kind: the screenshots are never counted as heroes
        assertTrue(sizes.all >= sizes.kinds.values.sum(), "$sizes")         // All counts the info files too
        rig.controller.resetArt(null, setOf(ArtSlot.SCREENSHOT))
        assertEquals(0L, rig.controller.resetSizes().of(ArtSlot.SCREENSHOT))
        rig.controller.resetArt(null)
        assertEquals(0L, rig.controller.resetSizes().all)
    }

    @Test fun a_hero_reset_deletes_only_the_apps_heroes_and_sizes_them_on_their_own() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.fs.putMedia("hero", "Tetris.webp", byteArrayOf(1, 2, 3))
        rig.fs.putMedia("hero", "Zelda.png", byteArrayOf(4))   // the user's
        rig.fs.putMedia("screenshot", "Tetris.webp", byteArrayOf(5, 6))
        rig.fs.sizes["Home/Roms/GB/.media/hero/Tetris.webp"] = 3L
        rig.fs.sizes["Home/Roms/GB/.media/screenshot/Tetris.webp"] = 2L
        rig.host.files[ArtworkController.LOG_FILE] = logLines(
            "Roms/GB/.media/hero/Tetris.webp" to ArtOrigin(SourceId.SGDB, "1", "30"),
            "Roms/GB/.media/screenshot/Tetris.webp" to ArtOrigin(SourceId.SS),
        )
        val sizes = rig.controller.resetSizes()
        assertEquals(3L, sizes.of(ArtSlot.HERO))
        assertEquals(2L, sizes.of(ArtSlot.SCREENSHOT))
        assertEquals(ResetResult(1), rig.controller.resetArt(null, setOf(ArtSlot.HERO)))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/hero/Tetris.webp"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/hero/Zelda.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.webp"))
    }

    @Test fun aFetchBeforeTheRestoreMergesIntoTheSavedPausedJob() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.host.files[ArtworkController.JOB_FILE] = ScrapeJobCodec.encode(
            ScrapeState(JobPhase.PAUSED, listOf(Scrape.item(tetris), Scrape.item(sonic))), replace = false,
        )
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchMissing()   // the Artwork page's restore has not run yet
        testScheduler.runCurrent()
        assertFalse(rig.controller.restorePending())   // too late: the fetch already took the saved queue in
        advanceUntilIdle()
        val end = rig.controller.state.value
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(listOf(tetris.gamePath, sonic.gamePath, zelda.gamePath), end.items.map { it.gamePath })
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.SKIPPED, ItemStatus.DONE), end.items.map { it.status })   // Sonic left the library
        assertEquals(1, rig.http.count("romnom=Tetris.gb"))
    }

    @Test fun unavailableWithoutCredentials() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""))
        assertFalse(rig.controller.available)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertTrue(rig.http.calls.isEmpty())
        assertEquals(JobPhase.IDLE, rig.controller.state.value.phase)
    }

    @Test fun availableWithoutScreenScraperCredentials() = runTest {
        val other = FakeSource("libretro").apply {
            offer("Tetris.gb", ArtSlot.BOX_2D, "https://o/box"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://o/ss")
        }
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(other))
        rig.http.on("https://o/", OK_PNG)
        assertTrue(rig.controller.available)
        assertFalse(rig.controller.ssAvailable)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertEquals(listOf(ItemStatus.DONE), rig.controller.state.value.items.map { it.status })
        assertEquals(0, rig.http.count(ScraperRequest.API))   // ScreenScraper is off: never called
    }

    @Test fun sgdbKeySavedOnlyWhenValid() = runTest {
        val creds = FakeCredentials()
        val sgHttp = FakeHttp()
        val sg = SteamGridDbSource(sgHttp, { creds.sgdbKey }, { 0L }) {}
        val rig = Rig(this, emptyList(), creds, more = listOf(sg))
        assertFalse(sg.enabled || rig.controller.sgdbKeySet)
        for ((status, result) in listOf(401 to KeyResult.BAD_KEY, -1 to KeyResult.OFFLINE, 503 to KeyResult.UNAVAILABLE)) {
            sgHttp.set("search/autocomplete/", HttpResult(status, null))
            assertEquals(result, rig.controller.setSgdbKey("BAD"))
            assertNull(creds.sgdbKey)
        }
        assertEquals(KeyResult.BAD_KEY, rig.controller.setSgdbKey("  "))
        sgHttp.set("search/autocomplete/", HttpResult(200, SgdbFixtures.autocomplete.encodeToByteArray()))
        assertEquals(KeyResult.OK, rig.controller.setSgdbKey(" GOOD "))
        assertEquals("GOOD", creds.sgdbKey)
        assertTrue(sg.enabled && rig.controller.sgdbKeySet)
        assertEquals(mapOf("Authorization" to "Bearer GOOD"), sgHttp.headers.last())
        // A refused new key leaves the saved one.
        sgHttp.set("search/autocomplete/", HttpResult(401, null))
        assertEquals(KeyResult.BAD_KEY, rig.controller.setSgdbKey("OTHER"))
        assertEquals("GOOD", creds.sgdbKey)
        rig.controller.clearSgdbKey()
        assertNull(creds.sgdbKey)
        assertFalse(sg.enabled)
        // A build without the source: nothing to check against.
        assertEquals(KeyResult.UNAVAILABLE, Rig(this, emptyList()).controller.setSgdbKey("K"))
    }

    @Test fun canFetchNeedsASourceThatKnowsTheSystem() = runTest {
        val rig = Rig(this, emptyList())
        assertTrue(rig.controller.canFetch("GB", "Tetris.gb"))
        assertFalse(rig.controller.canFetch("PORTS", "Doom.sh"))   // excluded
        assertFalse(rig.controller.canFetch("", "thing.chd"))
        assertFalse(rig.controller.canFetch("PICO8X", "game.p8"))
        assertTrue(rig.controller.canFetch("ANDROID", "com.a/.Main", android = true))   // ScreenScraper with the art store
        assertFalse(rig.controller.canFetch("ANDROID", "com.a/.Main"))                  // a ROM folder tagged ANDROID has no system
        val anything = FakeSource("any", knowsGame = { true })
        val wide = Rig(this, emptyList(), FakeCredentials(devId = ""), more = listOf(anything))
        assertTrue(wide.controller.canFetch("ZZZ", "x.bin"))
        assertFalse(wide.controller.canFetch("PORTS", "Doom.sh"))   // excluded for every source
        anything.on = false
        assertFalse(wide.controller.canFetch("ZZZ", "x.bin"))
    }

    @Test fun everySourceStoppedPausesWithTheNotesAndResumeAsksAgain() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.http.on("romnom=Tetris.gb", HttpResult(503, null))
        rig.controller.fetchMissing()
        advanceUntilIdle()
        val paused = rig.controller.state.value
        assertEquals(JobPhase.PAUSED, paused.phase)
        assertEquals(mapOf(SourceId.SS to ScreenScraperSource.UNAVAILABLE), paused.notes)
        assertEquals(paused.notes, ScrapeJobCodec.decode(rig.host.files.getValue(ArtworkController.JOB_FILE))!!.first.notes)
        rig.http.set("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://m/", OK_PNG)
        rig.controller.resume()
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertTrue(rig.controller.state.value.notes.isEmpty())
        assertEquals(listOf(ItemStatus.DONE), rig.controller.state.value.items.map { it.status })
    }

    @Test fun signInValidatesWithUserInfo() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.http.on("ssuserInfos", Scrape.quota(5, 100))
        assertEquals(SignInResult.OK, rig.controller.signIn("me", "pw"))
        assertEquals("me", rig.creds.user)
        assertEquals("pw", rig.creds.password)
        assertEquals(SsQuota(5, 100), rig.controller.state.value.quota)

        rig.http.set("ssuserInfos", HttpResult(-1, null))
        assertEquals(SignInResult.OFFLINE, rig.controller.signIn("me", "pw2"))
        assertEquals("me", rig.creds.user)   // not reached: the login before it stays, the new one is not kept
        assertEquals("pw", rig.creds.password)
        rig.http.set("ssuserInfos", HttpResult(503, null))
        assertEquals(SignInResult.UNAVAILABLE, rig.controller.signIn("me", "pw2"))
        assertEquals("me", rig.creds.user)   // ScreenScraper down: the new login is kept
        assertEquals("pw2", rig.creds.password)

        rig.http.set("ssuserInfos", Scrape.json("""{"response":{}}"""))
        assertEquals(SignInResult.BAD_LOGIN, rig.controller.signIn("me", "bad"))
        assertNull(rig.creds.user)
        assertNull(rig.creds.password)
        rig.http.set("ssuserInfos", HttpResult(403, ScraperFixtures.USER_LOGIN_REFUSED.encodeToByteArray()))
        assertEquals(SignInResult.BAD_LOGIN, rig.controller.signIn("me", "bad"))
        assertNull(rig.creds.user)
        assertNull(rig.creds.password)
    }

    @Test fun signInKeepsTheLoginWhenScreenScraperRefusesTheAppNotTheUser() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.http.set("ssuserInfos", HttpResult(403, ScraperFixtures.DEV_LOGIN_REFUSED.encodeToByteArray()))
        assertEquals(SignInResult.BUILD_REFUSED, rig.controller.signIn("me", "pw"))
        assertEquals("me", rig.creds.user)   // nothing says the login is wrong
        assertEquals("pw", rig.creds.password)
        for (code in listOf(401, 426, 423, 503)) {   // closed to non-members, app blocked, unavailable: never a bad login
            rig.creds.user = null; rig.creds.password = null
            rig.http.set("ssuserInfos", HttpResult(code, null))
            assertEquals(SignInResult.UNAVAILABLE, rig.controller.signIn("me", "pw"), "status $code")
            assertEquals("me", rig.creds.user, "status $code")
            assertEquals("pw", rig.creds.password, "status $code")
        }
    }

    @Test fun signOutForgetsTheQuota() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.http.on("ssuserInfos", Scrape.quota(5, 100))
        rig.answerAll()
        assertEquals(SignInResult.OK, rig.controller.signIn("me", "pw"))
        rig.controller.signOut()
        assertNull(rig.controller.state.value.quota)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertNull(rig.controller.state.value.quota)
        assertEquals(1, rig.http.count("ssuserInfos"))
    }

    @Test fun missingCountAndAppendWhileRunning() = runTest {
        val rig = Rig(this, listOf(tetris, zelda.copy(have = Scrape.HAS_ART), Scrape.homeGame("Doom.sh", tag = "PORTS")))
        rig.infoKnown(zelda)
        assertEquals(1, rig.controller.missingCount(rig.host.games))
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchMissing()
        testScheduler.runCurrent()
        rig.controller.fetchAll(replaceExisting = true)   // appends Zelda only; Tetris is already queued
        advanceUntilIdle()
        val end = rig.controller.state.value
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(listOf(tetris.gamePath, zelda.gamePath), end.items.map { it.gamePath })
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), end.items.map { it.status })
        assertEquals(1, rig.http.count("romnom=Tetris.gb"))
    }

    @Test fun a_game_lacking_only_its_info_is_counted_and_fetched_with_one_info_lookup() = runTest {
        delay(1_000)   // stored info is told by its fetch time: not the clock's zero
        val lacking = zelda.copy(have = Scrape.HAS_ART)
        val rig = Rig(this, listOf(lacking))
        assertEquals(1, rig.controller.missingCount(rig.host.games))   // not read yet: counted, as SteamGridDB's memory
        rig.controller.loadDetailsMemory(rig.host.games)
        assertEquals(1, rig.controller.missingCount(rig.host.games))
        rig.http.on("romnom=Zelda.gb", withInfo("ss" to "https://m/s.png", "box-2D" to "https://m/b.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        val end = rig.controller.state.value
        assertEquals(listOf(zelda.gamePath), end.items.map { it.gamePath })
        assertEquals(ItemStatus.DONE to ScrapeEngine.INFO, end.items.single().let { it.status to it.reason })
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(0, rig.http.count("https://m/"))
        assertTrue(rig.host.applied.isEmpty())
        assertEquals("Blocks fall.", rig.controller.info!!.read(lacking)?.synopsis)
        assertEquals(0, rig.controller.missingCount(rig.host.games))
    }

    @Test fun an_info_miss_or_stored_info_is_not_missing_details() = runTest {
        delay(1_000)
        val missed = zelda.copy(have = Scrape.HAS_ART)
        val stored = tetris.copy(have = Scrape.HAS_ART)
        val rig = Rig(this, listOf(missed, stored))
        val info = rig.controller.info!!
        info.markMiss(missed.gamePath)
        assertTrue(info.writeFacts(stored, SsGameInfo("Blocks fall.", null, null, null, null), "42", 1L))
        assertEquals(0, rig.controller.missingCount(rig.host.games))
        info.forgetCached()   // its file not read yet: counted until it is
        assertEquals(1, rig.controller.missingCount(rig.host.games))
        rig.controller.loadDetailsMemory(rig.host.games)
        assertEquals(0, rig.controller.missingCount(rig.host.games))
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertTrue(rig.controller.state.value.items.isEmpty())
        assertTrue(rig.http.calls.isEmpty(), "${rig.http.calls}")
    }

    @Test fun info_is_only_missing_where_screenscraper_could_look_it_up() = runTest {
        val app = Scrape.androidGame("com.a/.Main", "A", hasShot = true).copy(art = ArtRefs(box2d = "b"))
        val ported = Scrape.homeGame("Doom.sh", tag = "PORTS", have = Scrape.HAS_ART)
        val rig = Rig(this, listOf(app, ported))
        rig.art.files[app.fileName] = byteArrayOf(1)
        rig.controller.loadDetailsMemory(rig.host.games)
        assertEquals(0, rig.controller.missingCount(rig.host.games))
        // SteamGridDB alone, with nothing of its own switched on: the game has its art and no source for its info.
        val noSs = Rig(
            this, listOf(zelda.copy(have = Scrape.HAS_ART)), creds = FakeCredentials(devId = "", devPassword = ""), more = listOf(sgFake()),
            extras = { ArtExtras(square = false, landscape = false, portrait = false, hero = false) },
        )
        assertTrue(noSs.controller.fetchable(zelda))
        assertEquals(0, noSs.controller.missingCount(noSs.host.games))
    }

    @Test fun fetch_by_console_counts_and_queues_a_game_lacking_only_its_info() = runTest {
        val lacking = sonic.copy(have = Scrape.HAS_ART)
        val rig = Rig(this, listOf(lacking, zelda.copy(have = Scrape.HAS_ART)))
        rig.controller.loadDetailsMemory(rig.host.games)
        assertEquals(1, rig.controller.missingCount(listOf(lacking)))
        rig.controller.fetchConsole(setOf("MD"))
        advanceUntilIdle()
        assertEquals(listOf(sonic.gamePath), rig.controller.state.value.items.map { it.gamePath })
        assertEquals(ItemStatus.NOT_FOUND, rig.controller.state.value.items.single().status)
        assertEquals(0, rig.controller.missingCount(listOf(lacking)))   // the miss is remembered
    }

    private fun sgFake() = FakeSource(SourceId.SGDB, setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO))
    private val allSgdb = ScrapeEngine.RIDE_ALONG.toSet()

    @Test fun a_game_lacking_only_a_steamgriddb_kind_is_counted_and_fetched_from_steamgriddb_alone() = runTest {
        val sg = sgFake().apply { offer("Zelda.gb", ArtSlot.SQUARE, "https://m/sq.png") }
        val done = tetris.copy(have = Scrape.HAS_ART, art = ArtRefs(square = "s", landscape = "l", portrait = "p", hero = "h"))
        val lacking = zelda.copy(have = Scrape.HAS_ART)
        val rig = Rig(this, listOf(done, lacking), more = listOf(sg))
        rig.infoKnown(done, lacking)
        // Its box and screenshot are on disk, as the index has them.
        rig.fs.putMedia("boxart2d", "Zelda.png", byteArrayOf(1)); rig.fs.putMedia("screenshot", "Zelda.png", byteArrayOf(2))
        assertEquals(1, rig.controller.missingCount(rig.host.games))
        rig.http.on("https://m/", OK_PNG)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        val end = rig.controller.state.value
        assertEquals(listOf(zelda.gamePath), end.items.map { it.gamePath })
        assertEquals(ItemStatus.DONE, end.items.single().status)
        assertEquals(0, rig.http.count("romnom="))
        assertEquals(listOf("Zelda.gb" to allSgdb), sg.asked)
        // SteamGridDB had no landscape or portrait: remembered, so the game is no longer missing art.
        assertEquals(0, rig.controller.missingCount(rig.host.games))
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(1, sg.asked.size)
    }

    @Test fun a_steamgriddb_kind_deleted_in_change_art_is_not_missing() = runTest {
        val game = tetris.copy(have = Scrape.HAS_ART, art = ArtRefs(square = "s", landscape = "l", portrait = "p", hero = "h"))
        val rig = Rig(this, listOf(game), more = listOf(sgFake()))
        rig.infoKnown(game)
        for (folder in listOf("boxart2d", "screenshot", "square", "landscape", "portrait", "hero")) rig.fs.putMedia(folder, "Tetris.png", byteArrayOf(1))
        assertTrue(rig.controller.deleteArt(game.gamePath, ArtSlot.SQUARE))
        assertNull(rig.host.games.single().art.square)
        rig.controller.loadDetailsMemory(rig.host.games)
        assertEquals(0, rig.controller.missingCount(rig.host.games))
    }

    // A 3D box can still be fetched for a game whose 2D one was deleted; a deleted 3D box is wanted by no fetch.
    @Test fun a_deleted_2d_box_leaves_the_game_missing_a_box_a_deleted_3d_one_does_not() = runTest {
        for ((slot, missing) in listOf(ArtSlot.BOX_2D to 1, ArtSlot.BOX_3D to 0)) {
            val game = tetris.copy(have = Scrape.HAS_ART.copy(box = false))
            val rig = Rig(this, listOf(game))
            rig.infoKnown(game)
            ArtOptionStore(rig.host).setPick(game.gamePath, slot, ArtOptionStore.CLEARED)
            rig.controller.loadDetailsMemory(rig.host.games)
            assertEquals(missing, rig.controller.missingCount(rig.host.games), "$slot")
        }
    }

    @Test fun fetch_by_console_reads_only_that_consoles_info_files() = runTest {
        val lacking = sonic.copy(have = Scrape.HAS_ART)
        val other = zelda.copy(have = Scrape.HAS_ART)
        val rig = Rig(this, listOf(lacking, other))
        rig.controller.fetchConsole(setOf("MD"))
        advanceUntilIdle()
        assertNull(rig.controller.info!!.knownFacts(other))
    }

    @Test fun an_android_app_lacking_a_steamgriddb_kind_is_counted_and_fetched_from_steamgriddb_alone() = runTest {
        val app = Scrape.androidGame("com.a/.Main", "A", hasShot = true).copy(art = ArtRefs(box2d = "b"))
        val sg = sgFake().apply { offer(app.fileName, ArtSlot.SQUARE, "https://m/sq.png") }
        val rig = Rig(this, listOf(app), more = listOf(sg))
        rig.art.files[app.fileName] = byteArrayOf(1); rig.art.others[app.fileName to ArtSlot.BOX_2D] = byteArrayOf(2)
        assertEquals(1, rig.controller.missingCount(rig.host.games))
        rig.http.on("https://m/", OK_PNG)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        val end = rig.controller.state.value
        assertEquals(listOf(app.gamePath), end.items.map { it.gamePath })
        assertEquals(ItemStatus.DONE, end.items.single().status)
        assertEquals(0, rig.http.count("jeuInfos"))
        assertEquals(listOf(app.fileName to allSgdb), sg.asked)
        assertNotNull(rig.art.art(app.fileName, ArtSlot.SQUARE))
        assertEquals(1, rig.androidRefreshed)
        // The console shows its square now; SteamGridDB had no landscape or portrait: remembered, so nothing is missing.
        rig.host.games = listOf(app.copy(art = ArtRefs(box2d = "b", square = "s")))
        assertEquals(0, rig.controller.missingCount(rig.host.games))
    }

    @Test fun an_android_app_lacking_its_box_or_a_kind_switched_on_is_missing_until_had_or_remembered_as_none() = runTest {
        val app = Scrape.androidGame("com.a/.Main", "A", hasShot = true)
        val rig = Rig(this, listOf(app), extras = { ArtExtras(wheel = true, square = false, landscape = false, portrait = false, hero = false) })
        rig.art.files[app.fileName] = byteArrayOf(1)
        val info = rig.controller.info!!
        rig.controller.loadDetailsMemory(rig.host.games)
        assertEquals(1, rig.controller.missingCount(rig.host.games))                        // no box
        rig.host.games = listOf(app.copy(art = ArtRefs(box2d = "b")))
        assertEquals(1, rig.controller.missingCount(rig.host.games))                        // no wheel, Wheel on
        assertTrue(info.updateSgdbNone(app, add = setOf(ArtSlot.WHEEL)))
        assertEquals(0, rig.controller.missingCount(rig.host.games))
        rig.host.games = listOf(app)
        assertTrue(info.updateSgdbNone(app, add = setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D)))   // ScreenScraper had neither box
        assertEquals(0, rig.controller.missingCount(rig.host.games))
        // A Reset of the 2D box asks for the boxes again.
        rig.controller.resetArt(setOf(ANDROID_CONSOLE_TAG), setOf(ArtSlot.BOX_2D))
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.WHEEL), info.sgdbNone(app))
        assertEquals(1, rig.controller.missingCount(rig.host.games))
    }

    @Test fun an_android_apps_steamgriddb_memory_is_forgotten_by_search_again_and_resets() = runTest {
        val app = Scrape.androidGame("com.a/.Main", "A", hasShot = true).copy(art = ArtRefs(box2d = "b"))
        val creds = FakeCredentials().apply { sgdbKey = "KEY" }
        val rig = Rig(this, listOf(app), creds, more = listOf(sgFake()))
        rig.art.files[app.fileName] = byteArrayOf(1)
        val info = rig.controller.info!!
        assertTrue(info.updateSgdbNone(app, add = allSgdb))
        rig.controller.loadDetailsMemory(rig.host.games)
        assertEquals(0, rig.controller.missingCount(rig.host.games))
        rig.http.on("jeuInfos", found("ss" to "https://m/ss.png"))
        rig.controller.artOptions(app.gamePath, replaceExisting = false, searchAgain = true)
        assertEquals(emptySet(), info.sgdbNone(app))
        assertTrue(info.updateSgdbNone(app, add = allSgdb))
        rig.controller.resetArt(setOf(ANDROID_CONSOLE_TAG), setOf(ArtSlot.LANDSCAPE))
        assertEquals(setOf(ArtSlot.SQUARE, ArtSlot.PORTRAIT, ArtSlot.HERO), info.sgdbNone(app))
        rig.controller.resetArt(setOf("GB"), setOf(ArtSlot.SQUARE))   // another console's Reset keeps it
        assertEquals(setOf(ArtSlot.SQUARE, ArtSlot.PORTRAIT, ArtSlot.HERO), info.sgdbNone(app))
        rig.controller.resetArt(null)
        assertEquals(emptySet(), info.sgdbNone(app))
    }

    @Test fun an_android_kinds_reset_deletes_its_steamgriddb_pictures_and_counts_their_sizes() = runTest {
        val a = Scrape.androidGame("com.a/.Main", "A")
        val rig = Rig(this, listOf(tetris, a))
        rig.art.files[a.fileName] = byteArrayOf(1)
        rig.art.others[a.fileName to ArtSlot.SQUARE] = byteArrayOf(2, 2)
        rig.art.others[a.fileName to ArtSlot.LANDSCAPE] = byteArrayOf(3, 3, 3)
        rig.art.others[a.fileName to ArtSlot.PORTRAIT] = byteArrayOf(4, 4, 4, 4)
        val sizes = rig.controller.resetSizes()
        assertEquals(2L, sizes.of(ArtSlot.SQUARE)); assertEquals(3L, sizes.of(ArtSlot.LANDSCAPE)); assertEquals(4L, sizes.of(ArtSlot.PORTRAIT))
        assertEquals(10L, sizes.all)
        assertEquals(ResetResult(1), rig.controller.resetArt(setOf(ANDROID_CONSOLE_TAG), setOf(ArtSlot.LANDSCAPE)))
        assertNull(rig.art.others[a.fileName to ArtSlot.LANDSCAPE])
        assertNotNull(rig.art.others[a.fileName to ArtSlot.SQUARE])
        assertEquals(ResetResult(2), rig.controller.resetArt(null, setOf(ArtSlot.SQUARE, ArtSlot.PORTRAIT)))
        assertNotNull(rig.art.files[a.fileName])
    }

    @Test fun an_android_apps_hand_placed_pictures_are_never_reset_or_sized() = runTest {
        val a = Scrape.androidGame("com.a/.Main", "A")
        val rig = Rig(this, listOf(a))
        for (slot in AndroidArtStore.STORED - ArtSlot.SCREENSHOT) {
            rig.art.others[a.fileName to slot] = byteArrayOf(1, 2)
            rig.art.handPlaced += a.fileName to slot
        }
        rig.art.files[a.fileName] = byteArrayOf(9)   // the app's
        val sizes = rig.controller.resetSizes()
        assertEquals(1L, sizes.all)
        assertEquals(0L, sizes.of(ArtSlot.SQUARE))
        assertEquals(ResetResult(0), rig.controller.resetArt(setOf(ANDROID_CONSOLE_TAG), setOf(ArtSlot.SQUARE, ArtSlot.WHEEL)))
        assertEquals(ResetResult(1), rig.controller.resetArt(null))
        assertNull(rig.art.files[a.fileName])
        for (slot in AndroidArtStore.STORED - ArtSlot.SCREENSHOT) assertNotNull(rig.art.others[a.fileName to slot], slot.name)
    }

    @Test fun an_android_apps_saved_heroes_are_offered() = runTest {
        val app = Scrape.androidGame("com.a/.Main", "A")
        val rig = Rig(this, listOf(app))
        val hero = ArtOption(ArtSlot.HERO, "https://g/h.png", SourceId.SGDB, "1", "30")
        val land = ArtOption(ArtSlot.LANDSCAPE, "https://g/l.png", SourceId.SGDB, "1", "31")
        ArtOptionStore(rig.host).record(app.gamePath, listOf(hero, land), ALL_LISTS)
        assertEquals(listOf(hero, land), rig.controller.artOptions(app.gamePath, replaceExisting = false, autoSearch = false).options)
    }

    @Test fun a_steamgriddb_kind_switched_off_is_not_missing() = runTest {
        var extras = ArtExtras(square = false, landscape = false, portrait = false, hero = false)
        val rig = Rig(this, listOf(zelda.copy(have = Scrape.HAS_ART)), more = listOf(sgFake()), extras = { extras })
        rig.infoKnown(zelda)
        assertEquals(0, rig.controller.missingCount(rig.host.games))
        extras = ArtExtras(square = false, landscape = false, portrait = false, hero = true)
        assertEquals(1, rig.controller.missingCount(rig.host.games))
        val noKey = Rig(this, listOf(zelda.copy(have = Scrape.HAS_ART)), more = listOf(sgFake().apply { on = false }))
        noKey.infoKnown(zelda)
        assertEquals(0, noKey.controller.missingCount(noKey.host.games))
    }

    @Test fun the_steamgriddb_memory_is_read_from_the_info_file_before_counting_and_queuing() = runTest {
        val lacking = zelda.copy(have = Scrape.HAS_ART)
        val first = Rig(this, listOf(lacking), more = listOf(sgFake()))
        assertTrue(first.controller.info!!.updateSgdbNone(lacking, add = allSgdb))
        // Its info is in the same file: the new processes below lack nothing once it is read.
        assertTrue(first.controller.info!!.writeFacts(lacking, SsGameInfo("Blocks fall.", null, null, null, null), "42", 1L))
        val sg = sgFake()
        val rig = Rig(this, listOf(lacking), more = listOf(sg), fs = first.fs)   // a new process
        rig.controller.loadDetailsMemory(rig.host.games)
        assertEquals(0, rig.controller.missingCount(rig.host.games))
        val again = Rig(this, listOf(lacking), more = listOf(sg), fs = first.fs)
        again.controller.fetchMissing()   // read before the queue is made, not counted
        advanceUntilIdle()
        assertTrue(again.controller.state.value.items.isEmpty())
        assertTrue(sg.asked.isEmpty())
    }

    @Test fun search_again_and_a_steamgriddb_game_pick_forget_the_memory() = runTest {
        val lacking = zelda.copy(have = Scrape.HAS_ART)
        val creds = FakeCredentials().apply { sgdbKey = "KEY" }
        val rig = Rig(this, listOf(lacking), creds, more = listOf(sgFake()))
        val info = rig.controller.info!!
        assertTrue(info.updateSgdbNone(lacking, add = allSgdb))
        rig.controller.artOptions(zelda.gamePath, replaceExisting = false, searchAgain = true)
        assertEquals(emptySet(), info.sgdbNone(lacking))
        assertEquals(1, rig.controller.missingCount(rig.host.games))
        assertTrue(info.updateSgdbNone(lacking, add = allSgdb))
        assertTrue(rig.controller.pickGame(zelda.gamePath, GameChoice(SourceId.SGDB, "2", "Zelda", null)))
        assertEquals(emptySet(), info.sgdbNone(lacking))
    }

    @Test fun a_kinds_reset_and_an_all_reset_forget_the_memory() = runTest {
        val lacking = zelda.copy(have = Scrape.HAS_ART)
        val rig = Rig(this, listOf(lacking), more = listOf(sgFake()))
        val info = rig.controller.info!!
        assertTrue(info.updateSgdbNone(lacking, add = allSgdb))
        rig.controller.resetArt(null, setOf(ArtSlot.LANDSCAPE))
        assertEquals(setOf(ArtSlot.SQUARE, ArtSlot.PORTRAIT, ArtSlot.HERO), info.sgdbNone(lacking))
        rig.controller.resetArt(setOf("GB"), setOf(ArtSlot.WHEEL))
        assertEquals(setOf(ArtSlot.SQUARE, ArtSlot.PORTRAIT, ArtSlot.HERO), info.sgdbNone(lacking))   // another kind's Reset keeps it
        rig.controller.resetArt(null)
        assertEquals(emptySet(), info.sgdbNone(lacking))
    }

    @Test fun appendAtRunEndChainsOntoOneJobThatPauses() = runTest {
        val rig = Rig(this, listOf(tetris, zelda.copy(have = Scrape.HAS_ART)))
        rig.infoKnown(zelda)
        rig.answerAll()
        rig.http.latency = 100
        val fired = mutableSetOf<String>()
        rig.runner.hook = { p ->
            if (p == "Fetching details 0/1" && fired.add(p)) rig.controller.fetchAll(replaceExisting = true)   // Zelda joins while Tetris runs
            if (p == "Fetching details 1/2" && fired.add(p)) rig.controller.pause()                            // exactly as Tetris's run ends
        }
        rig.controller.fetchMissing()
        advanceUntilIdle()
        val paused = rig.controller.state.value
        assertEquals(JobPhase.PAUSED, paused.phase)
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.WAITING), paused.items.map { it.status })
        // Zelda was in flight (pacing) in the chained run of the same job; the pause stopped it and no orphan job fetched it.
        assertEquals(0, rig.http.count("romnom=Zelda.gb"))
        assertTrue(rig.runner.calls.dropLast(1).all { it.first })   // never stopped while chaining
        assertEquals(false to null, rig.runner.calls.last())

        rig.controller.resume()
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), rig.controller.state.value.items.map { it.status })
        assertEquals(2, rig.runner.calls.count { !it.first })
    }

    @Test fun pauseRevertsTheInFlightItemAndResumeRedoesIt() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchMissing()
        testScheduler.runCurrent()
        assertEquals(ItemStatus.SEARCHING, rig.controller.state.value.items[0].status)
        rig.controller.pause()
        advanceUntilIdle()
        val paused = rig.controller.state.value
        assertEquals(JobPhase.PAUSED, paused.phase)
        assertEquals(listOf(ItemStatus.WAITING, ItemStatus.WAITING), paused.items.map { it.status })
        assertEquals(false to null, rig.runner.calls.last())
        assertEquals(JobPhase.PAUSED, ScrapeJobCodec.decode(rig.host.files.getValue(ArtworkController.JOB_FILE))!!.first.phase)

        rig.controller.resume()
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), rig.controller.state.value.items.map { it.status })
        assertEquals(2, rig.http.count("romnom=Tetris.gb"))
        assertEquals(1, rig.http.count("romnom=Zelda.gb"))
    }

    // Every skip is emitted and every tenth saved, the save suspending: the stop request runs while the job is between
    // emissions, and the job's next one meets the stop.
    @Test fun aPauseOrCancelDuringAFastSkipStretchStopsTheJob() = runTest(timeout = 10.seconds) {
        for (phase in listOf(JobPhase.PAUSED, JobPhase.CANCELLED)) {
            val games = (1..60).map { Scrape.homeGame("G$it.gb", have = Scrape.HAS_ART) }
            var now = 0L
            val rig = Rig(this, games, engineClock = { now += ScrapeEngine.EMIT_EVERY_MS; now })
            rig.infoKnown(*games.toTypedArray())
            rig.host.yieldOnWrite = true
            rig.host.files[ArtworkController.JOB_FILE] = ScrapeJobCodec.encode(ScrapeState(JobPhase.PAUSED, games.map { Scrape.item(it) }), replace = false)
            rig.runner.hook = { if (it == "Fetching details 5/60") if (phase == JobPhase.PAUSED) rig.controller.pause() else rig.controller.cancel() }
            assertTrue(rig.controller.restorePending())
            rig.controller.resume()
            advanceUntilIdle()
            val s = rig.controller.state.value
            assertEquals(phase, s.phase)
            assertTrue(s.done in 5 until 60, "${s.done} done")
            assertEquals(List(s.done) { ItemStatus.SKIPPED } + List(60 - s.done) { ItemStatus.WAITING }, s.items.map { it.status })
            assertEquals(s.items, ScrapeJobCodec.decode(rig.host.files.getValue(ArtworkController.JOB_FILE))!!.first.items)
            assertEquals(false to null, rig.runner.calls.last())
            if (phase == JobPhase.PAUSED) {
                rig.runner.hook = {}
                rig.controller.resume()
                advanceUntilIdle()
                assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
                assertTrue(rig.controller.state.value.items.all { it.status == ItemStatus.SKIPPED })
            }
        }
    }

    // A host failure right after a stretch of skips that were not emitted yet: those games stay finished, not refetched.
    @Test fun aHostFailurePausesWithTheGamesFinishedSinceTheLastEmission() = runTest {
        val skipped = listOf(Scrape.homeGame("Tetris.gb", have = Scrape.HAS_ART), Scrape.homeGame("Zelda.gb", have = Scrape.HAS_ART))
        val rig = Rig(this, skipped + sonic)
        rig.infoKnown(*skipped.toTypedArray())
        for (folder in listOf("boxart2d", "screenshot")) {
            rig.fs.writeBytes(rig.fs.ensurePath(Scrape.home, listOf("Roms", "MD", ".media", folder))!!, "Sonic.png", OK_PNG.body!!)
        }
        rig.host.throwOnApply = { if (it == sonic.gamePath) IllegalStateException("index update failed") else null }
        val queued = (skipped + sonic).map { Scrape.item(it) }
        rig.host.files[ArtworkController.JOB_FILE] = ScrapeJobCodec.encode(ScrapeState(JobPhase.PAUSED, queued), replace = false)
        assertTrue(rig.controller.restorePending())
        rig.controller.resume()
        advanceUntilIdle()
        val s = rig.controller.state.value
        assertEquals(JobPhase.PAUSED, s.phase)
        assertEquals("Something went wrong (IllegalStateException)", s.pauseReason)
        assertEquals(listOf("index update failed"), rig.failures.map { it.message })
        assertEquals(listOf(ItemStatus.SKIPPED, ItemStatus.SKIPPED, ItemStatus.WAITING), s.items.map { it.status })
    }

    @Test fun cancelStopsTheJob() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.http.on("romnom=", Scrape.BOTH)
        rig.http.latency = 100
        rig.controller.fetchMissing()
        testScheduler.runCurrent()
        rig.controller.cancel()
        advanceUntilIdle()
        assertEquals(JobPhase.CANCELLED, rig.controller.state.value.phase)
        assertEquals(1, rig.http.calls.size)
        assertFalse(rig.controller.restorePending())
    }

    @Test fun appendWhilePausedMergesAndResumes() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.host.files[ArtworkController.JOB_FILE] = ScrapeJobCodec.encode(ScrapeState(JobPhase.PAUSED, listOf(Scrape.item(tetris))), replace = false)
        rig.answerAll()
        assertTrue(rig.controller.restorePending())
        rig.controller.fetchMissing()
        advanceUntilIdle()
        val end = rig.controller.state.value
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(listOf(tetris.gamePath, zelda.gamePath), end.items.map { it.gamePath })
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), end.items.map { it.status })
        assertEquals(1, rig.http.count("romnom=Tetris.gb"))
    }

    @Test fun restoredJobSkipsArtThatAppearedMeanwhile() = runTest {
        val rig = Rig(this, listOf(tetris.copy(have = Scrape.HAS_ART)))
        rig.infoKnown(tetris)
        rig.host.files[ArtworkController.JOB_FILE] = ScrapeJobCodec.encode(ScrapeState(JobPhase.PAUSED, listOf(Scrape.item(tetris))), replace = false)
        assertTrue(rig.controller.restorePending())
        rig.controller.resume()
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertEquals(ItemStatus.SKIPPED, rig.controller.state.value.items.single().status)
        assertTrue(rig.http.calls.isEmpty())
    }

    @Test fun fetchGameRunsOneGameInTheCallersCoroutine() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("romnom=Zelda.gb", HttpResult(403, ScraperFixtures.DEV_LOGIN_REFUSED.encodeToByteArray()))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(FetchResult(ItemStatus.DONE, "ScreenScraper"), rig.controller.fetchGame(tetris.gamePath))
        assertEquals(tetris.gamePath, rig.host.applied.single().first)
        assertEquals(FetchResult(ItemStatus.ERROR, ScreenScraperSource.BUILD_REFUSED), rig.controller.fetchGame(zelda.gamePath))
        assertEquals(ItemStatus.SKIPPED, rig.controller.fetchGame("/Roms/GB/Nope.gb").status)
    }

    @Test fun aFailedRunKeepsNoDuplicatesAndResumeScrapesEachGameOnce() = runTest {
        val rig = Rig(this, listOf(tetris, zelda.copy(have = Scrape.HAS_ART)))
        rig.infoKnown(zelda)
        rig.answerAll()
        rig.http.latency = 100
        rig.host.failApply = { it == tetris.gamePath }
        rig.controller.fetchMissing()
        testScheduler.runCurrent()
        rig.controller.fetchAll(replaceExisting = true)   // Zelda is pending when Tetris's index update throws
        advanceUntilIdle()
        val failed = rig.controller.state.value
        assertEquals(JobPhase.PAUSED, failed.phase)
        assertTrue(failed.pauseReason!!.startsWith(ScrapeEngine.FAILED))   // an index update is not the library folder
        assertEquals(listOf(tetris.gamePath, zelda.gamePath), failed.items.map { it.gamePath })
        assertEquals(0, rig.http.count("romnom=Zelda.gb"))

        rig.host.failApply = { false }
        rig.controller.resume()
        advanceUntilIdle()
        val end = rig.controller.state.value
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(listOf(tetris.gamePath, zelda.gamePath), end.items.map { it.gamePath })
        assertEquals(listOf(ItemStatus.DONE, ItemStatus.DONE), end.items.map { it.status })
        assertEquals(1, rig.http.count("romnom=Zelda.gb"))
        assertEquals(2, rig.http.count("romnom=Tetris.gb"))   // the failed run's, then the resumed one
    }

    @Test fun resumeWaitsForASingleGameFetchOfAQueuedGame() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.host.files[ArtworkController.JOB_FILE] = ScrapeJobCodec.encode(ScrapeState(JobPhase.PAUSED, listOf(Scrape.item(tetris), Scrape.item(zelda))), replace = false)
        rig.http.on("romnom=", Scrape.BOTH)   // a box and a screenshot: has art
        rig.http.on("https://m/", OK_PNG)
        rig.http.latency = 100
        assertTrue(rig.controller.restorePending())
        var single: FetchResult? = null
        launch { single = rig.controller.fetchGame(tetris.gamePath) }
        testScheduler.runCurrent()   // Tetris's single fetch is in flight
        rig.controller.resume()
        advanceUntilIdle()
        assertEquals(FetchResult(ItemStatus.DONE, "ScreenScraper"), single)
        val end = rig.controller.state.value
        assertEquals(JobPhase.DONE, end.phase)
        assertEquals(listOf(ItemStatus.SKIPPED, ItemStatus.DONE), end.items.map { it.status })   // Tetris had its art by then
        assertEquals(1, rig.http.count("romnom=Tetris.gb"))
    }

    @Test fun fetchGameWaitsForTheJobInsteadOfFetchingTwice() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchMissing()
        testScheduler.runCurrent()
        var result: FetchResult? = null
        launch { result = rig.controller.fetchGame(zelda.gamePath) }
        advanceUntilIdle()
        assertEquals(FetchResult(ItemStatus.DONE, "ScreenScraper"), result)
        assertEquals(1, rig.http.count("romnom=Zelda.gb"))
    }

    @Test fun fetchGameDuringAJobLeavesTheJobsSourcesAsTheyAre() = runTest {
        val other = FakeSource(SourceId.LIBRETRO)
        val rig = Rig(this, listOf(tetris, zelda.copy(have = Scrape.HAS_ART)), more = listOf(other))
        rig.infoKnown(zelda)
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchMissing()   // Tetris only
        testScheduler.runCurrent()
        assertEquals(1, other.starts)
        var single: FetchResult? = null
        launch { single = rig.controller.fetchGame(zelda.gamePath, replaceExisting = true) }   // not in the job
        advanceUntilIdle()
        assertEquals(ItemStatus.DONE, single?.status)
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertEquals(1, other.starts)   // the running job's per-run state was not reset
        // With no job live, a single fetch starts the sources as a run does.
        rig.controller.fetchGame(zelda.gamePath, replaceExisting = true)
        assertEquals(2, other.starts)
    }

    // The stopped job's run still holds the shared sources while it winds down: a single fetch then waits for it.
    @Test fun aSingleFetchDuringAStopStartsTheSourcesOnlyOnceTheStoppedRunEnded() = runTest {
        val other = FakeSource(SourceId.LIBRETRO)
        val rig = Rig(this, listOf(tetris, zelda.copy(have = Scrape.HAS_ART)), more = listOf(other))
        rig.infoKnown(zelda)
        rig.answerAll()
        rig.http.latency = 100
        rig.controller.fetchMissing()   // Tetris only
        testScheduler.runCurrent()
        other.onEnd = { delay(50) }   // the stopped run's wind-down takes a while
        rig.controller.pause()
        var single: FetchResult? = null
        launch { single = rig.controller.fetchGame(zelda.gamePath, replaceExisting = true) }   // not in the job
        advanceUntilIdle()
        assertEquals(ItemStatus.DONE, single?.status)
        assertEquals(listOf("start", "end", "start", "end"), other.events)
        assertEquals(JobPhase.PAUSED, rig.controller.state.value.phase)
    }

    // The run returns with games it never emitted (skips inside the emit interval) just as a pause stops it: they stay
    // finished, whether the loop's own merge or the pause records them.
    @Test fun gamesFinishedAsTheRunEndsAtAPauseStayFinished() = runTest {
        val other = FakeSource(SourceId.LIBRETRO)
        val games = listOf(tetris.copy(have = Scrape.HAS_ART), zelda.copy(have = Scrape.HAS_ART))
        val rig = Rig(this, games, more = listOf(other), engineClock = { 0L })   // no time passes: the skips are never emitted
        rig.infoKnown(*games.toTypedArray())
        rig.answerAll()
        rig.host.files[ArtworkController.JOB_FILE] = ScrapeJobCodec.encode(ScrapeState(JobPhase.PAUSED, games.map { Scrape.item(it) }), replace = false)
        assertTrue(rig.controller.restorePending())
        other.onEnd = { rig.controller.pause(); yield() }   // the pause lands as the run's last step ends
        rig.controller.resume()
        advanceUntilIdle()
        val s = rig.controller.state.value
        assertEquals(JobPhase.PAUSED, s.phase)
        assertEquals(listOf(ItemStatus.SKIPPED, ItemStatus.SKIPPED), s.items.map { it.status })
        assertEquals(s.items, ScrapeJobCodec.decode(rig.host.files.getValue(ArtworkController.JOB_FILE))!!.first.items)
        assertEquals(false to null, rig.runner.calls.last())
    }

    @Test fun fetchGameKeepsHandPlacedArtUnlessReplaceIsOn() = runTest {
        val placed = "Home/Roms/GB/.media/boxart/Tetris.png"
        val rig = Rig(this, listOf(tetris.copy(have = ArtHave(box = true), art = ArtRefs(boxart = placed))))
        rig.fs.putMedia("boxart", "Tetris.png", byteArrayOf(7))
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png", "box-3D" to "https://m/t-3d.png"))
        rig.http.on("https://m/", OK_PNG)
        assertEquals(ItemStatus.DONE, rig.controller.fetchGame(tetris.gamePath).status)
        assertContentEquals(byteArrayOf(7), rig.fs.bytesAt(placed))
        assertEquals(0, rig.http.count("t-3d"))
        assertFalse(rig.host.files.getValue(ArtworkController.LOG_FILE).contains("boxart"))
        // Replace existing art on: the box is fetched again (and is the app's from then on).
        assertEquals(ItemStatus.DONE, rig.controller.fetchGame(tetris.gamePath, replaceExisting = true).status)
        assertContentEquals(OK_PNG.body, rig.fs.bytesAt(placed))
    }

    @Test fun unassignedGamesAreNeverFetched() = runTest {
        val loose = Scrape.homeGame("Loose.gb", tag = "", dir = "Roms")
        val sg = FakeSource(SourceId.SGDB, slots = setOf(ArtSlot.GRID, ArtSlot.HERO))   // knows every game, as SteamGridDB does
        val rig = Rig(this, listOf(loose, tetris), more = listOf(sg))
        assertFalse(rig.controller.fetchable(loose))
        assertFalse(rig.controller.canFetch("", "Loose.gb"))
        assertEquals(1, rig.controller.missingCount(listOf(loose, tetris)))
        rig.answerAll()
        rig.controller.fetchAll(replaceExisting = true)
        advanceUntilIdle()
        assertEquals(listOf(tetris.gamePath), rig.controller.state.value.items.map { it.gamePath })
        assertTrue(sg.asked.none { it.first == "Loose.gb" })
    }

    @Test fun resetKeepsAnExtrasOwnMediaInTheIndex() = runTest {
        val own = "Extra/Genesis/.media/boxart/Sonic.png"
        val sonic = Scrape.extraGame("Sonic.md", "MD").copy(have = ArtHave(box = true), art = ArtRefs(boxart = own))
        val rig = Rig(this, listOf(sonic))
        rig.http.on("romnom=Sonic.md", found("ss" to "https://m/s-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(sonic.gamePath to ArtRefs(boxart = own, screenshot = "Home/Roms/.sources/x1/Genesis/.media/screenshot/Sonic.png"), rig.host.applied.last())
        assertEquals(ResetResult(2), rig.controller.resetArt(null))   // the screenshot and the info file
        assertEquals(sonic.gamePath to ArtRefs(boxart = own), rig.host.applied.last())
    }

    @Test fun anExtrasMirrorArtAndInfoMoveHomeOnce() = runTest {
        // Fetched where an earlier version put it (no console folder known: the mirror), then moved home.
        val old = Scrape.extraGame("Sonic.md", "MD")
        val rig = Rig(this, listOf(old))
        rig.http.on("romnom=Sonic.md", found("ss" to "https://m/s-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertNotNull(rig.fs.bytesAt("Home/Roms/.sources/x1/Genesis/.media/screenshot/Sonic.png"))
        val sonic = old.copy(homeFolder = "Sega Genesis (MD)")
        rig.host.games = listOf(sonic)
        assertNotNull(rig.controller.info!!.read(sonic))   // read from the mirror meanwhile
        assertTrue(rig.controller.moveExtraArt(rig.fs, Scrape.home, setOf("x1"), listOf(sonic)))
        assertNotNull(rig.fs.bytesAt("Home/Roms/Sega Genesis (MD)/.media/screenshot/Sonic.png"))
        assertNull(rig.fs.childNames("Home/Roms/.sources/x1/Genesis/.media"))
        assertNotNull(rig.controller.info!!.read(sonic))
        assertFalse(rig.controller.moveExtraArt(rig.fs, Scrape.home, setOf("x1"), listOf(sonic)))   // done
        // Reset finds the moved files as the app's.
        assertEquals(ResetResult(2), rig.controller.resetArt(null))
        assertNull(rig.fs.childNames("Home/Roms/Sega Genesis (MD)/.media"))
    }

    @Test fun anErrorOutsideTheEngineEndsTheJobPausedAndStopsKeepAlive() = runTest {
        val rig = Rig(this, listOf(tetris, zelda))
        rig.answerAll()
        rig.host.throwOnApply = { if (it == tetris.gamePath) Error("out of memory") else null }
        rig.controller.fetchMissing()
        advanceUntilIdle()
        val s = rig.controller.state.value
        assertEquals(JobPhase.PAUSED, s.phase)
        assertEquals("Something went wrong (Error)", s.pauseReason)
        assertEquals(1, rig.failures.size)
        assertEquals(false to null, rig.runner.calls.last())
        rig.host.throwOnApply = { null }
        rig.controller.resume()   // the job was cleared: Resume starts it again
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
    }

    // Change art: the option list, previews and picks.

    private val shotPath = "Home/Roms/GB/.media/screenshot/Tetris.png"
    private val landBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 9)

    /** SteamGridDB offering two grids and two landscapes per game it is given. */
    private fun sgdb(vararg files: String) = FakeSource(SourceId.SGDB, slots = setOf(ArtSlot.GRID, ArtSlot.LANDSCAPE)).apply {
        for (f in files) {
            val b = f.substringBefore('.')
            offer(f, ArtSlot.GRID, "https://g/$b-grid1"); offer(f, ArtSlot.GRID, "https://g/$b-grid2")
            offer(f, ArtSlot.LANDSCAPE, "https://g/$b-land1"); offer(f, ArtSlot.LANDSCAPE, "https://g/$b-land2")
        }
    }

    /** A source with one screenshot per game it is given. */
    private fun shots(vararg files: String) = FakeSource(SourceId.LIBRETRO, slots = setOf(ArtSlot.SCREENSHOT)).apply {
        for (f in files) offer(f, ArtSlot.SCREENSHOT, "https://o/${f.substringBefore('.')}-ss")
    }

    private fun logWrites(rig: Rig) =
        rig.host.writes.count { it.first == ArtworkController.LOG_FILE } + rig.host.appends.count { it.first == ArtworkController.LOG_FILE }

    @Test fun bulk_fetch_saves_links_downloads_no_previews() = runTest {
        val sg = sgdb("Tetris.gb", "Zelda.gb")
        val rig = Rig(this, listOf(tetris, zelda), FakeCredentials(devId = ""), more = listOf(sg))
        rig.http.on("https://g/", OK_PNG)
        rig.controller.fetchConsole(setOf("GB"))
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        val store = ArtOptionStore(rig.host)
        for (g in listOf(tetris, zelda)) {
            val saved = assertNotNull(store.get(g.gamePath), g.gamePath)
            assertEquals(mapOf(SourceId.SGDB to setOf(ArtSlot.GRID, ArtSlot.LANDSCAPE)), saved.complete)   // the kinds it was asked
            assertTrue(saved.options.any { it.slot == ArtSlot.GRID && it.url.endsWith("-grid2") }, "${saved.options}")
        }
        assertTrue(rig.cache.files.isEmpty())
        assertEquals(listOf("https://g/Tetris-grid1", "https://g/Tetris-land1", "https://g/Zelda-grid1", "https://g/Zelda-land1"), rig.http.calls)
    }

    @Test fun a_rom_games_saved_heroes_are_offered() = runTest {
        val rig = Rig(this, listOf(tetris))
        val hero = ArtOption(ArtSlot.HERO, "https://g/h.png", SourceId.SGDB, "1", "30")
        val land = ArtOption(ArtSlot.LANDSCAPE, "https://g/l.png", SourceId.SGDB, "1", "31")
        val shot = ArtOption(ArtSlot.SCREENSHOT, "https://m/s.png", SourceId.SS, assetId = "ss/us")
        ArtOptionStore(rig.host).record(tetris.gamePath, listOf(hero, land, shot), ALL_LISTS)
        assertEquals(listOf(hero, land, shot), rig.controller.artOptions(tetris.gamePath, replaceExisting = false, autoSearch = false).options)
    }

    @Test fun options_from_saved_list_make_no_lookup() = runTest {
        val sg = sgdb("Tetris.gb")
        val tg = FakeSource(SourceId.LIBRETRO, slots = setOf(ArtSlot.BOX_2D, ArtSlot.SCREENSHOT))
        val rig = Rig(this, listOf(tetris), more = listOf(tg, sg))
        rig.answerAll()
        rig.http.on("https://g/", OK_PNG)
        rig.controller.fetchGame(tetris.gamePath, wide = true)
        val lookups = rig.http.count("jeuInfos") to (sg.asked.size + tg.asked.size)
        assertTrue(lookups.first > 0)
        val result = rig.controller.artOptions(tetris.gamePath, replaceExisting = false)
        assertTrue(result.options.any { it.slot == ArtSlot.LANDSCAPE }, "${result.options}")
        assertTrue(result.options.any { it.source == SourceId.SS && it.slot == ArtSlot.SCREENSHOT }, "${result.options}")
        assertEquals(lookups, rig.http.count("jeuInfos") to (sg.asked.size + tg.asked.size))
    }

    @Test fun change_art_asks_only_the_lists_a_bulk_fetch_left_incomplete() = runTest {
        // SteamGridDB also has logos, which the bulk fetch (wheel off) never asked for.
        val sg = sgdb("Tetris.gb").let { old ->
            FakeSource(SourceId.SGDB, slots = old.slots + ArtSlot.WHEEL).apply {
                offer("Tetris.gb", ArtSlot.GRID, "https://g/Tetris-grid1"); offer("Tetris.gb", ArtSlot.LANDSCAPE, "https://g/Tetris-land1")
                offer("Tetris.gb", ArtSlot.WHEEL, "https://g/Tetris-logo1")
            }
        }
        val shots = shots("Tetris.gb")
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots, sg))
        rig.http.on("https://", OK_PNG)
        rig.controller.fetchConsole(setOf("GB"))
        advanceUntilIdle()
        val bulk = assertNotNull(ArtOptionStore(rig.host).get(tetris.gamePath))
        assertEquals(mapOf(SourceId.LIBRETRO to setOf(ArtSlot.SCREENSHOT), SourceId.SGDB to setOf(ArtSlot.GRID, ArtSlot.LANDSCAPE)), bulk.complete)
        val (shotAsks, sgAsks) = shots.asked.size to sg.asked.size
        val found = mutableListOf<List<ArtOption>>()
        val first = rig.controller.artOptions(tetris.gamePath, replaceExisting = false) { found += it }
        assertEquals(shotAsks, shots.asked.size)   // its list is whole
        assertEquals(listOf("Tetris.gb" to setOf(ArtSlot.WHEEL)), sg.asked.drop(sgAsks))
        // The saved list at once, then the search's addition after it.
        assertEquals(bulk.options, found.first())
        assertEquals(bulk.options.map { it.key } + "${SourceId.SGDB}/WHEEL/https://g/Tetris-logo1", found.last().map { it.key })
        assertEquals(found.last().map { it.key }, first.options.map { it.key })
        // Every list whole now: no one is asked.
        val afterWide = sg.asked.size
        val second = rig.controller.artOptions(tetris.gamePath, replaceExisting = false)
        assertEquals(afterWide, sg.asked.size)
        assertEquals(shotAsks, shots.asked.size)
        assertEquals(first.options, second.options)
        // Search again asks every list once more, and adds no option twice.
        rig.controller.artOptions(tetris.gamePath, replaceExisting = false, searchAgain = true)
        assertEquals(setOf(ArtSlot.GRID, ArtSlot.LANDSCAPE, ArtSlot.WHEEL), sg.asked.last().second)
        assertEquals(shotAsks + 1, shots.asked.size)
        assertEquals(first.options, ArtOptionStore(rig.host).get(tetris.gamePath)!!.options)
    }

    @Test fun an_older_list_marked_wide_never_asks_screenscraper_again() = runTest {
        val sg = sgdb("Tetris.gb")
        val rig = Rig(this, listOf(tetris), more = listOf(shots("Tetris.gb"), sg))
        rig.host.files[ArtOptionStore.OLD_FILE] =
            """{"${tetris.gamePath}":{"options":[{"slot":"SCREENSHOT","url":"https://m/s.png","source":"screenscraper"}],"wide":true}}"""
        val r = rig.controller.artOptions(tetris.gamePath, replaceExisting = false)
        assertEquals("https://m/s.png", r.options.first().url)
        // ScreenScraper's list is whole; the others hold none of their options, so they may never have been asked.
        assertTrue(rig.http.calls.none { it.startsWith(ScraperRequest.API) }, "${rig.http.calls}")
        assertEquals(1, sg.asked.size)
    }

    @Test fun a_search_reports_options_as_each_source_answers() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("https://", OK_PNG)
        val found = mutableListOf<List<ArtOption>>()
        val result = rig.controller.artOptions(tetris.gamePath, replaceExisting = false, searchAgain = true) { found += it }
        assertEquals(listOf(1, 5), found.map { it.size })   // the screenshot source's, then SteamGridDB's on top
        assertEquals(found.last().map { it.key }.toSet(), result.options.map { it.key }.toSet())
        assertEquals(setOf(SourceId.LIBRETRO, SourceId.SGDB), assertNotNull(ArtOptionStore(rig.host).get(tetris.gamePath)).complete.keys)   // saved
    }

    @Test fun a_pick_while_the_panels_fetch_runs_goes_through_at_once_and_wins_its_slot() = runTest {
        val two = FakeSource(SourceId.LIBRETRO, slots = setOf(ArtSlot.SCREENSHOT)).apply {
            offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://o/Tetris-ss1"); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://o/Tetris-ss2")
        }
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(two))
        val mine = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 5)
        rig.http.on("Tetris-ss2", HttpResult(200, mine))
        rig.http.on("https://", OK_PNG)
        rig.http.delays["Tetris-ss1"] = 300   // the fetch's own download is slow
        val found = mutableListOf<List<ArtOption>>()
        var fetched = false
        launch { rig.controller.fetchGame(tetris.gamePath, replaceExisting = true, wide = true) { found += it }; fetched = true }   // Replace: its write would replace the pick
        testScheduler.runCurrent()
        val ss2 = found.single().first { it.url.endsWith("ss2") }
        var picked: Boolean? = null
        launch { picked = rig.controller.pickOption(tetris.gamePath, ss2) }
        testScheduler.advanceTimeBy(100)
        assertEquals(true, picked)   // not held until the fetch ends
        assertFalse(fetched)
        advanceUntilIdle()
        assertTrue(fetched)
        assertContentEquals(mine, rig.fs.bytesAt(shotPath))   // the fetch's later write left the pick alone
        assertEquals(shotPath, rig.host.applied.last { it.first == tetris.gamePath }.second.screenshot)   // the index has it too
        assertEquals(ss2.key, listed(rig).currentKeys[ArtSlot.SCREENSHOT])
    }

    @Test fun fetch_art_cut_short_searches_once() = runTest {
        // SteamGridDB stops in the wide pass: its lists are not complete, and the read right after the fetch asks no one.
        val sg = sgdb("Tetris.gb").apply { fail = { SourceStop("Key refused") } }
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sg))
        rig.http.on("https://", OK_PNG)
        rig.controller.fetchGame(tetris.gamePath, wide = true)
        assertFalse(SourceId.SGDB in assertNotNull(ArtOptionStore(rig.host).get(tetris.gamePath)).complete)
        val asked = sg.asked.size
        val result = rig.controller.artOptions(tetris.gamePath, replaceExisting = false, autoSearch = false)
        assertEquals(asked, sg.asked.size)
        assertTrue(result.options.any { it.url == "https://o/Tetris-ss" }, "${result.options}")
        // Change art later (autoSearch on): the cut-short list is searched again.
        rig.controller.artOptions(tetris.gamePath, replaceExisting = false)
        assertTrue(sg.asked.size > asked)
    }

    private suspend fun listed(rig: Rig): ArtOptionsResult = rig.controller.artOptions(tetris.gamePath, replaceExisting = false)

    @Test fun option_image_offline_keeps_option() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("Tetris-land2", OK_PNG)   // ahead of the catch-all, so the test can change it
        rig.http.on("https://", OK_PNG)
        val land = listed(rig).options.first { it.url == "https://g/Tetris-land2" }
        rig.http.set("Tetris-land2", HttpResult(-1, null))
        assertEquals(OptionImage(null, dropped = false), rig.controller.optionImage(tetris.gamePath, land))
        assertEquals(2, rig.http.count("Tetris-land2"))
        assertTrue(land in listed(rig).options)
        assertTrue(rig.cache.files.isEmpty())
    }

    @Test fun option_image_404_drops_option() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("Tetris-land2", OK_PNG)   // ahead of the catch-all, so the test can change it
        rig.http.on("https://", OK_PNG)
        val land = listed(rig).options.first { it.url == "https://g/Tetris-land2" }
        rig.http.set("Tetris-land2", HttpResult(404, null))
        assertEquals(OptionImage(null, dropped = true), rig.controller.optionImage(tetris.gamePath, land))
        assertFalse(listed(rig).options.any { it.key == land.key })
        // A good one is downloaded once, then served from the cache.
        val grid = listed(rig).options.first { it.url == "https://g/Tetris-grid2" }
        assertEquals(ContentRef("cache:${tetris.gamePath}\n${grid.key}"), rig.controller.optionImage(tetris.gamePath, grid).ref)
        assertEquals(ContentRef("cache:${tetris.gamePath}\n${grid.key}"), rig.controller.optionImage(tetris.gamePath, grid).ref)
        assertEquals(1, rig.http.count("Tetris-grid2"))
    }

    @Test fun a_dead_link_of_the_pick_is_kept_not_dropped() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("Tetris-land2", OK_PNG)   // ahead of the catch-all, so the test can change it
        rig.http.on("https://", OK_PNG)
        val land = listed(rig).options.first { it.url == "https://g/Tetris-land2" }
        assertTrue(rig.controller.pickOption(tetris.gamePath, land))
        rig.cache.files.clear()
        rig.http.set("Tetris-land2", HttpResult(404, null))
        assertEquals(OptionImage(null, dropped = false), rig.controller.optionImage(tetris.gamePath, land))
        assertTrue(listed(rig).options.any { it.key == land.key })
    }

    @Test fun a_dead_link_without_a_thumbnail_fails_the_pick_and_stays_listed() = runTest {
        val rig = Rig(this, listOf(tetris))
        val dead = ArtOption(ArtSlot.SCREENSHOT, "https://m/dead.png", SourceId.SS, assetId = "ss/us")
        ArtOptionStore(rig.host).record(tetris.gamePath, listOf(dead), ALL_LISTS)
        rig.http.on("https://m/dead", HttpResult(404, null))
        assertFalse(rig.controller.pickOption(tetris.gamePath, dead))
        assertEquals(listOf(dead), ArtOptionStore(rig.host).get(tetris.gamePath)?.options)
        assertNull(ArtOptionStore(rig.host).get(tetris.gamePath)?.picks?.get(ArtSlot.SCREENSHOT))
        assertTrue(rig.cache.files.isEmpty())
    }

    @Test fun ss_preview_signed_out_uses_dev_auth_only() = runTest {
        val media = "https://neoclone.screenscraper.fr/api2/mediaJeu.php?devid=DEV&devpassword=DEVPW&ssid=U&sspassword=P&media=ss"
        val rig = Rig(this, listOf(tetris))
        rig.http.on("romnom=", found("ss" to media, "box-2D" to "https://m/b.png"))
        rig.http.on("mediaJeu", OK_PNG)
        rig.http.on("https://m/", OK_PNG)
        val shot = listed(rig).options.first { it.source == SourceId.SS && it.slot == ArtSlot.SCREENSHOT }
        assertFalse("devid=" in shot.url || "ssid=" in shot.url || "password" in shot.url, shot.url)
        rig.http.calls.clear()
        assertNotNull(rig.controller.optionImage(tetris.gamePath, shot).ref)
        val url = rig.http.calls.single()
        assertTrue("devid=DEV" in url, url)
        assertFalse("ssid=" in url, url)
    }

    @Test fun a_fetched_files_stamped_ref_still_marks_its_option_current() = runTest {
        val fs = FakeRomsSource(dirs = mapOf("file:///h" to listOf("Roms"), "file:///h/Roms" to listOf("GB"), "file:///h/Roms/GB" to listOf("Tetris.gb")))
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb")), fs = fs, home = ContentRef("file:///h"))
        rig.http.on("https://", OK_PNG)
        rig.controller.fetchConsole(setOf("GB"))
        advanceUntilIdle()
        assertTrue(FileRefs.isVersioned(assertNotNull(rig.host.applied.last().second.screenshot)))
        val now = listed(rig)
        assertEquals(now.options.first { it.url == "https://o/Tetris-ss" }.key, now.currentKeys[ArtSlot.SCREENSHOT])
    }

    @Test fun pick_writes_marks_and_survives_bulk_replace() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("Tetris-land2", HttpResult(200, landBytes))
        rig.http.on("https://", OK_PNG)
        rig.controller.fetchConsole(setOf("GB"))
        advanceUntilIdle()
        assertContentEquals(OK_PNG.body, rig.fs.bytesAt(shotPath))
        val before = listed(rig)
        assertEquals(before.options.first { it.url == "https://o/Tetris-ss" }.key, before.currentKeys[ArtSlot.SCREENSHOT])   // the fetched screenshot's origin
        val land = before.options.first { it.url == "https://g/Tetris-land2" }
        assertTrue(rig.controller.pickOption(tetris.gamePath, land))
        // Written as the landscape art, in its own folder; the screenshot stays.
        val landPath = shotPath.replace("/screenshot/", "/landscape/")
        assertContentEquals(landBytes, rig.fs.bytesAt(landPath))
        assertContentEquals(OK_PNG.body, rig.fs.bytesAt(shotPath))
        assertEquals(land.key, listed(rig).currentKeys[ArtSlot.LANDSCAPE])
        assertEquals(land.key, ArtOptionStore(rig.host).get(tetris.gamePath)?.picks?.get(ArtSlot.LANDSCAPE))
        assertEquals(mapOf(tetris.gamePath to setOf(ArtSlot.LANDSCAPE)), rig.controller.picks())   // what the library scan reads
        assertEquals(landPath, rig.host.applied.last().second.landscape)
        assertFalse(rig.host.applied.last().second.heroShot)
        rig.controller.fetchAll(replaceExisting = true)
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertContentEquals(landBytes, rig.fs.bytesAt(landPath))
        assertEquals(land.key, listed(rig).currentKeys[ArtSlot.LANDSCAPE])
    }

    @Test fun pick_current_protects_it_without_a_write() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("https://o/", OK_PNG)
        rig.http.on("https://", HttpResult(200, landBytes))
        val result = listed(rig)
        val current = result.options.first { it.key == result.currentKeys[ArtSlot.SCREENSHOT] }
        val writes = logWrites(rig)
        val calls = rig.http.calls.size
        val applied = rig.host.applied.size
        assertTrue(rig.controller.pickOption(tetris.gamePath, current))
        assertEquals(writes, logWrites(rig))
        assertEquals(calls, rig.http.calls.size)
        assertEquals(applied, rig.host.applied.size)
        assertEquals(current.key, ArtOptionStore(rig.host).get(tetris.gamePath)?.picks?.get(ArtSlot.SCREENSHOT))
        assertTrue(ArtSlot.SCREENSHOT in ArtOptionStore(rig.host).pickedSlots(tetris.gamePath))
        // Replace existing leaves the picked screenshot, though the source now gives another picture.
        rig.http.set("https://o/", HttpResult(200, landBytes))
        rig.controller.fetchAll(replaceExisting = true)
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertContentEquals(OK_PNG.body, rig.fs.bytesAt(shotPath))
    }

    @Test fun a_failed_pick_write_restores_the_previous_pick() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("https://", OK_PNG)
        val options = listed(rig).options
        val land1 = options.first { it.url == "https://g/Tetris-land1" }
        val land2 = options.first { it.url == "https://g/Tetris-land2" }
        assertTrue(rig.controller.pickOption(tetris.gamePath, land1))
        rig.cache.files["${tetris.gamePath}\n${land2.key}"] = ByteArray(0)   // the fitter can't read it: the write fails
        assertFalse(rig.controller.pickOption(tetris.gamePath, land2))
        assertEquals(land1.key, ArtOptionStore(rig.host).get(tetris.gamePath)?.picks?.get(ArtSlot.LANDSCAPE))
        assertEquals(land1.key, listed(rig).currentKeys[ArtSlot.LANDSCAPE])
    }

    @Test fun reset_forgets_options_pick_and_cache() = runTest {
        val rig = Rig(this, listOf(tetris, sonic), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb", "Sonic.md"), sgdb("Tetris.gb", "Sonic.md")))
        rig.http.on("https://", OK_PNG)
        val land = listed(rig).options.first { it.url == "https://g/Tetris-land2" }
        assertNotNull(rig.controller.optionImage(tetris.gamePath, land).ref)
        assertTrue(rig.controller.pickOption(tetris.gamePath, land))
        val sonicLand = rig.controller.artOptions(sonic.gamePath, replaceExisting = false).options.first { it.slot == ArtSlot.LANDSCAPE }
        assertNotNull(rig.controller.optionImage(sonic.gamePath, sonicLand).ref)
        rig.controller.resetArt(setOf("GB"))
        assertNull(rig.fs.bytesAt(shotPath))
        assertNull(ArtOptionStore(rig.host).get(tetris.gamePath))
        assertFalse("${tetris.gamePath}\n${land.key}" in rig.cache.files)
        assertTrue("${sonic.gamePath}\n${sonicLand.key}" in rig.cache.files)   // another console's cache stays
        assertNotNull(ArtOptionStore(rig.host).get(sonic.gamePath))
        rig.controller.resetArt(null)
        assertTrue(rig.cache.files.isEmpty())
        assertNull(ArtOptionStore(rig.host).get(sonic.gamePath))
    }

    @Test fun previews_and_picks_are_cached_per_game() = runTest {
        // ScreenScraper's asset id ("ss/us") is the same for every game: each game's preview is its own.
        val rig = Rig(this, listOf(tetris, zelda))
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/t-ss.png"))
        rig.http.on("romnom=Zelda.gb", found("ss" to "https://m/z-ss.png"))
        rig.http.on("https://m/t-ss", HttpResult(200, byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1)))
        rig.http.on("https://m/z-ss", HttpResult(200, byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 2)))
        // Zelda's screenshot is hand-placed: the fetch keeps it, so its ScreenScraper one is not the current one.
        val zeldaShot = "Home/Roms/GB/.media/screenshot/Zelda.png"
        rig.fs.putMedia("screenshot", "Zelda.png", byteArrayOf(7))
        val t = listed(rig).options.first { it.source == SourceId.SS && it.slot == ArtSlot.SCREENSHOT }
        assertNotNull(rig.controller.optionImage(tetris.gamePath, t).ref)
        val zOptions = rig.controller.artOptions(zelda.gamePath, replaceExisting = false)
        val z = zOptions.options.first { it.source == SourceId.SS && it.slot == ArtSlot.SCREENSHOT }
        assertEquals(t.key, z.key)   // the same key within each game
        assertNull(zOptions.currentKeys[ArtSlot.SCREENSHOT])
        val zRef = assertNotNull(rig.controller.optionImage(zelda.gamePath, z).ref)
        assertEquals(2, rig.cache.files.size)
        assertTrue(zRef != rig.controller.optionImage(tetris.gamePath, t).ref)
        assertTrue(rig.controller.pickOption(zelda.gamePath, z))
        assertContentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 2), rig.fs.bytesAt(zeldaShot))
        assertContentEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1), rig.fs.bytesAt(shotPath))
    }

    @Test fun a_grid_and_landscape_with_the_same_asset_id_are_two_options() = runTest {
        val sg = FakeSource(SourceId.SGDB, slots = setOf(ArtSlot.GRID, ArtSlot.LANDSCAPE)).apply {
            offer("Tetris.gb", ArtSlot.GRID, "https://g/grid", assetId = "77")
            offer("Tetris.gb", ArtSlot.LANDSCAPE, "https://g/land", assetId = "77")
        }
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(sg))
        rig.http.on("https://g/grid", OK_PNG)
        rig.http.on("https://g/land", HttpResult(200, landBytes))
        val options = listed(rig).options
        assertEquals(setOf(ArtSlot.GRID, ArtSlot.LANDSCAPE), options.map { it.slot }.toSet(), "$options")
        assertEquals(2, options.map { it.key }.toSet().size)
        for (o in options) assertNotNull(rig.controller.optionImage(tetris.gamePath, o).ref)
        assertEquals(2, rig.cache.files.size)
    }

    @Test fun clear_cache_reports_bytes_and_keeps_links() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("https://", OK_PNG)
        val options = listed(rig).options
        val two = options.filter { it.slot == ArtSlot.LANDSCAPE }.take(2)
        for (o in two) assertNotNull(rig.controller.optionImage(tetris.gamePath, o).ref)
        assertEquals(6L, rig.controller.optionCacheSize())
        assertEquals(6L, rig.controller.clearOptionCache())
        assertEquals(0L, rig.controller.optionCacheSize())
        assertEquals(options, listed(rig).options)
    }
    @Test fun clear_unused_images_keeps_an_extra_games_art_in_the_home_media() = runTest {
        // Only Change art previews are cleared: a game's art in use, an extra folder's game's shared one in its home
        // console folder included, is never an unused image.
        val sonic = Scrape.extraGame("Sonic.md", "MD", dir = "Sega/Deep").copy(homeFolder = "Sega Genesis (MD)")
        val rig = Rig(this, listOf(sonic), FakeCredentials(devId = ""), more = listOf(shots("Sonic.md"), sgdb("Sonic.md")))
        rig.http.on("https://", OK_PNG)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        val shot = "Home/Roms/Sega Genesis (MD)/.media/screenshot/Sonic.png"
        assertNotNull(rig.fs.bytesAt(shot))
        val options = rig.controller.artOptions(sonic.gamePath, replaceExisting = false).options
        for (o in options.take(2)) assertNotNull(rig.controller.optionImage(sonic.gamePath, o).ref)
        assertTrue(rig.controller.optionCacheSize() > 0)
        assertTrue(rig.controller.clearOptionCache() > 0)
        assertEquals(0L, rig.controller.optionCacheSize())
        assertNotNull(rig.fs.bytesAt(shot))
        assertEquals(shot, rig.host.games.single().art.screenshot)
    }

    /** Tetris on an extra folder too: its art is the home copy's, in `Roms/GB/.media`. */
    private val tetrisCopy = Scrape.extraGame("Tetris.gb", "GB", dir = "Handheld").copy(homeFolder = "GB")

    @Test fun a_pick_on_one_copy_is_kept_from_a_replace_of_the_other() = runTest {
        val rig = Rig(this, listOf(tetris, tetrisCopy), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("Tetris-land2", HttpResult(200, landBytes))
        rig.http.on("https://", OK_PNG)
        val land = rig.controller.artOptions(tetrisCopy.gamePath, replaceExisting = false).options.first { it.url == "https://g/Tetris-land2" }
        assertTrue(rig.controller.pickOption(tetrisCopy.gamePath, land))
        val landPath = "Home/Roms/GB/.media/landscape/Tetris.png"
        assertContentEquals(landBytes, rig.fs.bytesAt(landPath))
        rig.controller.fetchAll(replaceExisting = true)
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, rig.controller.state.value.phase)
        assertContentEquals(landBytes, rig.fs.bytesAt(landPath))
    }

    @Test fun a_pick_fetch_or_delete_on_one_copy_shows_on_every_copy() = runTest {
        val rig = Rig(this, listOf(tetris, tetrisCopy), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("Tetris-land2", HttpResult(200, landBytes))
        rig.http.on("https://", OK_PNG)
        fun art(g: LibraryGameRef) = rig.host.games.first { it.gamePath == g.gamePath }.art
        // A fetch of the home copy.
        rig.controller.fetchGame(tetris.gamePath, replaceExisting = false, wide = false) {}
        assertEquals(shotPath, art(tetrisCopy).screenshot)
        // A pick on the extra copy.
        val land = rig.controller.artOptions(tetrisCopy.gamePath, replaceExisting = false).options.first { it.url == "https://g/Tetris-land2" }
        assertTrue(rig.controller.pickOption(tetrisCopy.gamePath, land))
        assertEquals("Home/Roms/GB/.media/landscape/Tetris.png", art(tetris).landscape)
        // Delete on the home copy.
        assertTrue(rig.controller.deleteArt(tetris.gamePath, ArtSlot.SCREENSHOT))
        assertNull(art(tetrisCopy).screenshot)
    }

    @Test fun change_art_marks_the_current_option_of_art_still_in_the_mirror() = runTest {
        val old = Scrape.extraGame("Sonic.md", "MD")
        val rig = Rig(this, listOf(old), FakeCredentials(devId = ""), more = listOf(shots("Sonic.md")))
        rig.http.on("https://", OK_PNG)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertNotNull(rig.fs.bytesAt("Home/Roms/.sources/x1/Genesis/.media/screenshot/Sonic.png"))
        val sonic = old.copy(homeFolder = "Sega Genesis (MD)", art = ArtRefs(screenshot = "Home/Roms/.sources/x1/Genesis/.media/screenshot/Sonic.png"))
        rig.host.games = listOf(sonic)
        val r = rig.controller.artOptions(sonic.gamePath, replaceExisting = false)
        assertEquals(r.options.first { it.url == "https://o/Sonic-ss" }.key, r.currentKeys[ArtSlot.SCREENSHOT])
    }

    private val box2dPath = "Home/Roms/GB/.media/boxart2d/Tetris.jpg"
    private val gridBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 2)

    /** SteamGridDB offering two grids per game, each with a thumbnail (`https://t/...`) beside its full image (`https://u/...`). */
    private fun thumbGrids(vararg files: String) = FakeSource(SourceId.SGDB, slots = setOf(ArtSlot.GRID, ArtSlot.LANDSCAPE)).apply {
        for (f in files) {
            val b = f.substringBefore('.')
            for (n in 1..2) offer(f, ArtSlot.GRID, "https://u/$b-grid$n", assetId = "g$n", thumb = "https://t/$b-grid$n")
            offer(f, ArtSlot.LANDSCAPE, "https://g/$b-land1")
        }
    }

    @Test fun previewUsesThumb() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(thumbGrids("Tetris.gb")))
        rig.http.on("https://", OK_PNG)
        val grid2 = listed(rig).options.single { it.assetId == "g2" }
        assertEquals("https://t/Tetris-grid2", grid2.thumb)
        rig.http.calls.clear(); rig.cache.files.clear()
        assertNotNull(rig.controller.optionImage(tetris.gamePath, grid2).ref)
        assertEquals(listOf("https://t/Tetris-grid2"), rig.http.calls)
        assertTrue(rig.controller.pickOption(tetris.gamePath, grid2))
        assertEquals(listOf("https://t/Tetris-grid2", "https://u/Tetris-grid2"), rig.http.calls)
        assertEquals(1, rig.cache.files.size)   // only the preview
    }

    @Test fun pickBox2dWritesBoxart2d() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), thumbGrids("Tetris.gb")))
        rig.http.on("https://u/Tetris-grid2", HttpResult(200, gridBytes))
        rig.http.on("https://", OK_PNG)
        rig.controller.fetchConsole(setOf("GB"))
        advanceUntilIdle()
        val before = listed(rig)
        val shotKey = assertNotNull(before.currentKeys[ArtSlot.SCREENSHOT])
        assertEquals(before.options.single { it.assetId == "g1" }.key, before.currentKeys[ArtSlot.BOX_2D])   // the fetched grid
        val shotBytes = rig.fs.bytesAt(shotPath)
        val grid2 = before.options.single { it.assetId == "g2" }
        assertTrue(rig.controller.pickOption(tetris.gamePath, grid2))
        assertContentEquals(gridBytes, rig.fs.bytesAt(box2dPath))
        assertContentEquals(shotBytes, rig.fs.bytesAt(shotPath))   // the screenshot is not touched
        val after = listed(rig)
        assertEquals(grid2.key, after.currentKeys[ArtSlot.BOX_2D])
        assertEquals(shotKey, after.currentKeys[ArtSlot.SCREENSHOT])
        assertEquals(box2dPath, rig.host.applied.last().second.box2d)
        assertEquals(mapOf(tetris.gamePath to setOf(ArtSlot.BOX_2D)), rig.controller.picks())
        // Replace existing leaves the picked box.
        rig.controller.fetchAll(replaceExisting = true)
        advanceUntilIdle()
        assertContentEquals(gridBytes, rig.fs.bytesAt(box2dPath))
    }

    private val mixPath = "Home/Roms/GB/.media/mix/Tetris.webp"

    @Test fun pickingAMixWritesTheMixSlotAndProtectsIt() = runTest {
        val mixes = FakeSource(SourceId.SS, slots = setOf(ArtSlot.MIX)).apply { offer("Tetris.gb", ArtSlot.MIX, "https://mx/Tetris-mix") }
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), mixes), pixels = FakePixels())
        rig.http.on("https://", OK_PNG)
        rig.controller.fetchConsole(setOf("GB"))
        advanceUntilIdle()
        val mix = listed(rig).options.single { it.slot == ArtSlot.MIX }
        assertTrue(rig.controller.pickOption(tetris.gamePath, mix))
        assertContentEquals(FakePixels.MIX_WEBP, rig.fs.bytesAt(mixPath))   // placed on the mix canvas
        assertEquals(setOf(ArtSlot.MIX), ArtOptionStore(rig.host).pickedSlots(tetris.gamePath))
        assertEquals(mix.key, listed(rig).currentKeys[ArtSlot.MIX])
        assertEquals(mixPath, rig.host.applied.last().second.mix)
        assertEquals(mapOf(tetris.gamePath to setOf(ArtSlot.MIX)), rig.controller.picks())
        rig.controller.fetchAll(replaceExisting = true)
        advanceUntilIdle()
        assertContentEquals(FakePixels.MIX_WEBP, rig.fs.bytesAt(mixPath))
        assertEquals(mix.key, listed(rig).currentKeys[ArtSlot.MIX])
    }

    @Test fun deadFullLinkKeepsArt() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(thumbGrids("Tetris.gb")))
        rig.http.on("https://u/Tetris-grid2", OK_PNG)   // ahead of the catch-all, so the test can change it
        rig.http.on("https://", OK_PNG)
        val grid2 = listed(rig).options.single { it.assetId == "g2" }
        val box = rig.fs.bytesAt(box2dPath)
        rig.http.set("https://u/Tetris-grid2", HttpResult(404, null))
        assertNotNull(rig.controller.optionImage(tetris.gamePath, grid2).ref)   // the thumbnail answers
        assertFalse(rig.controller.pickOption(tetris.gamePath, grid2))
        assertContentEquals(box, rig.fs.bytesAt(box2dPath))
        assertTrue(rig.controller.picks().isEmpty())
        assertTrue(listed(rig).options.any { it.key == grid2.key })
    }

    @Test fun currentKeysFromLog() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.fs.putMedia("boxart", "Tetris.png", OK_PNG.body!!)
        rig.host.files[ArtworkController.LOG_FILE] = logLines("Roms/GB/.media/boxart/Tetris.png" to ArtOrigin(SourceId.SS, "1", "a1"))
        val a1 = ArtOption(ArtSlot.BOX_3D, "https://m/b-a1.png", SourceId.SS, "1", "a1")
        val a2 = ArtOption(ArtSlot.BOX_3D, "https://m/b-a2.png", SourceId.SS, "1", "a2")
        val otherSlot = ArtOption(ArtSlot.BOX_2D, "https://m/b2-a1.png", SourceId.SS, "1", "a1")   // the same asset id, another slot
        ArtOptionStore(rig.host).record(tetris.gamePath, listOf(otherSlot, a2, a1), ALL_LISTS)
        val result = rig.controller.artOptions(tetris.gamePath, replaceExisting = false, autoSearch = false)
        assertEquals(mapOf(ArtSlot.BOX_3D to a1.key), result.currentKeys)
    }

    @Test fun resetForgetsPicksAllSlots() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb"), sgdb("Tetris.gb")))
        rig.http.on("https://", OK_PNG)
        val options = listed(rig).options
        assertTrue(rig.controller.pickOption(tetris.gamePath, options.first { it.url == "https://g/Tetris-land2" }))
        assertTrue(rig.controller.pickOption(tetris.gamePath, options.first { it.url == "https://g/Tetris-grid2" }))
        assertEquals(mapOf(tetris.gamePath to setOf(ArtSlot.LANDSCAPE, ArtSlot.BOX_2D)), rig.controller.picks())
        rig.controller.resetArt(setOf("GB"))
        assertNull(rig.controller.picks()[tetris.gamePath])
    }
    private fun logLines(vararg entries: Pair<String, ArtOrigin?>) = entries.joinToString("") { (p, o) -> WrittenArtLog.line(p, o) }

    @Test fun heroShotsAreTheLoggedSteamGridDbScreenshots() = runTest {
        val rig = Rig(this, emptyList())
        val sgdb = ArtOrigin(SourceId.SGDB, "1", "2")
        rig.host.files[ArtworkController.LOG_FILE] = logLines(
            "Roms/GB/.media/screenshot/Tetris.jpg" to sgdb,
            "Roms/GB/.media/screenshot/Mario v1.1.png" to sgdb,                        // dots in the base name
            "Roms/GB/.media/screenshot/Zelda.png" to ArtOrigin(SourceId.SS, "9", "ss"),  // not SteamGridDB
            "Roms/GB/.media/screenshot/Kirby.png" to null,                             // unknown origin
            "Roms/GB/.media/boxart2d/Tetris.png" to sgdb,                              // a grid, not a screenshot
            "Roms/.sources/x1/GB/.media/screenshot/Sonic.jpg" to sgdb,
        )
        assertEquals(
            setOf("Roms/GB/.media/screenshot/Tetris.jpg", "Roms/GB/.media/screenshot/Mario v1.1.png", "Roms/.sources/x1/GB/.media/screenshot/Sonic.jpg"),
            rig.controller.heroShots(),
        )
    }

    @Test fun theScanFlagsHeroesFromTheControllersLog() = runTest {
        val gb = "Home/Roms/Game Boy (GB)"
        val src = FakeRomsSource(
            mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Game Boy (GB)"),
                gb to listOf("G.gb", "H.gb", "Mario v1.1.gb", ".media"),
                "$gb/.media" to listOf("screenshot", "hero"),
                "$gb/.media/screenshot" to listOf("G.png", "G.jpg", "Mario v1.1.png"),
                "$gb/.media/hero" to listOf("H.jpg"),
            ),
        )
        val rig = Rig(this, emptyList(), fs = src)
        val sgdb = ArtOrigin(SourceId.SGDB, "1", "2")
        rig.host.files[ArtworkController.LOG_FILE] = logLines(
            "Roms/Game Boy (GB)/.media/screenshot/G.jpg" to sgdb,           // under a hand-placed G.png, which is shown
            "Roms/Game Boy (GB)/.media/screenshot/Mario v1.1.png" to sgdb,
            "Roms/Game Boy (GB)/.media/hero/H.jpg" to sgdb,                 // the hero kind's own file: never moved
        )
        val move = rig.controller.legacyArtMove(src)
        val home = ContentRef("Home")
        val scanner = LibraryScanner(
            src, Sidecars(src, MemorySidecarStore()) { home },
            heroShots = { rig.controller.heroShots() }, legacyMove = { move },
        )
        val index = scanner.scan(home, emptyList(), emptyMap())
        val games = index.systems.flatMap { it.games }.associateBy { it.file }
        assertEquals("$gb/.media/screenshot/G.png", games.getValue("G.gb").screenshot)
        assertFalse(games.getValue("G.gb").heroShot)   // as the engine reads the shown file
        assertTrue(games.getValue("Mario v1.1.gb").heroShot)
        assertNull(games.getValue("H.gb").screenshot)
        assertFalse(games.getValue("H.gb").heroShot)
        assertEquals("$gb/.media/hero/H.jpg", games.getValue("H.gb").hero)
        assertEquals(listOf("H.jpg"), src.childNames("$gb/.media/hero"))
        // readArt agrees.
        val art = scanner.readArt(index)
        assertEquals(listOf(false, true, false), listOf("G.gb", "Mario v1.1.gb", "H.gb").map { art.getValue(Triple("home", "Roms/Game Boy (GB)", it)).heroShot })
        assertEquals("$gb/.media/hero/H.jpg", art.getValue(Triple("home", "Roms/Game Boy (GB)", "H.gb")).hero)
    }

    @Test fun aHandPlacedHeroMovedEarlierKeepsHeroDrawingUntilAFetchReplacesIt() = runTest {
        val rig = Rig(this, listOf(tetris), FakeCredentials(devId = ""), more = listOf(shots("Tetris.gb")))
        rig.http.on("https://", OK_PNG)
        val media = rig.fs.ensurePath(Scrape.home, listOf("Roms", "GB", ".media"))!!
        // An earlier one-time move put a hand-placed hero in the screenshot slot and listed it.
        val moved = "Roms/GB/.media/screenshot/Tetris.jpg"
        rig.fs.writeBytes(rig.fs.ensurePath(media, listOf("screenshot"))!!, "Tetris.jpg", byteArrayOf(5))
        rig.host.files[MovedHeroes.FILE] = "$moved\n"
        rig.fs.writeBytes(rig.fs.ensurePath(media, listOf("boxart"))!!, "Tetris.png", byteArrayOf(6))
        ArtLogStore(rig.host, ArtworkController.LOG_FILE).add(listOf("Roms/GB/.media/boxart/Tetris.png" to null))   // the app's box
        assertTrue(moved in rig.controller.heroShots())   // the scan's hero set
        // Reset: never deleted (not logged), and the engine's re-read still draws it as a hero.
        rig.controller.resetArt(setOf("GB"))
        assertContentEquals(byteArrayOf(5), rig.fs.bytesAt("Home/$moved"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        val art = rig.host.applied.last { it.first == tetris.gamePath }.second
        assertEquals("Home/$moved", art.screenshot)
        assertTrue(art.heroShot)
        // A fetch under Replace writes a real screenshot over it: no longer a hero.
        rig.controller.fetchGame(tetris.gamePath, replaceExisting = true)
        assertNull(rig.fs.bytesAt("Home/$moved"))
        assertFalse(moved in rig.controller.heroShots())
        assertFalse(rig.host.applied.last { it.first == tetris.gamePath }.second.heroShot)
    }

    private val shotChain = listOf(ArtChain(listOf(ArtSlot.SCREENSHOT)))

    /** A jeuInfos answer (game id 42) with a synopsis and the given media. */
    private fun withInfo(vararg media: Pair<String, String>) = Scrape.json(
        """{"response":{"jeu":{"id":"42","synopsis":[{"langue":"en","text":"Blocks fall."}],""" +
            """"medias":[${media.joinToString(",") { (t, u) -> """{"type":"$t","region":"us","url":"$u"}""" }}]}}}""",
    )

    @Test fun a_browse_fetch_downloads_only_the_missing_slots_and_the_info_from_one_lookup_quietly() = runTest {
        val boxOnly = Scrape.homeGame("Tetris.gb", have = ArtHave(box = true))
        val rig = Rig(this, listOf(boxOnly), creds = FakeCredentials().apply { user = "me"; password = "pw" })
        rig.http.on("romnom=Tetris.gb", withInfo("ss" to "https://m/s.png", "box-2D" to "https://m/b.png"))
        rig.http.on("https://m/", OK_PNG)
        val before = rig.controller.state.value
        assertTrue(rig.controller.wantsArt(boxOnly, shotChain))
        assertFalse(rig.controller.wantsArt(Scrape.homeGame("Tetris.gb", have = Scrape.HAS_ART).copy(art = ArtRefs(boxart = "b", screenshot = "s")), shotChain))
        assertEquals(QuietArt.DONE, rig.controller.fetchArtQuietly(boxOnly, shotChain))
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(0, rig.http.count("ssuserInfos"))   // no job start: no quota read beside the lookup
        assertEquals(1, rig.http.count("https://m/s.png"))
        assertEquals(0, rig.http.count("https://m/b.png"))   // the box it has is never replaced
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
        assertEquals("Blocks fall.", rig.controller.info!!.read(boxOnly)?.synopsis)
        assertEquals(boxOnly.gamePath, rig.host.applied.single().first)
        assertEquals(before, rig.controller.state.value)   // no job, no progress
        assertTrue(rig.runner.calls.isEmpty())
        assertNull(rig.host.files[ArtworkController.JOB_FILE])
        assertFalse(rig.controller.busy)
    }

    @Test fun a_browse_fetch_reports_screenscrapers_stops_and_no_connection_as_the_info_lookup_does() = runTest {
        for ((answer, note) in listOf(HttpResult(430, null) to ScreenScraperSource.DAILY_LIMIT, HttpResult(503, null) to ScreenScraperSource.UNAVAILABLE)) {
            val rig = Rig(this, listOf(tetris))
            rig.http.on("romnom=Tetris.gb", answer)
            val e = assertFailsWith<SourceStop> { rig.controller.fetchArtQuietly(tetris, shotChain) }
            assertEquals(note, e.note)
            assertEquals(ScrapeState(), rig.controller.state.value)
        }
        val offline = Rig(this, listOf(tetris))
        offline.http.on("romnom=Tetris.gb", HttpResult(-1, null))
        assertEquals(ScrapeEngine.NO_CONNECTION, assertFailsWith<JobPause> { offline.controller.fetchArtQuietly(tetris, shotChain) }.reason)
    }

    @Test fun a_browse_fetch_is_not_made_for_a_game_no_source_fetches_or_while_a_job_runs() = runTest {
        val loose = Scrape.homeGame("Loose.gb", tag = "", dir = "Roms")
        val rig = Rig(this, listOf(loose, tetris, zelda))
        assertFalse(rig.controller.wantsArt(loose, shotChain))
        assertEquals(QuietArt.NOT_WANTED, rig.controller.fetchArtQuietly(loose, shotChain))
        rig.answerAll()
        rig.http.latency = 1_000
        rig.controller.fetchMissing()
        advanceTimeBy(500)
        assertTrue(rig.controller.busy)
        assertEquals(QuietArt.BUSY, rig.controller.fetchArtQuietly(zelda, shotChain))
        advanceUntilIdle()
        assertEquals(1, rig.http.count("romnom=Zelda.gb"))   // the job's own
        assertEquals(0, rig.http.count("romnom=Loose.gb"))
    }

    // The user's own fetch of the game, waited out, is what the background run reads: it asks nothing more.
    @Test fun a_browse_fetch_behind_a_users_fetch_of_the_game_reads_the_art_it_left() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.http.on("romnom=Tetris.gb", Scrape.BOTH)
        rig.http.on("https://m/", OK_PNG)
        rig.http.latency = 1_000
        val user = launch { rig.controller.fetchGame(tetris.gamePath) }
        advanceTimeBy(500)   // the user's lookup is in flight
        assertEquals(QuietArt.NOT_WANTED, rig.controller.fetchArtQuietly(tetris, shotChain))
        user.join()
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(1, rig.http.count("https://m/s.png"))
    }

    @Test fun a_hidden_game_is_not_wanted_by_a_browse_fetch() = runTest {
        val rig = Rig(this, emptyList())
        rig.host.hidden = listOf(tetris)
        assertEquals(QuietArt.NOT_WANTED, rig.controller.fetchArtQuietly(tetris, shotChain))
        assertEquals(0, rig.http.count("jeuInfos"))
    }

    @Test fun layout_scoped_browse_list_screenshot_downloads_only_screenshot_and_info() = runTest {
        val sgHttp = FakeHttp()
        val creds = FakeCredentials().apply { sgdbKey = "KEY" }
        val rig = Rig(this, listOf(tetris), creds, more = listOf(SteamGridDbSource(sgHttp, { creds.sgdbKey }, { 0L }) {}))
        rig.http.on("romnom=Tetris.gb", withInfo("ss" to "https://m/s.png", "box-3D" to "https://m/b3.png", "box-2D" to "https://m/b2.png", "wheel" to "https://m/w.png"))
        rig.http.on("https://m/", OK_PNG)
        val listShot = listOf(ArtChain(listOf(ArtSlot.SCREENSHOT), satisfiedBy = setOf(ArtSlot.HERO)))
        assertTrue(rig.controller.wantsArt(tetris, listShot))
        assertEquals(QuietArt.DONE, rig.controller.fetchArtQuietly(tetris, listShot))
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(1, rig.http.count("https://m/s.png"))
        assertEquals(0, rig.http.count("https://m/b3.png"))
        assertEquals(0, rig.http.count("https://m/b2.png"))
        assertEquals(0, rig.http.count("https://m/w.png"))
        assertEquals(0, sgHttp.count("steamgriddb.com"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
        assertEquals("Blocks fall.", rig.controller.info!!.read(tetris)?.synopsis)
    }

    @Test fun layout_scoped_browse_minimal_downloads_no_artwork() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.http.on("romnom=Tetris.gb", withInfo("ss" to "https://m/s.png"))
        rig.http.on("https://m/", OK_PNG)
        assertFalse(rig.controller.wantsArt(tetris, emptyList()))
        assertEquals(QuietArt.NOT_WANTED, rig.controller.fetchArtQuietly(tetris, emptyList()))
        assertEquals(0, rig.http.count("jeuInfos"))
        assertEquals(0, rig.http.count("https://m/"))
    }

    @Test fun layout_scoped_browse_square_uses_steamgriddb_first_and_skips_screenscraper() = runTest {
        val sgHttp = FakeHttp()
        val creds = FakeCredentials().apply { sgdbKey = "KEY" }
        val rig = Rig(this, listOf(tetris), creds, more = listOf(SteamGridDbSource(sgHttp, { creds.sgdbKey }, { 0L }) {}))
        sgHttp.on("search/autocomplete", HttpResult(200, """{"success":true,"data":[{"id":7,"name":"Tetris","verified":true}]}""".encodeToByteArray()))
        sgHttp.on("dimensions=512x512", HttpResult(200, """{"success":true,"data":[{"id":101,"url":"https://sg/sq.png","width":512,"height":512,"mime":"image/png"}]}""".encodeToByteArray()))
        rig.http.on("https://sg/sq.png", OK_PNG)
        rig.http.on("romnom=Tetris.gb", withInfo("ss" to "https://m/s.png", "box-2D" to "https://m/b2.png"))
        val squareChain = listOf(ArtChain(listOf(ArtSlot.SQUARE, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT)))
        assertTrue(rig.controller.wantsArt(tetris, squareChain))
        assertEquals(QuietArt.DONE, rig.controller.fetchArtQuietly(tetris, squareChain))
        assertEquals(1, rig.http.count("https://sg/sq.png"))
        assertEquals(0, rig.http.count("jeuInfos"))
        assertEquals(0, rig.http.count("https://m/b2.png"))
        assertEquals(0, rig.http.count("https://m/s.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/square/Tetris.png"))
    }

    @Test fun layout_scoped_browse_square_and_portrait_fallback_to_2d_box_then_screenshot() = runTest {
        val sgHttp = FakeHttp()
        val creds = FakeCredentials().apply { sgdbKey = "KEY" }
        val rig = Rig(this, listOf(tetris, zelda), creds, more = listOf(SteamGridDbSource(sgHttp, { creds.sgdbKey }, { 0L }) {}))
        sgHttp.on("search/autocomplete", HttpResult(200, """{"success":true,"data":[]}""".encodeToByteArray()))
        rig.http.on("romnom=Tetris.gb", withInfo("box-2D" to "https://m/b2.png", "ss" to "https://m/s.png"))
        rig.http.on("romnom=Zelda.gb", withInfo("ss" to "https://m/zs.png"))
        rig.http.on("https://m/", OK_PNG)

        // Square missing: the 2D box, not the screenshot.
        val squareChain = listOf(ArtChain(listOf(ArtSlot.SQUARE, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT)))
        assertEquals(QuietArt.DONE, rig.controller.fetchArtQuietly(tetris, squareChain))
        assertEquals(1, rig.http.count("https://m/b2.png"))
        assertEquals(0, rig.http.count("https://m/s.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/boxart2d/Tetris.png"))
        assertNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Tetris.png"))

        // Portrait missing and no 2D box: the screenshot, in one ScreenScraper lookup.
        val portraitChain = listOf(ArtChain(listOf(ArtSlot.PORTRAIT, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT)))
        assertEquals(QuietArt.DONE, rig.controller.fetchArtQuietly(zelda, portraitChain))
        assertEquals(1, rig.http.count("romnom=Zelda.gb"))
        assertEquals(1, rig.http.count("https://m/zs.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Zelda.png"))
    }

    @Test fun layout_scoped_browse_landscape_tries_steamgriddb_landscape_then_hero_then_screenscraper() = runTest {
        val sgHttp = FakeHttp()
        val creds = FakeCredentials().apply { sgdbKey = "KEY" }
        val rig = Rig(this, listOf(tetris, zelda), creds, more = listOf(SteamGridDbSource(sgHttp, { creds.sgdbKey }, { 0L }) {}))
        sgHttp.on("search/autocomplete/Tetris", HttpResult(200, """{"success":true,"data":[{"id":7,"name":"Tetris","verified":true}]}""".encodeToByteArray()))
        sgHttp.on("grids/game/7?dimensions=920x430", HttpResult(200, """{"success":true,"data":[]}""".encodeToByteArray()))
        sgHttp.on("heroes/game/7", HttpResult(200, """{"success":true,"data":[{"id":201,"url":"https://sg/hero.png","width":1920,"height":620,"mime":"image/png"}]}""".encodeToByteArray()))
        sgHttp.on("search/autocomplete/Zelda", HttpResult(200, """{"success":true,"data":[]}""".encodeToByteArray()))
        rig.http.on("https://sg/hero.png", OK_PNG)
        rig.http.on("romnom=Zelda.gb", withInfo("ss" to "https://m/zs.png"))
        rig.http.on("https://m/zs.png", OK_PNG)

        val landscapeChain = listOf(ArtChain(listOf(ArtSlot.LANDSCAPE, ArtSlot.HERO, ArtSlot.SCREENSHOT)))
        // Tetris: no SteamGridDB landscape, its hero serves; ScreenScraper is never asked.
        assertEquals(QuietArt.DONE, rig.controller.fetchArtQuietly(tetris, landscapeChain))
        assertEquals(1, sgHttp.count("search/autocomplete/Tetris"))   // the search is cached from landscape to hero
        assertEquals(1, rig.http.count("https://sg/hero.png"))
        assertEquals(0, rig.http.count("romnom=Tetris.gb"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/hero/Tetris.png"))

        // Zelda: no SteamGridDB landscape or hero: the ScreenScraper screenshot.
        assertEquals(QuietArt.DONE, rig.controller.fetchArtQuietly(zelda, landscapeChain))
        assertEquals(1, rig.http.count("romnom=Zelda.gb"))
        assertEquals(1, rig.http.count("https://m/zs.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/screenshot/Zelda.png"))
    }

    // "Which game is this?", quiet matches and per-kind delete.

    /** A rig with SteamGridDB itself on [sgHttp] (ScreenScraper off), its key [key]. */
    private fun TestScope.sgRig(games: List<LibraryGameRef>, key: String? = "KEY", extras: ArtExtras = ArtExtras()): Pair<Rig, FakeHttp> {
        val creds = FakeCredentials(devId = "").apply { sgdbKey = key }
        val sgHttp = FakeHttp()
        return Rig(this, games, creds, more = listOf(SteamGridDbSource(sgHttp, { creds.sgdbKey }, { 0L }) {}), extras = { extras }) to sgHttp
    }

    @Test fun kinds_follow_the_settings_and_the_key() = runTest {
        val app = Scrape.androidGame("com.a", "A")
        val (rig, _) = sgRig(listOf(tetris, app), key = null, extras = ArtExtras(box2d = true, portrait = true))
        assertFalse(rig.controller.sgdbOn)
        assertEquals(listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D), rig.controller.kindsOn(tetris.gamePath))
        rig.creds.sgdbKey = "KEY"
        assertTrue(rig.controller.sgdbOn)
        assertEquals(
            listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO),
            rig.controller.kindsOn(tetris.gamePath),
        )
        // The 2D box always (most often its box); SteamGridDB's kinds as a ROM game's.
        assertEquals(
            listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO),
            rig.controller.kindsOn(app.gamePath),
        )
        val (all, _) = sgRig(listOf(tetris, app), extras = ArtExtras(box2d = true, wheel = true, mix = true, portrait = true))
        assertEquals(
            listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL, ArtSlot.MIX, ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO),
            all.controller.kindsOn(tetris.gamePath),
        )
        assertEquals(
            listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL, ArtSlot.MIX, ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO),
            all.controller.kindsOn(app.gamePath),
        )
        val (some, _) = sgRig(listOf(app), extras = ArtExtras(square = false, landscape = true, portrait = false, hero = false))
        assertEquals(listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.LANDSCAPE), some.controller.kindsOn(app.gamePath))
        val (none, _) = sgRig(listOf(app), key = null)
        assertEquals(listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D), none.controller.kindsOn(app.gamePath))   // its boxes always
    }

    @Test fun steamgriddb_tabs_follow_their_switches() = runTest {
        val (rig, _) = sgRig(listOf(tetris), extras = ArtExtras(square = false, landscape = true, portrait = false, hero = false))
        assertEquals(listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.LANDSCAPE), rig.controller.kindsOn(tetris.gamePath))
        val (other, _) = sgRig(listOf(tetris), extras = ArtExtras(square = true, landscape = false, portrait = true, hero = false))
        assertEquals(listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.SQUARE, ArtSlot.PORTRAIT), other.controller.kindsOn(tetris.gamePath))
        val (hero, _) = sgRig(listOf(tetris), extras = ArtExtras(square = false, landscape = false, portrait = false, hero = true))
        assertEquals(listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.HERO), hero.controller.kindsOn(tetris.gamePath))
        // Switched on but no key: none.
        val (noKey, _) = sgRig(listOf(tetris), key = null, extras = ArtExtras(square = true, landscape = true, portrait = true))
        assertEquals(listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D), noKey.controller.kindsOn(tetris.gamePath))
    }

    @Test fun game_sources_give_android_apps_screenscraper_too() = runTest {
        val app = Scrape.androidGame("com.a", "A")
        val creds = FakeCredentials().apply { sgdbKey = "KEY" }
        val rig = Rig(this, listOf(tetris, app), creds, more = listOf(SteamGridDbSource(FakeHttp(), { creds.sgdbKey }, { 0L }) {}))
        assertEquals(listOf(SourceId.SGDB, SourceId.SS), rig.controller.gameSources(tetris.gamePath))
        assertEquals(listOf(SourceId.SGDB, SourceId.SS), rig.controller.gameSources(app.gamePath))
        rig.creds.sgdbKey = null   // no SteamGridDB key: ScreenScraper still lets the app be picked
        assertEquals(listOf(SourceId.SS), rig.controller.gameSources(tetris.gamePath))
        assertEquals(listOf(SourceId.SS), rig.controller.gameSources(app.gamePath))
    }

    @Test fun an_android_app_searches_screenscraper_on_android_or_the_console_chosen() = runTest {
        val app = Scrape.androidGame("com.a", "A")
        val rig = Rig(this, listOf(app))
        rig.http.on("systemeid=63", Scrape.json("""{"response":{"jeux":[{"id":"1","noms":[{"region":"wor","text":"A"}]}]}}"""))
        rig.http.on("systemeid=60", Scrape.json("""{"response":{"jeux":[{"id":"7","noms":[{"region":"wor","text":"A Remastered"}]}]}}"""))
        val own = rig.controller.gameChoices(app.gamePath, SourceId.SS)
        assertEquals(ScraperSystems.ANDROID, own.system)
        assertEquals(listOf("A" to null), own.choices.map { it.name to it.system })
        val ps4 = rig.controller.gameChoices(app.gamePath, SourceId.SS, "A Remastered", 60)
        assertEquals(60, ps4.system)
        assertEquals(listOf("A Remastered" to 60), ps4.choices.map { it.name to it.system })
        assertTrue(rig.http.calls.last().contains("jeuRecherche") && rig.http.calls.last().contains("recherche=A+Remastered"), rig.http.calls.last())
    }

    @Test fun an_android_app_picked_on_another_console_fetches_that_game_by_id() = runTest {
        val app = Scrape.androidGame("com.a", "A")
        val rig = Rig(this, listOf(app))
        rig.http.on("gameid=7", Scrape.json("""{"response":{"jeu":{"id":"7","medias":[{"type":"ss","region":"us","url":"https://m/7-ss.png"},{"type":"box-2D","region":"us","url":"https://m/7-box.png"}]}}}"""))
        rig.http.on("https://m/", OK_PNG)
        assertTrue(rig.controller.pickGame(app.gamePath, GameChoice(SourceId.SS, "7", "A", "2019", system = 60)))
        val m = assertNotNull(rig.controller.info).match(app)
        assertEquals(Triple("7", true, 60), Triple(m.ssId, m.ssPicked, m.ssSystem))
        val asked = rig.http.calls.filter { it.contains("jeuInfos") }
        assertTrue(asked.isNotEmpty() && asked.all { it.contains("gameid=7") && it.contains("systemeid=60") }, "$asked")
        assertEquals(0, rig.http.count("jeuRecherche"))   // never by name once picked
        assertNotNull(rig.art.files[app.fileName])   // the picked game's screenshot
    }

    @Test fun a_rom_game_picked_on_another_console_is_looked_up_there() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.http.on("gameid=3", Scrape.json("""{"response":{"jeu":{"id":"3","synopsis":[{"langue":"en","text":"The port."}],"medias":[]}}}"""))
        assertTrue(assertNotNull(rig.controller.info).updateMatch(tetris) { it.picked(SourceId.SS, "3", 12) })
        val r = assertIs<InfoResult.Found>(rig.controller.lookupInfo(tetris))
        assertEquals("The port.", r.info.synopsis)
        assertTrue(rig.http.calls.single { it.contains("jeuInfos") }.contains("systemeid=12"))
    }

    @Test fun game_sources_list_screenscraper_only_when_it_is_on_and_knows_the_game() = runTest {
        val unknown = Scrape.homeGame("a.zzz", tag = "NOPE")
        val on = Rig(this, listOf(tetris, unknown))
        assertEquals(listOf(SourceId.SS), on.controller.gameSources(tetris.gamePath))
        assertEquals(emptyList(), on.controller.gameSources(unknown.gamePath))
        val (off, _) = sgRig(listOf(tetris))
        assertEquals(listOf(SourceId.SGDB), off.controller.gameSources(tetris.gamePath))
    }

    @Test fun a_source_the_game_has_no_list_for_gives_no_choices_and_no_pick() = runTest {
        val unknown = Scrape.homeGame("a.zzz", tag = "NOPE")
        val rig = Rig(this, listOf(unknown))
        rig.http.on("jeuRecherche", Scrape.search(listOf("A") to emptyList()))
        assertEquals(GameChoicesResult(emptyList(), null), rig.controller.gameChoices(unknown.gamePath, SourceId.SS))
        assertFalse(rig.controller.pickGame(unknown.gamePath, GameChoice(SourceId.SS, "3", "A", null)))
        assertTrue(rig.http.calls.isEmpty())
        assertNull(assertNotNull(rig.controller.info).match(unknown).ssId)
        val (sg, sgHttp) = sgRig(listOf(tetris), key = null)   // SteamGridDB off
        assertEquals(GameChoicesResult(emptyList(), null), sg.controller.gameChoices(tetris.gamePath, SourceId.SGDB))
        assertFalse(sg.controller.pickGame(tetris.gamePath, GameChoice(SourceId.SGDB, "5247", "Tetris", null)))
        assertTrue(sgHttp.calls.isEmpty())
    }

    @Test fun quiet_match_saves_an_unpicked_id() = runTest {
        val (rig, sgHttp) = sgRig(listOf(tetris))
        sgHttp.on("search/autocomplete/", Scrape.json(SgdbFixtures.autocomplete))
        assertEquals(QuietMatch.MATCHED, rig.controller.quietMatch(tetris.gamePath))
        val m = assertNotNull(rig.controller.info).match(tetris)
        assertEquals("5247", m.sgdbId)   // the verified one of the two exact names
        assertFalse(m.sgdbPicked)
        assertEquals(QuietMatch.NOT_NEEDED, rig.controller.quietMatch(tetris.gamePath))   // saved now: not asked again
        assertEquals(1, sgHttp.count("search/autocomplete/"))
    }

    @Test fun quiet_match_offline_is_not_not_found() = runTest {
        val (rig, sgHttp) = sgRig(listOf(tetris))
        sgHttp.set("search/autocomplete/", HttpResult(-1, null))
        assertEquals(QuietMatch.OFFLINE, rig.controller.quietMatch(tetris.gamePath))
        sgHttp.set("search/autocomplete/", Scrape.json("""{"success":true,"data":[{"id":17,"name":"Tetris Effect","verified":true}]}"""))
        assertEquals(QuietMatch.NOT_FOUND, rig.controller.quietMatch(tetris.gamePath))
        assertNull(assertNotNull(rig.controller.info).match(tetris).sgdbId)
    }

    @Test fun quiet_match_not_needed_without_a_key() = runTest {
        val (rig, sgHttp) = sgRig(listOf(tetris), key = null)
        sgHttp.on("search/autocomplete/", Scrape.json(SgdbFixtures.autocomplete))
        assertEquals(QuietMatch.NOT_NEEDED, rig.controller.quietMatch(tetris.gamePath))
        assertTrue(sgHttp.calls.isEmpty())
    }

    @Test fun game_choices_name_the_current_match() = runTest {
        val (rig, sgHttp) = sgRig(listOf(tetris))
        sgHttp.on("search/autocomplete/Tetris", Scrape.json(SgdbFixtures.autocomplete))
        rig.controller.quietMatch(tetris.gamePath)
        val r = rig.controller.gameChoices(tetris.gamePath, SourceId.SGDB)
        assertEquals(listOf("5246", "5247", "17"), r.choices.map { it.id })
        assertEquals("5247", r.current)
        assertFalse(r.offline)
        sgHttp.set("search/autocomplete/Tetris", HttpResult(-1, null))
        assertEquals(GameChoicesResult(emptyList(), "5247", offline = true), rig.controller.gameChoices(tetris.gamePath, SourceId.SGDB, "Tetris DX"))
        assertTrue(sgHttp.calls.last().endsWith("search/autocomplete/Tetris%20DX"), sgHttp.calls.last())
    }

    @Test fun picking_a_game_refills_kinds_not_hand_picked() = runTest {
        // Two SteamGridDB games under one name: each kind's first option is game 1's until the user picks game 2.
        val sg = FakeSource(SourceId.SGDB, slots = setOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.SQUARE)).apply {
            byMatch = true
            for (g in listOf("1", "2")) {
                offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://g/$g-ss1", gameId = g); offer("Tetris.gb", ArtSlot.SCREENSHOT, "https://g/$g-ss2", gameId = g)
                offer("Tetris.gb", ArtSlot.BOX_3D, "https://g/$g-box", gameId = g)
                offer("Tetris.gb", ArtSlot.SQUARE, "https://g/$g-sq", gameId = g)
            }
        }
        val creds = FakeCredentials(devId = "").apply { sgdbKey = "KEY" }
        val rig = Rig(this, listOf(tetris), creds, more = listOf(sg))
        val bytes = listOf("1-ss1", "1-ss2", "1-box", "1-sq", "2-ss1", "2-ss2", "2-box", "2-sq").withIndex().associate { (i, u) -> u to byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, i.toByte()) }
        for ((u, b) in bytes) rig.http.on("https://g/$u", HttpResult(200, b))
        val options = rig.controller.artOptions(tetris.gamePath, replaceExisting = false).options
        assertContentEquals(bytes["1-box"], rig.fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertTrue(rig.controller.pickOption(tetris.gamePath, options.first { it.url.endsWith("1-ss2") }))

        assertTrue(rig.controller.pickGame(tetris.gamePath, GameChoice(SourceId.SGDB, "2", "Tetris", null)))
        assertContentEquals(bytes["1-ss2"], rig.fs.bytesAt(shotPath))   // hand-picked: kept
        assertContentEquals(bytes["2-box"], rig.fs.bytesAt("Home/Roms/GB/.media/boxart/Tetris.png"))
        assertContentEquals(bytes["2-sq"], rig.fs.bytesAt("Home/Roms/GB/.media/square/Tetris.png"))
        val m = assertNotNull(rig.controller.info).match(tetris)
        assertEquals("2" to true, m.sgdbId to m.sgdbPicked)
        val after = listed(rig)
        // The other game's choices left the list (the hand-picked one stays), the refilled art is current, not picked.
        assertTrue(after.options.none { it.gameId == "1" && !it.url.endsWith("1-ss2") }, "${after.options}")
        assertEquals(after.options.first { it.url.endsWith("2-box") }.key, after.currentKeys[ArtSlot.BOX_3D])
        assertEquals(after.options.first { it.url.endsWith("2-sq") }.key, after.currentKeys[ArtSlot.SQUARE])
        assertEquals(setOf(ArtSlot.SCREENSHOT), ArtOptionStore(rig.host).pickedSlots(tetris.gamePath))
    }

    @Test fun picking_a_screenscraper_game_refreshes_info() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.http.on(
            "gameid=3",
            Scrape.json("""{"response":{"jeu":{"id":"3","synopsis":[{"langue":"en","text":"The picked one."}],"medias":[{"type":"ss","region":"us","url":"https://m/3-ss.png"}]}}}"""),
        )
        rig.http.on("https://m/", OK_PNG)
        val info = assertNotNull(rig.controller.info)
        info.markMiss(tetris.gamePath)
        assertTrue(rig.controller.pickGame(tetris.gamePath, GameChoice(SourceId.SS, "3", "Tetris", "1989")))
        assertEquals(1, rig.http.count("gameid=3"))
        assertEquals(0, rig.http.count("romnom=Tetris.gb") - rig.http.count("gameid=3"))   // every lookup by the picked id
        val stored = assertNotNull(info.read(tetris))
        assertEquals("The picked one.", stored.synopsis)
        assertEquals("3" to true, stored.ssId to stored.ssPicked)
        assertFalse(info.isMiss(tetris.gamePath))
    }

    @Test fun the_browsing_info_lookup_asks_by_the_picked_id() = runTest {
        val rig = Rig(this, listOf(tetris))
        rig.http.on("gameid=3", Scrape.json("""{"response":{"jeu":{"id":"3","synopsis":[{"langue":"en","text":"The picked one."}],"medias":[]}}}"""))
        rig.http.on("romnom=Tetris.gb", Scrape.json("""{"response":{"jeu":{"id":"9","synopsis":[{"langue":"en","text":"Another."}],"medias":[]}}}"""))
        assertTrue(assertNotNull(rig.controller.info).updateMatch(tetris) { it.picked(SourceId.SS, "3") })
        val r = assertIs<InfoResult.Found>(rig.controller.lookupInfo(tetris))
        assertEquals("The picked one." to "3", r.info.synopsis to r.ssId)
        assertEquals(1, rig.http.count("jeuInfos"))
    }

    @Test fun delete_removes_the_file_and_sticks() = runTest {
        val rig = Rig(this, listOf(tetris), extras = { ArtExtras(wheel = true) })
        rig.http.on("romnom=Tetris.gb", found("ss" to "https://m/s.png", "box-2D" to "https://m/b.png", "wheel" to "https://m/w.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.controller.fetchGame(tetris.gamePath)
        val wheel = "Home/Roms/GB/.media/wheel/Tetris.png"
        assertNotNull(rig.fs.bytesAt(wheel))
        assertTrue(rig.controller.deleteArt(tetris.gamePath, ArtSlot.WHEEL))
        assertNull(rig.fs.bytesAt(wheel))
        assertNull(rig.host.applied.last().second.wheel)
        assertEquals(setOf(ArtSlot.WHEEL), ArtOptionStore(rig.host).pickedSlots(tetris.gamePath))
        assertNull(listed(rig).currentKeys[ArtSlot.WHEEL])
        rig.controller.fetchGame(tetris.gamePath, replaceExisting = true)
        assertNull(rig.fs.bytesAt(wheel))
        assertNotNull(rig.fs.bytesAt(shotPath))
    }

    @Test fun delete_never_touches_an_extra_folder_file() = runTest {
        val own = "Extra/Genesis/.media/wheel/Sonic.png"
        val tree = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("GB"), "Home/Roms/GB" to listOf("Tetris.gb"),
                "Extra" to listOf("Genesis"), "Extra/Genesis" to listOf("Sonic.md", ".media"), "Extra/Genesis/.media" to listOf("wheel"),
                "Extra/Genesis/.media/wheel" to listOf("Sonic.png"),
            ),
            bytes = mapOf(own to byteArrayOf(7)),
        )
        val sonic = Scrape.extraGame("Sonic.md", "MD").copy(art = ArtRefs(wheel = own))
        val rig = Rig(this, listOf(sonic), fs = tree)
        assertFalse(rig.controller.deleteArt(sonic.gamePath, ArtSlot.WHEEL))
        assertContentEquals(byteArrayOf(7), tree.bytesAt(own))
        assertTrue(ArtOptionStore(rig.host).pickedSlots(sonic.gamePath).isEmpty())   // not marked deleted
    }

    @Test fun a_deleted_android_mix_is_not_built_again_nor_queued() = runTest {
        // As the Android console shows it: Mix on, a screenshot and no mix.
        val app = Scrape.androidGame("com.a", "A", hasShot = true)
            .copy(have = ArtHave(box = true, screenshot = true, needMix = true, mix = true), art = ArtRefs(box2d = "b"))
        val pixels = FakePixels()
        val rig = Rig(this, listOf(app), pixels = pixels, extras = { ArtExtras(mix = true) })
        rig.art.files["com.a"] = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1)
        rig.art.others["com.a" to ArtSlot.BOX_2D] = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 2)
        rig.art.others["com.a" to ArtSlot.MIX] = FakePixels.MIX_WEBP
        assertTrue(rig.controller.deleteArt(app.gamePath, ArtSlot.MIX))
        assertNull(rig.art.others["com.a" to ArtSlot.MIX])
        rig.host.games = listOf(app.copy(have = app.have.copy(mix = false)))
        assertEquals(1, rig.controller.missingCount(rig.host.games))   // the index still says it lacks its mix
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertTrue(rig.controller.state.value.items.isEmpty())   // not queued for it
        rig.http.on("jeuInfos", found("ss" to "https://m/a-ss.png"))
        rig.http.on("https://m/", OK_PNG)
        rig.controller.fetchGame(app.gamePath)
        assertTrue(rig.controller.pickOption(app.gamePath, ArtOption(ArtSlot.SCREENSHOT, "https://m/a-ss2.png", SourceId.SS, assetId = "ss/eu")))
        assertContentEquals(OK_PNG.body, rig.art.files["com.a"])   // the pick went through
        assertNull(rig.art.others["com.a" to ArtSlot.MIX])
        assertTrue(pixels.encoded.isEmpty())
    }

    @Test fun a_game_pick_writes_the_hero_into_its_own_slot_never_over_the_screenshot() = runTest {
        val sg = FakeSource(SourceId.SGDB, slots = setOf(ArtSlot.HERO, ArtSlot.SQUARE)).apply {
            byMatch = true
            offer("Tetris.gb", ArtSlot.HERO, "https://g/2-hero", gameId = "2")
            offer("Tetris.gb", ArtSlot.SQUARE, "https://g/2-sq", gameId = "2")
        }
        val creds = FakeCredentials(devId = "").apply { sgdbKey = "KEY" }
        val real = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 42)
        val rig = Rig(this, listOf(tetris.copy(have = ArtHave(screenshot = true), art = ArtRefs(screenshot = shotPath))), creds, more = listOf(sg))
        rig.fs.putMedia("screenshot", "Tetris.png", real)
        rig.http.on("https://g/", OK_PNG)
        assertTrue(rig.controller.pickGame(tetris.gamePath, GameChoice(SourceId.SGDB, "2", "Tetris", null)))
        assertContentEquals(real, rig.fs.bytesAt(shotPath))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/square/Tetris.png"))
        assertNotNull(rig.fs.bytesAt("Home/Roms/GB/.media/hero/Tetris.webp") ?: rig.fs.bytesAt("Home/Roms/GB/.media/hero/Tetris.png"))
        assertEquals(1, rig.http.count("2-hero"))
    }

    /** ScreenScraper (every kind in its one answer) and SteamGridDB (a request per kind), as the app has them. */
    private fun TestScope.ssSgRig(vararg games: LibraryGameRef): Pair<Rig, FakeHttp> {
        val creds = FakeCredentials().apply { sgdbKey = "KEY" }
        val sgHttp = FakeHttp().apply {
            on("search/autocomplete/", Scrape.json(SgdbFixtures.autocomplete))
            on("grids/game/", Scrape.json(SgdbFixtures.grids))
            on("logos/game/", Scrape.json(SgdbFixtures.logos))
            on("heroes/game/", Scrape.json(SgdbFixtures.heroes))
            on("https://cdn2.", OK_PNG)
        }
        val rig = Rig(this, games.toList(), creds, more = listOf(SteamGridDbSource(sgHttp, { creds.sgdbKey }, { 0L }) {}))
        rig.http.on("romnom=", found("ss" to "https://m/s.png", "box-3D" to "https://m/3d.png", "box-2D" to "https://m/b.png", "wheel" to "https://m/w.png"))
        rig.http.on("https://m/", OK_PNG)
        return rig to sgHttp
    }

    /** SteamGridDB's API requests (image downloads left out). */
    private fun sgApi(http: FakeHttp) = http.calls.filter { it.startsWith(Sgdb.API) }

    private val ssWhole = ScraperMedia.SLOTS.toSet()
    private val sgRide = setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO)

    @Test fun a_bulk_fetch_saves_screenscrapers_whole_list_and_steamgriddbs_asked_kinds_at_no_extra_request() = runTest {
        val (rig, sgHttp) = ssSgRig(tetris)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(
            listOf("search/autocomplete", "512x512", "920x430", "600x900", "heroes"),
            sgApi(sgHttp).map { u -> listOf("search/autocomplete", "512x512", "920x430", "600x900", "heroes", "logos").first { it in u } },
        )
        // The hero is saved in the list as the other kinds are.
        assertTrue(ArtOptionStore(rig.host).get(tetris.gamePath)!!.options.any { it.source == SourceId.SGDB && it.slot == ArtSlot.HERO })
        val saved = assertNotNull(ArtOptionStore(rig.host).get(tetris.gamePath))
        assertEquals(mapOf(SourceId.SS to ssWhole, SourceId.SGDB to sgRide), saved.complete)
        // ScreenScraper's kinds the game was not asked for (the 2D box and wheel are off) are in the list all the same.
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.WHEEL), saved.options.filter { it.source == SourceId.SS }.map { it.slot }.toSet())
        assertTrue(saved.options.none { it.source == SourceId.SGDB && it.slot == ArtSlot.WHEEL })
        // Change art: only SteamGridDB's logos, by its saved game (no search), and ScreenScraper not at all.
        val before = sgApi(sgHttp).size
        val r = rig.controller.artOptions(tetris.gamePath, replaceExisting = false)
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(listOf("logos"), sgApi(sgHttp).drop(before).map { u -> if ("logos/game/" in u) "logos" else u })
        assertTrue(r.options.any { it.source == SourceId.SGDB && it.slot == ArtSlot.WHEEL })
        assertEquals(mapOf(SourceId.SS to ssWhole, SourceId.SGDB to sgRide + ArtSlot.WHEEL), ArtOptionStore(rig.host).get(tetris.gamePath)!!.complete)
    }

    @Test fun a_details_fetch_of_a_game_with_its_art_saves_screenscrapers_list_from_the_info_lookup() = runTest {
        val had = tetris.copy(have = Scrape.HAS_ART)
        val (rig, sgHttp) = ssSgRig(had)
        rig.controller.fetchMissing()
        advanceUntilIdle()
        assertEquals(1, rig.http.count("jeuInfos"))   // the info-only lookup, nothing more
        assertEquals(5, sgApi(sgHttp).size)   // the search and the four kinds it lacked
        val saved = assertNotNull(ArtOptionStore(rig.host).get(had.gamePath))
        assertEquals(mapOf(SourceId.SS to ssWhole, SourceId.SGDB to sgRide), saved.complete)
        assertEquals(setOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT, ArtSlot.WHEEL), saved.options.filter { it.source == SourceId.SS }.map { it.slot }.toSet())
        rig.controller.artOptions(had.gamePath, replaceExisting = false)
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(6, sgApi(sgHttp).size)   // the logos
    }

    @Test fun change_art_on_a_game_never_fetched_asks_every_list() = runTest {
        val (rig, sgHttp) = ssSgRig(tetris)
        rig.controller.artOptions(tetris.gamePath, replaceExisting = false)
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(6, sgApi(sgHttp).size)   // the search, three grid kinds, the heroes and the logos
        assertEquals(mapOf(SourceId.SS to ssWhole, SourceId.SGDB to sgRide + ArtSlot.WHEEL), ArtOptionStore(rig.host).get(tetris.gamePath)!!.complete)
        rig.controller.artOptions(tetris.gamePath, replaceExisting = false)
        assertEquals(1, rig.http.count("jeuInfos"))
        assertEquals(6, sgApi(sgHttp).size)
    }

    @Test fun picking_a_steamgriddb_game_never_asks_screenscraper_again() = runTest {
        val (rig, sgHttp) = ssSgRig(tetris)
        rig.controller.artOptions(tetris.gamePath, replaceExisting = false)
        assertEquals(1, rig.http.count("jeuInfos"))
        val asked = sgApi(sgHttp).size
        assertTrue(rig.controller.pickGame(tetris.gamePath, GameChoice(SourceId.SGDB, "17", "Tetris Effect", null)))
        assertEquals(1, rig.http.count("jeuInfos"))   // its list is whole and unchanged by the pick
        assertTrue(sgApi(sgHttp).size > asked)
        val saved = ArtOptionStore(rig.host).get(tetris.gamePath)!!
        assertTrue(SourceId.SS in saved.complete && SourceId.SGDB in saved.complete)
        assertTrue(saved.options.any { it.source == SourceId.SS })
    }

    @Test fun picking_another_game_asks_that_source_again() = runTest {
        val (rig, sgHttp) = ssSgRig(tetris)
        rig.controller.artOptions(tetris.gamePath, replaceExisting = false)
        val store = ArtOptionStore(rig.host)
        assertTrue(SourceId.SGDB in store.get(tetris.gamePath)!!.complete)
        sgHttp.set("grids/game/", HttpResult(-1, null))   // the new game's lists cannot be read
        sgHttp.set("logos/game/", HttpResult(-1, null))
        rig.controller.pickGame(tetris.gamePath, GameChoice(SourceId.SGDB, "17", "Tetris Effect", null))
        assertFalse(SourceId.SGDB in ArtOptionStore(rig.host).get(tetris.gamePath)!!.complete)
        assertTrue(SourceId.SS in ArtOptionStore(rig.host).get(tetris.gamePath)!!.complete)
    }
}
