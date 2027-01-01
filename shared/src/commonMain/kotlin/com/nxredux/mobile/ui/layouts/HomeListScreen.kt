package com.nxredux.mobile.ui.layouts

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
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
import com.nxredux.mobile.ui.games.SHOW_OTHERS
import com.nxredux.mobile.ui.games.nxTopBandFade
import com.nxredux.mobile.ui.homeMarks
import com.nxredux.mobile.ui.listArtLabelEnd
import com.nxredux.mobile.ui.smallScreen
import com.nxredux.mobile.ui.theme.LocalNxColors

/** List and Minimal Home's Continue row tag, drawn after the game's name ([MainListBody]), as another game's New or Try this. */
private const val CONTINUE_TAG = "Continue"
/** A pinned tool's tag there, so it reads apart from the games round it. */
private const val TOOL_TAG = "App"

/**
 * List and Minimal Home's rows for [rows] ([com.nxredux.mobile.ui.homeRows]). A game wears why it is on Home as its
 * [NxRow.tag] (a pinned one its own badge, if any) and a tool [TOOL_TAG]; without [badges] only Continue, which has to
 * say that A goes on with it. A favourite keeps its heart either way.
 */
internal fun homeListRows(rows: List<MainRow>, badges: Boolean = true): List<NxRow> = rows.mapNotNull { r ->
    when (r) {
        is MainRow.Continue -> NxRow(r.entry.game.shownName, tag = CONTINUE_TAG, marks = r.entry.homeMarks)
        MainRow.PickAGame -> NxRow(PICK_A_GAME)
        is MainRow.Pin -> NxRow(r.entry.game.shownName, tag = r.entry.game.badge.takeIf { badges }, marks = r.entry.homeMarks)
        is MainRow.Shelf -> NxRow(r.entry.game.shownName, tag = r.shelf.label.takeIf { badges }, marks = r.entry.homeMarks)
        is MainRow.PinnedTool -> NxRow(r.row.label, tag = TOOL_TAG.takeIf { badges })
        MainRow.AllGames -> NxRow(BROWSE_ALL_GAMES)
        MainRow.ShowOthers -> NxRow(SHOW_OTHERS)
        is MainRow.System, is MainRow.Collection, is MainRow.Tool, MainRow.MonthCard, is MainRow.MoreTools -> null
    }
}

@Composable
internal fun HomeListScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onLayout: (HomeFrame) -> Unit, modifier: Modifier = Modifier, tabMenu: Boolean = false, iconsRoom: Dp = 0.dp, layoutKey: Any? = null,
    artBox: Boolean = false,
    badges: Boolean = false,   // each row's word after its name ([com.nxredux.mobile.settings.AppSettings.homeBadges])
) {
    HomePageShell(rows, selection, view, onSelect, onOpen, onLongPress, onLayout, modifier, layoutKey) { ctx ->
        val u = ctx.u
        val tv = ctx.tv
        val games = ctx.items
        var more by remember { mutableStateOf(false to false) }
        val bottom = if (tv) u.h - homeDockTop(u) + HOME_STRIP_MARGIN else u.h - homeViewBottom(u)
        if (tv && iconsRoom > 0.dp) Box(Modifier.offset(y = -homeTopRowRoom(u).dp).fillMaxWidth().height(homeTopRowRoom(u).dp + iconsRoom + NX_TOP_BAND_REACH).nxTopBandFade(LocalNxColors.current.background))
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
 * A List's or Minimal's names faded out themselves, from [top] down the box and at its foot, while [more] lie past them
 * (above, below): a band over the art instead would end in a line across the picture.
 */
internal fun Modifier.namesEdgeFades(more: () -> Pair<Boolean, Boolean>, top: Dp): Modifier =
    nxEdgeFades(vertical = true, start = { false }, end = { more().second })
        .nxEdgeFades(vertical = true, start = { more().first }, end = { false }, inset = top)

/** A List's [names] under [namesEdgeFades], from the top row's foot to the hints. */
@Composable
internal fun HomeNamesFade(u: HomeUnits, more: () -> Pair<Boolean, Boolean>, names: @Composable () -> Unit) {
    val foot = (u.h - homeViewBottom(u)).dp
    Box(
        Modifier.fillMaxSize().padding(bottom = foot)
            .namesEdgeFades(more, top = homeDetailsTop(u).coerceAtLeast(0f).dp)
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

/** Shared List body for Games, game lists, and Consoles/Collections/Apps tabs. */
@Composable
internal fun FramedListScreen(
    names: List<NxRow>, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    modifier: Modifier = Modifier, artBox: Boolean = false, onPageRows: ((Int) -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        val u = remember(frame) { homeUnits(frame) }
        var more by remember { mutableStateOf(false to false) }
        val endRoom = if (artBox) listArtLabelEnd(frame.w, nxPageInset().end.value, smallScreen()).dp else 0.dp
        CarouselVignettes(u)
        HomeNamesFade(u, { more }) {
            FramedListBody(u, names, selection, onSelect, onOpen, onLongPress, endRoom = endRoom, onPageRows = onPageRows) { more = it }
        }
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
