package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.HomeStrip
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.abstractAccentArtUrl
import com.nxredux.mobile.ui.abstractArtFor
import com.nxredux.mobile.ui.continueFrame
import com.nxredux.mobile.ui.continuePictures
import com.nxredux.mobile.ui.game
import com.nxredux.mobile.ui.gridTiles
import com.nxredux.mobile.ui.toolAbstractArtUrl
import kotlin.math.max
import kotlin.math.min

/** The least room above, between and below the Carousel Home's rows (the strip, the carousel). */
private const val HOME_CAROUSEL_MIN_GAP = 12f
/** The room, in the rows' one centred group, between the card and the strip's text over it. */
private const val HOME_CAROUSEL_CARD_GAP = 16f
/**
 * The strip's text to the carousel's box: [HOME_CAROUSEL_CARD_GAP] to the card itself, less the
 * box's room each side of it at its full size (the card is centred in the box, [rowSelectedTop]: half its ring room and
 * ring each side, [homeCarouselMaxH]).
 */
private const val HOME_CAROUSEL_BOX_ROOM = (GRID_RING_ROOM + NX_TILE_RING) / 2
private const val HOME_CAROUSEL_BOX_GAP = HOME_CAROUSEL_CARD_GAP - HOME_CAROUSEL_BOX_ROOM

/**
 * The carousel's box at its card's full size on a body [widthDp] wide ([carouselRowPlace]: the size cap and the width
 * share; null: the cap alone), with its ring room above and its ring below; the box never needs more.
 */
internal fun homeCarouselMaxH(widthDp: Float?): Float =
    carouselRowPlace(HOME_UNBOUNDED_DP, 0f, 0f, bodyW = widthDp).g.itemH + GRID_RING_ROOM + NX_TILE_RING

private const val HOME_UNBOUNDED_DP = 10_000f   // a body tall enough that the card's height never limits it

/** Where the Carousel Home's rows go ([homeCarouselPlace]), in dp from the body's top: the strip's ink top, the carousel's box. */
internal data class HomeCarouselPlace(val stripInkTop: Float, val boxTop: Float, val boxH: Float)

/**
 * The Carousel Home's rows in a body [bodyH] tall, from the tab underline [above] dp over its top (0 with the tab row
 * hidden; [homeUnderlineAbove]) to the hint bar: the strip's visible text ([stripInkH], 0 for none; [homeStripInk]),
 * and the carousel's box, one group centred in the span, the card [HOME_CAROUSEL_CARD_GAP] from the strip's text. The
 * box is the card at its full size ([maxBoxH]; [homeCarouselMaxH]), less what keeps [HOME_CAROUSEL_MIN_GAP] above and
 * below the group. With [fill] (the Pick a game card) the rows are spaced evenly
 * instead, the same room above, between and below them, the card taking all the rest.
 */
internal fun homeCarouselPlace(bodyH: Float, above: Float, stripInkH: Float, fill: Boolean = false, maxBoxH: Float = homeCarouselMaxH(null)): HomeCarouselPlace {
    val span = bodyH + above
    if (!fill) {
        val stripPart = if (stripInkH > 0f) stripInkH + HOME_CAROUSEL_BOX_GAP else 0f
        val boxH = min(maxBoxH, (span - stripPart - 2 * HOME_CAROUSEL_MIN_GAP).coerceAtLeast(0f))
        val top = (span - stripPart - boxH) / 2 - above
        return HomeCarouselPlace(top, top + stripPart, boxH)
    }
    val gaps = 2 + (if (stripInkH > 0f) 1 else 0)
    val room = (span - stripInkH - gaps * HOME_CAROUSEL_MIN_GAP).coerceAtLeast(0f)
    val g = ((span - stripInkH - room) / gaps).coerceAtLeast(0f)
    var y = g - above
    val stripTop = y
    if (stripInkH > 0f) y += stripInkH + g
    val boxTop = y
    return HomeCarouselPlace(stripTop, boxTop, room)
}

/**
 * Sideways, [place] moved so its rows (the strip's text when it is over the card, the card) are centred on the
 * screen's middle rather than the body's: the body [bodyTop] dp down the window, the screen's centre [centreY] dp down it ([LocalScreenCentreY]). The rows go no higher
 * than [minTop] and no lower than [maxBottom] (body dp), or than the body-centred [place] already does.
 */
internal fun homeCarouselScreenCentred(
    place: HomeCarouselPlace, stripInkH: Float, bodyTop: Float, centreY: Float, minTop: Float, maxBottom: Float,
): HomeCarouselPlace {
    val top = if (stripInkH > 0f) place.stripInkTop else place.boxTop
    val bottom = place.boxTop + place.boxH
    val want = centreY - bodyTop - (top + bottom) / 2
    // Never tighter than the body-centred place already is (it may reach into the tab underline's room).
    val shift = max(min(minTop, top) - top, min(max(maxBottom, bottom) - bottom, want))
    return place.copy(stripInkTop = place.stripInkTop + shift, boxTop = place.boxTop + shift)
}

/**
 * The Carousel Home's items in [rows] as the carousel's tiles: pinned tools (to the left of Continue) and pinned or
 * shelf games use their Grid tile ([gridTiles]); Continue uses its first picture ([continuePictures]: the resume frame
 * first) under its name, its abstract picture the fallback; Pick a game uses the accent's abstract picture
 * ([abstractAccentArtUrl] of [accentRgb]).
 */
internal fun homeCarouselTiles(rows: List<MainRow>, accentRgb: Int): List<GridTile> = rows.mapNotNull { r ->
    when (r) {
        is MainRow.Continue -> continueFrame(r).let { frame ->
            val game = r.entry.game
            val picture = continuePictures(frame, r.entry).firstOrNull()
            GridTile.Game(
                picture, game.shownName, abstractUrl = abstractArtFor(r.entry),
                // A hero screenshot is drawn as one ([tileArt]: TileFit.HERO in the wide tile).
                heroShot = picture != null && picture != frame && picture == game.screenshotRef?.value && game.heroShot,
                resumeFrame = picture != null && picture == frame,
            )
        }
        MainRow.PickAGame -> GridTile.Game(abstractAccentArtUrl(accentRgb), PICK_A_GAME)
        is MainRow.Pin, is MainRow.Shelf -> gridTiles(listOf(r)).single()
        // Pinned tools show a large centred icon over deterministic abstract art; their title sits in the caption under the carousel.
        is MainRow.PinnedTool -> (gridTiles(listOf(r)).single() as GridTile.Tool).copy(
            lines = emptyList(),
            backgroundUrl = toolAbstractArtUrl(r.row),
        )
        else -> null
    }
}

/** A Carousel Home item's caption title drawn beneath the carousel. */
internal fun homeCarouselTitle(row: MainRow?): String? = when (row) {
    is MainRow.Continue -> row.entry.game.shownName
    is MainRow.Pin -> row.entry.game.shownName
    is MainRow.Shelf -> row.entry.game.shownName
    is MainRow.PinnedTool -> row.row.label
    MainRow.PickAGame -> PICK_A_GAME
    else -> null
}

/** A Carousel Home item's badge ([HomeBadge]): Continue's "Continue", a shelf game's shelf name; none on the others. */
internal fun homeCarouselBadge(row: MainRow?): String? = when (row) {
    is MainRow.Continue -> "Continue"
    is MainRow.Shelf -> row.tag ?: row.shelf.label
    else -> null
}

/**
 * Whether a Carousel Home [row] takes a long press (its menu): not Pick a game, as on Grid Home, unless
 * [tabMenu] (a hidden tab can be opened from MENU): then every row does, its menu holding the hidden tabs.
 */
internal fun homeCarouselMenu(row: MainRow?, tabMenu: Boolean = false): Boolean =
    row != null && (tabMenu || row != MainRow.PickAGame)

/**
 * Home in the Carousel style (Layouts → Home layout: Carousel), as the handheld's Carousel Home: the stats strip
 * ([HomeStripLines], centred, while Home stats shows it) over a carousel ([NxCarousel]) of Home's rows (the pinned tools,
 * Continue or Pick a game, the pinned games, the shelves' games; [homeCarouselTiles], badged by [homeCarouselBadge]). A
 * fresh install's only row, Pick a game, is drawn as its card ([PickCard]) under the strip instead. The rows are one
 * centred group ([homeCarouselPlace]), the card shrinking first. With the tab row hidden the strip moves into a header
 * in its place ([homeStatsHeader]).
 *
 * [rows] are the Carousel Home's; [selection] indexes them. Navigation lives in AppState: this draws the selection,
 * taps go through [onSelect] / [onOpen] ([nxTap]), and a long press on a row with a menu ([homeCarouselMenu]) calls
 * [onLongPress]. [captionInfo]: a row's info line, by its index in [rows], drawn with its name inside the lit card and
 * an art-less one ([NxCarousel]'s cardInfo).
 * Reports its [HomeFrame] ([homeFrameHere]) through [onLayout] once laid out, and again for each [layoutKey]. Until
 * [known] (the rows were built on a reported frame, not AppState's stand-in) nothing is drawn, as on Grid Home.
 * [tabMenu]: a hidden tab can be opened from MENU, so Pick a game takes a long press too.
 */
@Composable
internal fun HomeCarouselScreen(
    rows: List<MainRow>, selection: () -> Int, strip: HomeStrip?, captionInfo: (Int) -> List<InfoLine>,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    onLayout: (HomeFrame) -> Unit,
    modifier: Modifier = Modifier,
    layoutKey: Any? = null,
    known: Boolean = true,
    tabMenu: Boolean = false,
    iconsWidth: Float = HOME_HEADER_ICONS_ROOM,
) {
    val colors = LocalNxColors.current
    val portrait = LocalPortrait.current
    val inset = nxPageInset()   // the strip and the Pick a game card on it
    BoxWithConstraints(modifier.fillMaxSize()) {
        val frame = homeFrameHere() ?: return@BoxWithConstraints
        val report by rememberUpdatedState(onLayout)
        LaunchedEffect(frame, layoutKey) { report(frame) }
        if (!known) return@BoxWithConstraints
        val width = maxWidth.value

        val sel by rememberUpdatedState(selection)
        val info by rememberUpdatedState(captionInfo)
        val longPress = onLongPress?.let { lp -> remember(rows, lp, tabMenu) { { i: Int -> if (homeCarouselMenu(rows.getOrNull(i), tabMenu)) lp(i) } } }
        // The strip's room is laid out whether Home stats draws it ([shownStrip]) or not, so the carousel never moves.
        val shownStrip = strip?.takeIf { LocalLauncherChrome.current.homeStats }
        val stripLines = if (strip?.most != null) 2 else 1
        // With the tab row hidden the strip moves into a header in its place ([homeStatsHeader]), at the gutter short
        // of the Recent and Search icons; the carousel is placed under it.
        val header = homeStatsHeader(frame, if (strip != null) stripLines else 0)?.takeIf { it.lines > 0 }
        // The tab row's room kept with it hidden too (the Recent and Search icons are there): the rows never run up into it.
        val headerH = header?.height ?: if (frame.titleHidden) MENU_TAB_ROW_HEIGHT.value else 0f
        val (capTop, inkH) = if (strip != null && header == null) homeStripInk(frame, stripLines) else 0f to 0f
        val pick = rows.size == 1 && rows.first() == MainRow.PickAGame
        val bodyH = maxHeight.value - headerH
        val centred = homeCarouselPlace(
            bodyH, if (header != null) 0f else homeUnderlineAbove(frame), inkH, fill = pick,
            maxBoxH = homeCarouselMaxH(width),
        )
        // Sideways, the rows centred on the screen's middle, not the body's (the tab row and the header make it uneven).
        val density = LocalDensity.current
        val centreY = LocalScreenCentreY.current?.let { with(density) { it.toDp().value } }
        var bodyTop by remember { mutableFloatStateOf(Float.NaN) }
        val place = if (portrait || pick || bodyTop.isNaN() || centreY == null) centred
            else homeCarouselScreenCentred(centred, inkH, bodyTop + headerH, centreY, HOME_CAROUSEL_MIN_GAP, bodyH - HOME_CAROUSEL_MIN_GAP)
        Box(Modifier.fillMaxSize().onGloballyPositioned { bodyTop = with(density) { it.positionInWindow().y.toDp().value } }) {
            // With the tab row hidden, the tab row's eased band in its place (the header's height), under the strip
            // and the Recent and Search icons MainMenuScreen draws over it, still while the page slides between tabs.
            if (frame.titleHidden) Box(Modifier.fillMaxWidth().height((header?.height ?: MENU_TAB_ROW_HEIGHT.value).dp + NX_TOP_BAND_REACH).pageFixed().nxTopBandFade(colors.background))
            // In the header with the tab row hidden, else centred over the centred carousel, in either orientation.
            if (header != null) shownStrip?.let {
                Box(Modifier.fillMaxSize().pageFixed()) {
                    HomeStripLines(
                        it, header.lines, inset.start.value, header.stripTop, width = width - (inset.start + inset.end).value - iconsWidth,
                        lh = homeStripLineH(frame), pitch = homeStripPitch(frame),
                    )
                }
            } else shownStrip?.let {
                HomeStripLines(
                    it, stripLines, inset.start.value, place.stripInkTop - capTop,
                    width = width - (inset.start + inset.end).value, lh = homeStripLineH(frame), pitch = homeStripPitch(frame), centred = true,
                )
            }
            val box = Modifier.offset(y = (headerH + place.boxTop).dp).height(place.boxH.dp).fillMaxWidth()
            if (pick) {
                // Fresh install with no pinned tools: the Pick a game card fills the room under the strip.
                HomePickCard({ sel() }, onSelect, onOpen, longPress?.takeIf { tabMenu }, portrait, box.padding(start = inset.start, end = inset.end))
            } else if (rows.isNotEmpty()) {
                val accent = colors.accent.toArgb() and 0xFFFFFF
                val tiles = remember(rows, accent) { homeCarouselTiles(rows, accent) }
                // Give NxCarousel the full height under the stats header so its caption (title + info) sits beneath the cards.
                val carouselTop = if (header != null || inkH <= 0f) headerH else (place.stripInkTop + inkH + HOME_CAROUSEL_MIN_GAP).coerceAtLeast(headerH)
                NxCarousel(
                    tiles = tiles, selectedIndex = { sel() },
                    onSelect = onSelect, onOpen = onOpen, onLongPress = longPress,
                    captionTitle = { homeCarouselTitle(rows.getOrNull(sel())) },
                    captionInfo = { info(sel()) },
                    captionBadge = { rows.getOrNull(sel()).game()?.badge },
                    modifier = Modifier.padding(top = carouselTop.dp).fillMaxSize(), layoutKey = layoutKey,
                    badge = { homeCarouselBadge(rows.getOrNull(it)) },
                    lit = { true },
                    drained = true,   // as Grid Home: no ring, the selected card in colour, the rest grey
                )
            }
        }
    }
}
