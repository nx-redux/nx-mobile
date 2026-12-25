package com.nxredux.mobile.runner

import android.content.res.Configuration
import android.os.SystemClock
import android.widget.FrameLayout
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.nxredux.mobile.R
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.settings.AndroidAppSettings
import com.nxredux.mobile.ui.components.NotificationQueue
import com.nxredux.mobile.ui.components.NxNotifications
import com.nxredux.mobile.ui.components.NxProgressPill
import com.nxredux.mobile.ui.components.NxToast
import com.nxredux.mobile.ui.components.nxNotificationPlacement
import com.nxredux.mobile.ui.components.nxTopCentreMaxWidth
import com.nxredux.mobile.ui.components.symmetricCutoutInset
import com.nxredux.mobile.ui.ingame.NxDelayIndicator
import com.nxredux.mobile.ui.ingame.NxSpeedIndicator
import com.nxredux.mobile.ui.ingame.pictureIndicatorAnchor
import com.nxredux.mobile.ui.theme.NxTheme
import com.nxredux.mobile.ui.theme.nxColorsFor
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What [GameNotices] needs from [GameActivity]: the game and menu state its overlay and toasts follow. */
internal interface GameNoticesHost : GameScreenHost {
    val gameCoreId: String
    val menuOpen: Boolean
    /** Adjust buttons covers the game and its menu. */
    val adjustingButtons: Boolean
    val settings: AndroidAppSettings
    val speed: SpeedController
}

/**
 * The in-game notices: the queue of toasts and the progress pill, the display-only overlay that draws them over the
 * game (with the speed and delay indicators), a core's on-screen messages, and the brief notice ([toast]). Main thread.
 */
internal class GameNotices(
    private val host: GameNoticesHost,
    private val input: GameInputRouter,
    private val padLayout: PadLayoutController,
    private val renderer: FrontendRenderer,
    private val dual: DualScreenController,
    private val menu: InGameMenuController,
    private val gameNetplay: GameNetplay,
) {
    private val activity get() = host.activity
    val notifications = NotificationQueue()
    private val notificationState = mutableStateOf(Pair<List<NxToast>, NxProgressPill?>(emptyList(), null))
    /** The notices the open menu draws itself: this overlay is under it. Compose state. */
    val overMenu: List<NxToast> get() = notificationState.value.first.filter { it.overMenu }
    var notificationsView: ComposeView? = null
        private set
    private var tickJob: Job? = null

    private val coreToasts = CoreMessageToasts()
    /** What the launch had to say before the overlay stood ([launchNotice]). */
    private val waiting = mutableListOf<String>()

    /**
     * A core's on-screen message as the in-game toast, when [CoreMessageToasts] lets it through; the game's own news
     * also on the picture when that is on the second display ([CoreMessages.alsoOnPicture]), where the player looks.
     */
    fun showCoreMessage(m: GLRetroView.CoreMessage) {
        gameNetplay.lastCoreText = m.text.trim()
        val t = coreToasts.show(notifications, host.gameCoreId, m.text, m.durationMs, m.status, SystemClock.elapsedRealtime(), host.menuOpen) ?: return
        publishNotifications()
        if (CoreMessages.alsoOnPicture(host.gameCoreId) && dual.pictureOnSecond()) dual.pictureToast(t.text)
    }

    /** Publishes the queue and keeps a 250 ms expiry tick running while anything is shown. */
    fun publishNotifications() {
        notificationState.value = notifications.toasts to notifications.pill
        if (tickJob?.isActive == true) return
        tickJob = activity.lifecycleScope.launch {
            while (notifications.toasts.isNotEmpty() || notifications.pill != null) {
                delay(250)
                if (notifications.tick(SystemClock.elapsedRealtime())) notificationState.value = notifications.toasts to notifications.pill
            }
        }
    }

    /** Display-only overlay over the game area (portrait: above the pad band while it is shown), below the menu; takes no input. */
    fun ensureNotificationsView() {
        if (notificationsView != null) return
        val view = ComposeView(activity).apply {
            isClickable = false
            isFocusable = false
            setContent {
                val config = LocalConfiguration.current
                // the Accent setting, as the in-game menu has it: a toast's primary button is drawn in it
                NxTheme(remember { nxColorsFor(host.settings.accent, host.settings.secondaryAccent) }) {
                    val (queued, pill) = notificationState.value
                    val toasts = if (host.menuOpen) queued.filterNot { it.overMenu } else queued   // the menu is see-through: not twice
                    // The overlay starts at the screen top (under a portrait cutout). In portrait with the pad band shown
                    // it ends above the band, not at the bottom edge, so the bottom is not inset; otherwise (landscape, or
                    // the band dropped for a controller) it reaches the bottom edge and every side is inset.
                    val band = config.orientation == Configuration.ORIENTATION_PORTRAIT && padLayout.portraitBandPx() > 0
                    val sides = if (band) WindowInsetsSides.Horizontal + WindowInsetsSides.Top
                        else WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical
                    // Over a pad (bare buttons or a skin, whose shoulders or shell hold the corners) the pill and the
                    // toasts go top-centre below any cutout, the toasts under the pill: never down on a DS / 3DS touch
                    // screen or over the pad. Elsewhere the corners.
                    val overPad = padLayout.overlayPadShown.value || padLayout.skinShownState.value
                    val picture = renderer.pictureBox.value
                    val onPicture = overPad && picture != null && config.orientation == Configuration.ORIENTATION_PORTRAIT
                    val placement = nxNotificationPlacement(overPad, onPicture)
                    // Kept off the top corners ([nxTopCentreMaxWidth]) from the cutout inset and this view's size.
                    val density = LocalDensity.current
                    val dir = LocalLayoutDirection.current
                    val cutout = WindowInsets.displayCutout
                    val inset = with(density) {
                        symmetricCutoutInset(cutout.getLeft(density, dir).toFloat(), cutout.getRight(density, dir).toFloat()).toDp().value
                    }
                    var origin by remember { mutableStateOf(IntOffset.Zero) }   // this view's top-left in the window
                    // Its constraints are this view's own size: in landscape the root's.
                    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow().round() }) {
                        // the landscape pad's system rows only; in portrait the whole width (less the margins)
                        val maxW = if (onPicture) androidx.compose.ui.unit.Dp.Infinity else nxTopCentreMaxWidth(maxWidth.value, maxHeight.value, inset).dp
                        val underPicture = if (onPicture) with(density) { (constraints.maxHeight - (picture.bottom - origin.y)).coerceAtLeast(0).toDp() } else 0.dp
                        NxNotifications(
                            toasts, pill, modifier = Modifier.padding(bottom = underPicture),
                            safeSides = if (underPicture > 0.dp) WindowInsetsSides.Horizontal + WindowInsetsSides.Top else sides,
                            placement = placement, topCentreMaxWidth = maxW, onAction = input::onNoticeAction, onDismiss = input::onNoticeDismiss,
                        )
                        // Top-right of the picture ([pictureIndicatorAnchor]); not under the menu. This view sits over
                        // the pad skin, so a skin's shell never covers them. The speed indicator and a Cable Link
                        // session's delay share the corner: shortcuts do nothing in a session, so never both.
                        val kind = host.speed.indicator.value
                        val delay = gameNetplay.delayShown.value
                        val pic = renderer.pictureBox.value
                        if ((kind != null || delay != null) && pic != null && !host.menuOpen) {
                            val (right, top) = pictureIndicatorAnchor(
                                pic.right - origin.x, pic.top - origin.y, constraints.maxWidth,
                                cutout.getRight(density, dir), cutout.getTop(density), with(density) { 8.dp.roundToPx() },
                            )
                            val atAnchor = Modifier.layout { m, c ->
                                val p = m.measure(c)
                                layout(0, 0) { p.place(right - p.width, top) }
                            }
                            if (kind != null) NxSpeedIndicator(kind, atAnchor)
                            else if (delay != null) NxDelayIndicator(NetplayText.inputDelay(delay), atAnchor)
                        }
                    }
                }
            }
        }
        notificationsView = view
        activity.findViewById<FrameLayout>(R.id.root).addView(view, menu.menuLayoutParams(activity.resources.configuration.orientation))
        waiting.forEach { notifications.push(it, null, LAUNCH_NOTICE_MS, SystemClock.elapsedRealtime(), overMenu = true) }
        waiting.clear()
        publishNotifications()
    }

    /**
     * A sentence of the launch's own (a missing BIOS, a damaged save), said before the overlay is up: held until that can
     * show it whole, as Android's toast cuts it to two lines.
     */
    fun launchNotice(msg: String) {
        waiting += msg
    }

    /**
     * Shows [msg] briefly: the in-game notice over the game or its open menu, or Android's toast where that would not be seen
     * ([noticeInGame]). Returns Android's toast, for a caller to take down early; null for the in-game notice.
     */
    fun toast(msg: String): android.widget.Toast? {
        if (noticeInGame(overlayUp = notificationsView != null, shown = host.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !host.adjustingButtons, leaving = host.quitting || activity.isFinishing)) {
            notifications.push(msg, null, GAME_NOTICE_MS, SystemClock.elapsedRealtime(), overMenu = true)
            publishNotifications()
            return null
        }
        return android.widget.Toast.makeText(activity, msg, android.widget.Toast.LENGTH_SHORT).also { it.show() }
    }

    private companion object {
        /** A brief notice over the game ([toast]): as long as Android's short toast, which it stands in for. */
        const val GAME_NOTICE_MS = 2000L
        /** A launch's sentence ([launchNotice]): time to read two or three lines while the game starts. */
        const val LAUNCH_NOTICE_MS = 6000L
    }
}
