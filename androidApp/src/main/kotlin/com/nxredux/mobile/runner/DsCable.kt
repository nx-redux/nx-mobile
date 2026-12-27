package com.nxredux.mobile.runner

import android.app.Activity
import android.content.Context
import android.net.VpnService
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.nxredux.mobile.netplay.usb.DsCableAuto
import com.nxredux.mobile.settings.PrefsProvider
import com.swordfish.libretrodroid.LibretroNetplay
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * A DS, 3DS or PSP game on the automatic route and the phone-to-phone USB cable: the link is told of a phone on the port
 * from the game's start, and the cable is started when the game's wireless comes on, or for PSP from the game's start
 * ([DsCableAuto]). The cable itself is the menu process's ([PrefsProvider.usbCableAuto]); Android's VPN consent is
 * asked here, over the game, when the app does not hold it. The cable this started stops with the
 * game, or when [DsCableAuto] gives it up.
 *
 * Made with the activity (it registers for the consent's result). Main thread.
 */
class DsCable(private val activity: ComponentActivity, private val scope: CoroutineScope) {
    private var auto = DsCableAuto()
    private var job: Job? = null
    private val token = AtomicReference<Long?>()
    @Volatile private var closed = false
    private var consent: CompletableDeferred<Boolean>? = null
    private val askConsent = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        consent?.complete(r.resultCode == Activity.RESULT_OK)
    }

    /** The game's wireless is on (looking for a room, or in one). */
    @Volatile var wireless = false

    /**
     * The game runs: the USB port is watched from here to the game's end. [withGame]: the core's cable starts with the
     * game ([com.nxredux.mobile.netplay.NetplayCores.cableWithGame]).
     */
    fun watch(withGame: Boolean) {
        if (job != null) return
        auto = DsCableAuto(withGame)
        closed = false
        job = scope.launch { poll() }
    }

    private suspend fun poll() {
        val app = activity.applicationContext
        suspend fun ask(start: Boolean) = withContext(Dispatchers.IO) {
            runCatching { PrefsProvider.usbCableAuto(app, start) }.onFailure { NxLog.w(TAG, "no answer on the USB cable", it) }.getOrNull()
                // Kept here, not by the caller: a close during the call cancels the caller, which then never sees the answer.
                ?.also { answer -> answer.token?.let { keep(app, it) } }
        }
        while (currentCoroutineContext().isActive) {
            ask(start = false)?.let { answer ->
                var step = auto.step(answer.status, wireless, SystemClock.elapsedRealtime())
                if (step.start && consented()) ask(start = true)?.let { started ->
                    step = auto.step(started.status, wireless, SystemClock.elapsedRealtime())
                }
                if (step.stop) withContext(Dispatchers.IO) { stopMine(app) }
                LibretroNetplay.dsSetCable(step.cable.code)
            }
            delay(POLL_MS)
        }
    }

    /** The cable just started is this game's to stop ([t]); stopped at once when the game closed meanwhile. Any thread. */
    private fun keep(app: Context, t: Long) {
        token.set(t)
        NxLog.i(TAG, "local wireless: USB cable started for this game")
        if (closed) stopMine(app)
    }

    /** Stops the cable this game started, once: a stopping step, [close] and a start that answers after it come here. */
    private fun stopMine(app: Context) {
        val t = token.getAndSet(null) ?: return
        runCatching { PrefsProvider.usbCableStopIf(app, t) }.onFailure { NxLog.w(TAG, "could not stop the USB cable", it) }
    }

    /** Android's VPN consent (the cable's network is a VPN), asked when the app does not hold it; false when the player says no. */
    private suspend fun consented(): Boolean {
        val intent = runCatching { VpnService.prepare(activity) }.getOrNull() ?: return true
        val answer = CompletableDeferred<Boolean>()
        consent = answer
        runCatching { askConsent.launch(intent) }.onFailure { answer.complete(false) }
        return answer.await().also { if (!it) auto.refuse() }
    }

    /** The game ends: the cable it started stops (one the sheet or Device Sync started is theirs). */
    fun close() {
        if (job == null) return
        closed = true
        job?.cancel()
        job = null
        LibretroNetplay.dsSetCable(DsCableAuto.Cable.NONE.code)
        val app = activity.applicationContext
        if (token.get() != null) thread(name = "usb-cable-stop") { stopMine(app) }
    }

    private companion object {
        const val TAG = "NxDsCable"
        const val POLL_MS = 1_000L
    }
}
