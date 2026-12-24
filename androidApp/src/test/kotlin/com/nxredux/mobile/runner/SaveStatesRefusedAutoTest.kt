package com.nxredux.mobile.runner

import com.nxredux.mobile.storage.NxPaths
import com.nxredux.mobile.storage.SaveCopyRules
import com.nxredux.mobile.writeFile
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SaveStatesRefusedAutoTest {
    private val root: File = Files.createTempDirectory("refused-auto").toFile()
    private val paths = NxPaths("PSP", "ppsspp", "Ace.iso")
    private val states = SaveStates(root, paths)
    private val auto = File(root, paths.state(NxPaths.AUTO_SLOT))

    @After fun cleanUp() { root.deleteRecursively() }

    private fun put(text: String) = writeFile(root, paths.state(NxPaths.AUTO_SLOT), text)
    private fun backups() = auto.parentFile!!.listFiles()!!.filter { SaveCopyRules.isBackupOf(it.name, auto.name) }.map { it.readText() }

    @Test fun a_refused_state_is_kept_when_the_next_one_is_written() {
        put("good")
        states.autoRefused = true

        states.writeAuto("fresh".encodeToByteArray())

        assertEquals(listOf("good"), backups())
        assertArrayEquals("fresh".encodeToByteArray(), states.readSlotState(NxPaths.AUTO_SLOT))
    }

    @Test fun only_the_refused_state_is_kept_not_the_ones_this_session_writes() {
        put("good")
        states.autoRefused = true

        states.writeAuto("first".encodeToByteArray())
        states.writeAuto("second".encodeToByteArray())

        assertEquals(listOf("good"), backups())
        assertArrayEquals("second".encodeToByteArray(), states.readSlotState(NxPaths.AUTO_SLOT))
    }

    @Test fun a_refused_state_is_kept_when_the_resume_point_is_dropped() {
        put("good")
        states.autoRefused = true

        states.dropAuto()

        assertEquals(listOf("good"), backups())
        assertFalse(auto.exists())
    }

    @Test fun a_state_that_resumed_is_replaced_without_a_copy() {
        put("good")

        states.writeAuto("next".encodeToByteArray())

        assertEquals(emptyList<String>(), backups())
    }
}
