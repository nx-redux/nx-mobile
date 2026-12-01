package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.nx.HomeFactsLine
import com.nxredux.mobile.ui.nx.carouselGameLines
import com.nxredux.mobile.ui.nx.HOME_GRID_HEADER_PAD
import com.nxredux.mobile.ui.nx.homeStripPitch
import com.nxredux.mobile.ui.nx.homeStripLineH
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.HOME_LIST_GAP_ROWS
import com.nxredux.mobile.ui.nx.LocalNxHintBarEnd
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.nxModalText
import com.nxredux.mobile.ui.nx.touchOnly
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.ui.nx.touchIcons
import com.nxredux.mobile.settings.BackdropArt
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
import com.nxredux.mobile.ui.nx.BandGround
import com.nxredux.mobile.ui.nx.GameInfoPlacement
import com.nxredux.mobile.ui.nx.LauncherChrome
import com.nxredux.mobile.ui.nx.NxTopIcons
import com.nxredux.mobile.ui.nx.LocalNxListTopCut
import com.nxredux.mobile.ui.nx.nxListTopCut
import com.nxredux.mobile.ui.nx.rememberNxListTopCut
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
import com.nxredux.mobile.ui.nx.NxCarouselStack
import com.nxredux.mobile.ui.nx.NxRow
import com.nxredux.mobile.ui.nx.NxHintsBand
import com.nxredux.mobile.ui.nx.NxScreenScaffold
import com.nxredux.mobile.ui.nx.NxTapNeverOpens
import com.nxredux.mobile.ui.nx.NxTileGrid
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
 * A game list under its [title] (the console's or collection's name, grey), where the main menu has its tab row. The
 * selection-dependent inputs ([selectedIndex], [canResume], [canOpen], [info], [tileInfo]) are lambdas read only where
 * they show (the row or list, the caption, the hints, the info band), so a selection change recomposes those alone.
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
    info: () -> List<InfoLine> = { emptyList() },   // the selected game's info (gameInfoLines): List's band, Carousel's and Backdrop's caption
    style: MenuStyle = MenuStyle.LIST,    // the game list style
    orientation: MenuOrientation = MenuOrientation.HORIZONTAL,   // the game list orientation (Carousel / Backdrop: Vertical is the stack)
    alignment: VerticalListAlignment = VerticalListAlignment.LEFT,   // Vertical: the stack's side (Layouts → Vertical alignment)
    onGridLayout: (Int) -> Unit = {},   // a Grid reports its column count
    onPageRows: ((Int) -> Unit)? = null,   // a List, Minimal or vertical stack reports the items one screen shows (LEFT / RIGHT page)
    tileInfo: (Int) -> List<InfoLine> = { emptyList() },   // Grid: a game's count-only info, in its tile (read lazily per tile)
    layoutKey: Any? = null,               // the list laid out (its source): a Grid re-reports its columns, a Carousel / Backdrop row snaps, for each
    artBox: Boolean = false,   // Layouts → List art is a boxed picture: the names stop short of it
    backdropArt: BackdropArt = BackdropArt.BOX3D,   // Layouts → Backdrop art
    onSearch: (() -> Unit)? = null,       // the list can be searched: the Search icon (touchscreens)
    onLayout: (() -> Unit)? = null,       // the Layout icon (touchscreens), opening its dropdown
    layoutOpen: Boolean = false,          // the dropdown is open: its icon lit
    layoutGlyph: LayoutGlyphSpec? = null, // the layout in use, drawn as the Layout icon
    onPanel: (() -> Unit)? = null, // the panel's icon (touchscreens) and X's hint: the Details panel
    panelOn: () -> Boolean = { true },   // [onPanel]'s icon, hint and caption tap show on the highlighted game; read where they show
    panelOpen: Boolean = false,    // the panel is open: its icon lit
    panelDual: Boolean = false,           // two screens: the panel holds the achievements alone, its X hint and icon named so ([panelLabel])
    headerNext: Boolean = false,          // the header keeps its third row ([gameListHeaderNext])
    minimalOpening: MinimalOpening? = null,   // Minimal: this list's selected row opening as a folder: the others fade
    jumpHint: Boolean = false,            // the Games tab: L2 Jump leads the hints
    // The Games tab: the main menu's bottom row in the hint bar's place, given the hints ([GameListFrame]'s tabRow).
    tabRow: (@Composable (hints: State<List<Hint>>) -> Unit)? = null,
    onKidsLock: (() -> Unit)? = null,     // the Games tab in a Kids play window: the lock icon, as the main menu's
    titleFor: (() -> String)? = null,     // the Games tab: its title as it is now (the highlighted game's console), read where drawn
) {
    val index = rememberUpdatedState(selectedIndex)
    val resume = rememberUpdatedState(canResume)
    val open = rememberUpdatedState(canOpen)
    val netplay = rememberUpdatedState(canNetplay)
    val panel = rememberUpdatedState(panelOn)
    val panelNow = remember { { panel.value() } }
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
            title, style, hints, { index.value() }, dataKey = listOf(entries, showTag, backdropArt), orientation = orientation, alignment = alignment,
            gridTiles = { gameGridTiles(entries) }, backdropGames = { backdropGames(entries, backdropArt) },
            listRows = { entries.map { NxRow(it.shown, secondary = if (showTag) tagLine(it) else it.game.subtitle, tag = it.game.badge) } },
            minimalRows = { entries.map { NxRow(it.shown) } },
            captionTitle = { entries.getOrNull(index.value())?.shown },
            captionBadge = { entries.getOrNull(index.value())?.game?.badge },
            onSelect = onSelect, onOpen = onOpen, modifier = modifier, onHint = onHint, onLongPress = onLongPress,
            info = info, onGridLayout = onGridLayout, onPageRows = onPageRows, tileInfo = tileInfo, layoutKey = layoutKey,
            emptyText = emptyText.takeIf { entries.isEmpty() }, artBox = artBox,
            onSearch = onSearch, onLayout = onLayout, layoutOpen = layoutOpen, layoutGlyph = layoutGlyph,
            onPanel = onPanel, panelOn = panelNow, panelOpen = panelOpen, minimalOpening = minimalOpening,
            tabRow = tabRow, onKidsLock = onKidsLock, titleFor = titleFor, panelDual = panelDual, headerNext = headerNext,
            placeOf = { placeLabel(index.value(), entries.size) },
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
 * Whether a List has no hint bar: Button hints hidden ([emptyBarRoom]), or a touch-only screen ([touch]). A game list
 * with Page title Off then shows the selected game's stats in the bar's row (with the title, under it:
 * [gameListTopStats]); the switcher's List and [Home's List][com.nxredux.mobile.ui.nx.HomeListScreen] always do.
 */
internal fun gameListInfoInBarRow(emptyBarRoom: Boolean, touch: Boolean): Boolean = emptyBarRoom || touch

/** No info: the band of a List whose stats are not shown ([gameListInfoInBarRow] false). */
internal val NoGameInfo: () -> List<InfoLine> = { emptyList() }

/**
 * A game list's page under its grey [title], in its [style]: the body of [GameListScreen]. The Games tab ([tabRow]) has
 * a console list's top: the title row ([titleFor]: the highlighted game's console, read where it is drawn), the
 * selected game's info under it, the same icons (and, in a Kids play window, the main menu's lock), all following
 * Layouts → Page title as a console list's; and the main menu's bottom row ([MenuBottomRow], given the [hints]) where
 * a game list has its hint bar, shown as the main menu shows it ([LauncherChrome.tabRow]). The style's items are built only for the style shown,
 * once per [dataKey]: [gridTiles] (Grid, Carousel), [backdropGames] (Backdrop's games row), [listRows] (List; App draws the selected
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
    info: () -> List<InfoLine> = { emptyList() }, onGridLayout: (Int) -> Unit = {},
    onPageRows: ((Int) -> Unit)? = null,
    tileInfo: (Int) -> List<InfoLine> = { emptyList() }, layoutKey: Any? = null,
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
    onKidsLock: (() -> Unit)? = null,   // the Games tab: the main menu's lock icon (a Kids play window)
    titleFor: (() -> String)? = null,   // the Games tab: [title] as it is now, read only where it is drawn
    placeOf: () -> String? = { null },   // the selected game's place in the list ([placeLabel]), after the title; read only where drawn
    panelDual: Boolean = false,   // two screens: the panel's icon is the trophy ([gameListTitleIcons])
    headerNext: Boolean = false,   // the header keeps its third row ([gameListHeaderNext])
) {
    // Layouts → Page title and Button hints, in effect ([LocalLauncherChrome]): hidden, the hint bar keeps its room; the
    // title's goes to the body (a List gets more rows, the other styles centre in it). The Games tab's as a console list's.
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
    val titleIcons = remember(chrome, iconHints, onHint, recentIcon, touch, touchscreen, onSearch, onLayout, layoutOpen, onPanel, panelNow, panelOpen, onKidsLock, layoutGlyph, panelDual) {
        derivedStateOf {
            gameListTitleIcons(
                chrome, iconHints.value, onHint, recentIcon, touch, touchscreen, onSearch, onLayout, layoutOpen, onPanel?.takeIf { panelNow.value }, panelOpen, onKidsLock, layoutGlyph,
                panelDual = panelDual,
            )
        }
    }
    val anyIcons by remember(titleIcons) { derivedStateOf(structuralEqualityPolicy()) { titleIcons.value.isNotEmpty() } }
    // The Games tab's top band, title header and icons stay put while the pages slide between tabs, as the main menu's.
    val fixed = if (tabbed) Modifier.pageFixed() else Modifier
    // The Games tab has no hint bar: its hints go to the bottom row, and the body runs down to it. Read inside the
    // bodies, so a change of hints recomposes the bar's holder, not this page.
    val barHints = { if (tabbed) emptyList() else hints.value }
    val noBar = tabbed || chrome.emptyBarRoom
    // The selected game's name and info open the Details panel too, as its icon does (Carousel, Backdrop, List's info).
    val captionTap = remember(onPanel, panelNow) { derivedStateOf { onPanel?.takeIf { panelNow.value } } }
    val iconsUp = !chrome.listTitle && anyIcons   // the icons at the page's top right
    val topCut = rememberNxListTopCut()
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
    val topStats = gameListTopStats(style, chrome.listTitle, chrome.extraInfo)
    // The hint bar as the main menu's tab row, in its place: on the page inset both sides ([LocalNxHintBarStart]), as the
    // title and the names, and the tab row's height ([LocalNxHintBarHeight]), its hints where the tab words sit.
    val inset = nxPageInset()
    CompositionLocalProvider(LocalCaptionTap provides captionTap, LocalNxHintBarStart provides inset.start, LocalNxHintBarEnd provides inset.end, LocalNxHintBarHeight provides MENU_TAB_ROW_HEIGHT) {
        Box(modifier.fillMaxSize().onGloballyPositioned { pageBox[0] = it }) {
            // The main menu's top band behind the title, so the rows line up with the tabs' and the grey name reads over art.
            // Not over a Backdrop picture: its shade does this job, and the two would stack; nor over Minimal's names, which
            // stop at their band's edges, faded to nothing before the title. No title, no band, unless a List runs up under
            // the page's icons: they keep the band, as the main menu's List does.
            if (style != MenuStyle.BACKDROP && style != MenuStyle.MINIMAL && chrome.listTitle || style == MenuStyle.LIST && iconsUp) Box(Modifier.fillMaxWidth().height(MENU_TAB_ROW_HEIGHT + NX_TOP_BAND_REACH).then(fixed).nxTopBandFade(LocalNxColors.current.background))
            Column(Modifier.fillMaxSize()) {
                // Words and bars on the page inset in every layout, as Home's stats and tab words: the title, its facts line,
                // the names, the hint bar. Backdrop: the title over the selected game's screenshot.
                val textStart = inset.start
                // Where a B morph back to a Minimal tab starts (while this page shows); hidden while the name flies in.
                fun titleModifier(title: String, titleStyle: TextStyle) = Modifier.onGloballyPositioned {
                    titleText[0] = it
                    if (minimalPage?.live?.value == true) morphPlace(it).let { (at, s) -> minimalPage.morph.title = MorphText(title, at, it.size.width.toFloat(), s, titleStyle) }
                }.graphicsLayer { alpha = if (flown.value < 1f) 0f else 1f }
                // The page's icons at the title's right ([gameListTitleIcons]). With the selected game's info shown under
                // it ([gameListTopStats]: List, Minimal and Grid), the main menu's two-line header instead ([GameListHeader]).
                var headerExtraTop = 0f
                if (chrome.listTitle && topStats) {
                    val k = nxTextScale()
                    val frame = HomeFrame(0f, 0f, LocalPortrait.current, textScale = LocalDensity.current.fontScale, stripScale = k)
                    val next = headerNext
                    val height = gameListHeaderHeight(frame, next)
                    headerExtraTop = height - MENU_TAB_ROW_HEIGHT.value
                    // A Grid's header: the stats alone, its details in the selected tile ([gridHeaderInfo]). Equal facts
                    // keep one list, so a step between games with the same lines redraws none.
                    val facts = remember(style, topStats, info) {
                        derivedStateOf(structuralEqualityPolicy()) { if (style == MenuStyle.GRID) gridHeaderInfo(topStats, info()) else info() }
                    }
                    GameListHeader(
                        frame, next, facts, titleOf, placeOf, titleIcons, fixed, inset.start, inset.end,
                        { t, st -> titleModifier(t, st) }, { flown.value >= 1f },
                    )
                } else if (chrome.listTitle) {
                    val titleStyle = menuTitleStyle()
                    WithTitle(titleOf) { title -> MenuTitleRow(
                        title, modifier = fixed, overArt = style == MenuStyle.BACKDROP, textStart = textStart,
                        textModifier = titleModifier(title, titleStyle),
                        place = { TitlePlace(placeOf, titleStyle) { flown.value >= 1f } },
                        trailing = { NxTopIcons(titleIcons.value) },
                    ) }
                }
                // Hidden: a List runs up into its room; a Grid, Carousel or Backdrop (row or stack) takes it into its box,
                // sized as with the title, centred in the taller box. A Backdrop's picture stays put. With the page's icons
                // up there (Button hints hidden too, or touch), every layout keeps the row's room clear instead ([topIconsRoom]).
                // A List runs up under the icons too, its rows level with them stopping short of them ([LocalNxListTopCut]).
                val top = topIconsRoom(chrome.listTitle, anyIcons)
                if (top.pad > 0.dp && style != MenuStyle.LIST) Spacer(Modifier.height(top.pad))
                val titleRoom = top.titleRoom
                // A Grid, Carousel or Backdrop body in the scaffold's slot: no info band (a Grid's game info is in its tile, a
                // row's under its centre item), so it runs from the title down to the hint bar, or with Button hints hidden
                // down to the bottom: nothing goes in the bar's row, so no room is kept for it. The scaffold draws no list
                // here, so its index is unused.
                val slot = @Composable { body: @Composable (Modifier) -> Unit ->
                    NxScreenScaffold(
                        rows = emptyList(), selectedIndex = 0,
                        hints = barHints(), onSelect = onSelect, onOpen = onOpen, modifier = Modifier.weight(1f), onHint = onHint, grid = body,
                        hideHints = noBar, keepBarRoom = !noBar,
                    )
                }
                when (style) {
                    MenuStyle.GRID -> {
                        val tiles = remember(dataKey) { gridTiles() }
                        val shownTileInfo = remember(topStats, tileInfo) { gridTileInfo(topStats, tileInfo) }
                        slot { m ->
                            NxTileGrid(
                                tiles, selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                onColumns = onGridLayout, tileInfo = shownTileInfo,
                                modifier = m, layoutKey = layoutKey, games = true,   // on the gutter, in line with the title
                            )
                        }
                    }
                    // Carousel and Backdrop: the selected game's name and [info] at the centre item (a horizontal Carousel's
                    // stats in its picture and its details under the name, [carouselGameLines]; the others' all in the caption).
                    MenuStyle.CAROUSEL -> {
                        val tiles = remember(dataKey) { gridTiles() }
                        slot { m ->
                            // Vertical: the tiles stacked on end, Backdrop's three-row caption beside them.
                            if (orientation == MenuOrientation.VERTICAL) NxCarouselStack(
                                tiles, selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = info, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey, alignment = alignment,
                                titleRoom = titleRoom, onPageRows = onPageRows, drained = true,
                            ) else NxCarousel(
                                tiles, selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = info, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey, titleRoom = titleRoom,
                                gameList = true, gameDetails = chrome.extraInfo, drained = true,   // Extra info off: no details to keep room for
                            )
                        }
                    }
                    MenuStyle.BACKDROP -> {
                        val games = remember(dataKey) { backdropGames() }
                        slot { m ->
                            // Vertical: the box art stacked on end, the caption beside it; the picture behind is the same.
                            if (orientation == MenuOrientation.VERTICAL) NxBackdropStack(
                                games, emptyList(), selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = info, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey, alignment = alignment,
                                titleRoom = titleRoom, onPageRows = onPageRows,
                            ) else NxBackdrop(
                                games, emptyList(), selectedIndex, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
                                captionTitle = captionTitle, captionInfo = info, captionBadge = captionBadge, modifier = m, layoutKey = layoutKey, titleRoom = titleRoom,
                            )
                        }
                    }
                    // Minimal: the names alone (no art, tags or info), in the band from the title (or icons' room) to the hint
                    // bar's top, or the page's bottom with hints hidden.
                    MenuStyle.MINIMAL -> {
                        val names = remember(dataKey) { minimalRows() }
                        val anchorTop = if (headerExtraTop > 0f) -headerExtraTop else null
                        WithHints(barHints) { shownHints ->
                            MinimalScreen(
                                names, selectedIndex, shownHints, onSelect, onOpen, onLongPress, onHint, minimalSelected,
                                Modifier.weight(1f).zIndex(-1f), hideHints = noBar, toBoxBottom = noBar,
                                layoutKey = layoutKey, leaving = minimalOpening != null, tapOpens = LocalNxTapOpens.current,
                                onPageRows = onPageRows,
                                anchorTop = anchorTop,
                            )
                        }
                    }
                    // List: the rows fade where more scrolls in (no band, no arrows), between a main menu List's gaps.
                    // The Games tab's List with its tab row shown: a console list's rows, down to the tab row in the hint
                    // bar's place (no info band: that row is the tab row's).
                    MenuStyle.LIST -> if (tabbed && chrome.tabRow) {
                        val rows = remember(dataKey) { listRows() }
                        BoxWithConstraints(Modifier.weight(1f)) {
                            MainListBody(
                                rows, selectedIndex, if (iconsUp) MENU_TAB_ROW_HEIGHT else 0.dp, onSelect, onOpen, onLongPress,
                                endRoom = if (artBox) listArtLabelEnd(maxWidth.value, inset.end.value).dp else 0.dp, onPageRows = onPageRows,
                                gapRows = if (topStats) HOME_LIST_GAP_ROWS else 0f,
                            )
                        }
                    } else {
                        val rows = remember(dataKey) { listRows() }
                        // The selected game's info shows under the title ([topStats]); with Page title Off, in the hint bar's
                        // row when there is no bar (hints hidden, or touch only; the Games tab has none), only that row
                        // shaded. Extra info off leaves nothing for it, so its room goes too.
                        val barHidden = tabbed || gameListInfoInBarRow(chrome.emptyBarRoom, touchOnly())
                        val inRow = gameListInfoInRow(barHidden, chrome.extraInfo, topStats)
                        GameInfoPlacement(if (inRow) info else NoGameInfo, Modifier.weight(1f), textStart = textStart, ground = if (inRow) BandGround.SHADE_WITH_INFO else BandGround.BAR, shade = false) { scaffoldModifier, infoBand ->
                            // The band's room goes to the rows; only its line in the bar's row ([NxHintsBand.barInfo]) stays.
                            val band = NxHintsBand(reserve = 0.dp, overlap = 0.dp, barInfo = infoBand.barInfo) {}
                            // The rows as the main menu's List draws them ([MainListBody]): the pill on the gutter, edge
                            // fades, the selection free until the second row from an edge; under the page's icons with no title.
                            NxScreenScaffold(
                                rows = emptyList(), selectedIndex = 0, hints = barHints(),
                                onSelect = onSelect, onOpen = onOpen, modifier = scaffoldModifier, onHint = onHint,
                                band = band, hideHints = barHidden, hintShade = inRow, keepBarRoom = true,   // hidden hints keep the bar's row, empty unless the info is in it
                                barRoom = gameListBarRoom(tabbed),
                                grid = { m ->
                                    BoxWithConstraints(m) {
                                        MainListBody(
                                            rows, selectedIndex, if (iconsUp) MENU_TAB_ROW_HEIGHT else 0.dp, onSelect, onOpen, onLongPress,
                                            endRoom = if (artBox) listArtLabelEnd(maxWidth.value, inset.end.value).dp else 0.dp, onPageRows = onPageRows,
                                            // Half a row's room under the stats line (shown under the title), as Home keeps under its stats.
                                            gapRows = if (topStats) HOME_LIST_GAP_ROWS else 0f,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
                // The Games tab: the main menu's bottom row where the hint bar would be (hidden as the main menu hides it).
                if (tabRow != null && chrome.tabRow) tabRow(hints)
            }
            // Page title Off, the icons the title row would hold sit at the page's top right over the body
            // (the title room above the list is [MENU_TAB_ROW_HEIGHT] tall), ending on the page inset like the title row's.
            if (iconsUp) TitleIcons(
                titleIcons,
                Modifier.align(Alignment.TopEnd).then(fixed).height(MENU_TAB_ROW_HEIGHT)
                    .padding(end = inset.end - TOP_ICON_INSET).nxListTopCut(topCut),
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
    chrome: LauncherChrome, hints: List<Hint>, onHint: ((NxButton) -> Unit)?, recentIcon: Boolean, touch: Boolean,
    touchscreen: Boolean = false, onSearch: (() -> Unit)? = null, onLayout: (() -> Unit)? = null, layoutOpen: Boolean = false,
    onPanel: (() -> Unit)? = null, panelOpen: Boolean = false,
    onKidsLock: (() -> Unit)? = null,   // the Games tab in a Kids play window: the Parent icon, after the rest
    layoutGlyph: LayoutGlyphSpec? = null,
    panelDual: Boolean = false,   // two screens: the panel holds the achievements alone
): List<TopIconAction> {
    if (onHint == null) return emptyList()
    val launcher = if (touchscreen) buildList {
        if (recentIcon) add(TopIconAction(Res.drawable.nav_icon_recent, "Recent") { onHint(NxButton.SELECT) })
        onSearch?.let { add(TopIconAction(Res.drawable.nav_icon_search, "Search", onClick = it)) }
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
 * A game list's two-line header ([gameListTopStats]), as the main menu's (Consoles' name over its count, [GridTitleLines]):
 * the title in Home's strip type on the first line, the selected game's [facts] under it ([HomeFactsLine]), the block
 * centred in the header as [homeStatsHeader] centres it, short of the [titleIcons] at the right. Where the list keeps a
 * third line ([next]: [gameListHeaderRows]' second), it is kept whatever is selected, so the list never moves; without,
 * the header is two lines and the list has that room. A game with no lines to show: the title alone, on the icons'
 * centre line ([gameListTitleTop]), moved at layout, so a step recomposes only the lines that change and the place.
 */
@Composable
private fun GameListHeader(
    frame: HomeFrame, next: Boolean, facts: State<List<InfoLine>>, titleOf: () -> String, placeOf: () -> String?,
    titleIcons: State<List<TopIconAction>>, fixed: Modifier, start: Dp, end: Dp,
    titleModifier: (String, TextStyle) -> Modifier, landed: () -> Boolean,
) {
    val k = frame.stripScale
    val lh = homeStripLineH(frame)
    val pitch = homeStripPitch(frame)
    val block = gameListHeaderBlock(frame, next)
    val height = gameListHeaderHeight(frame, next)
    val size = (HOME_STRIP_TYPE.sp * k).sp
    val titleStyle = TextStyle(fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = (HOME_STRIP_TYPE.lineH * k).sp, color = LocalNxColors.current.listText)
    val icons = titleIcons.value
    val iconsRoom = MENU_TAB_ROW_HEIGHT * icons.size - TOP_ICON_INSET
    val blockTop = (height - block) / 2
    Box(Modifier.fillMaxWidth().height(height.dp).then(fixed)) {
        Column(Modifier.fillMaxWidth().padding(start = start, end = end + iconsRoom, top = blockTop.dp)) {
            // The lines keep their places (an outgoing one fades where it was); only the title moves.
            val shift = Modifier.offset { IntOffset(0, (gameListTitleTop(facts.value, next, height, block, lh, pitch) - blockTop).dp.roundToPx()) }
            Box(shift.height(lh.dp), contentAlignment = Alignment.CenterStart) { WithTitle(titleOf) { title ->
                Row {
                    Text(
                        title, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).then(titleModifier(title, titleStyle)),
                    )
                    TitlePlace(placeOf, titleStyle, landed)
                }
            } }
            GameListHeaderLines(facts, next, size, lh, pitch)
        }
        NxTopIcons(icons, Modifier.align(Alignment.TopEnd).height(MENU_TAB_ROW_HEIGHT).padding(end = end - TOP_ICON_INSET))
    }
}

/** [GameListHeader]'s lines under the title, each [pitch] under the last (the boxes may overlap, as the main menu's). */
@Composable
private fun GameListHeaderLines(facts: State<List<InfoLine>>, next: Boolean, size: TextUnit, lh: Float, pitch: Float) {
    val (first, second) = gameListHeaderRows(facts.value, next)
    HomeFactsLine(first, size, Modifier.offset(y = (pitch - lh).dp).fillMaxWidth().height(lh.dp))
    if (next) HomeFactsLine(second, size, Modifier.offset(y = (2 * (pitch - lh)).dp).fillMaxWidth().height(lh.dp))
}

/** The page's icons as they are now ([titleIcons] read here), so icons coming or going recompose only these. */
@Composable
private fun TitleIcons(titleIcons: State<List<TopIconAction>>, modifier: Modifier) = NxTopIcons(titleIcons.value, modifier)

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
 * Whether a game list in [style] shows the selected game's info on a line under its title ([titleShown]; Extra info
 * [extraInfo] on): List, Minimal and Grid, hint bar shown or not. Carousel and Backdrop show theirs in their captions.
 */
internal fun gameListTopStats(style: MenuStyle, titleShown: Boolean, extraInfo: Boolean): Boolean =
    titleShown && extraInfo && when (style) {
        MenuStyle.LIST, MenuStyle.MINIMAL, MenuStyle.GRID -> true
        MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> false
    }

/**
 * The room a List game list's hint bar row (shown, kept empty, or touch only's info row) takes from the rows above: the
 * main menu's bottom row's ([MENU_BOTTOM_ROW_ROOM]), as the bar stands in its place, so the rows end where the main
 * menu's do on every screen. None on the Games tab ([tabbed]): its own bottom row is the main menu's.
 */
internal fun gameListBarRoom(tabbed: Boolean): Dp? = if (tabbed) null else MENU_BOTTOM_ROW_ROOM

/**
 * Whether a game list's header keeps its third row ([gameListHeaderRows]' second): where its games may show achievements
 * ([signedIn]) and Layouts → Details panel is [panelShown]. Decided for the list, not the highlighted game, so the
 * header's height, and the list under it, stay put as the selection moves.
 */
internal fun gameListHeaderNext(signedIn: Boolean, panelShown: Boolean): Boolean = signedIn && panelShown

/** A game list's header lines on [f], dp from the title's top to the last line's bottom: the facts', and the third row's with [next]. */
internal fun gameListHeaderBlock(f: HomeFrame, next: Boolean): Float = (if (next) 2 else 1) * homeStripPitch(f) + homeStripLineH(f)

/** A game list's header's height on [f] ([gameListTopStats]): its lines ([gameListHeaderBlock]), never under the icons' row. */
internal fun gameListHeaderHeight(f: HomeFrame, next: Boolean): Float =
    maxOf(MENU_TAB_ROW_HEIGHT.value, gameListHeaderBlock(f, next) + 2 * HOME_GRID_HEADER_PAD)

/**
 * A game list header's [facts] on its two rows under the title, the second kept only with [next] (without it all on
 * the first). A game showing its achievements: the count with its next goal on the first, so "Next:" reads as the
 * count's, and the play time under them. Any other: the facts with the release line ([ownRow]) under them.
 */
internal fun gameListHeaderRows(facts: List<InfoLine>, next: Boolean): Pair<List<InfoLine>, List<InfoLine>> = when {
    !next -> facts to emptyList()
    facts.any { it.kind == InfoKind.ACHIEVEMENTS } -> facts.partition { it.kind == InfoKind.ACHIEVEMENTS || it.kind == InfoKind.NEXT }
    else -> facts.partition { !it.ownRow }
}

/**
 * The title's line box top, dp from the top of a game list's two-line header ([gameListTopStats]), [height] tall: the
 * [block] (the title and its [lineH] lines, [pitch] apart) centred in the header, unless the row right under the title
 * draws nothing ([gameListHeaderRows]' first, of [facts] and [next]): the title is
 * then alone, its box centred on the icons' row ([iconsH], the header's top). Never higher than the block's top (a huge
 * font), and not where it would reach a line drawn on the row below. The header's height never changes with it, so
 * the list stays put; only the title moves.
 */
internal fun gameListTitleTop(
    facts: List<InfoLine>, next: Boolean, height: Float, block: Float, lineH: Float, pitch: Float,
    iconsH: Float = MENU_TAB_ROW_HEIGHT.value,
): Float {
    val normal = (height - block) / 2
    val (first, second) = gameListHeaderRows(facts, next)
    if (first.isNotEmpty()) return normal
    val alone = maxOf((iconsH - lineH) / 2, normal)
    return if (second.isNotEmpty() && alone + lineH > normal + 2 * pitch) normal else alone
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
 * Whether a List shows the selected game's info in the hint bar's row: the bar hidden ([barHidden]: hints hidden, touch
 * only, or the Games tab, which has no bar), Extra info on ([extraInfo]) and not already under the title ([topStats]).
 * The Games tab's tab row in that row is decided before this is asked: its List never puts the info there.
 */
internal fun gameListInfoInRow(barHidden: Boolean, extraInfo: Boolean, topStats: Boolean): Boolean =
    barHidden && extraInfo && !topStats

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
 * A game list Grid's line under its title: with that line shown ([topStats], [gameListTopStats]) the stats of the
 * selected game's [info] alone (the time, the achievements, the next goal: [carouselGameLines]' picture half), its details
 * going in the selected tile ([gridTileInfo]), so they never show twice. [info] has both whatever Layouts → Game info
 * says ([gameListInfo]). Without the line, [info] as it is (not drawn there).
 */
internal fun gridHeaderInfo(topStats: Boolean, info: List<InfoLine>): List<InfoLine> = if (topStats) carouselGameLines(info).picture else info

/**
 * A game list Grid's per-tile info, read lazily per tile as [tileInfo] ([entryTileInfo]): with the stats on the line under
 * the title ([topStats]) a tile's details alone (the genre, the release), else its stats line and details as they are.
 */
internal fun gridTileInfo(topStats: Boolean, tileInfo: (Int) -> List<InfoLine>): (Int) -> List<InfoLine> =
    if (topStats) { i -> carouselGameLines(tileInfo(i)).underTitle } else tileInfo
