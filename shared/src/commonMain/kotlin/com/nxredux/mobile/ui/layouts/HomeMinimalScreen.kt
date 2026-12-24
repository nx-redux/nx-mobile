package com.nxredux.mobile.ui.layouts

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxTapNeverOpens
import com.nxredux.mobile.ui.pad.NxButton

@Composable
internal fun HomeMinimalScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onHint: ((NxButton) -> Unit)?,
    selected: MinimalSelected, onLayout: (HomeFrame) -> Unit, modifier: Modifier = Modifier, leaving: Boolean = false,
    iconsRoom: Dp = 0.dp, layoutKey: Any? = null,
) {
    HomePageShell(rows, selection, view, onSelect, onOpen, onLongPress, onLayout, modifier, layoutKey) { ctx ->
        val u = ctx.u
        val tv = ctx.tv
        var more by remember { mutableStateOf(false to false) }
        val names = remember(ctx.items) { homeListRows(ctx.items) }
        val bottom = if (tv) u.h - homeDockTop(u) + HOME_STRIP_MARGIN else 0f
        if (tv) MinimalScreen(
            names, ctx.parkedSelection, emptyList(), onSelect, onOpen, onLongPress, onHint, selected,
            Modifier.fillMaxSize().padding(bottom = bottom.dp).zIndex(-1f), top = iconsRoom.value,
            toBoxBottom = true, leaving = leaving, sizeRoomBelow = bottom.dp,
            lit = { selection() in names.indices },
        ) else {
            FramedMinimal(
                u, names, ctx.parkedSelection, onSelect, onOpen, onLongPress, onHint, selected, hasTools = ctx.hasTools,
                leaving = leaving, lit = { selection() in names.indices },
            ) { more = it }
            FramedListFades(u, more, hasTools = ctx.hasTools)
        }
    }
}

@Composable
internal fun FramedMinimal(
    u: HomeUnits, names: List<NxRow>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onHint: ((NxButton) -> Unit)?, selected: MinimalSelected, hasTools: Boolean, layoutKey: Any? = null, leaving: Boolean = false,
    lit: () -> Boolean = { true }, onSwipeSelect: ((Int) -> Unit)? = null, tapOpens: ((Int) -> Boolean)? = null,
    onPageRows: ((Int) -> Unit)? = null, onMore: (Pair<Boolean, Boolean>) -> Unit,
) = MinimalScreen(
    names, selection, emptyList(), onSelect, onOpen, onLongPress, onHint, selected,
    Modifier.fillMaxSize().padding(bottom = (u.h - homeViewBottom(u, hasTools)).dp).liftedBy(homeTopRowRoom(u).dp).zIndex(-1f), top = homeUntitledTop(u),
    toBoxBottom = true, hideHints = true, barRoom = 0.dp, layoutKey = layoutKey, leaving = leaving, onSwipeSelect = onSwipeSelect, lit = lit,
    tapOpens = tapOpens ?: NxTapNeverOpens, onPageRows = onPageRows, onMore = { a, b -> onMore(a to b) },
)

/** Shared Minimal body for Games, game lists, and Consoles/Collections/Apps tabs. */
@Composable
internal fun FramedMinimalScreen(
    names: List<NxRow>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onHint: ((NxButton) -> Unit)?, selected: MinimalSelected, modifier: Modifier = Modifier, layoutKey: Any? = null,
    leaving: Boolean = false, onSwipeSelect: ((Int) -> Unit)? = null, tapOpens: ((Int) -> Boolean)? = null,
    onPageRows: ((Int) -> Unit)? = null, onFrame: (HomeFrame) -> Unit = {},
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        LaunchedEffect(frame, onFrame) { onFrame(frame) }
        val u = remember(frame) { homeUnits(frame) }
        var more by remember { mutableStateOf(false to false) }
        FramedMinimal(
            u, names, selection, onSelect, onOpen, onLongPress, onHint, selected, hasTools = false,
            layoutKey = layoutKey, leaving = leaving, onSwipeSelect = onSwipeSelect, tapOpens = tapOpens, onPageRows = onPageRows,
        ) { more = it }
        FramedListFades(u, more, hasTools = false)
    }
}
