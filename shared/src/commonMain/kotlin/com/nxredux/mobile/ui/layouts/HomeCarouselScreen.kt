package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.components.LocalCarouselWhole
import com.nxredux.mobile.ui.components.LocalNxTapOpens
import com.nxredux.mobile.ui.homeMarks
import com.nxredux.mobile.ui.homeStripRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.Alignment
import com.nxredux.mobile.ui.games.nxEasedFade
import com.nxredux.mobile.ui.games.NX_TOP_BAND_REACH
import com.nxredux.mobile.ui.games.nxTopBandFade
import com.nxredux.mobile.ui.games.SHOW_OTHERS
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.games.HomeActionCard
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.TitlePage
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.BackdropGame
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.backdropGames
import com.nxredux.mobile.ui.components.LocalHomeRing
import com.nxredux.mobile.ui.gameGridTiles
import com.nxredux.mobile.ui.games.HomeAllGamesCard
import com.nxredux.mobile.ui.games.HomeMonthCard
import com.nxredux.mobile.ui.games.HomeWelcomeCard
import com.nxredux.mobile.ui.games.gamePictures
import com.nxredux.mobile.ui.games.homeMoreLabel
import com.nxredux.mobile.ui.games.homeCaptionLine
import com.nxredux.mobile.ui.games.homeStackInfo
import com.nxredux.mobile.ui.games.homeStackReason
import com.nxredux.mobile.ui.games.homeTopBadge
import com.nxredux.mobile.ui.games.homeDetailsName
import com.nxredux.mobile.ui.games.shortConsoleName
import com.nxredux.mobile.ui.listed
import com.nxredux.mobile.ui.shownInfo

private val NoCaptionTitle: () -> String? = { null }
private val NoCaptionInfo: () -> List<InfoLine> = { emptyList() }
private val NoCaptionBadge: () -> String? = { null }

/**
 * Shared 4-way Carousel/Backdrop dispatch (card vs cut-out × horizontal vs vertical) used by Home and game lists.
 */
@Composable
internal fun GameCarouselRow(
    cardArt: Boolean,
    vertical: Boolean,
    tiles: @Composable () -> List<GridTile>,
    games: @Composable () -> List<BackdropGame>,
    selection: () -> Int,
    onSelect: (Int) -> Unit,
    onOpen: (Int) -> Unit,
    onLongPress: ((Int) -> Unit)?,
    captionTitle: () -> String?,
    captionInfo: () -> List<InfoLine>,   // a vertical stack's caption: every line
    captionBadge: () -> String? = NoCaptionBadge,
    captionLine: () -> List<InfoLine>,   // a horizontal row's: its one line
    captionLayoutInfo: (() -> List<InfoLine>)? = null,
    modifier: Modifier = Modifier,
    layoutKey: Any? = null,
    alignment: VerticalListAlignment = VerticalListAlignment.DEFAULT,
    cardAspect: Float = 1f,
    onPageRows: ((Int) -> Unit)? = null,
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
    rowFocused: () -> Boolean = { true },
) {
    if (cardArt) {
        val list = tiles()
        if (vertical) NxCarouselStack(
            list, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
            captionTitle = captionTitle, captionInfo = captionInfo, captionBadge = captionBadge,
            modifier = modifier, layoutKey = layoutKey, alignment = alignment,
            onPageRows = onPageRows, cardAspect = cardAspect,
            itemOverride = itemOverride, rowFocused = rowFocused,
        ) else NxCarousel(
            list, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
            captionTitle = captionTitle, captionInfo = captionLine, captionBadge = captionBadge,
            modifier = modifier, layoutKey = layoutKey, cardAspect = cardAspect,
            itemOverride = itemOverride, rowFocused = rowFocused,
        )
    } else {
        val list = games()
        if (vertical) NxBackdropStack(
            list, emptyList(), selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
            captionTitle = captionTitle, captionInfo = captionInfo, captionBadge = captionBadge,
            modifier = modifier, layoutKey = layoutKey, alignment = alignment,
            onPageRows = onPageRows, itemOverride = itemOverride, rowFocused = rowFocused,
        ) else NxBackdrop(
            list, emptyList(), selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
            captionTitle = captionTitle, captionInfo = captionLine, captionBadge = captionBadge,
            modifier = modifier, layoutKey = layoutKey, captionLayoutInfo = captionLayoutInfo,
            itemOverride = itemOverride, rowFocused = rowFocused,
        )
    }
}

/** Shared Carousel body for Consoles, Collections, and Apps tabs (frameless row/stack, no caption block). */
@Composable
internal fun TabCarouselScreen(
    tiles: List<GridTile>, selection: () -> Int, vertical: Boolean,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    modifier: Modifier = Modifier, layoutKey: Any? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        val u = remember(frame) { homeUnits(frame) }
        val m = carouselBox(u)
        if (vertical) NxBackdropStack(
            null, tiles, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
            captionTitle = NoCaptionTitle, captionInfo = NoCaptionInfo, modifier = m, layoutKey = layoutKey,
        ) else NxBackdrop(
            null, tiles, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
            captionTitle = NoCaptionTitle, captionInfo = NoCaptionInfo, modifier = m, layoutKey = layoutKey,
        )
        CarouselVignettes(u, under = vertical)
    }
}

@Composable
internal fun HomeCarouselScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView, held: () -> Boolean,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onLayout: (HomeFrame) -> Unit,
    gameInfo: (MainRow) -> GameInfo?, modifier: Modifier = Modifier, layoutKey: Any? = null,
    tabMenu: Boolean = false, now: () -> Long = { 0L },
    art: CarouselArt = CarouselArt.DEFAULT,
    vertical: Boolean = false,
    alignment: VerticalListAlignment = VerticalListAlignment.DEFAULT,
    facts: (MainRow) -> List<InfoLine> = { emptyList() },
    synopsis: (MainRow) -> String? = { null },
    stored: (MainRow) -> StoredGameInfo? = { null },
    signedIn: Boolean = false,
) {
    HomePageShell(
        rows, selection, view, onSelect, onOpen, onLongPress, onLayout, modifier, layoutKey,
        overlay = { ctx ->
            if (ctx.tv && ctx.items.isNotEmpty()) {
                HomeTvDetails(rows, selection, ctx.stats, view, gameInfo, stored, signedIn, now, ctx.u, ctx.monthCells)
            }
        },
    ) { ctx ->
        val u = ctx.u
        val tv = ctx.tv
        val items = ctx.items
        if (items.isEmpty()) {
            return@HomePageShell
        }
        val stack = !tv && vertical
        val focus = ctx.parkedSelection
        val cards = remember(rows, tv) { homeCards(rows, tv) }
        val card = remember(cards, focus) { { cards.cardOf(focus()) } }
        val whole = remember(cards, card) { { c: Int -> c == cards.groupCard && card() == c } }
        val stats = ctx.stats
        val mode = LocalUnselectedArt.current
        val portrait = ctx.frame.portrait
        val mosaic = remember(view.newest, portrait) { view.newest.map { gamePictures(it, portrait) } }
        val longPress = onLongPress?.let { lp -> remember(rows, lp, tabMenu) { { i: Int -> if (homeCarouselMenu(rows.getOrNull(i), tabMenu)) lp(i) } } }
        val onTool = remember(items) { { items.getOrNull(focus())?.let(::homeStripRow) == true } }
        val title = remember(items) { { items.getOrNull(focus())?.let { homeDetailsName(it) } } }
        val console = remember(items) {
            {
                when (val r = items.getOrNull(focus())) {
                    is MainRow.PinnedTool -> PINNED_APP_LABEL
                    is MainRow.MoreTools -> homeMoreLabel(r.count)
                    else -> r?.listed()?.system?.displayName
                }
            }
        }
        val consoleShort = remember(items) { { items.getOrNull(focus())?.takeUnless(::homeStripRow)?.listed()?.system?.let(::shortConsoleName) } }
        val badge = remember(items) { { items.getOrNull(focus())?.takeUnless(::homeStripRow)?.let { homeTopBadge(it) } } }
        // Read through states, not keys: the caller's lambdas change with every refresh of the game info or the clock, and
        // a key would rebuild every lambda below with them; this way only what shows the line reads it again.
        val latestGameInfo by rememberUpdatedState(gameInfo)
        val latestNow by rememberUpdatedState(now)
        val shown = LocalLauncherChrome.current.toggles.home
        val pick = remember { listOf(InfoLine(InfoKind.COUNT, PICK_A_GAME)) }
        val homeTitle = LocalLauncherChrome.current.toggles.title(TitlePage.HOME)
        // Wide art has its caption under it, with the width for the console and the reason on one line; beside a taller
        // card that line would be cut, so there the console goes over the name.
        val oneLine = !stack && (art == CarouselArt.WHEEL || art == CarouselArt.LANDSCAPE)
        // A vertical stack's rows under the name; a horizontal row's one line.
        val info = remember(items, stats, facts, shown) {
            {
                when (val r = items.getOrNull(focus())) {
                    null -> emptyList()
                    MainRow.PickAGame -> pick
                    else -> if (homeStripRow(r)) emptyList() else shownInfo(homeStackInfo(r, facts(r), latestGameInfo(r), stats, latestNow()), shown)
                }
            }
        }
        val line = remember(items, stats, console, homeTitle, oneLine) {
            {
                when (val r = items.getOrNull(focus())) {
                    null -> emptyList()
                    MainRow.PickAGame -> pick
                    else -> {
                        val from = console().takeIf { oneLine && homeTitle.console }
                        if (homeStripRow(r)) listOfNotNull(from?.let { InfoLine(InfoKind.COUNT, it) }) else homeCaptionLine(r, latestGameInfo(r), stats, latestNow(), from)
                    }
                }
            }
        }
        val tapOpens = LocalNxTapOpens.current
        val cardOpens = remember(cards, tapOpens) { { c: Int -> tapOpens(cards.rowOf(c)) } }
        // The group's squares take their own taps: a swipe onto it selects its first tool, a tap between them opens none.
        val selectCard = remember(cards, focus, onSelect) { { c: Int -> if (c != cards.groupCard || focus() !in cards.group) onSelect(cards.rowOf(c)) } }
        val openCard = remember(cards, onOpen) { { c: Int -> if (c != cards.groupCard) onOpen(cards.rowOf(c)) } }
        val pressCard = longPress?.let { lp -> remember(cards, lp) { { c: Int -> if (c != cards.groupCard) lp(cards.rowOf(c)) } } }
        val override: (Int) -> (@Composable () -> Unit)? = remember(items, cards, view, ctx.monthCells, mosaic, mode, tapOpens, onSelect, onOpen, longPress) {
            { c ->
                val i = cards.rowOf(c)
                if (c == cards.groupCard) (@Composable {
                    // Its squares ring and tap as rows, not as the row's cards do.
                    CompositionLocalProvider(LocalHomeRing provides true, LocalNxTapOpens provides tapOpens) {
                        HomeToolsGroup(items, cards.group, selection, onSelect, onOpen, longPress, Modifier.fillMaxSize())
                    }
                }) else when (items.getOrNull(i)) {
                    MainRow.AllGames, MainRow.MonthCard, MainRow.ShowOthers, MainRow.PickAGame -> (@Composable {
                        HomeLitSquare(i, selection) { lit ->
                            val tint = homeArtTint(mode, lit, selection() < ctx.end)
                            val at = Modifier.fillMaxSize()
                            when (val row = items[i]) {
                                MainRow.AllGames -> HomeAllGamesCard(view.libraryGames, view.libraryConsoles, mosaic, lit, tint, held(), at)
                                MainRow.MonthCard -> view.strip?.let { HomeMonthCard(it, ctx.monthCells, lit, at) }
                                MainRow.ShowOthers -> HomeActionCard(row, SHOW_OTHERS, "Swap picks", lit, at)
                                else -> HomeWelcomeCard(view.libraryGames, lit, at)
                            }
                        }
                    })
                    else -> null
                }
            }
        }
        val reason = remember(items, stats) { { items.getOrNull(focus())?.let { homeStackReason(it, stats, latestNow()) } } }
        val caption = remember(console, consoleShort, reason, synopsis, tv, oneLine, shown, homeTitle, onTool) {
            GameCaption(
                console.takeIf { !oneLine && homeTitle.console },
                synopsis = { if (onTool()) null else items.getOrNull(focus())?.let(synopsis) }, hidden = tv,
                synopsisShown = shown.description, nameShown = homeTitle.name, reason = reason,
                overShort = consoleShort.takeIf { homeTitle.console },
            )
        }
        val box = if (tv) tvCarouselBox(u, hasDock = true) else carouselBox(u)
        val rowFocused = { selection() < ctx.end }
        CompositionLocalProvider(LocalGameCaption provides caption, LocalHomeRing provides false, LocalCarouselWhole provides whole, LocalNxTapOpens provides cardOpens, LocalLeftCarouselPeek provides !u.topRow, LocalCarouselBoxSlack provides if (tv) 0f else homeCarouselBoxSlack(u)) {
            GameCarouselRow(
                cardArt = art.card,
                vertical = stack,
                tiles = {
                    remember(items, cards, art) {
                        cards.map(items) { r ->
                            // Every other card as a game's: beside the selection the row dims what is not one, which sinks a grey card into the page.
                            r.listed()?.let { gameGridTiles(listOf(it), art).first().copy(marks = it.homeMarks) } ?: GridTile.Game(null, "")
                        }
                    }
                },
                games = { remember(items, cards, art) { cards.map(items) { r -> r.listed()?.let { backdropGames(listOf(it), art).first().copy(marks = it.homeMarks) } ?: BackdropGame(null, null, "", art = art) } } },
                selection = card,
                onSelect = selectCard, onOpen = openCard, onLongPress = pressCard,
                captionTitle = title, captionInfo = info, captionLine = line, captionBadge = badge,
                modifier = box, layoutKey = layoutKey, alignment = alignment,
                cardAspect = carouselCardAspect(art), itemOverride = override, rowFocused = rowFocused,
            )
        }
        CarouselVignettes(u, under = stack)
    }
}

/** Tablet Carousel box under the details area: ends at the dock margin when [hasDock], else the content bottom. */
internal fun tvCarouselBox(u: HomeUnits, hasDock: Boolean): Modifier {
    val bottom = if (hasDock) homeDockTop(u) - HOME_STRIP_MARGIN else homeViewBottom(u)
    return Modifier.fillMaxWidth().padding(top = homeTvGridTop(u).dp).height((bottom - homeTvGridTop(u)).dp)
}

internal fun homeCarouselMenu(row: MainRow?, tabMenu: Boolean = false): Boolean =
    row != null && (tabMenu || row != MainRow.PickAGame)

/**
 * Extra height in dp vs the controller-chrome baseline (no edge, top row + hints shown) so
 * [carouselLeftAnchored] stays stable when chrome toggles change.
 */
internal fun homeCarouselBoxSlack(u: HomeUnits): Float {
    val ref = u.copy(edge = 0f, hints = true, topRow = true)
    return (homeViewBottom(u) - homeUntitledTop(u)) - (homeViewBottom(ref) - homeUntitledTop(ref))
}

val LocalCarouselBoxSlack = compositionLocalOf { 0f }

internal fun carouselBox(u: HomeUnits): Modifier =
    Modifier.fillMaxSize().liftedBy(homeTopRowRoom(u).dp).padding(top = homeUntitledTop(u).dp, bottom = (u.h - homeViewBottom(u)).dp)

/**
 * A Carousel's or a List's edges: black easing in to the top and the bottom alike, under the icons and the hints, so
 * nothing cuts a Backdrop picture or a card passing under them in a line. [under]: cards pass under the top row, whose
 * words then need a darker ground ([nxTopBandFade]).
 */
@Composable
internal fun BoxScope.CarouselVignettes(u: HomeUnits, under: Boolean = false) {
    val ground = LocalNxColors.current.background
    val room = Modifier.fillMaxWidth().height(carouselVignette(u.h).dp)
    val top = if (under && u.topRow) Modifier.fillMaxWidth().height((u.edge + u.row).dp + NX_TOP_BAND_REACH).nxTopBandFade(ground)
        else room.nxEasedFade(ground, CAROUSEL_VIGNETTE_ALPHA, fromTop = true)
    Box(Modifier.align(Alignment.TopCenter).offset(y = -homeTopRowRoom(u).dp).then(top))
    Box(room.align(Alignment.BottomCenter).nxEasedFade(ground, CAROUSEL_VIGNETTE_ALPHA))
}

/** How far a vignette reaches into a page [h] tall. */
internal fun carouselVignette(h: Float): Float = (h / 8f).coerceIn(46f, 72f)

private const val CAROUSEL_VIGNETTE_ALPHA = 0.78f

internal const val PINNED_APP_LABEL = "Pinned App"
