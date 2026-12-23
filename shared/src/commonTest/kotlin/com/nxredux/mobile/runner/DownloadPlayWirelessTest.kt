package com.nxredux.mobile.runner

import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.NdsOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DownloadPlayWirelessTest {
    private val ds = mapOf(NdsOptions.LOCAL_WIRELESS to NdsOptions.LOCAL_WIRELESS_OFF, "nx_other" to "a")
    private val n3ds = mapOf(N3dsOptions.LOCAL_WIRELESS to N3dsOptions.LOCAL_WIRELESS_OFF, "nx_other" to "a")

    @Test fun a_row_runs_with_wireless_on_whatever_the_console_stored() {
        assertTrue(NdsOptions.localWireless(DownloadPlayWireless.on(ds, n3ds = false)))
        assertTrue(N3dsOptions.localWireless(DownloadPlayWireless.on(n3ds, n3ds = true)))
        assertTrue(NdsOptions.localWireless(DownloadPlayWireless.on(emptyMap(), n3ds = false)))
        assertEquals("a", DownloadPlayWireless.on(ds, n3ds = false)["nx_other"])
    }

    @Test fun a_save_from_a_row_leaves_the_stored_setting_alone() {
        assertEquals(mapOf("nx_other" to "a"), DownloadPlayWireless.toSave(DownloadPlayWireless.on(ds, n3ds = false), n3ds = false))
        assertEquals(mapOf("nx_other" to "a"), DownloadPlayWireless.toSave(DownloadPlayWireless.on(n3ds, n3ds = true), n3ds = true))
    }

    @Test fun restored_options_keep_the_link_as_it_runs() {
        assertTrue(NdsOptions.localWireless(DownloadPlayWireless.restored(ds, now = DownloadPlayWireless.on(ds, n3ds = false), n3ds = false)))
        // Disconnected meanwhile: a restore does not join again.
        assertFalse(N3dsOptions.localWireless(DownloadPlayWireless.restored(n3ds + (N3dsOptions.LOCAL_WIRELESS to N3dsOptions.LOCAL_WIRELESS_ON), now = n3ds, n3ds = true)))
    }
}
