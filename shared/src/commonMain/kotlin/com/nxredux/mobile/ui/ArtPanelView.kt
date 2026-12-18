package com.nxredux.mobile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import com.nxredux.mobile.ui.nx.touchOnly
import com.nxredux.mobile.ui.nx.NxTouchButtons
import com.nxredux.mobile.ui.nx.emptyStateButtons
import com.nxredux.mobile.ui.nx.LocalNxHintBarHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import com.nxredux.mobile.ui.nx.nxModalCaptionLine
import com.nxredux.mobile.ui.nx.nxMenuModalOverhead
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.ui.nx.NxEmptyBox
import com.nxredux.mobile.ui.nx.NxEmptyBoxMessage
import com.nxredux.mobile.scraper.ScraperSystems
import com.nxredux.mobile.scraper.SourceId
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.ui.nx.HINT_GLYPH_SIZE
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.KeepUntilLoaded
import com.nxredux.mobile.ui.nx.LocalControllerConnected
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.LocalNxHintBarEnd
import com.nxredux.mobile.ui.nx.LocalNxHintBarStart
import com.nxredux.mobile.ui.nx.LocalPadBelow
import com.nxredux.mobile.ui.nx.MenuTabRow
import com.nxredux.mobile.ui.nx.ModalKind
import com.nxredux.mobile.ui.nx.NX_SCROLL_FADE
import com.nxredux.mobile.ui.nx.NX_TILE_CORNER
import com.nxredux.mobile.ui.nx.NxBadgeGlyph
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxButtonGlyph
import com.nxredux.mobile.ui.nx.NxDialog
import com.nxredux.mobile.ui.nx.NxHintBar
import com.nxredux.mobile.ui.nx.NxList
import com.nxredux.mobile.ui.nx.NxModal
import com.nxredux.mobile.ui.nx.NxOverlayExit
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.SlidePanel
import com.nxredux.mobile.ui.nx.nxKeepRoom
import com.nxredux.mobile.ui.nx.nxModalSmall
import com.nxredux.mobile.ui.nx.nxModalText
import com.nxredux.mobile.ui.nx.nxScrollFade
import kotlin.math.abs

/** The room above the panel's tab row and under its hints. */
private val ART_PANEL_EDGE = 10.dp
/** The panel's inset from its sides: the tabs, the game's name, the art and the hints line up on it. */
private val ART_PANEL_GUTTER = 24.dp
private val ART_TILE_GAP = 10.dp
/** A row of choices (with its labels): at most this share of the room's height. */
private const val TILE_ROW_SHARE = 0.34f
/** The art in use: at most this share of the room's height, and of the rows' width. */
private const val IN_USE_HEIGHT_SHARE = 0.5f
private const val IN_USE_MAX_WIDTH_SHARE = 0.55f
/** The art in use's least height when the room is short. */
private val IN_USE_FLOOR = 48.dp
/** The room under the art in use, and above and under the grid. */
private val IN_USE_BOTTOM = 6.dp
private val GRID_PAD = 8.dp
/** A tile label's line as a share of its text size. */
private const val TILE_LABEL_LINE = 1.4f
/** The gap between the L1 and R1 glyphs. */
private val SHOULDER_GAP = 6.dp
/** The gap between the game list's source words. */
private val SOURCE_GAP = 14.dp
/** The game list's row height, and its tallest before it scrolls. */
private val PICK_ROW = 40.dp
private val PICK_LIST_MAX = 280.dp
/** The widest the panel's message gets at the end of the game's line. */
private val ART_NOTE_MAX = 220.dp
/** The gap between the game's name and the message after it. */
private val ART_NOTE_GAP = 12.dp
/** The "Searching…" box giving way to the results, a result joining them, and the "Looking…" tile leaving. */
private const val ART_RESULTS_FADE_MS = 150
/** A result's picture arriving in its tile. */
private const val ART_PICTURE_FADE_MS = 150

/** A grid item that fades in where it joins a tab already showing, and out where it leaves ([leaves]); it never slides. */
private fun LazyGridItemScope.artItemFade(leaves: Boolean): Modifier = Modifier.animateItem(
    fadeInSpec = tween(ART_RESULTS_FADE_MS, easing = LinearEasing),
    placementSpec = null,
    fadeOutSpec = if (leaves) tween(ART_RESULTS_FADE_MS, easing = LinearEasing) else null,
)

/**
 * The art panel ([ArtPanel]) sliding in from the right over the whole game list: its tabs across the top (L1 / R1, or a tap on
 * a word), the game and its console, then the shown tab's art in use large with "In use" and its source beside it, and
 * its choices in rows below (previews shaped to the art, "In use" on the one in use, the source under each), fading
 * where more scrolls in; the hints along the bottom. "Which game is this?" ([GamePick]) and the Delete confirm show
 * over it. B or the system back closes it ([onDismiss] stays for the panel frame's scrim); a tap on a tile or a game list row picks it ([onTap]); a tap on
 * a tab shows it ([onTab]); a tap on a hint sends its button ([onHint]).
 */
@Composable
fun ArtPanelOverlay(
    panel: ArtPanel?, onTap: (Int) -> Unit, onTab: (Int) -> Unit, onHint: (NxButton) -> Unit, onDismiss: () -> Unit,
) {
    // The last panel shown, so it slides out with its content after it closed.
    var last by remember { mutableStateOf(panel) }
    if (panel != null) last = panel
    SlidePanel(panel != null, onDismiss, fullWidth = true) {
        last?.let { ArtPanelBody(it, onTap, onTab, onHint) }
    }
    panel?.confirmDelete?.let { slot ->
        val kind = panel.tabs.firstOrNull { it.slot == slot }?.title ?: artTabTitle(slot)
        NxDialog(
            "Delete the ${kind.replaceFirstChar { it.lowercase() }}?",
            "${gameLine(panel)}. A fetch won't bring it back until you pick one here.",
            // The panel's controller takes the pad: the dialog lights Delete, A's, and leaves the host's focus alone.
            onConfirm = { onHint(NxButton.A) }, confirmLabel = "Delete", onCancel = { onHint(NxButton.B) }, buttonFocus = 0,
        )
    }
    panel?.gamePick?.let { GamePickSheet(panel, it, onTap, onHint) }
}

/** "<game> · <console>", or the game alone. */
private fun gameLine(p: ArtPanel): String = if (p.console.isBlank()) p.title else "${p.title} · ${p.console}"

@Composable
private fun ColumnScope.ArtPanelBody(p: ArtPanel, onTap: (Int) -> Unit, onTab: (Int) -> Unit, onHint: (NxButton) -> Unit) {
    val colors = LocalNxColors.current
    Spacer(Modifier.height(ART_PANEL_EDGE))
    if (p.tabs.isNotEmpty()) ArtTabRow(p, onTab)
    Row(Modifier.fillMaxWidth().padding(horizontal = ART_PANEL_GUTTER, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            gameLine(p), Modifier.weight(1f),
            color = colors.hint, fontFamily = LocalNxFont.current, fontSize = nxModalSmall(), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        // Outside the scroll: a line that comes and goes here moves nothing under it.
        artPanelNote(p)?.let {
            Text(
                it, Modifier.padding(start = ART_NOTE_GAP).widthIn(max = ART_NOTE_MAX),
                color = colors.hint, fontFamily = LocalNxFont.current, fontSize = nxModalSmall(), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
    val tab = p.current
    // Each tab's own: a tab's first layout then has no items before it to fade from, so switching tabs stays instant.
    val grid = key(tab?.slot) { rememberLazyGridState() }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        when {
            tab != null -> ArtTabView(p, tab, grid, maxWidth, maxHeight, onTap, onHint)
            p.phase == ArtPanelPhase.FETCHING -> ArtPanelMessage("Fetching art…")
            p.phase == ArtPanelPhase.LOADING -> ArtPanelMessage("Looking for pictures…")
            else -> ArtPanelMessage("None found")
        }
    }
    val ready = p.phase == ArtPanelPhase.READY && tab != null
    // An empty tab shows its ways out (Wrong game?, Search again) in its own middle, so the bar leaves them out.
    val empty = ready && !p.searching && p.tiles.isEmpty()
    val hints = buildList {
        if (tab != null && (grid.canScrollForward || grid.canScrollBackward)) add(Hint(NxButton.DOWN, "Scroll"))
        if (ready && p.tiles.isNotEmpty()) add(Hint(NxButton.A, "Use"))
        if (ready && !empty) add(Hint(NxButton.X, "Search again"))
        if (ready && !empty && p.canPickGame) add(Hint(NxButton.Y, "Wrong game?"))
        if (ready && tab.inUse != null) add(Hint(NxButton.MENU, "Delete"))
        add(Hint(NxButton.B, "Back"))
    }
    CompositionLocalProvider(LocalNxHintBarStart provides ART_PANEL_GUTTER, LocalNxHintBarEnd provides ART_PANEL_GUTTER) {
        NxHintBar(hints, Modifier.padding(bottom = ART_PANEL_EDGE / 2), onHint = onHint, scrim = Color.Transparent)
    }
}

/** The tabs as the main menu's ([MenuTabRow]: the current word in the accent), the keys that step them ([panelShoulders]) at its right end. */
@Composable
private fun ArtTabRow(p: ArtPanel, onTab: (Int) -> Unit) {
    val colors = LocalNxColors.current
    val glyph = HINT_GLYPH_SIZE
    val shoulders = panelShoulders(LocalControllerConnected.current, LocalPadBelow.current)
    MenuTabRow(
        p.tabs.map { it.title }, p.tab, onTab = onTab, gutter = ART_PANEL_GUTTER, underline = false,
        hints = { room ->
            if (shoulders != PanelShoulders.NONE && room >= glyph * 2 + SHOULDER_GAP) Shoulders(shoulders, glyph, colors.inkDim)
        },
    )
}

/** L1 and R1 as the hint bar draws them: a controller's glyphs, else the on-screen pad's cap names. */
@Composable
private fun Shoulders(shoulders: PanelShoulders, size: Dp, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(SHOULDER_GAP)) {
        if (shoulders == PanelShoulders.CONTROLLER) {
            NxButtonGlyph(NxButton.L1, size, tint = tint)
            NxButtonGlyph(NxButton.R1, size, tint = tint)
        } else {
            NxBadgeGlyph("L", size, tint = tint)
            NxBadgeGlyph("R", size, tint = tint)
        }
    }
}

/**
 * One tab in a [width] × [height] room, in one scroll: the art in use ([InUseHeader]), then the choices in rows of
 * [artTabColumns]. With none yet, a box filling the room below the art in use: [ArtTabSearching] while the art is
 * fetched or read, then [ArtTabEmpty] when none was found.
 */
@Composable
private fun ArtTabView(p: ArtPanel, tab: ArtTab, grid: LazyGridState, width: Dp, height: Dp, onTap: (Int) -> Unit, onHint: (NxButton) -> Unit) {
    val columns = artTabColumns(tab.slot)
    val ready = p.phase == ArtPanelPhase.READY
    // Nothing for this tab yet while the fetch or a source still runs: looking, not empty.
    val looking = tab.tiles.isEmpty() && (!ready || p.searching)
    val focusItem = 1 + p.focus   // the art in use's item is before the tiles
    val topItem = if (p.focus < columns) 0 else focusItem   // a first-row tile brings the art in use too
    val fadePx = with(LocalDensity.current) { NX_SCROLL_FADE.roundToPx() }
    var shownTab by remember { mutableStateOf(p.tab) }
    // One effect, so a new tab's jump to the top and the keep-in-view after it never race. A first-row tile keeps the
    // art in use in view (its block is sized to leave that row clear of the fade). Past it, a d-pad move scrolls just
    // far enough to show the focused item whole, clear of the fade, with the row past it in view ([nxKeepRoom]; a
    // neighbour not laid out yet taken as the focused row).
    LaunchedEffect(focusItem, p.tab, tab.tiles.size) {
        if (shownTab != p.tab) { shownTab = p.tab; grid.scrollToItem(0) }
        if (!ready || tab.tiles.isEmpty()) return@LaunchedEffect
        if (p.focus < columns) {
            if (grid.firstVisibleItemIndex != 0 || grid.firstVisibleItemScrollOffset != 0) grid.animateScrollToItem(0)
            return@LaunchedEffect
        }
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
    // The choices are at most a share of the room tall, so the art in use stays the large one: on a wide screen the
    // rows stop short of the right edge. The art in use then takes what is left above the first row, which stays
    // clear of the bottom fade with its labels.
    val inner = width - ART_PANEL_GUTTER * 2
    val label = with(LocalDensity.current) { nxModalSmall().toDp() } * TILE_LABEL_LINE + 4.dp
    val fullTile = (inner - ART_TILE_GAP * (columns - 1)) / columns
    val tileWidth = minOf(fullTile, ((height * TILE_ROW_SHARE) - label).coerceAtLeast(0.dp) * tab.aspect)
    val gridWidth = tileWidth * columns + ART_TILE_GAP * (columns - 1)
    val tileRow = tileWidth / tab.aspect + label
    val room = height - GRID_PAD * 2 - IN_USE_BOTTOM - ART_TILE_GAP - tileRow - NX_SCROLL_FADE
    val boxHeight = minOf(height * IN_USE_HEIGHT_SHARE, room).coerceAtLeast(IN_USE_FLOOR)
    val boxWidth = minOf(boxHeight * tab.aspect, gridWidth * IN_USE_MAX_WIDTH_SHARE)
    LazyVerticalGrid(
        GridCells.Fixed(columns), Modifier.fillMaxSize().nxScrollFade(grid), state = grid,
        // A tab without tiles shows its box across the whole row: the narrower width is only for the tiles.
        contentPadding = PaddingValues(
            start = ART_PANEL_GUTTER, end = ART_PANEL_GUTTER + if (tab.tiles.isEmpty()) 0.dp else inner - gridWidth, top = GRID_PAD, bottom = GRID_PAD,
        ),
        horizontalArrangement = Arrangement.spacedBy(ART_TILE_GAP), verticalArrangement = Arrangement.spacedBy(ART_TILE_GAP),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "in-use-${tab.slot}") {
            InUseHeader(p, tab, boxWidth, boxWidth / tab.aspect)
        }
        when {
            // The room under the art in use, so the box reaches the bottom without a scroll.
            tab.tiles.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }, key = "box") {
                val fill = height - GRID_PAD * 2 - boxWidth / tab.aspect - IN_USE_BOTTOM - ART_TILE_GAP - 1.dp
                Box(artItemFade(leaves = true)) { if (looking) ArtTabSearching(p, tab, fill) else ArtTabEmpty(p, tab, fill, onHint) }
            }
            else -> {
                itemsIndexed(tab.tiles, key = { _, t -> t.option.key }) { i, t ->
                    // A tile does not fade out: the saved list can reorder the ones that stay, and one leaving would ghost over them.
                    ArtTileView(t, tab.aspect, lit = i == p.focus, current = p.isCurrent(t), artItemFade(leaves = false)) { onTap(i) }
                }
                if (p.searching) item(key = "looking") { LookingTile(tab.aspect, artItemFade(leaves = true)) }
            }
        }
    }
}

/** The tab's kind in a sentence: "3D box", "screenshot", "square art". */
private fun artKindName(tab: ArtTab): String {
    val name = tab.title.replaceFirstChar { it.lowercase() }
    return if (tab.slot in ART_WORD_KINDS) "$name art" else name
}

/** The kinds named by their shape, which read as art kinds only with "art" after them. */
private val ART_WORD_KINDS = setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT, ArtSlot.HERO)

/** A tab with nothing yet while the art is fetched or the sources asked: a spinner in the accent and what is looked for. */
@Composable
private fun ArtTabSearching(p: ArtPanel, tab: ArtTab, fill: Dp) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val body = nxModalSmall()
    val title = nxModalText()
    NxEmptyBox(minHeight = fill) {
        CircularProgressIndicator(
            Modifier.size((title.value * 1.4f).dp), color = colors.accent, trackColor = colors.inkEdge, strokeWidth = (title.value * 0.13f).dp,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (p.phase == ArtPanelPhase.FETCHING) "Fetching ${artKindName(tab)}…" else "Searching for ${artKindName(tab)}…",
            color = colors.listText, fontFamily = font, fontSize = title, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text("Pictures show here as each source answers.", color = colors.hint, fontFamily = font, fontSize = body, textAlign = TextAlign.Center)
    }
}

/**
 * After the found ones while a source still answers: a dashed empty tile with an accent spinner and "Looking…" where
 * the next one lands. Never focused (the d-pad moves over the found ones only), fading out once the search ends.
 */
@Composable
private fun LookingTile(aspect: Float, modifier: Modifier) {
    val colors = LocalNxColors.current
    val shape = RoundedCornerShape(NX_TILE_CORNER.dp)
    val corner = with(LocalDensity.current) { NX_TILE_CORNER.dp.toPx() }
    val edge = colors.inkEdge
    val title = nxModalText()
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(aspect).clip(shape).background(colors.pictureGround).drawBehind {
                val w = 1.dp.toPx()
                drawRoundRect(
                    edge, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), cornerRadius = CornerRadius(corner),
                    style = Stroke(w * 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                )
            },
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                Modifier.size((title.value * 1.2f).dp), color = colors.accent, trackColor = edge, strokeWidth = (title.value * 0.12f).dp,
            )
        }
        Text(
            "Looking…", Modifier.fillMaxWidth().padding(top = 4.dp), color = colors.inkDim, fontFamily = LocalNxFont.current,
            fontSize = nxModalSmall(), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}

/**
 * A tab nothing was found for, in its box ([NxEmptyBoxMessage]) at least [fill] tall: "No <kind> found", what that means for
 * the game, and its ways out as buttons: Wrong game? (when the game has a source to pick it on) and Search again.
 */
@Composable
private fun ArtTabEmpty(p: ArtPanel, tab: ArtTab, fill: Dp, onHint: (NxButton) -> Unit) {
    val hints = buildList {
        if (p.canPickGame) add(Hint(NxButton.Y, "Wrong game?"))
        add(Hint(NxButton.X, "Search again"))
    }
    val why = if (p.canPickGame) "No source has one for ${p.title}. If it's the wrong game, pick the right one, or search again later."
    else "No source has one for ${p.title}. Search again later."
    NxEmptyBoxMessage("No ${artKindName(tab)} found", why, minHeight = fill, hints = hints, onHint = onHint)
}

/** The file in use as its box draws it: the [ref] and the option's [key] it was read under. */
private data class InUsePicture(val ref: ContentRef, val key: String?)

/**
 * The tab's art in use in a [boxWidth] × [boxHeight] box with "In use" beside it, its source under that when one of
 * the choices is it, and in a box tab the line saying where the kind shows; "None in use" by an empty box once deleted.
 */
@Composable
private fun InUseHeader(p: ArtPanel, tab: ArtTab, boxWidth: Dp, boxHeight: Dp) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val shape = RoundedCornerShape(NX_TILE_CORNER.dp)
    val inUse = tab.inUse
    Row(Modifier.fillMaxWidth().padding(bottom = IN_USE_BOTTOM), verticalAlignment = Alignment.Bottom) {
        Box(
            Modifier.size(boxWidth, boxHeight).clip(shape).background(colors.pictureGround)
                .then(if (inUse == null) Modifier.border(1.dp, colors.inkEdge, shape) else Modifier),
        ) {
            // Deleted, the picture fades out over the empty box.
            NxOverlayExit(inUse?.let { InUsePicture(it, p.currentKeys[tab.slot]) }) { InUseImage(it.ref, it.key) }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(bottom = 2.dp)) {
            Text(
                if (inUse == null) "None in use" else "In use", color = colors.listText, fontFamily = font,
                fontSize = nxModalText(), fontWeight = FontWeight.SemiBold,
            )
            val source = if (inUse == null) null else tab.tiles.firstOrNull { p.isCurrent(it) }?.label
            source?.let { Text(it, color = colors.hint, fontFamily = font, fontSize = nxModalSmall(), maxLines = 2, overflow = TextOverflow.Ellipsis) }
            boxKind(tab.slot)?.let {
                Text(
                    "Shows where Layouts → Art type or List art is $it.", Modifier.padding(top = 6.dp),
                    color = colors.inkDim, fontFamily = font, fontSize = nxModalSmall(),
                )
            }
        }
    }
}

/** A box tab's kind as Layouts → Art type and List art name it; null for the other kinds. */
private fun boxKind(slot: ArtSlot): String? = when (slot) {
    ArtSlot.BOX_3D -> BackdropArt.BOX3D.label
    ArtSlot.BOX_2D -> BackdropArt.BOX2D.label
    else -> null
}

/**
 * The file in use, fitted whole. A pick can rewrite the file under the same ref, so the memory cache is keyed by the
 * option in use ([key]) too: a new pick reads the file again, the picture before it staying drawn until that has
 * loaded ([KeepUntilLoaded]).
 */
@Composable
private fun InUseImage(ref: ContentRef, key: String?) {
    val context = LocalPlatformContext.current
    KeepUntilLoaded("${ref.value}#${key.orEmpty()}") { shown, done ->
        // Built once for each picture: the one kept under a new pick keeps the request it was drawn with.
        val request = remember(shown, context) { ImageRequest.Builder(context).data(ref.value).memoryCacheKey(shown).build() }
        AsyncImage(
            model = request, contentDescription = "In use", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
            onState = { if (it is AsyncImagePainter.State.Success || it is AsyncImagePainter.State.Error) done() },
        )
    }
}

/**
 * One option: its preview in a box of [aspect] (outlined in the accent while [lit]) fitted whole, "In use" while
 * [current], its label under it. Its picture fades in when it arrives while the tile shows, the waiting dot fading out
 * under it; [modifier]: the tile's own coming into the grid.
 */
@Composable
private fun ArtTileView(t: ArtTile, aspect: Float, lit: Boolean, current: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val shape = RoundedCornerShape(NX_TILE_CORNER.dp)
    val image = t.image
    // Remembered from the tile's first drawing: a picture already there then is never faded.
    val waited = remember { image == null }
    val shown = remember { Animatable(artPictureFadeStart(image != null)) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(loaded) { if (loaded) shown.animateTo(1f, tween(ART_PICTURE_FADE_MS, easing = LinearEasing)) }
    Column(modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(aspect).clip(shape).background(colors.pictureGround)
                .border(if (lit) 3.dp else 1.dp, if (lit) colors.accent else colors.inkEdge, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (image == null && t.failed) Text("Couldn't load", Modifier.alpha(0.6f), color = colors.hint, fontFamily = font, fontSize = nxModalSmall(), textAlign = TextAlign.Center)   // role: a preview that would not load, dimmed
            else {
                // The dot a waiting tile shows stays under its picture and fades as that arrives.
                if (waited) Box(Modifier.size(22.dp).graphicsLayer { alpha = 1f - shown.value }.clip(CircleShape).background(colors.inkEdge))
                if (image != null) AsyncImage(
                    model = image.value, contentDescription = t.label, contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(if (lit) 3.dp else 1.dp).graphicsLayer { alpha = shown.value },
                    onSuccess = { loaded = true },
                )
            }
            if (current) InUseBadge(Modifier.align(Alignment.TopStart).padding(4.dp))
        }
        Text(
            t.label, Modifier.fillMaxWidth().padding(top = 4.dp), color = if (lit) colors.listText else colors.hint, fontFamily = font,
            fontSize = nxModalSmall(), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}

/** The choice in use: "In use" on an accent tag. */
@Composable
private fun InUseBadge(modifier: Modifier) {
    val colors = LocalNxColors.current
    Text(
        "In use", modifier.background(colors.accent, RoundedCornerShape(3.dp)).padding(horizontal = 3.dp, vertical = 1.dp),
        color = colors.onAccent, fontFamily = LocalNxFont.current, fontWeight = FontWeight.Bold, fontSize = 8.sp, maxLines = 1, softWrap = false,
    )
}

@Composable
private fun ArtPanelMessage(text: String) {
    val colors = LocalNxColors.current
    Text(text, Modifier.padding(horizontal = 24.dp), color = colors.hint, fontFamily = LocalNxFont.current, fontSize = nxModalSmall(), textAlign = TextAlign.Center)
}

/**
 * "Which game is this?" over the panel: the game, its sources (L1 / R1, or a tap on one), ScreenScraper's console, then
 * the source's games (name, year, MATCHED on the one the game is matched to now) and "Search another name…" last. A tap
 * on a row picks it ([onTap] with its index, the search row's being the choices' count); B or the scrim goes back. Its
 * hints under the card: A This one, Y Search, B Back, and Scroll while the list runs past its room. While a typed name
 * waits for its console ([GamePick.consoles]), "Which console?" in its place: the game, then the consoles (A Search).
 */
@Composable
private fun GamePickSheet(p: ArtPanel, g: GamePick, onTap: (Int) -> Unit, onHint: (NxButton) -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val consoles = g.consoles
    val rows = if (consoles != null) ScraperSystems.searchConsoles.map { NxRow(it.name) }
    else g.choices.map { c -> NxRow(c.name, secondary = c.year, tag = "MATCHED".takeIf { c.id == g.current }, tagAfter = true) } + NxRow("Search another name…")
    val focus = consoles ?: g.focus
    val rowHeight = PICK_ROW
    val content = rowHeight * rows.size
    // The list gets what the screen leaves once the card's frame, caption, header lines and hints are counted, so the
    // card never scrolls as a whole: only the list does, and it keeps the selection clear of its fade.
    var header by remember { mutableIntStateOf(0) }
    var below by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val overhead = nxMenuModalOverhead(nxModalCaptionLine())
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = if (constraints.hasBoundedHeight) with(density) { maxHeight - overhead - (header + below).toDp() } else PICK_LIST_MAX
        val cap = minOf(PICK_LIST_MAX, room).coerceAtLeast(rowHeight * 2)
        val hints = buildList {
            if (content > cap) add(Hint(NxButton.DOWN, "Scroll"))
            if (consoles != null) add(Hint(NxButton.A, "Search"))
            else {
                if (!g.loading) add(Hint(NxButton.A, "This one"))
                add(Hint(NxButton.Y, "Search"))
            }
            add(Hint(NxButton.B, "Back"))
        }
        NxModal(
            caption = if (consoles != null) "Which console?" else "Which game is this?", kind = ModalKind.MENU, onButton = onHint,
            below = {
                CompositionLocalProvider(LocalNxHintBarStart provides 8.dp, LocalNxHintBarEnd provides 8.dp) {
                    Box(Modifier.onSizeChanged { below = it.height }) { NxHintBar(hints, onHint = onHint, scrim = Color.Transparent) }
                }
            },
        ) {
            Column(Modifier.onSizeChanged { header = it.height }) {
                Text(gameLine(p), color = colors.hint, fontFamily = font, fontSize = nxModalSmall(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(if (consoles != null) 6.dp else 8.dp))
                if (consoles == null) {
                    SourceRow(g, onHint)
                    val on = ScraperSystems.searchConsoles.firstOrNull { it.id == g.system }?.takeIf { g.source == SourceId.SS }
                    on?.let { Text("On ${it.name}", Modifier.padding(top = 6.dp), color = colors.hint, fontFamily = font, fontSize = nxModalSmall(), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    val status = when {
                        g.loading -> "Looking…"
                        g.offline -> "No connection"
                        g.choices.isEmpty() -> "None found"
                        else -> null
                    }
                    status?.let { Text(it, Modifier.padding(vertical = 6.dp), color = colors.hint, fontFamily = font, fontSize = nxModalSmall()) }
                    Spacer(Modifier.height(6.dp))
                }
            }
            // A fresh list for each step, so the consoles open scrolled to their focus and the games to theirs.
            key(consoles != null) {
                NxList(
                    rows, focus.coerceIn(0, rows.size - 1), onSelect = onTap, onOpen = onTap, listState = rememberLazyListState(),
                    modifier = Modifier.fillMaxWidth().height(minOf(content, cap)),
                    rowHeightOverride = rowHeight, pillPaddingOverride = 12.dp, textSizeOverride = nxModalText(),
                    scrollFade = content > cap,
                )
            }
        }
    }
}

/** The game list's sources, the shown one lit, L1 / R1 after them; a tap on another steps there as L1 / R1 would. */
@Composable
private fun SourceRow(g: GamePick, onHint: (NxButton) -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val at = g.sources.indexOf(g.source)
    val shoulders = panelShoulders(LocalControllerConnected.current, LocalPadBelow.current)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(SOURCE_GAP)) {
            g.sources.forEachIndexed { i, s ->
                Text(
                    artSourceName(s).uppercase(), color = if (i == at) colors.listText else colors.inkDim, fontFamily = font,
                    fontSize = nxModalSmall(), fontWeight = FontWeight.Bold, maxLines = 1,
                    modifier = Modifier.clickable(remember { MutableInteractionSource() }, indication = null) {
                        // Each step moves the list one source over at once, so the presses land where the tap was.
                        if (at >= 0 && i != at) repeat(abs(i - at)) { onHint(if (i > at) NxButton.R1 else NxButton.L1) }
                    },
                )
            }
        }
        if (g.sources.size > 1 && shoulders != PanelShoulders.NONE) Shoulders(shoulders, HINT_GLYPH_SIZE, colors.inkDim)
    }
}
