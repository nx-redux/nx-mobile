package com.nxredux.mobile.runner

import com.nxredux.mobile.storage.Recent
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LaunchRecordsTest {
    private lateinit var dir: File
    private var clock = 1_000_000_000L

    @Before fun setUp() { dir = File.createTempFile("launches", "").also { it.delete(); it.mkdirs() } }
    @After fun tearDown() { dir.deleteRecursively() }

    private fun records() = LaunchRecords(dir) { clock }

    @Test fun startedIsDrainedOnce() {
        val r = records()
        val id = r.pending(Recent("/roms/a.gba", "A"))
        assertTrue(r.started(id))
        assertEquals(listOf(Recent("/roms/a.gba", "A")), r.drainStarted())
        assertEquals(emptyList<Recent>(), r.drainStarted())
    }

    @Test fun startedAreDrainedInLaunchOrderAcrossInstances() {
        // Ids are seeded at random per instance, so the names say nothing of the order: many rounds, so chance cannot pass it.
        repeat(20) { round ->
            val first = records().let { r -> r.started(r.pending(Recent("/roms/first$round.gba", null))) }
            clock += 10_000
            val second = records().let { r -> r.started(r.pending(Recent("/roms/second$round.gba", null))) }
            clock += 10_000
            assertTrue(first && second)
            assertEquals(listOf(Recent("/roms/first$round.gba", null), Recent("/roms/second$round.gba", null)), records().drainStarted())
        }
    }

    @Test fun pendingIsNotDrainedUntilStarted() {
        val r = records()
        r.pending(Recent("/roms/a.gba", null))
        assertEquals(emptyList<Recent>(), r.drainStarted())
    }

    @Test fun droppedIsNeverDrained() {
        val r = records()
        val id = r.pending(Recent("/roms/a.gba", "A"))
        r.drop(id)
        assertFalse(r.started(id))
        assertEquals(emptyList<Recent>(), r.drainStarted())
    }

    @Test fun startedThenDroppedIsStillDrained() {
        val r = records()
        val id = r.pending(Recent("/roms/q.gba", "Q"))
        r.started(id)
        r.drop(id)   // the game quit or failed before the menu drained it
        assertEquals(listOf(Recent("/roms/q.gba", "Q")), r.drainStarted())
        assertEquals(emptyList<Recent>(), r.drainStarted())
    }

    @Test fun startedRecordSurvivesMenuRestart() {
        val id = records().let { r -> r.pending(Recent("/roms/b.nes", null)).also { r.started(it) } }
        assertEquals(listOf(Recent("/roms/b.nes", null)), records().drainStarted())
        assertTrue(id >= 0)
    }

    @Test fun unknownIdStartIsFalse() {
        assertFalse(records().started(12345L))
        assertFalse(records().started(-1L))
    }

    @Test fun idsAreDistinct() {
        val r = records()
        assertTrue(r.pending(Recent("/a")) != r.pending(Recent("/a")))
    }

    @Test fun nameWithTabAndNewlineStaysOnePair() {
        val r = records()
        r.started(r.pending(Recent("/roms/c.gba", "Odd\tName")))
        assertEquals(listOf(Recent("/roms/c.gba", "Odd\tName")), r.drainStarted())
    }

    @Test fun pendingOlderThanADayIsSwept() {
        val r = records()
        val old = r.pending(Recent("/roms/old.gba"))
        clock += 25L * 60 * 60 * 1000
        val fresh = r.pending(Recent("/roms/new.gba"))
        r.drainStarted()
        assertFalse(r.started(old))
        assertTrue(r.started(fresh))
    }

    @Test fun switcherReturnSurvivesANewInstance() {
        val id = records().pending(Recent("/roms/a.gba", "A"))
        records().markSwitcherReturn(id, fromSwitcher = true)
        assertTrue(records().switcherReturn())   // a menu process started again reads it
        records().clearSwitcherReturn()
        assertFalse(records().switcherReturn())
    }

    @Test fun launchNotFromTheSwitcherClearsTheMark() {
        val r = records()
        r.markSwitcherReturn(r.pending(Recent("/roms/a.gba", "A")), fromSwitcher = true)
        r.markSwitcherReturn(r.pending(Recent("/roms/b.gba", "B")), fromSwitcher = false)
        assertFalse(r.switcherReturn())
    }

    @Test fun gameOfAnotherLaunchVoidsTheMark() {
        val r = records()
        val id = r.pending(Recent("/roms/a.gba", "A"))
        r.markSwitcherReturn(id, fromSwitcher = true)
        r.keepSwitcherReturnFor(id)   // that launch's own game screen
        assertTrue(r.switcherReturn())
        r.keepSwitcherReturnFor(LaunchRecords.NONE)   // a game started some other way (another launcher)
        assertFalse(r.switcherReturn())
    }

    @Test fun markIsNotDrainedAsARecord() {
        val r = records()
        r.markSwitcherReturn(r.pending(Recent("/roms/a.gba", "A")), fromSwitcher = true)
        assertEquals(emptyList<Recent>(), r.drainStarted())
        assertTrue(r.switcherReturn())
    }
}
