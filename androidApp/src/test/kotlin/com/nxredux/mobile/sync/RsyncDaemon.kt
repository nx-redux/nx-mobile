package com.nxredux.mobile.sync

import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.TimeUnit

/** This machine's rsync ≥ 3.1, or null (the tests then skip). */
internal fun hostRsync(): String? = listOf("/opt/homebrew/bin/rsync", "/usr/local/bin/rsync", "/usr/bin/rsync").firstOrNull { path ->
    File(path).canExecute() && runCatching {
        val out = ProcessBuilder(path, "--version").redirectErrorStream(true).start().inputStream.bufferedReader().readText()
        Regex("""version (\d+)\.(\d+)""").find(out)?.destructured?.let { (a, b) -> a.toInt() > 3 || (a.toInt() == 3 && b.toInt() >= 1) } == true
    }.getOrDefault(false)
}

/** [args] with the daemon's fixed port swapped for [port]. */
internal fun swapPort(args: List<String>, port: Int) = args.map { it.replace("127.0.0.1:${SyncWire.RSYNC_PORT}/", "127.0.0.1:$port/") }

/**
 * A real rsync daemon for one test, on a free port: a rule inside the test's folder rule (a higher order), whose files
 * hold its log. A failed test prints that log; the daemon ends with the test.
 */
class RsyncDaemon : TestWatcher() {
    private var process: Process? = null
    private var work: File? = null

    /** Starts [bin] with [conf] (its fixed port swapped), its files kept in [work]; the port, once it greets. */
    fun start(bin: String, work: File, conf: String): Int {
        this.work = work
        val port = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val confFile = File(work, "rsyncd.conf").apply { writeText(conf.replace("port = ${SyncWire.RSYNC_PORT}\n", "port = $port\n")) }
        process = ProcessBuilder(bin, "--daemon", "--no-detach", "--config=${confFile.path}")
            .redirectErrorStream(true).redirectOutput(File(work, "daemon.out")).start()
        val deadline = System.currentTimeMillis() + 5_000
        while (!greets(port)) {
            check(System.currentTimeMillis() < deadline) { "daemon did not listen: ${File(work, "daemon.out").readText()}" }
            Thread.sleep(50)
        }
        return port
    }

    /** rsync itself answers on [port]: on a Mac it starts even where another program already has 127.0.0.1's. */
    private fun greets(port: Int): Boolean = runCatching {
        Socket("127.0.0.1", port).use { s ->
            s.soTimeout = 2_000
            s.getInputStream().bufferedReader().readLine().startsWith("@RSYNCD:")
        }
    }.getOrDefault(false)

    override fun failed(e: Throwable, description: Description) {
        val files = work?.listFiles { f -> f.name == "daemon.out" || f.extension == "log" }.orEmpty()
        System.err.println("${description.methodName}: rsync daemon alive = ${process?.isAlive}\n" + files.joinToString("\n") { "--- ${it.name}\n${it.readText()}" })
    }

    override fun finished(description: Description) {
        process?.let { it.destroy(); if (!it.waitFor(5, TimeUnit.SECONDS)) it.destroyForcibly() }
    }
}
