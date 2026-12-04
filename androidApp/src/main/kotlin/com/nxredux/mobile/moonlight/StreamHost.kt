package com.nxredux.mobile.moonlight

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import com.nxredux.mobile.moonlight.StreamMenuAction
import com.nxredux.mobile.moonlight.StreamMenuState
import androidx.compose.runtime.collectAsState
import com.nxredux.mobile.ui.nx.nxColorsFor
import com.swordfish.libretrodroid.NxLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Moonlight's [Game] is the stream; the bottom screen is NX Redux's. This is the app's [StreamBridge.Host]: it gives
 * every stream a [StreamBottomPanel] and one [StreamInput] into whichever stream is connected.
 */
/** One thing the stream's screen says: the connection stage ([onDismiss] null) or an error with its OK. */
internal class StreamState(val title: String, val message: String, val onDismiss: (() -> Unit)?)

internal class StreamHost(context: Context, val pad: PadButtons, private val sinkInput: SinkInput, val prefs: AndroidStreamPanelPrefs) : StreamBridge.Host {
    private val app = context.applicationContext
    val input: StreamInput get() = sinkInput
    private val panels = HashMap<Game, StreamBottomPanel>()
    private val pending = HashMap<Game, StreamState>()

    override fun onCreate(game: Game) {
        panels[game] = StreamBottomPanel(game, this).also { it.start(); pending.remove(game)?.let(it::setStatus) }
        MoonlightSplits.streaming = true
    }

    fun finishAll() { panels.keys.toList().forEach { it.finish() } }

    override fun onConnected(game: Game) {
        sinkInput.attach(game.inputSink)
    }

    override fun onDestroy(game: Game) {
        MoonlightSplits.streaming = panels.size > 1
        sinkInput.detach(game.inputSink)
        panels.remove(game)?.destroy()
    }

    // A tablet-class screen (a foldable's inner one) turns the stream with the phone: held upright it is the NX device's top
    // screen with the menu below ([MoonlightSplits]); a stream locked to landscape would never be.
    override fun flexibleOrientation(game: Game): Boolean =
        prefs.enabled && (game.packageManager.hasSystemFeature("android.hardware.sensor.hinge_angle") || game.resources.configuration.smallestScreenWidthDp >= 600)

    // The NX pad over a stream held sideways (StreamPanel's landscape overlay): the PC is told a controller is there from the start.
    override fun wantsGamepad(game: Game): Boolean = AndroidAppSettings(game).padSkin

    // Moonlight's connection dialogs, in the app's own screen (StreamBottomPanel.status) instead of over it.
    override fun showProgress(game: Game, title: String?, message: String): Boolean {
        // The first stage is told before the window's content is made (onCreate): kept until the panel exists.
        val panel = panels[game]
        if (panel == null) { pending[game] = StreamState(title ?: "", message, null); return true }
        panel.setStatus(StreamState(title ?: panel.statusTitle, message, null))
        return true
    }

    override fun hideProgress(game: Game) { pending.remove(game); panels[game]?.setStatus(null) }

    override fun showMessage(game: Game, title: String, message: String, onDismiss: Runnable): Boolean {
        val panel = panels[game] ?: return false
        panel.setStatus(StreamState(title, message) { panel.setStatus(null); onDismiss.run() })
        return true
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

    /** The app's pad as one controller for the PC ([StreamBridge.Sink.gamepad]). */
    fun gamepad(buttons: Int, leftX: Int, leftY: Int, rightX: Int, rightY: Int, leftTrigger: Int, rightTrigger: Int) {
        sink?.gamepad(buttons, leftX, leftY, rightX, rightY, leftTrigger, rightTrigger)
    }

    /** A real controller's event that reached the menu's window: on to the stream as its own. */
    fun keyEvent(event: android.view.KeyEvent): Boolean = sink?.keyEvent(event) == true
    fun motionEvent(event: android.view.MotionEvent): Boolean = sink?.motionEvent(event) == true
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
        // A split begins or ends (the window's size changes): place the panel again.
        game.window.decorView.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob ->
            if (r - l != or - ol || b - t != ob - ot) handler.post { sync() }
        }
        game.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) { secondScreens.start(); handler.removeCallbacks(tick); tick.run() }
            override fun onStop(owner: LifecycleOwner) {
                handler.removeCallbacks(tick)
                // A presentation outlives its activity's stop: the stream is not on screen, so its panel is not either.
                secondScreens.stop()
                hideSecond()
                hideLower()
            }
        })
        val sm = game.getSystemService(android.hardware.SensorManager::class.java)
        val hinge = sm?.getDefaultSensor(android.hardware.Sensor.TYPE_HINGE_ANGLE)
        hingeText = if (hinge == null) "nosensor" else "none"
        if (hinge != null) game.lifecycle.addObserver(object : DefaultLifecycleObserver {
            val l = object : android.hardware.SensorEventListener {
                override fun onSensorChanged(e: android.hardware.SensorEvent) { angle = e.values[0]; hingeText = "${e.values[0].toInt()}"; sync() }
                override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) = Unit
            }
            override fun onStart(owner: LifecycleOwner) { sm.registerListener(l, hinge, android.hardware.SensorManager.SENSOR_DELAY_NORMAL) }
            override fun onStop(owner: LifecycleOwner) { sm.unregisterListener(l) }
        })
        game.lifecycleScope.launch { secondScreens.current.collect { sync() } }
        game.lifecycleScope.launch {
            androidx.window.layout.WindowInfoTracker.getOrCreate(game).windowLayoutInfo(game).collect { info ->
                val f = info.displayFeatures.filterIsInstance<androidx.window.layout.FoldingFeature>().firstOrNull()
                foldText = f?.let { "${it.state}/${it.orientation}/${it.bounds.top}-${it.bounds.bottom}" } ?: "none"
                foldBand = f?.takeIf { it.orientation == androidx.window.layout.FoldingFeature.Orientation.HORIZONTAL }?.let { it.bounds.top to it.bounds.bottom }
                sync()
            }
        }
    }

    fun destroy() {
        destroyed = true
        handler.removeCallbacks(retry)
        handler.removeCallbacks(tick)
        runner.cancelAll()
        hideSecond()
        hideLower()
        hideGlassPanel()
        syncReturnPill()
        game.findViewById<ViewGroup>(android.R.id.content)?.let { skin?.hide(it) }
    }

    private fun content(): @androidx.compose.runtime.Composable () -> Unit = {
        StreamPanel(host.input, host.pad, host.prefs, runner, Modifier.fillMaxSize(), status = clock.value)
    }

    /** The clock and battery for the panel's tab row (the stream hides the status bar), read again each [CLOCK_MS] while started. */
    private val clock = androidx.compose.runtime.mutableStateOf(emptyList<String>())
    private val tick = object : Runnable {
        override fun run() {
            val time = android.text.format.DateFormat.getTimeFormat(game).format(java.util.Date())   // the phone's 12/24-hour setting
            val battery = androidx.core.content.ContextCompat.registerReceiver(
                game, null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
            )?.let {
                val level = it.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
                val scale = it.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) "${level * 100 / scale}%" else null
            }
            clock.value = listOfNotNull(battery?.let { "$time  ·  $it" }, time)   // the panel shows the longest its tab row has room for
            handler.postDelayed(this, CLOCK_MS)
        }
    }

    private fun theme(): @androidx.compose.runtime.Composable (@androidx.compose.runtime.Composable () -> Unit) -> Unit {
        val colors = nxColorsFor(settings.accent, settings.secondaryAccent)
        return { inner -> NxTheme(colors) { inner() } }
    }

    private var foldText = "none"
    private var hingeText = "none"
    private var angle: Float? = null
    private var foldBand: Pair<Int, Int>? = null
    private var fullBand: Pair<Int, Int>? = null   // [foldBand] as last read with the whole window

    /**
     * The posture the panel goes by: the tracker's, or, where the phone hides its half-opened state from apps (Samsung's
     * Folds report FLAT at a laptop angle), a horizontal hinge with the hinge sensor reading 30 to 150 degrees.
     */
    private fun effectivePosture(): Posture {
        if (posture is Posture.Tabletop) return posture
        val band = foldBand ?: return posture
        val a = angle ?: return posture
        val h = game.window.decorView.height
        if (a < 30f || a > 150f) return posture
        return com.nxredux.mobile.runner.postureFrom(true, true, band.first, band.second, h)
    }
    private fun sync() {
        if (destroyed) return
        val started = game.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        val enabled = host.prefs.enabled && started
        val second = secondScreens.current.value.takeIf { enabled && settings.secondScreen }
        val embedded = androidx.window.embedding.ActivityEmbeddingController.getInstance(game).isActivityEmbedded(game)
        val folded = effectivePosture() as? Posture.Tabletop
        // the split's share of the device follows the fold too ([MoonlightSplits.hinge]): read off the whole window, and
        // while split (the fold is not in this part) off the hinge's angle over where the fold was last seen
        if (!embedded) {
            fullBand = foldBand
            MoonlightSplits.setHinge(folded?.let { (it.hingeTop + it.hingeBottom) / 2f })
        } else {
            val band = fullBand
            val a = angle
            if (band != null && a != null) MoonlightSplits.setHinge(if (a in 30f..150f) (band.first + band.second) / 2f else null)
        }
        // the whole window is the stream's: the NX device round it (with a skin to draw; else the plain panel under a fold)
        val skinned = !embedded && second == null && bezelPack != null
        val tabletop = folded?.takeIf { enabled && second == null && !embedded && !skinned }
        NxLog.i(TAG, "sync: started=$started panel=${host.prefs.enabled} 2nd=${secondScreens.current.value?.displayId} posture=$posture fold=$foldText " +
            "hinge=$hingeText embedded=$embedded skinned=$skinned window=${game.window.decorView.width}x${game.window.decorView.height}")
        game.setSharesAppWindow(embedded)
        menuActions().let { if (it != menu.actions) menu.actions = it }
        if (!skinned) skinMode(false, null)
        when {
            embedded -> { hideSecond(); hideLower(); frame(true) }
            second != null -> { frame(false); hideLower(); showSecond(second) }
            tabletop != null -> { frame(false); hideSecond(); showLower(tabletop) }
            else -> { frame(false); hideSecond(); hideLower() }
        }
        if (skinned) skinMode(true, folded?.let { (it.hingeTop + it.hingeBottom) / 2f })
        // the picture is the PC's touch screen under a frame (the split's top screen, the skin's glass), a trackpad bare
        game.setBottomPanelActive(embedded || second != null || tabletop != null || skin?.shown == true)
    }

    private var framed = false
    private var statusView: ComposeView? = null
    private val status = androidx.compose.runtime.mutableStateOf<StreamState?>(null)
    private val statusInsets = androidx.compose.runtime.mutableStateOf(IntArray(4))
    var statusTitle = ""
        private set

    /** The stream's window moved the picture off these px of its edges: the status sits in what is left (the top glass). */
    private fun insets(left: Int, top: Int, right: Int, bottom: Int) {
        game.setStreamInsets(left, top, right, bottom)
        statusInsets.value = intArrayOf(left, top, right, bottom)
        syncReturnPill()
    }

    private var returnPill: ComposeView? = null

    /**
     * The NX menu is up under the stream (the split's upper part is this window): a pill on the picture's lower edge gives the
     * stream its controls back ([MoonlightService.backToStream]), whatever page the menu is on. Only once connected.
     */
    private fun syncReturnPill() {
        val root = game.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (!framed || destroyed || MoonlightService.backToStream == null) {
            returnPill?.let { root.removeView(it) }
            returnPill = null
            return
        }
        val view = returnPill ?: ComposeView(game).apply {
            setViewCompositionStrategy(androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                theme()({
                    val on = host.input.streaming.collectAsState().value
                    if (on) com.nxredux.mobile.ui.nx.PanelPill(RETURN_LABEL) { MoonlightService.backToStream?.invoke() }
                })
            }
            returnPill = this
            root.addView(this, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        }
        val bottom = statusInsets.value[3] + (RETURN_GAP_DP * game.resources.displayMetrics.density).toInt()
        (view.layoutParams as FrameLayout.LayoutParams).let { if (it.bottomMargin != bottom) { it.bottomMargin = bottom; view.layoutParams = it } }
        view.bringToFront()
    }

    /** The connection's stage or an error shows over the picture's area, in the NX look; null clears it. */
    fun setStatus(s: StreamState?) {
        if (destroyed) return
        status.value = s
        if (s?.onDismiss == null && s != null) statusTitle = s.title
        val root = game.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (s == null) { statusView?.let { root.removeView(it) }; statusView = null; return }
        val view = statusView ?: ComposeView(game).apply {
            setViewCompositionStrategy(androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                theme()({
                    val st = status.value
                    val ins = statusInsets.value
                    if (st != null) {
                        val d = androidx.compose.ui.platform.LocalDensity.current
                        com.nxredux.mobile.ui.nx.StreamStatus(
                            st.title, st.message, st.onDismiss,
                            Modifier.fillMaxSize().padding(
                                with(d) { ins[0].toDp() }, with(d) { ins[1].toDp() }, with(d) { ins[2].toDp() }, with(d) { ins[3].toDp() },
                            ),
                        )
                    }
                })
            }
            statusView = this
            root.addView(this, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        view.bringToFront()
    }
    private var bezel: ComposeView? = null
    private var skin: StreamSkin? = null
    private var glassPanel: ComposeView? = null
    /** The skin's second glass (the fold board's, under the picture's): the trackpad and keys live there. Null: the layout has none. */
    private var panelGlass: com.nxredux.mobile.skin.PlacedGlass? = null
    /** No second glass (held sideways): MENU put the trackpad and keys over the picture. */
    private var overlay = false
    private var hingeY: Float? = null

    /**
     * The stream has the whole window: the NX device round it as round an emulator's game ([StreamSkin]), in the console skin
     * the player chose, split at the hinge while the phone is half-folded.
     */
    private fun skinMode(on: Boolean, hinge: Float?) {
        val root = game.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (!on) { overlay = false; menu.close(); skin?.hide(root); return }
        val pack = bezelPack ?: return
        val moved = hingeY != hinge
        hingeY = hinge
        val s = skin ?: StreamSkin(
            game, pack, settings, MoonlightService.gamepad, host.prefs.skin, { hingeY }, ::onSkinGlass, ::onSkinMenu,
            menuOpen = { menu.open }, onMenuPad = ::onMenuPad,
        ).also { skin = it }
        if (s.shown) { if (moved) s.relayout(); return }
        s.show(root)
        statusView?.bringToFront()
    }

    private fun onSkinGlass(picture: com.nxredux.mobile.skin.PlacedGlass?, panel: com.nxredux.mobile.skin.PlacedGlass?) {
        if (destroyed) return
        panelGlass = panel
        if (picture == null) {
            if (!framed) { insets(0, 0, 0, 0); game.setStreamRounded(0) }
        } else {
            val m = margins(picture.rect)
            insets(m[0], m[1], m[2], m[3])
            game.setStreamRounded(picture.corner.toInt())
        }
        syncGlassPanel()
    }

    /** [r] as the window's margins round it: left, top, right, bottom. */
    private fun margins(r: com.nxredux.mobile.options.PxRect): IntArray {
        val d = game.window.decorView
        return intArrayOf(r.x.toInt(), r.y.toInt(), (d.width - (r.x + r.width)).toInt().coerceAtLeast(0), (d.height - (r.y + r.height)).toInt().coerceAtLeast(0))
    }

    /** The window can be shared with the menu (tablet-class, upright): the stream's menu offers the NX menu under the stream. */
    private fun menuCanShare(): Boolean =
        MoonlightService.streamAction != null && MoonlightSplits.canSplit(game, WindowMetricsCalculator.getOrCreate().computeMaximumWindowMetrics(game).bounds)

    /**
     * The stream's own menu, as a game's: the panel's Menu tab, in the skin's second glass under the picture, which keeps
     * running. The skin's MENU opens and shuts it; while it is open the skin's buttons are its own.
     */
    private val menu = StreamMenuState(emptyList(), ::onMenuAction)

    private fun menuActions(): List<StreamMenuAction> = listOfNotNull(
        StreamMenuAction.RESUME, StreamMenuAction.NX_MENU.takeIf { menuCanShare() }, StreamMenuAction.DISCONNECT, StreamMenuAction.QUIT,
    )

    /**
     * The skin's MENU: the stream's menu comes or goes. With no second glass (held sideways) the panel comes over the
     * picture with it, see-through, and goes with it.
     */
    private fun onSkinMenu() {
        if (panelGlass == null) { overlay = !overlay; syncGlassPanel() }
        if (menu.open || (panelGlass == null && !overlay)) menu.close()
        else {
            MoonlightService.gamepad.release()   // what the pad held is let go: its buttons are the menu's now
            menu.open(pad = true)
        }
    }

    /** A button of the skin while the menu is open. */
    private fun onMenuPad(button: com.nxredux.mobile.ui.nx.NxButton) {
        menu.onButton(button)
        if (!menu.open) menuShut()
    }

    /** The menu shut by itself (B, a row): the panel that came over the picture with it goes too. */
    private fun menuShut() {
        if (panelGlass == null && overlay) { overlay = false; syncGlassPanel() }
    }

    /** A row of the menu: the stream leaves by its window; the rest is the menu activity's ([MoonlightService.streamAction]). */
    private fun onMenuAction(action: StreamMenuAction) {
        menuShut()
        if (action == StreamMenuAction.RESUME) return
        MoonlightService.streamAction?.invoke(action) ?: run { if (action != StreamMenuAction.NX_MENU) game.finish() }
    }

    /**
     * The trackpad and keys in the skin: in its second glass when it has one (solid, as the game panel is), else over the
     * picture while MENU asked for them (see-through, the PC shows under them).
     */
    private fun syncGlassPanel() {
        val root = game.findViewById<ViewGroup>(android.R.id.content) ?: return
        val glass = panelGlass
        val m = when {
            skin?.shown != true -> null
            glass != null -> margins(glass.rect)
            overlay -> statusInsets.value
            else -> null
        }
        if (m == null) { hideGlassPanel(); return }
        val view = glassPanel ?: ComposeView(game).apply {
            setViewCompositionStrategy(androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { theme()({ StreamPanel(host.input, host.pad, host.prefs, runner, Modifier.fillMaxSize(), menu = menu, status = clock.value) }) }
            glassPanel = this
            root.addView(this, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        view.alpha = if (glass != null) 1f else GLASS_PANEL_ALPHA
        val corner = glass?.corner ?: 0f
        view.outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(v: android.view.View, o: android.graphics.Outline) = o.setRoundRect(0, 0, v.width, v.height, corner)
        }
        view.clipToOutline = corner > 0f
        (view.layoutParams as FrameLayout.LayoutParams).let { it.setMargins(m[0], m[1], m[2], m[3]); view.layoutParams = it }
        statusView?.bringToFront()
    }

    private fun hideGlassPanel() {
        val view = glassPanel ?: return
        glassPanel = null
        game.findViewById<ViewGroup>(android.R.id.content)?.removeView(view)
    }

    /** The pad skin's pack the menu wears (Settings: Pad skin and theme), or null when it is off or unreadable: read once. */
    private val bezelPack: com.nxredux.mobile.runner.PadSkinPack? by lazy {
        if (settings.padSkin) settings.padTheme.skin?.let { com.nxredux.mobile.runner.PadSkinPack.builtIn(game, it) } else null
    }

    /**
     * The stream in the upper half of a split: inside the NX device's top frame (the skin's two-screen layout, [bezelView]),
     * else, with no skin, inset and rounded like its glass.
     */
    private fun frame(on: Boolean) {
        if (framed == on) return
        framed = on
        val root = game.findViewById<ViewGroup>(android.R.id.content)
        if (!on) {
            bezel?.let { root?.removeView(it) }
            bezel = null
            insets(0, 0, 0, 0)
            game.setStreamRounded(0)
            return
        }
        val pack = bezelPack
        if (pack == null || root == null) { marginFrame(); return }
        val view = bezelView(game, pack, theme()) { glass ->
            if (!framed || destroyed) return@bezelView   // the split ended while its frame was still laying out: the skin has the picture
            val d = game.window.decorView
            if (glass == null) marginFrame()
            else { game.setStreamRounded(0); insets(glass.left, glass.top, d.width - glass.right, d.height - glass.bottom) }
        }
        bezel = view
        root.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        statusView?.bringToFront()
    }

    private fun marginFrame() {
        val m = (FRAME_DP * game.resources.displayMetrics.density).toInt()
        insets(m, m, m, m)
        game.setStreamRounded(m * 2)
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
        insets(0, 0, 0, windowH - table.hingeTop)
    }

    private fun hideLower() {
        val view = lower ?: return
        lower = null
        (view.parent as? ViewGroup)?.removeView(view)
        insets(0, 0, 0, 0)
    }

    private companion object {
        const val TAG = "StreamPanel"
        const val MAX_RETRIES = 12
        const val RETRY_MS = 250L
        const val FRAME_DP = 12
        const val GLASS_PANEL_ALPHA = 0.6f
        const val CLOCK_MS = 20_000L
        const val RETURN_LABEL = "Stream controls"
        const val RETURN_GAP_DP = 10
    }
}
