package com.nxredux.mobile.netplay.wizard

import com.nxredux.mobile.netplay.FilesDiffer
import com.nxredux.mobile.netplay.GameCheck
import com.nxredux.mobile.netplay.NetplayChannel
import com.nxredux.mobile.netplay.NetplayIoException
import com.nxredux.mobile.netplay.PipeChannel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WizardTest {
    private val esc = "\u001f"
    private val kartEsc = "Super${esc}Mario${esc}Kart${esc}(USA)"
    private val sonicEsc = "Sonic${esc}The${esc}Hedgehog${esc}(USA)"
    private val hostSfc = HostOffer("Super Mario Kart (USA)", "SFC", "snes9x", pick = null, usb = false)
    private val joinSfc = ClientOffer("super mario kart", any = false, tag = "SFC", core = "snes9x", pick = null, usb = false)
    private val hostMd = HostOffer("Sonic The Hedgehog (USA)", "MD", "picodrive", pick = null, usb = false)
    private val joinMd = ClientOffer("Sonic The Hedgehog (USA)", any = false, tag = "MD", core = "picodrive", pick = null, usb = false)

    /** A raw handheld-style host: reads the client's HELLO, then offers [names] by name. */
    private suspend fun offerSaves(h: PipeChannel, vararg names: String) {
        h.readLine(1000)
        h.writeLine("HELLO 3 $kartEsc host 2"); assertEquals("JOIN", h.readLine(1000))
        h.writeLine("SYNC-READY ${names.size}")
        names.forEach { h.writeLine("FILE $it") }
    }

    // ---- phone <-> phone, handheld-shaped peers ----

    private val redEsc = "Pokemon${esc}Red${esc}(USA)"

    @Test fun a_link_host_skips_the_save_copy() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostGb = HostOffer("Pokemon Red (USA)", "GB", "gambatte", pick = null, usb = false)
        val hostJob = async { Wizard.host(h, hostGb, saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $redEsc client caps=core=gambatte,tag=GB"); c.writeLine("JOIN")
        assertEquals("HELLO 3 $redEsc host 2 caps=core=gambatte,tag=GB", c.readLine(1000))
        assertEquals("START 2", c.readLine(1000))   // no SYNC-READY
        c.writeLine("START")
        assertEquals(HostOutcome.Started("gambatte", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    @Test fun phone_to_phone_link_starts_without_touching_saves() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostGba = HostOffer("Pokemon Ruby (USA)", "GBA", "gpsp", pick = null, usb = false)
        val hostJob = async { Wizard.host(h, hostGba, saves = { error("a link session copies no saves") }) }
        val sink = FakeSaveSink()
        val joinGba = ClientOffer("Pokemon Ruby (USA)", any = false, tag = "GBA", core = "gpsp", pick = null, usb = false)
        assertEquals(ClientOutcome.Started("gpsp", 2), Wizard.client(c, joinGba, sink))
        assertEquals(HostOutcome.Started("gpsp", "10.0.0.2", emptySaves = false), hostJob.await())
        assertFalse(sink.begun)
    }

    @Test fun phone_to_phone_copies_one_save_with_rsync() = runTest {
        val (h, c) = PipeChannel.pair()
        val served = FakeHostSaves(files = listOf("nxsave.srm"))
        val hostJob = async { Wizard.host(h, hostSfc, saves = { served }) }
        val sink = FakeSaveSink()
        assertEquals(ClientOutcome.Started("snes9x", 2), Wizard.client(c, joinSfc, sink))
        assertEquals(HostOutcome.Started("snes9x", "10.0.0.2", emptySaves = false), hostJob.await())
        assertEquals(listOf("10.0.0.1" to "nxsave.srm"), sink.pulled)
        assertTrue(sink.committed)
        assertEquals(listOf("10.0.0.2"), served.started)
        assertTrue(served.closed)
    }

    @Test fun a_handheld_client_with_four_fields_and_no_caps_starts() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostSfc, saves = { FakeHostSaves() }) }
        c.writeLine("HELLO 3 $kartEsc client"); c.writeLine("JOIN")
        assertEquals("HELLO 3 $kartEsc host 2 caps=core=snes9x,tag=SFC", c.readLine(1000))
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("snes9x", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    @Test fun a_handheld_host_offers_a_save_by_name_and_the_client_pulls_it() = runTest {
        val (h, c) = PipeChannel.pair()
        val sink = FakeSaveSink()
        val clientJob = async { Wizard.client(c, joinSfc, sink) }
        assertEquals("HELLO 3 super${esc}mario${esc}kart client caps=core=snes9x,tag=SFC,auto=1", h.readLine(1000))
        h.writeLine("HELLO 3 $kartEsc host 2"); assertEquals("JOIN", h.readLine(1000))
        h.writeLine("SYNC-READY 1")
        h.writeLine("FILE nxsave.srm")
        assertEquals("SYNC-DONE", h.readLine(1000))
        h.writeLine("START 2")
        assertEquals("START", h.readLine(1000))
        assertEquals(ClientOutcome.Started("snes9x", 2), clientJob.await())
        assertEquals(listOf("10.0.0.1" to "nxsave.srm"), sink.pulled)
        assertTrue(sink.committed)
    }

    // ---- no rsync: decline / skip, both on empty saves ----

    @Test fun a_client_without_rsync_fails_offered_saves_and_the_host_turns_it_away() = runTest {
        val (h, c) = PipeChannel.pair()
        val served = FakeHostSaves(files = listOf("nxsave.srm", "nxsave.sav"))
        val hostJob = async { Wizard.host(h, hostSfc, saves = { served }) }
        val sink = FakeSaveSink(canPull = false)
        assertEquals(ClientOutcome.Refused("Could not copy the host's saves."), Wizard.client(c, joinSfc, sink))
        assertEquals(HostOutcome.Turned("sync"), hostJob.await())
        assertFalse(sink.begun)
        assertTrue(served.closed)
    }

    @Test fun without_rsync_the_client_sends_sync_fail_never_sync_done() = runTest {
        val (h, c) = PipeChannel.pair()
        val sink = FakeSaveSink(canPull = false)
        val clientJob = async { Wizard.client(c, joinSfc, sink) }
        offerSaves(h, "nxsave.srm", "nxsave.sav")
        assertEquals("SYNC-FAIL", h.readLine(1000))
        assertEquals(ClientOutcome.Refused("Could not copy the host's saves."), clientJob.await())
        assertFalse(sink.begun)
        assertTrue(sink.pulled.isEmpty())
    }

    @Test fun without_rsync_an_empty_sync_ready_still_starts() = runTest {
        val (h, c) = PipeChannel.pair()
        val sink = FakeSaveSink(canPull = false)
        val clientJob = async { Wizard.client(c, joinSfc, sink) }
        offerSaves(h)
        assertEquals("SYNC-DONE", h.readLine(1000))
        h.writeLine("START 2")
        assertEquals("START", h.readLine(1000))
        assertEquals(ClientOutcome.Started("snes9x", 2), clientJob.await())
        assertFalse(sink.begun)
    }

    @Test fun a_host_without_rsync_skips_sync_ready_and_both_play_empty() = runTest {
        val (h, c) = PipeChannel.pair()
        val served = FakeHostSaves(files = listOf("nxsave.srm"), canServe = false)
        val hostJob = async { Wizard.host(h, hostSfc, saves = { served }) }
        c.writeLine("HELLO 3 $kartEsc client"); c.writeLine("JOIN")
        c.readLine(1000)
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("snes9x", "10.0.0.2", emptySaves = true), hostJob.await())
        assertTrue(served.started.isEmpty())
        assertTrue(served.closed)
    }

    @Test fun a_host_with_no_saves_skips_sync_and_keeps_its_real_saves() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostSfc, saves = { FakeHostSaves(files = emptyList(), canServe = false) }) }
        assertEquals(ClientOutcome.Started("snes9x", 2), Wizard.client(c, joinSfc, FakeSaveSink()))
        assertEquals(HostOutcome.Started("snes9x", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    // ---- save copy failures ----

    @Test fun a_daemon_that_does_not_start_turns_the_joiner_away_with_reject_sync() = runTest {
        val (h, c) = PipeChannel.pair()
        val served = FakeHostSaves(files = listOf("nxsave.srm"), startOk = false)
        val hostJob = async { Wizard.host(h, hostSfc, saves = { served }) }
        assertEquals(ClientOutcome.Refused("The host could not share\nits saves."), Wizard.client(c, joinSfc, FakeSaveSink()))
        assertEquals(HostOutcome.Turned("sync"), hostJob.await())
        assertTrue(served.closed)
    }

    @Test fun a_host_save_read_failure_sends_reject_sync() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostSfc, saves = { throw IllegalStateException("disk") }) }
        assertEquals(ClientOutcome.Refused("The host could not share\nits saves."), Wizard.client(c, joinSfc, FakeSaveSink()))
        assertEquals(HostOutcome.Turned("sync"), hostJob.await())
    }

    @Test fun a_failed_pull_sends_sync_fail_and_the_host_turns_it_away() = runTest {
        val (h, c) = PipeChannel.pair()
        val served = FakeHostSaves(files = listOf("nxsave.srm"))
        val hostJob = async { Wizard.host(h, hostSfc, saves = { served }) }
        val sink = FakeSaveSink(failOn = "nxsave.srm")
        assertEquals(ClientOutcome.Refused("Could not copy the host's saves."), Wizard.client(c, joinSfc, sink))
        assertEquals(HostOutcome.Turned("sync"), hostJob.await())
        assertTrue(sink.aborted)
        assertFalse(sink.committed)
        assertTrue(served.closed)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun the_host_waits_30_s_for_sync_done() = runTest {
        val (h, c) = PipeChannel.pair()
        val served = FakeHostSaves(files = listOf("nxsave.srm"))
        val hostJob = async { Wizard.host(h, hostSfc, saves = { served }) }
        c.writeLine("HELLO 3 $kartEsc client"); c.writeLine("JOIN")
        c.readLine(1000)
        assertEquals("SYNC-READY 1", c.readLine(1000))
        assertEquals("FILE nxsave.srm", c.readLine(1000))
        val from = testScheduler.currentTime
        testScheduler.advanceTimeBy(Wizard.PULL_MS - 1)
        testScheduler.runCurrent()
        assertFalse(hostJob.isCompleted)
        assertEquals(HostOutcome.Turned("sync"), hostJob.await())
        assertEquals(Wizard.PULL_MS, testScheduler.currentTime - from)
        assertTrue(served.closed)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun a_client_cancelled_mid_pull_aborts_the_sink() = runTest {
        val (h, c) = PipeChannel.pair()
        val sink = FakeSaveSink(pullMs = 10_000)
        val clientJob = async { Wizard.client(c, joinSfc, sink) }
        offerSaves(h, "nxsave.srm")
        testScheduler.advanceTimeBy(1_000)
        testScheduler.runCurrent()
        assertTrue(sink.begun)
        clientJob.cancel()
        clientJob.join()
        assertTrue(sink.aborted)
        assertFalse(sink.committed)
    }

    @Test fun one_pull_gets_15_s() = runTest {
        val (h, c) = PipeChannel.pair()
        val sink = FakeSaveSink(pullMs = 15_001)
        val clientJob = async { Wizard.client(c, joinSfc, sink) }
        offerSaves(h, "nxsave.srm")
        assertEquals("SYNC-FAIL", h.readLine(60_000))
        assertEquals(ClientOutcome.Refused("Could not copy the host's saves."), clientJob.await())
        assertTrue(sink.aborted)
    }

    @Test fun all_pulls_share_23_s() = runTest {
        val (h, c) = PipeChannel.pair()
        val sink = FakeSaveSink(pullMs = 12_000)   // 12 s + 12 s > 23 s
        val clientJob = async { Wizard.client(c, joinSfc, sink) }
        offerSaves(h, "nxsave.srm", "nxsave.sav")
        assertEquals("SYNC-FAIL", h.readLine(60_000))
        assertEquals(ClientOutcome.Refused("Could not copy the host's saves."), clientJob.await())
    }

    @Test fun pulls_inside_the_budget_succeed() = runTest {
        val (h, c) = PipeChannel.pair()
        val sink = FakeSaveSink(pullMs = 11_000)   // 22 s in all
        val clientJob = async { Wizard.client(c, joinSfc, sink) }
        offerSaves(h, "nxsave.srm", "nxsave.sav")
        assertEquals("SYNC-DONE", h.readLine(60_000))
        h.writeLine("START 2")
        assertEquals(ClientOutcome.Started("snes9x", 2), clientJob.await())
        assertEquals(2, sink.pulled.size)
    }

    @Test fun only_nxsave_srm_and_sav_are_taken() = runTest {
        for (bad in listOf("nxsave.brm", "nxsave.rtc", "../nxsave.srm", "Game.srm")) {
            val (h, c) = PipeChannel.pair()
            val sink = FakeSaveSink()
            val job = async { Wizard.client(c, joinSfc, sink) }
            offerSaves(h, bad)
            assertEquals("SYNC-FAIL", h.readLine(1000), bad)
            assertEquals(ClientOutcome.Refused("The host offered an\nunexpected file."), job.await(), bad)
            assertFalse(sink.begun, bad)
        }
    }

    @Test fun more_than_32_files_is_sync_fail() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc, FakeSaveSink()) }
        h.readLine(1000); h.writeLine("HELLO 3 $kartEsc host 2"); assertEquals("JOIN", h.readLine(1000)); h.writeLine("SYNC-READY 33")
        assertEquals("SYNC-FAIL", h.readLine(1000))
        assertEquals(ClientOutcome.Refused("The host offered more saves\nthan expected."), job.await())
    }

    @Test fun a_sync_ready_without_a_count_is_an_unexpected_reply_without_sync_fail() = runTest {
        val (h, c) = PipeChannel.pair()
        val sink = FakeSaveSink()
        val job = async { Wizard.client(c, joinSfc, sink) }
        h.readLine(1000); h.writeLine("HELLO 3 $kartEsc host 2"); assertEquals("JOIN", h.readLine(1000)); h.writeLine("SYNC-READY many")
        assertEquals(ClientOutcome.Refused("Unexpected reply from the host."), job.await())
        assertFailsWith<NetplayIoException> { h.readLine(100) }
        assertFalse(sink.begun)
    }

    @Test fun a_negative_sync_ready_count_is_sync_fail() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc, FakeSaveSink()) }
        h.readLine(1000); h.writeLine("HELLO 3 $kartEsc host 2"); assertEquals("JOIN", h.readLine(1000)); h.writeLine("SYNC-READY -1")
        assertEquals("SYNC-FAIL", h.readLine(1000))
        assertEquals(ClientOutcome.Refused("The host offered more saves\nthan expected."), job.await())
    }

    @Test fun a_line_that_is_not_file_is_unexpected() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc, FakeSaveSink()) }
        h.readLine(1000); h.writeLine("HELLO 3 $kartEsc host 2"); assertEquals("JOIN", h.readLine(1000)); h.writeLine("SYNC-READY 1"); h.writeLine("START 2")
        assertEquals("SYNC-FAIL", h.readLine(1000))
        assertEquals(ClientOutcome.Refused("Unexpected reply from the host."), job.await())
    }

    @Test fun a_silent_file_line_is_stopped_responding() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc, FakeSaveSink()) }
        h.readLine(1000); h.writeLine("HELLO 3 $kartEsc host 2"); assertEquals("JOIN", h.readLine(1000)); h.writeLine("SYNC-READY 1")
        assertEquals("SYNC-FAIL", h.readLine(10_000))
        assertEquals(ClientOutcome.Refused("The host stopped responding."), job.await())
    }

    // ---- core check, joining ----

    @Test fun a_core_reject_on_auto_asks_for_one_retry_with_the_hosts_core() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMd, FakeSaveSink()) }
        assertEquals("HELLO 3 $sonicEsc client caps=core=picodrive,tag=MD,auto=1", h.readLine(1000))
        h.writeLine("REJECT core-genesis_plus_gx.GPGX")
        assertEquals(ClientOutcome.Retry("genesis_plus_gx"), job.await())
    }

    @Test fun a_second_core_reject_is_final() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMd.copy(core = "genesis_plus_gx", mayRetry = false), FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("REJECT core-picodrive.MD")
        assertEquals(ClientOutcome.Refused("The host is using\nPicoDrive (MD folder).\n\nPick the game from the same\nfolder on both devices."), job.await())
    }

    @Test fun a_pinned_emulator_is_told_to_change_it() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMd.copy(core = "genesis_plus_gx", pick = "genesis_plus_gx"), FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("REJECT core-picodrive.MD")
        assertEquals(ClientOutcome.Refused("The host is using PicoDrive.\nSet Emulator to PicoDrive."), job.await())
    }

    @Test fun a_core_this_tag_does_not_offer_names_the_hosts_folder() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc, FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("REJECT core-fbneo.FBN")
        assertEquals(ClientOutcome.Refused("The host is using\nFinalBurn Neo (FBN folder).\n\nPick the game from the same\nfolder on both devices."), job.await())
    }

    @Test fun a_bare_core_reject_is_a_plain_refusal() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc, FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("REJECT core")
        assertEquals(ClientOutcome.Refused("The host refused the connection."), job.await())
    }

    @Test fun a_host_hello_naming_another_core_switches_on_auto() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMd, FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("HELLO 3 $sonicEsc host 2 caps=core=genesis_plus_gx,tag=GPGX"); assertEquals("JOIN", h.readLine(1000))
        h.writeLine("START 2")
        assertEquals("START", h.readLine(1000))
        assertEquals(ClientOutcome.Started("genesis_plus_gx", 2), job.await())
    }

    @Test fun a_pinned_joiner_stops_on_another_core_and_sends_nothing() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMd.copy(pick = "picodrive"), FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("HELLO 3 $sonicEsc host 2 caps=core=genesis_plus_gx,tag=GPGX")
        assertEquals(ClientOutcome.Refused("The host is using Genesis Plus GX.\nSet Emulator to Genesis Plus GX."), job.await())
        assertFailsWith<NetplayIoException> { h.readLine(100) }
    }

    @Test fun a_host_of_another_game_is_refused_locally() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc, FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("HELLO 3 Other host 2")
        assertEquals(ClientOutcome.Refused("The host is running a\ndifferent game."), job.await())
    }

    // ---- Sega Controller Type: the host's when both sides send theirs ----

    @Test fun phone_to_phone_both_play_the_hosts_controller_type() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostMd.copy(pad = "6"), saves = { FakeHostSaves() }) }
        val out = Wizard.client(c, joinMd.copy(pad = "3"), FakeSaveSink())
        assertEquals(ClientOutcome.Started("picodrive", 2, pad = "6"), out)
        assertEquals(HostOutcome.Started("picodrive", "10.0.0.2", emptySaves = false, pad = "6"), hostJob.await())
    }

    @Test fun the_joiner_sends_its_pad_and_the_host_answers_with_its_own() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostMd.copy(pad = "auto"), saves = { FakeHostSaves() }) }
        c.writeLine("HELLO 3 $sonicEsc client caps=core=picodrive,tag=MD,auto=1,pad=6"); c.writeLine("JOIN")
        assertEquals("HELLO 3 $sonicEsc host 2 caps=core=picodrive,tag=MD,pad=auto", c.readLine(1000))
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("picodrive", "10.0.0.2", emptySaves = false, pad = "auto"), hostJob.await())
    }

    @Test fun the_host_offers_the_pad_set_for_the_core_it_runs() = runTest {
        val (h, c) = PipeChannel.pair()
        val pads = mapOf("picodrive" to "6", "genesis_plus_gx" to "3")
        val hostJob = async { Wizard.host(h, hostMd, saves = { FakeHostSaves() }, padFor = { pads[it] }) }
        c.writeLine("HELLO 3 $sonicEsc client caps=core=genesis_plus_gx,tag=GPGX,pad=auto"); c.writeLine("JOIN")   // an Auto host adopts this core
        assertEquals("HELLO 3 $sonicEsc host 2 caps=core=genesis_plus_gx,tag=MD,pad=3", c.readLine(1000))
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("genesis_plus_gx", "10.0.0.2", emptySaves = false, pad = "3"), hostJob.await())
    }

    @Test fun a_joiner_without_pad_gets_no_pad_from_the_host_and_both_keep_the_old_one() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostMd.copy(pad = "6"), saves = { FakeHostSaves() }) }
        c.writeLine("HELLO 3 $sonicEsc client caps=core=picodrive,tag=MD"); c.writeLine("JOIN")   // a handheld
        assertEquals("HELLO 3 $sonicEsc host 2 caps=core=picodrive,tag=MD", c.readLine(1000))
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("picodrive", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    @Test fun a_host_without_pad_leaves_the_joiner_on_the_old_pad() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMd.copy(pad = "6"), FakeSaveSink()) }
        assertEquals("HELLO 3 $sonicEsc client caps=core=picodrive,tag=MD,auto=1,pad=6", h.readLine(1000))
        h.writeLine("HELLO 3 $sonicEsc host 2 caps=core=picodrive,tag=MD"); assertEquals("JOIN", h.readLine(1000))
        h.writeLine("START 2")
        assertEquals("START", h.readLine(1000))
        assertEquals(ClientOutcome.Started("picodrive", 2), job.await())
    }

    @Test fun a_host_pad_the_joiner_never_asked_for_is_ignored() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMd, FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("HELLO 3 $sonicEsc host 2 caps=core=picodrive,tag=MD,pad=6"); assertEquals("JOIN", h.readLine(1000))
        h.writeLine("START 2")
        assertEquals("START", h.readLine(1000))
        assertEquals(ClientOutcome.Started("picodrive", 2), job.await())
    }

    @Test fun an_unknown_host_pad_value_is_no_pad() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMd.copy(pad = "auto"), FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("HELLO 3 $sonicEsc host 2 caps=core=picodrive,tag=MD,pad=9"); assertEquals("JOIN", h.readLine(1000))
        h.writeLine("START 2")
        assertEquals("START", h.readLine(1000))
        assertEquals(ClientOutcome.Started("picodrive", 2), job.await())
    }

    // ---- core check, hosting ----

    @Test fun an_auto_host_adopts_the_joiners_core() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostMd, saves = { FakeHostSaves() }) }
        c.writeLine("HELLO 3 $sonicEsc client caps=core=genesis_plus_gx,tag=GPGX"); c.writeLine("JOIN")
        assertEquals("HELLO 3 $sonicEsc host 2 caps=core=genesis_plus_gx,tag=MD", c.readLine(1000))
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("genesis_plus_gx", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    @Test fun a_pinned_host_turns_another_core_away_naming_its_own() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostMd.copy(pick = "picodrive"), saves = { FakeHostSaves() }) }
        c.writeLine("HELLO 3 $sonicEsc client caps=core=genesis_plus_gx,tag=GPGX"); c.writeLine("JOIN")
        assertEquals("REJECT core-picodrive.MD", c.readLine(1000))
        assertEquals(HostOutcome.Turned("core", "genesis_plus_gx"), hostJob.await())
    }

    private val rubyEsc = "Pokemon${esc}Ruby${esc}(USA)"
    private val hostGbaUsb = HostOffer("Pokemon Ruby (USA)", "GBA", "gpsp", pick = null, usb = true)
    private val joinMgbaUsb = ClientOffer("Pokemon Ruby (USA)", any = false, tag = "MGBA", core = "mgba", pick = null, usb = true)

    @Test fun an_auto_host_keeps_its_core_for_a_phone_joiner_on_auto() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostGbaUsb, saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $rubyEsc client caps=core=mgba,tag=MGBA,auto=1"); c.writeLine("JOIN")
        assertEquals("HELLO 3 $rubyEsc host 2 caps=core=gpsp,tag=GBA", c.readLine(1000))   // its own core, never auto
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("gpsp", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    @Test fun an_auto_host_adopts_a_handheld_joiners_core() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostGbaUsb, saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $rubyEsc client caps=core=mgba,tag=MGBA"); c.writeLine("JOIN")
        assertEquals("HELLO 3 $rubyEsc host 2 caps=core=mgba,tag=GBA", c.readLine(1000))
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("mgba", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    @Test fun phone_to_phone_on_auto_follows_the_host() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostGbaUsb, saves = { error("a link session copies no saves") }) }
        assertEquals(ClientOutcome.Started("gpsp", 2), Wizard.client(c, joinMgbaUsb, FakeSaveSink()))
        assertEquals(HostOutcome.Started("gpsp", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    private val hostGbaWifi = HostOffer("Pokemon Ruby (USA)", "GBA", "gpsp", pick = "gpsp", usb = false, wl = "rfu")

    @Test fun a_pinned_host_links_a_handheld_on_the_other_core_with_the_same_wifi_mode() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostGbaWifi, saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $rubyEsc client caps=core=mgba,tag=MGBA,wl=rfu"); c.writeLine("JOIN")
        assertEquals("HELLO 3 $rubyEsc host 2 caps=core=gpsp,tag=GBA,wl=rfu", c.readLine(1000))
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("gpsp", "10.0.0.2", emptySaves = false, mixed = true, peerWl = "rfu"), hostJob.await())
    }

    @Test fun a_pinned_host_turns_away_the_other_core_in_another_wifi_mode_naming_the_modes() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostGbaWifi, saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $rubyEsc client caps=core=mgba,tag=MGBA,wl=poke"); c.writeLine("JOIN")
        assertEquals("REJECT link-gpsp.rfu.poke", c.readLine(1000))
        assertEquals(HostOutcome.Turned("link", "mgba", ownWl = "rfu", joinerWl = "poke"), hostJob.await())
    }

    @Test fun a_pinned_host_on_the_cable_turns_away_the_other_core_in_a_wifi_only_mode() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostGbaWifi.copy(usb = true, wl = "poke"), saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $rubyEsc client caps=core=mgba,tag=MGBA,wl=poke"); c.writeLine("JOIN")
        assertEquals("REJECT link-gpsp.poke.poke", c.readLine(1000))
        assertEquals(HostOutcome.Turned("link", "mgba", ownWl = "poke", joinerWl = "poke"), hostJob.await())
    }

    @Test fun a_link_mode_reject_names_both_modes_or_wifi() = runTest {
        val joinMgba = ClientOffer("Pokemon Ruby (USA)", any = false, tag = "MGBA", core = "mgba", pick = "mgba", usb = false, wl = "poke")
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMgba.copy(tag = "GBA"), FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("REJECT link-gpsp.rfu.poke")
        assertEquals(
            ClientOutcome.Refused("The other player's game links\nwith the Wireless Adapter,\nthis one with the Pokémon cable.\n\nSet Emulator to gpSP."),
            job.await(),
        )
        val (h2, c2) = PipeChannel.pair()
        val job2 = async { Wizard.client(c2, joinMgba.copy(usb = true, mayRetry = false, pick = null), FakeSaveSink()) }
        h2.readLine(1000)
        h2.writeLine("REJECT link-gpsp.poke.poke")
        assertEquals(
            ClientOutcome.Refused("With two different emulators,\nthis game links only\nover Wi-Fi.\n\nPick the game from the same\nfolder on both devices."),
            job2.await(),
        )
    }

    @Test fun a_link_mode_reject_on_auto_still_retries_with_the_hosts_core() = runTest {
        val joinAuto = ClientOffer("Pokemon Ruby (USA)", any = false, tag = "MGBA", core = "mgba", pick = null, usb = true, wl = "poke")
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinAuto, FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("REJECT link-gpsp.poke.poke")
        assertEquals(ClientOutcome.Retry("gpsp"), job.await())
    }

    @Test fun a_joiner_catches_a_host_in_another_wifi_mode_itself() = runTest {
        val joinMgba = ClientOffer("Pokemon Ruby (USA)", any = false, tag = "MGBA", core = "mgba", pick = "mgba", usb = false, wl = "rfu")
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMgba, FakeSaveSink()) }
        h.readLine(1000)
        h.writeLine("HELLO 3 $rubyEsc host 2 caps=core=gpsp,tag=GBA,wl=aw2")
        assertEquals(
            ClientOutcome.Refused("The other player's game links\nwith the Advance Wars 2 cable,\nthis one with the Wireless Adapter.\n\nSet Emulator to gpSP."),
            job.await(),
        )
    }

    @Test fun a_pinned_host_still_turns_away_the_other_core_with_another_mode() = runTest {
        for (caps in listOf("core=mgba,tag=MGBA,wl=none", "core=mgba,tag=MGBA")) {
            val (h, c) = PipeChannel.pair()
            val hostJob = async { Wizard.host(h, hostGbaWifi, saves = { error("a link session copies no saves") }) }
            c.writeLine("HELLO 3 $rubyEsc client caps=$caps"); c.writeLine("JOIN")
            assertEquals("REJECT core-gpsp.GBA", c.readLine(1000), caps)
            assertEquals(HostOutcome.Turned("core", "mgba"), hostJob.await(), caps)
        }
    }

    private val hostMgbaWifi = HostOffer("Pokemon Ruby (USA)", "MGBA", "mgba", pick = "mgba", usb = false, wl = "rfu")

    @Test fun an_mgba_host_off_the_cable_turns_away_a_joiner_without_wifi_modes() = runTest {
        // Without wl= the joiner would run the real cable over Wi-Fi (gbalink_transport_ok, WizCaps_mgbaNeedsWl).
        for ((hello, core) in listOf("" to null, " caps=core=mgba,tag=MGBA" to "mgba", " caps=core=gpsp,tag=GBA" to "gpsp")) {
            val (h, c) = PipeChannel.pair()
            val hostJob = async { Wizard.host(h, hostMgbaWifi, saves = { error("a link session copies no saves") }) }
            c.writeLine("HELLO 3 $rubyEsc client$hello"); c.writeLine("JOIN")
            assertEquals("REJECT core-mgba.MGBA", c.readLine(1000), hello)
            assertEquals(HostOutcome.Turned("core", core, noWifiModes = true), hostJob.await(), hello)
        }
        // Over the cable the real cable is right.
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostMgbaWifi.copy(usb = true), saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $rubyEsc client caps=core=mgba,tag=MGBA"); c.writeLine("JOIN")
        c.readLine(1000); c.readLine(1000)
        c.writeLine("START")
        assertEquals(HostOutcome.Started("mgba", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    @Test fun an_auto_host_adopting_mgba_off_the_cable_turns_away_a_joiner_without_wifi_modes() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostAuto = HostOffer("Pokemon Ruby (USA)", "GBA", "gpsp", pick = null, usb = false, wl = "rfu")
        val hostJob = async { Wizard.host(h, hostAuto, saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $rubyEsc client caps=core=mgba,tag=MGBA"); c.writeLine("JOIN")
        assertEquals("REJECT core-gpsp.GBA", c.readLine(1000))
        assertEquals(HostOutcome.Turned("core", "mgba", noWifiModes = true), hostJob.await())
    }

    @Test fun a_gpsp_host_off_the_cable_still_takes_a_joiner_without_caps() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostGbaWifi, saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $rubyEsc client"); c.writeLine("JOIN")
        c.readLine(1000); c.readLine(1000)
        c.writeLine("START")
        assertEquals(HostOutcome.Started("gpsp", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    @Test fun an_mgba_joiner_off_the_cable_stops_at_a_host_without_wifi_modes() = runTest {
        val joinMgba = ClientOffer("Pokemon Ruby (USA)", any = false, tag = "MGBA", core = "mgba", pick = "mgba", usb = false, wl = "rfu")
        for (caps in listOf("", " caps=core=mgba,tag=MGBA")) {
            val (h, c) = PipeChannel.pair()
            val job = async { Wizard.client(c, joinMgba, FakeSaveSink()) }
            h.readLine(1000)
            h.writeLine("HELLO 3 $rubyEsc host 2$caps")
            assertEquals(ClientOutcome.Refused(com.nxredux.mobile.netplay.NetplayText.NO_WIFI_MODES), job.await(), caps)
        }
    }

    @Test fun a_same_core_session_is_not_mixed_and_knows_the_peers_mode() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostGbaWifi, saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $rubyEsc client caps=core=gpsp,tag=GBA,wl=poke"); c.writeLine("JOIN")
        c.readLine(1000)
        c.readLine(1000)
        c.writeLine("START")
        assertEquals(HostOutcome.Started("gpsp", "10.0.0.2", emptySaves = false, mixed = false, peerWl = "poke"), hostJob.await())
    }

    @Test fun a_pinned_joiner_links_a_host_on_the_other_core_with_the_same_wifi_mode() = runTest {
        val joinMgba = ClientOffer("Pokemon Ruby (USA)", any = false, tag = "MGBA", core = "mgba", pick = "mgba", usb = false, wl = "rfu")
        for ((hostWl, want) in listOf("rfu" to true, "poke" to false)) {
            val (h, c) = PipeChannel.pair()
            val job = async { Wizard.client(c, joinMgba, FakeSaveSink()) }
            assertEquals("core=mgba,tag=MGBA,wl=rfu", HelloCodec.parse(h.readLine(1000))!!.caps)
            h.writeLine("HELLO 3 $rubyEsc host 2 caps=core=gpsp,tag=GBA,wl=$hostWl")
            if (want) {
                assertEquals("JOIN", h.readLine(1000))
                h.writeLine("START 2")
                assertEquals("START", h.readLine(1000))
                assertEquals(ClientOutcome.Started("mgba", 2, mixed = true, peerWl = "rfu"), job.await())
            } else {
                assertTrue(job.await() is ClientOutcome.Refused, hostWl)
            }
        }
    }

    @Test fun phone_to_phone_mixed_both_pinned_over_wifi() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostGbaWifi, saves = { error("a link session copies no saves") }) }
        val joinMgba = ClientOffer("Pokemon Ruby (USA)", any = false, tag = "MGBA", core = "mgba", pick = "mgba", usb = false, wl = "rfu")
        assertEquals(ClientOutcome.Started("mgba", 2, mixed = true, peerWl = "rfu"), Wizard.client(c, joinMgba, FakeSaveSink()))
        assertEquals(HostOutcome.Started("gpsp", "10.0.0.2", emptySaves = false, mixed = true, peerWl = "rfu"), hostJob.await())
    }

    @Test fun a_pinned_host_and_a_joiner_on_auto_run_the_mixed_rules_of_the_traded_caps() = runTest {
        // The caps named two cores, so both sides run the game's own mode, though the joiner switches to gpSP.
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostGbaWifi, saves = { error("a link session copies no saves") }) }
        val joinAuto = ClientOffer("Pokemon Ruby (USA)", any = false, tag = "MGBA", core = "mgba", pick = null, usb = false, wl = "rfu")
        assertEquals(ClientOutcome.Started("gpsp", 2, mixed = true, peerWl = "rfu"), Wizard.client(c, joinAuto, FakeSaveSink()))
        assertEquals(HostOutcome.Started("gpsp", "10.0.0.2", emptySaves = false, mixed = true, peerWl = "rfu"), hostJob.await())
    }

    @Test fun a_joiner_on_auto_switching_to_a_handheld_hosts_core_keeps_the_handhelds_mixed_rule() = runTest {
        // A handheld mGBA host takes the joiner's gpSP caps as a mixed pair (auto_cable); the switched joiner must match.
        val joinGba = ClientOffer("Pokemon Ruby (USA)", any = false, tag = "GBA", core = "gpsp", pick = null, usb = true, wl = "rfu")
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinGba, FakeSaveSink()) }
        assertEquals("core=gpsp,tag=GBA,wl=rfu,auto=1", HelloCodec.parse(h.readLine(1000))!!.caps)
        h.writeLine("HELLO 3 $rubyEsc host 2 caps=core=mgba,tag=MGBA,wl=rfu"); assertEquals("JOIN", h.readLine(1000))
        h.writeLine("START 2")
        assertEquals("START", h.readLine(1000))
        val out = job.await()
        assertEquals(ClientOutcome.Started("mgba", 2, mixed = true, peerWl = "rfu"), out)
        val session = com.nxredux.mobile.netplay.NetplaySession(
            com.nxredux.mobile.netplay.NetplayRole.CLIENT, "10.0.0.1", "mgba", "gpsp", overUsb = true, mixed = true, peerWl = "rfu",
        )
        assertEquals(mapOf("mgba_link_mode" to "auto_cable"), com.nxredux.mobile.netplay.NetplayLinkOptions.forSession(session, "cable"))
        // Without a shared Wi-Fi mode the same switch is a same-core session.
        val (h2, c2) = PipeChannel.pair()
        val job2 = async { Wizard.client(c2, joinGba.copy(wl = "none"), FakeSaveSink()) }
        h2.readLine(1000)
        h2.writeLine("HELLO 3 $rubyEsc host 2 caps=core=mgba,tag=MGBA,wl=none"); assertEquals("JOIN", h2.readLine(1000))
        h2.writeLine("START 2")
        h2.readLine(1000)
        assertEquals(ClientOutcome.Started("mgba", 2, mixed = false, peerWl = "none"), job2.await())
    }

    @Test fun a_host_keeping_its_core_for_a_joiner_that_sent_the_other_one_runs_the_mixed_rules() = runTest {
        val hostAutoUsb = HostOffer("Pokemon Ruby (USA)", "GBA", "gpsp", pick = null, usb = true, wl = "rfu")
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostAutoUsb, saves = { error("a link session copies no saves") }) }
        c.writeLine("HELLO 3 $rubyEsc client caps=core=mgba,tag=MGBA,wl=rfu,auto=1"); c.writeLine("JOIN")
        assertEquals("HELLO 3 $rubyEsc host 2 caps=core=gpsp,tag=GBA,wl=rfu", c.readLine(1000))
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("gpsp", "10.0.0.2", emptySaves = false, mixed = true, peerWl = "rfu"), hostJob.await())
        // Over the cable a poke game is not a mixed pair: the same-core rules.
        val (h2, c2) = PipeChannel.pair()
        val hostJob2 = async { Wizard.host(h2, hostAutoUsb.copy(wl = "poke"), saves = { error("a link session copies no saves") }) }
        c2.writeLine("HELLO 3 $rubyEsc client caps=core=mgba,tag=MGBA,wl=poke,auto=1"); c2.writeLine("JOIN")
        c2.readLine(1000); c2.readLine(1000)
        c2.writeLine("START")
        assertEquals(HostOutcome.Started("gpsp", "10.0.0.2", emptySaves = false, mixed = false, peerWl = "poke"), hostJob2.await())
    }

    @Test fun a_client_on_auto_sends_auto_1_and_a_pinned_one_does_not() = runTest {
        val sent = mapOf(
            joinMgbaUsb to "core=mgba,tag=MGBA,auto=1",
            joinMgbaUsb.copy(pick = "mgba") to "core=mgba,tag=MGBA",
            joinMgbaUsb.copy(tag = "GBA", core = "gpsp", usb = false) to "core=gpsp,tag=GBA",   // over Wi-Fi GBA has one core
            ClientOffer("Contra (USA)", any = false, tag = "FC", core = "fceumm", pick = null, usb = false) to "core=fceumm,tag=FC",
        )
        for ((offer, caps) in sent) {
            val (h, c) = PipeChannel.pair()
            val job = async { Wizard.client(c, offer, FakeSaveSink()) }
            assertEquals(caps, HelloCodec.parse(h.readLine(1000))!!.caps, offer.toString())
            h.writeLine("REJECT")
            job.await()
        }
    }

    @Test fun a_host_turns_away_a_core_its_tag_does_not_offer() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostSfc, saves = { FakeHostSaves() }) }
        c.writeLine("HELLO 3 $kartEsc client caps=core=fbneo,tag=FBN"); c.writeLine("JOIN")
        assertEquals("REJECT core-snes9x.SFC", c.readLine(1000))
        assertEquals(HostOutcome.Turned("core", "fbneo"), hostJob.await())
    }

    @Test fun host_gates_run_version_game_role_before_core() = runTest {
        val cases = listOf(
            "HELLO 1 $kartEsc client" to "REJECT version",
            "HELLO 3 Other client caps=core=fbneo,tag=FBN" to "REJECT game",
            "HELLO 3 $kartEsc host 2" to "REJECT role",
        )
        for ((line, reply) in cases) {
            val (h, c) = PipeChannel.pair()
            val hostJob = async { Wizard.host(h, hostSfc, saves = { FakeHostSaves() }) }
            c.writeLine(line)
            assertEquals(reply, c.readLine(1000), line)
            assertEquals(HostOutcome.Turned(reply.removePrefix("REJECT ")), hostJob.await(), line)
        }
    }

    @Test fun any_skips_the_game_gate() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostSfc, saves = { FakeHostSaves() }) }
        c.writeLine("HELLO 3 Other client any"); c.writeLine("JOIN")
        assertEquals("HELLO 3 $kartEsc host 2 caps=core=snes9x,tag=SFC", c.readLine(1000))
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("snes9x", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    @Test fun a_line_that_is_not_hello_is_turned_away_without_a_reply() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostSfc, saves = { FakeHostSaves() }) }
        c.writeLine("GOODBYE")
        assertEquals(HostOutcome.Turned(null), hostJob.await())
    }

    // ---- long game names: the handheld reads the game token with %255s, a line is at most 511 bytes ----

    @Test fun a_300_char_rom_name_is_sent_as_a_255_char_token() = runTest {
        val long = "Long Game " + "x".repeat(290)   // 300 chars
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc.copy(game = long, any = true), FakeSaveSink()) }
        val line = h.readLine(1000)
        val token = line.split(' ')[2]
        assertEquals(255, token.length)
        assertEquals(long.take(255).replace(' ', '\u001f'), token)
        assertEquals("HELLO 3 $token client any caps=core=snes9x,tag=SFC,auto=1", line)
        assertTrue(line.encodeToByteArray().size + 1 <= 511)
        h.writeLine("REJECT game")
        job.await()
    }

    @Test fun a_host_with_a_300_char_rom_name_answers_with_a_255_char_token() = runTest {
        val long = "Long Game " + "x".repeat(290)
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostSfc.copy(game = long), saves = { FakeHostSaves() }) }
        c.writeLine("HELLO 3 ${long.replace(' ', '\u001f')} client"); c.writeLine("JOIN")
        val line = c.readLine(1000)
        assertEquals("HELLO 3 ${long.take(255).replace(' ', '\u001f')} host 2 caps=core=snes9x,tag=SFC", line)
        assertTrue(line.length + 1 <= 511)
        assertEquals("START 2", c.readLine(1000))
        c.writeLine("START")
        assertEquals(HostOutcome.Started("snes9x", "10.0.0.2", emptySaves = false), hostJob.await())
    }

    @Test fun a_multibyte_game_token_is_cut_to_255_bytes_on_a_character_boundary() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc.copy(game = "é".repeat(200), any = true), FakeSaveSink()) }
        val token = h.readLine(1000).split(' ')[2]   // PipeChannel reads one char per byte
        assertEquals(254, token.length)              // 127 two-byte characters, never half of one
        h.writeLine("REJECT game")
        job.await()
    }

    // ---- waits ----

    @Test fun a_silent_host_is_no_answer() = runTest {
        val (_, c) = PipeChannel.pair()
        assertEquals(ClientOutcome.Refused("The host did not answer.\n\nPlease try again."), Wizard.client(c, joinSfc, FakeSaveSink()))
    }

    @Test fun a_quiet_host_is_waited_on_twelve_times() = runTest {
        val (h, c) = PipeChannel.pair()
        var waits = 0
        val job = async { Wizard.client(c, joinSfc, FakeSaveSink(), onWaiting = { assertEquals(2, it); waits++ }) }
        h.readLine(1000); h.writeLine("HELLO 3 $kartEsc host 2"); assertEquals("JOIN", h.readLine(1000))
        assertEquals(ClientOutcome.Refused("The host did not answer.\n\nPlease try again."), job.await())
        assertEquals(Wizard.START_WAIT_TRIES, waits)
    }

    @Test fun a_closed_host_stops_the_wait_at_once() = runTest {
        var waits = 0
        val ch = ScriptedChannel(listOf("HELLO 3 $kartEsc host 2"))
        assertEquals(ClientOutcome.Refused("The host did not answer.\n\nPlease try again."), Wizard.client(ch, joinSfc, FakeSaveSink(), onWaiting = { waits++ }))
        assertEquals(1, waits)
    }

    @Test fun a_reject_while_waiting_for_start_shows_its_reason() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc, FakeSaveSink()) }
        h.readLine(1000); h.writeLine("HELLO 3 $kartEsc host 2"); assertEquals("JOIN", h.readLine(1000)); h.writeLine("REJECT sync")
        assertEquals(ClientOutcome.Refused("The host could not share\nits saves."), job.await())
    }

    // ---- JOIN and the question about different files ----

    private val usa = GameCheck("aaaa")
    private val europe = GameCheck("bbbb")

    @Test fun different_game_files_are_asked_about_and_joined_on_yes() = runTest {
        val (h, c) = PipeChannel.pair()
        var told: FilesDiffer? = null
        var asked: FilesDiffer? = null
        val hostJob = async { Wizard.host(h, hostSfc, saves = { FakeHostSaves() }, checkFor = { usa }, onDiffer = { told = it }) }
        assertEquals(ClientOutcome.Started("snes9x", 2), Wizard.client(c, joinSfc, FakeSaveSink(), checkFor = { europe }, ask = { asked = it; true }))
        assertEquals(HostOutcome.Started("snes9x", "10.0.0.2", emptySaves = false), hostJob.await())
        assertEquals(FilesDiffer(game = true, bios = false), asked)
        assertEquals(asked, told)
    }

    @Test fun a_joiner_that_goes_back_sends_no_join() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinSfc, FakeSaveSink(), checkFor = { europe }, ask = { false }) }
        h.readLine(1000)
        h.writeLine("HELLO 3 $kartEsc host 2 caps=core=snes9x,tag=SFC,rc=aaaa")
        assertEquals(ClientOutcome.Declined, job.await())
        assertFailsWith<NetplayIoException> { h.readLine(100) }
    }

    @Test fun a_question_nobody_answers_ends_when_the_host_moves_on() = runTest {
        val (h, c) = PipeChannel.pair()
        val hostJob = async { Wizard.host(h, hostSfc, saves = { error("no saves before JOIN") }, checkFor = { usa }) }
        val out = Wizard.client(c, joinSfc, FakeSaveSink(), checkFor = { europe }, ask = { awaitCancellation() })
        assertEquals(ClientOutcome.Refused("The host stopped waiting.\n\nPlease try again."), out)
        assertEquals(HostOutcome.Turned(null), hostJob.await())
    }

    @Test fun a_game_picked_as_another_one_is_not_asked_about_again_but_its_bios_is() = runTest {
        suspend fun asked(hostCaps: String): FilesDiffer? {
            val (h, c) = PipeChannel.pair()
            var asked: FilesDiffer? = null
            val join = joinMd.copy(game = "Another Game", any = true, tag = "SEGACD")
            val job = async { Wizard.client(c, join, FakeSaveSink(), checkFor = { GameCheck("bbbb", "11--11") }, ask = { asked = it; true }) }
            h.readLine(1000)
            h.writeLine("HELLO 3 $sonicEsc host 2 caps=core=picodrive,tag=SEGACD,$hostCaps"); assertEquals("JOIN", h.readLine(1000))
            h.writeLine("START 2")
            job.await()
            return asked
        }
        assertEquals(null, asked("rc=aaaa,bc=11--11"))
        assertEquals(FilesDiffer(game = false, bios = true), asked("rc=aaaa,bc=22--11"))
    }

    @Test fun a_joiner_that_switches_core_compares_the_bios_of_the_core_it_will_run() = runTest {
        val (h, c) = PipeChannel.pair()
        val job = async { Wizard.client(c, joinMd, FakeSaveSink(), checkFor = { core -> GameCheck(bios = if (core == "picodrive") "11----" else "22----") }, ask = { error("the same BIOS there") }) }
        h.readLine(1000)
        h.writeLine("HELLO 3 $sonicEsc host 2 caps=core=genesis_plus_gx,tag=GPGX,bc=22----"); assertEquals("JOIN", h.readLine(1000))
        h.writeLine("START 2")
        assertEquals(ClientOutcome.Started("genesis_plus_gx", 2), job.await())
    }
}

/** Replies with [lines] in order, then reports the stream closed (EOF), as a socket channel would. */
private class ScriptedChannel(lines: List<String>) : NetplayChannel {
    private val queue = ArrayDeque(lines)
    override val remoteAddress = "10.0.0.1"
    override suspend fun readLine(timeoutMs: Long): String = queue.removeFirstOrNull() ?: throw NetplayIoException("closed")
    override suspend fun writeLine(line: String) {}
    override fun close() {}
}
