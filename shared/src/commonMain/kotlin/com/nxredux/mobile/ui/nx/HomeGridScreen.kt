package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.homeItemUnits
import com.nxredux.mobile.ui.homeMonthCells
import com.nxredux.mobile.ui.homeStripRow
import kotlinx.coroutines.launch

private const val GRID_SCROLL_MS = 320
private val NO_STATS = HomeStats(null, null, signedIn = false, top = null, computed = false)

/**
 * Home as the Calm grid: everything to read at the top (the selection's badge, name and facts), the unit grid under it
 * (Continue 4 × 2 units, the cards and games 2 × 2, [homePack]) and the tools strip on the tab row. The first row rests
 * at the top; a later one is centred in the grid's visible room ([homeGridScroll], eased). Row focus greys the game art
 * of every row but the selection's ([homeArtTint]); [held] (a key held down) changes it at once.
 *
 * [rows] are Home's ([com.nxredux.mobile.ui.homeRows]): the grid's items, then the strip's squares. [gameInfo] gives a
 * game row's play time and achievements for the facts line. Reports its [HomeFrame] through [onLayout], again for each
 * [layoutKey]. A tap selects, a second opens ([nxTap]); a long press calls [onLongPress]; a vertical drag scrolls.
 */
@Composable
internal fun HomeGridScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView, held: () -> Boolean,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onLayout: (HomeFrame) -> Unit,
    gameInfo: (MainRow) -> GameInfo?, signedIn: Boolean, modifier: Modifier = Modifier, layoutKey: Any? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        LaunchedEffect(frame, layoutKey, onLayout) { onLayout(frame) }
        val u = remember(frame) { homeUnits(frame) }
        val grid = remember(rows) { rows.takeWhile { !homeStripRow(it) } }
        val strip = remember(rows) { rows.indices.filter { homeStripRow(rows[it]) } }
        val cells = remember(grid, u.cols) { homePack(grid.map(::homeItemUnits), u.cols) }
        val gridRows = (cells.maxOfOrNull { it.row } ?: -1) + 1
        val hasTools = strip.isNotEmpty()
        val viewBottom = homeViewBottom(u, hasTools)
        val tileH = u.span(2)
        val pitch = tileH + u.gap
        // The grid row holding the selection; null while the strip holds it.
        val focusRow by remember(cells) { derivedStateOf { cells.getOrNull(selection())?.row } }
        val portrait = frame.portrait
        val stats = view.stats ?: NO_STATS
        val monthCells = remember(stats) { homeMonthCells(stats.days, stats.monthDays) }
        val mostPictures = remember(view.top, portrait) { view.top?.let { gamePictures(it, null, portrait) } ?: HomePictures(emptyList(), null) }

        // The scroll: an offset read in the grid's layer. The strip leaves it where it is.
        val scroll = remember { Animatable(0f) }
        val maxScroll = homeGridScrollEnd(gridRows, u, hasTools)
        LaunchedEffect(focusRow, u, gridRows) {
            val row = focusRow ?: return@LaunchedEffect
            val to = homeGridScroll(row, gridRows, u, hasTools)
            if (to != scroll.value) scroll.animateTo(to, tween(GRID_SCROLL_MS, easing = NxMenuEasing))
        }
        val scope = rememberCoroutineScope()
        val decay = rememberSplineBasedDecay<Float>()
        val maxNow by rememberUpdatedState(maxScroll)
        val drag = Modifier.pointerInput(scroll) {
            val tracker = VelocityTracker()
            detectVerticalDragGestures(
                onDragStart = { tracker.resetTracking(); scope.launch { scroll.stop() } },
                onDragEnd = {
                    val v = -tracker.calculateVelocity().y / density
                    scope.launch {
                        scroll.updateBounds(0f, maxNow)
                        try { scroll.animateDecay(v, decay) } finally { scroll.updateBounds(null, null) }
                    }
                },
            ) { change, dy ->
                change.consume(); tracker.addPosition(change.uptimeMillis, change.position)
                scope.launch { scroll.snapTo((scroll.value - dy / density).coerceIn(0f, maxNow)) }
            }
        }

        val mode = LocalUnselectedArt.current
        // The grid, clipped at the strip's margin: rows scroll under the top block and into the bottom fade.
        Box(Modifier.fillMaxWidth().height(viewBottom.dp).clipToBounds().then(drag)) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationY = -scroll.value.dp.toPx() }) {
                cells.forEach { c ->
                    val i = c.index
                    val row = grid[i]
                    val at = Modifier.offset(u.x(c.col).dp, (HOME_GRID_TOP + c.row * pitch).dp).size(u.span(c.units).dp, tileH.dp)
                        .homeTaps(i, selection, onSelect, onOpen, onLongPress)
                    HomeLitSquare(i, selection) { lit ->
                        val tint = homeArtTint(mode, lit, focusRow == c.row, gameArt = true)
                        when (row) {
                            is MainRow.Continue -> HomeGameTile(remember(row, portrait) { homePictures(row, portrait) }, lit, tint, held(), 12.dp, at)
                            is MainRow.Pin, is MainRow.Shelf -> HomeGameTile(remember(row, portrait) { homePictures(row, portrait) }, lit, tint, held(), 8.dp, at)
                            MainRow.PickAGame -> HomeWelcomeCard(view.libraryGames, lit, at)
                            MainRow.MonthCard -> view.strip?.let { HomeMonthCard(it, monthCells, lit, at) }
                            MainRow.MostPlayedCard -> HomeMostPlayedCard(
                                homeTopName(row, stats), view.strip?.most?.time, mostPictures, lit, tint, held(), at,
                            )
                            else -> Unit
                        }
                    }
                }
            }
        }
        // Rows leaving upward pass under the top block: solid black, then the 20 dp fade, once the grid has scrolled.
        val scrolled by remember(scroll) { derivedStateOf { scroll.value > 0.5f } }
        if (scrolled) HomeTopFade(HOME_VIEW_TOP)
        HomeBottomFade(viewBottom)
        HomeToolsStrip(rows, strip, selection, u, centred = false, onSelect, onOpen, onLongPress)
        HomeTopDetails(rows, selection, stats, view, gameInfo, signedIn, u, portrait)
    }
}

/** The top block for the selected row, centred on the icons' line, short of the icons at the right. */
@Composable
private fun HomeTopDetails(
    rows: List<MainRow>, selection: () -> Int, stats: HomeStats, view: HomeView, gameInfo: (MainRow) -> GameInfo?,
    signedIn: Boolean, u: HomeUnits, portrait: Boolean,
) {
    val row = rows.getOrNull(selection()) ?: return
    val kind = homeKindOf(row) ?: return
    val facts = homeFacts(row, gameInfo(row), stats, signedIn, view.libraryGames, view.libraryConsoles, view.top?.system?.displayName)
    val tool = (row as? MainRow.PinnedTool)?.row?.kind
    Box(
        Modifier.fillMaxWidth().height((2 * HOME_ICONS_CENTRE).dp).pageFixed()
            .padding(start = u.insetStart.dp, end = (u.insetEnd + if (portrait) 96f else 130f).dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        HomeTopBlock(homeTopName(row, stats), kind, facts, toolKind = tool)
    }
}
