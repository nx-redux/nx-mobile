package com.nxredux.mobile.ui.nx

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
 * Home in the Carousel style: one row of square cards (All games, Most played, This month, Continue, the pinned games,
 * the shelves' games), opening on Continue; the selected card larger ([homeCarouselCard]) and centred, its neighbours
 * [HOME_CAROUSEL_SIDE] of it, sliding to a new selection, with the standard fade at the screen's left and right edges.
 * Everything to read sits at the top ([HomeTopDetails]; a tablet's details area centred over the card) and the tools
 * strip is centred under the card on the tab row (UP or DOWN reach it, [homeCarouselStep]). A sideways drag moves the
 * row with the finger and, let go, it carries on with the throw's inertia and settles on a card, selected
 * ([homeCarouselSettle]). Row focus greys the row
 * only while the strip holds the selection; [held] snaps it.
 * Reports its [HomeFrame] through [onLayout], again for each [layoutKey]. A long press on a row with a menu
 * ([homeCarouselMenu]) calls [onLongPress].
 */
@Composable
internal fun HomeCarouselScreen(
    rows: List<MainRow>, selection: () -> Int, view: HomeView, held: () -> Boolean,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onLayout: (HomeFrame) -> Unit,
    gameInfo: (MainRow) -> GameInfo?, signedIn: Boolean, modifier: Modifier = Modifier, layoutKey: Any? = null,
    tabMenu: Boolean = false, stored: (MainRow) -> StoredGameInfo? = { null }, now: () -> Long = { 0L }, iconsWidth: Dp = 0.dp,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere() ?: return@BoxWithConstraints
        LaunchedEffect(frame, layoutKey, onLayout) { onLayout(frame) }
        val u = remember(frame) { homeUnits(frame) }
        val tv = u.face == HomeFace.TV
        val end = remember(rows) { homeGridEnd(rows, tv = false) }
        val strip = remember(rows, end) { (end until rows.size).toList() }
        // The strip's squares: a unit on a handheld, the dock's size on a tablet.
        val su = if (tv) u.copy(unit = HOME_DOCK_SQUARE) else u
        val bottom = if (strip.isEmpty()) u.h else homeStripTop(su, hasTools = true) - HOME_STRIP_MARGIN - HOME_FADE
        val top = if (tv) HOME_TV_GRID_TOP - 40f else 2 * HOME_ICONS_CENTRE
        // A short box (a small screen): the selected card at the left with its details beside it, as a game list's
        // Carousel there ([HomeLeftCarousel]).
        if (!tv && carouselLeftAnchored(bottom - top)) {
            // Its box from under the icons' row, as a game list's: the details move beside the card, freeing the top block's room.
            HomeLeftCarousel(
                rows, end, selection, view, held, onSelect, onOpen, onLongPress, gameInfo, signedIn, tabMenu, now, u,
                (MENU_ICONS_TOP + MENU_ICONS_ROW).value, bottom,
            )
            HomeToolsStrip(rows, strip, selection, su, centred = true, onSelect, onOpen, onLongPress)
            return@BoxWithConstraints
        }
        val card = homeCarouselCard(bottom - top, tv)
        val side = card * HOME_CAROUSEL_SIDE
        val centreY = (top + bottom) / 2
        // The card shown centred: the selection's, or the one the strip was entered from while the strip holds it.
        val parked = remember { intArrayOf(0) }
        val focus by remember(end) { derivedStateOf { selection().let { if (it < end) it.also { parked[0] = it } else parked[0] } } }
        val pos = remember { Animatable(focus.toFloat()) }
        LaunchedEffect(focus) { if (held()) pos.snapTo(focus.toFloat()) else pos.animateTo(focus.toFloat(), tween(CAROUSEL_MS, easing = NxMenuEasing)) }
        val inRow by remember(end) { derivedStateOf { selection() < end } }
        val mode = LocalUnselectedArt.current
        val stats = view.stats ?: NO_STATS
        val monthCells = remember(stats) { homeMonthCells(stats.days, stats.monthDays) }
        val portrait = frame.portrait
        val mostPictures = remember(view.top, portrait) { view.top?.let { gamePictures(it, null, portrait) } ?: HomePictures(emptyList(), null) }
        val mosaic = remember(view.newest, portrait) { view.newest.map { gamePictures(it, null, portrait) } }
        val longPress = onLongPress?.let { lp -> remember(rows, lp, tabMenu) { { i: Int -> if (homeCarouselMenu(rows.getOrNull(i), tabMenu)) lp(i) } } }
        // The cards drawn change only as the row passes whole cards; each slides and scales at draw time, so a slide
        // relayouts and redraws them without recomposing the screen.
        val window by remember(end, u.w, side) { derivedStateOf { homeCarouselWindow(pos.value, end, u.w, side) } }
        // A sideways drag slides the row under the finger (a side card's pitch per card); let go, the throw carries it on
        // ([rememberSplineBasedDecay], as a list's fling) and it settles on the card it reaches, which is then selected.
        val scope = rememberCoroutineScope()
        val decay = rememberSplineBasedDecay<Float>()
        val pitchPx = with(LocalDensity.current) { (side + CAROUSEL_GAP).dp.toPx() }
        val select by rememberUpdatedState(onSelect)
        val drag = Modifier.pointerInput(end, pitchPx) {
            val tracker = VelocityTracker()
            fun settle(velocity: Float) {
                val target = homeCarouselSettle(pos.value, decay.calculateTargetValue(0f, -velocity) / pitchPx, end)
                scope.launch {
                    pos.animateTo(target.toFloat(), spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow), initialVelocity = -velocity / pitchPx)
                    select(target)
                }
            }
            detectHorizontalDragGestures(
                onDragStart = { tracker.resetTracking(); scope.launch { pos.stop() } },
                onDragEnd = { settle(tracker.calculateVelocity().x) },
                onDragCancel = { settle(0f) },
            ) { change, dx ->
                change.consume()
                tracker.addPosition(change.uptimeMillis, change.position)
                // A little past either end, no further.
                scope.launch { pos.snapTo((pos.value - dx / pitchPx).coerceIn(-CAROUSEL_OVERSCROLL, end - 1 + CAROUSEL_OVERSCROLL)) }
            }
        }
        Box(Modifier.fillMaxSize().then(drag)) {
        for (i in window) key(rows[i]) {
            val row = rows[i]
            val at = Modifier
                .offset { IntOffset((u.w / 2 + homeCarouselX(i - pos.value, card, side) - card / 2).dp.roundToPx(), (centreY - card / 2).dp.roundToPx()) }
                .size(card.dp)
                .graphicsLayer { val k = abs(i - pos.value).coerceAtMost(1f); val scale = 1f + (HOME_CAROUSEL_SIDE - 1f) * k; scaleX = scale; scaleY = scale }
                .homeTaps(i, selection, onSelect, onOpen, longPress)
            HomeLitSquare(i, selection) { lit ->
                val tint = homeArtTint(mode, lit, inRow, gameArt = true)
                when (row) {
                    MainRow.AllGames -> HomeAllGamesCard(view.libraryGames, view.libraryConsoles, mosaic, lit, tint, held(), at)
                    MainRow.MostPlayedCard -> HomeMostPlayedCard(homeTopName(row, stats), view.strip?.most?.time, mostPictures, lit, tint, held(), at)
                    MainRow.MonthCard -> view.strip?.let { HomeMonthCard(it, monthCells, lit, at) }
                    MainRow.PickAGame -> HomeWelcomeCard(view.libraryGames, lit, at)
                    is MainRow.Continue, is MainRow.Pin, is MainRow.Shelf -> HomeGameTile(remember(row, portrait) { tilePictures(row, portrait) }, lit, tint, held(), 12.dp, at)
                    else -> Unit
                }
            }
        }
        }
        // The standard fade at the screen's left and right edges: the row runs on past them.
        val ground = LocalNxColors.current.background
        // role: the row's side fades into the ground
        Box(Modifier.width(HOME_FADE.dp).fillMaxHeight().background(Brush.horizontalGradient(listOf(ground, ground.copy(alpha = 0f)))))
        // role: the row's side fades into the ground
        Box(Modifier.align(Alignment.TopEnd).width(HOME_FADE.dp).fillMaxHeight().background(Brush.horizontalGradient(listOf(ground.copy(alpha = 0f), ground))))
        HomeToolsStrip(rows, strip, selection, su, centred = true, onSelect, onOpen, onLongPress)
        if (tv) HomeTvDetails(rows, selection, stats, view, gameInfo, stored, signedIn, now, u, monthCells, centred = true)
        else HomeTopDetails(rows, selection, stats, view, gameInfo, signedIn, u, now, iconsWidth)
    }
}

/**
 * Whether a Carousel Home [row] takes a long press (its menu): not Pick a game, as on Grid Home, unless
 * [tabMenu] (a hidden tab can be opened from MENU): then every row does, its menu holding the hidden tabs.
 */
internal fun homeCarouselMenu(row: MainRow?, tabMenu: Boolean = false): Boolean =
    row != null && (tabMenu || row != MainRow.PickAGame)

/**
 * Carousel Home on a short box (a small screen, [carouselLeftAnchored]), laid out as a game list's Carousel there
 * ([leftCarouselPlace], square cards): the selected card at the page's left inset in the box from [top] to [bottom], the
 * cards after it in a row of one size to its right, their bottoms on its bottom, and the one before it in the inset, cut
 * by the edge, both edges fading while more is that way ([leftRowEdgeFades]); the selection's name (two lines at most)
 * and facts left-aligned above the row, beside the card, in place of the top block. The row slides so the selection is
 * always the card at the left; a sideways drag moves it and, let go, it settles on a card, selected.
 */
@Composable
private fun HomeLeftCarousel(
    rows: List<MainRow>, end: Int, selection: () -> Int, view: HomeView, held: () -> Boolean,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, gameInfo: (MainRow) -> GameInfo?,
    signedIn: Boolean, tabMenu: Boolean, now: () -> Long, u: HomeUnits, top: Float, bottom: Float,
) {
    val fs = LocalDensity.current.fontScale * nxTextScale()
    val place = remember(u, top, bottom, fs) {
        leftCarouselPlace(bottom - top, u.w, 1f, u.insetStart, LEFT_NAME_H * fs, LEFT_FACTS_H * fs, u.insetEnd, LEFT_SQUARE_SHARE)
    }
    val parked = remember { intArrayOf(0) }
    val focus by remember(end) { derivedStateOf { selection().let { if (it < end) it.also { parked[0] = it } else parked[0] } } }
    val pos = remember { Animatable(focus.toFloat()) }
    LaunchedEffect(focus) { if (held()) pos.snapTo(focus.toFloat()) else pos.animateTo(focus.toFloat(), tween(CAROUSEL_MS, easing = NxMenuEasing)) }
    val inRow by remember(end) { derivedStateOf { selection() < end } }
    val mode = LocalUnselectedArt.current
    val stats = view.stats ?: NO_STATS
    val monthCells = remember(stats) { homeMonthCells(stats.days, stats.monthDays) }
    val portrait = LocalPortrait.current
    val mostPictures = remember(view.top, portrait) { view.top?.let { gamePictures(it, null, portrait) } ?: HomePictures(emptyList(), null) }
    val mosaic = remember(view.newest, portrait) { view.newest.map { gamePictures(it, null, portrait) } }
    val longPress = onLongPress?.let { lp -> remember(rows, lp, tabMenu) { { i: Int -> if (homeCarouselMenu(rows.getOrNull(i), tabMenu)) lp(i) } } }
    // The cards drawn change only as the row passes whole cards.
    val window by remember(end, place) { derivedStateOf { (0 until end).filter { place.visible(it - pos.value) } } }
    val scope = rememberCoroutineScope()
    val decay = rememberSplineBasedDecay<Float>()
    val pitchPx = with(LocalDensity.current) { (place.selW * place.side + LEFT_SIDE_GAP).dp.toPx() }
    val select by rememberUpdatedState(onSelect)
    val drag = Modifier.pointerInput(end, pitchPx) {
        val tracker = VelocityTracker()
        fun settle(velocity: Float) {
            val target = homeCarouselSettle(pos.value, decay.calculateTargetValue(0f, -velocity) / pitchPx, end)
            scope.launch {
                pos.animateTo(target.toFloat(), spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow), initialVelocity = -velocity / pitchPx)
                select(target)
            }
        }
        detectHorizontalDragGestures(
            onDragStart = { tracker.resetTracking(); scope.launch { pos.stop() } },
            onDragEnd = { settle(tracker.calculateVelocity().x) },
            onDragCancel = { settle(0f) },
        ) { change, dx ->
            change.consume()
            tracker.addPosition(change.uptimeMillis, change.position)
            scope.launch { pos.snapTo((pos.value - dx / pitchPx).coerceIn(-CAROUSEL_OVERSCROLL, end - 1 + CAROUSEL_OVERSCROLL)) }
        }
    }
    val card = place.selW
    Box(
        Modifier.fillMaxWidth().height((bottom - top).dp).offset(y = top.dp).then(drag)
            .leftRowEdgeFades(place, { pos.value > 0.01f && place.visible(-1f) }) { end - 1 - pos.value > 0.01f && place.visible(end - 1 - pos.value) },
    ) {
        for (i in window) key(rows[i]) {
            val row = rows[i]
            val at = Modifier
                .offset { IntOffset(place.itemLeft(i - pos.value).dp.roundToPx(), place.selTop.dp.roundToPx()) }
                .size(card.dp)
                .graphicsLayer { val k = place.scale(i - pos.value); scaleX = k; scaleY = k; transformOrigin = TransformOrigin(0f, 1f) }
                .homeTaps(i, selection, onSelect, onOpen, longPress)
            HomeLitSquare(i, selection) { lit ->
                val tint = homeArtTint(mode, lit, inRow, gameArt = true)
                when (row) {
                    MainRow.AllGames -> HomeAllGamesCard(view.libraryGames, view.libraryConsoles, mosaic, lit, tint, held(), at)
                    MainRow.MostPlayedCard -> HomeMostPlayedCard(homeTopName(row, stats), view.strip?.most?.time, mostPictures, lit, tint, held(), at)
                    MainRow.MonthCard -> view.strip?.let { HomeMonthCard(it, monthCells, lit, at) }
                    MainRow.PickAGame -> HomeWelcomeCard(view.libraryGames, lit, at)
                    is MainRow.Continue, is MainRow.Pin, is MainRow.Shelf -> HomeGameTile(remember(row, portrait) { tilePictures(row, portrait) }, lit, tint, held(), 12.dp, at)
                    else -> Unit
                }
            }
        }
    }
    // The details beside the card, their last line on the side cards' gap; or, with no room beside it (a short box: the
    // tools strip under it), under the row from its place. The selection's, or the card the strip left.
    val row = rows.getOrNull(focus) ?: return
    if (homeKindOf(row) == null) return
    val facts = homeFacts(row, gameInfo(row), stats, signedIn, view.libraryGames, view.libraryConsoles, view.top?.system?.displayName, now())
    val colors = LocalNxColors.current
    val captionBox = if (place.under) Modifier.fillMaxWidth().padding(top = (top + place.captionTop).dp)
        else Modifier.fillMaxWidth().height((top + place.captionBottom).dp)
    Box(
        captionBox.padding(start = place.captionLeft.dp, end = u.insetEnd.dp),
        contentAlignment = if (place.under) Alignment.TopStart else Alignment.BottomStart,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(STACK_CAPTION_GAP)) {
            Text(
                homeTopName(row, stats), color = colors.accent, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
                fontSize = homeSp(18f), lineHeight = homeSp(LEFT_NAME_H), maxLines = place.nameLines, overflow = TextOverflow.Ellipsis,
            )
            if (place.captionRows > 0) HomeFactsRow(facts, colors.listText)
        }
    }
}

/** Carousel Home's left-anchored details: the name's line and the facts line, dp at a text scale of 1. */
private const val LEFT_NAME_H = 20f
private const val LEFT_FACTS_H = 16f

