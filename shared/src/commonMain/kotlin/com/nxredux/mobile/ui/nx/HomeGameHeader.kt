package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.ui.GameHeaderLines
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.gamesTabHeaderHeight
import com.nxredux.mobile.ui.listed

/** List and Minimal Home's header: the selected game's [console] over its [line] (the Games tab header's line), or a tool's name alone. */
internal data class HomeGameHeader(val console: String, val line: List<InfoLine>)

/**
 * [row]'s header: a game's console over its line from [line]; a pinned tool's name alone, "Pinned tools" on the strip's
 * "+N" ([homeTopName], as the Calm grid's top names them); none for a row without either (Pick a game).
 */
internal fun homeGameHeader(row: MainRow?, line: (GameEntry) -> List<InfoLine>): HomeGameHeader? = when (row) {
    is MainRow.PinnedTool -> HomeGameHeader(row.row.label, emptyList())
    is MainRow.MoreTools -> HomeGameHeader("Pinned tools", emptyList())
    else -> row.listed()?.let { HomeGameHeader(it.system.displayName, line(it.game)) }
}

/**
 * Whether List and Minimal Home draw their header: on a handheld ([tv] has none: its dock holds the stats) while
 * Layouts → Page title shows ([LauncherChrome.listTitle]). Hidden, its room stays ([homeListTop]), so the names never move.
 */
internal fun homeGameHeaderShown(chrome: LauncherChrome, tv: Boolean): Boolean = !tv && chrome.listTitle

/**
 * Where List and Minimal Home's names start, dp: under the header on a handheld, as tall as the Games tab's
 * ([gamesTabHeaderHeight]) so both pages' names start alike, never above the icons' room ([iconsRoom]); a tablet
 * ([tv]) has no header (its dock holds the stats), so its names start under the icons.
 */
internal fun homeListTop(f: HomeFrame, tv: Boolean, iconsRoom: Float): Float = if (tv) iconsRoom else maxOf(iconsRoom, gamesTabHeaderHeight(f))

/**
 * List and Minimal Home's header, [height] dp: the selected game's console over its line ([homeGameHeader] of
 * [header]), the two lines centred on the icons' line as the Games tab's header ([GameHeaderLines]), short of the
 * icons ([endRoom]). Nothing for a row without a game.
 */
@Composable
internal fun HomeGameHeaderBlock(frame: HomeFrame, height: Float, header: () -> HomeGameHeader?, endRoom: Dp) {
    val current by rememberUpdatedState(header)
    val shown = remember { derivedStateOf { current() } }
    val facts = remember { derivedStateOf { shown.value?.line.orEmpty() } }
    val inset = nxPageInset()
    Box(Modifier.fillMaxWidth().height(height.dp).pageFixed()) {
        GameHeaderLines(
            frame, height, HOME_ICONS_CENTRE, facts, line = true, Modifier.fillMaxWidth().padding(start = inset.start, end = inset.end + endRoom),
        ) { style ->
            Text(shown.value?.console.orEmpty(), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
