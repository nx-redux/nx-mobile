package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.nx.tvListCarouselBox
import com.nxredux.mobile.ui.nx.homeViewBottom
import com.nxredux.mobile.ui.nx.homeTvGridTop
import com.nxredux.mobile.ui.nx.HomeFace
import com.nxredux.mobile.ui.nx.TabletGameDetails
import com.nxredux.mobile.ui.nx.TabletGameFacts
import com.nxredux.mobile.ui.nx.CarouselGrounds
import com.nxredux.mobile.ui.nx.carouselBox
import androidx.compose.foundation.layout.ColumnScope
import com.nxredux.mobile.ui.nx.LocalGameCaption
import com.nxredux.mobile.ui.nx.GameCaption
import com.nxredux.mobile.ui.nx.LocalBottomHints
import com.nxredux.mobile.ui.nx.LocalCarouselBoxSlack
import com.nxredux.mobile.ui.nx.homeCarouselBoxSlack
import androidx.compose.ui.graphics.Color
import com.nxredux.mobile.ui.nx.NxHintBar
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.nxredux.mobile.ui.nx.FramedListFades
import com.nxredux.mobile.ui.nx.FramedListBody
import com.nxredux.mobile.ui.nx.FramedMinimal
import com.nxredux.mobile.ui.nx.homeUnits
import com.nxredux.mobile.ui.nx.homeFrameHere
import com.nxredux.mobile.ui.nx.HOME_GRID_HEADER_PAD
import com.nxredux.mobile.ui.nx.HOME_ICONS_CENTRE
import com.nxredux.mobile.ui.nx.homeStripPitch
import com.nxredux.mobile.ui.nx.homeStripLineH
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.GamesGridScreen
import com.nxredux.mobile.ui.nx.LocalNxHintBarEnd
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.nxModalText
import com.nxredux.mobile.ui.nx.touchOnly
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.ui.nx.touchIcons
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GridArt
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.Dp
import com.nxredux.mobile.ui.nx.HintTouch
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.nx.LauncherChrome
import com.nxredux.mobile.ui.nx.LayoutToggles
import com.nxredux.mobile.ui.nx.NxTopIcons
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import com.nxredux.mobile.ui.nx.TopIconAction
import com.nxredux.mobile.ui.nx.LayoutGlyphSpec
import com.nxredux.mobile.ui.nx.LocalCaptionTap
import com.nxredux.mobile.ui.nx.LocalHasTouchscreen
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nav_icon_layout
import com.nxredux.mobile.shared.res.menu_icon_achievements
import com.nxredux.mobile.shared.res.menu_icon_lock
import com.nxredux.mobile.shared.res.nav_icon_info
import com.nxredux.mobile.shared.res.nav_icon_recent
import com.nxredux.mobile.shared.res.nav_icon_search
import com.nxredux.mobile.ui.nx.LocalLauncherChrome
import com.nxredux.mobile.ui.nx.LocalTopRow
import com.nxredux.mobile.settings.TitlePage
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.LocalNxTapOpens
import com.nxredux.mobile.ui.nx.LocalPortrait
import com.nxredux.mobile.ui.nx.NxBackdrop
import com.nxredux.mobile.ui.nx.NxBackdropStack
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxCarousel
import com.nxredux.mobile.ui.nx.carouselCardAspect
import com.nxredux.mobile.ui.nx.NxCarouselStack
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.NxTapNeverOpens
import com.nxredux.mobile.ui.nx.LocalMinimalPage
import com.nxredux.mobile.ui.nx.MINIMAL_MORPH_MS
import com.nxredux.mobile.ui.nx.MinimalFlight
import com.nxredux.mobile.ui.nx.MinimalMorphEasing
import com.nxredux.mobile.ui.nx.MorphText
import com.nxredux.mobile.ui.nx.menuTitleStyle
import com.nxredux.mobile.ui.nx.morphPlace
import com.nxredux.mobile.ui.nx.MinimalSelected
import com.nxredux.mobile.ui.nx.LocalNxHintBarHeight
import com.nxredux.mobile.ui.nx.LocalNxHintBarStart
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
 * Whether a list of [source] shows each game's console tag ([tagLine]): only a mixed list whose title doesn't name the
 * selected game's console. The Games tab's does ([gamesTabTitle]), a search's and the hidden list's don't.
 */
internal fun listShowsConsoleTag(source: ListSource): Boolean = source == ListSource.Hidden || source is ListSource.Search

/**
 * A game list under its [title] (the console's or collection's name, grey), where the main menu has its tab row. The
 * selection-dependent inputs ([selectedIndex], [canResume], [canOpen], [info]) are lambdas read only where
 * they show (the row or list, the caption, the header, the hints), so a selection change recomposes those alone.
 */
@Composable
fun GameListScreen(
    title: String, entries: List<Listed>, selectedIndex: () -> Int,
    canResume: () -> Boolean = { false }, menuAvailable: Boolean = false, canOpen: () -> Boolean = { true }, openLabel: String = "Open",
    canNetplay: () -> Boolean = { false },   // the selected game has Netplay here: Y opens its sheet
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier,
    onHint: ((NxButton) -> Unit)? = null, onLongPress: ((Int) -> Unit)? = null,
    showTag: Boolean = false,
    consoleList: Boolean = false,   // a console's list ([GameListFrame])
    emptyText: String? = null,            // shown centred when [entries] is empty (a search with no matches)
    info: () -> List<InfoLine> = { emptyList() },   // the selected game's info (gameInfoLines): Carousel's and Backdrop's caption, the header's fallback
    style: MenuStyle = MenuStyle.LIST,    // the game list style
    orientation: MenuOrientation = MenuOrientation.HORIZONTAL,   // the game list orientation (Carousel / Backdrop: Vertical is the stack)
    alignment: VerticalListAlignment = VerticalListAlignment.LEFT,   // Vertical: the stack's side (Layouts → Vertical alignment)
    onGridLayout: (Int) -> Unit = {},   // a Grid reports its column count
    onPageRows: ((Int) -> Unit)? = null,   // a List, Minimal or vertical stack reports the items one screen shows (LEFT / RIGHT page)
    layoutKey: Any? = null,               // the list laid out (its source): a Grid re-reports its columns, a Carousel / Backdrop row snaps, for each
    artBox: Boolean = false,   // Layouts → List art is a boxed picture: the names stop short of it
    carouselArt: CarouselArt = CarouselArt.DEFAULT,   // Layouts → Art type: a Carousel's cards or cut-outs
    gridArt: GridArt = GridArt.DEFAULT,   // Layouts → the Grid's Art type: square or landscape tiles
    onSearch: (() -> Unit)? = null,       // the list can be searched: the Search icon (touchscreens)
    onLayout: (() -> Unit)? = null,       // the Layout icon (touchscreens), opening its dropdown
    layoutOpen: Boolean = false,          // the dropdown is open: its icon lit
    layoutGlyph: LayoutGlyphSpec? = null, // the layout in use, drawn as the Layout icon
    onPanel: (() -> Unit)? = null, // the panel's icon (touchscreens) and X's hint: the Details panel
    panelOn: () -> Boolean = { true },   // [onPanel]'s icon, hint and caption tap show on the highlighted game; read where they show
    panelOpen: Boolean = false,    // the panel is open: its icon lit
    panelDual: Boolean = false,           // two screens: the panel holds the achievements alone, its X hint and icon named so ([panelLabel])
    headerInfo: (() -> List<InfoLine>)? = null,   // the selected game's one line under the title ([gameListHeaderLine])
    captionLayoutInfo: (() -> List<InfoLine>)? = null,   // the selected game's lines a row's card is placed by ([captionLayoutInfo])
    synopsis: () -> String? = { null },   // the selected game's synopsis, for a vertical stack's caption ([StackCaption])
    tablet: TabletGameFacts? = null,   // a tablet: Home's details area over the Grid and the Carousel ([TabletGameDetails])
    onFrame: (HomeFrame) -> Unit = {},   // the Grid's or Carousel's body frame as laid out: whether this page is a tablet's
    minimalOpening: MinimalOpening? = null,   // Minimal: this list's selected row opening as a folder: the others fade
    jumpHint: Boolean = false,            // the Games tab: L2 Jump leads the hints
    // The Games tab: the main menu's bottom row in the hint bar's place, given the hints ([GameListFrame]'s tabRow).
    tabRow: (@Composable (hints: State<List<Hint>>) -> Unit)? = null,
    topTabs: (@Composable (iconCount: Int) -> Unit)? = null,   // the Games tab: the tab words on the top line ([MenuTopRow])
    onKidsLock: (() -> Unit)? = null,     // the Games tab in a Kids play window: the lock icon, as the main menu's
    titleFor: (() -> String)? = null,     // the Games tab: its title as it is now (the highlighted game's console), read where drawn
) {
    val index = rememberUpdatedState(selectedIndex)
    val resume = rememberUpdatedState(canResume)
    val open = rememberUpdatedState(canOpen)
    val netplay = rememberUpdatedState(canNetplay)
    val panel = rememberUpdatedState(panelOn)
    val panelLatest = remember { { panel.value() } }   // one lambda for every recomposition, reading the latest [panelOn]
    val netplayHint = LocalLauncherChrome.current.netplayHint   // Layouts → Netplay hint (hidden, the menu leads with Netplay)
    // Equal hints keep one list, so the hint bar recomposes only when they change (A Resume or Open, showing or not).
    val panelHint = onPanel != null
    val hints = remember(menuAvailable, openLabel, netplayHint, panelHint, jumpHint, panelDual) {
        derivedStateOf(structuralEqualityPolicy()) {
            gameListHints(menuAvailable, panelHint && panel.value(), netplayHint && netplay.value(), open.value(), resume.value(), openLabel, jumpHint, panelLabel(panelDual))
        }
    }
    // Every row launches a game (or, Hidden, unhides one): tap to highlight, tap again to act ([LocalNxTapOpens]) in
    // every style, so a stray tap never plays. Its context menu and dialogs sit outside this and open on one tap.
    CompositionLocalProvider(LocalNxTapOpens provides NxTapNeverOpens) {
        GameListFrame(
            title, style, hints, { index.value() }, dataKey = listOf(entries, showTag, carouselArt), orientation = orientation, alignment = alignment, consoleList = consoleList,
            gridTiles = { gameGridTiles(entries, carouselArt) }, backdropGames = { backdropGames(entries, carouselArt) },
            cardAspect = carouselCardAspect(carouselArt),
            listRows = { entries.map { NxRow(it.shown, secondary = if (showTag) tagLine(it) else it.game.subtitle, tag = it.game.badge) } },
            minimalRows = { entries.map { NxRow(it.shown) } },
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
                    // A console or collection list has the place in its top row, after the title: not again here.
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
    if (jump) add(Hint(NxButton.R2, "Jump"))   // R2: a tap jumps to the next letter (L2's previous does nothing at the top)
    if (menuAvailable) add(Hint(NxButton.MENU, "Options"))
    if (panel) add(Hint(NxButton.X, panelLabel))   // the panel (no touch stand-in: its icon is one)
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

/**
 * A game list's page on Home's frame, in its [style]: the body of [GameListScreen]. A console list's [title] and icons
 * are in the top row ([MenuTopRow]), its hint bar over the bottom row. The Games tab ([tabRow]) has the tab words
 * ([topTabs]) there instead, the highlighted game's console ([titleFor]) over a Carousel's or Backdrop's name, and the main menu's bottom row
 * (given the [hints]). The style's items are built only for the style shown, once per [dataKey]: [gridTiles] (Carousel), [homeGrid] (Grid), [backdropGames] (Backdrop's games row), [listRows] (List; App draws the selected
 * game's screenshot behind it) and [minimalRows] (Minimal: the names alone, on plain black).
 */
@Composable
internal fun GameListFrame(
    title: String, style: MenuStyle, hints: State<List<Hint>>, selectedIndex: () -> Int, dataKey: Any?,
    gridTiles: () -> List<GridTile>, backdropGames: () -> List<BackdropGame>,
    listRows: () -> List<NxRow>, captionTitle: () -> String?, minimalRows: () -> List<NxRow> = listRows,
    captionBadge: () -> String? = { null },   // a pill after the caption's name: the selected game's badge
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier,
    onHint: ((NxButton) -> Unit)? = null, onLongPress: ((Int) -> Unit)? = null,
    consoleList: Boolean = false,   // a console's list: its title follows the Games page's Console ([LayoutToggles.listTitle])
    info: () -> List<InfoLine> = { emptyList() },
    onPageRows: ((Int) -> Unit)? = null,
    layoutKey: Any? = null,
    orientation: MenuOrientation = MenuOrientation.HORIZONTAL,
    alignment: VerticalListAlignment = VerticalListAlignment.LEFT,
    emptyText: String? = null,            // centred over the page (a list with no rows: a search's "No results")
    artBox: Boolean = false,   // List: a boxed List art on the right, the names stopping short of it
    recentIcon: Boolean = true,   // false inside Recent itself: no Recent icon on touch
    onSearch: (() -> Unit)? = null, onLayout: (() -> Unit)? = null, layoutOpen: Boolean = false,   // a game list's Search and Layout icons
    layoutGlyph: LayoutGlyphSpec? = null,   // the layout in use, drawn as the Layout icon
    onPanel: (() -> Unit)? = null, panelOpen: Boolean = false,   // and its icon
    panelOn: () -> Boolean = { true },   // [onPanel]'s icon and caption tap show on the highlighted game
    minimalOpening: MinimalOpening? = null,   // Minimal: this list's selected row opening as a folder: the others fade
    tabRow: (@Composable (hints: State<List<Hint>>) -> Unit)? = null,   // the Games tab: the main menu's bottom row, no hint bar
    topTabs: (@Composable (iconCount: Int) -> Unit)? = null,   // the Games tab: the tab words on the top line
    onKidsLock: (() -> Unit)? = null,   // the Games tab: the main menu's lock icon (a Kids play window)
    titleFor: (() -> String)? = null,   // the Games tab: [title] as it is now, read only where it is drawn
    placeOf: () -> String? = { null },   // the selected game's place in the list ([placeLabel]), after the title; read only where drawn
    panelDual: Boolean = false,   // two screens: the panel's icon is the trophy ([gameListTitleIcons])
    headerInfo: (() -> List<InfoLine>)? = null,   // the header's line under the title; null: [info] as it is
    captionLayoutInfo: (() -> List<InfoLine>)? = null,   // a horizontal row's: the lines its card is placed by; null: [info]
    synopsis: () -> String? = { null },
    tablet: TabletGameFacts? = null,
    onFrame: (HomeFrame) -> Unit = {},
    entryAt: (Int) -> Listed? = { null },
    homeGrid: (@Composable () -> Unit)? = null,   // the Grid, Home's
    cardAspect: Float = 1f,   // a Carousel's card shape ([carouselCardAspect])
) {
    val chrome = LocalLauncherChrome.current
    val tabbed = tabRow != null
    val titleOf = remember(title, titleFor) { titleFor ?: { title } }
    // The list's title in the top row ([LayoutToggles.listTitle]), each part hidden keeping its room; the selected
    // game's name follows the Games page's Name.
    val titleShown = chrome.toggles.listTitle(consoleList)
    val gameTitle = chrome.toggles.title(TitlePage.GAMES)
    val gameNameShown = gameTitle.name
    // Read only where drawn, and rebuilt only when the panel's icon or a hint's own icon comes or goes, not on every step.
    val touch = touchOnly()
    val touchscreen = LocalHasTouchscreen.current
    val panelNow = remember(panelOn) { derivedStateOf(structuralEqualityPolicy()) { panelOn() } }
    val iconHints = remember(hints, touch) {
        derivedStateOf(structuralEqualityPolicy()) { if (touch) hints.value.filter { it.touch is HintTouch.Icon } else emptyList() }
    }
    val small = smallScreen()
    val portraitNow = LocalPortrait.current
    val titleIcons = remember(iconHints, onHint, recentIcon, touch, touchscreen, onSearch, onLayout, layoutOpen, onPanel, panelNow, panelOpen, onKidsLock, layoutGlyph, panelDual, small, portraitNow, chrome.toggles) {
        derivedStateOf {
            gameListTitleIcons(
                iconHints.value, onHint, recentIcon, touch, touchscreen, onSearch, onLayout, layoutOpen, onPanel?.takeIf { panelNow.value }, panelOpen, onKidsLock, layoutGlyph,
                panelDual = panelDual, layoutOnly = topIconsLayoutOnly(small, portraitNow), toggles = chrome.toggles,
            )
        }
    }
    // Read only inside [WithHints], so a change of hints recomposes the bar's holder, not this page.
    val barHints = { hints.value }
    // The selected game's name and info open the Details panel too, as its icon does (Carousel, Backdrop).
    val captionTap = remember(onPanel, panelNow) { derivedStateOf { onPanel?.takeIf { panelNow.value } } }
    // Minimal: the selected name as last laid out (where B's morph lands), and this page's box (a morph's flight's).
    val minimalSelected = remember { MinimalSelected() }
    val pageBox = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // A Minimal list come in by a folder's morph: the last page's selected name flies into this title as the names rise in.
    val minimalPage = LocalMinimalPage.current
    val flight = remember { minimalPage?.morph?.name.takeIf { style == MenuStyle.MINIMAL && minimalPage?.arriving(NavMotion.MINIMAL_FORWARD, "flight") == true } }
    val flown = remember { Animatable(if (flight != null) 0f else 1f) }
    LaunchedEffect(flown) { if (flown.value < 1f) flown.animateTo(1f, tween(MINIMAL_MORPH_MS, easing = MinimalMorphEasing)) }
    val titleText = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // No name shown: B has none to drop back, not an older list's.
    if (!titleShown.name) SideEffect { if (minimalPage?.live?.value == true) minimalPage.morph.title = null }
    // The hint bar as the main menu's tab row: on the page inset both sides, the tab row's height.
    val inset = nxPageInset()
    val bottomHints = !(chrome.emptyBarRoom || chrome.noBar)
    // The top row, dropped with nothing in it ([LayoutToggles.topRowShown]): the tab words or name on the Games tab, a
    // console list's title, an icon.
    val topRow = chrome.toggles.let { t ->
        t.topRowShown(
            words = if (tabbed) t.tabWords || t.tabName else titleShown.name || titleShown.count,
            touchscreen = touchscreen, small = topIconsLayoutOnly(small, portraitNow), kidsLock = onKidsLock != null,
            details = onPanel != null && t.detailsIcon,
        )
    }
    CompositionLocalProvider(LocalTopRow provides topRow, LocalCaptionTap provides captionTap, LocalNxHintBarStart provides inset.start, LocalNxHintBarEnd provides inset.end, LocalNxHintBarHeight provides menuBarHeight(), LocalBottomHints provides bottomHints) {
        Box(modifier.fillMaxSize().onGloballyPositioned { pageBox[0] = it }) {
            Column(Modifier.fillMaxSize().padding(top = menuTopRowRoom())) {
                when (style) {
                    MenuStyle.GRID -> if (homeGrid != null) Box(Modifier.weight(1f)) { homeGrid() }
                    // Carousel and Backdrop: the selected game's name and [info] in the caption at the centre item
                    // ([FramedRow]); the Games tab's console over the name.
                    MenuStyle.CAROUSEL -> {
                        val tiles = remember(dataKey) { gridTiles() }
                        val statsLine = headerInfo ?: info   // the Grid name line's one row ([gameListHeaderLine])
                        val captionLine = headerInfo ?: NoCaptionLine
                        FramedRow(consoleOver(tabbed, titleOf, gameTitle.console), synopsis, chrome.toggles.games.description, captionLayoutInfo, gameNameShown, gameCaptionEmpty(tabbed, gameTitle, chrome.toggles.games), tablet, onFrame, entryAt, orientation == MenuOrientation.VERTICAL, selectedIndex, tiles.size) { m ->
                            // Vertical: the tiles stacked on end, Backdrop's three-row caption beside them.
                            if (orientation == MenuOrientation.VERTICAL) NxCarouselStack(
                                tiles, selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                // Every row the info has, not the Grid line's one: the column beside the stack has the height.
                                captionTitle = captionTitle, captionInfo = info, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey, alignment = alignment,
                                onPageRows = onPageRows, drained = true, cardAspect = cardAspect,
                            ) else NxCarousel(
                                tiles, selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = statsLine, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey,
                                drained = true, cardAspect = cardAspect, captionLine = captionLine,
                            )
                        }
                    }
                    MenuStyle.BACKDROP -> {
                        val games = remember(dataKey) { backdropGames() }
                        val statsLine = headerInfo ?: info
                        val captionLine = headerInfo ?: NoCaptionLine
                        FramedRow(consoleOver(tabbed, titleOf, gameTitle.console), synopsis, chrome.toggles.games.description, captionLayoutInfo, gameNameShown, gameCaptionEmpty(tabbed, gameTitle, chrome.toggles.games), tablet, onFrame, entryAt, orientation == MenuOrientation.VERTICAL, selectedIndex, games.size) { m ->
                            // Vertical: the box art stacked on end, the caption beside it; the picture behind is the same.
                            if (orientation == MenuOrientation.VERTICAL) NxBackdropStack(
                                games, emptyList(), selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = info, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey, alignment = alignment,
                                onPageRows = onPageRows,
                            ) else NxBackdrop(
                                games, emptyList(), selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = statsLine, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey,
                                captionLayoutInfo = captionLayoutInfo, captionLine = captionLine,
                            )
                        }
                    }
                    // Minimal: the names alone (no art, tags or info).
                    MenuStyle.MINIMAL -> {
                        val names = remember(dataKey) { minimalRows() }
                        val tapOpens = LocalNxTapOpens.current
                        BoxWithConstraints(Modifier.weight(1f)) {
                            val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
                            val u = remember(frame) { homeUnits(frame) }
                            var more by remember { mutableStateOf(false to false) }
                            FramedMinimal(
                                u, names, selectedIndex, onSelect, onOpen, onLongPress, onHint, minimalSelected, hasTools = false,
                                layoutKey = layoutKey, leaving = minimalOpening != null, tapOpens = tapOpens, onPageRows = onPageRows,
                            ) { more = it }
                            FramedListFades(u, more, hasTools = false)
                        }
                    }
                    // List: the rows fade where more scrolls in (no arrows).
                    MenuStyle.LIST -> {
                        val rows = remember(dataKey) { listRows() }
                        BoxWithConstraints(Modifier.weight(1f)) {
                            val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
                            val u = remember(frame) { homeUnits(frame) }
                            var more by remember { mutableStateOf(false to false) }
                            FramedListBody(
                                u, rows, selectedIndex, onSelect, onOpen, onLongPress, hasTools = false,
                                endRoom = if (artBox) listArtLabelEnd(maxWidth.value, inset.end.value, smallScreen()).dp else 0.dp, onPageRows = onPageRows,
                            ) { more = it }
                            FramedListFades(u, more, hasTools = false)
                        }
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(bottom = menuEdge())) {
                if (tabRow != null) tabRow(hints)
                else if (bottomHints) WithHints(barHints) { shown -> NxHintBar(shown, Modifier.height(menuBarHeight()), onHint = onHint, scrim = Color.Transparent) }
            }
            // A console list's title in a top row as the tabs' ([MenuTopRow]). A hidden name or place is left out.
            if (!tabbed) WithTitle(titleOf) { title ->
                val titleStyle = menuTitleStyle()
                // Where a B morph back to a Minimal tab starts (while this page shows); hidden while the name flies in.
                val landing = Modifier.onGloballyPositioned {
                    titleText[0] = it
                    if (minimalPage?.live?.value == true && titleShown.name) morphPlace(it).let { (at, sc) -> minimalPage.morph.title = MorphText(title, at, it.size.width.toFloat(), sc, titleStyle) }
                }.graphicsLayer { alpha = if (flown.value < 1f) 0f else 1f }
                MenuTopRow(
                    // A hidden name leaves no gap: the place starts the row.
                    emptyList(), 0, {}, if (titleShown.name) title else "", null, titleIcons.value.size, titleModifier = landing,
                    titlePlace = { if (titleShown.count) TitlePlace(placeOf, titleStyle, lead = titleShown.name) { flown.value >= 1f } },
                )
            }
            // The page's icons at the top right, where every main menu tab has them ([MENU_ICONS_TOP]), ending on the page inset.
            if (topTabs != null) topTabs(titleIcons.value.size)
            TitleIcons(
                titleIcons,
                Modifier.align(Alignment.TopEnd).offset(y = -menuTopLift()).padding(top = MENU_ICONS_TOP).height(MENU_ICONS_ROW).padding(end = inset.end - TOP_ICON_INSET),
            )
            emptyText?.let {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(it, color = LocalNxColors.current.listText, fontFamily = LocalNxFont.current, fontSize = nxModalText())
                }
            }
            // The folder's name landing in the title (none with the name hidden: it fades where it was).
            if (flight != null && flown.value < 1f) WithTitle(titleOf) { title ->
                MinimalFlight(flight, title, menuTitleStyle(), { titleText[0]?.takeIf { it.isAttached && titleShown.name }?.let(::morphPlace) }, { flown.value }, { pageBox[0] })
            }
        }
    }
}

/**
 * The icons a game list's page holds, at the top right. None without
 * [onHint]. With a touchscreen ([touchscreen]): Recent (unless [recentIcon] is false, as inside Recent itself), Search
 * ([onSearch]), Layout ([onLayout], lit while its dropdown is open, drawn as [layoutGlyph]) and the panel's
 * ([onPanel], lit while it is open: the info icon, or on two screens [panelDual] the trophy, named [panelLabel]), whatever
 * the bar shows. Without one those hide: SELECT, START, X and Settings → Layouts stand in. The Kids Parent icon ([onKidsLock]) draws either way, as a
 * Kids play window's only way to the PIN. Last, touch only ([touch]), the [hints]' own ([HintTouch.Icon], the switcher's trash).
 */
internal fun gameListTitleIcons(
    hints: List<Hint>, onHint: ((NxButton) -> Unit)?, recentIcon: Boolean, touch: Boolean,
    touchscreen: Boolean = false, onSearch: (() -> Unit)? = null, onLayout: (() -> Unit)? = null, layoutOpen: Boolean = false,
    onPanel: (() -> Unit)? = null, panelOpen: Boolean = false,
    onKidsLock: (() -> Unit)? = null,   // the Games tab in a Kids play window: the Parent icon, after the rest
    layoutGlyph: LayoutGlyphSpec? = null,
    panelDual: Boolean = false,   // two screens: the panel holds the achievements alone
    layoutOnly: Boolean = false,   // a small screen ([smallScreen]): no Recent or Search (the pad's SELECT and START), the title gets the width
    toggles: LayoutToggles = LayoutToggles.ALL,   // Layouts → Top row: Recent icon and Search icon
): List<TopIconAction> {
    if (onHint == null) return emptyList()
    val launcher = if (touchscreen) buildList {
        if (recentIcon && toggles.recentIcon && !layoutOnly) add(TopIconAction(Res.drawable.nav_icon_recent, "Recent") { onHint(NxButton.SELECT) })
        if (!layoutOnly && toggles.searchIcon) onSearch?.let { add(TopIconAction(Res.drawable.nav_icon_search, "Search", onClick = it)) }
        onLayout?.let { add(TopIconAction(Res.drawable.nav_icon_layout, "Layout", lit = layoutOpen, glyph = layoutGlyph, onClick = it)) }
        onPanel?.let {
            val art = if (panelDual) Res.drawable.menu_icon_achievements else Res.drawable.nav_icon_info
            add(TopIconAction(art, panelLabel(panelDual), lit = panelOpen, onClick = it))
        }
    } else emptyList()
    val lock = onKidsLock?.let { listOf(TopIconAction(Res.drawable.menu_icon_lock, "Parent", onClick = it)) }.orEmpty()
    return launcher + lock + if (touch) hints.touchIcons(onHint) else emptyList()
}

/** No page title line: a horizontal row's caption keeps the rows that rank first ([com.nxredux.mobile.ui.nx.gameCaptionRows]). */
private val NoCaptionLine: () -> List<InfoLine> = { emptyList() }

/** The page's icons as they are now ([titleIcons] read here), so icons coming or going recompose only these. */
@Composable
private fun TitleIcons(titleIcons: State<List<TopIconAction>>, modifier: Modifier) = NxTopIcons(titleIcons.value, modifier)

/** [content] given the hints as they are now ([hints] read here), so a change of hints recomposes only this. */
@Composable
private fun WithHints(hints: () -> List<Hint>, content: @Composable (List<Hint>) -> Unit) = content(hints())

/**
 * The Games tab's console over a Carousel's or Backdrop's name ([GameCaption.over]): none off the tab or with the Games
 * page's Console hidden.
 */
private fun consoleOver(tabbed: Boolean, titleOf: () -> String, shown: Boolean): (() -> String?)? =
    if (!tabbed || !shown) null else titleOf

/** [content] given the title as it is now ([titleOf] read here), so a title that follows the selection recomposes only this. */
@Composable
private fun WithTitle(titleOf: () -> String, content: @Composable (String) -> Unit) = content(titleOf())

/**
 * The selected game's place after a game list's title ("   3 / 15", the hint grey), never cut. Read here, not by the page,
 * so a selection move recomposes this text alone; hidden until a Minimal morph's title has [landed].
 */
@Composable
private fun TitlePlace(placeOf: () -> String?, titleStyle: TextStyle, lead: Boolean, landed: () -> Boolean) {
    val place = placeOf() ?: return
    Text(
        (if (lead) "   " else "") + place, style = titleStyle.copy(color = LocalNxColors.current.hint), maxLines = 1, softWrap = false,
        modifier = Modifier.graphicsLayer { alpha = if (landed()) 1f else 0f },
    )
}

/** The px a bottom row [rowPx] tall takes from the page above it: [roomPx], or its own height without one. */
internal fun bottomRowRoomPx(rowPx: Int, roomPx: Int?): Int = roomPx ?: rowPx

/**
 * A bottom row laid out [room] tall ([bottomRowRoomPx]; null: its own height), held to the page's bottom: what stands
 * higher draws into the page above, so its words stay put whatever the room.
 */
internal fun Modifier.bottomRowRoom(room: Dp?): Modifier = layout { m, c ->
    val p = m.measure(c)
    val h = bottomRowRoomPx(p.height, room?.roundToPx())
    layout(p.width, h) { p.place(0, h - p.height) }
}

/**
 * A game list's Carousel or Backdrop row on Home's frame, as Carousel Home's: in the content area from the top row's foot
 * to the bottom row's top (the [body]'s modifier), the bottom row's ground under the hints; [over] (the Games tab's
 * console) over the caption's name; the info in as many rows as the box keeps (one, the Grid name line's, on a
 * handheld-sized screen) and the synopsis where it has room ([gameSynopsisLines]).
 */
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
        // A tablet: Home's details area over the row, the row in the grid's room, no caption under it.
        val tv = tablet != null && u.face == HomeFace.TV
        CompositionLocalProvider(
            LocalGameCaption provides GameCaption(over, oneRow = false, synopsis = synopsis, hidden = tv, synopsisShown = synopsisShown, layoutInfo = layoutInfo, nameShown = nameShown, empty = empty),
            LocalCarouselBoxSlack provides if (tv) 0f else homeCarouselBoxSlack(u, hasTools = false),
        ) {
            body(
                if (tv) tvListCarouselBox(u) else carouselBox(u, hasTools = false),
            )
        }
        CarouselGrounds(u, hasTools = false, vertical && !tv, index, count)
        if (tv) entryAt(index())?.let { TabletGameDetails(it, tablet, u) }
    }
}

/** A game list's header lines on [f], dp from the title's top to its one line's bottom. */
internal fun gameListHeaderBlock(f: HomeFrame): Float = homeStripPitch(f) + homeStripLineH(f)

/**
 * The Games tab's header height on [f]: Home's icons' room ([MENU_ICONS_TOP] + [MENU_ICONS_ROW]), the lines centred on
 * the icons' centre ([HOME_ICONS_CENTRE]) as Home's top block is; taller only for a block that would not fit.
 */
internal fun gamesTabHeaderHeight(f: HomeFrame): Float {
    val block = gameListHeaderBlock(f)
    return maxOf(MENU_ICONS_TOP.value + MENU_ICONS_ROW.value, gameListBlockTop(0f, block, HOME_ICONS_CENTRE) + block + HOME_GRID_HEADER_PAD)
}

/** The header's lines' top in a header [height] tall: centred on [centre] (none: the header's middle), never above its top. */
internal fun gameListBlockTop(height: Float, block: Float, centre: Float?): Float =
    if (centre != null) maxOf(0f, centre - block / 2) else (height - block) / 2

/**
 * A game list header's one line under the title, of the selected game's [facts] as its page shows them
 * ([shownInfo]): the first element the game has, in the order Play time, Details (the genre with "<year> ·
 * <publisher>"), Achievements (the count with its next goal); none with nothing on.
 */
internal fun gameListHeaderLine(facts: List<InfoLine>): List<InfoLine> {
    val time = facts.filter { it.kind == InfoKind.TIME }
    val details = facts.filter { it.kind == InfoKind.GENRE || it.kind == InfoKind.RELEASE }
    val ra = facts.filter { it.kind == InfoKind.ACHIEVEMENTS || it.kind == InfoKind.NEXT }
    return time.ifEmpty { details }.ifEmpty { ra }
}

/**
 * A game list header's line ([gameListHeaderLine]) for [game] (none: no line), from the list's [gameInfo] and [meta]
 * as the page's Info group [shown] lets them. Every list with that header uses it, the Game Switcher's too.
 */
internal fun gameListHeaderFor(gameInfo: Map<String, GameInfo>, now: Long, game: GameEntry?, meta: GameMeta, shown: com.nxredux.mobile.ui.nx.InfoShown): List<InfoLine> =
    game?.let { gameListHeaderLine(shownInfo(gameInfoFor(gameInfo, now, it, full = true, meta), shown)) }.orEmpty()

/**
 * Whether a game list's Grid keeps its header: anything in it may show — the game's name, on the Games tab ([tab]) its
 * place and console, or one of the facts line's Info elements. The settings decide, never the game, so the grid never
 * jumps as the selection moves.
 */
internal fun gamesHeaderShown(tab: Boolean, title: com.nxredux.mobile.ui.nx.TitleShown, info: com.nxredux.mobile.ui.nx.InfoShown): Boolean =
    title.name || tab && (title.count || title.console) || info.details || info.achievements || info.playTime

/**
 * Whether the settings leave a game list's Carousel or Backdrop caption nothing to draw: the game's name, on the Games
 * tab ([tab]) its console, and every Info element a caption draws off. The settings decide, never the game, so the
 * card never jumps as the selection moves; empty, the card is centred as with no caption.
 */
internal fun gameCaptionEmpty(tab: Boolean, title: com.nxredux.mobile.ui.nx.TitleShown, info: com.nxredux.mobile.ui.nx.InfoShown): Boolean =
    !title.name && !(tab && title.console) && !info.details && !info.achievements && !info.playTime && !info.description

/** A game list's chrome on two screens ([dual]): every Info element off, since the top screen shows the selected game's stats. */
internal fun gameListChrome(chrome: LauncherChrome, dual: Boolean): LauncherChrome =
    if (dual) chrome.copy(toggles = chrome.toggles.copy(games = com.nxredux.mobile.ui.nx.InfoShown.NONE)) else chrome

/**
 * Whether a game list shows the panel's icon: where it is [available] ([gameListPanelIconAvailable]) and, on two
 * screens ([dual]), only while the highlighted game ([info]) has a set, as the top screen's achievements block.
 */
internal fun gameListPanelIcon(available: Boolean, dual: Boolean, info: GameInfo?): Boolean = available && (!dual || hasRaSet(info))

/**
 * Whether the panel's icon may show on the highlighted game ([gameListPanelIcon]): the panel is [offered] for it
 * ([panelOffered]: achievements to show or its details) and Layouts → Details panel is [panelShown].
 */
internal fun gameListPanelIconAvailable(offered: Boolean, panelShown: Boolean): Boolean = offered && panelShown

/** Which of a game list's Search and Layout icons it offers ([gameListIcons]). */
internal data class GameListIcons(val search: Boolean, val layout: Boolean)

/**
 * A game list's Search icon: its own search where its [source] can be searched; on the Games tab ([tab]) START's global
 * search, while there are games to search ([canSearch]). Its Layout icon: with Layouts → Layout options on ([layoutOptions]).
 */
internal fun gameListIcons(source: ListSource, tab: Boolean, canSearch: Boolean, layoutOptions: Boolean): GameListIcons =
    GameListIcons(search = if (tab) canSearch else source.searchable, layout = layoutOptions)

/**
 * The Games tab's title: the highlighted game's ([index] in [entries]) console, as that console's own list is titled
 * ([ListSource.title]: a merged console's shared display name, "Android" for Android games); a system with no name, its tag as
 * the List's console line shows it ([tagLine]); "Games" with no game highlighted.
 */
internal fun gamesTabTitle(entries: List<Listed>, index: Int): String {
    val system = entries.getOrNull(index)?.system ?: return ListSource.AllGames.title
    return ListSource.Console(system).title.ifBlank { CoreRegistry.handheldTag(system.tag) }
}

/**
 * Screens shorter than this, dp, are pad handhelds: Recent, Search and the panel have their buttons there, so a game
 * list's title keeps the row's width and only the Layout icon stays.
 */
internal const val SMALL_SCREEN_MAX_H = 360f

/** Whether the window is a small screen ([SMALL_SCREEN_MAX_H]). */
@Composable
internal fun smallScreen(): Boolean {
    val px = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
    return with(androidx.compose.ui.platform.LocalDensity.current) { px.toDp().value } < SMALL_SCREEN_MAX_H
}
