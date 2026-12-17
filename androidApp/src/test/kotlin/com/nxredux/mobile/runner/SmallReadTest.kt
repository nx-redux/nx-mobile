package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class SmallReadTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun aSmallFileReadsWhole() {
        val f = tmp.newFile().apply { writeText("42 7") }
        assertEquals("42 7", f.readSmallText())
        assertEquals("", tmp.newFile().readSmallText())
    }

    @Test fun theLimitReadsAndOneByteMoreDoesNot() {
        val f = tmp.newFile().apply { writeText("x".repeat(SMALL_FILE_BYTES)) }
        assertEquals(SMALL_FILE_BYTES, f.readSmallText()!!.length)
        f.appendText("x")
        assertNull(f.readSmallText())
        assertEquals("abcd", tmp.newFile().apply { writeText("abcd") }.readSmallText(max = 4))
        assertNull(tmp.newFile().apply { writeText("abcde") }.readSmallText(max = 4))
    }

    @Test fun aMissingFileThrowsAsReadTextDoes() {
        assertThrows(IOException::class.java) { File(tmp.root, "none").readSmallText() }
    }
}
