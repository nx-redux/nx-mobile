package com.nxredux.mobile.ui

import com.nxredux.mobile.moonlight.MoonlightAddResult
import com.nxredux.mobile.moonlight.MoonlightApp
import com.nxredux.mobile.moonlight.MoonlightAppsEnd
import com.nxredux.mobile.moonlight.MoonlightController
import com.nxredux.mobile.moonlight.MoonlightHost
import com.nxredux.mobile.moonlight.MoonlightHostState
import com.nxredux.mobile.moonlight.MoonlightPairResult
import com.nxredux.mobile.moonlight.StreamMenuAction
import com.nxredux.mobile.moonlight.StreamMenuState
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** What a PC's menu offers ([moonlightHostActions]). */
enum class MoonlightHostAction(val label: String) {
    PAIR("Pair with PC"), RESUME("Resume session"), QUIT("Quit session"), APPS("Open apps"), ALL_APPS("View all apps"),
    WAKE("Send Wake-on-LAN request"), TEST("Test network connection"), DETAILS("View details"), DELETE("Delete PC"),
    EOL("NVIDIA GameStream end-of-service"),
}

/** What an app's menu offers ([moonlightAppActions]). */
enum class MoonlightAppAction(val label: String) {
    START("Start"), RESUME("Resume session"), DISCONNECT("Disconnect"), QUIT("Quit session"), QUIT_AND_START("Quit running app and start"),
    HIDE("Hide app"), SHOW("Show app"), DETAILS("View details"),
}

/** The question a [MoonlightModal.Confirm] asks. */
enum class MoonlightConfirm { DELETE, QUIT, QUIT_AND_START }

/** What lies over a Moonlight page; every one takes the pad while it is up. */
sealed interface MoonlightModal {
    data class HostMenu(val host: MoonlightHost, val actions: List<MoonlightHostAction>, val index: Int = 0) : MoonlightModal
    data class AppMenu(val app: MoonlightApp, val actions: List<MoonlightAppAction>, val index: Int = 0) : MoonlightModal
    /** Pairing with [host]: type [pin] on the PC. B gives up waiting. */
    data class Pin(val host: MoonlightHost, val pin: String) : MoonlightModal
    /** The address prompt of Add PC, [draft] as typed. */
    data class Add(val draft: String = "") : MoonlightModal
    data class Confirm(val what: MoonlightConfirm, val host: MoonlightHost, val app: MoonlightApp? = null) : MoonlightModal
    /** An info page ([lines] are label and value, a blank label a plain line); A closes it. */
    data class Details(val title: String, val lines: List<Pair<String, String>>) : MoonlightModal
    /** An action in flight ([text]); B stops waiting for it. */
    data class Busy(val text: String) : MoonlightModal
}

/** A PC's menu rows for its state, as Moonlight's PC list builds them. */
fun moonlightHostActions(host: MoonlightHost): List<MoonlightHostAction> = buildList {
    when {
        host.state != MoonlightHostState.ONLINE -> add(MoonlightHostAction.WAKE)
        !host.paired -> add(MoonlightHostAction.PAIR)
        else -> {
            if (host.runningAppId != 0) { add(MoonlightHostAction.RESUME); add(MoonlightHostAction.QUIT) }
            add(MoonlightHostAction.APPS)
            add(MoonlightHostAction.ALL_APPS)
        }
    }
    if (host.gameStream) add(MoonlightHostAction.EOL)
    add(MoonlightHostAction.TEST)
    add(MoonlightHostAction.DETAILS)
    add(MoonlightHostAction.DELETE)
}

/** An app's menu rows: the running app resumes or quits, another one can only start by quitting that; a hidden app shows again. */
fun moonlightAppActions(app: MoonlightApp, host: MoonlightHost, streaming: Boolean = false): List<MoonlightAppAction> = buildList {
    when {
        // this device is streaming it now: leave the stream (the app stays up on the PC), or quit the app there
        host.runningAppId == app.id -> { add(if (streaming) MoonlightAppAction.DISCONNECT else MoonlightAppAction.RESUME); add(MoonlightAppAction.QUIT) }
        host.runningAppId != 0 -> add(MoonlightAppAction.QUIT_AND_START)
        else -> add(MoonlightAppAction.START)
    }
    // The running app cannot be hidden (it would vanish from the list while it runs), but a hidden one shows again.
    if (host.runningAppId != app.id || app.hidden) add(if (app.hidden) MoonlightAppAction.SHOW else MoonlightAppAction.HIDE)
    add(MoonlightAppAction.DETAILS)
}

/** The apps a page lists: all of them with [showHidden], else those not hidden; by name (Moonlight's order). */
fun moonlightVisibleApps(apps: List<MoonlightApp>, showHidden: Boolean): List<MoonlightApp> =
    apps.filter { showHidden || !it.hidden }.sortedBy { it.name.lowercase() }

/** The PC list's row count: every PC, then Add PC, Bottom screen (the key editor) and Trackpad and keys (the Controls page). */
internal fun moonlightHostRows(hosts: List<MoonlightHost>): Int = hosts.size + 3

/**
 * Tools → Moonlight: the PC list (A opens a PC's apps, or pairs it, or opens its menu while it is offline; MENU or a
 * long press the PC's menu; X and the last row Add PC) and a PC's apps (A starts one, or opens its menu while another app
 * runs), with the menus, the pairing PIN, the address prompt and the confirms over them. While a page shows, the engine
 * discovers and polls ([MoonlightController.startUpdates]); leaving, or the app going to the background, stops it.
 */
internal class MoonlightScreenController(
    private val scope: CoroutineScope,
    private val screen: MutableStateFlow<Screen>,
    private val selection: MutableStateFlow<ListSelection>,
    private val error: MutableStateFlow<String?>,
    private val notice: (String) -> Unit,
    private val message: (String, String) -> Unit,
    private val openUrl: (String) -> Unit,
    private val ml: MoonlightController,
    /** Opens the Bottom screen page (the trackpad and key buttons of a stream's second screen); the PC list is opened again when it leaves. */
    private val openKeys: () -> Unit,
    /** Back to the Tools tab. */
    private val leave: () -> Unit,
) {
    private var watch: Job? = null
    private var acting: Job? = null
    private var pairing: Job? = null

    /** The PC list's row the open PC's apps came from: B returns to it. */
    private var hostRow = 0

    /** The PC whose stream this menu started: Quit session ends its app. */
    private var streamHost: String? = null

    /**
     * The running stream's own menu ([StreamMenuAction]): its panel's Menu tab, under the picture. One state for the stream's
     * window and the Controls page here; its rows land in [onStreamAction].
     */
    val streamMenu = StreamMenuState(
        listOf(StreamMenuAction.RESUME, StreamMenuAction.NX_MENU, StreamMenuAction.DISCONNECT, StreamMenuAction.QUIT), ::onStreamAction,
    )

    init {
        scope.launch { ml.input.streaming.collect(::onStreaming) }
    }

    /** The Moonlight page the Controls page covers and its lit row: back to it when the Controls page leaves. */
    private var under: Pair<Screen.Moonlight, ListSelection>? = null

    /**
     * A stream connected over a Moonlight page: the Controls page takes its place (the stream's trackpad and keys, as a game's
     * touch screen under its picture), and the pad is the stream's while it shows. The stream ended: the page it covered is back.
     */
    private fun onStreaming(on: Boolean) {
        val s = screen.value
        if (on && s is Screen.Moonlight) toControls()
        else if (!on && s is Screen.MoonlightControls) leaveControls()
        if (!on) streamMenu.close()
    }

    /** The Controls page over the Moonlight page showing (kept to come back to); from any other page, over the one it last covered. */
    private fun toControls() {
        current()?.let {
            under = it.copy(modal = null) to selection.value
            stopWatching()
        }
        screen.value = Screen.MoonlightControls
    }

    /** A row of the stream's menu, chosen there or in the stream's window. */
    fun onStreamAction(action: StreamMenuAction) {
        when (action) {
            StreamMenuAction.RESUME -> Unit
            // the menu the tool was opened from, under the stream, which keeps running ([backToStream] returns)
            StreamMenuAction.NX_MENU -> if (screen.value is Screen.MoonlightControls) { streamMenu.close(); leave() }
            StreamMenuAction.DISCONNECT -> ml.disconnect()
            StreamMenuAction.QUIT -> {
                val uuid = streamHost ?: under?.first?.host?.uuid
                ml.disconnect()
                if (uuid != null) scope.launch { report(ml.quit(uuid)) }
            }
        }
    }

    /**
     * Back from the NX menu to a running stream's controls (Back on the main menu, the stream's own button): the Controls
     * page again, so the stream has the window and the pad. False with no stream, or already there.
     */
    fun backToStream(): Boolean {
        if (!ml.input.streaming.value || screen.value is Screen.MoonlightControls) return false
        toControls()
        return true
    }

    /** Back on the Controls page with no stream, or the stream's end: the Moonlight page it covered, polling again (the PC list if none). */
    fun leaveControls() {
        streamMenu.close()
        val (page, lit) = under ?: return open()
        under = null
        screen.value = page
        selection.value = lit
        startWatching()
    }

    fun open() {
        val hosts = ml.hosts.value
        hostRow = 0
        screen.value = Screen.Moonlight(hosts)
        selection.value = ListSelection(0, moonlightHostRows(hosts))
        startWatching()
    }

    private fun startWatching() {
        ml.startUpdates()
        watch?.cancel()
        watch = scope.launch {
            launch { ml.hosts.collect(::onHosts) }
            launch { ml.apps.collect(::onApps) }
        }
    }

    private fun stopWatching() {
        watch?.cancel()
        watch = null
        ml.stopUpdates()
    }

    /** The app left the foreground (a stream starting, another app): nothing polls behind it. */
    fun onBackground() {
        if (screen.value is Screen.Moonlight) stopWatching()
    }

    /** Back in the foreground over a Moonlight page: it polls again, and the open PC's apps with it. */
    fun onForeground() {
        if (screen.value is Screen.Moonlight && watch == null) startWatching()
    }

    private fun current(): Screen.Moonlight? = screen.value as? Screen.Moonlight

    private fun setModal(m: MoonlightModal?) { current()?.let { screen.value = it.copy(modal = m) } }

    private fun visibleApps(s: Screen.Moonlight): List<MoonlightApp> = s.apps?.let { moonlightVisibleApps(it.apps, s.showHidden) }.orEmpty()

    private fun rowCount(s: Screen.Moonlight): Int = if (s.host == null) moonlightHostRows(s.hosts) else visibleApps(s).size

    private fun onHosts(list: List<MoonlightHost>) {
        val s = current() ?: return
        val open = s.host
        if (open == null) {
            screen.value = s.copy(hosts = list)
            selection.value = selection.value.clampedTo(moonlightHostRows(list))
            return
        }
        val fresh = list.firstOrNull { it.uuid == open.uuid }
        if (fresh == null) {   // deleted while its apps were open
            toHosts(s.copy(hosts = list), hostRowOf(list, open.uuid))
            return
        }
        screen.value = s.copy(hosts = list, host = fresh)
    }

    private fun hostRowOf(list: List<MoonlightHost>, uuid: String): Int = list.indexOfFirst { it.uuid == uuid }.coerceAtLeast(0)

    private fun onApps(apps: com.nxredux.mobile.moonlight.MoonlightApps?) {
        val s = current() ?: return
        val open = s.host ?: return
        if (apps == null || apps.hostUuid != open.uuid) return
        when (apps.end) {
            MoonlightAppsEnd.OFFLINE -> { notice("Lost connection to ${open.name}"); toHosts(s, hostRow); return }
            MoonlightAppsEnd.UNPAIRED -> { notice("${open.name} is not paired"); toHosts(s, hostRow); return }
            null -> Unit
        }
        val next = s.copy(apps = apps)
        screen.value = next
        selection.value = selection.value.copy(count = visibleApps(next).size).let { it.clampedTo(it.count) }
    }

    /** Back to the PC list on [row], the open apps closed. */
    private fun toHosts(s: Screen.Moonlight, row: Int) {
        ml.closeApps()
        hostRow = row
        screen.value = s.copy(host = null, apps = null, showHidden = false, modal = null)
        selection.value = ListSelection(row, moonlightHostRows(s.hosts)).clampedTo(moonlightHostRows(s.hosts))
    }

    private fun openApps(host: MoonlightHost, showHidden: Boolean) {
        val s = current() ?: return
        hostRow = hostRowOf(s.hosts, host.uuid)
        ml.openApps(host.uuid)
        val apps = ml.apps.value?.takeIf { it.hostUuid == host.uuid }
        val next = s.copy(host = host, apps = apps, showHidden = showHidden, modal = null)
        screen.value = next
        selection.value = ListSelection(0, visibleApps(next).size)
    }

    /** B: the modal first, else the apps back to the PCs, else out of Moonlight. */
    fun back(s: Screen.Moonlight) {
        when {
            s.modal != null -> onModalButton(s, s.modal, NxButton.B)
            s.host != null -> toHosts(s, hostRow)
            else -> { stopWatching(); leave() }
        }
    }

    /** A tap on a row of an open menu moves its highlight. */
    fun selectModal(index: Int) {
        when (val m = current()?.modal) {
            is MoonlightModal.HostMenu -> setModal(m.copy(index = index.coerceIn(0, m.actions.lastIndex)))
            is MoonlightModal.AppMenu -> setModal(m.copy(index = index.coerceIn(0, m.actions.lastIndex)))
            else -> Unit
        }
    }

    /** The address prompt's text. */
    fun draft(text: String) {
        val s = current() ?: return
        (s.modal as? MoonlightModal.Add)?.let { screen.value = s.copy(modal = it.copy(draft = text.take(ADDRESS_MAX))) }
    }

    /** The buttons of a Moonlight page; false for anything else (and for none it takes). */
    fun onButton(s: Screen, button: NxButton): Boolean {
        if (s is Screen.MoonlightControls) {
            // The pad is the stream's while one runs, but for MENU: the stream's own menu, which then has the pad until it
            // shuts. With no stream MENU and B leave the page.
            when {
                streamMenu.open -> streamMenu.onButton(button)
                !ml.input.streaming.value -> if (button == NxButton.MENU || button == NxButton.B) leaveControls()
                button == NxButton.MENU -> streamMenu.open(pad = true)
            }
            return true
        }
        if (s !is Screen.Moonlight) return false
        val modal = s.modal
        if (modal != null) { onModalButton(s, modal, button); return true }
        when (button) {
            NxButton.UP -> selection.value = selection.value.up()
            NxButton.DOWN -> selection.value = selection.value.down()
            NxButton.A -> activate(s)
            NxButton.B -> back(s)
            NxButton.MENU -> openMenu(s)
            NxButton.X -> if (s.host == null) setModal(MoonlightModal.Add())
            NxButton.Y -> if (s.host == null) toKeys() else if (ml.input.streaming.value) toControls()
            else -> Unit
        }
        return true
    }

    /** A or a tap on the highlighted row. */
    private fun activate(s: Screen.Moonlight) {
        val row = selection.value.index
        val host = s.host
        if (host == null) {
            val h = s.hosts.getOrNull(row) ?: return when (row) {   // after the PCs: Add PC, Bottom screen, Trackpad and keys
                s.hosts.size -> setModal(MoonlightModal.Add())
                s.hosts.size + 1 -> toKeys()
                else -> toControls()
            }
            when {
                h.state != MoonlightHostState.ONLINE -> openMenu(s)   // offline or refreshing: wake, details, delete
                !h.paired -> pair(h)
                else -> openApps(h, showHidden = false)
            }
            return
        }
        val app = visibleApps(s).getOrNull(row) ?: return
        // Another app running: starting one means quitting that, so the menu asks first.
        if (host.runningAppId != 0) openMenu(s) else start(host, app.id)
    }

    private fun toKeys() {
        stopWatching()
        openKeys()
    }

    private fun openMenu(s: Screen.Moonlight) {
        val row = selection.value.index
        val host = s.host
        if (host == null) {
            val h = s.hosts.getOrNull(row) ?: return
            setModal(MoonlightModal.HostMenu(h, moonlightHostActions(h)))
        } else {
            val app = visibleApps(s).getOrNull(row) ?: return
            setModal(MoonlightModal.AppMenu(app, moonlightAppActions(app, host, ml.input.streaming.value)))
        }
    }

    private fun onModalButton(s: Screen.Moonlight, modal: MoonlightModal, button: NxButton) {
        fun step(index: Int, size: Int) = when (button) {
            NxButton.UP -> (index - 1).coerceAtLeast(0)
            NxButton.DOWN -> (index + 1).coerceAtMost(size - 1)
            else -> index
        }
        when (modal) {
            is MoonlightModal.HostMenu -> when (button) {
                NxButton.UP, NxButton.DOWN -> setModal(modal.copy(index = step(modal.index, modal.actions.size)))
                NxButton.B -> setModal(null)
                NxButton.A -> modal.actions.getOrNull(modal.index)?.let { hostAction(s, modal.host, it) }
                else -> Unit
            }
            is MoonlightModal.AppMenu -> when (button) {
                NxButton.UP, NxButton.DOWN -> setModal(modal.copy(index = step(modal.index, modal.actions.size)))
                NxButton.B -> setModal(null)
                NxButton.A -> modal.actions.getOrNull(modal.index)?.let { appAction(s, modal.app, it) }
                else -> Unit
            }
            is MoonlightModal.Pin -> if (button == NxButton.B) { pairing?.cancel(); ml.cancelPairing(); setModal(null) }
            is MoonlightModal.Add -> when (button) {
                NxButton.A -> add(modal.draft)
                NxButton.B -> setModal(null)
                else -> Unit
            }
            is MoonlightModal.Confirm -> when (button) {
                NxButton.B -> setModal(null)
                NxButton.A -> confirmed(modal)
                else -> Unit
            }
            is MoonlightModal.Details -> if (button == NxButton.A || button == NxButton.B) setModal(null)
            is MoonlightModal.Busy -> if (button == NxButton.B) { acting?.cancel(); setModal(null) }
        }
    }

    private fun hostAction(s: Screen.Moonlight, host: MoonlightHost, action: MoonlightHostAction) {
        when (action) {
            MoonlightHostAction.PAIR -> pair(host)
            MoonlightHostAction.RESUME -> { setModal(null); start(host, host.runningAppId) }
            MoonlightHostAction.QUIT -> setModal(MoonlightModal.Confirm(MoonlightConfirm.QUIT, host))
            MoonlightHostAction.APPS -> openApps(host, showHidden = false)
            MoonlightHostAction.ALL_APPS -> openApps(host, showHidden = true)
            MoonlightHostAction.WAKE -> act("Sending Wake-on-LAN…") { report(ml.wake(host.uuid)) }
            MoonlightHostAction.TEST -> act("Testing the network connection…") { message("Network test", ml.testNetwork()) }
            MoonlightHostAction.DETAILS -> setModal(MoonlightModal.Details(host.name, host.details))
            MoonlightHostAction.DELETE -> setModal(MoonlightModal.Confirm(MoonlightConfirm.DELETE, host))
            MoonlightHostAction.EOL -> { setModal(null); openUrl(GAMESTREAM_EOL_URL) }
        }
    }

    private fun appAction(s: Screen.Moonlight, app: MoonlightApp, action: MoonlightAppAction) {
        val host = s.host ?: return
        when (action) {
            MoonlightAppAction.START -> { setModal(null); start(host, app.id) }
            MoonlightAppAction.RESUME -> { setModal(null); start(host, host.runningAppId) }
            MoonlightAppAction.DISCONNECT -> { setModal(null); ml.disconnect() }
            MoonlightAppAction.QUIT -> setModal(MoonlightModal.Confirm(MoonlightConfirm.QUIT, host, app))
            MoonlightAppAction.QUIT_AND_START -> setModal(MoonlightModal.Confirm(MoonlightConfirm.QUIT_AND_START, host, app))
            MoonlightAppAction.HIDE, MoonlightAppAction.SHOW -> {
                ml.setHidden(host.uuid, app.id, hidden = action == MoonlightAppAction.HIDE)
                setModal(null)
            }
            MoonlightAppAction.DETAILS -> setModal(MoonlightModal.Details(app.name, buildList {
                add("App ID" to app.id.toString())
                add("HDR" to if (app.hdr) "Supported" else "Unknown")
                if (app.hidden) add("Hidden" to "Yes")
            }))
        }
    }

    private fun confirmed(c: MoonlightModal.Confirm) {
        when (c.what) {
            MoonlightConfirm.DELETE -> {
                setModal(null)
                ml.delete(c.host.uuid)
                notice("Deleted ${c.host.name}")
            }
            MoonlightConfirm.QUIT -> act("Quitting…") { report(ml.quit(c.host.uuid)) }
            // Starting the app makes the stream quit the running one first (Moonlight's own behaviour).
            MoonlightConfirm.QUIT_AND_START -> { setModal(null); c.app?.let { start(c.host, it.id) } }
        }
    }

    private fun start(host: MoonlightHost, appId: Int) {
        streamHost = host.uuid
        ml.start(host.uuid, appId)?.let { error.value = it }
    }

    private fun report(o: com.nxredux.mobile.moonlight.MoonlightOutcome) { if (o.ok) notice(o.message) else error.value = o.message }

    /** Runs [block] under a Busy modal; B stops waiting for it and its result (a cancelled [block]) is dropped. */
    private fun act(text: String, block: suspend () -> Unit) {
        if (acting?.isActive == true) return
        setModal(MoonlightModal.Busy(text))
        val job = scope.launch {
            try { block() } finally { if ((current()?.modal as? MoonlightModal.Busy)?.text == text) setModal(null) }
        }
        acting = job
    }

    private fun add(draft: String) {
        val address = draft.trim()
        if (address.isEmpty()) { error.value = "You must enter an IP address"; return }
        act("Adding PC…") {
            when (val r = ml.addHost(address)) {
                is MoonlightAddResult.Added -> notice("Added ${r.name}")
                is MoonlightAddResult.Failed -> error.value = r.message
            }
        }
    }

    private fun pair(host: MoonlightHost) {
        if (pairing?.isActive == true) return
        val pin = ml.newPin()
        setModal(MoonlightModal.Pin(host, pin))
        pairing = scope.launch {
            val result = ml.pair(host.uuid, pin)
            val here = (current()?.modal as? MoonlightModal.Pin)?.takeIf { it.pin == pin } ?: return@launch   // B already left it
            setModal(null)
            when (result) {
                MoonlightPairResult.Paired -> {
                    notice("Paired with ${host.name}")
                    openApps(current()?.hosts?.firstOrNull { it.uuid == here.host.uuid } ?: here.host, showHidden = false)
                }
                MoonlightPairResult.WrongPin -> error.value = "Incorrect PIN"
                MoonlightPairResult.AlreadyInProgress -> error.value = "Pairing already in progress"
                is MoonlightPairResult.Failed -> error.value =
                    if (result.sessionRunning) "Computer is currently in a game. You must close the game before pairing." else "Pairing failed"
                MoonlightPairResult.Offline -> error.value = "Computer is offline"
                MoonlightPairResult.Cancelled -> Unit
                is MoonlightPairResult.Error -> error.value = result.message
            }
        }
    }

    private companion object {
        const val ADDRESS_MAX = 253   // the longest host name
        const val GAMESTREAM_EOL_URL = "https://github.com/moonlight-stream/moonlight-docs/wiki/NVIDIA-GameStream-End-Of-Service-Announcement-FAQ"
    }
}
