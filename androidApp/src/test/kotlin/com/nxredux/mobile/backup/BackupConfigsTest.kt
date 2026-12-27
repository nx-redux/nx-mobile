package com.nxredux.mobile.backup

import com.nxredux.mobile.writeFile
import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BackupConfigsTest {
    private lateinit var tmp: File
    private lateinit var root: File
    private lateinit var staging: File

    @Before
    fun setUp() {
        tmp = createTempDirectory().toFile()
        root = File(tmp, "root").apply { mkdirs() }
        staging = File(tmp, "staging")
    }

    @After
    fun tearDown() {
        tmp.deleteRecursively()
    }

    private fun android(path: String) = File(root, ".userdata/android/$path")

    private fun write(f: File, text: String = "x") = writeFile(f.parentFile!!, f.name, text)

    private fun relFiles(dir: File): Set<String> =
        dir.walkTopDown().filter { it.isFile }.map { it.relativeTo(dir).path }.toSet()

    @Test
    fun stage_copies_only_direct_cfg_of_core_folders() {
        write(android("GBA-mgba/minarch.cfg"))
        write(android("GBA-mgba/Game.gba.cfg"))
        write(android("GBA-mgba/sub/x.cfg"))
        write(android("GBA-mgba/state.png"))
        write(android("ra/login.cfg"))
        write(android("sidecars/a.cfg"))
        write(android("hidden.txt"))

        assertEquals(2, BackupConfigs.stage(root, staging))
        assertEquals(setOf("GBA-mgba/minarch.cfg", "GBA-mgba/Game.gba.cfg"), relFiles(staging))
    }

    @Test
    fun stage_keeps_modification_time() {
        write(android("GBA-mgba/minarch.cfg")).setLastModified(1_600_000_000_000)

        BackupConfigs.stage(root, staging)

        assertEquals(1_600_000_000_000, File(staging, "GBA-mgba/minarch.cfg").lastModified())
    }

    @Test
    fun stage_clears_previous_staging() {
        write(File(staging, "NDS-melondsds/old.cfg"))

        BackupConfigs.stage(root, staging)

        assertTrue(!File(staging, "NDS-melondsds/old.cfg").exists())
    }

    @Test
    fun stage_without_userdata_stages_nothing() {
        assertEquals(0, BackupConfigs.stage(root, staging))
        assertTrue(staging.isDirectory)
        assertEquals(0, staging.list()!!.size)
    }

    @Test
    fun putBack_fills_missing_and_keeps_existing() {
        write(File(staging, "GBA-mgba/a.cfg"), "restored")
        write(File(staging, "GBA-mgba/b.cfg"), "restored").setLastModified(1_600_000_000_000)
        write(android("GBA-mgba/a.cfg"), "mine")

        assertEquals(1, BackupConfigs.putBack(staging, root))
        assertEquals("mine", android("GBA-mgba/a.cfg").readText())
        assertEquals("restored", android("GBA-mgba/b.cfg").readText())
        assertEquals(1_600_000_000_000, android("GBA-mgba/b.cfg").lastModified())
    }

    @Test
    fun putBack_leaves_no_temp_files_behind() {
        write(File(staging, "GBA-mgba/minarch.cfg"), "a")

        assertEquals(1, BackupConfigs.putBack(staging, root))
        assertEquals(setOf("minarch.cfg"), android("GBA-mgba").list()!!.toSet())
        assertEquals("a", android("GBA-mgba/minarch.cfg").readText())
    }

    // An older backup's two folders that are one now: the newer file, as the move of a data root keeps it.
    @Test
    fun put_back_of_two_old_folders_that_are_one_now_takes_the_newer_file() {
        writeFile(staging, "MGBA-mgba/minarch.cfg", "newer", mtime = 1_700_000_100_000)
        writeFile(staging, "GBA-mgba/minarch.cfg", "older", mtime = 1_700_000_000_000)

        assertEquals(1, BackupConfigs.putBack(staging, root))
        assertEquals("newer", android("GBA-mgba/minarch.cfg").readText())
    }

    @Test
    fun put_back_of_an_older_backup_lands_under_todays_folder_names() {
        write(File(staging, "MGBA-mgba/minarch.cfg"), "mgba")
        write(File(staging, "GPGX_SMS-genesis_plus_gx/Alex Kidd.sms.cfg"), "alex")
        write(File(staging, "GBA-gpsp/minarch.cfg"), "gpsp")
        write(android("GBA-gpsp/minarch.cfg"), "mine")

        assertEquals(2, BackupConfigs.putBack(staging, root))

        assertEquals(
            setOf("GBA-mgba/minarch.cfg", "SMS-genesis_plus_gx/Alex Kidd.sms.cfg", "GBA-gpsp/minarch.cfg"),
            relFiles(File(root, ".userdata/android")),
        )
        assertEquals("mgba", android("GBA-mgba/minarch.cfg").readText())
        assertEquals("mine", android("GBA-gpsp/minarch.cfg").readText())
    }
}
