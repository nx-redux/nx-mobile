package com.nxredux.mobile.runner

import com.nxredux.mobile.storage.NxPaths
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SaveStatesSlotsTest {
    private val root: File = Files.createTempDirectory("save-slots").toFile()
    private val paths = NxPaths("GBA", "mgba", "Kirby.gba")
    private val states = SaveStates(root, paths)

    @After fun cleanUp() { root.deleteRecursively() }

    @Test fun every_manual_slot_is_listed_in_menu_order() {
        assertEquals((1..SaveStates.SLOT_COUNT).toList(), states.slots().map { it.index })
    }

    @Test fun a_phone_only_slot_lands_past_the_hidden_disk_slots_and_is_remembered() {
        val slot = NxPaths.HANDHELD_SLOT_COUNT + 1
        val bytes = byteArrayOf(1, 2, 3)
        states.writeState(slot, bytes)

        assertTrue(File(root, paths.state(NxPaths.FIRST_EXTRA_SLOT)).isFile)
        assertEquals("${NxPaths.FIRST_EXTRA_SLOT}", File(root, paths.lastSlot).readText())
        assertEquals(slot, states.lastSlot())
        assertTrue(states.slots()[slot - 1].occupied)
        assertArrayEquals(bytes, states.readState(slot))
    }

    @Test fun a_pointer_on_a_hidden_disk_slot_reads_as_the_first() {
        File(root, paths.lastSlot).apply { parentFile!!.mkdirs(); writeText("8") }
        assertEquals(1, states.lastSlot())
    }
}
