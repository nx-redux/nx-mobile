package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.moonlight.MacroParse
import com.nxredux.mobile.moonlight.MacroRunner
import com.nxredux.mobile.moonlight.MacroScript
import com.nxredux.mobile.moonlight.MouseButton
import com.nxredux.mobile.moonlight.PadButton
import com.nxredux.mobile.moonlight.PadButtons
import com.nxredux.mobile.moonlight.StreamInput
import com.nxredux.mobile.moonlight.StreamPanelPrefs
import com.nxredux.mobile.moonlight.StreamPanelTab
import com.nxredux.mobile.moonlight.TrackpadEngine

/**
 * The bottom screen while a stream runs, in the game panel's look (black, hollow pill rings): the tab pills and the
 * stream's state on top, then the Trackpad tab (a touch surface fed to a [TrackpadEngine], with Left / Middle / Right
 * buttons under it) or the Keys tab ([pad]'s buttons in a grid, each run by [runner]). Touch only; on a second display
 * full screen or under the fold of a folded phone, any size from about 360x300 dp to a tablet.
 */
@Composable
fun StreamPanel(
    input: StreamInput,
    pad: PadButtons,
    prefs: StreamPanelPrefs,
    runner: MacroRunner,
    modifier: Modifier = Modifier,
    /** Inside the NX menu: a Menu pill that goes back to the menu's own pages; null on a second screen of its own. */
    onMenu: (() -> Unit)? = null,
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    var tab by remember { mutableStateOf(prefs.startTab) }
    val streaming by input.streaming.collectAsState()
    BoxWithConstraints(modifier.fillMaxSize().background(colors.background)) {
        val buttonHeight = maxOf(SP_MOUSE_MIN, maxHeight * SP_MOUSE_SHARE)
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = SP_GUTTER, end = SP_GUTTER, top = 10.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                StreamPanelTab.entries.forEach { t ->
                    TabPill(t.label, selected = t == tab) {
                        if (t != tab) {
                            tab = t
                            prefs.rememberTab(t)
                        }
                    }
                }
                onMenu?.let { TabPill("Menu", selected = false, onClick = it) }
                Spacer(Modifier.weight(1f))
                // a narrow glass has the Menu pill there: the state is said only when it is not streaming
                if (onMenu == null || !streaming) Text(
                    if (streaming) "Streaming" else "Not streaming", color = colors.hint, fontFamily = font,
                    fontSize = SP_SMALL_SIZE, maxLines = 1,
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    StreamPanelTab.TRACKPAD -> TrackpadTab(input, prefs, buttonHeight)
                    StreamPanelTab.KEYS -> KeysTab(pad, runner)
                }
            }
        }
    }
}

/** A tab's pill: filled with the accent while [selected], else a hollow ring ([nxButtonRing]). */
@Composable
private fun TabPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalNxColors.current
    Box(
        Modifier.heightIn(min = SP_PILL_HEIGHT).clip(RoundedCornerShape(50))
            .then(if (selected) Modifier.background(colors.accent) else Modifier.nxButtonRing(colors))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, color = if (selected) colors.onAccent else colors.listText, fontFamily = LocalNxFont.current,
            fontSize = SP_SMALL_SIZE, maxLines = 1,
        )
    }
}

/**
 * The touch surface and the three mouse buttons under it. Every pointer on the surface goes to the engine (position in
 * the surface's px, the event's uptime); the buttons are their own targets, so a finger on one never moves the pointer.
 */
@Composable
private fun TrackpadTab(input: StreamInput, prefs: StreamPanelPrefs, buttonHeight: Dp) {
    val colors = LocalNxColors.current
    val currentPrefs by rememberUpdatedState(prefs)
    val engine = remember(input) { TrackpadEngine(input) { currentPrefs.trackpad.value } }
    var touching by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(SP_PAD_RADIUS)
    Column(
        Modifier.fillMaxSize().padding(start = SP_GUTTER, end = SP_GUTTER, bottom = SP_GUTTER),
        verticalArrangement = Arrangement.spacedBy(SP_GAP),
    ) {
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(shape)
                .background(colors.main.copy(alpha = 0.04f))   // role: the touch surface's faint ground
                .border(1.dp, colors.inkFaint, shape)
                .pointerInput(engine) {
                    try {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                for (c in event.changes) {
                                    val id = c.id.value
                                    val p = c.position
                                    when {
                                        c.changedToDownIgnoreConsumed() -> engine.down(id, p.x, p.y, c.uptimeMillis)
                                        c.changedToUpIgnoreConsumed() -> engine.up(id, p.x, p.y, c.uptimeMillis)
                                        c.pressed && c.positionChanged() -> engine.move(id, p.x, p.y, c.uptimeMillis)
                                    }
                                    c.consume()
                                }
                                touching = event.changes.any { it.pressed }
                            }
                        }
                    } finally {
                        touching = false
                        engine.cancel()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (!touching) Text("Trackpad", color = colors.inkDim, fontFamily = LocalNxFont.current, fontSize = SP_LABEL_SIZE, maxLines = 1)
        }
        Row(Modifier.fillMaxWidth().height(buttonHeight), horizontalArrangement = Arrangement.spacedBy(SP_GAP)) {
            MouseKey("L", MouseButton.LEFT, input, Modifier.weight(0.45f))
            MouseKey("M", MouseButton.MIDDLE, input, Modifier.weight(0.10f))
            MouseKey("R", MouseButton.RIGHT, input, Modifier.weight(0.45f))
        }
    }
}

/** A mouse button: down while any finger is on it (so it holds for a drag), up when the last lifts or the touch is cancelled. */
@Composable
private fun MouseKey(label: String, button: MouseButton, input: StreamInput, modifier: Modifier) {
    val colors = LocalNxColors.current
    val currentInput by rememberUpdatedState(input)
    var pressed by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(SP_TILE_RADIUS)
    Box(
        modifier.fillMaxSize().clip(shape)
            .background(if (pressed) colors.listText.copy(alpha = 0.16f) else Color.Transparent)   // role: a pressed button's shade
            .border(SP_RING, colors.hint.copy(alpha = 0.6f), shape)   // role: a button's grey ring
            .pointerInput(button) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    pressed = true
                    currentInput.mouseButton(button, true)
                    try {
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    } finally {
                        pressed = false
                        currentInput.mouseButton(button, false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = colors.listText, fontFamily = LocalNxFont.current, fontSize = SP_LABEL_SIZE, maxLines = 1)
    }
}

/** [pad]'s buttons in a grid that scrolls; a button whose script does not parse is dimmed (a tap does nothing). */
@Composable
private fun KeysTab(pad: PadButtons, runner: MacroRunner) {
    val colors = LocalNxColors.current
    val buttons by pad.buttons.collectAsState()
    if (buttons.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(horizontal = SP_GUTTER, vertical = SP_GUTTER), contentAlignment = Alignment.Center) {
            Text(
                "No buttons yet. Add some in Tools > Moonlight > Bottom screen.", color = colors.hint,
                fontFamily = LocalNxFont.current, fontSize = SP_SMALL_SIZE, textAlign = TextAlign.Center,
            )
        }
        return
    }
    val grid = rememberLazyGridState()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(SP_KEY_MIN_WIDTH),
        modifier = Modifier.fillMaxSize().nxScrollFade(grid),
        state = grid,
        contentPadding = PaddingValues(start = SP_GUTTER, end = SP_GUTTER, top = 4.dp, bottom = SP_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(SP_GAP),
        verticalArrangement = Arrangement.spacedBy(SP_GAP),
    ) {
        items(buttons, key = { it.id }) { b -> PadKey(b, runner) }
    }
}

/** One Keys tab button: a hollow pill with its label, shaded while pressed. */
@Composable
private fun PadKey(button: PadButton, runner: MacroRunner) {
    val colors = LocalNxColors.current
    val currentButton by rememberUpdatedState(button)
    val currentRunner by rememberUpdatedState(runner)
    val broken = remember(button.script) { MacroScript.parse(button.script) is MacroParse.Error }
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxWidth().heightIn(min = SP_KEY_HEIGHT).alpha(if (broken) NX_DISABLED_ALPHA else 1f)   // role: a script that does not parse
            .clip(RoundedCornerShape(50))
            .background(if (pressed) colors.listText.copy(alpha = 0.16f) else Color.Transparent)   // role: a pressed button's shade
            .nxButtonRing(colors)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        try { tryAwaitRelease() } finally { pressed = false }
                    },
                    onTap = { currentRunner.run(currentButton) },
                )
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            button.label, color = colors.listText, fontFamily = LocalNxFont.current, fontSize = SP_LABEL_SIZE,
            maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}

private val SP_GUTTER = 16.dp
private val SP_GAP = 8.dp
private val SP_PILL_HEIGHT = 40.dp      // a tab pill: a comfortable touch target
private val SP_PAD_RADIUS = 16.dp       // the touch surface's corners
private val SP_TILE_RADIUS = 18.dp      // a mouse button's corners, as the game panel's tiles
private val SP_RING = 1.5.dp            // a mouse button's grey ring, as [nxButtonRing]
private const val SP_MOUSE_SHARE = 0.18f   // the mouse buttons' height: this share of the panel...
private val SP_MOUSE_MIN = 56.dp        // ...and at least this
private val SP_KEY_MIN_WIDTH = 96.dp    // a Keys tab cell's least width
private val SP_KEY_HEIGHT = 56.dp       // and its least height
private val SP_LABEL_SIZE = 15.sp
private val SP_SMALL_SIZE = 13.sp
