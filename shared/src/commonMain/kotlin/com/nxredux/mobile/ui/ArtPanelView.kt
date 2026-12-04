package com.nxredux.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.NX_TILE_CORNER
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.SlidePanel
import com.nxredux.mobile.ui.nx.nxModalButton
import com.nxredux.mobile.ui.nx.nxModalSmall
import com.nxredux.mobile.ui.nx.nxScrollFade
import com.nxredux.mobile.ui.nx.NX_SCROLL_FADE
import com.nxredux.mobile.ui.nx.nxKeepRoom

/** The room above the panel's header and under its grid: tighter than the Details panel's, so the art grid gets it. */
private val ART_PANEL_EDGE = 10.dp
private val ART_TILE_GAP = 10.dp
/** The grid's common columns: a 4-column tab's tile spans 5, a 5-column one's 4. */
private const val ART_GRID_COLUMNS = 20

/**
 * The art panel ([ArtPanel]) sliding in from the right over a game list: the game's name, then the shown tab's title
 * and its choices (previews shaped to the art; a placeholder while one loads, "Couldn't load" dimmed when it could not),
 * each with its source under it and a check on the one in use. A message instead while the art is fetched or the list
 * read. A tap on the scrim closes it ([onDismiss]); a tap on a tile picks it ([onTap]).
 */
@Composable
fun ArtPanelOverlay(
    panel: ArtPanel?, onTap: (Int) -> Unit, onTab: (Int) -> Unit, onHint: (NxButton) -> Unit, onDismiss: () -> Unit,
) {
    // The last panel shown, so it slides out with its content after it closed.
    var last by remember { mutableStateOf(panel) }
    if (panel != null) last = panel
    SlidePanel(panel != null, onDismiss) {
        last?.let { ArtPanelBody(it, onTap) }
    }
}

@Composable
private fun ColumnScope.ArtPanelBody(p: ArtPanel, onTap: (Int) -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Text(
        p.title, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = ART_PANEL_EDGE, bottom = 4.dp),
        color = colors.listText, fontFamily = font, fontSize = nxModalButton(), fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(4.dp))
    Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = ART_PANEL_EDGE), contentAlignment = Alignment.Center) {
        when (p.phase) {
            ArtPanelPhase.FETCHING -> ArtPanelMessage("Fetching art…")
            ArtPanelPhase.LOADING -> ArtPanelMessage("Looking for pictures…")
            ArtPanelPhase.READY -> p.current?.let { ArtGrid(p, it, onTap) }
        }
    }
}

@Composable
private fun ArtGrid(p: ArtPanel, tab: ArtTab, onTap: (Int) -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val grid = rememberLazyGridState()
    val columns = artTabColumns(tab.slot)
    val first = if (p.message != null) 2 else 1   // the message's and the heading's items before the tiles
    val focusItem = first + p.focus
    val topItem = if (p.focus < columns) 0 else focusItem   // a first-row tile brings the heading (and message) too
    val fadePx = with(LocalDensity.current) { NX_SCROLL_FADE.roundToPx() }
    // A d-pad move past the viewport scrolls just far enough to show the focused item whole, clear of the fade, with the
    // row past it in view ([nxKeepRoom]; a neighbour not laid out yet taken as the focused row).
    LaunchedEffect(focusItem, p.tab, tab.tiles.size) {
        val info = grid.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == focusItem }
        val head = info.visibleItemsInfo.firstOrNull { it.index == topItem }
        val top = info.viewportStartOffset
        val end = info.viewportEndOffset - info.afterContentPadding
        when {
            item == null || head == null -> grid.animateScrollToItem(topItem)
            else -> {
                val h = item.offset.y + item.size.height - head.offset.y
                val above = if (topItem > 0) info.visibleItemsInfo.lastOrNull { it.offset.y + it.size.height <= head.offset.y }?.size?.height ?: item.size.height else null
                val below = if (focusItem < info.totalItemsCount - 1) info.visibleItemsInfo.firstOrNull { it.offset.y >= item.offset.y + item.size.height }?.size?.height ?: item.size.height else null
                val (b, a) = nxKeepRoom(h, above, below, fadePx, end - top)
                when {
                    head.offset.y - b < top -> grid.animateScrollBy((head.offset.y - b - top).toFloat())
                    item.offset.y + item.size.height + a > end -> grid.animateScrollBy((item.offset.y + item.size.height + a - end).toFloat())
                }
            }
        }
    }
    LazyVerticalGrid(
        GridCells.Fixed(ART_GRID_COLUMNS), Modifier.fillMaxSize().nxScrollFade(grid, strong = true), state = grid,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(ART_TILE_GAP), verticalArrangement = Arrangement.spacedBy(ART_TILE_GAP),
    ) {
        p.message?.let { m ->
            item(span = { GridItemSpan(maxLineSpan) }, key = "message") {
                Text(m, color = colors.hint, fontFamily = font, fontSize = nxModalSmall(), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "heading-${tab.slot}") {
            Text(tab.title, Modifier.fillMaxWidth(), color = colors.hint, fontFamily = font, fontSize = nxModalSmall(), fontWeight = FontWeight.SemiBold)
        }
        val span = ART_GRID_COLUMNS / columns
        itemsIndexed(tab.tiles, key = { _, t -> t.option.key }, span = { _, _ -> GridItemSpan(span) }) { i, t ->
            ArtTileView(t, tab.aspect, lit = i == p.focus, current = p.isCurrent(t)) { onTap(i) }
        }
    }
}

/** One option: its preview in a box of [aspect] (outlined in the accent while [lit]) fitted whole, a check while [current], its label under it. */
@Composable
private fun ArtTileView(t: ArtTile, aspect: Float, lit: Boolean, current: Boolean, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val shape = RoundedCornerShape(NX_TILE_CORNER.dp)
    Column(Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(aspect).clip(shape).background(colors.background)
                .border(if (lit) 3.dp else 1.dp, if (lit) colors.accent else colors.inkEdge, shape),
            contentAlignment = Alignment.Center,
        ) {
            val image = t.image
            when {
                image != null -> AsyncImage(model = image.value, contentDescription = t.label, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(if (lit) 3.dp else 1.dp))
                t.failed -> Text("Couldn't load", Modifier.alpha(0.6f), color = colors.hint, fontFamily = font, fontSize = nxModalSmall(), textAlign = TextAlign.Center)   // role: a preview that would not load, dimmed
                else -> Box(Modifier.size(22.dp).clip(CircleShape).background(colors.inkEdge))   // loading
            }
            if (current) CurrentMark(Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
        Text(
            t.label, Modifier.fillMaxWidth().padding(top = 4.dp), color = if (lit) colors.listText else colors.hint, fontFamily = font,
            fontSize = nxModalSmall(), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}

/** The picture in use now: a tick on an accent disc. */
@Composable
private fun CurrentMark(modifier: Modifier) {
    val colors = LocalNxColors.current
    Canvas(modifier.size(20.dp).clip(CircleShape).background(colors.accent)) {
        val w = size.width
        val tick = Path().apply {
            moveTo(w * 0.27f, w * 0.52f)
            lineTo(w * 0.44f, w * 0.68f)
            lineTo(w * 0.74f, w * 0.35f)
        }
        drawPath(tick, colors.onAccent, style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun ArtPanelMessage(text: String) {
    val colors = LocalNxColors.current
    Text(text, Modifier.padding(horizontal = 24.dp), color = colors.hint, fontFamily = LocalNxFont.current, fontSize = nxModalSmall(), textAlign = TextAlign.Center)
}
