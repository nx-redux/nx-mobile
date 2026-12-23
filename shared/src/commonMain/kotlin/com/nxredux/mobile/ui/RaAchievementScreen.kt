package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.tryOr
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.NxHintBar
import com.nxredux.mobile.ui.components.NxPageTitle
import com.nxredux.mobile.ui.components.rememberStepScroll
import com.nxredux.mobile.ui.components.withScrollHint
import com.nxredux.mobile.ui.ingame.AchievementDetail
import com.nxredux.mobile.ui.pad.NxButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.Flow

/**
 * One achievement in full under its game's page title, the same body as the in-game menu's detail page, over a Back hint
 * (and Scroll while it is taller than the page: [scrollSteps], the host's UP and DOWN for it).
 * [split]: the focused right pane of the column browser ([RaSplitScreen]), titled without the tool's name.
 */
@Composable
fun RaAchievementScreen(
    screen: Screen.RaAchievement, controller: RaController, modifier: Modifier = Modifier,
    onHint: ((NxButton) -> Unit)? = null,
    split: Boolean = false,
    scrollSteps: Flow<Int>? = null,
) {
    val a = screen.achievement
    val muted by produceState(false, screen.game.hash, a.id) {
        value = tryOr({ false }) { a.id in controller.mutes.load(screen.game.hash) }
    }
    // A new achievement starts at its top.
    val scroll = key(a.id) { rememberStepScroll(steps = scrollSteps) }
    Column(modifier.fillMaxSize()) {
        NxPageTitle(toolPageTitleHead(screen, split).orEmpty(), suffix = toolPageCount(screen))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AchievementDetail(a, raBadgeModel(screen.badges, a), muted, scroll = scroll)
        }
        // The Scroll hint's tap is the page's own: a step down, and back to the top from the end.
        NxHintBar(
            listOf(Hint(NxButton.B, "Back")).withScrollHint(scrollSteps != null && scroll.canScroll),
            onHint = onHint?.let { hint -> { b -> if (b == NxButton.DOWN) scroll.onScrollHint() else hint(b) } },
        )
    }
}
