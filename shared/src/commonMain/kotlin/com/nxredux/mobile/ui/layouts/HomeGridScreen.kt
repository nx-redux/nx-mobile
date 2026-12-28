package com.nxredux.mobile.ui.layouts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.settings.TitlePage
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.HomeMonthCell
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.games.homeMostPlayedCardName
import com.nxredux.mobile.ui.games.HomeDetailsLine
import com.nxredux.mobile.ui.games.HomeGameTile
import com.nxredux.mobile.ui.games.HomeKindBadge
import com.nxredux.mobile.ui.games.HomeMonthCard
import com.nxredux.mobile.ui.games.HomeMostPlayedCard
import com.nxredux.mobile.ui.games.HomeNameOverReason
import com.nxredux.mobile.ui.games.HomeWelcomeCard
import com.nxredux.mobile.ui.games.homeFacts
import com.nxredux.mobile.ui.games.homeKindOf
import com.nxredux.mobile.ui.games.homeNameLine
import com.nxredux.mobile.ui.games.homePictures
import com.nxredux.mobile.ui.games.homeReason
import com.nxredux.mobile.ui.games.homeReasonFacts
import com.nxredux.mobile.ui.games.homeTopBadge
import com.nxredux.mobile.ui.games.homeTopName
import com.nxredux.mobile.ui.games.homeTvLine
import com.nxredux.mobile.ui.games.homeTvStats
import com.nxredux.mobile.ui.games.rememberBadgedTitle
import com.nxredux.mobile.ui.games.tilePictures
import com.nxredux.mobile.ui.games.word
import com.nxredux.mobile.ui.homeCardUnits
import com.nxredux.mobile.ui.listed
import com.nxredux.mobile.ui.smallScreen
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.topscreen.breakAfterHyphens
import com.nxredux.mobile.ui.topscreen.firstParagraph
import com.nxredux.mobile.ui.topscreen.synopsisOf

@Composable
internal fun HomeGridScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView, held: () -> Boolean,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onLayout: (HomeFrame) -> Unit,
    gameInfo: (MainRow) -> GameInfo?, signedIn: Boolean, modifier: Modifier = Modifier, layoutKey: Any? = null,
    stored: (MainRow) -> StoredGameInfo? = { null }, now: () -> Long = { 0L },
    landscape: Boolean = false,
) {
    HomePageShell(
        rows, selection, view, onSelect, onOpen, onLongPress, onLayout, modifier, layoutKey,
        adjustFrame = { it.copy(landscape = landscape, twoLineName = smallScreen()) },
        overlay = { ctx ->
            if (ctx.tv) HomeTvDetails(rows, selection, ctx.stats, view, gameInfo, stored, signedIn, now, ctx.u, ctx.monthCells)
            else HomeTopDetails(rows, selection, ctx.stats, view, gameInfo, signedIn, ctx.u, now)
        },
    ) { ctx ->
        val u = ctx.u
        val tv = ctx.tv
        val grid = ctx.items
        val cards = remember(rows, tv) { homeCards(rows, tv) }
        val cells = remember(grid, cards, u.cols, tv, u.landscape) { homePack(homeCardUnits(grid, cards, tv, u.landscape), u.cols) }
        val gridRows = (cells.maxOfOrNull { it.row } ?: -1) + 1
        val g = homeGridGeometry(u)
        val tileH = u.span(2)
        val pitch = tileH + u.gap
        val focusRow by remember(cells, cards) { derivedStateOf { cells.getOrNull(cards.cardOf(selection()))?.row } }
        val portrait = ctx.frame.portrait
        val mode = LocalUnselectedArt.current
        val nameShown = LocalLauncherChrome.current.toggles.title(TitlePage.HOME).name
        UnitGridViewport(
            gridRows = gridRows, u = u, g = g, focusRow = focusRow, selected = selection, layoutKey = layoutKey,
            clipTop = if (tv) 0f else homeGridClipTop(u),
            clipHeight = if (tv) homeDockTop(u) - HOME_STRIP_MARGIN else u.h,
            topFadeTop = if (tv) 0f else homeTopFadeTop(u),
            solidTop = tv,
            bottomFade = { more ->
                if (tv) HomeBottomFade(homeDockTop(u) - HOME_STRIP_MARGIN, fade = more)
                else HomeBottomBand(u, fade = more)
            },
        ) {
            cells.forEach { c ->
                val place = Modifier.offset(u.x(c.col).dp, (g.top + c.row * pitch).dp).size(u.span(c.units).dp, tileH.dp)
                if (c.index == cards.groupCard) {
                    HomeToolsGroup(rows, cards.group, selection, onSelect, onOpen, onLongPress, place)
                    return@forEach
                }
                val i = cards.rowOf(c.index)
                val row = grid[i]
                val at = place.homeTaps(i, selection, onSelect, onOpen, onLongPress)
                HomeLitSquare(i, selection) { lit ->
                    val tint = homeArtTint(mode, lit, focusRow == c.row)
                    when (row) {
                        is MainRow.Continue -> HomeGameTile(remember(row, portrait) { homePictures(row, portrait) }, lit, tint, held(), at)
                        is MainRow.Pin, is MainRow.Shelf ->
                            if (u.landscape) row.listed()?.let { LandscapeGameTile(it, lit, tint, at) }
                            else HomeGameTile(remember(row, portrait) { tilePictures(row, portrait) }, lit, tint, held(), at)
                        MainRow.PickAGame -> HomeWelcomeCard(view.libraryGames, lit, at)
                        MainRow.MonthCard -> view.strip?.let { HomeMonthCard(it, ctx.monthCells, lit, at) }
                        MainRow.MostPlayedCard -> HomeMostPlayedCard(
                            homeMostPlayedCardName(ctx.stats, names = u.nameLine && nameShown), view.strip?.most?.time, ctx.mostPictures, lit, tint, held(), at,
                        )
                        else -> Unit
                    }
                }
            }
        }
    }
}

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
    val facts = homeFacts(row, stats, signedIn, view.libraryGames, view.libraryConsoles, view.top?.system?.displayName)
    val game = row is MainRow.Continue || row is MainRow.Pin || row is MainRow.Shelf || row == MainRow.MostPlayedCard
    val line = if (game) homeTvLine(facts.console, stored(row)) else listOfNotNull(facts.console, facts.time).plus(facts.extra).joinToString(" · ")
    TvDetailsBlock(
        u, name = homeTopName(row, stats), line = line,
        synopsis = if (game) firstParagraph(synopsisOf(stored(row)))?.let(::breakAfterHyphens) else null,
        stats = if (game) homeTvStats(gameInfo(row), signedIn, now()) else null, centred = centred,
        badge = homeTopBadge(row, view),
        head = {
            HomeKindBadge(kind, toolKind = (row as? MainRow.PinnedTool)?.row?.kind)
            Text(kind.word, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.selectionFacts(), maxLines = 1)
        },
    ) {
        if (row == MainRow.MonthCard && !centred) HomeMonthGrid(monthCells, lit = true, cell = 22.dp, gap = 5.dp, modifier = Modifier.align(Alignment.TopEnd).padding(top = 64.dp).size((7 * 22 + 6 * 5).dp, (5 * 22 + 4 * 5).dp))
    }
}

/** Tablet top details area ([homeTvGridTop] tall). Reduces synopsis lines when the title wraps so height stays fixed. */
@Composable
internal fun TvDetailsBlock(
    u: HomeUnits, name: String, line: String, synopsis: String?, stats: List<Pair<String, String>>?, centred: Boolean = false,
    badge: String? = null,
    head: @Composable RowScope.() -> Unit, extra: @Composable BoxScope.() -> Unit = {},
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val textW = u.w * if (u.w > u.h) HOME_TV_TEXT_SHARE_WIDE else HOME_TV_TEXT_SHARE_TALL
    val nameStyle = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.selectionNameDisplay, lineHeight = 46.sp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val maxWidthPx = with(density) { textW.dp.roundToPx() }
    val badged = rememberBadgedTitle(name, badge, nameStyle, 2, maxWidthPx)
    val nameLines = remember(badged, nameStyle, maxWidthPx) {
        if (badged == null) 1
        else measurer.measure(badged.text, nameStyle, placeholders = badged.placeholders, constraints = Constraints(maxWidth = maxWidthPx)).lineCount.coerceIn(1, 2)
    }
    val synopsisLines = (homeTvSynopsisLines(u) - (nameLines - 1) * 2).coerceAtLeast(1)
    Box(Modifier.fillMaxWidth().height(homeTvGridTop(u).dp).padding(start = u.insetStart.dp, end = u.insetEnd.dp, top = 24.dp)) {
        Column(
            (if (centred) Modifier.align(Alignment.TopCenter) else Modifier).width(textW.dp),
            horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), content = head)
            if (badged != null) Text(
                badged.text, color = colors.accent, style = nameStyle, inlineContent = badged.inlineContent,
                textAlign = if (centred) TextAlign.Center else TextAlign.Start,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp),
            )
            if (line.isNotEmpty()) Text(line, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.selectionFacts(), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            synopsis?.let {
                Text(
                    it, color = colors.hint, fontFamily = font, fontSize = NxTextSizes.selectionSynopsis, lineHeight = NxTextSizes.selectionSynopsisLine(),
                    maxLines = synopsisLines, overflow = TextOverflow.Ellipsis,
                    textAlign = if (centred) TextAlign.Center else TextAlign.Start, modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (stats != null) Row(Modifier.padding(top = 26.dp), horizontalArrangement = Arrangement.spacedBy(44.dp)) {
                stats.forEach { (label, value) ->
                    Column {
                        Text(value, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.cardFigure(), maxLines = 1)
                        Text(label, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.cardSmall, letterSpacing = 1.sp, maxLines = 1)
                    }
                }
            }
        }
        extra()
    }
}

@Composable
internal fun HomeTopDetails(
    rows: List<MainRow>, selection: () -> Int, stats: HomeStats, view: HomeView, gameInfo: (MainRow) -> GameInfo?,
    signedIn: Boolean, u: HomeUnits, now: () -> Long,
) {
    if (!u.nameLine) return
    val row = rows.getOrNull(selection()) ?: return
    if (homeKindOf(row) == null) return
    val info = gameInfo(row)
    val topConsole = view.top?.system?.displayName
    val details = homeFacts(row, stats, signedIn, view.libraryGames, view.libraryConsoles, topConsole)
    val small = smallScreen()
    val title = LocalLauncherChrome.current.toggles.title(TitlePage.HOME)
    val facts = homeReasonFacts(row, homeReason(row, info, stats, now()), details, topConsole, small, console = title.console)
    val badge = homeTopBadge(row, view)
    Box(
        Modifier.homeNameLine(u, u.insetStart.dp, u.insetEnd.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (u.twoLineName) HomeNameOverReason(homeTopName(row, stats), facts.takeIf { it !== details }, nameShown = title.name, badge = badge)
        else HomeDetailsLine(homeTopName(row, stats), facts, shown = TitleShown(name = title.name, count = true), badge = badge)
    }
}

private const val HOME_TV_TEXT_SHARE_WIDE = 0.6f
private const val HOME_TV_TEXT_SHARE_TALL = 0.8f
