package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.TOOL_APPS_GAP

/** Below this tile height (dp) the grid neither draws nor reports its columns: a layout pass not yet at its size. */
internal const val GRID_TILE_MIN_DP = 40f

/** Whether a body [widthDp] × [heightDp] with grid [g] is a real layout (not a zero or tiny pass) to draw and report. */
internal fun gridDrawable(widthDp: Float, heightDp: Float, g: GridGeometry): Boolean =
    widthDp > 0f && heightDp > 0f && g.tileW > 0f && g.tileH >= GRID_TILE_MIN_DP && g.columns > 0

/** No tile info: every tile's caption is its name alone. */
private val NoTileInfoAt: (Int) -> List<InfoLine> = { emptyList() }

/**
 * The Grid style (main menu tabs, game lists), held either way: [tiles] row by row, scrolling up and down only
 * ([gridVertical]: columns from the width and the tiles' least width, at least 3 rows filling the box, a gap under its top). It rests on a
 * row; while more rows are beyond an edge it fades [NX_SCROLL_FADE], never a whole row; the selection stops on the second
 * row from an edge so it is never in it ([homeListScrollUniform]). A grid that fits sits on the box's bottom, its last row a gap
 * over what is under it. Sideways swipes are the main menu's (they switch tabs); Carousels alone scroll sideways.
 * Reports its columns through [onColumns], so the d-pad steps by whole rows ([gridStep]).
 * A game is drawn in colour while selected, the rest grey ([NxMenuTile]'s drained); a console, collection or tool as its
 * mark ([MenuMarkCell]), a console's logo alone on the Consoles tab ([consoles]). A tap selects, a tap on the selected one opens it, a long press calls
 * [onLongPress]. [games]: a game list's wide tiles, the bottom shade on the lit game with art.
 * [layoutKey]: the owner of this grid; a new key re-reports the columns. [topGap]: the dp under the box's top, null for
 * the grid's own gap. [restAtTop]: the rows start right under that gap whether or not they fit, any room left going
 * under the last row, as Home's unit grid does.
 */
@Composable
fun NxTileGrid(
    tiles: List<GridTile>, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onColumns: (columns: Int) -> Unit,
    tileInfo: (Int) -> List<InfoLine> = NoTileInfoAt,   // none: a game list's tiles show their names alone
    modifier: Modifier = Modifier,
    layoutKey: Any? = null,
    games: Boolean = false,
    consoles: Boolean = false,
    topGap: Float? = null,
    restAtTop: Boolean = false,
) {
    val portrait = LocalPortrait.current
    // In a pad skin the glass is the screen turned sideways for the matched rows, not the whole window round it.
    val window = splitWindow()
    val skin = LocalInSkin.current
    val density = LocalDensity.current
    val inset = nxPageInset()   // the first column's left edge and the last's right on it
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = maxWidth.value
        val height = maxHeight.value
        // Columns from the width and the tiles' least width; rows the height they have held sideways ([gridMatched]).
        val kind = when {
            games -> GridTileKind.SCREENSHOT
            consoles -> GridTileKind.LOGO
            tiles.all { it is GridTile.Tool } -> GridTileKind.ICON
            else -> GridTileKind.NAME
        }
        // Sized above the fixed gap over the tab row ([GRID_TAB_GAP], the last row's own gap part of it). Tools: the app
        // drawer's fixed tiles whatever the screen ([gridFixedTools]).
        val fixed = kind == GridTileKind.ICON
        val g = if (fixed) gridFixedTools(width, height - gridBandUnder(TOOL_APPS_GAP), inset.start.value, inset.end.value)
            else gridMatched(width, height - gridBandUnder(GRID_GAP), window.width.value, window.height.value, kind, portrait, inset.start.value, inset.end.value, skin = skin)
        if (!gridDrawable(width, height, g)) return@BoxWithConstraints
        // Tools: the fewest columns that fill the rows in view, the block centred ([toolsColumns]); else every column that fits.
        val columns = if (fixed) toolsColumns(tiles.size, g.columns, g.rows) else g.columns
        val rows = (tiles.size + columns - 1) / columns
        LaunchedEffect(layoutKey, tiles, columns, onColumns) { onColumns(columns) }   // again for a new reporter (the page now showing)

        val tapOpens = LocalNxTapOpens.current
        // The cells and the scroll get the selection as this State and read it in their own scopes, so a step does not
        // recompose the grid or its rows ([GridCell], [GridFollow]).
        val select = rememberUpdatedState(onSelect)
        val open = rememberUpdatedState(onOpen)
        val longPress = rememberUpdatedState(onLongPress)
        val info = rememberUpdatedState(tileInfo)
        val selection = rememberUpdatedState(selectedIndex)
        val state = rememberLazyListState()

        // Whole px, from the band itself: [gridVertical]'s rows fill it exactly, so a row a fraction of a px too tall
        // (rounding its dp) would drop the last one from view.
        val gapPx = with(density) { g.gap.dp.roundToPx() }
        val topPx = with(density) { (topGap ?: g.gap).dp.roundToPx() }
        // A gap under the box's top; at its bottom the fixed [GRID_TAB_GAP], the last row's own gap part of it.
        val tabGapPx = with(density) { gridBandUnder(g.gap).dp.roundToPx() }
        val band = (constraints.maxHeight - topPx - tabGapPx).coerceAtLeast(g.rows)
        // A row's px: the band's share (the rows fill it), or a fixed-height tile's own when that is less (the pad case).
        val pitchPx = minOf(band / g.rows, with(density) { (g.tileH + g.gap).dp.roundToPx() })
        val tileH = with(density) { (pitchPx - gapPx).toDp() }
        val tilePx = with(density) { g.tileW.dp.roundToPx() }
        val rowPx = constraints.maxWidth - with(density) { g.gutter.dp.roundToPx() + g.gutterEnd.dp.roundToPx() }
        val fits = rows * pitchPx <= band
        val whole = homeListViewport(band, rows * pitchPx, pitchPx)
        // Fewer than three rows in view (the pad under the page, scrolling): the selected row centred in the whole band,
        // half a row showing either side, its outer edge faded where more is that way ([nxScrollFade]), never on it.
        val roomy = fits || whole / maxOf(1, pitchPx) >= GRID_MIN_ROWS
        val viewport = if (roomy) whole else band
        GridFollow(state, selection, columns, rows, pitchPx, viewport, roomy)
        val hasLongPress = onLongPress != null
        // The band's room past the rows in view, shared over and under them so the room over the tiles matches the room
        // under them: a grid that fits leaves it when its tiles are held to their own height (from the rows the band
        // holds, not the rows there are, so a short grid's rows stay where a full one's are), a scrolling one past its
        // whole rows. Rows resting at the top leave it all under them.
        val slackPx = when {
            fixed || restAtTop -> 0
            fits -> gridBandSlackPx(band, g.rows, pitchPx)
            else -> (band - viewport) / 2
        }
        val onBottom = fits && !fixed && !restAtTop
        LazyColumn(
            // A grid that fits sits on the box's bottom; Tools' fixed tiles and resting rows start at its top.
            Modifier.align(if (onBottom) Alignment.BottomStart else Alignment.TopStart)
                .padding(
                    top = if (onBottom) 0.dp else with(density) { (topPx + slackPx).toDp() },
                    bottom = if (onBottom) with(density) { (tabGapPx + slackPx).toDp() } else 0.dp,
                )
                .fillMaxWidth().height(with(density) { (viewport - if (onBottom) slackPx else 0).toDp() })
                .nxScrollFade(state),
            // Tools that fit: centred in the box (a scrolling drawer starts at its top).
            state = state, verticalArrangement = if (fixed) (if (fits) Arrangement.Center else Arrangement.Top) else if (restAtTop) Arrangement.Top else Arrangement.Bottom,
            flingBehavior = if (roomy) rememberNxRowSnapFling(state) else rememberSnapFlingBehavior(state, SnapPosition.Center),
        ) {
            items(rows) { r ->
                // Each row its cells and the gap under them (the last row's: its gap over what is under the grid).
                Row(
                    Modifier.fillMaxWidth().height(with(density) { pitchPx.toDp() })
                        .padding(start = g.gutter.dp, end = g.gutterEnd.dp, bottom = g.gap.dp),
                    // Tools: each row centred, a short last row's tiles in the middle under the others.
                    horizontalArrangement = if (fixed) Arrangement.spacedBy(g.gap.dp, Alignment.CenterHorizontally) else Arrangement.spacedBy(g.gap.dp),
                ) {
                    for (c in 0 until columns) {
                        val i = r * columns + c
                        val tile = tiles.getOrNull(i) ?: break
                        val tileW = with(density) { gridCellWidthPx(c, tilePx, gapPx, rowPx).toDp() }
                        GridCell(tile, i, selection, info, select, open, longPress, hasLongPress, tapOpens, games, portrait, tileW, tileH)
                    }
                }
            }
        }
    }
}

/** Half the px a band of [band] has beyond its [bandRows] rows at [pitchPx]: the room a Grid that fits keeps under its rows. */
internal fun gridBandSlackPx(band: Int, bandRows: Int, pitchPx: Int): Int = ((band - bandRows * pitchPx) / 2).coerceAtLeast(0)

/**
 * The px width of the cell in [column] of a grid row [rowPx] wide inside its gutters: the tile's width in whole px
 * ([tilePx]) unless less is left after the cells and [gapPx] gaps before it, as a Row gives its last child only what
 * remains when the rounded cells and gaps overrun the row by a px or two. The cell is laid out at this width and its
 * tile told the same, so a tile never draws for a px it does not have.
 */
internal fun gridCellWidthPx(column: Int, tilePx: Int, gapPx: Int, rowPx: Int): Int =
    minOf(tilePx, rowPx - column * (tilePx + gapPx)).coerceAtLeast(0)

/**
 * [NxTileGrid]'s scroll: keeps the selected row clear of the faded row ([roomy]: moving freely until the second row from
 * an edge) or centred in [viewport], over [rows] rows [pitchPx] tall. Its own scope, reading the selection's row through a
 * derived state: a step within a row recomposes nothing here. The first placement is instant, later moves animate.
 */
@Composable
private fun GridFollow(state: LazyListState, selection: State<() -> Int>, columns: Int, rows: Int, pitchPx: Int, viewport: Int, roomy: Boolean) {
    val selectedRow by remember(selection, columns) { derivedStateOf { selection.value() / columns } }
    val placed = remember(state) { BooleanArray(1) }
    LaunchedEffect(selectedRow, rows, pitchPx, viewport, roomy) {
        val row = selectedRow
        if (row !in 0 until rows) return@LaunchedEffect
        snapshotFlow { state.layoutInfo }.first { it.totalItemsCount == rows && it.visibleItemsInfo.isNotEmpty() }
        val current = state.firstVisibleItemIndex * pitchPx + state.firstVisibleItemScrollOffset
        val target = if (roomy) homeListScrollUniform(rows, pitchPx, row, viewport, current, margin = 1)
            else gridCentredScroll(row, rows, pitchPx, viewport)
        val (index, offset) = homeListAnchorUniform(rows, pitchPx, target)
        val animate = placed[0]
        placed[0] = true
        if (target != current) { if (animate) state.animateScrollToItem(index, offset) else state.scrollToItem(index, offset) }
    }
}

/**
 * One [NxTileGrid] cell, tile [i], lit while it is the selection. In composition the cell and its tile read only that
 * derived lit state (the info rows too, which every game tile asks for), so a step recomposes the cell left and the
 * cell reached; the others' arguments stay the same instances, so they skip and their tap handlers keep running.
 */
@Composable
private fun GridCell(
    tile: GridTile, i: Int, selection: State<() -> Int>, info: State<(Int) -> List<InfoLine>>,
    select: State<(Int) -> Unit>, open: State<(Int) -> Unit>, longPress: State<((Int) -> Unit)?>, hasLongPress: Boolean,
    tapOpens: (Int) -> Boolean, games: Boolean, portrait: Boolean, tileW: Dp, tileH: Dp,
) {
    val litState = remember(i, selection) { derivedStateOf { i == selection.value() } }
    val lit by litState
    Box(
        Modifier.size(tileW, tileH).pointerInput(i, hasLongPress) {
            detectTapGestures(
                onTap = { nxTap(i, i == selection.value(), tapOpens(i), select.value, open.value) },
                onLongPress = if (hasLongPress) { _ -> longPress.value?.invoke(i) } else null,
            )
        },
    ) {
        // A game: its picture, grey unless selected ([NxMenuTile]'s drained); a console, collection or tool: its mark in
        // a faint edge ([MenuMarkCell]).
        if (tile is GridTile.Game) NxMenuTile(
            // Every tile's name, as Home's (dimmed unless selected); [tileInfo] only under the selected one.
            tile, lit = lit, caption = true, info = remember(litState, info) { { if (litState.value) info.value(i) else emptyList() } },
            logoInset = 0f to 0f, portrait = portrait, modifier = Modifier.fillMaxSize(), titleSize = 14.sp * nxTextScale(),
            gameFade = games, statsSize = 14.sp * nxTextScale() * 0.8f, drained = true, captionAlways = true,
            tileSize = DpSize(tileW, tileH),
        )
        else MenuMarkCell(tile, lit, tileW.value, tileH.value)
    }
}

/**
 * The scroll (px) that centres row [row] of [rows] [pitch] px rows in a [viewport] px tall, held to the list's ends (the
 * first rows rest at the top, the last at the bottom).
 */
internal fun gridCentredScroll(row: Int, rows: Int, pitch: Int, viewport: Int): Int =
    (row * pitch - (viewport - pitch) / 2).coerceIn(0, (rows * pitch - viewport).coerceAtLeast(0))
