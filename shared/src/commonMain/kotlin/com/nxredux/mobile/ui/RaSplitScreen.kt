package com.nxredux.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.LocalNxHintBarEnd
import com.nxredux.mobile.ui.nx.LocalNxHintBarStart
import com.nxredux.mobile.ui.nx.NxHintBar
import com.nxredux.mobile.ui.nx.nxListInset
import com.nxredux.mobile.ui.nx.nxPageInset

/**
 * The RetroAchievements column browser on a split window ([raSplitView]): the level the user is on ([page], drawn with
 * split = true) focused on the right; on the left, dimmed, with no hints, the level it came from ([AppState.raParent])
 * with the row that opened it highlighted. A tap on the left pane opens that level's row in place of the right one
 * ([AppState.raParentTap]). The RetroAchievements Settings sign-in prompt and confirms cover both panes.
 */
@Composable
internal fun RaSplitScreen(state: AppState, s: Screen, page: @Composable () -> Unit) {
    val parent = state.raParent(s)
    val panes: @Composable (Float) -> Unit = { share ->
        SplitPanes(
            left = { parent?.let { RaParentPane(state, it) } },
            // The page's hints start where its list does (the thumbnails' edge) and end on the screen's page inset.
            right = { CompositionLocalProvider(LocalNxHintBarStart provides nxListInset(), LocalNxHintBarEnd provides nxPageInset().end) { page() } },
            over = { if (s is Screen.RaSettings) RaSettingsDialogs(s, state, state::onButton) },
            leftShare = share,
        )
    }
    val c = state.achievements
    if (parent?.screen is Screen.RetroAchievements && c != null) RaPageShare(c, panes) else panes(SETTINGS_SPLIT_LEFT)
}

/**
 * The RetroAchievements [page] itself on a split window ([split]) with the signed-in player's summary beside it
 * ([RaProfilePane]): there as soon as the page opens, the pad staying on the page's words. One whole page while there
 * is no summary (signed out, not read yet), on a narrow window, and while a sync, sign-in or reset fills it.
 */
@Composable
internal fun RaPageWithProfile(state: AppState, c: RaController, split: Boolean, page: @Composable (showHints: Boolean) -> Unit) {
    val profile by state.raProfile.collectAsState()
    val ra by c.state.collectAsState()
    val p = profile
    if (!split || p == null || raProgressLine(ra) != null) return page(true)
    // Beside the page the summary is a preview of its Profile word (A opens it, where a long one scrolls).
    RaPageShare(c) { share ->
        SplitPanes(
            left = { page(false) },
            right = { RaProfilePane(p) },
            over = {
                Box(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalNxHintBarStart provides settingsSectionStart(), LocalNxHintBarEnd provides nxPageInset().end) {
                        NxHintBar(SETTINGS_ROOT_HINTS, Modifier.align(Alignment.BottomStart), onHint = state::onButton)
                    }
                }
            },
            leftShare = share,
            divider = false,
        )
    }
}

/** [panes] with the left pane's share wide enough for the page's word block, head included ([raSplitLeftWidth]). */
@Composable
private fun RaPageShare(c: RaController, panes: @Composable (Float) -> Unit) {
    val ra by c.state.collectAsState()
    val download by c.download.collectAsState()
    WithSettingsWordBlockWidth(RA_TITLE, raPageWords(ra, download), raHeadline(ra), raDetails(ra)) { blockWidth ->
        BoxWithConstraints(Modifier.fillMaxSize()) {
            panes(raSplitLeftShare(maxWidth, settingsSectionStart() + blockWidth, settingsPlateEnd()))
        }
    }
}

/** The dimmed left pane: [parent]'s level drawn as it was (a progress body on the RetroAchievements page too), its row lit. */
@Composable
private fun RaParentPane(state: AppState, parent: RaParent) {
    val c = state.achievements ?: return
    val tap: (Int) -> Unit = remember(parent.screen::class) { { i -> state.raParentTap(parent.screen, i) } }
    val dim = Modifier.alpha(UNFOCUSED_ALPHA)   // role: an unfocused pane, dimmed
    when (val p = parent.screen) {
        Screen.RetroAchievements -> RetroAchievementsScreen(c, parent.row, tap, tap, modifier = dim, focused = false)
        is Screen.RaConsoles -> RaConsolesScreen(p, parent.row, tap, tap, modifier = dim, onHint = {}, split = true, focused = false)
        is Screen.RaGames -> RaGamesScreen(p, parent.row, tap, tap, modifier = dim, onHint = {}, split = true, focused = false)
        is Screen.RaGame -> RaGameScreen(p, c, parent.row, tap, tap, modifier = dim, split = true, focused = false)
        else -> Box(Modifier.fillMaxSize())
    }
}

/**
 * A RetroAchievements level below its page as one page, or ([split]) as the focused right pane of [RaSplitScreen]: the
 * title without the tool's name, the settings' dialogs drawn by the split.
 */
@Composable
internal fun RaLevelPage(state: AppState, s: Screen, selection: State<ListSelection>, split: Boolean) {
    val c = state.achievements
    when (s) {
        is Screen.RaConsoles -> WithIndex(selection) { RaConsolesScreen(s, it, state::select, { state.openSelected() }, onHint = state::onButton, split = split) }
        is Screen.RaGames -> WithIndex(selection) { RaGamesScreen(s, it, state::select, { state.openSelected() }, onHint = state::onButton, split = split) }
        is Screen.RaGame -> c?.let { WithIndex(selection) { RaGameScreen(s, c, it, state::select, { state.openSelected() }, onHint = state::onButton, split = split) } } ?: Box(Modifier.fillMaxSize())
        is Screen.RaAchievement -> c?.let { RaAchievementScreen(s, c, onHint = state::onButton, split = split) } ?: Box(Modifier.fillMaxSize())
        Screen.RaProfile -> RaProfileScreen(state, onHint = state::onButton, split = split)
        is Screen.RaSettings -> {
            val truncated by state.settingInfoTruncated.collectAsState()   // the selected row's cut-off line: its X Info hint
            WithIndex(selection) {
                RaSettingsScreen(
                    s, state, it, state::select, { state.openSelected() }, onHint = state::onButton, split = split,
                    onSetting = state::settingEvent, onTruncated = state::onSettingInfoTruncated, truncated = truncated,
                )
            }
        }
        else -> Unit
    }
}
