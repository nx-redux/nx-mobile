package com.nxredux.mobile.netplay

import com.nxredux.mobile.netplay.usb.UsbFail
import com.nxredux.mobile.netplay.usb.UsbLinkState

/** Netplay copy, worded as the NX Redux handheld wizard (nx-redux wizard_net_client.c / wizard.c). */
object NetplayText {
    const val TITLE = "Netplay"
    const val HOST = "Host Game"
    const val JOIN = "Join Game"
    const val EMULATOR = "Emulator"
    const val AUTO = "Auto"
    const val AUTO_NOTE = "Auto runs the emulator the other device runs"
    const val NEED_WIFI = "Connect to Wi-Fi first"
    const val WIFI_SETTINGS = "Wi-Fi settings"
    const val SAME_WIFI = "Other device must be on the same Wi-Fi"
    const val WAITING_PLAYER = "Waiting for player…"
    const val PLAYER_CONNECTED = "Player connected"
    const val SELECT_HOST = "Select Host"
    const val SEARCHING = "Searching for hosts…"
    const val NO_HOST = "No host found.\n\nMake sure the host has\nstarted hosting first."
    const val SENDING = "Sending saves…"
    const val RECEIVING = "Receiving saves…"
    const val STARTING = "Connected - starting game…"
    const val CONNECTING = "Connecting…"
    /** While the GBA game's link mode is read, before the Role page. */
    const val READING_GAME = "Reading the game…"
    const val HOST_FAILED = "Could not start hosting.\n\nPlease try again."
    const val NO_ANSWER = "The host did not answer.\n\nPlease try again."
    const val NOT_WAITING = "That device is not waiting\nfor a netplay player."
    /** The two sides speak another exchange version (the handheld's text); the host shows it for a moment too. */
    const val VERSION = "The two devices have different\nnetplay versions.\n\nUpdate NX Redux on both devices."
    const val STOPPED_WAITING = "The host stopped waiting.\n\nPlease try again."
    /** The joiner's question when its game or BIOS file is not the host's ([GameCheck]). */
    fun filesDiffer(d: FilesDiffer): String {
        val what = when {
            d.game && d.bios -> "game versions and BIOS files"
            d.game -> "game versions"
            else -> "BIOS files"
        }
        return "Your $what are different, the match may not stay in sync"
    }
    /** The same on the host's waiting page, while the other player answers. */
    fun filesDifferHosting(d: FilesDiffer): String =
        "The ${if (d.game) "game versions" else "BIOS files"} are different.\nWaiting for the other player…"
    const val CONNECT_FAILED = "Connection failed.\n\nThe host may have stopped\nwaiting."
    const val UNEXPECTED = "Unexpected reply from the host."
    const val TOO_MANY_SAVES = "The host offered more saves\nthan expected."
    const val UNEXPECTED_FILE = "The host offered an\nunexpected file."
    const val STOPPED_RESPONDING = "The host stopped responding."
    const val COPY_FAILED = "Could not copy the host's saves."
    /** The Hosting page's one-line status after a joiner's save copy failed (the handheld's two-line notice, on one line). */
    const val SAVE_TRANSFER_FAILED = "Save transfer failed - waiting for another player"
    const val WIFI_LOST = "Wi-Fi disconnected."
    /**
     * One side picked Cable Link over Wi-Fi and the other did not send the capability (an older build, or one that picked
     * another connection: the two look the same on the wire); both screens show it.
     */
    const val CABLE_LINK_NOT_PICKED = "The other phone isn't on Cable Link over Wi-Fi. Pick it on both phones, and update NX Redux if it isn't there."
    const val SENDING_GAME = "Sending game…"
    const val RECEIVING_GAME = "Receiving game…"
    /** The Hosting page's one-line status after a Cable Link ROM exchange failed. */
    const val GAME_TRANSFER_FAILED = "Couldn't send the game - waiting for another player"
    const val CABLE_LINK_COPY_FAILED = "Could not swap games and saves\nwith the other phone.\n\nPlease try again."
    const val GAME_DAMAGED = "The other phone's game\narrived damaged.\n\nPlease try again."
    /** The Connection row's third value, GBA games only. */
    const val CABLE_LINK = "Cable Link over Wi-Fi"
    const val CABLE_LINK_TAB = "Cable Link"
    const val CABLE_LINK_NOTE = "Cable Link runs mGBA on both devices"
    /** A sent or received game's progress on the waiting pages. */
    fun transfer(sending: Boolean, done: Long, total: Long): String {
        val percent = if (total <= 0) 0 else (done * 100 / total).coerceIn(0, 100)
        return "${if (sending) SENDING_GAME else RECEIVING_GAME} $percent%"
    }
    const val CABLE_LINK_ARCHIVE = "Cable Link over Wi-Fi needs the\ngame unzipped.\n\nExtract the .gba file and try again."
    const val CABLE_LINK_READ_FAILED = "Could not read the game\nfor Cable Link over Wi-Fi."
    const val CABLE_LINK_OPEN_FAILED = "Couldn't open the game file.\n\nIt may have been moved or deleted."
    /** In game, while the host's state replaces this phone's after the two games drifted apart. */
    const val SYNCING = "Syncing…"
    const val ENDED_DRIFT = "The two games drifted apart, so the session ended. Your progress up to a few seconds ago is saved."
    const val ENDED_TOO_SLOW = "This phone can't run both games at full speed, so the session ended."
    const val ENDED_PEER_TOO_SLOW = "The other phone can't run both games at full speed, so the session ended."
    /** The in-game menu's footer once a Cable Link session is over (Quit is its only row). */
    const val CABLE_LINK_ENDED = "The Cable Link session is over. Your save is kept up to the last moment both phones agreed on."
    /** The Developer overlay's current input delay in a Cable Link session. */
    fun inputDelay(frames: Int) = "Delay $frames"
    const val CONNECTION = "Connection"
    const val WIFI = "Wi-Fi"
    const val USB_CABLE = "USB Cable"
    const val USB_CONNECT = "Connect the phone to the handheld's bottom port, or to another phone."
    const val USB_STARTING = "Starting USB link…"
    const val USB_VPN_NOTE = "Android will ask to allow a VPN. It only carries the cable link."
    const val USB_NO_LINK = "No USB link.\n\nA handheld: use its bottom port and\npick USB Cable on it.\n\nTwo phones: on one phone, open the USB\nnotification and switch \"USB controlled by\"."
    const val USB_PEER_HOST = "No USB link: the other device took\ncontrol of the USB connection.\n\nOpen this phone's USB notification\nand switch \"USB controlled by\"."
    const val USB_NO_LINK_HANDHELD = "No USB link.\n\nUse the handheld's bottom port and\npick USB Cable on the handheld."
    const val USB_VERSION = "Both devices need the same\nNX Redux version."
    const val USB_VPN_BLOCKED = "Another VPN app is active.\n\nTurn it off to use the USB cable."
    const val USB_LOST = "USB cable disconnected."
    const val USB_UNAVAILABLE = "USB link unavailable\non this device."
    /** VPN consent or USB permission refused (Android reports an always-on VPN's block as a refusal). */
    const val USB_DENIED = "USB Cable needs Android's permission.\n\nIf another VPN app is always on,\nturn it off first."
    /** The Hosting page over the cable: large, then medium. */
    const val USB_ADDRESS = "USB"
    const val USB_CONNECTED = "Connected by USB cable"
    /** A cable failure as the Netplay sheet and Device Sync show it. */
    fun usbFail(f: UsbLinkState.Failed): String = when (f.reason) {
        UsbFail.NO_LINK -> if (f.handheld) USB_NO_LINK_HANDHELD else USB_NO_LINK
        UsbFail.PEER_HOST -> USB_PEER_HOST
        UsbFail.VERSION -> USB_VERSION
        UsbFail.VPN_BLOCKED -> USB_VPN_BLOCKED
        UsbFail.UNSUPPORTED -> USB_UNAVAILABLE
        UsbFail.DENIED -> USB_DENIED
    }
    const val LEAVE_TITLE = "Leave netplay?"
    const val LEAVE_TEXT = "Leaving ends the netplay session."
    const val LINK_DISCONNECT_TEXT = "Disconnect ends the link. You keep playing on your own save."
    const val CONTINUE = "Continue"
    const val LEAVE = "Leave"
    const val DS_DISCONNECT = "Disconnect"
    const val DS_WIRELESS_TEXT = "Disconnect leaves local multiplayer. The game plays on."
    fun dsDisconnectIn(seconds: Int) = "$DS_DISCONNECT (${seconds}s)"
    const val ENDED = "Netplay ended"
    const val ENDED_PLAYS_ON = "The game plays on here, without save states."
    const val MENU_TO_LEAVE = "Press MENU to leave"
    const val MENU_TO_DISCONNECT = "Press MENU to disconnect"
    const val MENU_TO_QUIT = "Press MENU to quit"
    const val LOCAL_WIRELESS = "Local wireless"
    /** The Role page's note on a game with Local Wireless, which [where] turns on. */
    fun localWirelessHint(where: String): String = "Or use the game's own multiplayer: turn on Local Wireless in $where first."
    const val ROLE_HOST = "Host"
    const val ROLE_GUEST = "Guest"
    fun player(n: Int) = "Player $n"
    fun playingWith(name: String) = "Playing with $name"
    const val SYNC_LOCKED_NOTE = "Save states, rewind, fast forward and reset are off so both games stay in sync."
    const val LINK_LOCKED_NOTE = "Save states, rewind, fast forward and reset are off while linked."
    const val ENDED_DETAIL = "The other player left or the connection was lost."
    const val ENDED_COPY = "Netplay ended - progress here won't be saved."
    const val FAILED = "Netplay failed"
    const val OWN_COPY_FAILED = "Could not copy your saves - starting without them."
    const val FAILED_MISMATCH = "Netplay failed - the other device's emulator doesn't match."
    const val FAILED_CONNECT = "Could not reach the other device."
    const val FAILED_TIMEOUT = "The other device stopped responding."
    const val FAILED_IO = "The connection was lost."
    fun waiting(seconds: Int) = "Waiting for the other player… ($seconds s)"
    fun peerPaused(seconds: Int) = "Other player paused ($seconds s)"
    fun usingCopy(coreName: String) = "Using $coreName for this match - progress won't be saved."
    // Wii / GameCube: the Dolphin core's own lines (cores/patches/dolphin/0004), the same text both sides.
    const val DOLPHIN_WAITING = "Waiting for player 2..."
    const val DOLPHIN_COPY_HOST = "Player 2 has a different copy of this game."
    const val DOLPHIN_COPY_JOINER = "The host has a different copy of this game."
    const val DOLPHIN_DESYNC = "Out of sync. Leave and start the match again."
    /** The end dialog's detail after the Dolphin core ended the session; [lastCoreText] is its last on-screen line. */
    fun dolphinEndDetail(lastCoreText: String?): String =
        lastCoreText?.takeIf { it == DOLPHIN_COPY_HOST || it == DOLPHIN_COPY_JOINER } ?: ENDED_DETAIL
    const val SAVES_NOT_COPIED = "Saves not copied - playing on empty saves."
    /** The host runs another emulator (the handheld's wording); [tag] is the host's folder, null when it sent none. */
    fun coreMismatch(name: String, tag: String?): String =
        "The host is using\n${if (tag.isNullOrEmpty()) name else "$name ($tag folder)"}.\n\n$SAME_FOLDER"
    /** This device has the host's emulator, but its Emulator row pins another. */
    fun setEmulator(name: String) = "The host is using $name.\nSet Emulator to $name."
    /** Host or Join over Wi-Fi with the Emulator row pinned to a core that links this game over the cable alone ([name]: mGBA). */
    fun cableOnly(name: String) = "$name links this game over the USB cable only.\n\nPick USB Cable, or another emulator."
    /** Opening the sheet on a device without a USB link for a game that [name] (mGBA) links over the cable alone. */
    fun cableOnlyNoUsb(name: String) = "$name links this game over the USB cable only, which this device does not have."
    /** mGBA off the cable against a side without the Wi-Fi link modes (the handheld's WIZ_NET_MGBA_WL_TEXT). */
    const val NO_WIFI_MODES = "The other device can't link\nmGBA over Wi-Fi.\n\nUpdate it, or use the USB Cable."
    /** The handheld's WIZ_NET_CORE_HINT. */
    const val SAME_FOLDER = "Pick the game from the same\nfolder on both devices."
    /** What a player calls a game's Wi-Fi link mode ([GbaWifiLink] token); "" for none. */
    fun linkModeName(wl: String?): String = when (wl) {
        "rfu" -> "Wireless Adapter"
        "poke" -> "Pokémon cable"
        "aw1" -> "Advance Wars cable"
        "aw2" -> "Advance Wars 2 cable"
        else -> ""
    }
    /**
     * gpSP and mGBA in Wi-Fi modes that can't link (the handheld's `link-` REJECT text): [theirs] the other side's mode,
     * [ours] this one's; the same mode on both only fails over the USB cable. Worded for either side of the refusal.
     */
    fun linkModes(theirs: String?, ours: String?, hint: String = SAME_FOLDER): String =
        if (theirs != ours) "The other player's game links\nwith the ${linkModeName(theirs)},\nthis one with the ${linkModeName(ours)}.\n\n$hint"
        else "With two different emulators,\nthis game links only\nover Wi-Fi.\n\n$hint"
    /** Flashed on the host's Wi-Fi waiting page when a joiner whose game links in another mode was refused. */
    const val LINK_TURNED_AWAY = "A player whose game links in another mode was turned away."
    /** Flashed on the host's waiting page when a joiner on another core was refused. */
    fun coreTurnedAway(name: String) = "A player using $name was turned away."
    fun joinAnyway(host: String, own: String) =
        "The host is running\n${elide(host)}\n\nYou are running\n${elide(own)}\n\nJoin anyway?"
    fun youArePlayer(n: Int) = "You are Player $n\nWaiting for host to start…"
    fun reject(reason: RejectReason): String = when (reason) {
        RejectReason.VERSION -> VERSION
        RejectReason.GAME -> "The host is running a\ndifferent game."
        RejectReason.ROLE -> "Both devices are hosting.\n\nOne of them must join instead."
        RejectReason.SYNC -> "The host could not share\nits saves."
        RejectReason.CABLE_LINK -> CABLE_LINK_NOT_PICKED
        RejectReason.CORE, RejectReason.LINK, RejectReason.OTHER -> "The host refused the connection."
    }
    /** Titles in prompts are cut to 40 characters plus "…" (the handheld's PROMPT_TITLE_MAX). */
    fun elide(title: String): String = if (title.length <= 40) title else title.take(40) + "…"
}
