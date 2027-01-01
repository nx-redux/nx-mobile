package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.netplay.FakeLan
import com.nxredux.mobile.netplay.FakeNetplayPlatform
import com.nxredux.mobile.netplay.FoundHost
import com.nxredux.mobile.netplay.GameCheck
import com.nxredux.mobile.netplay.NetplayIoException
import com.nxredux.mobile.netplay.NetplayRole
import com.nxredux.mobile.netplay.NetplaySession
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.netplay.PipeChannel
import com.nxredux.mobile.netplay.RejectReason
import com.nxredux.mobile.netplay.WifiInfo
import com.nxredux.mobile.netplay.wizard.FakeHostSaves
import com.nxredux.mobile.netplay.wizard.Hello
import com.nxredux.mobile.netplay.wizard.HelloCodec
import com.nxredux.mobile.netplay.wizard.HostSaves
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class NetplayControllerTest {
    private val esc = "\u001f"

    private val kart = netplayEntry("SFC", "Super Mario Kart (USA).sfc")
    private val sonic = netplayEntry("MD", "Sonic The Hedgehog (USA).md")

    @Test fun role_page_lists_emulators_for_two_core_tags() = runTest {
        val c = netplayController(FakeNetplayPlatform())
        c.open(sonic)
        assertEquals(
            NetplayPage.Role("Sonic The Hedgehog (USA)", listOf("Auto", "PicoDrive", "Genesis Plus GX"), pick = 0, selected = 1, needWifi = false),
            c.page.value,
        )
        c.open(netplayEntry("FC", "Contra (USA).nes"))
        assertNull(assertIs<NetplayPage.Role>(c.page.value).emulators)
    }

    private val ruby = netplayEntry("GBA", "Pokemon Ruby (USA).gba")

    @Test fun gba_shows_the_emulator_row_with_gpsp_and_mgba() = runTest {
        val c = netplayController(FakeNetplayPlatform())
        c.open(ruby); runCurrent()
        val role = assertIs<NetplayPage.Role>(c.page.value)
        assertEquals(listOf("Auto", "gpSP", "mGBA"), role.emulators)
        assertEquals(listOf(NetplayRoleRow.EMULATOR, NetplayRoleRow.HOST, NetplayRoleRow.JOIN), role.rows)
    }

    @Test fun mgba_pinned_over_wifi_is_refused_with_the_cable_only_text() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(ruby); runCurrent()
        c.press(NxButton.UP, NxButton.RIGHT, NxButton.RIGHT, NxButton.DOWN)   // Emulator = mGBA, on Host
        assertEquals(2, assertIs<NetplayPage.Role>(c.page.value).pick)
        c.press(NxButton.A)
        val err = assertIs<NetplayPage.Error>(c.page.value)
        assertEquals("mGBA links this game over the USB cable only.\n\nPick USB Cable, or another emulator.", err.text)
        assertEquals(0, p.adverts.size)
        c.press(NxButton.B)
        assertEquals(2, assertIs<NetplayPage.Role>(c.page.value).pick)                     // back on the Role page, pick kept
        c.press(NxButton.RIGHT, NxButton.A)                                                  // Join Game
        assertEquals(NetplayText.cableOnly("mGBA"), assertIs<NetplayPage.Error>(c.page.value).text)
        assertEquals(0, p.browsing)
    }

    @Test fun gba_on_auto_over_wifi_joins_with_gpsp_and_no_auto() = runTest {
        val (h, cEnd) = PipeChannel.pair()
        val p = FakeNetplayPlatform().apply { connectTo = { cEnd } }
        val c = netplayController(p)
        c.open(ruby); runCurrent()
        c.press(NxButton.RIGHT, NxButton.A)   // Join on Auto over Wi-Fi: mGBA is not a choice for a game without a Wi-Fi mode
        p.found.emit(FoundHost("10.0.0.1", "Pokemon Ruby (USA)")); runCurrent()
        c.press(NxButton.A); runCurrent()
        assertEquals("core=gpsp,tag=GBA,wl=none", HelloCodec.parse(h.readLine(1000))!!.caps)
    }

    @Test fun a_gba_game_is_probed_once_off_the_main_thread_and_its_mode_goes_in_the_caps() = runTest {
        val (h, cEnd) = PipeChannel.pair()
        val p = FakeNetplayPlatform().apply { connectTo = { cEnd }; gbaMode = "rfu" }
        val c = netplayController(p)
        c.open(ruby)
        assertIs<NetplayPage.Progress>(c.page.value)                       // the probe runs on the work context
        runCurrent()
        assertIs<NetplayPage.Role>(c.page.value)
        assertEquals(listOf("Pokemon Ruby (USA).gba"), p.probes)
        c.press(NxButton.RIGHT, NxButton.A)   // Join on Auto over Wi-Fi: with a Wi-Fi mode either core can link
        p.found.emit(FoundHost("10.0.0.1", "Pokemon Ruby (USA)")); runCurrent()
        c.press(NxButton.A); runCurrent()
        assertEquals("core=gpsp,tag=GBA,wl=rfu,auto=1", HelloCodec.parse(h.readLine(1000))!!.caps)
        assertEquals(1, p.probes.size)
    }

    @Test fun mgba_pinned_over_wifi_hosts_a_wifi_mode_game() = runTest {
        val p = FakeNetplayPlatform().apply { gbaMode = "poke" }
        val c = netplayController(p)
        c.open(ruby); runCurrent()
        c.press(NxButton.UP, NxButton.RIGHT, NxButton.RIGHT, NxButton.DOWN, NxButton.A)   // Emulator = mGBA, Host
        runCurrent()
        assertIs<NetplayPage.Hosting>(c.page.value)
        assertEquals(1, p.adverts.size)
    }

    @Test fun host_turns_away_a_game_in_another_link_mode_and_says_so() = runTest {
        val p = FakeNetplayPlatform().apply { gbaMode = "poke" }
        val c = netplayController(p)
        c.open(ruby); runCurrent()
        c.press(NxButton.UP, NxButton.RIGHT, NxButton.RIGHT, NxButton.DOWN, NxButton.A)   // Emulator = mGBA, Host
        runCurrent()
        val (h, cEnd) = PipeChannel.pair()
        p.lan.pending.send(h)
        cEnd.writeLine("HELLO 3 Pokemon${esc}Ruby${esc}(USA) client caps=core=gpsp,tag=GBA,wl=rfu"); cEnd.writeLine("JOIN"); runCurrent()
        assertEquals("REJECT link-mgba.poke.rfu", cEnd.readLine(1000)); runCurrent()
        assertEquals(NetplayText.LINK_TURNED_AWAY, assertIs<NetplayPage.Hosting>(c.page.value).status)
        advanceTimeBy(NetplayController.NOTICE_MS + 1)
        assertEquals(NetplayText.WAITING_PLAYER, assertIs<NetplayPage.Hosting>(c.page.value).status)
    }

    @Test fun only_gba_link_games_are_probed_and_b_during_the_probe_closes() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart)
        assertIs<NetplayPage.Role>(c.page.value)
        assertEquals(emptyList<String>(), p.probes)
        c.open(ruby)
        c.press(NxButton.B)
        assertNull(c.page.value)
        runCurrent()
        assertNull(c.page.value)                                           // a late probe result opens nothing
    }

    @Test fun a_console_folder_game_listed_under_the_default_emulator_offers_that_emulator_tag() = runTest {
        val (h, cEnd) = PipeChannel.pair()
        val p = FakeNetplayPlatform().apply { connectTo = { cEnd } }
        val c = netplayController(p)
        val system = SystemFolder("Sega Genesis", "GPGX", CoreRegistry.forTag("GPGX"), emptyList(), folderName = "Sega Genesis (MD)")
        val game = GameEntry(ContentRef("Home/Roms/Sega Genesis (MD)/Sonic.md"), "Sonic.md", "Sonic", folder = ContentRef("Home/Roms/Sega Genesis (MD)"), sourceId = GamePath.HOME, relativeDir = "Roms/Sega Genesis (MD)")
        c.open(Listed(system, game))
        c.press(NxButton.RIGHT, NxButton.A)
        p.found.emit(FoundHost("10.0.0.1", "Sonic")); runCurrent()
        c.press(NxButton.A); runCurrent()
        assertTrue(HelloCodec.parse(h.readLine(1000))!!.caps.contains("tag=GPGX"))
    }

    @Test fun emulator_row_cycles_with_left_and_right() = runTest {
        val c = netplayController(FakeNetplayPlatform())
        c.open(sonic)
        c.press(NxButton.UP, NxButton.RIGHT)
        assertEquals(1, assertIs<NetplayPage.Role>(c.page.value).pick)
        c.press(NxButton.RIGHT, NxButton.RIGHT)
        assertEquals(0, assertIs<NetplayPage.Role>(c.page.value).pick)   // wraps
        c.press(NxButton.LEFT)
        assertEquals(2, assertIs<NetplayPage.Role>(c.page.value).pick)
        c.press(NxButton.DOWN, NxButton.LEFT)   // on Host Game: LEFT changes nothing
        assertEquals(2, assertIs<NetplayPage.Role>(c.page.value).pick)
    }

    @Test fun no_wifi_shows_need_wifi() = runTest {
        val p = FakeNetplayPlatform(wifiInfo = null)
        val c = netplayController(p)
        c.open(netplayEntry("FC", "Contra (USA).nes"))
        val role = assertIs<NetplayPage.Role>(c.page.value)
        assertTrue(role.needWifi)
        c.press(NxButton.A)   // Host Game
        assertEquals(NetplayText.NEED_WIFI, assertIs<NetplayPage.Error>(c.page.value).text)
        c.press(NxButton.B)
        assertIs<NetplayPage.Role>(c.page.value)
        c.press(NxButton.RIGHT, NxButton.A)   // Join Game
        assertEquals(NetplayText.NEED_WIFI, assertIs<NetplayPage.Error>(c.page.value).text)
        c.press(NxButton.A)
        c.press(NxButton.DOWN, NxButton.A)   // under Host and Join: Wi-Fi settings
        assertEquals(1, p.wifiSettingsOpened)
        assertEquals(0, p.adverts.size)
        p.wifiInfo = WifiInfo("10.0.0.1", "Pixel")   // back from Android's settings, now on Wi-Fi
        c.press(NxButton.UP, NxButton.LEFT, NxButton.A)
        runCurrent()
        assertIs<NetplayPage.Hosting>(c.page.value)
    }

    @Test fun host_and_join_launch_both_sides() = runTest {
        val lan = FakeLan()
        val hostP = FakeNetplayPlatform(lan, WifiInfo("10.0.0.1", "Host Phone"))
        val clientP = FakeNetplayPlatform(lan, WifiInfo("10.0.0.2", "Client Phone"))
        val hostLaunches = NetplayLaunches(); val clientLaunches = NetplayLaunches()
        val host = netplayController(hostP, hostLaunches)
        val client = netplayController(clientP, clientLaunches)

        host.open(kart); host.press(NxButton.A); runCurrent()
        assertEquals(NetplayPage.Hosting("Super Mario Kart (USA)", "Host Phone  10.0.0.1", NetplayText.WAITING_PLAYER), host.page.value)
        assertEquals("Super Mario Kart (USA)", hostP.adverts.single().game)
        assertEquals(listOf(true), hostP.screenOn)

        client.open(kart); client.press(NxButton.RIGHT, NxButton.A); runCurrent()
        assertEquals(NetplayPage.Hosts(emptyList(), 0, searching = true), client.page.value)
        clientP.found.emit(FoundHost("10.0.0.1", "Super Mario Kart (USA)")); runCurrent()
        assertEquals(listOf(FoundHost("10.0.0.1", "Super Mario Kart (USA)")), assertIs<NetplayPage.Hosts>(client.page.value).hosts)
        client.press(NxButton.A); runCurrent()

        assertEquals(listOf(NetplaySession(NetplayRole.HOST, "10.0.0.2", "snes9x", "snes9x")), hostLaunches.all.map { it.second })
        assertEquals(listOf(NetplaySession(NetplayRole.CLIENT, "10.0.0.1", "snes9x", "snes9x")), clientLaunches.all.map { it.second })
        assertEquals(kart, hostLaunches.all.single().first)
        assertTrue(hostP.adverts.single().stopped)
        assertEquals(false, hostP.screenOn.last())
        assertEquals(0, clientP.browsing)
        assertNull(host.page.value); assertNull(client.page.value)
    }

    // The question and a failure's reason can be longer than a short panel: UP and DOWN scroll them, and answer nothing.
    @Test fun up_and_down_scroll_the_join_anyway_and_error_texts() = runTest {
        val p = FakeNetplayPlatform().apply { connectTo = { PipeChannel.pair().second } }
        val c = netplayController(p)
        val steps = ArrayList<Int>()
        val seen = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { c.textScroll.steps.collect { steps += it } }
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A)
        p.found.emit(FoundHost("10.0.0.1", "Super Metroid (USA)")); runCurrent()
        c.press(NxButton.DOWN)                              // the host list's own: its selection, no scroll step
        assertEquals(emptyList(), steps)
        c.press(NxButton.A)
        val ask = assertIs<NetplayPage.JoinAnyway>(c.page.value)
        c.press(NxButton.DOWN, NxButton.DOWN, NxButton.UP)
        assertEquals(listOf(1, 1, -1), steps)
        assertEquals(ask, c.page.value)
        assertTrue(p.connected.isEmpty())
        seen.cancel()
    }

    @Test fun up_and_down_scroll_an_error_and_a_still_closes_it() = runTest {
        val c = netplayController(FakeNetplayPlatform(wifiInfo = null))
        val steps = ArrayList<Int>()
        val seen = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { c.textScroll.steps.collect { steps += it } }
        c.open(netplayEntry("FC", "Contra (USA).nes")); c.press(NxButton.A)   // Host Game with no Wi-Fi
        val err = assertIs<NetplayPage.Error>(c.page.value)
        c.press(NxButton.DOWN, NxButton.UP)
        assertEquals(listOf(1, -1), steps)
        assertEquals(err, c.page.value)
        c.press(NxButton.A)
        assertIs<NetplayPage.Role>(c.page.value)
        seen.cancel()
    }

    @Test fun join_different_game_asks_join_anyway() = runTest {
        val (h, cEnd) = PipeChannel.pair()
        val p = FakeNetplayPlatform().apply { connectTo = { cEnd } }
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A)
        val other = FoundHost("10.0.0.1", "Super Metroid (USA)")
        p.found.emit(other); runCurrent()
        c.press(NxButton.A)
        assertEquals(NetplayPage.JoinAnyway(other, NetplayText.joinAnyway("Super Metroid (USA)", "Super Mario Kart (USA)")), c.page.value)
        c.press(NxButton.B)
        assertIs<NetplayPage.Hosts>(c.page.value)
        assertTrue(p.connected.isEmpty())
        c.press(NxButton.A, NxButton.A); runCurrent()   // Join anyway
        assertEquals(listOf("10.0.0.1"), p.connected)
        val hello = assertNotNull(HelloCodec.parse(h.readLine(1000)))
        assertEquals(Hello.CLIENT, hello.role)
        assertTrue(hello.any)
        assertEquals("Super Mario Kart (USA)", hello.game)
    }

    @Test fun same_game_joins_without_asking() = runTest {
        val (h, cEnd) = PipeChannel.pair()
        val p = FakeNetplayPlatform().apply { connectTo = { cEnd } }
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A)
        p.found.emit(FoundHost("10.0.0.1", "super mario kart")); runCurrent()
        c.press(NxButton.A); runCurrent()
        assertEquals(NetplayText.JOIN, assertIs<NetplayPage.Progress>(c.page.value).title)
        val hello = assertNotNull(HelloCodec.parse(h.readLine(1000)))
        assertEquals(Hello.CLIENT, hello.role)
        assertEquals(false, hello.any)
    }

    /** Each side waits only 5 s for the other's HELLO, and a big game on a slow card takes longer to read. */
    @Test fun the_check_values_are_read_before_the_two_sides_meet() = runTest {
        val lan = FakeLan()
        val log = mutableListOf<String>()
        val hostP = FakeNetplayPlatform(lan).apply { check = { log += "host $it, listening: ${acceptsStarted > 0}"; GameCheck.NONE } }
        val clientP = FakeNetplayPlatform(lan, WifiInfo("10.0.0.2", "Client Phone")).apply { check = { log += "joiner $it, connected: ${connected.isNotEmpty()}"; GameCheck.NONE } }
        val launches = NetplayLaunches()
        val host = netplayController(hostP, launches); val client = netplayController(clientP, launches)
        host.open(kart); host.press(NxButton.A); runCurrent()
        client.open(kart); client.press(NxButton.RIGHT, NxButton.A)
        clientP.found.emit(FoundHost("10.0.0.1", "Super Mario Kart (USA)")); runCurrent()
        client.press(NxButton.A); runCurrent()
        // The host may run either core a joiner on Auto can bring.
        assertEquals(listOf("host snes9x, listening: false", "host mednafen_supafaust, listening: false", "joiner snes9x, connected: false"), log)
    }

    @Test fun different_game_files_ask_the_joiner_and_tell_the_host() = runTest {
        val lan = FakeLan()
        val hostP = FakeNetplayPlatform(lan).apply { check = { GameCheck("aaaa") } }
        val clientP = FakeNetplayPlatform(lan, WifiInfo("10.0.0.2", "Client Phone")).apply { check = { GameCheck("bbbb") } }
        val launches = NetplayLaunches()
        val host = netplayController(hostP, launches); val client = netplayController(clientP, launches)
        host.open(kart); host.press(NxButton.A); runCurrent()
        client.open(kart); client.press(NxButton.RIGHT, NxButton.A)
        clientP.found.emit(FoundHost("10.0.0.1", "Super Mario Kart (USA)")); runCurrent()

        client.press(NxButton.A); runCurrent()
        assertEquals("Your game versions are different, the match may not stay in sync", assertIs<NetplayPage.FilesDiffer>(client.page.value).text)
        assertEquals("The game versions are different.\nWaiting for the other player…", assertIs<NetplayPage.Hosting>(host.page.value).status)
        client.press(NxButton.B); runCurrent()
        assertIs<NetplayPage.Hosts>(client.page.value)
        assertEquals(NetplayText.WAITING_PLAYER, assertIs<NetplayPage.Hosting>(host.page.value).status)

        client.press(NxButton.A); runCurrent()
        client.press(NxButton.A); runCurrent()
        assertEquals(2, launches.all.size)
    }

    @Test fun refusal_returns_to_host_list_with_message() = runTest {
        val (h, cEnd) = PipeChannel.pair()
        val p = FakeNetplayPlatform().apply { connectTo = { cEnd } }
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A)
        val found = FoundHost("10.0.0.1", "Super Mario Kart (USA)")
        p.found.emit(found); runCurrent()
        c.press(NxButton.A); runCurrent()
        h.readLine(1000)
        h.writeLine("REJECT role"); runCurrent()
        val err = assertIs<NetplayPage.Error>(c.page.value)
        assertEquals(NetplayText.reject(RejectReason.ROLE), err.text)
        assertIs<NetplayPage.Hosts>(err.back)
        assertTrue(cEnd.closed)
        c.press(NxButton.A)
        assertEquals(listOf(found), assertIs<NetplayPage.Hosts>(c.page.value).hosts)
    }

    @Test fun connect_failure_shows_connect_failed_after_three_tries() = runTest {
        val p = FakeNetplayPlatform().apply { connectTo = { throw NetplayIoException("timeout") } }
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A)
        p.found.emit(FoundHost("10.0.0.1", "Super Mario Kart (USA)")); runCurrent()
        c.press(NxButton.A); runCurrent()
        assertEquals(NetplayText.CONNECTING, assertIs<NetplayPage.Progress>(c.page.value).line)
        advanceTimeBy(2 * NetplayController.CONNECT_RETRY_MS + 1); runCurrent()
        val err = assertIs<NetplayPage.Error>(c.page.value)
        assertEquals(NetplayText.CONNECT_FAILED, err.text)
        assertIs<NetplayPage.Hosts>(err.back)
        assertEquals(List(3) { "10.0.0.1" }, p.connected)
    }

    @Test fun no_host_after_120_seconds() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A); runCurrent()
        assertEquals(1, p.browsing)
        advanceTimeBy(119_000)
        assertTrue(assertIs<NetplayPage.Hosts>(c.page.value).searching)
        assertEquals(NetplayText.SEARCHING, assertIs<NetplayPage.Hosts>(c.page.value).emptyText)
        advanceTimeBy(2_000)
        assertFalse(assertIs<NetplayPage.Hosts>(c.page.value).searching)
        assertEquals(NetplayText.NO_HOST, assertIs<NetplayPage.Hosts>(c.page.value).emptyText)
        c.press(NxButton.B); runCurrent()
        assertIs<NetplayPage.Role>(c.page.value)
        assertEquals(0, p.browsing)
    }

    @Test fun host_cancel_closes_advertise_and_listener() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.A); runCurrent()
        assertIs<NetplayPage.Hosting>(c.page.value)
        assertEquals(1, p.acceptsStarted)
        c.press(NxButton.B)
        assertTrue(p.adverts.single().stopped)
        assertEquals(false, p.screenOn.last())
        assertIs<NetplayPage.Role>(c.page.value)
        runCurrent()
        assertEquals(1, p.acceptsCancelled)
    }

    @Test fun close_while_hosting_stops_everything() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.A); runCurrent()
        c.close(); runCurrent()
        assertNull(c.page.value)
        assertTrue(p.adverts.single().stopped)
        assertEquals(listOf(true, false), p.screenOn)
        assertEquals(1, p.acceptsCancelled)
    }

    @Test fun host_turns_away_a_client_and_keeps_waiting() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.A); runCurrent()
        val (h, cEnd) = PipeChannel.pair()
        p.lan.pending.send(h)
        cEnd.writeLine("HELLO 1 x client"); runCurrent()
        assertEquals("REJECT version", cEnd.readLine(1000))
        runCurrent()
        assertTrue(h.closed)
        assertEquals(NetplayText.VERSION, assertIs<NetplayPage.Hosting>(c.page.value).status)
        advanceTimeBy(3_001)
        assertEquals(NetplayText.WAITING_PLAYER, assertIs<NetplayPage.Hosting>(c.page.value).status)
        assertEquals(2, p.acceptsStarted)
        assertTrue(!p.adverts.single().stopped)
    }

    @Test fun a_failed_save_transfer_shows_for_1_5_s_then_waits_again() = runTest {
        val p = FakeNetplayPlatform().apply { hostSavesFor = { FakeHostSaves(files = listOf("nxsave.srm")) } }
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.A); runCurrent()
        val (h, cEnd) = PipeChannel.pair()
        p.lan.pending.send(h)
        cEnd.writeLine(HelloCodec.format(Hello.client("Super Mario Kart (USA)", false, "core=snes9x,tag=SFC"))); cEnd.writeLine("JOIN"); runCurrent()
        assertEquals("snes9x", HelloCodec.parse(cEnd.readLine(1000))!!.core)
        assertEquals("SYNC-READY 1", cEnd.readLine(1000))
        assertEquals("FILE nxsave.srm", cEnd.readLine(1000))
        assertEquals(NetplayText.SENDING, assertIs<NetplayPage.Hosting>(c.page.value).status)
        assertEquals(listOf("10.0.0.2"), p.served.single().started)
        // the game's content goes along, so the host can name the save after an archive's inner file
        assertEquals(listOf(Triple("SFC", "Super Mario Kart (USA).sfc", kart.game.ref)), p.hostSavesCalls)
        cEnd.writeLine("SYNC-FAIL"); runCurrent()
        assertEquals(NetplayText.SAVE_TRANSFER_FAILED, assertIs<NetplayPage.Hosting>(c.page.value).status)
        assertEquals("Save transfer failed - waiting for another player", NetplayText.SAVE_TRANSFER_FAILED)   // one line on the status
        assertTrue(h.closed)
        assertTrue(p.served.single().closed)
        advanceTimeBy(1_499)
        assertEquals(NetplayText.SAVE_TRANSFER_FAILED, assertIs<NetplayPage.Hosting>(c.page.value).status)
        advanceTimeBy(2)
        assertEquals(NetplayText.WAITING_PLAYER, assertIs<NetplayPage.Hosting>(c.page.value).status)
        assertEquals(2, p.acceptsStarted)
        assertTrue(!p.adverts.single().stopped)
    }

    @Test fun a_save_read_failure_also_shows_save_transfer_failed() = runTest {
        val fake = FakeNetplayPlatform()
        val failing = object : com.nxredux.mobile.netplay.NetplayPlatform by fake {
            override suspend fun hostSaves(tag: String, romFileName: String, content: ContentRef, core: String): HostSaves = throw IllegalStateException("disk")
        }
        val c = NetplayController(backgroundScope, failing, { _, _ -> true }, work = StandardTestDispatcher(testScheduler))
        c.open(kart); c.press(NxButton.A); runCurrent()
        val (h, cEnd) = PipeChannel.pair()
        fake.lan.pending.send(h)
        cEnd.writeLine(HelloCodec.format(Hello.client("Super Mario Kart (USA)", false, "core=snes9x,tag=SFC"))); cEnd.writeLine("JOIN"); runCurrent()
        assertEquals(NetplayText.SAVE_TRANSFER_FAILED, assertIs<NetplayPage.Hosting>(c.page.value).status)
        assertEquals(Hello.HOST, HelloCodec.parse(cEnd.readLine(1000))!!.role)
        assertEquals("REJECT sync", cEnd.readLine(1000))   // the joiner is told the host could not share its saves
        assertTrue(h.closed)
        advanceTimeBy(1_501)
        assertEquals(NetplayText.WAITING_PLAYER, assertIs<NetplayPage.Hosting>(c.page.value).status)
        assertEquals(2, fake.acceptsStarted)
    }

    @Test fun a_wizard_that_ends_by_cancellation_still_closes_the_players_channel() = runTest {
        val fake = FakeNetplayPlatform()
        val timingOut = object : com.nxredux.mobile.netplay.NetplayPlatform by fake {
            override suspend fun hostSaves(tag: String, romFileName: String, content: ContentRef, core: String): HostSaves =
                throw kotlinx.coroutines.CancellationException("a timeout leaking out of the save staging")
        }
        val c = NetplayController(backgroundScope, timingOut, { _, _ -> true }, work = StandardTestDispatcher(testScheduler))
        c.open(kart); c.press(NxButton.A); runCurrent()
        val (h, cEnd) = PipeChannel.pair()
        fake.lan.pending.send(h)
        cEnd.writeLine(HelloCodec.format(Hello.client("Super Mario Kart (USA)", false, "core=snes9x,tag=SFC"))); cEnd.writeLine("JOIN"); runCurrent()
        assertTrue(h.closed)
    }

    @Test fun wifi_lost_while_hosting_stops_and_says_so() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.A); runCurrent()
        assertIs<NetplayPage.Hosting>(c.page.value)
        advanceTimeBy(5_000)
        assertIs<NetplayPage.Hosting>(c.page.value)   // still on Wi-Fi: polling changes nothing
        p.wifiInfo = null
        advanceTimeBy(NetplayController.WIFI_POLL_MS + 1); runCurrent()
        val err = assertIs<NetplayPage.Error>(c.page.value)
        assertEquals(NetplayText.WIFI_LOST, err.text)
        assertIs<NetplayPage.Role>(err.back)
        assertTrue(p.adverts.single().stopped)
        assertEquals(false, p.screenOn.last())
        assertEquals(1, p.acceptsCancelled)
        c.press(NxButton.A)
        assertTrue(assertIs<NetplayPage.Role>(c.page.value).needWifi)
    }

    @Test fun wifi_lost_while_browsing_stops_and_says_so() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A); runCurrent()
        assertEquals(1, p.browsing)
        p.wifiInfo = null
        advanceTimeBy(NetplayController.WIFI_POLL_MS + 1); runCurrent()
        val err = assertIs<NetplayPage.Error>(c.page.value)
        assertEquals(NetplayText.WIFI_LOST, err.text)
        assertIs<NetplayPage.Role>(err.back)
        assertEquals(0, p.browsing)
        advanceTimeBy(NetplayController.NO_HOST_MS)   // the no-host timer is gone too
        assertEquals(NetplayText.WIFI_LOST, assertIs<NetplayPage.Error>(c.page.value).text)
    }

    @Test fun wifi_lost_while_joining_closes_the_channel() = runTest {
        val (_, cEnd) = PipeChannel.pair()
        val p = FakeNetplayPlatform().apply { connectTo = { cEnd } }
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A)
        p.found.emit(FoundHost("10.0.0.1", "Super Mario Kart (USA)")); runCurrent()
        c.press(NxButton.A); runCurrent()
        assertIs<NetplayPage.Progress>(c.page.value)
        p.wifiInfo = null
        advanceTimeBy(NetplayController.WIFI_POLL_MS + 1); runCurrent()
        assertEquals(NetplayText.WIFI_LOST, assertIs<NetplayPage.Error>(c.page.value).text)
        assertTrue(cEnd.closed)
        assertEquals(0, p.browsing)
    }

    @Test fun a_pinned_emulator_sends_that_core() = runTest {
        val (h, cEnd) = PipeChannel.pair()
        val p = FakeNetplayPlatform().apply { connectTo = { cEnd } }
        val c = netplayController(p)
        c.open(sonic)
        c.press(NxButton.UP, NxButton.RIGHT, NxButton.RIGHT, NxButton.DOWN, NxButton.RIGHT, NxButton.A)   // Emulator = Genesis Plus GX, then Join
        p.found.emit(FoundHost("10.0.0.1", "Sonic The Hedgehog (USA)")); runCurrent()
        c.press(NxButton.A); runCurrent()
        assertEquals("core=genesis_plus_gx,tag=MD,pad=auto", HelloCodec.parse(h.readLine(1000))!!.caps)
    }

    @Test fun md_netplay_runs_picodrive_which_is_also_the_folder_core() = runTest {
        val lan = FakeLan()
        val hostP = FakeNetplayPlatform(lan, WifiInfo("10.0.0.1", "Host Phone")).apply { segaPad = "3" }   // Auto settled from the header
        val clientP = FakeNetplayPlatform(lan, WifiInfo("10.0.0.2", "Client Phone")).apply { segaPad = "3" }
        val hostLaunches = NetplayLaunches(); val clientLaunches = NetplayLaunches()
        val host = netplayController(hostP, hostLaunches)
        val client = netplayController(clientP, clientLaunches)
        host.open(sonic); host.press(NxButton.A); runCurrent()
        client.open(sonic); client.press(NxButton.RIGHT, NxButton.A); runCurrent()
        clientP.found.emit(FoundHost("10.0.0.1", "Sonic The Hedgehog (USA)")); runCurrent()
        client.press(NxButton.A); runCurrent()
        assertEquals(listOf(NetplaySession(NetplayRole.HOST, "10.0.0.2", "picodrive", "picodrive", segaPad = "3")), hostLaunches.all.map { it.second })
        assertEquals(listOf(NetplaySession(NetplayRole.CLIENT, "10.0.0.1", "picodrive", "picodrive", segaPad = "3")), clientLaunches.all.map { it.second })
    }

    @Test fun a_picodrive_host_never_sends_auto() = runTest {
        // Unreadable, unsettled, out of range: picodrive's own Auto with no header, the 6-button pad. The joiner plays
        // what the host sent, as the handheld does.
        for (read in listOf(null, "auto", "junk")) {
            val lan = FakeLan()
            val hostP = FakeNetplayPlatform(lan, WifiInfo("10.0.0.1", "Host Phone")).apply { segaPad = read }
            val clientP = FakeNetplayPlatform(lan, WifiInfo("10.0.0.2", "Client Phone")).apply { segaPad = "3" }
            val hostLaunches = NetplayLaunches(); val clientLaunches = NetplayLaunches()
            val host = netplayController(hostP, hostLaunches)
            val client = netplayController(clientP, clientLaunches)
            host.open(sonic); host.press(NxButton.A); runCurrent()
            client.open(sonic); client.press(NxButton.RIGHT, NxButton.A); runCurrent()
            clientP.found.emit(FoundHost("10.0.0.1", "Sonic The Hedgehog (USA)")); runCurrent()
            client.press(NxButton.A); runCurrent()
            assertEquals(listOf("6"), hostLaunches.all.map { it.second.segaPad }, "read=$read")
            assertEquals(listOf("6"), clientLaunches.all.map { it.second.segaPad }, "read=$read")
        }
    }

    @Test fun both_phones_play_the_hosts_controller_type() = runTest {
        val lan = FakeLan()
        val hostP = FakeNetplayPlatform(lan, WifiInfo("10.0.0.1", "Host Phone")).apply { segaPad = "6" }
        val clientP = FakeNetplayPlatform(lan, WifiInfo("10.0.0.2", "Client Phone")).apply { segaPad = null }   // unreadable
        val hostLaunches = NetplayLaunches(); val clientLaunches = NetplayLaunches()
        val host = netplayController(hostP, hostLaunches)
        val client = netplayController(clientP, clientLaunches)
        host.open(sonic); host.press(NxButton.A); runCurrent()
        client.open(sonic); client.press(NxButton.RIGHT, NxButton.A); runCurrent()
        clientP.found.emit(FoundHost("10.0.0.1", "Sonic The Hedgehog (USA)")); runCurrent()
        client.press(NxButton.A); runCurrent()
        assertEquals(listOf("6"), hostLaunches.all.map { it.second.segaPad })
        assertEquals(listOf("6"), clientLaunches.all.map { it.second.segaPad })
    }

    @Test fun join_retries_once_with_the_hosts_core() = runTest {
        val (h1, c1) = PipeChannel.pair()
        val (h2, c2) = PipeChannel.pair()
        val ends = ArrayDeque(listOf(c1, c2))
        val p = FakeNetplayPlatform().apply { connectTo = { ends.removeFirst() } }
        val launches = NetplayLaunches()
        val c = netplayController(p, launches)
        c.open(sonic); c.press(NxButton.RIGHT, NxButton.A)
        p.found.emit(FoundHost("10.0.0.1", "Sonic The Hedgehog (USA)")); runCurrent()
        c.press(NxButton.A); runCurrent()
        assertEquals("picodrive", HelloCodec.parse(h1.readLine(1000))!!.core)
        h1.writeLine("REJECT core-genesis_plus_gx.GPGX"); runCurrent()
        assertEquals("core=genesis_plus_gx,tag=MD,auto=1,pad=auto", HelloCodec.parse(h2.readLine(1000))!!.caps)
        h2.writeLine("HELLO 3 Sonic${esc}The${esc}Hedgehog${esc}(USA) host 2 caps=core=genesis_plus_gx,tag=GPGX"); assertEquals("JOIN", h2.readLine(1000))
        h2.writeLine("START 2"); runCurrent()
        assertEquals("START", h2.readLine(1000)); runCurrent()
        assertEquals(listOf(NetplaySession(NetplayRole.CLIENT, "10.0.0.1", "genesis_plus_gx", "picodrive")), launches.all.map { it.second })
        assertEquals(2, p.connected.size)
    }

    @Test fun host_turns_away_another_core_flashes_and_keeps_waiting() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.A); runCurrent()
        val (h, cEnd) = PipeChannel.pair()
        p.lan.pending.send(h)
        cEnd.writeLine("HELLO 3 Super${esc}Mario${esc}Kart${esc}(USA) client caps=core=fbneo,tag=FBN"); cEnd.writeLine("JOIN"); runCurrent()
        assertEquals("REJECT core-snes9x.SFC", cEnd.readLine(1000)); runCurrent()
        assertEquals("A player using FinalBurn Neo was turned away.", assertIs<NetplayPage.Hosting>(c.page.value).status)
        assertTrue(h.closed)
        advanceTimeBy(NetplayController.NOTICE_MS + 1)
        assertEquals(NetplayText.WAITING_PLAYER, assertIs<NetplayPage.Hosting>(c.page.value).status)
        assertEquals(2, p.acceptsStarted)
        assertFalse(p.adverts.single().stopped)
    }

    @Test fun host_and_join_share_a_line_and_the_pad_comes_back_to_the_one_it_left() = runTest {
        val c = netplayController(FakeNetplayPlatform())
        c.open(sonic)
        fun on() = assertIs<NetplayPage.Role>(c.page.value).let { it.rows[it.selected] }
        assertEquals(NetplayRoleRow.HOST, on())
        c.press(NxButton.RIGHT)
        assertEquals(NetplayRoleRow.JOIN, on())
        c.press(NxButton.RIGHT)
        assertEquals(NetplayRoleRow.JOIN, on())   // nothing further right
        c.press(NxButton.UP)
        assertEquals(NetplayRoleRow.EMULATOR, on())
        c.press(NxButton.DOWN)
        assertEquals(NetplayRoleRow.JOIN, on())
        c.press(NxButton.LEFT)
        assertEquals(NetplayRoleRow.HOST, on())
    }

    @Test fun a_tap_puts_the_pad_focus_away_and_a_pad_press_brings_it_back() = runTest {
        val c = netplayController(FakeNetplayPlatform())
        c.open(sonic)
        assertTrue(assertIs<NetplayPage.Role>(c.page.value).pad)
        c.pickEmulator(1)
        assertFalse(assertIs<NetplayPage.Role>(c.page.value).pad)
        c.press(NxButton.LEFT)   // on the Emulator tabs: back to Auto, and the ring is back
        val role = assertIs<NetplayPage.Role>(c.page.value)
        assertTrue(role.pad)
        assertEquals(0, role.pick)
        c.select(role.rows.indexOf(NetplayRoleRow.JOIN))
        assertFalse(assertIs<NetplayPage.Role>(c.page.value).pad)
        c.press(NxButton.RIGHT)   // on Join Game already: nothing moves, the ring still shows
        assertTrue(assertIs<NetplayPage.Role>(c.page.value).pad)
    }

    @Test fun a_tap_on_an_emulator_tab_picks_it() = runTest {
        val c = netplayController(FakeNetplayPlatform())
        c.open(sonic)
        c.pickEmulator(2)
        val role = assertIs<NetplayPage.Role>(c.page.value)
        assertEquals(2, role.pick)
        assertEquals(NetplayRoleRow.EMULATOR, role.rows[role.selected])
        c.pickEmulator(7)   // no such tab
        assertEquals(2, assertIs<NetplayPage.Role>(c.page.value).pick)
    }

    @Test fun taps_select_rows_on_role_and_host_list() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(sonic)
        c.select(2)
        assertEquals(2, assertIs<NetplayPage.Role>(c.page.value).selected)
        c.select(9)   // no such row
        assertEquals(2, assertIs<NetplayPage.Role>(c.page.value).selected)
        c.select(2); c.press(NxButton.A)   // Join Game
        p.found.emit(FoundHost("10.0.0.3", "A")); p.found.emit(FoundHost("10.0.0.4", "B")); runCurrent()
        c.select(1)
        assertEquals(1, assertIs<NetplayPage.Hosts>(c.page.value).selected)
        p.found.emit(FoundHost("10.0.0.3", "A2")); runCurrent()   // a host seen again updates its row in place
        assertEquals(listOf(FoundHost("10.0.0.3", "A2"), FoundHost("10.0.0.4", "B")), assertIs<NetplayPage.Hosts>(c.page.value).hosts)
        assertEquals(1, assertIs<NetplayPage.Hosts>(c.page.value).selected)
    }

    @Test fun a_host_that_stops_advertising_leaves_the_list_and_one_still_heard_stays() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A)
        val gone = FoundHost("10.0.0.3", "A"); val live = FoundHost("10.0.0.4", "B")
        p.found.emit(gone); p.found.emit(live); runCurrent()
        repeat(4) { advanceTimeBy(1_000); p.found.emit(live); runCurrent() }
        assertEquals(listOf(gone, live), assertIs<NetplayPage.Hosts>(c.page.value).hosts)   // a few lost adverts drop nobody
        repeat(2) { advanceTimeBy(1_000); p.found.emit(live); runCurrent() }
        assertEquals(listOf(live), assertIs<NetplayPage.Hosts>(c.page.value).hosts)
    }

    @Test fun a_host_leaving_above_the_selection_keeps_the_same_host_selected() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A)
        val gone = FoundHost("10.0.0.3", "A"); val picked = FoundHost("10.0.0.4", "B"); val last = FoundHost("10.0.0.5", "C")
        p.found.emit(gone); p.found.emit(picked); p.found.emit(last); runCurrent()
        c.press(NxButton.DOWN)
        repeat(6) { advanceTimeBy(1_000); p.found.emit(picked); p.found.emit(last); runCurrent() }
        val page = assertIs<NetplayPage.Hosts>(c.page.value)
        assertEquals(listOf(picked, last), page.hosts)
        assertEquals(picked, page.hosts[page.selected])
    }

    @Test fun the_selected_host_leaving_puts_the_selection_on_a_row_that_exists() = runTest {
        val p = FakeNetplayPlatform()
        val c = netplayController(p)
        c.open(kart); c.press(NxButton.RIGHT, NxButton.A)
        val stays = FoundHost("10.0.0.3", "A"); val gone = FoundHost("10.0.0.4", "B")
        p.found.emit(stays); p.found.emit(gone); runCurrent()
        c.press(NxButton.DOWN)
        repeat(6) { advanceTimeBy(1_000); p.found.emit(stays); runCurrent() }
        assertEquals(NetplayPage.Hosts(listOf(stays), 0, searching = true), c.page.value)
    }

    @Test fun y_does_nothing_and_b_on_role_closes() = runTest {
        val c = netplayController(FakeNetplayPlatform())
        c.open(kart)
        val before = c.page.value
        c.press(NxButton.Y)
        assertEquals(before, c.page.value)
        c.press(NxButton.B)
        assertNull(c.page.value)
    }
}
