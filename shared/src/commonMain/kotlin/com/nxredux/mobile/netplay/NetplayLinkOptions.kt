package com.nxredux.mobile.netplay

import com.nxredux.mobile.netplay.usb.UsbHello

/**
 * The core options a link session gives its core before load. GB and GBA as the handheld sets them: nx-redux
 * `gblink.c` (gambatte's link mode, port and the other device's address as 12 digits) and `gbalink_mode.c` (gpSP's
 * `gpsp_serial` and mGBA's `mgba_link_mode` for the transport). Also the DS, 3DS and Dolphin rooms, PSP ad hoc and
 * Cable Link's paired mGBA. Lockstep cores get none.
 */
object NetplayLinkOptions {
    const val GPSP_SERIAL = "gpsp_serial"
    const val GPSP_DEFAULT = "auto"
    const val MGBA_LINK = "mgba_link_mode"
    const val MGBA_DEFAULT = "cable"
    const val GB_MODE = "gambatte_gb_link_mode"
    const val GB_PORT_KEY = "gambatte_gb_link_network_port"
    const val GB_SERVER = "Network Server"
    const val GB_CLIENT = "Network Client"
    /** gambatte re-reads the mode on a variable update: this one stops its network serial (Leave in a GB link session). */
    const val GB_OFF = "Not Connected"
    const val GB_PORT = 56400

    fun gbIpKey(digit: Int) = "gambatte_gb_link_network_server_ip_$digit"

    /** Dolphin's NetPlay match (cores/patches/dolphin/0004): host or join, read once at load. */
    const val DOLPHIN_MODE = "nx_dolphin_netplay"
    const val DOLPHIN_IP = "nx_dolphin_netplay_ip"
    const val DOLPHIN_PORT_KEY = "nx_dolphin_netplay_port"
    const val DOLPHIN_NAME = "nx_dolphin_netplay_name"
    const val DOLPHIN_PORT = 2626

    /**
     * Azahar's room link: host, join, auto, standby or off; the core reads these at load, and the mode again on a variable
     * update (off leaves the room; auto in a session leaves its room and starts the automatic route, reading them all
     * again; auto and standby switch the automatic route on and off).
     */
    const val N3DS_MODE = "nx_3ds_link"
    const val N3DS_IP = "nx_3ds_link_ip"
    const val N3DS_PORT_KEY = "nx_3ds_link_port"
    const val N3DS_NAME = "nx_3ds_link_name"
    /** The Wi-Fi network's broadcast address, for the room search; left out when it is unknown. */
    const val N3DS_BROADCAST = "nx_3ds_link_broadcast"
    const val N3DS_HOST = "host"
    const val N3DS_JOIN = "join"
    const val N3DS_AUTO = "auto"
    /** The link off: the room is left and the game plays on alone for the rest of the launch (DS, 3DS and PSP). */
    const val N3DS_OFF = "off"
    /**
     * Azahar's automatic route with the console's Local Wireless switched off: out of rooms, nothing sent, the game's
     * wireless still followed so switching it on ([N3DS_AUTO]) mid-game finds the game's wireless already on.
     */
    const val N3DS_STANDBY = "standby"
    /** Azahar's default room port. */
    const val N3DS_PORT = 24872

    /**
     * melonDS DS's room link: the same variables as [N3DS_MODE]'s, on its own port. The core reads none of them: the
     * runner holds the room and reads them all again on every variable update, the game paused or not.
     */
    const val NDS_MODE = "nx_nds_link"
    const val NDS_IP = "nx_nds_link_ip"
    const val NDS_PORT_KEY = "nx_nds_link_port"
    const val NDS_NAME = "nx_nds_link_name"
    const val NDS_BROADCAST = "nx_nds_link_broadcast"
    const val NDS_PORT = 24874
    /** The core option for the console's MAC; unset, the firmware's own MAC is kept. */
    const val NDS_MAC_MODE = "melonds_mac_address_mode"

    /** This install's DS MAC from [seed]: Nintendo's prefix and the seed's low three bytes, so two phones never share one. */
    fun ndsMac(seed: Int): String = "00:08:BF:%02X:%02X:%02X".format((seed shr 16) and 0xFF, (seed shr 8) and 0xFF, seed and 0xFF)

    /** The PSP ad hoc link's variables, read by the runner and the PPSSPP core ([pspLink]). */
    const val PSP_MODE = "nx_psp_link"
    const val PSP_IP = "nx_psp_link_ip"
    const val PSP_BROADCAST = "nx_psp_link_broadcast"
    const val PSP_SELF = "nx_psp_link_self"

    /**
     * This install's PSP MAC from [seed], 12 lowercase hex digits: the locally administered prefix 02 (PPSSPP's MAC match
     * ignores the first octet, so the rest carries the seed), a zero octet, then the seed as eight hex digits. The seed is
     * the DS one, drawn below 2^24, so those are a zero octet and its three bytes, and two phones never share one.
     */
    fun pspMac(seed: Int): String = "0200" + (7 downTo 0).map { "0123456789abcdef"[(seed shr (it * 4)) and 0xF] }.joinToString("")

    /**
     * The PPSSPP network options a linked game runs under, forced by the app: WLAN on, no built-in server (the runner's
     * ad hoc server answers), no UPnP, the port offset the link's ports sit behind, and [mac] (12 hex digits) as the console's MAC.
     */
    fun pspNetwork(mac: String): Map<String, String> = buildMap {
        put("ppsspp_enable_wlan", "enabled")
        put("ppsspp_enable_builtin_pro_ad_hoc_server", "disabled")
        put("ppsspp_enable_upnp", "disabled")
        put("ppsspp_port_offset", "10000")
        mac.forEachIndexed { i, c -> put("ppsspp_change_mac_address" + (i + 1).toString().padStart(2, '0'), c.toString()) }
    }

    /**
     * The PSP link's launch variables: [mode] ("auto", "host" or "join"), the host's address for a join ([hostIp]), the
     * Wi-Fi network's [broadcast] address and this device's own address ([self]; always sent together with the broadcast).
     */
    fun pspLink(mode: String, hostIp: String?, broadcast: String?, self: String?): Map<String, String> = buildMap {
        put(PSP_MODE, mode)
        hostIp?.let { put(PSP_IP, it) }
        broadcast?.let { put(PSP_BROADCAST, it) }
        self?.let { put(PSP_SELF, it) }
    }

    /**
     * The options a PSP launch sends for its ad hoc network. Linked, in a sheet session ([sessionOptions], [forSession]'s,
     * whatever [localWireless] says) or outside one with Local Wireless on: WLAN on ([pspNetwork] with [macSeed]'s
     * [pspMac]), the link's variables, and the Wi-Fi [broadcast] and [self] addresses that are known (the runner serves
     * and follows on the Wi-Fi only with its own address, and the cable needs none). A session's own addresses (the
     * cable's) win over the Wi-Fi ones. Otherwise only WLAN off: WLAN on without the link variables would never find the others.
     */
    fun forPsp(sessionOptions: Map<String, String>?, localWireless: Boolean, self: String?, broadcast: String?, macSeed: Int): Map<String, String> {
        val link = when {
            sessionOptions != null -> pspLink(N3DS_AUTO, null, broadcast, self) + sessionOptions
            localWireless -> pspLink(N3DS_AUTO, null, broadcast, self)
            else -> return mapOf("ppsspp_enable_wlan" to "disabled")
        }
        return pspNetwork(pspMac(macSeed)) + link
    }

    /**
     * The variables a PSP sheet session's Disconnect sends: the automatic route, as a launch outside a session would run
     * ([forPsp]), when [localWireless] is on, so the game finds the others again once it leaves and re-enters ad hoc
     * (over the cable when there is no Wi-Fi address); otherwise the link off for the rest of the launch. A join's host
     * address is not sent: the automatic route reads none. A session [overUsb] ran on the cable's addresses, which the
     * runner keeps unless an update replaces them, and on the automatic route it would take them for Wi-Fi ones: each
     * Wi-Fi address not known goes as empty, which the runner reads as none.
     */
    fun pspSessionLeft(localWireless: Boolean, self: String?, broadcast: String?, overUsb: Boolean = false): Map<String, String> =
        if (!localWireless) mapOf(PSP_MODE to N3DS_OFF)
        else if (overUsb) pspLink(N3DS_AUTO, null, broadcast ?: "", self ?: "")
        else pspLink(N3DS_AUTO, null, broadcast, self)

    /**
     * What a linked PSP game's runner is given when the Wi-Fi's address becomes [self] with [broadcast]: both, as
     * variables, when both are known and differ from what it was [given] last (null: none yet, as for a launch without
     * Wi-Fi). Nothing while a sheet session runs over the USB cable ([onCable]): its addresses are the cable's, and an
     * update would replace them with addresses the other end has no route to.
     */
    fun pspWifiUpdate(onCable: Boolean, given: Pair<String, String>?, self: String?, broadcast: String?): Map<String, String> {
        if (onCable || self == null || broadcast == null || given == (self to broadcast)) return emptyMap()
        return mapOf(PSP_SELF to self, PSP_BROADCAST to broadcast)
    }

    /**
     * The variables a DS ([NetplayLinkKind.NDSLINK]) or 3DS ([NetplayLinkKind.N3DSLINK]) sheet session's Disconnect sends:
     * with the console's [localWireless] on, the automatic route's mode and [broadcast] as a launch outside a session sends
     * them ([forSolo]; the name, port and DS MAC are the session's, the same values), out of rooms until the console's
     * Local Wireless is switched on in the game; otherwise the link switched off ([soloLocalWireless]), so switching
     * Local Wireless on later starts the automatic route. Empty for any other link.
     */
    fun dsSessionLeft(kind: NetplayLinkKind, localWireless: Boolean, broadcast: String?): Map<String, String> {
        val (mode, broadcastKey) = when (kind) {
            NetplayLinkKind.NDSLINK -> NDS_MODE to NDS_BROADCAST
            NetplayLinkKind.N3DSLINK -> N3DS_MODE to N3DS_BROADCAST
            else -> return emptyMap()
        }
        if (!localWireless) return soloLocalWireless(if (kind == NetplayLinkKind.N3DSLINK) "azahar" else "melondsds", false)
        return buildMap {
            put(mode, N3DS_AUTO)
            broadcast?.let { put(broadcastKey, it) }
        }
    }

    /**
     * This player's name in Azahar's room: the [player] name in the characters a room takes (ASCII letters, digits,
     * space, dot, underscore, hyphen), then [number] as four digits. The room turns away a second member with the same
     * name, and two devices can carry the same one, hence the number (drawn per launch).
     */
    fun n3dsRoomName(player: String, number: Int): String {
        val base = player.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in " ._-" }.trim().ifEmpty { "Player" }
        return "$base-${(number.mod(10000)).toString().padStart(4, '0')}"
    }

    /**
     * gbalink_serial_option for gpSP: a [mixed] session (the other side runs mGBA) runs the game's own mode whatever is
     * pinned (`auto`, `auto_cable` over USB). Otherwise over USB `auto` is `auto_cable` (real cable unless the game has
     * a wireless adapter); elsewhere `lockstep` is `auto`.
     */
    fun gpspSerial(value: String, overUsb: Boolean, mixed: Boolean): String = when {
        mixed -> if (overUsb) "auto_cable" else "auto"
        overUsb && value == "auto" -> "auto_cable"
        !overUsb && value == "lockstep" -> "auto"
        else -> value
    }

    /**
     * gbalink_serial_option for mGBA in a session ([forSolo] outside one): a peer that sent no `wl=` ([peerHasWl] false:
     * a build without the Wi-Fi modes) speaks only the real cable. A [mixed] session runs the game's own mode, as
     * [gpspSerial]. Otherwise over USB `cable` and `auto` are `auto_cable` (the adapter for a game that has one), and off
     * it `cable` and `auto_cable` are `auto` (the real cable is the lockstep one).
     */
    fun mgbaMode(value: String, overUsb: Boolean, peerHasWl: Boolean, mixed: Boolean): String = when {
        !peerHasWl -> "cable"
        mixed -> if (overUsb) "auto_cable" else "auto"
        overUsb && (value == "auto" || value == "cable") -> "auto_cable"
        !overUsb && (value == "cable" || value == "auto_cable") -> "auto"
        else -> value
    }

    /**
     * gbalink_serial_option outside a session: mGBA's mode matters only in one, and `cable` keeps the core from scanning
     * the ROM for it on every load. Azahar and melonDS DS get their automatic local wireless under [roomName] (null:
     * none), searching for rooms on [broadcast] too; melonDS DS also runs under [ndsMac] when given. With the console's
     * Local Wireless off ([localWireless]) the same variables go with the link switched off ([soloLocalWireless]), so
     * switching it on mid-game needs only the mode. Never saved, like [forSession]'s.
     */
    fun forSolo(
        coreId: String, roomName: String? = null, broadcast: String? = null, ndsMac: String? = null, localWireless: Boolean = true,
    ): Map<String, String> = when (coreId) {
        "mgba" -> mapOf(MGBA_LINK to MGBA_DEFAULT)
        // 3DS local wireless with no session: Azahar finds or opens a room itself once the game turns its wireless on.
        "azahar" -> if (roomName == null) emptyMap() else buildMap {
            putSoloRoom(N3DS_ROOM, coreId, localWireless, roomName, broadcast)
        }
        "melondsds" -> if (roomName == null) emptyMap() else buildMap {
            putSoloRoom(NDS_ROOM, coreId, localWireless, roomName, broadcast)
            ndsMac?.let { put(NDS_MAC_MODE, it) }
        }
        else -> emptyMap()
    }

    /** One console's room link variables: the DS's and the 3DS's differ only in these. */
    private class RoomKeys(
        val mode: String, val name: String, val ip: String, val portKey: String, val port: Int, val broadcast: String,
    )

    private val N3DS_ROOM = RoomKeys(N3DS_MODE, N3DS_NAME, N3DS_IP, N3DS_PORT_KEY, N3DS_PORT, N3DS_BROADCAST)
    private val NDS_ROOM = RoomKeys(NDS_MODE, NDS_NAME, NDS_IP, NDS_PORT_KEY, NDS_PORT, NDS_BROADCAST)

    private fun MutableMap<String, String>.putSoloRoom(
        room: RoomKeys, coreId: String, localWireless: Boolean, roomName: String, broadcast: String?,
    ) {
        putAll(soloLocalWireless(coreId, localWireless))
        put(room.name, roomName)
        put(room.portKey, room.port.toString())
        broadcast?.let { put(room.broadcast, it) }
    }

    private fun MutableMap<String, String>.putSessionRoom(room: RoomKeys, session: NetplaySession, roomName: String?) {
        put(room.portKey, room.port.toString())
        if (session.role == NetplayRole.HOST) {
            put(room.mode, N3DS_HOST)
            put(room.name, roomName ?: "Player 1")
        } else {
            put(room.mode, N3DS_JOIN)
            put(room.name, roomName ?: "Player 2")
            put(room.ip, session.peerIp)
        }
    }

    /**
     * The automatic route's mode outside a session for the console's Local Wireless [on]: at launch ([forSolo]) and when
     * it is switched in the game. Azahar stays ready while off ([N3DS_STANDBY]); melonDS DS's link is made again from
     * its variables on every change, so off is simply off. Empty for any other core.
     */
    fun soloLocalWireless(coreId: String, on: Boolean): Map<String, String> = when (coreId) {
        "azahar" -> mapOf(N3DS_MODE to if (on) N3DS_AUTO else N3DS_STANDBY)
        "melondsds" -> mapOf(NDS_MODE to if (on) N3DS_AUTO else N3DS_OFF)
        else -> emptyMap()
    }

    /** gbalink_link_mode_key: the core option that holds [coreId]'s link mode; null for a core without one. */
    fun modeKey(coreId: String): String? = when (coreId) {
        "gpsp" -> GPSP_SERIAL
        "mgba" -> MGBA_LINK
        else -> null
    }

    private fun defaultMode(coreId: String): String = if (coreId == "mgba") MGBA_DEFAULT else GPSP_DEFAULT

    const val PAIR = "mgba_pair"
    const val PAIR_LOCAL = "mgba_pair_local"
    const val PAIR_OTHER_ROM = "mgba_pair_other_rom"
    const val PAIR_OTHER_SAVE = "mgba_pair_other_save"
    const val PAIR_RTC = "mgba_pair_rtc"
    const val PAIR_BIOS = "mgba_pair_bios"

    /**
     * A Cable Link session's mGBA variables: pair mode, which GBA is this player's, the other GBA's ROM and save (an empty
     * path for none), the session clock and the agreed BIOS. They are not declared core options: the core reads them once
     * at load. The real cable stays the link mode, so the core never scans the ROM for a Wi-Fi mode. Empty outside Cable Link.
     */
    fun forPair(session: NetplaySession): Map<String, String> = if (!session.cableLink) emptyMap() else mapOf(
        PAIR to "ON",
        PAIR_LOCAL to session.localSlot.toString(),
        PAIR_OTHER_ROM to session.otherRomPath,
        PAIR_OTHER_SAVE to session.otherSavePath.orEmpty(),
        PAIR_RTC to session.rtcEpoch.toString(),
        PAIR_BIOS to session.biosMode,
        MGBA_LINK to MGBA_DEFAULT,
    )

    /** "192.168.1.7" -> "192168001007" (each octet zero-padded to 3); null when [ip] is not dotted IPv4. */
    fun ipDigits(ip: String): String? {
        val parts = ip.split('.')
        if (parts.size != 4) return null
        val octets = parts.map { p -> p.takeIf { it.isNotEmpty() && it.length <= 3 && it.all(Char::isDigit) }?.toInt()?.takeIf { it in 0..255 } ?: return null }
        return octets.joinToString("") { it.toString().padStart(3, '0') }
    }

    /** The host's READY mode: the raw [modeKey] value ([own], or the core default); "" for a core without one. */
    fun hostMode(coreId: String, own: String?): String = if (modeKey(coreId) == null) "" else own ?: defaultMode(coreId)

    /**
     * The joiner's mode: the host's from READY ([host]); its own when the host sent none, or in a [mixed] session (the
     * host's value is the other core's option); "" for a core without one.
     */
    fun joinerMode(coreId: String, own: String?, host: String, mixed: Boolean): String = when {
        modeKey(coreId) == null -> ""
        mixed || host.isEmpty() -> own ?: defaultMode(coreId)
        else -> host
    }

    /**
     * The options [session]'s core is launched with; [linkMode]: the agreed raw mode for gpSP or mGBA (null: the default);
     * [roomName]: this player's name in a 3DS or DS link's room ([n3dsRoomName]; null: the role's); [ndsMac]: a DS link's MAC
     * ([ndsMac]; null: the firmware's).
     */
    fun forSession(session: NetplaySession, linkMode: String?, roomName: String? = null, ndsMac: String? = null): Map<String, String> = when (session.linkKind) {
        NetplayLinkKind.GBLINK -> buildMap {
            put(GB_PORT_KEY, GB_PORT.toString())
            put(GB_MODE, if (session.role == NetplayRole.HOST) GB_SERVER else GB_CLIENT)
            // The joiner dials this address; the host lets only it in (all zeros: anyone). Sent together with the mode: the
            // core starts its listener again when the address changes later.
            (ipDigits(session.peerIp) ?: "0".repeat(12)).forEachIndexed { i, d -> put(gbIpKey(i + 1), d.toString()) }
        }
        NetplayLinkKind.NETPACKET -> {
            val mode = linkMode?.ifEmpty { null } ?: defaultMode(session.coreId)
            when (session.coreId) {
                "gpsp" -> mapOf(GPSP_SERIAL to gpspSerial(mode, session.overUsb, session.mixed))
                "mgba" -> mapOf(MGBA_LINK to mgbaMode(mode, session.overUsb, session.peerWl != null, session.mixed))
                else -> emptyMap()
            }
        }
        NetplayLinkKind.N3DSLINK -> buildMap { putSessionRoom(N3DS_ROOM, session, roomName) }
        NetplayLinkKind.NDSLINK -> buildMap {
            putSessionRoom(NDS_ROOM, session, roomName)
            ndsMac?.let { put(NDS_MAC_MODE, it) }
        }
        NetplayLinkKind.DOLPHINLINK -> buildMap {
            put(DOLPHIN_PORT_KEY, DOLPHIN_PORT.toString())
            if (session.role == NetplayRole.HOST) {
                put(DOLPHIN_MODE, N3DS_HOST)
                put(DOLPHIN_NAME, roomName ?: "Player 1")
            } else {
                put(DOLPHIN_MODE, N3DS_JOIN)
                put(DOLPHIN_NAME, roomName ?: "Player 2")
                put(DOLPHIN_IP, session.peerIp)
            }
        }
        NetplayLinkKind.PSPLINK -> {
            val host = session.role == NetplayRole.HOST
            // Over the cable the peer is the other end, so this end is the other cable address; a peer that is neither is
            // not guessed at.
            val self = if (!session.overUsb) null else when (session.peerIp) {
                UsbHello.HOST_IP -> UsbHello.DEVICE_IP
                UsbHello.DEVICE_IP -> UsbHello.HOST_IP
                else -> null
            }
            val broadcast = if (self != null) UsbHello.BROADCAST_IP else null
            if (host) pspLink(N3DS_HOST, null, broadcast, self) else pspLink(N3DS_JOIN, session.peerIp, broadcast, self)
        }
        null -> emptyMap()
    }
}
