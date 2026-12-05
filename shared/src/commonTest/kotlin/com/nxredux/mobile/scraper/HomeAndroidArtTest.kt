package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.MemoryPrivateFiles
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Android games' pictures and info in the home tree's `Roms/Android (ANDROID)/.media/`, by package. */
class HomeAndroidArtTest {
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3)
    private val png2 = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 9, 9)
    private val webp = "RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".encodeToByteArray()
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1)
    private val app = "com.example.game/.Main"
    private val media = "Home/Roms/Android (ANDROID)/.media"

    /** The app-private store an older build kept, in memory; [stamps] per stored file, [failRead] / [failDelete] per key. */
    private class FakePrivate : PrivateAndroidArt {
        val pics = LinkedHashMap<Pair<String, ArtSlot>, ByteArray>()
        val infos = LinkedHashMap<String, String>()
        val heroes = HashSet<String>()
        val stamps = HashMap<Pair<String, ArtSlot?>, Long>()
        val failRead = HashSet<Pair<String, ArtSlot>>()
        val failDelete = HashSet<Pair<String, ArtSlot>>()
        /** The file a picture is kept in, when two readings of one file name share it (a delete of either takes both). */
        val sharedFile = HashMap<Pair<String, ArtSlot>, String>()
        var tidied = 0
        private fun pkg(id: String) = id.substringBefore('/')
        override fun art(appId: String, slot: ArtSlot) = pics[pkg(appId) to slot]?.let { ContentRef("file:///private/${pkg(appId)}.${slot.folder}") }
        override fun heroShot(appId: String) = pkg(appId) in heroes
        override suspend fun write(appId: String, slot: ArtSlot, bytes: ByteArray, hero: Boolean): ContentRef? {
            pics[pkg(appId) to slot] = bytes
            if (slot == ArtSlot.SCREENSHOT) { if (hero) heroes += pkg(appId) else heroes -= pkg(appId) }
            return art(appId, slot)
        }
        override suspend fun read(appId: String, slot: ArtSlot) = if ((pkg(appId) to slot) in failRead) null else pics[pkg(appId) to slot]
        override suspend fun delete(appId: String, slot: ArtSlot): Boolean {
            if ((pkg(appId) to slot) in failDelete) return false
            val file = sharedFile[pkg(appId) to slot]
            pics.remove(pkg(appId) to slot); if (slot == ArtSlot.SCREENSHOT) heroes -= pkg(appId)
            if (file != null) sharedFile.filterValues { it == file }.keys.forEach { pics.remove(it) }
            return true
        }
        override suspend fun size(appId: String, slot: ArtSlot) = pics[pkg(appId) to slot]?.size?.toLong() ?: 0L
        override suspend fun deleteAll(): Int = pics.size.also { pics.clear(); heroes.clear() }
        override suspend fun readInfo(appId: String) = infos[pkg(appId)]
        override suspend fun writeInfo(appId: String, text: String): Boolean { infos[pkg(appId)] = text; return true }
        override suspend fun deleteInfo(appId: String): Boolean { infos.remove(pkg(appId)); return true }
        override suspend fun stored(): List<PrivateAndroidArt.Stored> =
            pics.keys.map { (p, s) -> PrivateAndroidArt.Stored(p, s, stamps[p to s] ?: 0L, sharedFile[p to s]) } +
                infos.keys.map { p -> PrivateAndroidArt.Stored(p, null, stamps[p to null] ?: 0L) }
        override suspend fun tidy() { tidied++ }
    }

    private class Rig(
        val fs: FakeRomsSource = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to emptyList())),
        var homeRef: ContentRef? = ContentRef("Home"),
        val private: FakePrivate = FakePrivate(),
        val logFiles: MemoryPrivateFiles = MemoryPrivateFiles(),
    ) {
        val store = HomeAndroidArt(fs, { homeRef }, private, logFiles)
    }

    /** A home whose Android folder holds [handPlaced] in every kind folder, put there by the user. */
    private fun handPlacedHome(handPlaced: String = "com.h") = FakeRomsSource(
        dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Android (ANDROID)"), "Home/Roms/Android (ANDROID)" to listOf(".media"),
            media to AndroidArtStore.STORED.map { it.folder }) + AndroidArtStore.STORED.associate { "$media/${it.folder}" to listOf("$handPlaced.png") },
        bytes = AndroidArtStore.STORED.associate { "$media/${it.folder}/$handPlaced.png" to png },
    )

    @Test fun picturesGoToTheKindFoldersByPackageWithTheirRealExtension() = runTest {
        val rig = Rig()
        rig.store.load()
        assertNotNull(rig.store.write(app, ArtSlot.SCREENSHOT, png))
        assertNotNull(rig.store.write(app, ArtSlot.SQUARE, webp))
        assertNotNull(rig.store.write(app, ArtSlot.BOX_2D, jpeg))
        assertNotNull(rig.store.write(app, ArtSlot.WHEEL, png))
        assertNotNull(rig.store.write(app, ArtSlot.MIX, png))
        assertNotNull(rig.store.write(app, ArtSlot.LANDSCAPE, webp))
        assertNotNull(rig.store.write(app, ArtSlot.PORTRAIT, webp))
        assertNotNull(rig.store.write(app, ArtSlot.HERO, webp))
        assertContentEquals(webp, rig.fs.bytesAt("$media/hero/com.example.game.webp"))
        assertEquals(ContentRef("$media/hero/com.example.game.webp"), rig.store.art(app, ArtSlot.HERO))
        assertFalse(rig.store.heroShot(app))   // the hero kind is no hero screenshot
        assertContentEquals(png, rig.fs.bytesAt("$media/screenshot/com.example.game.png"))
        assertContentEquals(webp, rig.fs.bytesAt("$media/square/com.example.game.webp"))
        assertContentEquals(jpeg, rig.fs.bytesAt("$media/boxart2d/com.example.game.jpg"))
        assertNotNull(rig.fs.bytesAt("$media/wheel/com.example.game.png"))
        assertNotNull(rig.fs.bytesAt("$media/mix/com.example.game.png"))
        assertNotNull(rig.fs.bytesAt("$media/landscape/com.example.game.webp"))
        assertNotNull(rig.fs.bytesAt("$media/portrait/com.example.game.webp"))
        assertEquals(ContentRef("$media/square/com.example.game.webp"), rig.store.art(app, ArtSlot.SQUARE))
        assertContentEquals(webp, rig.store.read(app, ArtSlot.SQUARE))
        assertNotNull(rig.store.write(app, ArtSlot.BOX_3D, png))
        assertNotNull(rig.fs.bytesAt("$media/boxart/com.example.game.png"))
        assertNull(rig.store.write(app, ArtSlot.GRID, png))   // a hit kind, never a stored one
        assertNull(rig.fs.childNames("$media/grid"))
    }

    @Test fun noFolderUntilTheFirstWrite() = runTest {
        val rig = Rig()
        rig.store.load()
        assertNull(rig.store.art(app, ArtSlot.SCREENSHOT))
        assertEquals(0, rig.store.deleteAll())
        assertTrue(rig.store.delete(app, ArtSlot.SCREENSHOT))
        assertNull(rig.store.readInfo(app))
        assertEquals(listOf("Game Boy (GB)"), rig.fs.childNames("Home/Roms"))
    }

    @Test fun aReplacedPictureKeepsOneFileAndGetsANewRef() = runTest {
        val rig = Rig()
        rig.fs.now = 100
        val first = rig.store.write(app, ArtSlot.SQUARE, png)
        assertEquals(listOf("com.example.game.png"), rig.fs.childNames("$media/square"))
        rig.fs.now = 200
        val second = rig.store.write(app, ArtSlot.SQUARE, webp)
        assertEquals(listOf("com.example.game.webp"), rig.fs.childNames("$media/square"))
        assertNotEquals(first, second)
    }

    @Test fun aFileRefIsVersionedByItsModifiedTime() = runTest {
        val fs = FakeRomsSource(dirs = mapOf("file:///h" to listOf("Roms"), "file:///h/Roms" to emptyList()))
        val rig = Rig(fs, ContentRef("file:///h"))
        fs.now = 1234
        assertEquals(ContentRef("file:///h/Roms/Android (ANDROID)/.media/screenshot/com.example.game.png?v=1234"), rig.store.write(app, ArtSlot.SCREENSHOT, png))
        assertEquals(ContentRef("file:///h/Roms/Android (ANDROID)/.media/screenshot/com.example.game.png?v=1234"), rig.store.art(app, ArtSlot.SCREENSHOT))
    }

    @Test fun theHeroMarkSitsBesideTheScreenshot() = runTest {
        val rig = Rig()
        rig.store.write(app, ArtSlot.SCREENSHOT, png, hero = true)
        assertTrue(rig.store.heroShot(app))
        assertTrue("com.example.game.hero" in rig.fs.childNames("$media/screenshot")!!)
        val fresh = HomeAndroidArt(rig.fs, { ContentRef("Home") }, FakePrivate(), rig.logFiles).apply { load() }
        assertTrue(fresh.heroShot(app))   // read back from the folder
        rig.store.write(app, ArtSlot.SCREENSHOT, png2)
        assertFalse(rig.store.heroShot(app))
        assertEquals(listOf("com.example.game.png"), rig.fs.childNames("$media/screenshot"))
        rig.store.write(app, ArtSlot.SCREENSHOT, png, hero = true)
        assertTrue(rig.store.delete(app, ArtSlot.SCREENSHOT))
        assertFalse(rig.store.heroShot(app))
    }

    @Test fun deleteRemovesThePictureAndEmptyFolders() = runTest {
        val rig = Rig()
        rig.store.write(app, ArtSlot.WHEEL, png)
        rig.store.write(app, ArtSlot.SQUARE, png)
        assertTrue(rig.store.delete(app, ArtSlot.WHEEL))
        assertNull(rig.store.art(app, ArtSlot.WHEEL))
        assertNull(rig.fs.childNames("$media/wheel"))
        assertEquals(listOf("square"), rig.fs.childNames(media))
        assertTrue(rig.store.delete(app, ArtSlot.SQUARE))
        assertNull(rig.fs.childNames("Home/Roms/Android (ANDROID)"))   // nothing left: no empty folder
    }

    @Test fun sizesAndDeleteAllCountPicturesOnly() = runTest {
        val rig = Rig()
        rig.store.write(app, ArtSlot.SCREENSHOT, png, hero = true)
        rig.fs.sizes["$media/square/com.other.webp"] = 500L
        rig.store.write("com.other/.A", ArtSlot.SQUARE, webp)
        assertEquals(500L, rig.store.size("com.other", ArtSlot.SQUARE))
        assertEquals(0L, rig.store.size("com.other", ArtSlot.WHEEL))
        rig.store.writeInfo(app, "{}")
        assertEquals(2, rig.store.deleteAll())
        assertNull(rig.store.art(app, ArtSlot.SCREENSHOT))
        assertFalse(rig.store.heroShot(app))
        assertEquals(listOf("info"), rig.fs.childNames(media))   // info files are Reset per game
        assertTrue(rig.store.deleteInfo(app))
        assertNull(rig.fs.childNames("Home/Roms/Android (ANDROID)"))
    }

    @Test fun infoFileSitsWhereARomsWould() = runTest {
        val rig = Rig()
        assertTrue(rig.store.writeInfo(app, """{"ssId":"1"}"""))
        assertEquals("""{"ssId":"1"}""", rig.fs.textAt("$media/info/com.example.game.json"))
        assertEquals("""{"ssId":"1"}""", rig.store.readInfo(app))
        rig.fs.unreadable += "$media/info/com.example.game.json"
        assertFailsWith<IllegalStateException> { rig.store.readInfo(app) }   // there but unreadable: never read as absent
    }

    @Test fun aBadIdNamesNothing() = runTest {
        val rig = Rig()
        assertNull(rig.store.write("../evil", ArtSlot.SCREENSHOT, png))
        assertFalse(rig.store.writeInfo("../evil", "{}"))
        assertEquals(listOf("Game Boy (GB)"), rig.fs.childNames("Home/Roms"))
    }

    @Test fun handPlacedPicturesAreReadInTheScannersOrder() = runTest {
        val rig = Rig(FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("Android (ANDROID)"), "Home/Roms/Android (ANDROID)" to listOf(".media"),
                media to listOf("wheel", "notes.txt"), "$media/wheel" to listOf("com.a.webp", "com.a.png", "com.b.JPG", "readme.txt"),
            ),
        ))
        rig.store.load()
        assertEquals(ContentRef("$media/wheel/com.a.png"), rig.store.art("com.a", ArtSlot.WHEEL))
        assertEquals(ContentRef("$media/wheel/com.b.JPG"), rig.store.art("com.b", ArtSlot.WHEEL))
        assertTrue(rig.store.delete("com.a", ArtSlot.WHEEL))
        assertEquals(listOf("com.b.JPG", "readme.txt"), rig.fs.childNames("$media/wheel"))
    }

    @Test fun withoutAHomeThePrivateStoreIsUsed() = runTest {
        val rig = Rig(homeRef = null)
        rig.store.load()
        assertNotNull(rig.store.write(app, ArtSlot.SCREENSHOT, png, hero = true))
        assertContentEquals(png, rig.private.pics["com.example.game" to ArtSlot.SCREENSHOT])
        assertEquals(ContentRef("file:///private/com.example.game.screenshot"), rig.store.art(app, ArtSlot.SCREENSHOT))
        assertTrue(rig.store.heroShot(app))
        assertTrue(rig.store.writeInfo(app, "{}"))
        assertEquals("{}", rig.private.infos["com.example.game"])
        assertEquals(listOf("Game Boy (GB)"), rig.fs.childNames("Home/Roms"))
        // A home that turns up later takes them in.
        rig.homeRef = ContentRef("Home")
        rig.store.load()
        assertTrue(rig.private.pics.isEmpty())
        assertTrue(rig.store.heroShot(app))
        assertNotNull(rig.fs.bytesAt("$media/screenshot/com.example.game.png"))
        assertEquals("{}", rig.fs.textAt("$media/info/com.example.game.json"))
    }

    @Test fun migrationMovesEveryPrivateFileAndIsIdempotent() = runTest {
        val rig = Rig()
        val p = rig.private
        p.pics["com.a" to ArtSlot.SCREENSHOT] = png; p.heroes += "com.a"
        p.pics["com.a" to ArtSlot.SQUARE] = webp    // WebP bytes that were kept in a .png
        p.pics["com.a" to ArtSlot.BOX_2D] = png
        p.pics["com.b" to ArtSlot.PORTRAIT] = png
        p.infos["com.a"] = """{"ssId":"7"}"""
        rig.store.load()
        assertContentEquals(png, rig.fs.bytesAt("$media/screenshot/com.a.png"))
        assertContentEquals(webp, rig.fs.bytesAt("$media/square/com.a.webp"))
        assertNotNull(rig.fs.bytesAt("$media/boxart2d/com.a.png"))
        assertNotNull(rig.fs.bytesAt("$media/portrait/com.b.png"))
        assertEquals("""{"ssId":"7"}""", rig.fs.textAt("$media/info/com.a.json"))
        assertTrue(rig.store.heroShot("com.a"))
        assertNotNull(rig.store.art("com.a", ArtSlot.SQUARE))
        assertTrue(p.pics.isEmpty()); assertTrue(p.infos.isEmpty())
        assertEquals(1, p.tidied)
        val writes = rig.fs.written.size
        rig.store.load(fresh = true)
        assertEquals(writes, rig.fs.written.size)   // nothing left to move
    }

    @Test fun aFailedMoveKeepsThePrivateFileForTheNextStart() = runTest {
        val rig = Rig()
        val p = rig.private
        p.pics["com.a" to ArtSlot.WHEEL] = png
        p.pics["com.a" to ArtSlot.SQUARE] = png
        p.failRead += "com.a" to ArtSlot.WHEEL
        rig.fs.readOnlyPaths += "$media/square"
        rig.store.load()
        assertTrue(("com.a" to ArtSlot.WHEEL) in p.pics)
        assertTrue(("com.a" to ArtSlot.SQUARE) in p.pics)
        p.failRead.clear(); rig.fs.readOnlyPaths.clear()
        rig.store.load(fresh = true)
        assertTrue(p.pics.isEmpty())
        assertNotNull(rig.store.art("com.a", ArtSlot.WHEEL))
        assertNotNull(rig.store.art("com.a", ArtSlot.SQUARE))
    }

    @Test fun aNewerFileInTheHomeIsNeverOverwritten() = runTest {
        val fs = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"), "Home/Roms" to listOf("Android (ANDROID)"), "Home/Roms/Android (ANDROID)" to listOf(".media"),
                media to listOf("wheel", "square", "info"), "$media/wheel" to listOf("com.a.png"), "$media/square" to listOf("com.a.png"),
                "$media/info" to listOf("com.a.json"),
            ),
            texts = mapOf("$media/info/com.a.json" to "home"),
            bytes = mapOf("$media/wheel/com.a.png" to png2, "$media/square/com.a.png" to png2),
        )
        fs.stamps["$media/wheel/com.a.png"] = 500
        fs.stamps["$media/square/com.a.png"] = 100
        fs.stamps["$media/info/com.a.json"] = 500
        val rig = Rig(fs)
        val p = rig.private
        p.pics["com.a" to ArtSlot.WHEEL] = png; p.stamps["com.a" to ArtSlot.WHEEL] = 300     // older than the home's
        p.pics["com.a" to ArtSlot.SQUARE] = webp; p.stamps["com.a" to ArtSlot.SQUARE] = 300  // newer than the home's
        p.infos["com.a"] = "private"; p.stamps["com.a" to null] = 300
        rig.store.load()
        assertContentEquals(png2, fs.bytesAt("$media/wheel/com.a.png"))
        assertEquals(listOf("com.a.webp"), fs.childNames("$media/square"))
        assertEquals("home", fs.textAt("$media/info/com.a.json"))
        assertTrue(p.pics.isEmpty()); assertTrue(p.infos.isEmpty())
    }

    @Test fun aFailedPrivateDeleteIsRetriedWithoutWritingAgain() = runTest {
        val rig = Rig()
        val p = rig.private
        p.pics["com.a" to ArtSlot.WHEEL] = png
        p.failDelete += "com.a" to ArtSlot.WHEEL
        rig.fs.now = 10
        rig.store.load()
        assertNotNull(rig.fs.bytesAt("$media/wheel/com.a.png"))
        assertTrue(("com.a" to ArtSlot.WHEEL) in p.pics)
        p.failDelete.clear()
        val writes = rig.fs.written.size
        rig.store.load(fresh = true)
        assertTrue(p.pics.isEmpty())
        assertEquals(writes, rig.fs.written.size)   // the home's copy is as new: kept
    }

    @Test fun aLoadIsReusedUntilTheHomeChangesOrAFreshOneIsAsked() = runTest {
        val rig = Rig()
        rig.store.load()
        rig.fs.listings = 0
        rig.store.load()
        rig.store.write(app, ArtSlot.WHEEL, png)
        rig.store.load()
        assertEquals(0, rig.fs.listings)
        rig.store.load(fresh = true)
        assertTrue(rig.fs.listings > 0)
    }

    @Test fun resetDeletesOnlyThePicturesTheAppWrote() = runTest {
        val rig = Rig(handPlacedHome())
        rig.store.load()
        for (slot in AndroidArtStore.STORED) {
            assertNotNull(rig.store.art("com.h", slot))
            assertFalse(rig.store.appWritten("com.h", slot))
            assertNotNull(rig.store.write("com.a/.Main", slot, png))
            assertTrue(rig.store.appWritten("com.a/.Main", slot))
        }
        assertEquals(AndroidArtStore.STORED.size, rig.store.deleteAll())
        for (slot in AndroidArtStore.STORED) {
            assertEquals(listOf("com.h.png"), rig.fs.childNames("$media/${slot.folder}"), slot.name)
            assertNotNull(rig.store.art("com.h", slot))
            assertNull(rig.store.art("com.a", slot))
        }
    }

    @Test fun theWrittenLogOutlivesTheProcessAndFollowsDeletes() = runTest {
        val rig = Rig()
        rig.store.write(app, ArtSlot.SQUARE, png)
        rig.store.write(app, ArtSlot.WHEEL, png)
        rig.store.write(app, ArtSlot.SQUARE, webp)   // the .png it replaced leaves the log
        val again = HomeAndroidArt(rig.fs, { ContentRef("Home") }, FakePrivate(), rig.logFiles).apply { load() }
        assertTrue(again.appWritten(app, ArtSlot.SQUARE))
        assertTrue(again.appWritten(app, ArtSlot.WHEEL))
        assertTrue(again.delete(app, ArtSlot.WHEEL))
        assertEquals(1, again.deleteAll())
        assertTrue(rig.logFiles.files[HomeAndroidArt.LOG_FILE].orEmpty().isBlank())
    }

    @Test fun aHandPlacedPictureIsReplacedByAWriteAndThenTheApps() = runTest {
        val rig = Rig(handPlacedHome())
        rig.store.load()
        rig.store.write("com.h", ArtSlot.SQUARE, webp)   // Change art's pick over the user's picture
        assertTrue(rig.store.appWritten("com.h", ArtSlot.SQUARE))
        assertEquals(1, rig.store.deleteAll())
        assertNull(rig.fs.childNames("$media/square"))
    }

    @Test fun aRewriteKeepsAPictureWhoseItWasAndHomePicturesListsBoth() = runTest {
        val rig = Rig(handPlacedHome())
        rig.store.load()
        rig.store.write("com.a", ArtSlot.SQUARE, png)
        assertEquals(
            setOf("com.a" to "Roms/Android (ANDROID)/.media/square/com.a.png", "com.h" to "Roms/Android (ANDROID)/.media/square/com.h.png"),
            rig.store.homePictures(ArtSlot.SQUARE).map { it.appId to it.path }.toSet(),
        )
        assertNotNull(rig.store.rewrite("com.h", ArtSlot.SQUARE, webp))
        assertNotNull(rig.store.rewrite("com.a", ArtSlot.SQUARE, webp))
        assertEquals(listOf("com.h.webp", "com.a.webp"), rig.fs.childNames("$media/square"))
        assertFalse(rig.store.appWritten("com.h", ArtSlot.SQUARE))   // still the user's: Reset keeps it
        assertTrue(rig.store.appWritten("com.a", ArtSlot.SQUARE))
        assertEquals(1, rig.store.deleteAll())
        assertEquals(listOf("com.h.webp"), rig.fs.childNames("$media/square"))
    }

    @Test fun movedInFilesCountAsTheApps() = runTest {
        val rig = Rig()
        rig.private.pics["com.a" to ArtSlot.WHEEL] = png
        rig.private.pics["com.a" to ArtSlot.SCREENSHOT] = png; rig.private.heroes += "com.a"
        rig.store.load()
        assertTrue(rig.store.appWritten("com.a", ArtSlot.WHEEL))
        assertEquals(2, rig.store.deleteAll())
        assertNull(rig.fs.childNames("Home/Roms/Android (ANDROID)"))   // the hero mark went with its screenshot
    }

    @Test fun withoutAHomeEveryStoredPictureIsTheApps() = runTest {
        val rig = Rig(homeRef = null)
        rig.store.write(app, ArtSlot.WHEEL, png)
        assertTrue(rig.store.appWritten(app, ArtSlot.WHEEL))
    }

    @Test fun aFileReadTwoWaysIsMovedUnderBothBeforeItIsDeleted() = runTest {
        val rig = Rig()
        val p = rig.private
        // `com.foo.wheel.png`: com.foo's wheel, or the screenshot of an app named com.foo.wheel.
        p.pics["com.foo" to ArtSlot.WHEEL] = png; p.pics["com.foo.wheel" to ArtSlot.SCREENSHOT] = png
        p.sharedFile["com.foo" to ArtSlot.WHEEL] = "com.foo.wheel.png"; p.sharedFile["com.foo.wheel" to ArtSlot.SCREENSHOT] = "com.foo.wheel.png"
        p.failRead += "com.foo.wheel" to ArtSlot.SCREENSHOT
        rig.store.load()
        assertNotNull(rig.fs.bytesAt("$media/wheel/com.foo.png"))
        assertTrue(("com.foo.wheel" to ArtSlot.SCREENSHOT) in p.pics)   // not moved yet: the file stays
        p.failRead.clear()
        rig.store.load(fresh = true)
        assertContentEquals(png, rig.fs.bytesAt("$media/screenshot/com.foo.wheel.png"))
        assertTrue(p.pics.isEmpty())
    }

    @Test fun aWriteNeverDeletesACaseVariantOfItsOwnName() = runTest {
        // On case-insensitive storage `com.h.WEBP` is the very file the write just made.
        val fs = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Android (ANDROID)"), "Home/Roms/Android (ANDROID)" to listOf(".media"),
                media to listOf("square"), "$media/square" to listOf("com.h.WEBP")),
            bytes = mapOf("$media/square/com.h.WEBP" to webp),
        )
        val rig = Rig(fs)
        rig.store.load()
        assertNotNull(rig.store.write("com.h", ArtSlot.SQUARE, webp))
        assertNotNull(fs.bytesAt("$media/square/com.h.WEBP"))
    }

    @Test fun aKindsResetDeletesOnlyTheAppsFilesWhateverIsShown() = runTest {
        val rig = Rig()
        rig.store.load()
        rig.store.write("com.a", ArtSlot.LANDSCAPE, png)                                 // the app's
        rig.fs.writeBytes(ContentRef("$media/landscape"), "com.a.jpg", jpeg)              // then the user's beside it
        rig.store.load(fresh = true)
        assertEquals(1, rig.store.deleteWritten("com.a", ArtSlot.LANDSCAPE))
        assertEquals(listOf("com.a.jpg"), rig.fs.childNames("$media/landscape"))
        assertNotNull(rig.store.art("com.a", ArtSlot.LANDSCAPE))
        // The user's .png is shown before the app's .webp: the app's still goes.
        val fs = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Android (ANDROID)"), "Home/Roms/Android (ANDROID)" to listOf(".media"),
                media to listOf("square"), "$media/square" to listOf("com.h.png", "com.h.webp")),
            bytes = mapOf("$media/square/com.h.png" to png, "$media/square/com.h.webp" to webp),
        )
        val logFiles = MemoryPrivateFiles().apply { files[HomeAndroidArt.LOG_FILE] = "Roms/Android (ANDROID)/.media/square/com.h.webp\n" }
        val other = Rig(fs, logFiles = logFiles)
        other.store.load()
        assertEquals(1, other.store.deleteWritten("com.h", ArtSlot.SQUARE))
        assertEquals(listOf("com.h.png"), fs.childNames("$media/square"))
        assertEquals(0, other.store.deleteWritten("com.h", ArtSlot.SQUARE))
    }

    @Test fun homePicturesLeaveOutAPictureWithAnotherNonWebpFileOfItsName() = runTest {
        val rig = Rig(handPlacedHome())
        rig.fs.writeBytes(ContentRef("$media/square"), "com.h.jpg", jpeg)   // shown once the .png became WebP
        rig.store.load()
        assertTrue(rig.store.homePictures(ArtSlot.SQUARE).isEmpty())
        assertEquals(listOf("com.h"), rig.store.homePictures(ArtSlot.WHEEL).map { it.appId })
    }
}
