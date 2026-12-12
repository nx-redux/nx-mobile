package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import com.nxredux.mobile.ui.listed
import com.nxredux.mobile.ui.smallScreen
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.HomeMonthCell
import com.nxredux.mobile.ui.homeGridEnd
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.NO_STATS
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.homeItemUnits
import com.nxredux.mobile.ui.homeMonthCells
import kotlinx.coroutines.launch

private const val GRID_SCROLL_MS = 320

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
    stored: (MainRow) -> StoredGameInfo? = { null }, now: () -> Long = { 0L },
    landscape: Boolean = false,   // Art type Landscape: the games two squares wide, their landscape art
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true)?.copy(landscape = landscape, twoLineName = smallScreen()) ?: return@BoxWithConstraints
        LaunchedEffect(frame, layoutKey, onLayout) { onLayout(frame) }
        val u = remember(frame) { homeUnits(frame) }
        val tv = u.face == HomeFace.TV
        val end = remember(rows, tv) { homeGridEnd(rows, tv) }
        val grid = remember(rows, end) { rows.take(end) }
        val strip = remember(rows, end) { (end until rows.size).toList() }
        val cells = remember(grid, u.cols, tv, u.landscape) { homePack(grid.map { homeItemUnits(it, tv, u.landscape) }, u.cols) }
        val gridRows = (cells.maxOfOrNull { it.row } ?: -1) + 1
        val hasTools = strip.isNotEmpty()
        val g = homeGridGeometry(u, hasTools)
        val viewBottom = g.viewBottom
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
        // A handheld's rows run on to the screen's edge, under the bottom band when it shows; the scroll keeps to [viewBottom].
        val clipTop = if (tv) 0f else homeGridClipTop(u)
        // A tablet's rows run on under the bottom fade to the dock's margin, so the fade has them to fade over.
        Box(Modifier.fillMaxWidth().height((if (tv) homeDockTop(u) - HOME_STRIP_MARGIN else u.h).dp).liftedBy((-clipTop).dp).clipToBounds().then(drag)) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationY = (-scroll.value - clipTop).dp.toPx() }) {
                cells.forEach { c ->
                    val i = c.index
                    val row = grid[i]
                    val at = Modifier.offset(u.x(c.col).dp, (g.top + c.row * pitch).dp).size(u.span(c.units).dp, tileH.dp)
                        .homeTaps(i, selection, onSelect, onOpen, onLongPress)
                    HomeLitSquare(i, selection) { lit ->
                        val tint = homeArtTint(mode, lit, focusRow == c.row, gameArt = true)
                        when (row) {
                            is MainRow.Continue -> HomeGameTile(remember(row, portrait) { homePictures(row, portrait) }, lit, tint, held(), 12.dp, at)
                            is MainRow.Pin, is MainRow.Shelf ->
                                if (u.landscape) row.listed()?.let { LandscapeGameTile(it, lit, tint, at) }
                                else HomeGameTile(remember(row, portrait) { tilePictures(row, portrait) }, lit, tint, held(), 8.dp, at)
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
        // The grid's two fades, each only with more of it beyond: rows above (scrolled) and rows below (short of the end).
        val scrolled by remember(scroll) { derivedStateOf { scroll.value > 0.5f } }
        val more by remember(scroll, maxScroll) { derivedStateOf { scroll.value < maxScroll - 0.5f } }
        if (scrolled) HomeTopFade(g.viewTop, top = if (tv) 0f else homeTopFadeTop(u))
        if (tv) {
            HomeBottomFade(homeDockTop(u) - HOME_STRIP_MARGIN, fade = more)
            HomeDock(rows, end, view, stats, monthCells, mostPictures.urls.firstOrNull(), selection, u, onSelect, onOpen, onLongPress)
            HomeTvDetails(rows, selection, stats, view, gameInfo, stored, signedIn, now, u, monthCells)
        } else {
            HomeBottomBand(u, hasTools = strip.isNotEmpty(), fade = more)
            HomeToolsStrip(rows, strip, selection, u, onSelect, onOpen, onLongPress)
            HomeTopDetails(rows, selection, stats, view, gameInfo, signedIn, u, now)
        }
    }
}

/**
 * The tablet's details area at the top left, on black: the badge and the kind's word, the 40 sp name, the console ·
 * genre · year · publisher line and three big stats. This month selected: the month's day grid large in the accent at
 * the right. [centred]: the Carousel's, over its centred card (no day grid: the card shows it).
 */
@Composable
internal fun HomeTvDetails(
    rows: List<MainRow>, selection: () -> Int, stats: HomeStats, view: HomeView, gameInfo: (MainRow) -> GameInfo?,
    stored: (MainRow) -> StoredGameInfo?, signedIn: Boolean, now: () -> Long, u: HomeUnits, monthCells: List<HomeMonthCell>,
    centred: Boolean = false,
) {
    val row = rows.getOrNull(selection()) ?: return
    val kind = homeKindOf(row) ?: return
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val facts = homeFacts(row, gameInfo(row), stats, signedIn, view.libraryGames, view.libraryConsoles, view.top?.system?.displayName)
    // A game's details: a game row's, and the Most played card's game's (its facts and stored info are that game's).
    val game = row is MainRow.Continue || row is MainRow.Pin || row is MainRow.Shelf || row == MainRow.MostPlayedCard
    val line = if (game) homeTvLine(facts.console, stored(row)) else listOfNotNull(facts.console, facts.time).plus(facts.extra).joinToString(" · ")
    TvDetailsBlock(
        u, name = homeTopName(row, stats), line = line,
        synopsis = if (game) firstParagraph(synopsisOf(stored(row)))?.let(::breakAfterHyphens) else null,
        stats = if (game) homeTvStats(gameInfo(row), signedIn, now()) else null, centred = centred,
        head = {
            HomeKindBadge(kind, toolKind = (row as? MainRow.PinnedTool)?.row?.kind)
            Text(kind.word, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(14f), maxLines = 1)
        },
    ) {
        if (row == MainRow.MonthCard && !centred) HomeMonthGrid(monthCells, lit = true, cell = 22.dp, gap = 5.dp, modifier = Modifier.align(Alignment.TopEnd).padding(top = 64.dp).size((7 * 22 + 6 * 5).dp, (5 * 22 + 4 * 5).dp))
    }
}

/**
 * A tablet's details area at the top ([homeTvGridTop] tall), on black: [head] (Home's badge and word, a game list's
 * console and place), the 40 sp [name] in the accent (wrapping to a second line), the grey [line], the [synopsis] and the
 * big [stats]. The name and synopsis take 60% of the width held sideways, 80% upright; the synopsis takes
 * [homeTvSynopsisLines], two fewer under a 2-line name, so the area keeps its height over the grid. [centred]: the
 * Carousel's, over its centred card. [extra]: drawn in the area's box (Home's month grid).
 */
@Composable
internal fun TvDetailsBlock(
    u: HomeUnits, name: String, line: String, synopsis: String?, stats: List<Pair<String, String>>?, centred: Boolean = false,
    head: @Composable RowScope.() -> Unit, extra: @Composable BoxScope.() -> Unit = {},
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val textW = u.w * if (u.w > u.h) HOME_TV_TEXT_SHARE_WIDE else HOME_TV_TEXT_SHARE_TALL
    val nameStyle = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(40f), lineHeight = homeSp(46f))
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val nameLines = remember(name, nameStyle, textW, density) {
        measurer.measure(name, nameStyle, constraints = Constraints(maxWidth = with(density) { textW.dp.roundToPx() })).lineCount.coerceIn(1, 2)
    }
    val synopsisLines = (homeTvSynopsisLines(u) - (nameLines - 1) * 2).coerceAtLeast(1)
    Box(Modifier.fillMaxWidth().height(homeTvGridTop(u).dp).pageFixed().padding(start = u.insetStart.dp, end = u.insetEnd.dp, top = 24.dp)) {
        Column(
            (if (centred) Modifier.align(Alignment.TopCenter) else Modifier).width(textW.dp),
            horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), content = head)
            Text(
                name, color = colors.accent, style = nameStyle,   // the selection's name in the accent, as the handheld's
                textAlign = if (centred) TextAlign.Center else TextAlign.Start,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp),
            )
            if (line.isNotEmpty()) Text(line, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(15f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            synopsis?.let {
                Text(
                    it, color = colors.hint, fontFamily = font, fontSize = homeSp(15f), lineHeight = homeSp(20f),
                    maxLines = synopsisLines, overflow = TextOverflow.Ellipsis,
                    textAlign = if (centred) TextAlign.Center else TextAlign.Start, modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (stats != null) Row(Modifier.padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(44.dp)) {
                stats.forEach { (label, value) ->
                    Column {
                        Text(value, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(26f), maxLines = 1)
                        Text(label, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(11f), letterSpacing = 1.sp, maxLines = 1)
                    }
                }
            }
        }
        extra()
    }
}

/** The details line for the selected row, under the tab words. */
@Composable
internal fun HomeTopDetails(
    rows: List<MainRow>, selection: () -> Int, stats: HomeStats, view: HomeView, gameInfo: (MainRow) -> GameInfo?,
    signedIn: Boolean, u: HomeUnits, now: () -> Long,
) {
    if (!u.nameLine) return
    val row = rows.getOrNull(selection()) ?: return
    val kind = homeKindOf(row) ?: return
    // Why the row is on Home, not its details (the Games tab has those); This month and the like keep their facts.
    val info = gameInfo(row)
    val topConsole = view.top?.system?.displayName
    val details = homeFacts(row, info, stats, signedIn, view.libraryGames, view.libraryConsoles, topConsole, now())
    val small = smallScreen()
    // Home's Page title: the row's name and its game's console; the reason stays.
    val title = LocalLauncherChrome.current.toggles.title(com.nxredux.mobile.settings.TitlePage.HOME)
    val facts = homeReasonFacts(row, homeReason(row, info, stats, now()), details, topConsole, small, console = title.console)
    val tool = (row as? MainRow.PinnedTool)?.row?.kind
    Box(
        Modifier.homeNameLine(u, u.insetStart.dp, u.insetEnd.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        // A small screen: the name over its reason (no console); a row with only details keeps the name alone there.
        if (u.twoLineName) HomeNameOverReason(homeTopName(row, stats), facts.takeIf { it !== details }, nameShown = title.name)
        else HomeDetailsLine(homeTopName(row, stats), kind, facts, toolKind = tool, badge = false, shown = TitleShown(name = title.name, count = true))
    }
}

/** The tablet details' name and synopsis width, of the screen's: held sideways, upright. */
private const val HOME_TV_TEXT_SHARE_WIDE = 0.6f
private const val HOME_TV_TEXT_SHARE_TALL = 0.8f
