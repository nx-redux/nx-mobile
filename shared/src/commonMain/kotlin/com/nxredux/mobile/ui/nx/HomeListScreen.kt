package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.gestures.detectTapGestures
import kotlin.math.max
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
    }
}

/** The room between List Home's header and its first game, in row pitches; a List game list keeps it under its stats line too. */
internal const val HOME_LIST_GAP_ROWS = 0.5f

/**
 * Home in the List style (Layouts → Home layout: List), in the main menu's body (the tab row, when shown, is below it):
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
    bottomRoom: Dp = 0.dp,   // kept empty under the body ([com.nxredux.mobile.ui.mainMenuListBottomRoom])
) {
    val chrome = LocalLauncherChrome.current
    val portrait = LocalPortrait.current
    // The names and the strip on the page inset, as the tab words.
    val inset = nxPageInset()
    val shownStrip = strip?.takeIf { chrome.homeStats }   // Layouts → Home stats hides it
    val fontScale = LocalDensity.current.fontScale
    // Only the text scale and the orientation (the underline) shape the strip; the frame's size is not read.
    val frame = HomeFrame(0f, 0f, portrait = portrait, textScale = fontScale, titleHidden = false, stripScale = nxTextScale())
    val stripLines = if (shownStrip?.most != null) 2 else 1
    // The strip as a header ([homeStatsHeader]), as on Grid and Carousel Home, inside every List's top room
    // ([titledListTop]), which stays the same with no strip.
    val header = if (shownStrip != null) homeStatsHeader(frame.copy(titleHidden = true), stripLines) else null
    val pick = rows == listOf(MainRow.PickAGame)
    val rowsTop = titledListTop(frame)
    val topRoom = if (pick) homePickTopRoom(header?.height?.dp) else rowsTop.room.dp
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(topRoom))
            if (pick) {
                // Nothing played yet: the Pick a game card fills the body (the selection is always on it).
                NxScreenScaffold(
                    rows = emptyList(), selectedIndex = 0, hints = emptyList(), onSelect = onSelect, onOpen = onOpen,
                    modifier = Modifier.weight(1f), onHint = onHint, hideHints = chrome.emptyBarRoom || chrome.noBar,
                    grid = { m -> HomePickCard(selection, onSelect, onOpen, onLongPress?.takeIf { tabMenu }, portrait, m.padding(start = inset.start, end = inset.end, top = 12.dp, bottom = 12.dp).fillMaxSize()) },
                )
                return@Column
            }
            val names = remember(rows) { homeListRows(rows) }
            // Every List's rows ([titledListTop]); the fade parts them from the strip.
            MainListBody(names, selection, rowsTop.top.dp, onSelect, onOpen, onLongPress, Modifier.weight(1f), gapRows = rowsTop.gapRows)
            Spacer(Modifier.height(bottomRoom))
        }
        HomeStripOverlay(shownStrip, pageStrip = null, header, stripLines, inkTop = 0f, capTop = 0f, frame, inset, iconsWidth)
    }
}

/**
 * List and Minimal Home's strip over their body, on the page [inset]: [strip] in the stats [header], short of the top
 * icons MainMenuScreen draws at its right ([iconsWidth]), or (Minimal only) [pageStrip] in the page under a tab row,
 * its text's top at [inkTop] ([capTop] under its lines' top).
 */
@Composable
internal fun HomeStripOverlay(
    strip: HomeStrip?, pageStrip: HomeStrip?, header: HomeStatsHeader?, stripLines: Int, inkTop: Float, capTop: Float,
    frame: HomeFrame, inset: PageInset, iconsWidth: Float = HOME_HEADER_ICONS_ROOM,
) {
    // Still while the page slides between tabs, as the tab row and the icons are ([pageFixed]). The layer spans the
    // body: the strip's lines are offset down from the box's top, and one a line tall would cut the second (Most played).
    if (pageStrip != null) {
        BoxWithConstraints(Modifier.fillMaxSize().pageFixed()) {
            HomeStripLines(
                pageStrip, stripLines, inset.start.value, inkTop - capTop,
                width = (maxWidth - inset.start - inset.end).value, lh = homeStripLineH(frame), pitch = homeStripPitch(frame),
            )
        }
    }
    if (header != null && strip != null) {
        BoxWithConstraints(Modifier.fillMaxSize().pageFixed()) {
            HomeStripLines(
                strip, stripLines, inset.start.value, header.stripTop,
                width = (maxWidth - inset.start - inset.end).value - iconsWidth, lh = homeStripLineH(frame), pitch = homeStripPitch(frame),
            )
        }
    }
}

/** List Home's least gap from the tab underline to the strip's text and from the text to the first row's pill. */
private const val HOME_LIST_STRIP_MIN_GAP = 12f

/**
 * List Home's strip text's top, dp from the body's top: centred between the tab underline [above] dp over the
 * body's top and the first row's pill top [firstPill] (as the list reports it; null before, the least gap
 * [HOME_LIST_STRIP_MIN_GAP] then), the text [inkH] tall, so the room above it equals the room below.
 */
internal fun homeListStripInkTop(above: Float, inkH: Float, firstPill: Float?): Float =
    if (firstPill == null) HOME_LIST_STRIP_MIN_GAP - above
    else -above + max(HOME_LIST_STRIP_MIN_GAP, (firstPill + above - inkH) / 2)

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

/**
 * The room List Home keeps above its Pick a game card: the stats [header]'s, or with none the Recent and Search icons'
 * row's, as the card spans the width under them.
 */
internal fun homePickTopRoom(header: Dp?): Dp = header ?: MENU_TAB_ROW_HEIGHT
