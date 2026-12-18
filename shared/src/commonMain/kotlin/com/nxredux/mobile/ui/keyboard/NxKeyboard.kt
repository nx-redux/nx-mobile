package com.nxredux.mobile.ui.keyboard

import androidx.compose.runtime.CompositionLocalProvider
import com.nxredux.mobile.ui.nx.LocalNxHintBarReach
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import com.nxredux.mobile.ui.nx.NxMenuEasing
import com.nxredux.mobile.ui.nx.overlayShown
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.nxredux.mobile.ui.nx.nxKeyboardTop
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.AppState
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFontWeights
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxHintBar
import com.nxredux.mobile.ui.nx.nxHighlight
import androidx.compose.ui.text.style.TextOverflow
import com.nxredux.mobile.ui.nx.touchOnly

/**
 * What the buttons do on the keyboard right now, for its hint row: on a key, typing and the shortcuts; in the field,
 * the cursor. START ([confirmLabel]) and B (cancel) answer the box from anywhere, so they are in every row: the box has
 * no buttons of its own.
 */
fun keyboardHints(entry: TextEntry, confirmLabel: String): List<Hint> {
    val answers = listOf(Hint(NxButton.START, confirmLabel), Hint(NxButton.B, "Cancel"))
    return when (entry.focus) {
        is EntryFocus.Keys -> listOf(Hint(NxButton.A, "Type"), Hint(NxButton.X, "Delete"), Hint(NxButton.Y, "Space")) + answers
        // A password's field: A shows or hides it.
        EntryFocus.Field -> (if (entry.fields[entry.active].password) listOf(
            Hint(NxButton.LEFT, "Move cursor"), Hint(NxButton.A, if (entry.reveal) "Hide" else "Show"), Hint(NxButton.X, "Delete"), Hint(NxButton.Y, "Space"),
        ) else listOf(Hint(NxButton.LEFT, "Move cursor"), Hint(NxButton.X, "Delete"), Hint(NxButton.Y, "Space"))) + answers
    }
}

/** A key's word; Done's is the open prompt's own ([confirmLabel]: "Sign in", "Search", "OK"). */
private fun label(key: Key, entry: TextEntry, confirmLabel: String): String = when (key) {
    is Key.Char -> if (entry.shift) key.c.uppercaseChar().toString() else key.c.toString()
    Key.Shift -> "⇧"
    Key.Symbols -> if (entry.page == KeyPage.LETTERS) "#+=" else "abc"
    Key.Space -> "space"
    Key.Backspace -> "⌫"
    Key.Paste -> "Paste"
    Key.Next -> "Next"
    Key.Done -> confirmLabel
}

/** A key's height where the screen has the room. */
private val KEY_HEIGHT = 40.dp
/** The least a key shrinks to on a short screen: still a fingertip's target on a small handheld. */
private val KEY_MIN_HEIGHT = 22.dp
/** The share of the window's height the keyboard (keys and hint row) may take. */
private const val KEYBOARD_MAX_SHARE = 0.58f
/** The hint row's height under the keys, and the room over them. */
private val KEYBOARD_HINTS_ROOM = 40.dp
private val KEYBOARD_TOP = 8.dp

/**
 * The NX keyboard: [entry]'s page of keys, the pad's highlight lit while it is on a key, a tap moving it there and typing ([onKey]);
 * its hint row under the keys, a tapped hint sent as its button ([onHint]). Done is the prompt's one action: it reads
 * [confirmLabel] and wears the accent, as a modal's main button does.
 */
@Composable
fun NxKeyboard(entry: TextEntry, onKey: (KeyPos) -> Unit, onHint: (NxButton) -> Unit, confirmLabel: String, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val rows = NxKeys.rows(entry.page, entry.twoFields)
    val lit = (entry.focus as? EntryFocus.Keys)?.at
    val gap = 6.dp
    // A short screen: the keys give way, so the prompt's box above them and the hint row under them both stay in sight.
    val window = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    // With no pad there is no hint row under the keys: they keep the same room below as above.
    val under = if (touchOnly()) KEYBOARD_TOP else KEYBOARD_HINTS_ROOM
    val keyHeight = KEY_HEIGHT.let { full ->
        if (window <= 0.dp) full
        else ((window * KEYBOARD_MAX_SHARE - under - KEYBOARD_TOP - gap * (rows.size - 1)) / rows.size).coerceIn(KEY_MIN_HEIGHT, full)
    }
    val haptics = LocalHapticFeedback.current
    // A finger landing between two keys stays on the keyboard: let through, it reaches the prompt's scrim behind and cancels.
    Column(
        modifier.fillMaxWidth().background(colors.modalPanel).pointerInput(Unit) { detectTapGestures { } }.navigationBarsPadding().padding(top = KEYBOARD_TOP),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 8.dp).padding(bottom = if (touchOnly()) KEYBOARD_TOP else 0.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
            rows.forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEachIndexed { c, key ->
                        val on = lit == KeyPos(r, c)
                        val action = key == Key.Done
                        Box(
                            Modifier.weight(NxKeys.width(key)).height(keyHeight)
                                .background(if (on) colors.main else if (action) nxHighlight() else colors.fieldGround, RoundedCornerShape(8.dp))
                                .pointerInput(r, c) {
                                    // A light tick under the finger, as a phone's keyboard gives (the system's haptics setting rules it).
                                    detectTapGestures { haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap); onKey(KeyPos(r, c)) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label(key, entry, confirmLabel), color = if (on) colors.listTextSelected else if (action) colors.onAccent else colors.listText,
                                fontFamily = LocalNxFontWeights.current, fontWeight = if (on || action) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        // Docked across the screen, so never reaching past it.
        CompositionLocalProvider(LocalNxHintBarReach provides 0.dp) { NxHintBar(keyboardHints(entry, confirmLabel), onHint = onHint, always = true) }
    }
}

/** The keyboard's slide up from under the bottom edge; leaving is the answer to a close, so quicker. */
internal const val KEYBOARD_IN_MS = 220
internal const val KEYBOARD_OUT_MS = 160

/** How far under its place the keyboard is drawn: [hidden] of its own [height] (1: all of it under the edge, 0: at rest). */
internal fun keyboardSlideY(hidden: Float, height: Float): Float = hidden.coerceIn(0f, 1f) * height

/**
 * The keyboard's top that a prompt's box keeps clear of ([nxKeyboardTop]): where the keys come to rest ([restTop]), never
 * where their slide has them, so the box is placed once; none while the keyboard leaves (its prompt has closed).
 */
internal fun keyboardTopFor(restTop: Float?, leaving: Boolean): Float? = restTop.takeIf { !leaving }

/**
 * The NX keyboard while a prompt types through it ([AppState.textEntry]), nothing otherwise: laid over the bottom of
 * what it is placed on ([modifier]), which keeps its size, so only the prompt's box makes room for the keys
 * ([nxKeyboardTop]). It slides up by its own height and, the prompt closed, back down: kept drawn as it last was for
 * that, taking no input; shown again meanwhile, it turns round from where it is. Only the window the player holds draws
 * it (the bottom screen in dual mode).
 */
@Composable
fun NxKeyboardBar(state: AppState, modifier: Modifier = Modifier) {
    val entry by state.textEntry.collectAsState()
    var kept by remember { mutableStateOf<TextEntry?>(null) }
    val hidden = remember { Animatable(1f) }
    val restTop = remember { arrayOfNulls<Float>(1) }
    val up = entry != null
    LaunchedEffect(entry) { entry?.let { kept = it } }
    LaunchedEffect(up) {
        if (up) {
            nxKeyboardTop.value = keyboardTopFor(restTop[0], leaving = false)
            hidden.animateTo(0f, tween(KEYBOARD_IN_MS, easing = NxMenuEasing))
        } else if (kept != null) {
            nxKeyboardTop.value = null
            hidden.animateTo(1f, tween(KEYBOARD_OUT_MS, easing = NxMenuEasing))
            kept = null
        }
    }
    DisposableEffect(Unit) { onDispose { nxKeyboardTop.value = null } }
    val (e, leaving) = overlayShown(entry, kept) ?: return
    // The closed prompt's word stays on Done while the keys leave.
    val confirm = remember { arrayOf("") }
    if (!leaving) confirm[0] = state.textEntryConfirmLabel
    val leavingNow by rememberUpdatedState(leaving)
    // Measured where it rests: the slide below is a layer's translation, which this box does not follow.
    Box(modifier.onGloballyPositioned { restTop[0] = it.positionInRoot().y; nxKeyboardTop.value = keyboardTopFor(restTop[0], leavingNow) }) {
        Box(Modifier.graphicsLayer { translationY = keyboardSlideY(hidden.value, size.height) }) {
            NxKeyboard(e, onKey = state::keyboardTapKey, onHint = state::onButton, confirmLabel = confirm[0])
            // Its prompt is gone: a tap now would type into nothing, or reach the page behind the keys.
            if (leaving) Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
        }
    }
}
