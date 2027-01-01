package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.library.path
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.Listed
import com.nxredux.mobile.ui.TOOLS_TAB_TILE
import com.nxredux.mobile.ui.TOOL_APPS_GAP
import com.nxredux.mobile.ui.TileFit
import com.nxredux.mobile.ui.components.HOME_RING_OUT
import com.nxredux.mobile.ui.components.InView
import com.nxredux.mobile.ui.components.NxArtMarks
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.nxTileFrame
import com.nxredux.mobile.ui.components.nxTileGround
import com.nxredux.mobile.ui.games.HomeDetailsLine
import com.nxredux.mobile.ui.games.HomeFacts
import com.nxredux.mobile.ui.games.HomeGameTile
import com.nxredux.mobile.ui.games.HomeNameLineWord
import com.nxredux.mobile.ui.games.HomeNameText
import com.nxredux.mobile.ui.games.MenuMarkCell
import com.nxredux.mobile.ui.games.gameTilePictures
import com.nxredux.mobile.ui.games.gridTitle
import com.nxredux.mobile.ui.games.homeNameLine
import com.nxredux.mobile.ui.games.homeTvLine
import com.nxredux.mobile.ui.games.homeTvStats
import com.nxredux.mobile.ui.gamesLabel
import com.nxredux.mobile.ui.gridLandscapeArt
import com.nxredux.mobile.ui.placeLabel
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxSelectionBlockFacts
import com.nxredux.mobile.ui.topscreen.breakAfterHyphens
import com.nxredux.mobile.ui.topscreen.firstParagraph
import com.nxredux.mobile.ui.topscreen.synopsisOf
import kotlin.math.max
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor

internal fun gamesGridTileUnits(art: GridArt): Int = if (art == GridArt.LANDSCAPE) 4 else 2

internal fun gamesGridColumns(cols: Int, art: GridArt = GridArt.SQUARE): Int = (cols / gamesGridTileUnits(art)).coerceAtLeast(1)

internal const val GRID_MIN_LANDSCAPE_COLUMNS = 2

/**
 * Unit grid for a game-list Grid: reuses Home's [u] for Square art, or rescales units across the same width for
 * Landscape art so whole 4-unit tiles end flush on the grid edge with the same gap.
 */
internal fun gamesGridUnits(u: HomeUnits, art: GridArt): HomeUnits {
    if (art != GridArt.LANDSCAPE) return u
    val units = gamesGridTileUnits(art)
    val across = ((u.cols + units - 1) / units).coerceAtLeast(GRID_MIN_LANDSCAPE_COLUMNS)
    val cols = across * units
    if (cols == u.cols) return u
    return u.copy(cols = cols, unit = (u.span(u.cols) - (cols - 1) * u.gap) / cols)
}

@Composable
internal fun GamesGridScreen(
    entries: List<Listed>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onColumns: (Int) -> Unit, line: () -> List<InfoLine>, place: () -> String?,
    modifier: Modifier = Modifier, layoutKey: Any? = null, art: GridArt = GridArt.SQUARE,
    console: Boolean = false,
    nameShown: Boolean = true,
    consoleShown: Boolean = true,
    header: Boolean = true,
    tablet: TabletGameFacts? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true)?.let { it.copy(twoLineName = true, nameLine = it.nameLine && header) } ?: return@BoxWithConstraints
        val home = remember(frame) { homeUnits(frame) }
        val u = remember(home, art) { gamesGridUnits(home, art) }
        LaunchedEffect(u.cols, layoutKey, onColumns, art) { onColumns(gamesGridColumns(u.cols, art)) }
        val tv = tablet != null && u.face == HomeFace.TV
        val across = gamesGridColumns(u.cols, art)
        val portrait = frame.portrait
        val mode = LocalUnselectedArt.current
        val plan = remember(u, tv, entries.size, across) { ListGridPlan(u, gridRows(entries.size, across), details = tv) }
        UnitTileGrid(
            plan, entries.size, across, gamesGridTileUnits(art), selection, onSelect, onOpen, onLongPress, layoutKey,
            itemKey = { entries[it].game.path },
        ) { i, lit, focused, at ->
            val entry = entries[i]
            val tint = homeArtTint(mode, lit, focused)
            if (art == GridArt.LANDSCAPE) LandscapeGameTile(entry, lit, tint, at, entry.game.marks)
            else HomeGameTile(remember(entry, portrait) { gameTilePictures(entry, portrait) }, lit, tint, instant = false, modifier = at, marks = entry.game.marks)
        }
        if (tv) entries.getOrNull(selection())?.let { TabletGameDetails(it, tablet, u) }
        else GamesTopBlock(entries, selection, line, place, u, console, nameShown, consoleShown)
    }
}

class TabletGameFacts(
    val info: (Listed) -> GameInfo?, val stored: (Listed) -> StoredGameInfo?, val signedIn: Boolean, val now: () -> Long,
)

@Composable
internal fun TabletGameDetails(entry: Listed, facts: TabletGameFacts, u: HomeUnits, centred: Boolean = false) {
    val stored = facts.stored(entry)
    val colors = LocalNxColors.current
    TvDetailsBlock(
        u, name = entry.shown, line = homeTvLine(null, stored),
        synopsis = firstParagraph(synopsisOf(stored))?.let(::breakAfterHyphens),
        stats = homeTvStats(facts.info(entry), facts.signedIn, facts.now()), centred = centred,
        badge = entry.game.badge,
        head = {
            Text(entry.system.displayName, color = colors.hint, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.selectionFacts(), maxLines = 1)
        },
    )
}

@Composable
internal fun TabGridScreen(
    tiles: List<GridTile>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onColumns: (Int) -> Unit, square: Boolean, modifier: Modifier = Modifier, layoutKey: Any? = null,
    titleShown: TitleShown = TitleShown.ALL,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // On two screens the top one names the selection; the Apps tab's has no app on it, so its grid keeps the name line.
        val frame = homeFrameHere(squareIsPortrait = true)?.let { it.copy(nameLine = (it.nameLine || square) && tabGridNameLineShown(titleShown)) }
            ?: return@BoxWithConstraints
        val u = remember(frame, square, tiles.size) { homeUnits(frame).let { if (square) toolsGridUnits(it, tiles.size) else gamesGridUnits(it, GridArt.LANDSCAPE) } }
        val units = gamesGridTileUnits(if (square) GridArt.SQUARE else GridArt.LANDSCAPE)
        val across = (u.cols / units).coerceAtLeast(1)
        LaunchedEffect(across, layoutKey, onColumns) { onColumns(across) }
        val plan = remember(u, square, tiles.size, across) { ListGridPlan(u, gridRows(tiles.size, across), centred = square) }
        UnitTileGrid(plan, tiles.size, across, units, selection, onSelect, onOpen, onLongPress, layoutKey, itemKey = { it }) { i, lit, focused, at ->
            MenuMarkCell(tiles[i], lit, u.span(units), u.span(2), at, focused)
        }
        if (u.nameLine) TabGridNameLine(tiles, selection, u, titleShown)
    }
}

/** Fixed-size square tiles for Tools, centred horizontally without stretching on narrow screens. */
internal fun toolsGridUnits(home: HomeUnits, count: Int): HomeUnits {
    val room = home.w - home.insetStart - home.insetEnd
    val g = gridFixedTools(home.w, home.h, home.insetStart, home.insetEnd, TOOLS_TAB_TILE)
    val tile = TOOLS_TAB_TILE
    val rowsFit = toolsRowsFit(homeViewBottom(home) - homeGridTop(home), tile)
    val columns = toolsColumns(count, g.columns, rowsFit)
    val blockW = columns * tile + (columns - 1) * TOOL_APPS_GAP
    val start = home.insetStart + (room - blockW) / 2
    return home.copy(cols = columns * 2, unit = (tile - TOOL_APPS_GAP) / 2, gap = TOOL_APPS_GAP, insetStart = start, insetEnd = home.w - start - blockW)
}

internal fun toolsRowsFit(room: Float, tile: Float): Int =
    max(1, floor((room - TOOLS_FADE_ROOM + TOOL_APPS_GAP) / (tile + TOOL_APPS_GAP)).toInt())

/** Bottom fade plus selection ring overhang: rows ending above this avoid clipping or spurious scrolling. */
private val TOOLS_FADE_ROOM = HOME_FADE + HOME_RING_OUT

internal fun tabGridNameLineShown(shown: TitleShown): Boolean = shown.name || shown.count

@Composable
private fun TabGridNameLine(tiles: List<GridTile>, selection: () -> Int, u: HomeUnits, shown: TitleShown) {
    val at = selection()
    val t = gridTitle(tiles.getOrNull(at), placeLabel(at, tiles.size)) ?: return
    val after = t.label ?: t.count?.let { gamesLabel(it) }
    // Align to the page inset rather than u.insetStart, which Tools centres inward.
    val inset = nxPageInset()
    Box(
        Modifier.homeNameLine(u, inset.start, inset.end),
        contentAlignment = Alignment.CenterStart,
    ) {
        HomeDetailsLine(t.name, HomeFacts(null, extra = listOfNotNull(after)), shown = shown)
    }
}

private fun gridRows(count: Int, across: Int): Int = (count + across - 1) / across.coerceAtLeast(1)

/** A list's grid: [count] tiles, [units] wide, [across] to a row, those near the page alone composed. */
@Composable
internal fun UnitTileGrid(
    plan: ListGridPlan, count: Int, across: Int, units: Int, selection: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, layoutKey: Any?,
    itemKey: (Int) -> Any, tile: @Composable (i: Int, lit: Boolean, focused: Boolean, at: Modifier) -> Unit,
) {
    val u = plan.u
    val latest = rememberUpdatedState(selection)
    val selected = remember { { latest.value() } }
    val cell = remember(across, units) { { i: Int -> HomeCell(i, i % across * units, i / across, units) } }
    val focus by remember(cell) { derivedStateOf { selected().takeIf { it >= 0 }?.let(cell) } }
    val focusRow by remember(cell) { derivedStateOf { focus?.row } }

    GridPlanViewport(plan, { focus }, selected, layoutKey) { dimmed, scrolled ->
        val shown by remember(plan, layoutKey) { derivedStateOf { plan.rowsShown(scrolled()) } }
        for (i in shown.first * across until minOf(count, (shown.last + 1) * across)) key(itemKey(i)) {
            val c = cell(i)
            val at = Modifier.offset(u.x(c.col).dp, plan.y(c).dp).size(u.span(units).dp, plan.tileH.dp).then(dimmed(c))
                .homeTaps(i, selected, onSelect, onOpen, onLongPress)
            val lit by remember(i) { derivedStateOf { selected() == i } }
            tile(i, lit, focusRow == c.row, at)
        }
    }
}

@Composable
internal fun LandscapeGameTile(entry: Listed, selected: Boolean, tint: ArtTint, modifier: Modifier, marks: GameMarks) {
    var failed by remember(entry) { mutableStateOf(emptySet<String>()) }
    val art = gridLandscapeArt(entry, failed)
    Box(modifier.nxTileFrame(selected)) {
        Box(Modifier.fillMaxSize().nxTileGround()) {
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
            NxArtMarks(marks, Modifier.align(Alignment.TopEnd))
        }
    }
}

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
        Column {
            val placed = place()
            if (nameShown || placed != null) Row(verticalAlignment = Alignment.CenterVertically) {
                if (nameShown) HomeNameText(entry.shown, Modifier.weight(1f, fill = false), badge = entry.game.badge)
                placed?.let {
                    HomeNameLineWord((if (nameShown) INFO_SEPARATOR else "") + it)
                }
            }
            val facts = line()
            val consoleDrawn = console && consoleShown
            // As tall as its line is drawn, so the console and the facts beside it share one row and one baseline.
            if (consoleDrawn || facts.isNotEmpty()) Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                val size = nxSelectionBlockFacts()
                if (consoleDrawn) Text(
                    entry.system.displayName + if (facts.isNotEmpty()) INFO_SEPARATOR else "", color = colors.hint, fontFamily = font,
                    fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = (size.value + 4).sp, maxLines = 1, softWrap = false,
                )
                HomeFactsLine(facts, size, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}
