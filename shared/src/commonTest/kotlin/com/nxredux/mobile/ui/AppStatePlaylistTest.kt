package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.GameDataRenamer
import com.nxredux.mobile.library.LibraryIndexCodec
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.UserDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** A loose disc set gets its playlist on a scan, and the first disc's data follows it there. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStatePlaylistTest {
    private class Settings : FakeAppSettings(ContentRef("Home")) {
        override var onboardingDone: Boolean? = true
    }
    private class Data : UserDataStore {
        var recents = listOf(Recent(FF7_DISC1), Recent("/Roms/Sony PlayStation (PS)/Crash.chd"))
        var pins = listOf(Shortcut(FF7_DISC1, "FF7"))
        var hidden = emptyList<String>()
        var badges = mapOf(FF7_DISC1 to "Hack")
        override suspend fun readRecents() = recents
        override suspend fun writeRecents(list: List<Recent>) { recents = list }
        override suspend fun readPins() = pins
        override suspend fun writePins(list: List<Shortcut>): Boolean { pins = list; return true }
        override suspend fun readHidden() = hidden
        override suspend fun writeHidden(list: List<String>): Boolean { hidden = list; return true }
        var marks = mapOf(FF7_DISC1 to GameMarks(favourite = true))
        override suspend fun readMarks() = marks
        override suspend fun writeMarks(marks: Map<String, GameMarks>): Boolean { this.marks = marks; return true }
        override suspend fun readBadges() = badges
        override suspend fun writeBadges(choices: Map<String, String>): Boolean { badges = choices; return true }
        override suspend fun resumeInfo(tag: String, fileName: String) = ResumeInfo.NONE
    }
    private class Renamer(var idle: Boolean = true, var fails: Int = 0) : GameDataRenamer {
        val calls = ArrayList<Triple<String, String, String>>()
        override fun idle() = idle
        override suspend fun rename(tag: String, from: String, to: String) {
            calls += Triple(tag, from, to)
            if (fails > 0) { fails--; throw IllegalStateException("a file kept its name") }
        }
    }

    private val ps = "Home/Roms/Sony PlayStation (PS)"
    private fun source() = FakeRomsSource(
        dirs = mapOf(
            "Home" to listOf("Roms"),
            "Home/Roms" to listOf("Sony PlayStation (PS)"),
            ps to listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd", "Crash.chd", "systems.txt", "map.txt", ".media"),
            "$ps/.media" to listOf("boxart"),
            "$ps/.media/boxart" to listOf("FF7 (Disc 1).png", "Crash.png"),
        ),
        texts = mapOf("$ps/systems.txt" to "FF7 (Disc 1).chd\tPSX\n", "$ps/map.txt" to "FF7 (Disc 1).chd\tFinal Fantasy VII\n"),
    )

    @Test fun the_first_discs_data_lines_choice_name_and_art_follow_the_playlist() = runTest {
        val src = source()
        val data = Data()
        val renamer = Renamer()
        val store = MemoryLibraryIndexStore()
        val deps = AppDeps(Settings(), src, NoopRunner, NoopFolderPicker, data, indexStore = store, gameDataRenamer = renamer, compute = UnconfinedTestDispatcher(testScheduler))
        val state = AppState(deps, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.rescan(); advanceUntilIdle()

        assertEquals("FF7 (Disc 1).chd\nFF7 (Disc 2).chd\n", src.readText(ContentRef("$ps/FF7.m3u")))
        assertEquals(listOf(Triple("PS", "FF7 (Disc 1).chd", "FF7.m3u")), renamer.calls)   // the renamer covers every PS tag
        val ff7 = "/Roms/Sony PlayStation (PS)/FF7.m3u"
        assertEquals(listOf(ff7, "/Roms/Sony PlayStation (PS)/Crash.chd"), data.recents.map { it.path })
        assertEquals(listOf(Shortcut(ff7, "FF7")), data.pins)
        assertEquals(mapOf(ff7 to "Hack"), data.badges)
        assertEquals(mapOf(ff7 to GameMarks(favourite = true)), data.marks)
        assertEquals(true, src.readText(ContentRef("$ps/systems.txt"))!!.contains("FF7.m3u\tPSX"))
        assertEquals(true, src.readText(ContentRef("$ps/map.txt"))!!.contains("FF7.m3u\tFinal Fantasy VII"))
        assertEquals(listOf("Crash.png", "FF7.png"), src.listChildren(ContentRef("$ps/.media/boxart")).map { it.name }.sorted())
        val index = LibraryIndexCodec.decode(store.text!!)!!
        val system = index.systems.single { s -> s.games.any { it.file == "FF7.m3u" } }
        assertEquals("PSX", system.tag)   // the first disc's emulator choice
        assertEquals("Final Fantasy VII", system.games.single { it.file == "FF7.m3u" }.name)
    }

    @Test fun nothing_is_written_or_moved_while_a_game_runs() = runTest {
        val src = source()
        val data = Data()
        val renamer = Renamer(idle = false)
        val deps = AppDeps(Settings(), src, NoopRunner, NoopFolderPicker, data, gameDataRenamer = renamer, compute = UnconfinedTestDispatcher(testScheduler))
        val state = AppState(deps, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.rescan(); advanceUntilIdle()

        assertEquals(null, src.readText(ContentRef("$ps/FF7.m3u")))
        assertEquals(emptyList(), renamer.calls)
        assertEquals(FF7_DISC1, data.recents.first().path)
    }

    @Test fun a_move_cut_short_is_done_again_before_the_next_scan() = runTest {
        val src = source()
        val data = Data()
        val renamer = Renamer(fails = 1)
        val files = MemoryPrivateFiles()
        val deps = AppDeps(Settings(), src, NoopRunner, NoopFolderPicker, data, privateFiles = files, gameDataRenamer = renamer, compute = UnconfinedTestDispatcher(testScheduler))
        val state = AppState(deps, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.rescan(); advanceUntilIdle()
        state.rescan(); advanceUntilIdle()
        // One playlist written, its move failed once: only the pending list brought it back.
        assertEquals(listOf(Triple("PS", "FF7 (Disc 1).chd", "FF7.m3u"), Triple("PS", "FF7 (Disc 1).chd", "FF7.m3u")), renamer.calls)
        assertEquals("", files.files["playlist-moves.txt"])
        assertEquals("/Roms/Sony PlayStation (PS)/FF7.m3u", data.recents.first().path)
    }

    // The choice and the alias are copied once: a move done again leaves what the player has set on the playlist since.
    @Test fun a_move_done_again_keeps_the_playlists_own_emulator_choice_and_name() = runTest {
        val src = source()
        val renamer = Renamer(fails = 2)
        val deps = AppDeps(Settings(), src, NoopRunner, NoopFolderPicker, Data(), privateFiles = MemoryPrivateFiles(), gameDataRenamer = renamer, compute = UnconfinedTestDispatcher(testScheduler))
        val state = AppState(deps, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.rescan(); advanceUntilIdle()
        assertEquals(true, src.readText(ContentRef("$ps/systems.txt"))!!.contains("FF7.m3u\tPSX"))
        src.writeText(ContentRef(ps), "systems.txt", "FF7 (Disc 1).chd\tPSX\nFF7.m3u\tDUCK\n")
        src.writeText(ContentRef(ps), "map.txt", "FF7 (Disc 1).chd\tFinal Fantasy VII\nFF7.m3u\tMy FF7\n")
        val before = renamer.calls.size
        state.rescan(); advanceUntilIdle()
        assertEquals(before + 1, renamer.calls.size)   // the pending move ran again
        assertEquals(true, src.readText(ContentRef("$ps/systems.txt"))!!.contains("FF7.m3u\tDUCK"))
        assertEquals(true, src.readText(ContentRef("$ps/map.txt"))!!.contains("FF7.m3u\tMy FF7"))
    }

    @Test fun an_extra_folders_playlist_leaves_the_home_copys_art_in_the_shared_folder() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Sony PlayStation (PS)"),
                ps to listOf("FF7 (Disc 1).chd", ".media"),
                "$ps/.media" to listOf("boxart"),
                "$ps/.media/boxart" to listOf("FF7 (Disc 1).png"),
                "sd/Ext" to listOf("PS"),
                "sd/Ext/PS" to listOf("FF7 (Disc 1).chd", "FF7 (Disc 2).chd"),
            ),
        )
        val settings = Settings().apply { extraFolders = listOf(com.nxredux.mobile.settings.ExtraFolder("x1", ContentRef("sd/Ext"))) }
        val deps = AppDeps(settings, src, NoopRunner, NoopFolderPicker, Data(), gameDataRenamer = Renamer(), compute = UnconfinedTestDispatcher(testScheduler))
        val state = AppState(deps, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load(); advanceUntilIdle()
        state.rescan(); advanceUntilIdle()

        assertEquals("FF7 (Disc 1).chd\nFF7 (Disc 2).chd\n", src.readText(ContentRef("sd/Ext/PS/FF7.m3u")))
        // The home's own disc 1 still names that art.
        assertEquals(listOf("FF7 (Disc 1).png"), src.listChildren(ContentRef("$ps/.media/boxart")).map { it.name })
    }

    private companion object {
        const val FF7_DISC1 = "/Roms/Sony PlayStation (PS)/FF7 (Disc 1).chd"
    }
}
