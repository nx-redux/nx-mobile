package com.nxredux.mobile.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.nxredux.mobile.ui.nx.LocalRowEdges
import com.nxredux.mobile.ui.nx.rowGroundAlpha
import com.nxredux.mobile.ui.nx.CarouselGrounds
import com.nxredux.mobile.ui.nx.homeUnits
import com.nxredux.mobile.ui.nx.carouselBox
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.nx.TabGridScreen
import com.nxredux.mobile.ui.nx.TabListScreen
import com.nxredux.mobile.ui.nx.TabMinimalScreen
import com.nxredux.mobile.ui.nx.LocalControllerConnected
import com.nxredux.mobile.ui.nx.LocalInSkin
import com.nxredux.mobile.ui.nx.FRAMED_SCREEN_EDGE
import com.nxredux.mobile.ui.nx.SCREEN_EDGE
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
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
import com.nxredux.mobile.ui.nx.NxOverlayExit
import com.nxredux.mobile.ui.nx.launcherTopActions
import com.nxredux.mobile.ui.nx.TopIconAction
import com.nxredux.mobile.ui.nx.LayoutGlyphSpec
import com.nxredux.mobile.ui.nx.LauncherChrome
import com.nxredux.mobile.ui.nx.TitleShown
import com.nxredux.mobile.ui.nx.LocalLauncherChrome
import com.nxredux.mobile.ui.nx.LocalTopRow
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.LocalFooterMode
import com.nxredux.mobile.ui.nx.mainMenuBodyChrome
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.HOME_ICONS_CENTRE
import com.nxredux.mobile.ui.nx.HomeCarouselScreen
import com.nxredux.mobile.ui.nx.HomeListScreen
import com.nxredux.mobile.ui.nx.HomeGridScreen
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.nx.HomeSheetUi
import com.nxredux.mobile.ui.nx.PinnedToolsSheet
import com.nxredux.mobile.ui.nx.HomeMinimalScreen
import com.nxredux.mobile.ui.nx.MinimalSelected
import androidx.compose.ui.zIndex
import com.nxredux.mobile.ui.nx.LocalHasTouchscreen
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalBottomHints
import com.nxredux.mobile.ui.nx.homeFrameHere
import androidx.compose.foundation.layout.BoxWithConstraints
import com.nxredux.mobile.ui.nx.LocalNxTapOpens
import com.nxredux.mobile.ui.nx.NxTapNeverOpens
import com.nxredux.mobile.ui.nx.LocalPortrait
import com.nxredux.mobile.ui.nx.LocalWindowSize
import com.nxredux.mobile.ui.nx.MENU_FRAMED_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.inPadOrder
import com.nxredux.mobile.ui.nx.NxPriorityHints
import com.nxredux.mobile.ui.nx.hintBarShowsHints
import com.nxredux.mobile.ui.nx.MenuTabRow
import com.nxredux.mobile.ui.nx.MenuTitleRow
import com.nxredux.mobile.ui.nx.NxBackdrop
import com.nxredux.mobile.ui.nx.NxBackdropStack
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.NxScreenScaffold
import com.nxredux.mobile.ui.nx.rememberCarouselEnds
import com.nxredux.mobile.ui.nx.splitWindow
import com.nxredux.mobile.ui.nx.tabSwipe
import com.nxredux.mobile.ui.nx.pageFixed
import androidx.compose.foundation.background
import com.nxredux.mobile.ui.nx.nxHintLabelSize

/**
 * The main menu: the tab words and the current tab in its [style]. The selection-dependent inputs ([selectedIndex],
 * [canNetplay]) are lambdas read only where they show, so a selection change recomposes those and not the whole screen.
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
    layoutKey: Any? = null,               // the tab laid out (its category): a Grid re-reports its columns, a Carousel row snaps, for each
    onHomeLayout: (HomeFrame) -> Unit = {},   // Home reports its body's frame here (its size, portrait type, menu area ratio)
    homeView: HomeView = HomeView(null, 0, 0),   // Home: the stats, the pinned counts, the frame the rows were built for
    raSignedIn: Boolean = false,          // Home: false drops achievement data from Continue and the pinned games
    controllerArt: Boolean = false,       // a List or Carousel Consoles tab: Layouts → Consoles background is Controller
    canSearch: Boolean = false,           // the library has games: the Search icon
    onKidsLock: (() -> Unit)? = null,     // Kids Mode while games are open: the lock icon after Search (the PIN, for a parent)
    onTopScreen: (() -> Unit)? = null,    // there are actions on the apps on the two screens: the floating button that opens them
    canNetplay: () -> Boolean = { false },   // Home: the selected game has Netplay here (Y opens its sheet): its hint beside the tabs
    onPanel: (() -> Unit)? = null,   // Home on a game with details: its Details panel (X), the info icon at the top right
    panelOpen: Boolean = false,      // the Details panel is open: its icon lit
    panelLabel: String = "Details",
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
    homeFacts: (MainRow) -> List<InfoLine> = { emptyList() },   // Carousel Home: a game row's info lines, for its caption's rows
    homeSynopsis: (MainRow) -> String? = { null },   // Carousel Home: a game row's synopsis, where the caption keeps room
    homeNow: () -> Long = { 0L },         // Home: the clock, for "last played"
    homeListBoxed: Boolean = false,       // List Home: its List art is a boxed picture on the right, the names stopping short of it
    homeGridLandscape: Boolean = false,   // Home Grid: Art type Landscape, the games two squares wide
    homeCarouselArt: CarouselArt = CarouselArt.DEFAULT,   // Carousel Home: its own Art type, cut-outs or cards
    homeCarouselAlignment: VerticalListAlignment = VerticalListAlignment.DEFAULT,   // Carousel Home stood on end: its side
) {
    val rows = screen.rows
    val home = screen.category == MenuCategory.HOME   // the Home tab: [HomeListScreen], [HomeGridScreen] (Grid), [HomeCarouselScreen] or [HomeMinimalScreen] by its own style
    val shared = remember(rows) { rows.mapNotNull { (it as? MainRow.System)?.system }.groupingBy { it.displayName }.eachCount().filterValues { it > 1 }.keys }   // rows merge by name (GBA and MGBA are one row): a tag badge only if two rows still share one
    val index = rememberUpdatedState(selectedIndex)
    val selection = remember { { index.value() } }   // the row reads it where it shows (its slide, its items), not here
    // The main menu has no hint bar: its body is laid out as on a touch-only screen ([mainMenuBodyChrome], touch footer
    // mode). Button hints ([LocalLauncherChrome]) shows or hides the hints in the bottom row.
    val shown = LocalLauncherChrome.current
    val chrome = remember(shown) { mainMenuBodyChrome(shown) }
    // The top row, dropped with nothing in it ([LayoutToggles.topRowShown]): one tab's title, the tab words or name, an icon.
    val topRow = shown.toggles.topRowShown(
        words = mainMenuTitle(screen) != null || shown.toggles.tabWords || shown.toggles.tabName,
        touchscreen = LocalHasTouchscreen.current, small = topIconsLayoutOnly(smallScreen(), heldUpright()), kidsLock = onKidsLock != null,
        details = home && shown.toggles.detailsIcon,   // the setting, not the selection: Home's icon comes and goes by game
    )
    // A Minimal tab's selected name as last laid out: where B's morph lands.
    val minimalSelected = remember { MinimalSelected() }
    CompositionLocalProvider(LocalLauncherChrome provides chrome, LocalFooterMode provides FooterMode.BUTTONS, LocalTopRow provides topRow) {
    // List, Minimal, Grid and a Carousel stood on end scroll vertically: a sideways swipe moves between the tabs
    // ([tabSwipe]). Home's Carousel and a horizontal one keep the swipe for their row, but one on past its end,
    // settled there, moves to the tab that way ([rememberCarouselEnds]); Home's row ends where its tools strip starts.
    val swipeable = style == MenuStyle.LIST || style == MenuStyle.MINIMAL || style == MenuStyle.GRID ||
        (style == MenuStyle.CAROUSEL && orientation == MenuOrientation.VERTICAL && !home)
    val tablet = settingsTablet(splitWindow())
    val rowEnds = rememberCarouselEnds(selection) { if (home) homeGridEnd(rows, tablet) else rows.size }
    val ends = rowEnds.takeIf { !swipeable && style == MenuStyle.CAROUSEL }
    Box(modifier.fillMaxSize().tabSwipe((swipeable || ends != null) && screen.tabs.size > 1 && screen.menu == null && screen.search == null && screen.layoutMenu == null && homeSheet == null, onTabSwipe, ends)) {
        val layoutIcon = onLayout.takeIf { LocalHasTouchscreen.current }
        val touchscreen = LocalHasTouchscreen.current
        // Without a touchscreen only the Kids Parent icon draws: a play window has no other way to the PIN.
        val topIcons = if (touchscreen) launcherTopActions(
            onHint, canSearch, onKidsLock = onKidsLock, onLayout = layoutIcon, layoutOpen = layoutOpen, layoutGlyph = layoutGlyph,
            layoutOnly = topIconsLayoutOnly(smallScreen(), heldUpright()), onPanel = onPanel?.takeIf { home }, panelOpen = panelOpen, panelLabel = panelLabel,
            toggles = shown.toggles,
        )
            else launcherTopActions(onHint, canSearch = false, recent = false, onKidsLock = onKidsLock)
        val words = remember(screen.tabs, screen.tab) { tabBarWords(screen.tabs.map { it.category }, screen.tab) }   // the tab words in capitals
        val onWord = remember(words, onTab) { { i: Int -> onTab(words.tabOf(i)) } }
        // One tab: no tab to switch to, so NX Redux's title stands in the words' place.
        val title = mainMenuTitle(screen)
        val hasTopIcons = topIconsCoverHints(touchscreen, topIcons)
        val homeHints = menuRowHintsShown(shown.buttonHints, shown.noBar, screen)
        // Home with no pinned tools: the hints alone, from the start.
        val homeTools = home && rows.any { it is MainRow.PinnedTool || it is MainRow.MoreTools }
        @Composable fun hintsRow(m: Modifier) = MenuHintsRow(
            onHint, showHints = homeHints, modifier = m,
            alone = !(home && homeTools),   // from the start, as every bottom row's; Home's pinned tools keep the start
        ) {
            // Contextual actions for the highlighted row first; Recent and Search only without touchscreen top icons.
            val currentRow by remember(rows, selection) { derivedStateOf { rows.getOrNull(selection()) } }
            val netplayNow by remember(canNetplay) { derivedStateOf { canNetplay() } }
            remember(currentRow, screen.category, tabMenu, shown.netplayHint, netplayNow, canSearch, hasTopIcons, onPanel != null, panelLabel, screen.pushed) {
                mainMenuHints(currentRow, screen.category, tabMenu, shown.netplayHint && netplayNow, canSearch, hasTopIcons, details = panelLabel.takeIf { home && onPanel != null }, pushed = screen.pushed)
            }
        }
        // Every page one line under the tab words ([MenuTopRow]).
        Column(Modifier.fillMaxSize().padding(top = menuTopRowRoom())) {
            // One tap opens a console, collection or Tools tab tool; a game (Continue, a pin) and a Home pinned tool
            // take two ([mainRowTakesTwoTaps]).
            val tapOpens = remember(rows) { { i: Int -> !mainRowTakesTwoTaps(rows.getOrNull(i)) } }
            CompositionLocalProvider(LocalNxTapOpens provides tapOpens, LocalBottomHints provides homeHints) {
                val iconsRoom = mainMenuIconsRoom(topIcons.isNotEmpty())
                // A body in the scaffold's slot; the scaffold draws no list here, so its index is unused.
                @Composable fun slot(body: @Composable (Modifier) -> Unit) {
                    NxScreenScaffold(
                        rows = emptyList(), selectedIndex = 0,
                        hints = emptyList(), onSelect = onSelect, onOpen = onOpen, modifier = Modifier.weight(1f), onHint = onHint, grid = body,
                    )
                }
                // Home, by its own style (never Backdrop, which the arm below names only to stay exhaustive).
                if (home) {
                    when (style) {
                        MenuStyle.LIST -> HomeListScreen(
                            rows, selection, homeView, onSelect, onOpen, onLongPress, onHint, onHomeLayout,
                            Modifier.weight(1f), tabMenu = tabMenu, iconsRoom = iconsRoom, layoutKey = layoutKey, artBox = homeListBoxed,
                        )
                        MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> {
                            val carousel = @Composable { m: Modifier ->
                                HomeCarouselScreen(
                                    rows, selection, homeView, homeHeld, onSelect = onSelect, onOpen = onOpen,
                                    onLongPress = onLongPress, onLayout = onHomeLayout, gameInfo = homeGameInfo,
                                    modifier = m, layoutKey = layoutKey, tabMenu = tabMenu, now = homeNow, art = homeCarouselArt,
                                    vertical = orientation == MenuOrientation.VERTICAL, alignment = homeCarouselAlignment,
                                    facts = homeFacts, synopsis = homeSynopsis, stored = homeStored, signedIn = raSignedIn,
                                )
                            }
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
                        )
                        MenuStyle.GRID -> slot { m ->
                            HomeGridScreen(
                                rows, selection, homeView, homeHeld, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                onLayout = onHomeLayout, gameInfo = homeGameInfo, signedIn = raSignedIn, modifier = m, layoutKey = layoutKey,
                                stored = homeStored, now = homeNow,
                                landscape = homeGridLandscape,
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
                        TabGridScreen(
                            tiles, selection, onSelect, onOpen, onLongPress, onGridLayout, square = screen.category == MenuCategory.TOOLS,
                            modifier = Modifier.weight(1f), layoutKey = layoutKey, title = gridTabTitleShown(dual),
                            titleShown = screen.category?.let { com.nxredux.mobile.settings.titlePageOf(it) }?.let { chrome.toggles.title(it) } ?: TitleShown.ALL,
                        )
                    }
                    // Carousel: Backdrop's frameless row on black, with no caption block (a console's or collection's count is
                    // drawn by the row itself), in Carousel Home's box ([carouselBox]). A main menu tab is never Backdrop
                    // ([com.nxredux.mobile.settings.MenuStyles.MAIN_MENU_STYLES]); the arm names it only to stay exhaustive.
                    // The tiles are this screen's rows, so a tab switch hands the row a new list and its selection in one
                    // composition: the row snaps instead of sliding. Vertical: the same items stood on end ([NxBackdropStack]).
                    MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> {
                        val tiles = remember(rows, controllerArt, dual) { gridTiles(rows, controllerArt, counts = !dual) }   // the controllers by Layouts → Consoles background
                        BoxWithConstraints(Modifier.weight(1f)) {
                            val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
                            val u = remember(frame) { homeUnits(frame) }
                            val m = carouselBox(u, hasTools = false)
                            if (orientation == MenuOrientation.VERTICAL) NxBackdropStack(
                                null, tiles, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = NoCaptionTitle, captionInfo = NoCaptionInfo, modifier = m, layoutKey = layoutKey,
                            ) else NxBackdrop(
                                null, tiles, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = NoCaptionTitle, captionInfo = NoCaptionInfo, modifier = m, layoutKey = layoutKey,
                            )
                            CarouselGrounds(u, hasTools = false, orientation == MenuOrientation.VERTICAL, selection, tiles.size)
                        }
                    }
                    // Minimal: the names alone, as Minimal Home's without its strip and tags.
                    MenuStyle.MINIMAL -> {
                        val names = remember(rows) { minimalTabRows(rows) }
                        TabMinimalScreen(
                            names, selection, onSelect, onOpen, onLongPress, onHint, minimalSelected, Modifier.weight(1f).zIndex(-1f),
                            layoutKey = layoutKey, leaving = minimalOpening != null, onSwipeSelect = onSwipeSelect,
                        )
                    }
                    MenuStyle.LIST -> {
                        val listRows = remember(rows, shared) {
                            rows.map { r ->
                                NxRow(mainRowName(r), tag = (r as? MainRow.System)?.system?.takeIf { it.displayName in shared }?.tag)
                            }
                        }
                        TabListScreen(listRows, selection, onSelect, onOpen, onLongPress, Modifier.weight(1f))
                    }
                }
            }
        }
        hintsRow(Modifier.align(Alignment.BottomStart).padding(bottom = menuEdge()))
        MenuTopRow(words.labels, words.selected, onWord, title, onTabMenu, topIcons.size)
        NxTopIcons(
            topIcons,
            Modifier.align(Alignment.TopEnd)
                .pageFixed()   // still while the page slides between tabs, as the tab row is
                .offset(y = -menuTopLift()).padding(top = MENU_ICONS_TOP).height(MENU_ICONS_ROW).padding(end = nxPageInset().end - TOP_ICON_INSET),
        )
        // Over everything, the tab row too: a tap outside it closes it.
        // Its tools take two taps, as the same tools in the strip do: the first selects.
        if (home) NxOverlayExit(homeSheet) { CompositionLocalProvider(LocalNxTapOpens provides NxTapNeverOpens) { PinnedToolsSheet(it.tools, it.selected, it.onSelect, it.onOpen, it.onClose) } }
        // Touch only: without a touchscreen the context menu's top-screen actions do it.
        onTopScreen?.takeIf { LocalHasTouchscreen.current }?.let {
            TopScreenButton(it, Modifier.align(Alignment.BottomEnd).pageFixed().padding(end = nxPageInset().end, bottom = menuBarHeight() + 24.dp))
        }
    }
    }
}

/**
 * The main menu's and the Games tab's tab words on the top line, on the icons' line ([menuTopWordsTop]), ending
 * short of the page's [iconCount] icons ([menuTopWordsEnd]): the selected word lit, no underline; a long press offers
 * the hidden tabs ([onTabMenu]). One tab or a pushed tab: its [title] stands there instead. Still while the page slides
 * between tabs ([pageFixed]).
 */
@Composable
internal fun MenuTopRow(
    labels: List<String>, selected: Int, onTab: (Int) -> Unit, title: String?, onTabMenu: (() -> Unit)?, iconCount: Int,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,   // on the title's text alone (a game list's: where a Minimal morph lands)
    titlePlace: (@Composable () -> Unit)? = null,   // after the title (a game list's "3 / 15")
) {
    if (!LocalTopRow.current) return   // nothing in it: dropped, its room the content's
    val inset = nxPageInset()
    val longPress = onTabMenu?.let { f -> Modifier.pointerInput(f) { detectTapGestures(onLongPress = { f() }) } } ?: Modifier
    // The top row's ground, from the screen's top to its foot: the same on every tab, whatever passes under it. Its foot
    // is reported: the page's top fade starts on that pixel.
    val edges = LocalRowEdges.current
    Box(
        // role: the top row's ground, black at rowGroundAlpha
        Modifier.pageFixed().fillMaxWidth().height(menuEdge() + menuBarHeight()).background(LocalNxColors.current.background.copy(alpha = rowGroundAlpha()))
            .onGloballyPositioned { edges.topRowFoot = it.boundsInWindow().bottom },
    )
    Box(
        modifier.pageFixed().fillMaxWidth().offset(y = -menuTopLift()).padding(top = menuTopWordsTop()).height(menuBarHeight())
            .padding(end = menuTopWordsEnd(iconCount, inset.end) - inset.end),
    ) {
        if (title == null) {
            // Layouts → Top row → Tabs hidden: the current tab's name alone, lit (Tab name: or nothing); L1 / R1 and
            // swipes still switch.
            val toggles = LocalLauncherChrome.current.toggles
            val (words, at) = topRowWords(labels, selected, toggles.tabWords, toggles.tabName)
            MenuTabRow(words, at, if (words.size == labels.size) onTab else { _ -> }, onLongPress = onTabMenu, labelSize = nxHintLabelSize(), height = menuBarHeight())
        }
        else MenuTitleRow(title, modifier = longPress, textStart = inset.start, textModifier = titleModifier, place = titlePlace, height = menuBarHeight())
    }
}

/**
 * The main menu's and the Games tab's bottom row with the tab words on the top line ([MenuTopRow]): the hints alone, from
 * its start on the page inset ([alone]; at its right end only beside Home's pinned tools), as many as fit (one upright, two sideways; the Games tab's by priority,
 * [gamesTabHintCandidates]; [pushed]: a hidden tab opened over the menu, where B goes back).
 */
@Composable
internal fun MenuHintsRow(
    onHint: ((NxButton) -> Unit)?, showHints: Boolean, modifier: Modifier = Modifier, gamesTab: Boolean = false,
    alone: Boolean = false, pushed: Boolean = false, hints: @Composable () -> List<Hint>,
) {
    Box(Modifier.pageFixed().then(modifier)) {
        if (!showHints) return@Box
        val all = hints()
        val portrait = LocalPortrait.current
        // A row of its own: as many as fit, the least wanted left out first ([NxPriorityHints]); beside Home's pinned
        // tools, the first one or two.
        val shown = remember(all, portrait, gamesTab, alone, pushed) {
            if (gamesTab) gamesTabHintCandidates(all, pushed) else if (alone) all else all.take(if (portrait) 1 else 2).inPadOrder()
        }
        val inset = nxPageInset()
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(menuBarHeight()).padding(start = inset.start, end = inset.end),
            contentAlignment = if (alone) Alignment.CenterStart else Alignment.CenterEnd,
        ) {
            if (gamesTab || alone) NxPriorityHints(shown, maxWidth, onHint) else NxFittedHints(shown, maxWidth, onHint)
        }
    }
}

/**
 * The top row's words: every tab's ([labels], [selected] lit), or with [tabWords] off the current one's alone, or
 * none with [tabName] off too.
 */
internal fun topRowWords(labels: List<String>, selected: Int, tabWords: Boolean, tabName: Boolean): Pair<List<String>, Int> = when {
    tabWords -> labels to selected
    tabName -> listOfNotNull(labels.getOrNull(selected)) to 0
    else -> emptyList<String>() to 0
}

/** The top row's ground: black, the page faintly through it. */
internal const val MENU_TOP_ROW_ALPHA = 0.9f

/**
 * The main menu's and game lists' top and bottom rows' height: touch-sized ([MENU_TAB_ROW_HEIGHT]) touch-only; with a
 * controller or the pad skin, as [menuEdge], lower ([MENU_FRAMED_ROW_HEIGHT]), the rows seldom tapped.
 */
@Composable
internal fun menuBarHeight(): Dp = if (LocalControllerConnected.current || LocalInSkin.current) MENU_FRAMED_ROW_HEIGHT else MENU_TAB_ROW_HEIGHT

/** How far a tabbed page's body starts below the page's top: the tab words' line ([MenuTopRow]); dropped ([LocalTopRow]), none. */
@Composable
internal fun menuTopRowRoom(): Dp = if (LocalTopRow.current) menuBarHeight() else 0.dp

/** The tab words' row top: the row centred on the icons' line ([HOME_ICONS_CENTRE]). */
@Composable
internal fun menuTopWordsTop(): Dp = HOME_ICONS_CENTRE.dp - menuBarHeight() / 2

/** How far the top line rises from the icons' line: centred in a [menuBarHeight] row [menuEdge] under the page's top. */
@Composable
internal fun menuTopLift(): Dp = HOME_ICONS_CENTRE.dp - menuBarHeight() / 2 - menuEdge()

/**
 * The margin above the main menu's top row and below its bottom row: [SCREEN_EDGE] touch-only; with a controller or
 * the pad skin (a frame of their own) only the thin frame ([FRAMED_SCREEN_EDGE]), so the frame never covers a row.
 */
@Composable
internal fun menuEdge(): Dp = if (LocalControllerConnected.current || LocalInSkin.current) FRAMED_SCREEN_EDGE.dp else SCREEN_EDGE.dp

/** The black frame round every page ([ScreenEdges]): the screen's edge margins ([menuEdge]), nothing laid out under it. */
@Composable
internal fun screenFrame(): Dp = menuEdge()

/**
 * The screen's frame over every page, all four sides ([screenFrame]), solid ground with the opening's
 * corners rounded ([SCREEN_EDGE_CORNER]), as a screen's own: nothing is placed there (a highlight reaches the side
 * ones' inner edge at most), and a Backdrop picture under the rows' see-through ground, or a Carousel running past the
 * sides, would otherwise run on to the device's edge.
 */
@Composable
internal fun ScreenEdges() {
    val edge = screenFrame()
    val ground = LocalNxColors.current.background   // role: the screen's edge margins, solid
    Canvas(Modifier.fillMaxSize()) {
        val e = edge.toPx()
        val frame = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addRoundRect(RoundRect(e, e, size.width - e, size.height - e, CornerRadius(SCREEN_EDGE_CORNER.toPx())))
        }
        drawPath(frame, ground)
    }
}

/** The rounding of the opening inside the screen's edge margins ([ScreenEdges]). */
private val SCREEN_EDGE_CORNER = 16.dp

/** The room between the last tab word and the first icon. */
private val MENU_TOP_WORDS_GAP = 12.dp

/** Where the tab words end from the page's right edge: short of [iconCount] icons ([TOP_ICON_INSET] in the inset [insetEnd]), else on the inset. */
internal fun menuTopWordsEnd(iconCount: Int, insetEnd: Dp): Dp =
    if (iconCount <= 0) insetEnd else insetEnd - TOP_ICON_INSET + MENU_TAB_ROW_HEIGHT * iconCount + MENU_TOP_WORDS_GAP

/** The top line keeps the Layout icon alone on a [small] screen or an upright ([portrait]) phone: the tab words take the width. */
internal fun topIconsLayoutOnly(small: Boolean, portrait: Boolean): Boolean = small || portrait

/**
 * Whether the device is held upright for [topIconsLayoutOnly]: a portrait page ([pagePortrait]), or a [window] taller than
 * wide. In a pad skin the page is the glass, often wider than tall with the device upright (the Fold's cover, a tablet's
 * two-screen menu glass), so the glass alone would give the top row four icons and push the tab words out.
 */
internal fun heldUpright(pagePortrait: Boolean, window: DpSize): Boolean = pagePortrait || window.height > window.width

@Composable
internal fun heldUpright(): Boolean = heldUpright(LocalPortrait.current, LocalWindowSize.current)

/**
 * Whether the main menu's bottom row ([MenuHintsRow]) shows hints on [page]: Button hints on ([buttonHints]), a bar's
 * buttons to press (not [noBar]), and no typed prompt open on the page ([textEntryOpen]: a search, a rename), whose
 * keyboard covers the row or lies right under it; the tab words stay either way. Read from the page's own screen, so the row
 * follows the prompt in the same recomposition that draws it.
 */
internal fun menuRowHintsShown(buttonHints: Boolean, noBar: Boolean, page: Screen): Boolean =
    buttonHints && !noBar && hintBarShowsHints(typing = textEntryOpen(page), always = false)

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
 * Whether a main menu Grid's header shows the selected console's or collection's name and count: one screen (on two
 * the top screen shows them); its Page title leaves out each part hidden.
 */
internal fun gridTabTitleShown(dual: Boolean): Boolean = !dual

/**
 * What stands where the tab row is: null for the tab row (two worded tabs or more: the Widgets page has no word); a
 * pushed tab's label; else (one tab) the app's name.
 */
internal fun mainMenuTitle(screen: Screen.Systems): String? = when {
    screen.pushed -> screen.category?.label
    screen.tabs.count { it.category != MenuCategory.WIDGETS } < 2 -> APP_NAME
    else -> null
}

/** [mainMenuTitle] for the Games tab's bar ([TabBar]): a pushed tab's label, one tab's app name, else null (the tab row). */
internal fun tabBarTitle(bar: TabBar): String? = when {
    bar.pushed -> bar.categories.getOrNull(bar.index)?.label
    bar.categories.count { it != MenuCategory.WIDGETS } < 2 -> APP_NAME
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
 * The main menu's bottom-row hints beside the tabs: contextual actions for the highlighted [row] first (Open on a
 * console, collection or tool, Options when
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
    details: String? = null,   // Home on a game with details: X and the panel's name
    pushed: Boolean = false,   // a hidden tab opened over the menu: B goes back, said last (the first to go for room)
): List<Hint> = buildList {
    // A console, collection or tool opens with A: said, so a row with no menu still has a hint.
    if (row is MainRow.System || row is MainRow.Collection || row is MainRow.Tool) add(Hint(NxButton.A, "Open"))
    if (tabMenu || mainRowHasMenu(row, category)) add(Hint(NxButton.MENU, "Options"))
    details?.let { add(Hint(NxButton.X, it)) }
    if (category == MenuCategory.HOME && netplay) add(Hint(NxButton.Y, "Netplay"))
    if (!hasTopIcons) {
        add(Hint(NxButton.SELECT, "Recent"))
        if (canSearch) add(Hint(NxButton.START, "Search"))
    }
    if (pushed) add(Hint(NxButton.B, "Back"))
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
