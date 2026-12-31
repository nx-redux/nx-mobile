package com.nxredux.mobile.ui.layouts

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.components.LocalNxTapOpens
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.nxEdgeFades
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.nxTap
import com.nxredux.mobile.ui.games.BROWSE_ALL_GAMES
import com.nxredux.mobile.ui.games.NX_TOP_BAND_REACH
import com.nxredux.mobile.ui.games.nxTopBandFade
import com.nxredux.mobile.ui.listArtLabelEnd
import com.nxredux.mobile.ui.smallScreen
import com.nxredux.mobile.ui.theme.LocalNxColors

/** List Home's Continue row tag, drawn after the game's name ([MainListBody]), as a shelf game's New or Not started. */
private const val CONTINUE_TAG = "Continue"
/** A pinned tool's tag there, so it reads apart from the games round it. */
private const val TOOL_TAG = "App"

/**
 * List and Minimal Home's rows for [rows] (in Home's order: Continue or Pick a game, the pinned games, then
 * Most played, New, Not started and Pick up again, the pinned tools, Browse all games): a tool wears [TOOL_TAG]; a game wears why it is on Home as its [NxRow.tag], Continue, New or Not
 * started, a Most played game its play time, a Pick up again game when it was last played; a pinned game its name alone. Without [badges], every row its name alone.
 */
internal fun homeListRows(rows: List<MainRow>, badges: Boolean = true): List<NxRow> = rows.mapNotNull { r ->
    when (r) {
        is MainRow.Continue -> NxRow(r.entry.game.shownName, tag = CONTINUE_TAG)
        MainRow.PickAGame -> NxRow(PICK_A_GAME)
        is MainRow.Pin -> NxRow(r.entry.game.shownName, tag = r.entry.game.badge)
        is MainRow.Shelf -> NxRow(r.entry.game.shownName, tag = when (r.shelf) {
            HomeShelf.NEW, HomeShelf.NOT_STARTED, HomeShelf.TRY, HomeShelf.RECENT -> r.shelf.label
            HomeShelf.MOST_PLAYED, HomeShelf.PICK_UP -> r.tag   // its play time, or when it was last played, so each shelf reads apart
        })
        is MainRow.PinnedTool -> NxRow(r.row.label, tag = TOOL_TAG)
        is MainRow.System, is MainRow.Collection, is MainRow.Tool -> null
        MainRow.AllGames -> NxRow(BROWSE_ALL_GAMES)
        MainRow.MonthCard, MainRow.ShowOthers, is MainRow.MoreTools -> null
    }?.let { if (badges) it else it.copy(tag = null) }
}


@Composable
internal fun HomeListScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onLayout: (HomeFrame) -> Unit, modifier: Modifier = Modifier, tabMenu: Boolean = false, iconsRoom: Dp = 0.dp, layoutKey: Any? = null,
    artBox: Boolean = false,
    badges: Boolean = false,   // each row's word after its name ([com.nxredux.mobile.settings.AppSettings.homeListBadges])
) {
    HomePageShell(rows, selection, view, onSelect, onOpen, onLongPress, onLayout, modifier, layoutKey) { ctx ->
        val u = ctx.u
        val tv = ctx.tv
        val games = ctx.items
        var more by remember { mutableStateOf(false to false) }
        val bottom = if (tv) u.h - homeDockTop(u) + HOME_STRIP_MARGIN else u.h - homeViewBottom(u)
        if (tv && iconsRoom > 0.dp) Box(Modifier.fillMaxWidth().height(iconsRoom + NX_TOP_BAND_REACH).nxTopBandFade(LocalNxColors.current.background))
        if (!tv) CarouselVignettes(u)   // behind the names: the icons and the hints read over a bright picture
        if (games == listOf(MainRow.PickAGame)) {
            val inset = nxPageInset()
            HomePickCard(
                selection, onSelect, onOpen, onLongPress?.takeIf { tabMenu },
                Modifier.padding(start = inset.start, end = inset.end, top = iconsRoom + 12.dp, bottom = bottom.dp + 12.dp).fillMaxSize(),
            )
        } else {
            val names = remember(games, badges) { homeListRows(games, badges) }
            val endRoom = if (artBox) listArtLabelEnd(ctx.frame.w, nxPageInset().end.value, smallScreen()).dp else 0.dp
            if (tv) MainListBody(
                names, ctx.parkedSelection, iconsRoom, onSelect, onOpen, onLongPress,
                Modifier.fillMaxSize().padding(bottom = bottom.dp), lit = { selection() in games.indices }, endRoom = endRoom,
            ) else HomeNamesFade(u, { more }) {
                FramedListBody(u, names, ctx.parkedSelection, onSelect, onOpen, onLongPress, lit = { selection() in games.indices }, endRoom = endRoom) { more = it }
            }
        }
    }
}

/**
 * List and Minimal Home's [names], faded out themselves under the top icons and over the hints while [more] lie past
 * them (above, below): Home's rows have no ground there, so a band over the art ([HomeTopFade], [HomeBottomBand]) would
 * end in a line across the picture.
 */
@Composable
internal fun HomeNamesFade(u: HomeUnits, more: () -> Pair<Boolean, Boolean>, names: @Composable () -> Unit) {
    val foot = (u.h - homeViewBottom(u)).dp
    Box(
        Modifier.fillMaxSize().padding(bottom = foot)
            .nxEdgeFades(vertical = true, start = { false }, end = { more().second })
            .nxEdgeFades(vertical = true, start = { more().first }, end = { false }, inset = homeDetailsTop(u).coerceAtLeast(0f).dp)
            // The names' box keeps the hints' room at its foot itself.
            .layout { m, c ->
                val p = m.measure(c.copy(maxHeight = c.maxHeight + foot.roundToPx(), minHeight = 0))
                layout(p.width, c.maxHeight) { p.place(0, 0) }
            },
    ) { names() }
}

@Composable
internal fun FramedListBody(
    u: HomeUnits, names: List<NxRow>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    lit: () -> Boolean = { true }, endRoom: Dp = 0.dp, onPageRows: ((Int) -> Unit)? = null,
    onMore: (Pair<Boolean, Boolean>) -> Unit,
) = MainListBody(
    names, selection, homeUntitledTop(u).dp, onSelect, onOpen, onLongPress,
    Modifier.fillMaxSize().padding(bottom = (u.h - homeViewBottom(u)).dp).liftedBy(homeTopRowRoom(u).dp),
    lit = lit, contentArea = true, onMore = { a, b -> onMore(a to b) }, endRoom = endRoom, onPageRows = onPageRows,
)

@Composable
internal fun FramedListFades(u: HomeUnits, more: Pair<Boolean, Boolean>) {
    if (more.first) HomeTopFade(homeDetailsTop(u), top = homeTopFadeTop(u))
    HomeBottomBand(u, fade = more.second)
}

/** Shared List body for Games, game lists, and Consoles/Collections/Apps tabs. */
@Composable
internal fun FramedListScreen(
    names: List<NxRow>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    modifier: Modifier = Modifier, artBox: Boolean = false, onPageRows: ((Int) -> Unit)? = null, onFrame: (HomeFrame) -> Unit = {},
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        LaunchedEffect(frame, onFrame) { onFrame(frame) }
        val u = remember(frame) { homeUnits(frame) }
        var more by remember { mutableStateOf(false to false) }
        val endRoom = if (artBox) listArtLabelEnd(frame.w, nxPageInset().end.value, smallScreen()).dp else 0.dp
        FramedListBody(u, names, selection, onSelect, onOpen, onLongPress, endRoom = endRoom, onPageRows = onPageRows) { more = it }
        FramedListFades(u, more)
    }
}

/**
 * List and Carousel Home's Pick a game card, filling [modifier]'s box; a tap opens it (Consoles), as Home's. [onLongPress]
 * (passed only while a hidden tab can be offered; null otherwise, so a held press still taps on release) on a long press.
 */
@Composable
internal fun HomePickCard(
    selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, modifier: Modifier,
) {
    val longPress by rememberUpdatedState(onLongPress)
    val select by rememberUpdatedState(onSelect)
    val open by rememberUpdatedState(onOpen)
    val tapOpens by rememberUpdatedState(LocalNxTapOpens.current)
    val sel by rememberUpdatedState(selection)
    BoxWithConstraints(modifier) {
        PickCard(
            lit = selection() == 0, cardH = maxHeight.value,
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
