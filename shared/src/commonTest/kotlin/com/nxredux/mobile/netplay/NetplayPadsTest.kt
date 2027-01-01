package com.nxredux.mobile.netplay

import com.nxredux.mobile.runner.SegaPad
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class NetplayPadsTest {
    private val pico = "picodrive"
    private val gpgx = "genesis_plus_gx"
    private val threeButtons = mapOf(0 to 257, 1 to 257)   // RETRO_DEVICE_SUBCLASS(JOYPAD, 0): picodrive's 3-button pad

    @Test fun picodrive_gets_the_three_button_pad_on_every_sega_tag() {
        for (tag in listOf("MD", "SEGACD", "32X", "SMS", "GG", "SG1000", "GPGX")) {
            val pad = assertNotNull(NetplayPads.forSession(tag, pico), tag)
            assertEquals(threeButtons, pad.ports, tag)
            assertEquals(SegaPad.THREE, pad.pad, tag)
        }
    }

    @Test fun genesis_plus_gx_gets_minarchs_joypad_on_ports_0_and_1() {
        for (tag in listOf("GPGX", "MD", "SEGACD", "SMS", "GG", "SG1000")) {
            val pad = assertNotNull(NetplayPads.forSession(tag, gpgx), tag)
            assertEquals(mapOf(0 to 1, 1 to 1), pad.ports, tag)   // RETRO_DEVICE_JOYPAD: the core's auto pad
            assertNull(pad.pad, tag)                               // the cart header decides, as the core does
        }
    }

    @Test fun a_host_pad_hands_the_mega_drive_tags_to_the_controller_type_path() {
        for (tag in listOf("MD", "SEGACD", "32X", "GPGX")) {
            for (pad in listOf("3", "6", "auto")) assertNull(NetplayPads.forSession(tag, pico, pad), "$tag/$pad")
            for (pad in listOf("3", "6")) assertNull(NetplayPads.forSession(tag, gpgx, pad), "$tag/$pad")
        }
        // genesis_plus_gx on Auto keeps the joypad on ports 0-1, as without a host pad
        assertEquals(mapOf(0 to 1, 1 to 1), assertNotNull(NetplayPads.forSession("MD", gpgx, "auto")).ports)
    }

    @Test fun a_host_pad_does_not_touch_the_8_bit_tags_or_n64() {
        for (tag in listOf("SMS", "GG", "SG1000")) assertEquals(threeButtons, assertNotNull(NetplayPads.forSession(tag, pico, "6")).ports, tag)
        assertNotNull(NetplayPads.forSession("N64", "mupen64plus_next", "6"))
    }

    @Test fun every_sega_netplay_pair_is_in_the_table() {
        for (tag in listOf("MD", "SEGACD", "32X", "SMS", "GG", "SG1000", "GPGX")) {
            NetplayCores.offered(tag).forEach { assertNotNull(NetplayPads.forSession(tag, it), "$tag/$it") }
        }
    }

    @Test fun each_playstation_core_gets_its_own_dualshock_id() {
        for (tag in listOf("PS", "PSX")) {
            assertEquals(mapOf(0 to 517, 1 to 517), assertNotNull(NetplayPads.forSession(tag, "pcsx_rearmed"), tag).ports, tag)
            assertEquals(mapOf(0 to 261, 1 to 261), assertNotNull(NetplayPads.forSession(tag, "swanstation"), tag).ports, tag)
        }
    }

    @Test fun tags_on_the_standard_pad_force_nothing() {
        for (tag in listOf("SFC", "SUPA", "FC", "FDS", "FBN")) {
            NetplayCores.offered(tag).forEach { assertNull(NetplayPads.forSession(tag, it), "$tag/$it") }
        }
        assertNull(NetplayPads.forSession("32X", gpgx))   // not a netplay pair
        assertNull(NetplayPads.forSession("MD", null))
    }

    @Test fun the_tag_is_case_insensitive() {
        assertEquals(NetplayPads.forSession("MD", pico), NetplayPads.forSession(" md ", pico))
    }
}
