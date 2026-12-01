package com.nxredux.mobile.ui

import com.nxredux.mobile.netplay.FakeNetplayPlatform
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.options.EmulatorSettings
import com.nxredux.mobile.runner.CoreRegistry
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

    /** The sheet reading the files the way Game Settings does: the game's own, else the console's, else the default. */
    private fun TestScope.controller(configs: MemoryConfigs, reads: MutableList<String> = ArrayList()): NetplayController {
        val work = StandardTestDispatcher(testScheduler)
        return NetplayController(backgroundScope, FakeNetplayPlatform(), { _, _ -> }, work = work, localWirelessValue = { e, key ->
            reads += key
            val d = e.system.core ?: CoreRegistry.forTag(e.system.tag)!!
            val (console, game) = configs.read(e.system.tag, d.id, e.game.fileName)
            EmulatorSettings.value(e.system.tag, d, d.defaultOptions, console, game, key)
        })
    }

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
}
