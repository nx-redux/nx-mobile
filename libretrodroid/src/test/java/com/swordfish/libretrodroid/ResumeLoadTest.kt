package com.swordfish.libretrodroid

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ResumeLoadTest {
    /** A core whose states hold the cartridge's save when [stateSave] is set, and which takes a state when [accepts]. */
    private class Core(var save: ByteArray, private val stateSave: ByteArray?, private val accepts: Boolean = true) : ResumeCore {
        var clock = byteArrayOf(7)
        val calls = mutableListOf<String>()

        override fun saveMemory() = save.copyOf()
        override fun clock() = clock.copyOf()
        override fun load(state: ByteArray): Boolean {
            calls += "load"
            if (stateSave != null) save = stateSave.copyOf()
            clock = byteArrayOf(0)
            return accepts
        }
        override fun restore(saveMemory: ByteArray, clock: ByteArray) {
            calls += "restore"
            save = saveMemory.copyOf()
            this.clock = clock.copyOf()
        }
        override fun reset() { calls += "reset" }
        override fun hold() { calls += "hold" }
    }

    private val state = byteArrayOf(1)
    private val tuesday = byteArrayOf(2, 2, 2)
    private val monday = byteArrayOf(1, 1, 1)

    @Test fun aStateWithTheFilesSaveLoads() {
        val core = Core(tuesday, stateSave = tuesday)
        assertEquals(ResumeLoad.LOADED, resumeLoad(core, state, fileSave = tuesday))
        assertEquals(listOf("load"), core.calls)
    }

    @Test fun aStateThatLeavesTheSaveAloneLoads() {
        val core = Core(tuesday, stateSave = null)
        assertEquals(ResumeLoad.LOADED, resumeLoad(core, state, fileSave = tuesday))
        assertEquals(listOf("load"), core.calls)
    }

    @Test fun aStateWithAnotherSaveIsUndoneAndTheCoreHeld() {
        val core = Core(tuesday, stateSave = monday)
        assertEquals(ResumeLoad.SAVE_DIFFERS, resumeLoad(core, state, fileSave = tuesday))
        assertEquals(listOf("load", "hold", "restore", "reset"), core.calls)
        assertArrayEquals(tuesday, core.save)
        assertArrayEquals(byteArrayOf(7), core.clock)
    }

    /** A game that works in its save memory has changed it by the first frame: the file's own bytes come back. */
    @Test fun theFilesBytesComeBackNotTheFirstFramesMemory() {
        val core = Core(byteArrayOf(2, 2, 9), stateSave = monday)
        assertEquals(ResumeLoad.SAVE_DIFFERS, resumeLoad(core, state, fileSave = tuesday))
        assertArrayEquals(tuesday, core.save)
    }

    /** The same game after Save & Quit: the state's save is the file's, whatever the first frames did to memory. */
    @Test fun workMemoryChangedByTheFirstFramesIsNoDifference() {
        val core = Core(byteArrayOf(2, 2, 9), stateSave = tuesday)
        assertEquals(ResumeLoad.LOADED, resumeLoad(core, state, fileSave = tuesday))
    }

    /** A core that keeps the save out of its states: the first frames' changes are the game's own, nothing to ask. */
    @Test fun workMemoryAStateDoesNotTouchIsNoDifference() {
        val core = Core(byteArrayOf(2, 2, 9), stateSave = null)
        assertEquals(ResumeLoad.LOADED, resumeLoad(core, state, fileSave = tuesday))
        assertEquals(listOf("load"), core.calls)
    }

    @Test fun withNoSaveFileTheStatesSaveIsTaken() {
        val core = Core(byteArrayOf(0, 0, 0), stateSave = monday)
        assertEquals(ResumeLoad.LOADED, resumeLoad(core, state, fileSave = null))
        assertArrayEquals(monday, core.save)
    }

    @Test fun aRefusedStateGivesBackTheMemoryItHadAndRestarts() {
        val core = Core(byteArrayOf(2, 2, 9), stateSave = monday, accepts = false)
        assertEquals(ResumeLoad.REFUSED, resumeLoad(core, state, fileSave = tuesday))
        assertEquals(listOf("load", "restore", "reset"), core.calls)
        assertArrayEquals(byteArrayOf(2, 2, 9), core.save)
        assertArrayEquals(byteArrayOf(7), core.clock)
    }
}
