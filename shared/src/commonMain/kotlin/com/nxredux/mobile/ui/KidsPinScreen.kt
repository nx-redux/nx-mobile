package com.nxredux.mobile.ui

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.kids.LocalNow
import com.nxredux.mobile.kids.PinPurpose
import com.nxredux.mobile.ui.components.nxListLabelSize
import com.nxredux.mobile.ui.components.nxPress
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxHighlight
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

internal sealed interface PinKey {
    data class Digit(val d: Int) : PinKey
    data object Back : PinKey
    data object Enter : PinKey
}

/** The PIN pad's keys in reading order, three to a row: 1–9, then Back, 0, Enter. */
internal val KIDS_PIN_KEYS: List<PinKey> = (1..9).map { PinKey.Digit(it) } + PinKey.Back + PinKey.Digit(0) + PinKey.Enter
internal const val KIDS_PIN_COLUMNS = 3
internal const val KIDS_PIN_LENGTH = 6

/** A PIN prompt's title for [purpose]. */
internal fun kidsPinTitle(purpose: PinPurpose): String = when (purpose) {
    PinPurpose.UNLOCK -> "Parent PIN"
    PinPurpose.SETUP_NEW, PinPurpose.CHANGE -> "Choose a PIN"
    PinPurpose.SETUP_CONFIRM -> "Enter the PIN again"
}

/**
 * The line under the dots: the wait after five wrong tries ("Try again in 12 s", whole seconds up), "Wrong PIN" after a
 * wrong one until a digit is typed, else the prompt's own [Screen.KidsPin.message] until then, or nothing.
 */
internal fun kidsPinStatus(s: Screen.KidsPin, nowMs: Long): String? = when {
    nowMs < s.waitUntil -> "Try again in ${ceil((s.waitUntil - nowMs) / 1000.0).toInt()} s"
    s.wrong > 0 && s.typed.isEmpty() -> "Wrong PIN"
    s.message != null && s.typed.isEmpty() -> s.message
    else -> null
}

/**
 * The filled dots to draw: the [live] count, except that while a wrong entry's shake runs and nothing new is typed
 * the row keeps the count it [held], so the entry itself is seen being refused. [held] null: no shake running.
 */
internal fun pinDotsShown(live: Int, held: Int?): Int = if (held != null && live == 0) held else live

/**
 * Kids Mode's PIN prompt: its title, a dot per digit (filled as typed) and a 3 × 4 pad of 1–9, Back, 0 and Enter,
 * the keys named in words. A wrong PIN shakes the dots still filled as entered, then empties them; the wait after the
 * fifth counts down in place of the keys' use. Taps press keys; the d-pad's key ([selectedIndex]) is lit as the menu's
 * selection is.
 */
@Composable
internal fun KidsPinScreen(
    s: Screen.KidsPin, selectedIndex: Int, now: () -> LocalNow?, onKey: (PinKey) -> Unit, modifier: Modifier = Modifier,
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val clock = { now()?.epochMs ?: 0L }
    // The wait's count: read as a wait starts (the value kept is from when the screen opened), then every quarter second while it runs.
    val nowMs by produceState(clock(), s.waitUntil) { value = clock(); while (value < s.waitUntil) { delay(250); value = clock() } }
    val status = kidsPinStatus(s, nowMs)
    val shake = remember { Animatable(0f) }
    // The dots as last drawn, read the moment a wrong try is counted: the controller has emptied the entry by then.
    val lastDots = remember { intArrayOf(s.typed.length) }
    val wrongDots = remember(s.wrong) { if (s.wrong == 0) null else lastDots[0] }
    SideEffect { lastDots[0] = s.typed.length }
    // The wrong try whose shake is over (or was typed over): until it catches up with s.wrong the row keeps wrongDots.
    var shaken by remember { mutableIntStateOf(s.wrong) }
    val dots = pinDotsShown(s.typed.length, wrongDots.takeIf { shaken != s.wrong })
    LaunchedEffect(s.wrong) {
        if (s.wrong == 0) return@LaunchedEffect
        shake.animateTo(0f, keyframes { durationMillis = 360; -14f at 60; 12f at 120; -8f at 180; 6f at 240; -3f at 300 })
        shaken = s.wrong
    }
    // A digit typed while the row shakes ends the hold for good: deleting it again must not bring the old dots back.
    LaunchedEffect(s.typed.length) { if (s.typed.isNotEmpty()) shaken = s.wrong }
    BoxWithConstraints(modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
        val gap = 12.dp
        // Four rows of keys fit the height and three the width: beside the title and dots on a wide screen, or where
        // under them the keys would be smaller than a thumb; under them on a screen near square (the Fold's cover) or tall.
        fun keyFor(room: Dp, across: Dp) = min(((room - gap * 3) / 4).value, ((across - gap * 2) / 3).value)
        val stacked = keyFor(maxHeight - PIN_MARGIN * 2 - PIN_HEAD - PIN_HEAD_GAP, maxWidth - PIN_MARGIN * 2)
        val beside = maxWidth > maxHeight * PIN_WIDE || (maxWidth > maxHeight && stacked < PIN_KEY_MIN.value)
        val gapBeside = if (maxWidth < PIN_ROOMY) 24.dp else 48.dp
        val key = (if (beside) keyFor(maxHeight - PIN_MARGIN * 2, maxWidth - PIN_MARGIN * 2 - PIN_DOTS_W - gapBeside) else stacked).coerceIn(PIN_KEY_MIN.value, 76f).dp
        val head: @Composable (Modifier) -> Unit = { m ->
            Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(kidsPinTitle(s.purpose), color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.headline(nxListLabelSize()), textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                Row(Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) }, horizontalArrangement = Arrangement.spacedBy(PIN_DOT)) {
                    repeat(KIDS_PIN_LENGTH) { i ->
                        val filled = i < dots
                        Box(Modifier.size(PIN_DOT).clip(CircleShape).then(if (filled) Modifier.background(colors.main) else Modifier.border(2.dp, colors.hint, CircleShape)))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(status ?: " ", color = if (status != null) colors.warning else colors.hint, fontFamily = font, fontSize = NxTextSizes.notice)
            }
        }
        val pad: @Composable () -> Unit = { PinPad(selectedIndex, key, gap, onKey) }
        // The keys keep their size beside a long title, which wraps.
        if (beside) Row(Modifier.padding(horizontal = PIN_MARGIN), verticalAlignment = Alignment.CenterVertically) { head(Modifier.weight(1f, fill = false)); Spacer(Modifier.width(gapBeside)); pad() }
        else Column(horizontalAlignment = Alignment.CenterHorizontally) { head(Modifier); Spacer(Modifier.height(PIN_HEAD_GAP)); pad() }
    }
}

private val PIN_HEAD = 110.dp      // the title, the dots and the status line
private val PIN_HEAD_GAP = 8.dp    // between them and the keys stacked
private val PIN_KEY_MIN = 40.dp    // the smallest key: under it, side by side
private val PIN_MARGIN = 16.dp     // the page's edges
private val PIN_DOT = 16.dp        // a dot, and the gap between two
private val PIN_DOTS_W = PIN_DOT * (KIDS_PIN_LENGTH * 2 - 1)
private val PIN_ROOMY = 560.dp     // narrower: a smaller gap side by side
private const val PIN_WIDE = 1.3f  // wider than tall by this much: side by side

/** The 3 × 4 keys, [key] square, [gap] apart. */
@Composable
private fun PinPad(selectedIndex: Int, key: Dp, gap: Dp, onKey: (PinKey) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        KIDS_PIN_KEYS.chunked(KIDS_PIN_COLUMNS).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEachIndexed { c, k -> PinKeyButton(k, lit = r * KIDS_PIN_COLUMNS + c == selectedIndex, key) { onKey(k) } }
            }
        }
    }
}

@Composable
private fun PinKeyButton(k: PinKey, lit: Boolean, size: Dp, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    val content = if (lit) colors.onAccent else colors.listText
    val label = when (k) {
        is PinKey.Digit -> k.d.toString()
        PinKey.Back -> "Back"
        PinKey.Enter -> "Enter"
    }
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 4)).nxPress(onTap)
            .then(if (lit) Modifier.background(nxHighlight()) else Modifier.background(colors.inkEdge)),
        contentAlignment = Alignment.Center,
    ) {
        val digit = k is PinKey.Digit
        Text(
            label, color = content, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
            fontSize = if (digit) (size.value * 0.4f).roundToInt().sp else NxTextSizes.buttonCompact,
        )
    }
}
