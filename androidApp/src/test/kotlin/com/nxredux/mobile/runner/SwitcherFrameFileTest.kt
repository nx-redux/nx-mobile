package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SwitcherFrameFileTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun eachFrameHasItsOwnFileAndOnlyTheOneBeforeItStays() {
        val dir = File(tmp.root, "switcher")
        val files = (1..4).map { n -> nextFrameFile(dir).also { it.writeText("$n"); it.setLastModified(n * 10_000L) } }
        assertEquals(4, files.map { it.name }.toSet().size)
        assertEquals(setOf(files[2], files[3]), dir.listFiles()!!.toSet())
        assertEquals("3", files[2].readText())
        assertTrue(files.all { it.name.endsWith(".jpg") })
    }
}
