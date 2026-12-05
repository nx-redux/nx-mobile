package com.nxredux.mobile.scraper

import com.nxredux.mobile.runner.ContentRef
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AndroidArtOptionCacheTest {
    private val tmp = Files.createTempDirectory("opts").toFile()
    private val dir = File(tmp, "art-options")
    private val cache = AndroidArtOptionCache(dir)

    @After fun cleanUp() { tmp.deleteRecursively() }

    @Test fun write_read_size_remove_clear() = runBlocking {
        assertNull(cache.ref("k1"))
        assertNull(cache.read("k1"))
        assertEquals(0L, cache.size())
        val ref = cache.write("k1", byteArrayOf(1, 2, 3))
        assertNotNull(ref)
        cache.write("k2", byteArrayOf(4, 5))
        assertEquals(ref, cache.ref("k1"))
        val f1 = File(dir, java.security.MessageDigest.getInstance("SHA-1").digest("k1".toByteArray()).joinToString("") { "%02x".format(it) })
        assertEquals(ContentRef("file://${f1.absolutePath}?v=${f1.lastModified()}"), ref)
        assertArrayEquals(byteArrayOf(1, 2, 3), cache.read("k1"))
        assertEquals(5L, cache.size())
        cache.remove(listOf("k1", "absent"))
        assertNull(cache.ref("k1"))
        assertNotNull(cache.ref("k2"))
        assertEquals(2L, cache.clear())
        assertNull(cache.ref("k2"))
        assertTrue(dir.list()!!.isEmpty())
    }

    private val day = 24L * 60 * 60 * 1000
    private var clock = 1_000 * day
    private fun fileOf(key: String) =
        File(dir, java.security.MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) })
    private fun timed(max: Long = ArtOptionCachePolicy.MAX_BYTES) = AndroidArtOptionCache(dir, { clock }, max)

    @Test fun trimDeletesPreviewsNotShownForThirtyDays() = runBlocking {
        val c = timed()
        c.write("old", byteArrayOf(1)); c.write("new", byteArrayOf(2))
        fileOf("old").setLastModified(clock - 31 * day)
        fileOf("new").setLastModified(clock - 29 * day)
        c.trim()
        assertNull(c.ref("old").also { assertTrue(!fileOf("old").exists()) })
        assertTrue(fileOf("new").exists())
    }

    @Test fun showingAPreviewKeepsItFromExpiring() = runBlocking {
        val c = timed()
        c.write("k", byteArrayOf(1))
        fileOf("k").setLastModified(clock - 29 * day)
        assertNotNull(c.ref("k"))
        clock += 5 * day
        c.trim()
        assertTrue(fileOf("k").exists())
        assertArrayEquals(byteArrayOf(1), c.read("k"))
    }

    @Test fun readingAlsoCountsAsShown() = runBlocking {
        val c = timed()
        c.write("k", byteArrayOf(1))
        fileOf("k").setLastModified(clock - 29 * day)
        c.read("k")
        clock += 5 * day
        c.trim()
        assertTrue(fileOf("k").exists())
    }

    @Test fun theRefIsStableWithinADay() = runBlocking {
        val c = timed()
        val first = c.write("k", byteArrayOf(1))
        clock += day / 2
        assertEquals(first, c.ref("k"))
    }

    @Test fun aWritePastTheCapEvictsTheLongestUnseen() = runBlocking {
        val c = timed(max = 10)
        c.write("a", ByteArray(4)); fileOf("a").setLastModified(clock - 5 * day)
        c.write("b", ByteArray(4)); fileOf("b").setLastModified(clock - 2 * day)
        c.write("c", ByteArray(4))
        assertTrue(!fileOf("a").exists())
        assertTrue(fileOf("b").exists() && fileOf("c").exists())
        assertEquals(8L, c.size())
    }

    @Test fun clearAndRemoveKeepTheTrackedSizeRight() = runBlocking {
        val c = timed(max = 10)
        c.write("a", ByteArray(6)); c.remove(listOf("a"))
        c.write("b", ByteArray(6))
        assertTrue(fileOf("b").exists())
        c.clear()
        c.write("c", ByteArray(9))
        assertTrue(fileOf("c").exists())
    }
}
