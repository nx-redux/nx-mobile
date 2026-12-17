package com.nxredux.mobile.ui.nx

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val NotificationShape = RoundedCornerShape(12.dp)

/**
 * Where the in-game notifications sit ([pill] / [toasts] are their anchors). [CORNERS]: the progress pill top-left, the
 * toasts bottom-left. [TOP_CENTRE]: both top-centre, the toasts stacked under the pill, clear of the landscape
 * overlay pad's system row in the top corners and its d-pad bottom-left (in portrait over a pad too: at the top, never
 * down on a DS / 3DS touch screen).
 */
enum class NxNotificationPlacement(val pill: Alignment, val toasts: Alignment) {
    CORNERS(Alignment.TopStart, Alignment.BottomStart),
    TOP_CENTRE(Alignment.TopCenter, Alignment.TopCenter),
}

/**
 * The sides [placement] lets the safe-area inset reach (on top of the host's safe sides): top-centre only the vertical
 * ones, so a cutout on one side cannot push the column off the screen's centre into the far system row
 * ([nxTopCentreMaxWidth] already keeps clear of the cutout on both); the corners every side.
 */
fun nxNotificationInsetSides(placement: NxNotificationPlacement): WindowInsetsSides =
    if (placement == NxNotificationPlacement.TOP_CENTRE) WindowInsetsSides.Vertical
    else WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical

/**
 * [NxNotificationPlacement.TOP_CENTRE] while a pad is shown: the landscape overlay pad (the clusters over the game), or
 * [onPicture], a portrait screen over a pad whose picture's place is known (bottom-left would put the toasts on a DS /
 * 3DS touch screen; the host lifts top-centre's width cap there, which is the landscape pad's). Else the corners.
 */
fun nxNotificationPlacement(overlayPadShown: Boolean, onPicture: Boolean = false): NxNotificationPlacement =
    if (overlayPadShown || onPicture) NxNotificationPlacement.TOP_CENTRE else NxNotificationPlacement.CORNERS

internal const val NX_TOAST_FADE_IN_MS = 160
internal const val NX_TOAST_GROW_MS = 200
internal const val NX_TOAST_FADE_OUT_MS = 120
internal const val NX_TOAST_SHRINK_MS = 160

private val toastEnter = fadeIn(tween(NX_TOAST_FADE_IN_MS, easing = NxMenuEasing)) + expandVertically(tween(NX_TOAST_GROW_MS, easing = NxMenuEasing))
private val toastExit = fadeOut(tween(NX_TOAST_FADE_OUT_MS, easing = NxMenuEasing)) + shrinkVertically(tween(NX_TOAST_SHRINK_MS, easing = NxMenuEasing))
/** An unlock's badge starts this much smaller and springs to its size: the one toast that was earned. */
private const val BADGE_POP_FROM = 0.8f
private val badgePop = spring<Float>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)

/**
 * The ids drawn after the queue changed to [live]: those [shown] keep their places (one that left the queue stays
 * until its fade ends), the new ones follow in the queue's order.
 */
internal fun toastsShownAfter(shown: List<Long>, live: List<Long>): List<Long> = shown + live.filter { it !in shown }

/** A toast on screen: in the queue, or fading out after it left ([state] heading to false). */
private class ShownToast(val toast: NxToast) {
    val state = MutableTransitionState(false).apply { targetState = true }
    /** Its badge's scale. Kept here, not in the toast's composable: a new placement composes that afresh, and the pop must not play again. */
    val badgeScale = Animatable(BADGE_POP_FROM)
}

/**
 * The in-game notification overlay: the progress [pill] and the [toasts] (newest at the bottom) where [placement] puts
 * them; a single anchor (top-centre) stacks them at most [topCentreMaxWidth] wide. Display only but a toast's button
 * ([NxToast.action], its tap to [onAction] with the toast's id) and its Close ([onDismiss]): nothing else consumes pointer input, so touches reach the
 * game and the virtual pad beneath it. The content keeps inside the safe area (cutout and
 * system bars) on [safeSides] before the 12 dp margin; a host whose overlay does not reach a screen edge leaves that
 * side out, so it is not inset twice. Sizes are physical, not a share of the screen height.
 */
@Composable
fun NxNotifications(
    toasts: List<NxToast>, pill: NxProgressPill?, modifier: Modifier = Modifier,
    safeSides: WindowInsetsSides = WindowInsetsSides.Horizontal + WindowInsetsSides.Vertical,
    placement: NxNotificationPlacement = NxNotificationPlacement.CORNERS,
    topCentreMaxWidth: Dp = Dp.Infinity,
    onAction: (Long) -> Unit = {},
    onDismiss: (Long) -> Unit = {},
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val text = NxTextSizes.notice
    val padding = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    val gap = 5.dp
    // The queue drops a toast at once; it is kept here until its fade ends.
    val shown = remember { mutableStateListOf<ShownToast>() }
    LaunchedEffect(toasts) {
        val live = toasts.map { it.id }
        shown.forEach { if (it.toast.id !in live) it.state.targetState = false }
        toastsShownAfter(shown.map { it.toast.id }, live).drop(shown.size).forEach { id -> shown += ShownToast(toasts.first { it.id == id }) }
    }
    val keptPill = remember { arrayOfNulls<NxProgressPill>(1) }
    if (pill != null) keptPill[0] = pill
    // A column anchored at its top keeps each item's gap under it, one anchored at its bottom over it: the gap leaves with the item.
    val gapBelow = placement.toasts != Alignment.BottomStart
    val itemGap = if (gapBelow) Modifier.padding(bottom = gap) else Modifier.padding(top = gap)
    val pillContent: @Composable (Modifier) -> Unit = { m ->
        AnimatedVisibility(pill != null, enter = toastEnter, exit = toastExit) {
            keptPill[0]?.let { p ->
                Row(
                    m.background(colors.modalPanel, NotificationShape).then(padding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (p.badgePath != null) {
                        NxBadge(p.badgePath, 22.5.dp)
                        Spacer(Modifier.width(7.5.dp))
                    }
                    Text(p.title, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = text, maxLines = 1)
                    Spacer(Modifier.width(7.5.dp))
                    Text(p.value, color = colors.hint, fontFamily = font, fontSize = text, maxLines = 1)
                }
            }
        }
    }
    val toastsContent: @Composable () -> Unit = {
        shown.forEach { item ->
            key(item.toast.id) {
                val toast = item.toast
                if (item.state.isIdle && !item.state.currentState) LaunchedEffect(Unit) { shown.remove(item) }
                AnimatedVisibility(item.state, enter = toastEnter, exit = toastExit) {
                    if (toast.action != null) {
                        // a toast with buttons (the layout tip): its words wrapping, Close and its button on a row under them
                        Column(itemGap.background(colors.modalPanel, NotificationShape).then(padding)) {
                            Text(toast.text, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = text)
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                NoticeButton(NOTICE_CLOSE, text, primary = true) { onDismiss(toast.id) }
                                NoticeButton(toast.action, text) { onAction(toast.id) }
                            }
                        }
                    } else Row(
                        itemGap.background(colors.modalPanel, NotificationShape).then(padding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (toast.badgePath != null) {   // session notices carry no badge: the text starts flush
                            // Already at its size after the first run: composed again, this moves nothing.
                            LaunchedEffect(Unit) { item.badgeScale.animateTo(1f, badgePop) }
                            // about the height of the two-line unlock text
                            NxBadge(toast.badgePath, 35.dp, Modifier.graphicsLayer { val s = item.badgeScale.value; scaleX = s; scaleY = s })
                            Spacer(Modifier.width(7.5.dp))
                        }
                        Text(toast.text, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = text)
                    }
                }
            }
        }
    }
    val safe = WindowInsets.displayCutout.union(WindowInsets.systemBars).only(safeSides).only(nxNotificationInsetSides(placement))
    Box(modifier.fillMaxSize().windowInsetsPadding(safe).padding(12.dp)) {
        if (placement.pill == placement.toasts) {
            // One anchor: a single column, the pill on top and the toasts under it.
            // At most [topCentreMaxWidth] wide ([nxTopCentreMaxWidth]): a long toast wraps between the pad's system rows.
            Column(Modifier.align(placement.pill).widthIn(max = topCentreMaxWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                pillContent(Modifier.padding(bottom = gap))
                toastsContent()
            }
        } else {
            Box(Modifier.align(placement.pill)) { pillContent(Modifier) }
            Column(Modifier.align(placement.toasts)) { toastsContent() }
        }
    }
}

/**
 * A toast's button ([NxNotifications]): a pill, its [word] at the notices' [size]; the [primary] one (the left, Close)
 * filled with the accent, the other outlined. A tap calls [onTap].
 */
@Composable
private fun NoticeButton(word: String, size: androidx.compose.ui.unit.TextUnit, primary: Boolean = false, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    val ground = if (primary) Modifier.background(colors.accent, NotificationShape)
    else Modifier.border(1.dp, colors.listText.copy(alpha = 0.5f), NotificationShape)   // role: the button's edge
    Text(
        word, color = if (primary) colors.onAccent else colors.listText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
        fontSize = size, maxLines = 1,
        modifier = Modifier.clip(NotificationShape).nxPress(onTap).then(ground).padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

/** The word on a toast's Close button. */
private const val NOTICE_CLOSE = "Close"
