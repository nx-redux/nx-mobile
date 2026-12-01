package com.nxredux.mobile.netplay

import com.nxredux.mobile.options.N3dsOptions
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.options.PspOptions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LocalWirelessHintTest {
    private val note = "Or use the game's own multiplayer: turn on Local Wireless in Game Settings → Multiplayer first."

    @Test fun the_local_wireless_key_follows_the_consoles_own_rows() {
        assertEquals(NdsOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor("NDS"))
        assertEquals(N3dsOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor("3DS"))
        assertEquals(PspOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor("PSP"))
        listOf("GBA", "WII", "FC", "WIIU", "NOPE").forEach { assertNull(LocalWirelessHint.keyFor(it), it) }
    }

    @Test fun the_tag_is_read_as_game_settings_reads_it() {
        assertEquals(NdsOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor(" nds "))
        assertEquals(N3dsOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor("3ds"))
        assertEquals(PspOptions.LOCAL_WIRELESS, LocalWirelessHint.keyFor("psp"))
    }

    @Test fun the_wording_names_the_path() {
        assertEquals(note, NetplayText.localWirelessHint("Game Settings → Multiplayer"))
    }

    @Test fun every_console_with_the_row_says_so_and_no_other() {
        listOf("NDS", "3DS", "PSP").forEach { assertEquals(note, LocalWirelessHint.text(it), it) }
        listOf("GBA", "WII", "WIIU").forEach { assertNull(LocalWirelessHint.text(it), it) }
    }
}
