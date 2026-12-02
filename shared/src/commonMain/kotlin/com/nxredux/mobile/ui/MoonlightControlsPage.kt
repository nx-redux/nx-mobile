package com.nxredux.mobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.nxredux.mobile.moonlight.MacroRunner
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.StreamPanel

/**
 * Tools -> Moonlight while a stream runs: the trackpad and the Keys pad, in the menu's own window. A half-folded phone
 * puts the stream above and this below; the pad is the stream's while it shows, and MENU (or the Menu
 * pill) opens the Moonlight page under it (apps, Quit session...) while the stream keeps running. It opens and ends with the
 * stream ([MoonlightScreenController]).
 */
@Composable
fun MoonlightControlsPage(state: AppState) {
    val ml = state.moonlightController ?: return
    val scope = rememberCoroutineScope()
    val runner = remember(ml) { MacroRunner(scope, ml.input) }
    DisposableEffect(runner) { onDispose { runner.cancelAll() } }
    StreamPanel(ml.input, ml.pad, ml.panelPrefs, runner, onMenu = { state.onButton(NxButton.MENU) })
}
