package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.settings.VerticalListAlignment
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.BackdropGame
import com.nxredux.mobile.ui.backdropGames
import com.nxredux.mobile.ui.gameGridTiles
import com.nxredux.mobile.ui.listed
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.settings.CarouselArt
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.NO_STATS
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.homeGridEnd
import com.nxredux.mobile.ui.homeMonthCells


/**
 * Home in the Carousel style, drawn as a game list's Carousel ([NxCarousel] for card art, [NxBackdrop] for cut-outs, by
 * [art]; [vertical], stood on end as their stacks), with Home's own cards through the carousel's itemOverride. Under the
 * selection its name and why it is on Home ([homeReason]). The tools sit in the bottom row (UP or DOWN reach them,
 * [homeCarouselStep]), the row staying on the card it was left from. Reports its [HomeFrame] through [onLayout], again
 * for each [layoutKey]. A long press on a row with a menu ([homeCarouselMenu]) calls [onLongPress].
 */
@Composable
internal fun HomeCarouselScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView, held: () -> Boolean,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onLayout: (HomeFrame) -> Unit,
    gameInfo: (MainRow) -> GameInfo?, modifier: Modifier = Modifier, layoutKey: Any? = null,
    tabMenu: Boolean = false, now: () -> Long = { 0L },
    art: CarouselArt = CarouselArt.DEFAULT,
    vertical: Boolean = false,   // Layouts → Home → Orientation: Vertical, the cards stood on end ([NxCarouselStack], [NxBackdropStack])
    alignment: VerticalListAlignment = VerticalListAlignment.DEFAULT,   // stood on end, the side the row is on, as the game lists'
    facts: (MainRow) -> List<InfoLine> = { emptyList() },   // a game row's info lines, as a game list's caption has them
    synopsis: (MainRow) -> String? = { null },   // a game row's synopsis, where the caption keeps room for it
    stored: (MainRow) -> StoredGameInfo? = { null },   // the tablet's top area: a game's genre, year, publisher, synopsis
    signedIn: Boolean = false,   // the tablet's top area: achievements shown
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere(squareIsPortrait = true) ?: return@BoxWithConstraints
        LaunchedEffect(frame, layoutKey, onLayout) { onLayout(frame) }
        val u = remember(frame) { homeUnits(frame) }
        // A tablet: the Grid's frame (its details area, the dock), the row across in the grid's room, no caption.
        val tv = u.face == HomeFace.TV
        val across = !tv && vertical
        val end = remember(rows, tv) { homeGridEnd(rows, tv) }
        val strip = remember(rows, end) { (end until rows.size).toList() }
        val items = remember(rows, end) { rows.take(end) }
        if (items.isEmpty()) {
            HomeBottomBand(u, hasTools = strip.isNotEmpty())
            HomeToolsStrip(rows, strip, selection, u, onSelect, onOpen, onLongPress)
            return@BoxWithConstraints
        }
        // The card shown: the selection's, or the one the strip was entered from while the strip holds it.
        val parked = remember { intArrayOf(0) }
        val focus = remember(end) { { selection().let { if (it < end) it.also { parked[0] = it } else parked[0].coerceIn(0, end - 1) } } }
        val stats = view.stats ?: NO_STATS
        val mode = LocalUnselectedArt.current
        val portrait = frame.portrait
        val monthCells = remember(stats) { homeMonthCells(stats.days, stats.monthDays) }
        val mostPictures = remember(view.top, portrait) { view.top?.let { gamePictures(it, null, portrait) } ?: HomePictures(emptyList(), null) }
        val mosaic = remember(view.newest, portrait) { view.newest.map { gamePictures(it, null, portrait) } }
        val longPress = onLongPress?.let { lp -> remember(rows, lp, tabMenu) { { i: Int -> if (homeCarouselMenu(rows.getOrNull(i), tabMenu)) lp(i) } } }
        // The caption as the game lists': the console over the name, then why the row is on Home on one line.
        val title = remember(items, stats) { { items.getOrNull(focus())?.let { homeTopName(it, stats) } } }
        val console = remember(items) {
            { items.getOrNull(focus())?.let { r -> r.listed()?.system?.displayName ?: view.top?.system?.displayName.takeIf { r == MainRow.MostPlayedCard } } }
        }
        val reason = remember(items, stats) {
            { items.getOrNull(focus())?.let { r -> homeReason(r, gameInfo(r), stats, now()) }?.takeIf { it.isNotEmpty() }?.let { listOf(InfoLine(InfoKind.COUNT, it)) }.orEmpty() }
        }
        // Why the row is on Home first, then the game's facts where the caption has the rows (a reason that already
        // says the time or when it was last played leaves out the play time row).
        // Home's Info group picks the facts drawn and placed by ([GameCaption.layoutInfo]).
        val shown = LocalLauncherChrome.current.toggles.home
        val allInfo = remember(items, stats, reason, facts) {
            {
                val r = items.getOrNull(focus())
                val more = r?.let(facts).orEmpty().filterNot { it.kind == InfoKind.TIME && homeReasonHasTime(r) }
                reason() + more
            }
        }
        val info = remember(allInfo, shown) { { com.nxredux.mobile.ui.shownInfo(allInfo(), shown) } }
        // Home's own cards in the row, drawn as on Grid Home in the carousel's place for them.
        val override: (Int) -> (@Composable () -> Unit)? = remember(items, view, stats, monthCells, mostPictures, mosaic, mode) {
            { i ->
                when (items.getOrNull(i)) {
                    MainRow.AllGames, MainRow.MostPlayedCard, MainRow.MonthCard, MainRow.PickAGame -> homeCardDrawing {
                        HomeLitSquare(i, selection) { lit ->
                            val tint = homeArtTint(mode, lit, selection() < end, gameArt = true)
                            val at = Modifier.fillMaxSize()
                            when (val row = items[i]) {
                                MainRow.AllGames -> HomeAllGamesCard(view.libraryGames, view.libraryConsoles, mosaic, lit, tint, held(), at)
                                MainRow.MostPlayedCard -> HomeMostPlayedCard(homeTopName(row, stats), view.strip?.most?.time, mostPictures, lit, tint, held(), at)
                                MainRow.MonthCard -> view.strip?.let { HomeMonthCard(it, monthCells, lit, at) }
                                else -> HomeWelcomeCard(view.libraryGames, lit, at)
                            }
                        }
                    }
                    else -> null
                }
            }
        }
        // Home's Page title: the row's name and its game's console, each left out with no room kept; the reason stays.
        val homeTitle = LocalLauncherChrome.current.toggles.title(com.nxredux.mobile.settings.TitlePage.HOME)
        val caption = remember(console, synopsis, tv, shown, info, homeTitle) {
            GameCaption(
                console.takeIf { homeTitle.console }, oneRow = false, synopsis = { items.getOrNull(focus())?.let(synopsis) }, hidden = tv,
                synopsisShown = shown.description, layoutInfo = info, nameShown = homeTitle.name,
            )
        }
        val box = if (tv) tvCarouselBox(u) else carouselBox(u, strip.isNotEmpty())
        val rowFocused = { selection() < end }
        // No ring on the cards: the centre one is the selection; each keeps its grey hairline ([LocalHomeRing]).
        CompositionLocalProvider(LocalGameCaption provides caption, LocalHomeRing provides false, LocalCarouselBoxSlack provides if (tv) 0f else homeCarouselBoxSlack(u, strip.isNotEmpty())) {
        if (art.card) {
            val tiles = remember(items, art) { items.map { r -> r.listed()?.let { gameGridTiles(listOf(it), art).first() } ?: GridTile.Collection("") } }
            if (across) NxCarouselStack(
                tiles, focus, onSelect = onSelect, onOpen = onOpen, onLongPress = longPress, captionTitle = title, captionInfo = info,
                modifier = box, layoutKey = layoutKey, alignment = alignment, drained = true, cardAspect = carouselCardAspect(art), itemOverride = override, rowFocused = rowFocused,
            ) else NxCarousel(
                tiles, focus, onSelect = onSelect, onOpen = onOpen, onLongPress = longPress, captionTitle = title, captionInfo = info,
                modifier = box, layoutKey = layoutKey, drained = true, cardAspect = carouselCardAspect(art), itemOverride = override,
                rowFocused = rowFocused, captionLine = reason,   // one row: the reason
            )
        } else {
            val games = remember(items, art) {
                items.map { r -> r.listed()?.let { backdropGames(listOf(it), art).first() } ?: BackdropGame(null, null, "", art = art) }
            }
            if (across) NxBackdropStack(
                games, emptyList(), focus, onSelect = onSelect, onOpen = onOpen, onLongPress = longPress, captionTitle = title, captionInfo = info,
                modifier = box, layoutKey = layoutKey, alignment = alignment, itemOverride = override, rowFocused = rowFocused,
            ) else NxBackdrop(
                games, emptyList(), focus, onSelect = onSelect, onOpen = onOpen, onLongPress = longPress, captionTitle = title, captionInfo = info,
                modifier = box, layoutKey = layoutKey, itemOverride = override, rowFocused = rowFocused, captionLine = reason,
            )
        }
        }
        if (tv) {
            HomeDock(rows, end, view, stats, monthCells, mostPictures.urls.firstOrNull(), selection, u, onSelect, onOpen, onLongPress)
            HomeTvDetails(rows, selection, stats, view, gameInfo, stored, signedIn, now, u, monthCells)
        } else {
            CarouselGrounds(u, hasTools = strip.isNotEmpty(), across, focus, items.size)
            HomeToolsStrip(rows, strip, selection, u, onSelect, onOpen, onLongPress)
        }
    }
}

/** A tablet's Carousel box: the Grid's room, from its first row's top to the dock's margin ([homeTvGridTop], [homeDockTop]). */
/** A tablet's tab or game list Carousel box, with no dock: under the details area, to the content area's end. */
internal fun tvListCarouselBox(u: HomeUnits): Modifier =
    Modifier.fillMaxWidth().padding(top = homeTvGridTop(u).dp).height((homeViewBottom(u, hasTools = false) - homeTvGridTop(u)).dp)

/** Home's tablet Carousel's box: under the details area, to the dock's margin. */
internal fun tvCarouselBox(u: HomeUnits): Modifier =
    Modifier.fillMaxWidth().padding(top = homeTvGridTop(u).dp).height((homeDockTop(u) - HOME_STRIP_MARGIN - homeTvGridTop(u)).dp)

/** [content] as a composable drawing, for the carousel's itemOverride. */
private fun homeCardDrawing(content: @Composable () -> Unit): @Composable () -> Unit = content

/**
 * Whether a Carousel Home [row] takes a long press (its menu): not Pick a game, as on Grid Home, unless
 * [tabMenu] (a hidden tab can be opened from MENU): then every row does, its menu holding the hidden tabs.
 */
internal fun homeCarouselMenu(row: MainRow?, tabMenu: Boolean = false): Boolean =
    row != null && (tabMenu || row != MainRow.PickAGame)

/**
 * dp a Carousel's box on Home's frame ([carouselBox]) is taller than the one chrome every layout choice is made
 * against: no screen edge, the hints row and the top row in. A controller's frame takes its edge top and bottom;
 * touch-only adds a wider edge but drops the hints row; Button hints off or the tab words off drop a row too.
 */
internal fun homeCarouselBoxSlack(u: HomeUnits, hasTools: Boolean): Float {
    val ref = u.copy(edge = 0f, hints = true, topRow = true)
    return (homeViewBottom(u, hasTools) - homeUntitledTop(u)) - (homeViewBottom(ref, hasTools) - homeUntitledTop(ref))
}

/**
 * The [homeCarouselBoxSlack] of the Carousel box around, so the left-anchored test ([carouselLeftAnchored]) reads every
 * box as with a controller's chrome: a controller, the on-screen pad and the Layouts toggles come and go, the layout must not.
 */
val LocalCarouselBoxSlack = compositionLocalOf { 0f }

/** A Carousel's box on Home's frame: from just under the tab words ([homeUntitledTop]) to the bottom row's top ([homeViewBottom]). */
internal fun carouselBox(u: HomeUnits, hasTools: Boolean): Modifier =
    Modifier.fillMaxSize().liftedBy(homeTopRowRoom(u).dp).padding(top = homeUntitledTop(u).dp, bottom = (u.h - homeViewBottom(u, hasTools)).dp)

/**
 * A Carousel's grounds on Home's frame: the bottom row's, and stood on end ([vertical]), where items run on under the
 * rows, the two overlay fades, each only with an item beyond ([index] of [count]).
 */
@Composable
internal fun CarouselGrounds(u: HomeUnits, hasTools: Boolean, vertical: Boolean, index: () -> Int, count: Int) {
    val i = index()
    if (vertical && i > 0) HomeTopFade(homeDetailsTop(u), top = homeTopFadeTop(u))
    HomeBottomBand(u, hasTools, fade = vertical && i < count - 1)
}

/** Whether [row]'s [homeReason] already says its play time or when it was last played (Most played, Pick up again). */
internal fun homeReasonHasTime(row: MainRow?): Boolean =
    row is MainRow.Shelf && (row.shelf == HomeShelf.MOST_PLAYED || row.shelf == HomeShelf.PICK_UP)
