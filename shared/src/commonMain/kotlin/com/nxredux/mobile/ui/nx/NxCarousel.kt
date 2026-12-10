package com.nxredux.mobile.ui.nx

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
import kotlin.math.min

internal const val CAPTION_GAP = 16f     // dp between the centre tile's bottom edge and the caption
/** The Carousel caption's info rows ([carouselCaptionRows]): the trophies with the next goal, then the time. */
private const val CAROUSEL_INFO_ROWS = 2
/** The dp a caption's extra lines ([CaptionInfoRows]) keep clear above the body's bottom (the hint bar). */
internal const val CAPTION_SPARE_MARGIN = 8f

/**
 * A game list's Carousel style, and the Carousel Home's row: [tiles] in one row with the selection large in the centre,
 * its neighbours smaller and darker with distance, nothing past three steps. The main menu's Carousel is [NxBackdrop]'s
 * row on black instead. The row slides (0.3 s, [NxMenuEasing]) to keep the selection centred. [captionTitle] (a game's,
 * a console's or a collection's name; null for a tool, whose tile shows its name) and [captionInfo] (the game's info
 * line, the console's or collection's game count) are centred under the centre tile.
 * The tile and the caption's room (kept on every tab, so the row sits at the same height on every tab) size the row
 * ([carouselRowPlace]); a neighbour is centred alone, the selection with its caption as drawn ([rowSelectedTop]),
 * gliding between the two with the slide ([rowItemTop]).
 * A tap on a side item selects it, a tap on the centre item opens it, a long press calls [onLongPress]; only items
 * [rowItem] shows take touches. A horizontal drag moves the row live ([rowSwipeDelta]) and, on release, selects the
 * item nearest where it would come to rest ([rowSwipeTarget]). [layoutKey]: the current Screen instance; a new key
 * snaps the row to its selection, as a new [tiles] list does. Nothing here clips: the lit game's ring is drawn outside
 * its tile. Orientation Vertical (game lists): [NxCarouselStack].
 * [badge]: an item's [HomeBadge] (the Carousel Home's "Continue" and shelf names), top-left on its tile.
 * [lit]: false draws no tile lit; the row's place and dimming stay.
 * [cardInfo] (the Carousel Home): the caption goes inside the cards instead ([NxMenuTile]'s homeCaption), and the row
 * keeps no caption room, so the cards take it. Null (game lists): the caption under the row.
 * [gameList]: a game list's row instead ([GameListCarousel]).
 */
@Composable
fun NxCarousel(
    tiles: List<GridTile>, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>,
    captionBadge: () -> String? = { null },   // a pill after the caption's name (the game's badge, [com.nxredux.mobile.library.GameEntry.badge])
    modifier: Modifier = Modifier,
    layoutKey: Any? = null,
    badge: (Int) -> String? = { null },
    lit: () -> Boolean = { true },
    cardInfo: ((Int) -> List<InfoLine>)? = null,
    gameList: Boolean = false,
    drained: Boolean = false,   // Home's: no ring, the selected card in colour and the rest grey ([NxMenuTile]'s drained)
    // A game list's card shape ([carouselCardAspect]), inside the wide card's room; null, the wide card.
    cardAspect: Float? = null,
    // A game list's: the page title's line ([com.nxredux.mobile.ui.gameListHeaderLine]), the caption's last row to stay.
    captionLine: () -> List<InfoLine> = { emptyList() },
    // Home's: an item drawn in its own way (a stat card) in its card's place; null, the tile (game lists only).
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
    // Whether the row holds the selection (Home's: not while its bottom row does), for Appearance → Unselected art.
    rowFocused: () -> Boolean = { true },
) {
    if (gameList) {
        CompositionLocalProvider(LocalDrainGrey provides unselectedGreys(LocalUnselectedArt.current, rowFocused())) {
            GameListCarousel(tiles, selectedIndex, onSelect, onOpen, onLongPress, captionTitle, captionInfo, captionLine, captionBadge, modifier, layoutKey, drained, cardAspect, itemOverride)
        }
        return
    }
    val colors = LocalNxColors.current
    val portrait = LocalPortrait.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        // The caption's room: the gap, two lines of the name and the info line, measured in the caption's own styles.
        // The room follows the caption's sizes (and the system font), so the row's height fit does too.
        val font = LocalNxFont.current
        val nameStyle = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = CAROUSEL_TITLE_SP, textAlign = TextAlign.Center)
        val infoStyle = TextStyle(fontFamily = font, fontSize = 14.sp, textAlign = TextAlign.Center)
        val room = rememberCaptionRoom(CAPTION_GAP, nameStyle, infoStyle, infoRows = CAROUSEL_INFO_ROWS).takeIf { cardInfo == null } ?: 0f
        // One size in both orientations, shrunk only so the tile and the caption room fit the body's height, the block
        // centred in the box.
        val (g, top) = carouselRowPlace(maxHeight.value, room, bodyW = maxWidth.value, cardAspect = cardAspect)   // held to a share of the width: the neighbours show
        if (g.itemW <= 1f || g.itemH <= 1f || tiles.isEmpty()) return@BoxWithConstraints

        val inset = nxPageInset()   // the caption's text inside it
        val avail = maxWidth - inset.start - inset.end
        val availPx = constraints.maxWidth - with(LocalDensity.current) { inset.start.roundToPx() + inset.end.roundToPx() }
        val spare = (maxHeight.value - (top + g.itemH + room) - CAPTION_SPARE_MARGIN).coerceAtLeast(0f)

        val count = tiles.size
        // The animated position, in items ([rememberRowPosition]: a new screen or a new list snaps).
        val pos = rememberRowPosition(selectedIndex, count, layoutKey, tiles)

        // The tiles centred in the box, not the reserved block ([rowNeighbourTop], [rowSelectedTop]): a neighbour by
        // itself, the selection with its caption as drawn, the caption's height gliding with the slide (a new screen
        // snaps), each tile between the two by its distance ([rowItemTop], the scale's weight).
        val area = maxHeight.value
        val nbTop = rowNeighbourTop(area, g.itemH)
        val glide = remember(pos) { CaptionGlide() }
        val selTop = remember(glide, area, g.itemH) { { rowSelectedTop(area, g.itemH, CAPTION_GAP, glide.value()) } }
        // The swipe band: from the highest a selected tile goes (its name's two lines, the info and every spare line)
        // down to the neighbours' bottom, so it covers every drawn tile.
        val bandTop = min(nbTop, rowSelectedTop(area, g.itemH, CAPTION_GAP, room - CAPTION_GAP + spare))
        val bandH = nbTop + g.itemH - bandTop

        val hasLongPress = onLongPress != null
        val logoInset = remember(g) { rowLogoInset(g) }
        val toolSize = carouselToolSize(g)

        // The window spans the target too, and the selection is lit while [lit] says so.
        NxRow(count, selectedIndex, pos, g, bandTop, bandH, onSelect, onOpen, onLongPress, litSelection = lit) { i, isLit, at, taps ->
            CarouselItem(tiles[i], i, isLit, at, g, nbTop, bandTop, selTop, logoInset, toolSize, portrait, taps, hasLongPress, badge(i), cardInfo, drained)
        }

        // The selected item's name and info under the card (following Layouts → Game info: details or achievements).
        if (cardInfo == null) RowCaption(
            captionTitle, captionInfo, glide, nameStyle, 2, infoStyle, inset, avail, availPx, spare,
            selTop, g.itemH + CAPTION_GAP, colors.accent,   // the selected game's name in the accent, as Home's cards
            captionBadge = captionBadge,
        )
    }
}

/**
 * A game list's horizontal Carousel ([NxCarousel] with gameList): the selected card and the caption it draws centred in the box,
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
        val nameSize = nxCardTitleSize()
        val nameStyle = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nameSize, textAlign = TextAlign.Center)
        val infoStyle = TextStyle(fontFamily = font, fontSize = nameSize * STACK_INFO_SHARE, textAlign = TextAlign.Center)
        val (nameOnlyH, rowH) = rememberCaptionLineHeights(nameStyle, infoStyle)
        val nameH = nameOnlyH + captionOverRoom(rowH)   // the room kept for the caption holds the line over the name
        val area = maxHeight.value
        val bodyW = maxWidth.value
        if (carouselLeftAnchored(area)) {
            // A small screen's name at the page title's size: the caption sits beside the title, not under a card.
            val leftNameSize = nameSize * LEFT_NAME_SHARE
            val (leftNameH, leftRowH) = rememberCaptionLineHeights(nameStyle.copy(fontSize = leftNameSize), infoStyle)
            LeftGameListCarousel(
                tiles, selectedIndex, onSelect, onOpen, onLongPress, captionTitle, captionInfo, captionLine, captionBadge,
                layoutKey, drained, cardAspect, area, bodyW, leftNameSize, nameSize * STACK_INFO_SHARE, leftNameH, leftRowH, constraints.maxWidth, itemOverride,
            )
            return@BoxWithConstraints
        }
        val oneRow = captionOneRow()
        val rows = remember(area, bodyW, cardAspect, nameH, rowH, oneRow) { if (oneRow) 1 else gameCaptionRowCount(area, bodyW, cardAspect, nameH, rowH) }
        val captionH = gameCaptionH(nameH, rowH, rows)
        val place = gameCarouselPlace(area, bodyW, cardAspect, captionH, gameCaptionH(nameH, rowH, 1))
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

        Box(Modifier.fillMaxSize().rowEdgeFade()) {
            // The band, with its cards and the swipe over them, follows the caption the selection draws as it glides.
            NxRow(count, selectedIndex, pos, g, bandTop, bandH, onSelect, onOpen, onLongPress, litSelection = { true }, reach = reach, bandShift = shift) { i, isLit, at, taps ->
                CarouselItem(tiles[i], i, isLit, at, g, nbTop, bandTop, selTop, logoInset, toolSize, portrait, taps, hasLongPress, null, null, drained, reach, place, override = itemOverride?.invoke(i))
            }
        }

        // No spare room: a row too long for the width ellipsizes rather than wrap under the reserve.
        val captionTop = remember(place, shift) { { place.captionTop + shift() } }
        RowCaption(
            captionTitle, captionInfo, glide, nameStyle, 1, infoStyle, inset, avail, availPx, 0f,
            captionTop, 0f, colors.accent,   // the selected game's name in the accent, as Home's cards
            stackRows = true, rowGap = STACK_CAPTION_GAP, captionBadge = captionBadge,
            captionLine = captionLine, maxRows = rows,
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

    Box(Modifier.fillMaxSize().leftRowEdgeFades(place, { place.moreBefore(pos.value, count) }) { place.moreAfter(pos.value, count) }) {
        NxRow(count, selectedIndex, pos, g, place.selTop, place.selH, onSelect, onOpen, onLongPress, litSelection = { true }, reach = reach) { i, isLit, at, taps ->
            CarouselItem(tiles[i], i, isLit, at, g, place.selTop, place.selTop, selTop, logoInset, toolSize, portrait, taps, hasLongPress, null, null, drained, reach, left = place, override = itemOverride?.invoke(i))
        }
    }

    // Beside the card the caption sits on the side cards, so it ends at its place; under the row it starts at its place.
    val captionAt = remember(place) { { if (place.under) place.captionTop else place.captionBottom } }
    RowCaption(
        captionTitle, captionInfo, glide, nameStyle, place.nameLines, infoStyle, captionInset, avail, availPx, 0f,
        captionAt, 0f, colors.accent,
        stackRows = true, rowGap = STACK_CAPTION_GAP, captionBadge = captionBadge,
        captionLine = { leftCaptionLine(captionLine()) }, maxRows = place.captionRows, alignStart = true, bottomAnchored = !place.under,
    )
}

/**
 * A left-anchored Carousel's cues that more games lie off the screen: while [before] (or [after]) says so, the side
 * cards (from [place]'s row top to its bottom) fade to nothing over [NX_SCROLL_FADE] at the left (or right) edge.
 */
internal fun Modifier.leftRowEdgeFades(place: LeftCarouselPlace, before: () -> Boolean, after: () -> Boolean): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val f = NX_SCROLL_FADE.toPx().coerceAtMost(size.width / 2)
        val top = place.rowTop.dp.toPx()
        val h = place.selBottom.dp.toPx() - top
        if (before()) drawRect(
            Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = 0f, endX = f),
            topLeft = Offset(0f, top), size = Size(f, h), blendMode = BlendMode.DstIn,
        )
        if (after()) drawRect(
            Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = size.width - f, endX = size.width),
            topLeft = Offset(size.width - f, top), size = Size(f, h), blendMode = BlendMode.DstIn,
        )
    }

/** A game list Carousel's sides: the row fades to nothing over [NX_SCROLL_FADE] at the left and right edges. */
internal fun Modifier.rowEdgeFade(): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val f = NX_SCROLL_FADE.toPx().coerceAtMost(size.width / 2)
        drawRect(Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = 0f, endX = f), blendMode = BlendMode.DstIn)
        drawRect(
            Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = size.width - f, endX = size.width), blendMode = BlendMode.DstIn,
        )
    }

@Composable
private fun BoxScope.CarouselItem(
    tile: GridTile, i: Int, lit: Boolean, at: () -> Float, g: RowGeometry, nbTop: Float, bandTop: Float, selTop: () -> Float,
    logoInset: Pair<Float, Float>, toolSize: ToolTileSize, portrait: Boolean, taps: ItemTaps, hasLongPress: Boolean,
    badge: String?, cardInfo: ((Int) -> List<InfoLine>)?, drained: Boolean, reach: Float = ROW_REACH,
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
            tile, lit = lit, caption = cardInfo != null,
            info = remember(cardInfo, i) { cardInfo?.let { ci -> { ci(i) } } ?: NoTileInfo }, logoInset = logoInset, portrait = portrait,
            modifier = Modifier.fillMaxSize(), toolSize = toolSize, homeCaption = cardInfo != null,
            statsSize = 13.sp, drained = drained, heroName = drained && cardInfo != null,
        )
        badge?.let { HomeBadge(it, portrait, Modifier.align(Alignment.TopStart), lit = lit || !drained) }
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
 * on the first row, the play time on the second ([backdropCaptionRows]), an empty row left out; a game list's ([gameList])
 * one line a row, as its vertical stack's caption ([stackCaptionRows]) but with the genre last. With Layouts → Extra info hidden the info is
 * empty ([com.nxredux.mobile.ui.launcherGameInfo]), so the caption is the name alone; a game list's place is its
 * screen's whatever is drawn ([gameCarouselPlace]).
 */
internal fun carouselCaptionRows(title: String?, info: List<InfoLine>, gameList: Boolean = false): List<List<InfoLine>> =
    if (title == null) emptyList() else if (gameList) pyramidRows(stackCaptionRows(info)) else backdropCaptionRows(info)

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

/**
 * A row's caption room in dp: [gap] under the slot, [nameLines] lines of the name in [name] (its most: the Carousel's
 * two, Backdrop's one) and [infoRows] info lines in [info] (two for both), measured in those styles, so it follows the
 * font and the font scale. Kept on every tab, captioned or not.
 */
@Composable
internal fun rememberCaptionRoom(gap: Float, name: TextStyle, info: TextStyle, infoRows: Int = 1, nameLines: Int = 2): Float {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(gap, name, info, infoRows, nameLines, density) {
        val px = measurer.measure(List(nameLines) { "A" }.joinToString("\n"), name, maxLines = nameLines).size.height + infoRows * measurer.measure("A", info).size.height
        gap + with(density) { px.toDp().value }
    }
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
class GameCaption(val over: (() -> String?)?, val oneRow: Boolean)

/** The [GameCaption] a game list provides its row; null elsewhere (Home's caption). */
val LocalGameCaption = compositionLocalOf<GameCaption?> { null }

/** Whether the caption here keeps its info to one row ([GameCaption.oneRow]). */
@Composable
internal fun captionOneRow(): Boolean = LocalGameCaption.current?.oneRow == true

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

/** The carousel caption's name size; a game list's follows Appearance → Text size ([nxCardTitleSize]). */
private val CAROUSEL_TITLE_SP = 18.sp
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
