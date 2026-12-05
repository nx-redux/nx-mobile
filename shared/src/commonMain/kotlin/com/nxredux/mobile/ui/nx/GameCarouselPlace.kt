package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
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

/** The most info rows a game list caption reserves room for: the stats or the genre, the release, the play time. */
internal const val GAME_CAPTION_MAX_ROWS = 3

/**
 * Where a side card's centre sits below the selected card's centre, as a share of the selected card's height: the
 * cards read as standing on a line a little under the middle, so a smaller card ends higher.
 */
internal const val CAROUSEL_SIDE_DROP = 0.075f

/** A game list caption's reserve, dp: its name's one line ([nameH]) and [rows] info rows ([rowH]), [STACK_CAPTION_GAP] before each. */
internal fun gameCaptionH(nameH: Float, rowH: Float, rows: Int): Float = nameH + rows * (STACK_CAPTION_GAP.value + rowH)

/**
 * A game list Carousel's row in its box: the geometry [g], the selected card's [selTop] and the caption's top
 * [captionTop], dp from the box's top.
 */
internal data class GameCarouselPlace(val g: RowGeometry, val selTop: Float, val captionTop: Float) {
    /**
     * The top of the card [d] steps (≥ 0) from the selection (its box scaled about its centre by [RowGeometry.sideScale]):
     * centred [CAROUSEL_SIDE_DROP] of the selected card's height under the selected card's centre, or higher where that
     * would put its bottom under the selected card's, so a side card never reaches the caption. Continuous in [d], so a
     * sliding card glides.
     */
    fun cardTop(d: Float): Float {
        val h = g.itemH * g.sideScale(d)
        val centre = minOf(selTop + g.itemH * (0.5f + CAROUSEL_SIDE_DROP), selTop + g.itemH - h / 2)
        return centre - g.itemH / 2
    }
}

/**
 * A game list Carousel in a box [areaDp] tall and [bodyW] wide, its cards [cardAspect] ([carouselCardAspect]), with a
 * caption reserve [captionH] ([gameCaptionH]) under it. The block, the selected card with the caption [CAPTION_GAP]
 * under it, is centred in the box ([GameCarouselPlace.cardTop] places the side cards). The card is the row's usual
 * size ([carouselRowPlace]) for a caption of [usualCaptionH] (one info row, so the size does not change with the rows)
 * unless the block would leave less than [CAROUSEL_BLOCK_MARGIN] over or under it; then the whole row (cards, gaps)
 * shrinks just enough.
 */
internal fun gameCarouselPlace(
    areaDp: Float, bodyW: Float, cardAspect: Float?, captionH: Float, usualCaptionH: Float = captionH,
): GameCarouselPlace {
    val base = carouselRowPlace(areaDp, CAPTION_GAP + usualCaptionH, bodyW, cardAspect = cardAspect).g
    val hMax = areaDp - 2 * CAROUSEL_BLOCK_MARGIN - CAPTION_GAP - captionH
    val g = if (base.itemH > hMax) base.scaledBy((hMax / base.itemH).coerceAtLeast(0f)) else base
    val selTop = (areaDp - g.itemH - CAPTION_GAP - captionH) / 2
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
        if ((areaDp - usual - CAPTION_GAP - gameCaptionH(nameH, rowH, rows)) / 2 >= CAROUSEL_BLOCK_MARGIN - 0.01f) return rows
    }
    return 1
}

/**
 * A game list caption's info rows, at most [max] ([gameCaptionRowCount]): its full [rows] ([stackCaptionRows]) where
 * they fit; else the release, then the genre, go first, the play time and the achievements stay, and the rows sharing a
 * kind with [line] (the page title's line, [com.nxredux.mobile.ui.gameListHeaderLine]) stay last. At one row, [line]
 * itself. Kept rows keep their order. No rows (Extra info off: [line] empty too) or no [line]: what there is.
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
