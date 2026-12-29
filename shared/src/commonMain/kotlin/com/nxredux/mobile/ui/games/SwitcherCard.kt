package com.nxredux.mobile.ui.games

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.runner.PicturePlace
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/**
 * The least room at each side of the Game Switcher's card, on any window: the card beside it must show there past the
 * gap between them and the app's black frame, under the edge fade.
 */
const val SWITCHER_CARD_SIDE_DP = 56f

/** The gap above the card. */
const val SWITCHER_CARD_TOP_DP = 12f

/** The card's corners, as a Carousel card's. */
const val SWITCHER_CARD_CORNER_DP = NX_CARD_CORNER

/** Room under the card for the name row and the info / hints row. */
const val SWITCHER_CARD_ROWS_DP = 76f

/** Between two cards in the row. */
internal val SWITCHER_CARD_GAP = 8.dp

/** The shape of a card with no picture that fills it: art, or none; and of the first card until its picture loads. */
internal const val SWITCHER_ART_ASPECT = 4f / 3f

/**
 * The Game Switcher's card in [area], in the same pixel space, for a picture of [aspect] (width / height). The game's
 * process and the menu's both take it from here, so the shrinking picture lands on the menu's card. As large as the
 * rows under it and [SWITCHER_CARD_SIDE_DP] beside it, for its neighbours to show in, leave room for; empty where they
 * leave no width.
 */
fun switcherCardRect(area: PxRect, aspect: Float, density: Float): PxRect {
    val shape = shapeOf(aspect, area)
    val room = area.height - (SWITCHER_CARD_TOP_DP + SWITCHER_CARD_ROWS_DP) * density
    val between = (area.width - 2 * SWITCHER_CARD_SIDE_DP * density).coerceAtLeast(0f)
    val width = min(between, room * shape)
    return PxRect(area.x + (area.width - width) / 2f, area.y + SWITCHER_CARD_TOP_DP * density, width, width / shape)
}

/**
 * Where the card grows to when its game comes back: [place] if it was written for this window size, else the picture
 * fitted and centred in [area].
 */
fun switcherGrowRect(area: PxRect, windowW: Int, windowH: Int, place: PicturePlace?, aspect: Float): PxRect {
    if (place != null && place.windowW == windowW && place.windowH == windowH) {
        return PxRect(place.x, place.y, place.w, place.h)
    }
    val shape = shapeOf(aspect, area)
    val width = min(area.width, area.height * shape)
    val height = width / shape
    return PxRect(area.x + (area.width - width) / 2f, area.y + (area.height - height) / 2f, width, height)
}

/**
 * [painter] filling [rect] (px in [modifier]'s box), corners rounded by [radius]. Drawn at the exact fractions of a pixel,
 * not laid out: layout rounds to whole ones, and the game's shrinking copy does not.
 */
@Composable
internal fun SwitcherCardPicture(painter: Painter, rect: PxRect, radius: Dp, modifier: Modifier) {
    Spacer(modifier.drawWithCache {
        val card = Path().apply {
            addRoundRect(RoundRect(rect.x, rect.y, rect.x + rect.width, rect.y + rect.height, CornerRadius(radius.toPx())))
        }
        // A bitmap's painter rounds its size to whole pixels: up, or a thin gap could show at the card's edge.
        val size = Size(ceil(rect.width), ceil(rect.height))
        onDrawBehind {
            // An area too small for a card has none.
            if (rect.width >= 1f && rect.height >= 1f) clipPath(card) { translate(rect.x, rect.y) { with(painter) { draw(size) } } }
        }
    })
}

private fun shapeOf(aspect: Float, area: PxRect): Float =
    if (aspect.isFinite() && aspect > 0f) aspect else area.width / area.height

/** Each card's shape: its own ([known]), or while that is not known (null) the card's before it. */
internal fun switcherAspects(known: List<Float?>): List<Float> =
    known.runningFold(SWITCHER_ART_ASPECT) { before, own -> own ?: before }.drop(1)

/**
 * The Full screen switcher's cards lined up in [area] (px, from 0): each on its own [switcherCardRect], shifted
 * sideways so neighbours lie [SWITCHER_CARD_GAP] apart. `at`: the card in focus, a fraction between two; `drag`: the
 * finger's shift on top, px.
 */
internal class SwitcherRow(private val area: PxRect, aspects: List<Float>, private val density: Float) {
    /** Each card's rectangle while it is in focus. */
    val cards: List<PxRect> = aspects.map { switcherCardRect(area, it, density) }

    private val centres = FloatArray(cards.size).also {
        for (i in 1 until cards.size) it[i] = it[i - 1] + (cards[i - 1].width + cards[i].width) / 2f + SWITCHER_CARD_GAP.value * density
    }

    /** The place along the row that is in the middle of the area. */
    fun centre(at: Float): Float = between(at) { centres[it] }

    /** How far card [i] is from its own rectangle: exactly 0 for the card in focus. */
    fun shift(i: Int, at: Float): Float = centres[i] - centre(at)

    /** The name row's top: under the card where the area is upright, else on the rows' room, where no card moves it. */
    fun nameTop(at: Float): Float =
        if (area.height > area.width) between(at) { cards[it].y + cards[it].height } else area.height - SWITCHER_CARD_ROWS_DP * density

    fun cardAt(x: Float, y: Float, at: Float, drag: Float): Int? =
        cards.indices.firstOrNull { x >= left(it, at, drag) && x < right(it, at, drag) && y >= cards[it].y && y < cards[it].y + cards[it].height }

    /** The cards in view and one more each way, so a card's picture is there before the card is. */
    fun near(at: Float, drag: Float): IntRange {
        val first = cards.indices.firstOrNull { right(it, at, drag) > 0f } ?: cards.lastIndex
        val last = cards.indices.lastOrNull { left(it, at, drag) < area.width } ?: 0
        return (first - 1).coerceAtLeast(0)..(last + 1).coerceAtMost(cards.lastIndex)
    }

    /**
     * How far from the area's start a fade may reach, for a frame of [inset] there: up to the card in focus, and past
     * the frame only as far as the first card has gone under it.
     */
    fun startRoom(at: Float, drag: Float, inset: Float): Float = min(side(at), inset + (inset - left(0, at, drag)).coerceAtLeast(0f))

    /** [startRoom] at the area's end, for the last card. */
    fun endRoom(at: Float, drag: Float, inset: Float): Float =
        min(side(at), inset + (right(cards.lastIndex, at, drag) - (area.width - inset)).coerceAtLeast(0f))

    private fun side(at: Float) = between(at) { cards[it].x }

    private fun left(i: Int, at: Float, drag: Float) = cards[i].x + shift(i, at) + drag

    private fun right(i: Int, at: Float, drag: Float) = left(i, at, drag) + cards[i].width

    private inline fun between(at: Float, value: (Int) -> Float): Float {
        val held = at.coerceIn(0f, cards.lastIndex.toFloat())
        val first = floor(held).toInt()
        val from = value(first)
        return if (held == first.toFloat()) from else from + (value(first + 1) - from) * (held - first)
    }
}

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS
private const val DAY_MS = 24 * HOUR_MS

/** The state at the end of a card's name row: the [live] game's, else when its resume point was saved; null without one. */
fun switcherCardState(live: Boolean, savedAt: Long?, now: Long): String? {
    if (live) return "Playing now"
    val age = now - (savedAt ?: return null)
    return when {
        age < MINUTE_MS -> "Saved just now"
        age < HOUR_MS -> "Saved ${age / MINUTE_MS} min ago"
        age < DAY_MS -> "Saved ${age / HOUR_MS} h ago"
        else -> "Saved ${age / DAY_MS} d ago"
    }
}

/** When the first of [saves] next changes its [switcherCardState] after [now]; null with none. */
internal fun nextSavedChange(now: Long, saves: Iterable<Long>): Long? = saves.minOfOrNull { savedAt ->
    val age = (now - savedAt).coerceAtLeast(0)
    val unit = if (age < HOUR_MS) MINUTE_MS else if (age < DAY_MS) HOUR_MS else DAY_MS
    savedAt + (age / unit + 1) * unit
}
