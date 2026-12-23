package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.components.NX_SCROLL_FADE
import com.nxredux.mobile.ui.isStat
import kotlin.math.max
import kotlin.math.min

/**
 * The least free room, dp, a game list Carousel's block (the selected card and its caption) keeps over and under it in
 * its box. The card keeps its usual size and extra info rows are added only while this holds, so a handheld-sized
 * screen (a phone held sideways) stays at the title's one line, which its room would otherwise crowd, and a taller one
 * gets more rows; where even one row breaks it the card shrinks. It sits between a phone's one-row room (31 dp a side)
 * and its two-row room (21 dp).
 */
internal const val CAROUSEL_BLOCK_MARGIN = 24f

/**
 * The block's drop below the box's centre, dp: the title's words sit low in their row and the tab words high in theirs,
 * so a centred block looks high; this evens the gaps the eye sees.
 */
internal const val CAROUSEL_BLOCK_DROP = 7f

/** The most info rows a game list caption reserves room for: the stats or the genre, the release, the play time. */
internal const val GAME_CAPTION_MAX_ROWS = 3

/**
 * Where a side card's centre sits below the selected card's centre, as a share of the selected card's height: the
 * cards read as standing on a line a little under the middle, so a smaller card ends higher.
 */
internal const val CAROUSEL_SIDE_DROP = 0.075f

/**
 * The most lines a game list's horizontal caption keeps for the selected game's synopsis (fewer than the vertical
 * caption's 10: it sits under the card, across the page); the fewest it keeps room for, else none.
 */
internal const val CAPTION_SYNOPSIS_MAX = 5
internal const val CAPTION_SYNOPSIS_MIN = 3
/** Before a caption's synopsis and after it (before the trophies and play time), dp. */
internal const val CAPTION_SYNOPSIS_GAP = 14f

/**
 * The synopsis lines ([lineH] dp each) a game list's horizontal caption keeps room for in a box [areaDp] tall and
 * [bodyW] wide, its cards [cardAspect], under a caption reserve [captionH]: from the box alone, so no game moves the
 * card. What the usual card ([carouselRowPlace] with a one-row caption, [usualCaptionH]) leaves after the reserve, the
 * synopsis' two gaps and [CAROUSEL_BLOCK_MARGIN] over and under the block, [CAPTION_SYNOPSIS_MAX] at most; 0 under
 * [CAPTION_SYNOPSIS_MIN], so a handheld-sized box keeps none.
 */
internal fun gameSynopsisLines(areaDp: Float, bodyW: Float, cardAspect: Float?, captionH: Float, usualCaptionH: Float, lineH: Float): Int {
    if (lineH <= 0f) return 0
    val usual = carouselRowPlace(areaDp, CAPTION_GAP + usualCaptionH, bodyW, cardAspect = cardAspect).g.itemH
    val free = areaDp - usual - CAPTION_GAP - captionH - 2 * (CAROUSEL_BLOCK_MARGIN + CAROUSEL_BLOCK_DROP) - 2 * CAPTION_SYNOPSIS_GAP
    val n = min(CAPTION_SYNOPSIS_MAX, kotlin.math.floor(free / lineH).toInt())
    return if (n >= CAPTION_SYNOPSIS_MIN) n else 0
}

/** The room [lines] synopsis lines ([lineH] dp each) add to a caption reserve, its two gaps included; 0 for none. */
internal fun gameSynopsisH(lines: Int, lineH: Float): Float = if (lines <= 0) 0f else 2 * CAPTION_SYNOPSIS_GAP + lines * lineH

/** A game list caption's reserve, dp: its name's one line ([nameH]) and [rows] info rows ([rowH]), [STACK_CAPTION_GAP] before each. */
internal fun gameCaptionH(nameH: Float, rowH: Float, rows: Int): Float = nameH + rows * (STACK_CAPTION_GAP.value + rowH)

/**
 * A game list Carousel's row in its box: the geometry [g], the selected card's [selTop] and the caption's top
 * [captionTop], dp from the box's top, for a caption as tall as its reserve [captionH]. [perGame]: the reserve holds
 * more than one info row, which not every game fills, so the row moves with the caption drawn ([shift]).
 */
internal data class GameCarouselPlace(
    val g: RowGeometry, val selTop: Float, val captionTop: Float, val captionH: Float = 0f, val perGame: Boolean = false,
) {
    /**
     * How far, dp, the whole row (cards and caption) sits under its place for a caption [drawnH] tall, so the block
     * centres on what the selected game draws and its gaps over and under look even: half what the drawn caption falls
     * short of the reserve. None for a one-row reserve (every game draws its one line) or before a caption is measured.
     */
    fun shift(drawnH: Float): Float = if (!perGame || drawnH <= 0f) 0f else (captionH - drawnH) / 2

    /**
     * The top of the card [d] steps (≥ 0) from the selection (its box scaled about its centre by [RowGeometry.sideScale]):
     * centred [CAROUSEL_SIDE_DROP] of the selected card's height under the selected card's centre, or higher where that
     * would put its bottom under the selected card's, so a side card never reaches the caption. Continuous in [d], so a
     * sliding card glides.
     */
    fun cardTop(d: Float): Float = carouselSideTop(selTop, g.itemH, g.sideScale(d))
}

/**
 * The top of an [itemH] tall box scaled about its centre by [scale] in a row whose selection's top is [selTop]: centred
 * [CAROUSEL_SIDE_DROP] of [itemH] under the selection's centre, or higher where that would put its bottom under the
 * selection's.
 */
internal fun carouselSideTop(selTop: Float, itemH: Float, scale: Float): Float {
    val centre = minOf(selTop + itemH * (0.5f + CAROUSEL_SIDE_DROP), selTop + itemH - itemH * scale / 2)
    return centre - itemH / 2
}

/**
 * A game list Carousel in a box [areaDp] tall and [bodyW] wide, its cards [cardAspect] ([carouselCardAspect]), with a
 * caption reserve [captionH] ([gameCaptionH]) under it. The block, the selected card with the caption [CAPTION_GAP]
 * under it, is centred in the box ([GameCarouselPlace.cardTop] places the side cards; [GameCarouselPlace.shift] moves it
 * to the caption a game draws). The card is the row's usual
 * size ([carouselRowPlace]) for a caption of [usualCaptionH] (one info row, so the size does not change with the rows)
 * unless the block would leave less than [CAROUSEL_BLOCK_MARGIN] over or under it; then the whole row (cards, gaps)
 * shrinks just enough.
 */
internal fun gameCarouselPlace(
    areaDp: Float, bodyW: Float, cardAspect: Float?, captionH: Float, usualCaptionH: Float = captionH, maxGrow: Float = Float.MAX_VALUE,
): GameCarouselPlace {
    if (captionH <= 0f && usualCaptionH <= 0f) return captionlessCarouselPlace(areaDp, bodyW, cardAspect, maxGrow)
    val base = carouselRowPlace(areaDp, CAPTION_GAP + usualCaptionH, bodyW, cardAspect = cardAspect).g
    // The drop takes from the margin under the block: kept on both sides, so neither falls under the margin.
    val hMax = areaDp - 2 * (CAROUSEL_BLOCK_MARGIN + CAROUSEL_BLOCK_DROP) - CAPTION_GAP - captionH
    val g = if (base.itemH > hMax) base.scaledBy((hMax / base.itemH).coerceAtLeast(0f)) else base
    val selTop = (areaDp - g.itemH - CAPTION_GAP - captionH) / 2 + CAROUSEL_BLOCK_DROP
    return GameCarouselPlace(g, selTop, selTop + g.itemH + CAPTION_GAP, captionH, captionH > usualCaptionH + 0.01f)
}

/** How much a tablet's captionless Carousel grows its card ([captionlessCarouselPlace]): a little, not to the box. */
internal const val TABLET_CAROUSEL_GROW = 1.25f

/**
 * A game list Carousel with no caption (on two screens, [captionHidden]): the usual card ([carouselRowPlace]) grown, the
 * row with it, into the room a caption would take, as far as [CAROUSEL_TILE_MAX_SHARE] of [bodyW] wide (so neighbours
 * still show) and [CAROUSEL_BLOCK_MARGIN] clear of the box's top and bottom, [maxGrow] times at most (a tablet's
 * [TABLET_CAROUSEL_GROW]), centred in the box; never smaller.
 */
internal fun captionlessCarouselPlace(areaDp: Float, bodyW: Float, cardAspect: Float?, maxGrow: Float = Float.MAX_VALUE): GameCarouselPlace {
    val base = carouselRowPlace(areaDp, 0f, bodyW, cardAspect = cardAspect).g
    if (base.itemW <= 0f || base.itemH <= 0f) return GameCarouselPlace(base, 0f, 0f)
    val grow = minOf(CAROUSEL_TILE_MAX_SHARE * bodyW / base.itemW, (areaDp - 2 * CAROUSEL_BLOCK_MARGIN) / base.itemH, maxGrow)
    val g = if (grow > 1f) base.scaledBy(grow) else base
    val selTop = (areaDp - g.itemH) / 2
    return GameCarouselPlace(g, selTop, selTop + g.itemH + CAPTION_GAP)
}

/**
 * How many info rows a game list caption keeps on a screen ([gameCaptionRows]), from its box alone, so no game and no
 * setting changes it: the most, up to [GAME_CAPTION_MAX_ROWS], with which the usual card ([gameCarouselPlace]) still
 * leaves [CAROUSEL_BLOCK_MARGIN] over and under the centred block; else one, the page title's line.
 */
internal fun gameCaptionRowCount(areaDp: Float, bodyW: Float, cardAspect: Float?, nameH: Float, rowH: Float): Int {
    val usual = carouselRowPlace(areaDp, CAPTION_GAP + gameCaptionH(nameH, rowH, 1), bodyW, cardAspect = cardAspect).g.itemH
    for (rows in GAME_CAPTION_MAX_ROWS downTo 2) {
        if ((areaDp - usual - CAPTION_GAP - gameCaptionH(nameH, rowH, rows)) / 2 >= CAROUSEL_BLOCK_MARGIN + CAROUSEL_BLOCK_DROP - 0.01f) return rows
    }
    return 1
}

/**
 * A game list caption's info rows, at most [max] ([gameCaptionRowCount]): its full [rows] ([stackCaptionRows]) where
 * they fit; else the release, then the genre, go first, the play time and the achievements stay, and the rows sharing a
 * kind with [line] (the page title's line, [com.nxredux.mobile.ui.gameListHeaderLine]) stay last. At one row, [line]
 * itself. Kept rows keep their order. No rows (every Info element off: [line] empty too) or no [line]: what there is.
 */
internal fun gameCaptionRows(rows: List<List<InfoLine>>, line: List<InfoLine>, max: Int): List<List<InfoLine>> {
    if (max <= 0) return emptyList()
    if (line.isNotEmpty() && (max == 1 || rows.isEmpty())) return listOf(line)
    if (rows.size <= max) return rows
    val lineKinds = line.map { it.kind }.toSet()
    fun rank(row: List<InfoLine>) = when {
        row.any { it.kind in lineKinds } -> 0
        row.any { it.isStat } -> 1
        row.any { it.kind == InfoKind.GENRE } -> 2
        else -> 3
    }
    val keep = rows.indices.sortedBy { rank(rows[it]) }.take(max).toSet()
    return rows.filterIndexed { i, _ -> i in keep }
}

/** The most steps a Carousel lays out ([carouselReach]), whatever the width. */
private const val CAROUSEL_MAX_REACH = 24

/**
 * How far a game list Carousel [g] lays out its neighbours, in steps ([rowItem]'s reach), on a body [halfW] × 2 wide:
 * one past the first neighbour whose near edge is past the screen's edge at rest, so the row runs to both edges and an
 * item only fades or appears off the screen; never under [ROW_REACH].
 */
internal fun carouselReach(g: RowGeometry, halfW: Float): Float {
    var n = 1
    while (n < CAROUSEL_MAX_REACH && g.restDx(n.toFloat()) - g.itemW * g.sideScale(n.toFloat()) / 2 < halfW) n++
    return max(ROW_REACH, n + 1f)
}

/**
 * Below this box height, dp, a game list's horizontal Carousel anchors the selected card at the left
 * ([leftCarouselPlace]): a centred card with its caption under it leaves such a short box a card too small to read
 * (a 427 × 320 dp screen's box is about 240 dp), while a phone held sideways (about 290 dp and up), the Nova and
 * every larger screen keep the centred row.
 */
internal const val CAROUSEL_LEFT_BOX_MAX = 260f

/** A left-anchored Carousel's side cards, of the selected card's height (the same shape), all one size. */
internal const val LEFT_SIDE_SCALE = 0.65f
/** The side cards' smallest share of the selected card's height before the caption's info row is dropped instead. */
internal const val LEFT_SIDE_MIN = 0.55f
/** The left-anchored caption's name lines. */
internal const val LEFT_NAME_LINES = 2
/** dp between a left-anchored Carousel's side cards. */
internal const val LEFT_SIDE_GAP = 12f
/** dp from the selected card to the first side card, where the caption starts too, so the two line up. */
internal const val LEFT_FIRST_GAP = 16f
/**
 * dp the selected card keeps over and under it in the box, which runs from under the tab words to the bottom row
 * ([carouselBox]): centred there, the card is as far from the tab words as from the hints.
 */
internal const val LEFT_CARD_MARGIN = 12.5f
/** dp the caption starts under the selected card's top, so the name's letters line up with the card's edge. */
internal const val LEFT_CAPTION_DROP = 6f
/**
 * dp from the caption's last line box to the side cards: with the space under that line's letters, the details' words
 * sit as far above the side cards as the title's words above the selected card.
 */
internal const val LEFT_CAPTION_ROW_GAP = 13.5f
/**
 * Under the row ([LeftCarouselPlace.under]), dp from the selected card's bottom to the name's line box: with the room
 * over the name's letters, the card-to-name gap the eye sees matches the title-to-card one.
 */
internal const val LEFT_UNDER_NAME_GAP = 10.5f
/**
 * Under the row, dp from the info row's line box to the box's bottom: with the room under its words and over the tab
 * words, the gap the eye sees matches the title-to-card one.
 */
internal const val LEFT_UNDER_BOTTOM = 3f
/**
 * Under the row, the selected card's share of the height that would fill the box with the three gaps at the page's
 * rhythm: a little smaller, so the block breathes, the room it frees spread over the three gaps alike.
 */
internal const val LEFT_WIDE_CARD_SHARE = 0.85f
/**
 * A cut-out's selected place beside its caption, of the height a card's would get: a 3D box reads larger than a card of
 * its height, so a smaller one gives the caption, the side items and the gaps more room.
 */
internal const val LEFT_CUTOUT_SHARE = 0.88f

/**
 * A Mix's side items' least share on a small screen: a Mix is wider than a card of its height, so at [LEFT_SIDE_MIN] its
 * caption would go under the row; a little smaller keeps it beside the Mix, over them, as a Square card's is.
 */
internal const val LEFT_MIX_SIDE_MIN = 0.47f

/** A square card's share on a small screen: at full size it fills the half width and crowds its caption and side cards. */
internal const val LEFT_SQUARE_SHARE = 0.92f
/** The selected card is at most this share of the body's width, so a Landscape card leaves its caption room. */
internal const val LEFT_CARD_MAX_SHARE = 0.5f
/**
 * The least dp of the side card the body's right edge cuts that shows, and that the edge hides: the edge's scroll fade
 * and a little more, so the fade lies over part of a card that reads as the next game, never over a gap or a sliver.
 */
internal val LEFT_PEEK: Float get() = NX_SCROLL_FADE.value + 8f

/**
 * Whether a game list Carousel in a box [areaDp] tall is left-anchored ([CAROUSEL_LEFT_BOX_MAX]), the box read less its
 * [slack] ([homeCarouselBoxSlack]) so the layout doesn't switch as the chrome around it comes and goes.
 */
internal fun carouselLeftAnchored(areaDp: Float, slack: Float = 0f): Boolean = areaDp - slack < CAROUSEL_LEFT_BOX_MAX

/**
 * A left-anchored game list Carousel's places, dp in its box: the selected card [selW] × [selH] at ([left], [selTop]),
 * the side cards [side] of its size running to the right with their bottoms on its bottom, the caption from
 * ([captionLeft], [captionTop]) above them with up to [nameLines] name lines and [captionRows] info rows (0 or 1), the body
 * [bodyW] wide; [under], a wide card's: the caption from [captionTop] down, under the row at its left. The previous game
 * sits as a side card [LEFT_SIDE_GAP] left of the selected card, in the page inset and cut by the body's left edge, so
 * the row reads as balanced with the cut card on the right.
 * An item [d] steps from the selection (index − position, any sign) moves linearly between the places, so a slide glides.
 */
internal data class LeftCarouselPlace(
    val left: Float, val selTop: Float, val selW: Float, val selH: Float, val side: Float,
    val captionLeft: Float, val captionTop: Float, val captionRows: Int, val bodyW: Float, val nameLines: Int = 1,
    val under: Boolean = false,   // the caption under the row, from [captionTop] down, instead of beside the card
    val roomW: Float = selW,   // the most a cut-out ([cutOutSize]) may be wide in the selected place
) {
    val selBottom: Float get() = selTop + selH
    /** The side cards' top. */
    val rowTop: Float get() = selBottom - selH * side

    /** Where the caption ends: it sits on the side cards, so a one-line name leaves the gap above them unchanged. */
    val captionBottom: Float get() = rowTop - LEFT_CAPTION_ROW_GAP

    fun scale(d: Float): Float = 1f + (side - 1f) * min(kotlin.math.abs(d), 1f)

    /** A side card plus its gap: one step between the side places on either side. */
    private val sideStep: Float get() = selW * side + LEFT_SIDE_GAP

    fun itemLeft(d: Float): Float = when {
        d <= 0f -> left + d * sideStep
        d <= 1f -> left + d * (selW + LEFT_FIRST_GAP)
        else -> left + selW + LEFT_FIRST_GAP + (d - 1f) * sideStep
    }

    fun itemTop(d: Float): Float = selBottom - selH * scale(d)

    fun visible(d: Float): Boolean = itemLeft(d) + selW * scale(d) > 0f && itemLeft(d) < bodyW

    fun alpha(d: Float): Float = if (visible(d)) 1f else 0f

    /** The black layer over an item: none on the selection, the side cards' one darkness on all of them. */
    fun dim(d: Float): Float = 0.6f * min(kotlin.math.abs(d), 1f)

    /** Steps out an item can show: one past the first whose left edge is past the body's right edge. */
    val reach: Float get() {
        var n = 1
        while (n < CAROUSEL_MAX_REACH && itemLeft(n.toFloat()) < bodyW) n++
        return max(ROW_REACH, n + 1f)
    }

    /**
     * Whether the last of [count] games runs past the body's right edge with the row at [at] (the shown position):
     * the side cards then fade out over [NX_SCROLL_FADE] there, the app's cue that more follow.
     */
    fun moreAfter(at: Float, count: Int): Boolean = count > 0 && itemLeft(count - 1 - at) + selW * scale(count - 1 - at) > bodyW

    /** Whether a game before the selection runs past the body's left edge with the row at [at]: the left edge fades then. */
    fun moreBefore(at: Float, count: Int): Boolean = count > 0 && itemLeft(-at) < 0f

    /** The row as a [RowGeometry] for a finger's drag: the selected card's size, a side card and the gap per step. */
    fun swipeGeometry(): RowGeometry = RowGeometry(itemW = selW, itemH = selH, scale = side, gap = LEFT_SIDE_GAP, top = selTop)

    /**
     * A cut-out of [aspect] (width over height) at full size, (w, h) dp: the selected card's height, as wide as its shape
     * makes it up to [roomW]; a wider one is that wide and shorter. Sized to its drawn picture, the box has no empty
     * sides, so the row's gaps are between the edges the eye sees.
     */
    fun cutOutSize(aspect: Float): Pair<Float, Float> = cardInRoom(roomW, selH, aspect)

    /** Where the caption starts beside a selected cut-out [selW] wide: [LEFT_FIRST_GAP] past its drawn edge. */
    fun cutOutCaptionLeft(selW: Float): Float = if (under) captionLeft else left + selW + LEFT_FIRST_GAP

    /** The left edge of cut-out [i] with the selection resting on [k], each [widths] wide at full size. */
    private fun cutOutRestLeft(k: Int, i: Int, widths: FloatArray): Float {
        var x = left
        if (i > k) {
            x += widths[k] + LEFT_FIRST_GAP
            for (j in k + 1 until i) x += widths[j] * side + LEFT_SIDE_GAP
        } else for (j in k - 1 downTo i) x -= widths[j] * side + LEFT_SIDE_GAP
        return x
    }

    /**
     * The left edge of cut-out [i] with the row at [pos], each [widths] wide at full size ([cutOutSize]): at rest the
     * selection at [left], the next [LEFT_FIRST_GAP] past its drawn edge, the rest [LEFT_SIDE_GAP] apart at the side
     * scale; between two rests each edge moves linearly, so a slide glides. Equal widths: [itemLeft] exactly.
     */
    fun cutOutLeft(i: Int, pos: Float, widths: FloatArray): Float {
        val n = widths.size
        if (n <= 1 || i !in 0 until n) return itemLeft(i - pos)
        val k0 = kotlin.math.floor(pos).toInt().coerceIn(0, n - 2)
        val f = pos - k0
        return (1 - f) * cutOutRestLeft(k0, i, widths) + f * cutOutRestLeft(k0 + 1, i, widths)
    }

    /** The top of a cut-out [h] tall at full size [d] steps from the selection: its bottom on the selected one's. */
    fun cutOutTop(d: Float, h: Float): Float = selBottom - h * scale(d)

    fun cutOutVisible(i: Int, pos: Float, widths: FloatArray): Boolean {
        val l = cutOutLeft(i, pos, widths)
        return l + widths.getOrElse(i) { selW } * scale(i - pos) > 0f && l < bodyW
    }

    /** [moreAfter] for cut-outs [widths] wide. */
    fun cutOutMoreAfter(at: Float, widths: FloatArray): Boolean {
        val last = widths.size - 1
        return last >= 0 && cutOutLeft(last, at, widths) + widths[last] * scale(last - at) > bodyW
    }

    /** [moreBefore] for cut-outs [widths] wide. */
    fun cutOutMoreBefore(at: Float, widths: FloatArray): Boolean = widths.isNotEmpty() && cutOutLeft(0, at, widths) < 0f

    /** [reach] for cut-outs no narrower than [narrowest] at full size. */
    fun cutOutReach(narrowest: Float): Float = copy(selW = min(selW, narrowest)).reach
}

/**
 * A left-anchored game list Carousel ([carouselLeftAnchored]) in a box [areaDp] tall and [bodyW] wide, its cards
 * [cardAspect] (null: the wide card), the page insets [insetStart] and [insetEnd], the caption's name line [nameH] and
 * info row [rowH]. The selected card is as tall as the box less [LEFT_CARD_MARGIN] over and under it, never wider than
 * [LEFT_CARD_MAX_SHARE] of the body, centred in the box. The caption needs its room above the side cards, the name and
 * the info row; where the info row doesn't fit there, the caption goes under the row instead ([leftUnderPlace]). The
 * side cards shrink too so the right edge cuts one ([leftSidePeekScale]), the next game showing under the edge's fade.
 */
internal fun leftCarouselPlace(
    areaDp: Float, bodyW: Float, cardAspect: Float?, insetStart: Float, nameH: Float, rowH: Float, insetEnd: Float = insetStart,
    share: Float = 1f,   // of the size the card would get beside its caption ([LEFT_CUTOUT_SHARE], [LEFT_SQUARE_SHARE]), the rest split over and under
    sideMin: Float = LEFT_SIDE_MIN,   // the side items' least share before the caption goes under the row ([LEFT_MIX_SIDE_MIN])
    overH: Float = 0f,   // room for the line over the name ([LocalGameCaption]), dp: the side cards shrink for it
): LeftCarouselPlace {
    val aspect = cardAspect ?: (340f / 240f)
    val (w, h) = cardInRoom(LEFT_CARD_MAX_SHARE * bodyW * share, (areaDp - 2 * LEFT_CARD_MARGIN).coerceAtLeast(0f) * share, aspect)
    val top = (areaDp - h) / 2
    // The caption's room above the side cards, most wanted first: two name lines and the info row, two name lines, one
    // name line and the info row, one name line; the first whose side cards stay at least [LEFT_SIDE_MIN] of the
    // selected card wins.
    fun need(lines: Int, info: Int) = LEFT_CAPTION_DROP + lines * nameH + LEFT_CAPTION_ROW_GAP + info * (STACK_CAPTION_GAP.value + rowH)
    fun sideFor(n: Float) = if (h <= 0f) LEFT_SIDE_SCALE else minOf(LEFT_SIDE_SCALE, 1f - n / h)
    val choice = listOf(LEFT_NAME_LINES to 1, LEFT_NAME_LINES to 0, 1 to 1, 1 to 0).firstOrNull { (l, i) -> sideFor(need(l, i)) >= sideMin }
    // No room beside the card for the info row: the card is too wide for a caption there, so it goes under the row.
    if (choice == null || choice.second == 0) return leftUnderPlace(areaDp, bodyW, aspect, insetStart, insetEnd, nameH + overH, rowH)
    val (lines, rows) = choice
    val captionLeft = insetStart + w + LEFT_FIRST_GAP
    val side = leftSidePeekScale(sideFor(need(lines, rows) + overH).coerceAtLeast(0f), w, bodyW - captionLeft, sideMin)
    return LeftCarouselPlace(
        insetStart, top, w, h, side, captionLeft, top + LEFT_CAPTION_DROP, rows, bodyW, lines, roomW = LEFT_CARD_MAX_SHARE * bodyW,
    )
}

/**
 * [leftCarouselPlace] for a wide card: the selected card at the page inset, under it the caption (one name line and a
 * kept info row, so the card never moves from game to game). The card fills the box with title-to-card, card-to-name
 * and info-to-tabs at the page's rhythm, then shrinks to [LEFT_WIDE_CARD_SHARE] of that (never wider than the body
 * less both insets), the freed room shared by the three gaps alike.
 */
private fun leftUnderPlace(
    areaDp: Float, bodyW: Float, aspect: Float, insetStart: Float, insetEnd: Float, nameH: Float, rowH: Float,
): LeftCarouselPlace {
    val top = LEFT_CARD_MARGIN
    val caption = LEFT_UNDER_NAME_GAP + nameH + STACK_CAPTION_GAP.value + rowH
    val fit = (areaDp - top - caption - LEFT_UNDER_BOTTOM).coerceAtLeast(0f)
    val roomW = (bodyW - insetStart - insetEnd).coerceAtLeast(0f)
    // Never wider than a Landscape card here: a wide logo filling the width would outweigh its caption.
    val cardW = cardInRoom(roomW, fit * LEFT_WIDE_CARD_SHARE, carouselCardAspect(CarouselArt.LANDSCAPE)).first
    val (w, h) = cardInRoom(cardW, fit * LEFT_WIDE_CARD_SHARE, aspect)
    val spare = (fit - h) / 3
    val selTop = top + spare
    val side = leftSidePeekScale(LEFT_SIDE_SCALE, w, bodyW - (insetStart + w + LEFT_FIRST_GAP))
    return LeftCarouselPlace(
        insetStart, selTop, w, h, side, insetStart, selTop + h + spare + LEFT_UNDER_NAME_GAP, 1, bodyW, 1, under = true, roomW = cardW,
    )
}

/**
 * The side cards' share of a [selW] wide selected card: the largest from [cap] down to [min] at which the
 * body's right edge, [room] past the first side card's left, cuts a side card with [LEFT_PEEK] of it or more both showing
 * and hidden; none, [cap].
 */
internal fun leftSidePeekScale(cap: Float, selW: Float, room: Float, min: Float = LEFT_SIDE_MIN): Float {
    var s = cap
    while (s >= min - 1e-4f) {
        val w = selW * s
        val shown = room % (w + LEFT_SIDE_GAP)
        if (shown >= LEFT_PEEK && shown <= w - LEFT_PEEK) return s
        s -= 0.005f
    }
    return cap
}
