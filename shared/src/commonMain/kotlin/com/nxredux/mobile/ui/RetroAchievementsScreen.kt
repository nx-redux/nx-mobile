package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.achievements.RaDownload
import com.nxredux.mobile.achievements.RaState
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.NxProgressBody
import com.nxredux.mobile.ui.pad.NxButton

/**
 * The RetroAchievements tool, in the Settings root's look ([SettingsRootScreen]): while idle, bottom-left, the small
 * "RetroAchievements" label, its head (the user bold, then points and the last sync, [SettingsWordHead]) and the
 * actions as large words (Profile / Achievements / Sync now with the unlocks waiting / Settings, and Progress once
 * there is a download); a tap on a word opens it; a progress body while a sync, sign-in or reset runs (B cancels a
 * sync; the others run to the end). A download keeps the rows: it has a page of its own ([RaDownloadScreen]).
 * [focused] = false: the dimmed left pane of the column browser ([RaSplitScreen]), with no hints; [showHints] = false:
 * beside the profile, its hints drawn by the split ([RaPageWithProfile]).
 */
@Composable
fun RetroAchievementsScreen(
    controller: RaController, selectedIndex: Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier,
    onHint: ((NxButton) -> Unit)? = null,
    focused: Boolean = true,
    showHints: Boolean = true,
) {
    val state by controller.state.collectAsState()
    val download by controller.download.collectAsState()
    Box(modifier.fillMaxSize()) {
        val line = raProgressLine(state)
        if (line != null) {
            val cancellable = state is RaState.Syncing
            NxProgressBody(RA_TITLE, line, raProgressFraction(state), detail = raProgressDetail(state), hints = if (cancellable && focused) listOf(Hint(NxButton.B, "Cancel")) else emptyList(), onHint = onHint)
        } else {
            // Without its hints (the split's left pane) the empty bar still keeps the row, so the words sit on it there too.
            SettingsRootScreen(
                RA_TITLE, raPageWords(state, download), emptyList(), selectedIndex,
                // Unfocused is the split's left pane: its open row points at the page beside it, as Settings' section.
                onTap = { onSelect(it); onOpen(it) }, rowsFocused = !focused, hintBar = true, onHint = onHint,
                headline = raHeadline(state), description = raDetails(state),
                hints = if (focused && showHints) SETTINGS_ROOT_HINTS else emptyList(),
            )
        }
    }
}

/** The page's large words: its actions as [raRowLabel] names them. */
internal fun raPageWords(state: RaState, download: RaDownload?): List<String> =
    raPending(state).let { pending -> raRows(state, download).map { raRowLabel(it, download, pending) } }

/** The tool's name, its page's label. */
internal const val RA_TITLE = "RetroAchievements"
