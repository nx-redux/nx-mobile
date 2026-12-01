package com.nxredux.mobile.nexlocal

import java.net.InetAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalOnlineTest {
    private val running = ArrayList<LocalOnline>()
    @AfterTest fun stop() = running.forEach { it.stop() }

    @Test fun announceRoundTrips() {
        val a = HostAnnounce("192.168.1.13", 1234L, 2, 99L)
        assertEquals(a, HostAnnounce.decode(a.encode()))
        assertNull(HostAnnounce.decode("hello".toByteArray()))
    }

    @Test fun electionPrefersPlayersThenAgeThenId() {
        val old = HostAnnounce("a", 60_000, 0, 1)
        val young = HostAnnounce("b", 5_000, 0, 2)
        assertTrue(HostElection.better(old, young))
        assertTrue(HostElection.better(young.copy(players = 1), old), "players come first")
        assertTrue(HostElection.better(old.copy(id = 5), old), "the higher id on a tie")
        assertTrue(HostElection.better(old.copy(servingMs = 60_500, id = 1), old.copy(id = 2)).not(), "within a second: the id")
        assertEquals("a", HostElection.best(listOf(young, old))?.address)
    }

    private class FakeServer : LocalOnline.Serving {
        @Volatile var stopped = false
        override fun players() = 0
        override fun stop() { stopped = true }
    }

    // Both on one machine: distinct addresses as names, each on its own port announcing to the other's over the loopback.
    private fun device(name: String, id: Long, port: Int, other: Int, servers: MutableList<FakeServer>, hosts: MutableList<String>, listenMs: Long = 300) =
        LocalOnline(name, InetAddress.getLoopbackAddress(), id, Log(verbose = false), { synchronized(hosts) { hosts += it } },
            server = { FakeServer().also { synchronized(servers) { servers += it } } }, port = port, announcePort = other,
            listenMs = listenMs, listenJitterMs = 0).also { running += it }

    @Test fun secondDeviceFollowsTheFirst() {
        val s1 = ArrayList<FakeServer>(); val h1 = ArrayList<String>()
        val s2 = ArrayList<FakeServer>(); val h2 = ArrayList<String>()
        val first = device("10.0.0.1", 1, 61098, 61099, s1, h1)
        assertEquals("10.0.0.1", first.start(), "alone: serves")
        Thread.sleep(1200)   // an announcement goes out
        val second = device("10.0.0.2", 2, 61099, 61098, s2, h2)
        assertEquals("10.0.0.1", second.start(), "follows the serving device")
        assertTrue(s2.isEmpty(), "the second never served")
    }

    @Test fun twoServingDevicesSettleOnOne() {
        // Both serve at once (neither heard the other while listening); they settle on one of them.
        val s1 = ArrayList<FakeServer>(); val h1 = ArrayList<String>()
        val s2 = ArrayList<FakeServer>(); val h2 = ArrayList<String>()
        // no listening at all: both serve before either can hear the other
        val first = device("10.0.0.1", 1, 61198, 61199, s1, h1, listenMs = 0)
        val second = device("10.0.0.2", 2, 61199, 61198, s2, h2, listenMs = 0)
        first.start(); second.start()
        assertEquals(1, s1.size); assertEquals(1, s2.size)
        val deadline = System.currentTimeMillis() + 5000
        while (System.currentTimeMillis() < deadline && first.host != second.host) Thread.sleep(100)
        assertEquals(first.host, second.host, "one device serves both")
        val loser = if (first.host == "10.0.0.1") s2 else s1
        assertTrue(loser.isNotEmpty() && loser.all { it.stopped }, "the other stopped its server")
    }

    @Test fun idleServerStops() {
        val servers = ArrayList<FakeServer>()
        val idle = java.util.concurrent.atomic.AtomicBoolean(false)
        val o = LocalOnline("10.0.0.1", InetAddress.getLoopbackAddress(), 1, Log(verbose = false), {},
            server = { FakeServer().also { servers += it } }, port = 61298, announcePort = 61299, listenMs = 100,
            idleMs = 500, onIdle = { idle.set(true) }).also { running += it }
        o.start()
        val deadline = System.currentTimeMillis() + 3000
        while (System.currentTimeMillis() < deadline && !idle.get()) Thread.sleep(50)
        assertTrue(idle.get(), "told")
        assertTrue(servers.single().stopped, "the server stopped")
    }

    @Test fun aServerOnlyForTheGamesItAnswers() {
        assertTrue(GameServerConfig.supports(0x000500001010EC00L), "Mario Kart 8 (USA)")
        assertTrue(GameServerConfig.supports(0x000500001010ED00L), "Mario Kart 8 (Europe)")
        assertTrue(GameServerConfig.supports(0x000500001010EB00L), "Mario Kart 8 (Japan)")
        assertTrue(!GameServerConfig.supports(0x0005000010101C00L), "another game")
        assertEquals("25dbf96a", GameServerConfig.forTitle(0x000500001010EC00L, "1.2.3.4")?.accessKey)
    }

    @Test fun aServerThatCannotStartIsNotReportedAsServing() {
        val hosts = ArrayList<String>()
        val o = LocalOnline("10.0.0.1", InetAddress.getLoopbackAddress(), 1, Log(verbose = false), { hosts += it },
            server = { throw java.net.BindException("taken") }, port = 61398, announcePort = 61399, listenMs = 0, listenJitterMs = 0)
            .also { running += it }
        assertNull(o.start(), "no server, none heard")
        assertTrue(hosts.isEmpty(), "the game is not pointed at it")
    }

    @Test fun stoppedWhileListeningServesNothing() {
        val servers = ArrayList<FakeServer>()
        val o = LocalOnline("10.0.0.1", InetAddress.getLoopbackAddress(), 1, Log(verbose = false), {},
            server = { FakeServer().also { servers += it } }, port = 61498, announcePort = 61499, listenMs = 2000, listenJitterMs = 0)
        val t = Thread { o.start() }.apply { start() }
        Thread.sleep(200)
        o.stop(); t.join(3000)
        assertTrue(servers.isEmpty(), "no server after the stop")
    }

    @Test fun aFollowerThatCannotServeWhenItsHostLeavesBacksOffAndSaysSo() {
        // the first serves; the second follows it and cannot start a server of its own
        val s1 = ArrayList<FakeServer>(); val h1 = ArrayList<String>()
        val first = device("10.0.0.1", 1, 61598, 61599, s1, h1)
        first.start()
        Thread.sleep(1200)
        val attempts = java.util.concurrent.atomic.AtomicInteger()
        val lost = java.util.concurrent.atomic.AtomicBoolean(false)
        val second = LocalOnline("10.0.0.2", InetAddress.getLoopbackAddress(), 2, Log(verbose = false), {},
            server = { attempts.incrementAndGet(); throw java.net.BindException("taken") }, port = 61599, announcePort = 61598,
            listenMs = 300, listenJitterMs = 0, onNoServer = { lost.set(true) }).also { running += it }
        assertEquals("10.0.0.1", second.start())
        first.stop()
        Thread.sleep(LocalOnline.LOST_MS + 3000)
        assertTrue(lost.get(), "told there is no server")
        assertTrue(attempts.get() <= 2, "retries backed off: ${attempts.get()} attempts")
    }
}
