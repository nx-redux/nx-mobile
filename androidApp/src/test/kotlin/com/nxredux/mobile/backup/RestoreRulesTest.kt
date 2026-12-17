package com.nxredux.mobile.backup

import com.nxredux.mobile.storage.FileRefs
import java.io.File
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class RestoreRulesTest {
    private val root = File("/data/root")
    private val saf = "content://com.android.externalstorage.documents/tree/primary%3ANXRedux"

    @Test
    fun cleanup_removes_present_per_phone_keys() {
        val c = RestoreRules.cleanup(
            mapOf(
                "game_time_device_id" to "x", "nds_mac_seed" to 1L, "kids_flag_home" to "h",
                "pad_skin" to "s", "ra_token" to "t",
            ),
        )
        assertEquals(setOf("game_time_device_id", "nds_mac_seed", "kids_flag_home"), c.remove)
        assertTrue(c.put.isEmpty())
    }

    @Test
    fun widget_ids_stay_on_their_phone_the_page_setting_does_not() {
        assertTrue("widget_list" in RestoreRules.PER_PHONE_KEYS)
        assertFalse("show_widgets_page" in RestoreRules.PER_PHONE_KEYS)
        assertFalse("lock_widgets" in RestoreRules.PER_PHONE_KEYS)
    }

    @Test
    fun cleanup_drops_saf_home_keeps_file_home() {
        assertTrue("tree_uri" in RestoreRules.cleanup(mapOf("tree_uri" to saf)).remove)
        val file = FileRefs.of("/storage/emulated/0/NXRedux").value
        assertFalse("tree_uri" in RestoreRules.cleanup(mapOf("tree_uri" to file)).remove)
    }

    @Test
    fun cleanup_filters_saf_extra_folders() {
        val c = RestoreRules.cleanup(
            mapOf(
                "extra_folders" to "a\t${FileRefs.of("/storage/emulated/0/Roms2").value}\n\n" +
                    "b\tcontent://x/tree/y\nc\t${FileRefs.of("/sdcard/More").value}",
            ),
        )
        assertEquals(
            "a\t${FileRefs.of("/storage/emulated/0/Roms2").value}\nc\t${FileRefs.of("/sdcard/More").value}",
            c.put["extra_folders"],
        )
    }

    @Test
    fun cleanup_of_old_backup_changes_nothing() {
        assertEquals(Cleanup(emptySet(), emptyMap()), RestoreRules.cleanup(mapOf("pad_skin" to true)))
    }

    @Test
    fun putBackTarget_rules() {
        val file = FileRefs.of("/storage/emulated/0/NXRedux").value
        assertEquals(root, RestoreRules.putBackTarget(null, false, false, root))
        assertEquals(root, RestoreRules.putBackTarget(saf, false, false, root))
        assertEquals(root, RestoreRules.putBackTarget(file, true, true, root))
        assertNull(RestoreRules.putBackTarget(file, false, true, root))
        assertNull(RestoreRules.putBackTarget(file, true, false, root))
    }
}
