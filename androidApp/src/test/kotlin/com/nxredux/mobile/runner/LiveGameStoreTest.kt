package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LiveGameStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private val game = LiveGame(42, 7L, "p", "mgba", "GBA", null, false)

    private fun store(alive: Boolean = true) = LiveGameStore(File(tmp.root, "game-process/live")) { alive }

    @Test fun writeThenCurrent() {
        val s = store()
        s.write(game)
        assertEquals(game, s.current())
        assertFalse(File(tmp.root, "game-process/live.tmp").exists())
    }

    @Test fun staleRecordIsNotLive() {
        store().write(game)
        val s = store(alive = false)
        assertNull(s.current())
        assertFalse(File(tmp.root, "game-process/live").exists())
    }

    @Test fun markClosingOnlyOwnLaunch() {
        val s = store()
        s.write(game)
        s.markClosing(42, 8L)
        assertFalse(s.current()!!.closing)
        s.markClosing(99, 7L)
        assertFalse(s.current()!!.closing)
        s.markClosing(42, 7L)
        assertEquals(game.copy(closing = true), s.current())
    }

    @Test fun clearOnlyOwnPid() {
        val s = store()
        s.write(game)
        s.clear(99)
        assertEquals(game, s.current())
        s.clear(42, launchId = 8L)
        assertEquals(game, s.current())
        s.clear(42)
        assertNull(s.current())
    }

    /** Issue #362: a huge damaged record crashed every start with an OutOfMemoryError; now it is deleted unread. */
    @Test fun oversizedFileIsDeletedNotRead() {
        val f = File(tmp.root, "game-process/live").apply { parentFile!!.mkdirs() }
        f.outputStream().use { out -> val block = ByteArray(1 shl 20) { 'x'.code.toByte() }; repeat(70) { out.write(block) } }
        val s = store()
        assertNull(s.current())
        assertFalse(f.exists())
        s.write(game)
        assertEquals(game, s.current())
    }

    @Test fun recordAtTheLimitIsStillRead() {
        val long = game.copy(gamePath = "/storage/" + "a".repeat(8 * 1024))
        val s = store()
        s.write(long)
        assertEquals(long, s.current())
    }

    @Test fun smallGarbageIsNoRecordButStays() {
        val f = File(tmp.root, "game-process/live").apply { parentFile!!.mkdirs(); writeText("not a record") }
        assertNull(store().current())
        assertEquals("not a record", f.readText())
    }
}
