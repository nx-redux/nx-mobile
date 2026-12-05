package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.library.path
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.Listed
import kotlin.math.floor
import kotlinx.coroutines.launch

private const val GRID_SCROLL_MS = 320

/** The games across a row of [cols] units: every game is 2 × 2 units. */
internal fun gamesGridColumns(cols: Int): Int = (cols / 2).coerceAtLeast(1)

/** Game [index]'s cell in a grid of [cols] units. */
internal fun gamesGridCell(index: Int, cols: Int): HomeCell {
    val across = gamesGridColumns(cols)
    return HomeCell(index, (index % across) * 2, index / across, 2)
}

/**
 * The rows of a [rows]-row grid at [g] to draw while it is scrolled [scroll] dp: those in its view and one either side
 * ([tileH] tall, [pitch] apart), so a library of thousands draws a handful of tiles.
 */
internal fun gamesGridRowsShown(scroll: Float, rows: Int, g: HomeGridGeometry, tileH: Float, pitch: Float): IntRange {
    if (rows <= 0) return IntRange.EMPTY
    val first = floor((scroll - g.top - tileH) / pitch).toInt()
    val last = floor((scroll + g.viewBottom - g.top) / pitch).toInt() + 1
    return first.coerceAtLeast(0)..last.coerceAtMost(rows - 1)
}

/**
 * A game list's Grid (the Games tab's and a console's) as Home's Calm grid: the selected game's name (its [place] in the list beside it), its console and its
 * one-line stats ([line]: [com.nxredux.mobile.ui.gameListHeaderLine], as List's and Minimal's headers) at the top,
 * centred on the icons' line and short of their [iconsRoom]; under it the games 2 × 2 units on Home's unit grid, picture
 * only, the ring on the selection and Row focus greying the other rows' art. No tools strip: the grid runs to the tab
 * row, or a console's list's hint bar. The first row rests at the top; a later one is centred in the view ([homeGridScroll], eased). Reports its games
 * across through [onColumns] (the d-pad steps by them), again for each [layoutKey]. A tap selects, a second opens; a
 * long press calls [onLongPress]; a vertical drag scrolls.
 */
@Composable
internal fun GamesGridScreen(
    entries: List<Listed>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onColumns: (Int) -> Unit, line: () -> List<InfoLine>, place: () -> String?, iconsRoom: Dp,
    modifier: Modifier = Modifier, layoutKey: Any? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        val u = remember(frame) { homeUnits(frame) }
        LaunchedEffect(u.cols, layoutKey, onColumns) { onColumns(gamesGridColumns(u.cols)) }
        // Home's handheld placing on every screen: the top block above, no strip or dock below.
        val g = remember(u) { HomeGridGeometry(HOME_GRID_TOP, HOME_VIEW_TOP, u.h) }
        val across = gamesGridColumns(u.cols)
        val gridRows = (entries.size + across - 1) / across
        val tileH = u.span(2)
        val pitch = tileH + u.gap
        val focusRow by remember(across) { derivedStateOf { selection().takeIf { it >= 0 }?.let { it / across } } }
        val portrait = frame.portrait

        val scroll = remember(layoutKey) { Animatable(0f) }
        val maxScroll = homeGridScrollEnd(gridRows, u, g)
        LaunchedEffect(focusRow, u, gridRows, scroll) {
            val to = homeGridScroll(focusRow, gridRows, u, g)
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
        // Only the rows in view (and one either side) are composed; the window moves a row at a time, not every frame.
        val shown by remember(scroll, gridRows, g, tileH, pitch) { derivedStateOf { gamesGridRowsShown(scroll.value, gridRows, g, tileH, pitch) } }

        val mode = LocalUnselectedArt.current
        Box(Modifier.fillMaxWidth().height(g.viewBottom.dp).clipToBounds().then(drag)) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationY = -scroll.value.dp.toPx() }) {
                for (r in shown) for (k in 0 until across) {
                    val i = r * across + k
                    val entry = entries.getOrNull(i) ?: break
                    key(entry.game.path) {
                        val c = gamesGridCell(i, u.cols)
                        val at = Modifier.offset(u.x(c.col).dp, (g.top + c.row * pitch).dp).size(u.span(2).dp, tileH.dp)
                            .homeTaps(i, selection, onSelect, onOpen, onLongPress)
                        HomeLitSquare(i, selection) { lit ->
                            val tint = homeArtTint(mode, lit, focusRow == c.row, gameArt = true)
                            HomeGameTile(remember(entry, portrait) { gameTilePictures(entry, null, portrait) }, lit, tint, instant = false, radius = 8.dp, modifier = at)
                        }
                    }
                }
            }
        }
        val scrolled by remember(scroll) { derivedStateOf { scroll.value > 0.5f } }
        if (scrolled) HomeTopFade(g.viewTop)
        HomeBottomFade(g.viewBottom)
        GamesTopBlock(entries, selection, line, place, u, iconsRoom)
    }
}

/** The selected game's name in the accent, its place in the list beside it, then its console and its stats line, on the icons' line. */
@Composable
private fun GamesTopBlock(entries: List<Listed>, selection: () -> Int, line: () -> List<InfoLine>, place: () -> String?, u: HomeUnits, iconsRoom: Dp) {
    val entry = entries.getOrNull(selection()) ?: return
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Box(
        Modifier.fillMaxWidth().height((2 * HOME_ICONS_CENTRE).dp).pageFixed().padding(start = u.insetStart.dp, end = u.insetEnd.dp + iconsRoom),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    entry.shown, color = colors.accent, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(18f), lineHeight = homeSp(20f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                place()?.let { Text(it, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(13f), maxLines = 1, softWrap = false) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(entry.system.displayName, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(12f), lineHeight = homeSp(16f), maxLines = 1, softWrap = false)
                HomeFactsLine(line(), homeSp(12f), Modifier.weight(1f).height(homeSp(16f).value.dp))
            }
        }
    }
}
