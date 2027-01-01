package com.nxredux.mobile.ui.layouts

import androidx.compose.ui.unit.Dp
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.components.CaptionGlide
import com.nxredux.mobile.ui.components.ItemTaps
import com.nxredux.mobile.ui.components.NX_TILE_SHAPE
import com.nxredux.mobile.ui.components.PageInset
import com.nxredux.mobile.ui.components.nxEdgeFades
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.games.BadgedTitle
import com.nxredux.mobile.ui.games.CaptionInfoRow
import com.nxredux.mobile.ui.games.NX_CARD_CORNER
import com.nxredux.mobile.ui.games.NxMenuTile
import com.nxredux.mobile.ui.genreParts
import com.nxredux.mobile.ui.screenFrame
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxSelectionBlockFacts
import com.nxredux.mobile.ui.theme.nxSelectionName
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max

internal const val CAPTION_GAP = 16f     // dp between the centre tile's bottom edge and the caption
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
    // The card shape ([carouselCardAspect]), inside the wide card's room; null, the wide card.
    cardAspect: Float? = null,
    // Home's: an item drawn in its own way (a stat card) in its card's place; null, the tile.
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
    // Whether the row holds the selection (Home's: not while a tablet's dock does), for Appearance → Unselected art.
    rowFocused: () -> Boolean = { true },
) {
    // Derived: Home's lambda reads the selection, and only the flip of the answer should recompose this.
    val focused by remember(rowFocused) { derivedStateOf(rowFocused) }
    CompositionLocalProvider(LocalDrainGrey provides unselectedGreys(LocalUnselectedArt.current, focused)) {
        GameListCarousel(tiles, selectedIndex, onSelect, onOpen, onLongPress, captionTitle, captionInfo, captionBadge, modifier, layoutKey, cardAspect, itemOverride, rowFocused)
    }
}

/**
 * A horizontal Carousel row ([NxCarousel]): the selected card and the caption it draws centred in the box,
 * the neighbours centred on the box, never lower than the selection ([gameCarouselPlace]), the caption under the selection: the name on one line, then
 * [captionInfo] on one, in the vertical stack's styles. The cards shrink only so the row and that caption fit the box; the
 * neighbours run past both screen edges ([carouselReach]), faded there ([rowEdgeFade]).
 */
@Composable
private fun GameListCarousel(
    tiles: List<GridTile>, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>, captionBadge: () -> String?, modifier: Modifier, layoutKey: Any?, cardAspect: Float?,
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
    rowFocused: () -> Boolean = { true },
) {
    val colors = LocalNxColors.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val font = LocalNxFont.current
        val nameSize = nxSelectionName()
        val nameStyle = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nameSize, textAlign = TextAlign.Center)
        val infoStyle = TextStyle(fontFamily = font, fontSize = nxSelectionBlockFacts(), textAlign = TextAlign.Center)
        val (nameOnlyH, rowH) = rememberCaptionLineHeights(nameStyle, infoStyle)
        val nameH = nameOnlyH + captionOverRoom(rowH)   // the room kept for the caption holds the line over the name
        val area = maxHeight.value
        val bodyW = maxWidth.value
        // Two screens on a narrow box: the selection lifted out above a strip of the others ([RaisedRow]).
        if (raisedRowShown(bodyW, area, cardAspect ?: CAROUSEL_WIDE_ASPECT)) {
            val rg = remember(area, bodyW, cardAspect) { raisedGeometry(area, bodyW, cardAspect ?: CAROUSEL_WIDE_ASPECT) }
            val tileG = remember(rg) { RowGeometry(itemW = rg.bigW, itemH = rg.bigH, scale = 1f, gap = 0f, top = 0f) }
            RaisedRow(tiles.size, selectedIndex, rg, bodyW, onSelect, onOpen, onLongPress, layoutKey, tiles) { i, lit, _ ->
                val override = itemOverride?.invoke(i)
                if (override != null) override()
                else NxMenuTile(tiles[i], lit = lit && rowFocused(), modifier = Modifier.fillMaxSize())
            }
            return@BoxWithConstraints
        }
        if (carouselLeftAnchored(area, LocalCarouselBoxSlack.current)) {
            val leftInfoSize = NxTextSizes.selectionFacts()
            val (leftNameH, leftRowH) = rememberCaptionLineHeights(nameStyle, infoStyle.copy(fontSize = leftInfoSize))
            LeftGameListCarousel(
                tiles, selectedIndex, onSelect, onOpen, onLongPress, captionTitle, captionInfo, captionBadge,
                layoutKey, cardAspect, area, bodyW, nameSize, leftInfoSize, leftNameH, leftRowH, constraints.maxWidth, itemOverride, rowFocused,
            )
            return@BoxWithConstraints
        }
        val captionH = gameCaptionH(nameH, rowH, 1)
        // A game list's synopsis where the box keeps room for it (Description on), from the box alone so no game moves the card.
        val synopsisLineH = rememberCaptionLineHeights(nameStyle, infoStyle.copy(lineHeight = NxTextSizes.selectionSynopsisLine(infoStyle.fontSize))).second
        val hasSynopsis = LocalGameCaption.current.let { it?.synopsis != null && it.synopsisShown }
        val synopsisLines = remember(area, bodyW, cardAspect, captionH, nameH, rowH, synopsisLineH, hasSynopsis) {
            if (hasSynopsis) gameSynopsisLines(area, bodyW, cardAspect, gameCaptionH(nameH, rowH, CAPTION_SYNOPSIS_ROOM_ROWS), captionH, synopsisLineH) else 0
        }
        // No caption (two screens): a narrow box grows the card into its room; a regular one keeps the usual card, centred.
        val noCaption = captionHidden()
        val place = when {
            noCaption && narrowCarouselBox(bodyW, area) -> gameCarouselPlace(area, bodyW, cardAspect, 0f, 0f)
            // A tablet (no caption at all): the card a little larger, not to the box.
            noCaption && LocalGameCaption.current?.hidden == true -> captionlessCarouselPlace(area, bodyW, cardAspect, TABLET_CAROUSEL_GROW)
            noCaption || captionEmpty() -> gameCarouselPlace(area, bodyW, cardAspect, captionH, captionH).let { p ->
                val top = (area - p.g.itemH) / 2
                p.copy(selTop = top, captionTop = top + p.g.itemH + CAPTION_GAP, captionH = 0f, perGame = false)
            }
            // A hidden name leaves the reserve taller than any caption drawn: the block centres on the one drawn.
            else -> gameCarouselPlace(area, bodyW, cardAspect, captionH + gameSynopsisH(synopsisLines, synopsisLineH), captionH)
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

        Box(Modifier.fillMaxSize().rowEdgeFade(screenFrame())) {
            // The band, with its cards and the swipe over them, follows the caption the selection draws as it glides.
            NxRow(count, selectedIndex, pos, g, bandTop, bandH, onSelect, onOpen, onLongPress, litSelection = rowFocused, reach = reach, bandShift = shift) { i, isLit, at, taps ->
                CarouselItem(tiles[i], i, isLit, at, g, nbTop, bandTop, selTop, taps, hasLongPress, reach, place, override = itemOverride?.invoke(i))
            }
        }

        val captionTop = remember(place, shift) { { place.captionTop + shift() } }
        if (!noCaption) RowCaption(
            captionTitle, captionInfo, glide, nameStyle, 1, infoStyle, inset, avail, availPx,
            captionTop, 0f, colors.accent,   // the selected game's name in the accent, as Home's cards
            captionBadge = captionBadge, synopsisLines = synopsisLines,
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
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>, captionBadge: () -> String?, layoutKey: Any?, cardAspect: Float?,
    area: Float, bodyW: Float, nameSize: TextUnit, infoSize: TextUnit, nameH: Float, rowH: Float, maxWidthPx: Int,
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
    rowFocused: () -> Boolean = { true },
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val nameStyle = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nameSize, textAlign = TextAlign.Start)
    val infoStyle = TextStyle(fontFamily = font, fontSize = infoSize, textAlign = TextAlign.Start)
    val inset = nxPageInset()
    val overH = captionOverRoom(rowH)
    val peek = LocalLeftCarouselPeek.current
    val place = remember(area, bodyW, cardAspect, peek, inset.start, inset.end, nameH, rowH, overH) {
        leftCarouselPlace(area, bodyW, cardAspect, inset.start.value, nameH, rowH, inset.end.value, if (cardAspect == 1f) LEFT_SQUARE_SHARE else 1f, overH = overH, peek = peek)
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

    Box(Modifier.fillMaxSize().leftRowEdgeFades(place, screenFrame(), { place.moreBefore(pos.value, count) }) { place.moreAfter(pos.value, count) }) {
        NxRow(count, selectedIndex, pos, g, place.selTop, place.selH, onSelect, onOpen, onLongPress, litSelection = rowFocused, reach = reach) { i, isLit, at, taps ->
            CarouselItem(tiles[i], i, isLit, at, g, place.selTop, place.selTop, selTop, taps, hasLongPress, reach, left = place, override = itemOverride?.invoke(i))
        }
    }

    // Beside the card the caption sits on the side cards, so it ends at its place; under the row it starts at its place.
    val captionAt = remember(place) { { if (place.under) place.captionTop else place.captionBottom } }
    RowCaption(
        captionTitle, { leftCaptionLine(captionInfo()) }, glide, nameStyle, place.nameLines, infoStyle, captionInset, avail, availPx,
        captionAt, 0f, colors.accent,
        captionBadge = captionBadge, alignStart = true, bottomAnchored = !place.under,
    )
}

/**
 * A left-anchored Carousel's cues that more games lie off the screen: while [before] (or [after]) says so, the side
 * cards (from [place]'s row top to its bottom) fade to nothing over [NX_SCROLL_FADE] at the left (or right) edge.
 */
internal fun Modifier.leftRowEdgeFades(place: LeftCarouselPlace, edge: Dp, before: () -> Boolean, after: () -> Boolean): Modifier =
    // Inside the screen's edge margins, as [rowEdgeFade]'s.
    nxEdgeFades(vertical = false, start = before, end = after, inset = edge, cross = { place.rowTop.dp.toPx()..place.selBottom.dp.toPx() })

/**
 * A game list Carousel's sides: the row fades to nothing over [NX_SCROLL_FADE] inside the screen's [edge] margins
 * ([com.nxredux.mobile.ui.menuEdge], solid black: [com.nxredux.mobile.ui.ScreenEdges]), nothing drawn in them.
 */
internal fun Modifier.rowEdgeFade(edge: Dp = 0.dp): Modifier = nxEdgeFades(vertical = false, start = ALWAYS, end = ALWAYS, inset = edge)

/** A Carousel's sides fade whatever lies beyond: its neighbours always run past both edges. */
private val ALWAYS = { true }

@Composable
private fun BoxScope.CarouselItem(
    tile: GridTile, i: Int, lit: Boolean, at: () -> Float, g: RowGeometry, nbTop: Float, bandTop: Float, selTop: () -> Float,
    taps: ItemTaps, hasLongPress: Boolean, reach: Float = ROW_REACH,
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
                // Each side card has its own top ([GameCarouselPlace.cardTop]).
                translationY = ((levelled?.cardTop(abs(i - at())) ?: rowItemTop(nbTop, selTop(), i - at())) - bandTop).dp.toPx()
                scaleX = r.scale
                scaleY = r.scale
                alpha = if (r.visible) r.alpha.coerceIn(0f, 1f) else 0f
            }
            // The items round the target are composed too: during a slide an item rowItem hides must not take a touch.
            .shownItemTaps(i, taps, hasLongPress) { left?.visible(i - shownAt()) ?: rowItem(RowStyle.CAROUSEL, i - shownAt(), geometry, reach).visible },
    ) {
        if (override != null) override()
        else NxMenuTile(tile, lit = lit, modifier = Modifier.fillMaxSize())
        // A neighbour's black layer, on the tile's own rounded shape (a card Home draws itself is a tile, not a Carousel
        // card): the greyscale dims a game's picture already, a card Home draws itself still takes the dim layer.
        if (tile !is GridTile.Game) Box(
            Modifier.fillMaxSize().clip(if (override != null) NX_TILE_SHAPE else RoundedCornerShape(NX_CARD_CORNER.dp))
                .graphicsLayer { alpha = left?.dim(i - at()) ?: rowItem(RowStyle.CAROUSEL, i - at(), g, reach).dim }
                .background(colors.background),
        )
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
 * console; null, none).
 */
class GameCaption(
    val over: (() -> String?)?,
    // The selected game's synopsis: a vertical stack's caption ([StackCaption]) and a horizontal one ([gameSynopsisLines])
    // show it where they have room; null, none.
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
    // Home's: why the selected game is there, which a vertical stack's caption says beside the console ([StackCaption]).
    val reason: (() -> String?)? = null,
    // [over] short enough for the narrow column beside a small screen's wide card ([StackCaption]); null, [over] itself.
    val overShort: (() -> String?)? = null,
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

/**
 * Whether a caption keeps the console line over its name ([GameCaption.over], null where the settings hide it): while
 * the caption has a name and the row a console (Home's cards have none).
 */
internal fun captionOverReserved(caption: GameCaption?, title: String?): Boolean = title != null && caption?.over?.invoke() != null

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
internal fun CaptionOverLine(text: String, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = 1) {
    Text(text, color = LocalNxColors.current.hint, maxLines = maxLines, overflow = TextOverflow.Ellipsis, style = style.copy(fontWeight = FontWeight.SemiBold), modifier = modifier)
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

/**
 * The small screen's info line from the page title's [line]: the first genre only, the release year without its
 * publisher, the achievement count without the next goal, Home's reason without its time, so it fits beside the cover;
 * play time as it is.
 */
internal fun leftCaptionLine(line: List<InfoLine>): List<InfoLine> = line.mapNotNull { l ->
    when (l.kind) {
        InfoKind.GENRE -> genreParts(l.text).firstOrNull()?.let { InfoLine(InfoKind.GENRE, it) }
        InfoKind.RELEASE -> l.text.split(INFO_SEPARATOR).first().trim().takeIf { it.length == 4 && it.all(Char::isDigit) }?.let { InfoLine(InfoKind.RELEASE, it) }
        InfoKind.NEXT -> null
        InfoKind.COUNT -> l.takeIf { it === line.first { first -> first.kind == InfoKind.COUNT } }
        else -> l
    }
}
