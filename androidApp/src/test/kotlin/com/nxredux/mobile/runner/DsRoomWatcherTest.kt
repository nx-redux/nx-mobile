package com.nxredux.mobile.runner

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DsRoomWatcherTest {
    private var room = DsPresence.OUT
    private val changes = mutableListOf<DsPresence>()
    private fun watcher(scope: CoroutineScope = CoroutineScope(Job())) = DsRoomWatcher(scope, { room }, onChange = { changes += it })

    @Test fun onlyChangesAreTold() {
        val w = watcher()
        w.check()
        assertEquals(emptyList<DsPresence>(), changes)   // starts out
        room = DsPresence.ROOM
        w.check(); w.check()
        room = DsPresence.SEEKING
        w.check()
        room = DsPresence.OUT
        w.check()
        assertEquals(listOf(DsPresence.ROOM, DsPresence.SEEKING, DsPresence.OUT), changes)
        assertEquals(DsPresence.OUT, w.current)
    }

    @Test fun nativeValuesMapToPresences() {
        assertEquals(DsPresence.OUT, DsPresence.of(0))
        assertEquals(DsPresence.SEEKING, DsPresence.of(1))
        assertEquals(DsPresence.ROOM, DsPresence.of(2))
        assertEquals(DsPresence.OUT, DsPresence.of(7))
    }

    @Test fun startReadsAtOnceAndStopEndsTheReads() = runTest {
        room = DsPresence.ROOM
        val w = watcher(backgroundScope)
        w.start()
        w.start()   // a second start is no second loop
        runCurrent()
        assertEquals(listOf(DsPresence.ROOM), changes)
        assertEquals(DsPresence.ROOM, w.current)
        room = DsPresence.SEEKING
        advanceTimeBy(DsRoomWatcher.TICK_MS); runCurrent()
        assertEquals(listOf(DsPresence.ROOM, DsPresence.SEEKING), changes)
        w.stop()
        room = DsPresence.OUT
        advanceTimeBy(DsRoomWatcher.TICK_MS * 3); runCurrent()
        assertEquals(listOf(DsPresence.ROOM, DsPresence.SEEKING), changes)
    }
}
