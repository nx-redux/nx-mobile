package com.nxredux.mobile.ui

import androidx.compose.runtime.getValue
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.NxFittedHints
import com.nxredux.mobile.ui.nx.Hint
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.nxredux.mobile.shared.res.nav_icon_top_screen
import org.jetbrains.compose.resources.painterResource
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.ui.nx.NxTopIcons
import com.nxredux.mobile.ui.nx.nxListTopCut
import com.nxredux.mobile.ui.nx.rememberNxListTopCut
import com.nxredux.mobile.ui.nx.launcherTopActions
import com.nxredux.mobile.ui.nx.TopIconAction
import com.nxredux.mobile.ui.nx.LayoutGlyphSpec
import com.nxredux.mobile.ui.nx.LocalLauncherChrome
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.LocalFooterMode
import com.nxredux.mobile.ui.nx.mainMenuBodyChrome
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.HomeCarouselScreen
import com.nxredux.mobile.ui.nx.HomeListScreen
import com.nxredux.mobile.ui.nx.HomeScreen
import com.nxredux.mobile.ui.nx.HomeMinimalScreen
import com.nxredux.mobile.ui.nx.MinimalScreen
import com.nxredux.mobile.ui.nx.MinimalSelected
import androidx.compose.ui.zIndex
import com.nxredux.mobile.ui.nx.LocalHasTouchscreen
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.GridTitleLines
import com.nxredux.mobile.ui.nx.homeStripPitch
import com.nxredux.mobile.ui.nx.homeStripLineH
import com.nxredux.mobile.ui.nx.homeStatsHeader
import com.nxredux.mobile.ui.nx.homeFrameHere
import androidx.compose.foundation.layout.BoxWithConstraints
import com.nxredux.mobile.ui.nx.gridTitle
import com.nxredux.mobile.ui.nx.LocalNxTapOpens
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
import com.nxredux.mobile.ui.nx.PrefetchPads
import com.nxredux.mobile.ui.nx.consolePad
import com.nxredux.mobile.ui.nx.tabSwipe
import com.nxredux.mobile.ui.nx.pageFixed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.SideEffect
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
    rowInfo: (Int) -> List<InfoLine> = { emptyList() },   // Carousel Home: any row's full info by index
    style: MenuStyle = MenuStyle.LIST,    // the tab's style
    orientation: MenuOrientation = MenuOrientation.HORIZONTAL,   // the tab's orientation (Carousel only: Vertical is the stack)
    onGridLayout: (Int) -> Unit = {},   // a Grid reports its column count
    tileInfo: (Int) -> List<InfoLine> = { emptyList() },   // Grid and Home pins: a row's game's count-only info, in its tile (read lazily per tile)
    layoutKey: Any? = null,               // the tab laid out (its category): a Grid re-reports its columns, a Carousel row snaps, for each
    onHomeLayout: (HomeFrame) -> Unit = {},   // Home reports its body's frame here (its size, portrait type, menu area ratio)
    homeView: HomeView = HomeView(null, 1, 0, 0),   // Home: the strip, the top section's size, the pinned counts
    continueInfo: () -> List<InfoLine> = { emptyList() },   // Home: Continue's game info (full)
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
) {
    val rows = screen.rows
    val home = screen.category == MenuCategory.HOME   // the Home tab: [HomeListScreen], [HomeScreen] (Grid), [HomeCarouselScreen] or [HomeMinimalScreen] by its own style
    val shared = remember(rows) { rows.mapNotNull { (it as? MainRow.System)?.system }.groupingBy { it.displayName }.eachCount().filterValues { it > 1 }.keys }   // rows merge by name (GBA and MGBA are one row): a tag badge only if two rows still share one
    val index = rememberUpdatedState(selectedIndex)
    val selection = remember { { index.value() } }   // the row reads it where it shows (its slide, its items), not here
    // The tabs sit at the bottom, where a hint bar would be, and the main menu has no hint bar: its body is laid out as
    // on a touch-only screen with the page title hidden ([mainMenuBodyChrome], touch footer mode): Home's stats header
    // and the Recent and Search icons in the top row's room, no bar and no bar room under it. Layouts → Page title
    // (in effect, [LocalLauncherChrome]) shows or hides the bottom tabs; L1 / R1 switch tabs either way.
    val shown = LocalLauncherChrome.current
    val chrome = remember(shown) { mainMenuBodyChrome(shown) }
    // Consoles with their controllers (a List or Carousel by Layouts → Consoles background): every pad
    // decoded ahead, off the main thread, nearest the selection first, so stepping through the consoles never decodes one inside a frame.
    if (!home && style != MenuStyle.GRID && style != MenuStyle.MINIMAL && controllerArt) {
        val pads = remember(rows) { rows.map { r -> (r as? MainRow.System)?.systems?.firstNotNullOfOrNull { consolePad(it.tag) }?.res } }
        PrefetchPads(pads, selection)
    }
    // A Minimal tab's selected name as last laid out: where B's morph lands.
    val minimalSelected = remember { MinimalSelected() }
    CompositionLocalProvider(LocalLauncherChrome provides chrome, LocalFooterMode provides FooterMode.BUTTONS) {
    // List, Minimal, Grid and a Carousel stood on end scroll vertically: a sideways swipe moves between the tabs
    // ([tabSwipe]); a horizontal Carousel (Home's always is) keeps it for its own row.
    val swipeable = style == MenuStyle.LIST || style == MenuStyle.MINIMAL || style == MenuStyle.GRID ||
        (style == MenuStyle.CAROUSEL && orientation == MenuOrientation.VERTICAL && !home)
    val pageHeightPx = remember { mutableIntStateOf(0) }   // this page's height: a Carousel's row centres on it, not on its body
    val tabRowPx = remember { mutableIntStateOf(0) }   // the tab row's height as laid out (0: hidden): List Home's art ends on its top
    Box(modifier.fillMaxSize().onSizeChanged { pageHeightPx.intValue = it.height }.tabSwipe(swipeable && screen.tabs.size > 1 && screen.menu == null && screen.search == null && screen.layoutMenu == null, onTabSwipe)) {
        // Behind the tab row, over the backdrop App draws: the switcher title's eased top band, so the dim labels read over
        // bright art. It reaches [NX_TOP_BAND_REACH] past the row, over the list's top (the rows draw on top of it).
        // List Home draws the selected game's picture behind the page (App's MenuBackground.Picture), as a game list does,
        // so it has the band too ([mainMenuTopBand]). Grid Home continues it over its own page, and only while that page
        // is scrolled ([HomeScreen]); Carousel Home has no picture. With the tab row hidden, the Recent and Search icons
        // still get the band: here, behind a List's rows as the tab row's is, so its reach never dims the first row; over
        // the other styles' pages (below).
        val layoutIcon = onLayout.takeIf { LocalHasTouchscreen.current }
        val touchscreen = LocalHasTouchscreen.current
        // Without a touchscreen only the Kids Parent icon draws: a play window has no other way to the PIN.
        val topIcons = if (chrome.tabRow) emptyList()
            else if (touchscreen) launcherTopActions(onHint, canSearch, onKidsLock = onKidsLock, onLayout = layoutIcon, layoutOpen = layoutOpen, layoutGlyph = layoutGlyph)
            else launcherTopActions(onHint, canSearch = false, recent = false, onKidsLock = onKidsLock)
        val iconsWidth = topIcons.size * MENU_TAB_ROW_HEIGHT.value
        val topCut = rememberNxListTopCut()
        val iconBand = topIcons.isNotEmpty() && !(home && style != MenuStyle.LIST)
        if (mainMenuTopBand(home, style, chrome.tabRow) || iconBand && style == MenuStyle.LIST) {
            Box(Modifier.fillMaxWidth().height(MENU_TAB_ROW_HEIGHT + NX_TOP_BAND_REACH).pageFixed().nxTopBandFade(LocalNxColors.current.background))
        }
        // List Home's art fades out into the tab row: from clear [NX_TOP_BAND_REACH] above the row's top to the ground at
        // its middle, on a smoothstep (no edge at either end), the ground under the words. Behind the rows, as the top
        // band is.
        if (home && style == MenuStyle.LIST) {
            val ground = LocalNxColors.current.background
            val half = with(LocalDensity.current) { (tabRowPx.intValue / 2).toDp() }
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().pageFixed()) {
                Box(Modifier.fillMaxWidth().height(NX_TOP_BAND_REACH + half).background(Brush.verticalGradient(*smoothFadeStops(ground))))
                Box(Modifier.fillMaxWidth().height(half).background(ground))
            }
        }
        Column(Modifier.fillMaxSize()) {
            val labels = remember(screen.tabs) { screen.tabs.map { it.category.label.uppercase() } }   // the bottom tabs in capitals
            // Hidden: L1 / R1 still switch tabs, and the page takes the row's room (a Grid or Carousel through
            // [titleRoom]).
            // One tab: no tab to switch to, so NX Redux's title stands in the row's place (same height: the page below keeps its place).
            val title = mainMenuTitle(screen)
            val titleRoom = if (chrome.tabRow) 0.dp else MENU_TAB_ROW_HEIGHT
            // One tap opens a console, collection or Tools tab tool; a game (Continue, a pin) and a Home pinned tool
            // take two ([mainRowTakesTwoTaps]).
            val tapOpens = remember(rows) { { i: Int -> !mainRowTakesTwoTaps(rows.getOrNull(i)) } }
            CompositionLocalProvider(LocalNxTapOpens provides tapOpens) {
                val topRoom = topIconsRoom(chrome.tabRow, topIcons.isNotEmpty())
                // A Grid or Carousel body in the scaffold's slot: no info band (a Grid's game info is in its tile, a
                // row's under its centre item), so it runs from the tab row down to the hint bar. The scaffold draws no list
                // here, so its index is unused.
                // [keepBarRoom] false (a Carousel): Button hints hidden, the body runs down to the bottom too, so the row
                // centres between what shows above and below it, as a hidden page title gives it the title's room.
                @Composable fun slot(keepBarRoom: Boolean = true, body: @Composable (Modifier) -> Unit) {
                    NxScreenScaffold(
                        rows = emptyList(), selectedIndex = 0,
                        hints = emptyList(), onSelect = onSelect, onOpen = onOpen, modifier = Modifier.weight(1f), onHint = onHint, grid = body,
                        hideHints = chrome.emptyBarRoom, keepBarRoom = keepBarRoom,
                    )
                }
                // Home: List, the Grid dashboard or Carousel, by Home's own style (Layouts → Home; never
                // Backdrop, which the arm below names only to stay exhaustive).
                if (home) {
                    when (style) {
                        // Its rows level with Recent and Search (tab row hidden) stop short of them, as a List tab's.
                        MenuStyle.LIST -> HomeListScreen(
                            rows, selection, homeView.strip, onSelect, onOpen, onLongPress, onHint,
                            Modifier.weight(1f), tabMenu = tabMenu, iconsRoom = topRoom.pad, iconsWidth = iconsWidth,
                            bottomRows = mainMenuListBottomRows(shown.tabRow),
                        )
                        MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> {
                            val carousel = @Composable { m: Modifier ->
                                HomeCarouselScreen(
                                    rows, selection, homeView.strip, captionInfo = rowInfo, onSelect = onSelect, onOpen = onOpen,
                                    onLongPress = onLongPress, onLayout = onHomeLayout, modifier = m, layoutKey = layoutKey,
                                    known = homeView.frame != null, tabMenu = tabMenu, iconsWidth = iconsWidth,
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
                            rows, selection, homeView.strip, onSelect, onOpen, onLongPress, onHint,
                            minimalSelected, modifier = Modifier.weight(1f).zIndex(-1f),   // its band ends on the tab row's top
                            leaving = minimalOpening != null, iconsRoom = topRoom.pad, iconsWidth = iconsWidth,
                        )
                        MenuStyle.GRID -> slot { m ->
                            HomeScreen(
                                rows, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress, onLayout = onHomeLayout, view = homeView,
                                continueInfo = continueInfo(), pinInfo = tileInfo, signedIn = raSignedIn, modifier = m, layoutKey = layoutKey, tabMenu = tabMenu,
                                iconsWidth = iconsWidth,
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
                            m.padding(top = topRoom.pad, bottom = topRoom.pad),   // as much room under as the icons' row takes over: centred
                        )
                    }
                    return@CompositionLocalProvider
                }
                when (style) {
                    MenuStyle.GRID -> {
                        val tiles = remember(rows) { gridTiles(rows) }
                        slot { m ->
                            BoxWithConstraints(m) {
                                // Home's stats header in the room left of Recent and Search ([homeStatsHeader], two
                                // lines): Consoles and Collections show the selected one's name and count there
                                // ([GridTitleLines]), Tools and a menu on two screens (the top one shows them) nothing;
                                // every tab's tiles start under it, as Home's page does.
                                val whole = homeFrameHere(squareIsPortrait = true)   // Home's own frame, so the header lines up
                                val header = whole?.let { homeStatsHeader(it, GRID_TITLE_LINES) }
                                if (whole != null && header != null && !dual) {
                                    val inset = nxPageInset()
                                    val titleWidth = (maxWidth - inset.start - inset.end).value - iconsWidth
                                    GridTabTitle(tiles, selection, inset.start.value, header.stripTop, titleWidth, homeStripLineH(whole), homeStripPitch(whole))
                                }
                                NxTileGrid(
                                    tiles, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                    onColumns = onGridLayout, tileInfo = tileInfo, layoutKey = layoutKey,
                                    modifier = Modifier.padding(top = header?.height?.dp ?: topRoom.pad),
                                    // Consoles' tiles show their logo alone ([GridTileKind.LOGO]).
                                    consoles = screen.category == MenuCategory.CONSOLES,
                                    topGap = screen.category != MenuCategory.TOOLS,   // nothing above Tools' tiles but the icons' row
                                )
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
                        val shift = mainMenuCarouselShift(pageHeightPx.intValue, bodyHeightPx.intValue, LocalDensity.current.density, titleRoom)
                        slot(keepBarRoom = false) { body ->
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
                    // icons (tab row hidden) down to the tab row's top (the box's bottom).
                    MenuStyle.MINIMAL -> {
                        val names = remember(rows) { minimalTabRows(rows) }
                        MinimalScreen(
                            names, selection, emptyList(), onSelect, onOpen, onLongPress, onHint, minimalSelected,
                            Modifier.weight(1f).zIndex(-1f), top = topRoom.pad.value,
                            hideHints = chrome.emptyBarRoom, toBoxBottom = true, layoutKey = layoutKey, leaving = minimalOpening != null, onSwipeSelect = onSwipeSelect,
                        )
                    }
                    // List: the rows fade where more scrolls in.
                    MenuStyle.LIST -> {
                        val listRows = remember(rows, shared) {
                            rows.map { r ->
                                NxRow(mainRowName(r), tag = (r as? MainRow.System)?.system?.takeIf { it.displayName in shared }?.tag)
                            }
                        }
                        // As List Home's ([MainListBody]): the names on the page inset, the list under the icon row and on
                        // the tab row, the selection free until the second row from an edge.
                        MainListBody(
                            listRows, selection, topRoom.pad,
                            onSelect, onOpen, onLongPress, Modifier.weight(1f),
                            bottomRows = mainMenuListBottomRows(shown.tabRow),   // the tab row hidden: half a row off the bottom edge
                        )
                    }
                }
            }
            if (!shown.tabRow) SideEffect { tabRowPx.intValue = 0 }
            // The tabs at the bottom, in the hint bar's place: the selected word lit, no underline. A long press offers the
            // hidden tabs. One tab or a pushed tab: its title stands there instead.
            if (shown.tabRow) {
                val hasTopIcons = topIconsCoverHints(touchscreen, topIcons)
                MenuBottomRow(
                    labels, screen.tab, onTab, title, onTabMenu, onHint, showHints = menuRowHintsShown(shown.buttonHints, shown.noBar, screen),
                    modifier = Modifier.onSizeChanged { tabRowPx.intValue = it.height },
                ) {
                    // Contextual actions for the highlighted row first; Recent and Search only without touchscreen top icons.
                    val currentRow by remember(rows, selection) { derivedStateOf { rows.getOrNull(selection()) } }
                    val netplayNow by remember(canNetplay) { derivedStateOf { canNetplay() } }
                    remember(currentRow, screen.category, tabMenu, shown.netplayHint, netplayNow, canSearch, hasTopIcons) {
                        mainMenuHints(currentRow, screen.category, tabMenu, shown.netplayHint && netplayNow, canSearch, hasTopIcons)
                    }
                }
            }
        }
        // Recent and Search keep their icons at the top right corner. A List has the
        // tab row's eased band behind them (its rows scroll under them); a Grid keeps their room clear
        // ([topIconsRoom]) and a Carousel sits below them, so neither has a band dimming its first row's edge (Grid and
        // Carousel Home draw their own, under the stats header's strip).
        if (!chrome.tabRow) {
            NxTopIcons(
                topIcons,
                Modifier.align(Alignment.TopEnd)
                    .pageFixed()   // still while the page slides between tabs, as the tab row is
                    .height(MENU_TAB_ROW_HEIGHT).padding(end = nxPageInset().end - TOP_ICON_INSET)
                    .nxListTopCut(topCut),
            )
        }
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
    val title = gridTitle(tiles.getOrNull(selection())) ?: return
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

/** The room a main menu tab's List keeps under its last row while the tab row is hidden, in row pitches (as List Home's). */
internal const val MENU_LIST_BOTTOM_ROWS = 0.5f

/** The room a main menu List (Home's or another tab's) keeps under its last row, in row pitches: none over the [tabRow]. */
internal fun mainMenuListBottomRows(tabRow: Boolean): Float = if (tabRow) 0f else MENU_LIST_BOTTOM_ROWS

/**
 * How far a main menu Carousel's row moves down so it centres on its page ([pageHeightPx]) rather than its body
 * ([bodyHeightPx], from the page's top down to the bottom tabs; [density] px per dp): half what the tabs take. At most
 * half the hidden title's [titleRoom]: the row is sized without that room, so that much stays free under it. Zero
 * until both are measured.
 */
internal fun mainMenuCarouselShift(pageHeightPx: Int, bodyHeightPx: Int, density: Float, titleRoom: Dp): Dp {
    if (pageHeightPx <= 0 || bodyHeightPx <= 0 || density <= 0f) return 0.dp
    return ((pageHeightPx - bodyHeightPx) / 2f / density).coerceIn(0f, titleRoom.value / 2).dp
}

/** The main menu's rows have no caption block (a console's or collection's count is drawn by the row itself). */
private val NoCaptionTitle: () -> String? = { null }
private val NoCaptionInfo: () -> List<InfoLine> = { emptyList() }

/** A page's top under a hidden title row: [pad] kept clear above its body, [titleRoom] its body takes from the row ([NxTileGrid]). */
internal data class TopIconsRoom(val pad: Dp, val titleRoom: Dp)

/**
 * A page's top (a main menu tab's Grid, any game list): under the title row ([tabRow]) nothing to keep; the row hidden,
 * the body takes its room, unless the page's icons (Recent, Search, …) sit there ([topIcons]), where it keeps the row's
 * room clear so its first row is never under them.
 */
internal fun topIconsRoom(tabRow: Boolean, topIcons: Boolean): TopIconsRoom = when {
    tabRow -> TopIconsRoom(0.dp, 0.dp)
    topIcons -> TopIconsRoom(MENU_TAB_ROW_HEIGHT, 0.dp)
    else -> TopIconsRoom(0.dp, MENU_TAB_ROW_HEIGHT)
}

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

/**
 * Whether the main menu draws the eased top band behind its tab row ([tabRow] shown): on every tab but Home, and on Home
 * in the List style ([style] Home's), whose page is drawn over the selected game's picture. Grid Home draws its own while
 * its page is scrolled; Carousel Home has no picture behind it. Minimal, on any tab, has none: its names stop at the
 * band's edges, faded to nothing before the tab row.
 */
internal fun mainMenuTopBand(home: Boolean, style: MenuStyle, tabRow: Boolean): Boolean =
    tabRow && (style == MenuStyle.LIST || !home && style != MenuStyle.MINIMAL)

/** A Minimal tab's names: each row's name alone (a console's, a collection's, a tool's), no tag, count or art. */
internal fun minimalTabRows(rows: List<MainRow>): List<NxRow> = rows.map { NxRow(mainRowName(it)) }

/** A main menu row's name in a List or Minimal tab (Home's own rows are in neither). */
private fun mainRowName(r: MainRow): String = when (r) {
    is MainRow.Pin -> r.entry.game.shownName
    is MainRow.Shelf -> r.entry.game.shownName
    is MainRow.System -> r.system.displayName
    is MainRow.Collection -> r.name
    is MainRow.Tool -> r.row.label
    is MainRow.PinnedTool -> r.row.label
    is MainRow.Continue, MainRow.PickAGame -> homeOnly(r)
}

/** Whether [row] on [category] opens a context menu of its own (matching [ContextMenuController.rowMenu]). */
internal fun mainRowHasMenu(row: MainRow?, category: MenuCategory?): Boolean = when (row) {
    is MainRow.Continue, is MainRow.Pin, is MainRow.Shelf, is MainRow.PinnedTool, is MainRow.Collection -> true
    is MainRow.Tool -> row.row.kind != ToolKind.KIDS_LOCK && category != MenuCategory.APPS
    else -> false
}

/**
 * Whether the top icons already offer Recent and Search, so the bottom row leaves their hints out: only a touchscreen's
 * do. Without one the Kids Parent icon can stand there alone.
 */
internal fun topIconsCoverHints(touchscreen: Boolean, topIcons: List<TopIconAction>): Boolean = touchscreen && topIcons.isNotEmpty()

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
internal fun mainRowTakesTwoTaps(row: MainRow?): Boolean = mainRowLaunchesGame(row) || row is MainRow.PinnedTool

/** The lines of Home's stats header a main menu Grid's title takes: the name, then the count. */
private const val GRID_TITLE_LINES = 2

/** How much of the bottom tab row's empty top the page above takes: the gap over the tab words, less this. */
private val TAB_ROW_PULL = 8.dp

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
