package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.ui.HomeStrip
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.gameListHeaderHeight

/** List Home's Continue row tag, drawn after the game's name ([MainListBody]), as a shelf game's New or Not started. */
private const val CONTINUE_TAG = "Continue"

/**
 * List Home's rows for Home's [rows] (built in the List order: Continue or Pick a game, the pinned games, the shelves'
 * games, the pinned tools): a game wears why it is on Home as its [NxRow.tag], Continue, New or Not started (a game on
 * Pick up again, a pinned game or a tool, its name alone).
 */
internal fun homeListRows(rows: List<MainRow>): List<NxRow> = rows.mapNotNull { r ->
    when (r) {
        is MainRow.Continue -> NxRow(r.entry.game.shownName, tag = CONTINUE_TAG)
        MainRow.PickAGame -> NxRow(PICK_A_GAME)
        is MainRow.Pin -> NxRow(r.entry.game.shownName)
        is MainRow.Shelf -> NxRow(r.entry.game.shownName, tag = r.tag ?: r.shelf.label.takeIf { r.shelf != HomeShelf.PICK_UP })
        is MainRow.PinnedTool -> NxRow(r.row.label)
        is MainRow.System, is MainRow.Collection, is MainRow.Tool -> null
        MainRow.MonthCard, MainRow.MostPlayedCard, MainRow.AllGames, is MainRow.MoreTools, MainRow.AddTool -> null
    }
}

/** Minimal Home's names for [rows]: [homeListRows] with only Continue's tag kept (the name is all Minimal shows). */
internal fun homeMinimalRows(rows: List<MainRow>): List<NxRow> =
    homeListRows(rows).mapIndexed { i, r -> if (rows[i] is MainRow.Continue) r else r.copy(tag = null) }

/** The room between List Home's header and its first game, in row pitches; a List game list keeps it under its stats line too. */
internal const val HOME_LIST_GAP_ROWS = 0.5f

/**
 * Home in the List style (Layouts → Home layout: List), in the main menu's body (the tab row is below it):
 * the stats strip in a header at the top ([homeStatsHeader], while Home stats shows it) over Home's [rows]
 * ([MainListBody]), which start where every List's do ([titledListTop]) with the strip or without. App draws the
 * selected game's picture behind ([com.nxredux.mobile.ui.menuBackground]).
 * A fresh install's only row, Pick a game, is its card filling the body instead.
 * Navigation lives in AppState: this only draws [selection], and taps go to [onSelect] / [onOpen] as a main menu List's
 * do. A long press on any row calls [onLongPress], on the Pick a game card only when [tabMenu] (a hidden tab to offer
 * from MENU).
 */
@Composable
internal fun HomeListScreen(
    rows: List<MainRow>, selection: () -> Int, strip: HomeStrip?,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onHint: ((NxButton) -> Unit)?,
    modifier: Modifier = Modifier, tabMenu: Boolean = false, iconsWidth: Float = HOME_HEADER_ICONS_ROOM,
) {
    val chrome = LocalLauncherChrome.current
    val portrait = LocalPortrait.current
    // The names and the strip on the page inset, as the tab words.
    val inset = nxPageInset()
    val fontScale = LocalDensity.current.fontScale
    // Only the text scale and the orientation shape the strip; the frame's size is not read.
    val frame = HomeFrame(0f, 0f, portrait = portrait, textScale = fontScale, titleHidden = false, stripScale = nxTextScale())
    // The strip as a header ([homeHeaderFor]), as on Grid and Carousel Home, inside every List's top room
    // ([titledListTop]), which stays the same with no strip.
    val head = homeHeaderFor(frame, strip, chrome)
    val header = head.room.takeIf { strip != null }
    val pick = rows == listOf(MainRow.PickAGame)
    val rowsTop = titledListTop(frame)
    // Pick a game (nothing played, so no strip): the card under the Recent and Search icons' row, spanning the width.
    val topRoom = if (pick) MENU_TAB_ROW_HEIGHT else rowsTop.room.dp
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(topRoom))
            if (pick) {
                // Nothing played yet: the Pick a game card fills the body (the selection is always on it).
                NxScreenScaffold(
                    rows = emptyList(), selectedIndex = 0, hints = emptyList(), onSelect = onSelect, onOpen = onOpen,
                    modifier = Modifier.weight(1f), onHint = onHint, hideHints = true,   // the main menu has no hint bar
                    grid = { m -> HomePickCard(selection, onSelect, onOpen, onLongPress?.takeIf { tabMenu }, portrait, m.padding(start = inset.start, end = inset.end, top = 12.dp, bottom = 12.dp).fillMaxSize()) },
                )
                return@Column
            }
            val names = remember(rows) { homeListRows(rows) }
            // Every List's rows ([titledListTop]); the fade parts them from the strip.
            MainListBody(names, selection, rowsTop.top.dp, onSelect, onOpen, onLongPress, Modifier.weight(1f), gapRows = rowsTop.gapRows)
        }
        HomeStripOverlay(strip, header?.takeIf { head.drawn }, frame, inset, iconsWidth)
    }
}

/**
 * List and Minimal Home's [strip] in the stats [header], over their body on the page [inset], short of the top icons
 * MainMenuScreen draws at its right ([iconsWidth]); still while the page slides between tabs ([pageFixed]).
 */
@Composable
internal fun HomeStripOverlay(strip: HomeStrip?, header: HomeStatsHeader?, frame: HomeFrame, inset: PageInset, iconsWidth: Float = HOME_HEADER_ICONS_ROOM) {
    if (header == null || strip == null) return
    // The layer spans the body: the strip's lines are offset down from the box's top, and one a line tall would cut
    // the second (Most played).
    BoxWithConstraints(Modifier.fillMaxSize().pageFixed()) {
        HomeStripLines(
            strip, header.lines, inset.start.value, header.stripTop,
            width = (maxWidth - inset.start - inset.end).value - iconsWidth, lh = homeStripLineH(frame), pitch = homeStripPitch(frame),
        )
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
