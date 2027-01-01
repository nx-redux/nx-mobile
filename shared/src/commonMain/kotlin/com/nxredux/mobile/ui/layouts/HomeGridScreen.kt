package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.library.GameMarks
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.nxredux.mobile.ui.components.ditheredVerticalGradient
import com.nxredux.mobile.ui.consolesLabel
import com.nxredux.mobile.ui.games.HomeActionBar
import com.nxredux.mobile.ui.games.HomeActionCard
import com.nxredux.mobile.ui.games.HomeKind
import com.nxredux.mobile.ui.games.SHOW_OTHERS
import com.nxredux.mobile.ui.games.firstGenre
import com.nxredux.mobile.ui.games.groupedGames
import com.nxredux.mobile.ui.games.homeGridFacts
import com.nxredux.mobile.ui.games.homeDetailsName
import com.nxredux.mobile.ui.games.homeNameLine
import com.nxredux.mobile.ui.homeMarks
import com.nxredux.mobile.ui.menuTopWordsEnd
import com.nxredux.mobile.ui.theme.NxMotion
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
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
import com.nxredux.mobile.ui.games.HomeGameTile
import com.nxredux.mobile.ui.games.HomeKindBadge
import com.nxredux.mobile.ui.games.HomeMonthCard
import com.nxredux.mobile.ui.games.HomeNameOverReason
import com.nxredux.mobile.ui.games.HomeWelcomeCard
import com.nxredux.mobile.ui.games.homeFacts
import com.nxredux.mobile.ui.games.homeKindOf
import com.nxredux.mobile.ui.games.homePictures
import com.nxredux.mobile.ui.games.homeTopBadge
import com.nxredux.mobile.ui.games.homeTopName
import com.nxredux.mobile.ui.games.homeTvLine
import com.nxredux.mobile.ui.games.homeTvStats
import com.nxredux.mobile.ui.games.rememberBadgedTitle
import com.nxredux.mobile.ui.games.tilePictures
import com.nxredux.mobile.ui.games.word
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
    icons: Int = 0,   // the top icons on the name's line, which it ends clear of
) {
    HomePageShell(
        rows, selection, view, onSelect, onOpen, onLongPress, onLayout, modifier, layoutKey,
        adjustFrame = { it.copy(landscape = landscape, twoLineName = smallScreen() || it.nameLine, homeGrid = true) },
        overlay = { ctx ->
            if (ctx.tv) HomeTvDetails(rows, selection, ctx.stats, view, gameInfo, stored, signedIn, now, ctx.u, ctx.monthCells)
            else HomeGridDetails(rows, selection, ctx.stats, view, gameInfo, stored, ctx.u, ctx.frame.portrait, icons, now)
        },
    ) { ctx ->
        val u = ctx.u
        val tv = ctx.tv
        val grid = ctx.items
        val cards = remember(rows, tv) { homeCards(rows, tv) }
        val plan = remember(rows, u) { homeGridPlan(rows, u) }
        val focus by remember(plan, cards) { derivedStateOf { plan.cells.getOrNull(cards.cardOf(selection())) } }
        val portrait = ctx.frame.portrait
        val mode = LocalUnselectedArt.current
        GridPlanViewport(plan, { focus }, selection, layoutKey) { dimmed, _ ->
            plan.cells.forEach { c ->
                val place = Modifier.offset(u.x(c.col).dp, plan.y(c).dp).size(u.span(c.units).dp, plan.height(c).dp).then(dimmed(c))
                if (c.index == cards.groupCard) {
                    HomeToolsGroup(rows, cards.group, selection, onSelect, onOpen, onLongPress, place, gap = u.gap.dp)
                    return@forEach
                }
                val i = cards.rowOf(c.index)
                val row = grid[i]
                val at = place.homeTaps(i, selection, onSelect, onOpen, onLongPress)
                HomeLitSquare(i, selection) { lit ->
                    val tint = homeArtTint(mode, lit, focus?.let { c.row < it.row + it.rows && it.row < c.row + c.rows } == true)
                    when (row) {
                        is MainRow.Continue -> HomeGameTile(remember(row, portrait) { homePictures(row, portrait) }, lit, tint, held(), at, row.entry.homeMarks)
                        is MainRow.Pin, is MainRow.Shelf ->
                            if (u.landscape) row.listed()?.let { LandscapeGameTile(it, lit, tint, at, it.homeMarks) }
                            else HomeGameTile(remember(row, portrait) { tilePictures(row, portrait) }, lit, tint, held(), at, row.listed()?.homeMarks ?: GameMarks.NONE)
                        MainRow.PickAGame -> HomeWelcomeCard(view.libraryGames, lit, at)
                        MainRow.MonthCard -> view.strip?.let { HomeMonthCard(it, ctx.monthCells, lit, at) }
                        MainRow.ShowOthers -> HomeActionCard(row, SHOW_OTHERS, "Swap picks", lit, at)
                        MainRow.AllGames -> {
                            val name = homeTopName(row)
                            val games = groupedGames(view.libraryGames)
                            val library = "$games on ${consolesLabel(view.libraryConsoles)}"
                            when {
                                c.units <= homeTileUnits(u) -> HomeActionCard(row, name, games, lit, at)
                                plan.height(c) < HOME_ACTION_CARD_MIN_H -> HomeActionBar(row, name, library, lit, at)
                                else -> HomeActionCard(row, name, library, lit, at)
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

/** Back from a pull past an end, with no bounce the other way. */
private val PULL_SPRING = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = HOME_PULL_OMEGA * HOME_PULL_OMEGA, visibilityThreshold = 0.1f)

/** The lowest tile an action's icon and two lines fit in. */
private const val HOME_ACTION_CARD_MIN_H = 72f

/**
 * A grid's scrolling, Home's and the lists': by whole rows ([GridPlan.topRow]), a drag too once let go. A finger pulls the grid a little
 * past either end ([GridPlan.shown]), and a flick runs into it; both spring back. The rows past the page melt into
 * black at both ends: each tile dims as it leaves the page ([GridPlan.dim]), under a fade at the screen's edge.
 * [content] is given each cell's dimming, and the scroll as drawn.
 */
@Composable
internal fun GridPlanViewport(
    plan: GridPlan, focus: () -> HomeCell?, selected: () -> Int, layoutKey: Any?,
    content: @Composable (dimmed: (HomeCell) -> Modifier, scrolled: () -> Float) -> Unit,
) {
    val scroll = remember(layoutKey) { Animatable(0f) }
    var topRow by remember(layoutKey) { mutableIntStateOf(0) }
    val at by remember(selected) { derivedStateOf { selected() } }
    LaunchedEffect(focus(), at, plan, scroll) {
        topRow = focus()?.let { plan.topRow(it, topRow) } ?: topRow.coerceAtMost(plan.lastTop)
        val to = plan.offset(topRow)
        if (to != scroll.value) scroll.animateTo(to, NxMotion.follow())
    }
    val scope = rememberCoroutineScope()
    val decay = rememberSplineBasedDecay<Float>()
    val latest by rememberUpdatedState(plan)
    val drag = Modifier.pointerInput(scroll) {
        val tracker = VelocityTracker()
        // At once, not queued: the last move and the lift can come together, and a move run after the release would stop it.
        fun now(block: suspend () -> Unit) { scope.launch(start = CoroutineStart.UNDISPATCHED) { block() } }
        fun settle(velocity: Float) {
            val to = decay.calculateTargetValue(scroll.value, velocity)
            topRow = latest.nearestTop(to)
            val rest = latest.offset(topRow)
            val room = 0f..latest.scrollEnd
            now {
                when {
                    to in room -> scroll.animateTo(rest, NxMotion.follow())
                    scroll.value !in room -> scroll.animateTo(rest, PULL_SPRING, homePullVelocity(scroll.value, rest, velocity))
                    // Runs on at the finger's speed; the spring takes over at the end with what is left of it.
                    else -> scroll.animateDecay(velocity, decay) {
                        if (value !in room) now { animateTo(rest, PULL_SPRING, this@animateDecay.velocity) }
                    }
                }
            }
        }
        detectVerticalDragGestures(
            onDragStart = { tracker.resetTracking(); now { scroll.stop() } },
            onDragEnd = { settle(-tracker.calculateVelocity().y / density) },
            onDragCancel = { settle(0f) },
        ) { change, dy ->
            change.consume(); tracker.addPosition(change.uptimeMillis, change.position)
            now { scroll.snapTo(scroll.value - dy / density) }
        }
    }
    val ground = LocalNxColors.current.background
    // Reaches half the gap past the tile, over its ring; the ground there is as black.
    fun dimmed(c: HomeCell) = Modifier.drawWithContent {
        drawContent()
        val alpha = plan.dim(c, plan.shown(scroll.value))
        val out = plan.u.gap.dp.toPx() / 2
        if (alpha > 0f) drawRect(ground, Offset(-out, -out), Size(size.width + 2 * out, size.height + 2 * out), alpha)
    }
    // Derived: most of a scroll moves no stop, and a fade's gradient is only built again when one moves.
    val topFade by remember(plan, scroll) { derivedStateOf { plan.topFade(plan.shown(scroll.value)) } }
    val bottomFade by remember(plan, scroll) { derivedStateOf { plan.bottomFade(plan.shown(scroll.value)) } }
    Box(Modifier.fillMaxWidth().height(plan.end.dp).liftedBy(plan.lift.dp).clipToBounds().then(drag)) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = (plan.lift - plan.shown(scroll.value)).dp.toPx() }) {
            content(::dimmed) { plan.shown(scroll.value) }
        }
        HomeEdgeFade({ topFade }, plan.lift)
        HomeEdgeFade({ bottomFade }, plan.lift) { plan.bottomShown(plan.shown(scroll.value)) }
    }
}

/** Black over the grid, which starts [lift] over the body, along [stops] (dp down the body, alpha), eased between them, [shown] (0 to 1) strong. */
@Composable
private fun HomeEdgeFade(stops: () -> List<Pair<Float, Float>>, lift: Float, shown: () -> Float = { 1f }) {
    val ground = LocalNxColors.current.background
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = shown() }.drawWithCache {
            val along = stops()
            val from = along.first().first
            val height = along.last().first - from
            val colors = homeFadeCurve(along).map { (y, a) -> (y - from) / height to ground.copy(alpha = a) }   // role: the grid's edge fades
            onDrawBehind(ditheredVerticalGradient(colors, (from + lift).dp.toPx(), height.dp.toPx()))
        },
    )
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
    val facts = homeFacts(row, stats, signedIn, view.libraryGames, view.libraryConsoles)
    val game = row is MainRow.Continue || row is MainRow.Pin || row is MainRow.Shelf
    val line = if (game) homeTvLine(facts.console, stored(row)) else listOfNotNull(facts.console, facts.time).plus(facts.extra).joinToString(" · ")
    TvDetailsBlock(
        u, name = homeDetailsName(row), line = line,
        synopsis = if (game) firstParagraph(synopsisOf(stored(row)))?.let(::breakAfterHyphens) else null,
        stats = if (game) homeTvStats(gameInfo(row), signedIn, now()) else null, centred = centred,
        badge = homeTopBadge(row),
        head = {
            HomeKindBadge(kind, toolKind = (row as? MainRow.PinnedTool)?.row?.kind)
            Text(if (kind == HomeKind.ALL_GAMES) "Library" else kind.word, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.selectionFacts(), maxLines = 1)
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
    val synopsisLines = (homeTvSynopsisLines(u) - (nameLines - 1) * 2).coerceAtLeast(if (u.homeGrid) 0 else 1)
    Box(Modifier.fillMaxWidth().height(homeTvGridTop(u).dp).padding(start = u.insetStart.dp, end = u.insetEnd.dp, top = HOME_TV_DETAILS_TOP.dp)) {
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
            synopsis?.takeIf { synopsisLines > 0 }?.let {
                Text(
                    it, color = colors.hint, fontFamily = font, fontSize = NxTextSizes.selectionSynopsis, lineHeight = NxTextSizes.selectionSynopsisLine(),
                    maxLines = synopsisLines, overflow = TextOverflow.Ellipsis,
                    textAlign = if (centred) TextAlign.Center else TextAlign.Start, modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (stats != null) Row(Modifier.padding(top = if (u.homeGrid) 13.dp else 26.dp), horizontalArrangement = Arrangement.spacedBy(44.dp)) {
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

/** The selection's name and, under it, what it is and why it is here ([homeGridFacts]), clear of the [icons] on their line. */
@Composable
private fun HomeGridDetails(
    rows: List<MainRow>, selection: () -> Int, stats: HomeStats, view: HomeView, gameInfo: (MainRow) -> GameInfo?,
    stored: (MainRow) -> StoredGameInfo?, u: HomeUnits, portrait: Boolean, icons: Int, now: () -> Long,
) {
    if (!u.nameLine) return
    val row = rows.getOrNull(selection()) ?: return
    if (homeKindOf(row) == null) return
    val title = LocalLauncherChrome.current.toggles.title(TitlePage.HOME)
    val facts = homeGridFacts(row, gameInfo(row), stats, now(), firstGenre(stored(row)), narrow = portrait, console = title.console)
    Box(
        Modifier.homeNameLine(u, u.insetStart.dp, menuTopWordsEnd(icons, u.insetEnd.dp)),
        contentAlignment = Alignment.CenterStart,
    ) {
        HomeNameOverReason(homeDetailsName(row), facts, nameShown = title.name, badge = homeTopBadge(row))
    }
}

private const val HOME_TV_TEXT_SHARE_WIDE = 0.6f
private const val HOME_TV_TEXT_SHARE_TALL = 0.8f
