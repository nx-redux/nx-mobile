package com.nxredux.mobile.netplay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NetplayDiscoveryTest {
    private val v2 = NetplayWire.encodeDiscovery("Tetris (World)")

    @Test fun v2_wizard_packet_is_a_host() {
        assertEquals(FoundHost("10.0.0.2", "Tetris (World)"), NetplayDiscovery.accept(v2, v2.size, "10.0.0.2", "10.0.0.3"))
    }

    @Test fun own_ip_is_skipped() {
        assertNull(NetplayDiscovery.accept(v2, v2.size, "10.0.0.3", "10.0.0.3"))
    }

    @Test fun a_host_on_another_version_is_listed_for_the_hello_to_refuse() {
        val v3 = NetplayWire.encodeDiscovery("Tetris", version = 3)
        assertEquals(FoundHost("10.0.0.2", "Tetris"), NetplayDiscovery.accept(v3, v3.size, "10.0.0.2", null))
    }

    @Test fun other_modes_and_sizes_are_dropped() {
        val mode = v2.copyOf().also { "netarch".encodeToByteArray().copyInto(it, 78); it[85] = 0 }
        assertNull(NetplayDiscovery.accept(mode, mode.size, "10.0.0.2", null))
        assertNull(NetplayDiscovery.accept(v2, 100, "10.0.0.2", null))
    }
}
