package com.nxredux.mobile.ui

import com.nxredux.mobile.netplay.FakeNetplayPlatform
import com.nxredux.mobile.netplay.usb.FakeUsbCable
import com.nxredux.mobile.netplay.usb.NetplayLink
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.options.EmulatorSettings
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.ui.nx.NxButton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class NetplayLocalWirelessHintTest {
    private val where = "Game Settings → Multiplayer"
    private val mario = netplayEntry("NDS", "New Super Mario Bros. (USA).nds")
    private val ruby = netplayEntry("GBA", "Pokemon Ruby (USA).gba")

    private val off = NetplayText.localWirelessHint(where, on = false)
    private val on = NetplayText.localWirelessHint(where, on = true)

    /** The sheet reading the files the way Game Settings does: the game's own, else the console's, else the default. */
    private fun TestScope.controller(configs: MemoryConfigs, reads: MutableList<String> = ArrayList(), platform: FakeNetplayPlatform = FakeNetplayPlatform()): NetplayController =
        controllerReading(platform) { e, key ->
            reads += key
            val d = e.system.core ?: CoreRegistry.forTag(e.system.tag)!!
            val (console, game) = configs.read(e.system.tag, d.id, e.game.fileName)
            EmulatorSettings.value(e.system.tag, d, d.defaultOptions, console, game, key)
        }

    private fun TestScope.controllerReading(platform: FakeNetplayPlatform = FakeNetplayPlatform(), read: suspend (Listed, String) -> String?): NetplayController =
        NetplayController(backgroundScope, platform, { _, _ -> }, work = StandardTestDispatcher(testScheduler), localWirelessValue = read)

    private fun hint(c: NetplayController) = assertIs<NetplayPage.Role>(c.page.value).hint

    @Test fun a_ds_game_says_turn_it_on_while_off() = runTest {
        val c = controller(MemoryConfigs())
        c.open(mario)
        runCurrent()
        val role = assertIs<NetplayPage.Role>(c.page.value)
        assertEquals(NetplayText.localWirelessHint(where, on = false), role.hint)
        assertEquals(listOf(NetplayRoleRow.HOST, NetplayRoleRow.JOIN), role.rows)   // not a row the pad stops on
    }

    @Test fun a_ds_game_with_its_own_value_on_says_just_use_the_game() = runTest {
        val c = controller(MemoryConfigs(mapOf("NDS-melondsds/New Super Mario Bros. (USA).cfg" to "nx_nds_local_wireless = on\n")))
        c.open(mario)
        runCurrent()
        assertEquals(NetplayText.localWirelessHint(where, on = true), assertIs<NetplayPage.Role>(c.page.value).hint)
    }

    @Test fun the_page_shows_only_once_the_value_is_known() = runTest {
        val c = controller(MemoryConfigs())
        c.open(mario)
        assertNull(c.page.value)   // nothing drawn yet, so no paragraph arrives late
        runCurrent()
        assertIs<NetplayPage.Role>(c.page.value)
    }

    @Test fun the_hint_stays_across_the_pages_that_come_back_to_the_role_page() = runTest {
        val c = controller(MemoryConfigs())
        c.open(mario)
        runCurrent()
        c.select(1)
        assertEquals(NetplayText.localWirelessHint(where, on = false), assertIs<NetplayPage.Role>(c.page.value).hint)
    }

    @Test fun a_gba_game_never_does_and_reads_nothing() = runTest {
        val reads = ArrayList<String>()
        val c = controller(MemoryConfigs(), reads)
        c.open(ruby)
        runCurrent()
        assertNull(assertIs<NetplayPage.Role>(c.page.value).hint)
        assertEquals(emptyList(), reads)
    }

    @Test fun a_3ds_and_a_psp_game_read_their_own_rows() = runTest {
        val zelda = netplayEntry("3DS", "Zelda (USA).3ds")
        val monster = netplayEntry("PSP", "Monster Hunter (USA).iso")
        val configs = MemoryConfigs(mapOf("PSP-ppsspp/Monster Hunter (USA).cfg" to "nx_psp_local_wireless = on\n"))
        val c = controller(configs)
        c.open(zelda); runCurrent()
        assertEquals(off, hint(c))
        c.open(monster); runCurrent()
        assertEquals(on, hint(c))
        configs.files["3DS-azahar/minarch.cfg"] = "nx_3ds_local_wireless = on\n"
        c.open(zelda); runCurrent()
        assertEquals(on, hint(c))   // the console's value, with no file of the game's own
    }

    @Test fun a_read_that_never_answers_shows_the_page_at_the_cap_with_the_off_wording() = runTest {
        val c = controllerReading { _, _ -> awaitCancellation() }
        c.open(mario)
        advanceTimeBy(299); runCurrent()
        assertNull(c.page.value)
        advanceTimeBy(2); runCurrent()
        assertEquals(off, hint(c))
    }

    @Test fun an_answer_after_the_cap_changes_nothing() = runTest {
        val answer = CompletableDeferred<String>()
        val c = controllerReading { _, _ -> answer.await() }
        c.open(mario)
        advanceTimeBy(301); runCurrent()
        val shown = c.page.value
        assertEquals(off, hint(c))
        answer.complete("on"); runCurrent()
        assertEquals(shown, c.page.value)
    }

    @Test fun no_value_or_a_failed_read_gives_the_off_wording() = runTest {
        val none = controllerReading { _, _ -> null }
        none.open(mario); runCurrent()
        assertEquals(off, hint(none))
        val failing = controllerReading { _, _ -> error("unreadable") }
        failing.open(mario); runCurrent()
        assertEquals(off, hint(failing))
    }

    @Test fun a_second_game_opened_during_the_first_read_is_the_one_shown() = runTest {
        val first = CompletableDeferred<String>()
        val monster = netplayEntry("PSP", "Monster Hunter (USA).iso")
        val c = controllerReading { e, _ -> if (e === mario) first.await() else "on" }
        c.open(mario)
        c.open(monster); runCurrent()
        first.complete("off"); runCurrent()
        val role = assertIs<NetplayPage.Role>(c.page.value)
        assertEquals("Monster Hunter (USA)", role.title)
        assertEquals(on, role.hint)
    }

    @Test fun the_hint_stays_on_another_connection_tab_and_back_from_hosting() = runTest {
        val c = controller(MemoryConfigs(), platform = FakeNetplayPlatform().apply { usbCable = FakeUsbCable() })
        c.open(mario); runCurrent()
        c.pickConnection(NetplayLink.USB)
        assertEquals(NetplayLink.USB, assertIs<NetplayPage.Role>(c.page.value).connection)
        assertEquals(off, hint(c))
        c.pickConnection(NetplayLink.WIFI)
        c.select(assertIs<NetplayPage.Role>(c.page.value).rows.indexOf(NetplayRoleRow.HOST))
        c.onButton(NxButton.A); runCurrent()
        assertIs<NetplayPage.Hosting>(c.page.value)
        c.onButton(NxButton.B); runCurrent()
        assertEquals(off, hint(c))
    }
}
