package com.nxredux.mobile.netplay.usb

/** What this phone's USB port shows of another phone before any link. [MAYBE]: something hosts this phone, a phone or a computer. [SEEN]: a phone the cable can open now. */
enum class UsbPeer { NONE, MAYBE, SEEN }

/** The cable as a game asks about it. [REFUSED]: it cannot link however often it is tried (denied, another VPN, a version apart). */
enum class UsbAutoLink { IDLE, LINKING, UP, REFUSED }

data class UsbAutoStatus(val peer: UsbPeer, val link: UsbAutoLink)

/**
 * A DS, 3DS or PSP game on the automatic route with a phone on its USB port: when the cable is started for it, and what
 * the link is told ([Cable], the native ndl_cable). Two phones on a cable meet over it; any more meet on the Wi-Fi.
 *
 * The link is told of a phone on the port before the game's wireless comes on, so the first search already waits for
 * the cable; for DS and 3DS the cable itself starts with the wireless. Only a phone in sight counts: something that
 * merely hosts this phone may be a computer, and the phone that sees the other switches it into sight.
 *
 * [withGame] ([NetplayCores.cableWithGame], PSP): the cable starts from the game's start with a phone in sight, and is
 * up only while a phone is on the port. A PSP device is grouped on the network its first login finds, and a second
 * player entering the lobby later would find the first one grouped on the Wi-Fi unless the cable was up before either
 * entered. DS and 3DS rooms relay across both networks, so they need neither. A PSP game already in ad hoc
 * does not start it: that lobby stays on the Wi-Fi, and Android's USB dialogs would take the game out of it. One still
 * looking for the other phone stops there too: linked later, it would take the next player onto the cable alone.
 *
 * Pure: the host asks the cable's owner for [UsbAutoStatus] every second or so and feeds [step].
 */
class DsCableAuto(private val withGame: Boolean = false) {
    enum class Cable(val code: Int) { NONE(0), COMING(1), UP(2) }

    /**
     * [start]: start the cable now (the host asks Android's consent first, and tells [refuse] when it is not given).
     * [stop]: stop the one this game started.
     */
    data class Step(val cable: Cable, val start: Boolean, val stop: Boolean = false)

    private var refused = false
    private var active = false
    private var nextStartMs = 0L
    private var pulled = false
    private var inAdhocSinceMs: Long? = null

    /** The player said no to Android's consent: not asked again in this game. */
    fun refuse() { refused = true }

    /** [wirelessOn]: the game's wireless is on (looking for a room, or in one). */
    fun step(status: UsbAutoStatus, wirelessOn: Boolean, nowMs: Long): Step {
        // A pulled cable reads as up while the cable rides out what may be a brief drop (up to half a minute): a PSP
        // session moved to the Wi-Fi at once loses one relogin, one left on a dead cable the whole wait. Plugged in
        // again meanwhile, it still reads as up on the dead link: two phones only meet again over a new one.
        pulled = withGame && status.link == UsbAutoLink.UP && (pulled || status.peer != UsbPeer.SEEN)
        when (status.link) {
            UsbAutoLink.UP -> {
                active = true
                if (!pulled) return Step(Cable.UP, false)
            }
            UsbAutoLink.REFUSED -> { refused = true; active = false }
            UsbAutoLink.LINKING -> active = true
            UsbAutoLink.IDLE -> if (active) { active = false; nextStartMs = nowMs + RETRY_MS }
        }
        val seen = status.peer == UsbPeer.SEEN && !refused
        inAdhocSinceMs = if (withGame && wirelessOn) inAdhocSinceMs ?: nowMs else null
        val onWifi = inAdhocSinceMs?.let { nowMs - it >= HOLD_MS } == true
        if (status.link == UsbAutoLink.LINKING && onWifi) return Step(Cable.NONE, start = false, stop = true)
        val idle = status.link == UsbAutoLink.IDLE
        val wanted = if (withGame) !wirelessOn else wirelessOn
        val start = seen && idle && wanted && nowMs >= nextStartMs
        if (start) nextStartMs = nowMs + RETRY_MS
        // An idle cable a PSP game in ad hoc will not start must not hold its search.
        val coming = seen && !pulled && !(withGame && idle && !wanted)
        return Step(if (coming) Cable.COMING else Cable.NONE, start)
    }

    companion object {
        /** The pause before a link that ended (or a start that did not take) is tried again. */
        const val RETRY_MS = 5_000L
        /** How long the PSP link holds a game entering ad hoc for a cable that is coming (PSL_CABLE_HOLD_MS). */
        const val HOLD_MS = 6_000L
    }
}
