package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.nxredux.mobile.ui.listArtLabelEnd
import com.nxredux.mobile.ui.smallScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.nxredux.mobile.ui.MENU_TOP_ROW_ROOM
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.NO_STATS
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.homeGridEnd
import com.nxredux.mobile.ui.homeMonthCells

/** List Home's Continue row tag, drawn after the game's name ([MainListBody]), as a shelf game's New or Not started. */
private const val CONTINUE_TAG = "Continue"

/**
 * List Home's rows for Home's games ([rows], in Home's order: Continue or Pick a game, the pinned games, then Most
 * played, New, Not started and Pick up again): a game wears why it is on Home as its [NxRow.tag], Continue, New or Not
 * started, a Most played game its play time, a Pick up again game when it was last played; a pinned game its name alone.
 */
internal fun homeListRows(rows: List<MainRow>): List<NxRow> = rows.mapNotNull { r ->
    when (r) {
        is MainRow.Continue -> NxRow(r.entry.game.shownName, tag = CONTINUE_TAG)
        MainRow.PickAGame -> NxRow(PICK_A_GAME)
        is MainRow.Pin -> NxRow(r.entry.game.shownName)
        is MainRow.Shelf -> NxRow(r.entry.game.shownName, tag = when (r.shelf) {
            HomeShelf.NEW, HomeShelf.NOT_STARTED -> r.shelf.label
            HomeShelf.MOST_PLAYED, HomeShelf.PICK_UP -> r.tag   // its play time, or when it was last played, so each shelf reads apart
        })
        is MainRow.PinnedTool -> NxRow(r.row.label)
        is MainRow.System, is MainRow.Collection, is MainRow.Tool -> null
        MainRow.MonthCard, MainRow.MostPlayedCard, MainRow.AllGames, is MainRow.MoreTools -> null
    }
}

/** Minimal Home's names for [rows]: [homeListRows], each with its tag, as List Home's. */
internal fun homeMinimalRows(rows: List<MainRow>): List<NxRow> = homeListRows(rows)


/**
 * Home in the List style: Home's games ([homeListRows]) in one list ([MainListBody]), on a handheld with no name line
 * (the pill names the selection). On a tablet the dock holds the tools and the stats chips. While the bottom row holds
 * the selection, the list stays on the game last selected, unlit. A fresh install's only row, Pick a game, is its card
 * filling the body instead. Reports its [HomeFrame] through [onLayout]. A long press on any row calls [onLongPress], on
 * the Pick a game card only when [tabMenu] (a hidden tab to offer from MENU).
 */
@Composable
internal fun HomeListScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onHint: ((NxButton) -> Unit)?,
    onLayout: (HomeFrame) -> Unit, modifier: Modifier = Modifier, tabMenu: Boolean = false, iconsRoom: Dp = 0.dp, layoutKey: Any? = null,
    artBox: Boolean = false,   // its List art is a boxed picture on the right: the names stop short of it, as a game list's
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        LaunchedEffect(frame, layoutKey, onLayout) { onLayout(frame) }
        val u = remember(frame) { homeUnits(frame) }
        var more by remember { mutableStateOf(false to false) }   // rows above, rows below the content area
        val tv = u.face == HomeFace.TV
        val end = remember(rows, tv) { homeGridEnd(rows, tv) }
        val games = remember(rows, end) { rows.take(end) }
        val strip = remember(rows, end) { (end until rows.size).toList() }
        // The strip's square selected: the list stays on the game it left.
        val parked = remember { intArrayOf(0) }
        val gameAt = remember(games) {
            { val s = selection(); if (s in games.indices) s.also { parked[0] = it } else parked[0].coerceIn(0, (games.size - 1).coerceAtLeast(0)) }
        }
        // A tablet's rows end at the dock's margin: their own fade sits over that end, only with more below.
        val bottom = if (tv) u.h - homeDockTop(u) + HOME_STRIP_MARGIN else u.h - homeViewBottom(u, strip.isNotEmpty())
        if (tv && iconsRoom > 0.dp) Box(Modifier.fillMaxWidth().height(iconsRoom + NX_TOP_BAND_REACH).nxTopBandFade(LocalNxColors.current.background))
        if (games == listOf(MainRow.PickAGame)) {
            // Nothing played yet: the Pick a game card fills the body (the selection is always on it).
            val inset = nxPageInset()
            HomePickCard(
                selection, onSelect, onOpen, onLongPress?.takeIf { tabMenu }, frame.portrait,
                Modifier.padding(start = inset.start, end = inset.end, top = iconsRoom + 12.dp, bottom = bottom.dp + 12.dp).fillMaxSize(),
            )
        } else {
            val names = remember(games) { homeListRows(games) }
            val endRoom = if (artBox) listArtLabelEnd(frame.w, nxPageInset().end.value, smallScreen()).dp else 0.dp
            if (tv) MainListBody(
                names, gameAt, homeListTop(frame, tv, iconsRoom.value).dp, onSelect, onOpen, onLongPress,
                Modifier.fillMaxSize().padding(bottom = bottom.dp), lit = { selection() in games.indices }, endRoom = endRoom,
            ) else FramedListBody(u, names, gameAt, onSelect, onOpen, onLongPress, hasTools = strip.isNotEmpty(), lit = { selection() in games.indices }, endRoom = endRoom) { more = it }
        }
        if (tv) {
            val stats = view.stats ?: NO_STATS
            HomeDock(
                rows, end, view, stats, remember(stats) { homeMonthCells(stats.days, stats.monthDays) },
                view.top?.let { gamePictures(it, null, frame.portrait).urls.firstOrNull() }, selection, u, onSelect, onOpen, onLongPress,
            )
        } else {
            FramedListFades(u, more, hasTools = strip.isNotEmpty())
            HomeToolsStrip(rows, strip, selection, u, onSelect, onOpen, onLongPress)
        }
    }
}

/** A List on Home's frame: [names] from right under the top row to the bottom row's top; [onMore] told whether rows lie above and below, for [FramedListFades]. */
@Composable
internal fun FramedListBody(
    u: HomeUnits, names: List<NxRow>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    hasTools: Boolean, lit: () -> Boolean = { true }, endRoom: Dp = 0.dp, onPageRows: ((Int) -> Unit)? = null,
    onMore: (Pair<Boolean, Boolean>) -> Unit,
) = MainListBody(
    names, selection, homeUntitledTop(u).dp, onSelect, onOpen, onLongPress,
    Modifier.fillMaxSize().padding(bottom = (u.h - homeViewBottom(u, hasTools)).dp).liftedBy(MENU_TOP_ROW_ROOM),
    lit = lit, contentArea = true, onMore = { a, b -> onMore(a to b) }, endRoom = endRoom, onPageRows = onPageRows,
)

/** A framed List's two overlay fades ([FramedListBody]), each only with rows beyond it ([more]: above, below), and the bottom row's ground. */
@Composable
internal fun FramedListFades(u: HomeUnits, more: Pair<Boolean, Boolean>, hasTools: Boolean) {
    if (more.first) HomeTopFade(homeDetailsTop(u), top = homeDetailsTop(u))
    HomeBottomBand(u, hasTools = hasTools, fade = more.second)
}

/** A main menu tab's List (Consoles, Collections, Tools) on Home's frame ([FramedListBody]), the bottom row holding only the hints. */
@Composable
internal fun TabListScreen(
    names: List<NxRow>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        val u = remember(frame) { homeUnits(frame) }
        var more by remember { mutableStateOf(false to false) }
        FramedListBody(u, names, selection, onSelect, onOpen, onLongPress, hasTools = false) { more = it }
        FramedListFades(u, more, hasTools = false)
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
 * Lays the content out [lift] higher than its box, its height grown by as much: a handheld List or Minimal Home measures
 * from the page's top, so its rows can start right under the top row, which reaches below the body's top.
 */
internal fun Modifier.liftedBy(lift: Dp): Modifier = layout { m, c ->
    val px = lift.roundToPx()
    val p = m.measure(if (c.hasBoundedHeight) c.copy(minHeight = c.minHeight + px, maxHeight = c.maxHeight + px) else c)
    layout(p.width, (p.height - px).coerceAtLeast(0)) { p.place(0, -px) }
}
