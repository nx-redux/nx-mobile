package com.nxredux.mobile.scraper

import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.FileRomsSource
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** The older build's app-private files moved into a real file home's `Roms/Android (ANDROID)/.media`. */
class HomeAndroidArtFilesTest {
    private val tmp = Files.createTempDirectory("home-art").toFile()
    private val homeDir = File(tmp, "home").apply { File(this, "Roms").mkdirs() }
    private val artDir = File(tmp, "files/android-art")
    private val infoDir = File(tmp, "files/sd/.userdata/android/android-info")
    private val old = AndroidArtFiles(artDir, infoDir)
    private val source = FileRomsSource({ true }, { true })
    private val media = File(homeDir, "Roms/Android (ANDROID)/.media")
    private val webp = "RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".encodeToByteArray()
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1)

    @After fun cleanUp() { tmp.deleteRecursively() }

    @Test fun theOldFilesMoveInOnTheFirstLoad() = runBlocking {
        old.write("com.a/.Main", ArtSlot.SCREENSHOT, png, hero = true)
        old.write("com.a/.Main", ArtSlot.SQUARE, webp)   // WebP bytes the older build kept in a .png
        old.writeInfo("com.a/.Main", """{"ssId":"1"}""")
        val store = HomeAndroidArt(source, { FileRefs.of(homeDir.path) }, old)
        store.load()
        assertArrayEquals(png, File(media, "screenshot/com.a.png").readBytes())
        assertTrue(File(media, "screenshot/com.a.hero").isFile)
        assertArrayEquals(webp, File(media, "square/com.a.webp").readBytes())
        assertEquals("""{"ssId":"1"}""", File(media, "info/com.a.json").readText())
        assertFalse(artDir.exists())
        assertFalse(infoDir.exists())
        val shot = File(media, "screenshot/com.a.png")
        assertEquals("file://${shot.path}?v=${shot.lastModified()}", store.art("com.a/.Main", ArtSlot.SCREENSHOT)!!.value)
        assertTrue(store.heroShot("com.a/.Main"))
        assertEquals("""{"ssId":"1"}""", store.readInfo("com.a/.Main"))
    }

    @Test fun withoutAHomeTheOldPlaceIsKept() = runBlocking {
        val store = HomeAndroidArt(source, { null }, old)
        store.load()
        store.write("com.a/.Main", ArtSlot.SCREENSHOT, png)
        assertTrue(File(artDir, "com.a.png").isFile)
        assertFalse(File(homeDir, "Roms/Android (ANDROID)").exists())
    }
}
