package com.nxredux.mobile.netplay

import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.options.PspOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LocalWirelessHintTest {
    private val off = "Or use the game's own multiplayer: turn on Local Wireless in Game Settings → Multiplayer first."
    private val on = "Or use the game's own multiplayer: Local Wireless is on."

    @Test fun the_local_wireless_key_follows_the_consoles_own_rows() {
        assertEquals(NdsOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor("NDS"))
        assertEquals(N3dsOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor("3DS"))
        assertEquals(PspOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor("PSP"))
        listOf("GBA", "WII", "FC", "WIIU", "NOPE").forEach { assertNull(LocalWirelessHint.keyFor(it), it) }
    }

    @Test fun the_wording_names_the_path_only_while_off() {
        assertEquals(off, NetplayText.localWirelessHint("Game Settings → Multiplayer", on = false))
        assertEquals(on, NetplayText.localWirelessHint("Game Settings → Multiplayer", on = true))
    }

    @Test fun every_console_with_the_row_says_so_and_the_setting_picks_the_wording() {
        assertEquals(off, LocalWirelessHint.text("NDS", NdsOptions.LOCAL_WIRELESS_OFF))
        assertEquals(off, LocalWirelessHint.text("3DS", N3dsOptions.LOCAL_WIRELESS_OFF))
        assertEquals(off, LocalWirelessHint.text("PSP", PspOptions.LOCAL_WIRELESS_OFF))
        assertEquals(on, LocalWirelessHint.text("NDS", NdsOptions.LOCAL_WIRELESS_ON))
        assertEquals(on, LocalWirelessHint.text("3DS", N3dsOptions.LOCAL_WIRELESS_ON))
        assertEquals(on, LocalWirelessHint.text("PSP", PspOptions.LOCAL_WIRELESS_ON))
        assertEquals(off, LocalWirelessHint.text("NDS", null))   // unread: the default, off
        assertNull(LocalWirelessHint.text("GBA", "off"))
        assertNull(LocalWirelessHint.text("WIIU", "on"))
    }

    @Test fun the_tag_is_read_as_game_settings_reads_it() {
        assertEquals(NdsOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor(" nds "))
        assertEquals(N3dsOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor("3ds"))
        assertEquals(PspOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor("psp"))
    }

    // The note compares every console's value with the DS's "on".
    @Test fun the_three_rows_share_their_on_value() {
        assertEquals(NdsOptions.LOCAL_WIRELESS_ON, N3dsOptions.LOCAL_WIRELESS_ON)
        assertEquals(NdsOptions.LOCAL_WIRELESS_ON, PspOptions.LOCAL_WIRELESS_ON)
    }
}
