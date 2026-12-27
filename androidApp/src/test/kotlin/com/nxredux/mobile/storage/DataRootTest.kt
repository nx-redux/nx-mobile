package com.nxredux.mobile.storage

import com.nxredux.mobile.runner.ContentRef
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DataRootTest {
    private val base = Files.createTempDirectory("dataroot").toFile()
    private val home = File(base, "home").apply { mkdirs() }
    private val media = File(base, "media").apply { mkdirs() }

    @After fun cleanUp() { base.deleteRecursively() }

    // Older versions kept a clashing save aside as `<name>.bak-<yyyyMMdd-HHmmss>`; those files are still in homes.
    @Test fun aBackupNameIsNoSaveCandidate() {
        val backup = Regex("""\.bak-\d{8}-\d{6}(-\d+)?$""")
        val samples = listOf(NxPaths("GBA", "mgba", "Pokemon (USA).gba"), NxPaths("PS", "swanstation", "FF7.chd", innerFileName = "FF7.bin"))
        for (paths in samples) {
            val names = paths.saveRamCandidates() + ((0 until NxPaths.SLOT_COUNT) + NxPaths.AUTO_SLOT).flatMap { paths.stateCandidates(it) }
            assertTrue(names.isNotEmpty())
            names.forEach { assertFalse(it, backup.containsMatchIn(it)) }
        }
        assertTrue(backup.containsMatchIn("Saves/GBA/x.srm.bak-20261227-120000-2"))
    }

    // The root choice

    private val fileHome = FileRefs.of(home.path)
    private val mediaRef = FileRefs.of(media.path)

    @Test fun aPlainHomeFolderIsTheRootElseTheMediaHome() {
        assertEquals(home, DataRoot.resolve(fileHome, media))
        assertEquals(media, DataRoot.resolve(mediaRef, media))
        assertEquals(media, DataRoot.resolve(null, media))
        assertEquals(media, DataRoot.resolve(ContentRef("content://tree/primary%3AGames"), media))   // a picker home: its files have no path
    }

    @Test fun theRootFollowsAnAccessChange() {
        // What DataRoot.of answers as All files access comes and goes (AndroidHomeLocator's choice).
        fun root(granted: Boolean) =
            DataRoot.resolve(HomeChoice.effective(fileHome, granted, { File(FileRefs.path(it)).isDirectory }, mediaRef), media)
        assertEquals(home, root(granted = true))
        assertEquals(media, root(granted = false))
        assertEquals(home, root(granted = true))
    }

    // The media home

    @Test fun mediaHomeHasItsSkeleton() {
        MediaHome.ensure(media)
        listOf("Roms", "Bios", "Collections", "Saves").forEach { assertTrue(it, File(media, it).isDirectory) }
        val nomedia = File(media, ".nomedia")
        assertTrue(nomedia.isFile)
        assertEquals(0L, nomedia.length())
        assertNull(File(media, "Saves").list()?.firstOrNull())
    }
}
