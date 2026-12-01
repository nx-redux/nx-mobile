package com.nxredux.mobile.ui.nx

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.HomeStrip
import com.nxredux.mobile.ui.MainRow

/**
 * Home in the Minimal style (Layouts → Home layout: Minimal): the stats strip, then Home's [rows] as big names
 * ([homeListRows]: Continue, the pinned games, the shelves' games, the pinned tools) in the shared Minimal layout
 * ([MinimalScreen]), the selected name's tag at the end of its name. The names' band runs from the strip's bottom (or,
 * with no strip, from under the page's icons: [iconsRoom]) to the box's bottom, the tab row's top: nothing shows under
 * either. [selected] keeps the selected name as laid out, where B's morph lands.
 */
@Composable
internal fun HomeMinimalScreen(
    rows: List<MainRow>, selection: () -> Int, strip: HomeStrip?,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onHint: ((NxButton) -> Unit)?,
    selected: MinimalSelected, modifier: Modifier = Modifier, leaving: Boolean = false, iconsRoom: Dp = 0.dp,
    iconsWidth: Float = HOME_HEADER_ICONS_ROOM,
) {
    val chrome = LocalLauncherChrome.current
    val portrait = LocalPortrait.current
    val inset = nxPageInset()
    val frame = HomeFrame(0f, 0f, portrait = portrait, textScale = LocalDensity.current.fontScale, stripScale = nxTextScale())
    // The strip in a header at the top, as on the other Home styles ([homeHeaderFor]); with no strip, the icons' room.
    val head = homeHeaderFor(frame, strip, chrome)
    val header = head.room.takeIf { strip != null }
    val names = remember(rows) { homeListRows(rows) }
    val top = header?.height ?: iconsRoom.value
    MinimalScreen(
        names, selection, emptyList(), onSelect, onOpen, onLongPress, onHint, selected, modifier, top = top,
        anchorTop = if (header != null && iconsRoom.value > 0f && top > iconsRoom.value) iconsRoom.value else null,
        hideHints = chrome.emptyBarRoom, toBoxBottom = true, leaving = leaving,
    ) {
        HomeStripOverlay(strip, header?.takeIf { head.drawn }, frame, inset, iconsWidth)
    }
}
