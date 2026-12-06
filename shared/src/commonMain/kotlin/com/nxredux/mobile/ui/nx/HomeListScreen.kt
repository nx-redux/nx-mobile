package com.nxredux.mobile.ui.nx

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.homeGridEnd
import com.nxredux.mobile.ui.homeMonthCells
import com.nxredux.mobile.ui.gameListHeaderHeight

/** List Home's Continue row tag, drawn after the game's name ([MainListBody]), as a shelf game's New or Not started. */
private const val CONTINUE_TAG = "Continue"

/**
 * List Home's rows for Home's games ([rows]: Continue or Pick a game, the pinned games, the shelves' games): a game
 * wears why it is on Home as its [NxRow.tag], Continue, New or Not started, never its play time (a game on Most played
 * or Pick up again, a pinned game, its name alone).
 */
internal fun homeListRows(rows: List<MainRow>): List<NxRow> = rows.mapNotNull { r ->
    when (r) {
        is MainRow.Continue -> NxRow(r.entry.game.shownName, tag = CONTINUE_TAG)
        MainRow.PickAGame -> NxRow(PICK_A_GAME)
        is MainRow.Pin -> NxRow(r.entry.game.shownName)
        is MainRow.Shelf -> NxRow(r.entry.game.shownName, tag = r.shelf.label.takeIf { r.shelf == HomeShelf.NEW || r.shelf == HomeShelf.NOT_STARTED })
        is MainRow.PinnedTool -> NxRow(r.row.label)
        is MainRow.System, is MainRow.Collection, is MainRow.Tool -> null
        MainRow.MonthCard, MainRow.MostPlayedCard, MainRow.AllGames, is MainRow.MoreTools -> null
    }
}

/** Minimal Home's names for [rows]: [homeListRows] with only Continue's tag kept (the name is all Minimal shows). */
internal fun homeMinimalRows(rows: List<MainRow>): List<NxRow> =
    homeListRows(rows).mapIndexed { i, r -> if (rows[i] is MainRow.Continue) r else r.copy(tag = null) }

/** The room between List Home's header and its first game, in row pitches; a List game list keeps it under its stats line too. */
internal const val HOME_LIST_GAP_ROWS = 0.5f

/** List Home's picture: from this share of the width to the right edge (a tablet's a little narrower). */
private const val LIST_PICTURE_FROM = 0.42f
private const val LIST_PICTURE_FROM_TV = 0.45f
private const val LIST_PICTURE_BRIGHTNESS = 0.42f
private const val LIST_PICTURE_MS = 200
private val NO_STATS = HomeStats(null, null, signedIn = false, top = null, computed = false)

/**
 * Home in the List style (Layouts → Home layout: List): Home's games ([homeListRows]) under the selected game's
 * console and line ([HomeGameHeaderBlock], its [gameLine]; centred on the page's icons, short of their [iconsWidth]) in one list ([MainListBody]: the accent pill, the selection moving freely, the list scrolling two rows
 * from an edge), down to the fade over the tools strip; the selected game's picture on the right, fading into black
 * ([ListHomePicture]). On a tablet the dock holds the tools and the stats chips. While the strip holds the selection,
 * the list and the picture stay on the game last selected, the list unlit, and the header names the tool. A fresh install's only row, Pick a game, is its card filling
 * the body instead. Reports its [HomeFrame] through [onLayout] (the strip's places follow it). A long press on any row
 * calls [onLongPress], on the Pick a game card only when [tabMenu] (a hidden tab to offer from MENU).
 */
@Composable
internal fun HomeListScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onHint: ((NxButton) -> Unit)?,
    onLayout: (HomeFrame) -> Unit, modifier: Modifier = Modifier, tabMenu: Boolean = false, iconsRoom: Dp = 0.dp, layoutKey: Any? = null,
    gameLine: (GameEntry) -> List<InfoLine> = { emptyList() }, iconsWidth: Dp = 0.dp,
    hintsShown: Boolean = false,   // the bottom row's hints: with pinned tools, the bottom band shows ([HomeBottomBand])
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        LaunchedEffect(frame, layoutKey, onLayout) { onLayout(frame) }
        val u = remember(frame) { homeUnits(frame) }
        val tv = u.face == HomeFace.TV
        val end = remember(rows, tv) { homeGridEnd(rows, tv) }
        val games = remember(rows, end) { rows.take(end) }
        val strip = remember(rows, end) { (end until rows.size).toList() }
        // The strip's square selected: the list and the picture stay on the game they left.
        val parked = remember { intArrayOf(0) }
        val gameAt = remember(games) {
            { val s = selection(); if (s in games.indices) s.also { parked[0] = it } else parked[0].coerceIn(0, (games.size - 1).coerceAtLeast(0)) }
        }
        ListHomePicture(games, gameAt, frame.portrait, frame.w * if (tv) LIST_PICTURE_FROM_TV else LIST_PICTURE_FROM)
        // The main menu's top band, over the picture and under the rows, as a game list's List has it: the page's icons
        // read over the picture, and rows scrolled up pass over the band.
        if (iconsRoom > 0.dp) Box(Modifier.fillMaxWidth().height(iconsRoom + NX_TOP_BAND_REACH).nxTopBandFade(LocalNxColors.current.background))
        // A handheld's names run on to the screen's edge whatever the bottom row holds: its band is drawn over them
        // ([HomeBottomBand]), so pinning a tool or showing the hints never moves them.
        val bottom = if (tv) u.h - homeDockTop(u) + HOME_STRIP_MARGIN + HOME_FADE else 0f
        if (games == listOf(MainRow.PickAGame)) {
            // Nothing played yet: the Pick a game card fills the body (the selection is always on it).
            val inset = nxPageInset()
            HomePickCard(
                selection, onSelect, onOpen, onLongPress?.takeIf { tabMenu }, frame.portrait,
                Modifier.padding(start = inset.start, end = inset.end, top = iconsRoom + 12.dp, bottom = bottom.dp + 12.dp).fillMaxSize(),
            )
        } else {
            val names = remember(games) { homeListRows(games) }
            val top = homeListTop(frame, tv, iconsRoom.value)
            MainListBody(
                names, gameAt, top.dp, onSelect, onOpen, onLongPress, Modifier.fillMaxSize().padding(bottom = bottom.dp),
                lit = { selection() in games.indices },
            )
            if (homeGameHeaderShown(LocalLauncherChrome.current, tv)) HomeGameHeaderBlock(frame, top, { homeGameHeader(rows.getOrNull(selection()), gameLine) }, iconsWidth)
        }
        if (tv) {
            val stats = view.stats ?: NO_STATS
            val dock = rows.drop(end)
            HomeDock(
                rows, strip.filterIndexed { k, _ -> dock[k] != MainRow.MonthCard && dock[k] != MainRow.MostPlayedCard },
                rows.indexOf(MainRow.MonthCard).takeIf { it >= end }, rows.indexOf(MainRow.MostPlayedCard).takeIf { it >= end },
                view.strip, remember(stats) { homeMonthCells(stats.days, stats.monthDays) }, homeTopName(MainRow.MostPlayedCard, stats),
                view.top?.let { gamePictures(it, null, frame.portrait).urls.firstOrNull() }, selection, u, onSelect, onOpen, onLongPress,
            )
        } else {
            HomeBottomBand(u, shown = strip.isNotEmpty() || hintsShown)
            HomeToolsStrip(rows, strip, selection, u, onSelect, onOpen, onLongPress)
        }
    }
}

/**
 * The selected game's picture on List Home, from [from] dp to the right edge at [LIST_PICTURE_BRIGHTNESS], fading into
 * black to the left (over its first 55%), the top and the bottom; a new game's crossfades in. Nothing for a row without
 * a picture (Pick a game).
 */
@Composable
private fun ListHomePicture(games: List<MainRow>, at: () -> Int, portrait: Boolean, from: Float) {
    val row = games.getOrNull(at())
    val pictures = remember(row, portrait) { row?.let { listHomePictures(it, portrait) } }
    val ground = LocalNxColors.current.background
    Crossfade(pictures, Modifier.fillMaxSize().padding(start = from.dp), animationSpec = tween(LIST_PICTURE_MS), label = "list picture") { p ->
        if (p == null || p.urls.isEmpty()) return@Crossfade
        Box(Modifier.fillMaxSize()) {
            HomePicture(p, Modifier.fillMaxSize().homeArt(ArtTint(1f, LIST_PICTURE_BRIGHTNESS), instant = true))
            // role: the picture's fades into the ground, to the left and at the top and bottom
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to ground, 0.55f to ground.copy(alpha = 0f))))
            // role: the picture's fades into the ground, at the top and bottom
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to ground, 0.18f to ground.copy(alpha = 0f), 0.7f to ground.copy(alpha = 0f), 1f to ground)))
        }
    }
}

/**
 * List and Carousel Home's Pick a game card, filling [modifier]'s box; a tap opens it (Consoles), as Home's. [onLongPress]
 * (passed only while a hidden tab can be offered; null otherwise, so a held press still taps on release) on a long press.
 */
@Composable
internal fun HomePickCard(
    selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, portrait: Boolean, modifier: Modifier,
) {
    val longPress by rememberUpdatedState(onLongPress)
    val select by rememberUpdatedState(onSelect)
    val open by rememberUpdatedState(onOpen)
    val tapOpens by rememberUpdatedState(LocalNxTapOpens.current)
    val sel by rememberUpdatedState(selection)
    BoxWithConstraints(modifier) {
        PickCard(
            lit = selection() == 0, portrait = portrait, cardH = maxHeight.value,
            modifier = Modifier.fillMaxSize().pointerInput(onLongPress != null) {
                detectTapGestures(
                    onTap = { nxTap(0, sel() == 0, tapOpens(0), select, open) },
                    onLongPress = if (onLongPress != null) { _ -> longPress?.invoke(0) } else null,
                )
            },
        )
    }
}

/**
 * Where a List's first row sits: [room] dp kept above its body (a header, a title, or empty), then [top] dp and
 * [gapRows] row pitches into the body ([MainListBody]). Each part is laid out in whole px on its own, so Lists built
 * from the same parts land on the same px.
 */
internal data class ListTop(val room: Float, val top: Float, val gapRows: Float)

/**
 * A titled List's top (every main menu List tab, a game list with Page title on): the game list header's room
 * ([gameListHeaderHeight]) whatever it shows (a missing line leaves it empty), then half a row. Stats, Extra info, two
 * screens and Home stats never move the rows, so they stay put between tabs and as the settings change.
 */
internal fun titledListTop(f: HomeFrame): ListTop = ListTop(gameListHeaderHeight(f), 0f, HOME_LIST_GAP_ROWS)
