package com.nxredux.mobile.moonlight

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.window.layout.WindowMetricsCalculator
import com.limelight.Game
import com.limelight.StreamBridge
import com.nxredux.mobile.runner.Posture
import com.nxredux.mobile.runner.PostureTracker
import com.nxredux.mobile.runner.SecondScreenPresentation
import com.nxredux.mobile.runner.SecondScreens
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.ui.nx.NxTheme
import com.nxredux.mobile.ui.nx.StreamPanel
import com.nxredux.mobile.ui.nx.nxColorsFor
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Moonlight's [Game] is the stream; the bottom screen is NX Redux's. This is the app's [StreamBridge.Host]: it gives
 * every stream a [StreamBottomPanel] and one [StreamInput] into whichever stream is connected.
 */
class StreamHost(context: Context, val pad: PadButtons) : StreamBridge.Host {
    private val app = context.applicationContext
    val prefs = AndroidStreamPanelPrefs(app)
    val input: StreamInput get() = sinkInput
    private val sinkInput = SinkInput()
    private val panels = HashMap<Game, StreamBottomPanel>()

    override fun onCreate(game: Game) {
        panels[game] = StreamBottomPanel(game, this).also { it.start() }
    }

    override fun onConnected(game: Game) {
        sinkInput.attach(game.inputSink)
    }

    override fun onDestroy(game: Game) {
        sinkInput.detach(game.inputSink)
        panels.remove(game)?.destroy()
    }
}

/** [StreamInput] over the connected stream's [StreamBridge.Sink]; nothing until one attaches. */
internal class SinkInput : StreamInput {
    private val live = MutableStateFlow(false)
    private var sink: StreamBridge.Sink? = null

    override val streaming: StateFlow<Boolean> = live

    fun attach(s: StreamBridge.Sink) {
        sink = s
        live.value = true
    }

    fun detach(s: StreamBridge.Sink) {
        if (sink !== s) return
        sink = null
        live.value = false
    }

    override fun mouseMove(dx: Int, dy: Int) { if (dx != 0 || dy != 0) sink?.mouseMove(dx, dy) }
    override fun mouseButton(button: MouseButton, down: Boolean) { sink?.mouseButton(button.id, down) }
    override fun scroll(vertical: Int, horizontal: Int) { if (vertical != 0 || horizontal != 0) sink?.scroll(vertical, horizontal) }
    override fun key(vk: Int, down: Boolean) { sink?.key(vk, down) }
    override fun text(text: String) { sink?.text(text) }
    override fun toggleKeyboard() { sink?.toggleKeyboard() }
}

/**
 * One stream's bottom screen: [StreamPanel] on the built-in second display (a dual-screen handheld: a [SecondScreenPresentation]
 * there, as a regular game's panel is), else in the lower half of a half-folded phone (the picture keeps the upper half),
 * else nowhere. While it shows, the stream's own touch reaches the PC directly ([Game.setBottomPanelActive]).
 * Settings → Moonlight → Bottom screen turns it off, and Settings → Second screen governs the second display as for games.
 */
internal class StreamBottomPanel(private val game: Game, private val host: StreamHost) {
    private val settings = AndroidAppSettings(game)
    private val handler = Handler(Looper.getMainLooper())
    @Suppress("DEPRECATION")
    private val secondScreens = SecondScreens(game, hostDisplay = { game.windowManager.defaultDisplay.displayId })
    private var posture: Posture = Posture.Flat
    private val tracker = PostureTracker(game, area = {
        WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(game).bounds.height().takeIf { it > 0 }?.let { 0 to it }
    }) { next, _ -> posture = next; sync() }
    private val runner = MacroRunner(game.lifecycleScope, host.input)
    private var presentation: SecondScreenPresentation? = null
    private var lower: ComposeView? = null
    private var retries = 0
    private var destroyed = false
    private val retry = Runnable { sync() }

    fun start() {
        tracker.start()
        game.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = secondScreens.start()
            override fun onStop(owner: LifecycleOwner) {
                // A presentation outlives its activity's stop: the stream is not on screen, so its panel is not either.
                secondScreens.stop()
                hideSecond()
                hideLower()
            }
        })
        game.lifecycleScope.launch { secondScreens.current.collect { sync() } }
        game.lifecycleScope.launch {
            androidx.window.layout.WindowInfoTracker.getOrCreate(game).windowLayoutInfo(game).collect { info ->
                val f = info.displayFeatures.filterIsInstance<androidx.window.layout.FoldingFeature>().firstOrNull()
                foldText = f?.let { "${it.state}/${it.orientation}/${it.bounds.top}-${it.bounds.bottom}" } ?: "none"
                sync()
            }
        }
    }

    fun destroy() {
        destroyed = true
        handler.removeCallbacks(retry)
        runner.cancelAll()
        hideSecond()
        hideLower()
    }

    private fun content(): @androidx.compose.runtime.Composable () -> Unit = {
        StreamPanel(host.input, host.pad, host.prefs, runner, Modifier.fillMaxSize())
    }

    private fun theme(): @androidx.compose.runtime.Composable (@androidx.compose.runtime.Composable () -> Unit) -> Unit {
        val colors = nxColorsFor(settings.accent, settings.secondaryAccent)
        return { inner -> NxTheme(colors) { inner() } }
    }

    private var lastSummary = ""
    private var foldText = "none"
    private fun sync() {
        if (destroyed) return
        val started = game.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        val enabled = host.prefs.enabled && started
        val second = secondScreens.current.value.takeIf { enabled && settings.secondScreen }
        val tabletop = (posture as? Posture.Tabletop)?.takeIf { enabled && second == null }
        val summary = "panel=${host.prefs.enabled} 2ndSetting=${settings.secondScreen} 2nd=${secondScreens.current.value?.displayId} " +
            "posture=$posture fold=$foldText window=${game.window.decorView.width}x${game.window.decorView.height} -> " +
            if (second != null) "second display" else if (tabletop != null) "lower half" else "none"
        NxLog.i(TAG, "sync: started=$started $summary")
        // No log reader on the device: say it on screen, once per change (until the placement is trusted).
        if (started && summary != lastSummary) {
            lastSummary = summary
            android.widget.Toast.makeText(game, "Bottom panel: $summary", android.widget.Toast.LENGTH_LONG).show()
        }
        when {
            second != null -> { hideLower(); showSecond(second) }
            tabletop != null -> { hideSecond(); showLower(tabletop) }
            else -> { hideSecond(); hideLower() }
        }
        game.setBottomPanelActive(second != null || tabletop != null)
    }

    private fun showSecond(display: Display) {
        if (presentation?.display?.displayId == display.displayId) return
        hideSecond()
        val p = SecondScreenPresentation(game, display)
        p.theme = theme()
        p.showPanel(content())
        // The system dismisses it itself when the display's metrics change: forget it and look again.
        p.setOnDismissListener {
            if (presentation !== p) return@setOnDismissListener
            presentation = null
            handler.post { sync() }
        }
        runCatching { p.show() }
            .onSuccess { presentation = p; retries = 0 }
            .onFailure {
                // Back from a menu or another game, the display may still hold its last presentation for a moment.
                NxLog.w(TAG, "bottom screen: ${it.message}")
                if (retries++ < MAX_RETRIES) handler.postDelayed(retry, RETRY_MS)
            }
    }

    private fun hideSecond() {
        val p = presentation ?: return
        presentation = null
        runCatching { p.dismiss() }
    }

    private fun showLower(table: Posture.Tabletop) {
        val root = game.findViewById<ViewGroup>(android.R.id.content) ?: return
        val windowH = root.height
        if (windowH <= 0) { root.post { sync() }; return }
        val panelH = windowH - table.hingeBottom
        val view = lower ?: ComposeView(game).apply {
            setContent { theme()(content()) }
            lower = this
            root.addView(this, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, panelH, Gravity.BOTTOM))
        }
        (view.layoutParams as FrameLayout.LayoutParams).let {
            if (it.height != panelH) { it.height = panelH; view.layoutParams = it }
        }
        game.setStreamInsets(0, 0, 0, windowH - table.hingeTop)
    }

    private fun hideLower() {
        val view = lower ?: return
        lower = null
        (view.parent as? ViewGroup)?.removeView(view)
        game.setStreamInsets(0, 0, 0, 0)
    }

    private companion object {
        const val TAG = "StreamPanel"
        const val MAX_RETRIES = 12
        const val RETRY_MS = 250L
    }
}
