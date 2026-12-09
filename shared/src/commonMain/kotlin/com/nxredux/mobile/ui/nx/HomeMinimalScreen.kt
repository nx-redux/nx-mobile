package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.nxredux.mobile.ui.MENU_TOP_ROW_ROOM
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.homeGridEnd
import com.nxredux.mobile.ui.homeMonthCells

/** Minimal Home's names on a tablet, dp. */
private const val HOME_MINIMAL_TV_NAME = 50f
private val NO_STATS = HomeStats(null, null, signedIn = false, top = null, computed = false)

/**
 * Home in the Minimal style: Home's games as big names ([homeMinimalRows]: each with its tag, as List's) in the shared
 * Minimal layout ([MinimalScreen]), on a handheld from right under the top row ([homeUntitledTop]: no name line, the
 * selected name is the big one) down to the fade over the bottom row, the
 * strip on the tab row. On a tablet the names are 50 dp and the dock holds the tools and the stats chips. While the
 * strip holds the selection the names keep the game last selected in its place, unlit. Reports its [HomeFrame] through
 * [onLayout] (the strip's places follow it). [selected] keeps the selected name as laid out, where B's morph lands.
 */
@Composable
internal fun HomeMinimalScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onHint: ((NxButton) -> Unit)?,
    selected: MinimalSelected, onLayout: (HomeFrame) -> Unit, modifier: Modifier = Modifier, leaving: Boolean = false,
    iconsRoom: Dp = 0.dp, layoutKey: Any? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        LaunchedEffect(frame, layoutKey, onLayout) { onLayout(frame) }
        val u = remember(frame) { homeUnits(frame) }
        var more by remember { mutableStateOf(false to false) }   // names above, names below the content area
        val tv = u.face == HomeFace.TV
        val end = remember(rows, tv) { homeGridEnd(rows, tv) }
        val names = remember(rows, end) { homeMinimalRows(rows.take(end)) }
        val strip = remember(rows, end) { (end until rows.size).toList() }
        // The strip's square selected: the names stay on the game they left.
        val parked = remember { intArrayOf(0) }
        val nameAt = remember(names) {
            { val s = selection(); if (s in names.indices) s.also { parked[0] = it } else parked[0].coerceIn(0, (names.size - 1).coerceAtLeast(0)) }
        }
        // A tablet's room over the dock; a handheld's content area ends on the bottom row's top ([homeViewBottom]).
        val bottom = if (tv) u.h - homeDockTop(u) + HOME_STRIP_MARGIN + HOME_FADE else 0f
        val contentEnd = if (tv) bottom else u.h - homeViewBottom(u, strip.isNotEmpty())
        // A handheld: no name line (the selected name is the big one), the names right under the top row.
        val top = if (tv) homeListTop(frame, tv, iconsRoom.value) else homeUntitledTop(u)
        MinimalScreen(
            names, nameAt, emptyList(), onSelect, onOpen, onLongPress, onHint, selected,
            Modifier.fillMaxSize().padding(bottom = contentEnd.dp).then(if (tv) Modifier else Modifier.liftedBy(MENU_TOP_ROW_ROOM)).zIndex(-1f), top = top,
            toBoxBottom = true, leaving = leaving, nameSize = HOME_MINIMAL_TV_NAME.takeIf { tv }, sizeRoomBelow = bottom.dp,
            // The selection on the other tabs' line: the bottom row is not part of the page (the tablet's dock is).
            lineRoomBelow = if (tv) 0.dp else bottom.dp, lit = { selection() in names.indices },
            onMore = if (tv) null else { a, b -> more = a to b },
        )
        if (tv) {
            val stats = view.stats ?: NO_STATS
            val dock = rows.drop(end)
            HomeDock(
                rows, strip.filterIndexed { k, _ -> dock[k] != MainRow.MonthCard && dock[k] != MainRow.MostPlayedCard },
                rows.indexOf(MainRow.MonthCard).takeIf { it >= end }, rows.indexOf(MainRow.MostPlayedCard).takeIf { it >= end },
                view.strip, remember(stats) { homeMonthCells(stats.days, stats.monthDays) }, homeTopName(MainRow.MostPlayedCard, stats),
                view.top?.let { gamePictures(it, null, frame.portrait).urls.firstOrNull() }, selection, u, onSelect, onOpen, onLongPress,
            )
        } else {
            // The grid's two overlay fades, each only with names beyond it.
            if (more.first) HomeTopFade(homeDetailsTop(u), top = homeDetailsTop(u))
            HomeBottomBand(u, hasTools = strip.isNotEmpty(), fade = more.second)
            HomeToolsStrip(rows, strip, selection, u, onSelect, onOpen, onLongPress)
        }
    }
}
