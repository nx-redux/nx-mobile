package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.MENU_TOP_ROW_ROOM
import androidx.compose.runtime.CompositionLocalProvider
import com.nxredux.mobile.ui.smallScreen
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.BackdropGame
import com.nxredux.mobile.ui.backdropGames
import com.nxredux.mobile.ui.gameGridTiles
import com.nxredux.mobile.ui.listed
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.settings.CarouselArt
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.MENU_ICONS_ROW
import com.nxredux.mobile.ui.MENU_ICONS_TOP
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.homeGridEnd
import com.nxredux.mobile.ui.homeMonthCells
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

private const val CAROUSEL_GAP = 16f
private const val CAROUSEL_MS = 220
private const val CAROUSEL_OVERSCROLL = 0.3f   // cards a drag may pull the row past either end
private val NO_STATS = HomeStats(null, null, signedIn = false, top = null, computed = false)

/**
 * The x of card [d] cards away from the shown position (fractional while the row slides), from the screen's centre:
 * the selected card [sel] wide, the others [side] wide, [CAROUSEL_GAP] apart.
 */
internal fun homeCarouselX(d: Float, sel: Float, side: Float): Float {
    val near = sel / 2 + CAROUSEL_GAP + side / 2
    val a = abs(d)
    return sign(d) * if (a <= 1f) a * near else near + (a - 1f) * (side + CAROUSEL_GAP)
}

/**
 * The cards to draw with the row shown at [pos] (fractional while it slides) on a screen [width] dp wide: those within
 * half the screen and one more of it at a [side] card's pitch, within the row's [count].
 */
internal fun homeCarouselWindow(pos: Float, count: Int, width: Float, side: Float): IntRange {
    val reach = ceil(width / 2 / (side + CAROUSEL_GAP)).toInt() + 1
    return max(0, floor(pos - reach).toInt())..min(count - 1, floor(pos + reach).toInt())
}

/**
 * The card a touch throw settles on: the nearest to where the row would come to rest, [throwCards] (the fling's
 * reach, in cards) on from the shown position [pos], within the row's [count].
 */
internal fun homeCarouselSettle(pos: Float, throwCards: Float, count: Int): Int = (pos + throwCards).roundToInt().coerceIn(0, max(0, count - 1))

/**
 * Home in the Carousel style, drawn as a game list's Carousel ([NxCarousel] for card art, [NxBackdrop] for cut-outs, by
 * Home's own [art]; small screens left-anchored as theirs; [vertical], stood on end as their stacks): All games, Most played and This month as Home's own cards
 * ([HomeAllGamesCard] and the like, through the carousel's itemOverride), then Continue, the pinned games and the
 * shelves' games, opening on Continue. Under the selection its name and why it is on Home ([homeReason]), in the game
 * lists' caption. The row's box is the content area, from the body's top to the bottom row's top; the tools sit in the
 * bottom row (UP or DOWN reach them, [homeCarouselStep]), the row staying on the card it was left from. The Backdrop
 * picture behind is the page's ([com.nxredux.mobile.ui.menuBackground]). Reports its [HomeFrame] through [onLayout],
 * again for each [layoutKey]. A long press on a row with a menu ([homeCarouselMenu]) calls [onLongPress].
 */
@Composable
internal fun HomeCarouselScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView, held: () -> Boolean,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onLayout: (HomeFrame) -> Unit,
    gameInfo: (MainRow) -> GameInfo?, signedIn: Boolean, modifier: Modifier = Modifier, layoutKey: Any? = null,
    tabMenu: Boolean = false, stored: (MainRow) -> StoredGameInfo? = { null }, now: () -> Long = { 0L }, iconsWidth: Dp = 0.dp,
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
        // The row's box: from just under the tab words, as List's rows start ([homeUntitledTop]), to the bottom row's top,
        // so the row centres between the words and the hints.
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
                modifier = box, layoutKey = layoutKey, gameList = true, drained = true, cardAspect = carouselCardAspect(art), itemOverride = override,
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
        HomeBottomBand(u, hasTools = strip.isNotEmpty(), fade = false)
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

/**
 * A Carousel's box on Home's frame (Home's and the game lists'), in a body under the top row's room: from just under
 * the tab words ([homeUntitledTop], where List's rows start) to the bottom row's top ([homeViewBottom]).
 */
internal fun carouselBox(u: HomeUnits, hasTools: Boolean): Modifier =
    Modifier.fillMaxSize().liftedBy(MENU_TOP_ROW_ROOM).padding(top = homeUntitledTop(u).dp, bottom = (u.h - homeViewBottom(u, hasTools)).dp)
