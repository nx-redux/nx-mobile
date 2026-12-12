package com.nxredux.mobile.ui.nx

import androidx.compose.ui.unit.Dp
import com.nxredux.mobile.ui.screenFrame
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.genreParts
import com.nxredux.mobile.ui.NO_GENRE
import kotlin.math.abs
import kotlin.math.max

internal const val CAPTION_GAP = 16f     // dp between the centre tile's bottom edge and the caption
/** The dp a caption's extra lines ([CaptionInfoRows]) keep clear above the body's bottom (the hint bar). */
internal const val CAPTION_SPARE_MARGIN = 8f
/** The Carousel's wide card, width over height (its unscaled 340 x 240). */
internal const val CAROUSEL_WIDE_ASPECT = 340f / 240f

/**
 * A game list's and Home's Carousel row: [tiles] in one row with the selection large in the centre, its neighbours
 * smaller and darker with distance. The main menu's Carousel is [NxBackdrop]'s row on black instead. [captionTitle] (a
 * game's, a console's or a collection's name) and [captionInfo] sit under the centre card. A tap on a side item selects
 * it, on the centre item opens it, a long press calls [onLongPress]. [layoutKey]: the current Screen instance; a new key
 * snaps the row to its selection. Orientation Vertical: [NxCarouselStack].
 */
@Composable
fun NxCarousel(
    tiles: List<GridTile>, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>,
    captionBadge: () -> String? = { null },   // a pill after the caption's name (the game's badge, [com.nxredux.mobile.library.GameEntry.badge])
    modifier: Modifier = Modifier,
    layoutKey: Any? = null,
    drained: Boolean = false,   // Home's: no ring, the selected card in colour and the rest grey ([NxMenuTile]'s drained)
    // The card shape ([carouselCardAspect]), inside the wide card's room; null, the wide card.
    cardAspect: Float? = null,
    // A game list's: the page title's line ([com.nxredux.mobile.ui.gameListHeaderLine]), the caption's last row to stay.
    captionLine: () -> List<InfoLine> = { emptyList() },
    // Home's: an item drawn in its own way (a stat card) in its card's place; null, the tile.
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
    // Whether the row holds the selection (Home's: not while its bottom row does), for Appearance → Unselected art.
    rowFocused: () -> Boolean = { true },
) {
    CompositionLocalProvider(LocalDrainGrey provides unselectedGreys(LocalUnselectedArt.current, rowFocused())) {
        GameListCarousel(tiles, selectedIndex, onSelect, onOpen, onLongPress, captionTitle, captionInfo, captionLine, captionBadge, modifier, layoutKey, drained, cardAspect, itemOverride)
    }
}

/**
 * A horizontal Carousel row ([NxCarousel]): the selected card and the caption it draws centred in the box,
 * the neighbours centred on the box, never lower than the selection ([gameCarouselPlace]), the caption under the selection: the name on one line, then the
 * info rows the screen keeps room for ([gameCaptionRowCount], [gameCaptionRows]: [captionInfo]'s rows cut towards
 * [captionLine]), in the vertical stack's styles. The cards shrink only so the row and that caption fit the box; the
 * neighbours run past both screen edges ([carouselReach]), faded there ([rowEdgeFade]).
 */
@Composable
private fun GameListCarousel(
    tiles: List<GridTile>, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>, captionLine: () -> List<InfoLine>,
    captionBadge: () -> String?, modifier: Modifier, layoutKey: Any?, drained: Boolean, cardAspect: Float?,
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
) {
    val colors = LocalNxColors.current
    val portrait = LocalPortrait.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val font = LocalNxFont.current
        // The selected title follows Appearance → Text size, its rows at the vertical stack's share of it ([StackCaption]).
        val nameSize = nxCaptionNameSize()
        val infoShare = nxCaptionInfoShare()
        val nameStyle = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nameSize, textAlign = TextAlign.Center)
        val infoStyle = TextStyle(fontFamily = font, fontSize = nameSize * infoShare, textAlign = TextAlign.Center)
        val (nameOnlyH, rowH) = rememberCaptionLineHeights(nameStyle, infoStyle)
        val nameH = nameOnlyH + captionOverRoom(rowH)   // the room kept for the caption holds the line over the name
        val area = maxHeight.value
        val bodyW = maxWidth.value
        // Two screens on a narrow box: the selection lifted out above a strip of the others ([RaisedRow]).
        if (raisedRowShown(bodyW, area, cardAspect ?: CAROUSEL_WIDE_ASPECT)) {
            val rg = remember(area, bodyW, cardAspect) { raisedGeometry(area, bodyW, cardAspect ?: CAROUSEL_WIDE_ASPECT) }
            val tileG = remember(rg) { RowGeometry(itemW = rg.bigW, itemH = rg.bigH, scale = 1f, gap = 0f, top = 0f) }
            val logoInset = remember(tileG) { rowLogoInset(tileG) }
            val toolSize = carouselToolSize(tileG)
            RaisedRow(tiles.size, selectedIndex, rg, bodyW, onSelect, onOpen, onLongPress, layoutKey, tiles) { i, lit, _ ->
                val override = itemOverride?.invoke(i)
                if (override != null) override()
                else NxMenuTile(
                    tiles[i], lit = lit, caption = false, info = NoTileInfo, logoInset = logoInset, portrait = portrait,
                    modifier = Modifier.fillMaxSize(), toolSize = toolSize, statsSize = 13.sp, drained = drained,
                )
            }
            return@BoxWithConstraints
        }
        if (carouselLeftAnchored(area)) {
            // A small screen's name at the page title's size: the caption sits beside the title, not under a card.
            val leftNameSize = nxCardTitleSize() * LEFT_NAME_SHARE
            val leftInfoSize = nxCardTitleSize() * STACK_INFO_SHARE
            val (leftNameH, leftRowH) = rememberCaptionLineHeights(nameStyle.copy(fontSize = leftNameSize), infoStyle.copy(fontSize = leftInfoSize))
            LeftGameListCarousel(
                tiles, selectedIndex, onSelect, onOpen, onLongPress, captionTitle, captionInfo, captionLine, captionBadge,
                layoutKey, drained, cardAspect, area, bodyW, leftNameSize, leftInfoSize, leftNameH, leftRowH, constraints.maxWidth, itemOverride,
            )
            return@BoxWithConstraints
        }
        val oneRow = captionOneRow()
        val rows = remember(area, bodyW, cardAspect, nameH, rowH, oneRow) { if (oneRow) 1 else gameCaptionRowCount(area, bodyW, cardAspect, nameH, rowH) }
        val captionH = gameCaptionH(nameH, rowH, rows)
        // A game list's synopsis where the box keeps room for it (Description on), from the box alone so no game moves the card.
        val synopsisLineH = rememberCaptionLineHeights(nameStyle, infoStyle.copy(lineHeight = infoStyle.fontSize * CAPTION_SYNOPSIS_LINE)).second
        val hasSynopsis = LocalGameCaption.current.let { it?.synopsis != null && it.synopsisShown }
        val synopsisLines = remember(area, bodyW, cardAspect, captionH, nameH, rowH, synopsisLineH, hasSynopsis) {
            if (hasSynopsis) gameSynopsisLines(area, bodyW, cardAspect, captionH, gameCaptionH(nameH, rowH, 1), synopsisLineH) else 0
        }
        // No caption (two screens): a narrow box grows the card into its room; a regular one keeps the usual card, centred.
        val noCaption = captionHidden()
        val oneRowH = gameCaptionH(nameH, rowH, 1)
        val place = when {
            noCaption && narrowCarouselBox(bodyW, area) -> gameCarouselPlace(area, bodyW, cardAspect, 0f, 0f)
            // A tablet (no caption at all): the card a little larger, not to the box.
            noCaption && LocalGameCaption.current?.hidden == true -> captionlessCarouselPlace(area, bodyW, cardAspect, TABLET_CAROUSEL_GROW)
            noCaption || captionEmpty() -> gameCarouselPlace(area, bodyW, cardAspect, oneRowH, oneRowH).let { p ->
                val top = (area - p.g.itemH) / 2
                p.copy(selTop = top, captionTop = top + p.g.itemH + CAPTION_GAP, captionH = 0f, perGame = false)
            }
            // A hidden name leaves the reserve taller than any caption drawn: the block centres on the one drawn.
            else -> gameCarouselPlace(area, bodyW, cardAspect, captionH + gameSynopsisH(synopsisLines, synopsisLineH), oneRowH)
                .let { if (LocalGameCaption.current?.nameShown == false) it.copy(perGame = true) else it }
        }
        val g = place.g
        if (g.itemW <= 1f || g.itemH <= 1f || tiles.isEmpty()) return@BoxWithConstraints

        val inset = nxPageInset()   // the caption's text inside it
        val avail = maxWidth - inset.start - inset.end
        val availPx = constraints.maxWidth - with(LocalDensity.current) { inset.start.roundToPx() + inset.end.roundToPx() }
        val count = tiles.size
        val pos = rememberRowPosition(selectedIndex, count, layoutKey, tiles)
        val glide = remember(pos) { CaptionGlide() }
        val shift = remember(place, glide) { { place.shift(glide.value()) } }
        val nbTop = place.cardTop(1f)
        val selTop = remember(place) { { place.selTop } }
        val bandTop = minOf(place.selTop, nbTop)
        val bandH = maxOf(place.selTop, nbTop, place.cardTop(TAPER_STEPS)) + g.itemH - bandTop
        val reach = remember(g, bodyW) { carouselReach(g, bodyW / 2) }

        val hasLongPress = onLongPress != null
        val logoInset = remember(g) { rowLogoInset(g) }
        val toolSize = carouselToolSize(g)

        Box(Modifier.fillMaxSize().rowEdgeFade(screenFrame())) {
            // The band, with its cards and the swipe over them, follows the caption the selection draws as it glides.
            NxRow(count, selectedIndex, pos, g, bandTop, bandH, onSelect, onOpen, onLongPress, litSelection = { true }, reach = reach, bandShift = shift) { i, isLit, at, taps ->
                CarouselItem(tiles[i], i, isLit, at, g, nbTop, bandTop, selTop, logoInset, toolSize, portrait, taps, hasLongPress, drained, reach, place, override = itemOverride?.invoke(i))
            }
        }

        // No spare room: a row too long for the width ellipsizes rather than wrap under the reserve.
        val captionTop = remember(place, shift) { { place.captionTop + shift() } }
        if (!noCaption) RowCaption(
            captionTitle, captionInfo, glide, nameStyle, 1, infoStyle, inset, avail, availPx, 0f,
            captionTop, 0f, colors.accent,   // the selected game's name in the accent, as Home's cards
            captionBadge = captionBadge,
            captionLine = captionLine, maxRows = rows, synopsisLines = synopsisLines,
        )
    }
}

/**
 * A game list's horizontal Carousel on a short box ([carouselLeftAnchored], [leftCarouselPlace]): the selected card at
 * the page's left inset, the games after it in a row of one size to its right, their bottoms on its bottom, faded at
 * the right edge while more follow, and the previous game at that size in the inset, cut and faded by the left edge; the
 * caption (the name on one line, the page title's line under it where it fits)
 * left-aligned above that row, or under the row for a card too wide to leave it room ([LeftCarouselPlace.under]). The
 * row slides so the selection is always the card at the left.
 */
@Composable
private fun BoxScope.LeftGameListCarousel(
    tiles: List<GridTile>, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>, captionLine: () -> List<InfoLine>,
    captionBadge: () -> String?, layoutKey: Any?, drained: Boolean, cardAspect: Float?,
    area: Float, bodyW: Float, nameSize: TextUnit, infoSize: TextUnit, nameH: Float, rowH: Float, maxWidthPx: Int,
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
) {
    val colors = LocalNxColors.current
    val portrait = LocalPortrait.current
    val font = LocalNxFont.current
    val nameStyle = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nameSize, textAlign = TextAlign.Start)
    val infoStyle = TextStyle(fontFamily = font, fontSize = infoSize, textAlign = TextAlign.Start)
    val inset = nxPageInset()
    val overH = captionOverRoom(rowH)
    val place = remember(area, bodyW, cardAspect, inset.start, inset.end, nameH, rowH, overH) {
        leftCarouselPlace(area, bodyW, cardAspect, inset.start.value, nameH, rowH, inset.end.value, if (cardAspect == 1f) LEFT_SQUARE_SHARE else 1f, overH = overH)
    }
    val g = remember(place) { place.swipeGeometry() }
    if (g.itemW <= 1f || g.itemH <= 1f || tiles.isEmpty()) return

    val captionInset = PageInset(place.captionLeft.dp, inset.end)
    val avail = (bodyW - place.captionLeft).dp - inset.end
    val availPx = maxWidthPx - with(LocalDensity.current) { place.captionLeft.dp.roundToPx() + inset.end.roundToPx() }
    val count = tiles.size
    val pos = rememberRowPosition(selectedIndex, count, layoutKey, tiles)
    val glide = remember(pos) { CaptionGlide() }
    val selTop = remember(place) { { place.selTop } }
    val reach = remember(place) { place.reach }
    val hasLongPress = onLongPress != null
    val logoInset = remember(g) { rowLogoInset(g) }
    val toolSize = carouselToolSize(g)

    Box(Modifier.fillMaxSize().leftRowEdgeFades(place, screenFrame(), { place.moreBefore(pos.value, count) }) { place.moreAfter(pos.value, count) }) {
        NxRow(count, selectedIndex, pos, g, place.selTop, place.selH, onSelect, onOpen, onLongPress, litSelection = { true }, reach = reach) { i, isLit, at, taps ->
            CarouselItem(tiles[i], i, isLit, at, g, place.selTop, place.selTop, selTop, logoInset, toolSize, portrait, taps, hasLongPress, drained, reach, left = place, override = itemOverride?.invoke(i))
        }
    }

    // Beside the card the caption sits on the side cards, so it ends at its place; under the row it starts at its place.
    val captionAt = remember(place) { { if (place.under) place.captionTop else place.captionBottom } }
    RowCaption(
        captionTitle, captionInfo, glide, nameStyle, place.nameLines, infoStyle, captionInset, avail, availPx, 0f,
        captionAt, 0f, colors.accent,
        captionBadge = captionBadge,
        captionLine = { leftCaptionLine(captionLine()) }, maxRows = place.captionRows, alignStart = true, bottomAnchored = !place.under,
    )
}

/**
 * A left-anchored Carousel's cues that more games lie off the screen: while [before] (or [after]) says so, the side
 * cards (from [place]'s row top to its bottom) fade to nothing over [NX_SCROLL_FADE] at the left (or right) edge.
 */
internal fun Modifier.leftRowEdgeFades(place: LeftCarouselPlace, edge: Dp, before: () -> Boolean, after: () -> Boolean): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        // Inside the screen's edge margins, as [rowEdgeFade]'s.
        val e = edge.toPx().coerceAtMost(size.width / 4)
        val f = NX_SCROLL_FADE.toPx().coerceAtMost(size.width / 2 - e)
        val top = place.rowTop.dp.toPx()
        val h = place.selBottom.dp.toPx() - top
        if (before()) drawRect(
            Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = e, endX = e + f),
            topLeft = Offset(0f, top), size = Size(e + f, h), blendMode = BlendMode.DstIn,
        )
        if (after()) drawRect(
            Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = size.width - e - f, endX = size.width - e),
            topLeft = Offset(size.width - e - f, top), size = Size(e + f, h), blendMode = BlendMode.DstIn,
        )
    }

/**
 * A game list Carousel's sides: the row fades to nothing over [NX_SCROLL_FADE] inside the screen's [edge] margins
 * ([com.nxredux.mobile.ui.menuEdge], solid black: [com.nxredux.mobile.ui.ScreenEdges]), nothing drawn in them.
 */
internal fun Modifier.rowEdgeFade(edge: Dp = 0.dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val e = edge.toPx().coerceAtMost(size.width / 4)
        val f = NX_SCROLL_FADE.toPx().coerceAtMost(size.width / 2 - e)
        drawRect(Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = e, endX = e + f), blendMode = BlendMode.DstIn)
        drawRect(
            Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = size.width - e - f, endX = size.width - e), blendMode = BlendMode.DstIn,
        )
    }

@Composable
private fun BoxScope.CarouselItem(
    tile: GridTile, i: Int, lit: Boolean, at: () -> Float, g: RowGeometry, nbTop: Float, bandTop: Float, selTop: () -> Float,
    logoInset: Pair<Float, Float>, toolSize: ToolTileSize, portrait: Boolean, taps: ItemTaps, hasLongPress: Boolean,
    drained: Boolean, reach: Float = ROW_REACH,
    levelled: GameCarouselPlace? = null,
    left: LeftCarouselPlace? = null,   // a left-anchored row's places instead ([LeftGameListCarousel])
    override: (@Composable () -> Unit)? = null,   // Home's stat card, drawn in the tile's place
) {
    val colors = LocalNxColors.current
    val geometry by rememberUpdatedState(g)
    val shownAt by rememberUpdatedState(at)
    Box(
        Modifier.align(if (left != null) Alignment.TopStart else Alignment.TopCenter).size(g.itemW.dp, g.itemH.dp)
            .graphicsLayer {
                if (left != null) {
                    // Scaled about its centre: the box moves so the scaled card's left and top land on its places.
                    val d = i - at()
                    val s = left.scale(d)
                    translationX = (left.itemLeft(d) - left.selW * (1f - s) / 2).dp.toPx()
                    translationY = (left.itemTop(d) - left.selH * (1f - s) / 2 - bandTop).dp.toPx()
                    scaleX = s
                    scaleY = s
                    alpha = left.alpha(d)   // role: an item off both edges is hidden; the edges' fades cut the rest
                    return@graphicsLayer
                }
                val r = rowItem(RowStyle.CAROUSEL, i - at(), g, reach)
                translationX = r.dx.dp.toPx()
                // A game list's side cards each have their own top ([GameCarouselPlace.cardTop]); Home's glide between two.
                translationY = ((levelled?.cardTop(abs(i - at())) ?: rowItemTop(nbTop, selTop(), i - at())) - bandTop).dp.toPx()
                scaleX = r.scale
                scaleY = r.scale
                alpha = if (r.visible) r.alpha.coerceIn(0f, 1f) else 0f
            }
            // The window spans the target too: during a slide an item rowItem hides must not take a touch.
            .shownItemTaps(i, taps, hasLongPress) { left?.visible(i - shownAt()) ?: rowItem(RowStyle.CAROUSEL, i - shownAt(), geometry, reach).visible },
    ) {
        if (override != null) override()
        else NxMenuTile(
            tile, lit = lit, caption = false,
            info = NoTileInfo, logoInset = logoInset, portrait = portrait,
            modifier = Modifier.fillMaxSize(), toolSize = toolSize, statsSize = 13.sp, drained = drained,
        )
        // The neighbour's black layer, on the tile's own rounded shape (the ring outside stays bright). Drained, the
        // greyscale dims picture neighbours (games and abstract-art tools) already; plain tiles still take the dim layer.
        val hasArt = tile is GridTile.Game || tile is GridTile.Tool && tile.backgroundUrl != null
        if (!drained || !hasArt) Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(NX_TILE_CORNER.dp))
                .graphicsLayer { alpha = left?.dim(i - at()) ?: rowItem(RowStyle.CAROUSEL, i - at(), g, reach).dim }
                .background(colors.background),
        )
    }
}

/**
 * The Carousel caption's info rows under a [title], none without either: the achievement count with the next goal
 * one line a row, as its vertical stack's caption ([stackCaptionRows]) but with the genre last. With Layouts → Extra info
 * hidden the info is empty ([com.nxredux.mobile.ui.launcherGameInfo]), so the caption is the name alone; a game list's
 * place is its screen's whatever is drawn ([gameCarouselPlace]).
 */
internal fun carouselCaptionRows(title: String?, info: List<InfoLine>): List<List<InfoLine>> =
    if (title == null) emptyList() else pyramidRows(stackCaptionRows(info))

/**
 * A centred caption's [rows] widest first: the stats and the play time, then the release, the genre's pill last, so
 * the name and the lines under it narrow down like an upside-down pyramid.
 */
private fun pyramidRows(rows: List<List<InfoLine>>): List<List<InfoLine>> {
    fun only(row: List<InfoLine>, kind: InfoKind) = row.size == 1 && row[0].kind == kind
    val rank = { row: List<InfoLine> -> when { only(row, InfoKind.GENRE) -> 2; only(row, InfoKind.RELEASE) -> 1; else -> 0 } }
    return rows.sortedBy(rank)
}

/** A game's lines by kind ([carouselGameLines]): its stats ([picture]) and its details ([underTitle]). */
internal data class CarouselGameLines(val picture: List<InfoLine>, val underTitle: List<InfoLine>)

/**
 * A game's [lines] by kind, for a game list header's line to take each kind apart
 * ([com.nxredux.mobile.ui.gameInfoApart]): its stats (the play time, the achievement count, the next goal) and its
 * details (the genre, "<year> · <publisher>": the stored ScreenScraper facts). The genre's stand-in for a game with no
 * genre stored ([NO_GENRE]) alone is no detail.
 */
internal fun carouselGameLines(lines: List<InfoLine>): CarouselGameLines {
    val (details, stats) = lines.partition { it.kind == InfoKind.GENRE || it.kind == InfoKind.RELEASE }
    val shown = details.takeUnless { d -> d.all { it.kind == InfoKind.GENRE && it.text == NO_GENRE } }.orEmpty()
    return CarouselGameLines(stats, shown)
}

/** A game list caption's name line and info row heights, dp, measured in [name] and [info], so they follow the text size. */
@Composable
internal fun rememberCaptionLineHeights(name: TextStyle, info: TextStyle): Pair<Float, Float> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(name, info, density) {
        with(density) { measurer.measure("A", name).size.height.toDp().value to measurer.measure("A", info).size.height.toDp().value }
    }
}

/** The room a caption keeps over its name for [LocalGameCaption]'s line, dp: an info row ([rowH]) and its gap; 0 without one. */
@Composable
internal fun captionOverRoom(rowH: Float): Float = if (LocalGameCaption.current?.over != null) rowH + STACK_CAPTION_GAP.value else 0f

/**
 * A game list's caption on Home's frame: [over], the line over the name in its info rows' grey (the Games tab's
 * console; null, none); [oneRow], the info as one row, the Grid name line's ([com.nxredux.mobile.ui.gameListHeaderLine]),
 * the room kept for one.
 */
class GameCaption(
    val over: (() -> String?)?, val oneRow: Boolean,
    // The selected game's synopsis: a vertical stack's caption shows it upright ([StackCaption]), a horizontal one where
    // its box keeps room ([gameSynopsisLines]); null, none (Home's).
    val synopsis: (() -> String?)? = null,
    // The page's Description on: the synopsis drawn. Off, no room kept for it.
    val synopsisShown: Boolean = true,
    // The lines the row's card is placed by: the elements the settings show, whether this game has them or not
    // ([com.nxredux.mobile.ui.captionLayoutInfo]); null, those drawn.
    val layoutInfo: (() -> List<InfoLine>)? = null,
    val hidden: Boolean = false,   // no caption at all: the tablet's Home, whose top area has the details ([captionHidden])
    // The selected game's name under its card drawn (the Games page's Page title → Name); hidden, its row left out.
    val nameShown: Boolean = true,
    // The settings leave nothing in the caption ([com.nxredux.mobile.ui.gameCaptionEmpty]): the card centred in the
    // box as with no caption at all, at its usual size.
    val empty: Boolean = false,
)

/** The [GameCaption] a game list provides its row; null elsewhere (Home's caption). */
val LocalGameCaption = compositionLocalOf<GameCaption?> { null }

/** Whether the menu is on two screens ([com.nxredux.mobile.ui.AppState.dualMenu]): the top screen has the game's details. */
val LocalDualMenu = compositionLocalOf { false }

/**
 * Whether a game caption is left out here: a game list's or Home's ([LocalGameCaption]) on two screens, where the top
 * screen has the game's name and details, so the row keeps no room for one and its art takes the box.
 */
@Composable
internal fun captionHidden(): Boolean = LocalGameCaption.current.let { c -> c != null && (LocalDualMenu.current || c.hidden) }

/** Whether the settings leave the caption here nothing to draw ([GameCaption.empty]). */
@Composable
internal fun captionEmpty(): Boolean = LocalGameCaption.current?.empty == true

/** Whether the caption here keeps its info to one row ([GameCaption.oneRow]). */
@Composable
internal fun captionOneRow(): Boolean = LocalGameCaption.current?.oneRow == true

/**
 * Whether a caption keeps the console line over its name ([GameCaption.over], null where the settings hide it): while
 * the caption has a name, whatever the line says for this game, so a row without one doesn't move the card.
 */
internal fun captionOverReserved(caption: GameCaption?, title: String?): Boolean = caption?.over != null && title != null

/** Which of a caption's own rows draw: the Games tab's console line over the name, and the game's name. */
data class CaptionLines(val over: Boolean, val name: Boolean)

/**
 * The rows [caption] draws: a hidden console line or name (Page title's Console, Name) is left out, the rows under it
 * close up, and the block centres on what is left ([captionHeadH]).
 */
internal fun captionLines(caption: GameCaption?, title: String?): CaptionLines =
    CaptionLines(over = title != null && caption?.over?.invoke() != null, name = caption?.nameShown != false)

/** [GameCaption.over]'s line, as a caption draws it over the name. */
@Composable
internal fun CaptionOverLine(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    Text(text, color = LocalNxColors.current.hint, maxLines = 1, overflow = TextOverflow.Ellipsis, style = style.copy(fontWeight = FontWeight.SemiBold), modifier = modifier)
}

/**
 * A row caption's heights as drawn, dp: [title] in [name] at the caption's width ([availPx], the Texts' own
 * max width), up to [nameLines] lines, then each of the [fitted] info rows in [info], up to its own lines; the same
 * styles, width and line limits the caption's Texts use, measured before layout so the row never sits a frame wrong
 * ([captionDrawnHeight] adds them up). A row's trophy (an inline icon shorter than the line) doesn't change its height.
 * 0 and none with no [title] (no caption drawn).
 */
@Composable
internal fun rememberCaptionHeights(
    title: String?, name: TextStyle, nameLines: Int, fitted: List<CaptionInfoRow>, info: TextStyle, availPx: Int,
    badged: BadgedTitle? = null,   // the name as drawn with its badge ([rememberBadgedTitle]): measured with the pill
): Pair<Float, List<Float>> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(title, name, nameLines, fitted, info, availPx, density, badged) {
        if (title == null) return@remember 0f to emptyList()
        val c = Constraints(maxWidth = availPx.coerceAtLeast(0))
        with(density) {
            val nameH = (if (badged != null) measurer.measure(badged.text, name, TextOverflow.Ellipsis, maxLines = nameLines, placeholders = badged.placeholders, constraints = c)
                else measurer.measure(title, name, TextOverflow.Ellipsis, maxLines = nameLines, constraints = c)).size.height.toDp().value
            nameH to fitted.map { row ->
                val text = row.lines.joinToString(INFO_SEPARATOR) { it.text }
                measurer.measure(text, info, TextOverflow.Ellipsis, maxLines = row.maxLines, constraints = c).size.height.toDp().value
            }
        }
    }
}

/** The left-anchored layout's name against the caption's: 16 of 18, the page title's size. */
internal const val LEFT_NAME_SHARE = 16f / 18f

/**
 * The small screen's info line from the page title's [line]: the first genre only, the release year without its
 * publisher, the achievement count without the next goal, so it fits beside the cover; play time as it is.
 */
internal fun leftCaptionLine(line: List<InfoLine>): List<InfoLine> = line.mapNotNull { l ->
    when (l.kind) {
        InfoKind.GENRE -> genreParts(l.text).firstOrNull()?.let { InfoLine(InfoKind.GENRE, it) }
        InfoKind.RELEASE -> l.text.split(INFO_SEPARATOR).first().trim().takeIf { it.length == 4 && it.all(Char::isDigit) }?.let { InfoLine(InfoKind.RELEASE, it) }
        InfoKind.NEXT -> null
        else -> l
    }
}
