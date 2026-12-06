package com.nxredux.mobile.ui

import androidx.compose.runtime.getValue
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.NxFittedHints
import com.nxredux.mobile.ui.nx.Hint
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nav_icon_recent
import com.nxredux.mobile.shared.res.nav_icon_search
import com.nxredux.mobile.shared.res.nav_icon_top_screen
import org.jetbrains.compose.resources.painterResource
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.ui.nx.NxTopIcons
import com.nxredux.mobile.ui.nx.launcherTopActions
import com.nxredux.mobile.ui.nx.TopIconAction
import com.nxredux.mobile.ui.nx.LayoutGlyphSpec
import com.nxredux.mobile.ui.nx.LauncherChrome
import com.nxredux.mobile.ui.nx.LocalLauncherChrome
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.LocalFooterMode
import com.nxredux.mobile.ui.nx.mainMenuBodyChrome
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_PULL
import com.nxredux.mobile.ui.nx.HOME_ICONS_CENTRE
import com.nxredux.mobile.ui.nx.HomeCarouselScreen
import com.nxredux.mobile.ui.nx.HomeListScreen
import com.nxredux.mobile.ui.nx.HomeGridScreen
import com.nxredux.mobile.ui.nx.SmallMenuGrid
import com.nxredux.mobile.ui.nx.gridTopGap
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.nx.HomeSheetUi
import com.nxredux.mobile.ui.nx.PinnedToolsSheet
import com.nxredux.mobile.ui.nx.HomeMinimalScreen
import com.nxredux.mobile.ui.nx.MinimalScreen
import com.nxredux.mobile.ui.nx.MinimalSelected
import androidx.compose.ui.zIndex
import com.nxredux.mobile.ui.nx.LocalHasTouchscreen
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.GridTitleLines
import com.nxredux.mobile.ui.nx.homeStripPitch
import com.nxredux.mobile.ui.nx.titledListTop
import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.homeStripLineH
import com.nxredux.mobile.ui.nx.homeStatsHeader
import com.nxredux.mobile.ui.nx.homeFrameHere
import androidx.compose.foundation.layout.BoxWithConstraints
import com.nxredux.mobile.ui.nx.gridTitle
import com.nxredux.mobile.ui.nx.LocalNxTapOpens
import com.nxredux.mobile.ui.nx.NxTapNeverOpens
import com.nxredux.mobile.ui.nx.LocalPortrait
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.inPadOrder
import com.nxredux.mobile.ui.nx.NxPriorityHints
import com.nxredux.mobile.ui.nx.hintBarShowsHints
import com.nxredux.mobile.ui.nx.MenuTabRow
import com.nxredux.mobile.ui.nx.MenuTitleRow
import com.nxredux.mobile.ui.nx.NX_TOP_BAND_REACH
import com.nxredux.mobile.ui.nx.NxBackdrop
import com.nxredux.mobile.ui.nx.NxBackdropStack
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.NxScreenScaffold
import com.nxredux.mobile.ui.nx.NxTileGrid
import com.nxredux.mobile.ui.nx.tabSwipe
import com.nxredux.mobile.ui.nx.pageFixed
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import com.nxredux.mobile.ui.nx.MainListBody
import com.nxredux.mobile.ui.nx.nxTopBandFade
import com.nxredux.mobile.ui.nx.nxHintLabelSize

/**
 * The main menu: the tab row and the current tab in its [style]. The selection-dependent inputs ([selectedIndex],
 * [canNetplay], [tileInfo]) are lambdas read only where they show (the row or list, the caption, the hints, the tab
 * row's over-art look), so a selection change recomposes those and not the whole screen.
 */
@Composable
fun MainMenuScreen(
    screen: Screen.Systems, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onTab: (Int) -> Unit, modifier: Modifier = Modifier,
    onTabSwipe: (Int) -> Unit = {},                 // a List or Minimal page swiped sideways: the next (1) or previous (−1) tab
    onSwipeSelect: ((Int) -> Unit)? = null,         // Minimal's swipe release: moves the highlight only, never the tap's open (default: onSelect)
    onHint: ((NxButton) -> Unit)? = null, onLongPress: ((Int) -> Unit)? = null,
    style: MenuStyle = MenuStyle.LIST,    // the tab's style
    orientation: MenuOrientation = MenuOrientation.HORIZONTAL,   // the tab's orientation (Carousel only: Vertical is the stack)
    onGridLayout: (Int) -> Unit = {},   // a Grid reports its column count
    tileInfo: (Int) -> List<InfoLine> = { emptyList() },   // Grid and Home pins: a row's game's count-only info, in its tile (read lazily per tile)
    layoutKey: Any? = null,               // the tab laid out (its category): a Grid re-reports its columns, a Carousel row snaps, for each
    onHomeLayout: (HomeFrame) -> Unit = {},   // Home reports its body's frame here (its size, portrait type, menu area ratio)
    homeView: HomeView = HomeView(null, 0, 0),   // Home: the stats, the pinned counts, the frame the rows were built for
    raSignedIn: Boolean = false,          // Home: false drops achievement data from Continue and the pinned games
    controllerArt: Boolean = false,       // a List or Carousel Consoles tab: Layouts → Consoles background is Controller
    canSearch: Boolean = false,           // the library has games: the Search icon
    onKidsLock: (() -> Unit)? = null,     // Kids Mode while games are open: the lock icon after Search (the PIN, for a parent)
    onTopScreen: (() -> Unit)? = null,    // there are actions on the apps on the two screens: the floating button that opens them
    canNetplay: () -> Boolean = { false },   // Home: the selected game has Netplay here (Y opens its sheet): its hint beside the tabs
    onTabMenu: (() -> Unit)? = null,      // a long press on the tab row or the single-tab title: the hidden-tab menu
    tabMenu: Boolean = false,             // a hidden tab can be opened from MENU: every row's MENU offers Options, every Home row takes a long press
    minimalOpening: MinimalOpening? = null,   // Minimal: this tab's selected folder being opened: the others fade
    dual: Boolean = false,                // the menu is on two screens: the top one shows a console's or collection's name and count
    onLayout: (() -> Unit)? = null,       // the Layout icon (touchscreens), opening this tab's layout dropdown
    layoutOpen: Boolean = false,          // the dropdown is open: its icon lit
    layoutGlyph: LayoutGlyphSpec? = null, // the tab's layout in use, drawn as the Layout icon
    homeHeld: () -> Boolean = { false },  // Home: the last move was a held key's (Row focus snaps)
    homeGameInfo: (MainRow) -> GameInfo? = { null },   // Home: a game row's play time and achievements, for its facts line
    homeSheet: HomeSheetUi? = null,       // Home: the Pinned tools sheet, open over it
    homeStored: (MainRow) -> StoredGameInfo? = { null },   // Home on a tablet: a game's genre, year and publisher
    homeNow: () -> Long = { 0L },         // Home: the clock, for "last played"
    homeGameLine: (GameEntry) -> List<InfoLine> = { emptyList() },   // List and Minimal Home: a game's line under its console, the Games tab's
) {
    val rows = screen.rows
    val home = screen.category == MenuCategory.HOME   // the Home tab: [HomeListScreen], [HomeGridScreen] (Grid), [HomeCarouselScreen] or [HomeMinimalScreen] by its own style
    val shared = remember(rows) { rows.mapNotNull { (it as? MainRow.System)?.system }.groupingBy { it.displayName }.eachCount().filterValues { it > 1 }.keys }   // rows merge by name (GBA and MGBA are one row): a tag badge only if two rows still share one
    val index = rememberUpdatedState(selectedIndex)
    val selection = remember { { index.value() } }   // the row reads it where it shows (its slide, its items), not here
    // The tabs sit at the bottom, where a hint bar would be, and the main menu has no hint bar: its body is laid out as
    // on a touch-only screen ([mainMenuBodyChrome], touch footer mode): Home's stats header and the Recent and Search
    // icons in the top row's room, no bar and no bar room under it. The tabs always show; Button hints (in effect,
    // [LocalLauncherChrome]) shows or hides the hints beside them.
    val shown = LocalLauncherChrome.current
    val chrome = remember(shown) { mainMenuBodyChrome(shown) }
    // A Minimal tab's selected name as last laid out: where B's morph lands.
    val minimalSelected = remember { MinimalSelected() }
    CompositionLocalProvider(LocalLauncherChrome provides chrome, LocalFooterMode provides FooterMode.BUTTONS) {
    // List, Minimal, Grid and a Carousel stood on end scroll vertically: a sideways swipe moves between the tabs
    // ([tabSwipe]); a horizontal Carousel (Home's always is) keeps it for its own row.
    val swipeable = style == MenuStyle.LIST || style == MenuStyle.MINIMAL || style == MenuStyle.GRID ||
        (style == MenuStyle.CAROUSEL && orientation == MenuOrientation.VERTICAL && !home)
    val pageHeightPx = remember { mutableIntStateOf(0) }   // this page's height: a Carousel's row centres on it, not on its body
    Box(modifier.fillMaxSize().onSizeChanged { pageHeightPx.intValue = it.height }.tabSwipe(swipeable && screen.tabs.size > 1 && screen.menu == null && screen.search == null && screen.layoutMenu == null && homeSheet == null, onTabSwipe)) {
        // The Recent and Search icons at the top get the switcher title's eased top band behind a List's rows, so its
        // reach never dims the first row (Home's other styles draw their own, under the stats header's strip).
        val layoutIcon = onLayout.takeIf { LocalHasTouchscreen.current }
        val touchscreen = LocalHasTouchscreen.current
        // Without a touchscreen only the Kids Parent icon draws: a play window has no other way to the PIN.
        val topIcons = if (touchscreen) launcherTopActions(
            onHint, canSearch, onKidsLock = onKidsLock, onLayout = layoutIcon, layoutOpen = layoutOpen, layoutGlyph = layoutGlyph,
            layoutOnly = topIconsLayoutOnly(smallScreen(), LocalPortrait.current),
        )
            else launcherTopActions(onHint, canSearch = false, recent = false, onKidsLock = onKidsLock)
        val iconsWidth = topIcons.size * MENU_TAB_ROW_HEIGHT.value
        val iconBand = topIcons.isNotEmpty() && !(home && style != MenuStyle.LIST)
        // A Minimal tab's names fade on up to the page's top too ([MinimalScreen]'s fadeAbove), under the same band.
        if (iconBand && (style == MenuStyle.LIST || style == MenuStyle.MINIMAL)) {
            Box(Modifier.fillMaxWidth().height(MENU_TOP_ROW_ROOM + MENU_ICONS_TOP + MENU_ICONS_ROW + NX_TOP_BAND_REACH).pageFixed().nxTopBandFade(LocalNxColors.current.background))
        }
        val labels = remember(screen.tabs) { screen.tabs.map { it.category.label.uppercase() } }   // the tab words in capitals
        // One tab: no tab to switch to, so NX Redux's title stands in the words' place.
        val title = mainMenuTitle(screen)
        // Every page one line under the tab words ([MenuTopRow]): its own top (a title on the icons' line, rows rising
        // under the icons) lands under them unchanged.
        Column(Modifier.fillMaxSize().padding(top = MENU_TOP_ROW_ROOM)) {
            // A Grid or Carousel takes the room of a title row at its body's top through [titleRoom], the same in every setting.
            val titleRoom = MENU_TAB_ROW_HEIGHT
            // One tap opens a console, collection or Tools tab tool; a game (Continue, a pin) and a Home pinned tool
            // take two ([mainRowTakesTwoTaps]).
            val tapOpens = remember(rows) { { i: Int -> !mainRowTakesTwoTaps(rows.getOrNull(i)) } }
            CompositionLocalProvider(LocalNxTapOpens provides tapOpens) {
                val iconsRoom = mainMenuIconsRoom(topIcons.isNotEmpty())
                // A Grid or Carousel body in the scaffold's slot (a Grid's game info is in its tile, a row's under its
                // centre item), down to the scaffold's bar row, empty here (the hints are the tab row's). The scaffold
                // draws no list here, so its index is unused.
                @Composable fun slot(body: @Composable (Modifier) -> Unit) {
                    NxScreenScaffold(
                        rows = emptyList(), selectedIndex = 0,
                        hints = emptyList(), onSelect = onSelect, onOpen = onOpen, modifier = Modifier.weight(1f), onHint = onHint, grid = body,
                    )
                }
                // Home: List, the Grid dashboard or Carousel, by Home's own style (Layouts → Home; never
                // Backdrop, which the arm below names only to stay exhaustive).
                if (home) {
                    when (style) {
                        // Its rows where every List tab's are ([titledListTop]).
                        MenuStyle.LIST -> HomeListScreen(
                            rows, selection, homeView, onSelect, onOpen, onLongPress, onHint, onHomeLayout,
                            Modifier.weight(1f), tabMenu = tabMenu, iconsRoom = iconsRoom, layoutKey = layoutKey,
                            gameLine = homeGameLine, iconsWidth = (iconsWidth.dp - TOP_ICON_INSET).coerceAtLeast(0.dp),
                        )
                        MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> {
                            val carousel = @Composable { m: Modifier ->
                                HomeCarouselScreen(
                                    rows, selection, homeView, homeHeld, onSelect = onSelect, onOpen = onOpen,
                                    onLongPress = onLongPress, onLayout = onHomeLayout, gameInfo = homeGameInfo, signedIn = raSignedIn,
                                    modifier = m, layoutKey = layoutKey, tabMenu = tabMenu, stored = homeStored, now = homeNow,
                                    iconsWidth = (iconsWidth.dp - TOP_ICON_INSET).coerceAtLeast(0.dp),
                                )
                            }
                            // No hint bar on the main pages and no room kept for one: the body runs down to the tab row.
                            NxScreenScaffold(
                                rows = emptyList(), selectedIndex = 0,
                                hints = emptyList(), onSelect = onSelect, onOpen = onOpen, modifier = Modifier.weight(1f), onHint = onHint, grid = carousel,
                                hideHints = true, keepBarRoom = false,
                            )
                        }
                        MenuStyle.MINIMAL -> HomeMinimalScreen(
                            rows, selection, homeView, onSelect, onOpen, onLongPress, onHint,
                            minimalSelected, onHomeLayout, modifier = Modifier.weight(1f).zIndex(-1f),   // its band ends on the tab row's top
                            leaving = minimalOpening != null, iconsRoom = iconsRoom, layoutKey = layoutKey,
                            gameLine = homeGameLine, iconsWidth = (iconsWidth.dp - TOP_ICON_INSET).coerceAtLeast(0.dp),
                        )
                        MenuStyle.GRID -> slot { m ->
                            HomeGridScreen(
                                rows, selection, homeView, homeHeld, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                onLayout = onHomeLayout, gameInfo = homeGameInfo, signedIn = raSignedIn, modifier = m, layoutKey = layoutKey,
                                stored = homeStored, now = homeNow, iconsWidth = (iconsWidth.dp - TOP_ICON_INSET).coerceAtLeast(0.dp),
                            )
                        }
                    }
                    return@CompositionLocalProvider
                }
                // Kids Mode's Apps tab: the tiles screen's big tiles, whatever the style; a tap opens the app at once.
                if (screen.category == MenuCategory.APPS) {
                    val kidTiles = remember(rows) { rows.mapNotNull { r -> (r as? MainRow.Tool)?.row?.let { t -> t.appId?.let { KidsTile(it, t.label) } } } }
                    slot { m ->
                        KidsTileGrid(
                            kidTiles, selection(), { i -> onSelect(i); onOpen(i) }, onGridLayout,
                            m.padding(top = iconsRoom, bottom = iconsRoom),   // as much room under as the icons' row takes over: centred
                        )
                    }
                    return@CompositionLocalProvider
                }
                when (style) {
                    MenuStyle.GRID -> {
                        val tiles = remember(rows) { gridTiles(rows) }
                        val small = smallScreen()
                        slot { m ->
                            BoxWithConstraints(m) {
                                // Home's stats header in the room left of Recent and Search ([homeStatsHeader], two
                                // lines): Consoles and Collections show the selected one's name and count there, Tools
                                // the selected tool's name and place ([GridTitleLines], [gridTabTitleShown]); every tab's tiles start under
                                // it, as Home's page does, whatever it shows.
                                val whole = homeFrameHere(squareIsPortrait = true)   // Home's own frame, so the header lines up
                                // At least twice the icons' centre tall, so the title's two lines centre on the icons.
                                val header = whole?.let { homeStatsHeader(it, GRID_TITLE_LINES, minHeight = 2 * HOME_ICONS_CENTRE) }
                                // A small screen's tabs as the Games tab's Landscape Grid lays its games, Tools' tiles square.
                                if (small) SmallMenuGrid(
                                    tiles, selection, onSelect, onOpen, onLongPress, onGridLayout,
                                    square = screen.category == MenuCategory.TOOLS, layoutKey = layoutKey,
                                ) else NxTileGrid(
                                    tiles, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                    onColumns = onGridLayout, tileInfo = tileInfo, layoutKey = layoutKey,
                                    modifier = Modifier.padding(top = header?.height?.dp ?: iconsRoom),
                                    // Consoles' tiles show their logo alone ([GridTileKind.LOGO]).
                                    consoles = screen.category == MenuCategory.CONSOLES,
                                    // Under the header the rows start on Home's line and rest there, as Home's do ([gridTopGap]).
                                    topGap = gridTopGap(header?.height, screen.category == MenuCategory.TOOLS),
                                    restAtTop = header != null,
                                )
                                // Drawn after the grid, so a scrolled grid's top fade does not cover it.
                                if (whole != null && header != null && gridTabTitleShown(chrome, dual)) {
                                    val inset = nxPageInset()
                                    val titleWidth = (maxWidth - inset.start - inset.end).value - iconsWidth
                                    GridTabTitle(tiles, selection, inset.start.value, header.stripTop, titleWidth, homeStripLineH(whole), homeStripPitch(whole))
                                }
                            }
                        }
                    }
                    // Carousel: Backdrop's frameless row on black (no picture), centred alone with no caption block (a console's
                    // or collection's count is drawn by the row itself). A main menu tab is never Backdrop (a game-list style,
                    // not in [com.nxredux.mobile.settings.MenuStyles.MAIN_MENU_STYLES]); the arm names it only to stay exhaustive.
                    // The tiles are this screen's rows, so a tab switch hands the row a new list and its selection in one
                    // composition: the row snaps instead of sliding. Vertical: the same items stood on end ([NxBackdropStack]).
                    MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> {
                        val tiles = remember(rows, controllerArt, dual) { gridTiles(rows, controllerArt, counts = !dual) }   // the controllers by Layouts → Consoles background
                        // Centred on the page, not the body: the bottom tabs take their room under it only. From the two
                        // heights, which a sliding page keeps, so the row does not drift while it slides.
                        val bodyHeightPx = remember { mutableIntStateOf(0) }
                        // The page less the top row's room twice: the room over the body is not the bottom row's, so it
                        // must not move the row down.
                        val topRoomPx = with(LocalDensity.current) { MENU_TOP_ROW_ROOM.roundToPx() }
                        val shift = mainMenuCarouselShift(pageHeightPx.intValue - 2 * topRoomPx, bodyHeightPx.intValue, LocalDensity.current.density, titleRoom)
                        slot { body ->
                            val m = body.onSizeChanged { bodyHeightPx.intValue = it.height }
                            if (orientation == MenuOrientation.VERTICAL) NxBackdropStack(
                                null, tiles, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = NoCaptionTitle, captionInfo = NoCaptionInfo, modifier = m, layoutKey = layoutKey, titleRoom = titleRoom,
                            ) else NxBackdrop(
                                null, tiles, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = NoCaptionTitle, captionInfo = NoCaptionInfo, modifier = m, layoutKey = layoutKey, titleRoom = titleRoom,
                                centreShift = shift,
                            )
                        }
                    }
                    // Minimal: the names alone, as Minimal Home's without its strip and tags, in the band from under the page's
                    // icons down to the tab row's top (the box's bottom); no title, so they fade on up to the page's top.
                    MenuStyle.MINIMAL -> {
                        val names = remember(rows) { minimalTabRows(rows) }
                        MinimalScreen(
                            names, selection, emptyList(), onSelect, onOpen, onLongPress, onHint, minimalSelected,
                            Modifier.weight(1f).zIndex(-1f), top = iconsRoom.value, fadeAbove = iconsRoom,
                            toBoxBottom = true, layoutKey = layoutKey, leaving = minimalOpening != null, onSwipeSelect = onSwipeSelect,
                        )
                    }
                    // List: the rows fade where more scrolls in.
                    MenuStyle.LIST -> {
                        val listRows = remember(rows, shared) {
                            rows.map { r ->
                                NxRow(mainRowName(r), tag = (r as? MainRow.System)?.system?.takeIf { it.displayName in shared }?.tag)
                            }
                        }
                        // As List Home's ([MainListBody]): the names on the page inset, on the tab row, the selection free
                        // until the second row from an edge. The rows start where Home's and the Games tab's do
                        // ([titledListTop], under the icon row), so they stay put between tabs; the room over them is empty.
                        val frame = HomeFrame(0f, 0f, LocalPortrait.current, textScale = LocalDensity.current.fontScale, stripScale = nxTextScale())
                        val listTop = titledListTop(frame)
                        // No title: the list's box runs to the page's top, as a Minimal tab's names do, its rows resting as far
                        // down as the titled lists' and the rows above them scrolling on up into the title's room (and past
                        // the icons, under their band) before they fade at the top.
                        MainListBody(
                            listRows, selection, (listTop.top + listTop.room).dp,
                            onSelect, onOpen, onLongPress, Modifier.weight(1f),
                            gapRows = listTop.gapRows,
                            riseAbove = listTop.room.dp,
                        )
                    }
                }
            }
            // The hints at the bottom, in the hint bar's place; the tab words are on the top line ([MenuTopRow]).
            val hasTopIcons = topIconsCoverHints(touchscreen, topIcons)
            MenuHintsRow(onHint, showHints = menuRowHintsShown(shown.buttonHints, shown.noBar, screen)) {
                // Contextual actions for the highlighted row first; Recent and Search only without touchscreen top icons.
                val currentRow by remember(rows, selection) { derivedStateOf { rows.getOrNull(selection()) } }
                val netplayNow by remember(canNetplay) { derivedStateOf { canNetplay() } }
                remember(currentRow, screen.category, tabMenu, shown.netplayHint, netplayNow, canSearch, hasTopIcons) {
                    mainMenuHints(currentRow, screen.category, tabMenu, shown.netplayHint && netplayNow, canSearch, hasTopIcons)
                }
            }
        }
        // Recent and Search keep their icons at the top right corner. A List has the
        // eased top band behind them; a Grid keeps their room clear
        // ([mainMenuIconsRoom]) and a Carousel sits below them, so neither has a band dimming its first row's edge (Grid and
        // Carousel Home draw their own, under the stats header's strip).
        MenuTopRow(labels, screen.tab, onTab, title, onTabMenu, topIcons.size)
        NxTopIcons(
            topIcons,
            Modifier.align(Alignment.TopEnd)
                .pageFixed()   // still while the page slides between tabs, as the tab row is
                .padding(top = MENU_ICONS_TOP).height(MENU_ICONS_ROW).padding(end = nxPageInset().end - TOP_ICON_INSET),
            // A List's or Minimal's names run on up under them on the tabs with no title (not Home: its header is there).
            scrim = !home && (style == MenuStyle.LIST || style == MenuStyle.MINIMAL),
        )
        // Over everything, the tab row too: a tap outside it closes it.
        // Its tools take two taps, as the same tools in the strip do: the first selects.
        if (home) homeSheet?.let { CompositionLocalProvider(LocalNxTapOpens provides NxTapNeverOpens) { PinnedToolsSheet(it.tools, it.selected, it.onSelect, it.onOpen, it.onClose) } }
        // Touch only: without a touchscreen the context menu's top-screen actions do it.
        onTopScreen?.takeIf { LocalHasTouchscreen.current }?.let {
            TopScreenButton(it, Modifier.align(Alignment.BottomEnd).pageFixed().padding(end = nxPageInset().end, bottom = MENU_TAB_ROW_HEIGHT + 24.dp))
        }
    }
    }
}

/**
 * A Grid Consoles or Collections tab's header: the selected tile's name over its count ([gridTitle], [GridTitleLines]);
 * nothing for any other tile. Reads [selection] here, so a step recomposes this header, not the tab's page.
 */
@Composable
private fun GridTabTitle(tiles: List<GridTile>, selection: () -> Int, gutter: Float, top: Float, width: Float, lh: Float, pitch: Float) {
    val at = selection()
    val title = gridTitle(tiles.getOrNull(at), placeLabel(at, tiles.size)) ?: return
    Box(Modifier.fillMaxSize().pageFixed()) {
        GridTitleLines(title.name, title.count, title.label, gutter, top, width, lh, pitch)
    }
}

/**
 * The main menu's bottom row, in the hint bar's place: the tabs ([labels], [selected] lit, no underline; a long press
 * [onTabMenu]), or the [title] standing there instead (one tab, a pushed tab). Still while the page slides between tabs;
 * it changes when a swipe commits ([pageFixed]). Its words on the page inset in every layout, as the names and tiles
 * ([nxPageInset]). It takes [MENU_BOTTOM_ROW_ROOM] from the page above ([bottomRowRoom]): the words stay put, every
 * layout's content ends that much nearer them. With Button hints on and buttons to press ([showHints]: the chrome in effect's, not
 * the body's, and no prompt typing on the page: [menuRowHintsShown]), a few of [hints] at the row's right (the main menu has no bar): one upright, two sideways, and only as
 * many as the words leave room for. The main menu's own and the Games tab's ([GameListScreen]'s tabRow). The Games tab
 * ([gamesTab]) offers its list's hints by priority instead ([gamesTabHintCandidates]): up to three, as many as fit.
 */
@Composable
internal fun MenuBottomRow(
    labels: List<String>, selected: Int, onTab: (Int) -> Unit, title: String?, onTabMenu: (() -> Unit)?, onHint: ((NxButton) -> Unit)?,
    showHints: Boolean, modifier: Modifier = Modifier, gamesTab: Boolean = false, hints: @Composable () -> List<Hint> = { emptyList() },
) {
    val longPress = onTabMenu?.let { f -> Modifier.pointerInput(f) { detectTapGestures(onLongPress = { f() }) } } ?: Modifier
    Box(Modifier.bottomRowRoom(MENU_BOTTOM_ROW_ROOM).pageFixed().then(modifier)) {
        val barHints = if (!showHints) null else {
            val all = hints()
            val portrait = LocalPortrait.current
            remember(all, portrait, gamesTab) { if (gamesTab) gamesTabHintCandidates(all) else all.take(if (portrait) 1 else 2).inPadOrder() }
        }
        if (title == null) MenuTabRow(
            labels, selected, onTab, onLongPress = onTabMenu, underline = false, labelSize = nxHintLabelSize(),   // a hint's size, as the game lists' bar in its place
            hints = barHints?.let { h -> { room -> if (gamesTab) NxPriorityHints(h, room, onHint) else NxFittedHints(h, room, onHint) } },
        )
        else MenuTitleRow(title, modifier = longPress, textStart = nxPageInset().start)
    }
}

/**
 * The main menu's and the Games tab's tab words on the top line, on the icons' line ([MENU_TOP_WORDS_TOP]), ending
 * short of the page's [iconCount] icons ([menuTopWordsEnd]): the selected word lit, no underline; a long press offers
 * the hidden tabs ([onTabMenu]). One tab or a pushed tab: its [title] stands there instead. Still while the page slides
 * between tabs ([pageFixed]).
 */
@Composable
internal fun MenuTopRow(
    labels: List<String>, selected: Int, onTab: (Int) -> Unit, title: String?, onTabMenu: (() -> Unit)?, iconCount: Int,
    modifier: Modifier = Modifier,
) {
    val inset = nxPageInset()
    val longPress = onTabMenu?.let { f -> Modifier.pointerInput(f) { detectTapGestures(onLongPress = { f() }) } } ?: Modifier
    Box(
        modifier.pageFixed().fillMaxWidth().padding(top = MENU_TOP_WORDS_TOP).height(MENU_TAB_ROW_HEIGHT)
            .padding(end = menuTopWordsEnd(iconCount, inset.end) - inset.end),
    ) {
        if (title == null) MenuTabRow(labels, selected, onTab, onLongPress = onTabMenu, underline = false, labelSize = nxHintLabelSize())
        else MenuTitleRow(title, modifier = longPress, textStart = inset.start)
    }
}

/**
 * The main menu's and the Games tab's bottom row with the tab words on the top line ([MenuTopRow]): the hints alone, at
 * its right end on the page inset, as many as fit (one upright, two sideways; the Games tab's by priority,
 * [gamesTabHintCandidates]). It takes [MENU_BOTTOM_ROW_ROOM] from the page above, as the row with the words did, so
 * every layout's content ends where it did.
 */
@Composable
internal fun MenuHintsRow(
    onHint: ((NxButton) -> Unit)?, showHints: Boolean, modifier: Modifier = Modifier, gamesTab: Boolean = false,
    hints: @Composable () -> List<Hint>,
) {
    Box(Modifier.bottomRowRoom(MENU_BOTTOM_ROW_ROOM).pageFixed().then(modifier)) {
        if (!showHints) return@Box
        val all = hints()
        val portrait = LocalPortrait.current
        val shown = remember(all, portrait, gamesTab) { if (gamesTab) gamesTabHintCandidates(all) else all.take(if (portrait) 1 else 2).inPadOrder() }
        val inset = nxPageInset()
        BoxWithConstraints(Modifier.fillMaxWidth().height(MENU_TAB_ROW_HEIGHT).padding(start = inset.start, end = inset.end), contentAlignment = Alignment.CenterEnd) {
            if (gamesTab) NxPriorityHints(shown, maxWidth, onHint) else NxFittedHints(shown, maxWidth, onHint)
        }
    }
}

/** How far a tabbed page's body starts below the page's top: the tab words' line ([MenuTopRow]). */
internal val MENU_TOP_ROW_ROOM: Dp = MENU_TAB_ROW_HEIGHT

/** The tab words' row top: the row centred on the icons' line ([HOME_ICONS_CENTRE]). */
internal val MENU_TOP_WORDS_TOP: Dp = HOME_ICONS_CENTRE.dp - MENU_TAB_ROW_HEIGHT / 2

/** The room between the last tab word and the first icon. */
private val MENU_TOP_WORDS_GAP = 12.dp

/** Where the tab words end from the page's right edge: short of [iconCount] icons ([TOP_ICON_INSET] in the inset [insetEnd]), else on the inset. */
internal fun menuTopWordsEnd(iconCount: Int, insetEnd: Dp): Dp =
    if (iconCount <= 0) insetEnd else insetEnd - TOP_ICON_INSET + MENU_TAB_ROW_HEIGHT * iconCount + MENU_TOP_WORDS_GAP

/** The top line keeps the Layout icon alone on a [small] screen or an upright ([portrait]) phone: the tab words take the width. */
internal fun topIconsLayoutOnly(small: Boolean, portrait: Boolean): Boolean = small || portrait

/**
 * Whether the main menu's bottom row ([MenuBottomRow]) shows hints on [page]: Button hints on ([buttonHints]), a bar's
 * buttons to press (not [noBar]), and no typed prompt open on the page ([textEntryOpen]: a search, a rename), whose
 * keyboard docks right under the row; the tab words stay either way. Read from the page's own screen, so the row
 * follows the prompt in the same recomposition that draws it.
 */
internal fun menuRowHintsShown(buttonHints: Boolean, noBar: Boolean, page: Screen): Boolean =
    buttonHints && !noBar && hintBarShowsHints(typing = textEntryOpen(page), always = false)

/** [ground] from clear at the top to solid at the bottom on a smoothstep (zero slope at both ends): List Home's art fade. */
internal fun smoothFadeStops(ground: Color): Array<Pair<Float, Color>> = Array(SMOOTH_FADE_STOPS) { i ->
    val y = i / (SMOOTH_FADE_STOPS - 1f)
    y to ground.copy(alpha = y * y * (3f - 2f * y))   // role: a fade gradient's stops
}

private const val SMOOTH_FADE_STOPS = 20

/**
 * How far a main menu Carousel's row moves down so it centres on its page ([pageHeightPx]) rather than its body
 * ([bodyHeightPx], from the page's top down to the bottom tabs; [density] px per dp): half what the tabs take. At most
 * half the taken-in [titleRoom]: the row is sized without that room, so that much stays free under it. Zero
 * until both are measured.
 */
internal fun mainMenuCarouselShift(pageHeightPx: Int, bodyHeightPx: Int, density: Float, titleRoom: Dp): Dp {
    if (pageHeightPx <= 0 || bodyHeightPx <= 0 || density <= 0f) return 0.dp
    return ((pageHeightPx - bodyHeightPx) / 2f / density).coerceIn(0f, titleRoom.value / 2).dp
}

/** The main menu's rows have no caption block (a console's or collection's count is drawn by the row itself). */
private val NoCaptionTitle: () -> String? = { null }
private val NoCaptionInfo: () -> List<InfoLine> = { emptyList() }

/**
 * The room a main menu page keeps clear at its top for its icons (Recent, Search, …) where they sit there
 * ([topIcons]), so its first row is never under them; none without them.
 */
internal fun mainMenuIconsRoom(topIcons: Boolean): Dp = if (topIcons) MENU_ICONS_TOP + MENU_ICONS_ROW else 0.dp

/** The main menu's top icons sit in a [MENU_ICONS_ROW] row this far below the page's top: their centre 38 dp down on every tab and device. */
internal val MENU_ICONS_TOP = 10.dp
internal val MENU_ICONS_ROW = 56.dp

/**
 * Whether a main menu Grid's header shows the selected console's or collection's name and count: Page title on (it
 * hides what the title row shows) and one screen (on two the top screen shows them). The room stays either way.
 */
internal fun gridTabTitleShown(chrome: LauncherChrome, dual: Boolean): Boolean = chrome.listTitle && !dual

/** What stands where the tab row is: null for the tab row (two tabs or more); a pushed tab's label; else (one tab) the app's name. */
internal fun mainMenuTitle(screen: Screen.Systems): String? = when {
    screen.pushed -> screen.category?.label
    screen.tabs.size < 2 -> APP_NAME
    else -> null
}

/** [mainMenuTitle] for the Games tab's bar ([TabBar]): a pushed tab's label, one tab's app name, else null (the tab row). */
internal fun tabBarTitle(bar: TabBar): String? = when {
    bar.pushed -> bar.categories.getOrNull(bar.index)?.label
    bar.categories.size < 2 -> APP_NAME
    else -> null
}

/** A Minimal tab's names: each row's name alone (a console's, a collection's, a tool's), no tag, count or art. */
internal fun minimalTabRows(rows: List<MainRow>): List<NxRow> = rows.map { NxRow(mainRowName(it)) }

/** A main menu row's name in a List or Minimal tab (Home's own rows are in neither). */
internal fun mainRowName(r: MainRow): String = when (r) {
    is MainRow.Pin -> r.entry.game.shownName
    is MainRow.Shelf -> r.entry.game.shownName
    is MainRow.System -> r.system.displayName
    is MainRow.Collection -> r.name
    is MainRow.Tool -> r.row.label
    is MainRow.PinnedTool -> r.row.label
    is MainRow.Continue, MainRow.PickAGame, MainRow.MonthCard, MainRow.MostPlayedCard, MainRow.AllGames, is MainRow.MoreTools -> homeOnly(r)
}

/** Whether [row] on [category] opens a context menu of its own (matching [ContextMenuController.rowMenu]). */
internal fun mainRowHasMenu(row: MainRow?, category: MenuCategory?): Boolean = when (row) {
    is MainRow.Continue, is MainRow.Pin, is MainRow.Shelf, is MainRow.PinnedTool, is MainRow.Collection -> true
    is MainRow.Tool -> row.row.kind != ToolKind.KIDS_LOCK && category != MenuCategory.APPS
    else -> false
}

/**
 * Whether the top icons already offer Recent and Search, so the bottom row leaves their hints out: only a touchscreen's
 * do, and not a small screen's, whose Layout icon stands there alone. Without a touchscreen the Kids Parent icon can
 * stand there alone.
 */
internal fun topIconsCoverHints(touchscreen: Boolean, topIcons: List<TopIconAction>): Boolean =
    touchscreen && topIcons.any { it.art == Res.drawable.nav_icon_recent || it.art == Res.drawable.nav_icon_search }

/**
 * The main menu's bottom-row hints beside the tabs: contextual actions for the highlighted [row] first (Options when
 * the row or hidden tabs open a menu, Netplay on a Home netplay game), falling back to Recent and Search only when
 * touchscreen top icons aren't already showing them ([hasTopIcons] false).
 */
internal fun mainMenuHints(
    row: MainRow?,
    category: MenuCategory?,
    tabMenu: Boolean,
    netplay: Boolean,
    canSearch: Boolean,
    hasTopIcons: Boolean,
): List<Hint> = buildList {
    if (tabMenu || mainRowHasMenu(row, category)) add(Hint(NxButton.MENU, "Options"))
    if (category == MenuCategory.HOME && netplay) add(Hint(NxButton.Y, "Netplay"))
    if (!hasTopIcons) {
        add(Hint(NxButton.SELECT, "Recent"))
        if (canSearch) add(Hint(NxButton.START, "Search"))
    }
}

/** Whether [row] launches a game (Home's Continue, a pinned game, an Android game's pin too, a shelf game). */
internal fun mainRowLaunchesGame(row: MainRow?): Boolean = row is MainRow.Continue || row is MainRow.Pin || row is MainRow.Shelf

/**
 * Whether [row] takes two taps, a tap to highlight and a tap on the highlighted one to open ([LocalNxTapOpens]): what
 * launches a game ([mainRowLaunchesGame]) and a tool pinned on Home ([MainRow.PinnedTool], only ever on Home). Every
 * other main menu item opens on one tap: a console, a collection, a Tools tab tool ([MainRow.Tool]).
 */
internal fun mainRowTakesTwoTaps(row: MainRow?): Boolean = mainRowLaunchesGame(row) || row is MainRow.PinnedTool || homeSquare(row)

/** Home's stats and library cards and the tools strip's own squares: opened on a second tap, as a pinned tool. */
private fun homeSquare(row: MainRow?): Boolean =
    row == MainRow.MonthCard || row == MainRow.MostPlayedCard || row == MainRow.AllGames || row is MainRow.MoreTools

/** The lines of Home's stats header a main menu Grid's title takes: the name, then the count. */
private const val GRID_TITLE_LINES = 2

/** How much of the bottom tab row's empty top the page above takes: the gap over the tab words, less this. */
private val TAB_ROW_PULL = MENU_TAB_ROW_PULL

/** The room the main menu's bottom row ([MenuBottomRow]) takes from the page above: the row less [TAB_ROW_PULL]. */
internal val MENU_BOTTOM_ROW_ROOM: Dp = MENU_TAB_ROW_HEIGHT - TAB_ROW_PULL

/** Floats over the main menu while there are actions on the apps on the two screens: a tap opens them. */
@Composable
private fun TopScreenButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    Box(
        modifier.size(52.dp).clip(CircleShape).background(colors.main).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(Res.drawable.nav_icon_top_screen), contentDescription = "Top screen",
            modifier = Modifier.size(26.dp), colorFilter = ColorFilter.tint(colors.background),
        )
    }
}
