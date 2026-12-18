package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.INFO_SEPARATOR
import kotlin.math.max
import com.nxredux.mobile.ui.TOOLS_TAB_TILE
import com.nxredux.mobile.ui.TOOL_APPS_GAP
import com.nxredux.mobile.ui.gamesLabel
import com.nxredux.mobile.ui.placeLabel
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.library.path
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.TileFit
import com.nxredux.mobile.ui.gridLandscapeArt
import com.nxredux.mobile.ui.Listed
import kotlin.math.floor
import kotlinx.coroutines.launch

/** A game's width in units by its [art] type: a square game 2 × 2, a landscape one two squares and their gap, 4 × 2. */
internal fun gamesGridTileUnits(art: GridArt): Int = if (art == GridArt.LANDSCAPE) 4 else 2

/** The games across a row of [cols] units at [art]'s width ([gamesGridTileUnits]); one at least. */
internal fun gamesGridColumns(cols: Int, art: GridArt = GridArt.SQUARE): Int = (cols / gamesGridTileUnits(art)).coerceAtLeast(1)

/** The fewest landscape games across a game list's Grid. */
internal const val GRID_MIN_LANDSCAPE_COLUMNS = 2

/**
 * The unit grid a game list's Grid of [art] lays its games on: Home's [u], but for Landscape art the fewest whole
 * landscape tiles that fill Home's width ([GRID_MIN_LANDSCAPE_COLUMNS] at least), on smaller units over the same width
 * where Home's do not divide into them, so the row ends at the grid's edge with the same gap and each tile keeps its
 * shape (two squares and their gap wide, one square tall).
 */
internal fun gamesGridUnits(u: HomeUnits, art: GridArt): HomeUnits {
    if (art != GridArt.LANDSCAPE) return u
    val units = gamesGridTileUnits(art)
    val across = ((u.cols + units - 1) / units).coerceAtLeast(GRID_MIN_LANDSCAPE_COLUMNS)
    val cols = across * units
    if (cols == u.cols) return u
    return u.copy(cols = cols, unit = (u.span(u.cols) - (cols - 1) * u.gap) / cols)
}

/** Game [index]'s cell in a grid of [cols] units with [art]'s tiles. */
internal fun gamesGridCell(index: Int, cols: Int, art: GridArt = GridArt.SQUARE): HomeCell {
    val across = gamesGridColumns(cols, art)
    val units = gamesGridTileUnits(art)
    return HomeCell(index, (index % across) * units, index / across, units)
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
 * centred on the icons' line and short of their [iconsRoom]; under it the games 2 × 2 units on Home's unit grid (4 × 2
 * for Landscape [art]: [gridLandscapeArt]'s picture), picture only, the ring on the selection and Row focus greying the other rows' art. No tools strip: the grid runs to the tab
 * row, or a console's list's hint bar. The first row rests at the top; a later one is centred in the view ([homeGridScroll], eased). Reports its games
 * across through [onColumns] (the d-pad steps by them), again for each [layoutKey]. A tap selects, a second opens; a
 * long press calls [onLongPress]; a vertical drag scrolls.
 */
@Composable
internal fun GamesGridScreen(
    entries: List<Listed>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onColumns: (Int) -> Unit, line: () -> List<InfoLine>, place: () -> String?,
    modifier: Modifier = Modifier, layoutKey: Any? = null, art: GridArt = GridArt.SQUARE,
    console: Boolean = false,   // the Games tab's: the console in the name line's second line
    nameShown: Boolean = true,   // the selected game's name drawn (Page title → Name; hidden, left out)
    consoleShown: Boolean = true,   // the Games tab's console before the facts drawn (Page title → Console; hidden, left out)
    header: Boolean = true,   // the name line at all: with everything in it hidden it goes and the grid takes its room
    tablet: TabletGameFacts? = null,   // a tablet: Home's details area over the grid ([TabletGameDetails]), no name line
    onFrame: (HomeFrame) -> Unit = {},  // the body's frame as laid out: whether this page is a tablet's
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // The name line two lines: the name whole on the first, the stats under it ([GamesTopBlock]).
        val frame = homeFrameHere(squareIsPortrait = true)?.let { it.copy(twoLineName = true, nameLine = it.nameLine && header) } ?: return@BoxWithConstraints
        LaunchedEffect(frame, onFrame) { onFrame(frame) }
        val home = remember(frame) { homeUnits(frame) }
        val u = remember(home, art) { gamesGridUnits(home, art) }
        LaunchedEffect(u.cols, layoutKey, onColumns, art) { onColumns(gamesGridColumns(u.cols, art)) }
        // Home's handheld placing on every screen: the top block above, no strip or dock below.
        // The content area: to the bottom row's top, the hints over it.
        val tv = tablet != null && u.face == HomeFace.TV
        val g = remember(u, tv) {
            if (tv) homeTvListGeometry(u)
            else homeHandheldGeometry(u, homeViewBottom(u, hasTools = false))
        }
        val across = gamesGridColumns(u.cols, art)
        val portrait = frame.portrait
        val mode = LocalUnselectedArt.current
        UnitTileGrid(
            entries.size, across, gamesGridTileUnits(art), u, g, selection, onSelect, onOpen, onLongPress, layoutKey,
            itemKey = { entries[it].game.path },
        ) { i, lit, focused, at ->
            val entry = entries[i]
            val tint = homeArtTint(mode, lit, focused, gameArt = true)
            if (art == GridArt.LANDSCAPE) LandscapeGameTile(entry, lit, tint, at)
            else HomeGameTile(remember(entry, portrait) { gameTilePictures(entry, null, portrait) }, lit, tint, instant = false, radius = TILE_RADIUS, modifier = at)
        }
        if (tv) entries.getOrNull(selection())?.let { TabletGameDetails(it, tablet, u) }
        else GamesTopBlock(entries, selection, line, place, u, console, nameShown, consoleShown)
    }
}

/** What a tablet's details area shows for a game list's game ([TabletGameDetails]): its play stats and stored facts. */
class TabletGameFacts(
    val info: (Listed) -> GameInfo?, val stored: (Listed) -> StoredGameInfo?, val signedIn: Boolean, val now: () -> Long,
)

/**
 * A game list's tablet details area for [entry], as Home's ([TvDetailsBlock]): its console over the name, then the genre
 * · year · publisher line, the synopsis and the three big stats. [centred]: over a Carousel's centred card.
 */
@Composable
internal fun TabletGameDetails(entry: Listed, facts: TabletGameFacts, u: HomeUnits, centred: Boolean = false) {
    val stored = facts.stored(entry)
    val colors = LocalNxColors.current
    TvDetailsBlock(
        u, name = entry.shown, line = homeTvLine(null, stored),
        synopsis = firstParagraph(synopsisOf(stored))?.let(::breakAfterHyphens),
        stats = homeTvStats(facts.info(entry), facts.signedIn, facts.now()), centred = centred,
        head = {
            Text(entry.system.displayName, color = colors.hint, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
        },
    )
}

/**
 * A main menu tab's Grid (Consoles, Collections, Tools) on Home's frame: its tiles as a game list's Landscape Grid lays
 * its games (the same units, [gamesGridUnits]); Consoles' logos and Collections' names take the landscape tiles; [square]
 * tiles (Tools' icons) one fixed size on every screen, the fewest columns that fill the rows in view, the block centred
 * ([toolsGridUnits]) and, when it fits, from top to bottom too ([toolsCentred]). The mark is lit on the selection ([MenuMarkCell]). Over the
 * grid, in Home's name line, the selected one's name and its count, or a tool's place ([gridTitle]); hidden with [title]
 * off, its room kept. The grid runs to the content area's end over the bottom row. Reports its tiles across through [onColumns].
 */
@Composable
internal fun TabGridScreen(
    tiles: List<GridTile>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onColumns: (Int) -> Unit, square: Boolean, modifier: Modifier = Modifier, layoutKey: Any? = null, title: Boolean = true,
    titleShown: TitleShown = TitleShown.ALL,   // the tab's Page title: its name and count
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // The name line goes with its Name and Count both hidden, the grid taking its room.
        val frame = homeFrameHere(squareIsPortrait = true)?.let { it.copy(nameLine = it.nameLine && tabGridNameLineShown(titleShown)) }
            ?: return@BoxWithConstraints
        // Tools: one fixed tile size, the block centred ([toolsGridUnits]); the rest Home's landscape units.
        val u = remember(frame, square, tiles.size) { homeUnits(frame).let { if (square) toolsGridUnits(it, tiles.size) else gamesGridUnits(it, GridArt.LANDSCAPE) } }
        val units = gamesGridTileUnits(if (square) GridArt.SQUARE else GridArt.LANDSCAPE)
        val across = (u.cols / units).coerceAtLeast(1)
        LaunchedEffect(across, layoutKey, onColumns) { onColumns(across) }
        val g = remember(u, square, tiles.size, across) {
            homeHandheldGeometry(u, homeViewBottom(u, hasTools = false)).let { if (square) toolsCentred(it, u, tiles.size, across) else it }
        }
        UnitTileGrid(tiles.size, across, units, u, g, selection, onSelect, onOpen, onLongPress, layoutKey, itemKey = { it }) { i, lit, focused, at ->
            MenuMarkCell(tiles[i], lit, u.span(units), u.span(2), at, focused)
        }
        if (title && u.nameLine) TabGridNameLine(tiles, selection, u, titleShown)
    }
}

/**
 * The Tools grid's units on [home]: square [TOOLS_TAB_TILE] tiles on every screen, not stretched to the width (a
 * narrow screen's few columns would grow them), [TOOL_APPS_GAP] apart, as many columns as fit ([gridFixedTools]);
 * [count] tools in the fewest columns that fill the rows in Home's content area ([toolsColumns]) clear of the bottom
 * fade, the block centred between the page insets; a tile two units wide.
 */
internal fun toolsGridUnits(home: HomeUnits, count: Int): HomeUnits {
    val room = home.w - home.insetStart - home.insetEnd
    val g = gridFixedTools(home.w, home.h, home.insetStart, home.insetEnd, TOOLS_TAB_TILE)
    val tile = TOOLS_TAB_TILE
    val geometry = homeHandheldGeometry(home, homeViewBottom(home, hasTools = false))
    val rowsFit = toolsRowsFit(geometry.viewBottom - geometry.top, tile)
    val columns = toolsColumns(count, g.columns, rowsFit)
    val blockW = columns * tile + (columns - 1) * TOOL_APPS_GAP
    val start = home.insetStart + (room - blockW) / 2
    return home.copy(cols = columns * 2, unit = (tile - TOOL_APPS_GAP) / 2, gap = TOOL_APPS_GAP, insetStart = start, insetEnd = home.w - start - blockW)
}

/** Rows of [tile] tools a [room] dp tall holds clear of its bottom fade ([TOOLS_FADE_ROOM]): a row under it reads as cut off. */
internal fun toolsRowsFit(room: Float, tile: Float): Int =
    max(1, floor((room - TOOLS_FADE_ROOM + TOOL_APPS_GAP) / (tile + TOOL_APPS_GAP)).toInt())

/** The bottom fade and the selection ring's reach under it ([homeGridScrollEnd]): a grid ending above it doesn't scroll. */
private val TOOLS_FADE_ROOM = HOME_FADE + HOME_RING_OUT

/**
 * The Tools grid at [g] moved down so a block of [count] tools, [across] a row, that fits its room sits centred from top
 * to bottom between the grid's top and the content area's end; a longer one keeps its top and scrolls.
 */
internal fun toolsCentred(g: HomeGridGeometry, u: HomeUnits, count: Int, across: Int): HomeGridGeometry {
    val rows = (count + across - 1) / across.coerceAtLeast(1)
    if (rows <= 0) return g
    val blockH = rows * u.span(2) + (rows - 1) * u.gap
    val room = g.viewBottom - g.top
    if (blockH >= room) return g
    // Centred, but never so low that the last row reaches the bottom fade.
    val top = minOf(g.top + (room - blockH) / 2, g.viewBottom - TOOLS_FADE_ROOM - blockH)
    return g.copy(top = maxOf(g.top, top))
}

/** Whether a Consoles, Collections or Tools Grid keeps its name line: its Name or its Count shows. */
internal fun tabGridNameLineShown(shown: TitleShown): Boolean = shown.name || shown.count

/** [TabGridScreen]'s name line: the selected tile's name, then its games or a tool's place, as Home Grid's line. */
@Composable
private fun TabGridNameLine(tiles: List<GridTile>, selection: () -> Int, u: HomeUnits, shown: TitleShown) {
    val at = selection()
    val t = gridTitle(tiles.getOrNull(at), placeLabel(at, tiles.size)) ?: return
    val after = t.label ?: t.count?.let { gamesLabel(it) }
    // On the page inset, in line with the tab words (the Tools block may sit further in).
    val inset = nxPageInset()
    Box(
        Modifier.homeNameLine(u, inset.start, inset.end),
        contentAlignment = Alignment.CenterStart,
    ) {
        HomeDetailsLine(t.name, HomeFacts(null, null, null, listOfNotNull(after)), shown = shown)
    }
}

/**
 * [count] tiles [units] units wide and two tall, [across] a row, on Home's unit grid [u] placed at [g], as Home's Calm
 * grid scrolls: the first row rests at the top, a later one is centred in the view ([homeGridScroll], eased), a vertical
 * drag scrolls, and the edges fade while more is that way. Only the rows in view (and one either side) are composed.
 * [tile] draws tile i at its place ([at], taps included), [lit] while selected, [focused] while its row holds the
 * selection; [itemKey] keeps a tile's state with its item. [selection] is read through its latest value, so a caller
 * whose reader is not itself observed still moves the grid.
 */
@Composable
internal fun UnitGridViewport(
    gridRows: Int, u: HomeUnits, g: HomeGridGeometry, focusRow: Int?, layoutKey: Any?,
    clipTop: Float = homeGridClipTop(u),
    clipHeight: Float = g.viewBottom,
    topFadeTop: Float = homeTopFadeTop(u),
    bottomFade: @Composable (more: Boolean) -> Unit = { HomeBottomFade(g.viewBottom, fade = it) },
    content: @Composable (scrollDp: () -> Float) -> Unit,
) {
    val scroll = remember(layoutKey) { Animatable(0f) }
    val maxScroll = homeGridScrollEnd(gridRows, u, g)
    LaunchedEffect(focusRow, u, gridRows, scroll) {
        val row = focusRow ?: return@LaunchedEffect
        val to = homeGridScroll(row, gridRows, u, g)
        if (to != scroll.value) scroll.animateTo(to, tween(NX_FOLLOW_MS, easing = NxMenuEasing))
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

    Box(Modifier.fillMaxWidth().height(clipHeight.dp).liftedBy((-clipTop).dp).clipToBounds().then(drag)) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = (-scroll.value - clipTop).dp.toPx() }) {
            content { scroll.value }
        }
    }
    val scrolled by remember(scroll) { derivedStateOf { scroll.value > 0.5f } }
    val more by remember(scroll, maxScroll) { derivedStateOf { scroll.value < maxScroll - 0.5f } }
    if (scrolled) HomeTopFade(g.viewTop, top = topFadeTop)
    bottomFade(more)
}

@Composable
internal fun UnitTileGrid(
    count: Int, across: Int, units: Int, u: HomeUnits, g: HomeGridGeometry, selection: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, layoutKey: Any?,
    itemKey: (Int) -> Any, tile: @Composable (i: Int, lit: Boolean, focused: Boolean, at: Modifier) -> Unit,
) {
    val latest = rememberUpdatedState(selection)
    val selected = remember { { latest.value() } }
    val gridRows = (count + across - 1) / across
    val tileH = u.span(2)
    val pitch = tileH + u.gap
    val focusRow by remember(across) { derivedStateOf { selected().takeIf { it >= 0 }?.let { it / across } } }

    UnitGridViewport(gridRows, u, g, focusRow, layoutKey) { scrollDp ->
        val shown by remember(gridRows, g, tileH, pitch) { derivedStateOf { gamesGridRowsShown(scrollDp(), gridRows, g, tileH, pitch) } }
        for (r in shown) for (k in 0 until across) {
            val i = r * across + k
            if (i >= count) break
            key(itemKey(i)) {
                val at = Modifier.offset(u.x(k * units).dp, (g.top + r * pitch).dp).size(u.span(units).dp, tileH.dp)
                    .homeTaps(i, selected, onSelect, onOpen, onLongPress)
                val lit by remember(i) { derivedStateOf { selected() == i } }
                tile(i, lit, focusRow == r, at)
            }
        }
    }
}

/**
 * A landscape game tile: [gridLandscapeArt]'s picture, drawn by its fit as the Carousel's Landscape card draws it, the
 * next one in the chain when one does not load; the ring or hairline as a square tile's.
 */
@Composable
internal fun LandscapeGameTile(entry: Listed, selected: Boolean, tint: ArtTint, modifier: Modifier) {
    var failed by remember(entry) { mutableStateOf(emptySet<String>()) }
    val art = gridLandscapeArt(entry, failed)
    Box(modifier.homeFrame(selected, TILE_RADIUS)) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(TILE_RADIUS)).background(LocalNxColors.current.modalPanel)) {
            InView {
                val hero = art.fit == TileFit.HERO
                val fade = rememberArtFade(tint, instant = false)
                AsyncImage(
                    art.url, null, contentScale = if (hero) ContentScale.FillHeight else ContentScale.Crop,
                    alignment = if (hero) Alignment.CenterEnd else Alignment.Center,
                    modifier = Modifier.fillMaxSize().then(fade.layer), colorFilter = fade.filter,
                    onState = { if (it is AsyncImagePainter.State.Error) failed = failed + art.url },
                )
            }
        }
    }
}

private val TILE_RADIUS = 8.dp

/**
 * A game list Grid's name line, two lines under the top row ([HomeUnits.twoLineName]): the selected game's name in the
 * accent and its [place] in the list, then the console ([console]: the Games tab's; a console's list names it in its
 * title) and its stats line ([line]: achievements, details, play time), so the name keeps the first line whole.
 */
@Composable
private fun GamesTopBlock(
    entries: List<Listed>, selection: () -> Int, line: () -> List<InfoLine>, place: () -> String?, u: HomeUnits, console: Boolean, nameShown: Boolean, consoleShown: Boolean,
) {
    if (!u.nameLine) return
    val entry = entries.getOrNull(selection()) ?: return
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Box(
        Modifier.homeNameLine(u, u.insetStart.dp, u.insetEnd.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        // A row goes only with all of it hidden; a hidden part of a row that stays leaves no gap.
        Column {
            val placed = place()
            if (nameShown || placed != null) Row(verticalAlignment = Alignment.CenterVertically) {
                if (nameShown) HomeNameText(entry.shown, colors.accent, Modifier.weight(1f, fill = false))
                // At the name's size, so the line sits level, after the separator dot.
                placed?.let {
                    HomeNameText((if (nameShown) INFO_SEPARATOR else "") + it, colors.hint, softWrap = false, overflow = TextOverflow.Clip)
                }
            }
            val facts = line()
            val consoleDrawn = console && consoleShown
            if (consoleDrawn || facts.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                // The console, then the stats after the separator dot, as the stats' own segments are parted.
                if (consoleDrawn) Text(
                    entry.system.displayName + if (facts.isNotEmpty()) INFO_SEPARATOR else "", color = colors.hint, fontFamily = font,
                    fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, softWrap = false,
                )
                HomeFactsLine(facts, 12.sp, Modifier.weight(1f).height(16.sp.value.dp))
            }
        }
    }
}
