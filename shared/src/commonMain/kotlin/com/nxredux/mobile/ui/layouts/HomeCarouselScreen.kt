package com.nxredux.mobile.ui.layouts

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.nxredux.mobile.ui.games.HomeMostPlayedCard
import com.nxredux.mobile.ui.games.HomeWelcomeCard
import com.nxredux.mobile.ui.games.gamePictures
import com.nxredux.mobile.ui.games.homeReason
import com.nxredux.mobile.ui.games.homeTopBadge
import com.nxredux.mobile.ui.games.homeTopName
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
    captionInfo: () -> List<InfoLine>,
    horizontalCaptionInfo: () -> List<InfoLine> = captionInfo,
    captionBadge: () -> String? = NoCaptionBadge,
    captionLine: () -> List<InfoLine> = NoCaptionInfo,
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
            captionTitle = captionTitle, captionInfo = horizontalCaptionInfo, captionBadge = captionBadge,
            modifier = modifier, layoutKey = layoutKey, cardAspect = cardAspect,
            captionLine = captionLine, itemOverride = itemOverride, rowFocused = rowFocused,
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
            captionTitle = captionTitle, captionInfo = horizontalCaptionInfo, captionBadge = captionBadge,
            modifier = modifier, layoutKey = layoutKey, captionLayoutInfo = captionLayoutInfo,
            captionLine = captionLine, itemOverride = itemOverride, rowFocused = rowFocused,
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
        val m = carouselBox(u, hasTools = false)
        if (vertical) NxBackdropStack(
            null, tiles, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
            captionTitle = NoCaptionTitle, captionInfo = NoCaptionInfo, modifier = m, layoutKey = layoutKey,
        ) else NxBackdrop(
            null, tiles, selection, onSelect = onSelect, onOpen = onOpen, onLongPress = onLongPress,
            captionTitle = NoCaptionTitle, captionInfo = NoCaptionInfo, modifier = m, layoutKey = layoutKey,
        )
        CarouselGrounds(u, hasTools = false, vertical, selection, tiles.size)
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
            if (!tv) HomeBottomBand(u, hasTools = ctx.hasTools)
            return@HomePageShell
        }
        val stack = !tv && vertical
        val focus = ctx.parkedSelection
        val stats = ctx.stats
        val mode = LocalUnselectedArt.current
        val portrait = ctx.frame.portrait
        val mosaic = remember(view.newest, portrait) { view.newest.map { gamePictures(it, null, portrait) } }
        val longPress = onLongPress?.let { lp -> remember(rows, lp, tabMenu) { { i: Int -> if (homeCarouselMenu(rows.getOrNull(i), tabMenu)) lp(i) } } }
        val pinned = remember(rows, ctx.end, tv, selection) { { homeCarouselPinned(rows, selection(), ctx.end, tv) } }
        val title = remember(items, stats, pinned) { { (pinned() ?: items.getOrNull(focus()))?.let { homeTopName(it, stats) } } }
        val console = remember(items, view.top, pinned) {
            {
                if (pinned() != null) PINNED_APP_LABEL
                else items.getOrNull(focus())?.let { r -> r.listed()?.system?.displayName ?: view.top?.system?.displayName.takeIf { r == MainRow.MostPlayedCard } }
            }
        }
        val badge = remember(items, view.top, pinned) {
            { if (pinned() != null) null else items.getOrNull(focus())?.let { homeTopBadge(it, view) } }
        }
        // Read through states, not keys: the caller's lambdas change with every refresh of the game info or the clock, and
        // a key would rebuild every lambda below with them; this way only what shows the line reads it again.
        val latestGameInfo by rememberUpdatedState(gameInfo)
        val latestNow by rememberUpdatedState(now)
        val gameReason = remember(items, stats) {
            { items.getOrNull(focus())?.let { r -> if (r == MainRow.PickAGame) PICK_A_GAME else homeReason(r, latestGameInfo(r), stats, latestNow()) }?.takeIf { it.isNotEmpty() }?.let { listOf(InfoLine(InfoKind.COUNT, it)) }.orEmpty() }
        }
        val shown = LocalLauncherChrome.current.toggles.home
        val allInfo = remember(items, stats, gameReason, facts) {
            {
                val r = items.getOrNull(focus())
                val more = r?.let(facts).orEmpty().filterNot { it.kind == InfoKind.TIME && homeReasonHasTime(r) }
                gameReason() + more
            }
        }
        val gameInfoLines = remember(allInfo, shown) { { shownInfo(allInfo(), shown) } }
        val reason = remember(gameReason, pinned) { { if (pinned() != null) emptyList() else gameReason() } }
        val info = remember(gameInfoLines, pinned) { { if (pinned() != null) emptyList() else gameInfoLines() } }
        val override: (Int) -> (@Composable () -> Unit)? = remember(items, view, stats, ctx.monthCells, ctx.mostPictures, mosaic, mode) {
            { i ->
                when (items.getOrNull(i)) {
                    MainRow.AllGames, MainRow.MostPlayedCard, MainRow.MonthCard, MainRow.PickAGame -> (@Composable {
                        HomeLitSquare(i, selection) { lit ->
                            val tint = homeArtTint(mode, lit, selection() < ctx.end)
                            val at = Modifier.fillMaxSize()
                            when (val row = items[i]) {
                                MainRow.AllGames -> HomeAllGamesCard(view.libraryGames, view.libraryConsoles, mosaic, lit, tint, held(), at)
                                MainRow.MostPlayedCard -> HomeMostPlayedCard(homeTopName(row, stats), view.strip?.most?.time, ctx.mostPictures, lit, tint, held(), at)
                                MainRow.MonthCard -> view.strip?.let { HomeMonthCard(it, ctx.monthCells, lit, at) }
                                else -> HomeWelcomeCard(view.libraryGames, lit, at)
                            }
                        }
                    })
                    else -> null
                }
            }
        }
        val homeTitle = LocalLauncherChrome.current.toggles.title(TitlePage.HOME)
        val caption = remember(console, synopsis, tv, shown, gameInfoLines, homeTitle, pinned) {
            GameCaption(
                console.takeIf { homeTitle.console }, oneRow = false,
                synopsis = { if (pinned() != null) null else items.getOrNull(focus())?.let(synopsis) }, hidden = tv,
                synopsisShown = shown.description, layoutInfo = gameInfoLines, nameShown = homeTitle.name,
            )
        }
        val box = if (tv) tvCarouselBox(u, hasDock = true) else carouselBox(u, ctx.hasTools)
        val rowFocused = { selection() < ctx.end }
        CompositionLocalProvider(LocalGameCaption provides caption, LocalHomeRing provides false, LocalCarouselBoxSlack provides if (tv) 0f else homeCarouselBoxSlack(u, ctx.hasTools)) {
            GameCarouselRow(
                cardArt = art.card,
                vertical = stack,
                tiles = { remember(items, art) { items.map { r -> r.listed()?.let { gameGridTiles(listOf(it), art).first() } ?: GridTile.Collection("") } } },
                games = { remember(items, art) { items.map { r -> r.listed()?.let { backdropGames(listOf(it), art).first() } ?: BackdropGame(null, null, "", art = art) } } },
                selection = focus,
                onSelect = onSelect, onOpen = onOpen, onLongPress = longPress,
                captionTitle = title, captionInfo = info, captionLine = reason, captionBadge = badge,
                modifier = box, layoutKey = layoutKey, alignment = alignment,
                cardAspect = carouselCardAspect(art), itemOverride = override, rowFocused = rowFocused,
            )
        }
        if (!tv) CarouselGrounds(u, hasTools = ctx.hasTools, stack, focus, items.size)
    }
}

/** Tablet Carousel box under the details area: ends at the dock margin when [hasDock], else the content bottom. */
internal fun tvCarouselBox(u: HomeUnits, hasDock: Boolean): Modifier {
    val bottom = if (hasDock) homeDockTop(u) - HOME_STRIP_MARGIN else homeViewBottom(u, hasTools = false)
    return Modifier.fillMaxWidth().padding(top = homeTvGridTop(u).dp).height((bottom - homeTvGridTop(u)).dp)
}

internal fun homeCarouselMenu(row: MainRow?, tabMenu: Boolean = false): Boolean =
    row != null && (tabMenu || row != MainRow.PickAGame)

/**
 * Extra height in dp vs the controller-chrome baseline (no edge, top row + hints shown) so
 * [carouselLeftAnchored] stays stable when chrome toggles change.
 */
internal fun homeCarouselBoxSlack(u: HomeUnits, hasTools: Boolean): Float {
    val ref = u.copy(edge = 0f, hints = true, topRow = true)
    return (homeViewBottom(u, hasTools) - homeUntitledTop(u)) - (homeViewBottom(ref, hasTools) - homeUntitledTop(ref))
}

val LocalCarouselBoxSlack = compositionLocalOf { 0f }

internal fun carouselBox(u: HomeUnits, hasTools: Boolean): Modifier =
    Modifier.fillMaxSize().liftedBy(homeTopRowRoom(u).dp).padding(top = homeUntitledTop(u).dp, bottom = (u.h - homeViewBottom(u, hasTools)).dp)

@Composable
internal fun CarouselGrounds(u: HomeUnits, hasTools: Boolean, vertical: Boolean, index: () -> Int, count: Int) {
    val i = index()
    if (vertical && i > 0) HomeTopFade(homeDetailsTop(u), top = homeTopFadeTop(u))
    HomeBottomBand(u, hasTools, fade = vertical && i < count - 1)
}

internal const val PINNED_APP_LABEL = "Pinned App"

internal fun homeCarouselPinned(rows: List<MainRow>, selection: Int, end: Int, tv: Boolean): MainRow? =
    if (!tv && selection >= end) rows.getOrNull(selection) else null

internal fun homeReasonHasTime(row: MainRow?): Boolean =
    row is MainRow.Shelf && (row.shelf == HomeShelf.MOST_PLAYED || row.shelf == HomeShelf.PICK_UP)
