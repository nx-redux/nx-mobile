package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.nx.LocalNxHintBarAlignEnd
import com.nxredux.mobile.ui.nx.LocalBottomHints
import androidx.compose.ui.graphics.Color
import com.nxredux.mobile.ui.nx.NxHintBar
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import com.nxredux.mobile.ui.nx.FramedListFades
import com.nxredux.mobile.ui.nx.FramedListBody
import com.nxredux.mobile.ui.nx.FramedMinimal
import com.nxredux.mobile.ui.nx.homeUnits
import com.nxredux.mobile.ui.nx.homeFrameHere
import com.nxredux.mobile.ui.nx.HomeFactsLine
import com.nxredux.mobile.ui.nx.HOME_GRID_HEADER_PAD
import com.nxredux.mobile.ui.nx.HOME_ICONS_CENTRE
import com.nxredux.mobile.ui.nx.homeStripPitch
import com.nxredux.mobile.ui.nx.homeStripLineH
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.ListTop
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import com.nxredux.mobile.ui.nx.HintTouch
import androidx.compose.ui.platform.LocalDensity
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.nx.LauncherChrome
import com.nxredux.mobile.ui.nx.NxTopIcons
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import com.nxredux.mobile.ui.nx.TopIconAction
import com.nxredux.mobile.ui.nx.LayoutGlyphSpec
import com.nxredux.mobile.ui.nx.launcherTopActions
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
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.LocalNxTapOpens
import com.nxredux.mobile.ui.nx.LocalPortrait
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.MenuTitleRow
import com.nxredux.mobile.ui.nx.NX_TOP_BAND_REACH
import com.nxredux.mobile.ui.nx.NxBackdrop
import com.nxredux.mobile.ui.nx.NxBackdropStack
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxCarousel
import com.nxredux.mobile.ui.nx.carouselCardAspect
import com.nxredux.mobile.ui.nx.NxCarouselStack
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.NxScreenScaffold
import com.nxredux.mobile.ui.nx.NxTapNeverOpens
import com.nxredux.mobile.ui.nx.nxTopBandFade
import com.nxredux.mobile.ui.nx.LocalMinimalPage
import com.nxredux.mobile.ui.nx.MINIMAL_MORPH_MS
import com.nxredux.mobile.ui.nx.MinimalFlight
import com.nxredux.mobile.ui.nx.MinimalMorphEasing
import com.nxredux.mobile.ui.nx.MorphText
import com.nxredux.mobile.ui.nx.menuTitleStyle
import com.nxredux.mobile.ui.nx.morphPlace
import com.nxredux.mobile.ui.nx.MinimalScreen
import com.nxredux.mobile.ui.nx.MinimalSelected
import com.nxredux.mobile.ui.nx.LocalNxHintBarHeight
import com.nxredux.mobile.ui.nx.LocalNxHintBarStart
import com.nxredux.mobile.ui.nx.MainListBody
import com.nxredux.mobile.ui.nx.pageFixed
import androidx.compose.ui.layout.layout
import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.HOME_STRIP_TYPE
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex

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
    picture: Boolean = style == MenuStyle.BACKDROP,   // the selected game's picture is behind the page (Layouts → Backdrop)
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
            title, style, hints, { index.value() }, dataKey = listOf(entries, showTag, carouselArt), orientation = orientation, alignment = alignment,
            gridTiles = { gameGridTiles(entries, carouselArt) }, backdropGames = { backdropGames(entries, carouselArt) },
            cardAspect = carouselCardAspect(carouselArt), picture = picture,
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
            captionLayoutInfo = captionLayoutInfo, placeOf = { placeLabel(index.value(), entries.size) },
            homeGrid = { iconsRoom ->
                GamesGridScreen(
                    entries, { index.value() }, onSelect, onOpen, onLongPress, onGridLayout, headerInfo ?: info,
                    { placeLabel(index.value(), entries.size) }, iconsRoom, layoutKey = layoutKey, art = gridArt,
                )
            },
        )
    }
}

/**
 * A game list's hints, in order: [jump] (the Games tab: L2 / R2 jump by letter, hinted on R2) first, then MENU Options ([menuAvailable]),
 * X and the Details panel's name, [panelLabel] ([panel]: the panel offered on the highlighted game), Y Netplay ([netplay]:
 * the hint shown and the game has it), and A [openLabel] or Resume ([resume]) when the highlighted game can be opened ([canOpen]).
 */
internal fun gameListHints(
    menuAvailable: Boolean, panel: Boolean, netplay: Boolean, canOpen: Boolean, resume: Boolean, openLabel: String, jump: Boolean,
    panelLabel: String,
): List<Hint> = buildList {
    if (jump) add(Hint(NxButton.R2, "Jump"))   // R2: a tap jumps to the next letter (L2's previous does nothing at the top)
    // No B Back: B still leaves, the bar keeps its room for what the game offers.
    if (menuAvailable) add(Hint(NxButton.MENU, "Options"))
    if (panel) add(Hint(NxButton.X, panelLabel))   // the panel (no touch stand-in: its icon is one)
    if (netplay) add(Hint(NxButton.Y, "Netplay"))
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
 * by its own tap, so it is left to the list.
 */
internal fun gamesTabHintCandidates(offered: List<Hint>): List<Hint> =
    GAMES_TAB_HINT_PRIORITY.mapNotNull { b -> offered.firstOrNull { it.button == b } }.take(GAMES_TAB_MAX_HINTS)

/**
 * A game list's page under its grey [title], in its [style]: the body of [GameListScreen]. The Games tab ([tabRow]) has
 * a console list's top: the title row ([titleFor]: the highlighted game's console, read where it is drawn), the
 * selected game's info under it, the same icons (and, in a Kids play window, the main menu's lock), all following
 * Layouts → Page title as a console list's, one line under the tab words ([topTabs], [MenuTopRow]); and the main
 * menu's bottom row ([MenuHintsRow], given the [hints]) where a game list has its hint bar. The style's items are built only for the style shown,
 * once per [dataKey]: [gridTiles] (Carousel), [homeGrid] (Grid), [backdropGames] (Backdrop's games row), [listRows] (List; App draws the selected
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
    homeGrid: (@Composable (iconsRoom: Dp) -> Unit)? = null,   // the Grid, Home's, short of the icons' [iconsRoom]
    cardAspect: Float = 1f,   // a Carousel's card shape ([carouselCardAspect])
    picture: Boolean = style == MenuStyle.BACKDROP,   // the selected game's picture is behind the page: no top band, the title over art
) {
    // Layouts → Page title and Button hints, in effect ([LocalLauncherChrome]): hidden, the title's room and the hint
    // bar's stay, empty ([gameListBody]). The Games tab's as a console list's.
    val chrome = LocalLauncherChrome.current
    val tabbed = tabRow != null
    val titleOf = remember(title, titleFor) { titleFor ?: { title } }
    // The page's icons, for the title row's right or, with Page title Off, the page's top right. Read only where they
    // are drawn, and rebuilt only when the panel's icon or a hint's own icon comes or goes, not on every step.
    val touch = touchOnly()
    val touchscreen = LocalHasTouchscreen.current
    val panelNow = remember(panelOn) { derivedStateOf(structuralEqualityPolicy()) { panelOn() } }
    val iconHints = remember(hints, touch) {
        derivedStateOf(structuralEqualityPolicy()) { if (touch) hints.value.filter { it.touch is HintTouch.Icon } else emptyList() }
    }
    val small = smallScreen()
    val portraitNow = LocalPortrait.current
    val titleIcons = remember(iconHints, onHint, recentIcon, touch, touchscreen, onSearch, onLayout, layoutOpen, onPanel, panelNow, panelOpen, onKidsLock, layoutGlyph, panelDual, small, portraitNow) {
        derivedStateOf {
            gameListTitleIcons(
                iconHints.value, onHint, recentIcon, touch, touchscreen, onSearch, onLayout, layoutOpen, onPanel?.takeIf { panelNow.value }, panelOpen, onKidsLock, layoutGlyph,
                panelDual = panelDual, layoutOnly = topIconsLayoutOnly(small, portraitNow),
            )
        }
    }
    val anyIcons by remember(titleIcons) { derivedStateOf(structuralEqualityPolicy()) { titleIcons.value.isNotEmpty() } }
    // The Games tab's top band, title header and icons stay put while the pages slide between tabs, as the main menu's.
    val fixed = if (tabbed) Modifier.pageFixed() else Modifier
    // The Games tab has no hint bar: its hints go to the bottom row, and the body runs down to it. Read only inside
    // [WithHints], so a change of hints recomposes the bar's holder, not this page.
    val barHints = { if (tabbed) emptyList() else hints.value }
    // The selected game's name and info open the Details panel too, as its icon does (Carousel, Backdrop).
    val captionTap = remember(onPanel, panelNow) { derivedStateOf { onPanel?.takeIf { panelNow.value } } }
    val iconsUp = !chrome.listTitle && anyIcons   // the icons at the page's top right
    // Minimal: the selected name as last laid out (where B's morph lands), and this page's box (a morph's flight's).
    val minimalSelected = remember { MinimalSelected() }
    val pageBox = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // A Minimal list come in by a folder's morph: the last page's selected name flies into this title as the names rise in.
    val minimalPage = LocalMinimalPage.current
    val flight = remember { minimalPage?.morph?.name.takeIf { style == MenuStyle.MINIMAL && minimalPage?.arriving(NavMotion.MINIMAL_FORWARD, "flight") == true } }
    val flown = remember { Animatable(if (flight != null) 0f else 1f) }
    LaunchedEffect(flown) { if (flown.value < 1f) flown.animateTo(1f, tween(MINIMAL_MORPH_MS, easing = MinimalMorphEasing)) }
    val titleText = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // No title shown (Page title Off): B has none to drop back, not an older list's.
    if (!chrome.listTitle) SideEffect { if (minimalPage?.live?.value == true) minimalPage.morph.title = null }
    // The hint bar as the main menu's tab row, in its place: on the page inset both sides ([LocalNxHintBarStart]), as the
    // title and the names, and the tab row's height ([LocalNxHintBarHeight]), its hints where the tab words sit.
    val inset = nxPageInset()
    val frame = HomeFrame(0f, 0f, LocalPortrait.current, textScale = LocalDensity.current.fontScale, stripScale = nxTextScale())
    // The body's place and what fills the title's room ([gameListBody]): the settings change only the latter.
    val place = gameListBody(style, frame, tabbed, chrome)
    // Page title off on a List or Minimal: their names take the title's room in, running on up under the page's icons.
    val untitledNames = place.title == GameListTitle.NONE && (style == MenuStyle.LIST || style == MenuStyle.MINIMAL)
    // List and Minimal on Home's frame: no header, the rows right under the top row (a console list's title in it), the
    // hints over the bottom row.
    val framed = style == MenuStyle.LIST || style == MenuStyle.MINIMAL
    // Whether the bottom row shows hints: a framed List's or Minimal's content area ends over them, or 12 above the bottom.
    val bottomHints = !(chrome.emptyBarRoom || chrome.noBar)
    CompositionLocalProvider(LocalCaptionTap provides captionTap, LocalNxHintBarStart provides inset.start, LocalNxHintBarEnd provides inset.end, LocalNxHintBarHeight provides MENU_TAB_ROW_HEIGHT, LocalBottomHints provides bottomHints, LocalNxHintBarAlignEnd provides false) {
        Box(modifier.fillMaxSize().onGloballyPositioned { pageBox[0] = it }) {
            // The main menu's top band behind the title, so the rows line up with the tabs' and the grey name reads over art.
            // Not over the Backdrop picture: its shade does this job, and the two would stack; nor over Minimal's names, which
            // stop at their band's edges, faded to nothing before the title. No title, no band, unless a List has
            // the page's icons over its empty title room: they keep the band, as the main menu's List does.
            // As the main menu's, under its icons' room; none over a Grid, Home's, which fades its own rows.
            val bandRoom = MENU_ICONS_TOP + MENU_ICONS_ROW + if (tabbed) MENU_TOP_ROW_ROOM else 0.dp
            if (!framed && !tabbed && place.title != GameListTitle.HOME_GRID && (!picture && style != MenuStyle.MINIMAL && chrome.listTitle || (style == MenuStyle.LIST || style == MenuStyle.MINIMAL) && iconsUp)) Box(Modifier.fillMaxWidth().height(bandRoom + NX_TOP_BAND_REACH).then(fixed).nxTopBandFade(LocalNxColors.current.background))
            // The Games tab one line under its tab words ([MenuTopRow]), as every main menu page.
            Column(Modifier.fillMaxSize().padding(top = if (tabbed || framed) MENU_TOP_ROW_ROOM else 0.dp)) {
                // Words and bars on the page inset in every layout, as Home's stats and tab words: the title, its facts line,
                // the names, the hint bar. Backdrop: the title over the selected game's screenshot.
                val textStart = inset.start
                // Where a B morph back to a Minimal tab starts (while this page shows); hidden while the name flies in.
                fun titleModifier(title: String, titleStyle: TextStyle) = Modifier.onGloballyPositioned {
                    titleText[0] = it
                    if (minimalPage?.live?.value == true) morphPlace(it).let { (at, s) -> minimalPage.morph.title = MorphText(title, at, it.size.width.toFloat(), s, titleStyle) }
                }.graphicsLayer { alpha = if (flown.value < 1f) 0f else 1f }
                // A List's rows where Home's are, right under the icons' room, whatever the title and its header show.
                val listTop = ListTop(place.top, 0f, 0f)
                // Page title off on a List or Minimal: their box takes the title's room in, the rows' place kept.
                val untitled = untitledNames
                val rise = if (untitled) place.top else 0f
                // On the Games tab the rise stops under the tab words' row ([MENU_TOP_ROW_COVER]).
                val reach = if (tabbed) (rise - MENU_TOP_ROW_COVER.value).coerceAtLeast(0f) else rise
                if (!framed) when (place.title) {
                    // The main menu's two-line header ([GameListHeader]), the page's icons at its right; with the line
                    // off (Extra info off, two screens), the title where and as it is with the line ([gameListTitleTop]).
                    GameListTitle.HEADER -> {
                        val line = place.line
                        // Equal facts keep one list, so a step between games with the same line redraws none.
                        val facts = remember(info, headerInfo, line) {
                            derivedStateOf(structuralEqualityPolicy()) { if (line) (headerInfo ?: info)() else emptyList() }
                        }
                        GameListHeader(
                            frame, facts, line, titleOf, placeOf, titleIcons, fixed, inset.start, inset.end,
                            { t, st -> titleModifier(t, st) }, { flown.value >= 1f }, iconsHere = !tabbed,
                        )
                    }
                    GameListTitle.TITLE -> {
                        val titleStyle = menuTitleStyle()
                        // The title on the icons' centre, lower than the room's; the body keeps its place.
                        val drop = (HOME_ICONS_CENTRE - MENU_TAB_ROW_HEIGHT.value / 2).dp
                        Box(Modifier.fillMaxWidth().height(place.top.dp)) { WithTitle(titleOf) { title -> MenuTitleRow(
                            title, modifier = fixed.offset(y = drop), overArt = picture, textStart = textStart,
                            textModifier = titleModifier(title, titleStyle),
                            place = { TitlePlace(placeOf, titleStyle) { flown.value >= 1f } },
                        ) } }
                    }
                    // Page title off: the title's room stays, empty but for the page's icons where they show. A
                    // Backdrop's picture behind stays full-bleed. A List's and Minimal's names take it in ([untitled]):
                    // they rest where they were and the ones above run on up to the page's top before they fade.
                    GameListTitle.NONE -> if (!untitled) Spacer(Modifier.height(place.top.dp))
                    GameListTitle.HOME_GRID -> Unit
                }
                // A Grid, Carousel or Backdrop body in the scaffold's slot (a Grid's game info is in its header, a
                // row's under its centre item), from the title down to the hint bar's row, kept with the hints hidden or
                // on a touch-only screen ([GameListBody.keepBarRoom]); on the Games tab down to its tab row. The scaffold draws no list here, so
                // its index is unused.
                val slot = @Composable { body: @Composable (Modifier) -> Unit ->
                    WithHints(barHints) { shownHints ->
                        NxScreenScaffold(
                            rows = emptyList(), selectedIndex = 0,
                            hints = shownHints, onSelect = onSelect, onOpen = onOpen, modifier = Modifier.weight(1f), onHint = onHint, grid = body,
                            hideHints = place.hintsHidden, keepBarRoom = place.keepBarRoom, barRoom = place.barRoom?.dp,
                            bodyOverBar = false,   // the bar over anything the body draws past its bottom, as with no room given
                        )
                    }
                }
                when (style) {
                    // Home's grid, short of the icons; a console's list keeps its hint bar's row under it.
                    MenuStyle.GRID -> if (homeGrid != null) {
                        val iconsRoom = MENU_TAB_ROW_HEIGHT * titleIcons.value.size - TOP_ICON_INSET
                        if (tabbed) Box(Modifier.weight(1f)) { homeGrid(iconsRoom) } else slot { m -> Box(m) { homeGrid(iconsRoom) } }
                    }
                    // Carousel and Backdrop: the selected game's name and [info] in the caption at the centre item.
                    MenuStyle.CAROUSEL -> {
                        val tiles = remember(dataKey) { gridTiles() }
                        val captionLine = headerInfo ?: NoCaptionLine
                        slot { m ->
                            // Vertical: the tiles stacked on end, Backdrop's three-row caption beside them.
                            if (orientation == MenuOrientation.VERTICAL) NxCarouselStack(
                                tiles, selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = info, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey, alignment = alignment,
                                onPageRows = onPageRows, drained = true, cardAspect = cardAspect,
                            ) else NxCarousel(
                                tiles, selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = info, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey,
                                gameList = true, drained = true, cardAspect = cardAspect, captionLine = captionLine,
                            )
                        }
                    }
                    MenuStyle.BACKDROP -> {
                        val games = remember(dataKey) { backdropGames() }
                        val captionLine = headerInfo ?: NoCaptionLine
                        slot { m ->
                            // Vertical: the box art stacked on end, the caption beside it; the picture behind is the same.
                            if (orientation == MenuOrientation.VERTICAL) NxBackdropStack(
                                games, emptyList(), selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = info, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey, alignment = alignment,
                                onPageRows = onPageRows,
                            ) else NxBackdrop(
                                games, emptyList(), selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = info, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey,
                                captionLayoutInfo = captionLayoutInfo, captionLine = captionLine,
                            )
                        }
                    }
                    // Minimal: the names alone (no art, tags or info), in the band from the title's room to the hint bar's
                    // row (kept with the hints hidden or touch only), or on the Games tab to its tab row.
                    MenuStyle.MINIMAL -> {
                        val names = remember(dataKey) { minimalRows() }
                        val tapOpens = LocalNxTapOpens.current
                        // On Home's frame, as Minimal Home's: right under the top row, to the bottom row's top.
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
                    // List: the rows fade where more scrolls in (no arrows), between a main menu List's gaps.
                    // The Games tab's List: a console list's rows, down to the tab row in the hint bar's place.
                    MenuStyle.LIST -> {
                        val rows = remember(dataKey) { listRows() }
                        // On Home's frame, as List Home's: right under the top row, to the bottom row's top.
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
                // The Games tab: the main menu's bottom row where the hint bar would be, its tabs always shown.
                if (tabRow != null && !framed) tabRow(hints)
            }
            // On Home's frame the page runs to the screen's bottom, the hints over its bottom row: the Games tab's row, or a
            // console list's hint bar.
            if (framed) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(bottom = menuEdge())) {
                if (tabRow != null) tabRow(hints)
                else if (!place.hintsHidden) WithHints(barHints) { shown -> NxHintBar(shown, Modifier.height(MENU_TAB_ROW_HEIGHT), onHint = onHint, scrim = Color.Transparent) }
            }
            // A console list on Home's frame: its title in a top row as the tabs' ([MenuTopRow]), the page's icons at its end.
            if (framed && !tabbed) WithTitle(titleOf) { title ->
                val titleStyle = menuTitleStyle()
                // Where a B morph back to a Minimal tab starts (while this page shows); hidden while the name flies in.
                val landing = Modifier.onGloballyPositioned {
                    titleText[0] = it
                    if (minimalPage?.live?.value == true) morphPlace(it).let { (at, sc) -> minimalPage.morph.title = MorphText(title, at, it.size.width.toFloat(), sc, titleStyle) }
                }.graphicsLayer { alpha = if (flown.value < 1f) 0f else 1f }
                MenuTopRow(
                    emptyList(), 0, {}, title, null, titleIcons.value.size, titleModifier = landing,
                    titlePlace = { TitlePlace(placeOf, titleStyle) { flown.value >= 1f } },
                )
            }
            // Beside a title row or Home's grid, or with Page title Off, the page's icons at its top right over the body, where
            // every main menu tab has them ([MENU_ICONS_TOP]), ending on the page inset; a header draws its own.
            if (topTabs != null) topTabs(titleIcons.value.size)
            if (tabbed || framed || iconsUp || place.title == GameListTitle.TITLE || place.title == GameListTitle.HOME_GRID) TitleIcons(
                titleIcons,
                Modifier.align(Alignment.TopEnd).then(fixed).offset(y = -menuTopLift()).padding(top = MENU_ICONS_TOP).height(MENU_ICONS_ROW).padding(end = inset.end - TOP_ICON_INSET),
                scrim = untitledNames && !tabbed && !framed,   // the names run on up under them; a top row has its own ground
            )
            emptyText?.let {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(it, color = LocalNxColors.current.listText, fontFamily = LocalNxFont.current, fontSize = nxModalText())
                }
            }
            // The folder's name landing in the title (none with Page title Off: it fades where it was).
            if (flight != null && flown.value < 1f) WithTitle(titleOf) { title ->
                MinimalFlight(flight, title, menuTitleStyle(), { titleText[0]?.takeIf { it.isAttached && chrome.listTitle }?.let(::morphPlace) }, { flown.value }, { pageBox[0] })
            }
        }
    }
}

/**
 * The icons a game list's page holds, at the title's right or, with Page title Off, the page's top right. None without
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
): List<TopIconAction> {
    if (onHint == null) return emptyList()
    val launcher = if (touchscreen) buildList {
        if (recentIcon && !layoutOnly) add(TopIconAction(Res.drawable.nav_icon_recent, "Recent") { onHint(NxButton.SELECT) })
        if (!layoutOnly) onSearch?.let { add(TopIconAction(Res.drawable.nav_icon_search, "Search", onClick = it)) }
        onLayout?.let { add(TopIconAction(Res.drawable.nav_icon_layout, "Layout", lit = layoutOpen, glyph = layoutGlyph, onClick = it)) }
        onPanel?.let {
            val art = if (panelDual) Res.drawable.menu_icon_achievements else Res.drawable.nav_icon_info
            add(TopIconAction(art, panelLabel(panelDual), lit = panelOpen, onClick = it))
        }
    } else emptyList()
    val lock = onKidsLock?.let { listOf(TopIconAction(Res.drawable.menu_icon_lock, "Parent", onClick = it)) }.orEmpty()
    return launcher + lock + if (touch) hints.touchIcons(onHint) else emptyList()
}

/**
 * A game list's two-line header ([gameListTopStats]), as Home List's header:
 * the title in Home's strip type on the first line, the selected game's [facts] on one line under it ([HomeFactsLine]),
 * the block centred in the header as [homeStatsHeader] centres it, short of the [titleIcons] at the right. Its height is
 * the same whatever is selected, so the list never moves. No game selected (no line to show): the title alone, on the icons'
 * centre line; the [line] off by a setting: the title where it sits with it ([gameListTitleTop]). Moved at layout, so a
 * step recomposes only the line that changes and the place.
 */
@Composable
private fun GameListHeader(
    frame: HomeFrame, facts: State<List<InfoLine>>, line: Boolean, titleOf: () -> String, placeOf: () -> String?,
    titleIcons: State<List<TopIconAction>>, fixed: Modifier, start: Dp, end: Dp,
    titleModifier: (String, TextStyle) -> Modifier, landed: () -> Boolean,
    iconsHere: Boolean = true,   // false: the page draws them on the top line, above a body pushed down
) {
    val height = gamesTabHeaderHeight(frame)
    val icons = titleIcons.value
    val iconsRoom = MENU_TAB_ROW_HEIGHT * icons.size - TOP_ICON_INSET
    Box(Modifier.fillMaxWidth().height(height.dp).then(fixed)) {
        GameHeaderLines(
            frame, height, HOME_ICONS_CENTRE, facts, line, Modifier.fillMaxWidth().padding(start = start, end = end + iconsRoom),
        ) { titleStyle ->
            WithTitle(titleOf) { title ->
                Row {
                    Text(
                        title, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).then(titleModifier(title, titleStyle)),
                    )
                    TitlePlace(placeOf, titleStyle, landed)
                }
            }
        }
        if (iconsHere) NxTopIcons(icons, Modifier.align(Alignment.TopEnd).padding(top = MENU_ICONS_TOP).height(MENU_ICONS_ROW).padding(end = end - TOP_ICON_INSET))
    }
}

/**
 * A two-line header's lines in a header [height] tall ([GameListHeader]'s, and List and Minimal Home's): the [title]
 * drawn in the style it is given (Home's strip type) over the selected game's [facts] ([HomeFactsLine]), the block
 * centred on [centre] (none: the header's middle). The title moves alone ([gameListTitleTop]); the lines keep their places.
 */
@Composable
internal fun GameHeaderLines(
    frame: HomeFrame, height: Float, centre: Float?, facts: State<List<InfoLine>>, line: Boolean, modifier: Modifier,
    title: @Composable (TextStyle) -> Unit,
) {
    val k = frame.stripScale
    val lh = homeStripLineH(frame)
    val block = gameListHeaderBlock(frame)
    val size = (HOME_STRIP_TYPE.sp * k).sp
    val titleStyle = TextStyle(fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = (HOME_STRIP_TYPE.lineH * k).sp, color = LocalNxColors.current.listText)
    val blockTop = gameListBlockTop(height, block, centre)
    Column(modifier.padding(top = blockTop.dp)) {
        // An outgoing line fades where it was.
        val shift = Modifier.offset { IntOffset(0, (gameListTitleTop(facts.value, line, height, block, lh, centre = centre) - blockTop).dp.roundToPx()) }
        Box(shift.height(lh.dp), contentAlignment = Alignment.CenterStart) { title(titleStyle) }
        GameListHeaderLine(facts, size, lh, homeStripPitch(frame))
    }
}

/** [GameListHeader]'s line under the title, [pitch] under it (the boxes may overlap, as the main menu's); [facts] read here. */
@Composable
private fun GameListHeaderLine(facts: State<List<InfoLine>>, size: TextUnit, lh: Float, pitch: Float) =
    HomeFactsLine(facts.value, size, Modifier.offset(y = (pitch - lh).dp).fillMaxWidth().height(lh.dp))

/** No page title line: a horizontal row's caption keeps the rows that rank first ([com.nxredux.mobile.ui.nx.gameCaptionRows]). */
private val NoCaptionLine: () -> List<InfoLine> = { emptyList() }

/** The page's icons as they are now ([titleIcons] read here), so icons coming or going recompose only these. */
@Composable
private fun TitleIcons(titleIcons: State<List<TopIconAction>>, modifier: Modifier, scrim: Boolean = false) = NxTopIcons(titleIcons.value, modifier, scrim)

/** [content] given the hints as they are now ([hints] read here), so a change of hints recomposes only this. */
@Composable
private fun WithHints(hints: () -> List<Hint>, content: @Composable (List<Hint>) -> Unit) = content(hints())

/** [content] given the title as it is now ([titleOf] read here), so a title that follows the selection recomposes only this. */
@Composable
private fun WithTitle(titleOf: () -> String, content: @Composable (String) -> Unit) = content(titleOf())

/**
 * The selected game's place after a game list's title ("   3 / 15", the hint grey), never cut. Read here, not by the page,
 * so a selection move recomposes this text alone; hidden until a Minimal morph's title has [landed].
 */
@Composable
private fun TitlePlace(placeOf: () -> String?, titleStyle: TextStyle, landed: () -> Boolean) {
    val place = placeOf() ?: return
    Text(
        "   $place", style = titleStyle.copy(color = LocalNxColors.current.hint), maxLines = 1, softWrap = false,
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
 * Whether a game list in [style] has the two-line header, its title over the selected game's line: List, Minimal and
 * Grid. Carousel and Backdrop show the game's info in their captions.
 */
internal fun gameListTopStats(style: MenuStyle): Boolean =
    when (style) {
        MenuStyle.LIST, MenuStyle.MINIMAL, MenuStyle.GRID -> true
        MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> false
    }

/**
 * What fills a game list's title room ([GameListBody.title]): the two-line header, a title row, or nothing; or, a
 * Grid, Home's top block over Home's unit grid ([HOME_GRID]), the grid drawing both.
 */
internal enum class GameListTitle { HEADER, TITLE, NONE, HOME_GRID }

/**
 * A game list's body in its page. The rooms come from the frame and its [style] alone, so no setting moves them: [top]
 * dp of the title's room (the header's where the style has one, else a title row's), the hint bar's row kept under the
 * body, [barRoom] dp, shown, hidden or on a touch-only screen with no bar ([keepBarRoom]; the Games tab has its tab
 * row there instead, and Minimal's band runs to the box's bottom). What is drawn follows the settings: what fills the title's room
 * ([title]), whether the header shows its info [line], and whether the bar's hints are hidden ([hintsHidden]).
 */
internal data class GameListBody(
    val top: Float, val keepBarRoom: Boolean, val barRoom: Float?,
    val title: GameListTitle, val line: Boolean, val hintsHidden: Boolean,
)

/**
 * [GameListBody] for a game list in [style] on frame [f], the Games tab's with [tabbed], under [chrome]. Every list's top
 * is the Games tab's, on Home's icons' line: a console's list keeps only its hint bar.
 */
internal fun gameListBody(style: MenuStyle, f: HomeFrame, tabbed: Boolean, chrome: LauncherChrome): GameListBody {
    val header = gameListTopStats(style)
    val homeGrid = style == MenuStyle.GRID
    return GameListBody(
        top = when {
            homeGrid -> 0f
            header -> gamesTabHeaderHeight(f)
            else -> MENU_TAB_ROW_HEIGHT.value
        },
        keepBarRoom = !tabbed,
        // The bar's room as the shown bar takes it at its least ([LocalNxHintBarHeight]), with buttons or touch alone; the
        // List's the main menu's bottom row's room, so its rows land on the main menu Lists'.
        barRoom = when { tabbed -> null; style == MenuStyle.LIST -> MENU_BOTTOM_ROW_ROOM.value; else -> MENU_TAB_ROW_HEIGHT.value },
        title = when { homeGrid -> GameListTitle.HOME_GRID; !chrome.listTitle -> GameListTitle.NONE; header -> GameListTitle.HEADER; else -> GameListTitle.TITLE },
        line = chrome.listTitle && chrome.extraInfo,
        hintsHidden = tabbed || chrome.emptyBarRoom || chrome.noBar,
    )
}

/** A game list's header lines on [f], dp from the title's top to its one line's bottom. */
internal fun gameListHeaderBlock(f: HomeFrame): Float = homeStripPitch(f) + homeStripLineH(f)

/** A game list's header's height on [f] ([gameListTopStats]): its lines ([gameListHeaderBlock]), never under the icons' row. */
internal fun gameListHeaderHeight(f: HomeFrame): Float =
    maxOf(MENU_TAB_ROW_HEIGHT.value, gameListHeaderBlock(f) + 2 * HOME_GRID_HEADER_PAD)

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
 * A game list header's one line under the title, of the selected game's [facts] (its stats and its details, both kinds
 * whatever Layouts → Game info says: [gameInfoApart]). A played game: its play time. Any other: the kind Game info
 * picks ([achievements]: the count with its next goal; else the genre with "<year> · <publisher>"), the details where
 * the achievements have nothing for the game (no set, signed out), else the stand-in genre tag ([NO_GENRE]), so a
 * game's line is never empty and the title keeps its place.
 */
internal fun gameListHeaderLine(facts: List<InfoLine>, achievements: Boolean): List<InfoLine> {
    val time = facts.filter { it.kind == InfoKind.TIME }
    if (time.isNotEmpty()) return time
    val ra = facts.filter { it.kind == InfoKind.ACHIEVEMENTS || it.kind == InfoKind.NEXT }
    val details = facts.filter { it.kind == InfoKind.GENRE || it.kind == InfoKind.RELEASE }
    return (if (achievements) ra.ifEmpty { details } else details).ifEmpty { listOf(InfoLine(InfoKind.GENRE, NO_GENRE)) }
}

/**
 * A game list header's line ([gameListHeaderLine]) for [game] (none: no line), from the list's [gameInfo] and [meta];
 * [achievements]: Layouts → Game info picks achievements. Every list with that header uses it, the Game Switcher's too.
 */
internal fun gameListHeaderFor(gameInfo: Map<String, GameInfo>, now: Long, game: GameEntry?, meta: GameMeta, achievements: Boolean): List<InfoLine> =
    game?.let { gameListHeaderLine(gameInfoApart(gameInfo, now, it, meta), achievements) }.orEmpty()

/**
 * The title's line box top, dp from the top of a game list's two-line header ([gameListTopStats]), [height] tall: the
 * [block] (the title and its [lineH] line) centred in the header. With the [line] shown and nothing in it ([facts]
 * empty: no game selected, as a game always has a line, [gameListHeaderLine]) the title is alone, its box centred on
 * the icons' row ([iconsH], the header's top), never higher than the block's top (a huge font). The line turned off by
 * a setting (Extra info off, two screens) keeps the block's place, so the setting never moves the title.
 */
internal fun gameListTitleTop(
    facts: List<InfoLine>, line: Boolean, height: Float, block: Float, lineH: Float, iconsH: Float = MENU_TAB_ROW_HEIGHT.value,
    centre: Float? = null,   // the Games tab: the block, or the title alone, centred on the icons' centre
): Float {
    val normal = gameListBlockTop(height, block, centre)
    return if (!line || facts.isNotEmpty()) normal else maxOf((centre ?: (iconsH / 2)) - lineH / 2, normal)
}

/** A game list's chrome on two screens ([dual]): Extra info off, since the top screen shows the selected game's stats. */
internal fun gameListChrome(chrome: LauncherChrome, dual: Boolean): LauncherChrome = if (dual) chrome.copy(extraInfo = false) else chrome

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
