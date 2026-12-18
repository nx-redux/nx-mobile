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
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.nx.FramedListScreen
import com.nxredux.mobile.ui.nx.FramedMinimalScreen
import com.nxredux.mobile.ui.nx.TabCarouselScreen
import com.nxredux.mobile.ui.nx.TabGridScreen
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
import androidx.compose.foundation.layout.BoxScope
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
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.ui.nx.NxTopIcons
import com.nxredux.mobile.ui.nx.NxOverlayExit
import com.nxredux.mobile.ui.nx.launcherTopActions
import com.nxredux.mobile.ui.nx.TopIconAction
import com.nxredux.mobile.ui.nx.LayoutGlyphSpec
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
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.rememberCarouselEnds
import com.nxredux.mobile.ui.nx.splitWindow
import com.nxredux.mobile.ui.nx.tabSwipe
import com.nxredux.mobile.ui.nx.pageFixed
import androidx.compose.foundation.background
import com.nxredux.mobile.ui.nx.nxHintLabelSize

/**
 * Main menu shell for Home, Consoles, Collections, and Apps tabs.
 * Selection-dependent inputs ([selectedIndex], [canNetplay]) are lambdas read only at leaf scopes.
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
    onKidsLock: (() -> Unit)? = null,
    onTopScreen: (() -> Unit)? = null,
    canNetplay: () -> Boolean = { false },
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
    val topRow = shown.toggles.topRowShown(
        words = mainMenuTitle(screen) != null || shown.toggles.tabWords || shown.toggles.tabName,
        touchscreen = LocalHasTouchscreen.current, small = topIconsLayoutOnly(smallScreen(), heldUpright()), kidsLock = onKidsLock != null,
        details = home && shown.toggles.detailsIcon,
    )
    val minimalSelected = remember { MinimalSelected() }
    CompositionLocalProvider(LocalLauncherChrome provides chrome, LocalFooterMode provides FooterMode.BUTTONS, LocalTopRow provides topRow) {
        val tablet = settingsTablet(splitWindow())
        val swipeModifier = modifier.fillMaxSize().menuTabSwipe(
            enabled = screen.tabs.size > 1 && screen.menu == null && screen.search == null && screen.layoutMenu == null && homeSheet == null,
            style = style, orientation = orientation, selection = selection,
            itemCount = { if (home) homeGridEnd(rows, tablet) else rows.size },
            onTabSwipe = onTabSwipe, allowVerticalSwipe = !home,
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
            val homeTools = home && rows.any { it is MainRow.PinnedTool || it is MainRow.MoreTools }
            Column(Modifier.fillMaxSize().padding(top = menuTopRowRoom())) {
                val tapOpens = remember(rows) { { i: Int -> !mainRowTakesTwoTaps(rows.getOrNull(i)) } }
                CompositionLocalProvider(LocalNxTapOpens provides tapOpens, LocalBottomHints provides homeHints) {
                    val iconsRoom = mainMenuIconsRoom(topIcons.isNotEmpty())
                    if (home) {
                        when (style) {
                            MenuStyle.LIST -> HomeListScreen(
                                rows, selection, homeView, onSelect, onOpen, onLongPress, onHomeLayout,
                                Modifier.weight(1f), tabMenu = tabMenu, iconsRoom = iconsRoom, layoutKey = layoutKey, artBox = homeListBoxed,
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
                                landscape = homeGridLandscape,
                            )
                        }
                        return@CompositionLocalProvider
                    }
                    if (screen.category == MenuCategory.APPS) {
                        val kidTiles = remember(rows) { rows.mapNotNull { r -> (r as? MainRow.Tool)?.row?.let { t -> t.appId?.let { KidsTile(it, t.label) } } } }
                        KidsTileGrid(
                            kidTiles, selection(), { i -> onSelect(i); onOpen(i) }, onGridLayout,
                            Modifier.weight(1f).padding(top = iconsRoom, bottom = iconsRoom),
                        )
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
                alone = !(home && homeTools),
            ) {
                val currentRow by remember(rows, selection) { derivedStateOf { rows.getOrNull(selection()) } }
                val netplayNow by remember(canNetplay) { derivedStateOf { canNetplay() } }
                remember(currentRow, screen.category, tabMenu, shown.netplayHint, netplayNow, canSearch, hasTopIcons, onPanel != null, panelLabel, screen.pushed) {
                    mainMenuHints(currentRow, screen.category, tabMenu, shown.netplayHint && netplayNow, canSearch, hasTopIcons, details = panelLabel.takeIf { home && onPanel != null }, pushed = screen.pushed)
                }
            }
            MenuTopRow(words.labels, words.selected, onWord, title, onTabMenu, topIcons.size)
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
internal fun menuBarHeight(): Dp = if (LocalControllerConnected.current || LocalInSkin.current) MENU_FRAMED_ROW_HEIGHT else MENU_TAB_ROW_HEIGHT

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
internal fun ScreenEdges() {
    val edge = screenFrame()
    val ground = LocalNxColors.current.background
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

internal fun gridTabTitleShown(dual: Boolean): Boolean = !dual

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
    allowVerticalSwipe: Boolean = true,
): Modifier {
    val carousel = MenuStyles.isCarousel(style)
    val swipeable = !carousel || (orientation == MenuOrientation.VERTICAL && allowVerticalSwipe)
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
    is MainRow.Continue, MainRow.PickAGame, MainRow.MonthCard, MainRow.MostPlayedCard, MainRow.AllGames, is MainRow.MoreTools -> homeOnly(r)
}

internal fun mainRowHasMenu(row: MainRow?, category: MenuCategory?): Boolean = when (row) {
    is MainRow.Continue, is MainRow.Pin, is MainRow.Shelf, is MainRow.PinnedTool, is MainRow.Collection -> true
    is MainRow.Tool -> row.row.kind != ToolKind.KIDS_LOCK && category != MenuCategory.APPS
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
): List<Hint> = buildList {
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

internal fun mainRowLaunchesGame(row: MainRow?): Boolean = row is MainRow.Continue || row is MainRow.Pin || row is MainRow.Shelf

/** Games and Home pinned tiles/cards require a second tap to open so stray taps never launch; folders and tools open on one tap. */
internal fun mainRowTakesTwoTaps(row: MainRow?): Boolean = mainRowLaunchesGame(row) || row is MainRow.PinnedTool || homeSquare(row)

private fun homeSquare(row: MainRow?): Boolean =
    row == MainRow.MonthCard || row == MainRow.MostPlayedCard || row == MainRow.AllGames || row is MainRow.MoreTools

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
