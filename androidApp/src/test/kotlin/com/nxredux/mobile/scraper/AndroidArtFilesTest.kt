package com.nxredux.mobile.scraper

import coil3.filePath
import coil3.toUri
import com.nxredux.mobile.runner.ContentRef
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AndroidArtFilesTest {
    private val tmp = Files.createTempDirectory("art").toFile()
    private val dir = File(tmp, AndroidArtFiles.DIR)
    private val infoDir = File(tmp, "android-info")
    private val store = AndroidArtFiles(dir, infoDir)

    @After fun cleanUp() { tmp.deleteRecursively() }

    @Test fun storesByPackageAndReturnsAVersionedFileRef() = runBlocking {
        assertNull(store.art("com.example.game/.Main", ArtSlot.SCREENSHOT))
        val ref = store.write("com.example.game/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1, 2))
        val file = File(dir, "com.example.game.png")
        assertEquals(ContentRef("file://${file.absolutePath}?v=${file.lastModified()}"), ref)
        assertEquals(ref, store.art("com.example.game/com.example.game.Other", ArtSlot.SCREENSHOT))   // the package names the file
        store.write("com.example.game/.Main", ArtSlot.SCREENSHOT, byteArrayOf(3))                   // a replace
        assertArrayEquals(byteArrayOf(3), file.readBytes())
        assertEquals(listOf("com.example.game.png"), dir.list()!!.toList())                 // no temp file left
    }

    @Test fun aReplacedScreenshotGetsANewRef() = runBlocking {
        val first = store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1))
        val file = File(dir, "com.a.png")
        assertTrue(file.setLastModified(1_000_000L))
        assertEquals(ContentRef("file://${file.absolutePath}?v=1000000"), store.art("com.a/.Main", ArtSlot.SCREENSHOT))
        assertNotEquals(first, store.art("com.a/.Main", ArtSlot.SCREENSHOT))   // a new memory-cache key for Coil
    }

    @Test fun coilReadsTheFileThroughTheVersion() = runBlocking {
        val ref = store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1))!!
        val uri = ref.value.toUri()
        assertEquals("file", uri.scheme)
        assertEquals(File(dir, "com.a.png").absolutePath, uri.filePath)          // what FileUriFetcher opens: the query is not part of it
        assertEquals(ref.value, uri.toString())                                   // the memory cache key keeps it
    }

    @Test fun anIdThatIsNotAPackageNamesNoFile() = runBlocking {
        assertNull(store.write("../escape/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1)))
        assertNull(store.write("/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1)))
        assertNull(store.art("../escape/.Main", ArtSlot.SCREENSHOT))
        assertTrue(!dir.exists() || dir.list()!!.isEmpty())
    }

    @Test fun deleteAllRemovesEveryScreenshotAndCountsThem() = runBlocking {
        assertEquals(0, store.deleteAll())   // no folder yet
        store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1))
        store.write("com.b/.Main", ArtSlot.SCREENSHOT, byteArrayOf(2))
        File(dir, "com.c.png.1f.tmp").writeBytes(byteArrayOf(3))   // left by an interrupted write: removed, not counted
        assertEquals(2, store.deleteAll())
        assertNull(store.art("com.a/.Main", ArtSlot.SCREENSHOT))
        assertTrue(dir.list()!!.isEmpty())
    }

    @Test fun heroMarker() = runBlocking {
        val shot = store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1), hero = true)
        assertEquals(store.art("com.a/.Main", ArtSlot.SCREENSHOT), shot)
        assertTrue(store.heroShot("com.a/.Main"))
        assertTrue(File(dir, "com.a.hero").isFile)
        store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(2))
        assertFalse(store.heroShot("com.a/.Main"))
        store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(3), hero = true)
        val box = store.write("com.a/.Main", ArtSlot.BOX_2D, byteArrayOf(4))
        val wheel = store.write("com.a/.Main", ArtSlot.WHEEL, byteArrayOf(5))
        assertEquals(store.art("com.a/.Main", ArtSlot.BOX_2D), box)
        assertEquals(store.art("com.a/.Main", ArtSlot.WHEEL), wheel)
        assertArrayEquals(byteArrayOf(4), File(dir, "com.a.box2d.png").readBytes())
        assertArrayEquals(byteArrayOf(5), File(dir, "com.a.wheel.png").readBytes())
        assertTrue(store.heroShot("com.a/.Main"))                                   // another slot's write leaves the marker
        assertEquals(3, store.deleteAll())
        assertTrue(dir.list()!!.isEmpty())                                           // .png, .box2d.png, .wheel.png, .hero
        assertFalse(store.heroShot("com.a/.Main"))
        assertNull(store.art("com.a/.Main", ArtSlot.BOX_2D))
    }

    @Test fun theBoxArtHasItsOwnFile() = runBlocking {
        assertNotNull(store.write("com.a/.Main", ArtSlot.BOX_3D, byteArrayOf(3)))
        assertTrue(File(dir, "com.a.boxart.png").isFile)
        assertEquals(listOf("com.a" to ArtSlot.BOX_3D), store.stored().map { it.pkg to it.slot })
        assertNull(store.art("com.a/.Main", ArtSlot.SCREENSHOT))                           // never read as a screenshot
    }

    @Test fun onlyTheStoredSlotsAreWritten() = runBlocking {
        assertNull(store.write("com.a/.Main", ArtSlot.GRID, byteArrayOf(1)))
        assertNull(store.art("com.a/.Main", ArtSlot.GRID))
        assertTrue(!dir.exists() || dir.list()!!.isEmpty())
        assertNotNull(store.write("com.a/.Main", ArtSlot.MIX, byteArrayOf(2)))                    // the mix is stored
        assertEquals(listOf("com.a.mix.png"), dir.list()!!.toList())
    }

    @Test fun steamGridDbKindsHaveFilesOfTheirOwn() = runBlocking {
        store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1), hero = true)
        for ((slot, b) in listOf(ArtSlot.SQUARE to 2, ArtSlot.LANDSCAPE to 3, ArtSlot.PORTRAIT to 4)) {
            assertNotNull(store.write("com.a/.Main", slot, byteArrayOf(b.toByte())))
            assertArrayEquals(byteArrayOf(b.toByte()), store.read("com.a/.Main", slot))
            assertEquals(1L, store.size("com.a/.Main", slot))
        }
        assertArrayEquals(byteArrayOf(3), File(dir, "com.a.landscape.png").readBytes())
        assertTrue(File(dir, "com.a.square.png").isFile && File(dir, "com.a.portrait.png").isFile)
        assertTrue(store.heroShot("com.a/.Main"))                                   // the stored hero screenshot stays
        assertTrue(store.delete("com.a/.Main", ArtSlot.LANDSCAPE))
        assertNull(store.art("com.a/.Main", ArtSlot.LANDSCAPE))
        assertTrue(store.heroShot("com.a/.Main"))
        assertEquals(3, store.deleteAll())                                           // screenshot, square, portrait
    }

    @Test fun heroArtIsAFileOfItsOwnBesideTheHeroMark() = runBlocking {
        store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1), hero = true)   // a hero on file as the screenshot
        assertNotNull(store.write("com.a/.Main", ArtSlot.HERO, byteArrayOf(6)))
        assertArrayEquals(byteArrayOf(6), File(dir, "com.a.hero.png").readBytes())
        assertArrayEquals(byteArrayOf(6), store.read("com.a/.Main", ArtSlot.HERO))
        assertTrue(File(dir, "com.a.hero").isFile && store.heroShot("com.a/.Main"))   // the mark is another file
        assertEquals(listOf(ArtSlot.HERO, ArtSlot.SCREENSHOT), store.stored().filter { it.pkg == "com.a" }.map { it.slot }.sortedBy { it!!.name })
        store.tidy()
        assertTrue(File(dir, "com.a.hero").isFile && File(dir, "com.a.hero.png").isFile)
        assertTrue(store.delete("com.a/.Main", ArtSlot.HERO))
        assertNull(store.art("com.a/.Main", ArtSlot.HERO))
        assertTrue(store.heroShot("com.a/.Main"))
        assertNotNull(store.art("com.a/.Main", ArtSlot.SCREENSHOT))
    }

    @Test fun mixIsStoredBesideTheOthers() = runBlocking {
        assertNull(store.read("com.a/.Main", ArtSlot.MIX))                                      // none yet
        store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1))
        val ref = store.write("com.a/.Main", ArtSlot.MIX, byteArrayOf(6, 7))
        val file = File(dir, "com.a.mix.png")
        assertArrayEquals(byteArrayOf(6, 7), file.readBytes())
        assertEquals(ContentRef("file://${file.absolutePath}?v=${file.lastModified()}"), ref)
        assertEquals(ref, store.art("com.a/.Main", ArtSlot.MIX))
        assertArrayEquals(byteArrayOf(6, 7), store.read("com.a/.Main", ArtSlot.MIX))
        assertArrayEquals(byteArrayOf(1), store.read("com.a/.Main", ArtSlot.SCREENSHOT))
        assertNull(store.read("com.a/.Main", ArtSlot.WHEEL))
        assertNull(store.read("../escape/.Main", ArtSlot.MIX))
        assertEquals(2, store.deleteAll())                                                     // the mix counts as a picture
        assertNull(store.art("com.a/.Main", ArtSlot.MIX))
    }

    @Test fun infoFilesByPackage() = runBlocking {
        assertNull(store.readInfo("com.a/.Main"))
        assertTrue(store.writeInfo("com.a/.Main", "{}"))
        assertEquals("{}", File(infoDir, "com.a.json").readText())
        assertEquals("{}", store.readInfo("com.a/.Other"))
        assertFalse(store.writeInfo("../x/.Main", "{}"))
        assertTrue(store.deleteInfo("com.a/.Main"))
        assertNull(store.readInfo("com.a/.Main"))
        assertTrue(store.deleteInfo("com.a/.Main"))   // none left
    }

    @Test fun storedListsEveryPictureAndInfoFileWithItsTime() = runBlocking {
        store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1), hero = true)
        store.write("com.a/.Main", ArtSlot.BOX_2D, byteArrayOf(2))
        store.write("com.b/.Main", ArtSlot.SQUARE, byteArrayOf(3))
        store.write("com.b/.Main", ArtSlot.MIX, byteArrayOf(4))
        store.writeInfo("com.c/.Main", "{}")
        File(dir, "com.a.png").setLastModified(5_000L)
        File(dir, "com.d.png.1f.tmp").writeBytes(byteArrayOf(9))
        val stored = store.stored().toSet()
        assertEquals(
            setOf(
                PrivateAndroidArt.Stored("com.a", ArtSlot.SCREENSHOT, 5_000L),
                PrivateAndroidArt.Stored("com.a", ArtSlot.BOX_2D, File(dir, "com.a.box2d.png").lastModified()),
                PrivateAndroidArt.Stored("com.b", ArtSlot.SQUARE, File(dir, "com.b.square.png").lastModified()),
                PrivateAndroidArt.Stored("com.b", ArtSlot.MIX, File(dir, "com.b.mix.png").lastModified()),
                PrivateAndroidArt.Stored("com.c", null, File(infoDir, "com.c.json").lastModified()),
            ),
            stored,
        )
    }

    @Test fun tidyRemovesLeftoversAndEmptyFolders() = runBlocking {
        store.write("com.a/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1), hero = true)
        store.write("com.b/.Main", ArtSlot.SCREENSHOT, byteArrayOf(1), hero = true)
        store.writeInfo("com.a/.Main", "{}")
        File(dir, "com.a.png").delete()                                // its hero mark is left alone
        File(dir, "com.d.png.1f.tmp").writeBytes(byteArrayOf(9))
        store.tidy()
        assertEquals(setOf("com.b.png", "com.b.hero"), dir.list()!!.toSet())
        store.delete("com.b/.Main", ArtSlot.SCREENSHOT)
        store.deleteInfo("com.a/.Main")
        store.tidy()
        assertFalse(dir.exists())
        assertFalse(infoDir.exists())
    }

    @Test fun aNameReadTwoWaysIsTheInstalledAppsOrBoth() = runBlocking {
        dir.mkdirs()
        File(dir, "com.foo.wheel.png").writeBytes(byteArrayOf(1))
        fun readings(installed: Set<String>) =
            AndroidArtFiles(dir, infoDir) { it in installed }.let { s -> runBlocking { s.stored() } }.map { it.pkg to it.slot }.toSet()
        assertEquals(setOf("com.foo" to ArtSlot.WHEEL), readings(emptySet()))
        assertEquals(setOf("com.foo" to ArtSlot.WHEEL), readings(setOf("com.foo")))
        assertEquals(setOf("com.foo.wheel" to ArtSlot.SCREENSHOT), readings(setOf("com.foo.wheel")))
        assertEquals(setOf("com.foo" to ArtSlot.WHEEL, "com.foo.wheel" to ArtSlot.SCREENSHOT), readings(setOf("com.foo", "com.foo.wheel")))
        val both = AndroidArtFiles(dir, infoDir) { true }.stored()
        assertEquals(setOf("com.foo.wheel.png"), both.map { it.file }.toSet())
    }
}
