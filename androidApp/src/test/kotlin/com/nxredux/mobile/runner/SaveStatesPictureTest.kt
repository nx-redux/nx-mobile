package com.nxredux.mobile.runner

import com.nxredux.mobile.storage.NxPaths
import com.nxredux.mobile.writeFile
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** A slot's picture and the place written beside it. */
class SaveStatesPictureTest {
    private val root: File = Files.createTempDirectory("slot-picture").toFile()
    private val paths = NxPaths("GBA", "mgba", "Kirby.gba")
    private val states = SaveStates(root, paths)
    private val picture = File(root, paths.thumb(NxPaths.AUTO_SLOT))
    private val place = File(root, paths.thumbPlace(NxPaths.AUTO_SLOT))

    @After fun cleanUp() { root.deleteRecursively() }

    @Test fun the_place_is_one_line_beside_the_picture() {
        states.writePicture(NxPaths.AUTO_SLOT, byteArrayOf(1), PicturePlace(1920, 1080, 240f, 0f, 1440f, 1080f))
        assertEquals(1, picture.length())
        assertEquals(picture.path + ".place", place.path)
        assertEquals("1920 1080 240.0 0.0 1440.0 1080.0", place.readText())
    }

    @Test fun a_picture_with_no_place_takes_the_last_ones_away() {
        writeFile(root, paths.thumbPlace(NxPaths.AUTO_SLOT), "1920 1080 240.0 0.0 1440.0 1080.0")
        states.writePicture(NxPaths.AUTO_SLOT, byteArrayOf(1), null)
        assertTrue(picture.exists())
        assertFalse(place.exists())
    }

    @Test fun dropping_the_resume_points_picture_keeps_its_state() {
        states.writeAuto(byteArrayOf(1))
        states.writePicture(NxPaths.AUTO_SLOT, byteArrayOf(1), PicturePlace(100, 50, 0f, 0f, 100f, 50f))
        states.dropAutoThumb()
        assertFalse(picture.exists() || place.exists())
        assertTrue(File(root, paths.state(NxPaths.AUTO_SLOT)).exists())
    }

    @Test fun dropping_the_resume_point_or_a_slots_picture_drops_the_place_too() {
        states.writePicture(NxPaths.AUTO_SLOT, byteArrayOf(1), PicturePlace(100, 50, 0f, 0f, 100f, 50f))
        states.dropAuto()
        assertFalse(picture.exists() || place.exists())
        states.writePicture(2, byteArrayOf(1), PicturePlace(100, 50, 0f, 0f, 100f, 50f))
        states.dropThumb(3)   // numbered from 1
        assertFalse(File(root, paths.thumb(2)).exists() || File(root, paths.thumbPlace(2)).exists())
    }
}
