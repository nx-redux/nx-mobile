package com.nxredux.mobile.ui

import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.LibraryIndexCodec
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.runner.Companion
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.GameSession
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope

/** Launching a game: the emulator it runs under, the files that go with it, the recent it writes, and launches that fail. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateGameLaunchTest : AppStateRig() {
    /** A GBA header's first bytes with game code [code] (FP7E: Classic NES Series Pac-Man). */
    private fun gbaHead(code: String): ByteArray = ByteArray(0xC0).also { h ->
        code.encodeToByteArray().copyInto(h, 0xAC)
        h[0xB2] = 0x96.toByte()
    }

    private fun gbaSource(systemsTxt: String? = null) = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Game Boy Advance (GBA)"),
            "Home/Roms/Game Boy Advance (GBA)" to listOfNotNull("Pac-Man.gba", "Emerald.gba", "Zelda.zip", systemsTxt?.let { "systems.txt" }),
        ),
        texts = systemsTxt?.let { mapOf("Home/Roms/Game Boy Advance (GBA)/systems.txt" to it) }.orEmpty(),
        bytes = mapOf(
            "Home/Roms/Game Boy Advance (GBA)/Pac-Man.gba" to gbaHead("FP7E"),
            "Home/Roms/Game Boy Advance (GBA)/Emerald.gba" to gbaHead("BPEE"),
        ),
    )

    private fun TestScope.gbaState(src: FakeRomsSource, runner: RecordingRunner, defaultTag: String? = null) = AppState(
        AppDeps(
            MemorySettings(ContentRef("Home")).apply { defaultTag?.let { defaultTags = mapOf("gba" to it) } }, src, runner, RecordingPicker(),
            compute = UnconfinedTestDispatcher(testScheduler),
            // Zelda.zip holds a Classic NES Series ROM.
            archiveHead = { ref, _, _, _ -> if (ref.value.endsWith("/Zelda.zip")) gbaHead("FZLE") else null },
        ),
        CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
    )

    private fun playGba(state: AppState, name: String) {
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.displayName == "Game Boy Advance" })
        state.play(assertIs<Screen.Games>(state.screen.value).games.first { it.fileName == name })
        state.back()
    }

    @Test fun a_classic_nes_series_cart_on_the_default_gpsp_runs_mgba_as_its_emulator_pick() = runTest {
        val src = gbaSource()
        val runner = RecordingRunner()
        val state = gbaState(src, runner)
        state.load()
        playGba(state, "Pac-Man.gba")
        assertEquals("MGBA", runner.launched.last().systemTag)
        assertEquals("mgba", runner.launched.last().core.id)
        // Recorded as the Emulator menu records a pick: states, Game Settings and resume follow MGBA from now on.
        assertEquals("Pac-Man.gba\tMGBA\n", src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
        assertTrue(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "MGBA" }.games.any { it.fileName == "Pac-Man.gba" })
        playGba(state, "Pac-Man.gba")
        assertEquals("MGBA", runner.launched.last().systemTag)
        playGba(state, "Zelda.zip")   // an archive's ROM header
        assertEquals("MGBA", runner.launched.last().systemTag)
        playGba(state, "Emerald.gba")   // any other game keeps the default
        assertEquals("GBA", runner.launched.last().systemTag)
        assertEquals("gpsp", runner.launched.last().core.id)
    }

    @Test fun a_per_game_gba_pick_keeps_a_classic_nes_series_cart_on_gpsp() = runTest {
        val src = gbaSource(systemsTxt = "Pac-Man.gba\tGBA\n")
        val runner = RecordingRunner()
        val state = gbaState(src, runner)
        state.load()
        playGba(state, "Pac-Man.gba")
        assertEquals("GBA", runner.launched.last().systemTag)
        assertEquals("gpsp", runner.launched.last().core.id)
        assertEquals("Pac-Man.gba\tGBA\n", src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
    }

    @Test fun a_default_of_mgba_runs_a_classic_nes_series_cart_as_listed() = runTest {
        val src = gbaSource()
        val runner = RecordingRunner()
        val state = gbaState(src, runner, defaultTag = "MGBA")
        state.load()
        playGba(state, "Pac-Man.gba")
        assertEquals("MGBA", runner.launched.last().systemTag)
        assertNull(src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))   // nothing to record
    }

    @Test fun a_twice_launches_once() = runTest {
        val runner = RecordingRunner()
        val data = SlowUserData()
        val state = slowState(data, runner, CoroutineScope(StandardTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.onConsoles()
        state.select(assertIs<Screen.Systems>(state.screen.value).systems.indexOfFirst { it.tag == "GB" })
        state.onButton(NxButton.A); advanceUntilIdle()      // Game Boy
        state.onButton(NxButton.A)
        state.onButton(NxButton.A)                          // launch still in flight: ignored
        advanceUntilIdle()
        assertEquals(1, runner.launched.size)
        assertEquals(listOf(Recent("/Roms/Game Boy (GB)/Tetris.gb", "Tetris")), data.recents)
        state.onButton(NxButton.A); advanceUntilIdle()      // after it completes, launching works again
        assertEquals(2, runner.launched.size)
    }

    private val psDir = "Home/Roms/Sony PlayStation (PS)"
    private fun psHome(files: List<String>, texts: Map<String, String>) = FakeRomsSource(
        dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Sony PlayStation (PS)"), psDir to files),
        texts = texts,
    )

    @Test fun a_cue_launches_with_its_tracks_as_companions() = runTest {
        val cue = "FILE \"Crash (Track 1).bin\" BINARY\n  TRACK 01 MODE2/2352\nFILE \"crash (track 2).bin\" BINARY\n  TRACK 02 AUDIO\n"
        val src = psHome(listOf("Crash.cue", "Crash (Track 1).bin", "Crash (Track 2).bin"), mapOf("$psDir/Crash.cue" to cue))
        val runner = RecordingRunner()
        val st = state(MemorySettings(ContentRef("Home")), src, runner = runner)
        st.load()
        val ps = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "PS" }
        assertEquals(listOf("Crash.cue"), ps.games.map { it.fileName })   // the tracks are not listed
        st.openSystem(ps)
        st.play(ps.games.single())
        val session = runner.launched.single()
        assertEquals("pcsx_rearmed", session.core.id)
        assertEquals(
            listOf(
                Companion("Crash (Track 1).bin", ContentRef("$psDir/Crash (Track 1).bin")),
                Companion("crash (track 2).bin", ContentRef("$psDir/Crash (Track 2).bin")),   // the cue's spelling, the file's ref
            ),
            session.companions,
        )
    }

    @Test fun a_disc_launches_with_the_sbi_beside_it() = runTest {
        val files = listOf("Dino Crisis (Spain).cue", "Dino Crisis (Spain).bin", "Dino Crisis (Spain).sbi", "Medievil (Europe).chd", "Medievil (Europe).sbi", "Crash.chd")
        val src = psHome(files, mapOf("$psDir/Dino Crisis (Spain).cue" to "FILE \"Dino Crisis (Spain).bin\" BINARY\n"))
        val runner = RecordingRunner()
        val st = state(MemorySettings(ContentRef("Home")), src, runner = runner)
        st.load()
        val ps = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "PS" }
        assertEquals(listOf("Crash.chd", "Dino Crisis (Spain).cue", "Medievil (Europe).chd"), ps.games.map { it.fileName })
        st.openSystem(ps)
        for (game in ps.games) st.play(game)
        assertEquals(
            listOf(
                emptyList(),
                listOf(
                    Companion("Dino Crisis (Spain).bin", ContentRef("$psDir/Dino Crisis (Spain).bin")),
                    Companion("Dino Crisis (Spain).sbi", ContentRef("$psDir/Dino Crisis (Spain).sbi")),
                ),
                listOf(Companion("Medievil (Europe).sbi", ContentRef("$psDir/Medievil (Europe).sbi"))),
            ),
            runner.launched.map { it.companions },
        )
    }

    @Test fun a_cue_whose_bin_is_missing_fails_the_launch_and_writes_no_recent() = runTest {
        val src = psHome(listOf("Crash.cue"), mapOf("$psDir/Crash.cue" to "FILE \"Crash.bin\" BINARY\n"))
        val runner = RecordingRunner()
        val data = FakeUserData()
        val st = state(MemorySettings(ContentRef("Home")), src, runner = runner, data = data)
        st.load()
        val ps = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "PS" }
        st.openSystem(ps)
        st.play(ps.games.single())
        assertEquals("Missing Crash.bin next to Crash.cue", st.error.value)
        assertTrue(runner.launched.isEmpty())
        assertTrue(data.recents.isEmpty())
    }

    @Test fun only_fbneo_launches_look_up_arcade_companions() = runTest {
        // A flycast (Dreamcast/NAOMI) zip is loaded as is too, but fbneo's set table must not attach fbneo parents or BIOS to it.
        val table = com.nxredux.mobile.library.ArcadeSets.parse("mslug6\tMetal Slug 6\t\tneogeo\t\nneogeo\tNeo Geo\t\t\t1\n")
        var reads = 0
        val src = FakeRomsSource(dirs = mapOf(
            "Home" to listOf("Roms"), "Home/Roms" to listOf("Dreamcast (DC)", "Arcade (FBN)"),
            "Home/Roms/Dreamcast (DC)" to listOf("mslug6.zip", "neogeo.zip"),
            "Home/Roms/Arcade (FBN)" to listOf("mslug6.zip"),
        ))
        val runner = RecordingRunner()
        val st = AppState(
            AppDeps(MemorySettings(ContentRef("Home")), src, runner, RecordingPicker(), arcadeSets = { reads++; table }, compute = UnconfinedTestDispatcher(testScheduler)),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        st.load()
        advanceUntilIdle()   // the scan reads the set table on deps.compute, the test scheduler
        val dc = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "DC" }
        val readsAfterScan = reads
        st.openSystem(dc)
        st.play(dc.games.single { it.fileName == "mslug6.zip" })
        advanceUntilIdle()
        val session = runner.launched.single()
        assertEquals("flycast", session.core.id)
        assertEquals(emptyList(), session.companions)
        assertEquals(emptyList(), session.systemSets)
        assertEquals(readsAfterScan, reads)   // the set table is not even read
        st.back()
        val fbn = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "FBN" }
        st.openSystem(fbn)
        st.play(fbn.games.single())
        advanceUntilIdle()
        assertEquals(listOf("neogeo"), runner.launched.last().systemSets)   // fbneo still looks its BIOS up
    }

    @Test fun a_naomi_clone_launches_with_its_parent_set_beside_it() = runTest {
        val naomi = com.nxredux.mobile.library.NaomiSets.parse(
            "mushik2e\t\tMushiking II\tnaomi\nmushik2k\tmushik2e\tMushiking II (Korea)\tnaomi\nmslug6\t\tMetal Slug 6\tawbios\n",
        )
        val dcDir = "Home/Roms/Dreamcast (DC)"
        suspend fun launch(files: List<String>, game: String): GameSession {
            val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Dreamcast (DC)"), dcDir to files))
            val runner = RecordingRunner()
            val st = AppState(
                AppDeps(MemorySettings(ContentRef("Home")), src, runner, RecordingPicker(), naomiSets = { naomi }, compute = UnconfinedTestDispatcher(testScheduler)),
                CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
            )
            st.load()
            advanceUntilIdle()
            val dc = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "DC" }
            st.openSystem(dc)
            st.play(dc.games.single { it.fileName == game })
            advanceUntilIdle()
            return runner.launched.single()
        }
        // flycast opens /rom/<parent>.zip: the parent goes along, named in lowercase.
        assertEquals(
            listOf(Companion("mushik2e.zip", ContentRef("$dcDir/MUSHIK2E.ZIP"))),
            launch(listOf("mushik2k.zip", "MUSHIK2E.ZIP"), "mushik2k.zip").companions,
        )
        assertEquals(listOf("mushik2e.7z"), launch(listOf("mushik2k.zip", "mushik2e.7z"), "mushik2k.zip").companions.map { it.fileName })
        // A parent not beside it: launched anyway (a non-merged clone carries its parent's ROMs).
        assertEquals(emptyList(), launch(listOf("mushik2k.zip"), "mushik2k.zip").companions)
        // A parent set and a zipped disc take nothing.
        assertEquals(emptyList(), launch(listOf("mslug6.zip", "mushik2e.zip"), "mslug6.zip").companions)
        assertEquals(emptyList(), launch(listOf("Crazy Taxi.zip", "mushik2e.zip"), "Crazy Taxi.zip").companions)
    }

    @Test fun a_single_file_game_launches_without_companions() = runTest {
        val runner = RecordingRunner()
        val st = state(MemorySettings(ContentRef("Home")), runner = runner)
        st.load()
        val gb = assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "GB" }
        st.openSystem(gb)
        st.play(gb.games.single())
        assertEquals(emptyList(), runner.launched.single().companions)
    }

    @Test fun a_missing_file_shows_the_rescan_hint_and_neither_writes_recents_nor_launches() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings, gbHome("Gone.gb", "Tetris.gb"))))
        val data = FakeUserData()
        val runner = RecordingRunner()
        val st = state(settings, gbHome("Tetris.gb"), runner = runner, data = data, store = store)   // Gone.gb was deleted after the scan
        st.load()
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.single { it.tag == "GB" })
        val games = assertIs<Screen.Games>(st.screen.value).games
        assertEquals(listOf("Gone.gb", "Tetris.gb"), games.map { it.fileName })                 // still listed until a rescan
        st.play(games[0])
        assertEquals(goneError, st.error.value)
        assertTrue(runner.launched.isEmpty())
        assertTrue(data.recents.isEmpty())
        st.dismissError()
        st.play(games[1])
        assertEquals(listOf("Tetris.gb"), runner.launched.map { it.fileName })
    }

    @Test fun a_revoked_extra_keeps_its_games_until_a_rescan_and_fails_at_launch() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(loose) }
        val store = MemoryLibraryIndexStore(LibraryIndexCodec.encode(scannedIndex(settings)))
        val revoked = object : RomsSource by source {
            override suspend fun listChildren(dir: ContentRef): List<Entry> =
                if (dir.value.startsWith("sd/Loose")) throw IllegalArgumentException("revoked") else source.listChildren(dir)
            override suspend fun child(dir: ContentRef, name: String): Entry? =
                if (dir.value.startsWith("sd/Loose")) throw IllegalArgumentException("revoked") else source.child(dir, name)
        }
        val data = FakeUserData()
        val runner = RecordingRunner()
        val picker = RecordingPicker()
        val st = state(settings, revoked, picker, runner, data, store)
        st.load()
        val gba = assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" }
        assertEquals(2, gba.gameCount)                                                           // extras are not probed at start
        st.openSystem(gba)
        st.play(gba.games.first { it.fileName == "Kirby.gba" })
        assertEquals("Could not find Kirby.gba. If it was moved or deleted, use Rescan in Settings → Library.", st.error.value)
        assertTrue(runner.launched.isEmpty())
        assertTrue(data.recents.isEmpty())
        st.dismissError()
        st.rescan()
        assertEquals("Lost access to Loose; add it again in Apps → NX Settings → Library", st.notice.value)
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
        assertEquals(listOf(ContentRef("sd/Loose")), picker.forgotten)
        assertEquals(1, assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" }.gameCount)
    }

    @Test fun a_launch_the_runner_refuses_writes_no_recent() = runTest {
        val runner = RecordingRunner(starts = false)
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A); state.onButton(NxButton.A)           // GB -> Tetris, refused by the runner
        assertEquals("Tetris.gb", runner.launched.single().fileName)
        assertTrue(data.recents.isEmpty())
        assertTrue(state.back())
        state.onButton(NxButton.L1); state.onButton(NxButton.L1)          // Home, past Games
        assertEquals(listOf<MainRow>(MainRow.AllGames), state.screen.value.homeRows.filterNot { it is MainRow.Shelf })   // no Continue
    }

    @Test fun a_launch_hands_the_recent_to_the_runner() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData()
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A); state.onButton(NxButton.A)           // GB -> Tetris
        assertEquals(listOf(Recent(tetris, "Tetris")), runner.started)   // the menu records it once the game screen reports the start
    }

    @Test fun a_launch_records_the_shown_name_as_the_recent_alias_replacing_a_stale_one() = runTest {
        val runner = RecordingRunner()
        val data = FakeUserData(recents = listOf(Recent(tetris, "Tetris (World)")))   // written when the list showed another name
        val state = state(MemorySettings(ContentRef("Home")), data = data, runner = runner)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A); state.onButton(NxButton.A)           // GB -> Tetris
        assertEquals("Tetris.gb", runner.launched.single().fileName)
        assertEquals(listOf(Recent(tetris, "Tetris")), data.recents)   // as the Brick: Recents_setAlias(entry name) on every open
    }
}
