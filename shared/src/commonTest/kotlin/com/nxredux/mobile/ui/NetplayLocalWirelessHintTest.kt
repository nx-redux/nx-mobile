package com.nxredux.mobile.ui

import com.nxredux.mobile.netplay.FakeNetplayPlatform
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.netplay.usb.FakeUsbCable
import com.nxredux.mobile.netplay.usb.NetplayLink
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class NetplayLocalWirelessHintTest {
    private val note = NetplayText.localWirelessHint("Game Settings → Multiplayer")
    private val mario = netplayEntry("NDS", "New Super Mario Bros. (USA).nds")

    private fun hint(c: NetplayController) = assertIs<NetplayPage.Role>(c.page.value).hint

    @Test fun a_ds_3ds_and_psp_game_carry_the_note_at_once() = runTest {
        val c = netplayController(FakeNetplayPlatform())
        listOf(mario, netplayEntry("3DS", "Zelda (USA).3ds"), netplayEntry("PSP", "Monster Hunter (USA).iso")).forEach {
            c.open(it)
            assertEquals(note, hint(c), it.system.tag)
            assertEquals(listOf(NetplayRoleRow.HOST, NetplayRoleRow.JOIN), assertIs<NetplayPage.Role>(c.page.value).rows)   // not a row the pad stops on
        }
    }

    @Test fun a_gba_or_wii_game_does_not() = runTest {
        val c = netplayController(FakeNetplayPlatform())
        c.open(netplayEntry("GBA", "Pokemon Ruby (USA).gba")); runCurrent()
        assertNull(hint(c))
        c.open(netplayEntry("WII", "Mario Kart Wii (USA).wbfs"))
        assertNull(hint(c))
    }

    @Test fun the_note_stays_on_another_connection_tab_and_back_from_hosting() = runTest {
        val c = netplayController(FakeNetplayPlatform().apply { usbCable = FakeUsbCable() })
        c.open(mario)
        c.pickConnection(NetplayLink.USB)
        assertEquals(NetplayLink.USB, assertIs<NetplayPage.Role>(c.page.value).connection)
        assertEquals(note, hint(c))
        c.pickConnection(NetplayLink.WIFI)
        c.select(assertIs<NetplayPage.Role>(c.page.value).rows.indexOf(NetplayRoleRow.HOST))
        c.onButton(NxButton.A); runCurrent()
        assertIs<NetplayPage.Hosting>(c.page.value)
        c.onButton(NxButton.B); runCurrent()
        assertEquals(note, hint(c))
    }
}
