package com.nxredux.mobile.ui

import com.nxredux.mobile.moonlight.MoonlightAddResult
import com.nxredux.mobile.moonlight.MoonlightApp
import com.nxredux.mobile.moonlight.MoonlightApps
import com.nxredux.mobile.moonlight.MoonlightAppsEnd
import com.nxredux.mobile.moonlight.MoonlightController
import com.nxredux.mobile.moonlight.MoonlightHost
import com.nxredux.mobile.moonlight.MoonlightHostState
import com.nxredux.mobile.moonlight.MoonlightOption
import com.nxredux.mobile.moonlight.MoonlightOutcome
import com.nxredux.mobile.moonlight.MoonlightPairResult
import com.nxredux.mobile.moonlight.MoonlightSettings
import com.nxredux.mobile.moonlight.StreamMenuAction
import com.nxredux.mobile.moonlight.StreamMenuState
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun host(
    uuid: String, name: String = uuid, state: MoonlightHostState = MoonlightHostState.ONLINE, paired: Boolean = true,
    running: Int = 0, gameStream: Boolean = false,
) = MoonlightHost(uuid, name, state, paired, "192.168.1.${uuid.length}", running, canWake = true, gameStream = gameStream)

private fun app(id: Int, name: String, hidden: Boolean = false, running: Boolean = false) = MoonlightApp(id, name, hdr = false, running = running, hidden = hidden, art = null)

class MoonlightMenusTest {
    @Test fun anOfflinePcOffersWakingItNotStreaming() {
        val actions = moonlightHostActions(host("a", state = MoonlightHostState.OFFLINE))
        assertEquals(MoonlightHostAction.WAKE, actions.first())
        assertTrue(MoonlightHostAction.APPS !in actions && MoonlightHostAction.PAIR !in actions)
        assertEquals(listOf(MoonlightHostAction.TEST, MoonlightHostAction.DETAILS, MoonlightHostAction.DELETE), actions.drop(1))
    }

    @Test fun anOnlinePcThatIsNotPairedOffersPairing() {
        assertEquals(MoonlightHostAction.PAIR, moonlightHostActions(host("a", paired = false)).first())
    }

    @Test fun aPairedPcWithASessionResumesOrQuitsItBeforeListingApps() {
        val actions = moonlightHostActions(host("a", running = 3))
        assertEquals(listOf(MoonlightHostAction.RESUME, MoonlightHostAction.QUIT, MoonlightHostAction.APPS, MoonlightHostAction.ALL_APPS), actions.take(4))
    }

    @Test fun onlyGameStreamHostsLinkTheEndOfServiceNotice() {
        assertTrue(MoonlightHostAction.EOL in moonlightHostActions(host("a", gameStream = true)))
        assertTrue(MoonlightHostAction.EOL !in moonlightHostActions(host("a")))
    }

    @Test fun anAppMenuStartsWhenNothingRunsResumesTheRunningOneAndQuitsToStartAnother() {
        val none = host("a")
        assertEquals(MoonlightAppAction.START, moonlightAppActions(app(1, "Desktop"), none).first())
        val running = host("a", running = 1)
        assertEquals(listOf(MoonlightAppAction.RESUME, MoonlightAppAction.QUIT), moonlightAppActions(app(1, "Desktop", running = true), running).take(2))
        assertEquals(MoonlightAppAction.QUIT_AND_START, moonlightAppActions(app(2, "Steam"), running).first())
    }

    @Test fun theRunningAppCannotBeHiddenButAHiddenOneCanBeShown() {
        val running = host("a", running = 1)
        assertTrue(moonlightAppActions(app(1, "Desktop", running = true), running).none { it == MoonlightAppAction.HIDE || it == MoonlightAppAction.SHOW })
        assertTrue(MoonlightAppAction.SHOW in moonlightAppActions(app(2, "Steam", hidden = true), host("a")))
        assertTrue(MoonlightAppAction.HIDE in moonlightAppActions(app(2, "Steam"), host("a")))
    }

    @Test fun hiddenAppsLeaveTheListUnlessAskedForAndEveryListIsByName() {
        val all = listOf(app(1, "steam"), app(2, "Desktop", hidden = true), app(3, "Hades"))
        assertEquals(listOf("Hades", "steam"), moonlightVisibleApps(all, showHidden = false).map { it.name })
        assertEquals(listOf("Desktop", "Hades", "steam"), moonlightVisibleApps(all, showHidden = true).map { it.name })
    }

    @Test fun aPcRowSaysWhetherItAnswersWhetherItIsPairedAndWhereItIs() {
        assertEquals("Offline", moonlightHostLine(host("a", state = MoonlightHostState.OFFLINE)).text)
        assertEquals("Refreshing…", moonlightHostLine(host("a", state = MoonlightHostState.UNKNOWN)).text)
        assertTrue(moonlightHostLine(host("a", paired = false)).text.endsWith("Not paired"))
        assertTrue(moonlightHostLine(host("a", running = 2)).text.endsWith("Session in progress"))
        assertEquals("Online · 192.168.1.1", moonlightHostLine(host("a")).text)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MoonlightScreenControllerTest {
    private class FakeMoonlight : MoonlightController {
        override val hosts = MutableStateFlow<List<MoonlightHost>>(emptyList())
        override val apps = MutableStateFlow<MoonlightApps?>(null)
        val calls = mutableListOf<String>()
        var pairResult: CompletableDeferred<MoonlightPairResult> = CompletableDeferred()
        var addResult: MoonlightAddResult = MoonlightAddResult.Added("Mock PC")
        var startError: String? = null
        override fun startUpdates() { calls += "start-updates" }
        override fun stopUpdates() { calls += "stop-updates" }
        override suspend fun addHost(address: String): MoonlightAddResult { calls += "add $address"; return addResult }
        override fun newPin() = "4321"
        override suspend fun pair(uuid: String, pin: String): MoonlightPairResult { calls += "pair $uuid $pin"; return pairResult.await() }
        override fun cancelPairing() { calls += "cancel-pairing" }
        override suspend fun wake(uuid: String): MoonlightOutcome { calls += "wake $uuid"; return MoonlightOutcome(true, "waking") }
        override fun delete(uuid: String) { calls += "delete $uuid"; hosts.value = hosts.value.filter { it.uuid != uuid } }
        override fun openApps(uuid: String) { calls += "open-apps $uuid" }
        override fun closeApps() { calls += "close-apps"; apps.value = null }
        override fun disconnect() { calls += "disconnect" }
        override fun setHidden(uuid: String, appId: Int, hidden: Boolean) { calls += "hidden $uuid $appId $hidden" }
        override fun start(uuid: String, appId: Int): String? { calls += "start $uuid $appId"; return startError }
        override suspend fun quit(uuid: String): MoonlightOutcome { calls += "quit $uuid"; return MoonlightOutcome(true, "quit") }
        override suspend fun testNetwork(): String { calls += "test"; return "ok" }
        override val settings = object : MoonlightSettings {
            override fun options(): List<MoonlightOption> = emptyList()
            override fun set(key: String, valueId: String) = Unit
            override fun resetOnScreenControls() = Unit
            override fun resetStreaming() = Unit
        }
        val live = MutableStateFlow(false)
        override val input = object : com.nxredux.mobile.moonlight.StreamInput {
            override val streaming: StateFlow<Boolean> get() = live
            override fun mouseMove(dx: Int, dy: Int) = Unit
            override fun mouseButton(button: com.nxredux.mobile.moonlight.MouseButton, down: Boolean) = Unit
            override fun scroll(vertical: Int, horizontal: Int) = Unit
            override fun key(vk: Int, down: Boolean) = Unit
            override fun text(text: String) = Unit
            override fun toggleKeyboard() = Unit
        }
        override val panelPrefs = object : com.nxredux.mobile.moonlight.StreamPanelPrefs {
            override val trackpad = MutableStateFlow(com.nxredux.mobile.moonlight.TrackpadSettings())
            override val startTab = com.nxredux.mobile.moonlight.StreamPanelTab.TRACKPAD
            override fun rememberTab(tab: com.nxredux.mobile.moonlight.StreamPanelTab) = Unit
        }
        override val pad = object : com.nxredux.mobile.moonlight.PadButtons {
            override val buttons = MutableStateFlow(com.nxredux.mobile.moonlight.DEFAULT_PAD_BUTTONS)
            override fun set(buttons: List<com.nxredux.mobile.moonlight.PadButton>) { this.buttons.value = buttons }
            override fun reset() { buttons.value = com.nxredux.mobile.moonlight.DEFAULT_PAD_BUTTONS }
        }
    }

    private class Rig(val ml: FakeMoonlight, val scope: CoroutineScope) {
        val screen = MutableStateFlow<Screen>(Screen.Systems(emptyList()))
        val selection = MutableStateFlow(ListSelection(0, 0))
        val error = MutableStateFlow<String?>(null)
        val notices = mutableListOf<String>()
        val messages = mutableListOf<Pair<String, String>>()
        var left = 0
        var keys = 0
        val c = MoonlightScreenController(scope, screen, selection, error, { notices += it }, { t, m -> messages += t to m }, {}, ml, { keys++ }, leave = { left++ })
        val page: Screen.Moonlight get() = screen.value as Screen.Moonlight
        fun press(vararg buttons: NxButton) = buttons.forEach { c.onButton(screen.value, it) }
    }

    private suspend fun kotlinx.coroutines.test.TestScope.rig(ml: FakeMoonlight = FakeMoonlight(), body: suspend Rig.() -> Unit) {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + SupervisorJob())
        try { Rig(ml, scope).body() } finally { scope.cancel() }
    }

    @Test fun openingStartsDiscoveryAndListsThePcsThenAddPcBottomScreenAndControlsRows() = runTest {
        rig(FakeMoonlight().apply { hosts.value = listOf(host("a"), host("bb")) }) {
            c.open()
            assertEquals(listOf("start-updates"), ml.calls)
            assertEquals(listOf("a", "bb"), page.hosts.map { it.uuid })
            assertEquals(5, selection.value.count)
        }
    }

    @Test fun aPcFoundLaterJoinsTheOpenListAndKeepsTheRowCount() = runTest {
        rig {
            c.open()
            assertEquals(3, selection.value.count)
            ml.hosts.value = listOf(host("a"))
            assertEquals(4, selection.value.count)
            assertEquals(listOf("a"), page.hosts.map { it.uuid })
        }
    }

    @Test fun aConnectedStreamPutsTheControlsOverTheMoonlightPageAndItsEndBringsThatPageBack() = runTest {
        rig(FakeMoonlight().apply { hosts.value = listOf(host("a"), host("b")) }) {
            c.open()
            press(NxButton.DOWN)
            val lit = selection.value
            ml.live.value = true
            assertEquals(Screen.MoonlightControls, screen.value)
            ml.live.value = false
            assertTrue(screen.value is Screen.Moonlight)
            assertEquals(lit, selection.value)
        }
    }

    @Test fun menuOnTheControlsOpensTheStreamsOwnMenuWhichTakesThePadUntilItShuts() = runTest {
        rig(FakeMoonlight().apply { hosts.value = listOf(host("a")) }) {
            c.open()
            ml.live.value = true
            press(NxButton.MENU)
            assertEquals(Screen.MoonlightControls, screen.value)   // the stream keeps its page: the menu is in its panel
            assertTrue(c.streamMenu.open)
            assertEquals(0, c.streamMenu.focus)
            press(NxButton.RIGHT, NxButton.DOWN)
            assertEquals(StreamMenuAction.QUIT, c.streamMenu.actions[c.streamMenu.focus!!])
            press(NxButton.B)
            assertFalse(c.streamMenu.open)
            assertEquals(emptyList(), ml.calls.filter { it == "disconnect" || it.startsWith("quit") })
        }
    }

    @Test fun theNxMenuRowLeavesTheStreamRunningUnderTheMenuAndBackToStreamReturnsItsControls() = runTest {
        rig(FakeMoonlight().apply { hosts.value = listOf(host("a")) }) {
            c.open()
            ml.live.value = true
            c.streamMenu.open(pad = true)
            c.streamMenu.activate(c.streamMenu.actions.indexOf(StreamMenuAction.NX_MENU))
            assertEquals(1, left)   // the menu the tool was opened from
            assertFalse(c.streamMenu.open)
            assertFalse("disconnect" in ml.calls)
            screen.value = Screen.Systems(emptyList())   // where [leave] lands
            assertTrue(c.backToStream())
            assertEquals(Screen.MoonlightControls, screen.value)
            assertFalse(c.backToStream())   // already there
            ml.live.value = false
            assertTrue(screen.value is Screen.Moonlight)   // the page the stream was started from
            assertFalse(c.backToStream())   // no stream: Back on the main menu stays the menu's
        }
    }

    @Test fun quitSessionAsksTwiceThenLeavesTheStreamAndQuitsThePcsApp() = runTest {
        rig(FakeMoonlight().apply { hosts.value = listOf(host("a")) }) {
            c.open()
            press(NxButton.A)   // the PC's apps
            ml.apps.value = MoonlightApps("a", "a", listOf(app(1, "Desktop")), loaded = true, runningAppId = 0)
            press(NxButton.A)   // Desktop: started
            assertEquals("start a 1", ml.calls.last())
            ml.live.value = true
            val quit = c.streamMenu.actions.indexOf(StreamMenuAction.QUIT)
            c.streamMenu.open(pad = false)
            c.streamMenu.activate(quit)
            assertTrue(c.streamMenu.confirming)
            assertEquals(StreamMenuState.QUIT_CONFIRM, c.streamMenu.label(StreamMenuAction.QUIT))
            assertFalse("disconnect" in ml.calls)
            c.streamMenu.onButton(NxButton.LEFT)   // looked away: the question is dropped
            assertFalse(c.streamMenu.confirming)
            c.streamMenu.activate(quit)
            c.streamMenu.activate(quit)
            assertEquals(listOf("disconnect", "quit a"), ml.calls.takeLast(2))
            assertEquals(listOf("quit"), notices)
        }
    }

    @Test fun disconnectLeavesTheAppRunningOnThePc() = runTest {
        rig(FakeMoonlight().apply { hosts.value = listOf(host("a")) }) {
            c.open()
            ml.live.value = true
            c.streamMenu.open(pad = true)
            c.streamMenu.activate(c.streamMenu.actions.indexOf(StreamMenuAction.DISCONNECT))
            assertEquals("disconnect", ml.calls.last())
            assertTrue(ml.calls.none { it.startsWith("quit") })
        }
    }

    @Test fun theRunningAppsMenuDisconnectsWhileThisDeviceStreamsItAndResumesOtherwise() {
        val running = host("a", running = 1)
        assertEquals(MoonlightAppAction.RESUME, moonlightAppActions(app(1, "Desktop", running = true), running).first())
        assertEquals(MoonlightAppAction.DISCONNECT, moonlightAppActions(app(1, "Desktop", running = true), running, streaming = true).first())
    }

    @Test fun theBottomScreenRowAndYOpenTheButtonsPageAndStopPolling() = runTest {
        rig(FakeMoonlight().apply { hosts.value = listOf(host("a")) }) {
            c.open()
            press(NxButton.Y)
            assertEquals(1, keys)
            assertEquals(listOf("start-updates", "stop-updates"), ml.calls)
            c.open()
            press(NxButton.DOWN, NxButton.DOWN, NxButton.A)   // past the PC and Add PC: the Bottom screen row
            assertEquals(2, keys)
        }
    }

    @Test fun theAddPcRowAsksForAnAddressAndAddingItReportsTheResult() = runTest {
        rig {
            c.open()
            press(NxButton.A)   // the only row: Add PC
            assertIs<MoonlightModal.Add>(page.modal)
            c.draft("10.0.2.2")
            press(NxButton.A)
            assertEquals("add 10.0.2.2", ml.calls.last())
            assertEquals(listOf("Added Mock PC"), notices)
            assertNull(page.modal)
        }
    }

    @Test fun anEmptyAddressIsRefusedAndAFailedAddShowsItsReason() = runTest {
        rig(FakeMoonlight().apply { addResult = MoonlightAddResult.Failed("no route") }) {
            c.open()
            press(NxButton.X)
            c.draft("   ")
            press(NxButton.A)
            assertEquals("You must enter an IP address", error.value)
            assertTrue(ml.calls.none { it.startsWith("add") })
            error.value = null
            c.draft("10.9.9.9")
            press(NxButton.A)
            assertEquals("no route", error.value)
        }
    }

    @Test fun anOfflinePcOpensItsMenuAndAnUnpairedOnePairsShowingAPin() = runTest {
        val ml = FakeMoonlight().apply { hosts.value = listOf(host("off", state = MoonlightHostState.OFFLINE), host("new", paired = false)) }
        rig(ml) {
            c.open()
            press(NxButton.A)
            assertIs<MoonlightModal.HostMenu>(page.modal)
            press(NxButton.B)
            assertNull(page.modal)
            press(NxButton.DOWN, NxButton.A)
            assertEquals(MoonlightModal.Pin(page.hosts[1], "4321"), page.modal)
            assertEquals("pair new 4321", ml.calls.last())
        }
    }

    @Test fun aSuccessfulPairingOpensThatPcsApps() = runTest {
        val ml = FakeMoonlight().apply { hosts.value = listOf(host("new", paired = false)) }
        rig(ml) {
            c.open()
            press(NxButton.A)
            ml.pairResult.complete(MoonlightPairResult.Paired)
            assertNull(page.modal)
            assertEquals("new", page.host?.uuid)
            assertEquals(listOf("Paired with new"), notices)
            assertEquals("open-apps new", ml.calls.last())
        }
    }

    @Test fun aWrongPinOrAnOfflineAnswerIsAnErrorAndStaysOnTheList() = runTest {
        val ml = FakeMoonlight().apply { hosts.value = listOf(host("new", paired = false)) }
        rig(ml) {
            c.open()
            press(NxButton.A)
            ml.pairResult.complete(MoonlightPairResult.WrongPin)
            assertEquals("Incorrect PIN", error.value)
            assertNull(page.host)
            assertNull(page.modal)
        }
        val busy = FakeMoonlight().apply { hosts.value = listOf(host("new", paired = false)); pairResult.complete(MoonlightPairResult.Failed(sessionRunning = true)) }
        rig(busy) {
            c.open()
            press(NxButton.A)
            assertTrue(error.value!!.contains("close the game before pairing"))
        }
    }

    @Test fun backWhilePairingStopsWaitingForThePinAndSaysNothing() = runTest {
        val ml = FakeMoonlight().apply { hosts.value = listOf(host("new", paired = false)) }
        rig(ml) {
            c.open()
            press(NxButton.A)
            press(NxButton.B)
            assertTrue("cancel-pairing" in ml.calls)
            assertNull(page.modal)
            // The engine answers the abandoned pairing afterwards: nothing happens to the page.
            ml.pairResult.complete(MoonlightPairResult.Cancelled)
            assertNull(error.value)
            assertNull(page.host)
        }
    }

    @Test fun aPairedPcOpensItsAppsAndBackReturnsToItsRowClosingThem() = runTest {
        val ml = FakeMoonlight().apply { hosts.value = listOf(host("a"), host("b")) }
        rig(ml) {
            c.open()
            press(NxButton.DOWN, NxButton.A)
            assertEquals("b", page.host?.uuid)
            assertEquals("open-apps b", ml.calls.last())
            press(NxButton.B)
            assertNull(page.host)
            assertEquals("close-apps", ml.calls.last())
            assertEquals(1, selection.value.index)
        }
    }

    @Test fun anAppStartsOnAWhenNothingRunsAndAnErrorFromTheEngineIsShown() = runTest {
        val ml = FakeMoonlight().apply { hosts.value = listOf(host("a")); startError = "Computer is offline" }
        rig(ml) {
            c.open()
            press(NxButton.A)
            ml.apps.value = MoonlightApps("a", "a", listOf(app(7, "Steam"), app(3, "Desktop")), loaded = true, runningAppId = 0)
            // sorted by name: Desktop first
            press(NxButton.A)
            assertEquals("start a 3", ml.calls.last())
            assertEquals("Computer is offline", error.value)
        }
    }

    @Test fun withAnAppRunningAOnAnotherOpensItsMenuAndStartingItAsksFirst() = runTest {
        val ml = FakeMoonlight().apply { hosts.value = listOf(host("a", running = 3)) }
        rig(ml) {
            c.open()
            press(NxButton.A)
            ml.apps.value = MoonlightApps("a", "a", listOf(app(3, "Desktop", running = true), app(7, "Steam")), loaded = true, runningAppId = 3)
            press(NxButton.DOWN, NxButton.A)   // Steam: another app runs
            val menu = page.modal as MoonlightModal.AppMenu
            assertEquals(MoonlightAppAction.QUIT_AND_START, menu.actions.first())
            assertTrue(ml.calls.none { it.startsWith("start ") })
            press(NxButton.A)
            assertIs<MoonlightModal.Confirm>(page.modal)
            press(NxButton.A)
            assertEquals("start a 7", ml.calls.last())
        }
    }

    @Test fun hidingAnAppGoesThroughTheEngineAndHiddenAppsStayOffTheList() = runTest {
        val ml = FakeMoonlight().apply { hosts.value = listOf(host("a")) }
        rig(ml) {
            c.open()
            press(NxButton.A)
            ml.apps.value = MoonlightApps("a", "a", listOf(app(1, "Desktop"), app(2, "Steam", hidden = true)), loaded = true, runningAppId = 0)
            assertEquals(1, selection.value.count)
            press(NxButton.MENU)
            val menu = page.modal as MoonlightModal.AppMenu
            c.selectModal(menu.actions.indexOf(MoonlightAppAction.HIDE))
            press(NxButton.A)
            assertEquals("hidden a 1 true", ml.calls.last())
            assertNull(page.modal)
        }
    }

    @Test fun quittingASessionAsksFirstAndDeletingAPcLeavesTheList() = runTest {
        val ml = FakeMoonlight().apply { hosts.value = listOf(host("a", running = 5)) }
        rig(ml) {
            c.open()
            press(NxButton.MENU)
            val menu = page.modal as MoonlightModal.HostMenu
            c.selectModal(menu.actions.indexOf(MoonlightHostAction.QUIT))
            press(NxButton.A)
            assertIs<MoonlightModal.Confirm>(page.modal)
            press(NxButton.B)
            assertTrue(ml.calls.none { it.startsWith("quit") })
            press(NxButton.MENU)
            c.selectModal(menu.actions.indexOf(MoonlightHostAction.QUIT))
            press(NxButton.A, NxButton.A)
            assertEquals("quit a", ml.calls.last())
            assertEquals("quit", notices.last())
            press(NxButton.MENU)
            c.selectModal(menu.actions.indexOf(MoonlightHostAction.DELETE))
            press(NxButton.A, NxButton.A)
            assertEquals("delete a", ml.calls.last())
            assertEquals(emptyList(), page.hosts)
        }
    }

    @Test fun anAppListThatEndsBringsTheListBackWithAWordAboutWhy() = runTest {
        val ml = FakeMoonlight().apply { hosts.value = listOf(host("a")) }
        rig(ml) {
            c.open()
            press(NxButton.A)
            ml.apps.value = MoonlightApps("a", "a", emptyList(), loaded = true, runningAppId = 0, end = MoonlightAppsEnd.OFFLINE)
            assertNull(page.host)
            assertEquals(listOf("Lost connection to a"), notices)
            assertEquals("close-apps", ml.calls.last())
        }
    }

    @Test fun backOutOfTheListStopsPollingAndLeaves() = runTest {
        rig {
            c.open()
            press(NxButton.B)
            assertEquals("stop-updates", ml.calls.last())
            assertEquals(1, left)
        }
    }

    @Test fun nothingPollsWhileTheAppIsInTheBackgroundAndItResumesOnReturn() = runTest {
        rig {
            c.open()
            c.onBackground()
            assertEquals("stop-updates", ml.calls.last())
            c.onForeground()
            assertEquals(2, ml.calls.count { it == "start-updates" })
            c.onForeground()   // already polling: not twice
            assertEquals(2, ml.calls.count { it == "start-updates" })
        }
    }

    @Test fun anotherScreenIsLeftAlone() = runTest {
        rig {
            assertEquals(false, c.onButton(Screen.Systems(emptyList()), NxButton.A))
            c.onBackground()
            c.onForeground()
            assertTrue(ml.calls.isEmpty())
        }
    }
}
