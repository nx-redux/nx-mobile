package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.isStat
import kotlin.math.max
import kotlin.math.min

/** The least room a game list Carousel keeps between its box's top and its selected card, dp (the ring sits in it). */
internal const val CAROUSEL_TOP_BREATH = 12f
/** The least room a game list Carousel keeps between its caption's reserve and its box's bottom (the tab row, the hint bar), dp. */
internal const val CAROUSEL_BOTTOM_BREATH = 12f

/** The most info rows a game list caption reserves room for: the stats or the genre, the release, the play time. */
internal const val GAME_CAPTION_MAX_ROWS = 3

/**
 * The share of its box a game list Carousel's selected card keeps before its caption may take more than one info row
 * ([gameCaptionRowCount]): about a phone held sideways's card, so extra rows never cost a short screen its cards.
 */
internal const val GAME_CARD_MIN_SHARE = 0.6f

/** A game list caption's reserve, dp: its name's one line ([nameH]) and [rows] info rows ([rowH]), [STACK_CAPTION_GAP] before each. */
internal fun gameCaptionH(nameH: Float, rowH: Float, rows: Int): Float = nameH + rows * (STACK_CAPTION_GAP.value + rowH)

/**
 * A game list Carousel's row in its box: the geometry [g], the selected card's [selTop] and the caption's top
 * [captionTop], dp from the box's top.
 */
internal data class GameCarouselPlace(val g: RowGeometry, val selTop: Float, val captionTop: Float) {
    /** The row's bottom line, shared by the selected card and every side card: the caption's gap sits under it. */
    val bottom: Float get() = selTop + g.itemH

    /**
     * The top of the card [d] steps (≥ 0) from the selection, so its bottom (its box scaled about its centre by
     * [sideScale]) stays on [bottom] at rest and while sliding.
     */
    fun cardTop(d: Float): Float = selTop + g.itemH * (1f - g.sideScale(d)) / 2
}

/**
 * A game list Carousel in a box [areaDp] tall and [bodyW] wide, its cards [cardAspect] ([carouselCardAspect]), with a
 * caption reserve [captionH] ([gameCaptionH]) under it. The first neighbours centre on [centreLine] (the screen's
 * centre line, dp from the box's top; unmeasured, the box's) and the selected card is raised half its caption and gap
 * over them, as the two were centred together; every card then ends on the selected card's bottom, which the caption
 * starts [CAPTION_GAP] under. The card is the row's usual size ([carouselRowPlace]) unless that would put the selection
 * within [CAROUSEL_TOP_BREATH] of the top or the caption's reserve within [CAROUSEL_BOTTOM_BREATH] of the bottom; then
 * the whole row (cards, gaps) shrinks just enough.
 */
internal fun gameCarouselPlace(
    areaDp: Float, bodyW: Float, cardAspect: Float?, captionH: Float, centreLine: Float = areaDp / 2,
): GameCarouselPlace {
    val c = centreLine.coerceIn(0f, areaDp)
    val base = carouselRowPlace(areaDp, CAPTION_GAP + captionH, bodyW, cardAspect = cardAspect).g
    val raise = (CAPTION_GAP + captionH) / 2
    // How far under the centre line the lowest card bottom may reach.
    val under = areaDp - CAROUSEL_BOTTOM_BREATH - captionH - CAPTION_GAP - c
    val hMax = minOf(2 * (c - raise - CAROUSEL_TOP_BREATH), 2 * under / base.scale, 2 * (under + raise))
    val g = if (base.itemH > hMax) base.scaledBy((hMax / base.itemH).coerceAtLeast(0f)) else base
    val nbTop = c - g.itemH / 2
    val selTop = nbTop - raise
    return GameCarouselPlace(g, selTop, selTop + g.itemH + CAPTION_GAP)
}

/**
 * How many info rows a game list caption keeps on a screen ([gameCaptionRows]), from its box alone, so no game and no
 * setting changes it: the most, up to [GAME_CAPTION_MAX_ROWS], with which the selected card ([gameCarouselPlace],
 * centred in the box) stays as tall as with one row or [GAME_CARD_MIN_SHARE] of the box, whichever is less; else one,
 * the page title's line.
 */
internal fun gameCaptionRowCount(areaDp: Float, bodyW: Float, cardAspect: Float?, nameH: Float, rowH: Float): Int {
    val one = gameCarouselPlace(areaDp, bodyW, cardAspect, gameCaptionH(nameH, rowH, 1)).g.itemH
    val wanted = min(one, GAME_CARD_MIN_SHARE * areaDp)
    for (rows in GAME_CAPTION_MAX_ROWS downTo 2) {
        if (gameCarouselPlace(areaDp, bodyW, cardAspect, gameCaptionH(nameH, rowH, rows)).g.itemH >= wanted - 0.01f) return rows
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
