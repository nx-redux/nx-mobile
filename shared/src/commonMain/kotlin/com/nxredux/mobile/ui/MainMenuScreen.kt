package com.nxredux.mobile.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nav_icon_recent
import com.nxredux.mobile.shared.res.nav_icon_search
import com.nxredux.mobile.shared.res.nav_icon_top_screen
import com.nxredux.mobile.ui.components.FRAMED_SCREEN_EDGE
import com.nxredux.mobile.ui.components.FooterMode
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.LocalControllerConnected
import com.nxredux.mobile.ui.components.LocalFooterMode
import com.nxredux.mobile.ui.components.LocalHasTouchscreen
import com.nxredux.mobile.ui.components.LocalNxTapOpens
import com.nxredux.mobile.ui.components.MENU_FRAMED_ROW_HEIGHT
import com.nxredux.mobile.ui.components.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.components.MenuTabRow
import com.nxredux.mobile.ui.components.MenuTitleRow
import com.nxredux.mobile.ui.components.NxFittedHints
import com.nxredux.mobile.ui.components.NxOverlayExit
import com.nxredux.mobile.ui.components.NxPriorityHints
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxTapNeverOpens
import com.nxredux.mobile.ui.components.NxTopIcons
import com.nxredux.mobile.ui.components.SCREEN_EDGE
import com.nxredux.mobile.ui.components.TOP_ICON_INSET
import com.nxredux.mobile.ui.components.TopIconAction
import com.nxredux.mobile.ui.components.hintBarShowsHints
import com.nxredux.mobile.ui.components.inPadOrder
import com.nxredux.mobile.ui.components.launcherTopActions
import com.nxredux.mobile.ui.components.nxHintLabelSize
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.nxPress
import com.nxredux.mobile.ui.components.pageFixed
import com.nxredux.mobile.ui.components.rememberCarouselEnds
import com.nxredux.mobile.ui.components.tabSwipe
import com.nxredux.mobile.ui.layouts.FramedListScreen
import com.nxredux.mobile.ui.layouts.FramedMinimalScreen
import com.nxredux.mobile.ui.layouts.HOME_ICONS_CENTRE
import com.nxredux.mobile.ui.layouts.HomeCarouselScreen
import com.nxredux.mobile.ui.layouts.HomeFrame
import com.nxredux.mobile.ui.layouts.HomeGridScreen
import com.nxredux.mobile.ui.layouts.HomeListScreen
import com.nxredux.mobile.ui.layouts.HomeMinimalScreen
import com.nxredux.mobile.ui.layouts.HomeSheetUi
import com.nxredux.mobile.ui.layouts.LayoutGlyphSpec
import com.nxredux.mobile.ui.layouts.LocalBottomHints
import com.nxredux.mobile.ui.layouts.LocalLauncherChrome
import com.nxredux.mobile.ui.layouts.LocalRowEdges
import com.nxredux.mobile.ui.layouts.LocalTopRow
import com.nxredux.mobile.ui.layouts.MinimalSelected
import com.nxredux.mobile.ui.layouts.HomeCards
import com.nxredux.mobile.ui.layouts.HomeFace
import com.nxredux.mobile.ui.layouts.PinnedToolsSheet
import com.nxredux.mobile.ui.layouts.homeCards
import com.nxredux.mobile.ui.layouts.homeUnits
import com.nxredux.mobile.ui.layouts.TabCarouselScreen
import com.nxredux.mobile.ui.layouts.TabGridScreen
import com.nxredux.mobile.ui.layouts.TitleShown
import com.nxredux.mobile.ui.layouts.mainMenuBodyChrome
import com.nxredux.mobile.ui.layouts.rowGroundAlpha
import com.nxredux.mobile.ui.pad.LocalInSkin
import com.nxredux.mobile.ui.pad.LocalPortrait
import com.nxredux.mobile.ui.pad.LocalWindowSize
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background

/**
 * Main menu shell for Home, Consoles, Collections, and Apps tabs.
 * Selection-dependent inputs ([selectedIndex], [canNetplay], [canResume]) are lambdas read only at leaf scopes.
 */
@Composable
fun MainMenuScreen(
    screen: Screen.Systems, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onTab: (Int) -> Unit, modifier: Modifier = Modifier,
    onTabSwipe: (Int) -> Unit = {},
    onSwipeSelect: ((Int) -> Unit)? = null,
    onHint: ((NxButton) -> Unit)? = null, onLongPress: ((Int) -> Unit)? = null,
    style: MenuStyle = MenuStyle.LIST,
    orientation: MenuOrientation = MenuOrientation.HORIZONTAL,
    onGridLayout: (Int) -> Unit = {},
    layoutKey: Any? = null,
    onHomeLayout: (HomeFrame) -> Unit = {},
    homeView: HomeView = HomeView(null, 0, 0),
    raSignedIn: Boolean = false,
    controllerArt: Boolean = false,
    canSearch: Boolean = false,
    homeShown: Boolean = true,   // the Home tab is on: a tool can be pinned there
    onKidsLock: (() -> Unit)? = null,
    onTopScreen: (() -> Unit)? = null,
    canNetplay: () -> Boolean = { false },
    canResume: () -> Boolean = { false },   // A resumes the selected game's save
    onPanel: (() -> Unit)? = null,
    panelOpen: Boolean = false,
    panelLabel: String = "Details",
    onTabMenu: (() -> Unit)? = null,
    tabMenu: Boolean = false,
    minimalOpening: MinimalOpening? = null,
    dual: Boolean = false,
    onLayout: (() -> Unit)? = null,
    layoutOpen: Boolean = false,
    layoutGlyph: LayoutGlyphSpec? = null,
    homeHeld: () -> Boolean = { false },
    homeGameInfo: (MainRow) -> GameInfo? = { null },
    homeSheet: HomeSheetUi? = null,
    homeStored: (MainRow) -> StoredGameInfo? = { null },
    homeFacts: (MainRow) -> List<InfoLine> = { emptyList() },
    homeSynopsis: (MainRow) -> String? = { null },
    homeNow: () -> Long = { 0L },
    homeListBoxed: Boolean = false,
    homeListBadges: Boolean = false,
    homeGridLandscape: Boolean = false,
    homeCarouselArt: CarouselArt = CarouselArt.DEFAULT,
    homeCarouselAlignment: VerticalListAlignment = VerticalListAlignment.DEFAULT,
) {
    val rows = screen.rows
    val home = screen.category == MenuCategory.HOME
    val shared = remember(rows) { rows.mapNotNull { (it as? MainRow.System)?.system }.groupingBy { it.displayName }.eachCount().filterValues { it > 1 }.keys }
    val index = rememberUpdatedState(selectedIndex)
    val selection = remember { { index.value() } }
    val shown = LocalLauncherChrome.current
    val chrome = remember(shown) { mainMenuBodyChrome(shown) }
    // Home has no tab words: its All games leads to the other tabs. Not on two screens, where the
    // top one has the name, nor pushed over the menu, where the row's title says what it is.
    val tabless = home && !dual && !screen.pushed
    // List and Minimal keep the row's room for the top icons, so a long name never scrolls under them.
    val topRow = !(tabless && homeSuggests(style)) && shown.toggles.topRowShown(
        words = !tabless && (mainMenuTitle(screen) != null || shown.toggles.tabWords || shown.toggles.tabName),
        touchscreen = LocalHasTouchscreen.current, small = topIconsLayoutOnly(smallScreen(), heldUpright()), kidsLock = onKidsLock != null,
        details = home && shown.toggles.detailsIcon,
    )
    val minimalSelected = remember { MinimalSelected() }
    CompositionLocalProvider(LocalLauncherChrome provides chrome, LocalFooterMode provides FooterMode.BUTTONS, LocalTopRow provides topRow) {
        // The frame Home's rows were built for: only a tablet's tools are in a dock.
        val dock = remember(home, homeView.frame) { home && homeView.frame?.let { homeUnits(it).face } == HomeFace.TV }
        val cards = remember(rows, home, dock) { if (home) homeCards(rows, tv = dock) else HomeCards(rows.size) }
        val swipeModifier = modifier.fillMaxSize().menuTabSwipe(
            enabled = screen.tabs.size > 1 && screen.menu == null && screen.search == null && screen.layoutMenu == null && homeSheet == null,
            // A tablet's Home is a row whatever its Orientation: a swipe scrolls it.
            style = style, orientation = if (dock) MenuOrientation.HORIZONTAL else orientation, selection = { cards.cardOf(selection()) },
            itemCount = { cards.count },
            onTabSwipe = onTabSwipe,
        )
        Box(swipeModifier) {
            val touchscreen = LocalHasTouchscreen.current
            val topIcons = launcherTopActions(
                onHint, canSearch = canSearch, onKidsLock = onKidsLock, onLayout = onLayout, layoutOpen = layoutOpen,
                layoutGlyph = layoutGlyph, layoutOnly = topIconsLayoutOnly(smallScreen(), heldUpright()),
                onPanel = onPanel?.takeIf { home }, panelOpen = panelOpen, panelLabel = panelLabel,
                panelDual = dual, toggles = shown.toggles, touchscreen = touchscreen,
            )
            val words = remember(screen.tabs, screen.tab) { tabBarWords(screen.tabs.map { it.category }, screen.tab) }
            val onWord = remember(words, onTab) { { i: Int -> onTab(words.tabOf(i)) } }
            val title = mainMenuTitle(screen)
            val hasTopIcons = topIconsCoverHints(touchscreen, topIcons)
            val homeHints = menuRowHintsShown(shown.buttonHints, shown.noBar, screen)
            val dockTools = dock && rows.any(::homeStripRow)
            Column(Modifier.fillMaxSize().padding(top = menuTopRowRoom())) {
                val tapOpens = remember(rows) { { i: Int -> !mainRowTakesTwoTaps(rows.getOrNull(i)) } }
                CompositionLocalProvider(LocalNxTapOpens provides tapOpens, LocalBottomHints provides homeHints) {
                    val iconsRoom = mainMenuIconsRoom(topIcons.isNotEmpty())
                    if (home) {
                        when (style) {
                            MenuStyle.LIST -> HomeListScreen(
                                rows, selection, homeView, onSelect, onOpen, onLongPress, onHomeLayout,
                                Modifier.weight(1f), tabMenu = tabMenu, iconsRoom = iconsRoom, layoutKey = layoutKey, artBox = homeListBoxed, badges = homeListBadges,
                            )
                            MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> HomeCarouselScreen(
                                rows, selection, homeView, homeHeld, onSelect = onSelect, onOpen = onOpen,
                                onLongPress = onLongPress, onLayout = onHomeLayout, gameInfo = homeGameInfo,
                                modifier = Modifier.weight(1f), layoutKey = layoutKey, tabMenu = tabMenu, now = homeNow, art = homeCarouselArt,
                                vertical = orientation == MenuOrientation.VERTICAL, alignment = homeCarouselAlignment,
                                facts = homeFacts, synopsis = homeSynopsis, stored = homeStored, signedIn = raSignedIn,
                            )
                            MenuStyle.MINIMAL -> HomeMinimalScreen(
                                rows, selection, homeView, onSelect, onOpen, onLongPress, onHint,
                                minimalSelected, onHomeLayout, modifier = Modifier.weight(1f).zIndex(-1f),
                                leaving = minimalOpening != null, iconsRoom = iconsRoom, layoutKey = layoutKey,
                            )
                            MenuStyle.GRID -> HomeGridScreen(
                                rows, selection, homeView, homeHeld, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                onLayout = onHomeLayout, gameInfo = homeGameInfo, signedIn = raSignedIn, modifier = Modifier.weight(1f), layoutKey = layoutKey,
                                stored = homeStored, now = homeNow,
                                landscape = homeGridLandscape, icons = if (tabless) topIcons.size else 0,
                            )
                        }
                        return@CompositionLocalProvider
                    }
                    if (screen.category == MenuCategory.APPS) {
                        val kidTiles = remember(rows) { rows.mapNotNull { r -> (r as? MainRow.Tool)?.row?.let { t -> t.appId?.let { KidsTile(it, t.label) } } } }
                        KidsTileGrid(
                            kidTiles, selection(), { i -> onSelect(i); onOpen(i) }, onGridLayout,
                            // The hint bar's row is kept with hints hidden too: the tiles stay in the page's middle.
                            Modifier.weight(1f).padding(top = menuEdge(), bottom = menuEdge() + menuBarHeight()),
                        )
                        return@CompositionLocalProvider
                    }
                    when (style) {
                        MenuStyle.GRID -> {
                            val tiles = remember(rows) { gridTiles(rows) }
                            TabGridScreen(
                                tiles, selection, onSelect, onOpen, onLongPress, onGridLayout, square = screen.category == MenuCategory.TOOLS,
                                modifier = Modifier.weight(1f), layoutKey = layoutKey,
                                titleShown = screen.category?.let { com.nxredux.mobile.settings.titlePageOf(it) }?.let { chrome.toggles.title(it) } ?: TitleShown.ALL,
                            )
                        }
                        MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> {
                            val tiles = remember(rows, controllerArt, dual) { gridTiles(rows, controllerArt, counts = !dual) }
                            TabCarouselScreen(
                                tiles, selection, orientation == MenuOrientation.VERTICAL,
                                onSelect, onOpen, onLongPress, Modifier.weight(1f), layoutKey = layoutKey,
                            )
                        }
                        MenuStyle.MINIMAL -> {
                            val names = remember(rows) { minimalTabRows(rows) }
                            FramedMinimalScreen(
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
                            FramedListScreen(listRows, selection, onSelect, onOpen, onLongPress, Modifier.weight(1f))
                        }
                    }
                }
            }
            MenuHintsRow(
                onHint, showHints = homeHints,
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = menuEdge()),
                alone = !dockTools,
            ) {
                val currentRow by remember(rows, selection) { derivedStateOf { rows.getOrNull(selection()) } }
                val netplayNow by remember(canNetplay) { derivedStateOf { canNetplay() } }
                val resumeNow by remember(canResume) { derivedStateOf { canResume() } }
                remember(currentRow, resumeNow, screen.category, style, tabMenu, shown.netplayHint, netplayNow, canSearch, hasTopIcons, onPanel != null, panelLabel, screen.pushed, homeShown) {
                    mainMenuHints(currentRow, screen.category, tabMenu, shown.netplayHint && netplayNow, canSearch, hasTopIcons, details = panelLabel.takeIf { home && onPanel != null }, pushed = screen.pushed, homeShown = homeShown, homeOpens = home && homeSuggests(style), resumes = resumeNow)
                }
            }
            if (!tabless) MenuTopRow(words.labels, words.selected, onWord, title, onTabMenu, topIcons.size)
            MenuTopIcons(topIcons)
            if (home) NxOverlayExit(homeSheet) { CompositionLocalProvider(LocalNxTapOpens provides NxTapNeverOpens) { PinnedToolsSheet(it.tools, it.selected, it.onSelect, it.onOpen, it.onClose) } }
            onTopScreen?.takeIf { LocalHasTouchscreen.current }?.let {
                TopScreenButton(it, Modifier.align(Alignment.BottomEnd).pageFixed().padding(end = nxPageInset().end, bottom = menuBarHeight() + 24.dp))
            }
        }
    }
}

@Composable
internal fun MenuTopRow(
    labels: List<String>, selected: Int, onTab: (Int) -> Unit, title: String?, onTabMenu: (() -> Unit)?, iconCount: Int,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    titlePlace: (@Composable () -> Unit)? = null,
) {
    if (!LocalTopRow.current) return
    val inset = nxPageInset()
    val longPress = onTabMenu?.let { f -> Modifier.pointerInput(f) { detectTapGestures(onLongPress = { f() }) } } ?: Modifier
    val edges = LocalRowEdges.current
    Box(
        Modifier.pageFixed().fillMaxWidth().height(menuEdge() + menuBarHeight()).background(LocalNxColors.current.background.copy(alpha = rowGroundAlpha()))   // role: top tab row ground over backdrop
            .onGloballyPositioned { edges.topRowFoot = it.boundsInWindow().bottom },
    )
    Box(
        modifier.pageFixed().fillMaxWidth().offset(y = -menuTopLift()).padding(top = menuTopWordsTop()).height(menuBarHeight())
            .padding(end = menuTopWordsEnd(iconCount, inset.end) - inset.end),
    ) {
        if (title == null) {
            val toggles = LocalLauncherChrome.current.toggles
            val (words, at) = topRowWords(labels, selected, toggles.tabWords, toggles.tabName)
            MenuTabRow(words, at, if (words.size == labels.size) onTab else { _ -> }, onLongPress = onTabMenu, labelSize = nxHintLabelSize(), height = menuBarHeight())
        }
        else MenuTitleRow(title, modifier = longPress, textStart = inset.start, textModifier = titleModifier, place = titlePlace, height = menuBarHeight())
    }
}

@Composable
internal fun MenuHintsRow(
    onHint: ((NxButton) -> Unit)?, showHints: Boolean, modifier: Modifier = Modifier, gamesTab: Boolean = false,
    alone: Boolean = false, pushed: Boolean = false, hints: @Composable () -> List<Hint>,
) {
    Box(Modifier.pageFixed().then(modifier)) {
        if (!showHints) return@Box
        val all = hints()
        val portrait = LocalPortrait.current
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

internal fun topRowWords(labels: List<String>, selected: Int, tabWords: Boolean, tabName: Boolean): Pair<List<String>, Int> = when {
    tabWords -> labels to selected
    tabName -> listOfNotNull(labels.getOrNull(selected)) to 0
    else -> emptyList<String>() to 0
}

internal const val MENU_TOP_ROW_ALPHA = 0.9f

@Composable
internal fun menuBarHeight(framed: Boolean = LocalControllerConnected.current || LocalInSkin.current): Dp = if (framed) MENU_FRAMED_ROW_HEIGHT else MENU_TAB_ROW_HEIGHT

@Composable
internal fun menuTopRowRoom(): Dp = if (LocalTopRow.current) menuBarHeight() else 0.dp

@Composable
internal fun menuTopWordsTop(): Dp = HOME_ICONS_CENTRE.dp - menuBarHeight() / 2

@Composable
internal fun menuTopLift(): Dp = HOME_ICONS_CENTRE.dp - menuBarHeight() / 2 - menuEdge()

@Composable
internal fun menuEdge(): Dp = if (LocalControllerConnected.current || LocalInSkin.current) FRAMED_SCREEN_EDGE.dp else SCREEN_EDGE.dp

@Composable
internal fun screenFrame(): Dp = menuEdge()

/** Solid background frame with rounded inner cutout so scrolling/backdrop content stays inside the screen margin. */
@Composable
internal fun ScreenEdges(modifier: Modifier = Modifier) {
    val edge = screenFrame()
    val ground = LocalNxColors.current.background
    Canvas(modifier.fillMaxSize()) {
        val e = edge.toPx()
        val frame = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addRoundRect(RoundRect(e, e, size.width - e, size.height - e, CornerRadius(SCREEN_EDGE_CORNER.toPx())))
        }
        drawPath(frame, ground)
    }
}

private val SCREEN_EDGE_CORNER = 16.dp
private val MENU_TOP_WORDS_GAP = 12.dp

internal fun menuTopWordsEnd(iconCount: Int, insetEnd: Dp): Dp =
    if (iconCount <= 0) insetEnd else insetEnd - TOP_ICON_INSET + MENU_TAB_ROW_HEIGHT * iconCount + MENU_TOP_WORDS_GAP

internal fun topIconsLayoutOnly(small: Boolean, portrait: Boolean): Boolean = small || portrait

/** Checks window aspect too because a pad skin's glass can be landscape while the device is held upright. */
internal fun heldUpright(pagePortrait: Boolean, window: DpSize): Boolean = pagePortrait || window.height > window.width

@Composable
internal fun heldUpright(): Boolean = heldUpright(LocalPortrait.current, LocalWindowSize.current)

internal fun menuRowHintsShown(buttonHints: Boolean, noBar: Boolean, page: Screen): Boolean =
    buttonHints && !noBar && hintBarShowsHints(typing = textEntryOpen(page), always = false)

internal fun mainMenuIconsRoom(topIcons: Boolean): Dp = if (topIcons) MENU_ICONS_TOP + MENU_ICONS_ROW else 0.dp

internal val MENU_ICONS_TOP = 10.dp
internal val MENU_ICONS_ROW = 56.dp

@Composable
internal fun BoxScope.MenuTopIcons(actions: List<TopIconAction>) = NxTopIcons(
    actions,
    Modifier.align(Alignment.TopEnd).pageFixed().offset(y = -menuTopLift())
        .padding(top = MENU_ICONS_TOP).height(MENU_ICONS_ROW).padding(end = nxPageInset().end - TOP_ICON_INSET),
)

@Composable
internal fun Modifier.menuTabSwipe(
    enabled: Boolean,
    style: MenuStyle,
    orientation: MenuOrientation,
    selection: () -> Int,
    itemCount: () -> Int,
    onTabSwipe: (Int) -> Unit,
): Modifier {
    val carousel = MenuStyles.isCarousel(style)
    val swipeable = !carousel || orientation == MenuOrientation.VERTICAL
    val rowEnds = rememberCarouselEnds(selection, itemCount)
    val ends = rowEnds.takeIf { !swipeable && carousel }
    return tabSwipe((swipeable || ends != null) && enabled, onTabSwipe, ends)
}

private fun tabTitle(categories: List<MenuCategory>, index: Int, pushed: Boolean): String? = when {
    pushed -> categories.getOrNull(index)?.label
    categories.count { it != MenuCategory.WIDGETS } < 2 -> APP_NAME
    else -> null
}

internal fun mainMenuTitle(screen: Screen.Systems): String? =
    tabTitle(screen.tabs.map { it.category }, screen.tab, screen.pushed)

internal fun tabBarTitle(bar: TabBar): String? =
    tabTitle(bar.categories, bar.index, bar.pushed)

internal fun minimalTabRows(rows: List<MainRow>): List<NxRow> = rows.map { NxRow(mainRowName(it)) }

internal fun mainRowName(r: MainRow): String = when (r) {
    is MainRow.Pin -> r.entry.game.shownName
    is MainRow.Shelf -> r.entry.game.shownName
    is MainRow.System -> r.system.displayName
    is MainRow.Collection -> r.name
    is MainRow.Tool -> r.row.label
    is MainRow.PinnedTool -> r.row.label
    is MainRow.Continue, MainRow.PickAGame, MainRow.MonthCard, MainRow.AllGames, MainRow.ShowOthers, is MainRow.MoreTools -> homeOnly(r)
}

internal fun mainRowHasMenu(row: MainRow?, category: MenuCategory?, homeShown: Boolean = true): Boolean = when (row) {
    is MainRow.Continue, is MainRow.Pin, is MainRow.Shelf, is MainRow.PinnedTool, is MainRow.Collection -> true
    // Without the Home tab only an app has an item left, Remove from Apps ([ContextMenus.toolItems]).
    is MainRow.Tool -> row.row.kind != ToolKind.KIDS_LOCK && category != MenuCategory.APPS && (homeShown || row.row.kind == ToolKind.APP)
    else -> false
}

internal fun topIconsCoverHints(touchscreen: Boolean, topIcons: List<TopIconAction>): Boolean =
    touchscreen && topIcons.any { it.art == Res.drawable.nav_icon_recent || it.art == Res.drawable.nav_icon_search }

internal fun mainMenuHints(
    row: MainRow?,
    category: MenuCategory?,
    tabMenu: Boolean,
    netplay: Boolean,
    canSearch: Boolean,
    hasTopIcons: Boolean,
    details: String? = null,
    pushed: Boolean = false,
    homeShown: Boolean = true,
    homeOpens: Boolean = false,   // Home Grid and Carousel: A's own word leads
    resumes: Boolean = false,
): List<Hint> = buildList {
    if (homeOpens) homeOpensWord(row, resumes)?.let { add(Hint(NxButton.A, it)) }
    if (row is MainRow.System || row is MainRow.Collection || row is MainRow.Tool) add(Hint(NxButton.A, "Open"))
    if (tabMenu || mainRowHasMenu(row, category, homeShown)) add(Hint(NxButton.MENU, "Options"))
    details?.let { add(Hint(NxButton.X, it)) }
    if (category == MenuCategory.HOME && netplay) add(Hint(NxButton.Y, "Netplay"))
    if (!hasTopIcons) {
        add(Hint(NxButton.SELECT, "Recent"))
        if (canSearch) add(Hint(NxButton.START, "Search"))
    }
    if (pushed) add(Hint(NxButton.B, "Back"))
}

/** What A does on Home's [row]; [resumes]: its game has a save A resumes. */
private fun homeOpensWord(row: MainRow?, resumes: Boolean): String? = when (row) {
    null -> null
    is MainRow.Continue, is MainRow.Pin, is MainRow.Shelf -> if (resumes) "Resume" else "Play"
    MainRow.ShowOthers -> "Swap"
    else -> "Open"
}

internal fun mainRowLaunchesGame(row: MainRow?): Boolean = row is MainRow.Continue || row is MainRow.Pin || row is MainRow.Shelf

/** Games and Home pinned tiles/cards require a second tap to open so stray taps never launch; folders and tools open on one tap. */
internal fun mainRowTakesTwoTaps(row: MainRow?): Boolean = mainRowLaunchesGame(row) || row is MainRow.PinnedTool || homeSquare(row)

private fun homeSquare(row: MainRow?): Boolean =
    row == MainRow.MonthCard || row == MainRow.AllGames || row == MainRow.ShowOthers || row is MainRow.MoreTools

@Composable
private fun TopScreenButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    Box(
        modifier.size(52.dp).clip(CircleShape).nxPress(onClick).background(colors.main, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(Res.drawable.nav_icon_top_screen), contentDescription = "Top screen",
            modifier = Modifier.size(26.dp), colorFilter = ColorFilter.tint(colors.background),
        )
    }
}
