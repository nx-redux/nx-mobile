package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.nxredux.mobile.cheats.db.CheatDatabase
import com.nxredux.mobile.cheats.db.CheatDbController
import com.nxredux.mobile.cheats.db.CheatDbState
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.NxDialog
import com.nxredux.mobile.ui.components.NxProgressBody
import com.nxredux.mobile.ui.components.jobProgressShown
import com.nxredux.mobile.ui.pad.NxButton

/**
 * The Cheats & Patches tool (the cheat database), in the Settings root's look ([SettingsRootScreen]): while idle,
 * bottom-left, the small label, its head (the install state bold, then size or counts and the last update) and the
 * actions as large words (Download / Check for updates / Remove), a tap opening one;
 * a progress body while working (B cancels), its bar run to full when the job ends well, and the remove confirm.
 * State comes straight from the controller.
 */
@Composable
fun CheatDbScreen(
    screen: Screen.CheatDb, controller: CheatDbController, selectedIndex: Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier,
    onHint: ((NxButton) -> Unit)? = null, onEnding: (Boolean) -> Unit = {},
) {
    val state by controller.state.collectAsState()
    Box(modifier.fillMaxSize()) {
        // The job's progress, or once it has ended well its bar running to full before the result shows ([jobProgressShown]).
        val progress = jobProgressShown(state, ::cheatDbProgress, ::cheatDbEndedWell)
        // A job over with its bar still running: presses wait for the result page ([onEnding]).
        val ending = progress != null && cheatDbProgressLine(state) == null
        DisposableEffect(ending) { onEnding(ending); onDispose { onEnding(false) } }
        if (progress != null) {
            // Removing and an unwinding cancel can't be cancelled (the controller ignores it), so they offer no B hint;
            // nor does a job already over.
            val hints = if (state is CheatDbState.Removing || state is CheatDbState.Cancelling || cheatDbProgressLine(state) == null) emptyList() else listOf(Hint(NxButton.B, "Cancel"))
            NxProgressBody(ToolKind.CHEAT_DB.toolName!!, progress.line, progress.fraction, hints = hints, onHint = onHint)
        } else {
            // The install state as the head's headline, its size or counts and last update the description.
            val details = cheatDbDetails(state, CheatDatabase.rowsFor(CheatDatabase.installTags).size)
            SettingsRootScreen(
                ToolKind.CHEAT_DB.toolName!!, cheatDbRows(state).map { it.label }, emptyList(), selectedIndex,
                onTap = { onSelect(it); onOpen(it) }, hintBar = true, onHint = onHint,
                headline = details.firstOrNull(), description = details.drop(1),
            )
        }
        if (screen.confirmRemove) {
            NxDialog(
                "Remove Cheats & Patches?", "Removes the downloaded files; your own cheat and patch files stay.",
                onConfirm = { onHint?.invoke(NxButton.A) }, confirmLabel = "Remove", onCancel = { onHint?.invoke(NxButton.B) },
            )
        }
    }
}
