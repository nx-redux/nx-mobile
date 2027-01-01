package com.nxredux.mobile.runner

import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.storage.NxPaths
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.Recents
import com.nxredux.mobile.storage.RecentsRecorder
import com.nxredux.mobile.storage.Shortcut
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test

class AndroidUserDataStoreTest {
    private val root: File = Files.createTempDirectory("userdata").toFile()
    private val store = AndroidUserDataStore { root }
    private fun file(rel: String) = File(root, rel).apply { parentFile!!.mkdirs() }

    @After fun cleanup() {
        root.walkBottomUp().forEach { it.setReadable(true) }
        root.deleteRecursively()
    }

    /** [text] at [rel], there but unreadable; the test is skipped where the file still reads (running as root). */
    private fun unreadable(rel: String, text: String): File = file(rel).apply {
        writeText(text)
        setReadable(false)
        assumeFalse("an unreadable file still reads here", canRead())
    }

    @Test fun lists_write_and_read_back() = runBlocking {
        assertEquals(emptyList<Shortcut>(), store.readPins())
        assertTrue(store.writePins(listOf(Shortcut("/Roms/GBA/A.gba"))))
        assertEquals(listOf(Shortcut("/Roms/GBA/A.gba")), store.readPins())
        assertTrue(store.writeHidden(listOf("/Roms/GBA/B.gba")))
        assertEquals(listOf("/Roms/GBA/B.gba"), store.readHidden())
    }

    @Test fun the_resume_point_is_read_from_the_state_folder_of_the_tags_own_emulator() = runBlocking {
        file(".userdata/shared/GBA-mgba/Pac-Man.gba.txt").writeText("9")
        file(".userdata/shared/GBA-mgba/Pac-Man.gba.9.bmp").writeText("picture")
        val onMgba = store.resumeInfo("MGBA", "Pac-Man.gba")
        assertEquals(9, onMgba.slot)
        assertTrue(onMgba.previewPath!!.contains("/.userdata/shared/GBA-mgba/Pac-Man.gba.9.bmp"))
        assertTrue(store.hiddenStateShot("MGBA", "Pac-Man.gba")!!.contains("/GBA-mgba/Pac-Man.gba.9.bmp"))
        // gpSP's folder holds nothing of the game: mGBA's resume point is not gpSP's
        assertFalse(store.resumeInfo("GBA", "Pac-Man.gba").canResume)
        assertEquals(null, store.hiddenStateShot("GBA", "Pac-Man.gba"))
    }

    @Test fun a_resume_frames_place_is_read_from_beside_it() = runBlocking {
        file(".userdata/shared/GBA-mgba/Pac-Man.gba.txt").writeText("9")
        val place = file(".userdata/shared/GBA-mgba/Pac-Man.gba.9.bmp.place").apply { writeText("1920 1080 240.0 0.0 1440.0 1080.0") }
        assertEquals(null, store.resumeInfo("MGBA", "Pac-Man.gba").place)   // no frame, so nothing has a place
        file(".userdata/shared/GBA-mgba/Pac-Man.gba.9.bmp").apply { writeText("picture"); setLastModified(1_700_000_000_000) }
        assertEquals(PicturePlace(1920, 1080, 240f, 0f, 1440f, 1080f), store.resumeInfo("MGBA", "Pac-Man.gba").place)
        for (damaged in listOf("", "1920 1080 240.0", "x".repeat(5000))) {
            place.writeText(damaged)
            assertEquals(null, store.resumeInfo("MGBA", "Pac-Man.gba").place)
        }
        place.delete()
        assertEquals(null, store.resumeInfo("MGBA", "Pac-Man.gba").place)
        assertEquals(9, store.resumeInfo("MGBA", "Pac-Man.gba").slot)
    }

    // Device Sync brings the frame alone, with its own time: the place beside it is the last frame's.
    @Test fun a_place_older_than_its_frame_is_another_frames() = runBlocking {
        file(".userdata/shared/GBA-mgba/Pac-Man.gba.txt").writeText("9")
        val frame = file(".userdata/shared/GBA-mgba/Pac-Man.gba.9.bmp").apply { writeText("picture") }
        val place = file(".userdata/shared/GBA-mgba/Pac-Man.gba.9.bmp.place").apply { writeText("1920 1080 240.0 0.0 1440.0 1080.0") }
        val t = 1_700_000_000_000
        place.setLastModified(t)
        for ((frameTime, kept) in listOf(t - 1_000 to true, t to true, t + 1_000 to false)) {
            frame.setLastModified(frameTime)
            assertEquals(kept, store.resumeInfo("MGBA", "Pac-Man.gba").place != null)
        }
    }

    @Test fun a_list_that_could_not_be_read_is_not_replaced() = runBlocking {
        val pins = unreadable(NxPaths.SHORTCUTS, "/Roms/GBA/A.gba\n/Roms/GBA/B.gba\n")
        val hidden = unreadable(NxPaths.HIDDEN, "/Roms/GBA/C.gba\n")

        assertEquals(emptyList<Shortcut>(), store.readPins())
        assertFalse(store.writePins(listOf(Shortcut("/Roms/GBA/New.gba"))))
        assertEquals(emptyList<String>(), store.readHidden())
        assertFalse(store.writeHidden(listOf("/Roms/GBA/New.gba")))

        val marks = unreadable(NxPaths.MARKS, "/Roms/GBA/D.gba\tfavourite\n")
        assertEquals(emptyMap<String, GameMarks>(), store.readMarks())
        assertFalse(store.writeMarks(mapOf("/Roms/GBA/New.gba" to GameMarks(finished = true))))

        pins.setReadable(true); hidden.setReadable(true); marks.setReadable(true)
        assertEquals(mapOf("/Roms/GBA/D.gba" to GameMarks(favourite = true)), store.readMarks())
        assertEquals("/Roms/GBA/A.gba\n/Roms/GBA/B.gba\n", pins.readText())
        assertEquals("/Roms/GBA/C.gba\n", hidden.readText())
        // Once it reads again, the write goes through.
        assertEquals(2, store.readPins().size)
        assertTrue(store.writePins(listOf(Shortcut("/Roms/GBA/New.gba"))))
        assertEquals(listOf(Shortcut("/Roms/GBA/New.gba")), store.readPins())
    }

    @Test fun a_started_game_does_not_replace_recents_that_could_not_be_read() = runBlocking {
        val text = Recents.render(listOf(Recent("/Roms/GBA/A.gba"), Recent("/Roms/GBA/B.gba")))
        val recents = unreadable(NxPaths.RECENTS, text)
        val recorder = RecentsRecorder(store, CoroutineScope(Dispatchers.Unconfined))
        recorder.record(Recent("/Roms/GBA/New.gba"))
        recorder.lock.lock(); recorder.lock.unlock()   // the record's read and write are done

        recents.setReadable(true)
        assertEquals(text, recents.readText())
        recorder.record(Recent("/Roms/GBA/New.gba"))
        recorder.lock.lock(); recorder.lock.unlock()
        assertEquals(listOf("/Roms/GBA/New.gba", "/Roms/GBA/A.gba", "/Roms/GBA/B.gba"), store.readRecents().map { it.path })
    }
}
