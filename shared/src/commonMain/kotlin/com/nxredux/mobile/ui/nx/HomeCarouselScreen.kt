package com.nxredux.mobile.ui.nx

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.MENU_TOP_ROW_ROOM
import androidx.compose.runtime.CompositionLocalProvider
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
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere() ?: return@BoxWithConstraints
        LaunchedEffect(frame, layoutKey, onLayout) { onLayout(frame) }
        val u = remember(frame) { homeUnits(frame) }
        val end = remember(rows) { homeGridEnd(rows, tv = false) }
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
        val info = remember(items, stats) {
            { items.getOrNull(focus())?.let { r -> homeReason(r, gameInfo(r), stats, now()) }?.takeIf { it.isNotEmpty() }?.let { listOf(InfoLine(InfoKind.COUNT, it)) }.orEmpty() }
        }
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
        val caption = remember(console) { GameCaption(console, oneRow = true) }
        val box = carouselBox(u, strip.isNotEmpty())
        val rowFocused = { selection() < end }
        CompositionLocalProvider(LocalGameCaption provides caption) {
        if (art.card) {
            val tiles = remember(items, art) { items.map { r -> r.listed()?.let { gameGridTiles(listOf(it), art).first() } ?: GridTile.Collection("") } }
            if (vertical) NxCarouselStack(
                tiles, focus, onSelect = onSelect, onOpen = onOpen, onLongPress = longPress, captionTitle = title, captionInfo = info,
                modifier = box, layoutKey = layoutKey, alignment = alignment, drained = true, cardAspect = carouselCardAspect(art), itemOverride = override, rowFocused = rowFocused,
            ) else NxCarousel(
                tiles, focus, onSelect = onSelect, onOpen = onOpen, onLongPress = longPress, captionTitle = title, captionInfo = info,
                modifier = box, layoutKey = layoutKey, drained = true, cardAspect = carouselCardAspect(art), itemOverride = override,
                rowFocused = rowFocused,
            )
        } else {
            val games = remember(items, art) {
                items.map { r -> r.listed()?.let { backdropGames(listOf(it), art).first() } ?: BackdropGame(null, null, "", art = art) }
            }
            if (vertical) NxBackdropStack(
                games, emptyList(), focus, onSelect = onSelect, onOpen = onOpen, onLongPress = longPress, captionTitle = title, captionInfo = info,
                modifier = box, layoutKey = layoutKey, alignment = alignment, itemOverride = override, rowFocused = rowFocused,
            ) else NxBackdrop(
                games, emptyList(), focus, onSelect = onSelect, onOpen = onOpen, onLongPress = longPress, captionTitle = title, captionInfo = info,
                modifier = box, layoutKey = layoutKey, itemOverride = override, rowFocused = rowFocused,
            )
        }
        }
        CarouselGrounds(u, hasTools = strip.isNotEmpty(), vertical, focus, items.size)
        HomeToolsStrip(rows, strip, selection, u, onSelect, onOpen, onLongPress)
    }
}

/** [content] as a composable drawing, for the carousel's itemOverride. */
private fun homeCardDrawing(content: @Composable () -> Unit): @Composable () -> Unit = content

/**
 * Whether a Carousel Home [row] takes a long press (its menu): not Pick a game, as on Grid Home, unless
 * [tabMenu] (a hidden tab can be opened from MENU): then every row does, its menu holding the hidden tabs.
 */
internal fun homeCarouselMenu(row: MainRow?, tabMenu: Boolean = false): Boolean =
    row != null && (tabMenu || row != MainRow.PickAGame)

/** A Carousel's box on Home's frame: from just under the tab words ([homeUntitledTop]) to the bottom row's top ([homeViewBottom]). */
internal fun carouselBox(u: HomeUnits, hasTools: Boolean): Modifier =
    Modifier.fillMaxSize().liftedBy(MENU_TOP_ROW_ROOM).padding(top = homeUntitledTop(u).dp, bottom = (u.h - homeViewBottom(u, hasTools)).dp)

/**
 * A Carousel's grounds on Home's frame: the bottom row's, and stood on end ([vertical]), where items run on under the
 * rows, the two overlay fades, each only with an item beyond ([index] of [count]).
 */
@Composable
internal fun CarouselGrounds(u: HomeUnits, hasTools: Boolean, vertical: Boolean, index: () -> Int, count: Int) {
    val i = index()
    val top = vertical && i > 0
    val bottom = vertical && i < count - 1
    // A Backdrop picture under the fades eases into the rows with them.
    val fades = LocalBackdropFades.current
    SideEffect { fades.top = top; fades.bottom = bottom }
    DisposableEffect(fades) { onDispose { fades.top = false; fades.bottom = false } }
    if (top) HomeTopFade(homeDetailsTop(u), top = homeDetailsTop(u))
    HomeBottomBand(u, hasTools, fade = bottom)
}
