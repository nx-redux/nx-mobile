package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.TitlePage
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.components.CentredNote
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.HintTouch
import com.nxredux.mobile.ui.components.LocalHasTouchscreen
import com.nxredux.mobile.ui.components.LocalNxHintBarEnd
import com.nxredux.mobile.ui.components.LocalNxHintBarHeight
import com.nxredux.mobile.ui.components.LocalNxHintBarStart
import com.nxredux.mobile.ui.components.LocalNxTapOpens
import com.nxredux.mobile.ui.components.NxHintBar
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxTapNeverOpens
import com.nxredux.mobile.ui.components.TopIconAction
import com.nxredux.mobile.ui.components.launcherTopActions
import com.nxredux.mobile.ui.components.menuTitleStyle
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.touchIcons
import com.nxredux.mobile.ui.components.touchOnly
import com.nxredux.mobile.ui.games.LocalCaptionTap
import com.nxredux.mobile.ui.layouts.CarouselGrounds
import com.nxredux.mobile.ui.layouts.FramedListScreen
import com.nxredux.mobile.ui.layouts.FramedMinimalScreen
import com.nxredux.mobile.ui.layouts.GameCaption
import com.nxredux.mobile.ui.layouts.GameCarouselRow
import com.nxredux.mobile.ui.layouts.GamesGridScreen
import com.nxredux.mobile.ui.layouts.HomeFace
import com.nxredux.mobile.ui.layouts.HomeFrame
import com.nxredux.mobile.ui.layouts.LauncherChrome
import com.nxredux.mobile.ui.layouts.LayoutGlyphSpec
import com.nxredux.mobile.ui.layouts.LayoutToggles
import com.nxredux.mobile.ui.layouts.LocalBottomHints
import com.nxredux.mobile.ui.layouts.LocalCarouselBoxSlack
import com.nxredux.mobile.ui.layouts.LocalGameCaption
import com.nxredux.mobile.ui.layouts.LocalLauncherChrome
import com.nxredux.mobile.ui.layouts.LocalMinimalPage
import com.nxredux.mobile.ui.layouts.LocalTopRow
import com.nxredux.mobile.ui.layouts.MINIMAL_MORPH_MS
import com.nxredux.mobile.ui.layouts.MinimalFlight
import com.nxredux.mobile.ui.layouts.MinimalMorphEasing
import com.nxredux.mobile.ui.layouts.MinimalSelected
import com.nxredux.mobile.ui.layouts.MorphText
import com.nxredux.mobile.ui.layouts.TabletGameDetails
import com.nxredux.mobile.ui.layouts.TabletGameFacts
import com.nxredux.mobile.ui.layouts.carouselBox
import com.nxredux.mobile.ui.layouts.carouselCardAspect
import com.nxredux.mobile.ui.layouts.homeCarouselBoxSlack
import com.nxredux.mobile.ui.layouts.homeFrameHere
import com.nxredux.mobile.ui.layouts.homeUnits
import com.nxredux.mobile.ui.layouts.morphPlace
import com.nxredux.mobile.ui.layouts.tvCarouselBox
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * A mixed list's second line: the tag as the handheld names it (GPGX_SMS shows as GPGX, CoreRegistry.handheldTag), then an
 * extra copy's folder ("DC · My Dreamcast"); Unassigned shows its dir.
 */
internal fun tagLine(listed: Listed): String? =
    if (listed.system.unassigned) listed.game.subtitle
    else listOfNotNull(CoreRegistry.handheldTag(listed.system.tag), listed.game.subtitle).joinToString(" · ")

/**
 * Whether a list of [source] shows each game's console tag ([tagLine]): only the hidden list and a search's results.
 * The Games tab's title names the selected game's console instead ([gamesTabTitle]).
 */
internal fun listShowsConsoleTag(source: ListSource): Boolean = source == ListSource.Hidden || source is ListSource.Search

/**
 * A game list's List rows: each game's name, its second line (a mixed list's console tag with [showTag], else an extra
 * copy's folder) and its badge as the row's tag.
 */
internal fun gameListRows(entries: List<Listed>, showTag: Boolean): List<NxRow> =
    entries.map { NxRow(it.shown, secondary = if (showTag) tagLine(it) else it.game.subtitle, tag = it.game.badge) }

/** A game list's Minimal names: the name and the badge alone (Minimal shows nothing else), the badge as List's rows carry it. */
internal fun gameMinimalRows(entries: List<Listed>): List<NxRow> = entries.map { NxRow(it.shown, tag = it.game.badge) }

/**
 * Game list screen (Games tab, console/collection lists, search, and hidden list).
 * Selection-dependent inputs are lambdas read only at leaf scopes to avoid full-screen recomposition.
 */
@Composable
fun GameListScreen(
    title: String, entries: List<Listed>, selectedIndex: () -> Int,
    canResume: () -> Boolean = { false }, menuAvailable: Boolean = false, canOpen: () -> Boolean = { true }, openLabel: String = "Open",
    canNetplay: () -> Boolean = { false },
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier,
    onHint: ((NxButton) -> Unit)? = null, onLongPress: ((Int) -> Unit)? = null,
    showTag: Boolean = false,
    consoleList: Boolean = false,
    emptyText: String? = null,
    info: () -> List<InfoLine> = { emptyList() },
    style: MenuStyle = MenuStyle.LIST,
    orientation: MenuOrientation = MenuOrientation.HORIZONTAL,
    alignment: VerticalListAlignment = VerticalListAlignment.LEFT,
    onGridLayout: (Int) -> Unit = {},
    onPageRows: ((Int) -> Unit)? = null,
    layoutKey: Any? = null,
    artBox: Boolean = false,
    carouselArt: CarouselArt = CarouselArt.DEFAULT,
    gridArt: GridArt = GridArt.DEFAULT,
    onSearch: (() -> Unit)? = null,
    onLayout: (() -> Unit)? = null,
    layoutOpen: Boolean = false,
    layoutGlyph: LayoutGlyphSpec? = null,
    onPanel: (() -> Unit)? = null,
    panelOn: () -> Boolean = { true },
    panelOpen: Boolean = false,
    panelDual: Boolean = false,
    headerInfo: (() -> List<InfoLine>)? = null,
    captionLayoutInfo: (() -> List<InfoLine>)? = null,
    synopsis: () -> String? = { null },
    tablet: TabletGameFacts? = null,
    onFrame: (HomeFrame) -> Unit = {},
    minimalOpening: MinimalOpening? = null,
    jumpHint: Boolean = false,
    tabRow: (@Composable (hints: State<List<Hint>>) -> Unit)? = null,
    topTabs: (@Composable (iconCount: Int) -> Unit)? = null,
    onKidsLock: (() -> Unit)? = null,
    titleFor: (() -> String)? = null,
) {
    val index = rememberUpdatedState(selectedIndex)
    val resume = rememberUpdatedState(canResume)
    val open = rememberUpdatedState(canOpen)
    val netplay = rememberUpdatedState(canNetplay)
    val panel = rememberUpdatedState(panelOn)
    val panelLatest = remember { { panel.value() } }
    val netplayHint = LocalLauncherChrome.current.netplayHint
    val panelHint = onPanel != null
    val hints = remember(menuAvailable, openLabel, netplayHint, panelHint, jumpHint, panelDual) {
        derivedStateOf(structuralEqualityPolicy()) {
            gameListHints(menuAvailable, panelHint && panel.value(), netplayHint && netplay.value(), open.value(), resume.value(), openLabel, jumpHint, panelLabel(panelDual))
        }
    }
    CompositionLocalProvider(LocalNxTapOpens provides NxTapNeverOpens) {
        GameListFrame(
            title, style, hints, { index.value() }, dataKey = listOf(entries, showTag, carouselArt), orientation = orientation, alignment = alignment, consoleList = consoleList,
            gridTiles = { gameGridTiles(entries, carouselArt) }, backdropGames = { backdropGames(entries, carouselArt) },
            cardAspect = carouselCardAspect(carouselArt),
            listRows = { gameListRows(entries, showTag) },
            minimalRows = { gameMinimalRows(entries) },
            captionTitle = { entries.getOrNull(index.value())?.shown },
            captionBadge = { entries.getOrNull(index.value())?.game?.badge },
            onSelect = onSelect, onOpen = onOpen, modifier = modifier, onHint = onHint, onLongPress = onLongPress,
            info = info, onPageRows = onPageRows, layoutKey = layoutKey,
            emptyText = emptyText.takeIf { entries.isEmpty() }, artBox = artBox,
            onSearch = onSearch, onLayout = onLayout, layoutOpen = layoutOpen, layoutGlyph = layoutGlyph,
            onPanel = onPanel, panelOn = panelLatest, panelOpen = panelOpen, minimalOpening = minimalOpening,
            tabRow = tabRow, topTabs = topTabs, onKidsLock = onKidsLock, titleFor = titleFor, panelDual = panelDual, headerInfo = headerInfo,
            captionLayoutInfo = captionLayoutInfo, synopsis = synopsis, tablet = tablet, onFrame = onFrame, entryAt = { entries.getOrNull(it) }, placeOf = { placeLabel(index.value(), entries.size) },
            homeGrid = {
                val games = LocalLauncherChrome.current.toggles.title(TitlePage.GAMES)
                val countShown = games.count
                GamesGridScreen(
                    entries, { index.value() }, onSelect, onOpen, onLongPress, onGridLayout, headerInfo ?: info,
                    { if (tabRow != null && countShown) placeLabel(index.value(), entries.size) else null },
                    layoutKey = layoutKey, art = gridArt, console = tabRow != null, nameShown = games.name, consoleShown = games.console,
                    header = gamesHeaderShown(tabRow != null, games, LocalLauncherChrome.current.toggles.games), tablet = tablet, onFrame = onFrame,
                )
            },
        )
    }
}

/**
 * A game list's hints, in order: [jump] (the Games tab: L2 / R2 jump by letter, hinted on R2) first, then MENU Options ([menuAvailable]),
 * X and the Details panel's name, [panelLabel] ([panel]: the panel offered on the highlighted game), Y Netplay ([netplay]:
 * the hint shown and the game has it), B Back, and A [openLabel] or Resume ([resume]) when the highlighted game can be
 * opened ([canOpen]). The Games tab keeps B Back only while pushed ([gamesTabHintCandidates]).
 */
internal fun gameListHints(
    menuAvailable: Boolean, panel: Boolean, netplay: Boolean, canOpen: Boolean, resume: Boolean, openLabel: String, jump: Boolean,
    panelLabel: String,
): List<Hint> = buildList {
    if (jump) add(Hint(NxButton.R2, "Jump"))   // R2 alone: at the top, L2 has no letter to go back to
    if (menuAvailable) add(Hint(NxButton.MENU, "Options"))
    if (panel) add(Hint(NxButton.X, panelLabel))
    if (netplay) add(Hint(NxButton.Y, "Netplay"))
    add(Hint(NxButton.B, "Back"))
    // A resumes a game's save state. An unassigned game has no emulator yet: Options is the only action.
    if (canOpen) add(Hint(NxButton.A, if (resume) "Resume" else openLabel))
}

/** The Games tab's row hints by priority, of what its list offers ([gameListHints]): Options, Netplay, the panel, Jump. */
private val GAMES_TAB_HINT_PRIORITY = listOf(NxButton.MENU, NxButton.Y, NxButton.X, NxButton.R2)

/** The most hints the Games tab's row shows beside its tab words. */
internal const val GAMES_TAB_MAX_HINTS = 3

/**
 * The hints the Games tab's row may show, most wanted first: of what its list [offered] ([gameListHints], so each shows
 * on the console list's own conditions), Options, Netplay, the panel, then Jump, at most [GAMES_TAB_MAX_HINTS]. A opens
 * by its own tap, so it is left to the list. B Back only on a [pushed] hidden tab, where B goes back, and least wanted:
 * the tab itself is the main menu, where B does nothing.
 */
internal fun gamesTabHintCandidates(offered: List<Hint>, pushed: Boolean = false): List<Hint> =
    GAMES_TAB_HINT_PRIORITY.mapNotNull { b -> offered.firstOrNull { it.button == b } }.take(GAMES_TAB_MAX_HINTS) +
        if (pushed) listOf(Hint(NxButton.B, "Back")) else emptyList()

@Composable
internal fun GameListFrame(
    title: String, style: MenuStyle, hints: State<List<Hint>>, selectedIndex: () -> Int, dataKey: Any?,
    gridTiles: () -> List<GridTile>, backdropGames: () -> List<BackdropGame>,
    listRows: () -> List<NxRow>, captionTitle: () -> String?, minimalRows: () -> List<NxRow> = listRows,
    captionBadge: () -> String? = { null },
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier,
    onHint: ((NxButton) -> Unit)? = null, onLongPress: ((Int) -> Unit)? = null,
    consoleList: Boolean = false,
    info: () -> List<InfoLine> = { emptyList() },
    onPageRows: ((Int) -> Unit)? = null,
    layoutKey: Any? = null,
    orientation: MenuOrientation = MenuOrientation.HORIZONTAL,
    alignment: VerticalListAlignment = VerticalListAlignment.LEFT,
    emptyText: String? = null,
    artBox: Boolean = false,
    recentIcon: Boolean = true,
    onSearch: (() -> Unit)? = null, onLayout: (() -> Unit)? = null, layoutOpen: Boolean = false,
    layoutGlyph: LayoutGlyphSpec? = null,
    onPanel: (() -> Unit)? = null, panelOpen: Boolean = false,
    panelOn: () -> Boolean = { true },
    minimalOpening: MinimalOpening? = null,
    tabRow: (@Composable (hints: State<List<Hint>>) -> Unit)? = null,
    topTabs: (@Composable (iconCount: Int) -> Unit)? = null,
    onKidsLock: (() -> Unit)? = null,
    titleFor: (() -> String)? = null,
    placeOf: () -> String? = { null },
    panelDual: Boolean = false,
    headerInfo: (() -> List<InfoLine>)? = null,
    captionLayoutInfo: (() -> List<InfoLine>)? = null,
    synopsis: () -> String? = { null },
    tablet: TabletGameFacts? = null,
    onFrame: (HomeFrame) -> Unit = {},
    entryAt: (Int) -> Listed? = { null },
    homeGrid: (@Composable () -> Unit)? = null,
    cardAspect: Float = 1f,
) {
    val chrome = LocalLauncherChrome.current
    val tabbed = tabRow != null
    val titleOf = remember(title, titleFor) { titleFor ?: { title } }
    val titleShown = chrome.toggles.listTitle(consoleList)
    val gameTitle = chrome.toggles.title(TitlePage.GAMES)
    val gameNameShown = gameTitle.name
    val touch = touchOnly()
    val touchscreen = LocalHasTouchscreen.current
    val panelNow = remember(panelOn) { derivedStateOf(structuralEqualityPolicy()) { panelOn() } }
    val iconHints = remember(hints, touch) {
        derivedStateOf(structuralEqualityPolicy()) { if (touch) hints.value.filter { it.touch is HintTouch.Icon } else emptyList() }
    }
    val small = smallScreen()
    val upright = heldUpright()
    val titleIcons = remember(iconHints, onHint, recentIcon, touch, touchscreen, onSearch, onLayout, layoutOpen, onPanel, panelNow, panelOpen, onKidsLock, layoutGlyph, panelDual, small, upright, chrome.toggles) {
        derivedStateOf {
            gameListTitleIcons(
                iconHints.value, onHint, recentIcon, touch, touchscreen, onSearch, onLayout, layoutOpen, onPanel?.takeIf { panelNow.value }, panelOpen, onKidsLock, layoutGlyph,
                panelDual = panelDual, layoutOnly = topIconsLayoutOnly(small, upright), toggles = chrome.toggles,
            )
        }
    }
    val barHints = { hints.value }
    val captionTap = remember(onPanel, panelNow) { derivedStateOf { onPanel?.takeIf { panelNow.value } } }
    val minimalSelected = remember { MinimalSelected() }
    val pageBox = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val minimalPage = LocalMinimalPage.current
    val flight = remember { minimalPage?.morph?.name.takeIf { style == MenuStyle.MINIMAL && minimalPage?.arriving(NavMotion.MINIMAL_FORWARD, "flight") == true } }
    val flown = remember { Animatable(if (flight != null) 0f else 1f) }
    LaunchedEffect(flown) { if (flown.value < 1f) flown.animateTo(1f, tween(MINIMAL_MORPH_MS, easing = MinimalMorphEasing)) }
    val titleText = remember { arrayOfNulls<LayoutCoordinates>(1) }
    if (!titleShown.name) SideEffect { if (minimalPage?.live?.value == true) minimalPage.morph.title = null }
    val inset = nxPageInset()
    val bottomHints = !(chrome.emptyBarRoom || chrome.noBar)
    val topRow = chrome.toggles.let { t ->
        t.topRowShown(
            words = if (tabbed) t.tabWords || t.tabName else titleShown.name || titleShown.count,
            touchscreen = touchscreen, small = topIconsLayoutOnly(small, upright), kidsLock = onKidsLock != null,
            details = onPanel != null && t.detailsIcon,
        )
    }
    CompositionLocalProvider(LocalTopRow provides topRow, LocalCaptionTap provides captionTap, LocalNxHintBarStart provides inset.start, LocalNxHintBarEnd provides inset.end, LocalNxHintBarHeight provides menuBarHeight(), LocalBottomHints provides bottomHints) {
        Box(modifier.fillMaxSize().onGloballyPositioned { pageBox[0] = it }) {
            Column(Modifier.fillMaxSize().padding(top = menuTopRowRoom())) {
                when (style) {
                    MenuStyle.GRID -> if (homeGrid != null) Box(Modifier.weight(1f)) { homeGrid() }
                    MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> {
                        val cardArt = style == MenuStyle.CAROUSEL
                        val tiles = if (cardArt) remember(dataKey) { gridTiles() } else emptyList()
                        val games = if (!cardArt) remember(dataKey) { backdropGames() } else emptyList()
                        val count = if (cardArt) tiles.size else games.size
                        val statsLine = headerInfo ?: info
                        val captionLine = headerInfo ?: NoCaptionLine
                        val vertical = orientation == MenuOrientation.VERTICAL
                        FramedRow(consoleOver(tabbed, titleOf, gameTitle.console), synopsis, chrome.toggles.games.description, captionLayoutInfo, gameNameShown, gameCaptionEmpty(tabbed, gameTitle, chrome.toggles.games), tablet, onFrame, entryAt, vertical, selectedIndex, count) { m ->
                            GameCarouselRow(
                                cardArt = cardArt,
                                vertical = vertical,
                                tiles = { tiles },
                                games = { games },
                                selection = selectedIndex,
                                onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = info, horizontalCaptionInfo = statsLine,
                                captionBadge = captionBadge, captionLine = captionLine, captionLayoutInfo = captionLayoutInfo,
                                modifier = m, layoutKey = layoutKey, alignment = alignment,
                                cardAspect = cardAspect, onPageRows = onPageRows,
                            )
                        }
                    }
                    MenuStyle.MINIMAL -> {
                        val names = remember(dataKey) { minimalRows() }
                        FramedMinimalScreen(
                            names, selectedIndex, onSelect, onOpen, onLongPress, onHint, minimalSelected,
                            Modifier.weight(1f), layoutKey = layoutKey, leaving = minimalOpening != null,
                            tapOpens = LocalNxTapOpens.current, onPageRows = onPageRows, onFrame = onFrame,
                        )
                    }
                    MenuStyle.LIST -> {
                        val rows = remember(dataKey) { listRows() }
                        FramedListScreen(
                            rows, selectedIndex, onSelect, onOpen, onLongPress,
                            Modifier.weight(1f), artBox = artBox, onPageRows = onPageRows, onFrame = onFrame,
                        )
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(bottom = menuEdge())) {
                if (tabRow != null) tabRow(hints)
                else if (bottomHints) WithHints(barHints) { shown -> NxHintBar(shown, Modifier.height(menuBarHeight()), onHint = onHint, scrim = Color.Transparent) }
            }
            if (!tabbed) WithTitle(titleOf) { title ->
                val titleStyle = menuTitleStyle()
                val landing = Modifier.onGloballyPositioned {
                    titleText[0] = it
                    if (minimalPage?.live?.value == true && titleShown.name) morphPlace(it).let { (at, sc) -> minimalPage.morph.title = MorphText(title, at, it.size.width.toFloat(), sc, titleStyle) }
                }.graphicsLayer { alpha = if (flown.value < 1f) 0f else 1f }
                MenuTopRow(
                    emptyList(), 0, {}, if (titleShown.name) title else "", null, titleIcons.value.size, titleModifier = landing,
                    titlePlace = { if (titleShown.count) TitlePlace(placeOf, titleStyle, lead = titleShown.name) { flown.value >= 1f } },
                )
            }
            if (topTabs != null) WithIconCount(titleIcons, topTabs)
            TitleIcons(titleIcons)
            emptyText?.let { CentredNote(it, Modifier.fillMaxSize()) }
            // The folder's name landing in the title (none with the name hidden: it fades where it was).
            if (flight != null && flown.value < 1f) WithTitle(titleOf) { title ->
                MinimalFlight(flight, title, menuTitleStyle(), { titleText[0]?.takeIf { it.isAttached && titleShown.name }?.let(::morphPlace) }, { flown.value }, { pageBox[0] })
            }
        }
    }
}

internal fun gameListTitleIcons(
    hints: List<Hint>, onHint: ((NxButton) -> Unit)?, recentIcon: Boolean, touch: Boolean,
    touchscreen: Boolean = false, onSearch: (() -> Unit)? = null, onLayout: (() -> Unit)? = null, layoutOpen: Boolean = false,
    onPanel: (() -> Unit)? = null, panelOpen: Boolean = false,
    onKidsLock: (() -> Unit)? = null,
    layoutGlyph: LayoutGlyphSpec? = null,
    panelDual: Boolean = false,
    layoutOnly: Boolean = false,
    toggles: LayoutToggles = LayoutToggles.ALL,
): List<TopIconAction> = launcherTopActions(
    onHint = onHint, recent = recentIcon, onKidsLock = onKidsLock, onLayout = onLayout, layoutOpen = layoutOpen,
    layoutGlyph = layoutGlyph, layoutOnly = layoutOnly, onPanel = onPanel, panelOpen = panelOpen,
    panelLabel = panelLabel(panelDual), panelDual = panelDual, toggles = toggles, touchscreen = touchscreen,
    onSearch = onSearch, extraIcons = if (touch && onHint != null) hints.touchIcons(onHint) else emptyList(),
)

private val NoCaptionLine: () -> List<InfoLine> = { emptyList() }

@Composable
private fun BoxScope.TitleIcons(titleIcons: State<List<TopIconAction>>) = MenuTopIcons(titleIcons.value)

@Composable
private fun WithIconCount(titleIcons: State<List<TopIconAction>>, content: @Composable (Int) -> Unit) = content(titleIcons.value.size)

@Composable
private fun WithHints(hints: () -> List<Hint>, content: @Composable (List<Hint>) -> Unit) = content(hints())

private fun consoleOver(tabbed: Boolean, titleOf: () -> String, shown: Boolean): (() -> String?)? =
    if (!tabbed || !shown) null else titleOf

@Composable
private fun WithTitle(titleOf: () -> String, content: @Composable (String) -> Unit) = content(titleOf())

@Composable
private fun TitlePlace(placeOf: () -> String?, titleStyle: TextStyle, lead: Boolean, landed: () -> Boolean) {
    val place = placeOf() ?: return
    Text(
        (if (lead) "   " else "") + place, style = titleStyle.copy(color = LocalNxColors.current.hint), maxLines = 1, softWrap = false,
        modifier = Modifier.graphicsLayer { alpha = if (landed()) 1f else 0f },
    )
}

internal fun bottomRowRoomPx(rowPx: Int, roomPx: Int?): Int = roomPx ?: rowPx

internal fun Modifier.bottomRowRoom(room: Dp?): Modifier = layout { m, c ->
    val p = m.measure(c)
    val h = bottomRowRoomPx(p.height, room?.roundToPx())
    layout(p.width, h) { p.place(0, h - p.height) }
}

@Composable
private fun ColumnScope.FramedRow(
    over: (() -> String?)?, synopsis: () -> String?, synopsisShown: Boolean, layoutInfo: (() -> List<InfoLine>)?, nameShown: Boolean,
    empty: Boolean, tablet: TabletGameFacts?, onFrame: (HomeFrame) -> Unit, entryAt: (Int) -> Listed?,
    vertical: Boolean, index: () -> Int, count: Int, body: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.weight(1f)) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        LaunchedEffect(frame, onFrame) { onFrame(frame) }
        val u = remember(frame) { homeUnits(frame) }
        val tv = tablet != null && u.face == HomeFace.TV
        CompositionLocalProvider(
            LocalGameCaption provides GameCaption(over, oneRow = false, synopsis = synopsis, hidden = tv, synopsisShown = synopsisShown, layoutInfo = layoutInfo, nameShown = nameShown, empty = empty),
            LocalCarouselBoxSlack provides if (tv) 0f else homeCarouselBoxSlack(u, hasTools = false),
        ) {
            body(if (tv) tvCarouselBox(u, hasDock = false) else carouselBox(u, hasTools = false))
        }
        CarouselGrounds(u, hasTools = false, vertical && !tv, index, count)
        if (tv) entryAt(index())?.let { TabletGameDetails(it, tablet, u) }
    }
}

/** Picks the first non-empty group for the one-line header: Play time, then Details, then Achievements. */
internal fun gameListHeaderLine(facts: List<InfoLine>): List<InfoLine> {
    val time = facts.filter { it.kind == InfoKind.TIME }
    val details = facts.filter { it.kind == InfoKind.GENRE || it.kind == InfoKind.RELEASE }
    val ra = facts.filter { it.kind == InfoKind.ACHIEVEMENTS || it.kind == InfoKind.NEXT }
    return time.ifEmpty { details }.ifEmpty { ra }
}

internal fun gameListHeaderFor(gameInfo: Map<String, GameInfo>, now: Long, game: GameEntry?, meta: GameMeta, shown: com.nxredux.mobile.ui.layouts.InfoShown): List<InfoLine> =
    game?.let { gameListHeaderLine(shownInfo(gameInfoFor(gameInfo, now, it, full = true, meta), shown)) }.orEmpty()

internal fun gamesHeaderShown(tab: Boolean, title: com.nxredux.mobile.ui.layouts.TitleShown, info: com.nxredux.mobile.ui.layouts.InfoShown): Boolean =
    title.name || tab && (title.count || title.console) || info.details || info.achievements || info.playTime

internal fun gameCaptionEmpty(tab: Boolean, title: com.nxredux.mobile.ui.layouts.TitleShown, info: com.nxredux.mobile.ui.layouts.InfoShown): Boolean =
    !title.name && !(tab && title.console) && !info.details && !info.achievements && !info.playTime && !info.description

internal fun gameListChrome(chrome: LauncherChrome, dual: Boolean): LauncherChrome =
    if (dual) chrome.copy(toggles = chrome.toggles.copy(games = com.nxredux.mobile.ui.layouts.InfoShown.NONE)) else chrome

internal fun gameListPanelIcon(available: Boolean, dual: Boolean, info: GameInfo?): Boolean = available && (!dual || hasRaSet(info))

internal fun gameListPanelIconAvailable(offered: Boolean, panelShown: Boolean): Boolean = offered && panelShown

internal data class GameListIcons(val search: Boolean, val layout: Boolean)

internal fun gameListIcons(source: ListSource, tab: Boolean, canSearch: Boolean, layoutOptions: Boolean): GameListIcons =
    GameListIcons(search = if (tab) canSearch else source.searchable, layout = layoutOptions)

internal fun gamesTabTitle(entries: List<Listed>, index: Int): String {
    val system = entries.getOrNull(index)?.system ?: return ListSource.AllGames.title
    return ListSource.Console(system).title.ifBlank { CoreRegistry.handheldTag(system.tag) }
}

internal const val SMALL_SCREEN_MAX_H = 360f

@Composable
internal fun smallScreen(): Boolean {
    val px = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
    return with(androidx.compose.ui.platform.LocalDensity.current) { px.toDp().value } < SMALL_SCREEN_MAX_H
}
