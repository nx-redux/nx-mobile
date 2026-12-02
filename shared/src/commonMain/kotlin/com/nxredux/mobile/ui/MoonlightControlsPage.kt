package com.nxredux.mobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.nxredux.mobile.moonlight.MacroRunner
import com.nxredux.mobile.ui.nx.StreamPanel

/**
 * Tools -> Moonlight while a stream runs: the trackpad and the Keys pad, in the menu's own window (a stream on another
 * display). The pad is the stream's while it shows; MENU (or the Menu tab) opens the stream's own menu here
 * ([MoonlightScreenController.streamMenu]) while the stream keeps running. It opens and ends with the stream.
 */
@Composable
fun MoonlightControlsPage(state: AppState) {
    val ml = state.moonlightController ?: return
    val scope = rememberCoroutineScope()
    val runner = remember(ml) { MacroRunner(scope, ml.input) }
    DisposableEffect(runner) { onDispose { runner.cancelAll() } }
    StreamPanel(ml.input, ml.pad, ml.panelPrefs, runner, menu = state.moonlightStreamMenu)
}
