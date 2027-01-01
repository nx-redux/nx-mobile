package com.nxredux.mobile.netplay.wizard

import com.nxredux.mobile.netplay.FilesDiffer
import com.nxredux.mobile.netplay.GameCheck
import com.nxredux.mobile.netplay.GbaWifiLink
import com.nxredux.mobile.netplay.NetplayChannel
import com.nxredux.mobile.netplay.NetplayCores
import com.nxredux.mobile.netplay.NetplayIoException
import com.nxredux.mobile.netplay.NetplaySaves
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.netplay.NetplayWire
import com.nxredux.mobile.netplay.RejectReason
import com.nxredux.mobile.tryOr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The handheld's control-channel exchange (nx-redux wizard_net_host.c, wizard_net_client.c), both roles: HELLO 3 with caps,
 * the gates (version, game, role, core; gpSP with mGBA passes only for the same Wi-Fi mode, and mGBA off the cable only
 * with a peer that sent `wl=`, WizCaps_linkMismatch),
 * `REJECT core-<core>.<tag>` (`link-<core>.<wl>.<wl>` when both games are in Wi-Fi modes that can't link), SYNC-READY + `FILE <name>` with an rsync pull,
 * `START 2` / `START`. JOIN follows the joiner's own checks and, when the two sides' files differ, its player's answer.
 * Neither driver throws [NetplayIoException]; neither closes the channel (the caller does).
 * Cable Link over Wi-Fi runs only when this side offers it and the other sends `cl=1`; then [CableLinkExchange] takes
 * the place of the core gates and the save copy, and a side that offers it to one that does not gets
 * `REJECT cablelink`.
 */
object Wizard {
    const val RECV_MS = 5_000L
    const val START_WAIT_TRIES = 12
    /** The host's wait for JOIN, and so the time the joiner's player has to answer. */
    const val JOIN_MS = 60_000L
    const val JOIN = "JOIN"
    const val PULL_MS = 30_000L
    const val FILE_PULL_MS = 15_000L
    const val TOTAL_PULL_MS = 23_000L
    const val MAX_FILES = 32
    /** The other side's NAME line after START: short, as a late one only costs the name. */
    const val NAME_MS = 2_000L

    /** The handheld's `%255s` game field. */
    const val GAME_TOKEN_MAX = 255

    /** [HostOutcome.Turned.reason] for a Cable Link exchange that failed before the saves (hashes or a ROM); never sent. */
    const val GAME_COPY_FAILED = "game"

    /**
     * Answers one joiner. [saves] is asked once the HELLO is answered, never for a link session (when it throws, the
     * joiner gets `REJECT sync`). [onTransfer] follows a Cable Link ROM transfer. [padFor]: the Controller Type to offer
     * for the core the session runs (settings are per core), asked once it is picked; null offers [HostOffer.pad].
     * [checkFor]: the game's check values on the core the session runs; the joiner waits [RECV_MS] meanwhile. [onDiffer]: the joiner's files are others, and its
     * player may be reading the question.
     */
    suspend fun host(
        ch: NetplayChannel,
        offer: HostOffer,
        saves: suspend (core: String) -> HostSaves,
        padFor: (suspend (String) -> String?)? = null,
        checkFor: suspend (core: String) -> GameCheck = { GameCheck.NONE },
        onDiffer: (FilesDiffer) -> Unit = {},
        onSync: () -> Unit = {},
        onTransfer: (CableLinkProgress) -> Unit = {},
    ): HostOutcome {
        try {
            val hello = HelloCodec.parse(ch.readLine(RECV_MS)) ?: return HostOutcome.Turned(null)
            HelloCodec.mismatch(hello, offer.game, Hello.CLIENT, hello.any)?.let { reason ->
                ch.writeLine(Reject(reason).format())
                return HostOutcome.Turned(reason.wire)
            }
            if ((offer.cableLink != null) != hello.cableLink) {
                ch.writeLine(Reject(RejectReason.CABLE_LINK).format())
                return HostOutcome.Turned(RejectReason.CABLE_LINK.wire)
            }
            offer.cableLink?.let { return hostCableLink(ch, offer, it, hello, onTransfer) }
            val picked = NetplayCores.hostRun(
                offer.tag, offer.core, offer.pick, hello.core, hello.tag, hello.auto, offer.usb, offer.wl, hello.wl,
            )
            val noWifiModes = NetplayCores.needsPeerWl(picked ?: offer.core, hello.core, offer.wl, hello.wl, offer.usb)
            if (picked == null || noWifiModes) {
                val link = if (noWifiModes) null else Reject.link(offer.core, offer.wl, hello.core, hello.wl, offer.usb)
                ch.writeLine((link ?: Reject(RejectReason.CORE, offer.core, offer.tag.trim().uppercase())).format())
                if (link != null) return HostOutcome.Turned(RejectReason.LINK.wire, hello.core, ownWl = offer.wl, joinerWl = hello.wl)
                return HostOutcome.Turned(RejectReason.CORE.wire, hello.core, noWifiModes)
            }
            val run = picked
            val mixed = mixedCaps(run, hello.core, offer.wl, hello.wl, offer.usb)
            // The joiner follows the host's Controller Type only when it said it would (`pad=`); else neither side sends one.
            // What went out counts: an element that did not fit is not sent.
            val check = if (NetplayCores.isLink(run)) GameCheck.NONE else checkFor(run)
            val caps = Caps.of(
                run, offer.tag, wl = offer.wl, names = offer.name != null, dcBios = offer.dcBios,
                pad = (if (padFor != null) padFor(run) else offer.pad)?.takeIf { hello.pad != null }, check = check,
            )
            val pad = Caps.value(caps, "pad")
            ch.writeLine(HelloCodec.format(Hello.host(wireGame(offer.game), 2, caps)))
            check.differs(hello.check).let { if (it.any) onDiffer(it) }
            if (ch.readLine(JOIN_MS) != JOIN) return HostOutcome.Turned(null)   // its player went back
            // A link session (GB/GBC/GBA) copies no saves: each player keeps their own, which a trade needs (the
            // handheld's NETPLAY_SYNC_SAVES=0). START follows the JOIN at once.
            val emptySaves = if (NetplayCores.isLink(run)) false else {
                val served = tryOr({
                    sendQuietly(ch, Reject(RejectReason.SYNC).format())
                    return HostOutcome.Turned(RejectReason.SYNC.wire)
                }) { saves(run) }
                try {
                    if (served.files.isNotEmpty() && served.canServe) {
                        val up = tryOr({ false }) { served.start(ch.remoteAddress) }
                        if (!up) {
                            sendQuietly(ch, Reject(RejectReason.SYNC).format())
                            return HostOutcome.Turned(RejectReason.SYNC.wire)
                        }
                        onSync()
                        ch.writeLine("SYNC-READY ${served.files.size}")
                        for (name in served.files) ch.writeLine("FILE ${NetplayWire.escape(name)}")
                        val done = try { ch.readLine(PULL_MS) } catch (e: NetplayIoException) { null }
                        if (done != "SYNC-DONE") return HostOutcome.Turned(RejectReason.SYNC.wire)
                    }
                } finally {
                    served.close()
                }
                served.files.isNotEmpty() && !served.canServe
            }
            ch.writeLine("START 2")
            if (ch.readLine(RECV_MS) != "START") return HostOutcome.Turned(null)
            return HostOutcome.Started(run, ch.remoteAddress, emptySaves, mixed, hello.wl, peerName = tradeNames(ch, offer.name, hello), peerDcBios = hello.dcBios, pad = pad)
        } catch (e: NetplayIoException) {
            return HostOutcome.Turned(null)
        }
    }

    /** The host's side once both HELLOs carried `cl=1`: its HELLO, the exchange, then `START 2` / `START`. */
    private suspend fun hostCableLink(
        ch: NetplayChannel, offer: HostOffer, cl: CableLinkOffer, hello: Hello, onTransfer: (CableLinkProgress) -> Unit,
    ): HostOutcome {
        ch.writeLine(HelloCodec.format(Hello.host(wireGame(offer.game), 2, Caps.of(NetplayCores.CABLE_LINK_CORE, offer.tag, cableLink = true, names = offer.name != null))))
        val setup = when (val r = CableLinkExchange.run(ch, cl, host = true, onTransfer)) {
            is CableLinkExchange.Result.Done -> r.setup
            is CableLinkExchange.Result.Failed -> return HostOutcome.Turned(if (r.beforeSaves) GAME_COPY_FAILED else RejectReason.SYNC.wire)
        }
        ch.writeLine("START 2")
        if (ch.readLine(RECV_MS) != "START") return HostOutcome.Turned(null)
        return HostOutcome.Started(NetplayCores.CABLE_LINK_CORE, ch.remoteAddress, emptySaves = false, cableLink = setup, peerName = tradeNames(ch, offer.name, hello))
    }

    /**
     * Joins a host. Once [SaveSink.begin] has run the sink is always finished with [SaveSink.commit] or [SaveSink.abort],
     * also on cancellation. [onWaiting] gets this device's player number before each 5 s wait for the host to start.
     * [onTransfer] follows a Cable Link ROM transfer. [checkFor]: the game's check values on a core; for
     * [ClientOffer.core] they are asked with the host already waiting [RECV_MS] for the HELLO, so have them ready. [ask]: the player's
     * answer when they are not the host's, true to join anyway; it has [JOIN_MS], then the host has moved on.
     */
    suspend fun client(
        ch: NetplayChannel,
        offer: ClientOffer,
        sink: SaveSink,
        onSync: () -> Unit = {},
        onWaiting: (Int) -> Unit = {},
        onTransfer: (CableLinkProgress) -> Unit = {},
        checkFor: suspend (core: String) -> GameCheck = { GameCheck.NONE },
        ask: suspend (FilesDiffer) -> Boolean = { true },
    ): ClientOutcome {
        offer.cableLink?.let { return clientCableLink(ch, offer, it, onWaiting, onTransfer) }
        val ownCheck = if (NetplayCores.isLink(offer.core)) GameCheck.NONE else checkFor(offer.core)
        var padSent = false
        val reply = try {
            // Auto with a choice: the joiner switches to the host's core, so a phone host on Auto keeps its own (never a host's caps).
            val auto = offer.pick == null && NetplayCores.offered(offer.tag, offer.usb, offer.wl).size > 1
            val caps = Caps.of(offer.core, offer.tag, auto, offer.wl, names = offer.name != null, dcBios = offer.dcBios, pad = offer.pad, check = ownCheck)
            padSent = Caps.value(caps, "pad") != null
            ch.writeLine(HelloCodec.format(Hello.client(wireGame(offer.game), offer.any, caps)))
            ch.readLine(RECV_MS)
        } catch (e: NetplayIoException) {
            return ClientOutcome.Refused(NetplayText.NO_ANSWER)
        }
        Reject.parse(reply)?.let { r ->
            if ((r.reason == RejectReason.CORE || r.reason == RejectReason.LINK) && r.core != null) {
                NetplayCores.joinerRetry(offer.tag, offer.pick, r.core, offer.mayRetry, offer.usb, offer.wl)?.let { return ClientOutcome.Retry(it) }
            }
            return ClientOutcome.Refused(rejectText(r, offer))
        }
        val h = HelloCodec.parse(reply) ?: return ClientOutcome.Refused(NetplayText.NOT_WAITING)
        HelloCodec.mismatch(h, offer.game, Hello.HOST, offer.any)?.let { return ClientOutcome.Refused(NetplayText.reject(it)) }
        // A host that names another core (a phone on Auto): switch on Auto, else stop, sending nothing.
        val picked = NetplayCores.joinerRun(offer.tag, offer.core, offer.pick, h.core, offer.usb, offer.wl, h.wl)
        if (NetplayCores.needsPeerWl(picked ?: offer.core, h.core, offer.wl, h.wl, offer.usb)) return ClientOutcome.Refused(NetplayText.NO_WIFI_MODES)
        val core = picked ?: return ClientOutcome.Refused(
            Reject.link(h.core.orEmpty(), h.wl, offer.core, offer.wl, offer.usb)?.let { linkText(it, offer) }
                ?: NetplayCores.refusal(offer.tag, offer.pick, h.core.orEmpty(), h.tag, offer.usb, offer.wl),
        )
        val mixed = mixedCaps(offer.core, h.core, offer.wl, h.wl, offer.usb)
        if (!NetplayCores.isLink(core)) {
            // The BIOS of the core that will run here, which on Auto may be the host's.
            val differs = (if (core == offer.core) ownCheck else checkFor(core)).differs(h.check)
            // Another game than the host's was the player's own choice: its file is another one, of course.
            val asked = if (offer.any && !NetplayWire.equivalent(h.game, offer.game)) differs.copy(game = false) else differs
            if (asked.any) {
                val goOn = withTimeoutOrNull(JOIN_MS) { ask(asked) } ?: return ClientOutcome.Refused(NetplayText.STOPPED_WAITING)
                if (!goOn) return ClientOutcome.Declined
            }
        }
        var syncing = false
        try {
            ch.writeLine(JOIN)
        } catch (e: NetplayIoException) {
            return ClientOutcome.Refused(NetplayText.STOPPED_WAITING)
        }
        try {
            var line: String? = null
            for (i in 0 until START_WAIT_TRIES) {
                onWaiting(h.player)
                line = try {
                    ch.readLine(RECV_MS)
                } catch (e: NetplayIoException) {
                    if (e.message == NetplayIoException.TIMEOUT) continue else throw e   // closed: stop waiting now
                }
                break
            }
            line ?: return ClientOutcome.Refused(NetplayText.NO_ANSWER)
            Reject.parse(line)?.let { return ClientOutcome.Refused(rejectText(it, offer)) }
            val n = syncReadyCount(line)
            if (n != null) {
                if (n !in 0..MAX_FILES) {
                    sendQuietly(ch, "SYNC-FAIL")
                    return ClientOutcome.Refused(NetplayText.TOO_MANY_SAVES)
                }
                onSync()
                val names = ArrayList<String>(n)
                repeat(n) {
                    val f = try {
                        ch.readLine(RECV_MS)
                    } catch (e: NetplayIoException) {
                        sendQuietly(ch, "SYNC-FAIL")
                        return ClientOutcome.Refused(NetplayText.STOPPED_RESPONDING)
                    }
                    val parts = f.split(' ').filter { it.isNotEmpty() }
                    if (parts.size < 2 || parts[0] != "FILE") {
                        sendQuietly(ch, "SYNC-FAIL")
                        return ClientOutcome.Refused(NetplayText.UNEXPECTED)
                    }
                    val name = NetplayWire.unescape(parts[1])
                    if (!NetplaySaves.isWireName(core, name)) {
                        sendQuietly(ch, "SYNC-FAIL")
                        return ClientOutcome.Refused(NetplayText.UNEXPECTED_FILE)
                    }
                    names += name
                }
                if (names.isNotEmpty() && !sink.canPull) {
                    // Never decline (the handheld's SYNC-DONE without pulling): the host could not tell and would play
                    // its real save against this device's empty copy. Fail the sync; the host turns this joiner away.
                    sendQuietly(ch, "SYNC-FAIL")
                    return ClientOutcome.Refused(NetplayText.COPY_FAILED)
                }
                if (names.isNotEmpty()) {
                    syncing = true
                    sink.begin()
                    if (!pullAll(sink, ch.remoteAddress, names)) {
                        syncing = false
                        sink.abort()
                        sendQuietly(ch, "SYNC-FAIL")
                        return ClientOutcome.Refused(NetplayText.COPY_FAILED)
                    }
                    sink.commit()
                    syncing = false
                }
                ch.writeLine("SYNC-DONE")
                line = ch.readLine(RECV_MS)
                Reject.parse(line)?.let { return ClientOutcome.Refused(rejectText(it, offer)) }
            }
            if (line != "START" && !line.startsWith("START ")) return ClientOutcome.Refused(NetplayText.UNEXPECTED)
            ch.writeLine("START")
            return ClientOutcome.Started(
                core, h.player, mixed = mixed, peerWl = h.wl, peerName = tradeNames(ch, offer.name, h), peerDcBios = h.dcBios, pad = h.pad?.takeIf { padSent },
            )
        } catch (e: CancellationException) {
            if (syncing) sink.abort()
            throw e
        } catch (e: NetplayIoException) {
            if (syncing) {
                sink.abort()
                sendQuietly(ch, "SYNC-FAIL")
                return ClientOutcome.Refused(NetplayText.COPY_FAILED)
            }
            return ClientOutcome.Refused(NetplayText.NO_ANSWER)
        } catch (e: Exception) {
            if (!syncing) throw e   // only the platform sink's file I/O is expected to fail here
            sink.abort()
            sendQuietly(ch, "SYNC-FAIL")
            return ClientOutcome.Refused(NetplayText.COPY_FAILED)
        }
    }

    /** The joiner's side of a Cable Link offer; a host without `cl=1` is told so before this side stops. */
    private suspend fun clientCableLink(
        ch: NetplayChannel, offer: ClientOffer, cl: CableLinkOffer, onWaiting: (Int) -> Unit, onTransfer: (CableLinkProgress) -> Unit,
    ): ClientOutcome {
        try {
            ch.writeLine(HelloCodec.format(Hello.client(wireGame(offer.game), offer.any, Caps.of(NetplayCores.CABLE_LINK_CORE, offer.tag, cableLink = true, names = offer.name != null))))
            val reply = ch.readLine(RECV_MS)
            // A host that knows Cable Link checks `cl=1` right after version, game and role, so any other refusal here
            // (an older phone's or the handheld's core or link-mode gate) means the host is not on Cable Link.
            Reject.parse(reply)?.let { r ->
                val gate = r.reason == RejectReason.VERSION || r.reason == RejectReason.GAME || r.reason == RejectReason.ROLE
                return ClientOutcome.Refused(if (gate) NetplayText.reject(r.reason) else NetplayText.CABLE_LINK_NOT_PICKED)
            }
            val h = HelloCodec.parse(reply) ?: return ClientOutcome.Refused(NetplayText.NOT_WAITING)
            HelloCodec.mismatch(h, offer.game, Hello.HOST, offer.any)?.let { return ClientOutcome.Refused(NetplayText.reject(it)) }
            if (!h.cableLink) {
                sendQuietly(ch, Reject(RejectReason.CABLE_LINK).format())
                return ClientOutcome.Refused(NetplayText.CABLE_LINK_NOT_PICKED)
            }
            onWaiting(h.player)
            val setup = when (val r = CableLinkExchange.run(ch, cl, host = false, onTransfer)) {
                is CableLinkExchange.Result.Done -> r.setup
                is CableLinkExchange.Result.Failed -> return ClientOutcome.Refused(r.message)
            }
            val line = ch.readLine(RECV_MS)
            Reject.parse(line)?.let { return ClientOutcome.Refused(rejectText(it, offer)) }
            if (line != "START" && !line.startsWith("START ")) return ClientOutcome.Refused(NetplayText.UNEXPECTED)
            ch.writeLine("START")
            return ClientOutcome.Started(NetplayCores.CABLE_LINK_CORE, h.player, cableLink = setup, peerName = tradeNames(ch, offer.name, h))
        } catch (e: NetplayIoException) {
            return ClientOutcome.Refused(NetplayText.NO_ANSWER)
        }
    }

    /**
     * gbalink_mixed, from the caps the two sides traded ([sentCore] this side's, [peerCore] the other's), not the cores
     * that end up running: a handheld decides from the caps alone, so a phone that switches on Auto must still run the
     * mixed rules it does. [GbaWifiLink.mixedOk] keeps a peer without the Wi-Fi modes on today's rules.
     */
    private fun mixedCaps(sentCore: String, peerCore: String?, ourWl: String?, peerWl: String?, usb: Boolean): Boolean =
        peerCore != null && peerCore != sentCore && GbaWifiLink.mixedOk(ourWl, peerWl, usb)

    /** Each pull within 15 s and all of them within 23 s (wizard_sync.c); false on a failure or a timeout. */
    private suspend fun pullAll(sink: SaveSink, host: String, names: List<String>): Boolean = tryOr({ false }) {
        withTimeoutOrNull(TOTAL_PULL_MS) {
            names.all { name -> withTimeoutOrNull(FILE_PULL_MS) { sink.pull(host, name); true } == true }
        } == true
    }

    /** The text for a REJECT; `core-<core>[.<tag>]` names the host's emulator, a bare `core` is a plain refusal. */
    private fun rejectText(r: Reject, offer: ClientOffer): String = when {
        r.reason == RejectReason.LINK -> linkText(r, offer)
        r.reason == RejectReason.CORE && r.core != null -> NetplayCores.refusal(offer.tag, offer.pick, r.core, r.tag, offer.usb, offer.wl)
        else -> NetplayText.reject(r.reason)
    }

    /**
     * A link-mode refusal from the host ([r] names its core and mode). The way out on a phone whose Emulator row pins
     * another core that this game offers here is the host's core, as in [NetplayCores.refusal].
     */
    private fun linkText(r: Reject, offer: ClientOffer): String {
        val host = r.core.orEmpty()
        val pinnedAway = offer.pick != null && offer.pick != host && host in NetplayCores.offered(offer.tag, offer.usb, offer.wl)
        val hint = if (pinnedAway) "Set Emulator to ${NetplayCores.name(host)}." else NetplayText.SAME_FOLDER
        return NetplayText.linkModes(theirs = r.wl, ours = r.peerWl, hint = hint)
    }

    /**
     * The game as sent: the handheld reads the token with `%255s`, so at most [GAME_TOKEN_MAX] UTF-8 bytes, cut on a
     * character boundary (escaping is one char for one char). That keeps every HELLO under the 511-byte line limit.
     */
    private fun wireGame(game: String): String {
        var bytes = 0
        var end = 0
        while (end < game.length) {
            val c = game[end]
            val surrogatePair = c.isHighSurrogate() && end + 1 < game.length && game[end + 1].isLowSurrogate()
            val (chars, size) = when {
                surrogatePair -> 2 to 4
                c.code < 0x80 -> 1 to 1
                c.code < 0x800 -> 1 to 2
                else -> 1 to 3
            }
            if (bytes + size > GAME_TOKEN_MAX) break
            bytes += size
            end += chars
        }
        return game.substring(0, end)
    }

    private val LEADING_INT = Regex("^[+-]?[0-9]+")

    /**
     * wiz_parse_sync_ready (`sscanf("%15s %d")`): the count of a `SYNC-READY <n>` line, unvalidated; null for any other
     * line, including one without a number, which then reads as an unexpected reply (no SYNC-FAIL), as on the handheld.
     */
    private fun syncReadyCount(line: String): Int? {
        val f = line.split(' ').filter { it.isNotEmpty() }
        if (f.size < 2 || f[0] != "SYNC-READY") return null
        return LEADING_INT.find(f[1])?.value?.toIntOrNull()
    }

    /**
     * After START, both sides at once: this side's [own] name out, the other's in, when both HELLOs carried `nm=1` (this
     * side sent it exactly when it has a name). Each side writes before it reads, so neither waits on the other. The
     * session is already agreed: a dead channel or a late or bad line only costs the name.
     */
    private suspend fun tradeNames(ch: NetplayChannel, own: String?, peer: Hello): String? {
        if (own == null || !peer.names) return null
        return try {
            ch.writeLine(NameLine.format(own))
            NameLine.parse(ch.readLine(NAME_MS))
        } catch (e: NetplayIoException) {
            null
        }
    }

    /** Best effort: the outcome is decided, a dead channel changes nothing. */
    private suspend fun sendQuietly(ch: NetplayChannel, line: String) {
        try { ch.writeLine(line) } catch (_: NetplayIoException) {}
    }
}
